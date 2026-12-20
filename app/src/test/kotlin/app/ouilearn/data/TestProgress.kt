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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** A database that lives only for one test. */
fun memoryDatabase(context: Context): OuiDatabase =
    Room.inMemoryDatabaseBuilder(context, OuiDatabase::class.java).allowMainThreadQueries().build()

/** The progress stores on [db], saving in the background as the app does. */
fun testProgress(db: OuiDatabase, today: () -> Long = { java.time.LocalDate.now().toEpochDay() }) =
    Progress(db, CoroutineScope(SupervisorJob() + Dispatchers.IO), today)
