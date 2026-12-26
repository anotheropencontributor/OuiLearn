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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.reading.GlossedWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import kotlin.test.Test
import kotlin.test.assertEquals

class GlossedWordsTest {
    private val meanings = mapOf(
        "battleship" to listOf("battleship"), "fire" to listOf("fire", "traffic light"), "berth" to listOf("berth", "bunk"),
        "well" to listOf("well"), "good" to listOf("good", "property"), "leave" to listOf("to set off again"), "earth" to listOf("earth"), "apple" to listOf("apple"),
    )
    private val deck = WordMarker(
        listOf(
            MarkWord("battleship", "cuirassé", "battleship", Level.C1, "n. m."), MarkWord("fire", "le feu", "fire", Level.A1, "n. m."),
            MarkWord("berth", "la couchette", "berth", Level.B1, "n. f."), MarkWord("well", "bien", "well", Level.A1, "adv."),
            MarkWord("leave", "repartir", "to set off again", Level.B1, "verbe"), MarkWord("earth", "la terre", "earth", Level.A1, "n. f."),
            MarkWord("apple", "la pomme", "apple", Level.A1, "n. f."),
        ),
    )

    private fun cards(text: String, vararg glossary: GlossaryItem) =
        GlossedWords(glossary.toList(), deck).of(text).mapNotNull { it.card { id -> meanings[id].orEmpty() } }

    @Test
    fun aWordTheTextExplainsAsAnotherIsNotTheCard() {
        assertEquals(listOf("battleship"), cards("un cuirassé"))
        assertEquals(emptyList(), cards("un cuirassé", GlossaryItem("cuirassé", "wearing armour")))
        assertEquals(emptyList(), cards("feu Monsieur", GlossaryItem("feu", "the late (dead)")))
        // The same meaning in other words is still the card.
        assertEquals(listOf("berth"), cards("une couchette", GlossaryItem("couchette", "a bunk on a train")))
    }

    @Test
    fun theCardTheGlossaryNamesIsTheOneMet() {
        assertEquals(listOf("fire"), cards("une couchette", GlossaryItem("couchette", "here: a blaze", card = "fire")))
        assertEquals(emptyList(), cards("une couchette", GlossaryItem("couchette", "a bunk", card = "")))
        // « il voyait bien » is the adverb, also where the text explains « le bien ».
        assertEquals(listOf("well"), cards("il voyait bien", GlossaryItem("le bien", "wealth", card = "good")))
    }

    @Test
    fun aWordOfAnExplainedPhraseIsNotMetOnItsOwn() {
        assertEquals(listOf("apple", "earth"), cards("une pomme par terre"))
        assertEquals(emptyList(), cards("une pomme de terre", GlossaryItem("pomme de terre", "potato")))
    }

    @Test
    fun aDictionaryFormSpeaksForTheOtherForms() {
        assertEquals(listOf("leave"), cards("il repartit"))
        assertEquals(emptyList(), cards("il repartit", GlossaryItem("repartir", "here: to reply")))
    }
}
