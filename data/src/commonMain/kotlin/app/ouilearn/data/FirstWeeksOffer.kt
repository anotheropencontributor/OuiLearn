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

import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.FirstWeeks
import app.ouilearn.core.routine.Routine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The plan of [FirstWeeks] as it is for this learner from [today] on, called [name], with what each week is [about]. */
suspend fun DataServices.firstWeeks(today: Long, name: String, about: List<String>): Course {
    deckReady.first { it }
    val s = settings.current()
    val lessons = content.lessons().lessons
    val started = deck.startedAmong(lessons.flatMapTo(HashSet()) { it.words })
    return FirstWeeks(
        s.startLevel, s.region, lessons, content.reading().texts,
        lessonsDone = lessonProgress.finished().keys,
        textsRead = activityProgress.totals.value.readingsDone,
        startedShare = { lesson -> if (lesson.words.isEmpty()) 0f else lesson.words.count { it in started }.toFloat() / lesson.words.size },
    ).startingOn(today, name, about)
}

/**
 * When the app offers the plan by itself, which it does once. It waits for the third study day: by then the
 * learner has seen cards come back, and is there to stay. It also waits until the day's cards are done, as
 * someone who doesn't get through them needs nothing more to do.
 */
object FirstWeeksOffer {
    /** Kept in [Settings.declinedOffers] once it is answered. Stored, so it must never change. */
    const val KEY = "first-weeks"

    /** The study days before the one it comes on. After more the learner has found a way of their own. */
    val STUDIED = 2..9

    /** So has someone who has done this many lessons and texts. */
    const val MOST_DONE = 10

    /** The days since the first card. Older progress isn't gone through for it each time the app starts. */
    const val DAYS = 21

    fun answered(settings: Settings): Settings = settings.copy(declinedOffers = settings.declinedOffers + KEY)

    /** Whether the learner still has the routine that everyone starts with, and no other, and hasn't been asked. */
    fun isOpen(settings: Settings, courses: List<KeptCourse>): Boolean =
        settings.onboarded && KEY !in settings.declinedOffers && courses.isEmpty() && settings.savedRoutines.isEmpty() && settings.besideRoutines.isEmpty() && settings.routine.name == null && settings.routine.asksTheSameAs(Routine())

    /** Whether now is the time, with [studiedBefore] study days before today, and [done] lessons and texts. */
    fun isTime(studiedBefore: Int, done: Int, today: TodayProgress): Boolean =
        studiedBefore in STUDIED && done < MOST_DONE && today.reviewedToday > 0 && today.dueReady == 0 && today.newAvailable == 0 && today.back == null
}

/** Whether to offer the plan now. What Today has to ask under Next for you, a higher level for one, comes first. */
@OptIn(ExperimentalCoroutinesApi::class)
fun DataServices.offersFirstWeeks(): Flow<Boolean> =
    combine(settings.settings, courses.observe(), FirstWeeksOffer::isOpen).distinctUntilChanged()
        .flatMapLatest { open -> if (open) flow { emit(stats.isNew(FirstWeeksOffer.DAYS)) } else flowOf(false) }
        .flatMapLatest { new ->
            if (!new) return@flatMapLatest flowOf(false)
            val done = combine(lessonProgress.records, lessonProgress.marks, activityProgress.totals) { records, marks, totals ->
                LessonProgress.done(records, marks).size + totals.readingsDone.size
            }
            combine(stats.daysStudiedBefore(), done, stats.today(), FirstWeeksOffer::isTime)
        }.distinctUntilChanged()
        .flatMapLatest { time -> if (time) settings.settings.map { study.offer(it) == null && deck.paused.offer() == null } else flowOf(false) }
        .distinctUntilChanged()
