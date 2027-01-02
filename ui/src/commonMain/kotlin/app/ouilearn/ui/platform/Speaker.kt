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

import app.ouilearn.core.text.Punctuation
import app.ouilearn.data.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/** How a text read aloud came to its end. */
enum class SpeechEnd {
    /** Read to the end. */
    Finished,

    /** Stopped, by the app or by another sound. */
    Stopped,

    /** The device has nothing to read French with. */
    NoVoice,

    /** The voice is there, and didn't read. */
    Failed,

    /** The device keeps its sound for something else, such as a call. */
    Busy,
}

/** That the voice has come to the word [at] this many characters into [text]. */
data class Said(val text: String, val at: Int)

/** Reads French aloud with the device's text-to-speech voice, one text at a time. */
interface Speaker {
    /** The normalized text currently being read aloud, or null when idle. */
    val speaking: StateFlow<String?>

    /** The word the voice is at, or was at last, on devices that tell. */
    val lastSaid: StateFlow<Said?> get() = NOTHING_SAID

    /**
     * Tells each time a word from [speak] or [say] stays unread, and why: [SpeechEnd.NoVoice],
     * [SpeechEnd.Failed], or [SpeechEnd.Busy]. [read] returns that instead.
     */
    val unread: Flow<SpeechEnd> get() = emptyFlow()

    /** Reads [text], a word or a sentence as a card writes it; the same text again stops it. */
    fun speak(text: String, settings: Settings) = say(speakable(text), settings)

    /** Reads [text] as it is written, in the accent and at the speed [settings] ask for; the same text again stops it. */
    fun say(text: String, settings: Settings)

    /**
     * Reads [texts] as they are written, one after the other, and returns how that ended. [onStart]
     * gives the index of each as its turn comes. Other audio is held back for the whole of it.
     * Cancelling the caller stops the reading, and so do [speak], [say], and [stop], as [SpeechEnd.Stopped].
     */
    suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd

    fun stop()

    /** Whether the learner can choose the computer's voice ([Settings.computerVoice]) over the one the app brings. */
    suspend fun offersComputerVoice(): Boolean = false

    companion object {
        private val NOTHING_SAID = MutableStateFlow<Said?>(null)

        /** [text] as it is read aloud, which is also what a dictation is checked against. */
        fun speakable(text: String): String = Punctuation.said(text)

        /**
         * A paragraph of a text as it is read aloud: as it is written, brackets included. It is empty for a
         * line of stars or dashes between two parts, which a voice would name one by one.
         */
        fun paragraph(text: String): String = text.replace(CUT, "").trim().takeIf { it.any(Char::isLetterOrDigit) }.orEmpty()

        /**
         * Where a passage is left out, which a voice would spell out or say as « points de suspension », and the
         * number of a note, as in an article copied from Wikipedia.
         */
        private val CUT = Regex("\\s*+\\[(?:…|\\d{1,3})]")
    }
}
