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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import kotlin.test.Test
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
    @Test
    fun theNextPageSlidesIn() = withDesktopApp(settings = { pastSetup(it).copy(animations = true) }) { app ->
        val tap = Channel<Pair<Int, () -> Unit>>(Channel.UNLIMITED)
        // What a frame starts waits its turn, as on a phone. By default a test runs it at once.
        runDesktopComposeUiTest(width = 412, height = 915, effectContext = StandardTestDispatcher()) {
            setContent {
                Screens(app, launch = null, onLaunchHandled = {}) {
                    LaunchedEffect(Unit) {
                        for ((frames, act) in tap) {
                            repeat(frames) { withFrameNanos {} }
                            // This runs after the frame, and before what the frame itself has started.
                            act()
                        }
                    }
                }
            }
            val browse = (hasText("Browse") or hasContentDescription("Browse")) and hasClickAction()
            val situations = hasText("Situations") and hasClickAction()
            val back = hasContentDescription("Back") and hasClickAction()
            fun there(what: SemanticsMatcher) = onAllNodes(what).fetchSemanticsNodes().isNotEmpty()
            waitUntil(timeoutMillis = 20_000) { there(browse) }
            onAllNodes(browse).onFirst().performClick()
            waitUntil(timeoutMillis = 20_000) { there(situations) }
            mainClock.autoAdvance = false
            fun frames(count: Int, each: () -> Unit = {}) = repeat(count) { mainClock.advanceTimeByFrame(); each() }
            frames(60)
            for (after in FRAMES) {
                onAllNodes(situations).onFirst().performClick()
                waitUntil(timeoutMillis = 20_000) { frames(1); there(back) }
                frames(60)
                onAllNodes(back).onFirst().performClick()
                frames(5)
                val action = onAllNodes(situations).onFirst().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
                tap.trySend(after - 5 to { action() })
                frames(after - 5)
                var furthest = 0f
                frames(60) { onAllNodes(back).fetchSemanticsNodes().forEach { furthest = maxOf(furthest, it.positionInRoot.x) } }
                assertTrue(there(back), "the page opens $after frames after going back")
                assertTrue(furthest > 100f, "the page slides in when opened $after frames after going back")
                onAllNodes(back).onFirst().performClick()
                frames(60)
            }
        }
    }

    private companion object {
        /** From before the slide back ends until after it. */
        val FRAMES = 24..36
    }
}
