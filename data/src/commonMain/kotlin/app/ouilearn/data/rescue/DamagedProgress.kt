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

package app.ouilearn.data.rescue

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.GenderHistory
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.writeTransaction
import app.ouilearn.data.toEntity

/** Of one kind of thing, how many were [saved] and how many are known to be [lost]. With [unsure], more may be. */
data class Share(val saved: Int, val lost: Int = 0, val unsure: Boolean = false) {
    val isWhole: Boolean get() = lost == 0 && !unsure
}

/** What can be read of a damaged database, for the learner to choose by. */
data class Rescued(
    val answers: Share,
    /** When the last of the answers was given, in milliseconds since 1970. */
    val lastAnswer: Long?,
    /** Words studied or marked. One whose card was worked out again from its answers counts as saved. */
    val words: Share,
    val ownCards: Share,
    /** Notes on words and free ones, texts of the learner's own among them. */
    val notes: Share,
    /** Notes whose end is missing. */
    val cutNotes: Int,
    val lessons: Share,
    val texts: Share,
    /** Whether marks, or places among the new cards, can be missing from words that are here. */
    val marks: Share,
    /** Whether the links of notes and the words added from them are all there. */
    val noteLinksWhole: Boolean,
    /** Whether the counts, days, and lists of the trainers and the routine are all there. */
    val countsWhole: Boolean,
    /** Whether the changes made last can be missing. */
    val latestLost: Boolean,
) {
    val isEmpty: Boolean
        get() = answers.saved == 0 && words.saved == 0 && ownCards.saved == 0 && notes.saved == 0 && lessons.saved == 0 && texts.saved == 0

    val isWhole: Boolean
        get() = listOf(answers, words, ownCards, notes, lessons, texts, marks).all { it.isWhole } && cutNotes == 0 && noteLinksWhole && countsWhole && !latestLost
}

/**
 * The progress in a damaged database, read from the [pages] and checked like that of a backup. All of it is
 * kept here apart from the reviews, of which there can be millions: [writeTo] goes through those once more.
 */
internal class DamagedProgress(pages: Pages, private val fsrs: Fsrs, private val now: Long) {
    private val file = DamagedDatabase(pages)

    private class Rows<T>(val rows: List<T>, val reach: Reach)

    private fun <T : Any> all(table: Table<T>, onCut: (T) -> Unit = {}): Rows<T> {
        val rows = ArrayList<T>()
        return Rows(rows, file.read(table, onCut = onCut) { row, _, _ -> rows += row })
    }

    private val own = LinkedHashMap<String, Entry>()
    private val sentences = HashSet<String>()

    /** Whether the decks of 2.3.0 or later were installed. A card of the learner's own can be written before they are. */
    private var isSincePlaces = false

    /** The cards with progress, and every sentence's: one the learner took out has a card without any. */
    private val cards = LinkedHashMap<Pair<String, Direction>, CardEntity>()
    private val cutNotes = HashSet<String>()
    private val notes = all(Tables.notes) { cutNotes += it.entryId }
    private val freeNotes = all(Tables.freeNotes) { cutNotes += it.id }
    private val noteLinks = all(Tables.noteLinks)
    private val noteWords = all(Tables.noteWords)
    private val lessons = all(Tables.lessonRecords)
    private val lessonMarks = all(Tables.lessonMarks)
    private val gender = all(Tables.genderMissed)
    private val readings = all(Tables.readingsDone)
    private val today = all(Tables.readingsToday)
    private val counts = all(Tables.activityCounts)
    private val routineDays = all(Tables.routineDays)
    private val goalDays = all(Tables.goalDays)
    private val restDays = all(Tables.restDays)

    /** How many of the reviews were read. */
    val reviews: Int

    val account: Rescued

