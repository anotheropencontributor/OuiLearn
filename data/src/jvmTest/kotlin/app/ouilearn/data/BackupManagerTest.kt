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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.backup.BackupNoteDate
import app.ouilearn.core.backup.BackupReview
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackupManagerTest {
    private lateinit var db: OuiDatabase
    private val deckReady = MutableStateFlow(false)
    private lateinit var manager: BackupManager<File>
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private lateinit var deck: DeckRepository
    private val lessons get() = progress.lessons
    private val gender get() = progress.gender
    private val activity get() = progress.activity

    @Before
    fun setUp() {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        progress = testProgress(db)
        deck = DeckRepository(db, settings, ContentRepository(SourceAssets()))
        manager = BackupManager(PlainFiles, db, deck, settings, "test", deckReady, progress)
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private fun card(entryId: String) = BackupCard(
        entryId = entryId, direction = Direction.Recognition.key, state = CardState.Review.name, step = 0,
        stability = 30.0, difficulty = 5.0, due = 1L, lastReview = 1L, reps = 4, lapses = 0, flag = "None", introducedAt = 1L,
    )

    private fun backupFile(vararg cards: BackupCard, activity: BackupActivity? = BackupActivity(listOf("cigale-fourmi-simple"), 40, 2, 1, 21)): File {
        val backup = Backup(
            createdAt = 1L, appVersion = "test", cards = cards.toList(), reviews = emptyList(), notes = mapOf("bundled" to "rhymes with bus"),
            lessons = listOf(BackupLesson("a1-cafe", correct = 8, total = 9, runs = 2, lastRun = 5L)),
            genderMissed = listOf("bundled"),
            activity = activity,
        )
        val file = File.createTempFile("backup", ".json", tempDir()).apply { writeBytes(BackupCodec().encode(backup)) }
        return file
    }

    @Test
    fun restoreWaitsForTheDecksAndKeepsEverything() = runBlocking {
        val uri = backupFile(card("bundled"), card("from-a-newer-version"))
        val restore = async { manager.import(uri, null) }
        deckReady.subscriptionCount.first { it > 0 }
        assertFalse("restore must wait for the decks", restore.isCompleted)

        val entry = Entry(id = "bundled", type = EntryType.Word, level = Level.A1, term = "bus", en = listOf("bus"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(entry)))
        deckReady.value = true
        restore.await()

        val restored = db.cards().all().filter { it.direction == Direction.Recognition }.associateBy { it.entryId }
        assertEquals(CardState.Review, restored.getValue("bundled").state)
        assertEquals(30.0, restored.getValue("from-a-newer-version").stability, 0.0)
        assertEquals("rhymes with bus", db.notes().all().single().text)
        assertEquals(8, lessons.records.value.getValue("a1-cafe").best.correct)
        assertEquals(2, lessons.records.value.getValue("a1-cafe").runs)
        assertEquals(setOf("bundled"), gender.missed())
        assertEquals(ActivityTotals(setOf("cigale-fourmi-simple"), 40, 2, 1, 21), activity.totals.value)
    }

    /**
     * Years of reviews restore in seconds while a screen watches the tables. In one call, the reviews
     * all went in under one savepoint, and SQLite slowed with every row such a savepoint held while
     * an open screen's change triggers were in place: 50,000 reviews took 20 seconds, 250,000 more
     * than ten minutes. The limit here is far above what a restore in chunks takes.
     */
    /** A lesson's sentences go out only once they are cards. */
    @Test
    fun theFileForAnkiHasEveryWordOrTheOnesStarted() = runBlocking {
        fun entry(id: String, type: EntryType = EntryType.Word) = Entry(id = id, type = type, level = Level.A1, term = id, en = listOf("the $id"))
        val entries = listOf(entry("bus"), entry("train"), entry("passed", EntryType.Sentence), entry("waiting", EntryType.Sentence))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        deck.own.save(entry("").copy(term = "papoter", en = listOf("to chat")))
        val now = System.currentTimeMillis()
        val card = CardEntity("bus", Direction.Recognition, state = CardState.Review, step = 0, stability = 3.0, difficulty = 5.0, due = now, lastReview = now, reps = 1, lapses = 0)
        db.cards().upsertAll(listOf(card, card.copy(entryId = "passed")))
        deckReady.value = true

        suspend fun exported(onlyStarted: Boolean): Set<String> {
            val file = File.createTempFile("words", ".txt", tempDir())
            manager.exportAnki(file, onlyStarted)
            return file.readLines().filterNot { it.startsWith("#") }.map { it.substringBefore('\t') }.toSet()
        }
        assertEquals(setOf("bus", "train", "passed", "papoter"), exported(onlyStarted = false))
        assertEquals(setOf("bus", "passed"), exported(onlyStarted = true))
    }

    @Test
    fun aLongHistoryRestoresQuicklyWhileAScreenIsOpen() = runBlocking {
        // A database file, in write-ahead log mode as on every platform: one in memory doesn't slow down.
        val db = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(File(tempDir(), OuiDatabase.NAME).path))
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val progress = testProgress(db)
        val manager = BackupManager(PlainFiles, db, DeckRepository(db, settings, ContentRepository(SourceAssets())), settings, "test", deckReady, progress)
        val entry = Entry(id = "bundled", type = EntryType.Word, level = Level.A1, term = "bus", en = listOf("bus"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(entry)))
        deckReady.value = true
        val count = 80_000
        val reviews = List(count) { BackupReview("bundled", Direction.Recognition.key, 1_000L + it, 3, CardState.Review.name, 1440, 5000) }
        db.reviews().insertAll(reviews.map { it.toEntityOrNull()!! })
        val backup = Backup(createdAt = 1L, appVersion = "test", cards = listOf(card("bundled")), reviews = reviews)
        val file = File.createTempFile("backup", ".json", tempDir()).apply { writeBytes(BackupCodec().encode(backup)) }
        // A screen watching the reviews, as Today and Progress do.
        val shown = CompletableDeferred<Unit>()
        val watching = launch { db.reviews().observeQuarterHours().collect { shown.complete(Unit) } }
        shown.await()
        val started = System.nanoTime()
        manager.import(file, null)
        val seconds = (System.nanoTime() - started) / 1e9
        watching.cancelAndJoin()
        assertEquals(count, db.reviews().all().size)
        progress.flush()
        db.close()
        assertTrue("restoring $count reviews took $seconds s", seconds < 15)
    }

    @Test
    fun listeningCardsComeBackOnlyWhenTheBackupHasThemOn() = runBlocking {
        val entry = Entry(id = "bundled", type = EntryType.Word, level = Level.A1, term = "bus", en = listOf("bus"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(entry)))
        deckReady.value = true
        fun listening() = runBlocking { db.cards().all().filter { it.direction == Direction.Listening } }

        manager.import(backupFile(card("bundled")), null)
        assertTrue(listening().isEmpty())

        val on = Backup(createdAt = 1L, appVersion = "test", cards = listOf(card("bundled").copy(flag = "Shaky")), reviews = emptyList(), settings = mapOf("listening_cards" to "true"))
        manager.import(File.createTempFile("backup", ".json", tempDir()).apply { writeBytes(BackupCodec().encode(on)) }, null)
        assertEquals("None", listening().single().flag.name)
    }

    @Test
    fun practiceCountsGoIntoBackups() = runBlocking {
        deckReady.value = true
        activity.markReading("corbeau-renard-simple", true, now = 6)
        activity.recordConjugationRight(VerbTense.Present)
        activity.recordGenderRight()
        val file = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(file, null)
        val saved = BackupCodec().decode(file.readBytes(), null).activity
        assertEquals(BackupActivity(listOf("corbeau-renard-simple"), 1, 0, 0, 1, readingDates = mapOf("corbeau-renard-simple" to 6)), saved)
    }

    /** The rest days belong to the routine, so they come and go with it. The last one can be today, past the checked days. */
    @Test
    fun restDaysGoThroughABackup() = runBlocking {
        deckReady.value = true
        suspend fun set(state: ActivityProgress.State) = progress.replacing { ActivityProgress.save(db, state) }
        // Without the name of the restore that brought it.
        suspend fun readState() = ActivityProgress.read(db).copy(restored = Long.MIN_VALUE)
        val state = ActivityProgress.State(restDays = setOf(20_801, 20_808), restChecked = 20_807)
        set(state)
        assertFalse("days without anything to do are nothing to back up", manager.hasProgress())
        val file = exported()
        val saved = BackupCodec().decode(file.readBytes(), null).activity!!
        assertEquals(listOf(20_801L, 20_808L) to 20_807L, saved.restDays to saved.restDaysThrough)

        set(ActivityProgress.State(restDays = setOf(1), restChecked = 5))
        manager.import(file, null)
        assertEquals(state, readState())
        assertEquals(state, testProgress(db).also { it.load() }.activity.export().let { ActivityProgress.State(restDays = it.restDays!!.toSet(), restChecked = it.restDaysThrough!!) })

        // A file that was changed by hand can't have days before there were any.
        manager.import(backupFile(activity = BackupActivity(goalDays = listOf(3), goalDaysThrough = -5, restDays = listOf(3), restDaysThrough = Long.MIN_VALUE + 1)), null)
        assertEquals(ActivityProgress.State(goalDays = setOf(3), restDays = setOf(3)), readState())

        // One from 1.2.0 has none, and those here belonged to the routine that it replaces.
        manager.import(backupFile(activity = BackupActivity()), null)
        assertEquals(ActivityProgress.State(), readState())
        assertNull(activity.export().restDays)
        set(state)
        manager.reset()
        assertEquals(emptyList<Long>(), db.progress().restDays())
    }

    @Test
    fun datesOfLessonsAndTextsGoThroughABackup() = runBlocking {
        deckReady.value = true
        lessons.record("a1-cafe", LessonScore(9, 9), now = 5)
        activity.markReading("la-parure", true, now = 6)
        lessons.mark("a1-bonjour", true, now = 7)
        val file = exported()
        manager.reset()
        manager.import(file, null)
        assertEquals(mapOf("a1-bonjour" to 7L), lessons.markDates)
        assertEquals(5L, lessons.records.value.getValue("a1-cafe").doneAt)
        assertEquals(mapOf("la-parure" to 6L), activity.totals.value.readingDates)
        assertEquals(1, decoded(file).version)

        // One from 1.2.0 says nothing about them, and the day of the restore is not the day they were done.
        manager.import(backupFile(), null)
        assertNull(lessons.records.value.getValue("a1-cafe").doneAt)
        assertEquals(emptyMap<String, Long>(), lessons.markDates)
        assertEquals(emptyMap<String, Long>(), activity.totals.value.readingDates)
        assertTrue(activity.totals.value.readingsDone.isNotEmpty())
    }

    @Test
    fun missedGendersKeepTheirOrderThroughABackup() = runBlocking {
        deckReady.value = true
        // Oldest first: past 200 missed words, the oldest leaves the list first, after a restore too.
        listOf("table", "arbre", "maison").forEach { gender.record(it, correct = false) }
        val file = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(file, null)
        assertEquals(listOf("table", "arbre", "maison"), BackupCodec().decode(file.readBytes(), null).genderMissed)
        manager.import(file, null)
        assertEquals(listOf("table", "arbre", "maison"), gender.missed().toList())
    }

    @Test
    fun backupsAreCompressedUnlessTheSettingIsOff() = runBlocking {
        deckReady.value = true
        gender.record("table", correct = false)
        val packed = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(packed, null)
        assertTrue(BackupFile.isGzipped(packed.readBytes()))

        settings.update { it.copy(compressBackups = false) }
        val plain = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(plain, null)
        assertEquals('{'.code.toByte(), plain.readBytes().first())
        assertEquals("false", BackupCodec().decode(plain.readBytes(), null).settings["compress_backups"])
        // A password compresses whatever the setting says.
        val sealed = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(sealed, "correct horse".toCharArray())
        assertTrue(BackupCodec().isEncrypted(sealed.readBytes()))

        gender.clear()
        manager.import(packed, null)
        assertEquals(setOf("table"), gender.missed())
        assertTrue(settings.current().compressBackups)
        manager.import(plain, null)
        assertFalse(settings.current().compressBackups)
    }

    @Test
    fun aBackupWithoutPracticeCountsKeepsTheDevicesCounts() = runBlocking {
        deckReady.value = true
        activity.recordConjugationRight(VerbTense.Present)
        manager.import(backupFile(activity = null), null)
        assertEquals(1, activity.totals.value.conjugationRight)
    }

    @Test
    fun negativePracticeCountsFromABackupAreClamped() = runBlocking {
        deckReady.value = true
        manager.import(backupFile(activity = BackupActivity(genderRight = -5, conjugationRight = -1)), null)
        assertEquals(ActivityTotals(), activity.totals.value)
    }

    @Test
    fun aFailedRestoreStillWipesThePassword() = runBlocking {
        val backup = Backup(createdAt = 1L, appVersion = "test", cards = emptyList(), reviews = emptyList())
        val file = File.createTempFile("encrypted", ".ouilearn", tempDir()).apply {
            writeBytes(BackupCodec().encode(backup, "correct horse".toCharArray()))
        }
        val wrong = "wrong horse".toCharArray()
        val failure = runCatching { manager.import(file, wrong) }.exceptionOrNull()
        assertTrue(failure is BackupException.WrongPassword)
        assertTrue(wrong.all { it == ' ' })
    }

    @Test
    fun aFileThatIsNotABackupIsRefusedAsOne() = runBlocking {
        val photo = File.createTempFile("photo", ".jpg", tempDir()).apply { writeBytes(byteArrayOf(-1, -40, -1, -32, 0, 16)) }
        val failure = runCatching { manager.import(photo, null) }.exceptionOrNull()
        assertTrue(failure is BackupException.Unsupported)
    }

    @Test
    fun anEmptyFileIsADamagedBackup() = runBlocking {
        val empty = File.createTempFile("empty", ".ouilearn", tempDir())
        assertTrue(runCatching { manager.import(empty, null) }.exceptionOrNull() is BackupException.Damaged)
    }

    /** The pages that show dates would stop on them. */
    @Test
    fun daysOutsideTheCalendarAreLeftOut() = runBlocking {
        deckReady.value = true
        val days = listOf(Long.MIN_VALUE, -1L, 20_000L, Long.MAX_VALUE)
        manager.import(backupFile(activity = BackupActivity(routineDays = days, goalDays = days, goalDaysThrough = 20_000L, restDays = days, restDaysThrough = 20_000L)), null)
        val state = ActivityProgress.read(db)
        assertEquals(listOf(setOf(20_000L), setOf(20_000L), setOf(20_000L)), listOf(state.goalDays, state.restDays, state.routineDays))
    }

    @Test
    fun aBackupIsLookedIntoWithoutChangingAnything() = runBlocking {
        deckReady.value = true
        install("here", "marked")
        db.cards().upsert(db.cards().all().first { it.entryId == "marked" }.copy(flag = Flag.Mastered))
        val before = db.cards().all()
        val look = manager.look(backupFile(card("lx-one"), card("lx-one").copy(direction = "EnToFr"), card("lx-two"), card("lx-new").copy(state = "New")), null)
        assertEquals(BackupLook(null, 2, 1), look)
        assertEquals(before, db.cards().all())
    }

    @Test
    fun aBackupSavedAgainWithAByteOrderMarkRestores() = runBlocking {
        deckReady.value = true
        val saved = backupFile()
        saved.writeBytes(byteArrayOf(-17, -69, -65) + saved.readBytes())
        manager.import(saved, null)
        assertEquals(8, lessons.records.value.getValue("a1-cafe").best.correct)
    }

    @Test
    fun aGzippedBackupRestores() = runBlocking {
        deckReady.value = true
        val saved = backupFile()
        saved.writeBytes(ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(saved.readBytes()) } }.toByteArray())
        assertFalse(manager.isEncrypted(saved))
        manager.import(saved, null)
        assertEquals(8, lessons.records.value.getValue("a1-cafe").best.correct)
    }

    @Test
    fun aBackupIsFinishedWhenTheScreenThatAskedForItCloses() = runBlocking {
        val file = File.createTempFile("export", ".ouilearn", tempDir())
        // The decks aren't ready, so the export is still waiting when its caller is cancelled.
        val export = launch(start = CoroutineStart.UNDISPATCHED) { manager.export(file, null) }
        export.cancel()
        deckReady.value = true
        export.join()
        assertEquals("test", BackupCodec().decode(file.readBytes(), null).appVersion)
    }

    @Test
    fun onlyAnAppWithSomethingStudiedHasProgress() = runBlocking {
        val entry = Entry(id = "bundled", type = EntryType.Word, level = Level.A1, term = "bus", en = listOf("bus"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(entry)))
        deckReady.value = true
        settings.update { it.copy(onboarded = true, newPerDay = 5) }
        assertFalse(manager.hasProgress())

        activity.recordConjugationRight(VerbTense.Present)
        assertTrue(manager.hasProgress())
        manager.reset()
        assertFalse(manager.hasProgress())

        manager.import(backupFile(card("bundled"), activity = null), null)
        assertTrue(manager.hasProgress())
        manager.reset()
        assertFalse(manager.hasProgress())

        db.notes().upsert(listOf(NoteEntity("bundled", "rhymes with bus", 1L)))
        assertTrue(manager.hasProgress())
    }

    private suspend fun install(vararg ids: String) {
        val entries = ids.map { Entry(id = it, type = EntryType.Word, level = Level.A1, term = it, en = listOf("$it in English")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        deckReady.value = true
    }

    private suspend fun exported(): File = File.createTempFile("export", ".ouilearn", tempDir()).also { manager.export(it, null) }

    private suspend fun notes() = db.notes().all().associate { it.entryId to it.text }

    @Test
    fun notesAndOwnCardsComeBackAfterAReset() = runBlocking {
        install("bus")
        val own = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "papoter", en = listOf("to chat")))
        deck.saveNote("bus", " rhymes with « plus »\nsee « autobus » ")
        deck.saveNote(own, "familier")
        val before = notes()
        assertEquals(mapOf("bus" to "rhymes with « plus »\nsee « autobus »", own to "familier"), before)
        val file = exported()
        manager.reset()
        assertEquals(emptyMap<String, String>(), notes())
        assertTrue(db.entries().custom().isEmpty())

        manager.import(file, null)
        assertEquals(before, notes())
        assertEquals("papoter", deck.own.all().single().term)
        assertEquals("the format every version since 0.1.0 reads", 1, BackupCodec().decode(file.readBytes(), null).version)
    }

    private suspend fun ownCard(term: String) = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = term, en = listOf("to chat")))

    private fun decoded(file: File) = BackupCodec().decode(file.readBytes(), null)

    /** Every field of a free note, its links and words, and the dates of a note on a word. */
    @Test
    fun everythingAboutNotesGoesThroughABackup() = runBlocking {
        install("bus")
        deck.saveNote("bus", "un")
        val id = deck.notes.add("Cours", "l’imparfait", links = listOf(NoteLinkKind.Lesson to "a2-imparfait", NoteLinkKind.Reading to "cigale-fourmi-simple"))
        deck.notes.addWord(id, "bus")
        deck.notes.add("Bonjour !", "Hello!", NoteKind.Kept)
        deck.notes.keep("-ille", "usually feminine", NotePage(NoteLinkKind.Ending, "ille"))
        exported()
        deck.saveNote("bus", "deux")
        deck.notes.edit(id, "Cours", "l’imparfait et le passé composé")
        val file = exported()
        val before = db.readNotes()
        assertEquals("the text of the first backup and this one", 2, before.free.first { it.id == id }.versions.size)
        assertEquals(2, decoded(file).version)

        manager.reset()
        assertEquals(LearnerNotes(), db.readNotes())
        assertEquals(0, db.freeNotes().versions().size + db.freeNotes().links().size + db.freeNotes().words().size)
        assertEquals(0, manager.import(file, null))
        assertEquals(before, db.readNotes())
        assertTrue(deck.notes.isKept("-ille", NotePage(NoteLinkKind.Ending, "ille")).first())
        // Once more changes nothing, and neither does it after a new backup.
        assertEquals(0, manager.import(file, null))
        manager.import(exported(), null)
        assertEquals(before, db.readNotes())
    }

    @Test
    fun aRestoreKeepsTheNotesTheBackupDoesNotHave() = runBlocking {
        install("bus", "chat", "gare")
        deck.saveNote("bus", "un")
        deck.saveNote("gare", "effacé plus tard")
        val file = exported()
        deck.saveNote("bus", "un, et corrigé depuis")
        deck.saveNote("chat", "nouveau")
        deck.saveNote("gare", "")
        val id = deck.notes.add("Cours", "nouveau aussi")

        deck.notes.add("", "")
        assertEquals("one opened and left empty isn't counted", 2, manager.import(file, null))
        assertEquals(mapOf("bus" to "un, et corrigé depuis", "chat" to "nouveau", "gare" to "effacé plus tard"), notes())
        assertEquals(id, db.readNotes().free.single { it.title == "Cours" }.id)
        assertEquals(emptyMap<String, Long>(), db.deletedNotes())
        assertEquals("without free notes, the format every version since 0.1.0 reads", 1, decoded(file).version)
    }

    /** The card goes, as every one made since the backup does, so its note would have no page to be read on. */
    @Test
    fun aNoteOnAnOwnCardThatARestoreTakesAwayBecomesAFreeNote() = runBlocking {
        install("bus")
        val file = exported()
        val own = ownCard("papoter")
        deck.saveNote(own, "familier")
        val withCard = exported()
        assertEquals(1, manager.import(file, null))
        assertTrue(notes().isEmpty() && deck.own.all().isEmpty())
        val note = db.readNotes().free.single()
        assertEquals("papoter" to "familier", note.title to note.text)

        // The card comes back with its note, which isn't there twice.
        assertEquals(0, manager.import(withCard, null))
        assertEquals(mapOf(own to "familier"), notes())
        assertEquals(emptyList<Any>(), db.readNotes().free)
        manager.import(file, null)
        assertEquals(listOf(note), db.readNotes().free)

        // What the learner added since stays, and so does a later text of the card's own note.
        deck.notes.edit(note.id, "papoter", "familier, comme bavarder")
        assertEquals(1, manager.import(withCard, null))
        assertEquals("familier, comme bavarder", db.readNotes().free.single().text)
    }

    @Test
    fun aNoteOnAnOwnCardThatWasRewrittenBecomesOneFreeNote() = runBlocking {
        install("bus")
        val file = exported()
        val own = ownCard("papoter")
        deck.saveNote(own, "familier")
        val withCard = exported()
        manager.import(file, null)
        val old = exported()
        manager.import(withCard, null)
        deck.saveNote(own, "argot")
        manager.import(file, null)
        manager.import(old, null)
        assertEquals(listOf("argot"), db.readNotes().free.map { it.text })
    }

    /** A backup from before two words became one, with a note on each. */
    @Test
    fun notesThatMeetOnOneWordAreJoinedOnce() = runBlocking {
        val (from, to) = deck.content.idChanges().entries.renamed.entries.first()
        install(to)
        val dates = mapOf(from to BackupNoteDate(5), to to BackupNoteDate(6))
        val backup = Backup(createdAt = 1_000, appVersion = "test", cards = emptyList(), reviews = emptyList(), notes = mapOf(from to "vieux", to to "neuf"), noteDates = dates)
        val file = File.createTempFile("backup", ".ouilearn", tempDir()).apply { writeBytes(BackupCodec().encode(backup, null)) }
        manager.import(file, null)
        assertEquals(mapOf(to to "neuf\n\nvieux"), notes())
        deck.saveNote(to, "réécrit")
        manager.import(file, null)
        assertEquals(mapOf(to to "réécrit"), notes())
    }

    /** Two of these would add up to more minutes than a number can hold, and Today couldn't open. */
    @Test
    fun anAnswerThatTookImpossiblyLongLeavesTodayOpen() = runBlocking {
        deckReady.value = true
        val reviews = listOf(Long.MAX_VALUE, Long.MAX_VALUE, -5L).mapIndexed { i, took ->
            BackupReview("bundled", Direction.Recognition.key, 1_000L + i, 3, CardState.Review.name, 1440, took)
        }
        val file = File.createTempFile("backup", ".json", tempDir())
        file.writeBytes(BackupCodec().encode(Backup(createdAt = 1L, appVersion = "test", cards = emptyList(), reviews = reviews)))
        manager.import(file, null)
        assertEquals(3, StatsRepository(db, settings).overview().first().totalReviews)
    }

    /** A damaged file with no date for its note, and one for itself that can't be counted up from. */
    @Test
    fun aNoteFromABackupWithAnImpossibleDateCanBeChanged() = runBlocking {
        install("bus")
        val backup = Backup(createdAt = Long.MAX_VALUE, appVersion = "test", cards = emptyList(), reviews = emptyList(), notes = mapOf("bus" to "un"))
        val file = File.createTempFile("backup", ".ouilearn", tempDir()).apply { writeBytes(BackupCodec().encode(backup, null)) }
        manager.import(file, null)
        val taken = db.readNotes().onWords.getValue("bus").updatedAt!!
        deck.saveNote("bus", "deux")
        assertTrue(db.readNotes().onWords.getValue("bus").updatedAt!! > taken)
    }

    /** Backups made by 1.2.0 and earlier: no dates, and every note on a word. */
    @Test
    fun aBackupWithoutDatesLosesNoNote() = runBlocking {
        install("bundled", "chat")
        db.notes().upsert(listOf(NoteEntity("bundled", "écrit ici", 5), NoteEntity("chat", "ici", 6)))
        val file = backupFile(card("bundled"))
        assertEquals(1, manager.import(file, null))
        val once = mapOf("bundled" to "écrit ici\n\nrhymes with bus", "chat" to "ici")
        assertEquals(once, notes())
        assertEquals(1, manager.import(file, null))
        assertEquals(once, notes())
    }

    @Test
    fun notesCanBeReadFromABackupOnTheirOwn() = runBlocking {
        install("bus")
        deck.saveNote("bus", "un")
        deck.notes.add("Cours", "deux")
        val file = File.createTempFile("export", ".ouilearn", tempDir())
        manager.export(file, "secret".toCharArray())
        manager.reset()
        db.cards().upsertAll(db.cards().forEntry("bus").map { it.copy(reps = 7) })
        val taken = deck.notes.take(manager.readNotes(file, "secret".toCharArray()))
        assertEquals(2, taken.added)
        assertEquals(mapOf("bus" to "un"), notes())
        assertTrue("only the notes come over", db.cards().forEntry("bus").all { it.reps == 7 })
    }

    /** A text goes with the notes, and with nothing but the notes. 1.2.0 refuses a file of version 2, so none can be lost there unseen. */
    @Test
    fun ownTextsGoThroughABackup() = runBlocking {
        deckReady.value = true
        val texts = OwnTexts(deck.notes, settings)
        val text = OwnText("Une chanson", listOf(OwnParagraph("Un vers\nUn autre", "A line\nAnother"), OwnParagraph("La fin.")), "A Song", Level.B1, "Un ami")
        val id = texts.add(text)
        activity.markReading(id, true)
        settings.update { it.copy(routine = it.routine.plusSteps(Routine(items = listOf(RoutineItem(RoutineKind.NamedText, of = id))))) }
        progress.flush()
        val file = exported()
        assertEquals(2, decoded(file).version)
        assertEquals("Text", decoded(file).freeNotes.single().kind)

        manager.reset()
        assertEquals(emptyList<ReadingText>(), texts.all())
        assertEquals(0, manager.import(file, null))
        assertEquals(text, texts.get(id)?.own)
        assertTrue(id in activity.totals.value.readingsDone)
        assertTrue(settings.current().routine.items.any { it.of == id })

        // One added since stays, and the notes alone bring the text too.
        val other = texts.add(text.copy(title = "Une autre"))
        assertEquals(1, manager.import(file, null))
        assertEquals(setOf(id, other), texts.all().map { it.id }.toSet())
        manager.reset()
        assertEquals(1, deck.notes.take(manager.readNotes(file, null)).added)
        assertEquals(text, texts.all().single().own)
    }

    /** A routine in weeks goes with the notes, and the week in use still knows which one it is. */
    @Test
    fun aRoutineInWeeksGoesThroughABackup() = runBlocking {
        deckReady.value = true
        val content = ContentRepository(SourceAssets())
        val courses = Courses(deck.notes, OwnTexts(deck.notes, settings), content, settings)
        val course = Course("Hiver", listOf(CourseWeek(1, about = "Food", items = listOf(RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(1, 3)))), CourseWeek(2)))
        val id = courses.keep(course).id
        val routines = Routines(settings, activity, weekOf = courses::weekOf)
        routines.use(course.weeks.first().toUse(course.name, id))
        progress.flush()
        val file = exported()
        assertEquals("Course", decoded(file).freeNotes.single().kind)

        manager.reset()
        assertEquals(emptyList<KeptCourse>(), courses.all())
        assertEquals(0, manager.import(file, null))
        assertEquals(listOf(KeptCourse(id, course)), courses.all())
        assertEquals(id to 1, settings.current().routine.let { it.course to it.week })
        assertTrue(routines.isHeld(settings.current().routine))
    }

    @Test
    fun aFreeNoteAloneIsProgress() = runBlocking {
        deckReady.value = true
        assertFalse(manager.hasProgress())
        deck.notes.add("Cours", "")
        assertTrue(manager.hasProgress())
    }

    /**
     * Backups store settings under these names, and a learner's settings are read back by them, so
     * renaming one would quietly reset that setting. The device-only ones (deck versions and the
     * automatic backup folder) are left out of backups, and so are retired settings, whose names are
     * never used again.
     */
    @Test
    fun settingNamesInBackupsNeverChange() = runBlocking {
        settings.update { it }
        val names = setOf(
            "onboarded", "region", "show_other_region", "study_other_region", "directions", "stagger_directions",
            "answer_mode", "strict_accents", "new_per_day", "max_reviews", "daily_goal", "retention", "levels",
            "start_level", "types", "new_card_order", "review_mastered", "mix_easier_words", "easier_per_day",
            "lesson_rewards", "mark_hard_words", "autoplay", "voice_accent", "speech_rate", "show_examples",
            "show_register", "show_intervals", "card_text_scale", "day_start_hour", "theme", "dynamic_color",
            "tutorial_seen", "pure_black", "high_contrast", "ui_text_scale", "card_font", "animations",
            "animation_speed", "haptics", "sound_effects", "keep_screen_on", "reminders",
            "reminder_minutes", "decks", "topics",
            // 0.4.0
            "first_topics", "palette", "celebrations", "sound_volume", "swipe_gestures",
            // 1.0.0-rc.7
            "reminder_times",
            // 1.0.0-rc.12
            "routine", "auto_mark_readings", "report_buttons", "wide_layout",
            // 1.0.0-rc.13
            "topic_practice_counts",
            // 1.0.0-rc.14
            "rail_side",
            // 1.0.0-rc.15
            "phrase_every", "study_day_intervals", "pause_new_when_behind",
            // 1.0.0-rc.17
            "lesson_translations", "lesson_typed_gaps", "lesson_cards", "show_articles", "gender_when_typing",
            "listening_cards", "hide_tabs_on_scroll",
            // 1.0.0
            "key_hints",
            // 1.0.2
            "tabs_follow_text_size",
            // 1.1.0
            "compress_backups", "study_overview_folded",
            // 1.2.0
            "strict_accents_search", "declined_offers",
            // 2.0.0
            "small_tabs", "trainer_results", "today_tiles", "first_days", "moved_seen", "new_wait_after_break", "notes_tile_offered",
            "saved_routines",
            // 2.1.0
            "show_explicit_meanings", "easier_follows_pace", "follow_fold",
            // 2.2.0
            "slower_at_first",
            // 2.3.0
            "finished_levels",
            "culture_open", "mix_levels",
        )
        assertEquals(names, settings.export().keys)
        // 2.0.0, and only there after a break.
        settings.update { it.copy(afterBreak = 1, newWordsBack = 1, newWordsLater = 1) }
        assertEquals(names + setOf("after_break", "new_words_back", "new_words_later"), settings.export().keys)
        // 2.1.0, and only there after a break with a question about it.
        settings.update { it.copy(spreadAfter = 1, spreadPerDay = 30) }
        assertEquals(names + setOf("after_break", "new_words_back", "new_words_later", "spread_after", "spread_per_day"), settings.export().keys)
        assertTrue(SettingsRepository.RETIRED.none { it in names })
    }

    /** Texts go by the level until the learner picks a speed for them, so only a choice is stored. */
    @Test
    fun theSpeedOfTextsIsStoredOnceItIsPicked() = runBlocking {
        settings.update { it }
        assertTrue("text_rate" !in settings.export())
        settings.update { it.copy(textRate = 0.8f) }
        val export = settings.export()
        assertEquals("0.8", export["text_rate"])
        settings.reset()
        assertEquals(null, settings.current().textRate)
        settings.import(export)
        assertEquals(0.8f, settings.current().textRate)
    }

    /** Before 2.3.0 there was only a number to choose, one in five at first. A learner who chose another one keeps it. */
    @Test
    fun expressionsAreSharedOutUnlessTheLearnerHadChosen() = runBlocking {
        settings.import(mapOf("phrase_every" to "5"))
        assertTrue(settings.current().sharesPhrases)
        assertTrue("share_phrases" !in settings.export())
        settings.import(mapOf("phrase_every" to "8"))
        assertFalse(settings.current().sharesPhrases)
        // One in five is a choice too, and the slider stays where it was set.
        settings.update { it.withPhraseEvery(5) }
        assertFalse(settings.current().sharesPhrases)
        assertEquals(5, settings.current().phraseEvery)
        settings.update { it.copy(sharePhrases = true) }
        assertTrue(settings.current().sharesPhrases)
        assertEquals("true", settings.export()["share_phrases"])
    }

    /** Le or la's C1 and C2 exceptions follow the level until the learner picks, so only a choice is stored. */
    @Test
    fun advancedGenderExceptionsFollowTheLevelUntilChosen() = runBlocking {
        settings.update { it.copy(startLevel = Level.C1) }
        assertTrue(settings.settings.first().genderAdvancedExceptionsOn)
        assertTrue("gender_advanced_exceptions" !in settings.export())
        settings.update { it.copy(genderAdvancedExceptions = false) }
        assertEquals("false", settings.export()["gender_advanced_exceptions"])
        assertFalse(settings.settings.first().genderAdvancedExceptionsOn)
        settings.import(mapOf("gender_advanced_exceptions" to "true", "start_level" to "A1"))
        assertTrue(settings.settings.first().genderAdvancedExceptionsOn)
    }

    /** A setting that was taken out is skipped when an old backup is restored, so it never comes back. */
    @Test
    fun retiredSettingsInOldBackupsAreDropped() = runBlocking {
        settings.import(mapOf("advanced_settings" to "true", "new_per_day" to "12"))
        val exported = settings.export()
        assertEquals("12", exported["new_per_day"])
        assertTrue("advanced_settings" !in exported)
    }
}
