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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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

    private fun open(assets: AssetLoader = SourceAssets(), database: OuiDatabase = memoryDatabase(), beforeLoad: suspend () -> Unit = {}) = AppData(
        database = database,
        settingsStore = testSettingsStore(),
        assets = assets,
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { message, _ -> errors += message },
        beforeLoad = beforeLoad,
    )

    private fun close(app: AppData) {
        runBlocking { app.finish() }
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
    fun resetClearsEveryStore() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true) }
        data.lessonProgress.record("a1-greetings", LessonScore(correct = 5, total = 5))
        data.triageHistory.push("lx-maison-nom", Sort.Familiar)
        data.lastActivity.record(ActivityKind.Gender)
        data.readingPositions.save("la-parure", ReadingPosition(2, 5))
        data.conjugationSetup.update { it.copy(tensesPicked = true) }
        data.phraseSetup.update(PhraseKind.Expressions) { it.copy(levelsPicked = true) }

        data.resetEverything()

        assertFalse(data.settings.current().onboarded)
        assertEquals(emptySet<String>(), data.lessonProgress.passed)
        assertEquals(emptyList<Pair<String, Sort>>(), data.triageHistory.all())
        assertNull(data.lastActivity.current.value)
        assertEquals(emptyMap<String, ReadingPosition>(), data.readingPositions.current.value)
        assertFalse(data.conjugationSetup.choices.value.tensesPicked)
        assertFalse(data.phraseSetup.choices(PhraseKind.Expressions).levelsPicked)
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
