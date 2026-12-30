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

package app.ouilearn.core.deck

/**
 * Nouns shown and spoken with un or une, the way a learner should remember them: « une maison »
 * says the gender, « maison » doesn't. Un and une are used rather than le and la because they never
 * elide (« l'arbre » hides the gender). A noun French hardly uses with un or une has the article it is
 * met with instead: le, la or les for names, ideas and the like, du or de la for food and materials
 * (« du beurre »), and none for those such as « août ». Where that is l' or de l', the gender is shown
 * beside it.
 */
object Articles {
    /**
     * A noun with one gender a learner can be asked to give an article for. Homographs like livre
     * (m. book, f. pound) are [Gender.Both]. Nouns that only take the definite article, such as « Sénat »,
     * or none, such as « août », are left out: typing one bare or with an article of its gender is right.
     * The ones in [NounsWithoutUn] stay in, since their gender is part of learning them.
     */
    fun hasGender(entry: Entry): Boolean =
        isNoun(entry) && (entry.id in NounsWithoutUn.WITH_LE || !takesDefinite(entry)) && !takesNone(entry) &&
            entry.gender.let { it == Gender.Masculine || it == Gender.Feminine }

    /**
     * The headword with its indefinite article, or null when it isn't a noun, has no single gender, or
     * [takesNone].
     * A noun with a [Entry.feminine] has both: « un ami / une amie ». A language has one gender, and
     * its feminine is the adjective's: « l'anglais » ([Entry.hasFeminineAsAdjective]).
     * A noun that [takesDefinite] gets le, la, l' or les instead: there is one Sénat and one 49.3, so
     * French says « le Sénat », « l'Assemblée nationale » and « le 49.3 », never « un Sénat ».
     * One that [takesPartitive] gets du, de la or de l': « du beurre », « de l'eau ».
     */
    fun withArticle(entry: Entry): String? {
        if (!isNoun(entry) || takesNone(entry)) return null
        val term = entry.term
        if (entry.feminine.isNotEmpty() && !entry.hasFeminineAsAdjective) {
            // « un ami / une amie », « le président de la République / la présidente de la République »
            val definite = takesDefinite(entry)
            fun form(word: String, gender: Gender) =
                if (definite) withDefiniteArticle(word, gender) ?: word else (if (gender == Gender.Masculine) "un " else "une ") + word
            return form(term, Gender.Masculine) + " / " + form(entry.feminine.first(), Gender.Feminine) +
                entry.feminine.drop(1).joinToString("") { " ($it)" }
        }
        if (takesDefinite(entry)) return withDefiniteArticle(term, entry.gender)
        if (takesPartitive(entry)) return withDefiniteArticle(term, entry.gender)?.let { if (it.startsWith("le ")) "du $term" else "de $it" }
        val article = when (entry.gender) {
            Gender.Masculine -> "un"
            Gender.Feminine -> "une"
            Gender.MasculinePlural, Gender.FemininePlural -> "des"
            Gender.Both, null -> return null
        }
        return "$article $term"
    }

    /**
     * A name, or a noun French uses with le, la or les: there is one président de la République, one
     * political left, and « aller aux urgences » or « faire les soldes » are never with un or des.
     * So is a plural that is mostly met as one known thing, « aller aux toilettes », « pendant les vacances »,
     * though « des vacances de rêve » is right too. « Des lunettes » and « des gens » are as usual as with les.
     * So are the points of the compass, languages (« l'anglais », where « un anglais » is an Englishman),
     * and a noun whose card teaches it only in a phrase with le, la or les: « battre la chamade »,
     * « rentrer au bercail », « à l'insu de ». So are those in [NounsWithoutUn.WITH_LE].
     */
    fun takesDefinite(entry: Entry): Boolean =
        isNoun(entry) && !takesNone(entry) && entry.id !in COMMON_WITH_A_CAPITAL &&
            (isName(entry.term) || entry.id in MAINLY_DEFINITE || entry.id in NounsWithoutUn.WITH_LE)

    /**
     * A noun French uses with no article: « en août », « il est minuit », « virer à tribord », « jouer à
     * cache-cache », « sur internet », « à Pâques », « en Haïti ». A noun that only lives in a phrase
     * without one, such as « en vrac » or « sans encombre », is here too, and so is the name of a town,
     * which has no settled gender: « Paris », « Le Havre ».
     */
    fun takesNone(entry: Entry): Boolean =
        entry.id in NO_ARTICLE || (entry.gender == null && isNoun(entry) && isName(entry.term))

    /** Food, drinks, and materials, which French mostly has some of: « du pain », « de la laine », « de l'or ». */
    fun takesPartitive(entry: Entry): Boolean = isNoun(entry) && entry.id in NounsWithoutUn.WITH_DU

