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

import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag

/**
 * The cards of one study session: which comes next, which wait for their learning step, and what was
 * answered. It only keeps order. Saving, sound, and the clock are the screen's.
 *
 * In free [practice] answers are graded here and nowhere else: Again brings a card back a few cards
 * later, and no card waits for a step.
 */
class SessionCards(private val practice: Boolean = false) {
    /** What comes after an answer: a card, a wait until the next one is due (epoch ms), or the end. */
    sealed interface Next {
        data class Show(val card: CardEntity) : Next

        data class Wait(val until: Long) : Next

        data object Done : Next
    }

    /** The card on screen, null while the session waits or is over. */
    var current: CardEntity? = null
        private set

    private val queue = ArrayDeque<CardEntity>()

    /** Cards in their learning steps, in due order. */
    private val learning = mutableListOf<CardEntity>()
    private val answers = mutableListOf<Answered>()
    private val undos = ArrayDeque<Undo>()
    private val practiceSteps = ArrayDeque<PracticeStep>()
    private var ahead = false
    private var lastShown: CardEntity? = null

    /** How many cards are left after the one on screen. */
    val left: Int get() = queue.size + learning.size

    val canUndo: Boolean get() = undos.isNotEmpty() || practiceSteps.isNotEmpty()

    /** Whether the session has a card to show at [now] without waiting for a step. */
    fun hasReady(now: Long): Boolean = queue.isNotEmpty() || learning.any { it.due <= now }

    /** Those of [cards] the session doesn't hold yet. */
    fun newTo(cards: List<CardEntity>): List<CardEntity> {
        val held = (queue + learning + listOfNotNull(current)).mapTo(HashSet()) { it.entryId to it.direction }
        return cards.filter { held.add(it.entryId to it.direction) }
    }

    /** Takes [cards] in. Those in their learning steps wait apart from the rest. */
    fun add(cards: List<CardEntity>) {
        for (card in cards) if (card.stepping() && !practice) learning += card else queue += card
        learning.sortBy { it.due }
    }

    /**
     * Picks the next card. A card in its learning steps comes back only once its step is over, so
     * the time shown under each rating button is when the card really returns. Until then the rest
     * of the session goes first, unless the learner chose to go through those cards early
     * ([studyAhead]).
     */
    fun next(now: Long): Next {
        val next = when {
            learning.firstOrNull()?.let { it.due <= now } == true -> learning.removeAt(0)
            queue.isNotEmpty() -> queue.removeFirst()
            // Going ahead, the card just answered isn't the next one while another is waiting.
            ahead && learning.isNotEmpty() ->
                learning.removeAt(learning.indexOfFirst { last -> lastShown?.isSameCard(last) != true }.coerceAtLeast(0))
            else -> null
        }
        current = next
        if (next != null) {
            lastShown = next
            return Next.Show(next)
        }
        return learning.firstOrNull()?.let { Next.Wait(it.due) } ?: Next.Done
    }

    /** Stops waiting for learning steps to end, for the rest of the session. Cards that are due still come first. */
    fun studyAhead() {
        ahead = true
    }

    /** The card on screen was graded and saved: [updated] is how it is now. */
    fun answered(updated: CardEntity, rating: Rating, undo: Undo) {
        undos.addLast(undo)
        if (undos.size > MAX_UNDO) undos.removeFirst()
        if (updated.stepping()) wait(updated)
        answers += Answered(undo.before, again = rating == Rating.Again)
    }

    /** The card on screen was graded in free practice. */
    fun practised(rating: Rating) {
        val card = current ?: return
        val again = rating == Rating.Again
        practiceSteps.addLast(PracticeStep(card, again))
        if (practiceSteps.size > MAX_UNDO) practiceSteps.removeFirst()
        answers += Answered(card, again)
        if (again) queue.add(minOf(PRACTICE_AGAIN_GAP, queue.size), card)
    }

    /** The last saved answer that can still be taken back, which is then forgotten; null when there is none. */
    fun lastAnswer(): Undo? = undos.removeLastOrNull()

    /** Puts back the card of an answer that was taken back in the database. It is on screen again. */
    fun takeBack(undo: Undo) {
        learning.removeAll { it.isSameCard(undo.before) }
        putBack(undo.before)
    }

