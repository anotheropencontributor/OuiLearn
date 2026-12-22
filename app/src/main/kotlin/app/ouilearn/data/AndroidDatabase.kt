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
import app.ouilearn.data.db.OuiDatabase
import kotlin.coroutines.cancellation.CancellationException

/**
 * Opens the progress database in the app's own files, in the same `ouilearn.db` file as every
 * earlier version, through Android's own SQLite. A database that a cloud restore brought back
 * packed is put in place first.
 */
fun openDatabase(context: Context): OuiDatabase {
    PackedDatabase(context).beforeOpening()
    return open(context, OuiDatabase.NAME)
}

private fun open(context: Context, name: String): OuiDatabase =
    OuiDatabase.configure(Room.databaseBuilder(context, OuiDatabase::class.java, name)).build()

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
