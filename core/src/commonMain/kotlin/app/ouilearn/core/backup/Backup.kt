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

package app.ouilearn.core.backup

import app.ouilearn.core.deck.Entry
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/**
 * Everything a learner has done, in the form that moves between devices and versions of the app.
 * docs/DATA.md describes each field and the rules for changing the format: fields are only added,
 * always with a default, so a backup from any earlier version still loads; the version goes up only
 * for a change older versions could not read safely, which they then refuse ([versionFor]).
 *
 * Times are milliseconds since 1970-01-01 UTC. IDs are the content IDs from the decks (see
 * `IdChanges`) or, for the learner's own cards, "user-" and a random UUID.
 */
@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val createdAt: Long,
    /** The version name of the app that wrote the backup, for troubleshooting. */
    val appVersion: String,
    /** Cards that are not new, or are flagged or prioritised. A card that isn't listed is new. */
    val cards: List<BackupCard>,
    /** Every review, oldest first. */
    val reviews: List<BackupReview>,
    /** The learner's own cards, in the deck file format. */
    val customEntries: List<Entry> = emptyList(),
    /** Settings by their stored key; sets are comma-separated. Device-only settings are left out. */
    val settings: Map<String, String> = emptyMap(),
    /** The learner's notes, by entry ID. */
    val notes: Map<String, String> = emptyMap(),
    /** Each lesson's best run. Missing from backups made before 0.3.0. */
    val lessons: List<BackupLesson> = emptyList(),
    /** Entry IDs of the nouns missed in Le or la, to bring back. Missing from backups made before 0.4.0. */
    val genderMissed: List<String> = emptyList(),
    /**
     * The practice counts behind the optional points and stars. Missing from backups made before
     * 1.0.0-rc.11; restoring one of those leaves the device's counts as they are.
     */
    val activity: BackupActivity? = null,
    /**
     * Lessons the learner marked as done (true) or not done (false) by hand, over what their runs
     * say. Missing from backups made before 1.0.0-rc.12.
     */
    val lessonMarks: Map<String, Boolean> = emptyMap(),
    // Written only once there are any, so other backups read exactly as before.
    /** When each of the [lessonMarks] was made. Those made before 2.0.0 aren't in it. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val lessonMarkDates: Map<String, Long> = emptyMap(),
    /** When each of the [notes] was last changed, by entry ID. Missing from backups made before 2.0.0. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val noteDates: Map<String, BackupNoteDate> = emptyMap(),
    /** The learner's notes that aren't on one word. A backup with any has [VERSION_WITH_FREE_NOTES]. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val freeNotes: List<BackupNote> = emptyList(),
    /**
     * What the learner chose in each trainer, by the name of the store that keeps it, as text under its keys
     * like [settings]. A trainer they never set up isn't in it. Null in a backup made before 2.3.0, and
     * restoring one of those leaves the device's choices as they are.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val trainers: Map<String, Map<String, String>>? = null,
    /**
     * Entry IDs of the sentences of finished lessons that the learner took out of their cards. A restore adds
     * the other sentences of those lessons. Missing from backups made before 2.3.0.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val sentencesOut: List<String> = emptyList(),
) {
    companion object {
        const val FORMAT = "ouilearn-backup"

        /** What every version since 0.1.0 reads. */
        const val VERSION = 1

        /**
         * A backup with free notes, from 2.0.0. An earlier version would restore it without them and say
         * nothing, and its next automatic backup wouldn't have them either, so it has to refuse it.
         */
        const val VERSION_WITH_FREE_NOTES = 2

        /** The newest format this version reads. */
        const val NEWEST_VERSION = VERSION_WITH_FREE_NOTES

        /** The version to write: the lowest that is safe, so a backup without free notes opens in every earlier app. */
        fun versionFor(freeNotes: List<BackupNote>): Int = if (freeNotes.isEmpty()) VERSION else VERSION_WITH_FREE_NOTES
    }
}

/** When a note was last changed, and the earlier versions of it that it grew from; see `NoteMerge`. */
@Serializable
data class BackupNoteDate(val updatedAt: Long, val versions: List<Long> = emptyList())

/** A note of the learner's that isn't on one word. */
@Serializable
data class BackupNote(
    /** "note-" and a random UUID. A second copy, kept when two devices changed the same note, adds ".2". */
    val id: String,
    val title: String = "",
    val text: String = "",
    /** The name of a `NoteKind`. */
    val kind: String = "Written",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** As in [BackupNoteDate]. */
    val versions: List<Long> = emptyList(),
    val links: List<BackupNoteLink> = emptyList(),
    /** The words added to the learner's cards from this note. */
    val words: List<BackupNoteWord> = emptyList(),
)

