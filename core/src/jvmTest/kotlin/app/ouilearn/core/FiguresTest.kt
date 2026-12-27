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
import app.ouilearn.core.text.Figures
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FiguresTest {
    private val decks = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck") }.first { it.isDirectory }
    private val entries = DeckParser.parseIndex(File(decks, "index.json").readText())
        .flatMap { DeckParser.parse(File(decks, it.file).readText()).entries }

    private fun figures(typed: String): Figures = assertNotNull(Figures.typed(typed), typed)

    @Test
    fun aNumberIsWrittenOut() {
        val written = mapOf(
            "0" to "zéro", "1" to "un", "16" to "seize", "17" to "dix-sept", "21" to "vingt et un", "22" to "vingt-deux", "47" to "quarante-sept",
            "61" to "soixante et un", "70" to "soixante-dix", "71" to "soixante et onze", "77" to "soixante-dix-sept", "80" to "quatre-vingts",
            "81" to "quatre-vingt-un", "90" to "quatre-vingt-dix", "91" to "quatre-vingt-onze", "99" to "quatre-vingt-dix-neuf",
            "100" to "cent", "101" to "cent un", "180" to "cent quatre-vingts", "200" to "deux cents", "203" to "deux cent trois",
            "1000" to "mille", "1001" to "mille un", "1789" to "mille sept cent quatre-vingt-neuf", "2000" to "deux mille", "2024" to "deux mille vingt-quatre",
            "80000" to "quatre-vingt mille", "200000" to "deux cent mille", "1000000" to "un million", "80000000" to "quatre-vingts millions",
            "2300000" to "deux millions trois cent mille", "1000000000" to "un milliard", "200000000000" to "deux cents milliards",
        )
        for ((typed, french) in written) assertEquals(french, figures(typed).written, typed)
    }

    @Test
    fun anOrdinalIsWrittenOut() {
        val written = mapOf(
            "1er" to "premier", "1re" to "premier", "1st" to "premier", "2e" to "deuxième", "2nd" to "deuxième", "2d" to "deuxième", "3rd" to "troisième", "4ème" to "quatrième",
            "5e" to "cinquième", "9e" to "neuvième", "11th" to "onzième", "21st" to "vingt et unième", "22nd" to "vingt-deuxième", "71e" to "soixante et onzième",
            "80e" to "quatre-vingtième", "99e" to "quatre-vingt-dix-neuvième", "100th" to "centième", "200e" to "deux centième", "1000e" to "millième",
            "1000000e" to "millionième",
        )
        for ((typed, french) in written) assertEquals(french, figures(typed).written, typed)
    }

    @Test
    fun aLongNumberMayHaveSpaces() {
        for (typed in listOf("1000", "1 000", "1\u00a0000", "1\u202f000", "1,000", " 1000 ")) assertEquals(listOf("mille-thousand"), figures(typed).cards, typed)
        assertEquals("un million", figures("1 000 000").written)
    }

    @Test
    fun whatOnlyHoldsFiguresIsNoNumber() {
        for (typed in listOf("", "4 mai", "49.3", "2,5", "5G", "3D", "2D", "24 h", "007", "06 12 34 56 78", "1 00", "2er", "0e", "-4", "1234567890123", "quatre")) {
            assertNull(Figures.typed(typed), typed)
        }
    }

    @Test
    fun aNumberWithoutACardIsMadeOfCards() {
        assertEquals(listOf("quarante", "sept"), figures("47").parts)
        assertEquals(listOf("vingt", "un-one"), figures("21st").parts)
        assertEquals(listOf("soixante", "douze"), figures("72").parts)
        assertEquals(listOf("soixante-dix", "sept"), figures("77").parts)
        assertEquals(listOf("quatre-vingts", "un-one"), figures("81").parts)
        assertEquals(listOf("mille-thousand", "sept", "cent-hundred", "quatre-vingts", "neuf-nine"), figures("1789").parts)
        val ids = entries.mapTo(HashSet()) { it.id }
        for (n in (0L..1100) + (2000L..1_000_000_000 step 13_999_997)) assertEquals(emptyList(), figures("$n").parts - ids, "$n")
    }

    @Test
    fun everyNumberCardIsFoundByItsFigures() {
        val numbers = entries.flatMap { entry -> entry.accept.mapNotNull { said -> Figures.typed(said)?.let { said to entry } } }
        assertTrue(numbers.size > 30)
        for ((said, entry) in numbers) assertTrue(entry.id in figures(said).cards, "$said: ${entry.id}")
        val ids = entries.mapTo(HashSet()) { it.id }
        for (n in listOf(1_000_000L, 1_000_000_000L)) assertEquals(emptyList(), figures("$n").cards - ids)
        val ordinals = entries.filter { it.pos == "adjectif" && Regex("[a-z-]+ième").matches(it.term.replace('è', 'e').replace("ieme", "ième")) && it.term != "énième" }
        val found = (1L..100).flatMap { figures("${it}e").takeIf { f -> f.written != "premier" }?.cards.orEmpty() } + figures("1000e").cards + figures("1000000e").cards
        assertEquals(emptyList(), ordinals.map { it.id } - found.toSet())
        assertEquals(emptyList(), (figures("1").otherWay + figures("2").otherWay + figures("10").otherWay) - ids)
    }

    @Test
    fun theSameFiguresAreNotPartOfOthers() {
        assertTrue(figures("4").isIn("size 4 (shoes)"))
        assertTrue(figures("1000").isIn("about 1,000 metres"))
        for (text in listOf("14", "49.3", "4.5", "4,000", "4th", "1940")) assertFalse(figures("4").isIn(text), text)
        assertFalse(figures("47").isIn("AK-47"))
    }
}
