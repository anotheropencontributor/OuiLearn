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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.data

import app.ouilearn.core.backup.toByteArray
import app.ouilearn.core.backup.toNSData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import platform.Foundation.NSCalendar
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.stringByDeletingLastPathComponent
import platform.Foundation.writeToFile
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.fsync
import platform.posix.open
import platform.posix.rename

// One lock for every store: they are small and rarely busy, and a recursive lock lets a store call
// itself inside a change, as Java's synchronized does on the other platforms.
private val storeLock = NSRecursiveLock()

internal actual fun <T> locked(lock: Any, block: () -> T): T {
    storeLock.lock()
    try {
        return block()
    } finally {
        storeLock.unlock()
    }
}

actual fun currentZone(): TimeZone = TimeZoneContext.System.currentTimeZone()

// NSCalendar counts the days of the week from Sunday (1) to Saturday (7).
internal actual fun firstDayOfWeek(): DayOfWeek =
    DayOfWeek((NSCalendar.currentCalendar.firstWeekday.toInt() + 5) % 7 + 1)

internal actual fun <T> runBlockingIo(block: suspend CoroutineScope.() -> T): T = runBlocking(Dispatchers.IO, block)

internal actual fun readTextFile(path: String): String? {
    val bytes = NSData.dataWithContentsOfFile(path)
    check(bytes != null || !NSFileManager.defaultManager.fileExistsAtPath(path)) { "Could not read $path" }
    return bytes?.toByteArray()?.decodeToString()
}

internal actual fun writeTextFile(path: String, text: String) {
    val folder = NSString.create(string = path).stringByDeletingLastPathComponent
    NSFileManager.defaultManager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
    // Atomically: written to a temporary file beside it, then moved over it.
    check(NSString.create(string = text).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)) {
        "Could not write $path"
    }
}

internal actual fun readFile(path: String): ByteArray =
    checkNotNull(NSData.dataWithContentsOfFile(path)) { "Could not read $path" }.toByteArray()

internal actual fun writeFile(path: String, bytes: ByteArray) {
    val folder = NSString.create(string = path).stringByDeletingLastPathComponent
    NSFileManager.defaultManager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
    // The temporary file has a name of ours, so one that was cut short is found and deleted later.
    val temporary = "$path.tmp"
    try {
        check(bytes.toNSData().writeToFile(temporary, atomically = false) && reachesDisk(temporary) && rename(temporary, path) == 0) { "Could not write $path" }
    } finally {
        deleteFile(temporary)
    }
}

/** Waits until what was written to the file at [path] is on the disk itself, and says whether it is. */
private fun reachesDisk(path: String): Boolean {
    val file = open(path, O_RDONLY)
    if (file < 0) return false
    try {
        return fsync(file) == 0
    } finally {
        close(file)
    }
}

internal actual fun fileSize(path: String): Long? =
    (NSFileManager.defaultManager.attributesOfItemAtPath(path, null)?.get(NSFileSize) as? NSNumber)?.longLongValue

internal actual fun moveFile(from: String, to: String): Boolean = NSFileManager.defaultManager.moveItemAtPath(from, toPath = to, error = null)

internal actual fun deleteFile(path: String) {
    NSFileManager.defaultManager.removeItemAtPath(path, null)
}

internal actual fun filesIn(folder: String): List<String> =
    NSFileManager.defaultManager.contentsOfDirectoryAtPath(folder, null)?.filterIsInstance<String>().orEmpty()
