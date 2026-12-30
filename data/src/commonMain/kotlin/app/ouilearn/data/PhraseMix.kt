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
 * phrase: a few words, then a phrase, while both last. Where [left] says how many of each a group still
 * has, it shares the phrases out over the group instead, so that no long run of them is left at its end.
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
 * With one phrase in [every], they are lent from the mix: words come alone afterwards until it has caught up.
 * [early] is how many of a group's first cards have a phrase in every two. It is for a group that is shared out.
 */
internal fun <T> mixPhrases(
    words: List<T>,
    phrases: List<T>,
    every: Int,
    group: (T) -> Int,
    opening: (Int) -> Int = { 0 },
    early: (Int) -> Int = { 0 },
    left: (Int) -> Left? = { null },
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
    var shared: Shared? = null
    while (w < words.size || p < phrases.size) {
        val wordGroup = words.getOrNull(w)?.let(group)
        val phraseGroup = phrases.getOrNull(p)?.let(group)
        val next = minOf(wordGroup ?: Int.MAX_VALUE, phraseGroup ?: Int.MAX_VALUE)
        if (next != current) {
            current = next
            val s = started(next)
            wordsStarted = s.words
            shared = left(next)?.let { Shared(it.words, it.phrases, cards = s.words + s.phrases, early = early(next)) }
            phrasesStarted = if (shared != null) s.phrases else maxOf(s.phrases, s.words / gap - 1)
            toOpenWith = if (s.words == 0) opening(next) else 0
        }
        val phrase = phraseGroup == next &&
            (wordGroup != next || phrasesStarted < toOpenWith || shared?.phraseIsNext ?: ((phrasesStarted + 1) * gap <= wordsStarted))
        shared?.take(phrase)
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

/**
 * A group's phrases shared out over it. A phrase comes at every nth card, counting back from the group's last, and what is
 * left of both gives the n. So a session that is built again goes on as it was, and a learner who has started more of one
 * kind gets a little more of the other from then on, never a long run of it. Where phrases are few, one still comes in every
 * [PHRASE_EVERY], and they end before the words: C2 has one to forty words, which take years. [cards] is how many
 * of the group they have started, for the [early] ones.
 */
private class Shared(private var words: Int, private var phrases: Int, private var cards: Int, private val early: Int) {
    val phraseIsNext: Boolean
        get() = when {
            cards < early -> cards % 2 == 1
            phrases <= words -> isTurnOf(phrases, most = PHRASE_EVERY)
            else -> !isTurnOf(words)
        }

    /** Whether the rarer kind, with [few] left, comes at this card. It comes at every [most]th at least. */
    private fun isTurnOf(few: Int, most: Int = Int.MAX_VALUE): Boolean {
        val all = words + phrases
        // Rounded up: with 3.2 cards to a phrase, one in four comes until exactly three are left to each, and then one in three.
        val every = ((all + few - 1) / few.coerceAtLeast(1)).coerceAtMost(most)
        return every > 0 && (all - 1) % every == 0
    }

    fun take(phrase: Boolean) {
        if (phrase) phrases-- else words--
        cards++
    }
}

/** Words and phrases of a level that the learner has started. */
internal data class Started(val words: Int, val phrases: Int)

/** Words and phrases of a level that the learner has not started, of those they study. */
internal data class Left(val words: Int, val phrases: Int)
