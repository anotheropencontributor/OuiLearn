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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A teacher's message shared to the app right after it was installed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class SharedBeforeSetupTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    private val message = "Avant le voyage\n\n" + RoutineCode.write(Routine(name = "Avant le voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15))))

    private fun shows(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(30_000, condition)

    private fun click(text: String) {
        val button = (hasText(text) or hasContentDescription(text)) and hasClickAction()
        waitFor { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test
    fun aRoutineOpensAfterSetupAlsoWhenTheAppWasClosedMeanwhile() {
        val app = RuntimeEnvironment.getApplication()
        // The settings of a test before this one stay in memory.
        runBlocking { SettingsRepository(app.settingsStore).reset() }
        val share = Intent(app, OuiLearnActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        ActivityScenario.launch<OuiLearnActivity>(share).use { scenario ->
            click("Continue")
            waitFor { shows("How much French do you know?") }
            scenario.recreate()
            waitFor { shows("How much French do you know?") }
            assertFalse(shows("Avant le voyage"))
        }
        ActivityScenario.launch<OuiLearnActivity>(Intent(app, OuiLearnActivity::class.java)).use {
            waitFor { shows("Bienvenue") }
            click("Skip")
            waitFor { shows("Avant le voyage") }
            click("Close")
            waitFor { shows("Your daily plan") }
        }
        ActivityScenario.launch<OuiLearnActivity>(Intent(app, OuiLearnActivity::class.java)).use {
            waitFor { shows("Your daily plan") }
            assertFalse(shows("Avant le voyage"))
        }
    }
}

/** The real app, with jobs that stay in memory. */
class FreshApp : OuiLearnApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }
}
