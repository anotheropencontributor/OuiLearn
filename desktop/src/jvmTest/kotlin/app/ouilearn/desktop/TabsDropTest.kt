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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.LocalTabBarDrop
import app.ouilearn.ui.components.LocalTabScrollRoom
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.TabScrollRoom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * A tab's page on a phone, as far as the floating tabs are concerned: the scroll arrow above them
 * goes down with them as they slide away, and the page tells them how much of it is left.
 */
@OptIn(ExperimentalTestApi::class)
class TabsDropTest {

    @Test
    fun theScrollArrowFollowsTheTabsAndThePageSaysWhatIsLeft() = runDesktopComposeUiTest(width = 360, height = 640) {
        var drop by mutableFloatStateOf(0f)
        val room = TabScrollRoom()
        lateinit var scroll: ScrollState
        setContent {
            CompositionLocalProvider(LocalTabBarDrop provides { drop }, LocalTabScrollRoom provides room) {
                scroll = rememberScrollState()
                ScrollCueBox(scroll, Color.White, Modifier.fillMaxSize(), showArrow = true, bottomInset = 100.dp) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        repeat(40) { Text("Line $it", Modifier.height(48.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        val arrow = onNodeWithContentDescription("Scroll down")
        val top = arrow.getBoundsInRoot().top
        drop = 60f
        waitForIdle()
        assertEquals(top + 60.dp, arrow.getBoundsInRoot().top)
        drop = 0f
        waitForIdle()
        assertEquals(top, arrow.getBoundsInRoot().top)

        assertEquals((scroll.maxValue - scroll.value).toFloat(), room.left())
        runBlocking { scroll.scrollTo(scroll.maxValue) }
        waitForIdle()
        assertEquals(0f, room.left())
    }

    @Test
    fun aBoxThatDoesntClearTheTabsSaysNothing() = runDesktopComposeUiTest(width = 360, height = 640) {
        val room = TabScrollRoom()
        setContent {
            CompositionLocalProvider(LocalTabScrollRoom provides room) {
                val scroll = rememberScrollState()
                ScrollCueBox(scroll, Color.White, Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        repeat(40) { Text("Line $it", Modifier.height(48.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(null, room.left())
    }
}
