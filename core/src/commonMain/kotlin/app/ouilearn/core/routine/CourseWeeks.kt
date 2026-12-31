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
 * A [course] after a week was added to it, moved, or taken out. [numbers] has the number that each week
 * had, with the one it has now, and [added] is the number of the new week.
 */
data class ChangedWeeks(val course: Course, val numbers: Map<Int, Int>, val added: Int? = null) {
    /**
     * [before], which this came from, once more. What was changed in the weeks since then, in [now], stays.
     * Null when weeks of [now] have come or gone since, so that nobody can tell which is which.
     */
    fun undone(before: Course, now: Course): Course? {
        if (now.weeks.map { it.number } != course.weeks.map { it.number }) return null
        return now.copy(
            weeks = before.weeks.map { old ->
                val here = numbers[old.number] ?: return@map old
                val since = now.week(here)
                if (since == null || since == course.week(here)) old else since.at(old)
            },
        )
    }
}

/** The place of a week: its number and the day it starts on. The weeks go from one to another. */
private class Place(val number: Int, val start: Long?)

private val CourseWeek.place get() = Place(number, start)
private fun CourseWeek.at(place: Place) = copy(number = place.number, start = place.start)
private fun CourseWeek.at(other: CourseWeek) = at(other.place)

/** Whether this is a week off in the calendar, such as a holiday. The class moves around it, and it keeps its dates. */
private val CourseWeek.keepsDates get() = start != null && items.isEmpty()

/**
 * This with a week after the one with the number [after]: a [copy] of that one, or one without steps. The
 * weeks after it start as much later as it takes, and those off keep their dates. So the new one comes
 * after a week off that follows. Where the dates leave a week free, it goes there and nothing else moves.
 * Null when there is no such week or no room for another.
 */
fun Course.adding(after: Int, copy: Boolean = false): ChangedWeeks? {
    val at = weeks.indexOfFirst { it.number == after }
    if (at < 0 || weeks.size >= Course.MAX_WEEKS) return null
    val above = weeks[at]
    val below = weeks.drop(at + 1)
    val new = CourseWeek(0).let { if (copy) above.copy(number = 0) else it }
    val end = above.start?.plus(WEEK)
    val next = below.firstOrNull()
    val free = when {
        next == null -> true
        end == null -> next.start == null && next.number > after + 1
        else -> !above.keepsDates && next.start != null && next.start > end
    }
    if (free) {
        val by = if (next?.number == after + 1) 1 else 0
        return changed(weeks.take(at + 1).map { it to it } + (new to new.copy(number = after + 1, start = end)) + below.map { it to it.copy(number = it.number + by) })
    }
    val moving = below.filterNot { it.keepsDates }
    val last = weeks.last()
    val places = moving.map { it.place } + Place(last.number + 1, last.start?.plus(WEEK))
    return changed(weeks.filterNot { it in moving }.map { it to it } + (listOf(new) + moving).zip(places) { week, place -> week to week.at(place) })
}

/**
 * This without the week [number]. The weeks after it move up into its place, and those off keep their
 * dates. Once the week is over on [today], it only goes: what came after it has its time already. Null when
 * there is no such week, or no other.
 */
fun Course.removing(number: Int, today: Long): ChangedWeeks? {
    val at = weeks.indexOfFirst { it.number == number }
    if (at < 0 || weeks.size == 1) return null
    val gone = weeks[at]
    val below = weeks.drop(at + 1)
    val starts = when {
        gone.start == null -> listOf(null)
        gone.keepsDates -> (gone.start until (below.firstNotNullOfOrNull { it.start }?.takeIf { it > gone.start } ?: (gone.start + WEEK)) step WEEK).toList()
        else -> listOf(gone.start)
    }.filter { it == null || today - it < WEEK }
    val others = weeks.filterNot { it.number == number }
    if (starts.isEmpty()) return changed(others.map { it to it })
    val moving = below.filterNot { it.keepsDates }
    val dates = starts + moving.map { it.start }
    val places = (listOf(number) + moving.map { it.number }).zip(dates, ::Place)
    return changed(others.filterNot { it in moving }.map { it to it } + moving.zip(places) { week, place -> week to week.at(place) })
}

/**
 * This with the week [number] one place [later], or earlier. It changes places with the next one that has
 * steps, past any week off, which keeps its dates. A week off itself changes places with the one beside it,
 * and takes as long as it did. Null when there is nowhere to go.
 */
