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

import androidx.room.useReaderConnection
import app.ouilearn.data.db.OuiDatabase
import kotlinx.datetime.LocalDate

/** SQLite's own check of the whole database found a fault, which [found] describes. */
class DamagedDatabaseException(found: String) : Exception("The database is damaged: $found")

/**
 * Whether [e] says that the database is damaged. A database that is locked, can't be opened, or has no
 * room to work in isn't: that can pass, and the same file works again.
 */
fun isDamaged(e: Throwable): Boolean = e is DamagedDatabaseException || ProgressWriter.isDamage(e)

/** Has SQLite read the whole database, and throws [DamagedDatabaseException] if it finds a fault. */
internal suspend fun OuiDatabase.checkWhole() {
    val found = useReaderConnection { it.usePrepared("PRAGMA quick_check(1)") { row -> if (row.step()) row.getText(0) else "no answer" } }
    if (found != "ok") throw DamagedDatabaseException(found)
}

/**
 * The [database] as a file, and what to do with it once it is damaged. It holds everything the learner
 * did, so it isn't deleted: [setAside] moves it to [folder], under a name of its own, and only when the
 * learner has asked to go on without it.
 *
 * Damage can also show while the app is in use, when a page of the file is read for the first time. That
 * is noted in [folder] ([suspect]), and the next start then checks the whole file before anything
 * reads it. Otherwise the app would open and fail at the same place each time, with no way out.
 */
class DatabaseFile(private val database: String, private val folder: String) {
    private val note = "$folder/damage-seen"

    /** Where the files are being moved to, from before the first of them goes until the last has. */
    private val moving = "$folder/damage-moving"

    private var noted = false

    /** Whether damage showed since the database was last found whole. */
    val suspected: Boolean get() = readTextFile(note) != null

    /** Notes that SQLite found damage. Called for every query that fails, so it writes only once. */
    fun suspect() {
        if (noted) return
        noted = true
        try {
            writeTextFile(note, "")
        } catch (_: Exception) {
            noted = false
        }
    }

    /** The database was checked and is whole. */
    fun clear() {
        noted = false
        deleteFile(note)
    }

    /** Whether the app has no database yet, or none any more. */
    val isMissing: Boolean get() = fileSize(database) == null

    /**
     * Moves the closed database out of the way, so that a new one can be made. False when the system
     * won't let it, and a later try goes on from there.
     */
    fun setAside(day: LocalDate = LocalDate.fromEpochDays(todayEpochDay())): Boolean {
        val target = readTextFile(moving) ?: freeName(day)
        return try {
            writeTextFile(moving, target)
            finishSettingAside()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Finishes [setAside] where the app was closed in the middle of it. The log goes before the
     * database: a database left without its log would open again, short of the last changes.
     * True when nothing was left to do, or all of it worked.
     */
    fun finishSettingAside(): Boolean {
        val target = readTextFile(moving) ?: return true
        for (suffix in listOf(LOG, JOURNAL, "")) {
            when (fileSize(database + suffix)) {
                null -> continue
                0L -> deleteFile(database + suffix)
                else -> if (!moveFile(database + suffix, "$folder/$target$suffix")) return false
            }
        }
        deleteFile(database + SHARED)
        clear()
        deleteFile(moving)
        return true
    }

    private fun freeName(day: LocalDate): String {
        val there = filesIn(folder)
        return generateSequence(1) { it + 1 }
            .map { if (it == 1) "$KEPT$day.db" else "$KEPT$day-$it.db" }
            .first { name -> there.none { it.startsWith(name) } }
    }

    /** Deletes the databases set aside, for a learner who erases everything. */
    fun deleteKept() {
        filesIn(folder).filter { it.startsWith(KEPT) }.forEach { deleteFile("$folder/$it") }
    }

    private companion object {
        const val KEPT = "ouilearn-damaged-"
        const val LOG = "-wal"
        const val JOURNAL = "-journal"
        const val SHARED = "-shm"
    }
}

/**
 * Goes on without the damaged database: sets it aside and opens a new one with [open]. If it can be
 * read after all, it is the one that opens. [Opening.Damaged] means that it couldn't be moved.
 */
fun <T : Any> DatabaseFile.replace(open: () -> Opening<T>): Opening<T> {
    val again = open()
    if (again != Opening.Damaged) return again
    return if (setAside()) open() else Opening.Damaged
}
