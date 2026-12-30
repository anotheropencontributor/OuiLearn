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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.RegionalMeanings
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The French the learner studies, for the order of a card's meanings ([RegionalMeanings]). A whole card gets it as it
 * is decoded. The lists read only the first meaning, a column with the deck's own order, and [first] puts that right.
 */
internal class OwnMeanings(private val db: OuiDatabase, private val settings: SettingsRepository) {
    val regions: Flow<Region> = settings.settings.map { it.region }.distinctUntilChanged()

    suspend fun region(): Region = settings.currentOrDefaults().region

    /** The meaning to show first, by id, for those of [rows] whose stored one is only the other region's. There are about fifty. */
    suspend fun <T> first(rows: List<T>, id: (T) -> String, gloss: (T) -> String): Map<String, String> {
        val region = region()
        val ids = rows.filter { gloss(it).startsWith('(') && RegionalMeanings.isOther(gloss(it), region) }.map(id).filterNot { it.startsWith(CUSTOM_PREFIX) }
        return ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }
            .associate { it.id to RegionalMeanings.ordered(DeckParser.decodeEntry(it.json).en, region).first() }
    }
}
