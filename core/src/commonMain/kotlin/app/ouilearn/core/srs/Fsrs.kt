/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). It implements FSRS, following the reference implementation
 * py-fsrs by open-spaced-repetition (MIT licence); see NOTICE.md.
 */

package app.ouilearn.core.srs

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

enum class Rating(val grade: Int) { Again(1), Hard(2), Good(3), Easy(4) }

enum class CardState { New, Learning, Review, Relearning }

data class Memory(
    val state: CardState = CardState.New,
    val step: Int = 0,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val due: Long = 0L,
    val lastReview: Long? = null,
    val reps: Int = 0,
    val lapses: Int = 0,
)

data class Scheduled(val memory: Memory, val interval: Duration)

/**
 * FSRS-6 scheduler, following the reference implementation in open-spaced-repetition/py-fsrs (MIT).
 *
 * [elapsedDays] measures the time between two reviews in days. By default it is the exact time;
 * the app can count study days instead, as Anki does, so a review late one evening and early the
 * next morning counts as one day apart rather than as a same-day review.
 *
 * [dueAfter] says when a card given an interval of so many days is due. By default it is that many
 * days of 24 hours later; the app keeps the card in the study day the interval names, which a day
 * of 23 or 25 hours around a change of the clocks would otherwise move it out of.
 *
 * A review or preview given a seed draws its fuzz from it, so the intervals shown on the buttons
 * are the ones the card gets. Without one, fuzz is drawn from [random].
 */
