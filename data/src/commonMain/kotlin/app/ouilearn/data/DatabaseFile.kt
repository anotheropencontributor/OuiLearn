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
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import app.ouilearn.data.db.OuiDatabase
import kotlinx.datetime.LocalDate

/** SQLite's own check of the whole database found a fault, which [found] describes. */
class DamagedDatabaseException(found: String) : Exception("The database is damaged: $found")

/**
 * Whether [e] says that the database is damaged. A database that is locked, can't be opened, or has no
 * room to work in isn't: that can pass, and the same file works again.
 */
fun isDamaged(e: Throwable): Boolean = e is DamagedDatabaseException || ProgressWriter.isDamage(e)

/**
 * Where damage showed before, has SQLite read the whole [database] and compare each index with its table,
 * and throws [DamagedDatabaseException] if it finds a fault. Its quicker check leaves the indexes out, and
 * one that points to a row that isn't there fails each search that uses it.
 *
 * An index holds nothing of its own, so one that doesn't fit its table is made again, in one transaction.
 * The check looks at every page before it compares them, so by then the pages themselves are known to be
 * sound: with those damaged, SQLite could write over what is still good.
 *
 * SQLite also lists a page it couldn't read among the faults. A drive that was busy or badly connected may do
 * better the next time, so only a second start in a row with one counts as damage.
 */
internal suspend fun DatabaseFile.check(database: OuiDatabase) {
    if (!suspected) return
    examine { sql -> database.useWriterConnection { it.usePrepared(sql) { row -> if (row.step() && row.getColumnCount() > 0) row.getText(0) else "" } } }
}

/**
 * The same before a new version of the app changes the database's form, whether damage showed or not. An
 * update reads and writes much of the file, and on a damaged one it can fail halfway at each start, or
 * write over what could still be saved. [ask] runs a statement and gives the first value of its result.
 *
 * Nearly everyone's database is sound, and Android waits for this with nothing on screen but the app's icon.
 * So without a sign of damage SQLite only looks at each page, in a fifth of the time that comparing the
 * indexes takes. One that doesn't fit its table then shows when it is used, and is made again after that.
 */
fun DatabaseFile.checkBeforeUpdate(ask: (sql: String) -> String) = examine(quickly = !suspected, ask)

private inline fun DatabaseFile.examine(quickly: Boolean = false, ask: (sql: String) -> String) {
    val found = try {
        val first = if (quickly && ask(QUICK_CHECK) == "ok") "ok" else ask(CHECK)
        if (MISFIT in first && makesIndexesAgain { val _ = ask("REINDEX") }) ask(CHECK) else first
    } catch (e: Exception) {
        // The file is busy or the device full, say, which tells nothing about the database.
        if (isStorageFailure(e)) return
        throw e
    }
    when {
        found == "ok" -> clear()
        found.isEmpty() || saysUnread(found) && !wasUnread() -> return
        else -> {
            suspect()
            throw DamagedDatabaseException(found)
        }
    }
}

/** Has SQLite look at every page and compare the indexes with their tables, up to the first fault: "ok" for a whole database. */
private const val CHECK = "PRAGMA integrity_check(1)"

/** The same without the indexes' comparison. */
private const val QUICK_CHECK = "PRAGMA quick_check(1)"

/** What SQLite's check finds first: "ok" for a whole database, and nothing where it was cut short. */
internal suspend fun OuiDatabase.firstFault(): String =
    useReaderConnection { it.usePrepared(CHECK) { row -> if (row.step()) row.getText(0) else "" } }

/** False when a table holds a row twice that its index allows only once: SQLite then leaves all as it was. */
private inline fun makesIndexesAgain(reindex: () -> Unit): Boolean = try {
    reindex()
    true
} catch (e: SQLiteException) {
    if (isStorageFailure(e)) throw e
    false
}

/** How SQLite's check says that an index and its table don't hold the same rows. */
private val MISFIT = Regex("""^(row \d+ missing from index|wrong # of entries in index) """)

/** How SQLite's check says that it couldn't read a page, with the number of the error or without. */
private val UNREAD = Regex("""failed to get page|error code[ =](\d+)""")

/** Whether SQLite's check [found] no fault in the file, but a page that it couldn't read. */
internal fun saysUnread(found: String): Boolean =
    UNREAD.find(found)?.let { it.groupValues[1].toIntOrNull()?.let(ProgressWriter::isDamageCode) != true } ?: false

/**
 * The [database] as a file, and what to do with it once it is damaged. It holds everything the learner
 * did, so it isn't deleted: [setAside] moves it to [folder], under a name of its own, and only when the
 * learner has asked to go on without it.
 *
 * Damage can also show while the app is in use, when a page of the file is read for the first time. That
 * is noted in [folder] ([suspect]), and the next start then checks the whole file before anything
 * reads it. Otherwise the app would open and fail at the same place each time, with no way out.
 */
class DatabaseFile(internal val path: String, internal val folder: String) {
    private val note = "$folder/damage-seen"

    /** Holds the name the files are being moved to, from before the first of them goes until the last has. */
    private val moving = "$folder/damage-moving"

    private var noted = false

    /** Whether damage showed since the database was last found whole. */
    val suspected: Boolean get() = fileSize(note) != null

    /** Notes that SQLite found damage. Called for every query that fails, so it writes only once. */
    fun suspect() {
        if (!noted) noted = suspected || write("")
    }

    private var unreadBefore: Boolean? = null

    /** To call before each attempt to open the database, which may be the learner's second one in the same process. */
    internal fun beginOpening() {
        unreadBefore = null
    }

