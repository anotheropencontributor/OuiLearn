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
import app.ouilearn.core.reading.GlossaryCards
import app.ouilearn.core.reading.Reading
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlossaryCardsTest {

    @Test
    fun anyMeaningOfTheCardCounts() {
        // « pousse » in « Rien ne pousse » is to grow, pousser's third meaning.
        assertTrue(GlossaryCards.sameWord("grows (pousser)", "pousser", listOf("to push", "to urge on, encourage", "to grow")))
        assertTrue(GlossaryCards.sameWord("cherries", "cerise", listOf("cherry (fruit)", "cerise (color)")))
        assertTrue(GlossaryCards.sameWord("here: palate", "palais", listOf("palace", "courthouse (palais de justice)", "palate")))
        assertTrue(GlossaryCards.sameMeaning("crow", "crow; raven"))
        assertTrue(GlossaryCards.sameMeaning("a fox", "fox"))
    }

    @Test
    fun anotherSenseOrWordKeepsTheTextsMeaning() {
        assertFalse(GlossaryCards.sameWord("not at all", "point", listOf("point", "dot", "full stop")))
        assertFalse(GlossaryCards.sameWord("the late (dead)", "feu", listOf("fire", "traffic light", "light (for a cigarette)")))
        assertFalse(GlossaryCards.sameWord("pariah, outcast", "parier", listOf("to bet")))
        // Words every meaning uses say nothing.
        assertFalse(GlossaryCards.sameMeaning("here: the one", "the one and only"))
    }

    @Test
    fun aWordNamedInBracketsIsThatCard() {
        assertTrue(GlossaryCards.namesWord("grows (pousser)", "pousser"))
        assertTrue(GlossaryCards.namesWord("leaps up (s'élancer)", "s'élancer"))
        assertTrue(GlossaryCards.namesWord("took care (se préoccuper, passé simple)", "préoccuper"))
        assertTrue(GlossaryCards.namesWord("embroidered (passé simple of broder)", "broder"))
        assertFalse(GlossaryCards.namesWord("grows (pousser)", "pousse"))
        assertFalse(GlossaryCards.namesWord("short-lived (feminine of bref)", "brève"))
    }

    /** A card that tools/reading/glossary_cards.py names is a card of the decks, for a word of the text's glossary. */
    @Test
    fun namedCardsExist() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "reading.json").isFile }
        val ids = listOf("core.json", "frequency.json", "topics.json")
            .flatMap { DeckParser.parse(File(deckDir, it).readText()).entries.map { e -> e.id } }.toSet()
        val named = Reading.parse(File(deckDir, "reading.json").readText()).texts
            .flatMap { t -> t.glossary.mapNotNull { g -> g.card?.takeIf { it.isNotEmpty() }?.let { "${t.id}: « ${g.term} » -> $it" to it } } }
        assertTrue(named.size > 100, "only ${named.size} glossary words name their card")
        val missing = named.filter { it.second !in ids }.map { it.first }
        assertTrue(missing.isEmpty(), "Glossary cards the decks don't have:\n${missing.joinToString("\n")}")
    }
}
