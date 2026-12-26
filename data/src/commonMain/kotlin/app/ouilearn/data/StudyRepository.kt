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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.srs.Scheduled
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LevelCount
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.PART_ALL
import app.ouilearn.data.db.PART_PHRASES
import app.ouilearn.data.db.PART_WORDS
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.writeTransaction
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

data class Undo(val before: CardEntity, val after: CardEntity, val reviewId: Long)

/** What takes back a mark: every card of the word [id] as it was [before] the mark and as it was left [after] it. */
data class MarkUndo(val id: String, val before: List<CardEntity>, val after: List<CardEntity>)

/** Which slice of today's single FSRS queue to study in a session. */
enum class StudyMode { All, ReviewsOnly, NewOnly }

/**
 * Cards past the day's limits that the learner asked for: [reviews] the daily maximum held back, or
 * [fresh] new cards on top of the day's allowance. They come from the same queue in the same order;
 * nothing is stored, so the next day starts from the usual limits.
 */
data class Extra(val reviews: Int = 0, val fresh: Int = 0) {
    val none get() = reviews <= 0 && fresh <= 0
}

/**
 * What a session holds on a study day besides new cards, the review words [held] back by the daily
 * maximum, and whether new cards are paused because of what waits ([behind]).
 *
 * [onBreak] is true for a learner who is back from a break, until what waits is down to their daily goal
 * ([AfterBreak]); [away] until their first answer since. [fewNew] says that new cards would wait, and that
 * [a few][AfterBreak.few] a day come at the learner's word. [learning] is how many of [count] are in
 * their learning steps. [breakFrom] is the last answer before the break, and [spread] the reviews of a day
 * while the learner has them spread ([Spread]).
 */
data class Due(
    val count: Int,
    val held: Int,
    val behind: Boolean,
    val onBreak: Boolean = false,
    val away: Boolean = false,
    val learning: Int = 0,
    val fewNew: Boolean = false,
    val breakFrom: Long? = null,
    val spread: Int? = null,
) {
    /** Every card that waits, whatever the daily maximum lets through. */
    val waiting: Int get() = count + held

    /**
     * What the app offers at once, with [fresh] new cards to be had: all of it, or after a break as many
     * cards as the daily [goal], unless its reviews are [spread]. Today, the widget, and the reminder all show this number.
     */
    fun offered(goal: Int, fresh: Int): Offered {
        val new = if (behind) 0 else if (fewNew) AfterBreak.few(fresh, goal) else fresh
        return if (onBreak && spread == null) AfterBreak.batch(learning, count - learning, new, goal, fewNew) else Offered(count, new)
    }
}

/** Cards offered at once: [due] to review and [fresh] new ones. */
data class Offered(val due: Int, val fresh: Int) {
    val cards: Int get() = due + fresh
}

/** Cards in their learning steps today whose step isn't over yet, and when the next one is. */
data class StepsWaiting(val count: Int = 0, val nextAt: Long? = null)

/** The level to offer next, with the share of the words of [from] that the learner has started. */
data class NextLevel(val from: Level, val to: Level, val percent: Int)

/** An easier level the learner seems to know, with how many of its words are still to check. */
data class KnownLevel(val level: Level, val left: Int)

/** Something the app suggests once, when the learner's progress calls for it. */
sealed interface Offer {
    /** Tells it from the others, and is kept in [Settings.declinedOffers]. Stored, so never change how one is written. */
    val key: String

    /** What is kept there when the learner says no, or has marked the words they know. */
    val answers: List<String> get() = listOf(key)

    data class HigherLevel(val next: NextLevel) : Offer {
        override val key get() = "level-${next.to.name}"
    }

    data class KnownWords(val known: KnownLevel) : Offer {
        override val key get() = "known-${known.level.name}"
    }

    /** Cards the learner had started, paused by an update that gave them to the other region. Each is asked about once. */
    data class PausedCards(val cards: List<PausedCard>) : Offer {
        override val key get() = "paused"
        override val answers get() = cards.map { answer(it.id) }

        companion object {
            fun answer(id: String) = "paused-$id"
        }
    }
}

/**
 * The day's queue and the answers to it. Every change goes through [saver], so one that can't be
 * saved is kept and tried again rather than lost.
 */
class StudyRepository(private val db: OuiDatabase, private val saver: Saver = Saver.Once) {

    fun scheduler(settings: Settings): Fsrs {
        val retention = settings.desiredRetention.toDouble().coerceIn(0.7, 0.99)
        val day = StudyDay(settings.dayStartHour)
        return Fsrs(
            desiredRetention = retention,
            elapsedDays = { from, to ->
                when {
                    // An answer from while the clock had lost its date is no older than the app. Taken for
                    // years ago, a word just learned would look as if it had been remembered all that time.
                    from < LookUps.CLOCK_LOST && to >= LookUps.CLOCK_LOST -> 1.0
                    settings.studyDayIntervals -> (day.dayNumber(to) - day.dayNumber(from)).toDouble()
                    else -> (to - from) / DAY_MILLIS
                }
            },
            dueAfter = day::after,
        )
    }

    /** Whether any card was ever answered here. */
    suspend fun hasReviews(): Boolean = db.reviews().countSince(0, Long.MAX_VALUE) > 0

    suspend fun buildQueue(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
    ): List<CardEntity> = buildSession(settings, topic, mode, now, extra).cards

    /**
     * Today's cards in order, and which of them are easier words mixed in from below the learner's level.
     * [inBatches] says that they are more than the app offers at once, for a learner back from a break ([Due.offered]).
     */
    data class Session(val cards: List<CardEntity>, val easier: Set<String>, val inBatches: Boolean = false)

