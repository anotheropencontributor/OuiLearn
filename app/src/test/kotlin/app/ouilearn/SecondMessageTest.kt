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
import androidx.test.platform.app.InstrumentationRegistry
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Two teachers' messages shared to the app one after the other, with a word looked up in between. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class SecondMessageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    private val app get() = RuntimeEnvironment.getApplication()
    private val first = RoutineCode.write(Routine(name = "Monday class", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15))))
    private val second = RoutineCode.write(Routine(name = "Evening class", items = listOf(RoutineItem(RoutineKind.Mistakes, 1))))

    private fun shared(text: String) = Intent(app, OuiLearnActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    private fun ActivityScenario<OuiLearnActivity>.receives(text: String) =
        onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, shared(text)) }

    private fun shows(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(30_000, condition)

    private fun click(text: String) {
        val button = (hasText(text) or hasContentDescription(text)) and hasClickAction()
        waitFor { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test
    fun theFirstRoutineIsStillThereUnderTheSecond() {
        val settings = SettingsRepository(app.settingsStore)
        runBlocking {
            settings.reset()
            settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true) }
        }
        ActivityScenario.launch<OuiLearnActivity>(shared(first)).use { scenario ->
            waitFor { shows("Monday class") }
            scenario.receives("maison")
            waitFor { !shows("Monday class") && shows("maison") }
            scenario.receives(second)
            waitFor { shows("Evening class") && !shows("maison") }
            click("Close")
            waitFor { shows("maison") && !shows("Evening class") }
            click("Back")
            waitFor { shows("Monday class") }
            click("Use this routine")
            waitFor { runBlocking { settings.current() }.routine.name == "Monday class" }
            assertEquals(listOf(RoutineKind.LeOuLa), runBlocking { settings.current() }.routine.items.map { it.kind })
        }
    }
}
