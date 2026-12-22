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

/** Where the learner is in a text: its page, and the first paragraph in view on that page, both from 0. */
data class ReadingPosition(val page: Int, val paragraph: Int = 0) : Comparable<ReadingPosition> {
    /** The place further on in the text is the greater one. */
    override fun compareTo(other: ReadingPosition): Int = compareValuesBy(this, other, { it.page }, { it.paragraph })
}

/**
 * Where the learner stopped in each text they started and on which day, so it opens there again and
 * can be offered as unfinished for a while. Kept on the device like Today's Continue row, in a small
 * store of its own: one set of « id page:paragraph » values, and one of « id day » values that
 * versions before 2.0.0 don't have and don't read. A text read to its end is left out.
 */
class ReadingPositions(private val prefs: KeyValueStore, private val today: () -> Long = { todayEpochDay() }) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<Map<String, ReadingPosition>> = _current.asStateFlow()

    /** The day each text was last left, as an epoch day. Every text in [current] has one. */
    private var days = readDays()

    /** The texts read since the app started, the last one first, for telling apart those of one day. */
    private var latest = emptyList<String>()

    /** The texts whose place was kept last by a page opened at one of their sentences. */
    private var besides = emptySet<String>()

    fun of(id: String): ReadingPosition? = _current.value[id]

    /**
     * Whether the text left at [position] on one page has been read on since on another, to a place
     * further on or to its end. A page opened at a sentence doesn't count: going back from it returns
     * to what was being read.
     */
    fun readOnSince(id: String, position: ReadingPosition): Boolean =
        id !in besides && _current.value[id].let { it == null || it > position }

    /**
     * Saves where the learner is; the start of a text is the same as no position. [beside] is for a
     * page opened at a sentence.
     */
    fun save(id: String, position: ReadingPosition, beside: Boolean = false) {
        if (id.isBlank() || id.any { it.isWhitespace() }) return
        val clean = ReadingPosition(position.page.coerceAtLeast(0), position.paragraph.coerceAtLeast(0))
        if (clean == ReadingPosition(0, 0)) forget(id)
        besides = if (beside) besides + id else besides - id
        if (clean == ReadingPosition(0, 0)) return
        if (latest.firstOrNull() != id) latest = listOf(id) + (latest - id)
        val day = today()
        // Opening the text at the same place on another day is reading it again.
        if (_current.value[id] == clean && days[id] == day) return
        write(_current.value + (id to clean), days + (id to day))
    }

    /** Drops the position once the text is finished, or when the learner starts it again. */
    fun forget(id: String) {
        besides = besides - id
        if (id in _current.value) write(_current.value - id, days - id)
    }

    /**
     * The texts to offer to finish, the one read last first: started, not marked as read ([read]),
     * and left less than [UNFINISHED_DAYS] days ago. An older place is still kept for when the text
     * is opened.
     */
    fun unfinished(read: Set<String>): List<String> {
        val now = today()
        return _current.value.keys.filter { it !in read && now - dayOf(it, now) < UNFINISHED_DAYS }
            .sortedWith(compareByDescending<String> { dayOf(it, now) }.thenBy { latest.indexOf(it).let { at -> if (at < 0) latest.size else at } }.thenBy { it })
    }

    /** The epoch day the text was last left on, or null when it has no place. */
    fun leftOn(id: String): Long? = if (id in _current.value) dayOf(id, today()) else null

    /** A clock that was ahead can leave a day still to come, which would keep the text on offer until then. */
    private fun dayOf(id: String, now: Long): Long = minOf(days[id] ?: now, now)

    /** Files positions under the current IDs of renamed texts, as listed in `deck/ids.json`. */
    fun rename(table: IdTable) {
        val now = _current.value
        if (now.keys.none { table.isOld(it) }) return
        val next = now.filterKeys { !table.isOld(it) }.toMutableMap()
        val nextDays = days.filterKeys { it in next }.toMutableMap()
        // A position already kept under the new ID is the newer one.
        for ((old, position) in now) {
            val id = table.current(old)
            if (table.isOld(old) && id !in next) {
                next[id] = position
                days[old]?.let { nextDays[id] = it }
            }
        }
        write(next, nextDays)
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = emptyMap()
        days = emptyMap()
    }

    private fun write(positions: Map<String, ReadingPosition>, on: Map<String, Long>) {
        prefs.edit {
            putStringSet(KEY, positions.mapTo(HashSet()) { (id, p) -> "$id ${p.page}:${p.paragraph}" })
            putStringSet(KEY_DAYS, on.mapTo(HashSet()) { (id, day) -> "$id $day" })
        }
        days = on
        _current.value = positions
    }

    /** A place saved by an earlier version has no day, and gets the one it is first seen on here. */
    private fun readDays(): Map<String, Long> {
        val positions = _current.value
        if (positions.isEmpty()) return emptyMap()
        val now = today()
        val saved = prefs.stringSet(KEY_DAYS).orEmpty()
            .mapNotNull { raw -> raw.substringAfter(' ', "").toLongOrNull()?.let { raw.substringBefore(' ') to it } }
            .toMap()
        // A clock that lost the date says nothing about the days saved, which are right again once it is set.
        if (now < CLOCK_LOST) return positions.keys.associateWith { saved[it] ?: now }
        val all = positions.keys.associateWith { minOf(saved[it] ?: now, now) }
        if (all != saved) prefs.edit { putStringSet(KEY_DAYS, all.mapTo(HashSet()) { (id, day) -> "$id $day" }) }
        return all
    }

    private fun read(): Map<String, ReadingPosition> = buildMap {
        for (raw in prefs.stringSet(KEY).orEmpty()) {
            val id = raw.substringBefore(' ', "")
            val position = parse(raw.substringAfter(' ', "")) ?: continue
            if (id.isNotEmpty()) put(id, position)
        }
    }

    companion object {
        // The store's keys; stored names (docs/DATA.md).
        const val KEY = "positions"
        const val KEY_DAYS = "days"

        /** How many days a text left halfway is offered for, the day it was left included. */
        const val UNFINISHED_DAYS = 14

        /** 1 October 2024, before the first version of the app. */
        private const val CLOCK_LOST = 19_997L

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
