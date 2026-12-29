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

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.ouilearn.ui.components.collectOnceInPlace
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow

/** What a page reads while it slides shows once it is in place, and not in the middle of the slide. */
@OptIn(ExperimentalTestApi::class)
class OnceInPlaceTest {
    private class Page : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

    @Test
    fun whatComesDuringTheSlideWaitsForItsEnd() = runDesktopComposeUiTest {
        val page = Page()
        val word = MutableStateFlow("")
        val links = MutableStateFlow("no links")
        // The page slides for as long as it isn't resumed.
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.STARTED }
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides page) {
                val shown by word.collectOnceInPlace { it.isNotEmpty() }
                val under by links.collectOnceInPlace()
                BasicText("$shown, $under")
            }
        }
        fun shows(text: String) {
            mainClock.advanceTimeBy(100)
            onNodeWithText(text).assertExists()
        }

        shows(", no links")
        word.value = "maison"
        shows("maison, no links")

        word.value = "la maison"
        links.value = "a lesson"
        shows("maison, no links")
        links.value = "two lessons"
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.RESUMED }
        shows("la maison, two lessons")

        // Another page over this one, or a dialog, changes nothing any more.
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.STARTED }
        word.value = "une maison"
        shows("une maison, two lessons")
    }

    @Test
    fun aPageTheLearnerComesBackToShowsWhatChangedAtOnce() = runDesktopComposeUiTest {
        val page = Page()
        val word = MutableStateFlow("maison")
        var there by mutableStateOf(true)
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.RESUMED }
        setContent {
            val pages = rememberSaveableStateHolder()
            CompositionLocalProvider(LocalLifecycleOwner provides page) {
                if (there) pages.SaveableStateProvider("word") { BasicText(word.collectOnceInPlace().value) }
            }
        }
        waitForIdle()
        there = false
        waitForIdle()
        // It slides back in with what it showed, and the change is read a moment later.
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.STARTED }
        mainClock.autoAdvance = false
        there = true
        mainClock.advanceTimeBy(50)
        onNodeWithText("maison").assertExists()
        word.value = "la maison"
        mainClock.advanceTimeBy(50)
        onNodeWithText("la maison").assertExists()
    }

    @Test
    fun aPageThatIsNeverResumedShowsItAllTheSame() = runDesktopComposeUiTest {
        val page = Page()
        val links = MutableStateFlow("no links")
        runOnIdle { page.lifecycle.currentState = Lifecycle.State.STARTED }
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides page) {
                val under by links.collectOnceInPlace()
                BasicText(under)
            }
        }
        links.value = "a lesson"
        waitForIdle()
        onNodeWithText("no links").assertExists()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("a lesson").fetchSemanticsNodes().isNotEmpty() }
    }
}
