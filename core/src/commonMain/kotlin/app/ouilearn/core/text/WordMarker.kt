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

package app.ouilearn.core.text

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Level

/** A deck entry, or a grammar word, that can be found in running text. */
data class MarkWord(
    val id: String,
    val term: String,
    val gloss: String,
    val level: Level,
    val pos: String? = null,
    /** Only used in France or only in Québec: never takes a spelling that an everyday word already has. */
    val regional: Boolean = false,
    /** A small grammar word from `grammar.json` (de, que, pendant): explained when tapped, never a card. */
    val grammar: Boolean = false,
    /** For a grammar word: how it is used, beyond the gloss. */
    val note: String? = null,
    /** The exact form as it appeared in the sentence when tapped (e.g. "va" for "aller"). */
    val surface: String? = null,
)

/** [word] was found at [start] until [end] (exclusive) in the text. */
data class WordMark(val start: Int, val end: Int, val word: MarkWord)

/**
 * One word of a text, as the learner can tap it: [start] until [end] (exclusive) is what they see,
 * [text] the word itself in lower case, and [word] what it means, or null for a word OuiLearn
 * doesn't know, such as a name.
 */
data class TextWord(val start: Int, val end: Int, val text: String, val word: MarkWord?)

/** Deck entries and grammar words resolved from a search or external Look up query. */
data class LookupMatches(
    val entries: List<MarkWord> = emptyList(),
    val grammar: List<MarkWord> = emptyList(),
    val singleWord: Boolean = false,
)

/**
 * Finds deck words and grammar words in French sentences, so the learner can tap any word for its
 * meaning and the app can underline the ones worth noticing.
 *
 * Terms are matched on whole words, case and apostrophe style ignored, longest expression first
 * (« tout à fait » before « tout »). Elided words split off (« l'école » finds « école », and « l' »
 * is the article). With [forms] from Lexique, every inflected form of the word list is known, irregular
 * ones included (« va » is « aller », « yeux » is « œil »), and a form that could belong to several words
 * goes to its most frequent reading (« suis » is « être » before « suivre »). Without them, and for
 * hand-written cards, the regular plural and feminine forms are recognised, and the common forms of
 * regular -er and -ir verbs. A word used in only one region comes after every general word, so
 * « blonde » in a French novel is the colour, not Québec's « ma blonde ». Card notation is understood:
 * « avoir la flemme (de + infinitif) » is found as « avoir la flemme » and « avoir la flemme de », and
 * « je vous en prie / je t'en prie » as either.
 *
 * Some everyday spellings are also a rarer noun (« il est » and the east, « son livre » and a sound,
 * « je ne sais pas » and a step). The noun only counts right after a determiner (« l'est », « le son »,
 * « un pas »); otherwise the verb form or the grammar word wins, because a wrong meaning is worse than none.
 */
