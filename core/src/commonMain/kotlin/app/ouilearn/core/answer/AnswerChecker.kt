/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core.answer

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.stripAccents

enum class Verdict { Correct, CorrectWithAccentSlip, WrongGender, Alternative, Close, Wrong }

data class AnswerResult(val verdict: Verdict, val matched: String?)

class AnswerChecker(private val strictAccents: Boolean = false) {

    /** [sameMeaning] lists other cards' words with the same English meaning; they count as alternatives. */
    fun checkFrench(input: String, entry: Entry, region: Region, sameMeaning: List<String> = emptyList()): AnswerResult {
        val typed = input.trim()
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        val (typedArticle, typedBody) = splitArticle(typed)

        val expected = entry.termFor(region)
        val primary = buildList {
            add(expected to entry.genderFor(region))
            add(entry.term to entry.gender)
            entry.variants.filter { it.region == Region.All || it.region == region }.forEach { add(it.term to it.gender) }
        }.distinctBy { it.first }
        val others = ((entry.variants + entry.synonyms).map { it.term } + sameMeaning).filterNot { term -> primary.any { it.first == term } }

        for ((candidate, gender) in primary) {
            val verdict = compare(typedBody, candidate) ?: continue
            if (typedArticle != null && gender != null && !articleMatches(typedArticle, gender)) {
                return AnswerResult(Verdict.WrongGender, candidate)
            }
            return AnswerResult(verdict, candidate)
        }
        if (others.any { val v = compare(typedBody, it); v == Verdict.Correct || v == Verdict.CorrectWithAccentSlip }) {
            return AnswerResult(Verdict.Alternative, expected)
        }
        primary.firstOrNull { isClose(typedBody, it.first) }?.let { return AnswerResult(Verdict.Close, it.first) }
        return AnswerResult(Verdict.Wrong, null)
    }

    fun checkEnglish(input: String, entry: Entry): AnswerResult {
        val typed = normalize(input, accents = false)
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        val options = entry.en.flatMap { splitOptions(it) }
        options.firstOrNull { normalize(it, accents = false) == typed }?.let { return AnswerResult(Verdict.Correct, it) }
        options.firstOrNull { isClose(typed, it, french = false) }?.let { return AnswerResult(Verdict.Close, it) }
        return AnswerResult(Verdict.Wrong, null)
    }

    private fun compare(typed: String, candidate: String): Verdict? {
        val forms = expandFrench(candidate)
        val strict = normalize(typed, accents = true)
        if (forms.any { normalize(it, accents = true) == strict }) return Verdict.Correct
        val loose = normalize(typed, accents = false)
        if (forms.any { normalize(it, accents = false) == loose }) {
            return if (strictAccents) Verdict.Wrong else Verdict.CorrectWithAccentSlip
        }
        return null
    }

    private fun isClose(typed: String, candidate: String, french: Boolean = true): Boolean {
        val keepAccents = french && strictAccents
        val a = normalize(typed, accents = keepAccents)
        val targets = if (french) expandFrench(candidate) else listOf(candidate)
        return targets.any { target ->
            val b = normalize(target, accents = keepAccents)
            val maxDist = if (b.length < 8) 1 else 2
            b.length >= 4 && kotlin.math.abs(a.length - b.length) <= maxDist && levenshtein(a, b) <= maxDist
        }
    }

    private fun expandFrench(candidate: String): List<String> {
        val cleaned = stripPlaceholders(candidate)
        val rawParts = cleaned.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }
        val parts = if (rawParts.size == 2 && ' ' in rawParts[0] && ' ' !in rawParts[1] && rawParts[1].lowercase() in TRAILING_LINK) {
            val base = rawParts[0].substringBeforeLast(' ')
            listOf(rawParts[0], "$base ${rawParts[1]}", base)
        } else {
            rawParts
        }
        return parts.flatMap { part ->
            if ("(e)" in part) listOf(part.replace("(e)", ""), part.replace("(e)", "e")) else listOf(part)
        }.map { splitArticle(it).second }.filter { it.isNotBlank() }.distinct()
    }

    private fun splitOptions(text: String): List<String> =
        (listOf(text) + text.split(';', ',')).flatMap { part ->
            val base = part.replace(PARENS, "").trim()
            val withoutTo = if (base.startsWith("to ", ignoreCase = true)) base.drop(3).trim() else base
            listOf(part.trim(), base, withoutTo)
        }.filter { it.isNotBlank() }.distinct()

    private fun stripPlaceholders(text: String): String {
        val base = text.replace(NON_FEM_PARENS, "").replace(PLUS_TAIL, "").trim()
        val cleaned = base.replace(PLACEHOLDER, "").trim()
        return if (cleaned.any(Char::isLetter)) cleaned else base
    }

    private fun splitArticle(text: String): Pair<String?, String> {
        val lower = text.lowercase()
        for (article in ARTICLES) {
            if (lower.startsWith(article)) return article.trim() to text.substring(article.length).trim()
        }
        return null to text
    }

    private fun articleMatches(article: String, gender: Gender) = when (article.removeSuffix("'")) {
        "le", "un" -> gender == Gender.Masculine || gender == Gender.Both
        "la", "une" -> gender == Gender.Feminine || gender == Gender.Both
        else -> true
    }

    companion object {
        private val ARTICLES = listOf("le ", "la ", "l'", "l’", "les ", "un ", "une ", "des ")
        private val TRAILING_LINK = setOf("de", "à", "que", "qu'")
        private val PARENS = Regex("\\(.*?\\)")
        private val NON_FEM_PARENS = Regex("\\((?!e\\)).*?\\)")
        private val PLUS_TAIL = Regex("\\s+\\+\\s+.*$")
        private val PLACEHOLDER = Regex("\\b(qqn|qqch)\\b")
        private val TRAILING_PUNCT = Regex("[.!?,;:…]+$")
        private val MULTI_SPACE = Regex("\\s+")

        fun normalize(text: String, accents: Boolean): String {
            // Trim first, so a final stop followed by a space ("To fall in love. ") is still ignored.
            var s = text.lowercase().replace('’', '\'').replace('\u00A0', ' ').replace('\u202F', ' ').trim()
                .replace(TRAILING_PUNCT, "")
            if (!accents) {
                s = stripAccents(s)
                s = s.replace("œ", "oe").replace("æ", "ae")
            }
            return s.replace(MULTI_SPACE, " ").trim()
        }

        fun levenshtein(a: String, b: String): Int {
            var prev = IntArray(b.length + 1) { it }
            var cur = IntArray(b.length + 1)
            for (i in 1..a.length) {
                cur[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
                }
                val tmp = prev
                prev = cur
                cur = tmp
            }
            return prev[b.length]
        }
    }
}
