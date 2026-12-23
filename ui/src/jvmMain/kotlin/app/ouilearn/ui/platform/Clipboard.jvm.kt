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
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.asAwtTransferable
import androidx.compose.ui.platform.awtClipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException

// Compose's setClipEntry doesn't tell whether the text got there.
@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.setText(text: String): Boolean {
    val system = awtClipboard ?: return false
    return try {
        system.setContents(StringSelection(text), null)
        true
    } catch (_: IllegalStateException) {
        false
    }
}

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
