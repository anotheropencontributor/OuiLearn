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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.lessons.LessonsList
import app.ouilearn.ui.mistakes.MistakesScreen
import app.ouilearn.ui.phrasebook.SituationScreen
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.topics.TopicScreen
import app.ouilearn.ui.triage.PickWordsScreen
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Lists that have another number of columns once a phone is opened or a tablet is turned. */
@OptIn(ExperimentalTestApi::class)
class KeptPlaceTest {
    @Test
    fun lessons() = keepsItsPlace { LessonsList({}, {}, PaddingValues()) }

    @Test
    fun aTopic() = keepsItsPlace { TopicScreen("shopping", {}, {}, {}, {}) }

    @Test
    fun aSituation() = keepsItsPlace { SituationScreen("opinion", {}, {}) }

    @Test
    fun commonMistakes() = keepsItsPlace { MistakesScreen({}, {}, {}, {}) }

    @Test
    fun pickWords() = keepsItsPlace { PickWordsScreen({}) }

    /** The page of a lesson has its example sentences in columns. */
    @Test
    fun aLesson() = keepsItsPlace { LessonScreen("a1-modals", {}, {}) }

    /** What the overview takes over in a wide window is in sight again without it. */
    @Test
    fun aLessonOpensAndClosesAtItsTop() = comesBackToItsTop { LessonScreen("a1-modals", {}, {}) }

    @Test
    fun aSituationOpensAndClosesAtItsTop() = comesBackToItsTop { SituationScreen("opinion", {}, {}) }

    private fun comesBackToItsTop(page: @Composable () -> Unit) = widened(page) { resize ->
        val top = topRow().first()
        resize(1500)
        assertTrue(top !in topRow(), "the overview has it at 1500")
        resize(NARROW)
        assertTrue(top in topRow(), "\"$top\" is above the page: ${topRow()}")
    }

    /** Whatever stands at the top is still in the top row with more and with fewer columns. */
    private fun keepsItsPlace(page: @Composable () -> Unit) = widened(page) { resize ->
        for (row in 3..12) {
            resize(NARROW)
            onNode(hasScrollToIndexAction()).performScrollToIndex(row)
            waitForIdle()
            val top = topRow().first()
            for (room in listOf(840, 1500, NARROW, 1100)) {
                resize(room)
                val now = topRow()
                assertTrue(top in now, "\"$top\" left the top at $room: $now")
            }
        }
    }

    /** Runs [test] on [page], narrow at first, with a way to give it another width. */
    private fun widened(page: @Composable () -> Unit, test: DesktopComposeUiTest.(resize: (Int) -> Unit) -> Unit) =
        withDesktopApp({ pastSetup(it).copy(startLevel = Level.B1) }, EnglishChoice.UK) { app ->
            val settings = runBlocking { app.container.settings.current() }
            val life = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
            var width by mutableStateOf(NARROW)
            runDesktopComposeUiTest(width = 1600, height = 500) {
                setContent {
                    CompositionLocalProvider(LocalAppServices provides app.container, LocalViewModelStoreOwner provides life, LocalWideLayout provides true) {
                        OuiLearnTheme(settings) { Box(Modifier.width(width.dp)) { page() } }
                    }
                }
                waitUntil("the list", 30_000) { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
                test {
                    width = it
                    waitForIdle()
                }
            }
        }

    /** What the row at the top of the list says, from the left. */
    private fun DesktopComposeUiTest.topRow(): List<String> {
        val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode()
        val texts = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.within(list) && it.boundsInRoot.height > 0 }
        val top = texts.minOf { it.boundsInRoot.top }
        return texts.filter { it.boundsInRoot.top < top + 60 }.sortedBy { it.boundsInRoot.left }.map { it.config[SemanticsProperties.Text].first().text }
    }

    private fun SemanticsNode.within(list: SemanticsNode): Boolean = generateSequence(parent) { it.parent }.any { it.id == list.id }

    private companion object {
        const val NARROW = 400
    }
}
