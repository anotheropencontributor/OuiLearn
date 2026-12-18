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

package app.ouilearn.core.phrases

/**
 * Phrases that can answer each other's questions although their cards share no word, synonym or
 * gloss: « coup sur coup » fits « trois matchs ___ » as well as « de suite ». Each group was checked
 * against the sentences and English the trainers show; no phrase in a group is offered as a wrong
 * choice against another in the same group. Terms are written as the trainers show them.
 */
internal object Interchangeable {
    private val groups: List<List<String>> = listOf(
        // Greetings and replies
        listOf("bonjour", "salut"),
        listOf("salut", "au revoir", "à bientôt", "à plus tard", "à plus / A+"),
        listOf("comment ça va ?", "quoi de neuf ?"),
        listOf("de rien", "je vous en prie / je t'en prie", "bienvenue", "pas de problème"),
        listOf("pas de problème", "d'accord", "d'acc", "ça marche", "bien sûr"),
        listOf("tout à fait", "bien sûr", "je suis d'accord (avec toi)", "j'avoue"),
        listOf("merci", "merci infiniment"),
        listOf("je suis désolé(e)", "je suis désolé(e) / excuse-moi", "je suis désolé(e) pour toi"),
        // Comfort and reactions
        listOf("ce n'est pas grave", "ne t'en fais pas", "ça va bien aller"),
        listOf("tant pis", "ce n'est pas grave"),
        listOf("ce n'est pas la mer à boire", "ce n'est pas grave", "c'est du gâteau"),
        listOf("tant mieux", "trop bien"),
        // Feelings
        listOf("c'est dommage", "c'est plate", "c'est poche"),
        listOf("ça m'est égal", "ça ne me fait ni chaud ni froid"),
        listOf("en avoir marre (de)", "en avoir par-dessus la tête", "être tanné (de qqch)", "être tanné"),
        listOf("broyer du noir", "avoir le cafard", "un coup de blues"),
        listOf("être aux anges", "fou de joie / folle de joie", "être aux oiseaux"),
        listOf("avoir la pêche", "avoir le moral"),
        // States
        listOf("avoir faim / avoir soif", "avoir une faim de loup", "avoir la dalle", "avoir un petit creux"),
        listOf("être à bout", "être en PLS", "être brûlé", "être crevé"),
        listOf("être débordé(e)", "avoir du pain sur la planche"),
        listOf("être à découvert", "être dans le rouge", "être fauché(e)"),
        // Behaviour
        listOf("tourner autour du pot", "noyer le poisson"),
        listOf("raconter des salades", "parler à travers son chapeau"),
        listOf("peigner la girafe", "se tourner les pouces", "perdre son temps"),
        listOf("avoir un poil dans la main", "avoir la flemme (de + infinitif)"),
        listOf("mettre la main à la pâte", "donner un coup de main (à qqn)"),
        // Outcomes
        listOf("c'est la fin des haricots", "les carottes sont cuites"),
        listOf("pour des prunes", "en vain"),
        listOf("c'est mort", "rien à faire"),
        listOf("tomber dans le panneau", "se faire passer un sapin", "se faire rouler"),
        listOf("faire un tabac", "se vendre comme des petits pains"),
        listOf("tourner la page", "passer l'éponge"),
        listOf("le coup de grâce", "un coup de massue"),
        // Time and manner
        listOf("coup sur coup", "de suite"),
        listOf("en un clin d'œil", "en un tour de main"),
        listOf("tout à l'heure", "plus tard", "tantôt"),
        listOf("sur le coup", "au début (de)"),
        listOf("à coup sûr", "sans doute"),
        listOf("sans mentir", "à la vérité"),
        // Others
        listOf("valoir le coup", "ça vaut le coup (de + infinitif)", "valoir la peine"),
        listOf("tomber amoureux (de qqn)", "avoir le coup de foudre (pour qqn / qqch)", "tomber en amour (avec qqn)"),
        listOf("un temps de chien", "un froid de canard", "un coup de froid"),
        listOf("mon œil !", "quand les poules auront des dents"),
        listOf("malin comme un singe", "rusé comme un renard"),
        listOf("faire des économies", "se serrer la ceinture"),
        // Constructions
        listOf("avoir intérêt à + infinitif", "tu devrais + infinitif"),
        // Linking words whose job labels differ but whose sentences take either
        listOf("au fait", "d'ailleurs"),
        listOf("au fait", "sinon"),
        listOf("après tout", "puisque"),
        listOf("après tout", "d'ailleurs"),
    )

    /** Every term in the list, for the test that checks each one still exists in a trainer. */
    val terms: Set<String> get() = groups.flatten().toSet()

    private val groupsOf: Map<String, Set<Int>> by lazy {
        val out = HashMap<String, MutableSet<Int>>()
        groups.forEachIndexed { index, group -> group.forEach { out.getOrPut(PhraseDrill.key(it)) { mutableSetOf() } += index } }
        out
    }

    fun together(a: String, b: String): Boolean {
        val first = groupsOf[PhraseDrill.key(a)] ?: return false
        val second = groupsOf[PhraseDrill.key(b)] ?: return false
        return first.any { it in second }
    }
}
