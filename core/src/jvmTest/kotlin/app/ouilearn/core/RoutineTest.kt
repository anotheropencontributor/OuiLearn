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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.ReadyMade
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.core.routine.routineStreak
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
        assertTrue(runOut.status(mapOf(RoutineStep(RoutineKind.Reviews) to 1), isoDay = 2).complete)
    }

    @Test
    fun routineIsDoneOnlyOnARoutineDayWithEveryItemMet() {
        val r = Routine(days = setOf(1, 2, 3, 4, 5), items = listOf(RoutineItem(RoutineKind.LeOuLa, 25), RoutineItem(RoutineKind.Lessons, 1)))
        val counts = mapOf(RoutineStep(RoutineKind.LeOuLa) to 30, RoutineStep(RoutineKind.Lessons) to 1)
        assertTrue(r.status(counts, isoDay = 2).complete)
        assertFalse(r.status(counts, isoDay = 6).complete)
        val half = r.status(mapOf(RoutineStep(RoutineKind.LeOuLa) to 10), isoDay = 2)
        assertFalse(half.complete)
        assertEquals(listOf(15, 1), half.remaining.map { it.left })
        assertFalse(r.copy(enabled = false).status(counts, 2).complete)
        assertFalse(Routine(items = emptyList()).status(emptyMap(), 2).complete)
    }

    @Test
    fun stepsCanNameATenseATopicALessonOrAText() {
        val r = Routine(
            name = "Weeks 3 and 4",
            items = listOf(
                RoutineItem(RoutineKind.Conjugation, 10, of = "PasseCompose", days = setOf(1, 3)),
                RoutineItem(RoutineKind.Conjugation, 20, of = "Imparfait"),
                RoutineItem(RoutineKind.Conjugation, 5),
                RoutineItem(RoutineKind.Topic, 10, of = "tp-health"),
                RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor"),
                RoutineItem(RoutineKind.NamedText, of = "la-parure"),
            ),
        )
        assertEquals(r, Routine.decode(r.encode()))
        // A routine without any of this is written as it always was.
        assertEquals("""{"days":[1,3],"items":[{"kind":"LeOuLa","target":15}]}""", Routine(days = setOf(1, 3), items = listOf(RoutineItem(RoutineKind.LeOuLa, 15))).encode())
    }

    @Test
    fun stepsThatAskForNothingKnownAreLeftOut() {
        val r = Routine.decode(
            """{"name":"  Semaine\n 3\u202e \ud83d\ude00 ","items":[{"kind":"Conjugation","target":10,"of":"FutureTense"},{"kind":"Topic","target":900},""" +
                """{"kind":"Topic","target":900,"of":" tp-food "},{"kind":"Topic","target":5,"of":"tp-food"},{"kind":"LeOuLa","target":10,"of":"x","days":[9,2]},""" +
                """{"kind":"NamedText","target":7,"of":"candide","days":[8]}]}""",
        )
        assertEquals("Semaine 3", r.name)
        assertEquals(
            listOf(RoutineItem(RoutineKind.Topic, 200, "tp-food"), RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(2)), RoutineItem(RoutineKind.NamedText, 1, "candide")),
            r.items,
        )
        // Left with nothing, the routine starts from the usual step.
        assertEquals(Routine.DEFAULT_ITEMS, Routine.decode("""{"items":[{"kind":"Conjugation","of":"FutureTense"}]}""").items)
        assertEquals(emptyList(), Routine(items = emptyList()).sanitized().items)
        assertEquals(Routine.MAX_ITEMS, Routine(items = (1..30).map { RoutineItem(RoutineKind.Topic, of = "t$it") }).sanitized().items.size)
        assertEquals(Routine.MAX_NAME, Routine(name = "a".repeat(90)).sanitized().name!!.length)
        assertEquals(null, Routine(name = "\u200b \n").sanitized().name)
    }

    /** Someone who goes back to 1.2.0 keeps what it knows: the one-tense step as plain Conjugation, asked on every routine day. */
    @Test
    fun version120ReadsARoutineWithNamedSteps() {
        val r = Routine(
            days = setOf(1, 3, 5),
            name = "Weeks 3 and 4",
            items = listOf(
                RoutineItem(RoutineKind.Reviews, 40),
                RoutineItem(RoutineKind.Conjugation, 10, of = "PasseCompose", days = setOf(1)),
                RoutineItem(RoutineKind.Topic, 10, of = "tp-health"),
                RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor"),
            ),
            goals = listOf(LongGoal(GoalKind.WordsKnown), LongGoal(GoalKind.Lessons)),
        )
        val old = Version120.decode(r.encode())!!
        assertEquals(setOf(1, 3, 5), old.days)
        assertEquals(listOf("Reviews" to 40, "Conjugation" to 10), old.items!!.map { it.kind to it.target })
        assertEquals(listOf("Lessons"), old.goals.map { it.kind })
        // With only steps it doesn't know, it falls back to its usual routine.
        assertEquals(null, Version120.decode(Routine(items = listOf(RoutineItem(RoutineKind.Topic, of = "tp-health"))).encode())!!.items)
    }

    @Test
    fun aDayCountsWhenAStepThatRepeatsFallsOnIt() {
        val r = Routine(
            days = setOf(2, 4),
            items = listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = setOf(1)), RoutineItem(RoutineKind.Lessons, 1), RoutineItem(RoutineKind.NamedText, of = "candide")),
        )
        assertEquals(setOf(1, 2, 4), (1..7).filter(r::isRoutineDay).toSet())
        val done = mapOf(RoutineStep(RoutineKind.LeOuLa) to 5)
        assertTrue(r.status(done, isoDay = 1).complete)
        assertFalse(r.status(done, isoDay = 2).complete)
        assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.NamedText), r.status(done, isoDay = 1).items.map { it.item.kind })
        // Without steps nothing can be missed, so every day is a rest day.
        assertTrue((1..7).none(Routine(items = emptyList())::isRoutineDay))
    }

    @Test
    fun aNamedLessonStaysUntilItIsDoneAndNeverHoldsUpTheDay() {
        val lesson = RoutineStep(RoutineKind.NamedLesson, "a2-doctor")
        val r = Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor")))
        val drilled = mapOf(RoutineStep(RoutineKind.LeOuLa) to 5)
        val open = r.status(drilled, isoDay = 1)
        assertTrue(open.complete)
        assertEquals(listOf(lesson), open.remaining.map { it.item.step })
        // Done today it keeps its place and its tick, and from tomorrow it is gone.
        val today = r.status(drilled + (lesson to 1), isoDay = 1, done = setOf(lesson))
        assertEquals(listOf(true, true), today.items.map { it.complete })
        assertEquals(listOf(RoutineKind.LeOuLa), r.status(drilled, isoDay = 2, done = setOf(lesson)).items.map { it.item.kind })
        // Marked not done again, it is asked for again.
        assertEquals(1, r.status(drilled + (lesson to 1), isoDay = 1).remaining.size)
        assertFalse(today.finished)
    }

    @Test
    fun aRoutineOfOnlyNamedStepsIsFinishedAndNeverMissed() {
        val steps = listOf(RoutineStep(RoutineKind.NamedLesson, "a"), RoutineStep(RoutineKind.NamedText, "b"))
        val r = Routine(days = setOf(1, 2, 3), items = steps.map { RoutineItem(it.kind, of = it.of) })
        assertTrue((1..7).none(r::isRoutineDay))
        val open = r.status(emptyMap(), isoDay = 1, done = setOf(steps[0]))
        assertFalse(open.finished || open.complete || open.routineDay)
        assertTrue(open.reminds)
        assertFalse(r.status(emptyMap(), isoDay = 5).reminds)
        assertTrue(r.status(emptyMap(), isoDay = 1, done = steps.toSet()).finished)
        assertFalse(r.copy(enabled = false).status(emptyMap(), isoDay = 1, done = steps.toSet()).finished)
    }

    @Test
    fun renamedTopicsLessonsAndTextsAreFollowed() {
        val ids = IdChanges(
            topics = IdTable(renamed = mapOf("tp-old" to "tp-new")),
            lessons = IdTable(renamed = mapOf("same" to "lesson-new")),
            readings = IdTable(renamed = mapOf("same" to "text-new")),
        )
        val r = Routine(
            items = listOf(
                RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.Topic, 10, "tp-old"), RoutineItem(RoutineKind.Topic, 20, "tp-new"),
                RoutineItem(RoutineKind.NamedLesson, of = "same"), RoutineItem(RoutineKind.NamedText, of = "same"),
            ),
        )
        assertEquals(listOf(null, "tp-new", "lesson-new", "text-new"), r.withCurrentIds(ids).items.map { it.of })
        assertEquals(10, r.withCurrentIds(ids).items[1].target)
    }

    @Test
    fun whatARoutineAsksForLeavesOutGoalsRemindersAndTheStudySettings() {
        val r = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 20), RoutineItem(RoutineKind.LeOuLa, 5)))
        assertTrue(r.asksTheSameAs(r.copy(name = "Mine", confetti = false, goals = listOf(LongGoal(GoalKind.Lessons)), items = r.items.reversed())))
        assertTrue(r.asksTheSameAs(r.withLinked(dailyGoal = 5, newPerDay = 5)))
        assertFalse(r.asksTheSameAs(r.copy(days = setOf(1))))
        assertFalse(r.asksTheSameAs(r.copy(items = r.items.map { it.copy(target = 4) })))
        assertFalse(r.asksTheSameAs(r.copy(enabled = false)))
    }

    /** How 1.2.0 reads a routine, kept as it was, since people can go back to it with a newer backup. */
    private object Version120 {
        @Serializable
        data class Item(val kind: String, val target: Int? = null)

        @Serializable
        data class Read(val days: Set<Int> = (1..7).toSet(), val items: List<Item>? = null, val goals: List<Item> = emptyList())

        private val KINDS = setOf(
            "Reviews", "NewWords", "LeOuLa", "Conjugation", "Expressions", "Constructions", "LinkingWords", "Lessons", "Readings", "Mistakes", "Situations",
        )
        private val GOALS = setOf("CardsLearned", "StreakDays", "Lessons", "Readings", "Reviews", "RoutineDays")
        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String): Read? = runCatching { json.decodeFromString(Read.serializer(), text) }.getOrNull()?.let { read ->
            read.copy(items = read.items?.filter { it.kind in KINDS }?.distinctBy { it.kind }?.ifEmpty { null }, goals = read.goals.filter { it.kind in GOALS })
        }
    }

    @Test
    fun restDaysNeitherCountNorBreakTheRun() {
        val weekend = { day: Long -> Routine.isoDayOf(day) > 5 }
        val mon = LocalDate.of(2026, 12, 7).toEpochDay()
        val done = setOf(mon - 3, mon) // the Friday before and Monday
        assertEquals(2, routineStreak(done, today = mon, isRest = weekend))
        // Tuesday, not done yet: the run up to Monday still counts.
        assertEquals(2, routineStreak(done, today = mon + 1, isRest = weekend))
        // Wednesday: Tuesday was missed.
        assertEquals(0, routineStreak(done, today = mon + 2, isRest = weekend))
        assertEquals(0, routineStreak(done - mon, today = mon, isRest = { true }))
        // Done today, and then the routine changed to one that rests today: the day still counts.
        assertEquals(1, routineStreak(done, today = mon, isRest = { true }))
        assertEquals(0, routineStreak(emptySet(), today = mon, isRest = weekend))
    }

    @Test
    fun goalsShowHowFarTheyAre() {
        val r = Routine(goals = listOf(LongGoal(GoalKind.CardsLearned, 1_000), LongGoal(GoalKind.StreakDays, 30)))
        val p = r.goalProgress(mapOf(GoalKind.CardsLearned to 250, GoalKind.StreakDays to 40))
        assertEquals(0.25f, p[0].fraction)
        assertTrue(p[1].complete)
        assertEquals(1f, p[1].fraction)
    }

    @Test
    fun aRoutineOfCardsIsCoveredByStudy() {
        val start = Routine()
        assertTrue(start.onlyFlashcards)
        val words = start.copy(items = start.items + RoutineItem(RoutineKind.NewWords))
        assertFalse(words.onlyFlashcards)
        assertTrue(words.coveredByStudy)
        assertFalse(start.copy(items = start.items + RoutineItem(RoutineKind.Conjugation)).coveredByStudy)
    }

    @Test
    fun changingTheDaysOfOneStepLeavesTheOthers() {
        val verbs = RoutineItem(RoutineKind.Conjugation, 10)
        val start = Routine(days = setOf(1, 3, 5), items = listOf(RoutineItem(RoutineKind.Reviews), verbs, RoutineItem(RoutineKind.NamedText, of = "candide")))
        val moved = start.withDays(verbs.step, setOf(2, 3))
        assertEquals(setOf(1, 3, 5), moved.daysOf(moved.items[0]))
        assertEquals(setOf(2, 3), moved.daysOf(moved.items[1]))
        // 1.2.0 knows only the routine's own days, so they are all the days with a step.
        assertEquals(setOf(1, 2, 3, 5), moved.days)
        assertEquals(setOf(1, 2, 3, 5), (1..7).filter(moved::isRoutineDay).toSet())
        assertEquals(listOf(RoutineKind.Conjugation, RoutineKind.NamedText), moved.status(emptyMap(), isoDay = 2).items.map { it.item.kind })
        // Back on the days it had, the routine is written as it was.
        assertEquals(start, moved.withDays(verbs.step, setOf(1, 3, 5)))
        assertEquals(start, start.withDays(verbs.step, emptySet()))
        assertEquals(moved, moved.sanitized())
        assertEquals(moved, Routine.decode(moved.encode()))
        // A day that only the step taken out had is a rest day again.
        assertEquals(setOf(1, 3, 5), moved.copy(items = moved.items.filterNot { it.step == verbs.step }).sanitized().days)
    }

    @Test
    fun aRoutineWithoutDaysOfItsStepsIsWrittenAsBefore() {
        for (r in listOf(Routine(), Routine(days = setOf(1, 4), items = listOf(RoutineItem(RoutineKind.LeOuLa, 5))), Routine(days = setOf(2), items = emptyList()), Routine(days = setOf(6), items = listOf(RoutineItem(RoutineKind.NamedText, of = "candide"))))) {
            assertEquals(r, r.sanitized())
        }
    }

    @Test
    fun aLessonWithADayWaitsForIt() {
        // 21 December 2026 is a Monday.
        val monday = 20_808L
        assertEquals(1, Routine.isoDayOf(monday))
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor", days = setOf(4))
        // Accepted from Monday to Sunday.
        fun from(item: RoutineItem, on: Int) = item.acceptedOn(monday + on - 1).from
        assertEquals(listOf(monday + 3, monday + 3, monday + 3, monday + 3, monday + 4, monday + 5, monday + 10), (1..7).map { from(lesson, it) })
        // Chosen on the learner's own page, it is always the next one.
        assertEquals(listOf(monday + 3, monday + 3, monday + 3, monday + 3, monday + 10, monday + 10, monday + 10), (0..6).map { lesson.startingOn(4, monday + it).from })
        assertEquals(RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor"), lesson.startingOn(null, monday))

        val r = Routine(items = listOf(lesson.acceptedOn(monday)))
        assertEquals(emptyList(), r.status(emptyMap(), 1, day = monday).items)
        assertFalse(r.status(emptyMap(), 1, day = monday).let { it.reminds || it.namedDone || it.finished })
        assertEquals(1, r.status(emptyMap(), 4, day = monday + 3).remaining.size)
        assertEquals(1, r.status(emptyMap(), 1, day = monday + 7).remaining.size)
        // Done early, it is done.
        assertTrue(r.status(emptyMap(), 1, setOf(lesson.step), monday).finished)
        // A date set by a clock that was a year ahead keeps nothing waiting.
        assertEquals(1, Routine(items = listOf(lesson.acceptedOn(monday + 365))).status(emptyMap(), 1, day = monday).remaining.size)
        // What is sent has the date until it has passed, and then the day of the week alone.
        fun sent(on: Long) = (RoutineCode.read(RoutineCode.write(r.sentOn(on))) as SharedRoutine.Read).routine.items
        assertEquals(r.items, sent(monday))
        assertEquals(r.items, sent(monday + 3))
        assertEquals(listOf(lesson), sent(monday + 4))
        assertTrue(r.samePlanAs(Routine(items = listOf(lesson))))
        assertEquals(r, Routine.decode(r.encode()))
        // The names it is saved under never change.
        assertEquals("""{"items":[{"kind":"NamedLesson","of":"a2-doctor","days":[4],"from":20811}]}""", r.encode())
        assertEquals(listOf(RoutineItem(RoutineKind.LeOuLa, 5, days = setOf(1))), listOfNotNull(RoutineItem(RoutineKind.LeOuLa, 5, days = setOf(1), from = 9).sanitized()))
        assertEquals(setOf(2), RoutineItem(RoutineKind.NamedText, of = "candide", days = setOf(5, 2)).sanitized()!!.days)
    }

    /** "From Monday" sent on a Friday is the Monday to come, whichever day the message is opened. */
    @Test
    fun aDateFromAMessageIsTheDayTheSenderMeant() {
        val monday = 20_808L
        val sent = RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor").startingOn(1, monday - 3)
        assertEquals(monday, sent.from)
        // Opened from that Friday to the Wednesday after: it waits for Monday, and then starts at once.
        assertEquals(listOf(monday, monday, monday, monday, monday + 1, monday + 2), (-3L..2L).map { sent.acceptedOn(monday + it).from })
        assertEquals(listOf(true, true, true, false, false, false), (-3L..2L).map { sent.acceptedOn(monday + it).waits(monday + it) })
        // Also on the Sunday after, when a day of the week alone would mean the next Monday.
        assertFalse(sent.acceptedOn(monday + 6).waits(monday + 6))
        assertTrue(sent.copy(from = null).acceptedOn(monday + 6).waits(monday + 6))
        // A date that can't be right goes by the day of the week.
        for (odd in listOf(monday + 365, monday + 1, Long.MAX_VALUE)) assertEquals(monday, sent.copy(from = odd).acceptedOn(monday - 1).from)
        // A newer message has the last word over the routine as it was left, and an old one doesn't.
        val left = sent.copy(from = monday - 7)
        assertEquals(monday, sent.resumedOn(monday - 3, left).from)
        assertEquals(monday - 7, sent.resumedOn(monday + 1, left).from)
        assertEquals(monday - 7, sent.copy(from = null).resumedOn(monday - 3, left).from)
    }

    /** The step's page says that the lesson comes on that day, so it does, whatever else the day has. */
    @Test
    fun aLessonComesOnItsDayWhenNothingElseDoes() {
        val monday = 20_808L
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor", days = setOf(4))
        val verbs = RoutineItem(RoutineKind.Conjugation, 10)
        val r = Routine(days = setOf(1, 3, 5), items = listOf(verbs, lesson.acceptedOn(monday))).sanitized()
        fun on(day: Long, counts: Map<RoutineStep, Int> = emptyMap(), done: Set<RoutineStep> = emptySet()) = r.status(counts, Routine.isoDayOf(day), done, day)
        assertFalse(on(monday + 1).reminds)
        val thursday = on(monday + 3)
        assertTrue(thursday.reminds)
        assertEquals(listOf(lesson.step), thursday.remaining.map { it.item.step })
        // It is still a rest day for the streak.
        assertFalse(thursday.routineDay || thursday.complete)
        // Done, it keeps its tick that day, and the next Thursday is free.
        assertEquals(listOf(true), on(monday + 3, mapOf(lesson.step to 1), setOf(lesson.step)).items.map { it.complete })
        assertFalse(on(monday + 10, done = setOf(lesson.step)).reminds)
        // Until it is done, it comes on the days with steps too, and on each Thursday.
        assertEquals(listOf(4, 5, 1, 3, 4), (3L..10L).filter { on(monday + it).reminds }.map { Routine.isoDayOf(monday + it) })
        // One whose day has passed when the routine arrives is there that same day.
        val late = Routine(days = setOf(1), items = listOf(verbs, lesson.acceptedOn(monday + 5))).sanitized()
        assertTrue(late.status(emptyMap(), 6, day = monday + 5).reminds)
        assertFalse(late.status(emptyMap(), 7, day = monday + 6).reminds)
        // A routine that is turned off reminds of nothing.
        assertFalse(r.copy(enabled = false).status(emptyMap(), 4, day = monday + 3).reminds)
    }

    @Test
    fun readyMadeRoutinesHoldWhatTheyAreNamedFor() {
        for (level in Level.entries) {
            val all = ReadyMade.of(level).map { it.routine(level, it.name) }
            assertEquals(4, all.distinctBy { it.items }.size)
            for (r in all) {
                assertEquals(r, r.sanitized())
                assertEquals(SharedRoutine.Read(r, 0), RoutineCode.read(RoutineCode.write(r)))
                assertTrue((1..7).all(r::isRoutineDay))
            }
        }
    }

    /** A shared routine can ask for a lesson the learner has done already. */
    @Test
    fun aStepToBeDoneAgainWaitsForToday() {
        val lesson = RoutineStep(RoutineKind.NamedLesson, "a1-cafe")
        val before = setOf(lesson)
        val once = Routine(items = listOf(RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe")))
        val again = once.copy(items = once.items.map { it.copy(again = true) })
        assertTrue(once.status(emptyMap(), 1, before).finished)
        assertEquals(1, again.status(emptyMap(), 1, before).remaining.size)
        assertFalse(again.status(emptyMap(), 1, before).namedDone)
        assertTrue(again.status(mapOf(lesson to 1), 1, before).finished)
        assertTrue(once.asksTheSameAs(again))
        assertEquals(again, Routine.decode(again.encode()))
        // Only a lesson or a text can be done and over with.
        assertFalse(RoutineItem(RoutineKind.LeOuLa, 5, again = true).sanitized()!!.again)
    }

    @Test
    fun aRoutineThatGoesOnSaysWhenItsLessonsAndTextsAreDone() {
        val text = RoutineStep(RoutineKind.NamedText, "candide")
        val r = Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.NamedText, of = "candide")))
        assertFalse(r.status(emptyMap(), 1).namedDone)
        val done = r.status(emptyMap(), 1, setOf(text))
        assertTrue(done.namedDone)
        assertFalse(done.finished)
        assertFalse(Routine().status(emptyMap(), 1).namedDone)
    }

    @Test
    fun usingAnotherRoutineLeavesWhatBelongsToTheLearner() {
        val mine = Routine(enabled = false, goals = listOf(LongGoal(GoalKind.Lessons, 30)), remindOnRoutineDaysOnly = false, confetti = false, name = "Mine")
        val plan = Routine(days = setOf(1, 2), items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)), name = "Theirs", goals = listOf(LongGoal(GoalKind.Reviews)))
        val now = mine.using(plan)
        assertEquals(mine.copy(enabled = true, days = plan.days, items = plan.items, name = "Theirs"), now)
        assertTrue(now.samePlanAs(plan))
        assertFalse(now.samePlanAs(plan.copy(name = null)))
        assertEquals(now, now.plan().let(mine::using))
    }

    @Test
    fun addingStepsKeepsTheirDaysAndSkipsTheOnesItHas() {
        val mine = Routine(days = setOf(1, 3), items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)))
        val plan = Routine(
            days = setOf(2, 4),
            items = listOf(RoutineItem(RoutineKind.LeOuLa, 50), RoutineItem(RoutineKind.Expressions, 5), RoutineItem(RoutineKind.Mistakes, 1, days = setOf(1, 3)), RoutineItem(RoutineKind.NamedText, of = "candide")),
        )
        val both = mine.plusSteps(plan)
        assertEquals(
            listOf(RoutineKind.LeOuLa to setOf(1, 3), RoutineKind.Expressions to setOf(2, 4), RoutineKind.Mistakes to setOf(1, 3)),
            both.items.dropLast(1).map { it.kind to both.daysOf(it) },
        )
        assertEquals(RoutineItem(RoutineKind.NamedText, of = "candide"), both.items.last())
        assertEquals(5, both.items.first().target)
        assertEquals(setOf(1, 2, 3, 4), both.days)
        assertEquals(both, both.plusSteps(plan))
        val full = Routine(items = List(Routine.MAX_ITEMS - 1) { RoutineItem(RoutineKind.NamedText, of = "text-$it") })
        assertEquals(Routine.MAX_ITEMS, full.plusSteps(plan).items.size)
    }

    @Test
    fun aSavedStepIsAsItWasSetUp() {
        val mine = Routine(days = setOf(1, 3), items = listOf(RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.Mistakes, 1)))
        val both = mine.withStep(RoutineItem(RoutineKind.Expressions, 15, days = setOf(3, 6)))
        assertEquals(setOf(3, 6), both.daysOf(both.items.last()))
        assertEquals(listOf(setOf(1, 3), setOf(1, 3)), both.items.dropLast(1).map(both::daysOf))
        assertEquals(setOf(1, 3), mine.withStep(RoutineItem(RoutineKind.Expressions)).let { it.daysOf(it.items.last()) })
        // One that came back meanwhile is there once, as it was chosen last.
        val again = both.withStep(RoutineItem(RoutineKind.LeOuLa, 30))
        assertEquals(listOf(RoutineKind.Mistakes, RoutineKind.Expressions, RoutineKind.LeOuLa), again.items.map { it.kind })
        assertEquals(30, again.items.last().target)
    }

    @Test
    fun savedRoutinesComeBackWithoutTheOnesThisVersionCannotShow() {
        val one = Routine(name = "One", days = setOf(1), items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)))
        val saved = listOf(one, Routine())
        assertEquals(saved, Routine.decodeAll(Routine.encodeAll(saved)))
        assertEquals(emptyList(), Routine.decodeAll(null))
        assertEquals(emptyList(), Routine.decodeAll("not json"))
        assertEquals(listOf(one), Routine.decodeAll("""[{"items":[{"kind":"New"}]},7,${one.encode()},{"items":"x"}]"""))
    }
}
