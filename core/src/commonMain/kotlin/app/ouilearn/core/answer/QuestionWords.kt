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

package app.ouilearn.core.answer

/** The small words a French question is put together from, and what [QuestionForms] can tell of a word by its look. */
internal object QuestionWords {
    val SUBJECTS = setOf("je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ce", "ça", "cela")
    val WHICH = setOf("quel", "quelle", "quels", "quelles")
    val WHICH_ONE = setOf("lequel", "laquelle", "lesquels", "lesquelles")
    val ASKING = setOf("où", "d'où", "jusqu'où", "quand", "comment", "pourquoi", "combien", "qui", "quoi") + WHICH + WHICH_ONE
    val PREPOSITIONS = setOf(
        "à", "de", "avec", "pour", "chez", "par", "sur", "dans", "en", "depuis", "vers", "jusqu'à", "sans", "sous", "contre",
        "entre", "pendant", "après", "avant", "derrière", "devant", "dès", "d'après", "selon", "envers", "malgré",
    )

    /** Prepositions of several words, which a question word can't leave: « de la part de qui ». */
    val LONG_PREPOSITIONS = listOf(
        "de la part de", "à côté de", "près de", "loin de", "en face de", "au sujet de", "à propos de", "à partir de", "à cause de",
        "au bout de", "autour de", "au nom de", "à l'aide de", "au milieu de", "grâce à",
    ).map { it.split(' ') }
    val CLITICS = setOf("me", "te", "se", "le", "la", "les", "lui", "leur", "y", "en", "ne", "nous", "vous")

    /** Two pronouns run together before a verb: « t'en vas-tu », « n'y a-t-il pas ». */
    val ELIDED_CLITICS = Regex("(?:[mtsln]'(?:en|y))")
    val DETERMINERS = setOf(
        "le", "la", "les", "un", "une", "des", "ce", "cet", "cette", "ces", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses",
        "notre", "nos", "votre", "vos", "leur", "leurs",
    )
    val PLURAL_DETERMINERS = setOf("les", "des", "ces", "mes", "tes", "ses", "nos", "vos", "leurs")
    val SOMEONE = setOf("tout", "toute", "tous", "toutes", "quelqu'un", "personne", "chacun", "plusieurs", "quelques")
    val NEGATIONS = setOf("pas", "plus", "jamais", "rien", "personne", "guère")

    /** Words that lead into a question and stay where they are: « et toi ? », « faque on y va ? ». */
    val LEADS = setOf("et", "mais", "ou", "alors", "donc", "ben", "bon", "faque", "pis", "puis", "sinon")

    /** Verbs that take a question inside a sentence: « tu sais où il habite ? » asks for a yes or a no. */
    val KNOWING = setOf("sais", "sait", "savez", "savent", "savoir", "dire")
    val LEARNING = Regex("souven.*|souvien.*|rappel.*|compren.*|compris|expliqu.*|montr.*|demand.*|oubli.*|indiqu.*|ignor.*|devin.*|vérifi.*|imagin.*|voir|vois|voyez|vu|regard.*|entendu")

    /** Verbs that an infinitive follows, « tu peux venir ». */
    val HELPING = setOf(
        "peux", "peut", "pouvons", "pouvez", "peuvent", "pourrais", "pourrait", "pourriez", "veux", "veut", "voulons", "voulez", "veulent", "voudrais", "voudrait", "voudriez",
        "dois", "doit", "devons", "devez", "doivent", "devrais", "devrait", "devriez", "vais", "vas", "va", "allons", "allez", "vont", "faut",
    )

    /** Nouns that « avoir » takes with no article, and that stay beside it: « tu as besoin de quoi ? ». */
    val HAD = setOf("besoin", "envie", "peur", "honte", "horreur", "faim", "soif", "mal", "raison", "tort")
    val BEING = setOf("est", "sont", "était", "étaient", "sera", "seront", "serait", "seraient", "fut", "furent")
    private val HAVING = setOf(
        "ai", "as", "a", "avons", "avez", "ont", "avais", "avait", "avions", "aviez", "avaient", "aurai", "auras", "aura", "aurons", "aurez",
        "auront", "aurais", "aurait", "aurions", "auriez", "auraient",
    )
    private val TIMES = setOf(
        "matin", "soir", "midi", "après-midi", "nuit", "jour", "jours", "semaine", "semaines", "week-end", "week-ends", "weekend", "fin", "mois", "an", "ans", "année",
        "été", "hiver", "printemps", "automne", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche", "heure", "heures", "minutes", "temps", "fois",
        "janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre", "prochain", "prochaine", "dernier", "dernière",
    )
    private val MEASURES = setOf("âge", "taille", "prix", "pointure", "poids", "distance", "hauteur")
    private val ADVERBS = setOf(
        "aujourd'hui", "demain", "hier", "ici", "là", "là-bas", "maintenant", "bientôt", "souvent", "tôt", "tard", "ensemble", "déjà", "encore", "exactement",
        "d'habitude", "d'ici", "normalement", "après-demain", "avant-hier", "minuit", "toujours", "vraiment", "au", "aux", "quand", "si", "lorsque", "comme", "chaque",
    )

