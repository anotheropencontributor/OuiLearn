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
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PartOfSpeech
import kotlin.concurrent.Volatile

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
    /**
     * Ids found only because a longer form starts with the query (« put » finds « putain »), which
     * happens only when the query is no word by itself. Browse lists these as suggestions, but never
     * for an unlisted word: a few letters aren't a search for it.
     */
    val partial: Set<String> = emptySet(),
) {
    /** The entries the query is a whole word or form of, without the [partial] ones. */
    val whole: List<MarkWord> get() = entries.filter { it.id !in partial }
}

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
    exceptions: List<TapException> = TAP_EXCEPTIONS,
) {
    private val index = HashMap<String, MutableList<MarkWord>>()
    private val grammar = HashMap<String, MarkWord>()
    private val byId = HashMap<String, MarkWord>()
    private val exceptions: Map<String, List<TapException>> = exceptions.groupBy { it.word }
    private val longest: Int
    private val expressionEnds: Set<String>
    private val conjugated = HashMap<String, List<MarkWord>>()

    init {
        words.forEach { byId[it.id] = it }
        val (regional, general) = words.partition { it.regional }
        add(general)
        add(regional)
        for ((spelling, word) in grammar) {
            val k = key(spelling, keepElided = true) ?: continue
            if (k !in this.grammar) this.grammar[k] = word
        }
        conjugate(general.sortedWith(BY_LEVEL) + regional.sortedWith(BY_LEVEL))
        longest = (index.keys + this.grammar.keys).maxOfOrNull { it.count { c -> c == ' ' } + 1 } ?: 1
        expressionEnds = HashSet<String>().apply {
            for (key in index.keys) if (' ' in key) add(key.substringAfterLast(' '))
            for (key in this@WordMarker.grammar.keys) if (' ' in key) add(key.substringAfterLast(' '))
        }
    }

    /** Dictionary forms first, then generated ones, each after what is already there. */
    private fun add(words: List<MarkWord>) {
        val sorted = words.sortedWith(BY_LEVEL)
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

    /**
     * The forms of every verb card that Lexique doesn't list at all, as the conjugator makes them:
     * Lexique only has the forms its films use, and a novel says « ils s'égarèrent » or « qu'il confiât ».
     */
    private fun conjugate(verbs: List<MarkWord>) {
        val listed = forms?.forms.orEmpty()
        for (verb in verbs) {
            if (!verb.isVerb()) continue
            // « ils s'entre-tuèrent », as it was written before the 1990 reform joined « entretuer ».
            val base = REFLEXIVE.replace(verb.term, "").trim().lowercase()
            val prefix = ReformSpelling.other(base)?.takeIf { '-' in it && it.replace("-", "") == base }?.substringBefore('-')
            for (made in FrenchConjugator.wordForms(verb.term)) {
                val hyphenated = if (prefix != null && made.startsWith(prefix)) "$prefix-${made.substring(prefix.length)}" else null
                for (form in listOfNotNull(made, hyphenated)) {
                    if (form in listed || form in grammar || form in NOT_CONJUGATED || index[form]?.contains(verb) == true) continue
                    // Nearly every form has one verb, and a list of one is the smallest: there are some seventy thousand.
                    val list = conjugated[form]
                    if (list == null) conjugated[form] = listOf(verb) else if (verb !in list) conjugated[form] = list + verb
                }
            }
        }
    }

    /**
     * The single-word spellings the finder knows, each with its accent-folded form, worked out once
     * for both search indexes below: there are about a hundred and fifty thousand. Let go once both
     * are built (see [spellingsUsed]), since nothing else reads it.
     */
    @Volatile
    private var foldedSpellings: Lazy<List<Pair<String, String>>>? = lazy {
        val seen = HashSet<String>()
        val pairs = ArrayList<Pair<String, String>>()
        fun addKey(raw: String) {
            if (' ' in raw || !seen.add(raw)) return
            pairs += AnswerChecker.normalize(raw, accents = false) to raw
        }
        forms?.forms?.keys?.forEach(::addKey)
        index.keys.forEach(::addKey)
        this.grammar.keys.forEach(::addKey)
        conjugated.keys.forEach(::addKey)
        pairs
    }

    /** Accent-folded single-word form index, built once on first search lookup. */
    private val foldedKeys: Lazy<Map<String, List<String>>> = lazy {
        val map = HashMap<String, MutableList<String>>()
        for ((folded, raw) in spellings()) {
            if (folded.isEmpty() || folded == raw) continue
            map.getOrPut(folded) { ArrayList(1) } += raw
        }
        spellingsUsed(sortedFormKeys)
        map
    }

    /**
     * Sorted (accent-folded, raw) single-word form keys for O(log N) prefix search on stem-changing
     * and irregular verbs (e.g. "aboi" -> "aboie" -> "aboyer", "voudr" -> "voudrai" -> "vouloir").
     */
    private val sortedFormKeys: Lazy<List<Pair<String, String>>> = lazy {
        // The prefix search leaves out grammar words, unless they are a deck word's spelling too.
        val grammarOnly = this.grammar.keys - index.keys - forms?.forms?.keys.orEmpty() - conjugated.keys
        spellings()
            .filter { (folded, raw) -> raw.length >= 3 && folded.length >= 3 && raw !in grammarOnly }
            .sortedWith(BY_FOLDED_THEN_LENGTH)
            .also { spellingsUsed(foldedKeys) }
    }

    // Never gone while an index still needs it: see [spellingsUsed].
    private fun spellings(): List<Pair<String, String>> = checkNotNull(foldedSpellings).value

    /**
     * Lets go of [foldedSpellings] when the [other] index is built too. If both finish at once, each
     * may see the other unfinished and the list stays, as it did before.
     */
    private fun spellingsUsed(other: Lazy<*>) {
        if (other.isInitialized()) foldedSpellings = null
    }

    /**
     * Builds the search indexes now rather than at the first letter typed, for a screen that is about
     * to search: call it off the main thread.
     */
    fun prepareLookup() {
        foldedKeys.value
        sortedFormKeys.value
    }

    /** The deck word with this [id], or null if the decks have none. */
    fun word(id: String): MarkWord? = byId[id]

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
     * Without [suggestions], a single word that is no word by itself finds nothing rather than the words
     * it starts, and the sorted index that search needs is never built. With [strictAccents], a word is
     * found only with the accents typed: « ete » doesn't find « été », nor « etes » « être ».
     */
    fun lookup(query: String, suggestions: Boolean = true, strictAccents: Boolean = false): LookupMatches {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return LookupMatches()
        val entries = LinkedHashMap<String, MarkWord>()
        val grammarHits = LinkedHashMap<String, MarkWord>()

        fun addCandidate(word: MarkWord, surface: String) {
            val withSurface = if (word.surface != null) word else word.copy(surface = surface)
            val hits = if (word.grammar) grammarHits else entries
            if (word.id !in hits) hits[word.id] = withSurface
        }

        // With strict accents a form spelled without its accents is not found, but « oeufs » for
        // « œufs » and the 1990 reform's « boites » for « boîtes » still are: neither leaves an accent out.
        fun allowed(accented: String, typed: String) =
            !strictAccents || unligatured(accented) == unligatured(typed) || ReformSpelling.same(typed, accented)

        if (tokens.size == 1) {
            val raw = tokens[0].text
            candidates(raw).forEach { addCandidate(it, raw) }
            val folded = AnswerChecker.normalize(raw, accents = false)
            if (folded == raw || (entries.isEmpty() && grammarHits.isEmpty())) {
                if (folded != raw && allowed(folded, raw)) {
                    candidates(folded).forEach { addCandidate(it, raw) }
                }
                foldedKeys.value[folded]?.forEach { accented ->
                    if (allowed(accented, raw)) candidates(accented).forEach { addCandidate(it, raw) }
                }
            }
            // Only a query that is no word by itself is the start of one (« aboi » for « aboie », aboyer).
            // A whole word is never also the start of a longer form: « est » is être, not estimer, and
            // « amour » is not s'amouracher.
            val partial = HashSet<String>()
            if (suggestions && folded.length >= 3 && entries.isEmpty() && grammarHits.isEmpty()) {
                prefixFormMatches(folded).forEach { (surface, word) ->
                    if (strictAccents && !unligatured(surface).startsWith(unligatured(raw))) return@forEach
                    if (word.id !in entries) partial += word.id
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
                            val foldedHits = foldedKeys.value[foldedPart].orEmpty().filter { allowed(it, part) }.flatMap { candidates(it) }
                            foldedHits.sortedBy { !it.isVerb() }.forEach { addCandidate(it, part) }
                        }
                    }
                }
            }
            return LookupMatches(entries.values.toList(), grammarHits.values.toList(), singleWord = true, partial = partial)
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
                foldedKeys.value[folded]?.forEach { accented ->
                    if (!allowed(accented, tw.text)) return@forEach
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
        val keys = sortedFormKeys.value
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
    /**
     * The word that [term] is the dictionary form of, when a text's glossary writes it as one: « repartir »,
     * « se faner », « convenir de », or a past participle, « embaumé ». A glossary that lists a form as it
     * stands in the text (« fût », « trouvai ») gets null, so it never speaks for every form of être.
     */
    fun dictionaryWord(term: String): MarkWord? {
        val head = DICTIONARY_FRAME.replace(term.trim(), "")
        val found = tappable(head).singleOrNull()?.takeIf { it.start == 0 && it.end >= head.length }?.word ?: return null
        if (found.grammar) return null
        val lemma = DICTIONARY_FRAME.replace(found.term.trim(), "")
        if (head.equals(lemma, ignoreCase = true)) return found
        val participle = if (found.isVerb()) FrenchConjugator.pastParticiple(lemma) else null
        return found.takeIf { head.equals(participle, ignoreCase = true) }
    }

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
                        out += TextWord(t.start, t.end, t.text, if (part) word else pick(text, tokens, j))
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
            // « M. Martin », « M. de Lauzun », « M. et Mme Loisel »: « M. » is « monsieur », not « me ».
            if (token.text == "m" && text[token.start] == 'M' && text.getOrNull(token.end) == '.' &&
                tokens.getOrNull(i + 1)?.let { text[it.start].isUpperCase() || it.text in setOf("de", "d", "du", "et") } == true
            ) {
                out += TextWord(token.start, token.end, token.text, single("monsieur", Around.NONE))
                i++
                continue
            }
            // « en taille M », « deux L », « du S »: a capital letter on its own is the letter, not « me », « le » or « se ».
            if (token.text.length == 1 && token.text in LONE_LETTERS && text[token.start].isUpperCase() && text.getOrNull(token.end)?.let { it in APOSTROPHES } != true) {
                out += TextWord(token.start, token.end, token.text, null)
                i++
                continue
            }
            // « Paris », « Marc », « Mme Forestier »: a name spelled like a word in the decks.
            if (token.text in NAMES && text[token.start].isUpperCase()) {
                out += TextWord(token.start, token.end, token.text, null)
                i++
                continue
            }
            val word = pick(text, tokens, i)?.let { withoutNames(text, token, it) }
            if (word != null || '-' !in token.text) {
                out += TextWord(token.start, token.end, token.text, word)
            } else {
                val reflImp = reflexiveImperative(token.text)
                // « tout-à-fait », as older texts write « tout à fait ».
                val joined = lookupExpression(token.text.replace('-', ' '))
                if (reflImp != null) {
                    out += TextWord(token.start, token.end, token.text, reflImp)
                } else if (joined != null) {
                    out += TextWord(token.start, token.end, token.text, joined)
                } else {
                    // « pouvez-vous », « dit-elle », « va-t-on »: the parts. The « t » added for sound has no
                    // meaning of its own, so it is tapped with the verb before it (« a-t » in « a-t-il »).
                    var at = token.start
                    val first = out.size
                    val parts = token.text.split('-')
                    for ((p, part) in parts.withIndex()) {
                        if (part == "t" && out.size > first) {
                            out[out.lastIndex] = out.last().copy(end = at + 1)
                        } else if (part.isNotEmpty()) {
                            val meaning = when {
                                // « à mi-chemin », « lèse-majesté »: a prefix (half, an offence against), not the note E or « léser ».
                                p == 0 && part in HYPHEN_PREFIXES -> null
                                // « toi-même », « eux-mêmes »: the adjective (-self), not the adverb « even ».
                                p > 0 && part in MEME -> candidates(part).firstOrNull { it.isAdjective() } ?: single(part, Around.NONE)
                                // « aide-moi », « prête-moi », « visite-t-on »: before a pronoun, the verb of an order or a question.
                                p == 0 && parts.getOrNull(1) in HYPHEN_PRONOUNS ->
                                    candidates(part).firstOrNull { it.isVerb() && !it.isInfinitive(part) } ?: single(part, Around.NONE)
                                else -> single(part, Around.NONE)
                            }
                            out += TextWord(at, at + part.length, part, meaning)
                        }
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
        // Past a comma or a full stop no longer slice is joinable either, except across the commas of a
        // card that has them: « l'addition, s'il vous plaît », « quand le chat n'est pas là, les souris dansent ».
        var reach = 1
        var plain = 0
        while (reach < max && (joinable(text, tokens, i + reach - 1, 2) || commaBetween(text, tokens, i + reach - 1))) {
            if (plain == 0 && !joinable(text, tokens, i + reach - 1, 2)) plain = reach
            reach++
        }
        if (plain == 0) plain = reach
        for (n in reach downTo 2) {
            if (n > plain) {
                if (!endsAnExpression(tokens[i + n - 1].text)) continue
                val key = tokens.subList(i, i + n).joinToString(" ") { it.text }
                exactExpression(key)?.takeIf { ',' in it.term && fits(text, tokens, i, n, it) }?.let { return n to it }
                continue
            }
            // From five words on, every key looked up below ends in the slice's last word as it is
            // written, with an elided « e » or as « de » or « à » for du, des, au, aux. Shorter slices can
            // end in the verb, which is looked up as its infinitive.
            if (n >= 5 && !endsAnExpression(tokens[i + n - 1].text)) continue
            val slice = tokens.subList(i, i + n)
            val key = slice.joinToString(" ") { it.text }
            // « au plus jeune » is the superlative, not « au plus » (at most).
            if (key == "au plus" && tokens.getOrNull(i + n)?.let { next -> next.text !in grammar && candidates(next.text).any { it.pos in COMPARABLE } } == true) continue
            lookupExpression(key)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            // Elided trailing particle on multi-word conjunctions/prepositions:
            // « parce qu'il » -> « parce que », « afin d'aller » -> « afin de », « est-ce qu'on » -> « est-ce que ».
            if (slice.last().text in ELIDED_FINAL) {
                lookupExpression("${key}e")?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            }
            // Match conjugated verbal expressions as one unit: « j'ai beau » -> « avoir beau »,
            // « j'en ai marre » -> « en avoir marre », « je me rends compte » -> « se rendre compte »,
            // « chacun se mit à » -> « se mettre à », « il a eu beau » -> « avoir beau »,
            // « il vient de » -> « venir de », « n'est qu' » -> « ne... que », « n'a point » -> « ne... point ».
            conjugatedExpression(slice)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
        }
        return null
    }

    /** Whether only a comma and spaces separate tokens [i] and [i] + 1. */
    private fun commaBetween(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i + 1 >= tokens.size) return false
        val gap = text.substring(tokens[i].end, tokens[i + 1].start)
        return gap.trim() == ","
    }

    private fun endsAnExpression(last: String): Boolean =
        last in expressionEnds || "${last}e" in expressionEnds || CONTRACTIONS[last] in expressionEnds

    /** Whether the expression [word] found at tokens [i] to [i] + [n] is really used there. */
    private fun fits(text: String, tokens: List<Token>, i: Int, n: Int, word: MarkWord): Boolean {
        // « De plus, … » is « moreover », but « rien de plus » is « nothing more ».
        // « triste de même qu'aujourd'hui » is « just as » all the same.
        val sameAs = word.term == "de même" && tokens.getOrNull(i + n)?.text.let { it == "que" || it == "qu" }
        if (word.term in CLAUSE_START && !sameAs && i > 0 && joinable(text, tokens, i - 1, 2) && tokens[i - 1].text !in setOf("et", "mais", "ou")) return false
        // « je sais bien que », « aussi bien que »: « bien » goes with the word before, so this is not « although ».
        if (word.term.startsWith("bien que") && i > 0 && joinable(text, tokens, i - 1, 2)) {
            val before = tokens[i - 1].text
            if (before == "aussi" || verbLemmas(before.substringBefore('-'), includeSelf = true).any { it in BIEN_QUE_VERBS }) return false
        }
        // « le même mot » with no « que » after it is just « the same ».
        if (word.term.startsWith("le même… que")) {
            val rest = text.substring(tokens[i + n - 1].end).split(SENTENCE_END, limit = 2)[0]
            if (tokens(rest).none { it.text == "que" || it.text == "qu" }) return false
        }
        val next = tokens.getOrNull(i + n)?.takeIf { joinable(text, tokens, i + n - 1, 2) }?.text ?: return true
        // « avoir à + infinitif » is not the « avoir à » of « avoir à ma situation », but « quitte à le vexer » is.
        if (word.term.trim().endsWith("+ infinitif") && next in NOT_AN_INFINITIVE) {
            val after = tokens.getOrNull(i + n + 1)?.takeIf { joinable(text, tokens, i + n, 2) }?.text
            val pronoun = next in OBJECT_OR_ARTICLE && after != null && candidates(after).any { it.isInfinitive(after) }
            if (!pronoun) return false
        }
        return next !in (NOT_BEFORE[word.term] ?: return true)
    }

    private fun lookupExpression(key: String): MarkWord? =
        exactExpression(key) ?: contracted(key)?.let(::exactExpression)

    private fun exactExpression(key: String): MarkWord? =
        index[key]?.let { list -> list.firstOrNull { !it.regional } ?: list.first() } ?: grammar[key]

    /**
     * An expression that ends in de or à also ends in du, des, au or aux in a sentence: « elle a peur
     * des chiens » is « avoir peur de », « attention aux voitures » is « attention à ».
     */
    private fun contracted(key: String): String? {
        val space = key.lastIndexOf(' ')
        if (space < 0) return null
        val base = CONTRACTIONS[key.substring(space + 1)] ?: return null
        return key.substring(0, space + 1) + base
    }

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
            val pp = FrenchConjugator.pastParticiple(lemma) ?: continue
            // An agreed participle must be read as the verb first: « j'ai plus de temps » is not « plaire ».
            if (token != pp && !first.isVerb()) continue
            if (matchesParticiple(token, pp)) return w
        }
        return null
    }

    private fun verbLemmas(token: String, includeSelf: Boolean = false): List<String> =
        candidates(token)
            .filter { it.isVerb() }
            .map { REFLEXIVE.replace(it.term.lowercase(), "").trim() }
            .filter { it.isNotEmpty() && (includeSelf || it != token) && ' ' !in it }
            .distinct()

    /** Token [i]'s meaning: an entry of [TAP_EXCEPTIONS] if one matches here, otherwise the rules in [single]. */
    private fun pick(text: String, tokens: List<Token>, i: Int): MarkWord? {
        exceptionAt(text, tokens, i)?.let { return it }
        // « s'il pleut », « je ne sais pas s'ils viennent »: « s' » before « il » is « si », not « se ».
        if (tokens[i].text == "s" && tokens.getOrNull(i + 1)?.text in IL_ILS && joinable(text, tokens, i, 2)) {
            single("si", Around.NONE)?.let { return it }
        }
        if (tokens[i].text == "tout" && i >= 1 && joinable(text, tokens, i - 1, 2)) {
            // « pas du tout », « rien du tout », « Point du tout », « pas mal du tout »: at all, not the whole.
            if (tokens[i - 1].text == "du" && (2..4).any { k -> i - k >= 0 && tokens[i - k].text in NEGATIONS && joinable(text, tokens, i - k, k + 1) }) {
                byId[PAS_DU_TOUT]?.let { return it }
            }
            // « un tout petit peu », « les tout premiers »: « tout » before an adjective is very, even after a determiner.
            val next = tokens.getOrNull(i + 1)?.takeIf { joinable(text, tokens, i, 2) }?.text
            if (tokens[i - 1].text in DETERMINERS && next != null && candidates(next).firstOrNull()?.isAdjective() == true) {
                grammar["tout"]?.let { return it }
            }
        }
        // « vingt et un ans », « mille et une nuits »: after a number and « et », the number one, not the article.
        if (tokens[i].text in UN_UNE && i >= 2 && tokens[i - 1].text == "et" && tokens[i - 2].text in TAKES_ET_UN &&
            joinable(text, tokens, i - 2, 3)
        ) {
            candidates(tokens[i].text).firstOrNull { it.isNumber() }?.let { return it }
        }
        return single(tokens[i].text, around(text, tokens, i))
    }

    private fun exceptionAt(text: String, tokens: List<Token>, i: Int): MarkWord? {
        for (e in exceptions[tokens[i].text] ?: return null) {
            val start = i - e.index
            if (start < 0 || start + e.tokens.size > tokens.size || !joinable(text, tokens, start, e.tokens.size)) continue
            if (e.tokens.indices.all { tokens[start + it].text == e.tokens[it] }) {
                return byId[e.card] ?: grammar.values.firstOrNull { it.id == e.card }
            }
        }
        return null
    }

    /** What one word means, most likely first: see the class notes on nouns and determiners. */
    private fun single(text: String, around: Around): MarkWord? {
        val candidates = candidates(text)
        if (candidates.isEmpty()) return null
        val needsDeterminer = text in NEEDS_DETERMINER
        if (needsDeterminer && (around.determiner || around.before in NOUN_AFTER[text].orEmpty())) candidates.firstOrNull { it.isNounLike() }?.let { return it }
        // « une église de bois »: no conjugated verb after « de »; « de son lit », « afin de pouvoir », « d'été » stay as they were.
        if (needsDeterminer && around.before in NOUN_FOLLOWS && !around.nextIsNoun &&
            candidates.none { it.grammar || it.isInfinitive(text) || it.hasParticiple(text) }
        ) {
            candidates.firstOrNull { it.isNounLike() }?.let { return it }
        }
        // « il change de ton », « un son »: a possessive needs a noun after it, so with none « son » and « ton » are nouns.
        if ((text == "son" || text == "ton") && !around.nextIsWord && around.before != null) candidates.firstOrNull { it.isNoun() }?.let { return it }
        // « j'ai mal à la tête » is pain; « ce n'est pas mal », « j'ai mal dormi » are badly.
        if (text == "mal" && around.afterAvoir && !around.nextIsParticiple) candidates.firstOrNull { it.isNoun() }?.let { return it }
        // « un moindre mal », « un grand mal »: after a determiner and its adjective, the noun too.
        if (text == "mal" && around.determiner && !around.article) candidates.firstOrNull { it.isNoun() }?.let { return it }
        // « juste une remarque », « juste à l'heure », « au juste »: only, exactly; « la juste cause » is not.
        if (text in ADVERB_BEFORE_GRAMMAR && ((around.nextIsGrammar && !around.determiner) || around.before == "au")) {
            candidates.firstOrNull { it.isAdverb() }?.let { return it }
        }
        // « n'est-il point là ? », « point de fonctions », « Point du tout »: the old negation, not a dot.
        if (around.negativePoint) candidates.firstOrNull { it.isAdverb() }?.let { return it }
        // « il ne peut pas le dire »: after « pas le », the infinitive, not the noun.
        if (around.infinitiveAfterNegation) candidates.firstOrNull { it.isInfinitive(text) }?.let { return it }
        // « il vit à Paris », « elle vit simplement »: with a place or a manner after it, « vit » is « vivre »;
        // « il vit la mer », « elle vit que la porte était ouverte » are « voir », and so are « il le vit en rêve »
        // and « il vit là une occasion », with what was seen before it or further on.
        if (text == "vit" && around.next in AFTER_LIVES && !around.seesObject) candidates.firstOrNull { it.term == "vivre" }?.let { return it }
        // « elle aide », « je ne puis », « il ferme », « sans qu'on le remarque »: after a subject or object pronoun, the verb.
        // « il s'est moqué d'elle devant tout le monde »: after a pronoun that follows a preposition, a preposition stays one.
        if (around.pronounBefore && text !in PRONOUNS && !(around.stressedBefore && candidates.any { it.grammar })) {
            candidates.firstOrNull { it.isVerb() }?.let { return it }
        }
        // « on pourrait reporter la réunion », « il vient souper »: after a verb that takes one, the infinitive.
        if (around.afterInfinitiveVerb) candidates.firstOrNull { it.isInfinitive(text) }?.let { return it }
        // « le soir même », « la vertu même », « nous même »: after its noun or a stressed pronoun, the adjective
        // (very, -self), not the adverb « even »; « pas même », « même si » keep the adverb.
        if (text in MEME && !around.determiner && around.next != "si" && around.before !in NEGATIONS &&
            (around.before in SELF_PRONOUNS || (around.afterNoun && around.next !in DETERMINERS))
        ) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        // « il n'a droit qu'à », « ils ont droit de vote »: after « avoir », the right.
        if (text == "droit" && around.afterAvoir) candidates.firstOrNull { it.isNoun() }?.let { return it }
        // « mon fils entre au collège », « il entre dans la salle »: the verb, not the preposition « between ».
        if (text == "entre" && around.next in ENTERS) candidates.firstOrNull { it.isVerb() }?.let { return it }
        // « sans souper », « invité à dîner »: right after a preposition with no determiner, the infinitive.
        if (around.before in INFINITIVE_AFTER && candidates.firstOrNull()?.isNounLike() == true) {
            candidates.firstOrNull { it.isInfinitive(text) }?.let { return it }
        }
        val chosen = candidates.firstOrNull { c ->
            when {
                c.grammar -> true
                text in NEVER_ALONE -> c.isVerb()
                needsDeterminer -> !c.isNounLike()
                else -> true
            }
        } ?: return null
        val comparative = text in COMPARATIVES || (text == "mieux" && around.nextIsWord)
        if (around.article && !needsDeterminer && !comparative && !(around.objectPronoun && chosen.isInfinitive(text))) {
            // « la poste », « le pouvoir », « le mal », « la même »: after a determiner, not the verb or adverb;
            // « la présente loi »: the adjective when a noun follows.
            if (chosen.isVerb() || chosen.isAdverb()) {
                val noun = candidates.firstOrNull { it.isNounLike() && !it.isVerb() }
                val adjective = candidates.firstOrNull { it.isAdjective() }
                (if (around.nextIsNoun) adjective ?: noun else noun ?: adjective)?.let { return it }
            }
            // « la voisine », « le froid »: an adjective with no noun after it is the noun.
            if (chosen.isAdjective() && !around.nextMayBeNoun) candidates.firstOrNull { it.isNoun() }?.let { return it }
        }
        if (chosen.isVerb() && !chosen.isInfinitive(text) && !needsDeterminer) {
            // « une belle passe », « la grande marche »: after a determiner and its adjective, the noun.
            // « une église de bois », « trois livres »: a conjugated verb can't follow « de » or a number.
            val nounFollows = (around.determiner && !around.article) ||
                (around.before in NOUN_FOLLOWS && !chosen.hasParticiple(text))
            if (nounFollows) candidates.firstOrNull { it.isNounLike() && !it.isVerb() }?.let { return it }
        }
        // « le premier pouvoir », « un grand savoir »: an infinitive after a determiner and its adjective is the noun.
        if (chosen.isVerb() && chosen.isInfinitive(text) && around.determiner && !around.article && !needsDeterminer) {
            candidates.firstOrNull { it.isNounLike() && !it.isVerb() }?.let { return it }
        }
        // « en orbite », « en marche »: after the preposition « en », the noun, but « en parlant », « en parler ».
        if (around.afterPrepositionEn && chosen.isVerb() && !chosen.isInfinitive(text) && !text.endsWith("ant") && !needsDeterminer && text !in COMPOUND_AUX) {
            candidates.firstOrNull { it.isNounLike() && !it.isVerb() }?.let { return it }
        }
        // « en imposant le vin », « étouffant ses soupirs »: after « en », or with its object after it, a word
        // in -ant is the verb rather than the adjective or noun spelled like it. « C'est barbant, la chimie »
        // keeps its adjective, and so does « un étudiant brillant les attend », where « les » goes with « attend ».
        if (text.endsWith("ant") && !chosen.grammar && (chosen.isAdjective() || chosen.isNoun()) && !around.determiner &&
            (around.afterPrepositionEn || around.gerundPronoun || (around.nextIsArticle && !around.afterEtre && !around.nextIsPronounBeforeVerb))
        ) {
            candidates.firstOrNull { it.isVerb() && !it.isInfinitive(text) }?.let { return it }
        }
        // « ignorant comme un âne », « souriant comme un enfant »: compared to something, the adjective.
        if (text.endsWith("ant") && chosen.isVerb() && around.next == "comme" && !around.gerundPronoun && !around.afterPrepositionEn) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        // « Coupe les tomates », « Prends ton manteau »: first in a sentence and before an object, the verb of an order.
        if (chosen.isNoun() && around.sentenceStart && around.nextIsArticle) {
            candidates.firstOrNull { it.isVerb() && !it.isInfinitive(text) && !it.hasParticiple(text) }?.let { return it }
        }
        // « Agnella l'a élevée », « ils ne se sont instruits »: after « avoir » or a reflexive « être », the participle
        // is the verb, not the adjective spelled like it.
        if (chosen.isAdjective() && (around.afterAvoir || around.reflexiveEtre)) {
            candidates.firstOrNull { it.isVerb() && it.hasParticiple(text) }?.let { return it }
        }
        // « elle est partie », « ils ont été faits »: after an auxiliary, the participle rather than the noun,
        // unless it is an adjective after « être » (« je ne suis pas surprise », « ils sont armés »).
        if (chosen.isNoun() && around.afterAuxiliary) {
            candidates.firstOrNull { it.isVerb() && it.hasParticiple(text) }?.let { verb ->
                return (if (around.afterEte) null else adjectiveAfterEtre(verb, text, candidates, around)) ?: verb
            }
        }
        // « il est calme », « je suis anglais »: after « être » with no determiner, the adjective.
        if (chosen.isNoun() && around.afterEtre) candidates.firstOrNull { it.isAdjective() }?.let { return it }
        if (chosen.isVerb()) adjectiveAfterEtre(chosen, text, candidates, around)?.let { return it }
        if (chosen.isVerb() && !chosen.isInfinitive(text) && chosen.hasParticiple(text) && !around.auxiliaryNear) {
            // « Désolée, je suis en retard », « le corbeau, ravi, vint », « ravi qu'on ait humilié le cardinal »: a participle
            // standing on its own between commas, or before what it is about, describes someone, so it is the adjective.
            if (around !== Around.NONE && around.before == null && (around.next == null || around.next in THAT)) {
                candidates.firstOrNull { it.isAdjective() && it.term !in OTHER_SENSE_ADJECTIVES }?.let { return it }
            }
            // « Avenant, tout résolu de mourir »: the adjective's own sense, with nothing before it but « tout » or a degree.
            if (around !== Around.NONE && (around.before == null || around.before == "tout" || around.before in DEGREE)) {
                candidates.firstOrNull { it.isAdjective() && around.next in OTHER_SENSE_BEFORE[it.term].orEmpty() }?.let { return it }
            }
        }
        // « elle était douce et polie », « heureux et satisfaits »: joined to an adjective, the adjective.
        if (chosen.isVerb() && !chosen.isInfinitive(text) && chosen.hasParticiple(text) && around.before in AND_OR && !around.determiner &&
            around.twoBefore?.let { candidates(it).firstOrNull()?.isAdjective() } == true
        ) {
            candidates.firstOrNull { it.isAdjective() && it.term !in OTHER_SENSE_ADJECTIVES }?.let { return it }
        }
        // « l'orage éclate et tonne »: joined to a verb, the verb.
        if (chosen.isNoun() && around.before in AND_OR && !around.determiner &&
            around.twoBefore?.let { two -> candidates(two).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(two) && !it.hasParticiple(two) } } == true
        ) {
            candidates.firstOrNull { it.isVerb() && !it.isInfinitive(text) && !it.hasParticiple(text) }?.let { return it }
        }
        // « un homme battu », « l'enfant disparu », « un roseau pensant »: right after its noun, a participle with
        // an adjective card of its own is that adjective. It stays the verb with who does it, a place or an object
        // after it (« des livres écrits par des femmes », « le temps passé sur ton téléphone », « une fourchette
        // allant de 96 à 77 % »), near an auxiliary (« personne n'a sans doute oublié »), and where it is also the
        // present (« le loup fait des signes », « le repas cuit »).
        if (chosen.isVerb() && around.afterNoun && !around.determiner && !around.auxiliaryNear && around.next !in AFTER_VERBAL_PARTICIPLE &&
            if (text.endsWith("ant")) !around.nextIsWord else chosen.hasParticiple(text) && !chosen.isPresentToo(text)
        ) {
            candidates.firstOrNull { it.isAdjective() && it.term !in OTHER_SENSE_ADJECTIVES }?.let { return it }
        }
        // « animée par les passions », « éclairées par de hautes torchères »: before « par » and who does it,
        // a participle is the verb, also where its adjective is the first reading, or its noun with no
        // determiner before it: « des livres écrits par des femmes », but « ses écrits par ordre de date ».
        if ((chosen.isAdjective() || (chosen.isNoun() && !around.determiner)) && around.next == "par") {
            candidates.firstOrNull { it.isVerb() && it.hasParticiple(text) }?.let { return it }
        }
        // « plus calme », « aussi présente », « trop fatigué »: after a word of degree, the adjective.
        // « très bien », « trop fort » stay adverbs.
        if (around.before in DEGREE && (chosen.isNoun() || (chosen.isVerb() && !chosen.isInfinitive(text)))) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        // « un vélo neuf »: right after a noun, the adjective spelled like a number; « le chapitre neuf » keeps the number.
        if (chosen.isNumber() && around.afterNoun && !around.determiner && !around.nextIsNoun && around.before !in NUMBERED) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        // « tout neuf », « flambant neuf », « rien de neuf », but « en tout neuf personnes ».
        if (chosen.isNumber() && !around.nextIsNoun && (around.before in BRAND_NEW || (around.before == "de" && around.twoBefore in NOTHING_NEW))) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        if (chosen.isNoun() && around.afterNoun && !around.determiner) {
            // « le journal critique le gouvernement »: with an object after it, the verb.
            if (around.nextIsArticle) candidates.firstOrNull { it.isVerb() && !it.isInfinitive(text) && !it.hasParticiple(text) }?.let { return it }
            // « l'esprit public », « une association politique »: right after a noun, the adjective.
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
            // « les mots contenus dans ce texte »: a participle with no adjective card is the verb.
            // « une seconde gorgée » keeps its noun: « seconde » is the adjective there.
            if (around.before !in ADJECTIVE_BEFORE_NOUN) candidates.firstOrNull { it.isVerb() && it.hasParticiple(text) }?.let { return it }
        }
        return chosen
    }

    /**
     * The adjective card for [verb]'s form [text] after « être » or a verb like « rester », or null to keep
     * the verb. « Je suis fatigué », « la porte est fermée », « il resta étonné », « je suis partant »: a
     * participle there is the adjective when it has a card of its own. « Elle est partie », « il est mort »
     * and « il s'est blessé » are compound tenses, and « battu par » or « la maison a été vendue » (not
     * « corrupt ») passives, so they keep the verb. A form that is no participle can't follow « être » as a
     * verb: « elle était vénère », « mon ordi est foutu » (a verb the conjugator doesn't know).
     */
    private fun adjectiveAfterEtre(verb: MarkWord, text: String, candidates: List<MarkWord>, around: Around): MarkWord? {
        if (!(around.afterEtre || around.afterCopula) || around.reflexiveEtre || around.next == "par") return null
        if (REFLEXIVE.replace(verb.term.lowercase(), "").trim() in ETRE_VERBS && !text.endsWith("ant")) return null
        val participle = verb.hasParticiple(text) || text.endsWith("ant")
        if (!participle && (verb.isInfinitive(text) || !around.afterEtre)) return null
        // « il est surnommé le Quai d'Orsay »: with an object after it, the verb. « Ce n'est pas bientôt fini ce boucan ! » keeps the adjective.
        if (verb.hasParticiple(text) && around.nextIsArticle && around.next in ARTICLES) return null
        // « soyez résolus de ne servir plus », « il n'est pas éloigné d'ici »: the adjective's own sense.
        return candidates.firstOrNull {
            it.isAdjective() && (it.term !in OTHER_SENSE_ADJECTIVES || (!around.afterEte && around.next in OTHER_SENSE_BEFORE[it.term].orEmpty()))
        }
    }

    /** What is next to a word, for [single]. */
    private class Around(
        val determiner: Boolean,
        val before: String? = null,
        val article: Boolean = false,
        val objectPronoun: Boolean = false,
        val pronounBefore: Boolean = false,
        val afterAuxiliary: Boolean = false,
        val afterAvoir: Boolean = false,
        val afterEtre: Boolean = false,
        /** After a verb like « rester » or « sembler », which an adjective follows: « il resta étonné ». */
        val afterCopula: Boolean = false,
        /** After « été »: « il a été éloigné de ses fonctions » is a passive. */
        val afterEte: Boolean = false,
        /** An auxiliary among the three words before, with no determiner between: « d'avoir fait venir », « n'a sans doute oublié », but not « c'est un homme battu ». */
        val auxiliaryNear: Boolean = false,
        val afterInfinitiveVerb: Boolean = false,
        val afterPrepositionEn: Boolean = false,
        val afterNoun: Boolean = false,
        val nextIsWord: Boolean = false,
        val nextIsNoun: Boolean = false,
        val nextIsParticiple: Boolean = false,
        val nextIsArticle: Boolean = false,
        val nextIsPronounBeforeVerb: Boolean = false,
        val seesObject: Boolean = false,
        val nextMayBeNoun: Boolean = false,
        val nextIsGrammar: Boolean = false,
        val negativePoint: Boolean = false,
        val infinitiveAfterNegation: Boolean = false,
        val stressedBefore: Boolean = false,
        val reflexiveEtre: Boolean = false,
        val next: String? = null,
        /** The word two before, with nothing but spaces between: « douce et polie ». */
        val twoBefore: String? = null,
        /** First word of a sentence: « Coupe les tomates ». */
        val sentenceStart: Boolean = false,
        /** After « en » and an object pronoun: « en la prenant ». */
        val gerundPronoun: Boolean = false,
    ) {
        companion object {
            val NONE = Around(determiner = false)
        }
    }

    private fun around(text: String, tokens: List<Token>, i: Int): Around {
        val word = tokens[i].text
        val determiner = determinerBefore(text, tokens, i)
        val before = tokens.getOrNull(i - 1)?.takeIf { joinable(text, tokens, i - 1, 2) }?.text
        val twoBefore = tokens.getOrNull(i - 2)?.takeIf { before != null && joinable(text, tokens, i - 2, 2) }?.text
        val next = tokens.getOrNull(i + 1)?.takeIf { joinable(text, tokens, i, 2) }?.text
        // The verb before, past the adverbs that sit inside a compound tense (« était déjà arrivée »).
        var k = i - 1
        while (k >= 0 && joinable(text, tokens, k, 2) &&
            (tokens[k].text in INSIDE_COMPOUND || tokens[k].text.endsWith("ment") || (tokens[k].text == "du" && tokens[k + 1].text == "tout"))
        ) k--
        // « À peine étions-nous sorties »: the verb of a question is the part before the pronoun.
        val verbBefore = tokens.getOrNull(k)?.takeIf { k < i - 1 || before != null }?.takeIf { joinable(text, tokens, k, 2) }?.text
            ?.let { if ('-' in it && it.substringAfter('-').removePrefix("t-") in SUBJECT_PRONOUNS) it.substringBefore('-') else it }
        val nextCandidates = next?.let { candidates(it) }.orEmpty()
        val threeBefore = tokens.getOrNull(i - 3)?.takeIf { twoBefore != null && joinable(text, tokens, i - 3, 2) }?.text
        val objectPronoun = before in OBJECT_OR_ARTICLE && twoBefore != null &&
            (twoBefore in BEFORE_INFINITIVE || (twoBefore == "après" && word in PERFECT_AUX) || takesInfinitive(twoBefore) ||
                // « de ne pas l'avoir aidé »: « ne pas » side by side only comes before an infinitive.
                (twoBefore in AFTER_NE && threeBefore == "ne"))
        return Around(
            determiner = determiner,
            before = before,
            // « ce poste » is a determiner, « ce sont » is not.
            // Not across an adjective: « une nouvelle incroyable » keeps its adjective.
            article = determiner && before in DETERMINERS && (before != "ce" || word !in CE_VERBS),
            objectPronoun = objectPronoun,
            // « quelque chose qui cloche », « le temps qui brise vos épaules »: « qui » is a subject too.
            pronounBefore = before in BEFORE_VERB || before == "qui" || (before in OBJECT_OR_ARTICLE && !determiner),
            afterAuxiliary = verbBefore != null && (verbBefore in COMPOUND_AUX || verbBefore == "été" || verbBefore in AUX_NOT_CONJUGATED),
            afterAvoir = verbBefore != null && (verbBefore in AVOIR_AUX || verbBefore in AVOIR_NOT_CONJUGATED),
            afterEtre = verbBefore != null && (verbBefore in ETRE_AUX || verbBefore in ETRE_OTHER),
            afterCopula = verbBefore != null && verbBefore in COPULAS,
            afterEte = verbBefore == "été",
            auxiliaryNear = (1..3).asSequence().map { tokens.getOrNull(i - it)?.text }.takeWhile { it != null && it !in DETERMINERS }
                .any { it in COMPOUND_AUX || it in AUXILIARY_OTHER },
            afterInfinitiveVerb = verbBefore != null && verbBefore !in COMPOUND_AUX && takesInfinitive(verbBefore),
            // « il en reste » is the pronoun.
            afterPrepositionEn = before == "en" && twoBefore !in BEFORE_VERB,
            afterNoun = before != null && before !in NEEDS_DETERMINER && candidates(before).firstOrNull()?.isNoun() == true,
            nextIsWord = next != null,
            nextIsNoun = nextCandidates.firstOrNull()?.isNoun() == true,
            nextIsParticiple = word == "mal" && next != null && nextCandidates.any { it.hasParticiple(next) },
            // « une rue calme la nuit » says when, and keeps its adjective.
            nextIsArticle = next in OBJECT_AHEAD && tokens.getOrNull(i + 2)?.text !in TIMES,
            // « un étudiant brillant les attend »: « les » is the object of the verb after it, not an article.
            nextIsPronounBeforeVerb = next in OBJECT_OR_ARTICLE && tokens.getOrNull(i + 2)?.takeIf { joinable(text, tokens, i + 1, 2) }?.text
                ?.let { after -> candidates(after).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(after) } } == true,
            seesObject = word == "vit" && seesObject(text, tokens, i, before),
            // A capitalised word after it is a name (« le petit Frantz »), unless it starts a line of verse (« la rose / Fût »).
            nextMayBeNoun = when {
                next == null -> false
                text[tokens[i + 1].start].isUpperCase() -> nextCandidates.firstOrNull()?.isVerb() != true
                // « la juste et glorieuse révolution », but « le noir et le blanc ».
                next in AND_OR -> tokens.getOrNull(i + 2)?.text.let { it != null && it !in DETERMINERS && it !in grammar }
                // « un bon lit »: a determiner counts across « bon » (see determinerBefore).
                else -> (nextCandidates.any { it.isNoun() } && (next !in NEEDS_DETERMINER || (word in PRENOMINAL && next !in VERB_AFTER_NOMINAL))) ||
                    word in NOUN_AFTER[next].orEmpty() ||
                    // « ces vieux coupés »: a noun the decks only know as a participle.
                    (word in PRENOMINAL && (nextCandidates.isEmpty() || PARTICIPLE_ENDING.containsMatchIn(next)))
            },
            nextIsGrammar = next != null && next in grammar,
            negativePoint = word == "point" && !determiner && before !in setOf("à", "au", "sur") &&
                ((1..3).any { tokens.getOrNull(i - it)?.text in NE } || before == "non" || (before == null && next in setOf("de", "d", "du") && !(i == 0 && text[tokens[i].start].isLowerCase()))),
            infinitiveAfterNegation = before in OBJECT_OR_ARTICLE && twoBefore in AFTER_NE && threeBefore != null && takesInfinitive(threeBefore),
            stressedBefore = before in STRESSED && twoBefore in BEFORE_STRESSED,
            // « il s'est blessé », « nous nous sommes perdus »: the pronoun before « être » makes it a reflexive verb.
            next = next,
            // « elle se sentit perdue » is a verb like « sembler », not « être ».
            reflexiveEtre = verbBefore != null && (verbBefore in ETRE_AUX || verbBefore in ETRE_OTHER) && k >= 1 && joinable(text, tokens, k - 1, 2) &&
                (tokens[k - 1].text in REFLEXIVE_BEFORE_ETRE || (tokens[k - 1].text in setOf("nous", "vous") && tokens.getOrNull(k - 2)?.text == tokens[k - 1].text)),
            twoBefore = twoBefore,
            sentenceStart = before == null && startsSentence(text, tokens[i].start),
            gerundPronoun = twoBefore == "en" && before in GERUND_PRONOUNS,
        )
    }

    /**
     * Whether « vit » at [i] is « voir » although a place or a manner comes after it: an object pronoun
     * stands before it (« il le vit en rêve »), or what was seen comes further on in the clause (« il vit
     * là une occasion », « et vit à ses pieds un chien »). After a preposition the words belong to the
     * place, and a time word says when: « elle vit à Paris avec une amie », « il vit à Lyon trois mois par an ».
     */
    private fun seesObject(text: String, tokens: List<Token>, i: Int, before: String?): Boolean {
        if (before in OBJECT_BEFORE_VERB) return true
        var j = i + 2
        while (j < tokens.size && joinable(text, tokens, j - 1, 2)) {
            val word = tokens[j].text
            if (word in CLAUSE_STARTERS) return false
            val previous = tokens[j - 1].text
            val starts = word in SEEN_START || (word in DEFINITE_ARTICLES && previous in ADVERBS_AFTER_LIVES)
            if (starts && previous !in PLACE_PREPOSITIONS && tokens.getOrNull(j + 1)?.text?.let { it in TIMES || it.removeSuffix("s") in TIMES } != true) return true
            j++
        }
        return false
    }

    /** « il veut le dire », « on pourrait reporter »: a form of a verb that is followed by an infinitive. */
    private fun takesInfinitive(token: String): Boolean = verbLemmas(token, includeSelf = true).any { it in BEFORE_OBJECT_INFINITIVE }

    private fun candidates(text: String, otherSpelling: Boolean = true): List<MarkWord> {
        val list = listed(text)
        workedOut(text, list).forEach { if (it !in list) list += it }
        // « weekend », « connaitre », « ognon » as the 1990 reform writes them, and « base-ball » for the card « baseball ».
        if (list.isEmpty() && otherSpelling) {
            for (spelling in ReformSpelling.spellings(text)) {
                candidates(spelling, otherSpelling = false).takeIf { it.isNotEmpty() }?.let { return it }
            }
        }
        // « balayeuse » is its own card before it is the feminine of « balayeur ».
        val own = list.indexOfFirst { it.isNoun() && it.term.equals(text, ignoreCase = true) }
        if (own > 0 && list.take(own).any { it.isNoun() }) list.add(0, list.removeAt(own))
        // A word used in only one region never comes before a general one (sortedBy keeps the order otherwise).
        return if (list.any { it.regional }) list.sortedBy { it.regional } else list
    }

    /** What the word lists, the cards and the grammar words give for [text]. */
    private fun listed(text: String): MutableList<MarkWord> {
        val list = ArrayList<MarkWord>(4)
        forms?.forms?.get(text)?.forEach { id ->
            val word = if (id == WordForms.GRAMMAR) grammar[text] else byId[id]
            if (word != null && word !in list) list += word
        }
        index[text]?.forEach { if (it !in list) list += it }
        grammar[text]?.let { if (it !in list) list += it }
        return list
    }

    /**
     * The readings no list gives for [text], which come after the [listed] ones: the verbs that
     * conjugate to it (« confiât », « égarèrent », and « il visa » after the card « visa ») and, for a
     * word nothing else reads, the noun or adjective it is a regular plural or feminine of (« bals »,
     * « archères », « côtelée »).
     */
    private fun workedOut(text: String, listed: List<MarkWord>): List<MarkWord> {
        val verbs = conjugated[text].orEmpty()
        if (listed.isNotEmpty() || text in NOT_CONJUGATED || text in NEVER_GENERATED) return verbs
        val list = ArrayList<MarkWord>(2)
        for ((base, adjective) in uninflected(text)) {
            listed(base).forEach { if ((it.isAdjective() || (!adjective && it.isNoun())) && it !in list) list += it }
        }
        return list + verbs
    }

    /**
     * « Douai », « Privas »: inside a sentence, a capital on a word that no list gives is a name, not a
     * form of « douer » or « priver ».
     */
    private fun withoutNames(text: String, token: Token, word: MarkWord): MarkWord? {
        if (!text[token.start].isUpperCase() || startsSentence(text, token.start)) return word
        val listed = listed(token.text)
        return if (word in listed || word !in workedOut(token.text, listed)) word else listed.firstOrNull()
    }

    /** Whether the word at [start] opens the text, a line, a sentence, a quotation or a line of dialogue. */
    private fun startsSentence(text: String, start: Int): Boolean {
        var i = start - 1
        while (i >= 0 && text[i] != '\n' && text[i].isWhitespace()) i--
        return i < 0 || text[i] in SENTENCE_OPENERS
    }

    /** Whether token [i] follows a determiner (« le son », « cet été »), not an object pronoun (« je la porte »). */
    private fun determinerBefore(text: String, tokens: List<Token>, i: Int): Boolean {
        // « le meilleur livre », « un bon lit », « par le même droit »: an adjective between them changes nothing.
        // « le premier est arrivé », « la seule vient » keep the verb.
        if (i >= 2 && tokens[i - 1].text in PRENOMINAL && tokens[i - 2].text in DETERMINERS && joinable(text, tokens, i - 2, 3)) {
            return tokens[i].text !in VERB_AFTER_NOMINAL
        }
        if (i == 0 || tokens[i - 1].text !in DETERMINERS || !joinable(text, tokens, i - 1, 2)) return false
        // « l'un passe, l'autre reste », « quelqu'un a une question »: « l'un », « l'une » and « quelqu'un » are pronouns.
        if (tokens[i - 1].text in ONE && i >= 2 && tokens[i - 2].text in setOf("l", "quelqu") && joinable(text, tokens, i - 2, 2)) return false
        // « l'est » is the east; « quel est », « l'une est » are the verb.
        if (tokens[i].text == "est" && tokens[i - 1].text !in setOf("l", "le")) return false
        // « qui l'a ouverte »: « l' » is the object pronoun and « a » the verb, never the letter.
        if (tokens[i].text == "a" && tokens[i - 1].text == "l") return false
        if (tokens[i - 1].text in OBJECT_OR_ARTICLE && i >= 2 && tokens[i - 2].text in BEFORE_OBJECT && joinable(text, tokens, i - 2, 2)) {
            return false
        }
        // « en la prenant »: « la » is the object of the verb in -ant, not an article.
        if (tokens[i].text.endsWith("ant") && tokens[i - 1].text in OBJECT_OR_ARTICLE && i >= 2 && tokens[i - 2].text == "en" && joinable(text, tokens, i - 2, 2)) {
            return false
        }
        // « une bonne idée »: an adjective that goes before its noun is not the noun it is spelled like.
        if (tokens[i].text in ADJECTIVE_BEFORE_NOUN && i + 1 < tokens.size && joinable(text, tokens, i, 2)) {
            if (candidates(tokens[i + 1].text).any { !it.grammar && it.pos?.lowercase()?.let { p -> p.startsWith("nom") || p.startsWith("noun") } == true }) {
                return false
            }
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

        private val BY_LEVEL = compareBy<MarkWord>({ it.level }, { it.term.length })
        private val BY_FOLDED_THEN_LENGTH = Comparator<Pair<String, String>> { a, b ->
            val byFolded = a.first.compareTo(b.first)
            if (byFolded != 0) byFolded else a.second.length - b.second.length
        }

        /** What a capital may follow without being a name: the end of a sentence, an opening quotation mark or a dash. */
        private const val SENTENCE_OPENERS = "\n.!?…«“\"(—–-"

        /**
         * What [word] would be the regular plural or feminine of, and whether only an adjective takes that
         * ending: « bals » is « bal », « tribunaux » « tribunal », « côtelée » and « côtelées » « côtelé »,
         * « nietzschéennes » « nietzschéen ».
         */
        private fun uninflected(word: String): List<Pair<String, Boolean>> {
            if (word.length < 4) return emptyList()
            val singular = when {
                word.endsWith("aux") -> listOf(word.dropLast(3) + "al", word.dropLast(1))
                word.endsWith("eux") || word.endsWith("s") -> listOf(word.dropLast(1))
                else -> emptyList()
            }.filter { it.last() !in "sxz" }
            val masculine = (singular.filter { word.endsWith("s") } + word).flatMap { feminine ->
                FEMININE_ENDINGS.filter { feminine.endsWith(it.first) }.map { feminine.dropLast(it.first.length) + it.second }
            }
            return singular.map { it to false } + masculine.filter { it.length >= 3 }.map { it to true }
        }

        /**
         * The feminine endings [inflections] gives an adjective, back to the masculine. A bare « e » is
         * left out: « bone » is Latin and « chocolate » English, not feminines of « bon » and « chocolat ».
         */
        private val FEMININE_ENDINGS = listOf("euse" to "eux", "ive" to "if", "elle" to "el", "enne" to "en", "onne" to "on", "ère" to "er", "ée" to "é")

        /**
         * Words the decks don't have, spelled like a form of a verb they do have: « des tapas » is not
         * « tu tapas », « les frimas » not « tu frimas », and « Laure » is a name.
         */
        internal val NOT_CONJUGATED = setOf(
            "barbons", "bondons", "cachetons", "canna", "cannas", "chiasse", "chiasses", "coda", "complexions", "compromissions",
            "cordées", "damas", "dégueulassent", "déconnections", "excisions", "fada", "fadas", "fadasse", "fadasses", "fallue",
            "fana", "fanas", "filasse", "filasses", "fourchons", "frimas", "fumasse", "gaba", "goura", "graillons", "hardes",
            "lapons", "laure", "lavasse", "lavasses", "lias", "lévite", "lévites", "marinas", "mentie", "menties",
            "mousserons", "percherons", "pipas", "plue", "plues", "plâtras", "quadrillions", "ramas", "ratas", "revisse",
            "rétractions", "tablas", "tablée", "tablées", "tala", "talas", "tapas", "tara", "taras", "tigrons", "trias",
            "traînasse", "traînasses", "traînassent", "vernisse",
        )

        /**
         * Everyday words that a generated form would otherwise claim: « mais » is not the plural of
         * « mai », nor « dans » of « dan », « entre » is not « entrer », « sommes » here is « nous sommes ».
         */
        private val NEVER_GENERATED = setOf(
            "mais", "pars", "part", "sommes", "entre", "paris", "saurais", "saurait", "sauraient", "sauras",
            "fais", "faits", "dis", "dit", "dites", "lis", "lit", "vis", "vit", "sens", "sent", "sors", "sort",
            "est", "es", "été", "avions", "porte", "portes", "ferme", "marche", "place", "pense", "livre",
            "bois", "boit", "mouche", "tente", "sois", "soit", "voie", "voies", "vers", "fils", "peux",
            "pas", "plus", "tous", "toutes", "sous", "cours", "courses", "vacances", "mesure", "suis", "suit",
            "dans",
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
            "moi", "par", "bonne", "nouvelle", "nouvelles", "somme", "ferme", "droit", "présent", "général", "bas", "fins", "ton", "part", "avec", "pas", "personne", "tout", "avant", "pendant", "si",
            "mon", "sa", "ma", "ta", "mes", "tes", "ses", "entre", "sur", "sous", "devant", "derrière",
            "peu", "cesse",
        )
        /**
         * Adjectives in [NEEDS_DETERMINER] that are only the noun when no noun follows: « la bonne » is the
         * maid and « une nouvelle » is news, « la bonne date » and « une nouvelle voiture » are not.
         */
        /** « la plus belle », « les moins chers »: the comparative, never the noun « le plus ». */
        private val COMPARATIVES = setOf("plus", "moins")
        /** Words before which « le », « la », « l' », « les » is an object pronoun: « pour l'avoir fait ». */
        private val BEFORE_INFINITIVE = setOf("de", "d", "pour", "sans", "à", "par")
        private val AFTER_NE = setOf("pas", "plus", "jamais", "rien")
        private val NE = setOf("ne", "n")
        private val NEGATIONS = setOf("pas", "point", "rien", "plus", "jamais", "personne", "aucun", "aucune", "non", "ni")
        private const val PAS_DU_TOUT = "pas-du-tout"
        /** Stressed pronouns, which follow a preposition (« d'elle », « pour nous ») rather than come before a verb. */
        private val STRESSED = setOf("elle", "elles", "nous", "vous", "moi", "toi", "eux")
        private val BEFORE_STRESSED = setOf(
            "de", "d", "à", "pour", "avec", "chez", "sans", "sur", "sous", "par", "contre", "entre", "vers", "devant", "derrière",
            "selon", "envers", "après", "avant", "comme",
        )
        private val IL_ILS = setOf("il", "ils")
        /** Letters French only writes before an apostrophe as words (« m' », « l' », « s' »). */
        private val LONE_LETTERS = setOf("m", "l", "s", "t", "d", "n", "j", "c")
        /** Adjectives whose meaning is not the passive's: « vendu » (corrupt), « recherché » (prized), « étendu » (extensive), « résolu » (resolute, where « le problème est résolu » is solved). */
        private val OTHER_SENSE_ADJECTIVES = setOf("vendu", "arrêté", "recherché", "étendu", "suspendu", "paré", "éloigné", "résolu", "rompu")
        private val AUXILIARY_OTHER = setOf("avoir", "être", "ayant", "étant", "eu", "été")
        /** After a participle, words that start what it governs, so it is the verb: « le temps passé sur », « fondées sur la race ». */
        private val AFTER_VERBAL_PARTICIPLE = setOf(
            "à", "au", "aux", "sur", "dans", "de", "d", "du", "des", "en", "avec", "pour", "chez", "par", "contre", "vers", "sous", "entre",
            "depuis", "pendant", "le", "la", "l", "les", "un", "une",
        )
        /** The words after one of [OTHER_SENSE_ADJECTIVES] that show its own sense: « résolu à partir » is resolute, « éloigné d'ici » far. */
        private val OTHER_SENSE_BEFORE = mapOf("résolu" to setOf("à", "de", "d"), "éloigné" to setOf("de", "d"), "rompu" to setOf("à", "aux", "de", "d"))
        /** Forms of the verbs other than « être » that an adjective follows: « il resta étonné », « elle semble fatiguée ». */
        private val COPULAS = setOf(
            "reste", "restes", "restent", "restait", "restaient", "resta", "restèrent", "restera", "resteront", "resterait", "rester", "resté",
            "demeure", "demeurent", "demeurait", "demeuraient", "demeura", "demeurèrent", "demeurer",
            "semble", "semblent", "semblait", "semblaient", "sembla", "semblèrent", "semblerait", "sembler",
            "paraît", "paraissent", "paraissait", "paraissaient", "parut", "parurent", "paraître",
            "devient", "deviennent", "devenait", "devenaient", "devint", "devinrent", "deviendra", "devenir", "devenu", "devenue", "devenus", "devenues",
            // « elle se sentit perdue », « je me sens fatigué ».
            "sens", "sent", "sentent", "sentait", "sentaient", "sentit", "sentirent", "sentira", "sentirait", "sentir",
        )
        private val REFLEXIVE_BEFORE_ETRE = setOf("s", "se", "m", "me", "t", "te")
        /** Verbs whose compound tenses take « être », so « être » + participle is the verb: « elle est partie ». */
        private val ETRE_VERBS = setOf(
            "aller", "venir", "revenir", "devenir", "parvenir", "survenir", "intervenir", "advenir", "arriver", "partir", "repartir",
            "entrer", "rentrer", "sortir", "ressortir", "monter", "remonter", "descendre", "redescendre", "naître", "renaître",
            "mourir", "décéder", "tomber", "retomber", "rester", "retourner", "passer", "repasser", "apparaître",
        )
        private val ONE = setOf("un", "une")
        private val TIMES = setOf(
            "matin", "midi", "soir", "nuit", "jour", "journée", "semaine", "mois", "an", "année", "été", "automne", "hiver", "printemps",
            "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche",
        )
        /** What starts a verb's object: « critique le gouvernement », « relève ses manches ». Not « des », which also is « de les ». */
        private val OBJECT_AHEAD = setOf(
            "le", "la", "les", "un", "une", "ce", "cet", "cette", "ces", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses",
            "notre", "nos", "votre", "vos", "leur", "leurs",
        )
        /** What a glossary puts around a verb's dictionary form: « se faner », « s'aviser de », « consister en ». */
        private val DICTIONARY_FRAME = Regex("""^(se |s['’])|( (de|à|en|sur))$""")
        private val UN_UNE = setOf("un", "une")
        /** Nouns a number follows to name one of a series: « le chapitre neuf », « la page neuf ». */
        private val NUMBERED = setOf("page", "chapitre", "numéro", "article", "acte", "scène", "tome", "volume", "chambre", "salle", "quai", "ligne", "bus")
        /** The numbers that join « un » with « et »: « vingt et un », « soixante et une », « mille et une ». */
        private val TAKES_ET_UN = setOf("vingt", "trente", "quarante", "cinquante", "soixante", "cent", "mille")
        private val BRAND_NEW = setOf("tout", "flambant")
        private val NOTHING_NEW = setOf("rien", "quoi")
        /** Words a noun follows, never a conjugated verb: « de bois », « trois livres ». */
        private val NOUN_FOLLOWS = setOf(
            "de", "d", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "vingt", "cent", "mille",
            "plusieurs", "quelques",
        )
        /** « après l'avoir trempé », but « après le dîner », « après le lever du jour ». */
        private val PERFECT_AUX = setOf("avoir", "être")
        /** Verbs followed by an infinitive (« il veut le dire »), unlike « il a pris le pouvoir ». */
        private val BEFORE_OBJECT_INFINITIVE = setOf(
            "vouloir", "pouvoir", "devoir", "savoir", "aller", "venir", "falloir", "faire", "laisser",
            "aimer", "préférer", "oser", "espérer", "sembler", "croire", "penser",
        )
        /** Words in [NEEDS_DETERMINER] that are also the noun after these: « de droit », « d'autre part », « un petit somme ». */
        private val NOUN_AFTER = mapOf(
            "droit" to setOf("de", "d", "même"),
            "part" to setOf("autre"),
            "bas" to setOf("en"),
            "somme" to setOf("petit", "bon"),
            // « des cheveux d'or », « une bague en or »: gold. « Or, … » starting a clause is the linking word.
            "or" to setOf("de", "d", "en"),
            // « en été », « en car »: the season and the coach, never « été » the participle or « car » because.
            "été" to setOf("en"),
            "car" to setOf("en"),
            // « cinq sous la page »: coins, not « under ».
            "sous" to setOf("deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "vingt", "cent", "mille", "quelques"),
            // « sans cesse »: without a pause. « il cesse de parler » is the verb.
            "cesse" to setOf("sans"),
            // « un tout petit peu »: a little.
            "peu" to setOf("petit"),
        )
        private val ADJECTIVE_BEFORE_NOUN = setOf("bonne", "nouvelle", "nouvelles", "seconde")
        /**
         * Names spelled like a word in the decks. Written with a capital they are the name (« à Paris », « Mme
         * Forestier »), so a tap says it isn't in the word lists rather than opening « pari » or « forestier ».
         */
        private val NAMES = setOf(
            "paris", "bordeaux", "boston", "tours", "digne", "claire", "marc", "martin", "marie", "jean", "jeanne",
            "julien", "pierre", "rose", "roux", "forestier", "billot", "félicité", "passepartout", "états-unis", "lac-saint-jean", "palais-royal",
            "racine", "avenant", "charmant", "rageuse", "violette", "cabriole", "japon", "baptiste", "cana", "suez",
        )
        /** Verbs before which « bien que » is « bien » + « que »: « je sais bien que », « voulez-vous bien que ». */
        private val BIEN_QUE_VERBS = setOf(
            "savoir", "vouloir", "voir", "apercevoir", "sentir", "comprendre", "penser", "croire", "entendre", "remarquer", "deviner", "douter",
        )
        private val SENTENCE_END = Regex("[.;:!?]")
        /** Linking words that start a clause: « De plus, … » is « moreover », « rien de plus » is not. */
        private val CLAUSE_START = setOf("de plus", "de même", "que ce soit… ou…")
        /** Words that can't start an infinitive, so « avoir à ma situation » is not « avoir à + infinitif ». */
        private val NOT_AN_INFINITIVE = setOf(
            "à", "au", "aux", "de", "d", "du", "des", "le", "la", "l", "les", "un", "une",
            "mon", "ton", "son", "ma", "ta", "sa", "mes", "tes", "ses", "notre", "votre", "nos", "vos", "leurs",
            "ce", "cet", "cette", "ces",
        )
        /** Expressions that are something else before these words: « je te tiens au courant » is not « tenir à », « j'avoue qu'il » not the slang. */
        private val NOT_BEFORE = mapOf(
            "tenir à + infinitif / nom" to setOf("courant"),
            // « J'avoue qu'il… » is the verb « avouer » (I admit), not the slang « j'avoue » (true, fair point).
            "j'avoue" to setOf("que", "qu"),
            // « se mettre à genoux », « se mettre à table » are « à genoux » and the meal, not « start doing ».
            "se mettre à" to setOf("genoux", "table"),
        )
        /** Adjectives that are adverbs before a small word: « juste une remarque », « juste à l'heure ». */
        private val ADVERB_BEFORE_GRAMMAR = setOf("juste")
        /** What « vit » is followed by when it is « vivre »: « il vit à Paris », « elle vit seule ». */
        private val AFTER_LIVES = setOf(
            "à", "au", "aux", "en", "dans", "chez", "ici", "là", "seul", "seule", "simplement", "encore", "toujours", "loin", "près", "depuis",
        )
        /** After one of these, a definite article starts what « vit » saw: « il vit encore la mer », « il vit là le danger ». */
        private val ADVERBS_AFTER_LIVES = setOf("ici", "là", "encore", "toujours")
        private val DEFINITE_ARTICLES = setOf("le", "la", "l", "les")
        /** What starts the thing seen further on: « il vit dans ses yeux une grande peur », « vit dans l'ombre deux oreilles ». */
        private val SEEN_START = setOf(
            "un", "une", "quelque", "quelques", "plusieurs", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix",
        )
        /** After a preposition the words still say where or with whom: « elle vit à Paris avec une amie ». */
        private val PLACE_PREPOSITIONS = setOf(
            "à", "au", "aux", "de", "d", "du", "des", "dans", "en", "chez", "avec", "pour", "sur", "sous", "par", "vers", "depuis",
            "entre", "contre", "sans", "pendant", "parmi", "selon", "après", "avant", "dès", "jusqu", "malgré", "devant", "derrière",
        )
        /** Words that end the clause of « vit » or open another one. */
        private val CLAUSE_STARTERS = setOf("qui", "que", "qu", "et", "mais", "ou", "où", "quand", "si", "comme", "car", "dont", "lorsque", "lorsqu", "puis")
        /** An object right before « vit »: « il le vit en rêve », « elle nous vit dans le jardin ». */
        private val OBJECT_BEFORE_VERB = setOf("le", "la", "l", "les", "me", "m", "te", "t", "nous", "vous")
        /** Pronouns that come right before a verb: « elle aide », « je ne puis », « ça m'inquiète ». */
        private val BEFORE_VERB = setOf(
            "je", "j", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles",
            "ne", "n", "me", "m", "te", "t", "se", "s", "lui", "y",
        )
        /** Adverbs that can sit inside a compound tense: « elle était déjà arrivée », « il n'est pas parti ». */
        private val INSIDE_COMPOUND = setOf(
            "pas", "plus", "jamais", "déjà", "bien", "enfin", "toujours", "encore", "vraiment", "aussi", "tout", "presque",
            "point", "guère", "bientôt", "peu", "très", "tous", "toutes", "toute", "peut-être",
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
            "aucun", "aucune", "quelque", "quelques", "plusieurs",
        )
        /** Adjectives that go before their noun, so a determiner still counts across them. */
        private val PRENOMINAL = setOf(
            "bon", "bonne", "bons", "bonnes", "meilleur", "meilleure", "meilleurs", "meilleures", "petit", "petite", "petits", "petites",
            "grand", "grande", "grands", "grandes", "beau", "bel", "belle", "beaux", "belles", "nouveau", "nouvel", "nouvelle", "nouveaux",
            "vieux", "vieil", "vieille", "vieilles", "jeune", "jeunes", "joli", "jolie", "jolis", "jolies", "gros", "grosse", "grosses",
            "mauvais", "mauvaise", "mauvaises", "premier", "première", "premiers", "premières", "dernier", "dernière", "derniers", "dernières",
            "même", "mêmes", "seul", "seule", "seuls", "seules", "propre", "propres", "moindre", "moindres",
        )
        private val AND_OR = setOf("et", "ou")
        private val DEGREE = setOf("plus", "moins", "aussi", "si", "très", "trop", "assez", "tellement", "fort", "peu")
        private val PARTICIPLE_ENDING = Regex("""ée?s?$""")
        /** Verbs that follow an adjective used as a noun: « le premier est », « la seule vient ». */
        private val VERB_AFTER_NOMINAL = setOf("est", "a", "fait", "dit", "suit", "tient", "vient", "sent", "pense", "sort", "vit", "était", "avait")
        /** Verbs after « ce » that make it the pronoun: « ce sont », « ce doit être ». */
        private val CE_VERBS = setOf(
            "suis", "es", "est", "sommes", "êtes", "sont", "était", "étaient", "fut", "furent", "sera", "seront", "serait", "seraient",
            "soit", "soient", "doit", "devait", "devrait", "peut", "pouvait", "pourrait", "semble", "semblait",
        )
        /** Determiners that are also object pronouns, and what comes before them when they are pronouns. */
        private val OBJECT_OR_ARTICLE = setOf("le", "la", "l", "les", "leur")
        /** Pronouns that follow other pronouns (« il s'est », « je le lui ai »): never read as a verb. */
        private val PRONOUNS = BEFORE_VERB + OBJECT_OR_ARTICLE + setOf("y", "en", "lui", "leur")
        private val BEFORE_OBJECT = setOf(
            "je", "j", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ne", "n", "me", "m", "te", "t", "se", "s",
        )
        /** Words that drop their last vowel before another vowel, and take the apostrophe with them. */
        private val ELIDED = setOf("l", "d", "j", "m", "t", "s", "n", "c", "ç", "qu", "jusqu", "lorsqu", "puisqu", "quoiqu", "presqu")
        private val CONTRACTIONS = mapOf("du" to "de", "des" to "de", "au" to "à", "aux" to "à")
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
            "fusse", "fusses", "fût", "fussions", "fussiez", "fussent",
        )
        private val AVOIR_AUX = setOf(
            "ai", "as", "a", "avons", "avez", "ont",
            "avais", "avait", "avions", "aviez", "avaient",
            "eus", "eut", "eûmes", "eûtes", "eurent",
            "aurai", "auras", "aura", "aurons", "aurez", "auront",
            "aurais", "aurait", "aurions", "auriez", "auraient",
            "aie", "aies", "ait", "ayons", "ayez", "aient",
            "eusse", "eusses", "eût", "eussions", "eussiez", "eussent",
        )
        private val COMPOUND_AUX = ETRE_AUX + AVOIR_AUX
        private val ETRE_OTHER = setOf("être", "été", "étant", "sois", "soit", "soyons", "soyez", "soient", "serais", "serait", "seraient")
        /** « après être arrivée », « tout en étant fatiguée », « pour avoir dit », « ayant fini »: auxiliaries that aren't conjugated. */
        private val AVOIR_NOT_CONJUGATED = setOf("avoir", "ayant")
        private val AUX_NOT_CONJUGATED = AVOIR_NOT_CONJUGATED + setOf("être", "étant")
        /** Prefixes written with a hyphen that are no word of their own: « mi-temps », « lèse-majesté ». */
        private val HYPHEN_PREFIXES = setOf("mi", "lèse")
        private val MEME = setOf("même", "mêmes")
        /** Pronouns joined to a verb by a hyphen in an order or a question: « aide-moi », « dit-il », « visite-t-on ». */
        private val HYPHEN_PRONOUNS = setOf(
            "moi", "toi", "nous", "vous", "le", "la", "les", "lui", "leur", "y", "en", "t",
            "je", "tu", "il", "elle", "on", "ils", "elles", "ce",
        )
        private val SUBJECT_PRONOUNS = setOf("je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ce")
        /** Stressed pronouns that « même » follows as « -self »: « lui même », « nous même ». */
        private val SELF_PRONOUNS = setOf("moi", "toi", "soi", "lui", "elle", "nous", "vous", "eux", "elles")
        /** What follows « entre » when it is « entrer »: « il entre dans la salle », « entre au collège ». */
        private val ENTERS = setOf("dans", "au", "aux", "en", "chez")
        /** Prepositions an infinitive follows with no determiner: « sans souper », « pour dîner », « invité à dîner ». */
        private val INFINITIVE_AFTER = setOf("sans", "pour", "à")
        private val THAT = setOf("que", "qu")
        private val ARTICLES = setOf("le", "la", "l", "les", "un", "une")
        /** Object pronouns between « en » and a word in -ant: « en la prenant », « en lui parlant ». */
        private val GERUND_PRONOUNS = setOf("le", "la", "l", "les", "lui", "leur", "me", "m", "te", "t", "se", "s", "nous", "vous", "y", "en")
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

        private fun MarkWord.isNumber(): Boolean = !grammar && pos == PartOfSpeech.Numeral.french
        private fun MarkWord.isAdverb(): Boolean = !grammar && pos.orEmpty().lowercase().startsWith("adverb")
        private fun MarkWord.isAdjective(): Boolean = !grammar && pos.orEmpty().lowercase().startsWith("adj")
        private fun MarkWord.isNoun(): Boolean = !grammar && pos.orEmpty().lowercase().let { it.startsWith("nom") || it.startsWith("noun") }

        /** The verb card itself, not a conjugated form: « pour le manger ». */
        private fun MarkWord.isInfinitive(text: String): Boolean = isVerb() && REFLEXIVE.replace(term.lowercase(), "").trim() == text

        /** Whether [text] is this verb's past participle, agreed or not: « partie », « faits ». */
        private fun MarkWord.hasParticiple(text: String): Boolean {
            if (!isVerb()) return false
            val lemma = REFLEXIVE.replace(term.lowercase(), "").trim()
            if (lemma.isEmpty() || ' ' in lemma) return false
            val pp = FrenchConjugator.pastParticiple(lemma) ?: return false
            return matchesParticiple(text, pp)
        }

        /** Whether [text] is also this verb's present: the participles in -t of « faire », « écrire », « cuire ». */
        private fun MarkWord.isPresentToo(text: String): Boolean {
            val lemma = REFLEXIVE.replace(term.lowercase(), "").trim()
            // « ouvert », « découvert », « offert »: the -rir verbs say « ouvre », « offre ».
            return text == FrenchConjugator.pastParticiple(lemma) && text.endsWith("t") && !lemma.endsWith("rir")
        }

        private fun matchesParticiple(token: String, pp: String): Boolean {
            if (token == pp) return true
            if (token == "${pp}e" || token == "${pp}es") return true
            if (!pp.endsWith("s") && !pp.endsWith("x") && token == "${pp}s") return true
            return false
        }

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
            // « une fois que » keeps its « une »: « la dernière fois que » is not « once ».
            if (!plain.endsWith(" que")) ARTICLE.replace(plain, "").takeIf { it != plain && it.isNotBlank() }?.let { forms += it }
            // « se mettre à » keeps its « se »: « mettre au net » is not « to start ». The conjugated forms are
            // looked up with their pronoun (see conjugatedExpression).
            REFLEXIVE.replace(plain, "").takeIf { it != plain && it.isNotBlank() && ' ' !in it.trim() }?.let { forms += it }
            return forms
        }

        /** Pairs whose second half is used alone with the same meaning: « D'autre part, … ». */
        private val BOTH_HALVES = setOf("d'une part… d'autre part")
        private val NOTATION = Regex("""[()+/…]|\bqqn\b|\bqqch\b""")
        private val BRACKET = Regex("""\(([^)]*)\)""")
        private val NOT_SPOKEN = Regex("[+,…]")
        private val PLACEHOLDER = Regex("""\b(?:qqn|qqch|infinitif|subjonctif|conditionnel|indicatif|nom|adjectif)\b""")

        /**
         * What a card written in dictionary notation looks like in a sentence: alternatives split on
         * « / », a grammar note after « + » dropped, optional words in brackets taken or left, « (e) »
         * dropped. Only forms of two words or more count, so « tu / vous » or « faillir + infinitif »
         * never claim « tu » or « faillir » from the word cards.
         */
        private fun notationForms(term: String): List<String> {
            val out = LinkedHashSet<String>()
            for (alt in term.split(AnswerChecker.SLASH)) {
                var t = alt.substringBefore(" +").trim()
                if (t.contains("(") && !t.contains(")")) t = t.substringBefore("(")
                val candidates = listOf(
                    BRACKET.replace(t, " "),
                    BRACKET.replace(t) { m -> if (m.groupValues[1].contains(NOT_SPOKEN)) " " else m.groupValues[1] },
                ).flatMap { c -> if (alt in BOTH_HALVES) c.split("…") else listOf(c.substringBefore("…")) }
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
                for (c in tokens[k].end until tokens[k + 1].start) {
                    val ch = text[c]
                    if (!ch.isWhitespace() && ch != '\'' && ch != '’') return false
                }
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

/** [text] with « œ » and « æ » spelled out, as a keyboard without them types them. */
private fun unligatured(text: String): String = text.lowercase().replace("œ", "oe").replace("æ", "ae")
