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

package app.ouilearn.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf
import app.ouilearn.data.DataServices
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the screens and their view models work with: the learner's data ([DataServices], the
 * same on every platform), and the parts of the device the platform provides. One instance lives as
 * long as the app; [LocalAppServices] hands it to the screens.
 */
interface AppServices : DataServices {
    val speaker: Speaker
    val sounds: Sounds

    /** Times the answers to cards. Each platform stops it while the app is in the background. */
    val answerClock: AnswerClock

    /** Writes a backup to the automatic backup folder now; false when it couldn't. */
    suspend fun autoBackupNow(): Boolean

    /**
     * Whether automatic backups are on for a folder the app has no way into. Android takes the settings
     * along to a new phone, and leaves behind the right to the folder.
     */
    suspend fun backupFolderLost(): Boolean = false

    /** The app icon choice in Settings, or null where the platform has no home-screen icon to change. */
    val launcherIcons: LauncherIcons? get() = null

    /** The app's page in the store this copy came from, or null for a copy from anywhere else. */
    val storeListing: StoreListing? get() = null

    /** True where reminders only come while the app is open, as on the desktop; Settings then says so. */
    val remindersNeedApp: Boolean get() = false

    /** Whether the app opens as the learner logs in to their computer, or null where this copy can't. */
    val startsWithComputer: StartWithComputer? get() = null

    /**
     * True where the app hands the system its reminders days ahead, as on iOS, so they stop once the
     * app hasn't been opened for that long ([app.ouilearn.data.ReminderSchedule.DAYS]); Settings then says so.
     */
    val remindersSetAhead: Boolean get() = false

    /**
     * Set where uninstalling the app deletes its progress and the system gives the app no chance to
     * warn, as with the Microsoft Store copy on Windows. Once setup and the tour are done, the app then
     * offers daily backups once, and Settings says that uninstalling deletes progress.
     */
    val backupOffer: BackupOffer? get() = null
}

/** How a backup to the automatic backup folder went, for the message that follows it. */
enum class AutoBackupResult {
    Saved,

    /** It lacks the latest changes, which the device can't save yet. */
    Incomplete,
    Kept,
    Failed,
}

/**
 * Writes an automatic backup now and says how it went. A run that succeeds without a new time in
 * [Settings.lastAutoBackup][app.ouilearn.data.Settings.lastAutoBackup] wrote nothing: there was no
 * progress to save, and the backups already in the folder were kept.
 */
suspend fun AppServices.autoBackupResult(): AutoBackupResult {
    val before = settings.current().lastAutoBackup
    return when {
        !autoBackupNow() -> AutoBackupResult.Failed
        unsaved.value -> AutoBackupResult.Incomplete
        settings.current().lastAutoBackup == before && !backups.hasProgress() -> AutoBackupResult.Kept
        else -> AutoBackupResult.Saved
    }
}

/** Whether the one-time offer of daily backups has been answered, either way. */
interface BackupOffer {
    val answered: StateFlow<Boolean>

    fun answer()
}

val LocalAppServices = staticCompositionLocalOf<AppServices> { error("AppServices not provided") }
