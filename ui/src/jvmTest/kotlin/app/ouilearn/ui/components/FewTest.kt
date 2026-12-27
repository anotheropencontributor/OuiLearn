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

class FewTest {
    @Test
    fun aButtonForTheRestHidesAtLeastThreeRows() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 3, 3, 3), (0..8).map { shownAtFirst(it, 3) })
        // Finished levels: one or two in sight, and three or more behind the button.
        assertEquals(listOf(0, 1, 2, 0, 0), (0..4).map { shownAtFirst(it, 0) })
    }
}
