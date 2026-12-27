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
import app.ouilearn.data.locked

/** The database was last opened by a version of the app newer than this one, which gave it the [version] number. */
class NewerDatabaseException(version: Int) : Exception("The database has version $version, and this app knows ${OuiDatabase.VERSION}")

/**
 * The bundled SQLite's [driver] as the desktop and iOS use it. [onDamage] runs whenever SQLite answers
 * that the database is damaged, whoever asked, and [beforeUpdate] before a database of an older version is
 * changed. It gets a way to run a statement and read the first value of its result.
 *
 * Every connection gets [OuiDatabase.WAL_LIMIT_BYTES]. The limit belongs to each connection, and the
 * writer is the one that shrinks the log; Room's open callback only sees the first connection it opens,
 * which is a reader when the app's first query is a read.
 */
class OwnDriver(
    private val driver: SQLiteDriver,
    private val onDamage: () -> Unit = {},
    private val beforeUpdate: (ask: (sql: String) -> String) -> Unit = {},
) : SQLiteDriver by driver {
    /** The connections that are open. Room opens and closes them on several threads. */
    private val connections = mutableSetOf<Connection>()

    override fun open(fileName: String): SQLiteConnection = watched {
        val connection = driver.open(fileName)
        try {
            // Room sets the same, but only after the look below, which would then fail at once while another
            // program, such as one that makes backups, holds the file for a moment.
            connection.execSQL("PRAGMA busy_timeout = $BUSY_MILLIS")
            connection.execSQL("PRAGMA journal_size_limit = ${OuiDatabase.WAL_LIMIT_BYTES}")
            // The first look into the file. Room doesn't close a connection that fails at it ([closeLeft]).
            connection.execSQL("SELECT count(*) FROM sqlite_master")
            val version = connection.prepare("PRAGMA user_version").use { if (it.step()) it.getInt(0) else 0 }
            if (version > OuiDatabase.VERSION) throw NewerDatabaseException(version)
            // Room updates the database on its first connection, before anyone else can look at it.
            if (version in 1 until OuiDatabase.VERSION) beforeUpdate { sql -> connection.prepare(sql).use { if (it.step() && it.getColumnCount() > 0) it.getText(0) else "" } }
        } catch (e: Exception) {
            connection.close()
            throw e
        }
        Connection(connection).also { locked(connections) { connections += it } }
    }

    /**
     * Closes what is still open once the database is closed, or couldn't be opened. When Room fails at
     * setting up its first connection, on a damaged page or in an update, it forgets that connection without
     * closing it, and Windows won't move a file that is open.
     */
    fun closeLeft() = locked(connections) { connections.toList() }.forEach { it.close() }

    private inline fun <R> watched(block: () -> R): R = try {
        block()
    } catch (e: Exception) {
        if (isDamaged(e)) onDamage()
        throw e
    }

    private inner class Connection(private val connection: SQLiteConnection) : SQLiteConnection by connection {
        override fun prepare(sql: String): SQLiteStatement = watched { Statement(connection.prepare(sql)) }

        override fun close() {
            locked(connections) { connections -= this }
            connection.close()
        }
    }

    private inner class Statement(private val statement: SQLiteStatement) : SQLiteStatement by statement {
        override fun step(): Boolean = watched { statement.step() }
    }

    private companion object {
        const val BUSY_MILLIS = 3_000
    }
}
