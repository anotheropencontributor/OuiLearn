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

import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReadingDoneEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A database left by an earlier version opens on the desktop and iOS driver with its progress, and
 * gains the tables made since. The app module's MigrationTest does the same on Android for every
 * version.
 */
class DatabaseUpgradeTest {
    private val schemas = listOf(File("schemas"), File("data/schemas"))
        .map { File(it, "app.ouilearn.data.db.OuiDatabase") }.first { it.isDirectory }

    @Test
    fun version4KeepsItsProgress() = runBlocking {
        val file = databaseAt(4) {
            execSQL("INSERT INTO routine_days (day) VALUES (20500)")
            execSQL("INSERT INTO activity_counts (name, value) VALUES ('gender_right', 12)")
            execSQL(
                "INSERT INTO reviews (entryId, direction, reviewedAt, rating, stateBefore, intervalMinutes, durationMs) " +
                    "VALUES ('chat', 'Recognition', 1000, 3, 'Review', 1440, 1000)",
            )
        }

        val db = fileDatabase(file)
        try {
            assertEquals(listOf(20500L), db.progress().routineDays())
            assertEquals(12L, db.progress().activityCounts().single { it.name == "gender_right" }.value)
            assertEquals(1, db.reviews().all().size)
            assertTrue(db.progress().goalDays().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun version5KeepsItsProgressAndLosesTheSearchIndex() = runBlocking {
        val file = databaseAt(5) {
            execSQL(
                "INSERT INTO entries (id, deck, type, level, term, gloss, gender, region, rank, searchText, json, custom, updatedAt) " +
                    "VALUES ('chat', 'frequency', 'Word', 'A1', 'chat', 'cat', 'Masculine', 'All', 900, 'chat | cat', '{}', 0, 1)",
            )
            execSQL(
                "INSERT INTO cards (entryId, direction, state, step, stability, difficulty, due, lastReview, reps, lapses, flag, introducedAt, priority) " +
                    "VALUES ('chat', 'Recognition', 'Review', 0, 42.0, 5.0, 2000, 1000, 3, 0, 'Mastered', 500, 0)",
            )
            execSQL(
                "INSERT INTO reviews (entryId, direction, reviewedAt, rating, stateBefore, intervalMinutes, durationMs) " +
                    "VALUES ('chat', 'Recognition', 1000, 3, 'Review', 1440, 1000)",
            )
            execSQL("INSERT INTO goal_days (day) VALUES (20500)")
        }

        val db = fileDatabase(file)
        try {
            val card = db.cards().forEntry("chat").single()
            assertEquals(42.0, card.stability, 0.0)
            assertEquals(Flag.Mastered, card.flag)
            assertEquals(1, db.reviews().all().size)
            assertEquals(listOf(20500L), db.progress().goalDays())
            assertEquals("chat | cat", db.entries().observeRows().first().single().searchText)
        } finally {
            db.close()
        }
        BundledSQLiteDriver().open(file.absolutePath).apply {
            val left = prepare("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'index_entries_searchText'").use { it.step(); it.getLong(0) }
            assertEquals(0L, left)
            close()
        }
        Unit
    }

    /** The first start after the update to 2.0.0, with everything the learner has in the tables of 1.2.0. */
    @Test
    fun version6KeepsItsNotesAndGainsEmptyTables() = runBlocking {
        val file = databaseAt(6) {
            execSQL("INSERT INTO notes (entryId, text, updatedAt) VALUES ('chat', '« chat » : pas de t', 1700), ('user-1', 'familier', 1800)")
            execSQL("INSERT INTO goal_days (day) VALUES (20500)")
            execSQL("INSERT INTO readings_done (readingId) VALUES ('la-parure')")
            execSQL("INSERT INTO lesson_records (lessonId, correct, total, runs, lastRun) VALUES ('a1-cafe', 8, 9, 2, 1701)")
        }
        val db = fileDatabase(file)
        try {
            assertEquals(listOf(NoteEntity("chat", "« chat » : pas de t", 1700), NoteEntity("user-1", "familier", 1800)), db.notes().all())
            assertEquals(listOf(20500L), db.progress().goalDays())
            assertEquals(emptyList<Long>(), db.progress().restDays())
            assertEquals("no date is better than a wrong one", listOf(ReadingDoneEntity("la-parure", null)), db.progress().readingsDone())
            assertEquals(listOf(LessonRecordEntity("a1-cafe", 8, 9, 2, 1701, null)), db.progress().lessonRecords())
            assertEquals(emptyList<FreeNoteEntity>(), db.freeNotes().all())
            assertTrue(db.freeNotes().versions().isEmpty() && db.freeNotes().deleted().isEmpty())
            assertTrue(db.freeNotes().links().isEmpty() && db.freeNotes().words().isEmpty())
        } finally {
            db.close()
        }
    }

    /** The update needs a little room. Without it the app can't open its database, which must stay as it was. */
    @Test
    fun anUpdateOnAFullDiskLosesNothingAndIsTriedAgain() = runBlocking {
        val file = databaseAt(6) { execSQL("INSERT INTO notes (entryId, text, updatedAt) VALUES ('chat', 'à revoir', 1700)") }
        // SQLite refuses to make the file any longer, with the error it gives on a full disk.
        val full = object : SQLiteDriver by BundledSQLiteDriver() {
            override fun open(fileName: String) = BundledSQLiteDriver().open(fileName).also { it.execSQL("PRAGMA max_page_count = 1") }
        }
        val stuck = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(file.path)).setDriver(full).setQueryCoroutineContext(Dispatchers.IO).build()
        val failure = runCatching { stuck.notes().all() }.exceptionOrNull()
        stuck.close()
        assertTrue("$failure", failure != null && ProgressWriter.isStorageFailure(failure))

        val db = fileDatabase(file)
        try {
            assertEquals("à revoir", db.notes().all().single().text)
            assertTrue(db.freeNotes().all().isEmpty())
        } finally {
            db.close()
        }
    }

    /** A database as [version] of the schema left it, with what [fill] puts in. */
    private fun databaseAt(version: Int, fill: SQLiteConnection.() -> Unit): File {
        val file = File(tempDir(), OuiDatabase.NAME)
        val schema = Json.parseToJsonElement(File(schemas, "$version.json").readText()).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(file.absolutePath).apply {
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.string("tableName")
                execSQL(entity.string("createSql").replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { execSQL(it.jsonObject.string("createSql").replace("\${TABLE_NAME}", table)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { execSQL(it.jsonPrimitive.content) }
            fill()
            execSQL("PRAGMA user_version = $version")
            close()
        }
        return file
    }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
}
