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

package app.ouilearn.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.ouilearn.data.Palette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The yellow of notes and the amber of feminine labels, beside every colour set in light and dark. */
class AccentsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun everySet(check: (String, ColorScheme, Accents) -> Unit) {
        for (palette in Palette.entries) for (dark in listOf(false, true)) {
            val scheme = paletteScheme(palette, dark)
            check("$palette ${if (dark) "dark" else "light"}", scheme, accentsFor(scheme))
        }
    }

    @Test
    fun textOnANoteReadsWellInEverySet() = everySet { name, scheme, accents ->
        for ((ink, color) in listOf("text" to scheme.onSurface, "small text" to scheme.onSurfaceVariant, "answer" to scheme.primary)) {
            assertTrue(contrast(color, accents.note) >= 4.5f, "$name: $ink ${contrast(color, accents.note)}")
        }
        assertTrue(contrast(scheme.onSurface, accents.noteKey) >= 4.5f, "$name: letters ${contrast(scheme.onSurface, accents.noteKey)}")
    }

    @Test
    fun aFeminineLabelReadsWellInEverySet() = everySet { name, _, accents ->
        assertTrue(contrast(accents.onFeminine, accents.feminine) >= 4.5f, "$name: ${contrast(accents.onFeminine, accents.feminine)}")
    }

    @Test
    fun onlyTheWarmSetsTakeTheStrongerYellow() {
        val usual = accentsFor(paletteScheme(Palette.Classic, dark = false)).note
        val stronger = Palette.entries.filter { accentsFor(paletteScheme(it, dark = false)).note != usual }
        assertEquals(listOf(Palette.Maple, Palette.CafeAuLait, Palette.Sunflower), stronger)
        val dark = accentsFor(paletteScheme(Palette.Classic, dark = true)).note
        assertEquals(stronger, Palette.entries.filter { accentsFor(paletteScheme(it, dark = true)).note != dark })
    }
}
