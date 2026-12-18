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

package app.ouilearn.core.answer

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.stripAccents

enum class Verdict { Correct, CorrectWithAccentSlip, WrongGender, MissingArticle, Alternative, SameSound, Close, Wrong }

data class AnswerResult(val verdict: Verdict, val matched: String?)

/**
 * [formsOf] gives the entries a typed French word can be a form of, empty when it isn't in the decks:
 * a near miss that is itself another word (poison for poisson) is a different word, not a typo.
 * With [requireArticle], a noun with one gender must be typed with un, une, le or la.
 */
class AnswerChecker(
    private val strictAccents: Boolean = false,
    private val requireArticle: Boolean = false,
    private val formsOf: (String) -> List<String> = { emptyList() },
) {

    /** [sameMeaning] lists other cards' words with the same English meaning; they count as alternatives. */
    fun checkFrench(input: String, entry: Entry, region: Region, sameMeaning: List<String> = emptyList()): AnswerResult {
        // « l' école » is « l'école » typed with a space after the apostrophe, as some keyboards add one.
        val typed = input.trim().replace(SPACE_AFTER_APOSTROPHE, "$1")
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        if (entry.type == EntryType.Sentence) return checkSentence(typed, entry, region)
        // Both forms typed at once, « ami/amie » or « stp / svp », are right when each one is.
        val typedParts = typed.split(SLASH).map { it.trim() }.filter { it.isNotEmpty() }
        if (typedParts.size > 1) {
            return typedParts.map { checkFrench(it, entry, region, sameMeaning) }.maxBy { SEVERITY[it.verdict.ordinal] }
        }
        val (typedArticle, body) = splitArticle(typed)
        // Someone and something, typed as the card writes them, are not part of the answer.
        val typedBody = body.replace(PLACEHOLDER, "").trim().takeIf { it.any(Char::isLetter) } ?: body

        val expected = entry.termFor(region)
        val primary = buildList {
            add(expected to if (expected == entry.term) entry.genderOf(expected) else entry.genderFor(region))
            add(entry.term to entry.genderOf(entry.term))
            entry.feminine.forEach { add(it to entry.genderOf(it)) }
            entry.variants.filter { it.region == Region.All || it.region == region }.forEach { add(it.term to it.gender) }
        }.distinctBy { it.first }
        val others = ((entry.variants + entry.synonyms).map { it.term } + sameMeaning).filterNot { term -> primary.any { it.first == term } }

        for ((candidate, gender) in primary) {
            val verdict = compare(typedBody, candidate) ?: continue
            if (typedArticle != null && gender != null && !articleMatches(typedArticle, gender)) {
                return AnswerResult(Verdict.WrongGender, candidate)
            }
            // l' and les don't show the gender, so they count as no article.
            if (requireArticle && verdict != Verdict.Wrong && Articles.hasGender(entry, region) &&
                typedArticle?.removeSuffix("'")?.removeSuffix("’") !in GENDERED_ARTICLES
            ) {
                return AnswerResult(Verdict.MissingArticle, candidate)
            }
            return AnswerResult(verdict, candidate)
        }
        if (others.any { val v = compare(typedBody, it); v == Verdict.Correct || v == Verdict.CorrectWithAccentSlip }) {
            return AnswerResult(Verdict.Alternative, expected)
        }
        primary.firstOrNull { isClose(typedBody, it.first) }?.let { (candidate, _) ->
            return AnswerResult(if (isOtherWord(typedBody, entry)) Verdict.Wrong else Verdict.Close, candidate)
        }
        return AnswerResult(Verdict.Wrong, null)
    }

    /**
     * What a learner wrote down after hearing [entry]. Another word with the same sound (« verre »
     * for « vert ») was heard right, so it counts as [Verdict.SameSound], with or without an article.
     */
    fun checkHeard(input: String, entry: Entry, region: Region, soundsLike: List<String>): AnswerResult {
        val result = checkFrench(input, entry, region)
        if (result.verdict != Verdict.Close && result.verdict != Verdict.Wrong) return result
        val body = splitArticle(input.trim()).second
        val heard = soundsLike.any { normalize(it, accents = true) == normalize(body, accents = true) }
        return if (heard) AnswerResult(Verdict.SameSound, entry.termFor(region)) else result
    }

    /**
     * A whole sentence: commas, stops and the spaces before ? and ! don't count, the words do. The
     * card's other ways of saying it (its synonyms, from the lesson's accepted translations) count as
     * fully right. Unlike a single word, a sentence keeps its first word, even when it's an article.
     */
    private fun checkSentence(typed: String, entry: Entry, region: Region): AnswerResult {
        val expected = entry.termFor(region)
        val candidates = (listOf(expected, entry.term) + entry.synonyms.filter { it.region == Region.All || it.region == region }.map { it.term })
            .distinct()
        val strict = sentenceWords(typed, accents = true)
        val loose = sentenceWords(typed, accents = false)
        candidates.firstOrNull { ReformSpelling.same(strict, sentenceWords(it, accents = true)) }?.let { return AnswerResult(Verdict.Correct, it) }
        candidates.firstOrNull { sentenceWords(it, accents = false) == loose }?.let { match ->
            val expected = sentenceWords(match, accents = true)
            val slip = unligature(strict) == unligature(expected) || (!strictAccents && !changesMeaning(strict, expected))
            return if (slip) AnswerResult(Verdict.CorrectWithAccentSlip, match) else AnswerResult(Verdict.Wrong, null)
        }
        val keep = strictAccents
        val near = candidates.firstOrNull { candidate ->
            val a = sentenceWords(typed, keep)
            val b = sentenceWords(candidate, keep)
            val maxDist = if (b.length < 8) 1 else 2
            b.length >= 4 && levenshtein(a, b) <= maxDist
        }
        return if (near != null) AnswerResult(Verdict.Close, near) else AnswerResult(Verdict.Wrong, null)
    }

    private fun sentenceWords(text: String, accents: Boolean) = normalize(text.replace(SENTENCE_PUNCT, " "), accents)

    /**
     * True when a one-word answer is another French word, not a form of [entry]. In a longer answer one
     * slipped word is still a near miss: the rest of the expression or sentence was right.
     */
    private fun isOtherWord(typed: String, entry: Entry): Boolean {
        val word = normalize(typed, accents = true)
        if (word.isEmpty() || ' ' in word || '\'' in word) return false
        val readings = formsOf(word)
        return readings.isNotEmpty() && entry.id !in readings
    }

    fun checkEnglish(input: String, entry: Entry): AnswerResult {
        val typed = normalize(input, accents = false)
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        val options = entry.en.flatMap { splitOptions(it) }
        options.firstOrNull { EnglishSpelling.sameAnswer(typed, normalize(it, accents = false)) }
            ?.let { return AnswerResult(Verdict.Correct, it) }
        val spelled = EnglishSpelling.canonical(typed)
        options.firstOrNull { isClose(spelled, EnglishSpelling.canonical(it), french = false) }
            ?.let { return AnswerResult(Verdict.Close, it) }
        return AnswerResult(Verdict.Wrong, null)
    }

    private fun compare(typed: String, candidate: String): Verdict? {
        val forms = expandFrench(candidate)
        val strict = plain(typed, accents = true)
        if (forms.any { plain(it, accents = true) == strict }) return Verdict.Correct
        if (forms.any { ReformSpelling.same(strict, plain(it, accents = true)) }) return Verdict.Correct
        val loose = plain(typed, accents = false)
        val match = forms.firstOrNull { plain(it, accents = false) == loose } ?: return null
        val expected = plain(match, accents = true)
        // Oe for œ is how most keyboards type it, not a missing accent, so strict accents let it pass.
        if (unligature(strict) == unligature(expected)) return Verdict.CorrectWithAccentSlip
        return if (strictAccents || changesMeaning(strict, expected)) Verdict.Wrong else Verdict.CorrectWithAccentSlip
    }

    /** True when a missing or extra accent turns one word into another, such as ou for où. */
    private fun changesMeaning(typed: String, expected: String): Boolean =
        typed.split(' ').zip(expected.split(' ')).any { (a, b) -> a != b && a in ACCENT_PAIRS && b in ACCENT_PAIRS }

    private fun isClose(typed: String, candidate: String, french: Boolean = true): Boolean {
        val keepAccents = french && strictAccents
        val a = if (french) plain(typed, keepAccents) else normalize(typed, accents = keepAccents)
        val targets = if (french) expandFrench(candidate) else listOf(candidate)
        return targets.any { target ->
            val b = if (french) plain(target, keepAccents) else normalize(target, accents = keepAccents)
            val maxDist = if (b.length < 8) 1 else 2
            b.length >= 4 && kotlin.math.abs(a.length - b.length) <= maxDist && levenshtein(a, b) <= maxDist
        }
    }

    /**
     * What may be typed for a card's term, which is written in the app's notation: « a / b » for two
     * ways to say it, « (de) » for words that can be left out, « + infinitif » for what follows,
     * qqn and qqch for someone and something.
     */
    private fun expandFrench(candidate: String): List<String> =
        withOptionalWords(candidate).flatMap { alternatives(it) }.flatMap { part ->
            if ("(e)" in part) listOf(part.replace("(e)", ""), part.replace("(e)", "e")) else listOf(part)
        }.map { splitArticle(it).second }.filter { it.isNotBlank() }.distinct()

    /**
     * [text] as it is, and with its bracketed words kept: « en avoir marre (de) » is right with or
     * without « de ». A bracket that holds a list or a quoted gloss says which sense is meant
     * (« planter (ordinateur, appli) »), so it stays out.
     */
    private fun withOptionalWords(text: String): List<String> {
        val bracket = NON_FEM_PARENS.find(text) ?: return listOf(text)
        val inside = bracket.value.drop(1).dropLast(1)
        if (inside.any { it in ",«" }) return listOf(text)
        return listOf(text) + inside.split(SLASH).map { text.replaceRange(bracket.range, it.trim()) }
    }

    private fun alternatives(text: String): List<String> {
        val bare = text.replace(NON_FEM_PARENS, "")
        val plus = PLUS.find(bare) ?: return slashParts(stripPlaceholders(bare), sharedStart = false)
        val heads = slashParts(stripPlaceholders(bare.substring(0, plus.range.first)), sharedStart = true)
        val main = heads.firstOrNull() ?: return emptyList()
        // What follows the first + is grammar: « faute de + nom / infinitif » is one phrase. A later
        // part with a + of its own is another way to say it, whole (« afin de + infinitif / afin que
        // + subjonctif ») or as the link word that changes (« il est temps de + infinitif / que +
        // subjonctif »).
        val later = bare.substring(plus.range.first).split(SLASH).drop(1).filter { PLUS.containsMatchIn(it) }
            .map { stripPlaceholders(it) }.filter { it.isNotEmpty() }
            .map { part ->
                when {
                    part.lowercase() !in TRAILING_LINK -> part
                    main.substringAfterLast(' ').lowercase() in TRAILING_LINK -> "${main.substringBeforeLast(' ')} $part"
                    else -> "$main $part"
                }
            }
        return heads + later
    }

    /**
     * The parts of « a / b ». A link word alone after the slash replaces the one before it, and the
     * phrase is right without either: « avoir envie de / que ». With [sharedStart], in a term that
     * goes on with a +, any single word does the same: « après avoir / être + participe passé ».
     */
    private fun slashParts(text: String, sharedStart: Boolean): List<String> {
        val parts = text.split(SLASH).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2 || ' ' !in parts[0] || ' ' in parts[1]) return parts
        val base = parts[0].substringBeforeLast(' ')
        return when {
            parts[1].lowercase() in TRAILING_LINK -> listOf(parts[0], "$base ${parts[1]}", base)
            sharedStart -> listOf(parts[0], "$base ${parts[1]}")
            else -> parts
        }
    }

    private fun splitOptions(text: String): List<String> =
        (listOf(text) + text.split(';', ',')).flatMap { part ->
            val base = part.replace(PARENS, "").trim()
            val withoutTo = if (base.startsWith("to ", ignoreCase = true)) base.drop(3).trim() else base
            listOf(part.trim(), base, withoutTo)
        }.filter { it.isNotBlank() }.distinct()

    /** A term's words with no gap in them: « ne… jamais » is right typed with three stops, a space or neither. */
    private fun plain(text: String, accents: Boolean) = normalize(text.replace(GAP, " "), accents)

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
        private val GENDERED_ARTICLES = setOf("le", "la", "un", "une")
        private val SENTENCE_PUNCT = Regex("[,;:!?.«»\"…]")
        private val TRAILING_LINK = setOf("de", "à", "que", "qu'")
        private val PARENS = Regex("\\(.*?\\)")
        private val NON_FEM_PARENS = Regex("\\((?!e\\)).*?\\)")
        /** A slash between two ways to say it, spaced or not: « tu / vous », « stp/svp ». */
        val SLASH = Regex("\\s*/\\s*")

        /** How far each verdict is from right, so that the worst of several answers stands. */
        private val SEVERITY = Verdict.entries.map {
            listOf(
                Verdict.Correct, Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.SameSound,
                Verdict.MissingArticle, Verdict.WrongGender, Verdict.Close, Verdict.Wrong,
            ).indexOf(it)
        }
        private val PLUS = Regex("\\s+\\+\\s+")
        private val PLUS_TAIL = Regex("\\s+\\+\\s+.*$")
        private val GAP = Regex("\\s*(…|\\.{3})\\s*")
        private val PLACEHOLDER = Regex("\\b(qqn|qqch)\\b")
        private val TRAILING_PUNCT = Regex("[.!?,;:…]+$")
        private val MULTI_SPACE = Regex("\\s+")
        private val SPACE_AFTER_APOSTROPHE = Regex("(?<=\\p{L})(['’]) +(?=\\p{L})")

        /** Words that only an accent tells apart from another word, so dropping it is a real mistake. */
        private val ACCENT_PAIRS = setOf(
            "a", "à", "ou", "où", "la", "là", "sur", "sûr", "sure", "sûre", "du", "dû", "des", "dès",
            "mur", "mûr", "mure", "mûre", "tache", "tâche", "jeune", "jeûne", "cote", "côte", "côté",
            "mais", "maïs", "pêcher", "pécher", "foret", "forêt", "marche", "marché", "pêche", "péché",
        )

        private fun unligature(text: String) = text.replace("œ", "oe").replace("æ", "ae")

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
