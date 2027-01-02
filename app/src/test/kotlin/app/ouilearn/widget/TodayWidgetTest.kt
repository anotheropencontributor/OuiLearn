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

package app.ouilearn.widget

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import app.ouilearn.R
import app.ouilearn.data.Palette
import app.ouilearn.data.Settings
import app.ouilearn.data.Streak
import app.ouilearn.data.ThemeMode
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.theme.paletteScheme
import app.ouilearn.widget.TodayWidget.Fit
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class TodayWidgetTest {
    @Test
    fun eachSizeGetsTheLayoutDrawnForIt() {
        // A single cell: the count alone.
        assertEquals(Fit.Tiny, TodayWidget.fit(57, 60))
        assertEquals(Fit.Tiny, TodayWidget.fit(110, 50))
        // One row high: a short label from two cells on, and the Study button from four.
        assertEquals(Fit.Small, TodayWidget.fit(150, 60))
        assertEquals(Fit.Wide, TodayWidget.fit(280, 60))
        assertEquals(Fit.WideGoal, TodayWidget.fit(280, 100))
        assertEquals(Fit.WideGoal, TodayWidget.fit(560, 90))
        // Two rows but narrow: no room for the button beside the count.
        assertEquals(Fit.Square, TodayWidget.fit(130, 130))
        assertEquals(Fit.Square, TodayWidget.fit(180, 190))
        // The usual three by two, and the one Android 12 drops on a phone 360 dp wide.
        assertEquals(Fit.Medium, TodayWidget.fit(203, 200))
        assertEquals(Fit.Tall, TodayWidget.fit(233, 227))
        assertEquals(Fit.Tall, TodayWidget.fit(400, 500))
    }

    @Test
    fun largerTextNeedsALargerWidgetButNoMoreThanTheTextGrows() {
        // As much text as fits, and never a layout squeezed into less room by a font smaller than the default.
        assertEquals(Fit.Medium, TodayWidget.fit(203, 150))
        assertEquals(Fit.Small, TodayWidget.fit(203, 150, textScale = 1.6f))
        assertEquals(TodayWidget.fit(203, 125), TodayWidget.fit(203, 125, textScale = 0.85f))
        for (fit in Fit.entries) {
            assertTrue(fit.minWidthDp(2f) <= 2 * fit.minWidthDp(1f))
            assertTrue(fit.minHeightDp(2f) <= 2 * fit.minHeightDp(1f))
        }
        // The usual size keeps its goal and its button at 130%.
        assertTrue(TodayWidget.fit(240, 180, textScale = 1.3f).hasButton)
    }

    /**
     * The launcher of Android 12 and newer picks among the sizes it is given by itself: the nearest one
     * that fits. That has to be the layout [TodayWidget.fit] picks for older launchers.
     */
    @Test
    fun theLauncherPicksTheSameLayout() {
        for (scale in listOf(1f, 1.34f, 1.86f)) {
            val sizes = TodayWidget.sizes(scale)
            assertTrue("more than Android takes: ${sizes.size}", sizes.size <= 16)
            for (width in 50..700 step 10) for (height in 50..500 step 10) {
                val launcher = sizes.filterKeys { width >= it.width && height >= it.height }
                    .minBy { (width - it.key.width).pow(2) + (height - it.key.height).pow(2) }.value
                assertEquals("$width by $height at $scale", TodayWidget.fit(width, height, scale), launcher)
            }
        }
    }

    /** A screen reader says the number as it is drawn, in the size that has no room for a label too. */
    @Test
    fun largeNumbersAreGroupedWhereverTheyStand() {
        val context = RuntimeEnvironment.getApplication()
        val today = TodayProgress(reviewedToday = 1, dueNow = 1_234, newAvailable = 0, newToday = 0, streak = Streak(1, 1, false))
        fun drawn(fit: Fit) = TodayWidget.views(context, Settings(), today, 0, fit).apply(context, FrameLayout(context))
        assertEquals("1,234 left to study today", "${drawn(Fit.Tiny).findViewById<View>(android.R.id.background).contentDescription}")
        val tall = drawn(Fit.Tall)
        assertEquals("1,234", "${tall.findViewById<TextView>(R.id.widget_count).text}")
        assertEquals("To review: 1,234\nNew cards: 0", "${tall.findViewById<TextView>(R.id.widget_breakdown).text}".replace('\u00A0', ' '))
    }

    private fun countColour(settings: Settings, night: Boolean): Int {
        RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
        val context = RuntimeEnvironment.getApplication()
        val today = TodayProgress(reviewedToday = 1, dueNow = 5, newAvailable = 0, newToday = 0, streak = Streak(1, 1, false))
        val view = TodayWidget.views(context, settings, today, 0, Fit.Medium).apply(context, FrameLayout(context))
        return view.findViewById<TextView>(R.id.widget_count).currentTextColor
    }

    /** Light and dark follow the phone, whatever the app itself is set to. */
    @Test
    fun itHasTheColoursChosenForTheApp() {
        for (palette in Palette.entries) for (night in listOf(false, true)) {
            val settings = Settings(palette = palette, theme = if (night) ThemeMode.Light else ThemeMode.Dark)
            assertEquals("$palette", paletteScheme(palette, dark = night).primary.toArgb(), countColour(settings, night))
        }
        val context = RuntimeEnvironment.getApplication()
        assertEquals(context.getColor(android.R.color.system_accent1_200), countColour(Settings(dynamicColor = true), night = true))
        assertEquals(context.getColor(android.R.color.system_accent1_600), countColour(Settings(dynamicColor = true), night = false))
    }

    /** Android 11 can't be given both a light and a dark colour, so the layouts' own have to be the Classic ones. */
    @Test
    @Config(sdk = [30])
    fun beforeAndroid12ItHasTheClassicColours() {
        for (night in listOf(false, true)) {
            assertEquals(paletteScheme(Palette.Classic, dark = night).primary.toArgb(), countColour(Settings(palette = Palette.Maple), night))
        }
    }
}