    /** Takes back the last answer of free practice, and returns its card, which is on screen again. */
    fun takeBackPractised(): CardEntity? {
        val step = practiceSteps.removeLastOrNull() ?: return null
        if (step.requeued) {
            val at = queue.indexOfFirst { it.isSameCard(step.card) }
            if (at >= 0) queue.removeAt(at)
        }
        putBack(step.card)
        return step.card
    }

    private fun putBack(card: CardEntity) {
        val answer = answers.indexOfLast { it.id == card.entryId && it.direction == card.direction }
        if (answer >= 0) answers.removeAt(answer)
        current?.let { shown ->
            when {
                shown.isSameCard(card) -> Unit
                // Kept in due order: a card studied ahead must not hold back one that is already due.
                shown.stepping() && !practice -> {
                    learning.add(0, shown)
                    learning.sortBy { it.due }
                }
                else -> queue.addFirst(shown)
            }
        }
        current = card
        lastShown = card
    }

    /** The learner marked the word [id] from the session: its cards leave, and nothing before can be undone. */
    fun marked(id: String, flag: Flag) {
        undos.clear()
        practiceSteps.removeAll { it.card.entryId == id }
        remove(id, forget = flag != Flag.Shaky)
    }

    /**
     * Drops the cards of word [id] that are still to come. Marked as known, put away, or deleted, it isn't a
     * word to look at again at the end either, so its answers go with [forget]. One marked Not sure is.
     */
    fun remove(id: String, forget: Boolean) {
        queue.removeAll { it.entryId == id }
        learning.removeAll { it.entryId == id }
        if (forget) answers.removeAll { it.id == id }
    }

    /** Drops the new cards of the words [ids] that are still to come. */
    fun removeNew(ids: Set<String>) {
        queue.removeAll { it.entryId in ids && it.state == CardState.New }
    }

    /** Forgets the answers to word [id] as ones to undo: it was changed since, and undoing would put the old state back. */
    fun keepAnswersTo(id: String) {
        undos.removeAll { it.before.entryId == id }
    }

    /**
     * The card on screen was answered in another session, and is now [latest]. It has had its turn, and
     * comes back here only for a step still to do.
     */
    fun answeredElsewhere(latest: CardEntity) {
        remove(latest.entryId, forget = false)
        if (latest.stepping()) wait(latest)
    }

    /** The word on screen changed without leaving the session: [latest] is its card on screen now, among [cards], all of its cards. */
    fun refresh(latest: CardEntity, cards: List<CardEntity>) {
        current = latest
        // The word's other direction may be waiting further on in the session.
        fun fresh(old: CardEntity) = if (old.entryId == latest.entryId) cards.firstOrNull { it.isSameCard(old) } ?: old else old
        for (i in queue.indices) queue[i] = fresh(queue[i])
        for (i in learning.indices) learning[i] = fresh(learning[i])
    }

    /** The words answered in this session, in order: those in [new], met for the first time, and the others answered Again. */
    fun words(new: Set<String>): Pair<Set<String>, Set<String>> {
        val met = answers.map { it.id }.filterTo(LinkedHashSet()) { it in new }
        return met to answers.filter { it.again }.mapTo(LinkedHashSet()) { it.id } - met
    }

    /** The cards of the words answered Again, without those in [new], for going over them once more. */
    fun slipped(new: Set<String>): List<CardEntity> {
        val (_, words) = words(new)
        return answers.filter { it.again && it.id in words }.distinctBy { it.id }.map { it.card }
    }

    private fun wait(card: CardEntity) {
        learning += card
        learning.sortBy { it.due }
    }

    private fun CardEntity.stepping() = state == CardState.Learning || state == CardState.Relearning

    private fun CardEntity.isSameCard(other: CardEntity) = entryId == other.entryId && direction == other.direction

    /** One answer of the session: which card it was for, and whether it was Again. */
    private class Answered(val card: CardEntity, val again: Boolean) {
        val id: String = card.entryId
        val direction: Direction = card.direction
    }

    /** One answer in free practice: the card, and whether Again put it back in the queue. */
    private class PracticeStep(val card: CardEntity, val requeued: Boolean)

    private companion object {
        const val MAX_UNDO = 20

        /** A practice card answered Again comes back after this many others, or at the end. */
        const val PRACTICE_AGAIN_GAP = 3
    }
}
