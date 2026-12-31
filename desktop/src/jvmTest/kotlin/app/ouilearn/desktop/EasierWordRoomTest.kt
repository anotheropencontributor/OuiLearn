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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** **Easier word** and **I know it** stand clear of the word under them. */
@OptIn(ExperimentalTestApi::class)
class EasierWordRoomTest {
    private class Page(val width: Int, val height: Int, val textSize: Float)

    private val pages = listOf(Page(320, 640, 1f), Page(320, 640, 2f), Page(412, 900, 1f), Page(1200, 800, 1f))

    @Test
    fun aShortWord() = easier("lx-rousse-noun", "une rousse", pages) {
        assertNothing("un roux")
        reveal("redhead (woman)")
        // Its article is read from the deck after the meaning is there.
        waitUntil("un roux", timeoutMillis = 10_000) { onAllNodes(hasText("un roux")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aLongWord() = easier("lx-contre-interrogatoire-noun", "contre-interrogatoire", pages.take(2))

    @Test
    fun theMeaningsOnTheWayBack() = easier("lx-rousse-noun", "redhead (woman)", pages.take(1), StudyDirections.EnglishToFrench) {
        assertNothing("un roux")
        assertNothing("une rousse")
    }

    private fun easier(id: String, shows: String, pages: List<Page>, directions: StudyDirections = StudyDirections.FrenchToEnglish, test: DesktopComposeUiTest.() -> Unit = {}) {
        val settings: (Settings) -> Settings = {
            pastSetup(it).copy(autoplay = Autoplay.Never, directions = directions, answerMode = AnswerMode.Flip, firstDays = false, startLevel = Level.C2, mixEasierWords = true)
        }
        withDesktopApp(settings) { app ->
            runBlocking {
                val now = app.container.settings.current()
                app.container.study.setFlagAll(app.container.deck.allEntries().map { it.id } - id, Flag.Mastered, now)
            }
            for (page in pages) runDesktopComposeUiTest(width = page.width, height = page.height) {
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f, page.textSize)) { Screens(app, launch = Launch.Study, onLaunchHandled = {}) } }
                waitUntil("shows $shows", timeoutMillis = 30_000) { onAllNodes(hasText(shows, substring = true)).fetchSemanticsNodes().isNotEmpty() }
                val room = roomOver(shows)
                assertTrue(room >= 28, "$room dp over « $shows » at ${page.width} x ${page.height}, text ${page.textSize}")
                test()
            }
        }
    }

    /** The rows with nothing drawn on them between the lower of the two chips and the letters. The box of a text starts above its letters. */
    private fun DesktopComposeUiTest.roomOver(text: String): Int {
        val chips = listOf("Easier word", "I know it").maxOf { onNode(hasText(it) and hasClickAction()).fetchSemanticsNode().boundsInRoot.bottom }.toInt()
        val word = onAllNodes(hasText(text, substring = true), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
        val drawn = onRoot().captureToImage().toPixelMap()
        // The first two rows can hold the soft edge of a chip.
        val ground = drawn[word.left.toInt(), chips + 6]
        return 2 + (chips + 2..word.bottom.toInt()).indexOfFirst { y -> (word.left.toInt()..<word.right.toInt()).any { x -> drawn[x, y] != ground } }
    }

    private fun DesktopComposeUiTest.assertNothing(text: String) = onNode(hasText(text, substring = true)).assertDoesNotExist()

    private fun DesktopComposeUiTest.reveal(meaning: String) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Spacebar) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(meaning, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