    /** Whether the article the noun is shown with is l' or de l', which doesn't tell the gender: « l'est », « de l'eau ». */
    fun hidesGender(entry: Entry): Boolean =
        (takesDefinite(entry) || takesPartitive(entry)) && withArticle(entry)?.let { it.startsWith("l'") || it.startsWith("de l'") } == true

    /**
     * [withArticle] for a list that has no tag for the gender, which is added where the article hides it:
     * « de l'eau (f.) ».
     */
    fun inList(entry: Entry): String? {
        val shown = withArticle(entry) ?: return null
        if (!hidesGender(entry) || !hasGender(entry)) return shown
        return "$shown (${if (entry.gender == Gender.Masculine) "m." else "f."})"
    }

    // « un Noël en famille », « un joyeux Noël »: a capital, but un like any other noun.
    private val COMMON_WITH_A_CAPITAL = setOf("lx-noel-noun")

    private val MAINLY_DEFINITE = setOf(
        "tp-president-republique",
        "tp-mont-blanc", "tp-mont-royal", "tp-tour-eiffel", "tp-rocher-perce", "tp-ile-d-orleans", "tp-plaines-d-abraham",
        "tp-la-gauche",
        "tp-la-droite",
        "tp-urgences",
        "tp-soldes",
        "tp-verlan",
        "tp-rentree-litteraire",
        "tp-transition-ecologique",
        "tp-echecs",
        "web",
        "jour-de-l-an", "fete-nationale", "fete-des-meres", "fete-des-peres", "pere-noel",
        "eau-du-robinet", "pays-de-galles",
        "lx-nord-noun", "lx-sud-noun", "lx-est-noun", "lx-ouest-noun",
        "lx-nord-est-noun", "lx-nord-ouest-noun", "lx-sud-est-noun", "lx-sud-ouest-noun",
        "lx-occident-noun", "ponant",
        "petite-reine",
        "wc",
        "fr-grandes-vacances",
        "tp-maths",
        "soins-intensifs",
        "decombres",
        "tp-legislatives",
        "tp-droits-de-l-homme",
        "droits-humains",
        "qc-droits-de-la-personne",
        "tp-reseaux-sociaux",
        "arts-plastiques",
        "ressources-humaines",
        "pompes-funebres",
        "premiers-soins",
        "fr-premiers-secours",
        "fetes-de-fin-d-annee",
        "lx-aboutissant-noun",
        "lx-abysse-noun",
        "lx-affres-noun",
        "lx-annales-noun",
        "lx-arcane-noun",
        "lx-auspice-noun",
        "lx-babine-noun",
        "lx-beaux-arts-noun",
        "lx-bercail-noun",
        "lx-casse-pipe-noun",
        "lx-catacombe-noun",
        "lx-centuple-noun",
        "lx-chamade-noun",
        "lx-chiotte-noun",
        "lx-confins-noun",
        "lx-coulisse-noun",
        "lx-creve-noun",
        "lx-dam-noun",
        "lx-deche-noun",
        "lx-depens-noun",
        "lx-embrun-noun",
        "lx-envi-noun",
        "lx-environ-noun",
        "lx-etouffee-noun",
        "lx-fisc-noun",
        "lx-gent-noun",
        "lx-haute-noun",
        "lx-insu-noun",
        "lx-intemperie-noun",
        "lx-jacques-noun",
        "lx-limbe-noun",
        "lx-marechaussee-noun",
        "lx-meninge-noun",
        "lx-normale-noun",
        "lx-oubliette-noun",
        "lx-parage-noun",
        "lx-premices-noun",
        "lx-presente-noun",
        "lx-quadruple-noun",
        "lx-rancart-noun",
        "lx-reel-noun",
        "lx-rescousse-noun",
        "lx-rudiment-noun",
        "lx-sauvette-noun",
        "lx-sortir-noun",
        "lx-tenebres-noun",
        "lx-toilette-noun",
        "lx-tourtereau-noun",
        "lx-vacance-noun",
        "lx-vepres-noun",
        "lx-water-noun",
        "truchement",
        "lx-albanais-noun", "lx-anglais-noun", "lx-apache-noun", "lx-arabe-noun", "lx-bengali-noun", "lx-cantonais-noun",
        "lx-catalan-noun", "lx-cherokee-noun", "lx-espagnol-noun", "lx-flamand-noun", "lx-gaelique-noun", "lx-gallo-noun",
        "lx-gaulois-noun", "lx-haitien-noun", "lx-hebreu-noun", "lx-hindi-noun", "lx-klingon-noun", "lx-latin-noun",
        "lx-mandarin-noun", "lx-mandchou-noun", "lx-navajo-noun", "lx-portugais-noun", "lx-sanskrit-noun", "lx-serbe-noun",
        "lx-swahili-noun", "lx-tchetchene-noun", "lx-wu-noun", "lx-xiang-noun",
        "qc-joual",
        // Shown with both forms: « le premier / la première ».
        "lx-premier-noun", "lx-suivant-noun", "lx-bienvenu-noun",
    )

