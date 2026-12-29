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

package app.ouilearn.desktop

import java.io.File

/**
 * Up to 2.1.1, SQLite's library unpacked itself into the [temporary] folder at every start, and it still does
 * where the packaged one can't be used. It asks Java to delete it at the end, but Windows doesn't let go of it
 * while the app still has it open, so a copy of 1.9 MB stayed each time. This deletes those of earlier starts.
 * One in use by another copy of the app can't be deleted, and one just unpacked may not be in use yet, so the
 * newest are left alone.
 */
internal fun deleteOldLibraries(
    temporary: File = File(System.getProperty("java.io.tmpdir")),
    os: String = System.getProperty("os.name").orEmpty(),
    now: Long = System.currentTimeMillis(),
) {
    if (!os.startsWith("Windows")) return
    val old = temporary.listFiles { file -> file.name.startsWith("androidx_sqliteJni") && file.name.endsWith(".tmp") && now - file.lastModified() > AN_HOUR }
    old?.forEach { val _ = it.delete() }
}

private const val AN_HOUR = 3_600_000L
