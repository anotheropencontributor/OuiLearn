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

import androidx.datastore.core.IOException
import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Opening the learner's data on a device with no room left, and again once there is some. */
class DeviceFullTest {
    private val folder = tempDir()
    private val settings = testSettingsStore()
    private val file = DatabaseFile(File(folder, OuiDatabase.NAME).path, folder.path)
    private var full = false

    /** The first page of a new database is as far as this one gets while the device is [full]. */
    private val driver = object : SQLiteDriver {
        override fun open(fileName: String): SQLiteConnection =
            BundledSQLiteDriver().open(fileName).also { if (full) it.execSQL("PRAGMA max_page_count = 1") }
    }

    private fun open(beforeLoad: suspend () -> Unit = {}) = AppData(
        database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(File(folder, OuiDatabase.NAME).path))
            .setDriver(driver)
            .setQueryCoroutineContext(Dispatchers.IO)
            .build(),
        settingsStore = settings,
        assets = SourceAssets(),
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { _, _ -> },
        beforeLoad = beforeLoad,
    )

    private suspend fun AppData.close() {
        quit()
        database.close()
    }

    @Test
    fun theSameFilesOpenOnceThereIsRoom() = runBlocking<Unit> {
        full = true
        repeat(3) { assertEquals(Opening.Full, openData(file, { 0 }) { open() }) }
        full = false
        val data = (openData(file, { 0 }) { open() } as Opening.Opened).data
        data.settings.update { it.copy(newPerDay = 3) }
        assertEquals(3, data.settings.current().newPerDay)
        data.close()
    }

    @Test
    fun aFailureBetweenTwoStartsLosesNothing() = runBlocking<Unit> {
        open().apply {
            database.notes().upsert(listOf(NoteEntity("chat", "à revoir", 1700)))
            close()
        }
        // As when older files can't be copied in for want of room.
        assertEquals(Opening.Full, openData(file, { 0 }) { open(beforeLoad = { throw IOException("No space left on device") }) })
        open().apply {
            assertEquals("à revoir", database.notes().all().single().text)
            close()
        }
    }

    /** Room for some of the words isn't enough for a first start, and an update asks for less. */
    @Test
    fun aFirstStartAsksForRoomForAllTheWords() = runBlocking<Unit> {
        var opened = 0
        fun start(freeSpace: Long) = (openData(file, { freeSpace }) { ++opened } as? Opening.Opened)?.data
        assertNull(start(12_000_000))
        assertEquals(0, opened)
        assertEquals(1, start(FIRST_SPACE_NEEDED_MB * 1_000_000L))
        // A place that can't tell.
        assertEquals(2, start(0))
        File(folder, OuiDatabase.NAME).writeText("a database")
        assertEquals(3, start(12_000_000))
    }

    @Test
    fun anyOtherFailureIsThrown() {
        val mistake = runCatching { openData(file, { 0 }) { open(beforeLoad = { error("a mistake") }) } }
        assertEquals("a mistake", mistake.exceptionOrNull()?.message)
        val denied = runCatching { openData(file, { 5_000_000_000 }) { open(beforeLoad = { throw IOException("Permission denied") }) } }
        assertEquals("Permission denied", denied.exceptionOrNull()?.message)
    }

    @Test
    fun aFullDeviceIsToldFromOtherTroubleWithTheStorage() {
        val sqliteFull = SQLiteException("Error code: 13, message: database or disk is full")
        assertTrue(isDeviceFull(sqliteFull, Long.MAX_VALUE))
        assertTrue(isDeviceFull(IllegalStateException("Could not open", sqliteFull), Long.MAX_VALUE))
        // SQLite's shared-memory file doesn't fit: code 4874, as measured with under 32 KB left.
        val noSharedMemory = SQLiteException("Error code: 4874, message: disk I/O error")
        assertTrue(isDeviceFull(noSharedMemory, 20_000))
        assertFalse(isDeviceFull(noSharedMemory, 5_000_000_000))
        // An update from before 1.1.0 that runs out of room halfway, as measured with 32 to 300 KB left.
        val takenBack = SQLiteException("Error code: 1, message: cannot rollback - no transaction is active")
        assertTrue(isDeviceFull(takenBack, 300_000))
        assertFalse(isDeviceFull(takenBack, 5_000_000_000))
        assertFalse(isDeviceFull(SQLiteException("Error code: 11, message: database disk image is malformed"), 0))
        assertFalse(isDeviceFull(CancellationException("stopped", sqliteFull), 0))
    }
}
