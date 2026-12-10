/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn

import android.app.Application
import android.content.Context
import android.util.Log
import app.ouilearn.data.AutoBackup
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import kotlinx.coroutines.CancellationException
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
        container = AppContainer(this)
        Reminders.createChannel(this)
        scope.launch {
            // Progress moves to renamed IDs first, so a deck update finds it where the new content is.
            // Failing that must not keep the decks from installing; it is tried again on the next start.
            try {
                container.ids.update()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Could not move progress to renamed IDs", e)
            }
            container.deck.installBundledDecks()
            container.deckReady.value = true
        }
        scope.launch(Dispatchers.IO) {
            container.settings.settings
                .distinctUntilChangedBy { it.remindersEnabled to it.reminderTimes }
                .collect { Reminders.apply(this@OuiLearnApp, it) }
        }
        scope.launch {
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

    private companion object {
        const val TAG = "OuiLearn"
    }
}
