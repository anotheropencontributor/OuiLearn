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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The bar about culture in Reading, its page, and what the page adds to Today and to the routine. */
@OptIn(ExperimentalTestApi::class)
class CultureTest {
    private fun settings(app: DesktopApp) = runBlocking { app.container.settings.current() }

    @Test
    fun theBarStaysAsItWasLeft() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Reading")
            waitFor(BAR)
            assertTrue(!shows("See all"))
            click(BAR, substring = true)
            waitFor("See all")
            waitUntil(timeoutMillis = 30_000) { settings(app).cultureOpen }
            click("Lessons")
            click("Reading")
            waitFor("See all")
            click("See all")
            waitFor("How people live")
        }
    }

    @Test
    fun itsPageAddsATileAndAStepThatCanBeUndone() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val before = settings(app)
            assertTrue(before.todayTiles.isEmpty() && before.routine.items.none { it.kind == RoutineKind.Culture })
            click("Learn")
            click("Reading")
            click(BAR, substring = true)
            click("See all")
            click("Add to Today")
            waitUntil(timeoutMillis = 30_000) { settings(app).todayTiles.isNotEmpty() }
            // The tiles that were there stay, and the new one comes after them.
            val shown = TodayTiles.forLevel(before.startLevel, TodayTiles.ON_A_PHONE, notes = true)
            assertEquals((shown + TodayTile.Culture).map { it.name }, settings(app).todayTiles)
            waitUntil(timeoutMillis = 30_000) { !shows("Add to Today") }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { settings(app).todayTiles.isEmpty() }
            click("Add to your routine")
            waitUntil(timeoutMillis = 30_000) { settings(app).routine.items.any { it.kind == RoutineKind.Culture } }
            assertEquals(before.routine.items, settings(app).routine.items.dropLast(1))
            waitUntil(timeoutMillis = 30_000) { !shows("Add to your routine") }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { settings(app).routine == before.routine }
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, test = test)

    private companion object {
        const val BAR = "and a joke"
    }
}
