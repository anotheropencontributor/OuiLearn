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

package app.ouilearn.core

import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.progress.ProgressMerge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProgressMergeTest {
    private fun card(
        id: String,
        state: String = "Review",
        lastReview: Long? = 100L,
        reps: Int = 3,
        flag: String = "None",
        priority: Int = 0,
        stability: Double = 10.0,
    ) = BackupCard(id, "fr_en", state, 0, stability, 5.0, 200L, lastReview, reps, 0, flag, 1L, priority)

    private val fresh = card("new-id", state = "New", lastReview = null, reps = 0, stability = 0.0)

    @Test
    fun studiedProgressMovesOntoAnUntouchedCard() {
        val merged = ProgressMerge.card(current = fresh, moved = card("old-id", stability = 42.0))
        assertEquals("new-id", merged.entryId)
        assertEquals(42.0, merged.stability)
        assertEquals("Review", merged.state)
    }

    @Test
    fun anUntouchedOldCardChangesNothing() {
        val studied = card("new-id", stability = 7.0)
        assertEquals(studied, ProgressMerge.card(current = studied, moved = card("old-id", state = "New", lastReview = null, reps = 0)))
    }

    @Test
    fun betweenTwoStudiedCardsTheOneReviewedLastWins() {
        val older = card("new-id", lastReview = 100L, stability = 1.0)
        val newer = card("old-id", lastReview = 500L, stability = 2.0)
        assertEquals(2.0, ProgressMerge.card(current = older, moved = newer).stability)
        assertEquals(2.0, ProgressMerge.card(current = newer.copy(entryId = "new-id"), moved = older.copy(entryId = "old-id")).stability)
    }

    @Test
    fun aFlagWithoutReviewsCountsAsTouched() {
        val merged = ProgressMerge.card(current = fresh, moved = card("old-id", state = "New", lastReview = null, reps = 0, flag = "Mastered"))
        assertEquals("Mastered", merged.flag)
        assertEquals("new-id", merged.entryId)
    }

    @Test
    fun aPriorityOnEitherCardIsKept() {
        val merged = ProgressMerge.card(current = card("new-id", lastReview = 900L), moved = card("old-id", lastReview = 100L, priority = 1))
        assertEquals(1, merged.priority)
        assertEquals(900L, merged.lastReview)
    }

    @Test
    fun aFlagOnMovedCardBeatsAPrioritisedNewCard() {
        val current = card("new-id", state = "New", lastReview = null, reps = 0, priority = 1)
        val moved = card("old-id", state = "New", lastReview = null, reps = 0, flag = "Mastered")
        val merged = ProgressMerge.card(current = current, moved = moved)
        assertEquals("Mastered", merged.flag)
        assertEquals(1, merged.priority)
    }

    @Test
    fun notesAreBothKept() {
        assertEquals("mine\n\nolder", ProgressMerge.note("mine", "older"))
        assertEquals("same", ProgressMerge.note("same", " same "))
        assertEquals("older", ProgressMerge.note("", "older"))
    }

    @Test
    fun aNoteThatHoldsTheOtherStaysAlone() {
        assertEquals("mine and older", ProgressMerge.note("mine and older", "older"))
        assertEquals("mine and older", ProgressMerge.note("older", "mine and older"))
        assertEquals("mine\n\nolder", ProgressMerge.note("mine\n\nolder", "older\n\nmine"))
        assertEquals("mine\n\nolder", ProgressMerge.note(ProgressMerge.note("mine", "older"), "older"))
        // A paragraph counts only as a whole: « a » is a word of its own here.
        assertEquals("mal\n\nb\n\na\n\nb", ProgressMerge.note("mal\n\nb", "a\n\nb"))
    }

    @Test
    fun lessonsKeepTheBestRunAndCountEveryRun() {
        val merged = ProgressMerge.lesson(
            current = BackupLesson("a1-new", correct = 6, total = 10, runs = 2, lastRun = 50L),
            moved = BackupLesson("a1-old", correct = 9, total = 10, runs = 3, lastRun = 20L),
        )
        assertEquals(BackupLesson("a1-new", correct = 9, total = 10, runs = 5, lastRun = 50L), merged)
    }

    @Test
    fun lessonsKeepTheMostPointsInWhateverOrderTheyAreMerged() {
        val runs = listOf(BackupLesson("a1", 14, 18), BackupLesson("a1", 8, 9), BackupLesson("a1", 9, 9), BackupLesson("a1", 8, 9, points = 150))
        for (a in runs) for (b in runs) for (c in runs) {
            val merged = ProgressMerge.lesson(ProgressMerge.lesson(a, b), c)
            val best = listOf(a, b, c).maxOf { it.correct * 18 / it.total }
            assertEquals(best, merged.correct * 18 / merged.total)
            val points = { it: BackupLesson -> maxOf(it.points, it.correct * 10 + if (it.correct == it.total) 20 else 0) }
            assertEquals(listOf(a, b, c).maxOf(points), points(merged))
        }
        assertEquals(0, ProgressMerge.lesson(runs[1], runs[2]).points)
    }

    /** Two runs as good as each other, of which one was longer. */
    @Test
    fun mergingLessonsEitherWayRoundGivesTheSame() {
        val runs = listOf(
            BackupLesson("a1", 5, 5, runs = 1, lastRun = 5, doneAt = 5), BackupLesson("a1", 10, 10, runs = 2, lastRun = 3, doneAt = 3),
            BackupLesson("a1", 5, 5, runs = 1, lastRun = 9, doneAt = 9, points = 140), BackupLesson("a1", 14, 18, runs = 1, lastRun = 1),
        )
        for (a in runs) for (b in runs) assertEquals(ProgressMerge.lesson(a, b), ProgressMerge.lesson(b, a))
        assertEquals(10 to 0, ProgressMerge.lesson(runs[0], runs[1]).let { it.correct to it.points })
    }

    @Test
    fun theFirstDateALessonWasDoneStays() {
        fun lesson(correct: Int, doneAt: Long?) = BackupLesson("a1", correct, 10, doneAt = doneAt)
        fun date(a: BackupLesson, b: BackupLesson) = ProgressMerge.lesson(a, b).doneAt.also { assertEquals(it, ProgressMerge.lesson(b, a).doneAt) }
        assertEquals(4L, date(lesson(9, 4), lesson(10, 7)))
        assertEquals(7L, date(lesson(3, null), lesson(10, 7)))
        // Done before 2.0.0, so on a day nobody knows.
        assertNull(date(lesson(9, null), lesson(10, 7)))
        assertNull(date(lesson(3, null), lesson(4, null)))
    }
}
