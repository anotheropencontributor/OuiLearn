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

import app.ouilearn.data.AutoBackupSchedule
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The daily automatic backup on the desktop: an unencrypted backup in the folder the learner picked,
 * named and kept as on Android (`ouilearn-<tag>-auto-<date>.ouilearn`, the newest [AutoBackupSchedule.KEEP]).
 * It runs while the app is open: soon after it starts, then whenever a new day has begun.
 */
class DesktopBackups(private val container: DesktopContainer) {
    private val lock = Mutex()

    fun start() {
        container.scope.launch {
            container.deckReady.first { it }
            while (true) {
                val s = container.settings.current()
                if (s.autoBackup && s.autoBackupFolder.isNotEmpty() && !madeToday(s.lastAutoBackup)) run()
                delay(1.hours)
            }
        }
    }

    /**
     * Writes today's backup now; false when the folder can't be written to. An app with nothing
     * studied, just reset or installed again, leaves a folder that already has backups as it is: its
     * empty backup would replace today's and push the oldest one out.
     */
    suspend fun run(): Boolean = lock.withLock {
        container.withDataLock {
            val folder = File(container.settings.current().autoBackupFolder.ifEmpty { return@withDataLock false })
            try {
                if (!folder.isDirectory) return@withDataLock false
                val kept = folder.list()?.toList().orEmpty().any { AutoBackupSchedule.isBackup(it, container.beta) }
                if (kept && !container.backups.hasProgress()) return@withDataLock true
                val tag = container.settings.autoBackupTag()
                val name = fileName(LocalDate.now(), container.beta, tag)
                // Left behind when the app was closed or the computer turned off in the middle of a backup.
                folder.listFiles().orEmpty().filter { it.name.endsWith(PARTIAL) && (it.name.startsWith(AutoBackupSchedule.prefix(container.beta, tag)) || it.name.startsWith(AutoBackupSchedule.prefix(container.beta))) }.forEach { it.delete() }
                // Written under another name first, so a failed run never costs today's earlier backup.
                val partial = File(folder, name + PARTIAL)
                try {
                    container.backups.export(partial.absolutePath, null)
                    Files.move(partial.toPath(), File(folder, name).toPath(), StandardCopyOption.REPLACE_EXISTING)
                } finally {
                    // On a full disk each day's attempt would otherwise leave a file of its own.
                    partial.delete()
                }
                AutoBackupSchedule.outdated(folder.list()?.toList().orEmpty(), beta = container.beta, tag = tag).forEach { File(folder, it).delete() }
                container.settings.backedUp(System.currentTimeMillis())
                true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                System.err.println("OuiLearn: automatic backup: $e")
                false
            }
        }
    }

    private fun madeToday(last: Long): Boolean =
        last > 0 && java.time.Instant.ofEpochMilli(last).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == LocalDate.now()

    companion object {
        private const val PARTIAL = ".partial"

        fun fileName(day: LocalDate, beta: Boolean = false, tag: String = ""): String =
            AutoBackupSchedule.fileName(kotlinx.datetime.LocalDate(day.year, day.monthValue, day.dayOfMonth), beta, tag)

        /** The automatic backups in a folder listing beyond the newest few, oldest first; other files are never touched. */
        fun outdated(names: List<String>): List<String> = AutoBackupSchedule.outdated(names)
    }
}
