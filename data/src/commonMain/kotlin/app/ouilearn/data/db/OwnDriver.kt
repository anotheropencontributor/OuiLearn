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

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import app.ouilearn.data.isDamaged

/** The database was last opened by a version of the app newer than this one, which gave it the [version] number. */
class NewerDatabaseException(version: Int) : Exception("The database has version $version, and this app knows ${OuiDatabase.VERSION}")

/**
 * The bundled SQLite's [driver] as the desktop and iOS use it. [onDamage] runs whenever SQLite answers
 * that the database is damaged, whoever asked.
 *
 * Every connection gets [OuiDatabase.WAL_LIMIT_BYTES]. The limit belongs to each connection, and the
 * writer is the one that shrinks the log; Room's open callback only sees the first connection it opens,
 * which is a reader when the app's first query is a read.
 */
class OwnDriver(private val driver: SQLiteDriver, private val onDamage: () -> Unit = {}) : SQLiteDriver by driver {
    override fun open(fileName: String): SQLiteConnection = watched {
        val connection = driver.open(fileName)
        try {
            // Room sets the same, but only after the look below, which would then fail at once while another
            // program, such as one that makes backups, holds the file for a moment.
            connection.execSQL("PRAGMA busy_timeout = $BUSY_MILLIS")
            connection.execSQL("PRAGMA journal_size_limit = ${OuiDatabase.WAL_LIMIT_BYTES}")
            // The first look into the file. Room doesn't close a connection that fails at it, and Windows
            // won't move a file that is open.
            connection.execSQL("SELECT count(*) FROM sqlite_master")
            val version = connection.prepare("PRAGMA user_version").use { if (it.step()) it.getInt(0) else 0 }
            if (version > OuiDatabase.VERSION) throw NewerDatabaseException(version)
        } catch (e: Exception) {
            connection.close()
            throw e
        }
        Connection(connection)
    }

    private inline fun <R> watched(block: () -> R): R = try {
        block()
    } catch (e: Exception) {
        if (isDamaged(e)) onDamage()
        throw e
    }

    private inner class Connection(private val connection: SQLiteConnection) : SQLiteConnection by connection {
        override fun prepare(sql: String): SQLiteStatement = watched { Statement(connection.prepare(sql)) }
    }

    private inner class Statement(private val statement: SQLiteStatement) : SQLiteStatement by statement {
        override fun step(): Boolean = watched { statement.step() }
    }

    private companion object {
        const val BUSY_MILLIS = 3_000
    }
}
