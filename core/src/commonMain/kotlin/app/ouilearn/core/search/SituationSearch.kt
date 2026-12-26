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

package app.ouilearn.core.search

import app.ouilearn.core.deck.Situation
import app.ouilearn.core.english.EnglishInflections
import app.ouilearn.core.english.EnglishPlurals
import app.ouilearn.core.english.EnglishSayings
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.core.text.BrowseSearch

/**
 * Finds a situation by its name, and after those by the line that says when it comes up, in either
 * language: "walk into a shop" is in the line of Saying hello. A line is a sentence, so it is searched
 * by its telling words, in any order and form. The others say nothing alone: someone who types "want"
 * or « chose » looks for the word, although ten lines have it.
 */
class SituationSearch(private val situations: List<Situation>) {
    private val names = NameSearch(situations) { listOfNotNull(it.title, it.titleFr) }

    /** The telling words of each situation's name and line, in one language and then the other. */
    private val lines by lazy {
        situations.map { s ->
            listOf(
                telling(s.title + " " + s.prompt).flatMapTo(HashSet(), ::inEnglish),
                telling(s.titleFr.orEmpty() + " " + s.promptFr.orEmpty()).toHashSet(),
            )
        }
    }

    fun search(query: String): List<Situation> = (names.search(query) + byLine(query)).distinct()

    private fun byLine(query: String): List<Situation> {
        // No line is as long, and someone who pastes a page isn't looking for one.
        if (query.length > LONGEST) return emptyList()
        val typed = telling(query)
        val found = holding(typed)
        // "Walk into th" is on its way to "the", and what "walk" found stays until then.
        val passing = typed.size > 1 && PASSED_OVER.any { it.startsWith(typed.last()) }
        return if (found.isEmpty() && passing) holding(typed.dropLast(1)) else found
    }

    /** The situations whose line has every word of [typed], in either language. */
    private fun holding(typed: List<String>): List<Situation> {
        if (typed.isEmpty()) return emptyList()
        // The last word may still be on its way, which its length or the words before it make up for.
        val start = typed.last().takeIf { it.length > 4 || typed.size > 1 }
        val wanted = listOf(typed.map(::inEnglish), typed.map(::inFrench))
        return situations.filterIndexed { i, _ ->
            lines[i].zip(wanted).any { (line, words) ->
                words.withIndex().all { (at, forms) ->
                    forms.any { it in line } || start != null && at == words.lastIndex && line.any { it.startsWith(start) }
                }
            }
        }
    }

    companion object {
        private const val LONGEST = 150

        private val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

        private fun telling(text: String): List<String> =
            EnglishSayings.opened(BrowseSearch.normalize(text, strictAccents = false)).split(NOT_A_WORD).filter(::isTelling).distinct()

        private fun isTelling(word: String): Boolean = word.length > 1 && word !in PASSED_OVER

        /** [word] with what it may be a form of, in every spelling: "walking" with "walk", "guests" with "guest", "apologize" with "apologise". */
        private fun inEnglish(word: String): Set<String> {
            val plain = EnglishPlurals.singulars(word) + EnglishInflections.meanings(word).map { it.removePrefix("to ") }
            return (listOf(word) + plain.filter(::isTelling)).flatMapTo(LinkedHashSet()) { form -> EnglishVariant.entries.map { EnglishSpelling.convert(form, it) } }
        }

        /** [word] with the form a line has of a verb: « entrez » for « entrer », « répondez » for « répondre ». */
        private fun inFrench(word: String): Set<String> =
            if (INFINITIVE_ENDINGS.any(word::endsWith)) setOf(word, word.dropLast(2) + "ez") else setOf(word)

        private val INFINITIVE_ENDINGS = listOf("er", "ir", "re")

        /** The words that tell no situation from another, without accents: those most lines hold, and everyday ones that one line happens to have. */
        private val PASSED_OVER = ContentSearch.SMALL_WORDS + setOf(
            "about", "again", "against", "also", "am", "an", "another", "asks", "at", "back", "be", "before", "being", "bring", "but",
            "cannot", "coming", "did", "do", "does", "doing", "down", "either", "else", "fact", "find", "friend", "fully", "genuinely",
            "get", "getting", "give", "giving", "good", "happen", "happened", "hard", "have", "having", "if", "just", "know", "later",
            "let", "made", "make", "my", "need", "not", "often", "only", "other", "place", "point", "putting", "said", "say", "saying",
            "says", "second", "see", "set", "shares", "side", "so", "someone", "something", "tell", "telling", "tells", "then", "thing",
            "this", "time", "together", "top", "two", "unless", "want", "way", "well", "when", "why", "will", "would", "wrong",
            "ai", "aller", "ami", "arrive", "arriver", "au", "aussi", "autre", "avant", "avez", "avoir", "avons", "besoin", "bien",
            "bonne", "ca", "ceci", "cela", "chose", "coup", "demande", "demander", "deux", "dire", "dit", "dites", "donner", "donnez",
            "dont", "egal", "etes", "etre", "faire", "fait", "faut", "font", "force", "il", "je", "laquelle", "lui", "mais", "mettre",
            "moins", "mon", "montrer", "ne", "non", "ont", "parle", "parler", "part", "plus", "pourquoi", "proposez", "qu", "quand",
            "quelqu", "quelque", "quoi", "reagir", "savoir", "seconde", "sentez", "seulement", "si", "sommes", "sont", "souvent", "suis",
            "suite", "tard", "temps", "tout", "trouver", "voulez", "vrai", "vraiment", "vue",
        )
    }
}
