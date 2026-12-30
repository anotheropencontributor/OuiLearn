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

package app.ouilearn.ui.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where the words of a sentence stand, and which place a held one takes among them. */
class WordOrderTest {
    private val gap = 6
    private val across = 340

    /** Tiles from a hyphen to a long word, over four lines. */
    private val sizes = listOf(58, 92, 58, 140, 71, 58, 118, 200, 64).map { IntSize(it, 48) }

    private fun place(held: Int, corner: Offset, now: Int? = null) =
        placeFor(corner, sizes[held], sizes.filterIndexed { i, _ -> i != held }, across, gap, now, stays = 4f)

    @Test
    fun aWordThatNoLongerFitsStartsTheNextLine() {
        val sizes = listOf(IntSize(200, 48), IntSize(134, 60), IntSize(1, 48), IntSize(340, 48), IntSize(20, 48))
        assertEquals(listOf(IntOffset(0, 0), IntOffset(206, 0), IntOffset(0, 66), IntOffset(0, 120), IntOffset(0, 174)), inLines(sizes, across, gap))
        assertEquals(emptyList(), inLines(emptyList(), across, gap))
    }

    @Test
    fun aWordKeepsItsPlaceWhenItIsLifted() = sizes.indices.forEach { i ->
        val at = inLines(sizes, across, gap)[i]
        assertEquals(i, place(i, Offset(at.x.toFloat(), at.y.toFloat()), i))
    }

    /** A finger that rests, or trembles on the line between two places, mustn't make words change places again and again. */
    @Test
    fun aRestingFingerSwapsWordsOnceAtMost() = sizes.indices.forEach { held ->
        for (x in -40..360 step 9) for (y in -30..220 step 7) for (before in sizes.indices) {
            val settled = place(held, Offset(x.toFloat(), y.toFloat()), before)
            val places = (0..9).runningFold(settled) { now, i -> place(held, Offset(x + i % 2f, y.toFloat()), now) }
            assertTrue(places.zipWithNext().count { (a, b) -> a != b } <= 1, "word $held at $x, $y after $before: $places")
        }
    }

    @Test
    fun aWordHeldPastTheEndOfTheLastLineIsTheLast() {
        // The last line has one short word, and the place over the finger is in the line before it.
        val others = listOf(58, 71, 98, 92, 58).map { IntSize(it, 48) }
        assertEquals(IntOffset(0, 54), inLines(others, across, gap).last())
        for (x in 40..340 step 20) assertEquals(others.size, placeFor(Offset(x.toFloat(), 58f), IntSize(71, 48), others, across, gap, now = 0, stays = 4f), "at $x")
    }

    @Test
    fun everyPlaceCanBeReached() = sizes.indices.forEach { held ->
        val reached = (-40..360 step 4).flatMap { x -> (-30..220 step 4).map { y -> place(held, Offset(x.toFloat(), y.toFloat())) } }.toSet()
        assertEquals(sizes.indices.toSet(), reached, "word $held")
    }
}
