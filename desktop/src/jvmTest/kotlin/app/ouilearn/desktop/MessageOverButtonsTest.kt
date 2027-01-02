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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LocalDesktopLanguage
import app.ouilearn.ui.components.LocalPageFoot
import app.ouilearn.ui.components.PageFoot
import app.ouilearn.ui.components.hasFoot
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.routine.ShareRoutineScreen
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** What is said at the foot of a page leaves the page's buttons in reach. */
@OptIn(ExperimentalTestApi::class)
class MessageOverButtonsTest {
    /** A computer with no voice for French, or one that fails. */
    private class Mute(private val why: SpeechEnd = SpeechEnd.NoVoice) : Speaker {
        override val speaking = MutableStateFlow<String?>(null)
        override val unread = MutableSharedFlow<SpeechEnd>(replay = 1)

        override fun say(text: String, settings: Settings) {
            unread.tryEmit(why)
        }

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = why

        override fun stop() = Unit
    }

    @Test
    fun aMissingVoiceIsSaidAboveShowAnswerAndTheRatings() = withDesktopApp { app ->
        val voice = Mute()
        val mute = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(mute, launch = Launch.Study, onLaunchHandled = {}) }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Show answer") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            voice.say("chien", Settings())
            val said = hasText("No French voice on this device", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            val show = hasText("Show answer") and hasClickAction()
            // The ratings say more to a screen reader than they show.
            val good = hasContentDescription("Good", substring = true) and hasClickAction()
            for (button in listOf(show, good)) {
                waitUntil(timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val edge = onNode(button).fetchSemanticsNode().boundsInRoot.top
                val foot = onNode(said).fetchSemanticsNode().boundsInRoot.bottom
                assertTrue(foot <= edge, "the buttons start at $edge and the message ends at $foot")
                if (button === show) onNode(show).performClick()
            }
        }
    }

