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
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.Region
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters

/**
 * [Alternative] is one of the card's own synonyms. [SameEnglish] is another card's word that shares
 * one of this card's English meanings: it may be a synonym too, or only share the English word, as
 * « cas » (a case) does with « valise » (a suitcase).
 */
enum class Verdict { Correct, CorrectWithAccentSlip, WrongGender, MissingArticle, Alternative, SameEnglish, SameSound, Close, Wrong }

/**
 * [accentsOnly] is set on a wrong answer that has the letters of [matched] and not its accents:
 * with accents counted strictly, or where the accent makes another word (« a » for « à »).
 */
data class AnswerResult(val verdict: Verdict, val matched: String?, val accentsOnly: Boolean = false)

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

    /**
     * [sameMeaning] lists other cards' words with the same English meaning. [mixedUp] lists those
     * easily mistaken for this one (« temps » for « fois »): a near miss, even where the card lists it as a synonym.
     */
    fun checkFrench(
        input: String,
        entry: Entry,
        region: Region,
        sameMeaning: List<String> = emptyList(),
        mixedUp: List<String> = emptyList(),
    ): AnswerResult {
        val typed = tidy(input)
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        if (entry.type == EntryType.Sentence) return checkSentence(typed, entry, region)

        val expected = entry.termFor(region)
        val primary = buildList {
            add(expected to if (expected == entry.term) entry.genderOf(expected) else entry.genderFor(region))
            add(entry.term to entry.genderOf(entry.term))
            entry.feminine.forEach { add(it to entry.genderOf(it)) }
            entry.variants.filter { it.region == Region.All || it.region == region }.forEach { add(it.term to it.gender) }
            if (entry.pos == ADJECTIVE) BEFORE_A_VOWEL[entry.term]?.let { add(it to null) }
        }.distinctBy { it.first }
        asShown(typed, entry, region, primary.map { it.first })?.let { return it }
        val others = listOf(
            Verdict.Close to mixedUp,
            Verdict.Alternative to (entry.variants + entry.synonyms).map { it.term },
            Verdict.SameEnglish to sameMeaning,
        ).map { (verdict, terms) -> verdict to terms.filterNot { term -> primary.any { it.first == term } } }
        // Another way to say it, typed as its card writes it: « comment ça va, toi ? ».
        val shown = shownKey(typed, accents = false)
        val shownStrict = shownKey(typed, accents = true)
        others.firstOrNull { (_, terms) ->
            terms.any { shownKey(it, accents = false) == shown && verdict(shownStrict, shownKey(it, accents = true)) != Verdict.Wrong }
        }?.let { return AnswerResult(it.first, expected) }

        // Both forms typed at once, « ami/amie », « ami, amie » or « stp / svp », are right when each one is.
        val separator = if (primary.any { (term, _) -> term.any { it in ",;" } }) SLASH else LIST
        val typedParts = typed.split(separator).map { it.trim() }.filter { it.isNotEmpty() }
        if (typedParts.size > 1) {
            return typedParts.map { checkFrench(it, entry, region, sameMeaning, mixedUp) }.maxBy { SEVERITY[it.verdict.ordinal] }
        }
        // In a linking word or a construction a first « le » or « une » is part of the phrase (« une
        // fois que », « le plus »), so it is neither split off nor optional.
        val phrase = entry.type == EntryType.Connector || entry.type == EntryType.Construction
        // Brackets typed as the card writes them hold words that may be typed: « petit(e) », « en avoir marre (de) ».
        val answer = typed.replace(BRACKET, "")
        val readings = when {
            phrase -> listOf(null to answer)
            entry.gender != null -> listOfNotNull(splitArticle(answer), splitPartitive(answer))
            else -> listOf(splitArticle(answer))
        }

        for ((typedArticle, body) in readings) {
            val bodies = listOf(body, withoutPlaceholders(body)).distinct()
            for ((candidate, gender) in primary) {
                val match = bodies.firstNotNullOfOrNull { compare(it, candidate, keepArticle = phrase) } ?: continue
                // A phrase that starts with its own article has that article's gender: « un coup de soleil ».
                val shownGender = gender ?: genderOf(match.article)
                if (typedArticle != null && shownGender != null && !articleMatches(typedArticle, shownGender)) {
                    return AnswerResult(Verdict.WrongGender, candidate)
                }
                // l', les and de l' don't show the gender, so they count as no article.
                if (requireArticle && match.verdict != Verdict.Wrong && Articles.hasGender(entry, region) && typedArticle !in GENDERED_ARTICLES) {
                    return AnswerResult(Verdict.MissingArticle, candidate)
                }
                return AnswerResult(match.verdict, candidate, accentsOnly = match.verdict == Verdict.Wrong)
            }
        }
        val bodies = readings.flatMap { listOf(it.second, withoutPlaceholders(it.second)) }.distinct()
        others.firstOrNull { (_, terms) ->
            terms.any { other ->
                bodies.any { val v = compare(it, other, keepArticle = false)?.verdict; v == Verdict.Correct || v == Verdict.CorrectWithAccentSlip }
            }
        }?.let { return AnswerResult(it.first, expected) }
        val word = readings.first().second
        // Another form of the card's own word, « chevaux » for « cheval », is the right word in the wrong form.
        if (isOwnForm(word, entry)) return AnswerResult(Verdict.Close, expected)
        primary.firstOrNull { (candidate, _) -> bodies.any { isClose(it, candidate, keepArticle = phrase) } }?.let { (candidate, _) ->
            return AnswerResult(if (isOtherWord(word, entry)) Verdict.Wrong else Verdict.Close, candidate)
        }
        return AnswerResult(Verdict.Wrong, null)
    }

    /**
     * The card's wording typed as the card shows it or as the voice reads it, notation and all:
     * « avoir beau + infinitif », « se rendre compte de / que », « un auteur / une autrice (auteure) »,
     * and in a dictation « ami, amie » or « casser les pieds à quelqu'un ». Null when [typed] is
     * anything else.
     */
    private fun asShown(typed: String, entry: Entry, region: Region, terms: List<String>): AnswerResult? {
        val withArticle = Articles.withArticle(entry, region)
        val strict = shownKey(typed, accents = true)
        val loose = shownKey(typed, accents = false)
        for (text in (listOfNotNull(withArticle, entry.shownTerm(region)) + terms).distinct()) {
            for (form in listOf(text, Punctuation.spoken(text)).distinct()) {
                if (shownKey(form, accents = false) != loose) continue
                val verdict = verdict(strict, shownKey(form, accents = true))
                val bare = text != withArticle && requireArticle && Articles.hasGender(entry, region)
                return AnswerResult(if (bare && verdict != Verdict.Wrong) Verdict.MissingArticle else verdict, text, accentsOnly = verdict == Verdict.Wrong)
            }
        }
        return null
    }

    /** A card's wording with its slashes and commas taken as spaces, and someone and something abbreviated. */
    private fun shownKey(text: String, accents: Boolean): String =
        plain(tidy(text).replace(SLASH, " "), accents).replace(SOMEONE, "qqn").replace(SOMETHING, "qqch")

    /**
     * What a learner wrote down after hearing [entry]. Another word with the same sound (« verre »
     * for « vert ») was heard right, so it counts as [Verdict.SameSound], with or without an article.
     * [ruledOut] are those the article heard with the word leaves out, « marcher » for « un marché »:
     * the sound was right and the word wasn't, a near miss.
     */
    fun checkHeard(input: String, entry: Entry, region: Region, soundsLike: List<String>, ruledOut: List<String> = emptyList()): AnswerResult {
        val result = checkFrench(input, entry, region)
        if (result.verdict != Verdict.Close && result.verdict != Verdict.Wrong) return result
        val body = splitArticle(tidy(input)).second
        fun among(words: List<String>) = words.any { normalize(it, accents = true) == normalize(body, accents = true) }
        return when {
            among(soundsLike) -> AnswerResult(Verdict.SameSound, entry.termFor(region))
            among(ruledOut) -> AnswerResult(Verdict.Close, entry.termFor(region))
            else -> result
        }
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
            return if (slip) AnswerResult(Verdict.CorrectWithAccentSlip, match) else AnswerResult(Verdict.Wrong, match, accentsOnly = true)
        }
        val keep = strictAccents
        val a = sentenceWords(typed, keep)
        // One digit off is another time or date, « 9 h 30 » for « 8 h 30 », not a slip.
        val figures = FIGURES.findAll(a).map { it.value }.toList()
        val near = candidates.firstOrNull { candidate ->
            val b = sentenceWords(candidate, keep)
            val maxDist = if (b.length < 8) 1 else 2
            b.length >= 4 && FIGURES.findAll(b).map { it.value }.toList() == figures && levenshtein(a, b) <= maxDist
        }
        return if (near != null) AnswerResult(Verdict.Close, near) else AnswerResult(Verdict.Wrong, null)
    }

    /** « 19h30 » is typed as often as « 19 h 30 », so both read the same. */
    private fun sentenceWords(text: String, accents: Boolean) =
        normalize(text.replace(SENTENCE_PUNCT, " ").replace(GLUED_HOUR, " h "), accents)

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

    private fun isOwnForm(typed: String, entry: Entry): Boolean {
        val word = normalize(typed, accents = true)
        return word.isNotEmpty() && ' ' !in word && entry.id in formsOf(word)
    }

    /**
     * A card also takes the answers of [Entry.accept], which it doesn't show. The result then names
     * the card's own first meaning, so no message shows an answer the card doesn't.
     */
    fun checkEnglish(input: String, entry: Entry): AnswerResult {
        val typed = english(input)
        if (typed.isEmpty()) return AnswerResult(Verdict.Wrong, null)
        val word = entry.type == EntryType.Word
        // A proverb's comma is part of the saying: "like son" is no answer for "like father, like son".
        val whole = PROVERBS in entry.tags
        val shown = entry.en.flatMap { englishOptions(it, word, whole) }.distinct()
        val options = shown + entry.accept.flatMap { englishOptions(it, word, whole) }.distinct().filter { it !in shown }
        fun onCard(option: String) = if (option in shown) option else entry.en.firstOrNull()
        // Someone and something stand for what the verb acts on, typed or not, whichever the card writes.
        val answers = listOf(typed, withoutEnglishPlaceholders(typed)).distinct()
        val keys = answers.flatMap { englishKeys(it) }
        // A meaning's "one's" stands for my, your, his: "to break your arm" for "to break one's arm".
        val impersonal = answers.flatMap { englishKeys(it.replace(POSSESSIVE, "one's").replace(REFLEXIVE, "oneself")) }
        options.firstOrNull { option ->
            val accepted = english(option)
            answers.any { EnglishSpelling.sameAnswer(it, accepted) } || englishKeys(accepted).let { wanted ->
                (if (ONES.containsMatchIn(accepted)) impersonal else keys).any { a -> wanted.any { b -> EnglishSpelling.sameAnswer(a, b) } }
            }
        }?.let { return AnswerResult(Verdict.Correct, onCard(it)) }
        val spelled = EnglishSpelling.canonical(typed)
        val number = entry.pos == PartOfSpeech.Numeral.french
        options.firstOrNull { option ->
            val accepted = english(option)
            // 100 for « mille », eighty for « huit », or million for « milliard » is another number, not a typo.
            !anotherNumber(typed, accepted, number) && isClose(spelled, EnglishSpelling.canonical(accepted), french = false)
        }?.let { return AnswerResult(Verdict.Close, onCard(it)) }
        // Several meanings typed at once, "house, home" or "house / home", are right when each one is.
        val parts = if (whole) emptyList() else topLevelParts(input).flatMap { if (ANY_BRACKET.containsMatchIn(it)) listOf(it) else it.split(SLASH) }
            .filter { it.any(Char::isLetterOrDigit) }
        if (parts.size > 1) return parts.map { checkEnglish(it, entry) }.maxBy { SEVERITY[it.verdict.ordinal] }
        return AnswerResult(Verdict.Wrong, null)
    }

    private fun anotherNumber(typed: String, option: String, numberCard: Boolean): Boolean {
        if (numberCard && (typed.any(Char::isDigit) || option.any(Char::isDigit))) return true
        fun numbers(s: String) = s.split(' ', '-').filter { it in NUMBER_WORDS }
        val wanted = numbers(option)
        return (numberCard || wanted.isNotEmpty()) && numbers(typed).any { it !in wanted }
    }

    private class Match(val verdict: Verdict, val article: String?)

    /**
     * How [typed] compares with one of the ways to write [candidate], or null when it is none of them.
     * With [keepArticle] the candidate's first « le » or « une » has to be typed.
     */
    private fun compare(typed: String, candidate: String, keepArticle: Boolean): Match? {
        val forms = expandFrench(candidate, keepArticle)
        val strict = plain(typed, accents = true)
        forms.firstOrNull { (_, form) -> ReformSpelling.same(strict, plain(form, accents = true)) }?.let { return Match(Verdict.Correct, it.first) }
        val loose = plain(typed, accents = false)
        val (article, form) = forms.firstOrNull { (_, form) -> plain(form, accents = false) == loose } ?: return null
        return Match(verdict(strict, plain(form, accents = true)), article)
    }

    private fun verdict(typed: String, expected: String): Verdict = accentVerdict(typed, expected, strictAccents)

    private fun isClose(typed: String, candidate: String, french: Boolean = true, keepArticle: Boolean = false): Boolean {
        val keepAccents = french && strictAccents
        val a = if (french) plain(typed, keepAccents) else normalize(typed, accents = keepAccents)
        val targets = if (french) expandFrench(candidate, keepArticle).map { it.second } else listOf(candidate)
        return targets.any { target ->
            val b = if (french) plain(target, keepAccents) else normalize(target, accents = keepAccents)
            val maxDist = if (b.length < 8) 1 else 2
            b.length >= 4 && kotlin.math.abs(a.length - b.length) <= maxDist && levenshtein(a, b) <= maxDist
        }
    }

    /**
     * What may be typed for a card's term, which is written in the app's notation: « a / b » for two
     * ways to say it, « (de) » for words that can be left out, « + infinitif » for what follows,
     * qqn and qqch for someone and something. Each comes with the article it starts with, split off
     * unless [keepArticle] is set.
     */
    private fun expandFrench(candidate: String, keepArticle: Boolean): List<Pair<String?, String>> =
        withOptionalWords(candidate).flatMap { alternatives(it) }.flatMap { part ->
            if ("(e)" in part) listOf(part.replace("(e)", ""), part.replace("(e)", "e")) else listOf(part)
        }.map { if (keepArticle) null to it else splitArticle(it) }.filter { it.second.isNotBlank() }.distinctBy { it.second }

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
        // « si + adjectif + que + subjonctif » is « si… que », with the adjective in the gap.
        val steps = bare.split(PLUS)
        if (steps.size == 4 && steps.none { part -> part.any { it in "/," } }) return heads + "$main… ${steps[2].trim()}"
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
     * goes on with a +, or has a gap, any single word does the same: « après avoir / être + participe
     * passé », « ne… aucun / aucune ».
     */
    private fun slashParts(text: String, sharedStart: Boolean): List<String> {
        val parts = text.split(SLASH).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2 || ' ' !in parts[0] || ' ' in parts[1]) return parts
        val base = parts[0].substringBeforeLast(' ')
        return when {
            parts[1].lowercase() in TRAILING_LINK -> listOf(parts[0], "$base ${parts[1]}", base)
            // « ne… aucun / aucune »: the word after the slash takes the place of the one after the gap.
            sharedStart || GAP.containsMatchIn(parts[0]) -> listOf(parts[0], "$base ${parts[1]}")
            else -> parts
        }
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
        (listOf(meaning) + if (whole) emptyList() else topLevelParts(meaning)).flatMap { part ->
            val spelled = withLettersInWord(part)
            listOf(part) + spelled.map { it.replace(ANY_BRACKET, " ") } + spelled.flatMap { withBracketWords(it) }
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
        text.replace(ENGLISH_PLACEHOLDER, " ").replace(MULTI_SPACE, " ").trim()
            .takeIf { it.replace(LEADING_TO, "").any(Char::isLetter) } ?: text

    /** [text] cut at its commas and semicolons, but for those inside brackets. */
    private fun topLevelParts(text: String): List<String> {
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
        normalize(plainCharacters(text).replace(GAP, " ").replace(ENGLISH_CLOCK, "$1 $2 $3m").replace(ENGLISH_MARKS, " "), accents = false)

    /**
     * The spellings under which an English answer is compared once it didn't match as typed:
     * contractions spelled out, apostrophes left out, a hyphen as a space or as nothing.
     */
    private fun englishKeys(text: String): Set<String> = (EnglishSpelling.spelledOut(text) + text).flatMapTo(mutableSetOf()) { reading ->
        val words = reading.replace("can not", "cannot").replace(SOMEBODY, "someone").replace("'", "")
        listOf(words.replace('-', ' ').replace(MULTI_SPACE, " ").trim(), words.replace("-", ""))
    }

    /**
     * A term's words alone: « ne… jamais » is right typed with three stops, a space or neither, and
     * « ça va bien, merci » with or without its comma.
     */
    private fun plain(text: String, accents: Boolean) = normalize(text.replace(GAP, " ").replace(INNER_PUNCT, " "), accents)

    private fun stripPlaceholders(text: String): String {
        val base = text.replace(NON_FEM_PARENS, "").replace(PLUS_TAIL, "").trim()
        val cleaned = base.replace(PLACEHOLDER, "").trim()
        return if (cleaned.any(Char::isLetter)) cleaned else base
    }

    /**
     * A typed answer without someone and something, which are not part of it, abbreviated as the card
     * writes them or in full as the voice reads them. An answer that is nothing else stays whole.
     */
    private fun withoutPlaceholders(typed: String): String =
        typed.replace(TYPED_PLACEHOLDER, "").trim().takeIf { it.any(Char::isLetter) } ?: typed

    /** « du pain », « de la farine » and « de l'eau » read as a noun with its article, or null. */
    private fun splitPartitive(text: String): Pair<String?, String>? {
        val lower = text.lowercase()
        val article = PARTITIVES.firstOrNull { lower.startsWith(it) } ?: return null
        return article.trim().removeSuffix("'") to text.substring(article.length).trim()
    }

    private fun genderOf(article: String?): Gender? = when (article) {
        "le", "un" -> Gender.Masculine
        "la", "une" -> Gender.Feminine
        else -> null
    }

    private fun articleMatches(article: String, gender: Gender) = when (article) {
        "le", "un", "du" -> gender == Gender.Masculine || gender == Gender.Both || gender == Gender.MasculinePlural
        "la", "une", "de la" -> gender == Gender.Feminine || gender == Gender.Both || gender == Gender.FemininePlural
        else -> true
    }

    companion object {
        private val ARTICLES = listOf("le ", "la ", "l'", "les ", "un ", "une ", "des ")
        private val PARTITIVES = listOf("du ", "de la ", "de l'")
        private val GENDERED_ARTICLES = setOf("le", "la", "un", "une", "du", "de la")
        private const val ADJECTIVE = "adjectif"
        /** The tag of the proverbs family in tools/idioms/data.py. */
        const val PROVERBS = "proverbs"

        /** The masculine an adjective takes before a vowel or a mute h: « un bel arbre », « un vieil ami ». */
        private val BEFORE_A_VOWEL = mapOf("beau" to "bel", "nouveau" to "nouvel", "vieux" to "vieil", "fou" to "fol", "mou" to "mol")
        private val SENTENCE_PUNCT = Regex("[,;:!?.«»\"…]")
        private val GLUED_HOUR = Regex("(?<=\\d)\\s*h\\s*(?![\\p{L}])", RegexOption.IGNORE_CASE)
        private val FIGURES = Regex("\\d+")
        private val TRAILING_LINK = setOf("de", "à", "que", "qu'")
        private val NON_FEM_PARENS = Regex("\\((?!e\\)).*?\\)")
        /** A slash between two ways to say it, spaced or not: « tu / vous », « stp/svp ». */
        val SLASH = Regex("\\s*/\\s*")

        /** What may stand between two forms typed at once: a slash, a comma or a semicolon. */
        private val LIST = Regex("\\s*[/,;]\\s*")

        /** How far each verdict is from right, so that the worst of several answers stands. */
        private val SEVERITY = Verdict.entries.map {
            listOf(
                Verdict.Correct, Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.SameEnglish, Verdict.SameSound,
                Verdict.MissingArticle, Verdict.WrongGender, Verdict.Close, Verdict.Wrong,
            ).indexOf(it)
        }
        private val PLUS = Regex("\\s+\\+\\s+")
        private val PLUS_TAIL = Regex("\\s+\\+\\s+.*$")
        private val GAP = Regex("\\s*(…|\\.{3})\\s*")
        private val PLACEHOLDER = Regex("\\b(qqn|qqch)\\b")
        private val SOMEONE = Regex("\\bquelqu'un\\b")
        private val SOMETHING = Regex("\\bquelque chose\\b")
        private val TYPED_PLACEHOLDER = Regex("\\b(qqn|qqch|quelqu'un|quelque chose)\\b", RegexOption.IGNORE_CASE)
        private val TRAILING_PUNCT = Regex("[.!?,;:…]+$")
        private val INNER_PUNCT = Regex("[,;:!?«»\"“”]")
        private val BRACKET = Regex("[()]")
        private val ANY_BRACKET = Regex("\\([^)]*\\)|\\[[^\\]]*]")
        private val LETTERS_IN_WORD = Regex("(?<=\\p{L})\\((\\p{L}{1,2})\\)")
        private val AND_SO_ON = Regex("\\b(?:etc\\.?|e\\.g\\.,?)|…")
        private val SPACED_SLASH = Regex("\\s+/\\s+")
        private val SLASHED_WORD = Regex("[^\\s/]+(?:/[^\\s/]+)+")
        private val ENGLISH_MARKS = Regex("[,;:!?\"“”()\\[\\]/]")
        /** A time of day in English, so that "7.30 p.m.", "7:30 pm" and "7:30PM" are the same answer. */
        private val ENGLISH_CLOCK = Regex("\\b(\\d{1,2})(?:[.:](\\d{2}))?\\s?([ap])\\.?m\\b\\.?", RegexOption.IGNORE_CASE)
        private val LEADING_TO = Regex("^to ", RegexOption.IGNORE_CASE)
        /**
         * "A or b" with one word each side. "A hundred or so", "more or less" and "somehow or other"
         * are one answer each: "so", "less" and "other" aren't meanings of the word.
         */
        private val EITHER = Regex("((?:(?:to|a|an|the) )?)(\\S+) or (?:(?:to|a|an|the) )?(?!(?:so|less|other)$)(\\S+)", RegexOption.IGNORE_CASE)
        private val ENGLISH_PLACEHOLDER = Regex("\\b(?:someone|somebody|something)(?: or (?:someone|somebody|something))?\\b(?!')", RegexOption.IGNORE_CASE)
        private val SOMEBODY = Regex("\\bsomebody")
        private val ONES = Regex("\\bone's\\b|\\boneself\\b")
        private val NUMBER_WORDS = setOf(
            "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen",
            "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty",
            "ninety", "hundred", "thousand", "million", "billion", "trillion",
        )
        private val POSSESSIVE = Regex("\\b(?:my|your|his|her|its|our|their)\\b")
        private val REFLEXIVE = Regex("\\b(?:myself|yourself|himself|herself|itself|ourselves|yourselves|themselves)\\b")
        private val MULTI_SPACE = Regex("\\s+")
        private val SPACE_AFTER_APOSTROPHE = Regex("(?<=\\p{L})' +(?=\\p{L})")

        /** The word in a typed answer, without « le » or « une », as forms.json files it. */
        fun bareWord(input: String): String = normalize(splitArticle(tidy(input)).second, accents = true)

        private fun splitArticle(text: String): Pair<String?, String> {
            val lower = text.lowercase()
            for (article in ARTICLES) {
                if (lower.startsWith(article)) return article.trim().removeSuffix("'") to text.substring(article.length).trim()
            }
            return null to text
        }

        /**
         * An answer as typed, trimmed, with each character written one way ([plainCharacters]). « l' école »
         * is « l'école » typed with a space after the apostrophe, as some keyboards add one.
         */
        fun tidy(input: String): String = plainCharacters(input).trim().replace(SPACE_AFTER_APOSTROPHE, "'")

        /** Words that only an accent tells apart from another word, so dropping it is a real mistake. */
        private val ACCENT_PAIRS = setOf(
            "a", "à", "ou", "où", "la", "là", "sur", "sûr", "sure", "sûre", "du", "dû", "des", "dès",
            "mur", "mûr", "mure", "mûre", "tache", "tâche", "jeune", "jeûne", "cote", "côte", "côté",
            "mais", "maïs", "pêcher", "pécher", "foret", "forêt", "marche", "marché", "pêche", "péché",
        )

        private fun unligature(text: String) = text.replace("œ", "oe").replace("æ", "ae")

        /**
         * The verdict on [typed] when it is [expected] but for its accents, both normalised with theirs.
         * The trainers, lessons, and Common mistakes go by it too, so an accent counts the same everywhere.
         */
        fun accentVerdict(typed: String, expected: String, strictAccents: Boolean): Verdict = when {
            ReformSpelling.same(typed, expected) -> Verdict.Correct
            // Oe for œ is how most keyboards type it, not a missing accent, so strict accents let it pass.
            unligature(typed) == unligature(expected) -> Verdict.CorrectWithAccentSlip
            strictAccents || changesMeaning(typed, expected) -> Verdict.Wrong
            else -> Verdict.CorrectWithAccentSlip
        }

        /** True when a missing or extra accent turns one word into another, such as ou for où. */
        private fun changesMeaning(typed: String, expected: String): Boolean =
            typed.split(' ').zip(expected.split(' ')).any { (a, b) -> a != b && a in ACCENT_PAIRS && b in ACCENT_PAIRS }

        fun normalize(text: String, accents: Boolean): String {
            // Most of what Browse and the word finder normalise is a plain word already; tens of
            // thousands of them pass through here when a search starts.
            if (isNormal(text)) return text
            // Trim first, so a final stop followed by a space ("To fall in love. ") is still ignored.
            var s = plainCharacters(text).lowercase().trim().replace(TRAILING_PUNCT, "")
            if (!accents) {
                s = foldAccents(s)
                s = s.replace("œ", "oe").replace("æ", "ae")
            }
            return s.replace(MULTI_SPACE, " ").trim()
        }

        /** Lower-case ASCII letters, digits, hyphens and apostrophes, with single spaces between words: nothing [normalize] would change. */
        private fun isNormal(text: String): Boolean {
            if (text.isEmpty() || text[0] == ' ' || text[text.length - 1] == ' ') return text.isEmpty()
            var previous = 'x'
            for (c in text) {
                val ok = c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '\'' || (c == ' ' && previous != ' ')
                if (!ok) return false
                previous = c
            }
            return true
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
