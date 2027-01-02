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
    private val steps = ArrayDeque<Step>()
    private var ahead = false
    private var lastShown: CardEntity? = null

    /** How many cards are left after the one on screen. */
    val left: Int get() = queue.size + learning.size

    /** How many of the cards still to come, the one on screen included, are new. */
    val newLeft: Int get() = queue.count { it.state == CardState.New } + if (current?.state == CardState.New) 1 else 0

    /**
     * How many cards were answered. One asked again after its step is still one card, and one whose word
     * was marked as known since was still answered.
     */
    val answered: Int get() = answers.distinctBy { it.id to it.direction }.size

    /** The words of the cards answered, each once, without those put away since. */
    val answeredWords: Set<String> get() = answers.filterNot { it.forgotten }.mapTo(LinkedHashSet()) { it.id }

    val canUndo: Boolean get() = steps.isNotEmpty()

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
        keep(Step.Answer(undo))
        if (updated.stepping()) wait(updated)
        answers += Answered(undo.before, again = rating == Rating.Again)
    }

    /** The card on screen was graded in free practice. */
    fun practised(rating: Rating) {
        val card = current ?: return
        val again = rating == Rating.Again
        keep(Step.Practised(card, requeued = again))
        answers += Answered(card, again)
        if (again) queue.add(minOf(PRACTICE_AGAIN_GAP, queue.size), card)
    }

    /**
     * The learner marked the word on screen, and [undo] takes the mark back. Its cards leave, and so do its
     * answers unless it was marked Not sure.
     */
    fun marked(flag: Flag, undo: MarkUndo) {
        val card = current ?: return
        val id = card.entryId
        keep(
            Step.Mark(
                undo, card.direction,
                queued = queue.withIndex().filter { it.value.entryId == id }.map { it.index to it.value.direction },
                stepping = learning.filter { it.entryId == id }.map { it.direction },
                forgotten = if (flag == Flag.Shaky) emptyList() else answers.filter { it.id == id && !it.forgotten },
            ),
        )
        remove(id, forget = flag != Flag.Shaky)
    }

    private fun keep(step: Step) {
        steps.addLast(step)
        if (steps.size > MAX_UNDO) steps.removeFirst()
    }

    /** The last answer or mark that can still be taken back, which is then forgotten; null when there is none. */
    fun lastStep(): Step? = steps.removeLastOrNull()

    /** Takes back [step], which [lastStep] gave and the database has undone. Returns its card, which is on screen again. */
    fun takeBack(step: Step): CardEntity {
        // Cards added since can hold the card again, as the answer or the mark left it.
        val card = when (step) {
            is Step.Answer -> step.undo.before.also { before ->
                queue.removeAll { it.isSameCard(before) }
                learning.removeAll { it.isSameCard(before) }
                forgetAnswer(before)
            }
            is Step.Practised -> step.card.also { card ->
                if (step.requeued) queue.indexOfFirst { it.isSameCard(card) }.let { if (it >= 0) queue.removeAt(it) }
                forgetAnswer(card)
            }
            is Step.Mark -> {
                remove(step.id, forget = false)
                if (current?.entryId == step.id) current = null
                step.card(step.direction) ?: step.undo.before.first()
            }
        }
        putBack(card)
        if (step is Step.Mark) {
            // In the order they stood, so each place counts the ones before it.
            step.queued.forEach { (at, direction) -> step.card(direction)?.let { queue.add(at.coerceAtMost(queue.size), it) } }
            step.stepping.forEach { direction -> step.card(direction)?.let(::wait) }
            step.forgotten.forEach { it.forgotten = false }
        }
        return card
    }

    private fun forgetAnswer(card: CardEntity) {
        val answer = answers.indexOfLast { it.id == card.entryId && it.direction == card.direction }
        if (answer >= 0) answers.removeAt(answer)
    }

    private fun putBack(card: CardEntity) {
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

    /**
     * Drops the cards of word [id] that are still to come. Marked as known, put away, or deleted, it isn't a
     * word to look at again at the end either, so its answers go with [forget]. One marked Not sure is.
     */
    fun remove(id: String, forget: Boolean) {
        queue.removeAll { it.entryId == id }
        learning.removeAll { it.entryId == id }
        if (forget) answers.forEach { if (it.id == id) it.forgotten = true }
    }

    /** Drops the cards still to come that [leaves] says yes to, and says whether there were any. */
    fun removeAll(leaves: (CardEntity) -> Boolean): Boolean {
        val queued = queue.removeAll(leaves)
        return learning.removeAll(leaves) || queued
    }

    /** Forgets the answers to word [id], and marks on it, as ones to undo: it was changed since, and undoing would put the old state back. */
    fun keepAnswersTo(id: String) {
        steps.removeAll { it.id == id && it !is Step.Practised }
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
        val counted = answers.filterNot { it.forgotten }
        val met = counted.map { it.id }.filterTo(LinkedHashSet()) { it in new }
        return met to counted.filter { it.again }.mapTo(LinkedHashSet()) { it.id } - met
    }

    /** The words known before that a card asked in a direction new to them, without those in [new] and those answered Again. */
    fun askedAnew(new: Set<String>): Set<String> {
        val (_, missed) = words(new)
        return answers.filter { it.card.state == CardState.New && !it.forgotten }.mapTo(LinkedHashSet()) { it.id } - new - missed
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
    internal class Answered(val card: CardEntity, val again: Boolean) {
        val id: String = card.entryId
        val direction: Direction = card.direction

        /** Its word was marked as known, put away, or deleted since, so it isn't one to look at again at the end. */
        var forgotten = false
    }

    /** Something the learner did to the card on screen that can be taken back. */
    sealed class Step(val id: String) {
        /** A saved answer. */
        class Answer(val undo: Undo) : Step(undo.before.entryId)

        /** One answer in free practice: the card, and whether Again put it back in the queue. */
        class Practised internal constructor(internal val card: CardEntity, internal val requeued: Boolean) : Step(card.entryId)

        /**
         * A mark on the word whose card in [direction] was on screen, with what it took out of the session:
         * cards still to come and their places, cards in their learning steps, and the answers [forgotten] with it.
         */
        class Mark internal constructor(
            val undo: MarkUndo,
            internal val direction: Direction,
            internal val queued: List<Pair<Int, Direction>>,
            internal val stepping: List<Direction>,
            internal val forgotten: List<Answered>,
        ) : Step(undo.id) {
            internal fun card(direction: Direction) = undo.before.firstOrNull { it.direction == direction }
        }
    }

    private companion object {
        const val MAX_UNDO = 20

        /** A practice card answered Again comes back after this many others, or at the end. */
        const val PRACTICE_AGAIN_GAP = 3
    }
}
