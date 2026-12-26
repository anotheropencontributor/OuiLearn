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

/**
 * Whether VoiceOver runs on this Mac, or [last] when it couldn't be asked this time. Its program runs only while it is on.
 * Windows and Linux have no question as plain, and there the answer stays no.
 */
internal fun voiceOverRuns(
    last: Boolean,
    os: String = System.getProperty("os.name").orEmpty(),
    run: (List<String>) -> String? = SystemQuestion::output,
): Boolean = try {
    os.startsWith("Mac") && !run(listOf("pgrep", "-x", "VoiceOver")).isNullOrBlank()
} catch (_: Exception) {
    last
}
