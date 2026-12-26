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
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.data.db.NewerDatabaseException
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** A database that can't be read any more: it is never deleted, and the learner can go on without it. */
class DatabaseFileTest {
    private val folder = tempDir()
    private val kept = File(folder, "kept").apply { mkdirs() }
    private val settings = testSettingsStore()
    private val path = File(folder, OuiDatabase.NAME)
    private val file = DatabaseFile(path.path, kept.path)

    private fun open(driver: SQLiteDriver = BundledSQLiteDriver()): Opening<AppData> = openData(file, { 0 }) {
        AppData(
            database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path.path))
                .setDriver(OwnDriver(driver, file::suspect, file::checkBeforeUpdate))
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

        val data = file.replace({ 0 }, ::open).data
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
        file.replace({ 0 }, ::open).data.close()
        assertFalse(file.suspected)
        assertEquals(1, keptNames().size)
    }

    @Test
    fun aDatabaseThatIsWholeAfterAllOpensAndIsNotSetAside() = runBlocking<Unit> {
        learner()
        file.suspect()
        val data = file.replace({ 0 }, ::open).data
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
            file.replace({ 0 }, ::open).data.close()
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

    private fun <T> onFile(use: (SQLiteConnection) -> T): T = BundledSQLiteDriver().open(path.path).use(use)

    /** The system kept the note of the move, or the power went before its deletion was saved. */
    @Test
    fun aNoteLeftFromAMoveThatIsDoneDoesNotMoveTheNewDatabase() = runBlocking<Unit> {
        learner()
        overwrite(0, 4096)
        file.replace({ 0 }, ::open).data.close()
        val name = keptNames().single()
        learner("the new one")
        File(kept, "damage-moving").writeText(name)
        val data = open().data
        assertEquals("the new one", data.database.notes().all().single().text)
        assertEquals(listOf(name), keptNames())
        data.close()
    }

    /**
     * The drive gave nothing sensible, and wouldn't move the file either: the learner's choice is noted, and
     * nothing has gone. Once the drive is connected again, the file opens.
     */
    @Test
    fun aFileThatCouldNotBeMovedIsLookedAtAgain() = runBlocking<Unit> {
        learner()
        val whole = path.readBytes()
        overwrite(0, 4096)
        val noted = File(kept, "damage-moving")
        noted.writeText("ouilearn-damaged-2026-12-26.db")
        assertEquals(Opening.Damaged, open())
        assertTrue(path.exists())

        noted.writeText("ouilearn-damaged-2026-12-26.db")
        path.writeBytes(whole)
        val data = open().data
        assertEquals("à revoir", data.database.notes().all().single().text)
        assertEquals(emptyList<String>(), keptNames())
        data.close()
    }

    /** After a power cut, a file that was just written can be empty, or full of zeros on Windows. */
    @Test
    fun aNoteThatNamesNoPlaceMovesNothingAndKeepsNobodyOut() = runBlocking<Unit> {
        learner()
        for (lost in listOf("", "\u0000\u0000\u0000")) {
            File(kept, "damage-moving").writeText(lost)
            val data = open().data
            assertEquals("à revoir", data.database.notes().all().single().text)
            data.close()
        }
        overwrite(0, 4096)
        assertEquals(Opening.Damaged, open())
        file.replace({ 0 }, ::open).data.close()
        assertEquals(1, keptNames().count { it.endsWith(".db") })
        assertFalse(File(kept, "damage-moving").exists())
    }

    /** A note on a bad part of the drive, or one that another program holds. Each read of it fails. */
    private fun unreadableNote() {
        val memory = File("/proc/self/mem")
        assumeTrue(memory.isFile && runCatching { memory.readText() }.isFailure)
        val noted = File(kept, "damage-moving")
        noted.delete()
        Files.createSymbolicLink(noted.toPath(), memory.toPath())
    }

    @Test
    fun aNoteThatCannotBeReadKeepsNobodyOut() = runBlocking<Unit> {
        learner()
        unreadableNote()
        val data = open().data
        assertEquals("à revoir", data.database.notes().all().single().text)
        data.close()

        overwrite(0, 4096)
        assertEquals(Opening.Damaged, open())
        file.replace({ 0 }, ::open).data.close()
        assertEquals(1, keptNames().count { it.endsWith(".db") })
        assertFalse(File(kept, "damage-moving").exists())
    }

    /** The log went, and says by its name where the database belongs. */
    @Test
    fun aMoveThatWasCutShortIsFinishedWithoutItsNote() {
        unreadableNote()
        path.writeText("the database")
        val older = "ouilearn-damaged-2026-12-25.db"
        val name = "ouilearn-damaged-2026-12-26.db"
        for (there in listOf(older, "$older-wal", "$name-wal")) File(kept, there).writeText(there)
        assertEquals("new", (openData(file, { 0 }) { "new" } as Opening.Opened).data)
        assertFalse(path.exists())
        assertEquals("the database", File(kept, name).readText())
        assertEquals(listOf(older, "$older-wal", name, "$name-wal"), keptNames())
    }

    /**
     * An index that leads to a card that isn't there breaks every search through it, and SQLite's quicker
     * check says that all is well. The app would open and fail at the same place each time. The cards are
     * all there, so nothing has to be set aside.
     */
    @Test
    fun anIndexThatLeadsNowhereIsMadeAgain() = runBlocking<Unit> {
        learner()
        val index = "index_cards_state"
        val (root, sql) = onFile { db -> db.prepare("SELECT rootpage, sql FROM sqlite_master WHERE name = '$index'").use { it.step(); it.getLong(0) to it.getText(1) } }
        // Hidden while one card takes the place of another, the index doesn't hear of it.
        onFile { it.execSQL("PRAGMA writable_schema = ON"); it.execSQL("DELETE FROM sqlite_master WHERE name = '$index'") }
        onFile { it.execSQL("UPDATE cards SET rowid = 9000000 WHERE rowid = (SELECT min(rowid) FROM cards)") }
        onFile {
            it.execSQL("PRAGMA writable_schema = ON")
            it.execSQL("INSERT INTO sqlite_master(type, name, tbl_name, rootpage, sql) VALUES ('index', '$index', 'cards', $root, '$sql')")
        }
        assertEquals("ok", onFile { db -> db.prepare("PRAGMA quick_check(1)").use { it.step(); it.getText(0) } })

        file.suspect()
        val data = open().data
        assertFalse(file.suspected)
        assertEquals("à revoir", data.database.notes().all().single().text)
        data.close()
        assertEquals("ok", onFile { db -> db.prepare("PRAGMA integrity_check(1)").use { it.step(); it.getText(0) } })
        assertEquals(emptyList<String>(), keptNames())
    }

    /** SQLite lists a page it couldn't read among the faults. The drive may do better at the next start. */
    @Test
    fun aPageThatCouldNotBeReadOnceIsNotDamage() = runBlocking<Unit> {
        learner()
        file.suspect()
        val data = open(Checked("Tree 3 page 97: unable to get the page. error code=266")).data
        assertEquals("à revoir", data.database.notes().all().single().text)
        assertTrue(file.suspected)
        // The queries that need the page fail.
        file.suspect()
        data.close()
        assertEquals(Opening.Damaged, open(Checked("Tree 3 page 97: unable to get the page. error code=266")))
        assertEquals(Opening.Damaged, open(Checked("Tree 3 page 97: btreeInitPage() returns error code 11")))
        open().data.close()
        assertFalse(file.suspected)

        for (unread in listOf("Tree 3 page 9: unable to get the page. error code=10", "Freelist: failed to get page 12", "unable to get the page. error code=7")) assertTrue(unread, saysUnread(unread))
        for (fault in listOf("Tree 3 page 9: unable to get the page. error code=11", "Tree 7 page 4819 cell 43: Rowid 49047 out of order", "row 11 missing from index index_cards_due")) assertFalse(fault, saysUnread(fault))
    }

    /** A word can't have two notes. SQLite then leaves the indexes as they were, and the file waits for the learner. */
    @Test
    fun anIndexThatCannotBeMadeAgainIsDamage() = runBlocking<Unit> {
        learner()
        file.suspect()
        val twice = "INSERT INTO notes SELECT * FROM notes"
        assertEquals(Opening.Damaged, open(Checked("row 2 missing from index sqlite_autoindex_notes_1", reindex = twice)))
        assertTrue(file.suspected)
    }

    /** SQLite as it is, but for what its check of the whole file [found], and for what it runs to make the indexes again. */
    private class Checked(private val found: String, private val reindex: String = "REINDEX") : SQLiteDriver {
        override fun open(fileName: String): SQLiteConnection {
            val connection = BundledSQLiteDriver().open(fileName)
            return object : SQLiteConnection by connection {
                override fun prepare(sql: String): SQLiteStatement = connection.prepare(
                    when (sql) {
                        "PRAGMA integrity_check(1)" -> "SELECT '$found'"
                        "REINDEX" -> reindex
                        else -> sql
                    },
                )
            }
        }
    }

    /** Another program, such as one that makes backups, can have the file for a moment. */
    @Test
    fun aDatabaseThatIsHeldForAMomentOpens() = runBlocking<Unit> {
        learner()
        val held = CountDownLatch(1)
        val other = thread {
            onFile {
                it.execSQL("PRAGMA locking_mode = EXCLUSIVE")
                it.execSQL("PRAGMA user_version = ${OuiDatabase.VERSION}")
                held.countDown()
                Thread.sleep(700)
            }
        }
        held.await()
        val data = open().data
        assertEquals("à revoir", data.database.notes().all().single().text)
        other.join()
        data.close()
    }

    @Test
    fun aDatabaseOfANewerVersionIsNotADamagedOne() = runBlocking<Unit> {
        learner()
        onFile { it.execSQL("PRAGMA user_version = ${OuiDatabase.VERSION + 1}") }
        val before = path.readBytes()
        assertTrue(runCatching { open() }.exceptionOrNull() is NewerDatabaseException)
        assertArrayEquals(before, path.readBytes())
        assertFalse(file.suspected)
        assertEquals(emptyList<Path>(), openFiles())
    }

    /** An update would write to it, and could fail halfway at each start or spoil what can still be read. */
    @Test
    fun aDamagedDatabaseIsNotUpdated() = runBlocking<Unit> {
        val old = databaseAt(6) {
            repeat(400) { execSQL("INSERT INTO notes (entryId, text, updatedAt) VALUES ('w$it', '${"note ".repeat(40)}', 1700)") }
        }
        old.copyTo(path)
        val page = onFile { db -> db.prepare("SELECT rootpage FROM sqlite_master WHERE name = 'notes'").use { it.step(); it.getLong(0) } }
        overwrite((page - 1) * 4096, 4096)
        val before = path.readBytes()
        repeat(2) { assertEquals(Opening.Damaged, open()) }
        assertArrayEquals(before, path.readBytes())
        assertTrue(file.suspected)
    }

    /** Once damage showed, an index that doesn't fit is made again if the pages are sound, and the update goes on. */
    @Test
    fun anUpdateMendsAnIndexFirst() = runBlocking<Unit> {
        databaseAt(6) {
            repeat(50) { execSQL("INSERT INTO reviews (entryId, direction, reviewedAt, rating, stateBefore, intervalMinutes, durationMs) VALUES ('w$it', 'Recognition', $it, 3, 'New', 1, 1)") }
        }.copyTo(path)
        val (sql, root) = onFile { db ->
            db.prepare("SELECT sql, rootpage FROM sqlite_master WHERE name = 'index_reviews_entryId'").use { it.step(); it.getText(0) to it.getLong(1) }
                .also { db.execSQL("PRAGMA writable_schema = ON"); db.execSQL("DELETE FROM sqlite_master WHERE name = 'index_reviews_entryId'") }
        }
        onFile { it.execSQL("UPDATE reviews SET entryId = 'moved' WHERE id = 7") }
        onFile {
            it.execSQL("PRAGMA writable_schema = ON")
            it.execSQL("INSERT INTO sqlite_master (type, name, tbl_name, rootpage, sql) VALUES ('index', 'index_reviews_entryId', 'reviews', $root, '$sql')")
        }
        file.suspect()
        open().data.close()
        assertFalse(file.suspected)
        onFile { db ->
            db.prepare("PRAGMA integrity_check").use { it.step(); assertEquals("ok", it.getText(0)) }
            db.prepare("PRAGMA user_version").use { it.step(); assertEquals(OuiDatabase.VERSION, it.getInt(0)) }
        }
    }

    /** The indexes take most of the time to check, and Android shows nothing meanwhile. */
    @Test
    fun anUpdateOfASoundDatabaseWaitsOnlyForTheQuickCheck() {
        val asked = mutableListOf<String>()
        fun check(answer: (String) -> String) = file.checkBeforeUpdate { asked += it; answer(it) }
        check { "ok" }
        assertEquals(listOf("PRAGMA quick_check(1)"), asked)
        asked.clear()
        assertThrows(DamagedDatabaseException::class.java) { check { "Tree 5 page 7: btreeInitPage() returns error code 11" } }
        assertEquals(listOf("PRAGMA quick_check(1)", "PRAGMA integrity_check(1)"), asked)
        asked.clear()
        check { "ok" }
        assertEquals(listOf("PRAGMA integrity_check(1)"), asked)
        assertFalse(file.suspected)
    }

    /** What stopped the update may be damage that the quick check doesn't see. */
    @Test
    fun anUpdateThatFailedIsFollowedByTheFullCheck() {
        for (passing in listOf(IOException("Permission denied"), NewerDatabaseException(99))) {
            assertThrows(passing::class.java) { openData<AppData>(file, { 5_000_000_000 }) { throw passing } }
            assertFalse(file.suspected)
        }
        assertThrows(IllegalStateException::class.java) { openData<AppData>(file, { 0 }) { error("a row there twice") } }
        assertTrue(file.suspected)
    }

    /** Android opens a database whose update failed once more, at the same start. A drive that was busy still gets its second start. */
    @Test
    fun aPageThatCantBeReadCountsOnceForEachStart() {
        val unread = "Tree 5 page 7: failed to get page, error code=10"
        fun start(): Opening<String> = openData(file, { 0 }) {
            repeat(2) { file.checkBeforeUpdate { unread } }
            "opened"
        }
        assertTrue(start() is Opening.Opened)
        assertEquals(Opening.Damaged, start())
    }

    /** A full disk is said to be full, and not to have a file that can't be moved. */
    @Test
    fun withoutRoomToMoveItTheDiskIsFull() {
        val blocked = DatabaseFile(path.path, File(folder, "a file").apply { writeText("") }.path)
        path.writeText("the database")
        assertEquals(Opening.Full, blocked.replace({ 5_000 }) { Opening.Damaged })
        for (room in listOf(0L, 5_000_000_000)) assertEquals(Opening.Damaged, blocked.replace({ room }) { Opening.Damaged })
        assertEquals("the database", path.readText())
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
        val data = file.replace({ 0 }, ::open).data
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
