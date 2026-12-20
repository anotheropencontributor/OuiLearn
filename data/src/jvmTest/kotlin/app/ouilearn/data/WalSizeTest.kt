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

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The desktop and iOS open the database with the bundled SQLite, which keeps its write-ahead log
 * at the largest size it ever reached unless told otherwise. The first install writes every deck in
 * one transaction, so the log must shrink again once the next change is written. The limit is set
 * on each connection, so this opens the database as the apps do, with a read first: Room's open
 * callback then sees a reader, not the writer that shrinks the log.
 */
class WalSizeTest {
    @Test
    fun theLogShrinksAfterTheFirstInstall() = runBlocking {
        val file = File(tempDir(), OuiDatabase.NAME)
        val log = File(file.path + "-wal")
        val db = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(file.absolutePath))
            .setDriver(OuiDatabase.limitWal(BundledSQLiteDriver()))
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            assertTrue(db.entries().allIds().isEmpty())
            val writer = db.useWriterConnection { t -> t.usePrepared("PRAGMA journal_size_limit") { it.step(); it.getLong(0) } }
            val reader = db.useReaderConnection { t -> t.usePrepared("PRAGMA journal_size_limit") { it.step(); it.getLong(0) } }
            assertEquals(listOf(OuiDatabase.WAL_LIMIT_BYTES.toLong(), OuiDatabase.WAL_LIMIT_BYTES.toLong()), listOf(writer, reader))
            DeckInstaller(db).install(DeckParser.parse(SourceAssets().read("deck/frequency.json")))
            val afterInstall = log.length()
            assertTrue("the install wrote only $afterInstall bytes of log", afterInstall > 4 * OuiDatabase.WAL_LIMIT_BYTES)
            db.notes().upsert(listOf(NoteEntity("lx-etre-verb", "a note", 1L)))
            assertTrue("the log is still ${log.length()} bytes", log.length() <= OuiDatabase.WAL_LIMIT_BYTES)
        } finally {
            db.close()
        }
    }
}
