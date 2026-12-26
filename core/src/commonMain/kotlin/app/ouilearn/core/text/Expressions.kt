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
        // « rendez-vous » is a word of its own, and « avez-vous » a verb and its pronoun.
        val inverted = '-' in tokens[i].text && words.candidates(tokens[i].text).isEmpty()
        for (n in reach downTo 2) {
            if (n > plain) {
                if (!words.endsAnExpression(tokens[i + n - 1].text)) continue
                val key = tokens.subList(i, i + n).joinToString(" ") { it.text }
                // « À ta place, j'accepterais » is « à ta place, je ».
                (words.exactExpression(key) ?: if (tokens[i + n - 1].text == "j") words.exactExpression("${key}e") else null)?.takeIf { ',' in it.term && fits(text, tokens, i, n, it) }?.let { return n to it }
                continue
            }
            // From four words on, every key looked up below ends in the slice's last word as it is
            // written, with an elided « e » or as « de » or « à » for du, des, au, aux. Shorter slices can
            // end in the verb, which is looked up as its infinitive, and so can « s'en est allé ».
            if (n >= 4 && !words.endsAnExpression(tokens[i + n - 1].text) && (n > 4 || tokens[i + 1].text !in EN_Y)) continue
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
            if (inverted) {
                beforeItsPronoun(text, tokens, i, slice)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            } else {
                cannotHelp(text, tokens, i, slice)?.takeIf { fits(text, tokens, i, n, it) }?.let { return n to it }
            }
        }
        return null
    }

    /**
     * An expression whose verb has its pronoun after it: « avez-vous l'intention de » (a question), and
     * « dépêchons-nous de », « servez-vous de » (an order, so not « passez-vous de bonnes vacances ? »).
     */
    private fun beforeItsPronoun(text: String, tokens: List<Token>, i: Int, slice: List<Token>): MarkWord? {
        val token = slice[0]
        val pronoun = token.text.substringAfterLast('-')
        val verb = token.copy(text = token.text.substringBefore('-'))
        val rest = slice.drop(1)
        if (pronoun in REFLEXIVE_IMPERATIVE_PRONOUNS && (pronoun == "toi" || markAfter(text, slice.last().end) != '?')) {
            conjugatedExpression(listOf(token.copy(text = "se"), verb) + rest)?.let { return it }
        }
        if (pronoun !in SUBJECTS) return null
        // « veux-tu que » is read, but not « ne veut-elle que », nor « viens-tu de » and « avez-vous fini », where
        // each word keeps its own card.
        if (slice.size == 2 && ((rest[0].text != "que" && rest[0].text != "qu") || (i > 0 && tokens[i - 1].text in setOf("ne", "n")))) return null
        return conjugatedExpression(listOf(verb) + rest)
    }

    /**
     * « je ne peux pas m'empêcher de », « elle n'a pas pu s'empêcher de »: « ne pas pouvoir s'empêcher de »,
     * from « ne » on, or from the form of « pouvoir » where « ne » is left out. « Tu ne peux pas m'empêcher de partir » is « empêcher ».
     */
    private fun cannotHelp(text: String, tokens: List<Token>, i: Int, slice: List<Token>): MarkWord? {
        val size = slice.size
        if (size < 4 || slice[size - 2].text != "empêcher" || (slice[size - 1].text != "de" && slice[size - 1].text != "d")) return null
        // « peux », « ne peux pas », and « n'ai jamais pu » are left.
        val start = slice.take(size - 3).map { it.text }.let { if (it[0] == "ne" || it[0] == "n") it.drop(1) else it }
        val negated = start.getOrNull(1) in setOf("pas", "plus", "jamais")
        val verb = when {
            start.size == 1 || (start.size == 2 && negated) -> start[0]
            start.size == 3 && negated && start[0] in AVOIR_AUX -> start[2]
            else -> return null
        }
        if ("pouvoir" !in words.verbLemmas(verb, includeSelf = true)) return null
        val subject = SAME_PERSON[slice[size - 3].text] ?: return null
        val same = subject.isEmpty() || (maxOf(0, i - SUBJECT_REACH) until i).any { tokens[it].text in subject && joinable(text, tokens, it, i - it + 1) }
        return if (same) words.lookupExpression("ne pas pouvoir s empêcher de") else null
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
        val last = tokens[i + n - 1].text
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
            !reflexiveHere(text, tokens, i, word.term)
        ) return false
        if (word.term in NEEDS_QUE && !queFollows(text, tokens, i + n, word.term)) return false
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        val following = following(text, tokens, i + n)
        val next = following.firstOrNull()
        // « Le noyau sert d'abord à »: « d'abord » is a word of its own there.
        if (last == "d" && next in AFTER_D) return false
        if (before in NOT_AFTER[word.term].orEmpty() && next !in STILL_BEFORE[word.term].orEmpty()) return false
        if (word.term in OWN_CHECK && !constructionFits(text, tokens, i, n, word, before, following)) return false
        if ("+ infinitif" in word.term && "nom" !in word.term) {
            if ("à… de" in word.term && last != "de" && last != "d") {
                // « Il appartient au juge de décider », but « ce livre est vieux, il appartient à mon frère ».
                val de = following.indexOfFirst { it == "de" || it == "d" }
                return de > 0 && infinitiveSoon(following.drop(de + 1))
            }
            // A name follows: « elle vient à Montréal ».
            if (next == null && i + n < tokens.size && joinable(text, tokens, i + n - 1, 2)) return false
            // « Je suis à 28 par heure ».
            if (next == null && digitFollows(text, tokens[i + n - 1].end)) return false
            // « C'est au bout de la rue », « il demande des sous »: « au » and « des » hold an article, so no infinitive follows.
            // « Il suffit d'un mot » means the same as « il suffit de le dire ».
            if (word.term in BEFORE_NOUN_TOO) return true
            if (last in CONTRACTED) return false
            // « Content de te voir » is the verb alone.
            if (next == null && i > 0 && word.term in ALWAYS_WITH_INFINITIVE && joinable(text, tokens, i - 1, 2)) return false
            // « C'est à Paris », « sauf à Noël », « il a tout pour lui »: the pattern is there only with its infinitive.
            if (next != null && (last in BEFORE_INFINITIVE || word.term in ONLY_WITH_INFINITIVE) && !infinitiveSoon(following)) return false
        }
        return next == null || next !in (NOT_BEFORE[word.term] ?: return true)
    }

    /**
     * The words from token [from] on that only spaces and apostrophes separate from each other and from the
     * word before, up to a name: « Alger » is no infinitive.
     */
    private fun following(text: String, tokens: List<Token>, from: Int): List<String> {
        val out = ArrayList<String>(FOLLOWING)
        var j = from
        while (j < tokens.size && out.size < FOLLOWING && joinable(text, tokens, j - 1, 2)) {
            val token = tokens[j++]
            if (text[token.start].isUpperCase() && words.candidates(token.text).isEmpty()) break
            out += token.text
        }
        return out
    }

    /**
     * Whether [words] start with an infinitive, or have one after pronouns, negations, and adverbs only:
     * « à ne pas manquer », « à toujours tout comprendre », but not « à Lyon pour travailler ».
     */
    private fun infinitiveSoon(following: List<String>): Boolean {
        for ((i, word) in following.withIndex()) {
            val candidates = words.candidates(word)
            if (candidates.any { it.isInfinitive(word) }) return true
            // An infinitive the decks don't have, but not « à l'oeuvre ».
            if (candidates.isEmpty()) return following.getOrNull(i - 1) !in OBJECT_OR_ARTICLE && INFINITIVE_ENDINGS.any { word.endsWith(it) }
            if (word !in BEFORE_VERB && candidates.none { it.isAdverb() }) return false
        }
        return false
    }

    /** Whether a « que » that belongs to [term] comes after token [from]. */
    private fun queFollows(text: String, tokens: List<Token>, from: Int, term: String): Boolean {
        val lasting = term == "ça fait… que"
        var time = false
        for (j in from until minOf(tokens.size, from + QUE_REACH)) {
            for (c in tokens[j - 1].end until tokens[j].start) {
                val mark = text[c]
                // « Un tel succès, je pense que… »: the « que » past a comma belongs to something else.
                if (mark in ".;:!?" || (mark == ',' && term != "le même… que")) return false
            }
            val word = tokens[j].text
            // « Ça fait trois ans que… », but « ça fait plaisir de voir que… ».
            if (word == "que" || word == "qu") return !lasting || time
            // « Une telle interface n'est qu'une aide »: the « que » of « ne… que ».
            if (word == "ne" || word == "n") return false
            if (word in LENGTHS) time = true
        }
        return false
    }

    /** Whether a number in figures comes next: « il reste 3 places ». */
    private fun digitFollows(text: String, from: Int): Boolean {
        for (c in from until text.length) if (!text[c].isWhitespace()) return text[c].isDigit()
        return false
    }

    /** The first mark that ends a clause or a sentence after [from], if one is near. */
    private fun markAfter(text: String, from: Int): Char? {
        for (c in from until minOf(text.length, from + MARK_REACH)) if (text[c] in ".;:!?") return text[c]
        return null
    }

    /**
     * Whether the pronoun at [i] goes with the subject and its verb, as in « je me sers de ». It doesn't
     * in « nous servons des repas » (the subject), « ça me sert de table », or « elle m'en veut de ».
     */
    private fun reflexiveHere(text: String, tokens: List<Token>, i: Int, term: String): Boolean {
        val pronoun = tokens[i].text
        if (pronoun == "se" || pronoun == "s") return true
        var v = i + 1
        while (v < tokens.size - 1 && (tokens[v].text == "en" || tokens[v].text == "y")) v++
        val verb = tokens[v].text
        // « Tu veux me faire rire » and « laisse-la me voir partir » have someone else for a subject.
        val causative = term in NEEDS_ITS_SUBJECT
        if (verb.endsWith("ant") || words.candidates(verb).any { it.isInfinitive(verb) }) return !causative
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        val subject = if (before == "ne" || before == "n") tokens.getOrNull(i - 2)?.text?.takeIf { joinable(text, tokens, i - 2, 2) } else before
        // « Ne me fais pas attendre » is an order to someone else.
        if (causative && subject == null) return false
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
            "que de + nom" -> opens && last.text !in CONTRACTED && next != "la" && next != "l" && (startsSentence(text, tokens[i].start) || markAfter(text, last.end) == '!')
            "que ne + verbe" -> opens && next != "importe" && (startsSentence(text, tokens[i].start) || markAfter(text, last.end) == '!')
            "des plus + adjectif" -> desPlus(text, tokens, i, following)
            // « N'était la pluie », but « ce livre, je crois, n'était pas cher ».
            "n'était / n'eût été + nom" -> next in DETERMINERS
            // « C'est à qui criera le plus fort », but « c'est à qui, ce sac ? » and « c'est à qui le tour ? ».
            "c'est à qui + futur" -> following.any { w -> COMPETING.any { w.endsWith(it) } && words.verbLemmas(w).isNotEmpty() }
            // « Puni pour avoir trop parlé » and « pour être arrivée en retard », but « pour avoir du temps » and « pour être payé », which are purposes.
            "pour avoir / être + participe passé" -> {
                val participle = following.firstOrNull { w -> words.candidates(w).firstOrNull()?.isAdverb() != true }
                participle != null && words.candidates(participle).any {
                    it.hasParticiple(participle) && (last.text == "avoir" || n == 3 || REFLEXIVE.replace(it.term.lowercase(), "") in ETRE_MOTION_VERBS)
                }
            }
            // « Il reste du pain », « il reste encore trois jours », but « il reste calme » and « il reste chez nous ».
            "il reste + nom" -> {
                val noun = following.dropWhile { it in STILL }
                val first = noun.firstOrNull()
                if (first == null) following.isEmpty() && digitFollows(text, last.end)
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
            "changer de + nom" -> last.text !in CONTRACTED && next != "la" && next != "l"
            // « Ce mur sert de limite », but « servir des fruits », « il sert de la soupe », and « il sert de plus en plus ».
            "servir de" -> last.text !in CONTRACTED && next !in AFTER_SERVIR && !infinitiveSoon(following)
            "manquer de + nom" -> last.text != "des"
            "quelque chose de + adjectif" -> last.text !in CONTRACTED && next !in DETERMINERS
            // « J'en ai pour une heure », but « j'en ai pour toi ».
            "en avoir pour…" -> next !in STRONG_PRONOUNS && ((next !in OF_THEIRS) || following.take(4).any { it in LENGTHS })
            // « On ne peut plus clair », but « on ne peut plus entrer » and « on ne peut plus rien faire ».
            "on ne peut plus + adjectif" -> next != null && !infinitiveSoon(following)
            // « Ce n'est pas que je m'ennuie », but « ce n'est pas que pour toi ».
            "ce n'est pas que + subjonctif" -> following.drop(1).any { w -> words.candidates(w).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(w) } == true }
            "il n'est pas question de + infinitif / que + subjonctif" -> tokens[i].text != "pas" || before == null
            // « Se mettre à l'aise », « à l'abri », « à sa place » say where or how, not what is started.
            "se mettre à" -> (next !in PLACE_ARTICLES || following.getOrNull(1) !in PLACES) && next !in setOf("côté", "part", "plat", "nu")
            // « Je tiens à vous remercier », « elle tient à toi », but « il tient à la main » and « je le tiens à distance ».
            "tenir à + infinitif / nom" -> tokens[i].text == "tenir" || (before !in OBJECTS && last.text !in CONTRACTED && (next in STRONG_PRONOUNS || infinitiveSoon(following)))
            // « Ce livre est à lire », but « c'est à dire » for « c'est-à-dire ».
            "être à + infinitif" -> next != "dire" || (before != "c" && before != "ce")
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
        val verbs = words.verbLemmas(tokens[j].text, includeSelf = true)
        if ("être" in verbs) return true
        val noun = j > 0 && tokens[j - 1].text in setOf("un", "une") && joinable(text, tokens, j - 1, 2) && words.candidates(tokens[j].text).any { it.isNoun() }
        val after = following.getOrNull(1)
        return (noun || verbs.any { it in SEEMING }) && following.isNotEmpty() && (after == null || after in words.grammar)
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
                // « Elle n'a cessé de pleurer ».
                if (slice.size > verbAt + 2 && slice[verbAt].text in AVOIR_AUX) {
                    val tail = slice.drop(verbAt + 2).joinToString(" ") { it.text } + if (slice.last().text in ELIDED_FINAL) "e" else ""
                    for (lemma in words.verbLemmas(slice[verbAt + 1].text, includeSelf = true)) words.lookupExpression("ne $clitics$lemma $tail")?.let { return it }
                }
                withPas(slice, verbAt, clitics)?.let { return it }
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
        // « je sais pas quoi dire », as people say it.
        if (slice[1].text == "pas") withPas(slice, 0, "")?.let { return it }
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
        if (slice.size >= 3 || slice[1].text !in BARE_PREPOSITIONS || isMisleadingAlone(slice, 0)) {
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
            if (slice.size >= 4 || slice[2].text !in BARE_PREPOSITIONS || (first in AVOIR_AUX && isMisleadingAlone(slice, 1))) {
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
            // « j'en suis venu à croire », « on en a profité pour », and « elle en est réduite à ».
            if (slice.size >= 4 && second in COMPOUND_AUX) {
                val after = slice.drop(3).joinToString(" ") { it.text }
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) words.lookupExpression("en $lemma $after")?.let { return it }
                if (second in ETRE_AUX) for (base in unagreed(slice[2].text)) words.lookupExpression("en être $base $after")?.let { return it }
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
                    words.lookupExpression("se $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                    words.lookupExpression("s $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                }
            }
            if (slice.size == 2) {
                for (lemma in words.verbLemmas(slice[1].text, includeSelf = true)) {
                    words.lookupExpression("se $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                    words.lookupExpression("s $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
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
     * « ne manquez pas de », « il n'a pas tardé à »: the cards have both parts of the negation before the
     * infinitive, « ne pas manquer de ». The verb or its auxiliary is at [verbAt], after its [clitics].
     */
    private fun withPas(slice: List<Token>, verbAt: Int, clitics: String): MarkWord? {
        if (slice.size < verbAt + 3 || slice[verbAt + 1].text != "pas") return null
        val end = if (slice.last().text in ELIDED_FINAL) "e" else ""
        fun find(verb: Int, rest: Int): MarkWord? {
            if (rest >= slice.size) return null
            val tail = slice.drop(rest).joinToString(" ") { it.text } + end
            return words.verbLemmas(slice[verb].text, includeSelf = true).firstNotNullOfOrNull { words.lookupExpression("ne pas $clitics$it $tail") }
        }
        return find(verbAt, verbAt + 2) ?: if (slice[verbAt].text in COMPOUND_AUX) find(verbAt + 2, verbAt + 3) else null
    }

    /**
     * Whether the verb at [at] and the preposition after it mean something its own card doesn't say:
     * « ce dossier est à rendre », « s'il venait à pleuvoir », « ce mur sert de limite ». Before the
     * others, « il commence à » or « elle essaie de », a conjugated verb keeps its own card.
     */
    private fun isMisleadingAlone(slice: List<Token>, at: Int): Boolean {
        val with = when (slice[at + 1].text) { "à" -> WITH_A; "au", "aux" -> return false; "de", "d" -> WITH_DE; else -> return false }
        return words.verbLemmas(slice[at].text).any { it in with }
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

    internal companion object {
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
            "servir de", "on ne peut plus + adjectif", "ce n'est pas que + subjonctif", "se mettre à", "tenir à + infinitif / nom", "être à + infinitif",
            "il n'est pas question de + infinitif / que + subjonctif",
        )
        /** Expressions that are something else after these words: « ce qui se passe d'étrange » is not « to do without ». */
        private val NOT_AFTER = mapOf(
            "se passer de" to setOf("qui", "que", "ça", "cela", "il"),
            "se faire à" to setOf("qui", "ça", "cela"),
            "empêcher (qqn) de + infinitif" to setOf("s"),
            // « Elle le fait que pour l'argent », « qui le fait de bon cœur ».
            "le fait de + infinitif / que + subjonctif" to setOf("je", "tu", "il", "elle", "on", "ils", "elles", "qui", "ne", "ça", "cela"),
        )
        /** « Ça se passe de commentaires » is « to do without » even so. */
        private val STILL_BEFORE = mapOf("se passer de" to setOf("commentaire", "commentaires", "explication", "explications", "présentation", "présentations"))
        private val HOW_OR_WHEN = setOf("façon", "manière", "nuit", "jour", "jours", "travers")
        private val CONTRACTED = setOf("au", "aux", "du", "des")
        /** The words an infinitive follows in the cards that name one: « commencer à », « essayer de », « en profiter pour ». */
        private val BEFORE_INFINITIVE = setOf("à", "de", "d", "pour")
        private val BEFORE_NOUN_TOO = setOf("il suffit de + infinitif")
        private val ONLY_WITH_INFINITIVE = setOf("aimer mieux + infinitif", "se voir + infinitif", "se laisser + infinitif", "se faire + infinitif", "vouloir bien + infinitif")
        /** With « me » and « te », these are reflexive only where the subject says so. */
        private val NEEDS_ITS_SUBJECT = setOf("se voir + infinitif", "se laisser + infinitif", "se faire + infinitif")
        private val EN_Y = setOf("en", "y")
        private val AFTER_D = setOf("abord", "ailleurs", "emblée", "ordinaire")
        private val AFTER_SERVIR = setOf("la", "l", "plus", "moins", "nouveau", "temps")
        private val WITH_A = setOf("être", "avoir", "venir", "tenir")
        private val WITH_DE = setOf("servir")
        private val SUBJECTS = setOf("je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles")
        private val OBJECTS = setOf("le", "la", "l", "les", "me", "m", "te", "t", "se", "s", "nous", "vous")
        /** The subjects a reflexive pronoun goes with. « se » says it by itself. */
        private val SAME_PERSON = mapOf(
            "s" to emptySet(), "m" to setOf("je", "j"), "t" to setOf("tu", "t"), "nous" to setOf("nous"), "vous" to setOf("vous"),
        )
        /** How far back the subject can stand: « je n'ai jamais pu m'empêcher de ». */
        private const val SUBJECT_REACH = 4
        /** « C'est à qui criera », « c'était à qui arriverait le premier ». */
        private val COMPETING = listOf("ra", "ront", "rait", "raient")
        private val SEEMING = setOf("sembler", "paraître", "montrer", "rester", "devenir")
        private val OF_THEIRS = setOf("les", "mon", "ma", "mes", "ton", "ta", "tes", "sa", "ses", "nos", "vos", "leurs")
        private val PLACE_ARTICLES = setOf("l", "la", "ma", "ta", "sa", "notre", "votre", "leur")
        private val PLACES = setOf("aise", "abri", "écart", "ombre", "place", "fenêtre", "porte", "table", "disposition")
        /** How far a « que » or the mark that ends the sentence is looked for, so that a text without marks stays quick. */
        private const val QUE_REACH = 80
        private const val MARK_REACH = 600
        /** The ones that don't stand alone either, as « je veux bien » does. */
        private val ALWAYS_WITH_INFINITIVE = setOf(
            "se voir + infinitif", "se laisser + infinitif", "se faire + infinitif", "être à + infinitif", "avoir à + infinitif", "venir à + infinitif",
        )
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
            // « Il en est à peine sorti ».
            "en être à + infinitif / nom" to setOf("peine"),
            // « Venir à dîner » is said of a meal, not of chance.
            "venir à + infinitif" to setOf("dîner", "déjeuner", "souper"),
            // « Il se fait à manger » cooks for himself.
            "se faire à" to setOf("manger", "dîner", "déjeuner", "souper"),
        )

        /** The cards the rules above speak of. A rule for a term no card has would never apply. */
        val RULED_TERMS: Set<String> = CLAUSE_START + NEEDS_QUE + OWN_CHECK + NOT_AFTER.keys + STILL_BEFORE.keys + BEFORE_NOUN_TOO +
            ONLY_WITH_INFINITIVE + ALWAYS_WITH_INFINITIVE + NEEDS_ITS_SUBJECT + NOT_BEFORE.keys

        private val ELIDED_FINAL = setOf("qu", "d", "l", "s")
        private val COMPARABLE = setOf("adjectif", "adverbe")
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
