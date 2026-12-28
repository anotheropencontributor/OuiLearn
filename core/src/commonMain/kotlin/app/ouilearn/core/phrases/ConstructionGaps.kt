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

package app.ouilearn.core.phrases

import app.ouilearn.core.text.FrenchConjugator

/**
 * Finds a construction in its own example when the word marker can't: « J'ai failli rater mon
 * train » for faillir + infinitif, « Je ne bois jamais de café » for ne… jamais. The fixed words of
 * the construction are matched in order, a verb in any of its forms, with a word or two allowed
 * between them (« n'ai pas pu m'empêcher »). Notation such as « + infinitif » is not part of the gap.
 * A gap that would cross a comma, take the whole sentence or hold more than one word of the
 * sentence's own is not cut. Constructions whose words come in another order in the sentence
 * (« Personne n'est venu ») are left without a gap there.
 */
internal object ConstructionGaps {
    /** Where the construction [term] is in [sentence], or null. */
    fun find(term: String, sentence: String): IntRange? {
        val pattern = pattern(term) ?: return null
        val words = TOKEN.findAll(sentence).map { Word(it.range.first, it.range.last + 1, it.value.lowercase().replace('’', '\'')) }.toList()
        if (words.isEmpty()) return null
        for (variant in variants(pattern)) {
            for (first in words.indices) {
                val hit = match(variant, words, first, 0) ?: continue
                val start = words[first].start
                val end = words[hit].end
                val span = sentence.substring(start, end)
                if (span.any { it in STOPS }) continue
                if (hit - first + 1 == words.size) continue
                // One word of the sentence's own inside the gap is fine (« ne bois jamais »); more
                // and the gap asks for the sentence rather than the construction (« ai vingt-cinq ans »).
                if (hit - first + 1 - variant.size > 1) continue
                // « Si » alone gives nothing to think about: the choices all start differently.
                if (hit == first && words[first].text.trimEnd('\'') in FUNCTION_WORDS) continue
                return start until end
            }
        }
        return null
    }

    private data class Word(val start: Int, val end: Int, val text: String)

    /** One fixed word: the spellings it may take, and how many words may come before it. */
    private data class Part(val forms: Set<String>, val skip: Int, val verb: Boolean = false)

    private fun match(parts: List<Part>, words: List<Word>, at: Int, index: Int): Int? {
        val part = parts[index]
        if (at >= words.size || words[at].text !in part.forms) return null
        if (index == parts.lastIndex) return at
        val next = parts[index + 1]
        for (gap in 0..next.skip) {
            val found = match(parts, words, at + 1 + gap, index + 1)
            if (found != null) return found
        }
        return null
    }

    /** The order in the term, and for « ne pas + verb » the order of a simple tense: « ne manquez pas ». */
    private fun variants(parts: List<Part>): List<List<Part>> {
        val pas = parts.indexOfFirst { "pas" in it.forms }
        if (pas < 1 || pas + 1 >= parts.size || !parts[pas + 1].verb) return listOf(parts)
        val swapped = parts.toMutableList()
        swapped[pas] = parts[pas + 1].copy(skip = 0)
        swapped[pas + 1] = parts[pas].copy(skip = 0)
        return listOf(parts, swapped)
    }

    private fun pattern(term: String): List<Part>? {
        val cleaned = term.replace(BRACKETS, " ").replace("…", " … ").replace(",", " ")
        val raw = cleaned.split(' ').filter { it.isNotBlank() }
        val parts = mutableListOf<Part>()
        var skip = 0
        var afterWord = false
        var verbAllowed = true
        var i = 0
        while (i < raw.size) {
            val token = raw[i].lowercase().replace('’', '\'')
            when {
                token == "…" || token == "+" -> { skip = WIDE; afterWord = false }
                token == "/" -> {
                    // « aucun / aucune »: another spelling of the word before; « infinitif / nom »: notation.
                    val alternative = raw.getOrNull(i + 1)?.lowercase()
                    if (alternative != null && alternative !in NOTATION && afterWord) {
                        val last = parts.removeAt(parts.lastIndex)
                        parts += last.copy(forms = last.forms + alternative)
                    }
                    i++
                }
                token == "participe" && raw.getOrNull(i + 1) == "présent" -> {
                    parts += Part(PRESENT_PARTICIPLE, skip)
                    skip = NEAR
                    afterWord = false
                    i++
                }
                token in NOTATION -> {
                    // « en vouloir (à qqn) » is « tu m'en veux »: the person is often a pronoun before
                    // the verb, so the « à » that brings it in is not part of the gap.
                    if (token == "qqn" && afterWord && parts.size > 1 && "à" in parts.last().forms) parts.removeAt(parts.lastIndex)
                    skip = WIDE
                    afterWord = false
                }
                // « félicitations ! », « ça te dit ? »: the mark is not a word of the phrase.
                token.none { it.isLetter() } -> Unit
                else -> {
                    for (piece in elided(token)) {
                        val verb = verbAllowed && piece !in FUNCTION_WORDS
                        val forms = if (verb) verbForms(piece) else null
                        parts += Part(forms ?: spellings(piece), skip, verb = forms != null)
                        if (forms != null) verbAllowed = false
                        // A reflexive pronoun is always followed by its verb.
                        if (piece == "se") verbAllowed = true
                        skip = NEAR
                    }
                    afterWord = true
                }
            }
            i++
        }
        if (parts.isEmpty() || parts.none { it.forms !== PRESENT_PARTICIPLE }) return null
        return parts.mapIndexed { n, p -> if (n == 0) p.copy(skip = 0) else p }
    }

