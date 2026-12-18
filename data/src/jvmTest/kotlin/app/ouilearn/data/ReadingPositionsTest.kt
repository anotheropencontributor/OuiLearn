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
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPositionsTest {
    private val file = File(Files.createTempDirectory("positions").toFile(), "reading_positions.json").path

    private fun open() = ReadingPositions(FileKeyValueStore(file))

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
}
