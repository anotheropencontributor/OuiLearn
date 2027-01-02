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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.EnglishForms
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.english.EnglishInflections
import app.ouilearn.core.english.EnglishPlurals
import app.ouilearn.core.english.EnglishSayings
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant

/**
 * Matches a search box query against an entry's search text (its term, meanings, variants, synonyms
 * and tags, each normalised and separated by " | "). A word looked up from another app often comes
 * with its article, « la maison » or « l'école », while nouns are stored without one, so the bare
 * noun is searched for too. English is found in any spelling: « color » finds "colour", and a word
 * the 1990 reform spells another way is found either way: « weekend » finds « week-end », « ognon » finds « oignon ».
 * A hyphen and a space are the same, so « rendez vous » finds « rendez-vous ». One or two letters are found
 * only where a word starts.
 *
 * Accents are left out on both sides, unless [strictAccents]: then the query keeps them, and the search
 * text it is matched against must keep them too (`SearchTexts.of` with accents).
 */
class BrowseSearch(query: String, private val strictAccents: Boolean = false) {
    private val full = elided(normalize(query, strictAccents))
    private val bare = TYPED_ARTICLE.replaceFirst(full, "").ifBlank { full }

    private val accented = elided(normalize(query, strictAccents = true))
    private val accentedBare = TYPED_ARTICLE.replaceFirst(accented, "").ifBlank { accented }

    private val fulls = spellings(full, strictAccents)
    /** Without the hyphens added or taken off: "a show-off" comes after "to show off" for "show off". */
    private val asTyped = (setOf(full.replace(' ', '-'), full.replace('-', ' ')) - full).let { other -> fulls.filter { it !in other } }
    private val bares = if (bare == full) emptyList() else spellings(bare, strictAccents)

    /** The query as a word British English spells another way, "check" as "cheque", which only counts in a meaning. « Tiré » isn't "tire". */
    private val otherReading = if (accented.length > LONGEST_NAME) null else EnglishSpelling.otherReading(accented).takeIf { it != accented }

    /** A word with an accent isn't English. */
    private val maybeEnglish = accented == full || !strictAccents && accented.none { it > 'z' }

    /** Whether it can be an English word or saying to find in another form. A longer text is none. */
    private val shortEnglish = maybeEnglish && full.length <= LONGEST_SAYING

    /** English in another form finds the meaning it is a form of: "wolves" « loup », "went" « aller », "bigger" « grand ». */
    private val plainForms = if (!shortEnglish) emptyList() else singulars(full) + EnglishInflections.meanings(full).flatMap(::inEnglish)

    /** A whole sentence as a card may have it in other words, "what's your name" for "what is your name". */
    private val sayings = if (!shortEnglish) emptyList() else EnglishSayings.wordings(full).flatMap(::inEnglish)

    /** What was typed is said in French with this, on the page of another word: "I'm thirsty", « j'ai soif ». */
    val said: EnglishSayings.Said? = if (shortEnglish) EnglishSayings.said(full) else null

    /** An English noun typed with its article, "the cat", without it: found only as a whole meaning, since « a pris » is French. */
    private val nouns = if (!maybeEnglish || full.length > LONGEST_NAME) emptyList() else {
        val noun = ENGLISH_ARTICLE.replaceFirst(full, "")
        if (noun == full) emptyList() else (inEnglish(noun) + EnglishSpelling.otherReading(noun) + singulars(noun)).distinct()
    }

    /** An English word typed apart or with a hyphen that a card writes together: "hair dryer", "co-worker". "To p" isn't "top", but the start of "to pay". */
    private val together = if (!shortEnglish || full.count { it == ' ' || it == '-' } != 1 || full.startsWith("to ") || full.startsWith("a ") || isFrenchApart(full)) emptyList() else {
        inEnglish(full.replace(" ", "").replace("-", "")).distinct()
    }

    /** Two forms of a word as a card or a dictionary writes them together, « glissant / glissante » or « un ami / une amie ». */
    private val forms = if ('/' !in full || full.length > LONGEST_NAME) emptyList() else {
        full.replace(BRACKETED, " ").split('/').mapNotNull { it.tidy() }.map { ARTICLE.replaceFirst(it, "") }.filter { it.isNotEmpty() }
    }

