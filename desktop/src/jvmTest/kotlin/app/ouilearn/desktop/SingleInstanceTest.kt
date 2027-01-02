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
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

class SingleInstanceTest {
    private val folder = Files.createTempDirectory("ouilearn-instance").toFile()

    @Test
    fun aSecondCopyDoesNotGetTheLock() {
        val first = assertNotNull(SingleInstance.acquire(folder))
        assertNull(SingleInstance.acquire(folder))
        first.release()
        first.channel().close()
        assertNotNull(SingleInstance.acquire(folder)).release()
    }

    @Test
    fun aNewDataFolderIsTheLearnersAlone() {
        assumeTrue("posix" in folder.toPath().fileSystem.supportedFileAttributeViews())
        fun rights(of: File) = PosixFilePermissions.toString(Files.getPosixFilePermissions(of.toPath()))
        val made = folder.resolve("share/ouilearn")
        SingleInstance.acquire(made)!!.release()
        assertEquals("rwx------", rights(made))
        // One that is there may be shared on purpose.
        val shared = folder.resolve("shared").apply { mkdir() }
        Files.setPosixFilePermissions(shared.toPath(), PosixFilePermissions.fromString("rwxr-xr-x"))
        SingleInstance.acquire(shared)!!.release()
        assertEquals("rwxr-xr-x", rights(shared))
    }

    @Test
    fun theOpenCopyAnswersARequestToShowItself() {
        val lock = assertNotNull(SingleInstance.acquire(folder))
        try {
            val open = thread {
                val until = System.currentTimeMillis() + 3_000
                while (System.currentTimeMillis() < until && SingleInstance.showRequested(folder) == null) Thread.sleep(50)
            }
            assertTrue(SingleInstance.askToShow(folder))
            open.join()
        } finally {
            lock.release()
        }
    }

    @Test
    fun theOpenCopyGetsTheBackupThatTheSecondWasOpenedWith() {
        val backup = "/home/zoé/Mes documents/été 2026.ouilearn"
        val asked = CompletableFuture.supplyAsync {
            generateSequence { SingleInstance.showRequested(folder).also { if (it == null) Thread.sleep(20) } ?: Unit }
                .filterIsInstance<ShowRequest>().first()
        }
        assertTrue(SingleInstance.askToShow(folder, backup))
        assertEquals(backup, asked.get(5, TimeUnit.SECONDS).backup)
        assertEquals(emptyList(), folder.list()!!.filter { it.startsWith(".show") })
    }

    @Test
    fun theFileIsFoundAmongTheArguments() {
        assertNull(backupAmong(emptyArray()))
        assertNull(backupAmong(arrayOf("-psn_0_12345", "")))
        assertEquals(File("mine.ouilearn").absolutePath, backupAmong(arrayOf("--background", "mine.ouilearn", "other.ouilearn")))
    }

    @Test
    fun anUnansweredRequestIsTakenBack() {
        assertFalse(SingleInstance.askToShow(folder, waitMillis = 300))
        assertNull(SingleInstance.showRequested(folder), "the request file is left behind")
    }

    @Test
    fun aRequestLeftByACrashIsClearedOnStart() {
        folder.resolve(".show").writeText("")
        SingleInstance.acquire(folder)!!.release()
        assertNull(SingleInstance.showRequested(folder))
    }
}
