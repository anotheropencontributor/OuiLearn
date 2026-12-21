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

package app.ouilearn.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scale beside the charts on Progress: the top is above every bar, and the middle line's number is right. */
class ChartScaleTest {
    @Test
    fun theTopAndItsHalfAreWholeNumbers() {
        for (max in 0..2_000) {
            val top = niceChartCeiling(max)
            assertTrue("$top for $max", top >= max)
            assertEquals("half of $top, for $max", 0, top % 2)
        }
        assertEquals(8, niceChartCeiling(5))
    }
}
