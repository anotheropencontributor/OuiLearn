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
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlin.concurrent.Volatile
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The learner's settings, in a DataStore of preferences. The store is handed in, so this class
 * needs nothing from Android: on Android it is [settingsStore], elsewhere a file the platform picks.
 */
class SettingsRepository(private val store: DataStore<Preferences>, private val saver: Saver = Saver.Once) {

    // Windows refuses to open the file in the moment a change replaces it, or while another program
    // holds it, so a read that fails is tried again before it counts as one that can't be done.
    private val stored: Flow<Preferences> = flow {
        var failed = 0
        emitAll(
            store.data.onEach { failed = 0 }.retryWhen { cause, _ ->
                (cause is IOException && failed++ < READS_AGAIN).also { if (it) delay(BETWEEN_READS) }
            },
        )
    }

    // Every read and write goes through Settings.sanitized, so a value from an older version, a
    // damaged file or a slider bug can't reach the scheduler or the layout out of range.
    val settings: Flow<Settings> = stored.map(::lastRead)

    /**
     * The settings that counts of cards and progress go by ([Settings.counted]), and a new value only
     * when one of those changes. The start and the end of a restore bring one too, as the cards are
     * replaced in between.
     */
    val counted: Flow<Settings> = stored.map { lastRead(it).counted() to (RESTORING in it) }.distinctUntilChanged().map { it.first }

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

    /** Notes that an automatic backup was written. It is a good one even if a full device can't keep the note. */
    suspend fun backedUp(at: Long) {
        try {
            record { it.copy(lastAutoBackup = at) }
        } catch (e: Exception) {
            if (!ProgressWriter.isStorageFailure(e)) throw e
        }
    }

    /**
     * The tag in the names of this device's automatic backups, made when it is first asked for. It is
     * empty when a full device can't keep a new one: one made at each backup would leave a file a day behind.
     */
    suspend fun autoBackupTag(): String {
        try {
            // Files without a tag can only be this device's own if it has made a backup before.
            record { if (it.autoBackupTag.isEmpty()) it.copy(autoBackupTag = AutoBackupSchedule.newTag(alone = it.lastAutoBackup == 0L)) else it }
        } catch (e: Exception) {
            if (!ProgressWriter.isStorageFailure(e)) throw e
        }
        return current().autoBackupTag
    }

    /**
     * With no decks in a database that had them before, the learner's progress is gone from it, or a part of
     * it: the file was damaged, or deleted. The automatic backups made from it may be all that is left of
     * that, so the next ones get a new tag and none of those is replaced or deleted.
     */
    internal suspend fun keepBackupsSoFar() = record {
        if (it.deckVersions.isEmpty()) it else it.copy(autoBackupTag = AutoBackupSchedule.newTag(alone = true))
    }

    private suspend fun edit(transform: (Settings) -> Settings) {
        store.edit { prefs -> write(prefs, transform(read(prefs)).sanitized()) }
    }

    suspend fun export(): Map<String, String> {
        // A retired key is only dropped from the store on the next write, so it is left out here too.
        val left = RETIRED + RESTORING.name + SENTENCES_OUT.name + DEVICE_SETTINGS.map { it.name }
        return stored.first().asMap()
            .filterKeys { it.name !in left }
            .mapKeys { it.key.name }
            .mapValues { (_, value) -> if (value is Set<*>) value.joinToString(",") else value.toString() }
    }

    /**
     * Keeps a backup's settings beside the learner's while [restore] replaces the cards, which are in the
     * database. The app can be closed between the two, and [finishRestore] then takes them on the next start.
     * It also keeps the version of the lesson sentences, which the restore forgets just before its cards are saved.
     */
    suspend fun prepareRestore(
        restore: Long,
        values: Map<String, String>,
        trainers: Map<String, Map<String, String>>? = null,
        sentencesOut: Collection<String> = emptyList(),
    ): Unit = withContext(NonCancellable) {
        store.edit {
            it[RESTORING] = Json.encodeToString(Restoring(restore, values, trainers, read(it).deckVersions[DeckRepository.SENTENCES_DECK]))
            if (sentencesOut.isEmpty()) it.remove(SENTENCES_OUT) else it[SENTENCES_OUT] = sentencesOut.toSet()
        }
    }

    /**
     * The sentences that the backup restored last leaves out of the cards. They are kept until the other
     * sentences of its lessons are in, which can be on a later start.
     */
    internal suspend fun sentencesOut(): Set<String> = stored.first()[SENTENCES_OUT].orEmpty()

    internal suspend fun forgetSentencesOut() {
        if (SENTENCES_OUT in stored.first()) withContext(NonCancellable) { store.edit { it.remove(SENTENCES_OUT) } }
    }

    /** Whether a restore began and its settings aren't taken yet, or it failed. */
    suspend fun isRestoring(): Boolean = RESTORING in stored.first()

