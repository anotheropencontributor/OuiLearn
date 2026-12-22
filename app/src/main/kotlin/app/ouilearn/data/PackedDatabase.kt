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
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.util.Log
import app.ouilearn.data.db.OuiDatabase
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * The progress database made small for Android's cloud backup, which leaves an app out once its files
 * pass 25 MB. [pack] writes a copy without its indexes, compressed; [unpack] builds the same database
 * again on the device it is restored to. See docs/DATA.md for how large each gets.
 *
 * The database itself is only read here, and never opened: Android's SQLite deletes a database it
 * finds damaged, and a backup must not be what loses one. All work is done on a copy.
 */
class PackedDatabase(context: Context) {
    private val database: File = context.getDatabasePath(OuiDatabase.NAME)
    private val folder = File(context.filesDir, FOLDER)
    private val work = File(context.noBackupFilesDir, FOLDER)

    /** What [pack] writes and the cloud keeps. A restore puts it back in the same place. */
    val archive = File(folder, "ouilearn.zip")

    /**
     * An [archive] that came from a restore and still has to be unpacked. It has a name of its own
     * because a backup that was cut short can leave an archive behind, and that one is older than
     * the database beside it.
     */
    private val restored = File(folder, "restored.zip")

    /** The database the app used until a late restore was unpacked. [addEarlierProgress] takes it in. */
    private val earlier: File = context.getDatabasePath(EARLIER)

    /** The database as a restore writes it, until all of it is there. */
    private val incoming: File = context.getDatabasePath("incoming.db")

