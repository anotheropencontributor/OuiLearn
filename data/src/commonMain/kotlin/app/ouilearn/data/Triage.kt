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

package app.ouilearn.data

import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EasierWord
import app.ouilearn.data.db.Flag

/** How the learner sorted an easier word: to learn, not sure, already known, or not wanted. */
enum class Sort { Learn, Unsure, Familiar, Ignore }

object Triage {
    /** True while the cards still look exactly as sorting left them, so undoing loses nothing. */
    fun canUndo(cards: List<CardEntity>, sort: Sort): Boolean = cards.isNotEmpty() && cards.all { card ->
        card.reps == 0 && when (sort) {
            Sort.Learn -> card.flag == Flag.None && card.priority > 0
            // A listening card added since the word was sorted is new and has no mark: Not sure isn't copied to it.
            Sort.Unsure -> card.flag == Flag.Shaky ||
                (card.direction == Direction.Listening && card.flag == Flag.None && card.state == CardState.New)
            Sort.Familiar -> card.flag == Flag.Mastered
            Sort.Ignore -> card.flag == Flag.Ignored
        }
    } && (sort != Sort.Unsure || cards.any { it.flag == Flag.Shaky })

    /**
     * The [words] of a level, rarest first as they come, with those of each topic shared out over the whole level.
     * Films seldom name a nationality, so by rarity alone half the first adjectives were countries. As among new
     * cards, the words of the other region come last, and before that the core deck's come after the others.
     *
     * [words] has to have the sorted ones as well. Shared out over what is left, a small topic would move back
     * with each word sorted, and only come at the end.
     */
    fun inTurn(words: List<EasierWord>): List<EasierWord> =
        words.groupBy { Triple(it.elsewhere, it.phrase, it.topic) }.values
            .flatMap { group -> group.mapIndexed { i, word -> word to (i + 0.5) / group.size } }
            .sortedWith(compareBy({ it.first.elsewhere }, { it.first.phrase }, { it.second }))
            .map { it.first }
}

/**
 * The mark a word has, from its cards: what `flagRank` says in a list. Not sure goes card by card, so
 * the word no longer has it once one card has settled.
 */
fun List<CardEntity>.mark(): Flag = when {
    any { it.flag == Flag.Ignored } -> Flag.Ignored
    any { it.flag == Flag.Mastered } -> Flag.Mastered
    any { it.flag == Flag.Shaky } && none { it.flag == Flag.None && it.pastSteps } -> Flag.Shaky
    else -> Flag.None
}

/** Whether the learner knows the word these cards are of, by the one rule for that (docs/STUDYING.md). */
fun List<CardEntity>.known(): Boolean = when (mark()) {
    Flag.Mastered -> true
    Flag.None -> any { it.pastSteps }
    else -> false
}

private val CardEntity.pastSteps: Boolean get() = reps > 0 && state in PAST_STEPS

private val PAST_STEPS = setOf(CardState.Review, CardState.Relearning)

/** Something kept outside the database that names entries, and so follows them when their IDs change. */
fun interface RenamesIds {
    fun rename(table: IdTable)
}
