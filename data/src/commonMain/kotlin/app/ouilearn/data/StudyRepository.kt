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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.srs.Scheduled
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

data class Undo(val before: CardEntity, val after: CardEntity, val reviewId: Long)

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

/** Cards in their learning steps today whose step isn't over yet, and when the next one is. */
data class StepsWaiting(val count: Int = 0, val nextAt: Long? = null)

/** The level to offer next, with the share of the words of [from] that the learner has started. */
data class NextLevel(val from: Level, val to: Level, val percent: Int)

/** An easier level the learner seems to know, with how many of its words are still to check. */
data class KnownLevel(val level: Level, val left: Int)

/** Something the app suggests once, when the learner's progress calls for it. */
sealed interface Offer {
    /** Kept in [Settings.declinedOffers] when the learner says no, or has marked the words they know. Stored, so never change how one is written. */
    val key: String

    data class HigherLevel(val next: NextLevel) : Offer {
        override val key get() = "level-${next.to.name}"
    }

    data class KnownWords(val known: KnownLevel) : Offer {
        override val key get() = "known-${known.level.name}"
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
        if (!settings.studyDayIntervals) return Fsrs(desiredRetention = retention, dueAfter = day::after)
        return Fsrs(
            desiredRetention = retention,
            elapsedDays = { from, to -> (day.dayNumber(to) - day.dayNumber(from)).toDouble() },
            dueAfter = day::after,
        )
    }

    suspend fun buildQueue(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
    ): List<CardEntity> = buildSession(settings, topic, mode, now, extra).cards

    /** Today's cards in order, and which of them are easier words mixed in from below the learner's level. */
    data class Session(val cards: List<CardEntity>, val easier: Set<String>)

