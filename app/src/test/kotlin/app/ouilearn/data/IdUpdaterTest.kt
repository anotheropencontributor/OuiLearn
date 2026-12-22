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
import androidx.room.Room
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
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
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class IdUpdaterTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private val lessons get() = progress.lessons
    private val gender get() = progress.gender
    private val activity get() = progress.activity
    private lateinit var triage: TriageHistory
    private lateinit var updater: IdUpdater

    private val changes = IdChanges(
        entries = IdTable(renamed = mapOf("tp-old" to "new", "tp-oldest" to "tp-old"), retired = listOf("gone")),
        lessons = IdTable(renamed = mapOf("a1-old" to "a1-new")),
        topics = IdTable(renamed = mapOf("old-topic" to "new-topic")),
        readings = IdTable(renamed = mapOf("old-text" to "new-text")),
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, OuiDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(app.settingsStore)
        progress = testProgress(db)
        triage = TriageHistory(app).apply { clear() }
        updater = IdUpdater(db, settings, progress, triage) { changes }
    }

    @After
    fun tearDown() = db.close()

    /** Content as an older version left it: the old entry stayed because it had been studied. */
    private suspend fun install(vararg ids: String) {
        val entries = ids.map { Entry(id = it, type = EntryType.Word, level = Level.A1, term = it, en = listOf("$it in English")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    private fun studied(id: String, lastReview: Long, stability: Double, priority: Int = 0) = CardEntity(
        entryId = id, direction = Direction.Recognition, state = CardState.Review, stability = stability, difficulty = 5.0,
        due = lastReview + 1, lastReview = lastReview, reps = 3, introducedAt = 1L, priority = priority,
    )

    private fun review(id: String, at: Long) = ReviewEntity(
        entryId = id, direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = CardState.Learning,
        intervalMinutes = 1_440, durationMs = 2_000,
    )

    private suspend fun recognition(id: String) = db.cards().forEntry(id).single { it.direction == Direction.Recognition }

    @Test
    fun studiedProgressMovesToTheNewId() = runBlocking {
        install("tp-old", "new")
        db.cards().upsert(studied("tp-old", lastReview = 50L, stability = 30.0))
        db.reviews().insert(review("tp-old", 50L))
        db.notes().upsert(listOf(NoteEntity("tp-old", "my note", 1L)))

        updater.update()

        assertEquals(30.0, recognition("new").stability, 0.0)
        assertEquals(CardState.Review, recognition("new").state)
        assertEquals(CardState.New, db.cards().forEntry("new").single { it.direction == Direction.Production }.state)
        assertTrue(db.cards().forEntry("tp-old").isEmpty())
        assertNull(db.entries().get("tp-old"))
        assertEquals(listOf("new"), db.reviews().all().map { it.entryId })
        assertEquals("my note", db.notes().forEntries(listOf("new")).single().text)
        assertTrue(db.notes().forEntries(listOf("tp-old")).isEmpty())
    }

    @Test
    fun whenBothWereStudiedTheLatestReviewWinsAndNothingIsLost() = runBlocking {
        install("tp-old", "new")
        db.cards().upsert(studied("tp-old", lastReview = 90L, stability = 12.0))
        db.cards().upsert(studied("new", lastReview = 40L, stability = 50.0, priority = 1))
        db.reviews().insert(review("tp-old", 90L))
        db.reviews().insert(review("new", 40L))
        db.notes().upsert(listOf(NoteEntity("tp-old", "older note", 1L), NoteEntity("new", "newer note", 2L)))

        updater.update()

        val merged = recognition("new")
        assertEquals(12.0, merged.stability, 0.0)
        assertEquals(90L, merged.lastReview)
        assertEquals(1, merged.priority)
        assertEquals(listOf(40L, 90L), db.reviews().all().filter { it.entryId == "new" }.map { it.reviewedAt })
        assertEquals("newer note\n\nolder note", db.notes().forEntries(listOf("new")).single().text)
    }

    /** What a restore goes by moves with a note, and so does the time a note was deleted. */
    @Test
    fun notesKeepWhatIsKnownOfThem() = runBlocking {
        install("tp-old", "tp-oldest", "new")
        val dao = db.freeNotes()
        db.notes().upsert(listOf(NoteEntity("tp-old", "my note", 7L)))
        dao.addVersions(listOf(NoteVersionEntity("tp-old", 3L)))
        dao.markDeleted(listOf(DeletedNoteEntity("tp-oldest", 5L)))
        updater.update()
        assertEquals(listOf(NoteEntity("new", "my note", 7L)), db.notes().all())
        assertEquals(listOf(NoteVersionEntity("new", 3L)), dao.versions())
        assertEquals(emptyList<DeletedNoteEntity>(), dao.deleted())

        db.notes().deleteAll()
        dao.markDeleted(listOf(DeletedNoteEntity("tp-old", 9L), DeletedNoteEntity("tp-oldest", 5L)))
        updater.update()
        assertEquals(listOf(DeletedNoteEntity("new", 9L)), dao.deleted())
    }

    @Test
    fun freeNotesFollowTheirLinksAndWords() = runBlocking {
        val dao = db.freeNotes()
        dao.upsert(listOf(FreeNoteEntity("note-1", "Cours", "", "Written", 1L, 1L)))
        dao.addLinks(
            listOf("Lesson" to "a1-old", "Reading" to "old-text", "Entry" to "tp-oldest", "Entry" to "new", "Mistake" to "a1-old")
                .map { (kind, id) -> NoteLinkEntity("note-1", kind, id) },
        )
        dao.addWords(listOf(NoteWordEntity("note-1", "tp-old", 4L), NoteWordEntity("note-1", "gone", 5L)))

        repeat(2) { updater.update() }

        assertEquals(
            setOf("Lesson" to "a1-new", "Reading" to "new-text", "Entry" to "new", "Mistake" to "a1-old"),
            dao.links().map { it.kind to it.targetId }.toSet(),
        )
        assertEquals(setOf(NoteWordEntity("note-1", "new", 4L), NoteWordEntity("note-1", "gone", 5L)), dao.words().toSet())
    }

    @Test
    fun aChainOfRenamesEndsAtTheLatestId() = runBlocking {
        install("new")
        db.cards().insertIfMissing(DeckInstaller.newCards("tp-oldest"))
        db.cards().upsert(studied("tp-oldest", lastReview = 10L, stability = 7.0).copy(flag = Flag.Shaky))

        updater.update()

        assertEquals(Flag.Shaky, recognition("new").flag)
        assertTrue(db.cards().forEntry("tp-oldest").isEmpty())
        assertTrue(db.cards().forEntry("tp-old").isEmpty())
    }

    @Test
    fun retiredAndCurrentIdsStayAsTheyAre() = runBlocking {
        install("gone", "new")
        db.cards().upsert(studied("gone", lastReview = 10L, stability = 3.0))
        db.cards().upsert(studied("new", lastReview = 20L, stability = 4.0))

        updater.update()

        assertEquals(3.0, recognition("gone").stability, 0.0)
        assertEquals(4.0, recognition("new").stability, 0.0)
        assertEquals(setOf("gone", "new"), db.entries().all().map { it.id }.toSet())
    }

    @Test
    fun lessonScoresMissedGendersSortingAndTopicsFollowTheirIds() = runBlocking {
        lessons.record("a1-old", LessonScore(9, 10), now = 5L)
        lessons.record("a1-new", LessonScore(6, 10), now = 8L)
        gender.record("tp-old", correct = false)
        triage.push("tp-oldest", Sort.Familiar)
        settings.update { it.copy(topics = setOf("old-topic", "food")) }

        updater.update()

        val lesson = lessons.records.value.getValue("a1-new")
        assertEquals(LessonScore(9, 10), lesson.best)
        assertEquals(2, lesson.runs)
        assertEquals(8L, lesson.lastRun)
        assertEquals(setOf("a1-new"), lessons.records.value.keys)
        assertEquals(setOf("new"), gender.missed())
        assertEquals(listOf("new" to Sort.Familiar), triage.all())
        assertEquals(setOf("new-topic", "food"), settings.current().topics)
    }

    @Test
    fun finishedReadingsFollowTheirIds() = runBlocking {
        activity.markReading("old-text", true)
        activity.markReading("albatros", true)

        updater.update()

        assertEquals(setOf("new-text", "albatros"), activity.totals.value.readingsDone)
    }

    @Test
    fun todaysResumeRowFollowsItsLesson() = runBlocking {
        val last = LastActivityStore(app).apply { clear() }
        last.record(ActivityKind.Lesson, "a1-old")

        IdUpdater(db, settings, progress, triage, last) { changes }.update()

        assertEquals(LastActivity(ActivityKind.Lesson, "a1-new"), last.current.value)
        last.clear()
    }

    @Test
    fun readingPositionsFollowTheirTexts() = runBlocking {
        val positions = ReadingPositions(app).apply { clear() }
        positions.save("old-text", ReadingPosition(2, 5))

        IdUpdater(db, settings, progress, triage, readingPositions = positions) { changes }.update()

        assertEquals(mapOf("new-text" to ReadingPosition(2, 5)), positions.current.value)
        positions.clear()
    }
}
