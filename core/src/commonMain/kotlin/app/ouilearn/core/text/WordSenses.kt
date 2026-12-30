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

import app.ouilearn.core.deck.Articles

/**
 * Which of its meanings a word has in its sentence, going by the words around it: the noun « le
 * pouvoir » or the verb « il va pouvoir », « il vit » from « vivre » or from « voir ».
 */
internal class WordSenses(private val words: WordIndex, exceptions: List<TapException>) {
    private val exceptions: Map<String, List<TapException>> = exceptions.groupBy { it.word }

    /**
     * Whether « plus » at [i] is the negation where no « ne… plus » is found around its verb: the second of
     * « ne… plus de lait, plus de pain et plus de fromage », or « ne… donc plus ».
     */
    private fun noLonger(text: String, tokens: List<Token>, i: Int): Boolean {
        if (i < 3) return false
        if (tokens[i - 1].text == "donc" && joinable(text, tokens, i - 3, 4)) return tokens[i - 3].text in NE && words.verbLemmas(tokens[i - 2].text, includeSelf = true).isNotEmpty()
        if (tokens.getOrNull(i + 1)?.text !in OF || (tokens[i - 1].text != "et" && ',' !in text.substring(tokens[i - 1].end, tokens[i].start))) return false
        for (j in i - 1 downTo maxOf(1, i - NEGATION_REACH)) {
            if (text.substring(tokens[j].end, tokens[j + 1].start).any { it in ".;:!?" }) return false
            // « il n'y a plus de lait, plus de pain et plus de fromage ».
            if (tokens[j].text == "plus" && tokens[j + 1].text in OF && (maxOf(0, j - 3) until j).any { tokens[it].text in NE }) return true
        }
        return false
    }

    /** Token [i]'s meaning: an entry of [TAP_EXCEPTIONS] if one matches here, otherwise the rules in [single]. */
    fun pick(text: String, tokens: List<Token>, i: Int): MarkWord? {
        exceptionAt(text, tokens, i)?.let { return it }
        // « s'il pleut », « je ne sais pas s'ils viennent »: « s' » before « il » is « si », not « se ».
        if (tokens[i].text == "s" && tokens.getOrNull(i + 1)?.text in IL_ILS && joinable(text, tokens, i, 2)) {
            single("si", Around.NONE)?.let { return it }
        }
        if (tokens[i].text == "tout" && i >= 1 && joinable(text, tokens, i - 1, 2)) {
            // « pas du tout », « rien du tout », « Point du tout », « pas mal du tout »: at all, not the whole.
            if (tokens[i - 1].text == "du" && (2..4).any { k -> i - k >= 0 && tokens[i - k].text in NEGATIONS && joinable(text, tokens, i - k, k + 1) }) {
                words.byId[PAS_DU_TOUT]?.let { return it }
            }
            // « un tout petit peu », « les tout premiers »: « tout » before an adjective is very, even after a determiner.
            val next = tokens.getOrNull(i + 1)?.takeIf { joinable(text, tokens, i, 2) }?.text
            if (tokens[i - 1].text in DETERMINERS && next != null && words.candidates(next).firstOrNull()?.isAdjective() == true) {
                words.grammar["tout"]?.let { return it }
            }
        }
        // « on n'a plus de lait et plus de pain », « cela ne doit donc plus nous étonner »: no longer, though « ne » is far.
        if (tokens[i].text == "plus" && noLonger(text, tokens, i)) words.lookupExpression("ne plus")?.let { return it }
        // « vingt et un ans », « mille et une nuits »: after a number and « et », the number one, not the article.
        if (tokens[i].text in UN_UNE && i >= 2 && tokens[i - 1].text == "et" && tokens[i - 2].text in TAKES_ET_UN &&
            joinable(text, tokens, i - 2, 3)
        ) {
            words.candidates(tokens[i].text).firstOrNull { it.isNumber() }?.let { return it }
        }
        // Most words of a text are in no glossary of it, so what stands around them isn't looked at.
        // « Un bravo », « demander pardon »: where a word is called out, Expressions has found its card already.
        val calledOut = Expressions.CALLED_OUT[tokens[i].text]
        // « Il m'a dit ciao »: a word that has no other card keeps this one. « Allons-y à pied » is read as two words.
        val candidates = words.candidates(tokens[i].text).let { all ->
            if (calledOut == null) all else all.filter { it.id != calledOut }.ifEmpty { if ('-' in tokens[i].text) emptyList() else all }
        }
        return if (candidates.isEmpty()) null else single(tokens[i].text, around(text, tokens, i), candidates)
    }

    /**
     * The verb or the adjective that token [i] can be besides [word], the one [pick] chose, or null when
     * the sentence leaves no doubt. A past participle after « être », after its noun or on its own reads
     * both ways: « c'est déplacé » is out of place, « le vase est déplacé » has been moved. After « avoir »
     * or a reflexive « être », and before « par », it can only be the verb.
     */
    fun other(text: String, tokens: List<Token>, i: Int, word: MarkWord): MarkWord? {
        val form = tokens[i].text
        val fromVerb = word.isVerb() && word.hasParticiple(form)
        if (!fromVerb && !word.isAdjective()) return null
        val candidates = words.candidates(form)
        val other = candidates.firstOrNull { if (fromVerb) it.isAdjective() else it.isVerb() && it.hasParticiple(form) } ?: return null
        val around = around(text, tokens, i)
        if (around.afterAvoir || around.reflexiveEtre || (fromVerb && around.afterEte) || around.next == "par") return null
        // « le roi interdit tous les fuseaux », « la pendule fait un bruit »: with an object after it, the verb in the present.
        if (fromVerb && around.nextIsArticle) return null
        // « elle est partie » is a past tense, whatever « parti » is as an adjective.
        val verb = if (fromVerb) word else other
        if (around.afterEtre && REFLEXIVE.replace(verb.term.lowercase(), "").trim() in ETRE_VERBS) return null
        val alone = around.before == null && around.next == null
        return other.takeIf { !fromVerb || around.afterEtre || around.afterCopula || around.afterNoun || alone }
    }

