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

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.asAwtTransferable
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException

@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.setText(text: String) = setClipEntry(ClipEntry(StringSelection(text)))

@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.text(): String? = try {
    getClipEntry()?.asAwtTransferable?.getTransferData(DataFlavor.stringFlavor) as? String
} catch (_: UnsupportedFlavorException) {
    null
} catch (_: IllegalStateException) {
    // Another program is using the clipboard.
    null
} catch (_: IOException) {
    null
}
