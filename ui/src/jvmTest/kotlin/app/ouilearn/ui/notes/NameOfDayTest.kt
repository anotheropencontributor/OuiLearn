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

package app.ouilearn.ui.notes

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which notes still have the name they were made with, so that an empty one can go. */
class NameOfDayTest {
    @Test
    fun onlyTheDayAndItsNumberAreNoNameOfTheLearners() {
        val day = "Tuesday 22 December"
        assertTrue(isNameOfDay(day, day))
        assertTrue(isNameOfDay("$day (2)", day))
        assertFalse(isNameOfDay("$day: ask Marie", day))
        assertFalse(isNameOfDay("$day (Marie)", day))
        assertFalse(isNameOfDay("Marie", day))
    }
}
