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

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.SyncFailedException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toKotlinTimeZone

internal actual fun <T> locked(lock: Any, block: () -> T): T = synchronized(lock, block)

// Through java.time: TimeZoneContext.System fails on the short names Java still takes, such as EST and PST.
actual fun currentZone(): TimeZone = ZoneId.systemDefault().toKotlinTimeZone()

internal actual fun firstDayOfWeek(): DayOfWeek = DayOfWeek(WeekFields.of(Locale.getDefault()).firstDayOfWeek.value)

internal actual fun <T> runBlockingIo(block: suspend CoroutineScope.() -> T): T = runBlocking(Dispatchers.IO, block)

internal actual fun writeTextFile(path: String, text: String) {
    val file = File(path)
    file.parentFile?.mkdirs()
    val temporary = File(file.parentFile, file.name + ".tmp")
    temporary.writeText(text)
    temporary.replace(file)
}

private fun File.replace(file: File) {
    try {
        Files.move(toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

internal actual fun readFile(path: String): ByteArray = File(path).readBytes()

internal actual fun writeFile(path: String, bytes: ByteArray) {
    val file = File(path)
    file.parentFile?.mkdirs()
    val temporary = File(file.parentFile, file.name + ".tmp")
    try {
        FileOutputStream(temporary).use { out ->
            out.write(bytes)
            try {
                out.fd.sync()
            } catch (_: SyncFailedException) {
                // Some folders on a network can't say. The file is written all the same.
            }
        }
        temporary.replace(file)
    } finally {
        temporary.delete()
    }
}

internal actual fun fileSize(path: String): Long? = File(path).takeIf { it.isFile }?.length()

internal actual fun moveFile(from: String, to: String): Boolean = try {
    Files.move(File(from).toPath(), File(to).toPath())
    true
} catch (_: IOException) {
    false
}

internal actual fun deleteFile(path: String) {
    File(path).delete()
}

internal actual fun filesIn(folder: String): List<String> = File(folder).list().orEmpty().toList()