    /** The verb typed with its pronoun, « lever » for « se lever » and « moquer » for « se moquer de »: most are on the card of the verb alone. */
    private val reflexive: String? = if (accented.length > LONGEST_NAME) null else REFLEXIVE_VERB.matchEntire(accented)?.groupValues?.get(1)

    /** The query as [names] and [phraseMeanings] give the phrases of a card, with its accents. */
    val phrases: Set<String> by lazy {
        if (accented.length > LONGEST_NAME) emptySet() else spellings(accented, strictAccents = true).flatMapTo(LinkedHashSet()) { names(it) + it }
    }

    /** The meanings of the cards that the query is in other words, or another form of, each with whether it is a whole sentence. */
    val otherPhrases: Map<String, Boolean> get() = plainForms.associateWith { false } + sayings.associateWith { true }

    /** The [phrases] by their letters alone, as [letters] leaves them. Two forms typed together are no name. */
    val phraseLetters: Set<String> by lazy { if ('/' in full) emptySet() else phrases.mapTo(HashSet(), ::letters) - "" }

    /**
     * What every text that [matches] holds, whichever spelling it has: "rendez" for « rendez vous » and
     * « rendez-vous ». Most texts don't, so tens of thousands of them are passed over with one look.
     */
    private val always: String = if (full.length > LONGEST_NAME) "" else shared(fulls + bares + listOfNotNull(otherReading) + forms + nouns)

    /** The meanings found only as a whole, whose letters can be quite others than those typed, and what they all hold. */
    private val inOtherWords: List<String> = (sayings + plainForms + together).distinct()
    private val alwaysInOther: String = if (inOtherWords.isEmpty()) "" else shared(inOtherWords)

    val isEmpty get() = full.isEmpty()

    /** Whether an article was typed, which makes the word French: « la house ». */
    val hasArticle: Boolean get() = bare != full

    /** One or two letters are inside most words, so they only count where a word starts: "a" isn't in « chat », nor the "p" of « la p ». */
    private fun isIn(searchText: String, typed: String): Boolean =
        if (typed.length < 3 && typed.any { it.isLetterOrDigit() }) startsAWord(searchText, typed) else typed in searchText

    /** Three letters or fewer, which may only be the start of what is being typed. */
    val isShort get() = full.length < 4

    /** Whether [term] is what was typed but for its apostrophes and hyphens: « jusqua » is « jusqu'à ». */
    fun sameLetters(term: String): Boolean = letters(normalize(term, strictAccents)).let { name ->
        name in phraseLetters || !strictAccents && phraseLetters.any { normalize(it, strictAccents = false) == name }
    }

    fun matches(searchText: String) = isEmpty || always in searchText && (
        fulls.any { isIn(searchText, it) } || bares.any { isIn(searchText, it) } ||
            otherReading != null && startsAWord(searchText, otherReading) || isForm(searchText) || isMeaning(searchText, nouns)
        ) || inOtherWords.isNotEmpty() && alwaysInOther in searchText && isMeaning(searchText, inOtherWords)

    /** Whether the word itself, not a meaning or a synonym, is one of the [forms]. */
    private fun isForm(searchText: String): Boolean = forms.any { it == searchText.substringBefore(" | ") }

    /** Whether one of the meanings is one of [words]. Only a whole one: "men" is not a search for « mandat », a mandate. */
    private fun isMeaning(searchText: String, words: List<String>): Boolean = words.any { one ->
        one in searchText && searchText.split(" | ").drop(1).any { field ->
            field == one || meanings(field, head = false).any { it == one }
        }
    }

    /** [matches] for text as it is written, such as a verb form or a grammar word and its gloss. */
    fun matchesText(text: String) = matches(normalize(text, strictAccents))

    /**
     * Whether the query is the whole word or one whole field of it (an English meaning, a variant, a
     * tag): someone looking for this word, not a few letters that happen to be in it. Stricter than a
     * [rank] of 1: "noodles" isn't the whole of "(les pâtes) pasta, noodles", so a word that is listed
     * only when searched for in full isn't listed for one of the words its meaning lists.
     */
    fun isWhole(searchText: String): Boolean {
        if (isEmpty) return false
        val fields = searchText.split(" | ")
        return fulls.any { it in fields } || bares.any { it == fields.first() } || nouns.isNotEmpty() && fields.drop(1).any { it in nouns }
    }

