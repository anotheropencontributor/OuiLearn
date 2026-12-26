from model import lesson, section, gap, reply, build, translate

LESSONS = [
    lesson(
        "c1-register", "Switch registers", "Changer de registre",
        "Say the same thing formally, neutrally and casually.",
        "Dire la même chose dans un registre soutenu, courant ou familier.",
        "French changes its words with the person in front of you. « Je l'ignore » is « soutenu » (formal, mostly written), « je ne "
        "sais pas » is « courant » (right anywhere), and « je sais pas », or « chais pas » said fast, is « familier » (between "
        "friends). The grammar moves with the vocabulary: « une voiture » becomes « une bagnole », « se dépêcher » becomes « se "
        "grouiller », and the « ne » disappears. The trap is mixing levels. One « bagnole » in a covering letter stands out at "
        "once, and so does « je vous saurais gré » in a text to a friend. When in doubt, stay with « courant ».",
        "voiture travail argent manger dormir",
        [
            ("Je vous saurais gré de bien vouloir me répondre.", "I would be grateful if you would kindly reply.", "Soutenu: letters and very formal requests."),
            ("Pourriez-vous me répondre, s'il vous plaît ?", "Could you reply, please?", "Courant."),
            ("Tu me réponds, hein ?", "You'll get back to me, right?", "Familier."),
            ("Il est décédé l'an dernier.", "He passed away last year.", "Soutenu; « il est mort » is courant."),
            ("J'ai pas un rond.", "I'm broke.", "Familier for « je n'ai pas d'argent »."),
            ("On se grouille, on va rater le train !", "Hurry up, we'll miss the train!", "Familier for « dépêchons-nous »."),
        ],
        [
            ("Collègue", "Vous auriez un moment à m'accorder ?", "Would you have a moment to spare?"),
            ("Directeur", "Bien sûr, je vous écoute.", "Of course, go ahead."),
            ("Le même collègue, à un ami", "T'aurais deux minutes ? J'ai un truc à te dire.", "Got two minutes? I need to tell you something."),
            ("L'ami", "Vas-y, balance.", "Go on, spit it out."),
        ],
        [
            gap("En registre soutenu, « il est mort » devient « il est ___ ».", "In formal register, 'he died' becomes 'he passed away'.", ["décédé", "crevé", "parti"], "décédé",
                "« Décéder » is the formal verb, the one official documents use; « crever » is crude and rude when said of people. « Parti » is a gentle way to say it, not a formal one."),
            gap("Je vous saurais ___ de bien vouloir me répondre.", "I would be grateful if you would kindly reply.", ["gré", "merci", "reconnaissant"], "gré",
                "The fixed formula is « savoir gré à quelqu'un de »."),
            gap("Dépêche-toi ! → Familier : ___-toi !", "Hurry up! → Casual: Get a move on!", ["Grouille", "Hâte", "Lève"], "Grouille",
                "« Se grouiller » is the casual equivalent; « se hâter » is literary, and « lève-toi » means get up.",
                accept=["Magne", "Bouge", "Remue", "Dégrouille", "Active"]),
            reply("Vous auriez un moment à m'accorder ?", "Would you have a moment to spare?",
                  ["Bien sûr, je vous écoute.", "Vas-y, balance.", "Ouais, quoi ?"], "Bien sûr, je vous écoute.",
                  "Of course, go ahead.", "A formal question gets an answer in the same register."),
            reply("T'as pas deux euros à me prêter ?", "Got two euros you could lend me?",
                  ["Désolé, j'ai pas un rond.", "Je regrette de ne pouvoir accéder à votre demande.", "Je vous saurais gré de ne pas insister."], "Désolé, j'ai pas un rond.",
                  "Sorry, I'm broke.", "A casual question gets a casual answer. The other two are correct French, but they belong in an official letter."),
            build("Je vous saurais gré de bien vouloir me répondre.", "I would be grateful if you would kindly reply.", extra=["que"],
                why="« Savoir gré à quelqu'un de » is followed by an infinitive, so there's no « que »."),
            build("On se grouille, on va rater le train !", "Hurry up, we'll miss the train!", extra=["grouiller"],
                why="« On » takes the third person: « on se grouille »."),
            translate("I'm broke. (casual)", "J'ai pas un rond.", accept=["Je n'ai pas un rond.", "Je suis fauché.", "J'ai plus un rond.", "Je suis fauchée.",
                              "J'ai pas une thune.", "J'ai plus une thune.", "Je suis à sec.", "J'ai pas une cenne.", "J'ai plus une cenne.",
                              "J'ai pas un sou.", "J'ai pas de fric.", "J'ai plus de fric.", "J'ai plus un sou.", "Je n'ai plus un rond."],
                why="Dropping the « ne » is part of the casual register. In Québec, « j'ai pas une cenne » means the same."),
        ],
        more=[
            section("Register ladders", "Les échelles de registre",
                    "The same idea often has three words, from « soutenu » to « familier »: « demeurer / habiter / crécher », « un "
                    "ouvrage / un livre / un bouquin », « être las / être fatigué / être crevé ». The casual word can change with "
                    "the region.",
                    [
                        ("Il demeure à Lyon.", "He resides in Lyon.", "Soutenu in France; an ordinary word in Québec."),
                        ("Il habite à Lyon.", "He lives in Lyon.", "Courant."),
                        ("Il crèche à Lyon.", "He's living in Lyon.", "Familier, and said in France."),
                        ("Je suis crevé.", "I'm knackered.", "Familier for « je suis très fatigué »."),
                        ("Tu m'as prêté un bouquin génial.", "You lent me a brilliant book.", "Familier for « un livre »."),
                        ("Mon char est encore au garage.", "My car's in the garage again.", "Familier in Québec for « ma voiture ». In France, « un char » is a tank."),
                    ]),
            section("Inversion and ne", "L'inversion et le « ne »",
                    "Formal French asks questions by inversion (« Avez-vous… ? ») and keeps every « ne ». With a few verbs, the "
                    "most careful French leaves out « pas » instead: « je ne saurais dire », « je n'ose y penser ». The « ne » "
                    "alone already makes these negative.",
                    [
                        ("Avez-vous pris connaissance du dossier ?", "Have you read the file?"),
                        ("Je ne saurais vous dire.", "I couldn't tell you."),
                        ("Je n'ose imaginer sa réaction.", "I dare not imagine his reaction."),
                        ("Que voulez-vous dire par là ?", "What do you mean by that?"),
                    ]),
        ],
    ),
    lesson(
        "c1-persuade", "Persuade", "Convaincre",
        "Win people over with formal persuasive language.",
        "Convaincre dans une langue soutenue.",
        "Formal French persuades by hiding the speaker. Where English says 'I think we must', it uses impersonal phrases that make "
        "an opinion sound like a fact: « il est indéniable que » (it is undeniable that), « force est de constater que » (one has "
        "to admit that). « Il convient de » + infinitive says what should be done without saying who thinks so. A rhetorical "
        "question (« Comment ne pas voir que… ? ») leaves the listener only one answer, and « nous » makes everyone responsible.",
        "convaincre constater convenir enjeu aggraver",
        [
            ("Force est de constater que la situation s'aggrave.", "One has to admit that the situation is getting worse."),
            ("Il convient de prendre des mesures rapidement.", "Steps should be taken quickly."),
            ("Il est indéniable que ce projet a des avantages.", "It is undeniable that this project has advantages."),
            ("Comment ne pas voir que nous sommes tous concernés ?", "How can we fail to see that this concerns us all?"),
            ("L'enjeu est de taille.", "The stakes are high."),
            ("Nous ne pouvons plus nous permettre d'attendre.", "We can no longer afford to wait."),
        ],
        [
            ("Élue", "Force est de constater que nos rues ne sont pas adaptées aux cyclistes. Il convient de les repenser.", "We have to admit that our streets aren't suitable for cyclists. They need to be redesigned."),
            ("Opposant", "Encore faut-il que les habitants le veuillent.", "Only if the residents want it, though."),
            ("Élue", "Justement : 70 % d'entre eux le demandent.", "Exactly: 70% of them are asking for it."),
            ("Opposant", "Je vous l'accorde, mais à quel prix ?", "I grant you that, but at what cost?"),
        ],
        [
            gap("___ est de constater que le projet a échoué.", "One has to admit that the project has failed.", ["Force", "Il", "C'"], "Force",
                "The fixed expression is « force est de constater que »."),
            gap("Il ___ de rappeler les faits.", "The facts should be recalled.", ["convient", "faut", "doit"], "convient",
                "« Il convient de » + infinitive is the formal way to say what should be done. « Il faut » and « il doit » take the infinitive without « de ».",
                accept=["importe", "conviendrait"]),
            gap("Je vous l'___, mais ce n'est pas suffisant.", "I grant you that, but it isn't enough.", ["accorde", "accepte", "approuve"], "accorde",
                "« Je vous l'accorde » concedes a point in debate. You can « accepter » or « approuver » an idea, but not with « vous » as well."),
            gap("Encore ___-il que les moyens suivent.", "Provided, of course, the resources follow.", ["faut", "doit", "peut"], "faut",
                "« Encore faut-il que » + subjunctive adds a condition that may not be met."),
            reply("Ce projet coûte trop cher.", "This project is too expensive.",
                  ["Certes, mais l'enjeu est de taille.", "Certes, donc l'enjeu est de taille.", "Certes, encore faut-il que l'enjeu est de taille."], "Certes, mais l'enjeu est de taille.",
                  "Admittedly, but the stakes are high.", "« Certes » concedes, then « mais » answers. « Donc » would draw a conclusion from the cost, and « encore faut-il que » needs the subjunctive."),
            build("Force est de constater que la situation s'aggrave.", "One has to admit that the situation is getting worse.", extra=["faut"],
                why="The set phrase starts with « force », a noun with no article. « Il faut » would take the infinitive without « "
                    "de »."),
            build("Nous ne pouvons plus nous permettre d'attendre.", "We can no longer afford to wait.", extra=["pas"],
                why="« Ne… plus » is already the whole negation, so there's no « pas »."),
            translate("The stakes are high.", "L'enjeu est de taille.", accept=["Les enjeux sont importants.", "L'enjeu est important.", "Les enjeux sont élevés.",
                              "Les enjeux sont de taille.", "Les enjeux sont considérables.", "L'enjeu est considérable."],
                why="« L'enjeu » is what is at stake, and « de taille » means considerable."),
        ],
        more=[
            section("Anticipating objections", "Anticiper les objections",
                    "Name the objection before your opponent does: « On m'objectera que… », « Certains diront que… », then answer it.",
                    [
                        ("On m'objectera que c'est trop cher.", "People will object that it's too expensive."),
                        ("Certains diront que c'est utopique.", "Some will say it's utopian."),
                        ("Or, les chiffres prouvent le contraire.", "Yet the figures prove the opposite."),
                        ("C'est précisément là que réside le problème.", "That is precisely where the problem lies."),
                    ]),
            section("Calls to action", "Appeler à l'action",
                    "End persuasive speech with a clear, shared call: « Il nous appartient de… » (it is up to us to), « Il est temps de… ».",
                    [
                        ("Il nous appartient d'agir.", "It is up to us to act."),
                        ("Il est grand temps de changer de cap.", "It is high time we changed course."),
                        ("Ne laissons pas passer cette occasion.", "Let us not miss this opportunity."),
                    ]),
        ],
    ),
    lesson(
        "c1-presentation", "Give a presentation", "Faire un exposé",
        "Structure a talk and guide the audience through it.",
        "Structurer un exposé et guider l'auditoire.",
        "A French audience expects a plan, usually in two or three parts, and expects to hear it at the start: « Dans un premier "
        "temps…, dans un second temps…, enfin… ». Then say aloud each time you move on: « J'en viens maintenant à… », « Ce qui "
        "m'amène à… ». It may feel heavy-handed to an English speaker, but in French it's what makes a talk easy to follow. End "
        "with « Je vous remercie de votre attention ».",
        "exposé partie aborder présenter conclusion graphique",
        [
            ("Dans un premier temps, je présenterai le contexte.", "First, I will present the background."),
            ("Dans un second temps, nous verrons les résultats.", "Secondly, we will look at the results."),
            ("J'en viens maintenant à la question du financement.", "I now come to the question of funding."),
            ("Ce qui m'amène à mon dernier point.", "Which brings me to my last point."),
            ("Comme vous pouvez le constater sur ce graphique…", "As you can see from this chart…"),
            ("Je vous remercie de votre attention.", "Thank you for your attention."),
        ],
        [
            ("Intervenante", "Mon exposé s'articulera autour de trois axes. J'aborderai d'abord l'origine du projet, puis ses résultats et ses perspectives.", "My presentation will be structured around three main points. I'll start with the origins of the project, then turn to its results and its prospects."),
            ("Intervenante", "J'en viens maintenant aux résultats. Comme vous pouvez le constater, le nombre de visiteurs a doublé.", "I now come to the results. As you can see, the number of visitors has doubled."),
            ("Auditeur", "Excusez-moi, doublé par rapport à quelle année ?", "Excuse me, doubled compared with which year?"),
            ("Intervenante", "Par rapport à l'année des travaux. Le musée était fermé six mois sur douze.", "Compared with the year of the building work. The museum was closed for six months out of twelve."),
            ("Auditeur", "Ah. Voilà qui nuance un peu le graphique.", "Ah. That puts the chart in a slightly different light."),
        ],
        [
            gap("Dans un premier ___, je rappellerai les faits.", "First, I will recall the facts.", ["temps", "moment", "lieu"], "temps",
                "The set phrase is « dans un premier temps ». « Lieu » goes in « en premier lieu », with « en » and no article."),
            gap("J'en ___ maintenant à notre proposition.", "I now come to our proposal.", ["viens", "vais", "passe"], "viens",
                "« J'en viens à » announces the next point. « Je passe à » does too, but without « en ».",
                accept=["arrive"]),
            gap("Mon exposé s'___ autour de deux axes.", "My talk will be structured around two main points.", ["articulera", "étendra", "appuiera"], "articulera",
                "« S'articuler autour de » means to be structured around. « S'étendre » and « s'appuyer » take « sur ».",
                accept=["organisera", "structurera"]),
            reply("Pourriez-vous préciser ce chiffre ?", "Could you clarify that figure?",
                  ["Bien sûr. Il s'agit du chiffre d'affaires annuel.", "Bien sûr. J'en viens au chiffre d'affaires annuel.", "Bien sûr. Je vous remercie de votre attention."], "Bien sûr. Il s'agit du chiffre d'affaires annuel.",
                  "Of course. It's the annual turnover.", "« Il s'agit de » says what something is. « J'en viens à » moves on to a new point, and thanking the audience ends the talk."),
            build("Ce qui m'amène à mon dernier point.", "Which brings me to my last point.", extra=["amener"],
                why="« Ce qui » sums up what you've just said and is the subject of « amène »."),
            build("Je vous remercie de votre attention.", "Thank you for your attention.", extra=["à"],
                why="« Remercier » takes a direct object, so the person needs no « à ». What you thank them for follows « de » or « "
                    "pour »."),
            translate("Thank you for your attention.", "Je vous remercie de votre attention.",
                      accept=["Merci de votre attention.", "Merci pour votre attention.", "Je vous remercie pour votre attention."],
                why="« Remercier de » is the more formal choice; « merci pour » is common too."),
        ],
        more=[
            section("Handling questions", "Répondre aux questions",
                    "Buy yourself time and stay courteous: « C'est une excellente question », « Si je comprends bien votre "
                    "question… ». If you don't have the answer, say so and offer to send it: « je vous le communiquerai ».",
                    [
                        ("C'est une excellente question.", "That's an excellent question."),
                        ("Si je comprends bien, vous me demandez si…", "If I understand correctly, you're asking whether…"),
                        ("Je n'ai pas le chiffre exact en tête, mais je vous le communiquerai.", "I don't know the exact figure off the top of my head, but I'll send it to you."),
                        ("Cela dépasse un peu le cadre de mon exposé.", "That goes a little beyond the scope of my talk."),
                    ]),
            section("Describing data", "Décrire des données",
                    "The verbs of trends are « augmenter » and « progresser » (rise), « baisser » (fall), « chuter » (plummet), and "
                    "« se stabiliser » (level off). The amount follows « de », where English has 'by' or nothing: « les ventes ont "
                    "augmenté de 5 % ».",
                    [
                        ("Les ventes ont progressé de 12 % en un an.", "Sales grew by 12% in a year."),
                        ("Le chômage a chuté brutalement.", "Unemployment fell sharply."),
                        ("Les prix se sont stabilisés.", "Prices have levelled off."),
                        ("On observe une nette hausse depuis 2020.", "There has been a clear rise since 2020."),
                    ]),
        ],
    ),
    lesson(
        "c1-feedback", "Give tactful criticism", "Critiquer avec tact",
        "Give critical feedback without offending.",
        "Formuler une critique sans blesser.",
        "Start with something positive, then suggest rather than demand. « Je me permets de… » (literally, I take the liberty of) "
        "introduces a remark politely. The conditional turns an order into a suggestion: « il faudrait », not « il faut ». « Il "
        "serait souhaitable que » (it would be good if) takes the subjunctive. When « peut-être » opens the sentence, careful "
        "French puts the subject after the verb: « peut-être faudrait-il… » (perhaps we should…).",
        "remarque améliorer permettre",
        [
            ("Votre rapport est très complet ; je me permets toutefois une remarque.", "Your report is very thorough; I would, however, make one remark."),
            ("Il serait souhaitable que les délais soient respectés.", "It would be desirable for the deadlines to be met."),
            ("Peut-être faudrait-il revoir la conclusion.", "Perhaps the conclusion should be revisited."),
            ("Ce n'est pas tout à fait ce que j'attendais.", "It's not quite what I was expecting."),
            ("Il y a quelques points à améliorer.", "There are a few points to improve."),
            ("Je ne remets pas en cause votre travail, mais…", "I'm not questioning your work, but…"),
        ],
        [
            ("Manager", "Ta présentation était claire. Je me permets juste une remarque.", "Your presentation was clear. I'd just make one remark."),
            ("Employé", "Je t'écoute.", "Go ahead."),
            ("Manager", "Peut-être faudrait-il moins de texte sur les diapos.", "Perhaps there should be less text on the slides."),
            ("Employé", "C'est vrai, j'y ai pensé aussi. Je vais alléger.", "True, I thought so too. I'll cut it down."),
        ],
        [
            gap("Il serait souhaitable que vous ___ plus tôt.", "It would be desirable for you to arrive earlier.", ["arriviez", "arrivez", "arriverez"], "arriviez",
                "« Il serait souhaitable que » takes the subjunctive."),
            gap("Peut-être ___-il revoir le budget.", "Perhaps the budget should be revisited.", ["faudrait", "vaudrait", "conviendrait"], "faudrait",
                "« Peut-être faudrait-il » + infinitive. « Vaudrait » needs « mieux », and « conviendrait » needs « de ». After « peut-être » at the start of a sentence, formal French inverts.",
                accept=["faut"]),
            gap("Je me ___ de vous signaler une erreur.", "I'd like to point out a mistake.", ["permets", "permet", "permis"], "permets",
                "« Je me permets de » softens a remark."),
            reply("Qu'est-ce que tu penses de mon texte ? Vas-y doucement, c'est un premier jet.", "What do you think of my text? Go easy on me, it's a first draft.",
                  ["Il est bien écrit, mais la fin pourrait être plus courte.", "Il est bien écrit, mais tu dois couper la fin.", "La fin est beaucoup trop longue, à mon avis."], "Il est bien écrit, mais la fin pourrait être plus courte.",
                  "It's well written, but the ending could be shorter.", "Something positive first, then a suggestion in the conditional. « Tu dois » gives an order, and the last answer goes straight to the fault."),
            build("Il y a quelques points à améliorer.", "There are a few points to improve.", extra=["de"],
                why="« À » + infinitive says what remains to be done to something: « des points à améliorer »."),
            build("Peut-être faudrait-il revoir la conclusion.", "Perhaps the conclusion should be revisited.", extra=["que"],
                why="With « que », there's no inversion: « peut-être qu'il faudrait revoir la conclusion »."),
            translate("It's not quite what I was expecting.", "Ce n'est pas tout à fait ce que j'attendais.", accept=["Ce n'est pas exactement ce que j'attendais.", "C'est pas tout à fait ce que j'attendais.", "Ce n'est pas tout à fait ce à quoi je m'attendais.", "C'est pas tout à fait ce à quoi je m'attendais.",
                              "Ce n'est pas exactement ce à quoi je m'attendais.", "Ce n'est pas vraiment ce que j'attendais."],
                why="« Pas tout à fait » (not quite) softens the criticism. « Attendre » takes a direct object, so « ce que »."),
        ],
        more=[
            section("Receiving criticism", "Recevoir une critique",
                    "Gracious answers: « Merci pour ce retour », « Je prends note », « Vous avez raison, je n'y avais pas pensé ».",
                    [
                        ("Merci pour ce retour.", "Thanks for the feedback."),
                        ("Je prends note, je vais corriger ça.", "Noted, I'll fix that."),
                        ("Vous avez raison, je n'y avais pas pensé.", "You're right, I hadn't thought of that."),
                        ("Je comprends, mais permettez-moi d'expliquer mon choix.", "I understand, but allow me to explain my choice."),
                    ]),
            section("Saying no politely", "Refuser poliment",
                    "A refusal at work rarely comes as a bare « non ». « Je crains que » + subjunctive (I'm afraid that) and « je "
                    "ne suis pas en mesure de » (I'm not in a position to) soften it, and offering another time leaves the door "
                    "open.",
                    [
                        ("Je crains que ce ne soit pas possible.", "I'm afraid that won't be possible."),
                        ("Malheureusement, je ne suis pas en mesure de le faire.", "Unfortunately, I'm not in a position to do it."),
                        ("Ce n'est pas le bon moment, mais reparlons-en.", "It's not the right time, but let's talk about it again."),
                    ]),
        ],
    ),
    lesson(
        "c1-irony", "Irony and understatement", "Ironie et litote",
        "Recognise what people mean when they don't say it.",
        "Comprendre ce que les gens veulent dire sans le dire.",
        "French often says less than it means. This is the « litote »: « ce n'est pas bête » means that's clever, and in Corneille "
        "« je ne te hais point » (I do not hate you) means I love you. Irony says the opposite of what it means: « Bravo, c'est "
        "malin ! » comes after a mistake. The trap is the negative. « C'est pas faux » sounds lukewarm word for word, but the "
        "speaker is agreeing with you. Listen to the tone, and look at what has just happened.",
        "ironie faux",
        [
            ("C'est pas faux.", "Fair point. (literally: it's not false)"),
            ("Ce n'est pas bête, ton idée.", "That's a clever idea of yours.", "Litotes: « pas bête » means clever."),
            ("Bravo, c'est malin !", "Well done, that was smart! (ironic)"),
            ("C'est pas gagné.", "It's far from certain."),
            ("Il n'est pas très doué, hein.", "He's not exactly talented, is he?"),
            ("Elle n'est pas désagréable, cette petite ville.", "This little town is quite pleasant."),
        ],
        [
            ("Romain", "J'ai renversé du café sur l'ordinateur du patron.", "I spilled coffee on the boss's computer."),
            ("Agathe", "Ah, bravo. Très malin.", "Oh, well done. Very clever."),
            ("Romain", "Tu crois qu'il va m'en vouloir ?", "Do you think he'll hold it against me?"),
            ("Agathe", "Disons que ta promotion, c'est pas gagné.", "Let's say your promotion isn't exactly in the bag."),
        ],
        [
            gap("Ce n'est pas ___, ton idée : on gagne du temps.", "That's a clever idea of yours: it saves time.", ["bête", "intelligent", "malin du tout"], "bête",
                "« Pas bête » is litotes: it means clever.",
                accept=["idiot", "stupide"]),
            gap("Encore dix pages à traduire avant ce soir ? C'est pas ___.", "Another ten pages to translate by tonight? That's far from certain.", ["gagné", "perdu", "donné"], "gagné",
                "« C'est pas gagné » means it may well not work out. « C'est pas donné » is litotes too, but it means that something is expensive.",
                accept=["sûr", "certain"]),
            gap("Tu as cassé le vase ? Bravo, c'est ___ !", "You broke the vase? Well done, very smart!", ["malin", "malheureux", "mauvais"], "malin",
                "« C'est malin ! » is ironic: it means that was stupid.",
                accept=["intelligent"]),
            reply("Il faudrait peut-être partir plus tôt pour éviter les bouchons.", "Maybe we should leave earlier to avoid the traffic.",
                  ["C'est pas faux.", "C'est pas donné.", "Bravo, c'est malin !"], "C'est pas faux.",
                  "Fair point.", "« C'est pas faux » agrees in a relaxed way. « C'est pas donné » means it's expensive, and « Bravo, c'est malin ! » would tell the other person they'd done something stupid."),
            gap("Il pleut depuis trois semaines. Superbe, l'___ !", "It's been raining for three weeks. Great summer!", ["été", "hiver", "automne"], "été",
                "Praising a summer that should be sunny is the irony; rain in winter or autumn is nothing to remark on."),
            build("Ce n'est pas bête, ton idée.", "That's a clever idea of yours.", extra=["malin"],
                why="« Pas bête » is praise. « Pas malin » would be a real criticism."),
            build("Elle n'est pas désagréable, cette petite ville.", "This little town is quite pleasant.", extra=["agréable"],
                why="Litotes denies the opposite: « pas désagréable » for quite pleasant. The thing you're talking about can "
                    "come at the end, after a comma."),
            translate("Fair point. (say it with a negative)", "C'est pas faux.", accept=["Ce n'est pas faux.", "Pas faux.", "T'as pas tort.", "Tu n'as pas tort.", "Vous n'avez pas tort."],
                why="Word for word it's 'it's not false', but it means you agree."),
        ],
        more=[
            section("Understatement in praise", "La litote dans le compliment",
                    "« Pas mal » can be high praise. In Québec you'll also hear « pas pire », which is « pas mal ». The trap is "
                    "« pas terrible »: it means not great, and it's a real criticism.",
                    [
                        ("Pas mal du tout, ton gâteau.", "Your cake's really good."),
                        ("Il ne chante pas trop mal.", "He's not a bad singer."),
                        ("Elle est pas pire, ta soupe !", "Your soup's pretty good!", "Québec, familier: « pas pire » is « pas mal »."),
                        ("Ce n'était pas terrible, le concert.", "The concert wasn't great."),
                        ("Je ne dis pas non.", "I wouldn't say no."),
                    ]),
            section("Mock politeness", "La fausse politesse",
                    "Over-polite phrasing can be a reproach: « Merci de m'avoir prévenu… » to someone who didn't.",
                    [
                        ("Merci de m'avoir prévenu, surtout.", "Thanks for letting me know, really. (you didn't)"),
                        ("Je t'en prie, fais comme chez toi.", "Please, make yourself at home. (when someone is too relaxed)"),
                        ("Tu es d'une ponctualité remarquable.", "Your punctuality is remarkable. (to someone late)"),
                    ]),
        ],
    ),
    lesson(
        "c1-connectors", "Advanced connectors", "Les connecteurs avancés",
        "Link complex ideas with precise, formal connectors.",
        "Relier des idées complexes avec des connecteurs précis et soutenus.",
        "A connector tells the reader how two ideas fit together, so the wrong one changes the argument. « Or » is not 'or': it "
        "brings in a new fact on which the reasoning turns (now, yet). « En effet » explains or confirms what you've just said, « "
        "d'ailleurs » (besides) adds a further argument, and « dès lors » (therefore) draws the consequence. « Faute de » means for "
        "lack of, and « quitte à » even if it means. « En effet » and « d'ailleurs » are common in speech; « or » and « dès lors » "
        "belong mostly to writing and formal talks.",
        "#or #des-lors #faute-de #quitte-a",
        [
            ("Il devait venir ; or, il n'est jamais arrivé.", "He was supposed to come; yet he never arrived."),
            ("Le dossier est incomplet. Dès lors, il ne peut être accepté.", "The file is incomplete. Therefore it cannot be accepted."),
            ("Il est fatigué ; en effet, il n'a pas dormi.", "He's tired; the fact is, he hasn't slept."),
            ("Je ne l'aime pas. D'ailleurs, personne ne l'aime.", "I don't like him. Besides, nobody does."),
            ("Faute de temps, nous n'avons pas pu tout voir.", "For lack of time, we couldn't see everything."),
            ("Je préfère partir tôt, quitte à attendre à l'aéroport.", "I'd rather leave early, even if it means waiting at the airport."),
        ],
        [
            ("Avocate", "Mon client affirme qu'il était chez lui ce soir-là.", "My client states that he was at home that evening."),
            ("Procureur", "Or, une caméra a filmé en ville, à 22 heures, un homme qui lui ressemble beaucoup.", "Yet a camera in town filmed a man who looks very like him at 10 p.m."),
            ("Avocate", "Faute d'images nettes, rien ne prouve que c'était lui.", "Without clear pictures, nothing proves it was him."),
            ("Procureur", "Son nom est écrit dans le dos de son maillot. Dès lors, le doute n'est plus permis.", "His name is on the back of his shirt. There can therefore be no doubt."),
        ],
        [
            gap("Tous les hommes sont mortels ; ___, Socrate est un homme.", "All men are mortal; now, Socrates is a man.", ["or", "donc", "en effet"], "or",
                "« Or » introduces the new fact that the reasoning turns on."),
            gap("Il a raté le train. ___, il n'avait pas mis de réveil.", "He missed the train. The fact is, he hadn't set an alarm.", ["En effet", "Or", "Dès lors"], "En effet",
                "« En effet » confirms by explaining."),
            gap("___ de moyens, le projet a été abandonné.", "For lack of funds, the project was abandoned.", ["Faute", "Quitte", "Défaut"], "Faute",
                "« Faute de » + noun means for lack of. « Défaut » needs « à » in front: « à défaut de ».",
                accept=["Par manque", "À défaut"]),
            gap("Je vais le lui dire, ___ à le vexer.", "I'm going to tell him, even if it means upsetting him.", ["quitte", "faute", "au risque"], "quitte",
                "« Quitte à » + infinitive means even if it means. « Au risque » is close in meaning, but takes « de »."),
            reply("Pourquoi n'est-il pas venu ?", "Why didn't he come?",
                  ["Il était malade ; d'ailleurs, il est encore au lit.", "Il était malade ; or, il est venu.", "Il était malade ; quitte à rester au lit."], "Il était malade ; d'ailleurs, il est encore au lit.",
                  "He was ill; in fact, he's still in bed.", "« D'ailleurs » adds a supporting point. « Or » would bring in a fact that contradicts it, and « quitte à » a risk you accept."),
            build("Faute de temps, nous n'avons pas pu tout voir.", "For lack of time, we couldn't see everything.", extra=["pour"],
                why="« Faute de » already means for lack of, so there's no « pour ». The noun takes no article."),
            build("Le dossier est incomplet. Dès lors, il ne peut être accepté.", "The file is incomplete. Therefore it cannot be accepted.", extra=["lorsque"],
                why="« Dès lors » (therefore) stands alone; « dès lors que » would open a clause. « Pouvoir » can drop « pas » in "
                    "formal French."),
            translate("Besides, nobody likes him.", "D'ailleurs, personne ne l'aime.", accept=["Du reste, personne ne l'aime.",
                              "De plus, personne ne l'aime.", "En plus, personne ne l'aime.", "En outre, personne ne l'aime."],
                why="« Personne » as the subject still takes « ne », and never « pas »."),
        ],
        more=[
            section("False friends among connectors", "Les faux amis parmi les connecteurs",
                    "« En effet » is not 'in effect' (en fait, en réalité). « Éventuellement » means possibly, not eventually (finalement). "
                    "« Actuellement » means currently, not actually (en fait).",
                    [
                        ("En fait, je ne suis pas d'accord.", "Actually, I don't agree."),
                        ("On pourrait éventuellement reporter la réunion.", "We could possibly postpone the meeting."),
                        ("Finalement, il a accepté.", "Eventually, he accepted."),
                        ("Actuellement, je travaille à Lyon.", "At the moment, I'm working in Lyon."),
                    ]),
            section("Conditions and hypotheses", "Conditions et hypothèses",
                    "« Pour peu que » (if … at all) and « à moins que » (unless) take the subjunctive; « au cas où » (in case) takes the conditional.",
                    [
                        ("Pour peu qu'il fasse beau, on ira à la plage.", "If the weather's at all decent, we'll go to the beach."),
                        ("Je viendrai, à moins qu'il y ait une grève.", "I'll come, unless there's a strike."),
                        ("Prends un parapluie, au cas où il pleuvrait.", "Take an umbrella in case it rains."),
                    ]),
        ],
    ),
    lesson(
        "c1-slang", "Understand slang and verlan", "Comprendre l'argot et le verlan",
        "Follow conversations full of slang, verlan and youth language.",
        "Suivre une conversation pleine d'argot, de verlan et de langage jeune.",
        "Verlan turns words back to front, syllable by syllable: « l'envers » → « verlan », « louche » → « chelou ». A word of one "
        "syllable swaps its sounds, as « fou » → « ouf », and « lourd » gives « relou » (annoying). Verlan comes from France, and "
        "you'll hear little of it in Québec. In France, some of it is known by everyone and used well beyond the young (« un keuf », a cop, « une meuf », a woman, « chelou », weird), though it stays « "
        "familier ». Other words last a few years. At C1, the aim is to understand them all and to use only the ones that fit your "
        "age and the situation.",
        "meuf bosser fric bouffe flipper",
        [
            ("C'est ouf !", "That's insane!", "Verlan of « fou ». Young, casual."),
            ("Il est relou, lui.", "He's a pain, that guy.", "From « lourd ». Casual."),
            ("C'est chelou, ce truc.", "That's weird.", "From « louche ». Widely used."),
            ("J'ai le seum.", "I'm gutted.", "From Arabic. Young, casual."),
            ("On se capte plus tard ?", "Catch you later?", "« Se capter »: to meet up or call. Young."),
            ("Ça me saoule.", "It's doing my head in.", "Casual, all ages."),
        ],
        [
            ("Yanis", "T'as vu le match ? C'était ouf !", "Did you see the match? It was insane!"),
            ("Inès", "Grave ! Mais l'arbitre était trop relou.", "Totally! But the referee was so annoying."),
            ("Yanis", "Ouais, j'ai le seum pour le penalty.", "Yeah, I'm gutted about the penalty."),
            ("Inès", "Bon, on se capte ce soir ?", "Right, shall we meet up tonight?"),
        ],
        [
            gap("« Fou » en verlan, c'est « ___ ».", "The verlan of 'fou' (crazy).", ["ouf", "chelou", "relou"], "ouf",
                "Verlan swaps the sounds: fou → ouf. « Chelou » comes from « louche », and « relou » from « lourd »."),
            gap("Il me pose dix fois la même question, il est ___.", "He asks me the same question ten times, he's a pain.", ["relou", "chelou", "ouf"], "relou",
                "« Relou » (from « lourd ») means annoying. « Chelou » is weird, and « ouf » insane.",
                accept=["lourd", "pénible", "saoulant", "soûlant", "casse-pieds"]),
            gap("On a perdu la finale, j'ai le ___.", "We lost the final, I'm gutted.", ["seum", "relou", "moral"], "seum",
                "« Avoir le seum » means to be gutted or bitter."),
            reply("C'était comment, le concert ?", "How was the concert?",
                  ["C'était ouf !", "C'était relou, j'ai adoré.", "J'ai le seum, c'était génial."], "C'était ouf !",
                  "It was insane!", "« Ouf » is enthusiastic. The others contradict themselves: « relou » is a complaint, and « avoir le seum » is to be gutted."),
            reply("Tu trouves pas ça chelou ?", "Don't you think that's weird?",
                  ["Si, carrément bizarre.", "Non, je suis chelou.", "Oui, j'ai chelou."], "Si, carrément bizarre.",
                  "Yes, really weird.", "Answering yes to a negative question takes « si », not « oui »."),
            build("C'est chelou, ce truc.", "That's weird.", extra=["relou"],
                why="« Chelou » is weird; « relou » is annoying."),
            build("On se capte plus tard ?", "Catch you later?", extra=["capté"],
                why="The present is enough for a plan, as in « on se voit demain ? ». « Capté » is the participle."),
            translate("It's doing my head in.", "Ça me saoule.",
                      accept=["Ça me soûle.", "Ça me soule.", "Ça me gonfle.", "Ça me gave.", "Ça me rend dingue.", "Ça me prend la tête.", "Ça me tape sur les nerfs.", "Ça me tape sur le système.", "Ça me casse les pieds."],
                why="« Saouler » is literally to make drunk. Something that « te saoule » gets on your nerves."),
        ],
        more=[
            section("Everyday slang for all ages", "L'argot courant",
                    "In France, some slang is used at any age, including in casual conversation at work: « bosser », « un boulot », « la bouffe » (food), "
                    "« le fric » (money), « un mec » (a guy), « flipper » (to be scared). « Bosser », « un mec », and « flipper » are region-specific to France.",
                    [
                        ("J'ai plus de fric.", "I've got no money left.", "The s of « plus » is silent here, which tells the listener that none is left."),
                        ("La bouffe était bonne ?", "Was the food good?"),
                        ("J'ai flippé quand j'ai vu la facture.", "I freaked out when I saw the bill."),
                        ("C'est un mec bien.", "He's a good guy."),
                    ]),
            section("When not to use it", "Quand l'éviter",
                    "Slang that sounds natural from a teenager can sound forced from an adult learner, and it's out of place in any "
                    "formal setting. Nearly every slang word has a neutral one that works everywhere, so learn the two together.",
                    [
                        ("C'est vraiment bizarre.", "That's really strange.", "Neutral for « chelou »."),
                        ("Il est un peu pénible.", "He's a bit annoying.", "Neutral for « relou »."),
                        ("Je suis déçu.", "I'm disappointed.", "Neutral for « j'ai le seum »."),
                    ]),
        ],
    ),
    lesson(
        "c1-subjunctive", "Subtle uses of the subjunctive", "Les subtilités du subjonctif",
        "Use the subjunctive after superlatives, concessive pronouns and relative clauses.",
        "Employer le subjonctif après un superlatif, dans les concessives et dans certaines relatives.",
        "Beyond « il faut que », the subjunctive turns up in three places where English gives you no warning. The first is after a "
        "superlative, « le seul », « le premier », or « le dernier »: « c'est le meilleur film que j'aie vu ». The second is a "
        "relative clause about someone or something that may not exist: « je cherche quelqu'un qui sache coder ». The third is "
        "after « quoi que » (whatever), « qui que » (whoever), and « où que » (wherever). The first two can also take the "
        "indicative, as you'll often hear in conversation; the third can't. One common phrase always takes the indicative: "
        "« c'est la première fois que je viens ».",
        "#quoique seul premier chercher",
        [
            ("C'est le meilleur livre que j'aie jamais lu.", "It's the best book I've ever read."),
            ("Tu es la seule personne qui puisse m'aider.", "You're the only person who can help me."),
            ("Je cherche un appartement qui soit calme.", "I'm looking for a flat that's quiet."),
            ("Quoi que tu fasses, je te soutiendrai.", "Whatever you do, I'll support you."),
            ("Où que tu ailles, je te suivrai.", "Wherever you go, I'll follow you."),
            ("Qui que vous soyez, vous êtes le bienvenu.", "Whoever you are, you're welcome."),
        ],
        [
            ("Recruteur", "Nous cherchons quelqu'un qui connaisse bien le marché canadien.", "We're looking for someone who knows the Canadian market well."),
            ("Candidate", "C'est justement un domaine que je connais bien.", "That happens to be an area I know well."),
            ("Recruteur", "Vous seriez la première candidate qui ait vraiment travaillé là-bas.", "You'd be the first candidate who has actually worked there."),
            ("Candidate", "Quoi qu'il en soit, je suis prête à relever le défi.", "In any case, I'm ready to take on the challenge."),
        ],
        [
            gap("C'est le plus beau paysage que j'___ vu.", "It's the most beautiful landscape I've seen. (with the subjunctive)", ["aie", "aies", "aurais"], "aie",
                "After a superlative, the relative clause usually takes the subjunctive: que j'aie vu. « aies » is the form for « tu »."),
            gap("Je cherche quelqu'un qui ___ parler chinois.", "I'm looking for someone who can speak Chinese. (with the subjunctive)", ["sache", "saches", "savoir"], "sache",
                "The person may not exist, so careful French uses the subjunctive. You'll also hear « qui sait ».",
                accept=["puisse"]),
            gap("Quoi que tu ___, ne lui dis rien.", "Whatever you do, don't tell him anything.", ["fasses", "fais", "feras"], "fasses",
                "« Quoi que » (in two words) takes the subjunctive."),
            gap("Je connais quelqu'un qui ___ parler chinois.", "I know someone who can speak Chinese.", ["sait", "sache", "savoir"], "sait",
                "This person exists, so the indicative.",
                accept=["peut"]),
            reply("Et si je déménage à l'autre bout du monde ?", "What if I move to the other side of the world?",
                  ["Où que tu ailles, on restera amis.", "Où que tu vas, on restera amis.", "Quoi que tu ailles, on restera amis."], "Où que tu ailles, on restera amis.",
                  "Wherever you go, we'll stay friends.", "« Où que » (wherever) takes the subjunctive: « que tu ailles ». « Quoi que » is whatever, so it doesn't go with « aller »."),
            build("Où que tu ailles, je te suivrai.", "Wherever you go, I'll follow you.", extra=["vas"],
                why="« Où que » always takes the subjunctive: « que tu ailles »."),
            build("Tu es la seule personne qui puisse m'aider.", "You're the only person who can help me.", extra=["puissent"],
                why="After « la seule », the subjunctive. The verb agrees with « la seule personne », so it's singular."),
            translate("Whatever you do, I'll support you.", "Quoi que tu fasses, je te soutiendrai.", accept=["Quoi que vous fassiez, je vous soutiendrai.",
                              "Quoi que tu fasses, je te soutiens.", "Quoi que vous fassiez, je vous soutiens.",
                              "Quoi que tu fasses, je vais te soutenir.", "Quoi que vous fassiez, je vais vous soutenir.",
                              "Peu importe ce que tu fais, je te soutiendrai.", "Peu importe ce que vous faites, je vous soutiendrai."],
                why="« Quoi que » in two words is whatever, followed by the subjunctive."),
        ],
        more=[
            section("Quoi que or quoique?", "Quoi que ou quoique ?",
                    "« Quoi que » (two words) means whatever; « quoique » (one word) means although. Both take the subjunctive.",
                    [
                        ("Quoi qu'il dise, je ne le crois pas.", "Whatever he says, I don't believe him."),
                        ("Quoiqu'il soit riche, il vit simplement.", "Although he's rich, he lives simply."),
                        ("Quoi qu'il arrive, appelle-moi.", "Whatever happens, call me."),
                    ]),
            section("The ne explétif", "Le « ne » explétif",
                    "In formal French, a « ne » without negative meaning appears after « avant que », « à moins que », « de peur que », verbs of fearing and some comparisons: "
                    "« avant qu'il ne parte » means before he leaves. It's optional and is dropped in speech.",
                    [
                        ("Partons avant qu'il ne pleuve.", "Let's leave before it rains."),
                        ("Je crains qu'il ne soit trop tard.", "I fear it may be too late."),
                        ("C'est plus difficile que je ne le pensais.", "It's harder than I thought."),
                        ("À moins qu'il ne change d'avis…", "Unless he changes his mind…"),
                    ]),
        ],
    ),
    lesson(
        "c1-essay", "Write an argued essay", "Rédiger une dissertation",
        "Set out a question, argue both sides and reach a nuanced conclusion in formal French.",
        "Poser une question, argumenter des deux côtés et aboutir à une conclusion nuancée dans un français soutenu.",
        "« Une dissertation » is an essay. A university dissertation is « un mémoire », or « une thèse » for a doctorate. The introduction turns the subject into a "
        "question, « la problématique », and announces the plan. Unlike an English introduction, it doesn't give your answer: you "
        "work towards it in two or three parts and state it in the conclusion. The classic plan is « thèse, antithèse, synthèse »: "
        "one view, the opposite view, then a position that goes beyond both. In Québec, cégep students write « la dissertation "
        "critique », which takes a position on a given statement and defends it.",
        "dissertation thèse argument conclusion introduction plan démontrer #certes #d-une-part-d-autre-part #en-definitive #dans-la-mesure-ou",
        [
            ("On peut se demander dans quelle mesure le progrès technique nous rend plus libres.", "One may ask to what extent technical progress makes us freer."),
            ("Il convient tout d'abord de définir les termes du sujet.", "First of all, the terms of the question need defining."),
            ("Certes, le numérique facilite l'accès au savoir, mais il ne garantit pas la réflexion.", "Admittedly, digital technology makes knowledge easier to reach, but it doesn't guarantee thought."),
            ("Force est de constater que les inégalités persistent.", "One has to acknowledge that inequality persists."),
            ("D'une part, la loi protège ; d'autre part, elle contraint.", "On the one hand, the law protects; on the other, it constrains."),
            ("En définitive, la liberté suppose des limites.", "In the end, freedom implies limits."),
        ],
        [
            ("La prof", "Votre introduction présente bien le sujet, mais où est la problématique ?", "Your introduction presents the subject well, but where's the central question?"),
            ("Hugo", "Je pensais que le sujet suffisait.", "I thought the subject was enough."),
            ("La prof", "Non, il faut le transformer en question. Par exemple : dans quelle mesure l'art peut-il changer la société ?", "No, you have to turn it into a question. For example: to what extent can art change society?"),
            ("Hugo", "Et ensuite, je réponds en trois parties ?", "And then I answer in three parts?"),
            ("La prof", "Oui, et chaque partie s'appuie sur des exemples précis.", "Yes, and each part rests on specific examples."),
        ],
        [
            gap("___, cette mesure a des avantages, mais elle coûte cher.", "Admittedly, this measure has advantages, but it's expensive.", ["Certes", "Car", "Donc"], "Certes",
                "« Certes… mais » concedes a point before answering it. « Car » gives a reason and « donc » a consequence."),
            gap("Force est de ___ que le projet a échoué.", "One has to acknowledge that the project failed.", ["constater", "contester", "consulter"], "constater",
                "« Force est de constater que » is the set phrase: one can't deny that. « Contester » is to dispute, and « consulter » to consult.",
                accept=["reconnaître", "convenir"]),
            gap("On peut se demander dans quelle ___ cette loi est juste.", "One may ask to what extent this law is fair.", ["mesure", "étendue", "manière"], "mesure",
                "« Dans quelle mesure » means to what extent, the usual way to frame an essay question. « L'étendue » is extent in the sense of size, and « manière » goes with « de »: « de quelle manière »."),
            reply("Comment je passe de la première à la deuxième partie ?", "How do I move from the first part to the second?",
                  ["Avec une phrase de transition : « Après avoir montré que…, nous verrons que… ».", "Avec une nouvelle introduction.", "En répétant le sujet."],
                  "Avec une phrase de transition : « Après avoir montré que…, nous verrons que… ».",
                  "With a link sentence: 'Having shown that…, we will see that…'.",
                  "A transition sums up the part just finished and announces the next. A new introduction or repeating the subject breaks the thread."),
            build("En définitive, la liberté suppose des limites.", "In the end, freedom implies limits.", extra=["définitivement"],
                why="« En définitive » means in the end, all things considered. « Définitivement » means for good."),
            build("Il convient de définir les termes du sujet.", "The terms of the question need defining.", extra=["faut"],
                why="« Il convient de » takes « de » before the infinitive; « il faut » doesn't."),
            translate("To what extent is this true?", "Dans quelle mesure est-ce vrai ?",
                      accept=["Dans quelle mesure cela est-il vrai ?", "Dans quelle mesure c'est vrai ?", "Dans quelle mesure est-ce que c'est vrai ?", "Jusqu'à quel point est-ce vrai ?"],
                      why="« Dans quelle mesure » is to what extent; in an essay, keep the inversion."),
        ],
        more=[
            section("Transitions", "Les transitions",
                    "Each part ends by summing up and pointing to the next. « Après avoir montré que…, nous verrons que… », « Il faut "
                    "cependant nuancer ce point de vue » and « Reste à savoir si… » are standard.",
                    [
                        ("Après avoir montré les avantages du projet, nous verrons ses limites.", "Having shown the project's advantages, we will look at its limits."),
                        ("Il faut cependant nuancer ce point de vue.", "This view needs some qualification, however."),
                        ("Reste à savoir si cette solution est durable.", "It remains to be seen whether this solution will last."),
                    ]),
            section("Examples and evidence", "Les exemples",
                    "Every argument needs a specific example. « Comme le montre… », « en témoigne… », and « prenons l'exemple de… » "
                    "bring one in. After the first two, the subject follows the verb, which agrees with it: « en témoignent les "
                    "chiffres ».",
                    [
                        ("Comme le montre l'exemple de la Révolution tranquille, une société peut changer vite.", "As the example of the Quiet Revolution shows, a society can change quickly."),
                        ("En témoigne le succès de ces initiatives locales.", "The success of these local initiatives bears this out."),
                        ("Prenons l'exemple des réseaux sociaux.", "Take the example of social media."),
                    ]),
        ],
    ),
    lesson(
        "c1-official-language", "Read official letters", "Comprendre les courriers administratifs",
        "Understand and answer letters from administrations, landlords and companies.",
        "Comprendre et répondre aux courriers des administrations, des propriétaires et des entreprises.",
        "Read an official letter for two things: what you have to do, and by when. « Veuillez » + infinitive means please, but it's "
        "an instruction. « À compter du » gives a starting date and « dans un délai de » the time you have, while « dans les "
        "meilleurs délais » (as soon as possible) promises no date at all. Then look for the conditions: « le cas échéant » (if "
        "applicable), « sous réserve de » (subject to), and « faute de » (failing). « Sous peine de » warns of a penalty.",
        "délai demande dossier article administration réception #faute-de",
        [
            ("Veuillez trouver ci-joint le formulaire à compléter.", "Please find enclosed the form to fill in."),
            ("À compter du 1er janvier, le loyer sera augmenté de 2 %.", "From 1 January, the rent will go up by 2%."),
            ("Le cas échéant, merci de joindre une copie de votre bail.", "Where applicable, please enclose a copy of your lease."),
            ("Votre demande sera traitée dans les meilleurs délais.", "Your request will be dealt with as soon as possible."),
            ("Faute de réponse de votre part, le dossier sera clôturé.", "If we receive no reply from you, the file will be closed."),
            ("Nous accusons réception de votre demande.", "We acknowledge receipt of your request."),
        ],
        [
            ("Chloé", "Tu peux m'aider ? Je ne comprends rien à ce courrier des impôts.", "Can you help me? I can't make head or tail of this letter from the tax office."),
            ("Antoine", "Voyons. « Vous êtes priée de régulariser votre situation sous trente jours. »", "Let's see. 'You are requested to settle your situation within thirty days.'"),
            ("Chloé", "Ça veut dire quoi, régulariser ?", "What does 'régulariser' mean?"),
            ("Antoine", "Il faut que tu envoies le document qui manque. Sinon, il y aura une pénalité.", "You need to send the missing document. Otherwise there'll be a penalty."),
        ],
        [
            gap("___ nous retourner ce document signé.", "Please return this document to us signed.", ["Veuillez", "Voulez", "Voudriez"], "Veuillez",
                "« Veuillez » + infinitive is the polite imperative of official letters. « Voulez » and « voudriez » would need « vous » and a question mark.",
                accept=["Merci de", "Prière de"]),
            gap("___ du 1er mars, les horaires changent.", "From 1 March, opening hours change.", ["À compter", "Au compte", "En comptant"], "À compter",
                "« À compter du » (from) introduces a starting date.",
                accept=["À partir", "À dater"]),
            gap("___ de paiement, votre abonnement sera suspendu.", "Failing payment, your subscription will be suspended.", ["Faute", "Défaut", "Sauf"], "Faute",
                "« Faute de » + noun means for lack of: here, if you don't pay. « Défaut » needs « à » in front: « à défaut de ». « Sauf » would mean except.",
                accept=["À défaut", "En l'absence"]),
            reply("Qu'est-ce que ça veut dire, « le cas échéant » ?", "What does 'le cas échéant' mean?",
                  ["Si c'est nécessaire, si ça s'applique.", "À la date limite.", "En cas d'erreur."], "Si c'est nécessaire, si ça s'applique.",
                  "If necessary, if it applies.",
                  "« Le cas échéant » means if the case arises. It has nothing to do with a date or a mistake."),
            build("Nous accusons réception de votre demande.", "We acknowledge receipt of your request.", extra=["recevons"],
                why="« Accuser réception de » is the set phrase, with no article. It means to confirm that something has arrived, "
                    "and has nothing to do with accusing."),
            build("Veuillez trouver ci-joint le formulaire.", "Please find the form enclosed.", extra=["voulez"],
                accept=["Veuillez trouver le formulaire ci-joint."],
                why="« Veuillez » is the imperative of « vouloir ». Before the noun, « ci-joint » usually doesn't agree."),
            translate("Please reply as soon as possible.", "Veuillez répondre dans les meilleurs délais.",
                      accept=["Merci de répondre dans les meilleurs délais.", "Veuillez nous répondre dans les meilleurs délais.",
                              "Merci de nous répondre dans les meilleurs délais.", "Veuillez répondre le plus rapidement possible.",
                              "Veuillez répondre le plus tôt possible.", "Veuillez répondre dès que possible.",
                              "Merci de répondre dès que possible.", "Merci de nous répondre dès que possible.",
                              "Veuillez répondre au plus vite.", "Merci de répondre au plus vite.",
                              "Veuillez répondre dans les plus brefs délais.", "Veuillez nous répondre dans les plus brefs délais.",
                              "Merci de répondre dans les plus brefs délais.", "Merci de nous répondre dans les plus brefs délais."],
                      why="« Veuillez » + infinitive and « dans les meilleurs délais » are the official way to say it."),
        ],
        more=[
            section("Warnings and conditions", "Avertissements et conditions",
                    "« Sous peine de » (on pain of) and « sous réserve de » (subject to) are common in contracts and notices. « En vertu "
                    "de » (under) cites a rule.",
                    [
                        ("Le stationnement est interdit sous peine d'amende.", "Parking is prohibited; offenders will be fined."),
                        ("L'inscription est confirmée sous réserve de paiement.", "Registration is confirmed subject to payment."),
                        ("En vertu de l'article 12, vous disposez d'un délai de deux mois pour contester cette décision.", "Under article 12, you have two months to challenge this decision."),
                    ]),
            section("Replying", "Répondre",
                    "A reply opens with the reference of the letter you received, states your request plainly and closes with a formula.",
                    [
                        ("En réponse à votre courrier du 4 mai, je vous adresse les pièces demandées.", "In reply to your letter of 4 May, I am sending the documents requested."),
                        ("Je vous serais reconnaissant de bien vouloir réexaminer mon dossier.", "I would be grateful if you would review my file again."),
                        ("Je reste à votre disposition pour tout renseignement complémentaire.", "I am at your disposal should you need any further information."),
                    ]),
        ],
    ),
    lesson(
        "c1-reporting-verbs", "Report what people say, precisely", "Rapporter des propos avec précision",
        "Choose the reporting verb that shows what you think of a claim: affirmer, prétendre, soutenir, nier, reconnaître.",
        "Choisir le verbe introducteur qui montre ce qu'on pense d'une affirmation : affirmer, prétendre, soutenir, nier, reconnaître.",
        "« Dire » is neutral. Other verbs add a judgement: « affirmer » (state firmly), « soutenir » (maintain against opposition), "
        "« reconnaître » and « admettre » (admit), « avouer » (confess), « nier » (deny), « souligner » (stress), « rappeler » "
        "(point out what is known). « Prétendre » means to claim, and hints that you don't believe it. It never means to pretend, "
        "which is « faire semblant ». Journalists choose these verbs carefully, because each tells the reader how to take the "
        "words.",
        "affirmer #pretendre soutenir nier reconnaître admettre avouer souligner rappeler estimer préciser déclarer",
        [
            ("Il prétend avoir tout réglé lui-même.", "He claims he sorted it all out himself."),
            ("La ministre a affirmé que le budget serait tenu.", "The minister stated that the budget would be met."),
            ("Elle soutient qu'elle n'a rien reçu.", "She maintains that she received nothing."),
            ("Le directeur a reconnu une erreur.", "The director admitted a mistake."),
            ("Il nie avoir été au courant.", "He denies having known about it."),
            ("Je rappelle que la réunion est obligatoire.", "May I remind you that the meeting is compulsory."),
        ],
        [
            ("Sarah", "Le maire dit que les travaux finiront en juin.", "The mayor says the work will be finished in June."),
            ("Olivier", "Il « affirme » ou il « prétend » ?", "Does he 'state' it or 'claim' it?"),
            ("Sarah", "Le journal écrit « prétend », et il souligne que le chantier a déjà un an de retard.", "The paper says 'claims', and it stresses that the works are already a year behind."),
            ("Olivier", "Donc le journaliste n'y croit pas trop.", "So the journalist doesn't really believe it."),
        ],
        [
            gap("Il ___ être malade, mais je l'ai vu au café.", "He claims to be ill, but I saw him at the café.", ["prétend", "nie", "reconnaît"], "prétend",
                "« Prétendre » suggests you doubt the claim, which the second half confirms. « Nier » is to deny, and « reconnaître » is to admit."),
            gap("Elle a fini par ___ qu'elle s'était trompée.", "She eventually admitted she'd been wrong.", ["reconnaître", "nier", "prétendre"], "reconnaître",
                "« Reconnaître » is to admit something against yourself. « Nier » is the opposite.",
                accept=["admettre", "avouer"]),
            gap("Le suspect ___ toute implication.", "The suspect denies any involvement.", ["nie", "avoue", "souligne"], "nie",
                "« Nier » + noun is to deny. « Avouer » is to confess, and « souligner » to stress.",
                accept=["dément", "conteste", "rejette"]),
            reply("Pourquoi le journaliste écrit « il prétend » et pas « il dit » ?", "Why does the journalist write 'he claims' and not 'he says'?",
                  ["Pour montrer qu'il doute de ce qu'il rapporte.", "Parce que c'est plus court.", "Parce que « dire » est familier."],
                  "Pour montrer qu'il doute de ce qu'il rapporte.", "To show he doubts what he's reporting.",
                  "« Prétendre » carries doubt. « Dire » isn't casual, and both verbs are short."),
            build("Il nie avoir été au courant.", "He denies having known about it.", extra=["de"],
                why="« Nier » is followed directly by the infinitive, without « de »."),
            build("Le directeur a reconnu une erreur.", "The director admitted a mistake.", extra=["nié"],
                why="« Reconnaître une erreur » is to admit it; « nier » would be the opposite."),
            translate("She stressed that it was urgent.", "Elle a souligné que c'était urgent.",
                      accept=["Elle a insisté sur le fait que c'était urgent.", "Elle a souligné l'urgence.", "Elle a insisté sur l'urgence.", "Elle a souligné le fait que c'était urgent."],
                      why="« Souligner » is to stress or underline a point."),
        ],
        more=[
            section("Moods after these verbs", "Le mode après ces verbes",
                    "Most take the indicative: « il affirme que c'est vrai ». « Nier que » often takes the subjunctive: « il nie que ce soit "
                    "vrai ». With one subject, use the infinitive: « il nie avoir menti », « elle reconnaît s'être trompée ».",
                    [
                        ("Il nie que ce soit sa faute.", "He denies that it's his fault."),
                        ("Elle reconnaît s'être trompée.", "She admits she was wrong."),
                        ("Ils affirment que les chiffres sont exacts.", "They state that the figures are correct."),
                    ]),
            section("More shades", "D'autres nuances",
                    "« Préciser » adds a detail, « ajouter » something more, « répliquer » answers back, « estimer » gives an opinion, and "
                    "« s'interroger sur » raises a doubt.",
                    [
                        ("Elle a précisé que l'offre était limitée.", "She made it clear that the offer was limited."),
                        ("« C'est faux », a-t-il répliqué.", "'That's not true,' he retorted.", "After a quotation, the verb comes before its subject."),
                        ("Les experts s'interrogent sur le coût réel du projet.", "Experts are questioning the real cost of the project."),
                    ]),
        ],
    ),
]
