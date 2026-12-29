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

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.work.Configuration as WorkConfiguration
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.Opening
import app.ouilearn.data.Settings
import app.ouilearn.data.databaseFile
import app.ouilearn.data.isDeviceFull
import app.ouilearn.data.openData
import app.ouilearn.data.openDatabaseAt
import app.ouilearn.data.replace
import app.ouilearn.data.rescue.Rescue
import app.ouilearn.data.rescue.RescueResult
import app.ouilearn.data.rescue.Rescued
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.handOver
import app.ouilearn.ui.load
import app.ouilearn.ui.platform.OpenedBackup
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

    /** The learner's data once it is open. Null only while the device is too full for that, or the database is damaged. */
    val opened: StateFlow<AppContainer?> = _opened.asStateFlow()

    private val _damaged = MutableStateFlow(false)

    /** Whether it is a damaged database that keeps the data from opening. */
    val damaged: StateFlow<Boolean> = _damaged.asStateFlow()

    /** The backup chosen in place of a damaged database, until Settings or setup asks about it. */
    val openedBackup = OpenedBackup()

    /** How many of the app's activities are started. At none the app is in the background. */
    var activitiesOnScreen = 0

    val container: AppContainer get() = checkNotNull(opened.value) { "The learner's data isn't open" }

    /** The app's page while it is on screen. A reminder then has nothing to say. */
    @Volatile
    var shown: Activity? = null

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

    private val file by lazy { databaseFile(this) }

    /** Opens the learner's data, and starts what needs it. Null when that can't be done. */
    private fun open(): AppContainer? = take(tryOpening())

    private fun tryOpening(): Opening<AppContainer> = openData(file, ::freeSpace, ::makeContainer)

    private fun take(result: Opening<AppContainer>): AppContainer? {
        if (result is Opening.Opened) return result.data.also(::begin)
        _damaged.value = result == Opening.Damaged
        return null
    }

    /** Whether the app has no database here, as on its first start. */
    fun isFirstStart(): Boolean = file.isMissing

    protected open fun makeContainer(): AppContainer = AppContainer(this)

    /** The room left where the app keeps its data, in bytes. */
    protected open fun freeSpace(): Long = filesDir.usableSpace

    /**
     * The learner's data, opened now if it couldn't be when the app started. Null while it still can't:
     * background work then leaves its turn to the next one.
     */
    suspend fun openAgain(): AppContainer? = opened.value ?: withContext(Dispatchers.IO) {
        opening.withLock { opened.value ?: open() }
    }

    /** Sets a damaged database aside, as the learner asked, and opens a new one. Null when it couldn't be moved. */
    suspend fun openWithoutDamaged(): AppContainer? = opened.value ?: withContext(Dispatchers.IO) {
        opening.withLock { opened.value ?: take(file.replace(::freeSpace, ::tryOpening)) }
    }

    private val rescue by lazy { Rescue(file, ::freeSpace) { path -> openDatabaseAt(this, path) } }

    /** What a damaged database still holds, or null if nothing; see [Rescue.look]. */
    suspend fun look(settings: Settings, again: Boolean): Rescued? = rescue.look(settings, again)

    /** Goes on with what a damaged database still holds, as the learner asked after they were [shown] it. */
    suspend fun openRescued(settings: Settings, shown: Rescued): RescueResult<AppContainer> = withContext(Dispatchers.IO) {
        opening.withLock {
            opened.value?.let { RescueResult.Went(Opening.Opened(it)) }
                ?: rescue.goOn(settings, shown, ::tryOpening).also { if (it is RescueResult.Went) take(it.opening) }
        }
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