    /** Writes [archive] from the database as it is now, or returns null if that can't be done. */
    fun pack(): File? = try {
        inWorkFolder { copy ->
            copyDatabase(copy)
            val indexes = open(copy).use { db ->
                // Android gives the whole backup five minutes, and a copy that is thrown away needs
                // no protection from a crash.
                db.firstText("PRAGMA journal_mode = OFF")
                db.execSQL("PRAGMA synchronous = OFF")
                check(db.firstText("PRAGMA quick_check(1)") == "ok") { "The copy is damaged" }
                val found = db.texts("SELECT name, sql FROM sqlite_master WHERE type = 'index' AND sql IS NOT NULL")
                found.forEach { (name, _) -> db.execSQL("DROP INDEX `$name`") }
                db.execSQL("VACUUM")
                found.map { (_, sql) -> sql }
            }
            folder.mkdirs()
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(INDEXES))
                zip.write(indexes.joinToString("\n") { it.replace('\n', ' ') }.encodeToByteArray())
                zip.putNextEntry(ZipEntry(OuiDatabase.NAME))
                copy.inputStream().use { it.copyTo(zip) }
            }
        }
        archive
    } catch (e: Exception) {
        Log.e(TAG, "Could not make the database small enough for the cloud backup", e)
        archive.delete()
        null
    }

    /** The app can still be running, so a copy made while the database changed is made again. */
    private fun copyDatabase(copy: File) {
        repeat(COPY_TRIES) {
            val before = state()
            database.copyTo(copy, overwrite = true)
            // Changes SQLite hasn't moved into the database file yet, or what it needs to take back a
            // change that was cut short. Opening the copy sees to both.
            for (suffix in listOf(WAL, JOURNAL)) {
                File(copy.path + suffix).delete()
                File(database.path + suffix).takeIf { it.exists() }?.copyTo(File(copy.path + suffix))
            }
            if (state() == before) return
        }
        throw IOException("The database kept changing")
    }

    private fun state() = listOf("", WAL, JOURNAL).map { File(database.path + it) }.map { it.length() to it.lastModified() }

    /**
     * Where a restore writes [file] until it is finished, when that is the database or a file SQLite
     * keeps beside it, and null for any other file. It is in the same folder, which the backup rules
     * include. The folder is written as in [file]: Android compares the text of the path with its rules,
     * drops a file that doesn't match, and has more than one path to the app's data.
     */
    fun incoming(file: File): File? =
        SUFFIXES.firstOrNull { File(database.path + it).canonicalFile == file.canonicalFile }?.let { file.resolveSibling(incoming.name + it) }

    /** Puts the database a restore has written in the place of the one that is there. Without one, that one stays. */
    fun putInPlace() {
        if (incoming.exists()) {
            // The old log would be read into the restored database.
            for (suffix in SUFFIXES - "") File(database.path + suffix).delete()
            // The index of the log isn't moved: SQLite makes it again.
            val moved = listOf("", WAL, JOURNAL).filter { File(incoming.path + it).exists() }
                .all { File(incoming.path + it).renameTo(File(database.path + it)) }
            if (!moved) Log.e(TAG, "Could not move the restored database into place")
        }
        deleteIncoming()
    }

    private fun deleteIncoming() = SUFFIXES.forEach { File(incoming.path + it).delete() }

    /** Takes in the [archive] a restore has just written, in place of any database there. */
    fun restore() {
        if (archive.renameTo(restored)) unpack(late = false)
    }

    /**
     * Run before the database is opened: finishes a restore that couldn't be finished when Android
     * made it, on a full disk say, and deletes what a backup or a restore that was cut short left behind.
     */
    fun beforeOpening() {
        if (work.exists()) work.deleteRecursively()
        deleteIncoming()
        // A backup makes an archive only from a database, so without one it came from a restore.
        if (archive.exists() && (database.exists() || !archive.renameTo(restored))) archive.delete()
        if (restored.exists()) unpack(late = true)
    }

    /**
     * Puts the restored database in place. When that is [late], the app has been open without it, and
     * the database that is there can hold new progress: it is set aside as [earlier].
     */
    private fun unpack(late: Boolean) {
        try {
            inWorkFolder { copy ->
                ZipFile(restored).use { zip ->
                    zip.copy(OuiDatabase.NAME, copy)
                    val indexes = File(work, INDEXES).also { zip.copy(INDEXES, it) }
                    open(copy).use { db -> indexes.readLines().filter { it.isNotBlank() }.forEach(db::execSQL) }
                }
                database.parentFile?.mkdirs()
                // With one set aside already, this is the restored database, and the last try was cut short.
                if (late && database.exists() && !earlier.exists()) setAside()
                // The database being replaced must not leave changes that would be read into this one.
                for (suffix in listOf(WAL, SHARED, JOURNAL)) File(database.path + suffix).delete()
                if (!copy.renameTo(database)) throw IOException("Could not move the database into place")
            }
            restored.delete()
        } catch (e: Exception) {
            Log.e(TAG, "Could not unpack the restored database", e)
            // A damaged archive will never work. Anything else, such as a full disk, is tried again.
            if (e is ZipException || e is EOFException || e is SQLiteDatabaseCorruptException) restored.delete()
        }
    }

    /** The database goes last, so if this is cut short, the next try still finds it and does the rest. */
    private fun setAside() {
        for (suffix in listOf(WAL, JOURNAL, "")) {
            val from = File(database.path + suffix)
            if (from.exists() && !from.renameTo(File(earlier.path + suffix))) throw IOException("Could not set the database aside")
        }
    }

    private fun inWorkFolder(block: (copy: File) -> Unit) {
        work.deleteRecursively()
        work.mkdirs()
        try {
            block(File(work, OuiDatabase.NAME))
        } finally {
            work.deleteRecursively()
        }
    }

    private fun ZipFile.copy(name: String, to: File) {
        val entry = getEntry(name) ?: throw ZipException("$name is missing")
        // ZipFile leaves the checksum to its caller.
        val input = CheckedInputStream(getInputStream(entry), CRC32())
        input.use { to.outputStream().use { output -> input.copyTo(output) } }
        if (input.checksum.value != entry.crc) throw ZipException("$name is damaged")
    }

    private fun open(file: File): SQLiteDatabase =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS) {
            // Nothing: the default deletes the file.
        }

    private fun SQLiteDatabase.firstText(sql: String): String? =
        rawQuery(sql, null).use { if (it.moveToFirst()) it.getString(0) else null }

    private fun SQLiteDatabase.texts(sql: String): List<Pair<String, String>> =
        rawQuery(sql, null).use { rows -> buildList { while (rows.moveToNext()) add(rows.getString(0) to rows.getString(1)) } }

    internal companion object {
        const val EARLIER = "before_restore.db"

        /** The backup rules name this folder too. */
        private const val FOLDER = "cloud_backup"
        private const val INDEXES = "indexes.sql"
        private const val COPY_TRIES = 5

        /** What SQLite adds to the database's name for the files beside it. A phone with little memory uses the last one. */
        private const val WAL = "-wal"
        private const val SHARED = "-shm"
        private const val JOURNAL = "-journal"
        private val SUFFIXES = listOf("", WAL, SHARED, JOURNAL)
        private const val TAG = "OuiLearn"
    }
}
