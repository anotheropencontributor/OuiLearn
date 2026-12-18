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

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PathFilesTest {
    private val folder = Files.createTempDirectory("ouilearn").toFile()

    @Test
    fun aFileIsWrittenWholeAndNothingElseIsLeft() {
        val file = File(folder, "new/backup.ouilearn")
        PathFiles.write(file.path, byteArrayOf(1, 2, 3))
        PathFiles.write(file.path, byteArrayOf(4, 5))
        assertContentEquals(byteArrayOf(4, 5), file.readBytes())
        assertEquals(listOf("backup.ouilearn"), file.parentFile.list().orEmpty().toList())
        assertContentEquals(byteArrayOf(4), PathFiles.readStart(file.path, 1))
    }

    @Test
    fun aWriteThatFailsLeavesTheOlderFileAsItWas() {
        val file = File(folder, "backup.ouilearn")
        file.writeText("older backup")
        // A folder where the new file would first be written makes the write fail before the older file is touched.
        File(folder, "backup.ouilearn.partial").mkdir()
        assertFailsWith<Exception> { PathFiles.write(file.path, byteArrayOf(1, 2, 3)) }
        assertEquals("older backup", file.readText())
    }
}
