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

import app.ouilearn.data.db.DayCount
import app.ouilearn.data.db.HardWord
import app.ouilearn.data.db.LevelProgress
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.WordCounts
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class Streak(val current: Int, val best: Int, val goalMetToday: Boolean)

data class TodayProgress(
    val reviewedToday: Int,
    /** Every card to review today, those still in a learning step included ([waiting]). */
    val dueNow: Int,
    val newAvailable: Int,
    val newToday: Int,
    val streak: Streak,
    /** New cards would be available, but are paused until the reviews due are back under the daily limit. */
    val newPaused: Boolean = false,
    /** Of the day's new cards, those that wait, and that only a session of new cards alone has. */
    val newWaiting: Int = 0,
    /** Once the day's new cards are all started, how many more a session of new cards alone can have, paused or not. */
    val newMore: Int = 0,
    /** Of [dueNow], the cards in a learning step that isn't over yet, and when the next of them is due. */
    val waiting: Int = 0,
    val nextStepAt: Long? = null,
    /** Review words due today that the daily maximum holds back. */
    val reviewsHeld: Int = 0,
    /**
     * New words that could be started past the day's allowance. None while new cards are paused. The
     * new words are counted up to a day's allowance and one batch of extra cards
     * ([StudyRepository.MORE_NEW]), so this says whether there are more, not how many.
     */
    val newBeyond: Int = 0,
    /**
     * The new words that could be started, counted as far as [newBeyond] is. Unlike the two numbers above,
     * it has those that wait for another day because a review of the same word is due today.
     */
    val newLeft: Int = newAvailable + newBeyond,
    /**
     * Every card the learner's choices take in (levels, card types, card sets, and topics) has been
     * started, so no new card comes tomorrow either, until they take in more.
     */
    val newNoneLeft: Boolean = false,
    /** What the app offers a learner who is back from a break, or null for everyone else. */
    val back: BackFromBreak? = null,
    /** The lower number of new cards a day to offer now, or null when there is nothing to ask ([FewerNew]). */
    val fewerNew: Int? = null,
) {
    /** What the first button, the widget, and the reminder offer: the day's cards, or after a break the first of them unless they are spread. */
    val offered: Offered get() = back?.offered ?: Offered(dueNow, newAvailable)

    /** The cards to review that a session would show at once. */
    val dueReady: Int get() = (dueNow - waiting).coerceAtLeast(0)

    /** The day's new cards for a session of them alone, with those that wait. */
    val newAlone: Int get() = newAvailable + newWaiting

    /**
     * What a learner who has done the day's cards can still ask for in a [mode] session: the reviews
     * held back first, [StudyRepository.MORE_REVIEWS] at a time, and otherwise
     * [StudyRepository.MORE_NEW] new cards. Nothing while cards of the day are still ready. A session of
     * new cards alone looks only at those.
     */
    fun more(mode: StudyMode = StudyMode.All): Extra = when {
        mode == StudyMode.NewOnly -> Extra(fresh = newMore)
        dueReady > 0 -> Extra()
        reviewsHeld > 0 -> Extra(reviews = minOf(reviewsHeld, StudyRepository.MORE_REVIEWS))
        mode != StudyMode.ReviewsOnly && newAvailable == 0 && newBeyond > 0 -> Extra(fresh = minOf(newBeyond, StudyRepository.MORE_NEW))
        else -> Extra()
    }
}

/** Where a learner stands who is back from a break ([AfterBreak]). */
data class BackFromBreak(
    /** The cards to begin with, as many as the daily goal while there are enough. */
    val offered: Offered,
    /** No card has been answered since the break. */
    val away: Boolean,
    /** The last study day with an answer before today. */
    val lastStudied: StudiedDay?,
    /** Whether new words should wait is still to be asked: it changes something today, and has no answer yet. */
    val askNewWait: Boolean,
    /** Whether new words should come back is to be asked: they have waited for [AfterBreak.ASK_DAYS]. */
    val askNewBack: Boolean = false,
    /** The reviews still to do, those held back included. */
    val left: Int = 0,
    /** The last answer before the break, which the answer to [askSpread] is kept with. */
    val from: Long = 0,
    /** Whether to spread the reviews is still to be asked, and how they would be. */
    val askSpread: Spread? = null,
    /** The reviews are spread: the most a day has, and about how many more days the ones held back take. */
    val spread: Spread? = null,
) {
    /** The first study day after the break. */
    val firstDay: Boolean get() = lastStudied != null && AfterBreak.away(lastStudied.daysAgo.toLong())
}

