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
import app.ouilearn.core.english.EnglishInflections
import app.ouilearn.core.english.EnglishSayings
import app.ouilearn.core.text.BrowseSearch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EnglishInflectionsTest {
    private val decks = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck") }.first { it.isDirectory }

    private fun cards() = listOf("core.json", "frequency.json", "topics.json", "sentences.json").flatMap { DeckParser.parse(File(decks, it).readText()).entries }

    @Test
    fun aFormLeadsToItsVerbOrAdjective() {
        for ((typed, meaning) in listOf(
            "went" to "to go", "bought" to "to buy", "is" to "to be", "loved" to "to love", "stopped" to "to stop", "tried" to "to try",
            "died" to "to die", "lying" to "to lie", "making" to "to make", "goes" to "to go", "watches" to "to watch", "gave up" to "to give up",
            "bigger" to "big", "easiest" to "easy", "nicer" to "nice", "newer" to "new", "left" to "to leave", "found" to "to find",
            "i'm tired" to "tired", "i'm tired" to "to be tired", "she went" to "to go", "i need" to "to need",
        )) assertTrue(meaning in EnglishInflections.meanings(typed), "$typed: ${EnglishInflections.meanings(typed)}")
    }

    /** These only look like forms. */
    @Test
    fun aWordOfItsOwnIsNoForm() {
        for (typed in listOf("corner", "number", "summer", "water", "seed", "news", "red", "bed", "bus", "this", "dress", "i", "you", "cat", "")) {
            assertEquals(emptyList(), EnglishInflections.meanings(typed), typed)
        }
    }

    @Test
    fun aSearchMatchesTheOtherForm() {
        for ((typed, card) in listOf(
            "bought" to "acheter | to buy", "bigger" to "grand | big, tall", "children" to "enfant | child", "wives" to "femme | woman | wife",
            "gave up" to "abandonner | to give up, to abandon", "i'm late" to "etre en retard | to be late",
        )) {
            assertTrue(BrowseSearch(typed).matches(card), typed)
            assertEquals(BrowseSearch.OTHER_FORM, BrowseSearch(typed).rank(card), typed)
        }
        assertTrue(!BrowseSearch("bought").matches("cheval | horse"))
        // A meaning as typed stays before the word it is a form of.
        assertTrue(BrowseSearch("left").rank("gauche | left") < BrowseSearch("left").rank("quitter | to leave"))
    }

    @Test
    fun aSentenceIsFoundInOtherWords() {
        for ((typed, card) in listOf(
            "What is your name?" to "comment tu t'appelles ? | what's your name?", "whats your name" to "comment tu t'appelles ? | what's your name?",
            "I don’t know" to "je ne sais pas | i don't know", "how are you doing" to "comment allez-vous ? | how are you?",
            "how much does it cost?" to "c'est combien ? | how much is it?",
        )) assertEquals(1, BrowseSearch(typed).rank(card), typed)
        assertTrue(BrowseSearch("how are you doing").isSaying("comment allez-vous ? | how are you?"))
        assertTrue(!BrowseSearch("how").isSaying("comment | how"))
        assertEquals("je t'aime", BrowseSearch("I love you").said?.french)
        assertNull(BrowseSearch("I love").said)
        assertEquals("victoria's day off", EnglishSayings.opened("victoria's day off"))
    }

    /** A saying whose card lost its French, or a wording no card has, would find nothing. */
    @Test
    fun everySayingHasItsCard() {
        fun plain(text: String) = text.lowercase().replace('’', '\'').replace(Regex("[\\u00a0\\u202f]"), " ").replace(Regex(" \\(.*"), "").trim(' ', '.', '!', '?')
        val cards = cards()
        val byId = cards.associateBy { it.id }
        for (said in EnglishSayings.SAID.values.toSet()) {
            val card = byId[said.card]
            val written = card?.let { listOf(it.term) + it.examples.map { example -> example.fr } }.orEmpty().map(::plain)
            assertTrue(card != null && !card.unlisted && written.any { it == plain(said.french) || it.startsWith(plain(said.french) + ",") }, "${said.french} on ${said.card}: $written")
        }
        val meanings = cards.flatMap { it.en }.flatMap { it.split(", ") + it }.mapTo(HashSet()) { EnglishSayings.opened(plain(it)) }
        for (wording in EnglishSayings.SAME.values.toSet()) assertTrue(plain(wording) in meanings, wording)
    }
}
