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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Notes when a learner comes back from a break and when that break is over ([Settings.afterBreak]).
 * It follows the reviews from the start of the app, so a break is noted before its first answer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BreakTracker(
    private val study: StudyRepository,
    private val settings: SettingsRepository,
    scope: CoroutineScope,
    private val log: (message: String, error: Throwable) -> Unit = { _, _ -> },
    private val clock: () -> Long = ::nowMillis,
) {
    init {
        scope.launch {
            settings.settings.flatMapLatest { s ->
                if (!s.onboarded) emptyFlow() else studyDays(s.dayStartHour, clock).flatMapLatest { (_, start) -> study.observeOnBreak(s, start).map { Standing(s, start, it) } }
            }.collectLatest(::note)
        }
    }

    /** Whether the learner is back from a break on the study day from [start], by the settings [read]. */
    private class Standing(val read: Settings, val start: Long, val onBreak: Boolean)

    private suspend fun note(now: Standing) {
        val read = now.read
        val noted = read.afterBreak
        if (now.onBreak == (noted != null)) return
        // A clock that is behind, as after an empty battery, sees no cards waiting. That ends no break.
        if (noted != null && noted >= StudyDay(read.dayStartHour).end(now.start)) return
        while (true) {
            try {
                val last = if (now.onBreak) study.lastAnswer(read, now.start) else null
                // Settings changed since, by a restore for one, are read again and bring the answer for them.
                settings.record { if (it == read) it.copy(afterBreak = last) else it }
                return
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log("Could not note a break", e)
            }
            delay(RETRY_MS)
        }
    }

    private companion object {
        const val RETRY_MS = 60_000L
    }
}
