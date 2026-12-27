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

/** A file read piece by piece. It is opened for reading only, so nothing here can change it. Throws if it can't be opened. */
internal expect class PageFile(path: String) : AutoCloseable {
    /** Its length in bytes. */
    val length: Long

    /** Fills [into] with what stands from [at] on, and says how many bytes that was: fewer at the end, and none where the drive can't read. */
    fun read(at: Long, into: ByteArray): Int

    override fun close()
}
