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

package app.ouilearn.core.today

import app.ouilearn.core.deck.Level

/**
 * A practice Today can show as a tile. The names are saved in the learner's settings and backups, in
 * the order of their tiles, so never rename one.
 */
enum class TodayTile { Gender, Conjugation, Expressions, Constructions, LinkingWords, Mistakes, EasierWords, Topics, Notes, ShortText, Listening, SituationDrill, Culture, SmallWords, WhichTense }

/** Which tiles Today shows, and in what order. */
object TodayTiles {
    /** How many tiles there are before the learner changes them. */
    const val ON_A_PHONE = 4
    const val ON_A_WIDE_WINDOW = 8

    /** From this level the first tiles are the ones for advanced learners. */
    private val ADVANCED_FROM = Level.B2

    private val REST = listOf(
        TodayTile.LinkingWords, TodayTile.Constructions, TodayTile.Mistakes, TodayTile.EasierWords, TodayTile.Expressions, TodayTile.Gender,
    )

    /**
     * The tiles for a learner at [level] who has never changed them: the three that suit the level, My
     * notes once there may be something to write ([notes]), Topics, then the others.
     */
    fun forLevel(level: Level, count: Int, notes: Boolean = false): List<TodayTile> {
        val first = if (level >= ADVANCED_FROM) {
            listOf(TodayTile.Conjugation, TodayTile.Constructions, TodayTile.LinkingWords)
        } else {
            listOf(TodayTile.Conjugation, TodayTile.Gender, TodayTile.Expressions)
        }
        return (first + listOfNotNull(TodayTile.Notes.takeIf { notes }) + TodayTile.Topics + REST).distinct().take(count)
    }

    /** The [count] tiles of the first days, all of them easy: [first], if there is one, then the exercises. */
    fun forFirstDays(count: Int, first: TodayTile? = null): List<TodayTile> =
        (listOfNotNull(first) + TodayTile.Gender + TodayTile.Topics + TodayTile.Conjugation + TodayTile.Expressions).distinct().take(count)

    /** The learner's own tiles, or none until they change one. */
    fun own(saved: List<String>): List<TodayTile> = saved.mapNotNull(::named).distinct()

    /** The tiles to show. [saved] holds the names of the learner's own, or nothing until they change one. */
    fun shown(saved: List<String>, level: Level, count: Int, notes: Boolean = false): List<TodayTile> =
        own(saved).ifEmpty { forLevel(level, count, notes) }

    /**
     * What to save for [tiles]. A name in [saved] that this version doesn't know, from a newer one, is
     * kept at the end for when the learner has that version again.
     */
    fun saved(tiles: List<TodayTile>, saved: List<String>): List<String> = tiles.map { it.name } + saved.filter { named(it) == null }

    private fun named(name: String): TodayTile? = TodayTile.entries.firstOrNull { it.name == name }
}
