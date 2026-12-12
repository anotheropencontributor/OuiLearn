# Card content

## Format

`app/src/main/assets/deck/core.json` holds the hand-written deck; the other decks use the same entry format. Bump `version` whenever you change a deck; the app re-imports the deck when the version goes up and keeps all progress, because progress is stored against each entry's `id`. An `id` that has shipped is permanent: see [the one rule](#shipping-a-content-update) below.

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
  "variants": [{ "term": "…", "gender": "f", "register": "familier", "region": "qc", "note": "…" }],
  "synonyms": [],
  "antonyms": [],
  "notes": "…",
  "tags": [],
  "uses": ["concede"],
  "unlisted": true
}
```

- `type` is one of `word`, `expression`, `construction`, `idiom`, `connector`.
- `variants` are the same thing said in the other region; the app shows the learner's region first. A variant of a noun needs its own `gender` (*essence* is feminine, Québec *gaz* is masculine).
- Nouns are written without their article (*courriel*, not *un courriel*); the gender tag shows it.
- `unlisted: true` keeps an entry out of everything the app picks words from: new cards, level progress, topics and Le or la. Browse lists it only for someone searching for it, and it reaches a learner's reviews only if they add it. Profanity, slurs and sexual slang are unlisted so the app is safe for children; so is anything that isn't a word to learn, such as the letter *a*. The list lives in `tools/unlisted.tsv` and `python3 tools/apply_unlisted.py` marks the decks from it. A listed card never shows a vulgar word: not in its glosses, examples or alternatives (`check_repo.py` and `BundledDeckTest` check this). A learner who had already started an unlisted card has its reviews paused, with progress kept, until they choose to keep it on the card's page.
- `uses` links an entry to situations in `situations.json` for **Learn** → **Situations**. Each situation there has a `group`, one of the folders listed under `groups`.

`./gradlew :core:jvmTest` validates the decks: unique ids, no blank fields, no word in two decks, nouns without articles, a gender on every regional form a learner is shown, every Québec-only hand-written entry has an equivalent elsewhere, every situation is used, and every topic points at real entries.

## Shipping a content update

Card content and learner progress are kept apart. Decks are plain JSON in the APK; progress lives in the app's database and points at cards by `id`. So a content update is a data change and a release, with no code involved:

1. Edit the deck (or its source, for generated decks) and rebuild if needed.
2. Bump `version` in the deck file and the same entry in `index.json`.
3. Run `python3 tools/update_ids.py`. It records new ids in `tools/known_ids.txt` and lists any id that left the content without an entry in `ids.json` (see below).
4. Run `./gradlew :core:jvmTest`. It fails on duplicate ids, blank fields, topics pointing at missing cards, a version mismatch, and ids that left without being renamed or retired.
5. Release as usual (see [MAINTAINING.md](../MAINTAINING.md)).

On the learner's phone, the next start installs the new deck version: changed cards get the new text and keep their history, new cards appear as new, and cards removed from the deck disappear only if they were never studied, flagged, prioritised or given a note. `DeckInstallerTest` checks exactly this.

The one rule: **an `id` that has shipped keeps its meaning for good, and is never reused**. Fixing a typo in `term`, a meaning or a level is fine, and keeps the id. When an id has to go, add it to `app/src/main/assets/deck/ids.json`: under `renamed`, mapped to the id that replaces it, when the card lives on under another id (two duplicates merged, a card rebuilt under a new id), so the app moves the learner's history there; or under `retired` when nothing replaces it, so learners who studied it keep it and the id is never used again. For a split, rename to the closer of the two cards and give the other a new id. Lesson and topic ids follow the same rule. [DATA.md](DATA.md#ids) has the details and how progress is merged.

A new deck file needs one line in `index.json` and, if it should be optional, a toggle in Settings (see the *Card sets* chips in `SettingsScreen`). A new topic only needs an entry in `tools/topics/data.py`; the Topics screen lists whatever `topics.json` contains. New common mistakes only need an entry in `mistakes.json`, and new gender endings or exceptions an entry in `gender.json`.

## Corrections

Use **Report a problem with this card** in the app, or the *Card correction* issue template. A dictionary or usage reference helps.

## Decks

`index.json` lists the bundled decks and their versions. The app installs a deck again only when its version goes up, and the version in the deck file must match `index.json` (the tests check this).

### core.json

Hand-written: expressions, constructions, idioms, regional pairs, beginner essentials and the entries behind **Situations**. Edit it directly.

### frequency.json

Generated from Lexique 4.15 (frequencies, lemmas, genders) and the Kaikki.org extract of English Wiktionary (glosses, examples, synonyms, labels):

```sh
python3 tools/build_frequency_deck.py Lexique4.15.txt kaikki.org-dictionary-French.jsonl --version 3
```

then set the same version in `index.json`. Words already in `core.json` are skipped. Senses tagged obsolete, archaic or rare are dropped, so are synonyms tagged obsolete or archaic, and entries whose main sense is offensive are left out. Senses used only where the app doesn't teach (Louisiana, Belgium, Switzerland, Africa, a French city's dialect) are dropped with their examples and synonyms; the sense's own label decides, because Wiktionary's region tags also spread from the headword line to every sense. Examples are Wiktionary's own usage examples, those for the meanings on the card first. Quotations from books and songs are left out, since they aren't Wiktionary's to license and a card can't show their source, and so are examples with Wiktionary's bracketed notes. An English dialogue dash becomes quotation marks. Long bracketed definitions are trimmed so a gloss fits on a card, usage notes ("used as…", "synonym of…") are not used as glosses, person nouns are m./f., and verbs Wiktionary only lists reflexively get their *se*.

A full rebuild today does not give back the shipped file exactly: the sources have moved on since the deck was first built, so ranks and some meanings change. Fixes made since then were applied to the shipped file in place and are also in the script, so the next rebuild keeps them. Read the rebuild's diff before shipping it.

Levels start from the frequency rank (the 800 most frequent words are A1, then A2 to 2,000, B1 to 3,500, B2 to 5,500 and C1 above). They are OuiLearn's own estimate, not an official CEFR list: no free list of French words by CEFR level can be used here (FLELex, the best known, is CC BY-NC-SA). Lexique's ranks come from film subtitles, which put crime and fantasy words (*parier*, *capitaine*, *victime*, *vampire*) far too low and everyday words (weekdays, food, clothes, the house, shops, school, nationalities) far too high, so every A1 and A2 word and the everyday vocabulary at higher levels has been checked by hand. Each change is a line in `tools/cefr_overrides.tsv` (`entry_id`, level, and the term with its old level), applied with `python3 tools/apply_cefr_overrides.py` after a rebuild. A level change keeps the learner's progress, since cards are stored by id. Then run `python3 tools/apply_unlisted.py`.

Two small hand-kept tables live in the script's folder and are worth checking when the sources change:

- `tools/frequency_fixes.tsv`: hand-checked glosses that replace Wiktionary's, used for the most common words, wherever the first sense is not the useful one (*addition* is "the bill" in a restaurant), and where Wiktionary gives a sexual or swearing sense a listed card shouldn't show. Up to four per word. The script also drops Wiktionary synonyms tagged vulgar or listed in `tools/unlisted.tsv`, and examples that swear in either language.
- `PRONOMINAL` and `H_ASPIRE` in the script: verbs that are only used pronominally (*se souvenir*) even though Wiktionary lists a rare other sense, and verbs whose aspirated *h* keeps *se* unelided.
- `MAIN_GENDER` and `NO_NOTE` in the script: homographs where the most common gender is not the one Wiktionary lists first, and homograph notes that are too obscure to show.
- `NO_SYNONYMS` and `NO_EXAMPLES` in the script: words whose Wiktionary synonyms or examples don't fit the card (*pas*, *avec*).
- `SYNONYM_FIXES` in the script: synonyms that belong to a sense the card doesn't show (*bécosses* is a *lieu* only as an outhouse), that aren't French, that come from a region the app doesn't cover, or that need their usual spelling.

### topics.json

Built from `tools/topics/data.py` by

```sh
python3 tools/build_topics.py 11
```

(the argument is the deck version). Each topic has a `words` list and an `entries` list. `words` names entries that already exist in `core.json` or `frequency.json`, by term (add `:nom`, `:verbe`, `:adjectif` to pick a part of speech) or by id with a `#` prefix. A `#tp-…` id can point at an entry that another topic defines, so a card shared by two topics is written once. `entries` are new cards that exist only in the topics deck. The script refuses to add a card whose term already exists elsewhere, or one that repeats a hand-written expression from `core.json` written slightly differently (« en avoir marre » next to « en avoir marre (de) », « bon appétit » next to « bon appétit ! »), so nothing is learned twice; list the core entry by its id instead. Rebuild topics after rebuilding the frequency deck, since topics link to its ids.