    suspend fun buildSession(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
    ): Session {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        val directions = settings.studyDirections.map { it.name }
        val regions = settings.regionsToStudy.map { it.name }

        val includeReviews = mode != StudyMode.NewOnly
        val includeNew = mode != StudyMode.ReviewsOnly

        // Only reviews of graduated cards count against the limit, so the steps of today's new cards
        // and of forgotten cards never crowd out the reviews that are due.
        val reviewsLeft = if (!includeReviews) 0 else
            (settings.maxReviewsPerDay - db.reviews().countGraduatedSince(dayStart, day.end(now))).coerceAtLeast(0) + extra.reviews.coerceAtLeast(0)
        val learning = if (!includeReviews) emptyList() else db.cards().learning(
            until = day.end(now),
            directions = directions,
            regions = regions,
            includeMastered = settings.reviewMastered,
            topic = topic,
        )
        val learningIds = learning.map { it.entryId }.toSet()
        // One direction of a word per day: « chat » just before "cat" would give the answer away.
        // The query skips a card whose other direction was already studied today, and distinctBy
        // keeps one of the directions that are due together. The other ones come up on a later day.
        // So the query reads up to one card per direction studied for each review left.
        val reviews = if (reviewsLeft == 0) emptyList() else db.cards().due(
            until = day.end(now),
            dayStart = dayStart,
            directions = directions,
            regions = regions,
            includeMastered = settings.reviewMastered,
            topic = topic,
            limit = reviewsLeft * directions.size + learningIds.size,
        ).filter { it.entryId !in learningIds }.distinctBy { it.entryId }.shuffled().take(reviewsLeft)
        val busy = learningIds + reviews.map { it.entryId }

        if (!includeNew) return Session(learning + reviews, emptySet())

        val introduced = db.cards().introducedSince(dayStart, day.end(now))
        // A topic session is something the learner asked for, so it gets a few new cards even
        // when the daily allowance is used up, or when new cards are paused.
        val newLeft = when {
            topic != null -> maxOf(settings.newPerDay - introduced, TOPIC_SESSION_NEW)
            // Paused means paused: a learner who wants more works through the reviews held back first.
            includeNew && behind(settings, now) -> 0
            else -> (settings.newPerDay - introduced).coerceAtLeast(0) + extra.fresh.coerceAtLeast(0)
        }
        // Easier words the learner hasn't sorted yet can take a few of today's new-card slots, so
        // they get checked a little at a time instead of in one long sorting session.
        val easier = if (topic != null || newLeft == 0 || !settings.mixEasierWords) emptyList() else {
            val slots = minOf(newLeft, (settings.easierPerDay - db.cards().introducedBelowSince(dayStart, day.end(now), settings.startLevel.name)).coerceAtLeast(0))
            if (slots == 0) emptyList() else {
                val ids = untriaged(settings, slots)
                if (ids.isEmpty()) emptyList() else {
                    val byEntry = db.cards().forEntries(ids).groupBy { it.entryId }
                    ids.mapNotNull { id ->
                        // A word is never met first by ear.
                        val cards = byEntry[id].orEmpty().filter { it.direction.name in directions && it.direction != Direction.Listening }
                        cards.firstOrNull { it.direction == Direction.Recognition } ?: cards.firstOrNull()
                    }
                }
            }
        }
        val easierIds = easier.map { it.entryId }.toSet()
        val freshLeft = newLeft - easier.size
        val random = settings.newCardOrder == NewCardOrder.Random
        // Yesterday's words come back in the other direction ahead of every word not met yet, so on
        // their own they would leave some days with hardly a new word. Each direction gets its turn.
        val takesTurns = settings.staggerDirections && settings.directions == StudyDirections.Both
        // With fewer new cards than directions, a word not met yet opens some of the days instead, or the
        // hundreds of words that come back after moving up a level would take every one of them.
        val unmetOpens = freshLeft < directions.size && day.dayNumber(now) % directions.size == 0L
        val turnsForMet = if (unmetOpens) freshLeft - 1 else (freshLeft * (directions.size - 1) + directions.size - 1) / directions.size
        var started: Map<String, Started>? = null
        suspend fun freshPart(only: String?, part: Int): List<CardEntity> {
            val limit = freshLeft * 2 + easierIds.size * 2 + busy.size
            suspend fun read(sentences: Boolean, among: List<String> = directions) = db.cards().fresh(
                directions = among,
                levels = settings.levels.map { it.name },
                types = settings.types.map { it.name },
                regions = regions,
                decks = settings.decksToStudy,
                topics = settings.topics.toList(),
                topic = only,
                startLevel = settings.startLevel.name,
                staggered = settings.staggerDirections && settings.directions == StudyDirections.Both,
                dayStart = dayStart,
                random = random,
                part = part,
                limit = limit,
                sentences = sentences,
            )
            val rows = read(settings.lessonCards)
            // Sentences queued by lessons sort ahead of ordinary words, and only a share of them is
            // taken each day. After a few lessons they could fill the query on their own, leaving no
            // words and not even the ones the learner asked for. So when asked-for cards may have
            // filled it, the words are read again without sentences; those not yet in come after, in
            // the same order.
            val crowded = settings.lessonCards && only == null && part != PART_PHRASES && rows.size >= limit && rows.any { it.priority > 0 }
            val words = if (crowded) read(sentences = false) else emptyList()
            // Turning listening cards on makes hundreds of cards of words already met, which could fill
            // the query in the same way.
            val allMet = takesTurns && rows.size >= limit && rows.count { it.direction == Direction.Recognition } < freshLeft
            val unmet = if (allMet) read(settings.lessonCards, listOf(Direction.Recognition.name)) else emptyList()
            // The other way round, words already met can sit far behind a long list of words asked for, and
            // anywhere in a random order.
            val metShort = takesTurns && rows.size >= limit && rows.count { it.direction != Direction.Recognition } < turnsForMet
            val met = if (metShort) read(sentences = false, directions - Direction.Recognition.name) else emptyList()
            return (rows + words + unmet + met).filter { it.entryId !in easierIds && it.entryId !in busy }.distinctBy { it.entryId }
        }
        // In random order each level is shuffled as a whole. Otherwise the frequency words and the
        // expressions and idioms are read apart, each in its own order, and mixed level by level.
        suspend fun freshCards(only: String?): List<CardEntity> {
            if (random) return freshPart(only, PART_ALL)
            val words = freshPart(only, PART_WORDS)
            val phrases = freshPart(only, PART_PHRASES)
            if (words.isEmpty() || phrases.isEmpty()) return words + phrases
            val entries = db.entries().getAll((words + phrases).map { it.entryId }).associateBy { it.id }
            val startLevel = settings.startLevel.ordinal
            fun group(card: CardEntity): Int {
                val entry = entries[card.entryId]
                val level = Level.entries.indexOfFirst { it.name == entry?.level }.let { if (it < 0) Level.entries.size else it }
                return (if (card.priority > 0) 0 else 1000) + (if (entry?.custom == true) 0 else 100) +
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
        fun inTurns(cards: List<CardEntity>): List<CardEntity> {
            if (!takesTurns) return cards
            val (unmet, met) = cards.partition { it.direction == Direction.Recognition }
            return takeTurns(unmet, met, metForEach = directions.size - 1, unmetOpens)
        }
        val usual = if (freshLeft == 0) emptyList() else inTurns(freshCards(topic))
        // Words the learner added on purpose come first, as the sheet that adds them says, ahead of
        // the topics they chose to start with. Those fill the rest of today's new cards before
        // anything else, taking turns so each gets a share. Once all their words have been started,
        // the usual order carries on.
        // Sentences from lessons and mistakes come with the words asked for, but take at most a third
        // of the day's new cards, so a day of lessons doesn't stall the words for days after it. The
        // rest wait their turn.
        val sentenceIds = if (topic != null) emptySet() else
            usual.filter { it.priority > 0 }.map { it.entryId }.distinct()
                .chunked(QUERY_CHUNK).flatMap { db.entries().sentencesAmong(it) }.toSet()
        val sentenceShare = maxOf(1, freshLeft / SENTENCE_SHARE)
        var sentencesTaken = 0
        // A word asked for comes back in its other direction in turn with new ones, like any other. Moving
        // up a level asks for hundreds of these at once, so they get their turns and no more.
        var metTaken = 0
        val asked = if (topic != null) emptyList() else usual
            .filter { it.priority > 0 }
            .distinctBy { it.entryId }
            .filter { !takesTurns || it.direction == Direction.Recognition || it.entryId in sentenceIds || metTaken++ < turnsForMet }
            .filter { it.entryId !in sentenceIds || sentencesTaken++ < sentenceShare }
            .take(freshLeft)
        val askedIds = asked.map { it.entryId }.toSet()
        val first = if (topic != null || freshLeft - asked.size <= 0) emptyList() else {
            takeTurns(settings.firstTopics.filter { it in settings.topics }.sorted().map { inTurns(freshCards(it)) })
                .filter { it.entryId !in askedIds }
                .distinctBy { it.entryId }
                .take(freshLeft - asked.size)
        }
        val held = sentenceIds - askedIds
        val chosen = (asked + first + usual.filter { it.entryId !in held }).distinctBy { it.entryId }.take(freshLeft)
        // Those that come back go between the others, so a learner who stops halfway meets new words too.
        val fresh = if (asked.any { it.direction != Direction.Recognition && it.entryId !in sentenceIds }) inTurns(chosen) else chosen

        return Session(learning + interleave(reviews, interleave(fresh, easier)), easierIds)
    }

    /**
     * Cards for practising [topic] freely: up to [PRACTICE_WORDS] of its words, one direction each,
     * started words before new ones. Nothing here or in the session is written to the database.
     */
    suspend fun practiceSession(settings: Settings, topic: String): List<CardEntity> =
        db.cards().practice(
            topic = topic,
            directions = settings.studyDirections.map { it.name },
            regions = settings.regionsToStudy.map { it.name },
            limit = PRACTICE_WORDS * 2,
        ).distinctBy { it.entryId }.take(PRACTICE_WORDS)

    /**
     * How many cards [buildQueue] would show besides new ones, by the same rules: every card in its
     * learning steps, then one direction per word, up to what is left of the daily review limit. Today,
     * the widget and the reminder use it, so the number they show is the number a session holds.
     */
    fun observeDueCount(settings: Settings, now: Long = nowMillis()): Flow<Int> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        val directions = settings.studyDirections.map { it.name }
        val regions = settings.regionsToStudy.map { it.name }
        return combine(
            db.cards().observeLearningCount(day.end(now), directions, regions, settings.reviewMastered),
            db.cards().observeDueWordCount(day.end(now), dayStart, directions, regions, settings.reviewMastered),
            db.reviews().observeGraduatedSince(dayStart, day.end(now)),
        ) { learning, words, graduated -> learning + minOf(words, (settings.maxReviewsPerDay - graduated).coerceAtLeast(0)) }
    }

    /**
     * How many words a session could start on the study day from [dayStart], by the same rules as
     * [buildSession], counted up to [limit].
     */
    fun observeFreshCount(settings: Settings, dayStart: Long, limit: Int): Flow<Int> = db.cards().observeFreshCount(
        directions = settings.studyDirections.map { it.name },
        levels = settings.levels.map { it.name },
        types = settings.types.map { it.name },
        regions = settings.regionsToStudy.map { it.name },
        decks = settings.decksToStudy,
        topics = settings.topics.toList(),
        staggered = settings.staggerDirections && settings.directions == StudyDirections.Both,
        dayStart = dayStart,
        sentences = settings.lessonCards,
        limit = limit,
    )

    /**
     * How many review words are due today beyond what the daily maximum lets through. A learner who
     * has done the day's reviews can ask for them with [Extra.reviews].
     */
    fun observeReviewsHeld(settings: Settings, now: Long = nowMillis()): Flow<Int> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        return combine(
            db.cards().observeDueWordCount(
                day.end(now), dayStart, settings.studyDirections.map { it.name },
                settings.regionsToStudy.map { it.name }, settings.reviewMastered,
            ),
            db.reviews().observeGraduatedSince(dayStart, day.end(now)),
        ) { words, graduated -> (words - (settings.maxReviewsPerDay - graduated).coerceAtLeast(0)).coerceAtLeast(0) }
    }

