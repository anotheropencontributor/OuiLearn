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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable

private object NoHaptics : Haptics {
    override fun confirm() = Unit

    override fun reject() = Unit

    override fun tick() = Unit
}

@Composable
actual fun rememberHaptics(enabled: Boolean): Haptics = NoHaptics
