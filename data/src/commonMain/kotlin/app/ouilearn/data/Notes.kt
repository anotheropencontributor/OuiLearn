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

import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow

/** The notes in a backup made at [madeAt], read by [BackupManager.readNotes]. */
class NotesInBackup internal constructor(internal val notes: LearnerNotes, internal val madeAt: Long)

/** What taking a backup's notes adds, or has added. */
class TakenNotes internal constructor(
    /** Notes that weren't here. */
    val added: Int,
    /** Notes here that have the backup's text now, or both. */
    val changed: Int,
    /** Free notes that were changed on both sides, so that the backup's came in as a second one. */
    val doubled: Int,
    /** Notes left out because they were deleted here since. */
    val leftDeleted: Int,
    /** Notes left out because they are on words that aren't here, such as a card of the learner's own. */
    val withoutWord: Int,
    /** Puts everything back as it was; see [Notes.undo]. */
    val change: NoteChange,
)

/** Notes before and after a change, for its Undo. */
class NoteChange internal constructor(
    internal val ids: Set<String>,
    internal val before: LearnerNotes,
    internal val deletedBefore: Map<String, Long>,
    internal val after: LearnerNotes,
)

/**
 * The learner's notes: one on each word, and free ones with links to lessons, texts, and other pages,
 * and with the words that were added to their cards from them.
 *
 * The time of a note's last change tells its texts apart when backups go from one device to another
 * (see [NoteMerge]), so each new text gets a later one than the note had, whatever the clock says, and
 * a save that changes nothing leaves it.
 */
