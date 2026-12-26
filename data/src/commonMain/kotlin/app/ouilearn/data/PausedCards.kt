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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Articles
import app.ouilearn.data.db.OuiDatabase

/** A started card that an update paused: its French with its article, and its first [meaning]. */
data class PausedCard(val id: String, val term: String, val meaning: String)

/**
 * The cards the learner had started before an update gave them to the region they don't study. Before
 * 2.1.0 such an update paused them without a word, and a backup from before the update still does.
 * Since 2.1.0 the update itself keeps them going ([DeckInstaller]).
 *
 * Only words on the list in `deck/ids.json` count, so nobody is asked about a word that they knew to be
 * the other region's. Each is asked about once. The answer goes with the offers the learner turned down,
 * which older versions keep and pass over.
 */
class PausedCards internal constructor(private val db: OuiDatabase, private val settings: SettingsRepository, private val saver: Saver, private val deck: DeckRepository) {
    /** What to ask about now, or null. */
    suspend fun offer(): Offer.PausedCards? {
        val ids = waiting()
        if (ids.isEmpty()) return null
        val entries = deck.getAll(ids).values.sortedBy { AnswerChecker.normalize(it.term, accents = false) }
        return Offer.PausedCards(entries.map { PausedCard(it.id, Articles.withArticle(it) ?: it.term, it.en.firstOrNull().orEmpty()) })
    }

    /** They come back in the reviews, with the memory they had. */
    suspend fun review(ids: List<String>) {
        saver.save { db.cards().keepIncluded(ids) }
    }

    /** To call when the learner pauses cards themselves, by a setting or on the page of [only] one: there is nothing to tell them about these. */
    suspend fun pausedByLearner(only: String? = null) {
        val ids = waiting().filter { only == null || it == only }
        if (ids.isNotEmpty()) settings.update { it.copy(declinedOffers = it.declinedOffers + ids.map(Offer.PausedCards::answer)) }
    }

    private suspend fun waiting(): List<String> {
        val now = settings.current()
        if (now.studyOtherRegion) return emptyList()
        val changes = deck.content.idChanges()
        val ids = changes.regional.map(changes.entries::current).filter { Offer.PausedCards.answer(it) !in now.declinedOffers }
        return ids.chunked(DeckRepository.QUERY_CHUNK).flatMap { db.cards().pausedAmong(it, StudyScope(now).regions) }
    }
}
