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

package app.ouilearn.core.notes

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.progress.IdChanges

/** What a free note holds. Stored by name, so never rename one. */
enum class NoteKind {
    /** Written by the learner. */
    Written,

    /** A sentence or a verb the learner kept: the French is the title, and what explains it the text. */
    Kept,

    /** A text the learner pasted or shared, from a course say. It is theirs to change like any other. */
    Pasted,

    /**
     * A text the learner added to Reading. It is a note only in how it is saved, in the lines that
     * `OwnTextForm` writes, and is never among the learner's notes.
     */
    Text,

    /** A routine in weeks, saved in the lines that `CourseForm` writes, and never among the learner's notes either. */
    Course,
}

/** What a free note can be linked to. Stored by name, so never rename one. A target is a content ID, a `VerbTense` by name, an ending of Le or la, or a word of `grammar.json`. */
enum class NoteLinkKind { Lesson, Reading, Situation, Mistake, Entry, Tense, Ending, GrammarWord }

object NoteLimits {
    /** The longest note the learner can write or paste, and the longest title. */
    const val TEXT = 40_000
    const val TITLE = 200

    /**
     * The longest text and title read from a backup. They are well above what this version writes, so a
     * later one can allow more, and far below the 2 MB at which Android can't read a row any more.
     */
    internal const val TEXT_IN_FILE = 400_000
    internal const val TITLE_IN_FILE = 2_000
}

/** Every free note's id starts with this, and no entry's does. */
const val FREE_NOTE_PREFIX = "note-"

/**
 * The id of the note that keeps [french] from the page [targetId]. It is always the same one, so that a
 * sentence kept on two devices is one note once their backups meet. Its letters come from a hash
 * (FNV-1a), which every platform works out alike.
 */
fun keptNoteId(kind: NoteLinkKind, targetId: String, french: String): String {
    val bytes = "${kind.name}\n$targetId\n${french.trim()}".encodeToByteArray()
    fun hash(start: ULong) = bytes.fold(start) { hash, byte -> (hash xor (byte.toULong() and 0xffuL)) * 0x100000001b3uL }
    return FREE_NOTE_PREFIX + "kept-" + listOf(0xcbf29ce484222325uL, 0x9ae16a3b2f90404fuL).joinToString("") { hash(it).toString(16).padStart(16, '0') }
}

/**
 * One text of a note, the time it was last changed, which tells it from the note's other texts, and
 * the times of the earlier texts it grew from or takes in, as far as they have been in a backup.
 * [updatedAt] is null in a backup made before 2.0.0, which didn't say.
 */
data class NoteText(val text: String, val updatedAt: Long?, val versions: Set<Long> = emptySet(), val title: String = "")

/** All of a learner's notes, as a device or a backup holds them. */
data class LearnerNotes(
    /** The note on each word, by entry ID. */
    val onWords: Map<String, NoteText> = emptyMap(),
    val free: List<BackupNote> = emptyList(),
) {
    /**
     * The same notes with the IDs that content goes by now. Two notes that meet on one word are joined,
     * always under the same time for a backup made at [madeAt], so it is known when it is restored again.
     */
    fun withCurrentIds(ids: IdChanges, madeAt: Long): LearnerNotes {
        val words = LinkedHashMap<String, NoteText>()
        // Notes already on the current IDs first, so what is moved to them comes after.
        for ((id, note) in onWords.entries.sortedBy { ids.entries.isOld(it.key) }) {
            val current = ids.entries.current(id)
            words[current] = words[current]?.let { NoteMerge.onWord(it, note, madeAt) } ?: note
        }
        return LearnerNotes(words, free.map { it.withCurrentIds(ids) })
    }

    /**
     * These notes with those on a card that taught two phrases also on the card of the second one, for
     * the pairs after the first [done]. They are from before the split, and may be about either phrase.
     * Call it before [withCurrentIds], after which the old ID of a card is gone.
     */
    fun withSecondHalves(ids: IdChanges, done: Int): LearnerNotes = ids.pairsAfter(done).fold(this) { notes, (from, to) ->
        val note = from.firstNotNullOfOrNull { notes.onWords[it] }
        LearnerNotes(
            if (note == null || to in notes.onWords) notes.onWords else notes.onWords + (to to note),
            notes.free.map { free ->
                free.copy(
                    links = (free.links + free.links.filter { it.kind == NoteLinkKind.Entry.name && it.targetId in from }.map { it.copy(targetId = to) }).distinct(),
                    words = (free.words + free.words.filter { it.entryId in from }.map { it.copy(entryId = to) }).distinctBy { it.entryId },
                )
            },
        )
    }

    private fun BackupNote.withCurrentIds(ids: IdChanges) = copy(
        links = links.map { it.copy(targetId = ids.linkTarget(it.kind, it.targetId)) }.distinct(),
        words = words.map { it.copy(entryId = ids.entries.current(it.entryId)) }.distinctBy { it.entryId },
    )
}

