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

package app.ouilearn.data.rescue

import androidx.room.Room
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.AppData
import app.ouilearn.data.DatabaseFile
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.Opening
import app.ouilearn.data.PathFiles
import app.ouilearn.data.Settings
import app.ouilearn.data.SourceAssets
import app.ouilearn.data.checkBeforeUpdate
import app.ouilearn.data.databaseAt
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.fileDatabase
import app.ouilearn.data.openData
import app.ouilearn.data.quit
import app.ouilearn.data.replace
import app.ouilearn.data.tempDir
import app.ouilearn.data.testSettingsStore
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Going on with what a damaged database still holds: all of it is in the new one, or nothing has changed. */
class RescueTest {
    private val folder = tempDir()
    private val kept = File(folder, "kept").apply { mkdirs() }
    private val path = File(folder, OuiDatabase.NAME)
    private val file = DatabaseFile(path.path, kept.path)
    private val store = testSettingsStore()
    private val rescuing = File(kept, "ouilearn-rescuing.db")
    private val rescued = File(kept, "ouilearn-rescued.db")

    @After
    fun delete() {
        folder.deleteRecursively()
    }

    private fun open(): Opening<AppData> = openData(file, { 0 }) {
        AppData(
            database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path.path))
                .setDriver(OwnDriver(BundledSQLiteDriver(), file::suspect, file::checkBeforeUpdate))
                .setQueryCoroutineContext(Dispatchers.IO)
                .build(),
            settingsStore = store,
            assets = SourceAssets(),
            files = PathFiles,
            versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
            log = { message, error -> throw AssertionError(message, error) },
            databaseFile = file,
        )
    }

    private val Opening<AppData>.data get() = (this as Opening.Opened).data

    private suspend fun AppData.close() {
        quit()
        database.close()
    }

    private fun rescue(room: Long = 0, create: (String) -> OuiDatabase = { fileDatabase(File(it)) }) = Rescue(file, { room }, create)

    /** A database with a note, a review, and a card, without any deck, as an update or a kill can leave it. */
    private fun small() = runBlocking {
        val db = fileDatabase(path)
        db.notes().upsert(listOf(NoteEntity("chat", "à revoir", 1700)))
        db.reviews().insert(ReviewEntity(entryId = "chat", direction = Direction.Recognition, reviewedAt = 1700, rating = 3, stateBefore = CardState.New, intervalMinutes = 1, durationMs = 1))
        db.cards().upsertAll(listOf(CardEntity("chat", Direction.Recognition, CardState.Review, stability = 3.0, difficulty = 5.0, due = 1760, lastReview = 1700, reps = 1)))
        db.close()
    }

    private fun damage(page: Int = 1) = RandomAccessFile(path, "rw").use {
        it.seek((page - 1) * 4096L)
        it.write(ByteArray(4096) { n -> (n * 31 + 7).toByte() })
    }

    private fun names() = kept.list().orEmpty().filter { it.endsWith(".db") }.sorted()

    private suspend fun assertOpensWhole() = open().data.run {
        assertEquals("à revoir", database.notes().all().single().text)
        assertEquals(1, database.reviews().all().size)
        close()
    }

    @Test
    fun theLearnerGoesOnWithAllThatCanBeRead() = runBlocking<Unit> {
        val lesson = "a1-numbers"
        var before = emptyList<Any>()
        var takenOut = ""
        var tag = ""
        open().data.apply {
            settings.update { it.copy(onboarded = true, lessonCards = true) }
            start().join()
            // Every sentence of the lesson joins the new cards, and one is taken out again.
            database.progress().insertLessonRecords(listOf(LessonRecordEntity(lesson, 9, 10, 1, 1700, null)))
            study.addLessonSentences(listOf(lesson))
            takenOut = database.entries().sentencesOf(lesson).first()
            study.unprioritise(takenOut)
            StudiedLearner(database, 12, 60).live()
            settings.backedUp(1)
            settings.update { it.copy(afterBreak = 1700, spreadAfter = 1700, spreadPerDay = 40) }
            tag = settings.autoBackupTag()
            before = tables()
            close()
        }
        damage()
        val damaged = path.readBytes()

        val rescue = rescue()
        assertEquals(Opening.Damaged, open())
        val found = rescue.look(Settings())!!
        assertTrue("$found", found.isWhole)
        assertTrue(found.answers.saved > 500 && found.ownCards.saved == 2)
        val result = rescue.goOn(Settings(), found, ::open)
        ((result as RescueResult.Went).opening).data.apply {
            assertArrayEquals(damaged, File(kept, names().single()).readBytes())
            assertFalse(file.suspected)
            start().join()
            assertEquals(before, tables())
            assertEquals(listOf(0, 0), database.cards().forEntry(takenOut).map { it.priority })
            // The backups made so far may have what is missing here.
            assertNotEquals(tag, settings.autoBackupTag())
            assertTrue(settings.current().deckVersions.size > 3)
            // No cards are due until the words are back, which mustn't end a break and what was chosen for it.
            assertEquals(Triple(1700L, 1700L, 40), settings.current().run { Triple(afterBreak, spreadAfter, spreadPerDay) })
            close()
        }
    }

    /** What is done once to the cards of an older version isn't done again to those of this one, though the note that it was is gone. */
    @Test
    fun cardsAreNotUpdatedAgainWithoutTheCounts() = runBlocking<Unit> {
        open().data.apply {
            start().join()
            // The first phrase is learnt since each has its own card, and the learner is past A1 since the small words are new to them.
            val first = database.cards().forEntry("avoir-chaud").first { it.direction == Direction.Recognition }
            study.grade(first, Rating.Good, settings.current(), 2_000)
            settings.update { it.copy(startLevel = Level.B1) }
            close()
        }
        val counts = BundledSQLiteDriver().open(path.path).use { db ->
            db.prepare("SELECT rootpage FROM sqlite_master WHERE name = 'activity_counts'").use { it.step(); it.getLong(0).toInt() }
        }
        damage(counts)
        val rescue = rescue()
        val found = rescue.look(Settings())!!
        assertFalse("$found", found.countsWhole)
        (rescue.goOn(Settings(), found, ::open) as RescueResult.Went).opening.data.apply {
            start().join()
            for (id in listOf("mot-je", "mot-avec", "avoir-froid")) {
                assertTrue(id, database.cards().forEntry(id).all { it.state == CardState.New && it.flag == Flag.None })
            }
            close()
        }
    }

    /** An own card can be written while the decks of this version are missing. The small words are then still to be marked. */
    @Test
    fun anOwnCardDoesNotSayThatTheSmallWordsWereMarked() = runBlocking<Unit> {
        open().data.apply {
            deck.own.save(Entry("", EntryType.Word, Level.A1, "zorglub", listOf("zorglub")))
            settings.update { it.copy(startLevel = Level.B1) }
            close()
        }
        val counts = BundledSQLiteDriver().open(path.path).use { db ->
            db.execSQL("INSERT INTO activity_counts (name, value) VALUES ('gender_right', 12)")
            db.prepare("SELECT rootpage FROM sqlite_master WHERE name = 'activity_counts'").use { it.step(); it.getLong(0).toInt() }
        }
        damage(counts)
        val rescue = rescue()
        val found = rescue.look(Settings())!!
        assertFalse("$found", found.countsWhole)
        (rescue.goOn(Settings(), found, ::open) as RescueResult.Went).opening.data.apply {
            assertEquals("zorglub", deck.own.all().single().term)
            start().join()
            for (id in listOf("mot-je", "mot-avec")) {
                assertTrue(id, database.cards().forEntry(id).all { it.flag == Flag.Mastered })
            }
            close()
        }
    }

    /** All that a learner has, apart from the days, which are worked out again at each start. */
    private suspend fun AppData.tables(): List<Any> = listOf(
        database.cards().all().sortedBy { it.entryId + it.direction }, database.reviews().all(), database.notes().all().toSet(), database.freeNotes().all().toSet(),
        database.freeNotes().links().toSet(), database.freeNotes().words().toSet(), database.freeNotes().versions().toSet(), database.freeNotes().deleted().toSet(),
        database.progress().lessonRecords().toSet(), database.progress().lessonMarks().toSet(), database.progress().genderMissed(), database.progress().readingsDone().toSet(),
        database.progress().routineDays().toSet(), database.entries().all().map { it.copy(updatedAt = 0) }.toSet(),
    )

    /** The app was closed after the first of its decks. The versions in the settings are those of the lost database. */
    @Test
    fun allDecksComeBackWhereTheFirstStartIsCutShort() = runBlocking<Unit> {
        open().data.apply {
            start().join()
            close()
        }
        assertTrue(path.delete())
        small()
        open().data.apply {
            assertEquals(false, database.entries().hasDecks())
            settings.keepBackupsSoFar()
            val _ = runCatching { deck.installBundledDecks { _, _ -> error("closed") } }
            assertEquals(emptyMap<String, Int>(), settings.current().deckVersions)
            start().join()
            assertTrue(database.entries().idsInDeck(DeckRepository.SENTENCES_DECK).isNotEmpty() && database.entries().allIds().size > 20_000)
            close()
        }
    }

    @Test
    fun aRescueThatWasStoppedHalfwayGoesOnOrStartsAgain() = runBlocking<Unit> {
        small()
        val whole = path.readBytes()
        damage()
        val damaged = path.readBytes()

        // While the new database was written, and after that.
        for (left in listOf(rescuing, rescued)) {
            left.writeBytes(whole.copyOf(5000))
            File(left.path + "-wal").writeText("log")
            assertEquals(Opening.Damaged, open())
            assertArrayEquals(damaged, path.readBytes())
            assertEquals(emptyList<String>(), kept.list().orEmpty().filter { "rescu" in it })
        }

        // While the damaged one was moved: its log had gone.
        rescued.writeBytes(whole)
        File(kept, "damage-moving").writeText("ouilearn-damaged-2026-12-26.db")
        File(kept, "ouilearn-damaged-2026-12-26.db-wal").writeText("log")
        assertOpensWhole()
        assertEquals(listOf("ouilearn-damaged-2026-12-26.db"), names())
        assertArrayEquals(damaged, File(kept, names().single()).readBytes())

        // With the damaged one gone already.
        assertTrue(path.renameTo(rescued))
        assertOpensWhole()
        assertEquals(listOf("ouilearn-damaged-2026-12-26.db"), names())
    }

    /** The log is moved first. With the database still held by another program, the next start goes on with both. */
    @Test
    fun aMoveThatStopsAfterTheLogKeepsWhatWasRescued() = runBlocking<Unit> {
        small()
        damage()
        val damaged = path.readBytes()
        // Nothing can be moved to where a folder is.
        val target = "ouilearn-damaged-2026-12-26.db"
        val held = File(kept, "$target/held").apply { mkdirs() }
        val openFirst = {
            open().also {
                File(path.path + "-wal").writeText("log")
                File(kept, "damage-moving").writeText(target)
            }
        }

        val rescue = rescue()
        val found = rescue.look(Settings())!!
        for (open in listOf(openFirst, ::open)) {
            assertEquals(RescueResult.NotWritten, rescue.goOn(Settings(), found, open))
            assertArrayEquals(damaged, path.readBytes())
            assertTrue(rescued.exists() && File(kept, "$target-wal").exists())
        }
        assertTrue(held.delete() && held.parentFile.delete())
        assertOpensWhole()
        assertArrayEquals(damaged, File(kept, target).readBytes())
        assertFalse(rescued.exists())
    }

    /** A new and empty database in its place would look as if everything were lost. */
    @Test
    fun whatWasRescuedIsNeverLeftBehind() {
        small()
        val gone = File(folder, "gone")
        assertTrue(path.renameTo(rescued))
        val blocked = DatabaseFile(File(gone, OuiDatabase.NAME).path, kept.path)
        assertEquals(Opening.Damaged, openData<AppData>(blocked, { 0 }) { error("opened") })
        assertTrue(rescued.exists())
        gone.mkdirs()
        assertEquals("opened", (openData(blocked, { 0 }) { "opened" } as Opening.Opened).data)
        assertTrue(File(gone, OuiDatabase.NAME).exists())
    }

    @Test
    fun withoutRoomNothingChanges() = runBlocking<Unit> {
        small()
        damage()
        val damaged = path.readBytes()
        // SQLite refuses to make the file any longer, with the error it gives on a full disk.
        val full = object : SQLiteDriver by BundledSQLiteDriver() {
            override fun open(fileName: String) = BundledSQLiteDriver().open(fileName).also { it.execSQL("PRAGMA max_page_count = 40") }
        }
        val filling = { path: String -> OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(path)).setDriver(full).setQueryCoroutineContext(Dispatchers.IO).build() }
        for (rescue in listOf(rescue(room = 30_000_000), rescue(create = filling))) {
            val found = rescue.look(Settings())!!
            assertEquals(RescueResult.NoRoom(51), rescue.goOn(Settings(), found, ::open))
            assertArrayEquals(damaged, path.readBytes())
            assertEquals(emptyList<String>(), kept.list().orEmpty().filter { it.startsWith("ouilearn") })
        }
        // The same one goes on once there is room.
        val rescue = rescue(room = 60_000_000)
        val gone = rescue.goOn(Settings(), rescue.look(Settings())!!, ::open)
        (gone as RescueResult.Went).opening.data.close()
        assertEquals(1, names().size)
    }

    /** The learner chose by what they were shown, so they are asked again when it is less by now. */
    @Test
    fun aFileThatGotWorseIsShownAgain() = runBlocking<Unit> {
        small()
        damage()
        val rescue = rescue()
        val found = rescue.look(Settings())!!
        val pages = (path.length() / 4096).toInt()
        val notes = String(path.readBytes(), Charsets.ISO_8859_1).indexOf(String("à revoir".toByteArray(), Charsets.ISO_8859_1)) / 4096 + 1
        assertTrue(notes in 2..pages)
        damage(notes)
        assertEquals(RescueResult.ReadLess, rescue.goOn(Settings(), found, ::open))
        assertEquals(emptyList<String>(), names())
        val now = rescue.look(Settings())!!
        assertEquals(0, now.notes.saved)
        assertFalse(now.isWhole)
        (rescue.goOn(Settings(), now, ::open) as RescueResult.Went).opening.data.close()
    }

    @Test
    fun aFileThatOpensAfterAllStays() = runBlocking<Unit> {
        small()
        val whole = path.readBytes()
        damage()
        val rescue = rescue()
        val found = rescue.look(Settings())!!
        path.writeBytes(whole)
        (rescue.goOn(Settings(), found, ::open) as RescueResult.Went).opening.data.close()
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun aBackupCanStillBeChosenInstead() = runBlocking<Unit> {
        small()
        assertTrue(path.renameTo(rescued))
        // It can't get to its place, and the learner goes on without it.
        val opened = file.replace({ 0 }) { if (rescued.exists()) Opening.Damaged else open() }.data
        assertEquals(0, opened.database.notes().all().size)
        opened.close()
    }

    /**
     * An older version had fewer tables, and the new database has them all. Only the first page says that
     * a table never was there, so without it nobody can tell whether there were notes of another kind.
     */
    @Test
    fun aDatabaseOfAnOlderVersionIsRescuedToo() = runBlocking<Unit> {
        val old = databaseAt(4) {
            execSQL("INSERT INTO notes (entryId, text, updatedAt) VALUES ('chat', 'à revoir', 1700)")
            execSQL("INSERT INTO readings_done (readingId) VALUES ('cafe')")
            execSQL("INSERT INTO lesson_records (lessonId, correct, total, runs, lastRun) VALUES ('a1-numbers', 9, 10, 2, 1700)")
            execSQL("INSERT INTO activity_counts (name, value) VALUES ('gender_right', 12)")
            execSQL("INSERT INTO routine_days (day) VALUES (20500)")
        }
        old.copyTo(path)
        val entries = BundledSQLiteDriver().open(path.path).use { db ->
            db.prepare("SELECT rootpage FROM sqlite_master WHERE name = 'entries'").use { it.step(); it.getLong(0).toInt() }
        }
        for (page in listOf(1, entries)) {
            old.copyTo(path, overwrite = true)
            damage(page)
            val rescue = rescue()
            val found = rescue.look(Settings())!!
            assertEquals("$found", listOf(1, 0, page == 1), found.notes.run { listOf(saved, lost, unsure) })
            assertEquals("$found", page != 1, found.isWhole)
            (rescue.goOn(Settings(), found, ::open) as RescueResult.Went).opening.data.apply {
                assertEquals("à revoir", database.notes().all().single().text)
                assertEquals("cafe", database.progress().readingsDone().single().readingId)
                assertEquals(2, database.progress().lessonRecords().single().runs)
                assertEquals(listOf(20_500L), database.progress().routineDays())
                assertEquals(12, activityProgress.totals.value.genderRight)
                close()
            }
        }
    }

    @Test
    fun withNothingLeftThereIsNothingToShow() = runBlocking<Unit> {
        path.writeBytes(ByteArray(200_000) { (it * 31).toByte() })
        assertNull(rescue().look(Settings()))
    }
}
