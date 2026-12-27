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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.OwnDriver
import java.io.File
import java.nio.file.Files
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A database that lives only for one test, on the same SQLite the desktop build would use. */
fun memoryDatabase(): OuiDatabase =
    OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Watched)
        .build()

/** A database in [file], opened as the desktop does. */
fun fileDatabase(file: File): OuiDatabase =
    OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(file.absolutePath))
        .setDriver(OwnDriver(BundledSQLiteDriver()))
        .setQueryCoroutineContext(Watched)
        .build()

/** The progress stores on [db], saving in the background as the app does. */
fun testProgress(db: OuiDatabase, today: () -> Long = { todayEpochDay() }) =
    Progress(db, CoroutineScope(SupervisorJob() + Watched), today)

/**
 * An hour of the day that is twelve hours away. A test that goes by the real clock starts its study
 * day then, so that the day doesn't change while it runs and the first hours of it are over.
 */
fun farHour(): Int = (LocalTime.now().hour + 12) % 24

/** Waits for a later time by the clock, so that of two things saved one is the newer. */
suspend fun aLaterTime() {
    val before = nowMillis()
    while (nowMillis() <= before) delay(1)
}

/**
 * Ends the app as quitting does, and waits until nothing of it reads the database. Room closes a database
 * that is still being read, and SQLite then crashes and takes every other test with it.
 */
suspend fun AppData.quit() {
    finish()
    scope.coroutineContext.job.cancelAndJoin()
}

/** A folder that is deleted when the JVM exits. */
fun tempDir(): File = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }

/** A settings store in its own file, so each test starts from the defaults. */
fun testSettingsStore(): DataStore<Preferences> {
    val file = File(tempDir(), "settings.preferences_pb")
    return PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Watched), produceFile = { file })
}

/** Reads the app's bundled assets straight from the source tree, as the APK would hold them. */
class SourceAssets(private val root: File = assetsFolder()) : AssetLoader {
    override fun read(path: String): String = File(root, path).readText()

    companion object {
        /** Gradle runs tests from the module folder; the assets live in the app module. */
        fun assetsFolder(): File {
            val here = File("").absoluteFile
            return listOf(File(here, "../app/src/main/assets"), File(here, "app/src/main/assets"))
                .first { it.isDirectory }.canonicalFile
        }
    }
}

/** Backups and exports as plain files, the way a desktop build would pick them. */
object PlainFiles : DocumentFiles<File> {
    override fun readStart(file: File, limit: Int): ByteArray = file.inputStream().use { it.readNBytes(limit) }

    override fun write(file: File, bytes: ByteArray) = file.writeBytes(bytes)
}

/** The same by path, as the desktop names them. */
object PathFiles : DocumentFiles<String> {
    override fun readStart(file: String, limit: Int): ByteArray = PlainFiles.readStart(File(file), limit)

    override fun write(file: String, bytes: ByteArray) = PlainFiles.write(File(file), bytes)
}

/** A database as [version] of the schema left it, with what [fill] puts in. */
fun databaseAt(version: Int, fill: SQLiteConnection.() -> Unit): File {
    val file = File(tempDir(), OuiDatabase.NAME)
    val schema = Json.parseToJsonElement(File(schemas(), "$version.json").readText()).jsonObject.getValue("database").jsonObject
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

private fun schemas(): File = listOf(File("schemas"), File("data/schemas")).map { File(it, "app.ouilearn.data.db.OuiDatabase") }.first { it.isDirectory }
