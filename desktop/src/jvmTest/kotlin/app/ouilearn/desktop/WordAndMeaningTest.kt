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

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.ConjugationSection
import app.ouilearn.ui.components.WordAndMeaning
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A word beside its meaning keeps its letters together, however narrow the row. */
@OptIn(ExperimentalTestApi::class)
class WordAndMeaningTest {
    private val style = TextStyle(fontSize = 17.sp)

    private fun row(width: Int, word: String, meaning: String, leastMeaning: Dp = 0.dp, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = 400) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Column { WordAndMeaning({ Text(word, style = style) }, { Text(meaning, style = style) }, leastMeaning = leastMeaning) }
            }
        }
        waitForIdle()
        test()
    }

    private fun DesktopComposeUiTest.lines(text: String): Int {
        val laidOut = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
        return laidOut.single().lineCount
    }

    private fun DesktopComposeUiTest.bounds(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot()

    @Test
    fun shortWordsShareTheRowInHalves() = row(316, "la gare", "station") {
        assertEquals(0.dp, bounds("la gare").left)
        assertEquals(166.dp, bounds("station").left)
    }

    /** In two columns on a 7-inch tablet, half a row is about 100 dp. */
    @Test
    fun aLongWordTakesRoomFromTheOther() = row(230, "éventuellement", "possibly") {
        assertEquals(1, lines("éventuellement"))
        assertEquals(1, lines("possibly"))
        assertTrue(bounds("possibly").left > 123.dp)
        assertTrue(abs((bounds("possibly").top - bounds("éventuellement").top).value) <= 1f)
    }

    @Test
    fun twoLongWordsGoOneUnderTheOther() = row(180, "éventuellement", "straightforwardly") {
        assertEquals(1, lines("éventuellement"))
        assertEquals(1, lines("straightforwardly"))
        assertTrue(bounds("straightforwardly").top >= bounds("éventuellement").bottom)
    }

    @Test
    fun rowsThatNeedTheSameRoomBeginAtTheSamePlace() = row(316, "la gare", "station", leastMeaning = 200.dp) {
        assertEquals(116.dp, bounds("station").left)
    }

    /** On a phone, « accompagneraient » is wider than the forms' usual part of the table. */
    @Test
    fun aConjugationTableKeepsItsFormsWhole() = runDesktopComposeUiTest(width = 328, height = 1200) {
        val table = FrenchConjugator.conjugate("accompagner")!!
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                OuiLearnTheme(Settings()) { ConjugationSection(table, Settings(), onSpeak = {}, englishGloss = "to accompany") }
            }
        }
        onNodeWithText("Conjugations").performClick()
        onNodeWithText("Conditionnel").performScrollTo().performClick()
        waitForIdle()
        // « je » and « tu » have the same one.
        val forms = table.tenses.getValue(VerbTense.Conditionnel).map { it.form }.drop(2)
        assertEquals(1, forms.map { bounds(it).left }.distinct().size)
        for (form in forms) assertEquals(1, lines(form), form)
    }
}
