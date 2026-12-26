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

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.SameWord
import app.ouilearn.core.deck.TypedNoun
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.notes.NoteText
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LISTED
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction

/** A card of the learner's [own] and the [deck]'s card that says the same; see [SameWord]. */
data class SameCards(val own: Entry, val deck: Entry)

/** Two cards that [CardJoiner.join] made one, for its Undo. */
class JoinedCards internal constructor(
    val ownId: String,
    val deckId: String,
    internal val entry: EntryEntity,
    internal val ownCards: List<CardEntity>,
    internal val deckBefore: List<CardEntity>,
    internal val deckAfter: List<CardEntity>,
    /** When the own card's reviews were made, which tells them from the deck card's: a restore gives reviews other ids. */
    internal val reviews: List<Pair<Direction, Long>>,
    internal val notes: NoteChange,
    internal val words: Moved<NoteWordEntity>,
    internal val links: Moved<NoteLinkEntity>,
) {
    /** Rows that name the own card: [moved] ones name the deck's now, and [doubled] ones went, as it was named there already. */
    internal class Moved<T>(val moved: List<T>, val doubled: List<T>)
}

/**
 * Makes one card of the learner's own and the deck's card for the same word, when they ask for it. The
 * deck's card goes on with the progress, and what the learner wrote on theirs is kept in the note on it.
 * It stores nothing new: what is left is a card like any other, for backups and for older versions too.
 */
