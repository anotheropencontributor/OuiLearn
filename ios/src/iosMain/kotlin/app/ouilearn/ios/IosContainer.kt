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

package app.ouilearn.ios

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.data.AppData
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.DataServices
import app.ouilearn.data.DatabaseFile
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.checkBeforeUpdate
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import app.ouilearn.data.rescue.Rescue
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.BackupFolders
import app.ouilearn.ui.platform.IosDocumentFiles
import app.ouilearn.ui.platform.LauncherIcons
import app.ouilearn.ui.platform.appFolder
import app.ouilearn.ui.platform.appVersionName
import app.ouilearn.ui.platform.deviceFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskInvalid
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS's [AppServices]: the same data as on Android and the desktop ([AppData]), in the app's
 * Application Support folder under the names they have there, with iOS's speech, sounds and backups.
 * Application Support is in the device's iCloud or computer backup, like Android's app data.
 */
class IosContainer private constructor(val data: AppData) : AppServices, DataServices by data {
    constructor(settingsStore: DataStore<Preferences>, databaseFile: DatabaseFile) : this(openData(settingsStore, databaseFile))

    override val speaker = IosSpeaker()
    override val sounds = IosSounds()
    override val answerClock = AnswerClock()
    val autoBackups = IosBackups(this)
    val reminders = IosReminders(this)
    val widget = IosWidget(this)

    // Asked for when Settings shows the choice: the app object isn't there yet while this is made.
    override val launcherIcons: LauncherIcons? by lazy { IosLauncherIcons.orNone() }

    init {
        // Sounds load as soon as they are turned on, so even the first one plays on time.
        scope.launch {
            settings.settings.map { it.soundEffects }.distinctUntilChanged().collect { on -> if (on) sounds.prepare() }
        }
        val events = NSNotificationCenter.defaultCenter
        events.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { _ -> answerClock.goOn() }
        events.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue) { _ -> answerClock.stop() }
    }

    fun start() {
        data.start()
        autoBackups.start()
        reminders.start()
        widget.start()
    }

    /**
     * Runs [work] each time the app comes back to the front and each time it is left. iOS stops an
     * app soon after it is left, so that run asks for the moment it takes, under [name].
     */
    fun whenBackOrLeft(name: String, work: suspend () -> Unit) {
        val events = NSNotificationCenter.defaultCenter
        events.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { _ ->
            scope.launch { work() }
        }
        events.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue) { _ ->
            // Ended once, on the main thread: by the work, or by iOS when the time runs out, which would
            // otherwise end the app.
            val app = UIApplication.sharedApplication
            var task = UIBackgroundTaskInvalid
            val end = {
                if (task != UIBackgroundTaskInvalid) app.endBackgroundTask(task)
                task = UIBackgroundTaskInvalid
            }
            task = app.beginBackgroundTaskWithName(name, expirationHandler = end)
            scope.launch {
                try {
                    work()
                } finally {
                    dispatch_async(dispatch_get_main_queue(), end)
                }
            }
        }
    }

    // Reminders are handed to iOS days ahead, and stop coming when the app isn't opened for that long.
    override val remindersSetAhead = true

    override suspend fun autoBackupNow(): Boolean = autoBackups.run()

    override suspend fun backupFolderLost(): Boolean {
        val s = settings.current()
        if (!s.autoBackup || s.autoBackupFolder.isEmpty()) return false
        // Off the main thread, as iCloud Drive can take a while.
        return withContext(Dispatchers.IO) { !BackupFolders.opens(s.autoBackupFolder) }
    }

    /** Keeps a backup from reading the database while a restore or reset replaces it. */
    suspend fun <T> withDataLock(block: suspend () -> T): T = data.withDataLock(block)

    companion object {
        /** The learner's settings. Make it once: only one can be open on the same file. */
        fun settingsStore(): DataStore<Preferences> = PreferenceDataStoreFactory.createWithPath(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { "$appFolder/settings.preferences_pb".toPath() },
        )

        /** The database as a file. One set aside goes where the device's backups leave it out. */
        fun databaseFile() = DatabaseFile("$appFolder/${OuiDatabase.NAME}", deviceFolder)

        /** Saves what a damaged [file] still holds. */
        fun rescue(file: DatabaseFile, freeSpace: () -> Long) = Rescue(file, freeSpace) { path -> openDatabase(path, OwnDriver(BundledSQLiteDriver())) }

        private fun openDatabase(path: String, driver: OwnDriver): OuiDatabase =
            OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path))
                .setDriver(driver)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()

        private fun openData(settingsStore: DataStore<Preferences>, databaseFile: DatabaseFile) = AppData(
            database = openDatabase("$appFolder/${OuiDatabase.NAME}", OwnDriver(BundledSQLiteDriver(), databaseFile::suspect, databaseFile::checkBeforeUpdate)),
            settingsStore = settingsStore,
            assets = BundleAssets,
            files = IosDocumentFiles,
            versionName = appVersionName(),
            store = { name -> FileKeyValueStore("${if (name == AppData.LOOKED_UP || name == AppData.FORM_DRAFTS) deviceFolder else appFolder}/$name.json") },
            log = { message, error -> println("OuiLearn: $message: $error") },
            databaseFile = databaseFile,
        )
    }
}

/** The decks and other content, copied into the app's bundle from app/src/main/assets by the Xcode project. */
object BundleAssets : AssetLoader {
    override fun read(path: String): String {
        val file = "${NSBundle.mainBundle.resourcePath}/$path"
        return NSString.stringWithContentsOfFile(file, NSUTF8StringEncoding, null) ?: error("Missing in the app bundle: $path")
    }
}
