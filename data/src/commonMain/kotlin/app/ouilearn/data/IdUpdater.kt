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
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Moves the learner's progress from content IDs that were renamed to the IDs that replaced them,
 * as listed in `deck/ids.json`: cards, reviews and notes in the database, missed genders, the
 * sorting history, lesson scores, finished readings and where long texts were left, the links and
 * words of free notes, the focused
 * topics and chosen decks in settings, what Today offers to continue, and the words looked up. Where both
 * IDs hold progress, [ProgressMerge] decides what stays, the same way on every platform.
 *
 * It runs on every start, before the decks are installed, and after a restore, since a backup can
 * come from an older version. When there is nothing to move it costs a few small queries and
 * writes nothing.
 */
class IdUpdater(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val progress: Progress,
    private val triage: RenamesIds,
    private val lastActivity: LastActivityStore? = null,
    private val readingPositions: ReadingPositions? = null,
    private val lookUps: LookUps? = null,
    private val changes: suspend () -> IdChanges,
) {
    suspend fun update(): Unit = withContext(Dispatchers.IO) {
        val ids = changes()
        moveEntries(ids.entries)
        // Renamed lessons and texts are rare, so this usually skips the reads.
        if (listOf(ids.entries, ids.lessons, ids.readings, ids.topics, ids.situations, ids.mistakes).any { it.renamed.isNotEmpty() }) progress.replacing {
            db.writeTransaction {
                progress.gender.rename(ids.entries)
                progress.lessons.rename(ids.lessons)
                progress.activity.rename(ids)
                moveLinks(NoteLinkKind.Entry, ids.entries)
                moveLinks(NoteLinkKind.Lesson, ids.lessons)
                moveLinks(NoteLinkKind.Reading, ids.readings)
                moveLinks(NoteLinkKind.Situation, ids.situations)
                moveLinks(NoteLinkKind.Mistake, ids.mistakes)
            }
        }
        triage.rename(ids.entries)
        lastActivity?.rename(ids)
        readingPositions?.rename(ids.readings)
        lookUps?.rename(ids.entries)
        val current = settings.current()
        if (current.withCurrentIds(ids) != current) settings.record { it.withCurrentIds(ids) }
    }

    private suspend fun moveEntries(table: IdTable) {
        val old = table.renamed.keys.toList()
        if (old.isEmpty()) return
        val found = old.chunked(QUERY_CHUNK).flatMap { chunk ->
            db.cards().presentAmong(chunk) + db.reviews().presentAmong(chunk) + db.notes().forEntries(chunk).map { it.entryId } +
                db.freeNotes().presentAmong(chunk)
        }.toSet()
        if (found.isEmpty()) return
        db.writeTransaction {
            for (from in found) move(from, table.current(from))
        }
    }

    private suspend fun move(from: String, to: String) {
        if (from == to) return
        val waiting = db.cards().forEntry(to).associateBy { it.direction }
        val cards = db.cards().forEntry(from).mapNotNull { moved ->
            val current = waiting[moved.direction]
            if (current == null) moved.copy(entryId = to) else ProgressMerge.card(current.toBackup(), moved.toBackup()).toEntityOrNull()
        }
        db.cards().deleteFor(listOf(from))
        if (cards.isNotEmpty()) db.cards().upsertAll(cards)
        db.reviews().move(from, to)
        moveNote(from, to)
        db.freeNotes().copyWord(from, to)
        db.freeNotes().deleteWordFromAll(from)
        // The old entry was only kept for its progress, which has moved.
        db.topics().removeEntry(from)
        db.entries().delete(listOf(from))
    }

    /** The note on a word, or the time it was deleted, so that taking an older backup's leaves it deleted. */
    private suspend fun moveNote(from: String, to: String) {
        val notes = db.readNotes(setOf(from, to)).onWords
        val moved = notes[from]
        val current = notes[to]
        val deleted = db.freeNotes().deletedAt(from)
        if (moved != null) {
            db.writeNotes(LearnerNotes(mapOf(to to (current?.let { NoteMerge.onWord(it, moved, nowMillis()) } ?: moved))))
        } else if (current == null && deleted != null) {
            db.markNotesDeleted(mapOf(to to maxOf(deleted, db.freeNotes().deletedAt(to) ?: 0L)))
        }
        db.removeNotes(listOf(from))
    }

    private suspend fun moveLinks(kind: NoteLinkKind, table: IdTable) {
        if (table.renamed.isEmpty()) return
        for (old in db.freeNotes().linkTargets(kind.name).filter(table::isOld)) {
            db.freeNotes().copyLinks(kind.name, old, table.current(old))
            db.freeNotes().deleteLinksTo(kind.name, old)
        }
    }

    private companion object {
        /** Android 11 and older allow at most 999 values in one query. */
        const val QUERY_CHUNK = 500
    }
}
