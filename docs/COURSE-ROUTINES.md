# OuiLearn course routines: a file for an AI assistant

Teachers give this file to an AI assistant with a course outline, and get back a routine that OuiLearn can read. If you are a teacher, start with [the teacher's guide](TEACHERS.md#routines-from-your-course-outline). You don't need to read this file yourself.

The rest is written for the assistant.

## Your task

Write a routine for OuiLearn, a free app for English speakers learning French, from the teacher's course outline. A routine says what a student practises in each week of the course, and on which days.

1. Read the outline. If you can't tell when the course starts, how many weeks it has, or which weeks are off, ask before you write.
2. For each week, choose lessons, texts, topics, and tenses from the lists at the end of this file. Match them to what the outline teaches that week, not to the student's level alone.
3. Write the routine in one code block, in the form below.
4. After the block, list anything in the outline that you found nothing for. The lists give only the main subject of a lesson, so say that you found nothing, not that OuiLearn has nothing. Don't fill the gap with something else: a week with only flashcards is fine.
5. Tell the teacher that this is a draft for them to change, in OuiLearn or by asking you. Name the choices you were least sure of, so they know where to look first.

Use only names from the lists, copied exactly. The app doesn't guess: it leaves out a line with a name it doesn't know, and tells the teacher why. The letters at the start of a name are not its level. The lesson `b1-future` is at A2, for example, so go by the heading it stands under.

Don't put the names of students, or anything about them, in the routine.

## The form

```
OuiLearn-routine:2:
course | French 102, winter
week 1 | 2027-01-11 | Daily life
every day | flashcards
Mon Wed Fri | conjugation | Present | 10
Tue Thu | topic | daily | 10
from Tue | lesson | a2-routine | Describe your day
from Thu | text | mot-sur-le-frigo | Un mot sur le frigo
week 2 | 2027-01-18 | The past with avoir
every day | flashcards
from Tue | lesson | a2-weekend | Tell what you did
:end
```

- The first line and the last are always these. A routine copied from the app can have one more under them, such as `+ weeks | 12`. The app writes it for itself, so leave it out. If the teacher says that the whole class keeps to the same dates, write `+ dates | class` on the line under `:end`. The app then tells students so before they change the dates. It needs version 2.3.0, and older ones skip it.
- `course` gives the course a name, up to 40 characters. Keep the same name in every version, since the app goes by it when a week changes.
- `week` starts a week: its number, the date it starts, and what it is about, up to 40 characters. The date is the Monday, as year-month-day. Leave the date out of every week if the class doesn't follow a calendar: `week 1 | Daily life`. Each student then begins week 1 on the day they choose it, and goes on to the next week at their own pace. A week runs from Monday to Sunday, whichever day the class meets, so its date can be a day or more before the first lesson. The date of the first week is the start of the routine. The teacher can move it in the app later, and every other week moves with it.
- The lines under a week are its steps, one on each line, 12 at most. A week lasts until the next one starts.
- A week with no steps is a week off. Write its line all the same, with its date if the other weeks have one: `week 7 | 2027-02-22 | Reading week`. The app goes by that date to count its days as rest days, so students who take the week off keep their streak.
- Every line has its parts in this order, with `|` between them: when, what, which one, how much.

### When

- `every day` for a step that comes back daily.
- `Mon Wed Fri` for a step that comes back on those days.
- `every day` asks for the step on a holiday too. When one day of a week is off, such as a Monday, name the other days on every line of that week that has it: `Tue Wed Thu Fri Sat Sun | flashcards`. A day without a step is a rest day, and students keep their streak.
- `from Tue` for a lesson or a text. It is asked for from that day until it is done.

### What

- Flashcards: `every day | flashcards`. The student's own daily goal says how many, so there is no number.
- One tense: `Mon Wed | conjugation | Imparfait | 10`. The number is right answers, 5 to 30.
- Words of a topic: `Tue Thu | topic | food | 10`. The number is words, 5 to 20.
- One lesson: `from Tue | lesson | a2-went | Say where you went`.
- One text: `from Thu | text | cabane-a-sucre | À la cabane à sucre`.
- Any text about culture: `Fri | culture | 1`. Texts, 1 or 2. Each student gets one at their level. To choose which, use `text` with one that says “about culture” in the list.
- A text of the teacher's own: `from Thu | my text | Une fin de semaine à Québec`. Use this only for a text the teacher says they have added to OuiLearn, with exactly the title they give. Don't ask about it if they haven't mentioned one.
- Noun genders: `Tue Thu | le or la | 10`. Right answers, 5 to 30.
- Expressions and idioms: `Tue | expressions | 10`. Right answers, 5 to 20.
- Constructions, such as *avoir beau*: `Tue | constructions | 10`. Right answers, 5 to 20.
- Linking words: `Tue | linking words | 10`. Right answers, 5 to 20.
- Small words, such as *y* and *en* or the order of pronouns: `Mon Wed | small words | y-en | 10`. The name in the middle is a group from the list below. Without it, `Mon Wed | small words | 10`, any group counts. Right answers, 5 to 30.
- Choosing the right tense in a story, such as imparfait or passé composé: `Tue Thu | which tense | imparfait-passe-compose | 10`. The name in the middle is a group from the list below. Without it, `Tue Thu | which tense | 10`, any group counts. For the forms of a tense, use `conjugation`. Right answers, 5 to 30.
- Any lesson: `Mon | lessons | 1`. Lessons, 1 or 2. Each student does the next one for their level.
- Any text: `Sat | texts | 1`. Texts, 1 or 2. Each student gets one at their level.
- New cards: `every day | new words`. Flashcards already include them, so this is only for a course that asks for new cards each day. The student's own setting says how many, so there is no number.
- Common mistakes: `Wed | common mistakes | 1`. Rounds, 1 or 2.
- What to say in a situation, which the app calls **What would you say?**: `Wed | situations | 3`. Situations, 1 to 5.

The amounts above suit most classes. The app takes higher ones too, so go over them only if the teacher asks.

Steps for small words, for which tense, and for culture, texts that say “about culture”, and the topics `countries` and `places` need OuiLearn 2.3.0 or later. An earlier version can't read a line it doesn't know, so if you use one, tell the teacher after the block that students should update first.

The title after a lesson or a text is there for people to read. The app goes by the name before it.

A lesson or a text that the student has done in an earlier week isn't asked for a second time. To ask for it again, before an exam for example, add `again` at the end: `from Mon | lesson | a2-went | Say where you went | again`.

## What makes a good week

- Keep it small: flashcards every day if there is time for them, one or two things that come back, and one or two lessons and texts in all, never more. If a week of the outline has more in it, choose what matters most and name the rest after the block. Students have homework as well.
- Go by the time the teacher gives, and count the flashcards in it: about 5 minutes a day at the pace called **Light** in the app, and about 15 at **Steady**. Ten right answers take a few minutes more, and so does a lesson or a text. When the time is for the whole week, or students can't practise every day, put the flashcards on two or three days instead of every day. After the block, tell the teacher which pace you counted on.
- Put a lesson on the day of the class that teaches it, or the day after. Put a text a day or two later.
- When the class is on a Saturday or Sunday, write its lesson in that week and once more in the next, `from Mon` and without `again`. A new week starts on Monday, and what wasn't finished then leaves the student's list. The second line brings it back for those who still have it to do, and nobody else sees it, so it doesn't count towards the two lessons and texts of that week.
- Bring a tense back in the weeks after it is taught, with fewer days.
- Give an exam week fewer steps, and nothing new. Leave a holiday without steps, but keep the line of its week.
- Texts have their number of words beside them. At A1 and A2, stay under 200.
- If the outline follows a book, go by the grammar and themes of each unit. OuiLearn has nothing tied to a book.
- Some texts are from Québec or about France, and are marked. Prefer those of the place the course is about.

## If a routine comes back with errors

The app gives each error with the number of its line, counted from `OuiLearn-routine:2:` as line 1. Correct those lines, keep the others as they are, and write the whole routine again. When a single week has changed, write only the first line, the `course` line, that week, and `:end`.

## Grammar, and where it is taught

Look here first for a point of grammar in the outline. Each line has the point, what it means, other names for it, its lessons, and its tenses.

### Tenses

- A1 | présent | what happens now, or in general | also: indicatif présent, present tense, verbes en -er, -er verbs, regular verbs, être, avoir, aller, faire, present continuous, present progressive, modal verbs, can, want to, en train de, pouvoir, vouloir, irregular verbs, verbes irréguliers, conjugation, conjugaison, verbes en -ir, -ir verbs, verbes en -re, -re verbs, finir, attendre, prendre, venir, dire | lesson a1-verbs, a1-modals, a1-ir-re-verbs | conjugation Present
- A1 | futur proche et passé récent | going to do, have just done | also: near future, recent past, aller + infinitif, venir de, futur périphrastique | lesson a2-plans | conjugation FuturProche, PasseRecent
- A2 | passé composé | what happened: a finished action | also: past tense, perfect tense, participe passé, past participle, avoir + participe, j'ai fait | lesson a2-weekend | conjugation PasseCompose
- A2 | passé composé avec être | je suis allé: the past of verbs of coming and going | also: past tense with être, être ou avoir, auxiliaire être, verbs of movement, verbes de mouvement, house of être, maison d'être, DR MRS VANDERTRAMP | lesson a2-went | conjugation PasseCompose
- A2 | imparfait | how things were, or what used to happen | also: imperfect, imparfect, imparfet, past tense, was doing, indicatif imparfait | lesson b1-childhood | conjugation Imparfait
- B1 | imparfait ou passé composé | a description or a habit, or a finished action | also: passé composé ou imparfait, imparfait vs passé composé, passé composé vs imparfait, imperfect or perfect, past tenses, temps du passé, temps du récit, telling a story | lesson b1-story | conjugation Imparfait, PasseCompose
- A2 | futur simple | what will happen | also: future tense, simple future, will do, quand + futur | lesson b1-future | conjugation FuturSimple
- B1 | plus-que-parfait | what had already happened | also: pluperfect, past perfect, had done, past before the past | lesson b1-plus-que-parfait | conjugation PlusQueParfait
- B2 | présent de narration | telling a past story in the present | also: narrative present, historic present, historical present, présent historique, telling a story, présent narratif | lesson b2-anecdote | conjugation Present
- B2 | futur antérieur | what will have happened | also: future perfect, will have done, quand + futur antérieur | lesson b2-futur-anterieur | conjugation FuturAnterieur
- B2 | passé simple | the past of novels and history books | also: simple past, past simple, past historic, literary past, literary tenses, temps littéraires, passé antérieur, past anterior | lesson c1-passe-simple | conjugation PasseSimple, PasseAnterieur

### Moods

- A1 | impératif | telling someone what to do | also: imperative, commands, orders, instructions, veuillez | lesson a1-imperative | conjugation Imperatif
- B1 | conditionnel | would, could, should | also: conditionnel présent, conditional, conditionel, polite requests, politeness, politesse, je voudrais, tu devrais | lesson b1-advice | conjugation Conditionnel
- B1 | hypothèse avec si (if sentences) | if I had the time, I would go | also: phrases hypothétiques, hypothetical, si + présent, si + imparfait, si clauses, if clauses, condition, subordonnée de condition, à condition que | lesson b1-if, b2-negotiate | conjugation Imparfait, Conditionnel
- B2 | conditionnel passé | would have, could have, should have | also: past conditional, conditional perfect, regrets, reproches, j'aurais dû, si + plus-que-parfait | lesson b2-regrets | conjugation ConditionnelPasse
- B2 | conditionnel journalistique | reported, but not confirmed | also: information non confirmée, information incertaine, journalistic conditional, news, reportedly, allegedly, rumours, conditionnel de la rumeur | lesson b2-news | conjugation Conditionnel, ConditionnelPasse
- B1 | subjonctif présent | after il faut que, je veux que, and feelings | also: subjunctive, present subjunctive, subjonctive, pour que, avant que, sentiments, infinitif ou subjonctif | lesson b1-subjunctive, b1-feelings | conjugation Subjonctif
- B1 | subjonctif ou indicatif | which one comes after que: doubt, or certainty | also: subjunctive or indicative, subjunctive vs indicative, indicatif ou subjonctif, doute, certitude, opinion, je ne pense pas que, wishes, souhaits | lesson b1-opinion, b2-doubt | conjugation Subjonctif
- B2 | subjonctif passé | glad that you came: the action came first | also: past subjunctive, que j'aie fait, subjunctive | lesson b2-subjunctive-past | conjugation SubjonctifPasse
- C1 | autres emplois du subjonctif | after the best, the only, whatever, and whoever | also: subjunctive, superlatif + subjonctif, subjonctif dans la relative, quoi que, qui que, où que, quel que soit, wherever | lesson c1-subjunctive | conjugation Subjonctif
- C2 | subjonctif littéraire | qu'il fût, eût-il su: old forms still met in books | also: literary subjunctive, imperfect subjunctive, subjonctif imparfait, pluperfect subjunctive, subjonctif plus-que-parfait, conditionnel passé deuxième forme, ne fût-ce que | lesson c2-literary-subjunctive | conjugation SubjonctifImparfait, SubjonctifPlusQueParfait
- B1 | gérondif | en faisant: while doing, by doing | also: gerund, -ing, en + participe présent, present participle, infinitif après une préposition, infinitive after a preposition | lesson b1-gerund
- C1 | constructions participiales (participle clauses) | ayant fini, une fois arrivée: having done | also: participe présent, present participle, past participle, participe passé composé, subordonnée participiale, adjectif verbal, verbal adjective, propositions participiales, participe passé détaché | lesson c1-participles

### Building with verbs

- A1 | expressions avec avoir (expressions with avoir) | age, hunger, and pain: avoir, not être | also: avoir faim, avoir froid, avoir peur, avoir mal, j'ai mal à, j'ai vingt ans, hungry, to be hungry | lesson a1-family, a2-doctor
- A1 | il y a | there is, there are | also: il n'y a pas de, présentatif | lesson a1-home
- A1 | tournures impersonnelles (impersonal il) | il pleut, il est temps de: il means it, not he | also: verbes impersonnels, impersonal verbs, phrase impersonnelle, weather, il fait, il s'agit de, il est + adjectif, force est de, constructions impersonnelles, forme impersonnelle | lesson a1-weather, c1-persuade
- A1 | faire de, jouer à, jouer de | sports, games, and instruments | also: playing sports, playing an instrument, loisirs, hobbies, jouer au, jouer du, faire du | lesson a1-free-time
- A2 | verbes pronominaux (reflexive verbs) | se lever, s'habiller: to do it to oneself | also: verbe pronominal, verbes réfléchis, pronominal verbs, se laver, pronoms réfléchis, reflexive pronouns, réflexif | lesson a2-routine | conjugation Present, PasseCompose
- A2 | savoir ou connaître (savoir or connaître) | to know a fact or a skill, to know a person or a place | also: savoir vs connaître, savoir et connaître, savoir + infinitif, how to, savoir ou pouvoir, je sais que | lesson a2-savoir-connaitre
- A2 | verbes suivis de à ou de (verbs with à or de) | commencer à, essayer de + infinitive | also: verbes à préposition, verbs with prepositions, prepositions, infinitif, oublier de, demander à quelqu'un de, trying to, verbe + infinitif, complément du verbe | lesson a2-verbs-a-de, c1-verb-prepositions
- A2 | il faut et devoir (must and have to) | what you must do, and don't have to do | also: obligation, interdiction, necessity, nécessité, être obligé de, must not | lesson a2-obligation
- B1 | voix passive (passive voice) | it was made, it was done by | also: passif, forme passive, tournure passive, phrase passive, se faire | lesson b2-passive
- B2 | faire + infinitif (faire + infinitive) | to have something done, to make someone do it | also: faire faire, faire causatif, causative faire, tournure factitive, factitif, se faire, laisser + infinitif, having something done | lesson b2-faire-faire
- B2 | accord du participe passé (past participle agreement) | when to add -e or -s: les photos que j'ai prises | also: accord avec avoir, accord avec le COD, agreement with avoir | lesson b2-agreement | conjugation PasseCompose, PlusQueParfait
- C2 | accord du verbe avec le sujet (subject-verb agreement) | la plupart sont, plus d'un a: singular or plural | also: ni ni, une foule de, majorité, nom collectif, collective nouns, c'est ou ce sont, most of, règle d'accord | lesson c2-hard-agreement

### Articles, adjectives, and nouns

- A1 | articles | a, the, some: un, le, du | also: articles définis, articles indéfinis, articles partitifs, definite article, indefinite article, partitive article, partitif, déterminants, déterminant défini, déterminant indéfini, gender, genre des noms, un une des, le la les, du de la des, any, des, masculine and feminine, masculin et féminin, élision, apostrophe | lesson a1-articles, a1-likes
- A1 | pluriel des noms (plural nouns) | more than one: -s, -x, and -aux | also: plurals, le pluriel, plural of nouns, singular and plural, singulier et pluriel, irregular plurals, pluriels irréguliers, des yeux, pluriel en -aux, pluriel en -x | lesson a1-plurals
- A1 | nombres (numbers) | counting, prices, fractions, and first, second, third | also: chiffres, nombres cardinaux, nombres ordinaux, cardinal numbers, ordinal numbers, déterminants numéraux, adjectifs numéraux, compter, percentages, pourcentages | lesson a1-counting, a1-numbers, b1-numbers
- A1 | articles contractés (contracted articles) | au, aux, du, des | also: contractions, déterminants contractés, à + le, de + le, au aux du des | lesson a1-au-du
- A1 | expressions de quantité (quantities with de) | beaucoup de, un kilo de | also: quantity, adverbes de quantité, un peu de, trop de, how much, how many, partitif, déterminants quantitatifs | lesson a1-market
- C2 | absence d'article (no article) | avec plaisir, sans bruit, par jour | also: nom sans article, omission de l'article, article zéro, zero article, absence de déterminant, without an article, apposition, avec sans article, avec + nom, sans + nom, par + nom, en + nom | lesson c2-no-article
- A1 | adjectifs (adjectives) | how they agree and where they go | also: accord des adjectifs, place des adjectifs, adjective agreement, adjective position, adjectifs qualificatifs, féminin, feminine, pluriel, plural, colours, couleurs, bel nouvel vieil, masculin, masculine | lesson a1-adjectives, c1-adjective-place
- A2 | adverbes (adverbs) | well, badly, slowly: how they're made and where they go | also: adverbes en -ment, adverbes de manière, adverbs of manner, -ly, bien, mal, vite, lentement, place de l'adverbe, adverb position, bon ou bien, très ou beaucoup, formation des adverbes | lesson a2-adverbs
- B1 | adjectifs et pronoms indéfinis (some, several, each, none) | quelques, plusieurs, chaque, chacun, aucun | also: déterminants indéfinis, indefinite pronouns, indefinite adjectives, indefinites, quelqu'un, quelque chose de, certains, ni ni, neither nor, every, somebody, something | lesson b1-indefinites
- A1 | adjectifs possessifs (possessive adjectives) | my, your, his, her | also: déterminants possessifs, possessives, mon ma mes, son sa ses, notre nos, leur leurs, possession, à moi | lesson a2-possessives
- A1 | adjectifs démonstratifs (demonstrative adjectives) | this, that, these, those: ce, cette | also: déterminants démonstratifs, demonstratives, ce cet cette ces, ce livre-ci, ce livre-là, ces ou ses | lesson a1-ce-cette
- A2 | tout, toute, tous, toutes | all, every, everything, everyone | also: tout le monde, tout le, tous les jours, toute la journée, everybody, whole, the whole, every day, all day, déterminant indéfini tout, pronom tout | lesson a2-tout
- A2 | comparatif et superlatif (comparative and superlative) | bigger, better, the best | also: comparaison, comparing, plus que, moins que, aussi que, meilleur, mieux, the most, comparison, bon ou bien, more than, less than | lesson a2-compare
- B2 | nominalisation | nouns in place of verbs: la fermeture | also: nominalization, nominaliser, verb to noun, du verbe au nom, forme nominale, phrase nominale, formal style, style soutenu, headlines, suffixes | lesson c1-nominal

### Pronouns

- A1 | tu ou vous (tu or vous) | the two words for you | also: tu vs vous, tutoiement, vouvoiement, tutoyer, vouvoyer, formal and informal, formal you | lesson a1-greetings
- A1 | pronoms toniques (stressed pronouns) | moi, toi, lui, eux: with me, me too | also: moi toi lui eux, disjunctive pronouns, pronoms disjoints, formes disjointes, emphatic pronouns, moi aussi, moi non plus, me neither, avec moi, chez moi, personal pronouns, pronoms personnels | lesson a1-moi-toi
- A2 | c'est ou il est (c'est or il est) | it is, he is, she is | also: c'est vs il est, ce sont, elle est, présentatif, c'est un, il est + profession | lesson b1-cest-il-est
- A2 | pronoms COD (direct object pronouns) | le, la, les: him, her, it, them | also: complément d'objet direct, complément direct, pronoms compléments, le la les, me te nous vous, personal pronouns, pronoms personnels | lesson a2-object-pronouns
- A2 | pronoms COI (indirect object pronouns) | lui, leur: to him, to her, to them | also: complément d'objet indirect, complément indirect, pronoms compléments, lui leur, verbs with à, personal pronouns, pronoms personnels | lesson a2-phone
- A2 | pronoms relatifs qui, que, où (relative pronouns) | who, that, where: qui, que, où | also: qui que, propositions relatives, subordonnée relative, relative clauses, ce qui, ce que, which, whom | lesson a2-relatives
- A2 | pronoms y et en (y and en) | there, some, of it | also: pronoms adverbiaux, j'y vais, j'en ai, some of them, il y en a | lesson b1-y-en
- B1 | ordre des pronoms (pronoun order) | two pronouns together: je te le donne | also: double pronoms, doubles pronoms, double object pronouns, place des pronoms, je le lui, object pronouns, double pronouns, order of pronouns | lesson b1-pronoun-order
- B1 | pronoms relatifs dont, lequel (dont and lequel) | whose, of which, on which | also: pronoms relatifs composés, relative pronouns, auquel, duquel, laquelle, avec qui, ce dont | lesson b2-dont-lequel
- B1 | lequel et celui (which one, this one) | lequel, celui-ci, celle de, ceux qui | also: pronoms démonstratifs, demonstrative pronouns, pronoms interrogatifs, interrogative pronouns, laquelle, lesquels, celle-là, celui de, celui qui, the one, that one | lesson b1-lequel-celui
- B1 | pronoms possessifs (possessive pronouns) | mine, yours, theirs: le mien, le vôtre | also: la mienne, le tien, le nôtre, le leur | lesson c1-possessive-pronouns

