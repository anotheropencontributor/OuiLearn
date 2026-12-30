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

internal val REFLEXIVE = Regex("""^(?:se\s+|s['’]\s*)""", RegexOption.IGNORE_CASE)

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
internal val NEVER_GENERATED = setOf(
    "mais", "pars", "part", "sommes", "entre", "paris", "saurais", "saurait", "sauraient", "sauras",
    "fais", "faits", "dis", "dit", "dites", "lis", "lit", "vis", "vit", "sens", "sent", "sors", "sort",
    "est", "es", "été", "avions", "porte", "portes", "ferme", "marche", "place", "pense", "livre",
    "bois", "boit", "mouche", "tente", "sois", "soit", "voie", "voies", "vers", "fils", "peux",
    "pas", "plus", "tous", "toutes", "sous", "cours", "courses", "vacances", "mesure", "suis", "suit",
    "dans",
    // The vineyards of Lavaux, in Switzerland, are no plural of Laval.
    "lavaux",
)

// A whole word followed by a space, or an elided one: « le chat », « l'eau », never the « la » of « lame ».
internal val ARTICLE = Regex("""^(?:(?:le|la|les|un|une|des)\s+|l['’]\s*)""", RegexOption.IGNORE_CASE)

/**
 * The feminine endings [inflections] gives an adjective, back to the masculine. A bare « e » is
 * left out: « bone » is Latin and « chocolate » English, not feminines of « bon » and « chocolat ».
 */
private val FEMININE_ENDINGS = listOf("euse" to "eux", "ive" to "if", "elle" to "el", "enne" to "en", "onne" to "on", "ère" to "er", "ée" to "é")

/** Pairs whose second half is used alone with the same meaning: « D'autre part, … ». */
private val BOTH_HALVES = setOf("d'une part… d'autre part")

/** « Plus souvent » is only more often, « un autre jour » another day, and « ces jours » no day to come. */
private val KEEPS_ITS_ARTICLE = setOf("le plus souvent", "l'autre jour", "un de ces jours")
private val NOTATION = Regex("""[()+/…]|\bqqn\b|\bqqch\b""")
private val BRACKET = Regex("""\(([^)]*)\)""")
private val NOT_SPOKEN = Regex("[+,…]")
private val PLACEHOLDER = Regex("""\b(?:qqn|qqch|infinitif|subjonctif|conditionnel|indicatif|nom|adjectif)\b""")

/** How [term] is filed: its words in lower case with a space between them, or null when nothing is left to find it by. */
internal fun key(term: String, keepElided: Boolean = false): String? {
    val words = tokens(term).map { it.text }
    if (words.isEmpty() || (!keepElided && words.size == 1 && words[0] in ELIDED)) return null
    return words.joinToString(" ")
}

/** The term as written, and without a leading article or reflexive pronoun. */
internal fun dictionaryForms(term: String): List<String> {
    // « enchanté(e) » is « enchanté » or « enchantée ».
    if ("(e)" in term) return dictionaryForms(term.replace("(e)", "")) + dictionaryForms(term.replace("(e)", "e"))
    val plain = term.trim()
    if (NOTATION.containsMatchIn(plain)) return notationForms(plain)
    val forms = mutableListOf(plain)
    // « une fois que » keeps its « une »: « la dernière fois que » is not « once ».
    if (!plain.endsWith(" que") && plain !in KEEPS_ITS_ARTICLE) ARTICLE.replace(plain, "").takeIf { it != plain && it.isNotBlank() }?.let { forms += it }
    // « se mettre à » keeps its « se »: « mettre au net » is not « to start ». The conjugated forms are
    // looked up with their pronoun (see Expressions).
    REFLEXIVE.replace(plain, "").takeIf { it != plain && it.isNotBlank() && ' ' !in it.trim() }?.let { forms += it }
    return forms
}

/**
 * What a card written in dictionary notation looks like in a sentence: alternatives split on
 * « / », a grammar note after « + » dropped, optional words in brackets taken or left, « (e) »
 * dropped. Only forms of two words or more count, so « tu / vous » or « faillir + infinitif »
 * never claim « tu » or « faillir » from the word cards.
 */