fun Course.moving(number: Int, later: Boolean): ChangedWeeks? {
    val at = weeks.indexOfFirst { it.number == number }
    if (at < 0) return null
    val week = weeks[at]
    val way = if (later) at + 1..weeks.lastIndex else at - 1 downTo 0
    val to = way.firstOrNull { week.keepsDates || !weeks[it].keepsDates } ?: return null
    val other = weeks[to]
    val (first, second) = if (later) week to other else other to week
    if (!week.keepsDates || other.start == null) return changed(weeks.map { if (it == week) it to it.at(other) else if (it == other) it to it.at(week) else it to it })
    // The one that was second starts first now, and the other once that is over.
    val end = weeks.drop(maxOf(at, to) + 1).firstNotNullOfOrNull { it.start }
    val lasts = if (second.keepsDates && end != null && end > second.start!!) end - second.start else WEEK
    return changed(
        weeks.map {
            when (it) {
                first -> it to it.copy(number = second.number, start = first.start!! + lasts)
                second -> it to it.copy(number = first.number, start = first.start)
                else -> it to it
            }
        },
    )
}

/** This with the week [number] as many places on as [by] says, or back for less than zero. Null when it can't go that far. */
fun Course.moving(number: Int, by: Int): ChangedWeeks? {
    var now = ChangedWeeks(this, weeks.associate { it.number to it.number })
    repeat(if (by < 0) -by else by) {
        val step = now.numbers[number]?.let { now.course.moving(it, later = by > 0) } ?: return null
        now = ChangedWeeks(step.course, now.numbers.mapValues { step.numbers.getValue(it.value) })
    }
    return now
}

/**
 * This from the Monday [day] on, or without dates when it is null. Every week moves by as much, those off too.
 * One without dates gets a week of the calendar for each number.
 */
fun Course.startingOn(day: Long?): Course {
    val first = start
    return copy(
        weeks = weeks.map { week ->
            when {
                day == null -> week.toSend().copy(start = null)
                // The plan for the first weeks can start on any day. Its lessons keep their order from Monday on.
                first != null -> week.toSend().copy(start = week.start?.let { it + day - first })
                else -> week.copy(start = day + WEEK * (week.number - weeks.first().number))
            }
        },
    )
}

/** Whether it began in a week before that of [today], so that whoever gets it now has missed some. */
fun Course.isUnderWay(today: Long): Boolean = start.let { it != null && it < Routine.mondayFor(today) } && weeks.size > 1

/**
 * [newer] with its weeks as far from its own dates as those here are, for a learner who has moved them. It is
 * null when the dates are the same or can't be compared. One week that both have is enough to tell. Whether they
 * are the dates of a class is as here too.
 */
fun Course.datesKeptIn(newer: Course): Course? {
    if (start == null) return if (newer.start == null) null else newer.startingOn(null).copy(ofClass = ofClass)
    val by = newer.weeks.firstNotNullOfOrNull { week -> week.start?.let { new -> week(week.number)?.start?.minus(new) } } ?: return null
    return if (by == 0L) null else newer.startingOn(newer.start!! + by).copy(ofClass = ofClass)
}

/** The number that each week of this has in [newer], for a course without dates, where only what a week holds can tell. With dates, a number is a week of the calendar. */
fun Course.numbersIn(newer: Course): Map<Int, Int> {
    val dated = (weeks + newer.weeks).any { it.start != null }
    fun CourseWeek.isLike(other: CourseWeek) = about == other.about && items == other.items
    return weeks.associate { week ->
        val same = if (dated || week.items.isEmpty() || newer.week(week.number)?.isLike(week) == true) null else newer.weeks.singleOrNull { it.isLike(week) }
        // A copy that was there before is another week.
        week.number to (same?.number?.takeIf { this.week(it)?.isLike(week) != true } ?: week.number)
    }
}

/** This with the [weeks] as they were and as they are now. The one that had no number is new. */
private fun Course.changed(weeks: List<Pair<CourseWeek, CourseWeek>>): ChangedWeeks {
    val sorted = weeks.sortedBy { it.second.number }
    // No message can have a higher number, so the last ones close up instead.
    val numbered = sorted.mapIndexed { i, (old, new) -> old.number to new.copy(number = minOf(new.number, CourseForm.MOST_WEEK - sorted.lastIndex + i)) }
    val numbers = numbered.associate { (old, new) -> old to new.number }
    return ChangedWeeks(copy(weeks = numbered.map { it.second }), numbers - 0, numbers[0])
}

private const val WEEK = 7L
