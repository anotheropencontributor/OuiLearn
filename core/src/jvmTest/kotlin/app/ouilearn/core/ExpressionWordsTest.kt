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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.text.ExpressionWords
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Phrase
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExpressionWordsTest {
    private val dir = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }.first { it.isDirectory }
    private val decks = listOf("core.json", "frequency.json", "topics.json").flatMap { DeckParser.parse(File(dir, it).readText()).entries }
    private val marker = WordMarker(
        decks.map { MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All, otherForms = it.variants.otherForms) },
        WordForms.parse(File(dir, "forms.json").readText()),
        GrammarWords.markWords(GrammarWords.parse(File(dir, "grammar.json").readText())),
    )
    private val listed = decks.filter { it.type != EntryType.Word && it.type != EntryType.Sentence && !it.unlisted }
    private val words = ExpressionWords(marker, listed.sortedBy { it.level }.map { Phrase(it.id, it.term, it.type) })
    private val byId = decks.associateBy { it.id }

    private fun using(term: String, pos: String): Set<String> {
        val word = decks.first { it.type == EntryType.Word && it.term == term && it.pos == pos }
        return words.using(word.id).mapTo(LinkedHashSet()) { byId.getValue(it).term }
    }

    private fun of(term: String): List<String> = words.of(listed.first { it.term == term }.id).map { it.term }

    @Test
    fun aWordLeadsToItsExpressionsInAnyForm() {
        assertTrue("tomber dans les pommes" in using("pomme", "nom"))
        assertTrue("coûter les yeux de la tête" in using("œil", "nom"))
        assertTrue("dormir à la belle étoile" in using("beau", "adjectif"))
        assertTrue("revenons à nos moutons" in using("mouton", "nom"))
        assertEquals(listOf("tomber", "pomme"), of("tomber dans les pommes"))
    }

    @Test
    fun aConstructionIsOnThePageOfTheWordThatCarriesIt() {
        assertTrue("avoir besoin de" in using("besoin", "nom"))
        assertTrue("tenir à + infinitif / nom" in using("tenir", "verbe"))
        assertTrue("finir par + infinitif" in using("finir", "verbe"))
        assertTrue("il faut que + subjonctif" in using("falloir", "verbe"))
        assertTrue("il s'agit de" in using("agir", "verbe"))
        assertEquals(listOf("mesure"), of("être en mesure de + infinitif"))
    }

    @Test
    fun aVeryCommonVerbHasOnlyWhatNoOtherWordExplains() {
        val avoir = using("avoir", "verbe")
        assertTrue("avoir à + infinitif" in avoir)
        assertFalse("avoir besoin de" in avoir)
        assertTrue("faire + infinitif" in using("faire", "verbe"))
        assertTrue("se mettre à" in using("mettre", "verbe"))
        assertFalse("c'est pourquoi" in using("être", "verbe"))
        assertFalse("quoi que ce soit" in using("être", "verbe"))
        for (verb in listOf("être", "avoir", "faire", "aller", "mettre")) {
            assertTrue(using(verb, "verbe").size in 1..20, "$verb: ${using(verb, "verbe")}")
        }
    }

    @Test
    fun aLookAlikeDoesNotCount() {
        assertEquals(emptyList(), of("tomber des nues").filter { it == "nu" })
        assertEquals(listOf("somme"), of("en somme"))
        assertFalse("quitte à + infinitif" in using("quitter", "verbe"))
        assertTrue("quitte à + infinitif" in using("quitte", "adjectif"))
        assertFalse("ça caille" in using("caille", "nom"))
        assertEquals(listOf("droit"), of("être en droit de + infinitif"))
        assertTrue("être en droit de + infinitif" in using("droit", "nom"))
    }

    /** « un coup monté » isn't the crude « monté », and no other expression may lead to a card that no list shows. */
    @Test
    fun noExpressionLeadsToAnUnlistedWord() {
        assertEquals(listOf("coup", "monter"), of("un coup monté"))
        for (e in listed) assertEquals(emptyList(), words.of(e.id).filter { byId[it.id]?.unlisted == true }.map { it.term }, e.term)
    }

    /** A note in brackets says what follows a construction, not what it is made of. */
    @Test
    fun theNotationOfACardIsNotRead() {
        assertEquals(listOf("falloir", "peu"), of("il s'en est fallu de peu (que + subjonctif)"))
        assertTrue("attache ta tuque (avec de la broche) / attachez vos tuques" in using("broche", "nom"))
        for (e in listed) assertTrue(words.of(e.id).none { it.term in setOf("infinitif", "subjonctif", "adjectif", "nom") }, e.term)
    }

    @Test
    fun noGrammarWordHasAny() {
        for (word in marker.allGrammarWords()) assertEquals(emptyList(), words.using(word.id), word.term)
    }

    /** An entry of the table that a changed card or finder made pointless hides nothing. */
    @Test
    fun everyMisreadWordIsStillMisread() {
        for ((id, wrong) in ExpressionWords.MISREAD) {
            val phrase = byId.getValue(id).let { Phrase(it.id, it.term, it.type) }
            val read = ExpressionWords.read(phrase).flatMap { marker.singleWords(it) }.mapNotNull { it.word?.id }
            for ((from, to) in wrong) {
                assertTrue(from in read, "${phrase.term} no longer reads $from")
                assertTrue(from in byId && (to == null || to in byId), "$from or $to")
            }
        }
    }
}