    /**
     * Notes that a part of the file couldn't be read this time, and says whether that was so the last time. One
     * attempt can come here twice, as Android at once opens a database again whose update failed.
     */
    internal fun wasUnread(): Boolean = unreadBefore ?: try {
        readTextFile(note) == UNREAD_NOTE
    } catch (_: Exception) {
        false
    }.also { before ->
        unreadBefore = before
        if (!before) write(UNREAD_NOTE)
    }

    private fun write(text: String): Boolean = try {
        writeTextFile(note, text)
        true
    } catch (_: Exception) {
        false
    }

    /** The database was checked and is whole. */
    fun clear() {
        noted = false
        unreadBefore = null
        deleteFile(note)
    }

    /** Whether the app has no database yet, or none any more. */
    val isMissing: Boolean get() = fileSize(path) == null

    /**
     * Moves the closed database out of the way, so that a new one can be made. False when the system
     * won't let it, and a later try goes on from there.
     */
    fun setAside(day: LocalDate = LocalDate.fromEpochDays(todayEpochDay())): Boolean {
        return try {
            val target = target()?.takeIf { fileSize("$folder/$it") == null } ?: freeName(day)
            writeTextFile(moving, target)
            move(target)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Finishes [setAside] where it stopped with the log gone and the database still there: without its log it
     * would open again, short of the last changes. True when nothing was left to do, or all of it worked.
     *
     * Where nothing has gone yet, nothing goes now, and the file is looked at again. On a drive that was badly
     * connected, it may be readable by now. With the database at its new place already, the one at the old place
     * is new and stays too: the note is only still there because the system didn't delete it, or lost that when
     * the power went.
     */
    fun finishSettingAside(): Boolean {
        val target = target() ?: return true
        if (hasBegun(target)) return move(target)
        deleteFile(moving)
        return true
    }

    private fun hasBegun(target: String) =
        fileSize("$folder/$target") == null && listOf(LOG, JOURNAL).any { fileSize("$folder/$target$it") != null }

    /** Whether the database is on its way out or gone already, so that one made from it is what the app goes on with. */
    internal val isLeaving: Boolean get() = isMissing || target()?.let(::hasBegun) == true

    /**
     * Where the database is being moved to. A power cut can leave the note empty or full of zeros, which is no
     * name. A note that can't be read mustn't keep the learner out for good, so then a log that went ahead of
     * its database gives the name. Without one, nothing had gone yet.
     */
    private fun target(): String? = try {
        readTextFile(moving)?.takeIf { it.startsWith(KEPT) }
    } catch (_: Exception) {
        val there = filesIn(folder)
        there.filter { it.startsWith(KEPT) && (it.endsWith(LOG) || it.endsWith(JOURNAL)) }
            .map { it.removeSuffix(LOG).removeSuffix(JOURNAL) }
            .firstOrNull { it !in there }
    }

    /** The log goes first, as the database must not go and leave it to the new one. */
    private fun move(target: String): Boolean {
        for (suffix in listOf(LOG, JOURNAL, "")) {
            when (fileSize(path + suffix)) {
                null -> continue
                0L -> deleteFile(path + suffix)
                else -> if (!moveFile(path + suffix, "$folder/$target$suffix")) return false
            }
        }
        deleteFile(path + SHARED)
        clear()
        deleteFile(moving)
        return true
    }

    /** Where a database is made from what this one still holds ([Rescue]), until all of it is in. */
    internal val rescuing = "$folder/ouilearn-rescuing.db"

    /** The same once it is complete and closed. Only then is the damaged one moved. */
    private val rescued = "$folder/ouilearn-rescued.db"

    /**
     * Sets the damaged database aside and puts the one at [rescuing], complete and closed, in its place. False when
     * the system won't let it. [finishRescue] goes on from wherever it stopped.
     */
    internal fun putRescued(): Boolean {
        deleteFile(rescued)
        return moveFile(rescuing, rescued) && setAside() && finishRescue()
    }

    /**
     * Finishes [putRescued] where it stopped with the damaged database gone already, and drops what is left of one
     * that didn't get so far. False when the rescued database is there and can't be moved: a new and empty one
     * mustn't take its place.
     */
    fun finishRescue(): Boolean {
        if (isMissing && fileSize(rescued) != null) return moveFile(rescued, path)
        dropRescue()
        return true
    }

    internal fun dropRescue() {
        for (place in listOf(rescuing, rescued)) if (fileSize(place) != null) deleteDatabase(place)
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
        const val UNREAD_NOTE = "unread"
        const val KEPT = "ouilearn-damaged-"
        const val LOG = "-wal"
        const val JOURNAL = "-journal"
        const val SHARED = "-shm"
    }
}

/** Deletes the database at [path], and the files SQLite and Room keep beside it. */
internal fun deleteDatabase(path: String) = listOf("", "-wal", "-shm", "-journal", ".lck").forEach { deleteFile(path + it) }

/**
 * Goes on without the damaged database: sets it aside and opens a new one with [open]. If it can be
 * read after all, it is the one that opens. [Opening.Damaged] means that it couldn't be moved, unless
 * there isn't even room to note where it goes ([freeSpace], in bytes).
 */
fun <T : Any> DatabaseFile.replace(freeSpace: () -> Long, open: () -> Opening<T>): Opening<T> {
    val again = open()
    if (again != Opening.Damaged) return again
    return when {
        setAside() -> {
            dropRescue()
            open()
        }
        // A place that can't tell its free space says 0.
        freeSpace() in 1 until ALMOST_FULL_BYTES -> Opening.Full
        else -> Opening.Damaged
    }
}
