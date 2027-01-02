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

package app.ouilearn.core.text

import kotlin.math.abs

/**
 * How near other words are to one that was typed and found nothing: « bonjur » is a slip away from « bonjour », and
 * « oridnateur » from « ordinateur ». Accents, apostrophes, and hyphens don't count.
 */
class NearSpelling(typed: String) {
    private val letters = lettersOf(typed)
    private val most = when (letters.length) {
        in SHORTEST..<LONG -> 1
        in LONG..LONGEST -> 2
        else -> -1
    }
    private val typedOf = IntArray(ALPHABET).also { counts -> letters.forEach { if (it in 'a'..'z') counts[it - 'a']++ } }
    private val left = IntArray(ALPHABET)

    /** Whether enough was typed to guess from: a few letters are near too many words. */
    val isLongEnough: Boolean get() = most > 0

    /** The slips between what was typed and [word], null when there are too many for it to be a slip. */
    fun slips(word: String): Int? {
        if (!isLongEnough || abs(word.length - letters.length) > most + EXTRA || hasTooManyOthers(word)) return null
        val other = lettersOf(word)
        if (abs(other.length - letters.length) > most) return null
        return slips(letters, other).takeIf { it <= most }
    }

    /**
     * Whether [word] has more letters that weren't typed than slips allow. Nearly every word of the list does, and
     * is ruled out here without the copies that leaving out its accents makes.
     */
    private fun hasTooManyOthers(word: String): Boolean {
        typedOf.copyInto(left)
        var others = 0
        for (c in word) {
            val i = if (c in 'A'..'Z') c - 'A' else c - 'a'
            if (i in 0..<ALPHABET && --left[i] < 0 && ++others > most) return true
        }
        return false
    }

    /** Whether [word] starts with the letter typed, which few people get wrong. */
    fun startsAlike(word: String): Boolean = lettersOf(word).firstOrNull() == letters.firstOrNull()

    private companion object {
        const val SHORTEST = 5
        const val LONG = 8
        /** No word is as long, and a pasted text is not one. */
        const val LONGEST = 40
        /** The spaces, apostrophes, and hyphens that a word can have beside its letters, and « œ », which is two. */
        const val EXTRA = 6
        const val ALPHABET = 26

        fun lettersOf(text: String): String = BrowseSearch.letters(BrowseSearch.normalize(text, strictAccents = false))

        /** The letters added, left out, or changed, and the neighbours that changed places, each counted once. */
        fun slips(a: String, b: String): Int {
            val rows = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) rows[i][0] = i
            for (j in 0..b.length) rows[0][j] = j
            for (i in 1..a.length) {
                for (j in 1..b.length) {
                    val changed = rows[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                    rows[i][j] = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, changed)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) rows[i][j] = minOf(rows[i][j], rows[i - 2][j - 2] + 1)
                }
            }
            return rows[a.length][b.length]
        }
    }
}
