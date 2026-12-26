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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.StudyRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Makes a word that has no card one of the learner's own cards, first among the new ones, and returns the card's id. */
internal suspend fun addOwnWord(term: String, meaning: String, note: String?, level: Level, deck: DeckRepository, study: StudyRepository): String {
    val entry = Entry(
        id = "",
        type = if (' ' in term.trim()) EntryType.Expression else EntryType.Word,
        term = term,
        en = listOf(meaning),
        level = level,
        notes = note,
    )
    // The card and its place in the new cards are saved together, even if the page closes meanwhile.
    return withContext(NonCancellable) {
        deck.own.save(entry).also { study.prioritise(it) }
    }
}
