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
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Everything a learner has done, in the form that moves between devices and versions of the app.
 * docs/DATA.md describes each field and the rules for changing the format: fields are only added,
 * always with a default, so a backup from any earlier version still loads; [VERSION] goes up only
 * for a change older versions could not read safely, which they then refuse.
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
) {
    companion object {
        const val FORMAT = "ouilearn-backup"
        const val VERSION = 1
    }
}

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
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val expressionsRight: Int = 0,
    /** Right answers in the Constructions trainer, first try only. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val constructionsRight: Int = 0,
    /** Right answers in the Linking words trainer, first try only. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val linkingRight: Int = 0,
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
)