    /**
     * Of the cards [observeDueCount] counts, those in a learning step that isn't over yet. It emits
     * again as each step ends, so a screen can say "ready" only for cards a session would show at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeStepsWaiting(settings: Settings, now: Long = nowMillis(), clock: () -> Long = { nowMillis() }): Flow<StepsWaiting> {
        val day = StudyDay(settings.dayStartHour)
        return db.cards().observeLearningDue(
            day.end(now), settings.studyDirections.map { it.name }, settings.regionsToStudy.map { it.name }, settings.reviewMastered,
        ).transformLatest { dues ->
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

    private fun interleave(reviews: List<CardEntity>, fresh: List<CardEntity>): List<CardEntity> {
        if (fresh.isEmpty()) return reviews
        if (reviews.isEmpty()) return fresh
        val gap = (reviews.size / (fresh.size + 1)).coerceAtLeast(1)
        val out = ArrayList<CardEntity>(reviews.size + fresh.size)
        var f = 0
        reviews.forEachIndexed { i, card ->
            if (i > 0 && i % gap == 0 && f < fresh.size) out += fresh[f++]
            out += card
        }
        while (f < fresh.size) out += fresh[f++]
        return out
    }

    fun preview(card: CardEntity, settings: Settings, now: Long = nowMillis()): Map<Rating, Scheduled> =
        scheduler(settings).preview(card.memory(), now, seed(card))

    /**
     * True when new cards are paused: [Settings.pauseNewWhenBehind] is on and more review words are
     * due today than the daily review limit leaves room for.
     */
    fun observeBehind(settings: Settings, now: Long = nowMillis()): Flow<Boolean> {
        if (!settings.pauseNewWhenBehind) return flowOf(false)
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        return combine(
            db.cards().observeDueWordCount(
                day.end(now), dayStart, settings.studyDirections.map { it.name },
                settings.regionsToStudy.map { it.name }, settings.reviewMastered,
            ),
            db.reviews().observeGraduatedSince(dayStart, day.end(now)),
        ) { words, graduated -> words > (settings.maxReviewsPerDay - graduated).coerceAtLeast(0) }
    }

