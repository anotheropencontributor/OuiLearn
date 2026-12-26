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
 * that could be several cards opens none.
 */
object AlternativeCards {

    /** The spellings [term] can be found by, the exact one first. */
    fun keys(term: String): Set<String> = buildSet {
        val plain = tidy(term)
        add(plain)
        // The branches of « se rendre compte de / que » and « avoir faim / avoir soif », without what a bracket or a plus explains.
        for (branch in plain.split(" / ")) {
            val bare = tidy(branch.replace(BRACKETED, " ").substringBefore(" + ").replace(CLOSING, ""))
            if (bare.isEmpty()) continue
            add(bare)
            LINK_WORDS.firstOrNull { bare.endsWith(it) }?.let { add(bare.removeSuffix(it)) }
        }
    }

    /** The spellings to look up for [alt]: its own, and that of the verb for « se marrer ». */
    fun lookups(alt: Alternative): Set<String> {
        val own = spellings(alt.term)
        return own + own.mapNotNull(::withoutPronoun)
    }

    /**
     * The card [alt] opens on [entry]'s page, or null when none is certain. [candidates] are the cards
     * that share one of its [lookups], unlisted ones included: a word whose card is unlisted opens
     * nothing, and neither does its everyday namesake.
     */
    fun cardFor(alt: Alternative, entry: Entry, candidates: Collection<Entry>): String? {
        alt.card?.let { return it }
        if (alt.term in OTHER_SENSES[entry.id].orEmpty()) return null
        val others = candidates.filter { it.id != entry.id }
        val exact = others.filter { tidy(it.term) == tidy(alt.term) }
        val card = if (exact.isNotEmpty()) sameSpelling(entry, exact) else otherSpelling(alt, entry, others)
        return card?.takeIf { !it.unlisted && (alt.region == Region.All || it.region == Region.All || it.region == alt.region) }?.id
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
        return setOf(plain, tidy(plain.replace(BRACKETED, " ").substringBefore(" + ").replace(CLOSING, ""))).filterTo(LinkedHashSet()) { it.isNotEmpty() }
    }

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
    private val CLOSING = Regex("""[\s!?….]+$""")
    private val LINK_WORDS = listOf(" de", " à", " que")

    /**
     * Words whose card teaches another sense only, by the ID of the card that names them: « pompe » is
     * slang for a shoe, and its card is a pump or a push-up. BundledDeckTest fails on one that is no
     * longer needed.
     */
    internal val OTHER_SENSES: Map<String, Set<String>> = mapOf(
        "lx-accelerateur-noun" to setOf("champignon"),
        "lx-babiller-verb" to setOf("jaser"),
        "lx-blairer-verb" to setOf("sentir"),
        "lx-bretteur-noun" to setOf("ferrailleur"),
        "lx-cafteur-noun" to setOf("balance"),
        "lx-chaussure-noun" to setOf("pompe"),
        "lx-clamser-verb" to setOf("claquer"),
        "lx-damnation-noun" to setOf("salut"),
        "lx-demanger-verb" to setOf("gratter"),
        "lx-derouillee-noun" to setOf("correction"),
        "lx-discotheque-noun" to setOf("boîte"),
        "lx-dragueur-noun" to setOf("coureur"),
        "lx-espadrille-noun" to setOf("basket"),
        "lx-extrait-noun" to setOf("passage"),
        "lx-faible-noun" to setOf("fort"),
        "lx-faux-adv" to setOf("juste"),
        "lx-figure-adj" to setOf("propre"),
        "lx-final-noun" to setOf("finale"),
        "lx-gonflant-adj" to setOf("lourd"),
        "lx-gruger-verb" to setOf("rouler"),
        "lx-imbibe-adj" to setOf("blindé", "bleu"),
        "lx-litteral-adj" to setOf("propre"),
        "lx-mechant-noun" to setOf("gentil"),
        "lx-passe-partout-noun" to setOf("passe"),
        "lx-presbytere-noun" to setOf("cure"),
        "lx-prestidigitateur-noun" to setOf("manipulateur"),
        "lx-propension-noun" to setOf("disposition"),
        "lx-proxenete-noun" to setOf("maquereau"),
        "lx-rappliquer-verb" to setOf("se ramener"),
        "lx-round-noun" to setOf("reprise"),
        "lx-second-noun" to setOf("aide"),
        "lx-tank-noun" to setOf("char"),
        "lx-tournesol-noun" to setOf("soleil"),
        "lx-trame-noun" to setOf("chaîne"),
        "lx-trucider-verb" to setOf("descendre", "refroidir"),
        "lx-vivace-adj" to setOf("rustique"),
        "lx-vomi-noun" to setOf("gerbe"),
        "mis-a-part" to setOf("sauf"),
        "peter-une-coche" to setOf("s'emporter"),
        "tp-planter" to setOf("geler"),
        "tp-relou" to setOf("lourd"),
    )
}
