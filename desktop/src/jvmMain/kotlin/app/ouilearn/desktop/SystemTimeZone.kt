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

package app.ouilearn.desktop

import java.util.TimeZone

/**
 * Follows the computer's time zone while OuiLearn runs. Java reads the time zone once and keeps it
 * until it quits, so a laptop taken abroad with the app in the tray would go on counting study days
 * and reminders by the clock at home. [refresh] asks the system again.
 *
 * A time zone given to Java at start (`-Duser.timezone`) is kept: [noteStart] sees it before Java
 * fills the property in itself.
 */
object SystemTimeZone {
    /** Null until [noteStart], and then nothing changes: tests and other callers keep Java's own default. */
    @Volatile
    private var pinned: Boolean? = null

    /** Call first thing in main, before anything reads the time zone. */
    fun noteStart() {
        pinned = !System.getProperty(PROPERTY).isNullOrEmpty()
    }

    /** Reads the system's time zone again; true when it changed. */
    fun refresh(): Boolean {
        if (pinned != false) return false
        val before = TimeZone.getDefault().id
        synchronized(this) {
            // With neither the property nor a default, Java asks the system, as it does at start.
            System.clearProperty(PROPERTY)
            TimeZone.setDefault(null)
            TimeZone.getDefault()
        }
        return TimeZone.getDefault().id != before
    }

    /** For tests: what [noteStart] would have seen. */
    internal fun pinForTest(value: Boolean?) {
        pinned = value
    }

    private const val PROPERTY = "user.timezone"
}
