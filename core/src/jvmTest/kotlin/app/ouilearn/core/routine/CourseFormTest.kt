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

package app.ouilearn.core.routine

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.SharedText
import java.io.File
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class CourseFormTest {
    private fun names(own: Map<String, String> = emptyMap()) = RoutineNames(
        Lessons.parse(read("lessons")).lessons,
        GrammarPoints.parse(read("points")),
        Reading.parse(read("reading")).texts,
        DeckParser.parse(read("topics")).topics,
        own,
    )

    private fun read(name: String) =
        generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck/$name.json") }.first { it.isFile }.readText()

    private val names by lazy { names() }

    private fun read(vararg lines: String, names: RoutineNames = this.names): ReadCourse =
        assertNotNull(CourseForm.read((listOf("OuiLearn-routine:2:", "course | French 102, winter") + lines + ":end").joinToString("\n"), names))

    /** The steps of [lines] in a week, none of which is wrong. */
    private fun steps(vararg lines: String): List<RoutineItem> = read("week 1", *lines).let { read ->
        assertEquals(emptyList(), read.errors)
        read.course!!.weeks.single().items
    }

    /** What is wrong with [line], as the first step of a week. */
    private fun problem(line: String): RoutineProblem = read("week 1", line).errors.single().also { assertEquals(4, it.line) }.problem

    private val monday = LocalDate.of(2027, 1, 25).toEpochDay()

    @Test
    fun aWeekIsReadWithEveryKindOfStep() {
        val read = read(
            "week 3 | 2027-01-25 | The past with être",
            "every day | flashcards",
            "every day | new words",
            "Mon Wed Fri | conjugation | PasseCompose | 10",
            "Sat | conjugation | 15",
            "Tue Thu | topic | food | 10",
            "Tue Thu | le or la | 10",
            "Tue | expressions | 5",
            "Tue | constructions | 5",
            "Tue | linking words | 5",
            "Wed | common mistakes | 1",
            "from Tue | lesson | a2-went | Say where you went",
            "from Thu | text | cabane-a-sucre | À la cabane à sucre | again",
        )
        assertEquals(emptyList(), read.errors)
        assertEquals("French 102, winter", read.course!!.name)
        val all = Routine.ALL_DAYS
        assertEquals(
            CourseWeek(
                3, monday, "The past with être",
                listOf(
                    RoutineItem(RoutineKind.Reviews, days = all),
                    RoutineItem(RoutineKind.NewWords, days = all),
                    RoutineItem(RoutineKind.Conjugation, 10, "PasseCompose", setOf(1, 3, 5)),
                    RoutineItem(RoutineKind.Conjugation, 15, days = setOf(6)),
                    RoutineItem(RoutineKind.Topic, 10, "food", setOf(2, 4)),
                    RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(2, 4)),
                    RoutineItem(RoutineKind.Expressions, 5, days = setOf(2)),
                    RoutineItem(RoutineKind.Constructions, 5, days = setOf(2)),
                    RoutineItem(RoutineKind.LinkingWords, 5, days = setOf(2)),
                    RoutineItem(RoutineKind.Mistakes, 1, days = setOf(3)),
                    RoutineItem(RoutineKind.NamedLesson, of = "a2-went", days = setOf(2)),
                    RoutineItem(RoutineKind.NamedText, of = "cabane-a-sucre", days = setOf(4), again = true),
                ),
            ),
            read.course.weeks.single(),
        )
    }

    @Test
    fun whatIsWrittenReadsTheSame() {
        val own = mapOf("Une fin de semaine | à Québec" to "note-1", "L’hiver" to "note-2")
        val names = names(own)
        val random = Random(3)
        val steps = RoutineKind.entries.flatMap { kind ->
            when (kind) {
                RoutineKind.Topic -> listOf("food", "travel")
                RoutineKind.NamedLesson -> listOf("a2-went", "b1-future")
                RoutineKind.NamedText -> listOf("cabane-a-sucre", "note-1", "note-2")
                RoutineKind.Conjugation -> listOf(null, "Imparfait")
                else -> listOf(null)
            }.map { RoutineStep(kind, it) }
        }
        repeat(200) {
            val weeks = (1..random.nextInt(1, 14)).map { n ->
                val items = steps.shuffled(random).take(random.nextInt(0, Routine.MAX_ITEMS + 1)).map { step ->
                    val days = (1..7).filter { random.nextBoolean() }.toSet()
                    when {
                        step.kind.named -> RoutineItem(step.kind, of = step.of, days = days.take(1).toSet().ifEmpty { null }, again = random.nextBoolean())
                        step.kind.linked -> RoutineItem(step.kind, days = days.ifEmpty { Routine.ALL_DAYS })
                        else -> RoutineItem(step.kind, random.nextInt(1, step.kind.maxTarget + 1), step.of, days.ifEmpty { Routine.ALL_DAYS })
                    }
                }
                CourseWeek(n * 2, if (it % 2 == 0) monday + n * 7 else null, if (random.nextBoolean()) "Week about ${n}" else null, items)
            }
            val course = Course("French 102", weeks)
            val sent = CourseForm.read("Hello!\n\n${CourseForm.write(course, names)}\n\nBye", names)!!
            assertEquals(emptyList(), sent.errors)
            assertEquals(course, sent.course)
            assertEquals(course, CourseForm.ofSaved("French 102", CourseForm.saved(course, names)))
            assertEquals(SharedRoutine.InWeeks, RoutineCode.read(CourseForm.write(course, names)))
        }
    }

    /** What an app does with the steps of a week, on its own pages, comes back as it was. */
    @Test
    fun aWeekGoesThroughARoutineAndBack() {
        val week = CourseWeek(1, monday, items = steps("every day | flashcards", "Mon Wed | conjugation | Imparfait | 10", "from Tue | lesson | a2-went", "every day | text | cabane-a-sucre"))
        assertEquals(week, week.with(week.routine("French 102")))
        val fewer = week.with(week.routine(null).let { r -> r.copy(items = r.items.drop(1)) })
        assertEquals(week.items.drop(1), fewer.items)
    }

    @Test
    fun aWeekWithoutStepsIsAWeekOff() {
        val weeks = read("week 6", "every day | flashcards", "week 7 | Reading week", "week 8").course!!.weeks
        assertEquals(listOf(1, 0, 0), weeks.map { it.items.size })
        assertEquals(listOf(null, "Reading week", null), weeks.map { it.about })
    }

    /** The mistakes of the plan's example, each on its own line. */
    @Test
    fun aWrongNameIsReportedWithThoseCloseToIt() {
        val lesson = problem("from Tue | lesson | a2-passe-compose | The passé composé") as RoutineProblem.NoSuchName
        assertEquals(setOf("a2-weekend", "a2-went"), lesson.close.map { it.id }.toSet())
        val topic = problem("Tue Thu Sat | topic | restaurants | 10") as RoutineProblem.NoSuchName
        assertEquals("food", topic.close.first().id)
        assertEquals("Food and cooking", topic.close.first().title)
        assertEquals(RoutineProblem.NoSuchName(RoutineKind.NamedText, "bonjour-tristesse", emptyList()), problem("from Thu | text | bonjour-tristesse | Bonjour tristesse"))
    }

    @Test
    fun closeNamesAreFoundBySlipsTitlesAndWords() {
        fun close(kind: RoutineKind, name: String, title: String? = null) = names.close(kind, name, title).map { it.id }
        assertEquals("a2-weekend", close(RoutineKind.NamedLesson, "a2-week-end").first())
        assertEquals("a2-went", close(RoutineKind.NamedLesson, "a1-went").first())
        assertEquals("a2-went", close(RoutineKind.NamedLesson, "a2-past-with-etre", "Say where you went").first())
        assertEquals("a2-object-pronouns", close(RoutineKind.NamedLesson, "a2-direct-object-pronouns").first())
        assertEquals("cabane-a-sucre", close(RoutineKind.NamedText, "la-cabane-a-sucre").first())
        assertEquals(listOf("FuturProche", "FuturSimple", "FuturAnterieur"), close(RoutineKind.Conjugation, "Futur"))
        assertEquals("Conditionnel", close(RoutineKind.Conjugation, "Conditional").first())
        assertEquals("PasseCompose", close(RoutineKind.Conjugation, "passé composé").first())
        for (kind in listOf(RoutineKind.NamedLesson, RoutineKind.NamedText, RoutineKind.Topic, RoutineKind.Conjugation)) {
            assertEquals(emptyList(), close(kind, "quantum-physics", "Quantum physics"))
            assertEquals(emptyList(), close(kind, "", ""))
            assertTrue(close(kind, "a2 de la le ".repeat(500), "e".repeat(9_000)).size <= 3)
        }
    }

    @Test
    fun namesAreTakenWhateverTheirLettersAndDashes() {
        assertEquals(listOf("a2-went", "PasseCompose"), steps("from tue | Lesson | A2–Went", "monday, wed and FRI | Conjugation | passecompose | 10").map { it.of })
        assertEquals(setOf(1, 3, 5), steps("Mon. Wed. & Fri. | le or la | 10").single().days)
        // A title beside a topic, as lessons have, and what the number counts.
        assertEquals(10, steps("Tue | topic | food | Food and cooking | 10 words").single().target)
        assertEquals(RoutineItem(RoutineKind.NamedLesson, of = "a2-went", days = setOf(2)), steps("Tue | lesson | a2-went").single())
    }

    @Test
    fun everyOtherMistakeHasItsReason() {
        assertEquals(RoutineProblem.NameMissing(RoutineKind.NamedLesson), problem("from Tue | lesson"))
        assertEquals(RoutineProblem.NoSuchStep("dictation"), problem("Mon | dictation | 10"))
        assertEquals(RoutineProblem.NoSuchDay("Someday"), problem("Someday | flashcards"))
        assertEquals(RoutineProblem.NoSuchDay("Mon Tuh"), problem("Mon Tuh | flashcards"))
        assertEquals(RoutineProblem.NotALine, problem("Have a good week!"))
        assertEquals(RoutineProblem.NoNumber(500), problem("Mon | conjugation | Imparfait"))
        assertEquals(RoutineProblem.NumberOutOfRange(900, 500), problem("Mon | conjugation | Imparfait | 900"))
        assertEquals(RoutineProblem.NumberOutOfRange(0, 200), problem("Mon | topic | food | 0"))
        assertEquals(RoutineProblem.OneDayOnly, problem("from Mon Tue | lesson | a2-went"))
        assertEquals(RoutineProblem.FromNotHere, problem("from Mon | topic | food | 10"))
        assertEquals(RoutineProblem.NoSuchOwnText("Mon texte"), problem("from Mon | my text | Mon texte"))
        assertEquals(RoutineProblem.NameTwice, read("course | Another", "week 1").errors.single().problem)
        assertEquals(RoutineProblem.NoWeekYet, read("every day | flashcards", "week 1").errors.single().problem)
        assertEquals(RoutineProblem.StepTwice(4), read("week 1", "Mon | topic | food | 5", "Tue | topic | food | 10").errors.single().problem)
        val many = (1..12).map { "every day | conjugation | ${app.ouilearn.core.text.VerbTense.entries[it].name} | 5" }.toTypedArray()
        read("week 1", *many, "every day | flashcards", "week 2", "every day | flashcards").let {
            assertEquals(listOf(16 to RoutineProblem.TooManySteps), it.errors.map { e -> e.line to e.problem })
            assertEquals(listOf(12, 1), it.course!!.weeks.map { w -> w.items.size })
        }
    }

    /** The step is right apart from its number, so it stays. */
    @Test
    fun flashcardsHaveNoNumber() {
        val read = read("week 1", "every day | flashcards | 20")
        assertEquals(RoutineProblem.NumberNotNeeded, read.errors.single().problem)
        assertEquals(1, read.course!!.weeks.single().items.size)
    }

    @Test
    fun aWrongDateLeavesTheWeekWithoutOne() {
        fun week(line: String) = read("week 2 | 2027-01-18", line, "every day | flashcards").let { it.errors.single().also { e -> assertEquals(4, e.line) }.problem to it.course!!.weeks.last() }
        assertEquals(RoutineProblem.NoSuchDate("2027-02-30"), week("week 3 | 2027-02-30 | Food").first)
        assertEquals(RoutineProblem.NoSuchDate("Jan 25"), week("week 3 | Jan 25 | Food").first)
        assertEquals(RoutineProblem.NoSuchDate("25/01/2027"), week("week 3 | 25/01/2027 | Food").first)
        assertEquals(RoutineProblem.NotMonday(monday + 1), week("week 3 | 2027-01-26 | Food").first)
        val (problem, week) = week("week 3 | 2027-01-18 | Food")
        assertEquals(RoutineProblem.DateTooEarly, problem)
        assertEquals(CourseWeek(3, null, "Food", listOf(RoutineItem(RoutineKind.Reviews, days = Routine.ALL_DAYS))), week)
        val long = week("week 3 | ${"x".repeat(41)}")
        assertEquals(RoutineProblem.AboutTooLong(41), long.first)
        assertEquals("x".repeat(40), long.second.about)
    }

    /** Which week the steps are of isn't guessed, and one reason is enough for all of them. */
    @Test
    fun theStepsUnderAWrongWeekAreLeftOutWithIt() {
        for ((line, problem) in listOf("week three" to RoutineProblem.NoWeekNumber, "week" to RoutineProblem.NoWeekNumber, "week 1" to RoutineProblem.WeekOutOfOrder(1), "week 2" to RoutineProblem.WeekOutOfOrder(2))) {
            val read = read("week 2", "every day | flashcards", line, "Mon | topic | food | 5", "Mon | nothing | 5", "week 4", "Mon | topic | food | 5")
            assertEquals(listOf(5 to problem), read.errors.map { it.line to it.problem })
            assertEquals(listOf(2 to 1, 4 to 1), read.course!!.weeks.map { it.number to it.items.size })
        }
        val weeks = read(*(1..42).map { "week $it" }.toTypedArray())
        assertEquals(40, weeks.course!!.weeks.size)
        assertEquals(listOf(RoutineProblem.TooManyWeeks, RoutineProblem.TooManyWeeks), weeks.errors.map { it.problem })
    }

    /** Each week says how many of its lines it is without. A step that is kept all the same isn't one. */
    @Test
    fun theLinesLeftOutAreCountedByWeek() {
        val read = read("week 1", "every day | flashcards | 20", "every day | flashcads", "Mon | lesson | nothing-like-it", "week 2", "bonjour", "week 2", "every day | flashcads")
        assertEquals(mapOf(1 to 2, 2 to 1), read.leftOut)
        assertEquals(5, read.errors.size)
    }

    /** What is copied about the errors names the first line, and can stand over the routine that was corrected. */
    @Test
    fun theFirstLineCanBeNamedInASentence() {
        val message = "Line 1 is “OuiLearn-routine:2:”.\n\n> Voilà :\n\nOuiLearn-routine:2: course | A\nweek 1\nevery day | flashcards\n:end"
        val read = assertNotNull(CourseForm.read(message, names))
        assertEquals(emptyList(), read.errors)
        assertEquals("A" to 1, read.course?.name to read.course?.weeks?.size)
        assertEquals(message.substring(message.indexOf("OuiLearn-routine:2: course")), CourseForm.only(message))
    }

    @Test
    fun aTablePastedByMistakeNamesOnlyTheFirstErrors() {
        val read = read("week 1", *Array(2_000) { "every day | lesson | wine-$it | ${"x".repeat(5)}" })
        assertEquals(51, read.errors.size)
        assertEquals(RoutineProblem.More(1_950), read.errors.last().problem)
        assertEquals(2_000 to mapOf(1 to 2_000), read.wrong to read.leftOut)
    }

    /** A later version saves more of a routine, and this one gives it back as it was. */
    @Test
    fun linesOfALaterVersionAreKept() {
        val lines = "course | A\n+ moves | by itself\nweek 1\nevery day | flashcards\n+ quiz | 1 | 2027-01-20"
        val course = CourseForm.ofSaved("A", lines)
        assertEquals(listOf("+ moves | by itself", "+ quiz | 1 | 2027-01-20"), course.later)
        assertEquals(course, CourseForm.ofSaved("A", CourseForm.saved(course.with(course.weeks[0].copy(about = "B")), names)).let { it.with(it.weeks[0].copy(about = null)) })
        assertEquals(false, "quiz" in CourseForm.write(course, names))
    }

    /** Word, email, and French keyboards put no-break spaces where the form has plain ones. */
    @Test
    fun everyKindOfSpaceIsASpace() {
        for (space in listOf("\u00A0", "\u202F", "\u2009")) {
            val lines = listOf("OuiLearn-routine:2:", "course | A", "week 1 | 2027-01-25 | Le passé", "every day | flashcards", "Mon Wed | le or la | 10 answers", "from Tue | lesson | a2-went", ":end")
            val read = CourseForm.read(lines.joinToString("\n") { it.replace(" ", space) }, names)
            assertEquals(CourseForm.read(lines.joinToString("\n"), names), read)
            assertEquals(emptyList(), read?.errors)
        }
        val french = "OuiLearn-routine\u00A0:2\u202F:\ncourse | A\nweek 1\n\u00A0:end"
        assertEquals(ReadCourse(Course("A", listOf(CourseWeek(1)))), CourseForm.read(french, names))
        assertEquals(SharedRoutine.InWeeks, RoutineCode.read(french))
        assertEquals(french, CourseForm.only(french))
    }

    /** An assistant can answer with a list, a table, or words in bold. */
    @Test
    fun marksOfAListOrATableAreNoPartOfALine() {
        val plain = read("week 1 | 2027-01-25 | Le passé", "every day | flashcards", "Mon | topic | food | 10")
        for (mark in listOf("• ", "•", "·\t", "o\t", "\uF0B7\t", "– ", "- ", "1. ", "2) ", "### ")) {
            assertEquals(plain, read("${mark}week 1 | 2027-01-25 | Le passé", "${mark}every day | flashcards", "${mark}Mon | topic | food | 10"), mark)
        }
        assertEquals(plain, read("**week 1 | 2027-01-25 | Le passé**", "*every day* | flashcards", "**Mon** | `topic` | `food` | 10"))
        assertEquals(plain, read("| week 1 | 2027-01-25 | Le passé |", "| --- | --- | --- | --- |", "| every day | flashcards | | |", "| Mon | topic | food | 10 |"))
        assertEquals(emptyList(), CourseForm.read("| OuiLearn-routine:2: |\n| course | A |\n| week 1 |\n| :end |", names)?.errors)
        val numbered = listOf("OuiLearn-routine:2:", "course | French 102, winter", "week 1", "Mon | topic | food | 10", ":end").mapIndexed { i, line -> "${i + 97}. $line" }
        assertEquals(read("week 1", "Mon | topic | food | 10"), CourseForm.read(numbered.joinToString("\n"), names))
        // What the learner wrote in a subject stays in what is saved.
        val marked = Course("A", listOf(CourseWeek(1, about = "*si* et « que »")))
        assertEquals(marked, CourseForm.ofSaved("A", CourseForm.saved(marked, names)))
    }

    @Test
    fun daysAndWeeksCanBeInFrench() {
        assertEquals(listOf(setOf(1, 3, 5), setOf(2), Routine.ALL_DAYS), steps("lun mer ven | le or la | 10", "Mardi | topic | food | 5", "Tous les jours | flashcards").map { it.days })
        assertEquals(setOf(6, 7), steps("samedi et dim. | le or la | 10").single().days)
        assertEquals(setOf(2, 4), steps("Tuesdays, Thursdays | le or la | 10").single().days)
        assertEquals(listOf(1, 2), read("Semaine 1", "every day | flashcards", "semaine 2 | 2027-01-25").course!!.weeks.map { it.number })
    }

    /** Steps under a line that starts something else mustn't end up in the week above, or the line itself in a title. */
    @Test
    fun aWeekThatIsNotUnderstoodKeepsItsStepsOutOfTheOneBefore() {
        for (line in listOf("Weeks 2-3 | 2027-01-25 | Food", "Unit 2 | Food", "2 | 2027-01-25 | Food", "Week 2 (Jan 25) | Food")) {
            val read = read("week 1", "from Tue | lesson | a2-went | Say where you went and what you did there", line, "Mon | topic | food | 5")
            assertEquals(listOf(5 to RoutineProblem.NoWeekNumber), read.errors.map { it.line to it.problem }, line)
            assertEquals(1, read.course!!.weeks.single().items.size, line)
        }
        val read = read("week 1", "from Tue | lesson | a2-went | Say where you went and what you did there", "weekdays | le or la | 10")
        assertEquals(listOf(5 to RoutineProblem.NoSuchDay("weekdays")), read.errors.map { it.line to it.problem })
    }

    /** Without a stroke in it, such a line could also be the end of a long title. */
    @Test
    fun aWeekWithoutStrokesIsNoPartOfTheTitleAbove() {
        for (line in listOf("Week 2: Food", "Week 2 - Food", "Weeks 2-3", "**Semaine 2 : la cuisine**")) {
            val read = read("week 1", "from Tue | lesson | a2-went | Say where you went and what you did there", line, "Mon | topic | food | 5")
            assertEquals(listOf(5 to RoutineProblem.NoWeekNumber), read.errors.map { it.line to it.problem }, line)
            assertEquals(1, read.course!!.weeks.single().items.size, line)
        }
    }

    @Test
    fun noMixOfSignsStopsTheReader() {
        val bits = listOf("|", "\\", "*", "`", "_", " ", "-", ":", "+", ">", "\u00A0", "#", "week 2", "week", "3", "every day", "from", "Tue", "again", "lesson", "a2-went", "2027-01-25", "course", "\n", "\n", "\n", "Say where you went and what you did there last weekend")
        val random = Random(7)
        repeat(3_000) {
            val message = List(random.nextInt(1, 40)) { bits.random(random) }.joinToString("")
            CourseForm.read("OuiLearn-routine:2:\n$message\n:end", names)
            CourseForm.ofSaved("A", message)
        }
        assertEquals(emptyList(), read("week 1", "from Tue | lesson | a2-went | Say where you went and what you did there", "| \\ |").errors)
    }

    @Test
    fun aDateAloneIsADateHoweverItIsWritten() {
        for (date in listOf("25/01/2027", "01/25", "January 25, 2027", "Jan. 25", "le 25 janvier", "1er février 2027", "25 Jan 2027")) {
            assertEquals(listOf<RoutineProblem>(RoutineProblem.NoSuchDate(date)), read("week 1 | $date", "every day | flashcards").errors.map { it.problem })
        }
        for (about in listOf("Unité 2.1", "Unit 1-2: food", "Marché 2", "March 2027", "Le 14 juillet en France")) {
            val read = read("week 1 | $about", "every day | flashcards")
            assertEquals(emptyList(), read.errors)
            assertEquals(about, read.course!!.weeks.single().about)
        }
    }

    /** Two weeks can have one date once a message has moved the first. Neither is lost when the routine is saved. */
    @Test
    fun savedDatesStayAsTheyAre() {
        val course = Course("A", listOf(CourseWeek(1, monday), CourseWeek(2, monday + 14), CourseWeek(3, monday + 14), CourseWeek(4, monday + 7)))
        assertEquals(course, CourseForm.ofSaved("A", CourseForm.saved(course, names)))
    }

    @Test
    fun aTextCanBeCalledAgain() {
        val names = names(mapOf("Again" to "note-1", "?!" to "note-2"))
        val course = Course("A", listOf(CourseWeek(1, items = listOf(RoutineItem(RoutineKind.NamedText, of = "note-1", days = setOf(1)), RoutineItem(RoutineKind.NamedText, of = "note-2", again = true)))))
        assertEquals(course, CourseForm.ofSaved("A", CourseForm.saved(course, names)))
        assertEquals(ReadCourse(course), CourseForm.read(CourseForm.write(course, names), names))
        assertNull(names.findOwn("…"))
    }

    @Test
    fun aSubjectThatLooksLikeADateStaysOne() {
        val course = Course("A", listOf(CourseWeek(1, about = "2027-01-25"), CourseWeek(2, about = "Unit 3-4 and 5")))
        assertEquals(course, CourseForm.ofSaved("A", CourseForm.saved(course, names)))
        assertEquals(course, CourseForm.read(CourseForm.write(course, names), names)?.course)
    }

    /** A long title goes on in the next line, but a step or a week without its strokes doesn't, or it would be gone. */
    @Test
    fun aLineThatLostItsStrokesIsNoPartOfTheTitleAbove() {
        val long = "from Tue | lesson | a2-went | Say where you went and what you did there"
        for (line in listOf("every day flashcards", "Mon Wed\tconjugation\tPresent\t10", "Mon, Wed, and Fri le or la 10")) {
            assertEquals(listOf(5 to RoutineProblem.NotALine), read("week 1", long, line).errors.map { it.line to it.problem }, line)
        }
        for (line in listOf("Week of January 25", "Semaine du 25 janvier")) {
            val read = read("week 1", long, line, "Mon | topic | food | 5")
            assertEquals(listOf(5 to RoutineProblem.NoWeekNumber), read.errors.map { it.line to it.problem }, line)
            assertEquals(1, read.course!!.weeks.single().items.size)
        }
        assertEquals(listOf(5 to RoutineProblem.NoSuchDay("Tusday")), read("week 1", long, "Tusday | text | mot-sur-le-frigo | again").errors.map { it.line to it.problem })
        assertEquals(1, steps(long, "on Monday, every day of the week, and with mon texte").size)
        assertTrue(steps(long, "last weekend | again").single().again)
    }

    /** A teacher adds a week under the last line, or an assistant ends each week. */
    @Test
    fun stepsUnderTheEndAreRead() {
        val start = "OuiLearn-routine:2:\ncourse | A\nweek 1\nevery day | flashcards\n:end\n"
        val added = CourseForm.read("${start}week 2\nMon | topic | food | 5", names)!!
        assertEquals(listOf(1, 1), added.course!!.weeks.map { it.items.size })
        assertEquals(listOf(7 to RoutineProblem.NoEnd), added.errors.map { it.line to it.problem })
        val ended = CourseForm.read("${start}\nweek 2\nMon | topic | food | 5\n:end\nGood luck!", names)!!
        assertEquals(emptyList(), ended.errors)
        assertEquals(2, ended.course!!.weeks.size)
        val table = CourseForm.read("$start| week 2 |\n| Mon | topic | food | 5 |\n| :end |", names)!!
        assertEquals(emptyList(), table.errors)
        assertEquals(listOf(1, 1), table.course!!.weeks.map { it.items.size })
        // What an assistant says about its choices isn't a step.
        for (said in listOf("- `Mon | topic | food | 5`: I wasn't sure.", "- Mon | topic | food: not sure", "| Week | Not found |\n| --- | --- |\n| 2 | the subjunctive |", "Week 2 | nothing for the subjunctive")) {
            assertEquals(emptyList(), CourseForm.read(start + "\n" + said, names)!!.errors, said)
        }
    }

    /** A list mark doesn't make a remark of a step that somebody added, or it would be gone without a word. */
    @Test
    fun stepsInAListUnderTheEndAreReadToo() {
        val start = "OuiLearn-routine:2:\ncourse | A\nweek 1\nevery day | flashcards\nfrom Tue | lesson | a2-went | Say where you went\nMon | topic | food | 5\n:end\n"
        for (step in listOf("- Wed | topic | travel | 5", "• from Thu | text | cabane-a-sucre", "* Tue Thu | le or la | 10", "- from Fri | lesson | a2-weekend | Tell what you did")) {
            val added = CourseForm.read("${start}week 2\n$step", names)!!
            assertEquals(listOf(3, 1), added.course!!.weeks.map { it.items.size }, step)
            assertEquals(listOf(9 to RoutineProblem.NoEnd), added.errors.map { it.line to it.problem }, step)
        }
        // The whole routine is a list, or the week that was added has an end of its own.
        val list = CourseForm.read("OuiLearn-routine:2:\n- course | A\n- week 1\n- Mon | topic | food | 5\n- :end\n- week 2\n- Mon | topic | food | 5", names)!!
        assertEquals(listOf(1, 1), list.course!!.weeks.map { it.items.size })
        for (more in listOf("week 2\n- Mon | topic | food | 5", "week 2 | A week off", "week 2\nMonday to Friday | flashcards")) {
            val read = CourseForm.read("$start$more\n:end", names)!!
            assertEquals(listOf(1, 2), read.course!!.weeks.map { it.number }, more)
        }
        // A new week can have the steps of another one.
        val again = CourseForm.read("${start}week 2\n- Mon | topic | food | 5\n- every day | flashcards", names)!!
        assertEquals(listOf(3, 2), again.course!!.weeks.map { it.items.size })
        val titled = CourseForm.read("${start.replace("food | 5", "food | Food and drink | 5")}Week 1\n- Mon | topic | food | 5", names)!!
        assertEquals(emptyList(), titled.errors)
        // What an assistant wasn't sure of: steps of the routine, or a reason in the last part.
        for (said in listOf(
            "- Mon | topic | food | 5", "- from Tue | lesson | a2-went | I wasn't sure about this one.", "- `from Tue | lesson | a2-went`: is it too early?",
            "- from Wed | lesson | a2-weekend: it would fit too", "- Mon | topic | travel | 10 would fit too", "- every day | flashcards",
        )) {
            val read = CourseForm.read("${start}Please check:\n$said", names)!!
            assertEquals(emptyList(), read.errors, said)
            assertEquals(3, read.course!!.weeks.single().items.size, said)
        }
    }

    /** Without its strokes, a line under a title that is all there would be gone. */
    @Test
    fun aTitleThatIsAllThereHasNoMoreLines() {
        val whole = "from Mon | text | chaperon-rouge-simple | Le Petit Chaperon rouge"
        for (line in listOf("Exam week", "Week five", "Tusday topic food 5")) {
            assertEquals(listOf(5), read("week 1", whole, line).errors.map { it.line }, line)
        }
        assertEquals(listOf(5), read("week 1", "$whole | again", "Exam week").errors.map { it.line })
        assertTrue(steps("$whole |", "again").single().again)
        assertEquals(1, steps("from Monday | text | chaperon-rouge-simple | Le Petit Chaperon", "rouge").size)
        assertEquals(1, steps("from Wednesday | text | renan-nation | Qu'est-ce qu'une nation", "?").size)
    }

    @Test
    fun aSecondRoutineIsNoticed() {
        fun routine(week: Int) = "OuiLearn-routine:2:\ncourse | A\nweek $week\nevery day | flashcards\n:end"
        val two = CourseForm.read(routine(1) + "\n\nHere is the rest:\n\n" + routine(2), names)!!
        assertEquals(listOf(1), two.course!!.weeks.map { it.number })
        assertEquals(listOf(null to RoutineProblem.AnotherRoutine), two.errors.map { it.line to it.problem })
        assertEquals("OuiLearn-routine:2:\ncourse | A", two.errors.single().at)
        // The same one twice, one named in a sentence, and an older one under an answer to an email.
        for (rest in listOf(routine(1), "Sent from my phone\n\n" + routine(1) + "\nThanks", "The first line is\nOuiLearn-routine:2:", "Line 1 is “OuiLearn-routine:2:”.", routine(2).prependIndent("> "))) {
            assertEquals(emptyList(), CourseForm.read(routine(1) + "\n\n" + rest, names)!!.errors, rest)
        }
    }

    /** What a step has no place for is said, and never dropped as if it had meant nothing. */
    @Test
    fun whatAStepHasNoPlaceForIsReported() {
        assertEquals(RoutineProblem.NotUsed("a2-went"), problem("Tue | lessons | a2-went | 1"))
        assertEquals(RoutineProblem.NotUsed("food"), problem("every day | flashcards | food"))
        assertEquals(RoutineProblem.NotUsed("again"), problem("Tue | expressions | 10 | again"))
        assertEquals("Present" to 10, steps("Mon | conjugation | 10 | Present").single().let { it.of to it.target })
        // A second name or number, and "again" before the title.
        assertEquals(RoutineProblem.NotUsed("Imparfait"), problem("Mon | conjugation | Present | Imparfait | 10"))
        assertEquals(RoutineProblem.NotUsed("travel"), problem("Mon | topic | food | travel | 10"))
        assertEquals(RoutineProblem.NotUsed("a2-weekend"), problem("from Tue | lesson | a2-went | a2-weekend"))
        assertEquals(RoutineProblem.NotUsed("15"), problem("Tue | expressions | 10 | 15"))
        assertTrue(steps("from Tue | lesson | a2-went | again | Say where you went").single().again)
        assertTrue(steps("from Tue | lesson | a2-went | Say where you went again").single().again)
        assertEquals("food" to 10, steps("Mon | topic | food | Food and drink | 10").single().let { it.of to it.target })
        assertEquals(RoutineProblem.NoSuchName(RoutineKind.Conjugation, "nothing like it", emptyList()), problem("Mon | conjugation | 10 | nothing like it"))
        assertEquals(RoutineProblem.NoNumber(RoutineKind.Expressions.maxTarget), problem("Tue | expressions | ten"))
        assertEquals(null to 10, steps("Mon | conjugation | 10 right answers").single().let { it.of to it.target })
    }

    /** Two titles that differ only by a sign: which one is meant can't be told. */
    @Test
    fun aTitleThatCouldBeEitherOfTwoTextsIsNeither() {
        val names = names(mapOf("C’est l’été !" to "note-1", "C’est l’été ?" to "note-2"))
        assertNull(names.findOwn("C'est l'été"))
        assertEquals("note-2", names.findOwn("C’est l’été ?"))
    }

    @Test
    fun aMissingEndIsReportedOnTheLastLine() {
        val cut = CourseForm.read("OuiLearn-routine:2:\ncourse | French 102\nweek 1\nevery day | flashcards\nMon | topic | food | 10\n\nThat is all I could fit. Shall I go on?", names)!!
        assertEquals(listOf(5 to RoutineProblem.NoEnd), cut.errors.map { it.line to it.problem })
        assertEquals("Mon | topic | food | 10", cut.errors.single().at)
        assertEquals(2, cut.course!!.weeks.single().items.size)
        // The end of a text that comes after it isn't its own.
        val text = CourseForm.read("OuiLearn-routine:2:\ncourse | French 102\nweek 1\n\nOuiLearn-text:1:\ntitle | L’hiver\nIl neige.\n:end", names)!!
        assertEquals(listOf(RoutineProblem.NoEnd), text.errors.map { it.problem })
        assertEquals(1, text.course!!.weeks.size)
    }

    @Test
    fun nothingLeftIsNoRoutine() {
        val none = CourseForm.read("OuiLearn-routine:2:\n:end", names)!!
        assertNull(none.course)
        assertEquals(listOf(null to RoutineProblem.NoWeeks, 1 to RoutineProblem.NoName), none.errors.map { it.line to it.problem })
        assertNull(CourseForm.read("bonjour", names))
        assertNull(CourseForm.read("OuiLearn-routine:1:abc:end", names))
        val took = measureTime {
            assertTrue(CourseForm.read("OuiLearn-routine:2:\n" + "week 1 | x\n".repeat(60_000), names)!!.errors.single().problem is RoutineProblem.TooLong)
            CourseForm.read("OuiLearn-routine:2:\n" + "Mon|lesson|a\n".repeat(7_000), names)
            CourseForm.read("OuiLearn-routine:2:\nweek 1\n" + "Mon|lesson|a2-past tense of nothing\n".repeat(2_500), names)
            CourseForm.read("OuiLearn-routine:2:\nweek a" + " ".repeat(90_000) + "b | x", names)
        }
        assertTrue(took < 20.seconds, "$took")
    }

    /** Email programs break long lines, put marks before them, and change dashes and spaces. */
    @Test
    fun aMessageThatWentThroughEmailIsStillRead() {
        val names = names(mapOf("Une fin de semaine à Québec avec toute la classe" to "note-1"))
        val course = Course(
            "French 102",
            listOf(
                CourseWeek(1, monday, "The past with être", listOf(RoutineItem(RoutineKind.Reviews, days = Routine.ALL_DAYS), RoutineItem(RoutineKind.NamedText, of = "note-1", days = setOf(4), again = true))),
                CourseWeek(2, monday + 7, null, listOf(RoutineItem(RoutineKind.NamedLesson, of = "a2-object-pronouns", days = setOf(2)))),
            ),
        )
        val sent = CourseForm.write(course, names)
        for (width in listOf(60, 65, 72, 78)) {
            val broken = sent.lines().joinToString("\n") { line -> wrap(line, width).joinToString("\n") }
            assertEquals(ReadCourse(course), CourseForm.read(broken, names), broken)
            val quoted = broken.lines().joinToString("\r\n") { "> $it" }
            assertEquals(ReadCourse(course), CourseForm.read("On Monday someone wrote:\r\n$quoted", names), quoted)
        }
        assertEquals(ReadCourse(course), CourseForm.read(sent.replace("\n", "\n\n").replace("OuiLearn-", "OuiLearn–").replace(" | ", "\u00a0|\u00a0"), names))
        // A minus sign, or no-break spaces everywhere, as some programs and pages write them.
        assertEquals(ReadCourse(course), CourseForm.read(sent.replace('-', '\u2212').replace("a2\u2212object\u2212pronouns", "a2-object-pronouns"), names))
        assertEquals(ReadCourse(course), CourseForm.read(sent.replace(' ', '\u00a0'), names).let { it?.copy(course = it.course?.copy(weeks = it.course!!.weeks.map { week -> week.copy(about = week.about?.replace('\u00a0', ' ')) })) })
        assertEquals(ReadCourse(course), CourseForm.read("```\n$sent\n```", names))
    }

    private fun wrap(line: String, width: Int): List<String> {
        if (line.length <= width) return listOf(line)
        val at = line.lastIndexOf(' ', width)
        return listOf(line.take(at)) + wrap(line.drop(at + 1), width)
    }

    @Test
    fun datesAreThoseOfTheCalendar() {
        for (day in LocalDate.of(2000, 1, 1).toEpochDay()..LocalDate.of(2199, 12, 31).toEpochDay() step 3) {
            val date = LocalDate.ofEpochDay(day).toString()
            assertEquals(day, CourseForm.dayOf(date), date)
            assertEquals(date, CourseForm.dateText(day))
        }
        for (none in listOf("2027-02-29", "2100-02-29", "2027-13-01", "2027-00-10", "2027-04-31", "1999-01-04", "27-01-25", "")) assertNull(CourseForm.dayOf(none), none)
    }

    @Test
    fun theWeekToUseGoesByTheDatesOrTheOneInUse() {
        val step = listOf(RoutineItem(RoutineKind.Reviews))
        val dated = Course("A", (1..4).map { CourseWeek(it, monday + 7 * it, items = step) })
        fun next(day: Long, inUse: Int? = null) = dated.next(monday + day, inUse)?.number
        assertEquals(1, next(0))
        assertEquals(1, next(7))
        assertEquals(1, next(12))
        assertEquals(2, next(13), "Sunday")
        assertEquals(2, next(14, inUse = 1))
        assertEquals(4, next(34))
        assertEquals(4, next(90, inUse = 4))
        assertEquals(1, dated.weekAt(monday + 13)?.number)
        assertNull(dated.weekAt(monday + 35))
        val undated = Course("B", listOf(CourseWeek(1), CourseWeek(2, items = step), CourseWeek(3), CourseWeek(4, items = step)))
        assertEquals(listOf(2, 4, 4), listOf(null, 2, 4).map { undated.next(monday, it)?.number })
    }

    @Test
    fun aWeekHasStartedOnceItsDateHasComeAndItAsksForSomething() {
        val step = listOf(RoutineItem(RoutineKind.Reviews))
        val course = Course("A", listOf(1, 2, 3, 4).map { CourseWeek(it, monday + 7 * it, items = if (it == 3) emptyList() else step) })
        fun started(day: Long, inUse: Int) = course.started(monday + day, inUse)?.number
        assertEquals(listOf(null, 2, 2, null, 4, null), listOf(13L, 14L, 20L, 21L, 28L, 35L).map { started(it, 1) })
        assertNull(started(14, inUse = 2))
        assertNull(started(14, inUse = 4), "one chosen early")
        assertNull(Course("B", listOf(CourseWeek(1, items = step), CourseWeek(2, items = step))).started(monday, 1))
    }

    @Test
    fun aWeekOffIsKnownByItsDateUpToTheWeekInUse() {
        val step = listOf(RoutineItem(RoutineKind.Reviews))
        val weeks = listOf(1, 2, 3, 4).map { CourseWeek(it, monday + 7 * it, items = if (it == 3) emptyList() else step) }
        val off = Course("A", weeks).weeksOff
        assertEquals((21L..27L).toList(), (0L..60L).filter { monday + it in off })
        // Also for the week itself, when it was changed into one off while it was in use.
        assertEquals(listOf(false, true, true, true, false), listOf(null, 1, 2, 3, 4).map { off.rests(monday + 21, it) })
        assertFalse(off.rests(monday + 28, 1))
        assertEquals(WeeksOff(), Course("B", weeks.map { it.copy(start = null) }).weeksOff)
        // It lasts until the next week, or for seven days when that has no date or doesn't come.
        val holidays = Course("D", listOf(weeks[1], weeks[2], CourseWeek(4, monday + 35, items = step), CourseWeek(5, monday + 42), CourseWeek(6, items = step), CourseWeek(7, monday + 63)))
        assertEquals((21L..34L) + (42L..48L) + (63L..69L), (0L..90L).filter { monday + it in holidays.weeksOff })
        // A later message can move a week onto the date of one that stays. The first of them is that week's.
        assertEquals(WeeksOff(), Course("C", listOf(weeks[1], weeks[2].copy(start = weeks[1].start))).weeksOff)
    }

    @Test
    fun aLaterMessageChangesOnlyTheWeeksItHas() {
        val step = listOf(RoutineItem(RoutineKind.Reviews))
        val old = Course("A", (1..4).map { CourseWeek(it) })
        val new = old.updatedBy(Course("A", listOf(CourseWeek(3, items = step), CourseWeek(5))))
        assertEquals(listOf(1, 2, 3, 4, 5), new.weeks.map { it.number })
        assertEquals(step, new.week(3)?.items)
    }

    @Test
    fun aWeekToUseHasTheDatesItsLessonsWaitFor() {
        val week = CourseWeek(3, monday, items = steps("every day | flashcards", "from Tue | lesson | a2-went", "every day | text | cabane-a-sucre"))
        val routine = week.toUse("French 102", "note-9")
        assertEquals(listOf(null, monday + 1, null), routine.items.map { it.from })
        assertEquals("note-9" to 3, routine.course to routine.week)
        assertEquals(routine.course to routine.week, Routine.decode(routine.encode()).let { it.course to it.week })
        assertTrue(week.has(routine))
        assertTrue(week.has(routine.copy(items = routine.items.take(2))))
        assertTrue(!week.has(routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa))))))
        assertTrue(!week.has(routine.withDays(RoutineStep(RoutineKind.Reviews), setOf(1))))
    }

    @Test
    fun everythingInTheFileForAnAssistantCanBeRead() {
        val file = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "docs/COURSE-ROUTINES.md") }.first { it.isFile }.readText()
        val example = file.substringAfter("## The form").substringAfter("```\n").substringBefore("\n```")
        assertEquals(emptyList(), assertNotNull(CourseForm.read(example, names)).errors)

        // The steps it explains, each with the least and the most it asks for.
        val explained = Regex("- [^`\n]*: `([^`\n]+)`\\.(.*)").findAll(file.substringAfter("### What\n").substringBefore("## What makes")).toList()
        val own = names(mapOf("Une fin de semaine à Québec" to "note-1"))
        assertEquals(18, explained.size)
        for ((line, note) in explained.map { it.destructured }) {
            assertEquals(emptyList(), read("week 1", line, names = own).errors, line)
            val (least, most) = Regex("(\\d+) (?:to|or) (\\d+)").find(note)?.destructured?.let { (a, b) -> a.toInt() to b.toInt() } ?: continue
            for (number in listOf(least, most)) assertEquals(emptyList(), read("week 1", line.replaceAfterLast("| ", "$number")).errors, line)
        }

        fun listed(heading: String) = Regex("(?m)^- `([^`]+)`").findAll(file.substringAfter("\n## $heading").substringBefore("\n## ")).map { it.groupValues[1] }.toList()
        for ((heading, kind) in listOf("Tenses" to RoutineKind.Conjugation, "Groups of small words" to RoutineKind.SmallWords, "Groups of tenses" to RoutineKind.WhichTense, "Topics" to RoutineKind.Topic, "Lessons" to RoutineKind.NamedLesson, "Texts" to RoutineKind.NamedText)) {
            val list = listed(heading)
            assertTrue(list.size > 10, heading)
            for (name in list) assertEquals(name, names.find(kind, name))
        }
        val grammar = file.substringAfter("\n## Grammar").substringBefore("\n## ")
        fun of(word: String) = Regex("\\| $word ([^|\n]+)").findAll(grammar).flatMap { it.groupValues[1].split(",") }.map { it.trim() }
        for (name in of("lesson")) assertEquals(name, names.find(RoutineKind.NamedLesson, name))
        for (name in of("conjugation")) assertEquals(name, names.find(RoutineKind.Conjugation, name))
    }

    @Test
    fun theExampleInTheFileForTextsCanBeRead() {
        val file = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "docs/TEXTS.md") }.first { it.isFile }.readText()
        val read = assertIs<SharedText.Read>(OwnTextForm.read(file.substringAfter("```\n").substringBefore("\n```")))
        assertEquals(emptyList(), read.errors)
        val text = assertNotNull(read.text)
        assertEquals("Une fin de semaine à Québec", text.title)
        assertEquals(2, text.paragraphs.count { it.en != null })
    }

    @Test
    fun aRoutineKnowsWhatIsLeftOfItsWeeksAndWhenItIsOver() {
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-went")
        val week = CourseWeek(1, 20_461, items = listOf(RoutineItem(RoutineKind.LeOuLa, 5), lesson, RoutineItem(RoutineKind.NamedText, of = "candide")))
        val course = Course("French 102", listOf(week, week.copy(number = 2, start = 20_468, items = listOf(lesson)), week.copy(number = 3, start = 20_475)))
        assertEquals(mapOf(1 to 2, 2 to 1), course.unfinished(3, emptySet()))
        assertEquals(mapOf(1 to 1), course.unfinished(3, setOf(lesson.step)))
        assertEquals(emptyMap(), course.unfinished(1, emptySet()))
        assertEquals(listOf(false, true), listOf(20_481L, 20_482L).map { course.isOver(it, 3) })
        assertEquals(false, course.isOver(20_482, 2))
        // A week off at the end is never in use, and the course lasts until it has passed.
        val off = course.copy(weeks = course.weeks + CourseWeek(4, 20_482))
        assertEquals(listOf(false, true), listOf(20_488L, 20_489L).map { off.isOver(it, 3) })
        assertEquals(false, off.isOver(20_489, 2))
        assertEquals(false, Course(null, listOf(week.copy(start = null))).isOver(30_000, 1))
    }
}
