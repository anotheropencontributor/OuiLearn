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

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.ouilearn.data.db.OuiDatabase
import kotlin.coroutines.cancellation.CancellationException

/**
 * Opens the progress database in the app's own files, in the same `ouilearn.db` file as every
 * earlier version, through Android's own SQLite. A database that a cloud restore brought back
 * packed is put in place first.
 */
fun openDatabase(context: Context, file: DatabaseFile): OuiDatabase {
    PackedDatabase(context).beforeOpening()
    return open(context, OuiDatabase.NAME, file::suspect, file::checkBeforeUpdate)
}

/** The database as a file. One set aside goes where Android's backups leave it out: it would take the room of the new one. */
fun databaseFile(context: Context) =
    DatabaseFile(context.getDatabasePath(OuiDatabase.NAME).path, context.noBackupFilesDir.path)

/** A new database at [path], opened like the app's own, for what a damaged one still holds. */
fun openDatabaseAt(context: Context, path: String): OuiDatabase = open(context, path)

private fun open(
    context: Context,
    name: String,
    onDamage: () -> Unit = {},
    beforeUpdate: (ask: (sql: String) -> String) -> Unit = {},
): OuiDatabase =
    OuiDatabase.configure(Room.databaseBuilder(context, OuiDatabase::class.java, name))
        .openHelperFactory(KeepingDamaged(onDamage, beforeUpdate))
        .build()

/**
 * Android's own SQLite, except that it leaves a damaged database where it is. By itself it deletes the
 * file, with everything the learner did, and starts an empty one without a word. Here [onDamage] is
 * told, and the error goes to whoever was reading. [beforeUpdate] runs before a database of an older
 * version is changed, with a way to run a statement and read the first value of its result.
 */
private class KeepingDamaged(
    private val onDamage: () -> Unit,
    private val beforeUpdate: (ask: (sql: String) -> String) -> Unit,
) : SupportSQLiteOpenHelper.Factory {
    private val framework = FrameworkSQLiteOpenHelperFactory()

    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper = framework.create(
        SupportSQLiteOpenHelper.Configuration(
            configuration.context,
            configuration.name,
            Callback(configuration.callback),
            configuration.useNoBackupDirectory,
            configuration.allowDataLossOnRecovery,
        ),
    )

    private inner class Callback(private val room: SupportSQLiteOpenHelper.Callback) : SupportSQLiteOpenHelper.Callback(room.version) {
        override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
        override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
            beforeUpdate { sql -> db.query(sql).use { if (it.moveToFirst()) it.getString(0) else "" } }
            room.onUpgrade(db, oldVersion, newVersion)
        }

        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onDowngrade(db, oldVersion, newVersion)
        override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)
        override fun onCorruption(db: SupportSQLiteDatabase) = onDamage()
    }
}

/**
 * Adds what the learner studied before a late restore could be unpacked to the restored [database].
 * Run before progress is first read. If it fails, the next start tries again.
 */
suspend fun addEarlierProgress(context: Context, database: OuiDatabase, settings: SettingsRepository) {
    if (!context.getDatabasePath(PackedDatabase.EARLIER).exists()) return
    try {
        val earlier = open(context, PackedDatabase.EARLIER)
        try {
            database.addProgressFrom(earlier)
        } finally {
            earlier.close()
        }
        // The versions noted are those of the decks in the earlier database. The restored one can hold older ones.
        settings.record { it.copy(deckVersions = emptyMap()) }
        context.deleteDatabase(PackedDatabase.EARLIER)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Log.e("OuiLearn", "Could not add the progress made before the restore", e)
    }
}
