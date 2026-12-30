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

import app.ouilearn.core.answer.ReformSpelling

/**
 * Every spelling the word finder knows and the words it can stand for: the cards, the grammar words,
 * the forms from Lexique, and the forms worked out where Lexique has none.
 */
internal class WordIndex(
    words: List<MarkWord>,
    private val forms: WordForms?,
    grammar: List<Pair<String, MarkWord>>,
    /** Whether a word found nowhere is looked for as the 1990 reform writes it, or as it was written before. */
    private val otherSpellings: Boolean = true,
) {
    private val index = HashMap<String, MutableList<MarkWord>>()
    /** In the order of `deck/grammar.json`, which puts « tu » before « te ». */
    val grammar = LinkedHashMap<String, MarkWord>()
    val byId = HashMap<String, MarkWord>()
    private val conjugated = HashMap<String, List<MarkWord>>()

    /** How many words the longest expression has. */
    val longest: Int

    /**
     * The last words of the expressions, also elided (« qu' ») or contracted (« du »), so a slice of text
     * that ends in none of them is no expression.
     */
    private val expressionEnds: Set<String>

    init {
        words.forEach { byId[it.id] = it }
        val (regional, general) = words.partition { it.regional }
        add(general)
        add(regional)
        // « À coup de » opens « à coups de », unless it is already a card of its own.
        for (word in general + regional) {
            if (word.otherForms.isEmpty() || (' ' !in word.term && '-' !in word.term)) continue
            for (form in word.otherForms.flatMap(::dictionaryForms).mapNotNull { key(it) }) if (form !in index) put(form, word)
        }
        for ((spelling, id) in PLACES_WRITTEN_OTHERWISE) {
            val word = byId[id] ?: continue
            key(spelling)?.let { if (it !in index) put(it, word) }
        }
        for ((spelling, word) in grammar) {
            val k = key(spelling, keepElided = true) ?: continue
            if (k !in this.grammar) this.grammar[k] = word
        }
        conjugate(general.sortedWith(BY_LEVEL) + regional.sortedWith(BY_LEVEL))
        longest = (index.keys + this.grammar.keys).maxOfOrNull { it.count { c -> c == ' ' } + 1 } ?: 1
        expressionEnds = HashSet<String>().apply {
            for (key in index.keys + this@WordIndex.grammar.keys) {
                val last = key.substringAfterLast(' ', "")
                if (last.isEmpty() || !add(last)) continue
                if (last.endsWith("e")) add(last.dropLast(1))
                CONTRACTIONS.forEach { (contracted, plain) -> if (plain == last) add(contracted) }
            }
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
        // After every card's own words, and never over them.
        for (word in sorted) {
            if (' ' !in word.term) continue
            val own = dictionaryForms(word.term).mapNotNull { key(it) }
            for (form in constructionForms(word.term, own)) if (form !in index) put(form, word)
            // « S'il te plait », « boite de nuit », as the 1990 reform writes them.
            for (form in own.mapNotNull(ReformSpelling::other)) if (form !in index) put(form, word)
        }
        val listed = forms?.ids.orEmpty()
        for (word in sorted) {
            if (word.isNoun() && ' ' in word.term) {
                // Without the article of a learner's own card: « le pneu d'hiver » is « pneus d'hiver » too.
                for (term in dictionaryForms(word.term) + word.feminine) {
                    if (!ARTICLE.containsMatchIn(term)) compoundForms(tokens(term).map { it.text }).forEach { put(it, word) }
                }
                continue
            }
            // « Des plats faits maison », « des tartes faites maison ». « Bleu marine » has no feminine, and never changes.
            if (word.isAdjective() && ' ' in word.term && word.feminine.isNotEmpty()) {
                for (term in listOf(word.term) + word.feminine) agreeingForms(tokens(term).map { it.text }).forEach { put(it, word) }
                continue
            }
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

    fun eachSpelling(action: (String) -> Unit) {
        forms?.forms?.keys?.forEach(action)
        index.keys.forEach(action)
        grammar.keys.forEach(action)
        conjugated.keys.forEach(action)
    }

    /** The spellings of grammar words that no deck word shares. */
    fun onlyGrammar(): Set<String> = grammar.keys - index.keys - forms?.forms?.keys.orEmpty() - conjugated.keys

    /** The words [text] can stand for, most likely first. */
    fun candidates(text: String, otherSpelling: Boolean = true): List<MarkWord> {
        val list = listed(text)
        workedOut(text, list).forEach { if (it !in list) list += it }
        // « weekend », « connaitre », « ognon » as the 1990 reform writes them, and « base-ball » for the card « baseball ».
        if (list.isEmpty() && otherSpelling && otherSpellings) {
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
    fun listed(text: String): MutableList<MarkWord> {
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
    fun workedOut(text: String, listed: List<MarkWord>): List<MarkWord> {
        val verbs = conjugated[text].orEmpty()
        if (listed.isNotEmpty() || text in NOT_CONJUGATED || text in NEVER_GENERATED) return verbs
        val list = ArrayList<MarkWord>(2)
        for ((base, adjective) in uninflected(text)) {
            listed(base).forEach { if ((it.isAdjective() || (!adjective && it.isNoun())) && it !in list) list += it }
        }
        return list + verbs
    }

    /** The expression written [key], with « du » or « aux » at its end read as « de » or « à » too. */
    fun lookupExpression(key: String): MarkWord? =
        exactExpression(key) ?: contracted(key)?.let(::exactExpression)

    fun exactExpression(key: String): MarkWord? =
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

    fun endsAnExpression(last: String): Boolean = last in expressionEnds

    /** The infinitives [token] can be a form of, without [token] itself unless [includeSelf] is set. */
    fun verbLemmas(token: String, includeSelf: Boolean = false): List<String> =
        candidates(token)
            .filter { it.isVerb() }
            .map { it.infinitive() }
            .filter { it.isNotEmpty() && (includeSelf || it != token) && ' ' !in it }
            .distinct()

    private companion object {
        /** The islands and the rock that these places are named after, abbreviations, a capital with no accent, and hyphens left out. */
        val PLACES_WRITTEN_OTHERWISE = mapOf(
            "îles de la Madeleine" to "tp-iles-de-la-madeleine",
            "mont Saint-Michel" to "tp-mont-saint-michel",
            "St-Laurent" to "tp-saint-laurent",
            "St-Malo" to "tp-saint-malo",
            "Mont Saint Michel" to "tp-mont-saint-michel",
            "Champs-Elysées" to "tp-champs-elysees",
            "Champs Élysées" to "tp-champs-elysees",
            "Champs Elysées" to "tp-champs-elysees",
        )
        val BY_LEVEL = compareBy<MarkWord>({ it.level }, { it.term.length })
        val CONTRACTIONS = mapOf("du" to "de", "des" to "de", "au" to "à", "aux" to "à")
    }
}
