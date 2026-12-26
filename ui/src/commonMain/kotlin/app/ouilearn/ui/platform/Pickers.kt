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

import androidx.compose.runtime.Composable

/** Opens one of the system's file pickers; false when the device has none to open. */
fun interface Launcher<I> {
    fun launch(input: I): Boolean
}

/** Picks where to save a new file of [mimeType]; the input is the name suggested. Null when cancelled. */
@Composable
expect fun rememberCreateDocument(mimeType: String, onResult: (file: String?) -> Unit): Launcher<String>

/** Picks a file to open; the input is the types it may be. Null when cancelled. */
@Composable
expect fun rememberOpenDocument(onResult: (file: String?) -> Unit): Launcher<List<String>>

/**
 * Picks a folder for automatic backups and keeps the right to write there after the app restarts,
 * giving back the right to [previous] (the folder before, or ""). [onPicked] is also told whether the
 * app had lost that right for the folder, or never had it. [onFailed] runs when the system won't let the app keep it.
 */
@Composable
expect fun rememberBackupFolderPicker(previous: () -> String, onPicked: (folder: String, lost: Boolean) -> Unit, onFailed: () -> Unit): Launcher<Unit>

/** A short, readable name for a folder the picker returned, such as "Documents/OuiLearn". */
@Composable
expect fun folderLabel(folder: String): String
