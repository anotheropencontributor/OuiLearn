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

import app.ouilearn.core.backup.BackupCodec
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class DesktopBackupsTest {
    /**
     * After a reset or a new install the app is empty while the backup folder may hold weeks of
     * progress. Its automatic backup must not replace today's file there, nor count towards the
     * few that are kept.
     */
    @Test
    fun anAppWithNothingStudiedLeavesTheFoldersBackupsAlone() {
        val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")
        val folder = Files.createTempDirectory("ouilearn-backups").toFile()
        try {
            container.data.start()
            runBlocking {
                withTimeout(180_000) { container.deckReady.first { it } }
                container.settings.update { it.copy(autoBackup = true, autoBackupFolder = folder.absolutePath) }

                // An empty folder still gets a first backup, so the learner sees that the folder works.
                assertTrue(container.autoBackups.run())
                val today = folder.listFiles().orEmpty().single()
                val firstRun = container.settings.current().lastAutoBackup
                assertTrue(firstRun > 0)

                // As if an earlier install had saved real progress today.
                today.writeText("progress")
                assertTrue(container.autoBackups.run())
                assertEquals("progress", today.readText())
                assertEquals(firstRun, container.settings.current().lastAutoBackup)
                assertEquals(listOf(today.name), folder.list().orEmpty().toList())

                // With something to save, today's backup is replaced as always.
                container.activityProgress.recordGenderRight()
                // What an earlier day's backup left when the computer was turned off goes, and no other file does.
                val halves = listOf("ouilearn-auto-2026-01-02.ouilearn.partial", "ouilearn-beta-auto-2026-01-02.ouilearn.partial", "film.partial").map { File(folder, it).apply { writeText("half") } }
                assertTrue(container.autoBackups.run())
                assertEquals(listOf(false, true, true), halves.map { it.exists() })
                halves.forEach { it.delete() }
                assertEquals(1, BackupCodec().decode(today.readBytes(), null).activity?.genderRight)

                // A backup that can't be put in place leaves no half-made file behind.
                assertTrue(today.delete() && File(today, "blocked").mkdirs())
                assertFalse(container.autoBackups.run())
                assertEquals(listOf(today.name), folder.list().orEmpty().toList())
            }
        } finally {
            container.quit()
        }
    }

    /**
     * Someone who tries a beta may give it the folder their normal app saves into. Seven days of the
     * normal app's backups, today's among them, must all still be there and unchanged.
     */
    @Test
    fun aBetaLeavesTheNormalAppsBackupsAlone() {
        val folder = Files.createTempDirectory("ouilearn-backups").toFile()
        val today = LocalDate.now()
        val normal = (0L..6L).map { File(folder, DesktopBackups.fileName(today.minusDays(it))).apply { writeText("normal $name") } }
        val older = (1L..7L).map { File(folder, DesktopBackups.fileName(today.minusDays(it), beta = true)).apply { writeText("beta") } }
        val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "2.0.0-beta.1")
        try {
            container.data.start()
            runBlocking {
                withTimeout(180_000) { container.deckReady.first { it } }
                container.settings.backedUp(1)
                container.settings.update { it.copy(autoBackup = true, autoBackupFolder = folder.absolutePath) }
                container.activityProgress.recordGenderRight()
                assertTrue(container.autoBackups.run())
            }
        } finally {
            container.quit()
        }
        normal.forEach { assertEquals("normal ${it.name}", it.readText()) }
        // The beta wrote today's and let its own eighth go.
        val own = "ouilearn-beta-${runBlocking { container.settings.current() }.autoBackupTag}-auto-$today.ouilearn"
        assertEquals((normal + older.dropLast(1) + File(folder, own)).map { it.name }.sorted(), folder.list().orEmpty().sorted())
    }

    /** A laptop and a phone can save into one synced folder. The one that runs last must not replace the other's day. */
    @Test
    fun twoDevicesWithOneFolderKeepBothBackups() {
        val folder = Files.createTempDirectory("ouilearn-backups").toFile()
        for (right in 1..2) {
            val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")
            try {
                container.data.start()
                runBlocking {
                    withTimeout(180_000) { container.deckReady.first { it } }
                    container.settings.update { it.withAutoBackupIn(folder.absolutePath) }
                    repeat(right) { container.activityProgress.recordGenderRight() }
                    repeat(2) { assertTrue(container.autoBackups.run()) }
                }
            } finally {
                container.quit()
            }
        }
        assertEquals(listOf(1, 2), folder.listFiles().orEmpty().mapNotNull { BackupCodec().decode(it.readBytes(), null).activity?.genderRight }.sorted())
    }
}
