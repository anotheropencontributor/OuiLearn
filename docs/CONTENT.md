# Card content

How the decks are written and built, and the rules a card has to follow. After an edit, `python3 tools/build_decks.py` builds every file again ([Shipping a content update](#shipping-a-content-update)). [LICENSING.md](LICENSING.md) says which licence covers which file.

To report a mistake without fixing it yourself, see [Card corrections](../CONTRIBUTING.md#card-corrections).

| To change | Edit | Section |
| --- | --- | --- |
| A hand-written card | `core.json` | [Format](#format), [core.json](#corejson) |
| An idiom, a proverb, or a family of expressions | `tools/idioms/` | [core.json](#corejson) |
| A meaning, label, synonym, or example of the word list | The tables in `tools/` and the builder's lists | [frequency.json](#frequencyjson) |
| A topic | `tools/topics/` | [topics.json](#topicsjson) |
| A lesson or a grammar point | `tools/lessons/` | [lessons.json](#lessonsjson), [points.json](#pointsjson) |
| A reading text | `tools/reading/` | [reading.json](#readingjson) |
| A text about culture, a joke, or a tongue twister | `tools/reading/culture.py`, `tools/reading/jokes.py` | [Culture](#culture) |
| A common mistake, a gender ending, a small word, or a line on two words often mixed up | The deck file | [mistakes.json](#mistakesjson), [gender.json](#genderjson), [grammar.json](#grammarjson), [differences.json](#differencesjson) |
| Where a card comes among new ones | `tools/card_order/` | [Order of new cards](#order-of-new-cards) |
| A sentence under the word on the front of a card | `tools/card_fronts.tsv` | [Format](#format) |
| A question of Small words | `tools/small_words.tsv`, `tools/small_words_reasons.tsv`, `tools/small_words_picked.tsv`, `tools/small_words_open.tsv` | [small_words.json](#small_wordsjson) |
| A story of Which tense?, or a tense on Compare the tenses | `tools/which_tense/` | [which_tense.json](#which_tensejson) |
| What a tap on a word opens | `tools/forms_kept.tsv`, `tools/build_forms.py`, `TapExceptions.kt` | [forms.json](#formsjson) |

A card's `id` tells which file it is in, and a report from the app gives that `id`:

| The `id` starts with | The card is in |
| --- | --- |
| `lx-` | `frequency.json`, the word list |
| `tp-` | `topics.json`, or `core.json` for a card that moved there and kept its ID |
| `ls-` or `mk-` | `sentences.json`, made from the lessons and the common mistakes |
| `mot-` | `core.json`, a small word that `grammar.json` also has |
| Anything else | `core.json`, or `tools/idioms/data.py` if it has a row there |

## Format

`app/src/main/assets/deck/core.json` holds the hand-written deck, and the other decks use the same entry format. Progress is stored against each entry's `id`, so an `id` that has shipped is permanent (see [the one rule](#shipping-a-content-update)).

```json
{
  "id": "avoir-beau",
  "type": "construction",
  "level": "B2",
  "term": "avoir beau + infinitif",
  "en": ["no matter how much (one does)"],
  "gender": "m | f | mf | mpl | fpl",
  "register": "soutenu | courant | familier | populaire | vulgaire | littéraire | technique",
  "region": "all | fr | qc",
  "examples": [{ "fr": "…", "en": "…", "region": "qc" }],
  "variants": [{ "term": "…", "gender": "f", "register": "familier", "region": "qc", "note": "…", "card": "…" }],
  "synonyms": [],
  "antonyms": [],
  "notes": "…",
  "tags": [],
  "uses": ["concede"],
  "unlisted": true
}
```

The parser skips a key it doesn't know, so `BundledDeckTest` fails on one. Otherwise a note written under `note` instead of `notes` would never be shown.

`./gradlew :core:jvmTest` validates the decks. It checks for unique IDs, no blank fields, no word in two decks, nouns without articles, and a gender on every noun among the variants. It also checks that every Québec-only hand-written entry has an equivalent elsewhere, that every situation is used, and that every topic points at real entries.

### Types

| `type` | What it is | Examples |
| --- | --- | --- |
| `word` | A single word, or a noun or adjective of several words that dictionaries treat as one. It has the part of speech and gender of any other word, and its term has no article. A loose combination (*une grande maison*) gets no card. A tap on the words together opens this card, in the plural and the feminine too (*pommes de terre*, *femme d'affaires*), and a tap on one of them elsewhere opens its own. Give an irregular plural in `notes` | *courriel*, *pomme de terre*, *bon marché* |
| `expression` | A fixed phrase, said the same way every time apart from its verb's tense. Idioms are expressions too: the line between a phrase that means what its words say and one that doesn't isn't a useful one to learn by. The app reads `idiom` as `expression`, so an older deck or a learner's own card still works | *tout à fait*, *poser un lapin* |
| `construction` | A grammar pattern with a slot to fill, written with the slot | *avoir beau + infinitif*, *tellement… que* |
| `connector` | A word or phrase that says how two ideas relate, including conjunctions that ask for a mood | *pourtant*, *bien que + subjonctif* |
| `sentence` | Only in [sentences.json](#sentencesjson) | |

Every connector has one or more `uses`, which the Linking words trainer asks about: `add`, `contrast`, `concede`, `cause`, `consequence`, `condition`, `purpose`, `sequence`, `conclude`, `rephrase`, `topic`, and `alternative` (*ou bien*, *soit… soit*). Give a connector every job it really does (*alors que* contrasts and says when), since the trainer never offers a word with a job in common as a wrong choice. `PhraseDrillTest` fails if a connector has none.

On other cards, `uses` links the entry to situations in `situations.json` for **Browse** → **Situations**. Each situation there has a `group`, one of the folders listed under `groups`. `tools/situation_cards.tsv` adds a card to more situations than its own row names (situation, ID, term), which `apply_situations.py` writes into `uses`.

### The French term

A term can carry notation, and a typed answer is checked against it part by part (`FrenchNotation`):

| Notation | What it means |
| --- | --- |
| *(de)* | Words that may be typed or left out |
| *(ordinateur, appli)*, *(« … »)* | A bracket with a comma or guillemets names the sense and need not be typed |
| *qqn*, *qqch* | Someone, something |
| *…* | A gap, typed as three stops, a space, or nothing |
| *a / b* | Two ways to say it. It is always spaced in the deck. The screen drops the spaces between single words, « tu/vous », and a typed answer may use either spacing or give both ways |
| *+ infinitif* | What follows |

After the first *+*, a part after a slash is grammar (*faute de + nom / infinitif*). If it has a *+* of its own, it is a second phrase instead (*afin de + infinitif / afin que + subjonctif*), or the link word that changes (*il est temps de + infinitif / que + subjonctif*).

A term typed exactly as the card writes it, notation and all, is right. So is what the voice reads for it (`Punctuation.spoken`: *quelqu'un* for *qqn*, a comma for the slash), since a dictation is typed from that. `AnswerCheckerTest` has each case, and `BundledDeckTest.aWordCardTypedAsItIsShownOrReadIsRight` types every word card each of these ways.

A phrase that changes with the person spoken to has both forms in its title, the usual one first: *ça te dit ? / ça vous dit ?*, *excusez-moi / excuse-moi*. With a *+*, what follows is written once, at the end (*tu devrais / vous devriez + infinitif*). The other form is never a synonym, on this card or as a second entry on another one, and `BundledDeckTest.theTuAndVousFormsOfAPhraseShareItsTitle` fails if it is. A few phrases keep one form:

- those hardly said any other way (*tu parles !*, *je t'aime*, *je me permets de vous relancer*, *vous n'êtes pas sans savoir que…*)
- those where any person fits, when the note says so (*c'est pas tes oignons*)
- a bracket that only shows what may follow (*je suis d'accord (avec toi)*)
- a request that only ends in *s'il vous plaît* (*l'addition, s'il vous plaît*), since an answer with *s'il te plaît* is taken as another way to say it

If either form fits the card's example sentences, add the title to `SAME_SIDES` in `PhraseDrill.kt`, so that a gap to fill in takes both.

Nouns are written without their article (*courriel*, not *un courriel*), and the gender tag shows it. A noun phrase that starts with its article (*un coup de soleil*) has that article's gender. In a linking word or a construction, the first article is part of the phrase (*une fois que*, *le plus*). The app adds un or une, with these exceptions, listed in `Articles`, `NounsWithoutUn`, and `BundledDeckTest`, so a new one is a deliberate choice:

- A name takes le, la, or l' (*le Sénat*, *l'Assemblée nationale*, *le 49.3*). `Articles.isName` tells one by a capital at the start (but not initials such as *CV*), or by a number alone.
- So do common nouns that French only uses that way (*le président de la République*, *les urgences*, *le nord*), and languages (*l'anglais*, since *un anglais* is an Englishman).
- Food, drinks, and materials take du, de la, or de l' (*du beurre*, *de la laine*, *de l'eau*). These are in `NounsWithoutUn.WITH_DU`.
- Ideas, qualities, illnesses, sports, subjects, and things there is one of take le, la, or l' (*la santé*, *le tennis*, *l'informatique*, *le soleil*). So does a noun that un or une would turn into something else on its card: *la presse* (*une presse* is a machine), *le présent* (*un présent* is a gift). These are in `NounsWithoutUn.WITH_LE`.
- The months, *minuit*, and *vrac* (*en vrac*) are shown alone.

The first meaning of the card decides. A noun that is as usual with un or une in that meaning keeps it: *un café*, *un fromage*, *une aspirine*.

L' and de l' hide the gender. A page or a card shows it in the tag under the word, and a list without tags adds it (*de l'eau (f.)*, `Articles.inList`).

Le or la asks the nouns in `NounsWithoutUn` like any other. It leaves out the ones that stand alone, and those of the first two groups that take l'. In a typed answer, un, une, le, and la are right for all of these if the gender is, and so is the article on the card.

### The English meanings

`en` has a notation too, read by `EnglishAnswers`:

| Notation | What it means |
| --- | --- |
| A comma or a semicolon | Two answers, unless it is inside a bracket, or the card is tagged `proverbs`: a proverb's comma is part of the saying (*like father, like son*). A learner may type several answers the same way, or with a slash between them, and each one has to be right |
| A bracket | Words that may be typed or left out, one item of its list at a time. *to clear (a table, a desk etc.)* is right as "to clear" and as "to clear a table", never as "a table". On a word that shares its English with another, the bracket also tells the two apart (*spring (season)*, *spring (coil)*), so write one wherever two such words can't stand for each other |
| *a / b* | Two words or phrases, where a single word on one side also takes the place of its counterpart on the other (*gas stove / cooker* is also "gas cooker") |
| *at/in* | A choice of one word, with an unspaced slash |
| *…* | A gap |
| *someone*, *something* | What the verb acts on, typed or not, unless the meaning starts with them (*something new*) |
| *to*, *that*, *doing*, *of*, *for* at the end of a construction or an expression | Typed or not (*to decide to*), except where the rest means something else (*because of*, *in order to*) |
| *one's*, *oneself* | My, your, yourself, and so on |

On a word card, *a or b* with one word on each side is two answers (*glutton or wolverine*). In an expression it is part of the phrase (*more or less*). Write two answers with a comma, since a longer *or* is not split. Notes about a phrase (verlan, the France word) go in `notes`, because the meanings are answers in the trainers.

Each wording of a verb's meaning has its own "to": "to finish, to end", not "to finish, end". Conjugation practice reads the parts between commas and semicolons one by one, and takes a part without "to" for something else. `check_repo.py` fails on one.

`accept` lists English answers a typed card takes without showing them. Each is a fair way to say a meaning that the card words more exactly: *fourgonnette* shows “small van” and also takes *van*. After the answer the card names its own meaning.

- The answers live in `tools/accepted_answers.tsv`, one a row and written as a meaning is written (British spelling, a verb with *to*, a noun without an article). The row of an expression is one answer whole, its commas and its *or* included. American spellings and words, *that's* for *it's* on « c'est », and a compound written another way are taken without a row (`EnglishForms`). A sentence card takes another translation of its whole sentence.
- Leave out explanations, dated senses, senses used only outside France and Québec, the meaning of a look-alike word (*inclination* for *inclinaison*), and crude slang, which goes in `tools/explicit_meanings.tsv`.
- `check_repo.py` fails on an ID no deck has, a row that isn't applied, a row that holds two answers, and a slang answer. `BundledDeckTest` fails on an answer the card's meanings already take, so an answer that a reworded meaning now covers has to leave the table.

`frontExample` puts the card's first example under its word on the front of the French to English card, because the word alone has two right answers or none: *avec* for “with it”, *une bonne* for a maid, *clin* in *un clin d'œil*.

- The cards are listed in `tools/card_fronts.tsv`, and `tools/apply_card_fronts.py` marks them. A card belongs there when its word is spelled like a more common one, or lives only in a phrase.
- The first example has to show the first meaning, in a form of the word that is easy to know again. To put another one first, order the card's rows in `tools/own_examples.tsv`.
- The front shows the French only. The English stays on the back.
- `check_repo.py` fails on an ID no deck has, a word that isn't the card's, a card without an example, and a card that isn't marked. `DeckRepositoryTest` fails when the example has no form of the word.

### One way to write a card

Cards come from several sources and were written at different times, so each habit has one rule. `tools/card_standards.py` checks most of them, and `check_repo.py` runs it on every card. The reasons are in [DESIGN.md](DESIGN.md#one-way-to-write-a-card).

Meanings:

| What | How it is written | Example |
| --- | --- | --- |
| Two wordings of one sense | One meaning, with a comma | "to finish, to end" |
| Another sense | A meaning of its own, never a semicolon | "sleeve" and "round, set" on *la manche* |
| An infinitive beside other wordings, on a card that is no verb | A meaning of its own, since "to" makes the app read the meaning as a verb's | "in short" and "to sum up" on *en résumé* |
| A label | First, in brackets: the region, the tone, *dated*, then the French form it goes with | "(Québec, informal, se brancher) to make up one's mind" |
| A label that every meaning would have | The card's `register` or `region`, and not the meanings | |
| A meaning of one region | Labelled at its front, (France) or (Québec), wherever it stands in the list. The app puts the learner's own before the other region's | "(France) dinner", "(Québec) lunch" |
| A field | "in law", "in sport", "in computing" | "(in computing) server" |
| The French form of a reflexive | First, and a meaning of its own beside other meanings | "(se reposer) to rest" |
| A preposition | First if the verb has the meaning only with it, last if its English needs none | "(compter sur) to count on", "to give up (renoncer à)" |
| A meaning the word has only in one form or phrase | The form first, in brackets. The app hides the card's own word there when it asks for the French | "(l'homme) mankind" |
| English that means two things, or goes with another card | A few words in brackets that say which | "star (in the sky)" and "star (celebrity)" |
| French that would change with the English spelling | In guillemets, so that "honorable" stays as it is | "(« un score honorable »: a decent score)" |
| A British and an American word side by side | Each marked, unless both countries use it. One word with two spellings is given once, in British spelling, since the app converts it | "lorry (UK), truck (US)", "nail polish, nail varnish (UK)" |
| What Canadians say | *US* covers Canada too. Canada is named where it says something else, or what the UK says | "washroom (Canada)", "bill (UK, Canada), check (US)" |
| A regional word that means something else, or nothing, to other learners | A short note in words everyone knows, inside the last (UK) or (US), or beside the one word that needs it. Two brackets never follow each other, and a French form with a meaning of its own is a separate meaning | "set square (UK), triangle (US, geometry tool)", "tit (UK, bird), chickadee (US)" |
| Who or what the verb acts on | In brackets, unless the words left would mean something else | "to get on (someone's) nerves", but "to stand someone up" |
| A question or an exclamation | Each wording has its own mark, also before a comma. Screens show a slash for that comma (`Punctuation.english`) | "how's things?, all good?" |

A proverb and a wording with a comma of its own stay whole, each a meaning. A card of `frequency.json` has at most four meanings, so two of a verb's French forms sometimes share one: "(charger de) to put in charge of, (se charger de) to take care of".

Titles and types:

- A phrase that ends where something has to follow is a construction (*faire partie de*, *au bout de*). With the rest in brackets it is an expression (*tomber amoureux (de qqn)*).
- A title says what follows only when that isn't clear: *+ infinitif* where only a verb can, and *+ subjonctif* always. A bare *de*, *à*, or *avec* takes a noun, which is named only where another construction starts the same way (*manquer de + nom* beside *manquer de + infinitif*, *que de + nom*). A bare *que* takes the indicative, which is named only where learners expect the subjunctive (*trouver que + indicatif*).
- A wish, and anything called out, ends with an exclamation mark, in French and in English (*bonne soirée !*). A greeting, a reply, a calm request, and an invitation have none (*bonjour*, *asseyez-vous*).
- After *être*, an adjective is in the masculine (*être débordé*). What someone says of themselves has both forms (*je suis perdu(e)*).
- An abbreviation has the part of speech `abréviation`, and its full form in `definition`.

Notes and examples:

- English inside a note is in 'single' quotes, and French in guillemets.
- The same thing is said the same way: *Plural: des …*, *The plural doesn't change: des …*, *Also spelt …*, *False friend: '…' is …*, *Word for word, '…'*, and *Verlan of « … ».*
- A noun of several words that can be counted gives its plural.
- A note doesn't repeat the feminine, which the title shows.
- In the English of an example, what someone says is in 'single' quotes, and a word talked about in "double" ones.
- An example is a whole sentence. Texting is the exception.

### One word, two regions

A card teaches one word or expression, the same one in both regions. When France and Québec use different words for one thing (*week-end* and *fin de semaine*, *être sous l'eau* and *avoir de la broue dans le toupet*), each has a card of its own, marked with its region, and the two are linked. Another spelling, form, or gender of the same word stays on one card.

- `variants` are other ways to say the same thing, and what is said in the other region. A variant of a noun needs its own `gender` (*essence* is feminine, Québec *gaz* is masculine). A Québec card names the word everyone else uses.
- Mark a variant `fr` or `qc` only when the other region doesn't use it, or uses it rarely, as its own card is marked. Another word that both regions say can go under either, with its card and no `region`.
- An example can have a `region`, and has to use the card's own word: *je suis sous l'eau* is an example of *être sous l'eau* only. `BundledDeckTest` fails on an example that uses one of the card's variants or synonyms instead.

### Links between cards

`card`, on a variant, a synonym, or an antonym, is the ID of the card that teaches that word. The word's page then opens it with a tap.

- A synonym or an antonym without one opens the card that `AlternativeCards` finds: the listed card with the same spelling and part of speech. A card of another part of speech, or one that writes the phrase another way (*se rendre compte* and *se rendre compte de / que*), has to share an English meaning too. So it needs `card` only where the rules find none or another word's.
- A word the rules can't be sure of (*affaires*, whose card is *affaire*, or *plein de*, on the card *plein*) has a row in `AlternativeLinks.kt`, which names the card a tap opens. A word whose card teaches only another sense (*soleil*, the sunflower, whose card is the sun) goes in `AlternativeCards.OTHER_SENSES` and opens nothing until its card has the sense.
- A word of `grammar.json` opens its own page (*dès que*). A phrase that isn't worth a card (*je suis ravi pour toi*) shows like an example: each of its words opens its sheet.
- So a tap on a synonym always has something to open, and no card has to be written only for that. Take off a word that is hardly used, a definition, or a technical name, or give it a card. A word too rare to study can have an unlisted card marked `rare` ([Unlisted words](#unlisted-words)).
- A noun on another noun's card is shown with the article of the card it opens, so the deck has it without one. One that has no card needs its `gender`, or a row in `WITHOUT_CARD` in `LinkedNouns.kt` when it comes with an article other than un, une, or des. `BundledDeckTest.noNounIsListedWithoutItsArticleByMistake` fails without either. No test sees a noun meant in another sense than its card's title, so check each new one. *Franchise* on *honnêteté* is *la franchise*, where its card is *une franchise*, and *fer* on *fer à repasser* is *un fer*, where its card is *du fer*. Such a noun gets a row in `IN_THIS_SENSE` in the same file.
- The link is worked out when the page opens and isn't written to the entry, so it changes neither how an answer is marked nor which cards start on the same day.
- A typed answer that is a variant with a card counts as another way to say it. One without is taken as the card's own word, so only another form of the word goes there without a card (*à plus* on *à plus tard*, *à coup de* on *à coups de*). In a text, such a form of a phrase opens the card too. Any other word that has no card goes under `synonyms`, where a typed answer counts as another way to say it.
- The page of the named card shows the regional word even without a link back, with the variant's `note` and, when the variant is more than that card's word, its wording (*être furax* on the page of *furax*). So write a note that reads well on both pages.
- When a card names another in the negative (*ne pas avoir le goût de* on *avoir la flemme*), the other card has it under `antonyms`, or its page would list the two as the same.
- `BundledDeckTest` fails when a tap on a synonym, an opposite, or a variant opens nothing, or when a single word without a card would open another word (*bines*, beans, was read as a form of *biner*, to hoe, until it had a card). It also fails when a link names no card, names a card of the other region or of another word, or is missing from a regional word that has a card. The rows of `AlternativeLinks.kt` and `OTHER_SENSES` that are no longer needed fail as well.

The trainers ask only about the expressions of the learner's region and those both regions use, and show a card's `notes` after every answer. So a note on how a phrase differs from its neighbour (*au fait* and *d'ailleurs*) is worth writing. Phrases that can answer each other's questions without sharing a word, a synonym, or a gloss (*coup sur coup* and *de suite*) are listed in `core/phrases/Interchangeable.kt`, so the trainers never offer one as a wrong choice against the other. `PhraseDrillTest` fails if a phrase there is no longer asked by any trainer.

### Unlisted words

`unlisted: true` keeps an entry out of everything the app picks words from: new cards, level progress, topics, and Le or la. Browse lists it only for someone searching for it, and it reaches a learner's reviews only if they add it. Profanity, slurs, and sexual slang are unlisted so the app is safe for children. So is anything that isn't a word to learn, such as the letter *a*. The list lives in `tools/unlisted.tsv`, and the build marks the decks from it.

A word that is only too rare to come up unasked (*houseau*, a gaiter) has `rare` in the third column of its row and `rare: true` on its card. A synonym or an opposite on another card opens it. The other unlisted cards open only from a page that is unlisted itself.

`tools/profanity_terms.txt` lists the swear words and slurs themselves. `check_repo.py` fails if an entry with one of those terms isn't unlisted, so a rebuild can't bring one back as a listed card. Leave out a word whose everyday sense is fine (*baiser* is also a kiss). A learner who had already started an unlisted card has its reviews paused, with progress kept, until they choose to keep it on the card's page.

### Explicit meanings

A listed card never shows a vulgar word, not in its glosses, examples, or alternatives (`check_repo.py` and `BundledDeckTest` check this). When an ordinary word has a sexual or vulgar meaning beside its everyday ones (*brouter*, to graze, also has one), that meaning goes in `explicit`. The app shows it only while **Show explicit meanings** is on. Typed as an answer, it is right either way, unless it belongs to a phrase.

The meanings live in `tools/explicit_meanings.tsv`, one a row, and `apply_explicit_meanings.py` puts them on the cards. A meaning there never stays in `en`. `check_repo.py` fails on a row that isn't on its card, and on a listed card that has such slang among its other meanings.

- Write one like any meaning, with its labels first and then the French it is used in: *(Québec, vulgar, la poche)*. Word it as a dictionary would, without English swear words, so that the app keeps its age rating. Slurs stay out.
- *warn* on a card's first row puts a notice on it while the switch is off (`explicitWarning`). Keep it for a word that learners could embarrass themselves with (*queue*, *sauter*), and for one that another card has as a synonym in that meaning: *proxénète* opens *maquereau*, which would otherwise show only the fish. When all of the card's explicit meanings start with *(Québec* or *(France*, the notice names that region.
- *phrase* in the same column is for a meaning that only a set phrase has (*lâcher une caisse*). The card shows it, but it isn't an answer for the word. A reflexive verb, a plural, or an object (*s'astiquer*, *les bonbons*, *sauter quelqu'un*) is still the word itself.
- The last column has the English slang that counts when typed. The build writes it with the meanings that aren't a phrase's as `explicitAnswers`. These count only as they are written, never as a near miss, or a wrong *duck* would be close to one of them.
- Medical and neutral meanings (*les règles*, *le sexe*) aren't explicit, and go in `en`. A word that is vulgar in its main meaning has no `explicit` either: it keeps its meanings in `en`, and goes in `tools/unlisted.tsv`.
- A synonym that belongs only to the explicit meaning (*proxénète* under *maquereau*) would give it away, so `SYNONYM_FIXES` drops it.

## Shipping a content update

Decks are plain JSON in the app, and progress lives in its database and points at cards by `id`. So a content update is a data change and a release, with no code involved:

1. Edit the source: a file in `tools/`, or one of the decks written by hand (`core.json` apart from the cards of `tools/idioms/data.py` and `tools/countries.tsv`, `grammar.json`, `situations.json`, `mistakes.json`, `gender.json`, and `differences.json`).
2. Run `python3 tools/build_decks.py` before you commit. It builds the other files again in the right order. Each file that differs from the last commit, a hand-written one included, gets a higher `version`, in `index.json` too, and the app installs a deck again only when its version goes up. `check_repo.py` fails while a file is out of date. It can't tell for `forms.json`, `homophones.json`, and what `frequency.json` takes from Wiktionary, which need the downloads: there, `tools/deck_lock/` holds the reviewed values.
3. Read what it lists. It records new IDs in `tools/known_ids.txt` and names any ID that left the content without an entry in `ids.json` (see below). It also names the reviewed values that changed, which `python3 tools/lock_deck.py --update` accepts.
4. Run `./gradlew :core:jvmTest`. It fails on duplicate IDs, blank fields, topics pointing at missing cards, a version mismatch, or IDs that left without being renamed or retired.
5. Run `python3 tools/build_course_routines.py`, which lists the content for people who write routines (see [COURSE-ROUTINES.md](#course-routinesmd)).
6. Release as usual (see [MAINTAINING.md](../MAINTAINING.md)).

On the learner's phone, the next start installs the new deck version. Changed cards get the new text and keep their history, and new cards appear as new. Cards removed from the deck only disappear if they were never studied, flagged, prioritised, or given a note. `DeckInstallerTest` checks this.

The one rule: an `id` that has shipped keeps its meaning for good, and is never reused. Fixing a typo in `term`, a meaning, or a level is fine, and keeps the id. When an id has to go, add it to `app/src/main/assets/deck/ids.json`:

- under `renamed`, mapped to the id that replaces it, when the card lives on under another id (two duplicates merged, or a card rebuilt under a new id). The app then moves the learner's history there.
- under `retired`, when nothing replaces it. Learners who studied it keep it, and the id is never used again.

A card for both regions that you give to one of them goes under `regional` in the same file, so that learners whose card this pauses are told.

To split a card, leave the old id with the phrase it names, give the other phrase a new card, or the card it already has, and add the two to the end of `pairs` in the same file. The app then copies what a learner knows of the old card to the second one. Lesson and topic IDs follow the same rule. [DATA.md](DATA.md#ids) has the details and how progress is merged.

A new deck file needs one line in `index.json`. If it should be optional, it also needs a toggle in Settings (see the *Card sets* chips in `ContentFolder`, `ui/settings/SettingsStudyFolders.kt`). A new topic only needs an entry in `tools/topics/data.py`, since the Topics screen lists whatever `topics.json` contains. New common mistakes only need an entry in `mistakes.json`, and new gender endings or exceptions an entry in `gender.json`.

## Decks

`index.json` lists the bundled decks and their versions. The version in the deck file must match it (the tests check this).

### core.json

Hand-written: expressions, constructions, idioms, regional pairs, beginner essentials, and the entries behind **Situations**. Edit it directly, except for the idioms and the countries below, which the build replaces.

#### Numbers

The numbers are word cards here too: *un* to *vingt*, the tens up to *quatre-vingt-dix*, *cent*, and *mille* (*million* and *milliard* are nouns). Their part of speech is `numéral`, so they have no gender and no article, and Le or la never asks them. Each takes its digits as an English answer (*2* for *deux*, in `tools/accepted_answers.tsv`), but never as the French one. The card *un* shows *un/une*; a tap reads *un* and *une* as the article, except after a number and *et* (*vingt et un*, *mille et une nuits*). Other compounds (*vingt-deux*, *deux cents*) have no card: a tap opens each part, and the notes on *vingt*, *quatre-vingts*, and *cent* say how they are made. Typed English takes no near miss for a number (*100* for *mille*, *eighty* for *huit*).

#### The first cards

The first 58 A1 cards have a `rank`, which here is a place in line and not a frequency: the numbers in counting order, taking turns with the phrases a beginner needs first (*bonjour*, *un*, *merci*, *deux*). The [small words](#grammarjson) come next, with ranks 59 to 90. These ranks count for a learner who takes the most common words first. The [recommended order](#order-of-new-cards) has its own list. A ranked core card comes before the unranked ones of its level among new cards, so a rank on the numbers alone would hold every phrase back until the last number has been started.

#### Countries and nationalities

`tools/countries.tsv` has a row for each country and continent, and `build_countries.py` makes the cards. The table has the members of the United Nations, its two observer states (Palestine and Vatican City), Kosovo, and Taiwan, with Québec, England, Scotland, Wales, Northern Ireland, and the continents where people live. The list says which names a learner meets, not what anyone recognises.

A card gives the name, its gender, the preposition (*en*, *au*, *aux*, or *à*), and the nationality, and nothing about the place. The examples are the same everywhere: *Mon cousin vient du Sénégal*, *Ma cousine habite au Sénégal*, and *Ma cousine est sénégalaise* on the card of the nationality. Don't write others, even for a card that teaches the language too. That one keeps a sentence about the language beside it.

The level follows from these rules, and a new row takes the first that fits:

- A1 is France, its neighbours with more than 5 million people, Canada, the United States, Québec, England, and Europe.
- A2 is a country that borders France, that is in Europe with more than 10 million people, or that has more than 80 million people, more than 4 million French speakers, or more than 5 million people whose first language is mostly English. Scotland, Wales, Northern Ireland, and the other continents are A2 too.
- B1 is any other country with more than 5 million people.
- B2 is the rest.

The populations are those of the United Nations for 2023, and the French speakers those the Organisation internationale de la Francophonie counted in 2022.

A nationality has the level of its country, or of the first of them when it goes with two (*congolais*). Where the frequency deck has its card, the level is a row in `cefr_overrides.tsv` and the example one in `own_examples.tsv`; `check_repo.py` fails when they disagree with the table. A nationality of a B2 country that no deck had is `rare` in `tools/unlisted.tsv`, so it is found by a search, and the country's card names it.

Names, genders, and prepositions follow the list of the Office québécois de la langue française and the official list of the French government. Where the two differ, the card has the form most used in both, and its note or `other_names` has the other (*la Biélorussie*, *le Bélarus*). A name in `other_names` is a right answer when typed. In English, the short name the country asks for comes first, and the examples use it: *Türkiye*, then *Turkey*; *Czechia*, then *the Czech Republic*. That is the short name the United Nations uses, in its everyday form (*Vietnam*, *Russia*). A search and a typed answer take either. A country with no article is also in `NO_ARTICLE` in `Articles.kt`, and every country is in the `words` of the common mistake `places`.

#### Idioms and families

Many idioms, proverbs, adverb phrases such as *peu à peu*, and formal phrases are written in `tools/idioms/data.py`, one row per card. The build merges them into `core.json`. It replaces rows by ID, so a correction made only in `core.json` is lost. The groups in the file only keep it in order.

Every expression and construction of `core.json`, `topics.json`, and `frequency.json` has one family or more. Expressions are listed in `tools/idioms/families.tsv` and constructions in `tools/idioms/construction_groups.tsv` (card id, term, and families). `tools/apply_families.py` writes them on the cards as tags, and stops at a card of these types without a row. Add a row with each new one:

- Give it the families of what it mentions (*avoir un chat dans la gorge*: animals, body) and of what it is about (health and sleep).
- Give a construction the families of what it does in a sentence (*il est temps de*: must and should, time and stages). `everyday basics` is for the small patterns that fit nowhere else (*il reste*, *changer de*).
- `everyday idioms` is only for an expression that fits no other family.
- `proverbs` also makes a typed answer be read whole, commas included, so keep it for sayings that are full sentences.
- The names are stored on learners' phones and are never renamed. What the app calls them is in the string resources (`family_…`). A new family goes in `PhraseFamily` and in the script, in the same place in both.

Write each term the way it can be found in a sentence. Words that depend on the sentence go in brackets (*donner un coup de main (à qqn)*), because a card with *qqn* or *qqch* outside brackets is never matched in a text. A shorter card can claim the start of a longer one, as *d'un coup* would in *d'un coup de baguette*. In that case, write the longer one from that start, or leave the shorter one out, because a text is matched left to right, longest expression first. Don't add a card that repeats a grammar word (*être en train de* is in `grammar.json`), unless it is one of the [small words](#grammarjson) that have a card.

### frequency.json

Generated from Lexique 4.15 (frequencies, lemmas, and genders) and the Kaikki.org extract of English Wiktionary (glosses, examples, synonyms, and labels). [MAINTAINING.md](../MAINTAINING.md#adding-words-or-rebuilding-the-deck) has the downloads and the command. Words already in `core.json` are skipped. `--limit` is the number of words in the deck (20,000 by default). Lexique lists a few set phrases as one lemma (*à l'improviste*, *d'ores et déjà*). They are typed `expression`, and every other entry is typed `word`.

#### What the builder takes from Wiktionary

- Senses tagged obsolete, archaic, or rare are dropped, and so are synonyms tagged obsolete or archaic. Entries whose main sense is offensive are left out.
- Senses used only where the app doesn't teach (Louisiana, Belgium, Switzerland, Africa, a French city's dialect) are dropped with their examples and synonyms. The sense's own label decides, because Wiktionary's region tags also spread from the headword line to every sense.
- Examples are Wiktionary's own usage examples, with those for the meanings on the card first. Quotations from books and songs are left out, since they aren't Wiktionary's to license and a card can't show their source. So are examples with Wiktionary's bracketed notes. An English dialogue dash becomes quotation marks.
- Long bracketed definitions are trimmed so a gloss fits on a card, and usage notes ("used as…", "synonym of…") are not used as glosses. Person nouns are m./f., and verbs that Wiktionary only lists reflexively get their *se*.
- Synonyms tagged vulgar or listed in `tools/unlisted.tsv` are dropped, and so are examples that swear in either language.

#### Correcting a card

`frequency.json` is never edited by hand. Its corrections live in tables in `tools/` and in lists at the top of `tools/build_frequency_deck.py`. `build_decks.py` writes most of them on the cards without the downloads, and `check_repo.py` fails while a card differs from those, or when no card takes a fix any more. The rows marked "rebuild" are lists that only a rebuild from the downloads reads.

| To correct | Where | Example |
| --- | --- | --- |
| Meanings, and their order | `tools/frequency_fixes.tsv`, up to four a word | *addition* is "the bill" in a restaurant; *cependant* is however before meanwhile |
| A register or region label the meanings don't deserve | `NO_REGISTER`, `NO_REGION` | *chef* was literary, *gérant* a Québec word |
| A missing register, or one weaker than today's | `REGISTER_FIXES` | *meuf*, *clope* |
| A missing region | `FRANCE_ONLY`, `QUEBEC_ONLY` | *mec*, *serpillière*; *carter* |
| Synonyms and opposites to drop, replace, or label | `SYNONYM_FIXES` | *falloir* under *prendre* |
| Synonyms and opposites to add | `tools/own_alternatives.tsv`, one row per card | |
| An example that is wrong, or doesn't suit the card | `tools/own_examples.tsv`, up to two rows a card and one more for each meaning that needs a form of its own, which take the place of its other examples ([Examples](#examples)) | |
| Wiktionary's synonyms or examples, where none fit (rebuild) | `NO_SYNONYMS`, `NO_EXAMPLES` | *pas*, *avec* |
| A mistake in one of Wiktionary's examples (rebuild) | `EXAMPLE_FIXES` | |
| The gender, or a noun only used in the plural | `USUAL_GENDER` | *fiançailles*, *pourparlers* show *des* |
| A noun for a person of either sex, given as masculine | `EITHER_GENDER` | *pilote*, *notaire*, *une coach* |
| Two words of one spelling, where Wiktionary lists the rarer gender first, or whose note is too obscure (rebuild) | `MAIN_GENDER`, `NO_NOTE` | |
| A noun that its card teaches first in the plural, which is then its title | `FEMININE_PLURAL_TITLES`, `MASCULINE_PLURAL_TITLES` | *vacances*, *lunettes*; *épinards* |
| Another form of the word, right in one region | `VARIANTS` | Québec's *la toilette* |
| A verb that its card teaches only with *se*, which then stands in the title | `PRONOMINAL` | *se souvenir*, *se réfugier* |
| A verb with an aspirated *h*, before which *se* stays whole | `H_ASPIRE` | *se hâter* |
| A capital, or the spelling before 1990 | `CAPITALISED`, `RESPELLED` | *Noël*; *traîne*, *boîtier* |
| A meaning that should keep its capital (rebuild) | `PLAIN_FIRST_WORDS` | "Monday", but "a mental representation" |
| The level | `tools/cefr_overrides.tsv` | |
| The rank of a word that Lexique counts under another word or another spelling | `RANKS` | *quand* (a conjunction there), *princesse* (under *prince*), *tee-shirt* (beside *t-shirt*) |
| The feminine | `tools/feminine.tsv` | *amie* on *ami* |
| The masculine and the feminine that have a card each | `tools/gender_pairs.tsv` | *roux* and *rousse* |

Some of these need a closer look:

- `FRANCE_ONLY` marks the words that Usito or the OQLF gives as French and European usage in every meaning on the card. A word that Québec also says stays unlabelled, because a labelled card isn't offered to someone who studies only Québec's words.
- A synonym or an opposite without a label takes the register and region of its own card (*toubib* on *docteur* is informal and French). Where the word is meant in another sense than its card shows first (*pompe* for a shoe, or *char*, a tank), it is written out in `SYNONYM_FIXES`, and that entry is used as it stands.
- `check_repo.py` fails when a synonym, an opposite, or a variant has another register or region than its own card. A card without a label can carry it on one of its meanings: *stop* is *(France, informal) hitchhiking*, so *auto-stop* can name it as informal and French. The check skips the words whose card teaches another sense only (`OTHER_SENSES` in `AlternativeCards.kt`) and the few pairs in its own `OTHER_LABELS`, each with a reason. Correct the card or the entry before adding a pair there.
- On A1 to B2 cards, a one-word synonym stays only if it is a listed card of its own, and slang synonyms go from cards without a label. Wiktionary gathers synonyms from every sense of a word, and typed answers accept them.
- `SYNONYM_FIXES` also drops a synonym that isn't French or that comes from a region the app doesn't cover, and an opposite that isn't one (*prêter* for *louer*) or that goes with a technical sense (*vivace* for *annuel*). It can give a synonym the region label it lacks (*sécheuse*).
- A synonym goes in `tools/own_alternatives.tsv` only if it can stand for the word in its first meanings, because a typed answer that uses it counts as right. Two words whose difference `differences.json` explains don't belong there. Each word needs a listed card, and takes its label from it.
- Nouns in `EITHER_GENDER` are marked *m/f* like *journaliste*. Where the card also has a sense that is a thing (*guide*, *mime*), its meaning in `tools/frequency_fixes.tsv` marks that sense *(le)*, or *(la)* (*garde*). Nouns that keep one gender whoever they name (*victime*, *témoin*, *membre*) are not listed.
- A noun with a plural title keeps its ID and the singular as its key in the other tables, and the singular still opens it (`build_forms.py`). *Des* and *les* don't show the gender, so the card's *f. pl.* or *m. pl.* does. The title has *des*, or *les* where French mostly names the thing as one known whole (*les toilettes*, *les vacances*, *les réseaux sociaux*), from the list in `Articles.kt`. When the singular is in real use for something else (*une vacance*, a vacancy; *la toilette*, washing), it has a card of its own in `core.json`, and a line in `differences.json` leads from each of the two to the other. A rarer meaning stays on the card and starts with the singular: *(un tourtereau) young turtle dove*. A noun whose singular is ordinary French in the same sense keeps it (*un déchet*, *une instruction*), and `BundledDeckTest` lists those.
- The IDs and the keys of the other tables keep the lower-case lemma for a word in `CAPITALISED`. A noun with a capital is shown as a name, with *le* or *la*; `Articles.kt` lists the ones that keep *un* or *une*.
- A bracket that only rewords a meaning is better as a wording of its own (*haleter*: "to pant, to breathe heavily"), since a typed answer is checked against meanings and not against brackets.

#### Merged cards

Where a word's noun and adjective say the same thing (*érudit*, *hypocrite*, *riche*, *français* and the language), the frequency deck has one card instead of two. A few have a second card in `core.json`, written because a synonym or an opposite needed it (*ennemi*, the adjective, for *hostile*). The more frequent of the two stays as it is, with its ID, part of speech, gender, and level. The other's ID is under `renamed` in `ids.json`, so the builder doesn't make that card again and a learner's history moves to the card that stays. `build_forms.py` reads `renamed` too, so *érudite*, the adjective's feminine, opens the noun card.

What the card that left added is on the one that stays as a meaning (*riche*: "rich person"), written as a row in `tools/frequency_fixes.tsv`. Its examples and alternatives were carried over by hand, and a full rebuild doesn't bring them back (the lock reports the missing alternatives).

Pairs that mean different things stay two cards (*orange*, *patient*, *capital*, *logique*). So do pairs where one card would stop showing what the other shows: a feminine noun under an adjective, which has no gender (*annexe*), or an adjective with an irregular feminine under a noun, whose card lists plurals only (*amateur*, *amatrice*; *secret*, *secrète*). *Calme* keeps the adjective, which the emotions topic lists.

#### Feminines

`apply_feminines.py` writes each card's `feminine`. The card shows « ami/amie », Browse searches the feminine, and a typed answer may give either or both. `check_repo.py` fails if a card lacks what the list and `forms.json` give it.

- A person or animal noun gets it from `tools/feminine.tsv`, which is checked by hand: Lexique files *amie* under *ami*, and the deck has one card for both. Such a noun has the gender `mf`. Its term takes *le* and its feminine *la*.
- An adjective gets the singular forms that `forms.json` files under it (*vieille*, *belle*), or the one `feminine.tsv` gives where it has none.
- The card of a language that is also an adjective (*l'anglais*, *une amie anglaise*) gets the adjective's in the same way. The noun stays masculine, so the feminine stands under the title when the title has its article.
- A feminine that has a card of its own (*princesse*, *serveuse*, *chatte*) is not listed there. The two cards are a row of `tools/gender_pairs.tsv`.

`apply_gender_pairs.py` writes the pairs of that list to both cards as `counterparts`, each with its `card`. The page of each, and its study card once it is answered, shows the other under **Masculine** or **Feminine**. Nothing else reads the field: a counterpart is no accepted answer, and it never shows before the answer.

- Two cards are a pair if a dictionary gives one word as the feminine of the other and both cards teach that sense. *Une cuisinière* is a stove on its card, and *une gouvernante* is no female *gouverneur*, so they aren't listed.
- A word can have more than one: *femme* goes with *homme* and *mari*. A note in the list tells them apart when they mean different things.
- An opposite that is also a counterpart (*roi*, *reine*) stays in `antonyms`. The page shows it once, under **Masculine** or **Feminine**.
- A card with both words in its title (*blond / blonde*) doesn't name the feminine again.

#### Examples

Wiktionary files examples by sense, and a card shows only its first meanings, so an example can belong to a meaning the card doesn't show (*la mise en bière* under beer). `fit_examples.py` keeps an example only if its English uses one of the card's first two meanings, or a later one that names the form it needs, and its French has the card's word as that word: the adjective *désolée* is no example of the verb *désoler*, nor *ma commande* of *commander*. It reads each word with `forms.json` and the words around it, much as a tap does. `KEEP` and `DROP` in the script hold the few the reading gets wrong. A1 to B1 cards that are left without an example get a sentence from the lessons, read the same way.

`tools/own_examples.tsv` holds examples written for cards whose own examples showed another word, had a slip, or didn't suit the card's level, and for the many that had none. Those that Wiktionary has too, word for word or nearly, are also listed in `tools/wiktionary_examples.tsv`, so they stay credited to it. A meaning that holds only in a certain form (*l'homme* for mankind, *les restes* for leftovers, *se rendre* for to surrender) has an example of its own, beside the one for the main meaning. A row that shows a meaning marked *(France)* or *(Québec)* names that region in its fourth column, so that it is hidden with the rest of the other region's French.

`check_repo.py` fails when an example of a core or topic card has the card's word only as another word. Every example is spaced the French way before ? ! ; and :.

#### Notes on small words and numbers

A card spelled like a word of `grammar.json` or a number of `core.json` says so in a note when its meanings don't include that word's, so a learner who looks up *mille* doesn't meet only "mile". A noun or adjective card's note reads "Also the grammar word « personne »: nobody, anybody." or "Also the number « mille »: a thousand." An adverb card is the use with nothing after it (*il est parti avec*, *je l'avais fait avant*), and its note says that with a noun or a pronoun after it the word is the grammar word. The builder and `apply_frequency_fixes.py` both write these notes, and the second takes one out when its grammar word has left `grammar.json`.

#### Levels

Levels start from the frequency rank. The 800 most frequent words are A1, then come A2 up to rank 2,000, B1 to 3,500, B2 to 5,500, C1 to 12,000, and C2 above that. The levels are OuiLearn's own estimate, not an official CEFR list, because no free list of French words by CEFR level can be used here (FLELex, the best known, is CC BY-NC-SA).

Lexique's ranks come from film subtitles. Subtitles make crime and fantasy words (*parier*, *capitaine*, *victime*, *vampire*) look far more common than they are, and everyday words (weekdays, food, clothes, the house, shops, school, nationalities) far rarer. So the first four levels are sorted by hand, by what a learner at that level needs and not by rank alone, and the everyday vocabulary at C1 and C2 has been checked too.

- A1 is what a beginner needs to talk about themselves and their day (family, home, food and drink, clothes, the body, colours, the time and the date, the weather, the town, transport, and school), the commonest verbs and adverbs, and the words the A1 lessons use.
- A2 is everyday life more widely (travel, health, shopping, work and studies, hobbies, and feelings), and the common general words a beginner can wait for (*devenir*, *façon*, *cas*).
- The words of a French course sit where a course uses them and not where films do. The names of what a beginner is taught (*verbe*, *adjectif*, *pluriel*, *conjugaison*) and the first instructions (*cocher*, *relier*, *souligner*) are A1. Other school and grammar words are A2 when A1 and A2 courses, exams, or word lists use them (*consigne*, *terminaison*, *participe*, *trimestre*). Terms that only a grammar book needs stay higher.
- B1 has abstract and formal words (*subir*, *procédure*), familiar ones (*mec*, *boulot*), and what a learner needs to follow a film or the news. The jargon of crime series (*homicide*, *munition*) is B2.
- B2 has the words of an argument, a report, and working life (*critère*, *privilégier*, *partenariat*), and what is still everyday in French but late in a course (*grignoter*, *bouder*, *glaçage*). A word that only a novel, a law, or a trade needs is C1 or C2.
- Words that belong together sit at the same level or next to each other: a pair of opposites (*régulier*, *irrégulier*), a set (nationalities, ordinals, sports, instruments), the words of one family (*manifester*, *manifestation*, *manifestant*), and the France and the Québec word for one thing (*vide-grenier*, *vente-débarras*). An exception needs a reason, such as a member few people use.
- A card for a rarer part of speech of a common word (*nouveau* as a newcomer) sits where its own meaning belongs. The first meaning on the card decides: *le dessus*, the top, is B1, though *avoir le dessus* is harder. One that is dated, literary, or tied to a single phrase (*une bonne*, a maid; *filer doux*) is C1 or C2, so that it doesn't come soon after the basic word it looks like. So does a card whose rank comes from another word (*are*, the unit of area, is counted with the English word in subtitles).

When a lesson, a text, or a topic for the first levels uses a word, check the word's level against it, and its place in the level. Each change is a line in `tools/cefr_overrides.tsv` (`entry_id`, level, and the term with its old level). A level change keeps the learner's progress, since cards are stored by ID.

#### Order of new cards

New cards come in the recommended order unless the learner picks another one in Settings (**New card order**). It is written down in `tools/card_order/`, with two lists for each level: `B1-words.txt` for the cards of `frequency.json` and `topics.json`, and `B1-phrases.txt` for those of `core.json`. A list has one card id a line, in the order the cards come. `tools/apply_card_order.py` counts those lines and gives each card its `place`, which goes into the deck with the next build. The app takes from both lists in turn ([STUDYING.md](STUDYING.md#the-order-of-new-cards)). The `rank` of a word stays its frequency, which the other order and several pages use.

- A new card needs a line where it should come. A card that changes level moves to the other level's list. The build stops and names the card when a line is missing, is there twice, or is in the wrong list.
- A level opens with about 150 cards picked one by one: the words and phrases a learner who has just reached it meets first, some of them spoken and some for things you can picture.
- After those, A1 to B2 go from the most useful cards to those that can wait. Words that mostly come from films (*lieutenant*, *flingue*), slang, and rare things are near the end.
- C1 and C2 go on by frequency, with the words that came up from an easier level spread among the others. The single words of the core deck come after its expressions there.
- Words on one theme, words that look alike (*un rose*, *une rose*), and the countries are spread out, so that no two days are all about the police or all about nationalities. The countries don't come in the first third of a level.
- A word for France and its Québec partner are close together in the list. A learner meets their own region's word at that place and the other one at the end of the level, unless they don't study the other region. An informal word can come later than the neutral one. The everyday words of Québec (*dépanneur*, *laveuse*, *magasinage*) can come well before their partner: from A2 to B2, about one in six of the first expressions is one. A learner of France's French isn't affected, since those come at the end of the level.
- The small words (*je*, *avec*) come from the ninth card of the A1 expressions on, in turn with the numbers and the phrases a beginner needs first. They share every second card at first, so a small word put early pushes *deux* or *je voudrais* back. *Tu* and *vous* are well before *tu / vous*, which compares them.
- *Vingt* comes before *dix-sept*, *dix-huit*, and *dix-neuf*, which a learner who knows *dix* can work out. *Cent* comes before *soixante-dix* and the tens after it.
- A lesson's words come at about the time of the lesson. *L'addition* comes early at A1, since ordering at a café is one of the first lessons.

#### Adding words

To add words without changing the ones learners already study, build with `--extend`. It leaves every shipped entry exactly as it is and appends new words, in frequency order, until the deck has `--limit` entries.

- A new word never takes an ID that is shipped, retired, or renamed in `ids.json`, and never repeats a word in `core.json` or `topics.json`. New words keep the rank and level of this build.
- Crude new words are left out, not unlisted. A word labelled vulgar or listed in `tools/profanity_terms.txt` is skipped, and so is a meaning whose English gloss is crude (*astiquer* keeps *to polish* only).
- The deck's IDs leave accents out, so of two words that differ only by an accent, the rarer one is skipped (*marche* beside *marché*, *côte* beside *côté*). Those worth having are written by hand in `core.json` under IDs of their own (`marche-walk`, `cote-coast`).
- A rebuild without `--extend` leaves out every word whose spelling is a term in `core.json`, whatever its part of speech, apart from the numbers (*neuf* is also new, *mille* a mile), and every word that has a topic card. The noun *bête* (`lx-bete-noun`) would go because of the hand-written adjective. `IdRegistryTest` fails when a shipped ID disappears, and `--extend` never removes a word.

#### The lock

A full rebuild today does not give back the shipped file exactly. The sources have moved on since the deck was first built, so ranks and some meanings change, and the examples and alternatives carried over to merged cards exist only in the shipped file. So `tools/deck_lock/` keeps the reviewed values of every card: its term, part of speech, level, gender, feminine, labels, meanings, synonyms, antonyms, notes, and whether it is unlisted. It also keeps the feminine of the core and topic cards, and the cards a tap opens for each word of the lessons and texts. `check_repo.py` fails on any difference from the decks. After a change made on purpose, `python3 tools/lock_deck.py --update` writes the lock again ([MAINTAINING.md](../MAINTAINING.md#adding-words-or-rebuilding-the-deck) has the steps).

### topics.json

Built from `tools/topics/data.py`. Each topic has two lists:

- `words` names entries that already exist in `core.json` or `frequency.json`, by term (add `:nom`, `:verbe`, `:adjectif` to pick a part of speech) or by ID with a `#` prefix. A `#tp-…` ID can point at an entry that another topic defines, so a card shared by two topics is written once.
- `entries` are new cards that exist only in the topics deck.

`tools/topics/words.tsv` lists more cards of the other decks for a topic, one to a line (topic, ID, term). They come after the topic's own, and `build_topics.py` refuses a line whose ID has no card, is unlisted, or is in the topic already. A word belongs in a topic when someone learning that theme would expect it there. Rare words stay out, so few of them are C1 and almost none C2. The topic `countries` takes its countries and nationalities from `tools/countries.tsv`, and `places` has the cards of `tools/topics/places.tsv`.

The script refuses to add a card whose term already exists elsewhere, and one that repeats a hand-written expression from `core.json` written slightly differently (« en avoir marre » next to « en avoir marre (de) », « bon appétit » next to « bon appétit ! »), so nothing is learned twice. List the core entry by its id instead.

Cards from the topics deck are only studied when their topic is focused, or in a session started from that topic. So a card that every beginner needs doesn't stay there: the A1 cards of the topics (*avoir … ans*, *il fait beau*, *numéro de téléphone*) are in `core.json`, and their topic lists them by ID. Only places are left at A1. A card moves with its ID, and the learner's progress goes with it.

The topic `everyday-quebec` has no cards of its own. It gathers the everyday words of Québec from the other decks, for work, shops, meals, the house, and the winter, with about twenty that both regions use.

#### Places in France and Québec

`tools/topics/places.tsv` has a row for each place, 38 in France and 38 in Québec. A place is there because its name teaches some French: an article (*la Seine*, *les Laurentides*), a preposition (*en Bretagne*, *au Havre*, *dans Charlevoix*, *sur la Côte-Nord*), or a word for its people that can't be guessed (*trifluvien*, *malouin*). Being famous isn't enough. A few large cities are A1 or A2, and most of the rest are B1 or B2. Keep the two halves the same size.

| Column | What goes in it |
|---|---|
| `region`, `kind` | `fr` or `qc`, then city, region, island, river, mountain, or landmark. They aren't on the card |
| `id`, `term`, `level` | The ID without its `tp-`, and the name without its article, unless the article is part of it (*Le Havre*) |
| `gender` | `m`, `f`, `mpl`, or `fpl`. Empty for a name French uses with no article, such as a town |
| `where`, `from` | How French says *in* and *from* it: *au Havre*, *du Havre*. The build makes the examples and the first note from them |
| `also` | Other ways to say either that are right as well, separated by `; `. They aren't on the card |
| `english` | Its names in English, separated by `; `, with *the* where a sentence needs it |
| `note` | The word for its people, and what is worth knowing about the name |
| `example`, `example_english` | Only for a river, a mountain, or a landmark, which nobody lives in |

The examples of a place are those of a country, *Mon cousin vient de la Gaspésie* and *Ma cousine habite en Gaspésie*, and say nothing about it. Write the same way of a place of the First Nations or the Inuit, with the name its people use (*wendat*).

The gender of a town varies in French (*Montréal est beau*, *Montréal est belle*), so its card has none and shows the name alone. A name and a common noun spelled alike are two words, *la Manche* and *une manche*: a tap goes by the capital, and by the words around it where learners write a capital too many or leave it out (*du bon Champagne*, *à paris*) or the name is a person's (*Dr Laval*, *l'université Laval*, *la rue Sherbrooke*). In a text all in capitals, *LA RÉUNION*, *MANCHE*, and *CHAMPAGNE* are the ordinary words, since the place is the rarer one there. *Le Havre* is found in *au Havre* too.

Prepositions follow the Office québécois de la langue française for Québec. Its pages, Usito, and Wiktionnaire give the words for the people. The city of Québec has no card of its own, because the country card `quebec` has both.

#### Slang and texting

The *Slang and modern expressions* and *Texting and online life* topics go out of date fastest, so they follow stricter rules:

- Every slang card has a register (`familier` for casual, `populaire` for slang that sounds rough or very young) and a note on who says it, how edgy it is, or whether it is going out of fashion.
- A word is tagged `fr` or `qc` only when it is typical of that region, and the note says how it is heard in the other one. Québec-only cards name the word everyone else uses, as a variant with a link to its card, or as a synonym where it has none, as everywhere in the app.
- Abbreviations use `pos: "abréviation"` with the full form in `definition`.
- Review this list at each content update. Drop or relabel anything that has started to sound dated, and add words only once they are in common use, not when they first trend.

### mistakes.json

Common mistakes for English speakers, written by hand. Each mistake has:

- an `id`, a `level`, a `title`, a one-line `summary`, and an `explanation`
- a `category`, one of the `categories` at the top of the file: calques (*said the English way*), verbs and their prepositions, false friends, grammar, and words that sound alike (*a* or *à*, *ces* or *ses*, *conjecture* or *conjoncture*)
- some `examples`, each with `wrong`, `right`, and `en`. An example the summary doesn't fit also has a `note`, which its sentence card shows instead.
- at least two `drills`. A drill with `choices` is multiple choice. Without them it is typed, and `accept` lists other correct answers. `why` is required. It is shown after every answer and should say why the answer is right and, for multiple choice, why the other choices are wrong.
- an optional `practice` (`tenses`, as `VerbTense` names, `gender`, `small_words`, `which_tense`, and `topics`), which adds a **Practise it** row that opens Conjugation in those tenses, Le or la, Small words (`small_words`), Which tense? (`which_tense`), or the words of a topic, as for lessons below. The page of a topic named there leads to the mistake.
- `words`, the IDs of the cards it is about, and `grammarWords`, the grammar words it is about by their terms. The pages of those words lead to the mistake.
- `"verbatim": true` if its examples must not be re-spaced for the learner's region (the punctuation lesson)

Write French in France style, with a space before ? ! : and ;. In French and in English, use the apostrophe and quotation marks the keyboard types (' and "). The app adapts the spacing for Québec and shows ’, ‘ ’, and “ ” on screen. Typed answers ignore case, punctuation, and hyphens, and accept missing accents with a warning.

Mistakes have no scheduling state of their own, but their IDs are part of the IDs of their sentence cards (`mk-…`, see [sentences.json](#sentencesjson)), so keep them stable.

### gender.json

The le or la trainer, written by hand.

`endings` lists word endings that point to a gender (`m` or `f`), each with a `strength` (`always` or `usually`), a few `examples`, and the `exceptions` (`term`, `gender`, and a short meaning in `en` and `fr`). An exception whose card is C1 or C2 also has a `level`, so the app shows it only to learners who turn on the rarer exceptions. The test checks that the level matches the card. An ending can have a `note` (`en` and `fr`), shown with the rule, for what the count doesn't say. For example, -eur is masculine for jobs and machines and feminine for qualities and feelings.

`doubles` lists words that change meaning with their gender, with both senses in English and French. With the interface in French, the French meaning is shown as a clue before the learner answers. So write it like a dictionary definition, without an article or a pronoun that gives the gender away (« ce qui couvre le corps », not « elle couvre le corps »). The tests check this.

Endings are matched longest first, on the first word of a noun. In a hyphenated noun, a prefix or an adjective in front (sous-, demi-, arrière-, grand-, belle-) is passed over, so *la belle-famille* goes by *famille*. mi- and semi- are not, and give no hint (*la mi-temps*, *le semi-remorque*). A noun that starts with a verb (*le porte-monnaie*, *le lave-vaisselle*) has no ending rule. The lesson and the trainer say instead that these are masculine, and *la garde-robe* is the exception.

`GenderTrainerTest` checks every ending against the gendered nouns in the bundled decks, and again against the nouns Le or la asks. `always` must hold for 97% of them and `usually` for 85%, so an ending that splits closer than that (such as -e, -ère, or -ole) can't be added. An ending also needs at least five nouns in the decks. A smaller group goes in the note of a related ending instead, as -tié does under -té and -aume under -ôme. -eur is the one exception, because its note says what decides. The test also checks that every exception really breaks its rule and agrees with the deck's gender.

Le or la asks the masculine and feminine word cards. It leaves out slang and vulgar words, nouns whose note says the other gender is also accepted (*interview*), nouns for a person listed in `PERSON_NOUNS` (*un serveur*, *une serveuse*), and a masculine noun spelled like an adjective with its own feminine (*un ouvrier*, *une ouvrière*), since that noun names a person of either sex. `THING_NOUNS` in `GenderTrainer` lists the ones that name a thing (*le plan*, *le feu*), which are asked (*le décolleté*, *le sous-entendu*). A feminine noun spelled like an adjective (*la rose*) and a noun spelled like a verb or an adverb (*le dîner*, *le bien*) are asked too, apart from `SKIPPED_NOUNS`: grammar words that are rarely nouns (*le peu*, *le tout*), a literary sense (*la superbe*), and verlan (*la reum*).

The practice rounds draw everyday nouns from the decks, plus about four exceptions and two doubles. The nouns are masculine or feminine words at the learner's levels, without those of the other region. They are the nouns the paragraph above says Le or la asks. From B1 most of the nouns and exceptions are near the learner's level, by the level of their cards. Missed words are remembered on the device and come back first in the next round.

### small_words.json

Built by `build_small_words.py` from four tables. `tools/small_words.tsv` has the questions, one to a line: the group, the level, the sentence with `___` for the gap, the right answer (two with ` ; ` between them, and `-` when no word belongs there), the reason, what the reason is about, and the English. `tools/small_words_reasons.tsv` has the reasons in English and French, with `{x}`, `{y}`, and `{a}` for the words of the question and its answer. `tools/small_words_picked.tsv` says why a wrong word is wrong, and a learner who picked it sees that under the reason. In the group `order` the word is the wrong tile. Where that makes good French with another meaning (*Ne vous y faites pas*), the sentence must not be right for the English. A line of the group `order` is a whole sentence with a wrong tile. Its answer is empty, or has the other right orders of the words (*Demain, je vais lui parler*). The app makes every hyphen a tile of its own and starts the first word with a small letter, so the wrong tile has neither, and no sentence starts with a name.

- The words around the gap have to be known at the level of the line, and the rule has to be the one its group has taught by then.
- Only the answers given may be right. Where another choice makes good French, add it as a second answer, or let the English or another word settle it.
- The first answer is the usual one, which the sentence shows afterwards.
- A note on a wrong word says what it would mean in the sentence, or when it is right, with an example. The reason has said why the answer is right, so the note doesn't repeat it. Where the reason has said it all, both texts of the note are `-`.
- The column `for` says where a note goes: a whole sentence, what the sentence is about (the first word of that column in `small_words.tsv`, such as *penser*), a reason, or a right answer. The app shows the most exact note, in that order, and one with nothing in `for` when there is no other. Most mistakes need one note for the reason, so write one for a sentence only where the others would be false or miss the point.
- French stands in guillemets in the reasons and the notes, in English and in French, also when it is one word (*« Qui » is the subject*). Without them, *qui* or *on* reads like a part of the explanation.
- `{x}`, `{y}`, and `{a}` work in notes too. For the countries, `for` has the names of `PlaceReason`.
- A word that isn't offered can have notes as well, for a learner who types it (*qui* for *ce qui*). It then counts as a mistake in every question of its group, so list the sentences where it could be right in `tools/small_words_open.tsv`: *le* in *Je mange ___ pain*, *quoi* in *le stylo avec ___ j'écris*. Go through all of the group's questions before you add such a note, and through all of its words before you add a question.
- The choices come from the script (`CHOICES`), by group and reason. They take the form the next sound asks for, so *me* is offered as *m'* before a vowel.
- A sentence can't be in a lesson or a common mistake already.

The script stops at a line that breaks one of these it can see: an answer that isn't among the choices, a sentence that is there twice, a reason without a text, a wrong word without a note, a note that no question shows, or a group that no lesson and no common mistake leads to. The questions on countries aren't in the table. They come from `tools/countries.tsv`, through `places.json`.

### which_tense.json

Built by `build_which_tense.py` from the files in `tools/which_tense/`. The stories are in one file for each level, `a1.txt` to `c2.txt`. A story starts with `@` and its ID (`si-b1-04`: the group, the level, and a number), then has the French on one line and the English on the next, after `=`. A gap holds the verb, its forms, the reason, and, if the story has one, the word that points to the tense:

```
{Je traverser | =imp Je traversais | ~pc J’ai traversé | -pres Je traverse | ongoing_when | quand}
```

- `=` is the usual form, which the story keeps for the gaps after it. `~` is a form that is right too, and `-` a wrong one.
- A tense can carry a name of its own (`~imp:narr`), for a line that the plain tense doesn't have.
- A story that starts with `@@` has no gap. It has two or three sentences that are all right, each with its tense and what it means in English and in French, and the question gives one of the meanings.

Four tables have the lines a learner reads. The script finds the most exact one for each form and writes it beside the gap:

| File | What a line says |
| --- | --- |
| `reasons.tsv` | why the usual tense fits, by the name in the gap |
| `meanings.tsv` | what a tense that is right too would mean there |
| `picked.tsv` | what a wrong tense would say |
| `cues.tsv` | which tenses a hint word usually goes with |

- Every tense that careful French allows in the gap is marked `~`, with a line on how the meaning changes. A form that some speakers would accept is no wrong choice: leave it out.
- The story has to settle the tense, in the French or in what happens. The English helps only at the end.
- A form agrees with its subject and with an object before it. `WhichTenseTest` checks each one against `FrenchConjugator`.
- A verb that starts with « je » has it in the gap, since the form can make it « j’ ».
- The hint is a word that stands in the story. It is shown after the answer and never before.
- Tenses keep their French names in both languages.

`compare_story.txt` is the story of **Compare the tenses**, with each verb between asterisks. `compare.tsv` has its tenses: the part of the page, the tense, a dot or a line on the timeline, an example, what it says, and the words it often goes with.

The script stops at a gap without a usual answer or a wrong one, a form that is there twice, a reason or a line that is missing or never used, a hint that isn't in the story, and a group that no lesson and no common mistake leads to.

### lessons.json

Built by `build_lessons.py` from the Python files in `tools/lessons/`, using the helpers in `tools/lessons/model.py`. The lessons on situations and expressions are in `a1.py` to `c2.py`, and most of those that take one grammar point are in `grammar.py`. The level and the place of every lesson come from `COURSE` in `tools/lessons/order.py`, not from the file it is in. Edit the Python files, not the JSON. Each lesson has:

- an `id` (`a2-restaurant`), a `title` and `goal` in English and French, and a `tip`
- `words`: deck terms, or `#id` when a term is ambiguous
- key `phrases`: `fr`, `en`, an optional `note`, and an optional `accept`
- `sections`: a title in both languages, a short explanation, and at least three examples
- a `dialogue`: speaker, French, English, and an optional `accept`
- `exercises`:

  - `gap`: a sentence with one `___`, its translation, `choices`, and the `answer`. `accept` lists other words that fit, for a learner who types the gap (*manqué* for *raté*); none of them may be a choice.
  - `reply`: a `line` someone says (with `line_en`), and the right answer among `choices`.
  - `build`: put the shuffled words in order. `extra` adds decoy tiles, and `accept` lists other orders of the same words that are right too.
  - `translate`: type the French for `en`. `accept` lists other correct answers.

**Another round** also asks for the lines of the phrases, sections, and dialogue, to be rebuilt from their words. `accept` on a line lists the other orders that are as good (*J'ai vécu pendant deux ans à Québec*), as a list at the end of the line in the Python files. The learner sees them as “Also correct”, so leave out an order that is only just possible. A key phrase's card takes them too.

The app shows multiple-choice answers in a shuffled order, different on each try, so the order in the file doesn't matter. Every exercise needs a `why`, shown after each answer, that says why the answer is right and, for multiple choice, what is wrong with the others. In a reply, make one wrong choice about as long as the right one, or it can be picked by its length. Tenses and moods keep their French names in the English text, with a short hint where a lesson or a mistake first names one (*subjonctif (subjunctive)*, *imparfait (past, a description or a habit)*). A rule about a word before a vowel also names the silent h. The build script checks that the words exist in the decks (hand-written entries are preferred over the frequency list), that choices contain the answer, that a gap has exactly one blank, and the France-style spacing. `LessonsTest` checks the rest: at least ten lessons per level, and in each lesson twelve examples, seven exercises, a four-line dialogue, and every exercise type.

`tools/lessons/related.py` links every lesson to the situations and common mistakes on the same point, and the build fails on a lesson missing from it. `tools/lessons/order.py` holds the course. `COURSE` lists every lesson once, under its level and in order, and the build fails on a lesson missing from it. `AFTER` lists the lessons each one builds on, which the suggestions wait for: counting comes before prices, and « le » and « un » before the family. Each of those must come earlier in the course. Put a new lesson after those that teach the grammar its sentences use, and before the first one that uses its own. `tools/lessons/points.py` says which grammar point a lesson teaches, or that it has none (see [points.json](#pointsjson)).

`tools/lessons/practice.py` lists where else a lesson can be practised, written to the lesson's `practice` and `teaches`. The lesson page shows the first as a **Practise it** row of links, all of them practice beside FSRS:

- `TENSES` opens Conjugation with those tenses for that visit, and leaves the learner's own tenses as they were.
- `GENDER` opens a round of Le or la, for a lesson whose words follow the noun's gender.
- `PHRASES` names expression, construction, and linking-word cards by their exact term in `core.json`. The build sorts them by trainer, and that trainer asks them first. A trainer needs at least three (`MIN_PHRASES`), or the build fails.
- `SMALL_WORDS` opens Small words on a group (`y-en`), or on the part of it that the lesson teaches: some of its answers (`qui-que/qui/que/où`) or some of its reasons (`order/command`).
- `WHICH_TENSE` opens Which tense? on one or more groups (`imparfait-passe-compose`).
- `TOPICS` names topics whose words go with the lesson.

`TEACHES` lists the words from `grammar.json` that a lesson is about, so a grammar word's page can list **Lessons that teach it** before the lessons and texts that only use it. Link a phrase card or a grammar word only where the lesson teaches it or practises the same point.

A construction says in its note what follows it (infinitive, subjunctive, indicative, or a noun) and what it is easily confused with. When two constructions can answer the same question, name one as a synonym of the other or add the pair to `Interchangeable.kt`, or the trainer can offer it as a wrong choice. One made of small words (*que de*, *être à*) also needs a look at where it is found in the texts: `Expressions.kt` has the rules that tell it from the same words by chance.

Idioms are taught in lessons by family, such as *b1-coup*, *b2-body-idioms*, and *c1-number-idioms*, with the cards named by `#id` in `words`. Such a lesson teaches one idea the idioms share: which small word never changes, who is listening, or what a colour or a number stands for. An idiom said in one region only goes in a section, with its region in the translation, and not among the `phrases`, which become cards. `FAMILIES` in `tools/lessons/related.py` names the families a lesson teaches. The lesson then leads to them in Browse, and they lead to the lesson. The build stops if a lesson teaches fewer than two cards of a family it names.

Write like a person talking: short sentences, real situations, and the French people actually say at that level (*on* rather than *nous* in speech, dropped *ne* in casual lines, and Québec forms where a lesson is about them). Lesson IDs are stored with the learner's scores, so don't rename them. A lesson that moves to another level keeps its id, so `b1-childhood` is an A2 lesson. To move one, change its place in `COURSE`. Then check that its sentences use only grammar taught before it, and that `AFTER`, the levels of its key words, and the cards it names in `practice.py` still fit.

### points.json

The grammar points: one entry for each piece of grammar the lessons teach, such as the « imparfait » or « pronoms COD », with everything in the app that goes with it. `build_points.py` builds the file from `tools/lessons/points.py`, after the lessons and the texts. Edit the Python file, not the JSON.

The file has `groups` (an `id`, a `title`, and a `title_fr`), in the order to list them, and `points`. Each point has:

- an `id`, which is stable like a lesson's, its `group`, and a `level`. The script gives it the lowest level of its lessons.
- a `name` in French, in lower case, and a `name_en`. Tenses and moods have no `name_en`, since the app names them in French, and neither has a name that is the same word in both languages. Both have 32 characters at most, to fit on one line of a small phone.
- a `hint`: a few English words for someone who doesn't know the name
- `search`: other names people look it up by, in either language, never shown. They include those of Québec schools (« déterminant » for an article, « complément direct » for the COD) and the ones in English grammar books. Accents, capitals, a plural "s", English spellings, and the same words in another order needn't be repeated. A misspelling an English speaker is likely to type, such as "subjonctive", can go here.
- `lessons`: the lessons that teach it, in the order of the library, so the first is the one to open first
- `also`: lessons that touch on it on the way to something else. The script puts them in the order of the library.
- `mistakes`: common mistakes about it
- `tenses`: what Conjugation can ask for it, by the names in `VerbTense`
- `texts`: reading texts that show it, the easiest first. Each has a text's `id`, a `quote`, and the number of its `paragraph`, counted from 0 over the whole text. You write the first two, and the script finds the paragraph.
- `said` and `said_fr`: those of its lessons whose title and goal already say the point, in English and in French. The lesson list names the point beside the other lessons only. The script finds a lesson that has every word of the point's name, in any order and with any ending ("Add emphasis" says "adding emphasis"). One that says it in other words ("Ask the time" for "telling the time") goes in `SAID` or `SAID_FR` in `tools/lessons/points.py`. A term the learner may not know, such as "negation" beside "Say never, nothing, nobody", is worth naming. So write a goal that says what the learner will be able to do ("Suggest what someone should do.") and leave the name of the grammar ("conditionnel") to the label, unless the goal is unclear without it. The hint in English on a tense then goes in the tip.

Fields with nothing in them are left out. The rules the script checks:

- Every lesson is either in the `lessons` of one point or in `NO_POINT`, the list of lessons that teach words, phrases, or a situation and no grammar of their own. A new lesson goes in one or the other. Don't stretch a point to fit a lesson: a lesson without one is fine.
- Every lesson, mistake, and tense named exists, and `lessons` is in the order of the library.
- Every quote is in its text word for word, and in one paragraph only.

Choose a quote that shows the point as the lesson explains it. A real sentence can break the lesson's rule (« il semble que » with the indicative, in a poem), and that one belongs elsewhere.

### sentences.json

The key phrases of every lesson and the right examples of Common mistakes, as cards of type `sentence`. `build_sentences.py` builds them from `lessons.json` and `mistakes.json`.

A lesson phrase's id is `ls-`, the lesson id, and the first words of the phrase. A mistake example's id is `mk-`, the mistake id, and its first words. Editing a phrase's later words keeps its card. Rewording its start makes a new card and leaves the old one in place for learners who started it. Sentences are unlisted, take their source's level, and have the source as their first tag (`mistake:` before a mistake id). The Québec, casual, slang, and older-French lessons set the region or register (`REGION` and `REGISTER` in the script). `PHRASE_REGION` and `PHRASE_REGISTER` give them to single phrases of the other lessons, by card id (« On bosse demain. » is said in France). A mistake example's note gives the mistake's summary and the wrong form.

A card's `synonyms` hold the other sentences a typed answer may give. They come from six places. The other ways to ask a question, with « est-ce que » or the verb first, need no row (`QuestionForms`):

- Where a lesson's translate exercise asks for the same phrase or accepts it, the exercise's other answers. So an answer the lesson accepts is accepted on the card too.
- The phrase's own `accept` in the lesson, the other right orders of its words.
- `tools/sentence_address.tsv` (card id, tab, sentence), where the English "you" doesn't say whether tu or vous is meant. It gives the sentence with the other one. Where the sentence agrees with vous, it also has vous meaning several people (« Vous êtes libres jeudi ? »), unless the English says one person. Cards where the sentence settles it stay as they are: a shop, a waiter, an office, a formal letter or a presentation, a cue such as "(polite)", familiar or Québec speech, and quotations.
- `tools/sentence_gender.tsv`, where the English doesn't say who speaks or is spoken to. It gives the sentence said by or to a woman (« Je suis prête, et toi ? »), or the masculine for a card written in the feminine. It covers each mix of tu, vous, and gender that a card needs, including vous for a group of women (« Vous n'êtes pas obligées de venir »). Cards whose English says who it is, such as "(to a woman)", keep one form.
- `tools/sentence_numbers.tsv`, for a card written with figures or with a time such as « six heures et quart ». It gives the figures spelled out (« le trois mai », « le premier juin », « dix-huit heures ») and the other clock form (« six heures quinze », « 6 h 15 »).
- `tools/sentence_wordings.tsv`, the same thing in other words (« De quoi ça parle ? » for « Ça parle de quoi ? »), for a phrase that no translate exercise asks for. Before a translate exercise is replaced, move its accepted answers here, or the card loses them.

Sentences join the new cards only when the learner passes their lesson or misses a drill of the mistake (with *Sentences as cards* on).

### vocabulary_check.json

The words of the vocabulary check in setup, built by `build_vocabulary_check.py` from `frequency.json`. There are twenty words a level, evenly spread by rank, and each check draws three or four of them (none at C2, which is what's left for someone who knows C1). The script leaves out:

- cognates and words spelled like English ones
- the look-alikes and false friends in the script's `LOOKALIKES`
- slang and familiar words
- terms already taken at an easier level, and terms another card teaches at an easier level (*avoir* the noun is C1, the verb A1)

Each level's list is cut into twenty equal stretches by rank. Each stretch gives the word nearest its middle that isn't left out, so adding a word to `LOOKALIKES` changes only its own stretch. `VocabularyCheckTest` checks that every level has enough words and that each is still in the frequency deck.

### reading.json

Built by `build_reading.py` from the files in `tools/reading/`:

- `originals.py` and `originals_more.py`: literature as published (fables, songs, poems, plays, stories, and novel openings).
- `ideas.py`: philosophy, ethics, politics, and law, from France, Québec, and Canada.
- `long_reads.py`: whole stories too long for one sitting, read a page at a time.
- `originals_women.py`: originals of every kind by women writers, from Marie de France to Colette, including the long read *La Belle aux cheveux d'or*.
- `retold.py`, `retold_more.py`, and `retold_women.py`: retellings in simple French, written for OuiLearn after public-domain stories.
- `written.py`: everyday texts written for OuiLearn (notes, messages, small ads, menus, notices, conversations, letters, and short accounts), credited to OuiLearn.
- `written_more.py`: more texts written for OuiLearn, credited the same way: short stories at A1 and A2, and today's French from B2 to C2 (emails, articles, a review, an opinion piece, an interview, a podcast, a story, and an essay).
- `culture.py`: short texts about life in France and Québec and what people there grew up with, credited to OuiLearn (see [Culture](#culture)).
- `authors.py`: the one sentence on an author's record that ends the note of each of their texts (see the end of this section).
- `glossary_cards.py`: the card a glossary word opens, by text, where the app can't tell it from the meanings (see the glossary below).
- `glossary_forms.py`: how a text writes a glossary entry that the app can't find by its term, such as an expression with a conjugated verb.

Each text has these fields:

- `id`, `level`, `title`, and `title_en`
- `kind`: `original`, `retold`, or `written`
- `author`, `work`, and `year`
- `form`: fable, tale, story, novel, poem, song, play, letter, speech, essay, law, press (articles, reviews, opinion, interviews, and podcasts), or everyday
- `theme`: `literature`, `ideas`, `rights`, `everyday`, or `culture`
- for a text about culture, `culture` (`life` or `classics`) and `hook`, the line in English on its card
- an optional `region`: `fr` or `qc`. The library files texts without one under France.
- `licence`, left out for the public domain
- an optional `note`
- `paragraphs` and a `glossary`
- `lessons` that practise what the text uses, and `topics` (Arts and culture by default). `tools/reading/topics.py` gives most texts their topics, and a topic's page leads to its texts. List a topic only when the text uses a good number of its words or is about it.
- `questions`, which a text about culture can leave out

The library filters on kind, form, theme, region, and length, and searches the titles and the author. Its sort by author reads the last name from `author`, after a title such as *Madame* or *Comtesse de*. Some authors need to be listed in `ReadingLibrary` (`SURNAMES`, `NOT_A_PERSON`): one whose last name is several words (*Leprince de Beaumont*), one who is known by a whole name (*Marie de France*), or one that is not a person (*République française*). A pen name is credited with the real name in brackets after it, *Fadette (Henriette Dessaulles)*, and sorts by the pen name.

A paragraph has `fr` and `en`. Poems keep one stanza per paragraph and their line breaks as `\n`, with the same number of lines in both languages.

A paragraph can have a `footnote`, French shown under the paragraph in small italic type, with or without the English, for a line that isn't French. It names the language and gives the French, using the printed edition's own translation where there is one (the Provençal ending of *La Chèvre de M. Seguin*). The English of such a line and the text's note say which language it is, and what it is when learners may not know (Provençal, the regional language of Provence).

An original printed in the spelling of the 16th or 17th century (Louise Labé, Marie de Gournay) has the same words in today's spelling as the footnote of each paragraph, starting « En orthographe d'aujourd'hui : ». Its glossary gives the old forms. Later old spellings, such as « étoit » for « était » in an edition of 1814, are only glossed.

A paragraph with a `page` starts a new page there (a name, or `""` for none). Such a text is a long read, shown a page at a time with its contents. No page may take more than ten minutes at 80 words a minute. A cut in an original is marked « […] ».

The `glossary` covers words the decks don't have, or have with another meaning: old and literary words in the originals, and everyday, familiar, or Québec words in the written texts. An entry is either in the form the text uses (« envièrent ») or in a dictionary form:

- an infinitive, with « se » and a final « de », « à », « en », or « sur » if the sense needs them (« se faner », « convenir de »)
- a past participle (« embaumé »)
- a noun or adjective in the singular

With a dictionary form, the reader shows the entry on every form of that word in the text. A term copied from the text only matches that spelling. An expression around a verb (*tailler sa plume*) isn't conjugated by the app, and neither is the feminine of an adjective worked out, so `tools/reading/glossary_forms.py` gives the words the text has (*taille encore ma plume*). The build adds them to the glossary item as `forms` and refuses a form the text doesn't have.

The sheet that opens is headed by the term, or by its card where it has one. `WordMarksTest` fails on an expression that nothing in its text opens. `WordMarkerTest` checks that every word of every text, apart from names, has a meaning from the decks or the glossary. It also checks that no glossary entry goes unused.

A glossary word that is a card of the decks opens that card, with the glossary's meaning under it as **In this text**. The app takes the card it reads for the word in its sentence (*sèche* in *il sèche la terre* is *sécher*, not *sec*). It opens that card in two cases:

- when the glossary names the card's word in brackets (*pousse*, "grows (pousser)"; "deserved (mériter, imperfect subjunctive)")
- when any of the card's meanings, not only the first, shares a word with the glossary's, plural and verb endings aside ("cherries" and "cherry (fruit)", "grows" and "to grow")

Small words such as "the", "here", or "not" don't count, so *point* glossed "not" stays the text's own. The rules are in `GlossaryCards` (`core/src/commonMain/kotlin/app/ouilearn/core/reading/GlossaryCards.kt`).

Where the meanings don't show it, `tools/reading/glossary_cards.py` names the card by text and term (*fade*, "dull, flat", is the card for tasteless; *tonne*, "thunders (tonner)", is *tonner* and not the noun). A card named under its dictionary form covers every form of it in that text, also one the decks read as another word there (*mousser* in *Le Dormeur du val*, whose *qui mousse de rayons* the decks read as the noun).

A card named with its article is that noun only: *le bien*, wealth, in *La Princesse de Clèves* leaves *il voyait bien* to the adverb. It can also give an empty card to keep the text's meaning when the decks only have another word with that spelling (*brève*, short-lived, beside the noun *une brève*).

The build adds it to the glossary item as `card`. It refuses a term the text's glossary doesn't have, or a card no deck has. `GlossaryCardsTest` checks that the cards exist, and `WordMarksTest` checks that no glossary word keeps the text's meaning where its card means the same.

Comprehension questions sit with each text under `questions` (for the first texts, in `tools/reading/questions.py`, by ID). Each has `question` in French and `question_en`, three `choices`, the `answer`, and a `why` that quotes or points to the line that answers it. A short text has two or three. A long read has up to two a page, each with the `page` (counted from 0) it is asked after. From A1 to B1 the questions use *est-ce que* and the text's own words. One wrong choice is about as long as the right one and comes from the text, so that nobody can answer by length alone. `ReadingTest` and `LessonsTest` fail if the right answer is the longest too often. The build checks the choices and the pages.

#### Culture

**Culture**, in Reading, has the texts of `tools/reading/culture.py`, two from `written.py`, and the jokes of `tools/reading/jokes.py`. They are for people who want something fun to read, so they teach through what happens in them.

- A text tells one small scene or story with people in it, in about 100 to 250 words, and ends on something to smile at. It runs from A1 to B2. The facts go in the `note`, and each is looked up before it is written.
- `life` is what people do, eat, and celebrate. `classics` is the books, films, songs, and programmes they grew up with. Each has texts from France and from Québec.
- The people in a text are themselves, not examples of the French or of Quebecers. A habit is what many people do, and the text or its note says so when others don't.
- A song, a film, or a book that is still protected is told about in our own words, without its lines.
- The `hook` says in English what the text is about, without giving its end away.

`jokes.json` is built by `build_jokes.py`. A joke has `ask`, `answer`, their English, and `why`, which says what makes it funny, mostly a word heard two ways. A tongue twister has only the line and its English. Leave out jokes about a people, a region, a body, or a religion, and those that need more than a sentence to explain. A learner gets the jokes up to their level, and at A1 those of A2 too.

The texts of a level ship as a path through it, and the library's suggested order follows it. Texts written or retold for learners come first, then the originals, each group shortest first, and long reads last.

Retellings go from A1 to B2, and written texts from A1 to C2. Originals start at B2, apart from songs and pieces of 160 words or fewer at B1 (`ReadingTest` checks this). Every level has at least nine texts.

Licences:

- Public domain: the author died more than 70 years ago, was not declared « mort pour la France », and the text was published before 1931. Such a text is in the public domain in France, the EU, and the US.
  - The « mort pour la France » condition matters. French law (Code de la propriété intellectuelle, article L123-10) protects those authors' works for 30 more years, so Saint-Exupéry, who died in 1944, is still protected in France.
  - In the US, works published in 1930 became public domain on 1 January 2026, 95 years on, and each January the next year follows. Raise the year here, in `tools/reading/originals.py`, and in `ReadingTest`, which checks it.
  - Copy the text word for word from a printed edition transcribed on French Wikisource, and keep its spelling and punctuation. Name that edition in the text's `edition` field. The build refuses an original without one, and the reading screen shows it under the credit.
  - Correct only an obvious slip of the transcription or of the printer, such as a stray punctuation mark, or « J'ai trouvai » where the same page has « J'ai trouvé ».
- `licence-ouverte-2.0`: a French official text from Légifrance, reused under Etalab's Licence Ouverte 2.0. The text's `source` names where it comes from and the date of its version, as the licence asks, and the build refuses one without it.
- `canada-federal-law`: a law published in both of Canada's official languages, such as the Canadian Charter of Rights and Freedoms. Both languages are the law's own wording, copied from the Justice Laws Website under the Reproduction of Federal Law Order. The credit says so instead of calling the English a OuiLearn translation. Québec's own laws are not included, because reproducing them needs a licence from the Québec government.

Retellings, written texts, and every English translation are new writing under CC BY-SA 4.0, like the cards. Below B2, retell a story in your own words rather than simplifying the original line by line, and keep the moral or the famous line if there is one.

The `note` gives a text's significance and context in a few plain sentences: where it comes from, why it mattered, and what people argued about. When an author's record includes something a reader would want to know, such as antisemitism or abandoning their children, one factual sentence says so, with no verdict around it. That sentence is written once, in `tools/reading/authors.py`. The build adds it at the end of the note of every text by that author, after `Author controversy:`. The build refuses a note that already has it, and `ReadingTest` checks that it is the same on each of the author's texts. Texts with explicit content are left out. Every text is credited on screen and in `NOTICE.md`.

### grammar.json

The small words of the language, which a tap explains: articles, pronouns, possessives, relatives, conjunctions, negation, quantifiers, prepositions (and phrases such as *à cause de*), and a few interjections. The numbers are cards of `core.json`, apart from *un* and *une*, which are here as the article. Each has a `term`, its meaning in `en` (with a short French example where the word has several uses), optional other spellings in `forms` (*d'* for *de*), an optional `note` on how it is used, and an optional `card`. Most of these words are taught in lessons rather than as cards. The 32 that a beginner needs to say anything at all (*je*, *avec*, *où*, *chez*) also have a card in `core.json`, whose ID starts with `mot-`, and `card` names it. *Mon* and *ma* name the same one. *Le*, *de*, *à*, *y*, and *en* have none, because no single English word says what they do. Tapping one of these words in a lesson, a situation, or a story shows this meaning instead of a card. The file is written by hand. Keep meanings short and write examples in France style.

### forms.json

Every inflected form of the words in the decks, so a tap on *yeux* finds *œil*, *va* finds *aller*, and *suis* finds *être*. Lexique files a few prefixed words under the plain one (*ultraconfidentielle* under *confidentiel*), but a noun, adjective, or adverb keeps only its own forms. Generated from Lexique 4.15 and `tools/forms_kept.tsv` with `python3 tools/build_decks.py --lexique Lexique4.15.txt`. Run it after adding or removing words.

`tools/forms_kept.tsv` holds the reviewed order of a form's readings where it differs from Lexique 4.15's counts. For example, *puis* is *then* before it is a form of *pouvoir*, and a card's own spelling, or a noun or an adjective, comes before a verb form spelled the same (*absorbant*, *joues*, *critique*). A few rows add a second reading that Lexique doesn't give (*princesses* under *prince*). A row is the form's whole list and wins over Lexique. A reading that Lexique gives for a card the row doesn't name is added by frequency. The script builds the same file from the same Lexique file every time. With a newer Lexique, `lock_deck.py` reports the readings that change, and a row here keeps one as it was.

Lexique 4.15 counts film subtitles only, so it lacks most of the literary verb forms the reading texts use (*confiât*, *égarèrent*, *aboutîmes*). They are not in `forms.json`. Instead, when the app builds its index of words, `WordMarker` asks `FrenchConjugator.wordForms` for every one-word form of each verb in the decks, including the imparfait du subjonctif and the agreements of the past participle. It reads a form that no list gives as that verb. Such a reading comes after the ones `forms.json` lists, so it never changes which card a listed word opens first. A word nothing reads is also tried as the regular plural of a listed noun or adjective, or as a feminine with a telling ending (*bals*, *archères*, *côtelée*).

`NOT_CONJUGATED` in `TermForms.kt` lists words the decks don't have that are spelled like a verb form (*des tapas* is not *tu tapas*). `WordMarkerTest` fails when an entry of that list stops being a verb form.

A capitalised word inside a sentence never takes a worked-out reading (*Laure*, *Douai*). `FrenchConjugatorTest` checks the other way round: every form that `forms.json` files under a verb is one the conjugator makes, apart from a short list of spellings that Lexique has and French doesn't, or that the conjugator leaves out on purpose (*sis*, the legal participle of *seoir*).

The conjugator knows the irregular and defective verbs of the decks (*croître*, *luire*, *maudire*, *faillir*, *clore*). A tense or a person a defective verb doesn't use is left out of its page and its practice, as the Language Portal of Canada's conjugation tables (Conjugart) and Wiktionary give them. The few verbs it doesn't know (*gésir*, *ouïr*, *quérir*, *braire*, *saillir*, *bruire*, *poindre*) have only the forms Lexique lists.

The forms are those of three groups of words:

- the frequency deck's words
- the topic nouns and adjectives (*clochers* opens *clocher*, the bell tower). Topic verbs have no forms here and are conjugated by the app, as Lexique has few of them.
- the hand-written words in `core.json` that have no region and that Lexique knows (*livre*, *bête*, *marche*)

A regional card's word for the other region, or its short form, points to that card when no card has the word as its own (*cell* opens *cellulaire*). A word written the way the 1990 reform writes it, or the way it was written before, is looked up in its other spelling when the decks don't have it as written (*weekend* for *week-end*, *connaitre* for *connaître*, *ognon* for *oignon*, *base-ball* for *baseball*). The rules and the lists are in `core/src/commonMain/kotlin/app/ouilearn/core/answer/ReformSpelling.kt`. The lists (`JOINED`, `RESPELLED`, `GRAVE_STEMS`) hold only words that are in the decks, so a new word that the reform respells is added there too. Such a word has one card, under either spelling, and `BundledDeckTest` fails when a second card appears for the other one.

Each form points to the entries it can belong to, with the most frequent reading first by Lexique's count for each reading. `*` means the form is more often a word from `grammar.json` (*son* is *his* or *her* before it is *a sound*). The script adjusts Lexique's order in a few ways:

- Lexique files some feminine nouns under the masculine one (*princesse* under *prince*). Where the decks have the feminine noun as a word of its own, it comes before the other noun.
- Lexique counts some readings wrong, so a rare word would come first (it files *vous saurez* under *saurer*, to smoke fish, alone). `USUAL_FIRST` in the script puts the everyday word first.
- The feminines that `tools/feminine.tsv` gives a card, where Lexique files them under none (*autrice*, *élue*), point to the card that shows them, and so do their plurals. `FEMININE_PLURALS` in `build_forms.py` has the plurals that take more than a final *s* (*mortes-vivantes*).
- `GRAMMAR_FIRST` reads a few spellings as the grammar word first (*hélas*, not the passé simple of *héler*; *un* and *une*, the article before the number).
- `OWN_LEMMA_FORMS` gives a card the forms Lexique files under a lemma of their own: *bel*, *nouvel*, and *vieil*, and the numbers *cents*, *vingts*, and *quatre-vingt* (before another number).
- `PLURALS` has the plurals Lexique lacks and the app can't work out (*choux-fleurs*, *finals* beside *finaux*).
- `NOT_FORMS` takes out the readings Lexique files under a word they are no form of (the infinitive *passer* under *prendre*, *porte-bonheurs* under the verb *porter*, *belle-sœur* under *beau-frère*). `check_repo.py` fails if an infinitive is listed as a form of another verb.

#### How a tap picks a meaning

The app reads each word in its sentence. `WordSenses` holds the rules, and `WordMarkerTest` checks the readings of the trickiest words. The main ones:

| Where the word stands | It is read as | Examples |
| --- | --- | --- |
| After a determiner, also across an adjective | The noun, unless the determiner is an object pronoun before an infinitive | *la poste*, *le meilleur livre*, but *pour le manger* |
| After *de* or a number | The noun, where it is also a conjugated verb | *une église de bois*, *trois livres* |
| After a subject or object pronoun, or *qui* | The verb | *elle aide*, *quelque chose qui cloche* |
| Before a pronoun joined by a hyphen | The verb | *aide-moi*, *visite-t-on* |
| After a verb such as *vouloir* or *venir*, or right after *sans*, *pour*, or *à* | The infinitive | *il vient souper*, *invité à dîner* |
| First in a sentence, before an article | The verb | *Coupe les tomates* |
| Right after a noun | The adjective, or the verb when a determiner follows it | *l'esprit public*, *le journal critique le gouvernement* |
| After *être*, *rester*, *demeurer*, *sembler*, *paraître*, *devenir*, also with a word such as *tous* or *peut-être* between | The adjective, even where the word is also a verb form | *il est calme*, *elle était vénère* |

A determiner that starts a time doesn't make a verb of the word before it (*une rue calme la nuit*).

Participles and words in *-ant* that have an adjective or a noun card of their own:

- After *être*, a participle is its adjective (*je suis fatigué*), except in the compound tenses of verbs that take *être* (*elle est partie*), reflexive verbs (*il s'est blessé*), and passives with *par*. A few mean the verb there, where their adjective card has another sense (*le problème est résolu*: solved, not resolute), unless *à* or *de* after them shows the adjective's sense.
- It is the verb after *avoir*, before *par* (*animée par les passions*), and when a preposition or an article follows it (*le temps passé sur ton téléphone*).
- It is the adjective right after its noun (*un homme battu*), on its own between commas (*le corbeau, ravi, vint*), and when *et* or *ou* joins it to an adjective.
- A word in *-ant* is the verb after *en* (*en courant*) and when its object follows (*étouffant ses soupirs*), and the adjective after *être* (*c'est barbant*).

Other cases:

- Some words have a rule of their own, such as *même*, *peu*, *droit*, and *entre*. The comments in [`WordSenses.kt`](../core/src/commonMain/kotlin/app/ouilearn/core/text/WordSenses.kt) give each one with its examples.
- An everyday noun spelled like a common verb or grammar word only counts after a determiner (*le son*, *un pas*).
- *Paris*, *Martin*, and a few other names spelled like deck words are left as names when capitalised.
- A word used in only one region never wins over a general one.
- Expressions only match where they mean what the card says. *de plus* starts a clause (*De plus, …*, not *rien de plus*), *se demander si* needs its reflexive pronoun, and a card that ends in *+ infinitif* needs an infinitive after it, with or without an object pronoun before it (*quitte à le vexer*). A card written with a comma matches across it (*l'addition, s'il vous plaît*), and an older spelling with hyphens finds its expression (*tout-à-fait*).

Where a general rule would break other sentences, the phrase goes in the exceptions table instead, `TAP_EXCEPTIONS` in `core/src/commonMain/kotlin/app/ouilearn/core/text/TapExceptions.kt`. Each entry gives the phrase with the tapped word in brackets (*de [même] nature*), the card it opens, a sentence from the app where it happens, and which rule goes wrong and why, so a reviewer can check each one. An entry wins over every rule, but not over an expression that covers the word. `WordMarkerTest` fails if an entry's card doesn't exist, if its example doesn't open that card, or if the rules alone already would, so the table stays as short as it can be.

`WordMarkerTest` also checks that at least 97.5% of the words in the lessons and stories have a meaning. The rest are mostly names. `IdRegistryTest` checks that every form points to an entry that exists.

### homophones.json

Words that sound like another deck word, for listening cards. A learner who types *verre* on hearing *vert* is told it sounds the same and is not marked wrong. The words are those of the frequency, core, and topics decks (*vingt* and *vin*, *né* and *nez*). Generated from Lexique's phonetic column, together with `forms.json`. It follows the pronunciation of France, so a few pairs sound different in Québec, such as *patte* and *pâte*. Québec words such as *party* go by their own pronunciation, listed in `SAID` in `build_homophones.py`.

Each entry has:

- `like`: the deck words that sound the same, which the card may name (*vert*, *verre*, *vers*, *ver*), up to four, the most frequent first
- `forms`: other spellings of the same sound (*verts*), which count as heard right
- `bare`, for a noun: those of the above that are never nouns (*marcher* for *marché*). Listening cards say a noun with its article unless the learner turned articles off, and none of these can follow one. So with the article they are a near miss, and the card doesn't mention them.

What is listed:

- Only single words with one pronunciation for their part of speech have an entry.
- Forms of the word itself, in its own part of speech, are left out. *court* counts for *cours*, though Lexique also lists *cours* as a form of a verb.
- A deck word is named only when its own card, in its part of speech, is said that way. *sens* the noun isn't said like *sang*, though *je sens* is, so it is only an accepted spelling. An `unlisted` card is never named. Where none can be named (*vis* the screw for *vie*), the entry has only `forms`. The card then names nothing, and dictation still counts *vit* as heard right.
- A form of a deck word counts from 0.05 occurrences per million words, and any other spelling from 1 per million. A deck word said that way and a grammar word always count. A spelling said that way less than one time in ten is left out (*content* is no spelling of *compte*, though *ils content* sounds like it).

In the script, `SAID` corrects the pronunciations Lexique has wrong (*comics*, *truck*, *designer*, *gaieté*, *ale*), or writes in two ways for words that sound the same (*cession* and *session*). `FOREIGN` leaves out English words from its film subtitles (*call*).

The listening card shows that another word sounds the same and its part of speech, so the learner can tell which one is meant.

### differences.json

What tells words with the same English apart, or a plural and a singular that mean different things (*les vacances*, *une vacance*), in one or two sentences, for a learner who takes one for the other. The app shows the line only once the card is answered. Edit it by hand. Each line has the IDs of its `words` and the `text`, which names every one of them between « ». A pair of words is in one line only (`BundledDeckTest` checks this).

Typing one of its words for another is a near miss when the two cards share an English meaning, or one lists the other as a synonym (*temps* and *fois*, *matin* and *matinée*). Otherwise the answer is wrong (*prêter* for *emprunter*). `either` gives the exceptions, for each card the others that say the same in most sentences (*endroit* and *lieu*), spelled as they are typed: those count as right. The line shows every time. Words that need no line, such as *débuter* and *commencer*, don't belong here. Check the difference in a dictionary or on the OQLF's site first.

## COURSE-ROUTINES.md

[COURSE-ROUTINES.md](COURSE-ROUTINES.md) lists every lesson, text, topic, and tense that a routine in weeks can name, after the rules for writing one. `tools/build_course_routines.py` makes it from the decks, the names of the tenses in the app, and `tools/course_routines/instructions.md`. Edit the instructions there, not in `docs`. Run the script after a change to the content, or CI fails while the file is out of date. A test in `CourseFormTest` reads every name and example in it.

[TEXTS.md](TEXTS.md) does the same job for a text of the teacher's own. It is written by hand, since it lists no content, and another test there reads its example.

## Data sources

Only freely licensed data can be bundled, and every source is credited in `NOTICE.md`. The frequency deck is built from the first two of these, and the third helped choose what was added by hand:

| Source | What it gives | Licence |
| --- | --- | --- |
| [Lexique 4.15](http://www.lexique.org/) ([openlexicon mirror](https://github.com/chrplr/openlexicon)) | Frequencies, lemmas, gender for ~190,000 word forms | CC BY-SA 4.0 |
| [Kaikki.org French extract of Wiktionary](https://kaikki.org/dictionary/French/) | English glosses, gender, examples, synonyms, regional labels (incl. Québec) | CC BY-SA 4.0 / GFDL |
| [Kaikki.org extract of French Wiktionary](https://kaikki.org/frwiktionary/) | Lists that many of the synonyms and opposites in `tools/own_alternatives.tsv` were chosen from | CC BY-SA 4.0 |

Constructions, idioms, and register ladders are written by hand, since open data has few of them.