    /** What [text] means with nothing known about the words around it. */
    fun alone(text: String): MarkWord? = single(text, Around.NONE)

    /** What [part] means in token [i], « livre-là » or « été-là », where a determiner comes before it. Null without one: « je suis-là ». */
    fun pointedAt(text: String, tokens: List<Token>, i: Int, part: String): MarkWord? =
        if (determinerBefore(text, tokens, i)) single(part, Around(determiner = true, before = tokens[i - 1].text, article = true)) else null

    /**
     * The country where « Suisse » and « Japon » have a capital, and the other word where they have none:
     * « une montre suisse », « des japons anciens ». « Un Suisse », « le Suisse », « les Suisses », and « il est Suisse »
     * speak of people.
     * Null for a feast that is someone's name or a place, « le lac Saint-Jean », and for a person or a town with the name
     * of a country or a river: « Maurice », « Dominique », « à Saint-Laurent ». Null too for « nice » and « seine » with no
     * capital, for « Bretagne » in « la Grande-Bretagne » and « la Nouvelle-Bretagne », and for « La Marseillaise ».
     */
    fun nameOrNot(text: String, tokens: List<Token>, i: Int, word: MarkWord): MarkWord? {
        val token = tokens[i]
        val before = tokens.getOrNull(i - 1)?.text?.takeIf { joinable(text, tokens, i - 1, 2) }
        if (word.term in FEASTS && before !in BEFORE_FEASTS) return null
        // « Toussaint Louverture ».
        if (word.term in FEASTS && before != "la" && tokens.getOrNull(i + 1)?.let { text[it.start].isUpperCase() && joinable(text, tokens, i, 2) } == true) return null
        if (PEOPLE_TOO[word.term]?.let { before !in it } == true) return null
        if (word.term == "Bretagne" && before in GREAT_OR_NEW) return null
        // The anthem, and not a woman from Marseille.
        if (token.text == "marseillaise" && before == "la" && text[token.start].isUpperCase()) return null
        // « Au Havre », « du Havre »: the « Le » of the name is in « au » and « du ».
        if ((before == "au" || before == "du") && text[token.start].isUpperCase()) {
            words.lookupExpression("le ${token.text}")?.takeIf { Articles.isName(it.term) }?.let { return it }
        }
        val capital = text[token.start].isUpperCase()
        // « C'est nice », as in English, and « une seine », a fishing net, have no card.
        if (!capital && word.term in ONLY_WITH_CAPITAL && before !in BEFORE_SMALL_NAME[word.term].orEmpty()) return null
        val listed = words.listed(token.text).filter { !it.grammar }
        // « J'habite à paris », typed with no capital, isn't about bets.
        if (!capital) listed.firstOrNull { before in BEFORE_SMALL_NAME[it.term].orEmpty() }?.let { return it }
        // « Un café corse » and « il parle corse » are « corse ». « L'affaire se corse » and « il corse le plat » are « corser ».
        if (!capital && word.term == "corser" && token.text in CORSE && before !in BEFORE_CORSER && !isBeforeObject(text, tokens, i)) {
            listed.firstOrNull { it.isAdjective() }?.let { return it }
        }
        if (listed.size < 2) return word
        // « Un Corse » is « corse », not a form of « corser ».
        val others = listed.filterNot { Articles.isName(it.term) }
        val other = others.firstOrNull { it.term.equals(token.text, ignoreCase = true) } ?: others.firstOrNull() ?: word
        if (!capital) return if (Articles.isName(word.term)) other else word
        val name = listed.firstOrNull { Articles.isName(it.term) && it.term.equals(token.text, ignoreCase = true) }
        return when {
            name == null -> if (Articles.isName(word.term)) other else word
            // « Champagne ! » and « Manche longue » begin with the ordinary word: the place would have its article. « Dijon (Bourgogne) » is the place.
            name.term in NEEDS_ARTICLE && startsSentence(text, token.start) && text.getOrNull(token.start - 1) != '(' -> other
            // « LA PREMIÈRE MANCHE », « UN MAGNUM DE CHAMPAGNE »: where all is in capitals, they say nothing.
            name.term in NEEDS_ARTICLE && before != "en" && (before != "la" || name.term == "Manche") && inCapitals(text) -> others.firstOrNull { it.isNoun() } ?: other
            // « Le Champagne », « du Bordeaux », « ce Corse »: the wine or the person, since the place is feminine or has no article.
            before in MASCULINE_BEFORE && name.term in NEVER_MASCULINE -> others.firstOrNull { it.isNoun() } ?: other
            before != null && name.term in WINES && isWine(text, tokens, i, before) -> others.firstOrNull { it.isNoun() } ?: other
            // « Un Paris populaire » is no bet: « des paris » has no such singular.
            before == "un" || before == "une" || before in ETRE_AUX -> other.takeUnless { token.text == it.term + "s" } ?: name
            else -> name
        }
    }

    /**
     * The same for a part of a hyphenated name, after the part [before]: « Champagne-Ardenne » and « Corse-du-Sud » are places,
     * and « demi-manche » is not. Null for « Grande-Bretagne », which isn't « Bretagne ».
     */
    fun partOfName(part: String, before: String?, capital: Boolean, word: MarkWord?): MarkWord? {
        if (word == null || (word.term == "Bretagne" && before in GREAT_OR_NEW)) return null
        if (!capital && word.term in ONLY_WITH_CAPITAL) return null
        val listed = words.listed(part).filter { !it.grammar && it.term.equals(part, ignoreCase = true) }
        if (listed.none { Articles.isName(it.term) }) return word
        return listed.firstOrNull { Articles.isName(it.term) == capital } ?: word
    }

