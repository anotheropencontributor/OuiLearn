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

package app.ouilearn.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Composable
actual fun dynamicColorScheme(dark: Boolean): ColorScheme? = null

@Composable
actual fun systemAnimations(): Boolean = SystemAnimations.on

/**
 * Whether the desktop's own theme is dark, where the app reads it itself. Compose follows Windows and a
 * Mac, but asks a Linux desktop only once, as the app starts.
 */
object SystemDarkTheme {
    var on: Boolean? by mutableStateOf(null)
}

/** Whether the computer is set to show animations. The desktop app reads it, and they are on until it has. */
object SystemAnimations {
    var on: Boolean by mutableStateOf(true)
}
