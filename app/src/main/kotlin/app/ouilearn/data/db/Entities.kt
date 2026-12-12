/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Memory

enum class Direction(val key: String) {
    Recognition("fr_en"),
    Production("en_fr");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: Recognition
    }
}

enum class Flag { None, Shaky, Mastered, Ignored }

@Entity(
    tableName = "entries",
    indices = [Index("level"), Index("type"), Index("searchText")],
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val deck: String,
    val type: String,
    val level: String,
    val term: String,
    val gloss: String,
    val gender: String?,
    val region: String,
    val rank: Int?,
    val searchText: String,
    val json: String,
    val custom: Boolean,
    val updatedAt: Long,
)

@Entity(
    tableName = "cards",
    primaryKeys = ["entryId", "direction"],
    indices = [Index("due"), Index("state"), Index("introducedAt")],
)
data class CardEntity(
    val entryId: String,
    val direction: Direction,
    val state: CardState = CardState.New,
    val step: Int = 0,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val due: Long = 0L,
    val lastReview: Long? = null,
    val reps: Int = 0,
    val lapses: Int = 0,
    val flag: Flag = Flag.None,
    val introducedAt: Long? = null,
    val priority: Int = 0,
) {
    fun memory() = Memory(state, step, stability, difficulty, due, lastReview, reps, lapses)

    fun withMemory(m: Memory) = copy(
        state = m.state, step = m.step, stability = m.stability, difficulty = m.difficulty,
        due = m.due, lastReview = m.lastReview, reps = m.reps, lapses = m.lapses,
    )
}

@Entity(
    tableName = "reviews",
    indices = [Index("reviewedAt"), Index("entryId")],
)
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val direction: Direction,
    val reviewedAt: Long,
    val rating: Int,
    val stateBefore: CardState,
    val intervalMinutes: Long,
    val durationMs: Long,
)

data class EntryRow(
    val id: String,
    val term: String,
    val gloss: String,
    val gender: String?,
    val level: String,
    val type: String,
    val region: String,
    val custom: Boolean,
    val searchText: String,
    /** Kept out of lists until searched for: see Entry.unlisted. */
    val unlisted: Boolean,
    val flagRank: Int,
    val newCards: Int,
    val learningCards: Int,
    val totalCards: Int,
)

/** Reviews per quarter hour; [day] is the quarter-hour number since the epoch. Local days are worked out in Kotlin, where time zones are known. */
data class DayCount(val day: Long, val count: Int, val millis: Long)

@Entity(tableName = "entry_topics", primaryKeys = ["topic", "entryId"], indices = [Index("entryId")])
data class EntryTopicEntity(val topic: String, val entryId: String)

/** The learner's own note on any card, bundled or custom. Kept apart from content so deck updates never touch it. */
@Entity(tableName = "notes")
data class NoteEntity(@PrimaryKey val entryId: String, val text: String, val updatedAt: Long)

data class TermGloss(val id: String, val term: String, val gloss: String)

/** An easier word in the list the learner picks from. */
data class EasyWord(val id: String, val term: String, val gloss: String, val level: String)

/** A deck entry as the word finder needs it: the full json carries the part of speech. */
data class MarkRow(val id: String, val term: String, val gloss: String, val level: String, val region: String, val json: String)

data class TopicCount(val topic: String, val total: Int, val started: Int)

/** Words started out of total words at a CEFR level, for the Progress screen. */
data class LevelCount(val level: String, val total: Int, val started: Int)

/** A word the learner keeps forgetting, with how many times it was answered "Again". */
data class HardWord(val id: String, val term: String, val gloss: String, val misses: Int)
