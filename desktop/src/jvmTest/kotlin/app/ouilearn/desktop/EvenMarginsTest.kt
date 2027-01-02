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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AnswerButton
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.twoLineAnswer
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What stands in a button or a row is as far from one edge as from the other, measured from what is seen. */
@OptIn(ExperimentalTestApi::class)
class EvenMarginsTest {
    @Test
    fun anAnswerWithALineUnderItStandsInTheMiddle() = drawn({
        AnswerButton({}, answered = false, right = false, wrong = false, Modifier.width(320.dp).heightIn(min = 60.dp), contentPadding = twoLineAnswer(12.dp), shape = MaterialTheme.shapes.medium) {
            Column {
                Text("nous irons", style = MaterialTheme.typography.titleLarge)
                Text("futur simple", style = MaterialTheme.typography.bodySmall)
            }
        }
    }) {
        val button = onNode(hasText("nous irons") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val (over, under) = onRoot().captureToImage().toPixelMap().room(button)
        assertTrue(abs(over - under) <= 4, "$over dp over the words and $under under them")
    }

    @Test
    fun theAccentKeysStartWhereTheFieldOverThemDoes() = drawn({ Box(Modifier.width(320.dp)) { FrenchAccentBar({}) } }) {
        val first = onNode(hasText(KEYS.first()) and hasClickAction()).fetchSemanticsNode()
        val shot = onRoot().captureToImage().toPixelMap()
        val middle = first.boundsInRoot.center.y.toInt()
        val edge = (0 until shot.width).first { shot[it, middle] != shot[0, middle] }
        assertEquals(EDGE, edge, "the first key's edge")
    }

    /** Seven keys in a row of 400 leave a rest, which went missing at the end of the row. */
    @Test
    fun rowsOfAccentKeysEndWhereTheFieldOverThemDoes() = drawn({ Box(Modifier.width(400.dp)) { FrenchAccentBar({}, wrap = true) } }) {
        val keys = KEYS.map { onNode(hasText(it) and hasClickAction()).fetchSemanticsNode().boundsInRoot }
        assertEquals(EDGE + 400f, keys.maxOf { it.right })
        assertEquals(EDGE.toFloat(), keys.minOf { it.left })
    }

    private fun drawn(content: @androidx.compose.runtime.Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 480, height = 300) {
        setContent {
            OuiLearnTheme(Settings()) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(EDGE.dp)) { content() } }
        }
        waitForIdle()
        test()
    }

    /** The rows without ink over and under the words in the middle of [button], inside its outline. */
    private fun PixelMap.room(button: Rect): Pair<Int, Int> {
        val rows = (button.top.toInt() + 3)..(button.bottom.toInt() - 4)
        val across = (button.left.toInt() + 20)..(button.right.toInt() - 20)
        val plain = this[across.first, rows.first]
        val inked = rows.filter { y -> across.any { this[it, y] != plain } }
        return inked.first() - button.top.toInt() to button.bottom.toInt() - 1 - inked.last()
    }

    private companion object {
        const val EDGE = 16
        val KEYS = listOf("é", "è", "ê", "à", "â", "ç", "ù", "û", "ô", "î", "ï", "ë", "œ")
    }
}
