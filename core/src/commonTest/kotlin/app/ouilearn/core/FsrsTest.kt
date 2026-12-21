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