    suspend fun buildSession(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
    ): Session {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        val scope = StudyScope(settings)
        val directions = scope.directions

        val includeReviews = mode != StudyMode.NewOnly
        val includeNew = mode != StudyMode.ReviewsOnly

        val due = if (topic == null) observeDue(settings, now).first() else null
        val onBreak = due?.onBreak == true
        val inBatches = onBreak && due.spread == null
        // Only reviews of graduated cards count against the limit, so the steps of today's new cards
        // and of forgotten cards never crowd out the reviews that are due.
        val reviewsLeft = if (!includeReviews) 0 else
            (mostReviews(settings, due?.spread) - db.reviews().countGraduatedSince(dayStart, day.end(now))).coerceAtLeast(0) + extra.reviews.coerceAtLeast(0)
        val learning = if (!includeReviews) emptyList() else db.cards().learning(scope, until = day.end(now), topic)
        val learningIds = learning.map { it.entryId }.toSet()
        // One direction of a word per day: « chat » just before "cat" would give the answer away.
        // The query skips a card whose other direction was already studied today, and distinctBy
        // keeps one of the directions that are due together. The other ones come up on a later day.
        // So the query reads up to one card per direction studied for each review left. After a break
        // it reads them all, since the likeliest to be remembered are picked from everything that waits.
        val waiting = if (reviewsLeft == 0) emptyList() else db.cards().due(
            scope,
            until = day.end(now),
            dayStart = dayStart,
            limit = if (onBreak) NO_LIMIT else reviewsLeft * directions.size + learningIds.size,
            topic = topic,
        ).filter { it.entryId !in learningIds }
        val reviews = when {
            onBreak -> scheduler(settings).let { fsrs -> waiting.shuffled().sortedByDescending { fsrs.retrievability(it.memory(), now) } }
                .distinctBy { it.entryId }.take(reviewsLeft)
            else -> waiting.distinctBy { it.entryId }.shuffled().take(reviewsLeft)
        }
        val busy = learningIds + reviews.map { it.entryId }

        if (!includeNew) return Session(learning + reviews, emptySet(), inBatches)

        val introduced = db.cards().introducedSince(dayStart, day.end(now))
        // A topic session is something the learner asked for, so it gets a few new cards even
        // when the daily allowance is used up, or when new cards are paused.
        val newLeft = when {
            topic != null -> maxOf(settings.newPerDay - introduced, TOPIC_SESSION_NEW)
            // Paused cards stay out of the day's session, and a learner who asks for new cards alone has them.
            due?.behind == true && mode != StudyMode.NewOnly -> 0
            due?.fewNew == true && mode != StudyMode.NewOnly -> (AfterBreak.few(settings.newPerDay, settings.dailyGoal) - introduced).coerceAtLeast(0) + extra.fresh.coerceAtLeast(0)
            else -> (settings.newPerDay - introduced).coerceAtLeast(0) + extra.fresh.coerceAtLeast(0)
        }
        // What a new word is kept apart from: the cards above, and what was answered earlier today.
        val met = if (newLeft == 0) emptySet() else busy + db.cards().metSince(dayStart, day.end(now))
        val metLinks = links(met)
        // Easier words the learner hasn't sorted yet can take a few of today's new-card slots, so
        // they get checked a little at a time instead of in one long sorting session.
        val easierBefore = if (topic != null || newLeft == 0 || !settings.mixEasierWords) 0 else
            db.cards().introducedBelowSince(dayStart, day.end(now), settings.startLevel.name)
        val today = day.dayNumber(now)
        val slots = if (topic != null || !settings.mixEasierWords) 0 else
            minOf(newLeft, (settings.mostEasier(introduced + newLeft, today) - easierBefore).coerceAtLeast(0))
        // More than the slots, for the words that wait for another day.
        val easierIds = if (slots == 0) emptyList() else untriaged(settings, slots * 2)
        val easierCards = if (easierIds.isEmpty()) emptyList() else {
            val byEntry = db.cards().forEntries(easierIds).groupBy { it.entryId }
            easierIds.mapNotNull { id ->
                // A word is never met first by ear.
                val cards = byEntry[id].orEmpty().filter { it.direction.name in directions && it.direction != Direction.Listening }
                cards.firstOrNull { it.direction == Direction.Recognition } ?: cards.firstOrNull()
            }
        }
        val easierToday = minOf(slots, easierCards.size)
        val freshLeft = newLeft - easierToday
        val random = settings.newCardOrder == NewCardOrder.Random
        // Yesterday's words come back in the other direction ahead of every word not met yet, so on
        // their own they would leave some days with hardly a new word. Each direction gets its turn.
        val takesTurns = scope.staggered
        // With fewer new cards than directions, a word not met yet opens some of the days instead, or the
        // hundreds of words that come back after moving up a level would take every one of them.
        fun unmetOpens(left: Int) = left < directions.size && today % directions.size == 0L
        fun turnsForMet(left: Int) = if (unmetOpens(left)) (left - 1).coerceAtLeast(0) else (left * (directions.size - 1) + directions.size - 1) / directions.size
        var started: Map<String, Started>? = null
        suspend fun freshPart(only: String?, part: Int): List<CardEntity> {
            // A word can have a new card in every direction studied, and one that is busy in all but one.
            val each = maxOf(directions.size, 2)
            val limit = (freshLeft + easierIds.size) * each + busy.size * (each - 1)
            suspend fun read(sentences: Boolean, among: List<String> = directions) =
                db.cards().fresh(scope, dayStart, day.end(now), limit, random, part, topic = only, directions = among, sentences = sentences)
            val rows = read(scope.sentences)
            // Sentences queued by lessons sort ahead of ordinary words, and only a share of them is
            // taken each day. After a few lessons they could fill the query on their own, leaving no
            // words and not even the ones the learner asked for. So when asked-for cards may have
            // filled it, the words are read again without sentences; those not yet in come after, in
            // the same order.
            val crowded = scope.sentences && only == null && part != PART_PHRASES && rows.size >= limit && rows.any { it.priority > 0 }
            val words = if (crowded) read(sentences = false) else emptyList()
            // Turning listening cards on makes hundreds of cards of words already met, which could fill
            // the query in the same way.
            val allMet = takesTurns && rows.size >= limit && rows.count { it.direction == Direction.Recognition } < freshLeft
            val unmet = if (allMet) read(scope.sentences, listOf(Direction.Recognition.name)) else emptyList()
            // The other way round, words already met can sit far behind a long list of words asked for, and
            // anywhere in a random order.
            val metShort = takesTurns && rows.size >= limit && rows.count { it.direction != Direction.Recognition } < turnsForMet(freshLeft)
            val met = if (metShort) read(sentences = false, directions - Direction.Recognition.name) else emptyList()
            return (rows + words + unmet + met).filter { it.entryId !in busy }.distinctBy { it.entryId }
        }
        // The most frequent words are nearly all verbs and small words. A beginner's first forty have people,
        // food, and places among them, and then the words go on by frequency.
        suspend fun openingFirst(words: List<CardEntity>, only: String?): List<CardEntity> {
            if (settings.startLevel != Level.A1 || Level.A1 !in settings.levels || EntryType.Word !in settings.types) return words
            if (only != null || settings.topics.isNotEmpty() || FREQUENCY_DECK !in settings.decks) return words
            val counts = started ?: startedByLevel().also { started = it }
            if ((counts[Level.A1.name]?.words ?: 0) >= OPENING_WORDS.size) return words
            val cards = db.cards().forEntries(OPENING_WORDS).filter {
                it.state == CardState.New && it.flag == Flag.None && it.priority == 0 && it.entryId !in met && it.direction != Direction.Listening &&
                    it.direction.name in directions && (!takesTurns || it.direction == Direction.Recognition)
            }.sortedBy { OPENING_WORDS.indexOf(it.entryId) }
            val ordinary = words.indexOfFirst { it.priority == 0 && !it.entryId.startsWith(DeckRepository.CUSTOM_PREFIX) }.let { if (it < 0) words.size else it }
            return (words.take(ordinary) + cards + words.drop(ordinary)).distinctBy { it.entryId }
        }
        // In random order each level is shuffled as a whole. Otherwise the frequency words and the
        // expressions and idioms are read apart, each in its own order, and mixed level by level.
        suspend fun freshCards(only: String?): List<CardEntity> {
            if (random) return freshPart(only, PART_ALL)
            val words = openingFirst(freshPart(only, PART_WORDS), only)
            val phrases = freshPart(only, PART_PHRASES)
            if (words.isEmpty() || phrases.isEmpty()) return words + phrases
            val entries = db.entries().getAll((words + phrases).map { it.entryId }).associateBy { it.id }
            val startLevel = settings.startLevel.ordinal
            fun group(card: CardEntity): Int {
                val entry = entries[card.entryId]
                val level = Level.entries.indexOfFirst { it.name == entry?.level }.let { if (it < 0) Level.entries.size else it }
                val asked = when {
                    card.priority >= ASKED -> 0
                    card.priority > 0 -> 1000
                    else -> 2000
                }
                return asked + (if (entry?.custom == true) 0 else 100) +
                    (if (level < startLevel) 10 else 0) + level
            }
            val counts = started ?: startedByLevel().also { started = it }
            // A beginner's first cards are « bonjour » and « merci », not « être » and « pas ».
            val firstCards = if (settings.startLevel == Level.A1) ORDINARY_CARDS + Level.A1.ordinal else null
            return mixPhrases(
                words, phrases, settings.phraseEvery, ::group,
                opening = { if (it == firstCards) OPENING_PHRASES else 0 },
            ) { counts[Level.entries.getOrNull(it % 10)?.name] ?: Started(0, 0) }
        }
        val waitingNew = if (freshLeft == 0) emptyList() else freshCards(topic)
        // Sentences from lessons and mistakes come with the words asked for, but take at most a third
        // of the day's new cards, so a day of lessons doesn't stall the words for days after it. The
        // rest wait their turn. They come off the top: in the turns below they would only use up those
        // of the words not met yet, which sort behind them.
        val sentenceIds = if (topic != null) emptySet() else
            waitingNew.filter { it.priority > 0 }.map { it.entryId }.distinct()
                .chunked(QUERY_CHUNK).flatMap { db.entries().sentencesAmong(it) }.toSet()
        val queued = waitingNew.filter { it.entryId in sentenceIds }.distinctBy { it.entryId }
        val sentences = if (queued.isEmpty()) emptyList() else {
            val ofToday = sentenceShare(introduced - easierBefore + freshLeft, today, directions.size) - db.cards().introducedSentencesSince(dayStart, day.end(now))
            queued.take(ofToday.coerceIn(0, freshLeft))
        }
        val wordsLeft = freshLeft - sentences.size
        fun inTurns(cards: List<CardEntity>): List<CardEntity> {
            if (!takesTurns) return cards
            val (unmet, met) = cards.partition { it.direction == Direction.Recognition }
            return takeTurns(unmet, met, metForEach = directions.size - 1, unmetOpens(wordsLeft))
        }
        val usual = inTurns(waitingNew.filter { it.entryId !in sentenceIds })
        // Words the learner added on purpose come first, as the sheet that adds them says, ahead of
        // the topics they chose to start with. Those fill the rest of today's new cards before
        // anything else, taking turns so each gets a share. Once all their words have been started,
        // the usual order carries on.
        // A word asked for comes back in its other direction in turn with new ones, like any other. Moving
        // up a level asks for hundreds of these at once, so they get their turns and no more.
        val turns = turnsForMet(wordsLeft)
        var metTaken = 0
        val asked = if (topic != null) emptyList() else usual
            .filter { it.priority > 0 }
            .distinctBy { it.entryId }
            .filter { !takesTurns || it.direction == Direction.Recognition || metTaken++ < turns }
            .take(wordsLeft)
        val askedIds = asked.map { it.entryId }.toSet()
        // An easier word gives way to the one asked for that says the same.
        val easier = if (easierToday == 0) emptyList() else apart(easierCards, met + askedIds, metLinks + links(askedIds)).take(easierToday)
        val easierNow = easier.map { it.entryId }.toSet()
        val first = if (topic != null || wordsLeft - asked.size <= 0) emptyList() else {
            takeTurns(settings.firstTopics.filter { it in settings.topics }.sorted().map { inTurns(freshCards(it)) })
                .filter { it.entryId !in askedIds && it.entryId !in easierNow }
                .distinctBy { it.entryId }
                .take(wordsLeft - asked.size)
        }
        val candidates = (asked + first + usual).filter { it.entryId !in easierNow }.distinctBy { it.entryId }
        val starting = asked.filter { !takesTurns || it.direction == Direction.Recognition }.map { it.entryId }.toSet()
        val startedToday = if (askedIds.isEmpty()) emptySet() else db.cards().askedForAndStartedSince(dayStart, day.end(now)).toSet()
        val chosen = apart(candidates, met + easierNow, metLinks + links(easierNow), askedIds, starting, startedToday).take(wordsLeft)
        // Those that come back go between the others, so a learner who stops halfway meets new words too.
        val words = if (asked.any { it.direction != Direction.Recognition }) inTurns(chosen) else chosen
        // With no words left, as with a level finished, the day is filled with the sentences that wait.
        val fresh = interleave(words, sentences + queued.drop(sentences.size).take(wordsLeft - words.size))

        val within = (settings.dailyGoal.coerceAtLeast(1) - learning.size).coerceAtLeast(0).takeIf { due?.fewNew == true && mode == StudyMode.All }
        return Session(learning + AfterBreak.order(reviews, interleave(fresh, easier), within), easierNow, inBatches)
    }