class WordMarker(
    words: List<MarkWord>,
    private val forms: WordForms? = null,
    grammar: List<Pair<String, MarkWord>> = emptyList(),
) {
    private val index = HashMap<String, MutableList<MarkWord>>()
    private val grammar = HashMap<String, MarkWord>()
    private val byId = HashMap<String, MarkWord>()
    private val longest: Int

    init {
        words.forEach { byId[it.id] = it }
        val (regional, general) = words.partition { it.regional }
        add(general)
        add(regional)
        for ((spelling, word) in grammar) {
            val k = key(spelling, keepElided = true) ?: continue
            this.grammar.putIfAbsent(k, word)
        }
        longest = (index.keys + this.grammar.keys).maxOfOrNull { it.count { c -> c == ' ' } + 1 } ?: 1
    }

    /** Dictionary forms first, then generated ones, each after what is already there. */
    private fun add(words: List<MarkWord>) {
        val sorted = words.sortedWith(compareBy({ it.level }, { it.term.length }))
        val lemmas = LinkedHashMap<String, MutableList<MarkWord>>()
        for (word in sorted) {
            for (term in dictionaryForms(word.term)) {
                val key = key(term) ?: continue
                val list = lemmas.getOrPut(key) { ArrayList(1) }
                if (word !in list) list += word
            }
        }
        lemmas.forEach { (key, list) -> list.forEach { put(key, it) } }
        val listed = forms?.ids.orEmpty()
        for (word in sorted) {
            // Lexique already lists the real forms of these, irregular ones included.
            if (word.id in listed) continue
            val tokens = tokens(word.term).map { it.text }
            if (tokens.size != 1) continue
            for (form in inflections(tokens[0], word.pos)) {
                if (form !in NEVER_GENERATED) put(form, word)
            }
        }
    }

    private fun put(key: String, word: MarkWord) {
        val list = index.getOrPut(key) { ArrayList(1) }
        if (word !in list) list += word
    }

    /** Accent-folded single-word form index, built once on first search lookup. */
    private val foldedKeys: Map<String, List<String>> by lazy {
        val map = HashMap<String, MutableList<String>>()
        fun addKey(raw: String) {
            if (' ' in raw) return
            val folded = AnswerChecker.normalize(raw, accents = false)
            if (folded.isEmpty() || folded == raw) return
            val list = map.getOrPut(folded) { ArrayList(1) }
            if (raw !in list) list += raw
        }
        forms?.forms?.keys?.forEach(::addKey)
        index.keys.forEach(::addKey)
        this.grammar.keys.forEach(::addKey)
        map
    }

    /**
     * Sorted (accent-folded, raw) single-word form keys for O(log N) prefix search on stem-changing
     * and irregular verbs (e.g. "aboi" -> "aboie" -> "aboyer", "voudr" -> "voudrai" -> "vouloir").
     */
    private val sortedFormKeys: List<Pair<String, String>> by lazy {
        val seen = HashSet<String>()
        val pairs = ArrayList<Pair<String, String>>()
        fun addKey(raw: String) {
            if (' ' in raw || raw.length < 3) return
            if (!seen.add(raw)) return
            val folded = AnswerChecker.normalize(raw, accents = false)
            if (folded.length >= 3) pairs += folded to raw
        }
        forms?.forms?.keys?.forEach(::addKey)
        index.keys.forEach(::addKey)
        pairs.sortWith(compareBy<Pair<String, String>>({ it.first }, { it.second.length }))
        pairs
    }

    /** Every distinct grammar word known to the marker (e.g. « à », « de », « le », « ne... que »). */
    fun allGrammarWords(): List<MarkWord> =
        grammar.values.distinctBy { it.id }

    /** Deck words found in [text] for which [keep] is true, in order, without overlaps. Grammar words are left out. */
    fun marks(text: String, keep: (MarkWord) -> Boolean = { true }): List<WordMark> =
        find(text).mapNotNull { w ->
            w.word?.takeIf { !it.grammar && keep(it) }?.let { WordMark(w.start, w.end, it) }
        }

    /**
     * Resolves a search or external Look up query (a conjugated verb like « a », « suis », « faisait »,
     * a stem prefix like « aboi » -> « aboyer », an inflected noun/adjective like « yeux » or « belles »,
     * an elided or multi-word phrase like « j'ai », « il a », « elle est allée », « j'ai beau », or a
     * grammar word like « du » or « dont ») to matching deck entries and grammar words in frequency order.
     */
    fun lookup(query: String): LookupMatches {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return LookupMatches()
        val entries = LinkedHashMap<String, MarkWord>()
        val grammarHits = LinkedHashMap<String, MarkWord>()

        fun addCandidate(word: MarkWord, surface: String) {
            val withSurface = if (word.surface != null) word else word.copy(surface = surface)
            if (word.grammar) grammarHits.putIfAbsent(word.id, withSurface)
            else entries.putIfAbsent(word.id, withSurface)
        }

        if (tokens.size == 1) {
            val raw = tokens[0].text
            candidates(raw).forEach { addCandidate(it, raw) }
            val folded = AnswerChecker.normalize(raw, accents = false)
            if (folded == raw || (entries.isEmpty() && grammarHits.isEmpty())) {
                if (folded != raw) {
                    candidates(folded).forEach { addCandidate(it, raw) }
                }
                foldedKeys[folded]?.forEach { accented ->
                    candidates(accented).forEach { addCandidate(it, raw) }
                }
            }
            if (folded.length >= 3) {
                prefixFormMatches(folded).forEach { (surface, word) ->
                    addCandidate(word, surface)
                }
            }
            if ('-' in raw && entries.isEmpty()) {
                for (part in raw.split('-')) {
                    if (part.isNotEmpty() && part != "t") {
                        val partHits = candidates(part)
                        if (partHits.isNotEmpty()) {
                            partHits.forEach { addCandidate(it, part) }
                        } else {
                            val foldedPart = AnswerChecker.normalize(part, accents = false)
                            val foldedHits = foldedKeys[foldedPart].orEmpty().flatMap { candidates(it) }
                            foldedHits.sortedBy { !it.isVerb() }.forEach { addCandidate(it, part) }
                        }
                    }
                }
            }
            return LookupMatches(entries.values.toList(), grammarHits.values.toList(), singleWord = true)
        }

        // Multi-word query: resolve expressions, elisions (« j'ai ») and conjugated phrases via find().
        val found = find(query)
        val exactGrammar = grammar[tokens.joinToString(" ") { it.text }]
        if (exactGrammar != null) addCandidate(exactGrammar, query.trim())
        for (tw in found) {
            val w = tw.word
            if (w != null) {
                addCandidate(w, tw.text)
            } else {
                val folded = AnswerChecker.normalize(tw.text, accents = false)
                foldedKeys[folded]?.forEach { accented ->
                    candidates(accented).firstOrNull { !it.grammar }?.let { addCandidate(it, tw.text) }
                }
            }
        }
        return LookupMatches(entries.values.toList(), grammarHits.values.toList())
    }

    /**
     * Finds deck entries whose conjugated or inflected form starts with [prefix] (accent-folded),
     * so partial stem-changing queries like « aboi » find « aboyer » (matching « aboie »).
     */
    private fun prefixFormMatches(prefix: String): List<Pair<String, MarkWord>> {
        val keys = sortedFormKeys
        var lo = 0
        var hi = keys.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (keys[mid].first < prefix) lo = mid + 1 else hi = mid
        }
        val out = ArrayList<Pair<String, MarkWord>>()
        val seenIds = HashSet<String>()
        var i = lo
        var scanned = 0
        while (i < keys.size && scanned < 600 && out.size < 40 && keys[i].first.startsWith(prefix)) {
            val (folded, raw) = keys[i]
            if (folded != prefix) {
                for (w in candidates(raw)) {
                    if (!w.grammar && seenIds.add(w.id)) {
                        out += raw to w
                    }
                }
                scanned++
            }
            i++
        }
        return out
    }

    /**
     * Every word in [text], in order, with what it means where OuiLearn knows: a deck entry, an
     * expression, a grammar word, or nothing (a name, a rare word). An elided word takes its
     * apostrophe (« l' », « qu' »), and a hyphenated word OuiLearn doesn't know as a whole is split
     * into the words it is made of (« pouvez-vous », « dit-elle »).
     */
    fun tappable(text: String): List<TextWord> = find(text).map { w ->
        val end = if (w.end < text.length && text[w.end] in APOSTROPHES && w.text.substringAfterLast(' ') in ELIDED) w.end + 1 else w.end
        if (end == w.end) w else w.copy(end = end)
    }

    private fun find(text: String): List<TextWord> {
        val tokens = tokens(text)
        val out = ArrayList<TextWord>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val expression = expressionAt(text, tokens, i)
            if (expression != null) {
                val (n, word) = expression
                if (word.id in SPLIT_NEGATIONS && n >= 3) {
                    // « n'allait que »: n' and que are the negation, and the verb between them keeps
                    // its own meaning, so each can be tapped on its own.
                    out += TextWord(tokens[i].start, tokens[i].end, tokens[i].text, word)
                    for (j in i + 1 until i + n - 1) {
                        val t = tokens[j]
                        val part = t.text == "plus" && j == i + n - 2 && word.id == GrammarWords.PREFIX + "ne... plus que"
                        out += TextWord(t.start, t.end, t.text, if (part) word else single(t.text, determinerBefore(text, tokens, j)))
                    }
                    val last = tokens[i + n - 1]
                    out += TextWord(last.start, last.end, last.text, word)
                } else {
                    out += TextWord(tokens[i].start, tokens[i + n - 1].end, tokens.subList(i, i + n).joinToString(" ") { it.text }, word)
                }
                i += n
                continue
            }
            val token = tokens[i]
            val word = single(token.text, determinerBefore(text, tokens, i))
            if (word != null || '-' !in token.text) {
                out += TextWord(token.start, token.end, token.text, word)
            } else {
                val reflImp = reflexiveImperative(token.text)
                if (reflImp != null) {
                    out += TextWord(token.start, token.end, token.text, reflImp)
                } else {
                    // « pouvez-vous », « dit-elle », « va-t-on »: the parts, without the « t » added for sound.
                    var at = token.start
                    for (part in token.text.split('-')) {
                        if (part.isNotEmpty() && part != "t") out += TextWord(at, at + part.length, part, single(part, determiner = false))
                        at += part.length + 1
                    }
                }
            }
            i++
        }
        return out
    }

    /** Matches affirmative reflexive imperatives (« souviens-toi » -> « se souvenir », « lève-toi » -> « se lever »). */
    private fun reflexiveImperative(hyphenated: String): MarkWord? {
        val parts = hyphenated.split('-')
        if (parts.size != 2 || parts[1] !in REFLEXIVE_IMPERATIVE_PRONOUNS) return null
        val verbPart = parts[0]
        if (verbPart.isEmpty()) return null
        val cands = candidates(verbPart)
        cands.firstOrNull { it.isVerb() && REFLEXIVE.containsMatchIn(it.term) }?.let { return it }
        for (lemma in verbLemmas(verbPart, includeSelf = true)) {
            lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
            lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
        }
        return null
    }

    /** The longest expression of two words or more starting at token [i]: a deck one, or else a grammar one. */
    private fun expressionAt(text: String, tokens: List<Token>, i: Int): Pair<Int, MarkWord>? {
        val max = minOf(longest, tokens.size - i)
        for (n in max downTo 2) {
            if (!joinable(text, tokens, i, n)) continue
            val slice = tokens.subList(i, i + n)
            val key = slice.joinToString(" ") { it.text }
            // « au plus jeune » is the superlative, not « au plus » (at most).
            if (key == "au plus" && tokens.getOrNull(i + n)?.let { next -> next.text !in grammar && candidates(next.text).any { it.pos in COMPARABLE } } == true) continue
            lookupExpression(key)?.let { return n to it }
            // Elided trailing particle on multi-word conjunctions/prepositions:
            // « parce qu'il » -> « parce que », « afin d'aller » -> « afin de », « est-ce qu'on » -> « est-ce que ».
            if (slice.last().text in ELIDED_FINAL) {
                lookupExpression("${key}e")?.let { return n to it }
            }
            // Match conjugated verbal expressions as one unit: « j'ai beau » -> « avoir beau »,
            // « j'en ai marre » -> « en avoir marre », « je me rends compte » -> « se rendre compte »,
            // « chacun se mit à » -> « se mettre à », « il a eu beau » -> « avoir beau »,
            // « il vient de » -> « venir de », « n'est qu' » -> « ne... que », « n'a point » -> « ne... point ».
            conjugatedExpression(slice)?.let { return n to it }
        }
        return null
    }

    private fun lookupExpression(key: String): MarkWord? =
        index[key]?.let { list -> list.firstOrNull { !it.regional } ?: list.first() } ?: grammar[key]

    private fun conjugatedExpression(slice: List<Token>): MarkWord? {
        val first = slice[0].text
        // Impersonal negations stored in the present, « il n'y a que » and « ce n'est que », in another
        // tense: « il n'y avait que », « ce n'était qu' ». The verb is put back in the present to look them up.
        if ((first == "il" || first == "ce" || first == "c") && slice.size >= 4 && (slice[1].text == "n" || slice[1].text == "ne")) {
            val verbAt = 2 + slice.drop(2).takeWhile { it.text in NEG_CLITICS }.size
            if (verbAt < slice.size - 1) {
                for (lemma in verbLemmas(slice[verbAt].text)) {
                    val present = IMPERSONAL_PRESENT[lemma] ?: continue
                    if (present == slice[verbAt].text) continue
                    val key = slice.mapIndexed { i, t -> if (i == verbAt) present else t.text }.joinToString(" ")
                    lookupExpression(key)?.let { return it }
                    if (slice.last().text in ELIDED_FINAL) lookupExpression("${key}e")?.let { return it }
                }
            }
        }
        // Discontinuous idiomatic negations where the second word's standalone meaning misleads:
        // « ne ... que » (only), « ne ... plus » (no longer), « ne ... guère » (hardly), « ne ... point » (not at all).
        if (first == "ne" || first == "n") {
            // A negation that is its own expression stays one unit: « tu n'as qu'à » is « n'avoir qu'à »
            // and « il ne fait que » is « ne faire que », not ne… que around a verb.
            val clitics = slice.drop(1).takeWhile { it.text in NEG_CLITICS }.joinToString("") { it.text + " " }
            val verbAt = 1 + slice.drop(1).takeWhile { it.text in NEG_CLITICS }.size
            if (verbAt < slice.size - 1) {
                val rest = slice.drop(verbAt + 1).joinToString(" ") { it.text }
                for (lemma in verbLemmas(slice[verbAt].text, includeSelf = true)) {
                    for (ne in listOf("ne", "n")) {
                        lookupExpression("$ne $clitics$lemma $rest")?.let { return it }
                        if (slice.last().text in ELIDED_FINAL) lookupExpression("$ne $clitics$lemma ${rest}e")?.let { return it }
                    }
                }
            }
            val last = slice.last().text
            // « elle ne mange plus que des légumes »: plus and que together are « now only ».
            val plusQue = (last == "que" || last == "qu") && slice.size >= 4 && slice[slice.size - 2].text == "plus"
            val negKey = when {
                plusQue -> "ne plus que"
                last == "que" || last == "qu" -> "ne que"
                last == "plus" -> "ne plus"
                last == "guère" -> "ne guère"
                last == "point" -> "ne point"
                else -> null
            }
            if (negKey != null) {
                val mid = slice.subList(1, slice.size - if (plusQue) 2 else 1).dropWhile { it.text in NEG_CLITICS }
                val matches = (mid.size == 1 && verbLemmas(mid[0].text, includeSelf = true).isNotEmpty()) ||
                    (mid.size == 2 && mid[0].text in COMPOUND_AUX && verbLemmas(mid[1].text, includeSelf = true).isNotEmpty())
                if (matches) {
                    lookupExpression(negKey)?.let { return it }
                }
            }
        }
        // Periphrastic « venir de / d' » (« vient de », « venait d' ») and « être en train de / d' ».
        if (slice.size == 2 && (slice[1].text == "de" || slice[1].text == "d")) {
            if ("venir" in verbLemmas(first)) {
                lookupExpression("venir de")?.let { return it }
            }
        }
        if (slice.size == 4 && slice[1].text == "en" && slice[2].text == "train" && (slice[3].text == "de" || slice[3].text == "d")) {
            if ("être" in verbLemmas(first)) {
                lookupExpression("être en train de")?.let { return it }
            }
        }
        // Simple-tense verbal expressions (« j'ai beau », « il fait semblant », « elle a envie de »).
        if (slice.size >= 3 || slice[1].text !in BARE_PREPOSITIONS) {
            val rest = slice.drop(1).joinToString(" ") { it.text }
            val restElided = if (slice.last().text in ELIDED_FINAL) "${rest}e" else null
            for (lemma in verbLemmas(first)) {
                lookupExpression("$lemma $rest")?.let { return it }
                if (restElided != null) lookupExpression("$lemma $restElided")?.let { return it }
            }
        }
        // Compound-tense non-reflexive verbal expressions (« il a eu beau », « elle a fait semblant », « il a pris soin de »).
        if (slice.size >= 3 && first in COMPOUND_AUX) {
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (slice.last().text in ELIDED_FINAL) "${tail}e" else null
            if (slice.size >= 4 || slice[2].text !in BARE_PREPOSITIONS) {
                for (lemma in verbLemmas(slice[1].text, includeSelf = true)) {
                    lookupExpression("$lemma $tail")?.let { return it }
                    if (tailElided != null) lookupExpression("$lemma $tailElided")?.let { return it }
                }
            }
        }
        if (first == "en") {
            val second = slice[1].text
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
            for (lemma in verbLemmas(second)) {
                val key = if (tail.isEmpty()) "en $lemma" else "en $lemma $tail"
                lookupExpression(key)?.let { return it }
                if (tailElided != null) lookupExpression("en $lemma $tailElided")?.let { return it }
            }
        }
        if (first in REFLEXIVE_PRONOUNS) {
            // Compound-tense reflexive + clitic « en » / « y » (« il s'en est allé », « je m'en suis rendu compte »).
            if (slice.size >= 4 && first in STRICT_REFLEXIVE && (slice[1].text == "en" || slice[1].text == "y") && slice[2].text in ETRE_AUX) {
                val pronoun = slice[1].text
                val tail = slice.drop(4).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in verbLemmas(slice[3].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    lookupExpression(key)?.let { return it }
                    if (tailElided != null) lookupExpression("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 3 && first in STRICT_REFLEXIVE && (slice[1].text == "en" || slice[1].text == "y")) {
                val pronoun = slice[1].text
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in verbLemmas(slice[2].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    lookupExpression(key)?.let { return it }
                    if (tailElided != null) lookupExpression("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 4 && slice[1].text in ETRE_AUX) {
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in verbLemmas(slice[2].text, includeSelf = true)) {
                    lookupExpression("se $lemma $tail")?.let { return it }
                    lookupExpression("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        lookupExpression("se $lemma $tailElided")?.let { return it }
                        lookupExpression("s $lemma $tailElided")?.let { return it }
                    }
                }
            }
            if (slice.size == 3 && slice[1].text in ETRE_AUX) {
                for (lemma in verbLemmas(slice[2].text, includeSelf = true)) {
                    lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
                    lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
                }
            }
            if (slice.size == 2) {
                for (lemma in verbLemmas(slice[1].text, includeSelf = true)) {
                    lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
                    lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
                }
            }
            if (slice.size >= 3) {
                val second = slice[1].text
                val tail = slice.drop(2).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in verbLemmas(second, includeSelf = true)) {
                    lookupExpression("se $lemma $tail")?.let { return it }
                    lookupExpression("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        lookupExpression("se $lemma $tailElided")?.let { return it }
                        lookupExpression("s $lemma $tailElided")?.let { return it }
                    }
                }
            }
        }
        // Compound tenses of ordinary verbs: « a envoyé » -> « envoyer », « suis allé » -> « aller ».
        if (slice.size == 2) {
            if (first in AVOIR_AUX) {
                pastParticipleVerb(slice[1].text, etreOnly = false)?.let { return it }
            } else if (first in ETRE_AUX) {
                pastParticipleVerb(slice[1].text, etreOnly = true)?.let { return it }
            }
        }
        return null
    }

    /**
     * Resolves [token] to a verb if [token] is its past participle (including -e/-s/-es agreement),
     * verified via [FrenchConjugator] so nouns like « peur » or « faim » after « avoir » never merge.
     */
    private fun pastParticipleVerb(token: String, etreOnly: Boolean): MarkWord? {
        val cands = candidates(token)
        val first = cands.firstOrNull() ?: return null
        if (first.grammar) return null
        // Skip unambiguous noun/adjective-first words after être (« est content », « est grand »).
        if (etreOnly && !first.isVerb()) return null
        for (w in cands) {
            if (!w.isVerb()) continue
            val lemma = REFLEXIVE.replace(w.term.lowercase(), "").trim()
            if (lemma.isEmpty() || ' ' in lemma) continue
            if (etreOnly && lemma !in ETRE_MOTION_VERBS) continue
            val conj = FrenchConjugator.conjugate(lemma, "verbe") ?: continue
            val pp = conj.pastParticiple
            // An agreed participle must be read as the verb first: « j'ai plus de temps » is not « plaire ».
            if (token != pp && !first.isVerb()) continue
            if (matchesParticiple(token, pp)) return w
        }
        return null
    }

    private fun matchesParticiple(token: String, pp: String): Boolean {
        if (token == pp) return true
        if (token == "${pp}e" || token == "${pp}es") return true
        if (!pp.endsWith("s") && !pp.endsWith("x") && token == "${pp}s") return true
        return false
    }

    private fun verbLemmas(token: String, includeSelf: Boolean = false): List<String> =
        candidates(token)
            .filter { it.isVerb() }
            .map { REFLEXIVE.replace(it.term.lowercase(), "").trim() }
            .filter { it.isNotEmpty() && (includeSelf || it != token) && ' ' !in it }
            .distinct()

    /** What one word means, most likely first: see the class notes on nouns and determiners. */
    private fun single(text: String, determiner: Boolean): MarkWord? {
        val candidates = candidates(text)
        if (candidates.isEmpty()) return null
        val needsDeterminer = text in NEEDS_DETERMINER
        if (needsDeterminer && determiner) candidates.firstOrNull { it.isNounLike() }?.let { return it }
        return candidates.firstOrNull { c ->
            when {
                c.grammar -> true
                text in NEVER_ALONE -> c.isVerb()
                needsDeterminer -> !c.isNounLike()
                else -> true
            }
        }
    }

    private fun candidates(text: String): List<MarkWord> {
        val list = ArrayList<MarkWord>(4)
        forms?.forms?.get(text)?.forEach { id ->
            val word = if (id == WordForms.GRAMMAR) grammar[text] else byId[id]
            if (word != null && word !in list) list += word
        }
        index[text]?.forEach { if (it !in list) list += it }
        grammar[text]?.let { if (it !in list) list += it }
        // A word used in only one region never comes before a general one (sortedBy keeps the order otherwise).
        return if (list.any { it.regional }) list.sortedBy { it.regional } else list
    }

    /** Whether token [i] follows a determiner (« le son », « cet été »), not an object pronoun (« je la porte »). */
    private fun determinerBefore(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i == 0 || tokens[i - 1].text !in DETERMINERS || !joinable(text, tokens, i - 1, 2)) return false
        if (tokens[i - 1].text in OBJECT_OR_ARTICLE && i >= 2 && tokens[i - 2].text in BEFORE_OBJECT && joinable(text, tokens, i - 2, 2)) {
            return false
        }
        return true
    }

    internal data class Token(val text: String, val start: Int, val end: Int)

    companion object {
        private val WORD = Regex("""\p{L}+(?:-\p{L}+)*""")
        private const val APOSTROPHES = "'’"
        // A whole word followed by a space, or an elided one: « le chat », « l'eau », never the « la » of « lame ».
        private val ARTICLE = Regex("""^(?:(?:le|la|les|un|une|des)\s+|l['’]\s*)""", RegexOption.IGNORE_CASE)
        private val REFLEXIVE = Regex("""^(?:se\s+|s['’]\s*)""", RegexOption.IGNORE_CASE)

        /**
         * Everyday words that a generated form would otherwise claim: « mais » is not the plural of
         * « mai », « entre » is not « entrer », « sommes » here is « nous sommes ».
         */
        private val NEVER_GENERATED = setOf(
            "mais", "pars", "part", "sommes", "entre", "paris", "saurais", "saurait", "sauraient", "sauras",
            "fais", "faits", "dis", "dit", "dites", "lis", "lit", "vis", "vit", "sens", "sent", "sors", "sort",
            "est", "es", "été", "avions", "porte", "portes", "ferme", "marche", "place", "pense", "livre",
            "bois", "boit", "mouche", "tente", "sois", "soit", "voie", "voies", "vers", "fils", "peux",
            "pas", "plus", "tous", "toutes", "sous", "cours", "courses", "vacances", "mesure", "suis", "suit",
        )
        /**
         * Everyday words that are spelled like a rarer noun in the decks: « il est » is not the east,
         * « son livre » is not a sound, « j'ai été » is not the summer, « je ne sais pas » is not a step.
         * They only count as the noun right after a determiner (« l'est », « le son », « cet été »,
         * « un pas »); otherwise the verb form or the grammar word is taken, or nothing.
         */
        private val NEEDS_DETERMINER = setOf(
            "est", "son", "car", "or", "as", "a", "rien", "dit", "vis", "dû", "été", "fait", "sort", "lit",
            "sens", "vers", "porte", "bois", "livre", "pris", "mis", "suit", "tient", "vient", "sent", "pense",
            "moi", "par", "bonne", "ton", "part", "avec", "pas", "personne", "tout", "avant", "pendant", "si",
            "mon", "sa", "ma", "ta", "mes", "tes", "ses", "entre", "sur", "sous", "devant", "derrière",
        )
        /** Words never taken from the decks on their own: « a » is « il a », never the letter. Grammar words still count. */
        private val NEVER_ALONE = setOf("a", "y", "en", "ou", "où", "à", "de", "du", "des", "le", "la", "les", "un", "une")
        /**
         * Words that put a noun after them. « de » is left out: before « son » or « rien » it is the
         * preposition (« de son livre », « de rien »), and it rarely comes before these nouns otherwise.
         */
        private val DETERMINERS = setOf(
            "le", "la", "l", "les", "un", "une", "des", "du", "ce", "cet", "cette", "ces",
            "mon", "ton", "son", "ma", "ta", "sa", "mes", "tes", "ses", "notre", "votre", "leur", "nos", "vos", "leurs",
            "au", "aux", "quel", "quelle", "quels", "quelles", "chaque",
        )
        /** Determiners that are also object pronouns, and what comes before them when they are pronouns. */
        private val OBJECT_OR_ARTICLE = setOf("le", "la", "l", "les", "leur")
        private val BEFORE_OBJECT = setOf(
            "je", "j", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ne", "n", "me", "m", "te", "t", "se", "s",
        )
        /** Words that drop their last vowel before another vowel, and take the apostrophe with them. */
        private val ELIDED = setOf("l", "d", "j", "m", "t", "s", "n", "c", "ç", "qu", "jusqu", "lorsqu", "puisqu", "quoiqu", "presqu")
        private val ELIDED_FINAL = setOf("qu", "d", "l", "s")
        private val SPLIT_NEGATIONS = setOf(
            GrammarWords.PREFIX + "ne... que",
            GrammarWords.PREFIX + "ne... plus",
            GrammarWords.PREFIX + "ne... guère",
            GrammarWords.PREFIX + "ne... point",
            GrammarWords.PREFIX + "ne... plus que",
        )
        private val COMPARABLE = setOf("adjectif", "adverbe")
        private val IMPERSONAL_PRESENT = mapOf("avoir" to "a", "être" to "est")
        private val NEG_CLITICS = setOf("y", "en", "le", "la", "les", "l", "me", "m", "te", "t", "se", "s", "lui", "leur", "nous", "vous")
        private val REFLEXIVE_IMPERATIVE_PRONOUNS = setOf("toi", "nous", "vous")
        private val ETRE_MOTION_VERBS = setOf(
            "aller", "arriver", "descendre", "devenir", "entrer", "monter", "mourir", "naître",
            "partir", "passer", "rentrer", "rester", "retourner", "revenir", "sortir", "tomber",
            "venir", "apparaître", "parvenir", "intervenir", "repartir", "redevenir", "ressortir",
            "retomber", "décéder", "redescendre", "remonter", "survenir", "advenir",
        )
        private val STRICT_REFLEXIVE = setOf("me", "m", "te", "t", "se", "s")
        private val REFLEXIVE_PRONOUNS = STRICT_REFLEXIVE + setOf("nous", "vous")
        private val ETRE_AUX = setOf(
            "suis", "es", "est", "sommes", "êtes", "sont",
            "étais", "était", "étions", "étiez", "étaient",
            "fus", "fut", "fûmes", "fûtes", "furent",
            "serai", "seras", "sera", "serons", "serez", "seront",
            "serais", "serait", "serions", "seriez", "seraient",
            "sois", "soit", "soyons", "soyez", "soient",
        )
        private val AVOIR_AUX = setOf(
            "ai", "as", "a", "avons", "avez", "ont",
            "avais", "avait", "avions", "aviez", "avaient",
            "eus", "eut", "eûmes", "eûtes", "eurent",
            "aurai", "auras", "aura", "aurons", "aurez", "auront",
            "aurais", "aurait", "aurions", "auriez", "auraient",
            "aie", "aies", "ait", "ayons", "ayez", "aient",
        )
        private val COMPOUND_AUX = ETRE_AUX + AVOIR_AUX
        private val BARE_PREPOSITIONS = setOf("à", "de", "d", "en", "par", "pour", "sur")
        private val SKIP = ELIDED

        internal fun tokens(text: String): List<Token> =
            WORD.findAll(text).map { Token(it.value.lowercase(), it.range.first, it.range.last + 1) }.toList()

        private fun key(term: String, keepElided: Boolean = false): String? {
            val words = tokens(term).map { it.text }
            if (words.isEmpty() || (!keepElided && words.size == 1 && words[0] in SKIP)) return null
            return words.joinToString(" ")
        }

        private fun MarkWord.isVerb(): Boolean = pos.orEmpty().lowercase().startsWith("verb")

        /** A noun, or a hand-written card of unknown kind: what a determiner can come before. */
        private fun MarkWord.isNounLike(): Boolean {
            if (grammar) return false
            val p = pos?.lowercase() ?: return true
            return p.startsWith("nom") || p.startsWith("noun")
        }

        /** The term as written, and without a leading article or reflexive pronoun. */
        private fun dictionaryForms(term: String): List<String> {
            // « enchanté(e) » is « enchanté » or « enchantée ».
            if ("(e)" in term) return dictionaryForms(term.replace("(e)", "")) + dictionaryForms(term.replace("(e)", "e"))
            val plain = term.trim()
            if (NOTATION.containsMatchIn(plain)) return notationForms(plain)
            val forms = mutableListOf(plain)
            ARTICLE.replace(plain, "").takeIf { it != plain && it.isNotBlank() }?.let { forms += it }
            REFLEXIVE.replace(plain, "").takeIf { it != plain && it.isNotBlank() }?.let { forms += it }
            return forms
        }

        private val NOTATION = Regex("""[()+/…]|\bqqn\b|\bqqch\b""")
        private val BRACKET = Regex("""\(([^)]*)\)""")
        private val PLACEHOLDER = Regex("""\b(?:qqn|qqch|infinitif|subjonctif|conditionnel|indicatif|nom|adjectif)\b""")

        /**
         * What a card written in dictionary notation looks like in a sentence: alternatives split on
         * « / », a grammar note after « + » dropped, optional words in brackets taken or left, « (e) »
         * dropped. Only forms of two words or more count, so « tu / vous » or « faillir + infinitif »
         * never claim « tu » or « faillir » from the word cards.
         */
        private fun notationForms(term: String): List<String> {
            val out = LinkedHashSet<String>()
            for (alt in term.split(" / ")) {
                var t = alt.substringBefore(" +").trim()
                if (t.contains("(") && !t.contains(")")) t = t.substringBefore("(")
                val candidates = listOf(
                    BRACKET.replace(t, " "),
                    BRACKET.replace(t) { m -> if (m.groupValues[1].contains(Regex("[+,…]"))) " " else m.groupValues[1] },
                ).map { it.substringBefore("…") }
                for (c in candidates) {
                    if (PLACEHOLDER.containsMatchIn(c)) continue
                    val words = tokens(c).map { it.text }
                    if (words.size >= 2) out += words.joinToString(" ")
                }
            }
            return out.toList()
        }

        /** Tokens [i] to [i]+[n] form one expression only if nothing but spaces or apostrophes separate them. */
        private fun joinable(text: String, tokens: List<Token>, i: Int, n: Int): Boolean {
            for (k in i until i + n - 1) {
                val gap = text.substring(tokens[k].end, tokens[k + 1].start)
                if (gap.any { !it.isWhitespace() && it != '\'' && it != '’' && it != ' ' && it != ' ' }) return false
            }
            return true
        }

        /**
         * Regular forms of [word], by part of speech: plurals for nouns, plurals and feminines for
         * adjectives, and the common tenses of regular -er and -ir verbs. A word whose part of speech
         * isn't known (most hand-written cards) only gets its plural.
         */
        internal fun inflections(word: String, pos: String? = null): List<String> {
            if (word.length < 3 || ' ' in word) return emptyList()
            val kind = pos.orEmpty().lowercase()
            val verb = kind.startsWith("verb")
            val adjective = kind.startsWith("adj")
            val noun = kind.startsWith("nom") || kind.startsWith("noun")
            val forms = mutableListOf<String>()
            if (!verb && !word.endsWith("s") && !word.endsWith("x") && !word.endsWith("z")) {
                forms += word + "s"
                if (word.endsWith("eau") || word.endsWith("eu") || (word.endsWith("au") && noun)) forms += word + "x"
                if (word.endsWith("al") && (noun || adjective)) forms += word.dropLast(2) + "aux"
            }
            if (adjective) {
                when {
                    word.endsWith("eux") -> forms += listOf(word.dropLast(1) + "se", word.dropLast(1) + "ses")
                    word.endsWith("if") -> forms += listOf(word.dropLast(1) + "ve", word.dropLast(1) + "ves")
                    word.endsWith("el") -> forms += listOf(word + "le", word + "les")
                    word.endsWith("en") || word.endsWith("on") -> forms += listOf(word + "ne", word + "nes")
                    word.endsWith("er") -> forms += listOf(word.dropLast(2) + "ère", word.dropLast(2) + "ères")
                    word.endsWith("e") -> Unit
                    else -> forms += listOf(word + "e", word + "es")
                }
            }
            if (!verb) return forms
            if (word.endsWith("er") && word.length > 4) {
                val stem = word.dropLast(2)
                forms += listOf("e", "es", "ent", "ons", "ez", "é", "ée", "és", "ées", "ais", "ait", "aient", "ions", "iez", "ant",
                    "erai", "eras", "era", "erons", "erez", "eront", "erais", "erait", "eraient").map { stem + it }
                if (stem.endsWith("g")) forms += listOf("eons", "eais", "eait", "eaient", "eant").map { stem + it }
                if (stem.endsWith("c")) forms += listOf("çons", "çais", "çait", "çaient", "çant").map { stem.dropLast(1) + it }
            }
            if (word.endsWith("ir") && word.length > 4) {
                val stem = word.dropLast(2)
                forms += listOf("is", "it", "i", "ie", "ies", "issons", "issez", "issent", "issais", "issait", "issaient", "issions", "issiez", "issant",
                    "irai", "iras", "ira", "irons", "irez", "iront", "irais", "irait", "iraient").map { stem + it }
            }
            return forms
        }
    }
}
