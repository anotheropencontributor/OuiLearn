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

package app.ouilearn.ui.reading

import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.ReadingPositions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReadingPlaceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var positions: ReadingPositions
    private var read = false
    private val pages = listOf(0, 4, 9).mapIndexed { i, first -> ReadingPage(i, null, first, emptyList(), emptyList()) }

    @Before
    fun store() {
        positions = ReadingPositions(FileKeyValueStore(File(folder.root, "reading.json").path)) { 20_000L }
    }

    private fun place(besideReading: Boolean = false) = ReadingPlace("text", besideReading, positions) { read }

    @Test
    fun opensWhereItWasLeft() {
        positions.save("text", ReadingPosition(1, 2))
        val place = place()
        assertEquals(1, place.page)
        assertEquals(ReadingPosition(1, 2), place.restore)
        place.keep(ReadingPosition(1, 3))
        assertEquals(ReadingPosition(1, 3), positions.of("text"))
    }

    @Test
    fun aTextOpenedAtASentenceKeepsThePlaceUntilAPageIsTurned() {
        positions.save("text", ReadingPosition(2, 1))
        val place = place(besideReading = true)
        place.openAt(5, pages)
        assertEquals(1, place.page)
        assertEquals(ReadingPosition(1, 1), place.restore)
        place.keep(ReadingPosition(1, 1))
        assertEquals(ReadingPosition(2, 1), positions.of("text"))

        place.turnTo(0)
        // Only the first time: the page is composed again and again.
        place.openAt(5, pages)
        assertEquals(0, place.page)
        place.turnTo(1)
        assertEquals(ReadingPosition(1), positions.of("text"))
    }

    @Test
    fun aFinishedTextKeepsNoPlaceUntilItIsReadOn() {
        val place = place()
        place.turnTo(2)
        place.finish()
        assertNull(positions.of("text"))
        place.keep(ReadingPosition(2, 1))
        assertNull(positions.of("text"))
        place.turnTo(1, atEnd = true)
        assertEquals(1, place.openAtEnd)
        assertEquals(ReadingPosition(1), positions.of("text"))
    }

    @Test
    fun aTextReadBeforeKeepsAPlaceOnlyOnceItIsReadAgain() {
        read = true
        val place = place()
        place.keep(ReadingPosition(0, 2))
        assertNull(positions.of("text"))
        place.readOn()
        place.keep(ReadingPosition(0, 2))
        assertEquals(ReadingPosition(0, 2), positions.of("text"))
    }

    @Test
    fun goesOnFromWhereTheTextWasReadElsewhere() {
        val place = place()
        place.goOnFromElsewhere()
        assertNull(place.further)
        place.turnTo(1)
        place.goOnFromElsewhere()
        assertNull("nothing was read since", place.further)

        place().turnTo(2)
        place.goOnFromElsewhere()
        assertEquals(2, place.page)
        assertEquals(ReadingPosition(2), place.further)
        assertEquals(ReadingPosition(2), place.restore)
    }

    @Test
    fun comesBackAsItWasOnceAndroidClosedTheApp() {
        val place = place(besideReading = true)
        place.openAt(5, pages)
        place.turnTo(2)
        place.unmarkedHere = true
        val back = place(besideReading = true).restored(place.save())
        back.openAt(5, pages)
        assertEquals(2, back.page)
        assertTrue(back.reading && back.unmarkedHere)
        assertEquals(place.save(), back.save())
        assertFalse(place(besideReading = true).reading)
    }
}
