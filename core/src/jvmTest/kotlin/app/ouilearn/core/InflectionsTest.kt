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
        DeckParser.parse(File(deckDir, "frequency.json").readText()).entries.associateBy { it.term to it.pos }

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
    }

    @Test
    fun verbsShowThePastTenseWhenItTakesÊtreOrAnIrregularParticiple() {
        assertEquals("il est né", of("naître", "verbe")?.pastTense)
        assertEquals("il est allé", of("aller", "verbe")?.pastTense)
        assertEquals("il a pris", of("prendre", "verbe")?.pastTense)
        assertEquals("il a été", of("être", "verbe")?.pastTense)
        assertNull(of("manger", "verbe"))
        assertNull(of("finir", "verbe"))
        assertNull(of("vendre", "verbe"))
    }

    @Test
    fun everyShownFormIsAFormOfTheWord() {
        entries.values.forEach { entry ->
            val inflection = Inflections.of(entry, forms.of(entry.id)) ?: return@forEach
            val listed = forms.of(entry.id).toSet()
            (inflection.feminine + inflection.plural).forEach {
                assertTrue(it in listed, "${entry.term}: $it")
            }
        }
    }
}