Cards from the topics deck are only studied when their topic is focused, or in a session started from that topic.

#### Slang and texting

The *Slang and modern expressions* and *Texting, abbreviations and online life* topics date faster than anything else in the app, so they follow stricter rules:

- Every slang card has a register (`familier` for casual, `populaire` for slang that sounds rough or very young) and a note on who says it, how edgy it is, or whether it is going out of fashion.
- A word is tagged `fr` or `qc` only when it is typical of that region, and the note says how it is heard in the other one. Québec-only cards carry a variant for everyone else, as everywhere in the app.
- Abbreviations use `pos: "abréviation"` with the full form in `definition`.
- Review this list at each content update: drop or relabel anything that has started to sound dated, and add words only once they are in common use, not when they first trend.

### mistakes.json

Common mistakes for English speakers, written by hand. Each mistake has an `id`, a `category` (one of the `categories` at the top of the file), a `level`, a `title`, a one-line `summary`, an `explanation`, some `examples` (`wrong`, `right`, `en`) and at least two `drills`. A drill with `choices` is multiple choice; without, it is typed, and `accept` lists other correct answers. `why` is required: it is shown after every answer and should say why the answer is right and, for multiple choice, why the other choices are wrong. Set `"verbatim": true` on a mistake whose examples must not be re-spaced for the learner's region (the punctuation lesson). Write French in France style (a space before ? ! : ;); the app adapts it for Québec on screen. Typed answers ignore case, punctuation and hyphens, and accept missing accents with a warning.

