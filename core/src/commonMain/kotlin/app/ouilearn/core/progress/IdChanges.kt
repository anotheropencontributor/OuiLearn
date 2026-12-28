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

package app.ouilearn.core.progress

import app.ouilearn.core.deck.Region
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What became of content IDs that are no longer in the app, read from `deck/ids.json`.
 *
 * Progress points at content by ID: cards, reviews, notes and missed genders at entries, lesson
 * scores at lessons, focused topics at topics, chosen decks at decks, finished readings at
 * reading texts, and the links of notes at all of these, situations and mistakes. So once an ID has shipped,
 * it keeps its meaning for good. When content changes, each ID that leaves is either
 * [renamed][IdTable.renamed] to the ID that replaces it, and the app moves the learner's progress
 * there, or [retired][IdTable.retired]: the learner keeps what they studied, and the ID is never
 * used again. `IdRegistryTest` checks this against `tools/known_ids.txt`, the list of every ID
 * that has ever been in the content. docs/DATA.md has the rules.
 */
@Serializable
data class IdChanges(
    val format: Int = FORMAT,
    val decks: IdTable = IdTable(),
    val entries: IdTable = IdTable(),
    val lessons: IdTable = IdTable(),
    val topics: IdTable = IdTable(),
    val readings: IdTable = IdTable(),
    /** Nothing is saved under a grammar point, but the address of its page holds its ID. */
    val points: IdTable = IdTable(),
    /** What Today offers to continue and the learner's notes point at these two. */
    val situations: IdTable = IdTable(),
    val mistakes: IdTable = IdTable(),
    /**
     * Cards that showed one region's learners another word before 2.0.0 (« fin de semaine » as
     * « week-end » in France), each with the card that teaches that word now, by region. The card
     * keeps its ID and its own word. What was learnt under the other word is copied once to that
     * word's card (`CardSplitter` in data). The table is closed: a new pair has two cards from the start.
     */
    val split: Map<String, Map<Region, String>> = emptyMap(),
    /**
     * Cards that taught two phrases (« avoir chaud / avoir froid »), each with the card the second one
     * has now. What was learnt on the old card is copied once to that card (`PairSplitter` in data),
     * which goes by how many of these it has done: a pair is only ever added, at the end.
     */
    val pairs: List<CardPair> = emptyList(),
    /**
     * Cards for every learner that an update gave to one region, sorted. Someone who had started one and
     * doesn't study that region's cards may find it paused, and is asked about it (`PausedCards` in data).
     */
    val regional: List<String> = emptyList(),
) {
    /** Each split card and the card that has the word a learner in [region] saw on it. */
    fun splitFor(region: Region): Map<String, String> =
        split.mapNotNull { (id, byRegion) -> byRegion[region]?.let { entries.current(id) to entries.current(it) } }.toMap()

    /**
     * The [pairs] after the first [done], each as every ID its old card has had and the current ID of the
     * card that has the second phrase.
     */
    fun pairsAfter(done: Int): List<Pair<Set<String>, String>> =
        pairs.drop(done.coerceAtLeast(0)).map { entries.idsOf(it.from) to entries.current(it.to) }

    companion object {
        const val FORMAT = 1
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): IdChanges = json.decodeFromString(serializer(), text)
    }
}

/** A card that taught two phrases, by the ID it had then, and the card that has the second one now. */
@Serializable
data class CardPair(val from: String, val to: String)

@Serializable
data class IdTable(
    /** Old ID to the ID that replaced it. The new ID may itself have been renamed since. */
    val renamed: Map<String, String> = emptyMap(),
    /** IDs that left with nothing to replace them. */
    val retired: List<String> = emptyList(),
) {
    /** The ID that [id] goes by now: the end of its chain of renames, or [id] itself. */
    fun current(id: String): String {
        var at = id
        // A chain can't be longer than the table, so a loop (which IdRegistryTest rejects) still ends.
        repeat(renamed.size) { at = renamed[at] ?: return at }
        return at
    }

    /** [id] and the older IDs that became it. */
    fun idsOf(id: String): Set<String> {
        val all = linkedSetOf(id)
        while (true) if (!all.addAll(renamed.filterValues { it in all }.keys)) return all
    }

    /** Whether [id] has moved, so progress filed under it belongs somewhere else. */
    fun isOld(id: String): Boolean = id in renamed
}
