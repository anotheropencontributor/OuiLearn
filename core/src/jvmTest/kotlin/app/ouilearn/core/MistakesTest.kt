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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.near
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.text.GrammarWords
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class MistakesTest {
    private val file = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck/mistakes.json") }
        .first { it.isFile }
    private val data = Mistakes.parse(file.readText())

    private fun bundled(name: String): String = File(file.parentFile, name).readText()

    @Test
    fun aMixKeepsNearTheLevel() {
        for (level in Level.entries) {
            val mixed = Mistakes.toMix(data.mistakes, level)
            assertTrue(mixed.all { it.level in level.near })
            assertTrue(mixed.sumOf { it.drills.size } >= 36, "$level has too few questions for a few mixes")
        }
        val easy = data.mistakes.filter { it.level == Level.A1 }
        assertEquals(easy, Mistakes.toMix(easy, Level.C2))
    }

    @Test
    fun anotherMixBringsQuestionsNotAskedYet() {
        for (level in Level.entries) {
            val asked = ArrayList<String>()
            val all = Mistakes.drills(Mistakes.toMix(data.mistakes, level)).size
            repeat(6) { round ->
                val mix = Mistakes.mix(data.mistakes, level, asked, 12, Random(round))
                assertEquals(12, mix.map { it.key }.toSet().size, "$level")
                assertTrue(mix.all { it.mistake.level in level.near })
                assertEquals(minOf(12, all - asked.toSet().size), mix.count { it.key !in asked }, "$level repeats a question too soon")
                if (round == 0) assertEquals(12, mix.map { it.mistake.id }.toSet().size, "$level asks about one mistake twice")
                asked += mix.map { it.key }
            }
        }
    }

    @Test
    fun bundledMistakesAreWellFormed() {
        val categories = data.categories.map { it.id }.toSet()
        assertEquals(data.mistakes.size, data.mistakes.map { it.id }.toSet().size, "duplicate mistake ids")
        data.mistakes.forEach { m ->
            assertTrue(m.category in categories, "${m.id}: unknown category ${m.category}")
            assertTrue(m.drills.size >= 2, "${m.id}: needs at least two drills")
            assertTrue(m.explanation.isNotBlank() && m.summary.isNotBlank(), "${m.id}: missing text")
            m.examples.forEach { assertTrue(it.wrong != it.right, "${m.id}: example shows no change") }
            m.drills.forEach { d ->
                assertTrue(!d.why.isNullOrBlank(), "${m.id}: drill '${d.prompt}' doesn't explain why")
                if (d.isChoice) {
                    assertTrue(d.answer in d.choices, "${m.id}: answer '${d.answer}' is not one of the choices")
                    assertEquals(d.choices.size, d.choices.toSet().size, "${m.id}: repeated choice")
                }
            }
        }
        categories.forEach { c -> assertTrue(data.mistakes.any { it.category == c }, "category $c is empty") }
    }

    @Test
    fun onlyAQuestionInItsOwnWordsGoesWithoutALine() {
        val bare = data.mistakes.flatMap { it.drills }.filter { it.isChoice && !it.saysInFrench && Lessons.GAP !in it.prompt && !it.answerInEnglish }
        assertTrue(bare.isNotEmpty())
        assertEquals(emptyList(), bare.map { it.prompt }.filterNot { it.endsWith("?") })
        val said = data.mistakes.first { it.id == "places" }.drills.filter { it.isChoice }
        assertTrue(said.any { it.prompt == "in Japan" && it.saysInFrench })
        // Typed ones are all English to say in French.
        assertEquals(emptyList(), data.mistakes.flatMap { it.drills }.filter { !it.isChoice && !it.saysInFrench && Lessons.GAP !in it.prompt }.map { it.prompt })
    }

    /** A word's page leads to the mistakes about it, so an id with no card would hide one without a sign. */
    @Test
    fun theWordsOfAMistakeExist() {
        val cards = listOf("core.json", "frequency.json", "topics.json")
            .flatMap { DeckParser.parse(bundled(it)).entries }.filterNot { it.unlisted }.mapTo(HashSet()) { it.id }
        val grammar = GrammarWords.parse(bundled("grammar.json")).mapTo(HashSet()) { it.term }
        for (m in data.mistakes) {
            assertEquals(emptyList(), m.words.filterNot { it in cards }, m.id)
            assertEquals(emptyList(), m.grammarWords.filterNot { it in grammar }, m.id)
            assertEquals(m.words.size, m.words.toSet().size, "${m.id}: repeated word")
        }
        assertTrue(data.mistakes.count { it.words.isNotEmpty() || it.grammarWords.isNotEmpty() } >= 100)
    }

    @Test
    fun typedAnswersIgnorePunctuationAndCase() {
        val drill = Drill(prompt = "How old are you?", answer = "Quel âge avez-vous ?", accept = listOf("Vous avez quel âge ?"))
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "quel âge avez-vous?"))
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "Quel âge avez vous"))
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "vous avez quel âge"))
        assertEquals(DrillResult.AccentSlip, Mistakes.check(drill, "quel age avez-vous"))
        assertEquals(DrillResult.Wrong, Mistakes.check(drill, "quel âge es-tu"))
    }

    @Test
    fun apostrophesMatch() {
        val drill = Drill(prompt = "", answer = "J'ai fini mes devoirs.")
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "J’ai fini mes devoirs"))
    }

    @Test
    fun ellipsisIsIgnored() {
        val drill = Drill(prompt = "", answer = "Dans l'attente de votre réponse…")
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "Dans l'attente de votre réponse"))
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "Dans l'attente de votre réponse..."))
    }

    @Test
    fun figuresMayTouchTheirUnit() {
        assertEquals(DrillResult.Correct, Mistakes.check(Drill(prompt = "", answer = "Il est 15 h."), "il est 15h"))
        assertEquals(DrillResult.Correct, Mistakes.check(Drill(prompt = "", answer = "Il est 3 h 50."), "il est 3h50"))
        fun check(answer: String, typed: String) = Mistakes.check(Drill(prompt = "", answer = answer), typed)
        assertEquals(DrillResult.Correct, check("Le train part à 8 h 30.", "Le train part à 8:30"))
        assertEquals(DrillResult.Wrong, check("Le train part à 8 h 30.", "Le train part à 8:35"))
        assertEquals(DrillResult.Correct, check("Il y a 1 000 places.", "Il y a 1000 places."))
        assertEquals(DrillResult.Correct, check("Il y a 1000 places.", "Il y a 1\u202F000 places."))
        // As English and others write it.
        assertEquals(DrillResult.Correct, check("Il y a 1 000 places.", "Il y a 1,000 places."))
        assertEquals(DrillResult.Correct, check("Il y a 1 000 000 de places.", "Il y a 1.000.000 de places."))
        assertEquals(DrillResult.Wrong, check("Il y a 1 000 places.", "Il y a 100 places."))
        assertEquals(DrillResult.Wrong, check("Il y en a 3, 100 au plus.", "Il y en a 3100 au plus."))
        assertEquals(DrillResult.Correct, Mistakes.check(Drill(prompt = "", answer = "Les prix ont augmenté de 5 %."), "Les prix ont augmenté de 5%."))
        assertEquals(DrillResult.Wrong, Mistakes.check(Drill(prompt = "", answer = "Il est 3 h."), "il est 4h"))
        assertEquals(DrillResult.Wrong, Mistakes.check(Drill(prompt = "", answer = "J'ai 3 heures."), "j'ai 3 h"))
    }

    @Test
    fun anAnswerTypedOrPastedAnyWayIsRight() {
        val drill = Drill(prompt = "", answer = "J'ai hâte !")
        for (typed in listOf("J‘ai hâte", "Jʼai hâte !", "J' ai hâte !", "J’ ai hâte", "J'ai ha\u0302te !", "J'ai hâte\u202F!", "J'ai\u2009hâte", "\uFEFFJ'ai hâte\u200B")) {
            assertEquals(DrillResult.Correct, Mistakes.check(drill, typed), "for « $typed »")
        }
        assertEquals(DrillResult.Correct, Mistakes.check(Drill(prompt = "", answer = "Écoute-moi !"), "E\u0301coute\u2011moi"))
    }

    @Test
    fun anAccentThatMakesAnotherWordIsWrong() {
        // The Common mistake « ou / où » is about that accent, as « a » for « à » is in study.
        val where = Drill(prompt = "Where are you going?", answer = "Où est-ce que tu vas ?")
        assertEquals(DrillResult.Wrong, Mistakes.check(where, "Ou est-ce que tu vas ?"))
        assertEquals(DrillResult.Correct, Mistakes.check(where, "où est-ce que tu vas"))
        val station = Drill(prompt = "", answer = "Je vais à la gare.")
        assertEquals(DrillResult.Wrong, Mistakes.check(station, "Je vais a la gare."))
    }

    @Test
    fun strictAccentsCountAMissingAccentAsWrong() {
        val drill = Drill(prompt = "How old are you?", answer = "Quel âge avez-vous ?")
        assertEquals(DrillResult.Wrong, Mistakes.check(drill, "quel age avez-vous", strictAccents = true))
        assertEquals(DrillResult.Correct, Mistakes.check(drill, "quel âge avez-vous", strictAccents = true))
        // « oe » for « œ » isn't a missing accent: most keyboards have no « œ ».
        val sisters = Drill(prompt = "", answer = "J'ai deux sœurs.")
        assertEquals(DrillResult.AccentSlip, Mistakes.check(sisters, "j'ai deux soeurs", strictAccents = true))
        // A spelling of the 1990 reform is right either way.
        assertEquals(DrillResult.Correct, Mistakes.check(Drill(prompt = "", answer = "Je connais la boîte."), "je connais la boite", strictAccents = true))
    }

    @Test
    fun onlyAQuestionAboutAMeaningIsAnsweredInEnglish() {
        assertTrue(Drill(prompt = "« Cette route est large » means…", answer = "This road is wide.").answerInEnglish)
        assertFalse(Drill(prompt = "Which means you still work there?", answer = "Je travaille chez eux depuis cinq ans.").answerInEnglish)
        assertFalse(Drill(prompt = "in Japan", answer = "au Japon").answerInEnglish)
    }
}
