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
