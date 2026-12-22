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

package app.ouilearn.core.notes

import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters

/**
 * Searches the learner's notes: every word typed, in any order, anywhere in a note's title or text,
 * with or without accents. An empty search finds every note.
 */
class NoteSearch(query: String) {
    private val typed = fold(query).split(' ').filter { it.isNotEmpty() }

    val isEmpty: Boolean get() = typed.isEmpty()

    fun matches(title: String, text: String): Boolean {
        if (typed.isEmpty()) return true
        val note = fold(title) + "\n" + fold(text)
        return typed.all { it in note }
    }

    /** The line of [text] with the most of the words typed, from shortly before the first of them; the first line without any. */
    fun line(text: String): String {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val best = lines.maxByOrNull { line -> fold(line).let { folded -> typed.count { it in folded } } } ?: return ""
        val at = fold(best).let { folded -> typed.map(folded::indexOf).filter { it >= 0 }.minOrNull() ?: 0 }.coerceAtMost(best.length)
        if (at <= BEFORE * 2) return noteStart(best)
        return noteStart("…" + best.drop(best.indexOf(' ', at - BEFORE).takeIf { it in 0..<at }?.plus(1) ?: at))
    }

    private fun fold(text: String): String = foldAccents(plainCharacters(text)).lowercase().replace("œ", "oe").replace("æ", "ae")

    private companion object {
        /** How much of a line stands before the first word found in it. */
        const val BEFORE = 20
    }
}

/** The first line of a note that isn't empty. */
fun noteFirstLine(text: String): String = noteStart(text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty())

/** The first [length] characters or so of a note's text for a list: its lines without the empty ones, as one or with [between] them. */
fun noteStart(text: String, length: Int = 200, between: String = " "): String {
    val line = text.take(length * 2).lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(between)
    if (line.length <= length) return line
    val cut = line.lastIndexOf(' ', length).takeIf { it > length / 2 } ?: length
    return line.take(cut).dropLastWhile { it.isHighSurrogate() } + "…"
}
