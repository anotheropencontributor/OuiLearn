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

package app.ouilearn.core

import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class FsrsTest {
    private val fsrs = Fsrs(enableFuzz = false)
    private val now = 1_700_000_000_000L

    @Test
    fun newCardGoesThroughLearningSteps() {
        val first = fsrs.review(Memory(), Rating.Good, now)
        assertEquals(CardState.Learning, first.memory.state)
        assertEquals(10.minutes, first.interval)

        val second = fsrs.review(first.memory, Rating.Good, now + 10.minutes.inWholeMilliseconds)
        assertEquals(CardState.Review, second.memory.state)
        assertTrue(second.interval >= 1.days)
    }

    @Test
    fun easyGraduatesImmediately() {
        val result = fsrs.review(Memory(), Rating.Easy, now)
        assertEquals(CardState.Review, result.memory.state)
        assertTrue(result.interval >= 1.days)
    }

    @Test
    fun lapseMovesToRelearning() {
        var memory = fsrs.review(Memory(), Rating.Easy, now).memory
        val later = memory.due
        memory = fsrs.review(memory, Rating.Again, later).memory
        assertEquals(CardState.Relearning, memory.state)
        assertEquals(1, memory.lapses)
    }

    @Test
    fun intervalsGrowWithSuccessfulReviews() {
        var memory = fsrs.review(Memory(), Rating.Easy, now).memory
        var previous = 0L
        repeat(5) {
            val result = fsrs.review(memory, Rating.Good, memory.due)
            assertTrue(result.interval.inWholeDays >= previous)
            previous = result.interval.inWholeDays
            memory = result.memory
        }
        assertTrue(previous > 30)
    }

    @Test
    fun previewIsOrdered() {
        val memory = fsrs.review(Memory(), Rating.Easy, now).memory
        val preview = fsrs.preview(memory, memory.due)
        val hard = preview.getValue(Rating.Hard).interval
        val good = preview.getValue(Rating.Good).interval
        val easy = preview.getValue(Rating.Easy).interval
        assertTrue(hard <= good && good <= easy, "$hard $good $easy")
    }

    @Test
    fun retrievabilityAtIntervalMatchesTarget() {
        val memory = fsrs.review(Memory(), Rating.Easy, now).memory
        val days = fsrs.nextIntervalDays(memory.stability)
        val r = fsrs.retrievability(memory, now + days.days.inWholeMilliseconds)
        assertTrue(r in 0.85..0.95, "r=$r")
    }

    @Test
    fun fuzzStaysNearInterval() {
        val fuzzy = Fsrs(random = Random(42))
        val memory = Memory(state = CardState.Review, stability = 40.0, difficulty = 5.0, lastReview = now, due = now)
        repeat(20) {
            val result = fuzzy.review(memory, Rating.Good, now + 40.days.inWholeMilliseconds)
            assertTrue(result.interval.inWholeDays > 30)
        }
    }

    /** The buttons draw their fuzz from the same seed, and a wider range must not turn that into a shorter wait. */
    @Test
    fun fuzzKeepsTheButtonsInOrder() {
        val fuzzy = Fsrs()
        val random = Random(7)
        repeat(20_000) { seed ->
            val waited = random.nextInt(1, 200)
            val memory = Memory(
                state = CardState.Review, stability = random.nextDouble(1.0, 200.0), difficulty = random.nextDouble(1.0, 10.0),
                lastReview = now, due = now,
            )
            val shown = fuzzy.preview(memory, now + waited.days.inWholeMilliseconds, seed.toLong()).mapValues { it.value.interval }
            assertTrue(
                shown.getValue(Rating.Hard) <= shown.getValue(Rating.Good) && shown.getValue(Rating.Good) <= shown.getValue(Rating.Easy),
                "$memory after $waited days: $shown",
            )
        }
    }

    /**
     * A card given [last] days and answered Good again at once. That leaves a stability of 3 or more as it
     * is, so at 90% retention the interval is [days] before fuzz.
     */
    private fun daysAfter(last: Int, days: Int, scheduler: Fsrs = Fsrs(), moved: Long = 0L): Set<Int> {
        val memory = Memory(
            state = CardState.Review, stability = days.toDouble(), difficulty = 5.0,
            lastReview = now, due = now + last.days.inWholeMilliseconds + moved,
        )
        return (0L until 300L).map { scheduler.review(memory, Rating.Good, now, seed = it).interval.inWholeDays.toInt() }.toSet()
    }

    @Test
    fun fuzzNeverTakesBackWhatACardHasGained() {
        // Without a last interval to keep to, 4 days become 3 to 5, and 10 become 8 to 12.
        assertEquals((3..5).toSet(), daysAfter(last = 0, days = 4))
        assertEquals((8..12).toSet(), daysAfter(last = 0, days = 10))
        // A longer interval stays longer than the last one.
        assertEquals((5..6).toSet(), daysAfter(last = 4, days = 5))
        assertEquals((10..12).toSet(), daysAfter(last = 9, days = 10))
        // One that is the same or a little shorter doesn't go below the last one.
        assertEquals((4..5).toSet(), daysAfter(last = 4, days = 4))
        assertEquals((11..12).toSet(), daysAfter(last = 11, days = 10))
        // One far below it, as after a change of the retention, is free to be shorter.
        assertEquals((8..12).toSet(), daysAfter(last = 13, days = 10))
        assertEquals((8..12).toSet(), daysAfter(last = 60, days = 10))
    }

    @Test
    fun theLastIntervalIsReadInWholeDaysAcrossAChangeOfTheClocks() {
        for (hour in listOf(-3_600_000L, 3_600_000L)) assertEquals((10..12).toSet(), daysAfter(last = 9, days = 10, moved = hour))
        // A due time that makes no sense holds nothing back.
        for (due in listOf(0L, Long.MIN_VALUE, Long.MAX_VALUE)) {
            val memory = Memory(state = CardState.Review, stability = 10.0, difficulty = 5.0, lastReview = now, due = due)
            val seen = (0L until 300L).map { Fsrs().review(memory, Rating.Good, now, seed = it).interval.inWholeDays.toInt() }
            assertEquals((8..12).toSet(), seen.toSet(), "$due")
        }
    }

    @Test
    fun theLastIntervalNeverLiftsOneOverTheMaximum() {
        val short = Fsrs(maximumInterval = 30)
        assertEquals(setOf(30), daysAfter(last = 30, days = 90, short))
        assertEquals(setOf(30), daysAfter(last = 29, days = 90, short))
        // The maximum was lowered since.
        assertEquals((27..30).toSet(), daysAfter(last = 60, days = 90, short))
    }

    @Test
    fun rightAnswersKeepWhatTheyGainedWheneverTheyCome() {
        val random = Random(11)
        for (retention in listOf(0.7, 0.8, 0.9, 0.95, 0.99)) {
            val fuzzy = Fsrs(desiredRetention = retention)
            repeat(4_000) { round ->
                val stability = random.nextDouble(0.5, 400.0)
                val last = fuzzy.fuzzedIntervalDays(stability, round.toLong())
                val memory = Memory(
                    state = CardState.Review, stability = stability, difficulty = random.nextDouble(1.0, 10.0),
                    lastReview = now, due = now + last.days.inWholeMilliseconds,
                )
                // The same day, early, on the day, and up to three times as late.
                for (waited in listOf(0, last / 2, last, last * 3)) {
                    val seed = random.nextLong()
                    val at = now + waited.days.inWholeMilliseconds
                    val shown = fuzzy.preview(memory, at, seed)
                    for (rating in listOf(Rating.Hard, Rating.Good, Rating.Easy)) {
                        val given = shown.getValue(rating)
                        val days = given.interval.inWholeDays.toInt()
                        val exact = fuzzy.nextIntervalDays(given.memory.stability)
                        val about = "$rating at $retention, $last days, answered after $waited: $exact, given $days"
                        assertTrue(days >= last, about)
                        if (exact > last) assertTrue(days > last, about)
                        assertTrue(days >= fuzzy.fuzzedIntervalDays(given.memory.stability, seed), about)
                        assertEquals(given, fuzzy.review(memory, rating, at, seed = seed), about)
                    }
                    assertTrue(shown.getValue(Rating.Hard).interval <= shown.getValue(Rating.Good).interval)
                    assertTrue(shown.getValue(Rating.Good).interval <= shown.getValue(Rating.Easy).interval)
                }
            }
        }
    }

    @Test
    fun aForgottenCardStartsOverWhateverItsLastInterval() {
        val before = Memory(state = CardState.Review, stability = 60.0, difficulty = 5.0, lastReview = now, due = now + 60.days.inWholeMilliseconds, reps = 6)
        for (scheduler in listOf(Fsrs(), Fsrs(relearningSteps = emptyList()))) {
            repeat(50) { seed ->
                var result = scheduler.review(before, Rating.Again, before.due, seed = seed.toLong())
                if (result.memory.state == CardState.Relearning) result = scheduler.review(result.memory, Rating.Good, result.memory.due, seed = seed.toLong())
                assertEquals(CardState.Review, result.memory.state)
                assertEquals(scheduler.fuzzedIntervalDays(result.memory.stability, seed.toLong()), result.interval.inWholeDays.toInt())
                assertTrue(result.interval < 30.days, "${result.interval}")
            }
        }
    }

    @Test
    fun aHigherRetentionStillShortensTheIntervals() {
        val memory = Memory(state = CardState.Review, stability = 60.0, difficulty = 5.0, lastReview = now, due = now + 60.days.inWholeMilliseconds)
        val strict = Fsrs(desiredRetention = 0.97)
        repeat(50) { seed ->
            val days = strict.review(memory, Rating.Good, memory.due, seed = seed.toLong())
            assertTrue(days.interval < 60.days, "${days.interval}")
            assertEquals(strict.fuzzedIntervalDays(days.memory.stability, seed.toLong()), days.interval.inWholeDays.toInt())
        }
    }

    @Test
    fun damagedStateDoesNotCrash() {
        val zeroStability = Memory(state = CardState.Review, stability = 0.0, difficulty = 0.0, lastReview = now, due = now)
        assertEquals(0.0, fsrs.retrievability(zeroStability, now))
        val reviewed = fsrs.review(zeroStability, Rating.Good, now + 2.days.inWholeMilliseconds)
        assertTrue(reviewed.memory.stability > 0.0)
        assertTrue(reviewed.interval.inWholeDays >= 1)

        val negativeStep = Memory(state = CardState.Learning, step = -1, stability = 1.0, difficulty = 5.0, lastReview = now, due = now)
        val stepped = fsrs.review(negativeStep, Rating.Hard, now)
        assertEquals(0, stepped.memory.step)
    }

    @Test
    fun theButtonsShowTheIntervalTheCardGets() {
        val fuzzy = Fsrs()
        var memory = fuzzy.review(Memory(), Rating.Easy, now, seed = 1).memory
        repeat(6) { reps ->
            val at = memory.due
            val seed = 42L + reps
            val shown = fuzzy.preview(memory, at, seed)
            for (rating in Rating.entries) {
                assertEquals(shown.getValue(rating).interval, fuzzy.review(memory, rating, at, seed = seed).interval, "$rating")
            }
            memory = fuzzy.review(memory, Rating.Good, at, seed = seed).memory
        }
        // Fuzz still spreads cards out: across seeds, a 30-day interval takes several values.
        val values = (0L until 50L).map { fuzzy.fuzzedIntervalDays(30.0, it) }.toSet()
        assertTrue(values.size > 3, "$values")
    }

    @Test
    fun theAppSaysWhenACardGivenSomeDaysIsDue() {
        val asked = mutableListOf<Pair<Long, Int>>()
        val scheduler = Fsrs(enableFuzz = false, dueAfter = { now, days -> asked += now to days; now + days * 1_000L })
        val now = 1_700_000_000_000L
        // Learning steps are minutes and keep their own time.
        val step = scheduler.review(Memory(), Rating.Good, now)
        assertEquals(now + 10 * 60_000L, step.memory.due)
        assertTrue(asked.isEmpty())
        val graduated = scheduler.review(step.memory, Rating.Good, now + 600_000L)
        val days = graduated.interval.inWholeDays.toInt()
        assertEquals(listOf(now + 600_000L to days), asked)
        assertEquals(now + 600_000L + days * 1_000L, graduated.memory.due)
        assertEquals(now + 5_000L, scheduler.dueIn(5, now))
    }

    @Test
    fun studyDaysCountAReviewNextMorningAsADayLater() {
        val dayStart = 4 * 3_600_000L
        fun studyDay(t: Long) = (t - dayStart).floorDiv(86_400_000L)
        val byStudyDay = Fsrs(enableFuzz = false, elapsedDays = { from, to -> (studyDay(to) - studyDay(from)).toDouble() })
        // 10 PM, then 8 AM the next morning: ten hours, but the study day changed at 4 AM.
        val evening = 1_699_999_200_000L - 1_699_999_200_000L % 86_400_000L + 22 * 3_600_000L
        val morning = evening + 10 * 3_600_000L
        val card = Memory(state = CardState.Review, stability = 1.0, difficulty = 5.0, lastReview = evening, due = evening + 86_400_000L)
        val counted = byStudyDay.review(card, Rating.Good, morning).memory.stability
        val sameDay = fsrs.review(card, Rating.Good, morning).memory.stability
        assertTrue(counted > sameDay, "study days $counted, clock time $sameDay")
        assertEquals(fsrs.review(card, Rating.Good, evening + 86_400_000L).memory.stability, counted, 1e-9)
    }
}
