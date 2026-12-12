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

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Upsert
    suspend fun upsert(entries: List<EntryEntity>)

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun get(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE id = :id")
    fun observe(id: String): Flow<EntryEntity?>

    @Query("SELECT * FROM entries WHERE id IN (:ids)")
    suspend fun getAll(ids: List<String>): List<EntryEntity>

    @Query("SELECT * FROM entries ORDER BY level, COALESCE(rank, 999999), term")
    suspend fun all(): List<EntryEntity>

    @Query("SELECT id, term, gloss FROM entries")
    suspend fun glosses(): List<TermGloss>

    /** Every entry, the learner's own cards included, light: what the app needs to find words in a text. */
    @Query("SELECT id, term, gloss, level, region, json FROM entries")
    suspend fun markWords(): List<MarkRow>

    /** Entries with variants: the only ones whose term can change with the learner's region. */
    @Query("SELECT * FROM entries WHERE json LIKE '%\"variants\"%'")
    suspend fun withVariants(): List<EntryEntity>

    /** Entries tagged with communicative situations (Say it). */
    @Query("SELECT * FROM entries WHERE json LIKE '%\"uses\"%'")
    suspend fun withUses(): List<EntryEntity>

    /** Plain masculine or feminine words, most frequent first, for the le or la trainer. */
    @Query(
        """
        SELECT * FROM entries e
        WHERE type = 'Word' AND gender IN ('Masculine', 'Feminine') AND level IN (:levels) AND NOT ($UNLISTED)
        ORDER BY COALESCE(rank, 999999), term
        """,
    )
    suspend fun gendered(levels: List<String>): List<EntryEntity>

    /** Verbs at the given levels, most frequent first, for Conjugation practice. */
    @Query(
        """
        SELECT * FROM entries e
        WHERE type = 'Word' AND json LIKE '%"pos":"verbe%' AND level IN (:levels) AND NOT ($UNLISTED)
        ORDER BY COALESCE(rank, 999999), term
        """,
    )
    suspend fun verbs(levels: List<String>): List<EntryEntity>

    /** Words with no gender: adjectives, verbs and adverbs. */
    @Query("SELECT DISTINCT term FROM entries WHERE type = 'Word' AND gender IS NULL")
    suspend fun ungenderedTerms(): List<String>

    @Query("SELECT * FROM entries WHERE custom = 1")
    suspend fun custom(): List<EntryEntity>

    /** Only the IDs, for work that would otherwise load every entry's JSON just to read its ID. */
    @Query("SELECT id FROM entries")
    suspend fun allIds(): List<String>

    @Query("SELECT id FROM entries WHERE deck = :deck")
    suspend fun idsInDeck(deck: String): List<String>

    @Query("DELETE FROM entries WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("DELETE FROM entries WHERE custom = 1")
    suspend fun deleteCustom()

    @Query(
        """
        SELECT e.id, e.term, e.gloss, e.gender, e.level, e.type, e.region, e.custom, e.searchText, ($UNLISTED) AS unlisted,
            COALESCE(MAX(CASE c.flag WHEN 'Ignored' THEN 3 WHEN 'Mastered' THEN 2 WHEN 'Shaky' THEN 1 ELSE 0 END), 0) AS flagRank,
            COALESCE(SUM(CASE WHEN c.state = 'New' THEN 1 ELSE 0 END), 0) AS newCards,
            COALESCE(SUM(CASE WHEN c.state IN ('Learning', 'Relearning') THEN 1 ELSE 0 END), 0) AS learningCards,
            COUNT(c.entryId) AS totalCards
        FROM entries e LEFT JOIN cards c ON c.entryId = e.id
        GROUP BY e.id
        ORDER BY e.level, COALESCE(e.rank, 999999), e.term COLLATE NOCASE
        """
    )
    fun observeRows(): Flow<List<EntryRow>>
}

/**
 * True for an entry the decks keep out of every list (profanity, the letter a). It is stored in the
 * entry's JSON only when true, so the test needs no column of its own. A learner who adds one on
 * purpose (priority above 0) or has already started it still gets it.
 */
private const val UNLISTED = """e.json LIKE '%"unlisted":true%'"""

/**
 * True when the other direction of card `c`'s word, in a direction being studied, is in its learning
 * steps or was reviewed since `:dayStart`. A direction the learner doesn't study never holds a card back.
 */
private const val SIBLING_BUSY = """
    SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction AND s.direction IN (:directions)
        AND (s.state IN ('Learning', 'Relearning') OR s.lastReview >= :dayStart)
"""

@Dao
interface CardDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(cards: List<CardEntity>)

    @Upsert
    suspend fun upsert(card: CardEntity)

    @Query("SELECT COUNT(*) FROM cards")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(cards: List<CardEntity>)

    @Query("SELECT * FROM cards WHERE entryId = :entryId")
    suspend fun forEntry(entryId: String): List<CardEntity>

    @Query("SELECT * FROM cards WHERE entryId IN (:entryIds)")
    suspend fun forEntries(entryIds: List<String>): List<CardEntity>

    /** Entry IDs already started, flagged, or prioritised in the main FSRS queue. */
    @Query("SELECT DISTINCT entryId FROM cards WHERE priority > 0 OR state != 'New' OR flag != 'None'")
    fun observeInQueue(): Flow<List<String>>

    /** Cards with any progress, flag or priority: the only ones a backup needs to export. */
    @Query("SELECT * FROM cards WHERE state != 'New' OR flag != 'None' OR priority != 0")
    suspend fun touched(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE entryId = :entryId")
    fun observeForEntry(entryId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards")
    suspend fun all(): List<CardEntity>

    @Query("DELETE FROM cards WHERE entryId IN (:ids)")
    suspend fun deleteFor(ids: List<String>)

    @Query("DELETE FROM cards")
    suspend fun deleteAll()

    @Query("SELECT entryId FROM cards WHERE entryId IN (:ids) AND (state != 'New' OR flag != 'None' OR priority != 0)")
    suspend fun touchedAmong(ids: List<String>): List<String>

    /** Which of [ids] have cards at all. */
    @Query("SELECT DISTINCT entryId FROM cards WHERE entryId IN (:ids)")
    suspend fun presentAmong(ids: List<String>): List<String>

    @Query("UPDATE cards SET priority = :priority WHERE entryId = :entryId")
    suspend fun setPriority(entryId: String, priority: Int)

    /** Entries the learner has started studying or marked as known, among [ids]. */
    @Query("SELECT DISTINCT entryId FROM cards WHERE entryId IN (:ids) AND (state != 'New' OR flag = 'Mastered')")
    suspend fun knownAmong(ids: List<String>): List<String>

    @Query("SELECT DISTINCT entryId FROM cards WHERE state != 'New' OR flag = 'Mastered'")
    fun observeKnownIds(): Flow<List<String>>

    /** Every easier word not sorted yet, light enough to list them all and pick by hand. */
    @Query(
        """
        SELECT e.id AS id, e.term AS term, e.gloss AS gloss, e.level AS level FROM entries e
        WHERE e.level < :below AND e.deck IN (:decks) AND e.region IN (:regions)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND (c.state != 'New' OR c.flag != 'None' OR c.priority != 0))
            AND NOT ($UNLISTED)
        ORDER BY e.level, e.deck != 'core', COALESCE(e.rank, 999999), e.id
        """
    )
    suspend fun untriagedWords(below: String, decks: List<String>, topics: List<String>, regions: List<String>): List<EasyWord>

    @Query(
        """
        SELECT e.id FROM entries e
        WHERE e.level < :below AND e.deck IN (:decks) AND e.region IN (:regions)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND (c.state != 'New' OR c.flag != 'None' OR c.priority != 0))
            AND NOT ($UNLISTED)
        ORDER BY e.level, e.deck != 'core', COALESCE(e.rank, 999999), e.id
        LIMIT :limit
        """
    )
    suspend fun untriaged(below: String, decks: List<String>, topics: List<String>, regions: List<String>, limit: Int): List<String>

    @Query(
        """
        SELECT COUNT(*) FROM entries e
        WHERE e.level < :below AND e.deck IN (:decks) AND e.region IN (:regions)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND (c.state != 'New' OR c.flag != 'None' OR c.priority != 0))
            AND NOT ($UNLISTED)
        """
    )
    fun observeUntriaged(below: String, decks: List<String>, topics: List<String>, regions: List<String>): Flow<Int>

    @Query("UPDATE cards SET flag = :flag WHERE entryId = :entryId")
    suspend fun setFlag(entryId: String, flag: Flag)

    /**
     * Review cards due by [until], oldest first. Cards in their learning steps come from [learning].
     *
     * One direction of a word per day: a card waits while the word's other direction is in its
     * learning steps or was already reviewed since [dayStart], since « chat » just before "cat"
     * would give the answer away. It comes up on a later day instead. Words from a region the learner
     * doesn't study, and words kept out of the lists (profanity), only come back if they added them on
     * purpose (priority above 0), as in [fresh].
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state = 'Review' AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due <= :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND (:topic IS NULL OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic = :topic))
            AND NOT EXISTS ($SIBLING_BUSY)
        ORDER BY c.due
        LIMIT :limit
        """
    )
    suspend fun due(
        until: Long,
        dayStart: Long,
        directions: List<String>,
        regions: List<String>,
        includeMastered: Boolean,
        topic: String?,
        limit: Int,
    ): List<CardEntity>

    /** How many words [due] would offer, at most one card each. The daily review limit is applied by the caller. */
    @Query(
        """
        SELECT COUNT(DISTINCT c.entryId) FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state = 'Review' AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due <= :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND NOT EXISTS ($SIBLING_BUSY)
        """
    )
    fun observeDueWordCount(until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<Int>

    /**
     * Cards in their learning or relearning steps that are due by [until]. Never limited: a card
     * left halfway through its steps would otherwise wait until tomorrow.
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state IN ('Learning', 'Relearning') AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due <= :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND (:topic IS NULL OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic = :topic))
        ORDER BY c.due
        """
    )
    suspend fun learning(until: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean, topic: String?): List<CardEntity>

    /** How many cards [learning] would return. */
    @Query(
        """
        SELECT COUNT(*) FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state IN ('Learning', 'Relearning') AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due <= :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
        """
    )
    fun observeLearningCount(until: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<Int>

    /**
     * New cards for a session. A word the learner added on purpose (from a lesson, a text, a
     * situation or the sorting screen, so its priority is above 0) skips the level, type, region,
     * deck and topic filters: it was asked for, so it must come even if it's an Arts and culture word
     * with that topic not focused, or a Québec word for a learner in France.
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state = 'New' AND c.flag = 'None' AND c.direction IN (:directions)
            AND CASE WHEN :topic IS NULL THEN c.priority > 0 OR (e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions)
                    AND e.deck IN (:decks) AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
                    AND NOT ($UNLISTED))
                ELSE e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions) AND NOT ($UNLISTED)
                    AND EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic = :topic) END
            AND (c.direction = 'Recognition' OR NOT :staggered OR EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction = 'Recognition'
                    AND s.state != 'New' AND s.introducedAt < :dayStart))
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction
                    AND (s.introducedAt >= :dayStart OR s.lastReview >= :dayStart))
        ORDER BY c.priority DESC, CASE WHEN :random THEN RANDOM() ELSE 0 END, e.custom DESC, e.level < :startLevel,
            e.level, NOT EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)),
            e.deck != 'core', COALESCE(e.rank, 999999), e.id, c.direction
        LIMIT :limit
        """
    )
    suspend fun fresh(
        directions: List<String>,
        levels: List<String>,
        types: List<String>,
        regions: List<String>,
        decks: List<String>,
        topics: List<String>,
        topic: String?,
        startLevel: String,
        staggered: Boolean,
        dayStart: Long,
        random: Boolean,
        limit: Int,
    ): List<CardEntity>

    /**
     * How many words [fresh] could introduce today, by the same rules, so Today and the widget never
     * offer new cards that a session then can't find. A word counts once, as a session takes one
     * direction of it a day.
     */
    @Query(
        """
        SELECT COUNT(DISTINCT c.entryId) FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state = 'New' AND c.flag = 'None' AND c.direction IN (:directions)
            AND (c.priority > 0 OR (e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions) AND e.deck IN (:decks)
                AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
                AND NOT ($UNLISTED)))
            AND (c.direction = 'Recognition' OR NOT :staggered OR EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction = 'Recognition'
                    AND s.state != 'New' AND s.introducedAt < :dayStart))
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction
                    AND (s.introducedAt >= :dayStart OR s.lastReview >= :dayStart))
        """
    )
    fun observeFreshCount(
        directions: List<String>,
        levels: List<String>,
        types: List<String>,
        regions: List<String>,
        decks: List<String>,
        topics: List<String>,
        staggered: Boolean,
        dayStart: Long,
    ): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE introducedAt >= :since")
    suspend fun introducedSince(since: Long): Int

    @Query("SELECT COUNT(*) FROM cards c JOIN entries e ON e.id = c.entryId WHERE c.introducedAt >= :since AND e.level < :below")
    suspend fun introducedBelowSince(since: Long, below: String): Int

    @Query("SELECT COUNT(*) FROM cards WHERE introducedAt >= :since")
    fun observeIntroducedSince(since: Long): Flow<Int>

    @Query(
        """
        SELECT c.due FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state != 'New' AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND c.due < :until
        """
    )
    fun observeUpcoming(until: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<List<Long>>

    @Query("SELECT state, flag, stability FROM cards")
    fun observeMaturity(): Flow<List<CardMaturity>>

    @Query(
        """
        SELECT e.level AS level, COUNT(DISTINCT e.id) AS total,
            COUNT(DISTINCT CASE WHEN c.state != 'New' OR c.flag = 'Mastered' THEN e.id END) AS started
        FROM entries e
        LEFT JOIN cards c ON c.entryId = e.id
        WHERE e.region IN (:regions) AND e.deck != 'topics'
            AND (NOT ($UNLISTED) OR EXISTS (SELECT 1 FROM cards s WHERE s.entryId = e.id AND (s.state != 'New' OR s.flag = 'Mastered' OR s.priority > 0)))
        GROUP BY e.level
        ORDER BY e.level
        """
    )
    fun observeLevelProgress(regions: List<String>): Flow<List<LevelCount>>
}

data class CardMaturity(val state: String, val flag: String, val stability: Double)

@Dao
interface ReviewDao {
    @Insert
    suspend fun insert(review: ReviewEntity): Long

    @Insert
    suspend fun insertAll(reviews: List<ReviewEntity>)

    @Query("DELETE FROM reviews WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reviews")
    suspend fun deleteAll()

    @Query("SELECT * FROM reviews ORDER BY reviewedAt")
    suspend fun all(): List<ReviewEntity>

    /** Which of [ids] have been reviewed. */
    @Query("SELECT DISTINCT entryId FROM reviews WHERE entryId IN (:ids)")
    suspend fun presentAmong(ids: List<String>): List<String>

    /** Files every review of [from] under [to], when an entry's ID changes. */
    @Query("UPDATE reviews SET entryId = :to WHERE entryId = :from")
    suspend fun move(from: String, to: String)

    /** Reviews of cards that had graduated, which is what the daily review limit counts. */
    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND stateBefore = 'Review'")
    suspend fun countGraduatedSince(since: Long): Int

    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND stateBefore = 'Review'")
    fun observeGraduatedSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since")
    fun observeCountSince(since: Long): Flow<Int>

    @Query(
        """
        SELECT reviewedAt / 900000 AS day, COUNT(*) AS count, SUM(durationMs) AS millis
        FROM reviews GROUP BY day ORDER BY day
        """
    )
    fun observeQuarterHours(): Flow<List<DayCount>>

    /** Reviews of words in any of [topics], so Stars and points can show topics apart from other reviews. */
    @Query("SELECT COUNT(*) FROM reviews WHERE entryId IN (SELECT entryId FROM entry_topics WHERE topic IN (:topics))")
    fun observeTopicReviews(topics: List<String>): Flow<Int>

    @Query("SELECT * FROM reviews WHERE entryId = :entryId ORDER BY reviewedAt DESC")
    fun observeForEntry(entryId: String): Flow<List<ReviewEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND stateBefore = 'Review'
        """
    )
    fun observeMatureReviews(since: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND stateBefore = 'Review' AND rating > 1
        """
    )
    fun observeMaturePasses(since: Long): Flow<Int>

    /**
     * Words forgotten at least twice since [since], most often first, leaving out words set aside.
     * Only a word that had been learned can be forgotten: "Again" during a new word's first steps
     * is still learning it, and doesn't count.
     */
    @Query(
        """
        SELECT e.id AS id, e.term AS term, e.gloss AS gloss, COUNT(*) AS misses
        FROM reviews r JOIN entries e ON e.id = r.entryId
        WHERE r.reviewedAt >= :since AND r.rating = 1 AND r.stateBefore = 'Review'
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = r.entryId AND c.flag = 'Ignored')
        GROUP BY e.id
        HAVING COUNT(*) >= 2
        ORDER BY misses DESC, MAX(r.reviewedAt) DESC
        LIMIT :limit
        """
    )
    fun observeHardWords(since: Long, limit: Int): Flow<List<HardWord>>
}

@Dao
interface NoteDao {
    @Query("SELECT text FROM notes WHERE entryId = :entryId")
    fun observe(entryId: String): Flow<String?>

    @Query("SELECT * FROM notes WHERE entryId IN (:ids)")
    suspend fun forEntries(ids: List<String>): List<NoteEntity>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Upsert
    suspend fun upsert(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE entryId = :entryId")
    suspend fun delete(entryId: String)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface TopicDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(rows: List<EntryTopicEntity>)

    @Query("DELETE FROM entry_topics")
    suspend fun clearAll()

    @Query("DELETE FROM entry_topics WHERE entryId = :entryId")
    suspend fun removeEntry(entryId: String)

    @Query(
        """
        SELECT t.topic AS topic, COUNT(DISTINCT t.entryId) AS total,
            COUNT(DISTINCT CASE WHEN c.state != 'New' OR c.flag != 'None' THEN t.entryId END) AS started
        FROM entry_topics t
        JOIN entries e ON e.id = t.entryId
        LEFT JOIN cards c ON c.entryId = t.entryId
        WHERE e.region IN (:regions)
        GROUP BY t.topic
        """
    )
    fun observeCounts(regions: List<String>): Flow<List<TopicCount>>

    @Query(
        """
        SELECT e.id, e.term, e.gloss, e.gender, e.level, e.type, e.region, e.custom, e.searchText, ($UNLISTED) AS unlisted,
            COALESCE(MAX(CASE c.flag WHEN 'Ignored' THEN 3 WHEN 'Mastered' THEN 2 WHEN 'Shaky' THEN 1 ELSE 0 END), 0) AS flagRank,
            COALESCE(SUM(CASE WHEN c.state = 'New' THEN 1 ELSE 0 END), 0) AS newCards,
            COALESCE(SUM(CASE WHEN c.state IN ('Learning', 'Relearning') THEN 1 ELSE 0 END), 0) AS learningCards,
            COUNT(c.entryId) AS totalCards
        FROM entry_topics t
        JOIN entries e ON e.id = t.entryId
        LEFT JOIN cards c ON c.entryId = e.id
        WHERE t.topic = :topic AND e.region IN (:regions)
        GROUP BY e.id
        ORDER BY e.level, COALESCE(e.rank, 999999), e.term COLLATE NOCASE
        """
    )
    fun observeEntries(topic: String, regions: List<String>): Flow<List<EntryRow>>
}