/** The review side of [TodayProgress], read together. [lastStudied] is read only after a break. */
private data class DueToday(val cards: Due, val steps: StepsWaiting, val lastStudied: StudiedDay?, val askNewBack: Boolean, val fewerNew: Boolean)

/**
 * The new side of [TodayProgress]: the words that a session of new cards [alone] could start today, those
 * that one with all the day's reviews could ([beside]), and whether any new card is left at all.
 */
private data class Fresh(val alone: Int, val beside: Int, val anyLeft: Boolean)

data class Overview(
    val daily: List<Pair<LocalDate, Int>>,
    /** The reviews of today and the days after it, as they would be offered ([Forecast]). */
    val forecast: List<Int>,
    val minutesStudied: Long,
    val totalReviews: Int,
    val retention: Double?,
    val counts: Map<Maturity, Int>,
    val streak: Streak,
    /** Reviews per day for the study calendar, for whole months, back to the one of the first review or at least [CALENDAR_MONTHS] before this one. */
    val calendar: List<Pair<LocalDate, Int>> = emptyList(),
    /** The days in [calendar] on which the daily goal was met, as it stood then. */
    val goalDays: Set<LocalDate> = emptySet(),
    val dailyGoal: Int = 1,
    val hardWords: List<HardWord> = emptyList(),
    val levels: List<LevelProgress> = emptyList(),
    /** Of [wordsKnown], those learned in the last [RECENT_DAYS][StatsRepository.RECENT_DAYS] study days, today included. */
    val learnedLately: Int = 0,
    /** How many study days have a review, those before [calendar] included, and the first of them. */
    val studyDays: Int = 0,
    val firstDay: LocalDate? = null,
) {
    /**
     * How many days of [calendar]'s month [month] were studied. One whose goal was met counts without a review too:
     * after a trip its reviews can fall on the day beside it, in the time zone the device is in now.
     */
    fun studiedIn(month: LocalDate): Int =
        calendar.count { (day, reviews) -> day.year == month.year && day.month == month.month && (reviews > 0 || day in goalDays) }

    /** Every word the learner knows, whatever its level. */
    val wordsKnown: Int get() = levels.sumOf { it.known }

    /** Whether the learner is still finding their way. Someone back after half a year isn't, though their last months are empty. */
    val isNew: Boolean get() = studyDays < NEW_DAYS

    private companion object {
        const val NEW_DAYS = 30
    }
}

/** What a week of the routine is drawn from: the [streak] of the daily goal, the days with reviews, those on which the goal was met, and the first of all. */
data class DaysStudied(val streak: Int, val studied: Set<LocalDate>, val goalDays: Set<LocalDate>, val first: LocalDate?)

/** A word that became known by study on the study day [day]. */
data class LearnedWord(val id: String, val day: LocalDate)

enum class Maturity { New, Learning, Young, Mature, Shaky, Mastered, Ignored }