### Building sentences

- A1 | interrogation (questions) | est-ce que, où, quand, combien | also: poser une question, asking questions, question words, mots interrogatifs, qu'est-ce que, quel, phrase interrogative, inversion, who, what, when, where, why, how, qui, quoi, pourquoi, comment | lesson a1-questions
- A2 | négation (negation) | not, never, nothing, nobody, no longer | also: ne pas, ne jamais, ne rien, ne personne, ne plus, ne que, restriction, negative sentences, phrase négative, only, pas de, négatif | lesson a2-negation
- B1 | interrogation indirecte (indirect questions) | I wonder if, I don't know what | also: questions indirectes, discours indirect, asking politely, demander si, je voudrais savoir, ce que, ce qui | lesson b1-indirect-questions
- B1 | discours indirect (reported speech) | he said that: il a dit que | also: discours rapporté, indirect speech, style indirect, concordance des temps, sequence of tenses, reporting verbs, verbes introducteurs, direct speech, discours direct | lesson b2-reported, c1-reporting-verbs | conjugation Imparfait, PlusQueParfait, Conditionnel
- C2 | style indirect libre (free indirect speech) | a character's thoughts inside the story | also: discours indirect libre, free indirect style, free indirect discourse, pensées d'un personnage, narration, narrateur, Flaubert, futur historique, imparfait narratif, discours rapporté | lesson c2-free-indirect | conjugation Imparfait, Conditionnel
- B2 | mise en relief (adding emphasis) | it's you who, what I like is | also: emphase, cleft sentences, phrase emphatique, phrase clivée, dislocation, c'est qui, c'est que, ce qui c'est, mise en évidence | lesson c1-emphasis
- B2 | particule interrogative -tu (Québec questions with -tu) | tu viens-tu: are you coming, in casual speech | also: tu interrogatif, c'est-tu, Quebec French, français québécois, spoken Québec French | lesson b2-quebec-speech
- C2 | inversion du sujet (subject after the verb) | peut-être viendra-t-il: perhaps he will come | also: stylistic inversion, inversion complexe, sans doute, à peine, ainsi, word order | lesson c2-inversion
- C2 | ne seul et ne explétif (ne without pas) | a formal ne that means not, or adds nothing | also: expletive ne, ne littéraire, literary ne, ne sans pas, negation, négation, avant que ne, ne guère | lesson c2-literary-ne

