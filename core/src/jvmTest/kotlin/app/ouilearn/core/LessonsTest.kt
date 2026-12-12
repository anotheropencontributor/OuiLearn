/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LessonsTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "lessons.json").isFile }
    private val data = Lessons.parse(File(deckDir, "lessons.json").readText())

    @Test
    fun bundledLessonsAreWellFormed() {
        val lessons = data.lessons
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size, "duplicate lesson ids")
        listOf(Level.A1, Level.A2, Level.B1, Level.B2, Level.C1).forEach { level ->
            assertTrue(lessons.count { it.level == level } >= 10, "$level needs at least ten lessons")
        }
        // Levels run in order, so the library reads from easiest to hardest.
        assertEquals(lessons.map { it.level }, lessons.map { it.level }.sorted())
        lessons.forEach { l ->
            assertTrue(!l.titleFr.isNullOrBlank() && !l.goalFr.isNullOrBlank(), "${l.id}: missing French title or goal")
            assertTrue(l.tip.isNotBlank() && l.goal.isNotBlank(), "${l.id}: missing text")
            assertTrue(l.examples.size >= 12, "${l.id}: needs at least twelve examples, has ${l.examples.size}")
            assertTrue(l.exercises.size >= 7, "${l.id}: needs at least seven exercises")
            assertTrue(l.dialogue.size >= 4, "${l.id}: needs a dialogue")
            assertTrue(l.sections.isNotEmpty() && l.sections.all { it.examples.size >= 3 && !it.titleFr.isNullOrBlank() }, "${l.id}: sections need a French title and examples")
            ExerciseType.entries.forEach { t -> assertTrue(l.exercises.any { it.type == t }, "${l.id}: no ${t.name} exercise") }
            l.examples.forEach { assertTrue(it.fr.isNotBlank() && it.en.isNotBlank(), "${l.id}: blank example") }
            l.exercises.forEach { e ->
                assertTrue(e.en.isNotBlank() && e.answer.isNotBlank(), "${l.id}: blank exercise")
                when (e.type) {
                    ExerciseType.Gap -> assertEquals(1, Regex(Lessons.GAP).findAll(e.fr.orEmpty()).count(), "${l.id}: gap '${e.fr}'")
                    ExerciseType.Reply -> assertTrue(!e.line.isNullOrBlank() && !e.lineEn.isNullOrBlank(), "${l.id}: reply without a line")
                    ExerciseType.Build -> assertTrue(Lessons.tiles(e.answer).size >= 2, "${l.id}: '${e.answer}' is too short to build")
                    ExerciseType.Translate -> {}
                }
                if (e.isChoice) {
                    assertTrue(e.answer in e.choices, "${l.id}: answer '${e.answer}' is not a choice")
                    assertEquals(e.choices.size, e.choices.toSet().size, "${l.id}: repeated choice")
                    assertTrue(!e.why.isNullOrBlank(), "${l.id}: choice exercise without a why")
                }
            }
        }
    }

    @Test
    fun relatedLinksPointToRealSituationsAndMistakes() {
        val situations = DeckParser.parseSituations(File(deckDir, "situations.json").readText()).map { it.id }.toSet()
        val mistakes = app.ouilearn.core.mistakes.Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes.map { it.id }.toSet()
        data.lessons.forEach { l ->
            l.situations.forEach { assertTrue(it in situations, "${l.id}: unknown situation $it") }
            l.mistakes.forEach { assertTrue(it in mistakes, "${l.id}: unknown mistake $it") }
        }
        assertTrue(data.lessons.count { it.situations.isNotEmpty() || it.mistakes.isNotEmpty() } >= 45, "most lessons should link somewhere")
    }

    @Test
    fun lessonWordsAreRealEntries() {
        val ids = listOf("core.json", "frequency.json")
            .flatMap { DeckParser.parse(File(deckDir, it).readText()).entries.map { e -> e.id } }.toSet()
        data.lessons.forEach { l -> l.words.forEach { assertTrue(it in ids, "${l.id}: no entry $it") } }
    }

    @Test
    fun tilesLeaveOutTheFinalMarkAndKeepFrenchSpacing() {
        assertEquals(listOf("C'est", "combien"), Lessons.tiles("C'est combien ?"))
        assertEquals("?", Lessons.ending("C'est combien ?"))
        assertEquals(listOf("Il", "pleut ;", "on", "reste"), Lessons.tiles("Il pleut ; on reste."))
        assertEquals(listOf("Oui,", "mais", "d'un", "autre", "côté"), Lessons.tiles("Oui, mais d'un autre côté…"))
    }

    @Test
    fun shuffledTilesAreNeverAlreadyInOrder() {
        val e = Exercise(ExerciseType.Build, en = "See you tomorrow!", answer = "À demain !")
        repeat(50) { seed ->
            val tiles = Lessons.shuffledTiles(e, Random(seed))
            assertNotEquals(listOf("À", "demain"), tiles)
            assertTrue(Lessons.checkTiles(e, listOf("À", "demain")))
        }
    }

    @Test
    fun typedAnswersAreCheckedLikeDrills() {
        val e = Exercise(ExerciseType.Translate, en = "Thank you, you too.", answer = "Merci, vous aussi.", accept = listOf("Merci, toi aussi."))
        assertEquals(DrillResult.Correct, Lessons.check(e, "merci vous aussi"))
        assertEquals(DrillResult.Correct, Lessons.check(e, "Merci, toi aussi !"))
        assertEquals(DrillResult.Wrong, Lessons.check(e, "Merci beaucoup"))
        val gap = Exercise(ExerciseType.Gap, en = "", answer = "au", fr = "J'habite ___ Canada.", choices = listOf("au", "en"))
        assertEquals("J'habite au Canada.", gap.sentence)
        assertEquals(DrillResult.Wrong, Lessons.check(gap, "en"))
    }

    @Test
    fun starsAndPoints() {
        assertEquals(3, LessonScore(9, 9).stars)
        assertEquals(2, LessonScore(8, 10).stars)
        assertEquals(1, LessonScore(5, 10).stars)
        assertEquals(110, LessonScore(9, 9).points)
        assertEquals(70, LessonScore(7, 9).points)
    }

    @Test
    fun moreRoundsAddExamplesFromTheLesson() {
        val lesson = data.lessons.first()
        val round = Lessons.round(lesson, more = true, random = Random(1))
        assertTrue(round.size > 4)
        val examples = lesson.examples.map { it.fr }.toSet()
        round.filter { it !in lesson.exercises }.forEach { assertTrue(it.answer in examples) }
        assertEquals(lesson.exercises, Lessons.round(lesson, more = false, random = Random(1)))
    }

    @Test
    fun suggestionsFitTheLevelAndWhatIsKnown() {
        val lessons = data.lessons
        val b1 = Lessons.suggest(lessons, Level.B1, emptyMap(), { 0f })
        assertTrue(b1.all { it.level == Level.B1 })
        // A lesson whose words the learner knows rises to the top of its level.
        val known = lessons.last { it.level == Level.B1 }
        assertEquals(known, Lessons.suggest(lessons, Level.B1, emptyMap(), { if (it == known) 1f else 0f }).first())
        // Done lessons aren't suggested, and C2 learners get C1 lessons.
        val done = lessons.filter { it.level == Level.C1 }.take(3).associate { it.id to LessonRecord(LessonScore(1, 1), 1, 0) }
        val c2 = Lessons.suggest(lessons, Level.C2, done, { 0f })
        assertTrue(c2.isNotEmpty() && c2.none { it.id in done } && c2.all { it.level == Level.C1 })
        assertFalse(Lessons.suggest(lessons, Level.A1, emptyMap(), { 0f }).any { it.level > Level.A2 })
    }

    @Test
    fun nextSkipsDoneLessons() {
        val lessons = data.lessons
        val records = mapOf(lessons[1].id to LessonRecord(LessonScore(1, 1), 1, 0))
        assertEquals(lessons[2], Lessons.next(lessons, lessons[0].id, records))
    }

    @Test
    fun aLongerPerfectRunIsNotABetterBest() {
        assertFalse(LessonScore(18, 18).beats(LessonScore(8, 8)))
        assertFalse(LessonScore(16, 18).beats(LessonScore(8, 9)))
        assertTrue(LessonScore(17, 18).beats(LessonScore(7, 8)))
        assertTrue(LessonScore(1, 8).beats(LessonScore(0, 0)))
    }
}
