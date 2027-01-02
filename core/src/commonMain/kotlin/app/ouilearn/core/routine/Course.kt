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

package app.ouilearn.core.routine

/**
 * A routine that changes from week to week, such as one made for a course. It is kept whole beside the
 * learner's own routines, and the learner uses one week of it at a time. [name] is null when it has none.
 */
data class Course(
    val name: String?,
    val weeks: List<CourseWeek>,
    /** Lines that a later version of the app saved with it. This one can only keep them. */
    val later: List<String> = emptyList(),
    /** Whether its dates are those of a class, so that a learner who moves them is told so. */
    val ofClass: Boolean = false,
) {
    /** Whether it is [other], apart from what only a later version of the app knows of. */
    fun isSameAs(other: Course): Boolean = copy(later = other.later) == other

    /** The week that [day] is in, by the dates the weeks start on. */
    fun weekAt(day: Long): CourseWeek? = weeks.firstOrNull { it.start != null && day - it.start in 0..6 }

    /**
     * The week to use on [today], when [inUse] is the number of the one in use. With dates it is the week
     * of that day, or else the next to come. Sunday counts with the week after it, as for a routine that
     * arrives on one. Without dates, or once the last has passed, it is the week after the one in use.
     */
    fun next(today: Long, inUse: Int?): CourseWeek? {
        val day = if (Routine.isoDayOf(today) == 7) today + 1 else today
        return weekAt(day) ?: weekAt(today)
            ?: weeks.firstOrNull { it.start != null && it.start > day }
            ?: inUse?.let { number -> after(number).firstOrNull() ?: weeks.firstOrNull { it.number == number } }
            ?: weeks.firstOrNull { it.items.isNotEmpty() }
    }

    /** The weeks after [number] that have steps. */
    fun after(number: Int): List<CourseWeek> = weeks.filter { it.number > number && it.items.isNotEmpty() }

    /** The week that has started by [today], when it comes after the one [inUse] and has steps. */
    fun started(today: Long, inUse: Int): CourseWeek? = weekAt(today)?.takeIf { it in after(inUse) }

    /**
     * Whether the week [inUse] is the last one with steps, and the course has ended by [today]: the seven days of
     * its last week have passed, also when that is a week off. Without a date it never ends.
     */
    fun isOver(today: Long, inUse: Int): Boolean = after(inUse).isEmpty() && weeks.last().start.let { it != null && today - it > 6 }

    /** The lessons and texts of the weeks before the one [inUse], by the number of the week, that aren't in [done]. */
    fun unfinished(inUse: Int, done: Set<RoutineStep>): Map<Int, Int> = weeks.filter { it.number < inUse }
        .associate { week -> week.number to week.items.count { it.kind.named && it.step !in done } }.filterValues { it > 0 }

    /**
     * The weeks off that have a date. One without can't be told from the calendar, and the learner goes past
     * it. Each lasts until the next week, so that one line can stand for a holiday of two weeks, and for
     * seven days when no date says when that is.
     */
    val weeksOff: WeeksOff
        get() = WeeksOff(
            weeks.withIndex().filter { (_, week) -> week.start != null && week.items.isEmpty() && weekAt(week.start) == week }.associate { (i, week) ->
                val start = week.start!!
                val next = if (weeks.getOrNull(i + 1)?.start == null) null else weeks.mapNotNull { it.start }.filter { it > start }.minOrNull()
                (start until (next ?: (start + 7))) to week.number
            },
        )

    /** The day it starts on, or null without dates. */
    val start: Long? get() = weeks.firstNotNullOfOrNull { it.start }

    /** The last day of its last week, or null without dates. */
    val end: Long? get() = weeks.mapNotNull { it.start }.maxOrNull()?.plus(6)

    fun week(number: Int): CourseWeek? = weeks.firstOrNull { it.number == number }

    /** This with [week] in the place of the one with its number. */
    fun with(week: CourseWeek): Course = copy(weeks = weeks.map { if (it.number == week.number) week else it })

    /** This with the weeks of [newer], a later message of the same course that can have only some of them. */
    fun updatedBy(newer: Course): Course {
        val changed = newer.weeks.associateBy { it.number }
        return Course(newer.name ?: name, (weeks.filter { it.number !in changed } + newer.weeks).sortedBy { it.number }.take(MAX_WEEKS), later, ofClass || newer.ofClass)
    }

    /** [newer] in the place of this, for a later message that has every week there is now. */
    fun replacedBy(newer: Course): Course = Course(newer.name ?: name, newer.weeks, later, newer.ofClass)

    /**
     * The week to use of this, a newer copy of [before], on [today]. Whoever is in a later week than the
     * calendar has gone ahead, and stays there, unless this only starts once [before] has ended, as when a
     * course is taught again.
     */
    fun nextFor(today: Long, inUse: Int?, before: Course? = null): CourseWeek? {
        val next = next(today, inUse) ?: return null
        if (isTaughtAgain(before)) return next
        return inUse?.takeIf { next.start != null && it > next.number }?.let(::week)?.takeIf { it.items.isNotEmpty() } ?: next
    }

    /** Whether this only starts once [before], an older copy of it, has ended. */
    fun isTaughtAgain(before: Course?): Boolean = before?.end.let { it != null && start.let { new -> new != null && new > it } }

    /**
     * The week to use of [message], a later one of this, which makes it [sent]. One that corrects a week the learner
     * had, and isn't in now, has none for them unless it is that week's turn.
     */
    fun nextOf(message: Course, sent: Course, today: Long, inUse: Int?): CourseWeek? {
        val next = message.nextFor(today, inUse, this) ?: return null
        if (inUse == null || next.number == inUse || week(next.number) == null) return next
        return sent.nextFor(today, inUse, this)?.takeIf { message.week(it.number) != null }
    }

    /** This without [step] in any week. */
    fun without(step: RoutineStep): Course = copy(weeks = weeks.map { week -> week.copy(items = week.items.filterNot { it.step == step }) })

    companion object {
        const val MAX_WEEKS = 40
    }
}

