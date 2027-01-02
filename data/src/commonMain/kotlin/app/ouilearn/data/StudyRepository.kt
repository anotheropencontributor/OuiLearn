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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.srs.Scheduled
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LevelCount
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.writeTransaction
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

data class Undo(val before: CardEntity, val after: CardEntity, val reviewId: Long)

/** What takes back a mark: every card of the word [id] as it was [before] the mark and as it was left [after] it. */
data class MarkUndo(val id: String, val before: List<CardEntity>, val after: List<CardEntity>)

/** Which slice of today's single FSRS queue to study in a session. */
enum class StudyMode { All, ReviewsOnly, NewOnly }

/**
 * Cards past the day's limits that the learner asked for: [reviews] the daily maximum held back, or
 * [fresh] new cards on top of the day's allowance. They come from the same queue in the same order;
 * nothing is stored, so the next day starts from the usual limits.
 */
data class Extra(val reviews: Int = 0, val fresh: Int = 0) {
    val none get() = reviews <= 0 && fresh <= 0
}

/**
 * What a session holds on a study day besides new cards, the review words [held] back by the daily
 * maximum, and whether new cards are paused because of what waits ([behind]).
 *
 * [onBreak] is true for a learner who is back from a break, until what waits is down to their daily goal
 * ([AfterBreak]); [away] until their first answer since. [fewNew] says that new cards would wait, and that
 * [a few][AfterBreak.few] a day come at the learner's word. [learning] is how many of [count] are in
 * their learning steps. [breakFrom] is the last answer before the break, and [spread] the reviews of a day
 * while the learner has them spread ([Spread]).
 */
data class Due(
    val count: Int,
    val held: Int,
    val behind: Boolean,
    val onBreak: Boolean = false,
    val away: Boolean = false,
    val learning: Int = 0,
    val fewNew: Boolean = false,
    val breakFrom: Long? = null,
    val spread: Int? = null,
) {
    /** Every card that waits, whatever the daily maximum lets through. */
    val waiting: Int get() = count + held

    /**
     * What the app offers at once, with [fresh] new cards to be had: all of it, or after a break as many
     * cards as the daily [goal], unless its reviews are [spread]. Today, the widget, and the reminder all show this number.
     */
    fun offered(goal: Int, fresh: Int): Offered {
        val new = if (behind) 0 else if (fewNew) AfterBreak.few(fresh, goal) else fresh
        return if (onBreak && spread == null) AfterBreak.batch(learning, count - learning, new, goal, fewNew) else Offered(count, new)
    }
}

/** Cards offered at once: [due] to review and [fresh] new ones. */
data class Offered(val due: Int, val fresh: Int) {
    val cards: Int get() = due + fresh
}

/** Cards in their learning steps today whose step isn't over yet, and when the next one is. */
data class StepsWaiting(val count: Int = 0, val nextAt: Long? = null)

/** The level to offer next, with the share of the words of [from] that the learner has started. */
data class NextLevel(val from: Level, val to: Level, val percent: Int)

/** An easier level the learner seems to know, with how many of its words are still to check. */
data class KnownLevel(val level: Level, val left: Int)

/** Something the app suggests once, when the learner's progress calls for it. */
sealed interface Offer {
    /** Tells it from the others, and is kept in [Settings.declinedOffers]. Stored, so never change how one is written. */
    val key: String

    /** What is kept there when the learner says no, or has marked the words they know. */
    val answers: List<String> get() = listOf(key)

    data class HigherLevel(val next: NextLevel) : Offer {
        override val key get() = key(next.to)

        companion object {
            fun key(to: Level) = "level-${to.name}"
        }
    }

    data class KnownWords(val known: KnownLevel) : Offer {
        override val key get() = "known-${known.level.name}"
    }

    /** Cards the learner had started, paused by an update that gave them to the other region. Each is asked about once. */
    data class PausedCards(val cards: List<PausedCard>) : Offer {
        override val key get() = "paused"
        override val answers get() = cards.map { answer(it.id) }

        companion object {
            fun answer(id: String) = "paused-$id"
        }
    }
}

/** The scheduler as [settings] have it. */
internal fun schedulerFor(settings: Settings): Fsrs {
    val retention = settings.desiredRetention.toDouble().coerceIn(0.7, 0.99)
    val day = StudyDay(settings.dayStartHour)
    return Fsrs(
        desiredRetention = retention,
        elapsedDays = { from, to ->
            when {
                // An answer from while the clock had lost its date is no older than the app. Taken for
                // years ago, a word just learned would look as if it had been remembered all that time.
                from < LookUps.CLOCK_LOST && to >= LookUps.CLOCK_LOST -> 1.0
                settings.studyDayIntervals -> (day.dayNumber(to) - day.dayNumber(from)).toDouble()
                else -> (to - from) / StudyRepository.DAY_MILLIS
            }
        },
        dueAfter = day::after,
    )
}

/**
 * The day's queue and the answers to it. Every change goes through [saver], so one that can't be
 * saved is kept and tried again rather than lost.
 */
