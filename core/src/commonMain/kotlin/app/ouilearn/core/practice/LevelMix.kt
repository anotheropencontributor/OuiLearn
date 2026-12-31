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

import app.ouilearn.core.deck.Level
import kotlin.math.floor
import kotlin.random.Random

/** That a question comes from the level beside the learner's, and which: what its mark says. */
data class Aside(val harder: Boolean, val level: Level) {
    val saved: String get() = (if (harder) "+" else "-") + level.name

    companion object {
        fun of(saved: String): Aside? = Level.entries.firstOrNull { it.name == saved.drop(1) }?.let { Aside(saved.first() == '+', it) }
    }
}

/** A question of a round, with its mark when it comes from another level than the learner's. */
data class Mixed<out T>(val question: T, val aside: Aside? = null) {
    fun <R> with(other: R): Mixed<R> = Mixed(other, aside)

    companion object {
        /** A round as text, one line for each question by its key, for a page that Android may close. */
        fun write(round: List<Mixed<String>>): String = round.joinToString("\n") { "${it.aside?.saved.orEmpty()}\t${it.question}" }

        fun read(text: String): List<Mixed<String>> = text.split('\n').filter { it.isNotEmpty() }.map { line ->
            Mixed(line.substringAfter('\t'), line.substringBefore('\t', "").takeIf { it.isNotEmpty() }?.let(Aside::of))
        }
    }
}

/**
 * Questions a little easier or harder than the learner's level, now and then, in every trainer. At B1 and B2
 * alone: a beginner has enough that is new, and above B2 there is little left on either side.
 *
 * One question in ten is from the level below or above, and three in ten once the learner has done what
 * their own level has. The first and the last of a round never are, nor two in a row. [Round.next] keeps
 * a harder one from coming right after a miss.
 */
object LevelMix {
    private const val SHARE = 0.1
    private const val SHARE_WHEN_DONE = 0.3

    fun appliesTo(level: Level): Boolean = level == Level.B1 || level == Level.B2

    /** The level just below [level]. */
    fun easier(level: Level): Level = Level.entries[level.ordinal - 1]

    /** The level just above [level]. */
    fun harder(level: Level): Level = Level.entries[level.ordinal + 1]

    fun aside(level: Level, learner: Level): Aside? = if (level == learner) null else Aside(level > learner, level)

    /**
     * Which places of a round of [size] go to a question from another level, each with whether that is a harder
     * one. A place can be a story with several questions. One story can be a third of a round, so the share is
     * kept over several rounds, and most have none.
     */
    fun places(size: Int, done: Boolean, random: Random): Map<Int, Boolean> {
        if (size < 3) return emptyMap()
        val share = (if (done) SHARE_WHEN_DONE else SHARE) * size
        // The share of a round is seldom a whole number, so what is over is left to chance.
        val count = floor(share + CLOSE).toInt().let { whole -> if (random.nextDouble() < share - whole) whole + 1 else whole }
        val taken = LinkedHashSet<Int>()
        for (place in (1..size - 2).shuffled(random)) {
            if (taken.size == count) break
            if (place - 1 !in taken && place + 1 !in taken) taken += place
        }
        // Someone who has done their level needs what comes next more than what came before.
        val turns = if (done) listOf(true, true, false) else listOf(true, false).shuffled(random)
        return taken.withIndex().associate { (at, place) -> place to turns[at % turns.size] }
    }

    /**
     * A round with [own], the questions of the learner's level [level] with those to ask first at the front, some of
     * which give their places to [easier] and [harder] ones. Where [own] has fewer than [size], the others fill
     * the round up.
     */
    fun <T> round(own: List<T>, easier: List<T>, harder: List<T>, level: Level, size: Int, done: Boolean, random: Random): List<Mixed<T>> {
        val below = ArrayDeque(easier.map { Mixed(it, Aside(false, easier(level))) })
        val above = ArrayDeque(harder.map { Mixed(it, Aside(true, harder(level))) })
        fun take(hard: Boolean): Mixed<T>? = if (hard) above.removeFirstOrNull() ?: below.removeFirstOrNull() else below.removeFirstOrNull() ?: above.removeFirstOrNull()

        val length = minOf(size, own.size + below.size + above.size)
        val others = places(length, done, random).toList().sortedBy { it.first }.mapNotNull { (place, hard) -> take(hard)?.let { place to it } }.toMap()
        val mine = own.take(length - others.size).map { Mixed(it) }
        val filling = List(length - others.size - mine.size) { take(hard = false) }.filterNotNull()
        val rest = ArrayDeque(mine.shuffled(random) + filling)
        return (0 until length).mapNotNull { others[it] ?: rest.removeFirstOrNull() }
    }

    /** Against 0.1 * 30 coming out just under 3. */
    private const val CLOSE = 1e-9
}
