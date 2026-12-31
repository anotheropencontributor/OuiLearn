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

import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.TensesBeside
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExample
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhrasePool
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.practice.Aside
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.SmallWords
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LevelMixTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck") }.first { it.isDirectory }
    private fun bundled(name: String) = File(dir, name).readText()
    private val mixing = listOf(Level.B1, Level.B2)

    /** What every mixed round keeps to: where the others stand, how many there are, and that each says its own level. */
    private fun <T> check(rounds: List<List<Mixed<T>>>, level: Level, size: Int, done: Boolean = false, sides: Set<Boolean> = setOf(true, false), levelOf: (T) -> Level?) {
        for (round in rounds) {
            assertEquals(size, round.size)
            assertEquals(size, round.map { it.question }.toSet().size, "a question twice")
            val others = round.indices.filter { round[it].aside != null }
            assertTrue(0 !in others && size - 1 !in others, "$others of $size")
            assertTrue(others.zipWithNext().all { (a, b) -> b > a + 1 }, "$others side by side")
            round.forEach { (question, aside) ->
                val own = levelOf(question) ?: return@forEach
                assertEquals(LevelMix.aside(own, level), aside, "$question")
            }
        }
        val share = rounds.flatten().count { it.aside != null }.toDouble() / (rounds.size * size)
        assertEquals(if (done) 0.3 else 0.1, share, 0.03, "the share of other levels")
        assertEquals(sides, rounds.flatten().mapNotNull { it.aside?.harder }.toSet(), "harder ones, and easier ones")
    }

    @Test
    fun onlyB1AndB2AreMixed() = assertEquals(mixing, Level.entries.filter(LevelMix::appliesTo))

    @Test
    fun aRoundHasOneInTenAndThreeOnceTheLevelIsDone() {
        assertEquals(setOf(1), (0..99).map { LevelMix.places(10, done = false, Random(it)).size }.toSet())
        assertEquals(setOf(2), (0..99).map { LevelMix.places(20, done = false, Random(it)).size }.toSet())
        assertEquals(setOf(3), (0..99).map { LevelMix.places(10, done = true, Random(it)).size }.toSet())
        assertTrue((0..99).all { LevelMix.places(2, done = true, Random(it)).isEmpty() })
        val harder = (0..99).flatMap { LevelMix.places(10, done = true, Random(it)).values }
        assertEquals(200, harder.count { it }, "two in three are harder once the level is done")
        // A round of three stories can't have a tenth of one.
        assertEquals(0.3, (0..1999).count { LevelMix.places(3, done = false, Random(it)).isNotEmpty() } / 2000.0, 0.04)
    }

    @Test
    fun aLevelWithTooFewIsFilledUp() {
        val round = LevelMix.round(listOf("a", "b", "c"), List(9) { "easy$it" }, List(9) { "hard$it" }, Level.B2, 10, done = false, Random(1))
        assertEquals(10, round.map { it.question }.toSet().size)
        assertEquals(listOf("a", "b", "c"), round.filter { it.aside == null }.map { it.question }.sorted())
        val alone = LevelMix.round(listOf("a", "b", "c", "d"), emptyList(), emptyList(), Level.B1, 10, done = true, Random(1))
        assertEquals(setOf("a", "b", "c", "d"), alone.map { it.question }.toSet())
        assertTrue(LevelMix.round(emptyList<String>(), emptyList(), emptyList(), Level.B1, 10, done = false, Random(1)).isEmpty())
    }

    @Test
    fun aRoundIsKeptAsText() {
        val round = listOf(Mixed("a:Je vais ___ Lyon."), Mixed("b", Aside(true, Level.C1)), Mixed("c", Aside(false, Level.A2)))
        assertEquals(round, Mixed.read(Mixed.write(round)))
        assertEquals("a:Je vais ___ Lyon.", Mixed.read("a:Je vais ___ Lyon.").single().question)
        assertTrue(Mixed.read("").isEmpty())
    }

    @Test
    fun aHarderQuestionNeverFollowsAMiss() {
        val round = Round(5, comeBackAfter = 3)
        assertEquals(1, round.answer(true).next(setOf(1)).current)
        val after = round.answer(false).next(setOf(1))
        assertEquals(listOf(0, 2, 1, 3, 0, 4), after.order)
        // It waits again after another miss, also one of a question that came back.
        assertEquals(listOf(0, 2, 3, 1, 0, 2, 4), after.answer(false).next(setOf(1)).order)
        // What the learner counted as right isn't a miss.
        assertEquals(1, round.answer(false).overrule().next(setOf(1)).current)
        // At the end only the one just missed may be left, and that would come back at once.
        assertEquals(1, Round(2, Round.AT_THE_END).answer(false).next(setOf(1)).current)
        // Nor does it come to stand beside another harder one.
        assertEquals(listOf(0, 2, 3, 4, 1, 5, 0), Round(6, Round.AT_THE_END).answer(false).next(setOf(1, 3)).order)
        assertEquals(listOf(0, 1, 2), Round(3).answer(false).next().order)
    }

    @Test
    fun whateverIsAnsweredEveryQuestionIsAskedOnceAndAHarderOneFollowsNoMiss() {
        repeat(500) { seed ->
            val random = Random(seed)
            val harder = LevelMix.places(10, done = seed % 2 == 0, random).filterValues { it }.keys
            var round = Round(10, if (seed % 3 == 0) Round.AT_THE_END else 3)
            val asked = ArrayList<Int>()
            while (!round.done) {
                val now = round.current!!
                val repeated = round.isRepeat
                assertEquals(now in asked, repeated)
                asked += now
                val right = random.nextInt(3) > 0
                round = round.answer(right).next(harder)
                val left = round.order.drop(round.index)
                if (!right && round.current in harder) assertTrue(left.all { it in harder || it == now }, "$left after $now")
            }
            assertEquals((0..9).toList(), asked.distinct().sorted())
            assertEquals(10 + round.missed.size, asked.size)
        }
    }

    @Test
    fun smallWordsMixesLevels() {
        val words = SmallWords(SmallWords.parse(bundled("small_words.json")), PlaceTrainer.parse(bundled("places.json")).places)
        fun levelOf(question: SmallWordQuestion) = when (question) {
            is SmallWordQuestion.OfCountry -> question.place.place.level
            is SmallWordQuestion.OfSentence -> question.row.level
            is SmallWordQuestion.ToOrder -> question.row.level
        }
        for (level in mixing) {
            for (groups in listOf(WordGroup.startingAt(level), WordGroup.upTo(level), setOf(WordGroup.CountriesIn, WordGroup.CountriesFrom))) {
                val choices = groups.map(::WordChoice)
                // No country is at C1.
                val sides = if (level == Level.B2 && groups.size == 2) setOf(false) else setOf(true, false)
                for (done in listOf(false, true)) {
                    check(List(60) { words.mixed(choices, level, 10, Random(it), emptyList(), done) }, level, 10, done, sides, ::levelOf)
                }
            }
            val choices = WordGroup.startingAt(level).map(::WordChoice)
            val asked = LinkedHashSet<String>()
            var rounds = 0
            while (!words.hasAskedAll(choices, level, asked)) {
                assertTrue(rounds++ < 60, "round after round and the level isn't done: ${asked.size}")
                asked += words.mixed(choices, level, 10, Random(rounds), asked.toList(), done = false).map { it.question.key }
            }
            assertTrue(rounds > 5, "$rounds")
        }
        // A country counts once it was asked about, going there or coming from there.
        val countries = listOf(WordChoice(WordGroup.CountriesIn), WordChoice(WordGroup.CountriesFrom))
        val asked = LinkedHashSet<String>()
        assertTrue(!words.hasAskedAll(countries, Level.B1, asked))
        var rounds = 0
        while (!words.hasAskedAll(countries, Level.B1, asked)) {
            assertTrue(rounds++ < 20, "round after round and the countries aren't done: ${asked.size}")
            val now = words.mixed(countries, Level.B1, 10, Random(rounds), asked.toList(), done = false).map { it.question.key }
            asked -= now.toSet()
            asked += now
        }
    }

    @Test
    fun commonMistakesMixesLevels() {
        val mistakes = Mistakes.parse(bundled("mistakes.json")).mistakes
        for (level in mixing) {
            check(List(200) { Mistakes.mixed(mistakes, level, emptyList(), 12, done = false, Random(it)) }, level, 12) { it.mistake.level }
            val all = Mistakes.drills(mistakes.filter { it.level == level }).map { it.key }
            check(List(200) { Mistakes.mixed(mistakes, level, all, 12, done = false, Random(it)) }, level, 12, done = true) { it.mistake.level }
        }
    }

    @Test
    fun leOrLaMixesLevels() {
        val file = GenderTrainer.parse(bundled("gender.json")).withExceptions(advanced = false)
        val nouns = DeckParser.parseIndex(bundled("index.json"))
            .flatMap { DeckParser.parse(File(dir, it.file).readText()).entries }
            .filter { it.type == EntryType.Word && it.gender in setOf(Gender.Masculine, Gender.Feminine) }
        val pool = nouns.map { GenderQuestion(it.id, it.term, if (it.gender == Gender.Masculine) NounGender.Masculine else NounGender.Feminine, "", level = it.level) }
        val levels = pool.reversed().associate { (it.term to it.gender) to it.level!! }
        fun levelOf(q: GenderQuestion) = when (q.kind) {
            GenderQuestion.Kind.Double -> null
            GenderQuestion.Kind.Exception -> levels[q.term to q.gender]
            else -> q.level
        }
        for (level in mixing) for (done in listOf(false, true)) {
            check(List(60) { GenderTrainer.mixed(file, pool, emptySet(), 20, Random(it), true, level, levels, done) }, level, 20, done, levelOf = ::levelOf)
        }
        // A noun missed before comes back whatever its level, marked only where it is a harder one.
        val easy = pool.first { it.level == Level.A1 }
        val hard = pool.first { it.level == Level.C1 }
        repeat(20) { seed ->
            val round = GenderTrainer.mixed(file, pool, setOf(easy.id, hard.id), 20, Random(seed), true, Level.B2, levels, done = false)
            assertNull(round.single { it.question.id == easy.id }.aside)
            assertEquals(Aside(true, Level.C1), round.single { it.question.id == hard.id }.aside)
        }
        // Many missed above the level don't make the round any harder: they take the places the harder ones have.
        val many = pool.filter { it.level!! > Level.B1 }.shuffled(Random(1)).take(40).associateBy { it.id }
        for (done in listOf(false, true)) {
            val rounds = List(60) { GenderTrainer.mixed(file, pool, many.keys, 20, Random(it), true, Level.B1, levels, done) }
            check(rounds, Level.B1, 20, done, levelOf = ::levelOf)
            assertTrue(rounds.flatten().filter { it.aside?.harder == true }.all { it.question.id in many }, "those missed before come first")
        }
        // A level the learner has unticked in Settings stays out, its exceptions included.
        val ticked = setOf(Level.B1, Level.B2)
        val own = List(60) { GenderTrainer.mixed(file, pool.filter { it.level in ticked }, emptySet(), 20, Random(it), true, Level.B1, levels, done = false, ticked) }
        check(own, Level.B1, 20, sides = setOf(true), levelOf = ::levelOf)
    }

    @Test
    fun phrasesMixLevels() {
        val items = Level.entries.flatMap { level ->
            List(40) { PhraseItem("$level$it", "mot $level $it", listOf("word $level $it"), level) }
        }
        val exercises = setOf(PhraseExercise.Meaning, PhraseExercise.InFrench)
        for (level in mixing) {
            val pool = PhrasePool(items, setOf(LevelMix.easier(level), level, LevelMix.harder(level)))
            val drill = pool.drill(exercises, typeGaps = true)
            check(List(60) { pool.mixed(drill, level, 10, done = false, Random(it)) }, level, 10) { it.item.level }
        }
        val gaps = Level.entries.flatMap { level ->
            List(10) { PhraseItem("$level$it", "mot$level$it", listOf("word $level $it"), level, examples = listOf(PhraseExample("Un mot$level$it ici.", "A word here.", 3, 3 + "mot$level$it".length))) }
        }
        val pool = PhrasePool(gaps, setOf(Level.B1, Level.B2, Level.C1))
        val mixed = List(20) { pool.mixed(pool.drill(setOf(PhraseExercise.Gap), typeGaps = true, typeUpTo = Level.B2), Level.B2, 10, done = true, Random(it)) }.flatten()
        assertTrue(mixed.any { it.aside?.harder == true })
        for (one in mixed) assertEquals(one.aside?.harder != true, one.question.typed, "a harder gap is chosen")
        val all = Level.entries.toSet()
        assertEquals(setOf(Level.B1), PhraseDrill.defaultLevels(Level.B1, all, mixed = true))
        assertEquals(setOf(Level.A1, Level.A2), PhraseDrill.defaultLevels(Level.A2, all, mixed = true))
        assertEquals(setOf(Level.A2), PhraseDrill.defaultLevels(Level.B1, setOf(Level.A2), mixed = true))
    }

    private val verbs = listOf(
        "parler" to "to speak", "finir" to "to finish", "vendre" to "to sell", "aller" to "to go", "faire" to "to do", "prendre" to "to take",
        "venir" to "to come", "voir" to "to see", "mettre" to "to put", "dire" to "to say", "boire" to "to drink", "lire" to "to read",
    ).map { (verb, meaning) -> ConjugationVerb(verb, verb, meaning) }

    @Test
    fun conjugationMixesTenses() {
        assertEquals(setOf(VerbTense.Present, VerbTense.FuturProche, VerbTense.PasseRecent, VerbTense.Imperatif), TensesBeside(Level.B1, false).easier)
        assertEquals(setOf(VerbTense.PasseSimple), TensesBeside(Level.B2, false).harder)
        for (level in mixing) for (done in listOf(false, true)) for (length in listOf(10, 20, null)) {
            val rounds = List(60) { seed ->
                val drill = ConjugationDrill(verbs, ConjugationDrill.defaultTenses(level), ConjugationMode.Conjugate, beside = TensesBeside(level, done))
                var session = ConjugationSession(drill, Random(seed), length)
                List(length ?: 20) {
                    val asked = session.next()!!
                    session.record(asked, correct = true)
                    // Android closes the app after each question.
                    session = ConjugationSession.restore(drill, session.saved(), Random(seed * 100 + it))!!
                    Mixed(asked.question, drill.beside!!.aside(asked.question.tense))
                }
            }
            val asked = rounds.flatten()
            assertEquals(if (done) 0.3 else 0.1, asked.count { it.aside != null }.toDouble() / asked.size, 0.02)
            assertEquals(setOf(true, false), asked.mapNotNull { it.aside?.harder }.toSet())
            rounds.forEach { round ->
                assertNull(round.first().aside)
                if (length != null) assertNull(round.last().aside)
            }
        }
    }

    @Test
    fun aHarderTenseWaitsWhereTheLastAnswerWasWrong() {
        repeat(200) { seed ->
            val drill = ConjugationDrill(verbs, ConjugationDrill.defaultTenses(Level.B2), ConjugationMode.Conjugate, beside = TensesBeside(Level.B2, done = true))
            val random = Random(seed)
            val session = ConjugationSession(drill, random, 20)
            var missed = false
            var marked = false
            while (true) {
                val asked = session.next() ?: break
                val aside = drill.beside!!.aside(asked.question.tense)
                if (missed && asked.firstTry) assertTrue(aside?.harder != true, "a harder tense after a miss")
                if (asked.firstTry) {
                    assertTrue(!marked || aside == null, "two from another level one after the other")
                    marked = aside != null
                }
                missed = random.nextInt(3) == 0
                session.record(asked, correct = !missed)
            }
            assertEquals(20, session.asked)
        }
    }
}
