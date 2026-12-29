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

package app.ouilearn.ui.theme

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageZoomTest {
    private fun zoom(width: Int, height: Int, size: Float = 1f) = PageZoom.of(DpSize(width.dp, height.dp), size)

    @Test
    fun aLargeWindowHasLargerPages() {
        assertEquals(1f, zoom(1280, 761).zoom)
        assertEquals(1f, zoom(1536, 817).zoom)
        assertEquals(1.25f, zoom(1920, 1021).zoom)
        // A window that is large one way only has no room to spare the other way.
        assertEquals(1f, zoom(1920, 700).zoom)
        assertEquals(1.5f, zoom(3840, 2100).zoom)
    }

    @Test
    fun theSizeEnlargesThePagesAsFarAsTheyFit() {
        zoom(1920, 1021, 1.4f).let {
            assertEquals(1.75f, it.zoom, 0.001f)
            assertEquals(1f, it.text, 0.001f)
            assertEquals(1.4f, it.chosen, 0.001f)
        }
        assertEquals(0.85f, zoom(1280, 761, 0.85f).zoom, 0.001f)
        for ((width, height) in listOf(360 to 480, 500 to 480, 900 to 700, 1366 to 680, 1920 to 1021, 2560 to 1381)) {
            for (size in listOf(SMALLEST_TEXT, 1f, LARGEST_TEXT, LARGEST_PAGES)) {
                val it = zoom(width, height, size)
                assertTrue(it.zoom <= 1f || width / it.zoom >= 359.9f && height / it.zoom >= 499.9f, "$width by $height at $size: $it")
                assertTrue(it.text in 0.999f..LARGEST_TEXT, "$width by $height at $size: $it")
            }
        }
    }

    /** What the tabs take out again to stay as they are. The part that comes from the window is theirs too. */
    @Test
    fun theChosenPartIsTheSizeWithoutTheWindows() {
        for ((width, height) in listOf(1280 to 761, 1920 to 1021, 3840 to 2100)) {
            for (size in listOf(SMALLEST_TEXT, 0.95f, 1f, 1.2f)) assertEquals(size, zoom(width, height, size).chosen, 0.001f, "$width by $height at $size")
        }
    }

    @Test
    fun lettersMadeLargerBeforeStayAboutAsLarge() {
        val full = DpSize(1920.dp, 1021.dp)
        for (size in listOf(1.25f, 1.3f, 1.35f, 1.4f)) assertEquals(size, PageZoom.of(full, PageZoom.kept(full, size)).zoom, 0.04f)
        // At 100% and under, the page is fitted like everyone's.
        for (size in listOf(0.85f, 1f)) assertEquals(size, PageZoom.kept(full, size))
        assertEquals(1f, PageZoom.kept(full, 1.1f))
        assertEquals(1.4f, PageZoom.kept(DpSize(1280.dp, 761.dp), 1.4f))
    }

    /** The bar grows with the pages, and they have the least room there is all the same. */
    @Test
    fun aMenuBarLeavesThePagesTheirRoom() {
        for ((width, height) in listOf(500 to 480, 900 to 700, 1920 to 1051, 2560 to 1411)) {
            for (size in listOf(1f, LARGEST_TEXT, LARGEST_PAGES)) {
                val it = PageZoom.of(DpSize(width.dp, height.dp), size, bar = 30.dp)
                assertTrue(it.zoom <= 1f || height / it.zoom - 30 >= 499.9f, "$width by $height at $size: $it")
            }
        }
        assertEquals(1.25f, PageZoom.of(DpSize(1920.dp, 1051.dp), 1f, bar = 30.dp).zoom)
    }

    /** Before the window has a size, as in its first frame. */
    @Test
    fun aWindowWithoutASizeIsNotZoomed() = assertEquals(PageZoom(1f, 1.4f, 1f), zoom(0, 0, 1.75f))
}
