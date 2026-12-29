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

import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** The clock the app goes by. It is the device's, except in tests that need a certain day. */
@Volatile
var appClock: Clock = Clock.System

/** The time now, in milliseconds since 1970, as every timestamp in the database is kept. */
internal fun nowMillis(): Long = appClock.now().toEpochMilliseconds()

/** Today's date on this device's calendar, as a day number (days since 1970-01-01). */
internal fun todayEpochDay(): Long = appClock.todayIn(currentZone()).toEpochDays()

/** The time zone the device is set to now. */
expect fun currentZone(): TimeZone

/** Runs [block] while holding [lock], so two threads can't change the same store at once. */
internal expect fun <T> locked(lock: Any, block: () -> T): T

/** The day a week starts on where the learner is (Monday in France, Sunday in Canada and the US). */
internal expect fun firstDayOfWeek(): DayOfWeek

/** Runs [block] on the I/O threads and waits for it, for the few reads the app needs before its first frame. */
internal expect fun <T> runBlockingIo(block: suspend CoroutineScope.() -> T): T

/** The text of the file at [path], or null if there is none. Throws if it is there and can't be read. */
internal expect fun readTextFile(path: String): String?

/**
 * Replaces the file at [path] with [text] through a temporary file beside it, so a crash never
 * leaves half a file. Creates the folder if needed. Throws if it can't be written.
 */
internal expect fun writeTextFile(path: String, text: String)

/** What the file at [path] holds. Throws if it isn't there or can't be read. */
internal expect fun readFile(path: String): ByteArray

/**
 * Makes the file at [path] of [bytes], and comes back once they are on the disk itself. The file is there
 * only when it is whole. Throws if it can't be written.
 */
internal expect fun writeFile(path: String, bytes: ByteArray)

/** The size of the file at [path] in bytes, or null if there is none. */
internal expect fun fileSize(path: String): Long?

/** Gives the file at [from] the path [to], in a folder of the same storage. Returns whether it worked. */
internal expect fun moveFile(from: String, to: String): Boolean

/** Deletes the file at [path], if there is one. */
internal expect fun deleteFile(path: String)

/** The names of the files in [folder]. */
internal expect fun filesIn(folder: String): List<String>
