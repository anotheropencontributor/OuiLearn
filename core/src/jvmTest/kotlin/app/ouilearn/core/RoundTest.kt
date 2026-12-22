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

import app.ouilearn.core.practice.Round
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoundTest {
    @Test
    fun aMissComesBackOnceAtTheEndAndOnlyFirstTriesScore() {
        var round = Round(3, Round.AT_THE_END)
        round = round.answer(true).next().answer(false).next().answer(false)
        assertEquals(5, round.length)
        assertFalse(round.isRepeat)
        round = round.next()
        assertEquals(1, round.current)
        assertTrue(round.isRepeat)
        // A repeat answered right doesn't raise the score, and a repeat missed doesn't come back again.
        round = round.answer(true).next().answer(false)
        assertEquals(2, round.current)
        assertTrue(round.isLast)
        assertEquals(5, round.length)
        assertEquals(1 to 3, round.right to round.size)
        assertEquals(listOf(1, 2), round.missed)
        round = round.next()
        assertTrue(round.done)
        assertEquals(null, round.current)
        assertEquals(round, round.next())
        assertEquals(round, round.answer(false))
    }

    @Test
    fun aMissCanComeBackAFewQuestionsLater() {
        val missed = Round(6, comeBackAfter = 3).answer(false)
        assertEquals(listOf(0, 1, 2, 3, 0, 4, 5), missed.order)
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 4, 5), missed.next().answer(false).order)
        // With fewer left than that, it comes back at the end.
        val late = missed.copy(index = 5).answer(false)
        assertEquals(listOf(0, 1, 2, 3, 0, 4, 5, 4), late.order)
        assertEquals(listOf(0, 0), Round(1, comeBackAfter = 3).answer(false).order)
    }

    @Test
    fun aMissStaysAwayWhereNothingComesBack() {
        val round = Round(2).answer(false).next().answer(true)
        assertEquals(listOf(0, 1), round.order)
        assertEquals(listOf(0), round.missed)
        assertTrue(round.isLast)
        assertEquals(1, round.right)
    }

    @Test
    fun countItAsRightTakesTheMissBack() {
        val round = Round(3, Round.AT_THE_END).answer(false).next().answer(false).overrule()
        assertEquals(listOf(0, 1, 2, 0), round.order)
        assertEquals(1, round.right)
        assertEquals(listOf(0), round.missed)
        // Twice, or after a right answer, it changes nothing, and on a question that came back only that it was put right.
        assertEquals(round, round.overrule())
        val again = round.next().answer(true).next().answer(false)
        assertTrue(again.isRepeat)
        assertEquals(again.copy(putRight = listOf(0)), again.overrule())
    }

    @Test
    fun everyRoundAsksEachQuestionAndEachMissOnceMore() {
        val random = Random(4)
        repeat(300) {
            val size = random.nextInt(1, 25)
            val comeBackAfter = listOf(null, 0, 3, Round.AT_THE_END).random(random)
            var round = Round(size, comeBackAfter)
            var right = 0
            val asked = ArrayList<Int>()
            while (!round.done) {
                val question = round.current!!
                val first = question !in asked
                assertEquals(!first, round.isRepeat)
                asked += question
                val correct = random.nextBoolean()
                round = round.answer(correct)
                if (first && correct) right++
                if (first && !correct && random.nextInt(4) == 0) {
                    round = round.overrule()
                    right++
                }
                round = round.next()
            }
            assertEquals((0 until size).toList(), asked.distinct())
            assertEquals(size, right + round.missed.size)
            assertEquals(right, round.right)
            assertEquals(if (comeBackAfter == null) size else size + round.missed.size, asked.size)
            assertEquals(round.order, asked)
        }
    }

    @Test
    fun aMissPutRightAtTheEndIsRemembered() {
        var round = Round(3, Round.AT_THE_END).answer(false).next().answer(false).next().answer(true).next()
        round = round.answer(true).next().answer(false)
        assertEquals(listOf(0), round.putRight)
        assertEquals(listOf(0, 1), round.missed)
        assertEquals(1, round.right)
        // Counting a repeat as right says it was put right, and the score stays.
        round = round.overrule()
        assertEquals(listOf(0, 1), round.putRight)
        assertEquals(1, round.right)
        assertEquals(5, round.length)
    }
}
