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

import app.ouilearn.core.answer.AnswerChecker.Companion.GAP
import app.ouilearn.core.answer.AnswerChecker.Companion.LIST
import app.ouilearn.core.answer.AnswerChecker.Companion.MULTI_SPACE
import app.ouilearn.core.answer.AnswerChecker.Companion.PROVERBS
import app.ouilearn.core.answer.AnswerChecker.Companion.SEVERITY
import app.ouilearn.core.answer.AnswerChecker.Companion.SLASH
import app.ouilearn.core.answer.AnswerChecker.Companion.isNear
import app.ouilearn.core.answer.AnswerChecker.Companion.normalize
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.plainCharacters

/** Checks a meaning typed in English against the ones a card gives. */
internal object EnglishAnswers {
    /**
     * A card also takes the answers of [Entry.accept] and [Entry.explicitAnswers], which it doesn't
     * show. The result then names the card's own first meaning, so no message shows an answer the card
     * doesn't. The explicit ones count only as they are written: many are a letter away from an ordinary
     * word, and a wrong "duck" for « banane » must not be told it is close.
     *
     * A near miss that [isWord] knows as another card's meaning ("house" for "horse") is a wrong
     * answer, not a typo, and so is a meaning of one of the [opposites]: "normal" for « anormal ».
     */
    fun check(input: String, entry: Entry, isWord: (String) -> Boolean, opposites: List<Entry> = emptyList()): AnswerResult {
        val typed = english(input)
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        val word = entry.type == EntryType.Word
        // The comma of a proverb or a sentence is part of it: "like son" is no answer for "like father,
        // like son", nor "please" for "The bill, please."
        val whole = entry.type == EntryType.Sentence || PROVERBS in entry.tags
        val shown = entry.en.flatMap { englishOptions(it, word, whole) }.distinct()
        val options = shown + entry.accept.flatMap { if (word || entry.type == EntryType.Sentence) listOf(it) else listOf(it, it.replace(COURTESY, "")) }
            .flatMap { englishOptions(it, word, whole = !word) }.distinct().filter { it !in shown }
        fun onCard(option: String) = if (option in shown) option else entry.en.firstOrNull()
        val forms = EnglishForms(entry)
        // Someone and something stand for what the verb acts on, typed or not, whichever the card writes.
        val answers = listOf(typed, withoutEnglishPlaceholders(typed)).distinct()
        val keys = answers.flatMapTo(mutableSetOf()) { forms.keys(it) }
        // A meaning's "one's" stands for my, your, his: "to break your arm" for "to break one's arm".
        val anyones = answers.map { it.replace(POSSESSIVE, "one's").replace(REFLEXIVE, "oneself") }
        val impersonal = anyones.flatMapTo(mutableSetOf()) { forms.keys(it) }
        val explicit = entry.explicitAnswers.flatMap { englishOptions(it, word, whole) }
        val right = (options + explicit).filter { option ->
            val accepted = english(option)
            val ones = ONES.containsMatchIn(accepted)
            answers.any { EnglishSpelling.sameAnswer(it, accepted) } ||
                forms.keys(accepted).any { it in if (ones) impersonal else keys } ||
                (if (ones) anyones else answers).any { forms.sameButForTheEnd(it, accepted) }
        }
        if (right.isNotEmpty()) {
            // "To sleep" for « sommeil », or "a drink" for « boire »: the meaning of another kind of word.
            val kind = if (word) WordKind.of(entry) else WordKind.Other
            val same = right.firstOrNull { option ->
                when (kind) {
                    WordKind.Verb -> !ARTICLE.containsMatchIn(typed) || ARTICLE.containsMatchIn(english(option))
                    WordKind.Noun -> !typed.startsWith("to ") || english(option).startsWith("to ")
                    WordKind.Other -> true
                }
            }
            return AnswerResult(if (same == null) Verdict.Close else Verdict.Correct, onCard(same ?: right.first()))
        }
        // Several meanings typed at once, "house, home", "house / home", or "house or home", are right when each one is. So
        // they are read before the near misses: "lulled, dulled" is a letter or two from "dulled, lulled".
        val parts = if (whole) emptyList() else topLevelParts(input).flatMap { if (ANY_BRACKET.containsMatchIn(it)) listOf(it) else it.split(SLASH) }
            .filter { it.any(Char::isLetterOrDigit) }
            .let { if (it.size > 1 || whole || ANY_BRACKET.containsMatchIn(input)) it else typed.split(OR) }
        val several = if (parts.size > 1) parts.map { check(it, entry, isWord, opposites) }.maxBy { SEVERITY[it.verdict.ordinal] } else null
        if (several?.verdict == Verdict.Correct) return several
        if (opposites.any { check(input, it, isWord).verdict == Verdict.Correct }) return AnswerResult(Verdict.Wrong, null)
        options.firstOrNull { option -> answers.any { forms.otherForm(it, english(option)) } }?.let { return AnswerResult(Verdict.Close, onCard(it)) }
        val spelled = normalize(EnglishSpelling.canonical(typed), accents = false)
        val bare = EnglishSpelling.stripLead(spelled)
        // "To loose" is no word of its own, so it is a typo of "to lose".
        val known = ' ' !in bare && isWord(if (spelled.startsWith("to ")) "to $bare" else bare)
        val number = entry.pos == PartOfSpeech.Numeral.french
        options.firstOrNull { option ->
            val accepted = english(option)
            val expected = normalize(EnglishSpelling.canonical(accepted), accents = false)
            // 100 for « mille », eighty for « huit », or million for « milliard » is another number, not a typo.
            !anotherNumber(typed, accepted, number) &&
                // A British word with a slip in it, "modernisaiton", isn't turned into the American one.
                (isNear(spelled, expected) || isNear(typed, accepted)) &&
                (!known || sameStem(bare, EnglishSpelling.stripLead(expected)))
        }?.let { return AnswerResult(Verdict.Close, onCard(it)) }
        return several ?: AnswerResult(Verdict.Wrong, null)
    }

