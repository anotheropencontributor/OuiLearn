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

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A page is composed when it opens, and not once more as its slide starts or ends: that would hold up the slide. */
@OptIn(ExperimentalTestApi::class, InternalComposeTracingApi::class)
class PageLeftAloneTest {
    private class Pages : CompositionTracer {
        var composed = 0
        override fun isTraceInProgress() = true
        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            if (info.startsWith("app.ouilearn.ui.RoutePage ")) composed++
        }
        override fun traceEventEnd() = Unit
    }

    @Test
    fun onlyThePageThatOpensIsComposed() = withDesktopApp(settings = { pastSetup(it).copy(animations = true) }) { app ->
        val pages = Pages()
        Composer.setTracer(pages)
        try {
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                fun after(name: String, there: String): Int {
                    val button = (hasText(name) or hasContentDescription(name)) and hasClickAction()
                    waitUntil(timeoutMillis = 20_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
                    waitForIdle()
                    pages.composed = 0
                    onAllNodes(button).onFirst().performClick()
                    waitUntil(timeoutMillis = 20_000) { onAllNodes(hasText(there) or hasContentDescription(there)).fetchSemanticsNodes().isNotEmpty() }
                    waitForIdle()
                    return pages.composed
                }
                after("Browse", SEARCH)
                assertEquals(1, after("Situations", "Back"), "in")
                assertEquals(1, after("Back", SEARCH), "back")
                assertEquals(1, after("Settings", "Appearance"), "to another tab")
            }
        } finally {
            Composer.setTracer(null)
        }
    }

    private companion object {
        /** What the search field in Browse says while it is empty. */
        const val SEARCH = "Search words, lessons, and texts"
    }
}
