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

import app.ouilearn.core.progress.IdTable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the learner is in a long text: its page, and the first paragraph in view on that page, both from 0. */
data class ReadingPosition(val page: Int, val paragraph: Int = 0)

/**
 * Where the learner stopped in each long text they started, so it opens there again and Reading
 * can list it under Continue reading. Kept on the device like Today's Continue row, in a small
 * store of its own, as one set of « id page:paragraph » values. A text read to its end is left out.
 */
class ReadingPositions(private val prefs: KeyValueStore) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<Map<String, ReadingPosition>> = _current.asStateFlow()

    fun of(id: String): ReadingPosition? = _current.value[id]

    /** Saves where the learner is; the start of a text is the same as no position. */
    fun save(id: String, position: ReadingPosition) {
        if (id.isBlank() || id.any { it.isWhitespace() }) return
        val clean = ReadingPosition(position.page.coerceAtLeast(0), position.paragraph.coerceAtLeast(0))
        if (clean == ReadingPosition(0, 0)) return forget(id)
        if (_current.value[id] == clean) return
        write(_current.value + (id to clean))
    }

    /** Drops the position once the text is finished, or when the learner starts it again. */
    fun forget(id: String) {
        if (id in _current.value) write(_current.value - id)
    }

    /** Files positions under the current IDs of renamed texts, as listed in `deck/ids.json`. */
    fun rename(table: IdTable) {
        val now = _current.value
        if (now.keys.none { table.isOld(it) }) return
        val next = now.filterKeys { !table.isOld(it) }.toMutableMap()
        // A position already kept under the new ID is the newer one.
        for ((old, position) in now) {
            if (table.isOld(old) && table.current(old) !in next) next[table.current(old)] = position
        }
        write(next)
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = emptyMap()
    }

    private fun write(positions: Map<String, ReadingPosition>) {
        prefs.edit { putStringSet(KEY, positions.mapTo(HashSet()) { (id, p) -> "$id ${p.page}:${p.paragraph}" }) }
        _current.value = positions
    }

    private fun read(): Map<String, ReadingPosition> = buildMap {
        for (raw in prefs.stringSet(KEY).orEmpty()) {
            val id = raw.substringBefore(' ', "")
            val position = parse(raw.substringAfter(' ', "")) ?: continue
            if (id.isNotEmpty()) put(id, position)
        }
    }

    companion object {
        /** The store's one key; a stored name (docs/DATA.md). */
        const val KEY = "positions"

        /** « 3:12 » to page 3, paragraph 12; anything else, such as a damaged value, to null. */
        fun parse(raw: String): ReadingPosition? {
            val parts = raw.split(':')
            if (parts.size != 2) return null
            val page = parts[0].toIntOrNull() ?: return null
            val paragraph = parts[1].toIntOrNull() ?: return null
            if (page < 0 || paragraph < 0) return null
            return ReadingPosition(page, paragraph)
        }
    }
}