### Time and place

- A1 | prépositions devant les pays (in or to a country) | en France, au Canada, à Paris | also: countries, cities, villes, en au aux, noms de pays, aller en | lesson a1-introduce
- A1 | l'heure (telling the time) | half past, quarter to: et demie, moins le quart | also: quelle heure est-il, what time is it, clock, hours, minutes, heures, 24-hour clock, midi, minuit | lesson a1-time, a2-times-dates
- A1 | jours, mois et dates (days, months, and dates) | lundi, en mai, le 3 mai | also: la date, jours de la semaine, days of the week, mois de l'année, seasons, saisons, years, années, lundi ou le lundi | lesson a1-days
- A1 | prépositions de lieu (prepositions of place) | next to, opposite, in, on, under | also: directions, où, where things are, à côté de, en face de, près de, dans, sur, sous | lesson a1-directions
- A2 | depuis, il y a, pendant (for, since, and ago) | how long, how long ago, how soon | also: expression de la durée, duration, depuis combien de temps, prépositions de temps, ça fait que, en ou dans, marqueurs de temps, time expressions | lesson a2-how-long

### Linking ideas

- B1 | cause et conséquence (cause and result) | because, so, that's why | also: expression de la cause, expression de la conséquence, parce que, puisque, comme, car, grâce à, à cause de, donc, therefore, relations logiques | lesson b2-cause, c1-cause-shades
- B2 | connecteurs logiques (linking words) | first, however, therefore, indeed | also: connectors, linking phrases, mots de liaison, marqueurs de relation, organisateurs textuels, articulateurs, en effet, d'ailleurs, cependant, argument, conjunctions, conjonctions | lesson b2-debate, c1-connectors
- C1 | subordonnées de temps (time clauses) | before, after, until, as long as | also: expression du temps, avant que, après que, jusqu'à ce que, en attendant que, tant que, à mesure que, dès que, d'ici à ce que, sitôt, when, while, as soon as, subordonnée temporelle, complément de temps | lesson c1-time-clauses | conjugation Subjonctif
- B2 | expression du but (purpose) | in order to, so that: pour, afin de | also: pour + infinitif, pour que, afin que, de peur que, complément de but | lesson b2-purpose | conjugation Subjonctif
- B2 | concession (although and even if) | bien que, même si, malgré, quand même | also: opposition, expression de la concession, despite, in spite of, even though, avoir beau, quoique, quand bien même | lesson b2-concession, c2-nuance | conjugation Subjonctif

