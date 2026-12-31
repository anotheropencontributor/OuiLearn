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

import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteText
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LessonMarkEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** What was studied before a late restore joins the restored history, and neither loses anything. */
class ProgressJoinTest {
    private val restored = memoryDatabase()
    private val later = memoryDatabase()

    @After
    fun tearDown() {
        restored.close()
        later.close()
    }

    private suspend fun OuiDatabase.review(id: String, at: Long) =
        reviews().insert(ReviewEntity(entryId = id, direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = CardState.New, intervalMinutes = 10, durationMs = 900))

    private suspend fun OuiDatabase.card(id: String) = cards().forEntry(id).single()

    private fun studied(id: String, reps: Int, at: Long, stability: Double, flag: Flag = Flag.None) =
        CardEntity(id, Direction.Recognition, CardState.Review, stability = stability, lastReview = at, reps = reps, flag = flag, introducedAt = at)

    @Test
    fun cardsAndReviewsOfBothAreKept() = runBlocking {
        restored.cards().upsertAll(listOf(studied("both", 30, 100, 200.0), CardEntity("new", Direction.Recognition), studied("old", 5, 90, 20.0)))
        restored.review("both", 100); restored.review("old", 90)
        later.cards().upsertAll(listOf(studied("both", 1, 500, 2.0, Flag.Ignored), studied("new", 1, 510, 3.0), CardEntity("unknown", Direction.Recognition, priority = 1), CardEntity("untouched", Direction.Recognition)))
        later.review("both", 500); later.review("new", 510)

        restored.addProgressFrom(later)

        assertEquals("the long history keeps its schedule, with the later mark", studied("both", 30, 100, 200.0, Flag.Ignored), restored.card("both"))
        assertEquals(studied("new", 1, 510, 3.0), restored.card("new"))
        assertEquals(studied("old", 5, 90, 20.0), restored.card("old"))
        assertEquals(1, restored.card("unknown").priority)
        assertEquals(listOf(90L, 100L, 500L, 510L), restored.reviews().all().map { it.reviewedAt })
    }

    @Test
    fun notesOwnWordsAndLessonsOfBothAreKept() = runBlocking {
        val own = EntryEntity("user-1", "custom", "Word", "A1", "papoter", "to chat", null, "All", null, "papoter", "{}", custom = true, updatedAt = 1)
        later.entries().upsert(listOf(own))
        later.cards().upsertAll(listOf(CardEntity("user-1", Direction.Recognition), CardEntity("user-1", Direction.Production)))
        restored.notes().upsert(listOf(NoteEntity("a", "un", 1)))
        later.notes().upsert(listOf(NoteEntity("a", "deux", 2), NoteEntity("b", "trois", 2)))
        restored.progress().replaceLessons(listOf(LessonRecordEntity("l1", 9, 10, 3, 50, doneAt = 40)), listOf(LessonMarkEntity("l2", true, 41), LessonMarkEntity("same", true, 42), LessonMarkEntity("undated", true), LessonMarkEntity("other", true, 43)))
        later.progress().replaceLessons(listOf(LessonRecordEntity("l1", 9, 10, 1, 60, doneAt = 60), LessonRecordEntity("l3", 7, 10, 1, 61)), listOf(LessonMarkEntity("l4", true, 62), LessonMarkEntity("same", true, 63), LessonMarkEntity("undated", true, 64), LessonMarkEntity("other", false, 65)))

        restored.addProgressFrom(later)

        assertEquals(listOf(own), restored.entries().custom())
        assertEquals(2, restored.cards().forEntry("user-1").size)
        assertEquals(mapOf("a" to "un\n\ndeux", "b" to "trois"), restored.notes().all().associate { it.entryId to it.text })
        assertEquals(setOf(LessonRecordEntity("l1", 9, 10, 4, 60, doneAt = 40), LessonRecordEntity("l3", 7, 10, 1, 61)), restored.progress().lessonRecords().toSet())
        assertEquals(
            setOf(
                LessonMarkEntity("l2", true, 41), LessonMarkEntity("l4", true, 62), LessonMarkEntity("same", true, 42),
                LessonMarkEntity("undated", true), LessonMarkEntity("other", false, 65),
            ),
            restored.progress().lessonMarks().toSet(),
        )
    }

