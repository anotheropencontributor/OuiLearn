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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.text.VerbTense
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The routine as the third card on Today, on an unfolded phone, where a card is narrow and its rows are high enough for a finger. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-rFR-w1024dp-h768dp-land-xhdpi", application = FreshApp::class)
class RoutineCardTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.FRANCE)
    }

    @Test
    fun aLongStepTakesTwoLinesInARowOfTheUsualHeight() {
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        val long = RoutineItem(RoutineKind.Conjugation, 10, of = VerbTense.Conditionnel.name)
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.settings.update {
                it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false, firstDays = false, startLevel = Level.B2,
                    routine = Routine(items = listOf(long, RoutineItem(RoutineKind.LeOuLa), RoutineItem(RoutineKind.Mistakes))))
            }
        }
        ActivityScenario.launch<OuiLearnActivity>(Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).use {
            val title = hasText("Conjugaison\u00a0: Conditionnel", substring = true)
            compose.waitUntil(60_000) { compose.onAllNodes(title and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            val drawn = mutableListOf<TextLayoutResult>()
            val _ = compose.onAllNodes(title and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).onFirst().fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!(drawn)
            assertEquals(2, drawn.single().lineCount)
            assertFalse(drawn.single().hasVisualOverflow)
            fun height(row: SemanticsMatcher) = compose.onAllNodes(row and hasClickAction()).fetchSemanticsNodes().minOf { it.size.height }
            assertEquals(height(hasText("Le ou la", substring = true)), height(title))
        }
    }
}