    private val NO_ARTICLE = setOf(
        "lx-janvier-noun", "lx-fevrier-noun", "lx-mars-noun", "lx-avril-noun", "lx-mai-noun", "lx-juin-noun",
        "lx-juillet-noun", "lx-aout-noun", "lx-septembre-noun", "lx-octobre-noun", "lx-novembre-noun", "lx-decembre-noun",
        "lx-midi-noun", "lx-minuit-noun",
        "lx-babord-noun", "lx-tribord-noun",
        "lx-cache-cache-noun", "lx-colin-maillard-noun",
        "lx-internet-noun",
        // « Bonjour, madame. » A lady is « une dame »: « une madame » is a child's word or a joke.
        "lx-madame-noun", "lx-mademoiselle-noun",
        "paques", "halloween",
        "antigua-et-barbuda", "bahrein", "chypre", "cuba", "djibouti", "haiti", "israel", "kiribati", "madagascar", "malte",
        "maurice", "monaco", "nauru", "oman", "saint-kitts-et-nevis", "saint-marin", "saint-vincent-et-les-grenadines",
        "sainte-lucie", "sao-tome-et-principe", "singapour", "taiwan", "trinite-et-tobago",
        "lx-antan-noun",
        "lx-berne-noun",
        "lx-cesse-noun",
        "lx-confesse-noun",
        "lx-conteste-noun",
        "lx-encombre-noun",
        "lx-guise-noun",
        "lx-main-forte-noun",
        "lx-partance-noun",
        "lx-passe-passe-noun",
        "lx-venant-noun",
        "lx-verse-noun",
        "lx-vrac-noun",
        "hanoukka",
        "lx-amont-noun",
        "lx-aval-noun",
        "lx-surnombre-noun",
        "perpette",
        "qc-roche-papier-ciseaux",
        "fr-pierre-feuille-ciseaux",
    )

    private fun withDefiniteArticle(term: String, gender: Gender?): String? {
        val article = when (gender) {
            Gender.Masculine -> "le"
            Gender.Feminine -> "la"
            Gender.MasculinePlural, Gender.FemininePlural -> return "les $term"
            Gender.Both, null -> return null
        }
        return if (term.first().lowercaseChar() in VOWELS || term in SILENT_H) "l'$term" else "$article $term"
    }

    /**
     * The name of one thing rather than a common noun: it starts with a capital, as « Sénat » and
     * « Assemblée nationale » do, or is a number alone, as the article « 49.3 » is. Initials such as
     * CV and IA are common nouns (« un CV »), and so is « un 4 et demi ».
     */
    fun isName(term: String): Boolean {
        val first = term.substringBefore(' ')
        val start = first.firstOrNull() ?: return false
        return (start.isUpperCase() && first.any { it.isLowerCase() }) || term.none { it.isLetter() }
    }

    // No y: « le yoga », « le yaourt ».
    private val VOWELS = "aàâeéèêëiîïoôuùûüœæ".toSet()

    /** The nouns shown with le, la, du or de la that start with a silent h: « l'hébreu » and « de l'huile », but « la haine » and « le hindi ». */
    private val SILENT_H = setOf(
        "haïtien", "hébreu", "habileté", "habillement", "hameçonnage", "harmonie", "herbe", "heure avancée", "heure d'été",
        "hibernation", "hilarité", "histoire-géo", "homophobie", "homosexualité", "honneur", "honnêteté",
        "horticulture", "hospitalité", "hostilité", "huile", "huile de chauffage", "humanisme", "humanité",
        "humidité", "humilité", "humour", "humus", "hydratation", "hydrate", "hydraulique", "hydrogène", "hydromel",
        "hydroxyde", "hygiène", "hyperactivité", "hyperespace", "hypertension", "hypnose", "hypnotisme",
        "hypocrisie", "hypophyse", "hypothalamus", "hypothermie", "hypoxie", "hystérie", "hébergement", "hélium",
        "hémoglobine", "héparine", "héroïsme", "hérédité", "hétérosexualité", "hôtellerie",
    )

    internal fun isNoun(entry: Entry): Boolean = when (entry.pos) {
        "nom", "abréviation" -> true
        null -> entry.type == EntryType.Word
        else -> false
    }
}