    /** Whichever of the two the better but shorter run was on. */
    @Test
    fun aLessonKeepsTheMostPointsOfBoth() = runBlocking {
        restored.progress().replaceLessons(listOf(LessonRecordEntity("a", 14, 18, 1, 50), LessonRecordEntity("b", 8, 9, 2, 50, points = 140), LessonRecordEntity("c", 8, 9, 1, 50)), emptyList())
        later.progress().replaceLessons(listOf(LessonRecordEntity("a", 8, 9, 1, 60, doneAt = 60), LessonRecordEntity("b", 9, 9, 1, 60), LessonRecordEntity("c", 14, 18, 1, 60)), emptyList())
        restored.addProgressFrom(later)
        assertEquals(
            listOf(LessonRecordEntity("a", 8, 9, 2, 60, doneAt = 60, points = 140), LessonRecordEntity("b", 9, 9, 3, 60, points = 140), LessonRecordEntity("c", 8, 9, 2, 60, points = 140)),
            restored.progress().lessonRecords().sortedBy { it.lessonId },
        )
    }

    @Test
    fun freeNotesOfBothAreKept() = runBlocking {
        val old = BackupNote("note-1", "Cours", "un", updatedAt = 5, versions = listOf(4), links = listOf(BackupNoteLink("Lesson", "a1-cafe")))
        val new = BackupNote("note-2", "Cours", "deux", updatedAt = 9, versions = listOf(9), words = listOf(BackupNoteWord("a", 9)))
        restored.writeNotes(LearnerNotes(mapOf("a" to NoteText("un", 5)), listOf(old)))
        later.writeNotes(LearnerNotes(free = listOf(new)))
        later.markNotesDeleted(mapOf("a" to 8, "b" to 8))
        repeat(2) { restored.addProgressFrom(later) }
        assertEquals(LearnerNotes(mapOf("a" to NoteText("un", 5)), listOf(old, new)), restored.readNotes())
        assertEquals("a note deleted later on another device's word is not this one", mapOf("b" to 8L), restored.deletedNotes())
    }

    @Test
    fun countsAddUpOnceHoweverOftenItRuns() = runBlocking {
        val before = ActivityProgress.State(
            totals = ActivityTotals(readingsDone = setOf("r1", "both", "undated"), readingDates = mapOf("r1" to 1, "both" to 2), genderRight = 40, linkingRight = 2),
            daily = DailyActivity(10, mapOf(RoutineStep(RoutineKind.LeOuLa) to 3)),
            routineDays = setOf(9), goalDays = setOf(8, 9), goalChecked = 9, restDays = setOf(7, 10, 20), restChecked = 9,
        )
        val since = ActivityProgress.State(
            totals = ActivityTotals(readingsDone = setOf("r2", "both", "undated"), readingDates = mapOf("r2" to 7, "both" to 8, "undated" to 9), genderRight = 5, conjugationRight = 7),
            daily = DailyActivity(20, mapOf(RoutineStep(RoutineKind.Readings) to 1)),
            routineDays = setOf(20), goalDays = setOf(20), goalChecked = 19, restDays = setOf(9, 18), restChecked = 19, readToday = setOf("r2"), readTodayDay = 20,
        )
        ActivityProgress.save(restored, before)
        ActivityProgress.save(later, since)
        restored.progress().replaceGenderMissed(with(GenderHistory) { listOf("x", "y").toRows() })
        later.progress().replaceGenderMissed(with(GenderHistory) { listOf("z", "x").toRows() })
        later.review("a", 1)

        repeat(2) { restored.addProgressFrom(later) }

        assertEquals(
            before.copy(
                totals = ActivityTotals(readingsDone = setOf("r1", "r2", "both", "undated"), readingDates = mapOf("r1" to 1, "r2" to 7, "both" to 2), genderRight = 45, conjugationRight = 7, linkingRight = 2),
                daily = since.daily, routineDays = setOf(9, 20), goalDays = setOf(8, 9, 20), restDays = setOf(7, 10, 18), readToday = setOf("r2"), readTodayDay = 20,
            ),
            ActivityProgress.read(restored),
        )
        assertEquals(listOf("y", "z", "x"), restored.progress().genderMissed().map { it.entryId })
        assertEquals(1, restored.reviews().all().size)
    }
}
