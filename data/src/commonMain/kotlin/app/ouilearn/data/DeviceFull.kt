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

import app.ouilearn.data.db.NewerDatabaseException

/**
 * The free space the app asks for when it can't open, in megabytes. An update from before 1.1.0 needs
 * nearly all of it, an update of the words about half, and opening alone far less.
 */
const val SPACE_NEEDED_MB = 20

/** The same for a first start, which writes all the words. That takes about 34 MB while it runs. */
const val FIRST_SPACE_NEEDED_MB = 40

/** With less free space than this, an error from the storage is put down to a full device. */
internal const val ALMOST_FULL_BYTES = 10_000_000L

/** What came of an attempt to open the learner's data. */
sealed interface Opening<out T : Any> {
    class Opened<T : Any>(val data: T) : Opening<T>

    /** The device is too full. Nothing is lost, and the same call works once there is room. */
    data object Full : Opening<Nothing>

    /** The database can't be read. It stays where it is until the learner decides ([DatabaseFile]). */
    data object Damaged : Opening<Nothing>
}

/**
 * Opens the learner's data in [file] with [open], or says why it can't be: any failure other than those
 * two is thrown. [freeSpace] is the room left where the data is, in bytes.
 *
 * Without a database yet, [Opening.Full] also says that the words won't fit. With room for some of them,
 * the learner would otherwise begin with those and never hear that the rest is missing.
 */
fun <T : Any> openData(file: DatabaseFile, freeSpace: () -> Long, open: () -> T): Opening<T> {
    file.beginOpening()
    if (!file.finishSettingAside() || !file.finishRescue()) return Opening.Damaged
    // A place that can't tell its free space says 0, and may have plenty.
    if (file.isMissing && freeSpace() in 1 until FIRST_SPACE_NEEDED_MB * 1_000_000L) return Opening.Full
    return try {
        Opening.Opened(open())
    } catch (e: Exception) {
        when {
            isDamaged(e) -> Opening.Damaged
            isDeviceFull(e, freeSpace()) -> Opening.Full
            else -> {
                // Damage can also show as something that can't be, such as a row there twice, which stops an update.
                if (!isStorageFailure(e) && e !is NewerDatabaseException) file.suspect()
                throw e
            }
        }
    }
}

/** Whether [e] comes from the storage: a full disk, a file that can't be read or written, or one that another program holds. */
fun isStorageFailure(e: Throwable): Boolean = ProgressWriter.isStorageFailure(e)

/**
 * Whether [e] comes from a full device. SQLite has an error for that, but reports an input or output
 * error when there isn't even room for the small file it shares its log through, and can hide the
 * error behind that of a rollback. The [freeSpace] in bytes decides about those.
 */
fun isDeviceFull(e: Throwable, freeSpace: Long): Boolean =
    ProgressWriter.isFull(e) || (freeSpace < ALMOST_FULL_BYTES && ProgressWriter.isStorageFailure(e))
