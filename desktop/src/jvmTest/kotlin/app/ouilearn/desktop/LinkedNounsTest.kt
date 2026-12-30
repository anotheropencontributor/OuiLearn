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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The synonyms and opposites of a noun stand with their article, as the titles of their own cards do. */
@OptIn(ExperimentalTestApi::class)
class LinkedNounsTest {
    private val spoken = mutableListOf<String>()

    /** The row is one button, so a screen reader says what it shows. */
    @Test
    fun anOppositeIsShownAndReadWithItsArticle() = withDesktopApp { app ->
        details(app, "lx-grand-noun", shows = "un petit / une petite") {
            assertTrue(onAllNodes(hasText("un petit / une petite") and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
            listen()
            assertEquals(listOf("un petit / une petite"), spoken)
        }
    }

    @Test
    fun withArticlesOffTheWordStandsAlone() = withDesktopApp { app ->
        details(app, "lx-grand-noun", shows = "petit", settings = Settings(showArticles = false)) {
            listen()
            assertEquals(listOf("petit"), spoken)
        }
    }

    @Test
    fun theGenderStandsBesideAnArticleThatHidesIt() = withDesktopApp { app ->
        details(app, "hardiesse", shows = "l’audace") { assertTrue("f." in texts(), "${texts()}") }
    }

    /** « Une prestidigitatrice » is wider than the row on the smallest phone with the largest text, so it gets smaller. */
    @Test
    fun aLongPairBreaksBetweenItsWords() = withDesktopApp { app ->
        val pages = mapOf(
            "lx-illusionniste-noun" to "un prestidigitateur / une prestidigitatrice",
            "lx-successeur-noun" to "un prédécesseur / une prédécesseure (prédécesseuse)",
            "lx-ravitaillement-noun" to "l’approvisionnement",
        )
        for ((id, shown) in pages) for (textSize in listOf(1f, 2f)) details(app, id, shown, width = 320, textSize = textSize) {
            val laidOut = mutableListOf<TextLayoutResult>()
            onAllNodes(hasText(shown), useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
            val text = laidOut.single()
            val lines = (0 until text.lineCount).map { shown.substring(text.getLineStart(it), text.getLineEnd(it)) }
            assertTrue(lines.dropLast(1).all { it.endsWith(' ') }, "$lines at $textSize")
        }
    }

    private fun details(app: DesktopApp, id: String, shows: String, settings: Settings = Settings(), width: Int = 412, textSize: Float = 1f, test: DesktopComposeUiTest.() -> Unit) {
        val entry = runBlocking { app.container.deck.get(id)!! }
        runDesktopComposeUiTest(width = width, height = 2400) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalDensity provides Density(1f, textSize)) {
                    OuiLearnTheme(settings) { Column(Modifier.padding(horizontal = 16.dp)) { EntryDetails(entry, settings, { spoken += it }, onOpenEntry = { _, _ -> }) } }
                }
            }
            waitUntil("shows $shows", timeoutMillis = 30_000) { shows in texts() }
            test()
        }
    }

    private fun DesktopComposeUiTest.listen() = onAllNodes(hasContentDescription("Listen")).onFirst().performSemanticsAction(SemanticsActions.OnClick)

    private fun DesktopComposeUiTest.texts() =
        onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
}
