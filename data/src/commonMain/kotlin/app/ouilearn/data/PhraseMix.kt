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

/**
 * Puts expressions and idioms among the words of each level, so that one new card in [every] is a
 * phrase: a few words, then a phrase, while both last.
 *
 * [words] and [phrases] each come in their own order. [group] gives the place of a card's level in
 * the overall order (lower first), and a level's words and phrases are mixed only with each other,
 * so an easier level's phrases never wait behind a harder level's words. [started] says how many
 * words and phrases of a group the learner has already started, so the mix carries on across
 * sessions and days. A learner who started fewer phrases than the mix would have given, for
 * example after studying in random order, gets one phrase at once and then the usual mix, never a
 * long run of phrases to catch up.
 *
 * [opening] is how many phrases a group starts with when the learner has started no words of it yet.
 * They are lent from the mix: words come alone afterwards until it has caught up.
 */
internal fun <T> mixPhrases(
    words: List<T>,
    phrases: List<T>,
    every: Int,
    group: (T) -> Int,
    opening: (Int) -> Int = { 0 },
    started: (Int) -> Started,
): List<T> {
    val gap = (every - 1).coerceAtLeast(1)
    val out = ArrayList<T>(words.size + phrases.size)
    var w = 0
    var p = 0
    var current: Int? = null
    var wordsStarted = 0
    var phrasesStarted = 0
    var toOpenWith = 0
    while (w < words.size || p < phrases.size) {
        val wordGroup = words.getOrNull(w)?.let(group)
        val phraseGroup = phrases.getOrNull(p)?.let(group)
        val next = minOf(wordGroup ?: Int.MAX_VALUE, phraseGroup ?: Int.MAX_VALUE)
        if (next != current) {
            current = next
            val s = started(next)
            wordsStarted = s.words
            phrasesStarted = maxOf(s.phrases, s.words / gap - 1)
            toOpenWith = if (s.words == 0) opening(next) else 0
        }
        val phrase = phraseGroup == next &&
            (wordGroup != next || phrasesStarted < toOpenWith || (phrasesStarted + 1) * gap <= wordsStarted)
        if (phrase) {
            out += phrases[p++]
            phrasesStarted++
        } else {
            out += words[w++]
            wordsStarted++
        }
    }
    return out
}

/** Words and phrases of a level that the learner has started. */
internal data class Started(val words: Int, val phrases: Int)
