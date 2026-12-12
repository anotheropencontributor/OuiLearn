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

package app.ouilearn.data

import androidx.room.withTransaction
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.srs.Scheduled
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class Undo(val before: CardEntity, val reviewId: Long)

/** Which slice of today's single FSRS queue to study in a session. */
enum class StudyMode { All, ReviewsOnly, NewOnly }

class StudyRepository(private val db: OuiDatabase) {

    fun scheduler(settings: Settings) = Fsrs(desiredRetention = settings.desiredRetention.toDouble().coerceIn(0.7, 0.99))

    suspend fun buildQueue(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = System.currentTimeMillis(),
    ): List<CardEntity> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        val directions = settings.directions.directions.map { it.name }
        val regions = settings.regionsToStudy.map { it.name }

        val includeReviews = mode != StudyMode.NewOnly
        val includeNew = mode != StudyMode.ReviewsOnly

        // Only reviews of graduated cards count against the limit, so the steps of today's new cards
        // and of forgotten cards never crowd out the reviews that are due.
        val reviewsLeft = if (!includeReviews) 0 else (settings.maxReviewsPerDay - db.reviews().countGraduatedSince(dayStart)).coerceAtLeast(0)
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
        // keeps one of two directions that are due together. The other one comes up on a later day.
        val reviews = if (reviewsLeft == 0) emptyList() else db.cards().due(
            until = day.end(now),
            dayStart = dayStart,
            directions = directions,
            regions = regions,
            includeMastered = settings.reviewMastered,
            topic = topic,
            limit = reviewsLeft * 2 + learningIds.size,
        ).filter { it.entryId !in learningIds }.distinctBy { it.entryId }.shuffled().take(reviewsLeft)
        val busy = learningIds + reviews.map { it.entryId }

        if (!includeNew) return learning + reviews

        val introduced = db.cards().introducedSince(dayStart)
        // A topic session is something the learner asked for, so it gets a few new cards even
        // when the daily allowance is used up.
        val newLeft = if (topic == null) (settings.newPerDay - introduced).coerceAtLeast(0)
        else maxOf(settings.newPerDay - introduced, TOPIC_SESSION_NEW)
        // Easier words the learner hasn't sorted yet can take a few of today's new-card slots, so
        // they get checked a little at a time instead of in one long sorting session.
        val easier = if (topic != null || newLeft == 0 || !settings.mixEasierWords) emptyList() else {
            val slots = minOf(newLeft, (settings.easierPerDay - db.cards().introducedBelowSince(dayStart, settings.startLevel.name)).coerceAtLeast(0))
            if (slots == 0) emptyList() else {
                val ids = untriaged(settings, slots)
                if (ids.isEmpty()) emptyList() else {
                    val byEntry = db.cards().forEntries(ids).groupBy { it.entryId }
                    ids.mapNotNull { id ->
                        val cards = byEntry[id].orEmpty().filter { it.direction.name in directions }
                        cards.firstOrNull { it.direction == Direction.Recognition } ?: cards.firstOrNull()
                    }
                }
            }
        }
        val easierIds = easier.map { it.entryId }.toSet()
        val freshLeft = newLeft - easier.size
        suspend fun freshCards(only: String?): List<CardEntity> = db.cards().fresh(
            directions = directions,
            levels = settings.levels.map { it.name },
            types = settings.types.map { it.name },
            regions = regions,
            decks = settings.decksToStudy,
            topics = settings.topics.toList(),
            topic = only,
            startLevel = settings.startLevel.name,
            staggered = settings.staggerDirections && settings.directions == StudyDirections.Both,
            dayStart = dayStart,
            random = settings.newCardOrder == NewCardOrder.Random,
            limit = freshLeft * 2 + easierIds.size * 2 + busy.size,
        ).filter { it.entryId !in easierIds && it.entryId !in busy }
        val usual = if (freshLeft == 0) emptyList() else freshCards(topic)
        // Words the learner added on purpose come first, as the sheet that adds them says, ahead of
        // the topics they chose to start with. Those fill the rest of today's new cards before
        // anything else, taking turns so each gets a share. Once all their words have been started,
        // the usual order carries on.
        val asked = if (topic != null) emptyList() else usual.filter { it.priority > 0 }.distinctBy { it.entryId }.take(freshLeft)
        val askedIds = asked.map { it.entryId }.toSet()
        val first = if (topic != null || freshLeft - asked.size <= 0) emptyList() else {
            takeTurns(settings.firstTopics.filter { it in settings.topics }.sorted().map { freshCards(it) })
                .filter { it.entryId !in askedIds }
                .distinctBy { it.entryId }
                .take(freshLeft - asked.size)
        }
        val fresh = (asked + first + usual).distinctBy { it.entryId }.take(freshLeft)

