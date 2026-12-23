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

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import java.awt.datatransfer.DataFlavor

/** A clipboard apart from the computer's, which a machine without a screen doesn't have. */
internal class HeldText : Clipboard {
    @Suppress("OVERRIDE_DEPRECATION")
    override val nativeClipboard = java.awt.datatransfer.Clipboard("test")

    val text: String get() = nativeClipboard.getData(DataFlavor.stringFlavor) as String

    override suspend fun getClipEntry(): ClipEntry? = null

    override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
}
