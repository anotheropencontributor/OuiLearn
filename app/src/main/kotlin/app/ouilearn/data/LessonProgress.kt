/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.content.Context
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.progress.ProgressMerge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The best run of each lesson the learner has finished. A small preferences file is enough: there
 * is one short line per lesson, nothing queries it, and lessons never touch flashcard scheduling.
 * It goes into backups and is cleared by Reset.
 */
class LessonProgress(context: Context) {
    private val prefs = context.getSharedPreferences("lessons", Context.MODE_PRIVATE)
    private val _records = MutableStateFlow(read())
    val records: StateFlow<Map<String, LessonRecord>> = _records.asStateFlow()

    /** Records a finished run and says whether it beat the previous best. */
    @Synchronized
    fun record(id: String, score: LessonScore, now: Long = System.currentTimeMillis()): Boolean {
        val old = _records.value[id]
        val better = old == null || score.beats(old.best)
        val next = LessonRecord(if (better) score else old.best, (old?.runs ?: 0) + 1, now)
        write(_records.value + (id to next))
        return better && old != null
    }

    fun export(): List<BackupLesson> = _records.value.map { (id, r) ->
        BackupLesson(id, r.best.correct, r.best.total, r.runs, r.lastRun)
    }

    @Synchronized
    fun import(lessons: List<BackupLesson>) {
        write(
            lessons.filter {
                it.id.isNotBlank() && '|' !in it.id && '\n' !in it.id && '\r' !in it.id &&
                    it.total > 0 && it.correct in 0..it.total
            }.associate { it.id to LessonRecord(LessonScore(it.correct, it.total), it.runs.coerceAtLeast(1), it.lastRun) },
        )
    }

    @Synchronized
    fun clear() = write(emptyMap())

    /** Files scores under the current IDs of renamed lessons, merged with any score already there. */
    @Synchronized
    fun rename(table: IdTable) {
        val all = export()
        if (all.none { table.isOld(it.id) }) return
        import(
            // Each lesson's own record comes first, so a moved one merges into it.
            all.sortedBy { table.isOld(it.id) }
                .groupBy { table.current(it.id) }
                .map { (id, records) -> records.map { it.copy(id = id) }.reduce(ProgressMerge::lesson) },
        )
    }

    private fun write(records: Map<String, LessonRecord>) {
        prefs.edit().putString(KEY, records.entries.joinToString("\n") { (id, r) ->
            listOf(id, r.best.correct, r.best.total, r.runs, r.lastRun).joinToString("|")
        }).apply()
        _records.value = records
    }

    private fun read(): Map<String, LessonRecord> =
        prefs.getString(KEY, null).orEmpty().lineSequence().mapNotNull { line ->
            val p = line.split('|')
            if (p.size != 5) return@mapNotNull null
            val correct = p[1].toIntOrNull() ?: return@mapNotNull null
            val total = p[2].toIntOrNull() ?: return@mapNotNull null
            p[0] to LessonRecord(LessonScore(correct, total), p[3].toIntOrNull() ?: 1, p[4].toLongOrNull() ?: 0L)
        }.toMap()

    private companion object {
        const val KEY = "records"
    }
}
