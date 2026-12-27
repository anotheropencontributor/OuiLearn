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
 * elide (« l'arbre » hides the gender). Names, and the nouns French only uses with le, la or les,
 * are shown with that article instead, and those it uses with no article, such as « août », stand alone.
 */
object Articles {
    /**
     * A noun with one gender a learner can be asked to give an article for. Homographs like livre
     * (m. book, f. pound) are [Gender.Both]. Nouns that only take the definite article, such as « Sénat »,
     * or none, such as « août », are left out: typing one bare or with an article of its gender is right.
     * The ones in [TITLED_WITH_LE_OR_LA] stay in, since le or la is part of learning them.
     */
    fun hasGender(entry: Entry): Boolean =
        isNoun(entry) && (entry.id in TITLED_WITH_LE_OR_LA || !takesDefinite(entry)) && !takesNone(entry) &&
            entry.gender.let { it == Gender.Masculine || it == Gender.Feminine }

    /**
     * The headword with its indefinite article, or null when it isn't a noun, has no single gender, or
     * [takesNone].
     * A noun with a [Entry.feminine] has both: « un ami / une amie ».
     * A noun that [takesDefinite] gets le, la, l' or les instead: there is one Sénat and one 49.3, so
     * French says « le Sénat », « l'Assemblée nationale » and « le 49.3 », never « un Sénat ».
     */
    fun withArticle(entry: Entry): String? {
        if (!isNoun(entry) || takesNone(entry)) return null
        val term = entry.term
        if (entry.feminine.isNotEmpty()) {
            // « un ami / une amie », « le président de la République / la présidente de la République »
            val definite = takesDefinite(entry)
            fun form(word: String, gender: Gender) =
                if (definite) withDefiniteArticle(word, gender) ?: word else (if (gender == Gender.Masculine) "un " else "une ") + word
            return form(term, Gender.Masculine) + " / " + form(entry.feminine.first(), Gender.Feminine) +
                entry.feminine.drop(1).joinToString("") { " ($it)" }
        }
        if (takesDefinite(entry)) return withDefiniteArticle(term, entry.gender)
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
     * « rentrer au bercail », « à l'insu de ». So are those in [TITLED_WITH_LE_OR_LA].
     */
    fun takesDefinite(entry: Entry): Boolean =
        isNoun(entry) && !takesNone(entry) && entry.id !in COMMON_WITH_A_CAPITAL &&
            (isName(entry.term) || entry.id in MAINLY_DEFINITE || entry.id in TITLED_WITH_LE_OR_LA)

    /**
     * A noun French uses with no article: « en août », « il est minuit », « virer à tribord », « jouer à
     * cache-cache », « sur internet », « à Pâques », « en Haïti ». A noun that only lives in a phrase
     * without one, such as « en vrac » or « sans encombre », is here too.
     */
    fun takesNone(entry: Entry): Boolean = entry.id in NO_ARTICLE

    /** Whether the noun's own article is l', which doesn't show the gender: « l'est », « l'anglais ». */
    fun hidesGender(entry: Entry): Boolean =
        takesDefinite(entry) && withArticle(entry)?.startsWith("l'") == true

    // « un Noël en famille », « un joyeux Noël »: a capital, but un like any other noun.
    private val COMMON_WITH_A_CAPITAL = setOf("lx-noel-noun")

    private val MAINLY_DEFINITE = setOf(
        "tp-president-republique",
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
        "eau-du-robinet",
        "lx-nord-noun", "lx-sud-noun", "lx-est-noun", "lx-ouest-noun",
        "lx-nord-est-noun", "lx-nord-ouest-noun", "lx-sud-est-noun", "lx-sud-ouest-noun",
        "lx-occident-noun", "ponant",
        "petite-reine",
        "wc",
        "fr-grandes-vacances",
        "tp-maths",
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
    )

    /**
     * Nouns that can take un or une, but not in the first meaning of their card, or hardly ever: « le
     * lendemain », « le cloud ». For some, un or une names another thing on the card: « un présent » is a
     * gift, « une droite » a line, « une presse » a machine, and « une toilette » an outfit. Sports and
     * subjects are here too: « le tennis », « la chimie ». Only nouns with le or la are here. With l' the
     * title would hide the gender (« l'informatique »), so those keep un or une.
     */
    private val TITLED_WITH_LE_OR_LA = setOf(
        "lx-lendemain-noun", "lx-surlendemain-noun", "lx-veille-noun", "lx-gauche-noun",
        "lx-droite-noun", "lx-principal-noun", "lx-mieux-noun", "lx-present-noun",
        "lx-dehors-noun", "lx-dedans-noun", "lx-cloud-noun", "lx-moi-noun",
        "lx-premier-noun", "lx-suivant-noun", "lx-bienvenu-noun",
        "lx-gros-noun", "lx-positif-noun", "lx-necessaire-noun", "lx-bac-noun",
        "demie-noun", "lx-baille-noun", "lx-tombee-noun", "lx-police-noun",
        "lx-presse-noun", "lx-marine-noun", "lx-dalai-lama-noun", "lx-papaute-noun",
        "francophonie", "lx-secu-noun", "fr-rsa", "fr-smic",
        "lx-braille-noun", "lx-stratosphere-noun", "lx-zodiaque-noun", "lx-ramadan-noun",
        "lx-box-office-noun", "qu-en-dira-t-on", "lx-bien-fonde-noun", "haute-mer",
        "qc-fee-des-dents", "fr-petite-souris", "troisieme-age", "qc-temps-des-fetes",
        "qc-temps-des-sucres", "point-du-jour", "tombee-de-la-nuit", "lever-du-jour",
        "tp-cout-de-la-vie", "tp-rechauffement-climatique", "changement-climatique", "tp-transition-energetique",
        "tp-fonction-publique", "restauration-rapide", "mal-de-mer", "toilette-soins",
        "lx-football-noun", "lx-foot-noun", "lx-rugby-noun", "lx-soccer-noun",
        "lx-basket-noun", "lx-volley-noun", "lx-volley-ball-noun", "lx-handball-noun",
        "lx-hand-noun", "lx-hockey-noun", "hockey-sur-glace", "lx-baseball-noun",
        "lx-softball-noun", "qc-balle-molle", "qc-ballon-panier", "qc-ballon-volant",
        "lx-badminton-noun", "lx-tennis-noun", "tennis-de-table", "lx-ping-pong-noun",
        "lx-golf-noun", "lx-squash-noun", "lx-cricket-noun", "lx-lacrosse-noun",
        "lx-curling-noun", "petanque", "lx-judo-noun", "lx-karate-noun",
        "lx-taekwondo-noun", "lx-kendo-noun", "lx-kung-fu-noun", "lx-sumo-noun",
        "lx-capoeira-noun", "lx-boxe-noun", "lx-catch-noun", "lx-natation-noun",
        "lx-plongee-noun", "lx-surf-noun", "lx-rafting-noun", "lx-cyclisme-noun",
        "course-a-pied", "lx-patinage-noun", "ski-de-fond", "lx-gymnastique-noun",
        "tp-musculation", "lx-muscu-noun", "lx-fitness-noun", "lx-yoga-noun",
        "lx-parachutisme-noun", "parapente", "lx-karting-noun",
        "lx-chimie-noun", "lx-biochimie-noun", "lx-biologie-noun", "lx-botanique-noun",
        "lx-zoologie-noun", "lx-geologie-noun", "lx-paleontologie-noun", "lx-meteorologie-noun",
        "lx-medecine-noun", "lx-chirurgie-noun", "lx-neurochirurgie-noun", "lx-cardiologie-noun",
        "lx-neurologie-noun", "lx-pediatrie-noun", "lx-gynecologie-noun", "lx-radiologie-noun",
        "lx-traumatologie-noun", "lx-toxicologie-noun", "lx-pharmacologie-noun", "lx-physiologie-noun",
        "lx-psychiatrie-noun", "lx-psychanalyse-noun", "lx-psychologie-noun", "lx-parapsychologie-noun",
        "lx-sociologie-noun", "lx-criminologie-noun", "lx-victimologie-noun", "lx-philosophie-noun",
        "philo", "lx-theologie-noun", "lx-linguistique-noun", "phonetique",
        "tp-geographie", "lx-geo-noun", "lx-geometrie-noun", "lx-trigonometrie-noun",
        "trigo", "lx-mecanique-noun", "lx-thermodynamique-noun", "lx-balistique-noun",
        "robotique", "lx-cryogenie-noun", "lx-metallurgie-noun", "lx-cosmetologie-noun",
    )

    private val NO_ARTICLE = setOf(
        "lx-janvier-noun", "lx-fevrier-noun", "lx-mars-noun", "lx-avril-noun", "lx-mai-noun", "lx-juin-noun",
        "lx-juillet-noun", "lx-aout-noun", "lx-septembre-noun", "lx-octobre-noun", "lx-novembre-noun", "lx-decembre-noun",
        "lx-midi-noun", "lx-minuit-noun",
        "lx-babord-noun", "lx-tribord-noun",
        "lx-cache-cache-noun", "lx-colin-maillard-noun",
        "lx-internet-noun",
        "paques", "halloween",
        "haiti",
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

    /** The nouns shown with le or la that start with a silent h: « l'hébreu », but « la haute » and « le hindi ». */
    private val SILENT_H = setOf("haïtien", "hébreu")

    private fun isNoun(entry: Entry): Boolean = when (entry.pos) {
        "nom", "abréviation" -> true
        null -> entry.type == EntryType.Word
        else -> false
    }
}
