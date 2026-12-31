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
 * The lessons and texts that weeks of a [Course] ask for, each once however many weeks have it, and those
 * of them that are [done]. One done before the routine was used counts, as it does on the routine's own
 * pages, and one that two routines ask for counts in both.
 */
data class CourseDone(val asked: List<RoutineStep>, val done: List<RoutineStep>) {
    fun asked(kind: RoutineKind): Int = asked.count { it.kind == kind }

    fun done(kind: RoutineKind): Int = done.count { it.kind == kind }
}

/**
 * How far [weeks] of this are, by the lessons and texts [done] so far. [inUse] is the routine in use when it
 * is a week of this: a lesson to do again in that week or a later one isn't done yet, whatever came before.
 * What [isHere] doesn't find, such as a text that was deleted, is left out of both numbers.
 */
fun Course.done(done: Set<RoutineStep>, inUse: Routine?, weeks: List<CourseWeek> = this.weeks, isHere: (RoutineStep) -> Boolean = { true }): CourseDone {
    fun waits(week: CourseWeek, item: RoutineItem): Boolean {
        val now = inUse?.week ?: return false
        return item.again && (week.number > now || week.number == now && inUse.items.any { it.step == item.step && it.again })
    }
    val named = weeks.flatMap { week -> week.items.filter { it.kind.named && isHere(it.step) }.map { week to it } }
    return CourseDone(
        asked = named.map { (_, item) -> item.step }.distinct(),
        done = named.filter { (week, item) -> item.step in done && !waits(week, item) }.map { (_, item) -> item.step }.distinct(),
    )
}

/** The topics that [weeks] of this practise, each once. */
fun Course.topics(weeks: List<CourseWeek> = this.weeks): List<String> =
    weeks.flatMap { it.items }.filter { it.kind == RoutineKind.Topic }.mapNotNull { it.of }.distinct()
