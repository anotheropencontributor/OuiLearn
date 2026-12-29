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

package app.ouilearn.core.deck

import app.ouilearn.core.reading.GlossaryCards

/**
 * Which card a synonym or an opposite opens when the deck doesn't name one in [Alternative.card].
 * It is worked out when a word's page is shown and only decides what a tap opens. It never becomes
 * [Alternative.card], which also changes how answers are marked and which cards start on one day.
 *
 * The card has the same spelling and is the same kind of word: « gros » on « grand » is the adjective,
 * not « le gros de ». Where the spelling is written another way (« se rendre compte » and « se rendre
 * compte de / que ») or belongs to a verb without its pronoun, the English has to agree too. A word
 * that could be several cards opens none. What the rules can't tell is named in [LINKS].
 */
object AlternativeCards {

    /** The spellings [term] can be found by, the exact one first. */
    fun keys(term: String): Set<String> = buildSet {
        val plain = tidy(term)
        add(plain)
        // The branches of « se rendre compte de / que » and « moi aussi / moi non plus ».
        for (branch in plain.split(" / ")) {
            val bare = bare(branch)
            if (bare.isEmpty()) continue
            add(bare)
            LINK_WORDS.firstOrNull { bare.endsWith(it) }?.let { add(bare.removeSuffix(it)) }
        }
    }

    /** Where the notation of [term] stands: « + infinitif », « qqn ». It is no French to look up. */
    fun notation(term: String): List<IntRange> = NOTATION.findAll(term).map { it.range }.toList()

    /**
     * What a tap on [alt] opens on [entry]'s page: its card, the page of a grammar word, or else the sheet
     * of each of its words. [grammar] has the headword of each grammar word by the [keys] of its spellings.
     * Null for a word whose card may teach something else, since a wrong meaning is worse than none.
     */
    fun opens(alt: Alternative, entry: Entry, candidates: Collection<Entry>, grammar: Map<String, String>): AlternativeTarget? {
        alt.card?.let { return AlternativeTarget.Card(it) }
        val link = LINKS[alt.term]?.takeIf { it != entry.id }?.let(AlternativeTarget::Card)
        val otherSense = alt.term in OTHER_SENSES[entry.id].orEmpty()
        // A variant without a card is the entry's own word in another form.
        if (alt in entry.variants) return link ?: AlternativeTarget.Words.takeUnless { otherSense }
        if (!otherSense) (cardFor(alt, entry, candidates)?.let(AlternativeTarget::Card) ?: link)?.let { return it }
        lookups(alt).firstNotNullOfOrNull(grammar::get)?.let { return AlternativeTarget.Grammar(it) }
        val unsure = otherSense || candidates.any { it.id != entry.id && it.type != EntryType.Sentence && tidy(it.term) == tidy(alt.term) }
        return if (unsure) null else AlternativeTarget.Words
    }

    /** The spellings to look up for [alt]: its own, and that of the verb for « se marrer ». */
    fun lookups(alt: Alternative): Set<String> {
        val own = spellings(alt.term)
        return own + own.mapNotNull(::withoutPronoun)
    }

    /**
     * The card [alt] opens on [entry]'s page, or null when none is certain. [candidates] are the cards
     * that share one of its [lookups], unlisted ones included: a word whose card is unlisted opens
     * nothing, and neither does its everyday namesake. A [rare][Entry.rare] word's card does open, and so does any
     * from a page that is unlisted itself.
     */
    fun cardFor(alt: Alternative, entry: Entry, candidates: Collection<Entry>): String? {
        alt.card?.let { return it }
        if (alt.term in OTHER_SENSES[entry.id].orEmpty()) return null
        // A lesson's sentence may have the very words of an expression's card: « Joyeux anniversaire ! ».
        val others = candidates.filter { it.id != entry.id && (it.type != EntryType.Sentence || entry.type == EntryType.Sentence) }
        val exact = others.filter { tidy(it.term) == tidy(alt.term) }
        val card = if (exact.isNotEmpty()) sameSpelling(entry, exact) else otherSpelling(alt, entry, others)
        return card?.takeIf { (!it.unlisted || it.rare || entry.unlisted) && (alt.region == Region.All || it.region == Region.All || it.region == alt.region) }?.id
    }

    private fun sameSpelling(entry: Entry, cards: List<Entry>): Entry? {
        val kind = kind(entry)
        val same = cards.filter { kind != null && kind(it) == kind }
        if (same.isNotEmpty()) return same.singleOrNull() ?: same.singleOrNull { sharesMeaning(entry, it) }
        cards.singleOrNull()?.let { if (kind == null || kind(it) == null) return it }
        return cards.singleOrNull { sharesMeaning(entry, it) }
    }

