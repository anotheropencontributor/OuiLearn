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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Until 2.3.0 « je », « avec », and the other small words had no card. A learner who was already above
 * A1 then has known them for long, so their cards are marked known, like a word sorted in **Easier
 * words**, and don't come as thirty new ones. A card the learner has studied, marked, or asked for stays
 * as it is. At A1 they are new cards like any other.
 *
 * It runs once, on the first start after the update. A new app has nobody who knew them before, whatever
 * level setup saves, and leaves it out ([skip]). That it is done is saved with the cards, in one
 * transaction, and in backups. A backup from before 2.3.0 has none of these cards, and then it runs on the
 * learner it restores.
 */
class KnownSmallWords(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val progress: Progress,
    private val study: StudyRepository,
    private val content: ContentRepository,
) {
    suspend fun run(): Unit = withContext(Dispatchers.IO) {
        if (progress.activity.smallWordsKnown()) return@withContext
        val cards = GrammarWords.parse(content.grammarJson()).mapNotNull { it.card }.distinct()
        // They come with a deck update. One that failed is tried again on the next start, and so is this.
        if (db.entries().presentAmong(cards).size < cards.size) return@withContext
        val current = settings.current()
        progress.replacing {
            db.writeTransaction {
                if (current.startLevel > Level.A1) study.markKnownWithin(db.cards().untouchedAmong(cards), current)
                progress.activity.markSmallWordsKnown()
            }
        }
    }

    /** Notes that there is nothing to mark, for a new app. */
    suspend fun skip() = progress.replacing { progress.activity.markSmallWordsKnown() }
}
