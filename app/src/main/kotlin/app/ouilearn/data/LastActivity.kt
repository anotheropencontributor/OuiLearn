/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ActivityKind { Gender, Topic, Lesson, Reading, Conjugation }

data class LastActivity(val kind: ActivityKind, val targetId: String? = null)

/** Remembers the most recent practice feature opened so Today can offer a quick resume button. */
class LastActivityStore(context: Context) {
    private val prefs = context.getSharedPreferences("last_activity", Context.MODE_PRIVATE)
    private val _current = MutableStateFlow(read())
    val current: StateFlow<LastActivity?> = _current.asStateFlow()

    fun record(kind: ActivityKind, targetId: String? = null) {
        val next = LastActivity(kind, targetId?.takeIf { it.isNotBlank() })
        prefs.edit()
            .putString(KEY_KIND, next.kind.name)
            .putString(KEY_TARGET, next.targetId)
            .apply()
        _current.value = next
    }

    fun clear() {
        prefs.edit().clear().apply()
        _current.value = null
    }

    private fun read(): LastActivity? {
        val raw = prefs.getString(KEY_KIND, null) ?: return null
        val kind = ActivityKind.entries.firstOrNull { it.name == raw } ?: return null
        return LastActivity(kind, prefs.getString(KEY_TARGET, null)?.takeIf { it.isNotBlank() })
    }

    private companion object {
        const val KEY_KIND = "kind"
        const val KEY_TARGET = "target"
    }
}
