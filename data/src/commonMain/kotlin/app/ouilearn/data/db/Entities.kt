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

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Memory

/**
 * Stored by name in the database and by key in backups, so never rename one. [Listening] plays the
 * French and asks what it means; a word only gets it once another direction of it has started.
 */
enum class Direction(val key: String) {
    Recognition("fr_en"),
    Production("en_fr"),
    Listening("audio_fr"),
}

enum class Flag { None, Shaky, Mastered, Ignored }

// Version 5 also had an index on searchText. Nothing searched with it (Browse matches in memory), and
// it took a tenth of a fresh database; version 6 drops it.
@Entity(
    tableName = "entries",
    indices = [Index("level"), Index("type")],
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
    /** Where the card comes in the recommended order of new cards ([app.ouilearn.core.deck.Entry.place]). */
    val place: Int? = null,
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
    /** Cards that answers took past their first steps: in review, or being learned again. */
    val learnedCards: Int,
    val totalCards: Int,
    /** Above 0 when the learner added the word on purpose, which also includes a word from the region they don't study. */
    val priority: Int = 0,
) {
    /** The learner knows the word: the rule of [CardDao.knownAmong], for a row already read. */
    val known: Boolean get() = flagRank == 2 || flagRank == 0 && learnedCards > 0
}

/** Reviews per quarter hour; [day] is the quarter-hour number since the epoch. Local days are worked out in Kotlin, where time zones are known. */
data class DayCount(val day: Long, val count: Int, val millis: Long)

/** When a card is due. It is [busy] when another card of its word was answered today or is in its steps, so that it waits until tomorrow. */
data class Upcoming(val entryId: String, val due: Long, val busy: Boolean)

@Entity(tableName = "entry_topics", primaryKeys = ["topic", "entryId"], indices = [Index("entryId")])
data class EntryTopicEntity(val topic: String, val entryId: String)

/** The learner's own note on any card, bundled or custom. Kept apart from content so deck updates never touch it. */
@Entity(tableName = "notes")
data class NoteEntity(@PrimaryKey val entryId: String, val text: String, val updatedAt: Long)

data class TermGloss(val id: String, val term: String, val gloss: String, val gender: String?)

/** The learner's words at a glance, for the top of Browse: those begun but not known yet, known, and marked Not sure, and their own cards. */
data class WordCounts(val learning: Int, val known: Int, val unsure: Int, val own: Int)

/** An easier word in the list the learner picks from. */
data class EasyWord(val id: String, val term: String, val gloss: String, val level: String)

/**
 * A word of an easier level, for the order they are sorted in. [elsewhere] is true for a word of the region the
 * learner doesn't study first, and [phrase] for a card of the core deck.
 */
data class EasierWord(val id: String, val type: String, val elsewhere: Boolean, val phrase: Boolean, val topic: String?, val untouched: Boolean)

/** An entry's id and its full json, for work that reads one field of every entry. */
data class EntryJson(val id: String, val json: String)

/** A deck entry as the word finder needs it. [pos] is its part of speech with some of what follows it in the json, or null when it has none, and [formsIn] the json of a term of several words that has a feminine or a variant. */
data class MarkRow(val id: String, val term: String, val gloss: String, val level: String, val region: String, val pos: String?, val formsIn: String?)

/** An expression, a construction, or a linking word, for the words it is made of. */
data class PhraseRow(val id: String, val term: String, val type: String)

data class TopicCount(val topic: String, val total: Int, val started: Int)

/** How long an answer to a card took, and the state the card was in before it. */
data class AnswerTime(val entryId: String, val direction: Direction, val reviewedAt: Long, val stateBefore: String, val durationMs: Long)

/** How many [words] of [topic] were answered. */
data class TopicWords(val topic: String, val words: Int)

/** Entries of a CEFR level that are started, or left to start, counting the core deck's expressions and idioms ([phrase]) apart from other words. */
data class StartedCount(val level: String, val phrase: Boolean, val count: Int)

/** What the learner asked for and has yet to come: words not met yet ([unmet]), words that come [back] in another direction, and [sentences]. */
data class AskedCount(val unmet: Int, val back: Int, val sentences: Int)

/** Words started out of total words at a CEFR level. */
data class LevelCount(val level: String, val total: Int, val started: Int)

/**
 * The words of a CEFR level: those [learned] in study, those [marked] I know it, those in their first
 * steps ([learning]), and those marked Not sure ([unsure]). Those [ignored] aren't in the [total]. Of the [marked] ones, [smallWords] are
 * cards for « je », « avec », and the like, which an update can have marked ([app.ouilearn.data.KnownSmallWords]).
 */
data class LevelProgress(val level: String, val total: Int, val learned: Int, val marked: Int, val learning: Int, val unsure: Int, val ignored: Int, val smallWords: Int = 0) {
    val known: Int get() = learned + marked
}

/** A word the learner knows and when it was learned, as epoch milliseconds. */
data class LearnedAt(val id: String, val at: Long)

/** A word the learner keeps forgetting, with how many times it was answered "Again". */
data class HardWord(val id: String, val term: String, val gloss: String, val misses: Int)
