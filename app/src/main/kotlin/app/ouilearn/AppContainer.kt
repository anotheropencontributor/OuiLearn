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

package app.ouilearn

import android.content.Context
import android.content.Intent
import android.util.Log
import app.ouilearn.data.AndroidAssets
import app.ouilearn.data.AndroidDocumentFiles
import app.ouilearn.data.AndroidKeyValueStore
import app.ouilearn.data.AppData
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.DataServices
import app.ouilearn.data.ProgressMove
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.addEarlierProgress
import app.ouilearn.data.databaseFile
import app.ouilearn.data.openDatabase
import app.ouilearn.data.settingsStore
import app.ouilearn.sound.AndroidSounds
import app.ouilearn.speech.AndroidSpeaker
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.StoreListing
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android's [AppServices]: the learner's data in the app's private files, kept in [data] as on every
 * platform, with the phone's speech, sounds and launcher icons.
 */
class AppContainer private constructor(
    val context: Context,
    val data: AppData,
) : AppServices, DataServices by data {
    constructor(context: Context) : this(context, openData(context))

    val database get() = data.database
    val progress get() = data.progress
    val ids get() = data.ids

    override val speaker = AndroidSpeaker(context)
    override val sounds = AndroidSounds(context)
    override val answerClock = AnswerClock()

    init {
        // Sounds load as soon as they are turned on, so even the first one plays on time.
        scope.launch {
            settings.settings.map { it.soundEffects }.distinctUntilChanged().collect { on -> if (on) sounds.prepare() }
        }
    }

    suspend fun addPassedLessonSentences() = data.addPassedLessonSentences()

    override val launcherIcons = AndroidLauncherIcons(context)

    override val storeListing: StoreListing? by lazy { if (fromGooglePlay(context)) GooglePlayListing(context) else null }

    override suspend fun resetEverything() {
        data.resetEverything()
        withContext(Dispatchers.IO) {
            // What lies outside the data: the last picture shared, and the way into the backup folder.
            File(context.cacheDir, "shared").deleteRecursively()
            for (grant in context.contentResolver.persistedUriPermissions.toList()) {
                val flags = (if (grant.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                    (if (grant.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
                context.contentResolver.releasePersistableUriPermission(grant.uri, flags)
            }
        }
    }

    /** Writes today's automatic backup now; false when the folder can't be written to. */
    override suspend fun autoBackupNow(): Boolean = AutoBackup.run(context, this)

    override suspend fun backupFolderLost(): Boolean = AutoBackup.folderLost(context, settings.current())

    /** Serializes backups against restore and reset so a backup never reads a half-replaced database. */
    suspend fun <T> withDataLock(block: suspend () -> T): T = data.withDataLock(block)

    private companion object {
        fun openData(context: Context): AppData {
            val file = databaseFile(context)
            val database = openDatabase(context, file)
            return AppData(
                database = database,
                settingsStore = context.settingsStore,
                assets = AndroidAssets(context),
                files = AndroidDocumentFiles(context.contentResolver),
                versionName = versionName(context),
                store = { name -> AndroidKeyValueStore(context, name, waits = name == AppData.FORM_DRAFTS) },
                log = { message, error -> Log.e("OuiLearn", message, error) },
                // An update from a version that kept progress in preferences files copies it into the database first.
                beforeLoad = {
                    ProgressMove(context, database).run()
                    addEarlierProgress(context, database, SettingsRepository(context.settingsStore))
                },
                databaseFile = file,
            )
        }

        fun versionName(context: Context): String =
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }
}
