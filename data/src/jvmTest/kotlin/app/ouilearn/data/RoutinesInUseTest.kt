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

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.routine.routineStreak
import app.ouilearn.core.routine.status
import app.ouilearn.core.routine.together
import app.ouilearn.data.db.OuiDatabase
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Several routines in use at once: how they are added, paused, saved, and undone, and what they do to the days. */
class RoutinesInUseTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private lateinit var routines: Routines
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val hour = farHour()
    private var ahead = 0L
    private fun now() = nowMillis() + ahead
    private fun today() = StudyDay(hour).dayNumber(now())

    private val lesson = RoutineStep(RoutineKind.NamedLesson, "a1-cafe")
    private val mine = Routine(name = "Mine", items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)), goals = listOf(LongGoal(GoalKind.Lessons, 40)), confetti = false)
    private val french = week("note-1", 3, "French 102", RoutineItem(RoutineKind.LeOuLa, 10), RoutineItem(RoutineKind.NamedLesson, of = lesson.of))
    private val history = week("note-2", 1, "Québec", RoutineItem(RoutineKind.Readings, 1))

    private fun week(course: String, number: Int, name: String, vararg items: RoutineItem) = Routine(name = name, items = items.toList(), course = course, week = number)

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, dayStartHour = hour, routine = mine) }
        progress = testProgress(db) { today() }
        // Both courses hold their weeks as they are here.
        routines = Routines(settings, progress.activity, ::now) { r -> r.course?.let { CourseWeek(r.week!!, items = (if (it == "note-1") french else history).items) } }
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    private fun tracker() = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = ::now)
    private suspend fun names() = settings.current().routinesInUse.map { it.name }

    /** The way back stays on the screen while other pages open, where the routines that go on can be changed. */
    @Test
    fun takingAPauseBackLeavesWhatWasDoneToTheOthersSince() = runBlocking {
        val food = Routine(name = "Food", items = listOf(RoutineItem(RoutineKind.Topic, 10, of = "food")))
        routines.useBeside(food)
        routines.useBeside(history)
        val start = settings.current()
        suspend fun change(name: String, to: (Routine) -> Routine) = routines.change(settings.current().routinesInUse.first { it.name == name }.beside, to)
        val fewer = { r: Routine -> r.withDays(r.items.first().step, setOf(1, 3)) }

        var back = routines.wayBack(routines.pause(1)!!)
        change("Mine", fewer)
        change("Québec") { it.copy(name = "Histoire") }
        back()
        assertEquals(listOf("Mine", "Food", "Histoire"), names())
        assertEquals(setOf(1, 3), settings.current().routinesInUse[0].let { it.daysOf(it.items.first()) })
        assertEquals(emptyList<Routine>(), settings.current().savedRoutines)

        // The first one gives its place to the next when it is paused.
        settings.update { it.copy(routine = start.routine, besideRoutines = start.besideRoutines) }
        back = routines.wayBack(routines.pause(0)!!)
        change("Food", fewer)
        back()
        assertEquals(listOf("Mine", "Food", "Québec"), names())
        assertEquals(setOf(1, 3), settings.current().routinesInUse[1].let { it.daysOf(it.items.first()) })

        // One that has moved meanwhile goes back to its place.
        settings.update { it.copy(routine = start.routine, besideRoutines = start.besideRoutines) }
        back = routines.wayBack(routines.pause(1)!!)
        routines.putFirst(1)
        back()
        assertEquals(start.routinesInUse, settings.current().routinesInUse)
    }

    /** Undo would take a later change to the same routine with it. One to another routine stays, so it does no harm. */
    @Test
    fun aWayBackNoLongerFitsOnceItsOwnRoutineIsChanged() = runBlocking {
        val fewer = { r: Routine -> r.withDays(r.items.first().step, setOf(1, 3)) }
        routines.useBeside(history)
        val step = Routine(items = listOf(RoutineItem(RoutineKind.Topic, 10, of = "food")))
        var back = routines.wayBack(routines.add(step))
        routines.putFirst(1)
        routines.change(null, fewer)
        assertEquals("another one changed, and was put first", true, back.fits.first())
        routines.change(1, fewer)
        assertEquals(false, back.fits.first())

        back = routines.wayBack(routines.pause(1)!!)
        routines.change(null) { it.copy(name = "Histoire") }
        assertEquals("a pause leaves the others as they are", true, back.fits.first())
        back()
        assertEquals(listOf("Histoire", "Mine"), names())
    }

    /** Putting one first swaps the numbers of two, also of two without a name, and what was changed in them goes along. */
    @Test
    fun takingAPauseBackKnowsTheOthersOnceOneWasPutFirst() = runBlocking {
        for (name in listOf("Mine", null)) {
            val one = mine.copy(name = name)
            val other = Routine(name = if (name == null) null else "Food", items = listOf(RoutineItem(RoutineKind.Topic, 10, of = "food")))
            for (changesFirst in listOf(true, false)) {
                settings.update { it.copy(routine = one, besideRoutines = emptyList(), savedRoutines = emptyList()) }
                routines.useBeside(other)
                routines.useBeside(history)
                val back = routines.wayBack(routines.pause(2)!!)
                routines.change(if (changesFirst) null else 1) { r -> r.withDays(r.items.first().step, setOf(1, 3)) }
                routines.putFirst(1)
                back()
                val now = settings.current().routinesInUse
                assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.Topic, RoutineKind.Readings), now.map { it.items.single().kind })
                assertEquals(listOf(changesFirst, !changesFirst, false), now.map { r -> r.daysOf(r.items.single()) == setOf(1, 3) })
            }
        }
    }

    @Test
    fun oneIsAddedPausedAndPutBack() = runBlocking {
        val alone = settings.current()
        routines.useBeside(french)
        val before = routines.useBeside(history)!!
        assertEquals(listOf("Mine", "French 102", "Québec"), names())
        assertEquals(mine.goals, settings.current().routine.goals)
        val more = listOf("Fourth", "Fifth").map { routines.useBeside(Routine(name = it))!! }
        assertNull("Five are the most", routines.useBeside(Routine(name = "Sixth")))
        more.asReversed().forEach { routines.undo(it) }

        routines.undo(before)
        assertEquals(listOf("Mine", "French 102"), names())
        // A course holds its week, so pausing it leaves nothing to save.
        val both = routines.pause(1)!!
        assertEquals(alone, settings.current())
        assertNull("The last one stays", routines.pause(0))
        routines.undo(both)

        // The first one gives its goals and switches to the next, and is saved.
        routines.pause(0)
        val after = settings.current()
        assertEquals(listOf("French 102"), names())
        assertEquals(listOf("note-1" to 3), listOf(after.routine.course to after.routine.week))
        assertEquals(mine.goals to false, after.routine.goals to after.routine.confetti)
        assertEquals(listOf("Mine"), after.savedRoutines.map { it.name })
        // Back again, it goes behind the course and is no longer among the saved ones.
        routines.useBeside(after.savedRoutines.single())
        assertEquals(listOf("French 102", "Mine"), names())
        assertEquals(emptyList<Routine>(), settings.current().savedRoutines)
    }

    @Test
    fun aNewWeekTakesThePlaceOfTheOneBeforeWhereverItsCourseIs() = runBlocking {
        routines.useBeside(history)
        routines.useBeside(french)
        val next = french.copy(week = 4, items = listOf(RoutineItem(RoutineKind.Conjugation, 10)))
        routines.use(next)
        assertEquals(listOf(null, 1, 4), settings.current().routinesInUse.map { it.week })
        // The same course again, from a message or the list, never comes twice.
        routines.useBeside(french)
        assertEquals(listOf(null, 1, 3), settings.current().routinesInUse.map { it.week })
        assertEquals(listOf("Mine", "Québec", "French 102"), names())
    }

    @Test
    fun everyRoutineSurvivesTheStoreAndOlderVersionsKeepThemAsSaved() = runBlocking {
        routines.useBeside(french)
        routines.save(Routine(name = "Later", items = listOf(RoutineItem(RoutineKind.Mistakes, 1))))
        val before = settings.current()
        val exported = settings.export()
        settings.update { it.copy(routine = Routine(), savedRoutines = emptyList(), besideRoutines = emptyList()) }
        settings.import(exported)
        assertEquals(before.routinesInUse to before.savedRoutines, settings.current().let { it.routinesInUse to it.savedRoutines })

        // 2.2.0 skips the number. What it saves again has French 102 as a routine to choose, with nothing lost.
        val older = exported.mapValues { (key, value) -> if (key == "saved_routines") value.replace(",\"beside\":1", "") else value }
        assertTrue(older != exported)
        settings.import(older)
        assertEquals(listOf("Mine"), names())
        assertEquals(listOf("French 102", "Later"), settings.current().savedRoutines.map { it.name })
    }

    @Test
    fun noneIsLostWhenTheListIsFull() = runBlocking {
        val many = (1..Routine.MAX_SAVED).map { Routine(name = "R$it", items = listOf(RoutineItem(RoutineKind.Mistakes, 1))) }
        settings.update { it.copy(savedRoutines = many) }
        assertNull(routines.useBeside(french))
        assertNotNull("One of them moves up", routines.useBeside(many[4]))
        assertNotNull(routines.pause(0))
        assertEquals((many.map { it.name } + "Mine").toSet(), settings.current().let { s -> (s.savedRoutines + s.routinesInUse).mapTo(HashSet()) { it.name } })
        // A damaged backup with too many in use keeps the rest among the saved ones.
        val clean = Settings(besideRoutines = many.take(6).mapIndexed { i, it -> it.copy(beside = i + 1) }).sanitized()
        assertEquals(listOf("R1", "R2", "R3", "R4") to listOf("R5", "R6"), clean.besideRoutines.map { it.name } to clean.savedRoutines.map { it.name })
    }

    @Test
    fun onePracticeCountsForAllAndTheDayWaitsForEach() = runBlocking {
        routines.useBeside(french)
        routines.useBeside(history)
        val tracker = tracker()
        withTimeout(10_000) { tracker.today.first { it != null } }
        repeat(5) { progress.activity.recordGenderRight() }
        assertEquals(listOf(5 to 10, 0 to 1, 0 to 1), tracker.now()!!.status.items.map { it.done to it.item.target })
        repeat(5) { progress.activity.recordGenderRight() }
        assertTrue(!tracker.now()!!.status.complete)
        progress.activity.countReading("a-text")
        withTimeout(10_000) { tracker.today.first { today() in it!!.doneDays } }
        assertEquals(1, tracker.now()!!.streak)
        // One more to do from now on doesn't take the day back.
        routines.pause(2)
        routines.useBeside(history.copy(items = listOf(RoutineItem(RoutineKind.Mistakes, 3))))
        assertTrue(today() in tracker.now()!!.doneDays)
    }

    @Test
    fun aLessonToDoAgainLosesItsMarkInEachOfThem() = runBlocking {
        settings.update { it.copy(routine = mine.copy(items = listOf(RoutineItem(RoutineKind.NamedLesson, of = lesson.of, again = true)))) }
        routines.useBeside(french, setOf(lesson))
        val tracker = tracker()
        withTimeout(10_000) { tracker.today.first { it != null } }
        progress.lessons.mark(lesson.of!!, true)
        progress.activity.recordPassed(lesson.of!!)
        withTimeout(10_000) { settings.settings.first { s -> s.routinesInUse.all { r -> r.items.none { it.again } } } }
        assertEquals(setOf(lesson), tracker.now()!!.done)
    }

    /** Whatever is added, paused, and changed, a day that asked for something was done or not by what was in use then. */
    @Test
    fun aYearOfAddingAndPausingNeverBreaksAStreak() = runBlocking {
        val random = Random(20261230)
        fun plan(n: Int) = Routine(name = "R$n", items = listOf(RoutineItem(RoutineKind.LeOuLa, 1 + random.nextInt(20), days = (1..7).filter { random.nextInt(2) == 0 }.toSet().ifEmpty { setOf(3) })))
        var s = Settings(routine = plan(0))
        val start = today() - 400
        var kept = 0
        for (today in start..start + 365) {
            // It begins as what was in use last night.
            progress.activity.catchUpRestDays(today, s.routinesInUse.map { RoutineInUse(it) })
            when (random.nextInt(6)) {
                0 -> s = s.usingBeside(plan(random.nextInt(50))) ?: s
                1 -> s = s.pausing(random.nextInt(s.routinesInUse.size)) ?: s
                2 -> s.savedRoutines.randomOrNull(random)?.let { s = s.usingBeside(it) ?: s }
            }
            if (s.routinesInUse.any { it.isRoutineDay(Routine.isoDayOf(today)) }) {
                progress.activity.recordRoutineDone(today)
                kept++
            }
            val rest = progress.activity.restDays.value
            val streak = routineStreak(progress.activity.routineDays.value, today) { it in rest.days || it > rest.checked && s.routinesInUse.none { r -> r.isRoutineDay(Routine.isoDayOf(it)) } }
            assertEquals("day ${today - start}", kept, streak)
            assertTrue(s.savedRoutines.size + s.besideRoutines.size <= Routine.MAX_SAVED)
        }
    }

    @Test
    fun aWeekOffOfOneCourseIsNoRestWhileAnotherGoesOn() = runBlocking {
        val day = today()
        val off = WeeksOff(mapOf(day - 10..day - 1 to 3))
        val free = RoutineInUse(french, off)
        progress.activity.recordRoutineDone(day - 9)
        progress.activity.catchUpRestDays(day, listOf(RoutineInUse(mine), free))
        assertEquals(emptySet<Long>(), progress.activity.restDays.value.days)
        progress.activity.load()
        db.progress().restDays().let { assertEquals(emptyList<Long>(), it) }
    }

    @Test
    fun aCourseInWeeksKeepsItsWeeksOffBesideAnother() = runBlocking {
        val day = today()
        val course = Course("French 102", listOf(CourseWeek(3, day - 7, items = french.items), CourseWeek(4, day), CourseWeek(5, day + 7, items = french.items)))
        val notes = Notes(db, Saver.Once) { IdChanges() }
        val id = Courses(notes, OwnTexts(notes, settings), ContentRepository(SourceAssets()), settings, ::now).keep(course).id
        routines.useBeside(french.copy(course = id))
        val standing = tracker().now()!!
        assertEquals(listOf(false, true), standing.inUse.map { it.isOff(day) })
        assertTrue(!standing.isWeekOff())
        assertEquals(listOf(5), standing.status.items.map { it.item.target })
        // Without the learner's own beside it, the day is one of rest.
        routines.pause(0)
        assertTrue(tracker().now()!!.isWeekOff())
    }

    @Test
    fun anotherIsPutFirst() = runBlocking {
        routines.useBeside(french)
        routines.useBeside(history)
        routines.putFirst(2)
        val after = settings.current()
        assertEquals(listOf("Québec", "Mine", "French 102"), names())
        assertEquals(mine.goals to false, after.routine.goals to after.routine.confetti)
        assertEquals("each keeps a number of its own", 2, after.besideRoutines.mapNotNullTo(HashSet()) { it.beside }.size)
        assertEquals(emptyList<Routine>(), after.savedRoutines)
        routines.putFirst(0)
        assertEquals(after, settings.current())
    }

    @Test
    fun aRoutineGoesBesideStepsAndNotBesideFlashcards() = runBlocking {
        assertTrue(settings.current().goesBeside(french))
        assertTrue("turned off", !settings.current().copy(routine = mine.copy(enabled = false)).goesBeside(french))
        assertTrue(!settings.current().copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews)))).goesBeside(french))
        routines.useBeside(french)
        assertTrue("another week takes the place of the one in use", !settings.current().goesBeside(french.copy(week = 4)))
        assertEquals("French 102", settings.current().replacedBy(french.copy(week = 4)).name)
    }

    /** The one with the lesson rests today, so its steps aren't on the list, but the lesson is done all the same. */
    @Test
    fun aLessonDoneAgainOnARestDayOfItsRoutineIsDone() = runBlocking {
        val tomorrow = Routine.isoDayOf(today() + 1)
        routines.useBeside(Routine(name = "Rests", items = listOf(RoutineItem(RoutineKind.Mistakes, 1, days = setOf(tomorrow)), RoutineItem(RoutineKind.NamedLesson, of = lesson.of))), setOf(lesson))
        progress.lessons.mark(lesson.of!!, true)
        val tracker = tracker()
        withTimeout(10_000) { tracker.today.first { it != null } }
        assertEquals(listOf(RoutineKind.LeOuLa), tracker.now()!!.status.items.map { it.item.kind })
        progress.activity.recordPassed(lesson.of!!)
        withTimeout(10_000) { settings.settings.first { s -> s.routinesInUse.all { r -> r.items.none { it.again } } } }
        Unit
    }

    @Test
    fun aWeekOffLeavesTheLessonOfAnother() = runBlocking {
        val day = today()
        val off = RoutineInUse(french.copy(items = listOf(RoutineItem(RoutineKind.LeOuLa, 10))), WeeksOff(mapOf(day..day + 6 to 3)))
        val named = Routine(items = listOf(RoutineItem(RoutineKind.NamedLesson, of = lesson.of)))
        fun standing(other: Routine, done: Set<RoutineStep> = emptySet()) = listOf(RoutineInUse(other), off).let { all ->
            RoutineToday(together(all.map { it.routine }), all.status(emptyMap(), Routine.isoDayOf(day), done, day), day, Routine.isoDayOf(day), emptySet(), 0, 0, 25, done, inUse = all)
        }
        assertTrue(!standing(named).isWeekOff())
        assertTrue("nothing is left", standing(named, setOf(lesson)).isWeekOff())
        assertTrue("without steps", standing(Routine(items = emptyList())).isWeekOff())
    }

    @Test
    fun oddNumbersLoseNoRoutine() {
        fun used(name: String, number: Int, course: String? = null) = Routine(name = name, items = mine.items, course = course, week = course?.let { 1 }, beside = number)
        fun read(vararg used: Routine) = Settings(routine = french, besideRoutines = used.toList()).sanitized().also { assertEquals(it, it.sanitized()) }
            .let { s -> s.besideRoutines.map { it.name } to s.savedRoutines.map { it.name } }
        assertEquals("one number twice", listOf("a", "c") to listOf("b"), read(used("a", 1), used("b", 1), used("c", 2)))
        assertEquals("no number", listOf("b") to listOf("a"), read(used("a", 0), used("b", 9)))
        assertEquals("one course twice", listOf("b") to listOf("a", "c"), read(used("a", 1, "note-1"), used("b", 2, "note-2"), used("c", 3, "note-2")))
    }

    /** Every routine is where a plain list of names has it, whatever is done in whatever order. */
    @Test
    fun noneIsLostInAnyOrderOfChanges() = runBlocking {
        for (seed in 1..15) {
            val random = Random(seed)
            var made = 0
            fun name() = "R${made++}"
            fun plan() = Routine(name = name(), items = listOf(RoutineItem(RoutineKind.LeOuLa, 1 + random.nextInt(40)), RoutineItem(RoutineKind.NamedLesson, of = lesson.of)))
            settings.update { s -> s.copy(routine = s.routine.using(plan()), besideRoutines = emptyList(), savedRoutines = emptyList()) }
            var used = names()
            var saved = emptyList<String?>()
            var undo: Triple<Settings, List<String?>, List<String?>>? = null
            repeat(100) { step ->
                val was = settings.current()
                val at = random.nextInt(Routine.MAX_IN_USE)
                val new = was.savedRoutines.randomOrNull(random)?.takeIf { random.nextBoolean() } ?: plan()
                val others = saved - new.name
                val before = Triple(was, used, saved)
                fun check(happens: Boolean, now: Settings?, change: () -> Unit) {
                    assertEquals("$seed, $step", happens, now != null)
                    if (happens) {
                        undo = before
                        change()
                    }
                }
                when (random.nextInt(8)) {
                    0, 1 -> check(used.size < Routine.MAX_IN_USE && others.size + used.size <= Routine.MAX_SAVED, routines.useBeside(new)) { used = used + new.name; saved = others }
                    2 -> check(at < used.size && others.size + used.size <= Routine.MAX_SAVED, routines.use(new, at = at)) {
                        saved = listOf(used[at]) + others
                        used = used.mapIndexed { i, it -> if (i == at) new.name else it }
                    }
                    3 -> check(used.size > 1 && at < used.size, routines.pause(at)) { saved = listOf(used[at]) + saved; used = used - used[at] }
                    4 -> routines.putFirst(at).also { if (at < used.size) used = listOf(used[at]) + (used - used[at]) }
                    5 -> undo?.let { (settings, u, s) -> routines.undo(settings); used = u; saved = s; undo = null }
                    6 -> was.routinesInUse.getOrNull(at)?.let { one -> name().let { called -> routines.change(one.beside) { it.copy(name = called) }; used = used.map { if (it == one.name) called else it } } }
                    7 -> settings.export().let { backup -> settings.update { it.copy(routine = Routine(), besideRoutines = emptyList(), savedRoutines = emptyList()) }; settings.import(backup) }
                }
                val now = settings.current()
                assertEquals("$seed, $step", used to saved, now.routinesInUse.map { it.name } to now.savedRoutines.map { it.name })
                assertEquals(mine.goals to false, now.routine.goals to now.routine.confetti)
                assertEquals(now.besideRoutines.size, now.besideRoutines.mapNotNullTo(HashSet()) { it.beside }.size)
            }
        }
    }
}