class Fsrs(
    private val w: DoubleArray = DEFAULT_WEIGHTS,
    val desiredRetention: Double = 0.9,
    private val learningSteps: List<Duration> = listOf(1.minutes, 10.minutes),
    private val relearningSteps: List<Duration> = listOf(10.minutes),
    private val maximumInterval: Int = 36500,
    private val enableFuzz: Boolean = true,
    private val random: Random = Random.Default,
    private val elapsedDays: (from: Long, to: Long) -> Double = { from, to -> (to - from) / DAY_MS },
    private val dueAfter: (now: Long, days: Int) -> Long = { now, days -> now + days * DAY_MS.toLong() },
) {
    init {
        require(w.size == 21) { "FSRS-6 needs 21 weights" }
        require(w.all(Double::isFinite) && w[20] > 0.0) { "FSRS-6 weights must be finite with positive decay" }
        require(desiredRetention in 0.7..0.99)
        require(maximumInterval in 1 until Int.MAX_VALUE)
    }

    private val decay = -w[20]
    private val factor = 0.9.pow(1 / decay) - 1

    fun retrievability(memory: Memory, now: Long): Double {
        val last = memory.lastReview ?: return 0.0
        if (memory.state == CardState.New || !memory.stability.isFinite() || memory.stability <= 0.0) return 0.0
        val elapsed = max(0.0, elapsedDays(last, now))
        return (1 + factor * elapsed / memory.stability).pow(decay)
    }

    fun preview(memory: Memory, now: Long, seed: Long? = null): Map<Rating, Scheduled> =
        Rating.entries.associateWith { review(memory, it, now, fuzz = enableFuzz && seed != null, seed = seed) }

    fun review(memory: Memory, rating: Rating, now: Long, fuzz: Boolean = enableFuzz, seed: Long? = null): Scheduled {
        val elapsed = memory.lastReview?.let { elapsedDays(it, now) } ?: 0.0
        val r = retrievability(memory, now)
        val g = rating.grade
        var s = when {
            memory.state == CardState.New -> memory.stability
            memory.stability.isFinite() -> max(memory.stability, MIN_STABILITY)
            else -> initialStability(rating)
        }
        var d = when {
            memory.state == CardState.New -> memory.difficulty
            memory.difficulty.isFinite() -> memory.difficulty.coerceIn(1.0, 10.0)
            else -> initialDifficulty(g)
        }

        when {
            memory.state == CardState.New -> {
                s = initialStability(rating)
                d = initialDifficulty(g)
            }
            elapsed < 1 -> {
                s = shortTermStability(s, g)
                d = nextDifficulty(d, g)
            }
            else -> {
                s = if (rating == Rating.Again) forgetStability(d, s, r) else recallStability(d, s, r, rating)
                d = nextDifficulty(d, g)
            }
        }

        val reviewed = memory.copy(stability = s, difficulty = d, lastReview = now, reps = memory.reps + 1)

        return when (memory.state) {
            CardState.New, CardState.Learning -> stepped(reviewed, memory.step, rating, learningSteps, CardState.Learning, now, fuzz, seed)
            CardState.Relearning -> stepped(reviewed, memory.step, rating, relearningSteps, CardState.Relearning, now, fuzz, seed)
            CardState.Review -> if (rating == Rating.Again) {
                val lapsed = reviewed.copy(lapses = memory.lapses + 1)
                if (relearningSteps.isEmpty()) graduate(lapsed, now, fuzz, seed)
                else schedule(lapsed.copy(state = CardState.Relearning, step = 0), relearningSteps[0], now)
            } else {
                graduate(reviewed, now, fuzz, seed, last = daysGiven(memory))
            }
        }
    }

    private fun stepped(
        memory: Memory,
        step: Int,
        rating: Rating,
        steps: List<Duration>,
        state: CardState,
        now: Long,
        fuzz: Boolean,
        seed: Long?,
    ): Scheduled {
        val index = step.coerceAtLeast(0)
        if (steps.isEmpty() || (index >= steps.size && rating != Rating.Again)) return graduate(memory, now, fuzz, seed)
        return when (rating) {
            Rating.Again -> schedule(memory.copy(state = state, step = 0), steps[0], now)
            Rating.Hard -> {
                val interval = when {
                    index == 0 && steps.size == 1 -> steps[0] * 1.5
                    index == 0 -> (steps[0] + steps[1]) / 2
                    else -> steps[index]
                }
                schedule(memory.copy(state = state, step = index), interval, now)
            }
            Rating.Good -> if (index + 1 >= steps.size) {
                graduate(memory, now, fuzz, seed)
            } else {
                schedule(memory.copy(state = state, step = index + 1), steps[index + 1], now)
            }
            Rating.Easy -> graduate(memory, now, fuzz, seed)
        }
    }

    /** [last] is the interval a right answer follows, in days, or 0 after a learning step or a lapse. */
    private fun graduate(memory: Memory, now: Long, fuzz: Boolean, seed: Long?, last: Int = 0): Scheduled {
        var days = nextIntervalDays(memory.stability)
        if (fuzz) days = fuzzed(days, seed, last)
        return Scheduled(memory.copy(state = CardState.Review, step = 0, due = dueAfter(now, days)), days.days)
    }

    /** The interval [memory] was last given. Rounded, since a change of the clocks can move the due time by an hour. */
    private fun daysGiven(memory: Memory): Int {
        val from = memory.lastReview ?: return 0
        return ((memory.due.toDouble() - from) / DAY_MS).roundToInt()
    }

    /** When a card given [days] days at [now] is due, as [review] would set it. */
    fun dueIn(days: Int, now: Long): Long = dueAfter(now, days)

    private fun schedule(memory: Memory, interval: Duration, now: Long) =
        Scheduled(memory.copy(due = now + interval.inWholeMilliseconds), interval)

    fun nextIntervalDays(stability: Double): Int {
        val raw = stability / factor * (desiredRetention.pow(1 / decay) - 1)
        if (!raw.isFinite()) return if (raw > 0) maximumInterval else 1
        return raw.roundToInt().coerceIn(1, maximumInterval)
    }

    /** [nextIntervalDays] with fuzz, for a card scheduled without a review, such as a word sorted as known. */
    fun fuzzedIntervalDays(stability: Double, seed: Long? = null): Int {
        val days = nextIntervalDays(stability)
        return if (enableFuzz) fuzzed(days, seed) else days
    }

    fun initialStability(rating: Rating) = max(w[rating.grade - 1], MIN_STABILITY)

    private fun initialDifficulty(g: Int) = (w[4] - exp(w[5] * (g - 1)) + 1).coerceIn(1.0, 10.0)

    private fun rawInitialDifficulty(g: Int) = w[4] - exp(w[5] * (g - 1)) + 1

    private fun nextDifficulty(d: Double, g: Int): Double {
        val delta = -w[6] * (g - 3)
        val damped = d + delta * (10 - d) / 9
        val reverted = w[7] * rawInitialDifficulty(4) + (1 - w[7]) * damped
        return reverted.coerceIn(1.0, 10.0)
    }

    private fun shortTermStability(s: Double, g: Int): Double {
        var increase = exp(w[17] * (g - 3 + w[18])) * s.pow(-w[19])
        // Hard, Good and Easy never lower stability within a day, as in py-fsrs and ts-fsrs.
        if (g >= Rating.Hard.grade) increase = max(increase, 1.0)
        return max(s * increase, MIN_STABILITY)
    }

    private fun recallStability(d: Double, s: Double, r: Double, rating: Rating): Double {
        val hardPenalty = if (rating == Rating.Hard) w[15] else 1.0
        val easyBonus = if (rating == Rating.Easy) w[16] else 1.0
        val increase = exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp((1 - r) * w[10]) - 1) * hardPenalty * easyBonus
        return max(s * (1 + increase), MIN_STABILITY)
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double {
        val longTerm = w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp((1 - r) * w[14])
        val shortTerm = s / exp(w[17] * w[18])
        return max(min(longTerm, shortTerm), MIN_STABILITY)
    }

    /**
     * [days] moved a little at random. As in Anki, that alone never takes back what the card has gained:
     * an interval longer than the [last] one stays longer, and another isn't shorter than the last if
     * that is within reach. One further below, as after a change of the retention, is left as it is.
     */
    private fun fuzzed(days: Int, seed: Long?, last: Int = 0): Int {
        if (days < 2.5) return days
        var delta = 1.0
        for ((start, end, f) in FUZZ_RANGES) delta += f * max(min(days.toDouble(), end) - start, 0.0)
        val hi = min((days + delta).roundToInt(), maximumInterval)
        val least = when {
            days > last -> last + 1
            last <= hi -> last
            else -> 0
        }
        val lo = max(min(max(2, (days - delta).roundToInt()), hi), least)
        // A fraction of the range rather than nextInt, whose remainder can fall at the end of Hard's
        // range and the start of Good's: from one seed, a longer interval stays the longer one.
        val at = (seed?.let { Random(it) } ?: random).nextDouble()
        return lo + (at * (hi - lo + 1)).toInt()
    }

    companion object {
        const val DAY_MS = 86_400_000.0
        private const val MIN_STABILITY = 0.001

        val DEFAULT_WEIGHTS = doubleArrayOf(
            0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
            1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
        )

        private val FUZZ_RANGES = listOf(
            Triple(2.5, 7.0, 0.15),
            Triple(7.0, 20.0, 0.1),
            Triple(20.0, Double.POSITIVE_INFINITY, 0.05),
        )
    }
}
