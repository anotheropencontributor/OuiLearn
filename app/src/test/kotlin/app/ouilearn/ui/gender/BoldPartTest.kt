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

package app.ouilearn.ui.gender

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class BoldPartTest {
    private val text = "tour changes meaning with its gender. Le tour: turn, trip. La tour: tower."

    private fun bold(lead: String, meaning: String): String {
        val annotated = boldPart(text, lead, meaning)
        return annotated.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }
            .joinToString { annotated.text.substring(it.start, it.end) }
    }

    @Test
    fun theRightGendersMeaningIsBold() {
        assertEquals("Le tour: turn, trip.", bold("Le tour", "turn, trip"))
        assertEquals("La tour: tower.", bold("La tour", "tower"))
    }

    @Test
    fun nothingIsBoldWhenThePartIsMissing() {
        assertEquals("", bold("La tour", "castle"))
    }
}
