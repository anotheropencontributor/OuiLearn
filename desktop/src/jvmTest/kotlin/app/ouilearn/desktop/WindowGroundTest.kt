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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import javax.swing.JMenuBar
import javax.swing.JPanel
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class WindowGroundTest {
    @Test
    fun allOfTheWindowButItsMenusGetsTheColourOfThePages() {
        val inner = JPanel()
        val menus = JMenuBar()
        val window = JPanel().apply {
            add(JPanel().apply { add(inner) })
            add(menus)
        }
        val ground = Color(0xFF101418)
        window.colourAs(ground, opening = true)
        assertEquals(ground.toArgb(), window.background.rgb)
        assertEquals(ground.toArgb(), inner.background.rgb)
        assertNotEquals(ground.toArgb(), menus.background.rgb)
    }

    /** The app starts all the same without the library, or with one that can't be loaded. */
    @Test
    fun aMissingOrBrokenScreenRateLibraryIsLeftOut() {
        val folder = createTempDirectory("rate").toFile()
        ScreenRate.load(null)
        ScreenRate.load(folder.path)
        File(folder, "libXrandr.so").writeText("no library")
        ScreenRate.load(folder.path)
        folder.deleteRecursively()
    }
}