class StudyRepository(private val db: OuiDatabase, private val saver: Saver = Saver.Once) {

    fun scheduler(settings: Settings): Fsrs = schedulerFor(settings)

    suspend fun buildQueue(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
    ): List<CardEntity> = buildSession(settings, topic, mode, now, extra).cards

    /**
     * Today's cards in order, and which of them are easier words mixed in from below the learner's level.
     * [inBatches] says that they are more than the app offers at once, for a learner back from a break ([Due.offered]).
     */
    data class Session(val cards: List<CardEntity>, val easier: Set<String>, val inBatches: Boolean = false)

    /**
     * The cards to study at [now]: all of today's, or those of one [topic], and only reviews or new cards in
     * some [mode]s. With [only], they are those of the whole session in that direction. [SessionBuilder] has the rules.
     */
    suspend fun buildSession(
        settings: Settings,
        topic: String? = null,
        mode: StudyMode = StudyMode.All,
        now: Long = nowMillis(),
        extra: Extra = Extra(),
        only: Direction? = null,
    ): Session {
        val due = if (topic == null) observeDue(settings, now).first() else null
        return SessionBuilder(db, settings, scheduler(settings), topic, mode, now, extra, due, only).build()
    }

    /** How many cards the day's [mode] session shows at first when it asks [only] one direction, or all those studied for null. */
    suspend fun sessionSize(settings: Settings, only: Direction?, mode: StudyMode = StudyMode.All, now: Long = nowMillis()): Int {
        if (only != null && only !in settings.studyDirections) return 0
        val session = buildSession(settings, mode = mode, now = now, only = only)
        // Reviews or new cards alone aren't offered in batches.
        return if (session.inBatches && mode == StudyMode.All) minOf(session.cards.size, settings.dailyGoal) else session.cards.size
    }

    /**
     * Whether English → French still waits for a first day in French, as it does for someone who has just begun: each
     * word's French comes first, none was ever asked from English, and the day has none to ask.
     */
    suspend fun englishWaits(settings: Settings, now: Long = nowMillis()): Boolean =
        StudyScope(settings).staggered && !db.cards().answered(Direction.Production) && sessionSize(settings, Direction.Production, now = now) == 0

    /**
     * Cards for practising known words freely in one [direction], one the learner has turned off included: up to
     * [PRACTICE_WORDS], without the words that still come up today and those answered in the last ten
     * minutes. As in [practiceSession], nothing is written.
     */
    suspend fun practiceDirection(settings: Settings, direction: Direction, now: Long = nowMillis()): List<CardEntity> {
        val day = StudyDay(settings.dayStartHour)
        // The query leaves out the words with a review or a step today. A known word can also have a new card today, its first in
        // that direction. After a session in a single direction the rest of the day goes further down the list of new cards, and
        // expressions can move up in it, so three times as many as are left are looked at. Easier words and sentences would only
        // take places from the words to look for. A session of new cards alone can have others than the whole one, since it isn't
        // paused and doesn't keep words apart from those to review.
        val left = (settings.newPerDay - db.cards().introducedSince(day.start(now), day.end(now))).coerceAtLeast(0)
        val wordsAlone = settings.copy(mixEasierWords = false, lessonCards = false)
        suspend fun coming(mode: StudyMode) = buildSession(wordsAlone, mode = mode, now = now, extra = Extra(fresh = 2 * left)).cards
        val words = (coming(StudyMode.All) + coming(StudyMode.NewOnly)).mapTo(HashSet()) { it.entryId }
        return db.cards().practiceKnown(
            StudyScope(settings), direction,
            justSince = now - JUST_ANSWERED_MS, dayStart = day.start(now), until = day.end(now), limit = PRACTICE_WORDS + words.size,
        ).filter { it.entryId !in words }.take(PRACTICE_WORDS)
    }

    /**
     * Cards for practising [topic] freely: up to [PRACTICE_WORDS] of its words, one direction each,
     * started words before new ones. A word not started comes in the direction it would be met in: in French first
     * unless the learner chose otherwise, and never by ear. Nothing here or in the session is written to the database.
     */
    suspend fun practiceSession(settings: Settings, topic: String): List<CardEntity> {
        val scope = StudyScope(settings)
        val cards = db.cards().practice(scope, topic, limit = PRACTICE_WORDS * scope.directions.size).distinctBy { it.entryId }.take(PRACTICE_WORDS)
        val unmet = db.cards().forEntries(cards.filter { it.state == CardState.New }.map { it.entryId })
            .filter { it.direction in settings.studyDirections }.groupBy { it.entryId }
        return cards.map { card -> unmet[card.entryId]?.toMeet(scope) ?: card }
    }

