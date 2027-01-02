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

import kotlinx.coroutines.flow.StateFlow

/** Opens the app in the background as the learner logs in to their computer. Off unless they turn it on. */
interface StartWithComputer {
    /** Whether it does. Null until that is known, and where this computer has no way to. */
    val on: StateFlow<Boolean?>

    /** Asks the computer, where it can be changed too. */
    suspend fun look()

    /** Turns it on or off. False when the computer doesn't allow it. */
    suspend fun choose(on: Boolean): Boolean
}
