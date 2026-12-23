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

import androidx.compose.ui.platform.Clipboard

/** Puts [text] on the clipboard. False when another program is using it, which happens on a computer. */
expect suspend fun Clipboard.setText(text: String): Boolean

/** The text on the clipboard, or null when it holds none or can't be read. */
expect suspend fun Clipboard.text(): String?
