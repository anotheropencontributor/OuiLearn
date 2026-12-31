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
import androidx.room.Room
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the learner does while nothing can be saved. A transaction fails where it does on a disk that is
 * really full, as it is written to the log at its end, and with SQLite's own error.
 */
class FullDiskTest {
    private val folder = tempDir()
    private val disk = Disk()
    private val errors = mutableListOf<String>()
    private val data = AppData(
        database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(File(folder, OuiDatabase.NAME).path))
            .setDriver(DriverOn(disk, BundledSQLiteDriver()))
            .setQueryCoroutineContext(Dispatchers.IO)
            .build(),
        settingsStore = StoreOn(disk, testSettingsStore()),
        assets = object : AssetLoader {
            override fun read(path: String) = when (path) {
                "deck/ids.json" -> """{"format": 1}"""
                "deck/grammar.json" -> """{"format": 1, "words": []}"""
                "deck/differences.json" -> """{"differences": []}"""
                else -> error("No $path here")
            }
        },
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { message, _ -> errors += message },
    )
    private val db: OuiDatabase get() = data.database
    private val settings = Settings()

    @After
    fun tearDown() = runBlocking {
        disk.full = false
        data.quit()
        db.close()
    }

    private suspend fun word(term: String, en: String = "to $term"): String =
        data.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = term, en = listOf(en)))

    private suspend fun card(id: String) = db.cards().forEntry(id).first { it.direction == Direction.Recognition }

    /** Starts [change], which can't be saved, and comes back once the app says so. */
    private suspend fun <R> CoroutineScope.stuck(change: suspend () -> R): Deferred<R> {
        val result = async(start = CoroutineStart.UNDISPATCHED) { change() }
        withTimeout(30_000) { data.unsaved.first { it } }
        assertFalse(result.isCompleted)
        return result
    }

    /** Room was made just before the app closes: a note that waits doesn't keep the rest from being tried again. */
    @Test
    fun quittingTriesWhatWaitsBeforeItWaitsForTheNotes() = runBlocking {
        val id = word("parler")
        disk.full = true
        val answer = stuck { data.study.grade(card(id), Rating.Good, settings, durationMs = 900, now = 5_000) }
        val draft = data.drafts.new("Cours")
        draft.write("Cours", "un accord")
        delay(200)
        disk.full = false
        data.finish()
        assertEquals(1, db.reviews().all().size)
        // Saved, but the answer may not have had its turn on this thread yet.
        withTimeout(30_000) { answer.join() }
        assertEquals("un accord", db.freeNotes().all().single().text)
    }

    /** The answer is counted once, when there is room, with the time it was given. */
    @Test
    fun anAnswerWaitsAndIsSavedOnce() = runBlocking {
        val id = word("parler")
        disk.full = true
        val before = card(id)
        val answer = stuck { data.study.grade(before, Rating.Good, settings, durationMs = 900, now = 5_000) }
        repeat(3) { assertFalse(data.retryUnsaved()) }
        assertEquals(before, card(id))
        assertEquals(0, db.reviews().all().size)

        disk.full = false
        assertTrue(data.retryUnsaved())
        val (updated, undo) = answer.await()
        assertFalse(data.unsaved.value)
        assertEquals(updated, card(id))
        val review = db.reviews().all().single()
        assertEquals(Triple(5_000L, 3, 900L), Triple(review.reviewedAt, review.rating, review.durationMs))
        assertEquals(review.id, undo.reviewId)
        assertTrue(data.retryUnsaved())
        assertEquals(1, db.reviews().all().size)

        assertTrue(data.study.undo(undo))
        assertEquals(before, card(id))
        assertEquals(0, db.reviews().all().size)
    }

    /** A mark that had to wait goes back to the cards as they were before it, not to the marked ones. */
    @Test
    fun aMarkThatWaitedCanBeTakenBack() = runBlocking {
        val id = word("parler")
        val before = db.cards().forEntry(id)
        disk.full = true
        val mark = stuck { data.study.mark(id, Flag.Shaky, settings) }
        disk.full = false
        assertTrue(data.retryUnsaved())
        val undo = mark.await()
        assertEquals(before, undo.before)
        assertEquals(db.cards().forEntry(id), undo.after)

        disk.full = true
        val back = stuck { data.study.undoMark(undo) }
        disk.full = false
        assertTrue(data.retryUnsaved())
        assertTrue(back.await())
        assertEquals(before, db.cards().forEntry(id))
    }

    @Test
    fun anAnswerIsSavedAfterItsScreenCloses() = runBlocking {
        val id = word("parler")
        disk.full = true
        val before = card(id)
        stuck { data.study.grade(before, Rating.Good, settings, durationMs = 900) }.cancelAndJoin()
        disk.full = false
        assertTrue(data.retryUnsaved())
        assertEquals(1, db.reviews().all().size)
        assertEquals(1, card(id).reps)
    }

    /** A mark made after an answer that is still waiting must not be undone by it. */
    @Test
    fun changesAreSavedInTheOrderTheyWereMade() = runBlocking {
        val id = word("parler")
        val before = card(id)
        disk.full = true
        val answer = stuck { data.study.grade(before, Rating.Good, settings, durationMs = 900) }
        val mark = async(start = CoroutineStart.UNDISPATCHED) { data.study.setFlag(id, Flag.Ignored, settings) }
        val note = async(start = CoroutineStart.UNDISPATCHED) { data.deck.saveNote(id, "un mot") }
        assertFalse(data.retryUnsaved())
        disk.full = false
        assertTrue(data.retryUnsaved())
        answer.await(); mark.await(); note.await()
        assertEquals(1, card(id).reps)
        assertEquals(Flag.Ignored, card(id).flag)
        assertEquals("un mot", db.notes().all().single().text)
    }

    /** The study screen still shows the card as it was before a change that is waiting, so its answer must not undo that. */
    @Test
    fun anAnswerKeepsAMarkThatWasWaiting() = runBlocking {
        val id = word("parler")
        val before = card(id)
        disk.full = true
        val mark = stuck { data.study.setFlag(id, Flag.Ignored, settings) }
        val answer = async(start = CoroutineStart.UNDISPATCHED) { data.study.grade(before, Rating.Good, settings, durationMs = 900) }
        disk.full = false
        assertTrue(data.retryUnsaved())
        mark.await()
        val (updated, undo) = answer.await()
        assertEquals(Flag.Ignored, card(id).flag)
        assertEquals(1, card(id).reps)
        assertEquals(updated, card(id))
        assertTrue(data.study.undo(undo))
        assertEquals(Flag.Ignored, card(id).flag)
        assertEquals(0, card(id).reps)
    }

    /** Nor must it bring back the card of a word whose deletion is waiting. */
    @Test
    fun anAnswerToADeletedWordLeavesItDeleted() = runBlocking {
        val id = word("parler")
        val before = card(id)
        disk.full = true
        val deleted = stuck { data.deck.own.delete(id) }
        val answer = async(start = CoroutineStart.UNDISPATCHED) { data.study.grade(before, Rating.Good, settings, durationMs = 900) }
        disk.full = false
        assertTrue(data.retryUnsaved())
        deleted.await(); answer.await()
        assertEquals(emptyList<Any>(), db.cards().forEntry(id))
        assertEquals(0, db.reviews().all().size)
    }

    /** The lists made from the cards must not keep a word whose deletion was saved after its page closed. */
    @Test
    fun aWordDeletedAfterItsPageClosedIsGoneFromTheLists() = runBlocking {
        val kept = word("causer", "to chat")
        val id = word("papoter", "to chat")
        val entry = data.deck.getAll(listOf(kept)).getValue(kept)
        assertEquals(listOf("papoter"), data.deck.answers.sameMeaning(entry))
        disk.full = true
        stuck { data.deck.own.delete(id) }.cancelAndJoin()
        disk.full = false
        assertTrue(data.retryUnsaved())
        assertEquals(emptyList<String>(), data.deck.answers.sameMeaning(entry))
    }

    /** The next thing the learner does saves what was waiting, with no need to ask. */
    @Test
    fun whatWaitedIsSavedWithTheNextChange() = runBlocking {
        val id = word("parler")
        disk.full = true
        val answer = stuck { data.study.grade(card(id), Rating.Good, settings, durationMs = 900) }
        data.lessonProgress.record("a1-greetings", LessonScore(5, 5))
        disk.full = false
        data.study.prioritise(id)
        answer.await()
        assertTrue(data.retryUnsaved())
        assertEquals(1, db.progress().lessonRecords().size)
        assertEquals(1, db.reviews().all().size)
    }

    @Test
    fun theLearnersOwnCardIsMadeOnce() = runBlocking {
        disk.full = true
        val made = stuck { word("glombiner") }
        repeat(2) { assertFalse(data.retryUnsaved()) }
        disk.full = false
        assertTrue(data.retryUnsaved())
        assertEquals(made.await(), db.entries().custom().single().id)
    }

    @Test
    fun aListWaitsWholeAndIsAddedOnce() = runBlocking {
        val id = word("parler")
        val before = db.cards().forEntry(id)
        disk.full = true
        val made = stuck { data.deck.lists.add("Voyage", "parler\nglombiner = to glomb", listOf(data.deck.get(id)!!, Entry("", EntryType.Word, Level.A1, "glombiner", listOf("to glomb")))) }
        repeat(2) { assertFalse(data.retryUnsaved()) }
        assertEquals(0, db.freeNotes().all().size)
        disk.full = false
        assertTrue(data.retryUnsaved())
        val list = made.await()
        assertEquals(setOf("parler", "glombiner"), db.entries().custom().map { it.term }.toSet())
        assertEquals(1, db.freeNotes().all().size)
        data.deck.lists.undo(list)
        assertEquals(before, db.cards().forEntry(id))
        assertEquals(listOf("parler"), db.entries().custom().map { it.term })
        assertEquals(0, db.freeNotes().all().size)
    }

    @Test
    fun notesWaitAndAreSavedOnce() = runBlocking {
        val id = word("glombiner")
        data.deck.saveNote(id, "un")
        disk.full = true
        val made = stuck { data.deck.notes.add("Cours", "deux") }
        val deleted = async(start = CoroutineStart.UNDISPATCHED) { data.deck.own.delete(id) }
        repeat(2) { assertFalse(data.retryUnsaved()) }
        assertEquals(1, db.notes().all().size)
        disk.full = false
        assertTrue(data.retryUnsaved())
        assertEquals(made.await(), db.freeNotes().all().single().id)
        assertEquals(0, db.notes().all().size)
        data.deck.own.undelete(deleted.await())
        assertEquals("un", db.notes().all().single().text)
    }

    /** The backup itself can take the last of the room. It is a good one all the same. */
    @Test
    fun aBackupThatFillsTheDiskIsAGoodOne() = runBlocking {
        data.deckReady.value = true
        data.deck.notes.add("Cours", "un")
        val backup = File(folder, "backup.ouilearn").path
        val files = object : DocumentFiles<String> by PathFiles {
            override fun write(file: String, bytes: ByteArray) = PathFiles.write(file, bytes).also { disk.full = true }
        }
        BackupManager(files, db, data.deck, data.settings, "test", data.deckReady, data.progress).export(backup, null)
        assertFalse(data.unsaved.value)
        disk.full = false
        data.backups.reset()
        data.restore(backup, null)
        assertEquals("un", db.freeNotes().all().single().text)
    }

    /** A restore that can't be written changes nothing, on disk or on screen, and what was waiting still waits. */
    @Test
    fun aRestoreThatFailsLosesNothing() = runBlocking {
        val id = word("parler")
        data.deckReady.value = true
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        data.study.grade(card(id), Rating.Good, settings, durationMs = 900)
        data.deck.saveNote(id, "since the backup")
        data.deck.notes.add("Cours", "since the backup")
        disk.full = true
        data.lessonProgress.record("a1-greetings", LessonScore(5, 5))
        assertFalse(data.retryUnsaved())
        val before = card(id)
        val notes = db.readNotes()

        assertTrue(runCatching { data.restore(backup, null) }.exceptionOrNull() is RestoreNotSavedException)
        assertEquals(before, card(id))
        assertEquals(1, db.reviews().all().size)
        assertEquals(notes, db.readNotes())
        assertEquals(setOf("a1-greetings"), data.lessonProgress.records.value.keys)

        disk.full = false
        assertTrue(data.retryUnsaved())
        assertEquals("a1-greetings", db.progress().lessonRecords().single().lessonId)
    }

    /** The cards of the backup went in and only then did something fail: the restore has worked, so its settings come too. */
    @Test
    fun aRestoreThatFailsOnceItsCardsAreInHasWorked() = runBlocking {
        val id = word("parler")
        val before = card(id)
        data.deckReady.value = true
        data.settings.update { it.copy(newPerDay = 7) }
        data.lessonProgress.record("a1-greetings", LessonScore(5, 5))
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        data.settings.update { it.copy(newPerDay = 20) }
        data.study.grade(before, Rating.Good, settings, durationMs = 900)
        data.lessonProgress.record("a1-family", LessonScore(5, 5))
        assertTrue(data.retryUnsaved())

        disk.failsAfterwards = true
        // Only the save of the cards fails, which is the first of the restore.
        disk.onFailure = { disk.failsAfterwards = false }
        assertEquals(0, data.restore(backup, null))
        assertFalse(disk.failsAfterwards)
        assertEquals(CardState.New, card(id).state)
        assertEquals(0, db.reviews().all().size)
        // The app would otherwise save the lessons it still remembers over those of the backup.
        assertEquals(setOf("a1-greetings"), data.lessonProgress.records.value.keys)
        assertEquals(7, data.settings.current().newPerDay)
        assertFalse(data.settings.isRestoring())
    }

    /** An answer that isn't saved yet isn't in a backup either, which then says so. */
    @Test
    fun aBackupSaysWhenItLacksTheLatestChanges() = runBlocking {
        val id = word("parler")
        data.deckReady.value = true
        val backup = File(folder, "backup.ouilearn")
        disk.full = true
        val answer = stuck { data.study.grade(card(id), Rating.Good, settings, durationMs = 900) }
        assertFalse(data.backups.export(backup.path, null))
        assertEquals(0, BackupCodec().decode(backup.readBytes(), null).reviews.size)
        // With room again, the backup first saves what was waiting.
        disk.full = false
        assertTrue(data.backups.export(backup.path, null))
        assertEquals(1, BackupCodec().decode(backup.readBytes(), null).reviews.size)
        answer.join()
        disk.full = true
        data.settings.backedUp(5_000)
        assertFalse(data.unsaved.value)
    }

    /** The reviews have other ids after a restore, and an answer taken back must not stay in them. */
    @Test
    fun anAnswerInARestoredBackupCanBeTakenBack() = runBlocking {
        val id = word("parler")
        val before = card(id)
        data.deckReady.value = true
        val (_, undo) = data.study.grade(before, Rating.Good, settings, durationMs = 900)
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        data.restore(backup, null)
        assertTrue(data.study.undo(undo))
        assertEquals(before, card(id))
        assertEquals(0, db.reviews().all().size)
    }

    /** The backup is in, so saying that it couldn't be read would be wrong. */
    @Test
    fun aRestoreThatCannotFinishAtOnceHasWorked() = runBlocking {
        word("parler")
        data.deckReady.value = true
        val backup = File(folder, "backup.ouilearn").path
        data.lessonProgress.record("a1-greetings", LessonScore(5, 5))
        data.settings.update { it.copy(lessonCards = true) }
        data.triageHistory.push("bus", Sort.Familiar)
        data.backups.export(backup, null)
        db.useWriterConnection { it.usePrepared("CREATE TRIGGER broken BEFORE UPDATE ON cards WHEN NEW.priority > OLD.priority BEGIN SELECT RAISE(ABORT, 'broken'); END") { row -> row.step() } }
        val sentence = Entry(id = "ls-bonjour", type = EntryType.Sentence, level = Level.A1, term = "Bonjour !", en = listOf("Hello!"), tags = listOf("a1-greetings"))
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "", entries = listOf(sentence)))
        assertEquals(0, data.restore(backup, null))
        assertEquals(listOf("Could not add the sentences of passed lessons"), errors)
        assertEquals(emptyList<Any>(), data.triageHistory.all())
    }

    /** The note is still waiting when the page it was written on has closed, so the next one shows it. */
    @Test
    fun aNoteThatWaitsIsShownAfterItsPageCloses() = runBlocking {
        val id = word("parler")
        disk.full = true
        val note = launch(start = CoroutineStart.UNDISPATCHED) { data.deck.saveNote(id, "un mot") }
        withTimeout(30_000) { data.unsaved.first { it } }
        note.cancel()
        delay(100)
        assertEquals("un mot", data.deck.notes.observeOnWord(id).first())
        disk.full = false
        assertTrue(data.retryUnsaved())
        note.join()
        assertEquals(emptyMap<String, String>(), data.deck.notes.unsavedOnWords.value)
        assertEquals("un mot", data.deck.notes.observeOnWord(id).first())
    }

    /** What was waiting belongs to the progress a restore replaces, so it must not land in the restored one. */
    @Test
    fun aRestoreDropsWhatWasWaiting() = runBlocking {
        val id = word("parler")
        data.deckReady.value = true
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        disk.full = true
        val answer = stuck { data.study.grade(card(id), Rating.Good, settings, durationMs = 900) }
        data.lessonProgress.record("a1-greetings", LessonScore(5, 5))
        assertFalse(data.retryUnsaved())
        disk.full = false
        data.progress.replacing(all = true) {
            data.progress.activity.replace(BackupActivity(genderRight = 7))
        }
        assertFalse(data.unsaved.value)
        assertTrue(data.retryUnsaved())
        answer.join()
        assertEquals(7, data.activityProgress.totals.value.genderRight)
        assertEquals(1, db.reviews().all().size)
    }

    /** The answer went in and only then did something fail: trying again must not count it twice. */
    @Test
    fun anAnswerThatWentInBeforeTheFailureIsNotSavedTwice() = runBlocking {
        val id = word("parler")
        val before = card(id)
        disk.failsAfterwards = true
        val answer = stuck { data.study.grade(before, Rating.Good, settings, durationMs = 900) }
        assertEquals(1, db.reviews().all().size)
        disk.failsAfterwards = false
        assertTrue(data.retryUnsaved())
        val (updated, undo) = answer.await()
        assertEquals(updated, card(id))
        assertEquals(undo.reviewId, db.reviews().all().single().id)

        disk.failsAfterwards = true
        val undone = stuck { data.study.undo(undo) }
        disk.failsAfterwards = false
        assertTrue(data.retryUnsaved())
        assertTrue(undone.await())
        assertEquals(before, card(id))
        assertEquals(0, db.reviews().all().size)
    }

    /** Sorting's Undo goes on to an earlier word when this one wasn't put back, so it must say that it was. */
    @Test
    fun aSortTakenBackBeforeTheFailureCounts() = runBlocking {
        val id = word("parler")
        data.study.setFlag(id, Flag.Mastered, settings)
        disk.failsAfterwards = true
        val undone = stuck { data.study.undoSort(listOf(id), Sort.Familiar) }
        disk.failsAfterwards = false
        assertTrue(data.retryUnsaved())
        assertEquals(listOf(id), undone.await())
        assertEquals(CardState.New, card(id).state)
    }

    /** The two cards were joined and only then did something fail: trying again must not take the way back. */
    @Test
    fun cardsJoinedBeforeTheFailureCanStillBeTakenApart() = runBlocking {
        val id = word("glombiner")
        val card = Entry(id = "glombiner", type = EntryType.Word, level = Level.A1, term = "glombiner", en = listOf("to glombiner"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(card)))
        data.deck.saveNote(id, "un")
        val same = SameCards(data.deck.get(id)!!, card)
        val before = db.cards().all().toSet()
        disk.failsAfterwards = true
        val joining = stuck { data.deck.joiner.join(same) }
        disk.failsAfterwards = false
        assertTrue(data.retryUnsaved())
        val joined = joining.await()!!
        assertEquals(mapOf("glombiner" to "un"), db.notes().all().associate { it.entryId to it.text })

        disk.failsAfterwards = true
        val undone = stuck { data.deck.joiner.undo(joined) }
        disk.failsAfterwards = false
        assertTrue(data.retryUnsaved())
        undone.await()
        assertEquals(before, db.cards().all().toSet())
        assertEquals(mapOf(id to "un"), db.notes().all().associate { it.entryId to it.text })
    }

    /** Something graver than a failed save goes to whoever asked for it, and later changes are still saved. */
    @Test
    fun anErrorDoesNotStopLaterSaves() = runBlocking {
        val writer = data.progress.writer
        assertTrue(runCatching { writer.save { throw OutOfMemoryError("test") } }.exceptionOrNull() is OutOfMemoryError)
        assertEquals(2, withTimeout(30_000) { writer.save { 2 } })
    }

    @Test
    fun aSettingIsKeptUntilItCanBeSaved() = runBlocking {
        disk.full = true
        val change = stuck { data.settings.update { it.copy(newPerDay = 3) } }
        // What the app notes for itself fails at once, so a start never waits for it.
        assertTrue(runCatching { data.settings.record { it.copy(lastAutoBackup = 1) } }.exceptionOrNull() is IOException)
        disk.full = false
        assertTrue(data.retryUnsaved())
        change.await()
        assertEquals(3, data.settings.current().newPerDay)
    }

    /** A mistake in the app shows as one: it is not kept, and the changes after it are saved. */
    @Test
    fun onlyStorageFailuresWait() = runBlocking {
        val writer = data.progress.writer
        val failure = runCatching { writer.save { error("a mistake") } }.exceptionOrNull()
        assertEquals("a mistake", failure?.message)
        assertFalse(data.unsaved.value)
        assertEquals(2, writer.save { 2 })
        val constraint = SQLiteException("Error code: 1555, message: UNIQUE constraint failed: reviews.id")
        assertFalse(ProgressWriter.isStorageFailure(constraint))
        // As Android's SQLite writes it.
        assertTrue(ProgressWriter.isStorageFailure(SQLiteException("database or disk is full (code 13 SQLITE_FULL)")))
        assertTrue(ProgressWriter.isStorageFailure(SQLiteException("disk I/O error (code 778 SQLITE_IOERR_WRITE[778])")))
    }

    private class Disk {
        /** Nothing can be written. */
        @Volatile var full = false

        /** The next changes are written, and then fail all the same. */
        @Volatile var failsAfterwards = false

        /** Runs as a change fails after it was written. */
        var onFailure = {}

        fun error() = SQLiteException("Error code: 13, message: database or disk is full")
    }

    private class DriverOn(private val disk: Disk, private val driver: SQLiteDriver) : SQLiteDriver by driver {
        override fun open(fileName: String): SQLiteConnection {
            val connection = driver.open(fileName)
            return object : SQLiteConnection by connection {
                private var changesBefore = 0L

                private fun changes(): Long = connection.prepare("SELECT total_changes()").use { it.step(); it.getLong(0) }

                override fun prepare(sql: String): SQLiteStatement {
                    val statement = connection.prepare(sql)
                    if (sql.startsWith("BEGIN")) return object : SQLiteStatement by statement {
                        override fun step(): Boolean {
                            changesBefore = changes()
                            return statement.step()
                        }
                    }
                    // Room notes in memory which tables a page follows, and that needs no room on the disk.
                    if (sql.startsWith("INSERT OR IGNORE INTO room_table_modification_log")) return object : SQLiteStatement by statement {
                        override fun step(): Boolean {
                            val before = changes()
                            return statement.step().also { changesBefore += changes() - before }
                        }
                    }
                    if (!sql.startsWith("END TRANSACTION")) return statement
                    return object : SQLiteStatement by statement {
                        override fun step(): Boolean {
                            // One that only read has nothing to write, so it ends well on a full disk too.
                            if (disk.full && changes() != changesBefore) throw disk.error()
                            return statement.step().also { if (disk.failsAfterwards) { disk.onFailure(); throw disk.error() } }
                        }
                    }
                }
            }
        }
    }

    private class StoreOn(private val disk: Disk, private val store: DataStore<Preferences>) : DataStore<Preferences> by store {
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            if (disk.full) throw IOException("No space left on device")
            return store.updateData(transform)
        }
    }
}
