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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_DECK
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.LISTED
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlin.uuid.Uuid

/** Where a word already is for the learner: not among their cards, among them, or one they don't want to see. */
enum class WordPlace { New, Among, Ignored }

/** A list that [WordLists.add] added, for its Undo. */
class AddedList internal constructor(
    val noteId: String,
    internal val made: List<EntryEntity>,
    internal val before: List<CardEntity>,
    internal val after: List<CardEntity>,
    internal val note: NoteChange,
)

/** Adds the words of a list to the learner's cards at once, and keeps the list as a note that has them. */
class WordLists internal constructor(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val saver: Saver,
    private val kept: KeptLists,
    private val own: OwnCards,
    private val notes: Notes,
) {
    suspend fun places(ids: Collection<String>): Map<String, WordPlace> = cards(ids).mapValues { (_, cards) -> placeOf(cards) }

    /**
     * Makes cards of those of [words] that have no id yet, and asks for the others that aren't among the
     * learner's cards. A word that is stays as it is. They come before other new cards, but after any the
     * learner asks for one by one. All of it is saved, or nothing.
     */
    suspend fun add(title: String, text: String, words: List<Entry>): AddedList {
        val now = nowMillis()
        val listening = settings.current().listeningCards
        val made = words.filter { it.id.isBlank() }.associateWith { own.written(it, CUSTOM_PREFIX + Uuid.random().toString()) }
        val ids = words.map { (made[it] ?: it).id }.distinct()
        val note = FreeNoteEntity(FREE_NOTE_PREFIX + Uuid.random().toString(), title, text, NoteKind.Pasted.name, now, now)
        val rows = made.values.map { it.toEntity(CUSTOM_DECK, custom = true, now) }
        val newIds = rows.map { it.id }
        var added: AddedList? = null
        return saver.save {
            // Saved already, before the failure: the cards from before are only known from that time.
            added?.takeIf { db.freeNotes().get(note.id) != null }?.let { return@save it }
            val done = db.writeTransaction {
                val before = cards(ids - newIds.toSet())
                db.entries().upsert(rows)
                db.cards().insertIfMissing(newIds.flatMap { DeckInstaller.newCards(it, listening) })
                val asked = before.filterValues { placeOf(it) != WordPlace.Among }.keys
                for (id in newIds + asked) db.cards().prioritise(id, LISTED)
                db.freeNotes().upsert(listOf(note))
                val there = before.keys + newIds
                db.freeNotes().addWords(ids.filter { it in there }.map { NoteWordEntity(note.id, it, now) })
                AddedList(
                    note.id, rows, asked.flatMap { before.getValue(it) }, cards(newIds + asked).values.flatten(),
                    NoteChange(setOf(note.id), LearnerNotes(), emptyMap(), db.readNotes(setOf(note.id))),
                ).also { added = it }
            }
            kept.clear()
            done
        }
    }

    /**
     * Takes [list] back, and returns the ids of the cards that went. A card that was studied or changed
     * since stays, and so does the note if it was written in.
     */
    suspend fun undo(list: AddedList): List<String> =
        saver.save {
            val gone = db.writeTransaction {
                val now = cards(list.after.map { it.entryId }.distinct())
                val same = list.after.groupBy { it.entryId }.filter { (id, cards) -> now[id].orEmpty().toSet() == cards.toSet() }.keys
                val rows = list.made.map { it.id }.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associateBy { it.id }
                val noted = list.made.map { it.id }.chunked(QUERY_CHUNK).flatMap { db.notes().forEntries(it) }.mapTo(HashSet()) { it.entryId }
                val gone = list.made.filter { it.id in same && it.id !in noted && rows[it.id]?.json == it.json }.map { it.id }
                gone.chunked(QUERY_CHUNK).forEach {
                    db.cards().deleteFor(it)
                    db.entries().delete(it)
                }
                db.cards().upsertAll(list.before.filter { it.entryId in same })
                notes.putBack(list.note)
                gone
            }
            kept.clear()
            gone
        }

    private suspend fun cards(ids: Collection<String>): Map<String, List<CardEntity>> =
        ids.chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }.groupBy { it.entryId }

    private fun placeOf(cards: List<CardEntity>): WordPlace = when {
        cards.any { it.flag == Flag.Ignored } -> WordPlace.Ignored
        cards.any { it.priority > 0 || it.state != CardState.New || it.flag != Flag.None } -> WordPlace.Among
        else -> WordPlace.New
    }
}
