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
 * A noun among the synonyms or opposites of another, with its article: « un petit » on « un grand »,
 * where « petit » alone reads as the adjective. [gender] is there to be shown beside it when the article hides it.
 */
data class LinkedNoun(val text: String, val gender: Gender? = null)

/**
 * How a noun's page lists the nouns it names. They have the article of the card they open, as its own title
 * has it. This is for the eye and the voice only: search and answers go by [Alternative.term].
 */
object LinkedNouns {
    /**
     * [alt] on [entry]'s page, where [card] is what a tap on it opens. Null where it stands as it is written: on the
     * page of a word that is no noun, where the card is no noun, and where the card's own title has no article.
     *
     * A pair is shown whole, « un nouveau / une nouvelle », unless the list means only one of the two: « une
     * copine » on « une blonde ». A word that the card writes another way has the article that goes with it, « des
     * tongs » and « une pelle à poussière », and so has one without a card whose gender is known.
     */
    fun shown(alt: Alternative, entry: Entry, card: Entry?): LinkedNoun? {
        if (!Articles.isNoun(entry)) return null
        if (alt.term in COUNTED[entry.id].orEmpty()) return card?.let { noun(alt.term, it.gender) }
        val given = alt.gender?.takeIf { it != Gender.Both }
        if (card != null && Articles.isNoun(card)) {
            fun form(gender: Gender?) = named(card.copy(term = alt.term, gender = gender, feminine = emptyList()))
            val feminine = card.gender == Gender.Feminine || card.gender == Gender.FemininePlural
            when {
                alt.term in card.feminine -> return form(Gender.Feminine)
                alt.term.equals(card.term, ignoreCase = true) -> return if (card.gender == Gender.Both && given != null) form(given) else named(card)
                alt.term in PLURALS_WITH_LES -> return LinkedNoun("les ${alt.term}")
                alt.term == card.term + "s" -> return noun(alt.term, if (feminine) Gender.FemininePlural else Gender.MasculinePlural)
                card.gender?.plural == true && alt.term + "s" == card.term -> return noun(alt.term, if (feminine) Gender.Feminine else Gender.Masculine)
                // « manque de chance » opens « un manque ».
                given == null && alt.term.startsWith(card.term.substringBefore(" (") + " ") -> return form(card.gender)
            }
        }
        return if (given != null) noun(alt.term, given) else WITHOUT_CARD[alt.term].takeIf { card == null }
    }

    private fun named(card: Entry): LinkedNoun? =
        Articles.withArticle(card)?.let { LinkedNoun(it, card.gender.takeIf { Articles.hidesGender(card) && Articles.hasGender(card) }) }

    /** With un, une, or des, unless it is a name. */
    private fun noun(term: String, gender: Gender?): LinkedNoun? =
        named(Entry(id = "", type = EntryType.Word, level = Level.A1, term = term, en = emptyList(), gender = gender, pos = "nom"))

    /**
     * Nouns meant in a sense that is counted, where the card's title has another in front, by the ID of the card
     * that names them: the « fer » of « un fer à repasser » is « un fer », and its card is « du fer ».
     */
    internal val COUNTED: Map<String, Set<String>> = mapOf(
        "fer-a-repasser" to setOf("fer"),
        "fr-bureau-de-tabac" to setOf("tabac"),
        "lx-branchie-noun" to setOf("ouïe"),
        "lx-chaussette-noun" to setOf("bas"),
        "lx-desagrement-noun" to setOf("ennui"),
        "lx-embetement-noun" to setOf("ennui"),
        "lx-emmerde-noun" to setOf("ennui"),
        "lx-flatulence-noun" to setOf("gaz"),
        "lx-fusible-noun" to setOf("plomb"),
        "lx-malefice-noun" to setOf("sort"),
        "lx-tournesol-noun" to setOf("soleil"),
        "lx-vacherie-noun" to setOf("crasse"),
        "qc-brassee" to setOf("lessive"),
    )

    /** Plurals that are met with les in the sense they are listed for: « les règles » on « la menstruation ». */
    internal val PLURALS_WITH_LES = setOf("affaires", "règles")

    /** The nouns that open no card and whose gender the deck doesn't give. */
    internal val WITHOUT_CARD: Map<String, LinkedNoun> = buildMap {
        fun with(article: String, vararg terms: String) = terms.forEach { put(it, LinkedNoun("$article $it")) }
        with(
            "un",
            "actif immobilisé", "agent de l'État", "annuaire téléphonique", "asile psychiatrique", "atterrissage sur la lune",
            "ballon à air chaud", "bateau à pédales", "boulier compteur", "câble de rallonge", "char de combat", "cireur de bottes",
            "cireur de chaussures", "coup de pied de coin", "courriel indésirable", "détecteur d'alcool", "drap de bain", "far breton",
            "faux nom", "film cochon", "hamburger au fromage", "joueur de hockey", "logiciel nuisible", "médecin urgentiste",
            "meneur d'hommes", "personnage public", "pistolet à impulsion électrique", "pot à eau", "radar automatique", "remède miracle",
            "système de sonorisation", "téléphone cellulaire", "téléphone mobile", "traumatisme psychique", "trou de nez",
        )
        with(
            "une",
            "applique murale", "baie de genièvre", "botte de cowboy", "cinquantaine d'années", "console de jeux", "hotte aspirante",
            "inflammation du péritoine", "joueuse de hockey", "laideronne", "lunette d'observation", "machine élévatrice",
            "mise en quarantaine", "mise en terre", "personne connue", "planche de skate", "rallonge électrique", "salle de danse",
            "série télé", "série télévisée", "solution miracle", "tondeuse à gazon", "venue au monde",
        )
        with("le", "créole haïtien", "football de table", "jeu de go", "moment présent", "réchauffement planétaire")
        with("la", "glande thyroïde", "house music", "musique pop", "peine de mort")
        with("de la", "sauge officinale")
        put("instant présent", LinkedNoun("l'instant présent", Gender.Masculine))
        put("alcool méthylique", LinkedNoun("de l'alcool méthylique", Gender.Masculine))
        put("hydroxyde de sodium", LinkedNoun("de l'hydroxyde de sodium", Gender.Masculine))
    }
}
