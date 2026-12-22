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
import android.content.Context
import android.content.res.XmlResourceParser
import app.ouilearn.R
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import java.io.RandomAccessFile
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
        val db = openDatabase(context)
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
    }

    private fun review(i: Int) = ReviewEntity(
        entryId = "word-$i", direction = Direction.Recognition, reviewedAt = i * 60_000L, rating = i % 4 + 1,
        stateBefore = CardState.Review, intervalMinutes = i * 3L, durationMs = i * 7L,
    )

    private data class Contents(val rows: List<Any>, val schema: Set<String>)

    private fun contents() = withDatabase { db ->
        val rows: List<Any> = db.cards().all().sortedBy { it.entryId } + db.reviews().all() + db.notes().all()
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
