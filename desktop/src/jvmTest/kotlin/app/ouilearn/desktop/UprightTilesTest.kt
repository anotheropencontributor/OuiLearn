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

package app.ouilearn.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.today.TodayTile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The practice tiles of Today on a tablet held upright, in the whole app. */
@OptIn(ExperimentalTestApi::class)
class UprightTilesTest {
    private val tiles = listOf("Le or la?", "Conjugation", "Expressions", "Constructions", "Linking words", "Common mistakes", "Topics", "My notes")

    private fun DesktopComposeUiTest.tile(name: String): Rect {
        val tile = hasText(name) and hasClickAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(tile).fetchSemanticsNodes(false).size == 1 }
        return onNode(tile).fetchSemanticsNode().boundsInRoot
    }

    private fun shown(width: Int, height: Int, own: List<TodayTile> = emptyList(), check: (List<Rect>) -> Unit) =
        withDesktopApp(settings = { pastSetup(it).copy(firstDays = false, todayTiles = own.map { tile -> tile.name }) }) { app ->
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                check((if (own.isEmpty()) tiles else tiles.take(own.size)).map { tile(it) })
            }
        }

    private fun List<Rect>.inARow() = groupBy { it.top }.values.map { it.size }

    /** They fill the page to its foot, and none is a tall empty column. */
    @Test
    fun aHighPageHasThemTwoToARow() = shown(800, 1280) { tiles ->
        assertEquals(listOf(2, 2, 2, 2), tiles.inARow())
        assertTrue(tiles.all { it.height < it.width / 2 }, "$tiles")
        assertTrue(tiles.maxOf { it.bottom } in 1240f..1280f, "$tiles")
    }

    @Test
    fun aLowerPageHasThemFourToARow() = shown(800, 1000) { tiles ->
        assertEquals(listOf(4, 4), tiles.inARow())
    }

    /** With few of them the page may end earlier. */
    @Test
    fun aFewDoNotStretch() = shown(800, 1280, listOf(TodayTile.Gender, TodayTile.Conjugation, TodayTile.Expressions, TodayTile.Constructions)) { tiles ->
        assertEquals(listOf(2, 2), tiles.inARow())
        assertTrue(tiles.all { it.height <= 200f }, "$tiles")
    }
}
