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

import app.ouilearn.core.deck.EntryType

/** An expression, a construction, or a linking word, as [ExpressionWords] reads it. */
data class Phrase(val id: String, val term: String, val type: EntryType)

/**
 * Which expressions use a word, and which words an expression is made of: « tomber dans les pommes »
 * is on the page of « pomme », and « pomme » on its own. Each word is read in its place in the
 * expression, as [WordMarker] reads any sentence, so a look-alike doesn't count.
 *
 * Grammar words are left out. So are the [LIGHT] ones wherever another word says what the expression is
 * about: « avoir besoin de » is on the page of « besoin » only, « avoir à » on the page of « avoir ».
 */
class ExpressionWords(marker: WordMarker, phrases: List<Phrase>) {
    private val words: Map<String, List<MarkWord>> = phrases.associate { it.id to wordsOf(marker, it) }

    private val phrases: Map<String, List<String>> =
        words.flatMap { (id, found) -> found.map { it.id to id } }.groupBy({ it.first }, { it.second })

    /** The expressions, constructions, and linking words that use the word [wordId], in the order they were given. */
    fun using(wordId: String): List<String> = phrases[wordId].orEmpty()

    /** The words of the expression [id] that say something by themselves, as they come in it. */
    fun of(id: String): List<MarkWord> = words[id].orEmpty()

    private fun wordsOf(marker: WordMarker, phrase: Phrase): List<MarkWord> {
        val misread = MISREAD[phrase.id].orEmpty()
        val found = read(phrase).flatMap { marker.singleWords(it) }.mapNotNull { it.word }
            .mapNotNull { if (it.id in misread) misread[it.id]?.let(marker::word) else it }
            .filter { !it.grammar && it.id != phrase.id }
            .distinctBy { it.id }
        val telling = found.filter { it.id !in LIGHT }
        // A linking word around a light one is a fixed phrase: « c'est pourquoi » teaches nothing about « être ».
        return if (telling.isEmpty() && misread.isEmpty() && phrase.type != EntryType.Connector && phrase.id !in FROZEN) found else telling
    }

