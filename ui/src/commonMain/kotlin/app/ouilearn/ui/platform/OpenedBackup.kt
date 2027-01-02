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

package app.ouilearn.ui.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * A backup file the system handed the app to open, as iOS does for a `.ouilearn` file tapped in
 * Files or Mail, or one the learner chose to go on with after the database was damaged. Settings takes it from here and asks before restoring it, as for a file picked
 * there, and setup starts from it.
 */
class OpenedBackup {
    var file by mutableStateOf<String?>(null)

    /** Whether Settings leaves it for later, as during the tour. */
    var waits by mutableStateOf(false)

    /** Whether Settings has taken one and is still open. Nothing else asks over its question. */
    var taken by mutableStateOf(false)
}

val LocalOpenedBackup = staticCompositionLocalOf { OpenedBackup() }