    /** Once, or a voice that never works would say so with every card. */
    @Test
    fun aVoiceThatFailsIsSaidOnce() = withDesktopApp { app ->
        val voice = Mute(SpeechEnd.Failed)
        val mute = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(mute, launch = Launch.Study, onLaunchHandled = {}) }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Show answer") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            val said = hasText("The French voice on this device didn’t work")
            voice.say("chien", Settings())
            waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            waitUntil(timeoutMillis = 60_000) { onAllNodes(said).fetchSemanticsNodes().isEmpty() }
            voice.say("chat", Settings())
            mainClock.advanceTimeBy(2_000)
            waitForIdle()
            onNode(said).assertDoesNotExist()
        }
    }

    @Test
    fun itIsSaidAboveTheAnswersToAnEasierWord() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.B1) }) { app ->
        val voice = Mute()
        val mute = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(mute, launch = null, onLaunchHandled = {}) }
            for (name in listOf("Settings", "What you study", "Easier words")) {
                val way = (hasText(name) or hasContentDescription(name)) and hasClickAction()
                waitUntil(name, 30_000) { onAllNodes(way).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(way).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            }
            val learn = hasText("Learn it", substring = true) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(learn).fetchSemanticsNodes().isNotEmpty() }
            voice.say("chien", Settings())
            val said = hasText("No French voice on this device", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            val edge = onNode(learn).fetchSemanticsNode().boundsInRoot.top
            val foot = onNode(said).fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(foot <= edge, "the answers start at $edge and the message ends at $foot")
        }
    }

    /** On a phone the button that adds the cards of a list stands under what scrolls, and so does the one to check the list. */
    @Test
    fun itIsSaidAboveTheButtonsOfAList() = withDesktopApp { app ->
        val voice = Mute()
        val mute = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(mute, launch = Launch.Keep("un gribouillon = a scribbler\nune bricolette = a trinket\nun fouillis = a jumble"), onLaunchHandled = {}) }
            fun button(name: String) = hasText(name, substring = true) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(button("Make cards")).fetchSemanticsNodes().isNotEmpty() }
            onNode(button("Make cards")).performClick()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(button("Add ")).fetchSemanticsNodes().isNotEmpty() }
            voice.say("chien", Settings())
            val said = hasText("No French voice on this device", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            for (name in listOf("Add ", "Check the list")) {
                waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button(name)).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val edge = onNode(button(name)).fetchSemanticsNode().boundsInRoot.top
                val foot = onNode(said).fetchSemanticsNode().boundsInRoot.bottom
                assertTrue(foot <= edge, "$name starts at $edge and the message ends at $foot")
                if (name == "Add ") onNode(hasContentDescription("Back") and hasClickAction()).performClick()
            }
        }
    }

    /** The first page of a trainer can add it to Today, and says so while the page behind **Change** is already open. */
    @Test
    fun itIsSaidAboveTheButtonThatStartsATrainer() = withDesktopApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(app.container, launch = null, onLaunchHandled = {}) }
            for (name in listOf("Learn", "Practice", "Small words", "Add to Today", "Change")) {
                val way = (hasText(name) or hasContentDescription(name)) and hasClickAction()
                waitUntil(name, 30_000) { onAllNodes(way).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(way).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            }
            val start = hasText("Start practi", substring = true) and hasClickAction()
            val said = hasText("Added to Today")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(start).fetchSemanticsNodes().isNotEmpty() && onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            val edge = onNode(start).fetchSemanticsNode().boundsInRoot.top
            val foot = onNode(said).fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(foot <= edge, "the button starts at $edge and the message ends at $foot")
        }
    }

    @Test
    fun itIsSaidAboveTheButtonOfTheFirstWord() = withDesktopApp({ it.copy(animations = false) }) { app ->
        val voice = Mute()
        val mute = object : AppServices by app.container {
            override val speaker = voice
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { AppScreens(mute, launch = null, onLaunchHandled = {}) }
            for (name in listOf("Continue", "Try a first card", "Show answer")) {
                val button = hasText(name) and hasClickAction()
                waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
                if (name != "Show answer") onNode(button).performClick()
            }
            voice.say("oui", Settings())
            val said = hasText("No French voice on this device", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            val edge = onNode(hasText("Show answer") and hasClickAction()).fetchSemanticsNode().boundsInRoot.top
            val foot = onNode(said).fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(foot <= edge, "the button starts at $edge and the message ends at $foot")
        }
    }

    /** In two columns the button stands in the middle of a tall window, with room for the message under it, and at the foot of a low one. */
    @Test
    fun itIsClearOfTheButtonOfSetupsLastPage() {
        for (height in listOf(412, 900)) withDesktopApp({ it.copy(animations = false) }) { app ->
            val voice = Mute()
            val mute = object : AppServices by app.container {
                override val speaker = voice
            }
            runDesktopComposeUiTest(width = 915, height = height) {
                setContent { AppScreens(mute, launch = null, onLaunchHandled = {}) }
                for (name in listOf("Continue", "Try a first card", "Show answer", "Good")) {
                    val button = (hasText(name) or hasContentDescription(name, substring = true)) and hasClickAction()
                    waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
                    onNode(button).performClick()
                }
                val go = hasText("Go to Today") and hasClickAction()
                waitUntil(timeoutMillis = 30_000) { onAllNodes(go).fetchSemanticsNodes().isNotEmpty() }
                voice.say("oui", Settings())
                val said = hasText("No French voice on this device", substring = true)
                waitUntil(timeoutMillis = 30_000) { onAllNodes(said).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val button = onNode(go).fetchSemanticsNode().boundsInRoot
                val message = onNode(said).fetchSemanticsNode().boundsInRoot
                assertTrue(if (height == 412) message.bottom <= button.top else message.top >= button.bottom, "in $height the button is at $button and the message at $message")
            }
        }
    }

    /** On a phone the page says how much its button takes, which is where a message comes in above it. */
    @Test
    fun theButtonUnderAMessageToShareCountsAsTheFoot() = withDesktopApp({ pastSetup(it).copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 10)))) }) { app ->
        val foot = PageFoot()
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalDesktopLanguage provides app.languages, LocalPageFoot provides foot) {
                    OuiLearnTheme(app.container.settingsState.value!!) { Box(Modifier.fillMaxSize().hasFoot(foot)) { ShareRoutineScreen(beside = null, onBack = {}) } }
                }
            }
            val copy = hasText("Copy the message") and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(copy).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            val button = onNode(copy).fetchSemanticsNode().boundsInRoot
            assertTrue(foot.height >= 915 - button.top, "the foot takes ${foot.height} and the button is at $button")
        }
    }
}