    /**
     * How many of [cards] new ones on study day [today] are sentences: one in [SENTENCE_SHARE] at most. With
     * fewer cards than that, a sentence comes every few days, so someone who takes one a day gets words as well.
     * Words not met yet open one day in as many as there are [directions]. With as many directions as the share,
     * those would always be the days of a sentence, so it moves by a day each round.
     */
    private fun sentenceShare(cards: Int, today: Long, directions: Int): Int {
        if (cards >= SENTENCE_SHARE) return cards / SENTENCE_SHARE
        val day = if (directions == SENTENCE_SHARE) today + today / SENTENCE_SHARE else today
        return if (day % SENTENCE_SHARE < cards) 1 else 0
    }

    /**
     * [cards] with two words for one thing on different days: « une fin de semaine » waits when « un
     * week-end » comes before it or is in [met]. A pair met together is hard to keep apart. Such a card
     * only goes behind the others, so a day never has fewer new cards for it. One the learner [asked] for
     * keeps its place, unless they asked for both, as a lesson that teaches the pair does: then it waits
     * when the other is [starting] now or has [startedToday]. [metLinks] are the [links] of [met].
     */
    private suspend fun apart(
        cards: List<CardEntity>,
        met: Set<String>,
        metLinks: Map<String, Set<String>>,
        asked: Set<String> = emptySet(),
        starting: Set<String> = emptySet(),
        startedToday: Set<String> = emptySet(),
    ): List<CardEntity> {
        val links = metLinks + links(cards.map { it.entryId })
        if (links.isEmpty()) return cards
        val coming = HashSet(met)
        val askedComing = HashSet(startedToday)
        val (now, later) = cards.partition { card ->
            val id = card.entryId
            val among = if (id in asked) askedComing else coming
            val pair = links[id].orEmpty().any { it in among } || among.any { id in links[it].orEmpty() }
            if (!pair) {
                coming += id
                if (id in starting) askedComing += id
            }
            !pair
        }
        return now + later
    }

