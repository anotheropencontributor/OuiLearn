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
import androidx.work.Configuration as WorkConfiguration
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.isDeviceFull
import app.ouilearn.data.openUnlessFull
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.handOver
import app.ouilearn.ui.load
import app.ouilearn.ui.wrap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Open so tests can set up WorkManager, or fill the device, before the app starts. */
open class OuiLearnApp : Application(), WorkConfiguration.Provider {
    private val _opened = MutableStateFlow<AppContainer?>(null)

    /** The learner's data once it is open. Null only while the device is too full for that ([openAgain]). */
    val opened: StateFlow<AppContainer?> = _opened.asStateFlow()

    val container: AppContainer get() = checkNotNull(opened.value) { "The learner's data isn't open" }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val opening = Mutex()

    /** The executor WorkManager uses by default. */
    private val workExecutor = Dispatchers.Default.asExecutor()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        steadyAnimations()
        AppLanguage.handOver(this)
        EnglishChoice.load(this)
        Reminders.createChannel(this)
        open()
    }

    /** Opens the learner's data, and starts what needs it. Null when the device is too full. */
    private fun open(): AppContainer? = openUnlessFull(::freeSpace, isFirstStart(), ::makeContainer)?.also(::begin)

    /** Whether the app never had its data open here. */
    fun isFirstStart(): Boolean = !getDatabasePath(OuiDatabase.NAME).exists()

    protected open fun makeContainer(): AppContainer = AppContainer(this)

    /** The room left where the app keeps its data, in bytes. */
    protected open fun freeSpace(): Long = filesDir.usableSpace

    /**
     * The learner's data, opened now if there was no room for it when the app started. Null while there
     * still isn't: background work then leaves its turn to the next one.
     */
    suspend fun openAgain(): AppContainer? = opened.value ?: withContext(Dispatchers.IO) {
        opening.withLock { opened.value ?: open() }
    }

    private fun begin(container: AppContainer) {
        _opened.value = container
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

    /**
     * WorkManager keeps a small database of its own, and by default stops the app when a full device
     * keeps it from opening. Reminders and backups can wait for room, so then it only gives up until
     * the app starts again. A job Android starts meanwhile reads that database outside the reach of
     * WorkManager's own handler. Android tries the job again later.
     */
    override val workManagerConfiguration: WorkConfiguration
        get() = WorkConfiguration.Builder()
            .setInitializationExceptionHandler(::passIfFull)
            .setTaskExecutor { task ->
                workExecutor.execute {
                    try {
                        task.run()
                    } catch (e: Exception) {
                        passIfFull(e)
                    }
                }
            }
            .build()

    private fun passIfFull(e: Throwable) {
        if (!isDeviceFull(e, freeSpace())) throw e
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) opened.value?.speaker?.shutdown()
    }
}
