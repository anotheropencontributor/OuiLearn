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

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** On a phone with large text, in French, a label moves to a line of its own before one of its words is broken in two. */
@OptIn(ExperimentalTestApi::class)
class WholeWordsTest {

    @Test
    fun theButtonsUnderATypedAnswer() = withLargeText(360, 1.6f) {
        click("Étudier")
        // A word is shown before it is asked for the first time.
        waitUntil(timeoutMillis = 30_000) { shows("Vérifier") || shows("Continuer") }
        if (shows("Continuer")) click("Continuer")
        assertWholeWords("Vérifier")
    }

    @Test
    fun theKeyBesideAButtonsWords() = withLargeText(360, 1.6f) {
        click("Apprendre")
        click("S’entraîner")
        click("Que diriez")
        assertWholeWords("Voir les expressions")
    }

    @Test
    fun anEndingAndItsNouns() = withLargeText(330, 2f) {
        click("Apprendre")
        click("S’entraîner")
        click("Le ou la")
        click("-ance")
        assertWholeWords("presque toujours")
    }

    @Test
    fun theHeadingsOfTheFilters() = withLargeText(360, 1.6f) {
        click("Apprendre")
        click("Lecture")
        click("Filtres")
        click("Non lus seulement")
        assertWholeWords("Effacer les filtres")
    }

    @Test
    fun aWordBesideItsLabels() = withLargeText(330, 2f) {
        click("Parcourir")
        click("Mots et expressions")
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("mec")
        assertWholeWords("mec", "guy")
    }

    @Test
    fun aMessageAndItsButton() {
        fun message(width: Int, fontScale: Float, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = 600) {
            val messages = SnackbarHostState()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { OuiLearnTheme(Settings()) { MessageHost(messages) } }
                LaunchedEffect(Unit) { messages.showSnackbar("Brouillon gardé", "Abandonner", duration = SnackbarDuration.Indefinite) }
            }
            assertWholeWords("Brouillon gardé", "Abandonner")
            test()
        }
        fun DesktopComposeUiTest.under(): Boolean {
            val (text, button) = listOf("Brouillon gardé", "Abandonner").map { onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
            return button.top >= text.bottom
        }
        message(320, 2f) { assertTrue(under()) }
        message(412, 1f) { assertFalse(under()) }
    }

    private fun withLargeText(width: Int, fontScale: Float, test: DesktopComposeUiTest.() -> Unit) =
        withDesktopApp({ pastSetup(it).copy(firstDays = false, answerMode = AnswerMode.Type) }) { app ->
            app.languages.setLanguage(AppLanguage.French)
            runDesktopComposeUiTest(width = width, height = 1200) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { Screens(app, launch = null, onLaunchHandled = {}) }
                }
                test()
            }
        }

    /** Once every one of [shown] shows, no text on the page has a line that ends inside a word. */
    private fun DesktopComposeUiTest.assertWholeWords(vararg shown: String) {
        for (text in shown) waitUntil("“$text” shows", 30_000) { shows(text) }
        waitForIdle()
        val broken = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().flatMap { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            results.filter { result ->
                val text = result.layoutInput.text
                (0 until result.lineCount - 1).map(result::getLineEnd).any { it in 1 until text.length && text[it - 1].isLetter() && text[it].isLetter() }
            }.map { it.layoutInput.text.text }
        }
        assertTrue(broken.isEmpty(), "Broken in two: $broken")
    }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name, substring = true)) and hasClickAction() and !hasSetTextAction()
        waitUntil("“$name” can be clicked", 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }
}
