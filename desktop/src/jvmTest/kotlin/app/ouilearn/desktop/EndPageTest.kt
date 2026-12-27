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

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AddButton
import app.ouilearn.ui.components.EndButton
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndLinks
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndTitle
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The foot of an end page stays on screen where it fits, and scrolls with the page where it would push the rest out. */
@OptIn(ExperimentalTestApi::class)
class EndPageTest {
    private fun page(width: Int, height: Int, textSize: Float = 1f, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, textSize)) {
                OuiLearnTheme(Settings()) {
                    EndPage(
                        foot = {
                            EndButton("Done") {}
                            EndLinks("Practise these 3" to {}, "Learn 5 more new words" to {})
                            Text("The last line of the foot")
                        },
                    ) {
                        EndTitle("Today’s cards are done", "You reviewed 28 cards this session.")
                        repeat(30) { Text("Word $it") }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    /** A round with [missed] words to look at again. */
    private fun round(width: Int, height: Int, missed: Int, textSize: Float = 1f, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, textSize)) {
                OuiLearnTheme(Settings()) {
                    EndPage(foot = { EndChoices({}, {}, {}) }) {
                        EndTitle("4 out of 20", null)
                        ReviewList("Look at these again", List(missed) { ReviewItem(AnnotatedString("mot $it"), "word $it") })
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    /** The words of a round, each with its button, and one for all of them under the list. */
    private fun roundWithButtons(width: Int, height: Int, missed: Int, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                OuiLearnTheme(Settings()) {
                    EndPage(foot = { EndChoices({}, {}, {}) }) {
                        EndTitle("4 out of 20", null)
                        ReviewList("Look at these again", List(missed) { ReviewItem(AnnotatedString("mot $it"), "word $it", end = { AddButton(false) {} }) }, below = 60.dp)
                        Button({}, Modifier.heightIn(min = 48.dp)) { Text("All of them") }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    @Test
    fun aWordWithoutAPageKeepsItsButtonInLine() = runDesktopComposeUiTest(width = 400, height = 800) {
        setContent {
            OuiLearnTheme(Settings()) {
                ReviewList(
                    "Look at these again",
                    listOf<(() -> Unit)?>({}, null, {}).mapIndexed { i, open -> ReviewItem(AnnotatedString("mot $i"), if (open == null) "word $i · no card yet" else "word $i", open, end = { AddButton(false) {} }) },
                )
            }
        }
        waitForIdle()
        assertEquals(1, onAllNodesWithText("Add").fetchSemanticsNodes().map { it.boundsInRoot.right }.also { assertEquals(3, it.size) }.distinct().size)
    }

    private fun DesktopComposeUiTest.words() = onAllNodes(hasText("word ", substring = true)).fetchSemanticsNodes().size

    @Test
    fun theWordsToLookAtAgainFillThePage() {
        round(400, 800, missed = 5) { assertEquals(5, words()) }
        round(400, 800, missed = 16) {
            val shown = words()
            assertTrue(shown in 7..10, "$shown words")
            onNodeWithText("Show ${16 - shown} more").performScrollTo().assertIsDisplayed().performClick()
            waitForIdle()
            assertEquals(16, words())
        }
    }

    @Test
    fun aSmallPageStillShowsThreeWordsAndNeverHidesOnlyTwo() = listOf(Triple(800, 280, 1f), Triple(360, 480, 2f)).forEach { (width, height, textSize) ->
        round(width, height, missed = 5, textSize) { assertEquals(5, words()) }
        round(width, height, missed = 6, textSize) { assertEquals(3, words()) }
    }

    /** Rows with a button are taller, and what is under the list is in sight without scrolling. */
    @Test
    fun rowsWithAButtonLeaveRoomForWhatIsUnderThem() = listOf(400 to 800, 412 to 915, 1280 to 800).forEach { (width, height) ->
        roundWithButtons(width, height, missed = 16) {
            val shown = words()
            assertTrue(shown in 4..9, "$shown words at $width x $height")
            onNodeWithText("Show ${16 - shown} more").assertIsDisplayed()
            val end = onNodeWithText("All of them").assertIsDisplayed().fetchSemanticsNode()
            assertEquals(end.size.height.toFloat(), end.boundsInRoot.height, "cut off at $width x $height")
        }
    }

    private fun DesktopComposeUiTest.footScrolls(): Boolean =
        onAllNodes(hasText("Done") and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun onAPhoneTheFootStays() = page(400, 800) {
        assertEquals(false, footScrolls())
        onNodeWithText("Word 29").performScrollTo().assertIsDisplayed()
        onNodeWithText("The last line of the foot").assertIsDisplayed()
    }

    @Test
    fun inLandscapeAndAtTheLargestTextThePageScrollsAsOne() {
        for ((width, height, textSize) in listOf(Triple(800, 280, 1f), Triple(360, 480, 2f))) page(width, height, textSize) {
            assertEquals(true, footScrolls())
            onNodeWithText("You reviewed 28 cards this session.").assertIsDisplayed()
            onNodeWithText("The last line of the foot").performScrollTo().assertIsDisplayed()
        }
    }
}
