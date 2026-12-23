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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.Launch
import kotlin.test.Test

/** Two words for one thing have a card each, and the page of one opens the other. */
@OptIn(ExperimentalTestApi::class)
class RegionalWordsTest {
    @Test
    fun aWordsPageOpensTheOtherRegionsWord() = withApp(Region.France) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("fin de semaine"), onLaunchHandled = {}) }
            // Both have the same meaning in the list, so each says where it is used.
            waitFor("France")
            waitFor("Québec")
            click("fin de semaine")
            // The card is the word it teaches, also where the learner's own word is another.
            waitFor("une fin de semaine")
            click("week-end")
            waitFor("un week-end")
            waitFor("Qu’est-ce que tu fais ce week-end")
            click("Back")
            waitFor("une fin de semaine")
        }
    }

    @Test
    fun aWordsPageNamesTheRegionalWordsThatPointToIt() = withApp(Region.Quebec) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("voiture"), onLaunchHandled = {}) }
            click("voiture")
            waitFor("une voiture")
            click("char")
            waitFor("un char")
        }
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(region: Region, test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false, region = region) }, test = test)
}
