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

import app.ouilearn.core.answer.Choices
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.VerbTense
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.Assert.assertNull

class LessonsTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "lessons.json").isFile }
    private val data = Lessons.parse(File(deckDir, "lessons.json").readText())

    @Test
    fun theRightChoiceIsNotAlwaysFirstOnScreen() {
        val asked = data.lessons.flatMap { l -> l.exercises.filter { it.isChoice }.map { l.id to it } }
        assertTrue(asked.size > 100)
        // As written, the answer comes first; shown, it lands anywhere, about evenly.
        val positions = asked.mapIndexed { i, (id, e) -> Choices.order(e.choices, "$id-$i").indexOf(e.answer) }
        assertTrue(positions.all { it >= 0 })
        val firstShare = positions.count { it == 0 }.toDouble() / positions.size
        assertTrue(firstShare in 0.2..0.5, "answer shown first in ${(firstShare * 100).toInt()} % of questions")
        // The same question on screen keeps its order; asked again under a new key, it can change.
        val e = asked.first().second
        assertEquals(Choices.order(e.choices, "1-0"), Choices.order(e.choices, "1-0"))
        assertTrue((0 until 20).map { Choices.order(e.choices, "1-$it") }.toSet().size > 1)
    }

    /** With three choices, the right one is the longest a third of the time by chance. Much more, and it can be picked without reading. */
    @Test
    fun theRightReplyIsNotUsuallyTheLongest() {
        val replies = data.lessons.flatMap { l -> l.exercises.filter { it.type == ExerciseType.Reply } }
        val share = replies.count { e -> (e.choices - e.answer).all { it.length < e.answer.length } }.toDouble() / replies.size
        assertTrue(share < 0.4, "the right reply is the longest in ${(share * 100).toInt()} % of exercises")
    }

    /** Conjugation starts with the tenses of the learner's level, so a lesson at that level or below has to teach each. */
    @Test
    fun theTensesOfALevelAreTaughtByThen() {
        for (level in Level.entries) for (tense in ConjugationDrill.defaultTenses(level)) {
            val lesson = Lessons.teaching(tense, data.lessons) ?: error("no lesson teaches $tense")
            assertTrue(lesson.level <= level, "$level starts with $tense, which ${lesson.id} teaches at ${lesson.level}")
        }
    }

    /** A family leads to the lessons that teach it, and the lesson back, so each must have some of it. */
    @Test
    fun aLessonTeachesTheFamiliesItNames() {
        val cards = listOf("core", "topics", "frequency").flatMap { DeckParser.parse(File(deckDir, "$it.json").readText()).entries }.associateBy { it.id }
        val named = data.lessons.filter { it.families.isNotEmpty() }
        assertTrue(named.size >= 8)
        for (lesson in named) for (tag in lesson.families) {
            val family = PhraseFamily.of(tag) ?: error("${lesson.id}: no family $tag")
            val ids = (lesson.words + PhraseKind.entries.flatMap { lesson.practice.phrases(it) }).toSet()
            assertTrue(ids.count { family.tag in cards[it]?.tags.orEmpty() } >= 2, "${lesson.id}: $tag")
            assertTrue(lesson in Lessons.teaching(family, data.lessons))
        }
        assertEquals(listOf("c1-idioms", "b2-animal-idioms"), Lessons.teaching(PhraseFamily.Animals, data.lessons).map { it.id })
    }

    @Test
    fun bundledLessonsAreWellFormed() {
        val lessons = data.lessons
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size, "duplicate lesson ids")
        Level.entries.forEach { level ->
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
    fun practiceLinksOpenSomethingReal() {
        val core = DeckParser.parse(File(deckDir, "core.json").readText())
        val byId = core.entries.associateBy { it.id }
        val topics = DeckParser.parse(File(deckDir, "topics.json").readText()).topics.map { it.id }.toSet()
        val grammar = GrammarWords.parse(File(deckDir, "grammar.json").readText()).map { it.term }.toSet()
        val mistakes = Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes
        (data.lessons.map { it.id to it.practice } + mistakes.map { it.id to it.practice }).forEach { (id, p) ->
            assertEquals(p.tenses.size, p.verbTenses.size, "$id: unknown tense in ${p.tenses}")
            PhraseKind.entries.forEach { kind ->
                p.phrases(kind).forEach { card ->
                    val type = byId[card]?.type
                    assertTrue(type != null && type in kind.types, "$id: $card is not a ${kind.name} card")
                }
            }
            p.topics.forEach { assertTrue(it in topics, "$id: no topic $it") }
        }
        data.lessons.forEach { l -> l.teaches.forEach { assertTrue(it in grammar, "${l.id}: $it is not a grammar word") } }
        // Every level has something to practise beside the lessons.
        Level.entries.forEach { level ->
            assertTrue(data.lessons.count { it.level == level && it.practice != Practice() } >= 8, "$level: too few practice links")
        }
        assertEquals(Practice.tensesOf(Practice.tenseKey(listOf(VerbTense.Imparfait, VerbTense.Conditionnel))), setOf(VerbTense.Imparfait, VerbTense.Conditionnel))
        assertEquals(setOf("a", "b"), Practice.idsOf(Practice.idKey(listOf("a", "b"))))
        assertTrue(Practice.tensesOf(null).isEmpty() && Practice.idsOf("").isEmpty())
    }

    @Test
    fun lessonWordsAreRealEntries() {
        val ids = listOf("core.json", "frequency.json")
            .flatMap { DeckParser.parse(File(deckDir, it).readText()).entries.map { e -> e.id } }.toSet()
        data.lessons.forEach { l -> l.words.forEach { assertTrue(it in ids, "${l.id}: no entry $it") } }
    }

    /** « », », a dash, or « % » alone would be a tile with nothing to read. */
    @Test
    fun everyTileHasAWordOrANumber() {
        assertEquals(listOf("« C'est", "faux »,", "a-t-il", "répliqué"), Lessons.tiles("« C'est faux », a-t-il répliqué."))
        assertEquals(listOf("— On", "gagne", "20 %"), Lessons.tiles("— On gagne 20 %."))
        for (l in data.lessons) for (sentence in l.examples.map { it.fr } + l.exercises.filter { it.type == ExerciseType.Build }.map { it.answer }) {
            assertTrue(Lessons.tiles(sentence).all { tile -> tile.any(Char::isLetterOrDigit) }, "${l.id}: ${Lessons.tiles(sentence)}")
        }
        // Practise again asks to put at least three in order.
        for (l in data.lessons) for (e in Lessons.round(l, more = true, random = Random(1)).filter { it !in l.exercises }) {
            assertTrue(Lessons.tiles(e.answer).size in 3..14, "${l.id}: ${e.answer}")
        }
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
    fun noSpaceFollowsAnElidedWordInAFilledGap() {
        val gap = Exercise(ExerciseType.Gap, en = "", answer = "d'", fr = "Je suis ___ accord.", choices = listOf("d'", "en"))
        assertEquals("Je suis d'accord.", gap.sentence)
        assertEquals("J'habite à Lyon.", Lessons.fill("___ habite à Lyon.", "J'"))
        assertEquals("J'habite au Canada.", Lessons.fill("J'habite ___ Canada.", "au"))
    }

    @Test
    fun anotherOrderOfTheTilesCanBeRight() {
        val e = Exercise(ExerciseType.Build, en = "", answer = "Vous trouverez ci-joint mon CV.", accept = listOf("Vous trouverez mon CV ci-joint."))
        assertTrue(Lessons.checkTiles(e, listOf("Vous", "trouverez", "ci-joint", "mon", "CV")))
        assertTrue(Lessons.checkTiles(e, listOf("Vous", "trouverez", "mon", "CV", "ci-joint")))
        assertFalse(Lessons.checkTiles(e, listOf("Vous", "ci-joint", "trouverez", "mon", "CV")))
        for (lesson in data.lessons) for (x in lesson.exercises.filter { it.type == ExerciseType.Build }) for (other in x.accept) {
            assertEquals(Lessons.tiles(x.answer).sorted(), Lessons.tiles(other).sorted(), "${lesson.id}: $other")
            assertNotEquals(Lessons.tiles(x.answer), Lessons.tiles(other), "${lesson.id}: $other")
        }
    }

    @Test
    fun aTypedGapTakesTheOtherWordsThatFit() {
        val gap = Exercise(
            ExerciseType.Gap, en = "", answer = "raté", fr = "J'ai ___ ma correspondance.",
            choices = listOf("raté", "manqué de", "perdu de"), accept = listOf("manqué"),
        )
        assertEquals(DrillResult.Correct, Lessons.checkTyped(gap, "manqué"))
        assertEquals(DrillResult.AccentSlip, Lessons.checkTyped(gap, "manque"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "manqué de"))
        assertTrue(Lessons.isWrongChoice(gap, "Perdu de"))
        assertFalse(Lessons.isWrongChoice(gap, "loupé"))
        for (lesson in data.lessons) for (e in lesson.exercises.filter { it.type == ExerciseType.Gap }) for (other in e.accept) {
            assertTrue(e.choices.none { Lessons.checkTyped(e.copy(answer = it, choices = listOf(it), accept = emptyList()), other) != DrillResult.Wrong }, "${lesson.id}: $other")
        }
    }

    /** Every accepted answer is shown as « Also correct », so one that differs only in what never counts is left out. */
    @Test
    fun noAcceptedAnswerRepeatsAnother() {
        fun check(where: String, answer: String, accept: List<String>) = accept.forEachIndexed { i, other ->
            val before = Drill(prompt = "", answer = answer, accept = accept.take(i))
            assertNotEquals(DrillResult.Correct, Mistakes.check(before, other, strictAccents = true), "$where: $other")
        }
        for (lesson in data.lessons) for (e in lesson.exercises.filter { it.type == ExerciseType.Gap || it.type == ExerciseType.Translate }) {
            check(lesson.id, e.answer, e.accept)
        }
        for (mistake in Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes) for (drill in mistake.drills) {
            check(mistake.id, drill.answer, drill.accept)
        }
    }

    @Test
    fun aWrongAnswerSaysWhenOnlyTheAccentsAreOff() {
        val soon = Exercise(ExerciseType.Translate, en = "See you soon!", answer = "À bientôt !", accept = listOf("À tout à l'heure !"))
        for (given in listOf("a bientot", "à bientot", "a tout a l'heure")) {
            assertEquals(DrillResult.Wrong, Lessons.check(soon, given, strictAccents = true), given)
            assertTrue(Lessons.accentsOnly(soon, given), given)
        }
        assertEquals(DrillResult.Wrong, Lessons.check(soon, "a bientot"))
        for (given in listOf("", "à demain", "bientôt")) assertFalse(Lessons.accentsOnly(soon, given), given)
    }

    @Test
    fun typedAnswersFollowStrictAccents() {
        val e = Exercise(ExerciseType.Translate, en = "How old are you?", answer = "Quel âge avez-vous ?")
        assertEquals(DrillResult.AccentSlip, Lessons.check(e, "quel age avez-vous"))
        assertEquals(DrillResult.Wrong, Lessons.check(e, "quel age avez-vous", strictAccents = true))
        assertEquals(DrillResult.Wrong, Lessons.check(Exercise(ExerciseType.Translate, en = "See you tomorrow!", answer = "À demain !"), "a demain"))
        // The French keyboard of Windows has no key for a capital À, and many people leave its accent off.
        assertEquals(DrillResult.AccentSlip, Lessons.check(Exercise(ExerciseType.Translate, en = "See you tomorrow!", answer = "À demain !"), "A demain !"))
        assertEquals(DrillResult.Wrong, Lessons.check(Exercise(ExerciseType.Translate, en = "See you tomorrow!", answer = "À demain !"), "A demain !", strictAccents = true))
        val where = Exercise(ExerciseType.Translate, en = "Where are the toilets?", answer = "Où sont les toilettes ?")
        assertEquals(DrillResult.Wrong, Lessons.check(where, "ou sont les toilettes"))
        val gap = Exercise(ExerciseType.Gap, en = "", answer = "là", fr = "Il était ___.", choices = listOf("là", "puis"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "la"))
        val cause = Exercise(ExerciseType.Gap, en = "", answer = "grâce à", fr = "___ toi, j'ai eu le poste.", choices = listOf("grâce à", "à cause de"))
        assertEquals(DrillResult.AccentSlip, Lessons.checkTyped(cause, "grace à"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(cause, "grace à", strictAccents = true))
    }

    /** « dit il » without its hyphen is one of the choices, and a typed gap says the same of it as a picked one. */
    @Test
    fun aHyphenCountsWhereTheChoicesDifferByIt() {
        val gap = Exercise(ExerciseType.Gap, en = "", answer = "dit-il", fr = "« Je reviens », ___.", choices = listOf("dit-il", "dit il", "il dit"))
        assertEquals(DrillResult.Correct, Lessons.checkTyped(gap, "Dit-il"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "dit  il "))
        assertEquals(DrillResult.Correct, Lessons.checkTyped(gap.copy(choices = listOf("dit-il", "il dit")), "dit il"))
    }

    /** The lesson on modal verbs asks for « Tu veux manger avec nous ? » in two ways. */
    @Test
    fun aRoundOfMorePracticeHasEachSentenceOnce() {
        for (lesson in data.lessons) for (seed in 1..20) {
            val asked = Lessons.round(lesson, more = true, random = Random(seed)).map { it.sentence }
            assertEquals(asked.distinct(), asked, lesson.id)
        }
    }

    /** « il fut » and « il fût » are two forms, so one typed for the other isn't a slip of the accent. */
    @Test
    fun aWrongChoiceTypedInAGapIsWrong() {
        val gap = Exercise(ExerciseType.Gap, en = "", answer = "fût", fr = "Bien qu'il ___ tard, elle sortit.", choices = listOf("fût", "fut", "était"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "fut"))
        assertEquals(DrillResult.Correct, Lessons.checkTyped(gap, "fût"))
        assertEquals(DrillResult.AccentSlip, Lessons.checkTyped(gap.copy(choices = listOf("fût", "était")), "fut"))
        for (lesson in data.lessons) for (e in lesson.exercises.filter { it.type == ExerciseType.Gap }) for (choice in e.choices - e.answer) {
            assertNotEquals(DrillResult.AccentSlip, Lessons.checkTyped(e, choice), "${lesson.id}: $choice for ${e.answer}")
        }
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
        round.filter { it !in lesson.exercises }.forEach {
            assertTrue(it.answer in examples)
            assertEquals(ExerciseType.Build, it.type)
        }
        assertEquals(lesson.exercises, Lessons.round(lesson, more = false, random = Random(1)))
    }

    /** « J'ai vécu pendant deux ans à Québec » is as right as the order the lesson shows. */
    @Test
    fun anExampleRebuiltFromTilesTakesItsOtherRightOrders() {
        val lines = data.lessons.flatMap { l -> l.examples.filter { it.accept.isNotEmpty() }.map { l to it } }
        assertTrue(lines.size > 100)
        for ((lesson, line) in lines) for (other in line.accept) {
            val tiles = Lessons.tiles(line.fr)
            assertEquals(tiles.sorted(), Lessons.tiles(other).sorted(), "${lesson.id}: $other")
            assertNotEquals(tiles, Lessons.tiles(other), "${lesson.id}: $other")
            // The first word keeps its capital, so an order that starts with another one can't be made from the tiles.
            assertEquals(tiles.first(), Lessons.tiles(other).first(), "${lesson.id}: $other")
        }

        val (lesson, line) = lines.first { (lesson, line) -> lesson.dialogue.any { it.fr == line.fr } }
        val asked = (0 until 50).firstNotNullOf { seed ->
            Lessons.round(lesson, more = true, random = Random(seed)).firstOrNull { it.answer == line.fr }
        }
        assertEquals(line.accept, asked.accept)
        assertTrue(Lessons.checkTiles(asked, Lessons.tiles(line.accept.first())))
        assertFalse(Lessons.checkTiles(asked, Lessons.tiles(line.fr).reversed()))
    }

    @Test
    fun suggestionsFitTheLevelAndWhatIsKnown() {
        val lessons = data.lessons
        val b1 = Lessons.suggest(lessons, Level.B1, emptySet(), { 0f })
        assertTrue(b1.all { it.level == Level.B1 })
        // A lesson whose words the learner knows comes forward, by a third of its level at most.
        val own = lessons.filter { it.level == Level.B1 }
        val known = own.last { it.after.isEmpty() }
        fun place(share: Float) =
            Lessons.suggest(lessons, Level.B1, emptySet(), { if (it == known) share else 0f }, limit = own.size).indexOf(known)
        assertTrue(place(1f) in place(0f) - own.size / 3 until place(0f), "${place(0f)} to ${place(1f)}")
        // Done lessons aren't suggested, and C2 learners get C2 lessons.
        val done = lessons.filter { it.level == Level.C2 }.take(3).map { it.id }.toSet()
        val c2 = Lessons.suggest(lessons, Level.C2, done, { 0f })
        assertTrue(c2.isNotEmpty() && c2.none { it.id in done } && c2.all { it.level == Level.C2 })
        // Above the highest level the library has, a learner gets that level's lessons.
        val toC1 = lessons.filter { it.level <= Level.C1 }
        assertTrue(Lessons.suggest(toC1, Level.C2, emptySet(), { 0f }).let { s -> s.isNotEmpty() && s.all { it.level == Level.C1 } })
        assertFalse(Lessons.suggest(lessons, Level.A1, emptySet(), { 0f }).any { it.level > Level.A2 })
    }

    @Test
    fun suggestionsCarryOnPastTheLearnersLevel() {
        val lessons = data.lessons
        fun after(level: Level, done: (Level) -> Boolean) =
            Lessons.suggest(lessons, level, lessons.filter { done(it.level) }.map { it.id }.toSet(), { 0f }).map { it.level }.distinct()
        // The nearest higher level first, then what is left below.
        assertEquals(listOf(Level.B1), after(Level.A1) { it <= Level.A2 })
        assertEquals(listOf(Level.B2), after(Level.A1) { it <= Level.B1 })
        assertEquals(listOf(Level.B1), after(Level.C1) { it != Level.A1 && it != Level.B1 })
        assertEquals(emptyList<Level>(), after(Level.A1) { true })
    }

    @Test
    fun nextSkipsDoneLessons() {
        val lessons = data.lessons
        assertEquals(lessons[2], Lessons.next(lessons, lessons[0].id, setOf(lessons[1].id)))
    }

    @Test
    fun aLessonLeadsToTheOneThatFitsBest() {
        val lessons = data.lessons
        fun first(level: Level) = lessons.first { it.level == level }
        val greetings = first(Level.A1)
        val done = setOf(greetings.id)
        assertEquals(Lessons.suggest(lessons, Level.A1, done, { 0f }).first(), Lessons.follow(lessons, greetings, Level.A1, done, { 0f }))
        // A beginner who opened a B2 lesson goes on from there.
        val b2 = first(Level.B2)
        assertEquals(lessons[lessons.indexOf(b2) + 1], Lessons.follow(lessons, b2, Level.A1, done + b2.id, { 0f }))
        assertEquals(null, Lessons.follow(lessons, greetings, Level.A1, lessons.map { it.id }.toSet(), { 0f }))
    }

    /** The end of a lesson and Today name the same next lesson, and Today has a second one until a single lesson is left. */
    @Test
    fun theEndOfALessonAgreesWithToday() {
        val lessons = data.lessons
        // Some words started here and there, so the lessons don't simply follow the library.
        val share = { lesson: Lesson -> (lessons.indexOf(lesson) * 7 % 10) / 10f }
        for (learner in Level.entries) {
            val done = mutableSetOf<String>()
            while (done.size < lessons.size) {
                val today = Lessons.suggest(lessons, learner, done, share, limit = 2)
                assertEquals(minOf(2, lessons.size - done.size), today.distinct().size, "$learner after ${done.size}")
                val lesson = today.first()
                done += lesson.id
                val next = Lessons.suggest(lessons, learner, done, share, limit = 1).firstOrNull()
                assertEquals(next, Lessons.follow(lessons, lesson, learner, done, share), "$learner after ${lesson.id}")
            }
        }
    }

    @Test
    fun aLongerPerfectRunIsNotABetterBest() {
        assertFalse(LessonScore(18, 18).beats(LessonScore(8, 8)))
        assertFalse(LessonScore(16, 18).beats(LessonScore(8, 9)))
        assertTrue(LessonScore(17, 18).beats(LessonScore(7, 8)))
        assertTrue(LessonScore(1, 8).beats(LessonScore(0, 0)))
    }

    @Test
    fun gapsAreTypedFromB1WhenAsked() {
        val gap = Exercise(ExerciseType.Gap, en = "I think of you.", answer = "à", fr = "Je pense ___ toi.", choices = listOf("à", "de"))
        assertFalse(Lessons.typesGap(gap, Level.B1, typedGaps = false))
        assertFalse(Lessons.typesGap(gap, Level.A2, typedGaps = true))
        assertTrue(Lessons.typesGap(gap, Level.B2, typedGaps = true))
        assertFalse(Lessons.typesGap(gap.copy(type = ExerciseType.Reply), Level.B2, typedGaps = true))
        assertEquals(DrillResult.Correct, Lessons.checkTyped(gap, " À "))
        // « a » is another word, the verb: wrong, as it is when studying.
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "a"))
        assertEquals(DrillResult.Wrong, Lessons.checkTyped(gap, "de"))
    }

    @Test
    fun aLessonCountsAsDoneFromTwoStars() {
        assertFalse(LessonRecord(LessonScore(5, 9), 1, 0).passed)
        assertTrue(LessonRecord(LessonScore(8, 10), 1, 0).passed)
        assertTrue(LessonRecord(LessonScore(9, 9), 1, 0).passed)
    }

    @Test
    fun suggestionsWaitForPrerequisites() {
        fun lesson(id: String, after: List<String> = emptyList()) =
            Lesson(id = id, level = Level.A2, title = id, goal = id, tip = id, after = after)
        val basics = lesson("basics")
        val built = lesson("built", after = listOf("basics"))
        val lessons = listOf(built, basics)
        // Even with every word known, a lesson comes after the one it builds on.
        val known: (Lesson) -> Float = { if (it == built) 1f else 0f }
        assertEquals(listOf(basics, built), Lessons.suggest(lessons, Level.A2, emptySet(), known))
        assertEquals(listOf(built), Lessons.suggest(lessons, Level.A2, setOf("basics"), known))
        // A prerequisite that isn't in the library doesn't hold a lesson back.
        assertEquals(listOf(lesson("x", after = listOf("gone"))), Lessons.suggest(listOf(lesson("x", after = listOf("gone"))), Level.A2, emptySet(), { 0f }))
    }

    @Test
    fun groundworkBelowTheLearnersLevelHoldsNothingBack() {
        fun lesson(id: String, level: Level, after: List<String> = emptyList()) =
            Lesson(id = id, level = level, title = id, goal = id, tip = id, after = after)
        val verbs = lesson("verbs", Level.A1)
        val messages = lesson("messages", Level.A1, after = listOf("verbs"))
        val past = lesson("past", Level.A2, after = listOf("verbs"))
        val went = lesson("went", Level.A2, after = listOf("past"))
        val hotel = lesson("hotel", Level.A2)
        val story = lesson("story", Level.B1, after = listOf("past"))
        val lessons = listOf(verbs, messages, past, went, hotel, story)
        fun order(learner: Level, done: Set<String> = emptySet(), share: (Lesson) -> Float = { 0f }) =
            Lessons.suggest(lessons, learner, done, share, limit = 10).map { it.id }
        // At A2 the past comes first, although the A1 verbs aren't done. What builds on it waits.
        assertEquals(listOf("past", "hotel", "went", "story", "verbs", "messages"), order(Level.A2))
        assertEquals(listOf("went", "hotel", "story", "verbs", "messages"), order(Level.A2, setOf("past")))
        // Someone who did part of A1 gets the rest of it after A2, and before B1.
        assertEquals(listOf("went", "hotel", "messages", "story"), order(Level.A2, setOf("verbs", "past")))
        // At A1 the past still waits for the verbs.
        assertEquals(listOf("verbs", "hotel", "messages", "past", "went", "story"), order(Level.A1))
        // A lesson from the level below, offered to catch up, waits for its own groundwork even when all its words are known.
        val greetings = lesson("greetings", Level.A1)
        val rest = Lessons.suggest(lessons + greetings, Level.A2, setOf("greetings"), { if (it == messages) 1f else 0f }, limit = 10)
        assertTrue(rest.indexOf(verbs) in 0 until rest.indexOf(messages))
    }

    /** Once a level is done the next one follows, in its own order, whatever words are started. */
    @Test
    fun theNextLevelFollowsALevelThatIsDone() {
        val lessons = data.lessons
        fun ids(level: Level) = lessons.filter { it.level == level }.map { it.id }
        fun path(learner: Level, done: Set<String>, size: Int): List<String> {
            val seen = done.toMutableSet()
            return List(size) {
                Lessons.suggest(lessons, learner, seen, { if (it.level < learner) 1f else 0f }, limit = 1).single().id.also { seen += it }
            }
        }
        for (level in listOf(Level.A2, Level.B1, Level.B2, Level.C1)) {
            val course = ids(level) + ids(Level.entries[level.ordinal + 1])
            assertEquals(course, path(level, emptySet(), course.size), "started at $level")
            val left = ids(Level.entries[level.ordinal - 1]).let { it.drop(it.size / 2) }
            val done = ids(Level.entries[level.ordinal - 1]) - left.toSet()
            assertEquals((ids(level) + left).toSet(), path(level, done.toSet(), level.let(::ids).size + left.size).toSet(), "moved up to $level")
            assertEquals(ids(level), path(level, done.toSet(), ids(level).size))
        }
        // One look at an easy lesson doesn't count as having started there.
        val curious = ids(Level.A2) + ids(Level.B1)
        assertEquals(curious, path(Level.A2, setOf("a1-greetings"), curious.size))
        // The levels below someone's start come once everything above is done.
        val above = lessons.filter { it.level >= Level.A2 }.map { it.id }.toSet()
        assertEquals(ids(Level.A1), path(Level.A2, above, ids(Level.A1).size))
    }

    @Test
    fun aBeginnerFollowsTheOrderOfTheLibrary() {
        val a1 = data.lessons.filter { it.level == Level.A1 }.map { it.id }
        // The words of the later lessons are known first, which must not bring these lessons forward.
        val share = { lesson: Lesson -> if (lesson.level == Level.A1) a1.indexOf(lesson.id) / a1.size.toFloat() else 1f }
        val seen = mutableSetOf<String>()
        val path = List(a1.size) { Lessons.suggest(data.lessons, Level.A1, seen, share, limit = 1).single().id.also { seen += it } }
        assertEquals(a1, path)
        assertEquals(listOf("a1-greetings", "a1-introduce", "a1-understand"), path.take(3))
    }

    /** What someone sees who picks a level at setup, and who moves up with half the lessons below done. */
    @Test
    fun theCoreGrammarOfALevelComesEarly() {
        val lessons = data.lessons
        fun path(learner: Level, done: Set<String>): List<String> {
            val seen = done.toMutableSet()
            return List(14) { Lessons.suggest(lessons, learner, seen, { 0f }, limit = 1).single().id.also { seen += it } }
        }
        fun half(level: Level) = lessons.filter { it.level == level }.let { all -> all.take(all.size / 2) }.map { it.id }.toSet()
        for (done in listOf(emptySet(), half(Level.A1))) {
            assertEquals(listOf("a2-weekend", "a2-went"), path(Level.A2, done).take(2))
        }
        for (done in listOf(emptySet(), half(Level.A2))) {
            assertEquals("b1-story", path(Level.B1, done).first())
            assertTrue("b1-if" in path(Level.B1, done))
        }
        for (done in listOf(emptySet(), half(Level.B1))) {
            assertEquals("b2-regrets", path(Level.B2, done).first())
            assertTrue(listOf("b2-doubt", "b2-subjunctive-past").all { it in path(Level.B2, done).take(6) })
        }
    }

    /** Words the learner has started bring a lesson forward within its level, and never ahead of the level itself. */
    @Test
    fun everyLevelFollowsTheOrderOfTheLibrary() {
        for (level in Level.entries) {
            val own = data.lessons.filter { it.level == level }.map { it.id }
            fun path(share: (Lesson) -> Float): List<String> {
                val seen = mutableSetOf<String>()
                return List(own.size) { Lessons.suggest(data.lessons, level, seen, share, limit = 1).single().id.also { seen += it } }
            }
            assertEquals(own, path { 0f })
            assertEquals(own, path { 1f })
        }
        val b1 = data.lessons.filter { it.level == Level.B1 }
        val late = b1.last { lesson -> b1.none { it.id in lesson.after } }
        val place = Lessons.suggest(data.lessons, Level.B1, emptySet(), { if (it == late) 0.5f else 0f }, limit = b1.size).indexOf(late)
        assertTrue(place in 1 until b1.indexOf(late), "$place")
    }

    @Test
    fun prerequisitesPointToEarlierLessons() {
        val lessons = data.lessons
        val position = lessons.withIndex().associate { it.value.id to it.index }
        lessons.forEach { l ->
            l.after.forEach { id ->
                val at = position[id]
                assertTrue(at != null, "${l.id}: prerequisite $id is not a lesson")
                assertTrue(at < position.getValue(l.id), "${l.id}: prerequisite $id comes later in the library")
            }
        }
    }

    @Test
    fun aTenseLeadsToTheLessonThatIsAboutIt() {
        fun lesson(tense: VerbTense) = Lessons.teaching(tense, data.lessons)?.id
        assertEquals("a1-verbs", lesson(VerbTense.Present))
        assertEquals("a2-weekend", lesson(VerbTense.PasseCompose))
        assertEquals("b1-childhood", lesson(VerbTense.Imparfait))
        assertEquals("b1-advice", lesson(VerbTense.Conditionnel))
        assertEquals("b1-subjunctive", lesson(VerbTense.Subjonctif))
        assertNull(Lessons.teaching(VerbTense.Present, emptyList()))
    }
}
