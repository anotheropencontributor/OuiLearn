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

import app.ouilearn.widget.TodayWidget.Fit
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayWidgetTest {
    @Test
    fun eachSizeGetsTheLayoutDrawnForIt() {
        // Too narrow for a label: the count alone.
        assertEquals(Fit.Tiny, TodayWidget.fit(110, 50))
        assertEquals(Fit.Tiny, TodayWidget.fit(Fit.Small.minWidthDp.toInt() - 1, 90))
        // One row high and wide enough for a short label.
        assertEquals(Fit.Small, TodayWidget.fit(Fit.Small.minWidthDp.toInt(), 50))
        assertEquals(Fit.Small, TodayWidget.fit(320, 90))
        // Two rows but narrow: no room for the button beside the count.
        assertEquals(Fit.Square, TodayWidget.fit(Fit.Square.minWidthDp.toInt(), 120))
        assertEquals(Fit.Square, TodayWidget.fit(Fit.Medium.minWidthDp.toInt() - 1, 200))
        // The usual three by two, and anything up to three rows.
        assertEquals(Fit.Medium, TodayWidget.fit(Fit.Medium.minWidthDp.toInt(), 130))
        assertEquals(Fit.Medium, TodayWidget.fit(320, 229))
        // Three rows or more.
        assertEquals(Fit.Tall, TodayWidget.fit(Fit.Tall.minWidthDp.toInt(), 230))
        assertEquals(Fit.Tall, TodayWidget.fit(400, 500))
    }

    @Test
    fun largerTextNeedsALargerWidget() {
        val medium = Fit.Medium.minWidthDp.toInt()
        assertEquals(Fit.Medium, TodayWidget.fit(medium, 160))
        // Taller and wider: the button no longer fits beside the count, so it goes.
        assertEquals(Fit.Square, TodayWidget.fit(medium, 160, textScale = 1.3f))
        assertEquals(Fit.Square, TodayWidget.fit(medium + 40, 200, textScale = 1.3f))
        // A font smaller than the default never squeezes a layout into less room.
        assertEquals(Fit.Square, TodayWidget.fit(medium, 125, textScale = 0.85f))
    }
}
