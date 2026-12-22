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
import androidx.room.Room
import app.ouilearn.data.db.OuiDatabase

/**
 * Opens the progress database in the app's own files, in the same `ouilearn.db` file as every
 * earlier version, through Android's own SQLite. A database that a cloud restore brought back
 * packed is put in place first.
 */
fun openDatabase(context: Context): OuiDatabase {
    PackedDatabase(context).beforeOpening()
    return OuiDatabase.configure(Room.databaseBuilder(context, OuiDatabase::class.java, OuiDatabase.NAME)).build()
}
