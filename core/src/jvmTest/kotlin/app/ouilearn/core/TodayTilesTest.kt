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

package app.ouilearn.core

import app.ouilearn.core.deck.Level
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import kotlin.test.Test
import kotlin.test.assertEquals

class TodayTilesTest {
    @Test
    fun untilTheyAreChangedTheTilesFollowTheLevel() {
        assertEquals(
            listOf(TodayTile.Conjugation, TodayTile.Gender, TodayTile.Expressions, TodayTile.Topics),
            TodayTiles.shown(emptyList(), Level.B1, TodayTiles.ON_A_PHONE),
        )
        assertEquals(
            listOf(TodayTile.Conjugation, TodayTile.Constructions, TodayTile.LinkingWords, TodayTile.Topics),
            TodayTiles.shown(emptyList(), Level.B2, TodayTiles.ON_A_PHONE),
        )
        val onlyAdded = setOf(TodayTile.SmallWords, TodayTile.WhichTense, TodayTile.Notes, TodayTile.ShortText, TodayTile.Listening, TodayTile.SituationDrill, TodayTile.Culture)
        for (level in Level.entries) {
            assertEquals(TodayTile.entries.toSet() - onlyAdded, TodayTiles.forLevel(level, TodayTiles.ON_A_WIDE_WINDOW).toSet(), "$level")
        }
    }

    @Test
    fun theLearnersOwnTilesStayWhateverTheLevelAndTheWindow() {
        val own = listOf("Topics", "Gender")
        assertEquals(listOf(TodayTile.Topics, TodayTile.Gender), TodayTiles.shown(own, Level.C1, TodayTiles.ON_A_WIDE_WINDOW))
    }

    /** A backup from a newer version can name a tile this one doesn't have. */
    @Test
    fun anUnknownNameIsSkippedAndKept() {
        val saved = listOf("Horoscope", "Topics", "Topics", "Gender")
        assertEquals(listOf(TodayTile.Topics, TodayTile.Gender), TodayTiles.shown(saved, Level.A1, 4))
        assertEquals(listOf("Gender", "Horoscope"), TodayTiles.saved(listOf(TodayTile.Gender), saved))
        assertEquals(TodayTiles.forLevel(Level.A1, 4), TodayTiles.shown(listOf("Horoscope"), Level.A1, 4))
    }

    @Test
    fun myNotesIsTheFourthTileForWhoeverHasNotChangedThem() {
        assertEquals(
            listOf(TodayTile.Conjugation, TodayTile.Gender, TodayTile.Expressions, TodayTile.Notes),
            TodayTiles.shown(emptyList(), Level.A2, TodayTiles.ON_A_PHONE, notes = true),
        )
        assertEquals(TodayTile.Topics, TodayTiles.forLevel(Level.C1, TodayTiles.ON_A_WIDE_WINDOW, notes = true)[4])
        val own = listOf("Topics", "Gender", "Mistakes", "Conjugation")
        assertEquals(own, TodayTiles.shown(own, Level.A2, TodayTiles.ON_A_PHONE, notes = true).map { it.name })
    }

    @Test
    fun theFirstDaysStartWithEasyTiles() {
        assertEquals(listOf(TodayTile.ShortText, TodayTile.Gender), TodayTiles.forFirstDays(2, TodayTile.ShortText))
        assertEquals(
            listOf(TodayTile.Expressions, TodayTile.Gender, TodayTile.Topics, TodayTile.Conjugation),
            TodayTiles.forFirstDays(4, TodayTile.Expressions),
        )
        assertEquals(4, TodayTiles.forFirstDays(4).toSet().size)
    }
}
