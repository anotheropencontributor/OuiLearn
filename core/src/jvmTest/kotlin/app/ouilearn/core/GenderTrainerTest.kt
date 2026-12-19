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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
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
    private val nouns = DeckParser.parseIndex(File(dir, "index.json").readText())
        .flatMap { DeckParser.parse(File(dir, it.file).readText()).entries }
        // « chanteur » is masculine, though its card also shows « chanteuse ».
        .map { if (it.feminine.isNotEmpty() && it.gender == Gender.Both) it.copy(gender = it.genderOf(it.term)) else it }
        .filter { it.type == EntryType.Word && (it.gender == Gender.Masculine || it.gender == Gender.Feminine) }

    private val f = NounGender.Feminine
    private val m = NounGender.Masculine

    @Test
    fun endingsPointToAGender() {
        assertEquals("tion", GenderTrainer.hint(file, "information", f)?.rule?.ending)
        assertEquals("ment", GenderTrainer.hint(file, "gouvernement", m)?.rule?.ending)
        assertEquals("tion", GenderTrainer.hint(file, "station-service", f)?.rule?.ending)
        assertNull(GenderTrainer.hint(file, "table", f))
    }

    @Test
    fun exceptionsAreMarked() {
        val peau = GenderTrainer.hint(file, "peau", f)
        assertEquals("eau", peau?.rule?.ending)
        assertFalse(peau!!.follows)
        assertTrue(GenderTrainer.hint(file, "bateau", m)!!.follows)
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
        val byRule = nouns.mapNotNull { e ->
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
        val listed = eur.exceptions.map { it.term }
        val missing = nouns.filter { it.term.endsWith("eur") && it.gender == Gender.Feminine && it.level <= Level.B1 && ' ' !in it.term && !it.unlisted }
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
