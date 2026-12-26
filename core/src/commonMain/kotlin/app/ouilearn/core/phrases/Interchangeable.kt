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
    val groups: List<List<String>> = listOf(
        // Greetings and replies
        listOf("bonjour", "salut"),
        listOf("salut", "au revoir", "à bientôt", "à plus tard", "à plus / A+"),
        listOf("au revoir", "à tout à l'heure"),
        listOf("bienvenue (chez nous) !", "tire-toi une bûche"),
        listOf("de rien", "je vous en prie / je t'en prie", "bienvenue", "pas de problème"),
        listOf("d'accord", "d'acc", "ça marche", "pas de problème", "c'est correct"),
        listOf("bonsoir", "bonne nuit", "à demain"),
        listOf("on y va !", "c'est parti !"),
        listOf("tout à fait", "bien sûr", "je suis d'accord (avec toi)", "j'avoue"),
        listOf("merci", "merci beaucoup", "merci infiniment"),
        listOf("ça va ?", "comment ça va ?", "quoi de neuf ?", "et toi ? / et vous ?"),
        listOf("ça va ?", "qu'est-ce qu'il y a ?", "qu'est-ce qui se passe ?", "qu'est-ce qui s'est passé ?"),
        listOf("toi aussi / vous aussi", "bonne journée", "bonne soirée", "à bientôt", "au revoir"),
        listOf("prends soin de toi / prenez soin de vous", "bonne journée", "bonne soirée", "bon courage !"),
        listOf("amuse-toi bien / amusez-vous bien", "bonne soirée"),
        listOf("bonnes vacances !", "bon voyage !"),
        listOf("à tout de suite", "à tout à l'heure", "à tantôt", "à bientôt", "à plus tard", "à plus / A+", "je reviens tout de suite"),
        listOf("non merci", "merci", "merci beaucoup"),
        listOf("je dois y aller", "on y va !", "au revoir"),
        listOf("j'arrive !", "on y va !", "avec plaisir", "d'accord", "d'acc", "ça marche"),
        listOf("asseyez-vous / assieds-toi", "fais comme chez toi / faites comme chez vous"),
        listOf("désolé(e) pour le retard", "je suis désolé(e)", "excusez-moi"),
        listOf("appelez la police !", "au secours !"),
        listOf("bonne soirée", "bonne journée", "bonne nuit", "au revoir"),
        listOf("bon week-end", "bonne soirée", "bonne journée"),
        listOf("bonne fin de semaine", "bonne soirée", "bonne journée"),
        listOf("avec plaisir", "bien sûr", "d'accord", "d'acc", "ça marche", "ça me va", "pas de problème"),
        listOf("vas-y / allez-y", "je vous en prie / je t'en prie"),
        listOf("un instant, s'il vous plaît", "ne quittez pas"),
        listOf("excusez-moi de vous déranger / excuse-moi de te déranger", "excusez-moi"),
        listOf("je suis désolé(e)", "je suis désolé(e) pour toi"),
        // Comfort and reactions
        listOf("ce n'est pas grave", "ne t'en fais pas", "ça va bien aller"),
        listOf("tant pis", "ce n'est pas grave", "ça ne fait rien"),
        listOf("ça ne fait rien", "ne t'en fais pas", "pas de problème", "c'est correct"),
        listOf("c'est beau", "c'est correct", "ce n'est pas grave", "pas de problème"),
        listOf("bon rétablissement !", "bon courage !"),
        listOf("toutes mes condoléances", "je suis désolé(e) pour toi"),
        listOf("ça tombe bien", "tomber à pic", "tant mieux"),
        listOf("ça se discute", "ça dépend", "pas forcément"),
        listOf("oh là là !", "tiens / tenez"),
        listOf("ce n'est pas la mer à boire", "ce n'est pas grave", "c'est du gâteau"),
        listOf("tant mieux", "trop bien"),
        listOf("trop bien", "c'est trop bien", "c'est malade"),
        listOf("c'est dommage", "tant pis", "pas de chance !"),
        listOf("tant pis", "c'est la vie"),
        listOf("je n'en reviens pas", "sans blague ?"),
        listOf("ça suffit !", "mais enfin !", "ben voyons !"),
        listOf("ça suffit !", "tais-toi ! / taisez-vous !"),
        // Feelings
        listOf("c'est dommage", "c'est plate", "c'est poche"),
        listOf("ça m'est égal", "ça ne me fait ni chaud ni froid", "je m'en fiche"),
        listOf("comme tu veux / comme vous voulez", "ça m'est égal"),
        listOf("en avoir marre (de)", "en avoir par-dessus la tête", "être tanné (de qqch)", "être tanné", "en avoir ras le bol", "en avoir plein le casque", "avoir son voyage"),
        listOf("broyer du noir", "avoir le cafard", "un coup de blues", "avoir le cœur gros", "en avoir gros sur la patate", "avoir la falle basse"),
        listOf("être aux anges", "fou de joie / folle de joie", "être aux oiseaux", "gai comme un pinson"),
        listOf("avoir la pêche", "avoir le moral"),
        listOf("péter les plombs", "péter une coche", "perdre la tête"),
        listOf("avoir une araignée au plafond", "perdre la tête"),
        listOf("se faire des cheveux blancs", "se faire du souci"),
        listOf("être sur le gros nerf", "avoir les nerfs à fleur de peau", "être sur le qui-vive"),
        listOf("être sur le gros nerf", "avoir le trac"),
        listOf("être en colère (contre qqn)", "être en (beau) fusil"),
        listOf("être de bonne humeur / être de mauvaise humeur", "se lever du pied gauche"),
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
        listOf("être dans le champ", "avoir tort", "se mettre le doigt dans l'œil"),
        listOf("raconter des salades", "parler à travers son chapeau"),
        listOf("peigner la girafe", "se tourner les pouces", "perdre son temps"),
        listOf("perdre son temps", "niaiser avec la puck", "se tâter"),
        listOf("en faire tout un plat", "en faire tout un fromage"),
        listOf("avoir tort", "se mettre le doigt dans l'œil", "être à côté de la plaque"),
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
        listOf("d'habitude", "en général"),
        listOf("tout le temps", "sans arrêt", "nuit et jour"),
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
        listOf("il pleut des cordes", "il mouille"),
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
        listOf("faire attention (à)", "attention à"),
        listOf("tenir à + infinitif / nom", "avoir envie de"),
        listOf("avoir tendance à + infinitif", "avoir l'habitude de + infinitif"),
        listOf("tu devrais + infinitif", "tu ferais mieux de + infinitif", "avoir intérêt à + infinitif", "il vaut mieux + infinitif / que + subjonctif", "mieux vaut", "autant + infinitif"),
        listOf("il faut + infinitif / nom", "il faut que + subjonctif", "avoir à + infinitif", "être obligé de + infinitif", "être tenu de + infinitif"),
        listOf("il faut + infinitif / nom", "il convient de + infinitif", "il importe de + infinitif / que + subjonctif", "il est important de + infinitif", "il est important que + subjonctif", "il y a lieu de + infinitif"),
        listOf("il appartient à… de + infinitif", "il incombe à… de + infinitif", "il ne tient qu'à… de + infinitif", "c'est à toi de + infinitif"),
        listOf("être capable de", "être en mesure de + infinitif", "être à même de + infinitif", "se faire fort de + infinitif", "avoir tout pour + infinitif"),
        listOf("avoir tout pour + infinitif", "avoir de quoi + infinitif"),
        listOf("de là à + infinitif", "(ne…) pas pour autant"),
        listOf("finir par + infinitif", "en être à + infinitif / nom", "en venir à + infinitif", "en être réduit à + infinitif", "être amené à + infinitif"),
        listOf("aller + infinitif", "s'apprêter à + infinitif", "être en passe de + infinitif", "ne pas tarder à + infinitif", "être à deux doigts de + infinitif"),
        listOf("faillir + infinitif", "être à deux doigts de + infinitif", "peu s'en faut que + subjonctif", "il s'en est fallu de peu (que + subjonctif)"),
        listOf("ne pas tarder à + infinitif", "avoir vite fait de + infinitif"),
        listOf("risquer de + infinitif", "il se peut que + subjonctif", "il y a des chances que + subjonctif", "il n'est pas exclu que + subjonctif"),
        listOf("à en croire + nom", "à en juger par"),
        listOf("quitte à + infinitif", "tant qu'à + infinitif"),
        listOf("ce n'est pas la peine de + infinitif", "rien ne sert de + infinitif", "à quoi bon + infinitif", "il n'y a pas de raison de + infinitif / que + subjonctif"),
        listOf("éviter de + infinitif", "se garder de + infinitif", "s'abstenir de", "n'avoir garde de + infinitif"),
        listOf("ne faire que + infinitif", "se contenter de"),
        listOf("ne faire que + infinitif", "continuer à / de + infinitif", "ne (pas) cesser de + infinitif", "passer son temps à + infinitif", "s'obstiner à + infinitif"),
        listOf("essayer de + infinitif", "s'efforcer de + infinitif", "n'avoir de cesse que + (ne) subjonctif", "mettre un point d'honneur à + infinitif"),
        listOf("il n'y a qu'à + infinitif", "n'avoir qu'à + infinitif", "il suffit de + infinitif", "il ne reste plus qu'à + infinitif", "il n'est que de + infinitif"),
        listOf("veiller à + infinitif / veiller à ce que + subjonctif", "faire en sorte que + subjonctif / de + infinitif"),
        listOf("penser à + infinitif", "ne pas manquer de + infinitif"),
        listOf("tenir à + infinitif / nom", "tenir à ce que + subjonctif", "vouloir que + subjonctif"),
        listOf("décider de + infinitif", "avoir l'intention de + infinitif"),
        listOf("être prêt à + infinitif", "vouloir bien + infinitif"),
        listOf("trouver que + indicatif", "il me semble que", "avoir l'impression de + infinitif / que + indicatif"),
        listOf("se voir + infinitif", "se faire + infinitif", "se laisser + infinitif"),
        listOf("se demander si", "c'est à se demander si"),
        listOf("si + adjectif + que + subjonctif", "tout + adjectif + que + indicatif", "pour + adjectif + que + subjonctif", "quelque + adjectif / nom + que + subjonctif", "avoir beau + infinitif"),
        listOf("quelque + adjectif / nom + que + subjonctif", "quel que soit + nom", "quoi que + subjonctif"),
        listOf("tellement… que", "un tel… que / une telle… que"),
        listOf("que ce soit… ou…", "que + subjonctif + ou non"),
        listOf("beaucoup de + nom", "que de + nom", "plus d'un + nom"),
        listOf("avoir honte de", "s'en vouloir de + infinitif"),
        listOf("avoir envie de", "il me tarde de + infinitif / que + subjonctif", "vivement + nom / que + subjonctif"),
        listOf("avoir du mal à + infinitif", "avoir peine à + infinitif"),
        listOf("prendre le temps de + infinitif", "mettre du temps à + infinitif"),
        listOf("servir à + infinitif", "être fait pour", "pour + infinitif"),
        listOf("pourquoi ne pas + infinitif", "et si + imparfait"),
        listOf("avoir raison de + infinitif", "être en droit de + infinitif"),
        listOf("avoir l'air + adjectif / de + infinitif", "faire figure de + nom"),
        listOf("être amené à + infinitif", "être voué à + nom / infinitif"),
        listOf("arrêter de + infinitif", "finir de + infinitif"),
        listOf("il y a", "il reste + nom"),
        listOf("après avoir / être + participe passé", "pour avoir / être + participe passé"),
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
