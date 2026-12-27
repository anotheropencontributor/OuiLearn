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