    /**
     * Whether the query is the whole of a sentence one of the fields has, in these words or the ones of [EnglishSayings].
     * "Thank you" isn't the whole of "That's all, thank you".
     */
    fun isSaying(searchText: String): Boolean {
        if (!shortEnglish || ' ' !in full) return false
        val sentences = sayings + full
        return sentences.any { it in searchText } &&
            searchText.split(" | ").drop(1).any { field -> field.replace(BRACKETED, " ").tidy()?.trimEnd('?', '!', ' ') in sentences }
    }

    /**
     * Whether several words were typed that [searchText] has together: « sac de couchage » in the note on « couchage ».
     * « La petite » and « il a » are one word with its article or its subject. « Du mal » can be one too, but
     * it is also in « avoir du mal à ».
     */
    fun isPhraseIn(searchText: String): Boolean = ' ' in SUBJECT.replaceFirst(ARTICLE.replaceFirst(full, ""), "") && fulls.any { startsAWord(searchText, it) }

    /** Whether a word of [searchText] starts with the letters typed: « mélan », which is on its way to « mélange ». */
    fun startsAWordOf(searchText: String): Boolean = fulls.any { startsAWord(searchText, it) }

    /**
     * Whether one of the meanings of [searchText] is what was typed, or its singular: « série » is "series" too, and
     * « conséquence » "consequences". « Bée » isn't "bee", only the feminine of « bé ».
     */
    fun isAMeaning(searchText: String): Boolean {
        val fields = searchText.split(" | ")
        val others = fields.filter { it != fields.first() + "e" }.joinToString(" | ")
        return isMeaning(others, fulls) || isMeaning(others, plainForms)
    }

    /**
     * How closely the entry matches, from 0 to 6:
     * 0. the entry itself (« pâte »);
     * 1. one of its meanings, variants, synonyms or tags, or one of the meanings a field lists, with
     *    brackets, "to", "to be" and "a" or "the" left out: "pasta" in "(les pâtes) pasta, noodles", "run" in "to run";
     * 2. one of its meanings in another form, « loup » for "wolves" and « aller » for "went";
     * 3. the start of the entry (« pastis » for « past »);
     * 4. the start of another field or of one of its meanings (« pastaga », a synonym of « pastis », for "pasta");
     * 5. the start of a word inside a field;
     * 6. anywhere else.
     * An English noun typed with its article ranks as without it, and one of two forms looked up together
     * ranks as the entry itself. A query that needed its article taken off ranks one lower. With [leadA] off, "a" stays on a
     * meaning, since without accents a French « à sec » reads "a sec".
     */
    fun rank(searchText: String, leadA: Boolean = true): Int {
        val fields = searchText.split(" | ")
        val leads = if (leadA) ENGLISH_LEADS else LEADS_BUT_A
        if (isForm(searchText)) return 0
        val whole = fulls.minOf { rank(fields, it, leads) }
        val withArticle = if (otherReading == null || whole < 2) whole else minOf(whole, maxOf(1, rank(fields, otherReading, leads)))
        // One lower, but past [OTHER_FORM], which a meaning without its article is not.
        val withoutArticle = if (bares.isEmpty()) 6 else bares.minOf { rank(fields, it, leads) }.let { if (it == 1) OTHER_FORM + 1 else it + 1 }
        val best = minOf(withArticle, withoutArticle)
        return when {
            best > 1 && (isMeaning(searchText, nouns) || isMeaning(searchText, sayings) || isMeaning(searchText, together)) -> 1
            best > OTHER_FORM && isMeaning(searchText, plainForms) -> OTHER_FORM
            else -> best
        }
    }

