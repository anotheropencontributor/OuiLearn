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

import android.content.Intent
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.window.layout.FoldingFeature
import androidx.window.layout.FoldingFeature.Orientation
import androidx.window.layout.FoldingFeature.State
import androidx.window.testing.layout.FoldingFeature
import androidx.window.testing.layout.TestWindowLayoutInfo
import androidx.window.testing.layout.WindowLayoutInfoPublisherRule
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import app.ouilearn.ui.components.Fold
import app.ouilearn.ui.components.HALF_OPEN_MS
import app.ouilearn.ui.components.Hinge
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The hinge as the window reports it, and how long it takes until the pages follow. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class PhoneHingeTest {
    @get:Rule(order = 0)
    val window = WindowLayoutInfoPublisherRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun aQuestionSplitsAtTheFoldAndGoesBackOnceThePhoneIsFlat() {
        val app = RuntimeEnvironment.getApplication()
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, firstDays = false, animations = false) } }
        ActivityScenario.launch<OuiLearnActivity>(Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).use { scenario ->
            fun put(state: State, way: Orientation = Orientation.HORIZONTAL) = scenario.onActivity {
                val whole = Rect(0, 0, it.window.decorView.width, it.window.decorView.height)
                window.overrideWindowLayoutInfo(TestWindowLayoutInfo(listOf(FoldingFeature(whole, state = state, orientation = way))))
            }
            val answer = hasText("Masculine") and hasClickAction()
            fun top() = compose.onAllNodes(answer).onFirst().fetchSemanticsNode().boundsInRoot.top
            click("Le or la?")
            click("Start")
            compose.waitUntil(60_000) { compose.onAllNodes(answer).fetchSemanticsNodes().isNotEmpty() }
            val flat = top()
            put(State.FLAT)
            compose.waitForIdle()
            assertEquals(flat, top())
            put(State.HALF_OPENED)
            compose.waitUntil(10_000) { top() != flat }
            val middle = 915f * 2 / 2
            assertTrue("the answers are at ${top()}", top() > middle)
            put(State.FLAT)
            compose.waitUntil(10_000) { top() == flat }
        }
    }

    /** Android 12L closes an app that listens for the fold when the phone is shut. */
    @Test
    @Config(sdk = [32])
    fun android12LIsNotAskedForTheFold() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        window.overrideWindowLayoutInfo(TestWindowLayoutInfo(listOf(FoldingFeature(Rect(0, 0, 800, 800), state = State.HALF_OPENED))))
        assertEquals(Hinge(folds = false), runBlocking { withTimeout(10_000) { hinge(activity).first() } })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aPhoneOnlyBeingOpenedDoesNotSplitItsPages() = runTest {
        val flat = Hinge(folds = true)
        val half = Hinge(folds = true, fold = Fold(across = true, at = 450.dp))
        val phone = MutableStateFlow(flat)
        val seen = ArrayList<Hinge>()
        backgroundScope.launch { phone.steady().collect { seen += it } }
        runCurrent()
        phone.value = half
        advanceTimeBy(HALF_OPEN_MS - 1)
        phone.value = flat
        advanceTimeBy(HALF_OPEN_MS * 2)
        assertEquals("passing through", listOf(flat), seen.distinct())
        phone.value = half
        advanceTimeBy(HALF_OPEN_MS + 1)
        assertEquals("standing", half, seen.last())
        phone.value = flat
        runCurrent()
        assertEquals("flat again", flat, seen.last())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun anAppOpenedOnAStandingPhoneSplitsAtOnce() = runTest {
        val half = Hinge(folds = true, fold = Fold(across = false, at = 426.dp))
        val seen = ArrayList<Hinge>()
        backgroundScope.launch { MutableStateFlow(half).steady().collect { seen += it } }
        runCurrent()
        assertEquals(listOf(half), seen)
    }

    private fun click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(60_000) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
