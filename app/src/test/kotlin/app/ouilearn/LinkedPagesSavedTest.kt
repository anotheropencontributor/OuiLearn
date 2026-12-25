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
import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import app.ouilearn.ui.MOST_LINKED
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The longest row of words opened one from the other, when the phone is turned or Android closes the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class LinkedPagesSavedTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun aLongRowIsSavedWithTheWayOutOfIt() {
        val app = RuntimeEnvironment.getApplication()
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, animations = false) } }
        val lookUp = Intent(app, OuiLearnActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "difficile")
        ActivityScenario.launch<OuiLearnActivity>(lookUp).use { scenario ->
            for (page in 1..MOST_LINKED) {
                click(if (page % 2 == 1) "difficile" else "facile")
                waitFor(if (page % 2 == 1) "choosy, fussy, picky" else "easy, simple")
            }
            scenario.onActivity { activity ->
                val saved = Bundle()
                InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(activity, saved)
                // Android lets an app put about a megabyte aside, and closes it when it asks for more.
                val parcel = Parcel.obtain()
                parcel.writeBundle(saved)
                assertTrue("${parcel.dataSize()} bytes", parcel.dataSize() < 250_000)
                parcel.recycle()
            }
            scenario.recreate()
            waitFor("easy, simple")
            click("Back")
            waitFor("choosy, fussy, picky")
            click("Back to where you started")
            waitFor("Clear search")
        }
    }

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        compose.onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(60_000) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
