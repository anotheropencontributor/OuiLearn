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
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.progress.CardSplit
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Copies what was learnt on a card that taught two phrases, such as « avoir chaud / avoir froid », to
 * the card that has the second one now. The old card keeps its progress and teaches the first phrase.
 *
 * It runs before [IdUpdater], on every start and after a restore, and does each of `IdChanges.pairs`
 * once: how many are done is saved with the progress itself. The card of the second phrase may not be
 * there yet. Its progress then waits for the deck, which leaves cards that exist as they are.
 *
 * Reviews aren't copied, so the calendar, the streak, and the day's counts stay as they were.
 */
class PairSplitter(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val progress: Progress,
    private val triage: TriageHistory,
    private val changes: suspend () -> IdChanges,
) {
    /**
     * [notes] is false after a restore: the notes of the backup are on both cards by then
     * ([LearnerNotes.withSecondHalves]), and any other was written since the split, about one phrase.
     */
    suspend fun run(notes: Boolean = true): Unit = withContext(Dispatchers.IO) {
        val ids = changes()
        val done = progress.activity.pairsSplit()
        val pairs = ids.pairsAfter(done)
        if (pairs.isEmpty()) return@withContext
        val today = StudyDay(settings.current().dayStartHour).start(nowMillis())
        val sorted = ArrayList<Pair<Set<String>, String>>()
        progress.replacing {
            db.writeTransaction {
                for ((from, to) in pairs) {
                    if (copyCards(from, to, today)) sorted += from to to
                    if (notes) copyNotes(from, to)
                }
                progress.activity.markPairsSplit(ids.pairs.size)
            }
        }
        for ((from, to) in sorted) triage.addHalf(from, to)
    }

    /**
     * Each direction by itself: one the learner has studied or marked on the second card stays. Returns
     * whether that card had nothing of its own, so that undoing a mark may put it back to new.
     */
    private suspend fun copyCards(from: Set<String>, to: String, today: Long): Boolean {
        val there = db.cards().forEntry(to).associateBy { it.direction }
        val made = db.cards().forEntries(from.toList()).mapNotNull { CardSplit.copy(it.toBackup(), to, today) }
            .groupBy { it.direction }.values.map { it.reduce(ProgressMerge::card) }
            .mapNotNull { it.toEntityOrNull() }
            .mapNotNull { copy ->
                val own = there[copy.direction] ?: return@mapNotNull copy
                if (own.state != CardState.New || own.flag != Flag.None) null else ProgressMerge.card(own.toBackup(), copy.toBackup()).toEntityOrNull()
            }
        if (made.isNotEmpty()) db.cards().upsertAll(made)
        return made.isNotEmpty() && there.values.none { it.state != CardState.New || it.flag != Flag.None || it.priority != 0 }
    }

    /**
     * The note goes to the second card too, unless that has one, or had one that the learner deleted. So
     * do its places in free notes, since either phrase may be the one the learner meant.
     */
    private suspend fun copyNotes(from: Set<String>, to: String) {
        val written = db.readNotes(from + to).onWords
        val note = from.firstNotNullOfOrNull { written[it] }
        if (note != null && to !in written && db.freeNotes().deletedAt(to) == null) db.writeNotes(LearnerNotes(mapOf(to to note)))
        for (id in from) {
            db.freeNotes().copyWord(id, to)
            db.freeNotes().copyLinks(NoteLinkKind.Entry.name, id, to)
        }
    }
}
