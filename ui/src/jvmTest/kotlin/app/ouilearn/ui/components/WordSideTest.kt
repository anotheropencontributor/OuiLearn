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

package app.ouilearn.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the window of a word stands, in a room of 1400 by 850. */
class WordSideTest {
    private val room = IntRect(24, 24, 1416, 876)
    private val size = IntSize(400, 300)

    private fun place(pressed: PressedPlace, size: IntSize = this.size, side: WordSide = WordSide()) = IntRect(side.place(pressed, size, room, 8), size)

    private fun IntRect.covers(other: Rect) = overlaps(IntRect(other.left.toInt(), other.top.toInt(), other.right.toInt(), other.bottom.toInt()))

    private fun lines(left: Float, right: Float) = PressedPlace(Rect(left + 100, 200f, left + 160, 224f), Rect(left, 200f, right, 272f), Rect(left, 104f, right, 440f))

    @Test
    fun besideATextWithRoomNothingOfItIsHidden() {
        assertFalse(place(lines(100f, 900f)).covers(lines(100f, 900f).text))
        assertFalse(place(lines(500f, 1300f)).covers(lines(500f, 1300f).text))
    }

    @Test
    fun aTextAsWideAsThePageKeepsItsSentence() {
        val pressed = lines(60f, 1380f)
        val window = place(pressed)
        assertFalse(window.covers(pressed.sentence))
        assertTrue(window.top >= 280)
    }

    @Test
    fun atTheFootOfThePageItStandsOverTheSentence() {
        val pressed = PressedPlace(Rect(200f, 700f, 260f, 724f), Rect(60f, 700f, 1380f, 748f), Rect(60f, 604f, 1380f, 844f))
        assertTrue(place(pressed).bottom <= 692)
    }

    @Test
    fun aSentenceLongerThanThePageStillShowsItsWord() {
        val pressed = PressedPlace(Rect(200f, 400f, 260f, 424f), Rect(30f, 30f, 1400f, 870f), Rect(30f, 30f, 1400f, 870f))
        assertFalse(place(pressed).covers(pressed.word))
        assertTrue(room.contains(place(pressed).topLeft) && place(pressed).bottom <= room.bottom)
    }

    @Test
    fun itStaysOnItsSideWhenItsHeightChanges() {
        val pressed = PressedPlace(Rect(200f, 500f, 260f, 524f), Rect(60f, 500f, 1380f, 548f), Rect(60f, 500f, 1380f, 548f))
        val side = WordSide()
        val before = place(pressed, side = side)
        val after = place(pressed, IntSize(400, 240), side)
        assertEquals(before.top, after.top)
        assertEquals(before.left, after.left)
    }

    @Test
    fun aWordOpenedFromAListLaterDoesNotStandWhereItWasClickedBefore() {
        val pressed = lines(100f, 900f)
        val words = PressedWord()
        words.set("lève", pressed)
        assertEquals(pressed, words.take("lève", "se lever"))
        assertNull(words.take("lève", "se lever"))
        words.set("lève", pressed)
        assertNull(words.take("café", "un café"))
        assertNull(words.take("lève", "se lever"))
    }
}