### Sounds

- A1 | lettres muettes (silent letters) | what you write but don't say: petit, deux | also: pronunciation, prononciation, consonnes finales, final consonants, e muet, silent e, h muet, silent h, how to pronounce | lesson a1-silent-letters
- A1 | voyelles nasales (nasal vowels) | on, an, in: bon, blanc, vin | also: pronunciation, prononciation, nasals, son on, son an, son in, u ou ou, accent québécois | lesson a1-nasal-vowels
- A2 | liaison | les amis, ils ont: joining two words | also: liaisons, linking words together, pronunciation, prononciation, h aspiré, aspirated h, enchaînement | lesson a2-liaison

## Tenses, for `conjugation`

- `Present` | présent | present
- `PasseCompose` | passé composé | past, a finished action
- `Imparfait` | imparfait | past, a description or a habit
- `FuturProche` | futur proche | near future
- `FuturSimple` | futur simple | future
- `PlusQueParfait` | plus-que-parfait | had done
- `Conditionnel` | conditionnel | would do
- `ConditionnelPasse` | conditionnel passé | would have done
- `FuturAnterieur` | futur antérieur | will have done
- `Subjonctif` | subjonctif | subjunctive
- `SubjonctifPasse` | subjonctif passé | past subjunctive
- `Imperatif` | impératif | orders and advice
- `PasseRecent` | passé récent | have just done
- `PasseSimple` | passé simple | past, in written stories
- `PasseAnterieur` | passé antérieur | had done, in written stories
- `SubjonctifImparfait` | subjonctif imparfait | imperfect subjunctive, in literary writing
- `SubjonctifPlusQueParfait` | subjonctif plus-que-parfait | pluperfect subjunctive, in literary writing

## Groups of small words, for `small words`

Each has the level it starts at.

- `countries-in` | A1 | En or au | In or to a country: en Italie, au Sénégal
- `countries-from` | A1 | From a country | D’Italie, du Sénégal, des États-Unis
- `du-de` | A1 | Du or de | Some, no, and a lot of: du pain, pas de pain
- `me-te-se` | A1 | Me, te, se | Reflexive verbs: je me lève, lève-toi
- `ce-cet` | A1 | Ce, cet, cette | This, that, and it’s: cet arbre, c’est, ça, celui-ci
- `quel` | A1 | Quel, quelle | Which and what: quelle heure, quels livres
- `le-lui` | A2 | Le or lui | Him, her, it, and them: je le vois, je lui parle
- `y-en` | A2 | Y or en | There, and some of it: j’y vais, j’en veux
- `a-de` | A2 | À or de | Between two verbs: apprendre à nager, décider de partir
- `qui-que` | A2 | Qui or que | Who, that, where, and whose: qui, que, où, dont
- `order` | A2 | Order of pronouns | Je le lui donne, donne-le-moi
- `bon-bien` | A2 | Bon or bien | Good, well, better: un bon film, il joue mieux
- `tout` | A2 | Tout, tous, toutes | All, every, and everything: toute la nuit, tous les jours
- `dans-en` | A2 | Dans or en | Time, places, and transport: dans une heure, en ville
- `lequel` | B1 | Lequel | Which one: lequel, avec laquelle, auquel, duquel
- `ce-qui` | B1 | Ce qui or ce que | What, inside a sentence: dis-moi ce que tu veux

## Groups of tenses to tell apart, for `which tense`

Each has the level it starts at.

- `passe-recent` | A1 | Passé récent, présent, futur proche | *je viens de manger* (I’ve just eaten)
- `imparfait-passe-compose` | A2 | Imparfait or passé composé | *il dormait, elle est entrée* (he was asleep, she came in)
- `depuis` | A2 | Depuis | *je vis ici depuis un an* (I’ve lived here for a year)
- `etre-avoir` | A2 | Être or avoir | *elle a sorti le chien* (she took the dog out)
- `plus-que-parfait` | B1 | Plus-que-parfait | *elle était déjà partie* (she’d already left)
- `passe-simple` | B2 | Passé simple | *elle ouvrit la porte* (she opened the door)
- `futur-proche-simple` | A2 | Futur proche or futur simple | *je vais partir, je partirai* (I’m going to leave, I’ll leave)
- `quand-futur` | B1 | Quand and the future | *quand tu arriveras* (when you get here)
- `futur-conditionnel` | B1 | Futur or conditionnel | *il a dit qu’il viendrait* (he said he’d come)
- `futur-anterieur` | B2 | Futur antérieur | *quand j’aurai fini* (when I’ve finished)
- `si` | B1 | Sentences with si | *si j’avais le temps* (if I had the time)
- `conditionnel-passe` | B2 | Conditionnel passé | *j’aurais dû venir* (I should have come)
- `subjonctif-indicatif` | B1 | Subjonctif or indicatif | *je veux qu’il vienne* (I want him to come)
- `subjonctif-infinitif` | B1 | Subjonctif or infinitif | *avant de partir* (before leaving)
- `subjonctif-sens` | B2 | When the meaning changes | *quelqu’un qui sache* (someone who’d know)
- `subjonctif-passe` | B2 | Subjonctif passé | *content qu’il soit venu* (glad he came)

## Topics, for `topic`

- `people` | Introducing yourself and others | Names, age, family, looks, and personality.
- `countries` | Countries and nationalities | Countries, continents, nationalities, and « en », « au », or « aux ».
- `places` | Places in France and Québec | Cities, regions, rivers, and landmarks, with « à », « en », « dans », or « sur ».
- `everyday-quebec` | Everyday words in Québec | Work, shops, meals, the house, and the winter, in the words people use in Québec.
- `daily` | Daily life and routine | The time of day, the week, getting up, chores, and habits.
- `dates` | Dates, numbers, and measures | Months, years, counting, amounts, weights, and sizes.
- `colours` | Colours and shapes | Colours, light and dark shades, shapes, and sizes.
- `town` | In town and finding the way | Places in town, asking the way, and following directions.
- `shopping` | Shopping and services | Shops, sizes, paying and returns, clothes, the post office, and repairs.
- `weather` | Weather and seasons | The forecast, rain and sun, heat and cold, and the four seasons.
- `leisure` | Sport and free time | Sports, games, hobbies, going out, and holidays.
- `work` | Work and careers | Jobs, the office, meetings, contracts, and job hunting.
- `health` | Health and medicine | The body, symptoms and illnesses, seeing a doctor, the pharmacy, and the hospital.
- `travel` | Travel and transport | Trains, planes, hotels, directions, and getting around.
- `food` | Food and cooking | Meals, shopping for food, recipes, and restaurants.
- `housing` | Home and housing | Renting, moving, rooms, and fixing things at home.
- `money` | Money and banking | Bank accounts, payments, loans, budgets, and taxes.
- `law` | Law and paperwork | Paperwork, rights, crime, the courts, and official procedures.
- `tech` | Technology and the internet | Phones, computers, apps, accounts, and online life.
- `environment` | Nature and the environment | Climate, pollution, recycling, and the natural world.
- `animals` | Animals | Pets, farm animals, wild animals, birds, and insects.
- `politics` | Politics and institutions | Elections, parliaments, and government in France, Québec, and Canada, and the words of political debate.
- `emotions` | Feelings and relationships | Moods, emotions, friendship, love, and conflict.
- `education` | School and studies | School, university, exams, and learning.
- `slang` | Slang and modern expressions | Casual French heard among friends today, in France and Québec, with a note on how casual or edgy each one is.
- `texting` | Texting and online life | Abbreviations, texting shortcuts, short forms like resto and RDV, and words for apps and social media.
- `news` | In the news | Words that keep coming up in the news: the economy, work, health, migration, climate, and technology.
- `culture` | Arts and culture | Books, theatre, film, music, museums, and the words for talking about a story or a poem.

## Lessons, for `lesson`

Each has its title and what it teaches. A lesson can hold more than its line says.

### A1 lessons

