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

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.ouilearn.ui.platform.rememberSystemBack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.StandardTestDispatcher

/**
 * A page opened by a tap right as the slide before it ends slides in as any other. The navigation tidies up
 * after a slide in the moment after its last frame, and used to leave out the slide of a page opened before that.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class TapAsASlideEndsTest {
    private val browse = button("Browse")
    private val situations = hasText("Situations") and hasClickAction()
    private val back = hasContentDescription("Back") and hasClickAction()

    private fun button(name: String) = (hasText(name) or hasContentDescription(name)) and hasClickAction()

    /**
     * Opens Situations from Browse and goes back again, and does [act] a number of frames after one of the two, from
     * before its slide ends until after it: after going back if [returned], or else after opening. Then the page
     * that [act], or the system's Back when it is null, brings or takes away, known by [moving], has to be seen on its way, more than [far] from its place.
     */
    private fun slides(returned: Boolean, moving: SemanticsMatcher, far: Float, act: (DesktopComposeUiTest.() -> () -> Unit)?, undo: SemanticsMatcher?) =
        withDesktopApp(settings = { pastSetup(it).copy(animations = true) }) { app ->
            var systemBack: (() -> Unit)? = null
            val tap = Channel<Pair<Int, () -> Unit>>(Channel.UNLIMITED)
            // What a frame starts waits its turn, as on a phone. By default a test runs it at once.
            runDesktopComposeUiTest(width = 412, height = 915, effectContext = StandardTestDispatcher()) {
                setContent {
                    Screens(app, launch = null, onLaunchHandled = {}) {
                        systemBack = rememberSystemBack()
                        LaunchedEffect(Unit) {
                            for ((frames, act) in tap) {
                                repeat(frames) { withFrameNanos {} }
                                // This runs after the frame, and before what the frame itself has started.
                                act()
                            }
                        }
                    }
                }
                fun there(what: SemanticsMatcher) = onAllNodes(what).fetchSemanticsNodes().isNotEmpty()
                waitUntil(timeoutMillis = 20_000) { there(browse) }
                onAllNodes(browse).onFirst().performClick()
                waitUntil(timeoutMillis = 20_000) { there(situations) }
                mainClock.autoAdvance = false
                fun frames(count: Int, each: () -> Unit = {}) = repeat(count) { mainClock.advanceTimeByFrame(); each() }
                frames(60)
                val still = ArrayList<Int>()
                for (after in FRAMES) {
                    onAllNodes(situations).onFirst().performClick()
                    waitUntil(timeoutMillis = 20_000) { frames(1); there(back) }
                    if (returned) {
                        frames(60)
                        onAllNodes(back).onFirst().performClick()
                    }
                    frames(5)
                    val action = if (act != null) act() else systemBack!!
                    tap.trySend(after - 5 to action)
                    frames(after - 5)
                    val at = HashSet<Float>()
                    frames(60) { onAllNodes(moving).fetchSemanticsNodes().forEach { at += it.positionInRoot.x } }
                    if (at.isEmpty() || at.max() - at.min() <= far) still += after
                    if (undo != null) onAllNodes(undo).onFirst().performClick()
                    frames(60)
                    assertTrue(there(situations), "Browse is open again")
                }
                assertEquals(emptyList(), still, "these many frames after the last page began to slide, there was no slide")
            }
        }

    private fun DesktopComposeUiTest.click(what: SemanticsMatcher): () -> Unit {
        val action = onAllNodes(what).onFirst().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        return { action() }
    }

    @Test
    fun theNextPageSlidesIn() = slides(returned = true, moving = back, far = 100f, act = { click(situations) }, undo = back)

    @Test
    fun aPageSlidesOutByItsButton() = slides(returned = false, moving = back, far = 100f, act = { click(back) }, undo = null)

    @Test
    fun aPageSlidesOutByTheSystemsBack() = slides(returned = false, moving = back, far = 100f, act = null, undo = null)

    @Test
    fun aTabSlidesIn() = slides(returned = true, moving = hasText("Appearance"), far = 5f, act = { click(button("Settings")) }, undo = browse)

    private companion object {
        /** From before the slide back ends until after it. */
        val FRAMES = 24..36
    }
}
