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

/**
 * One phrase where [WordMarker]'s sentence rules open the wrong card, and the card that is right there.
 *
 * [phrase] is the exact words around the tapped one, which is in square brackets: « de [même] nature ».
 * The phrase must appear in that order with nothing but spaces or apostrophes between its words; case is
 * ignored. [example] is a sentence from the app where it happens, and [why] says which rule goes wrong
 * and why this card is right, for anyone reviewing the list.
 */
class TapException(val phrase: String, val card: String, val example: String, val why: String) {
    internal val tokens: List<String> = WordMarker.tokens(phrase.replace("[", "").replace("]", "")).map { it.text }
    internal val index: Int = WordMarker.tokens(phrase.substringBefore("[")).size
    internal val word: String = tokens[index]
}

/**
 * Exceptions to the rules in [WordMarker]. An entry wins over every rule, but not over an expression that
 * covers the word (« tout à fait » stays one card). Add one only when a general rule would break other
 * sentences. WordMarkerTest checks that each card exists, that the example opens it, and that the rules
 * alone would open something else, so an entry that is no longer needed is noticed and removed.
 */
val TAP_EXCEPTIONS: List<TapException> = listOf(
    TapException(
        "de [même] nature", "lx-meme-adj", "Elle le dépassait infiniment, ne devait pas être de même nature.",
        "With no determiner before it, « même » is read as the adverb « even ». Here it is the adjective: of the same nature.",
    ),
    TapException(
        "attraper [froid]", "lx-froid-noun", "Tu vas attraper froid dehors.",
        "With no determiner, « froid » is read as the adjective « cold ». « Attraper froid » is to catch a cold, the noun.",
    ),
    TapException(
        "la nôtre [règle]", "lx-regler-verb", "Certes, mais la nôtre règle le problème pour vingt ans.",
        "« la nôtre » is a pronoun (ours), so « règle » is its verb (settles), not the noun « rule ».",
    ),
    TapException(
        "cuit [exprès]", "lx-expres-adv", "Un pain de douze livres, cuit exprès pour elle, et qui durait vingt jours.",
        "« exprès » is read as the adjective « express ». After a verb it is the adverb: specially, on purpose.",
    ),
    TapException(
        "et [infini] nombre", "lx-infini-adj", "Ce qu'a le moindre homme du grand et infini nombre de nos villes.",
        "Nothing marks « infini » as coming before its noun, so it is read as the noun « infinity ». « grand et infini » both describe « nombre ».",
    ),
    TapException(
        "crescendo [public]", "lx-public-adj", "Un cri général, un crescendo public, un chorus universel de haine et de proscription.",
        "The decks don't have « crescendo », so nothing shows a noun comes before « public », which is read as the noun « the public ». It is the adjective.",
    ),
    TapException(
        "périodique [politique]", "lx-politique-adj", "Le sujet à traiter est la presse périodique politique de notre pays.",
        "After the adjective « périodique », « politique » is read as the noun « politics ». It is a second adjective: political.",
    ),
    TapException(
        "d'un [bon] naturel", "lx-bon-adj", "Votre compassion, lui répondit l'arbuste, Part d'un bon naturel.",
        "« bon » is read as the noun (a voucher) because « naturel » after it looks like an adjective. Here « naturel » is a noun (nature, disposition) and « bon » its adjective.",
    ),
    TapException(
        "sauvage [ignorant]", "lx-ignorant-adj", "Je serais encore un sauvage ignorant.",
        "« ignorant » is read as a form of « ignorer ». After the noun « sauvage » it is the adjective: ignorant.",
    ),
    TapException(
        "pour le [mieux]", "lx-mieux-noun", "Tout va pour le mieux dans le meilleur des mondes.",
        "« le mieux » before another word is usually « the most » (« la mieux partagée »). « Pour le mieux » is the noun: for the best.",
    ),
    TapException(
        "[brave] l'effort", "lx-braver-verb", "Non content d'arrêter les rayons du soleil, Brave l'effort de la tempête.",
        "At the start of a line of verse, « Brave » is read as the adjective « brave ». Before an object it is the verb « braver »: defies.",
    ),
    TapException(
        "leur [fait] arpenter", "lx-faire-verb", "Il s'éloigne des chiens, les renvoie aux calendes, Et leur fait arpenter les landes.",
        "« leur » is read as a determiner, which makes « fait » the noun « fact ». Here « leur » is a pronoun (them) and « fait arpenter » the verb.",
    ),
    TapException(
        "leur [servant] de", "lx-servir-verb", "Leur beauté, leur grâce et leur charme leur servant de naissance et de famille.",
        "The fourth « leur » is read as a determiner, which makes « servant » the noun (a servant). It is a pronoun, and « servant de » the verb: serving them as.",
    ),
    TapException(
        "la [nouvelle] Norvège", "lx-nouveau-adj", "Je suis la nouvelle Norvège d'où les blonds ciels s'en sont allés.",
        "After an article and before a name, « nouvelle » is read as the noun (a piece of news). Here it is the adjective: the new Norway.",
    ),
    TapException(
        "la Sarre [gelée]", "lx-gele-adj", "Il regrettait le temps perdu à glisser sur la Sarre gelée.",
        "A river's name is not a noun the rules know, so « gelée » stays the noun (frost). After the name it is the adjective: the frozen Saar.",
    ),
    TapException(
        "une [seconde] gorgée", "lx-second-adj", "Je bois une seconde gorgée où je ne trouve rien de plus que dans la première.",
        "After an article, « seconde » is read as the noun (a second of time). Before « gorgée » it is the adjective: a second mouthful.",
    ),
    TapException(
        "héroïque et [morale]", "lx-moral-adj", "Ils applaudissent à la résistance héroïque et morale qu'opposèrent les Américains.",
        "« morale » is read as the noun (ethics). Joined to « héroïque » by « et », it is a second adjective for « résistance ».",
    ),
    TapException(
        "le [présent] contrat", "lx-present-adj", "Le présent contrat prend effet à la date de sa signature.",
        "After « le », « présent » is read as the noun (the present). Before « contrat » it is the adjective: in legal French, this contract.",
    ),
    TapException(
        "[vive] le", "lx-vivre-verb", "Vive le Québec libre !",
        "« vive » is read as the adjective « vif ». Before an article at the head of a cheer it is the subjunctive of « vivre »: long live.",
    ),
    TapException(
        "[lourde] de", "lx-lourd-adj", "Elle revenait chez nous lourde de chocolat en barre, de denrées exotiques et d'étoffes en coupons, mais surtout de programmes de spectacles et d'essence à la violette.",
        "After a pronoun, « lourde » is read as a form of the slang verb « lourder » (to fire). Before « de » it is the adjective: laden with.",
    ),
    TapException(
        "s'était [plu] à", "lx-plaire-verb", "On commence à ne plus s'étonner que nous souhaitions étendre nos désirs au delà des bornes de la sainte ignorance qu'on s'était plu à nous marquer.",
        "« plu » is the participle of both « pleuvoir » and « plaire », and the rules take « pleuvoir ». « Se plaire à » is to take pleasure in.",
    ),
    TapException(
        "[épouse] truitonne", "lx-epouser-verb", "« Épouse Truitonne, ou tu seras un oiseau pendant sept ans.",
        "At the start of a sentence, « Épouse » is read as the noun (wife). Before a name it is the imperative of « épouser »: marry Truitonne.",
    ),
    TapException(
        "lauzun [épouse]", "lx-epouser-verb", "Eh bien ! il faut donc vous la dire : M. de Lauzun épouse dimanche au Louvre, devinez qui ?",
        "A name is not a subject the rules know, so « épouse » is read as the noun (wife). After « M. de Lauzun » it is the verb: is marrying.",
    ),
    TapException(
        "[morts] de faim", "lx-mort-adj", "Ils s'enveloppent dans des haillons, sur leurs grabats, & on les trouve morts de faim, & gelés de froidure.",
        "« morts » is read as the noun (death). In « on les trouve morts de faim » it is the adjective: dead of hunger.",
    ),
    TapException(
        "cru [mort]", "lx-mort-adj", "Le baron est resté loup, tout le monde l'a cru mort, et sa femme a épousé le chevalier.",
        "After a participle, « mort » is read as the noun (death). « On l'a cru mort » is the adjective: thought him dead.",
    ),
    TapException(
        "bolducs [roses]", "lx-rose-adj", "Elle coupait des bolducs roses, déchaînait des comestibles coloniaux, repliait avec soin les papiers noirs goudronnés qui sentaient le calfatage.",
        "The decks don't have « bolducs » (gift string), so nothing shows a noun comes before « roses », which is read as the flowers. It is the colour: pink.",
    ),
    TapException(
        "c'est-tu le [fun]", "tp-c-est-le-fun", "Pis, ton nouveau travail, c'est-tu le fun ?",
        "The Québec question particle « -tu » splits « c'est le fun », so the expression isn't found. « Fun » here is that expression: is it fun?",
    ),
    TapException(
        "suis [tannée]", "etre-tanne", "C'est pas pire. Mais là, je suis tannée du trafic.",
        "« tannée » is read as a form of « tanner » (to tan leather). « Je suis tanné(e) de » is the Québec « être tanné »: fed up with.",
    ),
    TapException(
        "le [fait] plier", "lx-faire-verb", "Le moindre vent le fait plier.",
        "After « le », « fait » is read as the noun (a fact). Here « le » is the object pronoun and « faire plier » is the verb: makes it bend.",
    ),
    TapException(
        "l'[avoir] une", "lx-avoir-verb", "L'avoir une «intello» comme copine de classe, ça dépannait bien quand on n'avait pas compris un truc.",
        "After « l' », « avoir » is read as the noun (a credit note). Here « l' » is the object pronoun: having her as a classmate.",
    ),
    TapException(
        "être [défendue]", "lx-defendre-verb", "Je ne veux pas me défendre, je ne veux pas être défendue ; j'appartiens tout entière à la révolution sociale et je déclare accepter la responsabilité de tous mes actes.",
        "After « être », a participle with an adjective card of its own is read as that adjective, and « défendu » is forbidden. Here it is the passive of « défendre »: to be defended.",
    ),
    TapException(
        "les [vers] du nez", "lx-ver-noun", "J'ai dû lui tirer les vers du nez pour savoir ce qui s'était passé.",
        "« vers » is read as the noun « verse ». In « tirer les vers du nez à quelqu'un » (to worm something out of someone) it is the plural of « ver », worm.",
    ),
    TapException(
        "modique [somme]", "le-la-somme", "une modique somme",
        "Nothing marks « modique » as coming before its noun, so « somme » is read as the verb « sommer ». It is the noun: a modest sum.",
    ),
    TapException(
        "est [retraité]", "tp-retraite-personne", "Mon père est retraité depuis l'an dernier.",
        "After « est », « retraité » is read as the participle of « retraiter » (to reprocess). « Être retraité » is the person: retired.",
    ),
    TapException(
        "[glissant] sur les gouffres", "lx-glisser-verb", "Le navire glissant sur les gouffres amers.",
        "With no object after it, « glissant » is read as the adjective « slippery ». The ship is gliding over the deep: the verb.",
    ),
    TapException(
        "[dépendant] de beaucoup", "lx-dependre-verb", "car cette idée de propriété, dépendant de beaucoup d'idées antérieures qui n'ont pu naître que successivement, ne se forma pas tout d'un coup dans l'esprit humain",
        "« dépendant de » is read as the adjective (dependent on). Here the idea depends on many earlier ones: the verb.",
    ),
)
