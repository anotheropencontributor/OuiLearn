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

    /** The question on screen was answered wrong just now, also as one that came back. */
    private val justMissed: Boolean get() = current?.let { it in missed && !(isRepeat && it in putRight) } == true

    /**
     * On to the next question. One of the [harder] ones doesn't follow a miss: another takes its place, and it comes
     * after that, or later where it would stand beside another harder one. Only where nothing else is left to ask does
     * it come at once.
     */
    fun next(harder: Set<Int> = emptySet()): Round {
        if (done) return this
        val next = index + 1
        if (!justMissed || order.getOrNull(next) !in harder) return copy(index = next)
        val others = (next + 1..order.lastIndex).filter { order[it] !in harder && order[it] != current }
        val at = others.firstOrNull { order.indexOf(order[it]) == it } ?: others.firstOrNull() ?: return copy(index = next)
        val rest = order.drop(next + 1).filterIndexed { i, _ -> i != at - next - 1 }
        val later = (0..rest.size).firstOrNull { rest.getOrNull(it - 1) !in harder && rest.getOrNull(it) !in harder } ?: 0
        return copy(index = next, order = order.take(next) + order[at] + rest.take(later) + order[next] + rest.drop(later))
    }

    /**
     * The same where questions belong to stories told in their own order, by [story], and none comes back: a [harder] story
     * waits until the next one that isn't has been told. Within a story nothing changes.
     */
    fun next(harder: Set<Int>, story: (Int) -> Any): Round {
        val next = index + 1
        val first = order.getOrNull(next) ?: return next()
        if (!justMissed || first !in harder || current?.let(story) == story(first)) return copy(index = next)
        val stories = order.drop(next).groupBy(story).values.toMutableList()
        val at = stories.indexOfFirst { it.first() !in harder }
        if (at < 0) return copy(index = next)
        val waiting = stories.removeAt(0)
        val easier = stories.removeAt(at - 1)
        val later = (0..stories.size).firstOrNull { stories.getOrNull(it - 1)?.first() !in harder && stories.getOrNull(it)?.first() !in harder } ?: 0
        stories.add(later, waiting)
        return copy(index = next, order = order.take(next) + easier + stories.flatten())
    }

    companion object {
        /** [comeBackAfter] for a miss that waits until every other question has been asked. */
        const val AT_THE_END = Int.MAX_VALUE
    }
}
