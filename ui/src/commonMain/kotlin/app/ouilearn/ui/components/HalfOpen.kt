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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Whether the phone has stood half open for [HALF_OPEN_MS], and not only passed through while it was
 * opened or closed. For a platform where each page is a view of its own and reads the fold for
 * itself: the app has one of these, so a page opened on a phone that stands splits from the start.
 */
class HalfOpen(private val scope: CoroutineScope) {
    var stands by mutableStateOf(false)
        private set
    private var last: Boolean? = null
    private var waiting: Job? = null

    /** The phone is half open [now], or it isn't. The first word counts at once: the app was opened on it. */
    fun says(now: Boolean) {
        val before = last
        if (now == before) return
        last = now
        waiting?.cancel()
        if (now && before != null) {
            waiting = scope.launch {
                delay(HALF_OPEN_MS)
                stands = true
            }
        } else {
            stands = now
        }
    }
}
