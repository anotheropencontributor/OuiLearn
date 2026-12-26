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

/**
 * The offer to learn fewer new words a day, made once to someone who has more reviews due than their daily
 * maximum. That is the point where new words pause ([Settings.pauseNewWhenBehind]), and with fewer of them
 * they pause less often. It is kept in [Settings.declinedOffers] once it is answered, either way.
 */
object FewerNew {
    /** Stored, so it must never change. */
    const val KEY = "fewer-new"

    /**
     * The study days since the learner last studied, at most. Reviews pile up for anyone over a few days
     * away. Someone who has just studied and still has more than the maximum gets too many of them.
     */
    private const val RECENT = 2

    /**
     * What is offered in place of [perDay] new cards: half, as from one pace in setup to the next, or null when
     * there is no lower number but none. For simulated learners, a third fewer still had them pause on most days.
     */
    fun of(perDay: Int): Int? = (perDay - perDay / 2).takeIf { it in 1 until perDay }

    /** Whether the day of [due] is one to ask on, apart from what the learner has done of it. */
    internal fun applies(settings: Settings, due: Due): Boolean =
        KEY !in settings.declinedOffers && settings.pauseNewWhenBehind && due.held > 0 && !due.onBreak && of(settings.newPerDay) != null

    /** Whether the learner studied so shortly [before] today that no days away explain what waits. */
    internal fun isRecent(before: StudiedDay?): Boolean = before != null && before.daysAgo <= RECENT

    /** [settings] with [perDay] new cards a day from now on, or as many as before for null. Nobody is asked again. */
    fun choose(settings: Settings, perDay: Int?): Settings =
        (if (perDay == null) settings else settings.withNewPerDay(perDay)).let { it.copy(declinedOffers = it.declinedOffers + KEY) }
}
