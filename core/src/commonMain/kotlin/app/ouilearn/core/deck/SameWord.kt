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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict

/**
 * Finds the deck's card that says the same as one of the learner's own, so that their pages can offer
 * to join the two. The French has to be written the same, accents included, and the English has to be
 * one of the deck card's meanings: « poêle » as "stove" isn't the card for a frying pan. A card that could
 * stand for several gets no offer.
 */
object SameWord {
    private val checker = AnswerChecker()

    /** The spellings to look the deck's card up by, or none for a card that can't have one: a sentence, or the rule of a noun ending. */
    fun lookups(own: Entry): Set<String> {
        if (own.type == EntryType.Sentence || own.term.startsWith("-") || own.en.isEmpty()) return emptySet()
        return spellings(own.term)
    }

    /** How the deck may write [term], the learner's: without its article, or as before or after the spelling reform. */
    fun spellings(term: String): Set<String> {
        val keys = AlternativeCards.keys(TypedNoun.read(term).word) + AlternativeCards.keys(term)
        return keys + keys.filter { ' ' !in it }.flatMap(ReformSpelling::spellings)
    }

    /** The one of [cards], which share a spelling with [own], that says the same. Null when none or several do. */
    fun cardFor(own: Entry, cards: Collection<Entry>): Entry? {
        val spellings = lookups(own)
        val same = cards.filter { card ->
            card.id != own.id && card.type != EntryType.Sentence && keys(card).any(spellings::contains) && sameKind(own, card) && own.en.any { says(card, it) }
        }
        val one = same.singleOrNull()
            ?: same.filter { card -> own.en.any { mine -> card.en.any { it.equals(mine, ignoreCase = true) } } }.singleOrNull()
            ?: same.singleOrNull { it.term == TypedNoun.read(own.term).word }
            // « Ce » is on the card « ce / cet / cette » as it is, and only a part of « ce qui / ce que ».
            ?: same.singleOrNull { TypedNoun.read(own.term).word in it.term.split(SLASH) }
        return one?.takeIf { !it.unlisted }
    }

    /** The meanings of [own] that [card] doesn't have. */
    fun ownMeanings(own: Entry, card: Entry): List<String> = own.en.filterNot { mine -> parts(mine).all { right(card, it) } }

    /** « moi aussi / moi non plus » teaches two phrases, each with its English, so half of it isn't the same card. */
    private fun keys(card: Entry): Set<String> {
        val pair = SLASH in card.term && card.en.any { SLASH in it }
        return AlternativeCards.keys(card.term).let { keys -> if (pair) keys.filterTo(HashSet()) { SLASH in it } else keys }
    }

    /** A noun with its article is no verb or adjective, and "to laugh" is no noun. */
    private fun sameKind(own: Entry, card: Entry): Boolean {
        val noun = PartOfSpeech.of(card.pos).let { it == PartOfSpeech.Noun || it == PartOfSpeech.Abbreviation }
        if (noun && own.en.all { it.startsWith("to ", ignoreCase = true) }) return false
        val gender = own.gender ?: TypedNoun.read(own.term).gender ?: return true
        if (card.pos != null && !noun) return false
        return feminine(gender) == null || feminine(card.gender) == null || feminine(gender) == feminine(card.gender)
    }

    private fun feminine(gender: Gender?): Boolean? = when (gender) {
        null, Gender.Both -> null
        Gender.Masculine, Gender.MasculinePlural -> false
        Gender.Feminine, Gender.FemininePlural -> true
    }

    /** A note in brackets doesn't have to be the card's: "my (before a feminine noun)" is the "my" of « mon / ma ». */
    private fun says(card: Entry, meaning: String) =
        listOf(meaning, meaning.replace(BRACKET, " ").trim()).distinct().filter { it.isNotEmpty() }.any { said -> right(card, said) || parts(said).any { right(card, it) } }

    private fun parts(meaning: String) = meaning.split(',', '/', ';').map { it.trim() }.filter { it.isNotEmpty() }

    /** An explicit meaning doesn't count: the offer names the card's meanings, and can't name that one. */
    private fun right(card: Entry, meaning: String): Boolean =
        checker.checkEnglish(meaning, card.copy(explicit = emptyList(), explicitAnswers = emptyList())).verdict !in NOT_RIGHT

    private val NOT_RIGHT = setOf(Verdict.Wrong, Verdict.Close)
    private val BRACKET = Regex("""\s*\([^)]*\)\s*""")
    private const val SLASH = " / "
}
