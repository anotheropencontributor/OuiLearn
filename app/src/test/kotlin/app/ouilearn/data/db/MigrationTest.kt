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

package app.ouilearn.data.db

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import app.ouilearn.data.Opening
import app.ouilearn.data.databaseFile
import app.ouilearn.data.openData
import app.ouilearn.data.openDatabase
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Builds a database exactly as every older app version left it (from the exported schemas in
 * data/schemas), puts some progress in it, then opens it with the current code. Room runs the
 * migrations and checks the result against the current schema; the test checks the progress is
 * still there. A schema bump without a migration fails here instead of on someone's phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val schemaDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "data/schemas/${OuiDatabase::class.java.name}") }
        .first { it.isDirectory }

    private val oldVersions = schemaDir.listFiles()!!
        .mapNotNull { it.nameWithoutExtension.toIntOrNull() }
        .filter { it < OuiDatabase.VERSION }
        .sorted()

    @Test
    fun everyVersionHasASchema() {
        (1..OuiDatabase.VERSION).forEach { v ->
            assertTrue("data/schemas is missing $v.json; build once and commit it", File(schemaDir, "$v.json").exists())
        }
    }

    @Test
    fun progressSurvivesEveryMigration() {
        assertTrue(oldVersions.isNotEmpty())
        oldVersions.forEach { version ->
            val app = RuntimeEnvironment.getApplication()
            val name = "migration-$version.db"
            app.deleteDatabase(name)
            createAt(version, app.getDatabasePath(name).apply { parentFile?.mkdirs() })

            val db = Room.databaseBuilder(app, OuiDatabase::class.java, name)
                .addMigrations(*OuiDatabase.MIGRATIONS)
                .allowMainThreadQueries()
                .build()
            db.openHelper.readableDatabase.query("SELECT state, stability, flag FROM cards WHERE entryId = 'progress'").use { c ->
                assertTrue("card lost when migrating from $version", c.moveToFirst())
                assertEquals("Review", c.getString(0))
                assertEquals(42.0, c.getDouble(1), 0.0)
                assertEquals("Mastered", c.getString(2))
            }
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM reviews").use { c ->
                c.moveToFirst()
                assertEquals("reviews lost when migrating from $version", 1, c.getInt(0))
            }
            val tables = tablesAt(version)
            for ((table, row) in SMALL_TABLES) {
                val columns = row.keys.toList()
                db.openHelper.readableDatabase.query("SELECT ${columns.joinToString()} FROM $table").use { c ->
                    val rows = buildList { while (c.moveToNext()) add(columns.indices.map { c.getString(it) }) }
                    val expected = if (table in tables) listOf(row.values.map { it.toString() }) else emptyList()
                    assertEquals("$table when migrating from $version", expected, rows)
                }
            }
            db.close()
        }
    }

    /**
     * Before an update Android's own SQLite reads the whole file: a damaged one stays as it is, and in a
     * sound one an index that doesn't fit its table is made again.
     */
    @Test
    @Config(sdk = [26, 36])
    fun theDatabaseIsCheckedBeforeAnUpdate() {
        val app = RuntimeEnvironment.getApplication()
        val databaseFile = databaseFile(app)
        val file = app.getDatabasePath(OuiDatabase.NAME).apply { parentFile?.mkdirs() }
        createAt(oldVersions.last(), file)
        fun <R> onFile(use: (SQLiteDatabase) -> R): R = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use(use)
        fun made(name: String) = onFile { db -> db.rawQuery("SELECT sql, rootpage FROM sqlite_master WHERE name = '$name'", null).use { it.moveToFirst(); it.getString(0) to it.getLong(1) } }
        fun version() = onFile { it.version }
        // As the app keeps it.
        onFile { db -> db.rawQuery("PRAGMA journal_mode = WAL", null).use { it.moveToFirst() } }
        fun open(): Opening<Int> = openData(databaseFile, { 0 }) {
            val db = openDatabase(app, databaseFile)
            try {
                runBlocking { db.reviews().all().size }
            } finally {
                db.close()
            }
        }

        val sound = file.readBytes()
        val page = made("reviews").second.toInt()
        file.writeBytes(sound.copyOf().also { it.fill(0x2A, (page - 1) * 4096, page * 4096) })
        val damaged = file.readBytes()
        repeat(2) { assertEquals(Opening.Damaged, open()) }
        assertArrayEquals(damaged, file.readBytes())
        assertTrue(databaseFile.suspected)

        file.writeBytes(sound)
        val index = "index_reviews_entryId"
        val (sql, root) = made(index)
        onFile {
            it.execSQL("PRAGMA writable_schema = ON")
            it.execSQL("DELETE FROM sqlite_master WHERE name = '$index'")
        }
        onFile { it.execSQL("UPDATE reviews SET entryId = 'moved'") }
        onFile {
            it.execSQL("PRAGMA writable_schema = ON")
            it.execSQL("INSERT INTO sqlite_master(type, name, tbl_name, rootpage, sql) VALUES ('index', '$index', 'reviews', $root, '$sql')")
        }
        assertEquals(oldVersions.last(), version())
        assertEquals(1, (open() as Opening.Opened).data)
        assertFalse(databaseFile.suspected)
        assertEquals(OuiDatabase.VERSION, version())
        assertEquals("ok", onFile { db -> db.rawQuery("PRAGMA integrity_check(1)", null).use { it.moveToFirst(); it.getString(0) } })
    }

    private fun schemaAt(version: Int) = JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database")

    private fun tablesAt(version: Int): Set<String> =
        schemaAt(version).getJSONArray("entities").let { all -> (0 until all.length()).map { all.getJSONObject(it).getString("tableName") } }.toSet()

    private fun createAt(version: Int, file: File) {
        val schema = schemaAt(version)
        val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices")
            if (indices != null) for (j in 0 until indices.length()) {
                sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            sample(table)?.let { values -> insert(sqlite, table, entity, values) }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
        sqlite.version = version
        sqlite.close()
    }

    private fun sample(table: String): Map<String, Any>? = when (table) {
        "entries" -> mapOf("id" to "progress", "deck" to "core", "type" to "Word", "level" to "B2", "region" to "All")
        "cards" -> mapOf("entryId" to "progress", "direction" to "Recognition", "state" to "Review", "stability" to 42.0, "flag" to "Mastered")
        "reviews" -> mapOf("entryId" to "progress", "direction" to "Recognition", "stateBefore" to "Learning", "rating" to 3)
        else -> SMALL_TABLES[table]
    }

    /** Inserts a row, filling every NOT NULL column the sample doesn't name with a neutral value. */
    private fun insert(sqlite: SQLiteDatabase, table: String, entity: JSONObject, sample: Map<String, Any>) {
        val fields = entity.getJSONArray("fields")
        val autoKey = entity.getJSONObject("primaryKey").optBoolean("autoGenerate")
        val values = android.content.ContentValues()
        for (i in 0 until fields.length()) {
            val field = fields.getJSONObject(i)
            val column = field.getString("columnName")
            when (val v = sample[column]) {
                is String -> values.put(column, v)
                is Double -> values.put(column, v)
                is Int -> values.put(column, v)
                null -> if (field.optBoolean("notNull") && !(autoKey && column == "id")) {
                    when (field.getString("affinity")) {
                        "TEXT" -> values.put(column, "")
                        "REAL" -> values.put(column, 0.0)
                        else -> values.put(column, 0)
                    }
                }
            }
        }
        sqlite.insertOrThrow(table, null, values)
    }

    private companion object {
        /** One row for each of the other tables that hold what the learner did. Every one keeps its row. */
        val SMALL_TABLES: Map<String, Map<String, Any>> = mapOf(
            "notes" to mapOf("entryId" to "progress", "text" to "« déjà » : à revoir", "updatedAt" to 1_700),
            "lesson_records" to mapOf("lessonId" to "a1-cafe", "correct" to 8, "total" to 9, "runs" to 2, "lastRun" to 1_701),
            "lesson_marks" to mapOf("lessonId" to "a1-bonjour", "done" to 1),
            "gender_missed" to mapOf("entryId" to "progress", "seq" to 4),
            "readings_done" to mapOf("readingId" to "la-parure"),
            "routine_days" to mapOf("day" to 20_500),
            "goal_days" to mapOf("day" to 20_501),
            "activity_counts" to mapOf("name" to "gender_right", "value" to 12),
        )
    }
}
