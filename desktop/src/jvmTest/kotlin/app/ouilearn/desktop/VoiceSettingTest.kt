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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** The choice of a voice comes once the computer has said that it has one, which can take a moment. */
@OptIn(ExperimentalTestApi::class)
class VoiceSettingTest {
    private class SlowVoice : Speaker {
        val offers = CompletableDeferred<Boolean>()
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.Finished

        override fun stop() = Unit

        override suspend fun offersComputerVoice() = offers.await()
    }

    @Test
    fun aSearchFindsItAlsoWhenItComesLate() = withDesktopApp { app ->
        val voice = SlowVoice()
        val slow = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(slow, launch = null, onLaunchHandled = {}) }
            val settings = (hasText("Settings") or hasContentDescription("Settings")) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(settings).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(settings).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasSetTextAction()).performTextInput("Siwis")
            val none = hasText("No setting matches", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(none).fetchSemanticsNodes().isNotEmpty() }
            voice.offers.complete(true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Voice") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            onNode(none).assertDoesNotExist()
        }
    }
}