    /** « Une bouteille de Champagne », « un vieux Bordeaux », « deux Bourgogne »: the wine. « Un vin de Champagne » names the region. */
    private fun isWine(text: String, tokens: List<Token>, i: Int, before: String): Boolean {
        val twoBefore = tokens.getOrNull(i - 2)?.text?.takeIf { joinable(text, tokens, i - 2, 3) }
        return (before == "de" && twoBefore in GLASSES) || before == "bon" || (before in WINE_ADJECTIVES && twoBefore == "un") ||
            words.candidates(before).firstOrNull()?.isNumber() == true
    }

    /** Whether what follows can be the object of the verb at [i]: « corse le plat », but not « un chant corse du village » or « le fromage corse le plus connu ». */
    private fun isBeforeObject(text: String, tokens: List<Token>, i: Int): Boolean {
        val next = tokens.getOrNull(i + 1)?.text?.takeIf { joinable(text, tokens, i, 2) } ?: return false
        return next in DETERMINERS && next !in CONTRACTED && tokens.getOrNull(i + 2)?.text !in COMPARED
    }

    /**
     * « Douai », « Privas »: inside a sentence, a capital on a word that no list gives is a name, not a
     * form of « douer » or « priver ».
     */
    fun withoutNames(text: String, token: Token, word: MarkWord): MarkWord? {
        if (!text[token.start].isUpperCase() || startsSentence(text, token.start)) return word
        val listed = words.listed(token.text)
        return if (word in listed || word !in words.workedOut(token.text, listed)) word else listed.firstOrNull()
    }

    private fun exceptionAt(text: String, tokens: List<Token>, i: Int): MarkWord? {
        for (e in exceptions[tokens[i].text] ?: return null) {
            val start = i - e.index
            if (start < 0 || start + e.tokens.size > tokens.size || !joinable(text, tokens, start, e.tokens.size)) continue
            if (e.tokens.indices.all { tokens[start + it].text == e.tokens[it] }) {
                return words.byId[e.card] ?: words.grammar.values.firstOrNull { it.id == e.card }
            }
        }
        return null
    }

    /** « L'héroïne du film » and « une héroïne » are a woman, « héros » in the feminine. The drug has words such as « dose » or « arrêter » near it. */
    fun heroine(tokens: List<Token>, i: Int, word: MarkWord): MarkWord {
        if (tokens.size < 3 || word.term != "héroïne") return word
        val near = tokens.subList(maxOf(0, i - DRUG_REACH), minOf(tokens.size, i + DRUG_REACH + 1))
        return if (near.any { token -> DRUG_WORDS.any(token.text::startsWith) }) word else words.byId["lx-heros-noun"] ?: word
    }

