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
                    "French style dislikes repeating a noun, so the press swaps in a set alternative: « l'Hexagone » for France, « "
                    "la capitale » for Paris, « le locataire de l'Élysée » for the President. « La Belle Province » for Québec is "
                    "mostly used elsewhere; in Québec itself it's often felt to be a cliché. Learn to recognise these names, or a "
                    "short article can seem to be about four different things.",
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
                        ("Le préavis prend effet à compter de la réception de la lettre.", "The notice period starts from receipt of the letter."),
                        ("La garantie s'applique sous réserve d'une utilisation normale.", "The warranty applies subject to normal use."),
                    ]),
            section("The présent that gives orders", "Le présent qui oblige",
                    "A law or a contract rarely says « doit ». The présent is enough to set an obligation: « l'employeur informe le "
                    "salarié » means the employer must inform the employee. « Est tenu de » (is required to) and « il appartient à » (it is "
                    "for… to) say the same more explicitly.",
                    [
                        ("Le vendeur remet à l'acheteur une copie de l'acte.", "The seller gives the buyer a copy of the deed.",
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
        "A figure of speech says more, less, or something other than what you mean. French speakers learn the names at school. "
        "Euphemism softens (« il nous a quittés » for he died). Hyperbole exaggerates (« je meurs de faim »). Litotes says less to "
        "mean more (« ce n'est pas mauvais » for it's good). An oxymoron joins opposites (« cette obscure clarté », Corneille). "
        "You'll meet them in speeches, ads, and the press, and in everyday talk.",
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
                    "Euphemisms are everywhere in public language: « un plan social » for job cuts, « le troisième âge » for old age, « un demandeur "
                    "d'emploi » for someone out of work, « disparaître » for to die. Spotting them is part of reading the press critically.",
                    [
                        ("L'entreprise annonce un plan social.", "The company announces job cuts."),
                        ("Elle a disparu à l'âge de 90 ans.", "She died at the age of 90."),
                        ("Il est demandeur d'emploi depuis six mois.", "He's been out of work for six months.",
                         ["Il est depuis six mois demandeur d'emploi."]),
                        ("La mairie organise des activités pour le troisième âge.", "The town hall organises activities for older people.", "« Le troisième âge », the third age, softens « les vieux »."),
                    ]),
            section("Saying more or saying less", "Exagérer ou dire moins",
                    "Hyperbole and litotes pull in opposite directions. Hyperbole is the everyday one: « c'est la fin du monde », « j'ai attendu "
                    "des siècles ». Litotes works like 'not bad' in English: a negative that means a strong positive, as in « ce n'est pas donné » "
                    "(it's expensive) or « il n'est pas idiot » (he's clever).",
                    [
                        ("J'ai attendu des siècles chez le médecin.", "I waited for ages at the doctor's."),
                        ("Ce n'est pas la fin du monde.", "It's not the end of the world.", "The hyperbole, denied: it isn't that serious."),
                        ("Ce n'est pas donné, ce vin.", "This wine isn't cheap.", "Litotes: « pas donné » means expensive."),
                        ("Il n'est pas idiot, ce garçon.", "He's no fool, that boy."),
                    ]),
        ],
    ),
    lesson(
        "c2-famous-lines", "Catch famous lines", "Reconnaître les citations célèbres",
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
                why="Pascal plays on two senses: « ses raisons » are motives, and « la raison » is reason. You « connaître » a "
                    "thing; « savoir » is for facts and skills."),
            build("Après nous, le déluge.", "After us, the flood.", extra=["pluie"],
                why="« Le déluge » is the biblical Flood, so no ordinary rain will do."),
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
        "situation), « éminent » (distinguished) and « imminent » (about to happen). Native speakers mix them up too, and the slip is noticed. "
        "A pleonasm says the same thing twice: « monter en haut », « prévoir à l'avance ». Some are common in speech, but "
        "careful writing leaves out the extra words. Usage guides also advise against « voire même », since « voire » already means and even.",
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
                why="You « perpétuer » a tradition, and « perpétrer » a crime."),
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
        "c2-one-phrase-words", "Words that live in one phrase", "Les mots d'une seule expression",
        "Recognise old words that survive in set phrases, and use those phrases in the right register.",
        "Reconnaître des mots anciens qui survivent dans des locutions, et employer celles-ci dans le bon registre.",
        "Some words, or meanings of words, survive in a single phrase. In « avoir maille à partir », « maille » is an old coin of the lowest value and « partir » still means to share: nobody can "
        "split such a coin, so people quarrel. « Escient » lives on in « à bon escient », « ambages » in « sans ambages », « insu » in « à l'insu de ». You can't use these words "
        "elsewhere, so learn the whole phrase. Most belong to careful or written French.",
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
                    "The law and the Church left many of them. « L'amende honorable » was a public confession of a crime. « Le chapitre » is the assembly of monks or canons, where some had a voice and "
                    "others hadn't. « Fi ! » was a cry of disgust, and « faire fi de » is to treat something as if it were worth nothing.",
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
                "In the imparfait (past, a scene or a habit), the ending -ait was written -oit: il étoit. « Étoient » is the old form of « étaient ».",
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
]