    /** Whether the cards here are those of the restore [restored], and its settings aren't taken yet. */
    internal suspend fun waitsFor(restored: Long): Boolean = stored.first()[RESTORING]?.let(::restoring)?.restore == restored

    /**
     * Ends a restore that was cut short. Its settings are taken when its cards are here, so when it is
     * [restored], the last restore the database holds. Otherwise the cards never changed, and the
     * settings stay too. Returns whether they were taken.
     * [trainers] is given what its backup says of the trainers, which are kept elsewhere. It comes first,
     * so closing the app in between only does it twice.
     */
    suspend fun finishRestore(restored: Long?, trainers: (Map<String, Map<String, String>>?) -> Unit = {}): Boolean = withContext(NonCancellable) {
        var taken = false
        stored.first()[RESTORING]?.let(::restoring)?.takeIf { it.restore == restored }?.let { trainers(it.trainers) }
        store.edit { prefs ->
            val waiting = prefs[RESTORING]?.let(::restoring)
            taken = waiting != null && waiting.restore == restored
            if (waiting != null && taken) {
                take(prefs, waiting.settings)
            } else {
                leave(prefs, waiting)
            }
        }
        taken
    }

    /** Forgets [restore], which failed before its cards were in. */
    internal suspend fun restoreFailed(restore: Long): Unit = withContext(NonCancellable) {
        store.edit { prefs -> prefs[RESTORING]?.let(::restoring)?.takeIf { it.restore == restore }?.let { leave(prefs, it) } }
    }

    /**
     * Leaves the settings as they are after a restore that never came to its cards: what it leaves out isn't out here.
     * The lesson sentences get their version back. Without it they would be installed anew, and those the
     * learner took out would come back.
     */
    private fun leave(stored: MutablePreferences, waiting: Restoring?) {
        if (waiting != null) stored.remove(SENTENCES_OUT)
        waiting?.sentences?.let { version ->
            write(stored, read(stored).let { it.copy(deckVersions = mapOf(DeckRepository.SENTENCES_DECK to version) + it.deckVersions) })
        }
        stored.remove(RESTORING)
    }

    private fun restoring(stored: String): Restoring? = try {
        Json.decodeFromString<Restoring>(stored)
    } catch (_: SerializationException) {
        null
    }

    /** Takes the settings of a backup. What it doesn't have goes to its default, except what belongs to this device. */
    suspend fun import(values: Map<String, String>): Unit = saver.save { store.edit { take(it, values) } }

    private fun take(stored: MutablePreferences, values: Map<String, String>) {
        val current = read(stored)
        val start = DEVICE_SETTINGS.fold(startingFrom(setUp = true)) { settings, setting -> setting.carry(current, settings) }
        val taken = STORED_SETTINGS.fold(start) { settings, setting -> setting.read(values, settings) }.copy(onboarded = true, tutorialSeen = true)
        write(stored, taken.sanitized())
        stored.remove(RESTORING)
    }

    /** Back to a fresh install: setup runs again. Deck versions stay, since the decks are still installed. */
    suspend fun reset() {
        update { Settings(deckVersions = it.deckVersions) }
    }

    /** What was read last, and what from. The store hands the same object to everyone who follows it, and each would read all of it again. */
    @Volatile
    private var last: Pair<Preferences, Settings>? = null

    private fun lastRead(stored: Preferences): Settings {
        last?.let { (from, settings) -> if (from === stored) return settings }
        return read(stored).also { last = stored to it }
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
     * someone who [setUp] the app before that setting existed, so they keep typing as they did. For
     * the same reason their texts are read as fast as before. Today's page for the first days is only for
     * someone who started with it, and the page about what moved in 2.0.0 for someone who didn't. Whether new
     * words wait after a break is asked rather than decided, and the easier words mixed in follow the pace once
     * someone who had the app changes it.
     */
    private fun startingFrom(setUp: Boolean) = Settings(
        genderWhenTyping = !setUp,
        slowerAtFirst = !setUp,
        firstDays = !setUp,
        movedSeen = !setUp,
        newWaitAfterBreak = if (setUp) null else true,
        easierFollowsPace = if (setUp) null else true,
    )

    @Serializable
    private class Restoring(
        val restore: Long,
        val settings: Map<String, String>,
        val trainers: Map<String, Map<String, String>>? = null,
        val sentences: Int? = null,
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

        /** The settings of a backup that is being restored. Neither a setting nor in backups. */
        private val RESTORING = stringPreferencesKey("restoring")

        /** See [sentencesOut]. Neither a setting nor in backups. */
        private val SENTENCES_OUT = stringSetPreferencesKey("restored_sentences_out")

        private const val READS_AGAIN = 4
        private const val BETWEEN_READS = 50L
    }
}