    /** « s'habituer » is two words in a sentence: « s' » and « habituer ». */
    private fun elided(token: String): List<String> {
        val cut = token.indexOf('\'')
        if (cut < 0 || cut == token.lastIndex) return listOf(token.trimEnd('\''))
        val head = token.substring(0, cut)
        return listOf(ELIDED[head] ?: head, token.substring(cut + 1))
    }

    private fun spellings(word: String): Set<String> = when (word) {
        "se" -> setOf("se", "s'", "me", "m'", "te", "t'", "nous", "vous")
        "soi" -> setOf("soi", "moi", "toi", "lui", "elle", "nous", "vous", "eux", "elles")
        // « rater son train » is « j'ai raté mon train », « trier ses déchets » is « on trie les déchets ».
        "son" -> setOf("son", "mon", "ton", "notre", "votre", "leur", "le", "l'")
        "sa" -> setOf("sa", "ma", "ta", "notre", "votre", "leur", "la", "l'")
        "ses" -> setOf("ses", "mes", "tes", "nos", "vos", "leurs", "les")
        // « passer un examen » is « je passe mon examen », « remplir un formulaire » is « remplissez ce formulaire ».
        "un" -> setOf("un", "le", "l'", "mon", "ton", "son", "notre", "votre", "leur", "ce", "cet")
        "une" -> setOf("une", "la", "l'", "ma", "ta", "sa", "notre", "votre", "leur", "cette")
        // « c'est sympa » is « c'était sympa », « il est temps de » is « il était temps de ».
        "est" -> setOf("est", "était", "sera", "serait")
        else -> setOfNotNull(
            word, ELISION[word],
            // « quoiqu'il », « lorsqu'on », « puisqu'elle ».
            if (word.length > 3 && word.endsWith("que")) word.dropLast(1) + "'" else null,
        ) + if (word.length > 3 && word !in FUNCTION_WORDS) setOf(word + "e", word + "s", word + "es") else emptySet()
    }

    /** Every written form of a verb, or null when [word] isn't one the conjugator knows. */
    private fun verbForms(word: String): Set<String>? {
        if (!VERB_ENDING.containsMatchIn(word)) return null
        val verb = FrenchConjugator.conjugate(word) ?: return participles(word)
        val forms = HashSet<String>()
        forms += word
        forms += verb.presentParticiple
        val participle = verb.pastParticiple
        if (participle.isNotEmpty()) forms += listOf(participle, participle + "e", participle + "s", participle + "es")
        verb.tenses.values.flatten().forEach { line -> line.form.split(' ').lastOrNull()?.takeIf { it.isNotBlank() }?.let { forms += it.lowercase().replace('’', '\'') } }
        return forms
    }

    /**
     * The infinitive and the past participle of a verb the conjugator leaves out (« ouïr »,
     * « ouï »): enough for the compound tenses these constructions are mostly used in.
     */
    private fun participles(word: String): Set<String>? {
        val stem = word.dropLast(2)
        val participle = when {
            word.endsWith("er") -> stem + "é"
            word.endsWith("ir") -> stem + "i"
            else -> return null
        }
        return setOf(word, participle, participle + "e", participle + "s", participle + "es")
    }

    private const val NEAR = 2
    private const val WIDE = 2
    private val TOKEN = Regex("""\p{L}+['’]?""")
    private val BRACKETS = Regex("""\([^)]*\)""")
    private val VERB_ENDING = Regex("(er|ir|re|oir)$")
    private const val STOPS = ",;:.!?«»"
    private val PRESENT_PARTICIPLE: Set<String> = object : AbstractSet<String>() {
        override val size: Int get() = 0
        override fun iterator(): Iterator<String> = emptyList<String>().iterator()
        override fun contains(element: String): Boolean = element.length > 3 && element.endsWith("ant")
    }
    private val NOTATION = setOf(
        "infinitif", "nom", "adjectif", "subjonctif", "conditionnel", "imparfait", "indicatif",
        "qqn", "qqch", "gérondif", "participe", "passé", "présent", "proposition",
    )
    private val FUNCTION_WORDS = setOf("ne", "pas", "se", "en", "si", "plus", "aussi", "trop", "assez", "pour", "de", "à", "le", "la", "les", "ta", "je", "tu", "vous")
    private val ELIDED = mapOf("s" to "se", "n" to "ne", "qu" to "que", "d" to "de", "j" to "je", "l" to "le", "c" to "ce")
    private val ELISION = mapOf("se" to "s'", "ne" to "n'", "que" to "qu'", "de" to "d'", "je" to "j'", "le" to "l'", "la" to "l'", "si" to "s'", "me" to "m'", "te" to "t'", "ce" to "c'")
}
