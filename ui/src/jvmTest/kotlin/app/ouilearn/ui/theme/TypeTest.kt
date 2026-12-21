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

import androidx.compose.ui.text.font.FontFamily
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import java.awt.Font as AwtFont

class TypeTest {
    private val root = generateSequence(File("").canonicalFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }
    private val fontDir = File(root, "ui/src/commonMain/composeResources/font")

    private fun font(name: String): AwtFont = AwtFont.createFont(AwtFont.TRUETYPE_FONT, File(fontDir, "$name.ttf"))

    @Test
    fun everyRoleIsOneOfTheFiveStylesInABundledFamily() {
        // Stand-ins for Literata and Inter, so the test runs without loading resources.
        val serif = FontFamily.Serif
        val sans = FontFamily.SansSerif
        val styles = mapOf(
            TypeScale.Display to serif,
            TypeScale.Title to serif,
            TypeScale.Strong to sans,
            TypeScale.Body to sans,
            TypeScale.Small to sans,
        )
        val t = typographyFor(serif, sans)
        val roles = mapOf(
            "displayLarge" to t.displayLarge, "displayMedium" to t.displayMedium, "displaySmall" to t.displaySmall,
            "headlineLarge" to t.headlineLarge, "headlineMedium" to t.headlineMedium, "headlineSmall" to t.headlineSmall,
            "titleLarge" to t.titleLarge, "titleMedium" to t.titleMedium, "titleSmall" to t.titleSmall,
            "bodyLarge" to t.bodyLarge, "bodyMedium" to t.bodyMedium, "bodySmall" to t.bodySmall,
            "labelLarge" to t.labelLarge, "labelMedium" to t.labelMedium, "labelSmall" to t.labelSmall,
        )
        for ((role, style) in roles) {
            val match = styles.entries.firstOrNull { (scale, family) -> style == scale.copy(fontFamily = family) }
            assertTrue(match != null, "$role is not one of the five styles in its family: $style")
        }
    }

    /** The five styles name no font, so a screen that used one directly was set in the system's font. */
    @Test
    fun screensTakeTheirStylesFromTheTheme() {
        val direct = File(root, "ui/src/commonMain/kotlin").walk()
            .filter { it.extension == "kt" && it.name != "Type.kt" && "TypeScale." in it.readText() }
            .map { it.name }.toList()
        assertEquals(emptyList(), direct)
    }

    @Test
    fun eachFontFileIsTheWeightItIsNamedFor() {
        val expected = mapOf(
            "literata_regular" to "Literata Regular",
            "literata_italic" to "Literata Italic",
            "literata_medium" to "Literata Medium",
            "literata_semibold" to "Literata SemiBold",
            "inter_regular" to "Inter Regular",
            "inter_italic" to "Inter Italic",
            "inter_medium" to "Inter Medium",
            "inter_semibold" to "Inter SemiBold",
        )
        assertEquals(expected.keys, fontDir.list()!!.map { it.removeSuffix(".ttf") }.toSet())
        for ((file, name) in expected) assertEquals(name, font(file).getFontName(java.util.Locale.ENGLISH), file)
    }

    @Test
    fun theFontsCoverTheInterfaceAndTheDeck() {
        // Shown in the system's font instead: the vertical ellipsis names the menu button in help text,
        // and ⌘ and ⌃ label shortcuts only on a Mac, whose system font has them.
        val interfaceFallback = setOf('⋮', '⌘', '⌃')
        // Rare signs in a few lessons, and the superscripts in 1re, which Literata lacks.
        val deckFallback = interfaceFallback + setOf('ʳ', 'ᵉ', 'Γ', '⩽')
        val strings = File(root, "ui/src/commonMain/composeResources").walk()
            .filter { it.name == "strings.xml" }.joinToString("") { it.readText() }
        val deck = File(root, "app/src/main/assets/deck").listFiles()!!
            .filter { it.extension == "json" }.joinToString("") { it.readText() }
        fun missing(text: String, file: String, allowed: Set<Char>): List<Char> {
            val f = font(file)
            return text.toSet().filter { it >= ' ' && it !in allowed && !f.canDisplay(it) }.sorted()
        }
        for (file in listOf("literata_regular", "literata_italic", "literata_medium", "literata_semibold")) {
            assertEquals(emptyList(), missing(strings + deck, file, deckFallback), file)
        }
        for (file in listOf("inter_regular", "inter_italic", "inter_medium", "inter_semibold")) {
            assertEquals(emptyList(), missing(strings, file, interfaceFallback), file)
        }
    }

    @Test
    fun frenchPunctuationSpacesHaveGlyphs() {
        // The narrow no-break space before ; ! ? and inside guillemets, and the no-break space.
        for (file in fontDir.list()!!.map { it.removeSuffix(".ttf") }) {
            assertTrue(font(file).canDisplay(' '), "$file has no narrow no-break space")
            assertTrue(font(file).canDisplay(' '), "$file has no no-break space")
        }
    }

    @Test
    fun typographicMarksHaveGlyphs() {
        // What deck text typed with ' and " is shown with.
        for (file in fontDir.list()!!.map { it.removeSuffix(".ttf") }) {
            for (mark in "‘’“”") assertTrue(font(file).canDisplay(mark), "$file has no $mark")
        }
    }
}
