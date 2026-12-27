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

import app.ouilearn.core.answer.CardPrompt
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class CardPromptTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "frequency.json").isFile }
    private val entries: Map<Pair<String, String?>, Entry> =
        DeckParser.parse(File(deckDir, "frequency.json").readText()).entries.associateBy { it.term to it.pos }

    private fun asked(term: String, pos: String) = CardPrompt.meanings(entries.getValue(term to pos), 2)

    @Test
    fun theQuestionLeavesOutTheWordItAsksFor() {
        assertEquals(listOf("(… à) to belong to", "(il … à) it is up to"), asked("appartenir", "verbe"))
        assertEquals(listOf("not", "(ne… …) not, don't"), asked("pas", "adverbe"))
        assertEquals(listOf("to make fun of, to mock", "(se … de) not to care about"), asked("se moquer", "verbe"))
        assertEquals(listOf("jewel, piece of jewellery", "(les …) jewellery"), asked("bijou", "nom"))
        assertEquals(listOf("sorcerer, wizard", "(…) witch"), asked("sorcier", "nom"))
        assertEquals(listOf("glasses, spectacles", "(une …) telescope"), asked("lunettes", "nom"))
        assertEquals(listOf("lovebirds", "(un …) young turtle dove"), asked("tourtereaux", "nom"))
        assertEquals(listOf("(loup-…) werewolf", "spurge flax (plant)"), asked("garou", "nom"))
        assertEquals("(veuillez …) please accept (in a formal letter)", asked("agréer", "verbe").last())
    }

    @Test
    fun aFeminineIsLeftOutToo() {
        assertEquals(listOf("plump, chubby", "(une somme …) a tidy sum"), asked("rondelet", "adjectif"))
        assertEquals(listOf("frank, honest", "free (zone …)"), asked("franc", "adjectif"))
    }

    @Test
    fun englishThatLooksLikeAFormStays() {
        assertEquals("native (… de: born in, locuteur …: native speaker)", asked("natif", "adjectif").first())
        assertEquals("working (la population …: the working population)", asked("actif", "adjectif").last())
    }

    @Test
    fun bracketsWithoutTheWordStay() {
        assertEquals(listOf("dollar (in Québec, the Canadian dollar)"), asked("dollar", "nom"))
        assertEquals(listOf("to wedge, to steady", "to stall (an engine)"), asked("caler", "verbe"))
        assertEquals(listOf("to injure, to wound", "to hurt (someone's feelings)"), asked("blesser", "verbe"))
    }

    @Test
    fun aVerbsBracketNeverNamesIt() {
        val named = Regex("""\([^()]*\)""")
        val left = entries.values.filter { it.pos == "verbe" }.filter { entry ->
            val word = entry.term.removePrefix("se ").removePrefix("s'")
            CardPrompt.meanings(entry, 2).any { m -> named.findAll(m).any { Regex("(?<!\\p{L})${Regex.escape(word)}(?!\\p{L})").containsMatchIn(it.value) } }
        }
        assertEquals(emptyList(), left.map { it.term })
    }
}