- `a1-greetings` | Say hello and goodbye | Greet people and take your leave politely.
- `a1-introduce` | Introduce yourself | Say your name, where you're from, and where you live.
- `a1-understand` | When you don't understand | Ask people to repeat, slow down, spell, or explain a word.
- `a1-counting` | Count to sixty | Count to sixty and say how many there are.
- `a1-silent-letters` | Letters you don't say | Look at a word and know which letters to leave out.
- `a1-articles` | A, the, and some | Choose between un, le, and du in front of a noun.
- `a1-cafe` | Order at a café | Order a drink and something to eat, then pay.
- `a1-verbs` | Essential verbs in the présent | Conjugate être, avoir, aller, faire, and regular -er verbs in the présent (present tense).
- `a1-likes` | Say what you like | Talk about what you like, love, and can't stand.
- `a1-modals` | Can, want, must | Say what you can do, want to do, and have to do.
- `a1-family` | Talk about your family | Say who is in your family and how old they are.
- `a1-questions` | Ask questions | Ask yes or no questions, and questions with où, quand, comment, combien, and pourquoi.
- `a1-numbers` | Numbers and prices | Ask how much something costs and understand the answer.
- `a1-nasal-vowels` | Say on, an, in, and u | Tell « bon » from « bonne », « cinq » from « cent », and « tu » from « tout ».
- `a1-time` | Ask the time | Ask what time it is and say when things happen.
- `a1-ir-re-verbs` | More verbs in the présent | Conjugate finir, attendre, prendre, venir, and dire in the présent (present tense).
- `a1-adjectives` | Adjectives: agreement and place | Make an adjective agree with its noun and put it in the right place.
- `a1-days` | Days and plans | Name the days and arrange when to meet.
- `a1-weather` | Talk about the weather | Say what the weather is like and react to it.
- `a1-plurals` | One cake, two cakes: the plural | Talk about several things, and hear when there is more than one.
- `a1-au-du` | Au, du, aux | Join à and de with le and les: au cinéma, du bureau, aux États-Unis.
- `a1-directions` | Find your way | Ask where a place is and follow simple directions.
- `a1-home` | Describe your home | Say where you live and what's in your home.
- `a1-ce-cette` | This, that, these, those | Point to things and people with ce, cet, cette, and ces.
- `a1-market` | Shop at the market | Ask for a kilo of tomatoes or a bottle of water, and pay.
- `a1-moi-toi` | Moi, toi, lui, eux | Say with me, at your place, me too, and it's him.
- `a2-possessives` | Say whose it is | Say my, your, his, her, our, and their, and tell ces from ses.
- `a1-free-time` | Talk about your free time | Say what you do in your free time and how often.
- `a2-plans` | Talk about your plans | Say what you're going to do, with aller and an infinitive.
- `a1-imperative` | Tell someone what to do | Tell someone what to do, and what not to do.
- `a1-messages` | Send short messages | Write short texts to say you're late and to fix a time and a place.

### A2 lessons

- `a2-weekend` | Tell what you did | Talk about your weekend and what happened.
- `a2-went` | Say where you went | Talk about going, arriving, leaving, and coming back.
- `a2-routine` | Describe your day | Talk about your daily routine, from waking up to going to bed.
- `a2-restaurant` | Eat at a restaurant | Book a table, order a meal, and ask for what you need.
- `a2-liaison` | Link your words: the liaison | Know when a silent letter comes back, and when it never does.
- `a2-object-pronouns` | Use le, la, and les | Avoid repeating a noun with le, la, les, me, te, nous, and vous.
- `a2-clothes` | Buy clothes | Ask for a size, try things on, and say what fits.
- `a2-savoir-connaitre` | Say you know: savoir or connaître | Say what you know, who you know, and what you can do.
- `a2-phone` | Make a phone call | Call someone, ask for a person, and leave a message.
- `a2-negation` | Say never, nothing, nobody | Say never, nothing, nobody, no longer, and only.
- `a2-times-dates` | Read timetables and write dates | Read times and dates on timetables, signs, and forms, and write them the French way.
- `a2-tout` | All, every, everything | Say every day, all day, everyone, and everything.
- `a2-train` | Take the train | Buy a ticket and find your train.
- `a2-how-long` | How long: depuis, il y a, pendant, en, dans | Say how long something has lasted, how long ago it happened, and when it will happen.
- `a2-doctor` | See a doctor | Say what hurts and understand simple advice.
- `a2-compare` | Compare things | Say what is bigger, better, or the best.
- `a2-adverbs` | Say how: bien, vite, lentement | Say how you do something, and put these words in the right place.
- `a2-describe-people` | Describe someone | Say what someone looks like and what they're like.
- `b1-childhood` | Describe your childhood | Say how things used to be and what you often did.
- `a2-hotel` | Check in at a hotel | Book a room, check in, and ask about what's included.
- `a2-obligation` | Must, have to, don't have to | Say what you must do, what you mustn't do, and what you don't have to do.
- `a2-verbs-a-de` | Start to, try to: verbs with à or de | Say what you start, try, or forget to do, and what you ask others to do.
- `a2-celebrations` | Wishes and holidays | Wish people well for birthdays and holidays, and talk about how you celebrate.
- `b1-future` | Talk about the future | Make predictions and promises.
- `a2-invite` | Invite, accept, decline | Suggest an outing and answer an invitation.
- `b1-y-en` | Use y and en | Avoid repeating yourself with the pronouns y and en.
- `a2-housing` | Rent a flat | Ask about a flat to rent, the rent, and what it includes.
- `a2-relatives` | Link ideas with qui, que, and où | Describe people, things, and places with qui, que, and où.
- `b1-cest-il-est` | C'est or il est? | Choose between c'est and il est, elle est, ils sont.
- `a2-work-studies` | Talk about work and studies | Say what you do, where you work or study, and your hours.

### B1 lessons

- `b1-story` | Tell a story | Say what was going on and what happened.
- `b1-errands` | The bank, the post office, and paperwork | Open an account, send a parcel, and get through an appointment with a form.
- `b1-plus-que-parfait` | What had already happened | Say what happened before another moment in the past.
- `b1-recommend` | Recommend a film, a book, or a series | Say what a film, a book, or a series is about and whether it's worth it, without giving away the end.
- `b1-subjunctive` | First steps with the subjonctif | Use the subjonctif (subjunctive) after il faut que, je veux que, pour que, and avant que.
- `b1-opinion` | Give your opinion | Say what you think and ask others for their view.
- `b1-agree` | Agree and disagree | Agree, disagree, and partly agree without sounding rude.
- `b1-advice` | Give advice | Suggest what someone should do.
- `b1-coup` | Expressions with « coup » | Use the everyday « coup de… » expressions that French speakers reach for all the time.
- `b1-complain` | Make a complaint | Explain a problem firmly and politely and ask for a solution.
- `b1-indefinites` | Some, several, each, none | Talk about a few, several, each one, or none at all.
- `b1-feelings` | Express feelings | Say how you feel about something and why.
- `b1-if` | If I were… | Talk about imaginary situations with si + imparfait (past, as in 'if I had').
- `b2-cause` | Cause and consequence | Explain why things happen and what follows.
- `b1-interview` | Job interview | Present your experience and strengths in an interview.
- `b1-gerund` | Say how and while | Use en with an -ant form to say while, by, and how.
- `b2-casual` | Speak casually | Understand and use relaxed everyday spoken French.
- `b1-quebec` | Chat with Quebecers | Understand and use common Québec everyday expressions.
- `b1-pronoun-order` | Put two pronouns together | Use two pronouns together, as in je le lui donne and je t'en parle.
- `b2-sound-native` | Sound like a native | Drop the textbook phrasing and use the set phrases people actually say.
- `b2-passive` | Use the passive | Use the passive, and the everyday ways French avoids it.
- `b1-travel-trouble` | Sort out travel problems | Explain a delay, a cancellation, or lost luggage, and ask for a new ticket or a refund.
- `b1-lequel-celui` | Which one? This one | Ask which one, and answer without repeating the noun.
- `b1-email` | Write a polite email | Open, structure, and close a formal email.
- `c1-possessive-pronouns` | Say mine and yours in a debate | Compare views and things with le mien, le vôtre, and celui de.
- `b2-react` | React to news | React naturally to good, bad, and surprising news.
- `b2-dont-lequel` | Use dont and lequel | Link ideas with dont, lequel, and its forms.
- `b1-numbers` | Talk about amounts and figures | Say big numbers, rough amounts, fractions, and percentages, and write them the French way.
- `b1-indirect-questions` | Asking indirectly | Ask questions politely with je voudrais savoir, tu sais, and je me demande, and report what you don't know.
- `b2-reported` | Report what someone said | Pass on what someone told you, and change the tenses to fit.
- `b1-proverbs` | Proverbs in conversation | Recognise common proverbs, even half said, and use one at the right moment.

### B2 lessons

- `b2-regrets` | Regrets and reproaches | Talk about what you should have done or could have done.
- `c1-idioms` | Everyday idioms | Understand and use idioms that native speakers use daily.
- `b2-doubt` | Wishes, doubts, and necessity | Use the subjonctif (subjunctive) after wanting, doubting, and needing.
- `b2-debate` | Build an argument | Put your points in order and answer the other side.
- `b2-subjunctive-past` | The subjonctif passé | Use the subjonctif passé (past subjunctive) for something already done, after feelings, doubts, and bien que.
- `b2-hedge` | Soften what you say | Hedge, soften, and avoid sounding blunt.
- `b2-concession` | Concede a point | Admit one thing, then say what is true all the same.
- `b2-mood-idioms` | Moods and feelings | Say how you feel with the right verb, and with the right strength.
- `c1-emphasis` | Add emphasis | Highlight what matters with cleft sentences and dislocation.
- `b2-anecdote` | Tell an anecdote | Tell a short, lively story that keeps people listening.
- `b2-purpose` | Saying why: purpose | Say what you do something for, with pour, afin de, de peur de, de façon à, and en vue de.
- `b2-love-quarrels` | Love, friends, and quarrels | Talk about falling in love, falling out, and making up, with the right preposition and pronoun.
- `b2-agreement` | Past participle agreement with avoir | Make a participle agree when its direct object comes before avoir.
- `b2-meetings` | Take part in a meeting | Open a work meeting, follow it, and have your say.
- `b2-futur-anterieur` | Say what will have happened | Say what will be done by a point in the future, and guess about the past.
- `b2-negotiate` | Negotiate | Make offers, set conditions, and reach a compromise.
- `b2-work-money-idioms` | Work, study, and money idioms | Say that you're busy, broke, or good at something, in words that suit the listener.
- `b2-faire-faire` | Have something done | Say you have something done, or make someone do something.
- `b2-news` | Follow and discuss the news | Understand how the news reports facts, rumours, and sources, and talk about it.
- `c1-nominal` | Write in a formal style | Turn verbs into nouns for concise, formal writing.
- `b2-animal-idioms` | Animal idioms | Understand and use the animal idioms French speakers use in everyday conversation.
- `b2-formal-letter` | Write a cover letter and a formal letter | Open, structure, and close a formal letter, such as a job application.
- `b2-food-idioms` | Food and drink idioms | Use food idioms about work, prices, and fuss, and keep the small words that never change.
- `b2-quebec-speech` | Understand spoken Québec French | Follow casual Québec conversation, with là, pis, faque, and everyday casual words.
- `c1-passe-simple` | Read literary tenses | Recognise the tenses of novels and other written stories.
- `b2-body-idioms` | Body idioms | Use everyday body idioms, and choose between « la tête » and « ma tête ».

