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

/**
 * Finds expressions of several words in a sentence, conjugated ones included: « il a eu beau » is
 * « avoir beau », and « elle ne mange plus » has « ne… plus » around its verb.
 */
internal class Expressions(private val words: WordIndex) {
    /** The longest expression of two words or more starting at token [i]: a deck one, or else a grammar one. */
    fun expressionAt(text: String, tokens: List<Token>, i: Int): Pair<Int, MarkWord>? {
        val max = minOf(words.longest, tokens.size - i)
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
                if (!words.endsAnExpression(tokens[i + n - 1].text)) continue
                val key = tokens.subList(i, i + n).joinToString(" ") { it.text }
                words.exactExpression(key)?.takeIf { ',' in it.term && fits(text, tokens, i, n, it) }?.let { return n to it }
                continue
            }
            // From five words on, every key looked up below ends in the slice's last word as it is
            // written, with an elided « e » or as « de » or « à » for du, des, au, aux. Shorter slices can
            // end in the verb, which is looked up as its infinitive.
            if (n >= 5 && !words.endsAnExpression(tokens[i + n - 1].text)) continue
            val slice = tokens.subList(i, i + n)
            val key = slice.joinToString(" ") { it.text }
            // « au plus jeune » is the superlative, not « au plus » (at most).
            if (key == "au plus" && tokens.getOrNull(i + n)?.let { next -> next.text !in words.grammar && words.candidates(next.text).any { it.pos in COMPARABLE } } == true) continue
            words.lookupExpression(key)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            // Elided trailing particle on multi-word conjunctions/prepositions:
            // « parce qu'il » -> « parce que », « afin d'aller » -> « afin de », « est-ce qu'on » -> « est-ce que ».
            if (slice.last().text in ELIDED_FINAL) {
                words.lookupExpression("${key}e")?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            }
            // Match conjugated verbal expressions as one unit: « j'ai beau » -> « avoir beau »,
            // « j'en ai marre » -> « en avoir marre », « je me rends compte » -> « se rendre compte »,
            // « chacun se mit à » -> « se mettre à », « il a eu beau » -> « avoir beau »,
            // « il vient de » -> « venir de », « n'est qu' » -> « ne... que », « n'a point » -> « ne... point ».
            conjugatedExpression(slice)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
        }
        return null
    }

    /** Matches affirmative reflexive imperatives (« souviens-toi » -> « se souvenir », « lève-toi » -> « se lever »). */
    fun reflexiveImperative(hyphenated: String): MarkWord? {
        val parts = hyphenated.split('-')
        if (parts.size != 2 || parts[1] !in REFLEXIVE_IMPERATIVE_PRONOUNS) return null
        val verbPart = parts[0]
        if (verbPart.isEmpty()) return null
        val cands = words.candidates(verbPart)
        cands.firstOrNull { it.isVerb() && REFLEXIVE.containsMatchIn(it.term) }?.let { return it }
        for (lemma in words.verbLemmas(verbPart, includeSelf = true)) {
            words.lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
            words.lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
        }
        return null
    }

    /** Whether only a comma and spaces separate tokens [i] and [i] + 1. */
    private fun commaBetween(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i + 1 >= tokens.size) return false
        val gap = text.substring(tokens[i].end, tokens[i + 1].start)
        return gap.trim() == ","
    }

    /** Whether the expression [word] found at tokens [i] to [i] + [n] is really used there. */
    private fun fits(text: String, tokens: List<Token>, i: Int, n: Int, word: MarkWord): Boolean {
        // « De plus, … » is « moreover », but « rien de plus » is « nothing more ».
        // « triste de même qu'aujourd'hui » is « just as » all the same.
        val sameAs = word.term == "de même" && tokens.getOrNull(i + n)?.text.let { it == "que" || it == "qu" }
        if (word.term in CLAUSE_START && !sameAs && i > 0 && joinable(text, tokens, i - 1, 2) && tokens[i - 1].text !in setOf("et", "mais", "ou")) return false
        // « je sais bien que », « aussi bien que »: « bien » goes with the word before, so this is not « although ».
        if (word.term.startsWith("bien que") && i > 0 && joinable(text, tokens, i - 1, 2)) {
            val before = tokens[i - 1].text
            if (before == "aussi" || words.verbLemmas(before.substringBefore('-'), includeSelf = true).any { it in BIEN_QUE_VERBS }) return false
        }
        // « le même mot » with no « que » after it is just « the same », and « ça fait trois euros » is no length of time.
        if (word.term in NEEDS_QUE) {
            val rest = text.substring(tokens[i + n - 1].end).split(SENTENCE_END, limit = 2)[0]
            if (tokens(rest).none { it.text == "que" || it.text == "qu" }) return false
        }
        // « Et si on allait… ? » suggests, « Que de monde ! » exclaims, and « Que n'ai-je écouté… ! » regrets; elsewhere they are just « and if », « that of », and « that… not ».
        ENDS_WITH[word.term]?.let { mark -> if (text.drop(tokens[i + n - 1].end).firstOrNull { it in ".;:!?" } != mark) return false }
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        if (before in NOT_AFTER[word.term].orEmpty()) return false
        // « Son accueil est des plus chaleureux », but « une des plus grandes villes ».
        if (word.term == "des plus + adjectif" && (before == null || "être" !in words.verbLemmas(before, includeSelf = true))) return false
        // « C'est au bout de la rue », « il demande des sous »: « au » and « des » hold an article, so no infinitive follows.
        val endsOnInfinitive = word.term.trim().endsWith("+ infinitif")
        if (endsOnInfinitive && tokens[i + n - 1].text in CONTRACTED) return false
        val next = tokens.getOrNull(i + n)?.takeIf { joinable(text, tokens, i + n - 1, 2) }?.text ?: return word.term !in NEEDS_MORE
        // « avoir à + infinitif » is not the « avoir à » of « avoir à ma situation », but « quitte à le vexer » is.
        if (endsOnInfinitive && next in NOT_AN_INFINITIVE) {
            val after = tokens.getOrNull(i + n + 1)?.takeIf { joinable(text, tokens, i + n, 2) }?.text
            val pronoun = next in OBJECT_OR_ARTICLE && after != null && words.candidates(after).any { it.isInfinitive(after) }
            if (!pronoun) return false
        }
        // « c'est à Paris », « je pense à Paul », « venir à bout »: the pattern is there only with its infinitive.
        if (word.term in ONLY_WITH_INFINITIVE && !infinitiveSoon(text, tokens, i + n)) return false
        // « puni pour avoir menti », but « pour avoir du temps ».
        if (word.term == "pour avoir / être + participe passé" && words.candidates(next).none { it.hasParticiple(next) }) return false
        return next !in (NOT_BEFORE[word.term] ?: return true)
    }

    /** Whether an infinitive comes at token [from] or a few words later: « à ne pas manquer », « à toujours tout comprendre ». */
    private fun infinitiveSoon(text: String, tokens: List<Token>, from: Int): Boolean {
        for (j in from until minOf(from + INFINITIVE_REACH, tokens.size)) {
            if (j > from && !joinable(text, tokens, j - 1, 2)) return false
            val token = tokens[j].text
            if (words.candidates(token).any { it.isInfinitive(token) }) return true
        }
        return false
    }

    private fun conjugatedExpression(slice: List<Token>): MarkWord? {
        val first = slice[0].text
        // Impersonal negations stored in the present, « il n'y a que » and « ce n'est que », in another
        // tense: « il n'y avait que », « ce n'était qu' ». The verb is put back in the present to look them up.
        if ((first == "il" || first == "ce" || first == "c") && slice.size >= 4 && (slice[1].text == "n" || slice[1].text == "ne")) {
            val verbAt = 2 + slice.drop(2).takeWhile { it.text in NEG_CLITICS }.size
            if (verbAt < slice.size - 1) {
                for (lemma in words.verbLemmas(slice[verbAt].text)) {
                    val present = IMPERSONAL_PRESENT[lemma] ?: continue
                    if (present == slice[verbAt].text) continue
                    val key = slice.mapIndexed { i, t -> if (i == verbAt) present else t.text }.joinToString(" ")
                    words.lookupExpression(key)?.let { return it }
                    if (slice.last().text in ELIDED_FINAL) words.lookupExpression("${key}e")?.let { return it }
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
                for (lemma in words.verbLemmas(slice[verbAt].text, includeSelf = true)) {
                    for (ne in listOf("ne", "n")) {
                        words.lookupExpression("$ne $clitics$lemma $rest")?.let { return it }
                        if (slice.last().text in ELIDED_FINAL) words.lookupExpression("$ne $clitics$lemma ${rest}e")?.let { return it }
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
                val matches = (mid.size == 1 && words.verbLemmas(mid[0].text, includeSelf = true).isNotEmpty()) ||
                    (mid.size == 2 && mid[0].text in COMPOUND_AUX && words.verbLemmas(mid[1].text, includeSelf = true).isNotEmpty())
                if (matches) {
                    words.lookupExpression(negKey)?.let { return it }
                }
            }
        }
        // Periphrastic « venir de / d' » (« vient de », « venait d' ») and « être en train de / d' ».
        if (slice.size == 2 && (slice[1].text == "de" || slice[1].text == "d")) {
            if ("venir" in words.verbLemmas(first)) {
                words.lookupExpression("venir de")?.let { return it }
            }
        }
        if (slice.size == 4 && slice[1].text == "en" && slice[2].text == "train" && (slice[3].text == "de" || slice[3].text == "d")) {
            if ("être" in words.verbLemmas(first)) {
                words.lookupExpression("être en train de")?.let { return it }
            }
        }
        // Simple-tense verbal expressions (« j'ai beau », « il fait semblant », « elle a envie de »).
        if (slice.size >= 3 || slice[1].text !in BARE_PREPOSITIONS) {
            val rest = slice.drop(1).joinToString(" ") { it.text }
            val restElided = if (slice.last().text in ELIDED_FINAL) "${rest}e" else null
            for (lemma in words.verbLemmas(first)) {
                words.lookupExpression("$lemma $rest")?.let { return it }
                if (restElided != null) words.lookupExpression("$lemma $restElided")?.let { return it }
            }
        }
        // Compound-tense non-reflexive verbal expressions (« il a eu beau », « elle a fait semblant », « il a pris soin de »).
        if (slice.size >= 3 && first in COMPOUND_AUX) {
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (slice.last().text in ELIDED_FINAL) "${tail}e" else null
            if (slice.size >= 4 || slice[2].text !in BARE_PREPOSITIONS) {
                for (lemma in words.verbLemmas(slice[1].text, includeSelf = true)) {
                    words.lookupExpression("$lemma $tail")?.let { return it }
                    if (tailElided != null) words.lookupExpression("$lemma $tailElided")?.let { return it }
                }
            }
        }
        if (first == "en") {
            val second = slice[1].text
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
            for (lemma in words.verbLemmas(second)) {
                val key = if (tail.isEmpty()) "en $lemma" else "en $lemma $tail"
                words.lookupExpression(key)?.let { return it }
                if (tailElided != null) words.lookupExpression("en $lemma $tailElided")?.let { return it }
            }
        }
        if (first in REFLEXIVE_PRONOUNS) {
            // Compound-tense reflexive + clitic « en » / « y » (« il s'en est allé », « je m'en suis rendu compte »).
            if (slice.size >= 4 && first in STRICT_REFLEXIVE && (slice[1].text == "en" || slice[1].text == "y") && slice[2].text in ETRE_AUX) {
                val pronoun = slice[1].text
                val tail = slice.drop(4).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[3].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    words.lookupExpression(key)?.let { return it }
                    if (tailElided != null) words.lookupExpression("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 3 && first in STRICT_REFLEXIVE && (slice[1].text == "en" || slice[1].text == "y")) {
                val pronoun = slice[1].text
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    words.lookupExpression(key)?.let { return it }
                    if (tailElided != null) words.lookupExpression("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 4 && slice[1].text in ETRE_AUX) {
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    words.lookupExpression("se $lemma $tail")?.let { return it }
                    words.lookupExpression("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        words.lookupExpression("se $lemma $tailElided")?.let { return it }
                        words.lookupExpression("s $lemma $tailElided")?.let { return it }
                    }
                }
            }
            if (slice.size == 3 && slice[1].text in ETRE_AUX) {
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    words.lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
                    words.lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
                }
            }
            if (slice.size == 2) {
                for (lemma in words.verbLemmas(slice[1].text, includeSelf = true)) {
                    words.lookupExpression("se $lemma")?.takeIf { it.isVerb() }?.let { return it }
                    words.lookupExpression("s $lemma")?.takeIf { it.isVerb() }?.let { return it }
                }
            }
            if (slice.size >= 3) {
                val second = slice[1].text
                val tail = slice.drop(2).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(second, includeSelf = true)) {
                    words.lookupExpression("se $lemma $tail")?.let { return it }
                    words.lookupExpression("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        words.lookupExpression("se $lemma $tailElided")?.let { return it }
                        words.lookupExpression("s $lemma $tailElided")?.let { return it }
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
        val cands = words.candidates(token)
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

    private companion object {
        /** Verbs before which « bien que » is « bien » + « que »: « je sais bien que », « voulez-vous bien que ». */
        private val BIEN_QUE_VERBS = setOf(
            "savoir", "vouloir", "voir", "apercevoir", "sentir", "comprendre", "penser", "croire", "entendre", "remarquer", "deviner", "douter",
        )
        private val SENTENCE_END = Regex("[.;:!?]")
        /** Linking words that start a clause: « De plus, … » is « moreover », « rien de plus » is not. */
        private val CLAUSE_START = setOf("de plus", "de même", "que ce soit… ou…", "n'était / n'eût été + nom", "le temps de + infinitif / que + subjonctif", "fort de + nom", "et si + imparfait")
        /** Halves that mean something else without their « que »: « le même mot », « ça fait trois euros », « un tel homme ». */
        private val NEEDS_QUE = setOf("le même… que", "ça fait… que", "un tel… que / une telle… que")
        /** The mark that ends the sentence these expressions are used in. */
        private val ENDS_WITH = mapOf("et si + imparfait" to '?', "que ne + verbe" to '!', "que de + nom" to '!')
        /** « C'est à qui ? » asks whose it is. « C'est à qui criera le plus fort » is the expression. */
        private val NEEDS_MORE = setOf("c'est à qui + futur")
        /** Expressions that are something else after these words: « ce qui se passe d'étrange » is not « to do without ». */
        private val NOT_AFTER = mapOf(
            "se passer de" to setOf("qui", "que", "ça", "cela", "il"),
            "se faire à" to setOf("qui", "ça", "cela"),
            "empêcher (qqn) de + infinitif" to setOf("s"),
        )
        private val CONTRACTED = setOf("au", "aux", "du", "des")
        private val ONLY_WITH_INFINITIVE = setOf(
            "être à + infinitif", "venir à + infinitif", "penser à + infinitif", "aimer mieux + infinitif", "se voir + infinitif",
            "se laisser + infinitif", "être loin de + infinitif", "vouloir bien + infinitif", "commencer à + infinitif",
        )
        private const val INFINITIVE_REACH = 4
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
        private val ELIDED_FINAL = setOf("qu", "d", "l", "s")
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
        private val BARE_PREPOSITIONS = setOf("à", "de", "d", "en", "par", "pour", "sur")
    }
}
