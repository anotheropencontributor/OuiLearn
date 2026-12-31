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
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The start-up, restore and reset steps every platform's container shares. A store or step left out
 * here would behave differently on Android, the desktop and iOS.
 */
class AppDataTest {
    private val folder = tempDir()
    private val errors = mutableListOf<String>()
    private val data = open()

    private fun open(
        assets: AssetLoader = SourceAssets(),
        database: OuiDatabase = memoryDatabase(),
        settingsStore: DataStore<Preferences> = testSettingsStore(),
        beforeLoad: suspend () -> Unit = {},
    ) = AppData(
        database = database,
        settingsStore = settingsStore,
        assets = assets,
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { message, _ -> errors += message },
        beforeLoad = beforeLoad,
    )

    private fun close(app: AppData) {
        runBlocking { app.quit() }
        app.database.close()
    }

    @After
    fun tearDown() = close(data)

    @Test
    fun startInstallsTheDecksAndSaysWhenTheyAreReady() = runBlocking {
        assertFalse(data.deckReady.value)
        data.start().join()
        assertTrue(data.deckReady.value)
        val sentence = data.database.cards().forEntry("ls-a1-greetings-bonjour-madame")
        assertTrue(sentence.isNotEmpty())
        // No lesson is passed yet, so its sentences wait.
        assertTrue(sentence.all { it.priority == 0 })
        assertEquals(emptyList<String>(), errors)
    }

    @Test
    fun anUpdateThatChangesNoEntryStillSaysTheDecksAreReady() = runBlocking {
        data.start().join()
        val before = data.database.entries().get("ls-a1-greetings-bonjour-madame")
        // As after an app update whose decks have new version numbers but the same words.
        data.settings.update { it.copy(deckVersions = emptyMap()) }
        data.deckReady.value = false
        data.start().join()
        assertTrue(data.deckReady.value)
        assertEquals(before, data.database.entries().get("ls-a1-greetings-bonjour-madame"))
        assertEquals(emptyList<String>(), errors)
    }

    /** As when the disk is full after an update: the words already there can still be studied. */
    @Test
    fun aDeckUpdateThatFailsLeavesTheCardsAlreadyThereInUse() = runBlocking {
        var broken = false
        val source = SourceAssets()
        val app = open(assets = { path -> if (broken) error("No space left on device") else source.read(path) })
        try {
            app.start().join()
            val cards = app.database.cards().count()
            val versions = app.settings.current().deckVersions
            app.settings.update { it.copy(deckVersions = emptyMap()) }
            app.deckReady.value = false
            broken = true
            app.start().join()
            assertTrue(app.deckReady.value)
            assertEquals(cards, app.database.cards().count())
            assertEquals(listOf("Could not install the decks"), errors)
            // The next start brings the decks up to date.
            broken = false
            app.start().join()
            assertEquals(versions, app.settings.current().deckVersions)
        } finally {
            close(app)
        }
    }

    @Test
    fun aFirstInstallThatFailsIsTriedAgainOnTheNextStart() = runBlocking {
        var broken = true
        val source = SourceAssets()
        val app = open(assets = { path -> if (broken) error("No space left on device") else source.read(path) })
        try {
            app.start().join()
            assertFalse(app.deckReady.value)
            broken = false
            app.start().join()
            assertTrue(app.deckReady.value)
        } finally {
            close(app)
        }
    }

    @Test
    fun startGivesPassedLessonsTheirSentencesWhenTheSentencesArrive() = runBlocking {
        data.settings.update { it.copy(lessonCards = true) }
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        data.start().join()
        assertTrue(data.database.cards().forEntry("ls-a1-greetings-bonjour-madame").any { it.priority > 0 })
    }

