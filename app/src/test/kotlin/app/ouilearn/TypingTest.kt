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

package app.ouilearn

import android.app.Activity
import android.content.Intent
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import app.ouilearn.data.AnswerMode
import app.ouilearn.ui.Launch
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Typing an answer on a small phone, whose keyboard takes nearly half of it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = FreshApp::class)
class TypingTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h640dp-xhdpi")
    fun theKeyboardLeavesTheAnswerAndCheckInSight() = study { activity ->
        val info = EditorInfo()
        assertTrue(focused(activity).onCreateInputConnection(info) != null)
        assertTrue("words are offered", info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        keyboard(activity, 260)
        val bottom = (640 - 260) * 2f
        for (part in listOf(field, hasText("Check") and hasClickAction(), hasText("Show answer") and hasClickAction())) {
            val at = compose.onAllNodes(part).onFirst().fetchSemanticsNode().let { Rect(it.positionInRoot.x, it.positionInRoot.y, it.positionInRoot.x + it.size.width, it.positionInRoot.y + it.size.height) }
            assertTrue("$at of $bottom", at.top >= 0f && at.bottom <= bottom)
        }
    }

    /** What is left of a phone on its side holds the word and the field, but not the buttons too. */
    @Test
    @Config(qualifiers = "en-rGB-w823dp-h411dp-land-xhdpi")
    fun aPhoneOnItsSideShowsTheWordAndTheField() = study { activity ->
        keyboard(activity, 190)
        val bottom = (411 - 190) * 2f
        val tags = compose.onAllNodes(hasText("nom · noun")).onFirst().fetchSemanticsNode()
        val typed = compose.onNode(field).fetchSemanticsNode()
        // The word stands just over its tags, and is taller than they are.
        assertTrue("the tags are at ${tags.positionInRoot}", tags.positionInRoot.y - 40 * 2f >= 64 * 2f)
        assertTrue("the field ends at ${typed.positionInRoot.y + typed.size.height} of $bottom", typed.positionInRoot.y + typed.size.height <= bottom)
    }

    private val field = hasSetTextAction()

    private fun study(test: (Activity) -> Unit) {
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.study.prioritise("lx-chien-noun")
            app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false, answerMode = AnswerMode.Type) }
        }
        ActivityScenario.launch<OuiLearnActivity>(Intent(Launch.ACTION_STUDY).setClass(app, OuiLearnActivity::class.java)).use { scenario ->
            compose.waitUntil(60_000) { compose.onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            lateinit var activity: Activity
            scenario.onActivity { activity = it }
            test(activity)
        }
    }

    private fun focused(activity: Activity): View = checkNotNull(activity.window.decorView.findFocus())

    private fun keyboard(activity: Activity, high: Int) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, high * 2))
            .setVisible(WindowInsetsCompat.Type.ime(), true)
            .build()
        ViewCompat.dispatchApplyWindowInsets(activity.window.decorView, insets)
        compose.waitForIdle()
    }
}
