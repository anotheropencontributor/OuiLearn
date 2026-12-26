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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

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

/** The pages with something on them that isn't saved, also those that wait in another tab. The desktop asks about them before it closes. */
object UnsavedPages {
    private val pages = mutableStateSetOf<Any>()

    val any: Boolean get() = pages.isNotEmpty()

    internal fun set(page: Any, unsaved: Boolean) {
        val _ = if (unsaved) pages.add(page) else pages.remove(page)
    }
}

/** Lives as long as its page does, which is longer than the page shows. */
private class UnsavedPage : ViewModel() {
    override fun onCleared() = UnsavedPages.set(this, false)
}

/**
 * For a page that holds something [unsaved]. While it is [inFront], a tab that would drop the page calls
 * [ask] instead, which leaves the page itself once the learner agrees.
 */
@Composable
fun AskBeforeLeaving(unsaved: Boolean, inFront: Boolean, ask: () -> Unit) {
    val leaving = LocalLeaveQuestion.current ?: return
    val page = viewModel { UnsavedPage() }
    SideEffect { UnsavedPages.set(page, unsaved) }
    val enabled = unsaved && inFront
    val current by rememberUpdatedState(ask)
    DisposableEffect(leaving, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val question = { current() }
        leaving.question = question
        onDispose { if (leaving.question === question) leaving.question = null }
    }
}
