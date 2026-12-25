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
        listOf("au revoir", "à tout à l'heure"),
        listOf("à plus / A+", "à tout à l'heure"),
        listOf("bienvenue (chez nous) !", "tire-toi une bûche"),
        listOf("comment ça va ?", "quoi de neuf ?"),
        listOf("de rien", "je vous en prie / je t'en prie", "bienvenue", "pas de problème"),
        listOf("pas de problème", "d'accord", "d'acc", "ça marche", "bien sûr"),
        listOf("tout à fait", "bien sûr", "je suis d'accord (avec toi)", "j'avoue"),
        listOf("merci", "merci infiniment"),
        listOf("je suis désolé(e)", "je suis désolé(e) pour toi"),
        // Comfort and reactions
        listOf("ce n'est pas grave", "ne t'en fais pas", "ça va bien aller"),
        listOf("tant pis", "ce n'est pas grave"),
        listOf("ce n'est pas la mer à boire", "ce n'est pas grave", "c'est du gâteau"),
        listOf("tant mieux", "trop bien"),
        listOf("trop bien", "c'est trop bien", "c'est malade"),
        listOf("c'est dommage", "tant pis", "pas de chance !"),
        listOf("tant pis", "c'est la vie"),
        listOf("je n'en reviens pas", "sans blague ?"),
        listOf("pas forcément", "ça dépend"),
        // Feelings
        listOf("c'est dommage", "c'est plate", "c'est poche"),
        listOf("ça m'est égal", "ça ne me fait ni chaud ni froid"),
        listOf("en avoir marre (de)", "en avoir par-dessus la tête", "être tanné (de qqch)", "être tanné", "en avoir ras le bol", "en avoir plein le casque", "avoir son voyage"),
        listOf("broyer du noir", "avoir le cafard", "un coup de blues", "avoir le cœur gros", "en avoir gros sur la patate", "avoir la falle basse"),
        listOf("être aux anges", "fou de joie / folle de joie", "être aux oiseaux", "gai comme un pinson"),
        listOf("avoir la pêche", "avoir le moral"),
        listOf("péter les plombs", "péter une coche", "perdre la tête"),
        listOf("avoir une araignée au plafond", "perdre la tête"),
        listOf("se faire des cheveux blancs", "se faire du souci"),
        listOf("être sur le gros nerf", "avoir les nerfs à fleur de peau", "être sur le qui-vive"),
        listOf("être sur le gros nerf", "avoir le trac"),
        // States
        listOf("avoir faim / avoir soif", "avoir une faim de loup", "avoir la dalle", "avoir un petit creux", "avoir l'estomac dans les talons"),
        listOf("être à bout", "être en PLS", "être brûlé", "être au bout du rouleau"),
        listOf("dormir comme un loir", "dormir sur ses deux oreilles"),
        listOf("passer une nuit blanche", "ne pas fermer l'œil (de la nuit)"),
        listOf("être débordé(e)", "avoir du pain sur la planche", "être sous l'eau", "avoir de la broue dans le toupet"),
        listOf("être à découvert", "être dans le rouge"),
        listOf("tirer le diable par la queue", "joindre les deux bouts", "avoir du mal à boucler les fins de mois"),
        listOf("être dans les choux", "être dans de beaux draps"),
        listOf("être dans le coup", "être au courant (de qqch)"),
        // Behaviour
        listOf("tourner autour du pot", "noyer le poisson"),
        listOf("raconter des salades", "parler à travers son chapeau"),
        listOf("peigner la girafe", "se tourner les pouces", "perdre son temps"),
        listOf("perdre son temps", "niaiser avec la puck", "se tâter"),
        listOf("en faire tout un plat", "en faire tout un fromage"),
        listOf("avoir tort", "se mettre le doigt dans l'œil"),
        listOf("avoir un poil dans la main", "avoir la flemme (de + infinitif)"),
        listOf("mettre la main à la pâte", "donner un coup de main (à qqn)"),
        listOf("avoir les pieds sur terre", "avoir la tête sur les épaules"),
        listOf("avoir la langue bien pendue", "bavard comme une pie"),
        listOf("ne pas mâcher ses mots", "appeler un chat un chat", "ne pas y aller par quatre chemins"),
        listOf("ne pas y aller par quatre chemins", "sans ambages"),
        listOf("casser du sucre sur le dos (de qqn)", "dire du mal (de qqn)"),
        listOf("mener (qqn) en bateau", "rouler (qqn) dans la farine"),
        listOf("prendre position", "monter au créneau"),
        listOf("mettre les points sur les i", "remettre les pendules à l'heure"),
        listOf("tirer (qqch) au clair", "en avoir le cœur net"),
        listOf("s'en aller", "mettre les voiles"),
        listOf("faire fi de", "se rire de"),
        listOf("remettre en question", "battre en brèche"),
        // Outcomes
        listOf("c'est la fin des haricots", "les carottes sont cuites"),
        listOf("pour des prunes", "en vain"),
        listOf("c'est mort", "rien à faire"),
        listOf("les carottes sont cuites", "c'est mort"),
        listOf("pour des prunes", "sans raison"),
        listOf("tomber dans le panneau", "se faire passer un sapin", "se faire rouler", "être le dindon de la farce"),
        listOf("porter le chapeau", "être le dindon de la farce"),
        listOf("avaler des couleuvres", "prendre des vessies pour des lanternes"),
        listOf("faire chou blanc", "en être pour ses frais"),
        listOf("ce n'est pas de la tarte", "c'est chaud"),
        listOf("sauter aux yeux", "couler de source"),
        listOf("faire un tabac", "se vendre comme des petits pains", "faire florès"),
        listOf("tourner la page", "passer l'éponge"),
        listOf("le coup de grâce", "un coup de massue"),
        // Time and manner
        listOf("coup sur coup", "de suite"),
        listOf("en un clin d'œil", "en un tour de main", "en deux temps, trois mouvements", "en criant ciseau"),
        listOf("il y a belle lurette", "ça fait longtemps"),
        listOf("contre vents et marées", "coûte que coûte"),
        listOf("bon gré mal gré", "à contrecœur", "à son corps défendant"),
        listOf("tout à l'heure", "plus tard"),
        listOf("sur le coup", "au début (de)"),
        listOf("à coup sûr", "sans doute"),
        listOf("sans mentir", "à la vérité"),
        listOf("à la longue", "petit à petit", "peu à peu"),
        // Others
        listOf("valoir le coup", "valoir la peine"),
        listOf("tomber amoureux (de qqn)", "avoir le coup de foudre (pour qqn / qqch)", "tomber en amour (avec qqn)"),
        listOf("un temps de chien", "un froid de canard", "un coup de froid"),
        listOf("mon œil !", "quand les poules auront des dents"),
        listOf("quand les poules auront des dents", "ce n'est pas demain la veille"),
        listOf("ce n'est pas demain la veille", "c'est mort"),
        listOf("c'est n'importe quoi", "ne pas tenir debout", "ça a pas d'allure"),
        listOf("malin comme un singe", "rusé comme un renard"),
        listOf("faire des économies", "se serrer la ceinture"),
        listOf("se serrer la ceinture", "avoir du mal à boucler les fins de mois"),
        listOf("ça marche", "ça te dit ?"),
        // Constructions
        listOf("avoir intérêt à + infinitif", "tu devrais + infinitif"),
        listOf("il faut que + subjonctif", "avoir à + infinitif"),
        listOf("faire attention (à)", "attention à"),
        listOf("ce n'est pas la peine de + infinitif", "rien ne sert de + infinitif"),
        listOf("tenir à + infinitif / nom", "avoir envie de"),
        listOf("avoir tendance à + infinitif", "avoir l'habitude de + infinitif"),
        // Linking words whose job labels differ but whose sentences take either
        listOf("au fait", "d'ailleurs"),
        listOf("au fait", "sinon"),
        listOf("autrement dit", "bref"),
        listOf("au moment où + indicatif", "pendant que"),
        listOf("pour peu que + subjonctif", "si jamais"),
        listOf("après tout", "puisque"),
        listOf("après tout", "d'ailleurs"),
        listOf("d'ailleurs", "de toute façon"),
        listOf("en dernier lieu", "pour conclure", "en conclusion"),
        listOf("force est de constater que", "toujours est-il que", "il n'empêche que / n'empêche que"),
        listOf("à condition de + infinitif", "à force de + infinitif / nom"),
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
