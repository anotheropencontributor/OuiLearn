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
import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class TriageHistoryTest {
    private lateinit var history: TriageHistory

    @Before
    fun setUp() {
        history = TriageHistory(RuntimeEnvironment.getApplication())
        history.clear()
    }

    @Test
    fun undoTakesTheLastSortFirst() {
        history.push("a", Sort.Learn)
        history.pushAll(listOf("b", "c"), Sort.Ignore)
        history.pushAll(emptyList(), Sort.Familiar)
        assertEquals(listOf("a" to Sort.Learn, "b" to Sort.Ignore, "c" to Sort.Ignore), history.all())
        assertEquals("c" to Sort.Ignore, history.pop())
        assertEquals("b" to Sort.Ignore, history.pop())
        assertEquals("a" to Sort.Learn, history.pop())
        assertNull(history.pop())
    }

    @Test
    fun onlyTheLatestFiftyAreKept() {
        repeat(60) { history.push("w$it", Sort.Unsure) }
        val all = history.all()
        assertEquals(50, all.size)
        assertEquals("w10", all.first().first)
        assertEquals("w59", all.last().first)
    }

    @Test
    fun theHistorySurvivesARestart() {
        history.push("a", Sort.Familiar)
        assertEquals(listOf("a" to Sort.Familiar), TriageHistory(RuntimeEnvironment.getApplication()).all())
    }

    @Test
    fun removingOnlyDropsTheSameSort() {
        history.push("a", Sort.Learn)
        history.push("a", Sort.Ignore)
        history.push("b", Sort.Learn)
        history.remove(listOf("a", "b"), Sort.Learn)
        assertEquals(listOf("a" to Sort.Ignore), history.all())
    }

    @Test
    fun renamedWordsAreFiledUnderTheirNewIds() {
        history.push("old", Sort.Learn)
        history.push("kept", Sort.Unsure)
        history.rename(IdTable(renamed = mapOf("old" to "newer", "newer" to "newest")))
        assertEquals(listOf("newest" to Sort.Learn, "kept" to Sort.Unsure), history.all())
    }

    @Test
    fun undoIsOfferedOnlyWhileCardsAreAsSortingLeftThem() {
        fun card(flag: Flag = Flag.None, priority: Int = 0, reps: Int = 0) =
            CardEntity("w", Direction.Recognition, flag = flag, priority = priority, reps = reps)

        assertTrue(Triage.canUndo(listOf(card(priority = 1)), Sort.Learn))
        assertFalse(Triage.canUndo(listOf(card()), Sort.Learn))
        assertTrue(Triage.canUndo(listOf(card(Flag.Shaky)), Sort.Unsure))
        assertTrue(Triage.canUndo(listOf(card(Flag.Mastered)), Sort.Familiar))
        assertTrue(Triage.canUndo(listOf(card(Flag.Ignored)), Sort.Ignore))
        assertFalse(Triage.canUndo(listOf(card(Flag.Mastered)), Sort.Ignore))
        // A card that has been reviewed since, or no cards at all, can't be put back.
        assertFalse(Triage.canUndo(listOf(card(Flag.Shaky, reps = 1)), Sort.Unsure))
        assertFalse(Triage.canUndo(listOf(card(Flag.Ignored), card(Flag.None)), Sort.Ignore))
        assertFalse(Triage.canUndo(emptyList(), Sort.Learn))
    }
}
