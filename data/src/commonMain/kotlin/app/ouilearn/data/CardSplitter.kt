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

import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.progress.CardSplit
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Before 2.0.0 one card could teach two words: a learner in France saw « fin de semaine » as
 * « week-end ». Each word has a card of its own now, so what was learnt under the other word is
 * copied to that word's card, by the region set at the time ([IdChanges.split]): the memory state,
 * marks, the note, and misses in Le or la. The shared card keeps its schedule, reviews, note, and mark,
 * and a card the learner has already studied or marked is left as it is. Free notes came with the split,
 * so the words in them are the ones the learner meant.
 *
 * It runs once. That it is done is saved with the copies, in one transaction, and in backups, so
 * neither a second start nor a restore copies again. A backup from before 2.0.0 brings shared cards
 * back, and then it runs on those.
 */
class CardSplitter(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val progress: Progress,
    private val changes: suspend () -> IdChanges,
) {
    suspend fun run(): Unit = withContext(Dispatchers.IO) {
        if (progress.activity.cardsSplit()) return@withContext
        val current = settings.current()
        val copies = changes().splitFor(current.region)
        // The words' own cards come with a deck update. One that failed is tried again on the next start, and so is this.
        val targets = copies.values.distinct()
        if (targets.chunked(QUERY_CHUNK).sumOf { db.entries().presentAmong(it).size } < targets.size) return@withContext
        val today = StudyDay(current.dayStartHour).start(nowMillis())
        progress.replacing {
            db.writeTransaction {
                copyCards(copies, today)
                // A learner who left the other region out asked for the word they saw, which has its own card now.
                copies.keys.chunked(QUERY_CHUNK).forEach { ids -> db.cards().unprioritiseOutside(current.regionsToStudy.map { it.name }, ids) }
                copyNotes(copies)
                progress.gender.copy(copies)
                progress.activity.markCardsSplit()
            }
        }
    }

    private suspend fun copyCards(copies: Map<String, String>, today: Long) {
        val untouched = copies.values.distinct().chunked(QUERY_CHUNK).flatMap { db.cards().untouchedAmong(it) }.toSet()
        val shared = copies.filterValues { it in untouched }
        val made = shared.keys.chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }
            .mapNotNull { CardSplit.copy(it.toBackup(), shared.getValue(it.entryId), today) }
            // « Chum » and « blonde » were both « mon copain / ma copine »: the one known best speaks for the word.
            .groupBy { it.entryId to it.direction }.values.map { it.reduce(ProgressMerge::card) }
        if (made.isNotEmpty()) db.cards().upsertAll(made.mapNotNull { it.toEntityOrNull() })
    }

    /** A note goes to the word's card too, unless that has one, or had one that the learner deleted. */
    private suspend fun copyNotes(copies: Map<String, String>) {
        val written = db.readNotes(copies.keys + copies.values).onWords
        val made = copies.entries.groupBy({ it.value }, { written[it.key] })
            .filter { (to, _) -> to !in written && db.freeNotes().deletedAt(to) == null }
            .mapNotNull { (to, notes) -> notes.filterNotNull().reduceOrNull { a, b -> NoteMerge.onWord(a, b, nowMillis()) }?.let { to to it } }
        if (made.isNotEmpty()) db.writeNotes(LearnerNotes(made.toMap()))
    }

    private companion object {
        /** Android 11 and older allow at most 999 values in one query. */
        const val QUERY_CHUNK = 500
    }
}
