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

package app.ouilearn.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

/** Settings draws its list once it knows whether the card about rating comes with it. */
@OptIn(ExperimentalCoroutinesApi::class)
class RateCardWaitTest {
    private fun answers(vararg answers: Pair<Long, Boolean>): Flow<Boolean> = flow {
        for ((wait, answer) in answers) {
            delay(wait)
            emit(answer)
        }
    }

    @Test
    fun anAnswerInTimeStaysUntilTheCardIsClosed() = runTest {
        assertEquals(listOf(true, true, false), answers(20L to true, 5_000L to false).inTime().toList())
    }

    @Test
    fun aLateYesDoesNotMoveTheList() = runTest {
        assertEquals(listOf(false, false), answers(OFFER_WAIT_MILLIS + 1 to true).inTime().toList())
    }

    @Test
    fun aYesAfterANoDoesNotEither() = runTest {
        assertEquals(setOf(false), answers(20L to false, 20L to true).inTime().toList().toSet())
    }

    @Test
    fun theListIsNeverKeptWaiting() = runTest {
        val shown = mutableListOf<Pair<Long, Boolean>>()
        answers(60_000L to true).inTime().collect { shown += currentTime to it }
        assertEquals(OFFER_WAIT_MILLIS to false, shown.first())
    }
}
