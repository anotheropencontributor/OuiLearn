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

package app.ouilearn.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class FlowColumnsTest {
    private fun starts(vararg heights: Int, columns: Int, kept: Set<Int> = emptySet()) =
        columnStarts(heights.toList(), heights.indices.map { it in kept }, columns, spacing = 0)

    @Test
    fun columnsEndAboutLevel() {
        assertEquals(listOf(0, 3), starts(10, 10, 10, 10, 10, 10, columns = 2))
        assertEquals(listOf(0, 1), starts(50, 10, 10, 10, 10, columns = 2))
        assertEquals(listOf(0, 2, 4), starts(10, 10, 10, 10, 10, 10, columns = 3))
    }

    @Test
    fun aHeadingStaysWithWhatComesAfterIt() {
        assertEquals(listOf(0, 2), starts(20, 20, 20, 20, columns = 2))
        assertEquals(listOf(0, 3), starts(20, 20, 20, 20, columns = 2, kept = setOf(1)))
    }

    @Test
    fun oneColumnHoldsEverything() {
        assertEquals(listOf(0), starts(10, 20, 30, columns = 1))
        assertEquals(emptyList(), starts(columns = 3))
    }

    @Test
    fun fewPartsLeaveColumnsEmpty() {
        assertEquals(listOf(0, 1), starts(10, 10, columns = 3))
    }
}
