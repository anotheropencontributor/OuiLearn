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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Notes when a learner comes back from a break and when that break is over ([Settings.afterBreak]).
 * It follows the reviews from the start of the app, so a break is noted before its first answer. Until
 * [cardsAreThere] returns it waits: without its words, a database has no cards due, which looks like the end of a break.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BreakTracker(
    private val study: StudyRepository,
    private val settings: SettingsRepository,
    scope: CoroutineScope,
    private val log: (message: String, error: Throwable) -> Unit = { _, _ -> },
    private val clock: () -> Long = ::nowMillis,
    looks: Flow<Unit> = emptyFlow(),
    cardsAreThere: suspend () -> Unit = {},
) {
    init {
        scope.launch {
            cardsAreThere()
            settings.counted.flatMapLatest { s ->
                if (!s.onboarded) emptyFlow() else studyDays(s.dayStartHour, clock, looks).flatMapLatest { (_, start) -> study.observeBreak(s, start).map { Standing(s, start, it) } }
            }.collectLatest(::note)
        }
    }

    /** The break the learner is back from on the study day from [start], if any, by the settings [read]. */
    private class Standing(val read: Settings, val start: Long, val back: StudyRepository.OnBreak?)

    /**
     * The last answer of someone who is away again before the pile is down. That is another break, noted
     * once they answer: until then it may be a clock that is ahead, which must not end the break they are in.
     */
    private var again: Long? = null

    /**
     * The last answer before a break that couldn't be noted, on a full device say. The next answer can be
     * saved before the note is tried again, and from then on nothing else tells of the break.
     */
    private var unnoted: Long? = null

    private suspend fun note(now: Standing) {
        val read = now.read
        val noted = read.afterBreak
        // A clock that is behind, as after an empty battery, sees no cards waiting. That ends no break.
        if (noted != null && noted >= StudyDay(read.dayStartHour).end(now.start)) return
        while (true) {
            try {
                val last = if (now.back != null) study.lastAnswer(read, now.start) else null
                if (noted != null && now.back?.away == true) {
                    again = last
                    return
                }
                val breakFrom = when {
                    noted == null -> last ?: unnoted?.takeIf { study.isBreakAfter(read, it) }
                    last == null -> null
                    else -> again?.takeIf { study.isBreakAfter(read, it) } ?: noted
                }
                unnoted = breakFrom.takeIf { noted == null }
                // Settings changed since, by a restore for one, are read again and bring the answer for them.
                if (breakFrom != noted) settings.record { if (it.counted() == read) it.after(breakFrom) else it }
                else again = null
                return
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log("Could not note a break", e)
            }
            delay(RETRY_MS)
        }
    }

    /** What was chosen for the last break goes with it. A spread can be chosen before the first answer after this one. */
    private fun Settings.after(breakFrom: Long?): Settings {
        val chosen = breakFrom != null && spreadAfter == breakFrom
        return copy(
            afterBreak = breakFrom,
            newWordsBack = null,
            newWordsLater = null,
            spreadAfter = spreadAfter.takeIf { chosen },
            spreadPerDay = spreadPerDay.takeIf { chosen },
        )
    }

    private companion object {
        const val RETRY_MS = 60_000L
    }
}