/** Whether there is nothing in this note, such as one opened and left. It isn't backed up or counted. */
val BackupNote.isBlank: Boolean get() = title.isBlank() && text.isBlank()

/** The current ID of what a note is linked to. */
fun IdChanges.linkTarget(kind: String, id: String): String = when (kind) {
    NoteLinkKind.Entry.name -> entries.current(id)
    NoteLinkKind.Lesson.name -> lessons.current(id)
    NoteLinkKind.Reading.name -> readings.current(id)
    NoteLinkKind.Situation.name -> situations.current(id)
    NoteLinkKind.Mistake.name -> mistakes.current(id)
    else -> id
}

/** When this backup was made, for the notes in it that have no date of their own. */
val Backup.notesMadeAt: Long get() = time(createdAt)

/** The notes in this backup, without what only a damaged or made-up file can hold. */
fun Backup.learnerNotes(): LearnerNotes {
    fun times(all: List<Long>) = all.asSequence().filter { it in 0..LAST_TIME }.toSet()
    fun id(text: String) = text.isNotBlank() && text.length <= ID_LENGTH
    return LearnerNotes(
        onWords = notes.filterValues { it.isNotBlank() }.mapValues { (id, text) ->
            val date = noteDates[id]
            NoteText(text.cut(NoteLimits.TEXT_IN_FILE), date?.let { time(it.updatedAt) }, times(date?.versions.orEmpty()))
        },
        free = freeNotes.asSequence()
            .filter { it.id.startsWith(FREE_NOTE_PREFIX) && id(it.id) && !it.isBlank }
            .distinctBy { it.id }
            .map { note ->
                note.copy(
                    title = note.title.cut(NoteLimits.TITLE_IN_FILE),
                    text = note.text.cut(NoteLimits.TEXT_IN_FILE),
                    kind = note.kind.takeIf(::isKind) ?: NoteKind.Written.name,
                    createdAt = time(note.createdAt),
                    updatedAt = time(note.updatedAt),
                    versions = times(note.versions).sorted(),
                    links = note.links.filter { isKind(it.kind) && id(it.targetId) }.distinct(),
                    words = note.words.filter { id(it.entryId) }.distinctBy { it.entryId }.map { it.copy(addedAt = time(it.addedAt)) },
                )
            }.toList(),
    )
}

private fun time(at: Long) = at.coerceIn(0, LAST_TIME)

/** Whether [name] can be a kind's, one from a later version included: it is kept, though nothing here shows it. */
private fun isKind(name: String) = name.length in 1..40 && name.all { it in 'a'..'z' || it in 'A'..'Z' }

/** The first [length] characters, without half of a character at the end. */
private fun String.cut(length: Int): String =
    if (this.length <= length) this else take(if (this[length - 1].isHighSurrogate()) length - 1 else length)

private const val ID_LENGTH = 200

/** The end of the year 9999. A time past it, from a damaged file, could not be counted up from. */
private const val LAST_TIME = 253_402_300_799_999
