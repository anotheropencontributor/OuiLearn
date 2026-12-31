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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What was shared: a message with a routine or a text for Reading in it, a text for a note, or a word to look up. The names are stored. */
enum class SharedKind { Message, Note, LookUp }

@Serializable
data class WaitingText(val kind: SharedKind, val text: String)

/**
 * What other apps shared with OuiLearn before setup was done, the oldest first. A teacher's message is
 * often how someone gets the app, so it waits here until setup is over, also when the app is closed
 * before then. A text that the learner was asked about when something else was shared waits here too. It isn't in backups, and a restore leaves it alone.
 */
class WaitingTexts(private val prefs: KeyValueStore) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<List<WaitingText>> = _current.asStateFlow()

    /** Keeps [text]. What was shared twice is there once, and only the last word to look up. */
    fun add(text: WaitingText) {
        val others = _current.value.filter { it != text && (text.kind != SharedKind.LookUp || it.kind != SharedKind.LookUp) }
        write((others + text).takeLast(MOST))
    }

    fun remove(text: WaitingText) {
        if (text in _current.value) write(_current.value - text)
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = emptyList()
    }

    private fun write(texts: List<WaitingText>) {
        prefs.edit { if (texts.isEmpty()) remove(KEY) else putString(KEY, Json.encodeToString(texts)) }
        _current.value = texts
    }

    private fun read(): List<WaitingText> = try {
        prefs.string(KEY)?.let { Json.decodeFromString<List<WaitingText>>(it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    }

    internal companion object {
        const val KEY = "texts"

        /** Messages can be long, so only so many are kept. */
        const val MOST = 5
    }
}
