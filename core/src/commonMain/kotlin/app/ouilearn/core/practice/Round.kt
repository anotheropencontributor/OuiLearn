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

package app.ouilearn.core.practice

/**
 * Where a learner is in a round of questions, for every trainer whose rounds end. The questions are
 * known by their numbers, from 0 to [size] - 1; the trainer holds the questions themselves.
 *
 * Only first tries count towards the score. A miss can come back once, [comeBackAfter] questions
 * later or at the end when fewer are left. Null means it doesn't come back.
 */
data class Round(
    /** How many questions are asked for the first time: what the score is out of. */
    val size: Int,
    val comeBackAfter: Int? = null,
    /** The questions in the order they are asked, the ones that come back included. */
    val order: List<Int> = List(size) { it },
    val index: Int = 0,
    val right: Int = 0,
    /** The questions answered wrong the first time, in the order they were asked. */
    val missed: List<Int> = emptyList(),
    /** Those of [missed] that came back and were answered right then. */
    val putRight: List<Int> = emptyList(),
) {
    /** How many questions are asked in all, so far: a miss that comes back adds one. */
    val length: Int get() = order.size

    /** The question on screen, or null once the round is over. */
    val current: Int? get() = order.getOrNull(index)
    val done: Boolean get() = index >= order.size
    val isLast: Boolean get() = index >= order.lastIndex

    /** The question on screen has been asked before in this round. */
    val isRepeat: Boolean get() = current?.let { order.indexOf(it) < index } == true

    fun answer(correct: Boolean): Round {
        val question = current
        return when {
            question == null -> this
            isRepeat -> if (correct && question !in putRight) copy(putRight = putRight + question) else this
            correct -> copy(right = right + 1)
            comeBackAfter == null -> copy(missed = missed + question)
            else -> {
                val at = minOf(comeBackAfter, order.lastIndex - index) + index + 1
                copy(missed = missed + question, order = order.take(at) + question + order.drop(at))
            }
        }
    }

    /** The learner says a wrong answer was right after all: a first try counts, and doesn't come back. */
    fun overrule(): Round {
        val question = current
        if (question == null || question !in missed) return this
        if (isRepeat) return answer(correct = true)
        return copy(right = right + 1, missed = missed - question, order = order.filterIndexed { i, q -> q != question || i <= index })
    }

    fun next(): Round = if (done) this else copy(index = index + 1)

    companion object {
        /** [comeBackAfter] for a miss that waits until every other question has been asked. */
        const val AT_THE_END = Int.MAX_VALUE
    }
}
