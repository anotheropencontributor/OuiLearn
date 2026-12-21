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

import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.core.routine.routineStreak
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoutineTest {
    @Test
    fun isoDayMatchesTheCalendar() {
        for (offset in -400L..400L) {
            val date = LocalDate.of(2026, 12, 12).plusDays(offset)
            assertEquals(date.dayOfWeek.value, Routine.isoDayOf(date.toEpochDay()), date.toString())
        }
    }

    @Test
    fun savedRoutineComesBackTheSame() {
        val r = Routine(
            days = setOf(1, 3, 5),
            items = listOf(RoutineItem(RoutineKind.Reviews, 40), RoutineItem(RoutineKind.LeOuLa, 25), RoutineItem(RoutineKind.Conjugation, 20)),
            goals = listOf(LongGoal(GoalKind.CardsLearned, 2_000)),
            confetti = false,
        )
        assertEquals(r, Routine.decode(r.encode()))
    }

    @Test
    fun unreadableOrOutOfRangeRoutinesAreMadeSafe() {
        assertEquals(Routine(), Routine.decode(null))
        assertEquals(Routine(), Routine.decode("not json"))
        assertEquals(Routine(), Routine.decode("""{"items":[{"kind":"SomethingNew"}]}"""))
        val r = Routine.decode("""{"days":[0,9],"items":[{"kind":"LeOuLa","target":-5},{"kind":"LeOuLa","target":3}]}""")
        assertEquals(Routine.ALL_DAYS, r.days)
        assertEquals(listOf(RoutineItem(RoutineKind.LeOuLa, 1)), r.items)
    }

    /** A backup from a later version can name kinds this one doesn't have: the rest of the routine stays. */
    @Test
    fun itemsAndGoalsOfUnknownKindsAreLeftOutAndTheRestKept() {
        val r = Routine.decode(
            """{"days":[1,2,3],"items":[{"kind":"Reviews","target":40},{"kind":"SomethingNew","target":5},{"kind":"LinkingWords","target":15}],""" +
                """"goals":[{"kind":"FutureGoal","target":3},{"kind":"StreakDays","target":60}],"confetti":false}""",
        )
        assertEquals(setOf(1, 2, 3), r.days)
        assertEquals(listOf(RoutineItem(RoutineKind.Reviews, 40), RoutineItem(RoutineKind.LinkingWords, 15)), r.items)
        assertEquals(listOf(LongGoal(GoalKind.StreakDays, 60)), r.goals)
        assertEquals(false, r.confetti)
    }

    @Test
    fun reviewsAndNewWordsFollowTheStudySettings() {
        val r = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 5), RoutineItem(RoutineKind.NewWords, 5), RoutineItem(RoutineKind.Lessons, 1)))
            .withLinked(dailyGoal = 50, newPerDay = 10)
        assertEquals(listOf(50, 10, 1), r.items.map { it.target })
    }

    @Test
    fun newWordsAskForNoMoreThanTheDayCanGive() {
        val r = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 5), RoutineItem(RoutineKind.NewWords, 5)))
        assertEquals(listOf(50, 3), r.withLinked(dailyGoal = 50, newPerDay = 10, newLeft = 3).items.map { it.target })
        assertEquals(listOf(50, 10), r.withLinked(dailyGoal = 50, newPerDay = 10, newLeft = 30).items.map { it.target })
        val runOut = r.withLinked(dailyGoal = 1, newPerDay = 10, newLeft = 0)
        assertTrue(runOut.status(mapOf(RoutineKind.Reviews to 1), isoDay = 2).complete)
    }

    @Test
    fun routineIsDoneOnlyOnARoutineDayWithEveryItemMet() {
        val r = Routine(days = setOf(1, 2, 3, 4, 5), items = listOf(RoutineItem(RoutineKind.LeOuLa, 25), RoutineItem(RoutineKind.Lessons, 1)))
        val counts = mapOf(RoutineKind.LeOuLa to 30, RoutineKind.Lessons to 1)
        assertTrue(r.status(counts, isoDay = 2).complete)
        assertFalse(r.status(counts, isoDay = 6).complete)
        val half = r.status(mapOf(RoutineKind.LeOuLa to 10), isoDay = 2)
        assertFalse(half.complete)
        assertEquals(listOf(15, 1), half.remaining.map { it.left })
        assertFalse(r.copy(enabled = false).status(counts, 2).complete)
        assertFalse(Routine(items = emptyList()).status(emptyMap(), 2).complete)
    }

    @Test
    fun restDaysNeitherCountNorBreakTheRun() {
        val weekdays = setOf(1, 2, 3, 4, 5)
        val mon = LocalDate.of(2026, 12, 7).toEpochDay()
        val done = setOf(mon - 3, mon) // the Friday before and Monday
        assertEquals(2, routineStreak(done, today = mon, days = weekdays))
        // Tuesday, not done yet: the run up to Monday still counts.
        assertEquals(2, routineStreak(done, today = mon + 1, days = weekdays))
        // Wednesday: Tuesday was missed.
        assertEquals(0, routineStreak(done, today = mon + 2, days = weekdays))
        assertEquals(0, routineStreak(done, today = mon, days = emptySet()))
    }

    @Test
    fun goalsShowHowFarTheyAre() {
        val r = Routine(goals = listOf(LongGoal(GoalKind.CardsLearned, 1_000), LongGoal(GoalKind.StreakDays, 30)))
        val p = r.goalProgress(mapOf(GoalKind.CardsLearned to 250, GoalKind.StreakDays to 40))
        assertEquals(0.25f, p[0].fraction)
        assertTrue(p[1].complete)
        assertEquals(1f, p[1].fraction)
    }
}