    init {
        var badEntries = 0
        val entries = file.read(Tables.entries, { _, key -> Tables.isOwn(key[0]) }) { entry, _, _ ->
            if (entry.deck == DeckRepository.SENTENCES_DECK) sentences += entry.id
            if (entry.hasPlace && !Tables.isOwn(entry.id)) isSincePlaces = true
            if (entry.json != null && Tables.isOwn(entry.id)) {
                val card = try {
                    DeckParser.decodeEntry(entry.json)
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (card?.id == entry.id) own[entry.id] = card else badEntries++
            }
        }

        val states = Indexed(CardState.New)
        states.isWhole = file.index("index_cards_state") { id, entry -> CardState.entries.firstOrNull { it.name == entry.text(0) }?.let { states.add(id, it) } }
        val dues = Indexed(0L)
        dues.isWhole = file.index("index_cards_due") { id, entry -> entry.long(0)?.takeIf(Tables::isTime)?.let { dues.add(id, it) } }
        val introduced = HashMap<Long, Long>()
        file.index("index_cards_introducedAt") { id, entry -> entry.long(0)?.takeIf(Tables::isTime)?.let { introduced[id] = it } }
        // A word that is reset and started again gets a later time. An earlier one is nearly always another word's: only joining two cards gives one.
        val isAnother = { card: CardEntity, id: Long -> card.introducedAt.let { it != null && (introduced[id] ?: it) < it } }
        val pageOf = HashMap<Pair<String, Direction>, Int>()
        // The last time that a card on each page was answered or marked. The page is from then or later.
        val written = HashMap<Int, Long>()
        val lost = ArrayList<LostCard>()
        val older = HashMap<Pair<String, Direction>, OlderCard>()
        var isOlder = false
        val cardReach = file.read(Tables.cards, { id, key -> lostCard(key, id)?.let { lost += it } != null }, isAnother = isAnother) { card, id, page ->
            if (pageOf.put(card.key, page) != null) return@read
            card.lastReview?.takeIf { it <= now }?.let { written[page] = maxOf(it, written[page] ?: 0) }
            if (card.isTouched || card.entryId in sentences) keep(card)
            if (id == null || !states.differs(id, card.state) && !dues.differs(id, card.due)) return@read
            val state = states.sure(id)
            val due = dues.sure(id)
            isOlder = true
            if (card.state != CardState.New) {
                if (due != card.due) older[card.key] = OlderCard(card, state, due, isNew = state == CardState.New && due == 0L)
            } else if (state != CardState.New && due != 0L) {
                // The row is from before the word was started, and says no more of it than a lost one.
                lost += LostCard(card.entryId, card.direction, before = card, number = id)
                pageOf -= card.key
            }
        }
        isOlder = isOlder || cardReach.isOlder
        for (card in lost) {
            val id = card.number ?: continue
            // After a restore, an index page from before it can have another word's state under this number.
            val isSure = card.before == null || !cardReach.isOlder || states.sure(id) != null && dues.sure(id) != null
            card.due = dues.likely(id)
            card.state = if (isSure) states.likely(id) ?: CardState.Review.takeIf { (card.due ?: 0) > 0 } else null
            card.introducedAt = introduced[id]
        }
        // Where the cards' index is damaged or from earlier too, the answers say which are missing.
        val byKey = lost.associateByTo(HashMap()) { it.entryId to it.direction }
        val answers = HashMap<Pair<String, Direction>, ArrayList<ReviewEntity>>()
        val since = HashMap<Pair<String, Direction>, ArrayList<ReviewEntity>>()
        val earlier = HashSet<Pair<String, Direction>>()
        var last = 0L
        var count = 0
        val reviewReach = file.read(Tables.reviews) { review, _, _ ->
            count++
            // A clock that was ahead for a day says nothing about when the learner was last here.
            if (review.reviewedAt in last..now) last = review.reviewedAt
            val key = review.entryId to review.direction
            val page = pageOf[key]
            if (page == null) {
                if (key in byKey || !cardReach.isNamed || isOlder) answers.getOrPut(key) { ArrayList() } += review
            } else if (isOlder && review.reviewedAt <= now) {
                val card = older[key]
                if (card != null) {
                    if (review.reviewedAt > (card.card.lastReview ?: -1)) card.later += review
                } else if (review.reviewedAt > maxOf(written[page] ?: -1, cards[key]?.lastReview ?: -1)) {
                    since.getOrPut(key) { ArrayList() } += review
                } else {
                    earlier += key
                }
            }
        }
        reviews = count
        for ((key, card) in older) {
            if (card.later.isEmpty()) continue
            // After a restore, the number can be another word's after all, and answers count for more than a reset.
            if (!card.isNew || cardReach.isOlder) keep(card.card.after(card.later, card.state.takeIf { !card.isNew }, card.due.takeIf { !card.isNew }, fsrs))
            else if (key.first in sentences) keep(CardEntity(key.first, key.second))
            else cards -= key
        }
        // The indexes can be from earlier together with the row. The answers are then all that shows it.
        for ((key, later) in since) {
            val card = cards[key]
            if (card != null && card.state != CardState.New) {
                keep(card.after(later, null, null, fsrs))
            } else if (key !in earlier) {
                // A new word with answers from before its page was written has been reset.
                byKey[key] = LostCard(key.first, key.second, before = card ?: CardEntity(key.first, key.second))
                answers[key] = later
            }
        }
        // The answers of a word that the learner made and deleted are still there.
        for (key in answers.keys) if (key !in byKey && (!Tables.isOwn(key.first) || key.first in own)) byKey[key] = LostCard(key.first, key.second)
        // A word that was answered has its answers. One without any has the number of another then.
        if (cardReach.isOlder && reviewReach.isWhole) for ((key, card) in byKey) if (card.introducedAt != null && key !in answers) card.state = null
        val gone = byKey.values.filter { card ->
            val other = Direction.entries.firstNotNullOfOrNull { cards[card.entryId to it] }
            val again = card.rebuilt(answers[card.entryId to card.direction].orEmpty(), other, fsrs, now)
            if (again != null) keep(again)
            again == null && card.started
        }.map { it.entryId }

        val words = cards.values.filter { it.isTouched }.mapTo(HashSet()) { it.entryId }
        val isOlderElsewhere = listOf(
            entries, notes.reach, freeNotes.reach, noteLinks.reach, noteWords.reach, lessons.reach, lessonMarks.reach, gender.reach, readings.reach,
            today.reach, counts.reach, routineDays.reach, goalDays.reach, restDays.reach,
        ).any { it.isOlder }
        account = Rescued(
            answers = Share(count, reviewReach.lost, reviewReach.unsure),
            lastAnswer = last.takeIf { it > 0 },
            words = Share(words.size, gone.filter { it !in words }.distinct().size, cardReach.unsure),
            ownCards = Share(own.size, entries.lost + badEntries, entries.unsure),
            notes = share(notes.rows.count { it.text.isNotBlank() } + freeNotes.rows.count { it.text.isNotBlank() || it.title.isNotBlank() }, notes.reach, freeNotes.reach),
            cutNotes = cutNotes.size,
            lessons = share(lessons.rows.map { it.lessonId }.union(lessonMarks.rows.map { it.lessonId }).size, lessons.reach, lessonMarks.reach),
            texts = share(readings.rows.size, readings.reach),
            marks = Share(0, byKey.values.mapTo(HashSet()) { it.entryId }.size, cardReach.unsure),
            noteLinksWhole = noteLinks.reach.isWhole && noteWords.reach.isWhole,
            countsWhole = listOf(gender.reach, counts.reach, today.reach, routineDays.reach, goalDays.reach, restDays.reach).all { it.isWhole },
            latestLost = pages.logCut || isOlder || reviewReach.isOlder || isOlderElsewhere,
        )
    }

    /**
     * What an index of the cards holds of each row. One that has a page from earlier can name a row twice, and
     * then it can't be told which is right: [likely] is the one that isn't [new], as nearly every card moves on.
     */
    private class Indexed<T : Any>(private val new: T) {
        private val values = HashMap<Long, T>()
        private val twice = HashSet<Long>()

        /** Whether all of the index was read. Otherwise a page that is missing can have what came after [new]. */
        var isWhole = false

        fun add(id: Long, value: T) {
            val before = values[id]
            if (before != null && before != value) twice += id
            if (before == null || value != new) values[id] = value
        }

        fun likely(id: Long): T? = values[id]
        fun sure(id: Long): T? = values[id].takeIf { id !in twice && (it != new || isWhole) }
        fun differs(id: Long, value: T): Boolean = id in twice || values[id].let { it != null && it != value }
    }

    /**
     * A [card] that the indexes have come back at another time, so that its row or the index is from earlier.
     * [state] and [due] are what they hold, null where that isn't sure. A reset leaves the answers, and the card
     * [is new][isNew] again.
     */
    private class OlderCard(val card: CardEntity, val state: CardState?, val due: Long?, val isNew: Boolean) {
        /** The answers given after the row was written, which show that it is the row. */
        val later = ArrayList<ReviewEntity>()
    }

    private fun share(saved: Int, vararg reaches: Reach) = Share(saved, reaches.sumOf { it.lost }, reaches.any { it.unsure })

    private val CardEntity.key get() = entryId to direction

    private val CardEntity.isTouched get() = state != CardState.New || flag != Flag.None || priority != 0

    /** A card of a word the learner made goes with the word, since nothing could show it. */
    private fun keep(card: CardEntity) {
        if (!Tables.isOwn(card.entryId) || card.entryId in own) cards[card.key] = card
    }

    private fun lostCard(key: List<String>, number: Long?): LostCard? = Direction.entries.firstOrNull { it.name == key.getOrNull(1) }?.let { LostCard(key[0], it, number = number) }

    /**
     * Writes it all to the new and empty [database]. The decks, and the cards of the words not started yet, come
     * with the app's next start. Returns how many reviews went in, which is fewer than [reviews] if the
     * damaged file got worse since they were counted.
     */
    suspend fun writeTo(database: OuiDatabase): Int {
        database.writeTransaction {
            own.values.inChunks { some -> database.entries().upsert(some.map { it.toEntity(DeckRepository.CUSTOM_DECK, custom = true, now) }) }
            cards.values.inChunks { database.cards().upsertAll(it) }
            own.keys.inChunks { ids -> database.cards().insertIfMissing(ids.flatMap { DeckInstaller.newCards(it) }) }
            notes.rows.inChunks { database.notes().upsert(it) }
            with(database.freeNotes()) {
                freeNotes.rows.inChunks { upsert(it) }
                noteLinks.rows.inChunks { addLinks(it) }
                noteWords.rows.inChunks { addWords(it) }
                // A note without them doesn't pass for a newer one than a backup's, which can have all of its text.
                file.rows(Tables.noteVersions).filter { it.noteId !in cutNotes }.inChunks { addVersions(it) }
                file.rows(Tables.deletedNotes).inChunks { markDeleted(it) }
            }
            database.progress().replaceLessons(lessons.rows.distinctBy { it.lessonId }, lessonMarks.rows.distinctBy { it.lessonId })
            val missed = gender.rows.sortedWith(compareBy({ it.seq }, { it.entryId })).map { it.entryId }.distinct().takeLast(GenderHistory.MAX)
            database.progress().replaceGenderMissed(with(GenderHistory) { missed.toRows() })
            ActivityProgress.save(database, activity())
        }
        var written = 0
        for (some in file.rows(Tables.reviews).chunked(AT_ONCE)) {
            database.writeTransaction { some.inChunks { database.reviews().insertAll(it) } }
            written += some.size
        }
        return written
    }

    private fun activity(): ActivityProgress.State {
        val state = ActivityProgress.fromCounts(
            counts.rows.associate { it.name to it.value },
            readingsDone = readings.rows.mapTo(LinkedHashSet()) { it.readingId },
            readToday = today.rows.mapTo(LinkedHashSet()) { it.readingId },
            routineDays = routineDays.rows.mapTo(LinkedHashSet()) { it.day },
        )
        // What is done once to the cards of an older version was done to those of this one, unless the database is older.
        val done = !counts.reach.isWhole && file.mayHave(Tables.restDays)
        val doneSincePlaces = !counts.reach.isWhole && isSincePlaces
        return state.copy(
            totals = state.totals.copy(readingDates = readings.rows.mapNotNull { r -> r.doneAt?.let { r.readingId to it } }.toMap()),
            goalDays = goalDays.rows.mapTo(HashSet()) { it.day },
            restDays = restDays.rows.mapTo(HashSet()) { it.day },
            // Days that are missing are worked out again, those of the goal from the reviews.
            goalChecked = if (goalDays.reach.isWhole) state.goalChecked else Long.MIN_VALUE,
            restChecked = if (restDays.reach.isWhole) state.restChecked else Long.MIN_VALUE,
            cardsSplit = state.cardsSplit || done,
            asksRaised = state.asksRaised || done,
            smallWordsKnown = state.smallWordsKnown || doneSincePlaces,
            pairsSplit = if (doneSincePlaces) maxOf(state.pairsSplit, PAIRS_BEFORE_PLACES) else state.pairsSplit,
        )
    }

    private companion object {
        /** Android 11 and older allow at most 999 values in one query. */
        const val CHUNK = 500

        /** How many of `IdChanges.pairs` there were by 2.3.0. */
        const val PAIRS_BEFORE_PLACES = 5

        /** Reviews saved in one transaction. All of them in one would need the room for them twice. */
        const val AT_ONCE = 20_000

        suspend fun <T> Iterable<T>.inChunks(write: suspend (List<T>) -> Unit) = chunked(CHUNK).forEach { write(it) }
        suspend fun <T> Sequence<T>.inChunks(write: suspend (List<T>) -> Unit) = chunked(CHUNK).forEach { write(it) }
    }
}
