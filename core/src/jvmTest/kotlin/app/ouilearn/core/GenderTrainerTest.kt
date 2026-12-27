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

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GenderTrainerTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val file = GenderTrainer.parse(File(dir, "gender.json").readText())
    private val entries = DeckParser.parseIndex(File(dir, "index.json").readText())
        .flatMap { DeckParser.parse(File(dir, it.file).readText()).entries }
    private val nouns = entries
        // « chanteur » is masculine, though its card also shows « chanteuse ».
        .map { if (it.feminine.isNotEmpty() && it.gender == Gender.Both) it.copy(gender = it.genderOf(it.term)) else it }
        .filter { it.type == EntryType.Word && (it.gender == Gender.Masculine || it.gender == Gender.Feminine) }

    private val f = NounGender.Feminine
    private val m = NounGender.Masculine

    @Test
    fun endingsPointToAGender() {
        assertEquals("ion", GenderTrainer.hint(file, "information", f)?.rule?.ending)
        assertEquals("ment", GenderTrainer.hint(file, "gouvernement", m)?.rule?.ending)
        assertEquals("ion", GenderTrainer.hint(file, "station-service", f)?.rule?.ending)
        assertNull(GenderTrainer.hint(file, "table", f))
    }

    @Test
    fun compoundsGoByTheNounThatDecides() {
        assertEquals("ée", GenderTrainer.hint(file, "arrière-pensée", f)?.rule?.ending)
        assertEquals("ille", GenderTrainer.hint(file, "belle-famille", f)?.rule?.ending)
        assertEquals("ence", GenderTrainer.hint(file, "non-violence", f)?.rule?.ending)
        assertEquals("ure", GenderTrainer.hint(file, "demi-heure", f)?.rule?.ending)
        assertNull(GenderTrainer.hint(file, "sage-femme", f))
        assertNull(GenderTrainer.hint(file, "mi-temps", f))
        assertNull(GenderTrainer.hint(file, "semi-remorque", m))
        assertEquals("in", GenderTrainer.hint(file, "main-d'œuvre", f)?.rule?.ending)
        assertTrue(GenderTrainer.isVerbCompound("porte-monnaie"))
        assertNull(GenderTrainer.hint(file, "lance-pierre", m))
        assertFalse(GenderTrainer.isVerbCompound("station-service"))
        assertFalse(GenderTrainer.isVerbCompound("porte"))
    }

    /** Le or la says a verb and a noun make a masculine noun; la garde-robe is the one it calls an exception. */
    @Test
    fun verbCompoundsInTheDecksAreMasculine() {
        val feminine = nouns.filter { GenderTrainer.isVerbCompound(it.term) && it.gender == Gender.Feminine }.map { it.term }.toSet()
        assertEquals(setOf("garde-robe"), feminine)
        assertTrue(nouns.count { GenderTrainer.isVerbCompound(it.term) } >= 50)
    }

    @Test
    fun nounsSpelledLikeAnotherWordAreAskedUnlessTheyNameAPerson() {
        val variable = variableAdjectives()
        fun asked(id: String) = GenderTrainer.asks(entries.first { it.id == id }, Region.France, variable)
        // Spelled like an adjective, a verb, or an adverb, but only one gender: la rose, le dîner, le bien.
        // Le plan and le feu name a thing, though plan and feu are adjectives with a feminine too.
        for (id in listOf("lx-rose-noun", "lx-vache-noun", "lx-fin-noun", "lx-diner-noun", "lx-bien-noun", "oasis", "icone", "lx-plan-noun", "lx-feu-noun", "lx-decollete-noun")) {
            assertTrue(asked(id), "$id should be asked")
        }
        // Un ouvrier, une ouvrière; un serveur, une serveuse: no single answer. Interview and sitcom take either
        // gender. Le peu and le tout are grammar words first, and la reum is verlan.
        for (id in listOf("lx-ouvrier-noun", "lx-blond-noun", "interview", "lx-peu-noun", "lx-tout-noun", "fr-reum", "lx-serveur-noun", "lx-temoin-noun",
            "lx-sitcom-noun")) {
            assertFalse(asked(id), "$id should not be asked")
        }
    }

    /** Every rule but -eur, whose note says what the meaning decides, holds on the nouns Le or la actually asks. */
    @Test
    fun rulesHoldOnTheAskedNouns() {
        val variable = variableAdjectives()
        for (region in listOf(Region.France, Region.Quebec)) {
            // A noun counts once, not again in each noun of several words it starts: la crème, la crème solaire.
            val nouns = entries.filter { !it.unlisted && GenderTrainer.asks(it, region, variable) }.distinctBy { it.term.substringBefore(' ') to it.gender }
            val byRule = nouns.mapNotNull { e ->
                val g = if (e.gender == Gender.Masculine) m else f
                GenderTrainer.hint(file, e.term, g)?.let { it.rule.ending to it.follows }
            }.groupBy({ it.first }, { it.second })
            for (rule in file.endings.filter { it.ending != "eur" }) {
                val follows = byRule[rule.ending].orEmpty()
                val share = follows.count { it }.toDouble() / follows.size
                val floor = if (rule.strength == Strength.Always) 0.97 else 0.85
                assertTrue(share >= floor, "$region: -${rule.ending} holds for ${"%.2f".format(share)} of ${follows.size} nouns, below $floor")
            }
        }
    }

    private fun variableAdjectives() = entries.filter { it.type == EntryType.Word && it.gender == null && it.feminine.isNotEmpty() }.map { it.term }.toSet()

    @Test
    fun exceptionsAreMarked() {
        val peau = GenderTrainer.hint(file, "peau", f)
        assertEquals("eau", peau?.rule?.ending)
        assertFalse(peau!!.follows)
        assertTrue(GenderTrainer.hint(file, "bateau", m)!!.follows)
    }

    /** Le or la shows an ending a day, and a rule for a handful of words isn't worth one. */
    @Test
    fun theEndingOfTheDayIsOneManyNounsHave() {
        val nouns = entries.filter { it.type == EntryType.Word && it.gender != null }.map { it.term }
        val count = nouns.groupingBy { noun -> file.byLength.firstOrNull { noun.endsWith(it.ending) }?.ending }.eachCount()
        val rare = GenderTrainer.COMMON_ENDINGS.filter { (count[it] ?: 0) < 50 }
        assertEquals(emptyList(), rare, "too few nouns have these endings")
        val shown = GenderTrainer.COMMON_ENDINGS.indices.map { GenderTrainer.endingOfTheDay(file, it.toLong())!! }
        assertEquals(GenderTrainer.COMMON_ENDINGS, shown.map { it.ending })
        assertTrue(shown.all { it.exceptions.isNotEmpty() })
    }

    @Test
    fun articlesStayAudible() {
        assertEquals("la table", GenderTrainer.withArticle("table", f))
        assertEquals("le livre", GenderTrainer.withArticle("livre", m))
        assertEquals("un arbre", GenderTrainer.withArticle("arbre", m))
        assertEquals("une heure", GenderTrainer.withArticle("heure", f))
        // y doesn't take l': le yaourt, not l'yaourt.
        assertEquals("le yaourt", GenderTrainer.withArticle("yaourt", m))
        assertEquals("un œuf", GenderTrainer.withArticle("œuf", m))
    }

    /** The strengths promised in the lesson must hold on the words the app actually ships. */
    @Test
    fun rulesHoldOnTheBundledNouns() {
        // A noun counts once, not again in each noun of several words it starts: la crème, la crème sure.
        val byRule = nouns.distinctBy { it.term.substringBefore(' ') to it.gender }.mapNotNull { e ->
            val g = if (e.gender == Gender.Masculine) m else f
            GenderTrainer.hint(file, e.term, g)?.let { it.rule.ending to it.follows }
        }.groupBy({ it.first }, { it.second })
        for (rule in file.endings) {
            val follows = byRule[rule.ending].orEmpty()
            assertTrue(follows.size >= 5, "-${rule.ending} matches only ${follows.size} bundled nouns")
            val share = follows.count { it }.toDouble() / follows.size
            val floor = if (rule.strength == Strength.Always) 0.97 else 0.85
            assertTrue(share >= floor, "-${rule.ending} holds for ${"%.2f".format(share)} of ${follows.size} nouns, below $floor")
        }
    }

    @Test
    fun lessonContentIsConsistent() {
        val deckGender = nouns.associate { it.term to (if (it.gender == Gender.Masculine) m else f) }
        for (rule in file.endings) {
            for (example in rule.examples) {
                val hint = GenderTrainer.hint(file, example, rule.gender)
                assertEquals(rule.ending, hint?.rule?.ending, "$example is listed under -${rule.ending}")
                deckGender[example]?.let { assertEquals(rule.gender, it, "$example has another gender in the deck") }
            }
            for (x in rule.exceptions) {
                assertTrue(x.gender != rule.gender, "${x.term} is listed as an exception to -${rule.ending} but follows it")
                assertEquals(rule.ending, GenderTrainer.hint(file, x.term, x.gender)?.rule?.ending, "${x.term} is filed under the wrong ending")
                deckGender[x.term]?.let { assertEquals(x.gender, it, "${x.term} has another gender in the deck") }
                assertTrue(x.en.isNotBlank() && x.fr.isNotBlank(), "${x.term} needs both meanings")
            }
        }
        assertTrue(file.doubles.size >= 8)
    }

    @Test
    fun theEurRuleSaysWhatTheMeaningDecides() {
        // Counting alone misleads here: up to B1 the feminine nouns in -eur are nearly as many as the masculine.
        val eur = file.endings.first { it.ending == "eur" }
        val note = eur.note ?: error("-eur has no note")
        val deckGender = nouns.associate { it.term to (if (it.gender == Gender.Masculine) m else f) }
        for (text in listOf(note.en, note.fr)) {
            for ((article, term) in Regex("""\b(le|la) (\p{L}+eur)\b""").findAll(text).map { it.groupValues[1] to it.groupValues[2] }) {
                assertEquals(if (article == "le") m else f, deckGender.getValue(term), "$article $term in the note")
            }
            assertTrue("l’honneur" in text)
        }
        assertEquals(m, deckGender["honneur"])
        // la hauteur and the like are listed under -teur, which takes them first.
        val listed = (eur.exceptions + file.endings.first { it.ending == "teur" }.exceptions).map { it.term }
        val missing = nouns.filter { it.term.endsWith("eur") && it.gender == Gender.Feminine && it.level <= Level.B1 && ' ' !in it.term && !it.unlisted && !Articles.takesDefinite(it) }
            .map { it.term }.distinct() - listed.toSet()
        assertEquals(emptyList(), missing, "everyday feminine nouns in -eur that the lesson doesn't list")
    }

    @Test
    fun frenchCluesDoNotGiveTheGenderAway() {
        // The clue shows before the learner picks le or la, so it can't start with an article or
        // point at the word with « elle ».
        val giveaway = Regex("^(un|une|le|la|les|l['’])\\b|\\belles?\\b", RegexOption.IGNORE_CASE)
        val clues = file.endings.flatMap { rule -> rule.exceptions.map { it.term to it.fr } } +
            file.doubles.flatMap { listOf(it.term to it.masculine.fr, it.term to it.feminine.fr) }
        for ((term, clue) in clues) {
            assertFalse(giveaway.containsMatchIn(clue), "$term: the clue « $clue » hints at the gender")
        }
    }

    /** Exceptions at C1 and C2 carry their level, so a beginner's lesson and rounds leave them out. */
    @Test
    fun advancedExceptionsCarryTheirLevel() {
        val levels = nouns.groupBy { it.term }.mapValues { (_, cards) -> cards.minOf { it.level } }
        for (x in file.endings.flatMap { it.exceptions }) {
            val level = levels[x.term] ?: continue
            if (level >= Level.C1) assertEquals(level, x.level, "${x.term} is $level in the deck")
            else assertNull(x.level, "${x.term} is $level in the deck, so it is a common exception")
        }
        fun exceptions(advanced: Boolean) = GenderTrainer.specials(file.withExceptions(advanced), english = true)
            .filter { it.kind == GenderQuestion.Kind.Exception }.map { it.term }
        assertTrue("trampoline" in exceptions(advanced = true))
        assertFalse("trampoline" in exceptions(advanced = false))
        assertTrue("plage" in exceptions(advanced = false))
    }

    @Test
    fun aRoundMixesExceptionsDoublesAndMissedWords() {
        val pool = (1..500).map { GenderQuestion("w$it", "mot$it", if (it % 2 == 0) m else f, "word $it") }
        val missed = setOf("w400", "w401", "w402")
        val round = GenderTrainer.round(file, pool, missed, 20, Random(1))
        assertEquals(20, round.size)
        assertEquals(20, round.map { it.id }.toSet().size)
        assertTrue(missed.all { id -> round.any { it.id == id } })
        assertEquals(4, round.count { it.kind == GenderQuestion.Kind.Exception })
        assertEquals(2, round.count { it.kind == GenderQuestion.Kind.Double })
        assertTrue(GenderTrainer.round(file, emptyList(), emptySet(), 20, Random(1)).size in 1..20)
    }

    @Test
    fun aRoundAsksAWordThatIsAnExceptionAndADoubleOnlyAsOne() {
        repeat(300) { seed ->
            val round = GenderTrainer.round(file, emptyList(), emptySet(), 20, Random(seed))
            val exceptions = round.filter { it.kind == GenderQuestion.Kind.Exception }.map { it.term }.toSet()
            assertTrue(round.none { it.kind == GenderQuestion.Kind.Double && it.term in exceptions }, "seed $seed")
        }
    }

    @Test
    fun aLevelWidensTheRoundBeyondTheMostFrequentWords() {
        val pool = (1..3000).map { GenderQuestion("w$it", "mot$it", m, "word $it", level = if (it <= 2000) Level.B1 else Level.C2) }
        fun index(q: GenderQuestion) = q.id.removePrefix("w").toIntOrNull()
        val narrow = GenderTrainer.round(file, pool, emptySet(), 20, Random(2)).mapNotNull(::index)
        assertTrue(narrow.all { it <= 200 }, "without a level, only the most frequent words: $narrow")
        val wide = GenderTrainer.round(file, pool, emptySet(), 20, Random(2), upTo = Level.B1).mapNotNull(::index)
        assertTrue(wide.any { it > 200 }, "with a level, less common words too: $wide")
        assertTrue(wide.all { it <= 2000 }, "but none above the level: $wide")
    }
}
