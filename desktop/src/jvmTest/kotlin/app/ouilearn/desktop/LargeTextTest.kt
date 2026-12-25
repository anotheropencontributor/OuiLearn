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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** At twice the text size on a small phone, titles and choices shrink before a word breaks. */
@OptIn(ExperimentalTestApi::class)
class LargeTextTest {
    /** The lines [text] is drawn in, within [width]. */
    private fun lines(text: String, width: Dp, content: @Composable () -> Unit): List<String> {
        val laidOut = mutableListOf<TextLayoutResult>()
        runDesktopComposeUiTest(width = 320, height = 568) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) {
                    OuiLearnTheme(Settings()) { Box(Modifier.width(width)) { content() } }
                }
            }
            onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
        }
        val layout = laidOut.single()
        return (0 until layout.lineCount).map { text.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim() }
    }

    @Test
    fun aQuestionMarkStaysWithItsWord() {
        val asked = "Vous connaissez\u00A0?"
        assertEquals(listOf("Vous", "connaissez\u00A0?"), lines(asked, 230.dp) { Text(asked, autoSize = WholeWords(min = 10.sp, max = 24.sp)) })
    }

    /** As on New card in French, beside its button. */
    @Test
    fun aTitleBesideAWideButtonKeepsItsWords() {
        val title = "Nouvelle carte"
        assertEquals(listOf("Nouvelle", "carte"), lines(title, 84.dp) { BarTitle(title) })
    }

    /** As on Share my progress in French. */
    @Test
    fun fourChoicesKeepTheirNamesWhole() {
        val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).build()
        val names = listOf("Semaine", "Mois", "Année", "Au total")
        assertEquals(listOf("Semaine"), lines("Semaine", 288.dp) { ConnectedChoices(names.map { ConnectedChoice(it, icon) }, selected = 0, onSelect = {}) })
    }
}