/** A page a note belongs to. */
@Serializable
data class BackupNoteLink(
    /** The name of a `NoteLinkKind`. */
    val kind: String,
    /** The ID of the lesson, text, situation, mistake or entry, or the name of the tense. */
    val targetId: String,
)

@Serializable
data class BackupNoteWord(val entryId: String, val addedAt: Long = 0)

/** One direction of one entry: its FSRS memory state, flag and priority. */
@Serializable
data class BackupCard(
    val entryId: String,
    /** "fr_en" (see the French, answer in English) or "en_fr". */
    val direction: String,
    /** New, Learning, Review or Relearning. */
    val state: String,
    /** The learning or relearning step the card is on. */
    val step: Int,
    val stability: Double,
    val difficulty: Double,
    val due: Long,
    val lastReview: Long?,
    val reps: Int,
    val lapses: Int,
    /** None, Shaky, Mastered or Ignored. */
    val flag: String,
    /** When the learner first studied the card; null until then. It counts against that day's new cards. */
    val introducedAt: Long?,
    /** Above 0 when the learner asked for the word: it skips the filters and comes first among new cards. */
    val priority: Int = 0,
)

@Serializable
data class BackupReview(
    val entryId: String,
    val direction: String,
    val reviewedAt: Long,
    /** 1 Again, 2 Hard, 3 Good, 4 Easy. */
    val rating: Int,
    /** The card's state just before this review. */
    val stateBefore: String,
    /** The interval the review gave, in minutes. */
    val intervalMinutes: Long,
    /** How long the learner took to answer. */
    val durationMs: Long,
)

@Serializable
data class BackupLesson(
    val id: String,
    /** The best run: right answers out of [total]. */
    val correct: Int,
    val total: Int,
    val runs: Int = 1,
    val lastRun: Long = 0,
    /** When the first run good enough to finish the lesson ended. Null if there was none, or it was before 2.0.0. */
    val doneAt: Long? = null,
    /** The points of an earlier best run that gave more than this one, from 2.3.0. 0 without one. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val points: Int = 0,
)

/** What the learner has done outside FSRS reviews and lessons, counted for points and stars. */
@Serializable
data class BackupActivity(
    /** IDs of the reading passages finished. */
    val readingsDone: List<String> = emptyList(),
    /** Right answers in Le or la. */
    val genderRight: Int = 0,
    /** Rounds finished in Common mistakes. */
    val mistakeDrills: Int = 0,
    /** Rounds finished in Situations. */
    val situationDrills: Int = 0,
    /** Right answers in Conjugation practice, first try only. */
    val conjugationRight: Int = 0,
    /** Study days (epoch days) on which the whole routine was done. */
    val routineDays: List<Long> = emptyList(),
    // The phrase trainers' counts are written only once there is one, so a backup from a learner
    // who never used them reads exactly as before.
    /** Right answers in the Expressions and idioms trainer, first try only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val expressionsRight: Int = 0,
    /** Right answers in the Constructions trainer, first try only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val constructionsRight: Int = 0,
    /** Right answers in the Linking words trainer, first try only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val linkingRight: Int = 0,
    /** Right answers in Small words, first try only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val smallWordsRight: Int = 0,
    /** Right answers in Which tense?, first try only. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val whichTenseRight: Int = 0,
    /**
     * Study days (epoch days) on which the daily goal was met, as they happened. Null in a backup
     * made by 1.0.0 or earlier, whose days are worked out from its reviews after a restore.
     */
    val goalDays: List<Long>? = null,
    /** The last study day [goalDays] is complete for; later days are worked out from the reviews. */
    val goalDaysThrough: Long? = null,
    /**
     * Study days (epoch days) on which the routine asked for nothing. Null while they haven't been
     * worked out, as in every backup made before 2.0.0.
     */
    val restDays: List<Long>? = null,
    /** The last study day [restDays] is complete for. The list can hold the day after it. */
    val restDaysThrough: Long? = null,
    /** When each of [readingsDone] was marked as read. Those read before 2.0.0 aren't in it. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val readingDates: Map<String, Long> = emptyMap(),
    /**
     * Whether progress on a word that shared a card with another region's word has been copied to its
     * own card. False in every backup made before 2.0.0, so a restore copies it then.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val cardsSplit: Boolean = false,
    /**
     * Whether the words the learner asked for come before those of a list. False in every backup made
     * before 2.1.0, which has one priority for both, so a restore puts them first then.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val asksRaised: Boolean = false,
    /**
     * Whether the cards for small words (« je », « avec ») have been marked known for a learner above A1.
     * False in every backup made before 2.3.0, which has none of them, so a restore marks them then.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val smallWordsKnown: Boolean = false,
    /**
     * How many of the cards that taught two phrases have had their progress copied to the card of the
     * second one (`IdChanges.pairs`). 0 in every backup made before 2.1.1, so a restore copies it then.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val pairsSplit: Int = 0,
)