class CardJoiner internal constructor(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val saver: Saver,
    private val kept: KeptLists,
    private val notes: Notes,
) {
    /** Joins them, or returns null, with nothing changed, when one of the two is gone. */
    suspend fun join(cards: SameCards): JoinedCards? {
        val own = cards.own.id
        val deck = cards.deck.id
        require(own.startsWith(DeckRepository.CUSTOM_PREFIX) && !deck.startsWith(DeckRepository.CUSTOM_PREFIX))
        val now = nowMillis()
        var joined: JoinedCards? = null
        return saver.save {
            // Joined already, before the failure: how the two were before is only known from that time.
            joined?.takeIf { db.entries().get(own) == null }?.let { return@save it }
            val done = db.writeTransaction {
                val entry = db.entries().get(own) ?: return@writeTransaction null
                if (db.entries().get(deck) == null) return@writeTransaction null
                val ownCards = db.cards().forEntry(own)
                val before = db.cards().forEntry(deck)
                val reviews = db.reviews().of(own).map { it.direction to it.reviewedAt }
                db.cards().upsertAll(joinedCards(ownCards, before, deck))
                db.cards().deleteFor(listOf(own))
                db.reviews().move(own, deck)
                val words = moved(db.freeNotes().wordsNaming(own), db.freeNotes().wordsNaming(deck)) { it.noteId }
                db.freeNotes().moveWord(own, deck)
                db.freeNotes().deleteWordFromAll(own)
                val links = moved(db.freeNotes().linksTo(ENTRY, own), db.freeNotes().linksTo(ENTRY, deck)) { it.noteId }
                db.freeNotes().moveLinks(ENTRY, own, deck)
                db.freeNotes().deleteLinksTo(ENTRY, own)
                val change = joinNotes(cards.copy(own = decodeEntry(entry.json)), now)
                db.entries().delete(listOf(own))
                JoinedCards(own, deck, entry, ownCards, before, db.cards().forEntry(deck), reviews, change, words, links).also { joined = it }
            }
            kept.clear()
            done
        }
    }

    private fun <T> moved(own: List<T>, deck: List<T>, note: (T) -> String): JoinedCards.Moved<T> {
        val there = deck.mapTo(HashSet(), note)
        return own.partition { note(it) !in there }.let { (moved, doubled) -> JoinedCards.Moved(moved, doubled) }
    }

    /** Puts what the learner wrote on their card into the note on the deck's. */
    private suspend fun joinNotes(cards: SameCards, now: Long): NoteChange {
        val (own, deck) = cards
        val ids = setOf(own.id, deck.id)
        val before = db.readNotes(ids)
        val deletedBefore = db.deletedNotes().filterKeys { it in ids }
        val ownNote = before.onWords[own.id]
        val deckNote = before.onWords[deck.id]
        val text = (listOfNotNull(ownNote?.text) + written(own, deck)).fold(deckNote?.text.orEmpty(), ProgressMerge::note)
        if (ownNote != null) notes.delete(setOf(own.id), now)
        if (text.isNotEmpty() && text != deckNote?.text) {
            val times = listOfNotNull(ownNote?.updatedAt, deckNote?.updatedAt)
            val versions = ownNote?.versions.orEmpty() + deckNote?.versions.orEmpty() + times
            val last = (versions + listOfNotNull(deletedBefore[deck.id])).maxOrNull() ?: 0L
            db.writeNotes(LearnerNotes(mapOf(deck.id to NoteText(text, NoteMerge.timeAfter(last, now), versions))))
        }
        return NoteChange(ids, before, deletedBefore, db.readNotes(ids))
    }

    /**
     * Makes them two again. The learner's card comes back as it was, with its note. The deck's does too,
     * unless it was answered or marked since: then it keeps that, and nothing is lost on either.
     */
    suspend fun undo(joined: JoinedCards) {
        val listening = settings.current().listeningCards
        val own = joined.ownId
        val deck = joined.deckId
        saver.save {
            db.writeTransaction {
                if (db.entries().get(own) != null) return@writeTransaction
                db.entries().upsert(listOf(joined.entry))
                db.cards().upsertAll(joined.ownCards)
                db.cards().insertIfMissing(DeckInstaller.newCards(own, listening))
                val now = db.cards().forEntry(deck)
                // Listening cards can have been turned on meanwhile.
                val (same, added) = now.partition { card -> joined.deckAfter.any { it.direction == card.direction } }
                if (same.toSet() == joined.deckAfter.toSet()) {
                    db.cards().deleteFor(listOf(deck))
                    db.cards().upsertAll(joined.deckBefore + added)
                }
                for ((direction, at) in joined.reviews) db.reviews().moveOne(deck, own, direction, at)
                for (word in joined.words.moved) db.freeNotes().moveWordIn(word.noteId, deck, own)
                db.freeNotes().addWords(joined.words.doubled)
                for (link in joined.links.moved) db.freeNotes().moveLinkIn(link.noteId, ENTRY, deck, own)
                db.freeNotes().addLinks(joined.links.doubled)
                notes.putBack(joined.notes)
            }
            kept.clear()
        }
    }

    internal companion object {
        private val ENTRY = NoteLinkKind.Entry.name

        /**
         * The cards of [deck] once they hold the progress of [own] too. Where both have some, the one
         * answered last goes on, as when the ID of a word changes ([ProgressMerge.card]). The times each
         * was seen and forgotten are added up, since the reviews of both are there. The word stays in
         * study, whatever region or list the deck's card belongs to. It is ignored only if the learner
         * ignored their own and never touched the deck's.
         */
        fun joinedCards(own: List<CardEntity>, deck: List<CardEntity>, id: String): List<CardEntity> {
            val ignored = own.any { it.flag == Flag.Ignored } && deck.none { it.flag != Flag.Ignored && (it.state != CardState.New || it.flag != Flag.None || it.priority > 0) }
            return (deck + own).map { it.direction }.distinct().mapNotNull { direction ->
                val ours = own.firstOrNull { it.direction == direction }
                val theirs = deck.firstOrNull { it.direction == direction }
                val card = when {
                    ours == null -> theirs
                    theirs == null -> ours.copy(entryId = id)
                    else -> ProgressMerge.card(theirs.toBackup(), ours.toBackup()).toEntityOrNull()?.copy(
                        reps = theirs.reps + ours.reps,
                        lapses = theirs.lapses + ours.lapses,
                        introducedAt = listOfNotNull(theirs.introducedAt, ours.introducedAt).minOrNull(),
                    )
                } ?: return@mapNotNull null
                val flag = when {
                    ignored -> Flag.Ignored
                    card.flag != Flag.Ignored -> card.flag
                    else -> listOfNotNull(ours, theirs).map { it.flag }.firstOrNull { it != Flag.Ignored } ?: Flag.None
                }
                card.copy(flag = flag, priority = if (ignored) card.priority else maxOf(card.priority, LISTED))
            }
        }

        /** What the learner's card says that the deck's doesn't: other meanings, its examples, and its notes. */
        fun written(own: Entry, deck: Entry): List<String> = buildList {
            val meanings = SameWord.ownMeanings(own, deck)
            if (meanings.isNotEmpty()) add("${Articles.withArticle(own.copy(term = TypedNoun.read(own.term).word)) ?: own.term} = ${meanings.joinToString("; ")}")
            own.examples.filter { mine -> deck.examples.none { it.fr == mine.fr } }.mapTo(this) { listOf(it.fr, it.en).filter(String::isNotBlank).joinToString("\n") }
            listOfNotNull(own.definition, own.notes).filterTo(this) { it.isNotBlank() }
        }
    }
}
