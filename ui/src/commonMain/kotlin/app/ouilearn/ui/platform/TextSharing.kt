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

/** Hands a text to another app through the device's share menu. False when that couldn't be done. */
typealias ShareText = (String) -> Boolean

/** The device's share menu, or null on a computer, where a text is copied instead. */
@Composable
expect fun rememberShareText(): ShareText?