### C1 lessons

- `c1-register` | Switch registers | Say the same thing formally, neutrally, and casually.
- `c1-connectors` | Advanced connectors | Link complex ideas with precise, formal connectors.
- `c1-subjunctive` | Subtle uses of the subjonctif | Use the subjonctif (subjunctive) after superlatives, concessive pronouns, and relative clauses.
- `b2-character-idioms` | Looks and character | Describe what someone is like, and know which idioms are compliments.
- `c1-persuade` | Persuade | Win people over with formal persuasive language.
- `c1-cause-shades` | Shades of cause | Say why, and show what you think of the reason.
- `c1-essay` | Write an argued essay | Set out a question, argue both sides, and reach a nuanced conclusion in formal French.
- `c1-reporting-verbs` | Report what people say, precisely | Choose the reporting verb that shows what you think of a claim: affirmer, prétendre, soutenir, nier, reconnaître.
- `c1-synthesis` | Write a synthesis of two texts | Bring two texts together in one neutral summary, as the DALF C1 exam asks.
- `c1-slang` | Understand slang and verlan | Follow conversations full of slang, verlan, and youth language.
- `c1-adjective-place` | Adjectives that change meaning | Put an adjective before or after the noun, depending on what you mean.
- `c1-participles` | Participle clauses | Write compact sentences with participles: ayant fini, une fois arrivée, le repas terminé.
- `c1-presentation` | Give a presentation | Structure a talk and guide the audience through it.
- `c1-number-idioms` | Numbers that don't count | Recognise the numbers French uses for a little, a lot, and never.
- `c1-verb-prepositions` | One verb, two prepositions | Choose between à and de when the choice changes the verb's meaning.
- `c1-feedback` | Give tactful criticism | Give critical feedback without offending.
- `c1-collocations` | Words that go together | Pick the verb or the adverb a French reader expects.
- `c1-adverb-phrases` | Say exactly how | Choose the phrase that says how something was done, when it was noticed, or how sure you are.
- `c1-time-clauses` | Before, after, and as long as | Say how two events follow each other or overlap, with the right mood.
- `c1-official-language` | Read official letters | Understand and answer letters from administrations, landlords, and companies.
- `b2-weather-colour-idioms` | Weather, nature, and colour idioms | Use colours, water, and fire to talk about moods, plans, and risks.
- `c1-english-words` | English words in French | Know which English words are used in France, which in Québec, and which aren't really English.
- `c1-irony` | Irony and understatement | Recognise what people mean when they don't say it.
- `c1-news-idioms` | Idioms in the news | Follow the battle images of French news, and hear when one takes sides.

### C2 lessons

- `c2-nuance` | Argue with nuance | Concede, qualify, and conclude like a careful writer: force est de constater, il n'en demeure pas moins, quand bien même.
- `c2-inversion` | Stylistic inversion | Put the subject after the verb where careful French expects it: after peut-être, sans doute, à peine, and aussi, after a quotation, and in relative clauses.
- `c2-press` | Read the press | Decode headlines, the names that stand for institutions, and the ways the press avoids repeating itself.
- `c2-hard-agreement` | Difficult agreements | Make the verb agree when grammar and meaning pull in different directions.
- `c2-precise-words` | Choose the precise word | Tell apart words that look alike, and avoid saying the same thing twice.
- `c2-literary-ne` | Ne on its own | Use ne without pas where careful French allows it, and recognise the ne that negates nothing.
- `c2-figures` | Use figures of speech | Recognise and use euphemism, hyperbole, litotes, and oxymoron.
- `c2-speech` | Give a speech | Open, pace, and end a speech for a wedding, a prize, or a farewell.
- `c2-famous-lines` | Catch famous lines | Recognise the quotations French speakers drop into conversation and headlines, and the twists they give them.
- `c2-no-article` | When French drops the article | Leave the article out, and hear what changes when it's there.
- `c2-one-phrase-words` | Words that live in one phrase | Recognise old words that survive in set phrases, and use those phrases in the right register.
- `c2-free-indirect` | Free indirect speech | Hear a character's thoughts inside the narration, and read the tenses historians and novelists play with.
- `c2-older-french` | Read older French | Read texts from the 16th to the 18th century: old spellings, old words, and old negations.
- `c2-literary-subjunctive` | The literary subjonctif | Understand the subjonctif imparfait (imperfect subjunctive) and plus-que-parfait on their own: eût-il su, fût-ce, dût-il, qui l'eût cru.
- `c2-legal` | Read a contract and the law | Understand the set phrases of contracts, terms and conditions, and legal texts.

## Texts, for `text`

Each has its title, its author, and its number of words. Some name the topics they go with. “Retold” means a story told again in easier French.

### A1 texts

- `texto-de-montreal` | Un texto de Montréal | OuiLearn | 60 | Québec | goes with weather, texting, leisure
- `mot-sur-le-frigo` | Un mot sur le frigo | OuiLearn | 60 | France | goes with daily, food
- `petites-annonces` | Petites annonces | OuiLearn | 60 | France | goes with shopping, housing
- `grenouille-boeuf-simple` | La grenouille et le bœuf | Jean de La Fontaine, retold | 80 | goes with animals
- `laitiere-simple` | La laitière et le pot au lait | Jean de La Fontaine, retold | 80 | goes with money, animals
- `corbeau-renard-simple` | Le corbeau et le renard | Jean de La Fontaine, retold | 90 | goes with animals, food
- `loup-cigogne-simple` | Le loup et la cigogne | Jean de La Fontaine, retold | 90 | goes with animals, health
- `chien-fromage-simple` | Le chien et le fromage | Marie de France, retold | 90 | goes with animals, food
- `cigale-fourmi-simple` | La cigale et la fourmi | Jean de La Fontaine, retold | 90 | goes with animals, weather
- `soleil-mariage-simple` | Le soleil veut se marier | Marie de France, retold | 90 | goes with weather
- `lion-rat-simple` | Le lion et le rat | Jean de La Fontaine, retold | 100 | goes with animals
- `poule-oeufs-or-simple` | La poule aux œufs d'or | Jean de La Fontaine, retold | 100 | goes with animals, money
- `renard-bouc-simple` | Le renard et le bouc | Jean de La Fontaine, retold | 110 | goes with animals
- `culture-chalet` | Une fin de semaine au chalet | OuiLearn | 110 | Québec | about culture | goes with leisure, housing
- `culture-boulangerie` | Dimanche à la boulangerie | OuiLearn | 110 | France | about culture | goes with food, shopping
- `ardoise-du-cafe` | Le menu du Café de la Gare | OuiLearn | 110 | France | goes with food
- `culture-galette` | La galette des rois | OuiLearn | 110 | France | about culture | goes with food, people
- `culture-depanneur` | Le dépanneur | OuiLearn | 110 | Québec | about culture | goes with shopping, food
- `poupee-cire-simple` | La poupée de cire | Comtesse de Ségur, retold | 110 | goes with weather
- `semaine-centre-sportif` | La semaine au centre sportif | OuiLearn | 120 | France | goes with leisure
- `culture-halloween` | Un gros fantôme | OuiLearn | 120 | Québec | about culture | goes with dates, weather
- `chemin-de-la-maison` | Pour venir chez nous | OuiLearn | 120 | Québec | goes with town
- `culture-muguet` | Un brin de muguet | OuiLearn | 120 | France | about culture | goes with dates, people
- `culture-bottes` | On enlève ses bottes | OuiLearn | 130 | Québec | about culture | goes with weather, housing
- `un-chat-quatre-noms` | Un chat, quatre noms | OuiLearn | 190 | France | goes with animals, food
- `ou-est-le-gateau` | Où est le gâteau ? | OuiLearn | 230 | Québec | goes with food, people

### A2 texts

