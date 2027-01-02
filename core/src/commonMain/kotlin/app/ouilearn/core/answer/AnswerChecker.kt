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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters
import kotlin.math.abs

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
 * [isEnglishWord] says the same of an English word, given in lower case and American spelling without its
 * article, a verb with the "to" it was typed with: "house" is no typo for "horse".
 * [genderOf] gives the gender of a French noun, for « les clés sont-elles là ? ».
 * With [requireArticle], a noun with one gender must be typed with un, une, le or la.
 */
class AnswerChecker(
    private val strictAccents: Boolean = false,
    private val requireArticle: Boolean = false,
    private val formsOf: (String) -> List<String> = { emptyList() },
    private val isEnglishWord: (String) -> Boolean = { false },
    private val genderOf: (String) -> Gender? = { null },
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
        val typed = read(input)
        withCapitalAccent(typed, entry)?.let { return slipped(checkFrench(it, entry, region, sameMeaning, mixedUp)) }
        val result = asWritten(typed, entry, region, sameMeaning, mixedUp)
        if (typed.isEmpty() || (result.verdict != Verdict.Wrong && result.verdict != Verdict.Close)) return result
        askedAnotherWay(typed, entry, region)?.let { return it }
        // « Se lever » for a card « lever » that gives "(se lever) to get up".
        val body = splitArticle(typed.replace(BRACKET, "")).second
        if (namedPhrases(entry).filterNot { isSingular(it, entry) && compare(typed, it, keepArticle = true)?.verdict != Verdict.Correct }.any { named -> listOf(named, named.replace(LINK, "")).any { said -> listOf(body, withoutPlaceholders(body)).any { compare(it, said, keepArticle = false)?.verdict == Verdict.Correct } } }) {
            return AnswerResult(Verdict.Alternative, entry.term)
        }
        // « Cela dépend » is « ça dépend » as it is written, though nobody says « comment cela va ».
        if (CELA.containsMatchIn(typed) && FREE_CA.containsMatchIn(entry.term)) {
            val said = checkFrench(typed.replace(CELA, "ça"), entry, region, sameMeaning, mixedUp)
            if (SEVERITY[said.verdict.ordinal] < SEVERITY[result.verdict.ordinal]) return said
        }
        return politely(typed, entry, region) ?: result
    }

    /** « A demain » as « à demain », where the card or another way to say it starts so. Null where accents count strictly. */
    private fun withCapitalAccent(typed: String, entry: Entry): String? =
        if (strictAccents) null else withCapitalAccent(typed, listOf(entry.term) + (entry.variants + entry.synonyms).map { it.term })

    private fun slipped(result: AnswerResult): AnswerResult =
        if (result.verdict == Verdict.Correct) result.copy(verdict = Verdict.CorrectWithAccentSlip) else result

    /** [typed] against the words of the card and the others, in their own order: all that a dictation may be. */
    private fun asWritten(typed: String, entry: Entry, region: Region, sameMeaning: List<String> = emptyList(), mixedUp: List<String> = emptyList()): AnswerResult = when {
        typed.isEmpty() -> AnswerResult(Verdict.Wrong, null)
        entry.type == EntryType.Sentence -> checkSentence(typed, entry, region)
        else -> checkWord(typed, entry, region, sameMeaning, mixedUp)
    }

    /**
     * « L'addition, s'il te plaît » for « l'addition, s'il vous plaît » is another way to say it, and
     * « l'addition » alone leaves the please out: a near miss. « Svp » will do, and the please may come
     * first. Null where the card asks for nothing.
     */
    private fun politely(typed: String, entry: Entry, region: Region): AnswerResult? {
        val term = entry.term.replace(PLEASE, "")
        if (term == entry.term || term.isBlank()) return null
        val asked = typed.replace(TYPED_PLEASE, "").replace(PLEASE_FIRST, "")
        val bare = entry.copy(term = term, variants = emptyList(), synonyms = entry.synonyms.map { it.copy(term = it.term.replace(PLEASE, "")) })
        val said = checkFrench(asked, bare, region).verdict
        if (SEVERITY[said.ordinal] >= SEVERITY[Verdict.Close.ordinal]) return null
        return AnswerResult(if (asked == typed) Verdict.Close else Verdict.Alternative, entry.term)
    }

    private fun checkWord(typed: String, entry: Entry, region: Region, sameMeaning: List<String>, mixedUp: List<String>): AnswerResult {
        val expected = entry.term
        val primary = buildList {
            add(expected to entry.genderOf(expected))
            entry.feminine.forEach { add(it to entry.genderOf(it)) }
            // A variant with a card of its own is another expression: right, but not the one this card teaches.
            entry.variants.filter { it.card == null && (it.region == Region.All || it.region == region) }.forEach { add(it.term to it.gender) }
            if (entry.pos == ADJECTIVE) BEFORE_A_VOWEL[entry.term]?.let { add(it to null) }
        }.distinctBy { it.first }
        asShown(typed, entry, primary.map { it.first })?.let { return it }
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
            return typedParts.map { checkWord(it, entry, region, sameMeaning, mixedUp) }.maxBy { SEVERITY[it.verdict.ordinal] }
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
            val bodies = bodiesOf(body, entry)
            for ((candidate, gender) in primary) {
                val match = bodies.firstNotNullOfOrNull { compare(it, candidate, keepArticle = phrase) } ?: continue
                // A phrase that starts with its own article has that article's gender: « un coup de soleil ».
                val shownGender = gender ?: genderOf(match.article)
                if (typedArticle != null && shownGender != null && !articleMatches(typedArticle, shownGender)) {
                    return AnswerResult(Verdict.WrongGender, candidate)
                }
                // l', les and de l' don't show the gender, so they count as no article, unless the card itself shows one of them.
                val enough = typedArticle in GENDERED_ARTICLES || (typedArticle in ELIDED_ARTICLES && Articles.hidesGender(entry))
                if (requireArticle && match.verdict != Verdict.Wrong && Articles.hasGender(entry) && !enough) {
                    return AnswerResult(Verdict.MissingArticle, candidate)
                }
                return AnswerResult(match.verdict, candidate, accentsOnly = match.verdict == Verdict.Wrong)
            }
        }
        val bodies = readings.flatMap { bodiesOf(it.second, entry) }.distinct()
        // « Un toilette » is no better in France than in Québec, where « une toilette » is the card's own word.
        entry.variants.filter { it.card == null && it.gender != null }.firstOrNull { variant ->
            readings.any { (article, body) -> article != null && !articleMatches(article, variant.gender!!) && compare(body, variant.term, keepArticle = false)?.verdict == Verdict.Correct }
        }?.let { return AnswerResult(Verdict.WrongGender, it.term) }
        others.firstOrNull { (_, terms) ->
            terms.any { other ->
                bodies.any { val v = compare(it, other, keepArticle = false)?.verdict; v == Verdict.Correct || v == Verdict.CorrectWithAccentSlip }
            }
        }?.let { return AnswerResult(it.first, expected) }
        val word = readings.first().second
        // « décélérer » for « accélérer »: a letter or two away, but the opposite is no typo.
        if (entry.antonyms.any { opposite -> bodies.any { compare(it, opposite.term, keepArticle = phrase) != null } }) return AnswerResult(Verdict.Wrong, null)
        // Another form of the card's own word, « chevaux » for « cheval », is the right word in the wrong form.
        if (isOwnForm(word, entry)) return AnswerResult(Verdict.Close, expected)
        // « Moquer » for « se moquer », or « avoir besoin » for « avoir besoin de », says most of it.
        if (primary.any { (candidate, _) -> unfinished(candidate, phrase).any { form -> bodies.any { ReformSpelling.same(plain(it, accents = false), plain(form, accents = false)) } } }) {
            return AnswerResult(Verdict.Close, expected)
        }
        primary.firstOrNull { (candidate, _) -> bodies.any { isClose(it, candidate, keepArticle = phrase) } }?.let { (candidate, _) ->
            return AnswerResult(if (isOtherWord(word, entry)) Verdict.Wrong else Verdict.Close, candidate)
        }
        // « Ami ou amie » is both forms, as « ami, amie » is. It comes last, since « tôt ou tard » is one expression.
        val either = typed.split(OR).filter { it.isNotBlank() }
        if (either.size > 1) return either.map { checkWord(it, entry, region, sameMeaning, mixedUp) }.maxBy { SEVERITY[it.verdict.ordinal] }
        return AnswerResult(Verdict.Wrong, null)
    }

    /** The readings of a typed answer without someone and something, and without the « faire » or « infinitif » that stands for what follows. */
    private fun bodiesOf(body: String, entry: Entry): List<String> {
        val bare = listOf(body, withoutPlaceholders(body))
        return (if (" + " in entry.term) bare + bare.map { it.replace(WHAT_FOLLOWS, "") } else bare).distinct()
    }

    /**
     * The card's question in another order, or null when [typed] is no such thing. A synonym's is another
     * way to say it on a word or an expression, and as right as the card's on a sentence, as ever.
     */
    private fun askedAnotherWay(typed: String, entry: Entry, region: Region): AnswerResult? {
        fun said(ways: List<Alternative>) = ways.filter { it.region == Region.All || it.region == region }.map { it.term }
        if (entry.type == EntryType.Sentence) return askedAnotherWay(typed, listOf(entry.term) + said(entry.synonyms))
        askedAnotherWay(typed, listOf(entry.term) + said(entry.variants.filter { it.card == null }))?.let { return it }
        return askedAnotherWay(typed, (entry.variants + entry.synonyms).map { it.term })?.let { AnswerResult(if (it.verdict == Verdict.Correct) Verdict.Alternative else it.verdict, entry.term, it.accentsOnly) }
    }

    /**
     * « Combien est-ce que ça coûte ? » for « combien ça coûte ? », or null when [typed] is no such
     * question. « As tu » and « est ce que » without their hyphens are near misses.
     */
    private fun askedAnotherWay(typed: String, terms: List<String>): AnswerResult? {
        // « Vous pouvez m'aider ? / tu peux m'aider ? » is two questions.
        val questions = terms.flatMap { it.split(SLASH) }.filter { '?' in it && typed.length <= 2 * it.length + EST_CE_QUE }
        questions.firstNotNullOfOrNull { term -> QuestionForms.alike(typed, term, genderOf)?.let { term to it } }?.let { (term, alike) ->
            val verdict = verdict(alike.first, alike.second)
            return AnswerResult(verdict, term, accentsOnly = verdict == Verdict.Wrong)
        }
        for (form in if (questions.isEmpty()) emptyList() else QuestionForms.mended(typed)) for (term in questions) {
            val verdict = QuestionForms.alike(form, term, genderOf)?.let { verdict(it.first, it.second) } ?: continue
            // The learner's own order, put right, shows what the slip was. The card's would look like the mistake.
            if (verdict != Verdict.Wrong) return AnswerResult(Verdict.Close, if (verdict == Verdict.Correct) form else term)
        }
        return null
    }

    /** The phrases a card names in the brackets of its meanings: « se lever » in "(se lever) to get up", « avoir envie de » in "urge (avoir envie de: to feel like)". */
    private fun namedPhrases(entry: Entry): List<String> = entry.en.flatMap { meaning ->
        NAMED_FIRST.findAll(meaning).flatMap { it.groupValues[1].split(',') } + NAMED_WITH_MEANING.findAll(meaning).map { it.groupValues[1] }
    }.map { it.trim() }.filter { phrase ->
        phrase != entry.term && phrase.split(' ', '\'').any { it == entry.term || entry.id in formsOf(it.lowercase()) }
    }

    /** « Une menotte » in "(une menotte) little hand" of « menottes »: right with its article, while « menotte » alone is only near the plural asked for. */
    private fun isSingular(phrase: String, entry: Entry): Boolean =
        entry.gender?.plural == true && splitArticle(phrase).let { (article, word) -> article != null && ' ' !in word }

    /** [candidate] without the « se » it starts with, or without the small word it ends in. */
    private fun unfinished(candidate: String, phrase: Boolean): List<String> = FrenchNotation.ways(candidate, keepArticle = phrase).flatMap { (_, form) ->
        listOf(form.replace(SE, ""), form.replace(LINK, "")).filter { it != form && it.isNotBlank() }
    }

    /**
     * The card's wording typed as the card shows it or as the voice reads it, notation and all:
     * « avoir beau + infinitif », « se rendre compte de / que », « un auteur / une autrice (auteure) »,
     * and in a dictation « ami, amie » or « casser les pieds à quelqu'un ». Null when [typed] is
     * anything else.
     */
    private fun asShown(typed: String, entry: Entry, terms: List<String>): AnswerResult? {
        val withArticle = Articles.withArticle(entry)
        val strict = shownKey(typed, accents = true)
        val loose = shownKey(typed, accents = false)
        for (text in (listOfNotNull(withArticle, entry.shownTerm()) + terms + terms.flatMap(FrenchNotation::halves)).distinct()) {
            for (form in listOf(text, Punctuation.spoken(text)).distinct()) {
                if (shownKey(form, accents = false) != loose) continue
                val verdict = verdict(strict, shownKey(form, accents = true))
                val bare = text != withArticle && requireArticle && Articles.hasGender(entry)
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
     * the sound was right and the word wasn't, a near miss. The same question in another order, or « cela »
     * for « ça », isn't what was heard.
     */
    fun checkHeard(input: String, entry: Entry, region: Region, soundsLike: List<String>, ruledOut: List<String> = emptyList()): AnswerResult {
        val typed = read(input)
        withCapitalAccent(typed, entry)?.let { return slipped(checkHeard(it, entry, region, soundsLike, ruledOut)) }
        val result = asWritten(typed, entry, region)
        if (result.verdict != Verdict.Close && result.verdict != Verdict.Wrong) return result
        // « slt » is read « salut », and either is what was heard.
        val inFull = Punctuation.inFull(entry.term)
        if (inFull != entry.term) {
            val said = asWritten(typed, entry.copy(term = inFull), region)
            if (said.verdict != Verdict.Wrong || said.accentsOnly) return said
        }
        val body = splitArticle(typed).second
        fun among(words: List<String>) = words.any { normalize(it, accents = true) == normalize(body, accents = true) }
        return when {
            among(soundsLike) -> AnswerResult(Verdict.SameSound, entry.term)
            among(ruledOut) -> AnswerResult(Verdict.Close, entry.term)
            else -> result
        }
    }

    /**
     * A whole sentence: commas, stops and the spaces before ? and ! don't count, the words do. The
     * card's other ways of saying it (its synonyms, from the lesson's accepted translations) count as
     * fully right. Unlike a single word, a sentence keeps its first word, even when it's an article.
     */
    private fun checkSentence(typed: String, entry: Entry, region: Region): AnswerResult {
        val expected = entry.term
        val candidates = (listOf(expected) + entry.synonyms.filter { it.region == Region.All || it.region == region }.map { it.term })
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
            FIGURES.findAll(b).map { it.value }.toList() == figures && isNear(a, b)
        }
        return if (near != null) AnswerResult(Verdict.Close, near) else AnswerResult(Verdict.Wrong, null)
    }

    private fun sentenceWords(text: String, accents: Boolean) =
        normalize(spacedFigures(text).replace(SENTENCE_PUNCT, " "), accents)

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

    /** [input] with someone and something abbreviated as the cards write them: dictionaries have « qn » and « qch. » too. */
    private fun read(input: String): String = tidy(input).replace(SHORT_SOMEONE, "qqn").replace(SHORT_SOMETHING, "qqch")

    private fun isOwnForm(typed: String, entry: Entry): Boolean {
        val word = normalize(typed, accents = true)
        return word.isNotEmpty() && ' ' !in word && entry.id in formsOf(word)
    }

    /**
     * A card also takes the answers of [Entry.accept], which it doesn't show. The result then names
     * the card's own first meaning, so no message shows an answer the card doesn't. A meaning of one of
     * the [opposites] is wrong, however near it is.
     */
    fun checkEnglish(input: String, entry: Entry, opposites: List<Entry> = emptyList()): AnswerResult =
        EnglishAnswers.check(start(input), entry, isEnglishWord, opposites)

    private class Match(val verdict: Verdict, val article: String?)

    /**
     * How [typed] compares with one of the ways to write [candidate], or null when it is none of them.
     * With [keepArticle] the candidate's first « le » or « une » has to be typed.
     */
    private fun compare(typed: String, candidate: String, keepArticle: Boolean): Match? {
        val forms = FrenchNotation.ways(candidate, keepArticle)
        val strict = plain(typed, accents = true)
        forms.firstOrNull { (_, form) -> ReformSpelling.same(strict, plain(form, accents = true)) }?.let { return Match(Verdict.Correct, it.first) }
        val loose = plain(typed, accents = false)
        val (article, form) = forms.firstOrNull { (_, form) -> plain(form, accents = false) == loose } ?: return null
        return Match(verdict(strict, plain(form, accents = true)), article)
    }

    private fun verdict(typed: String, expected: String): Verdict = accentVerdict(typed, expected, strictAccents)

    private fun isClose(typed: String, candidate: String, keepArticle: Boolean): Boolean {
        val a = plain(typed, strictAccents)
        return FrenchNotation.ways(candidate, keepArticle).any { (_, target) -> isNear(a, plain(target, strictAccents)) }
    }

    /**
     * A term's words alone: « ne… jamais » is right typed with three stops, a space or neither, and
     * « ça va bien, merci » with or without its comma.
     */
    private fun plain(text: String, accents: Boolean) = normalize(text.replace(GAP, " ").replace(INNER_PUNCT, " "), accents)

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
        private val ELIDED_ARTICLES = setOf("l", "de l")
        private const val ADJECTIVE = "adjectif"

        /** How much longer than twice the card's question another order of it may be: room for « est-ce que » and a few spaces. */
        private const val EST_CE_QUE = 20
        private const val LONGEST_ANSWER = 1_000
        /** The tag of the proverbs family in tools/idioms/data.py. */
        const val PROVERBS = "proverbs"

        /** The masculine an adjective takes before a vowel or a mute h: « un bel arbre », « un vieil ami ». */
        private val BEFORE_A_VOWEL = mapOf("beau" to "bel", "nouveau" to "nouvel", "vieux" to "vieil", "fou" to "fol", "mou" to "mol")
        private val SENTENCE_PUNCT = Regex("[,;:!?.«»\"“”„…]")
        private val GLUED_HOUR = Regex("(?<=\\d)\\s*h\\s*(?![\\p{L}])", RegexOption.IGNORE_CASE)
        private val GLUED_SIGN = Regex("(?<=\\d)\\s*([%€$])")
        private val CLOCK = Regex("(?<=\\d):(?=[0-5]\\d(?!\\d))")

        /** A number in groups of three, with the space French puts between them, or the comma or point of other languages. */
        private val THOUSANDS = Regex("(?<![\\d,.])[1-9]\\d{0,2}(?:[ \\u00A0\\u202F,.]\\d{3})+(?!\\d)")
        private val FIGURES = Regex("\\d+")
        /** A slash between two ways to say it, spaced or not: « tu / vous », « stp/svp ». */
        val SLASH = Regex("\\s*/\\s*")

        /** What may stand between two forms typed at once: a slash, a comma or a semicolon. */
        internal val LIST = Regex("\\s*[/,;]\\s*")

        private val OR = Regex("\\s+ou\\s+", RegexOption.IGNORE_CASE)

        /** How far each verdict is from right, so that the worst of several answers stands. */
        internal val SEVERITY = Verdict.entries.map {
            listOf(
                Verdict.Correct, Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.SameEnglish, Verdict.SameSound,
                Verdict.MissingArticle, Verdict.WrongGender, Verdict.Close, Verdict.Wrong,
            ).indexOf(it)
        }
        internal val GAP = Regex("\\s*(…|\\.{3})\\s*")
        private val SOMEONE = Regex("\\bquelqu'un\\b")
        private val SOMETHING = Regex("\\bquelque chose\\b")
        private val SHORT_SOMEONE = Regex("(?<![\\p{L}-])(?:qqn\\.|qn\\b\\.?)", RegexOption.IGNORE_CASE)
        private val SHORT_SOMETHING = Regex("(?<![\\p{L}-])(?:qqch\\.|qch\\b\\.?)", RegexOption.IGNORE_CASE)
        private val TYPED_PLACEHOLDER = Regex("\\b(qqn|qqch|quelqu'un|quelque chose)\\b", RegexOption.IGNORE_CASE)

        /** With the comma before it, so never the card « s'il vous plaît / s'il te plaît » itself. */
        private val PLEASE = Regex("(?<=\\p{L}),? s'il (?:te|vous) pla[iî]t", RegexOption.IGNORE_CASE)
        private val TYPED_PLEASE = Regex("(?<=\\p{L}),? (?:s'il (?:te|vous) pla[iî]t|svp|stp|s\\.v\\.p\\.)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val PLEASE_FIRST = Regex("^(?:s'il (?:te|vous) pla[iî]t|svp|stp),? (?=\\p{L})", RegexOption.IGNORE_CASE)
        private val CELA = Regex("\\bcela\\b", RegexOption.IGNORE_CASE)

        /** « Ça » where « cela » says the same, so not in « ça va », « ça y est », or « ça a pas d'allure ». */
        private val FREE_CA = Regex("(?<!\\p{L})ça (?!va\\b|y est|alors|marche|caille|roule|gaze|passe|a pas)", RegexOption.IGNORE_CASE)
        /** Not after a « + » or a gap, where the word is the card's notation and has to be the right one. */
        private val WHAT_FOLLOWS = Regex("(?<![+….]) (?:faire(?: qqch| quelque chose)?|(?:l'|un )?(?:infinitif|subjonctif|indicatif)|(?:un )?(?:nom|verbe|adjectif))$", RegexOption.IGNORE_CASE)
        private val NAMED_FIRST = Regex("(?:^|[,;] ?)\\(([^):]+)\\)")
        private val NAMED_WITH_MEANING = Regex("[(;,] ?([^():;,]+?) ?: ")
        private val SE = Regex("^(?:se |s')")
        private val LINK = Regex(" (?:de|à)$")
        private const val TRAILING_PUNCT = ".!?,;:…"
        private val INNER_PUNCT = Regex("[,;:!?«»\"“”„]")
        private val BRACKET = Regex("[()]")
        internal val MULTI_SPACE = Regex("\\s+")
        private val SPACE_AFTER_APOSTROPHE = Regex("(?<=\\p{L})' +(?=\\p{L})")

        /** The word in a typed answer, without « le » or « une », as forms.json files it. */
        fun bareWord(input: String): String = normalize(splitArticle(tidy(input)).second, accents = true)

        internal fun splitArticle(text: String): Pair<String?, String> {
            val lower = text.lowercase()
            for (article in ARTICLES) {
                if (lower.startsWith(article)) return article.trim().removeSuffix("'") to text.substring(article.length).trim()
            }
            return null to text
        }

        /**
         * As much of a typed answer as is read, several times the longest right one. For each `(?<=\p{L})`
         * an iPhone goes through all the text before it, which took minutes for a pasted page.
         */
        private fun start(input: String): String = input.trimStart().take(LONGEST_ANSWER)

        /**
         * An answer as typed, trimmed, with each character written one way ([plainCharacters]). « l' école »
         * is « l'école » typed with a space after the apostrophe, as some keyboards add one. Of a page
         * pasted by mistake only the start is read.
         */
        fun tidy(input: String): String = plainCharacters(start(input)).trim().replace(SPACE_AFTER_APOSTROPHE, "'")

        /** Words that only an accent tells apart from another word, so dropping it is a real mistake. */
        private val ACCENT_PAIRS = setOf(
            "a", "à", "ou", "où", "la", "là", "sur", "sûr", "sure", "sûre", "du", "dû", "des", "dès",
            "mur", "mûr", "mure", "mûre", "tache", "tâche", "jeune", "jeûne", "cote", "côte", "côté",
            "mais", "maïs", "pêcher", "pécher", "foret", "forêt", "marche", "marché", "pêche", "péché",
        )

        /**
         * « 19h30 », « 19:30 » and « 5% » are typed as often as « 19 h 30 » and « 5 % », and « 1000 » as
         * « 1 000 », so both read the same. For text that still has its punctuation.
         */
        internal fun spacedFigures(text: String): String =
            if (text.none(Char::isDigit)) text else text.replace(CLOCK, " h ").replace(GLUED_HOUR, " h ").replace(GLUED_SIGN) { " ${it.groupValues[1]}" }
                .replace(THOUSANDS) { number -> number.value.filter(Char::isDigit) }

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

        /**
         * [typed] with « À » for the capital « A » it begins with, when one of [answers] begins with « À »;
         * otherwise null. Many French people leave the accent off a capital, and the French keyboard of
         * Windows has no key for it, so « A bientôt » misses only its accent. « a bientôt » is the verb.
         */
        fun withCapitalAccent(typed: String, answers: Collection<String>): String? =
            if (typed.startsWith("A ") && answers.any { it.startsWith("À ") } && answers.none { it.startsWith("A ") }) "À" + typed.drop(1) else null

        /** True when a missing or extra accent turns one word into another, such as ou for où. */
        private fun changesMeaning(typed: String, expected: String): Boolean =
            typed.split(' ').zip(expected.split(' ')).any { (a, b) -> a != b && a in ACCENT_PAIRS && b in ACCENT_PAIRS }

        fun normalize(text: String, accents: Boolean): String {
            // Most of what Browse and the word finder normalise is a plain word already; tens of
            // thousands of them pass through here when a search starts.
            if (isNormal(text)) return text
            // Trim first, so a final stop followed by a space ("To fall in love. ") is still ignored.
            var s = plainCharacters(text).lowercase().trim().trimEnd { it in TRAILING_PUNCT }
            if (!accents) {
                s = foldAccents(s)
                s = s.replace("œ", "oe").replace("æ", "ae")
            }
            return (if ("  " in s) s.replace(MULTI_SPACE, " ") else s).trim()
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

        /**
         * Whether [typed] is a slip or two away from [expected], both normalised. Two letters that changed
         * places are one slip, and so are the hyphens left out of a longer expression, however many it has.
         */
        internal fun isNear(typed: String, expected: String): Boolean {
            if (expected.length < 4) return false
            val maxDist = if (expected.length < 8) 1 else 2
            return (abs(typed.length - expected.length) <= maxDist && levenshtein(typed, expected) <= maxDist) ||
                isSwapped(typed, expected) || ('-' in expected && typed.replace('-', ' ') == expected.replace('-', ' '))
        }

        /** Whether [typed] is [expected] with two neighbouring letters the other way round: « maiosn » for « maison ». */
        private fun isSwapped(typed: String, expected: String): Boolean {
            if (typed.length != expected.length) return false
            val at = typed.commonPrefixWith(expected).length
            return at + 1 < typed.length && typed[at] == expected[at + 1] && typed[at + 1] == expected[at] &&
                typed.regionMatches(at + 2, expected, at + 2, typed.length - at - 2)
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
