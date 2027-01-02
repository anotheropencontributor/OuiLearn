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

import androidx.compose.ui.test.ExperimentalTestApi
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.triage.PickWordsScreen
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What a page still has after the system closed the app behind another one. */
@OptIn(ExperimentalTestApi::class)
class ClosedAppTest : RoundTests() {
    /** Those left out of a level would have been marked as known with it. */
    @Test
    fun theWordsThatAreTickedStayTicked() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        play({ PickWordsScreen({}, known = "A2") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it.endsWith(" selected") } }
            press("Clear all")
            waitForIdle()
            assertTrue(texts().none { it.endsWith(" selected") })
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("Select all") }
            waitForIdle()
            assertTrue(texts().none { it.endsWith(" selected") }, "${texts().take(12)}")
        }
    }
}
