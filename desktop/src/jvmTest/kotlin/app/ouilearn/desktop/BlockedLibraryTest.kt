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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A computer that refuses SQLite's library. Java loads it once for good, so this takes a Java of its own. */
class BlockedLibraryTest {
    private val folder = Files.createTempDirectory("ouilearn-blocked").toFile()

    @AfterTest
    fun delete() {
        folder.deleteRecursively()
    }

    @Test
    fun aWindowSaysSo() {
        // The system refuses this file as it does a blocked one, with the same error.
        File(folder, System.mapLibraryName("sqliteJni")).writeText("not a library")
        opensNothing("-Dandroidx.sqlite.driver.bundled.path=${folder.path}")
    }

    /** Security software can also stop the driver from unpacking the library, before Java loads it. */
    @Test
    fun aWindowSaysSoWhenTheLibraryCannotBeUnpacked() = opensNothing("-Djava.io.tmpdir=${File(folder, "missing").path}")

    private fun opensNothing(property: String) = runInOwnJava(BlockedStart::class.java, folder, property)
}

/** Runs the [main] class in a Java of its own, with the [folder] as its argument, and fails unless it exits with 0. */
internal fun runInOwnJava(main: Class<*>, folder: File, vararg properties: String) {
    val output = File(folder, "output.txt")
    // The class path is longer than Windows lets a command be.
    val arguments = File(folder, "arguments.txt")
    fun quoted(text: String) = "\"" + text.replace("\\", "\\\\") + "\""
    arguments.writeText(
        listOf(
            "-Djava.awt.headless=true",
            *properties.map(::quoted).toTypedArray(),
            "-cp",
            quoted(System.getProperty("java.class.path")),
            main.name,
            quoted(folder.path),
        ).joinToString("\n"),
    )
    val java = File(System.getProperty("java.home"), "bin/java").path
    val run = ProcessBuilder(java, "@${arguments.path}").redirectErrorStream(true).redirectOutput(output).start()
    try {
        assertTrue(run.waitFor(3, TimeUnit.MINUTES), "still running")
    } finally {
        run.destroyForcibly()
    }
    assertEquals(0, run.exitValue(), output.readText())
}

/** What the other Java does: opens the app's data beside the library that can't be loaded, and reads the page. */
internal object BlockedStart {
    @OptIn(ExperimentalTestApi::class)
    @JvmStatic
    fun main(arguments: Array<String>) {
        Locale.setDefault(Locale.UK)
        val folder = File(arguments.single())
        val start = DesktopStart(File(folder, "data"), "test", storeCopy = false, temporary = folder)
        assertNull(start.open())
        assertEquals(StartProblem.Blocked(folder), start.problem)
        runComposeUiTest {
            setContent { StartProblemPage(start) { error("opened") } }
            waitUntil(timeoutMillis = 60_000) { onAllNodesWithText(folder.path, substring = true).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("OuiLearn can’t open its database").assertExists()
            // Java wouldn't try the library again.
            onNodeWithText("Try again").assertDoesNotExist()
        }
        exitProcess(0)
    }
}
