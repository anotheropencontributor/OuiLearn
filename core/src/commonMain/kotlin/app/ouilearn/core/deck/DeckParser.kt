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

package app.ouilearn.core.deck

import kotlinx.serialization.json.Json

object DeckParser {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun parse(text: String): Deck = json.decodeFromString(Deck.serializer(), text)

    fun parseIndex(text: String): List<DeckFile> = json.decodeFromString(DeckIndex.serializer(), text).decks

    fun parseSituations(text: String): List<Situation> = parseSituationList(text).situations

    fun parseSituationList(text: String): SituationList = json.decodeFromString(SituationList.serializer(), text)

    fun encodeEntry(entry: Entry): String = json.encodeToString(Entry.serializer(), entry)

    fun decodeEntry(text: String): Entry = json.decodeFromString(Entry.serializer(), text)
}
