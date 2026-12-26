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

/**
 * Reads and writes the files the learner picks for backups and exports. [F] names a file the way
 * the platform does: a content URI on Android, a path on a desktop.
 */
interface DocumentFiles<F> {
    /** Up to [limit] bytes from the start of [file]. Throws if it can't be opened. */
    fun readStart(file: F, limit: Int): ByteArray

    /** What [file] is called, as the learner sees it. */
    fun nameOf(file: F): String = file.toString().substringAfterLast('/').substringAfterLast('\\')

    /** Replaces what [file] holds with [bytes]. Throws if it can't be written. */
    fun write(file: F, bytes: ByteArray)

    /**
     * What a file just written still needs before it is where the learner wants it. Nothing where the
     * place is picked before the file is written, as on Android and a computer. iOS asks for it now,
     * and answers once its sheet closes.
     */
    suspend fun handOver(file: F): HandedOver = HandedOver.Saved
}

enum class HandedOver {
    Saved,

    /** The learner closed the sheet without picking a place, so nothing was kept. */
    Cancelled,

    /** The sheet couldn't be shown. */
    Failed,
}
