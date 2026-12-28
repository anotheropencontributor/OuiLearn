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

import androidx.room.useWriterConnection
import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.progress.CardPair
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** « avoir chaud / avoir froid » was one card until 2.2.0. Whoever learnt it knows both, and starts neither over. */
class PairSplitterTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private lateinit var triage: TriageHistory
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()

    private val changes = IdChanges(
        entries = IdTable(renamed = mapOf("plug-unplug" to "plug")),
        pairs = listOf(CardPair("hot", "cold"), CardPair("plug-unplug", "unplug")),
    )

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        progress = testProgress(db)
        triage = TriageHistory(FileKeyValueStore(File(tempDir(), "triage.json").path))
        // As the version before left it: « cold » has no card, and the two verbs have one each beside the pair's.
        install("hot", "plug-unplug", "plug", "unplug")
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private suspend fun install(vararg ids: String) {
        val entries = ids.map { Entry(id = it, type = EntryType.Expression, level = Level.A1, term = it, en = listOf(it)) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    /** The steps of a start, in the order of [AppData]. */
    private suspend fun update(changes: IdChanges = this.changes) {
        PairSplitter(db, settings, progress, triage) { changes }.run()
        IdUpdater(db, settings, progress, triage) { changes }.update()
        install("hot", "cold", "plug", "unplug")
    }

    private suspend fun card(id: String, direction: Direction = Direction.Recognition) = db.cards().forEntry(id).single { it.direction == direction }

    private suspend fun learn(id: String, direction: Direction = Direction.Recognition, change: (CardEntity) -> CardEntity = { it }) =
        CardEntity(
            id, direction, CardState.Review, stability = 20.0, difficulty = 5.5, due = now + 3 * day, lastReview = now - 17 * day,
            reps = 6, lapses = 1, introducedAt = now - 60 * day,
        ).let(change).also { db.cards().upsertAll(listOf(it)) }

    private fun review(id: String) =
        ReviewEntity(0, id, Direction.Recognition, reviewedAt = now - 17 * day, rating = 3, CardState.Review, intervalMinutes = 1, durationMs = 2_000)

    @Test
    fun bothPhrasesKeepWhatWasLearnt() = runBlocking {
        val before = learn("hot")
        update()
        assertEquals("the card with the old id stays as it was", before, card("hot"))
        val copy = card("cold")
        assertEquals(before.copy(entryId = "cold", introducedAt = null, due = copy.due), copy)
        assertTrue("later than its pair, by up to ten days", copy.due - before.due in day..10 * day)
        assertEquals("a direction that wasn't learned isn't either", CardState.New, card("cold", Direction.Production).state)
        assertEquals("nor is a card nobody studied", CardState.New, card("unplug").state)
    }

    /** « brancher / débrancher » had a card beside those of its two verbs, which take its place. */
    @Test
    fun aCardThatGoesLeavesItsProgressToBothVerbs() = runBlocking {
        val before = learn("plug-unplug")
        db.reviews().insert(review("plug-unplug"))
        update()
        assertEquals(before.copy(entryId = "plug"), card("plug"))
        assertEquals(before.stability, card("unplug").stability, 0.0)
        assertTrue(db.cards().forEntry("plug-unplug").isEmpty())
        assertNull(db.entries().get("plug-unplug"))
        assertEquals("a review is of one card", listOf("plug"), db.reviews().all().map { it.entryId })
    }

    @Test
    fun whatTheLearnerDidOnASecondCardStays() = runBlocking {
        learn("plug-unplug")
        learn("plug-unplug", Direction.Production)
        val own = learn("unplug") { it.copy(stability = 2.0, reps = 1) }
        update()
        assertEquals(own, card("unplug"))
        assertEquals("the direction they hadn't begun is known from the old card", 20.0, card("unplug", Direction.Production).stability, 0.0)
    }

    @Test
    fun aCopyIsNoActivity() = runBlocking {
        learn("hot")
        learn("plug-unplug")
        db.reviews().insertAll(listOf(review("hot"), review("plug-unplug")))
        update()
        assertEquals(listOf("hot", "plug"), db.reviews().all().map { it.entryId }.sorted())
        assertEquals("it doesn't use up today's new cards", emptyList<String>(), db.cards().metSince(now - day, now + day))
        assertEquals("nor add to today's reviews", 0, StudyRepository(db).observeDueCount(settings.current(), now).first())
    }

    @Test
    fun itHappensOnceForEachPair() = runBlocking {
        update()
        assertEquals(2, progress.activity.pairsSplit())
        learn("hot")
        update()
        assertEquals("learned as a card of its own", CardState.New, card("cold").state)

        // A later version splits one more.
        learn("plug")
        update(changes.copy(pairs = changes.pairs + CardPair("plug", "socket")))
        assertEquals(20.0, card("socket").stability, 0.0)
        assertEquals(CardState.New, card("cold").state)
        assertEquals(3, progress.activity.pairsSplit())
    }

    /** « Je connais » on the easier-words screen, or Ignore, was said of both phrases. */
    @Test
    fun marksGoToBothAndUndoTakesBothBack() = runBlocking {
        fun marked(id: String, flag: Flag, priority: Int = 0) = listOf(Direction.Recognition, Direction.Production).map { CardEntity(id, it, flag = flag, priority = priority) }
        db.cards().upsertAll(marked("hot", Flag.Mastered) + marked("plug-unplug", Flag.None, priority = 1))
        triage.push("plug-unplug", Sort.Learn)
        triage.push("other", Sort.Ignore)
        triage.push("hot", Sort.Familiar)
        update()
        assertEquals(listOf(Flag.Mastered, Flag.Mastered), db.cards().forEntry("cold").map { it.flag })
        assertEquals(1, card("unplug").priority)
        val steps = listOf("unplug" to Sort.Learn, "plug" to Sort.Learn, "other" to Sort.Ignore, "cold" to Sort.Familiar, "hot" to Sort.Familiar)
        assertEquals(steps, triage.all())
        val study = StudyRepository(db)
        for ((id, sort) in steps.filter { it.first != "other" }) assertEquals(id, listOf(id), study.undoSort(listOf(id), sort).toList())
        assertEquals(listOf(Flag.None, Flag.None), db.cards().forEntry("cold").map { it.flag })
    }

    /** Undoing puts a card back to new, which would lose what the learner did on it by itself. */
    @Test
    fun aSecondCardWithProgressOfItsOwnIsNotUndone() = runBlocking {
        db.cards().upsertAll(listOf(Direction.Recognition, Direction.Production).map { CardEntity("plug-unplug", it, flag = Flag.Mastered) })
        learn("unplug")
        triage.push("plug-unplug", Sort.Familiar)
        update()
        assertEquals(listOf("plug" to Sort.Familiar), triage.all())
    }

    @Test
    fun notesGoToBoth() = runBlocking {
        db.notes().upsert(listOf(NoteEntity("hot", "avoir, not être", 5L), NoteEntity("plug-unplug", "la prise", 6L), NoteEntity("unplug", "mine", 4L)))
        db.freeNotes().upsert(listOf(FreeNoteEntity("note-1", "Lundi", "J'ai froid.", "Written", 1L, 1L)))
        db.freeNotes().addWords(listOf(NoteWordEntity("note-1", "hot", 1L), NoteWordEntity("note-1", "plug-unplug", 2L)))
        db.freeNotes().addLinks(listOf(NoteLinkEntity("note-1", NoteLinkKind.Entry.name, "plug-unplug")))
        update()
        assertEquals(
            mapOf("hot" to "avoir, not être", "cold" to "avoir, not être", "plug" to "la prise", "unplug" to "mine"),
            db.notes().all().associate { it.entryId to it.text },
        )
        assertEquals(setOf("hot", "cold", "plug", "unplug"), db.freeNotes().words().map { it.entryId }.toSet())
        assertEquals(setOf("plug", "unplug"), db.freeNotes().links().map { it.targetId }.toSet())
    }

    /** Stopped at its last step, it leaves everything as it was, and a later start does all of it. */
    @Test
    fun aCopyThatIsCutShortIsDoneOnTheNextStart() = runBlocking {
        suspend fun sql(text: String) = db.useWriterConnection { it.usePrepared(text) { row -> row.step() } }
        val before = learn("plug-unplug")
        db.notes().upsert(listOf(NoteEntity("plug-unplug", "la prise", 6L)))
        sql("CREATE TRIGGER broken BEFORE INSERT ON activity_counts WHEN NEW.name = 'pairs_split' BEGIN SELECT RAISE(ABORT, 'broken'); END")
        assertThrows(Exception::class.java) { runBlocking { update() } }
        // The decks are installed all the same.
        install("hot", "cold", "plug", "unplug")
        assertEquals(before, card("plug-unplug"))
        assertEquals(CardState.New, card("unplug").state)
        assertEquals(listOf("plug-unplug"), db.notes().all().map { it.entryId })
        assertEquals(0, progress.activity.pairsSplit())

        sql("DROP TRIGGER broken")
        update()
        assertEquals(listOf(20.0, 20.0), listOf("plug", "unplug").map { card(it).stability })
        assertEquals(setOf("plug", "unplug"), db.notes().all().map { it.entryId }.toSet())
    }

    @Test
    fun aNoteTheLearnerDeletedDoesNotComeBack() = runBlocking {
        db.notes().upsert(listOf(NoteEntity("plug-unplug", "la prise", 6L)))
        db.freeNotes().markDeleted(listOf(DeletedNoteEntity("unplug", 9L)))
        update()
        assertEquals(mapOf("plug" to "la prise"), db.notes().all().associate { it.entryId to it.text })
    }

    @Test
    fun theMarkOutlivesWhatIsCountedAfterIt() = runBlocking {
        progress.load()
        update()
        progress.activity.recordGenderRight()
        progress.flush()
        assertEquals(2, progress.activity.pairsSplit())
        assertEquals(2, progress.activity.export().pairsSplit)
    }

    private val halves = listOf(
        "avoir-chaud" to "avoir-froid", "j-ai-faim" to "avoir-soif", "il-fait-chaud" to "il-fait-froid",
        "de-bonne-humeur" to "de-mauvaise-humeur", "lx-brancher-verb" to "lx-debrancher-verb",
    )
    private val shipped = halves.map { it.first }.dropLast(1) + "tp-brancher"

    private fun learnedBefore() = shipped.map { id ->
        CardEntity(
            id, Direction.Recognition, CardState.Review, stability = 20.0, difficulty = 5.5, due = now + 3 * day, lastReview = now - 17 * day,
            reps = 6, introducedAt = now - 60 * day,
        )
    }

    private suspend fun AppData.states() = halves.flatMap { (a, b) -> listOf(a, b) }.associateWith { id ->
        database.cards().forEntry(id).single { it.direction == Direction.Recognition }.state
    }

    private fun app(folder: File, database: OuiDatabase) = AppData(
        database = database, settingsStore = testSettingsStore(), assets = SourceAssets(), files = PathFiles, versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) }, log = { message, e -> throw AssertionError(message, e) },
    )

    /** With the decks and the steps of the app itself, over a database as 2.1.0 left it. */
    @Test
    fun anUpdateFrom210() = runBlocking {
        val database = memoryDatabase()
        val old = shipped.map { Entry(id = it, type = EntryType.Expression, level = Level.A1, term = "$it / other", en = listOf(it)) }
        DeckInstaller(database).install(Deck(id = "core", version = 49, name = "Core", license = "CC BY-SA 4.0", entries = old.dropLast(1)))
        DeckInstaller(database).install(Deck(id = "topics", version = 40, name = "Topics", license = "CC BY-SA 4.0", entries = old.takeLast(1)))
        database.cards().upsertAll(learnedBefore())
        database.reviews().insertAll(shipped.map(::review))
        ActivityProgress.save(database, ActivityProgress.State(totals = ActivityTotals(genderRight = 7), cardsSplit = true, asksRaised = true))
        val app = app(tempDir(), database)
        try {
            app.start().join()
            assertEquals(halves.flatMap { it.toList() }.associateWith { CardState.Review }, app.states())
            assertEquals(5, app.progress.activity.pairsSplit())
            assertEquals(7, app.progress.activity.export().genderRight)
            assertEquals(5, database.reviews().all().size)
            assertNull(database.entries().get("tp-brancher"))

            app.study.reset("avoir-froid")
            app.start().join()
            assertEquals("forgotten on purpose", CardState.New, app.states()["avoir-froid"])
        } finally {
            app.quit()
            database.close()
        }
    }

    @Test
    fun restoreAndReset() = runBlocking {
        val folder = tempDir()
        val app = app(folder, memoryDatabase())
        fun file(name: String) = File(folder, name).path
        try {
            app.start().join()
            assertEquals("nothing to copy in a new app", 5, app.progress.activity.pairsSplit())
            assertTrue(app.states().values.all { it == CardState.New })

            // From 2.1.0: it says nothing about these cards.
            val old = Backup(
                createdAt = 1L, appVersion = "2.1.0", cards = learnedBefore().map { it.toBackup() }, reviews = emptyList(),
                notes = mapOf("tp-brancher" to "la prise"), activity = BackupActivity(emptyList(), 40, 2, 1, 21, cardsSplit = true, asksRaised = true),
            )
            File(file("old.ouilearn")).writeBytes(BackupCodec().encode(old))
            // Written since the split, so they are about this phrase alone.
            app.database.notes().upsert(listOf(NoteEntity("avoir-chaud", "en été", now)))
            app.database.freeNotes().upsert(listOf(FreeNoteEntity("note-1", "Lundi", "J'ai chaud.", "Written", 1L, 1L)))
            app.database.freeNotes().addWords(listOf(NoteWordEntity("note-1", "avoir-chaud", 1L)))
            app.restore(file("old.ouilearn"), null)
            assertEquals(halves.flatMap { it.toList() }.associateWith { CardState.Review }, app.states())
            assertEquals(listOf("avoir-chaud"), app.database.freeNotes().words().map { it.entryId })
            assertEquals(mapOf("avoir-chaud" to "en été", "lx-brancher-verb" to "la prise", "lx-debrancher-verb" to "la prise"), app.database.notes().all().associate { it.entryId to it.text })
            assertEquals(40, app.progress.activity.export().genderRight)

            // The learner forgets one on purpose. A backup made now brings back just that.
            app.study.reset("avoir-soif")
            app.backups.export(file("new.ouilearn"), null)
            app.restore(file("new.ouilearn"), null)
            assertEquals(listOf(CardState.Review, CardState.New), listOf("j-ai-faim", "avoir-soif").map { app.states()[it] })

            app.resetEverything()
            assertTrue(app.states().values.all { it == CardState.New })
            app.database.cards().upsertAll(learnedBefore().take(1))
            app.start().join()
            assertEquals("learned after the reset, so it is its own card", CardState.New, app.states()["avoir-froid"])
        } finally {
            app.quit()
            app.database.close()
        }
    }
}
