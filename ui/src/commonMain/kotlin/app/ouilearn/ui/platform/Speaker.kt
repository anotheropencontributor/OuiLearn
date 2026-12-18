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

import app.ouilearn.data.Settings
import kotlinx.coroutines.flow.StateFlow

/** Reads French aloud with the device's text-to-speech voice, one text at a time. */
interface Speaker {
    /** The normalized text currently being read aloud, or null when idle. */
    val speaking: StateFlow<String?>

    /** Reads [text] in the accent and at the speed [settings] ask for; the same text again stops it. */
    fun speak(text: String, settings: Settings)

    fun stop()

    companion object {
        /** [text] as it is read aloud: without notes in brackets or "qqn" and "qqch", with a pause between two ways to say it. */
        fun speakable(text: String): String = text
            .replace(BRACKETED, "")
            .replace(WHAT_FOLLOWS, "")
            .replace(SOMEONE, "quelqu'un")
            .replace(SOMETHING, "quelque chose")
            .replace("…", "")
            .replace(SPACED_SLASH, ", ")
            .replace(SPACES, " ")
            .trim()

        // Reading asks for this for every paragraph on screen each time the voice starts or stops.
        private val BRACKETED = Regex("\\(.*?\\)")
        private val WHAT_FOLLOWS = Regex("\\s*\\+\\s*[^,;]*")
        private val SOMEONE = Regex("\\bqqn\\b")
        private val SOMETHING = Regex("\\bqqch\\b")
        private val SPACES = Regex("\\s+")
        private val SPACED_SLASH = Regex("\\s+/\\s+")
    }
}
