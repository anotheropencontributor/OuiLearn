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
            // « comme s'il dormait », « je me demande s'ils viennent »: « s' » before « il » is « si ».
            if (slice.last().text == "s" && tokens.getOrNull(i + n)?.text in IL_ILS) {
                val whole = slice.dropLast(1) + slice.last().copy(text = "si")
                (words.lookupExpression("${key}i") ?: conjugatedExpression(whole))?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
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
        if (tokens[i].text in REFLEXIVE_PRONOUNS && REFLEXIVE.containsMatchIn(word.term) && ' ' in REFLEXIVE.replace(word.term, "").trim() &&
            !reflexiveHere(text, tokens, i)
        ) return false
        if (word.term in NEEDS_QUE && !queFollows(text, tokens, i + n, word.term)) return false
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        val following = following(text, tokens, i + n)
        val next = following.firstOrNull()
        if (before in NOT_AFTER[word.term].orEmpty() && next !in STILL_BEFORE[word.term].orEmpty()) return false
        if (word.term in OWN_CHECK && !constructionFits(text, tokens, i, n, word, before, following)) return false
        val last = tokens[i + n - 1].text
        if ("+ infinitif" in word.term && "nom" !in word.term) {
            if ("à… de" in word.term) {
                // « Il appartient au juge de décider », but « ce livre est vieux, il appartient à mon frère ».
                val de = following.indexOfFirst { it == "de" || it == "d" }
                return de > 0 && infinitiveSoon(following.drop(de + 1))
            }
            // « C'est au bout de la rue », « il demande des sous »: « au » and « des » hold an article, so no infinitive follows.
            if (last in CONTRACTED) return false
            // « C'est à Paris », « sauf à Noël », « il a tout pour lui »: the pattern is there only with its infinitive.
            if (next != null && (last in BEFORE_INFINITIVE || word.term in ONLY_WITH_INFINITIVE) && !infinitiveSoon(following)) return false
        }
        return next == null || next !in (NOT_BEFORE[word.term] ?: return true)
    }

    /** The words from token [from] on that only spaces and apostrophes separate from each other and from the word before. */
    private fun following(text: String, tokens: List<Token>, from: Int): List<String> {
        val out = ArrayList<String>(FOLLOWING)
        var j = from
        while (j < tokens.size && out.size < FOLLOWING && joinable(text, tokens, j - 1, 2)) out += tokens[j++].text
        return out
    }

    /**
     * Whether [words] start with an infinitive, or have one after pronouns, negations, and adverbs only:
     * « à ne pas manquer », « à toujours tout comprendre », but not « à Lyon pour travailler ».
     */
    private fun infinitiveSoon(following: List<String>): Boolean {
        for (word in following) {
            val candidates = words.candidates(word)
            if (candidates.any { it.isInfinitive(word) }) return true
            if (candidates.isEmpty()) return INFINITIVE_ENDINGS.any { word.endsWith(it) }
            if (word !in BEFORE_VERB && candidates.none { it.isAdverb() }) return false
        }
        return false
    }

    /** Whether a « que » that belongs to [term] comes after token [from]. */
    private fun queFollows(text: String, tokens: List<Token>, from: Int, term: String): Boolean {
        val lasting = term == "ça fait… que"
        var time = false
        for (j in from until tokens.size) {
            for (c in tokens[j - 1].end until tokens[j].start) {
                val mark = text[c]
                // « Un tel succès, je pense que… »: the « que » past a comma belongs to something else.
                if (mark in ".;:!?" || (mark == ',' && term != "le même… que")) return false
            }
            val word = tokens[j].text
            // « Ça fait trois ans que… », but « ça fait plaisir de voir que… ».
            if (word == "que" || word == "qu") return !lasting || time
            if (word in LENGTHS) time = true
        }
        return false
    }

    /** The first mark that ends a clause or a sentence after [from]. */
    private fun markAfter(text: String, from: Int): Char? {
        for (c in from until text.length) if (text[c] in ".;:!?") return text[c]
        return null
    }

    /**
     * Whether the pronoun at [i] goes with the subject and its verb, as in « je me sers de ». It doesn't
     * in « nous servons des repas » (the subject), « ça me sert de table », or « elle m'en veut de ».
     */
    private fun reflexiveHere(text: String, tokens: List<Token>, i: Int): Boolean {
        val pronoun = tokens[i].text
        if (pronoun == "se" || pronoun == "s") return true
        var v = i + 1
        while (v < tokens.size - 1 && (tokens[v].text == "en" || tokens[v].text == "y")) v++
        val verb = tokens[v].text
        if (verb.endsWith("ant") || words.candidates(verb).any { it.isInfinitive(verb) }) return true
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        val subject = if ((before == "ne" || before == "n") && i > 1 && joinable(text, tokens, i - 2, 2)) tokens[i - 2].text else before
        return when (pronoun) {
            "me", "m" -> subject !in OTHER_THAN_JE && NOT_WITH_JE.none { verb.endsWith(it) }
            "te", "t" -> subject !in OTHER_THAN_TU && (verb.endsWith("s") || verb.endsWith("x"))
            "nous" -> (verb.endsWith("ons") || verb.endsWith("mes")) && (before == "nous" || before == "ne" || before == "n")
            else -> (verb.endsWith("ez") || verb.endsWith("tes")) && (before == "vous" || before == "ne" || before == "n")
        }
    }

    /** What tells constructions made of small words from the same words side by side by chance. */
    private fun constructionFits(text: String, tokens: List<Token>, i: Int, n: Int, word: MarkWord, before: String?, following: List<String>): Boolean {
        val last = tokens[i + n - 1]
        val next = following.firstOrNull()
        val opens = before == null || before == "et" || before == "mais"
        return when (word.term) {
            // « Et si on allait au cinéma ? » suggests. « Et si tu viens ? » only asks.
            "et si + imparfait" -> markAfter(text, last.end) == '?' && following.any(::isImparfait)
            // « Que de monde ! » and « Que ne le disiez-vous ! », but « plus d'amis que de livres » and « plus que ne le croit Paul ».
            "que de + nom" -> opens && last.text !in CONTRACTED && (startsSentence(text, tokens[i].start) || markAfter(text, last.end) == '!')
            "que ne + verbe" -> opens && (startsSentence(text, tokens[i].start) || markAfter(text, last.end) == '!')
            "des plus + adjectif" -> desPlus(text, tokens, i, following)
            // « N'était la pluie », but « ce livre, je crois, n'était pas cher ».
            "n'était / n'eût été + nom" -> next in DETERMINERS
            // « C'est à qui criera le plus fort », but « c'est à qui, ce sac ? » and « c'est à qui le tour ? ».
            "c'est à qui + futur" -> following.any { w -> (w.endsWith("ra") || w.endsWith("ront")) && words.verbLemmas(w).isNotEmpty() }
            // « Puni pour avoir menti », but « pour avoir du temps ».
            "pour avoir / être + participe passé" -> next != null && words.candidates(next).any { it.hasParticiple(next) }
            // « Il reste du pain », « il reste encore trois jours », but « il reste calme » and « il reste chez nous ».
            "il reste + nom" -> {
                val noun = following.dropWhile { it in STILL }
                val first = noun.firstOrNull()
                if (first == null) following.isEmpty() && text.substring(last.end).trimStart().firstOrNull()?.isDigit() == true
                else (first in DETERMINERS && noun.getOrNull(1) !in SUPERLATIVE) || first in QUANTITIES || words.candidates(first).any { it.isNumber() }
            }
            // « Il faut absolument que tu viennes » is « il faut que ».
            "il faut + infinitif / nom" -> {
                val rest = following.dropWhile { w -> words.candidates(w).firstOrNull()?.isAdverb() == true }
                rest.size == following.size || (rest.firstOrNull() != "que" && rest.firstOrNull() != "qu")
            }
            "le temps de + infinitif / que + subjonctif" -> last.text != "que" && last.text != "qu"
            // « On se fait à tout », but « le paiement se fait à la caisse ».
            "se faire à" -> (tokens[i].text != "se" && tokens[i].text != "s") || "idée" in following ||
                before == null || words.candidates(before).firstOrNull()?.isNoun() != true
            // « Je me passe de café », but « la scène se passe de nuit » and « ça s'est passé de la même façon ».
            "se passer de" -> following.take(4).none { it in HOW_OR_WHEN }
            // « Changer de train », but « changer des pneus »; « manquer de temps », but « manquer des cours ».
            "changer de + nom" -> last.text !in CONTRACTED
            "manquer de + nom" -> last.text != "des"
            "quelque chose de + adjectif" -> last.text !in CONTRACTED && next !in DETERMINERS
            // « J'en ai pour une heure », but « j'en ai pour toi ».
            "en avoir pour…" -> next !in STRONG_PRONOUNS
            else -> true
        }
    }

    /**
     * « Son accueil est des plus chaleureux », « une soirée des plus réussies », but « une des plus grandes
     * villes » and « une liste des plus grandes villes ».
     */
    private fun desPlus(text: String, tokens: List<Token>, i: Int, following: List<String>): Boolean {
        if (i == 0 || !joinable(text, tokens, i - 1, 2)) return false
        val j = if (tokens[i - 1].text in AROUND_ETRE && i > 1 && joinable(text, tokens, i - 2, 2)) i - 2 else i - 1
        if ("être" in words.verbLemmas(tokens[j].text, includeSelf = true)) return true
        val noun = j > 0 && tokens[j - 1].text in setOf("un", "une") && joinable(text, tokens, j - 1, 2) && words.candidates(tokens[j].text).any { it.isNoun() }
        val after = following.getOrNull(1)
        return noun && following.isNotEmpty() && (after == null || after in words.grammar)
    }

    private fun isImparfait(word: String): Boolean =
        word !in PRESENT_IN_AIT && IMPARFAIT_ENDINGS.any { word.endsWith(it) } && words.candidates(word).firstOrNull()?.isVerb() == true

    /** [word] as a masculine singular, for « elle est contente de » and « forts de »: the longest ending first. */
    private fun unagreed(word: String): List<String> = when {
        word.endsWith("es") -> listOf(word.dropLast(2), word.dropLast(1))
        word.endsWith("e") || word.endsWith("s") -> listOf(word.dropLast(1))
        else -> emptyList()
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
            if (first in ETRE_AUX) agreedAfterEtre(slice.drop(1))?.let { return it }
            for (lemma in words.verbLemmas(first)) {
                words.lookupExpression("$lemma $rest")?.let { return it }
                if (restElided != null) words.lookupExpression("$lemma $restElided")?.let { return it }
            }
        }
        // « Forte de son expérience », « forts de cette victoire ».
        if (slice.size == 2 && first in FORT) {
            words.lookupExpression("fort ${slice[1].text}${if (slice[1].text == "d") "e" else ""}")?.let { return it }
        }
        // Compound-tense non-reflexive verbal expressions (« il a eu beau », « elle a fait semblant », « il a pris soin de »).
        if (slice.size >= 3 && first in COMPOUND_AUX) {
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (slice.last().text in ELIDED_FINAL) "${tail}e" else null
            if (slice[1].text == "été") agreedAfterEtre(slice.drop(2))?.let { return it }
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
            if (slice.size >= 4 && (slice[1].text == "en" || slice[1].text == "y") && slice[2].text in ETRE_AUX) {
                val pronoun = slice[1].text
                val tail = slice.drop(4).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[3].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    words.lookupExpression(key)?.let { return it }
                    if (tailElided != null) words.lookupExpression("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 3 && (slice[1].text == "en" || slice[1].text == "y")) {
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

    /** « elle est contente de », « nous sommes obligés de », and « ils ont été tenus de », whose cards have the masculine « être content de ». */
    private fun agreedAfterEtre(rest: List<Token>): MarkWord? {
        val tail = rest.drop(1).joinToString("") { " " + it.text }
        for (base in unagreed(rest[0].text)) {
            words.lookupExpression("être $base$tail")?.let { return it }
            if (rest.last().text in ELIDED_FINAL) words.lookupExpression("être $base${tail}e")?.let { return it }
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
        /** Phrases that start a clause: « De plus, … » is « moreover », « rien de plus » is not. */
        private val CLAUSE_START = setOf(
            "de plus", "de même", "que ce soit… ou…", "n'était / n'eût été + nom", "le temps de + infinitif / que + subjonctif",
            "fort de + nom", "et si + imparfait", "si seulement + imparfait", "non que + subjonctif",
        )
        /** Halves that mean something else without their « que »: « le même mot », « ça fait trois euros », « un tel homme ». */
        private val NEEDS_QUE = setOf("le même… que", "ça fait… que", "un tel… que / une telle… que")
        private val LENGTHS = setOf(
            "seconde", "secondes", "minute", "minutes", "heure", "heures", "jour", "jours", "journée", "journées", "nuit", "nuits", "semaine", "semaines",
            "mois", "an", "ans", "année", "années", "siècle", "siècles", "temps", "longtemps", "moment", "éternité", "bail", "décennie", "décennies", "quinzaine",
        )
        /** Constructions [constructionFits] knows a lookalike of. */
        private val OWN_CHECK = setOf(
            "et si + imparfait", "que de + nom", "que ne + verbe", "des plus + adjectif", "n'était / n'eût été + nom", "c'est à qui + futur",
            "pour avoir / être + participe passé", "il reste + nom", "il faut + infinitif / nom", "le temps de + infinitif / que + subjonctif",
            "se faire à", "se passer de", "changer de + nom", "manquer de + nom", "quelque chose de + adjectif", "en avoir pour…",
        )
        /** Expressions that are something else after these words: « ce qui se passe d'étrange » is not « to do without ». */
        private val NOT_AFTER = mapOf(
            "se passer de" to setOf("qui", "que", "ça", "cela", "il"),
            "se faire à" to setOf("qui", "ça", "cela"),
            "empêcher (qqn) de + infinitif" to setOf("s"),
        )
        /** « Ça se passe de commentaires » is « to do without » even so. */
        private val STILL_BEFORE = mapOf("se passer de" to setOf("commentaire", "commentaires", "explication", "explications", "présentation", "présentations"))
        private val HOW_OR_WHEN = setOf("façon", "manière", "nuit", "jour", "jours")
        private val CONTRACTED = setOf("au", "aux", "du", "des")
        /** The words an infinitive follows in the cards that name one: « commencer à », « essayer de », « en profiter pour ». */
        private val BEFORE_INFINITIVE = setOf("à", "de", "d", "pour")
        private val ONLY_WITH_INFINITIVE = setOf("aimer mieux + infinitif", "se voir + infinitif", "se laisser + infinitif", "vouloir bien + infinitif")
        /** How many words after an expression its checks can read. */
        private const val FOLLOWING = 12
        private val INFINITIVE_ENDINGS = listOf("er", "ir", "re")
        /** Words between a preposition and its infinitive: « de ne plus y penser », « à tout faire ». */
        private val BEFORE_VERB = setOf(
            "ne", "n", "pas", "plus", "jamais", "rien", "tout", "tous", "toutes", "y", "en", "le", "la", "les", "l", "lui", "leur",
            "me", "m", "te", "t", "se", "s", "nous", "vous",
        )
        private val DETERMINERS = setOf(
            "le", "la", "l", "les", "un", "une", "du", "de", "d", "des", "ce", "cet", "cette", "ces",
            "mon", "ton", "son", "ma", "ta", "sa", "mes", "tes", "ses", "notre", "votre", "nos", "vos", "leur", "leurs",
        )
        private val STILL = setOf("encore", "toujours", "juste", "seulement", "donc", "aussi", "bien")
        private val QUANTITIES = setOf("quelques", "plusieurs", "beaucoup", "peu", "assez", "trop", "plus", "moins", "tant", "tellement")
        private val SUPERLATIVE = setOf("plus", "moins", "même", "mêmes", "meilleur", "meilleure")
        private val STRONG_PRONOUNS = setOf("moi", "toi", "lui", "elle", "nous", "vous", "eux", "elles")
        private val AROUND_ETRE = setOf("pas", "jamais", "toujours", "vraiment", "certes")
        private val IMPARFAIT_ENDINGS = listOf("ais", "ait", "ions", "iez", "aient")
        private val PRESENT_IN_AIT = setOf("fais", "fait", "sais", "sait", "vais", "plait", "hais", "hait", "tais", "tait")
        private val FORT = setOf("forte", "forts", "fortes")
        private val IL_ILS = setOf("il", "ils")
        private val OTHER_THAN_JE = setOf("tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ça", "cela", "ce")
        private val OTHER_THAN_TU = setOf("je", "j", "il", "elle", "on", "nous", "vous", "ils", "elles", "ça", "cela", "ce")
        /** Endings no verb has after « je ». */
        private val NOT_WITH_JE = listOf("t", "d", "a", "ez", "ons")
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
        private val REFLEXIVE_PRONOUNS = setOf("me", "m", "te", "t", "se", "s", "nous", "vous")
        private val BARE_PREPOSITIONS = setOf("à", "de", "d", "en", "par", "pour", "sur")
    }
}
