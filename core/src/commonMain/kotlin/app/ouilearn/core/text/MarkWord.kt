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

package app.ouilearn.core.text

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PartOfSpeech

/** A deck entry, or a grammar word, that can be found in running text. */
data class MarkWord(
    val id: String,
    val term: String,
    val gloss: String,
    val level: Level,
    val pos: String? = null,
    /** Only used in France or only in Québec: never takes a spelling that an everyday word already has. */
    val regional: Boolean = false,
    /** A small grammar word from `grammar.json` (de, que, pendant): explained when tapped. */
    val grammar: Boolean = false,
    /** For a grammar word: how it is used, beyond the gloss. */
    val note: String? = null,
    /** For a grammar word: the id of the deck's card for it. Most have none. */
    val card: String? = null,
    /** The feminines of a noun of several words, « femme d'affaires » for « homme d'affaires »: `forms.json` has those of single words. */
    val feminine: List<String> = emptyList(),
    /** The same words written another way, « à coup de » for « à coups de »: see [app.ouilearn.core.deck.otherForms]. */
    val otherForms: List<String> = emptyList(),
    /** The exact form as it appeared in the sentence when tapped (e.g. "va" for "aller"). */
    val surface: String? = null,
    /** What the form tapped can also be: see [TextWord.other]. */
    val other: MarkWord? = null,
)

/** [word] was found at [start] until [end] (exclusive) in the text. */
data class WordMark(val start: Int, val end: Int, val word: MarkWord)

/**
 * One word of a text, as the learner can tap it: [start] until [end] (exclusive) is what they see,
 * [text] the word itself in lower case, and [word] what it means, or null for a word OuiLearn
 * doesn't know, such as a name. [other] is the word it can also be a form of, where the sentence
 * doesn't settle it for a learner: « déplacé » is out of place, and also « déplacer ». [until] is where the
 * expression that begins here ends, when words with cards of their own stand inside it: in « j'ai très
 * envie de », « ai » and « envie de » are two words that open « avoir envie de ».
 */
data class TextWord(val start: Int, val end: Int, val text: String, val word: MarkWord?, val other: MarkWord? = null, val until: Int = end)

/** Deck entries and grammar words resolved from a search or external Look up query. */
data class LookupMatches(
    val entries: List<MarkWord> = emptyList(),
    val grammar: List<MarkWord> = emptyList(),
    val singleWord: Boolean = false,
    /**
     * Ids found only because a longer form starts with the query (« put » finds « putain »), which
     * happens only when the query is no word by itself. Browse lists these as suggestions, but never
     * for an unlisted word: a few letters aren't a search for it.
     */
    val partial: Set<String> = emptySet(),
) {
    /** The entries the query is a whole word or form of, without the [partial] ones. */
    val whole: List<MarkWord> get() = entries.filter { it.id !in partial }
}

internal fun MarkWord.isVerb(): Boolean = pos.orEmpty().lowercase().startsWith("verb")

internal fun MarkWord.isNumber(): Boolean = !grammar && pos == PartOfSpeech.Numeral.french

internal fun MarkWord.isAdverb(): Boolean = !grammar && pos.orEmpty().lowercase().startsWith("adverb")

internal fun MarkWord.isAdjective(): Boolean = !grammar && pos.orEmpty().lowercase().startsWith("adj")

internal fun MarkWord.isNoun(): Boolean = !grammar && pos.orEmpty().lowercase().let { it.startsWith("nom") || it.startsWith("noun") }

/** A noun, or a hand-written card of unknown kind: what a determiner can come before. */
internal fun MarkWord.isNounLike(): Boolean {
    if (grammar) return false
    val p = pos?.lowercase() ?: return true
    return p.startsWith("nom") || p.startsWith("noun")
}

/** A verb's term without its « se »: « lever » for « se lever ». */
internal fun MarkWord.infinitive(): String = term.lowercase().let { if (it.startsWith("s")) REFLEXIVE.replace(it, "").trim() else it.trim() }

/** The verb card itself, not a conjugated form: « pour le manger ». */
internal fun MarkWord.isInfinitive(text: String): Boolean = isVerb() && infinitive() == text

/** Whether [text] is this verb's past participle, agreed or not: « partie », « faits ». */
internal fun MarkWord.hasParticiple(text: String): Boolean {
    if (!isVerb()) return false
    val lemma = infinitive()
    if (lemma.isEmpty() || ' ' in lemma) return false
    // Only « eu » and « été » begin with another letter than their verb, and this is asked of nearly every word.
    if (text.firstOrNull() != lemma[0] && lemma != "avoir" && lemma != "être") return false
    val pp = FrenchConjugator.pastParticiple(lemma) ?: return false
    return matchesParticiple(text, pp)
}

/** Whether [text] is also this verb's present: the participles in -t of « faire », « écrire », « cuire ». */
internal fun MarkWord.isPresentToo(text: String): Boolean {
    val lemma = infinitive()
    // « ouvert », « découvert », « offert »: the -rir verbs say « ouvre », « offre ».
    return text == FrenchConjugator.pastParticiple(lemma) && text.endsWith("t") && !lemma.endsWith("rir")
}

internal fun matchesParticiple(token: String, pp: String): Boolean {
    if (token == pp) return true
    if (token == "${pp}e" || token == "${pp}es") return true
    if (!pp.endsWith("s") && !pp.endsWith("x") && token == "${pp}s") return true
    return false
}