    /** "Friend" for "friendly" and "month" for "monthly" are words of their own, but the right idea. */
    private fun sameStem(typed: String, expected: String): Boolean =
        typed.commonPrefixWith(expected).length.let { it >= 6 || (it == 5 && it == minOf(typed.length, expected.length)) }

    private fun anotherNumber(typed: String, option: String, numberCard: Boolean): Boolean {
        if (numberCard && (typed.any(Char::isDigit) || option.any(Char::isDigit))) return true
        fun numbers(s: String) = s.split(' ', '-').filter { it in NUMBER_WORDS }
        val wanted = numbers(option)
        return (numberCard || wanted.isNotEmpty()) && numbers(typed).any { it !in wanted }
    }

    /**
     * What may be typed for one English [meaning], which the decks write with a notation of their
     * own: commas and semicolons between ways to say it, a slash between two words or phrases,
     * brackets around words that can be left out or that say which sense is meant, "someone" and
     * "something" for what the verb acts on. A word card's "glutton or wolverine" is two answers;
     * an expression's "like it or not" is one. With [whole], the meaning is not cut at its commas
     * and semicolons.
     */
    private fun englishOptions(meaning: String, word: Boolean, whole: Boolean = false): List<String> =
        (listOf(meaning) + if (whole) emptyList() else answersIn(meaning, word)).flatMap { part ->
            val spelled = withLettersInWord(part)
            listOf(part) + spelled.map { it.replace(ANY_BRACKET, " ") } + spelled.flatMap { withBracketWords(it) + withBracketWords(it.replace(FIRST_BRACKET, "")) }
        }.flatMap { if (ANY_BRACKET.containsMatchIn(it)) listOf(it) else listOf(it) + slashed(it) }.flatMap { option ->
            val either = if (word) EITHER.matchEntire(option.trim()) else null
            if (either == null) listOf(option) else {
                val (lead, first, second) = either.destructured
                listOf(option, lead + first, lead + second)
            }
        }.flatMap { option ->
            listOf(option, withoutEnglishPlaceholders(option))
        }.flatMap { option ->
            val tidy = option.replace(MULTI_SPACE, " ").trim()
            listOf(tidy, tidy.replace(LEADING_TO, ""))
        }.filter { it.any(Char::isLetterOrDigit) }.distinct()

