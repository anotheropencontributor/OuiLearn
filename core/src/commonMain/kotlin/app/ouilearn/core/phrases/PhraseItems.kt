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

package app.ouilearn.core.phrases

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.text.GrammarWord
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.WordMarker

/** Turns deck entries into what the phrase trainers ask about. */
object PhraseItems {
    /**
     * The phrases of [kind] a learner in [region] can be asked. [handWritten] are the core and topics
     * decks, whose examples are written for the card, so a gap can be cut out of them with [marker];
     * [wordList] is the frequency deck, which only adds the linking adverbs in [LinkingWords] (its
     * examples come from Wiktionary and often show another sense). Slang and vulgar cards, unlisted
     * ones and the other region's cards with nothing to stand in for them are left out.
     */
    fun build(
        kind: PhraseKind,
        region: Region,
        handWritten: List<Entry>,
        wordList: List<Entry> = emptyList(),
        grammar: List<GrammarWord> = emptyList(),
        marker: WordMarker? = null,
    ): List<PhraseItem> {
        val usableCards = handWritten.filter { it.type in kind.types && usable(it, region) }
        // A card's own phrase wins over another card standing in for it: France learners get the
        // « c'est dommage » card (it's a pity), not Québec's « c'est poche » shown as « c'est dommage ».
        val own = usableCards.filter { !otherRegion(it, region) }.map { PhraseDrill.key(it.termFor(region)) }.toSet()
        val cards = usableCards
            .filter { !otherRegion(it, region) || PhraseDrill.key(standIn(it, region)!!.term) !in own }
            .map { entry ->
                item(entry, region, marker, kind, functions = if (kind == PhraseKind.LinkingWords) LinkFunction.of(entry.uses) else emptySet())
            }
        if (kind != PhraseKind.LinkingWords) return cards
        val adverbs = wordList.filter { it.term in LinkingWords.words && usable(it, region) }.map { entry ->
            item(entry, region, marker = null, kind, functions = LinkingWords.words.getValue(entry.term))
        }
        val words = grammar.mapNotNull { g ->
            val (level, functions) = LinkingWords.grammar[g.term] ?: return@mapNotNull null
            PhraseItem(
                id = GrammarWords.PREFIX + g.term,
                term = g.term,
                meanings = listOf(g.en.replace(BRACKETS, "").replace(SPACES, " ").trim().trimEnd(',', ';')),
                level = level,
                functions = functions,
                card = false,
                shape = PhraseShape.of(g.term, pos = null, kind),
                note = g.note,
            )
        }
        return cards + adverbs + words
    }

    private fun usable(entry: Entry, region: Region): Boolean {
        if (entry.unlisted || entry.en.isEmpty()) return false
        if (otherRegion(entry, region)) return standIn(entry, region) != null
        return entry.registerFor(region) !in HIDDEN
    }

    private fun otherRegion(entry: Entry, region: Region) = entry.region != Region.All && entry.region != region

    /**
     * What a learner is asked for the other region's phrase: its equivalent marked for their own
     * region (« faire du stop » for faire du pouce), never a plain gloss like « beaucoup » for en
     * masse, or a single word such as « derrière », which are not expressions to learn. Null leaves
     * the card out.
     */
    private fun standIn(entry: Entry, region: Region): Alternative? =
        entry.variants.filter { it.region == region && it.register !in HIDDEN && ' ' in it.term.trim() }
            .minByOrNull { if (it.register == null || it.register == Register.Neutral) 0 else 1 }

    private fun item(entry: Entry, region: Region, marker: WordMarker?, kind: PhraseKind, functions: Set<LinkFunction>): PhraseItem {
        val term = if (otherRegion(entry, region)) standIn(entry, region)!!.term else entry.termFor(region)
        val examples = entry.examplesFor(region, includeOther = false).map { ex ->
            // The marker only knows the headword, not the form another region is given.
            val mark = if (marker != null && term == entry.term) marker.marks(ex.fr).firstOrNull { it.word.id == entry.id } else null
            // The marker reads « bien qu'il » and « quoique » as grammar words and misses « j'ai raté
            // mon train » for rater son train, so what it doesn't give back is looked for word by word.
            // That also finds « faire du stop » in the example written for France on faire du pouce.
            // « mon copain / ma copine » is either one in a sentence.
            val sides = if (" / " in term && term.none { it == '+' || it == '…' }) term.split(AnswerChecker.SLASH).map { it.trim() } else emptyList()
            val found = if (mark == null && marker != null) {
                ConstructionGaps.find(term, ex.fr) ?: sides.firstNotNullOfOrNull { ConstructionGaps.find(it, ex.fr) }
            } else {
                null
            }
            when {
                mark != null -> PhraseExample.at(ex.fr, ex.en, mark.start, mark.end)
                found != null -> PhraseExample.at(ex.fr, ex.en, found.first, found.last + 1)
                else -> PhraseExample(ex.fr, ex.en)
            }
        }
        val others = (entry.variants + entry.synonyms).map { it.term } + entry.term.split(AnswerChecker.SLASH) + term.split(AnswerChecker.SLASH)
        val elsewhere = (entry.variants + entry.synonyms).filter { region != Region.All && it.region != Region.All && it.region != region }.map { it.term } +
            (if (otherRegion(entry, region)) entry.term.split(AnswerChecker.SLASH) else emptyList())
        return PhraseItem(
            id = entry.id,
            term = term,
            meanings = entry.en,
            level = entry.level,
            functions = functions,
            examples = examples,
            others = others.map { it.trim() }.filter { it.isNotEmpty() && it != term }.toSet(),
            shape = PhraseShape.of(term, entry.pos, kind),
            // A note is about the card's own phrase, so a stand-in from the other region goes without.
            note = entry.notes?.takeIf { term == entry.termFor(region) && !otherRegion(entry, region) },
            elsewhere = elsewhere.map { it.trim() }.toSet(),
        )
    }

    private val HIDDEN = setOf(Register.Slang, Register.Vulgar)
    private val BRACKETS = Regex("""\s*\([^)]*\)""")
    private val SPACES = Regex("\\s+")
}
