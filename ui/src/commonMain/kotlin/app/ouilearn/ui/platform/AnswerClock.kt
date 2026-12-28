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

package app.ouilearn.ui.platform

import kotlin.concurrent.Volatile

/**
 * The clock that answers are timed by. It stands still while the app is in the background, where a card
 * left open would count as study. A page over the card, such as the word's own, doesn't stop it.
 */
class AnswerClock {
    private class Setting(val behind: Long, val stoppedAt: Long?)

    @Volatile
    private var setting = Setting(behind = 0, stoppedAt = null)

    /** In milliseconds, to take from a later reading. */
    fun now(): Long = setting.let { (it.stoppedAt ?: nowMillis()) - it.behind }

    /** The app has gone to the background. */
    fun stop() {
        if (setting.stoppedAt == null) setting = Setting(setting.behind, nowMillis())
    }

    /** The app is on screen again. */
    fun goOn() {
        val stopped = setting.stoppedAt ?: return
        setting = Setting(setting.behind + nowMillis() - stopped, stoppedAt = null)
    }
}
