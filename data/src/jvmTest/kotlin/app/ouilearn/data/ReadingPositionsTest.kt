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

import app.ouilearn.core.progress.IdTable
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPositionsTest {
    private val file = File(Files.createTempDirectory("positions").toFile(), "reading_positions.json").path

    private var today = 20_000L

    private fun open() = ReadingPositions(FileKeyValueStore(file)) { today }

    @Test
    fun aPositionIsKeptAcrossStarts() {
        open().save("la-parure", ReadingPosition(2, 7))
        assertEquals(ReadingPosition(2, 7), open().of("la-parure"))
        assertEquals(mapOf("la-parure" to ReadingPosition(2, 7)), open().current.value)
    }

    @Test
    fun theStartOfATextOrItsEndLeavesNoPosition() {
        val positions = open()
        positions.save("le-horla", ReadingPosition(1, 0))
        positions.save("le-horla", ReadingPosition(0, 0))
        assertNull(positions.of("le-horla"))
        positions.save("le-horla", ReadingPosition(3, 2))
        positions.forget("le-horla")
        assertNull(open().of("le-horla"))
    }

    @Test
    fun aTextLeftOpenTellsWhetherItWasReadOnElsewhere() {
        val positions = open()
        val left = ReadingPosition(1, 4)
        positions.save("la-parure", left)
        assertFalse(positions.readOnSince("la-parure", left))
        positions.save("la-parure", ReadingPosition(1, 2))
        assertFalse(positions.readOnSince("la-parure", left))
        positions.save("la-parure", ReadingPosition(2, 0))
        assertTrue(positions.readOnSince("la-parure", left))
        positions.forget("la-parure")
        assertTrue(positions.readOnSince("la-parure", left))
        // A look at one of its sentences doesn't move the page being read.
        positions.save("la-parure", ReadingPosition(3, 1), beside = true)
        assertFalse(positions.readOnSince("la-parure", left))
        positions.save("la-parure", ReadingPosition(0, 0), beside = true)
        assertFalse(positions.readOnSince("la-parure", left))
        // Its end does, wherever it was reached.
        positions.forget("la-parure")
        assertTrue(positions.readOnSince("la-parure", left))
    }

    @Test
    fun valuesAreKeptInRange() {
        val positions = open()
        positions.save("candide", ReadingPosition(-4, 3))
        assertEquals(ReadingPosition(0, 3), positions.of("candide"))
        positions.save("with space", ReadingPosition(1, 1))
        assertNull(positions.of("with space"))
    }

    @Test
    fun damagedValuesAreSkipped() {
        assertEquals(ReadingPosition(3, 12), ReadingPositions.parse("3:12"))
        listOf("", "3", "a:b", "-1:2", "1:2:3").forEach { assertNull(it, ReadingPositions.parse(it)) }
        FileKeyValueStore(file).edit { putStringSet(ReadingPositions.KEY, setOf("ok 1:2", "bad x:y", " 1:1", "nospace")) }
        assertEquals(mapOf("ok" to ReadingPosition(1, 2)), open().current.value)
    }

    @Test
    fun renamedTextsKeepTheirPlace() {
        val positions = open()
        positions.save("old", ReadingPosition(4, 1))
        positions.save("other", ReadingPosition(1, 1))
        positions.rename(IdTable(renamed = mapOf("old" to "new")))
        assertEquals(mapOf("new" to ReadingPosition(4, 1), "other" to ReadingPosition(1, 1)), open().current.value)
        // A place already kept under the new ID wins over the old one.
        positions.save("older", ReadingPosition(9, 9))
        positions.rename(IdTable(renamed = mapOf("older" to "new")))
        assertEquals(ReadingPosition(4, 1), positions.of("new"))
    }

    @Test
    fun aTextIsUnfinishedForTwoWeeks() {
        val positions = open()
        positions.save("candide", ReadingPosition(1, 0))
        today += 3
        positions.save("la-parure", ReadingPosition(0, 4))
        assertEquals(listOf("la-parure", "candide"), positions.unfinished(emptySet()))
        assertEquals(listOf("candide"), positions.unfinished(setOf("la-parure")))
        today += 10
        assertEquals(listOf("la-parure", "candide"), open().unfinished(emptySet()))
        today += 1
        assertEquals(listOf("la-parure"), open().unfinished(emptySet()))
        // Its place is still there months later, and opening it there offers it again.
        today += 90
        assertEquals(emptyList<String>(), positions.unfinished(emptySet()))
        assertEquals(ReadingPosition(1, 0), positions.of("candide"))
        positions.save("candide", ReadingPosition(1, 0))
        assertEquals(listOf("candide"), open().unfinished(emptySet()))
        positions.forget("candide")
        assertEquals(emptyList<String>(), open().unfinished(emptySet()))
    }

    @Test
    fun ofTheTextsReadTodayTheLastOneComesFirst() {
        val positions = open()
        positions.save("candide", ReadingPosition(1, 0))
        positions.save("la-parure", ReadingPosition(0, 4))
        assertEquals(listOf("la-parure", "candide"), positions.unfinished(emptySet()))
        positions.save("candide", ReadingPosition(1, 0))
        assertEquals(listOf("candide", "la-parure"), positions.unfinished(emptySet()))
    }

    /** 1.2.0 saved no days, and it keeps the positions without them when someone goes back to it. */
    @Test
    fun aPlaceWithoutADayGetsTheOneItIsFirstSeenOn() {
        FileKeyValueStore(file).edit { putStringSet(ReadingPositions.KEY, setOf("candide 3:2")) }
        assertEquals(listOf("candide"), open().unfinished(emptySet()))
        today += 13
        assertEquals(listOf("candide"), open().unfinished(emptySet()))
        today += 1
        assertEquals(emptyList<String>(), open().unfinished(emptySet()))
        assertEquals(setOf("candide 3:2"), FileKeyValueStore(file).stringSet(ReadingPositions.KEY))
    }

    @Test
    fun aDayFromAClockThatWasAheadOrADamagedOneCountsAsToday() {
        FileKeyValueStore(file).edit {
            putStringSet(ReadingPositions.KEY, setOf("ahead 1:0", "damaged 1:0"))
            putStringSet(ReadingPositions.KEY_DAYS, setOf("ahead 99999", "damaged x", "gone 20000"))
        }
        assertEquals(listOf("ahead", "damaged"), open().unfinished(emptySet()))
        today += 14
        assertEquals(emptyList<String>(), open().unfinished(emptySet()))
    }

    /** A device whose battery ran flat can start in 1970, before it is told the time. */
    @Test
    fun aStartWithoutTheDateLeavesTheDaysAlone() {
        open().save("candide", ReadingPosition(1, 0))
        today = 0
        assertEquals(listOf("candide"), open().unfinished(emptySet()))
        today = 20_013
        assertEquals(listOf("candide"), open().unfinished(emptySet()))
        today += 1
        assertEquals(emptyList<String>(), open().unfinished(emptySet()))
    }

    @Test
    fun renamedTextsKeepTheirDay() {
        val positions = open()
        positions.save("old", ReadingPosition(4, 1))
        today += 10
        positions.rename(IdTable(renamed = mapOf("old" to "new")))
        assertEquals(listOf("new"), open().unfinished(emptySet()))
        today += 4
        assertEquals(emptyList<String>(), open().unfinished(emptySet()))
    }
}
