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
import app.ouilearn.core.english.EnglishPlurals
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
            "i'm working" to "to work", "i'm looking for" to "to look for", "it's late" to "late", "i'm a teacher" to "teacher", "boxes" to "to box",
        )) assertTrue(meaning in EnglishInflections.meanings(typed), "$typed: ${EnglishInflections.meanings(typed)}")
    }

    /** The time is late, not someone. "It's a" is not over, and what is interesting interests nobody yet. */
    @Test
    fun aSentenceGivesWhatItSays() {
        assertEquals(listOf("late"), EnglishInflections.meanings("it's late"))
        assertEquals(emptyList(), EnglishInflections.meanings("it's a"))
        assertEquals(listOf("interesting"), EnglishInflections.meanings("it's interesting"))
        assertEquals("to eat", EnglishInflections.meanings("i'm eating").first())
    }

    /** Only some words take "es": "interes" is on the way to "interest", and no form of "inter". */
    @Test
    fun aHalfTypedWordIsNoForm() {
        for ((typed, word) in listOf("interes" to "to inter", "hostes" to "to host")) assertTrue(word !in EnglishInflections.meanings(typed), typed)
        assertEquals(listOf("hoste"), EnglishPlurals.singulars("hostes"))
        assertEquals(listOf("boxe", "box"), EnglishPlurals.singulars("boxes"))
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
        // "I'd" alone is only the start of one.
        assertEquals(emptyList(), EnglishSayings.wordings("i would"))
        // A part of a sentence isn't the sentence.
        assertTrue(BrowseSearch("happy new year").isSaying("bonne annee ! | happy new year!"))
        assertTrue(!BrowseSearch("happy new year").isSaying("bonne annee, et meilleurs voeux ! | happy new year, and best wishes!"))
        // Commas and "please" may be typed or not.
        assertEquals("attends-moi !", BrowseSearch("Wait for me, please").said?.french)
        assertTrue("no thank you" in EnglishSayings.wordings("no, thank you"))
        assertEquals(1, BrowseSearch("can you repeat that, please?").rank("vous pouvez repeter ? | could you repeat that, please"))
        assertEquals("j'ai soif", BrowseSearch("I'm thirsty").said?.french)
        assertNull(BrowseSearch("thirsty").said)
        assertEquals("victoria's day off", EnglishSayings.opened("victoria's day off"))
    }

    /** Of several cards that hold what was typed, the one that is first of all that. */
    @Test
    fun theFirstMeaningIsTheClosest() {
        fun BrowseSearch.order(vararg meanings: String) = meanings.sortedBy { meaningMatch(it) }.first()
        assertEquals("how much is that?", BrowseSearch("how much is that").order("how much is it?", "how much is that?"))
        assertEquals("kindness, goodness", BrowseSearch("goodness").order("goodness!, oh dear!", "kindness, goodness"))
        assertEquals("no way!, you're kidding!", BrowseSearch("no way").order("come on!, no way!, for heaven's sake!", "no way!, you're kidding!"))
        assertEquals("I'm coming!, I'll be right there!", BrowseSearch("i'm coming").order("I would come", "I'm coming!, I'll be right there!"))
        fun BrowseSearch.form(vararg meanings: String) = meanings.sortedBy { formMatch(it) }.first()
        assertEquals(1, BrowseSearch("I'm sick").formMatch("to vomit, to be sick"))
        assertEquals("to be late", BrowseSearch("I'm late").form("late", "to be late"))
        assertEquals(0, BrowseSearch("I have to").formMatch("must, to have to"))
        assertEquals("leaf", BrowseSearch("leaves").form("to leave", "leaf"))
        assertEquals("to leave", BrowseSearch("left").form("to leave", "leaf"))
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
