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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.ScrollZoom
import app.ouilearn.ui.components.TextSizePopup
import app.ouilearn.ui.components.pinchTextSize
import app.ouilearn.ui.components.steppedTextScale
import app.ouilearn.ui.theme.LARGEST_PAGES
import app.ouilearn.ui.theme.LocalAppTextScale
import app.ouilearn.ui.theme.TabsTextSize
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Changing the App text size from a page: Ctrl and scrolling in the desktop window, a pinch on a
 * tablet, the steps both take, and the popup that names the setting while it changes.
 */
@OptIn(ExperimentalTestApi::class)
class TextSizeTest {

    @Test
    fun scrollingWithCtrlStepsTheTextSize() {
        // A wheel: each notch up is one size bigger, each notch down one smaller.
        val wheel = ScrollZoom()
        assertEquals(1, wheel.steps(-1f, 1_000))
        assertEquals(1, wheel.steps(-1f, 1_050))
        assertEquals(-1, wheel.steps(1f, 1_100))
        assertEquals(-3, wheel.steps(3f, 1_150))

        // A touchpad: small moves add up to a step, and the rest counts towards the next.
        val pad = ScrollZoom()
        assertEquals(listOf(0, 0, 1, 0, 0, 1), List(6) { i -> pad.steps(-0.375f, 2_000L + i * 16) })

        // Turning round or pausing starts again, so half a step left over is not kept.
        val turned = ScrollZoom()
        assertEquals(0, turned.steps(-0.75f, 3_000))
        assertEquals(0, turned.steps(0.5f, 3_016))
        assertEquals(-1, turned.steps(0.5f, 3_032))
        assertEquals(0, turned.steps(-0.75f, 3_048))
        assertEquals(0, turned.steps(-0.75f, 4_000))
    }

