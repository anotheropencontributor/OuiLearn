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
import app.ouilearn.core.progress.IdTable

/**
 * Words missed in the le or la trainer, so the next round brings them back. A word leaves the
 * list once it is answered right. The trainer keeps nothing else: it never touches flashcards.
 */
class GenderHistory(context: Context) {
    private val prefs = context.getSharedPreferences("gender", Context.MODE_PRIVATE)

    fun missed(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().toSet()

    @Synchronized
    fun record(id: String, correct: Boolean) {
        val now = missed()
        val next = if (correct) now - id else now + id
        if (next != now) prefs.edit().putStringSet(KEY, next.toList().takeLast(MAX).toSet()).apply()
    }

    @Synchronized
    fun clear() = prefs.edit().remove(KEY).apply()

    /** Replaces the whole list, for a restore. */
    @Synchronized
    fun replace(ids: Collection<String>) {
        prefs.edit().putStringSet(KEY, ids.toList().takeLast(MAX).toSet()).apply()
    }

    /** Files missed words under the current IDs of renamed entries. */
    @Synchronized
    fun rename(table: IdTable) {
        val ids = missed()
        if (ids.any(table::isOld)) replace(ids.map(table::current).distinct())
    }

    private companion object {
        const val KEY = "missed"
        const val MAX = 200
    }
}
