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
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.DeletedNoteEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Two words that shared a card until 2.0.0 have one each: neither may lose what the learner knows. */
class CardSplitterTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()

    private val changes = IdChanges(
        split = mapOf(
            "fin-de-semaine" to mapOf(Region.France to "week-end"),
            "chum" to mapOf(Region.France to "copain"),
            "blonde" to mapOf(Region.France to "copain"),
            "essence" to mapOf(Region.Quebec to "gaz"),
        ),
    )

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        progress = testProgress(db)
        install("fin-de-semaine", "chum", "blonde", "essence", "week-end", "copain", "gaz")
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private suspend fun install(vararg ids: String) {
        val entries = ids.map { Entry(id = it, type = EntryType.Word, level = Level.A2, term = it, en = listOf(it)) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    private suspend fun split() = CardSplitter(db, settings, progress) { changes }.run()

    private suspend fun card(id: String, direction: Direction = Direction.Recognition) = db.cards().forEntry(id).single { it.direction == direction }

    private suspend fun learn(id: String, direction: Direction = Direction.Recognition, reps: Int = 6, change: (CardEntity) -> CardEntity = { it }) =
        CardEntity(
            id, direction, CardState.Review, stability = 20.0, difficulty = 5.5, due = now + 3 * day, lastReview = now - 17 * day,
            reps = reps, lapses = 1, introducedAt = now - 60 * day,
        ).let(change).also { db.cards().upsertAll(listOf(it)) }

    @Test
    fun theWordAFrenchLearnerSawKeepsWhatTheyKnow() = runBlocking {
        val before = learn("fin-de-semaine")
        split()
        assertEquals("the shared card stays as it was", before, card("fin-de-semaine"))
        val copy = card("week-end")
        assertEquals(before.copy(entryId = "week-end", introducedAt = null, due = copy.due), copy)
        assertTrue("later than its pair, by up to ten days", copy.due - before.due in day..10 * day)
        assertEquals("a direction that wasn't learned isn't either", CardState.New, card("week-end", Direction.Production).state)
        assertEquals("the word a learner in Québec sees stays new", CardState.New, card("gaz").state)
    }

    @Test
    fun aLearnerInQuebecGetsTheOtherWay() = runBlocking {
        settings.update { it.copy(region = Region.Quebec) }
        learn("fin-de-semaine")
        learn("essence")
        split()
        assertEquals(CardState.Review, card("gaz").state)
        assertEquals("they learned « fin de semaine » and nothing else", CardState.New, card("week-end").state)
    }

    @Test
    fun itHappensOnce() = runBlocking {
        split()
        // Learned after the update, on a card that now shows only its own word.
        learn("fin-de-semaine")
        split()
        assertEquals(CardState.New, card("week-end").state)
    }

    @Test
    fun aCopyIsNoActivity() = runBlocking {
        learn("fin-de-semaine")
        db.reviews().insert(ReviewEntity(0, "fin-de-semaine", Direction.Recognition, reviewedAt = now - 17 * day, rating = 3, CardState.Review, intervalMinutes = 1, durationMs = 2_000))
        split()
        assertEquals(listOf("fin-de-semaine"), db.reviews().all().map { it.entryId })
        assertEquals("it doesn't use up today's new cards", emptyList<String>(), db.cards().metSince(now - day, now + day))
        assertEquals(0, StudyRepository(db).observeDueCount(settings.current(), now).first())
    }

    @Test
    fun aCardTheLearnerAlreadyUsedIsLeftAlone() = runBlocking {
        learn("fin-de-semaine")
        val own = learn("week-end", Direction.Production, reps = 2)
        split()
        assertEquals(CardState.New, card("week-end").state)
        assertEquals(own, card("week-end", Direction.Production))
    }

    @Test
    fun ofTwoCardsForOneWordTheBetterKnownIsCopied() = runBlocking {
        learn("chum", reps = 2)
        val best = learn("blonde", reps = 9)
        learn("chum", Direction.Production, reps = 4)
        split()
        assertEquals(best.reps, card("copain").reps)
        assertEquals("each direction by itself", 4, card("copain", Direction.Production).reps)
    }

    @Test
    fun marksAndAskedForWordsAreKept() = runBlocking {
        db.cards().upsertAll(
            listOf(
                CardEntity("fin-de-semaine", Direction.Recognition, flag = Flag.Mastered),
                CardEntity("fin-de-semaine", Direction.Production, flag = Flag.Mastered),
                CardEntity("chum", Direction.Recognition, priority = 1),
            ),
        )
        split()
        assertEquals(listOf(Flag.Mastered, Flag.Mastered), listOf(card("week-end"), card("week-end", Direction.Production)).map { it.flag })
        assertEquals(1, card("copain").priority)
    }

    /** They asked for « week-end », and « fin de semaine » is a word they chose to leave out. */
    @Test
    fun aRegionLeftOutStaysOut() = runBlocking {
        fun shared(id: String, region: Region) = Entry(id = id, type = EntryType.Word, level = Level.A2, term = id, en = listOf(id), region = region)
        DeckInstaller(db).install(
            Deck(id = "core", version = 2, name = "Core", license = "CC BY-SA 4.0", entries = listOf(shared("fin-de-semaine", Region.Quebec), shared("chum", Region.All)) +
                listOf("blonde", "essence", "week-end", "copain", "gaz").map { shared(it, Region.All) }),
        )
        settings.update { it.copy(studyOtherRegion = false) }
        val before = learn("fin-de-semaine") { it.copy(priority = 1) }
        learn("chum") { it.copy(priority = 1) }
        split()
        assertEquals("nothing else changes", before.copy(priority = 0), card("fin-de-semaine"))
        assertEquals(1, card("week-end").priority)
        assertEquals("a word of both regions keeps its place", 1, card("chum").priority)
        val queue = StudyRepository(db).buildQueue(settings.current(), now = now + 40 * day).map { it.entryId }
        assertTrue(queue.toString(), "week-end" in queue && "fin-de-semaine" !in queue)
    }

    @Test
    fun aCopyCountsAsStartedWhenTheLevelGoesUp() = runBlocking {
        learn("fin-de-semaine")
        split()
        StudyRepository(db).scopeChanged(Settings(startLevel = Level.A2), Settings(startLevel = Level.B1))
        assertEquals("its other direction still comes", 1, card("week-end", Direction.Production).priority)
    }

    @Test
    fun aFullListOfMissedNounsLosesNone() = runBlocking {
        val missed = listOf("fin-de-semaine") + (2..GenderHistory.MAX).map { "noun-$it" }
        progress.gender.replace(missed)
        progress.load()
        split()
        assertEquals(missed.toSet(), progress.gender.missed())
    }

    @Test
    fun notesAndMissedGendersGoToBoth() = runBlocking {
        db.notes().upsert(listOf(NoteEntity("fin-de-semaine", "du vendredi au dimanche", 5L), NoteEntity("chum", "mon chum", 6L), NoteEntity("blonde", "ma blonde", 7L)))
        db.freeNotes().upsert(listOf(FreeNoteEntity("note-1", "Lundi", "On a parlé du week-end.", "Written", 1L, 1L)))
        db.freeNotes().addWords(listOf(NoteWordEntity("note-1", "fin-de-semaine", 1L)))
        db.freeNotes().addLinks(listOf(NoteLinkEntity("note-1", NoteLinkKind.Entry.name, "fin-de-semaine")))
        progress.gender.record("fin-de-semaine", false)
        progress.flush()
        split()
        val notes = db.notes().all().associate { it.entryId to it.text }
        assertEquals("du vendredi au dimanche", notes["fin-de-semaine"])
        assertEquals("du vendredi au dimanche", notes["week-end"])
        assertTrue(notes.toString(), notes.getValue("copain").let { "mon chum" in it && "ma blonde" in it })
        // Free notes are as old as the split: the learner put in the word they meant.
        assertEquals(listOf("fin-de-semaine"), db.freeNotes().words().map { it.entryId })
        assertEquals(listOf("fin-de-semaine"), db.freeNotes().links().map { it.targetId })
        assertEquals(setOf("fin-de-semaine", "week-end"), progress.gender.missed())
    }

    @Test
    fun aNoteOfTheWordsOwnStays() = runBlocking {
        db.notes().upsert(listOf(NoteEntity("fin-de-semaine", "shared", 5L), NoteEntity("week-end", "mine", 4L), NoteEntity("chum", "ex", 5L)))
        db.freeNotes().markDeleted(listOf(DeletedNoteEntity("copain", 9L)))
        split()
        assertEquals(mapOf("fin-de-semaine" to "shared", "week-end" to "mine", "chum" to "ex"), db.notes().all().associate { it.entryId to it.text })
    }

    /** As after an update whose deck didn't install, on a full disk say. */
    @Test
    fun itWaitsForTheCardsItCopiesTo() = runBlocking {
        db.close()
        db = memoryDatabase()
        progress = testProgress(db)
        install("fin-de-semaine", "chum", "blonde", "essence")
        learn("fin-de-semaine")
        split()
        assertFalse(progress.activity.cardsSplit())
        install("fin-de-semaine", "chum", "blonde", "essence", "week-end", "copain", "gaz")
        split()
        assertEquals(CardState.Review, card("week-end").state)
        assertTrue(progress.activity.cardsSplit())
    }

    @Test
    fun theMarkOutlivesWhatIsCountedAfterIt() = runBlocking {
        progress.load()
        split()
        progress.activity.recordGenderRight()
        progress.flush()
        assertTrue(progress.activity.cardsSplit())
        assertEquals(true, progress.activity.export().cardsSplit)
    }

    /** With the decks and the steps of the app itself. */
    @Test
    fun startRestoreAndReset() = runBlocking {
        val folder = tempDir()
        val app = AppData(
            database = memoryDatabase(), settingsStore = testSettingsStore(), assets = SourceAssets(), files = PathFiles, versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) }, log = { message, e -> throw AssertionError(message, e) },
        )
        suspend fun state(id: String) = app.database.cards().forEntry(id).single { it.direction == Direction.Recognition }.state
        fun file(name: String) = File(folder, name).path
        try {
            app.start().join()
            assertTrue(app.progress.activity.cardsSplit())
            assertEquals(CardState.New, state("week-end"))

            // From 1.x: no word about the split, and the noun by the id it had at first.
            val learned = CardEntity(
                "lx-week-end-noun", Direction.Recognition, CardState.Review, stability = 20.0, difficulty = 5.5, due = now + 3 * day, lastReview = now - 17 * day,
                reps = 6, introducedAt = now - 60 * day,
            )
            val old = Backup(createdAt = 1L, appVersion = "1.1.0", cards = listOf(learned.toBackup()), reviews = emptyList(), activity = BackupActivity(listOf("cigale-fourmi-simple"), 40, 2, 1, 21))
            File(file("old.ouilearn")).writeBytes(BackupCodec().encode(old))
            app.restore(file("old.ouilearn"), null)
            assertEquals(listOf(CardState.Review, CardState.Review), listOf(state("fin-de-semaine"), state("week-end")))
            assertEquals(40, app.progress.activity.export().genderRight)

            // The learner forgets week-end on purpose. A backup made now brings back just that.
            app.study.reset("week-end")
            app.backups.export(file("new.ouilearn"), null)
            app.restore(file("new.ouilearn"), null)
            assertEquals(listOf(CardState.Review, CardState.New), listOf(state("fin-de-semaine"), state("week-end")))

            app.resetEverything()
            assertEquals(CardState.New, state("fin-de-semaine"))
            app.database.cards().upsertAll(listOf(learned.copy(entryId = "fin-de-semaine")))
            app.start().join()
            assertEquals("learned after the reset, so it is its own word", CardState.New, state("week-end"))
        } finally {
            app.quit()
            app.database.close()
        }
    }
}
