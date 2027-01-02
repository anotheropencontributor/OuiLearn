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

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.data.AppData
import app.ouilearn.data.DataServices
import app.ouilearn.data.DatabaseFile
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.checkBeforeUpdate
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import app.ouilearn.data.rescue.Rescue
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.AppServices
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The desktop's [AppServices]: the same data as on Android ([AppData]), over files in [folder]. The
 * database, the settings and the small preference files keep the names they have on Android, so
 * backups, the stored names in docs/DATA.md and the ID updates work the same way.
 */
class DesktopContainer private constructor(
    val folder: File,
    val data: AppData,
    storeCopy: Boolean,
) : AppServices, DataServices by data {
    constructor(folder: File, versionName: String, storeCopy: Boolean = false, settingsStore: DataStore<Preferences> = settingsStore(folder)) :
        this(folder, openData(folder, versionName, settingsStore), storeCopy)

    override val speaker = DesktopSpeaker()
    override val sounds = DesktopSounds()
    override val answerClock = AnswerClock()

    val autoBackups = DesktopBackups(this)

    /** Moves progress to renamed IDs, then installs or updates the decks, as on every platform. */
    fun start() {
        data.start()
        autoBackups.start()
    }

    override suspend fun resetEverything() {
        data.resetEverything()
        // A reset clears the backup folder too, so the offer comes again after setup.
        backupOffer?.reset()
        // Windows can take seconds to answer.
        startsWithComputer?.let { start ->
            scope.launch {
                start.look()
                if (start.on.value == true) start.choose(false)
            }
        }
    }

    override suspend fun autoBackupNow(): Boolean = autoBackups.run()

    override val remindersNeedApp = true

    // Windows deletes the Microsoft Store copy's progress when it is uninstalled.
    override val backupOffer = if (storeCopy) StoredBackupOffer(store(folder, "backup_offer")) else null

    override val startsWithComputer = LoginStart.ofThisCopy()

    override val storeListing = if (storeCopy) MicrosoftStoreListing() else null

    /** Keeps a backup from reading the database while a restore or reset replaces it. */
    suspend fun <T> withDataLock(block: suspend () -> T): T = data.withDataLock(block)

    /** Stops reading aloud and lets the last progress saves finish, before the app quits. */
    fun close() {
        speaker.stop()
        runBlocking { data.finish() }
    }

    companion object {
        /** The settings in [folder]. Make it once: only one can be open on the same file. */
        fun settingsStore(folder: File): DataStore<Preferences> = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { File(folder, "settings.preferences_pb") },
        )

        private fun store(folder: File, name: String) = FileKeyValueStore(File(folder, "$name.json").path)

        /** The database in [folder] as a file. One set aside stays beside it, where the learner can find it. */
        fun databaseFile(folder: File) = DatabaseFile(File(folder, OuiDatabase.NAME).absolutePath, folder.absolutePath)

        /** Saves what a damaged [file] in [folder] still holds. */
        fun rescue(folder: File, file: DatabaseFile) = Rescue(file, { folder.usableSpace }) { path -> openDatabase(path, OwnDriver(BundledSQLiteDriver())) }

        private fun openDatabase(path: String, driver: OwnDriver): OuiDatabase =
            OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path))
                .setDriver(driver)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()

        private fun openData(folder: File, versionName: String, settingsStore: DataStore<Preferences>, file: DatabaseFile = databaseFile(folder)): AppData {
            val driver = OwnDriver(BundledSQLiteDriver(), file::suspect, file::checkBeforeUpdate)
            return try {
                AppData(
                    database = openDatabase(File(folder, OuiDatabase.NAME).absolutePath, driver),
                    settingsStore = settingsStore,
                    assets = ClasspathAssets,
                    files = PathFiles,
                    versionName = versionName,
                    store = { name -> store(folder, name) },
                    log = { message, error -> System.err.println("OuiLearn: ${message.replaceFirstChar { it.lowercase() }}: $error") },
                    databaseFile = file,
                )
            } catch (e: Exception) {
                driver.closeLeft()
                throw e
            }
        }
    }
}
