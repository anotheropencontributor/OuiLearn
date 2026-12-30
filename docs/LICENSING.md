# Which licence covers what

OuiLearn has two main licences. The program is under the GNU GPL v3, and the cards, lessons, and texts are under CC BY-SA 4.0. Some parts come from other projects and keep their own licences. This page shows which is which, how to credit what you reuse, and where a single card or text comes from.

The licences themselves are in [LICENSE](../LICENSE) and [the decks' LICENSE](../app/src/main/assets/deck/LICENSE). [NOTICE.md](../NOTICE.md) has the full credits.

## The licence tree

```text
OuiLearn
├── Made for OuiLearn
│   ├── GNU GPL v3
│   │   ├── the app's code on every platform, and the scripts in tools/
│   │   ├── the words of the interface
│   │   └── the documentation, the store text, and the app's icon
│   ├── CC BY-SA 4.0
│   │   ├── lessons, grammar points, and the sentence cards made from them
│   │   ├── expressions, constructions, linking words, and situations
│   │   ├── topics and the cards only they have
│   │   ├── common mistakes, noun endings, easily confused words, grammar words, and the questions of Small words and Which tense?
│   │   ├── reading: retold stories, texts written for OuiLearn, translations, notes, and questions
│   │   └── the word list: many of the examples, and some meanings, synonyms, and opposites
│   └── CC0 1.0 (public domain)
│       └── the sound effects
└── Made by others
    ├── Card content
    │   ├── Lexique 4.15, CC BY-SA 4.0
    │   │   └── word frequencies, genders, word forms, and pronunciations
    │   └── English and French Wiktionary, CC BY-SA 4.0
    │       └── the other meanings, examples, synonyms, and opposites of the word list
    ├── Reading
    │   ├── original texts, in the public domain
    │   ├── the French Constitution, Licence Ouverte 2.0
    │   └── the Canadian Charter, Reproduction of Federal Law Order
    └── The program
        ├── FSRS, the method the scheduler follows, MIT
        ├── Literata and Inter, the typefaces, SIL OFL 1.1
        ├── Material icons, Apache 2.0
        ├── libraries, and what the desktop packages bring, each under its own licence
        └── in the repository only: the Gradle wrapper, Apache 2.0, and the
            Contributor Covenant, which our code of conduct is adapted from, CC BY 4.0
```

The GPL covers everything in the repository that this page, NOTICE.md, or the file itself doesn't put under another licence. The code has an [additional permission](../APP-STORE-PERMISSION.md) for Apple's App Store. Cards and notes you write in the app are yours.

## Credit what you reuse

CC BY-SA 4.0 lets you copy, print, change, and sell the content. You have to name the source, link to the licence, say whether you changed anything, and share your version under the same licence. These lines are enough, and you don't need to look up a card's source to use them.

For lessons, expressions, topics, common mistakes, questions of Small words and Which tense?, retold texts, texts written for OuiLearn, and translations:

> From OuiLearn (https://github.com/anotheropencontributor/OuiLearn) by Adil Amarsi and contributors, CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/).

For cards of the word list:

> From OuiLearn (https://github.com/anotheropencontributor/OuiLearn) by Adil Amarsi and contributors, adapted from Lexique 4.15 (http://www.lexique.org) by Boris New, Christophe Pallier, and others, and from Wiktionary (https://www.wiktionary.org) by its contributors, via Kaikki.org. CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/).

For `forms.json` or `homophones.json`, leave Wiktionary out. Add "changed" and what you changed if you edited anything.

A file you export to Anki has such a line near its top. Anki leaves it out when it imports the cards, so if you share a deck made from them, put the credit in the deck's description.

The rest has its own rules:

- An original text in the public domain can be used freely. Name its author all the same: in France, an author's right to be named never ends. The texts are in the public domain in France, Canada, and the United States, but a few countries protect works for longer. The English translation beside a text is OuiLearn's, under CC BY-SA 4.0.
- The French Constitution needs its source, Légifrance, and the date of its version.
- The Canadian Charter has to be copied accurately and not presented as an official version.
- Code under the GPL can be used in another program. If you pass that program on, keep the notices and offer its source under the GPL v3 too. [LICENSE](../LICENSE) has the exact terms.

CC BY-SA 4.0 allows adapted content to go into a work under the GPL v3. It doesn't work the other way round: the code can't be put under CC BY-SA.

## The content, file by file

The decks are in `app/src/main/assets/deck`. All of them are under CC BY-SA 4.0, apart from the original texts in `reading.json`.

| Deck file | Where it comes from |
| --- | --- |
| `core.json` | Written for OuiLearn: expressions, constructions, linking words, numbers, and regional pairs |
| `topics.json` | Written for OuiLearn |
| `lessons.json`, `points.json` | Written for OuiLearn |
| `sentences.json` | Sentences from the lessons and the common mistakes |
| `mistakes.json`, `differences.json`, `gender.json`, `grammar.json`, `situations.json` | Written for OuiLearn |
| `jokes.json` | Jokes and tongue twisters without a known author, worded, translated, and explained for OuiLearn |
| `places.json`, `small_words.json` | The questions of the Small words trainer and why each answer is right, written for OuiLearn |
| `which_tense.json` | The stories of the Which tense? trainer, why each tense fits, and the page that compares the tenses, written for OuiLearn |
| `reading.json` | Original texts by others, and texts retold or written for OuiLearn. The translations, notes, and questions are OuiLearn's, except the English of the Canadian Charter, which is the law's own |
| `frequency.json` | The word list, adapted from Lexique and Wiktionary, with OuiLearn's corrections and additions |
| `vocabulary_check.json` | Words chosen from `frequency.json` |
| `forms.json`, `homophones.json` | Adapted from Lexique |
| `index.json`, `ids.json` | OuiLearn's lists of the decks and of the IDs that changed |

Most decks are built from sources in `tools/`. Each of those files starts with its licence. The lessons, topics, reading texts, questions of Small words and Which tense?, and tables of corrections are under CC BY-SA 4.0, and the scripts are under the GPL.

A few scripts hold sentences as well as code, such as `tools/idioms/data.py`, `tools/lessons/grammar.py`, and `tools/reading/questions.py`. Their notice names the GPL. The same sentences are in the decks under CC BY-SA 4.0, so take them from there if that is the licence you need.

## Where one card or text comes from

The start of a card's `id` says which kind it is:

| `id` | The card |
| --- | --- |
| starts with `lx-` | A word of the word list, see below |
| starts with `ls-` or `mk-` | A sentence from a lesson or a common mistake, written for OuiLearn |
| starts with `tp-` | A topic's own card, written for OuiLearn |
| anything else | A card of `core.json`, written for OuiLearn |

One card of the word list can mix sources. Look its `id` up in these files:

| Part of the card | How to tell |
| --- | --- |
| Example | With a row in `tools/own_examples.tsv`, it was written for OuiLearn, unless `tools/wiktionary_examples.tsv` lists the same sentence. That one is Wiktionary's too, as it was or corrected. Without a row, it is OuiLearn's if the sentence is also in `lessons.json`. Treat any other as Wiktionary's |
| Meanings | A row in `tools/frequency_fixes.tsv`, which goes by word and not by `id`, means they were chosen by hand and may keep Wiktionary's wording. Without one, they are Wiktionary's, shortened. Explicit meanings are in `tools/explicit_meanings.tsv` |
| Synonyms and opposites | Those in `tools/own_alternatives.tsv` were chosen by hand, many of them from French Wiktionary. The others are English Wiktionary's, with corrections in `SYNONYM_FIXES` in `tools/build_frequency_deck.py` |
| Frequency, gender, and word forms | Lexique's, with corrections. Some genders are Wiktionary's |

The files don't record more than that. When you can't tell, credit OuiLearn, Lexique, and Wiktionary together. The licence is CC BY-SA 4.0 either way.

For a reading text, the app shows the source and the licence under it. In `reading.json`, `kind` is `original`, `retold`, or `written`. An original with a `licence` of its own is one of the two laws above, and every other original is in the public domain.
