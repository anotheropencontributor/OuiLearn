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
import androidx.datastore.preferences.core.Preferences
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The copy of progress that is saved before a restore, and the way back to it. */
class RestoreCopiesTest {
    private val folder = tempDir()
    private val apps = ArrayList<AppData>()
    private var noRoomForSettings = false

    @After
    fun tearDown() {
        noRoomForSettings = false
        apps.forEach { app ->
            runBlocking { app.quit() }
            app.database.close()
        }
        appClock = Clock.System
    }

    private inner class Store(private val store: DataStore<Preferences> = testSettingsStore()) : DataStore<Preferences> by store {
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            if (noRoomForSettings) throw IOException("No space left on device")
            return store.updateData(transform)
        }
    }

    private fun app(copies: File = folder) = AppData(
        database = memoryDatabase(),
        settingsStore = Store(),
        assets = object : AssetLoader {
            override fun read(path: String) = when (path) {
                "deck/ids.json" -> """{"format": 1}"""
                "deck/differences.json" -> """{"differences": []}"""
                else -> error("No $path here")
            }
        },
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(tempDir(), "$name.json").path) },
        log = { _, _ -> },
        databaseFile = DatabaseFile(File(folder, OuiDatabase.NAME).path, copies.path),
    ).also {
        it.deckReady.value = true
        apps += it
    }

    /** Studies a word of their own. */
    private suspend fun AppData.learn(term: String): String {
        val id = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = term, en = listOf("to $term")))
        study.grade(database.cards().forEntry(id).first { it.direction == Direction.Recognition }, Rating.Good, Settings(), durationMs = 900)
        return id
    }

    private suspend fun AppData.terms() = deck.own.all().map { it.term }.toSet()

    private suspend fun AppData.backup(name: String): String = File(folder, name).path.also { backups.export(it, null) }

    private fun files() = folder.list().orEmpty().filter { it.startsWith("ouilearn-before-restore-") }

    @Test
    fun aRestoreCanBeGoneBackOnAndSoCanThat() = runBlocking {
        val other = app()
        other.learn("chanter")
        other.settings.update { it.copy(dailyGoal = 50) }
        val backup = other.backup("other.ouilearn")

        val app = app()
        val id = app.learn("parler")
        app.learn("danser")
        app.settings.update { it.copy(dailyGoal = 15, compressBackups = false) }
        app.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        val card = app.database.cards().forEntry(id)
        val reviews = app.database.reviews().all().size
        app.restore(backup, null)
        assertEquals(setOf("chanter"), app.terms())
        val before = app.restoreCopies.value.single()
        assertEquals(2, before.words)

        aLaterTime()
        app.deck.notes.add("Cours", "after the restore")
        assertEquals(1, app.goBack(before))
        assertEquals(setOf("parler", "danser"), app.terms())
        assertEquals(card, app.database.cards().forEntry(id))
        assertEquals(reviews, app.database.reviews().all().size)
        assertEquals(setOf("a1-greetings"), app.lessonProgress.passed)
        assertEquals(15, app.settings.current().dailyGoal)

        // What was there until then is a copy as well, and the next start finds both.
        val copies = app.restoreCopies.value
        assertEquals(listOf(1, 2), copies.map { it.words })
        assertEquals(copies, RestoreCopies(folder.path).all.value)
        app.goBack(copies.first())
        assertEquals(setOf("chanter"), app.terms())
        assertEquals(50, app.settings.current().dailyGoal)
    }

    @Test
    fun nothingIsCopiedDuringSetupWithoutProgress() = runBlocking {
        val other = app()
        other.learn("chanter")
        val app = app()
        app.restore(other.backup("other.ouilearn"), null)
        assertEquals(setOf("chanter"), app.terms())
        assertEquals(emptyList<String>(), files())
    }

    @Test
    fun settingsAloneCanBeGoneBackTo() = runBlocking {
        val other = app()
        other.learn("chanter")
        val app = app()
        app.settings.update { it.copy(onboarded = true, dailyGoal = 15) }
        app.restore(other.backup("other.ouilearn"), null)
        assertEquals(Settings().dailyGoal, app.settings.current().dailyGoal)
        val before = app.restoreCopies.value.single()
        assertEquals(0, before.words)
        app.goBack(before)
        assertEquals(15, app.settings.current().dailyGoal)
        assertEquals(emptySet<String>(), app.terms())
    }

    @Test
    fun aRestoreThatDoesntHappenLeavesNoCopy() = runBlocking {
        val app = app()
        app.learn("parler")
        val none = File(folder, "none.ouilearn").apply { writeText("not a backup") }
        assertTrue(runCatching { app.restore(none.path, null) }.exceptionOrNull() is BackupException)
        val locked = File(folder, "locked.ouilearn").path
        app.backups.export(locked, "bonjour".toCharArray())
        assertTrue(runCatching { app.restore(locked, "bonsoir".toCharArray()) }.exceptionOrNull() is BackupException.WrongPassword)
        assertEquals(emptyList<String>(), files())

        val backup = app.backup("mine.ouilearn")
        app.learn("danser")
        noRoomForSettings = true
        assertTrue(runCatching { app.restore(backup, null) }.exceptionOrNull() is RestoreNotSavedException)
        assertEquals(setOf("parler", "danser"), app.terms())
        assertEquals(emptyList<String>(), files())
        assertEquals(emptyList<RestoreCopy>(), app.restoreCopies.value)
    }

    @Test
    fun aRestoreWaitsForTheLearnerWhenTheCopyCantBeSaved() = runBlocking {
        // A file where the folder should be takes no copy.
        val app = app(copies = File(folder, "taken").apply { writeText("") })
        app.learn("parler")
        val backup = app.backup("mine.ouilearn")
        app.learn("danser")
        assertTrue(runCatching { app.restore(backup, null) }.exceptionOrNull() is CopyNotSavedException)
        assertEquals(setOf("parler", "danser"), app.terms())
        assertEquals(2, app.database.reviews().all().size)

        app.restore(backup, null, withoutCopy = true)
        assertEquals(setOf("parler"), app.terms())
    }

    /** With a fault that isn't about room, each try leaves its copy, and they mustn't pile up. */
    @Test
    fun triesThatFailDontPileUpCopies() = runBlocking {
        val app = app()
        app.learn("parler")
        val backup = app.backup("mine.ouilearn")
        app.learn("danser")
        app.database.useWriterConnection { it.usePrepared("CREATE TRIGGER broken BEFORE DELETE ON reviews BEGIN SELECT RAISE(ABORT, 'broken'); END") { row -> row.step() } }
        repeat(RestoreCopies.KEEP + 2) {
            assertTrue(runCatching { app.restore(backup, null) }.exceptionOrNull() is SQLiteException)
            aLaterTime()
        }
        assertEquals(setOf("parler", "danser"), app.terms())
        assertEquals(RestoreCopies.KEEP, app.restoreCopies.value.size)
        assertEquals(RestoreCopies.KEEP, files().size)
    }

    /** What waits for room is dropped by a restore, and isn't in the copy either. */
    @Test
    fun aCopyWithoutTheLatestChangesDoesntCount() = runBlocking {
        val app = app()
        app.learn("parler")
        val backup = app.backup("mine.ouilearn")
        noRoomForSettings = true
        val waiting = app.scope.async { app.settings.update { it.copy(dailyGoal = 50) } }
        withTimeout(30_000) { app.unsaved.first { it } }
        assertTrue(runCatching { app.restore(backup, null) }.exceptionOrNull() is CopyNotSavedException)
        assertEquals(emptyList<String>(), files())
        noRoomForSettings = false
        assertTrue(app.retryUnsaved())
        waiting.await()
        assertEquals(50, app.settings.current().dailyGoal)
    }

    @Test
    fun aResetDeletesTheCopies() = runBlocking {
        val app = app()
        app.learn("parler")
        app.restore(app.backup("mine.ouilearn"), null)
        assertEquals(1, files().size)
        app.resetEverything()
        assertEquals(emptyList<String>(), files())
        assertEquals(emptyList<RestoreCopy>(), app.restoreCopies.value)
    }

    private fun setClock(day: Int, hour: Int) {
        val now = LocalDateTime.of(2026, 12, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        appClock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(now)
        }
    }

    private fun RestoreCopies.make(day: Int, hour: Int) {
        setClock(day, hour)
        thin(save(day * 100 + hour, byteArrayOf(1)))
    }

    private val RestoreCopies.left get() = all.value.map { it.words }

    @Test
    fun theFirstCopyOfADayStaysLongest() {
        val copies = RestoreCopies(folder.path)
        for (hour in 9..18) copies.make(day = 1, hour)
        assertEquals(listOf(118, 117, 116, 115, 109), copies.left)
        for (day in 2..4) copies.make(day, hour = 9)
        assertEquals(listOf(409, 309, 209, 118, 109), copies.left)
        copies.make(day = 5, hour = 9)
        assertEquals(listOf(509, 409, 309, 209, 109), copies.left)
        copies.make(day = 6, hour = 9)
        assertEquals(listOf(609, 509, 409, 309, 209), copies.left)
        // With the clock set back, the newest copy looks like the oldest, and is still the one to keep.
        copies.make(day = 1, hour = 9)
        assertEquals(listOf(609, 509, 409, 309, 109), copies.left)
    }

    @Test
    fun aCopyThatWasCutShortIsNoCopy() {
        File(folder, "ouilearn-before-restore-1700-3.ouilearn.tmp").writeText("ha")
        File(folder, "ouilearn-before-restore-x.ouilearn").writeText("")
        val copies = RestoreCopies(folder.path)
        assertEquals(emptyList<RestoreCopy>(), copies.all.value)
        val copy = copies.save(4, byteArrayOf(1, 2))
        assertEquals(listOf(copy), copies.all.value)
        assertEquals(listOf<Byte>(1, 2), copies.open(copy).toList())
        assertTrue(files().none { it.endsWith(".tmp") })
    }
}