class Notes internal constructor(
    private val db: OuiDatabase,
    private val saver: Saver,
    private val idChanges: suspend () -> IdChanges,
) {
    /** The free notes, the last changed first. */
    fun observeFree(): Flow<List<FreeNoteEntity>> = db.freeNotes().observeAll()

    fun observeFree(id: String): Flow<FreeNoteEntity?> = db.freeNotes().observe(id)

    /** Saves the note on a word, or deletes it if [text] is blank. */
    suspend fun saveOnWord(entryId: String, text: String) {
        val now = nowMillis()
        saver.save {
            db.writeTransaction {
                val old = db.notes().forEntries(listOf(entryId)).firstOrNull()
                val new = text.trim()
                when {
                    new == old?.text.orEmpty() -> {}
                    new.isEmpty() -> delete(setOf(entryId), now)
                    // A note saved as its card is deleted would stay behind, in every backup, with no card.
                    db.entries().get(entryId) != null -> {
                        val time = newTime(entryId, old?.updatedAt, now)
                        db.notes().upsert(listOf(NoteEntity(entryId, new, time)))
                        db.freeNotes().forgetDeleted(listOf(entryId))
                    }
                }
            }
        }
    }

    /** Saves a new free note and returns its id. The editor keeps to `NoteLimits`. */
    suspend fun add(title: String, text: String, kind: NoteKind = NoteKind.Written, links: List<Pair<NoteLinkKind, String>> = emptyList()): String {
        val id = FREE_NOTE_PREFIX + Uuid.random().toString()
        val now = nowMillis()
        saver.save {
            db.writeTransaction {
                db.freeNotes().upsert(listOf(FreeNoteEntity(id, title, text, kind.name, now, now)))
                db.freeNotes().addLinks(links.map { (kind, target) -> NoteLinkEntity(id, kind.name, target) })
            }
        }
        return id
    }

    /** Saves a free note's title and text. One deleted meanwhile stays deleted. */
    suspend fun edit(id: String, title: String, text: String) {
        val now = nowMillis()
        saver.save {
            db.writeTransaction {
                val old = db.freeNotes().get(id) ?: return@writeTransaction
                if (old.title == title && old.text == text) return@writeTransaction
                db.freeNotes().upsert(listOf(old.copy(title = title, text = text, updatedAt = newTime(id, old.updatedAt, now))))
            }
        }
    }

    suspend fun link(id: String, kind: NoteLinkKind, targetId: String) = ifThere(id) {
        db.freeNotes().addLinks(listOf(NoteLinkEntity(id, kind.name, targetId)))
    }

    suspend fun unlink(id: String, kind: NoteLinkKind, targetId: String) = ifThere(id) {
        db.freeNotes().deleteLink(id, kind.name, targetId)
    }

    /** Keeps in a free note that this word was added to the learner's cards from it. */
    suspend fun addWord(id: String, entryId: String) {
        val now = nowMillis()
        ifThere(id) { db.freeNotes().addWords(listOf(NoteWordEntity(id, entryId, now))) }
    }

    suspend fun removeWord(id: String, entryId: String) = ifThere(id) { db.freeNotes().deleteWord(id, entryId) }

    private suspend fun ifThere(id: String, change: suspend () -> Unit) {
        saver.save { db.writeTransaction { if (db.freeNotes().get(id) != null) change() } }
    }

    /** Deletes these notes, free ones or, by entry ID, those on words. [undo] puts them back. */
    suspend fun delete(ids: Set<String>): NoteChange {
        val now = nowMillis()
        return saver.save { db.writeTransaction { delete(ids, now) } }
    }

    /** What [take] would do with the backup's notes now. */
    suspend fun preview(backup: NotesInBackup): TakenNotes = db.writeTransaction { merge(backup).second }

    /**
     * Adds the notes of a backup to those here, and nothing else of it. A note deleted here after the
     * backup's was written stays deleted, and one on a word that isn't here is left out.
     */
    suspend fun take(backup: NotesInBackup): TakenNotes = saver.save {
        db.writeTransaction { merge(backup).let { (new, taken) -> taken.also { db.writeNotes(new) } } }
    }

    private suspend fun merge(backup: NotesInBackup): Pair<LearnerNotes, TakenNotes> {
        val now = nowMillis()
        val theirs = backup.notes.withCurrentIds(idChanges(), backup.madeAt)
        val words = theirs.onWords.keys.chunked(CHUNK).flatMap { db.entries().presentAmong(it) }.toSet()
        val here = db.readNotes()
        val deleted = db.deletedNotes()
        val result = NoteMerge.merge(here, theirs.copy(onWords = theirs.onWords.filterKeys { it in words }), backup.madeAt, now, deleted)
        val new = LearnerNotes(result.onWords, result.free)
        val ids = new.onWords.keys + new.free.map { it.id }
        val before = LearnerNotes(here.onWords.filterKeys { it in ids }, here.free.filter { it.id in ids })
        return new to TakenNotes(
            result.added, result.changed, result.doubled, result.leftDeleted, theirs.onWords.size - words.size,
            NoteChange(ids, before, deleted.filterKeys { it in ids }, new),
        )
    }

    /** Puts the notes back as they were before [change], apart from those that were changed since. */
    suspend fun undo(change: NoteChange) {
        saver.save { db.writeTransaction { putBack(change) } }
    }

    /** [undo] as part of a transaction. */
    internal suspend fun putBack(change: NoteChange) {
        fun LearnerNotes.times() = onWords.mapValues { it.value.updatedAt } + free.associate { it.id to it.updatedAt }
        val now = db.readNotes(change.ids).times()
        val left = change.after.times()
        val same = change.ids.filterTo(HashSet()) { now[it] == left[it] }
        db.removeNotes(same)
        db.writeNotes(LearnerNotes(change.before.onWords.filterKeys { it in same }, change.before.free.filter { it.id in same }))
        db.markNotesDeleted(change.deletedBefore.filterKeys { it in same })
    }

    /** [delete] as part of a transaction. */
    internal suspend fun delete(ids: Set<String>, now: Long): NoteChange {
        val notes = db.readNotes(ids)
        val times = notes.onWords.mapValues { it.value.updatedAt ?: 0L } + notes.free.associate { it.id to it.updatedAt }
        val deletedBefore = db.deletedNotes().filterKeys { it in times }
        db.removeNotes(times.keys)
        // A note written on the word later takes the place of this one, so it still knows it.
        val versions = notes.onWords.flatMap { (id, note) -> (note.versions + times.getValue(id)).map { NoteVersionEntity(id, it) } }
        versions.chunked(CHUNK).forEach { db.freeNotes().addVersions(it) }
        db.markNotesDeleted(times.mapValues { (_, written) -> maxOf(now, written) })
        return NoteChange(times.keys, notes, deletedBefore, LearnerNotes())
    }

    /**
     * The time for a note's new text. The text it replaces is kept in mind if it stood for a while: a
     * copy of the whole database, which Android's cloud backup makes, can hold it without a word here.
     */
    private suspend fun newTime(id: String, replaced: Long?, now: Long): Long {
        if (replaced != null) {
            if (now - replaced >= STOOD_MILLIS) db.freeNotes().addVersions(listOf(NoteVersionEntity(id, replaced)))
            return NoteMerge.timeAfter(replaced, now)
        }
        val earlier = db.freeNotes().versionsOf(listOf(id)).map { it.updatedAt } + listOfNotNull(db.freeNotes().deletedAt(id))
        return NoteMerge.timeAfter(earlier.maxOrNull() ?: 0L, now)
    }

    private companion object {
        const val STOOD_MILLIS = 60 * 60 * 1000L

        /** Android 11 and older allow at most 999 values in one query. */
        const val CHUNK = 500
    }
}
