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

package app.ouilearn.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The room each tab's name has in the bar on a phone. */
class TabPillTest {
    private val french = listOf(61f, 54f, 50f, 42f, 50f)
    private val english = listOf(33f, 32f, 42f, 49f, 48f)

    /** The names at 12 sp and below, as wide as the text setting [scale] makes them. */
    private fun names(widths: List<Float>, scale: Float = 1f) =
        listOf(12f, 11.5f, 11f).map { size -> size.sp to widths.map { (it * scale * size / 12f).dp } }

    private fun sum(widths: List<Dp>) = widths.fold(0.dp, Dp::plus)

    @Test
    fun everyFrenchNameStandsInsideItsHighlight() {
        for (window in listOf(360.dp, 393.dp, 412.dp)) {
            val names = names(french)
            val pill = pillSize(names, 5, window - 16.dp)
            val drawn = names.first { it.first == pill.nameSize }.second
            pill.widths.zip(drawn).forEach { (tab, name) -> assertTrue(tab - name >= NAME_PADDING * 2 - 0.01.dp, "$name in $tab at $window") }
            assertTrue(pill.widths.all { it >= 48.dp })
            assertTrue(sum(pill.widths) + PILL_PADDING * 2 <= window - 16.dp + 0.01.dp, "the bar fits a window of $window")
        }
    }

    @Test
    fun shortNamesKeepTabsOfOneWidth() {
        val pill = pillSize(names(english), 5, 396.dp)
        assertEquals(1, pill.widths.distinct().size)
        assertEquals(12.sp, pill.nameSize)
    }

    @Test
    fun theNamesGoWhereLargeTextLeavesNoRoom() {
        val pill = pillSize(names(french, scale = 1.5f), 5, 344.dp)
        assertNull(pill.nameSize)
        assertTrue(pill.widths.all { it >= 48.dp })
    }

    @Test
    fun theHighlightMeetsTheEdgesOfUnequalTabs() {
        val pill = PillSize(listOf(80.dp, 60.dp, 70.dp), 12.sp)
        assertEquals(listOf(0.dp, 80.dp, 140.dp, 210.dp), listOf(0f, 1f, 2f, 3f).map(pill::edge))
        assertEquals(110.dp, pill.edge(1.5f))
        // A spring swings a little past both ends.
        assertEquals((-8).dp, pill.edge(-0.1f))
        assertEquals(217.dp, pill.edge(3.1f))
    }
}
