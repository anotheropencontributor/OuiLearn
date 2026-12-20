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
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GenderHistoryTest {
    private lateinit var db: OuiDatabase
    private lateinit var progress: Progress
    private val gender get() = progress.gender

    @Before
    fun setUp() {
        db = memoryDatabase()
        progress = testProgress(db)
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private fun reopen() = runBlocking {
        progress.flush()
        testProgress(db).also { it.load() }.gender
    }

    @Test
    fun aMissedWordStaysUntilAnsweredRight() {
        gender.record("chat", correct = false)
        gender.record("chien", correct = false)
        gender.record("chat", correct = true)
        assertEquals(setOf("chien"), gender.missed())
        assertEquals(setOf("chien"), reopen().missed())
    }

    @Test
    fun theOldestGoFirstPastTheLimit() {
        repeat(GenderHistory.MAX + 5) { gender.record("w$it", correct = false) }
        // Missing one of the oldest again makes it the newest.
        gender.record("w5", correct = false)
        gender.record("extra", correct = false)
        val missed = reopen().missed()
        assertEquals(GenderHistory.MAX, missed.size)
        assertEquals(false, "w6" in missed)
        assertEquals(true, "w5" in missed)
        assertEquals(true, "extra" in missed)
    }

    @Test
    fun aRestoreAndARenameReplaceTheList() = runBlocking {
        gender.record("mine", correct = false)
        progress.replacing { gender.replace(listOf("a", "", "old")) }
        assertEquals(setOf("a", "old"), gender.missed())
        progress.replacing { gender.rename(IdTable(renamed = mapOf("old" to "new"))) }
        assertEquals(setOf("a", "new"), reopen().missed())
    }
}