    private suspend fun behind(settings: Settings, now: Long) = observeBehind(settings, now).first()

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
        var updated = card.withMemory(result.memory)
        // Only a card seen for the first time uses up one of today's new cards. A word sorted as
        // shaky or mastered was never introduced, and its later reviews are ordinary reviews.
        if (card.introducedAt == null && card.state == CardState.New) updated = updated.copy(introducedAt = now)
        // A listening card made by an earlier version could carry its word's Not sure mark from the start.
        if (card.state == CardState.New && updated.flag == Flag.Shaky) updated = updated.copy(flag = Flag.None)
        if (updated.flag == Flag.Shaky && updated.state == CardState.Review && updated.stability >= SETTLED_STABILITY) {
            updated = updated.copy(flag = Flag.None)
        }
        // A word marked as mastered that was just forgotten isn't mastered: it goes back to normal
        // reviews, so turning off "Review mastered words" can't hide a word that needs work.
        if (updated.flag == Flag.Mastered && rating == Rating.Again) {
            updated = updated.copy(flag = Flag.None)
        }
        // An easier word the learner didn't know after all is learned like any other: its other
        // direction, which would come after every harder word, follows in the next days.
        val gap = rating == Rating.Again && card.state == CardState.New && card.direction == Direction.Recognition && card.priority == 0 &&
            db.entries().levelOf(card.entryId).orEmpty().let { it.isNotEmpty() && it < settings.startLevel.name }
        if (gap) {
            updated = updated.copy(priority = 1)
            db.cards().setPriority(card.entryId, 1)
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
            db.reviews().delete(undo.reviewId)
            true
        }
    }

    suspend fun setFlag(entryId: String, flag: Flag, settings: Settings, now: Long = nowMillis()) =
        setFlagAll(listOf(entryId), flag, settings, now)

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
                Flag.Shaky -> if (card.state == CardState.New || card.stability > SHAKY_STABILITY) {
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
     * they are, and so is an ignored one, so calling it again changes nothing. Returns how many were
     * added.
     */
    suspend fun addLessonSentences(lessons: Collection<String>): Int = addSentences(lessons)

    /** [addLessonSentences] for the right sentences of the Common mistakes the learner got wrong. */
    suspend fun addMistakeSentences(mistakes: Collection<String>): Int = addSentences(mistakes.map { MISTAKE_TAG + it })

    private suspend fun addSentences(sources: Collection<String>): Int = saver.save {
        db.writeTransaction {
            val ids = sources.flatMap { db.entries().sentencesOf(it) }
            val fresh = ids.chunked(QUERY_CHUNK).flatMap { db.cards().untouchedAmong(it) }
            for (id in fresh) db.cards().setPriority(id, 1)
            fresh.size
        }
    }

    /** Gives every word a listening card where it has none, for when listening cards are turned on. */
    suspend fun addListeningCards() = saver.save { db.cards().addListeningCards() }

    /** Takes back [prioritise]: the word goes back to the usual filters, so a word from the other region is excluded again. */
    suspend fun unprioritise(entryId: String) = saver.save { db.cards().setPriority(entryId, 0) }

    fun observeInQueue(): Flow<Set<String>> = db.cards().observeInQueue().map { it.toSet() }

    suspend fun untriaged(settings: Settings, limit: Int = 50): List<String> =
        db.cards().untriaged(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name }, limit)

    suspend fun untriagedWords(settings: Settings) =
        db.cards().untriagedWords(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name })

    fun observeUntriaged(settings: Settings): Flow<Int> =
        db.cards().observeUntriaged(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name })

    /**
     * The level to offer a learner who has started most of the words of theirs, or null. It is the first
     * one with plenty left, so a learner who never changed the setting is asked once, not level by level.
     */
    suspend fun nextLevel(settings: Settings): NextLevel? {
        suspend fun count(level: Level) = db.cards().levelProgress(level.name, settings.regionsToStudy.map { it.name })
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

    fun observeReviews(entryId: String) = db.reviews().observeForEntry(entryId)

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

        /** The place in the mix of cards that are neither asked for nor the learner's own, before their level is added. */
        private const val ORDINARY_CARDS = 1100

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
