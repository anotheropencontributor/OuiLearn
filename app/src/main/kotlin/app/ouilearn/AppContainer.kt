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

import android.content.Context
import app.ouilearn.data.BackupManager
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.GenderHistory
import app.ouilearn.data.IdUpdater
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.sound.Sounds
import app.ouilearn.speech.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppContainer(val context: Context) {
    val database = OuiDatabase.create(context)
    val settings = SettingsRepository(context)
    val deck = DeckRepository(context, database, settings)
    val study = StudyRepository(database)
    val stats = StatsRepository(database, settings)
    val speaker = Speaker(context)
    val sounds = Sounds(context)
    val triageHistory = TriageHistory(context)
    val genderHistory = GenderHistory(context)
    val lessonProgress = LessonProgress(context)
    val activityProgress = app.ouilearn.data.ActivityProgress(context)
    val conjugationSetup = app.ouilearn.data.ConjugationSetup(context)
    val lastActivity = app.ouilearn.data.LastActivityStore(context)
    val deckReady = MutableStateFlow(false)

    /** For small writes that must finish even when the screen that started them closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Keeps the latest settings warm across Activity recreations (rotation, language switch) so frame 1 isn't blank. */
    val settingsState: StateFlow<app.ouilearn.data.Settings?> = settings.settings.stateIn(scope, SharingStarted.Eagerly, null)
    val backups = BackupManager(context.contentResolver, database, deck, settings, versionName(context), deckReady, lessonProgress, genderHistory, activityProgress)

    /** Moves progress from renamed content IDs to their current ones; see [IdUpdater]. */
    val ids = IdUpdater(database, settings, lessonProgress, genderHistory, triageHistory, activityProgress, deck::idChanges)

    init {
        // Sounds load as soon as they are turned on, so even the first one plays on time.
        scope.launch {
            settings.settings.map { it.soundEffects }.distinctUntilChanged().collect { on -> if (on) sounds.prepare() }
        }
    }

    /**
     * Replaces progress with a backup. The sorting history goes too: its undo would put back cards
     * from before the restore.
     */
    suspend fun restore(source: android.net.Uri, password: CharArray?) = replacingData {
        backups.import(source, password)
        // A backup from an older version can use IDs that have been renamed since.
        ids.update()
        triageHistory.clear()
        lastActivity.clear()
    }

    /** Back to a fresh install. The caller restarts the activity so setup runs again. */
    suspend fun resetEverything() = replacingData {
        backups.reset()
        triageHistory.clear()
        lastActivity.clear()
        conjugationSetup.clear()
    }

    private val replacing = Mutex()

    /** Serializes backups against restore and reset so a backup never reads a half-replaced database. */
    suspend fun <T> withDataLock(block: suspend () -> T): T = replacing.withLock { block() }

    /**
     * Runs a restore or reset in the app's scope, one at a time. Leaving Settings halfway would
     * otherwise stop it after the cards were replaced but before the lesson scores and settings.
     */
    private suspend fun replacingData(block: suspend () -> Unit) {
        scope.async { replacing.withLock { block() } }.await()
    }

    private fun versionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
}