private fun notationForms(term: String): List<String> {
    val out = LinkedHashSet<String>()
    val alternatives = term.split(AnswerChecker.SLASH)
    for ((a, alt) in alternatives.withIndex()) {
        var t = alt.substringBefore(" +").trim()
        if (t.contains("(") && !t.contains(")")) t = t.substringBefore("(")
        val candidates = listOf(
            BRACKET.replace(t, " "),
            BRACKET.replace(t) { m -> if (m.groupValues[1].contains(NOT_SPOKEN)) " " else m.groupValues[1] },
        ).flatMap { c -> if (alt in BOTH_HALVES) c.split("…") else listOf(c.substringBefore("…")) }
        for (candidate in candidates) {
            // « casser les pieds à qqn » is « me casse les pieds » too, but « en vouloir » without « à » is to want some.
            val c = candidate.trim().removeSuffix(" qqn")
            if (c != candidate.trim() && c.endsWith(" à")) tokens(c).dropLast(1).takeIf { it.size > 2 }?.let { rest -> out += rest.joinToString(" ") { it.text } }
            if (PLACEHOLDER.containsMatchIn(c)) continue
            val words = tokens(c).map { it.text }
            if (words.size >= 2) out += words.joinToString(" ")
        }
        // « le fait de + infinitif / que + subjonctif » is « le fait que » too, and « faire en sorte que / de » both.
        val link = alt.substringBefore(" +").trim()
        val before = alternatives.getOrNull(a - 1) ?: continue
        val previous = before.substringBefore(" +").trim()
        // « il vaut mieux + infinitif / que + subjonctif » is « il vaut mieux que » too.
        if (link == "que" && "+ infinitif" in before && !previous.endsWith(" de")) key(previous)?.let { out += "$it que" }
        val other = when (link) { "que" -> " de"; "de" -> " que"; else -> continue }
        if (previous.endsWith(other)) key(previous.removeSuffix(other))?.let { out += "$it $link" }
    }
    return out.toList()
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

/**
 * A noun of several [words] and the other ways it is written. What comes before a preposition takes the
 * plural (« pommes de terre », « animaux de compagnie », « centres commerciaux ») or loses it (« un réseau
 * social »). Often only the first word changes (« appareils photo », « un petit pois »), and a noun after
 * « de » is written both ways (« boucles d'oreilles », « agence de voyage », « salle de bain »).
 */
internal fun compoundForms(words: List<String>): List<String> {
    if (words.size < 2) return emptyList()
    val head = words.indexOfFirst { it in COMPOUND_LINKS }.let { if (it < 0) words.size else it }
    if (head == 0) return emptyList()
    val forms = mutableListOf(words)
    for (change in listOf(::plural, ::singular)) {
        forms += words.mapIndexed { i, word -> if (i < head) change(word) else word }
        forms += listOf(change(words[0])) + words.drop(1)
    }
    if (head == words.size - 2 && words[head] in OF) {
        forms += forms.flatMap { form -> listOf(plural(form.last()), singular(form.last())).map { form.dropLast(1) + it } }
    }
    return forms.map { it.joinToString(" ") }.distinct()
}

private val OF = setOf("de", "d")
private val COMPOUND_LINKS = OF + setOf("du", "des", "à", "au", "aux", "en")

/** The nouns in -eu and -al that only take an « s ». */
private val PLAIN_PLURAL = setOf("pneu", "bleu", "bal", "festival", "carnaval", "régal", "récital")

/** An adjective of several [words] whose first one agrees: « fait maison », « faits maison ». */
internal fun agreeingForms(words: List<String>): List<String> =
    listOf(words, listOf(plural(words[0])) + words.drop(1)).map { it.joinToString(" ") }

private fun plural(word: String): String = when {
    word.last() in "sxz" -> word
    word in PLAIN_PLURAL -> word + "s"
    word == "travail" -> "travaux"
    word == "chou" -> "choux"
    word.endsWith("al") -> word.dropLast(2) + "aux"
    word.endsWith("au") || word.endsWith("eu") -> word + "x"
    else -> word + "s"
}

private fun singular(word: String): String = when {
    word == "travaux" -> "travail"
    word == "choux" -> "chou"
    word.endsWith("eaux") || word.endsWith("eux") -> word.dropLast(1)
    word.endsWith("aux") -> word.dropLast(3) + "al"
    word.length > 2 && word.endsWith("s") -> word.dropLast(1)
    else -> word
}

/**
 * What [word] would be the regular plural or feminine of, and whether only an adjective takes that
 * ending: « bals » is « bal », « tribunaux » « tribunal », « côtelée » and « côtelées » « côtelé »,
 * « nietzschéennes » « nietzschéen ».
 */
internal fun uninflected(word: String): List<Pair<String, Boolean>> {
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