    private fun otherSpelling(alt: Alternative, entry: Entry, cards: List<Entry>): Entry? {
        val own = spellings(alt.term)
        val verbs = own.mapNotNull(::withoutPronoun)
        return cards.filter { card ->
            val keys = keys(card.term)
            when {
                keys.any { it in own } -> sharesMeaning(entry, card)
                kind(card) == Kind.Verb && keys.any { it in verbs } -> own.any { teaches(card, it) } || sharesMeaning(entry, card)
                else -> false
            }
        }.singleOrNull()
    }

    /** Whether [card]'s meanings name the verb with its pronoun: "(se tromper) to be wrong". « Planter » says nothing of « se planter ». */
    private fun teaches(card: Entry, verb: String): Boolean {
        val named = Regex("""(^|[\s(])${Regex.escape(verb)}($|[\s,)])""")
        return card.en.any { named.containsMatchIn(tidy(it)) }
    }

    private fun spellings(term: String): Set<String> {
        val plain = tidy(term)
        return setOf(plain, bare(plain)).filterTo(LinkedHashSet()) { it.isNotEmpty() }
    }

    /** Without what a bracket, a plus, or « qqn » explains: « embêter » for « embêter qqn ». */
    private fun bare(term: String): String = tidy(tidy(term.replace(BRACKETED, " ").substringBefore(" + ").replace(CLOSING, "")).replace(SOMEONE, ""))

    private fun withoutPronoun(term: String): String? =
        (term.removePrefix("se ").takeIf { it != term } ?: term.removePrefix("s'").takeIf { it != term })?.takeIf { ' ' !in it }

    /** The labels are left out: two meanings that are both "(informal)" have nothing in common yet. */
    private fun sharesMeaning(a: Entry, b: Entry): Boolean =
        a.en.any { x -> b.en.any { y -> GlossaryCards.sameMeaning(x.replace(LABELS, " "), y.replace(LABELS, " ")) } }

    private fun tidy(term: String): String = term.lowercase().replace('’', '\'').replace(SPACES, " ").trim()

    private enum class Kind { Noun, Adjective, Verb, Adverb }

    /** Null for a phrase and for a card that doesn't say: those can stand for a word of any kind. */
    private fun kind(entry: Entry): Kind? = when (PartOfSpeech.of(entry.pos)) {
        PartOfSpeech.Noun -> Kind.Noun
        PartOfSpeech.Adjective -> Kind.Adjective
        PartOfSpeech.Verb, PartOfSpeech.PronominalVerb, PartOfSpeech.VerbPhrase -> Kind.Verb
        PartOfSpeech.Adverb -> Kind.Adverb
        else -> null
    }

    private val SPACES = Regex("""\s+""")
    private val BRACKETED = Regex("""\([^)]*\)""")
    private val LABELS = Regex("""\b(informal|slang|literary|dated|pejorative|humorous|Québec|France)\b""")
    private val NOTATION = Regex("""\+[^/)]*|\bqq(n|ch)\b""")
    private val SOMEONE = Regex("""( (à|de|sur|pour|contre|avec))? qq(n|ch)$""")
    private val CLOSING = Regex("""[\s!?….]+$""")
    private val LINK_WORDS = listOf(" de", " à", " que")

    /**
     * Words whose card teaches another sense only, by the ID of the card that names them: « sauf » beside
     * « mis à part » is except, and its card is safe. BundledDeckTest fails on one that is no longer needed.
     */
    internal val OTHER_SENSES: Map<String, Set<String>> = mapOf(
        "a-part" to setOf("sauf"),
        "excepte" to setOf("sauf"),
        "hormis" to setOf("sauf"),
        "lx-toilette-noun" to setOf("toilette"),
        "mis-a-part" to setOf("sauf"),
        "vis-a-vis-de" to setOf("envers"),
    )
}

/** What a tap on a synonym, an opposite, or a variant opens. */
sealed interface AlternativeTarget {
    data class Card(val id: String) : AlternativeTarget

    /** A small word such as « donc », by its headword in `grammar.json`. */
    data class Grammar(val term: String) : AlternativeTarget

    /** A phrase that isn't worth a card, such as « je suis ravi pour toi »: each word opens its own sheet, as in an example. */
    data object Words : AlternativeTarget
}