    /**
     * How the query matches [meaning], an English meaning of a word: 0 when it is the meaning or one
     * of the meanings it lists as written ("pasta" in "(les pâtes) pasta, noodles"), 1 when only once
     * "to", "to be", "a" or "the" is left out ("cough" in "to cough"), 2 otherwise. Tells a word whose first
     * meaning is the query from one with the query further down its list, and the noun from the verb: "an
     * interview" is 1 for "interview" and 2 for "to interview". One that only differs by a hyphen is 2 as well.
     * A sentence in other words is 1, and so is what is called out: "goodness" is "kindness, goodness" before "goodness!".
     */
    fun meaningMatch(meaning: String): Int {
        if (isEmpty) return 2
        val text = normalize(meaning, strictAccents)
        val readings = asTyped + listOfNotNull(otherReading)
        if (readings.any { it == text }) return 0
        var best = if (text in nouns || text in sayings) 1 else 2
        for (part in meanings(text, head = false, leads = emptyList())) {
            if (readings.any { it == part }) {
                val calledOut = "$part?" in text || "$part!" in text
                if (!calledOut || ' ' in part && text.startsWith(part)) return 0
                best = 1
            }
            if (part in sayings) best = 1
            if (best == 2 && (part in nouns || withoutLeads(part).any { it in readings } || withoutLeads(part, ARTICLES).any { it in nouns })) best = 1
        }
        return best
    }

    /**
     * How a query that is another form of a word matches [meaning], the first one of a card: 0 as "went" does "to go",
     * 1 as "I'm late" does "late" (after "to be late") or "leaves" does "to leave" (after "leaf"), and 2 when it only
     * matches a later one.
     */
    fun formMatch(meaning: String): Int {
        val text = normalize(meaning, strictAccents)
        val found = (listOf(text) + meanings(text, head = false)).filter { it in plainForms }
        return when {
            found.isEmpty() -> 2
            ' ' !in full -> if (EnglishPlurals.isIrregular(full) && found.none { it in singulars(full) }) 1 else 0
            // "To vomit, to be sick" isn't first what someone sick is.
            found.any { it.startsWith("to ") && (!it.startsWith("to be ") || text.startsWith(it)) } -> 0
            else -> 1
        }
    }

    /**
     * Whether [term] is the query with its accents as typed: « pâté » is, and « pâte » isn't. A term
     * with brackets or a slash is the query when one of its forms is (« je vous en prie / je t'en prie »).
     */
    fun isExactly(term: String): Boolean {
        if (isEmpty) return false
        val text = normalize(term, strictAccents = true).replace('-', ' ')
        val typed = setOf(accented.replace('-', ' '), accentedBare.replace('-', ' '))
        return text in typed || meanings(text, head = true).any { it in typed }
    }

    /** Whether [term] is the verb that was typed with its pronoun, or that verb with « se ». An accent left out doesn't count, unless they are strict. */
    fun isReflexiveOf(term: String): Boolean {
        val verb = normalize(reflexive ?: return false, strictAccents)
        return REFLEXIVE.replaceFirst(normalize(term, strictAccents), "") == verb
    }

    /** Whether [term] is the plural of the query, by its spelling: « vacances » for « vacance », or for « une vacance ». */
    fun isSingularOf(term: String, strictAccents: Boolean): Boolean {
        if (isEmpty) return false
        val text = normalize(term, strictAccents)
        return (text.endsWith('s') || text.endsWith('x')) && listOf(accented, accentedBare).any { normalize(it, strictAccents) == text.dropLast(1) }
    }

    private fun rank(fields: List<String>, q: String, leads: List<String>): Int {
        var best = 6
        for ((i, field) in fields.withIndex()) {
            // Most fields hold the query only inside a word, if at all, which ranks 6 whatever else is
            // true, so their meanings aren't worth working out.
            if (best == 0 || !startsAWord(field, q)) continue
            val head = i == 0
            val fieldRank = if (field == q) {
                if (head) 0 else 1
            } else {
                val parts = meanings(field, head, leads)
                when {
                    parts.any { it == q } -> if (head) 0 else 1
                    field.startsWith(q) || parts.any { it.startsWith(q) } -> if (head) 3 else 4
                    else -> 5
                }
            }
            if (fieldRank < best) best = fieldRank
        }
        return best
    }

    /** What all of [texts] hold: the start of the shortest that is in each. */
    private fun shared(texts: List<String>): String {
        var start = texts.minBy { it.length }
        while (texts.any { start !in it }) start = start.dropLast(1)
        return start
    }

    /** Whether [q] is somewhere in [field] at the start of a word. */
    private fun startsAWord(field: String, q: String): Boolean {
        var at = field.indexOf(q)
        while (at >= 0) {
            if (at == 0 || !field[at - 1].isLetterOrDigit()) return true
            at = field.indexOf(q, at + 1)
        }
        return false
    }

