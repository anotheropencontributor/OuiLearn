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
    private val ARTICLE = Regex("^(une? |les? |la |l'|du |de la )")

    /**
     * [alt] on [entry]'s page, where [card] is what a tap on it opens. Null where it stands as it is written: on the
     * page of a word that is no noun, where the card is no noun, and where the card's own title has no article. What
     * the noun means here can call for another article than its card's: [IN_THIS_SENSE].
     *
     * A pair is shown whole, « un nouveau / une nouvelle », unless the list means only one of the two: « une
     * copine » on « une blonde ». A word that the card writes another way has the article that goes with it, « des
     * tongs » and « une pelle à poussière », and so has one without a card whose gender is known.
     */
    fun shown(alt: Alternative, entry: Entry, card: Entry?): LinkedNoun? {
        if (!Articles.isNoun(entry)) return null
        val text = IN_THIS_SENSE[entry.id to alt.term] ?: return byRule(alt, card)
        return LinkedNoun(text, if (text.startsWith("l'")) card?.gender else null)
    }

    /** The same without [IN_THIS_SENSE]. */
    internal fun byRule(alt: Alternative, card: Entry?): LinkedNoun? {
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
     * How a noun stands on the card that names it, by that card's ID and the noun, where the rules above would give
     * the article of another sense: the « fer » of « un fer à repasser » is « un fer », and its card is « du fer ».
     */
    internal val IN_THIS_SENSE: Map<Pair<String, String>, String> = buildMap {
        fun listed(text: String, vararg ids: String, term: String = text.removePrefix(ARTICLE.find(text)!!.value)) = ids.forEach { put(it to term, text) }
        // Counted here, or the masculine of two words with one spelling: « un passe » opens a door, « une passe » is in football.
        listed("un aide", "lx-second-noun")
        listed("un bas", "lx-chaussette-noun")
        listed("un beigne", "lx-beignet-noun", "lx-donut-noun")
        listed("un ennui", "lx-desagrement-noun", "lx-embetement-noun", "lx-emmerde-noun")
        listed("un fer", "fer-a-repasser")
        listed("un finale", "lx-final-noun")
        listed("un gaz", "lx-flatulence-noun")
        listed("un livre", "lx-bouquin-noun", "lx-ouvrage-noun")
        listed("un motorisé", "lx-camping-car-noun")
        listed("un passe", "lx-passe-partout-noun")
        listed("un plomb", "lx-fusible-noun")
        listed("un portable", "ordinateur-portable")
        listed("un positif", "lx-negatif-noun")
        listed("un soleil", "lx-tournesol-noun")
        listed("un sort", "lx-malefice-noun")
        listed("un tabac", "fr-bureau-de-tabac")
        listed("une crasse", "lx-vacherie-noun")
        listed("une critique", "lx-flatterie-noun", "lx-louange-noun")
        listed("une demie", "lx-demi-finale-noun")
        listed("une lessive", "qc-brassee")
        listed("une manche", "lx-set-noun")
        listed("une minuscule", "lx-capitale-noun", "lx-majuscule-noun")
        listed("une ouïe", "lx-branchie-noun")
        listed("une tour", "lx-building-noun")
        // The thing in general, where un or une names one of another kind: « la franchise » is frankness, « une franchise » an excess.
        listed("le baby-foot", "qc-soccer-de-table")
        listed("le baccalauréat", "lx-bac-noun")
        listed("le biais", "truchement")
        listed("le bien", "lx-mal-noun")
        listed("le bleu", "lx-azur-noun")
        listed("le cafard", "lx-melancolie-noun")
        listed("le calcul", "lx-arithmetique-noun")
        listed("le calme", "lx-anxiete-noun", "lx-quietude-noun", "lx-tranquillite-noun")
        listed("le catéchisme", "cate")
        listed("le champignon", "lx-accelerateur-noun")
        listed("le cinéma", "lx-cine-noun")
        listed("le courant", "lx-electricite-noun")
        listed("le fast-food", "restauration-rapide")
        listed("le jogging", "lx-running-noun")
        listed("le jugement", "lx-discernement-noun")
        listed("le mal", "lx-bien-noun")
        listed("le morpion", "qc-tic-tac-toe")
        listed("le nuage", "lx-cloud-noun")
        listed("le panache", "flamboyance")
        listed("le peuple", "lx-aristocratie-noun", "lx-plebe-noun")
        listed("le secret", "lx-clandestinite-noun")
        listed("le snowboard", "surf-des-neiges")
        listed("le soccer sur table", "qc-soccer-de-table")
        listed("le stop", "lx-auto-stop-noun")
        listed("le vélo", "lx-cyclisme-noun")
        listed("la cachette", "lx-cache-cache-noun")
        listed("la campagne", "lx-ville-noun")
        listed("la célébrité", "lx-renommee-noun")
        listed("la chasse-neige", "qc-poudrerie")
        listed("la comédie", "lx-chique-noun")
        listed("la compagnie", "lx-solitude-noun")
        listed("la connaissance", "lx-ignorance-noun", "lx-savoir-noun")
        listed("la côte", "lx-littoral-noun")
        listed("la crosse", "lx-lacrosse-noun")
        listed("la défense", "lx-attaque-noun", "lx-protection-noun")
        listed("la distraction", "lx-inattention-noun")
        listed("la faveur", "lx-disgrace-noun")
        listed("la fortune", "lx-destin-noun")
        listed("la franchise", "lx-duplicite-noun", "lx-fourberie-noun", "lx-franc-parler-noun", "lx-honnetete-noun", "lx-hypocrisie-noun", "lx-sincerite-noun")
        listed("la fusion", "lx-fission-noun")
        listed("la gerbe", "lx-vomi-noun")
        listed("la lutte", "lx-catch-noun")
        listed("la maternité", "lx-paternite-noun")
        listed("la matière", "lx-antimatiere-noun")
        listed("la mesure", "lx-moderation-noun")
        listed("la mousse", "lx-ecume-noun")
        listed("la peine", "lx-chagrin-noun", "lx-joie-noun", "lx-tristesse-noun")
        listed("la pose", "lx-depose-noun")
        listed("la prétention", "lx-suffisance-noun")
        listed("la raison", "lx-tort-noun")
        listed("la ruse", "lx-candeur-noun", "lx-fourberie-noun")
        listed("la variété", "lx-diversite-noun", "lx-monotonie-noun")
        listed("la veine", "lx-guigne-noun")
        listed("la vérité", "lx-mensonge-noun", "lx-veracite-noun")
        listed("la vertu", "lx-depravation-noun")
        listed("la vue", "lx-cecite-noun", "lx-vision-noun")
        listed("les convenances", "lx-bienseance-noun", term = "convenance")
        listed("les vacances d'été", "fr-grandes-vacances")
        listed("les vacances d'hiver", "qc-semaine-de-relache")
        listed("l'abattement", "lx-euphorie-noun", "lx-exaltation-noun")
        listed("l'action", "lx-inaction-noun")
        listed("l'activité", "lx-inactivite-noun", "lx-oisivete-noun")
        listed("l'adresse", "lx-dexterite-noun", "lx-habilete-noun")
        listed("l'affection", "lx-attachement-noun", "lx-tendresse-noun")
        listed("l'allure", "lx-prestance-noun")
        listed("l'apparition", "lx-emergence-noun")
        listed("l'arrêt", "lx-cessation-noun")
        listed("l'assurance", "confiance-en-soi", "lx-aplomb-noun", "lx-certitude-noun")
        listed("l'audition", "lx-ouie-noun")
        listed("l'éclat", "lx-brillance-noun")
        listed("l'emploi", "lx-usage-noun", "lx-utilisation-noun")
        listed("l'entente", "lx-concorde-noun", "lx-zizanie-noun")
        listed("l'entretien", "lx-maintenance-noun")
        listed("l'expérience", "lx-inexperience-noun")
        listed("l'intérêt", "lx-indifference-noun")
        listed("l'ordre", "lx-anarchie-noun", "lx-chaos-noun", "lx-desordre-noun", "lx-fouillis-noun", "lx-pagaille-noun")
        listed("l'unité", "lx-cohesion-noun")
        listed("l'urgence", "tp-urgences")
        listed("du liquide", "qc-argent-comptant", "tp-especes")
        listed("du scotch", "ruban-adhesif")
        listed("du vernis", "vernis-a-ongles")
        listed("de la morue", "lx-cabillaud-noun")
    }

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
