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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A save that fails is not lost: later saves still run, the failure shows, and it is tried again. */
class ProgressWriterTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writer = ProgressWriter(scope)

    /** What each store last saved, standing in for the database. */
    private val disk = mutableMapOf<String, Int>()
    private var diskFull = false

    private fun save(store: String, value: () -> Int) = writer.write(store) {
        if (diskFull && store == "lessons") error("disk full")
        disk[store] = value()
    }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun aFailedSaveDoesNotStopTheOthers() = runBlocking {
        diskFull = true
        save("lessons") { 1 }
        save("gender") { 2 }
        writer.retry()
        assertEquals(mapOf("gender" to 2), disk)
        assertTrue(writer.unsaved.value)
    }

    /** Out of memory, say. On the desktop the app stays open after one. */
    @Test
    fun anErrorInOneStoreDoesNotStopTheOthers() = runBlocking {
        var failing = true
        writer.write("lessons") { if (failing) throw OutOfMemoryError("test") else disk["lessons"] = 1 }
        save("gender") { 2 }
        assertFalse(withTimeout(30_000) { writer.retry() })
        failing = false
        assertTrue(withTimeout(30_000) { writer.retry() })
        assertEquals(mapOf("gender" to 2, "lessons" to 1), disk)
    }

    @Test
    fun aFailedSaveIsTriedAgainAfterTheNextSave() = runBlocking {
        var lessons = 1
        diskFull = true
        save("lessons") { lessons }
        writer.retry()
        assertTrue(writer.unsaved.value)

        // The store doesn't change again, but another one does: the lessons are saved with it.
        diskFull = false
        lessons = 2
        save("gender") { 5 }
        writer.retry()
        assertEquals(mapOf("gender" to 5, "lessons" to 2), disk)
        assertFalse(writer.unsaved.value)
    }

    @Test
    fun retryTriesFailedSavesAgain() = runBlocking {
        diskFull = true
        save("lessons") { 3 }
        writer.retry()
        diskFull = false
        writer.retry()
        assertEquals(mapOf("lessons" to 3), disk)
        assertFalse(writer.unsaved.value)
    }

    @Test
    fun aNewerSaveOfTheSameStoreReplacesTheFailedOne() = runBlocking {
        diskFull = true
        save("lessons") { 1 }
        save("lessons") { 2 }
        writer.retry()
        diskFull = false
        save("gender") { 0 }
        writer.retry()
        assertEquals(2, disk["lessons"])
    }

    @Test
    fun anExclusiveChangeRunsAfterFailedSavesAreTriedAgain() = runBlocking {
        diskFull = true
        save("lessons") { 1 }
        writer.retry()
        diskFull = false
        // A restore writes the tables itself; the retried save must not land after it.
        val seen = writer.exclusive { disk["lessons"] }
        assertEquals(1, seen)
    }
}
