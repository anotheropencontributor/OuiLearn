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

package app.ouilearn.ui.wordlist

import app.ouilearn.data.Settings
import kotlin.test.Test
import kotlin.test.assertEquals

/** How long the page says a list takes. */
class WordListDaysTest {
    private val fifteen = Settings(newPerDay = 15)

    @Test
    fun theDaysAreThoseTheQueueTakes() {
        assertEquals(1, WordListViewModel.daysFor(15, fifteen))
        // As measured with the real queue, both directions on: the other direction of yesterday's words comes in between.
        assertEquals(2, WordListViewModel.daysFor(20, fifteen))
        assertEquals(13, WordListViewModel.daysFor(100, fifteen))
    }

    @Test
    fun withoutNewWordsThereIsNothingToSay() = assertEquals(null, WordListViewModel.daysFor(20, Settings(newPerDay = 0)))
}
