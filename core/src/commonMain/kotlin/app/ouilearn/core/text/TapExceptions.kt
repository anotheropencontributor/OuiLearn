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
    internal val tokens: List<String> = tokens(phrase.replace("[", "").replace("]", "")).map { it.text }
    internal val index: Int = tokens(phrase.substringBefore("[")).size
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
        "[torse] nu", "lx-torse-noun", "Il était torse nu.",
        "After « être » the rules look for an adjective and find « tors » (twisted). « Torse nu » is bare-chested, the noun.",
    ),
    TapException(
        "par [méprise]", "lx-meprise-noun", "L'homme est tué par méprise.",
        "With no determiner, « méprise » is read as a form of « mépriser ». « Par méprise » is by mistake, the noun.",
    ),
    TapException(
        "bon [vivant]", "lx-vivant-noun", "un bon vivant",
        "« vivant » is read as the adjective « alive ». A « bon vivant » is someone who enjoys life, the noun.",
    ),
    TapException(
        "bien [rangée]", "lx-range-adj", "mener une vie bien rangée",
        "« rangée » is also a noun, a row. After « bien » it is the adjective: tidy, settled.",
    ),
    TapException(
        "[chut]", "chut", "Chut, le bébé dort.",
        "« Chut » is also a form of « choir », which nobody says. « Chut ! » asks for silence.",
    ),
    TapException(
        "deux [rôties]", "qc-rotie", "Je mange deux rôties avec de la confiture.",
        "With no determiner, « rôties » is read as the participle of « rôtir ». « Deux rôties » is two slices of toast in Québec, the noun.",
    ),
    TapException(
        "une [distributrice]", "qc-distributrice", "Il y a une distributrice de boissons au fond du couloir.",
        "« Distributrice » is read as the feminine of « distributeur ». « Une distributrice » is a vending machine in Québec.",
    ),
    TapException(
        "spectacle était vraiment [écœurant]", "qc-ecoeurant", "Le spectacle était vraiment écœurant !",
        "« Écœurant » is read as sickening, which it is everywhere. Said of a show in Québec, it is praise: awesome.",
    ),
    TapException(
        "autre [douillette]", "qc-douillette", "Prends une autre douillette, il fait froid cette nuit.",
        "After « autre », « douillette » is read as the adjective « douillet » (cosy, soft). « Une autre douillette » is a duvet in Québec, the noun.",
    ),
    TapException(
        "[fondu] au noir", "lx-fondu-noun", "fondu au noir",
        "With no determiner, « fondu » is read as the participle of « fondre ». A « fondu au noir » is a fade to black, the noun.",
    ),
    TapException(
        "[envolée] lyrique", "lx-envolee-noun", "envolée lyrique",
        "With no determiner, « envolée » is read as the participle of « s'envoler ». An « envolée lyrique » is a flight of oratory, the noun.",
    ),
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
        "la [nouvelle] Norvège", "lx-nouveau-adj", "Je suis la nouvelle Norvège d'où les blonds ciels s'en sont allés.",
        "After an article and before a name, « nouvelle » is read as the noun (a piece of news). Here it is the adjective: the new Norway.",
    ),
    TapException(
        "la Sarre [gelée]", "lx-gele-adj", "Il regrettait le temps perdu à glisser sur la Sarre gelée.",
        "A river's name is not a noun the rules know, so « gelée » stays the noun (frost). After the name it is the adjective: the frozen Saar.",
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
        "[lourde] de", "lx-lourd-adj", "Elle revenait chez nous lourde de chocolat en barre, de denrées exotiques et d'étoffes en coupons, mais surtout de programmes de spectacles et d'essence à la violette.",
        "After a pronoun, « lourde » is read as a form of the slang verb « lourder » (to fire). Before « de » it is the adjective: laden with.",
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
        "le [fait] plier", "lx-faire-verb", "Le moindre vent le fait plier.",
        "After « le », « fait » is read as the noun (a fact). Here « le » is the object pronoun and « faire plier » is the verb: makes it bend.",
    ),
    TapException(
        "être [défendue]", "lx-defendre-verb", "Je ne veux pas me défendre, je ne veux pas être défendue ; j'appartiens tout entière à la révolution sociale et je déclare accepter la responsabilité de tous mes actes.",
        "After « être », a participle with an adjective card of its own is read as that adjective, and « défendu » is forbidden. Here it is the passive of « défendre »: to be defended.",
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
    TapException(
        "[arrivée] à la gare", "lx-arriver-verb", "Arrivée à la gare, elle a appelé un taxi.",
        "First in a sentence, « Arrivée » is read as the noun « arrival ». Here it is the participle of « arriver »: once she had arrived.",
    ),
    TapException(
        "la voilà [partie]", "lx-partir-verb", "Hop ! la voilà partie, la tête en avant, à travers les maquis et les buissières.",
        "After « la », « partie » is read as the noun « part ». « La voilà partie » is the participle of « partir »: off she goes.",
    ),
    TapException(
        "ivre [mort]", "lx-mort-adj", "Ses camarades disaient qu'on l'avait trouvé dans la neige, ivre mort.",
        "With no determiner, « mort » is read as the noun « death ». « Ivre mort » is the adjective: dead drunk.",
    ),
    TapException(
        "si [haut] perchée", "lx-haut-adv", "Pauvrette ! de se voir si haut perchée, elle se croyait au moins aussi grande que le monde…",
        "After « si », « haut » is read as the adjective. It says how high she is perched: the adverb.",
    ),
    TapException(
        "bois plus [bas]", "lx-bas-adv", "Mais je bois plus bas que vous.",
        "After « plus », « bas » is read as the adjective. It says where the lamb drinks: the adverb, further down.",
    ),
    TapException(
        "[même] sens", "lx-meme-adj", "Même sens, mais plus littéraire.",
        "First in a sentence, « Même » is read as the adverb « even ». Before a noun it is the adjective: the same meaning.",
    ),
    TapException(
        "même [sens]", "lx-sens-noun", "Même sens, mais plus littéraire.",
        "« sens » is read as a form of « sentir ». After « même » it is the noun: meaning.",
    ),
    TapException(
        "la [voyant] dans", "lx-voir-verb", "La voyant dans sa seizième année, elle voulut la mener à la cour.",
        "After « La », « voyant » is read as the noun « seer ». Here « la » is the object of « voir »: seeing her.",
    ),
    TapException(
        "la [brave] chevrette", "lx-brave-adj", "Ah ! la brave chevrette, comme elle y allait de bon cœur !",
        "After « la », « brave » is read as the noun. It comes before the noun « chevrette »: the adjective.",
    ),
    TapException(
        "comme le [montre]", "lx-montrer-verb", "Comme le montre l'exemple de la Révolution tranquille, une société peut changer vite.",
        "After « le », « montre » is read as the noun « watch ». Here « le » is the object and « montre » the verb: as the example shows.",
    ),
    TapException(
        "tabac de [rose]", "lx-rose-noun", "On fume du tabac de rose ensemble.",
        "After « de », « rose » is read as the adjective « pink ». It is the flower: rose tobacco.",
    ),
    TapException(
        "et [demeure] égale", "lx-demeurer-verb", "La Femme naît libre et demeure égale à l'homme en droits.",
        "After « et », « demeure » is read as the noun « home ». It is the verb « demeurer »: remains.",
    ),
    TapException(
        "[interdit] de stationner", "lx-interdit-adj", "Interdit de stationner.",
        "First in a sentence, « Interdit » is read as the participle of « interdire ». On a sign it is the adjective: forbidden.",
    ),
    TapException(
        "[participe] passé", "lx-participe-noun", "après avoir / être + participe passé",
        "« participe » is read as a form of « participer ». In grammar it is the noun: the participle.",
    ),
    TapException(
        "[participe] présent", "lx-participe-noun", "en + participe présent (gérondif)",
        "« participe » is read as a form of « participer ». In grammar it is the noun: the participle.",
    ),
    TapException(
        "point de [présents]", "lx-present-noun", "Elle lui répliqua qu'elle ne voulait point de présents.",
        "With no determiner, « présents » is read as the adjective « present ». Here it is the noun: gifts.",
    ),
    TapException(
        "beaux [présents]", "lx-present-noun", "Il alla au-devant d'elle et lui fit les plus beaux présents du monde.",
        "« présents » is read as the adjective « present ». After « beaux » it is the noun: gifts.",
    ),
    TapException(
        "[règne] fraternellement", "lx-regner-verb", "Règne fraternellement avec tes égaux de toutes les classes.",
        "First in a sentence, « Règne » is read as the noun « reign ». It is the verb of an order: reign.",
    ),
    TapException(
        "[capote] pas", "capoter", "Capote pas, ça va bien aller.",
        "First in a sentence, « Capote » is read as the noun « greatcoat ». In Québec French « capote pas » is the verb « capoter »: don't freak out.",
    ),
    TapException(
        "suis [comptable]", "lx-comptable-noun", "Je suis comptable, je travaille chez un petit éditeur.",
        "After « être », « comptable » is read as the adjective « accounting ». A job after « être » is the noun: accountant.",
    ),
    TapException(
        "numéro de [suivi]", "lx-suivi-noun", "Vous avez le numéro de suivi ?",
        "« suivi » is read as the participle of « suivre ». In « numéro de suivi » it is the noun: tracking number.",
    ),
    TapException(
        "en [recommandé]", "lx-recommande-adj", "C'est combien pour une lettre en recommandé ?",
        "After « en », « recommandé » is read as the participle of « recommander ». « En recommandé » is registered post, a sense of the adjective card.",
    ),
    TapException(
        "à [vues] étroites", "lx-vue-noun", "Il est temps d'en finir avec ces méthodes absurdes d'enseignement insuffisant, à vues étroites et à connaissances restreintes.",
        "« vues » is read as the participle of « voir ». Before « étroites » it is the noun: narrow views.",
    ),
    TapException(
        "[tâche] d'avoir", "lx-tacher-verb", "Mais tâche d'avoir une belle robe.",
        "« tâche » is read as the noun « task ». « Tâche de » is the verb « tâcher »: try to.",
    ),
    TapException(
        "les [vrais] infortunés", "lx-vrai-adj", "Ce n'est presque jamais les vrais infortunés qui sont véritablement secourus dans Paris.",
        "After « les », « vrais » is read as the noun « truth ». It comes before the noun « infortunés »: the adjective, real.",
    ),
    TapException(
        "ami [éclairé] la console", "lx-eclaire-adj", "La lecture agrandit l'âme, et un ami éclairé la console.",
        "Before « la », « éclairé » is read as a verb with an object. « la » goes with « console » (consoles her), and « éclairé » is the adjective: enlightened.",
    ),
    TapException(
        "éclairé la [console]", "lx-consoler-verb", "La lecture agrandit l'âme, et un ami éclairé la console.",
        "After « la », « console » is read as the noun. Here « la » is the object of the verb « consoler »: consoles her.",
    ),
    TapException(
        "bien [bouchée]", "lx-boucher-verb", "Il revint rapporter la bouteille bien bouchée.",
        "« bouchée » is read as the noun « mouthful ». It is the participle of « boucher »: tightly corked.",
    ),
    TapException(
        "[clique] sur", "lx-cliquer-verb", "Clique sur la petite icône en haut.",
        "First in a sentence, « Clique » is read as the noun « clique ». Before « sur » it is the verb of an order: click.",
    ),
    TapException(
        "pianissimo [murmure]", "lx-murmurer-verb", "D'abord un bruit léger, rasant le sol comme hirondelle avant l'orage, pianissimo murmure et file.",
        "« murmure » is read as the noun. The noise murmurs and runs: the verb « murmurer ».",
    ),
    TapException(
        "[plate] en maudit", "c-est-plate", "Le film était plate en maudit.",
        "« plate » is read as the feminine of « plat » (flat). In Québec French « plate » here means boring, as in « c'est plate ».",
    ),
    TapException(
        "si [plate] que", "c-est-plate", "Ben voyons, c'est pas si plate que ça !",
        "« plate » is read as the feminine of « plat » (flat). In Québec French « c'est plate » means it's boring.",
    ),
    TapException(
        "[fondées] que sur", "lx-fonder-verb", "Les distinctions sociales ne peuvent être fondées que sur l'utilité commune.",
        "After « être », « fondées » is read as the adjective « well-founded ». « Fondées sur » is the passive of « fonder »: based on.",
    ),
    TapException(
        "été [pris] d", "lx-prendre-verb", "Les deux voyageurs ont été pris d'un fou rire.",
        "« pris » is read as the adjective « taken, occupied ». « Être pris d'un fou rire » is the verb « prendre »: seized by a fit of laughter.",
    ),
    TapException(
        "intérêt et [principal]", "lx-principal-noun", "Je vous paierai, lui dit-elle, Avant l'oût, foi d'animal, Intérêt et principal.",
        "« principal » is read as the adjective « main ». Beside « intérêt » it is the noun: the capital of a loan.",
    ),
    TapException(
        "voie [souper]", "lx-souper-verb", "La Belle, lui dit ce monstre, voulez-vous bien que je vous voie souper ?",
        "« souper » is read as the noun « supper ». After « voir » it is the verb: to see someone have supper.",
    ),
    TapException(
        "produit [laitier]", "lx-laitier-adj", "produit laitier",
        "« laitier » is read as the noun « milkman ». After « produit » it is the adjective: dairy.",
    ),
    TapException(
        "[doué] de", "lx-doue-adj", "doué de parole",
        "« doué » is read as the verb « douer ». « Doué de » is the adjective: endowed with.",
    ),
    TapException(
        "[croquant] aux amandes", "lx-croquant-noun", "croquant aux amandes",
        "« croquant » is read as the adjective « crunchy ». Here it is the biscuit, the noun.",
    ),
    TapException(
        "[nouvelle] incroyable", "lx-nouvelle-noun", "Une fois sur le quai, il a appris une nouvelle incroyable.",
        "« incroyable » is also a noun, so « nouvelle » is read as the adjective « new ». Here it is the noun: a piece of news.",
    ),
    TapException(
        "pour la [baiser]", "lx-baiser-verb", "Le bon connétable demanda son épée pour la baiser.",
        "After « la », « baiser » is read as the noun « kiss ». Here « la » is the object and « baiser » the verb: to kiss it.",
    ),
    TapException(
        "peuple [sorte]", "lx-sortir-verb", "Il agite les masses sans que le peuple sorte de ses foyers.",
        "« sorte » is read as the noun « sort, kind ». After « sans que le peuple » it is the subjunctive of « sortir »: leaves.",
    ),
    TapException(
        "ambitieux [pervers]", "lx-pervers-adj", "Les personnages ne sont que des ambitieux pervers.",
        "« ambitieux » is read as an adjective, so « pervers » is read as the noun. Here « ambitieux » is the noun and « pervers » its adjective: wicked.",
    ),
    TapException(
        "[destinée] au trône", "lx-destiner-verb", "Mademoiselle, destinée au trône ; Mademoiselle, le seul parti de France qui fût digne de Monsieur.",
        "« destinée » is read as the noun « fate ». Before « au trône » it is the participle of « destiner »: intended for the throne.",
    ),
    TapException(
        "[ouvert] du lundi", "lx-ouvert-adj", "Ouvert du lundi au samedi, de 8 h à 18 h.",
        "First in a sentence, « Ouvert » is read as the participle of « ouvrir ». On a sign it is the adjective: open.",
    ),
    TapException(
        "[applique] murale", "lx-applique-noun", "applique murale",
        "With no determiner, « applique » is read as a form of « appliquer ». An « applique murale » is a wall light, the noun.",
    ),
    TapException(
        "[envolée] des prix", "lx-envolee-noun", "envolée des prix",
        "With no determiner, « envolée » is read as the participle of « s'envoler ». An « envolée des prix » is a sharp rise, the noun.",
    ),
    TapException(
        "grasse [mat]", "lx-matinee-noun", "Demain, je fais la grasse mat'.",
        "« Mat » is a word of its own, checkmate. After « grasse » it is short for « matinée »: a lie-in.",
    ),
    TapException(
        "fausses [nouvelles]", "lx-nouvelle-noun", "Il répand de fausses nouvelles sur les vaccins.",
        "After « de », « nouvelles » is read as the adjective « nouveau ». « De fausses nouvelles » is false news, the noun.",
    ),
    TapException(
        "[chais] pas", "lx-savoir-verb", "Chais pas, demande à ta sœur.",
        "A « chai » is a wine cellar. « Chais pas » is how « je sais pas » sounds when said fast.",
    ),
    TapException(
        "où est la [toilette]", "lx-toilette-noun", "Où est la toilette, s'il vous plaît ?",
        "« La toilette » is washing and getting ready, a card of its own. In Québec this question asks for the toilet.",
    ),
    TapException(
        "c'est où la [toilette]", "lx-toilette-noun", "C'est où la toilette ?",
        "« La toilette » is washing and getting ready, a card of its own. In Québec this question asks for the toilet.",
    ),
    TapException(
        "à la [toilette]", "lx-toilette-noun", "Je dois aller à la toilette.",
        "« La toilette » is washing and getting ready, a card of its own. In Québec « je vais à la toilette » is to go to the toilet.",
    ),
)