    companion object {
        /** The words in so many expressions that a list of them all would say nothing. */
        private val LIGHT = setOf(
            "lx-etre-verb", "lx-avoir-verb", "lx-faire-verb", "lx-aller-verb", "lx-mettre-verb",
            "lx-pas-adv", "lx-plus-adv", "lx-moins-adv", "lx-si-adv", "lx-non-adv",
        )

        /** Phrases in which « être » or « avoir » never changes, so that they teach nothing about the verb. */
        private val FROZEN = setOf(
            "que-ce-soit", "ne-serait-ce-que", "ne-fut-ce-que", "quoi-que-ce-soit", "ce-n-est-pas-que", "fut-ce", "n-etait",
            "il-n-y-a-pas-de-quoi", "il-n-est-que-de", "il-n-est-pas-jusqu-a", "c-est-a-qui", "c-etait-moins-une",
            "comme-si-de-rien-n-etait",
        )

        /**
         * Words that a phrase only looks like it has, by its id, with the one it does have or null: the « somme »
         * of « en somme » isn't « sommer », and « tomber des nues » has the clouds of old, not « nu ».
         */
        internal val MISREAD: Map<String, Map<String, String?>> = mapOf(
            "quitte-a" to mapOf("lx-quitter-verb" to "lx-quitte-adj"),
            "etre-en-passe-de" to mapOf("passe-pass" to null),
            "etre-a-meme-de" to mapOf("lx-meme-adv" to null),
            "fort-de" to mapOf("lx-fort-adv" to "lx-fort-adj"),
            "se-faire-fort-de" to mapOf("lx-fort-adv" to "lx-fort-adj"),
            "tp-tout-droit" to mapOf("lx-droit-adj" to "lx-droit-adv"),
            "en-somme" to mapOf("lx-sommer-verb" to "le-la-somme"),
            "mis-a-part" to mapOf("lx-partir-verb" to null),
            "sur-le-qui-vive" to mapOf("lx-vif-adj" to null),
            "pouvez-vous-repeter" to mapOf("lx-plaire-verb" to null),
            "l-addition" to mapOf("lx-plaire-verb" to null),
            "la-facture" to mapOf("lx-plaire-verb" to null),
            "qui-plus-est" to mapOf("lx-plaire-verb" to null),
            "ca-caille" to mapOf("lx-caille-noun" to "lx-cailler-verb"),
            "etre-de-mise" to mapOf("lx-mettre-verb" to "lx-mise-noun"),
            "pourvu-que" to mapOf("lx-pourvoir-verb" to null),
            "vu-que" to mapOf("lx-voir-verb" to null),
            "porter-atteinte-a" to mapOf("lx-atteindre-verb" to "lx-atteinte-noun"),
            "tp-decouvert" to mapOf("lx-decouvrir-verb" to "lx-decouvert-noun"),
            "tp-rentree-litteraire" to mapOf("lx-rentrer-verb" to "lx-rentree-noun"),
            "tp-levee-de-boucliers" to mapOf("lx-lever-verb" to "lx-levee-noun"),
            "pas-de-nouvelles-bonnes-nouvelles" to mapOf("lx-nouveau-adj" to "lx-nouvelle-noun"),
            "tp-genre" to mapOf("lx-tic-noun" to null, "lx-langage-noun" to null),
            "c-est-poche" to mapOf("lx-poche-noun" to null),
            "c-est-plate" to mapOf("lx-plat-adj" to null),
            "tomber-des-nues" to mapOf("lx-nu-adj" to null),
            "tp-a-plus" to mapOf("lx-avoir-verb" to null),
            "a-priori" to mapOf("lx-avoir-verb" to null),
            "vis-a-vis-de" to mapOf("lx-vivre-verb" to null),
            "maille-a-partir" to mapOf("lx-maille-noun" to null, "lx-partir-verb" to null),
            "par-consequent" to mapOf("lx-consequent-adj" to null),
            "tp-chum-blonde" to mapOf("lx-blond-noun" to "blonde"),
            "tout-a-fait" to mapOf("lx-faire-verb" to null),
            "tp-c-est-mort" to mapOf("lx-mourir-verb" to "lx-mort-adj"),
            "coup-monte" to mapOf("lx-monte-adj" to "lx-monter-verb"),
            "en-meme-temps" to mapOf("lx-meme-adv" to "lx-meme-adj"),
            "en-particulier" to mapOf("lx-particulier-noun" to "lx-particulier-adj"),
            "faire-expres-de" to mapOf("lx-expres-adj" to "lx-expres-adv"),
            "coup-de-froid" to mapOf("lx-froid-adj" to "lx-froid-noun"),
            "tirer-au-clair" to mapOf("lx-clair-noun" to "lx-clair-adj"),
            "haut-comme-trois-pommes" to mapOf("lx-haut-noun" to "lx-haut-adj"),
            "tp-avoir-un-petit-creux" to mapOf("lx-petit-noun" to "lx-petit-adj", "lx-creux-adj" to null),
            "petits-plats-dans-les-grands" to mapOf("lx-grand-noun" to "lx-grand-adj"),
            "raison-du-plus-fort" to mapOf("lx-fort-adv" to "lx-fort-adj", "lx-meilleur-noun" to "meilleur-better"),
            "le-meilleur-des-mondes" to mapOf("lx-meilleur-noun" to "meilleur-better"),
            "il-s-en-faut-de-peu" to mapOf("lx-peu-noun" to "lx-peu-adv"),
            "bon-gre-mal-gre" to mapOf("lx-mal-adv" to "lx-mal-adj"),
            "il-pleut-a-verse" to mapOf("lx-verser-verb" to "lx-verse-noun"),
            "filer-a-l-anglaise" to mapOf("lx-anglais-noun" to null),
            "a-tort-et-a-travers" to mapOf("lx-travers-noun" to null),
            "qc-parler-a-travers-son-chapeau" to mapOf("lx-travers-noun" to null),
            "bienvenue-chez-nous" to mapOf("bienvenue-qc" to null),
            "a-part" to mapOf("lx-partir-verb" to "lx-part-noun"),
            "a-partir-du-moment-ou" to mapOf("lx-partir-verb" to null),
            "a-plat" to mapOf("lx-plat-noun" to "lx-plat-adj"),
            "des-a-present" to mapOf("lx-present-adj" to "lx-present-noun"),
            "en-boucher-un-coin" to mapOf("lx-boucher-noun" to "lx-boucher-verb"),
            "en-pratique" to mapOf("lx-pratique-adj" to "lx-pratique-noun"),
            "haut-la-main" to mapOf("lx-haut-noun" to "lx-haut-adj"),
            "porter-aux-nues" to mapOf("lx-nu-adj" to null),
            "prendre-froid" to mapOf("lx-froid-adj" to "lx-froid-noun"),
            "prendre-part" to mapOf("lx-partir-verb" to "lx-part-noun"),
            "remettre-a-neuf" to mapOf("neuf-nine" to "lx-neuf-adj"),
            "sain-et-sauf" to mapOf("lx-sauver-verb" to null),
            "sans-faire-expres" to mapOf("lx-expres-adj" to "lx-expres-adv"),
            "seance-tenante" to mapOf("lx-tenant-noun" to null),
            "somme-toute" to mapOf("lx-sommer-verb" to "le-la-somme"),
            "tailler-le-bout-de-gras" to mapOf("lx-gras-adj" to "lx-gras-noun"),
            "tourner-en-ridicule" to mapOf("lx-ridicule-adj" to "lx-ridicule-noun"),
            "par-manque-de" to mapOf("lx-manquer-verb" to "lx-manque-noun"),
            "se-faire-avoir" to mapOf("lx-avoir-verb" to null),
            "sens-dessus-dessous" to mapOf("lx-sentir-verb" to null),
            "a-plat-ventre" to mapOf("lx-plat-noun" to "lx-plat-adj"),
            "d-affilee" to mapOf("lx-affile-adj" to null),
            "au-total" to mapOf("lx-total-adj" to null),
            "par-ecrit" to mapOf("lx-ecrire-verb" to "lx-ecrit-noun"),
            "tout-haut" to mapOf("lx-haut-noun" to "lx-haut-adv"),
            "tout-bas" to mapOf("lx-bas-adj" to "lx-bas-adv"),
            "un-par-un" to mapOf("lx-par-noun" to null),
            "a-cloche-pied" to mapOf("lx-cloche-noun" to null),
            "a-l-ancienne" to mapOf("ancien-noun" to null),
            "a-la-queue-leu-leu" to mapOf("lx-leu-noun" to null),
            "eclater-de-rire" to mapOf("lx-rire-verb" to "lx-rire-noun"),
            "dire-au-revoir" to mapOf("lx-revoir-verb" to null),
            "lacher-prise" to mapOf("lx-prendre-verb" to "lx-prise-noun"),
        )

        private val GRAMMAR = Regex("""\s\+.*$""")
        private val ASIDE = Regex("""\([^)]*\)""")
        private val PLACEHOLDER =
            Regex("""\b(qqn|qqch|participe (passé|présent)|infinitif|subjonctif|conditionnel|indicatif|gérondif|imparfait|nom|adjectif|adverbe)\b""")
        private val BRACKETS = Regex("""[()]""")

        /**
         * What a card's notation stands for, one line for each side of a slash. What is in brackets belongs
         * to an expression, « attache ta tuque (avec de la broche) », and only comments on a construction.
         */
        internal fun read(phrase: Phrase): List<String> = phrase.term.replace("(e)", "").split(" / ").map {
            val side = it.replace(GRAMMAR, "")
            val said = if (phrase.type == EntryType.Construction) side.replace(ASIDE, " ") else side
            said.replace(PLACEHOLDER, " ").replace(BRACKETS, " ").trim()
        }.filter { it.isNotEmpty() }
    }
}
