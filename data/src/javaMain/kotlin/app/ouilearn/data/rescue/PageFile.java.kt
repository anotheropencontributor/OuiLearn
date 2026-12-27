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

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

internal actual class PageFile actual constructor(path: String) : AutoCloseable {
    // Unlike a stream, a channel doesn't keep Windows from moving the file meanwhile.
    private val channel = FileChannel.open(File(path).toPath(), StandardOpenOption.READ)

    actual val length: Long = channel.size()

    actual fun read(at: Long, into: ByteArray): Int {
        val buffer = ByteBuffer.wrap(into)
        try {
            while (buffer.hasRemaining()) if (channel.read(buffer, at + buffer.position()) < 0) break
        } catch (_: IOException) {
            return 0
        }
        return buffer.position()
    }

    actual override fun close() = channel.close()
}
