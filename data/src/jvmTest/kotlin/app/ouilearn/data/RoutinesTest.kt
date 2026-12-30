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

import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.core.routine.routineStreak
import app.ouilearn.data.db.OuiDatabase
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Changing from one routine to another must cost the learner nothing: no streak, no settings, no step done. */
class RoutinesTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private lateinit var routines: Routines

    /** One thing at a time and in order: a test that waited for a day goes on after the tracker has dealt with it. */
    private val inOrder = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + inOrder)
    private val hour = farHour()
    private val day = StudyDay(hour)
    private var ahead = 0L
    private fun now() = nowMillis() + ahead
    private fun today() = day.dayNumber(now())

    private val text = RoutineStep(RoutineKind.NamedText, "candide")
    private val lesson = RoutineStep(RoutineKind.NamedLesson, "a1-cafe")
    private val shared = Routine(
        name = "Week 3",
        items = listOf(RoutineItem(RoutineKind.LeOuLa, 1), RoutineItem(RoutineKind.NamedLesson, of = lesson.of), RoutineItem(RoutineKind.NamedText, of = text.of)),
    )

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, dayStartHour = hour) }
        progress = testProgress(db) { today() }
        routines = Routines(settings, progress.activity, ::now)
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    private fun tracker() = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = ::now)

    private suspend fun left(tracker: RoutineTracker) = tracker.now()!!.status.remaining.map { it.item.step }

    @Test
    fun onlyTheNameStepsAndDaysChange() = runBlocking {
        val mine = Routine(enabled = false, name = "Mine", days = setOf(1, 3), goals = listOf(LongGoal(GoalKind.Lessons, 40)), remindOnRoutineDaysOnly = false, confetti = false)
        settings.update {
            it.copy(routine = mine, dailyGoal = 33, newPerDay = 4, startLevel = Level.B1, remindersEnabled = true, reminderTimes = listOf(480), reminderMinutes = 480)
        }
        val before = settings.current()
        routines.use(shared)
        val after = settings.current()
        assertEquals(before.copy(routine = mine.copy(enabled = true, name = "Week 3", days = shared.days, items = shared.items), savedRoutines = listOf(mine.plan())), after)
    }

    @Test
    fun aStepAddedOnTheRoutinesPageDoesNotTurnItOn() = runBlocking {
        settings.update { it.copy(routine = Routine(enabled = false, days = setOf(2))) }
        routines.add(RoutineStep(RoutineKind.LeOuLa), again = false)
        routines.add(RoutineStep(RoutineKind.LeOuLa), again = false)
        assertEquals(Routine(enabled = false, days = setOf(2), items = Routine.DEFAULT_ITEMS + RoutineItem(RoutineKind.LeOuLa)), settings.current().routine)
        // Steps someone sent are there to be used, so those do.
        val before = routines.add(shared)
        assertTrue(settings.current().routine.enabled)
        routines.undo(before)
        assertEquals(before, settings.current())
    }

    /** A save that failed after it was written runs again, and must not lose the routine before. */
    @Test
    fun usingTheSameRoutineTwiceKeepsTheOneBefore() = runBlocking {
        val mine = Routine(name = "Mine", items = listOf(RoutineItem(RoutineKind.Expressions, 5)))
        val start = Settings(routine = mine)
        val once = start.usingRoutine(shared)!!
        assertEquals(once, once.usingRoutine(shared))
        assertEquals(listOf(mine), once.savedRoutines)
        // And there and back again.
        val back = once.usingRoutine(once.savedRoutines.single())!!
        assertEquals(mine, back.routine)
        assertEquals(listOf(shared), back.savedRoutines)
        assertEquals(back, back.usingRoutine(mine))
    }

    /** Trying someone else's routine for a day mustn't tick off what the learner's own still asks for. */
    @Test
    fun goingBackStillAsksForWhatWasToBeDoneAgain() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        ahead += DAY
        val tracker = tracker()
        routines.use(shared, again = setOf(text))
        val mine = settings.current().routine
        routines.use(Routine(name = "Next"))
        routines.use(settings.current().savedRoutines.first { it.name == mine.name })
        assertEquals(mine, settings.current().routine)
        assertEquals("Next", settings.current().savedRoutines.first().name)
        assertTrue(text in left(tracker))
    }

    /** Read today for its own sake, while another routine was in use, it counts for the one that waited for it. */
    @Test
    fun whatASavedRoutineWaitedForCountsWhenItWasDoneToday() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        ahead += DAY
        val tracker = tracker()
        routines.use(shared, again = setOf(text))
        routines.use(Routine(name = "Next"))
        progress.activity.countReading(text.of!!)
        routines.use(shared, again = setOf(text))
        assertFalse(text in left(tracker))
    }

    @Test
    fun turningTheSameRoutineOnAgainKeepsTheOneBefore() {
        val before = listOf(Routine(name = "Before"))
        val off = Settings(routine = shared.copy(enabled = false), savedRoutines = before)
        assertEquals(before, off.usingRoutine(shared)!!.savedRoutines)
        assertTrue(off.usingRoutine(shared)!!.routine.enabled)
        // Nor is a routine without steps one to go back to.
        assertEquals(before, Settings(routine = Routine(items = emptyList()), savedRoutines = before).usingRoutine(shared)!!.savedRoutines)
    }

    @Test
    fun aTextTheRoutineHasAlreadyIsAskedForAgainWithTheStepsAdded() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        val tracker = tracker()
        settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.NamedText, of = text.of)))) }
        assertEquals(emptyList<RoutineStep>(), left(tracker))
        routines.add(shared, again = setOf(text))
        assertEquals(listOf(text, RoutineStep(RoutineKind.LeOuLa), lesson), left(tracker))
    }

    @Test
    fun aTextReadLongAgoIsAskedForAgainOnlyWhenChosen() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        progress.lessons.record(lesson.of!!, LessonScore(8, 8))
        ahead += 3 * DAY
        val tracker = tracker()
        routines.use(shared)
        assertEquals(listOf(RoutineStep(RoutineKind.LeOuLa)), left(tracker))

        routines.use(shared, again = setOf(text, lesson))
        assertEquals(listOf(RoutineStep(RoutineKind.LeOuLa), lesson, text), left(tracker))
        progress.activity.countReading(text.of!!)
        progress.lessons.record(lesson.of!!, LessonScore(8, 8))
        assertEquals(listOf(RoutineStep(RoutineKind.LeOuLa)), left(tracker))
        withTimeout(30_000) { settings.settings.first { s -> s.routine.items.none { it.again } } }
        ahead += DAY
        assertEquals(listOf(RoutineStep(RoutineKind.LeOuLa)), left(tracker))
        assertTrue(tracker.now()!!.status.namedDone)
        // The dates of what was done first stay.
        assertEquals(setOf(text.of), progress.activity.totals.value.readingsDone)
    }

    /** What was done this morning counts for the routine taken this evening, unless it is to be done again. */
    @Test
    fun whatWasDoneTodayCountsUnlessItIsToBeDoneAgain() = runBlocking {
        progress.activity.countReading(text.of!!)
        progress.activity.markReading(text.of!!, true)
        progress.activity.recordGenderRight()
        val tracker = tracker()
        routines.use(shared)
        assertEquals(listOf(lesson), left(tracker))
        assertTrue(tracker.now()!!.status.complete)
        routines.use(shared, again = setOf(text))
        assertEquals(listOf(lesson, text), left(tracker))
        // The same day, though it was opened today already.
        progress.activity.countReading(text.of!!)
        assertEquals(listOf(lesson), left(tracker))
    }

    /** A step that is to be done again after a restart, with the flag still there because it couldn't be saved. */
    @Test
    fun aStepDoneAgainWhileTheAppClosedIsNotedAtTheNextStart() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        ahead += DAY
        routines.use(shared, again = setOf(text))
        progress.activity.countReading(text.of!!)
        progress.flush()
        progress.load()
        assertTrue(settings.current().routine.items.any { it.again })
        tracker()
        withTimeout(30_000) { settings.settings.first { s -> s.routine.items.none { it.again } } }
        Unit
    }

    @Test
    fun aRoutineAlreadyDoneIsNoMomentToCelebrate() = runBlocking(inOrder) {
        val parties = AtomicInteger()
        progress.activity.recordGenderRight()
        val tracker = tracker()
        tracker.completed.onEach { parties.incrementAndGet() }.launchIn(scope)
        withTimeout(30_000) { tracker.today.first { it != null } }
        routines.use(shared)
        // The day is noted before a party, so one would have come by now.
        withTimeout(30_000) { tracker.today.first { it != null && it.today in it.doneDays } }
        assertEquals(0, parties.get())
        assertEquals(setOf(today()), progress.activity.routineDays.value)
    }

    @Test
    fun carryingOnLeavesOutWhatIsDone() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        routines.use(shared)
        routines.carryOn(setOf(text))
        assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.NamedLesson), settings.current().routine.items.map { it.kind })
        assertEquals("Week 3", settings.current().routine.name)
    }

    /**
     * A year in which the learner does every day's routine and keeps changing routines, by a message, by
     * going back, or by adding steps, before or after the day's steps are done. The streak never drops.
     */
    @Test
    fun aYearOfChangingRoutinesNeverBreaksAStreak() = runBlocking {
        val random = Random(12)
        var today = 20_000L
        progress.replacing { progress.activity.replace(BackupActivity()) }
        fun days() = (1..7).filter { random.nextInt(2) == 0 }.toSet().ifEmpty { setOf(3) }
        fun plan(): Routine {
            val kinds = listOf(RoutineKind.LeOuLa, RoutineKind.Expressions, RoutineKind.Mistakes).shuffled(random).take(random.nextInt(1, 4))
            val steps = kinds.map { RoutineItem(it, 1, days = days().takeIf { random.nextInt(3) == 0 }) } + RoutineItem(RoutineKind.NamedText, of = "text-${random.nextInt(5)}")
            return Routine(name = "R${random.nextInt(9)}", days = days(), items = steps)
        }
        var s = Settings(routine = plan())
        var kept = 0
        repeat(365) {
            progress.activity.catchUpRestDays(today, s.routine)
            fun finish() {
                if (s.routine.isRoutineDay(Routine.isoDayOf(today)) && today !in progress.activity.routineDays.value) {
                    progress.activity.recordRoutineDone(today)
                    kept++
                }
            }
            val early = random.nextBoolean()
            if (early) finish()
            if (random.nextInt(4) == 0) {
                s = when (random.nextInt(5)) {
                    // Once there are as many saved ones as there can be, one goes for the next.
                    0 -> plan().let { new -> s.usingRoutine((RoutineCode.read(RoutineCode.write(new)) as SharedRoutine.Read).routine) } ?: s.copy(savedRoutines = s.savedRoutines.drop(5))
                    1 -> s.savedRoutines.randomOrNull(random)?.let(s::usingRoutine) ?: s
                    2 -> s.copy(routine = s.routine.plusSteps(plan()))
                    3 -> s.copy(routine = s.routine.withDays(s.routine.items.random(random).step, days()))
                    else -> s.copy(routine = s.routine.copy(items = s.routine.items.drop(1)).sanitized()).takeIf { it.routine.items.isNotEmpty() } ?: s
                }
                progress.activity.catchUpRestDays(today, s.routine)
            }
            finish()
            val rest = progress.activity.restDays.value
            assertEquals("day $it", kept, routineStreak(progress.activity.routineDays.value, today) { d -> rest.isRest(d, s.routine) })
            today++
        }
        assertTrue(kept > 100)
    }

    /** With 20 saved, whatever leaves room for the one in use can still be used. */
    @Test
    fun aFullListLeavesRoomForWhatNeedsNone() = runBlocking {
        val many = (1..Routine.MAX_SAVED).map { Routine(name = "R$it", items = listOf(RoutineItem(RoutineKind.LeOuLa, it))) }
        val full = Settings(savedRoutines = many)
        assertFalse(full.hasRoomToUse(shared))
        assertTrue(full.hasRoomToUse(many[3]))
        assertTrue(full.copy(routine = many[3]).hasRoomToUse(shared))
        assertTrue(full.copy(routine = Routine(items = emptyList())).hasRoomToUse(shared))
        // One that can't be used leaves today's list as it was.
        settings.update { it.copy(savedRoutines = many) }
        progress.activity.markReading(text.of!!, true)
        val before = progress.activity.daily.value
        assertNull(routines.use(shared, again = setOf(text)))
        assertEquals(before, progress.activity.daily.value)
    }

    /** With 20 saved and one in use, nothing the learner can do makes one of them disappear. */
    @Test
    fun theListOfRoutinesIsFullRatherThanLosingOne() = runBlocking {
        val many = (1..Routine.MAX_SAVED).map { Routine(name = "R$it", items = listOf(RoutineItem(RoutineKind.LeOuLa, it))) }
        many.forEach { assertTrue(routines.save(it)) }
        routines.save(many[4])
        assertEquals(many.reversed(), settings.current().savedRoutines)
        val full = settings.current()
        assertFalse(routines.save(shared))
        assertNull(routines.use(shared))
        assertEquals(full, settings.current())

        // One of them can still be used, as the one in use takes its place.
        routines.use(many[7])
        assertEquals(setOf<String?>(null) + many.map { it.name } - "R8", settings.current().savedRoutines.map { it.name }.toSet())
        assertEquals(Routine.MAX_SAVED, settings.current().savedRoutines.size)

        // All of them are in a backup, in their order.
        val saved = settings.current()
        val exported = settings.export()
        settings.reset()
        settings.import(exported)
        assertEquals(saved.savedRoutines, settings.current().savedRoutines)
        assertEquals(saved.routine, settings.current().routine)

        val undo = routines.delete(many[2])
        assertFalse(settings.current().savedRoutines.any { it.name == "R3" })
        undo()
        undo()
        assertEquals(saved.savedRoutines, settings.current().savedRoutines)
        routines.rename(many[2], "  Evenings ")
        assertEquals(1, settings.current().savedRoutines.count { it.name == "Evenings" })
        assertEquals(Routine.MAX_SAVED, settings.current().savedRoutines.size)
    }

    /** "From Monday" in a message sent on a Friday, for whoever uses it that day, keeps it for later, or opens it late. */
    @Test
    fun aMessageSentBeforeTheWeekendIsForTheWeekAfter() = runBlocking {
        while (Routine.isoDayOf(today()) != 5) ahead += DAY
        val monday = today() + 3
        val sent = Routine(name = "Week 4", items = listOf(RoutineItem(RoutineKind.NamedLesson, of = lesson.of, days = setOf(1), from = monday))).sentOn(today())
        val read = (RoutineCode.read(RoutineCode.write(sent)) as SharedRoutine.Read).routine
        suspend fun from() = settings.current().routine.items.single().from
        val tracker = tracker()

        routines.use(read)
        assertEquals(emptyList<RoutineStep>(), left(tracker))
        assertEquals(monday, from())
        // Kept for later on the Friday and used on the Wednesday, it starts at once.
        settings.update { it.copy(routine = Routine(), savedRoutines = emptyList()) }
        assertTrue(routines.save(read))
        ahead += 5 * DAY
        routines.use(settings.current().savedRoutines.single())
        assertEquals(listOf(lesson), left(tracker))
        // So does the message itself, opened as late as the Sunday.
        settings.update { it.copy(routine = Routine(), savedRoutines = emptyList()) }
        ahead += 4 * DAY
        routines.use(read)
        assertEquals(listOf(lesson), left(tracker))
        // The same message sent again with a new date waits for that one.
        val again = read.copy(items = read.items.map { it.startingOn(1, today()) })
        routines.use(Routine())
        routines.use(again)
        assertEquals(monday + 7, from())
    }

    @Test
    fun aLessonWithADayWaitsInTheRoutineUntilThen() = runBlocking {
        // To a Monday, whatever day the test runs.
        while (Routine.isoDayOf(today()) != 1) ahead += DAY
        val week = Routine(name = "Week 3", items = listOf(RoutineItem(RoutineKind.NamedLesson, of = lesson.of, days = setOf(1)), RoutineItem(RoutineKind.NamedText, of = text.of, days = setOf(4))))
        val tracker = tracker()
        routines.use(week)
        assertEquals(listOf(lesson), left(tracker))
        ahead += 3 * DAY
        assertEquals(listOf(lesson, text), left(tracker))

        // The next Monday, another routine for a moment. Both were asked for already, so neither waits again.
        ahead += 4 * DAY
        routines.use(Routine())
        assertTrue(settings.current().savedRoutines.first().samePlanAs(week))
        routines.use(week)
        assertEquals(listOf(lesson, text), left(tracker))
        // Someone who hasn't used it yet waits for Thursday.
        settings.update { it.copy(routine = Routine(), savedRoutines = emptyList()) }
        routines.use(week)
        assertEquals(listOf(lesson), left(tracker))
        // One that still waited when it was left comes on the day it had, not a week later.
        routines.use(Routine())
        ahead += 7 * DAY
        routines.use(week)
        assertEquals(listOf(lesson, text), left(tracker))
        // A date from a clock that was far ahead is worked out again.
        settings.update { s -> s.copy(routine = Routine(), savedRoutines = listOf(week.copy(items = week.items.map { it.copy(from = today() + 400) }))) }
        routines.use(week)
        assertTrue(settings.current().routine.items.all { it.from!! <= today() + 7 })

        routines.startOn(text, Routine.isoDayOf(today() + 1))
        assertEquals(listOf(lesson), left(tracker))
        routines.startOn(text, null)
        assertEquals(listOf(lesson, text), left(tracker))
    }

    /** A lesson still to be done again when its routine was left is so when the learner comes back to it. */
    @Test
    fun aStepToBeDoneAgainIsStillSoAfterAnotherRoutine() = runBlocking {
        progress.activity.markReading(text.of!!, true)
        ahead += 2 * DAY
        val tracker = tracker()
        routines.use(shared, again = setOf(text))
        routines.use(Routine())
        routines.use(settings.current().savedRoutines.first())
        assertTrue(text in left(tracker))
    }

    @Test
    fun theOtherRoutinesFollowRenamedIdsAndGoThroughABackup() = runBlocking {
        routines.use(shared)
        routines.use(Routine(name = "Next"))
        val ids = IdChanges(readings = IdTable(renamed = mapOf("candide" to "candide-extrait")))
        settings.record { it.withCurrentIds(ids) }
        val exported = settings.export()
        settings.reset()
        assertTrue(settings.current().savedRoutines.isEmpty())
        settings.import(exported)
        val saved = settings.current().savedRoutines.first()
        assertEquals("Week 3", saved.name)
        assertEquals("candide-extrait", saved.items.last().of)
        assertFalse(settings.current().routine.samePlanAs(saved))
        // A backup from before there were any leaves none.
        settings.import(exported - "saved_routines")
        assertTrue(settings.current().savedRoutines.isEmpty())
    }

    private companion object {
        const val DAY = 86_400_000L
    }

    @Test
    fun aNewerVersionTakesThePlaceOfTheRoutineInUse() = runBlocking {
        val other = Routine(name = "Another", items = listOf(RoutineItem(RoutineKind.Mistakes, 1)))
        routines.use(other)
        routines.use(shared)
        val saved = settings.current().savedRoutines
        val before = routines.use(shared.copy(items = shared.items.take(2)), replaces = true)!!
        assertEquals(2, settings.current().routine.items.size)
        assertEquals(saved, settings.current().savedRoutines)
        routines.undo(before)
        assertEquals(shared.items, settings.current().routine.items)
        assertEquals(saved, settings.current().savedRoutines)
    }
}