/** The weeks off of a [Course], each number by the epoch days that are off. */
data class WeeksOff(private val weeks: Map<LongRange, Int> = emptyMap()) {
    /** The number of the week off that [day] is in, or null. */
    fun at(day: Long): Int? = weeks.entries.firstOrNull { day in it.key }?.value

    operator fun contains(day: Long): Boolean = at(day) != null

    /** Whether [day] asks for nothing of a learner who uses the week [inUse]. Whoever went on to a later one before its time has begun again. */
    fun rests(day: Long, inUse: Int?): Boolean = inUse != null && at(day).let { it != null && inUse <= it }
}

/**
 * One week of a [Course]: its [number], the day it starts on as an epoch day, what it is [about], and its
 * steps. It starts on a Monday in a routine that someone writes, and on any day in [FirstWeeks]. Each step
 * that repeats says its days. A lesson or text has the day of the week it is asked for from, or none for the
 * start of the week. A week without steps is a week off.
 */
data class CourseWeek(val number: Int, val start: Long? = null, val about: String? = null, val items: List<RoutineItem> = emptyList()) {
    /** The steps as a routine called [name], for the pages that show and change one. */
    fun routine(name: String?): Routine = Routine(items = items, name = name).sanitized()

    /** This week with the steps of [routine]. */
    fun with(routine: Routine): CourseWeek =
        copy(items = routine.items.map { if (it.kind.named) it.copy(from = null) else it.copy(days = routine.daysOf(it)) })

    /**
     * The routine to use for this week, with the dates that its lessons and texts wait for. [course] is the
     * ID the course is kept under.
     */
    fun toUse(name: String?, course: String): Routine {
        val dated = routine(name)
        return dated.copy(
            items = dated.items.map { item -> if (item.kind.named && start != null) item.copy(from = item.days?.singleOrNull()?.let { dayIn(start, it) }) else item },
            course = course,
            week = number,
        )
    }

    /** The [isoDay] of the week that begins on [start]. */
    private fun dayIn(start: Long, isoDay: Int): Long = start + (isoDay - Routine.isoDayOf(start) + 7) % 7

    /**
     * This week as a message says it, which knows no start but a Monday. One that starts on another day goes
     * without its date. The lessons keep their days between them, but come in their order from Monday on, and so
     * do the texts: whoever gets it would otherwise begin with the third lesson.
     */
    internal fun toSend(): CourseWeek {
        if (start == null || Routine.isoDayOf(start) == 1) return this
        val days = items.filter { it.kind.named }.groupBy { it.kind }.values.flatMap { same ->
            val dated = same.filter { it.days != null }.sortedBy { dayIn(start, it.days!!.single()) }
            dated.zip(dated.map { it.days!!.single() }.sorted()) { item, day -> item.step to setOf(day) }
        }.toMap()
        return copy(start = null, items = items.map { item -> days[item.step]?.let { item.copy(days = it) } ?: item })
    }

    /**
     * Whether everything [routine] asks for is in this week, as much and on the same days. A lesson that
     * was done and taken out since doesn't count as a change.
     */
    fun has(routine: Routine): Boolean {
        val own = routine(null)
        return routine.items.all { item ->
            val held = own.items.firstOrNull { it.step == item.step }
            held != null && (item.kind.named || (own.daysOf(held) == routine.daysOf(item) && (item.kind.linked || held.target == item.target)))
        }
    }
}
