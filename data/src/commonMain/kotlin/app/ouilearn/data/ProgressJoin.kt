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
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LessonMarkEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction

/**
 * Adds the progress in [other] to this database, in one transaction. A restore that could only be
 * finished after the learner had started again without it uses it: this database is the restored
 * history, and [other] holds what they studied in between.
 *
 * Doing it twice adds the reviews once, and so everything else, unless [other] holds no reviews.
 * Call it before anything reads the progress.
 */
suspend fun OuiDatabase.addProgressFrom(other: OuiDatabase) {
    val cards = other.cards().touched()
    val reviews = other.reviews().all()
    val notes = other.notes().all()
    val own = other.entries().custom()
    val lessons = other.progress().lessonRecords()
    val marks = other.progress().lessonMarks()
    val missed = other.progress().genderMissed().map { it.entryId }
    val activity = ActivityProgress.read(other)
    writeTransaction {
        val new = reviews.filter { reviews().idOf(it.entryId, it.direction, it.reviewedAt) == null }
        if (reviews.isNotEmpty() && new.isEmpty()) return@writeTransaction
        new.chunked(CHUNK).forEach { chunk -> reviews().insertAll(chunk.map { it.copy(id = 0) }) }

        own.chunked(CHUNK).forEach { entries().upsert(it) }
        // The new cards of the learner's own words too, or a word they only added would never come up.
        val ownIds = own.map { it.id }
        cards().insertIfMissing(ownIds.chunked(CHUNK).flatMap { other.cards().forEntries(it) })
        for (chunk in cards.chunked(CHUNK)) {
            val here = cards().forEntries(chunk.map { it.entryId }.distinct()).associateBy { it.entryId to it.direction }
            cards().upsertAll(chunk.map { card -> here[card.entryId to card.direction]?.let { join(it, card) } ?: card })
        }
        for (chunk in notes.chunked(CHUNK)) {
            val here = notes().forEntries(chunk.map { it.entryId }).associateBy { it.entryId }
            notes().upsert(chunk.map { NoteEntity(it.entryId, ProgressMerge.note(here[it.entryId]?.text.orEmpty(), it.text), it.updatedAt) })
        }

        val records = (progress().lessonRecords() + lessons).groupBy { it.lessonId }.map { (_, runs) -> runs.reduce(::join) }
        val allMarks = (progress().lessonMarks() + marks).associate { it.lessonId to it.done }
        progress().replaceLessons(records, allMarks.map { (id, done) -> LessonMarkEntity(id, done) })
        val before = progress().genderMissed().map { it.entryId }
        progress().replaceGenderMissed(with(GenderHistory) { (before - missed.toSet() + missed).takeLast(MAX).toRows() })
        ActivityProgress.save(this, ActivityProgress.read(this).plus(activity))
    }
}

/**
 * The restored card keeps its schedule, which knows the whole history. One the learner hadn't started
 * gives way to the later one. A mark or a request made since is the newest word on it.
 */
private fun join(restored: CardEntity, later: CardEntity): CardEntity {
    val base = if (restored.state == CardState.New && later.state != CardState.New) later else restored
    return base.copy(
        flag = if (later.flag != Flag.None) later.flag else restored.flag,
        priority = maxOf(restored.priority, later.priority),
    )
}

private fun join(restored: LessonRecordEntity, later: LessonRecordEntity): LessonRecordEntity {
    fun LessonRecordEntity.toBackup() = BackupLesson(lessonId, correct, total, runs, lastRun)
    return ProgressMerge.lesson(restored.toBackup(), later.toBackup()).let { LessonRecordEntity(it.id, it.correct, it.total, it.runs, it.lastRun) }
}

/** Android 11 and older allow at most 999 values in one query. */
private const val CHUNK = 500
