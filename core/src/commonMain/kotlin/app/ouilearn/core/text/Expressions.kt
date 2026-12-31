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
    /**
     * [word] found in [length] tokens. Those at [inside] aren't part of it: « pas » in « ai pas besoin de ».
     * They keep their own cards.
     */
    class Found(val length: Int, val word: MarkWord, val inside: Set<Int> = emptySet())

    /** The longest expression starting at token [i]: a deck one, or else a grammar one. Of one word, only those in [SAID_ALONE] and [CALLED_OUT]. */
    fun expressionAt(text: String, tokens: List<Token>, i: Int): Found? {
        goAwayAt(text, tokens, i)?.let { return it }
        yourWelcomeAt(text, tokens, i)?.let { return it }
        // « T'sé » is another spelling of « tsé ».
        if (tokens[i].text == "t" && tokens.getOrNull(i + 1)?.text == "sé" && tokens[i + 1].start == tokens[i].end + 1 && text[tokens[i].end] in "'’") {
            words.byId["qc-tse"]?.let { return Found(2, it) }
        }
        val unbroken = unbrokenAt(text, tokens, i)
        return expressionAround(text, tokens, i)?.takeIf { it.length > (unbroken?.length ?: 1) } ?: unbroken ?: saidAloneAt(text, tokens, i) ?: calledOutAt(text, tokens, i)
    }

    /**
     * « — Merci ! — Bienvenue ! », « Merci beaucoup. Bienvenue ! »: the answer to « merci » in Québec. « Merci et bienvenue »
     * and « Merci. Bienvenue à bord ! » welcome someone.
     */
    private fun yourWelcomeAt(text: String, tokens: List<Token>, i: Int): Found? {
        if (tokens[i].text != "bienvenue" || i == 0 || joinable(text, tokens, i - 1, 2)) return null
        if (i < tokens.lastIndex && joinable(text, tokens, i, 2)) return null
        val thanks = tokens[i - 1].text == "merci" || (tokens[i - 1].text in AFTER_THANKS && i > 1 && tokens[i - 2].text == "merci")
        val ended = text.substring(tokens[i - 1].end, tokens[i].start).any { it in ".!…—–\n" }
        return if (thanks && ended) words.byId["bienvenue-qc"]?.let { Found(1, it) } else null
    }

    /** « Va-t'en ! », « allez-vous-en », « allons-nous-en », « ne t'en va pas »: « s'en aller » in an order. */
    private fun goAwayAt(text: String, tokens: List<Token>, i: Int): Found? {
        val length = when {
            tokens[i].text in GO_AWAY -> 1
            tokens[i].text == "va-t" && tokens.getOrNull(i + 1)?.text == "en" && tokens[i + 1].start == tokens[i].end + 1 -> 2
            i + 2 < tokens.size && tokens.getOrNull(i - 1)?.text == "ne" && joinable(text, tokens, i - 1, 4) && tokens[i + 1].text == "en" && STAYING[tokens[i].text] == tokens[i + 2].text -> 3
            else -> return null
        }
        return words.byId["s-en-aller"]?.let { Found(length, it) }
    }

    /**
     * « Tiens, il neige ! », « allez, vas-y ! »: an order that stands alone is a phrase of its own. « Tiens la porte »,
     * « vas-y en train », and « tiens » without a mark after it, as someone searches for it, are the verbs.
     */
    private fun saidAloneAt(text: String, tokens: List<Token>, i: Int): Found? {
        val card = words.byId[SAID_ALONE[tokens[i].text] ?: return null] ?: return null
        val mark = markRightAfter(text, tokens[i].end)
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        return Found(1, card).takeIf { mark != null && mark in CLAUSE_MARKS && (before == null || before in BEFORE_SAID_ALONE) }
    }

    /**
     * « Bravo à tous ! », « pardon, je descends ici », « oh, attention ! »: a word called out to someone, where it opens
     * what is said. « Un bravo », « il a demandé pardon », and « fais attention » are the noun.
     */
    private fun calledOutAt(text: String, tokens: List<Token>, i: Int): Found? {
        val word = tokens[i].text
        val card = words.byId[CALLED_OUT[word] ?: return null] ?: return null
        // « Il a crié stop », « dites stop quand il y en a assez ».
        if (word == "stop" && i > 0 && joinable(text, tokens, i - 1, 2) && isFormOf(tokens[i - 1].text, SAYING_STOP)) return Found(1, card)
        // « Que vive la République ! » wishes it too, but not « il faut que vive la mémoire ».
        if (!opensWhatIsSaid(text, tokens, i) && !(word == "vive" && tokens[i - 1].text in QUE && opensWhatIsSaid(text, tokens, i - 1))) return null
        val mark = markRightAfter(text, tokens[i].end)
        val next = tokens.getOrNull(i + 1)?.takeIf { joinable(text, tokens, i, 2) }?.text
        val fits = when (word) {
            // « Vive la France », « vive l'été », « vive nous ! », « vive Noël ! », but « vive et drôle, elle plaît à tous ».
            "vive" -> (next in DETERMINERS && next !in OF) || next in STRONG_PRONOUNS || (next != null && hasCapital(text, tokens[i + 1]))
            // « Mince ! », « mince alors ! », « oh mince, j'ai raté mon bus », but « il est grand, mince, brun » and « mince, brun, il… ».
            "mince" -> mark == '!' || next == "alors" ||
                (mark != null && mark in CLAUSE_MARKS && (startsSentence(text, tokens[i].start) || tokens.getOrNull(i - 1)?.text in CRIES) && !describedToo(text, tokens, i + 1))
            // « Santé, éducation, logement » are what a page is about.
            "santé" -> mark == '!'
            // « Allez les voir », « voyons voir », and « allons-y à pied » are the verbs, « allez hop ! » and « allez les Bleus ! » aren't.
            "allez", "voyons", "allons-y" -> (mark != null && mark in CLAUSE_MARKS) || (word == "allez" && (next == "hop" || cheers(text, tokens, i + 1)))
            // « Stop ! », « stop, on arrête ! », « stop à la violence », but « stop ou encore » and « stop » looked up on its own are the noun.
            "stop" -> (mark != null && mark in CLAUSE_MARKS && !listFollows(text, tokens, i + 1)) || next == "à" || next == "au" || next == "aux"
            // Looked up on its own, it is the noun.
            "attention" -> mark != null
            else -> true
        }
        return if (fits) Found(1, card) else null
    }

    /** Whether nothing stands before token [i] in its clause but « oh », « non », « eh bien », or the like. */
    private fun opensWhatIsSaid(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i == 0 || !joinable(text, tokens, i - 1, 2) || tokens[i - 1].text in BEFORE_CALLED_OUT) return true
        return tokens[i - 1].text == "bien" && i > 1 && tokens[i - 2].text in EH && joinable(text, tokens, i - 2, 2)
    }

    /** Whether a comma and another adjective come next, in a sentence that isn't called out: « mince, grande et élégante, elle entra ». */
    private fun describedToo(text: String, tokens: List<Token>, i: Int): Boolean =
        i in 1 until tokens.size && commaBetween(text, tokens, i - 1) && words.candidates(tokens[i].text).firstOrNull()?.isAdjective() == true && markAfter(text, tokens[i].end) != '!'

    private fun hasCapital(text: String, token: Token): Boolean = text[token.start].isUpperCase()

    /** « Les Bleus ! », « la France ! » after « allez »: an article, a name, and an exclamation mark. */
    private fun cheers(text: String, tokens: List<Token>, i: Int): Boolean =
        i + 1 < tokens.size && tokens[i].text in ARTICLES_OF_TEAMS && joinable(text, tokens, i, 2) && hasCapital(text, tokens[i + 1]) &&
            markRightAfter(text, tokens[i + 1].end) == '!'

    /** The longest one whose words all stand side by side. */
    private fun unbrokenAt(text: String, tokens: List<Token>, i: Int): Found? {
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
                // « À ta place, j'accepterais » is « à ta place, je ».
                (words.exactExpression(key) ?: if (tokens[i + n - 1].text == "j") words.exactExpression("${key}e") else null)?.takeIf { ',' in it.term && fits(text, tokens, i, n, it) }?.let { return Found(n, it) }
                continue
            }
            // Every key looked up below ends in the slice's last word as it is written, with an elided « e » or as
            // « de » or « à » for du, des, au, aux. Only a short slice can end in the verb or in an agreement
            // (« se lève », « est contente », « s'en est allé »), and its first word shows it.
            if (!words.endsAnExpression(tokens[i + n - 1].text) && !(n <= 3 && canEndInflected(tokens[i].text, tokens[i + n - 1].text)) && (n != 4 || tokens[i + 1].text !in EN_Y)) continue
            read(text, tokens, i, n, tokens.subList(i, i + n))?.let { return Found(n, it) }
        }
        return null
    }

    /** Whether two or three words from [first] to [last] can be an expression whose card ends in another form of [last]. */
    private fun canEndInflected(first: String, last: String): Boolean =
        first in REFLEXIVE_PRONOUNS || first in COMPOUND_AUX || first in NE || first == "en" || last == "s" || first.startsWith("tomb") || '-' in first

    /**
     * The longest expression starting at token [i] that has other words standing inside it: « n'ai [pas] besoin de »,
     * « a [très] envie de », « il [ne] faut [pas] que ». Each of those words keeps its own card.
     */
    fun expressionAround(text: String, tokens: List<Token>, i: Int): Found? {
        // « il ne faut pas que », « ce n'est pas à toi de ».
        val ne = tokens[i].text in BEFORE_NE && tokens.getOrNull(i + 1)?.text in NE
        val inside = (i + 1 until minOf(tokens.size, i + INSIDE_REACH)).filter { (ne && it == i + 1) || tokens[it].text in INSIDE || isDuTout(tokens, it) }
        if (inside.isEmpty()) return null
        var reach = 1
        while (i + reach < tokens.size && reach - inside.size < words.longest && joinable(text, tokens, i + reach - 1, 2)) reach++
        val slice = ArrayList<Token>(reach)
        for (k in i until i + reach) if (k !in inside) slice += tokens[k]
        // « ce n'est pas à toi de » without its negation is « c'est à toi de ».
        if (slice[0].text == "ce" && ne && slice.getOrNull(1)?.text?.first() in VOWELS) slice[0] = slice[0].copy(text = "c")
        for (n in reach downTo 3) {
            val last = i + n - 1
            if (last in inside) continue
            val within = inside.filter { it < last }
            if (within.isEmpty()) return null
            val size = n - within.size
            if (size < 2 || (size >= 4 && !words.endsAnExpression(tokens[last].text))) continue
            val word = read(text, tokens, i, n, slice.subList(0, size)) ?: continue
            if (!canHold(text, tokens, i, last, word, within)) continue
            // « il ne reste [plus] de pain », « il n'y a [pas] de lait »: the other half of the negation comes right after.
            val after = if (ne) inside.filter { it > last && it - last <= inside.count { other -> other in last + 1..it } } else emptyList()
            // « il n'y a plus que nous » is « ne… plus que », « il ne faut que deux jours » and « il n'y a eu que lui » « ne… que ».
            if (ne && after.none { tokens[it].text == "pas" } && queAfterVerb(tokens, last + after.size + 1)) return null
            return Found(n + after.size, word, (within + after).toSet())
        }
        return null
    }

    /** Whether « que » comes at token [from], or after the participle or adverb there. */
    private fun queAfterVerb(tokens: List<Token>, from: Int): Boolean {
        for (j in from until minOf(tokens.size, from + 3)) {
            val word = tokens[j].text
            if (word == "que" || word == "qu") return true
            val first = words.candidates(word).firstOrNull() ?: return false
            if (!first.isAdverb() && !first.hasParticiple(word)) return false
        }
        return false
    }

    /** Whether the words at [within] can stand inside the expression [word], read at tokens [i] to [last]. */
    private fun canHold(text: String, tokens: List<Token>, i: Int, last: Int, word: MarkWord, within: List<Int>): Boolean {
        // A card that is a negation itself isn't read around another: « ne fais pas que travailler » isn't
        // « ne faire que ». And « il ne vient pas de Paris » isn't « venir de ».
        if (' ' !in word.term || (word.grammar && last + 1 - i - within.size == 2) || tokens(word.term).any { it.text in NEGATIONS || it.text in NE }) return false
        // « L'os le plus long du corps » is a superlative, not « le long de ».
        if (within.any { tokens[it].text == "plus" && tokens[it - 1].text in DETERMINERS }) return false
        // They go with a verb, « a [très] envie de », or with the adjective after them, « de [très] bonne heure »,
        // but « bien plus que » isn't « bien que », nor « beaucoup plus de » « beaucoup de ».
        if (within.any { tokens[it].text in INSIDE && tokens[it].text != "même" && !followsVerb(tokens, it) && !(tokens[it].text in DEGREES && describes(tokens[it + 1].text)) }) return false
        val negations = within.filter { tokens[it].text in NEGATIONS }
        // « Des rues plus sûres », « l'avion est très sûr » are safe, not sure of something.
        if (word.term == "être sûr (de)" && following(text, tokens, last + 1).firstOrNull() !in AFTER_SURE && within.any { tokens[it].text in DEGREES } && (maxOf(0, i - 3)..i + 1).none { tokens[it].text in NE }) return false
        if (negations.isEmpty() && i + 1 !in within) return true
        // « Il ne sert pas de vin » pours none.
        if (word.term == "servir de") return false
        // « ce n'est pas bon » isn't what « c'est bon ! » says, but « il ne faut pas que » is « il faut que ».
        if (tokens[i].text in IMPERSONAL && !(word.term.startsWith("il y a") || " + " in word.term || '…' in word.term || tokens[last].text in OPEN_ENDS)) return false
        if (tokens[last].text != "que" && tokens[last].text != "qu") return true
        // « Il ne faut que deux jours » is « ne… que ».
        if (negations.isEmpty()) return false
        // « je ne veux plus que tu viennes », but « je ne veux plus que dormir » and « il ne faut pas que du courage ».
        val next = tokens.getOrNull(last + 1)?.takeIf { joinable(text, tokens, last, 2) }?.text
        return if (negations.any { tokens[it].text == "plus" }) next in SUBJECTS || next == "j" else next != "du" && next != "de" && next != "d"
    }

    /** Whether the negation at [i] comes after its verb, straight or with other negations between: « n'ai [toujours pas] ». */
    private fun followsVerb(tokens: List<Token>, i: Int): Boolean {
        var j = i - 1
        while (j > 0 && tokens[j].text in INSIDE) j--
        val verb = tokens[j].text
        return '-' in verb || words.verbLemmas(verb, includeSelf = true).isNotEmpty()
    }

    private fun describes(word: String): Boolean = words.candidates(word).firstOrNull()?.let { it.isAdjective() || it.isAdverb() } == true

    /** « ne… plus », « ne… guère », or « ne… point » by its second word. */
    fun negation(second: String): MarkWord? = if (second in SECOND_HALVES) words.exactExpression("ne $second") else null

    /** « pas du tout envie de », « plus du tout besoin de ». */
    private fun isDuTout(tokens: List<Token>, i: Int): Boolean = when (tokens[i].text) {
        "du" -> tokens[i - 1].text in NEGATIONS && tokens.getOrNull(i + 1)?.text == "tout"
        "tout" -> tokens[i - 1].text == "du" && tokens.getOrNull(i - 2)?.text in NEGATIONS
        else -> false
    }

    /** The expression that [slice] is, the words of tokens [i] to [i] + [n] without those that stand inside it. */
    private fun read(text: String, tokens: List<Token>, i: Int, n: Int, slice: List<Token>): MarkWord? {
        val accept = { word: MarkWord -> fits(text, tokens, i, n, word) }
        val key = slice.joinToString(" ") { it.text }
        // « au plus jeune » is the superlative, not « au plus » (at most).
        if (key == "au plus" && tokens.getOrNull(i + n)?.let { next -> next.text !in words.grammar && words.candidates(next.text).any { it.pos in COMPARABLE } } == true) return null
        words.lookupExpression(key)?.takeIf(accept)?.let { return it }
        // Elided trailing particle on multi-word conjunctions/prepositions:
        // « parce qu'il » -> « parce que », « afin d'aller » -> « afin de », « est-ce qu'on » -> « est-ce que ».
        if (slice.last().text in ELIDED_FINAL) {
            words.lookupExpression("${key}e")?.takeIf(accept)?.let { return it }
        }
        // « comme s'il dormait », « je me demande s'ils viennent »: « s' » before « il » is « si ».
        if (slice.last().text == "s" && tokens.getOrNull(i + n)?.text in IL_ILS) {
            val whole = slice.dropLast(1) + slice.last().copy(text = "si")
            (words.lookupExpression("${key}i")?.takeIf(accept) ?: conjugatedExpression(whole, accept))?.let { return it }
        }
        // Match conjugated verbal expressions as one unit: « j'ai beau » -> « avoir beau »,
        // « j'en ai marre » -> « en avoir marre », « je me rends compte » -> « se rendre compte »,
        // « chacun se mit à » -> « se mettre à », « il a eu beau » -> « avoir beau »,
        // « il vient de » -> « venir de », « n'est qu' » -> « ne... que », « n'a point » -> « ne... point ».
        conjugatedExpression(slice, accept)?.let { return it }
        questionAfterPronoun(slice, accept)?.let { return it }
        // « rendez-vous » is a word of its own, and « avez-vous » a verb and its pronoun.
        if ('-' in slice[0].text && words.candidates(slice[0].text).isEmpty()) {
            beforeItsPronoun(text, tokens, i, slice, accept)?.let { return it }
        } else {
            cannotHelp(text, tokens, i, slice)?.takeIf(accept)?.let { return it }
        }
        return inAnotherPerson(text, tokens, i, n, slice)
    }

    /**
     * « Je donne ma langue au chat », « ne perds pas ton temps »: the cards say « sa langue » and « son temps ». What is
     * owned has to be the subject's, so « elle a perdu mon temps » and « qui a fait mon lit ? » stay as they are.
     */
    private fun inAnotherPerson(text: String, tokens: List<Token>, i: Int, n: Int, slice: List<Token>): MarkWord? {
        val owned = slice.firstOrNull { it.text in OWNERS } ?: return null
        val owners = OWNERS.getValue(owned.text)
        fun before(j: Int) = if (j > 0 && joinable(text, tokens, j - 1, 2)) tokens[j - 1].text else null
        val subject = before(i).let { if (it in NE) before(i - 1) else it }
        if (subject != null && subject !in owners) {
            val first = words.candidates(slice[0].text)
            val free = "ils" in owners || subject in BEFORE_AN_ORDER || first.none { it.isVerb() } || first.any { it.isInfinitive(slice[0].text) }
            if (subject in SUBJECTS || subject == "j" || subject == "qui" || !free) return null
            if (first.any { it.isInfinitive(slice[0].text) } && !ownersInfinitive(text, tokens, i, owned.text, owners)) return null
        }
        for (one in listOf("son", "sa")) {
            val theirs = slice.map { token ->
                when (token.text) {
                    "mon", "ton" -> token.copy(text = "son")
                    "ma", "ta" -> token.copy(text = "sa")
                    "mes", "tes", "nos", "vos", "leurs" -> token.copy(text = "ses")
                    "notre", "votre", "leur" -> token.copy(text = one)
                    else -> token
                }
            }
            read(text, tokens, i, n, theirs)?.let { return it }
        }
        return null
    }

    /**
     * Whether the infinitive at [i] can be done by the one [owned] speaks of: « je vais faire mon lit », « aide-moi à faire
     * mon lit », and « il faut faire ton lit », but « elle va faire mon lit » and « peux-tu faire mon lit ? » no.
     */
    private fun ownersInfinitive(text: String, tokens: List<Token>, i: Int, owned: String, owners: Set<String>): Boolean {
        val objects = OWNED_BY.getValue(owned)
        var j = i - 1
        while (j >= 0 && i - j <= OWNER_REACH && joinable(text, tokens, j, 2)) {
            val word = tokens[j].text.let { if ('-' in it) it.substringAfterLast('-') else it }
            if (word in owners || word in objects) return true
            // « Je vous promets de »: « vous » is not the subject.
            val pronoun = (word == "nous" || word == "vous") && j > 0 && tokens[j - 1].text.let { it in SUBJECTS || it == "j" || it in NE }
            if (word == "il" && impersonal(tokens, j + 1, i)) return true
            if (!pronoun && (word in SUBJECTS || word == "j")) return false
            j--
        }
        // « Ma mère va faire mon lit », « qui veut faire mon lit ? ».
        return tokens[i - 1].text !in THEY_WILL && tokens[i - 1].text !in SOMEONE_WANTS
    }

    /** « Il faut », « il va falloir », « il vaut mieux », « il est temps de » between tokens [from] and [until]. */
    private fun impersonal(tokens: List<Token>, from: Int, until: Int): Boolean =
        (from until until).any { k -> words.verbLemmas(tokens[k].text, includeSelf = true).any { it in WITHOUT_SUBJECT } } ||
            (tokens[until - 1].text in OF && (from until until).any { tokens[it].text in ETRE_THIRD })

    /**
     * An expression whose verb has its pronoun after it: « avez-vous l'intention de » (a question), and
     * « dépêchons-nous de », « servez-vous de », « fais-moi confiance » (an order, so not « passez-vous de bonnes vacances ? »).
     */
    private fun beforeItsPronoun(text: String, tokens: List<Token>, i: Int, slice: List<Token>, accept: (MarkWord) -> Boolean): MarkWord? {
        val token = slice[0]
        val pronoun = token.text.substringAfterLast('-')
        val verb = token.copy(text = token.text.substringBefore('-'))
        val rest = slice.drop(1)
        if (pronoun in REFLEXIVE_IMPERATIVE_PRONOUNS && (pronoun == "toi" || markAfter(text, slice.last().end) != '?')) {
            conjugatedExpression(listOf(token.copy(text = "se"), verb) + rest, accept)?.let { return it }
        }
        // « Fais-moi confiance », « donne-lui un coup de main », but « dis-moi que » and « parle-lui de ».
        if (pronoun in OBJECTS_AFTER && rest[0].text !in BARE_PREPOSITIONS && rest[0].text != "que" && rest[0].text != "qu" && markAfter(text, slice.last().end) != '?') {
            conjugatedExpression(listOf(verb) + rest, accept)?.let { return it }
        }
        if (pronoun !in SUBJECTS) return null
        if (slice.size > 2) return conjugatedExpression(listOf(verb) + rest, accept)
        // « veux-tu que », « es-tu sûr », and « avez-vous faim » are read, but not « ne veut-elle que », nor « viens-tu de »
        // and « avez-vous fini », where each word keeps its own card.
        if (rest[0].text in BARE_PREPOSITIONS || (rest[0].text in QUE && i > 0 && tokens[i - 1].text in NE)) return null
        return conjugatedExpression(listOf(verb) + rest) { ' ' in it.term && accept(it) }
    }

    /** « te rends-tu compte », « vous êtes-vous trompé », « s'en va-t-il », « [m'] en veux-tu »: a pronoun, and the verb with its subject after it. */
    private fun questionAfterPronoun(slice: List<Token>, accept: (MarkWord) -> Boolean): MarkWord? {
        val at = if (slice.size > 2 && slice[1].text in EN_Y) 2 else 1
        val verb = slice[at]
        if (if (slice[0].text == "en") verb.text.substringAfterLast('-', "") !in SUBJECTS else !asksItself(slice[0].text, verb.text)) return null
        return conjugatedExpression(slice.take(at) + verb.copy(text = verb.text.substringBefore('-')) + slice.drop(at + 1), accept)
    }

    /** Whether the verb and subject [verb], such as « rends-tu », go with the reflexive [pronoun]. */
    private fun asksItself(pronoun: String, verb: String): Boolean = '-' in verb && verb.substringAfterLast('-') in when (pronoun) {
        "me", "m" -> ONLY_JE
        "te", "t" -> setOf("tu")
        "nous", "vous" -> setOf(pronoun)
        "se", "s" -> THIRD_PERSON
        else -> emptySet()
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
        // « La réunion commence » is a meeting, and « le havre » a haven: the places are La Réunion and Le Havre.
        if (n == 2 && (word.term.startsWith("La ") || word.term.startsWith("Le ")) && !hasCapital(text, tokens[i + 1]) &&
            words.candidates(last).isNotEmpty()
        ) return false
        // « LA RÉUNION COMMENCE » is a meeting too: where all is in capitals, they say nothing. « L'ÎLE DE LA RÉUNION » is the island.
        if (word.term == "La Réunion" && inCapitals(text) && tokens.getOrNull(i - 2)?.text != "île") return false
        // « Un rocher percé par la mer » is any rock with a hole, and « les monts blancs » are any white mountains.
        if ((word.term == "rocher Percé" || (word.term == "mont Blanc" && tokens[i].text == "monts")) && !hasCapital(text, tokens[i + n - 1])) return false
        // « De plus, … » is « moreover », but « rien de plus » is « nothing more ».
        // « triste de même qu'aujourd'hui » is « just as » all the same.
        val sameAs = word.term == "de même" && tokens.getOrNull(i + n)?.text.let { it == "que" || it == "qu" }
        if (word.term in CLAUSE_START && !sameAs && i > 0 && joinable(text, tokens, i - 1, 2) && tokens[i - 1].text !in setOf("et", "mais", "ou")) return false
        // « je sais bien que », « c'est très bien que »: « bien » goes with the word before, so this is not « although ».
        if (word.term.startsWith("bien que") && i > 0 && joinable(text, tokens, i - 1, 2)) {
            val before = tokens[i - 1].text
            if (before in WITH_BIEN || words.verbLemmas(before.substringBefore('-'), includeSelf = true).any { it in BIEN_QUE_VERBS }) return false
        }
        if (tokens[i].text in REFLEXIVE_PRONOUNS && REFLEXIVE.containsMatchIn(word.term) && ' ' in REFLEXIVE.replace(word.term, "").trim() &&
            !reflexiveHere(text, tokens, i, word.term)
        ) return false
        if (word.term in NEEDS_QUE && !queFollows(text, tokens, i + n, word.term)) return false
        val before = if (i > 0 && joinable(text, tokens, i - 1, 2)) tokens[i - 1].text else null
        val following = following(text, tokens, i + n)
        val next = following.firstOrNull()
        // « Il a peur de nouveau », « il se met à nouveau à rire »: again.
        if (next == "nouveau" && (last == "à" || last == "de") && word.term != "quelque chose de + adjectif" && following.getOrNull(1)?.let { w -> words.candidates(w).firstOrNull()?.isNoun() } != true) return false
        // « Elle s'est vouée à lui » and « tu t'es brûlé » are « se vouer » and « se brûler », but « t'es sûr ? » is « tu es sûr ? ».
        if (word.term.startsWith("être ") && before in ONLY_REFLEXIVE && (before != "t" || tokens.getOrNull(i - 2)?.text == "tu")) return false
        // « Nous nous sommes brûlés », « vous ne vous êtes pas brûlé », but « vous, vous êtes brûlé ».
        if (word.term.startsWith("être ") && twice(text, tokens, i, before)) return false
        // « La page a été entièrement mise à jour » and « une fois mise à jour » are « mettre à jour », not the noun.
        if (word.isNoun() && words.candidates(tokens[i].text).any { it.hasParticiple(tokens[i].text) }) {
            val verb = beforeAdverbs(text, tokens, i)
            if (verb in AFTER_ETRE || (verb == "fois" && tokens.getOrNull(i - 2)?.text == "une")) return false
        }
        // « Le noyau sert d'abord à »: « d'abord » is a word of its own there.
        if (last == "d" && next in AFTER_D && next !in STILL_BEFORE[word.term].orEmpty()) return false
        // « Ce qui ne se passe pas de… »: the subject is before « ne ».
        val subject = if (before in NE && i > 1 && joinable(text, tokens, i - 2, 2)) tokens[i - 2].text else before
        if ((before in NOT_AFTER[word.term].orEmpty() || subject in NOT_AFTER[word.term].orEmpty()) && next !in STILL_BEFORE[word.term].orEmpty()) return false
        if (word.term in OWN_CHECK && !constructionFits(text, tokens, i, n, word, before, subject, following)) return false
        // « Le fait que Marie vienne »: after « que » anything can follow.
        if ("+ infinitif" in word.term && "nom" !in word.term && !("/ que +" in word.term && (last == "que" || last == "qu"))) {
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

    /** What comes right after [from], past the spaces: a mark, or the first letter of the next word. */
    private fun markRightAfter(text: String, from: Int): Char? =
        (from until text.length).firstOrNull { !text[it].isWhitespace() }?.let { text[it] }

    /** Whether nothing more is said after [from]: « j'arrive ! », but « j'arrive 5 minutes avant » goes on. */
    private fun clauseEnds(text: String, from: Int): Boolean = markRightAfter(text, from).let { it == null || it in CLAUSE_MARKS || it in CLOSING_MARKS }

    /** Whether tokens [i] on, up to [end], are all that is said there: « oh, mon Dieu ! », « à table ! ». */
    private fun saidByItself(text: String, tokens: List<Token>, i: Int, end: Int): Boolean =
        clauseEnds(text, end) && opensWhatIsSaid(text, tokens, i)

    /** Whether the sentence goes on about what token [i] - 1 names: « la vache, elle dort », « la vache, c'est un animal », « la vache, qui dormait, se leva ». */
    private fun takenUpAgain(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i !in 1 until tokens.size || !commaBetween(text, tokens, i - 1) || markAfter(text, tokens[i].end) == '!') return false
        return tokens[i].text == "elle" || (tokens[i].text in ABOUT_IT && markAfter(text, tokens[i].end) != '?') || (tokens[i].text == "c" && tokens.getOrNull(i + 1)?.text == "est" && tokens.getOrNull(i + 2)?.text in DETERMINERS)
    }

    /** Whether a comma and a noun with its article come before token [i]: « la vache, le cochon », « à table, les enfants ! ». */
    private fun listFollows(text: String, tokens: List<Token>, i: Int): Boolean =
        i in 1 until tokens.size && commaBetween(text, tokens, i - 1) && tokens[i].text in DETERMINERS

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
        if (asksItself(pronoun, verb)) return true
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

    /** Whether [word] is a form of one of [verbs], also with a pronoun after it: « venons-en ». */
    private fun isFormOf(word: String?, verbs: Set<String>): Boolean =
        word != null && words.verbLemmas(word.substringBefore('-'), includeSelf = true).any { it in verbs }

    /** Whether [before] is « nous » or « vous » as the subject of the verb at [i]: « nous tenons », but « il nous tient » and « nous nous tenons ». */
    private fun weOrYou(text: String, tokens: List<Token>, i: Int, before: String?): Boolean =
        ((before == "nous" && tokens[i].text.endsWith("ons")) || (before == "vous" && tokens[i].text.endsWith("ez"))) && !twice(text, tokens, i, before)

    /** Whether [before], the word before token [i], is « nous » or « vous » said twice: « nous nous tenons », « vous ne vous êtes pas ». */
    private fun twice(text: String, tokens: List<Token>, i: Int, before: String?): Boolean {
        if (before != "nous" && before != "vous") return false
        val first = lastBefore(tokens, i - 1, NE)
        return tokens.getOrNull(first)?.text == before && joinable(text, tokens, first, i - first)
    }

    /**
     * Whether [following] goes on as a clause after « ça » or « cela »: « dure », « ne va pas », « te plaît », « l'amuse »,
     * but not « pour toi », « maintenant », « la nuit », or « l'été ».
     */
    private fun clauseFollows(following: List<String>): Boolean {
        val next = following.firstOrNull() ?: return false
        if (next in NE || next == "y" || (next in OBJECTS && next !in DETERMINERS) || next in PERSON) return true
        val hasObject = next == "en" || next in OBJECTS
        val verb = if (hasObject) following.getOrNull(1) ?: return false else next
        if (verb == "été") return false
        val first = words.candidates(verb).firstOrNull()
        return verb !in words.grammar && words.verbLemmas(verb, includeSelf = true).isNotEmpty() && first?.isAdverb() != true && !(hasObject && first?.isNoun() == true)
    }

    /** What tells constructions made of small words from the same words side by side by chance. */
    private fun constructionFits(text: String, tokens: List<Token>, i: Int, n: Int, word: MarkWord, before: String?, subject: String?, following: List<String>): Boolean {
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
                    it.hasParticiple(participle) && (last.text == "avoir" || n == 3 || it.infinitive() in ETRE_MOTION_VERBS)
                }
            }
            // « Il reste du pain », « il reste encore trois jours », but « il reste calme » and « il reste chez nous ».
            "il reste + nom" -> {
                val noun = following.dropWhile { it in STILL || it in NEGATIONS }
                // « Il restera quinze jours chez nous » is someone who stays.
                var time = i + n
                while (time < tokens.size && (tokens[time].text in STILL || tokens[time].text in NEGATIONS || tokens[time].text in OF)) time++
                if (last.text in WILL_STAY && (time until minOf(tokens.size, time + 3)).any { tokens[it].text in LENGTHS }) return false
                val first = noun.firstOrNull()
                if (first == null) following.isEmpty() && digitFollows(text, last.end)
                else (first in DETERMINERS && noun.getOrNull(1) !in SUPERLATIVE) || first in QUANTITIES || words.candidates(first).any { it.isNumber() }
            }
            // « Il y a pensé », « il n'y avait pas songé »: « avoir » is the auxiliary there.
            "il y a", "il y avait" -> {
                val then = following.firstOrNull { w -> w !in INSIDE && words.candidates(w).firstOrNull()?.isAdverb() != true }
                then == null || then in THERE_IS_WRITTEN || (then != "été" && words.candidates(then).firstOrNull()?.hasParticiple(then) != true)
            }
            // « Il faut absolument que tu viennes » is « il faut que ».
            "il faut + infinitif / nom" -> {
                val rest = following.dropWhile { w -> w in INSIDE || words.candidates(w).firstOrNull()?.isAdverb() == true }
                rest.size == following.size || (rest.firstOrNull() != "que" && rest.firstOrNull() != "qu")
            }
            "le temps de + infinitif / que + subjonctif" -> last.text != "que" && last.text != "qu"
            // « On se fait à tout », but « le paiement se fait à la caisse ».
            "se faire à" -> (tokens[i].text != "se" && tokens[i].text != "s") || "idée" in following ||
                before == null || words.candidates(before).firstOrNull()?.isNoun() != true
            // « Je me passe de café », but « la scène se passe de nuit » and « ça s'est passé de la même façon ».
            "se passer de" -> following.take(4).none { it in HOW_OR_WHEN }
            // « Elle vient, d'ailleurs », « il vient d'ailleurs de partir », but « ceux qui viennent d'ailleurs » come from elsewhere.
            "d'ailleurs" -> next in OF || !isFormOf(before, setOf("venir")) || ',' in text.substring(tokens[i - 1].end, tokens[i].start)
            // « Je ne sais pas », « je ne sais pas comment faire », but « je ne sais pas nager » can't.
            "je ne sais pas" -> next == "comment" || !infinitiveSoon(following)
            // « Ne quittez pas, je vous la passe », but « ne quittez pas la salle » and « il ne quitte pas ».
            "ne quittez pas / ne quitte pas" -> opens && (next == null || following.take(3) == listOf("s", "il", "vous") || following.take(3) == listOf("s", "il", "te"))
            // « Vite, appelle la police ! », but « mon voisin appelle la police ».
            "appelez la police ! / appelle la police !" -> opens
            // « Comment vas-tu ? », « comment vas-tu en ce moment ? », but « comment vas-tu faire ? » and « comment vas-tu à l'école ? ».
            "comment allez-vous ? / comment vas-tu ?" ->
                !infinitiveSoon(following) && (next !in setOf("à", "au", "aux", "en", "chez") || following.getOrNull(1) in setOf("ce", "présent"))
            // « Non, c'est beau, j'ai fini » in Québec, but « c'est beau, la neige », « oui, c'est beau », and « c'est trop beau ».
            "c'est beau" -> n == 3 && tokens.getOrNull(i - 1)?.text in REFUSALS
            // « Tu es dans le champ » is wrong, but « les vaches sont dans le champ » in a field, and « on est dans le champ de
            // la caméra » in its view.
            "être dans le champ" -> next !in OF && (tokens[i].text == "être" || before in PEOPLE)
            // « Fais comme tu veux », but « comme tu veux partir, partons » gives a reason.
            "comme tu veux / comme vous voulez" -> !infinitiveSoon(following)
            // « Salut, ça va ? », but « ça va, merci » answers, and « ça va aller » and « comment ça va marcher ? » go on.
            "ça va ?" -> next == null && markRightAfter(text, last.end) == '?'
            // « Et toi ? », « et toi, tu viens ? », but « c'est entre elle et toi » and « et vous partez déjà ? ».
            "et toi ? / et vous ?" -> before == null && next == null && markAfter(text, last.end) == '?'
            // « Qu'est-ce qu'il y a ? », « qu'est-ce qu'il y a encore ? », but « qu'est-ce qu'il y a dans ce sac ? » asks what there is.
            "qu'est-ce qu'il y a ?" -> next == null || (following.size == 1 && next in AGAIN)
            // « Qu'est-ce que c'est ? », « qu'est-ce que c'est que ça ? », but « qu'est-ce que c'est beau ! » exclaims.
            "qu'est-ce que c'est ?" -> next == null || next in QUE || next == "ça"
            // « Bon, je dois y aller », but « je dois y aller en train » has a place in mind.
            "je dois y aller" -> clauseEnds(text, last.end) || next == "maintenant"
            // « C'est tout », « c'est tout ce que je veux », but « c'est tout droit » and « c'est tout petit ».
            "c'est tout" -> next == null || next == "ce" || next == "pour"
            // « Où vas-tu ? », « où allez-vous en vacances ? », but « où vas-tu dormir ? » asks where you will sleep.
            "où vas-tu ? / où allez-vous ?" -> !infinitiveSoon(following)
            // « Qu'est-ce que tu fais ce soir ? », but « qu'est-ce que tu fais semblant de lire ? » and « qu'est-ce que tu fais cuire ? ».
            "qu'est-ce que tu fais ? / qu'est-ce que vous faites ?" -> next != "semblant" && !infinitiveSoon(following)
            // « Ils viennent tous les deux à Paris », but « tous les deux ou trois jours » and « tous les deux à trois ans ».
            "tous les deux / toutes les deux" -> (next != "ou" && next != "à") || following.getOrNull(1)?.let { w -> words.candidates(w).any { it.isNumber() } } != true ||
                (next == "à" && following.getOrNull(2).let { it !in LENGTHS || it == "heure" || it == "heures" })
            // « J'arrive ! », « oui, j'arrive », but « quand j'arrive » and « j'arrive à Lyon ».
            "j'arrive !" -> clauseEnds(text, last.end) && (before == null || before in BEFORE_SAID_ALONE)
            // « Changer de train », but « changer des pneus »; « manquer de temps », but « manquer des cours ».
            "changer de" -> last.text !in CONTRACTED && next != "la" && next != "l"
            // « Ce mur sert de limite », but « servir des fruits », « il sert de la soupe », and « il sert de plus en plus ».
            "servir de" -> last.text !in CONTRACTED && next !in AFTER_SERVIR && !infinitiveSoon(following)
            // « On ne peut manquer de voir » is « fail to ».
            "manquer de + nom" -> last.text != "des" && !infinitiveSoon(following)
            // « Fermé faute de clients », but « une faute de frappe » and « une grosse faute d'orthographe ».
            "faute de + nom / infinitif" -> before !in DETERMINERS && before !in BEFORE_A_FAULT
            // « En étant à l'origine de » is « en » + a participle, « en été à Paris » the season, and « il s'en fut à toute bride » « s'en aller ».
            "en être à + infinitif / nom" -> before != "s" && tokens[i + 1].text != "étant" && tokens[i + 1].text != "été" && !isPlace(following) && !(next == "la" && following.getOrNull(1) == "fois")
            "quelque chose de + adjectif" -> last.text !in CONTRACTED && next !in DETERMINERS
            // « J'en ai pour une heure », but « j'en ai pour toi ».
            "en avoir pour…" -> next !in STRONG_PRONOUNS && ((next !in OF_THEIRS) || following.take(4).any { it in LENGTHS })
            // « On ne peut plus clair », but « on ne peut plus entrer » and « on ne peut plus rien faire ».
            "on ne peut plus + adjectif" -> next != null && !infinitiveSoon(following)
            // « Ce n'est pas que je m'ennuie », but « ce n'est pas que pour toi ».
            "ce n'est pas que + subjonctif" -> following.drop(1).any { w -> words.candidates(w).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(w) } == true }
            // « Pas question de partir ! », but « ce n'est pas question de goût ».
            "il n'est pas question de + infinitif / que + subjonctif" -> tokens[i].text != "pas" || before == null
            // « Se mettre à l'aise », « à l'abri », « à sa place » say where or how, not what is started.
            "se mettre à" -> !isPlace(following) && next !in setOf("côté", "part", "plat", "nu")
            // « Il me casse les pieds », « il casse les pieds de tout le monde », but « il a cassé les pieds de la table ».
            "casser les pieds (à qqn)" -> next !in OF || following.none { it in WITH_FEET }
            // « Je tiens à vous remercier », « elle tient à toi », « je tiens à mes amis », but « il tient à la main », « je le tiens à distance », and
            // « s'en tenir à la loi » (to keep to it).
            "tenir à + infinitif / nom" -> before != "en" && last.text !in CONTRACTED && (tokens[i].text == "tenir" || ((before !in OBJECTS || weOrYou(text, tokens, i, before)) && (next in STRONG_PRONOUNS || (next in POSSESSIVES && (subject in SPEAKING || subject in ONLY_JE) && !isPlace(following)) || infinitiveSoon(following))))
            // « Ce livre est à lire », but « c'est à dire » for « c'est-à-dire », and « c'est à partir de lundi ».
            "être à + infinitif" -> (next != "dire" || (before != "c" && before != "ce")) && (next != "partir" || following.getOrNull(1) !in OF)
            // « Je viens de rentrer », but « je viens de Londres » and « ce mot vient d'une racine latine ».
            "venir de" -> if (next != null) infinitiveSoon(following) else i + n == tokens.size || !joinable(text, tokens, i + n - 1, 2)
            // « J'ai tout essayé, rien à faire », but « tu n'auras presque rien à faire ».
            "rien à faire" -> opens || (before in THERE_BE && tokens.getOrNull(i - 2)?.text == "y")
            // « Dis-moi où est la gare », but « la ville où est la gare » and « le champ où sont tombés nos frères ».
            // At the start of a question it can be anyone: « où est Paris ? », « où est maman ? », but not « où est né Victor Hugo ? ».
            // A name with a capital is one too: « je ne sais pas où est Marie ».
            "où est… ? / où sont… ?" -> (next == null || text[tokens[i + n].start].isUpperCase() || next in DETERMINERS || next in AFTER_WHERE_IS || (opens && words.candidates(next).none { it.hasParticiple(next) })) &&
                before?.let { words.candidates(it).firstOrNull()?.isNoun() } != true
            // « Même s'il pleut », but « ils s'en vont, et même s'en vantent » and « sans savoir même s'il viendra ».
            "même si" -> (last.text != "s" || next in IL_ILS) && before?.let { words.verbLemmas(it, includeSelf = true).any { verb -> verb in WONDERING } } != true
            // « Les villes ainsi que les villages », but « c'est ainsi que tout commence » and « ce n'est pas ainsi que ».
            "ainsi que" -> {
                val est = lastBefore(tokens, i, BEFORE_THUS)
                before != "est-ce" && (tokens.getOrNull(est)?.text !in ETRE_THIRD || tokens.getOrNull(lastBefore(tokens, est, NE))?.text !in CE)
            }
            // « Le train plutôt que la voiture », but « je crois plutôt que tu as tort » and « c'est plutôt que j'ai peur ».
            "plutôt que (de)" -> next == "de" || next == "d" || before == null || words.candidates(before).any { it.isInfinitive(before) } ||
                (words.verbLemmas(before).none { it in THINKING } && (before !in ETRE_THIRD || tokens.getOrNull(i - 2)?.text !in CE))
            // « C'était trop bien ! », but « il n'y a que trop bien réussi » and « elle est trop bien élevée ».
            "trop bien" -> (opens || before in ETRE_AUX || before in AROUND_ETRE) && (next == null || next in DETERMINERS)
            // « On rentre, vu qu'il pleut », but « on n'a jamais vu qu'elle », « avez-vous vu que », and « à peine l'avait-il vu que ».
            "vu que" -> beforeAdverbs(text, tokens, i)?.substringBefore('-') !in HAVING
            // « Attention à la marche » and « fais bien attention à toi », but « sans prêter attention à ces bruits ».
            "attention à" -> opens || (maxOf(0, i - 2) until i).any { "faire" in words.verbLemmas(tokens[it].text, includeSelf = true) }
            // « Il a plu toute la nuit », but « le film a plu à tout le monde ».
            "pleuvoir" -> last.text != "plu" || !WordSenses.pleases(text, tokens, i + n - 1)
            "plaire" -> last.text != "plu" || WordSenses.pleases(text, tokens, i + n - 1)
            // « Il lit tout le temps », « il parle tout le temps de toi », but « tout le temps perdu », « tout le temps que tu veux »,
            // « prendre tout le temps de réfléchir », and « tu as tout le temps ». « On a tout le temps des problèmes » and « il y en a tout le temps » are always.
            "tout le temps" -> next !in OF_TIME && (next != null || before !in AVOIR_AUX || tokens.getOrNull(i - 2)?.text in EN_Y) && (next !in OF || when {
                before == null || before in DURING -> false
                before in AVOIR_AUX -> (following.getOrNull(1) != "monde" || tokens.getOrNull(i - 2)?.text == "y") && !infinitiveSoon(following.drop(1))
                else -> words.verbLemmas(before, includeSelf = true).let { verbs -> verbs.isNotEmpty() && verbs.none { it in TAKING_TIME } }
            })
            // « Il pleut de nouveau », « il y a de nouveau du bruit », but « qu'est-ce qu'il y a de nouveau ? », « ce qu'il y a de nouveau
            // dans cette version », and « quelqu'un de nouveau »: new.
            "de nouveau" -> (before != "un" || tokens.getOrNull(i - 2)?.text != "quelqu") &&
                !(tokens.getOrNull(i - 2)?.text == "y" && before?.substringBefore('-') in THERE_BE && (i - 4..i - 3).any { tokens.getOrNull(it)?.text in QUE } &&
                    (if (next == null) !digitFollows(text, last.end) else next in WHERE_NEW))
            // « Merci ! — De rien. », but « elle ne se souvient de rien », « comme si de rien n'était », and « de tout et de rien ».
            "de rien" -> opens && before != "et" && next == null
            // « À plus ! », « bon, à plus les amis », but « à plus de cent mètres », « à plus grande échelle », and « prêt à plus ».
            "à plus / A+" -> (opens || before in BEFORE_BYE) && (next == null || next == "dans" || next == "tout" || (next in DETERMINERS && next !in OF))
            // « Tant qu'il pleut », « tant que ça dure », but « en tant qu'ami » (as a friend), « tu l'aimes tant que ça ? » (that
            // much), « j'en ai tant que je m'y perds » (so many), and « tant que faire se peut ».
            "tant que" -> before != "en" && next != "faire" && (next !in THAT || clauseFollows(following.drop(1))) && !(before in AVOIR_AUX && tokens.getOrNull(i - 2)?.text == "en")
            // « Lâche pas ! », « lâche pas la patate ! » cheer someone on. « Il ne te lâche pas » and « ne lâche pas la corde » don't let go.
            "lâche pas ! / lâchez pas !" -> (next == null || (next == "la" && following.getOrNull(1) == "patate")) && (opens || before in BEFORE_LETS_GO || (before in NE && subject == before))
            // « Pour finir, on a mangé un dessert », « pour finir il a dit oui », but « pour finir à temps » and « une heure pour finir ».
            "pour finir" -> opens && (next == null || next in SUBJECTS || next == "j")
            // « Au fait, tu viens ? », but « au fait des dangers », « grâce au fait que », « venons-en au fait », and « vous voilà au fait ».
            // « Comment ça va, au fait ? » is often written without its comma.
            "au fait" -> next !in OF && next !in QUE && before !in BEFORE_THE_FACT && (!isFormOf(before, TO_THE_FACT) ||
                (next == null && before?.let { '-' !in it && isFormOf(it, COMING) && words.candidates(it).none { verb -> verb.isInfinitive(it) } } == true && markAfter(text, last.end) == '?'))
            // « Au pire, on prendra un taxi », but « prépare-toi au pire », « elle a échappé au pire et », and « au pire moment ».
            // « On attendra au pire dix minutes » says how long.
            "au pire" -> next?.let { w -> words.candidates(w).firstOrNull()?.isNoun() } != true && (opens || digitFollows(text, last.end) || next in A_OR_ONE || (next != null && words.candidates(next).any { it.isNumber() }) ||
                (next != null && next !in OF && next !in QUE && next != "qui" && !isFormOf(before, TO_THE_WORST)))
            // « Je suis brûlé », « tu vas être brûlé » (worn out) are said of someone, « le rôti est brûlé », « il doit être brûlé » of a roast.
            "être brûlé" -> n == 2 && (subject in SPEAKING || subject == "t" || tokens[i].text.substringAfter('-', "") in SPEAKING ||
                (tokens[i].text == "être" && (before == null || (maxOf(0, i - SUBJECT_REACH) until i).any { tokens[it].text in SPEAKING || tokens[it].text in ONLY_JE })))
            // « C'est chaud ! », « c'est chaud de finir à temps » (it's tricky), but « ne touche pas, c'est chaud » speaks of heat.
            "c'est chaud" -> n == 3 && startsSentence(text, tokens[i].start) && (next == null || next in OF)
            // « J'en veux à mon frère », « tu m'en veux ? », but « je m'en veux » is « s'en vouloir », and « t'en veux un ? » wants one.
            "en vouloir (à qqn)" -> {
                // « Il ne peut pas m'en vouloir », but « il ne faut pas t'en vouloir » is « s'en vouloir » too.
                val infinitive = last.text == "vouloir"
                val reach = if (infinitive) i - 3 downTo i - WISH_REACH - 2 else i - 2 downTo i - SUBJECT_REACH
                val at = reach.firstOrNull { k -> tokens.getOrNull(k)?.text?.let { it in OTHER_THAN_JE || it in OTHER_THAN_TU } == true && joinable(text, tokens, k, i - k + 1) }
                // « M'en veux-tu ? »
                val asked = tokens[i + 1].text.substringAfterLast('-', "").takeIf { it in SUBJECTS }
                val who = asked ?: at?.takeIf { !infinitive || (it + 1 until i).none { k -> "falloir" in words.verbLemmas(tokens[k].text) } }?.let { tokens[it].text }
                val verb = tokens[i + 1].text.substringBefore('-')
                val clause = (maxOf(0, i - CLAUSE_REACH) until i).filter { joinable(text, tokens, it, i - it + 1) }.map { tokens[it].text }
                // « Ta sœur va t'en vouloir »: a noun is the subject.
                val someone = infinitive && who == null && tokens.getOrNull(lastBefore(tokens, i - 1, NEGATIONS))?.text in THEY_WILL
                when (before) {
                    // « Il ne faut pas m'en vouloir », « arrête de m'en vouloir », but « je ne peux pas m'empêcher de m'en vouloir ».
                    "me", "m" -> who !in ONLY_JE && (who != null || !infinitive || someone || "faut" in clause || clause.none { it in ONLY_JE })
                    "te", "t" -> if (who == null) last.text != "veux" && (!infinitive || someone) else who != "tu"
                    // « Elle nous en veut », « personne ne vous en veut », but « nous en voulons », « vous en voulez », and
                    // « certains d'entre nous en veulent » want some, and « vous allez vous en vouloir » is « s'en vouloir ».
                    "nous", "vous" -> !verb.endsWith(if (before == "nous") "ons" else "ez") &&
                        (if (infinitive) someone || (who != null && who != before) else tokens.getOrNull(i - 2)?.text !in BEFORE_US)
                    "lui", "leur" -> true
                    // « À qui en veux-tu ? »
                    "qui" -> asked != null && tokens.getOrNull(i - 2)?.text == "à"
                    else -> last.text == "à" || last.text in CONTRACTED
                }
            }
            // « Allez, on y va ! », but « on y va en voiture » and « quand on y va ».
            "on y va !" -> next == null && (before == null || before in BEFORE_LETS_GO)
            // « Ça suffit ! », « ça suffit comme ça », but « ça suffit pour deux ».
            "ça suffit !" -> next == null || next == "comme" || next == "maintenant"
            // « Un cinq à sept entre collègues », but « ouvert de cinq à sept » and « cinq à sept personnes » count.
            "cinq à sept" -> before != "de" && (before in DETERMINERS || before == "au" || next?.let { w -> words.candidates(w).firstOrNull()?.isNoun() } != true)
            // « La petite souris est passée » for a tooth, but « une petite souris grise » is a small mouse.
            "petite souris" -> before == "la" || (before == null && next == null)
            // « Tu viens ? — Et comment ! », but « et comment vas-tu ? » asks.
            "et comment !" -> next == null && markAfter(text, last.end) != '?'
            // « Sur ce, je vous laisse », but « assieds-toi sur ce tabouret ».
            "sur ce" -> opens && (next == null || next in SUBJECTS || next == "j")
            // « Il n'est pas bête, loin de là », but « il habite loin de là ».
            "loin de là" -> opens
            // « Pas de bol ! », « c'est pas de bol », but « il n'y a pas de bol dans le placard ».
            "pas de bol !", "pas de veine !" -> next == null && (opens || isFormOf(before, setOf("être")))
            // « Je rentre, surtout que demain je travaille », but « je veux surtout que tu viennes ».
            "surtout que" -> opens
            // « Il a vu rouge », but « un voyant rouge ».
            "voir rouge" -> tokens[i].text != "voyant"
            // « J'ai pris part à la course », but « le train que je prends part à midi ».
            "prendre part (à qqch)" -> before !in SUBJECTS && before != "j" || tokens.getOrNull(i - 2)?.text !in QUE || tokens[i].text.startsWith("prenn")
            // « Il va passer pour un idiot », but « il va passer pour prendre son livre ».
            "passer pour" -> !infinitiveSoon(following)
            // « Ça veut dire oui », « ça voudrait dire que… », but « je voudrais dire un mot ».
            "vouloir dire" -> !tokens[i].text.startsWith("voudr") || before in THINGS
            // « Tu viens pour vrai ? », but « il tient ce récit pour vrai » and « tenir pour vrai ».
            "pour vrai" -> (maxOf(0, i - SUBJECT_REACH) until i).none { joinable(text, tokens, it, i - it + 1) && isFormOf(tokens[it].text, HOLDING) }
            // « On peut voir la carte ? » asks for the menu, but « la carte postale » and « la carte de crédit » are cards of their own.
            // « La carte du restaurant » is its menu too, but « la carte du monde » and « la carte du métro » are maps.
            // [following] ends before a name, and « SIM » looks like one, so the word after it is read here.
            "la carte / le menu" -> last.text != "carte" || when (val after = tokens.getOrNull(i + n)?.takeIf { joinable(text, tokens, i + n - 1, 2) }?.text) {
                "du" -> following.getOrNull(1) in MENU_OF
                else -> after !in OTHER_CARDS
            }
            // « La vache ! », « oh la vache, c'est cher ! », but « la vache mange », « la vache, elle dort », and « la vache, le cochon et la poule ».
            "la vache !" -> saidByItself(text, tokens, i, last.end) && !listFollows(text, tokens, i + n) && (before != null || !takenUpAgain(text, tokens, i + n))
            // « Mon Dieu ! », « mon Dieu, tu m'as fait peur ! », « mon Dieu que c'est beau ! », but « il a prié mon Dieu ».
            "mon Dieu !" -> saidByItself(text, tokens, i, last.end) || ((next in QUE || next == "comme") && opensWhatIsSaid(text, tokens, i))
            // « C'est pas vrai ! », « c'est pas vrai, ça ! ».
            "c'est pas vrai !" -> saidByItself(text, tokens, i, if (next in THAT) tokens[i + n].end else last.end)
            "ça alors !", "voyons donc !", "pas question !", "t'inquiète" -> saidByItself(text, tokens, i, last.end)
            // « Dis donc, tu as grandi ! », « dis donc, toi ! », « c'est cher, dis donc », but « dis donc à ta sœur de venir » and « tu le dis donc ».
            "dis donc / dites donc" -> clauseEnds(text, if (next == "toi" || next == "vous") tokens[i + n].end else last.end) && before !in PRONOUNS_BEFORE_VERB
            // « Quel dommage que tu partes ! », « quel dommage pour eux ! », but « quel dommage a-t-il causé ? ».
            "quel dommage !" -> next == null || next in QUE || next == "de" || next == "d" || next == "pour"
            // « À table ! », « à table, les enfants ! », but « on est quatre à table » and « à table, on parle peu ».
            "à table !" -> saidByItself(text, tokens, i, last.end) && (markRightAfter(text, last.end) != ',' || listFollows(text, tokens, i + n))
            // « C'est pas mal », « pas mal du tout, ton gâteau », but « pas mal de monde », « je n'ai pas mal », « ça ne fait pas mal », and « je m'en fiche pas mal ».
            "pas mal" -> !isFormOf(before, setOf("avoir", "faire", "ficher", "foutre", "moquer")) && before != "même" &&
                (next == null || next in AFTER_NOT_BAD || (next == "du" && following.getOrNull(1) == "tout") || (next in DETERMINERS && next !in OF))
            // « Il s'est pris un râteau », « j'ai pris une gamelle avec mon vélo », but « prends un râteau » and « il prend une gamelle, une cuillère » are the things.
            "prendre un râteau", "prendre une gamelle" -> before in ONLY_REFLEXIVE || tokens[i].text in ONLY_REFLEXIVE ||
                !(((opens || before in BEFORE_AN_ORDER) && tokens[i].text in TAKE_IT) || listFollows(text, tokens, i + n) || (next == "et" && following.getOrNull(1).let { it !in SUBJECTS && it != "j" }) ||
                    (next == "dans" && following.take(4).none { it in WHERE_ONE_FALLS }))
            // « C'est du nougat, cet exercice ! », « c'est du nougat pour toi », but « goûte, c'est du nougat » is the sweet.
            "c'est du nougat" -> next == "pour" || (next == null && markRightAfter(text, last.end).let { it == null || markAfter(text, last.end) == '!' })
            // « Être à la traîne », « à la traîne du peloton », but « pêcher à la traîne » and « à la traîne de la mariée ».
            "à la traîne" -> !isFormOf(before, setOf("remorquer", "accrocher")) && before != "filet" &&
                (maxOf(0, i - FISHING_REACH) until i).none { tokens[it].text == "pêche" || isFormOf(tokens[it].text, setOf("pêcher")) } &&
                !(next in OF && following.drop(1).take(2).any { it in WITH_A_TRAIN })
            // « Il prend la tangente à la première question », but « la tangente au cercle » and « à la courbe » are geometry.
            "prendre la tangente" -> following.take(4).none { it in WITH_A_TANGENT }
            // « Un projet mal barré », but « on a mal barré la porte ».
            "être mal barré" -> tokens[i].text != "mal" || !isFormOf(before, setOf("avoir"))
            // « La lanterne rouge du classement », but « une lanterne rouge » and « la lanterne rouge du jardin » are lamps.
            "la lanterne rouge" -> before !in NOT_THE_LAST_ONE && !(next in OF_THE && following.getOrNull(1) in WITH_A_LAMP)
            // « Mettre un bémol à ses critiques », but « un bémol devant la note » and « à la clé » are music.
            "mettre un bémol (à)" -> next != "devant" && following.take(3).none { it == "clé" || it == "clef" || it == "portée" }
            // « Il a l'étoffe d'un chef », but « elle a l'étoffe de sa robe » is the fabric.
            "avoir l'étoffe de" -> next !in OF_THEIRS && next !in OF_FABRIC
            // « À la tienne ! », but « je préfère ma voiture à la tienne ».
            "à la tienne ! / à la vôtre !" -> saidByItself(text, tokens, i, last.end)
            // « Merci, à la prochaine ! », but « on descend à la prochaine station ».
            "à la prochaine" -> next == null && (opens || before in BEFORE_BYE)
            // « Au voleur ! », « il a crié au voleur », but « le juge a parlé au voleur ».
            "au voleur !" -> next == null && (opens || isFormOf(before, setOf("crier")))
            // « Au feu ! », « au feu, les pompiers ! », « il a crié au feu », but « au feu, tournez à gauche » is at the lights.
            "au feu !" -> next == null && (isFormOf(before, setOf("crier", "hurler")) || (opens && (markRightAfter(text, last.end) == '!' || (tokens.getOrNull(i + n)?.text == "les" && listFollows(text, tokens, i + n) && markAfter(text, last.end) == '!')))) ||
                (opens && next == "les" && following.getOrNull(1) == "pompiers")
            // « Salut, à ce soir ! », but « de midi à ce soir » and « la réunion est reportée à ce soir ».
            "à ce soir" -> opens || before in BEFORE_BYE || before == "ben" || before == "dis"
            // « Du calme ! », « du calme, les enfants ! », « du calme, tout va bien », but « je veux du calme » and « du calme, de l'espace, une vue ».
            "du calme !" -> (opensWhatIsSaid(text, tokens, i) && next == "les" && markAfter(text, last.end) == '!') || saidByItself(text, tokens, i, last.end) &&
                (markRightAfter(text, last.end) == '!' || (startsSentence(text, tokens[i].start) && (markAfter(text, last.end) == '!' || !listFollows(text, tokens, i + n))))
            // « Il viendra, bien entendu », « il a bien entendu refusé », « il y a bien entendu des exceptions », « c'est bien entendu un problème », but « j'ai bien entendu le bruit »
            // and « c'est bien entendu ».
            "bien entendu" -> when {
                before == null -> true
                isFormOf(before, setOf("avoir")) -> next != null && (tokens.getOrNull(i - 2)?.text == "y" || next in NEGATIONS || next in NEVER_HEARD) || next != null && words.candidates(next).firstOrNull()?.hasParticiple(next) == true
                isFormOf(before, setOf("être")) -> next != null && next !in QUE
                else -> before !in NOT_HEARD
            }
            // « On ne parle jamais de la vie en prison », « il ne se plaint jamais de la vie ».
            "jamais de la vie !" -> !isFormOf(before, ABOUT_LIFE)
            // « Remets ton pull à l'endroit », but « à l'endroit où il est tombé » and « à l'endroit prévu » are a place.
            "à l'endroit" -> next == null || next in AFTER_RIGHT_WAY_ROUND
            // « Il sort à l'instant », but « à l'instant où il sort » and « à l'instant même où il sort » say when.
            "à l'instant" -> next != "où" && next != "précis" && !(next == "même" && following.getOrNull(1) == "où")
            // « Un pain à l'ancienne », but « à l'ancienne gare » is the former station.
            "à l'ancienne" -> next == null || words.candidates(next).firstOrNull()?.isNoun() != true
            // « Manger à la carte », but « collé à la carte routière » and « à la carte du restaurant ».
            "à la carte" -> next !in OTHER_CARDS && next !in OF && next != "rouge"
            // « Un vélo à vendre », « c'est à louer », but « il songe à vendre », « dur à vendre », and « une heure à vendre des fleurs ».
            "à vendre", "à louer" -> next !in DETERMINERS && next !in OBJECTS && (before == null || before in NEGATIONS || before in STILL || before == "chose" ||
                isFormOf(before, setOf("être")) || words.candidates(before).firstOrNull()?.isNoun() == true)
            // « Ne t'en fais pas, ça arrive », « ça arrive à tout le monde », but « ça arrive demain » is on its way.
            "ça arrive" -> next == null || next in AFTER_IT_HAPPENS
            // « Avant tout, vérifiez », « c'est avant tout pratique », « c'est avant tout affaire de goût », but « avant tout achat » is before any purchase.
            "avant tout" -> next == null || isFormOf(before, setOf("être", "rester")) || words.candidates(next).firstOrNull()?.isNoun() != true
            // « Fais-le comme ça », « comme ça, c'est prêt », but « comme ça fait longtemps ! » and « comme ça t'arrange » have « ça » as the subject. « Comme ça nous serons prêts » hasn't.
            "comme ça" -> next == "nous" && following.getOrNull(1)?.endsWith("ons") == true || next == "vous" && following.getOrNull(1)?.endsWith("ez") == true || !(opens && next in AFTER_AS_IT || next in OBJECTS && next != "la" && next != "l" && next != "les" && next != "le")
            // « Des visites à la une », but « à la une, à la deux, à la trois ! » counts.
            "à la une" -> (0..2).any { tokens.getOrNull(i + n + it)?.text != COUNTING_ON[it] }
            // « De retour à Paris », but « pas de retour en arrière » is no going back.
            "de retour" -> !(next == "en" && following.getOrNull(1) == "arrière")
            // « Des fleurs par-ci, par-là » is here and there.
            "par là" -> next != "même" && tokens.getOrNull(i - 1)?.text?.endsWith("ci") != true
            // « Il a du bon sens », but « il a un bon sens de l'humour », and « dans le bon sens » is the right way.
            "bon sens" -> !(before == "le" && tokens.getOrNull(i - 2)?.text == "dans") && !(next in OF && following.drop(1).take(2).any { it in SENSES_OF })
            // « Il est parti, du moins je crois », but « il y a du plus et du moins » is more and less.
            "du moins" -> before != "et" || tokens.getOrNull(i - 2)?.text != "plus"
            // « Elle est sortie avec lui », but « une sortie avec l'école » is an outing.
            "sortir avec" -> tokens[i].text != "sortie" || before !in DETERMINERS && before != "en"
            // « C'est un jeu d'enfant », but « des jeux d'enfants » are games.
            "jeu d'enfant" -> tokens[i].text == "jeu" && last.text == "enfant" && before !in A_CERTAIN
            // « Pour commencer, une soupe », « je prends une salade pour commencer », but « il est trop tard pour commencer ».
            "pour commencer" -> (opens || next == null) &&
                (startsSentence(text, tokens[i].start) || (1..4).none { tokens.getOrNull(i - it)?.text in UNTIL_ONE_CAN_START })
            // « Hé, pas si vite ! », but « ne cours pas si vite ».
            "pas si vite !" -> opens
            // « Maintenant que tu es là », but « c'est maintenant que ça commence », « je sais maintenant que c'est vrai », and « plus maintenant que par le passé ».
            "maintenant que" -> next !in THAN_BEFORE && before !in THERE_IT_IS && !isFormOf(before, BEFORE_WHAT_IS_KNOWN)
            // « Tu parles ! », « tu parles, il dort ! », « tu parles d'une surprise ! », but « tu parles trop », « de quoi tu parles ? », « tu parles, je t'écoute »,
            // and « je parle, tu parles ».
            "tu parles !" -> (opens || before in CRIES) && !(commaBetween(text, tokens, i + n - 1) && tokens[i + n].text in THE_OTHER_ONE && markAfter(text, last.end) != '!') && tokens.getOrNull(i - 1)?.text != "parle" && markRightAfter(text, last.end) != '?' &&
                ((next == null && clauseEnds(text, last.end) && !text.substring(last.end).isBlank()) || (next == "d" && following.getOrNull(1) in A_OR_ONE && markAfter(text, last.end) == '!'))
            // « Bien joué ! », but « il a bien joué son rôle ».
            "bien joué !" -> opensWhatIsSaid(text, tokens, i)
            // « — Il est plus jeune que toi. — Et alors ? », but « et alors il est parti » and « et alors… ».
            "et alors ?" -> before == null && next == null && markRightAfter(text, last.end).let { it != ',' && it != '…' } && !text.startsWith("..", last.end)
            // « Pas de souci, je m'en occupe », but « ne te fais pas de souci » and « pas de souci à se faire ».
            "pas de souci" -> opensWhatIsSaid(text, tokens, i) && next != "à"
            // « Ne t'inquiète pas », « vous inquiétez pas ! », but « ça ne t'inquiète pas ? », « vous ne vous inquiétez pas », and « son état t'inquiète pas ? ».
            "ne t'inquiète pas / ne vous inquiétez pas" -> before !in THIRD_PERSON && before !in THAT && before !in QUE && before != "qui" && before != "vous" &&
                (tokens[i].text == "ne" || opensWhatIsSaid(text, tokens, i)) && markRightAfter(text, last.end) != '?'
            // « T'inquiète, ça va aller », but « ça va aller vite » and « ça va aller mieux ».
            "ça va aller" -> next == null || next == "maintenant"
            // « Oui, c'est ça », but « c'est ça le problème », « c'est ça que je veux », and « c'est ça, la vie ».
            "c'est ça" -> saidByItself(text, tokens, i, last.end) && !listFollows(text, tokens, i + n)
            // « Bonne journée ! », « je vous souhaite une bonne journée », « passez une bonne soirée ! », but « ce fut une bonne journée ».
            // « J'ai bon appétit » says one is hungry, « quelle bonne soirée ! » and « tu as fait bonne route ? » how it went.
            in GREETINGS -> before !in AVOIR_AUX && before !in DETERMINERS && before != "quel" && before != "quelle" &&
                !(word.term == "bonne route !" && isFormOf(before, setOf("faire")) && markRightAfter(text, last.end) != '!') ||
                (maxOf(0, i - WISH_REACH) until i).any { "souhaiter" in words.verbLemmas(tokens[it].text, includeSelf = true) } ||
                tokens.getOrNull(i - 2)?.let { it.text in PASS_IT && startsSentence(text, it.start) } == true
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

    /** The word before token [i], past the adverbs right before it: « été » in « a été entièrement mise à jour ». */
    private fun beforeAdverbs(text: String, tokens: List<Token>, i: Int): String? {
        var j = i - 1
        while (j >= 0 && i - j <= ADVERBS_REACH && joinable(text, tokens, j, 2)) {
            val word = tokens[j].text
            if (word !in BEFORE_PARTICIPLE && words.candidates(word).firstOrNull()?.isAdverb() != true) return word
            j--
        }
        return null
    }

    /** The last token before [i] that isn't one of [skipped]. */
    private fun lastBefore(tokens: List<Token>, i: Int, skipped: Set<String>): Int {
        var j = i - 1
        while (j >= 0 && tokens[j].text in skipped) j--
        return j
    }

    /** « à [l'aise] », « à [sa place] »: where or how, not what. */
    private fun isPlace(following: List<String>): Boolean = following.firstOrNull() in PLACE_ARTICLES && following.getOrNull(1) in PLACES

    private fun isImparfait(word: String): Boolean =
        word !in PRESENT_IN_AIT && IMPARFAIT_ENDINGS.any { word.endsWith(it) } && words.candidates(word).firstOrNull()?.isVerb() == true

    /** [word] as a masculine singular, for « elle est contente de » and « forts de »: the longest ending first. */
    private fun unagreed(word: String): List<String> = when {
        word.endsWith("es") -> listOf(word.dropLast(2), word.dropLast(1))
        word.endsWith("e") || word.endsWith("s") -> listOf(word.dropLast(1))
        else -> emptyList()
    }

    /** The first expression that [slice] is with its verb in the infinitive and that [accept] takes. */
    private fun conjugatedExpression(slice: List<Token>, accept: (MarkWord) -> Boolean): MarkWord? {
        fun card(key: String): MarkWord? = words.lookupExpression(key)?.takeIf(accept)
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
                        card("$ne $clitics$lemma $rest")?.let { return it }
                        if (slice.last().text in ELIDED_FINAL) card("$ne $clitics$lemma ${rest}e")?.let { return it }
                    }
                }
                // « Elle n'a cessé de pleurer ».
                if (slice.size > verbAt + 2 && slice[verbAt].text in AVOIR_AUX) {
                    val tail = slice.drop(verbAt + 2).joinToString(" ") { it.text } + if (slice.last().text in ELIDED_FINAL) "e" else ""
                    for (lemma in words.verbLemmas(slice[verbAt + 1].text, includeSelf = true)) card("ne $clitics$lemma $tail")?.let { return it }
                }
                withPas(slice, verbAt, clitics, accept)?.let { return it }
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
                    card(negKey)?.let { return it }
                }
            }
        }
        // « je sais pas quoi dire », as people say it.
        if (slice[1].text == "pas") withPas(slice, 0, "", accept)?.let { return it }
        // Periphrastic « venir de / d' » (« vient de », « venait d' ») and « être en train de / d' ».
        if (slice.size == 2 && (slice[1].text == "de" || slice[1].text == "d")) {
            if ("venir" in words.verbLemmas(first)) {
                card("venir de")?.let { return it }
            }
        }
        if (slice.size == 4 && slice[1].text == "en" && slice[2].text == "train" && (slice[3].text == "de" || slice[3].text == "d")) {
            if ("être" in words.verbLemmas(first)) {
                card("être en train de")?.let { return it }
            }
        }
        // Simple-tense verbal expressions (« j'ai beau », « il fait semblant », « elle a envie de »).
        if (slice.size >= 3 || slice[1].text !in BARE_PREPOSITIONS || isMisleadingAlone(slice, 0)) {
            val rest = slice.drop(1).joinToString(" ") { it.text }
            val restElided = if (slice.last().text in ELIDED_FINAL) "${rest}e" else null
            if (first in ETRE_AUX) agreedAfterEtre(slice.drop(1), accept)?.let { return it }
            for (lemma in words.verbLemmas(first)) {
                card("$lemma $rest")?.let { return it }
                if (restElided != null) card("$lemma $restElided")?.let { return it }
            }
        }
        // « Forte de son expérience », « forts de cette victoire ».
        if (slice.size == 2 && first in FORT) {
            card("fort ${slice[1].text}${if (slice[1].text == "d") "e" else ""}")?.let { return it }
        }
        // Compound-tense non-reflexive verbal expressions (« il a eu beau », « elle a fait semblant », « il a pris soin de »).
        if (slice.size >= 3 && first in COMPOUND_AUX) {
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (slice.last().text in ELIDED_FINAL) "${tail}e" else null
            if (slice[1].text == "été") agreedAfterEtre(slice.drop(2), accept)?.let { return it }
            if (slice.size >= 4 || slice[2].text !in BARE_PREPOSITIONS || (first in AVOIR_AUX && isMisleadingAlone(slice, 1))) {
                // Without an infinitive: « c'est perdre son temps » is « perdre son temps », not a past tense.
                for (lemma in words.verbLemmas(slice[1].text)) {
                    card("$lemma $tail")?.let { return it }
                    if (tailElided != null) card("$lemma $tailElided")?.let { return it }
                }
            }
        }
        if (first == "en") {
            val second = slice[1].text
            val tail = slice.drop(2).joinToString(" ") { it.text }
            val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
            // « Tu m'en veux », « je lui en ai voulu »: the person is a pronoun, so there is no « à ».
            if (slice.size == (if (second in AVOIR_AUX) 3 else 2) && "vouloir" in words.verbLemmas(slice.last().text, includeSelf = true)) card("en vouloir à")?.let { return it }
            for (lemma in words.verbLemmas(second)) {
                val key = if (tail.isEmpty()) "en $lemma" else "en $lemma $tail"
                card(key)?.let { return it }
                if (tailElided != null) card("en $lemma $tailElided")?.let { return it }
            }
            // « j'en suis venu à croire », « on en a profité pour », and « elle en est réduite à ».
            if (slice.size >= 4 && second in COMPOUND_AUX) {
                val after = slice.drop(3).joinToString(" ") { it.text }
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) card("en $lemma $after")?.let { return it }
                if (second in ETRE_AUX) for (base in unagreed(slice[2].text)) card("en être $base $after")?.let { return it }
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
                    card(key)?.let { return it }
                    if (tailElided != null) card("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 3 && (slice[1].text == "en" || slice[1].text == "y")) {
                val pronoun = slice[1].text
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    val key = if (tail.isEmpty()) "s $pronoun $lemma" else "s $pronoun $lemma $tail"
                    card(key)?.let { return it }
                    if (tailElided != null) card("s $pronoun $lemma $tailElided")?.let { return it }
                }
            }
            if (slice.size >= 4 && slice[1].text in ETRE_AUX) {
                val tail = slice.drop(3).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    card("se $lemma $tail")?.let { return it }
                    card("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        card("se $lemma $tailElided")?.let { return it }
                        card("s $lemma $tailElided")?.let { return it }
                    }
                }
            }
            if (slice.size == 3 && slice[1].text in ETRE_AUX) {
                for (lemma in words.verbLemmas(slice[2].text, includeSelf = true)) {
                    card("se $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                    card("s $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                }
            }
            if (slice.size == 2) {
                for (lemma in words.verbLemmas(slice[1].text, includeSelf = true)) {
                    card("se $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                    card("s $lemma")?.takeIf { it.isVerb() || it.term in ONLY_WITH_INFINITIVE }?.let { return it }
                }
            }
            if (slice.size >= 3) {
                val second = slice[1].text
                val tail = slice.drop(2).joinToString(" ") { it.text }
                val tailElided = if (tail.isNotEmpty() && slice.last().text in ELIDED_FINAL) "${tail}e" else null
                for (lemma in words.verbLemmas(second, includeSelf = true)) {
                    card("se $lemma $tail")?.let { return it }
                    card("s $lemma $tail")?.let { return it }
                    if (tailElided != null) {
                        card("se $lemma $tailElided")?.let { return it }
                        card("s $lemma $tailElided")?.let { return it }
                    }
                }
            }
        }
        // « Elle est tombée amoureuse », « ils tombent malades »: the cards have « tomber amoureux ».
        val fallen = if (first in ETRE_AUX) 1 else 0
        if (slice.size == fallen + 2 && "tomber" in words.verbLemmas(slice[fallen].text, includeSelf = true)) {
            for (word in words.candidates(slice.last().text)) if (word.isAdjective()) card("tomber ${word.term}")?.let { return it }
        }
        // Compound tenses of ordinary verbs: « a envoyé » -> « envoyer », « suis allé » -> « aller ».
        if (slice.size == 2) {
            if (first in AVOIR_AUX) {
                pastParticipleVerb(slice[1].text, etreOnly = false, accept)?.let { return it }
            } else if (first in ETRE_AUX) {
                pastParticipleVerb(slice[1].text, etreOnly = true, accept)?.let { return it }
            }
        }
        return null
    }

    /**
     * « ne manquez pas de », « il n'a pas tardé à »: the cards have both parts of the negation before the
     * infinitive, « ne pas manquer de ». The verb or its auxiliary is at [verbAt], after its [clitics].
     */
    private fun withPas(slice: List<Token>, verbAt: Int, clitics: String, accept: (MarkWord) -> Boolean): MarkWord? {
        if (slice.size < verbAt + 3 || slice[verbAt + 1].text != "pas") return null
        val end = if (slice.last().text in ELIDED_FINAL) "e" else ""
        fun find(verb: Int, rest: Int): MarkWord? {
            if (rest >= slice.size) return null
            val tail = slice.drop(rest).joinToString(" ") { it.text } + end
            return words.verbLemmas(slice[verb].text, includeSelf = true).firstNotNullOfOrNull { words.lookupExpression("ne pas $clitics$it $tail")?.takeIf(accept) }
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
    private fun agreedAfterEtre(rest: List<Token>, accept: (MarkWord) -> Boolean): MarkWord? {
        val tail = rest.drop(1).joinToString("") { " " + it.text }
        for (base in unagreed(rest[0].text)) {
            words.lookupExpression("être $base$tail")?.takeIf(accept)?.let { return it }
            if (rest.last().text in ELIDED_FINAL) words.lookupExpression("être $base${tail}e")?.takeIf(accept)?.let { return it }
        }
        return null
    }

    /**
     * Resolves [token] to a verb if [token] is its past participle (including -e/-s/-es agreement),
     * verified via [FrenchConjugator] so nouns like « peur » or « faim » after « avoir » never merge.
     */
    private fun pastParticipleVerb(token: String, etreOnly: Boolean, accept: (MarkWord) -> Boolean): MarkWord? {
        val cands = words.candidates(token)
        val first = cands.firstOrNull() ?: return null
        if (first.grammar) return null
        // Skip unambiguous noun/adjective-first words after être (« est content », « est grand »).
        if (etreOnly && !first.isVerb()) return null
        for (w in cands) {
            if (!w.isVerb()) continue
            val lemma = w.infinitive()
            if (lemma.isEmpty() || ' ' in lemma) continue
            if (etreOnly && lemma !in ETRE_MOTION_VERBS) continue
            val pp = FrenchConjugator.pastParticiple(lemma) ?: continue
            // An agreed participle must be read as the verb first: « j'ai plus de temps » is not « plaire ».
            if (token != pp && !first.isVerb()) continue
            if (matchesParticiple(token, pp) && accept(w)) return w
        }
        return null
    }

    internal companion object {
        /** The orders of « s'en aller » after « ne », by their pronoun. */
        private val STAYING = mapOf("t" to "va", "nous" to "allons", "vous" to "allez")
        private val GO_AWAY = setOf("allez-vous-en", "allons-nous-en", "va-t-en")

        /** Verbs before which « bien que » is « bien » + « que »: « je sais bien que », « voulez-vous bien que ». */
        private val BIEN_QUE_VERBS = setOf(
            "être", "falloir", "sembler", "paraître", "espérer", "pouvoir", "dire", "montrer", "prouver", "imaginer", "supposer", "trouver",
            "avoir", "savoir", "vouloir", "voir", "apercevoir", "sentir", "comprendre", "penser", "croire", "entendre", "remarquer", "deviner", "douter",
        )
        private val WITH_BIEN = setOf("aussi", "très", "trop", "vraiment", "tout")
        /** Phrases that start a clause: « De plus, … » is « moreover », « rien de plus » is not. */
        private val CLAUSE_START = setOf(
            "de plus", "de même", "que ce soit… ou…", "n'était / n'eût été + nom", "le temps de + infinitif / que + subjonctif",
            "à la vérité", "du reste", "cela dit / ceci dit", "fort de", "et si + imparfait", "si seulement + imparfait", "non que + subjonctif", "vivement + nom / que + subjonctif",
        )
        /** Halves that mean something else without their « que »: « le même mot », « ça fait trois euros », « un tel homme ». */
        private val NEEDS_QUE = setOf("le même… que", "ça fait… que", "un tel… que / une telle… que")
        private val LENGTHS = setOf(
            "seconde", "secondes", "minute", "minutes", "heure", "heures", "jour", "jours", "journée", "journées", "nuit", "nuits", "semaine", "semaines",
            "mois", "an", "ans", "année", "années", "siècle", "siècles", "temps", "longtemps", "moment", "éternité", "bail", "décennie", "décennies", "quinzaine",
        )
        /** What people say to wish someone something: after « une », most often the thing itself. */
        private val GREETINGS = setOf(
            "bonne journée !", "bonne soirée !", "bonne nuit !", "bon week-end !", "bonne fin de semaine !", "bonnes vacances !", "bon voyage !", "bonne chance !", "bon courage !", "bon appétit !",
            "bonne année !", "joyeux Noël !", "joyeuses fêtes !", "bon après-midi !", "bonne route !", "bonne continuation !", "bon retour !",
        )
        private val PASS_IT = setOf("passe", "passez")
        /** How far back « souhaiter » can stand: « je vous souhaite à tous une bonne journée ». */
        private const val WISH_REACH = 4
        private val AFTER_SURE = setOf("de", "d", "du", "des", "que", "qu")
        private val DEGREES = setOf("plus", "très", "trop")
        private val QUE = setOf("que", "qu")
        private val THAT = setOf("ça", "cela")
        private val SPEAKING = setOf("je", "tu", "on", "nous", "vous")
        private val ONLY_JE = setOf("je", "j")
        private val THIRD_PERSON = setOf("il", "elle", "on", "ils", "elles")
        /** The person something is done to: « ça me casse les pieds ». */
        private val PERSON = setOf("me", "m", "te", "t", "lui", "leur", "nous", "vous")
        private val POSSESSIVES = setOf("mon", "ma", "mes", "ton", "ta", "tes", "notre", "nos", "votre", "vos")
        /** Whose thing each of these is, by the subject it goes with. */
        private val OWNERS: Map<String, Set<String>> = buildMap {
            for (word in listOf("mon", "ma", "mes")) put(word, setOf("je", "j"))
            for (word in listOf("ton", "ta", "tes")) put(word, setOf("tu", "t"))
            for (word in listOf("notre", "nos")) put(word, setOf("nous", "on"))
            for (word in listOf("votre", "vos")) put(word, setOf("vous"))
            for (word in listOf("leur", "leurs")) put(word, setOf("ils", "elles"))
        }
        /** The object pronouns of the same person: « il m'aide à faire mes devoirs ». */
        private val OWNED_BY: Map<String, Set<String>> = buildMap {
            for (word in listOf("mon", "ma", "mes")) put(word, setOf("me", "m", "moi"))
            for (word in listOf("ton", "ta", "tes")) put(word, setOf("te", "t", "toi"))
            for (word in listOf("notre", "nos")) put(word, setOf("nous"))
            for (word in listOf("votre", "vos")) put(word, setOf("vous"))
            for (word in listOf("leur", "leurs")) put(word, setOf("leur", "les", "eux"))
        }
        /** How far back the subject of an infinitive is looked for: « il m'a demandé de ne pas faire mon lit ». */
        private const val OWNER_REACH = 8
        private val WITHOUT_SUBJECT = setOf("falloir", "valoir", "suffire")
        private val SOMEONE_WANTS = setOf("veut", "veulent", "voulait", "voulaient", "voudrait", "voudraient", "sait", "savent", "ose")
        private val BEFORE_AN_ORDER = setOf("et", "mais", "puis", "alors", "donc", "allez", "bon")
        private val DURING = setOf("pendant", "durant")
        /** « Bon, à plus », « on se dit à plus ». */
        private val BEFORE_BYE = setOf("allez", "bon", "ok", "dit", "salut", "ciao", "bye", "merci", "alors")
        private val BEFORE_THE_FACT = setOf("voilà", "droit")
        private val TO_THE_FACT = setOf("être", "aller", "venir", "arriver", "tenir", "mettre")
        private val COMING = setOf("aller", "venir", "arriver")
        private val TO_THE_WORST = setOf("préparer", "attendre", "échapper", "penser", "croire", "passer", "résigner", "parer", "mener", "conduire")
        private val A_OR_ONE = setOf("un", "une")
        private val WITH_FEET = setOf(
            "chaise", "chaises", "table", "tables", "lit", "lits", "fauteuil", "fauteuils", "canapé", "canapés", "meuble", "meubles", "tabouret", "tabourets",
            "banc", "bancs", "lampe", "lampes", "verre", "verres", "statue", "statues", "armoire", "commode", "buffet",
        )
        /** What follows « ce qu'il y a de nouveau » when it asks for news. */
        private val WHERE_NEW = setOf("dans", "chez", "ici", "là", "là-bas", "sur", "avec", "en", "à", "au", "aux", "pour", "depuis", "cette", "aujourd'hui")
        /** « Ma sœur va m'en vouloir »: verbs whose form has a noun for a subject when no pronoun is near. */
        private val THEY_WILL = setOf("va", "vont", "allait", "allaient", "doit", "doivent", "peut", "peuvent", "pourrait", "pourraient", "devrait", "devraient")
        /** « Certains d'entre nous », « chez vous ». */
        private val BEFORE_US = setOf("entre", "de", "d", "chez", "avec", "pour", "sans", "parmi", "à")
        private const val CLAUSE_REACH = 10
        private val ONLY_REFLEXIVE = setOf("me", "m", "te", "t", "se", "s")
        private val AFTER_ETRE = ETRE_AUX + setOf("été", "être")
        /** Verbs that take time as such: « elle a pris tout le temps de choisir ». */
        private val TAKING_TIME = setOf("avoir", "prendre", "laisser", "donner", "perdre", "passer", "rester", "falloir", "regretter", "rattraper", "consacrer", "sacrifier")
        private val OF_TIME = setOf("que", "qu", "où", "perdu", "passé", "nécessaire", "voulu", "libre")
        private val BEFORE_LETS_GO = setOf("allez", "alors", "bon", "et", "mais", "donc", "ok", "faque")
        private val THERE_BE = setOf("a", "avait", "aura", "aurait")
        private val AFTER_WHERE_IS = setOf("donc", "encore", "passé", "passée", "passés", "passées")
        /** Verbs whose « si » is whether: « sans savoir même s'il viendra ». */
        private val WONDERING = setOf("savoir", "demander", "ignorer")
        private val THINKING = setOf("croire", "penser", "dire", "supposer", "imaginer", "trouver", "falloir", "sembler")
        private val ETRE_THIRD = setOf("est", "était", "fut", "sera", "serait")
        private val CE = setOf("c", "ce")
        /** Between « avoir » and its participle: « on n'a jamais vu que ça ». */
        private val BEFORE_PARTICIPLE = setOf(
            "jamais", "déjà", "bien", "pas", "plus", "toujours", "souvent", "tout", "tous", "toutes", "rien", "enfin", "encore", "aussi", "à", "peine", "de", "suite",
        )
        private const val ADVERBS_REACH = 6
        private val HAVING = AVOIR_AUX + setOf("avoir", "ayant")
        /** Between « c'est » and « ainsi que ». */
        private val BEFORE_THUS = setOf(
            "pas", "donc", "bien", "aussi", "justement", "précisément", "toujours", "qu", "que", "seulement", "encore", "souvent", "exactement",
            "peut-être", "sûrement", "sans", "doute", "presque", "un", "peu", "à", "près",
        )
        private val THINGS = setOf("ça", "cela", "ceci", "qui", "ce")
        private val HOLDING = setOf("tenir", "prendre", "accepter")

        /** Constructions [constructionFits] knows a lookalike of. */
        private val OWN_CHECK = setOf(
            "ça va ?", "et toi ? / et vous ?", "qu'est-ce qu'il y a ?", "qu'est-ce que c'est ?", "je dois y aller", "j'arrive !",
            "je ne sais pas", "ne quittez pas / ne quitte pas", "appelez la police ! / appelle la police !", "comment allez-vous ? / comment vas-tu ?", "c'est beau", "être dans le champ", "comme tu veux / comme vous voulez",
            "et si + imparfait", "que de + nom", "que ne + verbe", "des plus + adjectif", "n'était / n'eût été + nom", "c'est à qui + futur",
            "pour avoir / être + participe passé", "il reste + nom", "il faut + infinitif / nom", "il y a", "il y avait",
            "faute de + nom / infinitif", "en être à + infinitif / nom", "le temps de + infinitif / que + subjonctif",
            "se faire à", "se passer de", "changer de", "manquer de + nom", "quelque chose de + adjectif", "en avoir pour…",
            "servir de", "on ne peut plus + adjectif", "ce n'est pas que + subjonctif", "se mettre à", "tenir à + infinitif / nom", "être à + infinitif",
            "il n'est pas question de + infinitif / que + subjonctif", "venir de", "rien à faire", "de nouveau", "de rien", "à plus / A+", "tant que", "lâche pas ! / lâchez pas !", "pour finir", "au fait", "au pire", "être brûlé", "c'est chaud", "en vouloir (à qqn)",
            "casser les pieds (à qqn)", "d'ailleurs",
            "où est… ? / où sont… ?", "même si", "ainsi que", "plutôt que (de)", "trop bien", "vu que", "attention à",
            "tout le temps", "on y va !", "ça suffit !", "pleuvoir", "plaire",
            "cinq à sept", "petite souris", "la carte / le menu", "et comment !",
            "sur ce", "loin de là", "pas de bol !", "pas de veine !", "surtout que", "voir rouge", "prendre part (à qqch)", "passer pour",
            "vouloir dire", "pour vrai",
            "la vache !", "mon Dieu !", "ça alors !", "c'est pas vrai !", "voyons donc !", "pas question !", "dis donc / dites donc", "quel dommage !",
            "à table !", "pas mal", "à la tienne ! / à la vôtre !", "à la prochaine", "au voleur !", "bien joué !", "et alors ?", "pas de souci",
            "ne t'inquiète pas / ne vous inquiétez pas", "t'inquiète", "ça va aller", "c'est ça",
            "au feu !", "à ce soir", "du calme !", "bien entendu", "tu parles !", "prendre un râteau", "c'est du nougat", "à la traîne",
            "mettre un bémol (à)", "avoir l'étoffe de", "prendre une gamelle", "prendre la tangente", "la lanterne rouge", "jamais de la vie !", "être mal barré",
            "à l'endroit", "à l'instant", "à l'ancienne", "à la carte", "à vendre", "à louer", "ça arrive",
            "avant tout", "comme ça", "à la une", "de retour", "par là", "bon sens", "du moins", "sortir avec", "jeu d'enfant", "pour commencer", "pas si vite !", "maintenant que",
            "c'est tout", "où vas-tu ? / où allez-vous ?",
            "qu'est-ce que tu fais ? / qu'est-ce que vous faites ?", "tous les deux / toutes les deux",
        ) + GREETINGS
        private val AFTER_RIGHT_WAY_ROUND = setOf("et", "ou", "puis", "pour", "avant", "maintenant", "cette", "comme")
        private val AFTER_IT_HAPPENS = setOf("à", "au", "aux", "souvent", "parfois", "rarement", "toujours", "tout", "même", "aussi", "plus", "quand", "encore", "et", "mais")
        private val AFTER_AS_IT = setOf("fait", "faisait", "va", "allait", "vient", "marche", "sent", "sentait", "tombe", "semble", "dépend", "a", "peut", "devient", "dure", "ne", "n")
        private val COUNTING_ON = listOf("à", "la", "deux")
        private val SENSES_OF = setOf("humour", "orientation", "odorat", "observation", "équilibre", "rythme", "affaires", "organisation", "repartie", "détail")
        private val A_CERTAIN = setOf("ce", "le", "mon", "ton", "son")
        private val THAN_BEFORE = setOf("par", "jamais", "avant", "dans")
        private val UNTIL_ONE_CAN_START = setOf(
            "trop", "assez", "suffit", "prêt", "prête", "prêts", "prêtes", "besoin", "attend", "attends", "attendent", "attendait", "attendez", "attendons", "attendre",
            "appuie", "appuyez", "clique", "cliquez", "moment", "temps", "heure", "âge",
        )
        private val THERE_IT_IS = setOf("voilà", "voici")
        private val BEFORE_WHAT_IS_KNOWN = setOf("être", "savoir", "comprendre", "voir", "penser", "croire", "dire", "réaliser")
        private val OTHER_CARDS = setOf(
            "bancaire", "bleue", "grise", "postale", "soleil", "vitale", "sim", "mémoire", "cadeau", "opus",
            "routière", "géographique", "géologique", "topographique", "météo", "de", "d",
        )
        private val MENU_OF = setOf(
            "restaurant", "resto", "bistrot", "bistro", "bar", "café", "traiteur", "chef", "jour", "midi", "soir",
            "déjeuner", "dîner", "souper", "petit", "petit-déjeuner",
        )
        /** Expressions that are something else after these words: « ce qui se passe d'étrange » is not « to do without ». */
        private val NOT_AFTER = mapOf(
            // « Rien de nouveau », « quoi de nouveau ? »: new.
            "de nouveau" to setOf("rien", "quoi", "personne", "grand-chose"),
            // « Un drôle de rêve », « plus de rêve », and « bien des fois » is many times.
            "de rêve" to setOf("drôle", "genre", "sorte", "espèce", "type", "plus", "pas", "trop", "beaucoup", "peu"),
            "des fois" to setOf("bien", "plupart"),
            // « Elle est traitée comme une petite reine » is a little queen. The bicycle is always « la petite reine ».
            "petite reine" to setOf("une", "ma", "ta", "sa", "notre", "votre", "cette"),
            "d'habitude" to setOf("force", "manque", "question", "changer", "changé", "change"),
            "se passer de" to setOf("qui", "que", "ça", "cela", "il"),
            "se faire à" to setOf("qui", "ça", "cela"),
            "empêcher (qqn) de + infinitif" to setOf("s"),
            // « Il se trouve que » is « it so happens that ».
            "trouver que + indicatif" to setOf("se"),
            // « Penser à l'avenir », « face à l'avenir »: the future.
            "à l'avenir" to setOf("penser", "pense", "penses", "pensons", "pensez", "pensent", "croire", "crois", "croit", "confiance", "face"),
            // « Prendre pour argent comptant » is to take at face value.
            "argent comptant" to setOf("pour"),
            // « Et ainsi de suite » is « and so on ».
            "de suite" to setOf("ainsi"),
            // « De semaine en semaine » is week by week.
            "en semaine" to setOf("semaine"),
            // « Il entre à la grande école » is a child who starts primary school.
            "grande école" to setOf("la"),
            // « Regarder quelqu'un de haut en bas », « lire de bas en haut ».
            "en bas" to setOf("haut"),
            "en haut" to setOf("bas"),
            // « Il m'a fait un tour » played a trick.
            "faire un tour" to setOf("me", "m", "te", "t", "lui", "leur"),
            // « Y a pas à discuter ».
            "avoir à + infinitif" to setOf("y"),
            // « Plus de peur que de mal ».
            "de peur que / de crainte que + (ne) subjonctif" to setOf("plus"),
            // « Elle le fait que pour l'argent », « qui le fait de bon cœur ».
            "le fait de + infinitif / que + subjonctif" to setOf("je", "tu", "il", "elle", "on", "ils", "elles", "qui", "ne", "ça", "cela"),
            // « Il manque de justesse », « plus de justesse », « un problème de justesse »: accuracy.
            "de justesse" to setOf(
                "manque", "manquer", "manquent", "manquait", "plus", "moins", "pas", "souci", "soucis", "problème", "problèmes", "question", "questions",
                "note", "notes", "défaut", "exigence", "degré", "peu", "beaucoup", "tant", "autant",
            ),
            // « Face à la rigueur budgétaire », « elle tient à la rigueur »: strictness.
            "à la rigueur" to setOf("face", "grâce", "attaché", "attachée", "attachés", "attachées", "tient", "tiens", "tiennent", "tenait", "quant"),
            // « Du gibier à poil » is game with fur.
            "à poil" to setOf("gibier", "gibiers", "bête", "bêtes"),
            // « Le navire mouille en rade »: at anchor in the bay.
            "en rade" to setOf("mouille", "mouillent", "mouillait", "mouiller", "mouillé", "mouillés", "ancré", "ancrés", "ancre", "ancrage"),
            // « J'ai mal de dos », « combien de dos » are the back.
            "de dos" to setOf("mal", "maux", "combien", "sac", "problème", "problèmes", "douleur", "douleurs"),
            // « Une photo de profil » is the one on an account, « changer de profil » picks another.
            "de profil" to setOf("photo", "photos", "image", "changer", "changé", "change", "changement", "nom", "type"),
            // « L'ordre de préférence » is what one likes best first.
            "de préférence" to setOf("ordre", "marque", "traitement"),
            // « Une autre chose » is another thing, « autre chose » something else.
            "autre chose" to setOf("une", "l", "aucune", "cette", "toute", "chaque", "quelque"),
            // « Au même pas » is in step.
            "même pas" to setOf("le", "un", "au", "du", "ce", "de", "d"),
            // « Elle ressemble à l'ancienne » is like the old one.
            "à l'ancienne" to setOf("ressemble", "ressemblait", "ressembler", "ressemblera", "ressemblent", "identique", "semblable", "pareille", "préférable", "comparable", "comparée", "supérieure", "rapport", "succède", "retour", "revenir"),
            // « Un billet de retour », « le vol de retour » are the return.
            "de retour" to setOf("billet", "billets", "vol", "vols", "voyage", "chemin", "ticket", "trajet", "route", "date", "point", "match", "train", "heure", "jour", "politique", "adresse"),
            // « Un rite de passage », « un droit de passage ».
            "de passage" to setOf("avis", "rite", "rites", "cérémonie", "lieu", "lieux", "droit", "droits", "examen", "temps", "voie", "permis", "taux", "point", "points", "couloir", "note", "moyenne"),
            // « Changer en liquide » turns into one.
            "en liquide" to setOf("transformer", "transformé", "transforme", "transforment", "changer", "changé", "change", "gaz"),
            // « Associé au soleil » is linked with the sun, « sensible au soleil » harmed by it.
            "au soleil" to setOf("associé", "associée", "associés", "associées", "lié", "liée", "liés", "liées", "sensible", "sensibles", "allergique"),
            // « Un proche de la famille » is someone close to it.
            "proche de" to setOf("un", "une", "des", "mes", "ses", "tes", "leurs", "nos", "vos", "ces"),
            // « Une demande en mariage » is a proposal.
            "demander (qqn) en mariage" to setOf("une", "ma", "ta", "sa", "cette", "votre", "notre", "sans"),
            // « L'un d'entre nous » is one of us.
            "entre nous" to setOf("d"),
            // « De ville en ville » is from town to town.
            "en ville" to setOf("ville"),
            // « Tournez à droite à l'arrêt », « on descend à l'arrêt » are the stop.
            "à l'arrêt" to setOf("droite", "gauche", "descendre", "descends", "descend", "descendez", "attendre", "attends", "attend", "attendez"),
            // « La pratique conduit à la perfection » is as far as it.
            "à la perfection" to setOf("conduit", "mène", "aspire", "aspirer", "parvenir", "arriver"),
            // « Il va au cours de harpe » is the lesson.
            "au cours de" to setOf("aller", "allé", "allée", "vais", "vas", "va", "allez", "vont", "inscrit", "inscrite"),
        )
        /** « Ça se passe de commentaires » is « to do without » even so. */
        private val STILL_BEFORE = mapOf(
            "se passer de" to setOf("commentaire", "commentaires", "explication", "explications", "présentation", "présentations"),
            "quelque chose de + adjectif" to setOf("ordinaire"),
        )
        private val HOW_OR_WHEN = setOf("façon", "manière", "coup", "nuit", "jour", "jours", "travers")
        private val CONTRACTED = setOf("au", "aux", "du", "des")
        /** The words an infinitive follows in the cards that name one: « commencer à », « essayer de », « en profiter pour ». */
        private val BEFORE_INFINITIVE = setOf("à", "de", "d", "pour")
        private val BEFORE_NOUN_TOO = setOf("il suffit de + infinitif")
        private val ONLY_WITH_INFINITIVE = setOf(
            "aimer mieux + infinitif", "se voir + infinitif", "se laisser + infinitif", "se faire + infinitif", "vouloir bien + infinitif",
            "ne faire que + infinitif", "finir par + infinitif",
            // « J'ai beau essayer », but « on n'a jamais eu plus beau temps ».
            "avoir beau + infinitif",
        )
        /** With « me » and « te », these are reflexive only where the subject says so. */
        private val NEEDS_ITS_SUBJECT = setOf("se voir + infinitif", "se laisser + infinitif", "se faire + infinitif")
        private val EN_Y = setOf("en", "y")
        private val AFTER_D = setOf("abord", "ailleurs", "emblée", "ordinaire")
        private val OF = setOf("de", "d", "du", "des")
        private val THERE_IS_WRITTEN = setOf("eu", "écrit", "marqué")
        private val WILL_STAY = setOf("restera", "resterait", "resta")
        private val BEFORE_A_FAULT = setOf(
            "sans", "aucune", "grosse", "grosses", "petite", "petites", "grave", "graves",
            "simple", "seule", "moindre", "autre", "quelques", "plusieurs", "deux", "trois",
        )
        private val AFTER_SERVIR = setOf("la", "l", "plus", "moins", "nouveau", "temps")
        private val WITH_A = setOf("être", "avoir", "venir", "tenir")
        private val WITH_DE = setOf("servir")
        private val SUBJECTS = setOf("je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles")
        /** Orders of one word that have a card of their own, by its ID. */
        private val SAID_ALONE = mapOf(
            "tiens" to "tiens-tenez", "tenez" to "tiens-tenez", "vas-y" to "vas-y", "allez-y" to "vas-y",
            "dépêche-toi" to "depeche-toi", "dépêchez-vous" to "depeche-toi", "tais-toi" to "tais-toi", "taisez-vous" to "tais-toi",
            "assieds-toi" to "asseyez-vous", "asseyez-vous" to "asseyez-vous",
        )
        /** « Merci beaucoup », « merci, madame ». */
        private val AFTER_THANKS = setOf("beaucoup", "bien", "infiniment", "madame", "monsieur")
        /** Words called out, by the card that has them. The same words are also a noun, an adjective, or a verb. */
        val CALLED_OUT = mapOf(
            "excusez-moi" to "excusez-moi", "excuse-moi" to "excusez-moi",
            "bravo" to "bravo", "pardon" to "pardon", "attention" to "attention", "coucou" to "coucou", "ciao" to "ciao", "tchao" to "ciao",
            "mince" to "mince", "stop" to "stop", "santé" to "sante", "allez" to "allez", "voyons" to "voyons", "allons-y" to "allons-y", "vive" to "vive",
        )
        private const val CLAUSE_MARKS = ",.:!?…"
        private const val CLOSING_MARKS = ";»”\")"
        private val BEFORE_SAID_ALONE = setOf("ah", "oh", "eh", "hé", "ben", "bien", "bon", "mais", "et", "alors", "allez", "allons", "non", "oui")
        /** Not « bien »: « fais bien attention ! ». */
        private val BEFORE_CALLED_OUT = BEFORE_SAID_ALONE - "bien" + setOf("ok", "merci", "ouais", "enfin")
        private val EH = setOf("eh", "hé")
        /** Before « bien entendu », the ones that mean something was heard: « je n'ai pas bien entendu », « un intérêt bien entendu ». */
        private val NOT_HEARD = setOf("pas", "plus", "jamais", "très", "trop", "si", "assez", "tous", "toutes", "tout", "ayant", "intérêt", "personnel", "mal")
        /** What follows « avoir bien entendu » only when it means of course: « il n'a bien entendu rien dit », « elle a bien entendu raison ». */
        private val NEVER_HEARD = setOf("rien", "aucun", "aucune", "personne", "raison", "tort", "besoin", "envie", "peur")
        private val TAKE_IT = setOf("prends", "prenez", "prenons")
        private val WHERE_ONE_FALLS = setOf("escalier", "escaliers", "rue", "neige", "boue", "virage")
        private val SAYING_STOP = setOf("dire", "crier", "hurler")
        /** Verbs with « de » after them: « se plaindre de », « se lasser de ». */
        private val ABOUT_LIFE = setOf("parler", "plaindre", "lasser", "profiter", "jouir", "douter", "discuter", "désespérer", "rêver", "faire")
        private val THE_OTHER_ONE = setOf("je", "j", "moi", "et")
        /** How far before « à la traîne » the fishing is said: « pêcher le thon à la traîne ». */
        private const val FISHING_REACH = 4
        private val WITH_A_TANGENT = setOf("cercle", "courbe", "point", "parabole", "ellipse", "sphère")
        private val NOT_THE_LAST_ONE = setOf("une", "cette", "chaque", "petite", "grosse", "grande")
        private val OF_THE = setOf("de", "du", "des")
        private val WITH_A_LAMP = setOf("jardin", "restaurant", "bar", "porche", "temple", "entrée", "rue", "maison", "train", "wagon", "quai")
        private val WITH_A_TRAIN = setOf("mariée", "robe", "reine", "princesse", "manteau", "voile", "jupe")
        private val OF_FABRIC = setOf("laine", "soie", "coton", "lin", "velours", "rideau", "canapé", "robe")
        private val CRIES = setOf("ah", "oh", "eh", "hé", "zut")
        private val ABOUT_IT = setOf("qui", "dont", "dans", "sur", "sous", "avec")
        private val ARTICLES_OF_TEAMS = setOf("le", "la", "l", "les")
        private val PRONOUNS_BEFORE_VERB = setOf("je", "j", "tu", "vous", "ne", "n", "me", "m", "te", "t", "se", "s", "nous", "le", "la", "l", "les", "lui", "leur", "y", "en")
        private val AFTER_NOT_BAD = setOf("pour", "comme", "non", "hein", "et", "mais")
        private val AGAIN = setOf("encore", "donc")
        private val PEOPLE = setOf("je", "tu", "t", "on", "nous", "vous")
        private val REFUSALS = setOf("non", "ok", "bon", "correct")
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
        /** What can stand inside an expression without changing which one it is: « n'ai pas besoin de », « a très envie de ». */
        private val INSIDE = setOf(
            "pas", "plus", "jamais", "point", "guère", "très", "trop", "vraiment", "toujours", "même",
            "encore", "déjà", "souvent", "tellement", "complètement", "probablement",
        )
        private val NEGATIONS = setOf("pas", "plus", "jamais", "point", "guère")
        private val SECOND_HALVES = setOf("plus", "point", "guère")
        /** How far into an expression they can stand: « n'a [pas] du tout eu [très] peur de ». */
        private const val INSIDE_REACH = 7
        private val NE = setOf("ne", "n")
        private val BEFORE_NE = setOf("il", "ce", "ça", "cela")
        private val IMPERSONAL = BEFORE_NE + "c"
        private val VOWELS = setOf('a', 'e', 'é', 'ê')
        private val OPEN_ENDS = setOf("de", "d", "du", "des", "que", "qu", "à", "au", "aux", "si")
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
        private val QUANTITIES = setOf("quelques", "plusieurs", "beaucoup", "peu", "assez", "trop", "plus", "moins", "tant", "tellement", "rien")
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
            "tenir à + infinitif / nom" to setOf("courant", "jour", "distance", "carreau"),
            // « J'avoue qu'il… » is the verb « avouer » (I admit), not the slang « j'avoue » (true, fair point).
            "j'avoue" to setOf("que", "qu"),
            // « se mettre à genoux », « se mettre à table » are « à genoux » and the meal, not « start doing ».
            "se mettre à" to setOf("genoux", "table"),
            // « Il en est à peine sorti ».
            "en être à + infinitif / nom" to setOf("peine", "moins", "plus"),
            // « Il n'a pas eu à proprement parler de… ».
            "avoir à + infinitif" to setOf("proprement"),
            // « Venir à dîner » is said of a meal, not of chance.
            "venir à + infinitif" to setOf("dîner", "déjeuner", "souper"),
            // « À la limite, je peux venir », but « à la limite de la ville ».
            "à la limite" to setOf("de", "d", "du", "des"),
            // « À l'avenir, préviens-moi », but « à l'avenir de la planète ».
            "à l'avenir" to setOf("de", "d", "du", "des"),
            // « Un membre à part entière » is a full member, and « à plat ventre » is face down.
            "à part" to setOf("entière"),
            "à plat" to setOf("ventre", "couture"),
            // « C'est bon signe » is a good sign, and « c'est bon marché » is cheap.
            "c'est bon" to setOf("signe", "marché"),
            // « Elle a donné le jour et l'heure » says when.
            "donner le jour (à qqn)" to setOf("et", "ou", "où", "de", "d", "du"),
            // « Faire tache d'huile » is to spread.
            "faire tache" to setOf("d"),
            // « Il a les boules de pétanque », « il a les bleus de son père ».
            "avoir les boules" to setOf("de", "d", "du", "des"),
            "avoir les bleus" to setOf("de", "d", "du", "des"),
            // « Elle est à croquer », « c'est à mourir de rire », « la maison est à vendre » are set phrases.
            "être à + infinitif" to setOf("croquer", "mourir", "vendre", "louer"),
            // « Je t'aime bien » is only « I like you ».
            "je t'aime" to setOf("bien"),
            // « Vous aussi bien que moi » compares.
            "toi aussi / vous aussi" to setOf("bien"),
            // « Qu'est-ce qui se passe si je clique ? » asks what would happen.
            "qu'est-ce qui se passe ?" to setOf("si", "s", "quand", "lorsque", "lorsqu"),
            // « Voler au secours de la reine » is to go to her aid.
            "au secours !" to setOf("de", "d", "du", "des"),
            // « À l'aide d'un couteau » is with it, « venir à l'aide de » to help.
            "à l'aide !" to setOf("de", "d", "du", "des"),
            // « Ça me va droit au cœur » touches me.
            "ça me va" to setOf("droit"),
            // « Ça ne fait rien d'autre que du bruit », « ça ne fait rien contre la douleur »: it does nothing.
            "ça ne fait rien" to setOf("de", "d", "contre"),
            // « On peut bien se passer de lui » does without, and « il va bien se passer quelque chose » says it will happen.
            "bien se passer" to setOf("de", "d", "du", "des", "quelque"),
            // « Se faire mal voir », « se faire mal comprendre » are « se faire » + infinitive.
            "se faire mal" to setOf("voir", "juger", "recevoir", "comprendre"),
            // « Il se fait à manger » cooks for himself.
            "se faire à" to setOf("manger", "dîner", "déjeuner", "souper"),
            // « Il s'en fait l'écho », « elle s'en est fait un ami ».
            "s'en faire" to setOf("le", "la", "l", "les", "un", "une", "des"),
            // « Vous voulez dire au revoir ».
            "vouloir dire" to setOf("au", "adieu", "bonjour", "bonsoir", "merci"),
            // « Sous peu de temps », « tu as si besoin de repos ».
            "sous peu" to setOf("de", "d"),
            "si besoin" to setOf("de", "d"),
            // « Sur le coup de midi » is around noon, « sur le coup de la colère » under its effect.
            "sur le coup" to setOf("de", "d", "du", "des"),
            // « Tous les deux jours » is every other day.
            "tous les deux / toutes les deux" to LENGTHS + setOf("matins", "soirs", "dimanches", "étages", "mètres", "kilomètres"),
            // « À la maison de retraite », « à la Maison-Blanche ».
            "à la maison" to setOf("de", "d", "du", "des", "blanche", "mère"),
            // « Des tripes à la mode de Caen », « du bœuf à la mode italienne ».
            "à la mode" to setOf("de", "d", "du", "des", "italienne", "anglaise", "française", "américaine", "ancienne"),
            // « Une grande école primaire » is a big one.
            "grande école" to setOf("primaire", "maternelle", "élémentaire"),
            // « Un enfant en bas âge », « décidé en haut lieu ».
            "en bas" to setOf("âge"),
            "en haut" to setOf("lieu"),
            // « Mettre la table contre le mur » moves it.
            "mettre la table" to setOf("contre", "dans", "près", "devant", "derrière", "sous", "au", "de", "basse"),
            // « En mode avion » is a phone's setting.
            "en mode…" to setOf("avion"),
            // « Faire un tour de manège » is a ride on it, « faire un tour de magie » a trick.
            "faire un tour" to setOf("de", "d"),
            // « Qui est-ce qui parle ? » asks who does it.
            "qui est-ce ?" to setOf("qui", "que", "qu"),
            // « Un chien à poil long » has long hair.
            "à poil" to setOf(
                "long", "court", "ras", "dur", "doux", "frisé", "mi-long", "souple", "raide", "épais", "fin", "dense", "soyeux", "laineux", "bouclé", "ondulé", "lisse", "rude",
                "blanc", "noir", "gris", "brun", "roux", "beige", "fauve", "clair", "foncé",
            ),
            // « La rigueur de l'hiver », « la rigueur scientifique », and a ship « en rade de Brest ».
            "à la rigueur" to setOf(
                "de", "d", "du", "des", "scientifique", "budgétaire", "morale", "intellectuelle", "professionnelle", "mathématique", "économique", "salariale", "méthodologique", "journalistique",
            ),
            "en rade" to setOf("de", "d", "du", "des", "foraine"),
            // « Il fait du boudin noir », « tu as la patate douce ? », « c'est le pompon du bonnet » are the food and the thing.
            "faire du boudin" to setOf("noir", "blanc", "maison", "aux"),
            "avoir la patate" to setOf("chaude", "douce", "dans"),
            "c'est le pompon" to setOf("de", "d", "du", "des", "rouge", "bleu", "blanc", "qui", "que"),
            // « C'est râpé aux coudes », « de l'hébreu ancien », « un homme à tempérament calme ».
            "c'est râpé" to setOf("aux", "finement", "fin", "grossièrement", "trop"),
            // « Il y a un bon débarras à la cave » is a storeroom.
            "bon débarras !" to setOf("à", "au", "dans", "sous", "derrière", "près"),
            "c'est de l'hébreu" to setOf("ancien", "biblique", "moderne", "ou"),
            "à tempérament" to setOf("calme", "nerveux", "colérique", "violent", "artistique", "égal"),
            // « Il a pris son pied gauche dans le tapis », « ça fait un bail de trois ans ».
            "prendre son pied" to setOf("gauche", "droit", "dans"),
            "ça fait un bail" to setOf("de", "d", "commercial"),
            // « Prends un râteau pour les feuilles », « il a pris un râteau dans l'abri », « une gamelle d'eau » are the things.
            "prendre un râteau" to setOf("pour", "en", "à", "de", "neuf", "ou", "qui"),
            "prendre une gamelle" to setOf("d", "de", "pour", "propre", "vide", "pleine"),
            "avoir le bourdon" to setOf("de", "d", "du", "des", "dans", "qui"),
            "c'est du pipeau" to setOf("que", "qu", "traditionnel"),
            // « La lanterne rouge s'éteint ».
            "la lanterne rouge" to setOf("qui", "s", "brille", "éclaire", "éclairait", "brillait", "accrochée", "suspendue", "allumée"),
            "prendre la tangente" to setOf("de", "d", "du", "des", "commune"),
            // « La porte est mal barrée avec cette planche ».
            "être mal barré" to setOf("avec", "par"),
            // « Le moustique, mère porteuse du virus ».
            "mère porteuse" to setOf("du", "de", "d"),
            "en trombe" to setOf("d", "de", "marine"),
            // « Jamais de la vie privée ».
            "jamais de la vie !" to setOf("privée", "publique", "quotidienne", "politique", "sociale", "éternelle", "active", "professionnelle", "de", "d", "des"),
            // « De près de cent personnes » is « près de ».
            "de près" to OF,
            // « Un travail à temps plein » is a full-time job.
            "à temps" to setOf("plein", "partiel", "complet", "perdu"),
            // « Dans tous les sens du terme » is in every sense of the word.
            "dans tous les sens" to setOf("du", "de", "d"),
            // « Au dernier moment de sa vie », « sur le moment où il est parti » name a moment.
            "au dernier moment" to OF + "où",
            "sur le moment" to OF + setOf("où", "présent"),
            // « Le plus souvent possible » is as often as possible.
            "le plus souvent" to setOf("possible"),
            // « Pour commencer le travail », « pour commencer par le début » start something.
            "pour commencer" to DETERMINERS + setOf("par", "à"),
            // « D'un seul coup d'épée », « d'un seul coup de feu ».
            "d'un seul coup" to OF,
            // « Avant tout le monde » is before everyone.
            "avant tout" to setOf("le", "la", "l", "les", "ce", "cet", "cette", "ces", "ça", "cela", "autre"),
            // « En trop mauvais état », « en trop grand nombre » are « trop ».
            "en trop" to setOf("peu", "gros", "bon", "bonne", "bons", "bonnes", "mauvais", "mauvaise", "mauvaises", "grand", "grande", "grands", "grandes", "petit", "petite", "petits", "petites"),
            // « Une poêle à fond plat » has a flat bottom.
            "à fond" to setOf("plat", "épais", "blanc", "noir", "bleu", "rouge", "perdu", "de"),
            // « Du moins cher au plus cher » is the cheapest.
            "du moins" to setOf("bon", "bonne", "cher", "chère", "bien", "fort", "grand", "grande"),
            // « En vitesse de croisière », « en vitesse maximale » are how fast.
            "en vitesse" to OF + setOf("maximale", "maximum", "supérieure", "rapide", "lente"),
            // « Sans faute d'orthographe », « sans faute de ma part ».
            "sans faute" to OF,
            // « Une famille d'accueil » takes a child in.
            "en famille" to setOf("de", "d", "nombreuse", "monoparentale"),
            // « Sur le tas de bois » is the pile.
            "sur le tas" to OF,
            // « À l'arrêt de bus » is the stop.
            "à l'arrêt" to OF + setOf("précédent", "suivant", "prochain"),
            // « En ordre alphabétique », « en ordre de bataille » say which order.
            "en ordre" to setOf("de", "d", "alphabétique", "chronologique", "croissant", "décroissant", "dispersé", "serré"),
            // « Par défaut de paiement » is for want of it.
            "par défaut" to OF,
            // « Au final de l'opéra » is its last part.
            "au final" to OF,
            // « Classer en espèces menacées » is about species.
            "en espèces" to setOf("menacées", "protégées", "différentes", "distinctes", "animales", "végétales", "invasives", "et", "de", "d"),
            // « Mettre en garde à vue » is to hold in custody.
            "mettre en garde (contre)" to setOf("à"),
            // « À la retraite de Russie » is an army going back.
            "à la retraite" to setOf("de", "d", "des"),
            // « Au soleil couchant » is at sunset.
            "au soleil" to setOf("couchant", "levant"),
            // « J'ai rien compris au cours de maths » is the lesson.
            "au cours de" to setOf(
                "harpe", "violon", "maths", "math", "mathématiques", "trigo", "physique", "chimie", "biologie", "français", "anglais", "espagnol", "allemand", "italien",
                "philo", "philosophie", "géo", "géographie", "histoire", "musique", "piano", "guitare", "chant", "dessin", "danse", "yoga", "gym", "sport",
                "judo", "natation", "tennis", "cuisine", "conduite", "langue", "langues",
            ),
            // « À l'occasion de la fête » is on the day of it, not one of these days.
            "à l'occasion" to OF,
            // « Porter l'art à la perfection de l'esprit ».
            "à la perfection" to OF,
            // « Au juste prix » is the right price, « au large sourire » a broad smile.
            "au juste" to setOf("prix", "milieu", "moment", "poids", "niveau"),
            "au large (de)" to setOf("sourire", "front", "choix", "dos"),
            // « Sans problème de santé », « par erreur de jugement » say what kind.
            "sans problème" to setOf("de", "d"),
            "par erreur" to setOf("de", "d"),
            // « Pour toujours plus de confort » is ever more.
            "pour toujours" to setOf("plus", "moins", "mieux"),
            "pour le moment" to setOf("où"),
            // « En moyenne montagne », « en moyenne section ».
            "en moyenne" to setOf("montagne", "section", "altitude", "ville"),
            // « Voyager en chemin de fer » is by rail.
            "en chemin" to setOf("de"),
            // « Mettre au point mort » is in neutral.
            "mettre au point" to setOf("mort"),
            // « En feu de bois », « en jeu vidéo », « un tout haut fonctionnaire ».
            "en feu" to setOf("de", "d"),
            "en jeu" to setOf("vidéo"),
            "tout haut" to setOf("fonctionnaire", "responsable", "niveau", "lieu"),
            "dans l'immédiat" to setOf("après-guerre"),
            // « En liberté conditionnelle » is on parole.
            "en liberté" to setOf("conditionnelle", "surveillée", "provisoire"),
            // « Vivre au frais de ses parents » is a slip for « aux frais ».
            "au frais" to setOf("de"),
            // « Je sors avec des copains » isn't dating.
            "sortir avec" to setOf("des", "mes", "tes", "ses", "nos", "vos", "leurs"),
            // « En fin de semaine » is at the weekend in Québec.
            "en fin de" to setOf("semaine"),
        )

        /** The cards the rules above speak of. A rule for a term no card has would never apply. */
        val RULED_TERMS: Set<String> = CLAUSE_START + NEEDS_QUE + OWN_CHECK + NOT_AFTER.keys + STILL_BEFORE.keys + BEFORE_NOUN_TOO +
            ONLY_WITH_INFINITIVE + ALWAYS_WITH_INFINITIVE + NEEDS_ITS_SUBJECT + NOT_BEFORE.keys

        private val ELIDED_FINAL = setOf("qu", "d", "l", "s")
        private val COMPARABLE = setOf("adjectif", "adverbe")
        private val NEG_CLITICS = setOf("y", "en", "le", "la", "les", "l", "me", "m", "te", "t", "se", "s", "lui", "leur", "nous", "vous")
        private val REFLEXIVE_IMPERATIVE_PRONOUNS = setOf("toi", "nous", "vous")
        private val OBJECTS_AFTER = setOf("moi", "lui", "leur")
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
