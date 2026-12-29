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

package app.ouilearn.core.reading

import app.ouilearn.core.text.SentencePairs

/** A place in a text read aloud: [char] characters into the paragraph numbered [paragraph], both from 0. */
data class HeardPlace(val paragraph: Int, val char: Int = 0)

/**
 * The [paragraphs] of a text as a bar shows them. Each takes the part of it that its letters are of the
 * text, so the voice moves along it evenly. A voice can start at a sentence, and at nothing smaller.
 */
class HeardText(val paragraphs: List<String>) {
    private val before = paragraphs.runningFold(0) { sum, it -> sum + it.length }
    private val total = before.last().coerceAtLeast(1)
    private val sentences = paragraphs.map { SentencePairs.starts(it) }

    /** Where the paragraphs after the first begin on the bar, from 0 to 1. */
    val borders: List<Float> = before.drop(1).dropLast(1).map { it.toFloat() / total }

    /** How far along the bar [place] is, from 0 to 1. */
    fun along(place: HeardPlace): Float = (before[place.paragraph] + place.char.coerceIn(0, paragraphs[place.paragraph].length)).toFloat() / total

    /** The start of the sentence that is [along] the bar. */
    fun at(along: Float): HeardPlace {
        val char = (along.coerceIn(0f, 1f) * total).toInt().coerceAtMost(total - 1)
        val paragraph = before.indexOfLast { it <= char }.coerceIn(paragraphs.indices)
        return sentence(HeardPlace(paragraph, char - before[paragraph]))
    }

    /** The start of the sentence that [place] is in. */
    fun sentence(place: HeardPlace): HeardPlace = place.copy(char = sentences[place.paragraph].last { it <= place.char.coerceAtLeast(0) })

    /** The start of the sentence after the one [place] is in, or null in the last. */
    fun next(place: HeardPlace): HeardPlace? = sentences[place.paragraph].firstOrNull { it > place.char }?.let { place.copy(char = it) }
        ?: HeardPlace(place.paragraph + 1).takeIf { it.paragraph in paragraphs.indices }

    /** The start of the sentence before the one [place] is in, or null in the first. At the end of a paragraph, that is its last. */
    fun previous(place: HeardPlace): HeardPlace? {
        val start = if (place.char >= paragraphs[place.paragraph].length) place.char else sentence(place).char
        return sentences[place.paragraph].lastOrNull { it < start }?.let { place.copy(char = it) }
            ?: (place.paragraph - 1).takeIf { it >= 0 }?.let { HeardPlace(it, sentences[it].last()) }
    }
}