    @Test
    fun aPinchStepsTheTextSizeAndScrollingWithTwoFingersDoesNot() = runDesktopComposeUiTest(width = 800, height = 600) {
        var steps = 0
        val scroll = ScrollState(0)
        setContent {
            Box(Modifier.fillMaxSize().testTag("page").pinchTextSize(enabled = true) { steps += it }) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    repeat(40) { Text("Line $it", Modifier.height(48.dp)) }
                }
            }
        }
        // Two fingers 100 px apart move to 300 px apart: three times as far, eleven times a tenth more.
        onNodeWithTag("page").performTouchInput { pinch(Offset(350f, 300f), Offset(250f, 300f), Offset(450f, 300f), Offset(550f, 300f)) }
        assertEquals(11, steps)
        // And back together. The last steps are short of a finger's slop, so a few are not taken.
        steps = 0
        onNodeWithTag("page").performTouchInput { pinch(Offset(250f, 300f), Offset(350f, 300f), Offset(550f, 300f), Offset(450f, 300f)) }
        assertTrue(steps in -11..-8, "$steps steps")
        // Side by side up the page, the same distance apart: the page scrolls and the size stays.
        steps = 0
        onNodeWithTag("page").performTouchInput { pinch(Offset(300f, 500f), Offset(300f, 200f), Offset(500f, 500f), Offset(500f, 200f)) }
        assertEquals(0, steps)
        assertTrue(scroll.value > 0)
    }

    /** The size can change while a word is on the screen, and « un jardin » then lost its second word. */
    @Test
    fun aHeadwordStaysWholeWhenTheSizeChanges() = runDesktopComposeUiTest(width = 320, height = 600) {
        var scale by mutableFloatStateOf(1f)
        val card = Entry(id = "", type = EntryType.Word, level = Level.A1, term = "un jardin", en = emptyList())
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { Headword(card, Settings(), onSpeak = {}) }
        }
        for (size in listOf(1f, 1.4f, 1.6f, 1f)) {
            scale = size
            waitForIdle()
            val laidOut = mutableListOf<TextLayoutResult>()
            onNodeWithText("un jardin").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
            assertEquals("un jardin".length, laidOut.single().getLineEnd(0), "at $size")
        }
    }

    /** The button that reads it aloud comes right after the word or under it, and doesn't push it off the middle. */
    @Test
    fun aHeadwordStandsInTheMiddle() {
        // The serif of a Mac or of Windows is almost a quarter narrower than the one on Linux, so these pages take their width from the word.
        fun wide(term: String): Float {
            var wide = 0f
            runDesktopComposeUiTest(width = 2000, height = 900) {
                val card = Entry(id = "", type = EntryType.Expression, level = Level.A1, term = term, en = emptyList())
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f)) { Headword(card, Settings(), onSpeak = {}) } }
                wide = onNodeWithText(term).fetchSemanticsNode().boundsInRoot.width
            }
            return wide
        }
        fun check(term: String, width: Int, size: Float, under: Boolean, inLines: Int? = null) = runDesktopComposeUiTest(width = width, height = 900) {
            val card = Entry(id = "", type = EntryType.Expression, level = Level.A1, term = term, en = emptyList())
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, size)) { Headword(card, Settings(), onSpeak = {}) } }
            val laidOut = mutableListOf<TextLayoutResult>()
            onNodeWithText(term).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
            val lines = laidOut.single()
            if (inLines != null) assertEquals(inLines, lines.lineCount)
            val word = onNodeWithText(term).fetchSemanticsNode().boundsInRoot
            for (line in 0 until lines.lineCount) {
                assertEquals(width / 2f, word.left + (lines.getLineLeft(line) + lines.getLineRight(line)) / 2, 2f, "line $line of $term at $width dp and $size")
            }
            val button = onNodeWithContentDescription("Listen").fetchSemanticsNode().boundsInRoot
            assertEquals(under, button.center.y > word.bottom, "$button and $word")
            if (under) assertEquals(width / 2f, button.center.x, 2f, "the button under $term")
            else assertTrue(button.left - word.left - lines.getLineRight(lines.lineCount - 1) in 0f..6f, "$button after $word")
            assertTrue(button.right <= width)
        }
        check("un jardin", 412, 1f, under = false)
        check("faire la grasse matinée", (wide("faire la grasse matinée") * 0.7f).roundToInt(), 1f, under = false, inLines = 2)
        check("faire la grasse matinée", 280, 2f, under = true)
        // One line with the button under it is better than a line for each word. At its smallest, 0.72 of its
        // size, the word leaves room here for one button of 48 dp but not for one on both sides.
        check("une destination", (wide("une destination") * 0.72f + 72f).roundToInt(), 1f, under = true, inLines = 1)
        check("consciencieux/consciencieuse", 288, 1f, under = true)
    }

    /** Large text has a lot of empty height of its own, which made the gaps over and under it look uneven. */
    @Test
    fun theTagsStandAsFarFromTheLettersOnEveryWord() {
        fun gap(term: String, letters: Float) = runDesktopComposeUiTest(width = 700, height = 900) {
            val card = Entry(id = "", type = EntryType.Expression, level = Level.A1, term = term, en = emptyList())
            setContent { Headword(card, Settings(), onSpeak = {}) }
            val laidOut = mutableListOf<TextLayoutResult>()
            onNodeWithText(term).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
            val text = laidOut.single()
            val word = onNodeWithText(term).fetchSemanticsNode().boundsInRoot
            val end = word.top + text.lastBaseline + letters * text.layoutInput.style.fontSize.value
            assertEquals(16f, onNodeWithText("A1").fetchSemanticsNode().boundsInRoot.top - end, 2f, term)
            assertTrue(word.top + text.firstBaseline >= text.layoutInput.style.fontSize.value * 0.5f, "$term is cut at $word")
        }
        gap("un cri", letters = 0f)
        gap("État", letters = 0f)
        gap("Çà et là", letters = 0.23f)
        gap("y a pas", letters = 0.23f)
    }

    /** An expression can be longer than the blank it stood behind, and take one more line than the question did. */
    @Test
    fun aLongerAnswerDoesNotLieOverWhatIsUnderIt() = runDesktopComposeUiTest(width = 360, height = 600) {
        val answer = "Il a tout de suite accepté, d’autant plus que c’était gratuit."
        setContent {
            Ask(line = null, asked = "Il a tout de suite accepté, _____ c’était gratuit.", under = { Text("under it") }) { Text(answer, style = it) }
        }
        val laidOut = mutableListOf<TextLayoutResult>()
        onNodeWithText(answer).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(laidOut) }
        val end = onNodeWithText(answer).fetchSemanticsNode().boundsInRoot.top + laidOut.single().lastBaseline
        assertTrue(onNodeWithText("under it").fetchSemanticsNode().boundsInRoot.top >= end + 8f)
    }

    /** The same for what a question asks, such as a verb to conjugate. */
    @Test
    fun aVerbToConjugateStandsInTheMiddle() = runDesktopComposeUiTest(width = 360, height = 600) {
        setContent { Ask(line = null, asked = "essayer", onListen = {}) { Text("essayer", style = it) } }
        assertEquals(180f, onNodeWithText("essayer").fetchSemanticsNode().boundsInRoot.center.x, 2f)
    }

    @Test
    fun theStepsKeepToTheSlidersRange() {
        assertEquals(1.05f, steppedTextScale(1f, 1))
        assertEquals(0.95f, steppedTextScale(1f, -1))
        assertEquals(1.4f, steppedTextScale(1.35f, 3))
        assertEquals(0.85f, steppedTextScale(0.9f, -11))
        assertEquals(1f, steppedTextScale(1.3f, 0))
        // A computer's window goes further, and a phone that gets its size from there starts at its own largest.
        assertEquals(1.75f, steppedTextScale(1.7f, 3, LARGEST_PAGES))
        assertEquals(1.35f, steppedTextScale(1.75f, -1))
    }

    /** In the app's window the size enlarges tiles as well as text, and the tabs stay as they are for someone who asked for that. */
    @Test
    fun inAComputersWindowTheWholePageGrows() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        fun sizes(size: Float, follow: Boolean): Pair<Float, Float> {
            runBlocking { app.container.settings.update { it.copy(uiTextScale = size, tabsFollowTextSize = follow) } }
            var found = 0f to 0f
            runDesktopComposeUiTest(width = 1920, height = 1021) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}, zooms = true) }
                fun high(text: String) = onAllNodes(hasText(text) and hasClickAction()).fetchSemanticsNodes(atLeastOneRootRequired = false).firstOrNull()?.boundsInRoot?.height
                waitUntil("Today shows", 60_000) { high("Study") != null && high("Browse") != null }
                waitForIdle()
                found = high("Study")!! to high("Browse")!!
            }
            return found
        }
        val (button, tab) = sizes(1f, follow = true)
        assertEquals(52f * 1.25f, button, 1f)
        sizes(1.4f, follow = false).let { (large, same) ->
            assertEquals(52f * 1.75f, large, 1f)
            assertEquals(tab, same, 1f)
        }
        assertEquals(tab, sizes(0.85f, follow = false).second, 1f)
    }

    /** Someone who made the text larger before the pages grew with the window doesn't get it enlarged twice, and only the first start changes it. */
    @Test
    fun aSizeFromBeforeStaysAboutTheSame() = withDesktopApp({ it.copy(uiTextScale = 1.4f) }) { app ->
        val room = DpSize(1920.dp, 1021.dp)
        runBlocking {
            assertFalse(app.sizeKept)
            app.keepTextSize(room)
            assertTrue(app.sizeKept)
            assertEquals(1.1f, app.container.settings.current().uiTextScale)
        }
    }

    @Test
    fun theTabsFollowTheAppTextSizeUnlessToldNotTo() = runDesktopComposeUiTest(width = 800, height = 600) {
        var following = 0f
        var fixed = 0f
        setContent {
            // The device at 1.25 and App text size at 140 %, as the theme hands them on.
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.25f * 1.4f), LocalAppTextScale provides 1.4f) {
                TabsTextSize(follow = true) { following = LocalDensity.current.fontScale }
                TabsTextSize(follow = false) { fixed = LocalDensity.current.fontScale }
            }
        }
        waitForIdle()
        assertEquals(1.75f, following, 0.001f)
        assertEquals(1.25f, fixed, 0.001f)
    }

    @Test
    fun thePopupNamesTheSettingWhileItChangesAndThenGoes() = runDesktopComposeUiTest(width = 800, height = 600) {
        // The screens can start afresh with changes already counted, as after a new English
        // spelling on the desktop: those were shown before and show nothing now.
        var changes by mutableIntStateOf(3)
        setContent { Box(Modifier.fillMaxSize()) { TextSizePopup(changes, 1.15f) {} } }
        waitForIdle()
        assertTrue(onAllNodesWithText("115%").fetchSemanticsNodes().isEmpty())
        changes++
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("115%").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, onAllNodesWithText("App text size").fetchSemanticsNodes().size)
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("115%").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun thePopupStaysUnderThePointerAndItsButtonsChangeTheSize() = runDesktopComposeUiTest(width = 800, height = 600) {
        var changes by mutableIntStateOf(0)
        var scale by mutableFloatStateOf(1.35f)
        val taken = mutableListOf<Int>()
        setContent {
            Box(Modifier.fillMaxSize()) {
                TextSizePopup(changes, scale) { steps ->
                    taken += steps
                    scale = steppedTextScale(scale, steps)
                }
            }
        }
        changes++
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("135%").fetchSemanticsNodes().isNotEmpty() }

        // With the pointer over it, it stays well past its usual time.
        onNodeWithText("App text size").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(5_000)
        assertTrue(onAllNodesWithText("135%").fetchSemanticsNodes().isNotEmpty())

        // Its buttons change the size a step at a time, as far as the slider goes.
        onNodeWithContentDescription("Bigger text").performClick()
        assertEquals(listOf(1), taken)
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("140%").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Bigger text").assertIsNotEnabled()
        onNodeWithContentDescription("Smaller text").assertIsEnabled().performClick()
        assertEquals(listOf(1, -1), taken)
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("135%").fetchSemanticsNodes().isNotEmpty() }

        // Once the pointer leaves, it goes after the usual time.
        onNodeWithText("App text size").performMouseInput { exit() }
        waitUntil(timeoutMillis = 30_000) { onAllNodesWithText("135%").fetchSemanticsNodes().isEmpty() }
    }
}
