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

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The learner's settings, in a DataStore of preferences. The store is handed in, so this class
 * needs nothing from Android: on Android it is [settingsStore], elsewhere a file the platform picks.
 */
class SettingsRepository(private val store: DataStore<Preferences>, private val saver: Saver = Saver.Once) {

    // Every read and write goes through Settings.sanitized, so a value from an older version, a
    // damaged file or a slider bug can't reach the scheduler or the layout out of range.
    val settings: Flow<Settings> = store.data.map(::read)

    suspend fun current(): Settings = settings.first()

    /** The settings for a page that must show even when they can't be read: the defaults then. */
    suspend fun currentOrDefaults(): Settings = try {
        current()
    } catch (_: IOException) {
        Settings()
    }

    /**
     * Saves a choice the learner made. It finishes even when the screen that asked for it closes, so a
     * change made just before leaving sticks, and one that can't be saved is kept and tried again.
     */
    suspend fun update(transform: (Settings) -> Settings) = saver.save { edit(transform) }

    /**
     * Saves what the app notes for itself, such as the decks it installed. It fails at once when it
     * can't be saved: the step it belongs to runs again later, and must not keep the app waiting.
     */
    suspend fun record(transform: (Settings) -> Settings) = withContext(NonCancellable) { edit(transform) }

    private suspend fun edit(transform: (Settings) -> Settings) {
        store.edit { prefs -> write(prefs, transform(read(prefs)).sanitized()) }
    }

    suspend fun export(): Map<String, String> {
        // A retired key is only dropped from the store on the next write, so it is left out here too.
        val left = RETIRED + DEVICE_SETTINGS.map { it.name }
        return store.data.first().asMap()
            .filterKeys { it.name !in left }
            .mapKeys { it.key.name }
            .mapValues { (_, value) -> if (value is Set<*>) value.joinToString(",") else value.toString() }
    }

    /** Takes the settings of a backup. What it doesn't have goes to its default, except what belongs to this device. */
    suspend fun import(values: Map<String, String>) = update { current ->
        val start = DEVICE_SETTINGS.fold(startingFrom(setUp = true)) { settings, stored -> stored.carry(current, settings) }
        STORED_SETTINGS.fold(start) { settings, stored -> stored.read(values, settings) }.copy(onboarded = true, tutorialSeen = true)
    }

    /** Back to a fresh install: setup runs again. Deck versions stay, since the decks are still installed. */
    suspend fun reset() {
        update { Settings(deckVersions = it.deckVersions) }
    }

    private fun read(stored: Preferences): Settings =
        ALL.fold(startingFrom(setUp = stored[ONBOARDED] == true)) { settings, setting -> setting.read(stored, settings) }.sanitized()

    private fun write(stored: MutablePreferences, settings: Settings) {
        ALL.forEach { it.write(settings, stored) }
        // Settings that no longer exist leave the store, so backups stop carrying them.
        RETIRED.forEach { stored.remove(booleanPreferencesKey(it)) }
    }

    /**
     * The settings before anything stored is read. Typing the article is on for a new learner, and off for
     * someone who [setUp] the app before that setting existed, so they keep typing as they did. In the same
     * way Today's page for the first days is only for someone who started with it, and the page about what
     * moved in 2.0.0 for someone who didn't. Whether new words wait after a break is asked rather than decided.
     */
    private fun startingFrom(setUp: Boolean) = Settings(
        genderWhenTyping = !setUp,
        firstDays = !setUp,
        movedSeen = !setUp,
        newWaitAfterBreak = if (setUp) null else true,
    )

    companion object {
        /**
         * Keys of settings that were taken out. Old backups may still hold them, so a key here is never
         * used again for something else (docs/DATA.md). advanced_settings: the "Show advanced settings"
         * switch, before 0.4.0 showed every setting.
         */
        val RETIRED = setOf("advanced_settings")

        private val ALL = STORED_SETTINGS + DEVICE_SETTINGS
        private val ONBOARDED = booleanPreferencesKey("onboarded")
    }
}