    private fun withoutEnglishPlaceholders(text: String): String =
        text.replace(MULTI_SPACE, " ").trim().replace(ENGLISH_PLACEHOLDER, " ").replace(MULTI_SPACE, " ").trim()
            .takeIf { it.replace(LEADING_TO, "").any(Char::isLetter) } ?: text

    /**
     * The parts of [meaning] that answer alone. An expression can end in one that doesn't: "please" in
     * "the bill, please", or "but" in "you have a point, but…".
     */
    internal fun answersIn(meaning: String, word: Boolean = false): List<String> {
        val parts = topLevelParts(meaning)
        if (word || parts.size < 2) return parts
        val said = parts.map { english(it.replace(ANY_BRACKET, " ")) }
        // "Please, go ahead" and "thank you, thanks" are answers from the first word.
        return parts.filterIndexed { i, _ -> said[i] !in if (i == 0 || said[0].startsWith("thank")) UNFINISHED else UNFINISHED + SAID_WITH_IT }
    }

    /** [text] cut at its commas and semicolons, but for those inside brackets. */
    internal fun topLevelParts(text: String): List<String> {
        val parts = mutableListOf<String>()
        var depth = 0
        var start = 0
        text.forEachIndexed { i, c ->
            when {
                c == '(' || c == '[' -> depth++
                c == ')' || c == ']' -> depth = maxOf(0, depth - 1)
                depth == 0 && (c == ',' || c == ';') -> {
                    parts += text.substring(start, i)
                    start = i + 1
                }
            }
        }
        return (parts + text.substring(start)).map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** Letters bracketed inside a word are that word both ways: "rag(s)", "favo(u)rite". */
    private fun withLettersInWord(text: String): List<String> {
        val letters = LETTERS_IN_WORD.find(text) ?: return listOf(text)
        return listOf(letters.groupValues[1], "").flatMap { withLettersInWord(text.replaceRange(letters.range, it)) }
    }

    /**
     * [text] with the words of its brackets typed too: all of them, or one of a list, so that "to
     * clear (a table, a desk etc.)" is also "to clear a table" and "to consist (of / in)" is "to
     * consist of".
     */
    private fun withBracketWords(text: String): List<String> {
        val bracket = ANY_BRACKET.find(text) ?: return listOf(text)
        val inside = bracket.value.drop(1).dropLast(1)
        val items = inside.split(LIST).map { it.replace(AND_SO_ON, "").trim() }.filter { it.isNotEmpty() }
        val choices = if (items.size > 1 && inside.any { it in ",;" }) items + inside else items.ifEmpty { listOf("") }
        return choices.flatMap { withBracketWords(text.replaceRange(bracket.range, " $it ")) }
    }

    /**
     * The answers in "a / b": each side, and when one side is a single word, the other with that
     * word in its place ("gas stove / cooker" is also "gas cooker"). A slash inside a word is a
     * choice of that word alone: "to point to/at".
     */
    private fun slashed(text: String): List<String> {
        val sides = text.split(SPACED_SLASH).map { it.trim() }.filter { it.isNotEmpty() }
        val phrases = if (sides.size != 2) sides else {
            val first = sides[0].replace(LEADING_TO, "").split(' ')
            val second = sides[1].split(' ')
            sides + when {
                first.size > 1 && second.size == 1 -> listOf("${sides[0].substringBeforeLast(' ')} ${sides[1]}")
                first.size == 1 && second.size > 1 && !LEADING_TO.containsMatchIn(sides[1]) ->
                    listOf("${sides[0]} ${sides[1].substringAfter(' ')}")
                else -> emptyList()
            }
        }
        return phrases.flatMap { wordChoices(it) }.filter { it != text }
    }

    private fun wordChoices(text: String): List<String> {
        val word = SLASHED_WORD.find(text) ?: return listOf(text)
        return word.value.split('/').flatMap { wordChoices(text.replaceRange(word.range, it)) }
    }

    /** A typed or accepted English answer, in lower case, without the marks that don't change it. */
    private fun english(text: String): String =
        normalize(plainCharacters(text).replace("&", " and ").replace(GAP, " ").replace(ENGLISH_CLOCK, "$1 $2 $3m").replace(ENGLISH_MARKS, " ").replace(SHORT_STOP, "$1"), accents = false)

    private val ANY_BRACKET = Regex("\\([^)]*\\)|\\[[^\\]]*]")
    /** The labels and the French form before a meaning: "to get on someone's nerves" is typed without the (informal) of its card. */
    private val FIRST_BRACKET = Regex("^\\([^)]*\\) ")
    private val LETTERS_IN_WORD = Regex("(?<=\\p{L})\\((\\p{L}{1,2})\\)")
    private val AND_SO_ON = Regex("\\b(?:etc\\.?|e\\.g\\.,?)|…")
    private val SPACED_SLASH = Regex("\\s+/\\s+")
    private val SLASHED_WORD = Regex("[^\\s/]+(?:/[^\\s/]+)+")
    private val ENGLISH_MARKS = Regex("[,;:!?\"“”«»()\\[\\]/]")
    /** Dictionaries write "sb." and "sth." with a stop or without. */
    private val SHORT_STOP = Regex("\\b(sb|sth|smb|smth)\\.", RegexOption.IGNORE_CASE)
    /** A time of day in English, so that "7.30 p.m.", "7:30 pm" and "7:30PM" are the same answer. */
    private val ENGLISH_CLOCK = Regex("\\b(\\d{1,2})(?:[.:](\\d{2}))?\\s?([ap])\\.?m\\b\\.?", RegexOption.IGNORE_CASE)
    /** "I'm good, thanks" is right without its thanks, as "I'm fine" is. */
    private val COURTESY = Regex(", (?:please|thanks|thank you)$")
    /** What a phrase can add that isn't an answer to it. */
    private val SAID_WITH_IT = setOf("please", "thanks", "but", "tell me")
    /** What a comma cuts off a longer phrase: "a grumpy, unsociable person", "if I were you, I'd…". */
    private val UNFINISHED = setOf("i'd", "would", "stubbornly", "a grumpy", "by someone else's decision")
    private val ARTICLE = Regex("^(?:an?|the) ")
    private const val OR = " or "
    private val LEADING_TO = Regex("^to ", RegexOption.IGNORE_CASE)
    /**
     * "A or b" with one word each side. "A hundred or so", "more or less" and "somehow or other"
     * are one answer each: "so", "less" and "other" aren't meanings of the word.
     */
    private val EITHER = Regex("((?:(?:to|a|an|the) )?)(\\S+) or (?:(?:to|a|an|the) )?(?!(?:so|less|other)$)(\\S+)", RegexOption.IGNORE_CASE)
    /**
     * Not the first word of an answer: "something new" isn't "new", nor "someone you love" "you love". Nor
     * after "have": "to have something to do" isn't "to have to do".
     */
    private val ENGLISH_PLACEHOLDER = Regex("(?<=\\S )(?<!\\bhave )(?:someone|somebody|something|sb|sth|smb|smth)(?: or (?:someone|somebody|something))?\\b(?!')", RegexOption.IGNORE_CASE)
    private val ONES = Regex("\\bone's\\b|\\boneself\\b")
    private val NUMBER_WORDS = setOf(
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen",
        "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty",
        "ninety", "hundred", "thousand", "million", "billion", "trillion",
    )
    private val POSSESSIVE = Regex("\\b(?:my|your|his|her|its|our|their)\\b")
    private val REFLEXIVE = Regex("\\b(?:myself|yourself|himself|herself|itself|ourselves|yourselves|themselves|themself)\\b")
}