- `courriel-proprietaire` | Un courriel au propriétaire | OuiLearn | 80 | France | goes with housing
- `carte-postale-bretagne` | Une carte postale de Bretagne | OuiLearn | 90 | France | goes with travel, weather, leisure, places
- `lievre-tortue-simple` | Le lièvre et la tortue | Jean de La Fontaine, retold | 110 | goes with animals
- `rat-ville-champs-simple` | Le rat de ville et le rat des champs | Jean de La Fontaine, retold | 110 | goes with animals, food, town
- `cabane-a-sucre` | À la cabane à sucre | OuiLearn | 120 | Québec | about culture | goes with food, leisure, weather
- `laboureur-enfants-simple` | Le laboureur et ses enfants | Jean de La Fontaine, retold | 120 | goes with work, money
- `renard-cigogne-simple` | Le renard et la cigogne | Jean de La Fontaine, retold | 130 | goes with animals, food
- `meunier-ane-simple` | Le meunier, son fils et l'âne | Jean de La Fontaine, retold | 130 | goes with animals, people
- `culture-fete-musique` | La Fête de la musique | OuiLearn | 140 | France | about culture | goes with leisure
- `culture-apero` | L'apéro | OuiLearn | 140 | France | about culture | goes with food, people
- `culture-carnaval` | Le Bonhomme a froid ? | OuiLearn | 140 | Québec | about culture | goes with weather, leisure
- `culture-petit-nicolas` | Le Petit Nicolas | OuiLearn | 140 | France | about culture | goes with education
- `culture-soiree-hockey` | La Soirée du hockey | OuiLearn | 150 | Québec | about culture | goes with leisure
- `culture-cine-cadeau` | Ciné-cadeau | OuiLearn | 150 | Québec | about culture | goes with leisure
- `renart-anguilles-simple` | Renart et les anguilles | Anonyme, retold | 150 | goes with animals, food
- `culture-epluchette` | L'épluchette de blé d'Inde | OuiLearn | 150 | Québec | about culture | goes with food, people
- `culture-bise` | Combien de bises ? | OuiLearn | 150 | France | about culture | goes with people, daily
- `culture-petanque` | Une partie de pétanque | OuiLearn | 160 | France | about culture | goes with leisure, town
- `petits-poissons-simple` | Les petits poissons | Comtesse de Ségur, retold | 160 | goes with animals, food, emotions
- `culture-arena` | Samedi matin à l'aréna | OuiLearn | 160 | Québec | about culture | goes with leisure, weather
- `culture-guerre-tuques` | La Guerre des tuques | OuiLearn | 160 | Québec | about culture | goes with weather
- `souhaits-ridicules-simple` | Les souhaits ridicules | Charles Perrault, retold | 170
- `cadichon-simple` | Cadichon au marché | Comtesse de Ségur, retold | 170 | goes with animals, food, shopping
- `culture-asterix` | Astérix | OuiLearn | 170 | France | about culture | goes with leisure
- `hugo-est-malade` | Hugo est malade | OuiLearn | 180 | France | goes with health
- `chandail-trop-petit` | Le chandail trop petit | OuiLearn | 190 | Québec | goes with shopping, money
- `belle-bois-dormant-simple` | La Belle au bois dormant | Charles Perrault, retold | 190
- `belle-cheveux-or-simple` | La Belle aux cheveux d'or | Madame d'Aulnoy, retold | 190 | goes with animals, emotions
- `chaperon-rouge-simple` | Le Petit Chaperon rouge | Charles Perrault, retold | 200
- `train-en-retard` | Le train de 17 h 52 | OuiLearn | 200 | France | goes with travel, texting
- `appartement-a-visiter` | Un appartement à visiter | OuiLearn | 210 | France | goes with housing
- `prince-desir-simple` | Le Prince Désir | Jeanne-Marie Leprince de Beaumont, retold | 230 | goes with emotions
- `perroquet-madame-gagnon` | Le perroquet de madame Gagnon | OuiLearn | 300 | Québec | goes with animals, texting
- `la-valise-grise` | La valise grise | OuiLearn | 740 | France | goes with travel, people, places

### B1 texts

- `loup-agneau-simple` | Le loup et l'agneau | Jean de La Fontaine, retold | 140 | goes with animals, law
- `culture-passe-partout` | Passe-Partout | OuiLearn | 160 | Québec | about culture | goes with education
- `chene-roseau-simple` | Le chêne et le roseau | Jean de La Fontaine, retold | 160 | goes with environment, weather
- `culture-petit-papa-noel` | Petit Papa Noël | OuiLearn | 160 | France | about culture | goes with dates
- `cite-des-dames-simple` | La Cité des dames | Christine de Pizan, retold | 160 | goes with politics
- `voitures-centre-ville` | Faut-il interdire les voitures en centre-ville ? | OuiLearn | 160 | France | goes with town, environment
- `culture-chrysanthemes` | Les mauvaises fleurs | OuiLearn | 180 | France | about culture | goes with dates, people
- `culture-petite-vie` | La Petite Vie | OuiLearn | 170 | Québec | about culture | goes with people
- `culture-saint-jean` | La Saint-Jean | OuiLearn | 180 | Québec | about culture | goes with dates, leisure
- `culture-petit-prince` | Le Petit Prince | OuiLearn | 190 | France | about culture | goes with travel
- `culture-tour-de-france` | Vingt secondes de Tour de France | OuiLearn | 200 | France | about culture | goes with leisure, travel
- `loup-chien-simple` | Le loup et le chien | Jean de La Fontaine, retold | 200 | goes with animals
- `culture-pause-midi` | La pause de midi | OuiLearn | 200 | France | about culture | goes with work, food
- `chevre-seguin-simple` | La chèvre de monsieur Seguin | Alphonse Daudet, retold | 200 | goes with animals
- `culture-reveillon` | Le réveillon | OuiLearn | 200 | Québec | about culture | goes with food, dates
- `premier-juillet` | Le 1er juillet, jour du déménagement | OuiLearn | 200 | Québec | about culture | goes with housing, town
- `bisclavret-simple` | Bisclavret | Marie de France, retold | 210 | goes with emotions, animals
- `culture-grande-vadrouille` | La Grande Vadrouille | OuiLearn | 210 | France | about culture | goes with leisure
- `chat-botte-simple` | Le Chat botté | Charles Perrault, retold | 220 | goes with animals
- `eveque-chandeliers-simple` | Les chandeliers de l'évêque | Victor Hugo, retold | 220 | goes with law
- `ourson-simple` | Ourson | Comtesse de Ségur, retold | 220
- `rose-latulipe-simple` | Rose Latulipe | Philippe Aubert de Gaspé fils, retold | 230 | Québec
- `lettre-candidature` | Une lettre de candidature | OuiLearn | 230 | France | goes with work
- `affiche-poubelles` | L'affiche du local à poubelles | OuiLearn | 240 | France | goes with environment, housing
- `cendrillon-simple` | Cendrillon | Charles Perrault, retold | 240 | goes with housing, emotions
- `oiseau-bleu-simple` | L'Oiseau bleu | Madame d'Aulnoy, retold | 250 | goes with animals, emotions
- `tour-du-monde-simple` | Le Tour du monde en quatre-vingts jours | Jules Verne, retold | 260 | goes with travel, countries
- `fees-simple` | Les fées | Charles Perrault, retold | 260
- `chasse-galerie-simple` | La chasse-galerie | Honoré Beaugrand, retold | 260 | Québec | goes with travel, places
- `belle-bete-simple` | La Belle et la Bête | Jeanne-Marie Leprince de Beaumont, retold | 270 | goes with emotions
- `semaine-sans-cellulaire` | Une semaine sans cellulaire | OuiLearn | 300 | Québec | goes with tech, daily
- `au-clair-de-la-lune` | Au clair de la lune | Chanson populaire | 70 | France
- `sophie-poupee` | La poupée de cire | Comtesse de Ségur | 120 | France
- `a-la-claire-fontaine` | À la claire fontaine | Chanson populaire | 220 | Québec

### B2 texts

