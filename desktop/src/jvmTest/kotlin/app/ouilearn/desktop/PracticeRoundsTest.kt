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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** Le or la played on its screen, as a learner presses the buttons. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class PracticeRoundsTest {
    private val before = Locale.getDefault()
    private val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        Locale.setDefault(Locale.UK)
        container.start()
        runBlocking {
            withTimeout(180_000) { container.deckReady.first { it } }
            container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, soundEffects = false) }
        }
    }

    @AfterTest
    fun tearDown() {
        container.close()
        Locale.setDefault(before)
        Dispatchers.resetMain()
    }

    private fun play(page: @Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 400, height = 1000) {
        val settings = runBlocking { container.settings.current() }
        setContent {
            CompositionLocalProvider(LocalAppServices provides container) {
                OuiLearnTheme(settings) {
                    page()
                }
            }
        }
        test()
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.press(text: String) = onAllNodes(hasText(text) and hasClickAction()).onFirst().performClick()

    private fun everyQuestionTakesItsAnswer(endings: Boolean) = play({ GenderDrillScreen(onBack = {}, infinite = false, endingsMode = endings) }) {
        waitUntil(timeoutMillis = 60_000) { shows("Masculine") }
        for (question in 1..5) {
            press("Masculine")
            waitForIdle()
            assertTrue(shows("Right") || shows("Not quite"), "question $question")
            press("Next")
            waitForIdle()
        }
    }

    @Test
    fun everyNounTakesItsAnswer() = everyQuestionTakesItsAnswer(endings = false)

    @Test
    fun everyEndingTakesItsAnswer() = everyQuestionTakesItsAnswer(endings = true)
}
