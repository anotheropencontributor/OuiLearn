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
import app.ouilearn.core.progress.CardSplit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardSplitTest {
    private val day = 86_400_000L
    private val today = 20_000 * day

    /** A learned card that was last seen [interval] days before it is due, [ahead] days from today. */
    private fun card(state: String = "Review", interval: Long = 30, ahead: Long = 5, flag: String = "None", priority: Int = 0) = BackupCard(
        entryId = "shared", direction = "recognition", state = state, step = 0, stability = 28.5, difficulty = 6.1,
        due = today + ahead * day, lastReview = today + (ahead - interval) * day, reps = 9, lapses = 1, flag = flag,
        introducedAt = today - 200 * day, priority = priority,
    )

    @Test
    fun aLearnedCardKeepsWhatFsrsKnows() {
        val from = card()
        val copy = CardSplit.copy(from, "own", today)!!
        assertEquals("own", copy.entryId)
        assertEquals(
            listOf<Any?>("recognition", "Review", 28.5, 6.1, from.lastReview, 9, 1),
            listOf(copy.direction, copy.state, copy.stability, copy.difficulty, copy.lastReview, copy.reps, copy.lapses),
        )
        // The learner didn't start this card today, or on the day they started the other one.
        assertNull(copy.introducedAt)
        assertEquals(copy, CardSplit.copy(from, "own", today))
    }

    @Test
    fun copiesComeAfterTheirCardAndSpreadOut() {
        fun days(from: BackupCard) = (1..300).map { (CardSplit.copy(from, "own-$it", today)!!.due - maxOf(from.due, today)) / day }
        assertEquals((1L..7L).toSet(), days(card(interval = 3)).toSet())
        assertEquals((1L..20L).toSet(), days(card(interval = 40)).toSet())
        assertTrue(days(card(interval = 900)).all { it in 1L..60L })
        // Overdue for a year: the copy still isn't due before tomorrow.
        assertEquals((1L..20L).toSet(), days(card(interval = 40, ahead = -365)).toSet())
    }

    @Test
    fun aForgottenCardIsReviewedLaterInsteadOfToday() {
        val copy = CardSplit.copy(card(state = "Relearning").copy(step = 1), "own", today)!!
        assertEquals("Review" to 0, copy.state to copy.step)
    }

    @Test
    fun aCardNotLearnedYetIsLeftNew() {
        assertNull(CardSplit.copy(card(state = "New"), "own", today))
        assertNull(CardSplit.copy(card(state = "Learning"), "own", today))
        assertNull(CardSplit.copy(card(state = "Learning", flag = "Shaky"), "own", today))
    }

    @Test
    fun marksAndAskedForWordsAreCopied() {
        for (flag in listOf("Mastered", "Ignored")) {
            val copy = CardSplit.copy(card(state = "New", flag = flag), "own", today)!!
            assertEquals(listOf<Any?>("New", flag, 0, null, 0L, null), listOf(copy.state, copy.flag, copy.reps, copy.lastReview, copy.due, copy.introducedAt))
        }
        val asked = CardSplit.copy(card(state = "Learning", priority = 2, flag = "Shaky"), "own", today)!!
        assertEquals(listOf<Any?>("New", 2, "None"), listOf(asked.state, asked.priority, asked.flag))
        assertEquals("Shaky", CardSplit.copy(card(flag = "Shaky"), "own", today)!!.flag)
        assertEquals("Mastered", CardSplit.copy(card(flag = "Mastered"), "own", today)!!.flag)
    }
}
