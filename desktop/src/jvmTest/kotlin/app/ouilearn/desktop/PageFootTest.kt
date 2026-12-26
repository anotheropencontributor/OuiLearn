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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.LocalPageFoot
import app.ouilearn.ui.components.PageFoot
import app.ouilearn.ui.components.hasFoot
import app.ouilearn.ui.components.pageFoot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PageFootTest {
    /** The page reads the height to place its message, as `NoteMessages` does. */
    @Test
    fun twoRowsOfButtonsLeaveThePageAtRest() = runComposeUiTest {
        val foot = PageFoot()
        var tall by mutableStateOf(true)
        var drawn = 0
        mainClock.autoAdvance = false
        setContent {
            Box(Modifier.fillMaxSize().hasFoot(foot)) {
                CompositionLocalProvider(LocalPageFoot provides foot) {
                    if (tall) Box(Modifier.align(Alignment.BottomStart).pageFoot().width(50.dp).height(80.dp))
                    Box(Modifier.align(Alignment.BottomEnd).pageFoot().width(50.dp).height(40.dp))
                }
                val above = foot.height
                SideEffect { drawn++ }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = above.dp).height(10.dp))
            }
        }
        repeat(100) { mainClock.advanceTimeByFrame() }
        assertTrue(drawn < 10, "the page was composed $drawn times")
        assertEquals(with(density) { 80.dp.roundToPx() }, foot.height)
        tall = false
        repeat(10) { mainClock.advanceTimeByFrame() }
        assertEquals(with(density) { 40.dp.roundToPx() }, foot.height)
    }
}
