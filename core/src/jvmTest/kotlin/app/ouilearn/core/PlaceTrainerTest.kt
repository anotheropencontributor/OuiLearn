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
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceQuestion
import app.ouilearn.core.places.PlaceReason
import app.ouilearn.core.places.PlaceSentence
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaceTrainerTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val places = PlaceTrainer.parse(File(dir, "places.json").readText()).places
    private fun place(name: String) = places.first { it.name == name }

    @Test
    fun everyPlaceHasACard() {
        val cards = DeckParser.parse(File(dir, "core.json").readText()).entries.associateBy { it.id }
        for (place in places) {
            val card = cards[place.id]
            assertTrue(card != null && card.term.contains(place.name), place.id)
            assertEquals(card.level, place.level, place.id)
        }
        assertEquals(places.size, places.map { it.id }.toSet().size)
    }

    @Test
    fun theWordsMakeTheSentencesFrenchHas() {
        fun both(name: String) = listOf(place(name).let { it.to.before(it.name) }, place(name).let { it.from.before(it.name) })
        assertEquals(listOf("en France", "de France"), both("France"))
        assertEquals(listOf("en Italie", "d’Italie"), both("Italie"))
        assertEquals(listOf("en Iran", "d’Iran"), both("Iran"))
        assertEquals(listOf("au Sénégal", "du Sénégal"), both("Sénégal"))
        assertEquals(listOf("aux États-Unis", "des États-Unis"), both("États-Unis"))
        assertEquals(listOf("à Cuba", "de Cuba"), both("Cuba"))
        assertEquals(listOf("en Haïti", "d’Haïti"), both("Haïti"))
        assertEquals(listOf("à la Barbade", "de la Barbade"), both("Barbade"))
        assertEquals("Ma cousine habite au Sénégal.", PlaceQuestion(place("Sénégal"), PlaceSentence.Lives).sentence())
        assertEquals(listOf("la France", "l’Italie", "Cuba"), listOf("France", "Italie", "Cuba").map { place(it).withArticle })
    }

    /** The word, the article, and the reason come from the same row, so a slip in the table shows as one that doesn't go with the others. */
    @Test
    fun eachReasonGoesWithItsWords() {
        for (place in places) {
            val vowel = place.article == "l'"
            val (to, from) = when (PlaceTrainer.reason(place)) {
                PlaceReason.Feminine, PlaceReason.Vowel ->
                    PlaceWord.En to if (place.name.startsWith("République")) PlaceWord.DeLa else if (vowel) PlaceWord.D else PlaceWord.De
                PlaceReason.Masculine, PlaceReason.MasculineInE -> PlaceWord.Au to PlaceWord.Du
                PlaceReason.Plural -> PlaceWord.Aux to PlaceWord.Des
                PlaceReason.NoArticle -> PlaceWord.A to place.from
                PlaceReason.NoArticleEn -> PlaceWord.En to PlaceWord.D
                PlaceReason.KeepsArticle -> PlaceWord.ALa to PlaceWord.DeLa
            }
            assertEquals(to to from, place.to to place.from, place.name)
            assertTrue(place.to.going && !place.from.going, place.name)
            assertTrue(place.alsoTo.all { it.going && it != place.to } && place.alsoFrom.all { !it.going && it != place.from }, place.name)
        }
    }

    @Test
    fun whatIsSaidTooIsNeverWrong() {
        val dominica = PlaceQuestion(place("Dominique"), PlaceSentence.Goes)
        assertTrue(dominica.accepts(PlaceWord.ALa) && dominica.accepts(PlaceWord.En))
        assertFalse(dominica.accepts(PlaceWord.Au))
        assertTrue(PlaceQuestion(place("Haïti"), PlaceSentence.Lives).accepts(PlaceWord.A))
        assertTrue(PlaceQuestion(place("Jamaïque"), PlaceSentence.Comes).accepts(PlaceWord.DeLa))
        // « À Québec » is right for the city, and the question is about the province.
        val quebec = place("Québec")
        assertTrue(quebec.city)
        assertFalse(PlaceQuestion(quebec, PlaceSentence.Lives).accepts(PlaceWord.A))
    }

    @Test
    fun aRoundAsksForEveryWordAtItsLevel() {
        repeat(200) { seed ->
            for (level in Level.entries) {
                val round = PlaceTrainer.round(places, level, going = true, 10, Random(seed))
                assertEquals(10, round.map { it.place.id }.toSet().size)
                assertTrue(round.all { it.place.level <= maxOf(level, Level.A2) && it.going })
                val words = round.map { it.answer }.toSet()
                assertTrue(PlaceWord.En in words && PlaceWord.Au in words && PlaceWord.Aux in words, "$level $words")
                assertTrue(PlaceWord.A in words || PlaceWord.ALa in words, "$level $words")
                assertTrue(round.count { it.answer == PlaceWord.En } <= 6, "$level ${round.map { it.sentence() }}")
            }
        }
    }

    @Test
    fun aboveTheHardestPlacesTheHardestAreAsked() {
        fun hard(level: Level) = (1..50).sumOf { seed -> PlaceTrainer.round(places, level, going = true, 10, Random(seed)).count { it.place.level == places.maxOf { place -> place.level } } }
        assertTrue(hard(Level.C2) > hard(Level.B1) && hard(Level.C2) > 150, "${hard(Level.C2)}")
    }

    @Test
    fun comingFromAPlaceIsAskedAlone() {
        assertTrue(PlaceTrainer.round(places, Level.B1, going = false, 10, Random(1)).none { it.going })
    }

    @Test
    fun theNextRoundAsksAboutOtherPlacesWhereThereAreSome() {
        repeat(50) { seed ->
            val random = Random(seed)
            val first = PlaceTrainer.round(places, Level.B2, going = true, 10, random).map { it.place.id }
            val next = PlaceTrainer.round(places, Level.B2, going = true, 10, random, asked = first).map { it.place.id }
            assertTrue(next.none { it in first })
        }
    }

    @Test
    fun aKeptRoundComesBackTheSame() {
        val round = PlaceTrainer.round(places, Level.A2, going = false, 10, Random(3))
        assertEquals(round, PlaceTrainer.questions(places, round.map { it.key }))
        assertEquals(emptyList(), PlaceTrainer.questions(places, listOf("atlantide:Lives", "france:Swims", "")))
    }
}