@OptIn(ExperimentalCoroutinesApi::class)
class StatsRepository(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    /** Where the numbers of a day are worked out. */
    private val context: CoroutineContext = Dispatchers.Default,
    /** Says when to look at the clock at once, as in [studyDays]. */
    private val looks: Flow<Unit> = emptyFlow(),
) {
    private val study = StudyRepository(db)

    /** Reviews of cards in [topics], for the points from topic study. */
    fun observeTopicReviews(topics: List<String>): Flow<Int> = db.reviews().observeTopicReviews(topics)

    fun today(): Flow<TodayProgress> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val dayStart = day.start(now)
        val scope = StudyScope(s)
        // Past the day's allowance and one batch of extra cards, the number of new cards changes nothing here.
        val enough = s.newPerDay.coerceAtLeast(0) + StudyRepository.MORE_NEW
        combine(
            db.reviews().observeCountSince(dayStart, day.end(now)),
            combine(study.observeDue(s, now), study.observeStepsWaiting(s, now)) { cards, steps ->
                val fewerNew = FewerNew.applies(s, cards) && FewerNew.isSteady(db.reviews(), day, now)
                DueToday(cards, steps, if (cards.onBreak) study.lastStudied(s, now) else null, asksForNewWords(s, cards, now), fewerNew)
            },
            combine(
                study.observeFreshCount(s, now, limit = enough, besideReviews = false),
                study.observeFreshCount(s, now, limit = enough, besideReviews = true),
                db.cards().observeAnyFresh(scope),
            ) { alone, beside, left -> Fresh(alone, beside, left > 0) },
            db.cards().observeIntroducedSince(dayStart, day.end(now)),
            observeGoalHistory(day),
        ) { reviewed, due, (alone, beside, anyLeft), introduced, history ->
            val behind = due.cards.behind
            // A word whose review the daily maximum holds back isn't in the session, so its new card can be.
            // The session's reviews come off all there are, which the first number stops short of. Words in their
            // learning steps aren't among them.
            val counted = if (due.cards.held > 0 && alone == enough && beside < enough)
                study.observeFreshCount(s, now, limit = enough + due.cards.count, besideReviews = false).first() else alone
            val fresh = maxOf(beside, counted - (due.cards.count - due.cards.learning))
            val all = minOf(alone, (s.newPerDay - introduced).coerceAtLeast(0))
            val perDay = if (due.cards.fewNew) AfterBreak.few(s.newPerDay, s.dailyGoal) else s.newPerDay
            val available = if (behind) 0 else minOf(fresh, (perDay - introduced).coerceAtLeast(0))
            TodayProgress(
                reviewedToday = reviewed,
                dueNow = due.cards.count,
                newAvailable = available,
                newToday = introduced,
                streak = streak(history.met(day, s.dailyGoal), day.date(now)),
                // After a break they still wait once the learner has taken the day's on their own.
                newPaused = behind && (all > 0 || due.cards.onBreak && s.newPerDay > 0 && alone > 0),
                newWaiting = all - available,
                waiting = due.steps.count,
                nextStepAt = due.steps.nextAt,
                reviewsHeld = due.cards.held,
                newBeyond = if (behind) 0 else fresh - minOf(fresh, (s.newPerDay - introduced).coerceAtLeast(0)),
                newLeft = if (behind) 0 else alone,
                newMore = if (all > 0) 0 else minOf(alone, StudyRepository.MORE_NEW),
                newNoneLeft = !anyLeft,
                back = if (!due.cards.onBreak) null else BackFromBreak(
                    offered = due.cards.offered(s.dailyGoal, available),
                    away = due.cards.away,
                    lastStudied = due.lastStudied,
                    askNewWait = s.pauseNewWhenBehind && s.newWaitAfterBreak == null && available > 0 && !behind && !AfterBreak.newWordsBack(s, due.cards.away),
                    askNewBack = due.askNewBack && all > 0,
                    left = due.cards.count + due.cards.held,
                    from = due.cards.breakFrom ?: 0,
                    askSpread = if (s.spreadAfter == due.cards.breakFrom) null else Spread.offer(due.cards.waiting - due.cards.learning, s.dailyGoal, s.maxReviewsPerDay),
                    spread = due.cards.spread?.let { Spread(it, Spread.days(due.cards.held, it)) },
                ),
                // Someone who opens the app wants to study first, and a question about too many reviews can wait until some are done.
                fewerNew = if (due.fewerNew && reviewed > 0 && anyLeft) FewerNew.of(s.newPerDay) else null,
            )
        }
    }

    /** Whether it is time to ask if new words should come back after a break. */
    private suspend fun asksForNewWords(s: Settings, due: Due, now: Long): Boolean {
        if (!due.onBreak || due.away || !due.behind) return false
        val day = StudyDay(s.dayStartHour)
        val later = s.newWordsLater?.let { day.dayNumber(now) - day.dayNumber(it) } ?: Long.MAX_VALUE
        // A clock that was ahead when the learner said "not yet" leaves a day still to come.
        return minOf(study.daysBack(s, now) ?: 0, if (later < 0) Long.MAX_VALUE else later) >= AfterBreak.ASK_DAYS
    }

    /**
     * How long the learner takes over a card, from the answers of the [PACE_DAYS] days before today, or
     * null while there are too few days of them. It stays the same all day, so Today's guess doesn't jump about.
     */
    fun pace(): Flow<CardPace?> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val today = day.date(now)
        flow { emit(CardPace.of(db.reviews().answerTimes(day.startOf(today.minus(PACE_DAYS, DateTimeUnit.DAY)), day.startOf(today)), day)) }
    }.distinctUntilChanged()

    /**
     * What the app would offer tomorrow as the cards stand now: those to review, and a day's new ones
     * while any are left ([WidgetDays.later]).
     */
    fun cardsTomorrow(): Flow<Int> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val from = day.end(now)
        combine(
            study.observeDue(s, from),
            study.observeFreshCount(s, from, limit = s.newPerDay.coerceAtLeast(0), besideReviews = true),
        ) { due, fresh -> due.offered(s.dailyGoal, fresh).cards }
    }.distinctUntilChanged()

    /** The days for the routine's week on Today, without all else that [overview] counts. */
    fun daysStudied(): Flow<DaysStudied> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        observeGoalHistory().map { history ->
            fun dates(days: Set<Long>) = days.mapTo(HashSet()) { LocalDate.fromEpochDays(it) }
            val met = history.met(day, s.dailyGoal)
            val studied = dates(day.byDay(history.quarters).keys)
            DaysStudied(streak(met, day.date(now)).current, studied, dates(met), studied.minOrNull())
        }
    }.distinctUntilChanged()

    /** The study day's number, and the next one's as soon as it starts. */
    fun day(): Flow<Long> = withDay { s, now -> flowOf(StudyDay(s.dayStartHour).dayNumber(now)) }.distinctUntilChanged()

    /** How many study days before today have a review. */
    fun daysStudiedBefore(): Flow<Int> = withDay { s, now ->
        val today = StudyDay(s.dayStartHour).date(now)
        flow { emit(studiedDays().count { it < today }) }
    }.distinctUntilChanged()

    /** Whether the learner has no answer that is [days] old, which is quick to say however many there are. */
    suspend fun isNew(days: Int): Boolean {
        val day = StudyDay(settings.current().dayStartHour)
        return db.reviews().firstAfter(0)?.let { day.dayNumber(nowMillis()) - day.dayNumber(it) < days } != false
    }

    /** Whether the learner began at least [days] study days ago and has studied on another day since. As quick as [isNew]. */
    suspend fun hasStudiedSince(days: Int): Boolean {
        val day = StudyDay(settings.current().dayStartHour)
        val first = db.reviews().firstAfter(0) ?: return false
        if (day.dayNumber(nowMillis()) - day.dayNumber(first) < days) return false
        return db.reviews().firstAfter(day.end(first) - 1) != null
    }

    private class Followed(val by: Int = 0, val overview: Overview? = null)

    private val followed = MutableStateFlow(Followed())

    /** What [overview] says now, if a page follows it already: one opened from there has it at once. */
    val overviewNow: Overview? get() = followed.value.overview

    fun overview(): Flow<Overview> = countOverview()
        .onEach { new -> followed.update { Followed(it.by, new) } }
        .onStart { followed.update { Followed(it.by + 1, it.overview) } }
        .onCompletion { followed.update { f -> Followed(f.by - 1, f.overview.takeIf { f.by > 1 }) } }

    private fun countOverview(): Flow<Overview> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val today = day.date(now)
        val monthAgo = day.startOf(today.minus(29, DateTimeUnit.DAY))
        val scope = StudyScope(s)
        combine(
            observeGoalHistory(),
            combine(
                db.cards().observeUpcoming(scope, last = day.startOf(today.plus(FORECAST_DAYS, DateTimeUnit.DAY)), until = day.end(now), dayStart = day.start(now)),
                study.observeDue(s, now),
            ) { cards, due -> Forecast.of(cards, due, Spread.mostReviews(s, due.spread), FORECAST_DAYS) { day.dayNumber(it) - day.dayNumber(now) } },
            db.cards().observeMaturity(StudyRepository.SETTLED_STABILITY),
            db.reviews().observeMatureReviews(monthAgo),
            db.reviews().observeMaturePasses(monthAgo),
        ) { history, forecast, cards, matureReviews, passes ->
            val days = history.quarters
            val byDay = day.byDay(days).mapValues { it.value.count }
            val met = history.met(day, s.dailyGoal)
            val calendar = calendar(byDay, today)
            Overview(
                daily = (29 downTo 0).map { back ->
                    val date = today.minus(back, DateTimeUnit.DAY)
                    date to (byDay[date.toEpochDays()] ?: 0)
                },
                forecast = forecast,
                minutesStudied = days.sumOf { it.millis } / 60_000,
                totalReviews = days.sumOf { it.count },
                retention = if (matureReviews >= 10) passes.toDouble() / matureReviews else null,
                counts = cards.filter { it.cards > 0 }.groupingBy { classify(it.state, it.flag, it.settled) }.fold(0) { sum, kind -> sum + kind.cards },
                streak = streak(met, today),
                calendar = calendar,
                goalDays = calendar.mapNotNullTo(HashSet()) { (date, _) -> date.takeIf { it.toEpochDays() in met } },
                dailyGoal = s.dailyGoal.coerceAtLeast(1),
                studyDays = byDay.size,
                firstDay = byDay.keys.minOrNull()?.let { LocalDate.fromEpochDays(it) },
            )
        }.combine(db.reviews().observeHardWords(monthAgo, scope.regions, HARD_WORDS)) { overview, hard ->
            overview.copy(hardWords = hard)
        }.combine(db.cards().observeLevelProgress(scope)) { overview, levels ->
            overview.copy(levels = levels)
        }.combine(learned(day, today.minus(RECENT_DAYS - 1, DateTimeUnit.DAY), today)) { overview, learned ->
            overview.copy(learnedLately = learned.size)
        }
    }

    /** The words of Browse's first group; see [WordCounts]. */
    fun wordCounts(): Flow<WordCounts> = db.cards().observeWordCounts().distinctUntilChanged()

    /** The words that trip the learner up, as on Progress: forgotten at least twice in the last 30 days, most often first. */
    fun hardWords(limit: Int = HARD_WORDS): Flow<List<HardWord>> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        db.reviews().observeHardWords(day.startOf(day.date(now).minus(29, DateTimeUnit.DAY)), StudyScope(s).regions, limit)
    }.distinctUntilChanged()

    /**
     * The words the learner knows that became known by study on the study days [from] to [to], both
     * included, in the order they did. Each belongs to one day only, the first on which one of its cards
     * got past its first steps. Words marked I know it or sorted as Not sure have no such day.
     */
    fun learned(from: LocalDate, to: LocalDate): Flow<List<LearnedWord>> =
        settings.settings.map { it.dayStartHour }.distinctUntilChanged().flatMapLatest { learned(StudyDay(it), from, to) }

    private fun learned(day: StudyDay, from: LocalDate, to: LocalDate): Flow<List<LearnedWord>> =
        db.cards().observeLearned(day.startOf(from), day.startOf(to.plus(1, DateTimeUnit.DAY)))
            .map { rows -> rows.map { LearnedWord(it.id, day.date(it.at)) } }
            .distinctUntilChanged()

    /** Every study day with a review. */
    suspend fun studiedDays(): Set<LocalDate> {
        val day = StudyDay(settings.current().dayStartHour)
        return day.byDay(db.reviews().observeQuarterHours().first()).keys.mapTo(HashSet()) { LocalDate.fromEpochDays(it) }
    }

    /** Every word the learner knows, as Progress counts them. */
    suspend fun wordsKnown(): Int = levels().sumOf { it.known }

    /** Every word they have started or marked as known or not sure, which is what Progress counted before 2.0.0. */
    suspend fun wordsStarted(): Int = levels().sumOf { it.known + it.learning + it.unsure }

    private suspend fun levels() = db.cards().observeLevelProgress(StudyScope(settings.current())).first()

    /** The known words reviewed on the study days [from] to [to], both included, and not missed then. */
    suspend fun keptWords(from: LocalDate, to: LocalDate): List<String> {
        val day = StudyDay(settings.current().dayStartHour)
        return db.reviews().keptWords(day.startOf(from), day.startOf(to.plus(1, DateTimeUnit.DAY)))
    }

    /**
     * From the month of the first review, or from [CALENDAR_MONTHS] months ago for someone newer. A review from
     * while the clock had lost its date doesn't take it back to before the app. The calendar is read by the
     * month, so it starts with a whole one: days left out of it would look missed.
     */
    private fun calendar(byDay: Map<Long, Int>, today: LocalDate): List<Pair<LocalDate, Int>> {
        val first = byDay.keys.filter { it >= LookUps.CLOCK_LOST / 86_400_000L }.minOrNull()?.let { LocalDate.fromEpochDays(it) } ?: today
        val start = minOf(LocalDate(first.year, first.month, 1), LocalDate(today.year, today.month, 1).minus(CALENDAR_MONTHS, DateTimeUnit.MONTH))
        return generateSequence(start) { it.plus(1, DateTimeUnit.DAY) }
            .takeWhile { it <= today }
            .map { it to (byDay[it.toEpochDays()] ?: 0) }
            .toList()
    }

    /**
     * Re-runs [block] when a setting it can go by changes and again when a new study day starts, so an open screen
     * doesn't show yesterday. [block] can go through years of reviews, so it stays off the main thread.
     */
    private fun <T> withDay(block: (Settings, Long) -> Flow<T>): Flow<T> = settings.counted.flatMapLatest { s ->
        flow {
            // Both, for the date line, as in [studyDays].
            fun dayOf(time: Long) = StudyDay(s.dayStartHour).let { it.dayNumber(time) to it.start(time) }
            var shown = dayOf(nowMillis())
            emit(nowMillis())
            while (true) {
                // A coroutine's delay stops counting while the phone sleeps, so check the clock every
                // minute rather than once at the end of the day. The study day is worked out again
                // each time, in the time zone the device is in now, so a learner who travels sees
                // the day where they are.
                val before = nowMillis()
                val wait = (StudyDay(s.dayStartHour).end(before) - before + 1_000).coerceIn(1_000, DAY_CHECK_MS)
                merge(looks, flow { emit(delay(wait)) }).first()
                val now = nowMillis()
                val current = dayOf(now)
                if (current != shown) {
                    shown = current
                    emit(now)
                }
            }
        }.flatMapLatest { now -> block(s, now).flowOn(context) }
    }

    private fun classify(state: String, flag: String, settled: Boolean) = when {
        flag == "Ignored" -> Maturity.Ignored
        flag == "Mastered" -> Maturity.Mastered
        flag == "Shaky" -> Maturity.Shaky
        state == "New" -> Maturity.New
        state == "Learning" || state == "Relearning" -> Maturity.Learning
        settled -> Maturity.Mature
        else -> Maturity.Young
    }

    /**
     * The reviews by quarter hour, with the days the daily goal was met as they were recorded
     * ([ActivityProgress.recordGoalMet]) and the last day those are complete for.
     */
    private class GoalHistory(val quarters: List<DayCount>, val recorded: Set<Long>, val checked: Long?) {
        /**
         * The days the goal was met: the recorded ones, and after the last day checked (today, and
         * any day the app hasn't gone through yet) those whose reviews reach the goal as it is now.
         */
        fun met(day: StudyDay, goal: Int): Set<Long> {
            val target = goal.coerceAtLeast(1)
            val counted = day.byDay(quarters).filter { (d, c) -> (checked == null || d > checked) && c.count >= target }.keys
            return recorded + counted
        }
    }

    /**
     * With [day], for the streak alone: only the days after the last one checked are counted from the
     * reviews, so only their reviews are read, and a new review doesn't make it go through years of
     * them again. Without it, every review, for the totals of the Progress screen.
     */
    private fun observeGoalHistory(day: StudyDay? = null): Flow<GoalHistory> = combine(
        // Both tables are written again with every practice answer; only a change matters here.
        db.progress().observeGoalDays().map { it.toSet() }.distinctUntilChanged(),
        db.progress().observeCount(ActivityProgress.GOAL_CHECKED).distinctUntilChanged(),
    ) { recorded, checked -> recorded to checked }
        .flatMapLatest { (recorded, checked) ->
            // From a day early: what comes before the first day counted is left out by [GoalHistory.met].
            // A day number no date can have, from a damaged file, reads everything as before.
            val since = if (day == null || checked == null) null else runCatching { day.startOf(LocalDate.fromEpochDays(checked)) }.getOrNull()
            val quarters = if (since == null) db.reviews().observeQuarterHours() else db.reviews().observeQuarterHoursSince(since)
            quarters.map { GoalHistory(it, recorded, checked) }
        }

    private fun streak(met: Set<Long>, today: LocalDate): Streak {
        val todayNumber = today.toEpochDays()
        val goalMetToday = todayNumber in met
        var current = 0
        var cursor = if (goalMetToday) todayNumber else todayNumber - 1
        while (cursor in met) {
            current++
            cursor--
        }
        var best = 0
        var run = 0
        var previous = Long.MIN_VALUE
        // Days after today, from a clock that was ahead or a backup made with one, count once they come.
        for (d in met.filter { it <= todayNumber }.sorted()) {
            run = if (d == previous + 1) run + 1 else 1
            best = maxOf(best, run)
            previous = d
        }
        return Streak(current, best, goalMetToday)
    }

    companion object {
        const val FORECAST_DAYS = 14
        const val CALENDAR_MONTHS = 4
        const val HARD_WORDS = 8
        const val RECENT_DAYS = 7
        const val PACE_DAYS = 30
        private const val DAY_CHECK_MS = 60_000L
    }
}