- `culture-chiffres-lettres` | Des chiffres et des lettres | OuiLearn | 230 | France | about culture | goes with leisure
- `culture-cinq-a-sept` | Le cinq à sept | OuiLearn | 230 | Québec | about culture | goes with work, leisure
- `culture-bac-philo` | Quatre heures de philosophie | OuiLearn | 240 | France | about culture | goes with education
- `culture-belles-soeurs` | Les Belles-sœurs | OuiLearn | 240 | Québec | about culture | goes with people
- `culture-grandes-vacances` | Juillet ou août ? | OuiLearn | 240 | France | about culture | goes with travel, leisure
- `micromegas-simple` | Micromégas | Voltaire, retold | 270
- `trois-mousquetaires-simple` | Trois duels pour un seul jour | Alexandre Dumas, retold | 280
- `lupin-arrestation-simple` | L'arrestation d'Arsène Lupin | Maurice Leblanc, retold | 280 | goes with travel, law
- `fantome-opera-simple` | Le Fantôme de l'Opéra | Gaston Leroux, retold | 300
- `parure-simple` | La parure | Guy de Maupassant, retold | 300 | goes with money, emotions
- `derniere-classe-simple` | La dernière classe | Alphonse Daudet, retold | 380 | goes with education
- `repondre-a-tous` | Répondre à tous | OuiLearn | 450 | France | goes with work, tech
- `boite-a-livres` | Une semaine devant la boîte à livres | OuiLearn | 500 | France | goes with town, news
- `nuit-en-souffleuse` | Pendant que vous dormez | OuiLearn | 560 | Québec | goes with work, weather, town
- `chanson-d-automne` | Chanson d'automne | Paul Verlaine | 50 | goes with weather, emotions
- `roses-de-saadi` | Les Roses de Saadi | Marceline Desbordes-Valmore | 80
- `il-pleure` | Il pleure dans mon cœur | Paul Verlaine | 80 | goes with weather, emotions
- `l-etranger` | L'Étranger | Charles Baudelaire | 100
- `cigale-fourmi` | La Cigale et la Fourmi | Jean de La Fontaine | 110 | goes with animals, weather
- `demain-des-laube` | Demain, dès l'aube… | Victor Hugo | 110 | goes with travel, emotions
- `vingt-mille-lieues` | Vingt mille lieues sous les mers (le début) | Jules Verne | 120 | goes with travel, animals
- `soir-d-hiver` | Soir d'hiver | Émile Nelligan | 130 | Québec | goes with weather, emotions
- `corbeau-renard` | Le Corbeau et le Renard | Jean de La Fontaine | 130 | goes with animals, food
- `lion-rat` | Le Lion et le Rat | Jean de La Fontaine | 140 | goes with animals
- `la-vie-profonde` | La Vie profonde | Anna de Noailles | 140 | goes with emotions
- `hiver-blanc` | Hiver blanc | Fadette (Henriette Dessaulles) | 150 | Québec | goes with weather
- `declaration-femme` | Déclaration des droits de la femme et de la citoyenne | Olympe de Gouges | 160 | France | goes with law, politics
- `les-separes` | Les Séparés | Marceline Desbordes-Valmore | 180 | goes with emotions
- `constitution-1958` | La Constitution de la Ve République | République française | 190 | France | goes with law, politics
- `candide-jardin` | Il faut cultiver notre jardin | Voltaire | 200 | goes with work
- `memoires-ane` | À mon petit maître | Comtesse de Ségur | 200 | goes with animals, people
- `loup-agneau` | Le Loup et l'Agneau | Jean de La Fontaine | 210 | goes with animals, law
- `charte-canadienne` | Charte canadienne des droits et libertés | Loi constitutionnelle de 1982 | 220 | Québec | goes with law, politics
- `chene-roseau` | Le Chêne et le Roseau | Jean de La Fontaine | 230 | goes with environment, weather
- `lievre-tortue` | Le Lièvre et la Tortue | Jean de La Fontaine | 260 | goes with animals
- `louise-michel-proces` | Je ne veux pas me défendre | Louise Michel | 260 | France | goes with politics, law
- `declaration-1789` | Déclaration des droits de l'homme et du citoyen | Assemblée nationale constituante | 300 | France | goes with law, politics
- `belle-bete-souper` | Le souper de la Belle et de la Bête | Jeanne-Marie Leprince de Beaumont | 320 | goes with emotions
- `sous-la-pluie` | Sous la pluie | Alain | 360 | France | goes with emotions, weather
- `universite-laval` | Quand l'université Laval en fera-t-elle autant ? | Robertine Barry (Françoise) | 380 | Québec | goes with education, politics
- `chevre-de-monsieur-seguin` | La Chèvre de M. Seguin | Alphonse Daudet | 2080 | goes with animals, places

### C1 texts

- `la-carotte` | La carotte avait quelque chose à dire | OuiLearn | 490 | France | goes with food
- `rendez-moi-mon-vous` | Rendez-moi mon « vous » | OuiLearn | 580 | France | goes with people, news
- `trop-beau-pour-etre-vrai` | Trop beau pour être vrai | OuiLearn | 630 | Québec | goes with news
- `zadig-destinee` | Zadig (l'ermite et la destinée) | Voltaire | 80
- `vaisseau-d-or` | Le Vaisseau d'or | Émile Nelligan | 120 | Québec
- `les-miserables-preface` | Les Misérables (préface) | Victor Hugo | 120
- `dormeur-du-val` | Le Dormeur du val | Arthur Rimbaud | 120
- `ma-boheme` | Ma Bohème | Arthur Rimbaud | 120
- `roseau-pensant` | Le roseau pensant | Blaise Pascal | 120
- `albatros` | L'Albatros | Charles Baudelaire | 130 | goes with animals, travel
- `loi-1905` | La loi de séparation des Églises et de l'État | Parlement français | 130 | France | goes with law, politics
- `enivrez-vous` | Enivrez-vous | Charles Baudelaire | 180
- `contrat-social` | L'homme est né libre | Jean-Jacques Rousseau | 180 | goes with politics
- `lettres-au-peuple` | Tu vas régner, ô peuple ! | George Sand | 210 | France | goes with politics
- `maria-chapdelaine` | Maria Chapdelaine (le début) | Louis Hémon | 210 | Québec | goes with people, weather
- `renan-nation` | Qu'est-ce qu'une nation ? | Ernest Renan | 210 | France | goes with politics
- `hugo-misere` | Détruire la misère | Victor Hugo | 220 | France | goes with politics, money
- `germinal-ouverture` | Germinal (le début) | Émile Zola | 220 | goes with work, weather
- `tyrannie-majorite` | La tyrannie de la majorité | Alexis de Tocqueville | 230 | France | goes with politics
- `bergson-rire` | Le Rire | Henri Bergson | 230 | France | goes with emotions
- `barbier-calomnie` | La calomnie | Beaumarchais | 260 | France
- `esprit-des-lois` | Le pouvoir arrête le pouvoir | Montesquieu | 260 | France | goes with law, politics
- `remarques-patriotiques` | Des maisons ouvertes dans l'hiver | Olympe de Gouges | 290 | France | goes with politics, money
- `femme-reveille-toi` | Femme, réveille-toi | Olympe de Gouges | 310 | France | goes with politics, law
- `monologue-figaro` | Le monologue de Figaro | Beaumarchais | 320 | France | goes with politics
- `mare-au-diable` | Le laboureur | George Sand | 340 | France | goes with work, environment
- `un-coeur-simple` | Un cœur simple | Gustave Flaubert | 360
- `priere-a-dieu` | Prière à Dieu | Voltaire | 360 | goes with politics
- `j-accuse` | J'accuse…! | Émile Zola | 360 | France | goes with politics, law
- `au-voleur` | Au voleur ! | Molière | 390 | goes with money, law
- `lingenu-lecture` | L'Ingénu (la lecture à la Bastille) | Voltaire | 400
- `tirade-du-nez` | La tirade du nez | Edmond Rostand | 440
- `union-ouvriere` | Jusqu'à présent, la femme n'a compté pour rien | Flora Tristan | 430 | France | goes with politics, work
- `lettre-lauzun` | La chose la plus étonnante | Madame de Sévigné | 450 | France | goes with people
- `angeline-montbrun` | Le métier de confidente | Laure Conan | 490 | Québec | goes with people
- `conversations-emilie` | Jolie ou charmante ? | Louise d'Épinay | 570 | France | goes with people, education
- `la-presse-parent` | La mission de la presse | Étienne Parent | 650 | Québec | goes with news, politics
- `la-parure` | La Parure | Guy de Maupassant | 2860 | goes with money, emotions
- `belle-aux-cheveux-d-or` | La Belle aux cheveux d'or | Madame d'Aulnoy | 5500 | France | goes with emotions

### C2 texts

- `file-d-attente` | De la file d'attente | OuiLearn | 640 | France | goes with shopping, people
- `quatrieme-etage` | Quatrième étage | OuiLearn | 650 | Québec | goes with people, emotions
- `je-vis-je-meurs` | Je vis, je meurs | Louise Labé | 110 | France | goes with emotions
- `combray` | Longtemps, je me suis couché de bonne heure | Marcel Proust | 120 | goes with daily
- `servitude-volontaire` | Discours de la servitude volontaire | Étienne de La Boétie | 170 | France | goes with politics
- `origine-inegalite` | Ceci est à moi | Jean-Jacques Rousseau | 180 | goes with politics, money
- `egalite-hommes-femmes` | Égalité des hommes et des femmes | Marie de Gournay | 210 | France | goes with politics, people
- `autorite-politique` | Autorité politique | Denis Diderot | 230 | France | goes with politics, law
- `sido` | Sido revient de Paris | Colette | 340 | France | goes with people
- `discours-methode` | Le bon sens | René Descartes | 340 | France
- `morale-interet` | La morale fondée sur l'intérêt | Madame de Staël | 350 | France | goes with people, law
- `la-grive` | La grive de Montboissier | François-René de Chateaubriand | 350 | goes with animals, environment
- `la-madeleine` | La petite madeleine | Marcel Proust | 400 | goes with food
- `esprit-de-conversation` | L'esprit de conversation | Madame de Staël | 400 | France | goes with people
- `papineau-saint-laurent` | L'heure n'a pas sonné | Louis-Joseph Papineau | 470 | Québec | goes with politics
- `princesse-de-cleves` | Mademoiselle de Chartres | Madame de La Fayette | 780 | France | goes with people
