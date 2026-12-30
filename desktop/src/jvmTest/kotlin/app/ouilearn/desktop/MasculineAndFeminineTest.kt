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
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** A masculine and a feminine with a card each show each other. */
@OptIn(ExperimentalTestApi::class)
class MasculineAndFeminineTest {
    private val opened = mutableListOf<String>()

    @Test
    fun eachOpensTheOther() = withDesktopApp { app ->
        details(app, "lx-rousse-noun", shows = "un roux") {
            onNode(hasText("Masculine")).assertExists()
            onNode(hasText("un roux") and hasClickAction()).performClick()
            assertEquals(listOf("lx-roux-noun"), opened)
        }
        details(app, "lx-roux-noun", shows = "une rousse") {
            onNode(hasText("Feminine")).assertExists()
            onNode(hasText("une rousse") and hasClickAction()).performClick()
            assertEquals(listOf("lx-roux-noun", "lx-rousse-noun"), opened)
        }
    }

    /** « Une reine » is the opposite of « un roi » as well, for the answers. The page says it once. */
    @Test
    fun anOppositeIsNotShownTwice() = withDesktopApp { app ->
        details(app, "lx-roi-noun", shows = "une reine") {
            onNode(hasText("Feminine")).assertExists()
            onNode(hasText("une reine")).assertExists()
            onNode(hasText("Opposites")).assertDoesNotExist()
        }
    }

    private fun details(app: DesktopApp, id: String, shows: String, test: DesktopComposeUiTest.() -> Unit) {
        val entry = runBlocking { app.container.deck.get(id)!! }
        val settings = Settings()
        runDesktopComposeUiTest(width = 412, height = 2400) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalDensity provides Density(1f)) {
                    OuiLearnTheme(settings) { Column(Modifier.padding(horizontal = 16.dp)) { EntryDetails(entry, settings, {}, onOpenEntry = { id, _ -> opened += id }) } }
                }
            }
            waitUntil("shows $shows", timeoutMillis = 30_000) { onAllNodes(hasText(shows)).fetchSemanticsNodes().isNotEmpty() }
            test()
        }
    }
}
