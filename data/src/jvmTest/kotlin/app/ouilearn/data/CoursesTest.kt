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

import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineProblem
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.adding
import app.ouilearn.core.routine.moving
import app.ouilearn.core.routine.removing
import app.ouilearn.core.routine.routineStreak
import app.ouilearn.core.routine.startingOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A routine in weeks must cost the learner no more than any other: no streak, no routine of their own, no step done. */
class CoursesTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private val notes = Notes(db, Saver.Once) { IdChanges() }
    private val texts = OwnTexts(notes, settings)

    /** Monday, in the first of the weeks below. */
    private val monday = 20_465L
    private var today = monday
    private fun now() = (today * 24 + 12) * 3_600_000L
    private val courses = Courses(notes, texts, ContentRepository(SourceAssets()), settings, ::now)
    private val progress by lazy { testProgress(db) { today } }
    private val activity get() = progress.activity
    private val routines by lazy { Routines(settings, activity, ::now, courses::weekOf) }

    private val weekdays = setOf(1, 2, 3, 4, 5)
    private val gender = RoutineItem(RoutineKind.LeOuLa, 10, days = weekdays)
    private val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe", days = setOf(3))
    private val sent = Course(
        "French 102",
        listOf(
            CourseWeek(1, monday, "Food", listOf(gender, lesson)),
            CourseWeek(2, monday + 7, null, listOf(gender.copy(target = 20), RoutineItem(RoutineKind.Mistakes, 1, days = setOf(6)))),
            CourseWeek(3, monday + 14, "A week off"),
            CourseWeek(4, monday + 21, "Past", listOf(RoutineItem(RoutineKind.Conjugation, 15, "PasseCompose", days = Routine.ALL_DAYS))),
        ),
    )
    private val mine = Routine(name = "Moi", items = listOf(RoutineItem(RoutineKind.Reviews), RoutineItem(RoutineKind.Situations)))

    @Before
    fun setUp() = runBlocking { settings.update { it.copy(onboarded = true, dayStartHour = 4, routine = mine) } }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private suspend fun use(id: String, number: Int) = courses.get(id)!!.let { routines.use(it.week(number)!!.toUse(it.name, id)) }
    private suspend fun routine() = settings.current().routine
    private suspend fun saved() = settings.current().savedRoutines

    @Test
    fun aCourseIsKeptAsItWasAndIsNoNoteOrText() = runBlocking {
        val note = notes.add("Cours", "le subjonctif")
        val id = courses.keep(sent).id
        assertEquals(sent, courses.get(id))
        assertEquals(listOf(KeptCourse(id, sent)), courses.all())
        assertEquals(listOf(note), notes.observeFree().first().map { it.id })
        assertTrue(texts.all().isEmpty())
        // My notes in 2.0.0-beta.1 shows it like this.
        val row = db.readNotes(setOf(id)).free.single()
        assertEquals("Course" to "French 102", row.kind to row.title)
        assertTrue(row.text, "\nweek 1 | 2026-01-12 | Food\nMon Tue Wed Thu Fri | le or la | 10\nfrom Wed | lesson | a1-cafe" in "\n${row.text}")
    }

    @Test
    fun aNewWeekTakesThePlaceOfTheLastOne() = runBlocking {
        val id = courses.keep(sent).id
        for (week in listOf(1, 2, 4, 1, 2)) {
            assertNotNull(use(id, week))
            assertEquals(id to week, routine().let { it.course to it.week })
            assertEquals("only the learner's own routine is kept", listOf("Moi"), saved().map { it.name })
        }
        // The learner's own comes back whole, and the week stays in the course.
        routines.use(saved().single())
        assertEquals(mine.items to null, routine().let { it.items to it.course })
        assertTrue(saved().isEmpty())
    }

    @Test
    fun aWeekTheLearnerChangedIsKeptOnce() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        settings.update { it.copy(routine = it.routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.Expressions))))) }
        val before = use(id, 2)!!
        assertEquals(listOf(1, null), saved().map { it.week })
        assertTrue(saved().first().items.any { it.kind == RoutineKind.Expressions })
        settings.update { it.copy(routine = it.routine.withDays(RoutineStep(RoutineKind.Mistakes), setOf(7))) }
        use(id, 4)
        assertEquals("the last one the learner changed", listOf(2, null), saved().map { it.week })
        routines.undo(before)
        assertEquals(1 to listOf<Int?>(null), routine().week to saved().map { it.week })
        // Without its course it is a routine like any other.
        use(id, 4)
        courses.delete(id)
        routines.use(mine.copy(name = "Autre"))
        assertEquals(listOf<Int?>(4, 1, null), saved().map { it.week })
    }

    /** Someone with as many saved routines as there can be goes from week to week all the same. */
    @Test
    fun aCourseWorksWhereNothingMoreCanBeSaved() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        val full = (1..Routine.MAX_SAVED).map { mine.copy(name = "R$it") }
        settings.update { it.copy(savedRoutines = full) }
        assertNotNull(use(id, 2))
        assertEquals(2 to full.size, routine().week to saved().size)
        settings.update { it.copy(routine = it.routine.withDays(RoutineStep(RoutineKind.Mistakes), setOf(7))) }
        assertNull("the learner's change would be lost", use(id, 4))
        assertEquals(2, routine().week)
    }

    /** What was done today counts in the next week too, and so do the days in a row. */
    @Test
    fun aNewWeekKeepsWhatWasDone() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        suspend fun streak(): Int {
            val now = routine()
            return routineStreak(activity.routineDays.value, today) { activity.restDays.value.isRest(it, now) }
        }
        for (day in monday..monday + 6) {
            today = day
            activity.catchUpRestDays(day, routine())
            if (routine().isRoutineDay(Routine.isoDayOf(day))) activity.recordRoutineDone(day)
        }
        assertEquals(5, streak())
        // Week 2 asks for something on Saturdays, but this Saturday was a rest day when it came.
        today = monday + 7
        activity.catchUpRestDays(today, routine())
        use(id, 2)
        assertEquals(5, streak())
        activity.recordRoutineDone(today)
        assertEquals(6, streak())
        use(id, 4)
        use(id, 1)
        assertEquals("changing back and forth costs nothing", 6, streak())
    }

    @Test
    fun aChangedWeekGoesIntoTheRoutineInUse() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        assertEquals("the date of the week and its day", monday + 2, routine().items.last().from)
        val conjugation = RoutineItem(RoutineKind.Conjugation, 10, "Present", days = setOf(1))
        courses.change(id, 1) { week -> week.copy(items = week.items.map { if (it.kind == RoutineKind.LeOuLa) it.copy(target = 15) else it } + conjugation) }
        assertEquals(listOf(15, 1, 10), routine().items.map { it.target })
        assertEquals("no other step moved", monday + 2, routine().items[1].from)
        assertEquals(3, courses.get(id)!!.week(1)!!.items.size)
        assertEquals("the other weeks", sent.weeks.drop(1), courses.get(id)!!.weeks.drop(1))
        assertTrue(routines.isHeld(routine()))

        // A lesson that is done and taken out stays out. One added to the week comes in.
        routines.carryOn(setOf(lesson.step))
        assertTrue(routines.isHeld(routine()))
        val text = RoutineItem(RoutineKind.NamedText, of = "candide")
        courses.change(id, 1) { it.copy(items = it.items + text) }
        assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.Conjugation, RoutineKind.NamedText), routine().items.map { it.kind })

        // The learner's own changes win, and another week leaves the routine alone.
        routines.add(RoutineItem(RoutineKind.Expressions))
        val own = routine()
        courses.change(id, 1) { it.copy(items = it.items.drop(1)) }
        courses.change(id, 2) { it.copy(items = it.items.drop(1)) }
        assertEquals(own, routine())
        assertFalse(routines.isHeld(own))
        // A week off leaves the learner with what they had.
        use(id, 4)
        courses.change(id, 4) { it.copy(items = emptyList()) }
        assertEquals(1, routine().items.size)
    }

    /** The class corrects another step of the week, and a student who has redone the lesson isn't sent back to it. */
    @Test
    fun aLessonDoneOnceMoreIsNotAskedForAgainByACorrectedWeek() = runBlocking {
        val redo = lesson.copy(again = true)
        val asked = sent.with(sent.week(1)!!.copy(items = listOf(gender, redo)))
        val id = courses.keep(asked).id
        suspend fun again() = routine().items.single { it.kind == RoutineKind.NamedLesson }.again
        routines.useWeek(asked.week(1)!!.toUse(asked.name, id), beside = false)
        assertTrue(again())
        settings.update { s -> s.copy(routine = s.routine.copy(items = s.routine.items.map { it.copy(again = false) })) }
        for (items in listOf(listOf(gender.copy(target = 15), redo), listOf(gender, redo.copy(days = setOf(4))))) {
            val corrected = asked.with(asked.week(1)!!.copy(items = items))
            courses.replace(id, corrected)
            assertFalse(again())
            routines.useWeek(corrected.week(1)!!.toUse(corrected.name, id), beside = false)
            assertFalse(again())
        }
        // Only now does the teacher ask for it once more, or the course is taught again.
        courses.replace(id, sent)
        courses.replace(id, asked)
        assertTrue(again())
        settings.update { s -> s.copy(routine = s.routine.copy(items = s.routine.items.map { it.copy(again = false) })) }
        courses.replace(id, asked.startingOn(monday + 364))
        assertTrue(again())
    }

    /** Undo after a corrected week arrived brings back neither a step the student had taken out nor a lesson they had redone. */
    @Test
    fun undoOfACorrectedWeekLeavesTheRoutineAsItWas() = runBlocking {
        val asked = sent.with(sent.week(1)!!.copy(items = listOf(gender, lesson.copy(again = true))))
        val id = courses.keep(asked).id
        use(id, 1)
        for (change in listOf<(Routine) -> Routine>({ r -> r.copy(items = r.items.map { it.copy(again = false) }) }, { r -> r.copy(items = r.items.drop(1)) })) {
            settings.update { it.copy(routine = change(it.routine)) }
            val before = settings.current().routinesInUse
            val kept = courses.keep(asked.with(asked.week(1)!!.copy(items = listOf(RoutineItem(RoutineKind.Expressions, 5, days = weekdays)))), onto = id)
            assertEquals(listOf(RoutineKind.Expressions), routine().items.map { it.kind })
            kept.undo()
            assertEquals(asked, courses.get(id))
            assertEquals(before, settings.current().routinesInUse)
        }
    }

    /** A step that was too much for the learner doesn't come back because another of the week changed. */
    @Test
    fun aStepTheLearnerTookOutStaysOut() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        settings.update { it.copy(routine = it.routine.copy(items = it.routine.items.filterNot { item -> item.kind == RoutineKind.LeOuLa })) }
        val conjugation = RoutineItem(RoutineKind.Conjugation, 10, "Present", days = setOf(1))
        courses.change(id, 1) { it.copy(items = it.items + conjugation) }
        assertEquals(listOf(RoutineKind.NamedLesson, RoutineKind.Conjugation), routine().items.map { it.kind })
        assertEquals(3, courses.get(id)!!.week(1)!!.items.size)
    }

    /** Whoever gives a changed week a name of its own wants to keep it. */
    @Test
    fun aChangedWeekWithItsOwnNameStays() = runBlocking {
        val id = courses.keep(sent).id
        val change: (Settings) -> Settings = { it.copy(routine = it.routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.Expressions))))) }
        use(id, 1)
        settings.update(change)
        use(id, 2)
        routines.rename(saved().first(), "Ma semaine")
        assertEquals(listOf("Ma semaine", "Moi"), saved().map { it.name })
        settings.update(change)
        use(id, 4)
        assertEquals(listOf("French 102", "Ma semaine", "Moi"), saved().map { it.name })
    }

    @Test
    fun aRoutineThatChangedIsPutInThePlaceOfTheOneItWas() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        val later = sent.updatedBy(Course(sent.name, listOf(CourseWeek(1, monday, "Food", listOf(gender.copy(target = 30), lesson)))))
        val kept = courses.keep(later, onto = id)
        assertEquals(id, kept.id)
        assertEquals(30 to later, routine().items.first().target to courses.all().single().course)
        kept.undo()
        assertEquals(10 to sent, routine().items.first().target to courses.all().single().course)
        // One that isn't there any more becomes a new one.
        val back = courses.delete(id)
        assertTrue(courses.all().isEmpty())
        val other = courses.keep(later, onto = id)
        assertEquals(listOf(other.id), courses.all().map { it.id })
        back()
        assertEquals(sent, courses.get(id))
        courses.rename(id, " Winter ")
        assertEquals("Winter", courses.get(id)!!.name)
        assertEquals("Winter", routine().name)
        // Up to 2.3.1 a week in use could be given a name of its own.
        settings.update { it.copy(routine = it.routine.copy(name = "Mondays")) }
        courses.rename(id, "Spring")
        assertEquals("Spring", courses.get(id)!!.name)
        assertEquals("Spring", routine().name)
    }

    @Test
    fun textsComeAndGoWithTheirCourse() = runBlocking {
        val poem = OwnText("Un poème", listOf(OwnParagraph("Un vers")))
        val song = OwnText("Une chanson", listOf(OwnParagraph("La la la")))
        val here = texts.add(poem)
        val lines = "OuiLearn-routine:2:\ncourse | Textes\nweek 1\nfrom Tue | my text | Un poème\nfrom Wed | my text | Une chanson\nweek 2\nfrom Mon | my text | Une chanson\nfrom Tue | my text | Perdu\n:end"
        // A text with a wrong line may have lost more, so it doesn't count.
        val broken = courses.arriving("$lines\n\n" + OwnTextForm.write(song).replace("fr |", "level | B3\nfr |"))!!
        assertEquals(listOf("Une chanson", "Une chanson", "Perdu").map { RoutineProblem.NoSuchOwnText(it) }, broken.read.errors.map { it.problem })
        val arriving = courses.arriving("$lines\n\n${OwnTextForm.write(song)}\n\n${OwnTextForm.write(OwnText("Autre", song.paragraphs))}")!!
        assertEquals(listOf(RoutineProblem.NoSuchOwnText("Perdu")), arriving.read.errors.map { it.problem })
        assertEquals("only the one that a step asks for and that isn't here", listOf(song), arriving.texts.values.toList())
        val step = arriving.read.course!!.weeks[1].items.single().step
        assertEquals("Une chanson", arriving.names.titleOf(step))

        val kept = courses.keep(arriving.read.course!!, arriving.texts)
        val new = texts.all().first().id
        assertEquals(listOf(here, new, new), courses.get(kept.id)!!.weeks.flatMap { week -> week.items.map { it.of } })
        assertTrue("a second time nothing is new", courses.arriving("$lines\n\n${OwnTextForm.write(song)}")!!.texts.isEmpty())

        use(kept.id, 1)
        val back = texts.delete(new)
        assertEquals(listOf(listOf(here), emptyList()), courses.get(kept.id)!!.weeks.map { week -> week.items.map { it.of } })
        assertEquals(listOf(here), routine().items.map { it.of })
        back()
        assertEquals(kept.course, courses.get(kept.id))
        assertEquals(listOf(here, new), routine().items.map { it.of })
        kept.undo()
        assertEquals(listOf(here), texts.all().map { it.id })
        assertNull(courses.arriving("Bonjour"))
        assertNull(CourseForm.only("OuiLearn-routine:1:AAAA"))
    }

    @Test
    fun aMessageLeavesOutTheStepsOfADeletedText() = runBlocking {
        val poem = OwnText("Un poème", listOf(OwnParagraph("Un vers")))
        val steps = listOf(texts.add(poem), "note-gone").map { RoutineItem(RoutineKind.NamedText, of = it) }
        val (lines, sent) = courses.message(Course("Textes", listOf(CourseWeek(1, items = steps))))
        assertEquals("OuiLearn-routine:2:\ncourse | Textes\nweek 1\nevery day | my text | Un poème\n:end", lines)
        assertEquals(listOf(poem), sent)
    }

    /** Two of the learner's texts can have one title, and a message names a text by it. */
    @Test
    fun textsWithOneTitleStayApartInAMessage() = runBlocking {
        val first = OwnText("Un poème", listOf(OwnParagraph("Un vers")))
        val second = OwnText("Un poème", listOf(OwnParagraph("Un autre vers")))
        val steps = listOf(texts.add(first), texts.add(second)).map { RoutineItem(RoutineKind.NamedText, of = it) }
        val course = Course("Textes", listOf(CourseWeek(1, items = steps)))
        val (lines, sent) = courses.message(course)
        assertEquals(listOf(first, second.copy(title = "Un poème (2)")), sent)
        val message = lines + sent.joinToString("") { "\n\n" + OwnTextForm.write(it) }
        assertEquals("the texts that are here", course, courses.arriving(message)!!.read.course)
        texts.all().forEach { texts.delete(it.id) }
        val arriving = courses.arriving(message)!!
        assertTrue(arriving.read.errors.isEmpty())
        assertEquals(sent, arriving.read.course!!.weeks.single().items.map { arriving.texts[it.of] })
    }

    /** The learner goes on with the week they use, whatever its number becomes, and with every step of it. */
    @Test
    fun theWeekInUseStaysInUseWhenOthersMove() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        settings.update { it.copy(routine = it.routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.Expressions))))) }
        use(id, 2)
        activity.recordRoutineDone(today)
        val before = settings.current()
        fun numbers(s: Settings) = s.routine.week to s.savedRoutines.map { it.week }
        assertEquals(2 to listOf(1, null), numbers(before))

        val added = courses.rearrange(id) { it.adding(1) }!!
        assertEquals("past the week off", 4 to listOf(1, null), numbers(settings.current()))
        assertEquals(before.routine, routine().copy(week = 2))
        assertTrue("still the week as it is in the course", routines.isHeld(routine()))
        assertEquals(1, routineStreak(activity.routineDays.value, today) { false })
        added.undo()
        assertEquals(before to sent, settings.current() to courses.get(id))

        val moved = courses.rearrange(id) { it.moving(1, 1) }!!
        assertEquals(1 to listOf(2, null), numbers(settings.current()))
        moved.undo()
        assertEquals(before to sent, settings.current() to courses.get(id))
        assertNull(courses.rearrange(id) { it.moving(1, -1) })
        assertNull(courses.rearrange("note-gone") { it.adding(1) })

        // A week that is only saved can go too. It stays as a routine of its own.
        val removed = courses.rearrange(id) { it.removing(1, today) }!!
        assertEquals(1 to listOf(null, null), numbers(settings.current()))
        assertEquals(listOf(null, null), saved().map { it.course })
        removed.undo()
        assertEquals(before to sent, settings.current() to courses.get(id))
    }

    @Test
    fun theWeekInUseStaysAsARoutineWhenItIsRemoved() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        val before = routine()
        val removed = courses.rearrange(id) { it.removing(1, today) }!!
        assertEquals(before.copy(course = null, week = null), routine())
        assertEquals(sent.week(2)!!.copy(number = 1, start = monday), courses.get(id)!!.week(1))
        removed.undo()
        assertEquals(before to sent, routine() to courses.get(id))

        // Whatever the learner uses by then stays in use.
        val again = courses.rearrange(id) { it.removing(1, today) }!!
        routines.use(mine)
        again.undo()
        assertEquals(mine.items to null, routine().let { it.items to it.course })
        assertEquals(sent, courses.get(id))
        // And the week before it was removed is in the course once more, not beside it.
        assertEquals(emptyList<Routine>(), saved().filter { it.course == null && it.samePlanAs(before) })
    }

    /** Someone who opens the routine again after a week was taken out has every step they changed since. */
    @Test
    fun undoKeepsWhatWasChangedSince() = runBlocking {
        val id = courses.keep(sent).id
        val removed = courses.rearrange(id) { it.removing(1, today) }!!
        courses.change(id, 1) { it.copy(items = it.items.take(1)) }
        removed.undo()
        assertEquals(sent.with(sent.week(2)!!.let { it.copy(items = it.items.take(1)) }), courses.get(id))
        val added = courses.rearrange(id) { it.adding(4) }!!
        courses.delete(id)
        added.undo()
        assertNull(courses.get(id))
    }

    @Test
    fun withoutDatesALaterMessageFindsTheWeekInUse() = runBlocking {
        val plain = sent.copy(weeks = sent.weeks.map { it.copy(start = null) })
        val id = courses.keep(plain).id
        use(id, 2)
        val before = routine()
        val later = plain.adding(1)!!.course
        val kept = courses.keep(plain.updatedBy(later), onto = id)
        assertEquals(before.copy(week = 3), routine())
        kept.undo()
        assertEquals(before to plain, routine() to courses.get(id))
        // With dates it is the week of the calendar.
        val dated = courses.keep(sent).id
        use(dated, 2)
        courses.keep(sent.updatedBy(sent.adding(1)!!.course), onto = dated)
        assertEquals(2, routine().week)
    }

    /** The lessons and texts wait for their new days, and one that is done stays done. */
    @Test
    fun aNewStartTakesTheWeekInUseAlong() = runBlocking {
        val id = courses.keep(sent.with(sent.week(1)!!.let { it.copy(items = it.items + RoutineItem(RoutineKind.NamedText, of = "candide", days = setOf(4))) })).id
        val kept = courses.get(id)!!
        use(id, 1)
        routines.carryOn(setOf(RoutineStep(RoutineKind.NamedText, "candide")))
        val before = routine()
        assertNull("the day it starts on already", courses.start(id, monday))
        val undo = courses.start(id, monday + 14)!!
        assertEquals(listOf(14L, 21L, 28L, 35L), courses.get(id)!!.weeks.map { it.start!! - monday })
        assertEquals(id to 1, routine().let { it.course to it.week })
        assertEquals(listOf(RoutineKind.LeOuLa to null, RoutineKind.NamedLesson to monday + 16), routine().items.map { it.kind to it.from })
        assertTrue(routines.isHeld(routine()))
        undo()
        assertEquals(before to kept, routine() to courses.get(id))

        val none = courses.start(id, null)!!
        assertEquals(listOf<Long?>(null), courses.get(id)!!.weeks.map { it.start }.distinct())
        courses.change(id, 2) { it.copy(items = it.items.take(1)) }
        none()
        assertEquals("a step that was changed since", kept.weeks.map { it.start } to 1, courses.get(id)!!.let { course -> course.weeks.map { it.start } to course.week(2)!!.items.size })
        // What the learner made their own stays as it is.
        settings.update { it.copy(routine = it.routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.Expressions))))) }
        val own = routine()
        courses.start(id, monday + 7)
        assertEquals(own, routine())
        assertNull(courses.start("note-gone", monday))
    }

    /** Whoever uses the first week long before it starts has its lessons wait for their day all the same. */
    @Test
    fun aWeekUsedEarlyWaitsForItsLessons() = runBlocking {
        today = monday - 30
        val id = courses.keep(sent).id
        use(id, 1)
        assertEquals(listOf(null, monday + 2), routine().items.map { it.from })
        fun steps(day: Long) = runBlocking { routine() }.status(emptyMap(), Routine.isoDayOf(day), day = day).items.map { it.item.kind }
        assertEquals(listOf(RoutineKind.LeOuLa), steps(monday - 28))
        assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.NamedLesson), steps(monday + 2))
        // Left for another and used again, it still waits.
        use(id, 2)
        use(id, 1)
        assertEquals(monday + 2, routine().items.last().from)
        // A date that far off in a routine without weeks comes from a clock that was wrong.
        assertFalse(routine().items.last().waits(monday - 30))
    }

    /** A week used before it starts goes on waiting for its days when another is put in or taken out before it. */
    @Test
    fun aWeekUsedEarlyKeepsWaitingWhenItsDateMoves() = runBlocking {
        val late = sent.with(sent.week(2)!!.let { it.copy(items = it.items + lesson) })
        val id = courses.keep(late).id
        use(id, 2)
        fun from() = runBlocking { routine() }.items.last().from
        assertEquals(monday + 9, from())
        val before = settings.current()
        val added = courses.rearrange(id) { it.adding(1) }!!
        assertEquals("past the week off", 4 to monday + 23, routine().week to from())
        assertTrue(routines.isHeld(routine()))
        added.undo()
        assertEquals(before to late, settings.current() to courses.get(id))
        courses.rearrange(id) { it.removing(1, today) }
        assertEquals(1 to monday + 2, routine().week to from())
    }

    /** A holiday has no week to use, so nobody was asked whether to use the routine. The next week offers it. */
    @Test
    fun aRoutineKeptInAWeekOffIsOfferedOnceItGoesOn() = runBlocking {
        today = monday + 15
        val id = courses.keep(sent).id
        assertEquals(id, courses.all().startsNow(settings.current(), monday + 21)?.id)
        today = monday + 21
        use(id, 4)
        courses.answerStart(id)
        routines.use(mine)
        assertNull("used and left", courses.all().startsNow(settings.current(), today))
    }

    /** Kept before the term and forgotten: Today offers it when it starts, until the learner answers, and again for another start. */
    @Test
    fun aRoutineKeptForLaterIsOfferedWhenItStarts() = runBlocking {
        assertNull("kept once it had started", courses.keep(sent).let { kept -> courses.all().startsNow(settings.current(), monday).also { kept.undo() } })
        today = monday - 30
        val id = courses.keep(sent).id
        today = monday
        suspend fun offered(day: Long) = courses.all().startsNow(settings.current(), day)?.id
        assertEquals(listOf(null, id, id, null), listOf(monday - 1, monday, monday + 27, monday + 28).map { offered(it) })
        val undo = courses.answerStart(id)!!
        assertNull(offered(monday))
        undo()
        assertEquals(id, offered(monday))
        use(id, 1)
        assertNull("in use", offered(monday))
        routines.use(mine)
        courses.answerStart(id)
        assertNull(offered(monday))
        courses.start(id, monday + 364)
        assertNull(offered(monday))
        assertEquals("the next year", id, offered(monday + 364))
        use(id, 1)
        courses.start(id, monday + 371)
        routines.use(mine)
        assertNull("moved while it was in use", offered(monday + 371))
        courses.start(id, monday, ofClass = true)!!()
        assertEquals(false, courses.get(id)!!.ofClass)
        courses.start(id, null)
        assertNull(courses.answerStart(id))
        assertNull(offered(monday))
    }

    /** Someone who has the routine pastes it with a new start, or without dates. */
    @Test
    fun aMessageWithANewStartReplacesTheDates() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 1)
        for (day in listOf(monday + 7, null)) {
            val message = courses.message(sent.startingOn(day), whole = true).first
            val read = courses.arriving(message)!!.read
            assertTrue(read.whole && read.errors.isEmpty())
            courses.keep(courses.get(id)!!.replacedBy(read.course!!), onto = id)
            assertEquals(day, courses.get(id)!!.start)
            assertEquals(id to 1, routine().let { it.course to it.week })
            assertEquals(2, routine().items.size)
        }
    }

    /** A teacher ended the course sooner. Whoever is in the week that went keeps it, and it is back with Undo. */
    @Test
    fun aShorterRoutineLeavesTheLearnerTheirWeek() = runBlocking {
        val id = courses.keep(sent).id
        use(id, 4)
        val before = routine()
        val kept = courses.keep(sent.replacedBy(sent.copy(weeks = sent.weeks.dropLast(1))), onto = id)
        assertEquals(before to listOf(1, 2, 3), routine() to courses.get(id)!!.weeks.map { it.number })
        assertFalse(routines.isHeld(before))
        use(id, 1)
        assertTrue("it isn't lost", saved().any { it.items == before.items })
        kept.undo()
        assertEquals(sent, courses.get(id))
    }

    @Test
    fun aWholeRoutineSaysSoInItsMessage() = runBlocking {
        val (lines, _) = courses.message(sent, whole = true)
        assertTrue(lines, lines.endsWith("\n:end\n+ weeks | 4"))
        val arriving = courses.arriving(lines)!!.read
        assertEquals(sent to true, arriving.course to arriving.whole)
        assertFalse(courses.arriving(courses.message(sent).first)!!.read.whole)
        assertEquals(true, courses.arriving("$lines\n\n" + OwnTextForm.write(OwnText("Un poème", listOf(OwnParagraph("Un vers")))))!!.read.whole)
    }

    /** A topic that was renamed since is found under its new ID, as in the settings. */
    @Test
    fun aRenamedTopicIsFound() = runBlocking {
        val renamed = object : AssetLoader {
            override fun read(path: String) = if (path == "deck/ids.json") """{"topics": {"renamed": {"cuisine": "food"}}}""" else SourceAssets().read(path)
        }
        val courses = Courses(notes, texts, ContentRepository(renamed), settings)
        val id = notes.add("Vieux", "week 1\nevery day | topic | cuisine | 10", NoteKind.Course)
        val now = Course("Vieux", listOf(CourseWeek(1, items = listOf(RoutineItem(RoutineKind.Topic, 10, "food", Routine.ALL_DAYS)))))
        assertEquals(now to now, courses.get(id) to courses.all().single().course)
    }

    /** The learner's own routine is first here, and the course goes along beside it as it does alone. */
    @Test
    fun aCourseBesideTheLearnersOwnGoesAlong() = runBlocking {
        val id = courses.keep(sent).id
        routines.useBeside(sent.week(1)!!.toUse(sent.name, id))
        suspend fun beside() = settings.current().besideRoutines.single()
        assertNull("in use, so it isn't offered", courses.all().startsNow(settings.current(), monday))

        courses.rename(id, "French 102 B")
        courses.change(id, 1) { it.copy(items = it.items.filterNot { item -> item.kind == RoutineKind.NamedLesson }) }
        assertEquals("French 102 B" to listOf(gender.step), beside().let { it.name to it.items.map { item -> item.step } })

        val moved = courses.rearrange(id) { it.moving(1, later = true) }!!
        assertEquals(2, beside().week)
        moved.undo()
        assertEquals(1, beside().week)
        val gone = courses.rearrange(id) { it.removing(1, monday) }!!
        assertEquals(null to null, beside().let { it.course to it.week })
        gone.undo()
        assertEquals(id to 1, beside().let { it.course to it.week })

        val before = settings.current()
        val back = courses.start(id, monday + 7)!!
        assertTrue(beside() != before.besideRoutines.single() || courses.get(id)!!.start == monday + 7)
        back()
        assertEquals(before.routinesInUse, settings.current().routinesInUse)
        assertEquals("the learner's own is never touched", mine.items, routine().items)
    }

    /** The same for a routine beside another, also when that one was put first before the change is taken back. */
    @Test
    fun aWeekUsedEarlyBesideAnotherWaitsForItsNewDays() = runBlocking {
        val late = sent.with(sent.week(2)!!.let { it.copy(items = it.items + lesson) })
        val id = courses.keep(late).id
        routines.useBeside(late.week(2)!!.toUse(late.name, id))
        suspend fun used() = settings.current().routinesInUse.single { it.course == id }.let { it.week to it.items.last().from }
        val before = settings.current()
        assertEquals(2 to monday + 9, used())
        val added = courses.rearrange(id) { it.adding(1) }!!
        assertEquals(4 to monday + 23, used())
        assertEquals(before.routine, settings.current().routine)
        added.undo()
        assertEquals(before.routinesInUse, settings.current().routinesInUse)

        val again = courses.rearrange(id) { it.adding(1) }!!
        routines.putFirst(1)
        again.undo()
        assertEquals(2 to monday + 9, used())
        assertEquals(id, routine().course)
        assertEquals(mine.items, settings.current().besideRoutines.single().items)
    }

    /** The week that was taken out comes back into use, and the one used since is saved. */
    @Test
    fun undoLeavesACourseInUseOnce() = runBlocking {
        val id = courses.keep(sent).id
        routines.useBeside(sent.week(2)!!.toUse(sent.name, id))
        val gone = courses.rearrange(id) { it.removing(2, monday) }!!
        routines.useBeside(courses.get(id)!!.week(1)!!.toUse(sent.name, id))
        gone.undo()
        assertEquals(listOf(null, 2), settings.current().routinesInUse.map { it.week })
        assertEquals(listOf(id to 1), saved().map { it.course to it.week })
    }

    @Test
    fun aDeletedTextComesBackToItsOwnRoutineAfterAnotherIsPutFirst() = runBlocking {
        val text = texts.add(OwnText("Le marché", listOf(OwnParagraph("Bonjour."))))
        settings.update { it.copy(routine = mine.copy(items = mine.items + RoutineItem(RoutineKind.NamedText, of = text))) }
        routines.useBeside(Routine(name = "Autre", items = listOf(gender)))
        val undo = texts.delete(text)
        routines.putFirst(1)
        undo()
        assertEquals(listOf("Autre" to 1, "Moi" to 3), settings.current().routinesInUse.map { it.name to it.items.size })
    }
}