Mistakes have no scheduling state, so ids can be changed freely, but keep them stable anyway in case progress is added later.

### gender.json

The le or la trainer, written by hand. `endings` lists word endings that point to a gender (`m` or `f`), each with a `strength` (`always` or `usually`), a few `examples` and the common `exceptions` (`term`, `gender`, and a short meaning in `en` and `fr`). `doubles` lists words that change meaning with their gender, with both senses in English and French. With the interface in French, the French meaning is shown as a clue before the learner answers, so write it like a dictionary definition, without an article or a pronoun that gives the gender away (« ce qui couvre le corps », not « elle couvre le corps »); the tests check this. Endings are matched longest first, on the first word of a noun. `GenderTrainerTest` checks every ending against the gendered nouns in the bundled decks: `always` must hold for 97% of them and `usually` for 85%, so an ending that splits closer than that (such as -e or -on) can't be added. It also checks that every exception really breaks its rule and agrees with the deck's gender.

The practice rounds draw everyday nouns from the decks (masculine or feminine words at the learner's levels, in their region's form, leaving out slang, vulgar words and nouns that change with the person, such as un petit and une petite: those that are also adjectives in the decks or whose note gives a feminine form), plus about four exceptions and two doubles. Missed words are remembered on the device and come back first in the next round.

### lessons.json

Built by `python3 tools/build_lessons.py VERSION` from the Python files in `tools/lessons/` (one per level, `a1.py` to `c1.py`), using the helpers in `tools/lessons/model.py`. Edit the Python files, not the JSON. Each lesson has an `id` (`a2-restaurant`), a `title` and `goal` in English and French, a `tip`, `words` (deck terms, or `#id` when a term is ambiguous), key `phrases` (`fr`, `en`, an optional `note`), `sections` (a title in both languages, a short explanation and at least three examples), a `dialogue` (speaker, French, English) and `exercises`:

- `gap`: a sentence with one `___`, its translation, `choices` and the `answer`.
- `reply`: a `line` someone says (with `line_en`), and the right answer among `choices`.
- `build`: put the shuffled words in order; `extra` adds decoy tiles.
- `translate`: type the French for `en`; `accept` lists other correct answers.

Every exercise needs a `why`, shown after each answer, that says why the answer is right and, for multiple choice, what is wrong with the others. The build script checks that the words exist in the decks (hand-written entries are preferred over the frequency list), that choices contain the answer, that a gap has exactly one blank, and France-style spacing. `LessonsTest` checks the rest: at least ten lessons per level, twelve examples, seven exercises, a four-line dialogue and every exercise type in each level.