    /** What one word means, most likely first: see the notes of [WordMarker] on nouns and determiners. */
    private fun single(text: String, around: Around, candidates: List<MarkWord> = words.candidates(text)): MarkWord? {
        if (candidates.isEmpty()) return null
        // « une seconde chance »: before its noun, the ordinal, not the unit of time. « Chaque seconde compte » is the unit.
        if (text == "seconde" && around.before in DETERMINERS && around.before != "chaque" && around.nextIsNoun) words.candidates("second").firstOrNull { it.isAdjective() }?.let { return it }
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
        // « puis-je l'avoir ? », « il nie l'avoir vu »: the verb, though « l' » also stands before the noun « avoir ».
        if (text == "avoir" && around.before == "l") candidates.firstOrNull { it.isVerb() }?.let { return it }
        // « un drôle de truc »: the adjective, not the old noun for a rascal.
        if (text in ODD && around.next in OF) candidates.firstOrNull { it.isAdjective() }?.let { return it }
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
        // « Je sais où elle vit », « où vit ton frère ? »: where someone lives.
        if (text == "vit" && !around.seesObject &&
            (around.next in AFTER_LIVES || around.before == "où" || (around.twoBefore == "où" && around.next == null))
        ) candidates.firstOrNull { it.term == "vivre" }?.let { return it }
        // « un match dure 90 minutes », « elles durent jusqu'à midi »: with how long after it, « durer », neither « dur » nor « devoir ».
        if (around.lasts) candidates.firstOrNull { it.term == "durer" }?.let { return it }
        // « Ce film m'a beaucoup plu » is « plaire », « il a beaucoup plu cette nuit » is « pleuvoir ».
        if (text == "plu") candidates.firstOrNull { it.term == if (around.pleases) "plaire" else "pleuvoir" }?.let { return it }
        // « Il plut toute la nuit », but « il plut à tout le monde ».
        if (text == "plut" && around.before == "il" && around.next !in TO) candidates.firstOrNull { it.term == "pleuvoir" }?.let { return it }
        // « La neige fondait au soleil », but « ils fondaient une ville » and « ses espoirs se fondaient sur ».
        if (text in MELTS && (around.nextIsArticle || (around.before == "se" && around.next == "sur"))) candidates.firstOrNull { it.term == "fonder" }?.let { return it }
        // « Tâche d'être à l'heure »: an order to try; « la tâche de traduire » is the task.
        if (text == "tâche" && around.sentenceStart && around.nextIsDeInfinitive) candidates.firstOrNull { it.isVerb() }?.let { return it }
        // « d'ordinaire, il se tait » is usually, with the noun; « rien d'ordinaire » and « rien que d'ordinaire » keep the adjective.
        if (text == "ordinaire" && around.before == "d" && around.twoBefore !in SOMETHING_OR_NOTHING && !around.afterRienQue) candidates.firstOrNull { it.isNoun() }?.let { return it }
        // « elle aide », « je ne puis », « il ferme », « sans qu'on le remarque »: after a subject or object pronoun, the verb.
        // « il s'est moqué d'elle devant tout le monde »: after a pronoun that follows a preposition, a preposition stays one.
        if (around.pronounBefore && text !in PRONOUNS && !(around.stressedBefore && candidates.any { it.grammar })) {
            candidates.firstOrNull { it.isVerb() }?.let { return it }
        }
        // « on pourrait reporter la réunion », « il vient souper », « elle est partie déjeuner »: after a verb that takes one, the infinitive.
        if (around.afterInfinitiveVerb) candidates.firstOrNull { it.isInfinitive(text) }?.let { return it }
        // « le soir même », « la vertu même », « nous même »: after its noun or a stressed pronoun, the adjective
        // (very, -self), not the adverb « even »; « pas même », « même si » keep the adverb.
        if (text in MEME && !around.determiner && around.next != "si" && around.before !in NEGATIONS &&
            (around.before in SELF_PRONOUNS || (around.afterNoun && around.next !in DETERMINERS))
        ) {
            candidates.firstOrNull { it.isAdjective() }?.let { return it }
        }
        // « grand et fort », « il est devenu trop fort »: joined to an adjective or after a verb like « être », the
        // adjective. « Fort étonné », « il est fort tard », and « parle plus fort » are the adverb.
        if (text == "fort" && around.describes && around.nextIsPlain) candidates.firstOrNull { it.isAdjective() }?.let { return it }
        // « elle parlait haut », « il chante trop fort »: how it's said or sung.
        if (text in ALOUD && around.said && !around.determiner) candidates.firstOrNull { it.isAdverb() }?.let { return it }
        // « il alla droit au palais », « elle a marché droit vers lui »: straight.
        if (text == "droit" && around.straightTo) candidates.firstOrNull { it.isAdverb() }?.let { return it }
        // « triste, inquiète, anxieuse », « elle revenait inquiète de tout »: the adjective. « Le bruit inquiète l'école » is the verb.
        if (text == "inquiète" && !around.pronounBefore && (around.next == null || around.next in AFTER_WORRIED)) candidates.firstOrNull { it.isAdjective() }?.let { return it }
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
        // « elle a été élevée à la campagne »: the passive too, where the adjective would say something else.
        if (chosen.isAdjective() && around.afterEte && chosen.term in VERBS_AFTER_ETE) {
            candidates.firstOrNull { it.isVerb() && it.hasParticiple(text) }?.let { return it }
        }
        // « elle s'est tue », « elle s'est méprise sur lui »: after an auxiliary, the verb that has it as its participle.
        if (chosen.isVerb() && around.afterAuxiliary && !chosen.isInfinitive(text) && !chosen.hasParticiple(text)) {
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
            around.twoBefore?.let { words.candidates(it).firstOrNull()?.isAdjective() } == true
        ) {
            candidates.firstOrNull { it.isAdjective() && it.term !in OTHER_SENSE_ADJECTIVES }?.let { return it }
        }
        // « l'orage éclate et tonne »: joined to a verb, the verb.
        if (chosen.isNoun() && around.before in AND_OR && !around.determiner &&
            around.twoBefore?.let { two -> words.candidates(two).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(two) && !it.hasParticiple(two) } } == true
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
            it.isAdjective() && !(around.afterEte && it.term in VERBS_AFTER_ETE) && (it.term !in OTHER_SENSE_ADJECTIVES || (!around.afterEte && around.next in OTHER_SENSE_BEFORE[it.term].orEmpty()))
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
        /** A form of « durer » with how long: see [lasts]. */
        val lasts: Boolean = false,
        /** The word two before, with nothing but spaces between: « douce et polie ». */
        val twoBefore: String? = null,
        /** First word of a sentence: « Coupe les tomates ». */
        val sentenceStart: Boolean = false,
        /** Before « de » and an infinitive: « Tâche de dormir ». */
        val nextIsDeInfinitive: Boolean = false,
        /** « rien que d'ordinaire ». */
        val afterRienQue: Boolean = false,
        /** After « en » and an object pronoun: « en la prenant ». */
        val gerundPronoun: Boolean = false,
        /** After « être » or a verb like « devenir », past « trop » and the like, or joined to an adjective. */
        val describes: Boolean = false,
        /** Nothing or a small word next: « plus fort que », but not « fort étonné », « fort tard », or « fort aise ». */
        val nextIsPlain: Boolean = false,
        /** After « parler », « crier », and the like, past « trop » and « bien ». */
        val said: Boolean = false,
        /** After a verb of movement and before where it leads: « aller droit au but ». */
        val straightTo: Boolean = false,
        /** « plu » from « plaire »: see [WordSenses.pleases]. */
        val pleases: Boolean = false,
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
        val nextCandidates = next?.let { words.candidates(it) }.orEmpty()
        val threeBefore = tokens.getOrNull(i - 3)?.takeIf { twoBefore != null && joinable(text, tokens, i - 3, 2) }?.text
        val objectPronoun = before in OBJECT_OR_ARTICLE && twoBefore != null &&
            (twoBefore in BEFORE_INFINITIVE || (twoBefore == "après" && word in PERFECT_AUX) || takesInfinitive(twoBefore) ||
                // « de ne pas l'avoir aidé »: « ne pas » side by side only comes before an infinitive.
                (twoBefore in AFTER_NE && threeBefore == "ne"))
        // « j'en doute », « elle s'en charge », but « il part en marche arrière » and « il part avec nous en voiture ».
        val enIsPronoun = before == "en" && twoBefore in BEFORE_VERB &&
            ((twoBefore !in STRESSED && twoBefore != "lui") || threeBefore !in BEFORE_STRESSED || words.candidates(word).any { it.isInfinitive(word) })
        val afterEtre = verbBefore != null && (verbBefore in ETRE_AUX || verbBefore in ETRE_OTHER)
        val afterCopula = verbBefore != null && verbBefore in COPULAS
        val pastDegree = if (before in DEGREE || before == "bien") twoBefore else before
        return Around(
            determiner = determiner,
            before = before,
            // « ce poste » is a determiner, « ce sont » is not.
            // Not across an adjective: « une nouvelle incroyable » keeps its adjective.
            article = determiner && before in DETERMINERS && (before != "ce" || word !in CE_VERBS),
            objectPronoun = objectPronoun,
            // « quelque chose qui cloche », « le temps qui brise vos épaules »: « qui » is a subject too.
            pronounBefore = before in BEFORE_VERB || before == "qui" || enIsPronoun || (before in OBJECT_OR_ARTICLE && !determiner),
            afterAuxiliary = verbBefore != null && (verbBefore in COMPOUND_AUX || verbBefore == "été" || verbBefore in AUX_NOT_CONJUGATED),
            afterAvoir = verbBefore != null && (verbBefore in AVOIR_AUX || verbBefore in AVOIR_NOT_CONJUGATED),
            afterEtre = afterEtre,
            afterCopula = afterCopula,
            afterEte = verbBefore == "été",
            auxiliaryNear = (1..3).asSequence().map { tokens.getOrNull(i - it)?.text }.takeWhile { it != null && it !in DETERMINERS }
                .any { it in COMPOUND_AUX || it in AUXILIARY_OTHER },
            afterInfinitiveVerb = verbBefore != null && verbBefore !in COMPOUND_AUX && (takesInfinitive(verbBefore) || (before != null && words.verbLemmas(before, includeSelf = true).any { it in LEAVES })),
            afterPrepositionEn = before == "en" && !enIsPronoun,
            afterNoun = before != null && before !in NEEDS_DETERMINER && words.candidates(before).firstOrNull()?.isNoun() == true,
            nextIsWord = next != null,
            // « la vie est dure depuis son départ », « une vie plus dure »: the adjective.
            lasts = word in LASTS && !determiner && !afterEtre && !afterCopula && before !in DEGREE && lasts(text, tokens, i, before),
            nextIsNoun = nextCandidates.firstOrNull()?.isNoun() == true,
            nextIsParticiple = word == "mal" && next != null && nextCandidates.any { it.hasParticiple(next) },
            // « une rue calme la nuit » says when, and keeps its adjective.
            nextIsArticle = next in OBJECT_AHEAD && tokens.getOrNull(i + 2)?.text !in TIMES,
            // « un étudiant brillant les attend »: « les » is the object of the verb after it, not an article.
            nextIsPronounBeforeVerb = next in OBJECT_OR_ARTICLE && tokens.getOrNull(i + 2)?.takeIf { joinable(text, tokens, i + 1, 2) }?.text
                ?.let { after -> words.candidates(after).firstOrNull()?.let { it.isVerb() && !it.isInfinitive(after) } } == true,
            seesObject = word == "vit" && seesObject(text, tokens, i, before),
            // A capitalised word after it is a name (« le petit Frantz »), unless it starts a line of verse (« la rose / Fût »).
            nextMayBeNoun = when {
                next == null -> false
                text[tokens[i + 1].start].isUpperCase() -> nextCandidates.firstOrNull()?.isVerb() != true
                // « la juste et glorieuse révolution », but « le noir et le blanc ».
                next in AND_OR -> tokens.getOrNull(i + 2)?.text.let { it != null && it !in DETERMINERS && it !in words.grammar }
                // « un bon lit »: a determiner counts across « bon » (see determinerBefore).
                else -> (nextCandidates.any { it.isNoun() } && (next !in NEEDS_DETERMINER || (word in PRENOMINAL && next !in VERB_AFTER_NOMINAL))) ||
                    word in NOUN_AFTER[next].orEmpty() ||
                    // « ces vieux coupés »: a noun the decks only know as a participle.
                    (word in PRENOMINAL && (nextCandidates.isEmpty() || PARTICIPLE_ENDING.containsMatchIn(next)))
            },
            nextIsGrammar = next != null && next in words.grammar,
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
            nextIsDeInfinitive = next in setOf("de", "d") && tokens.getOrNull(i + 2)?.takeIf { joinable(text, tokens, i + 1, 2) }?.text
                ?.let { after -> words.candidates(after).any { it.isInfinitive(after) } } == true,
            afterRienQue = twoBefore == "que" && threeBefore == "rien",
            gerundPronoun = twoBefore == "en" && before in GERUND_PRONOUNS,
            describes = (pastDegree != null && (pastDegree in ETRE_AUX || pastDegree in ETRE_OTHER || (pastDegree in COPULAS && pastDegree !in SMELLS))) || afterEtre ||
                (before in AND_OR && twoBefore != null && words.candidates(twoBefore).firstOrNull()?.isAdjective() == true) ||
                (before in DEGREE && twoBefore in AND_OR && threeBefore != null && words.candidates(threeBefore).firstOrNull()?.isAdjective() == true),
            nextIsPlain = next == null || (next in words.grammar && nextCandidates.none { it.isAdjective() || it.isAdverb() }),
            said = pastDegree != null && words.verbLemmas(pastDegree, includeSelf = true).any { it in SAYING },
            straightTo = (next == null || next in WHERE_TO) && before != null && (before in WENT || words.verbLemmas(before, includeSelf = true).any { it in MOVING }),
            pleases = word == "plu" && pleases(text, tokens, i),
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
        // « Elle vit avec horreur que la porte était ouverte », « il vit avec surprise son frère entrer », « il vit très bien que ».
        if (i + 3 < tokens.size && joinable(text, tokens, i, 4)) {
            val then = tokens[i + 3].text
            val that = then == "que" || then == "qu"
            when (tokens[i + 1].text) {
                // « Il vit avec courage sa maladie » and « elle vit avec passion chaque instant » are « vivre ».
                "avec" -> if ((that || (then in DETERMINERS && then !in NOUN_FOLLOWS && tokens[i + 2].text in AT_THE_SIGHT)) && words.candidates(tokens[i + 2].text).firstOrNull()?.isNoun() == true) return true
                "très", "assez" -> if (that) return true
            }
        }
        var j = i + 2
        while (j < minOf(tokens.size, i + SEEN_REACH) && joinable(text, tokens, j - 1, 2)) {
            val word = tokens[j].text
            if (word in CLAUSE_STARTERS) return false
            val previous = tokens[j - 1].text
            val starts = word in SEEN_START || (word in DEFINITE_ARTICLES && previous in ADVERBS_AFTER_LIVES)
            if (starts && previous !in PLACE_PREPOSITIONS && tokens.getOrNull(j + 1)?.text?.let { it in TIMES || it.removeSuffix("s") in TIMES } != true) return true
            j++
        }
        return false
    }

    /**
     * Whether « dure » or « durent » at [i] says how long something lasts: « ça dure », « combien de temps
     * dure », « dure longtemps », or a length of time after it, « dure moins d'une heure », « dure 90 minutes ».
     * « Une vie dure et triste », « une épreuve dure en temps de guerre », and « ils durent partir » have none.
     */
    private fun lasts(text: String, tokens: List<Token>, i: Int, before: String?): Boolean {
        if (before in LASTING) return true
        // « ils durent un jour quitter la ville » is « devoir ».
        if (tokens[i].text == "durent" && infinitiveAhead(text, tokens, i)) return false
        for (j in i until tokens.size) {
            // A number in figures is no token.
            if (text.getOrNull(tokens[j].end) == ' ' && text.getOrNull(tokens[j].end + 1)?.isDigit() == true) return true
            if (j + 1 == tokens.size || !joinable(text, tokens, j, 2)) return false
            val next = tokens[j + 1].text
            // « dure en hiver », « dure au moment de » say when.
            if (next in TIME_UNITS || next.removeSuffix("s") in TIME_UNITS) return tokens[j].text !in WHEN
            if (next == "longtemps" || (j == i && next in HOW_LONG)) return true
            if (next !in BEFORE_TIME_UNIT && !next.endsWith("ment")) return false
            // « une journée dure et une nuit blanche », but « dure de longues heures ».
            if (j == i && (next in AFTER_HARD || (next in setOf("de", "d") && tokens.getOrNull(i + 2)?.text !in MANY))) return false
        }
        return false
    }

    /** Whether an infinitive that no preposition or determiner introduces follows [i] in the clause. */
    private fun infinitiveAhead(text: String, tokens: List<Token>, i: Int): Boolean {
        var j = i + 1
        while (j < tokens.size && joinable(text, tokens, j - 1, 2) && tokens[j].text !in CLAUSE_STARTERS) {
            val word = tokens[j].text
            val previous = tokens[j - 1].text
            if (previous !in BEFORE_INFINITIVE && previous !in DETERMINERS && words.candidates(word).firstOrNull()?.isInfinitive(word) == true) return true
            j++
        }
        return false
    }

    /** « il veut le dire », « on pourrait reporter »: a form of a verb that is followed by an infinitive. */
    private fun takesInfinitive(token: String): Boolean = words.verbLemmas(token, includeSelf = true).any { it in BEFORE_OBJECT_INFINITIVE }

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
        // « celui qui l'écoute », but « à qui la faute ? » and « ceux qui le soir… ».
        if (tokens[i - 1].text in DEFINITE_ARTICLES && i >= 2 && tokens[i - 2].text == "qui" && joinable(text, tokens, i - 2, 2) &&
            tokens[i].text !in TIMES && (i == 2 || tokens[i - 3].text !in BEFORE_STRESSED)
        ) {
            return false
        }
        // « en la prenant »: « la » is the object of the verb in -ant, not an article.
        if (tokens[i].text.endsWith("ant") && tokens[i - 1].text in OBJECT_OR_ARTICLE && i >= 2 && tokens[i - 2].text == "en" && joinable(text, tokens, i - 2, 2)) {
            return false
        }
        // « une bonne idée »: an adjective that goes before its noun is not the noun it is spelled like.
        if (tokens[i].text in ADJECTIVE_BEFORE_NOUN && i + 1 < tokens.size && joinable(text, tokens, i, 2)) {
            if (words.candidates(tokens[i + 1].text).any { !it.grammar && it.pos?.lowercase()?.let { p -> p.startsWith("nom") || p.startsWith("noun") } == true }) {
                return false
            }
        }
        return true
    }

