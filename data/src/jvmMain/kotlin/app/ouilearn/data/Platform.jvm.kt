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
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek

internal actual fun <T> locked(lock: Any, block: () -> T): T = synchronized(lock, block)

internal actual fun firstDayOfWeek(): DayOfWeek = DayOfWeek(WeekFields.of(Locale.getDefault()).firstDayOfWeek.value)

internal actual fun <T> runBlockingIo(block: suspend CoroutineScope.() -> T): T = runBlocking(Dispatchers.IO, block)

// A virus scanner or a backup program can hold a file for a moment.
internal actual fun readTextFile(path: String): String? {
    val file = File(path)
    repeat(TRIES) {
        if (!file.isFile) return null
        try {
            return file.readText()
        } catch (_: IOException) {
            Thread.sleep(BETWEEN_TRIES_MS)
        }
    }
    return file.readText()
}

private const val TRIES = 4
private const val BETWEEN_TRIES_MS = 25L

internal actual fun writeTextFile(path: String, text: String) {
    val file = File(path)
    file.parentFile?.mkdirs()
    val temporary = File(file.parentFile, file.name + ".tmp")
    temporary.writeText(text)
    try {
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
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