    /** An infinitive or a past participle, as far as its look tells. */
    private val VERBAL = Regex(
        "[^']*(?:er|ir|dre|ttre|ire|vre|aître)|[^']*ée?s?|" +
            "(?:[^']*(?:(?:end|ond|erd|ord|ten|ven|onn|cour|batt|oul|all|par|reç|vainc|sol)u|vu|revu|prévu|lu|bu|su|pu|dû|eu|cru|plu|vécu|" +
            "(?:fait|dit|écrit|crit|duit|struit|cuit|pris|mis|assis|quis|vert|fert|mort|eint|aint|oint))|" +
            "fini|choisi|parti|sorti|dormi|endormi|senti|menti|servi|suivi|réussi|réfléchi|rempli|grandi|grossi|maigri|guéri|puni|saisi|réuni|ri|souri)(?:e|s|es)?",
    )
    private val NOT_VERBAL = setOf("hier", "avant-hier", "soir", "hiver", "cher", "mer", "dernier", "premier", "plus")
    private val SAID_WITH_JE = setOf("ai", "suis", "dois", "puis", "sais", "vais", "fais", "dis", "vois", "veux", "crois", "étais")

    fun isSpokenTu(word: String) = word.startsWith("t'") && '-' !in word && word.length > 3 && word.last() in "sx"
    fun isHaving(word: String) = word.substringAfterLast('\'') in HAVING
    fun isVerbal(word: String) = word == "été" || (word !in NOT_VERBAL && word !in TIMES && VERBAL.matches(word))
    /** A word such as « heure » or « taille », which says how much and is no object: nothing agrees with it. */
    fun isMeasure(word: String) = word in TIMES || word in MEASURES
    fun isTime(word: String) = word in TIMES
    fun isClitic(word: String) = word in CLITICS || ELIDED_CLITICS.matches(word)

    /** Whether [verb] is one that [pronoun] can follow, as far as its ending tells: « sert-on », but not « sert-vous » or « y-il ». */
    fun agrees(verb: String, pronoun: String): Boolean {
        if (isClitic(verb)) return false
        val form = verb.substringAfterLast('\'')
        return when (pronoun) {
            "tu" -> form.last() in "sx"
            "vous" -> isWithYou(form)
            "nous" -> isWithUs(form)
            "ils", "elles" -> form.endsWith("nt")
            "ce" -> form in BEING
            "je" -> true
            else -> form.last() in "aedtc"
        }
    }

    private fun isWithYou(verb: String) = verb.endsWith("ez") || verb in setOf("êtes", "faites", "dites")
    private fun isWithUs(verb: String) = verb.endsWith("ons") || verb == "sommes"

    /** « Mange-je » and « peux-je » are no French, « dois-je » and « pourrais-je » are. */
    fun takesJe(verb: String) = verb.substringAfterLast('\'').let { it in SAID_WITH_JE || it.endsWith("rai") || it.endsWith("ais") || it.endsWith("é") }

    /** Whether something said of the whole sentence starts at [i], a time or a place, as « à Paris » or « ce soir ». */
    fun opensComplement(words: List<String>, i: Int): Boolean {
        val word = words.getOrNull(i) ?: return false
        return word in PREPOSITIONS || word in ADVERBS || (word in TIMES && word != "été") || word.startsWith("d'") || word.startsWith("jusqu'") ||
            (word in DETERMINERS && words.getOrNull(i + 1)?.let { it in TIMES } == true)
    }

    /** Whether [words] start with a pronoun as the subject. « Vous » is one in « vous avez », not in « vous a dit ». */
    fun startsWithPronoun(words: List<String>): Boolean {
        val first = words.firstOrNull() ?: return false
        return when {
            first == "vous" || first == "nous" -> {
                val verb = words.drop(1).firstOrNull { !isClitic(it) }?.substringAfterLast('\'') ?: return false
                if (first == "vous") isWithYou(verb) else isWithUs(verb)
            }
            first == "ce" -> words.getOrNull(1).orEmpty().substringAfterLast('\'') in BEING || words.getOrNull(1) == "ne"
            first in SUBJECTS || first.startsWith("c'") || first.startsWith("j'") -> true
            else -> isSpokenTu(first)
        }
    }
}
