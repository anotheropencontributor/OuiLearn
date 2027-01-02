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

import app.ouilearn.core.srs.Fsrs
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.StudyRepository.Session
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import kotlin.random.Random

/**
 * Puts together one session, in the steps of [build] and [newCards]. Each step decides one thing, and gets
 * what the steps before it left.
 *
 * [due] is what waits today. A session of a [topic] has none, since the pause of new cards, a break, and
 * spread reviews don't hold there.
 */
internal class SessionBuilder(
    private val db: OuiDatabase,
    private val settings: Settings,
    private val fsrs: Fsrs,
    private val topic: String?,
    private val mode: StudyMode,
    private val now: Long,
    private val extra: Extra,
    private val due: Due?,
    /** The one direction to ask, of those studied. The cards of the others stay as they are, for another session. */
    private val only: Direction? = null,
) {
    private val day = StudyDay(settings.dayStartHour)
    private val dayStart = day.start(now)
    private val dayEnd = day.end(now)
    private val today = day.dayNumber(now)

    private val scope = StudyScope(settings)
    private val directions = scope.directions
    private val pairs = WordPairs(db)
    private val onBreak = due?.onBreak == true

    suspend fun build(): Session {
        val steps = db.cards().learning(scope, until = dayEnd, dayStart = dayStart, topic = topic)
        // A session of new cards alone leaves them out, but their words are still busy.
        val learning = if (mode == StudyMode.NewOnly) emptyList() else steps.filter(::isAsked)
        // A word in its steps in another direction is busy too.
        val inSteps = if (only == null) learning.ids() else steps.ids()
        val reviews = reviews(inSteps)
        val new = if (mode == StudyMode.ReviewsOnly) NewCards() else newCards(busy = steps.ids() + reviews.ids() + otherReviews(inSteps)).asked()
        return Session(
            cards = learning + AfterBreak.order(reviews, interleave(new.cards, new.easier), firstCards(learning.size)),
            easier = new.easier.ids(),
            inBatches = onBreak && due?.spread == null,
        )
    }

    private fun isAsked(card: CardEntity) = only == null || card.direction == only

    /** The words with a review in a direction left out of this session. A new card doesn't take their place, as it wouldn't in the whole one. */
    private suspend fun otherReviews(inSteps: Set<String>): Set<String> = if (only == null) emptySet() else reviews(inSteps, only = null).ids()

    /**
     * The day's reviews besides the words [inSteps], one direction of a word per day: « chat » just before
     * "cat" would give the answer away. The query skips a card whose other direction was already studied today,
     * and distinctBy keeps one of the directions that are due together. The other ones come up on a later day.
     */
    private suspend fun reviews(inSteps: Set<String>, only: Direction? = this.only): List<CardEntity> {
        val places = reviewPlaces()
        if (places == 0) return emptyList()
        // So the query reads up to one card per direction studied for each review left. After a break
        // it reads them all, since the likeliest to be remembered are picked from everything that waits.
        // For one direction too, since the cards of the other are among them.
        val limit = if (onBreak || only != null) NO_LIMIT else places * directions.size + inSteps.size
        val waiting = db.cards().due(scope, until = dayEnd, dayStart = dayStart, limit = limit, topic = topic)
            .filter { it.entryId !in inSteps && (only == null || it.direction == only) }
        if (onBreak) return waiting.shuffled().sortedByDescending { fsrs.retrievability(it.memory(), now) }.distinctBy { it.entryId }.take(places)
        // Over the maximum, the same ones are taken each time. They decide which new cards wait, so another draw could give the
        // session another number of cards than was counted for it.
        return waiting.distinctBy { it.entryId }.shuffled(Random(today)).take(places).shuffled()
    }

    /**
     * How many reviews are left today. Only reviews of graduated cards count against the limit, so the steps of
     * today's new cards and of forgotten cards never crowd out the reviews that are due.
     */
    private suspend fun reviewPlaces(): Int {
        if (mode == StudyMode.NewOnly) return 0
        val done = db.reviews().countGraduatedSince(dayStart, dayEnd)
        return (Spread.mostReviews(settings, due?.spread) - done).coerceAtLeast(0) + extra.reviews.coerceAtLeast(0)
    }

    /** New [cards], and the [easier] words that go between them. */
    private class NewCards(val cards: List<CardEntity> = emptyList(), val easier: List<CardEntity> = emptyList())

    /** The day's new cards are chosen as for the whole session, so asking one direction neither adds to them nor changes their order. */
    private fun NewCards.asked() = if (only == null) this else NewCards(cards.filter(::isAsked), easier.filter(::isAsked))

    /**
     * The new cards of the session. Sentences come off the top, up to their share of the day. The other places go to words
     * asked for, then to easier words up to their share, to the topics put first, and to the usual order. With topics in focus,
     * a beginner's first words take turns with those.
     */
    private suspend fun newCards(busy: Set<String>): NewCards {
        val introduced = db.cards().introducedSince(dayStart, dayEnd)
        val places = newPlaces(introduced)
        if (places == 0) return NewCards()
        val met = pairs.starting(dayStart, dayEnd)
        val easierWords = easierWords(places, introduced)

        val otherPlaces = places - easierWords.places
        val reader = NewCardReader(
            db, settings, scope, dayStart, dayEnd,
            places = otherPlaces, turns = turns(otherPlaces), spare = easierWords.read, busy = busy, met = busy + db.cards().metSince(dayStart, dayEnd),
        )
        val waiting = if (otherPlaces == 0) emptyList() else reader.read(topic)
        val sentences = sentences(reader, waiting, otherPlaces, ofDay = introduced - easierWords.before + otherPlaces)

        val wordPlaces = otherPlaces - sentences.now.size
        val turns = turns(wordPlaces)
        val usual = turns.order(waiting.filter { it.entryId !in sentences.ids })
        val asked = askedFor(usual, wordPlaces, turns)
        val easier = easierNow(easierWords, met, asked.ids())
        val first = firstTopics(reader, turns, wordPlaces - asked.size, besides = asked.ids() + easier.ids())
        val words = words(asked, withFirstWords(reader, first, usual), wordPlaces, turns, met, easier.ids())
        // With no words left, as with a level finished, the day is filled with the sentences that wait.
        return NewCards(interleave(words, sentences.now + sentences.later.take(wordPlaces - words.size)), easier)
    }

    private fun turns(places: Int) = Turns(directions.size, scope.staggered, today, places)

    /** How many new cards are left today after the [introduced] ones. */
    private fun newPlaces(introduced: Int): Int {
        fun left(perDay: Int) = (perDay - introduced).coerceAtLeast(0) + extra.fresh.coerceAtLeast(0)
        return when {
            // A topic session is something the learner asked for, so it gets a few new cards even
            // when the daily allowance is used up, or when new cards are paused.
            topic != null -> maxOf(settings.newPerDay - introduced, TOPIC_SESSION_NEW)
            // Paused cards stay out of the day's session, and a learner who asks for new cards alone has them.
            mode == StudyMode.NewOnly -> left(settings.newPerDay)
            due?.behind == true -> 0
            due?.fewNew == true -> left(AfterBreak.few(settings.newPerDay, settings.dailyGoal))
            else -> left(settings.newPerDay)
        }
    }

    /**
     * Easier words for [places] of today's new cards: more [cards] than that, for the words that wait for
     * another day. [read] is how many words were looked at, and [before] how many came earlier today.
     */
    private class EasierWords(val cards: List<CardEntity> = emptyList(), val places: Int = 0, val read: Int = 0, val before: Int = 0)

    /**
     * Easier words the learner hasn't sorted yet can take a few of today's new-card slots, so
     * they get checked a little at a time instead of in one long sorting session. They leave the slots that words asked for need.
     */
    private suspend fun easierWords(places: Int, introduced: Int): EasierWords {
        if (topic != null || !settings.mixEasierWords) return EasierWords()
        val before = db.cards().introducedBelowSince(dayStart, dayEnd, scope.startLevel)
        val share = minOf(places - neededByAsked(places, ofDay = introduced - before + places), settings.mostEasier(introduced + places, today) - before).coerceAtLeast(0)
        if (share == 0) return EasierWords(before = before)
        val ids = db.cards().untriaged(scope, share * 2, asNewCards = true)
        val byEntry = if (ids.isEmpty()) emptyMap() else db.cards().forEntries(ids).groupBy { it.entryId }
        val cards = ids.mapNotNull { id ->
            // A word is never met first by ear.
            val studied = byEntry[id].orEmpty().filter { it.direction.name in directions && it.direction != Direction.Listening }
            studied.firstOrNull { it.isFirstOfWord } ?: studied.firstOrNull()
        }
        return EasierWords(cards, places = minOf(share, cards.size), read = ids.size, before = before)
    }

    /**
     * How many of the [places] the words asked for and not met yet need, with the sentences and the words that come back between
     * them. None once all of those are met: moving up a level asks for the other direction of hundreds of words.
     */
    private suspend fun neededByAsked(places: Int, ofDay: Int): Int {
        val asked = db.cards().askedFor(directions, dayStart, dayEnd)
        if (asked.unmet == 0) return 0
        val sentences = if (!scope.sentences) 0 else (sentenceShare(ofDay, today, directions.size) - db.cards().introducedSentencesSince(dayStart, dayEnd)).coerceIn(0, asked.sentences)
        val back = if (scope.staggered) minOf(asked.back, asked.unmet * (directions.size - 1), turns(places).forMet) else asked.back
        return minOf(places, sentences + asked.unmet + back)
    }

    /** The easier words that come. One gives way to a word [asked] for that says the same or the opposite. */
    private suspend fun easierNow(words: EasierWords, met: MetWords, asked: Set<String>): List<CardEntity> =
        if (words.places == 0) emptyList() else pairs.apartWithOpposites(words.cards, met + pairs.met(asked)).take(words.places)

    /** The sentences among the new cards: those that come [now], and those that wait for [later]. */
    private class Sentences(val now: List<CardEntity> = emptyList(), val later: List<CardEntity> = emptyList(), val ids: Set<String> = emptySet())

    /**
     * Sentences from lessons and mistakes come with the words asked for, but take at most a third
     * of the day's new cards, so a day of lessons doesn't stall the words for days after it. The
     * rest wait their turn. They come off the top: in the turns of the words they would only use up those
     * of the words not met yet, which sort behind them.
     *
     * [ofDay] is the day's number of new cards without the easier words.
     */
    private suspend fun sentences(reader: NewCardReader, waiting: List<CardEntity>, places: Int, ofDay: Int): Sentences {
        if (topic != null || !scope.sentences) return Sentences()
        val asked = waiting.filter { it.priority > 0 }
        val ids = asked.map { it.entryId }.chunked(QUERY_CHUNK).flatMapTo(HashSet()) { db.entries().sentencesAmong(it) }
        // Words asked for stand before the sentences of their level and of harder ones. With a day's worth of
        // them, the read may have stopped before the sentences, which are of most use soon after their lesson.
        val mayHide = asked.size >= places
        if (ids.isEmpty() && !mayHide) return Sentences()
        val left = sentenceShare(ofDay, today, directions.size) - db.cards().introducedSentencesSince(dayStart, dayEnd)
        val now = left.coerceIn(0, places)
        val read = asked.filter { it.entryId in ids }
        val queued = if (mayHide && read.size < now) (reader.sentences() + read).distinctBy { it.entryId } else read
        return Sentences(queued.take(now), queued.drop(now), queued.ids())
    }

    /**
     * Words the learner added on purpose come first, as the sheet that adds them says, ahead of
     * the topics they chose to start with.
     *
     * A word asked for comes back in its other direction in turn with new ones, like any other. Moving
     * up a level asks for hundreds of these at once, so they get their turns and no more.
     */
    private fun askedFor(usual: List<CardEntity>, places: Int, turns: Turns): List<CardEntity> {
        if (topic != null) return emptyList()
        var met = 0
        return usual.filter { it.priority > 0 && (!turns.staggered || it.isFirstOfWord || met++ < turns.forMet) }.take(places)
    }

    /**
     * The topics to start with fill the rest of today's new cards before anything else, taking turns so
     * each gets a share. Once all their words have been started, the usual order carries on.
     */
    private suspend fun firstTopics(reader: NewCardReader, turns: Turns, places: Int, besides: Set<String>): List<CardEntity> {
        if (topic != null || places <= 0) return emptyList()
        return inTurn(settings.firstTopics.filter { it in settings.topics }.sorted().map { turns.order(reader.read(it)) })
            .filter { it.entryId !in besides }
            .distinctBy { it.entryId }
            .take(places)
    }

    /** The topics put [first] and the [usual] order, with a beginner's first words between them. The learner's own cards stay before those. */
    private suspend fun withFirstWords(reader: NewCardReader, first: List<CardEntity>, usual: List<CardEntity>): List<CardEntity> {
        val greetings = if (topic == null) reader.firstWords() else emptyList()
        val own = if (first.isEmpty()) usual.takeWhile { it.priority > 0 || it.entryId.startsWith(DeckRepository.CUSTOM_PREFIX) } else emptyList()
        return own + inTurn(listOf(greetings, first + usual.drop(own.size)))
    }

    /** The words that come: those [asked] for, then the [others], without the [easier] ones and with pairs on different days. */
    private suspend fun words(
        asked: List<CardEntity>,
        others: List<CardEntity>,
        places: Int,
        turns: Turns,
        met: MetWords,
        easier: Set<String>,
    ): List<CardEntity> {
        val candidates = (asked + others).filter { it.entryId !in easier }.distinctBy { it.entryId }
        val chosen = pairs.apart(
            candidates,
            met + pairs.met(easier),
            asked = asked.ids(),
            starting = asked.filter { !turns.staggered || it.isFirstOfWord }.ids(),
            startedToday = if (asked.isEmpty()) emptySet() else db.cards().askedForAndStartedSince(dayStart, dayEnd).toSet(),
        ).take(places)
        // Those that come back go between the others, so a learner who stops halfway meets new words too.
        return if (asked.any { !it.isFirstOfWord }) turns.order(chosen) else chosen
    }

    /**
     * The first cards that all new ones come within, for a learner back from a break who asked for a few: the
     * daily goal, less those [learning]. Null spreads them over the whole session.
     */
    private fun firstCards(learning: Int): Int? =
        (settings.dailyGoal.coerceAtLeast(1) - learning).coerceAtLeast(0).takeIf { due?.fewNew == true && mode == StudyMode.All }

    companion object {
        /** The new cards of a session on one topic, when fewer are left of the day's. */
        const val TOPIC_SESSION_NEW = 10

        /** Sentence cards take at most one in this many of the day's new cards. */
        const val SENTENCE_SHARE = 3

        /** SQLite reads every row for a negative limit. */
        private const val NO_LIMIT = -1

        private fun List<CardEntity>.ids(): Set<String> = mapTo(LinkedHashSet()) { it.entryId }

        /**
         * How many of [cards] new ones on study day [today] are sentences: one in [SENTENCE_SHARE] at most. With
         * fewer cards than that, a sentence comes every few days, so someone who takes one a day gets words as well.
         * Words not met yet open one day in as many as there are [directions]. With as many directions as the share,
         * those would always be the days of a sentence, so it moves by a day each round.
         */
        fun sentenceShare(cards: Int, today: Long, directions: Int): Int {
            if (cards >= SENTENCE_SHARE) return cards / SENTENCE_SHARE
            val day = if (directions == SENTENCE_SHARE) today + today / SENTENCE_SHARE else today
            return if (day % SENTENCE_SHARE < cards) 1 else 0
        }
    }
}
