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

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

/**
 * Runs [block] as one write transaction: everything in it is saved, or nothing is.
 *
 * Every write that spans more than one statement goes through here. DAO calls made inside [block]
 * join the transaction, as they did with Android's `withTransaction`. Reads that must see one
 * consistent state can use it too.
 */
suspend fun <R> OuiDatabase.writeTransaction(block: suspend () -> R): R =
    useWriterConnection { it.immediateTransaction { block() } }

/** Leaves nothing of what was deleted in the files: SQLite keeps it there until something else needs the space. */
suspend fun OuiDatabase.wipeDeleted() {
    useWriterConnection { db ->
        db.usePrepared("VACUUM") { it.step() }
        db.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
    }
}

/** Copies what the write-ahead log holds into the database file, as far as the pages reading it allow. */
suspend fun OuiDatabase.copyLog() {
    useWriterConnection { it.usePrepared("PRAGMA wal_checkpoint(PASSIVE)") { result -> result.step() } }
}

/** Copies all of the write-ahead log into the database file and empties it, or returns false. */
internal suspend fun OuiDatabase.finishLog(): Boolean =
    useWriterConnection { it.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { result -> result.step() && result.getLong(0) == 0L } }
