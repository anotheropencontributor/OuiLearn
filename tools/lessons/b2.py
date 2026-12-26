from model import lesson, section, gap, reply, build, translate

LESSONS = [
    lesson(
        "b2-doubt", "Wishes, doubts, and necessity", "Souhaits, doutes et nécessité",
        "Use the subjunctive after wanting, doubting, and needing.",
        "Employer le subjonctif après la volonté, le doute et la nécessité.",
        "After a verb of wanting, needing, doubting, or feeling, the verb that follows « que » goes in the subjunctive: « je veux "
        "que tu viennes », « il faut que je parte », « je doute qu'il sache ». English says 'I want you to come'; French always "
        "needs « que ». When both halves have the same subject, use the infinitive: « je veux partir ». Irregular forms to know, "
        "with « je »: sois, aie, fasse, puisse, sache, aille, veuille.",
        "vouloir souhaiter douter falloir possible nécessaire",
        [
            ("Je veux que tu sois honnête avec moi.", "I want you to be honest with me."),
            ("Il faut que nous partions avant midi.", "We have to leave before noon."),
            ("Je doute qu'il sache la vérité.", "I doubt he knows the truth."),
            ("Je souhaite que tout se passe bien.", "I hope everything goes well."),
            ("Il est possible qu'elle soit déjà partie.", "She may already have left."),
            ("Il n'est pas nécessaire que tu viennes.", "You don't need to come."),
        ],
        [
            ("Mathieu", "Il faut absolument que je finisse ce rapport ce soir.", "I absolutely have to finish this report tonight."),
            ("Claire", "Tu veux que je t'aide ?", "Do you want me to help you?"),
            ("Mathieu", "Je ne crois pas que tu puisses faire grand-chose, mais merci.", "I don't think you can do much, but thanks."),
            ("Claire", "Bon, alors je te laisse. Il faut que tu dormes un peu, quand même.", "All right, I'll leave you to it. You do need to get some sleep, though."),
        ],
        [
            gap("Il faut que tu ___ ce formulaire.", "You have to fill in this form.", ["remplisses", "remplis", "rempliras"], "remplisses",
                "« Il faut que » always takes the subjunctive: « que tu remplisses ». « Remplis » is the present, and « rempliras » the future.",
                accept=["complètes"]),
            gap("Je veux que vous ___ à l'heure.", "I want you to be on time.", ["soyez", "êtes", "serez"], "soyez",
                "« Vouloir que » takes the subjunctive, and « être » is irregular: « que vous soyez ». « Êtes » and « serez » are indicative."),
            gap("Je doute qu'elle ___ raison.", "I doubt she's right.", ["ait", "a", "aura"], "ait",
                "« Douter que » takes the subjunctive, and « avoir » becomes « qu'elle ait ». « A » and « aura » are indicative."),
            gap("Je veux ___ tôt demain.", "I want to leave early tomorrow.", ["partir", "que je parte", "que je pars"], "partir",
                "Same subject in both halves: use the infinitive, not « que » + subjunctive.",
                accept=["m'en aller"]),
            gap("Je pense qu'il ___ là ce soir.", "I think he'll be there tonight.", ["sera", "soit", "serait"], "sera",
                "« Penser que » in the affirmative states a belief, so it takes the indicative. « Soit » is the subjunctive, and « serait » "
                "would mean 'he would be there'."),
            reply("Tu crois qu'il viendra ?", "Do you think he'll come?",
                  ["Il est possible qu'il vienne.", "Il est possible qu'il vient.", "Il est possible qu'il viendra."], "Il est possible qu'il vienne.",
                  "He may come.", "« Il est possible que » takes the subjunctive, even for the future: « qu'il vienne ». « Vient » and « viendra » are indicative."),
            build("Il faut que nous partions avant midi.", "We have to leave before noon.", extra=["partons"],
                  why="« Il faut que » takes the subjunctive: « que nous partions », not « partons »."),
            build("Je doute qu'il sache la vérité.", "I doubt he knows the truth.", extra=["sait"],
                  why="« Douter que » takes the subjunctive. « Savoir » is irregular: « qu'il sache », not « qu'il sait »."),
            translate("I want you to be honest with me.", "Je veux que tu sois honnête avec moi.",
                      accept=["Je veux que vous soyez honnête avec moi.", "Je veux que tu sois honnête envers moi.",
                              "Je veux que vous soyez honnête envers moi.", "Je veux que vous soyez honnêtes avec moi.",
                              "Je veux que vous soyez honnêtes envers moi."],
                      why="'I want you to be' is « je veux que tu sois »: « que », then the subjunctive. An infinitive only works when the subject is "
                          "the same."),
        ],
        more=[
            section("Possibility and certainty", "Possibilité et certitude",
                    "What is only possible takes the subjunctive: « il est possible que », « il se peut que », and usually « il "
                    "semble que ». What is likely or certain takes the indicative: « il est probable que », « il est sûr que », "
                    "and « il me semble que » (I think). So does « espérer que », unlike « souhaiter que ». « Croire que » and "
                    "« penser que » take the indicative too, but usually the subjunctive when they are negative.",
                    [
                        ("Il se peut qu'il pleuve demain.", "It might rain tomorrow."),
                        ("Il est probable qu'il pleuvra.", "It will probably rain."),
                        ("Il me semble qu'il a changé.", "It seems to me he's changed."),
                        ("Il semble qu'il y ait un problème.", "There seems to be a problem."),
                    ]),
            section("Conjunctions with the subjunctive", "Les conjonctions suivies du subjonctif",
                    "« Pour que » (so that), « avant que » (before), « à condition que » (provided that), « sans que » (without), and « jusqu'à "
                    "ce que » (until) take the subjunctive. « Après que » takes the indicative in careful French, though many people use the "
                    "subjunctive.",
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
        "Structure a point of view with connectors.",
        "Structurer un point de vue avec des connecteurs.",
        "Connectors show where an argument is going. « D'abord » and « ensuite » put points in order, and « de plus » adds one. "
        "« En revanche » and « par contre » (more casual) contrast, and « par conséquent » or « donc » gives the result. "
        "« Certes… mais » grants a point before answering it. Take care with « d'une part… d'autre part »: it sets out two "
        "points, which needn't clash ('for one thing, for another'). When two sides do clash ('on the one hand, on the other'), "
        "« d'un côté… de l'autre » is clearer.",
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
            ("Inès", "C'est vrai. Par conséquent, il faudrait améliorer les transports en commun d'abord.", "True. Consequently, public transport would need improving first."),
        ],
        [
            gap("Ce produit est efficace. ___, il est très cher.", "This product works. On the other hand, it's very expensive.", ["En revanche", "De plus", "Donc"], "En revanche",
                "A contrast calls for « en revanche ». « De plus » adds, and « donc » concludes.",
                accept=["Par contre", "Cependant", "Toutefois", "Néanmoins", "D'un autre côté"]),
            gap("D'une part, c'est rapide ; d'___ part, c'est simple.", "For one thing it's fast; for another, it's simple.", ["autre", "une autre", "l'autre"], "autre",
                "The pair is fixed: « d'une part… d'autre part », with no article."),
            gap("Il a menti. ___, je ne lui fais plus confiance.", "He lied. Consequently, I no longer trust him.", ["Par conséquent", "Pourtant", "D'ailleurs"], "Par conséquent",
                "Losing trust is the result of the lie: « par conséquent ». « Pourtant » (yet) contradicts, and « d'ailleurs » (besides) "
                "adds a remark.",
                accept=["En conséquence", "Donc", "Du coup", "De ce fait", "Alors"]),
            gap("___, c'est utile, mais c'est trop compliqué.", "Admittedly it's useful, but it's too complicated.", ["Certes", "Bref", "Ainsi"], "Certes",
                "« Certes… mais » grants a point before objecting. « Bref » (in short) sums up, and « ainsi » (thus) gives a result.",
                accept=["Bien sûr"]),
            reply("Tu es pour ou contre les centres-villes sans voitures ?", "Are you for or against car-free city centres?",
                  ["Plutôt pour. En revanche, il faudrait plus de bus.", "Plutôt pour. Par conséquent, je suis contre.",
                   "Plutôt pour. De plus, je ne suis pas d'accord."], "Plutôt pour. En revanche, il faudrait plus de bus.",
                  "Mostly for. On the other hand, we'd need more buses.", "« En revanche » brings in a reservation. « Par conséquent » would make being against the result of being for, and « de "
                                                                          "plus » adds a point on the same side."),
            build("De plus, il faut tenir compte du temps de trajet.", "What's more, we need to take travel time into account.", extra=["que"],
                  why="With no subject named, « il faut » takes an infinitive: « il faut tenir compte de ». « Il faut que » would "
                      "need a subject and a verb."),
            build("Bref, les avantages l'emportent sur les inconvénients.", "In short, the advantages outweigh the drawbacks.", extra=["avant"],
                  why="« L'emporter sur » means to outweigh or to win over something."),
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
        "Talk about what you should have done with the past conditional.",
        "Parler de ce qu'on aurait dû faire avec le conditionnel passé.",
        "The past conditional is « avoir » or « être » in the conditional and a past participle: « j'aurais aimé », « je serais "
        "venu ». For 'should have' and 'could have', the past goes on « devoir » or « pouvoir », and the second verb stays in the "
        "infinitive: « j'aurais dû t'écouter » (I should have listened to you), « tu aurais pu me prévenir » (you could have warned "
        "me). With « si », the plus-que-parfait goes after « si » and the conditional in the other half: « si j'avais su, je serais "
        "venu ».",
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
                "Regret: past conditional of « devoir », j'aurais dû. « J'avais dû partir » would mean I'd had to leave."),
            gap("Si tu m'avais appelé, je ___ venu.", "If you'd called me, I would have come.", ["serais", "aurais", "étais"], "serais",
                "« Venir » takes « être », so its past conditional is « je serais venu ». « J'étais venu » is the plus-que-parfait, 'had come'."),
            gap("Si j'___ su, je ne serais pas venu.", "If I'd known, I wouldn't have come.", ["avais", "aurais", "ai"], "avais",
                "After « si », use the plus-que-parfait: « si j'avais su ». The conditional goes in the other half, never after this « si »."),
            gap("Vous ___ pu nous le dire !", "You could have told us!", ["auriez", "aviez", "aurez"], "auriez",
                "The reproach needs the past conditional: « vous auriez pu ». « Vous aviez pu » would say that you had managed to, and "
                "« vous aurez pu » is the futur antérieur."),
            reply("On a raté le train.", "We missed the train.",
                  ["On aurait dû partir plus tôt.", "On devrait avoir parti plus tôt.", "On aura dû partir plus tôt."], "On aurait dû partir plus tôt.",
                  "We should have left earlier.", "The past goes on « devoir », then comes the infinitive: « on aurait dû partir ». « Devrait avoir parti » copies the English "
                                                  "word for word, and « aura dû » isn't a conditional."),
            build("Tu aurais pu me prévenir !", "You could have warned me!", extra=["avais"],
                  why="'Could have warned' is « aurais pu prévenir »: the past conditional of « pouvoir », then the infinitive."),
            build("Je regrette de ne pas avoir appris le piano.", "I regret not having learned the piano.", extra=["que"],
                  why="With one subject, « regretter de » takes an infinitive, here in the past: « avoir appris ». « Ne pas » "
                      "usually stays together in front of it."),
            translate("I should have listened to you.", "J'aurais dû t'écouter.", accept=["J'aurais dû vous écouter."],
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
        "b2-reported", "Report what someone said", "Rapporter des paroles",
        "Use reported speech and shift the tenses.",
        "Employer le discours indirect et la concordance des temps.",
        "English can drop 'that' ('he says he's tired'), but French always keeps « que »: « il dit qu'il est fatigué ». After a verb "
        "in the past, such as « il a dit » or « elle expliquait », the tense moves back: present → imparfait, passé composé → "
        "plus-que-parfait, futur → conditionnel. A yes or no question is reported with « si », and other questions keep their "
        "question word: « il m'a demandé où j'habitais ». « Qu'est-ce que » becomes « ce que ». If something is still true, people "
        "often keep the present: « il m'a dit qu'il est végétarien ».",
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
                "'She would be late' is a future seen from the past, so the conditional: « serait ». « Sera » is 'she will be', and "
                "« était » is 'she was'.",
                accept=["allait être"]),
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
                  why="After « il a annoncé », 'would resign' is the conditional: « démissionnerait ». « Démissionnera » is 'will resign'."),
            translate("She told me she was ill.", "Elle m'a dit qu'elle était malade.",
                      accept=["Elle m'a dit être malade."],
                      why="« Que » is required, and 'was ill' is a state in the past, so the imparfait: « qu'elle était malade »."),
        ],
        more=[
            section("Time words shift too", "Les repères de temps changent aussi",
                    "When reporting from another day: « aujourd'hui » → « ce jour-là », « demain » → « le lendemain », « hier » → « la veille », "
                    "« la semaine prochaine » → « la semaine suivante ».",
                    [
                        ("Il a dit qu'il partirait le lendemain.", "He said he would leave the next day."),
                        ("Elle m'a raconté qu'elle l'avait vu la veille.", "She told me she had seen him the day before."),
                        ("Ils ont promis de revenir la semaine suivante.", "They promised to come back the following week."),
                    ]),
            section("Reporting verbs", "Les verbes introducteurs",
                    "Vary « dire » with verbs that say how someone spoke: « affirmer » (to state), « avouer » (to own up), « reconnaître » (to "
                    "acknowledge), and « se plaindre de » (to complain about). « Prétendre » is a false friend: it means 'to claim'. 'To "
                    "pretend' is « faire semblant ».",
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
        "Say 'although' and 'even so' in several ways.",
        "Dire « bien que » et « quand même » de plusieurs façons.",
        "« Bien que » and « quoique » (although) take the subjunctive: « bien qu'il soit tard ». « Même si » (even if, even though) "
        "takes the indicative. « Malgré » (despite) goes before a noun: « malgré la pluie ». « Avoir beau » and an infinitive says "
        "that an effort changes nothing: « j'ai beau essayer, je n'y arrive pas » (however hard I try, I can't do it). It comes "
        "first, and no « mais » follows. In conversation, « quand même » (anyway, even so) usually goes after the verb: « il pleut, "
        "mais on sort quand même ».",
        "#pourtant #avoir-beau #bien-que chapitre",
        [
            ("Bien qu'il soit tard, je vais finir ce chapitre.", "Although it's late, I'm going to finish this chapter."),
            ("Même s'il pleut, on y va.", "Even if it rains, we're going."),
            ("Malgré la fatigue, elle a continué.", "Despite her tiredness, she carried on."),
            ("J'ai beau lui expliquer, il ne comprend pas.", "However much I explain it to him, he doesn't understand."),
            ("Il est riche, et pourtant il compte chaque centime.", "He's rich, and yet he counts every penny."),
            ("C'était difficile, mais on a réussi quand même.", "It was difficult, but we managed anyway."),
        ],
        [
            ("Sonia", "Tu as vu le film dont tout le monde parle ?", "Have you seen the film everyone's talking about?"),
            ("Yves", "Oui. Bien qu'il soit un peu long, je l'ai trouvé génial.", "Yes. Although it's a bit long, I thought it was brilliant."),
            ("Sonia", "Moi, j'ai beau essayer, je ne supporte pas les films de trois heures.", "However hard I try, I can't stand three-hour films."),
            ("Yves", "Va le voir quand même, tu ne le regretteras pas.", "Go and see it anyway, you won't regret it."),
        ],
        [
            gap("Bien qu'il ___ malade, il est venu.", "Although he's ill, he came.", ["soit", "est", "était"], "soit",
                "« Bien que » always takes the subjunctive, even for a plain fact: « bien qu'il soit ». « Est » and « était » are indicative."),
            gap("Même si tu ___ raison, ne crie pas.", "Even if you're right, don't shout.", ["as", "aies", "auras"], "as",
                "« Même si » takes the indicative, unlike « bien que ». « Aies » is the subjunctive, and « si » isn't followed by the future "
                "here."),
            gap("___ la pluie, le match a eu lieu.", "Despite the rain, the match went ahead.", ["Malgré", "Bien que", "Même si"], "Malgré",
                "Before a noun, use « malgré ». « Bien que » and « même si » need a verb after them.",
                accept=["En dépit de"]),
            gap("J'ai ___ chercher, je ne trouve pas mes clés.", "However hard I look, I can't find my keys.", ["beau", "bien", "bon"], "beau",
                "« Avoir beau » and an infinitive means however much you do something. « Bien » and « bon » don't work in this pattern."),
            reply("Il fait froid, on reste à la maison ?", "It's cold, shall we stay at home?",
                  ["Non, sortons quand même !", "Non, sortons malgré.", "Non, bien que sortons."], "Non, sortons quand même !",
                  "No, let's go out anyway!", "« Quand même » works on its own at the end of a sentence. « Malgré » needs a noun, and « bien que » a verb in the subjunctive."),
            build("J'ai beau lui expliquer, il ne comprend pas.", "However much I explain it to him, he doesn't understand.", extra=["bien"],
                  why="« Avoir beau » and an infinitive comes first, and the pronoun « lui » goes before the infinitive."),
            build("Malgré la fatigue, elle a continué.", "Despite her tiredness, she carried on.", extra=["que"],
                  why="« Malgré » is followed directly by a noun, with no « que »."),
            translate("Even if it rains, we're going.", "Même s'il pleut, on y va.", accept=["Même s'il pleut, nous y allons.",
                              "On y va même s'il pleut.", "Nous y allons même s'il pleut."],
                      why="« Même si » takes the indicative, and « si » becomes « s' » before « il »."),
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
        "A deal depends on conditions. « Si » and the present make a firm offer: « si vous prenez les deux, je vous fais une "
        "remise ». « Si » and the imparfait make a softer one: « si vous preniez les deux, je pourrais baisser le prix ». « À "
        "condition que » (provided that) takes the subjunctive; if the subject stays the same, use « à condition de » and an "
        "infinitive. « Je suis prêt à » (I'm willing to) shows you can move, « c'est mon dernier prix » says you won't, and « couper "
        "la poire en deux » is to split the difference.",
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
                "« À condition que » takes the subjunctive: « que vous payiez », with an extra i. « Payez » is the present, and « paierez » "
                "the future.",
                accept=["régliez"]),
            gap("Je suis ___ à faire un effort.", "I'm willing to make an effort.", ["prêt", "près", "content"], "prêt",
                "« Être prêt à » means to be ready or willing to. « Près » (near) sounds similar but goes with « de », and so does « content ».",
                accept=["disposé", "prête", "disposée"]),
            gap("On pourrait couper la ___ en deux.", "We could split the difference.", ["poire", "pomme", "part"], "poire",
                "In French you cut the pear in two: « couper la poire en deux »."),
            reply("Quatre cents euros, c'est mon dernier prix.", "Four hundred euros is my final price.",
                  ["Bon, marché conclu.", "Bon, marché couvert.", "Bon, je fais le marché."], "Bon, marché conclu.",
                  "All right, it's a deal.", "« Marché conclu » closes a deal. « Un marché couvert » is an indoor market, and "
                                             "« faire le marché » is to go food shopping."),
            build("Qu'est-ce que vous proposez ?", "What do you propose?", extra=["quoi"],
                  why="At the start of a question, 'what' is « qu'est-ce que », and the subject and verb keep their usual order."),
            build("Si vous prenez les deux, je vous fais une remise.", "If you take both, I'll give you a discount.", extra=["prendrez"],
                  why="After « si », use the present, never the future, even though the sale is still to come."),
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
                        ("Serait-il possible de travailler un jour par semaine à distance ?", "Would it be possible to work remotely one day a week?"),
                        ("J'accepte le poste, à condition de pouvoir faire du télétravail.", "I'll take the job, provided I can work from home."),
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
            ("Directrice", "Bonjour à tous. Faisons d'abord le point sur le lancement.", "Hello everyone. Let's first review the launch."),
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
                  ["Oui, juste une précision sur les délais.", "Oui, passons au point suivant.", "Oui, à l'ordre du jour."], "Oui, juste une précision sur les délais.",
                  "Yes, just a clarification on the deadlines.", "« Juste une précision » brings in a question. « Passons au point suivant » moves on without one, and « à l'ordre du jour » "
                                                                 "(on the agenda) doesn't answer."),
            build("Si je peux me permettre, j'aimerais ajouter quelque chose.", "If I may, I'd like to add something.", extra=["permis"],
                  why="« Se permettre » is a pronominal verb, and after « je peux » it stays in the infinitive: « me permettre »."),
            build("Passons au point suivant.", "Let's move on to the next item.", extra=["à le"],
                  why="« Passer à » is to move on to, and « à » and the article « le » merge into « au »."),
            translate("Who's taking care of it?", "Qui s'en occupe ?",
                      accept=["Qui s'en charge ?", "Qui est-ce qui s'en occupe ?", "Qui s'occupe de ça ?",
                              "Qui est-ce qui s'en charge ?", "Qui se charge de ça ?"],
                      why="« S'occuper de » is to take care of. « En » stands for « de » and the thing: « qui s'en occupe ? »"),
        ],
        more=[
            section("Video calls", "Les visioconférences",
                    "Remote meetings have phrases of their own: « vous m'entendez ? » (can you hear me?), « ton micro est coupé » (you're on "
                    "mute), and « je partage mon écran » (I'm sharing my screen). In Québec, you'll also hear « tu es en sourdine ».",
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
                        ("Je vous envoie le compte rendu cet après-midi.", "I'll send you the minutes this afternoon."),
                        ("Merci à tous pour votre participation.", "Thank you all for taking part."),
                    ]),
        ],
    ),
    lesson(
        "b2-hedge", "Soften what you say", "Nuancer ses propos",
        "Hedge, soften, and avoid sounding blunt.",
        "Nuancer, adoucir et éviter d'être brusque.",
        "To soften an opinion, use the conditional (« je dirais que »), a small word (« un peu », « plutôt », « assez »), or an "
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
                "The conditional « je dirais » softens an opinion: 'I'd say'. « Je dis » states it flatly, and « je dirai » is 'I will say'."),
            gap("Si je ne me ___ pas, il est déjà parti.", "If I'm not mistaken, he's already left.", ["trompe", "trompais", "trompé"], "trompe",
                "The set phrase is in the present: « si je ne me trompe pas ». « Trompais » is the imparfait, and « trompé » can't stand alone."),
            gap("Le film n'était pas ___ : je me suis ennuyé.", "The film wasn't great: I was bored.", ["terrible", "terriblement", "horrible"], "terrible",
                "« Pas terrible » is not very good. « Pas horrible » would say it wasn't that bad, and « terriblement » is an adverb.",
                accept=["génial", "super", "fameux", "top", "formidable", "extraordinaire"]),
            reply("Dis-moi gentiment : tu trouves mon idée bonne ?", "Tell me gently: do you think my idea is good?",
                  ["Elle n'est pas mal, mais on pourrait l'améliorer.", "Elle est nulle.", "Franchement, c'est n'importe quoi."], "Elle n'est pas mal, mais on pourrait l'améliorer.",
                  "It's not bad, but we could improve it.", "« Pas mal, mais » praises first and then suggests. « Nulle » (rubbish) and « n'importe quoi » (nonsense) are blunt."),
            build("Il me semble que ce n'est pas la bonne date.", "I think that might not be the right date.", extra=["semblez"],
                  why="« Il me semble que » (I think) is impersonal: the verb always goes with « il »."),
            build("Ce n'est pas mal du tout.", "It's not bad at all.", extra=["terrible"],
                  why="« Du tout » after « pas mal » makes the praise stronger. « Pas terrible du tout » would mean not good at all.",
                  accept=["Ce n'est pas du tout mal."]),
            translate("It's not great.", "Ce n'est pas terrible.",
                      accept=["C'est pas terrible.", "Ce n'est pas génial.", "C'est pas génial.", "Ce n'est pas super.", "C'est pas super.",
                              "Ce n'est pas fameux.", "C'est pas fameux.", "Ce n'est pas top.", "C'est pas top."],
                      why="« Pas terrible » is the everyday way to say that something isn't very good."),
        ],
        more=[
            section("Softening requests", "Adoucir une demande",
                    "The conditional and the imparfait make a request gentle: « est-ce que ce serait possible de… ? », « ça t'ennuierait de… ? » "
                    "(would you mind…?), and « je me demandais si… » (I was wondering if…).",
                    [
                        ("Je me demandais si tu pouvais m'aider.", "I was wondering if you could help me."),
                        ("Est-ce que ce serait possible de décaler la réunion ?", "Would it be possible to move the meeting?"),
                        ("Ça t'ennuierait de baisser un peu la musique ?", "Would you mind turning the music down a bit?"),
                        ("Je ne voudrais pas vous déranger, mais…", "I don't want to disturb you, but…"),
                    ]),
            section("Approximation", "L'approximation",
                    "« Environ » and « à peu près » mean 'about', and « vers » is 'around' for a time. The ending « -aine » "
                    "usually makes a round number vague: « une vingtaine de » (about twenty), « une centaine de » (about a "
                    "hundred). « Une bonne heure » is a little over an hour.",
                    [
                        ("Il y avait une vingtaine de personnes.", "There were about twenty people."),
                        ("Ça coûte à peu près cent euros.", "It costs roughly a hundred euros."),
                        ("J'arrive vers huit heures.", "I'll arrive around eight."),
                        ("Ça fait une bonne heure que j'attends.", "I've been waiting a good hour."),
                    ]),
        ],
    ),
    lesson(
        "c1-emphasis", "Add emphasis", "Mettre en relief",
        "Highlight what matters with cleft sentences and dislocation.",
        "Mettre en valeur l'essentiel avec les tournures emphatiques.",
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
            build("C'est demain que je pars.", "It's tomorrow I'm leaving.", extra=["qui"],
                  why="« Demain » isn't the subject, so it's « c'est… que »."),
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
                        ("Il est carrément parti sans payer.", "He actually left without paying."),
                        ("Je suis tellement content !", "I'm so happy!"),
                        ("C'est absolument hors de question.", "It's absolutely out of the question."),
                    ]),
        ],
    ),
    lesson(
        "b2-casual", "Speak casually", "Parler de façon décontractée",
        "Understand and use relaxed everyday spoken French.",
        "Comprendre et employer le français parlé de tous les jours.",
        "In relaxed speech, the « ne » of a negative is dropped (« je sais pas »), « tu » shrinks before a vowel (« t'as vu ? »), "
        "« il y a » becomes « y a », and « on » replaces « nous ». Small words such as « bon », « ben », « quoi », and « genre » "
        "fill the gaps. Some everyday words are casual too: « un truc » (a thing), « bosser » (to work), « un boulot » (a job), "
        "« sympa » (nice). Use all this with friends, and leave it out of a job interview or a letter.",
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
            ("Max", "Ben, on se retrouve au bar après ?", "Well, shall we meet at the bar afterwards?"),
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
                accept=["travailler", "au travail", "au boulot", "au taf"]),
            reply("Tu viens ce soir ?", "Are you coming tonight?",
                  ["Ouais, carrément !", "Ce serait avec grand plaisir, Monsieur.", "Je vous en prie."], "Ouais, carrément !",
                  "Yeah, definitely!", "A friend says « tu », so a casual answer fits. « Avec grand plaisir, Monsieur » is far too formal here, and « je vous en "
                                       "prie » is 'you're welcome'."),
            build("T'inquiète, ça va aller.", "Don't worry, it'll be fine.", extra=["inquiètes"],
                  why="« T'inquiète » is short for « ne t'inquiète pas ». The tu form of a command in -er has no s."),
            build("Il est sympa, ton pote.", "Your mate's nice.", extra=["ta"],
                  why="« Pote » is a friend, and masculine here, so « ton pote ». It comes last, after « il » has stood for it."),
            translate("What's this thing?", "C'est quoi, ce truc ?", accept=["C'est quoi ce truc ?", "Qu'est-ce que c'est, ce truc ?",
                                                                             "Qu'est-ce que c'est que ce truc ?", "C'est quoi, ce machin ?",
                                                                             "Qu'est-ce que c'est que ce machin ?", "C'est quoi, cette chose ?"],
                      why="« C'est quoi » is the casual form of « qu'est-ce que c'est », and the thing itself comes last."),
        ],
        more=[
            section("Fillers", "Les petits mots de l'oral",
                    "Small words carry the tone: « bon » (right), « ben » (well), « quoi » at the end (you know), « genre » (like), and « en "
                    "fait » (actually).",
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
        "Tell a short, lively story that keeps people listening.",
        "Raconter une histoire courte et vivante qui tient en haleine.",
        "Open with a hook: « figure-toi que » (believe it or not) or « il m'est arrivé un truc incroyable » (something incredible "
        "happened to me). Set the scene in the imparfait, then switch to the present for the big moment: « et là, je vois… ». « Et "
        "là » (and then) tells the listener that something is coming. Close with « bref » (anyway) or « morale de l'histoire » "
        "(moral of the story).",
        "arriver histoire incroyable soudain",
        [
            ("Figure-toi que j'ai croisé mon ancien prof hier.", "Believe it or not, I ran into my old teacher yesterday."),
            ("Il m'est arrivé un truc incroyable.", "Something incredible happened to me."),
            ("Et là, qui je vois ? Mon patron !", "And then who do I see? My boss!"),
            ("Je te raconte pas la tête qu'il a faite.", "You should have seen his face."),
            ("Bref, je suis rentré à pied.", "Anyway, I walked home."),
            ("Morale de l'histoire : toujours vérifier l'heure du train.", "Moral of the story: always check the train time."),
        ],
        [
            ("Clara", "Il m'est arrivé un truc dingue ce matin.", "Something crazy happened to me this morning."),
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
                "« Et là » announces the big moment of a story. « Avant » is before, and « quand » would need another verb to finish the "
                "sentence.",
                accept=["puis", "alors", "ensuite"]),
            reply("Il m'est arrivé un truc incroyable.", "Something incredible happened to me.",
                  ["Raconte !", "Morale de l'histoire ?", "Je t'en prie."], "Raconte !",
                  "Tell me!", "« Raconte ! » asks for the story. « Morale de l'histoire » comes at the end of one, and « je t'en prie » is 'you're welcome'."),
            build("Il m'est arrivé un truc incroyable.", "Something incredible happened to me.", extra=["passé"],
                  why="« Arriver » takes « être »: « il m'est arrivé ». With « se passer », it would be « il s'est passé »."),
            build("Bref, je suis rentré à pied.", "Anyway, I walked home.", extra=["ai"],
                  why="« Rentrer » takes « être » here: « je suis rentré ». « À pied » is on foot."),
            translate("Tell me!", "Raconte !", accept=["Racontez !", "Raconte-moi !", "Racontez-moi !", "Vas-y, raconte !", "Dis-moi !", "Dites-moi !",
                                                       "Raconte-moi ça !", "Dis-le-moi !", "Dites-le-moi !"],
                      why="« Raconter » is to tell a story, and on its own it's enough: « raconte ! »"),
        ],
        more=[
            section("The narrative present", "Le présent de narration",
                    "Start in the past, then tell the key moment in the present, as if it were happening now. « Soudain » (suddenly) often marks "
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
        "Recognise the passé simple and other tenses of written narrative.",
        "Reconnaître le passé simple et les autres temps du récit écrit.",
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
                "A sudden event in a written story takes the passé simple. « Entendait » would describe something going on, and « entendra » "
                "is the future."),
            gap("Elle ___ la lettre et pleura.", "She read the letter and cried. (literary)", ["lut", "lisa", "lisait"], "lut",
                "The passé simple of « lire » is « lut ». « Lisa » treats it as an -er verb, and « lisait » is the imparfait, 'was reading'."),
            gap("Ils ___ heureux et eurent beaucoup d'enfants.", "They lived happily and had many children.", ["vécurent", "vivèrent", "vivaient"], "vécurent",
                "The passé simple of « vivre » is irregular: « ils vécurent ». This is how fairy tales end. « Vivèrent » doesn't exist, and "
                "« vivaient » is the imparfait.",
                accept=["furent"]),
            gap("Napoléon ___ en 1769.", "Napoleon was born in 1769. (literary)", ["naquit", "naissa", "naquis"], "naquit",
                "« Naître » is irregular: « il naquit ». « Naquis » goes with « je » or « tu », and « naissa » doesn't exist."),
            reply("« Il vint, il vit, il vainquit. » C'est quel temps ?", "'He came, he saw, he conquered.' Which tense is it?",
                  ["Le passé simple.", "L'imparfait.", "Le futur."], "Le passé simple.",
                  "The passé simple.", "« Vint », « vit », and « vainquit » are the passé simple of « venir », « voir », and « vaincre »."),
            build("Ils partirent à l'aube.", "They left at dawn.", extra=["partaient"],
                  why="« Partirent » is the passé simple, 'they left'. « Partaient » is the imparfait, 'they were leaving'."),
            build("Il ouvrit la porte et sortit sans un mot.", "He opened the door and went out without a word.", extra=["ouvert"],
                  why="« Ouvrit » and « sortit » are the passé simple of « ouvrir » and « sortir ». « Ouvert » is a participle and would need « a »."),
            translate("She was the first.", "Elle fut la première.", accept=["Elle a été la première.", "Elle était la première.",
                                                                             "C'était la première."],
                      why="« Elle fut » is the passé simple of « être ». In conversation, you'd say « elle a été »."),
        ],
        more=[
            section("Forms that look alike", "Les formes trompeuses",
                    "Watch out: « il fit » (he did, from faire) and « il fut » (he was, from être); « il vit » can be 'he lives' (present of vivre) or "
                    "'he saw' (passé simple of voir).",
                    [
                        ("Il fit un long voyage.", "He made a long journey."),
                        ("Ce fut une erreur.", "It was a mistake."),
                        ("Il vit à Paris.", "He lives in Paris. (present of vivre)"),
                        ("Il vit la mer pour la première fois.", "He saw the sea for the first time. (passé simple of voir)"),
                    ]),
            section("The imperfect subjunctive", "Le subjonctif imparfait",
                    "Older books also use the imperfect subjunctive: « qu'il fût », « qu'il eût ». The circumflex tells it from « il fut » and "
                    "« il eut ». Today the present subjunctive does its job, so read « qu'il fût » as « qu'il soit ».",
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
        "auront des dents ». Don't translate the animal, learn the whole picture. Comparisons with « comme » (têtu comme une mule, "
        "muet comme une carpe) are the easiest way to start.",
        "#chat-dans-la-gorge #faim-de-loup #froid-de-canard #chair-de-poule #quand-les-poules-auront-des-dents #memoire-d-elephant "
        "#poisson-dans-l-eau #tetu-comme-une-mule #quand-on-parle-du-loup #poule-mouillee",
        [
            ("J'ai un chat dans la gorge.", "I've got a frog in my throat."),
            ("Il fait un froid de canard ce matin.", "It's freezing cold this morning."),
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
                  ["Quand les poules auront des dents !", "Comme un poisson dans l'eau !", "Avec une mémoire d'éléphant !"],
                  "Quand les poules auront des dents !", "When pigs fly!", "« Quand les poules auront des dents » means 'never'. The other two say that someone is at ease and has a good memory."),
            build("Cette chanson me donne la chair de poule.", "This song gives me goosebumps.", extra=["peau"],
                  why="« La chair de poule » is hen's flesh. English has goosebumps."),
            build("Il n'y a pas un chat dans la rue.", "There isn't a soul in the street.", extra=["chien"],
                  why="« Pas un chat » means 'not a soul'. A dog isn't used here."),
            translate("I'm starving.", "J'ai une faim de loup.", accept=["J'ai une faim de loup !", "Je meurs de faim.", "Je crève de faim.",
                                                                         "Je suis affamé.", "Je suis affamée.", "Je suis mort de faim.",
                                                                         "Je suis morte de faim.", "J'ai la dalle.",
                                                                         "J'ai les crocs."],
                      why="« Une faim de loup » is a wolf's hunger. « Je meurs de faim » says the same."),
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
        "b2-sound-native", "Sound like a native", "Parler comme un natif",
        "Drop the textbook phrasing and use the set phrases people actually say.",
        "Laisser de côté les tournures de manuel et employer les expressions qu'on entend vraiment.",
        "Textbook French is correct, but in conversation people often use set phrases instead: « je suis crevé » (I'm worn out), "
        "« ça me dit quelque chose » (that rings a bell), « ce n'est pas ma tasse de thé » (not my cup of tea). "
        "Most are « familier »: fine with friends and colleagues, not in a formal letter.",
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
                "The idiom is the same as in English, tea included."),
            gap("Tu arrives à ___, j'avais besoin d'aide.", "You've come at just the right moment, I needed help.", ["pic", "coup", "moment"], "pic",
                "« Tomber à pic » or « arriver à pic » is to come at the perfect moment.",
                accept=["point"]),
            gap("En allant à la banque, j'ai fait d'une pierre deux ___.", "Going to the bank, I killed two birds with one stone.", ["coups", "oiseaux", "fois"], "coups",
                "In French you hit twice with one stone, no birds needed."),
            reply("Pourquoi tu fais la tête ?", "Why are you sulking?",
                  ["Je ne fais pas la tête, je suis juste fatigué.", "Parce que j'ai la pêche.", "Parce que tu tombes à pic."],
                  "Je ne fais pas la tête, je suis juste fatigué.", "I'm not sulking, I'm just tired.", "« Faire la tête » is to sulk. « Avoir la pêche » is to feel great, and « tomber à pic » is to come at the right moment: "
                                                                                                        "neither is a reason to sulk."),
            reply("Tu veux venir au match de foot ?", "Do you want to come to the football match?",
                  ["Merci, mais ce n'est pas trop ma tasse de thé.", "Merci, mais on a passé l'éponge.", "Merci, mais je me creuse la tête."],
                  "Merci, mais ce n'est pas trop ma tasse de thé.", "Thanks, but it's not really my cup of tea.", "« Ce n'est pas trop ma tasse de thé » turns something down politely. « Passer l'éponge » is to forgive and forget, and « se "
                                                                                                                  "creuser la tête » is to rack your brains."),
            build("On a parlé de la pluie et du beau temps.", "We made small talk.", extra=["soleil"],
                  why="Small talk is « parler de la pluie et du beau temps », rain and fine weather."),
            build("Allez, on passe l'éponge.", "Come on, let's let bygones be bygones.", extra=["serviette"],
                  why="« Passer l'éponge » is to wipe the slate clean, with a sponge."),
            translate("That rings a bell.", "Ça me dit quelque chose.", accept=["Ça me dit quelque chose !", "Ça me rappelle quelque chose."],
                      why="« Ça me dit quelque chose » is said of a name, a face, or a place that seems familiar."),
        ],
        more=[
            section("Food and colour idioms", "Les expressions gourmandes et colorées",
                    "Many everyday idioms use food or colours: « raconter des salades » (to tell fibs), « en faire tout un fromage » (to make a "
                    "fuss), « couper la poire en deux » (to meet halfway), « voir la vie en rose » (to see the bright side), « broyer du noir » "
                    "(to feel down), and « passer une nuit blanche » (not to sleep at all).",
                    [
                        ("C'est juste une tache, n'en fais pas tout un fromage.", "It's just a stain, don't make a fuss about it."),
                        ("Tu veux 100 euros, moi 60 : coupons la poire en deux.", "You want 100 euros, I want 60: let's meet halfway."),
                        ("J'ai passé une nuit blanche à réviser.", "I stayed up all night revising."),
                        ("Arrête de broyer du noir, sortons un peu.", "Stop moping, let's go out."),
                    ]),
            section("Small words that make it flow", "Les petits mots qui lient la phrase",
                    "Short phrases link one idea to the next: « en effet » (indeed), « peu à peu » (little by little), « à la fois » (both, at "
                    "once), « au fond » (deep down), and « du coup » (so, as a result; casual). One or two in a conversation are plenty.",
                    [
                        ("Il est à la fois drôle et intelligent.", "He's both funny and clever."),
                        ("Au fond, elle a raison.", "Deep down, she's right."),
                        ("Peu à peu, j'ai compris ses blagues.", "Little by little, I understood his jokes."),
                        ("Il pleuvait, du coup on est restés à la maison.", "It was raining, so we stayed home."),
                    ]),
        ],
    ),
    lesson(
        "c1-idioms", "Everyday idioms", "Les expressions imagées",
        "Understand and use idioms that native speakers use daily.",
        "Comprendre et employer les expressions imagées du quotidien.",
        "The words of an idiom don't add up to its meaning: « poser un lapin » is literally 'to put down a rabbit', and it means 'to "
        "stand someone up'. Learn each one inside a sentence, together with its register. The ones here are « courant » or "
        "« familier », fine in conversation but out of place in a formal letter.",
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
                "« Coûter les yeux de la tête » is to cost a fortune: the eyes out of your head, not an arm and a leg."),
            gap("Il m'a posé un ___ : il n'est jamais venu.", "He stood me up: he never came.", ["lapin", "chat", "poisson"], "lapin",
                "« Poser un lapin à quelqu'un » is not to turn up for a meeting or a date. Only the rabbit is used."),
            gap("Arrête de tourner autour du ___ et dis-moi la vérité.", "Stop beating about the bush and tell me the truth.", ["pot", "bol", "vase"], "pot",
                "« Tourner autour du pot » is to avoid saying something directly. In French you go round the pot, not the bush."),
            gap("Ne t'en fais pas, ce n'est pas la mer à ___.", "Don't worry, it's not that hard.", ["boire", "voir", "traverser"], "boire",
                "« Ce n'est pas la mer à boire » means it isn't such a hard thing to do. The impossible task would be to drink the sea, not "
                "to cross it."),
            reply("Tu es de mauvaise humeur, ce matin !", "You're in a bad mood this morning!",
                  ["Je me suis levé du pied gauche.", "J'ai la pêche.", "C'est du gâteau."], "Je me suis levé du pied gauche.",
                  "I got out of bed on the wrong side.", "Getting up on the left foot explains a bad mood. « J'ai la pêche » (I feel great) says the opposite, and « c'est du "
                                                         "gâteau » is 'it's easy'."),
            build("On n'est pas sortis de l'auberge.", "We're not out of the woods yet.", extra=["maison"],
                  why="« Ne pas être sorti de l'auberge » means the trouble isn't over: you haven't got out of the inn yet."),
            build("Elle a le cafard.", "She's feeling down.", extra=["chat"],
                  why="« Le cafard » is a cockroach, and « avoir le cafard » is to feel down."),
            translate("He stood me up.", "Il m'a posé un lapin.",
                      accept=["Il m'a fait faux bond."],
                      why="« Poser un lapin à quelqu'un »: the person goes before the verb as « m' »."),
        ],
        more=[
            section("Body idioms", "Les expressions avec le corps",
                    "French has a rich set of body idioms: « avoir le bras long » (to have connections), « mettre les pieds dans le plat » (to put your foot in it), "
                    "« coûter un bras » (to cost a fortune), « avoir un poil dans la main » (to be lazy).",
                    [
                        ("Il a le bras long, il connaît tout le monde.", "He has friends in high places; he knows everyone."),
                        ("J'ai mis les pieds dans le plat en parlant de son ex.", "I put my foot in it by mentioning his ex."),
                        ("Il a un poil dans la main.", "He's bone idle."),
                        ("Je n'en crois pas mes yeux.", "I can't believe my eyes."),
                    ]),
            section("Food idioms", "Les expressions avec la nourriture",
                    "Food idioms are everywhere: « raconter des salades » (to tell tall tales), « avoir la pêche » (to be full of beans), "
                    "« c'est du gâteau » (it's a piece of cake), « tomber dans les pommes » (to faint).",
                    [
                        ("Arrête de raconter des salades.", "Stop telling stories."),
                        ("J'ai la pêche ce matin !", "I'm full of energy this morning!"),
                        ("L'examen ? C'était du gâteau.", "The exam? It was a piece of cake."),
                        ("Il a eu tellement chaud qu'il est tombé dans les pommes.", "He got so hot he fainted."),
                    ]),
        ],
    ),
    lesson(
        "b2-news", "Follow and discuss the news", "Suivre et commenter l'actualité",
        "Understand how the news reports facts, rumours, and sources, and talk about it.",
        "Comprendre comment les médias présentent faits, rumeurs et sources, et en parler.",
        "In French news, the conditional marks what isn't confirmed. Don't read it as 'would': « le suspect aurait quitté le pays » "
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
            ("Karim", "Tu as entendu ? Il y aurait une grève des trains la semaine prochaine.", "Did you hear? There's supposed to be a train strike next week."),
            ("Sophie", "C'est confirmé ? D'après ce que j'ai lu, ce n'est qu'une rumeur.", "Is that confirmed? From what I read, it's only a rumour."),
            ("Karim", "Le syndicat l'a annoncé hier soir, selon le journal.", "The union announced it last night, according to the paper."),
            ("Sophie", "Bon, il va falloir que je trouve une autre solution pour lundi.", "Right, I'll have to find another way of getting there on Monday."),
        ],
        [
            gap("Selon nos sources, le ministre ___ actuellement à l'étranger.", "According to our sources, the minister is reportedly abroad at the moment.", ["serait", "est", "sera"], "serait",
                "'Reportedly' is the conditional in French news: « serait ». « Est » would state it as fact, and « sera » is the future.",
                accept=["se trouverait"]),
            gap("___ un témoin, la voiture roulait très vite.", "According to a witness, the car was going very fast.", ["D'après", "Par", "Avec"], "D'après",
                "« D'après » and « selon » give a source. « Par » and « avec » can't introduce one.",
                accept=["Selon"]),
            gap("L'accident ___ fait trois blessés.", "The accident reportedly left three people injured.", ["aurait", "a", "avait"], "aurait",
                "'Reportedly', about the past, is the past conditional in French news: « aurait fait ». « A fait » presents it as confirmed, "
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
                              "Il paraît que le ministre a démissionné.", "Il paraît que la ministre a démissionné."],
                      why="The past conditional, « aurait démissionné », says it hasn't been confirmed."),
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
                    "surpris que » (I'm not surprised that). Both usually take the subjunctive. Fake news is « une fausse "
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
                "After « dès » a formal letter uses a noun: « dès réception de », with no article. « Recevoir » is a verb, and « reçu » a "
                "participle or a receipt."),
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
                              "En cas d'incendie, évacuez l'immeuble.", "En cas d'incendie, évacuer l'immeuble."],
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
                  ["Par « Madame, Monsieur, ».", "Par « Cher ami, ».", "Par « Salut, »."], "Par « Madame, Monsieur, ».",
                  "With 'Madame, Monsieur,'.",
                  "« Madame, Monsieur » is the opening for an unknown reader. « Cher ami » is personal, and « salut » is casual."),
            build("Je me permets de vous écrire.", "I am taking the liberty of writing to you.", extra=["autorise"],
                  why="« Se permettre de » opens a letter to someone who isn't expecting it. « Je m'autorise à » would take « à »."),
            build("Vous trouverez ci-joint mon curriculum vitæ.", "Please find my curriculum vitae attached.", extra=["attaché"],
                accept=["Vous trouverez mon curriculum vitæ ci-joint."],
                  why="« Ci-joint » is the set word, and before the noun it can stay the same. « Attaché » copies the English."),
            translate("I look forward to hearing from you.", "Dans l'attente de votre réponse.",
                      accept=["J'attends votre réponse avec intérêt.", "Dans l'attente de vous lire.", "Dans l'attente d'une réponse de votre part.",
                              "J'attends votre réponse avec impatience.", "Au plaisir de vous lire.",
                              "En attendant votre réponse."],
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
                        ("Je souhaiterais mettre mes compétences au service de votre équipe.", "I would like to put my skills to work for your team."),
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
        "Follow casual Québec conversation: questions with tu, là, pis, faque, and everyday familiar words.",
        "Suivre une conversation familière au Québec : les questions en tu, là, pis, faque et les mots courants du registre familier.",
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
                accept=["puis", "et puis", "ensuite"]),
            gap("J'ai pas aimé ça ___.", "I didn't like it at all.", ["pantoute", "en masse", "pas pire"], "pantoute",
                "« Pantoute » (pas du tout) is not at all. « En masse » is a lot, and « pas pire » is pretty good.",
                accept=["du tout"]),
            reply("Ton examen, c'était-tu difficile ?", "Was your exam hard?",
                  ["C'était pas pire, je pense que ça a bien été.", "C'était-tu.", "Faque l'examen."],
                  "C'était pas pire, je pense que ça a bien été.", "It was OK, I think it went well.",
                  "« Pas pire » means it went fairly well, and « ça a bien été » is the Québec way of saying it went well. "
                  "« C'était-tu » is only the start of a question, and « faque » needs a full sentence."),
            build("Tu viens-tu avec nous ?", "Are you coming with us?", extra=["est-ce"],
                  why="« -tu » already makes it a question, so « est-ce que » isn't needed."),
            build("Faque on y va ?", "So, shall we go?", extra=["pis"],
                  why="« Faque » is 'so', and draws the conclusion. « Pis » would be 'and'."),
            translate("Are you coming? (casual Québec, with -tu)", "Tu viens-tu ?", accept=["Tu viens tu ?"],
                      why="Add « -tu » after the verb for a casual Québec yes or no question."),
        ],
        more=[
            section("Y for il and lui", "Y pour il et lui",
                    "In fast speech, « il » often sounds like « y », and « lui » after an imperative too: « y fait beau » (il fait beau), "
                    "« dis-y » (dis-lui).",
                    [
                        ("Y fait beau aujourd'hui.", "It's nice out today.", "Standard: il fait beau."),
                        ("Y est où, ton frère ?", "Where's your brother?", "Standard: il est où ?"),
                        ("Dis-y que j'arrive.", "Tell him I'm coming.", "Standard: dis-lui."),
                    ]),
            section("Everyday familiar words", "Des mots familiers de tous les jours",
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
