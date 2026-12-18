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

package app.ouilearn.core.reading

/**
 * Whether a word a text's glossary explains is a card of the decks, so that tapping it opens the card,
 * with the text's own meaning under it. A glossary is written for one text, often in an older or rarer
 * sense, and the decks may know the same spelling as another word: « point » glossed "not" in an old
 * text is not the card for a dot, and « paria » is not a form of « parier ».
 *
 * A word is its card when the glossary names the card's word in brackets, as « pousse » "grows
 * (pousser)" does, or when one of the card's meanings, not only the first, shares a word with the
 * glossary's ("grows" and "to grow", "cherries" and "cherry"). Where neither says so, a text can
 * name the card in [GlossaryItem.card].
 */
object GlossaryCards {

    /** [gloss] is what the glossary says; [term] and [meanings] are the card's. */
    fun sameWord(gloss: String, term: String, meanings: List<String>): Boolean =
        namesWord(gloss, term) || meanings.any { sameMeaning(gloss, it) }

    /**
     * Whether the glossary names the card's word in brackets: "grows (pousser)", "leaps up
     * (s'élancer)", "deserved (mériter, imperfect subjunctive)", "embroidered (passé simple of broder)".
     */
    fun namesWord(gloss: String, term: String): Boolean {
        val word = bare(term)
        if (word.isEmpty()) return false
        return BRACKETS.findAll(gloss).any { bracket ->
            bracket.groupValues[1].split(',', ';').any { part ->
                bare(part) == word || bare(part.substringAfterLast(" of ", "")) == word
            }
        }
    }

    /** Whether two English meanings share a word that says something: "a crow" and "crow; raven" do, "not at all" and "point; dot" don't. */
    fun sameMeaning(a: String, b: String): Boolean {
        val ours = stems(a)
        return ours.isNotEmpty() && stems(b).any { it in ours }
    }

    private fun bare(term: String): String =
        term.trim().lowercase().replace('’', '\'').removePrefix("se ").removePrefix("s'").trim()

    private fun stems(text: String): Set<String> =
        WORD.split(text.lowercase())
            .filter { it.length > 2 && it !in GLUE }
            .flatMapTo(HashSet()) { endings(it) }

    /**
     * The word and the word without its English ending, so "grows" meets "grow" and "cherries" "cherry". A cut that
     * leaves a glue word says nothing either ("thing" is not "the").
     */
    private fun endings(word: String): List<String> = buildList {
        add(word)
        if (word.endsWith("ies") || word.endsWith("ied")) add(word.dropLast(3) + "y")
        for (ending in ENDINGS) if (word.endsWith(ending)) add(word.dropLast(ending.length))
        if (word.endsWith("ing")) add(word.dropLast(3) + "e")
    }.filter { it.length > 2 && it !in GLUE }

    private val BRACKETS = Regex("""\(([^()]*)\)""")
    private val WORD = Regex("[^a-z]+")
    private val ENDINGS = listOf("s", "es", "ed", "d", "ing")

    /** Words that every kind of meaning uses, so sharing one says nothing ("the", "here: …", "not at all"). */
    private val GLUE = setOf(
        "the", "and", "for", "with", "all", "one", "someone", "something", "sth", "sb",
        "here", "not", "very", "who", "which", "its", "his", "her", "their", "from", "into", "out", "off",
        "what", "that", "this", "are", "was", "were", "has", "had", "used", "also",
    )
}
