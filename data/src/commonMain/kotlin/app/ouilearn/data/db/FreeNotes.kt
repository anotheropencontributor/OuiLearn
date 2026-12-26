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
    /** Every free note that isn't of one of the kinds in [but], the last changed first. */
    @Query("SELECT * FROM free_notes WHERE kind NOT IN (:but) ORDER BY updatedAt DESC, id")
    fun observeAllBut(but: List<String>): Flow<List<FreeNoteEntity>>

    /** Those of [kind], the last made first. */
    @Query("SELECT * FROM free_notes WHERE kind = :kind ORDER BY createdAt DESC, id")
    fun observeOf(kind: String): Flow<List<FreeNoteEntity>>

    @Query("SELECT * FROM free_notes WHERE id = :id")
    fun observe(id: String): Flow<FreeNoteEntity?>

    @Query("SELECT * FROM free_notes WHERE id = :id")
    suspend fun get(id: String): FreeNoteEntity?

    /** The newest note of [kind] made from [from] until [until]. */
    @Query("SELECT * FROM free_notes WHERE kind = :kind AND createdAt >= :from AND createdAt < :until ORDER BY createdAt DESC, id LIMIT 1")
    suspend fun newestBetween(kind: String, from: Long, until: Long): FreeNoteEntity?

    /** The notes linked to a page, the last changed first. */
    @Query("SELECT f.* FROM free_notes f JOIN note_links l ON l.noteId = f.id WHERE l.kind = :kind AND l.targetId = :targetId ORDER BY f.updatedAt DESC, f.id")
    fun observeLinkedTo(kind: String, targetId: String): Flow<List<FreeNoteEntity>>

    /** The notes a word was added to the learner's cards from, the first one first. */
    @Query("SELECT f.* FROM free_notes f JOIN note_words w ON w.noteId = f.id WHERE w.entryId = :entryId ORDER BY w.addedAt, f.id")
    fun observeWithWord(entryId: String): Flow<List<FreeNoteEntity>>

    /**
     * The notes of [kind] that keep [title] from a page. Besides its own [id], a note goes by what it
     * keeps: the page's ID may have been renamed since.
     */
    @Query(
        "SELECT id FROM free_notes WHERE id = :id OR (kind = :kind AND title = :title AND id IN " +
            "(SELECT noteId FROM note_links WHERE kind = :linkKind AND targetId = :targetId))",
    )
    fun observeKept(id: String, kind: String, title: String, linkKind: String, targetId: String): Flow<List<String>>

    @Query("SELECT * FROM free_notes ORDER BY id")
    suspend fun all(): List<FreeNoteEntity>

    @Query("SELECT * FROM free_notes WHERE id IN (:ids)")
    suspend fun getAll(ids: List<String>): List<FreeNoteEntity>

    /** Whether there is a free note with something in it. */
    @Query("SELECT EXISTS (SELECT 1 FROM free_notes WHERE TRIM(title) != '' OR TRIM(text) != '')")
    suspend fun any(): Boolean

    @Upsert
    suspend fun upsert(notes: List<FreeNoteEntity>)

    @Query("DELETE FROM free_notes WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    // In the order they were added.
    @Query("SELECT * FROM note_links ORDER BY rowid")
    suspend fun links(): List<NoteLinkEntity>

    @Query("SELECT * FROM note_links WHERE noteId = :noteId ORDER BY rowid")
    fun observeLinks(noteId: String): Flow<List<NoteLinkEntity>>

    @Query("SELECT * FROM note_links WHERE noteId IN (:ids) ORDER BY rowid")
    suspend fun linksOf(ids: List<String>): List<NoteLinkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addLinks(links: List<NoteLinkEntity>)

    /** What notes link to of this kind. */
    @Query("SELECT DISTINCT targetId FROM note_links WHERE kind = :kind")
    suspend fun linkTargets(kind: String): List<String>

    /** Together with [deleteLinksTo], moves the links from one target to another. */
    @Query("INSERT OR IGNORE INTO note_links (noteId, kind, targetId) SELECT noteId, kind, :to FROM note_links WHERE kind = :kind AND targetId = :from")
    suspend fun copyLinks(kind: String, from: String, to: String)

    @Query("DELETE FROM note_links WHERE kind = :kind AND targetId = :targetId")
    suspend fun deleteLinksTo(kind: String, targetId: String)

    @Query("SELECT * FROM note_links WHERE kind = :kind AND targetId = :targetId ORDER BY rowid")
    suspend fun linksTo(kind: String, targetId: String): List<NoteLinkEntity>

    /** Like [copyLinks], but each link keeps its place in its note. One to a note that links to [to] already stays, for [deleteLinksTo]. */
    @Query("UPDATE OR IGNORE note_links SET targetId = :to WHERE kind = :kind AND targetId = :from")
    suspend fun moveLinks(kind: String, from: String, to: String)

    /** [moveLinks] in one note. */
    @Query("UPDATE OR IGNORE note_links SET targetId = :to WHERE noteId = :noteId AND kind = :kind AND targetId = :from")
    suspend fun moveLinkIn(noteId: String, kind: String, from: String, to: String)

    @Query("DELETE FROM note_links WHERE noteId IN (:ids)")
    suspend fun deleteLinks(ids: List<String>)

    @Query("DELETE FROM note_links WHERE noteId = :noteId AND kind = :kind AND targetId = :targetId")
    suspend fun deleteLink(noteId: String, kind: String, targetId: String)

    @Query("SELECT * FROM note_words ORDER BY rowid")
    suspend fun words(): List<NoteWordEntity>

    @Query("SELECT entryId FROM note_words WHERE noteId = :noteId ORDER BY rowid")
    fun observeWords(noteId: String): Flow<List<String>>

    @Query("SELECT * FROM note_words WHERE noteId IN (:ids) ORDER BY rowid")
    suspend fun wordsOf(ids: List<String>): List<NoteWordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addWords(words: List<NoteWordEntity>)

    /** Together with [deleteWordFromAll], moves a word's place in every note to another entry. */
    @Query("INSERT OR IGNORE INTO note_words (noteId, entryId, addedAt) SELECT noteId, :to, addedAt FROM note_words WHERE entryId = :from")
    suspend fun copyWord(from: String, to: String)

    @Query("DELETE FROM note_words WHERE entryId = :entryId")
    suspend fun deleteWordFromAll(entryId: String)

    @Query("SELECT * FROM note_words WHERE entryId = :entryId ORDER BY rowid")
    suspend fun wordsNaming(entryId: String): List<NoteWordEntity>

    /** Like [copyWord], but the word keeps its place in each note. In one that has [to] already it stays, for [deleteWordFromAll]. */
    @Query("UPDATE OR IGNORE note_words SET entryId = :to WHERE entryId = :from")
    suspend fun moveWord(from: String, to: String)

    /** [moveWord] in one note. */
    @Query("UPDATE OR IGNORE note_words SET entryId = :to WHERE noteId = :noteId AND entryId = :from")
    suspend fun moveWordIn(noteId: String, from: String, to: String)

    /**
     * Those of [ids], which are entries', that a free note holds as a word or that had a note, since deleted.
     * [ids] is there once, because each use counts towards the 999 values that Android 11 allows.
     */
    @Query("SELECT id FROM (SELECT entryId AS id FROM note_words UNION SELECT id FROM deleted_notes) WHERE id IN (:ids)")
    suspend fun presentAmong(ids: List<String>): List<String>

    @Query("DELETE FROM note_words WHERE noteId IN (:ids)")
    suspend fun deleteWords(ids: List<String>)

    @Query("DELETE FROM note_words WHERE noteId = :noteId AND entryId = :entryId")
    suspend fun deleteWord(noteId: String, entryId: String)

    @Query("SELECT * FROM note_versions")
    suspend fun versions(): List<NoteVersionEntity>

    @Query("SELECT * FROM note_versions WHERE noteId IN (:ids)")
    suspend fun versionsOf(ids: List<String>): List<NoteVersionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVersions(versions: List<NoteVersionEntity>)

    @Query("DELETE FROM note_versions WHERE noteId IN (:ids)")
    suspend fun deleteVersions(ids: List<String>)

    @Query("SELECT * FROM deleted_notes")
    suspend fun deleted(): List<DeletedNoteEntity>

    @Query("SELECT deletedAt FROM deleted_notes WHERE id = :id")
    suspend fun deletedAt(id: String): Long?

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
