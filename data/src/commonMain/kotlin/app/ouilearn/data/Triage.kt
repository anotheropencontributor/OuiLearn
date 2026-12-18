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

package app.ouilearn.data

import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag

/** How the learner sorted an easier word: to learn, not sure, already known, or not wanted. */
enum class Sort { Learn, Unsure, Familiar, Ignore }

object Triage {
    /** True while the cards still look exactly as sorting left them, so undoing loses nothing. */
    fun canUndo(cards: List<CardEntity>, sort: Sort): Boolean = cards.isNotEmpty() && cards.all { card ->
        card.reps == 0 && when (sort) {
            Sort.Learn -> card.flag == Flag.None && card.priority > 0
            Sort.Unsure -> card.flag == Flag.Shaky
            Sort.Familiar -> card.flag == Flag.Mastered
            Sort.Ignore -> card.flag == Flag.Ignored
        }
    }
}

/** Something kept outside the database that names entries, and so follows them when their IDs change. */
fun interface RenamesIds {
    fun rename(table: IdTable)
}
