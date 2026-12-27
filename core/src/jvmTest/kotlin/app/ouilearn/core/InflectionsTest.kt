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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.text.Inflection
import app.ouilearn.core.text.Inflections
import app.ouilearn.core.text.WordForms
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class InflectionsTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "forms.json").isFile }
    private val forms = WordForms.parse(File(deckDir, "forms.json").readText())
    private val entries: Map<Pair<String, String?>, Entry> =
        listOf("core.json", "frequency.json").flatMap { DeckParser.parse(File(deckDir, it).readText()).entries }.associateBy { it.term to it.pos }

    private fun of(term: String, pos: String): Inflection? {
        val entry = entries.getValue(term to pos)
        return Inflections.of(entry, forms.of(entry.id))
    }

    @Test
    fun theFormsFileReadsAsItIsWritten() {
        val file = Json.parseToJsonElement(File(deckDir, "forms.json").readText()).jsonObject.getValue("forms").jsonObject
        val written = file.mapValues { (_, ids) -> ids.jsonArray.map { it.jsonPrimitive.content } }
        assertEquals(written.keys.toList(), forms.forms.keys.toList())
        assertEquals(written, forms.forms)
    }

    @Test
    fun adjectivesShowOnlyTheFormsThatAreNotRegular() {
        assertEquals(Inflection(feminine = listOf("belle"), plural = listOf("beaux"), beforeVowel = "bel"), of("beau", "adjectif"))
        assertEquals(Inflection(feminine = listOf("bonne")), of("bon", "adjectif"))
        assertEquals(Inflection(feminine = listOf("vieille"), beforeVowel = "vieil"), of("vieux", "adjectif"))
        assertEquals(Inflection(plural = listOf("géniaux")), of("génial", "adjectif"))
        assertNull(of("petit", "adjectif"))
        assertNull(of("rapide", "adjectif"))
        // A prefixed word Lexique files under the plain one isn't its feminine.
        assertEquals(Inflection(feminine = listOf("confidentielle")), of("confidentiel", "adjectif"))
        assertEquals(Inflection(feminine = listOf("constructive")), of("constructif", "adjectif"))
    }

    @Test
    fun nounsShowAnIrregularPluralButNotTheFeminine() {
        assertEquals(Inflection(plural = listOf("yeux")), of("œil", "nom"))
        assertEquals(Inflection(plural = listOf("chevaux")), of("cheval", "nom"))
        assertEquals(Inflection(plural = listOf("messieurs")), of("monsieur", "nom"))
        assertNull(of("ami", "nom"))
        assertNull(of("prince", "nom"))
        assertNull(of("chien", "nom"))
        // Nor when the feminine isn't a simple -e: « consœurs » are no « confrères ».
        assertNull(of("confrère", "nom"))
        assertNull(of("torero", "nom"))
    }

    @Test
    fun aPluralThatTheEndingHidesIsShown() {
        for ((term, plural) in listOf(
            "banal" to "banals", "fatal" to "fatals", "natal" to "natals", "naval" to "navals", "régional" to "régionaux",
            "festival" to "festivals", "carnaval" to "carnavals", "pneu" to "pneus", "bleu" to "bleus", "landau" to "landaus",
        )) {
            val pos = if (term to "adjectif" in entries) "adjectif" else "nom"
            assertEquals(listOf(plural), of(term, pos)?.plural, term)
        }
        assertEquals(listOf("finals", "finaux"), of("final", "adjectif")?.plural)
        // The regular -x is shown too.
        assertEquals(listOf("jeux"), of("jeu", "nom")?.plural)
        for ((term, plural) in listOf("arc-en-ciel" to "arcs-en-ciel", "chauve-souris" to "chauves-souris", "couvre-feu" to "couvre-feux")) {
            assertEquals(listOf(plural), of(term, "nom")?.plural, term)
        }
    }

    @Test
    fun aCompoundWithTwoPluralsShowsBoth() {
        for ((term, plurals) in listOf(
            "nouveau-né" to listOf("nouveau-nés", "nouveaux-nés"), "grand-mère" to listOf("grand-mères", "grands-mères"),
            // Unchanged, or with the x of the 1990 spelling.
            "chauffe-eau" to listOf("chauffe-eau", "chauffe-eaux"), "pare-feu" to listOf("pare-feu", "pare-feux"),
        )) assertEquals(plurals, of(term, "nom")?.plural, term)
        assertEquals(listOf("yeux"), of("œil", "nom")?.plural)
    }

    @Test
    fun aCompoundThatNeverChangesSaysSo() {
        for (term in listOf("pot-au-feu", "tête-à-tête", "hors-d'œuvre", "rez-de-chaussée")) {
            assertEquals(Inflection(invariable = true), of(term, "nom"), term)
        }
    }

    @Test
    fun anAdjectiveThatNeverChangesSaysSo() {
        for (term in listOf("marron", "orange", "super", "arrière", "nature")) assertEquals(Inflection(invariable = true), of(term, "adjectif"), term)
        assertNull(of("rose", "adjectif"))
        // « une montre suisse »; « une Suissesse » is a woman.
        assertNull(of("suisse", "adjectif"))
    }

    @Test
    fun verbsShowThePastTenseWhenItTakesÊtreOrAnIrregularParticiple() {
        assertEquals("il est né", of("naître", "verbe")?.pastTense)
        assertEquals("il est allé", of("aller", "verbe")?.pastTense)
        assertEquals("il a pris", of("prendre", "verbe")?.pastTense)
        assertEquals("il a été", of("être", "verbe")?.pastTense)
        assertEquals("il s’est mépris", of("se méprendre", "verbe")?.pastTense)
        assertEquals("il s’est assis", of("asseoir", "verbe")?.pastTense)
        assertEquals("il s’est tu", of("taire", "verbe")?.pastTense)
        // Its compound tenses are out of use.
        assertNull(of("renaître", "verbe"))
        assertNull(of("manger", "verbe"))
        assertNull(of("finir", "verbe"))
        assertNull(of("vendre", "verbe"))
    }

    @Test
    fun aFormOfAnotherSpellingOrTheUnusedMasculineIsNotShown() {
        assertNull(of("tsigane", "nom"))
        assertNull(of("crémerie", "nom"))
        for (term in listOf("bée", "gammée", "intégrante", "philosophale")) assertNull(of(term, "adjectif"), term)
    }

    @Test
    fun everyShownFormIsAFormOfTheWord() {
        entries.values.forEach { entry ->
            val inflection = Inflections.of(entry, forms.of(entry.id)) ?: return@forEach
            // A plural can also be the word unchanged: « des chauffe-eau ».
            val listed = forms.of(entry.id).toSet() + entry.term
            (inflection.feminine + inflection.plural).forEach {
                assertTrue(it in listed, "${entry.term}: $it")
            }
        }
    }
}
