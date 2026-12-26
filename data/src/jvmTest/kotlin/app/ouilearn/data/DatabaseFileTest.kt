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

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A database that can't be read any more: it is never deleted, and the learner can go on without it. */
class DatabaseFileTest {
    private val folder = tempDir()
    private val kept = File(folder, "kept").apply { mkdirs() }
    private val settings = testSettingsStore()
    private val path = File(folder, OuiDatabase.NAME)
    private val file = DatabaseFile(path.path, kept.path)

    private fun open(): Opening<AppData> = openData(file, { 0 }) {
        AppData(
            database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path.path))
                .setDriver(OwnDriver(BundledSQLiteDriver(), file::suspect))
                .setQueryCoroutineContext(Dispatchers.IO)
                .build(),
            settingsStore = settings,
            assets = SourceAssets(),
            files = PathFiles,
            versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
            log = { _, _ -> },
            databaseFile = file,
        )
    }

    private val Opening<AppData>.data get() = (this as Opening.Opened).data

    private suspend fun AppData.close() {
        quit()
        database.close()
    }

    /** A learner with a note, and all their changes in the one file. */
    private suspend fun learner(note: String = "à revoir") = open().data.apply {
        start().join()
        database.notes().upsert(listOf(NoteEntity("chat", note, 1700)))
        close()
    }

    private fun overwrite(from: Long, bytes: Int) = RandomAccessFile(path, "rw").use {
        it.seek(from)
        it.write(ByteArray(bytes) { n -> (n * 31 + 7).toByte() })
    }

    private fun keptNames() = kept.list().orEmpty().sorted()

    /** The files this process has open in [folder]. Windows would move none of them. */
    private fun openFiles(): List<Path> = File("/proc/self/fd").listFiles().orEmpty()
        .mapNotNull { runCatching { Files.readSymbolicLink(it.toPath()) }.getOrNull() }
        .filter { it.startsWith(folder.toPath()) && it.parent == folder.toPath() && it.fileName.toString().startsWith(OuiDatabase.NAME) }

    @Test
    fun aDamagedDatabaseStaysUntilTheLearnerGoesOnWithoutIt() = runBlocking<Unit> {
        learner()
        overwrite(0, 4096)
        val damaged = path.readBytes()
        repeat(3) { assertEquals(Opening.Damaged, open()) }
        assertArrayEquals(damaged, path.readBytes())
        assertEquals(emptyList<String>(), keptNames().filter { it.endsWith(".db") })
        assertEquals(emptyList<Path>(), openFiles())

        val data = file.replace(::open).data
        val name = keptNames().single()
        assertTrue(name, Regex("""ouilearn-damaged-\d{4}-\d\d-\d\d\.db""").matches(name))
        assertArrayEquals(damaged, File(kept, name).readBytes())
        assertEquals(emptyList<NoteEntity>(), data.database.notes().all())
        data.start().join()
        assertTrue(data.database.cards().count() > 0)
        data.close()
    }

    /** The start of the file is whole, so it opens, and the fault shows once a card is read. */
    @Test
    fun damageFoundInUseIsLookedForAtTheNextStart() = runBlocking<Unit> {
        learner()
        overwrite(path.length() / 4, (path.length() / 2).toInt())
        val data = open().data
        assertFalse(file.suspected)
        assertTrue(isDamaged(runCatching { data.database.cards().all() }.exceptionOrNull()!!))
        assertTrue(file.suspected)
        data.close()

        repeat(2) { assertEquals(Opening.Damaged, open()) }
        assertEquals(emptyList<Path>(), openFiles())
        file.replace(::open).data.close()
        assertFalse(file.suspected)
        assertEquals(1, keptNames().size)
    }

    @Test
    fun aDatabaseThatIsWholeAfterAllOpensAndIsNotSetAside() = runBlocking<Unit> {
        learner()
        file.suspect()
        val data = file.replace(::open).data
        assertEquals("à revoir", data.database.notes().all().single().text)
        assertFalse(file.suspected)
        assertEquals(emptyList<String>(), keptNames())
        data.close()
    }

    @Test
    fun aSecondOneTheSameDayGetsANameOfItsOwnAndAResetDeletesBoth() = runBlocking<Unit> {
        repeat(2) {
            learner("note $it")
            overwrite(0, 4096)
            file.replace(::open).data.close()
        }
        val day = LocalDate.fromEpochDays(todayEpochDay())
        assertEquals(listOf("ouilearn-damaged-$day-2.db", "ouilearn-damaged-$day.db"), keptNames())
        val data = open().data
        data.start().join()
        data.resetEverything()
        assertEquals(emptyList<String>(), keptNames())
        data.close()
    }

    /** The log holds the last changes. It goes first, so a start in between must not open what is left without it. */
    @Test
    fun aMoveThatWasCutShortIsFinishedByTheNextStart() {
        path.writeText("the database")
        File(path.path + "-wal").writeText("its log")
        File(path.path + "-shm").writeText("shared")
        // A folder stands where the database should go, so only the log can be moved.
        val day = LocalDate(2026, 12, 26)
        val target = File(kept, "ouilearn-damaged-2026-12-26.db")
        val blocked = DatabaseFile(path.path, kept.path)
        File(kept, "damage-moving").writeText(target.name)
        target.mkdirs()
        assertFalse(blocked.setAside(day))
        assertEquals(Opening.Damaged, openData(blocked, { 0 }) { error("opened without its log") })
        assertTrue(path.exists())

        assertTrue(target.delete())
        assertEquals("new", (openData(blocked, { 0 }) { "new" } as Opening.Opened).data)
        assertFalse(path.exists() || File(path.path + "-shm").exists())
        assertEquals(listOf(target.name, target.name + "-wal"), keptNames())
        assertEquals("its log", File(kept, target.name + "-wal").readText())
    }

    @Test
    fun aLockedDatabaseIsNotADamagedOne() {
        for (code in listOf(5, 6, 8, 10, 13, 14)) assertFalse(isDamaged(androidx.sqlite.SQLiteException("Error code: $code, message: x")))
        for (message in listOf("Error code: 11, message: x", "Error code: 267, message: x", "Error code: 26, message: x", "file is not a database (code 26 SQLITE_NOTADB)")) {
            assertTrue(message, isDamaged(IllegalStateException("Could not open", androidx.sqlite.SQLiteException(message))))
        }
    }

    /** The backups made from the lost database are all that is left of it. */
    @Test
    fun aNewDatabaseNeverPushesOutTheBackupsOfTheOldOne() = runBlocking<Unit> {
        learner()
        var tag = ""
        open().data.apply {
            this.settings.backedUp(1)
            tag = this.settings.autoBackupTag()
            start().join()
            assertEquals(tag, this.settings.autoBackupTag())
            close()
        }
        val names = (10..16).map { AutoBackupSchedule.fileName(LocalDate(2026, 12, it), tag = tag) } +
            (1..7).map { AutoBackupSchedule.fileName(LocalDate(2026, 12, it)) }
        overwrite(0, 4096)
        val data = file.replace(::open).data
        data.start().join()
        val fresh = data.settings.autoBackupTag()
        assertNotEquals(tag, fresh)
        val later = (17..30).map { AutoBackupSchedule.fileName(LocalDate(2026, 12, it), tag = fresh) }
        for (n in later.indices) {
            val outdated = AutoBackupSchedule.outdated(names + later.take(n + 1), LocalDate(2026, 12, 17 + n), tag = fresh)
            assertEquals(emptySet<String>(), outdated.toSet() - later.toSet())
        }
        data.close()
        // Only once, or each start would leave another seven files behind.
        open().data.apply {
            start().join()
            assertEquals(fresh, this.settings.autoBackupTag())
            close()
        }
    }
}
