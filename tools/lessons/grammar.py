# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Grammar lessons, one point each, placed among the others by order.py.

The situation lessons in a1.py to c1.py teach grammar where a situation needs it; these cover the
points a learner otherwise meets only in passing: articles, questions, the imperative, pouvoir,
vouloir, and devoir, the present of -ir and -re verbs, ce and cette, tout, plural nouns, stressed, object, and relative pronouns,
possessives, negation, silent letters, nasal vowels, liaison, pronoun order, the gérondif, c'est and il est, dont and lequel, the passive, the futur antérieur,
faire + infinitive, and possessive pronouns.
"""
from model import lesson, section, gap, reply, build, translate

A1 = [
    lesson(
        "a1-articles", "A, the, and some", "Un, le, du : les articles",
        "Choose between un, le, and du in front of a noun.",
        "Choisir entre un, le et du devant un nom.",
        "Every French noun has a gender, and the article shows it: « un, le » for masculine, « une, la » for feminine, « des, les » "
        "for plural. « Le, la, les » mean the (« l' » before a vowel or a silent h: « l'eau »), and also go with things you like or dislike in general: « j'aime le café ». For an "
        "amount of something you don't count, use « du, de la, de l' »: « je bois du café ». Learn each noun with its article.",
        "pain eau fromage viande lait sucre café thé #lx-oeuf-noun confiture",
        [
            ("Je voudrais un café et une pomme.", "I'd like a coffee and an apple."),
            ("J'aime le fromage, mais je n'aime pas la viande.", "I like cheese, but I don't like meat.",
             "With aimer, adorer, détester, and préférer, use le, la, or les: you mean the thing in general."),
            ("Tu veux du pain ?", "Do you want some bread?"),
            ("Je bois de l'eau.", "I drink water.", "Before a vowel or a silent h, du and de la become de l'."),
            ("Il y a des pommes sur la table.", "There are apples on the table."),
            ("Je ne mange pas de viande.", "I don't eat meat.", "After a negative, un, une, du, de la, de l', and des become de (d' before a vowel "
                                                                "or a silent h). After être they stay: « ce n'est pas du sucre »."),
        ],
        [
            ("Paul", "Tu veux du café ou du thé ?", "Do you want coffee or tea?"),
            ("Inès", "Du thé, s'il te plaît. Je n'aime pas le café.", "Tea, please. I don't like coffee."),
            ("Paul", "Il y a du pain et de la confiture.", "There's bread and jam."),
            ("Inès", "Super. Et tu as des œufs ?", "Great. And have you got any eggs?"),
            ("Paul", "Non, désolé, je n'ai pas d'œufs.", "No, sorry, I haven't got any eggs."),
        ],
        [
            gap("Tu veux ___ pain ?", "Do you want some bread?", ["du", "le", "des"], "du",
                "You mean an amount of bread, so « du ». « Tu veux le pain ? » would offer the bread you can both see."),
            gap("J'adore ___ chocolat.", "I love chocolate.", ["le", "du", "un"], "le",
                "After adorer, aimer, and détester you talk about the thing in general, so « le ». « Du chocolat » is 'some chocolate', and « un chocolat » a single one."),
            gap("Je ne mange pas ___ viande.", "I don't eat meat.", ["de", "de la", "la"], "de",
                "After a negative, « de la » becomes « de ». « La viande » would be meat in general, as in « je n'aime pas la viande "
                "», or a piece you both know about."),
            gap("Il y a ___ pommes dans le panier.", "There are apples in the basket.", ["des", "les", "de la"], "des",
                "Several apples not mentioned before: « des ». « Les pommes » would be the apples you both know about, and « de la » "
                "is for one thing you don't count."),
            reply("Tu veux du café ?", "Do you want some coffee?",
                  ["Non merci, je n'aime pas le café.", "Non merci, je n'aime pas du café.", "Non merci, je n'aime pas de café."],
                  "Non merci, je n'aime pas le café.", "No thanks, I don't like coffee.",
                  "Aimer is about coffee in general, so it keeps « le », even after a negative."),
            build("Je voudrais une baguette et du fromage.", "I'd like a baguette and some cheese.", extra=["le"],
                  why="An amount of cheese is « du fromage ». « Le fromage » would be the cheese you both know about."),
            build("Il n'y a pas de lait.", "There isn't any milk.", extra=["du"],
                  why="After « ne… pas », « du » becomes « de »: « il y a du lait », « il n'y a pas de lait »."),
            translate("There aren't any eggs.", "Il n'y a pas d'œufs.", accept=["Il y a pas d'œufs."],
                      why="After « ne… pas », « des » becomes « de », shortened to « d' » before a vowel."),
            translate("I like cheese.", "J'aime le fromage.", accept=["J'aime bien le fromage."],
                      why="English says 'I like cheese', with no article. French needs « le » for cheese in general."),
        ],
        more=[
            section("A or the?", "Un ou le ?",
                    "« Un, une » bring in something new, or one of many; « le, la » point to something you both know. "
                    "After « être », a job has no article: « elle est médecin ».",
                    [
                        ("J'ai un chat. Le chat s'appelle Max.", "I have a cat. The cat is called Max."),
                        ("Tu as la clé ?", "Have you got the key?"),
                        ("Elle est médecin.", "She's a doctor.", "With an adjective, the article comes back: « c'est un bon médecin »."),
                    ]),
            section("Du, de la, des", "Du, de la, des",
                    "Where English says some or any, or nothing at all, French needs « du, de la, de l' », or « des ». "
                    "After a word of quantity, just « de »: « beaucoup de sucre », « un kilo de pommes ».",
                    [
                        ("Je prends du sucre dans mon café.", "I take sugar in my coffee."),
                        ("Elle achète de la farine et des œufs.", "She's buying flour and eggs."),
                        ("Il boit beaucoup de lait.", "He drinks a lot of milk."),
                    ]),
        ],
    ),
    lesson(
        "a1-modals", "Can, want, must", "Pouvoir, vouloir, devoir",
        "Say what you can do, want to do, and have to do.",
        "Dire ce qu'on peut faire, ce qu'on veut faire et ce qu'on doit faire.",
        "« Pouvoir » (can), « vouloir » (to want), and « devoir » (must, to have to) go straight before a second verb in its dictionary form "
        "(the infinitive), with no 'to' in between: « je peux venir », « tu veux manger ». For something you ask for, « je voudrais » "
        "(I would like) is more polite than « je veux ».",
        "pouvoir vouloir devoir boire fermer porte inviter",
        [
            ("Je ne peux pas venir demain.", "I can't come tomorrow."),
            ("Tu veux manger avec nous ?", "Do you want to eat with us?"),
            ("On doit travailler samedi.", "We have to work on Saturday."),
            ("Vous pouvez fermer la porte ?", "Can you close the door?"),
            ("Mes enfants veulent un chien.", "My children want a dog.", "« Vouloir » can also go before a noun."),
            ("Qu'est-ce que tu veux boire ?", "What do you want to drink?"),
        ],
        [
            ("Inès", "Tu veux regarder un film ce soir ?", "Do you want to watch a film tonight?"),
            ("Marc", "Je ne peux pas, je dois travailler.", "I can't, I have to work."),
            ("Inès", "Et demain ?", "What about tomorrow?"),
            ("Marc", "Demain, je peux ! On peut inviter Julie ?", "Tomorrow I can! Can we invite Julie?"),
            ("Inès", "Bien sûr. Elle adore le cinéma !", "Of course. She loves the cinema!"),
        ],
        [
            gap("Je ___ vous aider ?", "Can I help you?", ["peux", "pouvoir", "peut"], "peux",
                "« Pouvoir » with « je » is « je peux », followed by the infinitive « aider ». « Peut » goes with « il », « elle », or « on »."),
            gap("Ils ___ un café.", "They want a coffee.", ["veulent", "veut", "voulent"], "veulent",
                "« Vouloir » with « ils » is « ils veulent ». « Veut » is for « il », « elle », or « on », and « voulent » doesn't exist."),
            gap("On ___ partir demain.", "We have to leave tomorrow.", ["doit", "dois", "devons"], "doit",
                "« On » takes the same form as « il »: « on doit ». « Dois » goes with « je » or « tu », and « devons » with « nous »."),
            gap("Tu veux ___ avec nous ?", "Do you want to eat with us?", ["manger", "manges", "à manger"], "manger",
                "The second verb stays in the infinitive, with nothing in between: « tu veux manger »."),
            reply("Tu veux un café ?", "Do you want a coffee?",
                  ["Non merci, je ne peux pas rester.", "Oui, tu veux un café.", "Non merci, tu ne dois pas rester."], "Non merci, je ne peux pas rester.",
                  "No thanks, I can't stay.",
                  "The question is about you, so you answer with « je ». « Tu ne dois pas rester » tells the other person not to stay."),
            build("Je ne peux pas venir demain.", "I can't come tomorrow.", extra=["viens"],
                  why="« Ne » and « pas » go around « peux », and « venir » stays in the infinitive."),
            build("Mes enfants veulent un chien.", "My children want a dog.", extra=["veut"],
                  why="« Mes enfants » is several people, so « veulent ». « Veut » is for one person."),
            translate("I have to work.", "Je dois travailler.",
                      accept=["Il faut que je travaille.", "Je suis obligé de travailler.", "Je suis obligée de travailler.", "Moi, je dois travailler."],
                      why="« Devoir » with « je » is « je dois », and the second verb is in the infinitive."),
            translate("Do you want to eat with us?", "Tu veux manger avec nous ?",
                      accept=["Est-ce que tu veux manger avec nous ?", "Veux-tu manger avec nous ?", "Vous voulez manger avec nous ?",
                              "Est-ce que vous voulez manger avec nous ?", "Voulez-vous manger avec nous ?"],
                      why="French has no word for the 'to' of 'want to': « tu veux manger »."),
        ],
        more=[
            section("The forms", "Les formes",
                    "Pouvoir: je peux, tu peux, il peut, nous pouvons, vous pouvez, ils peuvent. Vouloir: je veux, tu veux, il veut, nous voulons, "
                    "vous voulez, ils veulent. Devoir: je dois, tu dois, il doit, nous devons, vous devez, ils doivent. The forms for « je », « tu », "
                    "and « il » sound the same.",
                    [
                        ("Je peux vous aider ?", "Can I help you?"),
                        ("Tu veux venir avec nous ?", "Do you want to come with us?"),
                        ("On doit partir tôt demain.", "We have to leave early tomorrow."),
                        ("Ils ne peuvent pas venir ce soir.", "They can't come tonight."),
                        ("Nous voulons visiter le musée.", "We want to visit the museum."),
                    ]),
            section("Asking, offering, and saying no", "Demander, proposer, refuser",
                    "« Je peux… ? » asks if you may do something, and « tu peux… ? » or « vous pouvez… ? » asks someone else to do it. « Tu veux… ? » "
                    "offers something. To say no, « ne » and « pas » go around the first verb and leave the second alone: « je ne peux pas rester ».",
                    [
                        ("Je peux entrer ?", "Can I come in?"),
                        ("Tu veux un café ?", "Do you want a coffee?"),
                        ("Je ne peux pas rester.", "I can't stay."),
                        ("Elle ne veut pas danser.", "She doesn't want to dance."),
                    ]),
            section("Must, must not, and owing", "Devoir : obligation, interdiction, dette",
                    "« Tu dois » is 'you must' or 'you have to'. « Tu ne dois pas » is 'you mustn't', not 'you don't have to'. Before an amount, "
                    "« devoir » is 'to owe', so « je vous dois combien ? » asks what you have to pay.",
                    [
                        ("Je dois téléphoner à ma mère.", "I have to phone my mother."),
                        ("Vous ne devez pas fumer ici.", "You mustn't smoke here."),
                        ("Tu dois vingt euros à Paul.", "You owe Paul twenty euros.", ["Tu dois à Paul vingt euros."]),
                    ]),
        ],
    ),
    lesson(
        "a1-questions", "Ask questions", "Poser des questions",
        "Ask yes or no questions, and questions with où, quand, comment, combien, and pourquoi.",
        "Poser des questions fermées et des questions avec où, quand, comment, combien et pourquoi.",
        "In speech, the simplest question is a statement said with a rising voice: « Tu es prêt ? ». Putting « est-ce que » in front "
        "works everywhere: « Est-ce que tu es prêt ? ». Turning the verb and subject round (« Es-tu prêt ? ») is more formal and "
        "common in writing, though in Québec it's everyday speech with tu and vous. A question word goes first with est-ce que, or at the end in casual speech: « Tu habites où ? ».",
        "#est-ce-que #mot-qui quand comment combien pourquoi question demander répondre",
        [
            ("Est-ce que tu parles anglais ?", "Do you speak English?"),
            ("Vous habitez où ?", "Where do you live?", "Casual: the question word at the end, with no est-ce que."),
            ("Comment tu t'appelles ?", "What's your name?", "Casual. More formally: « Comment vous appelez-vous ? »"),
            ("Quand est-ce que le magasin ouvre ?", "When does the shop open?"),
            ("Combien d'enfants est-ce que vous avez ?", "How many children do you have?"),
            ("Pourquoi est-ce que tu ris ?", "Why are you laughing?"),
        ],
        [
            ("Hugo", "Tu es d'où ?", "Where are you from?"),
            ("Mia", "Je suis de Lyon. Et toi ?", "I'm from Lyon. And you?"),
            ("Hugo", "De Nantes. Qu'est-ce que tu fais dans la vie ?", "From Nantes. What do you do for a living?"),
            ("Mia", "Je suis infirmière. Pourquoi ?", "I'm a nurse. Why?"),
            ("Hugo", "Parce que ma sœur est infirmière aussi !", "Because my sister's a nurse too!",
             ["Parce que ma sœur est aussi infirmière !", "Parce que ma sœur aussi est infirmière !"]),
        ],
        [
            gap("___ tu as faim ?", "Are you hungry?", ["Est-ce que", "Qu'est-ce que", "Quel"], "Est-ce que",
                "A yes or no question starts with « est-ce que ». « Qu'est-ce que » asks what."),
            gap("___ coûte ce pull ?", "How much is this sweater?", ["Combien", "Comment", "Quand"], "Combien",
                "« Combien » asks how much or how many."),
            gap("Tu prends ___ bus ?", "Which bus are you taking?", ["quel", "quelle", "qu'est-ce que"], "quel",
                "Before a noun, which is « quel », and it agrees with the noun: bus is masculine."),
            reply("Pourquoi tu apprends le français ?", "Why are you learning French?",
                  ["Parce que j'habite à Paris.", "Depuis deux ans.", "Avec une application sur mon téléphone."], "Parce que j'habite à Paris.",
                  "Because I live in Paris.", "« Pourquoi » asks why, and the answer starts with « parce que »."),
            gap("___ parle français ici ?", "Who speaks French here?", ["Qui", "Quel", "Qu'est-ce que"], "Qui",
                "« Qui » asks who. « Quel » needs a noun or « être », and « qu'est-ce que » asks what."),
            build("Où est-ce que tu travailles ?", "Where do you work?", extra=["quel"],
                  why="The question word comes first, then « est-ce que », then the sentence in its usual order. « Quel » goes with a noun: « quel bus ? »."),
            build("Qu'est-ce que vous voulez ?", "What do you want?", extra=["quel"],
                  why="'What' at the start is « qu'est-ce que ». « Quoi » goes at the end: « vous voulez quoi ? ». « Quel » needs a noun: « quel bus "
                      "? »."),
            translate("When does the shop open?", "Quand est-ce que le magasin ouvre ?",
                      accept=["Le magasin ouvre quand ?", "Quand ouvre le magasin ?", "Quand le magasin ouvre-t-il ?",
                              "À quelle heure le magasin ouvre-t-il ?", "À quelle heure ouvre le magasin ?",
                              "À quelle heure est-ce que le magasin ouvre ?", "Quand est-ce qu'ouvre le magasin ?",
                              "À quelle heure est-ce qu'ouvre le magasin ?", "Le magasin ouvre à quelle heure ?",
                              "La boutique ouvre quand ?", "Quand est-ce que la boutique ouvre ?", "Quand ouvre la boutique ?",
                              "À quelle heure ouvre la boutique ?", "À quelle heure est-ce que la boutique ouvre ?",
                              "La boutique ouvre à quelle heure ?"],
                      why="« Quand » + « est-ce que » + the sentence in its usual order. French has no word for 'does' here."),
            translate("Do you speak English?", "Est-ce que vous parlez anglais ?",
                      accept=["Est-ce que tu parles anglais ?", "Vous parlez anglais ?", "Tu parles anglais ?",
                              "Parlez-vous anglais ?", "Parles-tu anglais ?"],
                      why="« Est-ce que » turns a sentence into a question. French has no word for 'do' here."),
        ],
        more=[
            section("Who", "Qui",
                    "« Qui » asks who. It can be the subject, with the verb right after it: « qui parle ? ». In casual speech it also goes at the end: « c'est qui ? ».",
                    [
                        ("Qui habite ici ?", "Who lives here?"),
                        ("C'est qui ?", "Who is it?", "Casual. More formally: « Qui est-ce ? »"),
                        ("Tu cherches qui ?", "Who are you looking for?", "Casual. Also: « Qui est-ce que tu cherches ? »"),
                    ]),
            section("What and which", "Qu'est-ce que et quel",
                    "« Qu'est-ce que » asks what, in front of a subject and a verb. « Quel » means which or what and agrees with its noun: quel, "
                    "quelle, quels, quelles. It goes in front of the noun (« quelle heure ? ») or before « être » (« quelle est ton adresse ? »).",
                    [
                        ("Qu'est-ce que tu veux ?", "What do you want?"),
                        ("Quelle heure est-il ?", "What time is it?"),
                        ("Tu prends quel train ?", "Which train are you taking?"),
                    ]),
            section("Formal questions", "Les questions soutenues",
                    "In formal speech and in writing, the subject pronoun goes after the verb, joined by a hyphen. When the verb "
                    "ends in a vowel before « il », « elle », or « on », add « -t- » to make it easier to say.",
                    [
                        ("Parlez-vous français ?", "Do you speak French?"),
                        ("Où habite-t-elle ?", "Where does she live?"),
                        ("Pouvez-vous m'aider ?", "Can you help me?"),
                    ]),
        ],
    ),
    lesson(
        "a1-imperative", "Tell someone what to do", "Donner des consignes",
        "Tell someone what to do, and what not to do.",
        "Dire à quelqu'un de faire ou de ne pas faire quelque chose.",
        "The impératif (orders and advice) is the présent (present tense) without the subject: « tu prends » becomes « prends », « vous prenez » becomes « prenez ». "
        "Verbs in -er, aller, and verbs like ouvrir and offrir drop the s with tu: « tu regardes » becomes « regarde », « tu vas » "
        "becomes « va », « tu ouvres » becomes « ouvre ». The nous form means let's: « allons-y ». "
        "Add « s'il te plaît » or « s'il vous plaît » to sound polite.",
        "attendre prendre tourner regarder venir écouter oublier",
        [
            ("Attendez ici, s'il vous plaît.", "Wait here, please."),
            ("Prends ton manteau, il fait froid.", "Take your coat, it's cold."),
            ("Tournez à gauche après la poste.", "Turn left after the post office.", ["Tournez après la poste à gauche."]),
            ("Regarde, il neige !", "Look, it's snowing!"),
            ("Ne touche pas, c'est chaud !", "Don't touch, it's hot!", "For a negative order, ne and pas go around the verb."),
            ("Allons au cinéma ce soir.", "Let's go to the cinema tonight.", ["Allons ce soir au cinéma."]),
        ],
        [
            ("Maman", "Viens m'aider, s'il te plaît.", "Come and help me, please."),
            ("Théo", "D'accord. Qu'est-ce que je fais ?", "OK. What shall I do?"),
            ("Maman", "Coupe les tomates et mets-les dans le saladier.", "Cut the tomatoes and put them in the bowl."),
            ("Théo", "Et après ?", "And then?"),
            ("Maman", "Après, ne mange pas tout le fromage !", "After that, don't eat all the cheese!"),
        ],
        [
            gap("Madame, ___ à droite au feu, s'il vous plaît.", "Turn right at the lights, please, madam.", ["tournez", "tournes", "tourner"],
                "tournez",
                "« Madame » and « s'il vous plaît » mean vous. Take the présent « vous tournez » and drop vous: « tournez ». « Tourner » is the "
                "infinitive, seen in written instructions."),
            gap("___ ton manteau !", "Take your coat!", ["Prends", "Prend", "Prendre"], "Prends",
                "With tu, prendre keeps its s: « prends ». Only -er verbs, aller, and verbs like ouvrir drop it."),
            gap("___ ici, j'arrive.", "Stay here, I'm coming.", ["Reste", "Restes", "Rester"], "Reste",
                "Rester is an -er verb, so the tu form has no s: « reste »."),
            gap("Ne ___ pas, c'est fragile !", "Don't touch, it's fragile!", ["touche", "touches", "toucher"], "touche",
                "A negative order uses the same form as a positive one, with ne and pas around it."),
            reply("Je peux entrer ?", "Can I come in?", ["Oui, entrez !", "Oui, entrer !", "Oui, vous entrer !"], "Oui, entrez !",
                  "Yes, come in!", "To someone you call « vous », an order is « vous entrez » without « vous »: « entrez ». « Entrer » is the infinitive, and it sounds the same."),
            build("Ne parlez pas trop vite.", "Don't speak too fast.", extra=["non"],
                  why="« Ne » and « pas » go around the verb. « Non » is 'no', as an answer."),
            build("Donne-moi ton numéro.", "Give me your number.", extra=["me"],
                  why="In a positive order, « me » becomes « moi » and goes after the verb, with a hyphen."),
            translate("Let's go!", "Allons-y !", accept=["On y va !", "C'est parti !"],
                      why="'Let's' is the « nous » form without « nous ». « Allons » needs « y » when you don't say where."),
            translate("Don't forget your keys.", "N'oublie pas tes clés.", accept=["N'oubliez pas vos clés.",
                              "N'oublie pas tes clefs.", "N'oubliez pas vos clefs."],
                      why="« Oublier » is an -er verb, so the « tu » form drops its s: « n'oublie pas ». With « vous », « n'oubliez pas »."),
        ],
        more=[
            section("Don't!", "L'interdiction",
                    "To say don't, put « ne » before the verb and « pas » after it. A pronoun stays before the verb: « ne le touche pas ».",
                    [
                        ("Ne parlez pas trop fort.", "Don't talk too loudly."),
                        ("N'oublie pas tes clés.", "Don't forget your keys."),
                        ("Ne t'inquiète pas.", "Don't worry."),
                    ]),
            section("With pronouns", "Avec un pronom",
                    "In a positive order, the pronoun goes after the verb with a hyphen, and « me » and « te » become « moi » and "
                    "« toi ». Before « y » and « en », the tu form gets its s back: « vas-y », « manges-en ».",
                    [
                        ("Donne-moi la main.", "Give me your hand."),
                        ("Assieds-toi.", "Sit down."),
                        ("Vas-y, je te suis.", "Go on, I'm right behind you."),
                    ]),
            section("Être, avoir, and veuillez", "Être, avoir et veuillez",
                    "Être and avoir are irregular: « sois, soyons, soyez », « aie, ayons, ayez ». On signs and in letters you'll often "
                    "see « veuillez », the polite impératif of vouloir.",
                    [
                        ("Sois sage !", "Be good!"),
                        ("N'ayez pas peur.", "Don't be afraid."),
                        ("Veuillez patienter.", "Please wait."),
                    ]),
        ],
    ),
    lesson(
        "a1-adjectives", "Adjectives: agreement and place", "Les adjectifs : accord et place",
        "Make an adjective agree with its noun and put it in the right place.",
        "Accorder l'adjectif avec le nom et le placer au bon endroit.",
        "An adjective takes the gender and number of its noun: add -e for the feminine and -s for the plural (un sac noir, une robe "
        "noire, des chaussures noires). One that already ends in -e doesn't change in the feminine (un livre rouge, une voiture rouge). "
        "Most adjectives go after the noun, and colours and nationalities always do. A few short, common ones go before it: beau, joli, "
        "bon, mauvais, petit, grand, jeune, vieux, nouveau.",
        "grand petit noir blanc beau vieux nouveau jeune joli rouge vert gentil",
        [
            ("Il a une petite maison.", "He has a small house."),
            ("C'est une voiture rouge.", "It's a red car."),
            ("Mes sœurs sont grandes.", "My sisters are tall."),
            ("J'ai un nouveau téléphone.", "I have a new phone."),
            ("Elle porte une robe blanche.", "She's wearing a white dress."),
            ("Paris est une belle ville.", "Paris is a beautiful city."),
        ],
        [
            ("Chloé", "Tu connais la nouvelle voisine ?", "Do you know the new neighbour?"),
            ("Malik", "La jeune femme avec le grand chien noir ?", "The young woman with the big black dog?"),
            ("Chloé", "C'est ça. Elle est très sympa.", "That's her. She's really nice."),
            ("Malik", "Et le chien, il est gentil ?", "And the dog, is he friendly?"),
            ("Chloé", "Oui, c'est un vieux chien très calme.", "Yes, he's a very calm old dog."),
        ],
        [
            gap("Elle a une robe ___.", "She has a green dress.", ["verte", "vert", "verts"], "verte",
                "« Robe » is feminine and singular, so the adjective takes -e: verte."),
            gap("C'est une ___ maison.", "It's a beautiful house.", ["belle", "beau", "bel"], "belle",
                "« Maison » is feminine, so beau becomes belle. « Bel » is only for a masculine noun that starts with a vowel or a silent h."),
            gap("J'ai un ___ appartement.", "I have a new flat.", ["nouvel", "nouveau", "nouvelle"], "nouvel",
                "« Appartement » is masculine and starts with a vowel, so nouveau becomes nouvel."),
            gap("Mes frères sont ___.", "My brothers are tall.", ["grands", "grand", "grandes"], "grands",
                "« Frères » is masculine and plural, so the adjective takes -s and no -e."),
            reply("Tu as une voiture ?", "Do you have a car?",
                  ["Oui, une petite voiture rouge.", "Oui, une rouge petite voiture.", "Oui, un petit voiture rouge."],
                  "Oui, une petite voiture rouge.", "Yes, a little red car.",
                  "« Petite » goes before the noun and colours go after it. « Voiture » is feminine, so it's « une petite »."),
            build("Paris est une belle ville.", "Paris is a beautiful city.", extra=["beau"],
                  why="« Ville » is feminine, so it's « belle », and « belle » goes before the noun."),
            build("Il a un chien noir.", "He has a black dog.", extra=["noire"],
                  why="« Chien » is masculine, so « noir » has no -e. Colours go after the noun."),
            translate("An old man.", "Un vieil homme.", accept=["Un vieux monsieur.", "Un homme âgé.",
                              "Un vieillard."],
                      why="Before a masculine noun starting with a vowel or a silent h, vieux becomes vieil."),
        ],
        more=[
            section("Feminine forms that change more", "Des féminins qui changent davantage",
                    "Some adjectives change more than an -e: blanc, blanche; long, longue; gentil, gentille; heureux, heureuse; "
                    "sportif, sportive. Three common ones have a form of their own: beau, belle; nouveau, nouvelle; vieux, vieille. In the masculine "
                    "plural, beau and nouveau take an -x (beaux, nouveaux), and adjectives in -s or -x don't change (gris, vieux, heureux).",
                    [
                        ("Ma grand-mère est très gentille.", "My grandmother is very kind."),
                        ("C'est une longue histoire.", "It's a long story."),
                        ("Il est heureux, et elle est heureuse aussi.", "He's happy, and she's happy too.",
                         ["Il est heureux, et elle aussi est heureuse."]),
                        ("Une vieille dame habite en face.", "An old lady lives opposite."),
                    ]),
            section("Before a vowel or a silent h", "Devant une voyelle ou un h muet",
                    "Before a masculine noun that starts with a vowel or a silent h, beau, nouveau, and vieux become bel, nouvel, and vieil, so the "
                    "words run together. They sound like the feminine forms.",
                    [
                        ("Ils ont un bel appartement.", "They have a lovely flat."),
                        ("C'est mon nouvel ami, Hugo.", "This is my new friend, Hugo."),
                        ("Un vieil homme traverse la rue.", "An old man is crossing the street."),
                    ]),
        ],
    ),
    lesson(
        "a2-possessives", "Say whose it is", "Dire à qui c'est",
        "Say my, your, his, her, our, and their, and tell ces from ses.",
        "Employer correctement mon, ton, son, notre, votre et leur, et distinguer ces et ses.",
        "Possessives agree with the thing owned, not with the owner: « sa mère » is his mother or her mother. Before a feminine word "
        "starting with a vowel or a silent h, use « mon, ton, son » to make it easier to say: « mon amie ». « Ses » (his, "
        "her) sounds the same as « ces » (these, those): « ses chaussures » says whose the shoes are, and « ces chaussures » points to them.",
        "frère sœur ami hôtel appartement voiture vélo",
        [
            ("C'est mon frère et ma sœur.", "This is my brother and my sister.", "« Ce sont mon frère et ma sœur » is right too."),
            ("Paul est avec sa mère.", "Paul is with his mother.", "« Sa » agrees with « mère », not with Paul."),
            ("Je te présente mon amie Julie.", "This is my friend Julie.", "« Mon » before a vowel or a silent h, even for a woman."),
            ("Ces chaussures sont trop petites.", "These shoes are too small."),
            ("Cet hôtel est près de la gare.", "This hotel is near the station."),
            ("Vous avez votre billet ?", "Have you got your ticket?"),
        ],
        [
            ("Hôte", "C'est à qui, cette écharpe ?", "Whose scarf is this?"),
            ("Lucie", "C'est l'écharpe de ma sœur.", "It's my sister's scarf."),
            ("Hôte", "Et ces lunettes, elles sont à toi ?", "And these glasses, are they yours?"),
            ("Lucie", "Non, elles sont à Marc. Il cherche ses lunettes partout !", "No, they're Marc's. He's looking everywhere for his glasses!"),
            ("Hôte", "Et ce parapluie ?", "And this umbrella?"),
            ("Lucie", "Ah, ça, c'est à moi. Merci !", "Oh, that's mine. Thanks!"),
        ],
        [
            gap("Je te présente ___ amie Sarah.", "This is my friend Sarah.", ["mon", "ma", "mes"], "mon",
                "« Amie » starts with a vowel, so « mon » even though it is feminine."),
            gap("Marc cherche ___ clés.", "Marc is looking for his keys.", ["ses", "sa", "leurs"], "ses",
                "Several keys, one owner: « ses ». « Leurs » is for several owners, and « sa » for one thing."),
            gap("Regarde ___ fleurs, elles sont magnifiques !", "Look at these flowers, they're beautiful!", ["ces", "ses", "c'est"], "ces",
                "« Ces » points at them. « Ses » would be his or her flowers, and « c'est » is 'it is'. All three sound alike."),
            gap("Les voisins promènent ___ chien.", "The neighbours are walking their dog.", ["leur", "leurs", "son"], "leur",
                "Several owners, one dog: « leur », with no s."),
            reply("C'est à qui, ce sac ?", "Whose bag is this?", ["C'est à moi.", "C'est mon.", "C'est le mien sac."], "C'est à moi.",
                  "It's mine.", "« À moi » says who it belongs to. « Mon » always needs a noun after it, and « le mien » never has one: « c'est le mien »."),
            build("Ces chaussures sont à ma sœur.", "These shoes are my sister's.", extra=["ses"],
                  why="« Ces » is 'these', and « ses » is 'his' or 'her'. They sound the same. « Être à » says who something belongs to."),
            build("Notre fils habite à Lyon.", "Our son lives in Lyon.", extra=["nos"],
                  why="One son: « notre fils ». « Nos fils » would be 'our sons', with « habitent »."),
            translate("It's Paul's car.", "C'est la voiture de Paul.", accept=["C'est l'auto de Paul.", "C'est le char de Paul."],
                      why="French has no 's. The thing comes first, then « de » and the owner."),
        ],
        more=[
            section("My, your, his, her", "Mon, ton, son",
                    "My: « mon frère, ma sœur, mes parents ». Your, to someone you call « tu »: « ton frère, ta sœur, tes parents ». His or her: "
                    "« son frère, sa sœur, ses parents ». Use the first of the three with a masculine noun, the second with a feminine one, and "
                    "the third with a plural.",
                    [
                        ("Ta sœur est là ?", "Is your sister here?"),
                        ("Ton appartement est très joli.", "Your flat is very pretty."),
                        ("Elle cherche ses clés.", "She's looking for her keys."),
                        ("Léo habite avec son père.", "Léo lives with his father."),
                    ]),
            section("Whose is it?", "C'est à qui ?",
                    "To ask who something belongs to, say « c'est à qui ? ». Answer with « à » and a name or a pronoun: à moi, à toi, "
                    "à lui, à elle, à nous, à vous, à eux, à elles. French has no 's: « le vélo de Marc ».",
                    [
                        ("Ce stylo est à toi ?", "Is this pen yours?"),
                        ("Non, il est à elle.", "No, it's hers."),
                        ("C'est le vélo de mon père.", "It's my father's bike."),
                    ]),
            section("Our, your, their", "Notre, votre, leur",
                    "For one thing: notre, votre, leur. For several: nos, vos, leurs. « Votre » and « vos » go with « vous », for one person or several. "
                    "« Leur » takes an s only when the things are plural.",
                    [
                        ("Notre appartement est petit.", "Our flat is small."),
                        ("Vos enfants sont adorables.", "Your children are lovely."),
                        ("Ils vendent leur voiture et leurs vélos.", "They're selling their car and their bikes."),
                    ]),
        ],
    ),
    lesson(
        "a1-au-du", "Au, du, aux", "Au, du, aux : à et de avec l'article",
        "Join à and de with le and les: au cinéma, du bureau, aux États-Unis.",
        "Contracter à et de avec le et les : au cinéma, du bureau, aux États-Unis.",
        "À and de never stand in front of the articles le or les: they merge with them. À + le is au, à + les is aux, de + le is du, and de + les is "
        "des. With la and l', nothing changes: à la gare, à l'hôpital, de la plage, de l'école. You need these forms when the place you're going to "
        "or coming from has an article. Most cities have none: à Paris, de Montréal.",
        "cinéma gare plage école bureau hôpital marché coin voisin",
        [
            ("Je vais au cinéma ce soir.", "I'm going to the cinema tonight.", ["Je vais ce soir au cinéma."]),
            ("On se retrouve à la gare ?", "Shall we meet at the station?"),
            ("Elle travaille à l'hôpital.", "She works at the hospital."),
            ("Je rentre du bureau à six heures.", "I get back from the office at six."),
            ("Ils habitent aux États-Unis.", "They live in the United States."),
            ("Le café du coin est sympa.", "The café on the corner is nice."),
        ],
        [
            ("Inès", "Tu vas où ?", "Where are you going?"),
            ("Paul", "Au marché, puis à la boulangerie.", "To the market, then to the bakery."),
            ("Inès", "Tu passes à la pharmacie aussi ?", "Are you stopping at the pharmacy too?",
             ["Tu passes aussi à la pharmacie ?"]),
            ("Paul", "Non, après, je vais au bureau.", "No, after that I'm going to the office."),
            ("Inès", "Alors moi, je vais à la pharmacie !", "Then I'll go to the pharmacy!"),
        ],
        [
            gap("Je vais ___ cinéma.", "I'm going to the cinema.", ["au", "à le", "à la"], "au",
                "« Cinéma » is masculine, and à + le always becomes au."),
            gap("Nous allons ___ plage.", "We're going to the beach.", ["à la", "au", "à le"], "à la",
                "« Plage » is feminine, and à la never changes. Only à + le and à + les merge."),
            gap("C'est la voiture ___ voisin.", "It's the neighbour's car.", ["du", "de le", "des"], "du",
                "De + le becomes du. « Des » would mean several neighbours."),
            gap("Nous habitons ___ États-Unis.", "We live in the United States.", ["aux", "au", "à les"], "aux",
                "« États-Unis » is plural, and à + les becomes aux."),
            reply("Tu viens d'où, comme ça ?", "Where have you just come from?",
                  ["Du supermarché.", "De le supermarché.", "Au supermarché."], "Du supermarché.",
                  "From the supermarket.",
                  "De + le becomes du. « Au supermarché » would say where you're going, not where you've been."),
            build("Je rentre du bureau à six heures.", "I get back from the office at six.", extra=["au"],
                accept=["Je rentre à six heures du bureau."],
                  why="« Du » is « de » + « le »: 'from the'. « Au bureau » would mean 'to the office' or 'at the office'."),
            build("Ils jouent aux cartes.", "They're playing cards.", extra=["les"],
                  why="Games take « jouer à », and « à » + « les » becomes « aux »."),
            translate("It's the children's room.", "C'est la chambre des enfants.",
                      why="« Enfants » is plural, and « de » + « les » becomes « des »."),
        ],
        more=[
            section("De: from and of", "De : d'où l'on vient, à qui c'est",
                    "De says where you've come from and who something belongs to. De + le becomes du and de + les becomes des: la voiture "
                    "du voisin (the neighbour's car), la chambre des enfants (the children's room).",
                    [
                        ("C'est le vélo du voisin.", "It's the neighbour's bike."),
                        ("Je reviens du marché.", "I'm on my way back from the market."),
                        ("La chambre des enfants est en haut.", "The children's room is upstairs."),
                        ("Elle sort de la piscine.", "She's getting out of the pool."),
                    ]),
            section("Games and music", "Les jeux et la musique",
                    "Jouer à is for games and sports you play, jouer de for instruments, so the same merging happens: jouer au foot (in Québec, "
                    "jouer au soccer), jouer aux cartes, jouer du piano, jouer de la guitare.",
                    [
                        ("Le samedi, je joue au foot.", "On Saturdays I play football."),
                        ("Ils jouent aux cartes.", "They're playing cards."),
                        ("Mon fils joue du piano.", "My son plays the piano."),
                    ]),
        ],
    ),
    lesson(
        "a1-moi-toi", "Moi, toi, lui, eux", "Moi, toi, lui, eux : les pronoms toniques",
        "Say with me, at your place, me too, and it's him.",
        "Dire avec moi, chez toi, moi aussi et c'est lui.",
        "« Je, tu, il, ils » only go with a verb. After a word such as « avec », « pour », or « chez », after « c'est », or with no verb at "
        "all, French uses another set: moi, toi, lui, elle, nous, vous, eux, elles. Only four are new, since « elle, nous, vous, elles » "
        "don't change: je → moi, tu → toi, il → lui, ils → eux.",
        "ami frère voisin cadeau fête musique faim manger rentrer rester",
        [
            ("Tu viens avec moi ?", "Are you coming with me?"),
            ("Ce cadeau est pour elle.", "This present is for her."),
            ("On mange chez toi ou chez moi ?", "Shall we eat at your place or mine?",
             "« Chez » and a person means at that person's home, or to it.", ["On mange chez moi ou chez toi ?"]),
            ("C'est lui sur la photo.", "That's him in the photo."),
            ("Moi aussi, j'ai faim.", "I'm hungry too."),
            ("Mes parents ? J'habite avec eux.", "My parents? I live with them.",
             "« Eux » is for men or a mixed group. For women only, it's « elles »."),
        ],
        [
            ("Lina", "Samedi, je fais une fête chez moi. Tu viens ?", "I'm having a party at my place on Saturday. Are you coming?"),
            ("Tom", "Oui, super ! Ton frère vient aussi ?", "Yes, great! Is your brother coming too?"),
            ("Lina", "Oui, et ses amis viennent avec lui.", "Yes, and his friends are coming with him."),
            ("Tom", "Moi, j'apporte les boissons. Et eux ?", "I'll bring the drinks. What about them?"),
            ("Lina", "Eux, ils apportent la musique !", "They're bringing the music!"),
        ],
        [
            gap("Tu viens avec ___ ?", "Are you coming with me?", ["moi", "je", "me"], "moi",
                "After « avec », 'me' is « moi ». « Je » and « me » only go with a verb."),
            gap("Ce café est pour ___.", "This coffee is for him.", ["lui", "il", "le"], "lui",
                "After « pour », « il » becomes « lui ». « Il » only goes with a verb: « il aime le café »."),
            gap("Paul et Inès sont là. Je mange avec ___.", "Paul and Inès are here. I'm eating with them.", ["eux", "ils", "les"], "eux",
                "« Ils » becomes « eux » after « avec ». One man in the group is enough for « eux ». Two women would be « elles »."),
            gap("Marie rentre chez ___.", "Marie is going home.", ["elle", "sa", "la"], "elle",
                "French says 'to her place': « chez elle ». « Elle » doesn't change after « chez ». « Sa » would need a noun: « chez sa mère »."),
            reply("Je n'aime pas le froid.", "I don't like the cold.", ["Moi non plus.", "Moi aussi.", "C'est pour moi."], "Moi non plus.",
                  "Me neither.",
                  "The sentence is negative, so you agree with « moi non plus ». « Moi aussi » agrees with a positive one, and « c'est pour moi » "
                  "says who something is for."),
            build("C'est lui sur la photo.", "That's him in the photo.", extra=["il"],
                  why="After « c'est », it's « lui ». « Il » would need a verb of its own: « il est sur la photo »."),
            build("On mange chez toi ou chez moi ?", "Shall we eat at your place or mine?", extra=["à"], accept=["On mange chez moi ou chez toi ?"],
                  why="« Chez » already means at someone's place, so there's no « à » before it."),
            translate("This is for you.", "C'est pour toi.",
                      accept=["C'est pour vous.", "Ceci est pour toi.", "Ceci est pour vous.", "Ça, c'est pour toi.", "Ça, c'est pour vous."],
                      why="After « pour », « tu » becomes « toi ». « Vous » stays the same."),
            translate("I'm hungry too.", "Moi aussi, j'ai faim.", accept=["J'ai faim aussi.", "J'ai faim, moi aussi.", "J'ai aussi faim."],
                      why="« Moi aussi » is 'me too'. The verb still needs its « je »: « j'ai faim »."),
        ],
        more=[
            section("With me, without her, at home", "Avec moi, sans elle, chez eux",
                    "Use this set after « avec » (with), « sans » (without), « pour » (for), « chez » (at someone's place), and « de » (from, of). "
                    "'At home' and 'go home' change with the person: je suis chez moi, tu es chez toi, il est chez lui, elle est chez elle, nous "
                    "sommes chez nous, vous êtes chez vous, ils sont chez eux, elles sont chez elles. With « on » for 'we', it's « nous »: « on rentre "
                    "chez nous ».",
                    [
                        ("Je rentre chez moi.", "I'm going home."),
                        ("Il ne part pas sans elle.", "He's not leaving without her."),
                        ("Ils restent chez eux ce soir.", "They're staying at home tonight.", ["Ils restent ce soir chez eux."]),
                        ("Vous êtes chez vous ?", "Are you at home?"),
                    ]),
            section("Me too, me neither, not me", "Moi aussi, moi non plus, pas moi",
                    "To agree with a positive sentence, add « aussi ». To agree with a negative one, add « non plus ». To say that it's different "
                    "for you, use « pas moi » after a positive sentence, and « moi, si » after a negative one. You'll also hear « moi, oui ». It "
                    "works with the whole set: lui aussi, elle non plus, pas eux.",
                    [
                        ("Il est en retard, et elle aussi.", "He's late, and so is she."),
                        ("Tu n'aimes pas le café ? Moi non plus.", "You don't like coffee? Me neither."),
                        ("Nous n'avons pas de voiture, et eux non plus.", "We don't have a car, and they don't either."),
                        ("Il aime le foot, mais pas moi.", "He likes football, but I don't."),
                        ("Tu n'aimes pas le thé ? Moi, si.", "You don't like tea? I do."),
                    ]),
            section("I'm staying, what about you?", "Pour insister",
                    "To compare two people, English says a word louder: 'I'm staying', with weight on 'I'. French adds a pronoun of this set and keeps the usual one: "
                    "« moi, je reste ». To ask the question back, « et toi ? » or « et vous ? » is enough.",
                    [
                        ("Moi, je reste ici.", "I'm staying here."),
                        ("Toi, tu parles bien français !", "You speak good French!"),
                        ("Elle, elle est médecin, et lui, il est infirmier.", "She's a doctor, and he's a nurse."),
                    ]),
            section("It's me!", "C'est moi !",
                    "After « c'est », and in a one-word answer, use the same set. With « eux » and « elles » you'll hear « c'est eux » when people "
                    "talk, and careful French prefers « ce sont eux ».",
                    [
                        ("Allô, c'est moi !", "Hello, it's me!"),
                        ("C'est toi, Paul ?", "Is that you, Paul?"),
                        ("Qui veut du gâteau ? Moi !", "Who wants some cake? Me!"),
                    ]),
        ],
    ),
    lesson(
        "a1-ce-cette", "This, that, these, those", "Ce, cet, cette, ces",
        "Point to things and people with ce, cet, cette, and ces.",
        "Montrer des choses et des personnes avec ce, cet, cette et ces.",
        "French has one word for both 'this' and 'that', and it agrees with the noun: « ce livre » (masculine), « cette robe » (feminine), "
        "« ces livres, ces robes » (plural). Before a masculine noun that starts with a vowel or a silent h, « ce » becomes « cet »: « cet "
        "appartement ». What counts is the very next word: « ce petit appartement ». « Cet » and « cette » sound the same. The word takes the place of « un » or « le »: « le livre », « ce livre ».",
        "livre sac robe chaussure photo appartement homme semaine soir pomme",
        [
            ("Ce sac est très joli.", "This bag is very pretty."),
            ("J'aime beaucoup cette photo.", "I really like this photo."),
            ("Cet appartement est trop petit.", "This flat is too small.", "« Appartement » is masculine and starts with a vowel, so « cet »."),
            ("Combien coûtent ces chaussures ?", "How much are these shoes?"),
            ("On part cette semaine.", "We're leaving this week."),
            ("Je prends cette robe-là.", "I'll take that dress.", "« -là » after the noun shows that you mean that one and not another."),
        ],
        [
            ("Nina", "Regarde cette chaise ! Elle est très jolie.", "Look at this chair! It's very pretty."),
            ("Sam", "Oui, mais on a déjà six chaises.", "Yes, but we already have six chairs."),
            ("Nina", "Et cet ordinateur ?", "What about this computer?"),
            ("Sam", "L'ordinateur à côté de ces livres ? Il est très vieux.", "The computer next to those books? It's very old."),
            ("Nina", "Bon, alors je prends ce livre-là.", "OK, then I'll take that book."),
        ],
        [
            gap("___ maison est grande.", "This house is big.", ["Cette", "Ce", "Cet"], "Cette",
                "« Maison » is feminine, so « cette ». « Ce » and « cet » are both masculine."),
            gap("J'adore ___ film.", "I love this film.", ["ce", "cet", "cette"], "ce",
                "« Film » is masculine and starts with a consonant, so « ce ». « Cet » is only for a vowel or a silent h."),
            gap("___ homme s'appelle Marc.", "This man is called Marc.", ["Cet", "Ce", "Cette"], "Cet",
                "« Homme » is masculine and its h is silent, so « ce » becomes « cet ». « Cette » sounds the same but is feminine. A few words in h keep « ce », like « ce héros »."),
            gap("___ fleurs sont pour toi.", "These flowers are for you.", ["Ces", "Cette", "C'est"], "Ces",
                "Several flowers: « ces ». « Cette » is for one, « cette fleur ». « C'est » is 'it is', and it already has a verb in it."),
            reply("Tu préfères quel sac ?", "Which bag do you prefer?", ["Ce sac-là.", "C'est un sac.", "Ce soir."], "Ce sac-là.",
                  "That bag.",
                  "The question is which one, so you point to it: « ce sac-là ». « C'est un sac » says what the thing is, and « ce soir » is tonight."),
            build("Je prends cette robe-là.", "I'll take that dress.", extra=["ce"],
                  why="« Robe » is feminine, so « cette », and « -là » goes after the noun."),
            build("On part cette semaine.", "We're leaving this week.", extra=["dans"],
                  why="« Cette semaine » needs no other word in front, just like 'this week'."),
            translate("What are you doing tonight?", "Qu'est-ce que tu fais ce soir ?",
                      accept=["Qu'est-ce que vous faites ce soir ?", "Tu fais quoi ce soir ?", "Vous faites quoi ce soir ?", "Que fais-tu ce soir ?",
                              "Que faites-vous ce soir ?", "Ce soir, qu'est-ce que tu fais ?", "Ce soir, qu'est-ce que vous faites ?",
                              "Ce soir, tu fais quoi ?", "Ce soir, vous faites quoi ?", "Ce soir, que fais-tu ?", "Ce soir, que faites-vous ?",
                              "Qu'est-ce que tu vas faire ce soir ?", "Qu'est-ce que vous allez faire ce soir ?", "Tu vas faire quoi ce soir ?",
                              "Vous allez faire quoi ce soir ?", "Que vas-tu faire ce soir ?", "Qu'allez-vous faire ce soir ?"],
                      why="'Tonight' is « ce soir », this evening. « Soir » is masculine."),
            translate("How much are these shoes?", "Combien coûtent ces chaussures ?",
                      accept=["Ces chaussures coûtent combien ?", "Combien est-ce que ces chaussures coûtent ?",
                              "Combien ces chaussures coûtent-elles ?", "Elles coûtent combien, ces chaussures ?",
                              "Ces chaussures, elles coûtent combien ?", "C'est combien, ces chaussures ?", "Ces chaussures, c'est combien ?",
                              "Ces chaussures sont à combien ?", "Combien est-ce que coûtent ces chaussures ?", "Quel est le prix de ces chaussures ?",
                              "Combien coûtent ces chaussures-là ?", "Combien coûtent ces souliers ?", "C'est combien, ces souliers ?"],
                      why="« Ces » goes with any plural noun, masculine or feminine."),
        ],
        more=[
            section("This morning, this year", "Ce matin, cette année",
                    "With a time, « ce, cet, cette » mean the one you're in or the nearest one: « ce matin » (this morning), « ce soir » (tonight), "
                    "« cette semaine » (this week), « cet été » (this summer), « cette année » (this year). « Cette nuit » can be tonight or last "
                    "night. To say when, you don't add « à », « en », or « dans »: « je travaille ce matin ».",
                    [
                        ("Je travaille ce matin.", "I'm working this morning."),
                        ("Il fait froid cet hiver.", "It's cold this winter."),
                        ("Cette année, on apprend le français.", "This year we're learning French."),
                        ("Elle ne travaille pas ce week-end.", "She isn't working this weekend.", "In Québec: cette fin de semaine."),
                    ]),
            section("This one or that one: -ci and -là", "Ce gâteau-ci, ce gâteau-là",
                    "Most of the time ce, cet, cette, or ces is enough. To tell two things apart, add « -ci » to the noun for the nearer one and « -là » for "
                    "the other. When people talk, « -là » is common for both.",
                    [
                        ("Vous voulez ce gâteau-ci ou ce gâteau-là ?", "Do you want this cake or that cake?"),
                        ("Cette place-là est libre ?", "Is that seat free?"),
                        ("Ces pommes-là sont très bonnes.", "Those apples are very good."),
                    ]),
            section("Ce, c'est, and ça", "Ce, c'est et ça",
                    "« Ce, cet, cette, ces » go with a noun. « C'est » is 'this is', 'that is', or 'it is', with the verb inside it. When you point and "
                    "don't name the thing, 'this' and 'that' are « ça ».",
                    [
                        ("Ce café est froid.", "This coffee is cold."),
                        ("C'est mon café.", "That's my coffee."),
                        ("Je voudrais ça, s'il vous plaît.", "I'd like that, please."),
                    ]),
        ],
    ),
    lesson(
        "a1-ir-re-verbs", "More verbs in the présent", "D'autres verbes au présent",
        "Conjugate finir, attendre, prendre, venir, and dire in the présent (present tense).",
        "Conjuguer finir, attendre, prendre, venir et dire au présent.",
        "After the -er verbs come two smaller groups. For verbs like « finir », drop -ir and add -is, -is, -it, -issons, -issez, -issent. For verbs "
        "like « attendre », drop -re and add -s, -s, nothing, -ons, -ez, -ent. « Prendre », « venir », and « dire » don't follow either pattern, "
        "and you'll use them every day.",
        "finir choisir attendre répondre prendre comprendre apprendre venir dire partir sortir dormir",
        [
            ("Je finis à six heures.", "I finish at six."),
            ("J'attends le bus.", "I'm waiting for the bus.", "« Attendre » is 'to wait for', so nothing goes between it and « le bus »."),
            ("Vous prenez du sucre ?", "Do you take sugar?"),
            ("Ils viennent de Montréal.", "They come from Montréal."),
            ("Qu'est-ce que tu dis ?", "What are you saying?"),
            ("Elle apprend le français.", "She's learning French.", "« Apprendre » and « comprendre » go like « prendre »."),
        ],
        [
            ("Zoé", "Tu finis à quelle heure ce soir ?", "What time do you finish tonight?", ["Tu finis ce soir à quelle heure ?"]),
            ("Adam", "Je finis à six heures. Pourquoi ?", "I finish at six. Why?"),
            ("Zoé", "Karim et Julie viennent manger à la maison.", "Karim and Julie are coming to eat at our place."),
            ("Adam", "Super ! Ils viennent à quelle heure ?", "Great! What time are they coming?"),
            ("Zoé", "Ils disent sept heures, mais ils arrivent toujours en retard.", "They say seven, but they always arrive late."),
            ("Adam", "Parfait ! Je prends un gâteau à la boulangerie.", "Perfect! I'll get a cake from the bakery."),
        ],
        [
            gap("Nous ___ à cinq heures.", "We finish at five.", ["finissons", "finons", "finissez"], "finissons",
                "« Finir » takes -issons with « nous ». « Finissez » goes with « vous », and « finons » doesn't exist."),
            gap("Ils ___ le train.", "They're taking the train.", ["prennent", "prendent", "prend"], "prennent",
                "« Prendre » loses its d in the plural: nous prenons, vous prenez, ils prennent. « Prend » is for « il » or « elle »."),
            gap("Elle ___ le bus.", "She's waiting for the bus.", ["attend", "attends", "attendent"], "attend",
                "Verbs like « attendre » add nothing with « il », « elle », or « on ». « Attends » goes with « je » and « tu ». It sounds the same."),
            gap("Qu'est-ce que vous ___ ?", "What are you saying?", ["dites", "disez", "dit"], "dites",
                "« Dire » is irregular with « vous »: « vous dites », never « disez »."),
            gap("Mes parents ___ dimanche.", "My parents are coming on Sunday.", ["viennent", "vient", "venons"], "viennent",
                "« Mes parents » is several people, so « viennent », with nn. « Vient » is for one person, and « venons » goes with « nous »."),
            reply("Tu viens au cinéma avec nous ?", "Are you coming to the cinema with us?",
                  ["Oui, je viens !", "Oui, il vient !", "Oui, je viens de Nantes."], "Oui, je viens !", "Yes, I'm coming!",
                  "The question says « tu », so you answer with « je viens ». « Je viens de Nantes » says where you're from."),
            build("Le train part à huit heures.", "The train leaves at eight.", extra=["pars"],
                  why="« Partir » with « il » or « elle » ends in -t: « le train part ». « Pars » goes with « je » and « tu »."),
            build("J'attends le bus.", "I'm waiting for the bus.", extra=["pour"],
                  why="'For' is already part of « attendre », so French says 'I wait the bus'."),
            translate("I don't understand the question.", "Je ne comprends pas la question.",
                      why="« Comprendre » goes like « prendre »: je prends, je comprends. « Ne » and « pas » go around the verb."),
            translate("They're coming tomorrow.", "Ils viennent demain.",
                      accept=["Elles viennent demain.", "Demain, ils viennent.", "Demain, elles viennent.", "Ils vont venir demain.",
                              "Elles vont venir demain.", "Ils arrivent demain.", "Elles arrivent demain.", "Ils viendront demain.", "Elles viendront demain."],
                      why="The présent is enough for a plan, as in English. « Venir » with « ils » is « ils viennent »."),
        ],
        more=[
            section("Finir and verbs like it", "Finir, choisir, réussir",
                    "Je finis, tu finis, il finit, nous finissons, vous finissez, ils finissent. « Choisir » (to choose), « réussir » (to succeed), "
                    "« remplir » (to fill), and « grandir » (to grow) go the same way. The singular forms all sound alike, and you hear the ss "
                    "only in the plural.",
                    [
                        ("Le film finit à dix heures.", "The film finishes at ten."),
                        ("Nous choisissons un cadeau pour Léa.", "We're choosing a present for Léa."),
                        ("Vous choisissez un dessert ?", "Are you choosing a dessert?"),
                        ("Les cours finissent à midi.", "Classes finish at noon."),
                    ]),
            section("Partir, sortir, dormir", "Partir, sortir, dormir",
                    "These common -ir verbs have no -iss-. The singular loses the consonant before -ir, and the plural keeps it: je pars, tu pars, "
                    "il part, nous partons, vous partez, ils partent. In the same way, je sors and nous sortons, je dors and nous dormons. "
                    "« Ouvrir » (to open) takes the endings of -er verbs: « j'ouvre ».",
                    [
                        ("Le train part à huit heures.", "The train leaves at eight."),
                        ("On sort ce soir ?", "Shall we go out tonight?"),
                        ("Vous dormez bien ?", "Do you sleep well?"),
                        ("Mes voisins partent en vacances demain.", "My neighbours are going on holiday tomorrow.",
                         ["Mes voisins partent demain en vacances."]),
                    ]),
            section("Attendre and verbs like it", "Attendre, répondre, vendre",
                    "J'attends, tu attends, il attend, nous attendons, vous attendez, ils attendent. « Répondre » (to answer), « entendre » (to "
                    "hear), « vendre » (to sell), « descendre » (to go down, to get off), and « perdre » (to lose) go the same way. The d is silent "
                    "in the singular, and you hear it in the plural.",
                    [
                        ("Elle attend sa sœur devant la gare.", "She's waiting for her sister outside the station."),
                        ("Tu ne réponds pas ?", "Aren't you going to answer?"),
                        ("Je descends à la prochaine station.", "I'm getting off at the next station."),
                        ("Ils vendent des fruits au marché.", "They sell fruit at the market."),
                    ]),
            section("Prendre, venir, dire", "Prendre, venir, dire",
                    "Prendre (to take): je prends, tu prends, il prend, nous prenons, vous prenez, ils prennent. "
                    "Venir (to come): je viens, tu viens, il vient, nous venons, vous venez, ils viennent. "
                    "Dire (to say): je dis, tu dis, il dit, nous disons, vous dites, ils disent. "
                    "« Ils prennent » and « ils viennent » end in an n sound, and « il prend » and « il vient » don't. "
                    "« Revenir » (to come back) goes like « venir ». Only three common verbs end in -tes with « vous »: vous êtes, vous "
                    "faites, vous dites.",
                    [
                        ("Ils prennent le train de huit heures.", "They're taking the eight o'clock train."),
                        ("Nous apprenons beaucoup de mots.", "We're learning lots of words."),
                        ("Vous venez avec nous ?", "Are you coming with us?"),
                        ("Vous dites oui ou non ?", "Are you saying yes or no?"),
                    ]),
        ],
    ),
    lesson(
        "a1-silent-letters", "Letters you don't say", "Les lettres muettes",
        "Look at a word and know which letters to leave out.",
        "Voir un mot et savoir quelles lettres ne se prononcent pas.",
        "French spelling keeps many letters that nobody says. A consonant at the end of a word is usually silent, like the t of « salut », the s of « Paris », "
        "and the x of « deux ». Four consonants are often said: c, r, f, and l, the ones in the English word 'careful'. You hear them in « avec », "
        "« bonjour », « neuf », and « hôtel ». An -e at the end is silent too, but you say the consonant before it: « anglais » ends in a vowel, "
        "« anglaise » in a z sound.",
        "lettre fin prénom monsieur hôtel ami petit grand étudiant",
        [
            ("Comment ça se prononce ?", "How is it pronounced?", "Ask this when you can read a word but don't know how to say it."),
            ("Ça s'écrit avec un t à la fin.", "It's spelt with a t at the end."),
            ("On ne dit pas le t.", "You don't say the t.", "« On » is 'you' or 'people' in general."),
            ("Excusez-moi, vous êtes Marc ?", "Excuse me, are you Marc?", "The z of « excusez » is silent. The s of « vous » sounds like a z, because « êtes » starts with a vowel."),
            ("Il est étudiant, et elle est étudiante.", "He's a student, and she's a student.", "In « étudiant » the last t is silent. In « étudiante » you hear it."),
            ("Je suis avec deux amis.", "I'm with two friends.", "The x of « deux » is usually silent. Before a vowel you hear it as a z."),
        ],
        [
            ("Réceptionniste", "Bonjour, monsieur. Votre nom, s'il vous plaît ?", "Hello, sir. Your name, please?"),
            ("M. Thibaud", "Je m'appelle Marc Thibaud.", "My name is Marc Thibaud."),
            ("Réceptionniste", "Thibaud ? Ça s'écrit avec un t à la fin ?", "Thibaud? Is it spelt with a t at the end?"),
            ("M. Thibaud", "Non, avec un d. On ne dit pas le d.", "No, with a d. You don't say the d."),
            ("Réceptionniste", "D'accord. Merci, monsieur Thibaud.", "All right. Thank you, Mr Thibaud."),
        ],
        [
            reply("On entend la dernière lettre dans quel mot ?", "In which word do you hear the last letter?",
                  ["avec", "salut", "beaucoup"], "avec", "with",
                  "C is one of the four consonants you often hear at the end, with r, f, and l. The t of « salut » and the p of « beaucoup » are silent."),
            gap("Léa est ___.", "Léa is short.", ["petite", "petit", "petits"], "petite",
                "Léa is a woman, so « petite », and the -e makes you say the second t. « Petit » is for a man and « petits » for several people, and both end in a silent letter."),
            gap("Vous ___ anglais ?", "Do you speak English?", ["parlez", "parler", "parle"], "parlez",
                "With « vous » the verb ends in -ez. « Parler » sounds just the same, but it is the dictionary form, 'to speak'. « Parle » goes with « je »."),
            gap("On ___ « au revoir » en français.", "You say « au revoir » in French.", ["dit", "dis", "dites"], "dit",
                "With « on » it is « dit ». « Dis » goes with « tu » and sounds the same, since the last letter is silent in both. « Dites » goes with « vous »."),
            reply("Le s de « vous avez », ça se prononce comment ?", "How is the s of « vous avez » pronounced?",
                  ["Comme un z.", "On ne le dit pas.", "Comme un s."], "Comme un z.", "Like a z.",
                  "« Avez » starts with a vowel, so the s of « vous » comes back, and it sounds like a z. In « vous parlez » it stays silent."),
            build("Ça s'écrit avec un t à la fin.", "It's spelt with a t at the end.", extra=["une"],
                  why="The names of letters are masculine: « un t », « un d », « un e »."),
            build("Je suis avec deux amis.", "I'm with two friends.", extra=["ami"],
                  why="« Amis » has an -s for the plural, but you don't hear it. What you hear is « deux », with a z sound before « amis »."),
            translate("How is it pronounced?", "Comment ça se prononce ?",
                      accept=["Ça se prononce comment ?", "Comment est-ce que ça se prononce ?", "Comment cela se prononce-t-il ?", "Comment on prononce ça ?",
                              "Comment est-ce qu'on prononce ça ?", "On prononce ça comment ?", "Comment prononce-t-on ça ?", "Cela se prononce comment ?",
                              "Comment est-ce que cela se prononce ?", "Comment on le prononce ?"],
                      why="It works like « ça s'écrit comment ? », and « comment » can go first or last."),
            translate("He's a student, and she's a student.", "Il est étudiant, et elle est étudiante.",
                      accept=["Il est étudiant, elle est étudiante.", "C'est un étudiant, et c'est une étudiante."],
                      why="The -e of « étudiante » is silent, but it lets you hear the t."),
        ],
        more=[
            section("The last consonant", "La consonne finale",
                    "D, p, s, t, x, and z are silent at the end of most words: « grand », « beaucoup », « vous », « salut », « deux », « chez ». A few short "
                    "words keep theirs, like « bus », « fils » (son), and « sept ». "
                    "Among the four you often hear, watch the r: it is silent in « monsieur » and at the "
                    "end of verbs in -er, like « parler ». The c of « blanc » is silent too.",
                    [
                        ("Merci beaucoup, monsieur.", "Thank you very much, sir.", "You don't hear the p of « beaucoup » or the r of « monsieur »."),
                        ("Trois cafés, ça fait neuf euros.", "Three coffees, that's nine euros.", "Every s is silent here, and so is the t of « fait ». The f of « neuf » is said."),
                        ("Je viens à Paris en août.", "I'm coming to Paris in August.",
                         "« Août » sounds like « ou » in Québec. In France many people say the t as well."),
                    ]),
            section("The silent -e", "Le e muet",
                    "An -e with no accent isn't said at the end of a word, except in tiny ones like « je » and « de ». In the south of France you may hear it lightly. The consonant before it is always said. "
                    "That is often how you tell a woman from a man: « grande » and « grand », « française » and « français ». An é is always said: « café ».",
                    [
                        ("Il est français, elle est française.", "He's French, and she's French.", "« Français » ends in a vowel sound, « française » in a z sound."),
                        ("Un grand café et une grande salade, s'il vous plaît.", "A large coffee and a large salad, please.",
                         "You hear the d of « grande », but not the d of « grand »."),
                        ("Paul est petit, et Léa est petite.", "Paul is short, and Léa is short."),
                    ]),
            section("The letter h", "La lettre h",
                    "The h is never said. « Hôtel » starts with an o sound, and « th » is just a t: « thé », « Thomas ». « Le » (the) and « je » lose their e before most words in h, "
                    "as they do before a vowel: « l'hôtel », « j'habite ». "
                    "This h is called a silent h (h muet). Before a few words, such as « le héros » (hero) and « le hockey », « le » stays whole. You don't say their h either, but it is "
                    "called an aspirated h (h aspiré). « Ch » "
                    "usually sounds like English sh, as in « chez », and « ph » like f, as in « photo ».",
                    [
                        ("Thomas habite à Lille.", "Thomas lives in Lille.", "« Thomas » starts with a t, and « habite » with an a."),
                        ("L'hôtel est ici.", "The hotel is here."),
                        ("J'aime le hockey.", "I like hockey.", "Aspirated h: « le », not « l' »."),
                        ("Un thé, s'il vous plaît.", "A tea, please."),
                    ]),
            section("When a silent letter comes back", "Quand la consonne revient",
                    "Before a word that starts with a vowel or a silent h, many small words let you hear their last letter. An s or an x then sounds like a z: "
                    "« vous avez », « deux enfants », « les amis ». This link between two words is called a liaison. Learn « vous avez » and « les amis » as if each were one word.",
                    [
                        ("Vous avez un prénom français ?", "Do you have a French first name?", "The s of « vous » sounds like a z."),
                        ("J'ai trois enfants.", "I have three children.", "The s of « trois » sounds like a z."),
                        ("C'est un petit hôtel.", "It's a small hotel.", "The h doesn't count, so you hear the last t of « petit »."),
                    ]),
        ],
    ),
    lesson(
        "a1-nasal-vowels", "Say on, an, in, and u", "Les voyelles nasales et le u",
        "Tell « bon » from « bonne », « cinq » from « cent », and « tu » from « tout ».",
        "Distinguer « bon » de « bonne », « cinq » de « cent » et « tu » de « tout ».",
        "In « bon », the n isn't said as an n. It tells you to let the vowel out through your nose as well as your mouth, and to stop before your "
        "tongue goes up for an n. These are the nasal vowels. There are three main ones: « on » as in « bon », « an » or « en » as in « blanc » and "
        "« cent », and « in » or « ain » as in « vin » and « pain ». « Un bon vin blanc » (a good white wine) has all three.",
        "vin pain vent oncle tante cousin maman temps bon:adjectif blanc",
        [
            ("Un bon vin blanc, s'il vous plaît.", "A good white wine, please.", "Four nasal vowels in a row, one in each of the first four words."),
            ("Mon oncle a cinquante ans.", "My uncle is fifty.", "« Mon » and « oncle » have the same vowel, and you hear an n between them."),
            ("Mes enfants ont faim.", "My children are hungry.", "French says 'have hunger': « avoir faim »."),
            ("Ça prend combien de temps ?", "How long does it take?", "« Temps » ends in the nasal vowel. The m, p, and s are silent."),
            ("C'est une bonne question.", "That's a good question.", "« Bonne » isn't nasal: you say the n. « Question » ends in the vowel of « bon »."),
            ("Vous avez une minute ?", "Do you have a minute?", "« Vous » has the vowel of « douze ». « Une » and the end of « minute » have the vowel of « tu »."),
        ],
        [
            ("Léa", "Bonjour. C'est combien, la lampe ?", "Hello. How much is the lamp?"),
            ("Vendeur", "Cent euros, madame.", "A hundred euros, madam."),
            ("Léa", "Cinq euros ? Super !", "Five euros? Great!"),
            ("Vendeur", "Non, pas cinq. Cent !", "No, not five. A hundred!"),
            ("Léa", "Ah, cent euros ! C'est un peu cher.", "Oh, a hundred euros! That's a bit expensive."),
            ("Vendeur", "Bon. Cinquante ?", "All right. Fifty?"),
        ],
        [
            reply("On entend le n dans quel mot ?", "In which word do you hear the n?",
                  ["bonne", "cousin", "bon"], "bonne", "good (before a feminine noun)",
                  "The n is doubled and an -e follows, so you say it. In « cousin » and « bon » the n is the last letter, and it only makes the vowel nasal."),
            reply("Quel mot finit comme « vin » ?", "Which word ends like « vin »?",
                  ["pain", "oncle", "vent"], "pain", "bread",
                  "« In » and « ain » are two spellings of one sound. « Vent » ends like « blanc », and « oncle » ends in an l."),
            gap("Ça prend combien de ___ ?", "How long does it take?", ["temps", "tante", "trente"], "temps",
                "« Temps » is 'time', and it ends in the vowel. In « tante » (aunt) and « trente » (thirty), the -e makes you say the t."),
            gap("Julie est ___.", "Julie is American.", ["américaine", "américain", "américains"], "américaine",
                "Julie is a woman, so « américaine », and you hear the n. « Américain » is for a man and ends in the vowel of « vin ». « Américains » is for several people."),
            gap("Ma fille a ___ ans.", "My daughter is twelve.", ["douze", "deux", "treize"], "douze",
                "« Douze » has the « ou » of « vous ». « Deux » is two, and « treize » thirteen. All three have a z sound before « ans », so listen to the vowel."),
            build("Mon cousin vient demain matin.", "My cousin's coming tomorrow morning.", extra=["ma"],
                  why="« Cousin » is masculine, so « mon ». « Cousin », « vient », « demain », and « matin » all end in the vowel of « vin »."),
            build("C'est une bonne question.", "That's a good question.", extra=["bon"],
                  why="« Question » is feminine, so « bonne », with an n you can hear."),
            translate("My uncle is fifty.", "Mon oncle a cinquante ans.", accept=["Mon oncle a 50 ans."],
                      why="Age goes with « avoir », and « ans » can't be left out."),
            translate("My children are hungry.", "Mes enfants ont faim.",
                      why="« Avoir faim » is 'to be hungry'. With several children, the verb is « ont »."),
        ],
        more=[
            section("One sound, several spellings", "Un son, plusieurs écritures",
                    "« An », « am », « en », and « em » usually sound the same: « tante », « lampe », « vent », « temps ». So do « in », « im », « ain », and « aim »: « cinq », « pain », « faim ». "
                    "The « ien » of « bien » and « chien » ends in that sound too. The m takes the place of the n before b and p: « combien », « lampe ».",
                    [
                        ("Ma tante a trente ans.", "My aunt is thirty.", "The same vowel three times: « tante », « trente », « ans »."),
                        ("Mon cousin vient demain matin.", "My cousin's coming tomorrow morning.", "The vowel of « vin » four times: « cousin », « vient », « demain », « matin »."),
                        ("Mon oncle habite à Lyon.", "My uncle lives in Lyon."),
                        ("Cinq euros, ou cent euros ?", "Five euros, or a hundred euros?",
                         "« Cinq » has the vowel of « vin » and ends in a k. « Cent » has the vowel of « blanc », and you hear its t before « euros »."),
                    ]),
            section("When you do say the n", "Quand on dit le n",
                    "The vowel usually isn't nasal when another vowel follows the n or m, or when the letter is doubled. Then you say the n or m as in English: « une », « année », « bonne », « pomme ». "
                    "That is how you hear the feminine of many words: « un, une », « bon, bonne », « canadien, canadienne ».",
                    [
                        ("Le pain est bon, et la salade est bonne.", "The bread is good, and the salad is good."),
                        ("Marc est canadien, et Julie est canadienne.", "Marc is Canadian, and Julie is Canadian."),
                        ("J'ai un cousin et une cousine.", "I have two cousins, a man and a woman."),
                        ("Bonne année, maman !", "Happy New Year, Mum!", "« Bonne » and « année » have no nasal vowel. « Maman » ends in one."),
                    ]),
            section("Un, in France and in Québec", "« Un » en France et au Québec",
                    "In Québec, « un », « brun », and « lundi » have a vowel of their own, like the one of « vin » but with the lips rounded. In Paris and the north of France, most people "
                    "say « un » and « in » the same way. Both are right. « An » and « in » don't sound quite the same in Montréal as in Paris either, so listen to people from both.",
                    [
                        ("Mon frère est brun.", "My brother has brown hair."),
                        ("J'ai un chien brun.", "I have a brown dog.", "In Québec, « un » and « brun » have one vowel and « chien » another. In Paris, many people use the same one in all three."),
                        ("À lundi !", "See you on Monday!"),
                    ]),
            section("Tu or tout: u and ou", "« Tu » ou « tout » ?",
                    "« Ou » is the vowel of English 'soup': « vous », « douze », « tout » (all). English has no « u ». Say 'ee', hold it, and round your lips as if to whistle: « tu », « une », « jus ». "
                    "In Québec, a t or a d before the sound « u » or « i » has a little s or z after it: « tu » is close to 'tsu', and « dix » to 'dzis'.",
                    [
                        ("Elle a deux ans.", "She's two."),
                        ("Elle a douze ans.", "She's twelve.", "Only the vowel changes. « Deux » has the « eu » of « euro »."),
                        ("C'est tout ?", "Is that all?"),
                        ("Un jus de pomme, s'il vous plaît.", "An apple juice, please."),
                    ]),
        ],
    ),
    lesson(
        "a1-plurals", "The plural of nouns", "Le pluriel des noms",
        "Talk about several things, and hear when there is more than one.",
        "Parler de plusieurs choses et entendre s'il y en a plus d'une.",
        "Most nouns add an -s in the plural, as in English: « un livre, des livres ». But nobody says this -s, so « livre » and « livres » sound the same. What you hear is the word "
        "in front: « le livre » or « les livres », « mon ami » or « mes amis ». Listen for « les », « des », and « mes », and always say them yourself. A noun that already ends "
        "in -s, -x, or -z doesn't change: « un prix, des prix ».",
        "gâteau cadeau animal cheval journal hôpital cheveu œil œuf jeu prix",
        [
            ("J'ai deux chats et un chien.", "I have two cats and a dog."),
            ("Tu aimes les animaux ?", "Do you like animals?", "« Un animal, des animaux ». For things in general, French keeps « les »."),
            ("Mes voisins parlent italien.", "My neighbours speak Italian.", "« Parle » and « parlent » sound the same. « Mes » tells you there are several neighbours."),
            ("Elle a les cheveux longs.", "She has long hair.", "Hair is plural in French. « Un cheveu » is a single hair."),
            ("Il y a trois gâteaux sur la table.", "There are three cakes on the table."),
            ("Je voudrais six œufs, s'il vous plaît.", "I'd like six eggs, please.", "You say the f in « un œuf », but not in « des œufs »."),
        ],
        [
            ("Nadia", "Samedi, c'est l'anniversaire de Léo. On achète un gâteau ?", "It's Léo's birthday on Saturday. Shall we buy a cake?"),
            ("Tom", "Deux gâteaux ! Il y a neuf enfants.", "Two cakes! There are nine children."),
            ("Nadia", "D'accord. Et les cadeaux ?", "OK. What about presents?"),
            ("Tom", "Il aime les animaux et les jeux.", "He likes animals and games."),
            ("Nadia", "Alors, un livre sur les chevaux et un jeu.", "Then a book about horses and a game."),
        ],
        [
            gap("Regarde les ___ !", "Look at the horses!", ["chevaux", "chevals", "cheval"], "chevaux",
                "Most nouns in -al end in -aux in the plural: « un cheval, des chevaux ». « Chevals » doesn't exist, and « cheval » is a single horse."),
            gap("Paul a les ___ noirs.", "Paul has black hair.", ["cheveux", "chevaux", "cheveu"], "cheveux",
                "Hair on the head is « les cheveux », always with -eux when you mean all of it. « Chevaux » are horses, and « cheveu » is one single hair."),
            gap("___ magasins sont fermés.", "The shops are closed.", ["Les", "Le", "La"], "Les",
                "« Magasins » and « sont » are plural, so « les ». « Magasin » and « magasins » sound the same, so in speech « les » shows the plural."),
            gap("Il y a deux ___ pour Lyon.", "There are two buses to Lyon.", ["bus", "buses", "buss"], "bus",
                "A noun that ends in -s stays as it is: « un bus, deux bus ». « Buses » is the English plural."),
            reply("Vous désirez ?", "What would you like?",
                  ["Deux gâteaux, s'il vous plaît.", "Deux gâteau, s'il vous plaît.", "Un gâteaux, s'il vous plaît."], "Deux gâteaux, s'il vous plaît.",
                  "Two cakes, please.",
                  "After « deux », « gâteau » takes an -x. « Deux gâteau » would sound just the same in a shop, since the -x is silent, "
                  "but it is a spelling mistake. « Un » is only one cake, so it can't go with « gâteaux »."),
            build("Où sont mes livres ?", "Where are my books?", extra=["mon"],
                  why="Several books: « mes livres » and « sont ». « Mon livre » would be one."),
            build("Mes voisins parlent italien.", "My neighbours speak Italian.", extra=["parle"],
                  why="Several neighbours: « parlent ». The ending -ent is silent, so it sounds like « parle »."),
            translate("Do you like animals?", "Tu aimes les animaux ?",
                      accept=["Vous aimez les animaux ?", "Est-ce que tu aimes les animaux ?", "Est-ce que vous aimez les animaux ?", "Aimes-tu les animaux ?",
                              "Aimez-vous les animaux ?", "Tu aimes bien les animaux ?", "Vous aimez bien les animaux ?"],
                      why="« Animal » becomes « animaux », and after « aimer » French keeps « les »."),
            translate("I'd like six eggs, please.", "Je voudrais six œufs, s'il vous plaît.",
                      accept=["Je voudrais six œufs, s'il te plaît.", "J'aimerais six œufs, s'il vous plaît.", "J'aimerais six œufs, s'il te plaît.",
                              "Je voudrais 6 œufs, s'il vous plaît.", "Je voudrais 6 œufs, s'il te plaît.", "J'aimerais 6 œufs, s'il vous plaît.",
                              "J'aimerais 6 œufs, s'il te plaît.", "Six œufs, s'il vous plaît."],
                      why="« Œuf » takes a plain -s. You hear a z sound after « six », and no f."),
        ],
        more=[
            section("What you hear", "Ce qu'on entend",
                    "Since the -s is silent, you hear the plural in the small word in front: « un » becomes « des », « le » and « la » become « les "
                    "», « mon » and « ma » become « mes ». Before a vowel or a silent h, you also hear a z: « les amis », « mes enfants ». The verb "
                    "can help too, as with « est » and « sont ».",
                    [
                        ("Le magasin est ouvert.", "The shop is open."),
                        ("Les magasins sont ouverts.", "The shops are open."),
                        ("Mes amis arrivent samedi.", "My friends are arriving on Saturday.", "« Arrive » and « arrivent » sound the same. You hear « mes » and its z."),
                        ("Il y a deux bus et trois taxis.", "There are two buses and three taxis.", "« Bus » already ends in -s, so it doesn't change."),
                    ]),
            section("-x after -eau and -eu", "Un -x après -eau et -eu",
                    "Nouns in -eau, and nearly all those in -eu, take an -x, which is silent too: « des gâteaux », « des bateaux », « des jeux ». Nouns in -ou take an -s, except seven. "
                    "The ones you'll need are « genoux » (knees), « bijoux » (jewellery), and « choux » (cabbages).",
                    [
                        ("Vous avez des jeux pour enfants ?", "Do you have any children's games?"),
                        ("Il y a beaucoup de bateaux aujourd'hui.", "There are a lot of boats today."),
                        ("Elle adore les bijoux.", "She loves jewellery."),
                    ]),
            section("From -al to -aux", "De -al à -aux",
                    "This plural you can hear: « un journal, des journaux », « un animal, des animaux ». « Le travail » (work) changes in the same way: « des travaux » are building work or roadworks. "
                    "A few nouns in -al just take an -s, like « des festivals ». And one plural looks nothing like its singular: « un œil, des yeux ».",
                    [
                        ("Il y a deux hôpitaux dans la ville.", "There are two hospitals in the town."),
                        ("Mon père achète deux journaux le dimanche.", "My father buys two newspapers on Sundays."),
                        ("Il y a des travaux dans ma rue.", "There are roadworks in my street."),
                        ("Léo a les yeux bleus.", "Léo has blue eyes.", "« Bleu » takes an -s, not an -x."),
                    ]),
            section("One in English, several in French", "Singulier ou pluriel ?",
                    "« Les cheveux » (hair), « les gens » (people), and « les vacances » (a holiday) are plural in French. It goes the other way for clothes with two legs: "
                    "one pair of trousers is « un pantalon », and one pair of jeans « un jean ». You'll also meet « des pantalons » and « des jeans » for "
                    "one pair. A family's name takes no -s: « les Martin ».",
                    [
                        ("Les gens sont sympas ici.", "People are nice here."),
                        ("Tu pars en vacances ?", "Are you going on holiday?"),
                        ("J'ai un pantalon noir.", "I have a pair of black trousers."),
                        ("On mange chez les Martin samedi.", "We're eating at the Martins' on Saturday."),
                    ]),
        ],
    ),
]

A2 = [
    lesson(
        "a2-liaison", "Link your words: the liaison", "La liaison",
        "Know when a silent letter comes back, and when it never does.",
        "Savoir quand une consonne muette se prononce, et quand elle reste muette.",
        "Many words end in a consonant you don't say. When the next word starts with a vowel or a silent h, that consonant may come back and join the two words: « vous » ends in a vowel "
        "sound, but in « vous avez » you hear a z. Words that belong closely together always link: « les amis », « ils ont », « un petit hôtel », « dans une heure ». "
        "After « et », there is never a link. After a noun in the singular, there is none either, apart from set phrases.",
        "voyelle ensemble appartement étage hôpital ancien:adjectif haricot octobre énorme",
        [
            ("Ils ont un petit appartement.", "They have a small flat.", "Two links: a z in « ils ont », and a t in « petit appartement »."),
            ("On a acheté un ordinateur en avril.", "We bought a computer in April.", "You hear an n in « on a », « un ordinateur », and « en avril »."),
            ("Elles habitent chez une amie.", "They live at a friend's.", "Without the z you would hear one woman: « elle habite »."),
            ("C'est un très bon hôtel.", "It's a very good hotel.", "Before a silent h, « bon » sounds like « bonne »."),
            ("Vous êtes arrivés à quelle heure ?", "What time did you arrive?", "« Vous êtes » always links. « Êtes arrivés » can be said with a z or without."),
            ("Un café et un thé, s'il vous plaît.", "A coffee and a tea, please.", "The t of « et » is never said."),
        ],
        [
            ("Karim", "Ils sont sympas, tes voisins ?", "Are your neighbours nice?"),
            ("Julie", "Oui, très. Ils ont une fille et deux garçons.", "Yes, very. They have a daughter and two sons."),
            ("Karim", "Et ils ont un chien ?", "And do they have a dog?"),
            ("Julie", "Non, un énorme chat !", "No, a huge cat!"),
            ("Karim", "Ils sont arrivés cet été ?", "Did they move here this summer?"),
            ("Julie", "Non, ils sont arrivés en octobre.", "No, they moved here in October."),
        ],
        [
            reply("Quel son est-ce qu'on entend entre « ils » et « ont » ?", "What sound do you hear between « ils » and « ont »?",
                  ["Le son z.", "Le son s.", "Le son t."], "Le son z.", "The z sound.",
                  "In a link, -s, -x, and -z all sound like a z. With an s sound, people would hear « ils sont », 'they are'."),
            gap("Elles ___ froid.", "They're cold.", ["ont", "sont", "a"], "ont",
                "« Avoir froid » is 'to be cold', so « elles ont froid », with a z sound. « Elles sont » has a clear s. « A » goes with « elle »."),
            reply("Où est-ce qu'on fait la liaison ?", "Where do you make the link?",
                  ["les hôpitaux", "les haricots", "les héros"], "les hôpitaux", "the hospitals",
                  "The h of « hôpital » doesn't count, so you hear a z. The h of « haricot » and « héros » acts like a consonant (« h aspiré »), so "
                  "there's no liaison before them."),
            gap("C'est un ___ ami.", "He's a good friend.", ["bon", "bonne", "bons"], "bon",
                "« Ami » is masculine, so you write « bon », even if it sounds like « bonne » here. « Bons » would go with several friends."),
            gap("C'est ___ ancienne école.", "It's my old school.", ["mon", "ma", "mes"], "mon",
                "« École » is feminine, but « ma » becomes « mon » before a vowel or a silent h, and its n links to « ancienne ». « Mes » is for several schools."),
            build("Elles habitent chez une amie.", "They live at a friend's.", extra=["à"],
                  why="« Chez » is 'at someone's home'. Its z links to « une »."),
            build("Vous êtes arrivés à quelle heure ?", "What time did you arrive?", extra=["avez"],
                  why="« Arriver » goes with « être » in the passé composé."),
            translate("They have a small flat.", "Ils ont un petit appartement.",
                      accept=["Elles ont un petit appartement.", "Ils ont un petit appart.", "Elles ont un petit appart."],
                      why="« Petit » goes before the noun. Say a z after « ils » and a t after « petit »."),
            translate("It's a very good hotel.", "C'est un très bon hôtel.", accept=["Cet hôtel est très bon.", "C'est un hôtel très bien."],
                      why="« Bon » goes before the noun, and « très » before « bon »."),
        ],
        more=[
            section("Required liaisons", "Liaisons obligatoires",
                    "Link an article, a number, or an adjective to the noun that follows it: « des œufs », « trois étages », « un petit appartement ». Link a pronoun to its verb: « nous avons », « on habite ». "
                    "Link « dans », « en », « chez », « sans », and « très » to the next word. Set phrases link too, like « tout à l'heure » and « de temps en temps ».",
                    [
                        ("Nous avons trois enfants.", "We have three children.", "Two links, both with a z."),
                        ("Je reviens dans une heure.", "I'll be back in an hour."),
                        ("Elle vient de temps en temps.", "She comes from time to time.", "« Temps en » links with a z."),
                        ("Vous avez des amis ici ?", "Do you have friends here?"),
                    ]),
            section("How the sound changes", "Le son qui change",
                    "In a link, -s, -x, and -z sound like a z, and -d sounds like a t: « un grand hôtel ». An -n is said as an n. « Un », « mon », and « on » usually keep their nasal vowel before it, "
                    "but « bon » and « ancien » sound like « bonne » and « ancienne ». « Premier » and « dernier » let you hear their r: « au premier étage "
                    "». The f of « neuf » becomes a v in two places: « neuf heures » and « neuf ans ».",
                    [
                        ("C'est un grand hôpital.", "It's a big hospital.", "The d of « grand » sounds like a t."),
                        ("Il est neuf heures.", "It's nine o'clock.", "The f of « neuf » sounds like a v."),
                        ("Mon ancien appartement est au dixième étage.", "My old flat is on the tenth floor.", "« Ancien » sounds like « ancienne » before « appartement »."),
                    ]),
            section("No liaison", "Liaisons interdites",
                    "There is no liaison after « et », or after a noun in the singular, apart from set phrases: « un étudiant anglais ». There is "
                    "none before « onze » and « oui ». The same goes for words that start with an « h aspiré », an h that acts like a consonant: "
                    "« les haricots », « les héros », « en haut ». Before these words, « le » doesn't become « l' »: « le haricot ». A dictionary "
                    "marks them, often with a star.",
                    [
                        ("J'adore les haricots verts.", "I love green beans.", "No z before « haricots »."),
                        ("Mon chat est malade.", "My cat is ill.", "« Chat » is a noun in the singular, so its t stays silent."),
                        ("Elle a un fils et une fille.", "She has a son and a daughter.", "Nothing links « et » to « une ». The s of « fils » is part of the word and always said."),
                        ("Mes fils ont onze ans.", "My sons are eleven.", "Nothing links « ont » to « onze »."),
                    ]),
            section("Optional liaisons", "Liaisons facultatives",
                    "Other liaisons are optional: after « être », as in « elle est ici »; after « avoir » in the passé composé (past, a finished "
                    "action), as in « ils ont acheté »; after « pas »; or between a plural noun and its adjective. You'll hear them in the news and "
                    "in a speech, and few of them among friends, in France and in Québec alike. « C'est un » is the one you'll hear most. With the "
                    "others, when in doubt, leave them out.",
                    [
                        ("Je suis allé à Québec.", "I went to Québec City.", "« Je suis allé » with a z sounds careful, without it relaxed."),
                        ("Ce n'est pas important.", "It isn't important.", "Most people don't link « pas » when they chat."),
                        ("On a visité des villes intéressantes.", "We visited some interesting towns."),
                    ]),
            section("When the liaison changes the meaning", "Quand la liaison change le sens",
                    "Some pairs differ only by a liaison. « Ils ont » (they have) has a z, and « ils sont » (they are) an s. « Elle arrive » and "
                    "« elles arrivent » are the same but for the z.",
                    [
                        ("Elle arrive demain.", "She's arriving tomorrow."),
                        ("Elles arrivent demain.", "They're arriving tomorrow.", "You hear a z after « elles »."),
                        ("Ils ont faim, et ils sont fatigués.", "They're hungry, and they're tired."),
                    ]),
        ],
    ),
    lesson(
        "a2-tout", "All, every, everything", "Tout, toute, tous, toutes",
        "Say every day, all day, everyone, and everything.",
        "Dire tous les jours, toute la journée, tout le monde et tout.",
        "Before a noun, « tout » agrees with it, and the article stays: « tout le gâteau », « toute la journée », « tous les jours », « toutes les semaines ». In the singular it means the whole of one "
        "thing, and in the plural all of them, or every one. So « toute la semaine » is all week, and « toutes les semaines » is every week. On its own, « tout » is 'everything' "
        "and doesn't change: « j'ai tout compris ».",
        "#tous-les-jours #tout-le-temps #pas-du-tout journée monde gâteau seul entier",
        [
            ("Je prends le métro tous les jours.", "I take the metro every day."),
            ("Il a plu toute la journée.", "It rained all day."),
            ("Tout le monde est là ?", "Is everyone here?", "« Tout le monde » is several people, but its verb is singular."),
            ("J'ai tout mangé.", "I ate everything.", "« Tout » goes between « avoir » and the past participle."),
            ("Tout va bien ?", "Is everything OK?"),
            ("On vient tous les deux.", "We're both coming.", "Two women say « toutes les deux »."),
        ],
        [
            ("Camille", "Tu as tout pris ?", "Have you got everything?"),
            ("Marc", "Oui, toutes les valises sont dans la voiture.", "Yes, all the suitcases are in the car."),
            ("Camille", "Et les jouets de Léo ?", "And Léo's toys?"),
            ("Marc", "Pas tous ! On part une semaine, pas toute l'année.", "Not all of them! We're going for a week, not the whole year."),
            ("Camille", "Bon. Tout le monde est prêt ? On y va !", "OK. Is everyone ready? Let's go!"),
        ],
        [
            gap("Il a neigé ___ la nuit.", "It snowed all night.", ["toute", "tout", "toutes"], "toute",
                "One whole night, and « nuit » is feminine: « toute la nuit ». « Tout » is masculine, and « toutes » needs a plural: « toutes les nuits », every night."),
            gap("Elle court ___ les matins.", "She runs every morning.", ["tous", "tout", "toutes"], "tous",
                "« Matins » is masculine and plural, so « tous les matins ». « Tout » is singular, and « toutes » is feminine."),
            gap("Tout le monde ___ content.", "Everyone's happy.", ["est", "sont", "es"], "est",
                "« Tout le monde » goes with « est », like « il ». « Sont » goes with « les gens »: « les gens sont contents »."),
            gap("Ma grand-mère habite ___ seule.", "My grandmother lives all on her own.", ["toute", "tout", "tous"], "toute",
                "For a woman, « toute seule ». A man says « tout seul »."),
            reply("Il reste du gâteau ?", "Is there any cake left?",
                  ["Non, on a tout mangé.", "Non, on a mangé toute.", "Non, on tout a mangé."], "Non, on a tout mangé.", "No, we ate it all.",
                  "« Tout » on its own goes between « a » and « mangé », and it keeps this form whatever you ate."),
            reply("On entend le s de « tous » dans quelle phrase ?", "In which sentence do you hear the s of « tous »?",
                  ["Ils sont tous là.", "Je lis tous les jours.", "Tous les bus sont là."], "Ils sont tous là.", "They're all here.",
                  "Here « tous » stands on its own, for 'all of them', so you say the s. Before « les » it is silent, and « tous » sounds like « tout »."),
            build("Il y a un bus toutes les dix minutes.", "There's a bus every ten minutes.", extra=["tous"],
                  why="« Minutes » is feminine, so « toutes ». With a number, « toutes les » still means 'every'."),
            build("Je n'ai pas tout compris.", "I didn't understand everything.", extra=["tous"],
                  why="« Tout » goes after « pas » and before the past participle. « Tous » would be about several people or things."),
            translate("Is everyone here?", "Tout le monde est là ?",
                      accept=["Est-ce que tout le monde est là ?", "Tout le monde est ici ?", "Est-ce que tout le monde est ici ?", "On est tous là ?", "Nous sommes tous là ?"],
                      why="'Everyone' is « tout le monde », with a verb in the singular."),
            translate("We're both coming.", "On vient tous les deux.",
                      accept=["On vient toutes les deux.", "Nous venons tous les deux.", "Nous venons toutes les deux.", "Nous venons tous deux.", "Nous venons toutes deux."],
                      why="« Tous les deux » is 'both', for two people or two things. When both are feminine, it is « toutes les deux »."),
        ],
        more=[
            section("The whole, or every", "Tout le, tous les",
                    "« Tout le » and « toute la » are the whole of one thing: « tout le film », « toute la famille ». « Tous les » and « toutes les » are all the things, or how often: « tous les soirs ». "
                    "Add a number for a longer gap: « tous les deux jours » is every other day. For a length of time, use « journée », « matinée », and « soirée »: « toute la journée ».",
                    [
                        ("Elle a travaillé toute la semaine.", "She worked all week."),
                        ("Elle travaille toutes les semaines.", "She works every week."),
                        ("Je cours tous les deux jours.", "I run every other day."),
                        ("Toute la famille est venue.", "The whole family came."),
                    ]),
            section("Everything and everyone", "Tout et tout le monde",
                    "« Tout » alone is 'everything', or 'all' in « c'est tout » (that's all). As the object, it goes after the verb (« il mange tout »), "
                    "but before a past participle or an infinitive: « j'ai tout vu », « je veux tout voir ». « Tout le monde » is 'everyone', not 'the "
                    "whole world', which is « le monde entier ».",
                    [
                        ("Tout est prêt pour la fête.", "Everything's ready for the party."),
                        ("Je n'ai pas tout compris.", "I didn't understand everything.", "With « ne… pas », « tout » comes after « pas »."),
                        ("Tout le monde aime le chocolat.", "Everyone likes chocolate."),
                        ("Elle a voyagé dans le monde entier.", "She has travelled all over the world."),
                    ]),
            section("The s of « tous »", "Le s de « tous »",
                    "Before a noun, the s of « tous » is silent: « tous les jours ». When « tous » stands for the people or things themselves, you say it: 'tooss'. "
                    "« Toute » and « toutes » sound the same. In everyday Québec speech, « tout » itself often sounds like « toute ».",
                    [
                        ("Tous mes amis sont venus.", "All my friends came.", "The s is silent, before « mes amis »."),
                        ("Mes amis sont tous venus.", "My friends all came.", "You say the s."),
                        ("Elles sont toutes d'accord.", "They all agree."),
                        ("C'est pour vous tous.", "It's for all of you.", "You say the s."),
                    ]),
            section("Tout seul, tout de suite", "Tout seul, tout de suite",
                    "Before an adjective or an adverb, « tout » means 'very' or 'completely': « tout petit », « tout près ». With a feminine word that "
                    "starts with a consonant, it becomes « toute » or « toutes »: « toute petite », « toutes petites ». "
                    "In set phrases it never changes: « tout de suite » (right away), « tout droit » (straight on), « pas du tout » (not at all).",
                    [
                        ("Il est venu tout seul.", "He came all on his own."),
                        ("La gare est tout près.", "The station's very close."),
                        ("J'arrive tout de suite.", "I'll be right there."),
                        ("Je n'aime pas du tout ce film.", "I don't like this film at all.", ["Je n'aime pas ce film du tout."]),
                    ]),
        ],
    ),
    lesson(
        "a2-object-pronouns", "Use le, la, and les", "Les pronoms le, la, les",
        "Avoid repeating a noun with le, la, les, me, te, nous, and vous.",
        "Éviter de répéter un nom avec le, la, les, me, te, nous et vous.",
        "Object pronouns go before the verb, not after it as in English: « je la vois » (I see her). Only a positive command puts them after: « "
        "prends-le ». Before a vowel or a silent h, « le » and « la » become « l' », « me » becomes « m' », and « te » becomes « t' ». With a verb "
        "and an infinitive, the pronoun goes before the infinitive: « je vais le faire ». In the passé composé (past, a finished action) it goes before avoir, and the "
        "participle agrees with a feminine or plural pronoun: « je l'ai vue ».",
        "voir connaître chercher trouver appeler aider entendre",
        [
            ("Tu connais Léa ? Oui, je la connais bien.", "Do you know Léa? Yes, I know her well."),
            ("Où sont mes clés ? Je les cherche partout.", "Where are my keys? I'm looking for them everywhere."),
            ("Je t'appelle demain.", "I'll call you tomorrow."),
            ("Tu peux m'aider ?", "Can you help me?"),
            ("Je vais l'acheter.", "I'm going to buy it.", "With aller and an infinitive, the pronoun goes before the infinitive."),
            ("Je ne le trouve pas.", "I can't find it.", "In the negative, ne and pas go around the pronoun and the verb together."),
        ],
        [
            ("Nora", "Tu as vu mon téléphone ?", "Have you seen my phone?"),
            ("Sam", "Non, je ne l'ai pas vu. Tu l'as cherché dans ton sac ?", "No, I haven't seen it. Did you look for it in your bag?"),
            ("Nora", "Oui, il n'est pas là. Tu peux m'appeler ?", "Yes, it's not there. Can you call me?"),
            ("Sam", "D'accord, je t'appelle… Écoute, ça sonne !", "OK, I'm calling you… Listen, it's ringing!"),
            ("Nora", "Ah, je l'entends ! Il est sous le canapé.", "Ah, I can hear it! It's under the sofa."),
        ],
        [
            gap("Tu vois Paul ce soir ? Oui, je ___ vois à 20 heures.", "Are you seeing Paul tonight? Yes, I'm seeing him at 8 p.m.",
                ["le", "lui", "la"], "le", "Voir takes a direct object, and Paul is masculine: « le »."),
            gap("Mes lunettes ? Je ___ ai perdues.", "My glasses? I've lost them.", ["les", "leur", "la"], "les",
                "Lunettes is plural, so « les ». Perdues agrees with it."),
            gap("Cette chanson ? Je ne ___ connais pas.", "That song? I don't know it.", ["la", "le", "lui"], "la",
                "Chanson is feminine, so « la », before the verb."),
            gap("Tu écris à ta sœur ? Oui, je ___ écris souvent.", "Do you write to your sister? Yes, I write to her often.",
                ["lui", "la", "l'"], "lui", "Écrire à quelqu'un takes « à », so the pronoun is « lui »."),
            reply("Tu as acheté le pain ?", "Did you buy the bread?",
                  ["Oui, je l'ai acheté.", "Oui, j'ai acheté le.", "Oui, je lui ai acheté."], "Oui, je l'ai acheté.",
                  "Yes, I bought it.", "The pronoun goes before avoir, and « le » becomes « l' »."),
            build("Je ne la connais pas.", "I don't know her.", extra=["lui"],
                  why="« Connaître » takes a direct object, so 'her' is « la ». « Lui » goes with verbs that take « à », such as « parler à »."),
            build("Je vais les inviter.", "I'm going to invite them.", extra=["leur"],
                  why="« Inviter » takes a direct object, so 'them' is « les ». It goes before the infinitive, not before « vais »."),
            translate("I'll call you tomorrow.", "Je t'appelle demain.",
                      accept=["Je vous appelle demain.", "Je vais t'appeler demain.", "Je vais vous appeler demain.",
                              "Je t'appellerai demain.", "Je vous appellerai demain.", "Je te téléphone demain.",
                              "Je vous téléphone demain.", "Je te téléphonerai demain.", "Je vous téléphonerai demain.",
                              "Je vais te téléphoner demain.", "Je vais vous téléphoner demain.",
                              "Demain, je t'appelle.", "Demain, je vous appelle."],
                      why="« Te » goes before the verb and becomes « t' » before a vowel or a silent h. The présent (present tense) is fine for a plan, since "
                          "« demain » says when."),
        ],
        more=[
            section("In the past", "Au passé composé",
                    "The pronoun goes before avoir. If it stands for something feminine or plural, the past participle agrees with "
                    "it, though you often can't hear the difference. « Lui » and « leur » change nothing: « je leur ai parlé ».",
                    [
                        ("Ta lettre ? Je l'ai lue hier.", "Your letter? I read it yesterday."),
                        ("Les photos, tu les as prises où ?", "The photos, where did you take them?",
                         "Here you can hear the agreement: pris becomes prises.", ["Les photos, où tu les as prises ?"]),
                        ("Je ne les ai pas vus.", "I didn't see them."),
                    ]),
            section("Le or lui?", "Le ou lui ?",
                    "Verbs with « à » before a person, such as parler à, téléphoner à, and répondre à, take « lui » or « leur ». "
                    "Other verbs, such as voir, aider, appeler, and écouter, have no « à »: the person or thing comes straight after them. It is their direct object, and it becomes « le », « la », or « les ». Go by the French "
                    "verb, not the English one.",
                    [
                        ("J'aide ma mère. Je l'aide.", "I help my mother. I help her."),
                        ("Je parle à ma mère. Je lui parle.", "I talk to my mother. I talk to her."),
                        ("Je les écoute, mais je ne leur réponds pas.", "I listen to them, but I don't answer them."),
                    ]),
        ],
    ),
    lesson(
        "a2-relatives", "Link ideas with qui, que, and où", "Relier avec qui, que et où",
        "Describe people, things, and places with qui, que, and où.",
        "Décrire des personnes, des choses et des lieux avec qui, que et où.",
        "« Qui » is followed by a verb: it is the subject (« l'ami qui habite à Lyon »). « Que » is followed by a subject and a verb: it is the "
        "object (« l'ami que j'appelle »), and becomes « qu' » before a vowel or a silent h. « Qui » never shortens: « l'ami qui arrive ». « Où » is "
        "for places and also for times: « le jour où je suis arrivé ». Unlike English, French never leaves the word out: the film I saw is « le film "
        "que j'ai vu ».",
        "ami ville jour film restaurant voisin photo",
        [
            ("C'est la femme qui habite à côté.", "That's the woman who lives next door."),
            ("Le film que j'ai vu hier était génial.", "The film I saw yesterday was great."),
            ("Voici la ville où je suis né.", "This is the town where I was born."),
            ("J'ai un ami qui parle cinq langues.", "I have a friend who speaks five languages."),
            ("C'est le livre que tu m'as conseillé ?", "Is that the book you recommended to me?"),
            ("Je me souviens du jour où on s'est rencontrés.", "I remember the day we met.", "Où also works for times: le jour où, l'année où."),
        ],
        [
            ("Clara", "C'est qui, sur la photo ?", "Who's that in the photo?"),
            ("Max", "C'est mon cousin qui vit au Canada.", "That's my cousin who lives in Canada."),
            ("Clara", "Et la maison derrière ?", "And the house behind?"),
            ("Max", "C'est la maison où on va chaque été.", "That's the house where we go every summer."),
            ("Clara", "Elle est belle ! Et le chien que tu tiens ?", "It's lovely! And the dog you're holding?"),
            ("Max", "C'est Filou, le chien de ma tante.", "That's Filou, my aunt's dog."),
        ],
        [
            gap("J'ai une voisine ___ fait du yoga.", "I have a neighbour who does yoga.", ["qui", "que", "où"], "qui",
                "A verb (fait) comes straight after, so « qui »."),
            gap("C'est le restaurant ___ on a mangé samedi.", "That's the restaurant where we ate on Saturday.", ["où", "qu'", "qui"], "où",
                "A place where something happened takes « où ». « Que » (« qu' » before a vowel or a silent h) would be the object of a verb (« le "
                "restaurant que j'aime »), and « qui » its subject (« le restaurant qui ferme »)."),
            gap("Le pull ___ tu portes est joli.", "The sweater you're wearing is nice.", ["que", "qui", "où"], "que",
                "A subject (tu) comes next, so « que »."),
            gap("Dis-moi ___ tu penses.", "Tell me what you think.", ["ce que", "ce qui", "que"], "ce que",
                "What in the middle of a sentence, before a subject (tu), is « ce que »."),
            reply("Quel gâteau tu veux ?", "Which cake do you want?",
                  ["Celui qui est au chocolat.", "Celui que est au chocolat.", "Celui où est au chocolat."], "Celui qui est au chocolat.",
                  "The chocolate one.", "A verb (est) comes next, so « qui »."),
            build("C'est la ville où je suis né.", "It's the town where I was born.", extra=["que"],
                  why="You were born in the town, so it's « où », 'where'. « Que » would be the object of a verb: « la ville que j'aime »."),
            build("Le livre que je lis est long.", "The book I'm reading is long.", extra=["qui"],
                  why="A subject (« je ») comes next, so « que ». English can leave out 'that', but French can't leave out « que »."),
            translate("The film I saw was too long.", "Le film que j'ai vu était trop long.",
                      accept=["Le film que j'ai regardé était trop long."],
                      why="« Que » can't be left out, even though English says 'the film I saw'. « Était » describes how it was."),
        ],
        more=[
            section("Qui or que?", "Qui ou que ?",
                    "Look at what comes next. A verb means « qui », even with ne, me, or le in front of it; a subject such as je, tu, Marie, or les enfants "
                    "means « que ».",
                    [
                        ("Le train qui part à midi est complet.", "The train that leaves at noon is full."),
                        ("Le train que je prends part à midi.", "The train I'm taking leaves at noon."),
                        ("La dame qu'on a vue au marché est ma prof.", "The lady we saw at the market is my teacher.",
                         "The participle agrees with que when que stands for something feminine or plural: vue."),
                    ]),
            section("Ce qui, ce que", "Ce qui, ce que",
                    "To say what in the middle of a sentence (the thing that), use « ce qui » before a verb and « ce que » before a subject.",
                    [
                        ("Dis-moi ce que tu veux.", "Tell me what you want."),
                        ("Ce qui m'intéresse, c'est l'histoire.", "What interests me is history."),
                        ("Je ne comprends pas ce qu'il dit.", "I don't understand what he's saying."),
                    ]),
        ],
    ),
    lesson(
        "a2-negation", "Say never, nothing, nobody", "Dire jamais, rien, personne",
        "Say never, nothing, nobody, no longer, and only.",
        "Dire jamais, rien, personne, plus et ne… que.",
        "Like « ne… pas », the other negatives go around the verb: « ne… jamais » (never), « ne… rien » (nothing), « ne… plus » "
        "(no longer), « ne… personne » (nobody). In the passé composé (past, a finished action), « personne » goes after the participle: « je n'ai vu personne ». "
        "In speech « ne » is often dropped (« je sais pas »), but write it, and say it when you want to sound careful.",
        "jamais plus encore toujours seulement vide oublier",
        [
            ("Je ne bois jamais de café le soir.", "I never drink coffee in the evening."),
            ("Il n'y a rien dans le frigo.", "There's nothing in the fridge."),
            ("Je ne connais personne ici.", "I don't know anyone here."),
            ("Elle n'habite plus à Paris.", "She doesn't live in Paris any more."),
            ("Je n'ai qu'une heure.", "I've only got an hour.", "« Ne… que » isn't really a negative: it means only. So des doesn't become de: « je ne mange que des légumes »."),
            ("Personne n'est venu.", "Nobody came.", "As a subject, personne and rien come first, still with ne."),
        ],
        [
            ("Zoé", "Tu as fait les courses ?", "Did you do the shopping?"),
            ("Malik", "Non, je n'ai rien acheté. Je n'ai plus d'argent.", "No, I didn't buy anything. I've got no money left."),
            ("Zoé", "Tu ne fais jamais rien !", "You never do anything!"),
            ("Malik", "Ce n'est pas vrai, j'ai fait la vaisselle hier.", "That's not true, I did the dishes yesterday.",
             ["Ce n'est pas vrai, hier j'ai fait la vaisselle."]),
            ("Zoé", "Une fois ! Tu ne la fais qu'une fois par mois.", "Once! You only do them once a month."),
        ],
        [
            gap("Je ne vais ___ au cinéma, je préfère la télé.", "I never go to the cinema, I prefer TV.",
                ["jamais", "rien", "personne"], "jamais", "'Never' is « ne… jamais ». « Rien » is 'nothing', and « personne » is 'nobody'."),
            gap("Il n'y a ___ dans la rue.", "There's nobody in the street.", ["personne", "rien", "jamais"], "personne",
                "'Nobody' is « ne… personne ». « Rien » is 'nothing', and « jamais » is 'never'."),
            gap("Désolé, il n'y a ___ de pain.", "Sorry, there's no bread left.", ["plus", "jamais", "personne"], "plus",
                "'None left' is « ne… plus ». After a negative, du becomes de."),
            reply("Tu veux quelque chose ?", "Do you want anything?", ["Non, rien, merci.", "Non, personne, merci.", "Non, jamais, merci."],
                  "Non, rien, merci.", "No, nothing, thanks.", "« Quelque chose » is 'something', and its opposite is « rien ». « Personne » is the opposite of « quelqu'un », and « jamais » is 'never'."),
            build("Je n'ai jamais pris l'avion.", "I've never flown.", extra=["pas"],
                  why="« Jamais » takes the place of « pas », so you never use both. It goes before the participle."),
            build("Elle ne mange que des légumes.", "She only eats vegetables.", extra=["pas"],
                  why="« Ne… que » is 'only'. « Que » goes right before the thing you limit, and there's no « pas »."),
            translate("I don't know anyone here.", "Je ne connais personne ici.", accept=["Je connais personne ici.",
                                                                                          "Ici, je ne connais personne."],
                      why="« Ne… personne » is 'not… anyone', with no « pas ». You use « connaître » for knowing people."),
            translate("She doesn't live here any more.", "Elle n'habite plus ici.", accept=["Elle habite plus ici.", "Elle ne vit plus ici."],
                      why="« Ne… plus » is 'not any more'. « Ne » becomes « n' » before a vowel or a silent h."),
        ],
        more=[
            section("In the past", "Au passé",
                    "« Ne » goes before avoir or être, and « pas, jamais, rien, plus » before the participle. « Personne » goes "
                    "after the participle.",
                    [
                        ("Je n'ai jamais vu la mer.", "I've never seen the sea."),
                        ("On n'a rien mangé.", "We didn't eat anything."),
                        ("Je n'ai rencontré personne.", "I didn't meet anyone."),
                    ]),
            section("Still, not yet, no longer", "Encore, pas encore, plus",
                    "« Encore » can mean still: « il dort encore ». « Ne… pas encore » is 'not yet', and « ne… plus » is 'no longer'. « Encore » goes right after « pas ».",
                    [
                        ("Il dort encore.", "He's still asleep."),
                        ("Le magasin n'est pas encore ouvert.", "The shop isn't open yet."),
                        ("Je n'ai pas encore mangé.", "I haven't eaten yet.", "Before the participle, like « jamais »."),
                    ]),
            section("One-word answers", "Répondre en un mot",
                    "On their own, the negative words drop « ne ». « Pas du tout » means not at all, and « moi non plus » means me "
                    "neither. To say yes to a negative question, use « si ». In Québec, « oui » is common too.",
                    [
                        ("Tu as faim ? Pas du tout.", "Are you hungry? Not at all."),
                        ("Qui a appelé ? Personne.", "Who called? Nobody."),
                        ("Tu n'aimes pas le froid ? Moi non plus.", "You don't like the cold? Me neither."),
                        ("Tu n'as pas faim ? Si, un peu.", "Aren't you hungry? Yes, a little."),
                    ]),
        ],
    ),
    lesson(
        "b1-cest-il-est", "C'est or il est?", "C'est ou il est ?",
        "Choose between c'est and il est, elle est, ils sont.",
        "Choisir entre c'est et il est, elle est, ils sont.",
        "Before a determiner (un, le, mon…) or a name, use « c'est »: « c'est un ami », « c'est Marie ». Before an adjective alone, "
        "describing a person or thing already named, use « il est » or « elle est »: « il est sympa ». Jobs and nationalities "
        "work like adjectives after « il est » (« il est médecin ») and like nouns after « c'est » (« c'est un médecin »). As a noun, a nationality takes a capital: « c'est une Italienne ». For a "
        "general comment on something, use « c'est » and a masculine adjective: « Paris, c'est beau ».",
        "professeur facile difficile vrai important intéressant médecin",
        [
            ("C'est mon voisin. Il est très gentil.", "That's my neighbour. He's very kind."),
            ("Elle est infirmière.", "She's a nurse."),
            ("C'est une infirmière formidable.", "She's a wonderful nurse.", "With an adjective, the job becomes a noun: c'est une…",
             ["C'est une formidable infirmière."]),
            ("Tu as vu Venise ? C'est magnifique !", "Have you seen Venice? It's magnificent!"),
            ("Ce livre ? Il est passionnant.", "This book? It's gripping."),
            ("Il est important de dormir assez.", "It's important to get enough sleep.",
             "Il est + adjective + de is the careful pattern; in speech, « c'est important de… » is common."),
        ],
        [
            ("Léo", "C'est qui, la fille avec Marc ?", "Who's the girl with Marc?"),
            ("Jade", "C'est Camille. Elle est italienne.", "That's Camille. She's Italian."),
            ("Léo", "Ah bon ? Elle parle très bien français.", "Really? She speaks French very well.",
             ["Ah bon ? Elle parle français très bien."]),
            ("Jade", "Oui, c'est une prof de français, en fait !", "Yes, she's a French teacher, actually!"),
            ("Léo", "Ah, c'est logique.", "Ah, that makes sense."),
        ],
        [
            gap("___ un excellent cuisinier.", "He's an excellent cook.", ["C'est", "Il est", "Elle est"], "C'est",
                "Before un, use « c'est »."),
            gap("Mon frère ? ___ avocat.", "My brother? He's a lawyer.", ["Il est", "C'est", "Il est un"], "Il est",
                "A job with no article works like an adjective, so « il est ». With « un », it would be « c'est un avocat »."),
            gap("Le ski, ___ fatigant mais génial.", "Skiing is tiring but great.", ["c'est", "il est", "elle est"], "c'est",
                "A general comment on an activity: « c'est »."),
            gap("Cette robe ? ___ trop chère.", "This dress? It's too expensive.", ["Elle est", "C'est", "Il est"], "Elle est",
                "One particular dress, and chère is feminine: « elle est ». « C'est » would need the masculine, cher."),
            reply("C'est qui ?", "Who's that?", ["C'est ma cousine.", "Elle est ma cousine.", "Il est ma cousine."], "C'est ma cousine.",
                  "It's my cousin.", "Before ma, use « c'est »."),
            build("C'est facile à comprendre.", "It's easy to understand.", extra=["de"],
                  why="« C'est » points to something already mentioned, so it's « à » + infinitive. « Il est facile de » introduces what comes "
                      "next."),
            build("Il est important de voter.", "It's important to vote.", extra=["à"],
                  why="« Il est » + adjective takes « de » before an infinitive that comes next. « À » goes with « c'est facile à faire »."),
            translate("She's a doctor.", "Elle est médecin.", accept=["C'est un médecin.", "C'est une médecin.", "Elle est docteure.",
                                                                      "Elle est docteur.", "C'est un docteur.", "C'est une docteure."],
                      why="A job after « elle est » has no article. With « c'est », it needs one: « c'est un médecin »."),
        ],
        more=[
            section("Commenting on things", "Commenter",
                    "When you comment on an idea, an activity, or a place in general, French uses « c'est » and a masculine adjective, even after a "
                    "feminine or plural noun.",
                    [
                        ("Les vacances, c'est génial.", "Holidays are great."),
                        ("La cuisine thaïe, c'est épicé.", "Thai food is spicy."),
                        ("Apprendre une langue, c'est long.", "Learning a language takes a long time."),
                    ]),
            section("It's easy to…", "Il est facile de…",
                    "« Il est + adjective + de » introduces what comes next. « C'est + adjective + à » points back to something already mentioned.",
                    [
                        ("Il est difficile de trouver un logement.", "It's hard to find somewhere to live."),
                        ("Ce texte ? C'est difficile à traduire.", "This text? It's hard to translate."),
                        ("C'est facile à dire.", "That's easy to say."),
                    ]),
        ],
    ),
    lesson(
        "a2-obligation", "Must, have to, don't have to", "Il faut, devoir, ne pas être obligé de",
        "Say what you must do, what you mustn't do, and what you don't have to do.",
        "Dire ce qu'on doit faire, ce qu'il ne faut pas faire et ce qu'on n'est pas obligé de faire.",
        "« Il faut » + infinitive says something is necessary, for everyone: « il faut réserver ». « Devoir » says it about someone: « je dois "
        "partir ». In the negative they don't mean what English speakers expect: « il ne faut pas » and « tu ne dois pas » mean must not. "
        "For don't have to, say « tu n'es pas obligé de » or « pas besoin de ».",
        "falloir devoir besoin obliger interdire #avoir-besoin-de nécessaire",
        [
            ("Il faut réserver une table.", "You need to book a table."),
            ("Je dois partir à six heures.", "I have to leave at six."),
            ("Il ne faut pas fumer ici.", "You mustn't smoke here."),
            ("Tu n'es pas obligé de venir.", "You don't have to come."),
            ("Pas besoin de réserver, c'est un petit bar.", "No need to book, it's a small bar."),
            ("J'ai besoin d'un stylo.", "I need a pen."),
        ],
        [
            ("Anne", "Il faut apporter quelque chose ce soir ?", "Do we need to bring anything tonight?"),
            ("Yanis", "Non, tu n'es pas obligée. Mais si tu veux, apporte du pain.", "No, you don't have to. But if you like, bring some bread."),
            ("Anne", "D'accord. Je dois partir tôt, par contre.", "OK. I have to leave early, though."),
            ("Yanis", "Pas de problème. Il ne faut pas rater ton dernier train !", "No problem. You mustn't miss your last train!"),
        ],
        [
            gap("___ réserver pour le restaurant ?", "Do we need to book for the restaurant?", ["Il faut", "Il doit", "On faut"], "Il faut",
                "« Il faut » is a set form: it never takes another subject. « Il doit » would mean he must."),
            gap("Tu ___ pas obligé de m'aider.", "You don't have to help me.", ["n'es", "ne dois", "ne faut"], "n'es",
                "« Ne pas être obligé de » means not to have to. « Tu ne dois pas m'aider » would mean you mustn't help me."),
            gap("J'ai besoin ___ repos.", "I need some rest.", ["de", "du", "pour"], "de",
                "« Avoir besoin de » takes « de » with no article before a noun used in a general way: besoin de repos, besoin d'aide."),
            reply("Je dois apporter mon passeport ?", "Do I have to bring my passport?",
                  ["Non, pas besoin, ta carte d'identité suffit.", "Non, il ne faut pas l'oublier.", "Oui, tu n'es pas obligé de l'apporter demain."],
                  "Non, pas besoin, ta carte d'identité suffit.", "No, no need, your ID card is enough.",
                  "« Pas besoin » says it isn't necessary. « Il ne faut pas l'oublier » means you mustn't forget it, so « non » doesn't fit, and « oui » doesn't go with « tu n'es pas obligé »."),
            build("Tu n'es pas obligé de venir.", "You don't have to come.", extra=["dois"],
                  why="« Ne pas être obligé de » is 'not to have to'. « Tu ne dois pas venir » would mean 'you mustn't come'."),
            build("Il ne faut pas fumer ici.", "You mustn't smoke here.", extra=["dois"],
                  why="« Il ne faut pas » is a ban for everyone: 'you mustn't'. « Dois » would need « tu » or « je »."),
            translate("I have to work tomorrow.", "Je dois travailler demain.",
                      accept=["Il faut que je travaille demain.", "Demain, je dois travailler.", "Demain, il faut que je travaille.",
                              "Je suis obligé de travailler demain.", "Je suis obligée de travailler demain.",
                              "Demain, je suis obligé de travailler.", "Demain, je suis obligée de travailler."],
                      why="« Devoir » + infinitive: je dois travailler."),
            translate("You don't have to pay.", "Vous n'êtes pas obligé de payer.",
                      accept=["Tu n'es pas obligé de payer.", "Tu n'as pas besoin de payer.", "Vous n'avez pas besoin de payer.",
                              "Pas besoin de payer.", "Vous n'êtes pas obligés de payer.", "Tu n'es pas obligée de payer.",
                              "Vous n'êtes pas obligée de payer.", "Vous n'êtes pas obligées de payer.", "Tu n'as pas à payer.",
                              "Vous n'avez pas à payer.", "Ce n'est pas nécessaire de payer.", "Il n'est pas nécessaire de payer.",
                              "Tu n'es pas forcé de payer.", "Tu n'es pas forcée de payer.", "Vous n'êtes pas forcé de payer.",
                              "Vous n'êtes pas forcée de payer.", "Vous n'êtes pas forcés de payer.", "Vous n'êtes pas forcées de payer."],
                      why="« Ne pas être obligé de » or « ne pas avoir besoin de ». « Vous ne devez pas payer » would mean you mustn't pay."),
        ],
        more=[
            section("It takes time", "Il faut du temps",
                    "« Il faut » + a noun also says what something takes: « il faut deux heures pour aller à Lyon ». « Il me faut » means I need.",
                    [
                        ("Il faut deux heures en train.", "It takes two hours by train."),
                        ("Il faut des œufs pour cette recette.", "You need eggs for this recipe."),
                        ("Il me faut une nouvelle paire de chaussures.", "I need a new pair of shoes."),
                    ]),
            section("Rules and signs", "Les règles et les panneaux",
                    "Signs say « interdit de » or « défense de » (no …ing), and polite notices « merci de » + infinitive (please). "
                    "« Être obligé de » is also used in the positive: « je suis obligé de partir » (I have to go).",
                    [
                        ("Interdit de stationner.", "No parking."),
                        ("Merci de fermer la porte.", "Please close the door."),
                        ("Désolé, je suis obligé de partir.", "Sorry, I have to go."),
                    ]),
        ],
    ),
    lesson(
        "a2-how-long", "How long: depuis, il y a, pendant, en, dans", "Depuis, il y a, pendant, en, dans",
        "Say how long something has lasted, how long ago it happened, and when it will happen.",
        "Dire depuis combien de temps, il y a combien de temps et dans combien de temps.",
        "English uses 'for', 'ago', and 'in' where French has five words. « Depuis » + présent (present tense) is for something still going on (« j'habite ici "
        "depuis deux ans »). « Il y a » + passé composé (past, a finished action) is ago (« je suis arrivé il y a deux ans »). « Pendant » measures a period with a start and an end, "
        "often one that is over (« j'ai habité là pendant deux ans »). « En » says how long something takes, and « dans » when it will happen from now.",
        "depuis #il-y-a #ca-fait-que-duree durer an semaine mois heure",
        [
            ("J'apprends le français depuis six mois.", "I've been learning French for six months."),
            ("Je suis arrivé il y a trois jours.", "I arrived three days ago."),
            ("J'ai vécu à Québec pendant deux ans.", "I lived in Québec City for two years.", ["J'ai vécu pendant deux ans à Québec."]),
            ("J'ai fait le trajet en une heure.", "I did the journey in an hour."),
            ("Le train part dans dix minutes.", "The train leaves in ten minutes."),
            ("Tu habites ici depuis quand ?", "How long have you lived here?", ["Tu habites depuis quand ici ?"]),
        ],
        [
            ("Clara", "Tu travailles ici depuis longtemps ?", "Have you worked here long?", ["Tu travailles depuis longtemps ici ?"]),
            ("Raphaël", "Depuis mars. Je suis arrivé à Bordeaux il y a un an.", "Since March. I came to Bordeaux a year ago.",
             ["Depuis mars. Je suis arrivé il y a un an à Bordeaux."]),
            ("Clara", "Et avant ?", "And before that?"),
            ("Raphaël", "J'ai travaillé à Lille pendant cinq ans.", "I worked in Lille for five years.",
             ["J'ai travaillé pendant cinq ans à Lille."]),
            ("Clara", "Bon, la réunion commence dans cinq minutes. On y va ?", "Right, the meeting starts in five minutes. Shall we go?"),
        ],
        [
            gap("J'habite à Montréal ___ trois ans.", "I've lived in Montréal for three years.", ["depuis", "pendant", "il y a"], "depuis",
                "You still live there, so it's « depuis » with the présent. « Pendant » would need a finished period, and « il y a » means ago."),
            gap("Je l'ai rencontré ___ deux semaines.", "I met him two weeks ago.", ["il y a", "depuis", "dans"], "il y a",
                "Ago is « il y a », after a past tense. « Dans deux semaines » would be two weeks from now."),
            gap("J'ai lu ce livre ___ deux jours.", "I read this book in two days.", ["en", "dans", "pendant"], "en",
                "« En » says how long it took to finish. « Dans deux jours » is two days from now, and « pendant » would mean you read some of it "
                "over two days."),
            gap("On revient ___ une heure.", "We'll be back in an hour.", ["dans", "en", "il y a"], "dans",
                "« Dans » counts from now to when something happens. « En une heure » would say how long a task takes."),
            reply("Vous êtes en France depuis quand ?", "How long have you been in France?",
                  ["Depuis septembre.", "Il y a septembre.", "Pendant septembre."], "Depuis septembre.",
                  "Since September.",
                  "« Depuis quand ? » is answered with « depuis » and a date or a length of time. The other two don't work with a month."),
            build("J'apprends le français depuis six mois.", "I've been learning French for six months.", extra=["pendant"],
                accept=["J'apprends depuis six mois le français."],
                  why="You're still learning, so it's the présent with « depuis ». « Pendant » is for a period with an end."),
            build("Le train part dans dix minutes.", "The train leaves in ten minutes.", extra=["en"],
                  why="« Dans » counts from now. « En dix minutes » would say how long something takes."),
            translate("I arrived two days ago.", "Je suis arrivé il y a deux jours.",
                      accept=["Je suis arrivée il y a deux jours.", "Il y a deux jours que je suis arrivé.",
                              "Il y a deux jours que je suis arrivée.", "Ça fait deux jours que je suis arrivé.",
                              "Ça fait deux jours que je suis arrivée.",
                              "Je suis arrivé il y a 2 jours.", "Je suis arrivée il y a 2 jours."],
                      why="Ago is « il y a », after the passé composé."),
        ],
        more=[
            section("Ça fait… que", "Ça fait… que",
                    "« Ça fait » + a length of time + « que » means the same as « depuis », and it's very common in speech: « ça fait deux ans que "
                    "j'habite ici ». For something still going on, the verb is in the présent. For something that hasn't happened "
                    "since, both take the passé composé: « ça fait trois jours que je ne l'ai pas vu », « je ne l'ai pas vu depuis lundi ».",
                    [
                        ("Ça fait une heure que je t'attends !", "I've been waiting for you for an hour!"),
                        ("Ça fait combien de temps que tu habites ici ?", "How long have you lived here?"),
                        ("Ça fait trois ans qu'elle travaille ici.", "She's been working here for three years."),
                        ("Je ne l'ai pas vu depuis lundi.", "I haven't seen him since Monday."),
                    ]),
            section("En or dans?", "En ou dans ?",
                    "« En » is the time a task takes: « j'ai lu le livre en deux jours ». « Dans » is when something will happen: « je pars "
                    "dans deux jours ». « Pour » is a planned length of time: « je pars pour une semaine ».",
                    [
                        ("J'ai lu ce livre en deux jours.", "I read this book in two days."),
                        ("Je pars en vacances dans deux jours.", "I'm going on holiday in two days.",
                         ["Je pars dans deux jours en vacances."]),
                        ("Je pars pour une semaine.", "I'm going away for a week."),
                    ]),
        ],
    ),
    lesson(
        "a2-savoir-connaitre", "Say you know: savoir or connaître", "Savoir ou connaître",
        "Say what you know, who you know, and what you can do.",
        "Dire ce qu'on sait, qui on connaît et ce qu'on sait faire.",
        "French has two verbs for 'to know'. « Savoir » is for facts and skills: « je sais que tu as raison », « elle sait nager ». "
        "« Connaître » is for people, places, and things you've met, visited, or used: « je connais Léa », « tu connais Lyon ? ». "
        "What comes next often decides it: « que », « où », « quand », « comment », « si », or an infinitive all go with « savoir », and "
        "never with « connaître ». In the présent (present tense): je sais, nous savons, ils savent; je connais, il connaît, nous connaissons.",
        "savoir connaître nager conduire réponse vérité adresse #par-coeur",
        [
            ("Tu sais conduire ?", "Can you drive?", "For a skill you've learned, French says savoir where English says 'can'."),
            ("Je connais bien ce quartier.", "I know this neighbourhood well."),
            ("Je sais que tu as raison.", "I know you're right."),
            ("Vous savez si le magasin est ouvert ?", "Do you know if the shop is open?"),
            ("On se connaît depuis l'école.", "We've known each other since school."),
            ("Je ne sais pas encore.", "I don't know yet."),
        ],
        [
            ("Inès", "Tu connais Marc, le voisin d'en face ?", "Do you know Marc, who lives across the street?"),
            ("Théo", "Je le connais de vue, c'est tout. Pourquoi ?", "I know him by sight, that's all. Why?"),
            ("Inès", "Il sait réparer les vélos. Tu sais où il travaille ?", "He can fix bikes. Do you know where he works?"),
            ("Théo", "Non, mais je connais un bon magasin près de la gare.", "No, but I know a good shop near the station."),
            ("Inès", "Super ! Tu sais s'il est ouvert le lundi ?", "Great! Do you know if it's open on Mondays?"),
        ],
        [
            gap("Tu ___ où j'ai mis mes clés ?", "Do you know where I've put my keys?", ["sais", "connais", "peux"], "sais",
                "« Où » comes next, so it's « savoir ». « Connaître » needs a person, a place, or a thing after it, and « tu peux » means "
                "'you can'."),
            gap("Nous ___ bien la Bretagne.", "We know Brittany well.", ["connaissons", "savons", "connaissent"], "connaissons",
                "A place you've been to takes « connaître ». « Savons » would need a fact or a skill, and « connaissent » goes with « ils » "
                "or « elles »."),
            gap("Mon fils ne ___ pas nager.", "My son can't swim.", ["sait", "connaît", "sais"], "sait",
                "Swimming is something you learn, so it's « savoir » + infinitive. « Connaître » is never followed by an infinitive, and « sais » goes "
                "with « je » or « tu ». « Il ne peut pas nager » would mean that something stops him, such as a cold."),
            gap("Léa ? Oui, je ___ bien.", "Léa? Yes, I know her well.", ["la connais", "le connais", "la sais"], "la connais",
                "A person takes « connaître », and « la » stands for Léa. « Je le connais » would be about a man. « Savoir » doesn't go with a "
                "person: « je le sais » is 'I know that', about a fact."),
            reply("Tu connais Québec ?", "Do you know Québec City?",
                  ["Non, mais je sais que c'est beau.", "Non, mais je connais que c'est beau.", "Non, je ne sais pas Québec."],
                  "Non, mais je sais que c'est beau.", "No, but I know it's beautiful.",
                  "« Que » introduces a fact, so it's « savoir ». A city takes « connaître »: « je ne connais pas Québec »."),
            build("Je ne sais pas comment il s'appelle.", "I don't know what his name is.", extra=["connais"],
                  why="« Comment » comes next, so it's « savoir ». « Connais » would need a noun after it, such as « son nom »."),
            build("Tu connais un bon dentiste ?", "Do you know a good dentist?", extra=["sais"],
                  why="A person takes « connaître ». « Sais » would go with a fact: « tu sais où il y a un dentiste ? »."),
            translate("I don't know how to drive.", "Je ne sais pas conduire.",
                      why="« Savoir » + infinitive already means 'to know how to', so there's no « comment » here."),
            translate("I know you're tired.", "Je sais que tu es fatigué.",
                      accept=["Je sais que tu es fatiguée.", "Je sais que vous êtes fatigué.", "Je sais que vous êtes fatiguée.",
                              "Je sais que vous êtes fatigués.", "Je sais que vous êtes fatiguées."],
                      why="A fact takes « savoir », and « que » can't be left out, even though English says 'I know you're tired'."),
        ],
        more=[
            section("Can: savoir or pouvoir?", "Savoir ou pouvoir ?",
                    "English uses 'can' for both. « Savoir » + infinitive is a skill you've learned. « Pouvoir » + infinitive is about being "
                    "free, able, or allowed to do something.",
                    [
                        ("Elle sait lire et écrire.", "She can read and write."),
                        ("Je sais nager, mais je ne peux pas aujourd'hui.", "I can swim, but I can't today.",
                         "Swimming is a skill, but something stops you today.", ["Je sais nager, mais aujourd'hui je ne peux pas."]),
                        ("Tu peux ouvrir la fenêtre ?", "Can you open the window?"),
                    ]),
            section("Savoir que, savoir si", "Savoir que, savoir si",
                    "After « savoir », the question word is followed by the subject and then the verb, as in 'I know where he is': « je sais où il est ». "
                    "When the subject is a noun, the verb can also come first: « je sais où est Paul ». « Si » means 'if' or 'whether', and becomes « s' » "
                    "before « il » and « ils ».",
                    [
                        ("Je ne sais pas quand il arrive.", "I don't know when he's arriving."),
                        ("Vous savez combien ça coûte ?", "Do you know how much it costs?"),
                        ("On ne sait pas si le train est à l'heure.", "We don't know if the train is on time."),
                    ]),
            section("When both are right", "Quand les deux sont possibles",
                    "With a few nouns you can use either verb: a name, an answer, the truth, an address, a language, or a song or a poem you know by heart.",
                    [
                        ("Tu connais la réponse ?", "Do you know the answer?", "« Tu sais la réponse ? » is right too."),
                        ("Elle connaît cette chanson par cœur.", "She knows this song by heart.", "« Elle sait cette chanson par cœur » is right too."),
                        ("Qui connaît la vérité ?", "Who knows the truth?"),
                    ]),
            section("In the passé composé", "Au passé composé",
                    "In the passé composé (past, a finished action), « j'ai su » usually means 'I found out', and « j'ai connu » 'I met' or "
                    "'I got to know'. With « toujours », it's still 'known': « je l'ai toujours su » is 'I've always known'.",
                    [
                        ("J'ai connu mon mari à Lyon.", "I met my husband in Lyon."),
                        ("Je l'ai su par sa sœur.", "I found out from his sister."),
                        ("Comment est-ce que tu l'as su ?", "How did you find out?"),
                    ]),
        ],
    ),
    lesson(
        "a2-adverbs", "Say how: bien, vite, lentement", "Dire comment : bien, vite, lentement",
        "Say how you do something, and put these words in the right place.",
        "Dire comment on fait quelque chose et bien placer ces mots dans la phrase.",
        "Many adverbs are the feminine of an adjective + -ment, as English adds -ly: lente, « lentement »; facile, « facilement ». The most "
        "common ones have a form of their own: « bien » (well), « mal » (badly), and « vite » (fast, quickly). In French the adverb usually comes right "
        "after the verb, and never between the subject and the verb: 'I often read' is « je lis souvent ». The ending of these adverbs never changes: "
        "« elles parlent lentement ».",
        "bien mal vite lentement facilement vraiment heureusement doucement",
        [
            ("Tu conduis trop vite !", "You're driving too fast!"),
            ("J'ai mal dormi cette nuit.", "I slept badly last night."),
            ("Ferme la porte doucement !", "Close the door gently!", ["Ferme doucement la porte !"]),
            ("J'ai complètement oublié !", "I completely forgot!"),
            ("On se voit souvent.", "We often see each other."),
            ("Heureusement, j'ai mon parapluie.", "Luckily, I've got my umbrella."),
        ],
        [
            ("Paul", "Alors, ton examen du permis ?", "So, how was your driving test?"),
            ("Nina", "Ça s'est mal passé. J'ai roulé trop vite.", "It went badly. I drove too fast."),
            ("Paul", "Mince ! Tu conduis bien, d'habitude.", "Oh no! You usually drive well."),
            ("Nina", "Oui, mais j'ai vraiment eu peur.", "Yes, but I was really scared.", ["Oui, mais j'ai eu vraiment peur."]),
            ("Paul", "La prochaine fois, respire et roule doucement.", "Next time, breathe and drive slowly."),
            ("Nina", "Heureusement, j'ai encore une chance en mai.", "Luckily, I've got another chance in May."),
        ],
        [
            gap("Elle chante très ___.", "She sings very well.", ["bien", "bonne", "bon"], "bien",
                "To say how someone does something, you need the adverb « bien ». « Bon » and « bonne » are adjectives and describe a noun: « une "
                "bonne chanteuse »."),
            gap("Ce film est ___ drôle.", "This film is really funny.", ["vraiment", "vraiement", "vrai"], "vraiment",
                "« Vrai » ends in a vowel, so -ment goes straight on the masculine, with no e. « Vrai » alone is an adjective: « c'est vrai ».",
                accept=["très"]),
            gap("J'ai ___ mangé !", "I've eaten too much!", ["trop", "très", "trop de"], "trop",
                "'Too much' with a verb is « trop », and it goes before the participle. « Très » goes with an adjective or an adverb, and « trop de » "
                "with a noun: « trop de pain »."),
            gap("___, le musée est fermé aujourd'hui.", "Unfortunately, the museum is closed today.",
                ["Malheureusement", "Malheureuse", "Heureusement"], "Malheureusement",
                "'Unfortunately' is « malheureusement », from the feminine « malheureuse », which is an adjective (unhappy). « Heureusement » is the "
                "opposite, 'luckily'."),
            reply("Tu fais du sport ?", "Do you do any sport?",
                  ["Oui, je cours souvent le matin.", "Oui, je souvent cours le matin.", "Oui, je cours le souvent matin."],
                  "Oui, je cours souvent le matin.", "Yes, I often run in the morning.",
                  "The adverb comes right after the verb. Unlike 'often' in English, « souvent » can't stand between « je » and the verb, or between « le » "
                  "and « matin »."),
            build("Elle a très bien dormi.", "She slept very well.", extra=["bonne"],
                  why="« Bien » goes before the participle, with « très » in front of it. « Bonne » is an adjective: « une bonne nuit »."),
            build("On mange souvent au restaurant.", "We often eat out.", extra=["mangeons"],
                  accept=["On mange au restaurant souvent."],
                  why="« Souvent » comes after the verb. « On » takes the same form as « il »: « on mange », but « nous mangeons »."),
            translate("You speak too fast.", "Tu parles trop vite.",
                      accept=["Vous parlez trop vite.", "Tu parles trop rapidement.", "Vous parlez trop rapidement."],
                      why="« Vite » is the adverb. « Rapide » is an adjective: « un train rapide »."),
            translate("I really like this song.", "J'aime beaucoup cette chanson.",
                      accept=["J'aime vraiment cette chanson.", "J'aime vraiment beaucoup cette chanson.", "Cette chanson me plaît beaucoup.",
                              "Cette chanson me plaît vraiment."],
                      why="« Beaucoup » comes right after the verb. « J'aime vraiment » says it too."),
        ],
        more=[
            section("From adjective to adverb", "De l'adjectif à l'adverbe",
                    "Start from the feminine: douce, « doucement »; heureuse, « heureusement ». When the masculine ends in a vowel, start from the "
                    "masculine: poli, « poliment ». Adjectives in -ent and -ant change to -emment and -amment, which sound the same: évident, "
                    "« évidemment »; constant, « constamment ». Learn these by heart: lent, « lentement »; gentil, « gentiment »; énorme, « énormément ».",
                    [
                        ("Il répond toujours poliment.", "He always answers politely."),
                        ("Elle m'a gentiment prêté sa voiture.", "She kindly lent me her car.", ["Elle m'a prêté gentiment sa voiture."]),
                        ("Je l'ai vu récemment.", "I saw him recently.", "Récent ends in -ent, so the adverb ends in -emment."),
                        ("Évidemment, tu es invité !", "You're invited, of course!"),
                    ]),
            section("Bon or bien, rapide or vite", "Bon ou bien, rapide ou vite",
                    "« Bon », « mauvais », and « rapide » are adjectives and describe a noun. « Bien », « mal », and « vite » are adverbs and go with a verb. "
                    "One exception to learn: « sentir bon » (to smell good) and « "
                    "sentir mauvais » (to smell bad). After « c'est », both are right: « c'est bien » is "
                    "praise, and « c'est bon » is about taste or means 'that's fine'.",
                    [
                        ("C'est un bon joueur, il joue bien.", "He's a good player: he plays well."),
                        ("Elle est rapide : elle court vite.", "She's quick: she runs fast.",
                         "In casual speech in Québec, « vite » can be an adjective too: « elle est vite »."),
                        ("J'ai mal compris la question.", "I misunderstood the question."),
                        ("Ça sent bon !", "That smells good!"),
                    ]),
            section("With the passé composé", "Avec le passé composé",
                    "In the passé composé (past, a finished action), short, common adverbs usually go before the participle: « bien », « mal », "
                    "« trop », « assez », « beaucoup », « déjà », « souvent », « vraiment ». Most others go after it: « lentement », « tôt », « tard », « ici ». "
                    "Several in -ment fit in both places: « il a complètement changé », "
                    "« il a changé complètement ». « Vite » goes after it for speed (« il a roulé vite ») "
                    "and before it for 'soon' (« il a vite compris »). An adverb about the whole sentence often comes first.",
                    [
                        ("Il a beaucoup plu cette semaine.", "It's rained a lot this week.", ["Il a plu beaucoup cette semaine."]),
                        ("Elle a conduit lentement à cause de la neige.", "She drove slowly because of the snow."),
                        ("Je me suis levé tôt ce matin.", "I got up early this morning."),
                        ("Malheureusement, je n'ai pas bien compris.", "Unfortunately, I didn't quite understand."),
                    ]),
            section("Très, beaucoup, trop, assez", "Très, beaucoup, trop, assez",
                    "« Très » goes before an adjective or an adverb, and « beaucoup » goes with a verb. They never go together: 'very much' is just "
                    "« beaucoup ». « Trop » (too, too much) and « assez » (enough) go with adjectives, adverbs, and verbs. "
                    "Before a noun, add « de »: « beaucoup de travail », « trop de pain ». But « avoir faim », « avoir soif », and « avoir peur » take « très »: "
                    "« j'ai très faim ».",
                    [
                        ("J'aime beaucoup ton idée.", "I really like your idea."),
                        ("Tu travailles trop !", "You work too much!"),
                        ("Ce sac est assez grand pour nous deux.", "This bag is big enough for both of us."),
                        ("C'est trop bien !", "It's so good!", "Casual: trop can mean very or so, above all among young people."),
                    ]),
        ],
    ),
    lesson(
        "a2-verbs-a-de", "Start to, try to: verbs with à or de", "Commencer à, essayer de",
        "Say what you start, try, or forget to do, and what you ask others to do.",
        "Dire ce qu'on commence, essaie ou oublie de faire et ce qu'on demande aux autres.",
        "When one verb follows another, the second is an infinitive, and many verbs need « à » or « de » in between. With « à »: "
        "commencer, apprendre, réussir, and aider quelqu'un. With « de »: essayer, oublier, décider, finir, and arrêter. With nothing: vouloir, "
        "pouvoir, devoir, savoir, aimer, and espérer. English 'to' or -ing doesn't tell you which one it is, so learn the verb and its small word "
        "together: « commencer à », « essayer de ». « De » becomes « d' » before a vowel or a silent h.",
        "commencer essayer oublier décider réussir arrêter demander promettre",
        [
            ("Il commence à pleuvoir.", "It's starting to rain."),
            ("N'oublie pas d'acheter du pain !", "Don't forget to buy bread!"),
            ("J'apprends à conduire.", "I'm learning to drive."),
            ("J'essaie de manger moins de sucre.", "I'm trying to eat less sugar."),
            ("Elle a arrêté de fumer.", "She's stopped smoking."),
            ("Je lui ai demandé de m'aider.", "I asked him to help me.", "Lui can be a man or a woman."),
        ],
        [
            ("Emma", "Tu as réussi à réserver l'hôtel ?", "Did you manage to book the hotel?"),
            ("Lucas", "Non, j'ai oublié d'appeler !", "No, I forgot to call!"),
            ("Emma", "Lucas ! Tu m'as promis de le faire hier.", "Lucas! You promised me you'd do it yesterday."),
            ("Lucas", "Je sais. Je vais essayer d'appeler ce soir.", "I know. I'll try to call tonight."),
            ("Emma", "Et demande-leur de garder nos valises le dernier jour.", "And ask them to look after our suitcases on the last day."),
            ("Lucas", "D'accord. Arrête de t'inquiéter !", "OK. Stop worrying!"),
        ],
        [
            gap("J'ai décidé ___ changer de travail.", "I've decided to change jobs.", ["de", "à", "pour"], "de",
                "It's « décider de ». « À » goes with verbs like « commencer », and « pour » would give a reason: 'in order to'."),
            gap("Mon fils apprend ___ nager.", "My son is learning to swim.", ["à", "de", "pour"], "à",
                "It's « apprendre à ». « De » goes with verbs like « essayer », and « pour » would mean 'in order to'."),
            gap("___ te voir bientôt.", "I hope to see you soon.", ["J'espère", "J'espère de", "J'espère à"], "J'espère",
                "After « espérer », the infinitive comes straight away, with no « à » or « de », as after « vouloir » and « aimer »."),
            gap("J'ai demandé ___ de m'aider.", "I asked Paul to help me.", ["à Paul", "Paul", "pour Paul"], "à Paul",
                "The person you ask takes « à », and what you ask them to do takes « de ». « Demander Paul » would be asking to see him or speak to him."),
            gap("C'est difficile, mais j'essaie ___ faire.", "It's hard, but I'm trying to do it.", ["de le", "du", "pour le"], "de le",
                "It's « essayer de », and here « le » is a pronoun ('it'), so the two words stay apart. « Du » is only for the article: « le début du film ». « Essayer » isn't followed by « pour »."),
            reply("Pourquoi tu es en retard ?", "Why are you late?",
                  ["J'ai oublié de mettre mon réveil.", "J'ai oublié pour mettre mon réveil.", "J'ai oublié mettre mon réveil."],
                  "J'ai oublié de mettre mon réveil.", "I forgot to set my alarm.", "It's « oublier de ». « De » can't be left out before the infinitive, and « pour » would mean 'in order to'."),
            build("Elle m'aide à préparer le repas.", "She's helping me cook the meal.", extra=["de"],
                  why="It's « aider quelqu'un à ». « De » goes with verbs like « oublier » or « finir »."),
            build("J'ai promis à ma mère de l'appeler.", "I promised my mother I'd call her.", extra=["pour"],
                  why="« Promettre à quelqu'un de » + infinitive: the person takes « à », and the promise « de ». « Pour » isn't used after « promettre »."),
            translate("I'm trying to understand.", "J'essaie de comprendre.",
                      accept=["J'essaye de comprendre.", "Je tente de comprendre.", "Je cherche à comprendre."],
                      why="It's « essayer de ». In the présent (present tense), both « j'essaie » and « j'essaye » are right."),
        ],
        more=[
            section("Verbs with à", "Avec à",
                    "Among the most useful are commencer à, continuer à, apprendre à, réussir à (to manage to), penser à (to remember to), hésiter à, "
                    "aider quelqu'un à, and inviter quelqu'un à.",
                    [
                        ("Pense à prendre tes clés.", "Remember to take your keys."),
                        ("On a réussi à trouver un hôtel.", "We managed to find a hotel."),
                        ("Je continue à chercher un appartement.", "I'm still looking for a flat.", "« Continuer de » is just as right."),
                    ]),
            section("Verbs with de", "Avec de",
                    "Many more take « de »: essayer de, oublier de, décider de, choisir de, finir de, arrêter de, refuser de, éviter de, and rêver de. So "
                    "do many expressions with « avoir »: avoir envie de, avoir besoin de, and avoir peur de. But « avoir du mal » (to find it hard) takes « à »: "
                    "« j'ai du mal à dormir ».",
                    [
                        ("Vous avez fini de manger ?", "Have you finished eating?"),
                        ("Ils ont décidé de se marier.", "They've decided to get married."),
                        ("J'ai envie de rester à la maison.", "I feel like staying at home.",
                         "In Québec you'll also hear « j'ai le goût de rester à la maison »."),
                    ]),
            section("Verbs with nothing in between", "Sans préposition",
                    "The infinitive comes straight after vouloir, pouvoir, devoir, savoir, aimer, adorer, préférer, détester, espérer, and aller. « Venir » "
                    "changes its meaning: « viens voir » is 'come and see', while « je viens de le voir » is 'I've just seen it'.",
                    [
                        ("Je préfère marcher.", "I'd rather walk."),
                        ("On espère revenir l'année prochaine.", "We hope to come back next year."),
                        ("Viens voir !", "Come and see!"),
                    ]),
            section("Ask someone to do something", "Demander à quelqu'un de",
                    "The person takes « à », and the action « de »: « demander à Paul de venir ». Dire, permettre, proposer, conseiller, and promettre work the same "
                    "way. A pronoun for the person is « me », « te », « lui », « nous », « vous », or « leur ».",
                    [
                        ("Dis à ton frère de m'appeler.", "Tell your brother to call me."),
                        ("Je leur ai proposé de venir avec nous.", "I suggested they come with us."),
                        ("Le médecin m'a conseillé de me reposer.", "The doctor advised me to rest."),
                    ]),
            section("Not to do it", "Ne pas le faire",
                    "Before an infinitive, « ne pas » stays together. A pronoun goes just before the infinitive, and « à » and « de » never join with the "
                    "pronouns « le » and « les »: « j'ai oublié de le dire ».",
                    [
                        ("Essaie de ne pas oublier.", "Try not to forget."),
                        ("Je lui ai dit de ne pas attendre.", "I told her not to wait.", "Lui can be a man or a woman."),
                        ("On a oublié de les inviter.", "We forgot to invite them."),
                    ]),
        ],
    ),
]

B1 = [
    lesson(
        "b1-pronoun-order", "Put two pronouns together", "Combiner deux pronoms",
        "Use two pronouns together, as in je le lui donne and je t'en parle.",
        "Employer deux pronoms ensemble, comme dans je le lui donne et je t'en parle.",
        "When two pronouns go before the verb, the order is fixed: first me, te, se, nous, vous; then le, la, les; then lui, leur; "
        "then y; then en. So « il me le donne », « je le lui donne », « il y en a ». In a positive order the pronouns go after the "
        "verb, the thing before the person: « donne-le-moi ».",
        "donner prêter rendre expliquer envoyer montrer promettre",
        [
            ("Tu me prêtes ton vélo ? Oui, je te le prête.", "Will you lend me your bike? Yes, I'll lend it to you."),
            ("J'ai rendu le livre à Paul. Je le lui ai rendu hier.", "I gave the book back to Paul. I gave it back to him yesterday."),
            ("Il y a du pain ? Oui, il y en a.", "Is there any bread? Yes, there is."),
            ("Je vous en prie.", "You're welcome.", "A fixed polite phrase, also used for please, go ahead."),
            ("Ne m'en parle pas !", "Don't talk to me about it!"),
            ("Montre-la-moi.", "Show it to me.", "In a positive order: the verb, then le, la, or les, then moi, toi, lui, nous, vous, or leur."),
        ],
        [
            ("La cheffe", "Vous avez envoyé le rapport aux clients ?", "Have you sent the report to the clients?"),
            ("Inès", "Oui, je le leur ai envoyé ce matin.", "Yes, I sent it to them this morning."),
            ("La cheffe", "Et les chiffres de mars, vous me les avez donnés ?", "And the March figures, did you give them to me?"),
            ("Inès", "Pas encore. Je vous les envoie tout de suite.", "Not yet. I'll send them to you right away."),
            ("La cheffe", "Parfait. Et le budget, on en parle demain ?", "Perfect. And the budget, shall we talk about it tomorrow?"),
        ],
        [
            gap("Le dossier pour les clients ? Je ___ ai envoyé hier.", "The file for the clients? I sent it to them yesterday.",
                ["le leur", "leur le", "les leur"], "le leur", "« Le » comes before « leur »: « je le leur ai envoyé ». « Les » would be for several files."),
            gap("Tu me prêtes ta voiture ? D'accord, je ___ prête.", "Will you lend me your car? OK, I'll lend it to you.",
                ["te la", "la te", "la toi"], "te la", "« Me », « te », « nous », and « vous » come before « le », « la », and « les ». « Toi » can't replace « te » before the verb."),
            gap("Du café ? Oui, il ___ a encore.", "Coffee? Yes, there's still some.", ["y en", "en y", "en"], "y en",
                "Y comes before en: « il y en a »."),
            reply("Tu as rendu les clés à Marie ?", "Did you give the keys back to Marie?",
                  ["Oui, je les lui ai rendues.", "Oui, je lui les ai rendues.", "Oui, je leur les ai rendues."],
                  "Oui, je les lui ai rendues.", "Yes, I gave them back to her.",
                  "« Les » comes before « lui », and « rendues » agrees with « les » (the keys). « Leur » would mean to them, but "
                  "Marie is one person."),
            build("Je te le promets.", "I promise you.", extra=["lui"],
                  why="« Te » comes before « le ». The promise is made to you, so it's « te ». « Lui » would be to him or to her."),
            build("Il ne m'en a pas parlé.", "He didn't talk to me about it.", extra=["y"],
                  why="« Parler à quelqu'un de quelque chose »: « m' » is to me and « en » is about it. « En » always comes last."),
            translate("Give it to me (with two pronouns).", "Donne-le-moi.", accept=["Donnez-le-moi.", "Donne-la-moi.", "Donnez-la-moi."],
                  why="In a positive order, the thing comes first and then the person, with hyphens: « donne-le-moi ». Use « la » if the thing is feminine."),
            translate("You're welcome. (with two pronouns)", "Je vous en prie.", accept=["Je t'en prie."],
                  why="Learn « je vous en prie » whole. « Je t'en prie » is for someone you call « tu ». « De rien » says the same with no pronoun, "
                      "and it's more casual."),
        ],
        more=[
            section("In the past", "Au passé composé",
                    "Both pronouns go before avoir or être. The participle agrees with « la », « les », or a « l' » that stands for something feminine, but never with « en ».",
                    [
                        ("Ta clé ? Je te l'ai rendue.", "Your key? I gave it back to you."),
                        ("Des fraises ? J'en ai acheté.", "Strawberries? I bought some.", "No agreement with en."),
                        ("Les photos, il nous les a montrées.", "The photos, he showed them to us."),
                    ]),
            section("In orders", "À l'impératif",
                    "In a positive order, the pronouns follow the verb: le, la, or les first, then the person. « Moi » and « toi » "
                    "become « m' » and « t' » before en. In a negative order, the usual order comes back.",
                    [
                        ("Donne-le-lui.", "Give it to him."),
                        ("Donnez-m'en deux, s'il vous plaît.", "Give me two of them, please."),
                        ("Ne le lui dis pas.", "Don't tell him."),
                    ]),
        ],
    ),
    lesson(
        "b1-gerund", "Say how and while", "Le gérondif : en faisant",
        "Use en with an -ant form to say while, by, and how.",
        "Employer en et un participe présent pour dire pendant que, comment et par quel moyen.",
        "Take the nous form of the présent (present tense), drop -ons and add -ant: « nous prenons » gives « prenant ». Put « en » in front and you "
        "have the gérondif: « en prenant ». It says two things happen at the same time (« il chante en cuisinant »), or how "
        "something is done (« j'ai appris en lisant »). Both actions must have the same subject. Three verbs are irregular: étant, "
        "ayant, sachant.",
        "apprendre lire marcher chanter sortir traverser conduire",
        [
            ("Il chante en prenant sa douche.", "He sings in the shower."),
            ("J'ai appris le français en regardant des séries.", "I learned French by watching series."),
            ("Ne téléphone pas en conduisant !", "Don't phone while you're driving!"),
            ("En sortant du métro, tournez à droite.", "When you come out of the metro, turn right."),
            ("Je me suis fait mal en tombant.", "I hurt myself when I fell."),
            ("Tout en étant fatiguée, elle a fini son travail.", "Tired as she was, she finished her work.",
             "Tout en adds a contrast: even while, although."),
        ],
        [
            ("Yanis", "Ton français est super ! Tu l'as appris comment ?", "Your French is great! How did you learn it?"),
            ("Emma", "En vivant à Lyon pendant deux ans.", "By living in Lyon for two years.", ["En vivant pendant deux ans à Lyon."]),
            ("Yanis", "Et tu prenais des cours ?", "And did you take lessons?"),
            ("Emma", "Un peu, mais j'ai surtout progressé en parlant avec mes voisins.", "A bit, but I mostly improved by talking to my neighbours.",
             ["Un peu, mais j'ai progressé surtout en parlant avec mes voisins."]),
            ("Yanis", "C'est en forgeant qu'on devient forgeron !", "Practice makes perfect!"),
        ],
        [
            gap("Elle lit le journal en ___ son café.", "She reads the paper while drinking her coffee.",
                ["buvant", "boivant", "boire"], "buvant", "From « nous buvons »: buv- and -ant.",
                accept=["prenant"]),
            gap("On apprend en ___ des erreurs.", "You learn by making mistakes.", ["faisant", "faire", "fait"], "faisant",
                "After en comes the -ant form: faisant, from « nous faisons ».",
                accept=["commettant"]),
            gap("J'ai trouvé ce café en ___ dans le quartier.", "I found this café while walking around the area.",
                ["me promenant", "promenant", "se promenant"], "me promenant",
                "A reflexive verb keeps its pronoun, matching the subject: en me promenant.",
                accept=["me baladant", "marchant", "flânant"]),
            gap("Il est tombé en ___ la rue.", "He fell while crossing the street.", ["traversant", "traversé", "traverser"], "traversant",
                "Two things at the same time, same subject: en traversant."),
            reply("Comment tu as trouvé cet appartement ?", "How did you find this flat?",
                  ["En cherchant sur Internet.", "Pendant chercher sur Internet.", "En chercher sur Internet."], "En cherchant sur Internet.",
                  "By searching online.", "En and an -ant form says how."),
            build("Il travaille en écoutant de la musique.", "He works while listening to music.", extra=["pendant"],
                  why="« En » + the -ant form is enough for while. « Pendant » needs a noun after it, or « que » and a verb."),
            build("En arrivant, appelle-moi.", "Call me when you arrive.", extra=["quand"],
                  why="« En arrivant » already means when you arrive. « Quand » would need a verb of its own: « quand tu arrives »."),
            translate("I learned French by reading.", "J'ai appris le français en lisant.",
                      accept=["J'ai appris le français en lisant des livres.", "C'est en lisant que j'ai appris le français."],
                  why="By reading is « en lisant », from « nous lisons ». « Par » doesn't go before a verb like this."),
        ],
        more=[
            section("Same subject", "Le même sujet",
                    "The gérondif always refers to the subject of the sentence. If someone else does the second action, use "
                    "« pendant que » or « quand » with a verb instead.",
                    [
                        ("J'ai vu Paul en sortant.", "I saw Paul as I was leaving.", "You are the one leaving."),
                        ("J'ai vu Paul pendant qu'il sortait.", "I saw Paul as he was leaving."),
                        ("En arrivant, j'ai appelé ma mère.", "When I arrived, I called my mother."),
                    ]),
            section("Not every -ing", "Pas toujours -ing",
                    "English -ing is often not a gérondif in French. After a preposition other than « en », or as a subject, French uses the infinitive; "
                    "for something going on right now, the présent or « être en train de ».",
                    [
                        ("Merci de m'avoir aidé.", "Thanks for helping me."),
                        ("Nager, c'est bon pour le dos.", "Swimming is good for your back."),
                        ("Je suis en train de manger.", "I'm eating right now."),
                    ]),
        ],
    ),
    lesson(
        "b1-subjunctive", "First steps with the subjonctif", "Premiers pas avec le subjonctif",
        "Use the subjonctif (subjunctive) after il faut que, je veux que, pour que, and avant que.",
        "Employer le subjonctif après il faut que, je veux que, pour que et avant que.",
        "The subjonctif follows « que » when the first part of the sentence expresses a need, a wish, or a purpose: « il faut que "
        "tu viennes ». English often has an infinitive here ('I want you to come'), but French needs « que » and a verb: « je veux "
        "que tu viennes ». When both parts have the same subject, use the infinitive: « je veux partir », never « je veux que je "
        "parte ». To make the subjonctif, take the « ils » form of the présent (present tense), drop -ent and add -e, -es, -e, or -ent: ils "
        "partent, que je parte. With « nous » and « vous » it looks like the imparfait (past, a description or a habit): que nous partions. A few common verbs are "
        "irregular: être (que je sois), avoir (que j'aie), aller (que j'aille), faire (que je fasse), pouvoir (que je puisse), "
        "savoir (que je sache), vouloir (que je veuille).",
        "#il-faut-que vouloir #afin-de #avant-de-infinitif falloir",
        [
            ("Il faut que tu viennes demain.", "You have to come tomorrow."),
            ("Je veux que tu sois là.", "I want you to be there."),
            ("Il faut qu'on fasse les courses.", "We need to do the shopping."),
            ("Je te le dis pour que tu le saches.", "I'm telling you so that you know."),
            ("Rentre avant qu'il pleuve.", "Come home before it rains."),
            ("Elle veut que j'aille avec elle.", "She wants me to go with her."),
        ],
        [
            ("Maman", "Il faut que tu ranges ta chambre avant que tes cousins arrivent.", "You need to tidy your room before your cousins arrive."),
            ("Théo", "Je peux le faire ce soir ?", "Can I do it tonight?"),
            ("Maman", "Non, je veux que ce soit fait maintenant.", "No, I want it done now."),
            ("Théo", "D'accord, mais il faut que tu m'aides à porter les cartons.", "OK, but you need to help me carry the boxes."),
        ],
        [
            gap("Il faut que tu ___ patient.", "You have to be patient.", ["sois", "es", "être"], "sois",
                "« Il faut que » takes the subjonctif, and the subjonctif of être is « que tu sois »."),
            gap("Je veux que vous ___ la vérité.", "I want you to know the truth.", ["sachiez", "savez", "saviez"], "sachiez",
                "After « je veux que », the subjonctif: « que vous sachiez ». « Savez » is in the indicatif.",
                accept=["connaissiez"]),
            gap("Je veux ___ à la plage.", "I want to go to the beach.", ["aller", "que j'aille", "que je vais"], "aller",
                "The person who wants and the person who goes are the same, so French uses the infinitive."),
            gap("Parle plus fort pour qu'on t'___.", "Speak louder so that people can hear you.", ["entende", "entend", "entendra"], "entende",
                "« Pour que » takes the subjonctif: « qu'on entende ». With « on », « il », or « elle », it ends in -e for every verb except être and avoir."),
            reply("Il faut que je parte, il est tard.", "I have to go, it's late.",
                  ["D'accord, rentre bien !", "D'accord, alors reste encore un peu !", "Oui, je suis parti."], "D'accord, rentre bien !",
                  "OK, get home safely!",
                  "They have to leave, so you wish them a safe trip home. « Alors reste encore un peu » asks them to stay after "
                  "all, and « je suis parti » is about you."),
            build("Il faut que tu viennes demain.", "You have to come tomorrow.", extra=["viens"],
                  why="« Il faut que » takes the subjonctif: « que tu viennes ». « Viens » is in the indicatif."),
            build("Je veux que tu sois là.", "I want you to be there.", extra=["es"],
                  why="After « je veux que », the subjonctif of être is « que tu sois ». « Es » is in the indicatif."),
            translate("We need to talk.", "Il faut qu'on parle.",
                      accept=["Il faut que nous parlions.", "On doit parler.", "Nous devons parler.", "Il faut qu'on se parle.",
                              "On doit se parler.", "On a besoin de parler.", "Nous avons besoin de parler.", "Il faut qu'on discute.",
                              "Il faut que nous discutions.", "On doit discuter.", "Nous devons discuter.", "Nous devons nous parler.",
                              "Il faut que nous nous parlions."],
                      why="« Il faut que » + subjonctif. With « on », the subjonctif of parler is « qu'on parle »."),
        ],
        more=[
            section("Making the forms", "Former le subjonctif",
                    "Start from « ils » in the présent: ils finissent, que je finisse; ils prennent, que je prenne; ils écrivent, que j'écrive. « "
                    "Nous » and « vous » look like the imparfait: que nous prenions, que vous finissiez. Many verbs sound the same as in the présent "
                    "with je, tu, il, and ils.",
                    [
                        ("Il faut que je finisse ce dossier.", "I have to finish this file."),
                        ("Il faut que vous preniez le bus.", "You'll have to take the bus."),
                        ("Je veux qu'il écrive à sa grand-mère.", "I want him to write to his grandmother."),
                    ]),
            section("Other everyday triggers", "D'autres déclencheurs courants",
                    "« Il est important que », « je préfère que », « j'aimerais que », and « jusqu'à ce que » (until) also take the subjonctif. « "
                    "Après que » doesn't: it takes the indicatif (the usual form), though many speakers use the subjonctif after it too.",
                    [
                        ("Il est important que tout le monde soit d'accord.", "It's important that everyone agrees."),
                        ("Je préfère que tu me le dises maintenant.", "I'd rather you told me now."),
                        ("On attend jusqu'à ce qu'il arrive.", "We'll wait until he arrives."),
                    ]),
            section("Set phrases that take it", "Des tournures suivies du subjonctif",
                    "« Il vaut mieux que » (it's better that), « il est temps que » (it's time that), « à condition que » (provided that), and « "
                    "afin que » (so that, more formal than « pour que ») take the subjonctif. « Pourvu que » at the start of a sentence expresses a "
                    "hope. With no new subject, the first two take the infinitive: « il vaut mieux partir », « il est temps de partir ».",
                    [
                        ("Il vaut mieux que tu restes ici.", "You'd better stay here."),
                        ("Il est temps que tu prennes une décision.", "It's time you made a decision."),
                        ("Je viendrai à condition que tu m'attendes.", "I'll come provided that you wait for me."),
                        ("Merci de répondre afin que nous puissions organiser la soirée.", "Please reply so that we can organise the evening."),
                        ("Pourvu qu'il fasse beau demain !", "Let's hope it's sunny tomorrow!"),
                    ]),
        ],
    ),
    lesson(
        "b1-indirect-questions", "Asking indirectly", "Les questions indirectes",
        "Ask questions politely with je voudrais savoir, tu sais, and je me demande, and report what you don't know.",
        "Poser une question de manière polie avec je voudrais savoir, tu sais et je me demande, et dire ce qu'on ne sait pas.",
        "An indirect question is a question inside a sentence: « je me demande si elle viendra ». It has no « est-ce que », and the subject pronoun "
        "stays before the verb (« je me demande où il habite »), though a noun subject may follow it (« où se trouve la gare »). Some words change: "
        "a yes or no question takes « si » (« s'il » before il), « qu'est-ce que » becomes « ce que », and « qu'est-ce qui » becomes « ce qui ». Où, "
        "quand, comment, pourquoi, and combien stay as they are.",
        "demander savoir dire #lx-demander-verb",
        [
            ("Je me demande si elle viendra.", "I wonder if she'll come."),
            ("Tu sais où il habite ?", "Do you know where he lives?"),
            ("Dis-moi ce que tu veux.", "Tell me what you want."),
            ("Je ne sais pas ce qui se passe.", "I don't know what's going on."),
            ("Pouvez-vous me dire à quelle heure part le train ?", "Can you tell me what time the train leaves?",
             ["Pouvez-vous me dire à quelle heure le train part ?"]),
            ("Je voudrais savoir combien ça coûte.", "I'd like to know how much it costs."),
        ],
        [
            ("Touriste", "Excusez-moi, vous savez où se trouve la gare ?", "Excuse me, do you know where the station is?",
             ["Excusez-moi, vous savez où la gare se trouve ?"]),
            ("Passante", "C'est tout droit. Mais je ne sais pas s'il y a encore des trains.", "It's straight ahead. But I don't know if there are still any trains."),
            ("Touriste", "Vous savez à quelle heure part le dernier ?", "Do you know what time the last one leaves?",
             ["Vous savez à quelle heure le dernier part ?"]),
            ("Passante", "Non, désolée. Demandez au guichet ce qu'ils vous conseillent.", "No, sorry. Ask at the ticket office what they suggest."),
        ],
        [
            gap("Je ne sais pas ___ tu veux.", "I don't know what you want.", ["ce que", "qu'est-ce que", "quoi que"], "ce que",
                "Inside a sentence, « qu'est-ce que » becomes « ce que ». « Quoi que » means whatever."),
            gap("Je me demande ___ elle a raison.", "I wonder if she's right.", ["si", "que", "ce que"], "si",
                "A yes or no question takes « si ». It becomes « s' » only before « il » and « ils », never before « elle »."),
            gap("Tu sais ___ s'est passé ?", "Do you know what happened?", ["ce qui", "ce que", "qu'est-ce qui"], "ce qui",
                "« Ce qui » is the subject of the verb that follows. « Qu'est-ce qui » is for a direct question only."),
            reply("Tu sais si Paul vient ce soir ?", "Do you know if Paul is coming tonight?",
                  ["Je ne sais pas, je vais lui demander.", "Si, il vient, je l'ai vu hier.", "Je ne sais pas est-ce qu'il vient."],
                  "Je ne sais pas, je vais lui demander.", "I don't know, I'll ask him.",
                  "You say what you know, or that you'll find out. « Si » contradicts a negative, and the question isn't one. Inside a sentence, « "
                  "est-ce que » becomes « si »: « je ne sais pas s'il vient »."),
            build("Je me demande si elle viendra.", "I wonder if she'll come.", extra=["est-ce"],
                  why="A yes or no question inside a sentence takes « si », with no « est-ce que » and no inversion."),
            build("Dis-moi ce que tu veux.", "Tell me what you want.", extra=["qu'est-ce"],
                  why="Inside a sentence, « qu'est-ce que » becomes « ce que »."),
            translate("I don't know where she lives.", "Je ne sais pas où elle habite.",
                accept=["Je sais pas où elle habite.", "Je ne sais pas où elle vit.", "J'ignore où elle habite.",
                              "Je sais pas où elle vit.", "J'ignore où elle vit."],
                      why="No inversion and no « est-ce que » after « je ne sais pas où »."),
        ],
        more=[
            section("Polite requests for information", "Demander poliment un renseignement",
                    "An indirect question is more polite than a direct one: « Pourriez-vous me dire… ? », « Savez-vous… ? », « Je voudrais "
                    "savoir… ». It's how people ask strangers and staff for information.",
                    [
                        ("Pourriez-vous me dire où sont les toilettes ?", "Could you tell me where the toilets are?"),
                        ("Savez-vous si la pharmacie est ouverte le dimanche ?", "Do you know if the pharmacy is open on Sundays?",
                         ["Savez-vous si le dimanche la pharmacie est ouverte ?"]),
                        ("Je voudrais savoir pourquoi ma commande n'est pas arrivée.", "I'd like to know why my order hasn't arrived."),
                    ]),
            section("Reporting a question", "Rapporter une question",
                    "To report what someone asked, use « demander si » or « demander ce que »: « Elle m'a demandé si j'étais libre ». "
                    "When the reporting verb is in the past, the tenses shift, as in reported speech.",
                    [
                        ("Il m'a demandé si j'étais libre samedi.", "He asked me if I was free on Saturday."),
                        ("Elle voulait savoir ce que je faisais.", "She wanted to know what I was doing."),
                        ("On m'a demandé pourquoi j'étais en retard.", "I was asked why I was late."),
                    ]),
        ],
    ),
    lesson(
        "b1-plus-que-parfait", "What had already happened", "Ce qui s'était déjà passé : le plus-que-parfait",
        "Say what happened before another moment in the past.",
        "Employer le plus-que-parfait pour remonter encore plus loin dans le passé.",
        "The plus-que-parfait is had done: « j'avais fini », « elle était partie ». It's made like the passé composé (past, a finished action), with "
        "avoir or être in the imparfait (past, a description or a habit): « j'avais mangé », « nous étions arrivés ». Use it for something that happened "
        "before another past event: « quand je suis arrivé, le film avait commencé ». « Déjà » (already) often goes with it.",
        "déjà oublier partir commencer finir",
        [
            ("Quand je suis arrivé, le film avait déjà commencé.", "When I arrived, the film had already started."),
            ("Elle était déjà partie.", "She had already left."),
            ("J'avais oublié mes clés.", "I'd forgotten my keys."),
            ("On n'avait jamais vu la mer.", "We had never seen the sea."),
            ("Il était fatigué parce qu'il avait mal dormi.", "He was tired because he had slept badly."),
            ("Tu avais fini tes devoirs ?", "Had you finished your homework?"),
        ],
        [
            ("Romain", "Tu as vu Julie à la fête ?", "Did you see Julie at the party?"),
            ("Élise", "Non, quand je suis arrivée, elle était déjà rentrée.", "No, when I got there she'd already gone home."),
            ("Romain", "Dommage. Elle avait préparé un gâteau pour toi.", "Shame. She'd made a cake for you."),
            ("Élise", "Oh non ! Je ne savais pas qu'elle avait pensé à mon anniversaire.", "Oh no! I didn't know she had remembered my birthday."),
        ],
        [
            gap("Quand je suis arrivé, ils ___ déjà mangé.", "When I arrived, they had already eaten.", ["avaient", "ont", "étaient"], "avaient",
                "The eating came before the arriving, so it's the plus-que-parfait: avoir in the imparfait. « Manger » takes avoir, not être."),
            gap("Elle ___ partie avant la fin.", "She had left before the end.", ["était", "avait", "est"], "était",
                "« Partir » takes être, so the plus-que-parfait is « elle était partie »."),
            gap("Je n'avais ___ vu un si beau paysage.", "I had never seen such a beautiful landscape.", ["jamais", "rien", "personne"], "jamais",
                "« Ne… jamais » is never, and it goes around « avais »: « je n'avais jamais vu ». « Rien » is nothing, and "
                "« personne » is nobody.",
                accept=["encore jamais"]),
            reply("Pourquoi tu n'es pas entré ?", "Why didn't you go in?",
                  ["J'avais oublié mes clés.", "J'oublierai mes clés.", "J'oublie mes clés."], "J'avais oublié mes clés.",
                  "I'd forgotten my keys.",
                  "Forgetting the keys happened before not going in, so the plus-que-parfait fits. The other two are the futur simple (will do) and the présent (present tense)."),
            build("Elle était déjà partie.", "She had already left.", extra=["avait"],
                  why="« Partir » takes être, so had left is « était partie », with an e for « elle ». « Déjà » goes between the two."),
            build("Il était fatigué parce qu'il avait mal dormi.", "He was tired because he had slept badly.",
                  extra=["a"],
                  why="The bad night came first, so the plus-que-parfait: « il avait mal dormi ». « A dormi » is the passé composé."),
            translate("We had never seen the sea.", "Nous n'avions jamais vu la mer.", accept=["On n'avait jamais vu la mer.", "On avait jamais vu la mer.",
                              "Nous n'avions encore jamais vu la mer.", "On n'avait encore jamais vu la mer."],
                      why="« Avoir » in the imparfait plus the participle, with « ne… jamais » around « avions »."),
        ],
        more=[
            section("Background to a story", "L'arrière-plan d'un récit",
                    "In a story told in the passé composé and the imparfait, the plus-que-parfait explains what had happened before: « Il pleuvait. "
                    "Je n'avais pas pris de parapluie. » With « depuis », though, 'had been' is the imparfait: « il pleuvait depuis deux jours » (it "
                    "had been raining for two days).",
                    [
                        ("Il pleuvait, et je n'avais pas pris de parapluie.", "It was raining, and I hadn't taken an umbrella."),
                        ("La veille, on avait beaucoup marché.", "The day before, we had walked a lot."),
                        ("Ils s'étaient rencontrés à Lyon dix ans plus tôt.", "They had met in Lyon ten years earlier.",
                         ["Ils s'étaient rencontrés dix ans plus tôt à Lyon."]),
                    ]),
            section("After si and in reported speech", "Après si et dans le discours rapporté",
                    "« Si » + plus-que-parfait is a regret about the past: « si j'avais su ! » (if only I'd known!). In reported speech, "
                    "a passé composé becomes a plus-que-parfait: « J'ai fini » becomes « il a dit qu'il avait fini ».",
                    [
                        ("Ah, si j'avais su !", "Oh, if only I'd known!"),
                        ("Il m'a dit qu'il avait trouvé un appartement.", "He told me he had found a flat."),
                        ("Elle pensait qu'on était déjà partis.", "She thought we had already left."),
                    ]),
        ],
    ),
    lesson(
        "b1-indefinites", "Some, several, each, none", "Quelques, plusieurs, chaque, aucun",
        "Talk about a few, several, each one, or none at all.",
        "Parler de plusieurs personnes ou choses, de chacune ou d'aucune.",
        "« Quelques » (a few, some), « plusieurs » (several), and « certains » or "
        "« certaines » (some, but not others) go straight before a plural noun: « quelques amis », "
        "« plusieurs fois ». « Chaque » (each, every) goes before a singular noun, while « chacun » or « chacune » (each one) stands alone: « chaque "
        "élève a un livre », « chacun a un livre ». « Aucun » or « aucune » (no, not one) is nearly always singular as well. With a verb, it needs « ne » "
        "but not « pas »: « je n'ai aucun doute ». Without one, it stands alone or after « sans »: « aucun problème », « sans aucun doute ».",
        "idée doute raison élève erreur #quelque-chose-de #ne-aucun #ne-ni-ni",
        [
            ("Il reste quelques places.", "There are a few seats left."),
            ("J'ai vu ce film plusieurs fois.", "I've seen this film several times.", ["J'ai vu plusieurs fois ce film."]),
            ("Chacun paie sa part.", "Everyone pays their own share."),
            ("Je n'en ai aucune idée.", "I have no idea."),
            ("J'ai quelque chose d'important à te dire.", "I've got something important to tell you.",
             ["J'ai à te dire quelque chose d'important."]),
            ("Je n'aime ni le thé ni le café.", "I don't like tea or coffee.", ["Je n'aime ni le café ni le thé."]),
        ],
        [
            ("Sarah", "On fait un cadeau à Nadia ? Elle part vendredi.", "Shall we get Nadia a present? She's leaving on Friday."),
            ("Karim", "Bonne idée. Chacun met dix euros ?", "Good idea. Shall we put in ten euros each?"),
            ("Sarah", "D'accord. J'ai écrit à plusieurs collègues, mais certains n'ont pas répondu.",
             "OK. I've written to several colleagues, but some haven't answered."),
            ("Karim", "Elle aime le chocolat ?", "Does she like chocolate?"),
            ("Sarah", "Ni le chocolat ni les fleurs ! Il faut quelque chose d'original.",
             "Neither chocolate nor flowers! We need something original."),
            ("Karim", "Aucun problème, j'ai quelques idées.", "No problem, I've got a few ideas."),
        ],
        [
            gap("___ élève a son ordinateur.", "Each pupil has their own computer.", ["Chaque", "Chacun", "Quelques"], "Chaque",
                "Before a singular noun, it's « chaque ». « Chacun » stands alone, without a noun, and « quelques » needs a plural: « quelques élèves »."),
            gap("Il y a trois chambres, et ___ a sa salle de bains.", "There are three bedrooms, and each one has its own bathroom.",
                ["chacune", "chaque", "certaines"], "chacune",
                "No noun follows, so it's the pronoun, in the feminine for « chambre ». « Chaque » needs a noun after it, and « certaines » would "
                "need a plural verb."),
            gap("Je n'ai ___ nouvelle de lui depuis lundi.", "I haven't had any news of him since Monday.", ["aucune", "aucun", "plusieurs"],
                "aucune",
                "« Nouvelle » is feminine, so it's « aucune », with « ne » and no « pas ». « Plusieurs » means 'several' and needs a plural."),
            gap("On cherche quelqu'un ___ sérieux.", "We're looking for someone reliable.", ["de", "qui", "très"], "de",
                "An adjective after « quelqu'un » needs « de ». « Qui » would need a verb (« quelqu'un qui est sérieux »), and « très » can only "
                "come after « de »: « quelqu'un de très sérieux »."),
            gap("J'ai pris beaucoup de photos, mais ___ sont ratées.", "I took a lot of photos, but a few of them didn't come out.",
                ["quelques-unes", "quelques", "quelques-uns"], "quelques-unes",
                "No noun follows, so « quelques » becomes « quelques-unes », in the feminine for « photos »."),
            reply("Vous avez des questions ?", "Do you have any questions?", ["Non, aucune.", "Non, aucun.", "Non, pas aucune."], "Non, aucune.",
                  "No, none.",
                  "« Aucune » stands for « aucune question », which is feminine and singular. It means 'not one' by itself, so it isn't used with "
                  "« pas »."),
            build("J'ai lu quelque chose d'intéressant.", "I read something interesting.", extra=["intéressante"],
                  why="After « quelque chose », an adjective takes « de » and stays masculine, even though « une chose » is feminine."),
            build("Aucun magasin n'est ouvert le dimanche.", "No shops are open on Sundays.", extra=["pas"],
                  why="« Aucun » goes with « ne » alone, because it already means 'not one'. The noun and the verb are singular."),
            translate("She speaks neither English nor French.", "Elle ne parle ni anglais ni français.",
                      accept=["Elle ne parle ni français ni anglais.", "Elle ne parle ni l'anglais ni le français.",
                              "Elle ne parle ni le français ni l'anglais.", "Elle ne parle pas anglais ni français.",
                              "Elle ne parle pas français ni anglais.", "Elle ne parle pas l'anglais ni le français.",
                              "Elle ne parle pas le français ni l'anglais."],
                      why="« Ni » goes before each word, with « ne » in front of the verb and no « pas ». « Elle ne parle pas anglais ni français » is "
                          "right too, with a single « ni »."),
        ],
        more=[
            section("Quelques, plusieurs, certains", "Quelques, plusieurs, certains",
                    "« Quelques » is a small number, « plusieurs » is more than one or two, and « certains » picks out part of a group. In Québec, « plusieurs » "
                    "can also mean a large number. « Plusieurs » and « certains » can stand alone; « quelques » then becomes « quelques-uns » or « "
                    "quelques-unes ». After the verb, "
                    "they need « en » before it: « j'en ai plusieurs ».",
                    [
                        ("Plusieurs personnes m'ont posé la question.", "Several people have asked me that."),
                        ("Certains pensent que c'est trop cher.", "Some people think it's too expensive."),
                        ("Quelques-unes de ces photos sont magnifiques.", "A few of these photos are beautiful."),
                    ]),
            section("Chaque, chacun, tous les", "Chaque, chacun, tous les",
                    "« Chaque » is always singular, so 'every two days' is « tous les deux jours ». « Chacun de » is 'each of', and « chacun » after a price or "
                    "a number is 'each'.",
                    [
                        ("Chaque année, on va à la mer.", "Every year we go to the seaside."),
                        ("Je prends ce médicament tous les deux jours.", "I take this medicine every other day."),
                        ("Chacun de nous a une clé.", "Each of us has a key."),
                        ("Ces livres coûtent cinq euros chacun.", "These books cost five euros each.",
                         "In speech you'll also hear « cinq euros chaque », but write « chacun »."),
                    ]),
            section("Something good, nobody else", "Quelque chose de bon, personne d'autre",
                    "After « quelque chose », « quelqu'un », « rien », and « personne », an adjective takes « de » and stays in the masculine singular. "
                    "« Autre » (else) works the same way: « quelqu'un d'autre ».",
                    [
                        ("Sa mère est quelqu'un de très gentil.", "His mother is a very kind person.", "Gentil stays masculine, even for a woman."),
                        ("Il n'y a rien d'intéressant à la télé.", "There's nothing interesting on TV.",
                         ["Il n'y a rien à la télé d'intéressant."]),
                        ("Personne d'autre n'est venu.", "Nobody else came."),
                    ]),
            section("Ni… ni", "Ni… ni",
                    "« Ni… ni » (neither… nor) goes with « ne » and takes the place of « pas ». « Un », « une », « du », « de la », and « des » usually disappear: « je n'ai "
                    "ni frère ni sœur ». After « être », they stay: « ce n'est ni un hôtel ni un restaurant ». « Le », « la », and « les » always stay. "
                    "After two subjects with « ni », the verb is usually plural.",
                    [
                        ("Je n'ai ni voiture ni vélo.", "I have neither a car nor a bike.", ["Je n'ai ni vélo ni voiture."]),
                        ("Ce n'est ni bon ni mauvais.", "It's neither good nor bad.", ["Ce n'est ni mauvais ni bon."]),
                        ("Ni Paul ni Léa ne sont venus.", "Neither Paul nor Léa came.", ["Ni Léa ni Paul ne sont venus."]),
                    ]),
        ],
    ),
    lesson(
        "b1-lequel-celui", "Which one? This one", "Lequel ? Celui-ci",
        "Ask which one, and answer without repeating the noun.",
        "Demander lequel et répondre sans répéter le nom.",
        "« Lequel » (which one) takes the place of « quel » + noun and agrees with that noun: « lequel », « laquelle », « lesquels », « lesquelles ». "
        "« Celui » (the one) agrees as well: « celui », « celle », « ceux », « celles ». It can't stand alone. Add « -ci » or « -là » (this one, that one), "
        "« de » (« celui de Paul », Paul's), or « qui », « que », or « où » (« celui que je veux », the one I want).",
        "choisir préférer modèle taille couleur différence",
        [
            ("Lequel tu préfères ?", "Which one do you prefer?", "« Lequel est-ce que tu préfères ? » is more careful."),
            ("Celui-là est trop cher.", "That one's too expensive."),
            ("Lequel des deux est le moins cher ?", "Which of the two is cheaper?"),
            ("C'est celui de mon frère.", "It's my brother's."),
            ("Prends celle qui te plaît.", "Take the one you like."),
            ("Ceux qui veulent peuvent rester.", "Anyone who wants to can stay."),
        ],
        [
            ("Vendeuse", "Bonjour ! Vous cherchez un vélo ?", "Hello! Are you looking for a bike?"),
            ("Client", "Oui. Quelle est la différence entre ces deux-là ?", "Yes. What's the difference between these two?"),
            ("Vendeuse", "Celui-ci est plus léger, et celui-là est plus solide.", "This one's lighter, and that one's sturdier."),
            ("Client", "Lequel est le plus confortable ?", "Which one is more comfortable?"),
            ("Vendeuse", "Le bleu, sans hésiter.", "The blue one, without a doubt."),
            ("Client", "Alors, je prends celui-là.", "Then I'll take that one."),
        ],
        [
            gap("Il y a deux sorties. ___ est la plus proche ?", "There are two exits. Which one is nearer?",
                ["Laquelle", "Lequel", "Lesquelles"], "Laquelle",
                "« Sortie » is feminine, and you're asking about one of them: « laquelle ». « Lequel » is masculine, and « lesquelles » is plural.",
                accept=["Quelle"]),
            gap("___ robe tu vas mettre ?", "Which dress are you going to wear?", ["Quelle", "Laquelle", "Quel"], "Quelle",
                "With a noun right after it, 'which' is « quel », here in the feminine for « robe ». « Laquelle » replaces the noun: « laquelle tu vas "
                "mettre ? »."),
            gap("Mes chaussures sont vieilles, mais ___ de Zoé sont neuves.", "My shoes are old, but Zoé's are new.", ["celles", "ceux", "celles-là"], "celles",
                "« Chaussures » is feminine plural, so it's « celles de Zoé ». « Ceux » is masculine, and « -là » isn't added before « de »."),
            gap("Je voudrais ce gâteau, ___ est au fond.", "I'd like that cake, the one at the back.", ["celui qui", "celui que", "celui"], "celui qui",
                "A verb (est) comes next, so « celui qui ». « Que » would need a subject after it, and « celui » can't stand alone."),
            gap("Je n'aime pas le pull noir, je préfère ___.", "I don't like the black sweater. I prefer the blue one.", ["le bleu", "celui bleu", "ce bleu"],
                "le bleu",
                "With a colour or a size, 'the … one' is just the article and the adjective: « le bleu », « la petite ». « Celui » never comes "
                "straight before an adjective like these, and « ce bleu » would be 'this blue', the colour itself."),
            reply("C'est lequel, ton sac ?", "Which one is your bag?",
                  ["C'est celui qui est sur la chaise.", "C'est celle qui est sur la chaise.", "C'est ce qui est sur la chaise."],
                  "C'est celui qui est sur la chaise.", "It's the one on the chair.",
                  "« Sac » is masculine, so « celui ». « Celle » is feminine, and « ce qui » means 'what', for something you haven't named."),
            build("Laquelle de ces photos est la plus récente ?", "Which of these photos is the most recent?", extra=["quelle"],
                  why="Before « de », you need the pronoun « laquelle ». « Quelle » goes straight before a noun: « quelle photo »."),
            build("Ceux qui ont fini peuvent partir.", "Those who have finished can leave.", extra=["que"],
                  why="« Ceux qui » + a verb is 'those who'. « Ceux que » would need a subject: « ceux que je connais »."),
            translate("Which one do you prefer?", "Lequel tu préfères ?",
                      accept=["Laquelle tu préfères ?", "Tu préfères lequel ?", "Tu préfères laquelle ?", "Lequel est-ce que tu préfères ?",
                              "Laquelle est-ce que tu préfères ?", "Lequel préfères-tu ?", "Laquelle préfères-tu ?", "Vous préférez lequel ?",
                              "Vous préférez laquelle ?", "Lequel vous préférez ?", "Laquelle vous préférez ?",
                              "Lequel est-ce que vous préférez ?", "Laquelle est-ce que vous préférez ?", "Lequel préférez-vous ?",
                              "Laquelle préférez-vous ?"],
                      why="'Which one' is « lequel », or « laquelle » for something feminine. « Quel » would need the noun after it."),
        ],
        more=[
            section("Quel or lequel?", "Quel ou lequel ?",
                    "« Quel » comes before a noun, or before « être » when the noun "
                    "comes next: « quel bus ? », « quelle est la différence ? ». « Lequel » replaces a "
                    "noun you've already named, also before « être »: « lequel est le moins cher ? ». It can be followed by « de » and the group you choose from.",
                    [
                        ("Quel bus va à la gare ?", "Which bus goes to the station?"),
                        ("Lequel de ces bus va à la gare ?", "Which of these buses goes to the station?"),
                        ("J'ai deux parapluies, tu veux lequel ?", "I've got two umbrellas. Which one do you want?"),
                    ]),
            section("This one, that one", "Celui-ci, celui-là",
                    "In writing, « -ci » is the nearer of two things and « -là » the one further away. In speech, « -là » is common for both, so people "
                    "point or say more. « Ça » "
                    "points at something you don't name, while « celui-là » stands for a noun: 'that jumper' becomes « celui-là ». With a colour or a size, French "
                    "needs only the article: « le bleu » (the blue one), « la petite » (the small one).",
                    [
                        ("Celle-ci est à moi, celle-là est à toi.", "This one's mine, and that one's yours."),
                        ("Pas celui-ci, l'autre !", "Not this one, the other one!"),
                        ("Je vais prendre ceux-là, s'il vous plaît.", "I'll take those, please."),
                    ]),
            section("Paul's: celui de", "Celui de",
                    "French has no 's. When the thing is already named, say « celui de » + its owner, its place, or its time.",
                    [
                        ("Mon téléphone ne marche plus, je prends celui de Léa.", "My phone's stopped working, so I'm using Léa's."),
                        ("Les pommes du marché sont meilleures que celles du supermarché.", "The apples from the market are better than the ones from the supermarket."),
                        ("On prend le train de midi ou celui de treize heures ?", "Shall we take the twelve o'clock train or the one o'clock?"),
                    ]),
            section("The one who, the one I want", "Celui qui, celui que",
                    "Use « celui qui » before a verb, « celui que » before a subject, "
                    "and « celui où » for a place or a time. « Que » becomes « qu' » before a vowel or a silent h "
                    "(« celui qu'il veut »), but « qui » never changes. English can say 'the one I want', but "
                    "French never leaves out « que ». With no noun before them, « celui qui » and « ceux qui » mean the person or the people who.",
                    [
                        ("Ce n'est pas celui que j'ai commandé.", "That's not the one I ordered."),
                        ("Quel café ? Celui où on s'est rencontrés ?", "Which café? The one where we met?"),
                        ("Ceux qui arrivent tôt ont les meilleures places.", "Those who arrive early get the best seats."),
                    ]),
        ],
    ),
]

B2 = [
    lesson(
        "b2-dont-lequel", "Use dont and lequel", "Les relatifs dont et lequel",
        "Link ideas with dont, lequel, and its forms.",
        "Relier des idées avec dont, lequel et ses formes.",
        "English can leave a preposition at the end: 'the book I'm talking about'. French can't. « De » and what follows become "
        "« dont »: « le livre dont je parle » (parler de). « Dont » is also 'whose': « l'homme dont la fille est actrice ». After "
        "other prepositions, use « lequel, laquelle, lesquels, lesquelles », which agree with the noun: « la table sur laquelle ». "
        "With « à » and « de » they merge, except « laquelle »: « auquel », « duquel », but « à laquelle ». For people, « qui » is "
        "more usual after a preposition: « l'ami avec qui je voyage ».",
        "besoin #lx-souvenir-verb raison projet entreprise problème tenir",
        [
            ("C'est le livre dont tout le monde parle.", "It's the book everyone is talking about."),
            ("Voilà l'outil dont tu as besoin.", "Here's the tool you need.", "« Avoir besoin de », so « dont »."),
            ("J'ai un ami dont la sœur est pilote.", "I have a friend whose sister is a pilot."),
            ("La raison pour laquelle je suis venu est simple.", "The reason I came is simple."),
            ("C'est un projet auquel je tiens beaucoup.", "It's a project I really care about.", "« Tenir à », so « auquel »."),
            ("Les collègues avec qui je travaille sont sympas.", "The colleagues I work with are nice."),
        ],
        [
            ("La directrice", "Quel est le problème dont vous vouliez me parler ?", "What's the problem you wanted to talk to me about?"),
            ("Karim", "C'est le logiciel avec lequel on gère les commandes. Il plante tout le temps.",
             "It's the software we manage orders with. It keeps crashing."),
            ("La directrice", "Appelez l'entreprise chez laquelle on l'a acheté.", "Call the company we bought it from."),
            ("Karim", "Justement, le technicien dont on m'a donné le numéro ne répond pas.",
             "That's the thing: the technician whose number I was given isn't answering."),
            ("La directrice", "Bon, j'appelle leur service client.", "Right, I'll call their customer service."),
        ],
        [
            gap("C'est le film ___ je t'ai parlé.", "It's the film I told you about.", ["dont", "que", "auquel"], "dont",
                "You say « parler de », so « dont ». « Que » is for a direct object, and « auquel » is for verbs with « à »."),
            gap("La chaise sur ___ tu es assis est cassée.", "The chair you're sitting on is broken.", ["laquelle", "lequel", "dont"], "laquelle",
                "After « sur », use « lequel », and « chaise » is feminine: « laquelle ». « Dont » can't follow a preposition."),
            gap("C'est un problème ___ je pense souvent.", "It's a problem I often think about.", ["auquel", "dont", "lequel"], "auquel",
                "You say « penser à », and « à » and « lequel » merge into « auquel ». « Dont » is for verbs with « de »."),
            gap("Mon voisin, ___ la fille est médecin, m'a aidé.", "My neighbour, whose daughter is a doctor, helped me.",
                ["dont", "qui", "que"], "dont", "'Whose' is « dont », and the noun after it keeps its article: « dont la fille ». « Qui » and « que » can't show whose "
                                                "daughter she is."),
            reply("Tu as tout ce qu'il te faut ?", "Have you got everything you need?",
                  ["Oui, j'ai tout ce dont j'ai besoin.", "Oui, j'ai tout ce que j'ai besoin.", "Oui, j'ai tout ce qui j'ai besoin."],
                  "Oui, j'ai tout ce dont j'ai besoin.", "Yes, I've got everything I need.",
                  "You say « avoir besoin de », so « ce dont ». « Ce que j'ai besoin » is a common mistake, even among French speakers."),
            build("Voici l'entreprise pour laquelle je travaille.", "This is the company I work for.", extra=["dont"],
                  why="You say « travailler pour », and « entreprise » is feminine: « pour laquelle ». « Dont » would only stand for « de »."),
            build("C'est la personne dont je me souviens.", "That's the person I remember.", extra=["que"],
                  why="You say « se souvenir de », so « dont »."),
            translate("The reason I'm calling is simple.", "La raison pour laquelle j'appelle est simple.",
                      accept=["La raison pour laquelle je vous appelle est simple.", "La raison pour laquelle je t'appelle est simple.",
                              "La raison de mon appel est simple.", "La raison pour laquelle je téléphone est simple."],
                      why="'The reason (that)' is « la raison pour laquelle ». « Raison » is feminine, and « pour » can't be left out."),
        ],
        more=[
            section("Dont in detail", "Dont en détail",
                    "Use « dont » with verbs and phrases built with « de »: « parler de », « avoir besoin de », « se souvenir de », « être fier "
                    "de », « avoir peur de ». When it means 'whose', the noun after it keeps its article: « dont le frère », never « dont son "
                    "frère ».",
                    [
                        ("C'est un moment dont je me souviendrai.", "It's a moment I'll remember."),
                        ("Le chien dont j'ai peur habite en face.", "The dog I'm scared of lives opposite."),
                        ("Une ville dont les rues sont étroites.", "A town whose streets are narrow."),
                    ]),
            section("Duquel or dont?", "Duquel ou dont ?",
                    "When « de » is part of a longer preposition, such as « près de », « à côté de », or « au milieu de », « dont » doesn't "
                    "work: use « duquel, de laquelle, desquels, desquelles ».",
                    [
                        ("Le parc près duquel j'habite est immense.", "The park I live near is huge."),
                        ("La maison à côté de laquelle on s'est garés.", "The house we parked next to."),
                        ("Les arbres au pied desquels on a pique-niqué.", "The trees we had our picnic under."),
                    ]),
        ],
    ),
    lesson(
        "c1-possessive-pronouns", "Say mine and yours in a debate", "Les pronoms possessifs",
        "Compare views and things with le mien, le vôtre, and celui de.",
        "Comparer des points de vue et des choses avec le mien, le vôtre et celui de.",
        "A possessive pronoun replaces a noun you've already named: « mon avis et le tien » (my opinion and yours). It agrees with "
        "the thing, not the owner, and keeps its article: « le mien, la mienne, les miens, les miennes ». « Le nôtre » and « le "
        "vôtre » have a circumflex, unlike « notre » and « votre », and their o is closed, as in « eau ». When the owner is a noun, "
        "French has no 's: use « celui de » or « celle de », as in « mon avis et celui de Marie ».",
        "avis point:nom argument position idée opinion faute",
        [
            ("Votre point de vue est intéressant, mais le mien est différent.", "Your point of view is interesting, but mine is different."),
            ("Nos arguments sont plus solides que les leurs.", "Our arguments are stronger than theirs."),
            ("Mon idée rejoint la vôtre sur un point.", "My idea agrees with yours on one point.",
             ["Mon idée rejoint sur un point la vôtre."]),
            ("Je préfère ma méthode à celle de mon collègue.", "I prefer my method to my colleague's."),
            ("À chacun le sien.", "Everyone gets their own."),
            ("Je ne parle pas de votre projet, je parle du nôtre.", "I'm not talking about your project, I'm talking about ours."),
        ],
        [
            ("Mme Roux", "Votre proposition coûte deux fois plus cher que la nôtre.", "Your proposal costs twice as much as ours."),
            ("M. Blanc", "Certes, mais la nôtre règle le problème pour vingt ans ; la vôtre, pour cinq.",
             "True, but ours solves the problem for twenty years; yours, for five."),
            ("Mme Roux", "Vos chiffres ne correspondent pas aux miens.", "Your figures don't match mine."),
            ("M. Blanc", "Les miens viennent du rapport de l'agence. D'où viennent les vôtres ?", "Mine come from the agency's report. Where do yours come from?"),
            ("Mme Roux", "De celui du ministère, qui est plus récent.", "From the ministry's, which is more recent."),
        ],
        [
            gap("Ton vélo est plus rapide que ___, mais il est plus lourd.", "Your bike is faster than mine, but it's heavier.",
                ["le mien", "la mienne", "mon"], "le mien", "« Vélo » is masculine, whoever owns it: « le mien ». « La mienne » is feminine, and « mon » always needs a noun."),
            gap("Nos résultats et ___ ne sont pas comparables.", "Our results and theirs aren't comparable.",
                ["les leurs", "leurs", "les leur"], "les leurs", "Several results belong to them: « les leurs », with the article and an s. « Leurs » alone needs a noun."),
            gap("Ma solution ressemble beaucoup à ___ de Paul.", "My solution is very like Paul's.", ["celle", "la sienne", "celui"], "celle",
                "The owner is a noun, Paul, so « celle de »: « solution » is feminine. « La sienne » can't be followed by « de Paul »."),
            gap("Je m'occupe de mes affaires, occupe-toi ___ tiennes.", "I'll mind my business, you mind yours.", ["des", "de", "les"], "des",
                "You say « s'occuper de », and « de » and « les tiennes » merge into « des tiennes »."),
            reply("Mes parents viennent dîner dimanche. Et les tiens ?", "My parents are coming to dinner on Sunday. What about yours?",
                  ["Les miens sont en vacances.", "Mes sont en vacances.", "Les mien sont en vacances."], "Les miens sont en vacances.",
                  "Mine are on holiday.", "« Parents » is masculine plural: « les miens », with an s on both words. « Mes » needs a noun."),
            build("Votre avis compte autant que le mien.", "Your opinion counts as much as mine.", extra=["mon"],
                  why="'Mine', with no noun after it, is « le mien ». « Mon » needs a noun."),
            build("Ce n'est pas ma faute, c'est la tienne.", "It's not my fault, it's yours.", extra=["ta"],
                  why="« Faute » is feminine, so 'yours' is « la tienne ». « Ta » needs a noun."),
            translate("Our project is cheaper than theirs.", "Notre projet coûte moins cher que le leur.",
                      accept=["Notre projet est moins cher que le leur.", "Notre projet est moins coûteux que le leur.",
                              "Notre projet est meilleur marché que le leur.", "Notre projet revient moins cher que le leur."],
                      why="« Projet » is masculine singular, so 'theirs' is « le leur ». « Leur » takes no e."),
        ],
        more=[
            section("Forms and contractions", "Formes et contractions",
                    "« Le mien », « le tien », and « le sien » have four forms. « Le nôtre », « le vôtre », and « le leur » have three, with one "
                    "plural for both genders. « À » and « de » merge with « le » and « les » as usual: « au mien », « aux tiens », « du sien », "
                    "« des leurs », but « à la mienne ».",
                    [
                        ("Je pense à mes enfants et vous aux vôtres.", "I'm thinking of my children, and you of yours."),
                        ("Ta voiture est en panne ? Prends la mienne.", "Has your car broken down? Take mine."),
                        ("Il a parlé de ses projets, pas des leurs.", "He talked about his plans, not theirs."),
                        ("Chacun doit y mettre du sien.", "Everyone has to do their bit.", "A set phrase: y mettre du sien, to make an effort."),
                    ]),
            section("Celui de, celle de", "Celui de, celle de",
                    "When the owner is a noun, use « celui », « celle », « ceux », or « celles » with « de ». Before « qui » or « que », the "
                    "same words mean 'the one who', 'the one that', or 'those who'.",
                    [
                        ("Mon analyse diffère de celle des experts.", "My analysis differs from the experts'."),
                        ("Ce rapport est meilleur que celui de l'an dernier.", "This report is better than last year's."),
                        ("Ceux qui critiquent proposent rarement mieux.", "Those who criticise rarely come up with anything better."),
                    ]),
        ],
    ),
    lesson(
        "b2-passive", "Use the passive", "La voix passive",
        "Use the passive, and the everyday ways French avoids it.",
        "Employer le passif, et les tournures qui le remplacent à l'oral.",
        "The passive is « être » in the tense you need and a past participle that agrees with the subject: « la maison a été "
        "construite en 1900 ». The doer comes after « par », or « de » with verbs of feeling and in descriptions: « il est aimé "
        "de tous », « entouré d'arbres ». French uses the passive less than English. In conversation, « on » is usually better "
        "(« on m'a volé mon vélo »), and « se » can say how something is done (« ça se mange froid »). Only a direct object can "
        "become the subject, so 'I was told' is « on m'a dit ».",
        "construire voler annuler publier respecter peindre signer",
        [
            ("Le musée a été construit au dix-neuvième siècle.", "The museum was built in the nineteenth century."),
            ("Ces tableaux ont été peints par Monet.", "These pictures were painted by Monet."),
            ("La réunion est annulée.", "The meeting is cancelled."),
            ("On m'a volé mon portefeuille.", "My wallet was stolen.",
             "The person you tell something to or steal something from can't be the subject of a French passive. Use « on »: « on m'a "
             "dit » (I was told)."),
            ("Ce vin se boit frais.", "This wine is drunk chilled."),
            ("Elle est respectée de tous ses collègues.", "She is respected by all her colleagues."),
        ],
        [
            ("Lina", "Tu as vu ? Le pont va être fermé pendant six mois.", "Have you seen? The bridge is going to be closed for six months."),
            ("Hugo", "Oui, la décision a été prise par la mairie hier.", "Yes, the decision was taken by the council yesterday.",
             ["Oui, la décision a été prise hier par la mairie."]),
            ("Lina", "Et on fait comment pour aller travailler ?", "And how are we supposed to get to work?",
             ["Et comment on fait pour aller travailler ?"]),
            ("Hugo", "Des bus seront mis en place, apparemment.", "Buses will be laid on, apparently."),
            ("Lina", "On nous a déjà promis ça l'année dernière…", "We were promised that last year…",
             ["On nous a promis ça déjà l'année dernière…"]),
        ],
        [
            gap("La lettre a été ___ par la directrice.", "The letter was signed by the director.", ["signée", "signé", "signer"], "signée",
                "The participle agrees with the subject, « la lettre »: « signée ». After « a été » an infinitive isn't possible."),
            gap("Il est aimé ___ tout le monde.", "He is loved by everyone.", ["de", "à", "pour"], "de",
                "With verbs of feeling such as « aimer », « respecter », and « détester », the doer usually takes « de ». « Par » is heard too.",
                accept=["par"]),
            gap("___ m'a dit que le magasin était fermé.", "I was told the shop was closed.", ["On", "Il", "Elle"], "On",
                "You say « dire à quelqu'un », so the person told can't be the subject of a passive: use « on ». « Il » or « elle » would be "
                "one particular person."),
            gap("Les travaux ___ terminés l'année prochaine.", "The work will be finished next year.", ["seront", "auront", "sont été"], "seront",
                "The passive of the futur simple (will do) is « être » in that tense and the participle: « seront terminés ». « Auront terminé » is active, "
                "'will have finished', and « sont été » doesn't exist.",
                accept=["vont être"]),
            reply("Qu'est-ce qui est arrivé à ta voiture ?", "What happened to your car?",
                  ["On me l'a volée.", "Elle m'a été volée par on.", "Je suis volé ma voiture."], "On me l'a volée.",
                  "It was stolen.", "In conversation, « on » and an active verb is more usual than the passive. « On » can't follow « par », and "
                                    "« je suis volé » can't take an object."),
            build("Le pont a été construit en 1890.", "The bridge was built in 1890.", extra=["par"],
                  why="« A été construit » is the passive in the passé composé (past, a finished action). « Par » would bring in who built it."),
            build("Ce plat se mange chaud.", "This dish is eaten hot.", extra=["est"],
                  why="« Se manger » says how a dish is usually eaten, with no « être »."),
            translate("French is spoken here.", "On parle français ici.",
                      accept=["Ici, on parle français.", "Le français est parlé ici.", "Le français se parle ici.",
                              "On parle le français ici.", "Ici, on parle le français."],
                      why="With no doer named, « on » is the most natural choice."),
        ],
        more=[
            section("Every tense", "Le passif à tous les temps",
                    "Only « être » changes tense. The participle stays the same from one tense to the next and agrees with the subject.",
                    [
                        ("Les résultats seront publiés lundi.", "The results will be published on Monday."),
                        ("Le suspect était recherché depuis des mois.", "The suspect had been wanted for months."),
                        ("Il faut que le dossier soit envoyé avant midi.", "The file has to be sent before noon."),
                    ]),
            section("Avoiding the passive", "Éviter le passif",
                    "There are three common ways round it: « on » and an active verb, a verb with « se » for how things are done, or « se "
                    "faire » and an infinitive for what happens to someone.",
                    [
                        ("On parle français au Québec.", "French is spoken in Québec."),
                        ("Ça ne se fait pas.", "That isn't done."),
                        ("Il s'est fait arrêter par la police.", "He got arrested by the police."),
                    ]),
        ],
    ),
    lesson(
        "b2-futur-anterieur", "Say what will have happened", "Le futur antérieur",
        "Say what will be done by a point in the future, and guess about the past.",
        "Dire ce qui sera fait à un moment donné et faire des suppositions sur le passé.",
        "The futur antérieur (will have done) is « avoir » or « être » in the futur simple (will do) and a past participle: « j'aurai fini », « elle sera partie ». "
        "It says that something will be complete before another action or before a set time: « j'aurai fini avant midi ». After "
        "« quand », « dès que », « lorsque », and « une fois que », French uses it where English has the present perfect: 'when "
        "you've arrived' is « quand tu seras arrivé ». It can also guess why something has happened: « il aura raté son train » (he "
        "must have missed his train).",
        "finir partir arriver terminer oublier déménager emballer",
        [
            ("J'aurai fini ce rapport avant vendredi.", "I'll have finished this report before Friday."),
            ("Appelle-moi quand tu seras arrivée.", "Call me when you've arrived."),
            ("Dès qu'il aura mangé, il ira se coucher.", "As soon as he's eaten, he'll go to bed."),
            ("Dans dix ans, on aura remboursé la maison.", "In ten years we'll have paid off the house."),
            ("Elle n'est pas là ? Elle aura oublié.", "She's not here? She must have forgotten.",
             "A guess about the past, slightly formal; in everyday speech, « elle a dû oublier »."),
            ("Une fois que vous aurez rempli le formulaire, envoyez-le-nous.", "Once you've filled in the form, send it to us."),
        ],
        [
            ("Anne", "Tu crois qu'on aura tout emballé avant samedi ?", "Do you think we'll have packed everything before Saturday?"),
            ("Bruno", "Si on s'y met ce soir, oui. Quand on aura fermé les cartons, j'appellerai les déménageurs.",
             "If we get going tonight, yes. When we've sealed the boxes, I'll call the removal firm."),
            ("Anne", "Et les clés ? Le propriétaire les veut pour lundi.", "And the keys? The landlord wants them by Monday."),
            ("Bruno", "Ne t'inquiète pas, on sera partis bien avant.", "Don't worry, we'll have left well before then."),
            ("Anne", "Dans une semaine, on aura oublié tout ce stress !", "In a week, we'll have forgotten all this stress!"),
        ],
        [
            gap("Nous partirons quand vous ___ fini.", "We'll leave when you've finished.", ["aurez", "avez", "aviez"], "aurez",
                "Both actions are in the future and yours comes first, so the futur antérieur: « vous aurez fini ». « Avez fini » copies the "
                "English tense, and « aviez fini » is 'had finished'."),
            gap("À 20 heures, elle ___ partie.", "By 8 p.m., she'll have left.", ["sera", "aura", "est"], "sera",
                "« Partir » takes « être », so the futur antérieur is « elle sera partie ». « Elle est partie » says 'she left' "
                "or 'she has left'."),
            gap("Une fois que tu ___ la vaisselle, tu pourras sortir.", "Once you've done the dishes, you can go out.",
                ["auras fait", "as fait", "feras"], "auras fait", "The dishes are done first, and both are in the future: « tu auras fait ». « As fait » copies the English, and « feras » "
                                                                  "doesn't show that it is finished.",
                accept=["auras fini", "auras terminé", "auras lavé"]),
            gap("Il ne répond pas ? Il ___ son téléphone chez lui.", "He's not answering? He must have left his phone at home.",
                ["aura laissé", "laissera", "avait laissé"], "aura laissé", "A guess about what has happened: « il aura laissé », or in "
                                                                            "everyday speech « il a dû laisser ». « Laissera » is 'will "
                                                                            "leave', and « avait laissé » is 'had left'.",
                accept=["aura oublié", "a dû laisser", "a dû oublier"]),
            reply("Tu viens dîner ce soir ?", "Are you coming to dinner tonight?",
                  ["Oui, dès que j'aurai fini mon travail.", "Oui, dès que j'aurais fini mon travail.", "Oui, dès que j'avais fini mon travail."],
                  "Oui, dès que j'aurai fini mon travail.", "Yes, as soon as I've finished work.",
                  "« Dès que » and a future action that comes first: « j'aurai fini ». « J'aurais », with an s, is the conditionnel (would do), and "
                  "« j'avais fini » is about the past."),
            build("Elle sera rentrée avant minuit.", "She'll be back before midnight.", extra=["aura"],
                  why="« Rentrer » takes « être » here: « elle sera rentrée »."),
            build("Nous aurons fini dans une heure.", "We'll have finished in an hour.", extra=["serons"],
                  why="« Finir » takes « avoir »: « nous aurons fini »."),
            translate("Call me when you've arrived.", "Appelle-moi quand tu seras arrivé.",
                      accept=["Appelle-moi quand tu seras arrivée.", "Appelez-moi quand vous serez arrivé.",
                              "Appelez-moi quand vous serez arrivée.", "Appelez-moi quand vous serez arrivés.",
                              "Appelez-moi quand vous serez arrivées.", "Appelle-moi dès que tu seras arrivé.",
                              "Appelle-moi dès que tu seras arrivée.", "Appelez-moi dès que vous serez arrivé.",
                              "Appelez-moi dès que vous serez arrivée.", "Appelez-moi dès que vous serez arrivés.",
                              "Appelez-moi dès que vous serez arrivées.", "Quand tu seras arrivé, appelle-moi.",
                              "Quand tu seras arrivée, appelle-moi.", "Appelle-moi lorsque tu seras arrivé.",
                              "Appelle-moi lorsque tu seras arrivée.", "Appelle-moi une fois que tu seras arrivé.",
                              "Appelle-moi une fois que tu seras arrivée.", "Téléphone-moi quand tu seras arrivé.",
                              "Téléphone-moi quand tu seras arrivée.", "Quand vous serez arrivé, appelez-moi.",
                              "Quand vous serez arrivée, appelez-moi.", "Quand vous serez arrivés, appelez-moi.",
                              "Quand vous serez arrivées, appelez-moi.",
                              "Appelle-moi une fois arrivé.", "Appelle-moi une fois arrivée.", "Une fois arrivé, appelle-moi.",
                              "Une fois arrivée, appelle-moi.", "Appelez-moi une fois arrivé.", "Une fois arrivé, appelez-moi.",
                              "Appelez-moi lorsque vous serez arrivé.", "Appelez-moi une fois que vous serez arrivé.",
                              "Téléphonez-moi quand vous serez arrivé.", "Appelez-moi une fois arrivée.", "Une fois arrivée, appelez-moi.",
                              "Appelez-moi lorsque vous serez arrivée.", "Appelez-moi une fois que vous serez arrivée.",
                              "Téléphonez-moi quand vous serez arrivée.", "Appelez-moi une fois arrivés.", "Une fois arrivés, appelez-moi.",
                              "Appelez-moi lorsque vous serez arrivés.", "Appelez-moi une fois que vous serez arrivés.",
                              "Téléphonez-moi quand vous serez arrivés.", "Appelez-moi une fois arrivées.", "Une fois arrivées, appelez-moi.",
                              "Appelez-moi lorsque vous serez arrivées.", "Appelez-moi une fois que vous serez arrivées.",
                              "Téléphonez-moi quand vous serez arrivées.", "Dès que tu seras arrivé, appelle-moi.",
                              "Une fois que tu seras arrivé, appelle-moi.", "Dès que tu seras arrivée, appelle-moi.",
                              "Une fois que tu seras arrivée, appelle-moi."],
                      why="The arrival is still to come, so after « quand » French uses the futur antérieur: « tu seras arrivé »."),
        ],
        more=[
            section("After quand and dès que", "Après quand et dès que",
                    "When both actions are in the future and one comes first, the first is in the futur antérieur and the second in the futur "
                    "simple. English uses the present or present perfect here; French doesn't.",
                    [
                        ("Quand j'aurai trouvé un travail, je déménagerai.", "When I've found a job, I'll move."),
                        ("Lorsque vous aurez terminé, posez vos stylos.", "When you've finished, put your pens down."),
                        ("Je te le rendrai dès que je l'aurai lu.", "I'll give it back to you as soon as I've read it."),
                    ]),
            section("Guessing and looking back", "Supposer et faire le bilan",
                    "The futur antérieur can explain something with a likely cause, or look back on a period as if from its end.",
                    [
                        ("Il est en retard. Il aura manqué son bus.", "He's late. He must have missed his bus."),
                        ("On se sera mal compris.", "We must have misunderstood each other."),
                        ("Il aura passé sa vie à attendre.", "He will have spent his life waiting.", "Often used in writing to sum up a life or a career."),
                    ]),
        ],
    ),
    lesson(
        "b2-faire-faire", "Have something done", "Faire faire quelque chose",
        "Say you have something done, or make someone do something.",
        "Dire qu'on fait faire quelque chose, ou qu'on fait agir quelqu'un.",
        "« Faire » and an infinitive is to have something done or to make someone do it: « je fais réparer ma voiture » (I'm "
        "having my car repaired), « il me fait rire » (he makes me laugh). The two verbs stay side by side, so the car comes "
        "after them, unlike in English. A pronoun goes before « faire » (« je la fais réparer »), except in a positive command "
        "(« fais-la réparer »). « Se faire » is for things done to you or for you: « je me suis fait couper les cheveux ». « Je "
        "me suis coupé les cheveux » means you did it yourself.",
        "réparer couper rire laisser laver signer attendre",
        [
            ("Je fais réparer mon vélo.", "I'm having my bike repaired."),
            ("Tu me fais rire !", "You make me laugh!"),
            ("Elle s'est fait couper les cheveux.", "She had her hair cut.", "« Fait » doesn't agree when an infinitive follows."),
            ("Ne me fais pas attendre.", "Don't keep me waiting."),
            ("Ils font construire une maison.", "They're having a house built."),
            ("Laisse-moi finir, s'il te plaît.", "Let me finish, please."),
        ],
        [
            ("Le garagiste", "Bonjour, qu'est-ce qui ne va pas ?", "Hello, what's the problem?"),
            ("La cliente", "Les freins font un bruit bizarre. Je voudrais les faire vérifier.", "The brakes are making a strange noise. I'd like to have them checked."),
            ("Le garagiste", "D'accord. Vous voulez qu'on fasse aussi la vidange ?", "OK. Do you want us to do an oil change as well?",
             ["D'accord. Vous voulez qu'on fasse la vidange aussi ?", "D'accord. Vous voulez aussi qu'on fasse la vidange ?"]),
            ("La cliente", "Oui, je ne l'ai pas fait faire depuis un an.", "Yes, I haven't had one done for a year."),
            ("Le garagiste", "Très bien. Je vous fais signer le devis et on s'en occupe.", "Fine. I'll get you to sign the quote and we'll see to it."),
        ],
        [
            gap("Je ___ installer une nouvelle cuisine.", "I'm having a new kitchen put in.", ["fais", "suis", "laisse"], "fais",
                "To have something done is « faire » and an infinitive. « Laisser » is to let, and « je suis installer » isn't possible.",
                accept=["me fais", "vais faire"]),
            gap("Ma voiture ? Je ___ fais laver demain.", "My car? I'm having it washed tomorrow.", ["la", "lui", "me"], "la",
                "« Voiture » is feminine and a direct object: « la », before « faire ». « Lui » is an indirect object, and « je "
                "me fais laver » would be 'I'm having myself washed'."),
            gap("Elle s'est ___ teindre les cheveux.", "She had her hair dyed.", ["fait", "faite", "faits"], "fait",
                "« Fait » never agrees when an infinitive follows it."),
            gap("Ce film nous a fait ___ toute la soirée.", "That film made us laugh all evening.", ["rire", "ri", "rions"], "rire",
                "« Faire » is followed by an infinitive: « rire ». « Ri » is the participle, and « rions » goes with « nous ».",
                accept=["rigoler", "marrer"]),
            reply("Tu t'es coupé les cheveux toi-même ?", "Did you cut your hair yourself?",
                  ["Non, je me les suis fait couper.", "Non, je les ai faits coupés.", "Non, je me suis coupé par le coiffeur."],
                  "Non, je me les suis fait couper.", "No, I had it cut.",
                  "« Se faire » and an infinitive: « je me les suis fait couper », with « les » before the verb and no agreement on « fait ». "
                  "« Je me suis coupé » means 'I cut myself'."),
            build("Je vais faire réparer la machine à laver.", "I'm going to get the washing machine repaired.", extra=["être"],
                  why="« Faire » and the infinitive stay together, and the machine comes after them. No « être » is needed."),
            build("Ne me fais pas rire.", "Don't make me laugh.", extra=["à"],
                  why="« Rire » follows « faire » directly, with no « à »."),
            translate("He had his phone stolen.", "Il s'est fait voler son téléphone.",
                      accept=["Il s'est fait voler son portable.", "Il s'est fait voler son cellulaire.", "On lui a volé son téléphone.",
                              "On lui a volé son portable.", "On lui a volé son cellulaire.",
                              "Il s'est fait piquer son téléphone.", "Il s'est fait piquer son portable.", "Il s'est fait piquer son cellulaire."],
                      why="« Se faire » and an infinitive is also for what happens to you against your will."),
        ],
        more=[
            section("Who does it?", "Qui fait l'action ?",
                    "When the infinitive has no object, the person who acts is a direct object: « je la fais travailler ». When "
                    "the infinitive has an object of its own, the person takes « à » or « par »: « je fais lire le texte aux "
                    "élèves ». As a pronoun, that's « leur »: « je leur fais lire le texte ». « Laisser » (to let) also takes an "
                    "infinitive: « laisse-moi parler ».",
                    [
                        ("Le prof fait travailler ses élèves.", "The teacher makes his pupils work."),
                        ("La prof fait lire un poème aux élèves.", "The teacher has the pupils read a poem.",
                         ["La prof fait lire aux élèves un poème."]),
                        ("Je lui ai fait goûter le fromage.", "I had him taste the cheese."),
                    ]),
            section("Se faire", "Se faire + infinitif",
                    "« Se faire » and an infinitive is for things done to you, wanted or not. It is a common way to avoid the passive in speech.",
                    [
                        ("Je me suis fait voler mon téléphone.", "I had my phone stolen."),
                        ("Il s'est fait renvoyer.", "He got fired."),
                        ("Tu vas te faire gronder !", "You're going to get told off!"),
                    ]),
        ],
    ),
    lesson(
        "b2-subjunctive-past", "The subjonctif passé", "Le subjonctif passé",
        "Use the subjonctif passé (past subjunctive) for something already done, after feelings, doubts, and bien que.",
        "Employer le subjonctif passé pour une action déjà accomplie, après un sentiment, un doute ou bien que.",
        "The subjonctif passé is « avoir » or « être » in the subjonctif (subjunctive) and a past participle: « que j'aie fini », « qu'elle "
        "soit partie ». Use it when « que » calls for the subjonctif and that action came first: « je suis content que tu sois venu » (I'm glad you "
        "came). « Je suis content que tu viennes » is 'I'm glad you're coming', now or later. The subjonctif passé also says that something must be "
        "done by a set time: « il faut que tu aies fini avant midi ».",
        "content dommage regretter surprendre étonner #bien-que",
        [
            ("Je suis content que tu sois venu.", "I'm glad you came."),
            ("C'est dommage qu'elle soit partie si tôt.", "It's a shame she left so early."),
            ("Je regrette que vous n'ayez pas pu venir.", "I'm sorry you couldn't come."),
            ("Je ne crois pas qu'il ait compris.", "I don't think he understood."),
            ("Bien qu'il ait beaucoup travaillé, il a raté l'examen.", "Although he worked hard, he failed the exam."),
            ("Il faut que tu aies fini avant midi.", "You have to be finished by noon."),
        ],
        [
            ("Nora", "Je suis désolée que tu aies attendu si longtemps.", "I'm sorry you waited so long."),
            ("Fabien", "Ce n'est rien. Je suis surtout content que tu sois arrivée sans problème.", "It's nothing. I'm just glad you got here safely."),
            ("Nora", "Le train s'est arrêté une heure. Je ne pense pas qu'ils aient donné d'explication.", "The train stopped for an hour. I don't think they gave any explanation."),
            ("Fabien", "Classique. Allez, viens, il faut qu'on soit rentrés avant la pluie.", "Typical. Come on, we need to be home before the rain."),
        ],
        [
            gap("Je suis ravie que vous ___ venus.", "I'm delighted you came.", ["soyez", "êtes", "ayez"], "soyez",
                "« Être ravi que » takes the subjonctif, and « venir » takes « être »: « que vous soyez venus ». « Êtes » is the indicatif (the usual form)."),
            gap("C'est dommage qu'ils n'___ pas gagné.", "It's a shame they didn't win.", ["aient", "ont", "auraient"], "aient",
                "« C'est dommage que » takes the subjonctif: « qu'ils aient gagné ». « Ont » is the indicatif, and « auraient » the conditionnel (would do)."),
            gap("Bien qu'elle ___ tout préparé, la fête a été annulée.", "Although she had prepared everything, the party was cancelled.", ["ait", "a", "avait"], "ait",
                "« Bien que » always takes the subjonctif, here the subjonctif passé for something done first. « A » and « avait » are "
                "in the indicatif."),
            reply("J'ai réussi mon examen !", "I passed my exam!",
                  ["Je suis content que tu aies réussi.", "Je suis content que tu as réussi.", "Je suis content que tu réussiras."],
                  "Je suis content que tu aies réussi.", "I'm glad you passed.",
                  "« Je suis content que » takes the subjonctif, and the exam is over: « que tu aies réussi ». The other two are in the indicatif."),
            build("Il faut que tu aies fini avant midi.", "You have to have finished by noon.",
                  extra=["as"],
                  why="« Il faut que » takes the subjonctif, and « avoir fini » says it must be done by then: « que tu aies fini »."),
            build("Je ne crois pas qu'il ait compris.", "I don't think he understood.", extra=["a"],
                  why="After « je ne crois pas que », the subjonctif: « qu'il ait compris »."),
            translate("I'm sorry you waited.", "Je suis désolé que tu aies attendu.",
                      accept=["Je suis désolée que tu aies attendu.", "Je suis désolé que vous ayez attendu.", "Je suis désolée que vous ayez attendu.",
                              "Désolé que tu aies attendu.", "Désolée que tu aies attendu.", "Désolé que vous ayez attendu.",
                              "Désolée que vous ayez attendu.", "Je regrette que tu aies attendu.",
                              "Je regrette que vous ayez attendu.",
                              "Je suis navré que tu aies attendu.", "Je suis navré que vous ayez attendu.", "Je suis navrée que tu aies attendu.",
                              "Je suis navrée que vous ayez attendu.", "Navré que tu aies attendu.", "Navré que vous ayez attendu.",
                              "Navrée que tu aies attendu.", "Navrée que vous ayez attendu."],
                      why="« Être désolé que » takes the subjonctif; the waiting is over, so « que tu aies attendu »."),
        ],
        more=[
            section("Subjonctif or subjonctif passé?", "Présent ou passé ?",
                    "Compare the two actions. If the one after « que » happens at the same time as the other, or later, use the ordinary subjonctif. "
                    "If it came earlier, use the subjonctif passé. The tense of the main verb doesn't decide it: « j'étais déçu qu'ils ne m'aient "
                    "pas appelé ».",
                    [
                        ("Je suis heureuse qu'il vienne demain.", "I'm happy he's coming tomorrow."),
                        ("Je suis heureuse qu'il soit venu hier.", "I'm happy he came yesterday."),
                        ("J'étais déçu qu'ils ne m'aient pas appelé.", "I was disappointed they hadn't called me."),
                    ]),
            section("Doubt about the past", "Douter du passé",
                    "« Je ne pense pas que », « je doute que », and « il est possible que » take the subjonctif, so a doubt about something "
                    "that already happened takes the subjonctif passé.",
                    [
                        ("Je doute qu'elle ait reçu mon message.", "I doubt she got my message."),
                        ("Il est possible qu'on se soit trompés de rue.", "We may have got the wrong street."),
                        ("Je ne pense pas qu'ils aient fini.", "I don't think they've finished."),
                    ]),
        ],
    ),
    lesson(
        "b2-agreement", "Past participle agreement with avoir", "L'accord du participe passé avec avoir",
        "Make a participle agree when its direct object comes before avoir.",
        "Accorder le participe passé quand le complément d'objet direct est placé avant avoir.",
        "With « avoir », the participle never agrees with the subject, and it usually doesn't change: « elle a pris la photo ». "
        "It agrees only when the direct object comes before it, as a pronoun, before « que », or in a question: « je l'ai prise »"
        ", « les photos que j'ai prises », « quelle photo as-tu prise ? ». You hear the difference in « prise », « faite », "
        "« écrite », « mise », and « ouverte ». It doesn't agree with « en » or with an indirect object (« je leur ai parlé »).",
        "écrire prendre ouvrir mettre faire",
        [
            ("Les photos que j'ai prises sont floues.", "The photos I took are blurred."),
            ("Ta lettre ? Je l'ai lue hier.", "Your letter? I read it yesterday."),
            ("Quelle robe as-tu choisie ?", "Which dress did you choose?"),
            ("La porte, qui l'a ouverte ?", "The door, who opened it?"),
            ("Je les ai vues au marché.", "I saw them at the market (two women)."),
            ("Des pommes ? J'en ai acheté deux kilos.", "Apples? I bought two kilos."),
        ],
        [
            ("Agathe", "Tu as fini les lettres que je t'ai données ?", "Have you finished the letters I gave you?"),
            ("Victor", "Oui, je les ai toutes écrites ce matin.", "Yes, I wrote them all this morning."),
            ("Agathe", "Et les clés de la salle, tu les as mises où ?", "And the keys to the room, where did you put them?",
             ["Et les clés de la salle, où tu les as mises ?"]),
            ("Victor", "Je les ai laissées sur ton bureau.", "I left them on your desk."),
        ],
        [
            gap("Les fleurs que tu m'as ___ sont magnifiques.", "The flowers you gave me are beautiful.", ["offertes", "offert", "offerts"], "offertes",
                "The direct object, « les fleurs », comes before the verb through « que ». It is feminine plural: « offertes ».",
                accept=["données"]),
            gap("Ma valise ? Je l'ai ___ dans la voiture.", "My suitcase? I put it in the car.", ["mise", "mis", "mises"], "mise",
                "« L' » stands for « ma valise », feminine singular, and comes before the verb, so « mise ».",
                accept=["posée", "placée", "rangée", "déposée"]),
            gap("J'ai ___ une lettre à ma grand-mère.", "I wrote a letter to my grandmother.", ["écrit", "écrite", "écrites"], "écrit",
                "The object, « une lettre », comes after the verb, so the participle stays as it is.",
                accept=["rédigé"]),
            gap("Mes sœurs ? Je leur ai ___ hier.", "My sisters? I phoned them yesterday.", ["téléphoné", "téléphonées", "téléphonés"], "téléphoné",
                "« Leur » is an indirect object (téléphoner à quelqu'un), so there's no agreement."),
            reply("Tu as vu mes lunettes ?", "Have you seen my glasses?",
                  ["Oui, je les ai mises sur la table.", "Oui, je les ai mis sur la table.", "Oui, je les ai mise sur la table."],
                  "Oui, je les ai mises sur la table.", "Yes, I put them on the table.",
                  "« Les » stands for « les lunettes », feminine plural, and comes before the verb: « mises »."),
            build("Les photos que j'ai prises sont floues.", "The photos I took are blurred.", extra=["pris"],
                  why="« Les photos » comes before the verb through « que » and is feminine plural: « prises »."),
            build("Je l'ai lue hier.", "I read it yesterday (the letter).", extra=["lu"],
                  why="« L' » stands for « la lettre », feminine, and comes before the verb: « lue »."),
            translate("The decision we made.", "La décision que nous avons prise.", accept=["La décision qu'on a prise.",
                              "La décision que l'on a prise."],
                      why="« La décision » comes before the verb through « que », so the participle agrees: « prise »."),
        ],
        more=[
            section("Hearing it", "L'entendre",
                    "Most participles sound the same with or without the agreement: « mangé », « mangée ». In those that end in a consonant, the "
                    "e makes that consonant heard: « pris, prise », « fait, faite », « mis, mise », « dit, dite », « écrit, écrite », « ouvert, "
                    "ouverte ».",
                    [
                        ("La tarte, c'est moi qui l'ai faite.", "I'm the one who made the tart."),
                        ("Les choses qu'il a dites m'ont blessée.", "The things he said hurt me."),
                        ("Cette lettre, c'est lui qui l'a écrite.", "He's the one who wrote that letter."),
                    ]),
            section("No agreement", "Pas d'accord",
                    "There is no agreement with « en », with an indirect object, or when the object comes after the verb. « Fait » before an "
                    "infinitive never agrees.",
                    [
                        ("Des fraises ? J'en ai trop mangé.", "Strawberries? I ate too many.", ["Des fraises ? J'en ai mangé trop."]),
                        ("Je leur ai écrit la semaine dernière.", "I wrote to them last week."),
                        ("La maison qu'ils ont fait construire est immense.", "The house they had built is huge."),
                    ]),
        ],
    ),
    lesson(
        "b2-purpose", "Saying why: purpose", "Exprimer le but",
        "Say what you do something for, with pour, afin de, de peur de, de façon à, and en vue de.",
        "Dire dans quel but on fait quelque chose, avec pour, afin de, de peur de, de façon à et en vue de.",
        "English often shows a purpose with 'to' alone: 'I'm saving to go travelling'. French usually needs « pour »: « je fais des économies pour "
        "partir en voyage ». When the second half has another subject, use « pour que » and the subjonctif (subjunctive): « je t'explique pour que "
        "tu comprennes ». « Afin de » and « afin que » are more formal. « De peur de » and « de peur que » (for fear of, for fear that) say what you "
        "want to avoid.",
        "#afin-de #de-peur-que #dans-le-but-de #en-vue-de but objectif viser façon",
        [
            ("Je fais des économies pour partir en voyage.", "I'm saving up to go travelling."),
            ("Je vous écris afin de confirmer notre rendez-vous.", "I am writing to confirm our appointment."),
            ("Parle doucement pour que le bébé ne se réveille pas.", "Speak quietly so the baby doesn't wake up."),
            ("Il est parti tôt de peur de rater son train.", "He left early for fear of missing his train."),
            ("Range tes affaires de façon à laisser le passage libre.", "Put your things away so as to leave the way clear.",
             ["Range tes affaires de façon à laisser libre le passage."]),
            ("Elle suit des cours en vue d'un examen.", "She's taking classes with an exam in mind."),
        ],
        [
            ("Inès", "Pourquoi tu apprends l'allemand ?", "Why are you learning German?"),
            ("Paul", "Pour travailler à Berlin l'année prochaine.", "To work in Berlin next year.",
             ["Pour travailler l'année prochaine à Berlin."]),
            ("Inès", "Ah, et tu prends des cours ?", "Oh, and are you taking classes?"),
            ("Paul", "Oui, deux soirs par semaine, pour que mes futurs collègues me comprennent !", "Yes, two evenings a week, so that my future colleagues can understand me!"),
        ],
        [
            gap("Je t'explique ___ tu comprennes.", "I'm explaining so that you understand.", ["pour que", "pour", "parce que"], "pour que",
                "There are two subjects (je, tu), so « pour que » and the subjonctif. « Pour » needs an infinitive, and « parce que » gives "
                "a cause, not a purpose.",
                accept=["afin que", "de sorte que", "de façon que", "de manière que"]),
            gap("Range tes affaires ___ à laisser le passage libre.", "Tidy your things away so that people can get by.",
                ["de façon", "afin", "en vue"], "de façon", "« De façon à » and an infinitive is 'so as to'. « Afin » and « en vue » take « de ».",
                accept=["de manière"]),
            gap("Prends un parapluie, de peur qu'il ___.", "Take an umbrella, in case it rains.", ["pleuve", "pleut", "pleuvra"], "pleuve",
                "« De peur que » takes the subjonctif: « qu'il pleuve ». Careful writing often adds « ne »: « de peur qu'il ne pleuve ».",
                accept=["ne pleuve"]),
            reply("Pourquoi vous partez si tôt ?", "Why are you leaving so early?",
                  ["Pour éviter les bouchons.", "Parce que pour les bouchons.", "Afin que les bouchons."], "Pour éviter les bouchons.",
                  "To avoid the traffic jams.",
                  "« Pour » and an infinitive gives the purpose. « Parce que » and « afin que » need a subject and a verb."),
            build("Je vous écris afin de confirmer notre rendez-vous.", "I am writing to confirm our appointment.", extra=["que"],
                  why="With one subject, « afin de » and an infinitive. « Afin que » would need a second subject."),
            build("Parle doucement pour que le bébé dorme.", "Speak quietly so the baby can sleep.", extra=["dort"],
                  why="« Pour que » takes the subjonctif: « que le bébé dorme », not « dort »."),
            translate("I'm saving money to buy a car.", "J'économise pour acheter une voiture.",
                      accept=["Je fais des économies pour acheter une voiture.", "J'économise pour m'acheter une voiture.",
                              "Je fais des économies pour m'acheter une voiture.", "Je mets de l'argent de côté pour acheter une voiture.",
                              "J'économise pour acheter un char.", "Je fais des économies pour acheter un char.",
                              "J'économise de l'argent pour acheter une voiture.", "J'économise de l'argent pour m'acheter une voiture.",
                              "J'épargne pour acheter une voiture.", "J'épargne pour m'acheter une voiture.",
                              "Je mets de l'argent de côté pour m'acheter une voiture.", "J'économise afin d'acheter une voiture.",
                              "Je fais des économies afin d'acheter une voiture.", "J'économise pour acheter une auto.",
                              "Je fais des économies pour acheter une auto."],
                      why="One subject, so « pour » + infinitive."),
        ],
        more=[
            section("Formal purpose", "Le but dans un registre soutenu",
                    "In writing, « afin de », « dans le but de », and « en vue de » are common. « En vue de » takes a noun or an infinitive, and "
                    "« dans le but de » an infinitive.",
                    [
                        ("Nous avons réorganisé le service afin d'améliorer l'accueil.", "We reorganised the department to improve how visitors are received."),
                        ("Ce projet a été lancé dans le but de réduire les déchets.", "This project was launched with the aim of reducing waste."),
                        ("Des travaux sont prévus en vue de l'ouverture du musée.", "Work is planned ahead of the museum's opening."),
                    ]),
            section("Casual purpose", "Le but dans la langue courante",
                    "In conversation, people mostly use « pour ». After « aller » or « venir », « pour » can be left out: « je suis venu t'aider » "
                    "(I came to help you). « Histoire de » and an infinitive means 'just to': « histoire de rire » (just for a laugh).",
                    [
                        ("On est passés, histoire de dire bonjour.", "We dropped by, just to say hello."),
                        ("Je l'ai appelé pour savoir comment il allait.", "I called him to find out how he was."),
                        ("Je te le dis pour que tu sois prévenu.", "I'm telling you so you're warned."),
                    ]),
        ],
    ),
]

C1 = [
    lesson(
        "c1-participles", "Participle clauses", "Les constructions participiales",
        "Write compact sentences with participles: ayant fini, une fois arrivée, le repas terminé.",
        "Écrire des phrases compactes avec des participes : ayant fini, une fois arrivée, le repas terminé.",
        "Formal French often replaces a clause with a participle. The present participle (-ant) never changes: « les candidats "
        "souhaitant s'inscrire » (who wish to register). « Ayant » or « étant » + participle says something was done first: « ayant fini, "
        "il est sorti ». A past participle alone can open a sentence: « arrivée à la gare, elle a appelé un taxi ». A participle that "
        "opens the sentence with no noun of its own must refer to the subject of the main verb, or the sentence says something "
        "you didn't mean.",
        "terminer fatigant convaincant précédent #une-fois-que #etant-donne-que #compte-tenu-de",
        [
            ("Ayant terminé son rapport, il est parti en vacances.", "Having finished his report, he went on holiday."),
            ("Les personnes souhaitant participer doivent s'inscrire.", "Those wishing to take part must register."),
            ("Arrivée à la gare, elle a appelé un taxi.", "When she got to the station, she called a taxi."),
            ("Une fois le contrat signé, les travaux pourront commencer.", "Once the contract is signed, work can begin."),
            ("Le repas terminé, tout le monde est sorti.", "When the meal was over, everyone went outside."),
            ("Étant donné les circonstances, la réunion est reportée.", "Given the circumstances, the meeting is postponed."),
        ],
        [
            ("Clément", "Tu as relu mon courriel ? J'ai écrit : « Étant malade, le médecin m'a prescrit du repos. »", "Did you read over my email? I wrote: 'Being ill, the doctor prescribed me rest.'"),
            ("Margaux", "Attention, là, c'est le médecin qui est malade !", "Careful, that says the doctor is ill!"),
            ("Clément", "Ah oui. Alors : « Étant malade, j'ai dû rester chez moi. »", "Ah, right. So: 'Being ill, I had to stay at home.'"),
            ("Margaux", "Voilà. Le sujet de la phrase doit être celui du participe.", "That's it. The subject of the sentence has to be the participle's."),
        ],
        [
            gap("___ fini ses études, elle a voyagé un an.", "Having finished her studies, she travelled for a year.", ["Ayant", "Étant", "Avant"], "Ayant",
                "« Finir » takes avoir, so the compound participle is « ayant fini ». « Étant » goes with verbs that take être.",
                accept=["Après avoir"]),
            gap("___ partis tôt, nous avons évité les bouchons.", "Having left early, we avoided the traffic.", ["Étant", "Ayant", "En"], "Étant",
                "« Partir » takes être, so it's « étant partis », agreeing with « nous »."),
            gap("Les clients ___ un remboursement doivent remplir ce formulaire.", "Customers wanting a refund must fill in this form.", ["souhaitant", "souhaitants", "souhaités"], "souhaitant",
                "The present participle never agrees: « souhaitant », even after a plural noun.",
                accept=["désirant", "voulant", "demandant", "qui souhaitent", "qui veulent", "qui demandent"]),
            gap("C'est un argument très ___.", "It's a very convincing argument.", ["convaincant", "convainquant", "convaincu"], "convaincant",
                "The adjective is spelt « convaincant »; « convainquant » is the participle (en convainquant). « Convaincu » means convinced.",
                accept=["persuasif", "probant"]),
            reply("Cette phrase est-elle correcte : « En sortant du bus, la pluie a commencé » ?",
                  "Is this sentence correct: 'Getting off the bus, the rain started'?",
                  ["Non, on comprend que c'est la pluie qui sort du bus.", "Oui, « en sortant » se rapporte à la personne qui parle.",
                   "Non, il faut écrire « sortant du bus »."], "Non, on comprend que c'est la pluie qui sort du bus.",
                  "No, it says that the rain is getting off the bus.",
                  "A gérondif (en cuisinant, while cooking), like a participle that opens the sentence, refers to the subject of the main verb. Here that subject is « la pluie », "
                  "so the sentence doesn't say what was meant. Say « Quand je suis sorti du bus, il a commencé à pleuvoir »."),
            build("Ayant terminé son rapport, il est parti.", "Having finished his report, he left.", extra=["étant"],
                why="« Terminer » with an object takes « avoir », so « ayant terminé »."),
            build("Une fois le contrat signé, les travaux commencent.", "Once the contract is signed, the work starts.", extra=["que"],
                why="« Une fois » + noun + participle needs no « que ». With « que », you need a whole clause: « une fois que le "
                    "contrat est signé »."),
            translate("Given the circumstances, the meeting is postponed.", "Étant donné les circonstances, la réunion est reportée.",
                      accept=["Compte tenu des circonstances, la réunion est reportée.", "Vu les circonstances, la réunion est reportée.",
                              "Étant donné les circonstances, la réunion est remise.", "Étant données les circonstances, la réunion est reportée.",
                               "Étant donné les circonstances, la réunion est repoussée.",
                              "Étant données les circonstances, la réunion est remise.",
                              "Étant données les circonstances, la réunion est repoussée.", "Compte tenu des circonstances, la réunion est remise.",
                              "Compte tenu des circonstances, la réunion est repoussée.", "Vu les circonstances, la réunion est remise.",
                              "Vu les circonstances, la réunion est repoussée."],
                      why="« Étant donné » (given) usually doesn't agree with the noun after it. « Compte tenu de » and « vu » work too."),
        ],
        more=[
            section("Participle or adjective?", "Participe ou adjectif ?",
                    "Some -ant words are spelt differently as adjectives. In each pair, the participle comes first: « fatiguant » and « fatigant » "
                    "(tiring), « convainquant » and « convaincant », « provoquant » and « provocant », « précédant » and « précédent », « différant "
                    "» and « différent », « négligeant » and « négligent ». The adjective agrees; the participle doesn't.",
                    [
                        ("Cette journée a été très fatigante.", "Today was very tiring."),
                        ("En fatiguant les joueurs, l'entraîneur prend un risque.", "By tiring the players, the coach is taking a risk."),
                        ("La semaine précédant l'examen, il n'a pas dormi.", "The week before the exam, he didn't sleep."),
                    ]),
            section("The absolute participle", "Le participe absolu",
                    "A noun with its own participle says when something happens, or in what circumstances: « le repas terminé » (the meal over), "
                    "« la nuit tombée » (once night had fallen). It belongs to written and formal French.",
                    [
                        ("La nuit tombée, les rues se sont vidées.", "Once night had fallen, the streets emptied."),
                        ("Les vacances finies, chacun est rentré chez soi.", "With the holidays over, everyone went home."),
                        ("Réflexion faite, j'accepte votre offre.", "On reflection, I accept your offer."),
                    ]),
        ],
    ),
]

C2 = [
    lesson(
        "c2-literary-subjunctive", "The literary subjonctif", "Le subjonctif littéraire",
        "Understand the subjonctif imparfait (imperfect subjunctive) and plus-que-parfait on their own: eût-il su, fût-ce, dût-il, qui l'eût cru.",
        "Comprendre l'imparfait et le plus-que-parfait du subjonctif employés seuls : eût-il su, fût-ce, dût-il, qui l'eût cru.",
        "You have already met « qu'il fût » after a main verb in the past. In literature, the same forms also turn up on their own. With inversion, "
        "the subjonctif plus-que-parfait (pluperfect subjunctive) means 'had…' or 'even if…': « eût-il su la vérité » (had he known the truth). "
        "English drops 'if' and puts 'had' first in the same way. « "
        "Fût-ce » means 'even if it were': « ne fût-ce qu'un instant » (if only for a moment). « Dût-il » means 'even if he should': « dût-il se "
        "fâcher ». The subjonctif plus-que-parfait can also stand for the conditionnel passé (would have done): « il eût fallu » (it would have been "
        "necessary). Speech uses the conditionnel (would do), so you need these mainly to read, and to recognise a few set phrases.",
        "falloir devoir:verbe savoir:verbe #ne-serait-ce-que #coute-que-coute #vaille-que-vaille",
        [
            ("Eût-il su la vérité, il aurait agi autrement.", "Had he known the truth, he would have acted differently."),
            ("Il eût fallu partir plus tôt.", "We should have left earlier.", "« Il eût fallu » is the literary form of « il aurait fallu »."),
            ("Restez, ne fût-ce qu'une heure.", "Stay, if only for an hour."),
            ("Je le lui dirai, dût-il se fâcher.", "I'll tell him, even if it makes him angry."),
            ("Coûte que coûte, nous finirons à temps.", "Whatever it takes, we'll finish on time."),
            ("Qui l'eût cru ?", "Who would have thought it?"),
        ],
        [
            ("Claire", "Tu as lu la fin du roman ? « Eût-il parlé, tout eût été sauvé. »", "Have you read the end of the novel? 'Had he spoken, all would have been saved.'"),
            ("Victor", "C'est beau, mais je ne suis pas sûr de comprendre.", "It's beautiful, but I'm not sure I understand."),
            ("Claire", "C'est : « s'il avait parlé, tout aurait été sauvé ». Même sens, mais plus littéraire.",
             "It means 'if he had spoken, all would have been saved'. Same meaning, but more literary."),
            ("Victor", "Il eût fallu me le dire plus tôt !", "You should have told me that sooner!"),
        ],
        [
            gap("___-il su la vérité, il serait resté.", "Had he known the truth, he would have stayed.", ["Eût", "Eut", "Ait"], "Eût",
                "The subjonctif plus-que-parfait has a circumflex: « eût ». « Eut » without it is the passé simple (past, in written stories), and « "
                "ait » is the ordinary subjonctif, which never opens a condition.",
                accept=["Aurait"]),
            gap("Accordez-moi un moment, ne ___-ce qu'une minute.", "Give me a moment, if only a minute.", ["fût", "fut", "soit"], "fût",
                "« Ne fût-ce que » (if only) uses the subjonctif imparfait, with a circumflex. « Ne serait-ce que » means the same in everyday French.",
                accept=["serait"]),
            gap("Il ___ fallu prévenir les voisins.", "The neighbours should have been warned. (literary French)", ["eût", "eut", "eusse"], "eût",
                "« Il eût fallu » is the literary « il aurait fallu », with the circumflex of the subjonctif. « Eusse » goes with « je »."),
            gap("Je finirai ce livre, ___-il me prendre des années.", "I'll finish this book, even if it takes me years.", ["dût", "dut", "doit"], "dût",
                "« Dût-il » (even if it should) is the subjonctif imparfait of « devoir », with a circumflex.",
                accept=["devrait"]),
            reply("Qui l'eût cru ?", "Who would have thought it?",
                  ["Personne, c'est une vraie surprise.", "Je ne sais pas, il n'a pas donné son nom.", "Il l'a cru, mais c'était faux."], "Personne, c'est une vraie surprise.",
                  "No one, it's a real surprise.", "« Qui l'eût cru ? » means who would have believed it: it expects surprise, not an answer. The "
                                                   "other two answer as if you wanted to know who it was."),
            build("Il eût fallu partir plus tôt.", "We should have left earlier.", extra=["eut"],
                why="The circumflex marks the subjonctif. « Eut fallu », without it, would be the passé antérieur (had done, in written stories)."),
            build("Restez, ne fût-ce qu'une heure.", "Stay, if only for an hour.", extra=["fut"],
                why="« Fût » takes a circumflex in the subjonctif. « Fut » is the passé simple."),
            translate("Whatever it takes, we'll finish on time.", "Coûte que coûte, nous finirons à temps.",
                      accept=["Coûte que coûte, on finira à temps.", "Nous finirons à temps, coûte que coûte.", "On finira à temps, coûte que coûte.",
                              "Quoi qu'il en coûte, nous finirons à temps.", "Quoi qu'il en coûte, on finira à temps.",
                              "Nous finirons à temps, quoi qu'il en coûte.", "On finira à temps, quoi qu'il en coûte."],
                      why="« Coûte que coûte » is an old subjonctif that everyone still says."),
        ],
        more=[
            section("Inversion instead of si", "L'inversion à la place de si",
                    "In careful writing, a subjonctif (subjunctive) with inversion replaces « si »: « eût-il su » = « s'il avait su », « fût-il le meilleur » = « "
                    "même s'il était le meilleur ». The other half of the sentence is in the conditionnel or, more literary still, the subjonctif "
                    "plus-que-parfait again.",
                    [
                        ("Eussé-je été prévenu, je serais venu.", "Had I been told, I would have come.", "With « je », the e becomes é: « eussé-je »."),
                        ("Fût-il le meilleur, il ne serait pas choisi.", "Even if he were the best, he wouldn't be chosen."),
                        ("S'il avait su, il serait resté.", "If he had known, he would have stayed.", "The everyday version."),
                    ]),
            section("Set phrases you'll hear", "Les tournures figées",
                    "A few subjonctif forms live on in set phrases. Three are everyday French: « coûte que coûte » (whatever it takes), « vaille "
                    "que vaille » (somehow or other), « soit dit en passant » (incidentally). « Qui l'eût cru ? » (who'd have thought it?) and « ne "
                    "fût-ce que » (if only) still sound literary.",
                    [
                        ("Il faut réussir coûte que coûte.", "We have to succeed whatever it takes.", ["Il faut coûte que coûte réussir."]),
                        ("Soit dit en passant, il ne m'a jamais remboursé.", "Incidentally, he never paid me back."),
                        ("On a continué vaille que vaille.", "We carried on somehow or other."),
                    ]),
        ],
    ),
    lesson(
        "c2-inversion", "Stylistic inversion", "L'inversion stylistique",
        "Put the subject after the verb where careful French expects it: after peut-être, sans doute, à peine, and aussi, after a quotation, and in relative clauses.",
        "Placer le sujet après le verbe là où le français soigné l'attend : après peut-être, sans doute, à peine et aussi, dans les incises et les relatives.",
        "At the start of a sentence, a few adverbs bring inversion in careful French: « peut-être », « sans doute », « à peine », « aussi » "
        "(meaning so, therefore), « ainsi », « encore » (meaning even then). A pronoun subject goes after the verb with a hyphen: « peut-être "
        "viendra-t-il ». A noun subject stays and is repeated as a pronoun: « peut-être Marie viendra-t-elle ». Speech avoids this with "
        "« peut-être que » and the usual order: « peut-être qu'il viendra ».",
        "peut-être aussi ainsi #a-peine-que #sans-doute",
        [
            ("Peut-être viendra-t-il demain.", "Perhaps he'll come tomorrow."),
            ("Peut-être qu'il viendra demain.", "Maybe he'll come tomorrow.", "The everyday way: « peut-être que » and no inversion."),
            ("Sans doute a-t-elle raison.", "She's probably right."),
            ("À peine étions-nous sortis qu'il s'est mis à pleuvoir.", "We had barely gone out when it started to rain."),
            ("Le train était en retard ; aussi avons-nous pris un taxi.", "The train was late, so we took a taxi."),
            ("« Je reviens tout de suite », dit-elle.", "'I'll be right back,' she said."),
        ],
        [
            ("Bastien", "Tu as corrigé mon texte ? Tu as mis « aussi a-t-il démissionné ». Pourquoi ?", "Did you correct my text? You put 'aussi a-t-il démissionné'. Why?"),
            ("Agathe", "Au début d'une phrase, « aussi » veut dire « c'est pourquoi », et on inverse le sujet.",
             "At the start of a sentence, 'aussi' means 'that's why', and the subject is inverted."),
            ("Bastien", "Et si j'écris « il a aussi démissionné » ?", "And if I write 'il a aussi démissionné'?"),
            ("Agathe", "Alors ça veut dire « lui aussi », ou « en plus ». Ce n'est plus la même idée.", "Then it means 'he did too', or 'as well'. It's not the same idea any more."),
        ],
        [
            gap("Peut-être ___ en retard.", "Perhaps he'll be late.", ["sera-t-il", "il sera", "que sera-t-il"], "sera-t-il",
                "Straight after « peut-être », careful French inverts the subject. Without inversion you need « que »: « peut-être qu'il sera en retard ».",
                accept=["qu'il sera", "arrivera-t-il", "qu'il arrivera"]),
            gap("À peine ___ arrivé que le téléphone a sonné.", "He had hardly arrived when the phone rang.", ["était-il", "il était", "a-t-il"], "était-il",
                "At the start of the sentence, « à peine » brings inversion, and the plus-que-parfait (had done) shows it happened just before. « Arriver » takes être, never avoir."),
            gap("Il pleuvait ; ___ sommes-nous restés à la maison.", "It was raining, so we stayed at home.", ["aussi", "alors", "donc"], "aussi",
                "« Aussi » at the start of a clause means so, and brings inversion. « Alors » and « donc » keep the usual order: « alors nous sommes restés ».",
                accept=["ainsi"]),
            gap("« Je suis épuisé », ___ en s'asseyant.", "'I'm exhausted,' he said as he sat down.", ["dit-il", "il dit", "dit il"], "dit-il",
                "After a quotation, the verb comes first, joined to the pronoun by a hyphen: « dit-il ».",
                accept=["a-t-il dit", "fit-il"]),
            reply("Tu crois qu'il acceptera ?", "Do you think he'll accept?",
                  ["Sans doute acceptera-t-il, mais pas tout de suite.", "Sans doute il acceptera-t-il, mais pas tout de suite.",
                   "Sans doute qu'acceptera-t-il, mais pas tout de suite."],
                  "Sans doute acceptera-t-il, mais pas tout de suite.", "He'll probably accept, but not right away.",
                  "After « sans doute », either invert (« sans doute acceptera-t-il ») or use « sans doute qu'il acceptera ». Mixing the two is wrong."),
            build("Peut-être viendra-t-il demain.", "Perhaps he'll come tomorrow.", extra=["que"],
                why="Inversion or « que », never both: « peut-être qu'il viendra demain »."),
            build("Sans doute a-t-elle raison.", "She's probably right.", extra=["est"],
                why="To be right is « avoir raison ». The « -t- » keeps the two vowels apart."),
            translate("Perhaps Marie is right. (with inversion)", "Peut-être Marie a-t-elle raison.",
                      why="A noun stays before the verb, and a pronoun repeats it after: « Marie a-t-elle ». In speech, say « peut-être que Marie a "
                          "raison »."),
        ],
        more=[
            section("With a noun subject", "Quand le sujet est un nom",
                    "When the subject is a noun, it stays before the verb and a pronoun is added after it: « peut-être le directeur "
                    "acceptera-t-il ». This is called complex inversion. In relative clauses, a noun subject can simply move after the verb: "
                    "« la maison où habitait mon grand-père ».",
                    [
                        ("Peut-être le directeur acceptera-t-il.", "Perhaps the director will accept."),
                        ("Sans doute les enfants sont-ils fatigués.", "No doubt the children are tired."),
                        ("La maison où habitait mon grand-père a été vendue.", "The house where my grandfather lived has been sold.",
                         ["La maison où mon grand-père habitait a été vendue."]),
                        ("Je te rends le livre que m'a prêté Julie.", "I'm giving you back the book Julie lent me.",
                         ["Je te rends le livre que Julie m'a prêté."]),
                    ]),
            section("Speech or writing?", "À l'oral ou à l'écrit ?",
                    "In speech, put « peut-être » or « sans doute » after the verb, or use « que »: « il viendra peut-être », « peut-être qu'il "
                    "viendra », « sans doute qu'elle a oublié ». Instead of « aussi » (so), say « donc » or « alors ». Inversion is expected in "
                    "careful writing and formal speeches.",
                    [
                        ("Il viendra peut-être.", "He might come."),
                        ("Sans doute qu'elle a oublié.", "She's probably forgotten."),
                        ("Ainsi s'achève notre visite.", "So ends our tour.", "A set phrase on guided tours and in speeches."),
                    ]),
        ],
    ),
    lesson(
        "c2-literary-ne", "Ne on its own", "Le ne seul",
        "Use ne without pas where careful French allows it, and recognise the ne that negates nothing.",
        "Employer ne sans pas là où le français soigné le permet, et reconnaître le ne qui ne nie rien.",
        "Two different « ne » appear without « pas ». The first is a real negation, used alone with « savoir », « pouvoir », « oser », and « cesser "
        "», and in set phrases: « je ne saurais vous dire » (I couldn't tell you), « il ne cesse de pleuvoir », « si je ne m'abuse » (if I'm not "
        "mistaken). The second, the « ne explétif », negates nothing: careful French puts it after « avant que », « à moins que », « de peur que », "
        "and « craindre que », and in comparisons: « il est plus malin qu'on ne le croit ». You can leave it out without changing the meaning, but "
        "if you add « pas », the sentence means the opposite.",
        "savoir:verbe oser cesser craindre abuser #si-je-ne-m-abuse #ne-guere #de-peur-que",
        [
            ("Je ne saurais vous dire.", "I couldn't tell you."),
            ("Il ne cesse de pleuvoir depuis lundi.", "It hasn't stopped raining since Monday.", ["Il ne cesse depuis lundi de pleuvoir."]),
            ("Je n'ose y croire.", "I hardly dare believe it."),
            ("Si je ne m'abuse, nous nous sommes déjà rencontrés.", "If I'm not mistaken, we've met before."),
            ("Partez avant qu'il ne soit trop tard.", "Leave before it's too late."),
            ("Il est plus malin qu'on ne le croit.", "He's cleverer than people think."),
        ],
        [
            ("Mme Perrin", "Si je ne m'abuse, vous étiez au colloque de Genève ?", "If I'm not mistaken, you were at the Geneva conference?"),
            ("M. Dubois", "En effet. Je ne saurais dire combien de temps a duré mon exposé, mais c'était long.",
             "Indeed. I couldn't say how long my talk lasted, but it was long."),
            ("Mme Perrin", "Il était bien plus intéressant que je ne l'aurais cru.", "It was far more interesting than I'd have thought."),
            ("M. Dubois", "Vous êtes trop aimable. Je n'ose imaginer ce qu'en ont pensé les autres.", "You're too kind. I dread to think what the others made of it."),
        ],
        [
            gap("Je ne ___ vous répondre pour le moment.", "I'm not able to answer you for the moment.", ["saurais", "dois", "veux"], "saurais",
                "With « savoir » in the conditionnel (would do), « ne » alone is the polite set phrase: « je ne saurais ». « Devoir » and « vouloir » need « pas ».",
                accept=["puis", "peux"]),
            gap("Il ne ___ de se plaindre depuis ce matin.", "He hasn't stopped complaining since this morning.", ["cesse", "arrête", "finit"], "cesse",
                "« Cesser » can drop « pas » in careful French: « il ne cesse de ». « Arrêter » and « finir » always need « pas »."),
            gap("Si je ne m'___, la réunion est à dix heures.", "If I'm not mistaken, the meeting is at ten.", ["abuse", "amuse", "accuse"], "abuse",
                "The set phrase is « si je ne m'abuse »: if I'm not mistaken. « Si je ne me trompe » means the same."),
            gap("Il est plus intelligent qu'on ne le ___.", "He's more intelligent than people think.", ["croit", "croie", "crût"], "croit",
                "After a comparison, the « ne » negates nothing and the verb stays in the indicatif (the usual form).",
                accept=["pense"]),
            reply("On devrait partir maintenant ?", "Should we leave now?",
                  ["Oui, avant qu'il ne fasse nuit.", "Oui, avant qu'il ne fasse pas nuit.", "Oui, avant qu'il fait nuit."],
                  "Oui, avant qu'il ne fasse nuit.", "Yes, before it gets dark.",
                  "After « avant que », careful French adds a « ne » that negates nothing, with the subjonctif (subjunctive). Adding « pas » would mean before it isn't dark."),
            build("Je n'ose y croire.", "I hardly dare believe it.", extra=["en"],
                why="« Croire à » something becomes « y croire »."),
            build("Partez avant qu'il ne soit trop tard.", "Leave before it's too late.", extra=["pas"],
                why="This « ne » negates nothing. Adding « pas » would say the opposite."),
            translate("I can't accept this offer. (with « puis »)", "Je ne puis accepter cette offre.",
                      why="« Je ne puis » is the very formal « je ne peux pas ». « Ne » alone is enough."),
        ],
        more=[
            section("A real negation without pas", "Une vraie négation sans pas",
                    "With « savoir », « pouvoir », « oser », and « cesser » followed by an infinitive, careful French can drop « pas ». Some time "
                    "phrases do the same: « il y a des années que je ne l'ai vu ». The meaning is fully negative.",
                    [
                        ("Je ne puis accepter cette offre.", "I cannot accept this offer.", "« Je ne puis » is a very formal form of « je ne peux »."),
                        ("Il y a des années que je ne l'ai vu.", "I haven't seen him for years."),
                        ("Elle n'osait lever les yeux.", "She didn't dare look up."),
                        ("Il ne pouvait retenir ses larmes.", "He couldn't hold back his tears."),
                    ]),
            section("The ne that negates nothing", "Le ne explétif",
                    "This « ne » is optional and adds no meaning; it marks careful French. It appears after « avant que », « à moins que », « de "
                    "peur que », or « de crainte que », after verbs of fearing (« je crains qu'il ne pleuve »), and in comparisons of inequality (« "
                    "plus… que je ne pensais »). Careful usage leaves it out after « sans que », though many speakers put it there.",
                    [
                        ("Je crains qu'il ne soit déjà trop tard.", "I'm afraid it may already be too late."),
                        ("Nous partirons à moins qu'il ne pleuve.", "We'll leave unless it rains."),
                        ("Elle a parlé bas de peur qu'on ne l'entende.", "She spoke quietly for fear of being overheard."),
                        ("C'est moins cher que je ne le craignais.", "It's cheaper than I feared."),
                    ]),
            section("Related phrases", "Des tournures voisines",
                    "« Ne… guère » (hardly) is a formal « ne… pas beaucoup ». « Vous n'êtes pas sans savoir que » (as you are no doubt aware) "
                    "is a double negative, so it means you do know; « vous n'êtes pas sans ignorer » is a common slip that says the opposite. "
                    "After « il s'en est fallu de peu que » (it was a close call), the ne explétif is usual.",
                    [
                        ("Je n'ai guère le temps en ce moment.", "I hardly have any time at the moment."),
                        ("Vous n'êtes pas sans savoir que les délais sont serrés.", "As you're no doubt aware, the deadlines are tight."),
                        ("Il s'en est fallu de peu qu'il ne perde son emploi.", "He came very close to losing his job."),
                    ]),
        ],
    ),
]

LESSONS = {"A1": A1, "A2": A2, "B1": B1, "B2": B2, "C1": C1, "C2": C2}
