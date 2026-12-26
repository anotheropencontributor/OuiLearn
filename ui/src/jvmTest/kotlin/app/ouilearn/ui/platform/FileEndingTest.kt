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

package app.ouilearn.ui.platform

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FileEndingTest {
    private val folder = createTempDirectory("ouilearn").toFile()

    @AfterTest
    fun clear() {
        folder.deleteRecursively()
    }

    private fun saved(name: String) = withEnding(File(folder, name), "ouilearn-2026-12-26.json").name

    @Test
    fun `a name typed without an ending gets the suggested one`() {
        assertEquals("sauvegarde.json", saved("sauvegarde"))
    }

    @Test
    fun `a name with an ending stays as typed`() {
        assertEquals("sauvegarde.json", saved("sauvegarde.json"))
        assertEquals("sauvegarde.txt", saved("sauvegarde.txt"))
    }

    @Test
    fun `no file is written over that the dialog didn't ask about`() {
        File(folder, "sauvegarde.json").writeText("{}")
        assertEquals("sauvegarde", saved("sauvegarde"))
    }
}
