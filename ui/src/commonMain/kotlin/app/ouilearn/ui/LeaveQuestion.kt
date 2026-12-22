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

package app.ouilearn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

/** What the page in front asks before it is left, for the tabs that stand beside it in the folded sidebar. */
class LeaveQuestion {
    internal var question: (() -> Unit)? = null

    /** Has the page ask, and returns true; false when it has nothing to lose. */
    fun ask(): Boolean {
        val ask = question ?: return false
        ask()
        return true
    }
}

val LocalLeaveQuestion = staticCompositionLocalOf<LeaveQuestion?> { null }

/** While [enabled], a tab that would drop this page calls [ask] instead, which leaves the page itself once the learner agrees. */
@Composable
fun AskBeforeLeaving(enabled: Boolean, ask: () -> Unit) {
    val leaving = LocalLeaveQuestion.current ?: return
    val current by rememberUpdatedState(ask)
    DisposableEffect(leaving, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val question = { current() }
        leaving.question = question
        onDispose { if (leaving.question === question) leaving.question = null }
    }
}
