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
import app.ouilearn.core.answer.CardPrompt
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.text.GrammarWord
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.WordMarker
import kotlin.math.abs
import kotlin.random.Random

/** Turns deck entries into what the phrase trainers ask about. */
object PhraseItems {
    /**
     * The phrases of [kind] a learner in [region] can be asked. [handWritten] are the core and topics
     * decks, whose examples are written for the card, so a gap can be cut out of them with [marker];
     * [wordList] is the frequency deck, which only adds the linking adverbs in [LinkingWords] (its
     * examples come from Wiktionary and often show another sense). Slang and vulgar cards, unlisted
     * ones and the other region's cards are left out.
     */
    fun build(
        kind: PhraseKind,
        region: Region,
        handWritten: List<Entry>,
        wordList: List<Entry> = emptyList(),
        grammar: List<GrammarWord> = emptyList(),
        marker: WordMarker? = null,
    ): List<PhraseItem> {
        val cards = handWritten.filter { it.type in kind.types && usable(it, region) }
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
                id = g.card ?: (GrammarWords.PREFIX + g.term),
                term = g.term,
                meanings = listOf(g.en.replace(BRACKETS, "").replace(SPACES, " ").trim().trimEnd(',', ';')),
                level = level,
                functions = functions,
                card = g.card != null,
                shape = PhraseShape.of(g.term, pos = null, kind),
                note = g.note,
            )
        }
        return cards + adverbs + words
    }

    /**
     * [count] of [items] at [level], or the nearest one that has any. Each [day] goes on where the one
     * before stopped, so none comes back before the others have had their turn.
     */
    fun toRead(items: List<PhraseItem>, level: Level, day: Long, count: Int): List<PhraseItem> {
        val near = items.map { it.level }.toSet().minByOrNull { abs(it.ordinal - level.ordinal) } ?: return emptyList()
        // In an order of its own, since the deck lists its phrases by subject.
        val order = items.filter { it.level == near }.sortedBy { it.id }.shuffled(Random(ORDER_SEED))
        return List(minOf(count, order.size)) { order[(day * count + it).mod(order.size)] }
    }

    private const val ORDER_SEED = 1

    private fun usable(entry: Entry, region: Region): Boolean =
        !entry.unlisted && entry.en.isNotEmpty() && (entry.region == Region.All || entry.region == region) && entry.register !in HIDDEN

    private fun item(entry: Entry, region: Region, marker: WordMarker?, kind: PhraseKind, functions: Set<LinkFunction>): PhraseItem {
        val term = entry.term
        val examples = entry.examplesFor(region, includeOther = false).map { ex ->
            val mark = marker?.marks(ex.fr)?.firstOrNull { it.word.id == entry.id }
            // The marker reads « bien qu'il » and « quoique » as grammar words and misses « j'ai raté
            // mon train » for rater son train, so what it doesn't give back is looked for word by word.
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
        val others = (entry.variants + entry.synonyms).map { it.term } + term.split(AnswerChecker.SLASH)
        val elsewhere = (entry.variants + entry.synonyms).filter { region != Region.All && it.region != Region.All && it.region != region }.map { it.term }
        return PhraseItem(
            id = entry.id,
            term = term,
            meanings = entry.en,
            asked = CardPrompt.meanings(entry, PhraseItem.SHOWN).joinToString("; "),
            level = entry.level,
            functions = functions,
            examples = examples,
            others = others.map { it.trim() }.filter { it.isNotEmpty() && it != term }.toSet(),
            shape = PhraseShape.of(term, entry.pos, kind),
            note = entry.notes,
            elsewhere = elsewhere.map { it.trim() }.toSet(),
            families = PhraseFamily.among(entry.tags),
        )
    }

    private val HIDDEN = setOf(Register.Slang, Register.Vulgar)
    private val BRACKETS = Regex("""\s*\([^)]*\)""")
    private val SPACES = Regex("\\s+")
}
