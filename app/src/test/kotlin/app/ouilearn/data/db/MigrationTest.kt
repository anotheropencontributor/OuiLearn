/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data.db

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Builds a database exactly as every older app version left it (from the exported schemas in
 * app/schemas), puts some progress in it, then opens it with the current code. Room runs the
 * migrations and checks the result against the current schema; the test checks the progress is
 * still there. A schema bump without a migration fails here instead of on someone's phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val schemaDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/schemas/${OuiDatabase::class.java.name}") }
        .first { it.isDirectory }

    private val oldVersions = schemaDir.listFiles()!!
        .mapNotNull { it.nameWithoutExtension.toIntOrNull() }
        .filter { it < OuiDatabase.VERSION }
        .sorted()

    @Test
    fun everyVersionHasASchema() {
        (1..OuiDatabase.VERSION).forEach { v ->
            assertTrue("app/schemas is missing $v.json; build once and commit it", File(schemaDir, "$v.json").exists())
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
            db.close()
        }
    }

    private fun createAt(version: Int, file: File) {
        val schema = JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database")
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
        else -> null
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
}