        return learning + interleave(reviews, interleave(fresh, easier))
    }

    /**
     * How many cards [buildQueue] would show besides new ones, by the same rules: every card in its
     * learning steps, then one direction per word, up to what is left of the daily review limit. Today,
     * the widget and the reminder use it, so the number they show is the number a session holds.
     */
    fun observeDueCount(settings: Settings, now: Long = System.currentTimeMillis()): Flow<Int> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        val directions = settings.directions.directions.map { it.name }
        val regions = settings.regionsToStudy.map { it.name }
        return combine(
            db.cards().observeLearningCount(day.end(now), directions, regions, settings.reviewMastered),
            db.cards().observeDueWordCount(day.end(now), dayStart, directions, regions, settings.reviewMastered),
            db.reviews().observeGraduatedSince(dayStart),
        ) { learning, words, graduated -> learning + minOf(words, (settings.maxReviewsPerDay - graduated).coerceAtLeast(0)) }
    }

    /** The first item of each list, then the second of each, and so on, so several topics share the new cards evenly. */
    private fun <T> takeTurns(lists: List<List<T>>): List<T> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }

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

    fun preview(card: CardEntity, settings: Settings, now: Long = System.currentTimeMillis()): Map<Rating, Scheduled> =
        scheduler(settings).preview(card.memory(), now)

    suspend fun grade(
        card: CardEntity,
        rating: Rating,
        settings: Settings,
        durationMs: Long,
        now: Long = System.currentTimeMillis(),
    ): Pair<CardEntity, Undo> {
        val result = scheduler(settings).review(card.memory(), rating, now)
        var updated = card.withMemory(result.memory)
        // Only a card seen for the first time uses up one of today's new cards. A word sorted as
        // shaky or mastered was never introduced, and its later reviews are ordinary reviews.
        if (card.introducedAt == null && card.state == CardState.New) updated = updated.copy(introducedAt = now)
        if (updated.flag == Flag.Shaky && updated.state == CardState.Review && updated.stability >= SETTLED_STABILITY) {
            updated = updated.copy(flag = Flag.None)
        }
        // A word marked as mastered that was just forgotten isn't mastered: it goes back to normal
        // reviews, so turning off "Review mastered words" can't hide a word that needs work.
        if (updated.flag == Flag.Mastered && rating == Rating.Again) {
            updated = updated.copy(flag = Flag.None)
        }
        var reviewId = 0L
        // Progress writes finish even when the screen that asked for them closes: grading the last
        // card and leaving at once would otherwise roll the review back.
        withContext(NonCancellable) {
            db.withTransaction {
                db.cards().upsert(updated)
                reviewId = db.reviews().insert(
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
            }
        }
        return updated to Undo(card, reviewId)
    }

    suspend fun undo(undo: Undo) = withContext(NonCancellable) {
        db.withTransaction {
            db.cards().upsert(undo.before)
            db.reviews().delete(undo.reviewId)
        }
    }

    suspend fun setFlag(entryId: String, flag: Flag, settings: Settings, now: Long = System.currentTimeMillis()) {
        val fsrs = scheduler(settings)
        withContext(NonCancellable) {
            db.withTransaction {
                val cards = db.cards().forEntry(entryId)
                val updated = cards.map { card ->
                    when (flag) {
                        Flag.Mastered -> card.withMemory(
                            Memory(
                                state = CardState.Review,
                                stability = maxOf(card.stability, MASTERED_STABILITY),
                                difficulty = if (card.state == CardState.New) 2.0 else card.difficulty,
                                due = now + fsrs.nextIntervalDays(maxOf(card.stability, MASTERED_STABILITY)).days.inWholeMilliseconds,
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
                                    due = now + 1.days.inWholeMilliseconds,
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
        }
    }

    suspend fun prioritise(entryId: String) = withContext(NonCancellable) { db.cards().setPriority(entryId, 1) }

    fun observeInQueue(): Flow<Set<String>> = db.cards().observeInQueue().map { it.toSet() }

    suspend fun untriaged(settings: Settings, limit: Int = 50): List<String> =
        db.cards().untriaged(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name }, limit)

    suspend fun untriagedWords(settings: Settings) =
        db.cards().untriagedWords(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name })

    fun observeUntriaged(settings: Settings): Flow<Int> =
        db.cards().observeUntriaged(settings.startLevel.name, settings.decksToStudy, settings.topics.toList(), settings.regionsToStudy.map { it.name })

    suspend fun reset(entryId: String) {
        withContext(NonCancellable) {
            db.cards().upsertAll(db.cards().forEntry(entryId).map { CardEntity(entryId = it.entryId, direction = it.direction) })
        }
    }

    fun observeCards(entryId: String): Flow<List<CardEntity>> = db.cards().observeForEntry(entryId)

    fun observeReviews(entryId: String) = db.reviews().observeForEntry(entryId)

    companion object {
        const val SETTLED_STABILITY = 21.0
        const val SHAKY_STABILITY = 3.0
        const val MASTERED_STABILITY = 180.0
        const val TOPIC_SESSION_NEW = 10
        private const val MAX_COUNTED_MS = 120_000L
    }
}
