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

import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LessonProgressTest {
    private lateinit var db: OuiDatabase
    private lateinit var progress: Progress
    private val lessons get() = progress.lessons

    @Before
    fun setUp() {
        db = memoryDatabase()
        progress = testProgress(db)
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    /** The scores as a fresh start reads them from the database. */
    private fun reopen() = runBlocking {
        progress.flush()
        testProgress(db).also { it.load() }.lessons
    }

    private fun replacing(block: suspend () -> Unit) = runBlocking { progress.replacing(block = block) }

    @Test
    fun aBetterRunReplacesTheBestAndEveryRunCounts() {
        assertFalse("a first run is not a new best over anything", lessons.record("a1", LessonScore(6, 10), now = 1))
        assertTrue(lessons.record("a1", LessonScore(9, 10), now = 2))
        assertFalse(lessons.record("a1", LessonScore(7, 10), now = 3))
        assertEquals(LessonRecord(LessonScore(9, 10), runs = 3, lastRun = 3, doneAt = 2), lessons.records.value["a1"])
        assertEquals(lessons.records.value, reopen().records.value)
    }

    /** The date is for looking back on, so one from before 2.0.0 stays unknown rather than wrong. */
    @Test
    fun theDateIsThatOfTheFirstRunGoodEnough() {
        lessons.record("a1", LessonScore(5, 10), now = 1)
        assertNull(lessons.records.value.getValue("a1").doneAt)
        listOf(2L, 3L, 4L).forEach { lessons.record("a1", LessonScore(10, 10), now = it) }
        assertEquals(2L, reopen().records.value.getValue("a1").doneAt)
        assertEquals(2L, lessons.export().single().doneAt)

        replacing { lessons.replace(listOf(BackupLesson("a1", 9, 10, 2, 5), BackupLesson("a2", 3, 10, 1, 5, doneAt = 5), BackupLesson("a3", 9, 10, 1, 5, doneAt = 4)), emptyMap()) }
        lessons.record("a1", LessonScore(10, 10), now = 9)
        lessons.record("a2", LessonScore(10, 10), now = 9)
        assertEquals(mapOf("a1" to null, "a2" to 9L, "a3" to 4L), lessons.records.value.mapValues { it.value.doneAt })
        replacing { lessons.rename(IdTable(renamed = mapOf("a3" to "a2"))) }
        assertEquals(4L, reopen().records.value.getValue("a2").doneAt)
    }

    @Test
    fun aLongerPerfectRunIsNotABetterOne() {
        lessons.record("a1", LessonScore(10, 10))
        assertFalse(lessons.record("a1", LessonScore(20, 20)))
        assertEquals(LessonScore(10, 10), lessons.records.value.getValue("a1").best)
    }

    @Test
    fun marksOverrideRunsUntilTheyAgree() {
        lessons.record("done", LessonScore(9, 10))
        lessons.mark("done", false)
        lessons.mark("todo", true)
        assertEquals(mapOf("done" to false, "todo" to true), lessons.marks.value)
        assertEquals(setOf("todo"), LessonProgress.done(lessons.records.value, lessons.marks.value))
        assertEquals(lessons.marks.value, reopen().marks.value)

        // A mark that says the same as the runs is dropped.
        lessons.mark("done", true)
        lessons.mark("todo", false)
        assertEquals(emptyMap<String, Boolean>(), lessons.marks.value)
        assertEquals(setOf("done"), LessonProgress.done(lessons.records.value, lessons.marks.value))
    }

    /** So that a lesson marked done by hand can be told from one marked long ago, like a text marked read. */
    @Test
    fun aMarkKeepsItsDateAsLongAsItStands() {
        lessons.mark("a1", true, now = 5)
        lessons.mark("a1", true, now = 6)
        lessons.record("a1", LessonScore(1, 10))
        assertEquals(mapOf("a1" to 5L), reopen().markDates)
        lessons.mark("a1", false)
        lessons.mark("a2", true, now = 7)
        lessons.record("a2", LessonScore(9, 10))
        assertEquals(emptyMap<String, Long>(), reopen().markDates)

        // A backup before 2.0.0 has no dates, and one without its mark has no place.
        replacing { lessons.replace(emptyList(), mapOf("old" to true, "new" to true), mapOf("new" to 8, "none" to 1)) }
        assertEquals(mapOf("new" to 8L), lessons.markDates)
        replacing { lessons.rename(IdTable(renamed = mapOf("new" to "newer"))) }
        assertEquals(mapOf("newer" to 8L), reopen().markDates)
        assertEquals(mapOf("old" to true, "newer" to true), lessons.marks.value)
    }

    @Test
    fun aPassingRunDropsAMarkAndAWeakOneKeepsADoneMark() {
        lessons.mark("a1", true)
        lessons.record("a1", LessonScore(1, 10))
        assertEquals(mapOf("a1" to true), lessons.marks.value)
        assertEquals(setOf("a1"), LessonProgress.done(lessons.records.value, lessons.marks.value))
        lessons.record("a1", LessonScore(9, 10))
        assertEquals(emptyMap<String, Boolean>(), lessons.marks.value)

        lessons.record("a2", LessonScore(10, 10))
        lessons.mark("a2", false)
        lessons.record("a2", LessonScore(8, 10))
        assertEquals(emptyMap<String, Boolean>(), lessons.marks.value)
    }

    @Test
    fun aRunWithMostAnswersWrongDoesNotCountAsDone() {
        lessons.record("weak", LessonScore(3, 9))
        lessons.record("good", LessonScore(8, 9))
        assertEquals(setOf("good"), LessonProgress.done(lessons.records.value, lessons.marks.value))
        // Marking the weak one done works, and marking it not done is the same as the runs, so no mark is kept.
        lessons.mark("weak", false)
        assertEquals(emptyMap<String, Boolean>(), lessons.marks.value)
    }

    @Test
    fun idsThatWouldBreakTheFileAreIgnored() {
        lessons.mark("", true)
        lessons.mark("a|b", true)
        lessons.mark("a\nb", true)
        assertEquals(emptyMap<String, Boolean>(), lessons.marks.value)
        replacing { lessons.replace(emptyList(), mapOf("ok" to true, "a|b" to true, " " to false, "c\rd" to true)) }
        assertEquals(mapOf("ok" to true), lessons.marks.value)
    }

    @Test
    fun aBackupRoundTripsAndBadRowsAreLeftOut() {
        lessons.record("a1", LessonScore(8, 10), now = 5)
        val backup = lessons.export()
        replacing { lessons.clear() }
        assertEquals(emptyMap<String, LessonRecord>(), lessons.records.value)
        assertEquals(emptyMap<String, LessonRecord>(), reopen().records.value)

        replacing {
            lessons.replace(
                backup + listOf(
                    BackupLesson("empty", 0, 0, 1, 1),
                    BackupLesson("toomany", 11, 10, 1, 1),
                    BackupLesson("bad|id", 1, 2, 1, 1),
                    BackupLesson("noruns", 1, 2, 0, 1),
                ),
                emptyMap(),
            )
        }
        assertEquals(setOf("a1", "noruns"), lessons.records.value.keys)
        assertEquals(LessonRecord(LessonScore(8, 10), 1, 5, doneAt = 5), lessons.records.value["a1"])
        assertEquals(1, lessons.records.value.getValue("noruns").runs)
        assertEquals(lessons.records.value, reopen().records.value)
    }

    /** A better run can be a shorter one, with fewer points. What was earned stays. */
    @Test
    fun aBetterButShorterRunCostsNoPoints() {
        fun points() = lessons.records.value.getValue("a1").points
        lessons.record("a1", LessonScore(14, 18), now = 1)
        assertEquals(140, points())
        assertTrue(lessons.record("a1", LessonScore(8, 9), now = 2))
        assertEquals(LessonScore(8, 9), lessons.records.value.getValue("a1").best)
        assertEquals(2, lessons.records.value.getValue("a1").stars)
        assertEquals(140, points())
        assertEquals("a longer run that is no better earns nothing", 140, run { lessons.record("a1", LessonScore(15, 18), now = 3); points() })
        lessons.record("a1", LessonScore(9, 9), now = 4)
        assertEquals(140, points())
        assertEquals(lessons.records.value, reopen().records.value)
        lessons.record("b", LessonScore(8, 9), now = 5)
        lessons.record("b", LessonScore(9, 9), now = 6)
        assertEquals(LessonRecord(LessonScore(9, 9), runs = 2, lastRun = 6, doneAt = 5), lessons.records.value["b"])
    }

    @Test
    fun pointsOfADamagedBackupStayInRange() {
        replacing { lessons.replace(listOf(BackupLesson("a", 8, 9, points = Int.MAX_VALUE), BackupLesson("b", 8, 9, points = -5), BackupLesson("c", Int.MAX_VALUE, Int.MAX_VALUE)), emptyMap()) }
        assertEquals(listOf(1_000, 80, 1_000), listOf("a", "b", "c").map { lessons.records.value.getValue(it).points })
    }

    @Test
    fun aRenamedLessonKeepsItsBestRunAndMark() {
        lessons.record("old", LessonScore(9, 10), now = 4)
        lessons.record("new", LessonScore(5, 10), now = 7)
        lessons.mark("gone", true)
        replacing { lessons.rename(IdTable(renamed = mapOf("old" to "new", "gone" to "moved"))) }
        assertEquals(LessonRecord(LessonScore(9, 10), runs = 2, lastRun = 7, doneAt = 4), lessons.records.value["new"])
        assertEquals(setOf("new"), lessons.records.value.keys)
        assertEquals(mapOf("moved" to true), lessons.marks.value)
        assertEquals(lessons.records.value, reopen().records.value)
    }

    @Test
    fun aChangeMadeWhileARestoreWaitsIsSavedAfterIt() = runBlocking {
        lessons.record("before", LessonScore(1, 2))
        progress.replacing { lessons.replace(listOf(BackupLesson("restored", 3, 4, 1, 1)), emptyMap()) }
        lessons.record("after", LessonScore(1, 2))
        assertEquals(setOf("restored", "after"), reopen().records.value.keys)
    }

    @Test
    fun aFinishedLessonHasTheDateOfItsLastRunOrItsMark() {
        lessons.record("passed", LessonScore(9, 10), now = 4)
        lessons.record("passed", LessonScore(2, 10), now = 7)
        lessons.record("tried", LessonScore(1, 10), now = 8)
        lessons.record("undone", LessonScore(9, 10), now = 8)
        lessons.mark("undone", false, now = 9)
        lessons.mark("marked", true, now = 5)
        assertEquals(mapOf("passed" to 7L, "marked" to 5L), lessons.finished())
        assertEquals(lessons.finished(), reopen().finished())
    }
}
