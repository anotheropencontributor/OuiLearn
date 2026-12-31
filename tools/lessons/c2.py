# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: CC-BY-SA-4.0
#
# Written for OuiLearn and licensed CC BY-SA 4.0, like the decks it goes into (docs/LICENSING.md).

from model import lesson, section, gap, reply, build, translate

LESSONS = [
    lesson(
        "c2-nuance", "Argue with nuance", "Nuancer une argumentation",
        "Concede, qualify, and conclude like a careful writer: force est de constater, il n'en demeure pas moins, quand bien même.",
        "Concéder, nuancer et conclure dans un français soigné : force est de constater, il n'en demeure pas moins, quand bien même.",
        "These phrases belong to careful writing and formal speech: essays, editorials, speeches. In conversation most of them sound stiff. « Force "
        "est de constater que » says the facts leave no choice, and « il n'en demeure pas moins que » keeps your point after a concession. Watch the "
        "verb that follows the others. « Quand bien même » (even if) takes the conditionnel (would do), unlike « même si ». « Si tant est que » (if "
        "indeed) and « pour peu que » (if … at all) take the subjonctif (subjunctive).",
        "constater demeurer #force-est-de-constater #n-en-demeure-pas-moins #si-tant-est-que #quand-bien-meme #toujours-est-il #tant-s-en-faut",
        [
            ("Force est de constater que la réforme n'a pas atteint ses objectifs.", "One has to admit that the reform hasn't met its goals."),
            ("Le projet a ses défauts ; il n'en demeure pas moins qu'il est nécessaire.", "The project has its flaws; the fact remains that it's necessary."),
            ("Quand bien même il aurait raison, la méthode serait inacceptable.", "Even if he were right, the method would be unacceptable."),
            ("Ce compromis, si tant est qu'il soit possible, prendra des mois.", "This compromise, assuming it's possible at all, will take months."),
            ("Le bilan n'est pas mauvais, tant s'en faut.", "The record is far from bad."),
            ("Toujours est-il que personne n'a prévenu les habitants.", "The fact remains that no one warned the residents."),
        ],
        [
            ("Hélène", "On ne peut pas nier que le télétravail a ses avantages.", "No one can deny that working from home has its advantages."),
            ("Antoine", "Certes. Il n'en demeure pas moins qu'il isole les plus jeunes.", "Granted. The fact remains that it isolates the youngest staff."),
            ("Hélène", "Quand bien même ce serait le cas, faudrait-il l'interdire ?", "Even if that were so, should it be banned?"),
            ("Antoine", "Non, mais force est de constater que les règles actuelles ne suffisent pas.", "No, but one has to admit that the current rules aren't enough."),
        ],
        [
            gap("Quand bien même il ___, je ne changerais pas d'avis.", "Even if he insisted, I wouldn't change my mind.",
                ["insisterait", "insiste", "insistait"], "insisterait",
                "« Quand bien même » takes the conditionnel, unlike « même si », which takes the imparfait (past, as in 'if he came') here."),
            gap("Nous accepterons, si tant est que les conditions ___ respectées.", "We'll accept, assuming the conditions are actually met.",
                ["soient", "sont", "seront"], "soient", "« Si tant est que » takes the subjonctif."),
            gap("Pour ___ qu'il fasse beau, la plage sera bondée.", "If the weather's even halfway decent, the beach will be packed.",
                ["peu", "tant", "moins"], "peu",
                "« Pour peu que » sets a small condition and takes the subjonctif. « Tant » and « moins » don't go between « pour » and « que » "
                "here."),
            gap("Il pleuvait ; ___ est-il que le match a eu lieu.", "It was raining; the fact remains that the match went ahead.",
                ["toujours", "encore", "aussi"], "toujours", "« Toujours est-il que » means the fact remains that."),
            reply("Ce candidat n'a aucune expérience.", "This candidate has no experience.",
                  ["Certes, il n'en demeure pas moins qu'il apprend vite.", "Certes, tant s'en faut, il apprend vite et travaille bien.",
                   "Certes, quand bien même il apprend vite."],
                  "Certes, il n'en demeure pas moins qu'il apprend vite.", "True, but the fact remains that he learns fast.",
                  "« Tant s'en faut » means far from it, which makes no sense here, and « quand bien même » needs the conditionnel and a main clause."),
            build("Force est de constater que nous avons échoué.", "One has to admit that we have failed.", extra=["faut"],
                why="« Force est de » has no subject and no article. « Faut » would need « il », and no « de »."),
            build("Le résultat n'est pas parfait, tant s'en faut.", "The result is far from perfect.", extra=["loin"],
                why="« Tant s'en faut » (far from it) strengthens the negative before it. « Loin de là » means the same."),
            translate("Even if he apologised, nothing would change.", "Quand bien même il s'excuserait, rien ne changerait.",
                      accept=["Quand bien même il présenterait ses excuses, rien ne changerait.", "Même s'il s'excusait, rien ne changerait.",
                              "Même s'il présentait ses excuses, rien ne changerait.", "Quand bien même il s'excuserait, cela ne changerait rien.",
                              "Quand bien même il s'excuserait, ça ne changerait rien.", "Même s'il s'excusait, cela ne changerait rien.",
                              "Même s'il s'excusait, ça ne changerait rien."],
                why="« Quand bien même » takes the conditionnel in both halves. With « même si », the first verb is in the "
                    "imparfait: « même s'il s'excusait »."),
        ],
        more=[
            section("Conceding, then holding your ground", "Concéder puis maintenir sa position",
                    "Grant a point with « certes », « sans doute », or « il est vrai que », then come back with « mais », « il "
                    "n'empêche que », « toujours est-il que », or « il n'en demeure pas moins que » (also « il n'en reste pas moins "
                    "que »). « Sans doute » is a false friend: it means probably, or no doubt. 'Without a doubt' is « sans "
                    "aucun doute ».",
                    [
                        ("Certes, le coût est élevé, mais les bénéfices sont durables.", "Admittedly the cost is high, but the benefits are lasting."),
                        ("Il est vrai que l'hiver a été doux ; il n'empêche que les stocks sont bas.", "It's true the winter was mild; all the same, stocks are low."),
                        ("Sans doute a-t-il fait des efforts. Il n'en reste pas moins que le travail est inachevé.",
                         "No doubt he has made an effort. The fact remains that the work is unfinished."),
                    ]),
            section("Conditions with a doubt", "Des conditions qui laissent un doute",
                    "« Si tant est que » (assuming that, if indeed) and « pour peu que » (if … at all, as long as) take the subjonctif and suggest the "
                    "condition is unlikely or small. « À supposer que » also takes the subjonctif. « Quand bien même » (even if) takes the "
                    "conditionnel, and so does the clause that follows.",
                    [
                        ("Pour peu qu'il fasse beau, la plage sera bondée.", "If the weather is at all nice, the beach will be packed."),
                        ("À supposer que le train parte à l'heure, nous arriverons à midi.", "Assuming the train leaves on time, we'll arrive at noon."),
                        ("Quand bien même tu partirais maintenant, tu serais en retard.", "Even if you left now, you'd be late."),
                        ("Il viendra, si tant est qu'il se souvienne du rendez-vous.", "He'll come, assuming he remembers the appointment at all."),
                    ]),
        ],
    ),
    lesson(
        "c2-press", "Read the press", "Lire la presse",
        "Decode headlines, the names that stand for institutions, and the ways the press avoids repeating itself.",
        "Décoder les titres, les noms qui désignent les institutions et les formules qui évitent les répétitions.",
        "French headlines drop verbs and articles: « Grève à la SNCF : trafic perturbé ». Places stand for the people who work there: "
        "« l'Élysée » is the President's office, « Matignon » the Prime Minister's, « Bercy » the Finance Ministry, « le Quai d'Orsay » the "
        "Foreign Ministry. In Québec, « Québec » often means the provincial government and « Ottawa » the federal one. Journalists also "
        "avoid repeating a name: France becomes « l'Hexagone », Paris « la capitale », the President « le chef de l'État ».",
        "titre grève gouvernement ministre capitale réforme dépêche",
        [
            ("L'Élysée a démenti l'information.", "The President's office denied the report."),
            ("Matignon prépare un nouveau projet de loi.", "The Prime Minister's office is preparing a new bill."),
            ("Bercy annonce une baisse des impôts.", "The Finance Ministry announces a tax cut."),
            ("Québec et Ottawa ont signé une entente sur la santé.", "The Québec and federal governments have signed a health agreement."),
            ("Le chef de l'État s'est exprimé hier soir.", "The head of state spoke last night."),
            ("Incendie dans un entrepôt : aucun blessé.", "Warehouse fire: no one hurt."),
        ],
        [
            ("Lucie", "Tu as vu le titre ? « Bras de fer entre Matignon et les syndicats ».", "Did you see the headline? 'Standoff between Matignon and the unions'."),
            ("Karim", "Matignon, c'est le Premier ministre, c'est ça ?", "Matignon is the Prime Minister, right?"),
            ("Lucie", "Oui. Et l'Élysée, c'est le président. Les journalistes adorent ces raccourcis.", "Yes. And the Élysée is the President. Journalists love these shortcuts."),
            ("Karim", "Et « l'Hexagone » pour dire la France, j'imagine ?", "And 'the Hexagon' for France, I suppose?"),
            ("Lucie", "Exactement. Ça évite les répétitions.", "Exactly. It avoids repeating the same word."),
        ],
        [
            gap("Le Premier ministre travaille à ___.", "Where the Prime Minister works.", ["Matignon", "l'Élysée", "Bercy"], "Matignon",
                "The Hôtel de Matignon is the Prime Minister's residence and office; the Élysée is the President's, Bercy the Finance Ministry's."),
            gap("Au Québec, « ___ » désigne souvent le gouvernement fédéral.", "In Québec, the name of this city often means the federal government.",
                ["Ottawa", "Montréal", "Québec"], "Ottawa", "The federal capital stands for the federal government; « Québec » stands for the provincial one."),
            gap("Le ministère des Affaires étrangères est surnommé le Quai ___.", "The Foreign Ministry is nicknamed after its address.",
                ["d'Orsay", "de Bercy", "des Orfèvres"], "d'Orsay",
                "It stands on the Quai d'Orsay in Paris. The Quai des Orfèvres was the address of the Paris criminal police."),
            gap("___ à la SNCF : trafic très perturbé.", "Strike at SNCF: services badly disrupted.", ["Grève", "Faire grève", "Les grèves"], "Grève",
                "Headlines prefer a noun with no article: « Grève à la SNCF » rather than « Les cheminots font grève »."),
            reply("« Bercy revoit ses prévisions à la baisse. » Ça veut dire quoi ?", "'Bercy revises its forecasts downwards.' What does that mean?",
                  ["Le ministère de l'Économie est moins optimiste.", "Le quartier de Bercy a moins d'habitants.", "Le président est moins optimiste."],
                  "Le ministère de l'Économie est moins optimiste.", "The Economy Ministry is less optimistic.",
                  "Bercy stands for the Ministry of the Economy and Finance, which is based in that part of Paris."),
            build("Le chef de l'État s'est exprimé hier soir.", "The head of state spoke last night.", extra=["tête"],
                why="« Le chef de l'État » is the head of state. « La tête de l'État » is where the head of state stands (« être à "
                    "la tête de l'État »), not the person."),
            build("Matignon prépare un nouveau projet de loi.", "The Prime Minister's office is preparing a new bill.", extra=["Élysée"],
                why="Matignon is the Prime Minister's office; the Élysée is the President's, and takes an article."),
            translate("The Élysée denied the report.", "L'Élysée a démenti l'information.",
                      accept=["L'Élysée a démenti la nouvelle.", "L'Élysée a démenti cette information.", "L'Élysée a démenti l'info."],
                why="« Démentir » is to deny that something is true. In the press, « une information » is a piece of news."),
        ],
        more=[
            section("Headlines without verbs", "Les titres sans verbe",
                    "Headlines turn verbs into nouns and drop articles: « Hausse des prix de l'énergie » (energy prices rise), « Accord trouvé à "
                    "Bruxelles » (agreement reached in Brussels). A colon often separates the event from its consequence. When a verb does "
                    "appear, it is often in the présent (present tense), even for yesterday's news.",
                    [
                        ("Hausse des prix de l'énergie.", "Energy prices rise."),
                        ("Accord trouvé à Bruxelles après dix heures de discussions.", "Agreement reached in Brussels after ten hours of talks.",
                         ["Accord trouvé après dix heures de discussions à Bruxelles."]),
                        ("Le gouvernement recule sur la réforme.", "The government backs down on the reform."),
                        ("Tempête sur la côte atlantique : des milliers de maisons sans électricité.", "Storm on the Atlantic coast: thousands of homes without power."),
                    ]),
            section("Saying the same name another way", "Éviter les répétitions",
                    "French style dislikes repeating a noun, so the press swaps in a set alternative: « l'Hexagone » for France, « la capitale » "
                    "for Paris, « le locataire de l'Élysée » for the President. « La Belle Province » for Québec is mostly used elsewhere; in "
                    "Québec itself it's often felt to be a cliché. Learn to recognise these names, since one article may use several for the same "
                    "place or person.",
                    [
                        ("Les ventes ont reculé dans tout l'Hexagone.", "Sales fell across France."),
                        ("Le locataire de l'Élysée doit s'exprimer ce soir.", "The President is due to speak tonight."),
                        ("La Belle Province attire de plus en plus de touristes.", "Québec is attracting more and more tourists."),
                        ("Paris a accueilli le sommet. La capitale était sous haute surveillance.", "Paris hosted the summit. The capital was under tight security."),
                    ]),
        ],
    ),
    lesson(
        "c2-legal", "Read a contract and the law", "Lire un contrat et la loi",
        "Understand the set phrases of contracts, terms and conditions, and legal texts.",
        "Comprendre les formules figées des contrats, des conditions générales et des textes de loi.",
        "Legal French repeats itself on purpose, so that nothing is left open. « Le présent contrat » means this contract; « ci-après "
        "dénommé » (hereinafter called) gives a party a short name; « sous réserve de » (subject to) and « sauf stipulation contraire » "
        "(unless otherwise agreed) limit a rule; « nonobstant » (notwithstanding) sets one aside. Laws use the présent (present tense) to give orders: "
        "« le locataire paie le loyer » means the tenant must pay the rent.",
        "contrat clause partie:nom locataire loyer préjudice tribunal résilier #le-cas-echeant #nonobstant",
        [
            ("Le présent contrat prend effet à la date de sa signature.", "This contract takes effect on the date it is signed."),
            ("Paul Martin, ci-après dénommé « le locataire », s'engage à payer le loyer.", "Paul Martin, hereinafter called 'the tenant', undertakes to pay the rent."),
            ("Sauf stipulation contraire, le loyer est payable le premier du mois.", "Unless otherwise agreed, the rent is due on the first of the month."),
            ("Le cas échéant, le contrat pourra être prolongé d'un an.", "Where applicable, the contract may be extended by a year."),
            ("Nonobstant toute clause contraire, le locataire peut résilier le bail.", "Notwithstanding any clause to the contrary, the tenant may terminate the lease."),
            ("Nul n'est censé ignorer la loi.", "Ignorance of the law is no excuse."),
        ],
        [
            ("Inès", "Tu peux m'aider ? Mon bail dit : « nonobstant les dispositions de l'article 4 ».", "Can you help me? My lease says: 'notwithstanding the provisions of article 4'."),
            ("Yann", "« Nonobstant », ça veut dire « malgré ». Cette règle passe avant l'article 4.", "'Nonobstant' means 'despite'. This rule takes precedence over article 4."),
            ("Inès", "Et « le cas échéant » ?", "And 'le cas échéant'?"),
            ("Yann", "« Si cela arrive ». C'est une précaution : on prévoit le cas sans dire qu'il arrivera.", "'If that happens'. It's a precaution: the case is covered without saying it will happen."),
            ("Inès", "Ils ne pourraient pas écrire comme tout le monde ?", "Couldn't they write like everyone else?"),
            ("Yann", "Si, mais un contrat doit être inattaquable, pas agréable à lire.", "They could, but a contract has to be watertight, not pleasant to read."),
        ],
        [
            gap("Le ___ contrat est conclu pour une durée d'un an.", "This contract is made for a term of one year.", ["présent", "actuel", "courant"], "présent",
                "In legal texts « le présent contrat » means this contract. « Le contrat actuel » would be the current one, as against a later one."),
            gap("Mme Leroy, ci-après ___ « l'acheteuse », reconnaît avoir reçu le bien.", "Ms Leroy, hereinafter called 'the buyer', acknowledges receipt of the property.",
                ["dénommée", "dénommé", "appelant"], "dénommée", "The participle agrees with Mme Leroy, so it's feminine: « dénommée ».",
                accept=["désignée", "appelée", "nommée"]),
            gap("___ stipulation contraire, les frais sont à la charge du vendeur.", "Unless otherwise agreed, the costs are borne by the seller.",
                ["Sauf", "Sans", "Hors"], "Sauf", "The set phrase is « sauf stipulation contraire »: unless the contract says otherwise."),
            gap("Le locataire doit, le cas ___, remettre les clés à l'agence.", "The tenant must, where applicable, return the keys to the agency.",
                ["échéant", "échu", "éventuel"], "échéant", "« Échéant » is the present participle of « échoir », a rare verb: to fall due, or to happen."),
            reply("« Nul n'est censé ignorer la loi. » Qu'est-ce que ça veut dire ?", "'Nul n'est censé ignorer la loi.' What does it mean?",
                  ["Ne pas connaître la loi n'est pas une excuse.", "Personne ne connaît vraiment toutes les lois.",
                   "Chacun est obligé d'étudier la loi."], "Ne pas connaître la loi n'est pas une excuse.",
                  "Not knowing the law is no excuse.",
                  "It's the principle that ignorance of the law is no excuse: everyone is presumed to know it. Nobody has to study it, and the "
                  "saying doesn't claim that anyone knows it all."),
            build("Le présent contrat prend effet à la date de sa signature.", "This contract takes effect on the date it is signed.", extra=["actuel"],
                why="« Le présent contrat » is this very contract. « Actuel » would mean the current one."),
            build("Le locataire est tenu d'assurer le logement.", "The tenant is required to insure the home.",
                  extra=["doit"],
                  why="« Être tenu de » is to be required to. « Doit » says the same, but without « est » and without « de »."),
            translate("Unless otherwise agreed, the rent is due on the first of the month.", "Sauf stipulation contraire, le loyer est payable le premier du mois.",
                      accept=["Sauf stipulation contraire, le loyer est dû le premier du mois.", "Sauf stipulation contraire, le loyer est payable le 1er du mois.",
                              "Sauf stipulation contraire, le loyer est dû le 1er du mois.",
                              "Sauf accord contraire, le loyer est payable le premier du mois.",
                              "Sauf accord contraire, le loyer est payable le 1er du mois.",
                              "Sauf accord contraire, le loyer est dû le premier du mois.",
                              "Sauf accord contraire, le loyer est dû le 1er du mois.",
                              "Sauf convention contraire, le loyer est payable le premier du mois.",
                              "Sauf convention contraire, le loyer est payable le 1er du mois.",
                              "Sauf convention contraire, le loyer est dû le premier du mois.",
                              "Sauf convention contraire, le loyer est dû le 1er du mois."],
                why="« Sauf » (except) + noun, with no article."),
        ],
        more=[
            section("Conditions and exceptions", "Conditions et exceptions",
                    "Contracts qualify almost every rule. « Sous réserve de » (subject to) sets a condition; « à défaut de » (failing) says what "
                    "happens if something is missing; « en cas de » (in the event of) names a situation; « à compter de » (as from) starts a "
                    "period; « dans un délai de » gives the time allowed.",
                    [
                        ("À défaut de paiement dans un délai de trente jours, le contrat sera résilié.", "Failing payment within thirty days, the contract will be terminated."),
                        ("En cas de litige, le tribunal de Lyon est seul compétent.", "In the event of a dispute, only the Lyon court has jurisdiction."),
                        ("Le préavis court à compter de la réception de la lettre.", "The notice period runs from receipt of the letter."),
                        ("La garantie s'applique sous réserve d'une utilisation normale.", "The warranty applies subject to normal use."),
                    ]),
            section("The présent that gives orders", "Le présent qui oblige",
                    "A law or a contract rarely says « doit ». The présent is enough to set an obligation: « l'employeur informe le "
                    "salarié » means the employer must inform the employee. « Est tenu de » (is required to) and « il appartient à » (it is "
                    "for… to) say the same more explicitly.",
                    [
                        ("Le vendeur remet à l'acheteur une copie de l'acte.", "The seller must give the buyer a copy of the deed.",
                         ["Le vendeur remet une copie de l'acte à l'acheteur."]),
                        ("Le locataire est tenu d'assurer le logement.", "The tenant is required to insure the property."),
                        ("Il appartient au demandeur de prouver le préjudice.", "It is for the claimant to prove the damage."),
                    ]),
        ],
    ),
    lesson(
        "c2-figures", "Use figures of speech", "Les figures de style",
        "Recognise and use euphemism, hyperbole, litotes, and oxymoron.",
        "Reconnaître et employer l'euphémisme, l'hyperbole, la litote et l'oxymore.",
        "French speakers learn the names of the figures of speech at school, and these four are common. Euphemism softens (« il nous a quittés » "
        "for he died). Hyperbole exaggerates (« je meurs de faim »). Litotes says less to mean more (« ce n'est pas mauvais » for it's good). An "
        "oxymoron joins opposites (« cette obscure clarté », Corneille). You'll meet them in speeches, ads, and the press, and in everyday talk.",
        "euphémisme hyperbole oxymore exagérer disparaître",
        [
            ("Il nous a quittés l'an dernier.", "He passed away last year (literally: he left us).", "A euphemism for « il est mort »."),
            ("Je meurs de faim !", "I'm starving!", "Hyperbole: no one is actually dying."),
            ("Je te l'ai dit mille fois.", "I've told you a thousand times."),
            ("Va, je ne te hais point.", "Go, I do not hate you.", "Chimène in Corneille's Le Cid: she means she still loves him."),
            ("Il régnait un silence assourdissant.", "There was a deafening silence.", "An oxymoron: silence can't deafen."),
        ],
        [
            ("Mme Garnier", "Dans « Va, je ne te hais point », que veut dire Chimène ?", "In 'Go, I do not hate you', what does Chimène mean?"),
            ("Théo", "Qu'elle l'aime encore, mais elle ne peut pas l'avouer.", "That she still loves him, but she can't admit it."),
            ("Mme Garnier", "Exactement. C'est une litote : on dit moins pour faire entendre plus.", "Exactly. It's litotes: saying less to suggest more."),
            ("Théo", "Et quand je dis que j'ai mille devoirs, c'est une hyperbole ?", "And when I say I've got a thousand assignments, is that hyperbole?"),
            ("Mme Garnier", "Oui. Et quand je dis que vos notes sont perfectibles, c'est un euphémisme.", "Yes. And when I say your marks could be improved, that's a euphemism."),
        ],
        [
            gap("« Il nous a quittés » pour dire « il est mort », c'est ___.", "Which figure of speech says 'he has left us' for 'he died'?",
                ["un euphémisme", "une hyperbole", "un oxymore"], "un euphémisme", "It softens a hard fact, so it's a euphemism."),
            gap("« Je suis mort de fatigue », c'est ___.", "Which figure of speech is 'I'm dead tired'?", ["une hyperbole", "une litote", "un euphémisme"], "une hyperbole",
                "It exaggerates: you're very tired, not dead.",
                accept=["une exagération"]),
            gap("« Il n'est pas idiot » pour dire « il est très intelligent », c'est ___.",
                "Which figure of speech says 'he isn't stupid' for 'he's very clever'?", ["une litote", "une hyperbole", "un oxymore"], "une litote",
                "Saying less to mean more is litotes."),
            gap("« Un silence ___ » est un oxymore.", "'A deafening silence' is an oxymoron.", ["assourdissant", "pesant", "total"], "assourdissant",
                "An oxymoron joins opposites: silence and a noise that deafens. « Un silence pesant » or « total » is a plain description."),
            reply("Tu as aimé le dessert ? Réponds par une litote.", "Did you like the dessert? Answer with litotes.",
                  ["Ce n'était pas mauvais du tout.", "C'était le meilleur dessert du monde !", "C'était un délicieux désastre."],
                  "Ce n'était pas mauvais du tout.", "It wasn't bad at all.",
                  "Litotes says less to mean more, usually with a negative: you liked it a lot. « Le meilleur dessert du monde » is hyperbole, and « un délicieux désastre » is an oxymoron."),
            build("Je te l'ai dit mille fois.", "I've told you a thousand times.", extra=["fait"],
                why="« Mille fois » is the hyperbole. « Dire » takes both pronouns: « te » for the person, « le » for what was "
                    "said."),
            build("Va, je ne te hais point.", "Go, I do not hate you.", extra=["aime"],
                why="Litotes denies the opposite, so the verb is « haïr ». With « ne… point », an older « ne… pas », « aime » would "
                    "say that she doesn't love him."),
            translate("I waited for centuries. (exaggerate as in the English)", "J'ai attendu des siècles.",
                      accept=["J'ai attendu pendant des siècles."],
                      why="« Des siècles » is hyperbole: nobody waits that long."),
        ],
        more=[
            section("Softening: euphemism", "Adoucir : l'euphémisme",
                    "Euphemisms are common in public language: « un plan social » for job cuts, « le troisième âge » for old age, « un demandeur "
                    "d'emploi » for someone out of work, « disparaître » for to die.",
                    [
                        ("L'entreprise annonce un plan social.", "The company announces job cuts."),
                        ("Elle a disparu à l'âge de 90 ans.", "She died at the age of 90."),
                        ("Il est demandeur d'emploi depuis six mois.", "He's been out of work for six months.",
                         ["Il est depuis six mois demandeur d'emploi."]),
                        ("La mairie organise des activités pour le troisième âge.", "The town hall organises activities for older people.", "« Le troisième âge », the third age, softens « les vieux »."),
                    ]),
            section("Saying more or saying less", "Exagérer ou dire moins",
                    "Hyperbole is common in everyday speech: « c'est la fin du monde », « j'ai attendu des siècles ». Litotes works like 'not bad' "
                    "in English: a negative that means a strong positive, as in « ce n'est pas donné » (it's expensive) or « il n'est pas idiot » "
                    "(he's clever).",
                    [
                        ("J'ai attendu des siècles chez le médecin.", "I waited for ages at the doctor's."),
                        ("Ce n'est pas la fin du monde.", "It's not the end of the world.", "The hyperbole, denied: it isn't that serious."),
                        ("Ce n'est pas donné, ce vin.", "This wine isn't cheap.", "Litotes: « pas donné » means expensive."),
                        ("Il n'est pas idiot, ce garçon.", "He's no fool, that boy."),
                    ]),
        ],
    ),
    lesson(
        "c2-famous-lines", "Recognise famous lines", "Reconnaître les citations célèbres",
        "Recognise the quotations French speakers drop into conversation and headlines, and the twists they give them.",
        "Reconnaître les citations que l'on glisse dans la conversation et les titres, et la façon dont on les détourne.",
        "Some lines from history, literature, and philosophy are so well known that French speakers quote them half-way, or twist them for a joke or "
        "a headline. You don't need to have read the whole work, but you need to catch the reference: a headline such as « Paris vaut bien une grève "
        "» only works if you know « Paris vaut bien une messe ».",
        "citation allusion déluge messe enfer jardin raison souvenir",
        [
            ("Paris vaut bien une messe.", "Paris is well worth a Mass.", "Attributed to Henri IV, who became a Catholic to be accepted as king. Said of a sacrifice worth making."),
            ("Après nous, le déluge.", "After us, the flood.", "Attributed to Madame de Pompadour. Said of people who don't care about the consequences."),
            ("L'enfer, c'est les autres.", "Hell is other people.", "Sartre, Huis clos (1944)."),
            ("Il faut cultiver notre jardin.", "We must tend our garden.", "The last line of Voltaire's Candide: look after what is within reach."),
            ("Le cœur a ses raisons que la raison ne connaît point.", "The heart has its reasons that reason knows nothing of.", "Pascal, Pensées."),
            ("Je me souviens.", "I remember.", "Québec's motto, found on its licence plates."),
        ],
        [
            ("Sophie", "Tu as vu ce titre ? « L'enfer, c'est les réunions ».", "Did you see this headline? 'Hell is meetings'."),
            ("Marc", "Je ne comprends pas la blague.", "I don't get the joke."),
            ("Sophie", "C'est Sartre : « L'enfer, c'est les autres ». Le journaliste a remplacé les autres par les réunions.",
             "It's Sartre: 'Hell is other people'. The journalist has swapped other people for meetings."),
            ("Marc", "Ah, d'accord. Il doit travailler dans la même boîte que nous.", "Oh, I see. He must work at the same company as us."),
            ("Sophie", "Sûrement. Allez, viens, on est en retard pour celle de dix heures.", "He must do. Come on, we're late for the ten o'clock one."),
        ],
        [
            gap("« Paris vaut bien une ___ », aurait dit Henri IV.", "'Paris is well worth a Mass', Henri IV is supposed to have said.",
                ["messe", "fête", "guerre"], "messe", "Henri IV, a Protestant, became a Catholic to be accepted as king; hence a Mass."),
            gap("« L'enfer, c'est les ___ », écrit Sartre dans Huis clos.", "'Hell is other people', Sartre writes in No Exit.",
                ["autres", "hommes", "voisins"], "autres", "The line is « L'enfer, c'est les autres »."),
            gap("« Je pense, donc je ___. »", "'I think, therefore I am.'", ["suis", "pense", "vis"], "suis",
                "Descartes: « Je pense, donc je suis » (Discours de la méthode, 1637)."),
            gap("« Il faut cultiver notre ___ », conclut Candide.", "'We must tend our garden', Candide concludes.", ["jardin", "esprit", "champ"], "jardin",
                "The last words of Voltaire's Candide."),
            reply("Il dépense tout sans penser à ses enfants.", "He spends everything without a thought for his children.",
                  ["Après lui, le déluge !", "Il faut cultiver notre jardin !", "Je pense, donc je suis !"], "Après lui, le déluge !",
                  "After him, the flood!", "« Après nous, le déluge », turned to « lui », mocks someone who doesn't care what comes next."),
            build("Le cœur a ses raisons que la raison ne connaît point.", "The heart has its reasons that reason knows nothing of.", extra=["sait"],
                why="Pascal plays on two senses: « ses raisons » are motives, and « la raison » is reason. « Connaître » is to be familiar with "
                    "something; « savoir » is for facts and skills."),
            build("Après nous, le déluge.", "After us, the flood.", extra=["pluie"],
                why="The quotation always has « le déluge », the biblical Flood. « La pluie » is rain."),
            translate("I remember. (Québec's motto)", "Je me souviens.",
                      why="Québec's motto: « Je me souviens »."),
        ],
        more=[
            section("From history and philosophy", "Histoire et philosophie",
                    "Many famous lines are attributed rather than proven: no one knows whether Louis XIV said « L'État, c'est moi ». It is "
                    "still quoted, to describe a boss who decides alone.",
                    [
                        ("L'État, c'est moi.", "I am the State.", "Attributed to Louis XIV. Said of anyone who rules alone."),
                        ("Je pense, donc je suis.", "I think, therefore I am.", "Descartes, Discours de la méthode (1637)."),
                        ("On ne naît pas femme : on le devient.", "One is not born, but rather becomes, a woman.", "Simone de Beauvoir, Le Deuxième Sexe (1949)."),
                        ("Vive le Québec libre !", "Long live free Québec!", "Charles de Gaulle in Montréal, 1967; a diplomatic incident at the time."),
                    ]),
            section("Twisting a famous line", "Détourner une citation",
                    "Headlines and ads keep the shape of a quotation and change one word. To understand the joke, find the original and the "
                    "word that changed.",
                    [
                        ("Rien ne sert de courir ; il faut partir à point.", "There's no point running; you have to set off in good time.", "La Fontaine, Le Lièvre et la Tortue."),
                        ("Rien ne sert de courir, il faut prendre le métro.", "There's no point running; take the metro.", "A made-up twist of La Fontaine's line."),
                        ("Ô rage ! Ô désespoir ! Ô panne d'ascenseur !", "Oh rage! Oh despair! Oh broken lift!",
                         "A twist of Corneille's « Ô rage ! ô désespoir ! ô vieillesse ennemie ! » (Le Cid)."),
                    ]),
        ],
    ),
    lesson(
        "c2-precise-words", "Choose the precise word", "Choisir le mot juste",
        "Tell apart words that look alike, and avoid saying the same thing twice.",
        "Distinguer les paronymes et éviter les pléonasmes.",
        "Paronyms are words that look or sound alike but mean different things: « conjecture » (a guess) and « conjoncture » (the economic "
        "situation), « éminent » (distinguished) and « imminent » (about to happen). Native speakers mix them up too. A pleonasm says the same "
        "thing twice: « monter en haut », « prévoir à l'avance ». Some are common in speech, but careful writing leaves out the extra words. Usage "
        "guides also advise against « voire même », since « voire » already means and even.",
        "conjecture conjoncture éminent imminent perpétrer perpétuer prévoir collaborer",
        [
            ("La conjoncture économique est difficile.", "The economic situation is difficult."),
            ("Ce ne sont que des conjectures.", "Those are only guesses."),
            ("Un éminent spécialiste a été consulté.", "A distinguished specialist was consulted.",
             ["Un spécialiste éminent a été consulté."]),
            ("Le départ du train est imminent.", "The train is about to leave."),
            ("Le crime a été perpétré la nuit dernière.", "The crime was committed last night."),
            ("Ces fêtes perpétuent une vieille tradition.", "These festivals keep an old tradition alive."),
        ],
        [
            ("Nadia", "Relis ma lettre, s'il te plaît. J'ai écrit : « une crise éminente ».", "Read over my letter, please. I wrote: 'an eminent crisis'."),
            ("Paul", "Tu veux dire « imminente » : qui va arriver très bientôt.", "You mean 'imminent': about to happen very soon."),
            ("Nadia", "Ah oui. Et « nous prévoyons à l'avance une hausse » ?", "Oh yes. And 'we foresee in advance a rise'?"),
            ("Paul", "« Prévoir », c'est déjà « à l'avance ». Écris simplement « nous prévoyons une hausse ».",
             "'Prévoir' already means 'in advance'. Just write 'we foresee a rise'."),
        ],
        [
            gap("La ___ économique ne permet pas d'embaucher cette année.", "The economic situation doesn't allow any hiring this year.",
                ["conjoncture", "conjecture", "conjugaison"], "conjoncture", "The « conjoncture » is the overall situation; a « conjecture » is a guess.",
                accept=["situation"]),
            gap("L'orage est ___ : rentrons vite.", "The storm is about to break: let's go in quickly.", ["imminent", "éminent", "émanent"], "imminent",
                "« Imminent » means about to happen; « éminent » means distinguished.",
                accept=["proche"]),
            gap("Le vol a été ___ en plein jour.", "The theft was committed in broad daylight.", ["perpétré", "perpétué", "prodigué"], "perpétré",
                "« Perpétrer » is to commit a crime; « perpétuer » is to keep something alive, and « prodiguer » to give generously (care, advice).",
                accept=["commis"]),
            gap("Il a exprimé son désaccord, ___ sa colère.", "He expressed his disagreement, and even his anger.", ["voire", "voire même", "même voire"], "voire",
                "« Voire » already means 'and even'. Usage guides advise against adding « même » in careful writing.",
                accept=["et même"]),
            reply("Pourquoi tu as barré « à l'avance » dans « prévoir à l'avance » ?", "Why did you cross out 'à l'avance' in 'prévoir à l'avance'?",
                  ["Parce que « prévoir » veut déjà dire « voir avant ».", "Parce que « prévoir » ne s'écrit pas comme ça.", "Parce qu'il faut dire « en avance »."],
                  "Parce que « prévoir » veut déjà dire « voir avant ».", "Because 'prévoir' already means 'to see ahead'.",
                  "« Prévoir à l'avance » is a pleonasm: the prefix pré- already says before."),
            build("Ces fêtes perpétuent une vieille tradition.", "These festivals keep an old tradition alive.", extra=["perpètrent"],
                why="« Perpétuer » goes with a tradition, and « perpétrer » with a crime."),
            build("Votre éminent collègue a été consulté.", "Your distinguished colleague was consulted.", extra=["imminent"],
                why="« Éminent » goes with a person; « imminent » with an event about to happen."),
            translate("These are only guesses.", "Ce ne sont que des conjectures.",
                      accept=["Ce ne sont que des suppositions.", "Ce sont seulement des conjectures.", "Ce ne sont que des hypothèses.",
                              "Ce sont seulement des suppositions.", "Ce ne sont que des supputations."],
                why="« Ne… que » means only. « Une conjecture » is a guess; « la conjoncture » is the economic situation."),
        ],
        more=[
            section("Pairs that look alike", "Les paronymes",
                    "Learn these in pairs, each with a word that keeps them apart: « acception » (the sense of a word) and « acceptation » "
                    "(accepting); « infester » (to overrun, of pests) and « infecter » (to infect); « prodigue » (wasteful, as in l'enfant "
                    "prodigue) and « prodige » (a prodigy); « effraction » (breaking in) and « infraction » (an offence).",
                    [
                        ("Le mot est pris ici dans son acception juridique.", "The word is used here in its legal sense.",
                         ["Le mot est ici pris dans son acception juridique."]),
                        ("La cave est infestée de rats.", "The cellar is overrun with rats."),
                        ("Le voleur est entré par effraction.", "The thief broke in."),
                        ("C'est un jeune prodige du piano.", "He's a young piano prodigy."),
                    ]),
            section("Saying it twice", "Les pléonasmes",
                    "A pleonasm repeats a meaning already in the word: « monter en haut », « descendre en bas », « collaborer ensemble ». "
                    "« Au jour d'aujourd'hui » is common in speech, sometimes as a joke, but careful writing says « aujourd'hui ».",
                    [
                        ("Nous collaborons depuis dix ans.", "We have been working together for ten years.", "Not « collaborons ensemble »: collaborer already means working together."),
                        ("Il est monté au grenier.", "He went up to the attic.", "Not « monté en haut »: monter already says up."),
                        ("Aujourd'hui, tout se fait en ligne.", "Today, everything is done online.", "Rather than « au jour d'aujourd'hui »."),
                    ]),
        ],
    ),
    lesson(
        "c2-one-phrase-words", "Words used in one phrase only", "Les mots d'une seule expression",
        "Recognise old words that survive in set phrases, and use those phrases in the right register.",
        "Reconnaître des mots anciens qui survivent dans des locutions, et employer celles-ci dans le bon registre.",
        "Some words, or meanings of words, survive in a single phrase. In « avoir maille à partir », « maille » is an old coin of the lowest value and « partir » still means to share: nobody can "
        "split such a coin, so people quarrel. « Escient » lives on in « à bon escient », « ambages » in « sans ambages », « insu » in « à l'insu de ». You can't use these words "
        "elsewhere, so learn the whole phrase. English has such words too: 'kith' is hardly used outside 'kith and kin'. "
        "Most of the French phrases belong to careful or written French.",
        "#maille-a-partir #sans-ambages #a-bon-escient #a-l-insu-de #jeter-son-devolu-sur #faire-fi-de #faire-amende-honorable #de-guerre-lasse #avoir-voix-au-chapitre "
        "#de-charybde-en-scylla #tant-s-en-faut",
        [
            ("Il a eu maille à partir avec le fisc.", "He had a run-in with the tax authorities."),
            ("Elle nous a répondu sans ambages.", "She answered us plainly."),
            ("Les stagiaires n'ont pas voix au chapitre.", "The interns have no say in the matter."),
            ("De guerre lasse, il a fini par signer.", "Worn down at last, he ended up signing."),
            ("Le journal a dû faire amende honorable.", "The newspaper had to apologise publicly."),
            ("Ils ont jeté leur dévolu sur une ferme en ruine.", "They set their hearts on a ruined farm."),
        ],
        [
            ("Hélène", "Finalement, vous avez vendu la maison de famille ?", "So, did you sell the family house in the end?"),
            ("Antoine", "Oui, de guerre lasse. Mon frère avait maille à partir avec tous les voisins.", "Yes, we gave in. My brother was at odds with all the neighbours."),
            ("Hélène", "Et votre sœur, qu'en pense-t-elle ?", "And what does your sister think of it?"),
            ("Antoine", "Elle nous en veut : nous avions choisi l'acheteur à son insu.", "She's angry with us: we'd chosen the buyer without her knowledge.",
             ["Elle nous en veut : nous avions choisi à son insu l'acheteur."]),
            ("Hélène", "Aïe. Il va falloir faire amende honorable.", "Ouch. You'll have to admit you were wrong."),
        ],
        [
            gap("Dans sa jeunesse, il a eu ___ à partir avec la justice.", "In his youth, he had a run-in with the law.", ["maille", "paille", "médaille"], "maille",
                "« Maille » here isn't a stitch but a coin of the Middle Ages, worth half a « denier »."),
            gap("Je vous le dis sans ___ : ce projet est mauvais.", "I'll tell you plainly: this is a bad plan.", ["ambages", "bagages", "ombrages"], "ambages",
                "« Ambages », roundabout talk, is only used today in « sans ambages ».", accept=["détour", "détours", "fard", "circonlocutions"]),
            gap("L'argent public doit être dépensé à bon ___.", "Public money must be spent wisely.", ["escient", "conscient", "patient"], "escient",
                "« Escient » comes from the Latin verb for to know. It only appears in « à bon escient » and a few phrases like it."),
            gap("De guerre ___, il a accepté leur offre.", "Worn down at last, he accepted their offer.", ["lasse", "las", "basse"], "lasse",
                "« Lasse » stays feminine even when a man gives in. The phrase never changes."),
            gap("Elle a jeté son ___ sur un petit appartement près du port.", "She set her heart on a small flat near the harbour.", ["dévolu", "révolu", "voulu"], "dévolu",
                "« Jeter un dévolu » once meant claiming a Church post whose holder had no right to it. « Révolu » means over, past."),
            reply("Pourquoi n'as-tu rien dit à la réunion ?", "Why didn't you say anything at the meeting?",
                  ["Je n'y ai pas voix au chapitre.", "Je n'y ai pas maille à partir.", "Je n'y fais pas amende honorable."], "Je n'y ai pas voix au chapitre.",
                  "I have no say in it.", "« Avoir maille à partir avec quelqu'un » is to be at odds with them, and « faire amende honorable » is to admit that you were wrong."),
            reply("Tu as quitté cet appartement humide pour un autre, encore pire ?", "You left that damp flat for another one that's even worse?",
                  ["Oui, je suis tombé de Charybde en Scylla.", "Oui, j'ai fait amende honorable auprès du propriétaire.",
                   "Oui, j'y ai voix au chapitre."], "Oui, je suis tombé de Charybde en Scylla.",
                  "Yes, out of the frying pan into the fire.", "Charybdis and Scylla were two sea monsters: whoever escaped one met the other. « "
                                                               "Faire amende honorable » is to apologise, and « avoir voix au chapitre » is to have "
                                                               "a say."),
            build("Il a tout organisé à l'insu de ses parents.", "He organised everything without his parents' knowledge.", extra=["inconnu"],
                  why="« Insu » holds the « su » of « savoir »: his parents didn't know. « Inconnu » is unknown, or a stranger."),
            build("Le ministre fait fi des critiques.", "The minister brushes the criticism aside.", extra=["fin"],
                  why="« Fi » is the old cry of disgust, and it takes no article. « Fin » is an end."),
            translate("The interns have no say in the matter.", "Les stagiaires n'ont pas voix au chapitre.",
                      accept=["Les stagiaires n'ont pas leur mot à dire.", "Les stagiaires n'ont pas leur mot à dire là-dessus.", "Les stagiaires n'ont pas leur mot à dire à ce sujet.",
                              "Les stagiaires n'ont aucune voix au chapitre."],
                      why="« Voix » has no article: « avoir voix au chapitre ». « Ne pas avoir son mot à dire » is the everyday way to say it."),
        ],
        more=[
            section("Where they come from", "D'où elles viennent",
                    "Many come from the law or the Church. « L'amende honorable » was a public confession of a crime. « Le chapitre » is the "
                    "assembly of monks or canons, where some had a voice and others hadn't. « Fi ! » was a cry of disgust, and « faire fi de » is "
                    "to treat something as if it were worth nothing.",
                    [
                        ("Faisant fi des conseils de son avocat, elle a tout avoué.", "Disregarding her lawyer's advice, she confessed to everything."),
                        ("Dans cette famille, les enfants ont voix au chapitre.", "In this family, the children have a say."),
                        ("Le producteur a jeté son dévolu sur un roman inconnu.", "The producer set his sights on an unknown novel."),
                    ]),
            section("What still changes", "Ce qui varie encore",
                    "The old word is frozen, but the possessive around it isn't: « à mon insu », « à leur insu », « à son corps défendant » (against his or her will). « De guerre lasse » and « sans "
                    "ambages » never change. « Tant s'en faut » (far from it) usually follows a negative.",
                    [
                        ("On l'a filmé à son insu.", "He was filmed without his knowledge."),
                        ("Elles ont témoigné à leur corps défendant.", "They testified against their will."),
                        ("Il n'est pas naïf, tant s'en faut.", "He isn't naive, far from it."),
                    ]),
        ],
    ),
    lesson(
        "c2-older-french", "Read older French", "Lire le français d'autrefois",
        "Read texts from the 16th to the 18th century: old spellings, old words, and old negations.",
        "Lire des textes du XVIe au XVIIIe siècle : graphies, mots et négations d'autrefois.",
        "Before the 19th century, French was spelt differently. The most common difference is « -oit » for today's « -ait »: « il étoit » "
        "is « il était », « françois » is « français ». The Académie française adopted « -ait » in its dictionary of 1835. Many editions keep "
        "the old spellings. Words have changed meaning too: in a classical tragedy, « ennui » is deep grief and « étonné » is thunderstruck.",
        "jadis naguère ennui étonner point:adverbe",
        [
            ("Il étoit tard quand ils arrivèrent.", "It was late when they arrived (old spelling).", "Old spelling of « il était »."),
            ("Les François aiment la conversation.", "The French love conversation (old spelling).", "« François » was the old spelling of « Français »."),
            ("Je ne l'ai point vu.", "I haven't seen him at all.", "« Ne… point », a stronger « ne… pas », is now literary or regional."),
            ("Jadis, il y avait ici une forêt.", "Long ago there was a forest here.", ["Jadis, il y avait une forêt ici."]),
            ("Il y a moult façons de le dire.", "There are many ways of saying it.", "« Moult », an old word for many, is used today as a joke."),
            ("Je n'y vois goutte.", "I can't see a thing.", "« Ne… goutte », an old negation, survives in this phrase."),
        ],
        [
            ("Élise", "Dans ce texte, il y a « je connoissois ». C'est une faute ?", "In this text there's 'je connoissois'. Is it a mistake?"),
            ("Raphaël", "Non, c'est l'ancienne orthographe de « je connaissais ». On écrivait « oi » au lieu de « ai ».",
             "No, it's the old spelling of 'je connaissais'. People wrote 'oi' instead of 'ai'."),
            ("Élise", "Et « son ennui me fait pitié » ? Il s'ennuie ?", "And 'son ennui me fait pitié'? Is he bored?"),
            ("Raphaël", "Non, à l'époque, « ennui » voulait dire un chagrin profond. Le sens s'est affaibli.",
             "No, at the time 'ennui' meant deep grief. The meaning has weakened since."),
        ],
        [
            gap("« Il ___ tard » est l'ancienne orthographe de « il était tard ».", "The old spelling of 'il était tard' (it was late).",
                ["étoit", "étais", "étoient"], "étoit",
                "In the imparfait (past, a description or a habit), the ending -ait was written -oit: il étoit. « Étoient » is the old form of « étaient ».",
                accept=["estoit"]),
            gap("Je ne l'ai ___ vu de la journée.", "I haven't seen him at all today. (older French)", ["point", "goutte", "moult"], "point",
                "« Ne… point » is an old, stronger « ne… pas ». « Goutte » as a negation survives only in a few set phrases, such as « n'y voir "
                "goutte ». « Moult » means many."),
            gap("« ___ » veut dire « il y a longtemps ».", "The word that means 'long ago'.", ["Jadis", "Moult", "Point"], "Jadis",
                "« Jadis » is long ago. « Naguère » strictly means not long ago, though many use it like « jadis ».",
                accept=["Autrefois"]),
            reply("Dans une tragédie classique, « je suis étonné » veut dire « je suis surpris » ?", "In a classical tragedy, does 'je suis étonné' mean 'I'm surprised'?",
                  ["Plus que ça : frappé, comme par la foudre.", "Oui, exactement comme dans la langue d'aujourd'hui.",
                   "Non, ça veut dire « je m'ennuie »."],
                  "Plus que ça : frappé, comme par la foudre.", "More than that: struck, as if by lightning.",
                  "In classical French « étonner » kept its strong old sense, from the Latin for thunder."),
            build("Jadis, une forêt couvrait la vallée.", "Long ago a forest covered the valley.", extra=["moult"],
                why="« Jadis » is long ago. « Moult » means many, and would need a plural noun."),
            build("Je n'y vois goutte.", "I can't see a thing.", extra=["moult"],
                why="« Goutte » (drop) does the job of « pas »: you can't see a drop."),
            translate("They had left before dawn. (old spelling)", "Ils étoient partis avant l'aube.",
                      accept=["Elles étoient parties avant l'aube.", "Ils étoient partis avant le lever du jour.",
                              "Elles étoient parties avant le lever du jour."],
                      why="The old ending is « -oient » for « ils » and « elles »: « étoient » is « étaient »."),
        ],
        more=[
            section("Old spellings", "Les graphies anciennes",
                    "Besides « -oit », older printed texts write « & » for « et » and « sçavoir » for « savoir », and keep an s where a circumflex "
                    "came later: « estre » for « être », « teste » for « tête ». The circumflex often marks a lost s, which helps: « forêt » and "
                    "« forestier », « hôpital » and « hospitalier ».",
                    [
                        ("Ils étoient partis avant l'aube.", "They had left before dawn.", "Old spelling of « étaient »."),
                        ("Le garde forestier connaît chaque arbre de la forêt.", "The forest ranger knows every tree in the forest.", "The s lost in forêt is still in forestier."),
                        ("Le personnel hospitalier manifeste devant l'hôpital.", "Hospital staff are protesting outside the hospital."),
                        ("Il faut sçavoir attendre.", "One must know how to wait.", "Old spelling of « savoir »."),
                    ]),
            section("Words that changed meaning", "Des mots qui ont changé de sens",
                    "Classical writers use everyday words in a stronger or different sense. « Ennui » is torment or grief, « étonné » is "
                    "thunderstruck, « charme » is a spell, « gêne » is torture, « amant » is someone who loves and is loved, not necessarily a "
                    "lover in today's sense.",
                    [
                        ("Son ennui le conduisit au désespoir.", "His grief drove him to despair."),
                        ("Il resta étonné devant ce malheur.", "He stood thunderstruck at this misfortune."),
                        ("Le charme est rompu.", "The spell is broken.", "Still said today, often figuratively."),
                    ]),
        ],
    ),
    lesson(
        "c2-hard-agreement", "Difficult agreements", "Les accords difficiles",
        "Make the verb agree when the grammar and the meaning don't match.",
        "Accorder le verbe quand la grammaire et le sens ne concordent pas.",
        "« La plupart des » looks singular, but it means many people or things, so the verb is plural: « la plupart sont partis ». "
        "« Plus d'un » means at least two and takes the singular, while « moins de deux » takes the plural. With « une foule de » "
        "and « une majorité de », both are right: the singular looks at the group, the plural at the people in it. Choose one and "
        "keep it to the end of the sentence.",
        "accord pluriel:nom majorité",
        [
            ("La plupart des invités sont déjà partis.", "Most of the guests have already left."),
            ("Plus d'un lecteur s'y est trompé.", "More than one reader has been caught out."),
            ("Moins de deux heures ont suffi.", "Less than two hours was enough."),
            ("Ni le froid ni la pluie ne les arrêtent.", "Neither the cold nor the rain stops them.", ["Ni la pluie ni le froid ne les arrêtent."]),
            ("C'est une des lettres qui ont disparu.", "It's one of the letters that went missing.", "Several letters went missing, so the verb is plural."),
            ("Elles se sont succédé à la tête de l'entreprise.", "They ran the company one after the other."),
        ],
        [
            ("Correctrice", "« La plupart du travail est fait » : tu laisses le singulier ?", "« La plupart du travail est fait »: are you leaving the singular?"),
            ("Collègue", "Oui, « travail » est au singulier, donc le verbe aussi.", "Yes, « travail » is singular, so the verb is too."),
            ("Correctrice", "Et « une foule de gens attend » ? Ou « attendent » ?", "And « une foule de gens attend »? Or « attendent »?"),
            ("Collègue", "Les deux se défendent. Choisis, puis ne change plus.", "There's a case for both. Choose one, then don't change."),
        ],
        [
            gap("La plupart ___ d'accord avec toi.", "Most of them agree with you.", ["sont", "est", "a"], "sont",
                "On its own, « la plupart » means most of the people we're talking about, so the verb is plural. « Être d'accord » takes « être », not « avoir »."),
            gap("Plus d'un candidat ___ renoncé.", "More than one candidate has given up.", ["a", "ont", "sont"], "a",
                "« Plus d'un » is followed by a singular noun, and the verb is singular too, even though the meaning is plural. « Renoncer » takes « avoir »."),
            gap("Elles se sont ___ pendant des heures.", "They talked to each other for hours.", ["parlé", "parlées", "parlés"], "parlé",
                "One talks « à » someone, so « se » is an indirect object and the participle doesn't agree."),
            gap("Les lettres qu'ils se sont ___ ont été publiées.", "The letters they wrote to each other have been published.", ["écrites", "écrit", "écrits"], "écrites",
                "« Se » is indirect (to each other), but the direct object, « les lettres », comes before the verb through « que ». The participle agrees with it.",
                accept=["envoyées", "adressées"]),
            reply("Qui a gagné, Léa ou Tom ?", "Who won, Léa or Tom?",
                  ["Ni l'un ni l'autre n'a gagné.", "Ni l'un ni l'autre ont gagné, je crois bien.", "Ni l'un ni l'autre a gagné."], "Ni l'un ni l'autre n'a gagné.",
                  "Neither of them won.", "« Ni… ni » needs « ne » before the verb. After « ni l'un ni l'autre », the verb can be singular or plural: « n'a gagné » or « n'ont gagné »."),
            reply("Qui vous a aidé à déménager ?", "Who helped you move?",
                  ["Ce sont mes voisins qui m'ont aidé.", "Ce sont mes voisins qui m'a aidé toute la journée.", "C'est mes voisins qui m'a aidé."], "Ce sont mes voisins qui m'ont aidé.",
                  "It was my neighbours who helped me.", "After « qui », the verb agrees with « mes voisins »: « ont ». Careful French has « ce sont » before a plural noun, and « c'est » is common in speech."),
            build("Ni le froid ni la pluie ne les arrêtent.", "Neither the cold nor the rain stops them.", extra=["pas"], accept=["Ni la pluie ni le froid ne les arrêtent."],
                why="« Ni… ni… ne » is the whole negation, so there's no « pas ». Two subjects normally give a plural verb."),
            build("Moins de deux heures ont suffi.", "Less than two hours was enough.", extra=["a"],
                why="« Moins de deux » takes the plural, even though it's less than two. English uses the singular here."),
            translate("Most of the guests have already left.", "La plupart des invités sont déjà partis.", accept=["La plupart des invités sont partis déjà.", "La plupart des invitées sont déjà parties.",
                              "La plupart des convives sont déjà partis.", "La majorité des invités sont déjà partis.", "La majorité des invités est déjà partie.",
                              "La plupart des invités s'en sont déjà allés."],
                why="After « la plupart des » + plural noun, both the verb and the participle are plural."),
        ],
        more=[
            section("A group, or many people", "L'ensemble ou le nombre",
                    "With « une foule de », « une majorité de », or « un grand nombre de », choose the singular or the plural. With « nombre de » and "
                    "« bon nombre de », which have no article, the verb is always plural. « La plupart du » + singular noun keeps it singular.",
                    [
                        ("Une foule de curieux attendait devant la porte.", "A crowd of onlookers was waiting at the door.", "« Attendaient » is right too."),
                        ("Bon nombre d'entre eux ignorent cette règle.", "A good many of them don't know this rule."),
                        ("La plupart du travail est fait.", "Most of the work is done.", "Right, but « la plus grande partie du travail » is more usual."),
                        ("La plupart d'entre nous ont voté contre.", "Most of us voted against it.", "The verb is nearly always in the third person, « ont ». « Avons » is possible but rare."),
                    ]),
            section("With a verb in « se »", "Avec un verbe pronominal",
                    "Ask what « se » stands for. « Elles se sont vues »: one sees someone, so « se » is a direct object and the participle agrees. "
                    "« Elles se sont parlé »: one speaks « à » someone, so it doesn't. « Se succéder », « se plaire », « se mentir », « se nuire », "
                    "and « se rendre compte » never agree.",
                    [
                        ("Elles se sont vues, mais elles ne se sont pas parlé.", "They saw each other, but they didn't speak."),
                        ("Trois directrices se sont succédé en un an.", "There were three directors in one year."),
                        ("Elle s'est rendu compte de son erreur.", "She realised her mistake."),
                    ]),
            section("C'est or ce sont", "« C'est » ou « ce sont »",
                    "Before a plural noun, and before « eux » or « elles », careful French prefers « ce sont ». « C'est » is common in speech. It is the "
                    "only choice before « nous » and « vous », and before a preposition.",
                    [
                        ("Ce sont elles qui ont trouvé la solution.", "They were the ones who found the solution."),
                        ("C'est nous qui avons tort.", "We're the ones who are wrong."),
                        ("C'est à eux de décider.", "It's up to them to decide."),
                    ]),
        ],
    ),
    lesson(
        "c2-speech", "Give a speech", "Prononcer un discours",
        "Open, pace, and end a speech for a wedding, a prize, or a farewell.",
        "Ouvrir, rythmer et conclure un discours de mariage, de remise de prix ou de départ.",
        "A French speech usually opens the same way. You greet the audience (« Mesdames, Messieurs »), thank them for coming, and say why you have "
        "the floor. Three figures of speech give it rhythm. An « anaphore » starts several sentences with the same words, and a « gradation » goes "
        "from a weak word to a strong one. A « question rhétorique » lets the audience answer in silence. Good written French avoids repetition, "
        "but a speech uses it to help the audience follow.",
        "discours honneur cérémonie remercier",
        [
            ("Mesdames, Messieurs, je vous remercie d'être venus si nombreux.", "Ladies and gentlemen, thank you all for coming in such numbers."),
            ("J'ai l'honneur d'ouvrir cette cérémonie.", "It is my honour to open this ceremony."),
            ("Je tiens à saluer le travail de toute l'équipe.", "I would like to pay tribute to the work of the whole team."),
            ("Ayons une pensée pour ceux qui nous ont quittés.", "Let us remember those who are no longer with us."),
            ("Qui aurait cru que nous serions ici ce soir ?", "Who would have thought we'd be here tonight?", ["Qui aurait cru que nous serions ce soir ici ?"]),
            ("Levons nos verres à votre avenir !", "Let's raise our glasses to your future!"),
        ],
        [
            ("Oratrice", "Mes chers amis, nous avons douté, nous avons lutté, nous avons gagné.", "My dear friends, we doubted, we fought, we won."),
            ("Son frère", "Trois fois « nous avons » : ça ne fait pas trop ?", "« Nous avons » three times: isn't that too much?"),
            ("Oratrice", "Non, c'est voulu : ça donne le rythme.", "No, it's deliberate. It sets the rhythm."),
            ("Son frère", "Alors finis là-dessus, et lève ton verre !", "Then end on that, and raise your glass!"),
        ],
        [
            gap("Je vous remercie d'être venus si ___.", "Thank you for coming in such numbers.", ["nombreux", "nombre", "beaucoup"], "nombreux",
                "« Venir nombreux » is the set phrase, with an adjective that agrees with the people. « Si » can't go before « beaucoup » or a noun."),
            gap("J'ai le ___ de vous accueillir ce soir.", "It's my pleasure to welcome you this evening.", ["plaisir", "merci", "désir"], "plaisir",
                "« J'ai le plaisir de » opens a speech or an introduction. « J'ai le désir de » would mean that you'd like to, and « merci » doesn't follow « j'ai le ».",
                accept=["bonheur", "privilège"]),
            gap("C'est une bonne idée, une grande idée, une idée ___ !", "It's a good idea, a great idea, a brilliant idea!", ["géniale", "correcte", "acceptable"], "géniale",
                "A « gradation » gets stronger and stronger, so the last word has to be the strongest. « Correcte » and « acceptable » would bring "
                "the sentence down.",
                accept=["brillante", "formidable", "extraordinaire", "exceptionnelle", "lumineuse", "merveilleuse", "fantastique", "remarquable"]),
            reply("Et qui a rendu tout cela possible ?", "And who made all this possible?",
                  ["Vous, et vous seuls.", "Je ne sais pas du tout, je vais me renseigner.", "Ce n'est pas mon problème."], "Vous, et vous seuls.",
                  "You, and you alone.", "A speaker who asks this already has the answer, and gives it at once. The other two would leave the audience puzzled."),
            reply("Quelques mots pour les mariés ?", "A few words for the newlyweds?",
                  ["Volontiers ! Levons nos verres à leur bonheur.", "Volontiers ! Je vous prie d'agréer mes salutations distinguées.", "Volontiers ! Toutes mes condoléances."],
                  "Volontiers ! Levons nos verres à leur bonheur.", "With pleasure! Let's raise our glasses to their happiness.",
                  "A wedding speech ends with a toast. « Je vous prie d'agréer… » closes a formal letter, and « condoléances » are for a death."),
            build("Levons nos verres à votre avenir !", "Let's raise our glasses to your future!", extra=["pour"],
                why="A toast is « lever son verre à » someone or something. The imperative « levons » includes the speaker."),
            build("Je tiens à saluer le travail de toute l'équipe.", "I would like to pay tribute to the work of the whole team.", extra=["tout"],
                why="« Tenir à » + infinitive is to be keen to do something. « Équipe » is feminine: « toute l'équipe »."),
            translate("Ladies and gentlemen, thank you for coming.", "Mesdames et Messieurs, merci d'être venus.", accept=["Mesdames, Messieurs, merci d'être venus.",
                              "Mesdames et Messieurs, je vous remercie d'être venus.", "Mesdames, Messieurs, je vous remercie d'être venus.", "Mesdames et Messieurs, merci de votre présence.",
                              "Mesdames, Messieurs, merci de votre présence.", "Mesdames et Messieurs, merci pour votre présence.", "Mesdames, Messieurs, merci pour votre présence.",
                              "Mesdames et Messieurs, je vous remercie de votre présence.", "Mesdames, Messieurs, je vous remercie de votre présence.", "Mesdames et Messieurs, merci à vous d'être venus.",
                              "Mesdames, Messieurs, merci à vous d'être venus.", "Mesdames et Messieurs, nous vous remercions d'être venus.", "Mesdames, Messieurs, nous vous remercions d'être venus.",
                              "Mesdames et Messieurs, merci d'être là.", "Mesdames, Messieurs, merci d'être là."],
                why="For something already done, « merci de » takes « être » or « avoir » + past participle, and « venir » goes with « être »."),
        ],
        more=[
            section("Taking the floor", "Prendre la parole",
                    "Greet people in order of rank, the highest first, by title, and everyone else last: « Madame la Maire, chers collègues, chers "
                    "amis ». « Mesdames, Messieurs » and « Mesdames et Messieurs » are both right. « C'est avec » + feeling + « que » is a common "
                    "first line.",
                    [
                        ("Madame la Maire, chers collègues, chers amis, bonsoir.", "Madam Mayor, dear colleagues, dear friends, good evening.", "In Québec, « Madame la Mairesse » is usual. In France, you'll also hear « Madame le Maire »."),
                        ("C'est avec une grande émotion que je prends la parole.", "It is with great emotion that I speak to you."),
                        ("Permettez-moi de saluer nos invités.", "Allow me to welcome our guests."),
                    ]),
            section("Three figures for rhythm", "Trois figures pour le rythme",
                    "The first example repeats its opening words (« anaphore »), the second goes from weak to strong (« gradation »), and the third "
                    "asks a question that everyone in the room can answer (« question rhétorique »).",
                    [
                        ("Nous voulons la paix, nous voulons la justice, nous voulons vivre ensemble.", "We want peace, we want justice, we want to live together."),
                        ("Je l'ai demandé, je l'ai réclamé, je l'ai exigé.", "I asked for it, I called for it, I demanded it."),
                        ("Allons-nous rester les bras croisés ?", "Are we going to stand by and do nothing?"),
                    ]),
            section("The last words", "Le mot de la fin",
                    "End with a toast, a wish, or a cheer. « Que » + subjonctif (subjunctive) at the start of a sentence makes a wish. « Vive » cheers "
                    "someone or something, and it usually stays singular: « vive les mariés ! »",
                    [
                        ("Vive les mariés !", "Here's to the newlyweds!"),
                        ("Que cette année vous apporte la santé et la joie !", "May this year bring you health and joy!", ["Que cette année vous apporte la joie et la santé !"]),
                        ("Il ne me reste plus qu'à vous souhaiter une belle soirée.", "It only remains for me to wish you a lovely evening."),
                    ]),
        ],
    ),
    lesson(
        "c2-no-article", "When French drops the article", "L'absence d'article",
        "Know when to leave the article out, and what changes when it's there.",
        "Savoir quand supprimer l'article, et ce qui change quand il est là.",
        "French puts an article before almost every noun, but some constructions have none. After « avec » and « sans », a bare noun says how "
        "something is done: « avec patience », « sans bruit ». Add an adjective and the article usually comes back: « avec une patience infinie ». "
        "A thing normally keeps its article after « avec »: « un café avec du lait », but « sans lait ». « Par » with no article counts: « trois "
        "fois par semaine ». And a noun placed beside a name to say who or what it is often has none: « Paris, capitale de la France ».",
        "patience bruit capitale article",
        [
            ("Il a répondu avec patience à toutes nos questions.", "He patiently answered all our questions.", ["Il a répondu à toutes nos questions avec patience."]),
            ("Elle a écouté avec une patience infinie.", "She listened with endless patience."),
            ("Ils sont partis sans bruit.", "They left without a sound."),
            ("Elle s'entraîne trois fois par semaine.", "She trains three times a week."),
            ("Québec, capitale de la province, a été fondée en 1608.", "Québec City, the capital of the province, was founded in 1608."),
            ("Il a pris congé sans dire un mot.", "He took his leave without a word."),
        ],
        [
            ("Touriste", "Vous faites cette visite tous les jours ?", "Do you give this tour every day?"),
            ("Guide", "Deux fois par jour, avec plaisir et sans micro !", "Twice a day, with pleasure and without a microphone!"),
            ("Touriste", "Et avec un enthousiasme incroyable !", "And with incredible enthusiasm!"),
            ("Guide", "Merci ! Voici Lyon, ancienne capitale des Gaules.", "Thank you! This is Lyon, the former capital of Gaul."),
        ],
        [
            gap("Elle nous a aidés avec ___ gentillesse rare.", "She helped us with rare kindness.", ["une", "la", "de"], "une",
                "An adjective after the noun brings the article back: « avec gentillesse », but « avec une gentillesse rare »."),
            gap("Il a accepté avec ___.", "He accepted with pleasure.", ["plaisir", "le plaisir", "un plaisir"], "plaisir",
                "After « avec », a noun with no article says how something is done. « Un plaisir » would need an adjective: « avec un plaisir évident »."),
            gap("Le loyer est de 800 euros ___ mois.", "The rent is 800 euros a month.", ["par", "pour", "dans"], "par",
                "« Par » + noun with no article says how much for each month, week, or person."),
            gap("Victor Hugo, ___ des Misérables, est né à Besançon.", "Victor Hugo, author of Les Misérables, was born in Besançon.", ["auteur", "un auteur", "d'auteur"], "auteur",
                "Between commas, the noun that says who someone is can do without its article. « L'auteur » is right too. « Un auteur » would mean that the book had several.",
                accept=["l'auteur"]),
            reply("Tu as fait tout ça sans aide ?", "Did you do all that without help?",
                  ["Oui, sans l'aide de personne.", "Oui, sans de l'aide et sans du matériel non plus.", "Oui, sans une aide."], "Oui, sans l'aide de personne.",
                  "Yes, without anyone's help.", "« Sans » alone takes a bare noun: « sans aide ». When you say whose help it is, « l' » comes back. « Sans de l'aide » isn't said."),
            reply("Comment a-t-elle réagi ?", "How did she react?",
                  ["Avec un calme surprenant.", "Avec calme surprenant, comme elle le fait toujours.", "Avec le calme."], "Avec un calme surprenant.",
                  "With surprising calm.", "« Avec calme » has no article, but « avec un calme surprenant » needs one, because of the adjective."),
            build("Elle a écouté avec une patience infinie.", "She listened with endless patience.", extra=["la"],
                why="With an adjective, « avec » takes « un » or « une ». Without one, you'd say « avec patience »."),
            build("Elle s'entraîne trois fois par semaine.", "She trains three times a week.", extra=["une"],
                why="« Par » takes a noun with no article when it means each. English has 'a' here."),
            translate("They left without a sound.", "Ils sont partis sans bruit.", accept=["Ils sont partis sans faire de bruit.", "Elles sont parties sans bruit.", "Elles sont parties sans faire de bruit.",
                              "Ils sont partis sans un bruit.", "Elles sont parties sans un bruit.", "Ils sont partis en silence.", "Elles sont parties en silence.", "Ils partirent sans bruit.", "Elles partirent sans bruit."],
                why="« Sans » + noun with no article. « Sans un bruit » is possible too, and stronger: not a single sound."),
        ],
        more=[
            section("Sans and ni", "Avec « sans » et « ni »",
                    "« Sans » and « ni… ni » drop « un », « une », « du », « de la », and « des »: « sans sucre », « ni thé ni café ». After « être "
                    "», the article stays: « ce n'est ni du thé ni du café ». After « sans », the meaning decides between singular and plural. A "
                    "tree has many leaves, so « un arbre sans feuilles », but a question has one answer: « sans réponse ».",
                    [
                        ("Je prends mon café sans sucre.", "I take my coffee without sugar."),
                        ("Il ne boit ni thé ni café.", "He drinks neither tea nor coffee.", ["Il ne boit ni café ni thé."]),
                        ("Un arbre sans feuilles se dressait dans la cour.", "A tree with no leaves stood in the courtyard."),
                    ]),
            section("Beside a name", "En apposition",
                    "Set between commas, a noun with no article adds a description: « Marie Curie, physicienne et chimiste ». With « le » or « la », it "
                    "says which person we mean: « Louis, le frère de ma voisine ». It can also open the sentence.",
                    [
                        ("Marie Curie, physicienne et chimiste, a reçu deux prix Nobel.", "Marie Curie, a physicist and chemist, won two Nobel Prizes."),
                        ("Louis, le frère de ma voisine, est pilote.", "Louis, my neighbour's brother, is a pilot."),
                        ("Simple employé, il est devenu directeur.", "He started as an ordinary employee and became director."),
                    ]),
            section("En, set phrases, and lists", "« En », locutions et énumérations",
                    "« En » is nearly always followed by a bare noun: « en colère ». With an adjective, some phrases keep it (« en mauvais état », "
                    "« en pleine forme »), and others change the preposition: « dans une colère noire ». Many set phrases have no article ("
                    "« prendre congé », « rendre service »), and a story can leave the articles out of a list to speed it up.",
                    [
                        ("Il est entré dans une colère noire.", "He flew into a rage."),
                        ("Elle nous a rendu service plus d'une fois.", "She has helped us more than once.", ["Elle nous a plus d'une fois rendu service."]),
                        ("Hommes, femmes, enfants, tous dansaient.", "Men, women, children, everyone was dancing."),
                    ]),
        ],
    ),
    lesson(
        "c2-free-indirect", "Free indirect speech", "Le style indirect libre",
        "Recognise a character's thoughts inside the narration, and the special uses of tenses in history books and novels.",
        "Reconnaître les pensées d'un personnage dans le récit et les emplois particuliers des temps chez les historiens et les romanciers.",
        "Novels often give a character's thoughts with no « il pensa que » and no quotation marks: « Elle relut la lettre. "
        "Qu'allait-elle répondre ? » The narrator still says « elle », but the question is hers. This is « le style indirect "
        "libre ». The tenses move back as in reported speech: the imparfait (past, a description or a habit) for what she thinks now, the "
        "conditionnel (would do) for what comes later. Look for questions, exclamations, and spoken words such as « décidément » "
        "in the middle of the story. If you miss them, you may take a character's opinion for the author's.",
        "récit personnage pensée narrateur",
        [
            ("Elle relut la lettre. Qu'allait-elle répondre ?", "She read the letter again. What was she going to answer?"),
            ("Il soupira. Décidément, rien ne marchait aujourd'hui !", "He sighed. Nothing was going right today, was it!"),
            ("Elle hésita : demain, il serait trop tard.", "She hesitated. Tomorrow would be too late."),
            ("Né en 1802, Victor Hugo mourra en 1885.", "Born in 1802, Victor Hugo died in 1885.", "A « futur historique »: the historian looks ahead from 1802."),
            ("Dix ans plus tard, elle deviendra ministre.", "Ten years later, she would become a minister."),
            ("Le lendemain, il quittait la ville pour toujours.", "The next day, he left the town for ever.", "An « imparfait narratif »: one finished event, told as if you were watching it."),
        ],
        [
            ("Élève", "« Quelle journée ! Et demain, ce serait pire. » C'est l'auteure qui parle ?", "« Quelle journée ! Et demain, ce serait pire. » Is that the author speaking?"),
            ("Professeur", "Non, c'est son héroïne. L'auteure nous met dans sa tête.", "No, it's her heroine. The author puts us inside her head."),
            ("Élève", "Pourtant, il n'y a ni guillemets ni « pensa-t-elle ».", "But there are no quotation marks and no « pensa-t-elle »."),
            ("Professeur", "Justement. Regardez l'exclamation, puis le conditionnel.", "Exactly. Look at the exclamation, then at the conditionnel."),
        ],
        [
            gap("Elle ferma la porte. Demain, elle ___ tout à sa mère.", "She closed the door. Tomorrow she would tell her mother everything.", ["dirait", "dira", "disait"], "dirait",
                "She is thinking of the next day, and the story is in the past, so the futur moves back to the conditionnel. « Disait » wouldn't look ahead.",
                accept=["raconterait", "avouerait", "révélerait", "confierait"]),
            gap("Il regarda sa montre. Que ___-elle ? Elle avait une heure de retard.", "He looked at his watch. What was she doing? She was an hour late.", ["faisait", "fait", "fera"], "faisait",
                "The question is in his head, in the past, so the présent (present tense) of his thought becomes the imparfait. « Fait » would need quotation marks.",
                accept=["fabriquait"]),
            gap("Né en 1802, Victor Hugo ___ en 1885.", "Born in 1802, Victor Hugo died in 1885.", ["mourra", "mourir", "meure"], "mourra",
                "The « futur historique » takes the date of birth as its starting point and looks ahead. It's the futur simple (will do). « Mourir » is the infinitive, and « meure » the subjonctif (subjunctive), which nothing here calls for.",
                accept=["meurt", "mourut", "est mort", "mourait", "mourrait", "s'éteindra", "décédera"]),
            reply("« Il rentra. Encore cette musique ! » Qui se plaint ?", "« Il rentra. Encore cette musique ! » Who is complaining?",
                  ["Le personnage, dans sa tête.", "L'auteur, qui n'aime pas la musique de ses voisins.", "Personne, il n'y a pas de guillemets."], "Le personnage, dans sa tête.",
                  "The character, in his head.", "The exclamation in the middle of the story is the character's own thought. Free indirect speech needs no quotation marks."),
            reply("Pourquoi écrire « il perdra la guerre » ? C'est du passé !", "Why write « il perdra la guerre »? It's in the past!",
                  ["L'historienne se place avant la défaite et regarde la suite.", "L'historienne croit que la guerre n'est pas encore terminée aujourd'hui.", "L'historienne se trompe de temps."],
                  "L'historienne se place avant la défaite et regarde la suite.", "The historian places herself before the defeat and looks at what follows.",
                  "The « futur historique » tells what came later, seen from a moment in the past. It's common in biographies and history books, and it isn't a mistake."),
            build("Elle relut la lettre. Qu'allait-elle répondre ?", "She read the letter again. What was she going to answer?", extra=["va"],
                why="Her thought was « Que vais-je répondre ? ». In the story, « vais » becomes « allait » and « je » becomes « elle »."),
            build("Dix ans plus tard, elle deviendra ministre.", "Ten years later, she would become a minister.", extra=["devienne"],
                why="French can use the futur simple here to look ahead from a point in the past. English says 'would become'."),
            translate("What was she going to say?", "Qu'allait-elle dire ?", accept=["Qu'est-ce qu'elle allait dire ?", "Elle allait dire quoi ?",
                              "Qu'allait-elle raconter ?", "Qu'allait-elle répondre ?", "Qu'est-ce qu'elle allait répondre ?"],
                why="In a story, this can be the character's own question. The « va » of her thought has become « allait »."),
        ],
        more=[
            section("Three ways to give a thought", "Trois façons de rapporter une pensée",
                    "Direct speech quotes the exact words. Indirect speech puts them after « que ». Free indirect speech keeps the tenses and the person of "
                    "indirect speech, and the exclamation marks and the tone of direct speech.",
                    [
                        ("Il pensa : « Je suis perdu ! »", "He thought, 'I'm lost!'", "Direct."),
                        ("Il pensa qu'il était perdu.", "He thought that he was lost.", "Indirect."),
                        ("Il s'arrêta. Il était perdu !", "He stopped. He was lost!", "Free indirect."),
                    ]),
            section("In Madame Bovary", "Dans Madame Bovary",
                    "Flaubert's novel (1857) made this style famous. In these lines, nobody is quoted, but it is Emma who finds that her life has let her "
                    "down. The narrator doesn't say that he agrees.",
                    [
                        ("N'importe ! elle n'était pas heureuse, ne l'avait jamais été.", "No matter! She wasn't happy, and never had been."),
                        ("Oh ! quelle impossibilité !", "Oh, how impossible it was!"),
                        ("Rien, d'ailleurs, ne valait la peine d'une recherche ; tout mentait !", "Besides, nothing was worth looking for; everything was a lie!"),
                    ]),
            section("Narrative uses of tenses", "Les emplois narratifs des temps",
                    "The « futur historique » looks ahead from the past: this is what came next. The « imparfait narratif » is an exception to the "
                    "usual rule. With a precise date or time, it tells one finished event, and makes it stand out.",
                    [
                        ("La ville ne s'en remettra jamais.", "The city would never recover."),
                        ("Elle publiera encore trois romans.", "She would go on to publish three more novels."),
                        ("À midi pile, le train entrait en gare.", "At twelve on the dot, the train pulled into the station."),
                    ]),
        ],
    ),
]
