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

package app.ouilearn.data.rescue

import app.ouilearn.data.ALMOST_FULL_BYTES
import app.ouilearn.data.DatabaseFile
import app.ouilearn.data.FIRST_SPACE_NEEDED_MB
import app.ouilearn.data.Opening
import app.ouilearn.data.Settings
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.finishLog
import app.ouilearn.data.deleteDatabase
import app.ouilearn.data.deleteFile
import app.ouilearn.data.fileSize
import app.ouilearn.data.firstFault
import app.ouilearn.data.isDeviceFull
import app.ouilearn.data.nowMillis
import app.ouilearn.data.schedulerFor
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What came of an attempt to go on with what a damaged database still holds. */
sealed interface RescueResult<out T : Any> {
    /** The damaged database is out of the way, or could be read after all. */
    class Went<T : Any>(val opening: Opening<T>) : RescueResult<T>

    /** There is no room for a second database. Nothing was changed, and it can work once [neededMb] are free. */
    data class NoRoom(val neededMb: Int) : RescueResult<Nothing>

    /** Less could be read than the learner was told. Nothing was changed, and [Rescue.look] counts again. */
    data object ReadLess : RescueResult<Nothing>

    /** The system didn't let the new database be written or put in place. Trying again can work. */
    data object NotWritten : RescueResult<Nothing>
}

/**
 * Saves what can still be read of a damaged database. [look] tells the learner how much that is, and
 * [goOn] makes a new database of it and puts that in the place of the damaged one, which [DatabaseFile]
 * keeps. The damaged file is only ever read, and moved once the new one is complete, so stopping halfway,
 * running out of room, or a failure of any kind leaves everything as it was.
 *
 * [create] opens a new database at a path, as the app opens its own. [freeSpace] is the room left there in bytes.
 */
class Rescue(private val file: DatabaseFile, private val freeSpace: () -> Long, private val create: (path: String) -> OuiDatabase) {
    private class Look(val at: Long, val found: Rescued?)

    private val looking = Mutex()

    /** What was found last. A page that is drawn again, as when the phone is turned, doesn't have to wait for it twice. */
    private var last: Look? = null

    /** What the damaged database still holds, or null if that is nothing. [again] reads it anew: a drive that was badly connected may give more by then. */
    suspend fun look(settings: Settings, again: Boolean = false): Rescued? = lookAt(settings, again).found?.takeIf { !it.isEmpty }

    private suspend fun lookAt(settings: Settings, again: Boolean = false): Look = looking.withLock {
        if (again) last = null
        last ?: withContext(Dispatchers.IO) {
            val at = nowMillis()
            val found = try {
                read(settings, at, onPage = { ensureActive() }) { it.account }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The page then offers a backup, as it does when nothing can be read.
                null
            }
            Look(at, found)
        }.also { last = it }
    }

    private inline fun <R> read(settings: Settings, at: Long, noinline onPage: () -> Unit = {}, use: (DamagedProgress) -> R): R =
        Pages(file.path, onPage).use { pages -> use(DamagedProgress(pages, schedulerFor(settings), at)) }

    /**
     * Goes on with what [look] found and the learner was [shown]. If the damaged database can be opened with
     * [open] after all, it is the one that opens. Once begun it isn't cancelled, and [open] runs where this is called.
     */
    suspend fun <T : Any> goOn(settings: Settings, shown: Rescued, open: () -> Opening<T>): RescueResult<T> = withContext(NonCancellable) {
        val again = open()
        if (again != Opening.Damaged) return@withContext RescueResult.Went(again)
        // An earlier try got so far that only the moving is left, and that has just failed again.
        if (file.isLeaving) return@withContext RescueResult.NotWritten
        val look = lookAt(settings)
        if (look.found != shown) return@withContext RescueResult.ReadLess
        val needed = neededBytes(shown)
        // A place that can't tell its free space says 0, and may have plenty.
        if (freeSpace() in 1 until needed) return@withContext noRoom(needed)
        val result = try {
            withContext(Dispatchers.IO) { write(settings, look.at, shown) }
        } catch (e: Exception) {
            if (isDeviceFull(e, freeSpace())) noRoom(needed) else RescueResult.NotWritten
        } ?: if (file.putRescued()) return@withContext RescueResult.Went(open()) else RescueResult.NotWritten
        // With the damaged one, or only its log, out of the way already, the next start puts the new one in place.
        if (!file.isLeaving) file.dropRescue()
        result
    }

    /** Makes the new database, and says what kept it from being made, or null. */
    private suspend fun write(settings: Settings, at: Long, shown: Rescued): RescueResult<Nothing>? {
        val path = file.rescuing
        deleteDatabase(path)
        val database = create(path)
        val whole = try {
            val same = read(settings, at) { it.account == shown && it.writeTo(database) == it.reviews }
            if (same && database.firstFault() == "ok") database.finishLog() else null
        } finally {
            database.close()
            for (left in listOf("-shm", ".lck")) deleteFile(path + left)
        }
        if (whole == null) {
            looking.withLock { last = null }
            return RescueResult.ReadLess
        }
        // What is still in the log would be lost with it.
        if (!whole || (fileSize("$path-wal") ?: 0) > 0) return RescueResult.NotWritten
        return null
    }

    private fun noRoom(needed: Long) = RescueResult.NoRoom(((needed + MB - 1) / MB).toInt())

    private companion object {
        const val MB = 1_000_000L

        /** What an answer takes, with its two indexes. */
        const val BYTES_PER_ANSWER = 120L

        /** The room for the new database, for the decks that come at the next start, and for the learner to go on. */
        fun neededBytes(found: Rescued): Long =
            FIRST_SPACE_NEEDED_MB * MB + ALMOST_FULL_BYTES + found.answers.saved * BYTES_PER_ANSWER
    }
}
