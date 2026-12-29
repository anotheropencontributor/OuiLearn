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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.Settings
import app.ouilearn.ui.about.AboutScreen
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** About names the package that the launcher does, and none for a copy that no package brought. */
@OptIn(ExperimentalTestApi::class)
class AboutPackageTest {
    private fun shown(mark: String?): Int {
        val before = System.getProperty(PROPERTY)
        if (mark == null) System.clearProperty(PROPERTY) else System.setProperty(PROPERTY, mark)
        var found = 0
        try {
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { OuiLearnTheme(Settings()) { AboutScreen(onBack = {}) } }
                waitForIdle()
                found = onAllNodes(hasText("Installed ", substring = true)).fetchSemanticsNodes().size +
                    onAllNodes(hasText("Portable version", substring = true)).fetchSemanticsNodes().size
            }
        } finally {
            if (before == null) System.clearProperty(PROPERTY) else System.setProperty(PROPERTY, before)
        }
        return found
    }

    @Test
    fun aPackagedCopySaysWhichPackage() {
        for (mark in listOf("deb", "rpm", "flatpak", "msi", "portable", "portable-voice", "msix", "dmg")) assertEquals(1, shown(mark), mark)
    }

    @Test
    fun aCopyThatNoPackageBroughtSaysNothing() = assertEquals(0, shown(null))

    private companion object {
        const val PROPERTY = "ouilearn.package"
    }
}
