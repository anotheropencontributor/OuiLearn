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

/**
 * The app's vibrations, the same on every screen: [confirm] for a right answer or a good grade,
 * [reject] for a miss or "Again", [tick] for changing tabs or sorting a word. They follow the
 * learner's Vibration setting, checked by [rememberHaptics] so no screen forgets it.
 */
interface Haptics {
    fun confirm()

    fun reject()

    fun tick()

    fun answer(right: Boolean) = if (right) confirm() else reject()
}

/** [Haptics] for this screen, on when the learner's Vibration setting is. */
@Composable
expect fun rememberHaptics(enabled: Boolean): Haptics
