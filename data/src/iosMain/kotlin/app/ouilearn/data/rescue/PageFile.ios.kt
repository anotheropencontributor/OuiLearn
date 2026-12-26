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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.data.rescue

import app.ouilearn.data.fileSize
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.SEEK_SET
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fseeko

internal actual class PageFile actual constructor(path: String) : AutoCloseable {
    private val file = checkNotNull(fopen(path, "rb")) { "Could not read $path" }

    actual val length: Long = fileSize(path) ?: 0

    actual fun read(at: Long, into: ByteArray): Int {
        if (into.isEmpty() || fseeko(file, at, SEEK_SET) != 0) return 0
        return into.usePinned { fread(it.addressOf(0), 1.convert(), into.size.convert(), file) }.toInt()
    }

    actual override fun close() {
        fclose(file)
    }
}
