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
import kotlin.concurrent.Volatile

/** Finds words by what someone types in a search box: a form, the start of one, or a few words in a row, which [find] reads. */
internal class WordLookup(private val words: WordIndex, private val find: (String) -> List<TextWord>) {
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
        words.eachSpelling(::addKey)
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
        val grammarOnly = words.onlyGrammar()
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

    /** Builds both indexes now: see [WordMarker.prepareLookup]. */
    fun prepare() {
        val _ = foldedKeys.value
        val _ = sortedFormKeys.value
    }

    /** See [WordMarker.withApostrophes]. */
    fun withApostrophes(query: String): String? {
        fun isWord(text: String) = words.candidates(text).isNotEmpty() || text in words.grammar || text in foldedKeys.value
        val written = WITHOUT_APOSTROPHE.replace(query.lowercase()) { word ->
            val (start, rest) = word.destructured
            if (!isWord(word.value) && isWord(rest)) "$start'$rest" else word.value
        }
        return written.takeIf { it != query.lowercase() }
    }

    /** What [query] can mean: see [WordMarker.lookup]. */
    fun matches(query: String, suggestions: Boolean = true, strictAccents: Boolean = false): LookupMatches {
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
            words.candidates(raw).forEach { addCandidate(it, raw) }
            val folded = AnswerChecker.normalize(raw, accents = false)
            if (folded == raw || (entries.isEmpty() && grammarHits.isEmpty())) {
                if (folded != raw && allowed(folded, raw)) {
                    words.candidates(folded).forEach { addCandidate(it, raw) }
                }
                foldedKeys.value[folded]?.forEach { accented ->
                    if (allowed(accented, raw)) words.candidates(accented).forEach { addCandidate(it, raw) }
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
            // « Far » in "far-fetched" is a word of what was typed, not the word itself.
            val inParts = '-' in raw && entries.isEmpty()
            if (inParts) {
                for (part in raw.split('-')) {
                    if (part.isNotEmpty() && part != "t") {
                        val partHits = words.candidates(part)
                        if (partHits.isNotEmpty()) {
                            partHits.forEach { addCandidate(it, part) }
                        } else {
                            val foldedPart = AnswerChecker.normalize(part, accents = false)
                            val foldedHits = foldedKeys.value[foldedPart].orEmpty().filter { allowed(it, part) }.flatMap { words.candidates(it) }
                            foldedHits.sortedBy { !it.isVerb() }.forEach { addCandidate(it, part) }
                        }
                    }
                }
            }
            return LookupMatches(entries.values.toList(), grammarHits.values.toList(), singleWord = !inParts, partial = partial)
        }

        // Multi-word query: resolve expressions, elisions (« j'ai ») and conjugated phrases via find().
        val found = find(query)
        val exactGrammar = words.grammar[tokens.joinToString(" ") { it.text }]
        if (exactGrammar != null) addCandidate(exactGrammar, query.trim())
        val isEnglish = isEnglish(tokens.map { it.text })
        for (tw in found) {
            // The "a" of "a cup of tea" is no form of « avoir », nor the "m" of "I'm" « me ».
            if (isEnglish && (tw.text.length == 1 || tw.text.lowercase() in SMALL_ENGLISH)) continue
            val w = tw.word
            if (w != null) {
                // An expression as it was typed, with its apostrophes: « s'est cassé la tête ».
                addCandidate(w, if (' ' in tw.text) query.substring(tw.start, tw.end).lowercase() else tw.text)
            } else {
                val folded = AnswerChecker.normalize(tw.text, accents = false)
                // "The" before a word is English, and « thé » when a French word comes before it: « un the ».
                if (folded in ENGLISH_IN_PHRASES && FRENCH_BEFORE.find(query.substring(0, tw.start)) == null) continue
                foldedKeys.value[folded]?.forEach { accented ->
                    if (!allowed(accented, tw.text)) return@forEach
                    words.candidates(accented).firstOrNull { !it.grammar }?.let { addCandidate(it, tw.text) }
                }
            }
        }
        return LookupMatches(entries.values.toList(), grammarHits.values.toList())
    }

    /**
     * Whether [words] are English for their small words too. Not with a French word such as « il », nor after « on a » while
     * the next word is being typed: « on a in » is on its way to « on a invité ».
     */
    private fun isEnglish(words: List<String>): Boolean =
        words.any { it in ONLY_ENGLISH } && words.none { it in ONLY_FRENCH } && !(words.size == 3 && words[0] == "on" && words[1] == "a")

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
                for (w in words.candidates(raw)) {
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

    private companion object {
        /** A word that may start with « l' », « qu' », or the like, typed as one: « lhomme », « quil ». Not "my" and "man" as « m'y » and « m'an ». */
        private val WITHOUT_APOSTROPHE = Regex("(?<![\\p{L}'’-])(qu|[cdjlmnst])(ai|il|on|(?=[aeiouyhàâéèêëîïôœ])[\\p{L}-]{3,})(?![\\p{L}'’-])")

        /** Everyday English that reads as a French word without its accent, « thé » or « bé » (from « bouche bée »). */
        private val ENGLISH_IN_PHRASES = setOf("the", "be")
        private val FRENCH_BEFORE = Regex("(?<!\\p{L})(?:un|le|du|de|au|mon|ton|son|ce|ces|des|les|mes|petit|bon) $", RegexOption.IGNORE_CASE)

        /** Everyday English words that no French text has: with one of them, what was typed is English. */
        private val ONLY_ENGLISH = setOf(
            "i", "the", "of", "and", "is", "are", "was", "were", "it", "it's", "at", "my", "your", "his", "her", "our", "their", "this", "that",
            "he", "she", "we", "you", "they", "with", "for", "from", "upon", "to", "by", "in", "not", "well", "soon", "how", "what", "where", "when",
        )
        /** Small French words that no English phrase has. « Il me for » is on its way to « il me force ». */
        private val ONLY_FRENCH = setOf("je", "tu", "il", "elle", "ils", "elles", "nous", "vous", "ça", "une", "le", "les", "du", "des")
        /** Small English words that are French ones too, « a », « on », and « as », or are without their accent, « hé » and « hâve ». */
        private val SMALL_ENGLISH = setOf("a", "an", "as", "on", "or", "he", "have", "if", "but", "are", "do", "don")

        private val BY_FOLDED_THEN_LENGTH = Comparator<Pair<String, String>> { a, b ->
            val byFolded = a.first.compareTo(b.first)
            if (byFolded != 0) byFolded else a.second.length - b.second.length
        }
    }
}

/** [text] with « œ » and « æ » spelled out, as a keyboard without them types them. */
private fun unligatured(text: String): String = text.lowercase().replace("œ", "oe").replace("æ", "ae")
