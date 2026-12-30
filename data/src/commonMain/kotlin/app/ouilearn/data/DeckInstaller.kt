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

import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.EntryTopicEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction

/**
 * Merges a bundled deck into the database without touching progress.
 *
 * Content (`entries`, `entry_topics`) and progress (`cards`, `reviews`) are separate tables joined
 * by the entry id, so installing a new version of a deck only rewrites content:
 * - entries are upserted, so corrected text replaces the old text and keeps the same cards;
 * - cards are only inserted if missing, so existing scheduling state is never reset;
 * - an entry that left the deck is deleted only if the learner never studied, flagged, prioritised
 *   or wrote a note on it;
 * - a word the learner has started stays in their reviews when the update gives it to the region they
 *   don't study.
 */
class DeckInstaller(private val db: OuiDatabase) {

    /**
     * [regions] are those the learner studies, by name. [finish] gets the entries the deck had before, and is
     * saved with it or not at all. In a database made from what a damaged one still held, only the cards
     * were there before, and they stand for their entries.
     */
    suspend fun install(
        deck: Deck,
        now: Long = nowMillis(),
        regions: Collection<String> = Region.entries.map { it.name },
        finish: suspend (before: Set<String>) -> Unit = {},
    ) = db.writeTransaction {
        val before = db.entries().idsInDeck(deck.id).toSet()
        val incoming = deck.entries.map { it.toEntity(deck.id, custom = false, now) }
        // Writing takes most of an update's time, so an entry that is the same, apart from when it was
        // written, stays. An upsert tries to insert first and fails on each entry that is there, which
        // takes far longer than the update after it.
        incoming.chunked(CHUNK).forEach { chunk ->
            val stored = db.entries().getAll(chunk.map { it.id }).associateBy { it.id }
            val changed = chunk.filter { stored[it.id]?.copy(updatedAt = it.updatedAt) != it }
            val (known, new) = changed.partition { it.id in stored }
            if (known.isNotEmpty()) db.entries().update(known)
            if (new.isNotEmpty()) db.entries().upsert(new)
            val left = known.filter { stored.getValue(it.id).region in regions && it.region !in regions }.map { it.id }
            if (left.isNotEmpty()) db.cards().keepIncluded(left)
        }
        val cards = if (before.isEmpty()) incoming.chunked(CHUNK).flatMapTo(HashSet()) { chunk -> db.cards().presentAmong(chunk.map { it.id }) } else emptySet()
        incoming.chunked(CHUNK).forEach { chunk -> db.cards().insertIfMissing(chunk.flatMap { newCards(it.id) }) }

        if (deck.topics.isNotEmpty()) {
            // Only the topics deck lists topics (BundledDeckTest), so its links replace the whole
            // table, and a topic taken out of it leaves no links behind.
            db.topics().clearAll()
            db.topics().insert(deck.topics.flatMap { t -> t.entries.map { EntryTopicEntity(t.id, it) } })
        }

        val removed = before - incoming.map { it.id }.toSet()
        // In chunks, like the inserts above: Android 11 and older allow at most 999 values in one query.
        removed.chunked(CHUNK).forEach { chunk ->
            // A note is progress too: without its entry the learner could no longer see it.
            val kept = db.cards().touchedAmong(chunk).toSet() + db.notes().forEntries(chunk).map { it.entryId }
            val untouched = chunk - kept
            if (untouched.isNotEmpty()) {
                db.cards().deleteFor(untouched)
                db.entries().delete(untouched)
            }
        }
        finish(before.ifEmpty { cards })
    }

    companion object {
        private const val CHUNK = 500

        /**
         * An entry's cards. Its listening card is only made while listening cards are on
         * ([listening]), or later by `CardDao.addListeningCards`, so most databases never hold one.
         */
        fun newCards(entryId: String, listening: Boolean = false) =
            (if (listening) Direction.entries else Direction.entries - Direction.Listening)
                .map { CardEntity(entryId = entryId, direction = it) }
    }
}

fun Entry.toEntity(deck: String, custom: Boolean, now: Long) = EntryEntity(
    id = id,
    deck = deck,
    type = type.name,
    level = level.name,
    term = term,
    gloss = en.firstOrNull().orEmpty(),
    gender = gender?.name,
    region = region.name,
    rank = rank,
    searchText = SearchTexts.of(this),
    json = DeckParser.encodeEntry(this),
    custom = custom,
    updatedAt = now,
    place = place,
)
