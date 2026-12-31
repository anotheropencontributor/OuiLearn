/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.data

import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.data.db.LessonMarkEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * The best run of each lesson the learner has finished, and lessons marked done or not done by
 * hand. Kept in the database (lesson_records, lesson_marks) and in memory for the screens. It goes
 * into backups and is cleared by Reset. Lessons never touch flashcard scheduling.
 */
class LessonProgress(
    private val db: OuiDatabase,
    private val writer: ProgressWriter,
    /** Told of each lesson passed or marked as done, at that moment. */
    private val onDone: (id: String) -> Unit = {},
) {
    private val _records = MutableStateFlow<Map<String, LessonRecord>>(emptyMap())
    val records: StateFlow<Map<String, LessonRecord>> = _records.asStateFlow()

    private val _marks = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /** Lessons marked done (true) or not done (false) by hand, over what [records] say. */
    val marks: StateFlow<Map<String, Boolean>> = _marks.asStateFlow()

    /** When each of [marks] was made, apart from those made before the app kept the date. */
    @Volatile
    var markDates: Map<String, Long> = emptyMap()
        private set

    /** The runs and marks that aren't in the database yet, oldest first. */
    private val unsaved = ArrayList<() -> Unit>()

    /** Lessons with a run good enough to pass, the ones whose sentences become cards. */
    val passed: Set<String> get() = _records.value.filterValues { it.passed }.keys

    /** Reads what is saved; see [ActivityProgress.load]. */
    suspend fun load(keepUnsaved: Boolean = false) {
        val (records, marks) = read()
        locked(this) {
            _records.value = records
            _marks.value = marks.mapValues { it.value.done }
            markDates = marks.dates()
            if (keepUnsaved) unsaved.forEach { it() } else unsaved.clear()
        }
    }

    /** Records a finished run and says whether it beat the previous best. */
    fun record(id: String, score: LessonScore, now: Long = nowMillis()): Boolean = locked(this) {
        val old = _records.value[id]
        change { add(id, score, now) }
        if (score.stars >= Lessons.DONE_STARS) onDone(id)
        old != null && score.beats(old.best)
    }

    private fun add(id: String, score: LessonScore, now: Long) {
        val old = _records.value[id]
        val better = old == null || score.beats(old.best)
        val best = if (better) score else old.best
        val kept = old?.points?.takeIf { it > best.points } ?: 0
        val record = LessonRecord(best, (old?.runs ?: 0) + 1, now, old?.doneAt, kept).let {
            // One passed before the app kept the date has none, and today isn't it.
            if (it.passed && old?.passed != true) it.copy(doneAt = now) else it
        }
        _records.value += id to record
        // A run good enough to pass overrides a "not done" mark. A weaker run leaves a "done" mark alone,
        // so marking a lesson done by hand isn't undone by trying it again.
        val mark = _marks.value[id]
        if (mark != null && (record.passed || mark == record.passed)) {
            _marks.value -= id
            markDates -= id
        }
    }

    /**
     * Marks a lesson as done or not done by hand. Scores are kept either way: a mark only changes
     * whether the lesson counts as done, and is dropped when it agrees with the runs.
     */
    fun mark(id: String, done: Boolean, now: Long = nowMillis()) {
        if (!validId(id)) return
        val newlyDone = locked(this) {
            val before = done(_records.value, _marks.value)
            change {
                if (done == (_records.value[id]?.passed == true)) {
                    _marks.value -= id
                    markDates -= id
                } else if (done != _marks.value[id]) {
                    _marks.value += id to done
                    markDates += id to now
                }
            }
            done && id !in before
        }
        if (newlyDone) onDone(id)
    }

    /** When each lesson that counts as done was last run or marked, or 0 for one marked before the app kept the date. */
    fun finished(records: Map<String, LessonRecord> = _records.value, marks: Map<String, Boolean> = _marks.value): Map<String, Long> =
        done(records, marks).associateWith { maxOf(records[it]?.lastRun ?: 0, markDates[it] ?: 0) }

    fun exportMarks(): Map<String, Boolean> = _marks.value

    fun export(): List<BackupLesson> = _records.value.toBackup()

    /**
     * Replaces the scores and marks with a backup's, in the database only: call it through
     * [Progress.replacing], which reads them back. A backup made before marks were saved has none,
     * and the device's are cleared too.
     */
    suspend fun replace(lessons: List<BackupLesson>, marks: Map<String, Boolean>, markDates: Map<String, Long> = emptyMap()) {
        db.progress().replaceLessons(fromBackup(lessons).toRows(), marks.filterKeys(::validId).toMarkRows(markDates.filterValues { it > 0 }))
    }

    /** Clears scores and marks in the database; see [replace] for when to call it. */
    suspend fun clear() {
        db.progress().replaceLessons(emptyList(), emptyList())
    }

    /** Files scores under the current IDs of renamed lessons, merged with any score already there; see [replace]. */
    suspend fun rename(table: IdTable) {
        val (records, marks) = read()
        val renamedMarks = if (marks.keys.any(table::isOld)) {
            // A lesson's own mark wins over one from a lesson that moved into it.
            marks.values.sortedBy { !table.isOld(it.lessonId) }.map { it.copy(lessonId = table.current(it.lessonId)) }.associateBy { it.lessonId }
        } else {
            marks
        }
        val all = records.toBackup()
        val renamedRecords = if (all.none { table.isOld(it.id) }) records else fromBackup(
            // Each lesson's own record comes first, so a moved one merges into it.
            all.sortedBy { table.isOld(it.id) }
                .groupBy { table.current(it.id) }
                .map { (id, moved) -> moved.map { it.copy(id = id) }.reduce(ProgressMerge::lesson) },
        )
        if (renamedMarks != marks || renamedRecords != records) {
            db.progress().replaceLessons(renamedRecords.toRows(), renamedMarks.values.toList())
        }
    }

    private fun change(make: () -> Unit) {
        make()
        unsaved += make
        writer.write("lessons") {
            val (records, marks, changes) = locked(this) { Triple(_records.value.toRows(), _marks.value.toMarkRows(markDates), unsaved.size) }
            db.progress().replaceLessons(records, marks)
            locked(this) { unsaved.subList(0, changes).clear() }
        }
    }

    private suspend fun read(): Pair<Map<String, LessonRecord>, Map<String, LessonMarkEntity>> {
        val records = db.progress().lessonRecords().associate { it.lessonId to LessonRecord(LessonScore(it.correct, it.total), it.runs, it.lastRun, it.doneAt, it.points ?: 0) }
        val marks = db.progress().lessonMarks().associateBy { it.lessonId }
        return records to marks
    }

    companion object {
        /**
         * The lessons that count as done: those with a run of at least two stars, unless
         * marked not done, and those marked done.
         */
        fun done(records: Map<String, LessonRecord>, marks: Map<String, Boolean>): Set<String> =
            (records.filter { (id, r) -> r.passed && marks[id] != false }.keys + marks.filterValues { it }.keys).toSet()

        /** IDs as earlier versions could save them, so a backup reads the same everywhere. */
        fun validId(id: String) = id.isNotBlank() && '|' !in id && '\n' !in id && '\r' !in id

        internal fun fromBackup(lessons: List<BackupLesson>): Map<String, LessonRecord> =
            lessons.filter { validId(it.id) && it.total > 0 && it.correct in 0..it.total }
                .associate {
                    val record = LessonRecord(LessonScore(it.correct, it.total), it.runs.coerceAtLeast(1), it.lastRun, kept = it.points.coerceIn(0, Lessons.MOST_POINTS))
                    it.id to record.copy(doneAt = it.doneAt?.takeIf { at -> record.passed && at > 0 })
                }

        private fun Map<String, LessonRecord>.toBackup() = map { (id, r) ->
            BackupLesson(id, r.best.correct, r.best.total, r.runs, r.lastRun, r.doneAt, r.kept)
        }

        private fun Map<String, LessonRecord>.toRows() = map { (id, r) ->
            LessonRecordEntity(id, r.best.correct, r.best.total, r.runs, r.lastRun, r.doneAt, r.kept.takeIf { it > 0 })
        }

        private fun Map<String, Boolean>.toMarkRows(dates: Map<String, Long>) = map { (id, done) -> LessonMarkEntity(id, done, dates[id]) }

        private fun Map<String, LessonMarkEntity>.dates() = mapNotNull { (id, mark) -> mark.markedAt?.let { id to it } }.toMap()
    }
}
