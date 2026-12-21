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

import android.app.Application
import android.content.Context
import app.ouilearn.data.AutoBackup
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.load
import app.ouilearn.ui.wrap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/** Open so tests can set up WorkManager before the app starts. */
open class OuiLearnApp : Application() {
    lateinit var container: AppContainer
        private set

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        EnglishChoice.load(this)
        container = AppContainer(this)
        Reminders.createChannel(this)
        container.data.start()
        scope.launch(Dispatchers.IO) {
            container.settings.settings
                .distinctUntilChangedBy { it.remindersEnabled to it.reminderTimes }
                .collect { Reminders.apply(this@OuiLearnApp, it) }
        }
        scope.launch(Dispatchers.IO) {
            container.settings.settings
                .distinctUntilChangedBy { it.autoBackup to it.autoBackupFolder }
                .collect { AutoBackup.apply(this@OuiLearnApp, it) }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN && ::container.isInitialized) {
            container.speaker.shutdown()
        }
    }
}
