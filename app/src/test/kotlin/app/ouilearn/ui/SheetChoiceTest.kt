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

package app.ouilearn.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performSemanticsAction
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.theme.OuiLearnTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A choice made in a sheet on a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h867dp-xhdpi", application = Application::class)
class SheetChoiceTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun theSheetSlidesAwayAndTheChoiceIsMadeOnce() {
        var picked by mutableStateOf<FamilyChoice?>(null)
        var times = 0
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            OuiLearnTheme(Settings(animations = true)) {
                FamilyChip(picked, listOf(PhraseFamily.Animals, PhraseFamily.Body), counts = null, help = "") { picked = it; times++ }
            }
        }
        compose.onNode(hasContentDescription("Family: All families")).performSemanticsAction(SemanticsActions.OnClick)
        val animals = hasText("Animals") and hasClickAction()
        compose.waitUntil(timeoutMillis = 30_000) { compose.onAllNodes(animals).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        val body = hasText("The body") and hasClickAction()
        compose.mainClock.autoAdvance = false
        compose.onNode(animals).performSemanticsAction(SemanticsActions.OnClick)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(FamilyChoice(PhraseFamily.Animals), picked)
        assertTrue("it is on its way down", compose.onAllNodes(body).fetchSemanticsNodes().isNotEmpty())
        compose.onNode(body).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(body).fetchSemanticsNodes().isEmpty())
        assertEquals(1, times)
    }
}
