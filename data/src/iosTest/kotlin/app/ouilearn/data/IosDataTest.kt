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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.data.db.OuiDatabase
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.isoDayNumber
import okio.Path.Companion.toPath
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

/**
 * The data layer on iOS: Room on the bundled SQLite, DataStore and the JSON preference files, with
 * the app's real decks installed through [AppData], as the iOS app does on its first start.
 */
class IosDataTest {
    private val folder = (NSTemporaryDirectory() + "ouilearn-" + NSUUID().UUIDString).also {
        // As the app makes its folder before opening anything: SQLite doesn't create folders.
        NSFileManager.defaultManager.createDirectoryAtPath(it, withIntermediateDirectories = true, attributes = null, error = null)
    }
    private val data = AppData(
        database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>("$folder/${OuiDatabase.NAME}"))
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build(),
        settingsStore = PreferenceDataStoreFactory.createWithPath(produceFile = { "$folder/settings.preferences_pb".toPath() }),
        assets = object : AssetLoader {
            override fun read(path: String): String =
                checkNotNull(NSString.stringWithContentsOfFile("$TEST_ASSETS/$path", NSUTF8StringEncoding, null)) { "missing $path" }
        },
        files = object : DocumentFiles<String> {
            override fun readStart(file: String, limit: Int): ByteArray = error("not used")

            override fun write(file: String, bytes: ByteArray) = error("not used")
        },
        versionName = "test",
        store = { name -> FileKeyValueStore("$folder/$name.json") },
        log = { message, cause -> throw IllegalStateException("$message: $cause") },
    )

    @AfterTest
    fun tearDown() {
        runBlocking {
            data.finish()
            // Room closes a database that is still being read, and SQLite then crashes.
            data.scope.coroutineContext.job.cancelAndJoin()
        }
        data.database.close()
        NSFileManager.defaultManager.removeItemAtPath(folder, null)
    }

    @Test
    fun theDecksInstallAndProgressIsKept() = runBlocking {
        data.settings.update { it.copy(lessonCards = true) }
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        data.start().join()
        assertTrue(data.deckReady.value)
        assertTrue(data.database.cards().forEntry("ls-a1-greetings-bonjour-madame").any { it.priority > 0 })
        assertTrue(data.settings.current().lessonCards)
    }

    @Test
    fun preferenceFilesKeepTheirValues() {
        data.lastActivity.record(ActivityKind.Lesson, "a1-cafe")
        val again = LastActivityStore(FileKeyValueStore("$folder/${AppData.LAST_ACTIVITY}.json"))
        assertEquals(LastActivity(ActivityKind.Lesson, "a1-cafe"), again.current.value)
        data.lastActivity.clear()
        assertNull(LastActivityStore(FileKeyValueStore("$folder/${AppData.LAST_ACTIVITY}.json")).current.value)
    }

    @Test
    fun aCopyOfProgressIsWrittenWhole() {
        val place = "$folder/copies"
        val bytes = ByteArray(300_000) { (it * 31).toByte() }
        val copies = RestoreCopies(place)
        writeTextFile("$place/${RestoreCopies.PREFIX}1700-3${RestoreCopies.EXTENSION}.tmp", "ha")
        val copy = copies.save(4, bytes)
        assertEquals(listOf(copy.file), filesIn(place))
        assertContentEquals(bytes, RestoreCopies(place).open(copy))
        writeFile("$place/${copy.file}", byteArrayOf(1, 2))
        assertContentEquals(byteArrayOf(1, 2), copies.open(copy))
        // A file where the folder should be takes none.
        assertFails { writeFile("$place/${copy.file}/more", bytes) }
        copies.clear()
        assertEquals(emptyList(), filesIn(place))
    }

    @Test
    fun theWeekStartsOnARealDay() {
        assertTrue(firstDayOfWeek().isoDayNumber in 1..7)
    }
}
