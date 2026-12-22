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

package app.ouilearn.data

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Android's own backup of the app's files. It works as it does without an agent, by the rules in
 * `res/xml`, until the files are too large for the cloud. Then the database goes as a
 * [PackedDatabase], and a restore unpacks it. A transfer straight to another device has no such
 * limit and always takes the files as they are.
 *
 * Android starts only this for a backup, not the app (see the manifest), unless the app is running already.
 */
class DeviceBackupAgent : BackupAgent() {
    private val packed by lazy { PackedDatabase(this) }
    private var archiveRestored = false
    private var databaseCleared = false

    override fun onFullBackup(data: FullBackupDataOutput) {
        packed.archive.delete()
        val files = filesFor(data.quota) ?: return super.onFullBackup(data)
        try {
            files.forEach { fullBackupFile(it, data) }
        } finally {
            packed.archive.delete()
        }
    }

    /** What to send when the files as they are pass [quota], or null to send them as they are. */
    internal fun filesFor(quota: Long): List<File>? =
        if (fits(quota)) null else packed.pack()?.let { filesBesidesDatabase() + it }

    override fun onRestoreFile(data: ParcelFileDescriptor, size: Long, destination: File, type: Int, mode: Long, mtime: Long) {
        // Android clears an app's data before a restore only when the app has no agent. The log of the
        // database that is there would be read into the restored one, and an app that is still running
        // would go on writing to it.
        if (!databaseCleared && packed.isPartOfDatabase(destination)) {
            packed.deleteDatabase()
            databaseCleared = true
        }
        super.onRestoreFile(data, size, destination, type, mode, mtime)
        if (destination.canonicalFile == packed.archive.canonicalFile) archiveRestored = true
    }

    override fun onRestoreFinished() {
        if (archiveRestored) packed.restore()
    }

    private fun fits(quota: Long): Boolean {
        val databases = getDatabasePath("any").parentFile?.listFiles().orEmpty().filterNot { it.name.startsWith(WORK_DATABASE) }
        // Each file has a header and is filled up to a whole number of blocks.
        val size = (databases + filesBesidesDatabase()).sumOf { it.length() + FILE_OVERHEAD }
        return quota <= 0 || size + MARGIN <= quota
    }

    /** The files the backup rules include, apart from the databases. DeviceBackupTest compares the two. */
    private fun filesBesidesDatabase(): List<File> =
        (listOf(File(filesDir, SETTINGS)) + PREFERENCES.map { File(dataDir, "shared_prefs/$it.xml") }).filter { it.exists() }

    // For backups of keys and values, which the manifest says this app doesn't use.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    internal companion object {
        const val SETTINGS = "datastore/settings.preferences_pb"
        val PREFERENCES = listOf("lessons", "gender", "activity_progress", "conjugation_practice", "phrase_practice")
        private const val WORK_DATABASE = "androidx.work.workdb"
        private const val FILE_OVERHEAD = 2_048L
        private const val MARGIN = 512 * 1_024L
    }
}
