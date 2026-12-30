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
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.SameWord
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Cards of the learner's own, set against the real decks. */
class SameWordTest {
    private val entries = listOf("core", "topics", "frequency").flatMap { DeckParser.parse(File("../app/src/main/assets/deck/$it.json").readText()).entries }

    private fun own(term: String, vararg en: String, gender: Gender? = null, type: EntryType = EntryType.Word) =
        Entry(id = "user-1", type = type, level = Level.B1, term = term, en = en.toList(), gender = gender)

    private fun same(term: String, vararg en: String, gender: Gender? = null) = SameWord.cardFor(own(term, *en, gender = gender), entries)?.term

    @Test
    fun aWordIsFoundHoweverTheLearnerWroteIt() {
        assertEquals("valise", same("valise", "suitcase"))
        assertEquals("valise", same("une valise", "a suitcase"))
        assertEquals("valise", same("la valise", "bag, suitcase", gender = Gender.Feminine))
        assertEquals("école", same("l’école", "school"))
        assertEquals("connaître", same("connaitre", "to know"))
        assertEquals("rire", same("rire", "to laugh"))
        assertEquals("rater son train", same("rater son train", "to miss one’s train"))
    }

    @Test
    fun anotherMeaningIsAnotherWord() {
        assertNull(same("avocat", "bus stop"))
        assertNull(same("livre", "a kind of fish"))
        assertNull(same("valise", "to travel"))
        assertNull(same("mousse", "cabin boy"), "the card is for foam")
        assertNull(same("un mousse", "foam"), "another gender")
        assertNull(same("zorglub", "gizmo"))
        assertNull(same("peche", "peach"), "an accent can make another word")
    }

    /** What the learner notes in brackets needn't be what the card has there. */
    @Test
    fun aNoteInBracketsIsNoOtherMeaning() {
        assertEquals("mon / ma", same("ma", "my (before a feminine noun)"))
        assertEquals("ou", same("ou", "or (ou bien, or else)"))
        assertEquals("ce / cet / cette", same("ce", "this, that (before a masculine noun); it, that (c'est, it is; ce que, what)"))
        assertEquals("valise", same("valise", "suitcase (the big one, with wheels)"))
        assertNull(same("valise", "bus stop (suitcase)"))
    }

    /** Some cards teach both words that share a spelling, « le livre » and « la livre », and are right for either. */
    @Test
    fun aCardWithBothGendersIsRightForEither() {
        for ((term, en) in listOf("le livre" to "book", "la livre" to "pound")) {
            assertEquals("le-la-livre", SameWord.cardFor(own(term, en), entries)?.id, term)
        }
    }

    /** « moi aussi / moi non plus » asks for both, so half of it is not the same card. */
    @Test
    fun halfOfAPairIsNotTheCard() {
        val pair = entries.first { " / " in it.term && it.en.any { en -> " / " in en } }
        assertNull(same(pair.term.substringBefore(" / "), pair.en.first().substringBefore(" / "))?.takeIf { it == pair.term })
        assertEquals(pair.id, SameWord.cardFor(own(pair.term, pair.en.first()), entries)?.id)
    }

    @Test
    fun sentencesAndNounEndingsHaveNone() {
        assertNull(SameWord.cardFor(own("valise", "suitcase", type = EntryType.Sentence), entries))
        assertNull(same("-tion", "a noun ending"))
        assertNull(same("valise"))
    }

    /** The deck's own cards, written by a learner: each finds itself or nothing, never another word. */
    @Test
    fun aCopyOfACardNeverFindsAnotherWord() {
        val byKey = entries.flatMap { e -> SameWord.spellings(e.term).map { it to e } }.groupBy({ it.first }, { it.second })
        val wrong = entries.filterIndexed { i, _ -> i % 7 == 0 }.mapNotNull { e ->
            val copy = own(e.term, *e.en.toTypedArray(), gender = e.gender)
            val found = SameWord.cardFor(copy, SameWord.lookups(copy).flatMap { byKey[it].orEmpty() }.distinct())
            found?.takeIf { it.id != e.id && it.term != e.term }?.let { "${e.term} (${e.en.first()}): ${it.term} (${it.en.first()})" }
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun onlyMeaningsTheCardLacksAreKept() {
        val valise = entries.first { it.term == "valise" }
        assertEquals(listOf("trunk of a clown"), SameWord.ownMeanings(own("valise", "suitcase", "trunk of a clown"), valise))
    }
}
