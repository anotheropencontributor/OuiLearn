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

package app.ouilearn.ui.components

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FoldTest {
    @Test
    fun aPhoneOfAnyShapeSplitsWhereItFolds() {
        val shapes = listOf(
            Fold(across = true, at = 444.dp) to DpSize(411.dp, 900.dp),
            Fold(across = false, at = 450.dp) to DpSize(900.dp, 411.dp),
            Fold(across = false, at = 426.dp) to DpSize(852.dp, 827.dp),
            Fold(across = true, at = 394.dp) to DpSize(883.dp, 796.dp),
            Fold(across = false, at = 466.dp) to DpSize(933.dp, 700.dp),
            Fold(across = true, at = 466.dp) to DpSize(700.dp, 933.dp),
        )
        for ((fold, window) in shapes) assertTrue(fold.within(window).usable(1f), "$window")
    }

    @Test
    fun aHalfTooSmallForItsTextLeavesThePageWhole() {
        val window = DpSize(411.dp, 900.dp)
        assertFalse(Fold(across = true, at = 200.dp).within(window).usable(1f))
        assertFalse(Fold(across = true, at = 700.dp).within(window).usable(1f), "the other half")
        val middle = Fold(across = true, at = 444.dp).within(window)
        assertTrue(middle.usable(2f))
        assertFalse(middle.usable(2.2f))
        assertTrue(middle.usable(0.8f))
        assertFalse(Fold(across = false, at = 426.dp).within(DpSize(852.dp, 827.dp)).usable(2f))
    }
}
