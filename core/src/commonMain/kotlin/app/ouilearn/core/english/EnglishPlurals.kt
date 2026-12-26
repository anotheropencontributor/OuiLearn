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

package app.ouilearn.core.english

/** English nouns in the plural, for a search: a card's meaning has them in the singular. */
object EnglishPlurals {
    /**
     * What [text] may be the plural of, by its last word: "wolves" gives "wolf", "ice creams" gives
     * "ice cream". Lower case. Some of it isn't a word ("houses" gives "hous" too), so compare it with whole meanings only.
     */
    fun singulars(text: String): List<String> {
        val start = text.lastIndexOf(' ') + 1
        val word = text.substring(start)
        if (word in NO_PLURAL) return emptyList()
        val found = IRREGULAR[word]?.let(::listOf) ?: regular(word)
        return found.map { text.substring(0, start) + it }
    }

    /** Whether [word] ends in what takes "es" and not "s": "boxes" is of "box", and "interes" isn't of "inter". */
    internal fun takesEs(word: String): Boolean = ES_AFTER.any { word.endsWith(it) }

    /** Whether [word] is a plural no rule makes, as "leaves" and "lives" are. */
    fun isIrregular(word: String): Boolean = word in IRREGULAR

    private val ES_AFTER = listOf("s", "x", "z", "o", "ch", "sh")

    private fun regular(word: String): List<String> = when {
        word.length < 4 || !word.endsWith("s") || word.endsWith("ss") || word.endsWith("us") || word.endsWith("is") -> emptyList()
        word.endsWith("ies") -> listOf(word.dropLast(3) + "y", word.dropLast(1))
        word.endsWith("es") -> listOfNotNull(word.dropLast(1), word.dropLast(2).takeIf(::takesEs))
        else -> listOf(word.dropLast(1))
    }

    private val IRREGULAR = mapOf(
        "calves" to "calf",
        "elves" to "elf",
        "halves" to "half",
        "hooves" to "hoof",
        "knives" to "knife",
        "leaves" to "leaf",
        "lives" to "life",
        "loaves" to "loaf",
        "scarves" to "scarf",
        "sheaves" to "sheaf",
        "shelves" to "shelf",
        "thieves" to "thief",
        "wives" to "wife",
        "housewives" to "housewife",
        "midwives" to "midwife",
        "bookshelves" to "bookshelf",
        "wolves" to "wolf",
        "werewolves" to "werewolf",
        "men" to "man",
        "women" to "woman",
        "policemen" to "policeman",
        "firemen" to "fireman",
        "fishermen" to "fisherman",
        "businessmen" to "businessman",
        "snowmen" to "snowman",
        "gentlemen" to "gentleman",
        "children" to "child",
        "grandchildren" to "grandchild",
        "stepchildren" to "stepchild",
        "schoolchildren" to "schoolchild",
        "godchildren" to "godchild",
        "oxen" to "ox",
        "feet" to "foot",
        "teeth" to "tooth",
        "geese" to "goose",
        "mice" to "mouse",
        "dormice" to "dormouse",
        "lice" to "louse",
        "oases" to "oasis",
        "crises" to "crisis",
        "analyses" to "analysis",
        "diagnoses" to "diagnosis",
        "hypotheses" to "hypothesis",
        "parentheses" to "parenthesis",
        "theses" to "thesis",
        "criteria" to "criterion",
        "phenomena" to "phenomenon",
        "bacteria" to "bacterium",
        "cacti" to "cactus",
        "fungi" to "fungus",
        "stimuli" to "stimulus",
        "passers-by" to "passer-by",
        "passersby" to "passer-by",
        "mothers-in-law" to "mother-in-law",
        "fathers-in-law" to "father-in-law",
        "sisters-in-law" to "sister-in-law",
        "brothers-in-law" to "brother-in-law",
        "daughters-in-law" to "daughter-in-law",
        "sons-in-law" to "son-in-law",
    )

    /** Words with an s that means something else than more of them. */
    private val NO_PLURAL = setOf(
        "besides", "clothes", "does", "goods", "hers", "news", "ours", "pants", "sometimes", "thanks", "theirs", "yours",
    )
}
