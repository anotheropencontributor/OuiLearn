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

/** A routine that is in use, and the [weeksOff] of the course it is a week of. */
data class RoutineInUse(val routine: Routine, val weeksOff: WeeksOff = WeeksOff()) {
    /** Whether [day] is in a week off. */
    fun isOff(day: Long): Boolean = weeksOff.rests(day, routine.week)

    /** Whether [day] has a step that repeats, and isn't in a week off. */
    fun asksOn(day: Long): Boolean = !isOff(day) && routine.isRoutineDay(Routine.isoDayOf(day))
}

/**
 * Several routines as one, with each step once and on every day that any of them has it. A learner who
 * practises for one has practised for all, so a step asks for the most that one of them does and not for the
 * sum. A lesson or text is asked for from the first day that one asks for it. The goals and the switches are
 * those of the first routine. It can have more steps than one routine may, so it is never saved.
 */
fun together(routines: List<Routine>): Routine {
    val first = routines.first()
    if (routines.size == 1) return first
    val days = routines.flatMapTo(HashSet()) { r -> r.items.filterNot { it.kind.named }.flatMap(r::daysOf) }
        .ifEmpty { routines.flatMapTo(HashSet()) { it.days } }
    val items = routines.flatMap { r -> r.items.map { if (it.kind.named) it else it.copy(days = r.daysOf(it)) } }
        .groupBy { it.step }.values.map { same ->
            val one = same.first()
            if (one.kind.named) (same.firstOrNull { it.from == null } ?: same.minBy { it.from!! }).copy(again = same.any { it.again })
            else one.copy(target = same.maxOf { it.target }, days = same.flatMapTo(HashSet()) { it.days.orEmpty() }.takeIf { it != days })
        }
    return Routine(first.enabled, days.sorted().toSet(), items, first.goals, first.remindOnRoutineDaysOnly, first.confetti)
}

/**
 * How far the learner is with these routines on [day], as [Routine.status] says it for one. Only those that ask
 * for something that day have their steps in it. When none does, all of them show what they have, for whoever wants
 * to go on anyway. The day is done once each of them is.
 */
fun List<RoutineInUse>.status(counts: Map<RoutineStep, Int>, isoDay: Int, done: Set<RoutineStep> = emptySet(), day: Long = Long.MAX_VALUE): RoutineStatus {
    val on = first().routine.enabled
    // One without steps yet has nothing to wait for.
    val each = filter { it.routine.items.isNotEmpty() }.ifEmpty { this }.map { it to it.routine.copy(enabled = on).status(counts, isoDay, done, day, off = it.isOff(day)) }
    each.singleOrNull()?.let { return it.second }
    val shown = (each.filter { it.second.reminds }.ifEmpty { each.filterNot { it.first.isOff(day) } }.ifEmpty { each }).map { it.second }
    val steps = shown.flatMap { it.items }.groupBy { it.item.step }.values.map { same ->
        // One that a routine wants once more is done when that is.
        val most = same.maxBy { it.item.target }
        ItemStatus(most.item.copy(again = same.any { it.item.again }), same.minOf { it.done })
    }
    return RoutineStatus(
        items = steps,
        routineDay = each.any { it.second.routineDay },
        reminds = each.any { it.second.reminds },
        finished = each.all { it.second.finished },
        namedDone = each.any { it.second.namedDone } && each.all { (use, status) -> status.namedDone || use.routine.items.none { it.kind.named } },
    )
}

/** The routines of these that ask for something on [day], each with only its steps of that day. */
fun List<RoutineInUse>.askingOn(isoDay: Int, done: Set<RoutineStep> = emptySet(), day: Long = Long.MAX_VALUE): List<Routine> =
    map { it.routine to it.routine.copy(enabled = true).status(emptyMap(), isoDay, done, day, off = it.isOff(day)) }
        .filter { (_, status) -> status.reminds }.map { (routine, status) -> routine.copy(items = status.items.map { it.item }) }

/** The number that tells each of these routines without a name from the others, from 1 in their order. Null for one with a name, and for the only one without. */
fun List<Routine>.numbers(): List<Int?> {
    val nameless = filter { it.name == null }
    return map { one -> nameless.indexOfFirst { it === one }.takeIf { it >= 0 && nameless.size > 1 }?.plus(1) }
}

/** The steps of [left] in turn: the next one of each of these routines, before a second one of any. */
fun List<Routine>.inTurn(left: List<RoutineStep>): List<RoutineStep> {
    val each = map { routine -> routine.items.map { it.step }.filter { it in left } }
    return left.indices.flatMap { n -> each.mapNotNull { it.getOrNull(n) } }.distinct()
}

/** Which of these routines ask for each step, by their place in the list. */
fun List<Routine>.askedBy(): Map<RoutineStep, List<Int>> =
    flatMapIndexed { at, routine -> routine.items.map { it.step to at } }.groupBy({ it.first }, { it.second })

/** The most steps besides flashcards and new words that a day of the week has with these [routines] in use. A lesson or text that isn't [done] can be on any day. */
fun fullestDay(routines: List<Routine>, done: Set<RoutineStep>): Int {
    val all = together(routines)
    val steps = all.items.filterNot { it.kind.linked || it.kind.named && !it.again && it.step in done }
    return (1..7).maxOf { day -> steps.count { it.kind.named || day in all.daysOf(it) } }
}