    /**
     * Cards for practising [words] freely, such as those that keep slipping or those of a list, shuffled. Each comes in
     * the direction forgotten most, and one not started in the direction it would be met in, as in [practiceSession].
     * Nothing is written here either.
     */
    suspend fun practiceWords(settings: Settings, words: List<String>): List<CardEntity> {
        val scope = StudyScope(settings)
        return words.distinct().chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }
            .filter { it.flag != Flag.Ignored && it.direction in settings.studyDirections }
            .groupBy { it.entryId }.values
            .map { cards -> if (cards.all { it.state == CardState.New }) cards.toMeet(scope) else cards.maxWith(compareBy({ it.lapses }, { it.state != CardState.New })) }
            .shuffled()
    }

    /** The one of these cards of a word not started yet that free practice asks: never by ear, unless there is no other. */
    private fun List<CardEntity>.toMeet(scope: StudyScope): CardEntity {
        val ways = filter { it.direction != Direction.Listening }
        return (if (scope.staggered) ways.firstOrNull { it.isFirstOfWord } else ways.randomOrNull()) ?: first()
    }

    /**
     * How many cards [buildQueue] would show besides new ones, by the same rules: every card in its
     * learning steps, then one direction per word, up to what is left of the daily review limit.
     */
    fun observeDueCount(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        observeDue(settings, now).map { it.count }

    /**
     * [observeDueCount], [observeReviewsHeld], and [observeBehind] from one read of the database. Today,
     * the widget, and the reminder use it, so the number they show is the number a session holds.
     */
    fun observeDue(settings: Settings, now: Long = nowMillis()): Flow<Due> = combine(
        StudyDay(settings.dayStartHour).let { day -> db.cards().observeLearningCount(StudyScope(settings), until = day.end(now), dayStart = day.start(now)) },
        observeReviewLoad(settings, now),
        observeReturn(settings, now),
    ) { learning, reviews, back ->
        // The words due and those done add up to the same all day. Once they fit in one day the spread is over, and the break with it.
        val chosen = Spread.chosen(settings, back.from)
        val spread = chosen?.takeIf { reviews.words + reviews.graduated > it }
        val onBreak = if (chosen != null) spread != null else AfterBreak.holds(learning + reviews.words, settings.dailyGoal, back.noted, back.away)
        val shown = minOf(reviews.words, (Spread.mostReviews(settings, spread) - reviews.graduated).coerceAtLeast(0))
        val held = reviews.words - shown
        val wait = spread != null || settings.pauseNewWhenBehind && held > 0 || onBreak && AfterBreak.newWait(settings, back.away)
        val asked = onBreak && AfterBreak.newWordsBack(settings, back.away)
        Due(
            count = learning + shown,
            held = held,
            behind = wait && !asked,
            fewNew = wait && asked,
            onBreak = onBreak,
            away = back.away,
            learning = learning,
            breakFrom = back.from.takeIf { onBreak },
            spread = spread,
        )
    }

    /**
     * Whether a learner is still [away], with no answer since a break, and whether a break that was [noted]
     * is one. [from] is the last answer before the break they are back from.
     */
    private data class Return(val away: Boolean, val noted: Boolean, val from: Long?)

    /**
     * Where the learner stands on the study day of [now]. A noted break counts once an answer has followed
     * it. Without one, and with the last answer recent, it was noted by a clock that was ahead.
     */
    private fun observeReturn(settings: Settings, now: Long): Flow<Return> {
        val day = StudyDay(settings.dayStartHour)
        val noted = settings.afterBreak
        return db.reviews().observeLast(before = day.end(now)).map { last ->
            val away = last != null && AfterBreak.away(day.dayNumber(now) - day.dayNumber(last))
            val holds = noted != null && last != null && (away || last > noted)
            Return(away, holds, from = if (away) last else noted.takeIf { holds })
        }.distinctUntilChanged()
    }

    /**
     * Where the learner stands after a break ([Due.onBreak]), and null when they aren't back from one.
     * What waits is only counted when it can matter, so that following this costs next to nothing for
     * everyone else.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeBreak(settings: Settings, now: Long): Flow<OnBreak?> =
        observeReturn(settings, now)
            .flatMapLatest { if (it.away || it.noted) observeDue(settings, now).map { due -> if (due.onBreak) OnBreak(due.away, due.spread != null) else null } else flowOf(null) }
            .distinctUntilChanged()

    internal data class OnBreak(val away: Boolean, val spread: Boolean)

    /** The study days since the first answer after the break that [settings] have noted, or null before it. */
    suspend fun daysBack(settings: Settings, now: Long = nowMillis()): Long? {
        val day = StudyDay(settings.dayStartHour)
        val since = settings.afterBreak?.let { db.reviews().firstAfter(it) } ?: return null
        return day.dayNumber(now) - day.dayNumber(since)
    }

    /** Whether the learner was away between the answer at [last] and the next one. */
    suspend fun isBreakAfter(settings: Settings, last: Long): Boolean {
        val day = StudyDay(settings.dayStartHour)
        val next = db.reviews().firstAfter(last) ?: return false
        return AfterBreak.away(day.dayNumber(next) - day.dayNumber(last))
    }

    /** The new cards of the study day of [now] ([AfterBreak.newPerDay]). */
    fun observeNewPerDay(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        if (settings.spreadPerDay == null && !AfterBreak.newWait(settings, away = false)) flowOf(settings.newPerDay.coerceAtLeast(0))
        else observeBreak(settings, now).map { AfterBreak.newPerDay(settings, onBreak = it != null, away = it?.away == true, spread = it?.spread == true) }

    /**
     * How many words a session could start on the study day of [now], by the same rules as [buildSession],
     * counted up to [limit]. With [besideReviews] it is a session that has the day's reviews too.
     */
    fun observeFreshCount(settings: Settings, now: Long, limit: Int, besideReviews: Boolean): Flow<Int> {
        val day = StudyDay(settings.dayStartHour)
        return db.cards().observeFreshCount(StudyScope(settings), day.start(now), day.end(now), limit, besideReviews)
    }

    /** When the last answer by the end of the study day of [now] was given, or null when there is none. */
    suspend fun lastAnswer(settings: Settings, now: Long = nowMillis()): Long? = db.reviews().last(before = StudyDay(settings.dayStartHour).end(now))

    /** The last study day before that of [now] with an answer, or null when there is none. */
    suspend fun lastStudied(settings: Settings, now: Long = nowMillis()): StudiedDay? {
        val day = StudyDay(settings.dayStartHour)
        val last = db.reviews().last(before = day.start(now)) ?: return null
        return StudiedDay(
            daysAgo = (day.dayNumber(now) - day.dayNumber(last)).toInt(),
            cards = db.reviews().countSince(day.start(last), day.end(last)),
        )
    }

    /**
     * How many review words are due today beyond what the daily maximum lets through. A learner who
     * has done the day's reviews can ask for them with [Extra.reviews].
     */
    fun observeReviewsHeld(settings: Settings, now: Long = nowMillis()): Flow<Int> =
        observeDue(settings, now).map { it.held }

    /** The review [words] due today, and how many reviews of [graduated] cards the day has had. */
    private class ReviewLoad(val words: Int, val graduated: Int)

    private fun observeReviewLoad(settings: Settings, now: Long): Flow<ReviewLoad> {
        val day = StudyDay(settings.dayStartHour)
        val dayStart = day.start(now)
        return combine(
            db.cards().observeDueWordCount(StudyScope(settings), until = day.end(now), dayStart = dayStart),
            db.reviews().observeGraduatedSince(dayStart, day.end(now)),
            ::ReviewLoad,
        )
    }

    /**
     * Of the cards [observeDueCount] counts, those in a learning step that isn't over yet. It emits
     * again as each step ends, so a screen can say "ready" only for cards a session would show at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeStepsWaiting(settings: Settings, now: Long = nowMillis(), clock: () -> Long = { nowMillis() }): Flow<StepsWaiting> {
        val day = StudyDay(settings.dayStartHour)
        return db.cards().observeLearningDue(StudyScope(settings), until = day.end(now), dayStart = day.start(now)).transformLatest { dues ->
            while (true) {
                val at = clock()
                val later = dues.filter { it > at }
                emit(StepsWaiting(later.size, later.firstOrNull()))
                val next = later.firstOrNull() ?: break
                // A delay stops counting while the device sleeps, so it is kept short and the clock read again.
                delay((next - at + STEP_SLACK_MS).coerceAtMost(STEP_CHECK_MS))
            }
        }.distinctUntilChanged()
    }

    fun preview(card: CardEntity, settings: Settings, now: Long = nowMillis()): Map<Rating, Scheduled> =
        scheduler(settings).preview(card.memory(), now, seed(card))

    /**
     * True when new cards are paused: [Settings.pauseNewWhenBehind] is on, and more review words are
     * due today than the daily review limit leaves room for, or the learner is back from a break and
     * wants new words to wait ([Settings.newWaitAfterBreak]). They wait too while reviews are spread ([Spread]).
     */
    fun observeBehind(settings: Settings, now: Long = nowMillis()): Flow<Boolean> =
        if (!settings.pauseNewWhenBehind && settings.spreadPerDay == null) flowOf(false) else observeDue(settings, now).map { it.behind }

    /**
     * Waits until the answers given so far are saved. A session made before that would hold the same
     * cards again as they were, and count a second answer to each.
     */
    suspend fun settle() = saver.save { }

    /**
     * Saves an answer to [card], and returns the card after it with what takes the answer back. The
     * answer goes to the card as it is stored by then: a mark or a reset made before it can still have
     * been waiting to be saved when the screen read [card]. Nothing is saved for a card deleted since.
     */
    suspend fun grade(
        card: CardEntity,
        rating: Rating,
        settings: Settings,
        durationMs: Long,
        now: Long = nowMillis(),
    ): Pair<CardEntity, Undo> {
        var undo = Undo(before = card, after = card, reviewId = 0L)
        // Progress writes finish even when the screen that asked for them closes: grading the last
        // card and leaving at once would otherwise roll the review back.
        saver.save { again ->
            db.writeTransaction {
                // A failure can come after the answer went in, and the same answer must not count twice.
                if (again && db.reviews().idOf(card.entryId, card.direction, now) == undo.reviewId) return@writeTransaction
                val stored = db.cards().forEntry(card.entryId).firstOrNull { it.direction == card.direction } ?: return@writeTransaction
                undo = answer(stored, rating, settings, durationMs, now)
            }
        }
        return undo.after to undo
    }

    private suspend fun answer(card: CardEntity, rating: Rating, settings: Settings, durationMs: Long, now: Long): Undo {
        val result = scheduler(settings).review(card.memory(), rating, now, seed = seed(card))
        var updated = answered(card, result.memory, rating)
        // Only a card seen for the first time uses up one of today's new cards. A word sorted as
        // shaky or mastered was never introduced, and its later reviews are ordinary reviews.
        if (card.introducedAt == null && card.state == CardState.New) updated = updated.copy(introducedAt = now)
        // An easier word the learner didn't know after all is learned like any other: its other
        // direction, which would come after every harder word, follows in the next days.
        val gap = rating == Rating.Again && card.state == CardState.New && card.direction == Direction.Recognition && card.priority == 0 &&
            db.entries().levelOf(card.entryId).orEmpty().let { it.isNotEmpty() && it < settings.startLevel.name }
        if (gap) {
            updated = updated.copy(priority = ASKED)
            db.cards().setPriority(card.entryId, ASKED)
        }
        db.cards().upsert(updated)
        val reviewId = db.reviews().insert(
            ReviewEntity(
                entryId = card.entryId,
                direction = card.direction,
                reviewedAt = now,
                rating = rating.grade,
                stateBefore = card.state,
                intervalMinutes = result.interval.inWholeMinutes,
                durationMs = durationMs.coerceIn(0, MAX_COUNTED_MS),
            ),
        )
        return Undo(before = card, after = updated, reviewId)
    }

    /** Whether the word of [card], one of [all] its cards, was answered in another direction today and later than [card] was. */
    suspend fun answeredOtherWay(card: CardEntity, all: List<CardEntity>, settings: Settings, now: Long = nowMillis()): Boolean {
        val last = card.lastReview ?: 0
        val day = StudyDay(settings.dayStartHour)
        val since = day.start(now)
        if (all.none { it.direction != card.direction && (it.lastReview ?: 0).let { other -> other > last && other >= since } }) return false
        return db.reviews().answeredOtherWay(card.entryId, card.direction, after = last, since = since, until = day.end(now))
    }

    /**
     * Takes an answer back. False, with nothing changed, when the card is no longer as the answer
     * left it: marked, reset, deleted or answered somewhere else since, which this would lose.
     */
    suspend fun undo(undo: Undo): Boolean = saver.save { again ->
        db.writeTransaction {
            val current = db.cards().forEntry(undo.after.entryId).firstOrNull { it.direction == undo.after.direction }
            // Taken back already, before the failure: a "no" would take back the answer before it as well.
            if (again && current == undo.before) return@writeTransaction true
            if (current != undo.after) return@writeTransaction false
            if (undo.after.priority != undo.before.priority) db.cards().setPriority(undo.before.entryId, undo.before.priority)
            db.cards().upsert(undo.before)
            // By its time: a restore since gives the reviews other ids.
            undo.after.lastReview?.let { db.reviews().idOf(undo.after.entryId, undo.after.direction, it) }?.let { db.reviews().delete(it) }
            true
        }
    }

    suspend fun setFlag(entryId: String, flag: Flag, settings: Settings, now: Long = nowMillis()) =
        setFlagAll(listOf(entryId), flag, settings, now)

    /** [setFlag] for a study session, which can take the mark back. */
    suspend fun mark(entryId: String, flag: Flag, settings: Settings, now: Long = nowMillis()): MarkUndo {
        val fsrs = scheduler(settings)
        var undo = MarkUndo(entryId, emptyList(), emptyList())
        saver.save { again ->
            db.writeTransaction {
                val before = db.cards().forEntry(entryId)
                // A failure can come after the mark went in, and [before] would then be the marked cards.
                if (again && before == undo.after) return@writeTransaction
                flagCards(entryId, flag, fsrs, now)
                undo = MarkUndo(entryId, before, after = db.cards().forEntry(entryId))
            }
        }
        return undo
    }

    /**
     * Takes a mark back: all the word's cards are as they were before it. False, with nothing changed, when
     * one of them is no longer as the mark left it, as for an answer. A listening card the word was given
     * since, with the mark on it, gets the flag it would have had without.
     */
    suspend fun undoMark(undo: MarkUndo): Boolean = saver.save { again ->
        db.writeTransaction {
            if (undo.before.isEmpty()) return@writeTransaction false
            val current = db.cards().forEntry(undo.id)
            val (marked, added) = current.partition { card -> undo.before.any { it.direction == card.direction } }
            val flag = undo.before.firstOrNull { it.direction == Direction.Recognition }?.flag?.takeIf { it != Flag.Shaky } ?: Flag.None
            val restored = undo.before + added.map { it.copy(flag = flag) }
            if (again && current.toSet() == restored.toSet()) return@writeTransaction true
            if (marked != undo.after || added.any { it.state != CardState.New }) return@writeTransaction false
            db.cards().upsertAll(restored)
            true
        }
    }

    /**
     * [setFlag] for many words in one transaction, so every open list is worked out again once
     * instead of once for each word.
     */
    suspend fun setFlagAll(entryIds: Collection<String>, flag: Flag, settings: Settings, now: Long = nowMillis()) {
        if (entryIds.isEmpty()) return
        val fsrs = scheduler(settings)
        saver.save {
            db.writeTransaction {
                for (entryId in entryIds) flagCards(entryId, flag, fsrs, now)
            }
        }
    }

    /** Marks [entryIds] known in the transaction under way. It doesn't go through [saver], which that transaction would hold up for good. */
    internal suspend fun markKnownWithin(entryIds: Collection<String>, settings: Settings, now: Long = nowMillis()) {
        val fsrs = scheduler(settings)
        for (entryId in entryIds) flagCards(entryId, Flag.Mastered, fsrs, now)
    }

    private suspend fun flagCards(entryId: String, flag: Flag, fsrs: Fsrs, now: Long) {
        val cards = db.cards().forEntry(entryId)
        val updated = cards.map { card ->
            when (flag) {
                Flag.Mastered -> card.withMemory(
                    Memory(
                        state = CardState.Review,
                        stability = maxOf(card.stability, MASTERED_STABILITY),
                        difficulty = if (card.state == CardState.New) 2.0 else card.difficulty,
                        due = fsrs.dueIn(daysUntilKnownReturns(card, fsrs), now),
                        lastReview = now,
                        reps = card.reps,
                        lapses = card.lapses,
                    ),
                ).copy(flag = flag)
                // The word is heard once it has settled, so a listening card not started yet waits for that without a mark.
                Flag.Shaky -> if (card.direction == Direction.Listening && card.state == CardState.New) {
                    card.copy(flag = Flag.None)
                } else if (card.state == CardState.New || card.stability > SHAKY_STABILITY) {
                    card.withMemory(
                        Memory(
                            state = CardState.Review,
                            stability = SHAKY_STABILITY,
                            difficulty = if (card.state == CardState.New) 6.0 else maxOf(card.difficulty, 6.0),
                            // Spread over the next three days, so a long sorting session doesn't fill one day.
                            due = fsrs.dueIn(Random(seed(card)).nextInt(1, SHAKY_SPREAD_DAYS + 1), now),
                            lastReview = now,
                            reps = card.reps,
                            lapses = card.lapses,
                        ),
                    ).copy(flag = flag)
                } else {
                    card.copy(flag = flag)
                }
                Flag.Ignored, Flag.None -> card.copy(flag = flag)
            }
        }
        db.cards().upsertAll(updated)
    }

    /**
     * The days until a card marked as known comes back. Fuzz alone brings a level marked in one evening back
     * within three weeks of half a year later, thousands of cards at once. So one that was never answered,
     * whose interval is a guess anyway, can wait up to [MASTERED_SPREAD] times as long. Someone who asks for a low
     * retention has an interval of years already, which is then the longest wait instead of being made longer.
     */
    private fun daysUntilKnownReturns(card: CardEntity, fsrs: Fsrs): Int {
        val days = fsrs.fuzzedIntervalDays(maxOf(card.stability, MASTERED_STABILITY), seed(card))
        if (card.reps > 0) return days
        val soonest = minOf(days, MASTERED_STABILITY.roundToInt())
        return Random(seed(card)).nextInt(soonest, maxOf(days, soonest * MASTERED_SPREAD) + 1)
    }

    /**
     * The learner asks to study a word: it comes first among new cards. A word they had ignored comes
     * back, since every button that calls this says it adds the word to their cards.
     */
    suspend fun prioritise(entryId: String) = saver.save { db.cards().prioritise(entryId) }

    /** [prioritise] for many words in one transaction, so open lists update once. */
    suspend fun prioritiseAll(entryIds: Collection<String>) {
        if (entryIds.isEmpty()) return
        saver.save {
            db.writeTransaction { for (id in entryIds) db.cards().prioritise(id) }
        }
    }

    /**
     * Moves the key sentences of passed lessons to the front of the new cards, so they are reviewed
     * in the one queue from then on. Sentences already started, flagged or asked for are left as
     * they are, and so are an ignored one and those in [except], so calling it again changes nothing.
     * Returns how many were added.
     */
    suspend fun addLessonSentences(lessons: Collection<String>, except: Set<String> = emptySet()): Int = saver.save { addSentences(lessons, except) }.size

    /**
     * [addLessonSentences] for the transaction that brings a deck, leaving out the sentences in [except].
     * It doesn't go through [saver]: a save that waits for that transaction would hold it up for good.
     */
    internal suspend fun addLessonSentencesWithDeck(lessons: Collection<String>, except: Set<String>) {
        addSentences(lessons, except)
    }

    /** [addLessonSentences] for one lesson, and which of its sentences joined, for its end page to show. */
    suspend fun joinLessonSentences(lesson: String): List<String> = saver.save { addSentences(listOf(lesson)) }

    /** [addLessonSentences] for the right sentences of the Common mistakes the learner got wrong. */
    suspend fun addMistakeSentences(mistakes: Collection<String>): Int = saver.save { addSentences(mistakes.map { MISTAKE_TAG + it }) }.size

    private suspend fun addSentences(sources: Collection<String>, except: Set<String> = emptySet()): List<String> = db.writeTransaction {
        val ids = sources.flatMap { db.entries().sentencesOf(it) } - except
        val fresh = ids.chunked(QUERY_CHUNK).flatMap { db.cards().untouchedAmong(it) }
        for (id in fresh) db.cards().setPriority(id, ASKED)
        fresh
    }

    /** Gives every word a listening card where it has none, for when listening cards are turned on. */
    suspend fun addListeningCards() = saver.save { db.cards().addListeningCards() }

    /** Takes back [prioritise]: the word goes back to the usual filters, so a word from the other region is excluded again. */
    suspend fun unprioritise(entryId: String) = saver.save { db.cards().setPriority(entryId, 0) }

    /** Always the same flow: pages ask for it as they are drawn, and a new one each time would read the queue again. */
    fun observeInQueue(): Flow<Set<String>> = inQueue

    private val inQueue by lazy { db.cards().observeInQueue().map { it.toSet() } }

    suspend fun untriaged(settings: Settings, limit: Int = 50): List<String> =
        db.cards().untriaged(StudyScope(settings), limit)

    suspend fun untriagedWords(settings: Settings) =
        db.cards().untriagedWords(StudyScope(settings))

    fun observeUntriaged(settings: Settings): Flow<Int> =
        db.cards().observeUntriaged(StudyScope(settings))

    /**
     * The level to offer a learner who has started most of the words of theirs, or null. It is the first
     * one with plenty left, so a learner who never changed the setting is asked once, not level by level.
     */
    suspend fun nextLevel(settings: Settings): NextLevel? {
        val now = db.cards().levelStarted(StudyScope(settings), settings.startLevel.name)
        if (!now.mostlyStarted) return null
        val to = levelAfter(settings) ?: return null
        return NextLevel(settings.startLevel, to, percent = 100 * now.started / now.total)
    }

    /** The first level above the learner's with plenty of words left to start, or null when there is none. */
    suspend fun levelAfter(settings: Settings): Level? {
        val scope = StudyScope(settings)
        return Level.entries.firstOrNull { level -> level > settings.startLevel && db.cards().levelStarted(scope, level.name).let { it.total > 0 && !it.mostlyStarted } }
    }

    private val LevelCount.mostlyStarted: Boolean get() = total > 0 && started >= total * MOST_OF_A_LEVEL

    /**
     * An easier level the learner seems to know: they knew each of the last [KNOWN_RUN] words of it at
     * once, and many are still to check. The highest such level, or null.
     */
    suspend fun knownLevel(settings: Settings): KnownLevel? {
        val left = untriagedWords(settings).groupingBy { it.level }.eachCount()
        return Level.entries.filter { it < settings.startLevel }.asReversed()
            .map { KnownLevel(it, left[it.name] ?: 0) }
            .firstOrNull { it.left >= WORTH_MARKING && db.cards().knownAmongLatest(it.level.name, KNOWN_RUN) == KNOWN_RUN }
    }

    /** What to suggest now, or null. A higher level comes before easier words to mark as known. */
    suspend fun offer(settings: Settings): Offer? {
        fun Offer.open() = takeIf { it.key !in settings.declinedOffers }
        return nextLevel(settings)?.let { Offer.HigherLevel(it).open() } ?: knownLevel(settings)?.let { Offer.KnownWords(it).open() }
    }

    /**
     * Moves the learner up to [to] ([Settings.withStartLevel]). A learner who is there already, or
     * further, stays where they are.
     */
    suspend fun moveUp(settings: SettingsRepository, to: Level) {
        val before = settings.current()
        if (to <= before.startLevel) return
        scopeChanged(before, before.withStartLevel(to))
        settings.update { it.withStartLevel(to) }
    }

    /** Keeps the learner at their level, so that [to] isn't offered again ([Offer.HigherLevel]). */
    suspend fun stay(settings: SettingsRepository, to: Level) = settings.update { it.copy(declinedOffers = it.declinedOffers + Offer.HigherLevel.key(to)) }

    /**
     * To call when the learner's level or regions change, by an offer or in Settings. Words they have started
     * keep coming back in the other direction when they move up, unless they don't study the word's region.
     */
    suspend fun scopeChanged(before: Settings, now: Settings) {
        val regions = now.regionsToStudy
        val added = regions - before.regionsToStudy.toSet()
        val removed = before.regionsToStudy - regions.toSet()
        if (now.startLevel <= before.startLevel && added.isEmpty() && removed.isEmpty()) return
        saver.save {
            if (removed.isNotEmpty()) db.cards().releaseOtherDirections(regions.map { it.name })
            if (now.startLevel > before.startLevel) db.cards().keepOtherDirections(before.startLevel.name, now.startLevel.name, regions.map { it.name })
            if (added.isNotEmpty()) db.cards().keepOtherDirections(Level.A1.name, now.startLevel.name, added.map { it.name })
        }
    }

    suspend fun reset(entryId: String) {
        saver.save {
            db.cards().upsertAll(db.cards().forEntry(entryId).map { CardEntity(entryId = it.entryId, direction = it.direction) })
        }
    }

    fun observeCards(entryId: String): Flow<List<CardEntity>> = db.cards().observeForEntry(entryId)

    /** When a word was last reviewed. Marking it known or not sure moves its cards but is no review. */
    fun observeLastReview(entryId: String): Flow<Long?> = db.reviews().observeLastOf(entryId)

    /** The cards of one word, as they are now. */
    suspend fun cards(entryId: String): List<CardEntity> = db.cards().forEntry(entryId)

    /** The words among [entryIds] with a card that has been studied or sorted. */
    suspend fun touchedAmong(entryIds: Collection<String>): Set<String> =
        entryIds.distinct().chunked(QUERY_CHUNK).flatMapTo(HashSet()) { db.cards().touchedAmong(it) }

    /**
     * Puts words sorted as [sort] back to new, in one transaction. A word studied or sorted again
     * since is left alone, as undoing would lose that. Returns the words put back.
     */
    suspend fun undoSort(entryIds: Collection<String>, sort: Sort): List<String> {
        var undone = emptyList<String>()
        saver.save { again ->
            db.writeTransaction {
                val byEntry = entryIds.distinct().chunked(QUERY_CHUNK).flatMap { db.cards().forEntries(it) }.groupBy { it.entryId }
                fun asNew(id: String) = byEntry.getValue(id).map { CardEntity(entryId = it.entryId, direction = it.direction) }
                // Those put back just before a failure count as well: sorting's undo goes on to an earlier word if none did.
                undone = entryIds.distinct().filter {
                    Triage.canUndo(byEntry[it].orEmpty(), sort) || (again && it in undone && it in byEntry && byEntry[it] == asNew(it))
                }
                val reset = undone.flatMap(::asNew)
                if (reset.isNotEmpty()) db.cards().upsertAll(reset)
            }
        }
        return undone
    }

    companion object {
        const val SETTLED_STABILITY = 21.0
        const val SHAKY_STABILITY = 3.0
        const val SHAKY_SPREAD_DAYS = 3
        const val MASTERED_STABILITY = 180.0
        const val MASTERED_SPREAD = 3
        const val PRACTICE_WORDS = 20

        /** For this long after an answer, its word would still be fresh in the other direction. */
        const val JUST_ANSWERED_MS = 10 * 60_000L

        /** The share of a level's words to have started before the next level is offered. */
        const val MOST_OF_A_LEVEL = 0.8

        /** How many easier words in a row the learner has to know before the app offers to mark the rest. */
        const val KNOWN_RUN = 10

        /** Fewer words than this left in a level aren't worth an offer. */
        const val WORTH_MARKING = 20

        /** How many new cards past the day's allowance one "more" adds, and how many held-back reviews. */
        const val MORE_NEW = 5
        const val MORE_REVIEWS = 20
        private const val STEP_SLACK_MS = 500L
        private const val STEP_CHECK_MS = 30_000L

        /** The first tag of a Common mistake's sentence cards, before the mistake's id. */
        const val MISTAKE_TAG = "mistake:"
        private const val MAX_COUNTED_MS = 120_000L
        private const val QUERY_CHUNK = 500
        internal const val DAY_MILLIS = 86_400_000.0

        /** [card] with the [memory] that [rating] left, and without a mark that the answer has settled. */
        internal fun answered(card: CardEntity, memory: Memory, rating: Rating): CardEntity {
            val updated = card.withMemory(memory)
            val settled = when (updated.flag) {
                // A listening card made by an earlier version could carry its word's Not sure mark from the start.
                Flag.Shaky -> card.state == CardState.New || updated.state == CardState.Review && updated.stability >= SETTLED_STABILITY
                // A word marked as mastered that was just forgotten isn't mastered: it goes back to normal
                // reviews, so turning off "Review mastered words" can't hide a word that needs work.
                Flag.Mastered -> rating == Rating.Again
                else -> false
            }
            return if (settled) updated.copy(flag = Flag.None) else updated
        }

        /**
         * Seeds the fuzz on a card's next interval, so the buttons show the same interval the card
         * then gets. The same on every platform, unlike [String.hashCode].
         */
        internal fun seed(card: CardEntity): Long {
            var h = -3750763034362895579L // FNV-1a offset basis
            fun mix(b: Int) {
                h = (h xor (b.toLong() and 0xff)) * 1099511628211L
            }
            card.entryId.encodeToByteArray().forEach { mix(it.toInt()) }
            mix(card.direction.ordinal)
            mix(card.reps)
            mix(card.reps ushr 8)
            return h
        }
    }
}
