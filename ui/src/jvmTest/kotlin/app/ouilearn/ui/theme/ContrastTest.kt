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
import app.ouilearn.data.Settings
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.study.againContainer
import kotlin.test.Test
import kotlin.test.assertEquals

/** Text and edges in every colour set: in light, dark, and pure black, with and without Higher contrast. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun everyScheme(tooLow: (ColorScheme) -> List<String>) {
        val problems = buildList {
            for (palette in Palette.entries) for (mode in listOf("light", "dark", "black")) for (high in listOf(false, true)) {
                val settings = Settings(palette = palette, theme = if (mode == "light") ThemeMode.Light else ThemeMode.Dark, pureBlack = mode == "black", highContrast = high, dynamicColor = false)
                val name = "$palette $mode${if (high) ", higher contrast" else ""}"
                addAll(tooLow(colorScheme(settings, dark = mode != "light", dynamic = null)).map { "$name: $it" })
            }
        }
        assertEquals(emptyList(), problems)
    }

    /** The pairs whose contrast is under [least]. */
    private fun under(least: Float, vararg pairs: Triple<String, Color, Color>): List<String> =
        pairs.filter { (_, ink, ground) -> contrast(ink, ground) < least }.map { (name, ink, ground) -> "$name ${contrast(ink, ground)}" }

    @Test
    fun textReadsWellInEverySet() = everyScheme { s ->
        val grounds = listOf("page" to s.background, "panel" to s.surfaceContainerLow, "folder" to s.surfaceContainer, "dialog" to s.surfaceContainerHigh)
        under(
            4.5f,
            *grounds.flatMap { (where, ground) ->
                listOf(Triple("text on a $where", s.onSurface, ground), Triple("quiet text on a $where", s.onSurfaceVariant, ground), Triple("link on a $where", s.primary, ground))
            }.toTypedArray(),
            Triple("quiet text on a tag", s.onSurfaceVariant, s.surfaceContainerHighest),
            Triple("main button", s.onPrimary, s.primary),
            Triple("blue panel", s.onPrimaryContainer, s.primaryContainer),
            Triple("pale button", s.onSecondaryContainer, s.secondaryContainer),
            Triple("error", s.error, s.background),
            Triple("error in a panel", s.error, s.surfaceContainerLow),
            Triple("red button", s.onErrorContainer, s.errorContainer),
            Triple("Again", s.onErrorContainer, s.againContainer),
        )
    }

    /** What marks a choice or a field, for WCAG's 3 to 1. The lines between rows only decorate. */
    @Test
    fun edgesOfControlsShowInEverySet() = everyScheme { s ->
        under(
            3f,
            Triple("edge of a field", s.outline, s.background),
            Triple("edge of a choice", s.primary, s.background),
            Triple("edge of a choice on its fill", s.primary, s.secondaryContainer),
            Triple("circle of a day", s.primary, s.surfaceContainerLow),
            Triple("ring of a day with some study", s.outline, s.surfaceContainerLow),
        )
    }
}
