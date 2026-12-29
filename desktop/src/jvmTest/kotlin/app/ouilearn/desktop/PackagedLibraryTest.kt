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
import kotlin.system.exitProcess
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** SQLite's library as the packages have it, a file of the app. Java loads it once for good, so each test takes a Java of its own. */
class PackagedLibraryTest {
    private val folder = Files.createTempDirectory("ouilearn-packaged").toFile()
    private val packaged = File(folder, "resources/sqlite").apply { mkdirs() }

    @AfterTest
    fun delete() {
        folder.deleteRecursively()
    }

    private fun opens(temporary: File, copies: Int) = runInOwnJava(
        PackagedStart::class.java,
        folder,
        "-Dcompose.application.resources.dir=${packaged.parent}",
        "-Djava.io.tmpdir=${temporary.path}",
        "-Douilearn.test.copies=$copies",
    )

    /** There is no temporary folder, so only the file can have opened the database. */
    @Test
    fun theDatabaseOpensWithoutUnpackingTheLibrary() {
        File(System.getProperty("ouilearn.test.sqlite")).copyRecursively(packaged)
        opens(File(folder, "missing"), copies = 0)
    }

    @Test
    fun aFileThatCannotBeLoadedGivesWayToAnUnpackedOne() {
        File(packaged, System.mapLibraryName("sqliteJni")).writeText("not a library")
        opens(File(folder, "temporary").apply { mkdirs() }, copies = 1)
    }
}

/** What the other Java does: opens the app's data, and counts the copies of the library that were unpacked. */
internal object PackagedStart {
    @JvmStatic
    fun main(arguments: Array<String>) {
        val folder = File(arguments.single())
        val data = File(folder, "data")
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNotNull(start.open(), "${start.problem}")
        val unpacked = listOf(data, File(System.getProperty("java.io.tmpdir"))).flatMap { it.list().orEmpty().toList() }.filter { "sqliteJni" in it }
        assertEquals(System.getProperty("ouilearn.test.copies").toInt(), unpacked.size, "$unpacked")
        exitProcess(0)
    }
}