    /** What [phraseMeanings] finds: [whole] with the words in the brackets, and [shortened] without them. */
    class PhraseMeanings(val whole: List<String>, val shortened: List<String>) {
        internal companion object {
            val None = PhraseMeanings(emptyList(), emptyList())
        }
    }

    companion object {
        /** The [rank] of a meaning the query is another form of: after what matches as it is typed, and before what only starts with the letters. */
        const val OTHER_FORM = 2

        /** Longer than any sentence the cards have a meaning for. */
        private const val LONGEST_SAYING = 60

        /** No name of a card has as many letters. Someone who pastes a page isn't typing one, and its spellings would take seconds. */
        private const val LONGEST_NAME = 200

        /**
         * [text] as Browse compares it: lower case, curly apostrophes made straight, and without accents
         * unless [strictAccents]. « œ » is « oe » either way, as a keyboard may have no « œ ».
         */
        fun normalize(text: String, strictAccents: Boolean): String =
            if (!strictAccents) {
                AnswerChecker.normalize(text, accents = false)
            } else {
                AnswerChecker.normalize(text, accents = true).replace("œ", "oe").replace("æ", "ae")
            }

        /**
         * What a whole English answer is looked up by, the same for each spelling of it, and with or without "to", an
         * article, a hyphen, or a space inside it: "movie theater" and "a movie-theatre". Empty for one with nothing else.
         */
        fun answerKey(text: String): String =
            EnglishForms.searchKey(normalize(text, strictAccents = false).replace(BRACKETED, " ").trim(' ', '?', '!', '.', '…'))

        /**
         * Whether two words, or one after an apostrophe, are French or half typed, and aren't to be read as one English word:
         * « en d » isn't "end", « d'a » "DA", « se rein » "serein", and "tire d" isn't "tired". [text] is as [normalize] leaves it.
         */
        fun isFrenchApart(text: String): Boolean {
            val words = text.trim().split(' ')
            return when (words.size) {
                1 -> ELIDED_START.containsMatchIn(text.trim())
                2 -> words[0] in FRENCH_FIRST || ELIDED_START.containsMatchIn(words[1]) || words[1].length == 1 && words[1] != "i"
                else -> false
            }
        }

        /** [text] without what a keyboard makes hard to type or a learner forgets: « aujourd'hui » and « aujourd hui » are « aujourdhui ». */
        fun letters(text: String): String = text.filter { it.isLetterOrDigit() }

        private fun inEnglish(text: String): List<String> = EnglishVariant.entries.map { EnglishSpelling.convert(text, it) } + text

        private fun singulars(text: String): List<String> = EnglishPlurals.singulars(text).flatMap(::inEnglish).distinct()

        /**
         * The query as typed, then in each English spelling where that differs, with hyphens for its spaces
         * or spaces for its hyphens, and in the other spelling of a word the 1990 reform changes. With
         * [strictAccents], also with the accents the reform drops or moves, word by word: « boite » is
         * « boîte », « connait » is « connaît ».
         */
        private fun spellings(q: String, strictAccents: Boolean): List<String> {
            if (q.length > LONGEST_NAME) return listOf(q)
            val out = listOf(q) + EnglishVariant.entries.map { EnglishSpelling.convert(q, it) } + q.replace(' ', '-') + q.replace('-', ' ') +
                ReformSpelling.searchSpellings(q) + asTheCardsWrite(q)
            if (!strictAccents) return out.distinct()
            val words = q.split(' ')
            val accented = words.indices.flatMap { i ->
                ReformSpelling.spellings(words[i]).map { (words.take(i) + it + words.drop(i + 1)).joinToString(" ") }
            }
            return (out + accented).distinct()
        }

        /**
         * « Casser les pieds à quelqu'un » and « ne jamais » as the cards write them: « casser les pieds
         * à qqn », « ne… jamais ». None when the query has nothing the cards write another way.
         */
        private fun asTheCardsWrite(q: String): List<String> {
            val short = q.replace(SOMEONE, "qqn").replace(SOMETHING, "qqch")
            // « St-Laurent » and « lac st jean », as on signs.
            val saint = SAINT.replace(q, "saint$1 ")
            return listOf(short, NEGATION.replace(q, "ne… $1"), saint, SAINT.replace(q, "saint$1-")).filter { it != q }
        }

        /**
         * The meanings a field lists, each without its notes in brackets: "(les pâtes) pasta, noodles"
         * gives "pasta" and "noodles", "to run" gives "run" as well, and "to be thirsty" gives "thirsty".
         * The entry's own term, the [head], is French and may hold a comma (« l'addition, s'il vous plaît »):
         * it is only split at a slash and freed of its brackets and of what goes after it, « avoir la flemme
         * (de + infinitif) », « tenir à + infinitif / nom ».
         */
        private fun meanings(field: String, head: Boolean, leads: List<String> = ENGLISH_LEADS): List<String> {
            val bracketed = '(' in field || '[' in field
            val text = if (bracketed) field.replace(BRACKETED, " ") else field
            val out = ArrayList<String>(4)
            if (head) {
                if (!bracketed && '/' !in field && '+' !in field && '…' !in field) return out
                // « tenir à + infinitif / nom » is « tenir à », and « il est temps de + infinitif / que + subjonctif » « il est temps de ».
                val parts = text.substringBefore(" +").split('/').mapNotNull { it.replace(OUTER_DOTS, "").tidy() }
                // « se rendre compte de / que »: one word after a phrase goes with the phrase, and isn't the entry by itself.
                val phrase = parts.any { ' ' in it }
                parts.filterTo(out) { !phrase || ' ' in it }
                return out
            }
            if (!bracketed && ',' !in field && ';' !in field && '/' !in field && ' ' !in field) return out
            for (part in text.split(',', ';', '/')) {
                // "What's your name? (polite)"
                val meaning = part.tidy()?.trimEnd('?', '!', ' ')?.ifEmpty { null } ?: continue
                out += meaning
                out += withoutLeads(meaning, leads)
            }
            return out
        }

        /**
         * What a learner types for the whole of a phrase, whatever it is stored with: « casser la tête » and
         * « me casser la tête » for « se casser la tête », « coup de bol » for « un coup de bol », « poser un lapin »
         * for « poser un lapin (à qqn) », and « rouler qqn dans la farine » with or without its « (qqn) ». Every reflexive
         * pronoun is « se » here. None for a single word, which has its own rules, unless it is reflexive. One with
         * hyphens is also what it is with spaces, « rendez vous ».
         */
        fun names(term: String): Set<String> {
            val out = LinkedHashSet<String>()
            for (reading in readings(normalize(term, strictAccents = true))) {
                for (part in reading.substringBefore(" +").removeSuffix(OF_OR_THAT).split('/')) {
                    val whole = part.replace(OUTER_DOTS, "").tidy() ?: continue
                    val phrase = TAIL.replace(ARTICLE.replaceFirst(whole.replace(SOMEONE, "qqn").replace(SOMETHING, "qqch"), ""), "")
                    val verb = REFLEXIVE.replaceFirst(phrase, "")
                    if (verb != phrase) out += "se $verb"
                    if (' ' in verb || '\'' in verb) out += verb
                    if ('-' in verb) out += verb.replace('-', ' ')
                }
            }
            return out
        }

        /**
         * The meanings with a bracket that [field] lists, as they are typed: "to do (someone) a favour" is "to do
         * someone a favour", or "to do a favour" without what the bracket holds. The others are found in the
         * search text as they are.
         */
        fun phraseMeanings(field: String): PhraseMeanings {
            if ('(' !in field) return PhraseMeanings.None
            val whole = ArrayList<String>(2)
            val shortened = ArrayList<String>(2)
            for (meaning in normalize(field, strictAccents = true).split(BETWEEN_MEANINGS)) {
                if ('(' !in meaning) continue
                val (short, long) = readings(meaning).map { it.tidy()?.takeIf { reading -> ' ' in reading } }
                long?.let(whole::add)
                short?.let(shortened::add)
            }
            return PhraseMeanings(whole, shortened)
        }

        /** [text] without what its brackets hold, then with it. */
        private fun readings(text: String): List<String> =
            if ('(' in text) listOf(text.replace(BRACKETED, " "), text.replace("(", "").replace(")", "")) else listOf(text)

        /** [meaning] without the "to", "a" or "the" it starts with, and without "to be". None if it has none. */
        private fun withoutLeads(meaning: String, leads: List<String> = ENGLISH_LEADS): List<String> =
            leads.filter { meaning.startsWith(it) && meaning.length > it.length }.map { meaning.substring(it.length).trimStart() }

        /** The text without the spaces a bracket left behind, or null if nothing is left. */
        private fun String.tidy(): String? {
            val text = if ("  " in this) replace(SPACES, " ").trim() else trim()
            return text.ifEmpty { null }
        }

        /** « l' école » and « aujourd' hui » as some keyboards type them, with a space after the apostrophe. */
        private fun elided(query: String): String = if ("' " in query && query.length <= LONGEST_NAME) query.replace(SPACE_AFTER_ELISION, "$1'") else query

        private val SPACE_AFTER_ELISION = Regex("(?<!\\p{L})(c|d|j|l|m|n|s|t|qu|jusqu|lorsqu|puisqu|quoiqu|presqu|quelqu|aujourd)' +(?=\\p{L})")
        private val ELIDED_START = Regex("^(?:[cdjlmnst]|qu)'")
        /** Not "a", "me", "on", or "son", which are English too. */
        private val FRENCH_FIRST = setOf(
            "à", "ça", "ca", "ce", "de", "des", "du", "en", "et", "il", "je", "la", "le", "les", "ma", "ne", "ou", "sa", "se", "ta", "te", "tu", "un", "une",
        )
        private val ARTICLE = Regex("^(?:le|la|les|un|une|des) +|^l'")
        /** « De l'eau » is the noun too, but the name of a phrase keeps it: « du coup » is no « coup ». */
        private val TYPED_ARTICLE = Regex("^(?:le|la|les|un|une|des|du|de la) +|^(?:de )?l'")
        private val SUBJECT = Regex("^(?:je|tu|il|elle|on|nous|vous|ils|elles) +")
        /** Not the « si » of « s'il vous plaît ». */
        private val REFLEXIVE = Regex("^(?:se|me|te) +|^[smt]'(?!ils? )")
        /** « Se lever », « m'appeler », « se moquer de ». */
        private val REFLEXIVE_VERB = Regex("^(?:(?:se|me|te) +|[smt]')([\\p{L}-]+(?:er|ir|ïr|re))(?: +(?:de|à|a))?$")
        /** Goes after « se rendre compte », which is the whole of the phrase. */
        private const val OF_OR_THAT = " de / que"
        private val TAIL = Regex("(?: +(?:à|a|de|avec|sur|pour|contre))? +(?:qqn|qqch)$")
        /** A comma or a semicolon outside brackets. */
        private val BETWEEN_MEANINGS = Regex("[,;](?![^(]*\\))")
        private val SPACES = Regex(" +")
        private val OUTER_DOTS = Regex("^[ …?!]+|[ …?!]+$")
        private val SOMEONE = Regex("\\bquelqu'un\\b")
        private val SOMETHING = Regex("\\bquelque chose\\b")

        /** « Saint » and « sainte » cut short, before a name. */
        private val SAINT = Regex("""\bst(e?)(?:\. ?|[ -])(?=\p{L})""")

        /** The two halves of a negation typed side by side, or with three stops. */
        private val NEGATION = Regex("^ne ?(?:\\.{3}|…)? ?(jamais|rien|personne|aucun|aucune|pas encore|que|plus|guere|guère|ni|point)(?=$| )")
        private val NOT_A_LETTER = Regex("[()\\[\\]….,;:!?«»\"“”*/]+")
        private val BRACKETED = Regex("\\([^)]*\\)|\\[[^]]*]")

        /** What an English meaning starts with that a search leaves out: "to" before a verb, "a" or "the" before a noun. */
        private val ENGLISH_LEADS = listOf("to ", "to be ", "a ", "an ", "the ")
        private val ARTICLES = listOf("a ", "an ", "the ")
        private val ENGLISH_ARTICLE = Regex("^(?:a|an|the) +")

        /**
         * Without accents « à » reads "a", so « à sec » would be "sec": a field that isn't the card's
         * first meaning may be French, and is read with these leads only.
         */
        private val LEADS_BUT_A = listOf("to ", "to be ", "an ", "the ")

        /**
         * Where [term] goes in A to Z: lower case, no accents, and brackets and dots ignored, so
         * « (ne…) pas pour autant » sorts under N with the other ne… expressions, not before A.
         */
        fun sortKey(term: String): String =
            AnswerChecker.normalize(term, accents = false).replace(NOT_A_LETTER, " ").trim().replace(SPACES, " ")
    }
}
