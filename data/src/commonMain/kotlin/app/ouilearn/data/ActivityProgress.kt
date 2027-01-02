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

import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.db.ActivityCountEntity
import app.ouilearn.data.db.GoalDayEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReadingDoneEntity
import app.ouilearn.data.db.ReadingTodayEntity
import app.ouilearn.data.db.RestDayEntity
import app.ouilearn.data.db.RoutineDayEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActivityTotals(
    val readingsDone: Set<String> = emptySet(),
    val genderRight: Int = 0,
    val mistakeDrills: Int = 0,
    val situationDrills: Int = 0,
    val conjugationRight: Int = 0,
    val expressionsRight: Int = 0,
    val constructionsRight: Int = 0,
    val linkingRight: Int = 0,
    val smallWordsRight: Int = 0,
    val whichTenseRight: Int = 0,
    /** When each of [readingsDone] was marked as read, apart from those read before the app kept the date. */
    val readingDates: Map<String, Long> = emptyMap(),
) {
    /** Right answers on the first try in the three phrase trainers together. */
    val phrasesRight: Int get() = expressionsRight + constructionsRight + linkingRight

    /** Right answers on the first try in one phrase trainer. */
    fun right(kind: PhraseKind): Int = when (kind) {
        PhraseKind.Expressions -> expressionsRight
        PhraseKind.Constructions -> constructionsRight
        PhraseKind.LinkingWords -> linkingRight
    }

    /** Points earned from non-lesson, non-FSRS practice activities. */
    val practicePoints: Int
        get() = readingsDone.size * 25 + (genderRight + smallWordsRight + whichTenseRight) * 2 + mistakeDrills * 20 + situationDrills * 20 + conjugationRight * 2 + phrasesRight * 2

    /**
     * Stars earned from Reading and completed drill rounds (1 star per passage or drill round), and
     * one per 20 right answers in the endless drills.
     */
    val practiceStars: Int
        get() = readingsDone.size + mistakeDrills + situationDrills + (genderRight / 20) + (smallWordsRight / 20) + (whichTenseRight / 20) + (conjugationRight / 20) +
            PhraseKind.entries.sumOf { right(it) / 20 }
}

/** The routine item a phrase trainer's right answers count towards. */
val PhraseKind.routineKind: RoutineKind
    get() = when (this) {
        PhraseKind.Expressions -> RoutineKind.Expressions
        PhraseKind.Constructions -> RoutineKind.Constructions
        PhraseKind.LinkingWords -> RoutineKind.LinkingWords
    }

/** What was done on one study day (an epoch day), for the routine. Reviews and new words come from the database. */
data class DailyActivity(val day: Long = Long.MIN_VALUE, val counts: Map<RoutineStep, Int> = emptyMap()) {
    /** The counts if they are for [today]; a new study day starts from nothing. */
    fun on(today: Long): Map<RoutineStep, Int> = if (day == today) counts else emptyMap()
}

/** The study days that asked for nothing of the routine, as they were at the time. [checked] is the last one looked at. */
data class RestDays(val days: Set<Long> = emptySet(), val checked: Long = Long.MIN_VALUE) {
    /** Whether [day] was a rest day. One not looked at yet goes by [routine], the one in use now. */
    fun isRest(day: Long, routine: Routine): Boolean = day in days || (day > checked && !routine.isRoutineDay(Routine.isoDayOf(day)))
}

/**
 * Lightweight optional gamification counter across Reading, Le or la, Conjugation, the phrase
 * trainers, Common mistakes and Situations so every activity counts alongside FSRS reviews and lessons without touching FSRS
 * scheduling. Saved in backups, and cleared on Reset. Kept in the database (activity_counts,
 * readings_done, readings_today, routine_days, goal_days, rest_days) and in memory for the screens.
 */