    /** A card saved by an earlier version keeps the search text that version wrote. */
    @Test
    fun startBringsTheSearchTextOfOwnCardsUpToDate() = runBlocking {
        val id = data.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "of\uFB01cine", en = listOf("dispensary")))
        val saved = data.database.entries().get(id)!!
        // As 1.1.0 stored it, with the ligature copied from a PDF still in one piece.
        data.database.entries().upsert(listOf(saved.copy(searchText = "of\uFB01cine | dispensary")))
        data.start().join()
        assertEquals("officine | dispensary", saved.searchText)
        assertEquals(saved, data.database.entries().get(id))
        assertEquals(emptyList<String>(), errors)
    }

    @Test
    fun quittingLeavesPagesReadingAndTheDatabaseFileWhole() = runBlocking {
        val file = File(tempDir(), OuiDatabase.NAME)
        val app = open(database = fileDatabase(file))
        app.database.notes().upsert(listOf(NoteEntity("lx-etre-verb", "a note", 1L)))
        val pages = List(4) { launch(Dispatchers.IO) { while (isActive) app.database.notes().all() } }
        try {
            app.finish()
            // The file alone, without its log.
            val copy = fileDatabase(file.copyTo(File(tempDir(), OuiDatabase.NAME)))
            assertEquals("a note", copy.notes().all().single().text)
            copy.close()
            assertTrue(pages.all { it.isActive })
        } finally {
            pages.forEach { it.cancelAndJoin() }
            close(app)
        }
    }

    @Test
    fun progressIsReadBeforeTheContainerIsUsed() {
        var moved = false
        val other = open(beforeLoad = { moved = true })
        try {
            assertTrue(moved)
        } finally {
            close(other)
        }
    }

    @Test
    fun restoreReplacesProgressAndForgetsTheSortingHistory() = runBlocking {
        data.start().join()
        val backup = File(folder, "backup.ouilearn").path
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        data.backups.export(backup, null)

        data.lessonProgress.record("a1-numbers", LessonScore(correct = 5, total = 5))
        data.triageHistory.push("lx-maison-nom", Sort.Familiar)
        data.lastActivity.record(ActivityKind.Lesson, "a1-numbers")
        data.restore(backup, null)

        assertEquals(setOf("a1-greetings"), data.lessonProgress.passed)
        assertEquals(emptyList<Pair<String, Sort>>(), data.triageHistory.all())
        assertNull(data.lastActivity.current.value)
    }

    @Test
    fun theWordsLookedUpAreInNoBackupAndARestoreLeavesThem() = runBlocking {
        data.start().join()
        data.lookUps.record(LookedUp(LookedUpKind.Card, "lx-maison-noun")).join()
        val backup = File(folder, "backup.ouilearn")
        data.settings.update { it.copy(compressBackups = false) }
        data.backups.export(backup.path, null)
        assertFalse("look_ups_kept" in backup.readText())
        assertFalse("lx-maison-noun" in backup.readText())

        data.restore(backup.path, null)
        assertEquals(listOf("lx-maison-noun"), data.lookUps.current.value?.map { it.word })

        // Someone who keeps no list here gets none from a backup made before they chose so.
        data.settings.update { it.copy(lookUpsKept = LookUpsKept.None) }
        data.restore(backup.path, null)
        assertEquals(LookUpsKept.None, data.settings.current().lookUpsKept)
    }

    @Test
    fun aLookedUpWordWhoseCardIsGoneLeavesTheList() = runBlocking {
        fun words() = data.lookUps.current.value?.map { it.word }
        data.lookUps.record(LookedUp(LookedUpKind.Card, "custom-gone")).join()
        data.lookUps.record(LookedUp(LookedUpKind.Grammar, "de")).join()
        data.lookUps.record(LookedUp(LookedUpKind.Card, "lx-maison-noun")).join()
        data.start().join()
        assertEquals(listOf("lx-maison-noun", "de"), words())

        // A card of the learner's own that the backup doesn't have.
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        val own = data.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "truc", en = listOf("thing")))
        data.lookUps.record(LookedUp(LookedUpKind.Card, own)).join()
        assertEquals(listOf(own, "lx-maison-noun", "de"), words())
        data.restore(backup, null)
        assertEquals(listOf("lx-maison-noun", "de"), words())
        assertEquals(emptyList<String>(), errors)
    }

    /** On a shared computer the folder can be read by others, and SQLite keeps deleted text in its files. */
    @Test
    fun aResetLeavesNoneOfTheLearnersWordsInTheFiles() = runBlocking {
        val database = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(File(folder, OuiDatabase.NAME).path))
            .setDriver(OwnDriver(BundledSQLiteDriver()))
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val app = open(database = database)
        try {
            app.start().join()
            app.deck.notes.add("Lundi", "un secret bien gardé")
            app.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "zorglub", en = listOf("thing")))
            fun kept(text: String) = folder.walk().filter { it.isFile }.any { String(it.readBytes(), Charsets.UTF_8).contains(text) }
            assertTrue(kept("un secret bien gardé") && kept("zorglub"))
            app.resetEverything()
            assertFalse(kept("un secret bien gardé"))
            assertFalse(kept("zorglub"))
            assertEquals(emptyList<String>(), errors)
        } finally {
            close(app)
        }
    }

    @Test
    fun resetClearsEveryStore() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true) }
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        data.triageHistory.push("lx-maison-nom", Sort.Familiar)
        data.lastActivity.record(ActivityKind.Gender)
        data.readingPositions.save("la-parure", ReadingPosition(2, 5))
        data.conjugationSetup.update { it.copy(tensesPicked = true) }
        data.phraseSetup.update(PhraseKind.Expressions) { it.copy(levelsPicked = true) }
        data.settings.update { it.copy(lookUpsKept = LookUpsKept.UntilCleared) }
        data.lookUps.record(LookedUp(LookedUpKind.Card, "lx-maison-nom")).join()

        data.resetEverything()

        assertFalse(data.settings.current().onboarded)
        assertEquals(emptySet<String>(), data.lessonProgress.passed)
        assertEquals(emptyList<Pair<String, Sort>>(), data.triageHistory.all())
        assertNull(data.lastActivity.current.value)
        assertEquals(emptyMap<String, ReadingPosition>(), data.readingPositions.current.value)
        assertFalse(data.conjugationSetup.choices.value.tensesPicked)
        assertFalse(data.phraseSetup.choices(PhraseKind.Expressions).levelsPicked)
        assertEquals(emptyList<LookedUp>(), data.lookUps.current.value)
        assertEquals(LookUpsKept.Week, data.settings.current().lookUpsKept)
        // The stores start empty when the app opens again, too.
        assertNull(LastActivityStore(FileKeyValueStore(File(folder, "${AppData.LAST_ACTIVITY}.json").path)).current.value)
    }

    /** As when the app is closed while the backup's cards are in and the rest isn't. */
    @Test
    fun aRestoreCutShortIsFinishedByTheNextStart() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(lessonCards = true, listeningCards = true) }
        data.study.addListeningCards()
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        // As one from before 2.3.0, which can't say that the learner took these sentences out.
        File(backup).run { writeBytes(BackupCodec().run { encode(decode(readBytes(), null).copy(sentencesOut = emptyList())) }) }
        val versions = data.settings.current().deckVersions

        data.backups.import(backup, null) { false }
        suspend fun sentence() = data.database.cards().forEntry("ls-a1-greetings-bonjour-madame")
        assertTrue(sentence().all { it.priority == 0 })
        data.start().join()
        assertTrue(sentence().any { it.priority > 0 })
        assertEquals(versions, data.settings.current().deckVersions)

        data.restore(backup, null)
        assertEquals(versions, data.settings.current().deckVersions)
        assertTrue(sentence().any { it.priority > 0 })
    }

    /** The cards and the settings are in two files, and the app can be closed between them. */
    @Test
    fun aRestoreCutShortBeforeItsSettingsTakesThemOnTheNextStart() = runBlocking {
        val store = testSettingsStore()
        val app = open(settingsStore = store)
        try {
            app.start().join()
            app.settings.update { it.copy(region = Region.Quebec, newPerDay = 7) }
            val backup = File(folder, "backup.ouilearn").path
            app.backups.export(backup, null)
            app.settings.update { it.copy(region = Region.France, newPerDay = 20, autoBackupFolder = "here") }
            app.triageHistory.push("lx-maison-nom", Sort.Familiar)

            assertTrue(runCatching { app.backups.import(backup, null, replaced = { error("closed") }) }.isFailure)
            assertEquals(20, app.settings.current().newPerDay)
            assertFalse("restoring" in app.settings.export())
            app.quit()

            val next = open(database = app.database, settingsStore = store)
            val settings = next.settings.current()
            assertEquals(Triple(Region.Quebec, 7, "here"), Triple(settings.region, settings.newPerDay, settings.autoBackupFolder))
            assertTrue(settings.onboarded)
            assertEquals(emptyList<Pair<String, Sort>>(), next.triageHistory.all())

            // Once only: what the learner sets after that stays.
            next.settings.update { it.copy(newPerDay = 12) }
            next.quit()
            val later = open(database = app.database, settingsStore = store)
            assertEquals(12, later.settings.current().newPerDay)
            later.quit()
        } finally {
            close(app)
        }
    }

    /** No room for the settings on the next start either: they come as soon as there is, and before what the learner changes meanwhile. */
    @Test
    fun settingsThatHaveToWaitForRoomComeBeforeTheLearnersNextChoice() = runBlocking {
        val disk = testSettingsStore()
        var full = false
        val store = object : DataStore<Preferences> by disk {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                if (full) throw IOException("No space left on device") else disk.updateData(transform)
        }
        val app = open(settingsStore = store)
        try {
            app.start().join()
            app.settings.update { it.copy(newPerDay = 7, listeningCards = true) }
            val backup = File(folder, "backup.ouilearn").path
            app.backups.export(backup, null)
            app.settings.update { it.copy(newPerDay = 20, listeningCards = false) }
            assertTrue(runCatching { app.backups.import(backup, null, replaced = { error("closed") }) }.isFailure)
            app.quit()

            full = true
            val next = open(database = app.database, settingsStore = store)
            next.start().join()
            withTimeout(5_000) { next.unsaved.first { it } }
            assertEquals(20, next.settings.current().newPerDay)
            val choice = async(start = CoroutineStart.UNDISPATCHED) { next.settings.update { it.copy(dailyGoal = 33) } }
            full = false
            assertTrue(next.retryUnsaved())
            choice.await()
            val settings = next.settings.current()
            assertEquals(7 to 33, settings.newPerDay to settings.dailyGoal)
            withTimeout(5_000) { while (next.database.cards().forEntry("lx-table-noun").none { it.direction == Direction.Listening }) delay(20) }
            next.quit()

            val later = open(database = app.database, settingsStore = store)
            assertEquals(settings, later.settings.current())
            later.quit()
        } finally {
            close(app)
        }
    }

    /** Closed as a deck's version is saved, an update isn't looked at again, so its words need their listening cards by then. */
    @Test
    fun aDeckUpdateCutShortLeavesNoWordWithoutItsListeningCard() = runBlocking {
        val disk = testSettingsStore()
        var closes = false
        val store = object : DataStore<Preferences> by disk {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                disk.updateData(transform).also { if (closes) error("closed") }
        }
        val app = open(settingsStore = store)
        try {
            app.settings.update { it.copy(listeningCards = true) }
            closes = true
            app.start().join()
            closes = false
            val installed = app.settings.current().deckVersions.keys.single()
            val words = app.database.entries().idsInDeck(installed)
            assertTrue(words.isNotEmpty())
            assertEquals(emptyList<String>(), words.filter { id -> app.database.cards().forEntry(id).none { it.direction == Direction.Listening } })
        } finally {
            close(app)
        }
    }

    @Test
    fun aRestoreCutShortBeforeItsCardsLeavesTheSettings() = runBlocking {
        val store = testSettingsStore()
        val app = open(settingsStore = store)
        try {
            app.settings.update { it.copy(newPerDay = 20) }
            app.settings.prepareRestore(1_000, mapOf("new_per_day" to "7"))
            app.quit()
            val next = open(database = app.database, settingsStore = store)
            assertEquals(20, next.settings.current().newPerDay)
            assertFalse(next.settings.isRestoring())
            next.quit()
        } finally {
            close(app)
        }
    }

    /** A restore forgets the version of the lesson sentences just before its cards are saved, which can still fail, or the app be closed. */
    @Test
    fun aRestoreThatNeverCameToItsCardsBringsBackNoSentenceTakenOut() = runBlocking {
        val base = testSettingsStore()
        var fails = false
        val store = object : DataStore<Preferences> by base {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = base.updateData(transform).also {
                if (fails && "${DeckRepository.SENTENCES_DECK}=" !in it[stringPreferencesKey("deck_versions")].orEmpty()) {
                    fails = false
                    throw IOException("No space left on device")
                }
            }
        }
        val id = "ls-a1-greetings-bonjour-madame"
        val app = open(settingsStore = store)
        try {
            suspend fun AppData.isOut() = database.cards().forEntry(id).all { it.priority == 0 }
            app.start().join()
            app.settings.update { it.copy(lessonCards = true) }
            app.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
            app.study.joinLessonSentences("a1-greetings")
            assertFalse(app.isOut())
            app.study.unprioritise(id)
            val backup = File(folder, "backup.ouilearn").path
            app.backups.export(backup, null)
            val versions = app.settings.current().deckVersions

            fails = true
            assertTrue(runCatching { app.restore(backup, null) }.exceptionOrNull() is RestoreNotSavedException)
            assertEquals(versions, app.settings.current().deckVersions)

            app.settings.prepareRestore(1_000, emptyMap())
            app.settings.record { it.copy(deckVersions = it.deckVersions - DeckRepository.SENTENCES_DECK) }
            app.quit()
            val next = open(database = app.database, settingsStore = store)
            next.start().join()
            assertEquals(versions, next.settings.current().deckVersions)
            assertTrue(next.isOut())
            next.quit()
        } finally {
            close(app)
        }
    }

    /** Renamed IDs are looked for on every start, and by then a lesson can be open. */
    @Test
    fun whatIsDoneWhileProgressMovesIsKept() = runBlocking {
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 3, total = 5))
        data.activityProgress.recordGenderRight()
        data.progress.flush()
        data.progress.replacing {
            data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
            data.lessonProgress.mark("a1-numbers", true)
            data.activityProgress.recordGenderRight()
            data.genderHistory.record("table", correct = false)
        }
        suspend fun check() {
            assertEquals(LessonScore(5, 5) to 2, data.lessonProgress.records.value.getValue("a1-greetings").let { it.best to it.runs })
            assertEquals(mapOf("a1-numbers" to true), data.lessonProgress.marks.value)
            assertEquals(2, data.activityProgress.totals.value.genderRight)
            assertEquals(setOf("table"), data.genderHistory.missed())
        }
        check()
        data.progress.flush()
        data.progress.load()
        check()
    }

    @Test
    fun aRestoreWaitsForABackupThatHoldsTheData() = runBlocking {
        data.start().join()
        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        val holding = CompletableDeferred<Unit>()
        var backupDone = false
        val writer = launch(Dispatchers.IO) {
            data.withDataLock {
                holding.complete(Unit)
                delay(300)
                backupDone = true
            }
        }
        holding.await()
        val restore = async(Dispatchers.IO) {
            data.restore(backup, null)
            backupDone
        }
        assertTrue("the restore ran while the backup held the data", withTimeout(30_000) { restore.await() })
        writer.join()
    }
}
