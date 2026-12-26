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

import android.app.Application
import android.app.backup.BackupAgent
import android.content.Context
import android.content.res.XmlResourceParser
import android.database.sqlite.SQLiteDatabase
import android.os.ParcelFileDescriptor
import app.ouilearn.R
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.writeTransaction
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** A history too long for Android's cloud backup goes there packed and comes back whole. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class DeviceBackupTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val packed = PackedDatabase(context)
    private val file = context.getDatabasePath(OuiDatabase.NAME)
    private val folder = File(context.filesDir, "cloud_backup")
    private val agent = Robolectric.buildBackupAgent(DeviceBackupAgent::class.java).create().get()

    private fun <T> withDatabase(block: suspend (OuiDatabase) -> T): T {
        val db = openDatabase(context, databaseFile(context))
        return try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private suspend fun OuiDatabase.study(from: Int, count: Int) {
        cards().upsertAll((from until from + count).map { CardEntity("word-$it", Direction.Recognition, CardState.Review, stability = it * 1.7, due = it * 1_000L, reps = it) })
        reviews().insertAll((from until from + count).map { review(it) })
        notes().upsert(listOf(NoteEntity("word-$from", "à revoir", 5L)))
        freeNotes().upsert(listOf(FreeNoteEntity("note-$from", "Cours", "« à revoir »", "Written", 4L, 5L)))
        freeNotes().addLinks(listOf(NoteLinkEntity("note-$from", "Lesson", "a1-cafe")))
        freeNotes().addWords(listOf(NoteWordEntity("note-$from", "word-$from", 5L)))
        freeNotes().addVersions(listOf(NoteVersionEntity("note-$from", 5L)))
    }

    private fun review(i: Int) = ReviewEntity(
        entryId = "word-$i", direction = Direction.Recognition, reviewedAt = i * 60_000L, rating = i % 4 + 1,
        stateBefore = CardState.Review, intervalMinutes = i * 3L, durationMs = i * 7L,
    )

    private data class Contents(val rows: List<Any>, val schema: Set<String>)

    private fun contents() = withDatabase { db ->
        val rows: List<Any> = db.cards().all().sortedBy { it.entryId } + db.reviews().all() + db.notes().all() +
            db.freeNotes().all() + db.freeNotes().links() + db.freeNotes().words() + db.freeNotes().versions()
        val schema = db.openHelper.readableDatabase.query("SELECT type || name || sql FROM sqlite_master WHERE sql IS NOT NULL")
            .use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }
        Contents(rows, schema)
    }

    /** What a new phone has after the restore: the archive and no database. */
    private fun removeDatabase() = file.parentFile!!.listFiles()!!.filter { it.name.startsWith(OuiDatabase.NAME) }.forEach { it.delete() }

    @Test
    fun aPackedDatabaseComesBackTheSame() {
        withDatabase { it.study(1, 2_000) }
        val before = contents()
        assertTrue(before.schema.any { "index_reviews_entryId" in it })
        val size = file.length()
        assertNotNull(packed.pack())
        assertTrue("${packed.archive.length()} of $size bytes", packed.archive.length() < size / 2)
        assertEquals("packing changed the database", before, contents().also { assertFalse(packed.archive.exists()) })

        packed.pack()
        removeDatabase()
        packed.restore()
        assertEquals(emptyList<String>(), folder.list()!!.toList())
        assertEquals(before, contents())
    }

    /** The app can be stopped with its last answers still in the write-ahead log. */
    @Test
    fun answersStillInTheLogAreInThePackedDatabase() {
        withDatabase { db ->
            db.study(1, 50)
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            db.study(100, 50)
            assertTrue(File(file.path + "-wal").length() > 0)
            packed.pack()
            // As when the app was stopped there: nothing gets to close the database.
            File(folder, "ouilearn.zip").copyTo(File(context.cacheDir, "kept.zip"))
        }
        removeDatabase()
        File(context.cacheDir, "kept.zip").copyTo(packed.archive, overwrite = true)
        packed.restore()
        assertEquals(100, withDatabase { it.reviews().all().size })
    }

    @Test
    fun aRestoreReplacesTheDatabaseThatIsThere() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        packed.pack()
        val archive = packed.archive.readBytes()
        withDatabase { it.study(1_000, 40) }
        packed.archive.writeBytes(archive)
        packed.restore()
        assertEquals(before, contents())
    }

    /** Android didn't let the restore finish, or the disk was full: the next start finishes it. */
    @Test
    fun theNextStartFinishesARestoreThatWasCutShort() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        packed.pack()
        removeDatabase()
        assertEquals(before, contents())
        assertEquals(emptyList<String>(), folder.list()!!.toList())
    }

    @Test
    fun aRestoreThatHasNoRoomIsTriedAgain() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        packed.pack()
        removeDatabase()
        // Stands in for a full disk: a folder with the database's name, so it can't be put there.
        File(file, "in the way").mkdirs()
        packed.restore()
        assertEquals(listOf("restored.zip"), folder.list()!!.toList())
        file.deleteRecursively()
        assertEquals(before, contents())
    }

    /** Studying went on without the restored history. Once that fits, it holds both. */
    @Test
    fun whatWasStudiedBeforeALateRestoreIsKept() {
        withDatabase { it.study(1, 300) }
        packed.pack()
        removeDatabase()
        // What Android restored stays packed while the disk is too full.
        val restored = File(folder, "restored.zip")
        assertTrue(packed.archive.renameTo(restored))
        val archive = restored.readBytes()
        restored.delete()
        val earlier = context.getDatabasePath("before_restore.db")
        val settings = SettingsRepository(context.settingsStore)
        runBlocking { settings.record { it.copy(deckVersions = mapOf("core" to 38)) } }
        // The app is stopped here, with its last answers in the log.
        val old = File(context.cacheDir, "old").apply { mkdirs() }
        withDatabase { db ->
            db.study(1_000, 40)
            listOf("", "-wal").forEach { File(file.path + it).copyTo(File(old, "db$it")) }
        }
        listOf("", "-wal").forEach { File(old, "db$it").copyTo(File(file.path + it), overwrite = true) }
        restored.writeBytes(archive)

        packed.beforeOpening()
        assertTrue(earlier.exists())
        // Stopped again before the archive could be deleted.
        restored.writeBytes(archive)
        withDatabase { db ->
            assertEquals(300, db.reviews().all().size)
            addEarlierProgress(context, db, settings)
            assertEquals(340, db.reviews().all().size)
            assertEquals(340, db.cards().all().size)
            assertEquals(setOf("word-1", "word-1000"), db.notes().all().map { it.entryId }.toSet())
            assertEquals(setOf("note-1", "note-1000"), db.freeNotes().all().map { it.id }.toSet())
            assertEquals(setOf("note-1", "note-1000"), db.freeNotes().links().map { it.noteId }.toSet())
        }
        assertFalse(earlier.exists())
        assertEquals("the restored decks can be older", emptyMap<String, Int>(), runBlocking { settings.current().deckVersions })
        assertEquals(emptyList<String>(), folder.list()!!.toList())
    }

    /** A backup cut short leaves its archive, which must not replace what was studied since. */
    @Test
    fun anArchiveLeftByABackupNeverReplacesTheDatabase() {
        withDatabase { it.study(1, 300) }
        packed.pack()
        val old = packed.archive.readBytes()
        withDatabase { it.study(1_000, 40) }
        packed.archive.writeBytes(old)
        assertEquals(340, withDatabase { it.reviews().all().size })
        assertFalse(packed.archive.exists())
    }

    @Test
    fun aDamagedArchiveIsDroppedAndTheDatabaseStays() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        packed.pack()
        RandomAccessFile(packed.archive, "rw").use { it.setLength(it.length() / 2) }
        packed.restore()
        assertEquals(before, contents())
        assertEquals(emptyList<String>(), folder.list()!!.toList())
    }

    /** The contents can be damaged where the compression doesn't notice. */
    @Test
    fun anArchiveWithAWrongByteIsDroppedToo() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        val good = ZipFile(packed.pack()!!).use { zip -> zip.entries().toList().associate { it.name to zip.getInputStream(it).readBytes() } }
        ZipOutputStream(packed.archive.outputStream()).use { zip ->
            zip.setLevel(Deflater.NO_COMPRESSION)
            good.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
            }
        }
        val bytes = packed.archive.readBytes()
        val note = bytes.toString(Charsets.ISO_8859_1).indexOf("revoir")
        bytes[note] = 'R'.code.toByte()
        packed.archive.writeBytes(bytes)
        packed.restore()
        assertEquals(before, contents())
        assertEquals(emptyList<String>(), folder.list()!!.toList())
    }

    /**
     * A phone with little memory keeps a rollback journal and no write-ahead log. Stopped in the middle
     * of a save, it leaves the database half changed, and the journal takes the change back.
     */
    @Test
    fun aChangeCutShortIsNotInThePackedDatabase() {
        withDatabase { it.study(1, 2_000) }
        val before = contents()
        val cutShort = File(context.cacheDir, "cut-short.db")
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            fun set(pragma: String) = db.rawQuery("PRAGMA $pragma", null).use { it.moveToFirst() }
            set("journal_mode = TRUNCATE")
            set("cache_size = 5")
            db.beginTransaction()
            db.execSQL("DELETE FROM reviews")
            db.execSQL("UPDATE cards SET reps = 0")
            file.copyTo(cutShort)
            File(file.path + "-journal").copyTo(File(cutShort.path + "-journal"))
            db.endTransaction()
        }
        removeDatabase()
        cutShort.copyTo(file)
        File(cutShort.path + "-journal").copyTo(File(file.path + "-journal"))
        assertNotNull(packed.pack())
        removeDatabase()
        packed.restore()
        assertEquals(before, contents())
    }

    /** The app can be answering cards meanwhile. Each answer changes two tables, and a copy never holds half of one. */
    @Test
    fun aDatabaseThatChangesMeanwhileIsPackedWhole() {
        withDatabase { db ->
            db.study(1, 3_000)
            var next = 10_000
            val stop = AtomicBoolean()
            val answering = thread {
                while (!stop.get()) {
                    val i = next++
                    runBlocking {
                        db.writeTransaction {
                            db.cards().upsertAll(listOf(CardEntity("word-$i", Direction.Recognition, CardState.Review, reps = i)))
                            db.reviews().insert(review(i))
                        }
                    }
                    Thread.sleep(60)
                }
            }
            try {
                repeat(8) { round ->
                    val archive = packed.pack() ?: return@repeat
                    archive.copyTo(File(context.cacheDir, "round-$round.zip"))
                }
            } finally {
                stop.set(true)
                answering.join()
            }
        }
        val rounds = context.cacheDir.listFiles()!!.filter { it.name.startsWith("round-") }
        assertTrue("${rounds.size} copies", rounds.isNotEmpty())
        for (round in rounds) {
            removeDatabase()
            round.copyTo(packed.archive, overwrite = true)
            packed.restore()
            withDatabase { db -> assertEquals(db.cards().all().map { it.entryId }.toSet(), db.reviews().all().map { it.entryId }.toSet()) }
        }
    }

    /** Hands [backup] to the agent as Android does. Robolectric writes no bytes, so [written] of them are written here. */
    private fun restoreDatabase(backup: File, written: Int) {
        ParcelFileDescriptor.open(backup, ParcelFileDescriptor.MODE_READ_ONLY).use {
            agent.onRestoreFile(it, backup.length(), file, BackupAgent.TYPE_FILE, 384L, 1_000L)
        }
        packed.incoming(file)!!.writeBytes(backup.readBytes().copyOf(written))
    }

    /**
     * Android clears the app's data before a restore only for an app without an agent of its own. The
     * log left beside the old database must not be read into the restored one.
     */
    @Test
    fun aRestoredDatabaseLeavesNothingOfTheOldOne() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        val backup = File(context.cacheDir, "backup.db")
        file.copyTo(backup)
        withDatabase { db ->
            db.study(1_000, 40)
            // The app was stopped here, so its last changes are still in the log.
            listOf("", "-wal").forEach { File(file.path + it).copyTo(File(context.cacheDir, "old.db$it")) }
        }
        listOf("", "-wal").forEach { File(context.cacheDir, "old.db$it").copyTo(File(file.path + it), overwrite = true) }
        restoreDatabase(backup, backup.length().toInt())
        agent.onRestoreFinished()
        assertEquals(listOf(OuiDatabase.NAME), file.parentFile!!.list()!!.toList())
        assertEquals(before, contents())
    }

    /** The app can be running, and open the database once more while half of the restored one is written. */
    @Test
    fun anAppThatReadsDuringARestoreDoesNotLoseIt() {
        withDatabase { it.study(1, 3_000) }
        val before = contents()
        val backup = File(context.cacheDir, "backup.db")
        file.copyTo(backup)
        removeDatabase()
        withDatabase { db ->
            db.study(1, 40)
            restoreDatabase(backup, backup.length().toInt() / 2)
            // As many readers at once as make SQLite open more connections.
            val read = runBlocking { (1..8).map { async(Dispatchers.IO) { db.reviews().all().size } }.awaitAll() }
            assertEquals(List(8) { 40 }, read)
            restoreDatabase(backup, backup.length().toInt())
            agent.onRestoreFinished()
        }
        assertEquals(before, contents())
    }

    /** When there is no room for the restored database, Android goes on without it. */
    @Test
    fun aRestoreThatCouldNotWriteTheDatabaseKeepsTheOldOne() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        File(packed.incoming(file)!!.path + "-wal").writeText("half a log")
        agent.onRestoreFinished()
        assertEquals(before, contents())
    }

    /** Android drops a file whose path isn't written the way it writes the folders in the backup rules. */
    @Test
    fun aRestoreWritesInTheFolderAsAndroidNamesIt() {
        val named = File(file.parentFile!!.path + "/../databases/" + OuiDatabase.NAME)
        assertEquals(named.parent, packed.incoming(named)!!.parent)
        assertEquals(packed.incoming(file)!!.canonicalFile, packed.incoming(named)!!.canonicalFile)
        assertNull(packed.incoming(packed.archive))
    }

    /** One that was cut short is thrown away. */
    @Test
    fun theNextStartDeletesAHalfRestoredDatabase() {
        withDatabase { it.study(1, 300) }
        val before = contents()
        packed.incoming(file)!!.writeText("half a database")
        assertEquals(before, contents())
        assertFalse(packed.incoming(file)!!.exists())
    }

    /** A backup that Android stopped halfway leaves its working copy, as large as the database. */
    @Test
    fun theNextStartDeletesAWorkingCopyLeftBehind() {
        withDatabase { it.study(1, 10) }
        val work = File(context.noBackupFilesDir, "cloud_backup").apply { mkdirs() }
        File(work, OuiDatabase.NAME).writeText("half a copy")
        withDatabase { }
        assertFalse(work.exists())
    }

    @Test
    fun aDamagedDatabaseIsNeitherPackedNorDeleted() {
        file.parentFile!!.mkdirs()
        file.writeBytes(ByteArray(40_000) { 7 })
        assertNull(packed.pack())
        assertEquals(40_000L, file.length())
    }

    @Test
    fun onlyFilesPastTheLimitArePacked() {
        withDatabase { it.study(1, 5_000) }
        File(context.filesDir, "datastore").mkdirs()
        val settings = File(context.filesDir, "datastore/settings.preferences_pb").apply { writeText("x") }
        context.getSharedPreferences("phrase_practice", Context.MODE_PRIVATE).edit().putString("a", "b").commit()
        assertNull(agent.filesFor(25L * 1_024 * 1_024))
        assertNull(agent.filesFor(Long.MAX_VALUE))
        assertFalse(packed.archive.exists())
        val sent = agent.filesFor(file.length())!!.map { it.canonicalFile }
        val preferences = File(context.dataDir, "shared_prefs/phrase_practice.xml")
        assertEquals(setOf(settings, preferences, packed.archive).map { it.canonicalFile }.toSet(), sent.toSet())
    }

    /**
     * The agent names the files it sends itself, and Android puts back only what the rules include.
     * With a folder named there, a new phone would get none of its files: the folder isn't there yet.
     */
    @Test
    fun theRulesIncludeWhatTheAgentSends() {
        val expected = setOf("database .", "file ${DeviceBackupAgent.SETTINGS}", "file ${packed.archive.relativeTo(context.filesDir).path}") +
            DeviceBackupAgent.PREFERENCES.map { "sharedpref $it.xml" }
        val old = includes(R.xml.backup_rules)
        val new = includes(R.xml.data_extraction_rules)
        assertEquals(setOf("full-backup-content"), old.keys)
        assertEquals(setOf("cloud-backup", "device-transfer"), new.keys)
        (old + new).forEach { (section, included) -> assertEquals(section, expected, included) }
    }

    private fun includes(rules: Int): Map<String, Set<String>> {
        val found = LinkedHashMap<String, MutableSet<String>>()
        var section = ""
        val xml: XmlResourceParser = context.resources.getXml(rules)
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG) continue
            if (xml.name == "include") {
                found.getOrPut(section) { LinkedHashSet() } += xml.getAttributeValue(null, "domain") + " " + xml.getAttributeValue(null, "path")
            } else if (xml.name != "exclude" && xml.name != "data-extraction-rules") {
                section = xml.name
            }
        }
        return found
    }
}
