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

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileKeyValueStoreTest {
    private val file = File(Files.createTempDirectory("ouilearn").toFile(), "store.json")

    @Test
    fun keepsEachKindOfValueAcrossRuns() {
        FileKeyValueStore(file.path).edit {
            putString("name", "chêne")
            putBoolean("on", true)
            putStringSet("ids", linkedSetOf("b", "a"))
        }
        val again = FileKeyValueStore(file.path)
        assertEquals("chêne", again.string("name"))
        assertTrue(again.boolean("on", false))
        assertEquals(setOf("a", "b"), again.stringSet("ids"))
    }

    @Test
    fun aValueOfAnotherKindReadsAsMissing() {
        val store = FileKeyValueStore(file.path)
        store.edit {
            putString("text", "true")
            putBoolean("flag", true)
        }
        assertFalse(store.boolean("text", false))
        assertNull(store.string("flag"))
        assertNull(store.stringSet("text"))
    }

    @Test
    fun removesAndClears() {
        val store = FileKeyValueStore(file.path)
        store.edit {
            putString("a", "1")
            putString("b", "2")
            putString("c", null)
        }
        store.edit { remove("a") }
        assertNull(store.string("a"))
        assertEquals("2", store.string("b"))
        store.edit { clear() }
        assertNull(FileKeyValueStore(file.path).string("b"))
    }

    @Test
    fun aDamagedFileStartsEmptyAndIsReplaced() {
        file.writeText("{not json")
        val store = FileKeyValueStore(file.path)
        assertNull(store.string("a"))
        store.edit { putString("a", "1") }
        assertEquals("1", FileKeyValueStore(file.path).string("a"))
        assertFalse(File(file.parentFile, file.name + ".tmp").exists())
    }

    @Test
    fun aWriteThatFailsKeepsTheChangeForTheNextOne() {
        // A folder where the file should be: nothing can be written over it.
        file.mkdirs()
        val store = FileKeyValueStore(file.path)
        store.edit { putString("a", "1") }
        assertEquals("1", store.string("a"))

        file.deleteRecursively()
        store.edit { putString("b", "2") }
        val again = FileKeyValueStore(file.path)
        assertEquals("1", again.string("a"))
        assertEquals("2", again.string("b"))
    }

    /** iOS locks the app's files until the device is unlocked once, and another program can hold a file on a computer. */
    @Test
    fun aFileThatCantBeReadYetIsNeverWrittenOver() {
        FileKeyValueStore(file.path).edit {
            putString("best", "12")
            putString("last", "Monday")
        }
        var locked = true
        val store = FileKeyValueStore(file.path) { path -> if (locked) error("locked") else File(path).readText() }
        assertNull(store.string("best"))
        store.edit { putString("last", "Tuesday") }
        assertEquals("Tuesday", store.string("last"))
        assertEquals("Monday", FileKeyValueStore(file.path).string("last"))

        locked = false
        assertEquals("12", store.string("best"))
        store.edit { putString("new", "yes") }
        val again = FileKeyValueStore(file.path)
        assertEquals(listOf("12", "Tuesday", "yes"), listOf("best", "last", "new").map(again::string))
    }
}
