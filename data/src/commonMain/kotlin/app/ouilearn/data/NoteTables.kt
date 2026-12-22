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

import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteText
import app.ouilearn.data.db.DeletedNoteEntity
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase

// The learner's notes between their tables and the form in which backups and joins see them. Call these
// inside a transaction: a note is a row of its own, its links, its words, and its earlier versions.

/** Every note. */
internal suspend fun OuiDatabase.readNotes(): LearnerNotes = learnerNotes(
    notes().all(), freeNotes().all(), freeNotes().versions(), freeNotes().links(), freeNotes().words(),
)

/** The notes with one of [ids], which are free notes' ids or the entries' of notes on words. */
internal suspend fun OuiDatabase.readNotes(ids: Set<String>): LearnerNotes {
    val chunks = ids.chunked(CHUNK)
    return learnerNotes(
        chunks.flatMap { notes().forEntries(it) },
        chunks.flatMap { freeNotes().getAll(it) },
        chunks.flatMap { freeNotes().versionsOf(it) },
        chunks.flatMap { freeNotes().linksOf(it) },
        chunks.flatMap { freeNotes().wordsOf(it) },
    )
}

private fun learnerNotes(
    onWords: List<NoteEntity>,
    free: List<FreeNoteEntity>,
    versionRows: List<NoteVersionEntity>,
    linkRows: List<NoteLinkEntity>,
    wordRows: List<NoteWordEntity>,
): LearnerNotes {
    val versions = versionRows.groupBy({ it.noteId }, { it.updatedAt })
    val links = linkRows.groupBy({ it.noteId }, { BackupNoteLink(it.kind, it.targetId) })
    val words = wordRows.groupBy({ it.noteId }, { BackupNoteWord(it.entryId, it.addedAt) })
    return LearnerNotes(
        onWords = onWords.associate { it.entryId to NoteText(it.text, it.updatedAt, versions[it.entryId].orEmpty().toSet()) },
        free = free.map {
            BackupNote(
                id = it.id,
                title = it.title,
                text = it.text,
                kind = it.kind,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
                versions = versions[it.id].orEmpty().sorted(),
                links = links[it.id].orEmpty(),
                words = words[it.id].orEmpty(),
            )
        },
    )
}

/**
 * Puts these notes in the place of those with the same ids, their versions included. What was known of
 * a deleted note goes too: with a later version left behind, a backup that holds it would look older.
 */
internal suspend fun OuiDatabase.writeNotes(notes: LearnerNotes) {
    removeNotes(notes.onWords.keys + notes.free.map { it.id })
    notes.onWords.map { (id, note) -> NoteEntity(id, note.text, note.updatedAt ?: 0L) }.inChunks { notes().upsert(it) }
    notes.free.map { FreeNoteEntity(it.id, it.title, it.text, it.kind, it.createdAt, it.updatedAt) }.inChunks { freeNotes().upsert(it) }
    notes.free.flatMap { note -> note.links.map { NoteLinkEntity(note.id, it.kind, it.targetId) } }.inChunks { freeNotes().addLinks(it) }
    notes.free.flatMap { note -> note.words.map { NoteWordEntity(note.id, it.entryId, it.addedAt) } }.inChunks { freeNotes().addWords(it) }
    val versions = notes.onWords.flatMap { (id, note) -> note.versions.map { NoteVersionEntity(id, it) } } +
        notes.free.flatMap { note -> note.versions.map { NoteVersionEntity(note.id, it) } }
    versions.inChunks { freeNotes().addVersions(it) }
}

/** Takes these notes out without a trace, the time they were deleted included. */
internal suspend fun OuiDatabase.removeNotes(ids: Collection<String>) {
    ids.toList().inChunks { chunk ->
        notes().deleteAll(chunk)
        freeNotes().delete(chunk)
        freeNotes().deleteLinks(chunk)
        freeNotes().deleteWords(chunk)
        freeNotes().deleteVersions(chunk)
        freeNotes().forgetDeleted(chunk)
    }
}

/** When each note deleted here was deleted. */
internal suspend fun OuiDatabase.deletedNotes(): Map<String, Long> = freeNotes().deleted().associate { it.id to it.deletedAt }

internal suspend fun OuiDatabase.markNotesDeleted(at: Map<String, Long>) =
    at.map { (id, time) -> DeletedNoteEntity(id, time) }.inChunks { freeNotes().markDeleted(it) }

/** Notes that these versions have left the app in a backup. */
internal suspend fun OuiDatabase.recordVersions(notes: LearnerNotes) {
    val known = freeNotes().versions().toSet()
    val left = notes.onWords.mapNotNull { (id, note) -> note.updatedAt?.let { NoteVersionEntity(id, it) } } +
        notes.free.map { NoteVersionEntity(it.id, it.updatedAt) }
    left.filter { it !in known }.inChunks { freeNotes().addVersions(it) }
}

/** Every note and what is known about them, for a reset. */
internal suspend fun OuiDatabase.clearAllNotes() {
    notes().deleteAll()
    freeNotes().clearNotes()
    freeNotes().clearLinks()
    freeNotes().clearWords()
    freeNotes().clearVersions()
    freeNotes().clearDeleted()
}

/** Android 11 and older allow at most 999 values in one query, and long savepoints are slow. */
private const val CHUNK = 500

private suspend fun <T> List<T>.inChunks(write: suspend (List<T>) -> Unit) = chunked(CHUNK).forEach { write(it) }
