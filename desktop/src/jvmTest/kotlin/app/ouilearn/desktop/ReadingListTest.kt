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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.reading.ReadingList
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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
        // Another level of their own, chosen while the list was away, is the one it opens at.
        runBlocking { app.container.settings.update { it.copy(startLevel = Level.B2) } }
        live(Life(saved)) { waitFor("Level: B2") }
    }

    /** Cards side by side are as tall as each other, and none is too low for what it says, the mark of a read text included. */
    @Test
    fun aRowOfTextsIsAsTallAsItsTallest() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.B1) }, EnglishChoice.UK) { app ->
        val settings = runBlocking { app.container.settings.current() }
        runBlocking { app.container.content.reading().texts.filter { it.level == Level.B1 }.forEachIndexed { i, text -> if (i % 2 == 0) app.container.activityProgress.markReading(text.id, true) } }
        val life = Life(null)
        var width by mutableStateOf(640)
        runDesktopComposeUiTest(width = 800, height = 4000) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalViewModelStoreOwner provides life, LocalWideLayout provides true) {
                    OuiLearnTheme(settings) { Box(Modifier.width(width.dp)) { ReadingList({}, {}, PaddingValues()) } }
                }
            }
            waitFor("Level: B1")
            fun cards() = onAllNodes(hasClickAction() and hasText("\u00A0min", substring = true)).fetchSemanticsNodes()
            waitUntil("the texts", 30_000) { cards().size > 10 }
            for (room in 640..790 step 15) {
                width = room
                waitForIdle()
                val cards = cards()
                for ((_, row) in cards.groupBy { it.positionInRoot.y }) assertEquals(1, row.map { it.size.height }.distinct().size, "in $room")
                val lines = onAllNodes(hasText("\u00A0min", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                for (card in cards) {
                    val line = lines.single { card.boundsInRoot.contains(it.positionInRoot) }
                    assertTrue(line.positionInRoot.y + line.size.height <= card.positionInRoot.y + card.size.height - 8, "in $room: ${card.config}")
                }
            }
        }
    }

    /** A phone that is opened, or a tablet that is turned, has another number of texts beside each other. */
    @Test
    fun theListKeepsItsPlaceWithMoreOrFewerColumns() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.B1) }, EnglishChoice.UK) { app ->
        val settings = runBlocking { app.container.settings.current() }
        val life = Life(null)
        var width by mutableStateOf(400)
        runDesktopComposeUiTest(width = 1200, height = 700) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalViewModelStoreOwner provides life, LocalWideLayout provides true) {
                    OuiLearnTheme(settings) { Box(Modifier.width(width.dp)) { ReadingList({}, {}, PaddingValues()) } }
                }
            }
            waitFor("Level: B1")
            val cards = hasClickAction() and hasText("\u00A0min", substring = true)
            waitUntil("the texts", 30_000) { onAllNodes(cards).fetchSemanticsNodes().size > 2 }
            fun titles() = onAllNodes(cards).fetchSemanticsNodes().sortedWith(compareBy({ it.positionInRoot.y }, { it.positionInRoot.x })).map { it.config[SemanticsProperties.Text].first().text }
            for (rows in 6..9) {
                width = 400
                waitForIdle()
                onNode(hasScrollToIndexAction()).performScrollToIndex(rows)
                waitForIdle()
                val top = titles().first()
                for (room in listOf(700, 400, 1000)) {
                    width = room
                    waitForIdle()
                    assertTrue(top in titles().take(3), "$top left the top at $room: ${titles()}")
                }
            }
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", 30_000) { shows(text) }
}