    internal companion object {
        /** Feasts with the name of a saint, and what stands before them: « à la Saint-Jean », « vacances de Toussaint ». */
        private val FEASTS = setOf("Saint-Jean", "Saint-Valentin", "Toussaint")
        /** Places whose name is a word with no card when it has no capital. */
        private val ONLY_WITH_CAPITAL = setOf("Nice", "Seine")
        /** What comes before a place that is typed with no capital, and never before the word spelled like it. */
        private val BEFORE_SMALL_NAME = mapOf("Paris" to setOf("à"), "Nice" to setOf("à"), "Seine" to setOf("la"))
        private val MASCULINE_BEFORE = setOf("un", "le", "du", "au", "ce", "mon", "ton", "son")
        private val GREAT_OR_NEW = setOf("grande", "nouvelle")
        private val CORSE = setOf("corse", "corses")
        private val BEFORE_CORSER = setOf("je", "tu", "il", "elle", "on", "ça", "cela", "qui", "se", "ne", "le", "la", "les", "l")
        private val CONTRACTED = setOf("du", "des", "au", "aux")
        private val COMPARED = setOf("plus", "moins", "mieux")
        private const val DRUG_REACH = 5
        /** How the words begin that tell the drug from the woman: « arrêter l'héroïne », « dépendant à l'héroïne », « dix grammes d'héroïne ». */
        private val DRUG_WORDS = listOf(
            "accro", "arrêt", "cannabis", "cocaïne", "consomm", "dépendan", "dose", "drogu", "gramme", "inject", "kilo", "méthadone", "overdose",
            "rechut", "sevr", "surdose", "trafi", "toxico",
        )
        /** Places that « le » never comes before, spelled like a wine, a handle, or a word for a person. */
        private val NEVER_MASCULINE = setOf("Bordeaux", "Bourgogne", "Champagne", "Corse", "Manche", "Suisse")
        private val WINES = setOf("Bordeaux", "Bourgogne", "Champagne")
        private val GLASSES = setOf(
            "verre", "verres", "bouteille", "bouteilles", "coupe", "coupes", "flûte", "flûtes", "magnum", "magnums", "caisse", "caisses",
            "litre", "litres", "bouchon", "bouchons", "goutte", "gorgée", "peu", "beaucoup", "assez", "trop",
        )
        private val WINE_ADJECTIVES = setOf("vieux", "grand", "petit", "jeune", "excellent", "autre")
        /** Places with an article, spelled like a word that can begin a sentence without one. */
        private val NEEDS_ARTICLE = setOf("Bourgogne", "Champagne", "Manche")
        /** Countries that are also first names, and a river that is also a town, with the words that tell them: « à la Dominique », « l'île Maurice ». */
        private val PEOPLE_TOO = mapOf("Dominique" to setOf("la", "en"), "Maurice" to setOf("île"), "Saint-Laurent" to setOf("le", "du", "au", "fleuve"))
        private val BEFORE_FEASTS = setOf(null, "la", "de", "bonne", "joyeuse", "belle", "cette", "chaque", "pour", "avant", "après", "depuis", "et", "ou")
        /**
         * Whether « plu » at token [i] comes from « plaire » and not « pleuvoir »: with someone it pleased
         * (« ça lui a plu »), after « être » (« ils se sont plu ici »), or with a subject that isn't « il ».
         * « Il a plu à Québec » stays rain.
         */
        fun pleases(text: String, tokens: List<Token>, i: Int): Boolean {
            var k = i - 1
            while (k >= 0 && joinable(text, tokens, k, 2) && (tokens[k].text in INSIDE_COMPOUND || tokens[k].text.endsWith("ment"))) k--
            if (k < 0 || !joinable(text, tokens, k, 2)) return false
            val auxiliary = tokens[k].text.substringBefore('-')
            if (auxiliary in ETRE_AUX) return true
            if ('-' in tokens[k].text) return !tokens[k].text.endsWith("il")
            var s = k - 1
            if (s >= 0 && tokens[s].text in NE) s--
            val before = tokens.getOrNull(s)?.takeIf { joinable(text, tokens, s, 2) }?.text ?: return false
            if (before in PLEASED) return true
            return auxiliary in AVOIR_AUX && before != "il" && before != "y"
        }

        /** The person something pleases: « ça m'a plu ». */
        private val PLEASED = setOf("me", "m", "te", "t", "lui", "leur", "nous", "vous")
        private val TO = setOf("à", "au", "aux")
        private val MELTS = setOf("fondait", "fondaient", "fondent", "fondais")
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
        /** « la plus belle », « les moins chers »: the comparative, never the noun « le plus ». */
        private val COMPARATIVES = setOf("plus", "moins")
        /** Words before which « le », « la », « l' », « les » is an object pronoun: « pour l'avoir fait ». */
        private val BEFORE_INFINITIVE = setOf("de", "d", "pour", "sans", "à", "par")
        private val AFTER_NE = setOf("pas", "plus", "jamais", "rien")
        private val NE = setOf("ne", "n")
        private val OF = setOf("de", "d")
        /** How far before « et plus de » the « ne… plus de » can stand. */
        private const val NEGATION_REACH = 12
        private val AFTER_WORRIED = setOf("de", "d", "du", "des", "pour", "et", "que", "qu", "à")
        private val ALOUD = setOf("haut", "bas", "fort")
        /** Copulas after which « fort » is still how: « ça sent fort ». */
        private val SMELLS = setOf("sens", "sent", "sentent", "sentait", "sentaient", "sentir")
        private val SAYING = setOf("parler", "crier", "chanter", "sauter", "voler", "rire")
        private val MOVING = setOf("aller", "marcher", "courir", "foncer", "filer", "avancer")
        /** « être » for « aller », in older stories: « il fut droit au palais ». */
        private val WENT = setOf("fus", "fut", "furent")
        private val WHERE_TO = setOf("à", "au", "aux", "vers", "sur", "dans", "chez", "devant", "jusqu")
        /** Verbs an infinitive follows to say what for: « partir déjeuner ». */
        private val LEAVES = setOf("partir", "sortir", "rentrer", "monter", "descendre", "courir")
        private val NEGATIONS = setOf("pas", "point", "rien", "plus", "jamais", "personne", "aucun", "aucune", "non", "ni")
        private const val PAS_DU_TOUT = "pas-du-tout"
        /** Stressed pronouns, which follow a preposition (« d'elle », « pour nous ») rather than come before a verb. */
        private val STRESSED = setOf("elle", "elles", "nous", "vous", "moi", "toi", "eux")
        private val BEFORE_STRESSED = setOf(
            "de", "d", "à", "pour", "avec", "chez", "sans", "sur", "sous", "par", "contre", "entre", "vers", "devant", "derrière",
            "selon", "envers", "après", "avant", "comme",
        )
        private val IL_ILS = setOf("il", "ils")
        /** Adjectives whose meaning is not the passive's: « vendu » (corrupt), « recherché » (prized), « étendu » (extensive), « résolu » (resolute, where « le problème est résolu » is solved). */
        private val OTHER_SENSE_ADJECTIVES = setOf("vendu", "arrêté", "recherché", "étendu", "suspendu", "paré", "éloigné", "résolu", "rompu")
        /**
         * Adjectives with a sense of their own that « été » rules out: « le vase a été déplacé » has been
         * moved, « elle a été élevée à la campagne » raised, « le livre a été emprunté » borrowed.
         * « Animé » isn't one: « le débat a été animé » is lively, and « animé par » is the verb anyway.
         */
        private val VERBS_AFTER_ETE = setOf(
            "abattu", "appliqué", "articulé", "assuré", "bouclé", "branché", "cerné", "consacré", "consigné", "consommé",
            "cultivé", "décidé", "découvert", "décalé", "défendu", "dégagé", "dépassé", "déplacé", "dérangé", "dérobé", "déterminé", "dissipé",
            "dressé", "écarté", "élevé", "emprunté", "enfoncé", "entendu", "fondé", "fourni", "indiqué", "injecté", "localisé",
            "mesuré", "opposé", "ordonné", "privé", "prononcé", "rapporté", "rayé", "recueilli", "reculé", "relâché", "renommé",
            "répandu", "retiré", "sacré", "soigné", "soumis", "soutenu", "touché", "tranché", "travaillé", "versé",
        )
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
            "droit" to setOf("de", "d", "même", "en"),
            "part" to setOf("autre"),
            "bas" to setOf("en"),
            "somme" to setOf("petit", "bon"),
            // « des cheveux d'or », « une bague en or »: gold. « Or, … » starting a clause is the linking word.
            "or" to setOf("de", "d", "en"),
            // « en été », « un soir d'été », « en car »: the season and the coach, never « été » the participle or « car » because.
            "été" to setOf("en", "d"),
            "car" to setOf("en"),
            // « cinq sous la page »: coins, not « under ».
            "sous" to setOf("deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "vingt", "cent", "mille", "quelques"),
            // « sans cesse »: without a pause. « il cesse de parler » is the verb.
            "cesse" to setOf("sans"),
            // « un tout petit peu »: a little.
            "peu" to setOf("petit"),
        )
        private val ADJECTIVE_BEFORE_NOUN = setOf("bonne", "nouvelle", "nouvelles", "seconde")
        /** Adjectives that are adverbs before a small word: « juste une remarque », « juste à l'heure ». */
        private val ADVERB_BEFORE_GRAMMAR = setOf("juste")
        private val ODD = setOf("drôle", "drôles")
        /** What « vit » is followed by when it is « vivre »: « il vit à Paris », « elle vit seule ». */
        private val AFTER_LIVES = setOf(
            "à", "au", "aux", "en", "dans", "chez", "ici", "là", "seul", "seule", "simplement", "encore", "toujours", "loin", "près", "depuis",
            "avec", "comme", "longtemps", "très", "assez",
        )
        /** After one of these, a definite article starts what « vit » saw: « il vit encore la mer », « il vit là le danger ». */
        private val ADVERBS_AFTER_LIVES = setOf("ici", "là", "encore", "toujours")
        private val DEFINITE_ARTICLES = setOf("le", "la", "l", "les")
        /** « Il vit avec surprise son frère entrer ». */
        private val AT_THE_SIGHT = setOf(
            "surprise", "stupeur", "stupéfaction", "étonnement", "horreur", "effroi", "terreur", "épouvante", "consternation", "soulagement", "satisfaction",
        )
        /** How far on the thing seen is looked for, so that a text without marks stays quick. */
        private const val SEEN_REACH = 60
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
        private val LASTS = setOf("dure", "durent")
        /** What comes right before « dure » when it is « durer »: « ça dure », « combien de temps dure le film ? ». */
        private val LASTING = setOf("ça", "cela", "ceci", "temps")
        private val HOW_LONG = setOf("depuis", "pendant", "jusqu")
        private val WHEN = setOf("en", "au")
        private val AFTER_HARD = setOf("et", "ou", "que")
        private val MANY = setOf("longs", "longues", "nombreux", "nombreuses")
        private val TIME_UNITS = setOf(
            "seconde", "minute", "heure", "demi-heure", "jour", "journée", "nuit", "matinée", "après-midi", "soirée", "semaine", "week-end", "mois",
            "trimestre", "semestre", "saison", "été", "hiver", "an", "année", "décennie", "siècle", "millénaire", "éternité", "instant", "moment", "temps",
        )
        /** What may stand between « dure » and the length of time: « dure un peu plus de deux heures ». */
        private val BEFORE_TIME_UNIT = TAKES_ET_UN + setOf(
            "un", "une", "des", "de", "d", "le", "la", "l", "les", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix",
            "onze", "douze", "treize", "quatorze", "quinze", "seize", "dizaine", "dizaines", "quinzaine", "vingtaine", "trentaine", "centaines",
            "quelques", "plusieurs", "tout", "toute", "et", "ou", "aussi", "assez", "trop", "très", "plus", "moins", "peu", "près", "presque", "environ", "à", "peine", "en", "moyenne", "maximum", "minimum", "au", "que",
            "bon", "bonne", "petite",
        ) + MANY
        private val SOMETHING_OR_NOTHING = NOTHING_NEW + "chose"
        /** Adverbs that can sit inside a compound tense: « elle était déjà arrivée », « il n'est pas parti ». */
        private val INSIDE_COMPOUND = setOf(
            "pas", "plus", "jamais", "déjà", "bien", "enfin", "toujours", "encore", "vraiment", "aussi", "tout", "presque",
            "point", "guère", "bientôt", "peu", "très", "tous", "toutes", "toute", "peut-être", "vite", "souvent", "beaucoup",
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
            "ancien", "ancienne", "anciens", "anciennes",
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
        /** Pronouns that follow other pronouns (« il s'est », « je le lui ai »): never read as a verb. */
        private val PRONOUNS = BEFORE_VERB + OBJECT_OR_ARTICLE + setOf("y", "en", "lui", "leur")
        /** What comes before « le », « la », « l' », « les », or « leur » when it is an object pronoun: « je la porte ». */
        private val BEFORE_OBJECT = setOf(
            "je", "j", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ne", "n", "me", "m", "te", "t", "se", "s",
        )
        private val ETRE_OTHER = setOf("être", "été", "étant", "sois", "soit", "soyons", "soyez", "soient", "serais", "serait", "seraient")
        /** « après être arrivée », « tout en étant fatiguée », « pour avoir dit », « ayant fini »: auxiliaries that aren't conjugated. */
        private val AVOIR_NOT_CONJUGATED = setOf("avoir", "ayant")
        private val AUX_NOT_CONJUGATED = AVOIR_NOT_CONJUGATED + setOf("être", "étant")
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
    }
}
