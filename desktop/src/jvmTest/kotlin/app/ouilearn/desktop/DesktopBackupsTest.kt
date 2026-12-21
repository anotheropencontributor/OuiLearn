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
                assertTrue(container.autoBackups.run())
                assertEquals(1, BackupCodec().decode(today.readBytes(), null).activity?.genderRight)

                // A backup that can't be put in place leaves no half-made file behind.
                assertTrue(today.delete() && File(today, "blocked").mkdirs())
                assertFalse(container.autoBackups.run())
                assertEquals(listOf(today.name), folder.list().orEmpty().toList())
            }
        } finally {
            container.close()
        }
    }
}
