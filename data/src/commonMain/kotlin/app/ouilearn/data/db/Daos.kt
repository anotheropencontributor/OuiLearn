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
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Upsert
    suspend fun upsert(entries: List<EntryEntity>)

    @Update
    suspend fun update(entries: List<EntryEntity>)

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun get(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE id = :id")
    fun observe(id: String): Flow<EntryEntity?>

    @Query("SELECT id FROM entries WHERE id IN (:ids)")
    suspend fun presentAmong(ids: List<String>): List<String>

    @Query("SELECT * FROM entries WHERE id IN (:ids)")
    suspend fun getAll(ids: List<String>): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE term IN (:terms)")
    suspend fun withTerms(terms: List<String>): List<EntryEntity>

    @Query("SELECT * FROM entries ORDER BY level, COALESCE(rank, 999999), term")
    suspend fun all(): List<EntryEntity>

    @Query("SELECT id, term, gloss, gender FROM entries WHERE type != 'Sentence'")
    suspend fun glosses(): List<TermGloss>

    /** Every entry's id and json, unsorted, for Browse's strict accents. */
    @Query("SELECT id, json FROM entries")
    suspend fun allJson(): List<EntryJson>

    /**
     * Every entry, the learner's own cards included, light: what the app needs to find words in a text.
     * Le or la ending rules made into cards (« -ence ») aren't words, so they are left out. Of the json, only
     * the part of speech is read, and all of it for the few terms of several words with a feminine or a variant: the examples
     * and the rest are several times the size of what is needed.
     */
    @Query(
        """
        SELECT id, term, gloss, level, region, CASE WHEN instr(json, '"pos":"') > 0 THEN substr(json, instr(json, '"pos":"') + 7, $POS_LENGTH) END AS pos,
            CASE WHEN (instr(term, ' ') > 0 OR instr(term, '-') > 0) AND (instr(json, '"feminine":') > 0 OR instr(json, '"variants":[{') > 0) THEN json END AS formsIn
        FROM entries WHERE NOT (custom = 1 AND term LIKE '-%') AND type != 'Sentence'
        """,
    )
    suspend fun markWords(): List<MarkRow>

    /** Expressions, constructions, and linking words, the easiest first, without the crude ones no list shows. */
    @Query("SELECT id, term, type FROM entries e WHERE type NOT IN ('Word', 'Sentence') AND NOT ($UNLISTED) ORDER BY level, rowid")
    suspend fun phrases(): List<PhraseRow>

    /** Entries with a feminine: the only ones shown with more than their term. */
    @Query("SELECT * FROM entries WHERE json LIKE '%\"feminine\"%'")
    suspend fun withFeminine(): List<EntryEntity>

    /** Entries with a vulgar or sexual meaning beside their everyday ones: see Entry.explicit. */
    @Query("SELECT id, json FROM entries WHERE json LIKE '%\"explicit\":%'")
    suspend fun withExplicit(): List<EntryJson>

    /** Entries with tags that are neither words nor sentences: the expressions with their families. */
    @Query("SELECT id, json FROM entries WHERE type NOT IN ('Word', 'Sentence') AND json LIKE '%\"tags\":[%'")
    suspend fun taggedPhrases(): List<EntryJson>

    /** Entries that name another entry as the card of one of their alternatives. */
    @Query("SELECT * FROM entries WHERE json LIKE '%\"card\":\"%'")
    suspend fun withLinks(): List<EntryEntity>

    /** Entries that list an opposite. */
    @Query("SELECT * FROM entries WHERE json LIKE '%\"antonyms\":[{%'")
    suspend fun withOpposites(): List<EntryEntity>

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

    /**
     * Every verb's id, for the verb forms Browse lists: an adjective such as « premier » has no gender
     * either. A learner's own card has no part of speech, so it stays in, as before.
     */
    @Query("""SELECT id FROM entries WHERE type = 'Word' AND (json LIKE '%"pos":"verbe%' OR (custom = 1 AND json NOT LIKE '%"pos":%'))""")
    suspend fun verbIds(): List<String>

    /**
     * For the phrase trainers: bundled hand-written entries of [types], and the word list's entries
     * spelled as one of [terms] (the linking adverbs, which are filed as words).
     */
    @Query(
        """
        SELECT * FROM entries
        WHERE custom = 0 AND ((deck != 'frequency' AND type IN (:types)) OR (deck = 'frequency' AND term IN (:terms)))
        """,
    )
    suspend fun phrases(types: List<String>, terms: List<String>): List<EntryEntity>

    /** The levels that have a card of [types] in the hand-written decks. */
    @Query("SELECT DISTINCT level FROM entries WHERE custom = 0 AND deck != 'frequency' AND type IN (:types)")
    suspend fun levelsOf(types: List<String>): List<String>

    /** Adjectives with a feminine of their own (petit, petite), which a noun spelled the same may share. */
    @Query("SELECT DISTINCT term FROM entries WHERE type = 'Word' AND gender IS NULL AND json LIKE '%\"feminine\":%'")
    suspend fun variableAdjectiveTerms(): List<String>

    @Query("SELECT * FROM entries WHERE custom = 1")
    suspend fun custom(): List<EntryEntity>

    /** The learner's own cards by the start of their ids, which the index finds without reading every entry as [custom] does. */
    @Query("SELECT * FROM entries WHERE id GLOB 'user-*' AND custom = 1")
    suspend fun customByPrefix(): List<EntryEntity>

    /** Only the IDs, for work that would otherwise load every entry's JSON just to read its ID. */
    @Query("SELECT id FROM entries")
    suspend fun allIds(): List<String>

    /** Whether any deck is there. A new database has none yet, and nor has one made from what a damaged one still held. */
    @Query("SELECT EXISTS(SELECT 1 FROM entries WHERE custom = 0)")
    suspend fun hasDecks(): Boolean

    @Query("SELECT id FROM entries WHERE deck = :deck")
    suspend fun idsInDeck(deck: String): List<String>

    /**
     * The sentence cards from one source: their first tag is a lesson id, or "mistake:" and a Common
     * mistake's id (tools/build_sentences.py).
     */
    @Query("SELECT id FROM entries WHERE type = 'Sentence' AND json LIKE '%\"tags\":[\"' || :source || '\"%'")
    suspend fun sentencesOf(source: String): List<String>

    /** Which of [ids] are sentence cards. */
    @Query("SELECT id FROM entries WHERE type = 'Sentence' AND id IN (:ids)")
    suspend fun sentencesAmong(ids: List<String>): List<String>

    @Query("SELECT level FROM entries WHERE id = :id")
    suspend fun levelOf(id: String): String?

    @Query("DELETE FROM entries WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("DELETE FROM entries WHERE custom = 1")
    suspend fun deleteCustom()

    @Query(
        """
        SELECT e.id, e.term, e.gloss, e.gender, e.level, e.type, e.region, e.custom, e.searchText, ($UNLISTED) AS unlisted,
            COALESCE(a.flagRank, 0) AS flagRank, COALESCE(a.newCards, 0) AS newCards, COALESCE(a.learnedCards, 0) AS learnedCards,
            COALESCE(a.totalCards, 0) AS totalCards, COALESCE(a.priority, 0) AS priority
        FROM entries e LEFT JOIN ($CARD_SUMMARY) a ON a.entryId = e.id
        ORDER BY e.level, COALESCE(e.rank, 999999), e.term COLLATE NOCASE, e.id
        """
    )
    fun observeRows(): Flow<List<EntryRow>>
}

/** More than the longest part of speech of the decks. */
private const val POS_LENGTH = 60

/** True for a card that answers took past its first steps, forgotten since or not. */
private const val PAST_STEPS = "(state IN ('Review', 'Relearning') AND reps > 0)"

/**
 * Each entry's cards summed up: its strongest mark (ignored, mastered, shaky), how many cards are new
 * and how many are past their first steps, and its priority. Summing the cards on their own and
 * joining the result is quicker than grouping every entry joined with its cards.
 *
 * A Not sure mark goes card by card, as each one settles, and the word has it until the first one does.
 * A card in a direction the learner no longer studies would otherwise keep the mark for good.
 *
 * Marking a new word puts its cards in review at once, and they stay there when the mark is taken off.
 * Such a card is past its first steps only once it has been answered.
 */
private const val SUMMED_CARDS = """
    SELECT entryId,
        MAX(MAX(CASE flag WHEN 'Ignored' THEN 3 WHEN 'Mastered' THEN 2 ELSE 0 END),
            CASE WHEN SUM(flag = 'Shaky') > 0 AND SUM(flag = 'None' AND $PAST_STEPS) = 0 THEN 1 ELSE 0 END) AS flagRank,
        SUM(CASE WHEN state = 'New' THEN 1 ELSE 0 END) AS newCards,
        SUM(CASE WHEN $PAST_STEPS THEN 1 ELSE 0 END) AS learnedCards,
        COUNT(*) AS totalCards, MAX(priority) AS priority
    FROM cards
"""
private const val CARD_SUMMARY = "$SUMMED_CARDS GROUP BY entryId"

/**
 * True for a card that says more of its word than that it is new. For a question about the words a
 * learner has met or marked, summing up only these cards gives the same answer as summing up all of
 * them, and is much quicker, as most of the cards are new. Only the numbers of new and of all cards come
 * out lower, by as many each, so they can be compared but not shown.
 */
private const val SAYS_MORE = "(state != 'New' OR flag != 'None' OR priority > 0)"

/**
 * The one rule for a word the learner knows, over a [CARD_SUMMARY] called `a` (docs/STUDYING.md): it
 * is marked I know it ([MARKED]), or one of its cards is past its first steps ([LEARNED]). Forgetting
 * a card doesn't undo that, and a word marked Not sure or Ignored isn't known. Browse's list says the
 * same with [EntryRow.known]. Words that have only been started have a rule of their own ([STARTED]).
 */
private const val LEARNED = "(a.flagRank = 0 AND a.learnedCards > 0)"
private const val MARKED = "(a.flagRank = 2)"

/** True when card `c` has been answered or sorted, so its word is no longer one the learner hasn't met. */
private const val STARTED = "(c.state != 'New' OR c.flag = 'Mastered')"

/**
 * True for an entry the decks keep out of every list (profanity, the letter a). It is stored in the
 * entry's JSON only when true, so the test needs no column of its own. A learner who adds one on
 * purpose (priority above 0) or has already started it still gets it.
 */
private const val UNLISTED = """e.json LIKE '%"unlisted":true%'"""

/**
 * The priority of a card the learner asked for, higher than that of one that came with a whole list
 * ([app.ouilearn.data.WordLists]), so that a word added while a long list is being learned doesn't wait
 * for its end. Until 2.1.0 there was only [LISTED] ([app.ouilearn.data.EarlierAsks]), and any number
 * above 0 means asked for.
 */
const val ASKED = 2
const val LISTED = 1

/**
 * True for an entry `e` of a card type or set the learner studies. Plain words and the frequent ones count
 * even while they are turned off: a level is mostly those, and would be finished without them.
 */
private const val OF_STUDIED_KIND = "((e.type = 'Word' OR e.type IN (:types)) AND (e.deck != 'core' OR e.deck IN (:decks)))"

/** What [CardDao.fresh] returns: every new card, only the core deck's expressions and idioms, only the others, or only sentences. */
const val PART_ALL = 0
const val PART_PHRASES = 1
const val PART_WORDS = 2
const val PART_SENTENCES = 3

/** Where [CardDao.fresh] looks for new cards when it isn't given a topic. */
const val AMONG_LEVELS = 0
const val AMONG_HAND_WRITTEN = 1
const val AMONG_MET = 2

/** True for a card that has been answered or sorted. The index on the state only helps when the states are named. */
private const val MET = "state IN ('Learning', 'Review', 'Relearning')"

/**
 * True when card `c` has no mark that keeps a new card back. A listening card that an earlier version
 * made with its word's Not sure mark is let through too: the mark meant nothing on a new card.
 */
private const val FRESH_FLAG = "(c.flag = 'None' OR (c.flag = 'Shaky' AND c.direction = 'Listening'))"

/**
 * A number for card `c` whose square gives its place in a shuffle, by its row number and the study day. The shuffle stays the
 * same all day, so every session of the day, and every count of one, goes on from the same order. SQLite's RANDOM() takes no seed.
 */
private const val SHUFFLED = "((c.rowid * 48271 + :dayStart / 60000 * 69621) % 2147483647)"

/** True when card `s`, of the same word as an `e` beside it, isn't kept out by its mark, its direction, or its region. */
private const val STUDIED = """(s.direction IN (:directions) AND s.flag != 'Ignored' AND (:includeMastered OR s.flag != 'Mastered')
    AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR s.priority > 0))"""

/** True when card `s` is in learning steps that a session of the day ending at `:until` goes on with. */
private const val STEPS_COME = "(s.state IN ('Learning', 'Relearning') AND s.due < :until AND $STUDIED)"

/** True when card `s` was answered on the study day. Its last review can also be the time of a mark, which gives nothing away. */
private const val ANSWERED = """
    SELECT 1 FROM reviews r WHERE r.entryId = s.entryId AND r.direction = s.direction AND r.reviewedAt >= :dayStart AND r.reviewedAt < :until
"""

/**
 * True when another direction of card `c`'s word was reviewed since `:dayStart` or is in its learning
 * steps. An answer holds the word for the day even in a direction that has been turned off since, or changing
 * the setting would ask the day's words again the other way round. Steps only do while a session goes on
 * with them, since they would hold it for good otherwise. An answer dated after the day ends at `:until`, from a clock
 * that was ahead, holds nothing, but one given earlier that day still does.
 */
private const val SIBLING_BUSY = """
    SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction
        AND ((s.lastReview >= :dayStart AND ((s.lastReview < :until AND s.direction IN (:directions)) OR EXISTS ($ANSWERED))) OR $STEPS_COME)
"""

/**
 * True when card `s` was started, answered, or marked on the study day from `:dayStart` to `:dayEnd`. A later date, from a
 * clock that was ahead, doesn't hide an answer given that day.
 */
private const val MET_THAT_DAY = """((s.introducedAt >= :dayStart AND s.introducedAt < :dayEnd)
    OR (s.lastReview >= :dayStart AND (s.lastReview < :dayEnd OR EXISTS (
        SELECT 1 FROM reviews r WHERE r.entryId = s.entryId AND r.direction = s.direction AND r.reviewedAt >= :dayStart AND r.reviewedAt < :dayEnd))))"""

/**
 * True when card `c` is in its learning steps and another direction of its word goes first: one answered
 * later the same day, or of two left from earlier days the one that has waited longer. Two devices joined, or a
 * direction studied alone for a while, can leave both in their steps.
 */
private const val SIBLING_FIRST = """
    SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction
        AND (EXISTS ($ANSWERED AND r.reviewedAt > COALESCE(c.lastReview, 0))
            OR (COALESCE(c.lastReview, 0) < :dayStart AND $STEPS_COME AND (s.due < c.due OR (s.due = c.due AND s.direction < c.direction))))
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

    /** Entry IDs already started, flagged, or prioritised in the main FSRS queue. An ignored word isn't in it. */
    @Query("SELECT DISTINCT entryId FROM cards WHERE flag != 'Ignored' AND (priority > 0 OR state != 'New' OR flag != 'None')")
    fun observeInQueue(): Flow<List<String>>

    /** Cards with any progress, flag or priority: the only ones a backup needs to export. */
    @Query("SELECT * FROM cards WHERE state != 'New' OR flag != 'None' OR priority != 0")
    suspend fun touched(): List<CardEntity>

    /** How many words were started, counted as for a backup (`BackupCard.isStarted`). */
    @Query("SELECT COUNT(DISTINCT entryId) FROM cards WHERE state != 'New' OR flag = 'Mastered'")
    suspend fun started(): Int

    @Query("SELECT * FROM cards WHERE entryId = :entryId")
    fun observeForEntry(entryId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards")
    suspend fun all(): List<CardEntity>

    @Query("DELETE FROM cards WHERE entryId IN (:ids)")
    suspend fun deleteFor(ids: List<String>)

    @Query("DELETE FROM cards")
    suspend fun deleteAll()

    /** The words answered from [since] up to, but not at, [until]: the study day so far, say. */
    @Query(
        """
        SELECT entryId FROM cards WHERE introducedAt >= :since AND introducedAt < :until
        UNION SELECT entryId FROM cards WHERE $MET AND lastReview >= :since AND lastReview < :until
        """,
    )
    suspend fun metSince(since: Long, until: Long): List<String>

    /**
     * The words that are still new to the learner on the study day from [since] to [until]: those with a card started
     * that day, and those in the steps of a card started from [recent] on. A word in its steps for longer isn't among them.
     */
    @Query(
        """
        SELECT entryId FROM cards WHERE introducedAt >= :since AND introducedAt < :until
        UNION SELECT entryId FROM cards WHERE state = 'Learning' AND COALESCE(introducedAt, lastReview) >= :recent AND COALESCE(introducedAt, lastReview) < :until
        """,
    )
    suspend fun startingSince(since: Long, until: Long, recent: Long): List<String>

    /** What the learner asked for and has yet to come, in the [directions] studied, without the words answered from [since] up to [until]. */
    @Query(
        """
        SELECT COALESCE(SUM(NOT sentence AND NOT met), 0) AS unmet, COALESCE(SUM(NOT sentence AND met), 0) AS back, COALESCE(SUM(sentence), 0) AS sentences
        FROM (
            SELECT e.type = 'Sentence' AS sentence, EXISTS (SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.state != 'New') AS met
            FROM cards c JOIN entries e ON e.id = c.entryId
            WHERE c.priority > 0 AND +c.state = 'New' AND $FRESH_FLAG AND c.direction IN (:directions)
                AND NOT EXISTS (SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND COALESCE(s.lastReview, s.introducedAt) >= :since AND COALESCE(s.lastReview, s.introducedAt) < :until)
            GROUP BY c.entryId
        )
        """,
    )
    suspend fun askedFor(directions: List<String>, since: Long, until: Long): AskedCount

    /** Of the words the learner asked for, those first met from [since] up to, but not at, [until]. */
    @Query(
        """
        SELECT DISTINCT c.entryId FROM cards c WHERE c.introducedAt >= :since AND c.introducedAt < :until AND c.priority > 0
            AND NOT EXISTS (SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND COALESCE(s.introducedAt, s.lastReview) < :since)
        """
    )
    suspend fun askedForAndStartedSince(since: Long, until: Long): List<String>

    @Query("SELECT entryId FROM cards WHERE entryId IN (:ids) AND (state != 'New' OR flag != 'None' OR priority != 0)")
    suspend fun touchedAmong(ids: List<String>): List<String>

    /** Which of [ids] have cards at all. */
    @Query("SELECT DISTINCT entryId FROM cards WHERE entryId IN (:ids)")
    suspend fun presentAmong(ids: List<String>): List<String>

    @Query("UPDATE cards SET priority = :priority WHERE entryId = :entryId")
    suspend fun setPriority(entryId: String, priority: Int)

    /** Takes back that the learner asked for those of [ids] that belong to none of [regions]. */
    @Query("UPDATE cards SET priority = 0 WHERE priority > 0 AND entryId IN (SELECT id FROM entries WHERE id IN (:ids) AND region NOT IN (:regions))")
    suspend fun unprioritiseOutside(regions: List<String>, ids: List<String>)

    /**
     * Asks for a word on purpose: it comes first among new cards, and comes back if it was ignored. The
     * higher the [priority], the sooner. One asked for already never moves back.
     */
    @Query("UPDATE cards SET priority = MAX(priority, :priority), flag = CASE WHEN flag = 'Ignored' THEN 'None' ELSE flag END WHERE entryId = :entryId")
    suspend fun prioritise(entryId: String, priority: Int = ASKED)

    /**
     * Puts every word asked for before those of a list; see [app.ouilearn.data.EarlierAsks]. The cards that
     * [keepOtherDirections] put first weren't asked for, and only their Production card has the priority.
     */
    @Query(
        """
        UPDATE cards SET priority = $ASKED WHERE priority = $LISTED
            AND entryId NOT IN (SELECT entryId FROM cards WHERE direction = 'Recognition' AND priority = 0)
        """
    )
    suspend fun raiseListed()

    /**
     * Includes those of [ids] that the learner has started, as if they had asked for them. An ignored word stays out.
     */
    @Query(
        """
        UPDATE cards SET priority = $LISTED WHERE priority = 0
            AND entryId IN (SELECT entryId FROM cards WHERE entryId IN (:ids) GROUP BY entryId HAVING MAX(state != 'New') = 1 AND MAX(flag = 'Ignored') = 0)
        """
    )
    suspend fun keepIncluded(ids: List<String>)

    /** Of [ids], those the learner has started that wait only because their region isn't one of [regions]. */
    @Query(
        """
        SELECT entryId FROM cards JOIN entries ON entries.id = entryId WHERE entryId IN (:ids) AND region NOT IN (:regions)
            GROUP BY entryId HAVING MAX(state != 'New') = 1 AND MAX(flag = 'Ignored') = 0 AND MAX(priority) = 0
        """
    )
    suspend fun pausedAmong(ids: List<String>, regions: List<String>): List<String>

    /** Of [ids], the entries whose cards are all still new, unflagged and not asked for. */
    @Query(
        """
        SELECT entryId FROM cards WHERE entryId IN (:ids)
        GROUP BY entryId HAVING MAX(state != 'New' OR flag != 'None' OR priority != 0) = 0
        """
    )
    suspend fun untouchedAmong(ids: List<String>): List<String>

    /** The sentence cards nobody studied, marked, or asked for, in any direction. */
    @Query(
        """
        SELECT id, json FROM entries WHERE type = 'Sentence' AND id IN (
            SELECT entryId FROM cards GROUP BY entryId HAVING MAX(state != 'New' OR flag != 'None' OR priority != 0) = 0
        )
        """
    )
    suspend fun untouchedSentences(): List<EntryJson>

    /**
     * Gives every word that lacks one a new [Direction.Listening] card, with the flag and priority of
     * its French to English card, so a word marked as known or ignored stays that way. A Not sure mark
     * isn't copied: it belongs to a card that has been reviewed, and a new card with it would never come.
     */
    @Query(
        """
        INSERT OR IGNORE INTO cards (entryId, direction, state, step, stability, difficulty, due, lastReview, reps, lapses, flag, introducedAt, priority)
        SELECT entryId, 'Listening', 'New', 0, 0.0, 0.0, 0, NULL, 0, 0, CASE WHEN flag = 'Shaky' THEN 'None' ELSE flag END, NULL, priority
        FROM cards WHERE direction = 'Recognition'
        """
    )
    suspend fun addListeningCards()

    /** The words the learner knows, among [ids]. */
    @Query("SELECT a.entryId FROM ($SUMMED_CARDS WHERE entryId IN (:ids) GROUP BY entryId) a WHERE $LEARNED OR $MARKED")
    suspend fun knownAmong(ids: List<String>): List<String>

    /** The words the learner has started studying or marked as known, among [ids]. */
    @Query("SELECT DISTINCT c.entryId FROM cards c WHERE c.entryId IN (:ids) AND $STARTED")
    suspend fun startedAmong(ids: List<String>): List<String>

    @Query("SELECT DISTINCT c.entryId FROM cards c WHERE $STARTED")
    fun observeStartedIds(): Flow<List<String>>

    /** Every easier word not sorted yet, light enough to list them all and pick by hand: level by level, in the recommended order of new cards. */
    @Query(
        """
        SELECT e.id AS id, e.term AS term, e.gloss AS gloss, e.level AS level FROM entries e
        WHERE e.level < :below AND e.deck IN (:decks) AND e.region IN (:regions)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND (c.state != 'New' OR c.flag != 'None' OR c.priority != 0))
            AND NOT ($UNLISTED)
        ORDER BY e.level, COALESCE(e.place, 999999), COALESCE(e.rank, 999999), e.id
        """
    )
    suspend fun untriagedWords(below: String, decks: List<String>, topics: List<String>, regions: List<String>): List<EasyWord>

    /**
     * The words of an easier [level], the rarest first, for [app.ouilearn.data.untriaged]. Those the learner has
     * sorted or started are there too: they hold the places of the others.
     */
    @Query(
        """
        SELECT e.id AS id, e.type AS type, e.region NOT IN ('All', :region) AS elsewhere, e.deck = 'core' AS phrase,
            (SELECT MIN(t.topic) FROM entry_topics t WHERE t.entryId = e.id) AS topic,
            NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND (c.state != 'New' OR c.flag != 'None' OR c.priority != 0)) AS untouched
        FROM entries e
        WHERE e.level = :level AND e.deck IN (:decks) AND e.region IN (:regions)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT ($UNLISTED)
        ORDER BY COALESCE(e.rank, 999999) DESC, e.id
        """
    )
    suspend fun easierWords(level: String, decks: List<String>, topics: List<String>, regions: List<String>, region: String): List<EasierWord>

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

    /**
     * Of the last [limit] words of [level] that were started or sorted, how many the learner knew at
     * once: marked as known, or never rated below Easy. A card that [CardSplitter] made has its reviews on
     * the card it was copied from, so it says nothing here. Neither do the cards for small words, as an
     * update can have marked them all at once ([app.ouilearn.data.KnownSmallWords]).
     */
    @Query(
        """
        SELECT COUNT(*) FROM (
            SELECT c.entryId AS id, c.flag AS flag FROM cards c JOIN entries e ON e.id = c.entryId
            WHERE e.level = :level AND e.type != 'Sentence' AND e.id NOT GLOB 'mot-*' AND c.direction = 'Recognition' AND c.state != 'New'
                AND (c.flag = 'Mastered' OR c.introducedAt IS NOT NULL OR c.reps = 0 OR EXISTS (SELECT 1 FROM reviews r WHERE r.entryId = c.entryId))
            ORDER BY COALESCE(c.introducedAt, c.lastReview) DESC, c.entryId
            LIMIT :limit
        ) w
        WHERE w.flag = 'Mastered' OR (EXISTS (SELECT 1 FROM reviews r WHERE r.entryId = w.id)
            AND NOT EXISTS (SELECT 1 FROM reviews r WHERE r.entryId = w.id AND r.rating < 4))
        """
    )
    suspend fun knownAmongLatest(level: String, limit: Int): Int

    /**
     * Puts the other directions of words already started, from level [from] up to but not at [to],
     * first among new cards. The queue otherwise leaves cards below the learner's level for last, so
     * moving up from [from] to [to] would strand them. Only words of [regions] do, as the priority would
     * bring the others back into the reviews too.
     */
    @Query(
        """
        UPDATE cards SET priority = 1 WHERE state = 'New' AND flag = 'None' AND priority = 0 AND direction = 'Production'
            AND entryId IN (SELECT id FROM entries WHERE level >= :from AND level < :to AND region IN (:regions))
            AND EXISTS (SELECT 1 FROM cards s WHERE s.entryId = cards.entryId AND s.direction = 'Recognition'
                AND (s.introducedAt IS NOT NULL OR s.reps > 0) AND s.flag != 'Ignored')
        """
    )
    suspend fun keepOtherDirections(from: String, to: String, regions: List<String>)

    /** Takes back what [keepOtherDirections] did for words of none of [regions]. Nobody asked for those, so they wait with the rest of their region. */
    @Query(
        """
        UPDATE cards SET priority = 0 WHERE priority = $LISTED AND direction = 'Production'
            AND entryId IN (SELECT id FROM entries WHERE region NOT IN (:regions))
            AND entryId IN (SELECT entryId FROM cards WHERE direction = 'Recognition' AND priority = 0)
        """
    )
    suspend fun releaseOtherDirections(regions: List<String>)

    @Query("UPDATE cards SET flag = :flag WHERE entryId = :entryId")
    suspend fun setFlag(entryId: String, flag: Flag)

    /**
     * Review cards due before [until], the end of the study day, oldest first. Cards in their learning steps come from [learning].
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
            AND c.direction IN (:directions) AND c.due < :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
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
            AND c.direction IN (:directions) AND c.due < :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND NOT EXISTS ($SIBLING_BUSY)
        """
    )
    fun observeDueWordCount(until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<Int>

    /**
     * Cards in their learning or relearning steps that are due before [until]. Never limited: a card
     * left halfway through its steps would otherwise wait until tomorrow. Only one direction of a word comes,
     * as in [due].
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state IN ('Learning', 'Relearning') AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due < :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND NOT EXISTS ($SIBLING_FIRST)
            AND (:topic IS NULL OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic = :topic))
        ORDER BY c.due
        """
    )
    suspend fun learning(until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean, topic: String?): List<CardEntity>

    /**
     * A topic's cards for free practice, whatever their state or due date: started words first, then
     * new ones, each group in random order. Ignored words and words outside the regions studied are
     * left out, unless the learner added the word on purpose.
     */
    @Query(
        """
        SELECT c.* FROM entry_topics t JOIN entries e ON e.id = t.entryId JOIN cards c ON c.entryId = e.id
        WHERE t.topic = :topic AND c.flag != 'Ignored' AND c.direction IN (:directions)
            AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
        ORDER BY c.state = 'New', RANDOM()
        LIMIT :limit
        """
    )
    suspend fun practice(topic: String, directions: List<String>, regions: List<String>, limit: Int): List<CardEntity>

    /**
     * Cards of known words for free practice in one [direction], studied or not, in random order. Left out are the
     * words that still come up today in one of the [directions] studied, since practice would give the answer away,
     * and those answered after [justSince]. A review that waits because its word was answered earlier in the
     * day doesn't count as one that comes. Sentences are for lessons, and are left out too.
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.direction = :direction AND c.flag != 'Ignored' AND e.type != 'Sentence'
            AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR EXISTS (SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.priority > 0))
            AND EXISTS (SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND (s.flag = 'Mastered' OR (s.flag = 'None' AND s.state = 'Review' AND s.reps > 0)))
            AND NOT EXISTS (SELECT 1 FROM reviews r WHERE r.entryId = c.entryId AND r.reviewedAt > :justSince AND r.reviewedAt < :until)
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.state != 'New' AND s.due < :until AND $STUDIED
                    AND (s.state != 'Review' OR NOT EXISTS (
                        SELECT 1 FROM reviews r WHERE r.entryId = c.entryId AND r.reviewedAt >= :dayStart AND r.reviewedAt < :until
                    ))
            )
        ORDER BY RANDOM()
        LIMIT :limit
        """
    )
    suspend fun practiceKnown(
        direction: String,
        directions: List<String>,
        regions: List<String>,
        includeMastered: Boolean,
        justSince: Long,
        dayStart: Long,
        until: Long,
        limit: Int,
    ): List<CardEntity>

    /** How many cards [learning] would return. */
    @Query(
        """
        SELECT COUNT(*) FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state IN ('Learning', 'Relearning') AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due < :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND NOT EXISTS ($SIBLING_FIRST)
        """
    )
    fun observeLearningCount(until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<Int>

    /**
     * When each card [learning] would return is due, soonest first, so a screen can tell the cards
     * whose step is over from those that come back in a few minutes.
     */
    @Query(
        """
        SELECT c.due FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state IN ('Learning', 'Relearning') AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND c.due < :until AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND NOT EXISTS ($SIBLING_FIRST)
        ORDER BY c.due
        """
    )
    fun observeLearningDue(until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<List<Long>>

    /**
     * New cards for a session. A word the learner added on purpose (from a lesson, a text, a
     * situation or the sorting screen, so its priority is above 0) skips the level, type, region,
     * deck and topic filters: it was asked for, so it must come even if it's an Arts and culture word
     * with that topic not focused, or a Québec word for a learner in France.
     *
     * [part] keeps only the expressions and idioms of the core deck ([PART_PHRASES]), only the
     * other words ([PART_WORDS]), only the sentences ([PART_SENTENCES]), or everything ([PART_ALL]).
     * Within a level, cards come by their place when the order is the [recommended] one. Otherwise ranked words
     * come by frequency and the rest in a fixed shuffled order (a hash of the row number), so the core deck's « à »
     * phrases don't all come first. At C1 and C2, the core deck's words are rare ones and then come after its
     * expressions, except those of one region. With [random], each level is shuffled instead, anew each
     * study day. In all three the words of the other region come after the learner's own [region]'s and the shared ones.
     *
     * A [Direction.Listening] card waits until another direction of its word, with no mark, was
     * started on an earlier day: hearing a word is practice for one already met. A word sorted as Not
     * sure or Mostly familiar counts as started on the day it was sorted.
     *
     * Without [sentences] (Sentences as cards turned off), no sentence card starts, though the ones
     * already queued keep their place for when it is turned back on.
     *
     * With a [topic], the topic's words are picked out first: the CASE below asks the same again,
     * but SQLite can only start from the topic's list when it is said on its own, and otherwise goes
     * through every new card.
     *
     * Without one, [among] says which words are picked out first in the same way, so that the thousands of
     * others are neither looked up nor sorted: those of the levels [near], with the learner's own cards and
     * what they asked for at any level ([AMONG_LEVELS]), the few that aren't in the frequency deck
     * ([AMONG_HAND_WRITTEN]), or those with a card started ([AMONG_MET]).
     * A word asked for in one direction only brings its others along, so the levels are asked again below:
     * a card of a later level mustn't count towards the [limit] of an earlier one.
     *
     * The plus before the state keeps SQLite off its index, which leads to nearly every card there is.
     */
    @Query(
        """
        SELECT c.* FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE +c.state = 'New' AND $FRESH_FLAG AND c.direction IN (:directions)
            AND c.entryId IN (
                SELECT entryId FROM entry_topics WHERE topic = :topic
                UNION ALL SELECT id FROM entries WHERE :topic IS NULL AND :among = $AMONG_LEVELS AND level IN (:near)
                UNION ALL SELECT id FROM entries WHERE :topic IS NULL AND :among = $AMONG_LEVELS AND id GLOB 'user-*'
                UNION ALL SELECT entryId FROM cards WHERE :topic IS NULL AND :among = $AMONG_LEVELS AND priority > 0
                UNION ALL SELECT id FROM entries WHERE :topic IS NULL AND :among = $AMONG_HAND_WRITTEN AND id NOT GLOB 'lx-*'
                UNION ALL SELECT entryId FROM cards WHERE :topic IS NULL AND :among = $AMONG_MET AND $MET)
            AND (:topic IS NOT NULL OR :among != $AMONG_LEVELS OR c.priority > 0 OR e.custom OR e.level IN (:near))
            AND CASE WHEN :topic IS NULL THEN c.priority > 0 OR (e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions)
                    AND e.deck IN (:decks) AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
                    AND NOT ($UNLISTED))
                ELSE (c.priority > 0 OR (e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions) AND NOT ($UNLISTED)))
                    AND EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic = :topic) END
            AND (c.direction = 'Recognition' OR (NOT :staggered AND c.direction != 'Listening') OR EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != 'Listening'
                    AND (s.direction = 'Recognition' OR c.direction = 'Listening')
                    AND (c.direction != 'Listening' OR s.flag = 'None')
                    AND s.state != 'New' AND NOT (COALESCE(s.introducedAt, s.lastReview) >= :dayStart AND COALESCE(s.introducedAt, s.lastReview) < :dayEnd)))
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = e.id AND s.direction != c.direction AND $MET_THAT_DAY)
            AND (:part = $PART_ALL OR (:part = $PART_PHRASES) = (e.deck = 'core'))
            AND (:part != $PART_SENTENCES OR e.type = 'Sentence')
            AND (:sentences OR e.type != 'Sentence')
        ORDER BY c.priority DESC, e.custom DESC, e.level < :startLevel,
            e.level, NOT EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)),
            e.region NOT IN ('All', :region),
            CASE WHEN :random THEN $SHUFFLED * $SHUFFLED % 2147483647 ELSE 0 END,
            CASE WHEN :recommended THEN COALESCE(e.place, 999999) ELSE 0 END,
            e.deck != 'core', e.deck = 'core' AND e.type = 'Word' AND e.region = 'All' AND e.level IN ('C1', 'C2'), COALESCE(e.rank, 999999),
            CASE WHEN e.rank IS NULL THEN (e.rowid * 2654435761) % 4294967296 ELSE 0 END, e.id, c.direction
        LIMIT :limit
        """
    )
    suspend fun fresh(
        directions: List<String>,
        levels: List<String>,
        types: List<String>,
        regions: List<String>,
        region: String,
        decks: List<String>,
        topics: List<String>,
        topic: String?,
        startLevel: String,
        among: Int,
        near: List<String>,
        staggered: Boolean,
        dayStart: Long,
        dayEnd: Long,
        random: Boolean,
        recommended: Boolean,
        part: Int,
        limit: Int,
        sentences: Boolean,
    ): List<CardEntity>

    /** How many words of each level, and how many expressions and idioms, the learner has started in study. */
    @Query(
        """
        SELECT e.level AS level, e.deck = 'core' AS phrase, COUNT(DISTINCT e.id) AS count
        FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.introducedAt IS NOT NULL AND e.type != 'Sentence'
        GROUP BY e.level, e.deck = 'core'
        """
    )
    suspend fun startedByLevel(): List<StartedCount>

    /**
     * How many words, and how many expressions and idioms, of these [levels] could still come on their own: those the learner
     * studies, with no card started, marked, or asked for.
     */
    @Query(
        """
        SELECT e.level AS level, e.deck = 'core' AS phrase, COUNT(*) AS count
        FROM entries e
        WHERE e.level IN (:levels) AND NOT e.custom AND e.type IN (:types) AND e.type != 'Sentence' AND e.region IN (:regions) AND e.deck IN (:decks)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT ($UNLISTED)
            AND NOT EXISTS (SELECT 1 FROM cards s WHERE s.entryId = e.id AND (s.state != 'New' OR s.introducedAt IS NOT NULL OR s.flag != 'None' OR s.priority > 0))
        GROUP BY e.level, e.deck = 'core'
        """
    )
    suspend fun leftByLevel(levels: List<String>, types: List<String>, regions: List<String>, decks: List<String>, topics: List<String>): List<StartedCount>

    /**
     * Those of [leftByLevel]'s kinds that were met before the study day from [dayStart] to [dayEnd] and still have a new card
     * in one of the [directions], with none answered that day.
     */
    @Query(
        """
        SELECT e.level AS level, e.deck = 'core' AS phrase, COUNT(*) AS count
        FROM entries e
        WHERE e.id IN (SELECT entryId FROM cards WHERE $MET)
            AND e.level IN (:levels) AND NOT e.custom AND e.type IN (:types) AND e.type != 'Sentence' AND e.region IN (:regions) AND e.deck IN (:decks)
            AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
            AND NOT ($UNLISTED)
            AND EXISTS (SELECT 1 FROM cards c WHERE c.entryId = e.id AND +c.state = 'New' AND $FRESH_FLAG AND c.priority = 0 AND +c.direction IN (:directions))
            AND NOT EXISTS (SELECT 1 FROM cards s WHERE s.entryId = e.id AND $MET_THAT_DAY)
        GROUP BY e.level, e.deck = 'core'
        """
    )
    suspend fun comingBackByLevel(
        levels: List<String>,
        directions: List<String>,
        types: List<String>,
        regions: List<String>,
        decks: List<String>,
        topics: List<String>,
        dayStart: Long,
        dayEnd: Long,
    ): List<StartedCount>

    /**
     * How many words [fresh] could introduce today, by the same rules, so Today and the widget never
     * offer new cards that a session then can't find. A word counts once, as a session takes one
     * direction of it a day.
     *
     * The count stops at [limit]: Today only needs to know whether there are more than a day and a
     * batch of extra cards can take, and reading every new card again after each answer was the
     * slowest part of keeping Today up to date.
     *
     * A word with a card to review before [dueBefore] is left out, since a session that has the review
     * leaves the word's new card for another day. With 0, none is. [stepsBefore] is the same for a word with a
     * card in its learning steps, which even a session of new cards alone leaves out.
     */
    @Query(
        """
        SELECT COUNT(*) FROM (SELECT DISTINCT c.entryId FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state = 'New' AND $FRESH_FLAG AND c.direction IN (:directions)
            AND (c.priority > 0 OR (e.level IN (:levels) AND e.type IN (:types) AND e.region IN (:regions) AND e.deck IN (:decks)
                AND (e.deck != 'topics' OR EXISTS (SELECT 1 FROM entry_topics t WHERE t.entryId = e.id AND t.topic IN (:topics)))
                AND NOT ($UNLISTED)))
            AND (c.direction = 'Recognition' OR (NOT :staggered AND c.direction != 'Listening') OR EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != 'Listening'
                    AND (s.direction = 'Recognition' OR c.direction = 'Listening')
                    AND (c.direction != 'Listening' OR s.flag = 'None')
                    AND s.state != 'New' AND NOT (COALESCE(s.introducedAt, s.lastReview) >= :dayStart AND COALESCE(s.introducedAt, s.lastReview) < :dayEnd)))
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.direction != c.direction AND $MET_THAT_DAY)
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = c.entryId AND s.state != 'New'
                    AND (s.due < :dueBefore OR (s.state IN ('Learning', 'Relearning') AND s.due < :stepsBefore)) AND $STUDIED)
            AND (:sentences OR e.type != 'Sentence')
        LIMIT :limit)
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
        dayEnd: Long,
        dueBefore: Long,
        stepsBefore: Long,
        includeMastered: Boolean,
        sentences: Boolean,
        limit: Int,
    ): Flow<Int>

    /** Whether a card was ever answered in [direction]. One marked as known without a review doesn't count. */
    @Query("SELECT EXISTS (SELECT 1 FROM reviews WHERE direction = :direction)")
    suspend fun answered(direction: Direction): Boolean

    /**
     * Cards first shown from [since] up to, but not at, [until]. The day's counts stop at the end of
     * the day, so cards and reviews dated later, from a clock that was ahead for a while, don't
     * count as today's until their day comes.
     */
    @Query("SELECT COUNT(*) FROM cards WHERE introducedAt >= :since AND introducedAt < :until")
    suspend fun introducedSince(since: Long, until: Long): Int

    @Query("SELECT COUNT(*) FROM cards c JOIN entries e ON e.id = c.entryId WHERE c.introducedAt >= :since AND c.introducedAt < :until AND e.type = 'Sentence'")
    suspend fun introducedSentencesSince(since: Long, until: Long): Int

    /** Words and expressions below a level. A lesson's sentence is no easier word, whatever its level. */
    @Query(
        "SELECT COUNT(*) FROM cards c JOIN entries e ON e.id = c.entryId WHERE c.introducedAt >= :since AND c.introducedAt < :until AND e.level < :below AND e.type != 'Sentence'",
    )
    suspend fun introducedBelowSince(since: Long, until: Long, below: String): Int

    @Query("SELECT COUNT(*) FROM cards WHERE introducedAt >= :since AND introducedAt < :until")
    fun observeIntroducedSince(since: Long, until: Long): Flow<Int>

    /** The cards due before [last], soonest first, and whether each has to wait for another day because of its word ([Upcoming.busy]). */
    @Query(
        """
        SELECT c.entryId, c.due, EXISTS ($SIBLING_BUSY) AS busy FROM cards c JOIN entries e ON e.id = c.entryId
        WHERE c.state != 'New' AND c.flag != 'Ignored' AND (:includeMastered OR c.flag != 'Mastered')
            AND c.direction IN (:directions) AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR c.priority > 0)
            AND c.due < :last
        ORDER BY c.due
        """,
    )
    fun observeUpcoming(last: Long, until: Long, dayStart: Long, directions: List<String>, regions: List<String>, includeMastered: Boolean): Flow<List<Upcoming>>

    /**
     * How many cards there are of each kind, by state, mark, and whether they are [settled] or more
     * stable. Most are new without a mark. Those are counted on their own, since grouping sorts every
     * card it is given, and by going through the table, which is quicker here than the index by state.
     */
    @Query(
        """
        SELECT state, flag, stability >= :settled AS settled, COUNT(*) AS cards FROM cards
        WHERE state != 'New' OR flag != 'None' GROUP BY state, flag, stability >= :settled
        UNION ALL SELECT 'New', 'None', 0, COUNT(*) FROM cards NOT INDEXED WHERE state = 'New' AND flag = 'None'
        """
    )
    fun observeMaturity(settled: Double): Flow<List<CardMaturity>>

    /**
     * The words of each level for Progress: those of the learner's lists, and any other they have
     * started or asked for, such as a topic's word or one from the other region. Those they ignore are
     * counted apart from the total.
     */
    @Query(
        """
        SELECT e.level AS level, SUM(COALESCE(a.flagRank, 0) != 3) AS total, COALESCE(SUM($LEARNED), 0) AS learned, COALESCE(SUM($MARKED), 0) AS marked,
            COALESCE(SUM(a.flagRank = 0 AND a.learnedCards = 0 AND a.newCards < a.totalCards), 0) AS learning,
            COALESCE(SUM(a.flagRank = 1), 0) AS unsure, COALESCE(SUM(a.flagRank = 3), 0) AS ignored,
            COALESCE(SUM($MARKED AND e.id GLOB 'mot-*'), 0) AS smallWords
        FROM entries e LEFT JOIN ($SUMMED_CARDS WHERE $SAYS_MORE GROUP BY entryId) a ON a.entryId = e.id
        WHERE e.type != 'Sentence' AND NOT (e.custom = 1 AND e.term LIKE '-%')
            AND ((e.region IN (:regions) AND e.deck != 'topics' AND $OF_STUDIED_KIND AND NOT ($UNLISTED)) OR a.newCards < a.totalCards OR a.flagRank = 2 OR a.priority > 0)
        GROUP BY e.level
        ORDER BY e.level
        """
    )
    fun observeLevelProgress(regions: List<String>, types: List<String>, decks: List<String>): Flow<List<LevelProgress>>

    /**
     * The learner's words for the top of Browse, each counted as its list shows it: no sentences, and Le
     * or la endings only among their own cards. Each word is in one of the first three at most.
     */
    @Query(
        """
        SELECT COALESCE(SUM(w.word AND w.flagRank = 0 AND w.learnedCards = 0 AND w.newCards < w.totalCards), 0) AS learning,
            COALESCE(SUM(w.word AND (w.flagRank = 2 OR w.flagRank = 0 AND w.learnedCards > 0)), 0) AS known,
            COALESCE(SUM(w.word AND w.flagRank = 1), 0) AS unsure,
            COALESCE(SUM(w.custom), 0) AS own
        FROM (
            SELECT a.flagRank, a.learnedCards, a.newCards, a.totalCards, e.custom,
                e.type != 'Sentence' AND NOT (e.custom = 1 AND e.term LIKE '-%') AS word
            FROM entries e JOIN (
                $SUMMED_CARDS WHERE $SAYS_MORE OR entryId IN (SELECT id FROM entries WHERE custom = 1) GROUP BY entryId
            ) a ON a.entryId = e.id
            WHERE a.newCards < a.totalCards OR a.flagRank > 0 OR e.custom = 1
        ) w
        """
    )
    fun observeWordCounts(): Flow<WordCounts>

    /**
     * The words the learner knows whose first card got past its first steps from [since] up to, but
     * not at, [until], and when. A review says what state its card was in before it, so the answer that
     * took a card there is its last one to a new or learning card. A word that was reset belongs to the
     * day it was learned again. Only words with such an answer in the time asked for (`met`) are gone
     * through, so a week doesn't take as long as every year.
     *
     * A word marked I know it has no date, and neither has one that skipped the first steps by being
     * sorted as Not sure, unless it had been learned before that.
     */
    @Query(
        """
        WITH met AS (
            SELECT DISTINCT entryId FROM reviews
            WHERE reviewedAt >= :since AND reviewedAt < :until AND stateBefore IN ('New', 'Learning')
        )
        SELECT w.id AS id, w.at AS at FROM (
            SELECT r.entryId AS id, MIN(r.learnedAt) AS at
            FROM (
                SELECT entryId, direction, MAX(reviewedAt) AS learnedAt FROM reviews
                WHERE entryId IN (SELECT entryId FROM met) AND stateBefore IN ('New', 'Learning') GROUP BY entryId, direction
            ) r JOIN cards c ON c.entryId = r.entryId AND c.direction = r.direction
            WHERE c.state IN ('Review', 'Relearning')
            GROUP BY r.entryId
        ) w JOIN entries e ON e.id = w.id
            JOIN ($SUMMED_CARDS WHERE entryId IN (SELECT entryId FROM met) GROUP BY entryId) a ON a.entryId = w.id
        WHERE w.at >= :since AND w.at < :until AND $LEARNED AND e.type != 'Sentence' AND NOT (e.custom = 1 AND e.term LIKE '-%')
            AND NOT EXISTS (
                SELECT 1 FROM cards s WHERE s.entryId = w.id AND s.state IN ('Review', 'Relearning')
                    AND NOT EXISTS (
                        SELECT 1 FROM reviews r WHERE r.entryId = s.entryId AND r.direction = s.direction AND r.stateBefore IN ('New', 'Learning')
                    )
                    AND w.at > (
                        SELECT COALESCE(MIN(r.reviewedAt), s.lastReview, 0) FROM reviews r WHERE r.entryId = s.entryId AND r.direction = s.direction
                    )
            )
        ORDER BY w.at, w.id
        """
    )
    fun observeLearned(since: Long, until: Long): Flow<List<LearnedAt>>

    /** How many words of [level], in the learner's lists and not ignored, they have started. This decides when to offer the next level. */
    @Query(
        """
        SELECT :level AS level, COUNT(DISTINCT e.id) AS total,
            COUNT(DISTINCT CASE WHEN $STARTED THEN e.id END) AS started
        FROM entries e
        LEFT JOIN cards c ON c.entryId = e.id
        WHERE e.level = :level AND e.region IN (:regions) AND e.deck != 'topics' AND e.type != 'Sentence'
            AND NOT EXISTS (SELECT 1 FROM cards s WHERE s.entryId = e.id AND s.flag = 'Ignored')
            AND (($OF_STUDIED_KIND AND NOT ($UNLISTED)) OR EXISTS (SELECT 1 FROM cards s WHERE s.entryId = e.id AND (s.state != 'New' OR s.flag = 'Mastered' OR s.priority > 0)))
        """
    )
    suspend fun levelStarted(level: String, regions: List<String>, types: List<String>, decks: List<String>): LevelCount
}

data class CardMaturity(val state: String, val flag: String, val settled: Boolean, val cards: Int)

@Dao
interface ReviewDao {
    @Insert
    suspend fun insert(review: ReviewEntity): Long

    /** Whether word [entryId] was answered in another direction than [direction] later than [after], from [since] up to, but not at, [until]. */
    @Query(
        """
        SELECT EXISTS (SELECT 1 FROM reviews WHERE entryId = :entryId AND direction != :direction
            AND reviewedAt > :after AND reviewedAt >= :since AND reviewedAt < :until)
        """
    )
    suspend fun answeredOtherWay(entryId: String, direction: Direction, after: Long, since: Long, until: Long): Boolean

    @Query("SELECT id FROM reviews WHERE entryId = :entryId AND direction = :direction AND reviewedAt = :reviewedAt")
    suspend fun idOf(entryId: String, direction: Direction, reviewedAt: Long): Long?

    @Insert
    suspend fun insertAll(reviews: List<ReviewEntity>)

    @Query("SELECT MAX(reviewedAt) FROM reviews WHERE entryId = :entryId")
    fun observeLastOf(entryId: String): Flow<Long?>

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

    /** Files the review of [from] made at [reviewedAt] under [to]. */
    @Query("UPDATE reviews SET entryId = :to WHERE entryId = :from AND direction = :direction AND reviewedAt = :reviewedAt")
    suspend fun moveOne(from: String, to: String, direction: Direction, reviewedAt: Long)

    @Query("SELECT * FROM reviews WHERE entryId = :entryId ORDER BY reviewedAt")
    suspend fun of(entryId: String): List<ReviewEntity>

    /** Reviews of cards that had graduated, which is what the daily review limit counts, from [since] up to, but not at, [until]. */
    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND reviewedAt < :until AND stateBefore = 'Review'")
    suspend fun countGraduatedSince(since: Long, until: Long): Int

    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND reviewedAt < :until AND stateBefore = 'Review'")
    fun observeGraduatedSince(since: Long, until: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND reviewedAt < :until")
    fun observeCountSince(since: Long, until: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reviews WHERE reviewedAt >= :since AND reviewedAt < :until")
    suspend fun countSince(since: Long, until: Long): Int

    /** When the last answer before [before] was given. One dated later comes from a clock that was ahead. */
    @Query("SELECT MAX(reviewedAt) FROM reviews WHERE reviewedAt < :before")
    fun observeLast(before: Long): Flow<Long?>

    /** [observeLast], read once. */
    @Query("SELECT MAX(reviewedAt) FROM reviews WHERE reviewedAt < :before")
    suspend fun last(before: Long): Long?

    /** When the first answer after [after] was given. */
    @Query("SELECT MIN(reviewedAt) FROM reviews WHERE reviewedAt > :after")
    suspend fun firstAfter(after: Long): Long?

    @Query(
        """
        SELECT reviewedAt / 900000 AS day, COUNT(*) AS count, SUM(durationMs) AS millis
        FROM reviews GROUP BY day ORDER BY day
        """
    )
    fun observeQuarterHours(): Flow<List<DayCount>>

    /** [observeQuarterHours] from [since] on: the reviews the streak still has to count are recent. */
    @Query(
        """
        SELECT reviewedAt / 900000 AS day, COUNT(*) AS count, SUM(durationMs) AS millis
        FROM reviews WHERE reviewedAt >= :since GROUP BY day ORDER BY day
        """
    )
    fun observeQuarterHoursSince(since: Long): Flow<List<DayCount>>

    /** [observeQuarterHours] from [since] on, read once. */
    @Query(
        """
        SELECT reviewedAt / 900000 AS day, COUNT(*) AS count, SUM(durationMs) AS millis
        FROM reviews WHERE reviewedAt >= :since GROUP BY day ORDER BY day
        """
    )
    suspend fun quarterHoursSince(since: Long): List<DayCount>

    /** How long each answer from [since] up to, but not at, [until] took, in the order they were given. */
    @Query(
        """
        SELECT entryId, direction, reviewedAt, stateBefore, durationMs FROM reviews
        WHERE reviewedAt >= :since AND reviewedAt < :until ORDER BY reviewedAt
        """
    )
    suspend fun answerTimes(since: Long, until: Long): List<AnswerTime>

    /** The words answered from [since] up to, but not at, [until], by each topic they are in, among [topics]. */
    @Query(
        """
        SELECT t.topic AS topic, COUNT(DISTINCT r.entryId) AS words
        FROM reviews r JOIN entry_topics t ON t.entryId = r.entryId
        WHERE r.reviewedAt >= :since AND r.reviewedAt < :until AND t.topic IN (:topics)
        GROUP BY t.topic
        """
    )
    fun observeTopicWords(topics: List<String>, since: Long, until: Long): Flow<List<TopicWords>>

    /** Reviews of words in any of [topics], so Stars and points can show topics apart from other reviews. */
    @Query("SELECT COUNT(*) FROM reviews WHERE entryId IN (SELECT entryId FROM entry_topics WHERE topic IN (:topics))")
    fun observeTopicReviews(topics: List<String>): Flow<Int>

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

    /** Known words reviewed from [since] to [until] without a miss, in the order of their last review. */
    @Query(
        """
        SELECT r.entryId FROM reviews r JOIN entries e ON e.id = r.entryId JOIN ($CARD_SUMMARY) a ON a.entryId = r.entryId
        WHERE r.reviewedAt >= :since AND r.reviewedAt < :until AND e.type != 'Sentence' AND ($LEARNED OR $MARKED)
        GROUP BY r.entryId
        HAVING MIN(r.rating) > 1
        ORDER BY MAX(r.reviewedAt), r.entryId
        """
    )
    suspend fun keptWords(since: Long, until: Long): List<String>

    /**
     * Words forgotten at least twice since [since], most often first, leaving out words set aside and
     * those that study passes over, such as one from a region that isn't among [regions].
     * Only a word that had been learned can be forgotten: "Again" during a new word's first steps
     * is still learning it, and doesn't count.
     */
    @Query(
        """
        SELECT e.id AS id, e.term AS term, e.gloss AS gloss, COUNT(*) AS misses
        FROM reviews r JOIN entries e ON e.id = r.entryId
        WHERE r.reviewedAt >= :since AND r.rating = 1 AND r.stateBefore = 'Review' AND e.type != 'Sentence'
            AND NOT EXISTS (SELECT 1 FROM cards c WHERE c.entryId = r.entryId AND c.flag = 'Ignored')
            AND ((e.region IN (:regions) AND NOT ($UNLISTED)) OR EXISTS (SELECT 1 FROM cards c WHERE c.entryId = r.entryId AND c.priority > 0))
        GROUP BY e.id
        HAVING COUNT(*) >= 2
        ORDER BY misses DESC, MAX(r.reviewedAt) DESC
        LIMIT :limit
        """
    )
    fun observeHardWords(since: Long, regions: List<String>, limit: Int): Flow<List<HardWord>>
}

@Dao
interface NoteDao {
    @Query("SELECT text FROM notes WHERE entryId = :entryId")
    fun observe(entryId: String): Flow<String?>

    @Query("SELECT * FROM notes WHERE entryId IN (:ids)")
    suspend fun forEntries(ids: List<String>): List<NoteEntity>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    /** Every note on a word, the last changed first. */
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC, entryId")
    fun observeAll(): Flow<List<NoteEntity>>

    @Upsert
    suspend fun upsert(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE entryId IN (:ids)")
    suspend fun deleteAll(ids: List<String>)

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
            COALESCE(a.flagRank, 0) AS flagRank, COALESCE(a.newCards, 0) AS newCards, COALESCE(a.learnedCards, 0) AS learnedCards,
            COALESCE(a.totalCards, 0) AS totalCards, COALESCE(a.priority, 0) AS priority
        FROM entry_topics t
        JOIN entries e ON e.id = t.entryId
        LEFT JOIN ($SUMMED_CARDS WHERE entryId IN (SELECT entryId FROM entry_topics WHERE topic = :topic) GROUP BY entryId) a ON a.entryId = e.id
        WHERE t.topic = :topic AND e.region IN (:regions)
        ORDER BY e.level, COALESCE(e.rank, 999999), e.term COLLATE NOCASE
        """
    )
    fun observeEntries(topic: String, regions: List<String>): Flow<List<EntryRow>>
}
