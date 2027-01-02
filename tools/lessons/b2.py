# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: CC-BY-SA-4.0
#
# Written for OuiLearn and licensed CC BY-SA 4.0, like the decks it goes into (docs/LICENSING.md).

from model import lesson, section, gap, reply, build, translate

LESSONS = [
    lesson(
        "b2-doubt", "Wishes, doubts, and necessity", "Souhaits, doutes et nécessité",
        "Use the subjonctif (subjunctive) after wanting, doubting, and needing.",
        "Employer le subjonctif après la volonté, le doute et la nécessité.",
        "After a verb of wanting, needing, doubting, or feeling, the verb that follows « que » goes in the subjonctif: « je veux "
        "que tu viennes », « il faut que je parte », « je doute qu'il sache ». English says 'I want you to come'; French always "
        "needs « que ». When both halves have the same subject, use the infinitive: « je veux partir ». Irregular forms to know, "
        "with « je »: sois, aie, fasse, puisse, sache, aille, veuille.",
        "vouloir souhaiter douter falloir possible nécessaire",
        [
            ("Je veux que tu sois honnête avec moi.", "I want you to be honest with me."),
            ("Il faut que nous partions avant midi.", "We have to leave before noon."),
            ("Je doute qu'il sache la vérité.", "I doubt he knows the truth."),
            ("Je souhaite que tout se passe bien.", "I hope everything goes well."),
            ("Il est possible qu'elle soit déjà partie.", "She may already have left.",
             "« Soit partie » is the subjonctif passé (past subjunctive), because she would have left before now."),
            ("Il n'est pas nécessaire que tu viennes.", "You don't need to come."),
        ],
        [
            ("Mathieu", "Il faut absolument que je finisse ce rapport ce soir.", "I absolutely have to finish this report tonight.",
             ["Il faut que je finisse absolument ce rapport ce soir."]),
            ("Claire", "Tu veux que je t'aide ?", "Do you want me to help you?"),
            ("Mathieu", "Je ne crois pas que tu puisses faire grand-chose, mais merci.", "I don't think you can do much, but thanks."),
            ("Claire", "Bon, alors je te laisse. Il faut que tu dormes un peu, quand même.", "All right, I'll leave you to it. You do need to get some sleep, though."),
        ],
        [
            gap("Il faut que tu ___ ce formulaire.", "You have to fill in this form.", ["remplisses", "remplis", "rempliras"], "remplisses",
                "« Il faut que » always takes the subjonctif: « que tu remplisses ». « Remplis » is the présent (present tense), and « rempliras » the futur simple (will do).",
                accept=["complètes"]),
            gap("Je veux que vous ___ à l'heure.", "I want you to be on time.", ["soyez", "êtes", "serez"], "soyez",
                "« Vouloir que » takes the subjonctif, and « être » is irregular: « que vous soyez ». « Êtes » and « serez » are in the indicatif.",
                accept=["arriviez"]),
            gap("Je doute qu'elle ___ raison.", "I doubt she's right.", ["ait", "a", "aura"], "ait",
                "« Douter que » takes the subjonctif, and « avoir » becomes « qu'elle ait ». « A » and « aura » are in the indicatif."),
            gap("Je veux ___ tôt demain.", "I want to leave early tomorrow.", ["partir", "que je parte", "que je pars"], "partir",
                "Same subject in both halves: use the infinitive, not « que » + subjonctif.",
                accept=["m'en aller"]),
            gap("Je pense qu'il ___ là ce soir.", "I think he'll be there tonight.", ["sera", "soit", "serait"], "sera",
                "« Penser que » in the affirmative states a belief, so it takes the indicatif. « Soit » is the subjonctif, and « serait » "
                "would mean 'he would be there'.",
                accept=["va être"]),
            reply("Tu crois qu'il viendra ?", "Do you think he'll come?",
                  ["Il est possible qu'il vienne.", "Il est possible qu'il vient.", "Il est possible qu'il viendra."], "Il est possible qu'il vienne.",
                  "He may come.", "« Il est possible que » takes the subjonctif, even for the future: « qu'il vienne ». « Vient » and « viendra » are in the indicatif."),
            build("Il faut que nous partions avant midi.", "We have to leave before noon.", extra=["partons"],
                  why="« Il faut que » takes the subjonctif: « que nous partions », not « partons »."),
            build("Je doute qu'il sache la vérité.", "I doubt he knows the truth.", extra=["sait"],
                  why="« Douter que » takes the subjonctif. « Savoir » is irregular: « qu'il sache », not « qu'il sait »."),
            translate("I want you to be honest with me.", "Je veux que tu sois honnête avec moi.",
                      accept=["Je veux que vous soyez honnête avec moi.", "Je veux que tu sois honnête envers moi.",
                              "Je veux que vous soyez honnête envers moi.", "Je veux que vous soyez honnêtes avec moi.",
                              "Je veux que vous soyez honnêtes envers moi.", "Je veux que tu sois franc avec moi.",
                              "Je veux que tu sois franche avec moi.", "Je veux que vous soyez franc avec moi.",
                              "Je veux que vous soyez franche avec moi.", "Je veux que vous soyez francs avec moi.",
                              "Je veux que vous soyez franches avec moi."],
                      why="'I want you to be' is « je veux que tu sois »: « que », then the subjonctif. An infinitive only works when the subject is "
                          "the same."),
        ],
        more=[
            section("Possibility and certainty", "Possibilité et certitude",
                    "What is only possible takes the subjonctif: « il est possible que », « il se peut que », and usually « il "
                    "semble que ». What is likely or certain takes the indicatif (the usual form): « il est probable que », « il est sûr que », "
                    "and « il me semble que » (I think). So does « espérer que », unlike « souhaiter que ». « Croire que » and "
                    "« penser que » take the indicatif too, but usually the subjonctif when they are negative.",
                    [
                        ("Il se peut qu'il pleuve demain.", "It might rain tomorrow."),
                        ("Il est probable qu'il pleuvra.", "It will probably rain."),
                        ("Il me semble qu'il a changé.", "It seems to me he's changed."),
                        ("Il semble qu'il y ait un problème.", "There seems to be a problem."),
                    ]),
            section("Conjunctions with the subjonctif", "Les conjonctions suivies du subjonctif",
                    "« Pour que » (so that), « avant que » (before), « à condition que » (provided that), « sans que » (without), and « jusqu'à "
                    "ce que » (until) take the subjonctif. « Après que » takes the indicatif in careful French, though many people use the "
                    "subjonctif.",
                    [
                        ("Je t'explique pour que tu comprennes.", "I'm explaining so that you understand."),
                        ("Rentre avant qu'il fasse nuit.", "Come home before it gets dark."),
                        ("Je reste jusqu'à ce que tu reviennes.", "I'll stay until you come back."),
                        ("Il est parti sans que je le voie.", "He left without my seeing him."),
                    ]),
        ],
    ),
    lesson(
        "b2-debate", "Build an argument", "Construire une argumentation",
        "Put your points in order and answer the other side.",
        "Ordonner ses idées et répondre aux objections.",
        "Connectors link the points of an argument. « D'abord » and « ensuite » put points in order, and « de plus » adds one. « En revanche » and "
        "« par contre » (more casual) contrast, and « par conséquent » or « donc » gives the result. « Certes… mais » grants a point before "
        "answering it. Take care with « d'une part… d'autre part »: it sets out two points, which needn't clash ('for one thing, for another'). "
        "When two sides do clash ('on the one hand, on the other'), « d'un côté… de l'autre » is clearer.",
        "argument d'ailleurs essentiel pratique",
        [
            ("D'une part, c'est moins cher ; d'autre part, c'est plus écologique.", "For one thing it's cheaper; for another, it's greener."),
            ("En revanche, le prix reste élevé.", "On the other hand, the price is still high."),
            ("De plus, il faut tenir compte du temps de trajet.", "What's more, we need to take travel time into account."),
            ("Par conséquent, je pense qu'il faut changer de méthode.", "Consequently, I think we need to change our approach."),
            ("Certes, c'est pratique, mais ce n'est pas l'essentiel.", "Admittedly it's practical, but that's not the main thing."),
            ("Bref, les avantages l'emportent sur les inconvénients.", "In short, the advantages outweigh the drawbacks."),
        ],
        [
            ("Animateur", "Faut-il interdire les voitures en centre-ville ?", "Should cars be banned from city centres?"),
            ("Inès", "Oui. D'une part, l'air serait plus propre ; d'autre part, les rues seraient plus sûres.", "Yes. For one thing the air would be cleaner; for another, the streets would be safer."),
            ("Paul", "Certes, mais il faut penser aux commerçants et aux personnes âgées.", "Admittedly, but we have to think of shopkeepers and older people."),
            ("Inès", "C'est vrai. Par conséquent, il faudrait améliorer les transports en commun d'abord.", "True. Consequently, public transport would need improving first.",
             ["C'est vrai. Par conséquent, il faudrait d'abord améliorer les transports en commun.",
              "C'est vrai. Par conséquent, il faudrait améliorer d'abord les transports en commun."]),
        ],
        [
            gap("Ce produit est efficace. ___, il est très cher.", "This product works. On the other hand, it's very expensive.", ["En revanche", "De plus", "Donc"], "En revanche",
                "A contrast calls for « en revanche ». « De plus » adds, and « donc » concludes.",
                accept=["Par contre", "Cependant", "Toutefois", "Néanmoins", "D'un autre côté", "En contrepartie"]),
            gap("D'une part, c'est rapide ; ___ part, c'est simple.", "For one thing it's fast; for another, it's simple.", ["d'autre", "d'une autre", "de l'autre"], "d'autre",
                "The pair is fixed: « d'une part… d'autre part », with no article."),
            gap("Il a menti. ___, je ne lui fais plus confiance.", "He lied. Consequently, I no longer trust him.", ["Par conséquent", "Pourtant", "D'ailleurs"], "Par conséquent",
                "Losing trust is the result of the lie: « par conséquent ». « Pourtant » (yet) contradicts, and « d'ailleurs » (besides) "
                "adds a remark.",
                accept=["En conséquence", "Donc", "Du coup", "De ce fait", "Alors", "Dès lors", "Ainsi"]),
            gap("___, c'est utile, mais c'est trop compliqué.", "Admittedly it's useful, but it's too complicated.", ["Certes", "Bref", "Ainsi"], "Certes",
                "« Certes… mais » grants a point before objecting. « Bref » (in short) sums up, and « ainsi » (thus) gives a result.",
                accept=["Bien sûr", "C'est vrai", "D'accord", "Évidemment", "Effectivement"]),
            reply("Tu es pour ou contre les centres-villes sans voitures ?", "Are you for or against car-free city centres?",
                  ["Plutôt pour. En revanche, il faudrait plus de bus.", "Plutôt pour. Par conséquent, je suis contre.",
                   "Plutôt pour. De plus, je ne suis pas d'accord."], "Plutôt pour. En revanche, il faudrait plus de bus.",
                  "Mostly for. On the other hand, we'd need more buses.", "« En revanche » brings in a reservation. « Par conséquent » would make being against the result of being for, and « de "
                                                                          "plus » adds a point on the same side."),
            build("De plus, il faut tenir compte du temps de trajet.", "What's more, we need to take travel time into account.", extra=["que"],
                  why="With no subject named, « il faut » takes an infinitive: « il faut tenir compte de ». « Il faut que » would "
                      "need a subject and a verb."),
            build("Bref, les avantages l'emportent sur les inconvénients.", "In short, the advantages outweigh the drawbacks.", extra=["avant"],
                  why="« L'emporter sur » means to outweigh something or to win out over it."),
            translate("In short, it's a good idea.", "Bref, c'est une bonne idée.",
                      accept=["En bref, c'est une bonne idée.", "En somme, c'est une bonne idée.", "En résumé, c'est une bonne idée.",
                              "Pour résumer, c'est une bonne idée.", "En un mot, c'est une bonne idée."],
                      why="« Bref » is the everyday way to sum up in one word."),
        ],
        more=[
            section("Giving examples and evidence", "Donner des exemples et des preuves",
                    "« Par exemple », « notamment » (in particular), « prenons l'exemple de » (let's take the example of), and « selon » "
                    "(according to).",
                    [
                        ("Prenons l'exemple de la Suède.", "Let's take the example of Sweden."),
                        ("Plusieurs villes, notamment Lyon, l'ont déjà fait.", "Several cities, Lyon in particular, have already done it."),
                        ("Selon une étude récente, le bruit a baissé de moitié.", "According to a recent study, noise has halved."),
                        ("Les chiffres le montrent clairement.", "The figures show it clearly."),
                    ]),
            section("Concluding", "Conclure",
                    "« En conclusion », « pour conclure », and « en somme » (all in all) wrap up, and « bref » is the casual "
                    "version. To bring in a last point, 'finally' is « enfin ». « Finalement » can do that too, but it more often "
                    "means 'in the end', for instance after a change of mind.",
                    [
                        ("En conclusion, il faut agir vite.", "In conclusion, we must act quickly."),
                        ("En somme, tout le monde y gagne.", "All in all, everyone wins."),
                        ("Pour résumer, le projet est utile, mais trop cher.", "To sum up, the project is useful but too expensive."),
                    ]),
        ],
    ),
    lesson(
        "b2-regrets", "Regrets and reproaches", "Regrets et reproches",
        "Talk about what you should have done or could have done.",
        "Parler de ce qu'on aurait dû ou pu faire.",
        "The conditionnel passé (would have done) is « avoir » or « être » in the conditionnel (would do) and a past participle: « j'aurais aimé », « je serais venu ». For "
        "'should have' and 'could have', the past goes on « devoir » or « pouvoir », and the second verb stays in the infinitive: « j'aurais dû "
        "t'écouter » (I should have listened to you), « tu aurais pu me prévenir » (you could have warned me). With « si », the plus-que-parfait "
        "(had done) goes after « si » and the conditionnel in the other half: « si j'avais su, je serais venu ».",
        "regretter devoir pouvoir savoir prévenir tard",
        [
            ("J'aurais dû t'écouter.", "I should have listened to you."),
            ("Tu aurais pu me prévenir !", "You could have warned me!"),
            ("Si j'avais su, je serais venu plus tôt.", "If I'd known, I'd have come earlier."),
            ("J'aurais aimé être là.", "I'd have liked to be there."),
            ("Il aurait fallu réserver.", "We should have booked."),
            ("Je regrette de ne pas avoir appris le piano.", "I regret not having learned the piano."),
        ],
        [
            ("Laure", "Le concert était complet ?", "Was the concert sold out?"),
            ("Hugo", "Oui. On aurait dû acheter les billets en avance.", "Yes. We should have bought the tickets in advance."),
            ("Laure", "Je te l'avais dit ! Si tu m'avais écoutée…", "I told you! If you'd listened to me…"),
            ("Hugo", "Je sais, je sais. J'aurais pu faire un effort.", "I know, I know. I could have made an effort."),
        ],
        [
            gap("J'___ dû partir plus tôt.", "I should have left earlier.", ["aurais", "avais", "aurai"], "aurais",
                "Regret: conditionnel passé of « devoir », j'aurais dû. « J'avais dû partir » would mean I'd had to leave."),
            gap("Si tu m'avais appelé, je ___ venu.", "If you'd called me, I would have come.", ["serais", "aurais", "étais"], "serais",
                "« Venir » takes « être », so its conditionnel passé is « je serais venu ». « J'étais venu » is the plus-que-parfait, 'had come'."),
            gap("Si j'___ su, je ne serais pas venu.", "If I'd known, I wouldn't have come.", ["avais", "aurais", "ai"], "avais",
                "After « si », use the plus-que-parfait: « si j'avais su ». The conditionnel goes in the other half, never after this « si »."),
            gap("Vous ___ pu nous le dire !", "You could have told us!", ["auriez", "aviez", "aurez"], "auriez",
                "The reproach needs the conditionnel passé: « vous auriez pu ». « Vous aviez pu » would say that you had managed to, and « vous "
                "aurez pu » is the futur antérieur (will have done)."),
            reply("On a raté le train.", "We missed the train.",
                  ["On aurait dû partir plus tôt.", "On devrait avoir parti plus tôt.", "On aura dû partir plus tôt."], "On aurait dû partir plus tôt.",
                  "We should have left earlier.", "The past goes on « devoir », then comes the infinitive: « on aurait dû partir ». « Devrait avoir parti » copies the English "
                                                  "word for word, and « aura dû » isn't a conditionnel."),
            build("Tu aurais pu me prévenir !", "You could have warned me!", extra=["avais"],
                  why="'Could have warned' is « aurais pu prévenir »: the conditionnel passé of « pouvoir », then the infinitive."),
            build("Je regrette de ne pas avoir appris le piano.", "I regret not having learned the piano.", extra=["que"],
                  why="With one subject, « regretter de » takes an infinitive, here in the past: « avoir appris ». « Ne pas » "
                      "usually stays together in front of it."),
            translate("I should have listened to you.", "J'aurais dû t'écouter.", accept=["J'aurais dû vous écouter.",
                                                                                          "Il aurait fallu que je t'écoute.",
                                                                                          "Il aurait fallu que je vous écoute."],
                      why="'Should have listened' is « aurais dû écouter »: the past goes on « devoir », and « écouter » stays in the infinitive."),
        ],
        more=[
            section("The plus-que-parfait", "Le plus-que-parfait",
                    "The plus-que-parfait (j'avais fait, j'étais parti) is the past before the past: something that had already happened.",
                    [
                        ("Quand je suis arrivé, il était déjà parti.", "When I arrived, he had already left."),
                        ("Elle avait oublié ses clés.", "She had forgotten her keys."),
                        ("Je n'avais jamais vu ça.", "I had never seen that."),
                        ("Nous avions tout préparé la veille.", "We had prepared everything the day before."),
                    ]),
            section("Saying sorry for the past", "S'excuser après coup",
                    "« Je n'aurais pas dû » (I shouldn't have) and an infinitive says what you did wrong. « J'aurais dû » says what you failed to do.",
                    [
                        ("Je n'aurais pas dû dire ça.", "I shouldn't have said that."),
                        ("J'aurais dû te le dire plus tôt.", "I should have told you sooner."),
                        ("Je suis désolé, je me suis emporté.", "I'm sorry, I lost my temper."),
                    ]),
        ],
    ),
    lesson(
        "b2-mood-idioms", "Moods and feelings", "Les humeurs et les émotions",
        "Say how you feel, with the right verb and the right idiom.",
        "Dire ce qu'on ressent, avec le bon verbe et la bonne expression.",
        "Where English says how you are, French often says what you have: « j'ai le trac » (I'm nervous before going on), « j'ai le cafard » (I'm "
        "feeling down), « j'ai la gorge serrée » (I've got a lump in my throat). « Être » goes with a place or a limit: « être aux anges » (to be "
        "with the angels, over the moon), « être à bout » (to be at the end of your tether). Some of these are stronger than others: « j'en ai "
        "marre » (I'm fed up) is mild next to « je suis à bout ».",
        "#avoir-le-moral #avoir-le-trac #la-gorge-serree #avoir-le-coeur-gros #etre-aux-anges #etre-a-bout #au-bout-du-rouleau "
        "#en-avoir-par-dessus-la-tete #peter-les-plombs #dormir-sur-ses-deux-oreilles",
        [
            ("J'ai toujours le trac avant un examen.", "I always get the jitters before an exam."),
            ("Elle est aux anges depuis la naissance de sa fille.", "She's been over the moon since her daughter was born."),
            ("J'en ai par-dessus la tête de ces travaux.", "I've had it up to here with this building work."),
            ("Il a pété les plombs en pleine réunion.", "He lost it in the middle of a meeting."),
            ("Elle n'a pas le moral en ce moment.", "She's not in good spirits at the moment."),
            ("J'avais la gorge serrée en lui disant au revoir.", "I had a lump in my throat when I said goodbye to her."),
        ],
        [
            ("Léna", "Ça va ? Tu n'es pas dans ton assiette.", "Are you OK? You're not quite yourself."),
            ("Samir", "Je suis au bout du rouleau. Le bébé ne dort pas, et moi non plus.", "I'm at the end of my tether. The baby isn't sleeping, and neither am I."),
            ("Léna", "Je peux le garder samedi, si tu veux.", "I can look after him on Saturday, if you like."),
            ("Samir", "C'est vrai ? Tu me sauves la vie !", "Really? You're a lifesaver!"),
            ("Léna", "Comme ça, tu dormiras sur tes deux oreilles.", "That way you'll sleep soundly."),
        ],
        [
            gap("Avant de monter sur scène, elle ___ toujours le trac.", "Before she goes on stage, she always gets stage fright.", ["a", "est", "fait"], "a",
                "« Le trac » is something you have: « avoir le trac »."),
            gap("Ils ont gagné, ils ___ aux anges.", "They won, they're over the moon.", ["sont", "ont", "font"], "sont",
                "« Aux anges » is where you are, so the verb is « être »."),
            gap("J'en ai ___ la tête de ces retards !", "I've had it up to here with these delays!", ["par-dessus", "au-dessus", "dessous"], "par-dessus",
                "The idiom is « en avoir par-dessus la tête »: you have had so much of it that it's over your head."),
            gap("Elle travaille sept jours sur sept, elle est au bout du ___.", "She works seven days a week, she's at the end of her tether.", ["rouleau", "ruban", "tapis"], "rouleau",
                "« Un rouleau » is a roll, and « être au bout du rouleau » (casual) is to be exhausted."),
            gap("Tout est réglé, tu peux dormir sur tes deux ___.", "Everything's sorted, you can rest easy.", ["oreilles", "yeux", "épaules"], "oreilles",
                "« Dormir sur ses deux oreilles » (literally 'to sleep on both ears') is to sleep with nothing to worry about."),
            reply("Alors, tu chantes devant mille personnes ce soir ?", "So you're singing in front of a thousand people tonight?",
                  ["Oui, et j'ai le trac !", "Oui, et j'ai le cœur gros !", "Oui, et j'ai le cafard !"], "Oui, et j'ai le trac !",
                  "Yes, and I've got stage fright!", "« Le trac » is the fear you feel before you perform or take an exam. « Avoir le cœur gros » is to be sad, and so is « avoir le cafard »."),
            reply("Le voisin a encore mis sa musique à trois heures du matin.", "The neighbour had his music on again at three in the morning.",
                  ["J'en ai par-dessus la tête !", "Je suis aux anges !", "Je dors sur mes deux oreilles !"], "J'en ai par-dessus la tête !",
                  "I've had it up to here!", "« Encore » shows that it isn't the first time. « Être aux anges » is to be delighted, and "
                  "« dormir sur ses deux oreilles » is to sleep soundly."),
            build("Elle avait le cœur gros en partant.", "She had a heavy heart when she left.", extra=["était"],
                  why="A heavy heart is something you have, so the verb is « avoir », not « être »."),
            build("Il a pété les plombs.", "He lost it.", extra=["pieds"],
                  why="« Les plombs » are fuses, so he blew a fuse. « Les pieds » belong to other idioms, such as « casser les pieds à quelqu'un »."),
            translate("She's over the moon.", "Elle est aux anges.",
                      accept=["Elle est au septième ciel.", "Elle est folle de joie.", "Elle est ravie.", "Elle est aux oiseaux.",
                              "Elle est sur un petit nuage.", "Elle est sur son petit nuage.", "Elle nage dans le bonheur.",
                              "Elle est au comble de la joie.", "Elle est au comble du bonheur.", "Elle est sur un nuage."],
                      why="« Aux anges » is where she is, so the verb is « être ». « Aux oiseaux » is the Québec way to say it."),
        ],
        more=[
            section("From annoyed to furious", "De l'agacement à la colère",
                    "From the mildest to the strongest: « j'en ai marre » (I'm fed up), « j'en ai par-dessus la tête », « je suis à bout », and "
                    "« il a pété les plombs » (he lost it, literally he blew the fuses). All but « être à bout » are casual. In a formal setting, say "
                    "« il s'est emporté » (he lost his temper).",
                    [
                        ("J'en ai marre de cette pluie.", "I'm fed up with this rain."),
                        ("Les infirmières sont à bout.", "The nurses are at breaking point."),
                        ("Le directeur s'est emporté, puis il s'est excusé.", "The manager lost his temper, then he apologised."),
                    ]),
            section("The same moods in Québec", "Les mêmes humeurs au Québec",
                    "Québec French also has idioms of its own, all casual. « Être aux oiseaux » (to be with the birds) is « être aux anges », "
                    "« être en beau fusil » is to be furious, and « avoir son voyage » is to have had enough. « Péter une coche » is to lose it, and "
                    "« péter les plombs » is said there too.",
                    [
                        ("Ma sœur est aux oiseaux : elle a eu le poste.", "My sister's over the moon: she got the job. (Québec)"),
                        ("Le voisin est en beau fusil contre la Ville.", "The neighbour is furious with the city. (Québec)"),
                        ("Là, j'ai mon voyage !", "That's it, I've had enough! (Québec)"),
                    ]),
        ],
    ),
    lesson(
        "b2-reported", "Report what someone said", "Rapporter des paroles",
        "Pass on what someone told you, and change the tenses to fit.",
        "Transmettre ce que quelqu'un a dit en adaptant le temps des verbes.",
        "English can drop 'that' ('he says he's tired'), but French always keeps « que »: « il dit qu'il est fatigué ». After a verb in the past, "
        "such as « il a dit » or « elle expliquait », the tense moves back: présent (does) → imparfait (was doing), passé composé (did) → "
        "plus-que-parfait (had done), futur simple (will do) → conditionnel (would do). A yes or no question is reported with « si », and other questions keep their question word: "
        "« il m'a demandé où j'habitais ». « Qu'est-ce que » becomes « ce que ». If something is still true, people often keep the présent: « il m'a "
        "dit qu'il est végétarien ».",
        "dire demander expliquer répondre annoncer si",
        [
            ("Il dit qu'il est fatigué.", "He says he's tired."),
            ("Elle m'a dit qu'elle était malade.", "She told me she was ill."),
            ("Il a annoncé qu'il démissionnerait.", "He announced he would resign."),
            ("Elle m'a demandé si j'étais libre.", "She asked me if I was free."),
            ("Ils ont expliqué qu'ils avaient perdu leurs clés.", "They explained they had lost their keys."),
            ("Il m'a demandé ce que je voulais.", "He asked me what I wanted."),
        ],
        [
            ("Léo", "Qu'est-ce qu'il t'a dit, le patron ?", "What did the boss say to you?"),
            ("Mia", "Il m'a dit que mon projet était accepté.", "He told me my project had been accepted."),
            ("Léo", "Génial ! Et il a dit quand ça commencerait ?", "Great! And did he say when it would start?"),
            ("Mia", "Il m'a demandé si je pouvais commencer lundi.", "He asked me if I could start on Monday."),
        ],
        [
            gap("Elle a dit qu'elle ___ en retard.", "She said she would be late.", ["serait", "sera", "était"], "serait",
                "'She would be late' is a future seen from the past, so the conditionnel: « serait ». « Sera » is 'she will be', and "
                "« était » is 'she was'.",
                accept=["allait être", "arriverait"]),
            gap("Il m'a demandé ___ j'avais faim.", "He asked me if I was hungry.", ["si", "que", "est-ce que"], "si",
                "A reported yes or no question takes « si ». « Que » reports a statement, and « est-ce que » is only for asking directly."),
            gap("Il m'a demandé ___ je voulais.", "He asked me what I wanted.", ["ce que", "qu'est-ce que", "quoi"], "ce que",
                "« Qu'est-ce que » becomes « ce que » when the question is reported. « Quoi » can't start this clause."),
            gap("Ils ont dit qu'ils ___ déjà mangé.", "They said they had already eaten.", ["avaient", "ont", "auraient"], "avaient",
                "After « ils ont dit », 'had eaten' is the plus-que-parfait: « avaient mangé ». « Auraient mangé » is 'would have eaten'."),
            reply("Qu'est-ce qu'il a dit ?", "What did he say?",
                  ["Il a dit qu'il viendrait demain.", "Il a dit il viendrait demain.", "Il a dit qu'il venir demain."], "Il a dit qu'il viendrait demain.",
                  "He said he'd come tomorrow.", "« Que » can't be left out as 'that' can in English, and it needs a conjugated verb after it. 'He'd come' is « il viendrait »."),
            build("Elle m'a demandé si j'étais libre.", "She asked me if I was free.", extra=["que"],
                  why="'She asked if' is « elle a demandé si ». « Que » would report a statement."),
            build("Il a annoncé qu'il démissionnerait.", "He announced he would resign.", extra=["démissionnera"],
                  why="After « il a annoncé », 'would resign' is the conditionnel: « démissionnerait ». « Démissionnera » is 'will resign'."),
            translate("She told me she was ill.", "Elle m'a dit qu'elle était malade.",
                      accept=["Elle m'a dit être malade.", "Elle m'a dit qu'elle est malade."],
                      why="« Que » is required, and 'was ill' is a state in the past, so the imparfait: « qu'elle était malade ». If she is still ill, « qu'elle est malade » is right too."),
        ],
        more=[
            section("Time words shift too", "Les repères de temps changent aussi",
                    "The imparfait, the plus-que-parfait, and the conditionnel don't move: « j'étais fatigué » → « il a dit qu'il était fatigué ». "
                    "When reporting from another day: « aujourd'hui » → « ce jour-là », « demain » → « le lendemain », « hier » → « la veille », « "
                    "la semaine prochaine » → « la semaine suivante ».",
                    [
                        ("Il a dit qu'il partirait le lendemain.", "He said he would leave the next day."),
                        ("Elle m'a raconté qu'elle l'avait vu la veille.", "She told me she had seen him the day before."),
                        ("Ils ont promis de revenir la semaine suivante.", "They promised to come back the following week."),
                    ]),
            section("Reporting verbs", "Les verbes introducteurs",
                    "Vary « dire » with verbs that say how someone spoke: « affirmer » (to state), « avouer » (to own up), « reconnaître » (to "
                    "acknowledge), and « se plaindre de » (to complain about). An order takes « de » and an infinitive: « il m'a dit de partir » (he "
                    "told me to leave). « Prétendre » is a false friend: it means 'to claim'. 'To pretend' is « faire semblant ».",
                    [
                        ("Il a avoué qu'il avait triché.", "He admitted he had cheated."),
                        ("Elle prétend qu'elle n'était pas au courant.", "She claims she didn't know."),
                        ("Le ministre a reconnu qu'il y avait eu des erreurs.", "The minister acknowledged there had been mistakes."),
                        ("Les voisins se sont plaints du bruit.", "The neighbours complained about the noise."),
                    ]),
        ],
    ),
    lesson(
        "b2-concession", "Concede a point", "Faire une concession",
        "Admit one thing, then say what is true all the same.",
        "Admettre une chose, puis dire ce qui reste vrai malgré tout.",
        "« Bien que » and « quoique » (although) take the subjonctif (subjunctive): « bien qu'il soit tard ». « Même si » (even if, even though) "
        "takes the indicatif (the usual form). « Malgré » (despite) goes before a noun: « malgré la pluie ». « Avoir beau » and an infinitive says "
        "that an effort changes nothing: « j'ai beau essayer, je n'y arrive pas » (however hard I try, I can't do it). It comes first, and no « mais "
        "» follows. In conversation, « quand même » (anyway, even so) usually goes after the verb: « il pleut, mais on sort quand même ».",
        "#pourtant #avoir-beau #bien-que chapitre",
        [
            ("Bien qu'il soit tard, je vais finir ce chapitre.", "Although it's late, I'm going to finish this chapter."),
            ("Même s'il pleut, on y va.", "Even if it rains, we're going."),
            ("Malgré la fatigue, elle a continué.", "Despite her tiredness, she carried on."),
            ("J'ai beau lui expliquer, il ne comprend pas.", "However much I explain it to him, he doesn't understand."),
            ("Il est riche, et pourtant il compte chaque centime.", "He's rich, and yet he counts every penny.",
             ["Il est riche, et il compte pourtant chaque centime."]),
            ("C'était difficile, mais on a réussi quand même.", "It was difficult, but we managed anyway.",
             ["C'était difficile, mais on a quand même réussi."]),
        ],
        [
            ("Sonia", "Tu as vu le film dont tout le monde parle ?", "Have you seen the film everyone's talking about?"),
            ("Yves", "Oui. Bien qu'il soit un peu long, je l'ai trouvé génial.", "Yes. Although it's a bit long, I thought it was brilliant."),
            ("Sonia", "Moi, j'ai beau essayer, je ne supporte pas les films de trois heures.", "However hard I try, I can't stand three-hour films."),
            ("Yves", "Va le voir quand même, tu ne le regretteras pas.", "Go and see it anyway, you won't regret it."),
        ],
        [
            gap("Bien qu'il ___ malade, il est venu.", "Although he's ill, he came.", ["soit", "est", "était"], "soit",
                "« Bien que » always takes the subjonctif, even for a plain fact: « bien qu'il soit ». « Est » and « était » are in the indicatif."),
            gap("Même si tu ___ raison, ne crie pas.", "Even if you're right, don't shout.", ["as", "aies", "auras"], "as",
                "« Même si » takes the indicatif, unlike « bien que ». « Aies » is the subjonctif, and « si » isn't followed by the futur simple "
                "(will do) here."),
            gap("___ la pluie, le match a eu lieu.", "Despite the rain, the match went ahead.", ["Malgré", "Bien que", "Même si"], "Malgré",
                "Before a noun, use « malgré ». « Bien que » and « même si » need a verb after them.",
                accept=["En dépit de"]),
            gap("J'ai ___ chercher, je ne trouve pas mes clés.", "However hard I look, I can't find my keys.", ["beau", "bien", "bon"], "beau",
                "« Avoir beau » and an infinitive means however much you do something. « Bien » and « bon » don't work in this pattern."),
            reply("Il fait froid, on reste à la maison ?", "It's cold, shall we stay at home?",
                  ["Non, sortons quand même !", "Non, sortons malgré.", "Non, bien que sortons."], "Non, sortons quand même !",
                  "No, let's go out anyway!", "« Quand même » works on its own at the end of a sentence. « Malgré » needs a noun, and « bien que » a verb in the subjonctif."),
            build("J'ai beau lui expliquer, il ne comprend pas.", "However much I explain it to him, he doesn't understand.", extra=["bon"],
                  why="« Avoir beau » and an infinitive comes first, and the pronoun « lui » goes before the infinitive."),
            build("Malgré la fatigue, elle a continué.", "Despite her tiredness, she carried on.", extra=["que"],
                  why="« Malgré » is followed directly by a noun, with no « que »."),
            translate("Even if it rains, we're going.", "Même s'il pleut, on y va.", accept=["Même s'il pleut, nous y allons.",
                                                                                             "On y va même s'il pleut.",
                                                                                             "Nous y allons même s'il pleut.",
                                                                                             "Même s'il pleut, on ira.",
                                                                                             "Même s'il pleut, nous irons.",
                                                                                             "Même s'il pleut, on va y aller.",
                                                                                             "Même s'il pleut, nous allons y aller.",
                                                                                             "On ira même s'il pleut.",
                                                                                             "Nous irons même s'il pleut.",
                                                                                             "On va y aller même s'il pleut."],
                      why="« Même si » takes the indicatif, and « si » becomes « s' » before « il »."),
        ],
        more=[
            section("Concession in speech", "La concession à l'oral",
                    "Conversation uses short phrases: « n'empêche » (all the same), « en tout cas » (in any case), « cela dit » (that said), and "
                    "« mais bon » (but still).",
                    [
                        ("N'empêche, il aurait pu prévenir.", "All the same, he could have let us know."),
                        ("Cela dit, je comprends sa réaction.", "That said, I understand his reaction."),
                        ("En tout cas, merci d'être venu.", "In any case, thanks for coming."),
                        ("Il a ses défauts, mais bon, c'est mon frère.", "He has his faults, but still, he's my brother."),
                    ]),
            section("Formal concession", "La concession à l'écrit",
                    "In writing, you'll meet « certes… mais » (admittedly… but), « toutefois » (however), « néanmoins » (nevertheless), and "
                    "« quoi qu'il en soit » (be that as it may).",
                    [
                        ("Le projet est ambitieux ; toutefois, il reste réaliste.", "The project is ambitious; however, it remains realistic."),
                        ("Les résultats sont néanmoins encourageants.", "The results are nevertheless encouraging."),
                        ("Quoi qu'il en soit, la décision est prise.", "Be that as it may, the decision has been made."),
                    ]),
        ],
    ),
    lesson(
        "b2-negotiate", "Negotiate", "Négocier",
        "Make offers, set conditions, and reach a compromise.",
        "Faire des offres, poser des conditions et trouver un compromis.",
        "« Si » and the présent (present tense) make a firm offer: « si vous prenez les deux, je vous fais une remise ». « Si » and the imparfait "
        "(past, as in 'if you took') make a softer one: « si vous preniez les deux, je pourrais baisser le prix ». « À condition que » (provided "
        "that) takes the subjonctif (subjunctive); if the subject stays the same, use « à condition de » and an infinitive. « Je suis prêt à » is "
        "'I'm willing to', « c'est mon dernier prix » is 'that's my final price', and « couper la poire en deux » is to split the difference.",
        "proposer accepter condition prêt compromis",
        [
            ("Je suis prêt à baisser le prix de dix pour cent.", "I'm willing to lower the price by ten per cent."),
            ("D'accord, à condition que la livraison soit gratuite.", "All right, provided delivery is free."),
            ("Qu'est-ce que vous proposez ?", "What do you propose?"),
            ("C'est mon dernier prix.", "That's my final price."),
            ("On pourrait couper la poire en deux.", "We could split the difference."),
            ("Si vous prenez les deux, je vous fais une remise.", "If you take both, I'll give you a discount."),
        ],
        [
            ("Acheteur", "Le vélo est à combien ?", "How much is the bike?"),
            ("Vendeuse", "Trois cents euros.", "Three hundred euros."),
            ("Acheteur", "C'est un peu cher. Je vous en propose deux cent cinquante.", "That's a bit expensive. I'll offer you two hundred and fifty."),
            ("Vendeuse", "Deux cent quatre-vingts, et je vous donne l'antivol.", "Two hundred and eighty, and I'll throw in the lock."),
            ("Acheteur", "Marché conclu !", "Deal!"),
        ],
        [
            gap("J'accepte, à condition que vous ___ avant vendredi.", "I accept, provided you pay before Friday.", ["payiez", "payez", "paierez"], "payiez",
                "« À condition que » takes the subjonctif: « que vous payiez », with an extra i. « Payez » is the présent, and « paierez » the futur "
                "simple (will do).",
                accept=["régliez"]),
            gap("Je suis ___ à faire un effort.", "I'm willing to make an effort.", ["prêt", "près", "content"], "prêt",
                "« Être prêt à » means to be ready or willing to. « Près » (near) sounds similar but goes with « de », and so does « content ».",
                accept=["disposé", "prête", "disposée"]),
            gap("On pourrait couper la ___ en deux.", "We could split the difference.", ["poire", "pomme", "part"], "poire",
                "« Couper la poire en deux » (literally 'to cut the pear in two') is to split the difference."),
            reply("Quatre cents euros, c'est mon dernier prix.", "Four hundred euros is my final price.",
                  ["Bon, marché conclu.", "Bon, marché couvert.", "Bon, je fais le marché."], "Bon, marché conclu.",
                  "All right, it's a deal.", "« Marché conclu » closes a deal. « Un marché couvert » is an indoor market, and "
                                             "« faire le marché » is to go food shopping."),
            build("Qu'est-ce que vous proposez ?", "What do you propose?", extra=["proposer"],
                  why="At the start of a question, 'what' is « qu'est-ce que », and the subject and verb keep their usual order. « Proposer » sounds "
                      "the same as « proposez », but it's the infinitive."),
            build("Si vous prenez les deux, je vous fais une remise.", "If you take both, I'll give you a discount.", extra=["prendrez"],
                  why="After « si », use the présent, never the futur simple, even though the sale is still to come."),
            translate("That's my final price.", "C'est mon dernier prix.", accept=["C'est mon prix final."],
                      why="« Dernier » goes before the noun here: « mon dernier prix » is as far as you'll go."),
        ],
        more=[
            section("Buying time", "Gagner du temps",
                    "When you need to think, say « laissez-moi réfléchir » (let me think) or « je dois en parler à… » (I need to talk to… about "
                    "it). « Je reviens vers vous » (I'll get back to you) is common in business.",
                    [
                        ("Laissez-moi y réfléchir.", "Let me think about it."),
                        ("Je dois en parler à mon associé.", "I need to discuss it with my partner."),
                        ("Je reviens vers vous d'ici demain.", "I'll get back to you by tomorrow."),
                        ("Ce n'est pas tout à fait ce que nous attendions.", "It's not quite what we were expecting."),
                    ]),
            section("Pay rises and conditions at work", "Augmentation et conditions de travail",
                    "At work the steps are the same and the tone more formal: « je souhaiterais » for 'I'd like', « compte tenu de » for "
                    "'given', and « serait-il possible de » for a request.",
                    [
                        ("Je souhaiterais rediscuter de mon salaire.", "I'd like to discuss my salary again."),
                        ("Compte tenu de mes résultats, une augmentation me semble justifiée.", "Given my results, a pay rise seems justified."),
                        ("Serait-il possible de travailler un jour par semaine à distance ?", "Would it be possible to work remotely one day a week?",
                         ["Serait-il possible de travailler à distance un jour par semaine ?"]),
                        ("J'accepte le poste, à condition de pouvoir faire du télétravail.", "I'll take the job, provided I can work from home."),
                    ]),
        ],
    ),
    lesson(
        "b2-work-money-idioms", "Work, study, and money idioms", "Le travail, les études et l'argent",
        "Say that you're busy, broke, or good at something, in words that suit the listener.",
        "Dire qu'on est débordé, fauché ou doué, avec des mots qui conviennent à la personne qui écoute.",
        "What you say depends on who is listening. To a friend, « je suis fauché » (I'm broke) is fine. « On a du mal à joindre les deux bouts » "
        "(we struggle to make ends meet) and « on est dans le rouge » (we're in the red) work with anyone, while « on se serre la ceinture » (we're "
        "tightening our belts) is casual. A bank writes « votre compte est à découvert » (your account is overdrawn). It's the same at work: a "
        "colleague may « se tourner les pouces » (twiddle his thumbs), but a report would say that he « n'a pas assez de travail ».",
        "#joindre-les-deux-bouts #retrousser-ses-manches #se-tourner-les-pouces #se-serrer-la-ceinture #l-argent-par-les-fenetres #fauche-comme-les-bles "
        "#etre-dans-le-rouge #sur-le-bout-des-doigts #en-forgeant #poser-une-colle",
        [
            ("Avec un seul salaire, on a du mal à joindre les deux bouts.", "With only one salary, we struggle to make ends meet."),
            ("Il va falloir retrousser nos manches.", "We're going to have to roll up our sleeves."),
            ("Pendant que je travaille, il se tourne les pouces.", "While I work, he twiddles his thumbs."),
            ("Ce mois-ci, on doit se serrer la ceinture.", "This month, we have to tighten our belts."),
            ("Arrête de jeter l'argent par les fenêtres !", "Stop throwing money down the drain!"),
            ("Elle connaît son métier sur le bout des doigts.", "She knows her job inside out."),
        ],
        [
            ("Aude", "Tu viens déjeuner ?", "Coming for lunch?"),
            ("Karim", "Impossible, je suis débordé. J'ai trois dossiers à rendre ce soir.", "I can't, I'm snowed under. I've got three files to hand in tonight."),
            ("Aude", "Et Paul, il ne peut pas t'aider ?", "Can't Paul help you?"),
            ("Karim", "Paul ? Il se tourne les pouces depuis lundi !", "Paul? He's been twiddling his thumbs since Monday!"),
            ("Aude", "Bon, je retrousse mes manches. Passe-moi un dossier.", "Right, I'll roll up my sleeves. Pass me a file."),
        ],
        [
            gap("Avec ce loyer, ils ont du mal à joindre les deux ___.", "With this rent, they struggle to make ends meet.", ["bouts", "fins", "mois"], "bouts",
                "« Un bout » is an end, as of a piece of string. « Fin » is the end in time: « la fin du mois »."),
            gap("Allez, on retrousse ses ___ et on s'y met !", "Come on, let's roll up our sleeves and get to work!", ["manches", "mains", "poches"], "manches",
                "« Une manche » is a sleeve, « une main » a hand, and « une poche » a pocket. You roll up your sleeves to get to work."),
            gap("On n'a plus d'argent : il faut se serrer la ___.", "We've run out of money: we have to tighten our belts.", ["ceinture", "main", "cravate"], "ceinture",
                "« Se serrer la ceinture » (to tighten your belt) is to spend less. « Se serrer la main » is to shake hands."),
            gap("L'actrice connaît son texte sur le bout des ___.", "The actress knows her lines inside out.", ["doigts", "pieds", "cheveux"], "doigts",
                "You know something « sur le bout des doigts ». A word you can't quite remember is « sur le bout de la langue »."),
            gap("Après une semaine de vacances, il est ___ comme les blés.", "After a week's holiday, he's flat broke.", ["fauché", "coupé", "planté"], "fauché",
                "« Fauché » means mown, as wheat is, and broke in casual French."),
            reply("Bonjour, ici le cabinet Martin. Auriez-vous un moment aujourd'hui ?", "Hello, this is Martin & Co. Would you have a moment today?",
                  ["Je suis très pris aujourd'hui, mais je suis libre demain.", "Je suis fauché aujourd'hui, mais demain, ça va.",
                   "Je me tourne les pouces aujourd'hui, mais demain, ça va."],
                  "Je suis très pris aujourd'hui, mais je suis libre demain.", "I'm very busy today, but I'm free tomorrow.",
                  "« Être pris » is to be busy, and it suits a client. « Fauché » is about money, and « se tourner les pouces » would say that you have nothing to do."),
            reply("On va au restaurant ce soir ?", "Shall we eat out tonight?",
                  ["Désolé, je suis fauché jusqu'à la fin du mois.", "Désolé, je suis doué jusqu'à la fin du mois.", "Désolé, je retrousse mes manches jusqu'à la fin du mois."],
                  "Désolé, je suis fauché jusqu'à la fin du mois.", "Sorry, I'm broke until the end of the month.",
                  "You say no because you have no money. « Doué » means gifted, and you roll up your sleeves to work."),
            build("C'est en forgeant qu'on devient forgeron.", "Practice makes perfect.", extra=["forge"],
                  why="« En forgeant » is by working at the forge, and « c'est… que » stresses it. « Une forge » is the workshop itself."),
            build("Il jette l'argent par les fenêtres.", "He throws money down the drain.", extra=["portes"],
                  why="« Jeter l'argent par les fenêtres » (literally 'to throw money out of the windows') is to waste it. Both nouns keep their "
                  "article: « l'argent », « les fenêtres »."),
            translate("I'm snowed under.", "Je suis débordé.",
                      accept=["Je suis débordée.", "Je suis submergé.", "Je suis submergée.", "Je suis sous l'eau.", "Je suis dans le jus.",
                              "J'ai du pain sur la planche.", "Je croule sous le travail.", "J'ai de la broue dans le toupet.",
                              "Je suis débordé de travail.", "Je suis débordée de travail.", "Je suis surchargé.", "Je suis surchargée.",
                              "Je croule sous le boulot.", "J'ai du travail par-dessus la tête.", "Je suis dans le rush."],
                      why="« Débordé » suits a friend and a client alike, and it agrees: a woman says « je suis débordée ». « Je suis sous l'eau » (France) and « je suis dans le jus » (Québec) are casual."),
        ],
        more=[
            section("Having too much work", "Avoir trop de travail",
                    "« Je suis débordé » is neutral and works everywhere. Casual French is more regional: « je suis sous l'eau » in France, « je "
                    "suis dans le jus » or « j'ai de la broue dans le toupet » (foam in your forelock) in Québec. In a formal email, write « en "
                    "raison d'une forte charge de travail ».",
                    [
                        ("Je suis sous l'eau jusqu'à vendredi.", "I'm swamped until Friday. (France)"),
                        ("On est dans le jus, rappelle-moi demain.", "We're swamped, call me back tomorrow. (Québec)"),
                        ("En raison d'une forte charge de travail, nous vous répondrons lundi.", "Owing to a heavy workload, we will reply to you on Monday."),
                    ]),
            section("Learning", "Apprendre",
                    "« C'est en forgeant qu'on devient forgeron » (by working at the forge, you become a blacksmith) encourages someone who's still learning. « Poser une colle à "
                    "quelqu'un » (casual) is to ask a question they can't answer. For what you know well, use « sur le bout des doigts » or « par cœur » (by heart).",
                    [
                        ("Continue ! C'est en forgeant qu'on devient forgeron.", "Keep going! Practice makes perfect."),
                        ("Là, tu me poses une colle.", "You've got me there."),
                        ("Il connaît toutes les capitales par cœur.", "He knows all the capitals by heart.",
                         ["Il connaît par cœur toutes les capitales."]),
                    ]),
        ],
    ),
    lesson(
        "b2-meetings", "Take part in a meeting", "Participer à une réunion",
        "Open a work meeting, follow it, and have your say.",
        "Ouvrir une réunion de travail, la suivre et y prendre la parole.",
        "Meetings have their own set phrases: « l'ordre du jour » (the agenda), « faire le point sur » (to review where something "
        "stands), « passer au point suivant » (to move on to the next item), and « prendre la parole » (to take the floor). « Un "
        "agenda » is a false friend: it's a diary. To come in politely, start with « si je peux me permettre » (if I may) or « juste "
        "une précision » (just to clarify one thing).",
        "réunion point projet équipe décision",
        [
            ("Commençons par faire le point sur le projet.", "Let's start by reviewing where the project stands."),
            ("Le premier point à l'ordre du jour, c'est le budget.", "The first item on the agenda is the budget."),
            ("Si je peux me permettre, j'aimerais ajouter quelque chose.", "If I may, I'd like to add something."),
            ("Passons au point suivant.", "Let's move on to the next item."),
            ("Qui s'en occupe ?", "Who's taking care of it?"),
            ("On en reparle la semaine prochaine.", "Let's discuss it again next week."),
        ],
        [
            ("Directrice", "Bonjour à tous. Faisons d'abord le point sur le lancement.", "Hello everyone. Let's first review the launch.",
             ["Bonjour à tous. Faisons le point d'abord sur le lancement."]),
            ("Karim", "On a un peu de retard sur le site web.", "We're a bit behind on the website."),
            ("Directrice", "Combien de temps ?", "How long?"),
            ("Karim", "Une semaine environ. Si je peux me permettre, il nous faudrait une personne de plus.", "About a week. If I may, we could do with one more person."),
            ("Directrice", "C'est noté, on en reparle jeudi. Passons au point suivant.", "Noted, we'll discuss it again on Thursday. Let's move on to the next item."),
        ],
        [
            gap("Faisons le ___ sur le projet.", "Let's review where the project stands.", ["point", "sujet", "tour"], "point",
                "« Faire le point sur » is to review where things stand. « Faire le tour » goes with « de », and « faire le sujet » isn't said."),
            gap("Quel est l'ordre du ___ ?", "What's the agenda?", ["jour", "temps", "travail"], "jour",
                "The agenda of a meeting is « l'ordre du jour », literally the order of the day."),
            gap("Je m'en ___ dès demain.", "I'll take care of it first thing tomorrow.", ["occupe", "prends", "fais"], "occupe",
                "« S'occuper de » becomes « s'en occuper ». « Je m'en charge » says the same. « S'en prendre à » is to blame or "
                "attack someone, and « s'en faire » is to worry.",
                accept=["charge", "occuperai", "chargerai"]),
            reply("Quelqu'un a une question ?", "Does anyone have a question?",
                  ["Oui, juste une précision sur les délais.", "Oui, passons tout de suite au point suivant.", "Oui, à l'ordre du jour."], "Oui, juste une précision sur les délais.",
                  "Yes, just a clarification on the deadlines.", "« Juste une précision » brings in a question. « Passons tout de suite au point "
                                                                 "suivant » moves on without one, and « à l'ordre du jour » (on the agenda) doesn't "
                                                                 "answer."),
            build("Si je peux me permettre, j'aimerais ajouter quelque chose.", "If I may, I'd like to add something.", extra=["permis"],
                  why="« Se permettre » is a reflexive verb, and after « je peux » it stays in the infinitive: « me permettre »."),
            build("Passons au point suivant.", "Let's move on to the next item.", extra=["à le"],
                  why="« Passer à » is to move on to, and « à » and the article « le » merge into « au »."),
            translate("Who's taking care of it?", "Qui s'en occupe ?",
                      accept=["Qui s'en charge ?", "Qui est-ce qui s'en occupe ?", "Qui s'occupe de ça ?", "Qui est-ce qui s'en charge ?",
                              "Qui se charge de ça ?", "Qui va s'en occuper ?", "Qui va s'en charger ?", "Qui s'occupe de cela ?"],
                      why="« S'occuper de » is to take care of. « En » stands for « de » and the thing: « qui s'en occupe ? »"),
        ],
        more=[
            section("Video calls", "Les visioconférences",
                    "Useful phrases in a remote meeting are « vous m'entendez ? » (can you hear me?), « ton micro est coupé » (you're on mute), and "
                    "« je partage mon écran » (I'm sharing my screen). In Québec, you'll also hear « tu es en sourdine ».",
                    [
                        ("Vous m'entendez bien ?", "Can you hear me all right?"),
                        ("Ton micro est coupé.", "You're on mute."),
                        ("Je partage mon écran.", "I'm sharing my screen."),
                        ("Ça a coupé, tu peux répéter ?", "It cut out, can you repeat that?"),
                    ]),
            section("Wrapping up", "Conclure une réunion",
                    "End with what was decided and who does what: « pour résumer » (to sum up), « qui fait quoi ? » (who's doing what?), and "
                    "« je vous envoie le compte rendu » (I'll send you the minutes).",
                    [
                        ("Pour résumer, on lance la campagne en mai.", "To sum up, we launch the campaign in May."),
                        ("Je vous envoie le compte rendu cet après-midi.", "I'll send you the minutes this afternoon.",
                         ["Je vous envoie cet après-midi le compte rendu."]),
                        ("Merci à tous pour votre participation.", "Thank you all for taking part."),
                    ]),
        ],
    ),
    lesson(
        "b2-hedge", "Soften what you say", "Nuancer ses propos",
        "Hedge, soften, and avoid sounding blunt.",
        "Nuancer, adoucir et éviter d'être brusque.",
        "To soften an opinion, use the conditionnel (would do), as in « je dirais que », a small word (« un peu », « plutôt », « assez »), or an "
        "opening such as « il me semble que » (I think), « si je ne me trompe pas » (if I'm not mistaken), and « disons que » (let's "
        "say). Saying less than you mean is common too. « Ce n'est pas mal » is real praise ('quite good'), but « ce n'est pas "
        "terrible » means it isn't good, although « terrible » alone can mean 'great' in casual French.",
        "plutôt assez sembler dire tromper",
        [
            ("Je dirais que c'est plutôt une bonne chose.", "I'd say it's rather a good thing."),
            ("Il me semble que ce n'est pas la bonne date.", "I think that might not be the right date."),
            ("Si je ne me trompe pas, la réunion est à dix heures.", "If I'm not mistaken, the meeting is at ten."),
            ("C'est un peu compliqué, en fait.", "It's a bit complicated, actually."),
            ("Ce n'est pas terrible.", "It's not great."),
            ("Ce n'est pas mal du tout.", "It's not bad at all."),
        ],
        [
            ("Nina", "Alors, tu as aimé mon gâteau ?", "So, did you like my cake?"),
            ("Théo", "Il est pas mal… peut-être un tout petit peu trop sucré.", "It's not bad… maybe just a tiny bit too sweet."),
            ("Nina", "Trop sucré ? Sois honnête.", "Too sweet? Be honest."),
            ("Théo", "Disons que la prochaine fois, tu pourrais mettre moins de sucre.", "Let's say next time you could use less sugar."),
        ],
        [
            gap("Je ___ que c'est une erreur.", "I'd say it's a mistake.", ["dirais", "dis", "dirai"], "dirais",
                "The conditionnel « je dirais » softens an opinion: 'I'd say'. « Je dis » states it flatly, and « je dirai » is 'I will say'."),
            gap("Si je ne me ___ pas, il est déjà parti.", "If I'm not mistaken, he's already left.", ["trompe", "trompais", "trompé"], "trompe",
                "The set phrase is in the présent (present tense): « si je ne me trompe pas ». « Trompais » is the imparfait, and « trompé » can't stand alone."),
            gap("Le film n'était pas ___ : je me suis ennuyé.", "The film wasn't great: I was bored.", ["terrible", "terriblement", "horrible"], "terrible",
                "« Pas terrible » is not very good. « Pas horrible » would say it wasn't that bad, and « terriblement » is an adverb.",
                accept=["génial", "super", "fameux", "top", "formidable", "extraordinaire", "fantastique", "exceptionnel", "incroyable"]),
            reply("Dis-moi gentiment : tu trouves mon idée bonne ?", "Tell me gently: do you think my idea is good?",
                  ["Elle n'est pas mal, mais on pourrait l'améliorer.", "Elle est nulle.", "Franchement, c'est n'importe quoi, comme d'habitude."], "Elle n'est pas mal, mais on pourrait l'améliorer.",
                  "It's not bad, but we could improve it.", "« Pas mal, mais » praises first and then suggests. « Nulle » (rubbish) and « n'importe quoi » (nonsense) are blunt."),
            build("Il me semble que ce n'est pas la bonne date.", "I think that might not be the right date.", extra=["semblez"],
                  why="« Il me semble que » (I think) is impersonal: the verb always goes with « il »."),
            build("Ce n'est pas mal du tout.", "It's not bad at all.", extra=["terrible"],
                  why="« Du tout » after « pas mal » makes the praise stronger. « Pas terrible du tout » would mean not good at all.",
                  accept=["Ce n'est pas du tout mal."]),
            translate("It's not great.", "Ce n'est pas terrible.",
                      accept=["C'est pas terrible.", "Ce n'est pas génial.", "C'est pas génial.", "Ce n'est pas super.", "C'est pas super.",
                              "Ce n'est pas fameux.", "C'est pas fameux.", "Ce n'est pas top.", "C'est pas top.",
                              "Ce n'est pas formidable.", "Ce n'est pas extraordinaire.", "Ce n'est pas fantastique."],
                      why="« Pas terrible » is the everyday way to say that something isn't very good."),
        ],
        more=[
            section("Softening requests", "Adoucir une demande",
                    "The conditionnel and the imparfait (past, a description or a habit) make a request gentle: « est-ce que ce serait possible de… ? », « ça t'ennuierait de… ? » "
                    "(would you mind…?), and « je me demandais si… » (I was wondering if…).",
                    [
                        ("Je me demandais si tu pouvais m'aider.", "I was wondering if you could help me."),
                        ("Est-ce que ce serait possible de décaler la réunion ?", "Would it be possible to move the meeting?"),
                        ("Ça t'ennuierait de baisser un peu la musique ?", "Would you mind turning the music down a bit?",
                         ["Ça t'ennuierait de baisser la musique un peu ?"]),
                        ("Je ne voudrais pas vous déranger, mais…", "I don't want to disturb you, but…"),
                    ]),
            section("Approximation", "L'approximation",
                    "« Environ » and « à peu près » mean 'about', and « vers » is 'around' for a time. The ending « -aine » "
                    "usually makes a round number vague: « une vingtaine de » (about twenty), « une centaine de » (about a "
                    "hundred). « Une bonne heure » is a little over an hour.",
                    [
                        ("Il y avait une vingtaine de personnes.", "There were about twenty people."),
                        ("Ça coûte à peu près cent euros.", "It costs roughly a hundred euros.", ["Ça coûte cent euros à peu près."]),
                        ("J'arrive vers huit heures.", "I'll arrive around eight."),
                        ("Ça fait une bonne heure que j'attends.", "I've been waiting a good hour."),
                    ]),
        ],
    ),
    lesson(
        "b2-love-quarrels", "Love, friends, and quarrels", "L'amour, l'amitié et les disputes",
        "Talk about falling in love, falling out, and making up, with the right preposition and pronoun.",
        "Parler de coups de foudre, de disputes et de réconciliations, avec la bonne préposition et le bon pronom.",
        "Each of these verbs comes with a preposition, and the preposition decides the pronoun. After « de » and « avec », the person stays behind the verb: « je suis tombé amoureux "
        "d'elle », « je m'entends bien avec lui ». « En vouloir à » (to be angry with) takes an indirect pronoun in front: « je lui en veux ». The « en » "
        "belongs to the idiom, so it's always there.",
        "#tomber-amoureux #coup-de-foudre #en-vouloir-a #passer-l-eponge #chien-et-chat #dire-du-mal-de #s-en-prendre-a #se-serrer-les-coudes #taper-dans-l-oeil "
        "#loin-des-yeux",
        [
            ("Ils ont eu le coup de foudre.", "They fell in love at first sight."),
            ("Elle est tombée amoureuse de son voisin.", "She fell in love with her neighbour."),
            ("Je ne t'en veux pas.", "I don't hold it against you."),
            ("On s'entend bien avec nos voisins.", "We get on well with our neighbours."),
            ("Mes fils s'entendent comme chien et chat.", "My sons fight like cat and dog."),
            ("Ne t'en prends pas à elle, ce n'est pas sa faute.", "Don't take it out on her, it's not her fault."),
        ],
        [
            ("Zoé", "Tu ne parles plus à Marc ?", "Aren't you talking to Marc any more?"),
            ("Adam", "Non. Il a dit du mal de moi à tout le monde.", "No. He ran me down to everyone."),
            ("Zoé", "Et tu lui en veux toujours ? Ça fait six mois !", "And you're still angry with him? It's been six months!"),
            ("Adam", "Il ne s'est jamais excusé.", "He never apologised."),
            ("Zoé", "Vous vous entendiez si bien. Appelle-le, et passe l'éponge.", "You used to get on so well. Call him, and let bygones be bygones."),
        ],
        [
            gap("Il est tombé amoureux ___ ma cousine.", "He fell in love with my cousin.", ["de", "avec", "à"], "de",
                "You fall in love « de » someone. With « avec », Québec says « tomber en amour »: « il est tombé en amour avec ma cousine »."),
            gap("Tu as oublié mon anniversaire, mais je ne t'___ veux pas.", "You forgot my birthday, but I don't hold it against you.", ["en", "y", "a"], "en",
                "The idiom is « en vouloir à quelqu'un ». Without « en », « vouloir » only means to want."),
            gap("Elle a menti à ses parents, et ils ___ en veulent encore.", "She lied to her parents, and they're still angry with her.", ["lui", "la", "leur"], "lui",
                "The idiom is « en vouloir à quelqu'un », so 'her' is the indirect « lui ». « Leur » would mean them."),
            gap("Je m'entends très bien ___ ma belle-mère.", "I get on very well with my mother-in-law.", ["avec", "à", "de"], "avec",
                "« S'entendre avec quelqu'un » is to get on with them."),
            gap("Ils se sont disputés, puis ils ont passé l'___.", "They argued, then they let bygones be bygones.", ["éponge", "assiette", "orage"], "éponge",
                "« Passer l'éponge » (literally 'to wipe with the sponge') is to forgive and forget."),
            reply("Tu es encore fâchée contre moi ?", "Are you still angry with me?",
                  ["Non, je ne t'en veux plus.", "Non, je ne te veux plus.", "Non, je ne t'entends plus."], "Non, je ne t'en veux plus.",
                  "No, I'm not angry with you any more.", "« En vouloir à quelqu'un » is to be angry with someone. Without « en », « je ne te veux "
                  "plus » means I don't want you any more. « Je ne t'entends plus » is I can't hear you any more."),
            reply("Et toi, tu as rencontré ta femme comment ?", "And how did you meet your wife?",
                  ["Dans un train. Ça a été le coup de foudre !", "Dans un train. Ça a été le coup de barre !", "Dans un train. Ça a été le coup de balai !"],
                  "Dans un train. Ça a été le coup de foudre !", "On a train. It was love at first sight!",
                  "« Le coup de foudre » is literally a bolt of lightning. « Un coup de barre » is sudden tiredness, and « un coup de balai » a quick sweep of the floor."),
            build("Je ne lui en veux pas.", "I don't hold it against him.", extra=["y"],
                  why="The idiom is « en vouloir à quelqu'un »: « lui » for the person, then « en », then the verb. There's no « y » in it."),
            build("Ils s'entendent comme chien et chat.", "They fight like cat and dog.", extra=["avec"],
                  why="« S'entendre » is to get on, so the idiom is ironic: they get on like dog and cat. It has no article and no « avec »."),
            translate("She fell in love with him.", "Elle est tombée amoureuse de lui.",
                      accept=["Elle est tombée en amour avec lui.", "Elle a craqué pour lui.", "Elle s'est éprise de lui."],
                      why="« Tombée » and « amoureuse » agree with « elle », and « de » keeps the person after the verb: « de lui ». With « en amour », which is Québec French, it's « avec lui »."),
        ],
        more=[
            section("Attraction, in France and Québec", "L'attirance, en France et au Québec",
                    "« Taper dans l'œil à quelqu'un » (casual) is to catch their eye. In Québec, « tomber en amour avec » is everyday French, "
                    "though some people avoid it in careful writing. « Mon chum » is my boyfriend and « ma blonde » my girlfriend, whatever the "
                    "colour of her hair, both casual. In France, people say « mon copain » and « ma copine ». « Loin des yeux, loin du cœur » (out "
                    "of sight, out of mind) is said in both France and Québec.",
                    [
                        ("Je crois que ton frère lui a tapé dans l'œil.", "I think your brother has caught her eye."),
                        ("Je suis tombée en amour avec lui à l'université.", "I fell in love with him at university. (Québec)"),
                        ("Sa blonde travaille à Trois-Rivières.", "His girlfriend works in Trois-Rivières. (Québec)"),
                        ("Depuis son départ, il ne m'appelle plus. Loin des yeux, loin du cœur.", "Since he left, he's stopped calling me. Out of sight, out of mind."),
                    ]),
            section("Taking sides and making up", "Se disputer et se réconcilier",
                    "« S'en prendre à » (to attack, to take it out on) looks like « en vouloir à », but its pronoun comes after: « il s'en est pris à moi ». Friends who help "
                    "each other through a hard time « se serrent les coudes ». To make up is « se réconcilier ».",
                    [
                        ("Il était en colère, et il s'en est pris à moi.", "He was angry, and he took it out on me."),
                        ("Dans la famille, on se serre les coudes.", "In our family, we stick together."),
                        ("Elles se sont réconciliées le lendemain.", "They made up the next day."),
                    ]),
        ],
    ),
    lesson(
        "c1-emphasis", "Add emphasis", "Mettre en relief",
        "Stress one part of a sentence, with « c'est… que » or by naming the topic first.",
        "Mettre en relief une partie de la phrase avec les tournures emphatiques.",
        "English can stress a word with the voice alone. French usually changes the sentence instead. « C'est… qui » picks out "
        "the subject, and « c'est… que » anything else: « c'est Marie qui a gagné », « c'est demain que je pars ». « Ce qui… "
        "c'est » and « ce que… c'est » keep the point for the end: « ce qui m'énerve, c'est le bruit ». In conversation, people "
        "also put the topic first or last and repeat it as a pronoun: « le chocolat, j'adore ça ».",
        "important essentiel vraiment surtout",
        [
            ("C'est Marie qui a gagné, pas Paul.", "It was Marie who won, not Paul."),
            ("C'est demain que je pars.", "It's tomorrow I'm leaving."),
            ("Ce qui m'énerve, c'est le bruit.", "What annoys me is the noise."),
            ("Ce que je veux, c'est un peu de calme.", "What I want is a bit of peace."),
            ("Le chocolat, j'adore ça.", "Chocolate? I love it."),
            ("Moi, je pense que tu as raison.", "Personally, I think you're right."),
        ],
        [
            ("Julie", "C'est toi qui as mangé le dernier croissant ?", "Was it you who ate the last croissant?"),
            ("Ben", "Non, c'est Léo. Moi, je n'aime pas les croissants.", "No, it was Léo. I don't like croissants."),
            ("Julie", "Ce qui m'étonne, c'est qu'il n'en reste jamais.", "What surprises me is that there are never any left."),
            ("Ben", "Ce qu'il faudrait, c'est en acheter plus !", "What we need is to buy more!"),
        ],
        [
            gap("C'est elle ___ a raison.", "She's the one who's right.", ["qui", "que", "dont"], "qui",
                "« Elle » is the subject of « a raison », so « c'est… qui ». « Que » picks out anything else, and « dont » stands for « de »."),
            gap("C'est à Lyon ___ je l'ai rencontré.", "It was in Lyon that I met him.", ["que", "qui", "où"], "que",
                "Anything but the subject takes « c'est… que », a place too: « c'est à Lyon que ». « Où » would repeat « à Lyon »."),
            gap("___ me plaît, c'est sa franchise.", "What I like is his frankness.", ["Ce qui", "Ce que", "Qu'est-ce qui"], "Ce qui",
                "« Ce qui » is the subject of « plaît ». « Ce que » would need another subject after it, and « qu'est-ce qui » asks a question."),
            gap("___ je regrette, c'est de ne pas être venu.", "What I regret is not having come.", ["Ce que", "Ce qui", "Que"], "Ce que",
                "« Je » is already the subject, so « ce que » is the object of « regrette ». « Que » alone can't mean 'what' here."),
            reply("C'est Paul qui a cassé le vase ?", "Was it Paul who broke the vase?",
                  ["Non, c'est moi qui l'ai cassé.", "Non, c'est moi qui l'a cassé.", "Non, c'est moi que j'ai cassé."], "Non, c'est moi qui l'ai cassé.",
                  "No, I'm the one who broke it.", "After « c'est moi qui », the verb goes with « moi »: « j'ai », so « qui l'ai ». « L'a » goes with « il », and « que » can't "
                                                   "stand for the subject."),
            build("Ce qui m'énerve, c'est le bruit.", "What annoys me is the noise.", extra=["que"],
                  why="« Ce qui » is the subject of « énerve », and « c'est » brings in the answer."),
            build("Ton frère, je l'ai vu hier.", "Your brother, I saw him yesterday.",
                  extra=["j'ai"],
                  why="Name the topic first, then use a pronoun for it: « je l'ai vu »."),
            translate("What I want is a bit of peace.", "Ce que je veux, c'est un peu de calme.", accept=["Ce que je veux, c'est un peu de tranquillité.", "Ce que je veux, c'est un peu de paix."],
                      why="« Ce que » is the object of « je veux », and « c'est » after the comma brings in the answer."),
        ],
        more=[
            section("Dislocation in speech", "La dislocation à l'oral",
                    "Name the topic, then use a pronoun for it in the sentence: « ton frère, je l'ai vu hier ». It can also come last: « il est "
                    "fou, ce type ». This is natural in conversation and avoided in formal writing.",
                    [
                        ("Ton frère, je l'ai vu hier.", "Your brother? I saw him yesterday."),
                        ("Il est fou, ce type.", "He's mad, that guy."),
                        ("Les vacances, on n'en parle même pas.", "As for holidays, let's not even talk about them."),
                        ("Paris, j'y vais demain.", "Paris? I'm going there tomorrow."),
                    ]),
            section("Intensifiers", "Les intensifs",
                    "« Vraiment » (really), « franchement » (frankly), « carrément » (totally, or actually; casual), « absolument » "
                    "(absolutely), and « tellement » (so) add force.",
                    [
                        ("C'est franchement ridicule.", "It's frankly ridiculous."),
                        ("Il est carrément parti sans payer.", "He actually left without paying.", ["Il est parti carrément sans payer."]),
                        ("Je suis tellement content !", "I'm so happy!"),
                        ("C'est absolument hors de question.", "It's absolutely out of the question."),
                    ]),
        ],
    ),
    lesson(
        "b2-casual", "Speak casually", "Parler de façon décontractée",
        "Understand and use relaxed everyday spoken French.",
        "Comprendre et employer le français parlé de tous les jours.",
        "In relaxed speech, the « ne » of a negative is dropped (« je sais pas »), « tu » becomes « t' » before a vowel or a silent h (« t'as vu ? "
        "»), « il y a » becomes « y a », and « on » replaces « nous ». People add fillers such as « bon », « ben », « quoi », and « genre ». Some "
        "everyday words are casual too: « un truc » (a thing), « bosser » (to work, in France), « un boulot » (a job), « sympa » (nice). Use all "
        "this with friends, and leave it out of a job interview or a letter.",
        "bosser boulot sympa",
        [
            ("Je sais pas.", "I dunno."),
            ("T'as vu le match hier ?", "Did you see the match yesterday?"),
            ("On bosse demain ?", "Are we working tomorrow?"),
            ("C'est quoi, ce truc ?", "What's this thing?"),
            ("Il est sympa, ton pote.", "Your mate's nice."),
            ("T'inquiète, ça va aller.", "Don't worry, it'll be fine."),
        ],
        [
            ("Max", "Ouais, salut ! T'es où ?", "Yeah, hi! Where are you?"),
            ("Jules", "Je suis encore au boulot, je finis un truc.", "I'm still at work, finishing something."),
            ("Max", "Ben, on se retrouve au bar après ?", "Well, shall we meet at the bar afterwards?",
             ["Ben, on se retrouve après au bar ?"]),
            ("Jules", "Ça marche. Vers huit heures, quoi.", "Sounds good. Around eight, then."),
        ],
        [
            gap("Je ___ pas où il est.", "I dunno where he is.", ["sais", "connais", "sait"], "sais",
                "Casual speech drops « ne »: « je sais pas ». « Connaître » is for people and places, never before « où », and « sait » goes "
                "with « il » or « elle »."),
            gap("T'___ vu mon téléphone ?", "Have you seen my phone?", ["as", "es", "a"], "as",
                "« T'as » is short for « tu as ». « T'es » is « tu es », and « a » goes with « il » or « elle »."),
            gap("Je dois aller ___ demain matin.", "I have to go to work tomorrow morning.", ["bosser", "boulot", "travail"], "bosser",
                "After « aller » you need a verb: « bosser », casual for 'to work'. « Boulot » and « travail » are nouns, and would need « au ».",
                accept=["travailler", "au travail", "au boulot", "au taf", "taffer"]),
            reply("Tu viens ce soir ?", "Are you coming tonight?",
                  ["Ouais, carrément !", "Ce serait avec grand plaisir, Monsieur.", "Je vous en prie."], "Ouais, carrément !",
                  "Yeah, definitely!", "A friend says « tu », so a casual answer fits. « Avec grand plaisir, Monsieur » is far too formal here, and « je vous en "
                                       "prie » is 'you're welcome'."),
            build("T'inquiète, ça va aller.", "Don't worry, it'll be fine.", extra=["inquiètes"],
                  why="« T'inquiète » is short for « ne t'inquiète pas ». The tu form of a command in -er has no s."),
            build("Il est sympa, ton pote.", "Your mate's nice.", extra=["ta"],
                  why="« Pote » is a friend, and masculine here, so « ton pote ». It comes last, after « il » has stood for it."),
            translate("What's this thing?", "C'est quoi, ce truc ?", accept=["Qu'est-ce que c'est, ce truc ?",
                                                                             "Qu'est-ce que c'est que ce truc ?", "C'est quoi, ce machin ?",
                                                                             "Qu'est-ce que c'est que ce machin ?",
                                                                             "C'est quoi, cette chose ?",
                                                                             "Qu'est-ce que c'est que cette chose ?",
                                                                             "Qu'est-ce que c'est, cette chose ?",
                                                                             "C'est quoi, ce truc-là ?", "C'est quoi, ce bidule ?"],
                      why="« C'est quoi » is the casual form of « qu'est-ce que c'est », and the thing itself comes last."),
        ],
        more=[
            section("Fillers", "Les petits mots de l'oral",
                    "Common fillers are « bon » (right), « ben » (well), « quoi » at the end (you know), « genre » (like), and « en fait » "
                    "(actually).",
                    [
                        ("Bon, on y va ?", "Right, shall we go?"),
                        ("Ben, je sais pas trop.", "Well, I'm not really sure."),
                        ("C'était nul, quoi.", "It was rubbish, you know."),
                        ("En fait, j'ai changé d'avis.", "Actually, I've changed my mind."),
                    ]),
            section("Questions in speech", "Les questions à l'oral",
                    "In conversation, a question often keeps the order of a statement, and the voice rises: « tu viens ? ». The question word "
                    "can stay at the end: « on mange quand ? », « c'est combien ? ».",
                    [
                        ("Il est où, ton frère ?", "Where's your brother?"),
                        ("Tu fais quoi ce soir ?", "What are you doing tonight?"),
                        ("On mange quand ?", "When are we eating?"),
                        ("Ça coûte combien, ce truc ?", "How much is this thing?"),
                    ]),
        ],
    ),
    lesson(
        "b2-anecdote", "Tell an anecdote", "Raconter une anecdote",
        "Tell a short, lively story.",
        "Raconter une histoire courte et vivante.",
        "To get people's attention, start with « figure-toi que » (believe it or not) or « il m'est arrivé un truc incroyable » (something "
        "incredible happened to me). Describe the situation in the imparfait (past, a description or a habit), then switch to the présent (present "
        "tense) for the key moment: « et là, je vois… ». « Et là » (and then) tells the listener that something is coming. Close with « bref » (anyway) or "
        "« morale de l'histoire » (moral of the story).",
        "arriver histoire incroyable soudain",
        [
            ("Figure-toi que j'ai croisé mon ancien prof hier.", "Believe it or not, I ran into my old teacher yesterday.",
             ["Figure-toi que j'ai croisé hier mon ancien prof."]),
            ("Il m'est arrivé un truc incroyable.", "Something incredible happened to me."),
            ("Et là, qui je vois ? Mon patron !", "And then who do I see? My boss!"),
            ("Je te raconte pas la tête qu'il a faite.", "You should have seen his face."),
            ("Bref, je suis rentré à pied.", "Anyway, I walked home."),
            ("Morale de l'histoire : toujours vérifier l'heure du train.", "Moral of the story: always check the train time.",
             ["Morale de l'histoire : vérifier toujours l'heure du train."]),
        ],
        [
            ("Clara", "Il m'est arrivé un truc dingue ce matin.", "Something crazy happened to me this morning.",
             ["Il m'est arrivé ce matin un truc dingue."]),
            ("Nico", "Raconte !", "Tell me!"),
            ("Clara", "Je prends le métro, et là, un type se met à chanter de l'opéra.", "I get on the metro, and then a guy starts singing opera."),
            ("Nico", "Sérieux ? Et les gens ?", "Seriously? What did people do?"),
            ("Clara", "À la fin, tout le monde applaudissait !", "By the end, everyone was clapping!"),
        ],
        [
            gap("___-toi que j'ai gagné au loto !", "Believe it or not, I won the lottery!", ["Figure", "Raconte", "Pense"], "Figure",
                "« Figure-toi que » opens a surprising story. « Raconter » is to tell, and « penser » isn't used this way.", accept=["Imagine"]),
            gap("Il m'est ___ une histoire bizarre.", "Something weird happened to me.", ["arrivé", "passé", "venu"], "arrivé",
                "« Il m'est arrivé » is 'something happened to me'. The « il » is impersonal, so the participle doesn't agree with "
                "« histoire ». With « se passer », it would be « il s'est passé »."),
            gap("Et ___, la porte s'ouvre toute seule.", "And then the door opens by itself.", ["là", "avant", "quand"], "là",
                "« Et là » introduces the key moment of a story. « Avant » is before, and « quand » would need another verb to finish the sentence.",
                accept=["puis", "alors", "ensuite"]),
            reply("Il m'est arrivé un truc incroyable.", "Something incredible happened to me.",
                  ["Raconte !", "Morale de l'histoire ?", "Je t'en prie."], "Raconte !",
                  "Tell me!", "« Raconte ! » asks for the story. « Morale de l'histoire » comes at the end of one, and « je t'en prie » is 'you're welcome'."),
            build("Il m'est arrivé un truc incroyable.", "Something incredible happened to me.", extra=["passé"],
                  why="« Arriver » takes « être »: « il m'est arrivé ». With « se passer », it would be « il s'est passé »."),
            build("Bref, je suis rentré à pied.", "Anyway, I walked home.", extra=["ai"],
                  why="« Rentrer » takes « être » here: « je suis rentré ». « À pied » is on foot."),
            translate("And you know what? It was his sister.", "Et tu sais quoi ? C'était sa sœur.",
                      accept=["Et vous savez quoi ? C'était sa sœur."],
                      why="« Et tu sais quoi ? » keeps people listening before the last surprise."),
        ],
        more=[
            section("The présent in a story", "Le présent de narration",
                    "Start in the past, then tell the key moment in the présent, as if it were happening now. « Soudain » (suddenly) often marks "
                    "the switch.",
                    [
                        ("J'étais tranquille chez moi, quand soudain on sonne.", "I was relaxing at home when suddenly the doorbell rings."),
                        ("J'ouvre, et devant moi, il y a un cheval.", "I open the door, and in front of me there's a horse."),
                        ("Je ne sais pas quoi faire, alors j'appelle la police.", "I don't know what to do, so I call the police."),
                    ]),
            section("Building suspense", "Faire durer le suspense",
                    "Keep people listening with « attends, c'est pas fini » (wait, there's more), « le pire, c'est que… » (the worst part is "
                    "that…), and « et tu sais quoi ? » (and you know what?).",
                    [
                        ("Attends, c'est pas fini !", "Wait, there's more!"),
                        ("Le pire, c'est qu'il avait raison.", "The worst part is that he was right."),
                        ("Et tu sais quoi ? C'était sa sœur.", "And you know what? It was his sister."),
                        ("Tu devineras jamais la suite.", "You'll never guess what happened next."),
                    ]),
        ],
    ),
    lesson(
        "c1-passe-simple", "Read literary tenses", "Lire les temps littéraires",
        "Recognise the tenses of novels and other written stories.",
        "Reconnaître les temps des romans et des autres récits écrits.",
        "The passé simple is the past tense of novels, history books, and some news features. You won't hear it in conversation, "
        "so you only need to recognise it: read « il parla » as « il a parlé ». Verbs in -er end in -a and -èrent (il parla, ils "
        "parlèrent). Most others end in -it and -irent (il finit) or -ut and -urent (il lut), and « venir » and « tenir » in -int "
        "and -inrent (il vint). The two to learn first are « il fut » (être) and « il eut » (avoir). Most of the forms you'll "
        "meet are in the third person.",
        "roman histoire écrire",
        [
            ("Il ouvrit la porte et sortit sans un mot.", "He opened the door and went out without a word."),
            ("Elle fut la première femme à recevoir ce prix.", "She was the first woman to receive this prize."),
            ("Ils partirent à l'aube.", "They left at dawn."),
            ("Victor Hugo naquit en 1802.", "Victor Hugo was born in 1802."),
            ("Le roi eut trois fils.", "The king had three sons."),
            ("Il fallut attendre la fin de la guerre.", "They had to wait for the end of the war."),
        ],
        [
            ("Récit", "Il était minuit. La ville dormait.", "It was midnight. The town was asleep."),
            ("Récit", "Soudain, quelqu'un frappa à la porte.", "Suddenly someone knocked at the door."),
            ("Récit", "Marie se leva, prit la lampe et descendit.", "Marie got up, took the lamp, and went downstairs."),
            ("Récit", "Elle ouvrit : il n'y avait personne.", "She opened the door: there was nobody there."),
        ],
        [
            gap("Soudain, il ___ un cri.", "Suddenly he heard a scream. (literary)", ["entendit", "entendait", "entendra"], "entendit",
                "A sudden event in a written story takes the passé simple. « Entendait » would describe something going on, and « entendra » is the "
                "futur simple (will do)."),
            gap("Elle ___ la lettre et pleura.", "She read the letter and cried. (literary)", ["lut", "lisa", "lisait"], "lut",
                "The passé simple of « lire » is « lut ». « Lisa » treats it as an -er verb, and « lisait » is the imparfait (was reading)."),
            gap("Ils ___ heureux et eurent beaucoup d'enfants.", "They lived happily and had many children.", ["vécurent", "vivèrent", "vivaient"], "vécurent",
                "The passé simple of « vivre » is irregular: « ils vécurent ». This is how fairy tales end. « Vivèrent » doesn't exist, and "
                "« vivaient » is the imparfait.",
                accept=["furent"]),
            gap("Napoléon ___ en 1769.", "Napoleon was born in 1769. (literary)", ["naquit", "naissa", "naquis"], "naquit",
                "« Naître » is irregular: « il naquit ». « Naquis » goes with « je » or « tu », and « naissa » doesn't exist."),
            reply("« Il vint, il vit, il vainquit. » C'est quel temps ?", "'He came, he saw, he conquered.' Which tense is it?",
                  ["Le passé simple.", "L'imparfait.", "Le plus-que-parfait."], "Le passé simple.",
                  "The passé simple.", "« Vint », « vit », and « vainquit » are the passé simple of « venir », « voir », and « vaincre ». The "
                                       "imparfait is « il venait », and the plus-que-parfait (had done) « il était venu »."),
            build("Ils partirent à l'aube.", "They left at dawn.", extra=["partaient"],
                  why="« Partirent » is the passé simple, 'they left'. « Partaient » is the imparfait, 'they were leaving'."),
            build("Il ouvrit la porte et sortit sans un mot.", "He opened the door and went out without a word.", extra=["ouvert"],
                  why="« Ouvrit » and « sortit » are the passé simple of « ouvrir » and « sortir ». « Ouvert » is a participle and would need « a »."),
            translate("She was the first.", "Elle fut la première.", accept=["Elle a été la première.", "Elle était la première.",
                                                                             "C'était la première.", "Ce fut la première."],
                      why="« Elle fut » is the passé simple of « être ». In conversation, you'd say « elle a été »."),
        ],
        more=[
            section("Forms that look alike", "Les formes trompeuses",
                    "Watch out: « il fit » (he did, from faire) and « il fut » (he was, from être); « il vit » can be 'he lives' (présent of vivre) "
                    "or 'he saw' (passé simple of voir).",
                    [
                        ("Il fit un long voyage.", "He made a long journey."),
                        ("Ce fut une erreur.", "It was a mistake."),
                        ("Il vit à Paris.", "He lives in Paris. (présent of vivre)"),
                        ("Il vit la mer pour la première fois.", "He saw the sea for the first time. (passé simple of voir)",
                         ["Il vit pour la première fois la mer."]),
                    ]),
            section("The subjonctif imparfait", "Le subjonctif imparfait",
                    "Older books also use the subjonctif imparfait (imperfect subjunctive): « qu'il fût », « qu'il eût ». The circumflex tells it from « il fut » and "
                    "« il eut ». Today the ordinary subjonctif does its job, so read « qu'il fût » as « qu'il soit ».",
                    [
                        ("Il fallait qu'il fût présent.", "He had to be present. (literary)"),
                        ("Il fallait qu'il soit présent.", "He had to be present. (modern)"),
                        ("Bien qu'elle eût raison, personne ne l'écouta.", "Although she was right, nobody listened to her. (literary)"),
                    ]),
        ],
    ),
    lesson(
        "b2-animal-idioms", "Animal idioms", "Les expressions avec des animaux",
        "Understand and use the animal idioms French speakers use in everyday conversation.",
        "Comprendre et employer les expressions animalières de la conversation courante.",
        "French animals often don't match English ones: a frog in the throat is « un chat dans la gorge », and pigs flying is « quand les poules "
        "auront des dents ». Learn each idiom as a whole. Comparisons with « comme » (têtu comme une mule, muet comme une carpe) are the easiest "
        "way to start.",
        "#chat-dans-la-gorge #faim-de-loup #froid-de-canard #chair-de-poule #quand-les-poules-auront-des-dents #memoire-d-elephant "
        "#poisson-dans-l-eau #tetu-comme-une-mule #quand-on-parle-du-loup #poule-mouillee",
        [
            ("J'ai un chat dans la gorge.", "I've got a frog in my throat."),
            ("Il fait un froid de canard ce matin.", "It's freezing cold this morning.", ["Il fait ce matin un froid de canard."]),
            ("Après le sport, j'ai une faim de loup.", "After exercise, I'm always starving."),
            ("Cette musique me donne la chair de poule.", "This music gives me goosebumps."),
            ("Elle a une mémoire d'éléphant.", "She has a memory like an elephant."),
            ("Lui, à l'heure ? Quand les poules auront des dents !", "Him, on time? When pigs fly!"),
        ],
        [
            ("Léa", "Brr, il fait un froid de canard. Tu as vu Karim ?", "Brr, it's freezing. Have you seen Karim?"),
            ("Tom", "Non, et il m'a promis d'arriver à l'heure.", "No, and he promised to be on time."),
            ("Léa", "Karim, à l'heure ? Quand les poules auront des dents.", "Karim, on time? When pigs fly."),
            ("Tom", "Tiens, le voilà. Quand on parle du loup…", "Look, here he is. Speak of the devil…"),
            ("Karim", "Désolé ! J'ai une faim de loup, on mange ?", "Sorry! I'm starving, shall we eat?"),
        ],
        [
            gap("Excusez-moi, j'ai un ___ dans la gorge.", "Excuse me, I've got a frog in my throat.", ["chat", "chien", "crapaud"], "chat",
                "In French it's a cat, not a frog or a toad: « avoir un chat dans la gorge » is to be hoarse."),
            gap("Couvre-toi, il fait un froid de ___.", "Wrap up, it's freezing cold.", ["canard", "mouton", "poule"], "canard",
                "« Un froid de canard » is bitter cold. « Un froid de loup » is said too, but sheep and hens aren't used here.",
                accept=["loup", "chien"]),
            gap("J'ai une faim de ___ !", "I'm starving!", ["loup", "souris", "cochon"], "loup",
                "« Avoir une faim de loup » is to be ravenous. Only the wolf is used here."),
            gap("Inutile d'insister, il est têtu comme une ___.", "No point insisting, he's stubborn as a mule.", ["mule", "vache", "chèvre"], "mule",
                "« Têtu comme une mule » matches the English. « Une bourrique », a donkey, is said too.", accept=["bourrique"]),
            gap("Sur scène, elle est comme un ___ dans l'eau.", "On stage, she's in her element.", ["poisson", "canard", "chat"], "poisson",
                "« Comme un poisson dans l'eau » means completely at ease."),
            reply("Tiens, voilà Marie !", "Look, here's Marie!",
                  ["Quand on parle du loup…", "Quand les poules auront des dents.", "Il n'y a pas un chat."], "Quand on parle du loup…",
                  "Speak of the devil…", "You say it when the person you were talking about turns up. « Il n'y a pas un chat » means the place is empty."),
            reply("Tu crois qu'il va ranger sa chambre ?", "Do you think he'll tidy his room?",
                  ["Quand les poules auront des dents !", "Comme un poisson dans l'eau !", "Oui, il a une mémoire d'éléphant !"],
                  "Quand les poules auront des dents !", "When pigs fly!", "« Quand les poules auront des dents » means 'never'. The other two say that someone is at ease and has a good memory."),
            build("Cette chanson me donne la chair de poule.", "This song gives me goosebumps.", extra=["peau"],
                  why="« La chair de poule » (literally 'hen's flesh') is goosebumps. « Peau » isn't used in this idiom."),
            build("Il n'y a pas un chat dans la rue.", "There isn't a soul in the street.", extra=["chien"],
                  why="« Pas un chat » means 'not a soul'. A dog isn't used here."),
            translate("She has a memory like an elephant.", "Elle a une mémoire d'éléphant.",
                      why="« Une mémoire d'éléphant » needs only « de » between the two nouns, with no word for 'like'."),
        ],
        more=[
            section("Comparisons with comme", "Les comparaisons avec « comme »",
                    "Many animal idioms describe someone with « comme »: « bavard comme une pie » (a chatterbox), « myope comme "
                    "une taupe » (blind as a bat), « fier comme un paon » (proud as a peacock), « malin comme un singe » (very "
                    "crafty). The adjective agrees: « elle est bavarde comme une pie ».",
                    [
                        ("Ma voisine est bavarde comme une pie.", "My neighbour is a real chatterbox."),
                        ("Sans lunettes, je suis myope comme une taupe.", "Without glasses, I'm blind as a bat."),
                        ("Pendant le repas, il est resté muet comme une carpe.", "He didn't say a word during the meal."),
                    ]),
            section("Proverbs", "Les proverbes",
                    "A few animal proverbs come up all the time, often only half said because everyone knows the end.",
                    [
                        ("Quand le chat n'est pas là, les souris dansent.", "When the cat's away, the mice will play."),
                        ("Chat échaudé craint l'eau froide.", "Once bitten, twice shy."),
                        ("Il ne faut pas vendre la peau de l'ours avant de l'avoir tué.", "Don't count your chickens before they hatch."),
                    ]),
        ],
    ),
    lesson(
        "b2-character-idioms", "Looks and character", "Le physique et le caractère",
        "Describe what someone is like, and know which idioms are compliments.",
        "Décrire quelqu'un, et savoir quelles expressions sont des compliments.",
        "Where English uses an adjective, French often uses « avoir » and a part of the body. « Avoir le cœur sur la main » (to be generous) and "
        "« avoir les pieds sur terre » (to be down-to-earth) are compliments. « Avoir la tête dans les nuages » (to have your head in the clouds) is "
        "a mild reproach, and « avoir la langue bien pendue » (to talk a lot, and easily) can be either. In these, only the verb changes: « j'ai », "
        "« elle a ». To ask what someone is like, say « il est comment ? ». « Comment va-t-il ? » asks about his health.",
        "#avoir-le-coeur-sur-la-main #les-pieds-sur-terre #la-tete-sur-les-epaules #la-langue-bien-pendue #avoir-un-coeur-de-pierre #une-bonne-pate "
        "#tete-dans-les-nuages #haut-comme-trois-pommes #sur-son-trente-et-un #l-habit-ne-fait-pas-le-moine",
        [
            ("Ma grand-mère a le cœur sur la main.", "My grandmother is very generous."),
            ("Mon frère a toujours la tête dans les nuages.", "My brother always has his head in the clouds."),
            ("Elle a les pieds sur terre.", "She's down-to-earth."),
            ("Leur fils a la langue bien pendue.", "Their son is quite a talker."),
            ("Notre voisin, c'est une bonne pâte.", "Our neighbour is a good sort."),
            ("Au mariage, tout le monde était sur son trente-et-un.", "Everyone was dressed to the nines at the wedding."),
        ],
        [
            ("Julie", "Il est comment, ton nouveau coloc ?", "What's your new flatmate like?"),
            ("Théo", "Adorable. Il a le cœur sur la main.", "Lovely. He's really generous."),
            ("Julie", "Et pour le ménage ?", "And what about the housework?"),
            ("Théo", "Ah, là, il a plutôt la tête dans les nuages.", "Ah, there he's more the type with his head in the clouds."),
            ("Julie", "Personne n'est parfait !", "Nobody's perfect!"),
        ],
        [
            gap("Tu peux lui faire confiance, elle a la tête sur les ___.", "You can trust her, she's level-headed.", ["épaules", "nuages", "mains"], "épaules",
                "« Avoir la tête sur les épaules » is to be sensible. With clouds, it's « dans les nuages », and it means the opposite."),
            gap("Il donnerait tout ce qu'il a : il a le cœur sur la ___.", "He'd give away everything he has: he's very generous.", ["main", "manche", "table"], "main",
                "« Avoir le cœur sur la main » is to be generous. 'To wear your heart on your sleeve' is different: it means showing your feelings."),
            gap("Quand je l'ai connue, elle était haute comme trois ___.", "When I first knew her, she was knee-high to a grasshopper.", ["pommes", "poires", "pains"], "pommes",
                "« Haut comme trois pommes » is said of a small child, and « haut » agrees: « haute »."),
            gap("Elle est ___, ta nouvelle prof ?", "What's your new teacher like?", ["comment", "quoi", "quelle"], "comment",
                "« Elle est comment ? » asks for a description. « Quoi » asks about a thing, and « quelle » needs a noun."),
            gap("Il a l'air sévère, mais l'habit ne fait pas le ___.", "He looks strict, but you can't judge a book by its cover.", ["moine", "roi", "juge"], "moine",
                "Literally, the habit doesn't make the monk."),
            reply("Il est comment, ton patron ?", "What's your boss like?",
                  ["C'est une bonne pâte.", "Il va bien, merci.", "C'est du gâteau."], "C'est une bonne pâte.",
                  "He's a good sort.", "« Il va bien » is about his health. « Une bonne pâte » is an easy-going person, while « c'est du gâteau » is said of something easy."),
            reply("Votre fille n'arrête pas de parler !", "Your daughter never stops talking!",
                  ["Oui, elle a la langue bien pendue.", "Oui, elle a un cœur de pierre.", "Oui, elle est sur son trente-et-un."], "Oui, elle a la langue bien pendue.",
                  "Yes, she's quite a talker.", "« Avoir la langue bien pendue » is to talk a lot, and easily. Someone with « un cœur de pierre » "
                                                "has no pity, and « sur son trente-et-un » is about clothes."),
            build("Mon oncle a les pieds sur terre.", "My uncle is down-to-earth.", extra=["la"],
                  why="In this idiom, « terre » has no article. « Sur la terre » would only mean on the ground."),
            build("Il a un cœur de pierre.", "He has a heart of stone.", extra=["est"],
                  why="The verb is « avoir », as in English: he has a heart of stone. « Est » would mean 'he is'."),
            translate("I've always got my head in the clouds.", "J'ai toujours la tête dans les nuages.",
                      accept=["Je suis toujours dans les nuages.", "J'ai toujours la tête dans la lune.", "Je suis toujours dans la lune."],
                      why="The head is something you have, so « avoir », and « la tête », not « ma tête »."),
        ],
        more=[
            section("Softening a criticism", "Adoucir une critique",
                    "French often points out a fault by denying the opposite: « elle n'est pas très bavarde » for someone who hardly speaks. « Un "
                    "peu » softens too: « il est un peu ours » (a bear) is a bit unsociable. « Un ours mal léché » (a badly licked bear) is "
                    "harsher: it's a real grouch.",
                    [
                        ("Elle n'est pas très bavarde.", "She doesn't say much."),
                        ("Il est un peu ours, mais il gagne à être connu.", "He's a bit unsociable, but he grows on you."),
                        ("C'est un ours mal léché, mais c'est un excellent médecin.", "He's a real grouch, but he's an excellent doctor."),
                    ]),
            section("Looks", "L'apparence",
                    "« Être sur son trente-et-un » and « être tiré à quatre épingles » are both about clothes. The first is for a special occasion, while the second can be "
                    "someone's everyday style. The possessive changes: « je suis sur mon trente-et-un ». For a family likeness, say « c'est tout le portrait de sa mère ».",
                    [
                        ("Même le dimanche, il est tiré à quatre épingles.", "Even on Sundays, he's immaculately dressed."),
                        ("Haute comme trois pommes, elle nageait déjà.", "She was knee-high to a grasshopper, and she could already swim."),
                        ("Cette petite, c'est tout le portrait de sa mère.", "That little girl is the spitting image of her mother."),
                    ]),
        ],
    ),
    lesson(
        "b2-sound-native", "Sound like a native", "Parler comme un natif",
        "Use the set phrases people say in everyday conversation.",
        "Employer les expressions toutes faites de la conversation courante.",
        "In conversation, French speakers use a lot of set phrases: « je suis crevé » (I'm worn out), « ça me dit quelque chose » (that rings a "
        "bell), « ce n'est pas ma tasse de thé » (not my cup of tea). Most are casual: fine with friends and colleagues, not in a formal letter.",
        "#ca-me-dit-quelque-chose #ca-te-dit #tasse-de-the #avoir-la-peche #tomber-a-pic #se-creuser-la-tete #faire-la-tete "
        "#d-une-pierre-deux-coups #passer-l-eponge #parler-de-la-pluie-et-du-beau-temps",
        [
            ("On va au ciné ce soir, ça te dit ?", "We're going to the cinema tonight, are you up for it?"),
            ("Son nom me dit quelque chose.", "Her name rings a bell."),
            ("Le golf, ce n'est pas ma tasse de thé.", "Golf isn't my cup of tea."),
            ("Ton appel tombe à pic !", "Your call comes at just the right moment!"),
            ("Ce matin, j'ai la pêche.", "This morning I feel great."),
            ("Je me creuse la tête pour trouver une idée.", "I'm racking my brains for an idea."),
        ],
        [
            ("Nadia", "Salut ! Ton message tombe à pic, je m'ennuyais.", "Hi! Your message came at just the right moment, I was bored."),
            ("Paul", "On fait un tour au marché, ça te dit ?", "Shall we go round the market, are you up for it?"),
            ("Nadia", "Bonne idée. Et je passe à la poste, comme ça je fais d'une pierre deux coups.", "Good idea. And I'll stop at the post office, that way I'll kill two birds with one stone."),
            ("Paul", "Au fait, tu fais encore la tête à Julien ?", "By the way, are you still sulking with Julien?"),
            ("Nadia", "Non, c'est fini, on a passé l'éponge.", "No, it's over, we've let bygones be bygones."),
        ],
        [
            gap("On va boire un verre, ça te ___ ?", "We're going for a drink, are you up for it?", ["dit", "plaît", "fait"], "dit",
                "« Ça te dit ? » asks if you feel like it. « Ça te plaît ? » asks if you like something you've already seen or tried.",
                accept=["tente", "dirait", "branche"]),
            gap("Ce visage me dit quelque ___.", "That face rings a bell.", ["chose", "fois", "part"], "chose",
                "« Ça me dit quelque chose » means it seems familiar. « Quelque part » is somewhere."),
            gap("Le rap, ce n'est pas ma tasse de ___.", "Rap isn't my cup of tea.", ["thé", "café", "lait"], "thé",
                "The idiom is the same as in English."),
            gap("Tu arrives à ___, j'avais besoin d'aide.", "You've come at just the right moment, I needed help.", ["pic", "coup", "moment"], "pic",
                "« Tomber à pic » or « arriver à pic » is to come at the perfect moment.",
                accept=["point", "point nommé"]),
            gap("En allant à la banque, j'ai fait d'une pierre deux ___.", "Going to the bank, I killed two birds with one stone.", ["coups", "oiseaux", "fois"], "coups",
                "« Faire d'une pierre deux coups » is to get two things done at once, literally 'to make two hits with one stone'."),
            reply("Pourquoi tu fais la tête ?", "Why are you sulking?",
                  ["Je ne fais pas la tête, je suis juste fatigué.", "Parce que j'ai la pêche depuis ce matin.",
                   "Parce que tu tombes à pic avec ton café."],
                  "Je ne fais pas la tête, je suis juste fatigué.", "I'm not sulking, I'm just tired.", "« Faire la tête » is to sulk. « Avoir la pêche » is to feel great, and « tomber à pic » is to come at the right moment: "
                                                                                                        "neither is a reason to sulk."),
            reply("Tu veux venir au match de foot ?", "Do you want to come to the football match?",
                  ["Merci, mais ce n'est pas trop ma tasse de thé.", "Merci, mais on a passé l'éponge.",
                   "Merci, mais je me creuse la tête depuis ce matin."],
                  "Merci, mais ce n'est pas trop ma tasse de thé.", "Thanks, but it's not really my cup of tea.", "« Ce n'est pas trop ma tasse de thé » turns something down politely. « Passer l'éponge » is to forgive and forget, and « se "
                                                                                                                  "creuser la tête » is to rack your brains."),
            build("On a parlé de la pluie et du beau temps.", "We made small talk.", extra=["soleil"],
                  why="Small talk is « parler de la pluie et du beau temps », rain and fine weather."),
            build("Allez, on passe l'éponge.", "Come on, let's let bygones be bygones.", extra=["serviette"],
                  why="« Passer l'éponge » (literally 'to wipe with the sponge') is to forgive and forget."),
            translate("I'm in great form this morning.", "Ce matin, j'ai la pêche.",
                      accept=["J'ai la pêche ce matin.", "Ce matin, j'ai la forme.", "J'ai la forme ce matin.", "Ce matin, je suis en pleine forme.",
                              "Je suis en pleine forme ce matin.", "Ce matin, je suis en grande forme.", "Je suis en grande forme ce matin.",
                              "Ce matin, j'ai la patate.", "J'ai la patate ce matin."],
                      why="« Avoir la pêche » (casual) is to feel great."),
        ],
        more=[
            section("Food and colour idioms", "Les expressions gourmandes et colorées",
                    "Many everyday idioms use food or colours: « raconter des salades » (to tell fibs), « en faire tout un fromage » (to make a "
                    "fuss), « couper la poire en deux » (to meet halfway), « voir la vie en rose » (to see the bright side), « broyer du noir » "
                    "(to feel down), and « passer une nuit blanche » (not to sleep at all).",
                    [
                        ("C'est juste une tache, n'en fais pas tout un fromage.", "It's just a stain, don't make a fuss about it."),
                        ("Tu veux 100 euros, moi 60 : coupons la poire en deux.", "You want 100 euros, I want 60: let's meet halfway."),
                        ("J'ai passé une nuit blanche à réviser.", "I stayed up all night studying."),
                        ("Arrête de broyer du noir, sortons un peu.", "Stop moping, let's go out."),
                    ]),
            section("Linking phrases", "Les petits mots qui lient la phrase",
                    "Short phrases link one idea to the next: « en effet » (indeed), « peu à peu » (little by little), « à la fois » (both, at "
                    "once), « au fond » (deep down), and « du coup » (so, as a result; casual). Use them sparingly.",
                    [
                        ("Il est à la fois drôle et intelligent.", "He's both funny and clever."),
                        ("Au fond, elle a raison.", "Deep down, she's right."),
                        ("Peu à peu, j'ai compris ses blagues.", "Little by little, I understood his jokes."),
                        ("Il pleuvait, du coup on est restés à la maison.", "It was raining, so we stayed home."),
                    ]),
        ],
    ),
    lesson(
        "b2-food-idioms", "Food and drink idioms", "Les expressions avec la nourriture",
        "Use food idioms about work, prices, and fuss, and keep the small words that never change.",
        "Employer les expressions de la table pour parler de travail, de prix et d'histoires inutiles, sans toucher aux petits mots.",
        "In a food idiom, you can seldom swap the food for another, and the small word in front of it matters just as much. « C'est du gâteau » means it's easy, while « c'est "
        "un gâteau » is just a cake. « Ce n'est pas de la tarte » (it's no picnic) keeps « de la », because « de la » doesn't become « de » after « ce n'est pas ». What does "
        "change is the verb: « j'ai du pain sur la planche », « elle avait du pain sur la planche ». Most of these are casual.",
        "#pain-sur-la-planche #pas-de-la-tarte #en-faire-tout-un-plat #les-carottes-sont-cuites #mettre-son-grain-de-sel #occupe-toi-de-tes-oignons "
        "#la-cerise-sur-le-gateau #pour-une-bouchee-de-pain #se-vendre-comme-des-petits-pains #c-est-du-gateau",
        [
            ("On a du pain sur la planche cette semaine.", "We've got a lot on our plate this week."),
            ("Monter ce meuble, ce n'est pas de la tarte.", "Putting this piece of furniture together is no picnic."),
            ("N'en fais pas tout un plat !", "Don't make a big fuss about it!"),
            ("Il ne reste qu'une minute : les carottes sont cuites.", "There's only a minute left: it's all over."),
            ("Il faut toujours qu'elle mette son grain de sel.", "She always has to butt in with her opinion."),
            ("J'ai eu ce vélo pour une bouchée de pain.", "I got this bike for next to nothing."),
        ],
        [
            ("Nora", "Alors, votre stand au marché de Noël ?", "So, how's your stall at the Christmas market?"),
            ("Éric", "Nos confitures se vendent comme des petits pains.", "Our jams are selling like hot cakes."),
            ("Nora", "Et ton frère, il t'aide ?", "And is your brother helping you?"),
            ("Éric", "Il met surtout son grain de sel ! Et la cerise sur le gâteau : demain, il part en vacances.", "Mostly he butts in with his opinion! And to top it all, he's off on holiday tomorrow."),
            ("Nora", "Aïe. Tu vas avoir du pain sur la planche.", "Ouch. You're going to have a lot on your plate."),
        ],
        [
            gap("Trouver un appartement ici, ce n'est pas de la ___.", "Finding a flat here is no picnic.", ["tarte", "soupe", "salade"], "tarte",
                "« Ce n'est pas de la tarte » means it's not easy."),
            gap("Ne t'inquiète pas, cet exercice, c'est ___ gâteau.", "Don't worry, this exercise is a piece of cake.", ["du", "un", "le"], "du",
                "Only « du gâteau » means easy. « C'est un gâteau » would mean that the exercise is a cake."),
            gap("Il faut toujours qu'elle mette son ___ de sel.", "She always has to butt in with her opinion.", ["grain", "paquet", "morceau"], "grain",
                "« Mettre son grain de sel » is to give an opinion nobody asked for. « Paquet » and « morceau » aren't used in this idiom."),
            gap("Ils ont acheté leur maison pour une ___ de pain.", "They bought their house for next to nothing.", ["bouchée", "tranche", "baguette"], "bouchée",
                "« Une bouchée » is a mouthful. « Une tranche de pain » is a slice of real bread."),
            gap("Pour un verre cassé, elle ___ a fait tout un plat.", "Over a broken glass, she made a big fuss.", ["en", "y", "le"], "en",
                "The « en » of « en faire tout un plat » belongs to the idiom, and it stays before the verb « avoir » in the passé composé (past, a finished action)."),
            reply("Il reste deux minutes, et on perd quatre à zéro.", "There are two minutes left, and we're losing four-nil.",
                  ["Les carottes sont cuites.", "C'est du gâteau.", "C'est la cerise sur le gâteau."], "Les carottes sont cuites.",
                  "It's all over.", "There's no hope left. « C'est du gâteau » would say that it's easy, and « la cerise sur le gâteau » comes on top of everything else."),
            reply("À ta place, je changerais de coiffure, de travail et de copain.", "If I were you, I'd change my hair, my job, and my boyfriend.",
                  ["Occupe-toi de tes oignons !", "Mets ton grain de sel !", "Fais-en tout un plat !"], "Occupe-toi de tes oignons !",
                  "Mind your own business!", "You're telling someone to stop interfering. The other two would invite them to go on."),
            build("Vous avez du pain sur la planche.", "You've got a lot of work ahead of you.", extra=["table"],
                  why="« Avoir du pain sur la planche » (literally 'to have bread on the board') is to have a lot of work to do. « Sur la table » "
                  "would only have its literal meaning."),
            build("Leurs glaces se vendent comme des petits pains.", "Their ice creams sell like hot cakes.", extra=["gros"],
                  why="« Un petit pain » is a bread roll, and rolls sell fast. « Se vendre » is to sell, said of the goods."),
            translate("Don't make a big fuss about it!", "N'en fais pas tout un plat !",
                      accept=["N'en faites pas tout un plat !", "N'en fais pas tout un fromage !", "N'en faites pas tout un fromage !", "N'en fais pas un fromage !",
                              "N'en faites pas un fromage !", "N'en fais pas toute une histoire !", "N'en faites pas toute une histoire !", "N'en fais pas un drame !",
                              "N'en faites pas un drame !",
                              "N'en fais pas un plat !", "N'en faites pas un plat !", "N'en fais pas une histoire !", "N'en faites pas une histoire !",
                              "N'en fais pas tout un drame !", "N'en faites pas tout un drame !", "N'en fais pas une montagne !", "N'en faites pas une montagne !", "N'en fais pas toute une affaire !", "N'en faites pas toute une affaire !"],
                      why="« En » belongs to the idiom, and in a negative command it comes before the verb: « n'en fais pas ». « Un fromage » can take the place of « un plat »."),
        ],
        more=[
            section("Joining in, or interfering", "Aider ou se mêler de tout",
                    "« Mettre la main à la pâte » (to put your hand in the dough) is to do your share of the work, and it's praise. « Mettre son "
                    "grain de sel » is to give an opinion nobody asked for, and it's a complaint, unless you say it about yourself as a joke. In "
                    "speech, « ne » often drops out: « c'est pas tes oignons ».",
                    [
                        ("Tout le monde a mis la main à la pâte, et en une heure c'était fini.", "Everyone pitched in, and it was done in an hour."),
                        ("Je peux mettre mon grain de sel ?", "Can I butt in with my opinion?"),
                        ("C'est pas tes oignons !", "It's none of your business!"),
                    ]),
            section("Tempers and compromise", "La colère et le compromis",
                    "When « la moutarde me monte au nez » (the mustard is going up my nose), I'm starting to lose my temper. Someone who is « soupe au lait » "
                    "flares up like milk boiling over. To make peace, you can « mettre de l'eau dans son vin » (water down your wine, so tone it down) or "
                    "« couper la poire en deux » (meet halfway).",
                    [
                        ("Arrête, la moutarde me monte au nez.", "Stop it, I'm starting to lose my temper."),
                        ("Mon frère est soupe au lait, mais il se calme vite.", "My brother is quick-tempered, but he soon calms down."),
                        ("Chacun a mis de l'eau dans son vin, et ils ont trouvé un accord.", "They each gave some ground, and they reached an agreement."),
                    ]),
        ],
    ),
    lesson(
        "c1-idioms", "Everyday idioms", "Les expressions imagées",
        "Understand and use idioms that native speakers use daily.",
        "Comprendre et employer les expressions imagées du quotidien.",
        "You often can't work out what an idiom means from its words: « poser un lapin » is literally 'to put down a rabbit', and it means 'to "
        "stand someone up'. Learn each one inside a sentence, together with its register. The ones here are everyday or casual, fine in "
        "conversation but out of place in a formal letter.",
        "#couter-les-yeux #poser-un-lapin #se-lever-du-pied-gauche #avoir-le-cafard #ne-pas-etre-sorti-de-l-auberge #tourner-autour-du-pot #pas-la-mer-a-boire",
        [
            ("Ça coûte les yeux de la tête.", "It costs an arm and a leg."),
            ("Il m'a posé un lapin.", "He stood me up."),
            ("Je me suis levé du pied gauche.", "I got out of bed on the wrong side."),
            ("Elle a le cafard.", "She's feeling down."),
            ("On n'est pas sortis de l'auberge.", "We're not out of the woods yet."),
            ("Arrête de tourner autour du pot.", "Stop beating about the bush."),
        ],
        [
            ("Mélanie", "T'as l'air bizarre. Ça va ?", "You look odd. Are you OK?"),
            ("Bruno", "Bof. Ma copine m'a posé un lapin hier soir.", "Meh. My girlfriend stood me up last night."),
            ("Mélanie", "Aïe. Et elle t'a dit pourquoi ?", "Ouch. Did she tell you why?"),
            ("Bruno", "Elle tourne autour du pot. Je crois qu'elle veut rompre.", "She's beating about the bush. I think she wants to break up."),
        ],
        [
            gap("Cette voiture coûte les yeux de la ___.", "This car costs an arm and a leg.", ["tête", "main", "vie"], "tête",
                "« Coûter les yeux de la tête » (literally 'to cost the eyes of the head') is to cost a fortune."),
            gap("Il m'a posé un ___ : il n'est jamais venu.", "He stood me up: he never came.", ["lapin", "chat", "poisson"], "lapin",
                "« Poser un lapin à quelqu'un » is not to turn up for a meeting or a date. No other animal is used in this idiom."),
            gap("Arrête de tourner autour du ___ et dis-moi la vérité.", "Stop beating about the bush and tell me the truth.", ["pot", "bol", "vase"], "pot",
                "« Tourner autour du pot » is to avoid saying something directly. Where English has a bush, French has « le pot »."),
            gap("Ne t'en fais pas, ce n'est pas la mer à ___.", "Don't worry, it's not that hard.", ["boire", "voir", "traverser"], "boire",
                "« Ce n'est pas la mer à boire » means it isn't such a hard thing to do. Literally, it isn't the sea to drink, so the verb is "
                "« boire »."),
            reply("Tu es de mauvaise humeur, ce matin !", "You're in a bad mood this morning!",
                  ["Je me suis levé du pied gauche.", "J'ai la pêche depuis ce matin.", "C'est du gâteau, ce travail."], "Je me suis levé du pied gauche.",
                  "I got out of bed on the wrong side.", "Getting up on the left foot explains a bad mood. « J'ai la pêche » (I feel great) says the opposite, and « c'est du "
                                                         "gâteau » is 'it's easy'."),
            build("On n'est pas sortis de l'auberge.", "We're not out of the woods yet.", extra=["maison"],
                  why="« Ne pas être sorti de l'auberge » means the trouble isn't over: you haven't got out of the inn yet."),
            build("Elle a le cafard.", "She's feeling down.", extra=["chat"],
                  why="« Le cafard » is a cockroach, and « avoir le cafard » is to feel down."),
            translate("He passed out. (with a food idiom)", "Il est tombé dans les pommes.",
                      why="« Tomber dans les pommes » (casual) is to faint. « Tomber » takes « être »."),
        ],
        more=[
            section("Body idioms", "Les expressions avec le corps",
                    "Many idioms use a part of the body: « avoir le bras long » (to have connections), « mettre les pieds dans le plat » (to put "
                    "your foot in it), « coûter un bras » (to cost a fortune), « avoir un poil dans la main » (to be lazy).",
                    [
                        ("Il a le bras long, il connaît tout le monde.", "He has friends in high places; he knows everyone."),
                        ("J'ai mis les pieds dans le plat en parlant de son ex.", "I put my foot in it by mentioning his ex."),
                        ("Il a un poil dans la main.", "He's bone idle."),
                        ("Je n'en crois pas mes yeux.", "I can't believe my eyes."),
                    ]),
            section("Food idioms", "Les expressions avec la nourriture",
                    "Many others use food: « raconter des salades » (to tell tall tales), « avoir la pêche » (to be full of beans), « c'est du "
                    "gâteau » (it's a piece of cake), « tomber dans les pommes » (to faint).",
                    [
                        ("Arrête de raconter des salades.", "Stop telling stories."),
                        ("J'ai la pêche ce matin !", "I'm full of energy this morning!"),
                        ("L'examen ? C'était du gâteau.", "The exam? It was a piece of cake."),
                        ("Il a eu tellement chaud qu'il est tombé dans les pommes.", "He got so hot he fainted."),
                    ]),
        ],
    ),
    lesson(
        "b2-body-idioms", "Body idioms", "Les expressions avec le corps",
        "Use everyday body idioms, and choose between « la tête » and « ma tête ».",
        "Employer les expressions courantes avec le corps, et choisir entre « la tête » et « ma tête ».",
        "In body idioms, French usually says « la tête » or « les pieds », not « ma tête » or « mes pieds », and a pronoun before the verb says who "
        "is affected: « tu me casses les pieds » (you're getting on my nerves), « ça lui tient à cœur » (it matters a lot to him or her).",
        "#casser-les-pieds #tenir-a-coeur #sauter-aux-yeux #baisser-les-bras #garder-la-tete-froide #courage-a-deux-mains #tenir-sa-langue "
        "#mon-petit-doigt #tire-par-les-cheveux #croiser-les-doigts",
        [
            ("Arrête, tu me casses les pieds !", "Stop it, you're getting on my nerves!"),
            ("Ce projet me tient à cœur.", "This project matters a lot to me."),
            ("La différence saute aux yeux.", "The difference is blindingly obvious."),
            ("Ne baisse pas les bras, tu y es presque.", "Don't give up, you're almost there."),
            ("Il faut garder la tête froide.", "We need to keep a cool head."),
            ("J'ai pris mon courage à deux mains et je l'ai appelée.", "I plucked up my courage and called her."),
        ],
        [
            ("Camille", "Mon petit doigt m'a dit que tu allais quitter la boîte.", "A little bird told me you're leaving the company."),
            ("Yanis", "Chut ! Tu sais tenir ta langue ?", "Shh! Can you keep a secret?"),
            ("Camille", "Bien sûr. Alors, c'est vrai ?", "Of course. So it's true?"),
            ("Yanis", "Oui, j'ouvre un café avec ma sœur. C'est un projet qui nous tient à cœur.", "Yes, I'm opening a café with my sister. It's a project that means a lot to us."),
            ("Camille", "Génial ! Je croise les doigts pour vous.", "Brilliant! I'll keep my fingers crossed for you."),
        ],
        [
            gap("Arrête de me casser les ___ avec tes histoires de voitures !", "Stop boring me stiff with your stories about cars!", ["pieds", "mains", "genoux"], "pieds",
                "« Casser les pieds à quelqu'un » is to annoy or bore them. It's casual."),
            gap("Cette maison ___ tient à cœur : son grand-père y est né.", "This house means a lot to him: his grandfather was born there.", ["lui", "le", "se"], "lui",
                "The idiom is « tenir à cœur à quelqu'un », so the person is an indirect object: « lui »."),
            gap("Prends ton courage à deux ___ et dis-lui la vérité.", "Pluck up your courage and tell him the truth.", ["mains", "bras", "pieds"], "mains",
                "« Prendre son courage à deux mains » (literally 'to take one's courage in both hands') is to pluck up courage."),
            gap("Il est tombé et il s'est cassé ___ jambe.", "He fell and broke his leg.", ["la", "sa", "à la"], "la",
                "« Se » already says whose leg it is, so French uses the article: « il s'est cassé la jambe ».", accept=["une"]),
            gap("Son excuse est tirée par les ___.", "His excuse is far-fetched.", ["cheveux", "oreilles", "bras"], "cheveux",
                "« Tiré par les cheveux » (pulled by the hair) is said of an idea or a story that isn't believable."),
            reply("Comment tu sais que je vais me marier ?", "How do you know I'm getting married?",
                  ["Mon petit doigt me l'a dit.", "J'ai donné ma langue au chat.", "J'ai gardé la tête froide."], "Mon petit doigt me l'a dit.",
                  "A little bird told me.", "You say it when you won't name your source. « Donner sa langue au chat » is to give up guessing, and « garder la tête froide » is to stay calm."),
            reply("C'est trop dur, j'arrête.", "It's too hard, I'm giving up.",
                  ["Ne baisse pas les bras, tu as presque fini.", "Tiens ta langue, tu as presque fini.", "Casse-toi la jambe, tu as presque fini."],
                  "Ne baisse pas les bras, tu as presque fini.", "Don't give up, you've almost finished.",
                  "« Baisser les bras » is to give up. « Tenir sa langue » is to keep quiet, and « casse-toi la jambe » isn't an idiom in French: it really means break your leg."),
            build("La différence saute aux yeux.", "The difference is blindingly obvious.", extra=["pieds"],
                  why="« Sauter aux yeux » (literally 'to jump out at the eyes') is to be obvious. « Les pieds » are for « casser les pieds à "
                  "quelqu'un »."),
            build("Il faut garder la tête froide.", "We need to keep a cool head.", extra=["cœur"],
                  why="'To keep a cool head' is « garder la tête froide », with « la », not « notre ». « Le cœur » stands for feelings."),
            translate("You're getting on my nerves.", "Tu me casses les pieds.",
                      accept=["Vous me cassez les pieds.", "Tu m'énerves.", "Vous m'énervez.", "Tu m'agaces.", "Vous m'agacez.",
                              "Tu me tapes sur les nerfs.", "Vous me tapez sur les nerfs.", "Tu m'embêtes.", "Vous m'embêtez.",
                              "Tu m'achales.", "Vous m'achalez.", "Tu me tombes sur les nerfs.", "Vous me tombez sur les nerfs.",
                              "Tu me portes sur les nerfs.", "Vous me portez sur les nerfs.", "Tu me tapes sur le système.",
                              "Vous me tapez sur le système.", "Tu m'exaspères.", "Vous m'exaspérez.", "Tu me soûles.", "Vous me soûlez.",
                              "Tu me saoules.", "Vous me saoulez."],
                      why="« Me » already says whose feet, so it's « les pieds », not « mes pieds ». The idiom is casual, and « tu m'agaces » is neutral."),
        ],
        more=[
            section("« La tête » or « sa tête »?", "« La tête » ou « sa tête » ?",
                    "The article is usual, above all after « avoir », « garder », « baisser », and « perdre »: « perdre la tête » (to go mad). A "
                    "few idioms do keep the possessive: « tenir sa langue », « prendre son courage à deux mains », « prendre ses jambes à son cou » "
                    "(to take to one's heels). There it changes with the person.",
                    [
                        ("Tu as perdu la tête ? Il fait moins dix !", "Have you gone mad? It's minus ten!"),
                        ("Quand ils ont vu le chien, ils ont pris leurs jambes à leur cou.", "When they saw the dog, they took to their heels."),
                        ("J'aurais dû tenir ma langue.", "I should have held my tongue."),
                    ]),
            section("Heart and eyes", "Le cœur et les yeux",
                    "The heart stands for feeling and willingness: « avoir le cœur gros » (to have a heavy heart), « de bon cœur » (gladly), « à contrecœur » "
                    "(reluctantly). The eyes stand for attention: « avoir quelqu'un à l'œil » (to keep an eye on someone), « fermer les yeux sur » (to turn a blind eye to).",
                    [
                        ("Elle avait le cœur gros en quittant ses amis.", "She had a heavy heart as she left her friends."),
                        ("Il m'a prêté sa voiture, mais à contrecœur.", "He lent me his car, but reluctantly."),
                        ("Le prof ferme les yeux sur les petits retards.", "The teacher turns a blind eye when people are a little late."),
                        ("Attention, je vous ai à l'œil !", "Watch out, I've got my eye on you!"),
                    ]),
        ],
    ),
    lesson(
        "b2-news", "Follow and discuss the news", "Suivre et commenter l'actualité",
        "Understand how the news reports facts, rumours, and sources, and talk about it.",
        "Comprendre comment les médias présentent faits, rumeurs et sources, et en parler.",
        "In French news, the conditionnel (would do) marks what isn't confirmed. Don't read it as 'would': « le suspect aurait quitté le pays » "
        "means 'he has reportedly left'. Sources come with « selon » or « d'après »: « selon la police », « d'après nos "
        "informations ». In conversation, « il paraît que » (apparently) does the same job. In France the news is « les infos » or "
        "« le journal »; in Québec, « les nouvelles ».",
        "enquête suspect gouvernement ministre grève manifestation élection journal article source confirmer témoin #il-parait-que apparemment",
        [
            ("Selon la police, le suspect aurait quitté le pays.", "According to the police, the suspect has reportedly left the country."),
            ("Le ministre démissionnerait dans les prochains jours.", "The minister is said to be resigning in the next few days."),
            ("D'après un témoin, l'incendie aurait commencé vers minuit.", "According to a witness, the fire reportedly started at around midnight."),
            ("L'information n'a pas encore été confirmée.", "The report hasn't been confirmed yet."),
            ("Tu as vu les infos ce matin ?", "Did you see the news this morning?", "In Québec: les nouvelles."),
            ("Il paraît que la grève va durer.", "Apparently the strike is going to go on."),
        ],
        [
            ("Karim", "Tu as entendu ? Il y aurait une grève des trains la semaine prochaine.", "Did you hear? There's supposed to be a train strike next week.",
             ["Tu as entendu ? Il y aurait la semaine prochaine une grève des trains."]),
            ("Sophie", "C'est confirmé ? D'après ce que j'ai lu, ce n'est qu'une rumeur.", "Is that confirmed? From what I read, it's only a rumour."),
            ("Karim", "Le syndicat l'a annoncé hier soir, selon le journal.", "The union announced it last night, according to the paper."),
            ("Sophie", "Bon, il va falloir que je trouve une autre solution pour lundi.", "Right, I'll have to find another way of getting there on Monday.",
             ["Bon, il va falloir que je trouve pour lundi une autre solution."]),
        ],
        [
            gap("Selon nos sources, le ministre ___ actuellement à l'étranger.", "According to our sources, the minister is reportedly abroad at the moment.", ["serait", "est", "sera"], "serait",
                "'Reportedly' is the conditionnel in French news: « serait ». « Est » would state it as fact, and « sera » is the futur simple (will do).",
                accept=["se trouverait"]),
            gap("___ un témoin, la voiture roulait très vite.", "According to a witness, the car was going very fast.", ["D'après", "Par", "Avec"], "D'après",
                "« D'après » and « selon » give a source. « Par » and « avec » can't introduce one.",
                accept=["Selon"]),
            gap("L'accident ___ fait trois blessés.", "The accident reportedly left three people injured.", ["aurait", "a", "avait"], "aurait",
                "'Reportedly', about the past, is the conditionnel passé (would have done) in French news: « aurait fait ». « A fait » presents it as confirmed, "
                "and « avait fait » is 'had left'."),
            reply("Il paraît que le musée va fermer.", "Apparently the museum is going to close.",
                  ["Ah bon ? Tu l'as lu où ?", "C'est confirmé, ce n'est qu'une rumeur.", "Oui, il paraît le musée."], "Ah bon ? Tu l'as lu où ?",
                  "Really? Where did you read that?",
                  "After a rumour, it's natural to ask for the source. A confirmed report isn't a rumour, and « il paraît » needs « que » and "
                  "a verb."),
            build("L'information n'a pas encore été confirmée.", "The report hasn't been confirmed yet.", extra=["confirmé"],
                  why="The passive participle agrees with « l'information », which is feminine: « confirmée »."),
            build("Selon la police, le suspect aurait fui.", "According to the police, the suspect has reportedly fled.", extra=["a"],
                  why="« Aurait fui » says it is only reported. « A fui » would state it as fact."),
            translate("The minister has reportedly resigned.", "Le ministre aurait démissionné.",
                      accept=["La ministre aurait démissionné.", "Selon certaines sources, le ministre aurait démissionné.",
                              "Le ministre aurait donné sa démission.", "La ministre aurait donné sa démission.",
                              "Il paraît que le ministre a démissionné.", "Il paraît que la ministre a démissionné.",
                              "Apparemment, le ministre a démissionné.", "Apparemment, la ministre a démissionné.",
                              "Le ministre a apparemment démissionné.", "La ministre a apparemment démissionné.",
                              "Le ministre aurait remis sa démission.", "La ministre aurait remis sa démission."],
                      why="The conditionnel passé, « aurait démissionné », says it hasn't been confirmed."),
        ],
        more=[
            section("Headlines", "Les titres",
                    "Headlines save words: a noun instead of a verb (« hausse » for « augmente »), a colon instead of a link, and no "
                    "article. Read them as sentences: « Hausse des loyers à Montréal » means rents are going up in Montréal.",
                    [
                        ("Hausse des loyers à Montréal.", "Rents rise in Montréal."),
                        ("Grève dans les transports : trafic très perturbé.", "Transport strike: severe disruption."),
                        ("Élections : la participation en baisse.", "Elections: turnout down."),
                    ]),
            section("Talking about it", "En parler",
                    "To react to a story, use « ce qui m'étonne, c'est que » (what surprises me is that) or « je ne suis pas "
                    "surpris que » (I'm not surprised that). Both usually take the subjonctif (subjunctive). Fake news is « une fausse "
                    "nouvelle » or « une infox ».",
                    [
                        ("Ce qui m'étonne, c'est que personne n'ait réagi.", "What surprises me is that nobody reacted."),
                        ("Je ne suis pas surprise qu'il y ait une grève.", "I'm not surprised there's a strike."),
                        ("Méfie-toi, c'est sûrement une fausse nouvelle.", "Be careful, it's probably fake news."),
                    ]),
        ],
    ),
    lesson(
        "c1-nominal", "Write in a formal style", "Écrire dans un style soutenu",
        "Turn verbs into nouns for concise, formal writing.",
        "Transformer des verbes en noms pour un écrit concis et soutenu.",
        "Formal French often uses a noun where speech uses a verb. « Les prix augmentent » becomes « l'augmentation des prix », and "
        "« on ferme les écoles » becomes, in a headline, « fermeture des écoles ». You'll see this in reports, the press, and "
        "official letters. The ending gives the gender: nouns made with -tion, -ure, and -ence are feminine, and those in -ment and "
        "-age are masculine. « Suite à » is common in the press and in business letters, but careful writing prefers « à la suite "
        "de ».",
        "décision augmentation développement fermeture consommateur expédier",
        [
            ("Fermeture exceptionnelle du musée ce lundi.", "The museum is closed this Monday only."),
            ("L'augmentation des prix inquiète les consommateurs.", "Rising prices worry consumers."),
            ("Après l'annonce du résultat, la foule a applaudi.", "After the result was announced, the crowd applauded."),
            ("Le développement du réseau prendra deux ans.", "Developing the network will take two years."),
            ("En cas de retard, prévenez l'accueil.", "If you are delayed, inform reception."),
            ("Dès réception de votre paiement, nous expédierons la commande.", "As soon as we receive your payment, we'll ship the order."),
        ],
        [
            ("Titre", "Grève des contrôleurs : perturbations attendues demain", "Ticket inspectors' strike: disruption expected tomorrow"),
            ("Article", "À la suite de l'échec des négociations, les syndicats ont maintenu leur appel à la grève.", "Following the failure of the negotiations, the unions are going ahead with their call to strike."),
            ("Article", "La reprise du trafic est prévue jeudi.", "Services are expected to resume on Thursday."),
            ("Article", "La direction regrette la poursuite du mouvement.", "Management regrets that the strike is continuing."),
        ],
        [
            gap("Le musée ferme → La ___ du musée.", "The museum is closing → The closure of the museum.", ["fermeture", "fermement", "fermage"], "fermeture",
                "The noun from « fermer » is « la fermeture ». « Fermement » means 'firmly', and « le fermage » is the renting of farmland."),
            gap("Les prix augmentent → L'___ des prix.", "Prices are rising → The rise in prices.", ["augmentation", "augmenter", "augmenté"], "augmentation",
                "« Augmenter » gives « l'augmentation », with -tion and so feminine. The infinitive and the participle can't take « l' » here."),
            gap("Dès ___ de votre dossier, nous vous contacterons.", "As soon as we receive your file, we'll contact you.", ["réception", "recevoir", "reçu"], "réception",
                "After « dès » a formal letter uses a noun: « dès réception de », usually with no article. « Recevoir » is a verb, and "
                "« reçu » a participle or a receipt.",
                accept=["la réception"]),
            gap("En ___ de problème, appelez ce numéro.", "In case of a problem, call this number.", ["cas", "fait", "raison"], "cas",
                "« En cas de » and a noun replaces « si vous avez un problème ». « En raison de » is 'because of', and « en fait » is 'actually'."),
            reply("Comment écrire « parce que les négociations ont échoué » dans un rapport ?", "How do you write 'because the negotiations failed' in a report?",
                  ["À la suite de l'échec des négociations", "Parce que ça a échoué", "Les négociations, elles ont échoué"], "À la suite de l'échec des négociations",
                  "Following the failure of the negotiations", "A report turns the verb into a noun: « ont échoué » becomes « l'échec de ». The other two are spoken French."),
            build("L'augmentation des prix inquiète les consommateurs.", "Rising prices worry consumers.", extra=["augmenter"],
                  why="The subject is a noun: « l'augmentation des prix ». The verb goes with it, in the singular: « inquiète »."),
            build("Le développement du réseau prendra deux ans.", "Developing the network will take two years.", extra=["développer"],
                  why="« Développer le réseau » becomes « le développement du réseau »: the object follows with « de »."),
            translate("In case of fire, leave the building.", "En cas d'incendie, quittez le bâtiment.",
                      accept=["En cas d'incendie, sortez du bâtiment.", "En cas d'incendie, quitter le bâtiment.",
                              "En cas d'incendie, évacuez le bâtiment.", "En cas d'incendie, sortir du bâtiment.",
                              "En cas d'incendie, évacuer le bâtiment.", "En cas d'incendie, quittez l'immeuble.",
                              "En cas d'incendie, quitter l'immeuble.", "En cas d'incendie, sortez de l'immeuble.",
                              "En cas d'incendie, évacuez l'immeuble.", "En cas d'incendie, évacuer l'immeuble.",
                              "En cas d'incendie, sortir de l'immeuble.", "En cas de feu, quittez le bâtiment.",
                              "En cas de feu, sortez du bâtiment.", "En cas de feu, évacuez le bâtiment.",
                              "En cas de feu, quittez l'immeuble."],
                      why="« En cas de » and a noun with no article. Notices use the command or the infinitive: « quittez » or « quitter »."),
        ],
        more=[
            section("Verb to noun", "Du verbe au nom",
                    "Learn the noun together with the verb, since the ending can't always be guessed: arriver → l'arrivée, partir → le départ, "
                    "choisir → le choix, réussir → la réussite, échouer → l'échec, payer → le paiement.",
                    [
                        ("L'arrivée du train est prévue à 18 h.", "The train is due to arrive at 6 p.m."),
                        ("Son départ a surpris tout le monde.", "His departure surprised everyone."),
                        ("La réussite du projet dépend de vous.", "The success of the project depends on you."),
                        ("Le paiement s'effectue en ligne.", "Payment is made online."),
                    ]),
            section("Infinitives in instructions", "L'infinitif dans les consignes",
                    "Signs and instructions use the infinitive where English uses a command. In the negative, « ne pas » stays together in front "
                    "of it: « ne pas fumer » (no smoking).",
                    [
                        ("Ne pas se pencher au-dehors.", "Do not lean out."),
                        ("Agiter avant emploi.", "Shake before use."),
                        ("Conserver au frais après ouverture.", "Keep refrigerated after opening."),
                    ]),
        ],
    ),
    lesson(
        "b2-weather-colour-idioms", "Weather, nature, and colour idioms", "La météo, la nature et les couleurs",
        "Use colours, water, and fire to talk about moods, plans, and risks.",
        "Employer les couleurs, l'eau et le feu pour parler d'humeurs, de projets et de risques.",
        "French and English don't always pick the same colour. 'To feel blue' is « broyer du noir » (to grind black). « Blanc » can mean that "
        "something is missing: sleep in « une nuit blanche » (a sleepless night), or a result in « faire chou blanc » (to draw a blank). « Avoir "
        "carte blanche » is to have a free hand. « Rire jaune » (to laugh yellow) is to force a laugh, and « se mettre au vert » is to get away to "
        "the countryside.",
        "#broyer-du-noir #nuit-blanche #voir-la-vie-en-rose #donner-carte-blanche #etre-dans-le-rouge #tomber-a-l-eau #il-n-y-a-pas-le-feu "
        "#huile-sur-le-feu #la-goutte-d-eau #rire-jaune",
        [
            ("Elle a donné carte blanche à l'architecte.", "She gave the architect a free hand.",
             ["Elle a donné à l'architecte carte blanche."]),
            ("Il a ri jaune en voyant la facture.", "He gave a forced laugh when he saw the bill."),
            ("Notre projet est tombé à l'eau.", "Our plan fell through."),
            ("Prends ton temps, il n'y a pas le feu.", "Take your time, there's no rush."),
            ("N'en parle pas, tu vas jeter de l'huile sur le feu.", "Don't bring it up, you'll add fuel to the fire."),
            ("Ça, c'est la goutte d'eau qui fait déborder le vase !", "That's the last straw!"),
        ],
        [
            ("Inès", "Tu as l'air épuisé. Tu as encore passé une nuit blanche ?", "You look exhausted. Did you have another sleepless night?",
             ["Tu as l'air épuisé. Tu as passé encore une nuit blanche ?"]),
            ("Hugo", "Oui. Mon voyage est tombé à l'eau, et je suis dans le rouge.", "Yes. My trip's fallen through, and I'm in the red."),
            ("Inès", "Arrête de broyer du noir, et viens te mettre au vert avec nous ce week-end.", "Stop moping, and come away to the country with us this weekend."),
            ("Hugo", "Il faut que je te réponde tout de suite ?", "Do I have to answer right away?"),
            ("Inès", "Mais non, il n'y a pas le feu.", "Of course not, there's no rush."),
        ],
        [
            gap("Tout le monde se moquait de lui, alors il a ri ___.", "Everyone was making fun of him, so he gave a forced laugh.", ["jaune", "vert", "blanc"], "jaune",
                "« Rire jaune » is to laugh when you don't feel like it."),
            gap("Depuis son divorce, il broie du ___.", "Since his divorce, he's been down in the dumps.", ["noir", "bleu", "gris"], "noir",
                "« Broyer du noir » (literally 'to grind black') is to feel down."),
            gap("Choisis ce que tu veux, tu as carte ___.", "Choose whatever you like, you have a free hand.", ["blanche", "libre", "ouverte"], "blanche",
                "« Avoir carte blanche » is to be free to decide. English borrowed it too."),
            gap("Il pleuvait trop, et le pique-nique est tombé à ___.", "It was raining too hard, and the picnic fell through.", ["l'eau", "la pluie", "la mer"], "l'eau",
                "« Tomber à l'eau », said of a plan, is to fall through."),
            gap("On a cherché partout, mais on a fait chou ___.", "We looked everywhere, but we drew a blank.", ["blanc", "vert", "rouge"], "blanc",
                "« Faire chou blanc » is to have no success. The idiom is only said with « blanc »."),
            reply("Vite, vite, on va être en retard !", "Quick, quick, we're going to be late!",
                  ["Du calme, il n'y a pas le feu.", "Du calme, tu ris jaune.", "Du calme, c'est une nuit blanche."], "Du calme, il n'y a pas le feu.",
                  "Calm down, there's no rush.", "« Il n'y a pas le feu » (literally 'there's no fire') means there's no hurry."),
            reply("Ils se disputent encore. Je leur répète ce que Paul a dit d'eux ?", "They're arguing again. Shall I tell them what Paul said about them?",
                  ["Non, ne jette pas d'huile sur le feu !", "Non, ne fais pas chou blanc !", "Non, ne vois pas la vie en rose !"], "Non, ne jette pas d'huile sur le feu !",
                  "No, don't add fuel to the fire!", "It would make the quarrel worse. « Faire chou blanc » is to fail, and « voir la vie en rose » is to see only the good side."),
            build("Il a donné carte blanche à son équipe.", "He gave his team a free hand.", extra=["main"], accept=["Il a donné à son équipe carte blanche."],
                  why="The idiom is « donner carte blanche à quelqu'un », with no article before « carte ». It means 'to give someone a free hand'."),
            build("Elle voit la vie en rose.", "She sees the world through rose-tinted glasses.", extra=["lunettes"],
                  why="« Voir la vie en rose » is to see only the good side. English adds glasses ('rose-tinted glasses'), but French doesn't."),
            translate("Our plan fell through.", "Notre projet est tombé à l'eau.", accept=["Notre plan est tombé à l'eau.", "Notre projet n'a pas abouti.",
                              "Notre plan n'a pas abouti.", "Notre projet a échoué.", "Notre plan a échoué.", "Notre projet a capoté.", "Notre plan a capoté."],
                      why="« Tomber » takes « être » in the passé composé (past, a finished action). « Notre projet n'a pas abouti » is the formal way to say it."),
        ],
        more=[
            section("Water and fire", "L'eau et le feu",
                    "« Une goutte d'eau dans la mer » (a drop in the ocean) is too little to matter, and « ce n'est pas la mer à boire » says that "
                    "a task isn't that hard. « Jouer avec le feu » is to take a risk, and « il n'y a pas le feu » means there's no rush.",
                    [
                        ("Dix euros, c'est une goutte d'eau dans la mer.", "Ten euros is a drop in the ocean."),
                        ("Remplir ce formulaire, ce n'est pas la mer à boire.", "Filling in this form isn't that hard."),
                        ("Tu mens à ta patronne ? Tu joues avec le feu.", "You're lying to your boss? You're playing with fire."),
                    ]),
            section("Rain and shine", "La pluie et le beau temps",
                    "« Parler de la pluie et du beau temps » is to make small talk, but « faire la pluie et le beau temps » is to call the shots. For real rain, "
                    "« il pleut à verse » is neutral and « il pleut des cordes » casual. In Québec and in parts of western France, people also say « il mouille » (casual).",
                    [
                        ("Dans cette équipe, c'est elle qui fait la pluie et le beau temps.", "In this team, she's the one who calls the shots."),
                        ("On a parlé de la pluie et du beau temps, rien de plus.", "We made small talk, nothing more."),
                        ("Courage ! Après la pluie, le beau temps.", "Chin up! Every cloud has a silver lining."),
                        ("Prends ton imperméable, il mouille.", "Take your raincoat, it's raining. (Québec)"),
                    ]),
        ],
    ),
    lesson(
        "b2-formal-letter", "Write a cover letter and a formal letter", "Écrire une lettre de motivation et une lettre formelle",
        "Open, structure, and close a formal letter, such as a job application.",
        "Ouvrir, construire et terminer une lettre formelle, par exemple une candidature.",
        "When you don't know who will read the letter, open with « Madame, Monsieur, ». Leave out « Cher », which is for people you "
        "already know. The subject goes after « Objet : ». The letter ends with a set formula that repeats the opening: « Je vous "
        "prie d'agréer, Madame, Monsieur, mes salutations distinguées », or the shorter « Recevez, Madame, Monsieur, mes salutations "
        "distinguées ». A cover letter is « une lettre de motivation » in France and usually « une lettre de présentation » in "
        "Québec.",
        "lettre motivation candidature #le-la-poste expérience salutation joindre objet compétence madame monsieur",
        [
            ("Madame la Directrice,", "Dear Director,", "When you know the reader's title. Otherwise, open with « Madame, Monsieur, »."),
            ("Objet : candidature au poste d'assistant commercial", "Re: application for the post of sales assistant"),
            ("Je me permets de vous écrire au sujet de l'annonce parue le 3 mars.", "I am writing regarding the advertisement published on 3 March."),
            ("Vous trouverez ci-joint mon curriculum vitæ.", "Please find my curriculum vitae attached."),
            ("Je me tiens à votre disposition pour un entretien.", "I would be happy to attend an interview."),
            ("Recevez, Madame, Monsieur, mes salutations distinguées.", "Yours faithfully.",
             "Goes with the opening « Madame, Monsieur, ». After « Madame la Directrice, », it is « Recevez, Madame la Directrice, … »."),
        ],
        [
            ("Léa", "Tu peux relire ma lettre de motivation ?", "Can you read over my cover letter?"),
            ("Bruno", "Bien sûr. Tu commences par « Madame, Monsieur » ?", "Of course. Do you start with 'Madame, Monsieur'?"),
            ("Léa", "Oui, je ne connais pas le nom de la responsable.", "Yes, I don't know the manager's name."),
            ("Bruno", "Alors c'est bien. Et à la fin, mets une formule de politesse complète.", "Then that's right. And at the end, put a full closing formula."),
            ("Léa", "« Je vous prie d'agréer… » ? C'est un peu long, non ?", "'Je vous prie d'agréer…'? It's a bit long, isn't it?"),
            ("Bruno", "C'est long, mais c'est ce qu'on attend dans une lettre.", "It is long, but it's what people expect in a letter."),
        ],
        [
            gap("Vous trouverez ___ mon curriculum vitæ.", "Please find my curriculum vitae attached.", ["ci-joint", "joint ici", "en attaché"], "ci-joint",
                "« Ci-joint » is the set word for something attached. Here, before the noun, it can stay the same whatever the "
                "noun. « En attaché » copies the English, and « joint ici » isn't used.",
                accept=["ci-inclus", "en pièce jointe", "en annexe"]),
            gap("Je me tiens à votre ___ pour un entretien.", "I would be happy to attend an interview.", ["disposition", "disponibilité", "attente"], "disposition",
                "« Se tenir à la disposition de quelqu'un » is the set phrase. « Disponibilité » is the time you have free, and « attente » "
                "is waiting."),
            gap("Je vous prie ___, Madame, mes salutations distinguées.", "Yours sincerely.", ["d'agréer", "d'accepter de", "de recevoir de"], "d'agréer",
                "The formula is « je vous prie d'agréer », or « de recevoir ». « Agréer » is a formal word for accept, used "
                "almost only here. The other two choices end in a second « de » that doesn't belong.",
                accept=["de recevoir", "d'accepter"]),
            reply("Je ne connais pas le nom du recruteur. Je commence comment ?", "I don't know the recruiter's name. How do I start?",
                  ["Par « Madame, Monsieur, ».", "Par « Cher Monsieur, Chère Madame, ».", "Par « Bonjour, »."], "Par « Madame, Monsieur, ».",
                  "With 'Madame, Monsieur,'.",
                  "« Madame, Monsieur, » is for an unknown reader. « Cher » is for someone you already know, and « Bonjour » suits an email."),
            build("Je me permets de vous écrire.", "I am taking the liberty of writing to you.", extra=["autorise"],
                  why="« Se permettre de » opens a letter to someone who isn't expecting it. « Je m'autorise à » would take « à »."),
            build("Je souhaiterais mettre mes compétences au service de votre équipe.", "I would like to put my skills to work for your team.",
                  extra=["pour"],
                  why="« Mettre… au service de » is the set phrase, and it takes « de », not « pour »."),
            translate("I look forward to hearing from you.", "Dans l'attente de votre réponse.",
                      accept=["J'attends votre réponse avec intérêt.", "Dans l'attente de vous lire.",
                              "Dans l'attente d'une réponse de votre part.", "J'attends votre réponse avec impatience.",
                              "Au plaisir de vous lire.", "En attendant votre réponse.", "Dans l'attente de vos nouvelles.",
                              "J'attends de vos nouvelles.", "Dans l'attente de recevoir de vos nouvelles."],
                      why="French letters often end with « dans l'attente de votre réponse », followed by « je vous prie "
                          "d'agréer… ». « Recevez… » doesn't fit after it, since the person waiting is you."),
        ],
        more=[
            section("The middle of the letter", "Le corps de la lettre",
                    "A cover letter usually has three parts: you (your training and experience), them (why this company), and the two together "
                    "(what you would bring). « Fort de » (with the benefit of) agrees with the writer: a woman writes « forte de ». « Mettre mes "
                    "compétences au service de » is 'to put my skills to work for'.",
                    [
                        ("Fort de cinq ans d'expérience dans la vente, je souhaite relever de nouveaux défis.", "With five years' experience in sales, I am looking for new challenges."),
                        ("Votre entreprise m'intéresse particulièrement pour ses projets à l'international.", "I am particularly interested in your company because of its international projects."),
                        ("Je souhaiterais mettre mes compétences au service de votre équipe.", "I would like to put my skills to work for your team.",
                         ["Je souhaiterais mettre au service de votre équipe mes compétences."]),
                    ]),
            section("Closing formulas", "Les formules de politesse",
                    "Repeat the opening exactly: « Madame, », « Monsieur, », or both. « Salutations distinguées » is neutral and always safe. In "
                    "an email, « Cordialement » is enough in France, and in Québec work emails often end with « Salutations » or « Bonne "
                    "journée ».",
                    [
                        ("Je vous prie d'agréer, Madame, mes salutations distinguées.", "Yours sincerely (to a woman)."),
                        ("Recevez, Monsieur, mes salutations distinguées.", "Yours sincerely (to a man)."),
                        ("Cordialement,", "Kind regards,", "In an email."),
                    ]),
        ],
    ),
    lesson(
        "b2-quebec-speech", "Understand spoken Québec French", "Comprendre le français parlé au Québec",
        "Follow casual Québec conversation, with là, pis, faque, and everyday casual words.",
        "Suivre une conversation familière au Québec, avec là, pis, faque et les mots courants du registre familier.",
        "Casual Québec French has a few habits that surprise learners. A yes or no question can add « -tu » after the verb, whoever "
        "the subject is: « tu viens-tu ? », « c'est-tu loin ? ». This « tu » isn't 'you'; it only marks the question. « Là » often "
        "ends a sentence and adds little. « Pis » is 'and', 'and then', or 'so', and « faque » (from « ça fait que ») is 'so'. You "
        "don't need to say these yourself, but you'll hear them all the time. In writing and with people you don't know, standard "
        "forms are right everywhere.",
        "pantoute capoter #en-masse niaiser #qc-chicaner #etre-tanne #c-est-plate jaser",
        [
            ("Tu viens-tu avec nous ?", "Are you coming with us?", "Casual Québec. Standard: tu viens avec nous ?"),
            ("C'est-tu loin d'ici ?", "Is it far from here?", "Casual Québec."),
            ("J'suis fatigué, là.", "I'm tired, you know.", "Often heard as « chu fatigué »."),
            ("On a mangé, pis on est partis.", "We ate, and then we left."),
            ("Faque on y va ?", "So, shall we go?"),
            ("C'est pas pire, ton idée.", "Your idea's pretty good.", "« Pas pire » means pretty good."),
        ],
        [
            ("Mathieu", "Pis, ton nouveau travail, c'est-tu le fun ?", "So, is your new job fun?"),
            ("Julie", "C'est pas pire. Mais là, je suis tannée du trafic.", "It's pretty good. But right now I'm fed up with the traffic."),
            ("Mathieu", "Tu prends pas le métro ?", "Don't you take the metro?"),
            ("Julie", "Non, il y en a pas proche. Faque je prends le char.", "No, there isn't one nearby. So I take the car."),
            ("Mathieu", "Ouin, ça a pas d'allure.", "Yeah, that's ridiculous."),
        ],
        [
            gap("Tu ___-tu venir samedi ?", "Can you come on Saturday?", ["peux", "pouvoir", "pouvez"], "peux",
                "« -tu » follows the conjugated verb, which goes with « tu »: « tu peux-tu ». « Pouvez » goes with « vous », and « -tu » "
                "never follows an infinitive."),
            gap("On a soupé, ___ on a regardé un film.", "We had supper, and then we watched a film.", ["pis", "faque", "pantoute"], "pis",
                "« Pis » (puis) is and then. « Faque » is so, and « pantoute » is not at all.",
                accept=["puis", "et puis", "ensuite", "après", "pis après", "et après"]),
            gap("J'ai pas aimé ça ___.", "I didn't like it at all.", ["pantoute", "en masse", "pas pire"], "pantoute",
                "« Pantoute » (pas du tout) is not at all. « En masse » is a lot, and « pas pire » is pretty good.",
                accept=["du tout"]),
            reply("Ton examen, c'était-tu difficile ?", "Was your exam hard?",
                  ["C'était pas pire, je pense que ça a bien été.", "Pantoute, j'ai eu de la misère du début à la fin.",
                   "Tu trouves que je suis difficile ?"],
                  "C'était pas pire, je pense que ça a bien été.", "It was OK, I think it went well.",
                  "« Pas pire » means it went fairly well, and « ça a bien été » is the Québec way of saying it went well. « Pantoute » (not at all) "
                  "can't go with « j'ai eu de la misère » (I had trouble), and the « -tu » of the question isn't 'you'."),
            build("Tu viens-tu avec nous ?", "Are you coming with us?", extra=["est-ce"],
                  why="« -tu » already makes it a question, so « est-ce que » isn't needed."),
            build("Faque on y va ?", "So, shall we go?", extra=["pis"],
                  why="« Faque » is 'so', and draws the conclusion. « Pis » would be 'and'."),
            translate("Are you coming? (casual Québec, with -tu)", "Tu viens-tu ?",
                      accept=["Vous venez-tu ?", "Tu t'en viens-tu ?", "Vous vous en venez-tu ?"],
                      why="Add « -tu » after the verb for a casual Québec yes or no question."),
        ],
        more=[
            section("Y for il and lui", "Y pour il et lui",
                    "In fast speech, « il » often sounds like « y », and « lui » after an impératif (orders and advice) too: « y fait beau » (il fait beau), "
                    "« dis-y » (dis-lui).",
                    [
                        ("Y fait beau aujourd'hui.", "It's nice out today.", "Standard: il fait beau."),
                        ("Y est où, ton frère ?", "Where's your brother?", "Standard: il est où ?"),
                        ("Dis-y que j'arrive.", "Tell him I'm coming.", "Standard: dis-lui."),
                    ]),
            section("Everyday casual words", "Des mots familiers de tous les jours",
                    "Some words you'll hear in any casual conversation: « capoter » (to freak out, or to love something), "
                    "« niaiser » (to kid, to waste time), « chicaner » (to scold), « se chicaner » (to argue), « jaser » (to "
                    "chat), « en masse » (loads). « Avoir de la misère à » is to have trouble doing something, and « ça a pas "
                    "d'allure » means that makes no sense.",
                    [
                        ("Arrête de niaiser, on est en retard !", "Stop fooling around, we're late!"),
                        ("J'ai de la misère à dormir.", "I'm having trouble sleeping."),
                        ("Ma mère m'a chicané parce que je suis rentré tard.", "My mum told me off because I got home late."),
                        ("Il y avait du monde en masse.", "There were loads of people."),
                    ]),
        ],
    ),
]
