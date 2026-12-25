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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.reading.ReadingList
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

/** The list of texts when the app was closed behind it and opens again with what it had saved. */
@OptIn(ExperimentalTestApi::class)
class ReadingListTest {
    /** One life of the app: what it saved comes from the one before, and its view models start anew. */
    private class Life(saved: Map<String, List<Any?>>?) : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        val registry = SaveableStateRegistry(saved) { true }
    }

    @Test
    fun theLevelChosenIsStillShown() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.B1) }, EnglishChoice.UK) { app ->
        val settings = runBlocking { app.container.settings.current() }
        fun live(life: Life, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 412, height = 900) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalViewModelStoreOwner provides life, LocalSaveableStateRegistry provides life.registry) {
                    OuiLearnTheme(settings) { ReadingList({}, {}, PaddingValues()) }
                }
            }
            test()
        }
        val first = Life(null)
        var saved: Map<String, List<Any?>>? = null
        live(first) {
            waitFor("Level: B1")
            onAllNodes(hasContentDescription("Level: B1") and hasClickAction()).onFirst().performClick()
            waitFor("C1")
            onAllNodes(hasText("C1") and hasClickAction()).onFirst().performClick()
            waitFor("Level: C1")
            saved = runOnIdle { first.registry.performSave() }
        }
        live(Life(saved)) { waitFor("Level: C1") }
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", 15_000) { shows(text) }
}
