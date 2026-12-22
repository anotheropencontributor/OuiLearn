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

import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.TenseExample
import app.ouilearn.core.conjugation.VerbOfTheDay
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VerbOfTheDayTest {
    private fun verb(infinitive: String) = ConjugationVerb(infinitive, infinitive, "to do")

    @Test
    fun aVerbWithoutSixPersonsIsNeverPicked() {
        val verbs = listOf("falloir", "pleuvoir", "neiger", "venir", "être", "se lever").map(::verb)
        val days = (0L..60L).mapNotNull { VerbOfTheDay.pick(verbs, it)?.infinitive }
        assertEquals(setOf("venir", "être", "se lever"), days.toSet())
        assertNull(VerbOfTheDay.pick(listOf(verb("falloir")), 3))
        assertNull(VerbOfTheDay.pick(emptyList(), 3))
    }

    @Test
    fun eachDayHasAnotherVerbUntilAllHaveHadATurn() {
        val verbs = listOf("parler", "finir", "venir", "prendre", "aller").map(::verb)
        assertEquals(5, (100L..104L).map { VerbOfTheDay.pick(verbs, it) }.toSet().size)
        assertEquals(VerbOfTheDay.pick(verbs, 100), VerbOfTheDay.pick(verbs.reversed(), 105))
    }

    @Test
    fun theTensesAreTheLearnersAndTheTwoSideBySideDiffer() {
        val practised = setOf(VerbTense.Present, VerbTense.PasseCompose, VerbTense.Imperatif)
        assertEquals(setOf(VerbTense.Present, VerbTense.PasseCompose), (0L..5L).map { VerbOfTheDay.tense(practised, it) }.toSet())
        for (tenses in listOf(practised, setOf(VerbTense.Present), setOf(VerbTense.Imparfait), setOf(VerbTense.Imperatif), emptySet())) {
            for (day in 0L..3L) assertNotEquals(VerbOfTheDay.tense(tenses, day), VerbOfTheDay.secondTense(tenses, day))
        }
        assertEquals(VerbTense.Present, VerbOfTheDay.tense(setOf(VerbTense.Imperatif), 4))
    }

    /** Four verbs and four tenses must not keep step, which would show each verb in one tense for good. */
    @Test
    fun eachVerbComesInEveryTense() {
        val practised = setOf(VerbTense.Present, VerbTense.PasseCompose, VerbTense.Imparfait, VerbTense.FuturSimple)
        for (count in listOf(2, 4, 6, 8)) {
            val verbs = listOf("parler", "finir", "venir", "prendre", "aller", "faire", "dire", "voir").take(count).map(::verb)
            val shown = (20_000L..20_000L + count * 40).groupBy({ VerbOfTheDay.pick(verbs, it) }, { VerbOfTheDay.tense(practised, it) })
            for ((verb, tenses) in shown) assertEquals(practised, tenses.toSet(), "$count verbs, ${verb?.infinitive}")
        }
    }

    private fun marked(infinitive: String, tense: VerbTense, person: Int): String {
        val table = FrenchConjugator.conjugate(infinitive)!!
        val line = table.tenses.getValue(tense)[person]
        return VerbOfTheDay.marked(table, tense, line).joinToString("+") { line.form.substring(it) }
    }

    @Test
    fun aCompoundTenseMarksTheAuxiliaryAndTheAgreement() {
        assertEquals("sommes+s", marked("venir", VerbTense.PasseCompose, 3).replace("(e)", ""))
        assertEquals("ai", marked("parler", VerbTense.PasseCompose, 0))
        assertEquals("vais", marked("parler", VerbTense.FuturProche, 0))
        assertEquals("viens", marked("venir", VerbTense.Present, 0))
        assertEquals("lève", marked("se lever", VerbTense.Present, 0))
    }

    @Test
    fun theEnglishIsOneWording() {
        assertEquals("I come", VerbOfTheDay.english("to come", VerbTense.Present, 0))
        assertEquals("he, she comes", VerbOfTheDay.english("to come", VerbTense.Present, 2))
        for (tense in VerbTense.entries - VerbTense.Imperatif) for (person in 0..5) {
            val english = VerbOfTheDay.english("to come", tense, person) ?: continue
            assertFalse(" / " in english || "(" in english, "$tense $person: $english")
        }
    }

    /** The examples on the tiles are written by hand, so the conjugator checks them. */
    @Test
    fun theExamplesAreWhatTheConjugatorWrites() {
        val lines = FrenchConjugator.conjugate("parler")!!.tenses
        for (tense in VerbTense.entries) {
            val french = TenseExample.of(tense).french.replace('’', '\'').removeSuffix("!").trim()
            assertTrue(lines.getValue(tense).any { it.spoken.replace('’', '\'') == french }, "$tense: $french, not among ${lines.getValue(tense).map { it.spoken }}")
        }
    }

    @Test
    fun theFirstTensesAreThoseOfTheLevel() {
        for (level in Level.entries) {
            val order = TenseExample.order(level)
            assertEquals(VerbTense.entries.toSet(), order.toSet())
            assertEquals(VerbTense.entries.size, order.size)
        }
        assertTrue(VerbTense.Present in TenseExample.order(Level.A1).take(4))
    }
}
