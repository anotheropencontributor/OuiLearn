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

package app.ouilearn.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// The learner's free notes, in the database since version 7. Table and column names, and the names of
// kinds, are stored names: see docs/DATA.md.

/**
 * A note that isn't on one word: written by the learner, or a sentence they kept. [id] starts with
 * `note-`, which no entry's does, so it can share [NoteVersionEntity] and [DeletedNoteEntity] with the
 * notes on words. [kind] is the name of a `NoteKind`, as text, so one from a later version is kept.
 */
@Entity(tableName = "free_notes")
data class FreeNoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val text: String,
    val kind: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** A page a free note belongs to. [kind] is the name of a `NoteLinkKind`, as text like the note's own. */
@Entity(tableName = "note_links", primaryKeys = ["noteId", "kind", "targetId"], indices = [Index("kind", "targetId")])
data class NoteLinkEntity(val noteId: String, val kind: String, val targetId: String)

/** A word the learner added to their cards from a free note. */
@Entity(tableName = "note_words", primaryKeys = ["noteId", "entryId"], indices = [Index("entryId")])
data class NoteWordEntity(val noteId: String, val entryId: String, val addedAt: Long)

/**
 * A version of a note (its `updatedAt`) that has been in a backup and that the note here grew from or
 * takes in. A restore asks it whether the backup's text is older, newer, or was changed on its own;
 * see `NoteMerge`. [noteId] is a free note's id, or the entry's for a note on a word.
 */
@Entity(tableName = "note_versions", primaryKeys = ["noteId", "updatedAt"])
data class NoteVersionEntity(val noteId: String, val updatedAt: Long)

/** When the learner deleted a note, so that taking the notes of an older backup leaves it deleted. */
@Entity(tableName = "deleted_notes")
data class DeletedNoteEntity(@PrimaryKey val id: String, val deletedAt: Long)

/** Free notes, and what goes with a note of either kind. Notes on words are in [NoteDao]. */
@Dao
interface FreeNoteDao {
    /** Every free note, the last changed first. */
    @Query("SELECT * FROM free_notes ORDER BY updatedAt DESC, id")
    fun observeAll(): Flow<List<FreeNoteEntity>>

    @Query("SELECT * FROM free_notes WHERE id = :id")
    fun observe(id: String): Flow<FreeNoteEntity?>

    @Query("SELECT * FROM free_notes WHERE id = :id")
    suspend fun get(id: String): FreeNoteEntity?

    @Query("SELECT * FROM free_notes ORDER BY id")
    suspend fun all(): List<FreeNoteEntity>

    @Query("SELECT EXISTS (SELECT 1 FROM free_notes)")
    suspend fun any(): Boolean

    @Upsert
    suspend fun upsert(notes: List<FreeNoteEntity>)

    @Query("DELETE FROM free_notes WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    // In the order they were added.
    @Query("SELECT * FROM note_links ORDER BY rowid")
    suspend fun links(): List<NoteLinkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addLinks(links: List<NoteLinkEntity>)

    @Query("DELETE FROM note_links WHERE noteId IN (:ids)")
    suspend fun deleteLinks(ids: List<String>)

    @Query("DELETE FROM note_links WHERE noteId = :noteId AND kind = :kind AND targetId = :targetId")
    suspend fun deleteLink(noteId: String, kind: String, targetId: String)

    @Query("SELECT * FROM note_words ORDER BY rowid")
    suspend fun words(): List<NoteWordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addWords(words: List<NoteWordEntity>)

    @Query("DELETE FROM note_words WHERE noteId IN (:ids)")
    suspend fun deleteWords(ids: List<String>)

    @Query("DELETE FROM note_words WHERE noteId = :noteId AND entryId = :entryId")
    suspend fun deleteWord(noteId: String, entryId: String)

    @Query("SELECT * FROM note_versions")
    suspend fun versions(): List<NoteVersionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVersions(versions: List<NoteVersionEntity>)

    @Query("DELETE FROM note_versions WHERE noteId IN (:ids)")
    suspend fun deleteVersions(ids: List<String>)

    @Query("SELECT * FROM deleted_notes")
    suspend fun deleted(): List<DeletedNoteEntity>

    @Upsert
    suspend fun markDeleted(notes: List<DeletedNoteEntity>)

    @Query("DELETE FROM deleted_notes WHERE id IN (:ids)")
    suspend fun forgetDeleted(ids: List<String>)

    @Query("DELETE FROM free_notes")
    suspend fun clearNotes()

    @Query("DELETE FROM note_links")
    suspend fun clearLinks()

    @Query("DELETE FROM note_words")
    suspend fun clearWords()

    @Query("DELETE FROM note_versions")
    suspend fun clearVersions()

    @Query("DELETE FROM deleted_notes")
    suspend fun clearDeleted()
}
