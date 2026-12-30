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

import app.ouilearn.core.text.VerbTense
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class RoutineCodeTest {
    private val weeks = Routine(
        name = "Weeks 3 and 4: l’été",
        days = setOf(2, 4, 6),
        items = listOf(
            RoutineItem(RoutineKind.Reviews, 40),
            RoutineItem(RoutineKind.Conjugation, 10, VerbTense.PasseCompose.name),
            RoutineItem(RoutineKind.Topic, 10, "tp-food", setOf(1, 2, 3, 4, 5, 6, 7)),
            RoutineItem(RoutineKind.NamedLesson, of = "a2-passe-compose"),
            RoutineItem(RoutineKind.NamedText, of = "le-petit-chaperon-rouge", days = setOf(2)),
        ),
    )

    private val dated = weeks.copy(items = weeks.items.map { if (it.kind == RoutineKind.NamedText) it.copy(from = 20_809) else it })

    /** What a code carries: the study settings and what belongs to the learner stay behind. */
    private fun Routine.sent() = plan().copy(items = items.map { if (it.kind.linked) it.copy(target = it.kind.suggested) else it.copy(again = false) }).sanitized()

    private fun read(text: String) = (RoutineCode.read(text) as SharedRoutine.Read).routine

    /** Codes in messages from this version have to work for good. This one was written by the first version that had them. */
    @Test
    fun aCodeFromTheFirstVersionStillReads() {
        assertEquals(FIRST, RoutineCode.write(weeks))
        assertEquals(weeks.sent(), read(FIRST))
        assertEquals(DATED, RoutineCode.write(dated))
        assertEquals(dated.sent(), read(DATED))
    }

    /** Only a lesson or text with a day has a date, and anything else in its place is passed over. */
    @Test
    fun aDateThatIsNoneIsLeftOut() {
        val text = RoutineItem(RoutineKind.NamedText, of = "candide", days = setOf(1))
        for (odd in listOf("", "x", "-5", "100000", "99999999999999999999", "9223372036854775807")) assertEquals(listOf(text), read(encode("", "1", "x|candide|1|$odd")).items, odd)
        assertEquals(listOf(text.copy(from = 20_808)), read(encode("", "1", "x|candide|1|20808|later")).items)
        assertEquals(listOf(text.copy(days = null)), read(encode("", "1", "x|candide||20808")).items)
        assertEquals(listOf(RoutineItem(RoutineKind.LeOuLa, 10)), read(encode("", "1", "G10|||20808")).items)
    }

    @Test
    fun aRoutineComesBackTheSame() {
        val random = Random(20261222)
        repeat(300) {
            val items = List(random.nextInt(1, Routine.MAX_ITEMS + 1)) {
                val kind = RoutineKind.entries.random(random)
                val of = when {
                    kind.needsOf -> "id-${random.nextInt(1_000)}"
                    kind == RoutineKind.Conjugation && random.nextBoolean() -> VerbTense.entries.random(random).name
                    else -> null
                }
                RoutineItem(kind, random.nextInt(1, kind.maxTarget + 1), of, days(random).takeIf { random.nextBoolean() }, again = random.nextBoolean(), from = random.nextLong(30_000).takeIf { random.nextBoolean() })
            }
            val routine = Routine(name = listOf(null, "Été", "A b").random(random), days = days(random), items = items).sanitized()
            assertEquals(routine.sent(), read("Hello,\n\n${RoutineCode.write(routine)}\nBye"))
        }
    }

    private fun days(random: Random) = List(random.nextInt(1, 8)) { random.nextInt(1, 8) }.toSet()

    /** The learner's goals, reminders, switch, daily goal, and new words a day are nobody else's business. */
    @Test
    fun theCodeHoldsNothingAboutTheLearner() {
        val bare = RoutineCode.write(weeks)
        val mine = weeks.copy(
            enabled = false, goals = listOf(LongGoal(GoalKind.StreakDays, 99)), remindOnRoutineDaysOnly = false, confetti = false,
        ).withLinked(dailyGoal = 7, newPerDay = 3)
        assertEquals(bare, RoutineCode.write(mine))
        assertEquals(bare, RoutineCode.write(weeks.copy(items = weeks.items.map { it.copy(again = true) }.map { it.sanitized()!! })))
    }

    @Test
    fun whatMessagesDoToTextLeavesTheCodeReadable() {
        val code = RoutineCode.write(weeks)
        val wrapped = code.chunked(20)
        val messages = listOf(
            wrapped.joinToString("\n"),
            wrapped.joinToString("\r\n") { "> > $it" },
            wrapped.joinToString("=\r\n"),
            wrapped.joinToString("\u200B"),
            wrapped.joinToString("\u00AD\u2028"),
            "**$code**",
            "« $code »",
            "\u202B$code\u202C",
            code.replace('-', '\u2011'),
            code.replace("-", " \u2013 "),
            code.replace(":", "\u00A0:"),
            "See https://example.org/a:1:b\n$code. Thanks!",
        )
        for (m in messages) assertEquals(weeks.sent(), read(m), m)
    }

    /** One letter changed, left out, or swapped with its neighbour never gives another routine. */
    @Test
    fun aDamagedCodeIsNoticed() {
        val code = RoutineCode.write(weeks)
        val first = "OuiLearn-routine:1:".length
        val last = code.length - ":end".length
        for (i in first until last) {
            val other = if (code[i] == 'x') 'y' else 'x'
            val changed = listOf(code.replaceRange(i, i + 1, other.toString()), code.removeRange(i, i + 1)) +
                listOfNotNull(if (i + 1 < last && code[i] != code[i + 1]) code.replaceRange(i, i + 2, "${code[i + 1]}${code[i]}") else null)
            for (c in changed) assertEquals(SharedRoutine.Damaged, RoutineCode.read(c), c)
        }
        for (end in first until code.length) assertEquals(SharedRoutine.Damaged, RoutineCode.read(code.take(end)))
        assertEquals(SharedRoutine.Damaged, RoutineCode.read("OuiLearn-routine:1:${"z".repeat(100_000)}:end"))
    }

    @Test
    fun textWithoutACodeOrFromALaterVersionIsToldApart() {
        assertEquals(SharedRoutine.None, RoutineCode.read(""))
        assertEquals(SharedRoutine.None, RoutineCode.read("bonjour"))
        assertEquals(SharedRoutine.None, RoutineCode.read("My OuiLearn routine: verbs every day"))
        assertEquals(SharedRoutine.Newer, RoutineCode.read("OuiLearn-routine:3:abc:end"))
        // A later form can have colons and spaces in it, no end, or more letters than this one ever has.
        for (later in listOf("OuiLearn-routine:3:\nname | Week 3: the past\n:end", "OuiLearn-routine:3:\nname | Week 3", "OuiLearn-routine:12:${"x".repeat(9_000)}", "> OuiLearn-routine:4: a.b:c")) {
            assertEquals(SharedRoutine.Newer, RoutineCode.read(later), later)
            assertEquals(SharedRoutine.Newer, RoutineCode.read(RoutineCode.find(later)!!), later)
        }
        assertEquals(SharedRoutine.Damaged, RoutineCode.read("OuiLearn-routine:1"))
        assertFalse(RoutineCode.isIn("the end"))
        assertTrue(RoutineCode.isIn("> OuiLearn-routine:1:abc"))
    }

    /** The second form is lines for [CourseForm], which a page can't be opened with: [RoutineCode.find] says only that they are there. */
    @Test
    fun aRoutineInWeeksIsToldApart() {
        val lines = "OuiLearn-routine:2:\ncourse | French 102\nweek 1\n:end"
        for (message in listOf(lines, "Hi!\n\n> OuiLearn–routine:2:\n> course | French 102", "$lines\n\n${RoutineCode.write(weeks)}")) {
            assertEquals(SharedRoutine.InWeeks, RoutineCode.read(message), message)
            assertEquals("OuiLearn-routine:2:", RoutineCode.find(message))
        }
        // The newest message of a thread is at its top.
        assertEquals("Verbs", read("${RoutineCode.write(weeks.copy(name = "Verbs"))}\n> $lines").name)
    }

    /** A thread of emails holds an old code under the new one, and a broken one doesn't hide a whole one. */
    @Test
    fun theFirstCodeThatReadsIsTaken() {
        val new = RoutineCode.write(weeks.copy(name = "New"))
        val old = RoutineCode.write(weeks)
        assertEquals("New", read("$new\n> $old").name)
        assertEquals("New", read("OuiLearn-routine:1:abc:end\n$new").name)
        assertEquals(old, RoutineCode.find("Bonjour !\n> $old\nBye"))
        assertEquals(null, RoutineCode.find("Bonjour !"))
        // Cut short, it is still told apart from no code at all once it is opened.
        assertEquals(SharedRoutine.Damaged, RoutineCode.read(RoutineCode.find("x ${old.dropLast(9)}")!!))
    }

    /** What another app shares opens by its code alone, so that has to be the one the whole message would give. */
    @Test
    fun theCodeAloneSaysTheSameAsTheMessage() {
        val whole = RoutineCode.write(weeks)
        val broken = whole.replaceRange(25, 26, if (whole[25] == 'x') "y" else "x")
        val newer = "OuiLearn-routine:3:abc:end"
        for (message in listOf(whole, "$broken\n$whole", "$newer $whole", "$newer\n$broken", "$broken\n$newer", whole.dropLast(9), "${whole.take(60)}\n\n$whole")) {
            assertEquals(RoutineCode.read(message), RoutineCode.read(RoutineCode.find(message)!!), message)
        }
    }

    /** A page keeps the code it was opened with, and Android closes an app that keeps too much. */
    @Test
    fun aTextMadeUpToBeLongIsNeitherKeptNorReadForLong() {
        val long = "OuiLearn-routine:1:${"z".repeat(500_000)}"
        for (text in listOf(long, "$long:end")) {
            val code = RoutineCode.find(text)!!
            assertTrue(code.length < 5_000)
            assertEquals(SharedRoutine.Damaged, RoutineCode.read(code))
        }
        val many = "OuiLearn-routine:1:${"z".repeat(3_900)}:end\n".repeat(2_000)
        val blanks = "> ".repeat(400_000)
        val took = measureTime {
            assertEquals(SharedRoutine.Damaged, RoutineCode.read(many))
            assertFalse(CourseForm.isIn(blanks))
            assertEquals(19 + blanks.length, CourseForm.only("OuiLearn-routine:2:$blanks")!!.length)
        }
        assertTrue(took < 20.seconds, "$took")
    }

    @Test
    fun stepsOfALaterVersionAreLeftOutAndCounted() {
        val read = RoutineCode.read(encode("Later", "246", "Z10|new", "C10|PasseCompose", "C5|NewTense", "T")) as SharedRoutine.Read
        assertEquals(listOf(RoutineItem(RoutineKind.Conjugation, 10, "PasseCompose")), read.routine.items)
        assertEquals(3, read.unknown)
        // One that this version knows nothing of has no steps, rather than the usual one.
        assertTrue((RoutineCode.read(encode("Later", "1", "Z10")) as SharedRoutine.Read).routine.items.isEmpty())
    }

    /** Anyone can write a code, so its name can't carry a link, hide text, or run over several lines. */
    @Test
    fun namesAndNumbersFromStrangersAreMadeSafe() {
        assertEquals(null, read(encode("Go to https://example.org", "1", "G10")).name)
        assertEquals(null, read(encode("WWW.example.org", "1", "G10")).name)
        assertEquals("abc", read(encode("a\u202Eb\u0007c", "1", "G10")).name)
        assertEquals(Routine.MAX_NAME, read(encode("a".repeat(500), "1", "G10")).name!!.length)
        val odd = read(encode("", "", "G999999", "R", "G5", "C-3||90"))
        assertEquals(Routine.ALL_DAYS, odd.days)
        assertEquals(listOf(RoutineItem(RoutineKind.LeOuLa, RoutineKind.LeOuLa.maxTarget), RoutineItem(RoutineKind.Reviews), RoutineItem(RoutineKind.Conjugation, 1)), odd.items)
        assertEquals(Routine.MAX_ITEMS, read(encode("", "1", *Array(200) { "x|t$it" })).items.size)
    }

    private fun encode(vararg lines: String) = RoutineCode.write(lines.joinToString("\n"))

    @Test
    fun theLettersAreEachAKindOfTheirOwn() {
        val codes = RoutineKind.entries.map { RoutineCode.write(Routine(items = listOf(RoutineItem(it, of = if (it.needsOf) "x" else null)))) }
        assertEquals(RoutineKind.entries.size, codes.toSet().size)
        assertNotEquals(codes[0], codes[1])
        assertEquals(listOf(RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.Culture, 2, days = setOf(6))), read(encode("", "1234567", "G5", "U2||6")).items)
    }

    private companion object {
        const val DATED = "OuiLearn-routine:1:GIq3sGHRxdYZNLoXuSCOcEN4ORyIa9x7IcyYBPBFedZsg8bDVt4vaJrFEfaEEL6QjcCgBCr4q02tLAeyILyDR6rPorExBhZk08EX19h6wRTNqWcWTtmPuOzAD60RmgSg6MOmDfG9uuk4oaBAFclTUH4Oj5HIyzLdqVgsKp8:end"
        const val FIRST = "OuiLearn-routine:1:Ce6i6Pu80k6N66sY8KUlvSjvJltyVXYqp4AoKdeBddJ4v8z8wzqVYlBC4sh94uohWnM8ac6r9VeRX4JSR9HwGLTXKlSabgv4cQpglFHekwvXR54U6rigT4Hf0NqV9x5KmTimSLmFJkdo7SlRbFcZlaOZpDoHEAB:end"
    }
}
