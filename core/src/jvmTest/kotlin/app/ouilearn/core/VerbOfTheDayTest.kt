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
import app.ouilearn.core.conjugation.VerbSource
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

    private val everyVerb = listOf(
        Level.A1 to "être devoir parler", Level.A2 to "mettre courir tenir", Level.B1 to "résoudre craindre évoquer valoir vaincre remettre coudre", Level.B2 to "acquérir émouvoir percevoir extraire envisager secourir recoudre",
        Level.C1 to "feindre vêtir accroître équivaloir", Level.C2 to "moudre geindre",
    ).flatMap { (level, verbs) -> verbs.split(' ').map { verb(it).copy(level = level) } }

    private fun chosen(level: Level, started: Set<String> = emptySet()) =
        (0L..60L).mapNotNull { VerbOfTheDay.choose(everyVerb, started, everyVerb.take(3), level, it) }.map { (verb, source) -> verb.infinitive to source }.toSet()

    @Test
    fun upToA2TheVerbIsTheLearnersOwnOrACommonOne() {
        for (level in listOf(Level.A1, Level.A2)) {
            assertEquals(setOf("être", "devoir", "parler").map { it to VerbSource.Common }.toSet(), chosen(level))
            assertEquals(setOf("évoquer" to VerbSource.Own), chosen(level, setOf("évoquer")))
        }
    }

    /** « Extraire » has no passé simple, and « évoquer » goes like « parler », « secourir » like « courir », and « recoudre » like « coudre ». */
    @Test
    fun fromB1TheVerbIsAnIrregularOneNearTheLevel() {
        val b1 = setOf("résoudre", "craindre", "valoir", "vaincre", "coudre")
        val b2 = setOf("acquérir", "émouvoir", "percevoir")
        val c1 = setOf("feindre", "vêtir", "accroître")
        assertEquals(b1.map { it to VerbSource.Irregular }.toSet(), chosen(Level.B1))
        assertEquals((b1 + b2).map { it to VerbSource.Irregular }.toSet(), chosen(Level.B2))
        assertEquals((b2 + c1).map { it to VerbSource.Irregular }.toSet(), chosen(Level.C1))
        assertEquals((c1 + "moudre" + "geindre").map { it to VerbSource.Irregular }.toSet(), chosen(Level.C2))
    }

    @Test
    fun fromB1TheLearnersOwnVerbsComeFirstOnceTheyLastAWeek() {
        val seven = setOf("résoudre", "craindre", "valoir", "vaincre", "acquérir", "émouvoir", "percevoir")
        assertEquals(seven.map { it to VerbSource.Own }.toSet(), chosen(Level.B2, seven + "être" + "évoquer"))
        assertEquals(setOf(VerbSource.Irregular), chosen(Level.B2, seven - "valoir" + "être").map { it.second }.toSet())
    }

    @Test
    fun withoutIrregularVerbsItFallsBack() {
        val verbs = listOf(verb("parler").copy(level = Level.B2))
        assertEquals("parler" to VerbSource.Common, VerbOfTheDay.choose(verbs, emptySet(), verbs, Level.B2, 3)?.let { (verb, source) -> verb.infinitive to source })
        assertNull(VerbOfTheDay.choose(emptyList(), emptySet(), emptyList(), Level.C1, 3))
    }

    @Test
    fun aVerbIsIrregularByItsForms() {
        for (verb in listOf("devoir", "s'enfuir", "envoyer", "résoudre", "se méprendre", "aller")) assertTrue(FrenchConjugator.isIrregular(verb), verb)
        for (verb in listOf("parler", "acheter", "se lever", "manger", "finir", "répartir", "vendre", "correspondre")) assertFalse(FrenchConjugator.isIrregular(verb), verb)
    }

    /** « Vous dites » but « vous prédisez », « je verrai » but « je prévoirai ». */
    @Test
    fun aVerbIsWorkedOutFromAnotherOnlyWhenEveryFormAgrees() {
        val known = listOf("être", "dire", "voir", "mettre", "tenir", "prendre", "conduire")
        val models = mapOf("remettre" to "mettre", "appartenir" to "tenir", "se méprendre" to "prendre", "redire" to "dire", "entrevoir" to "voir", "reconduire" to "conduire")
        for ((verb, model) in models) assertEquals(model, FrenchConjugator.modelOf(verb, known), verb)
        for (verb in listOf("prédire", "prévoir", "mettre", "produire", "résoudre")) assertNull(FrenchConjugator.modelOf(verb, known), verb)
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