Write like a person talking: short sentences, real situations, the French people actually say at that level (*on* rather than *nous* in speech, dropped *ne* in casual lines, Québec forms where a lesson is about them). Lesson ids are stored with the learner's scores, so don't rename them.

### reading.json

Built by `python3 tools/build_reading.py VERSION` from `tools/reading/originals.py` (public-domain texts as published) and `tools/reading/retold.py` (simple retellings written for OuiLearn). Each text has an `id`, a `level`, `kind` (`original` or `retold`), `title` and `title_en`, `author`, `work` and `year`, an optional `note`, `paragraphs` (`fr` and `en`; poems keep one stanza per paragraph and line breaks as `\n`, with the same number of lines in both languages), a `glossary` for old or literary words the decks don't have or have with another meaning, `lessons` that practise what it uses, and `topics` (Arts and culture by default).

Only texts whose authors died more than 70 years ago, were not declared « mort pour la France », and were published before 1930 can be added, so they are in the public domain in France, the EU and the US; `ReadingTest` checks the year. Copy the text word for word from a printed edition transcribed on French Wikisource, keep its spelling and punctuation, and name that edition in the text's `edition` field; the build refuses an original without one, and the reading screen shows it under the credit. Below B2, retell the story in your own words rather than simplifying the original line by line, and keep the moral or the famous line if there is one. Every text is credited on screen and in `NOTICE.md`. A law published in both of Canada's official languages, such as the Canadian Charter of Rights and Freedoms, can be added with `law=True`: both languages are then the law's own wording, copied from the Justice Laws Website under the Reproduction of Federal Law Order, and the credit says so instead of calling the English a OuiLearn translation.

### grammar.json

The small words that are taught in lessons rather than as cards: articles, pronouns, possessives, relatives, conjunctions, negation, quantifiers, prepositions (and phrases such as *à cause de*), numbers and a few interjections. Each has a `term`, its meaning in `en` (with a short French example where the word has several uses), optional other spellings in `forms` (*d'* for *de*) and an optional `note` on how it is used. Tapping one of these words in a lesson, a situation or a story shows this meaning instead of a card. Written by hand; keep meanings short and write examples in France style.

### forms.json

Every inflected form of the words in the decks, so a tap on *yeux* finds *œil*, *va* finds *aller* and *suis* finds *être*. Generated from Lexique (3.83 or 4.x) after the decks change:

```sh
python3 tools/build_forms.py Lexique383.txt
```

Each form points to the entries it can belong to, the most frequent reading first by Lexique's film and book counts; `*` means the form is more often a word from `grammar.json` (*son* is *his* or *her* before it is *a sound*). The app then applies a few rules of its own: a noun spelled like a common verb or grammar word only counts right after a determiner (*le son*, *un pas*), and a word used in only one region never wins over a general one. `WordMarkerTest` checks the readings of the trickiest words and that at least 97.5% of the words in the lessons and stories have a meaning; the rest are mostly names. `IdRegistryTest` checks that every form points to an entry that exists.

## Growing the deck

Only freely licensed data can be bundled, and every source must be credited in `NOTICE.md`. These are the candidates for the next deck releases:

| Source | What it gives | Licence |
| --- | --- | --- |
| [Lexique 4.15](http://www.lexique.org/) ([openlexicon mirror](https://github.com/chrplr/openlexicon)) | Frequencies, lemmas, gender for ~190,000 word forms | CC BY-SA 4.0 |
| [Kaikki.org French extract of Wiktionary](https://kaikki.org/dictionary/French/) | English glosses, gender, examples, synonyms, regional labels (incl. Québec) | CC BY-SA 4.0 / GFDL |
| [Kaikki.org extract of the French Wiktionnaire](https://kaikki.org/frwiktionary/) | French definitions, registers, Québec usage, idioms | CC BY-SA 4.0 / GFDL |
| [Tatoeba](https://tatoeba.org/en/downloads) | French–English sentence pairs for examples | CC BY 2.0 FR (per sentence) |

The frequency deck already uses Lexique and Wiktionary. Likely next steps: examples from Tatoeba where Wiktionary has none, Québec usage from the French Wiktionnaire, and more topics. Hand-written entries stay the right tool for constructions, idioms and register ladders, where open data is thin.