class ActivityProgress(
    private val db: OuiDatabase,
    private val writer: ProgressWriter,
    private val today: () -> Long = { todayEpochDay() },
) {
    /** Everything this store keeps, as one value so a save always writes a whole, consistent state. */
    data class State(
        val totals: ActivityTotals = ActivityTotals(),
        val daily: DailyActivity = DailyActivity(),
        val routineDays: Set<Long> = emptySet(),
        val celebratedDay: Long = Long.MIN_VALUE,
        val readToday: Set<String> = emptySet(),
        val readTodayDay: Long = Long.MIN_VALUE,
        /** Study days on which the daily goal was met. */
        val goalDays: Set<Long> = emptySet(),
        /** The last study day [goalDays] is complete for, once the reviews have been gone through. */
        val goalChecked: Long = Long.MIN_VALUE,
        /** Study days on which the routine asked for nothing. Today can be one of them already. */
        val restDays: Set<Long> = emptySet(),
        /** The last study day [restDays] is complete for. */
        val restChecked: Long = Long.MIN_VALUE,
        /** Whether [CardSplitter] has been through the cards. Not a count, but saved and restored with them. */
        val cardsSplit: Boolean = false,
        /** Whether [EarlierAsks] has been through the cards, saved and restored in the same way. */
        val asksRaised: Boolean = false,
        /** Whether [KnownSmallWords] has been through the cards, saved and restored in the same way. */
        val smallWordsKnown: Boolean = false,
        /** How many of `IdChanges.pairs` [PairSplitter] has been through, saved and restored in the same way. */
        val pairsSplit: Int = 0,
        /** The last restore whose cards are here, by the time it began; see [SettingsRepository.finishRestore]. */
        val restored: Long = Long.MIN_VALUE,
    ) {
        /**
         * This and what was done in [later], a history of its own that began after it. [goalChecked]
         * and [restChecked] stay, so the days since are worked out from what both hold.
         */
        fun plus(later: State): State {
            val a = totals
            val b = later.totals
            return copy(
                totals = ActivityTotals(
                    readingsDone = a.readingsDone + b.readingsDone,
                    readingDates = (a.readingDates + b.readingDates).mapNotNull { (id, _) ->
                        val both = id in a.readingsDone && id in b.readingsDone
                        val at = if (both) ProgressMerge.firstDone(a.readingDates[id], b.readingDates[id]) else a.readingDates[id] ?: b.readingDates[id]
                        at?.let { id to it }
                    }.toMap(),
                    genderRight = a.genderRight + b.genderRight,
                    mistakeDrills = a.mistakeDrills + b.mistakeDrills,
                    situationDrills = a.situationDrills + b.situationDrills,
                    conjugationRight = a.conjugationRight + b.conjugationRight,
                    expressionsRight = a.expressionsRight + b.expressionsRight,
                    constructionsRight = a.constructionsRight + b.constructionsRight,
                    linkingRight = a.linkingRight + b.linkingRight,
                    smallWordsRight = a.smallWordsRight + b.smallWordsRight,
                    whichTenseRight = a.whichTenseRight + b.whichTenseRight,
                ),
                daily = if (later.daily.day >= daily.day) later.daily else daily,
                routineDays = routineDays + later.routineDays,
                celebratedDay = maxOf(celebratedDay, later.celebratedDay),
                readToday = if (later.readTodayDay >= readTodayDay) later.readToday else readToday,
                readTodayDay = maxOf(readTodayDay, later.readTodayDay),
                goalDays = goalDays + later.goalDays,
                // A day done in one is done, whatever the routine of the other asked for.
                restDays = (restDays - later.routineDays) + (later.restDays - routineDays),
            )
        }
    }

    private var state = State()

    /** The changes in [state] that aren't in the database yet, oldest first. */
    private val unsaved = ArrayList<(State) -> State>()

    private val _totals = MutableStateFlow(ActivityTotals())
    val totals: StateFlow<ActivityTotals> = _totals.asStateFlow()

    private val _daily = MutableStateFlow(DailyActivity())
    /** Today's counts for the routine. Kept on this device only: a backup has the totals and [routineDays]. */
    val daily: StateFlow<DailyActivity> = _daily.asStateFlow()

    private val _routineDays = MutableStateFlow<Set<Long>>(emptySet())
    /** Study days on which the whole routine was done. */
    val routineDays: StateFlow<Set<Long>> = _routineDays.asStateFlow()

    private val _restDays = MutableStateFlow(RestDays())
    /** Study days on which the routine asked for nothing, so changing the routine leaves its streak alone. */
    val restDays: StateFlow<RestDays> = _restDays.asStateFlow()

    /** The last study day the routine's confetti was shown, so it shows once a day. */
    val celebratedDay: Long get() = locked(this) { state.celebratedDay }

    /**
     * Reads what is saved. Called on start, and after a restore, reset or rename wrote the database.
     * With [keepUnsaved], the changes not saved yet are made again on what was read.
     */
    suspend fun load(keepUnsaved: Boolean = false) {
        val saved = read()
        locked(this) {
            if (!keepUnsaved) unsaved.clear()
            show(unsaved.fold(saved) { s, next -> next(s) })
        }
    }

    fun markCelebrated(day: Long) = locked(this) { change { it.copy(celebratedDay = day) } }

    fun recordRoutineDone(day: Long): Unit = locked(this) {
        if (day in state.routineDays) return@locked
        change { it.copy(routineDays = it.routineDays + day, restDays = it.restDays - day) }
    }

    /**
     * Today's daily goal is met: the day counts for the streak whatever the goal is changed to later.
     * False when it was recorded already.
     */
    fun recordGoalMet(day: Long): Boolean = locked(this) {
        if (day in state.goalDays) return@locked false
        change { it.copy(goalDays = it.goalDays + day) }
        true
    }

    /** An undone review took [day] back below the goal it was met at, or a trip did. */
    fun forgetGoalMet(day: Long): Unit = locked(this) {
        if (day !in state.goalDays) return@locked
        change { it.copy(goalDays = it.goalDays - day) }
    }

    /**
     * Records the days before [today] on which the goal was met and that aren't checked yet: the
     * first time, every day in the review history, and after that the days the app wasn't running
     * at their end. [metSince] gives the days on which the reviews reach the daily goal, from the
     * study day after the one given (all of them for null). It runs with no other save in between,
     * so a restore or reset can't interleave with it; checked days are never worked out again.
     * Nothing is recorded unless the goal still [holds], as in [catchUpRestDays].
     */
    suspend fun catchUpGoalDays(today: Long, holds: suspend (restored: Long) -> Boolean = { true }, metSince: suspend (after: Long?) -> Set<Long>) = writer.exclusive {
        val saved = read()
        if (!holds(saved.restored)) return@exclusive
        val after = saved.goalChecked.takeIf { it != Long.MIN_VALUE }
        if (after != null && after >= today - 1) {
            // Checked past yesterday: a clock that was ahead, a backup from such a device, or a time
            // zone further east. Until then today's reviews wouldn't count, so go back to yesterday;
            // the days after it are only checked again, and recorded days stay.
            if (after > today - 1) {
                save(saved.copy(goalChecked = today - 1))
                locked(this) { show(state.copy(goalChecked = today - 1)) }
            }
            return@exclusive
        }
        val met = metSince(after).filterTo(HashSet()) { it < today && (after == null || it > after) }
        save(saved.copy(goalDays = saved.goalDays + met, goalChecked = today - 1))
        locked(this) { show(state.copy(goalDays = state.goalDays + met, goalChecked = maxOf(state.goalChecked, today - 1))) }
    }

    /**
     * Records which days before [today] were rest days, for those not looked at yet, by the routines
     * [inUse]: a day on which none of them asked for anything. The first time that is every day since the first one done, by the rule the streak had
     * before these days were kept, so the update doesn't move it, and the last week, which the routine's
     * card shows. See [catchUpGoalDays], which also says why a check past yesterday goes back to it.
     *
     * Today is a rest day if it begins as one, so a routine changed in the evening doesn't make a missed
     * day of it. Changing the routine to one that rests today makes no rest day at once, or trying it
     * and changing back would save a missed day. The next check sees which routine the day ended with.
     *
     * The days of the weeks off of its course are rest days for a routine too, whichever week is in use. Those
     * on which the routine was done all the same keep counting.
     *
     * This can wait for a restore to end, and then finds the days of the backup. So nothing is recorded
     * unless the routine still [holds] for them, which is asked with the last restore ([State.restored]).
     */
    suspend fun catchUpRestDays(
        today: Long,
        inUse: List<RoutineInUse>,
        holds: suspend (restored: Long) -> Boolean = { true },
    ) = writer.exclusive {
        val saved = read()
        if (!holds(saved.restored)) return@exclusive
        val after = saved.restChecked.takeIf { it != Long.MIN_VALUE }
        // A day back is a trip west. The day that began before it comes again, and is what it was then.
        if (after == today - 1 || after == today) return@exclusive
        // Before the first day done, the clock is wrong. Going by it would look at the whole history again.
        if ((saved.routineDays.minOrNull() ?: today) > today) return@exclusive
        fun next(s: State): State {
            fun rests(day: Long) = inUse.all { !it.routine.isRoutineDay(Routine.isoDayOf(day)) || (day in it.weeksOff && day !in s.routineDays) }
            var rest = s.restDays + when {
                // Those days counted before, and a done one kept as a rest day would drop out of the streak.
                after == null && inUse.all { it.routine.items.isEmpty() } -> emptyList()
                // The card shows up to six days before today.
                after == null -> (minOf(s.routineDays.minOrNull() ?: today, today - 6).coerceAtLeast(today - MOST_REST_DAYS) until today).filter(::rests)
                after < today - 1 -> (maxOf(after + 1, today - MOST_REST_DAYS) until today).filter { it !in s.routineDays && rests(it) }
                else -> emptyList()
            }
            if (after == null || after < today - 1) {
                // A clock that was ahead can have left a rest day here that isn't one any more.
                if (today !in s.routineDays) rest = if (rests(today)) rest + today else rest - today
            } else if (s.routineDays.none { it > today }) {
                // The clock was ahead: the routine can change before those days come. With a day done
                // after today, it is more likely behind now, and the days are real.
                rest = rest.filterTo(HashSet()) { it <= today }
            }
            return s.copy(restDays = rest, restChecked = today - 1)
        }
        save(next(saved))
        locked(this) { show(next(state)) }
    }

    /** [catchUpRestDays] for one [routine]. */
    suspend fun catchUpRestDays(today: Long, routine: Routine, weeksOff: WeeksOff = WeeksOff()) = catchUpRestDays(today, listOf(RoutineInUse(routine, weeksOff)))

    /** A lesson was finished, however it went. Whether it is passed is [recordPassed]. */
    fun recordLesson() = locked(this) { change { counted(it, RoutineKind.Lessons) } }

    /** The lesson [id] was passed, or marked as done, today: a routine that names it keeps its tick until the day ends. */
    fun recordPassed(id: String): Unit = locked(this) { change { doneToday(it, RoutineStep(RoutineKind.NamedLesson, id)) } }

    /**
     * A word of [topic] was answered in free practice, which saves no review to count it by. Going
     * back to it takes that away again.
     */
    fun recordTopicPractised(topic: String, words: Int = 1): Unit = locked(this) {
        val step = RoutineStep(RoutineKind.Topic, topic)
        val day = today()
        val now = state.daily.on(day)
        val next = ((now[step] ?: 0) + words).coerceAtLeast(0)
        if (next == (now[step] ?: 0)) return@locked
        change { it.copy(daily = DailyActivity(day, now + (step to next))) }
    }

    /** [culture] is a text about culture, which a routine can ask for by itself. */
    fun countReading(id: String, culture: Boolean = false): Unit = locked(this) {
        if (id.isBlank()) return@locked
        // Each text opened counts once a day for the routine. Whether it is read is [markReading].
        // The list has a day of its own: the routine's day moves on with any activity, and would make
        // yesterday's list look like today's.
        val day = today()
        // Read before, and again now, for a routine that asks for it once more.
        val again = RoutineStep(RoutineKind.NamedText, id)
        if (id in state.totals.readingsDone && again !in state.daily.on(day)) change { doneToday(it, again) }
        val todayIds = if (state.readTodayDay == day) state.readToday else emptySet()
        if (id in todayIds) return@locked
        change { s ->
            val texts = counted(s, RoutineKind.Readings, day)
            (if (culture) counted(texts, RoutineKind.Culture, day) else texts).copy(readToday = todayIds + id, readTodayDay = day)
        }
    }

    /** Marks a text as read or not read, by hand or on reaching its end. It counts once for the points and stars. */
    fun markReading(id: String, done: Boolean, now: Long = nowMillis()): Unit = locked(this) {
        val ids = state.totals.readingsDone
        if (id.isBlank() || (id in ids) == done) return@locked
        val dates = state.totals.readingDates
        change {
            val marked = it.copy(
                totals = it.totals.copy(
                    readingsDone = if (done) ids + id else ids - id,
                    readingDates = if (done) dates + (id to now) else dates - id,
                ),
            )
            if (done) doneToday(marked, RoutineStep(RoutineKind.NamedText, id)) else marked
        }
    }

    /** Forgets that [steps], lessons and texts that a routine names, were done today: it is about to ask for them again. */
    fun forgetToday(steps: Set<RoutineStep>): Unit = locked(this) {
        val now = state.daily.on(today())
        if (steps.none { it in now }) return@locked
        change { it.copy(daily = it.daily.copy(counts = it.daily.counts - steps)) }
    }

    fun recordGenderRight() = locked(this) {
        change {
            counted(it, RoutineKind.LeOuLa).let { s -> s.copy(totals = s.totals.copy(genderRight = s.totals.genderRight + 1)) }
        }
    }

    /** A right answer on the first try in Small words, on [group]. */
    fun recordSmallWordsRight(group: WordGroup) = locked(this) {
        change {
            counted(it, RoutineKind.SmallWords, of = group.id).let { s -> s.copy(totals = s.totals.copy(smallWordsRight = s.totals.smallWordsRight + 1)) }
        }
    }

    /** A right answer on the first try in Which tense?. */
    fun recordWhichTenseRight(group: TenseGroup) = locked(this) {
        change {
            counted(it, RoutineKind.WhichTense, of = group.id).let { s -> s.copy(totals = s.totals.copy(whichTenseRight = s.totals.whichTenseRight + 1)) }
        }
    }

    fun recordConjugationRight(tense: VerbTense) = locked(this) {
        change {
            counted(it, RoutineKind.Conjugation, of = tense.name).let { s -> s.copy(totals = s.totals.copy(conjugationRight = s.totals.conjugationRight + 1)) }
        }
    }

    /** A right answer on the first try in one of the phrase trainers. */
    fun recordPhraseRight(kind: PhraseKind) = locked(this) {
        change {
            counted(it, kind.routineKind).let { s ->
                s.copy(
                    totals = when (kind) {
                        PhraseKind.Expressions -> s.totals.copy(expressionsRight = s.totals.expressionsRight + 1)
                        PhraseKind.Constructions -> s.totals.copy(constructionsRight = s.totals.constructionsRight + 1)
                        PhraseKind.LinkingWords -> s.totals.copy(linkingRight = s.totals.linkingRight + 1)
                    },
                )
            }
        }
    }

    fun recordMistakeDrill() = locked(this) {
        change {
            counted(it, RoutineKind.Mistakes).let { s -> s.copy(totals = s.totals.copy(mistakeDrills = s.totals.mistakeDrills + 1)) }
        }
    }

    fun recordSituationDrill() = locked(this) {
        change {
            counted(it, RoutineKind.Situations).let { s -> s.copy(totals = s.totals.copy(situationDrills = s.totals.situationDrills + 1)) }
        }
    }

    fun export(): BackupActivity = _totals.value.let {
        val now = locked(this) { state }
        BackupActivity(
            it.readingsDone.sorted(), it.genderRight, it.mistakeDrills, it.situationDrills, it.conjugationRight,
            routineDays = _routineDays.value.sorted(),
            expressionsRight = it.expressionsRight,
            constructionsRight = it.constructionsRight,
            linkingRight = it.linkingRight,
            smallWordsRight = it.smallWordsRight,
            whichTenseRight = it.whichTenseRight,
            // Left out until there is something to say, so a backup of an app that has never been
            // through its reviews is read like one from an earlier version.
            goalDays = now.goalDays.sorted().takeUnless { it.isEmpty() && now.goalChecked == Long.MIN_VALUE },
            goalDaysThrough = now.goalChecked.takeIf { it != Long.MIN_VALUE },
            restDays = now.restDays.sorted().takeUnless { it.isEmpty() && now.restChecked == Long.MIN_VALUE },
            restDaysThrough = now.restChecked.takeIf { it != Long.MIN_VALUE },
            readingDates = it.readingDates,
            cardsSplit = now.cardsSplit,
            asksRaised = now.asksRaised,
            smallWordsKnown = now.smallWordsKnown,
            pairsSplit = now.pairsSplit,
        )
    }

    /** Whether [CardSplitter] has nothing left to do, from the database. */
    internal suspend fun cardsSplit(): Boolean = db.progress().activityCounts().any { it.name == CARDS_SPLIT }

    /** The last restore whose cards are in the database, or null without one. */
    internal suspend fun restored(): Long? = db.progress().activityCounts().firstOrNull { it.name == RESTORED }?.value

    /** Notes that [CardSplitter] is done, in the database only; see [replace]. */
    internal suspend fun markCardsSplit() = save(read().copy(cardsSplit = true))

    /** Whether [EarlierAsks] has nothing left to do, from the database. */
    internal suspend fun asksRaised(): Boolean = db.progress().activityCounts().any { it.name == ASKS_RAISED }

    /** Notes that [EarlierAsks] is done, in the database only; see [replace]. */
    internal suspend fun markAsksRaised() = save(read().copy(asksRaised = true))

    /** Whether [KnownSmallWords] has nothing left to do, from the database. */
    internal suspend fun smallWordsKnown(): Boolean = db.progress().activityCounts().any { it.name == SMALL_WORDS_KNOWN }

    /** Notes that [KnownSmallWords] is done, in the database only; see [replace]. */
    internal suspend fun markSmallWordsKnown() = save(read().copy(smallWordsKnown = true))

    /** How many pairs [PairSplitter] has done, from the database. */
    internal suspend fun pairsSplit(): Int = read().pairsSplit

    /** Notes that [PairSplitter] has done the first [pairs], in the database only; see [replace]. */
    internal suspend fun markPairsSplit(pairs: Int) = save(read().copy(pairsSplit = pairs))

    /**
     * Takes the counts from a backup, in the database only: call it through [Progress.replacing].
     * A backup made before they were saved has none, and the device's stay. Today's routine counts
     * are the device's own and stay too. The days the goal was met go with the reviews: a backup
     * without them has them worked out again from its reviews ([catchUpGoalDays]). The rest days go
     * with the routine in the backup's settings, so one without them leaves none. [restore] names the
     * restore this belongs to.
     */
    suspend fun replace(backup: BackupActivity?, restore: Long = Long.MIN_VALUE) {
        val current = read()
        val goalDays = backup?.goalDays
        val restDays = backup?.restDays
        val days = current.copy(
            goalDays = goalDays.orEmpty().inCalendar(),
            goalChecked = backup?.goalDaysThrough?.takeIf { goalDays != null && it >= 0 } ?: Long.MIN_VALUE,
            restDays = restDays.orEmpty().inCalendar(),
            restChecked = backup?.restDaysThrough?.takeIf { restDays != null && it >= 0 } ?: Long.MIN_VALUE,
            cardsSplit = backup?.cardsSplit == true,
            asksRaised = backup?.asksRaised == true,
            smallWordsKnown = backup?.smallWordsKnown == true,
            pairsSplit = backup?.pairsSplit?.coerceAtLeast(0) ?: 0,
            restored = restore,
        )
        if (backup == null) return save(days)
        save(
            days.copy(
                totals = ActivityTotals(
                    readingsDone = backup.readingsDone.filter { it.isNotBlank() }.toSet(),
                    readingDates = backup.readingDates.filter { (id, at) -> at > 0 && id in backup.readingsDone },
                    genderRight = backup.genderRight.coerceAtLeast(0),
                    mistakeDrills = backup.mistakeDrills.coerceAtLeast(0),
                    situationDrills = backup.situationDrills.coerceAtLeast(0),
                    conjugationRight = backup.conjugationRight.coerceAtLeast(0),
                    expressionsRight = backup.expressionsRight.coerceAtLeast(0),
                    constructionsRight = backup.constructionsRight.coerceAtLeast(0),
                    linkingRight = backup.linkingRight.coerceAtLeast(0),
                    smallWordsRight = backup.smallWordsRight.coerceAtLeast(0),
                    whichTenseRight = backup.whichTenseRight.coerceAtLeast(0),
                ),
                routineDays = backup.routineDays.inCalendar(),
            ),
        )
    }

    /**
     * Files finished readings and today's counts under the current IDs of renamed texts, lessons, and
     * topics, in the database only; see [replace].
     */
    suspend fun rename(ids: IdChanges) {
        val current = read()
        val done = current.totals.readingsDone
        val texts = ids.readings
        val counts = LinkedHashMap<RoutineStep, Int>()
        for ((step, n) in current.daily.counts) counts[step.current(ids)] = (counts[step.current(ids)] ?: 0) + n
        if (done.any(texts::isOld) || counts != current.daily.counts) {
            val dates = done.groupBy(texts::current).mapNotNull { (id, old) ->
                old.map { current.totals.readingDates[it] }.reduce(ProgressMerge::firstDone)?.let { id to it }
            }.toMap()
            save(
                current.copy(
                    totals = current.totals.copy(readingsDone = done.mapTo(LinkedHashSet(), texts::current), readingDates = dates),
                    daily = current.daily.copy(counts = counts),
                ),
            )
        }
    }

    /**
     * Clears everything, in the database only; see [replace]. The cards are new again, so none is left to
     * split, to raise, or to mark, not even of the [pairs] there are.
     */
    suspend fun clear(pairs: Int) = save(State(cardsSplit = true, asksRaised = true, smallWordsKnown = true, pairsSplit = pairs))

    /** One more of [kind] today, and of the one tense, topic, lesson, or text [of] when given. */
    private fun counted(s: State, kind: RoutineKind, day: Long = today(), of: String? = null): State {
        val counts = s.daily.on(day).toMutableMap()
        for (step in setOf(RoutineStep(kind), RoutineStep(kind, of))) counts[step] = (counts[step] ?: 0) + 1
        return s.copy(daily = DailyActivity(day, counts))
    }

    /** Notes that a routine's step [step] was done today, and not only some time before. */
    private fun doneToday(s: State, step: RoutineStep): State {
        val day = today()
        return s.copy(daily = DailyActivity(day, s.daily.on(day) + (step to 1)))
    }

    private fun change(next: (State) -> State) {
        show(next(state))
        unsaved += next
        writer.write("activity") {
            val (now, changes) = locked(this) { state to unsaved.size }
            save(now)
            locked(this) { unsaved.subList(0, changes).clear() }
        }
    }

    private fun show(s: State) {
        state = s
        _totals.value = s.totals
        _daily.value = s.daily
        _routineDays.value = s.routineDays
        _restDays.value = RestDays(s.restDays, s.restChecked)
    }

    private suspend fun save(s: State) = save(db, s)

    private suspend fun read(): State = read(db)

    companion object {
        // Names in activity_counts. They are stored names (docs/DATA.md), the same as the keys of
        // the preferences file the counts lived in before version 4.
        const val GENDER = "gender_right"
        const val MISTAKES = "mistake_drills"
        const val SITUATIONS = "situation_drills"
        const val CONJUGATION = "conjugation_right"
        const val EXPRESSIONS = "expressions_right"
        const val CONSTRUCTIONS = "constructions_right"
        const val LINKING = "linking_right"
        const val SMALL_WORDS = "small_words_right"
        const val WHICH_TENSE = "which_tense_right"
        const val DAY = "day"
        const val DAY_PREFIX = "day_"
        const val READ_TODAY_DAY = "read_today_day"
        const val CELEBRATED = "routine_celebrated"
        const val GOAL_CHECKED = "goal_checked"

        /** The streak looks no further back. */
        private const val MOST_REST_DAYS = 3_660L
        const val REST_CHECKED = "rest_checked"
        const val CARDS_SPLIT = "cards_split"
        const val ASKS_RAISED = "asks_raised"
        const val SMALL_WORDS_KNOWN = "small_words_known"
        const val PAIRS_SPLIT = "pairs_split"
        const val RESTORED = "restored"

        /** All of them, apart from those that begin with [DAY_PREFIX]. */
        internal val COUNTS = setOf(
            GENDER, MISTAKES, SITUATIONS, CONJUGATION, EXPRESSIONS, CONSTRUCTIONS, LINKING, SMALL_WORDS, WHICH_TENSE, DAY, READ_TODAY_DAY,
            CELEBRATED, GOAL_CHECKED, REST_CHECKED, CARDS_SPLIT, ASKS_RAISED, SMALL_WORDS_KNOWN, PAIRS_SPLIT, RESTORED,
        )

        internal suspend fun save(db: OuiDatabase, s: State) {
            db.progress().replaceActivity(
                counts = toCounts(s).map { (name, value) -> ActivityCountEntity(name, value) },
                readingsDone = s.totals.readingsDone.map { ReadingDoneEntity(it, s.totals.readingDates[it]) },
                readingsToday = s.readToday.map(::ReadingTodayEntity),
                routineDays = s.routineDays.map(::RoutineDayEntity),
                goalDays = s.goalDays.map(::GoalDayEntity),
                restDays = s.restDays.map(::RestDayEntity),
            )
        }

        internal suspend fun read(db: OuiDatabase): State {
            val dao = db.progress()
            val readings = dao.readingsDone().filter { it.readingId.isNotBlank() }
            val state = fromCounts(
                dao.activityCounts().associate { it.name to it.value },
                readingsDone = readings.map { it.readingId }.toSet(),
                readToday = dao.readingsToday().toSet(),
                routineDays = dao.routineDays().toSet(),
            )
            return state.copy(
                totals = state.totals.copy(readingDates = readings.mapNotNull { r -> r.doneAt?.let { r.readingId to it } }.toMap()),
                goalDays = dao.goalDays().toSet(),
                restDays = dao.restDays().toSet(),
            )
        }

        fun toCounts(s: State): Map<String, Long> = buildMap {
            put(GENDER, s.totals.genderRight.toLong())
            put(MISTAKES, s.totals.mistakeDrills.toLong())
            put(SITUATIONS, s.totals.situationDrills.toLong())
            put(CONJUGATION, s.totals.conjugationRight.toLong())
            put(EXPRESSIONS, s.totals.expressionsRight.toLong())
            put(CONSTRUCTIONS, s.totals.constructionsRight.toLong())
            put(LINKING, s.totals.linkingRight.toLong())
            put(SMALL_WORDS, s.totals.smallWordsRight.toLong())
            put(WHICH_TENSE, s.totals.whichTenseRight.toLong())
            if (s.daily.day != Long.MIN_VALUE) {
                put(DAY, s.daily.day)
                s.daily.counts.forEach { (step, n) -> if (n > 0) put(DAY_PREFIX + step.key, n.toLong()) }
            }
            if (s.readTodayDay != Long.MIN_VALUE) put(READ_TODAY_DAY, s.readTodayDay)
            if (s.celebratedDay != Long.MIN_VALUE) put(CELEBRATED, s.celebratedDay)
            if (s.goalChecked != Long.MIN_VALUE) put(GOAL_CHECKED, s.goalChecked)
            if (s.restChecked != Long.MIN_VALUE) put(REST_CHECKED, s.restChecked)
            if (s.cardsSplit) put(CARDS_SPLIT, 1)
            if (s.asksRaised) put(ASKS_RAISED, 1)
            if (s.smallWordsKnown) put(SMALL_WORDS_KNOWN, 1)
            if (s.pairsSplit > 0) put(PAIRS_SPLIT, s.pairsSplit.toLong())
            if (s.restored != Long.MIN_VALUE) put(RESTORED, s.restored)
        }

        fun fromCounts(counts: Map<String, Long>, readingsDone: Set<String>, readToday: Set<String>, routineDays: Set<Long>): State {
            fun int(name: String) = (counts[name] ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            return State(
                totals = ActivityTotals(
                    readingsDone = readingsDone.filterTo(LinkedHashSet()) { it.isNotBlank() },
                    genderRight = int(GENDER),
                    mistakeDrills = int(MISTAKES),
                    situationDrills = int(SITUATIONS),
                    conjugationRight = int(CONJUGATION),
                    expressionsRight = int(EXPRESSIONS),
                    constructionsRight = int(CONSTRUCTIONS),
                    linkingRight = int(LINKING),
                    smallWordsRight = int(SMALL_WORDS),
                    whichTenseRight = int(WHICH_TENSE),
                ),
                daily = DailyActivity(
                    counts[DAY] ?: Long.MIN_VALUE,
                    counts.keys.filter { it.startsWith(DAY_PREFIX) }
                        .mapNotNull { name -> RoutineStep.ofKey(name.removePrefix(DAY_PREFIX))?.let { it to int(name) } }
                        .filter { it.second > 0 }.toMap(),
                ),
                routineDays = routineDays,
                celebratedDay = counts[CELEBRATED] ?: Long.MIN_VALUE,
                readToday = readToday,
                readTodayDay = counts[READ_TODAY_DAY] ?: Long.MIN_VALUE,
                goalChecked = counts[GOAL_CHECKED] ?: Long.MIN_VALUE,
                restChecked = counts[REST_CHECKED] ?: Long.MIN_VALUE,
                cardsSplit = CARDS_SPLIT in counts,
                asksRaised = ASKS_RAISED in counts,
                smallWordsKnown = SMALL_WORDS_KNOWN in counts,
                pairsSplit = int(PAIRS_SPLIT),
                restored = counts[RESTORED] ?: Long.MIN_VALUE,
            )
        }
    }
}

/** These epoch days from a backup, without those that a damaged file has put outside any calendar: the pages that show dates would stop on them. */
private fun List<Long>.inCalendar(): Set<Long> = filterTo(LinkedHashSet()) { it in 0L..99_999L }
