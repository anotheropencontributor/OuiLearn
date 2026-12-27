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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.balancedLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Centred lines about as long as each other, on no more lines than before and with every word whole. */
@OptIn(ExperimentalTestApi::class)
class BalancedLinesTest {
    private fun layouts(text: String, width: Int): Pair<TextLayoutResult, TextLayoutResult> {
        lateinit var plain: TextLayoutResult
        lateinit var balanced: TextLayoutResult
        runDesktopComposeUiTest(400, 400) {
            setContent {
                Box(Modifier.width(width.dp), Alignment.TopCenter) {
                    Text(text, textAlign = TextAlign.Center, onTextLayout = { plain = it })
                    Text(text, textAlign = TextAlign.Center, onTextLayout = { balanced = it }, modifier = Modifier.balancedLines(text))
                }
            }
            waitForIdle()
        }
        return plain to balanced
    }

    private fun TextLayoutResult.widths() = (0 until lineCount).map { getLineRight(it) - getLineLeft(it) }

    @Test
    fun `a word alone on the last line gets company`() {
        val text = "Free practice: this won’t change your reviews"
        // The widest page on which the last word still falls to a line of its own.
        val width = (380 downTo 150).first { layouts(text, it).first.lineCount == 2 }
        val (plain, balanced) = layouts(text, width)
        assertEquals(plain.lineCount, balanced.lineCount)
        assertTrue(balanced.widths().last() > plain.widths().last() * 2, "${plain.widths()} ${balanced.widths()}")
    }

    @Test
    fun `text on one line and long words stay as they are`() {
        val short = layouts("un nom", 300)
        assertEquals(1, short.second.lineCount)
        assertEquals(short.first.size.width, short.second.size.width)
        val (plain, balanced) = layouts("internationalisation à refaire", 170)
        assertEquals(plain.lineCount, balanced.lineCount)
        assertEquals("internationalisation", balanced.layoutInput.text.text.substring(0, balanced.getLineEnd(0)).trim())
    }

    @Test
    fun `meanings and hyphenated words keep their lines`() {
        for (text in listOf("out of the question; no way", "Comment le dit-on en français ?")) {
            for (width in listOf(150, 180, 210)) {
                val (plain, balanced) = layouts(text, width)
                val ends = { layout: TextLayoutResult -> (0 until layout.lineCount).map(layout::getLineEnd) }
                assertEquals(ends(plain), ends(balanced), "$text at $width")
            }
        }
    }

    /** What a line ends with changes how tall its letters are: « page » hangs under it, « la mer » doesn't. */
    @Test
    fun `lines are even whatever letters they start and end with`() {
        val line = "Avec la marée de ce soir, Élodie tournera encore une page devant la mer"
        val asked = "Écris ce mot en haut de la page avant que nous allions voir la mer"
        for (width in 220..380 step 20) {
            runDesktopComposeUiTest(400, 900) {
                lateinit var measurer: TextMeasurer
                setContent {
                    measurer = rememberTextMeasurer()
                    Box(Modifier.width(width.dp)) { Ask(line = line, asked = asked) { Text(asked, style = it) } }
                }
                for (text in listOf(line, asked)) {
                    val drawn = mutableListOf<TextLayoutResult>()
                    onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(drawn) }
                    val at = drawn.single()
                    fun linesOn(room: Int) = measurer.measure(text, at.layoutInput.style, constraints = Constraints(maxWidth = room)).lineCount
                    assertEquals(linesOn(width), at.lineCount, "$text at $width")
                    assertTrue(at.lineCount > 1 && linesOn(at.layoutInput.constraints.maxWidth - 5) > at.lineCount, "$text at $width isn't even")
                }
            }
        }
    }
}
