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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.text.composeAccents
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_DECK
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** A card of the learner's own that [OwnCards.delete] took out. */
class DeletedCard internal constructor(internal val entry: EntryEntity?, internal val cards: List<CardEntity>, internal val note: NoteChange)

/** The cards the learner makes. Their ids start with [CUSTOM_PREFIX]. */
class OwnCards internal constructor(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val saver: Saver,
    private val kept: KeptLists,
    private val notes: Notes,
) {
    suspend fun all(): List<Entry> = withContext(Dispatchers.Default) { db.entries().custom().map { DeckParser.decodeEntry(it.json) } }

    /** The id of the learner's own card spelled [term], if they made one (from a grammar word, say). */
    suspend fun idForTerm(term: String): String? {
        val wanted = composeAccents(term.trim())
        return db.entries().custom().firstOrNull { composeAccents(it.term).equals(wanted, ignoreCase = true) }?.id
    }

    /** Those of [terms] that the learner has a card of their own for. One they ignore doesn't count, so it can be asked for again. */
    suspend fun termsWithCard(terms: Collection<String>): Set<String> {
        fun key(term: String) = composeAccents(term.trim()).lowercase()
        val wanted = terms.map(::key).toSet()
        val own = db.entries().custom()
            .filter { key(it.term) in wanted && db.cards().forEntry(it.id).none { card -> card.flag == Flag.Ignored } }
            .map { key(it.term) }.toSet()
        return terms.filter { key(it) in own }.toSet()
    }

    /**
     * Saves one of the learner's own cards. Its text is kept with each accent joined to its letter, as
     * the decks write it, so it sorts and is found like their words: a word pasted from a PDF on a Mac
     * can come with its accents apart.
     */
    suspend fun save(entry: Entry): String {
        val id = entry.id.ifBlank { CUSTOM_PREFIX + Uuid.random().toString() }
        val saved = written(entry, id)
        val listening = settings.current().listeningCards
        saver.save {
            db.writeTransaction {
                db.entries().upsert(listOf(saved.toEntity(CUSTOM_DECK, custom = true, nowMillis())))
                db.cards().insertIfMissing(DeckInstaller.newCards(id, listening))
            }
            // After the change is saved, so a list built meanwhile can't be kept with the old cards.
            // A card made from a tapped word is found in texts opened from now on.
            kept.clear()
        }
        return id
    }

    /** Deletes a card with its note, and returns what [undelete] needs to put them back. */
    suspend fun delete(id: String): DeletedCard {
        val now = nowMillis()
        return saver.save {
            val deleted = db.writeTransaction {
                DeletedCard(db.entries().get(id), db.cards().forEntry(id), notes.delete(setOf(id), now)).also {
                    db.cards().deleteFor(listOf(id))
                    db.entries().delete(listOf(id))
                }
            }
            kept.clear()
            deleted
        }
    }

    /** Puts back a deleted card as it was. One made again since, from a noun ending say, stays as it is. */
    suspend fun undelete(card: DeletedCard) {
        val entry = card.entry ?: return
        val listening = settings.current().listeningCards
        saver.save {
            db.writeTransaction {
                if (db.entries().get(entry.id) != null) return@writeTransaction
                db.entries().upsert(listOf(entry))
                db.cards().upsertAll(card.cards)
                db.cards().insertIfMissing(DeckInstaller.newCards(entry.id, listening))
                notes.putBack(card.note)
            }
            kept.clear()
        }
    }

    /** [entry] as it is saved with [id]. */
    internal fun written(entry: Entry, id: String): Entry = entry.copy(
        id = id,
        term = composeAccents(entry.term),
        en = entry.en.map(::composeAccents),
        examples = entry.examples.map { it.copy(fr = composeAccents(it.fr), en = composeAccents(it.en)) },
        notes = entry.notes?.let(::composeAccents),
    )

    suspend fun restore(entries: List<Entry>) {
        val custom = entries.filter { it.id.startsWith(CUSTOM_PREFIX) }
        if (custom.isEmpty()) return
        val now = nowMillis()
        db.entries().upsert(custom.map { it.toEntity(CUSTOM_DECK, custom = true, now) })
        db.cards().insertIfMissing(custom.flatMap { DeckInstaller.newCards(it.id) })
        // The backup's settings come in after this, and add the listening cards if they are on.
    }

    /**
     * Brings the search text stored with each of the learner's own cards up to date. It is written when
     * the card is saved, so a version that normalises text another way wouldn't find older cards by it.
     * Bundled cards get theirs again with each deck. Runs on every start, so it only takes the
     * database's write lock when a card needs it.
     */
    suspend fun refreshSearchTexts() = withContext(Dispatchers.IO) {
        if (staleRows().isEmpty()) return@withContext
        // Read again inside the transaction, so a card edited meanwhile isn't put back.
        db.writeTransaction { db.entries().upsert(staleRows()) }
        kept.clear()
    }

    private suspend fun staleRows(): List<EntryEntity> = db.entries().customByPrefix().mapNotNull { row ->
        val current = SearchTexts.of(DeckParser.decodeEntry(row.json))
        if (current == row.searchText) null else row.copy(searchText = current)
    }
}