    /** The words that each of [ids] names as another word for the same thing, for those that name one. */
    private suspend fun links(ids: Collection<String>): Map<String, Set<String>> =
        ids.distinct().chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }
            .filter { LINK in it.json }
            .associate { row -> row.id to DeckParser.decodeEntry(row.json).let { e -> (e.variants + e.synonyms).mapNotNullTo(HashSet()) { it.card } } }

    /**
     * Cards for practising [topic] freely: up to [PRACTICE_WORDS] of its words, one direction each,
     * started words before new ones. Nothing here or in the session is written to the database.
     */
    suspend fun practiceSession(settings: Settings, topic: String): List<CardEntity> =
        db.cards().practice(StudyScope(settings), topic, limit = PRACTICE_WORDS * 2).distinctBy { it.entryId }.take(PRACTICE_WORDS)

    /**
     * Cards for practising [words] freely, such as those that keep slipping: one direction each, the
     * one forgotten most, in the order given. As in [practiceSession], nothing is written.
     */
    suspend fun practiceWords(settings: Settings, words: List<String>): List<CardEntity> {
        val directions = settings.studyDirections
        val cards = words.distinct().chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }
            .filter { it.flag != Flag.Ignored && it.direction in directions }
            .groupBy { it.entryId }
        return words.distinct().mapNotNull { id -> cards[id]?.maxByOrNull { it.lapses } }
    }

    /**
     * How many cards [buildQueue] would show besides new ones, by the same rules: every card in its
     * learning steps, then one direction per word, up to what is left of the daily review limit.
     */
    fun observeDueCount(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        observeDue(settings, now).map { it.count }

    /**
     * [observeDueCount], [observeReviewsHeld], and [observeBehind] from one read of the database. Today,
     * the widget, and the reminder use it, so the number they show is the number a session holds.
     */
    fun observeDue(settings: Settings, now: Long = nowMillis()): Flow<Due> = combine(
        db.cards().observeLearningCount(StudyScope(settings), until = StudyDay(settings.dayStartHour).end(now)),
        observeReviewLoad(settings, now),
        observeReturn(settings, now),
    ) { learning, reviews, back ->
        // The words due and those done add up to the same all day. Once they fit in one day the spread is over, and the break with it.
        val chosen = Spread.chosen(settings, back.from)
        val spread = chosen?.takeIf { reviews.words + reviews.graduated > it }
        val onBreak = if (chosen != null) spread != null else AfterBreak.holds(learning + reviews.words, settings.dailyGoal, back.noted, back.away)
        val shown = minOf(reviews.words, (mostReviews(settings, spread) - reviews.graduated).coerceAtLeast(0))
        val held = reviews.words - shown
        val wait = spread != null || settings.pauseNewWhenBehind && held > 0 || onBreak && AfterBreak.newWait(settings, back.away)
        val asked = onBreak && AfterBreak.newWordsBack(settings, back.away)
        Due(
            count = learning + shown,
            held = held,
            behind = wait && !asked,
            fewNew = wait && asked,
            onBreak = onBreak,
            away = back.away,
            learning = learning,
            breakFrom = back.from.takeIf { onBreak },
            spread = spread,
        )
    }

    /** The most reviews of a day: the daily maximum, or the day's part of those that are [spread]. */
    private fun mostReviews(settings: Settings, spread: Int?): Int = minOf(settings.maxReviewsPerDay, spread ?: Int.MAX_VALUE)

    /**
     * Whether a learner is still [away], with no answer since a break, and whether a break that was [noted]
     * is one. [from] is the last answer before the break they are back from.
     */
    private data class Return(val away: Boolean, val noted: Boolean, val from: Long?)

    /**
     * Where the learner stands on the study day of [now]. A noted break counts once an answer has followed
     * it. Without one, and with the last answer recent, it was noted by a clock that was ahead.
     */
    private fun observeReturn(settings: Settings, now: Long): Flow<Return> {
        val day = StudyDay(settings.dayStartHour)
        val noted = settings.afterBreak
        return db.reviews().observeLast(before = day.end(now)).map { last ->
            val away = last != null && AfterBreak.away(day.dayNumber(now) - day.dayNumber(last))
            val holds = noted != null && last != null && (away || last > noted)
            Return(away, holds, from = if (away) last else noted.takeIf { holds })
        }.distinctUntilChanged()
    }

    /**
     * Where the learner stands after a break ([Due.onBreak]), and null when they aren't back from one.
     * What waits is only counted when it can matter, so that following this costs next to nothing for
     * everyone else.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeBreak(settings: Settings, now: Long): Flow<OnBreak?> =
        observeReturn(settings, now)
            .flatMapLatest { if (it.away || it.noted) observeDue(settings, now).map { due -> if (due.onBreak) OnBreak(due.away, due.spread != null) else null } else flowOf(null) }
            .distinctUntilChanged()

    internal data class OnBreak(val away: Boolean, val spread: Boolean)

    /** The study days since the first answer after the break that [settings] have noted, or null before it. */
    suspend fun daysBack(settings: Settings, now: Long = nowMillis()): Long? {
        val day = StudyDay(settings.dayStartHour)
        val since = settings.afterBreak?.let { db.reviews().firstAfter(it) } ?: return null
        return day.dayNumber(now) - day.dayNumber(since)
    }

    /** Whether the learner was away between the answer at [last] and the next one. */
    suspend fun isBreakAfter(settings: Settings, last: Long): Boolean {
        val day = StudyDay(settings.dayStartHour)
        val next = db.reviews().firstAfter(last) ?: return false
        return AfterBreak.away(day.dayNumber(next) - day.dayNumber(last))
    }

    /** The new cards of the study day of [now] ([AfterBreak.newPerDay]). */
    fun observeNewPerDay(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        if (settings.spreadPerDay == null && !AfterBreak.newWait(settings, away = false)) flowOf(settings.newPerDay.coerceAtLeast(0))
        else observeBreak(settings, now).map { AfterBreak.newPerDay(settings, onBreak = it != null, away = it?.away == true, spread = it?.spread == true) }

    /**
     * How many words a session could start on the study day of [now], by the same rules as [buildSession],
     * counted up to [limit]. With [besideReviews] it is a session that has the day's reviews too.
     */
    fun observeFreshCount(settings: Settings, now: Long, limit: Int, besideReviews: Boolean): Flow<Int> {
        val day = StudyDay(settings.dayStartHour)
        return db.cards().observeFreshCount(StudyScope(settings), day.start(now), day.end(now), limit, besideReviews)
    }

    /** When the last answer by the end of the study day of [now] was given, or null when there is none. */
    suspend fun lastAnswer(settings: Settings, now: Long = nowMillis()): Long? = db.reviews().last(before = StudyDay(settings.dayStartHour).end(now))

    /** The last study day before that of [now] with an answer, or null when there is none. */
    suspend fun lastStudied(settings: Settings, now: Long = nowMillis()): StudiedDay? {
        val day = StudyDay(settings.dayStartHour)
        val last = db.reviews().last(before = day.start(now)) ?: return null
        return StudiedDay(
            daysAgo = (day.dayNumber(now) - day.dayNumber(last)).toInt(),
            cards = db.reviews().countSince(day.start(last), day.end(last)),
        )
    }

    /**
     * How many review words are due today beyond what the daily maximum lets through. A learner who
     * has done the day's reviews can ask for them with [Extra.reviews].
     */
    fun observeReviewsHeld(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        observeDue(settings, now).map { it.held }

    /** The review [words] due today, and how many reviews of [graduated] cards the day has had. */
    private class ReviewLoad(val words: Int, val graduated: Int)

    private fun observeReviewLoad(settings: Settings, now: Long): Flow<ReviewLoad> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        return combine(
            db.cards().observeDueWordCount(StudyScope(settings), until = day.end(now), dayStart = dayStart),
            db.reviews().observeGraduatedSince(dayStart, day.end(now)),
            ::ReviewLoad,
        )
    }

    /**
     * Of the cards [observeDueCount] counts, those in a learning step that isn't over yet. It emits
     * again as each step ends, so a screen can say "ready" only for cards a session would show at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeStepsWaiting(settings: Settings, now: Long = nowMillis(), clock: () -> Long = { nowMillis() }): Flow<StepsWaiting> {
        val day = StudyDay(settings.dayStartHour)
        return db.cards().observeLearningDue(StudyScope(settings), until = day.end(now)).transformLatest { dues ->
            while (true) {
                val at = clock()
                val later = dues.filter { it > at }
                emit(StepsWaiting(later.size, later.firstOrNull()))
                val next = later.firstOrNull() ?: break
                // A delay stops counting while the device sleeps, so it is kept short and the clock read again.
                delay((next - at + STEP_SLACK_MS).coerceAtMost(STEP_CHECK_MS))
            }
        }.distinctUntilChanged()
    }

    private suspend fun startedByLevel(): Map<String, Started> =
        db.cards().startedByLevel().groupBy { it.level }.mapValues { (_, rows) ->
            Started(words = rows.filterNot { it.phrase }.sumOf { it.count }, phrases = rows.filter { it.phrase }.sumOf { it.count })
        }

    /** The first item of each list, then the second of each, and so on, so several topics share the new cards evenly. */
    private fun <T> takeTurns(lists: List<List<T>>): List<T> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }

    /**
     * [metForEach] of [met], then one of [unmet], and so on; when one list runs out, the rest of the
     * other. Words already met open, unless [unmetOpens].
     */
    private fun takeTurns(unmet: List<CardEntity>, met: List<CardEntity>, metForEach: Int, unmetOpens: Boolean): List<CardEntity> {
        if (unmet.isEmpty() || met.isEmpty()) return unmet + met
        if (unmetOpens) return unmet.take(1) + takeTurns(unmet.drop(1), met, metForEach, unmetOpens = false)
        val out = ArrayList<CardEntity>(unmet.size + met.size)
        var m = 0
        for (card in unmet) {
            repeat(metForEach) { if (m < met.size) out += met[m++] }
            out += card
        }
        while (m < met.size) out += met[m++]
        return out
    }

    fun preview(card: CardEntity, settings: Settings, now: Long = nowMillis()): Map<Rating, Scheduled> =
        scheduler(settings).preview(card.memory(), now, seed(card))

    /**
     * True when new cards are paused: [Settings.pauseNewWhenBehind] is on, and more review words are
     * due today than the daily review limit leaves room for, or the learner is back from a break and
     * wants new words to wait ([Settings.newWaitAfterBreak]). They wait too while reviews are spread ([Spread]).
     */
    fun observeBehind(settings: Settings, now: Long = nowMillis()): Flow<Boolean> =
        if (!settings.pauseNewWhenBehind && settings.spreadPerDay == null) flowOf(false) else observeDue(settings, now).map { it.behind }

    /**
     * Waits until the answers given so far are saved. A session made before that would hold the same
     * cards again as they were, and count a second answer to each.
     */
    suspend fun settle() = saver.save { }

    /**
     * Saves an answer to [card], and returns the card after it with what takes the answer back. The
     * answer goes to the card as it is stored by then: a mark or a reset made before it can still have
     * been waiting to be saved when the screen read [card]. Nothing is saved for a card deleted since.
     */
    suspend fun grade(
        card: CardEntity,
        rating: Rating,
        settings: Settings,
        durationMs: Long,
        now: Long = nowMillis(),
    ): Pair<CardEntity, Undo> {
        var undo = Undo(before = card, after = card, reviewId = 0L)
        // Progress writes finish even when the screen that asked for them closes: grading the last
        // card and leaving at once would otherwise roll the review back.
        saver.save { again ->
            db.writeTransaction {
                // A failure can come after the answer went in, and the same answer must not count twice.
                if (again && db.reviews().idOf(card.entryId, card.direction, now) == undo.reviewId) return@writeTransaction
                val stored = db.cards().forEntry(card.entryId).firstOrNull { it.direction == card.direction } ?: return@writeTransaction
                undo = answer(stored, rating, settings, durationMs, now)
            }
        }
        return undo.after to undo
    }

    private suspend fun answer(card: CardEntity, rating: Rating, settings: Settings, durationMs: Long, now: Long): Undo {
        val result = scheduler(settings).review(card.memory(), rating, now, seed = seed(card))
        var updated = answered(card, result.memory, rating)
        // Only a card seen for the first time uses up one of today's new cards. A word sorted as
        // shaky or mastered was never introduced, and its later reviews are ordinary reviews.
        if (card.introducedAt == null && card.state == CardState.New) updated = updated.copy(introducedAt = now)
        // An easier word the learner didn't know after all is learned like any other: its other
        // direction, which would come after every harder word, follows in the next days.
        val gap = rating == Rating.Again && card.state == CardState.New && card.direction == Direction.Recognition && card.priority == 0 &&
            db.entries().levelOf(card.entryId).orEmpty().let { it.isNotEmpty() && it < settings.startLevel.name }
        if (gap) {
            updated = updated.copy(priority = ASKED)
            db.cards().setPriority(card.entryId, ASKED)
        }
        db.cards().upsert(updated)
        val reviewId = db.reviews().insert(
            ReviewEntity(
                entryId = card.entryId,
                direction = card.direction,
                reviewedAt = now,
                rating = rating.grade,
                stateBefore = card.state,
                intervalMinutes = result.interval.inWholeMinutes,
                durationMs = durationMs.coerceIn(0, MAX_COUNTED_MS),
            ),
        )
        return Undo(before = card, after = updated, reviewId)
    }

    /**
     * Takes an answer back. False, with nothing changed, when the card is no longer as the answer
     * left it: marked, reset, deleted or answered somewhere else since, which this would lose.
     */
    suspend fun undo(undo: Undo): Boolean = saver.save { again ->
        db.writeTransaction {
            val current = db.cards().forEntry(undo.after.entryId).firstOrNull { it.direction == undo.after.direction }
            // Taken back already, before the failure: a "no" would take back the answer before it as well.
            if (again && current == undo.before) return@writeTransaction true
            if (current != undo.after) return@writeTransaction false
            if (undo.after.priority != undo.before.priority) db.cards().setPriority(undo.before.entryId, undo.before.priority)
            db.cards().upsert(undo.before)
            // By its time: a restore since gives the reviews other ids.
            undo.after.lastReview?.let { db.reviews().idOf(undo.after.entryId, undo.after.direction, it) }?.let { db.reviews().delete(it) }
            true
        }
    }

    suspend fun setFlag(entryId: String, flag: Flag, settings: Settings, now: Long = nowMillis()) =
        setFlagAll(listOf(entryId), flag, settings, now)

    /** [setFlag] for a study session, which can take the mark back. */
    suspend fun mark(entryId: String, flag: Flag, settings: Settings, now: Long = nowMillis()): MarkUndo {
        val fsrs = scheduler(settings)
        var undo = MarkUndo(entryId, emptyList(), emptyList())
        saver.save { again ->
            db.writeTransaction {
                val before = db.cards().forEntry(entryId)
                // A failure can come after the mark went in, and [before] would then be the marked cards.
                if (again && before == undo.after) return@writeTransaction
                flagCards(entryId, flag, fsrs, now)
                undo = MarkUndo(entryId, before, after = db.cards().forEntry(entryId))
            }
        }
        return undo
    }

    /**
     * Takes a mark back: all the word's cards are as they were before it. False, with nothing changed, when
     * one of them is no longer as the mark left it, as for an answer. A listening card the word was given
     * since, with the mark on it, gets the flag it would have had without.
     */
    suspend fun undoMark(undo: MarkUndo): Boolean = saver.save { again ->
        db.writeTransaction {
            if (undo.before.isEmpty()) return@writeTransaction false
            val current = db.cards().forEntry(undo.id)
            val (marked, added) = current.partition { card -> undo.before.any { it.direction == card.direction } }
            val flag = undo.before.firstOrNull { it.direction == Direction.Recognition }?.flag?.takeIf { it != Flag.Shaky } ?: Flag.None
            val restored = undo.before + added.map { it.copy(flag = flag) }
            if (again && current.toSet() == restored.toSet()) return@writeTransaction true
            if (marked != undo.after || added.any { it.state != CardState.New }) return@writeTransaction false
            db.cards().upsertAll(restored)
            true
        }
    }

    /**
     * [setFlag] for many words in one transaction, so every open list is worked out again once
     * instead of once for each word.
     */
    suspend fun setFlagAll(entryIds: Collection<String>, flag: Flag, settings: Settings, now: Long = nowMillis()) {
        if (entryIds.isEmpty()) return
        val fsrs = scheduler(settings)
        saver.save {
            db.writeTransaction {
                for (entryId in entryIds) flagCards(entryId, flag, fsrs, now)
            }
        }
    }

    private suspend fun flagCards(entryId: String, flag: Flag, fsrs: Fsrs, now: Long) {
        val cards = db.cards().forEntry(entryId)
        val updated = cards.map { card ->
            when (flag) {
                Flag.Mastered -> card.withMemory(
                    Memory(
                        state = CardState.Review,
                        stability = maxOf(card.stability, MASTERED_STABILITY),
                        difficulty = if (card.state == CardState.New) 2.0 else card.difficulty,
                        // Fuzzed like any interval, so words sorted together don't all come back on one day.
                        due = fsrs.dueIn(fsrs.fuzzedIntervalDays(maxOf(card.stability, MASTERED_STABILITY), seed(card)), now),
                        lastReview = now,
                        reps = card.reps,
                        lapses = card.lapses,
                    ),
                ).copy(flag = flag)
                // The word is heard once it has settled, so a listening card not started yet waits for that without a mark.
                Flag.Shaky -> if (card.direction == Direction.Listening && card.state == CardState.New) {
                    card.copy(flag = Flag.None)
                } else if (card.state == CardState.New || card.stability > SHAKY_STABILITY) {
                    card.withMemory(
                        Memory(
                            state = CardState.Review,
                            stability = SHAKY_STABILITY,
                            difficulty = if (card.state == CardState.New) 6.0 else maxOf(card.difficulty, 6.0),
                            // Spread over the next three days, so a long sorting session doesn't fill one day.
                            due = fsrs.dueIn(Random(seed(card)).nextInt(1, SHAKY_SPREAD_DAYS + 1), now),
                            lastReview = now,
                            reps = card.reps,
                            lapses = card.lapses,
                        ),
                    ).copy(flag = flag)
                } else {
                    card.copy(flag = flag)
                }
                Flag.Ignored, Flag.None -> card.copy(flag = flag)
            }
        }
        db.cards().upsertAll(updated)
    }

    /**
     * The learner asks to study a word: it comes first among new cards. A word they had ignored comes
     * back, since every button that calls this says it adds the word to their cards.
     */
    suspend fun prioritise(entryId: String) = saver.save { db.cards().prioritise(entryId) }

    /** [prioritise] for many words in one transaction, so open lists update once. */
    suspend fun prioritiseAll(entryIds: Collection<String>) {
        if (entryIds.isEmpty()) return
        saver.save {
            db.writeTransaction { for (id in entryIds) db.cards().prioritise(id) }
        }
    }

    /**
     * Moves the key sentences of passed lessons to the front of the new cards, so they are reviewed
     * in the one queue from then on. Sentences already started, flagged or asked for are left as
     * they are, and so is an ignored one, so calling it again changes nothing. Returns how many were added.
     */
    suspend fun addLessonSentences(lessons: Collection<String>): Int = saver.save { addSentences(lessons) }.size

    /**
     * [addLessonSentences] for the transaction that brings a deck, leaving out the sentences in [except].
     * It doesn't go through [saver]: a save that waits for that transaction would hold it up for good.
     */
    internal suspend fun addLessonSentencesWithDeck(lessons: Collection<String>, except: Set<String>) {
        addSentences(lessons, except)
    }

    /** [addLessonSentences] for one lesson, and which of its sentences joined, for its end page to show. */
    suspend fun joinLessonSentences(lesson: String): List<String> = saver.save { addSentences(listOf(lesson)) }

    /** [addLessonSentences] for the right sentences of the Common mistakes the learner got wrong. */
    suspend fun addMistakeSentences(mistakes: Collection<String>): Int = saver.save { addSentences(mistakes.map { MISTAKE_TAG + it }) }.size

    private suspend fun addSentences(sources: Collection<String>, except: Set<String> = emptySet()): List<String> = db.writeTransaction {
        val ids = sources.flatMap { db.entries().sentencesOf(it) } - except
        val fresh = ids.chunked(QUERY_CHUNK).flatMap { db.cards().untouchedAmong(it) }
        for (id in fresh) db.cards().setPriority(id, ASKED)
        fresh
    }

    /** Gives every word a listening card where it has none, for when listening cards are turned on. */
    suspend fun addListeningCards() = saver.save { db.cards().addListeningCards() }

    /** Takes back [prioritise]: the word goes back to the usual filters, so a word from the other region is excluded again. */
    suspend fun unprioritise(entryId: String) = saver.save { db.cards().setPriority(entryId, 0) }

    /** Always the same flow: pages ask for it as they are drawn, and a new one each time would read the queue again. */
    fun observeInQueue(): Flow<Set<String>> = inQueue

    private val inQueue by lazy { db.cards().observeInQueue().map { it.toSet() } }

    suspend fun untriaged(settings: Settings, limit: Int = 50): List<String> =
        db.cards().untriaged(StudyScope(settings), limit)

    suspend fun untriagedWords(settings: Settings) =
        db.cards().untriagedWords(StudyScope(settings))

    fun observeUntriaged(settings: Settings): Flow<Int> =
        db.cards().observeUntriaged(StudyScope(settings))

    /**
     * The level to offer a learner who has started most of the words of theirs, or null. It is the first
     * one with plenty left, so a learner who never changed the setting is asked once, not level by level.
     */
    suspend fun nextLevel(settings: Settings): NextLevel? {
        val scope = StudyScope(settings)
        suspend fun count(level: Level) = db.cards().levelStarted(scope, level.name)
        fun mostlyStarted(count: LevelCount) = count.total > 0 && count.started >= count.total * MOST_OF_A_LEVEL
        val now = count(settings.startLevel)
        if (!mostlyStarted(now)) return null
        val to = Level.entries.firstOrNull { it > settings.startLevel && !mostlyStarted(count(it)) } ?: return null
        return NextLevel(settings.startLevel, to, percent = 100 * now.started / now.total)
    }

    /**
     * An easier level the learner seems to know: they knew each of the last [KNOWN_RUN] words of it at
     * once, and many are still to check. The highest such level, or null.
     */
    suspend fun knownLevel(settings: Settings): KnownLevel? {
        val left = untriagedWords(settings).groupingBy { it.level }.eachCount()
        return Level.entries.filter { it < settings.startLevel }.asReversed()
            .map { KnownLevel(it, left[it.name] ?: 0) }
            .firstOrNull { it.left >= WORTH_MARKING && db.cards().knownAmongLatest(it.level.name, KNOWN_RUN) == KNOWN_RUN }
    }

    /** What to suggest now, or null. A higher level comes before easier words to mark as known. */
    suspend fun offer(settings: Settings): Offer? {
        fun Offer.open() = takeIf { it.key !in settings.declinedOffers }
        return nextLevel(settings)?.let { Offer.HigherLevel(it).open() } ?: knownLevel(settings)?.let { Offer.KnownWords(it).open() }
    }

    /**
     * To call when the learner's level goes from [from] to [to], by an offer or in Settings. Words they
     * have started keep coming back in the other direction.
     */
    suspend fun levelChanged(from: Level, to: Level) {
        if (to > from) saver.save { db.cards().keepOtherDirections(from.name, to.name) }
    }

    suspend fun reset(entryId: String) {
        saver.save {
            db.cards().upsertAll(db.cards().forEntry(entryId).map { CardEntity(entryId = it.entryId, direction = it.direction) })
        }
    }

    fun observeCards(entryId: String): Flow<List<CardEntity>> = db.cards().observeForEntry(entryId)

    /** When a word was last reviewed. Marking it known or not sure moves its cards but is no review. */
    fun observeLastReview(entryId: String): Flow<Long?> = db.reviews().observeLastOf(entryId)

    /** The cards of one word, as they are now. */
    suspend fun cards(entryId: String): List<CardEntity> = db.cards().forEntry(entryId)

    /** The words among [entryIds] with a card that has been studied or sorted. */
    suspend fun touchedAmong(entryIds: Collection<String>): Set<String> =
        entryIds.distinct().chunked(QUERY_CHUNK).flatMapTo(HashSet()) { db.cards().touchedAmong(it) }

    /**
     * Puts words sorted as [sort] back to new, in one transaction. A word studied or sorted again
     * since is left alone, as undoing would lose that. Returns the words put back.
     */
    suspend fun undoSort(entryIds: Collection<String>, sort: Sort): List<String> {
        var undone = emptyList<String>()
        saver.save { again ->
            db.writeTransaction {
                val byEntry = entryIds.distinct().chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }.groupBy { it.entryId }
                fun asNew(id: String) = byEntry.getValue(id).map { CardEntity(entryId = it.entryId, direction = it.direction) }
                // Those put back just before a failure count as well: sorting's undo goes on to an earlier word if none did.
                undone = entryIds.distinct().filter {
                    Triage.canUndo(byEntry[it].orEmpty(), sort) || (again && it in undone && it in byEntry && byEntry[it] == asNew(it))
                }
                val reset = undone.flatMap(::asNew)
                if (reset.isNotEmpty()) db.cards().upsertAll(reset)
            }
        }
        return undone
    }

    companion object {
        const val SETTLED_STABILITY = 21.0
        const val SHAKY_STABILITY = 3.0
        const val SHAKY_SPREAD_DAYS = 3
        const val MASTERED_STABILITY = 180.0
        const val TOPIC_SESSION_NEW = 10
        const val PRACTICE_WORDS = 20

        /** The share of a level's words to have started before the next level is offered. */
        const val MOST_OF_A_LEVEL = 0.8

        /** How many easier words in a row the learner has to know before the app offers to mark the rest. */
        const val KNOWN_RUN = 10

        /** Fewer words than this left in a level aren't worth an offer. */
        const val WORTH_MARKING = 20

        /** How many of the core deck's cards, phrases and numbers in turn, a new beginner meets before the first frequency word. */
        const val OPENING_PHRASES = 8

        private const val FREQUENCY_DECK = "frequency"

        /** The first words of a new beginner, after which they come by frequency. */
        internal val OPENING_WORDS = listOf(
            "etre-verb", "avoir-verb", "homme-noun", "femme-noun", "aller-verb", "maison-noun", "vouloir-verb", "eau-noun", "enfant-noun", "faire-verb",
            "ami-noun", "pain-noun", "manger-verb", "cafe-noun", "boire-verb", "oui-adv", "non-adv", "famille-noun", "ville-noun", "pere-noun",
            "mere-noun", "habiter-verb", "parler-verb", "travail-noun", "aimer-verb", "jour-noun", "voiture-noun", "venir-verb", "rue-noun", "ecole-noun",
            "grand-adj", "petit-adj", "bon-adj", "aujourd-hui-adv", "demain-adv", "temps-noun", "heure-noun", "prendre-verb", "voir-verb", "chat-noun", "chien-noun",
        ).map { "lx-$it" }

        /** The place in the mix of cards that are neither asked for nor the learner's own, before their level is added. */
        private const val ORDINARY_CARDS = 2100

        /** How many new cards past the day's allowance one "more" adds, and how many held-back reviews. */
        const val MORE_NEW = 5
        const val MORE_REVIEWS = 20
        private const val STEP_SLACK_MS = 500L
        private const val STEP_CHECK_MS = 30_000L

        /** Sentence cards take at most one in this many of the day's new cards. */
        const val SENTENCE_SHARE = 3

        /** The first tag of a Common mistake's sentence cards, before the mistake's id. */
        const val MISTAKE_TAG = "mistake:"
        private const val MAX_COUNTED_MS = 120_000L
        private const val QUERY_CHUNK = 500
        private const val DAY_MILLIS = 86_400_000.0

        /** SQLite reads every row for a negative limit. */
        private const val NO_LIMIT = -1

        /** In the stored entry of a word that names another word's card. */
        private const val LINK = "\"card\":\""

        /** [card] with the [memory] that [rating] left, and without a mark that the answer has settled. */
        internal fun answered(card: CardEntity, memory: Memory, rating: Rating): CardEntity {
            val updated = card.withMemory(memory)
            val settled = when (updated.flag) {
                // A listening card made by an earlier version could carry its word's Not sure mark from the start.
                Flag.Shaky -> card.state == CardState.New || updated.state == CardState.Review && updated.stability >= SETTLED_STABILITY
                // A word marked as mastered that was just forgotten isn't mastered: it goes back to normal
                // reviews, so turning off "Review mastered words" can't hide a word that needs work.
                Flag.Mastered -> rating == Rating.Again
                else -> false
            }
            return if (settled) updated.copy(flag = Flag.None) else updated
        }

        /**
         * Seeds the fuzz on a card's next interval, so the buttons show the same interval the card
         * then gets. The same on every platform, unlike [String.hashCode].
         */
        internal fun seed(card: CardEntity): Long {
            var h = -3750763034362895579L // FNV-1a offset basis
            fun mix(b: Int) {
                h = (h xor (b.toLong() and 0xff)) * 1099511628211L
            }
            card.entryId.encodeToByteArray().forEach { mix(it.toInt()) }
            mix(card.direction.ordinal)
            mix(card.reps)
            mix(card.reps ushr 8)
            return h
        }
    }
}
