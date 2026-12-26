# How each part works

What each screen and feature does in the code, and why it is done that way. [ARCHITECTURE.md](ARCHITECTURE.md) maps the modules and says where each part lives, and [STUDYING.md](STUDYING.md) covers study sessions.

## Today

Code: `ui/today`, `core/today/TodayTiles.kt`, `core/lessons/NextStep.kt`, `data/CardPace.kt`.

- `studyState` picks what the study panel says (`StudyState`): the first words, cards ready, goal reached, back from a break ([STUDYING.md](STUDYING.md#after-a-break)), new cards paused, daily maximum reached, cards still in their steps, nothing left to start, or done. While there are cards to study, Enter starts them.
- A pale button beside **Study** starts today's new cards alone (`StudyMode.NewOnly`), those that wait included (`TodayProgress.newAlone`). Once they are done it has up to five more (`newMore`). It isn't there on the first day, or when there are no reviews and **Study** has the same cards. When the daily maximum is reached it stands beside the button for more reviews. After a break the panel has three buttons, on one line where they fit.
- `CardPace` gives the time for the day's cards. It is the median time a card took in a day, for new cards and reviews apart, over the last weeks. The answers of fewer than three days give no time, and ten minutes or more is rounded to five.
- `todaySteps` picks **Next for you**: the question whether new words should wait after a break, or two weeks later whether they should come back, then an offer to move up, then what the learner picked that day, until it is done, then a lesson or text left unfinished, then a lesson or text that fits. On the first day back from a break, an unread text of two minutes or less at the learner's level comes before that last one. A text comes one day in three, and two days in three from B2 (`NextStep.textDay`). On a wide window an unfinished lesson or text stands under **Continue** instead. Nothing done or read counts as unfinished, and nothing is named twice. A text that the routine has waiting for a later day isn't suggested before it. An unfinished lesson is the one opened last (`LastActivityStore`), for two weeks, as with texts (`ReadingPositions`). One opened from a wrong answer in Conjugation or from a note, to read its rule again, doesn't count. The one left on the later day comes first. Once every short text is read they come round again, apart from those finished that day. On a wide window and an upright tablet, a text shows its first lines there, as many as fit, cut after a whole word.
- **Something else** offers a lesson, a text, and a drill, with what is unfinished first. What was picked there is kept in `LastActivityStore` with its study day, on the device only.
- The page for the first days shows while `Settings.firstDays` is on (key `first_days`), for the first six study days or until ten lessons, texts, and rounds of practice are done. Setup turns it on, so a learner who updates never sees it. Its tiles are `TodayTiles.forFirstDays` until the learner changes them. From then on `today_tiles` holds them, as on any other day. On a wide window it also has the words learned last (`StatsRepository.learned`), up to twelve of them as the height allows. On the very first day, when there are none, a window with room for at least three rows under the whole short text has expressions at the learner's level there (`TrainerWords.expressionsToRead`), each a way to its card.
- The tiles are in `Settings.todayTiles` (key `today_tiles`), as names of `TodayTile` in order. While that is empty, `TodayTiles.forLevel` picks them: four on a phone, eight on a wide window. My notes is the fourth. It never picks `ShortText`, `Listening`, or `SituationDrill`, which the learner can add. A name that this version doesn't know isn't shown, and is kept for a version that does.
- `TileBoard` moves the tiles. A drag saves the order when the tile is dropped. Each tile can also be moved one place earlier or later, or taken off, through its actions in a screen reader and a menu for the keyboard and the right mouse button. Back, or a tap beside the tiles, ends it. A swipe doesn't change tabs meanwhile.
- Once Today has been left alone for a moment, `TodayViewModel.prepare` works out the lists that the pages behind its tiles start from, such as every phrase of a trainer or the word finder. They are kept (`KeptLists`), so those pages open with them.
- When a tile's name would need a second line, at a large text size, the tiles become rows.
- On a wide window and a tablet the tiles take the height the other panels leave (`GrowingColumn`, `growsTo`), up to 320 dp a row. In two columns on a computer, a row takes at most a quarter of the window's height, and never over 220 dp. With a lesson or a question above them and nothing below, an upright tablet has two columns of tiles instead of four.

## Practice

### What the trainers share

Code: `ui/components`, `core/practice`, `TrainerResults` and the setup classes in `data`.

- First page: `TrainerPage` lays out the card (`TrainerCard`), the single choices (`ExampleTileGrid` for tenses, `TrainerChoices` for the others), and the French worth keeping, on a `NotePanel`. From 840 dp of a wide layout (`TrainerColumnsWidth`) the choices stand beside the other two. `SetupPage` holds every option, behind **Change**.
- Last result: `AppServices.keepResult` stores the last round of each trainer (`Trainer`) in `Settings.trainerResults` (key `trainer_results`), with first tries only. Only a round the card started is stored. A single tense, a single kind of question, one verb from the search, a link from a lesson, and one mistake's own drills leave both the result and the choice alone.
- What a page shows for the day (`VerbOfTheDay`, `GenderTrainer.endingOfTheDay`, `phrasesOfTheDay`) is picked from the study day, so it is the same until the next one.
- Rounds: `Round` keeps the order, the misses, and which of them were put right when they came back (`putRight`). A round held on the page is saved by `rememberRound`, and one held in a view model by `KeepRound`, which writes it as text (`saved` and `restore`). A round is built again from its seed and checked against what was saved, so Android can close the app in the middle of one.
- `RoundBar` is the top bar of a round and of its end. `Ask` draws the question, `ShowAnswer` gives a typed one up, and `EndPage` with `MissedSentences` or `ReviewList` makes the end.

### Le or la

Code: `ui/gender`, `core/gender`.

The endings, and practice of the nouns or of the endings themselves.

- The page starts practice as the other trainers do: until the learner stops, a round of 20 nouns, or endings only. The choice is kept in `GenderSetup` (`gender_practice.xml`). Before there is one, a new learner gets a round of 20, and someone who practised before 2.0.0 goes on without an end (`GenderPractice.default`).
- The ending on the first page is one with exceptions that at least 50 of the nouns have (`COMMON_ENDINGS`, which `GenderTrainerTest` checks against the decks).
- Under that, it lists the endings, the exceptions, and the words that change meaning, from `gender.json`.
- Exceptions at C1 and C2 carry a `level` in `gender.json`. `GenderFile.withExceptions` leaves them out of the lesson and the rounds, and the sheet for an ending leaves out its C1 and C2 nouns, unless `Settings.genderAdvancedExceptions` (key `gender_advanced_exceptions`) is on. The key is only stored once the learner sets it. Until then, `genderAdvancedExceptionsOn` follows the level and is on from C1. The switch is behind **Change**, in the page's info sheet, and in Settings.
- `GenderTrainer.round` builds each round. Missed words, exceptions, and words that change meaning come first. Half of what is left comes from every noun up to one level above the learner's, and the rest from the most frequent nouns.
- After each answer the trainer explains the ending rule and adds the ending's `note` where it has one (-eur, where meaning splits the words better than counting does). It flags exceptions. For a word that changes meaning with its gender, the meaning asked about stands out, and the sentence for the right gender is in bold (`boldPart`). For nouns where l' hides the gender, it suggests un or une.
- **Add this ending to my cards** saves the rule as one of the learner's own cards, with a fixed id per ending (`DeckRepository.endingRuleId`), so adding it twice keeps one card. Those cards start with a hyphen (*-ence*). Browse leaves them out unless the **My cards** filter is on, and word taps never match them.
- Missed words are kept in `GenderHistory`: the `gender_missed` table, newest last, 200 at most. They go into backups and Android's own backup, and Reset clears them.

### Conjugation

Code: `ui/conjugation`, `core/conjugation`.

Practice of verb forms, in rounds or without an end, opened from **Practice** in Learn, from a tile on Today, and from the search.

- Verbs: `TrainerWords.conjugationVerbs` lists the listed, non-slang verbs at the learner's levels, most frequent first, from one decoded list per region. With Common verbs first it takes every level.
- Questions: `ConjugationDrill` asks about a verb, a tense the learner picked, and a person. It uses `FrenchConjugator` for the French and `EnglishVerbGloss` for the English. It favours common verbs by taking the lower of two random positions.
- **Common verbs first** (`ConjugationChoices.commonVerbs`) is on by default while the learner's level is B1 or below. With it on, one question in five uses one of the 50 most frequent verbs at any level. The others come from verbs up to B1, whatever levels the learner studies.
- French answers: the drill checks them itself rather than with `AnswerChecker`, because a one-letter slip in an ending is the mistake being trained. It accepts the answer with or without its subject, and elle, on, or iel for il (elles or iels for ils). It also accepts the feminine and plural participles that être allows for that subject, and the other correct forms that `FrenchConjugator.alternatives` lists: *je paye* for *je paie*, the second conjugation of asseoir (*j'assois*), and *je puis*.
- English answers take any subject and choice the translation lists, contractions, and the other ways to say a tense (`EnglishVerbGloss.alsoAccepted`). So *I am eating* is right for the present, *I was eating* and *I ate* for the imparfait, and *I just ate* for the passé récent. When the answer is one of these other forms, the feedback says **Also right** above the form it shows (`ConjugationDrill.isOtherForm`).
- Wrong answers: for a wrong French answer, `ConjugationDrill.diagnose` says what it can tell. That can be the other auxiliary, a form that goes with other subjects, or the right person of another tense. For *monter* and the other verbs of movement, it adds that avoir is right with a direct object.
- Verbs only used in the third person (*advenir*, *résulter*, *incomber*, *urger*, *échoir*, *éclore*, *seoir*, *s'ensuivre*) are asked for il and ils alone, and never in the imperative. *Renaître* is not asked in the compound tenses (`FrenchConjugator.compoundTensesUnused`). A verb that lacks some forms (*faillir*, *frire*, *clore*, *choir*, *paître*) is asked only the tenses and persons it has: `conjugate` leaves out a tense French doesn't use and blanks a person it doesn't use.
- `ConjugationSession` brings a missed question back three questions later, once. A round of 10 or 20 (`ConjugationChoices.length`) counts new questions, asks each one once while there are others to ask, and brings up whatever still waits before it ends. A round on one verb, opened from the search, has no more questions than the verb has forms in the tenses asked (`ConjugationDrill.forms`). The round is never stored with the learner's progress, so there is no second queue.
- While the tenses follow the level (`tensesPicked` is false), the card is named after the level. A single tense or a link never changes that.
- `ConjugationChoices.lengthFor` gives a new learner 10 questions. Someone who practised before rounds had a length goes on without an end until they choose.
- The verb on the first page comes from `VerbOfTheDay.pick`: one the learner has started, with all six persons, and otherwise one of the 60 most common at their levels. It is in one of their tenses, another each day, and never in the imperative. **Look one up** opens any verb the trainer knows.
- Right answers on the first try count in `ActivityProgress` for the points and stars. **Add to my cards** adds the verb to new cards with a priority, and **Make a card** adds the exact form as one of the learner's own cards.
- The screen's choices are kept in `ConjugationSetup` (`conjugation_practice.xml`).
- Until the learner ticks or unticks a tense, the tenses follow their level (`ConjugationDrill.defaultTenses`, through `ConjugationChoices.tensesFor`). A1 has the present, passé composé, and futur proche. A2 adds the imparfait, futur simple, passé récent, and imperative. B1 has the passé composé, imparfait, futur simple, plus-que-parfait, conditionnel, and subjonctif. B2 has the plus-que-parfait, futur antérieur, conditionnel and conditionnel passé, and subjonctif and subjonctif passé. C1 and C2 add the passé simple.
- The passé antérieur, the imparfait du subjonctif, and the plus-que-parfait du subjonctif are in the list for whoever ticks them. No level ticks them.
- A verb's page shows every tense of `FrenchConjugator.conjugate`, with these three after the passé simple. Then come the forms that take no subject under **Other forms** (`VerbConjugation.otherForms`: infinitif passé, participe présent, participe passé composé, and gérondif), with their English from `EnglishVerbGloss.otherForm`. A blanked person has no row, and a verb with no past participle in use (*seoir*, *paître*) says it has no compound tenses. When the verb's adjective or noun is spelled unlike its present participle (*fatigant*, *fatiguant*; *président*, *présidant*), a row under the word's details names it and opens its card, and that card links back to the verb. The pairs are a hand-checked list in `ParticipleWords`.
- Tense names stay in French in every interface language. An English interface adds a short hint (`tenseHint`) under the tense chips on a word's page and on the practice question's tag. Parts of speech work the same way: `PosTag` shows *nom · noun* in English, from the names listed in `PartOfSpeech`. `BundledDeckTest` fails on a part of speech the list lacks.

### Phrase trainers

Code: `ui/phrases`, `core/phrases`.

**Expressions and idioms**, **Constructions**, and **Linking words**, opened from **Practice** in Learn and from their tiles on Today.

- Items: `TrainerWords.phraseItems`, kept like the lists of the other trainers, reads the hand-written cards of the trainer's types (`PhraseKind`). For Linking words it also reads the linking adverbs of the frequency deck (`LinkingWords.words`) and the small linking words of `grammar.json` (`LinkingWords.grammar`). Those have no card in the decks, so **Add to my cards** makes one of the learner's own (`addGrammarWord`), as the word's page in Browse does.
- `PhraseItems.build` leaves out unlisted cards, slang and vulgar ones, and the other region's.
- Gaps: it cuts a gap out of each example where `WordMarker` finds the card itself, as it is written in the sentence (*ai beau*, *Il n'y a qu'*). For a phrase the marker misses, `ConstructionGaps` matches its fixed words in order, a verb in any form, with a word or two between (*ne bois jamais*, *ai raté mon train* for *rater son train*, *Bien qu'* for *bien que*). It cuts nothing across a comma.
- Rounds: `PhraseDrill` builds a round of 10 or 20 questions, each about a different phrase. It takes turns between the kinds of question the learner ticked: what it means, how to say it in French, which phrase fills the gap (picked from four or typed), and, for linking words, what job it does (`LinkFunction`, from the card's `uses`).
- Wrong choices come from the same trainer. Those of the same shape come first (`PhraseShape`: a verb phrase against verb phrases, a conjunction against conjunctions), then those nearest in level. A wrong choice is never a phrase that could also be right: one with the same words, a listed synonym or variant, a meaning in common, a linking job in common, or a pair in `Interchangeable`.
- A typed gap also takes, as **Also right**, a synonym or variant from the card that can be typed as it is, and shows the words the sentence used. It leaves out those marked for the other region (`PhraseItem.elsewhere`) and those that don't fit one sentence (`PhraseDrill.SYNONYM_MISFITS`: *il existe* for *il y a deux jours*).
- Where the gap holds an adverb of the sentence's own (*vaut vraiment le coup*), the phrase typed without it is right too. Where the sentence elides the phrase (*Pour peu qu'il fasse beau*), the phrase typed in full is right too (`PhraseDrill.unelided`), and a space follows the blank.
- What it does shows the word's example, with the word in bold, when the word has one job.
- Feedback: after every answer it shows the card's note (`PhraseItem.note`) and, after a wrong pick, what that choice is in the other language (`PhraseQuestion.glosses`). **Other choices** shows the rest. For What it does, it shows the two easiest words that do only each other job.
- A missed question comes back once at the end, and only first tries count (`Round` in `core/practice`, which lessons, Le or la, and Common mistakes use too). The round is never stored with the learner's progress, so there is no second queue.
- Points: a right answer on the first try, or one counted as right, goes to `ActivityProgress.recordPhraseRight`. That counts it for the points and stars (two points each and a star for every 20) and for the trainer's routine item (`PhraseKind.routineKind`).
- The results list the missed phrases with **Add**, **Add them all**, and **Practise these again**.
- Until the learner ticks or unticks a level, the levels follow theirs: their own level and the one below (`PhraseDrill.defaultLevels`). The questions and typed gaps follow the level the same way until the learner changes them (`PhraseChoices.forLevel`). From B2, What it does starts unticked and gaps start typed.
- The choices are kept per trainer in `PhraseSetup` (`phrase_practice.xml`).
- **Family**, under **Change**, asks only about one family (`PhraseFamily`), for this visit. It is shown in the trainers whose cards have families. **Practise** in Browse opens the trainer on the family listed there (`PhraseRoute.family`). `PhrasePool` picks the phrases: those of the family at the learner's levels and, when there are fewer than 10, those of the nearest levels. The number of questions on the card is worked out only up to a round (`PhraseDrill.askable`), as trying every phrase would hold up the page. Its wrong choices come from the family first (`PhraseDrill.near`). Such a round isn't kept as the trainer's last result.

### Common mistakes

Code: `ui/mistakes`, `core/mistakes`.

Reads `mistakes.json`, shows the explanation and examples, and runs drills. A drill is a fixed set for one mistake, or a random mix of 12. `Mistakes.check` checks the answers. A miss comes back once at the end, and the score counts first tries. Every drill has a `why`, shown after answering whether the answer was right or wrong, and `MistakesTest` fails if one is missing.

`Mistake.words` and `Mistake.grammarWords` name the cards and grammar words a mistake is about. The mistake's page links to them, and their pages link back.

After a wrong answer, `RuleLink` in the `AnswerPanel` opens the mistake's page. The round is saved with the drill's screen, so Back shows the same question with its answer. Conjugation has the same link to the lesson on the tense (`Lessons.teaching`), for the tenses that have one.

## Learn and topics

### Learn

Code: `ui/phrasebook`.

Three sections, **Lessons**, **Reading**, and **Practice**, in that order.

- The sections are `LearnSection`. They are a connected button group under the title (`ConnectedChoices`, see [Buttons and rows](#buttons-and-rows)), with an icon on each while the names fit at their full size and on the chosen one only when they don't. A link to a section names it (`showLearn` in `RouteScreen`), so the order can change.
- Practice (`PracticeList`) has the trainers in two groups, grammar and phrases, with **Listen to a text** between them. Above them is one suggestion: the trainer that goes with the lesson finished last (`NextStep.practice`). The rows are the trainers of `SearchPlace`, with the look the search gives them (`ui/search/PlaceLook.kt`).

### Lessons

Code: `ui/lessons`, `core/lessons`.

`ContentRepository.lessons()` reads `lessons.json` once.

- The list (`LessonsList`) shows one level at a time, with how many of its lessons are done and the finished ones folded under a button. The next lesson stands in a panel above the others, on the level it belongs to. Each row has the lesson's grammar point.
- Suggestions: `NextStep.lesson` picks the one next lesson that Learn and Today both show. `LessonLibrary`, shared by the two, combines it with `LessonProgress` and the words the learner has started. From those it works out, for each lesson, the share of its words that aren't new to the learner. `Lessons.suggest` then orders the lessons: at the learner's level first, then one below, then one above. Words already started break ties, and finished lessons are left out. A lesson's page says how many of its words the learner knows, which is a stricter count ([STUDYING.md](STUDYING.md#words-known-and-words-started)).
- A lesson has a reading page and a practice round. The reading page has the idea, key phrases with audio, sections of examples, a conversation, and its words, which can be moved to the front of the new cards.
- `Lessons.round` builds the practice round from the hand-written exercises. On **Practise again** it takes four of them plus up to ten build-the-sentence exercises made from the examples. These aren't typed translations, since an example has no list of other right answers.
- `Mistakes.check` checks the answers, so typed answers get the same accent leniency. A typed translation marked wrong has **Count it as right**, as in Common mistakes. **Show answer** on a typed question counts as a miss.
- The end page (`FinishedPage`) follows the result. Under two stars, its main button is the same lesson with new sentences. From two stars, it is the lesson's trainer where it has one (`practiceStep`), and otherwise the next lesson (`Lessons.follow`). `StudyRepository.joinLessonSentences` returns the sentences that joined the cards, which the page lists after a perfect round.
- `LessonProgress` keeps each lesson's best score, run count, last run, and the date it was first finished in the `lesson_records` table. Backups and Android's own backup include it, and Reset erases it.
- Stars, points, and the streak badge show while **Stars and points** is on (`Settings.lessonRewards`, on by default).
- A lesson can also be marked done or not done by hand on its page. `LessonProgress.marks` keeps only the marks that differ from the runs, and a new run drops the lesson's mark. `LessonProgress.done` is the runs not marked not done, plus the lessons marked done. That is what the list, the level bars, Stats, `Lessons.suggest`, and `Lessons.next` count. Scores and stars still come from runs alone.

### Grammar points

Code: `ui/grammar`, `core/lessons/GrammarPoints.kt`.

`ContentRepository.grammarPoints()` reads `points.json` once. A point joins the lessons on one piece of grammar with the common mistakes, tenses, and texts that go with it, under the names people know it by. **Browse** → **Grammar** lists them (`GrammarScreen`), and each has a page (`GrammarPointScreen`).

- `GrammarPoints.of` gives the point of a lesson, or null for the lessons that have none.
- `forMistake` and `forTense` go from a common mistake or a tense to its points, and `byGroup` gives them all in the order to list them.
- `search` finds a point by its names in either language, with `BrowseSearch`. It leaves out the plural "s", so « pronom COD » finds « pronoms COD », and a match inside a word doesn't count. When no name holds the words as typed, it finds the points that have each of them, in any order: « plus que parfait » finds « plus-que-parfait ».
- The page lists the point's lessons, the lessons those build on, common mistakes, practice, the small words those lessons teach (`Lesson.teaches`), and sentences from the texts. `GrammarQuote.shown` marks with « … » where a sentence was cut short. A sentence opens its text at that paragraph (`ReadingRoute.paragraph`). The learner's own place in the text stays until they turn a page. With no place kept, reading on from the text's start counts too. The visit doesn't change what Today offers to go on with.
- **Practise this point** opens `PointPracticeScreen`, a round of up to 12 questions (`PointPractice`) made of the exercises of the point's lessons and the drills of its mistakes. No question comes twice until all have been asked, and the last page says when that is so. A few questions left over go into the round before them. A point with fewer than five questions says so in place of the button. The round is saved with its screen only: it changes no lesson score, no card, and no count.
- `GrammarPointRoute` holds the point's id, looked up through `idChanges().points`, so a link to a renamed point still opens.
- The name is in the interface language, with the other one under it. A tense or a mood has only its French name, with a short English hint.

### Reading

Code: `ui/reading`, `core/reading`.

The library, long reads, the text page, listening to a text, and what counts as read.

- The library (`ReadingList`) starts with one row: the way into the search, the level, and **Filters** (unread only, kind, form, theme, France or Québec, length, and the order). At desktop widths the filters stay open beside the list instead.
- Under it is one text to go on with, in a panel: the unfinished text read last, or **Next at your level** (`ReadingLibrary.next`) with none. Up to two more unfinished texts follow, with a button for the rest (`ReadingLibrary.unfinished`). A short text is dropped 14 days after it was left, as on Today, and a long read stays. What stands above isn't in the list again. With a filter on, only the list shows.
- `ReadingLibrary.apply` does the filtering and sorting. The suggested order is the order `reading.json` ships in, and the sort by author goes by last name (`authorKey`).
- The choices survive rotation and the app being closed in the background.
- The level's heading says how many of its texts are read. Each card shows its two titles, and under them, on one line: the form, a Québec tag, the page count of a long read, the author with the year (after the author, for a retelling), and the reading time. A read text has a tick, one left halfway has a ring for how far it got, and an unread one has nothing.
- A long read (`ReadingText.pages`, from the paragraphs that carry a `page`) is shown a page at a time. `PageBar` floats over the foot of the page with the page before, the page number (which lists the pages to jump to), and the next page. It hides on scroll like the tabs. Each page ends with its own questions and a button naming the next page. On a wide window the contents in the overview scroll to the page that is open. The left and right arrows turn pages, and Page Down and Page Up turn them once a page is read to its end or its top.
- `ReadingPositions` (in `data`) keeps the page and the first paragraph in view for each text started, so it opens there again. Once the learner has reached the end of a text, looking back up its last page keeps no place. Turning to another page or listening again does. The same text can be open in Learn and from Today; the one shown again goes to the newer place (`readOnSince`). It also keeps the day the text was last left. `unfinished` lists the texts left less than 14 days ago that aren't marked as read, the one read last first, for a page that offers to finish one. A place saved before 2.0.0 gets the day it is first seen on.
- A text page shows each paragraph as `MarkedText` with a listen button, the English on demand, the note, the glossary, links, and the source line.
- `WordTools` matches the glossary before the decks, so *ramage* means birdsong, not whatever the deck says.
- A glossary word can be the deck word the sentence reads, in one of its meanings, like *corbeau* glossed "crow" or *pousse* glossed "grows (pousser)". It still opens that word's card, with the text's meaning under it as **In this text**. This goes through `WordMarks.find` and `GlossaryCards`, which compare every meaning of the card, read once per text with `DeckRepository.getAll`.
- A card named in the glossary item's `card` opens as it is. *Point* glossed "not at all" keeps the text's meaning, since the card is the noun.
- An expression of the glossary opens as a whole where the text uses it, also with its verb conjugated or a word in between (*taille encore ma plume* for *tailler sa plume*). The glossary item's `forms` hold the text's words, and the sheet is headed by the expression, or by its card where it has one.
- A name spelled like a word of the decks (*Avenant*, *Martin*) opens the glossary's explanation in a text that has one. It gets no underline, unlike the other glossary words.
- A text counts for the day's routine once its end is in view, on the last page for a long read (`ActivityProgress.countReading`).
- It is marked read (`markReading`, `readingsDone`) when the learner scrolls to the bottom while `Settings.autoMarkReadings` is on. The check mark on the text marks it by hand, and also unmarks it. A text unmarked on its page isn't marked again on reaching the bottom until the page is opened again.
- **Listen** reads the text aloud (`Listening`, `ListeningPanel`). It is under the title and at the top of each later page, and at the foot of the overview on a wide window, where it starts from the first paragraph on screen.
  - The paragraph being read is highlighted and kept in view, and the page turns by itself. Turning the page takes the voice along. A tap on a paragraph reads from there, so words can't be tapped until the panel is closed.
  - When the device keeps its sound for something else, such as a call, the panel says so (`SpeechEnd.Busy`), and so does **Test the voice** in Settings.
  - The L key starts it, pauses it, and goes on. Tab reaches the button only after every word of the page.
  - The panel has pause, back, forward, and **Slow** (0.7 times the learner's own speed, never under 0.5, until the text is closed). A pause goes on from the start of the paragraph. The screen stays on while the voice plays.
  - The paragraph being read is the place kept. A text heard to its end counts like one read to its end, and the panel closes on the questions. Until then, having the end in view marks nothing.
  - It pauses when the page closes, the app goes to the background, or another sound starts, and plays on when an Android phone turns (`rememberIsRecreated`).
  - « […] », where a passage is left out, isn't read.
  - Without a French voice, the panel says how to add one, and the text stays open to read.

#### The learner's own texts

Code: `ui/reading/OwnTextScreen.kt`, `ShareTextScreen.kt`, `core/reading/OwnTextForm.kt`, `data/OwnTexts.kt`.

- **Your texts** stands in the library above the level's texts while no filter is on, the last added first. The search of the app finds them by both titles. How they are kept is in [DATA.md](DATA.md#the-learners-own-texts).
- A text of the learner's own is a `ReadingText` with `own` set, so the page, the listening, the places kept, and the marks are those of any text. It has no form, note, glossary, or questions, and the line at its end says that nobody checked its French. There is no report button, since a report would publish the text. Sharing is in the bar, and the rest is in the ⋮ menu.
- It is left out of what the app picks or counts by itself: **Next at your level**, the level's numbers, example sentences on word pages, and the picture of progress. Today only offers to finish one that was begun.
- `OwnTextScreen` adds and changes a text. Paragraphs are parted by empty lines, or are each a line when there are none, and lines that a PDF broke in the middle of a sentence are joined. A line that starts with `en |` is the English of the paragraph above, which the page says once there is a text. Without a title, a pasted heading becomes the title: a short first line with an empty line under it, not ended like a sentence. English under it is the title in English. Where there is no heading, the first words are the title and stay in the text too. The English title and the source can be given once the text is added, under **Change this text**.
- A text can have 40,000 characters with its English, a title 100, and a source 200. A longer one can't be added, and the page gives both numbers. Nothing is cut without saying so.
- On a wide window the text as it will look, or what is wrong with it, stands beside the form. On a phone it follows.
- **Share this text** shows the whole message before it goes: how to use it, then the lines from `OuiLearn-text:1:` to `:end`. A message with a later number says that the app needs an update.
- A message that arrives, pasted or shared from another app, is shown before anything is saved. If the learner has the same text, the page offers to open it. If they have one with the same title, they choose between replacing it, which has an Undo, and keeping both.
- `PastedErrors` (`ui/components`) lists what couldn't be read: the line's number, the line, and the reason. It names the first 50 and counts the rest. **Copy the errors** copies them as text for whoever wrote the message, **Paste again** goes back to the field, and **Leave them out** carries on with the rest. A line that starts with a word the form doesn't have is always listed, and what was broken off it counts as the same line.
  - **Listen to a text** in Practice, or from its tile on Today (`ListenRoute`), is the same library, and a text opened from it starts to play (`ReadingRoute.listen`).
- A text can end with **Did you understand?**: multiple-choice `ReadingQuestion`s, each answered on its own card. The card then shows the right choice and points to the line that gives it (`why`). The questions count for nothing. They are there to check understanding.

### Topics

Code: `ui/topics`.

The topics with their progress from `entry_topics`, and a page for each.

- `TopicsScreen` shows them as tiles with how many of their words are started, or as rows beside the open topic on a wide window. Topics in focus come first, in the order set as the page opens, so a tile doesn't move away when its focus changes.
- `TopicScreen` has the topic's words, then its expressions, each with where the learner is or **Add**, one **Practise** button for a study session, and the one place to put the topic in focus. Two rows above the words unfold its lessons (those with the topic in `Practice.topics`) and its reading texts (`ReadingText.topics`).
- The bar and its numbers count words started. Known and Learning beside a word follow the same rule as Progress.
- `Settings.topicPracticeCounts` (key `topic_practice_counts`, the **Count as reviews** switch on a topic's page) is on by default. While it is off, a topic's session is free practice. `StudyRepository.practiceSession` reads up to 20 of the topic's words in any state, and `SessionCards` grades them in memory without writing cards or reviews, so the goal and the streak are untouched. A routine step for that topic still counts the words. Again puts the card back three cards later, and undo works on that queue.
- Marks from the ⋮ menu (`StudyViewModel.flag`) and notes (`saveNote`) still save, as they do anywhere else, since the learner asks for them.
- Putting a topic in focus asks how its words should come in. Mixed in (`Settings.topics`) puts its topic-deck words in the pool, a little earlier within each level. First puts the topic in `Settings.firstTopics` as well.
- `StudyRepository.buildQueue` fills the day's new cards from the first topics before anything except words the learner added on purpose, one topic after another in turn. Once they run out it tops up from the usual query, so a topic whose words have all been started stops taking places on its own.

### Tapping words

Code: `core/text/WordMarker.kt`, `ui/components/Words.kt`.

Finds the words of a text and opens a sheet for the one tapped.

- `WordFinder.wordMarker()` builds an index of every entry, the learner's own cards included. It builds it once and off the main thread. Screens that open together wait for the same build, and the verb forms file is read once.
- The index has each entry by its dictionary form, with and without its article or reflexive pronoun. It adds the regular plural, feminine, and -er/-ir verb forms. A real dictionary form beats a generated one, and an easier word beats a harder one.
- `ConstructionForms` adds the other ways a sentence writes a fixed phrase: another person or tense (*il lui arrivait de*, *il fallait que*), a question (*faut-il que*), or the spoken *c'est pas*. The conjugated verbs of the other phrases are read in `Expressions`, whose rules also tell a construction from the same small words side by side by chance. Those rules name a card by its exact term, so change both together.
- `WordMarker.marks` finds words in a sentence, longest expression first, never across punctuation.
- `WordMarker` is the way in, and the work is split behind it: `WordIndex` knows every spelling, `Expressions` finds the ones of several words, `WordSenses` picks a word's meaning from the words around it, and `WordLookup` answers searches.
- A participle can be a verb or an adjective. `WordSenses.other` gives the reading the marker didn't pick, and the sheet offers it.
- `WordTools` is the per-screen helper that lessons, situations, and reading hold in their view model. The trainers, drills, and word pages get theirs from `TapWords`, which makes one the first time it is needed. It exposes `WordMarks` (the marker, a text's own glossary, the learner's level and known words, and whether **Underline words to learn** is on) and the state of the word sheet.
- The words of each paragraph are found once per open text (`TextWords`). The level, known words, and underline setting are applied over them, so adding a word from its sheet doesn't find every word on screen again. Reading hands over a text's paragraphs with `setText`, and they are found in the background before the text is drawn.
- The sheet's **Add to my cards** calls `StudyRepository.prioritise` and then the screen's `onLearned`, so a lesson's word list or a situation's buttons update at once.
- `MarkedText` turns each found word into a `LinkAnnotation.Clickable`, so taps and TalkBack work without custom gesture code. It draws the dashed underline itself from the text layout, under the baseline.
- `FrenchText` is the French of a question. It is plain text until `answered` is true, and has no underlines. The argument has no default, so a new trainer can't forget it.

### A word's page

Code: `ui/entry`, `data/WordSentences.kt`, `core/text/SentencePairs.kt`.

The page leads with the word, its meaning, and **Add to my cards**, or how its cards are doing once it is in them. Its synonyms, opposites, and examples come next. Then come the common mistakes about it, the constructions and expressions that use it, and **Where you'll meet it**. These are looked up in the decks, lessons, and texts and can take a moment longer, so nothing above them moves under a finger.

- `ExpressionWords` (`core/text`) works out which words an expression is made of, with the word finder, so there is no list to keep. `WordFinder.expressionWords()` keeps the result with that finder. Constructions stand under a heading of their own before the expressions, the easiest first. Three show at first, and the rest when asked for.
- Words such as « être », « faire », and « pas » (`LIGHT`) count only in an expression that has no other word, since they are in hundreds. Grammar words never count. What a construction has in brackets doesn't either.
- `MISREAD` in the same file holds the expressions whose words the finder takes for others, such as « tomber des nues ». Look at it when expressions are added.
- An expression's page has **Word by word**, with a link to each of those words.
- **Where you'll meet it** shows up to three sentences from lessons and texts at the learner's level or below. The nearest level comes first, and lessons and texts take turns. Each has its English and the way to where it comes from. With no sentence to show, up to three places that use the word stand there themselves, and more are behind **Everywhere you'll meet it**.
- An expression, a construction, or a linking word also leads to the lessons that practise it (`Lessons.practising`), their grammar points, and its families in Browse.
- `SentencePairs` cuts a paragraph and its English into sentences, and gives them only when both sides have the same number. So a sentence never stands over the wrong English.
- A sentence shows only when the word finder reads the word there as this card and as nothing else.
- The sentences are for the page. They never become part of a card. A word of the learner's own that is in no lesson or text has a button to write a sentence for it instead.
- A card with explicit meanings (`Entry.explicit`) shows them on a line of their own while **Show explicit meanings** is on. While it is off, a word that learners could embarrass themselves with (`Entry.explicitWarning`) has a notice that it can also have a vulgar or sexual meaning. It names France or Québec when it has it only there. A tap on the notice opens `CardSettingsScreen`, which is the **Cards and lessons** folder of Settings as a page over this one, scrolled to the switch. Back returns to the card. In a study session the notice is plain text.
- **Synonyms** also has what the other region says, each with its label. The words of the learner's region come first, then those both regions use, then the other region's. **Show region-specific equivalents** in Settings leaves the last ones out.
- A synonym or an opposite opens its card with a tap when `DeckRepository.namedBeside` finds one that is certain (`core/deck/AlternativeCards.kt`). The arrow beside a word shows that it has one. On a study card they stay plain, because opening a page there would leave the session.
- Words and grammar points opened one from the other make a row (`LinkedPages.kt`). Back goes through it page by page, and from the third page `LeaveLinksButton` leaves it. Each page's place in the row is saved with it, so both still work after the phone is turned or Android has closed the app. A lesson, a text, or a note between two words starts a new row. [DESIGN.md](DESIGN.md#moving-between-screens-vibration-and-sound) has the reasons.
- The learner's note, once there is one, stands above the sentences. Without one, **Add a note** opens the field in place. **Reviews** says when the last one was, and opens each card's figures.
- That note saves itself half a second after the last letter, and when the page is left. Under it are the free notes the word was added from, then those written beside its page.
- A card of the learner's own has the tag **My card**, and is one of their cards from the start. Deleting it can be undone, with its note.

### A new card

`EditEntryScreen` makes a card of the learner's own, or changes one. It asks for the French and the English.

- `TypedNoun` (core) reads the French as typed. When it may be a noun, the form also asks for its gender, because Le or la can't ask about a noun without one. « une », « la », and the like in front of it pick the gender, and the card is saved without the article, since `Articles` adds it where the card is shown. Without an answer the word is saved with no gender.
- Type, level, formality label, region, example, and note are under **More details**. Its line sums up what they are set to. It opens by itself when one of them holds something, as when a card is changed. A wide window shows them in a second column instead.

### Cards from a list

Code: `ui/wordlist`, `core/wordlist`, `data/WordLists.kt`.

`WordListScreen` (`WordListRoute`) turns a list of words into cards. The page for a new card leads to it while nothing is written there, and so do the search (`SearchPlace.WordList`) and, on Android, a list shared from another app. On a wide window what the list gives stands beside it. On a narrow one it comes after **Check the list**.

- `WordList.read` takes one word or expression to a line. The English comes after a tab, an equals sign, or an arrow, and failing those a semicolon, a dash between spaces, or a colon. When nearly every line has one comma and nothing else, the comma is what stands between them. Bullets and numbers in front are dropped. A line without French, or too long for a card, is listed with its number and the reason. A list has up to 500 lines and 40,000 characters, and a longer one isn't cut but refused, with both numbers.
- `ListFile` reads text and CSV files as UTF-8, UTF-16, or Windows-1252, and the text files of Anki. Where the columns have names it takes the French and the English, and otherwise the first two that hold words. A column of genders is used, and the page says how many others were left out. Cells pasted with their headings are read the same way. A spreadsheet or a PDF isn't read, and the message says to save it as CSV or to copy the cells.
- `ListedFrench` reads the gender from the article and from marks such as (f) or (pl), also in « valise, une » and « un/une élève ».
- `ListMatcher` finds the cards with `WordMarker`. A card counts when the word is its dictionary form, whether masculine, feminine, or reflexive. Another form, such as a plural, or a word with an accent missing is only offered. It also tells which side is the French, and the page has a button to swap the two when most lines find no card.
- What is still to decide comes first, under **To look at**: several cards for one spelling, a near form, an English that the card doesn't have (OuiLearn's card is picked until the learner says otherwise), and a word without a card or an English. Each can also be left out. The other cards have a tick to leave them out. A word marked **Ignored** starts without its tick, and one already among the learner's cards stays as it is.
- `WordLists.add` saves everything in one transaction: the cards of the learner's own, the priority of each word (see [the order of new cards](STUDYING.md)), and a note of the kind `Pasted` with the list as it was written and its words in `note_words`. The page then opens that note, which has **Practise these**. `undo` takes all of it back, except what has been studied or changed since.

### My notes

Code: `ui/notes`, `core/notes`, `data/Notes.kt`, `data/NoteDrafts.kt`.

Everything the learner wrote is in one list (`NotesScreen`, `NotesRoute`), last changed first: notes on words, sentences and verbs kept with a pin, texts pasted from elsewhere, and free notes. It is reached from Today, Browse, and the search. How notes are saved and joined is in [DATA.md](DATA.md#notes).

- `WriteNoteButton` is in the bar of a lesson, a text, a situation, a mistake, and a word. It opens the note written that study day, or a new one named with the date. The page goes with the note once something is written beside it, and shows the note at its end (`NotesOnPage`).
- `NoteFrame` decides where the note opens (`notePlace`). On a page of at least 940 dp it stands beside it, on the side away from the tabs, in the overview's place. On a tablet held upright it covers the lower half. Anywhere else, and where large text leaves too little room, it has its own page. `OpenNotes` holds the one that is open, so it stays from page to page.
- `NoteDraft` saves every letter in the app's scope, through `ProgressWriter`. A note open in two places is one draft. So a page with a note never asks before it is left. While a save fails, the text stays and the line under the title says that it isn't saved yet.
- A new note is made with the first thing written in it. One left empty goes when it is closed, unless the learner named it, and Undo brings back what it held.
- `NoteWords` (core) finds the French word at the cursor, or the words selected. In a line that is clearly English it finds nothing until something is selected. A word that isn't in the decks as typed is tried without its accents, and shown with a question mark. The line at the foot of the note is silent for a screen reader until the learner goes to it.
- A word added from there is recorded in `note_words`. **Practise these** asks those words as free practice.
- `PinButton` is on the yellow panels: missed sentences, the sentences of a lesson joined at its end, the verb on Conjugation's first page, and the phrases of the day. The note's ID comes from the page and the French (`keptNoteId`), so a second press finds it again and takes it out.
- Someone whose tiles on Today are their own is offered one for My notes after their first note, once (`Settings.notesTileOffered`, key `notes_tile_offered`).
- **Take notes from a backup** is in the menu of My notes and in Settings (`TakeNotesViewModel`). It says what would come before anything does, and Undo stays until the page closes.
- The letters with accents, and « and », show while the cursor is in the note. Tab goes on from the text to the line with the word and then to the letters, and Esc leaves the note for the page beside it.
- A note holds up to 40,000 characters. More than that isn't put in, and the page says so.

### Links and info

Code: `ui/components/Links.kt`.

The chips that join screens, and the info sheets.

- `AppLink` and `RelatedLinks` are the chips that join lessons, situations, mistakes, reading, and topics. The nav host turns a link into a route in one place (`openLink`).
- A topic's link opens its page, except under a lesson's **Practise it**, where it starts a session with the topic's words (`LinkKind.TopicPractice`).
- Lessons and common mistakes link to the grammar point they are about (`GrammarPoints.of` and `forMistake`). A word's page links to its topics and, inside a verb's conjugation, to questions on that verb if Conjugation asks about it. A verb whose card only has a meaning with *se* is asked that way (`ConjugationVerb.of`): the page of *réfugier* leads to *se réfugier*.
- In a situation, another way to say an expression opens its card when it has one (`DeckRepository.namedBeside`).
- Lessons list their situations, mistakes, and families of expressions and constructions (`tools/lessons/related.py`), and reading texts list their lessons and topics. A text also ends with up to three of the grammar points that quote it. The reverse links are worked out when a screen opens.
- A word's page has up to three sentences from lessons and texts under **Where you'll meet it** ([A word's page](#a-words-page)), and a link to every lesson and text that uses the word, from `WordFinder.lessonUses()` and `textUses()`. Every text, or every lesson example, is read with the word finder once, on the first page that needs it. The result is kept with that finder, so it is worked out again only when the finder is.
- A lesson's or a mistake's `Practice` (`core/lessons/Practice.kt`) becomes a **Practise it** row (`practiceLinks`). When a lesson is passed, its first trainer is the end page's main button instead (`practiceStep`).
- A Conjugation link carries its tenses in `ConjugationRoute(tenses)`. It starts one session with them through `ConjugationViewModel.start(tenses)`, without saving them as the learner's choice. A verb found in the search opens `ConjugationRoute(verb)`, which asks only that verb in the same way.
- A phrase trainer link carries its cards in `PhraseRoute(kind, focus)`. It starts one round with them asked first (`PhraseViewModel.startFocused`, `PhraseDrill.round(first = …)`), and adds them to the selection for that round, even at a level it leaves out.
- Each screen does this once per visit (`rememberSaveable`), so going back to the setup shows the learner's own choices.
- `InfoButton` opens a sheet for a `FeatureInfo`, which names its text and the `InfoSetting`s it can change in place.

## Browse, routine, and progress

### Browse

Code: `ui/browse`, `core/text/BrowseSearch.kt`.

The tab's first page (`BrowseScreen`) has the way into the search, four counts of the learner's words, My notes, the [looked-up words](#looked-up-words) once there are any, the words that keep slipping, and the ways to look something up: topics, expressions, grammar, situations, level, and all words and expressions. On a large window, a learner without words yet has those ways and My notes as tiles, in one row or two full ones (`FindByTiles`).

- The counts come from `StatsRepository.wordCounts`, one query. Each opens the word list on the filter in `WordGroup`, and `BrowseSortTest` checks that the list holds as many words as the count.
- **Still slipping** shows the first of Progress's hardest words: six as buttons on a phone, or eight with their meanings on a wide page.
- Situations (`SituationsScreen` in `ui/phrasebook`) are grouped into folders (`groups` in `situations.json`, and each situation's `group`), shown collapsed. Each situation lists its entries from their `uses` field, sorted from formal to casual. The drill above the folders asks for a register.

The word list (`WordListScreen`, `WordsRoute`) has the filters and the order. `wordsStart` gives what it opens on.

- Under the search field the list is split in three: all, words, and expressions (`ListPart`), each with how many it holds for the search and filters now set (`PartCounts`). Every card that isn't of the type Word is an expression. Among the expressions, one kind can be listed alone (`BrowseFilter.kind`), and **Practise** opens the trainer for the kind shown. A second choice lists one family of them (`BrowseFilter.family`, `FamilyChip`). Its sheet names every family of the kind shown, under the headings of `FamilyGroup`, with how many cards each has for the search and filters now set. The learner's own expressions have no family and are listed there as **My cards**. The lessons that teach the family picked come before its cards. Clear all leaves the part as it is. In a low window, or with very large text, the parts and filters scroll away with the words, which would otherwise have no room.
- On a wide window a word opens beside the list in a `WordPane`. The words, grammar words, and grammar points opened from it take its place there, with the same rules as a row of linked pages, and every other link opens over the list. The arrow keys go through grammar words too. The search and My notes use the same pane. It keeps the place of each page in the row, and drops them all when another word is picked.
- A to Z sorts on `BrowseSearch.sortKey`, which ignores case, accents, brackets, and dots, so *(ne…) pas pour autant* sorts under N.
- With nothing picked (`BrowseFilter.sort` is null), the list is A to Z, or Best match while something is typed. Best match goes from closer matches to looser ones (`BrowseSearch.rank`, `BrowseViewModel.bestMatchPlace`). Equal matches go by level and frequency. A grammar word counts as A1, after the A1 cards: *donc* comes before *tellement* for "so", and *bien* before *bah* for "well". Only its first meaning, before a semicolon, counts as one. A search that is itself a grammar word puts that one first.
  1. The word itself, which for a construction is what stands before its *+* or its dots (*tenir à* for *tenir à + infinitif / nom*). When several words differ only by accents, the one typed with its accents comes first (*pâté* before *pâte*).
  2. The words the search is a form of, in frequency order (*suis*: *être*, then *suivre*).
  3. Words whose first meaning is the search, then those where it is the first meaning once "to", "a", or "the" is left out (*cough*: *toux*, then *tousser*). A meaning that lists several, such as "(les pâtes) pasta, noodles", counts each one, with brackets left out.
  4. Words with the search as another meaning, a variant, a synonym, or a tag. An English plural counts here for the meaning it is the plural of (*wolves*: *loup*), with `EnglishPlurals`. Here "a" stays on: without accents a French synonym such as *à sec* reads "a sec", and is no meaning "sec".
  5. A word found in a phrase typed (*aller* in *elle est allée*), then words that start with the search, then words with a form that starts with it (*fire*, the start of *firent*, finds *faire*). The grammar words of a phrase typed come after the cards that hold it, since the *on* of "come on" is also a French word.
  6. Words with another field that starts with the search, then with a word inside that starts with it, then the rest. Expressions found only by the name of their family (*body idioms* for "body") come last.
- An order the learner picks (Most common, A to Z, Level, or Progress) holds while they search. Picking the order the list already has keeps no choice, and Clear all goes back to none. Level and Progress sort A to Z within a level or a status. Progress puts grammar words last, as they have no progress.
- A phrase is found as it is said: *casser les pieds à quelqu'un* finds *casser les pieds à qqn*, and *ne jamais* finds *ne… jamais*. An expression typed whole comes before the words in it, also without its article, its reflexive pronoun, or its *à qqn* (`BrowseSearch.names`): *poser un lapin*, *casser la tête* for *se casser la tête*, *mener qqn en bateau* for *mener (qqn) en bateau*. So does a meaning with a bracket in it, "to give a hand" for "to give (someone) a hand" (`BrowseSearch.phraseMeanings`). The French words in the parts of an unknown hyphenated word come after it too: "far-fetched" lists *tiré par les cheveux* before *far*. An American word that British English spells another way in one sense finds both, so "check" finds *chèque* and "practice" *pratiquer* (`EnglishSpelling.otherReading`).
- A grammar word is left out when a hand-written card teaches the same word (`RowsIndex.deckTerms`), as *puisque* and *ne… guère* do.
- The search field turns off autocorrection on Android and iOS, so a French word isn't corrected into an English one.
- Search ignores accents unless **Strict accents in search** is on (`Settings.strictAccentsSearch`, key `strict_accents_search`, off by default). It is a switch at the top of the filter sheet and in Settings, General, and a chip under the search field while it is on. As a setting, it stays on through Clear all. The search texts stored with the entries have no accents, so `SearchTexts.accented` reads every entry once, decoding only the fields searched and splitting the work across the cores, and keeps the texts with accents until the cards change or the setting goes off. For the learner's own cards, the only ones edited in the app, it also keeps the stored text from that read, so a card edited since is searched by its term and meaning until the texts are read again. Until they are read, the list with nothing typed still shows, and a search waits with the loading bar. `WordMarker.lookup` then keeps only the accent-free matches that leave no accent out, so *ete* finds neither *été* nor *être*. *Œ* still matches *oe* (*oeufs* finds *œuf*), and the 1990 reform's spellings are still found (*boites* for *boîte*), as with **Strict accents** for typed answers.
- While **Show explicit meanings** is on (`Settings.showExplicit`, key `show_explicit_meanings`, off by default), a few letters of an explicit meaning find its card. A row found only by such a meaning shows it after the first one. `SearchTexts.explicit` reads these meanings from the cards once. An ordinary word that is unlisted because of its other meaning (*baiser*) is then found by a few letters too. A word that is vulgar in itself is still found only when searched for in full, by its own name or its English. No unlisted word is found by a synonym or a tag, but a lesson's sentence is. Nor is one found by leaving out an accent when an ordinary word is written as typed: *monte* finds *monter* and not the crude *monté*, while *batard* finds *bâtard*.
- A word used in one region has the region beside it in every list, since two words for one thing have the same meaning beside them.
- The filter sheet allows several statuses, levels, and regions at once. Each is a set in `BrowseFilter`, and an empty set means all.
- Some words are filed as one kind but also known as a linking word or a construction: the grammar words *et*, *parce que*, and *ne… que*, or the frequency adverbs *cependant* and *ensuite*. They are listed under that kind too, from the curated lists in `core/deck/AlsoListedAs.kt`. Their own type, which study settings use, doesn't change. `BundledDeckTest` checks that every word on those lists is in the content.
- Tapping a grammar word opens `GrammarWordScreen` (`GrammarWordRoute`). It shows the meaning and note from `grammar.json`, the lessons that teach it (`Lesson.teaches`), the other lessons and texts that use it, a report button, and **Add to my cards**. That saves it as the learner's own card, and the button becomes **Open my card** once it exists.

### Search

Code: `ui/search`, `core/search`.

One search for the whole app (`SearchScreen`). It opens from Learn, Browse, the sidebar, and Ctrl K.

- Words come from the word list's own search (`BrowseViewModel`), so both find the same ones in the same order. Words and expressions are two groups of up to five, the one with the best match first, each with a link to the rest in the word list.
- `ContentSearch` finds what ships with the app: grammar points, lessons, practice, topics, situations, texts, and pages such as Settings. It goes by names in both languages (`NameSearch`), a text by its author too, a topic by its summary (*pharmacy* finds Health and medicine), and a lesson or a common mistake by the names of its grammar point. One or two letters find only words and grammar.
- `SearchPlace` lists the pages and trainers it can find, with their other names. `PlaceLook` gives each an icon, a title, and what it opens, and `PlaceLookTest` checks that every one has a page.
- The learner's own texts are found by their titles, with the other texts.
- The learner's notes are found by any word in their title or text, with or without accents (`NoteSearch`).
- A group with no result isn't shown. When nothing is found at all, the page offers to make the text the learner's own card.

### Looked-up words

Code: `ui/lookedup`, `LookUps` in `data`.

The words whose page or sheet was opened lately are listed on a page of their own (`LookedUpRoute`), by day, the last one first and each once. The latest five also show in the search before anything is typed. The page is reached from there, from Browse, and by its name in the search.

- A look-up is a word opened from a list, a search, a text, or a link. `RouteScreen` records the word pages its `Navigator` opens, `WordPane` those opened beside a list, and `WordSheetHost` the sheets. Nothing else does: a card seen in a session, going back to a page, a new card just saved, a word passed with the arrow keys, and a word opened again from this list all leave it as it is. A tapped name or a word OuiLearn doesn't have leads nowhere, so it isn't kept.
- **Keep looked-up words** is in Settings under General and at the top of the page (`Settings.lookUpsKept`): for one week (the default), until cleared, or not at all. Keeping none deletes the list, and a week drops what is older.
- `LookUps` takes out old words at every start, change, and choice, and each minute the app is open. A word dated in the future, or before the app existed, gets the current time, so its week starts then. While the clock itself has lost the date, nothing goes.
- Each word can be added to the cards or removed, and the bin clears the list. Removing and clearing both offer **Undo** and ask nothing first.
- A word that only a text's glossary explains has no page, so it opens its sheet. Once it is a card of the learner's own, both are one line.
- Explicit meanings never show in the list, whatever the setting for them says. An unlisted word, such as a swear word, is on the list's own page, but the search shows it among the latest five only once it is one of the learner's cards.
- Deleting a card of the learner's own takes it off the list, and **Undo** puts both back. `AppData` drops words whose card is gone in any other way, at each start and after a restore.
- On a large window, a learner without words yet has no way to it among the tiles of Browse, which fill whole rows. The search leads to it.
- `LookUpsTest` covers the times and the clock, and `LookedUpWordsTest` the pages.

### Routine

Code: `core/routine`, `data/RoutineTracker`, `data/Routines`, `ui/routine`.

A card on Progress and one on Today show it, and both open its page, as the **Routine** row in Settings does.

- `routineState` (`ui/today/RoutinePanel.kt`) decides what the card on Today says. Reviews and new words are no steps there, as the study panel covers them. The steps left today are listed, up to three, those still to do first. With them all done it says how many and the routine's streak. On a day without steps it names the next one (`nextStep`), and once every named lesson and text is done it offers to change the routine.
- While steps are left, **Next for you** gives them its place, unless it holds an offer or a question. The card then takes one line, or lists the steps under it where the page has two columns.
- `Routine` (kept in `Settings.routine` as JSON) holds the days of the week, the daily items, and up to four long-term goals. The daily items are reviews, new words, Le or la, conjugation, each phrase trainer, lessons, texts, Common mistakes, and Situations, each with a target.
- A step (`RoutineItem`) can be narrower than its kind. In the setting it names a tense for Conjugation, or the topic, lesson, or text (`of`) for the kinds `Topic`, `NamedLesson`, and `NamedText`. A routine holds up to 12 steps, each once, and can have a name.
- Each step that repeats has its days. A step on all the days of the routine follows `Routine.days`, and only one with fewer keeps its own (`RoutineItem.days`). `Routine.days` is always every day with a step on it, since that is all that 1.2.0 reads. A routine from before 2.0.0 has its days on every step, so nothing moves. A day without a step is a rest day.
- A named lesson or text can have a first day. `RoutineItem.days` holds the day of the week, and `from` the date it stands for. A message carries both while the date is still to come (`Routine.sentOn`), so “From Monday” sent on a Friday is the Monday the sender means, and once that Monday has passed the lesson is asked for at once. Without a date, the day is worked out when the routine is used (`RoutineItem.acceptedOn`): one that has passed that week means at once, and on a Sunday the days are those of the week to come. Until then the step isn't asked for, on any page or in a reminder. On its day it is, and on that day of each week until it is done, even when nothing else falls on it. A saved routine keeps the date, so a lesson that was already on the list is there when the learner comes back to it (`RoutineItem.resumedOn`).
- A named lesson is done once it is passed or marked as done, and a named text once it is marked as read. It keeps its place in the list until the end of that day, then leaves it. The day and the streak never wait for one, since it can take days. A routine of only named steps has no routine days, so none can be missed, and it is finished when all of them are done (`RoutineStatus.finished`).
- The routine page (`RoutineScreen`) lists the steps, the goals, and the reminder. A menu holds the name and **Paste a routine**, and **Change** opens **My routines**. A step has a page of its own (`RoutineStepScreen`) with its tense, topic, lesson, or text, how much of it, its days, and what counts. On a wide page the step opens beside the routine instead, in the place of the message to share, and the days can be changed in the list too. A tablet held upright has the message under the routine. **Add a step** (`AddStepScreen`) adds it with the usual amount and then opens that page. It leaves out what is in the routine already, and says so when nothing else is left.
- A lesson or text that was done before the step was added has `RoutineItem.again`. It is done once it has been done again, and `RoutineTracker` then takes the mark off.
- `Routines` changes from one routine to another in one save. Only the name, steps, and days change. The goals, the reminder, the daily goal, new cards a day, and the days already done stay. The routine that was in use goes to `Settings.savedRoutines`, in the place of the one that is used if that was there, and the change can be undone from the message that follows it.
- **My routines** (`RoutinesScreen`) has the routine in use, up to 20 saved ones, and three ready-made ones for the learner's level (`ReadyMade`), named by what they hold. A tap shows a routine before anything changes. A saved one can be renamed or deleted, and a deleted one put back. With 20 saved, another can't be used or saved until one is deleted, so none is ever dropped.
- Once every named lesson and text is done, the page offers to change to the first saved routine, or to carry on with the steps that repeat.
- Reviews and new words are the same numbers as the daily goal and new cards per day, so there is one setting for each.
- `ActivityProgress` counts each activity per study day (in `activity_counts`), and each tense on its own as well. Reviews and new words come from the database, and so do the words of a topic answered today. Free practice of a topic saves no review, so it adds its words to a count of their own.
- `RoutineTracker` combines them in the app's scope. It records each study day on which the whole routine was done (kept in backups) and announces it once, so `RoutineCelebration` shows confetti over whatever screen is open. Changing the routine to one whose steps are done already records the day without the confetti.
- Reminders list what is left of the day's steps, each by its lesson, text, topic, or tense if it has one (`nameOf`). If the learner asks, they stay quiet on rest days. A routine of only named steps reminds on the routine's days until they are done, and then the reminders go by the cards.
- The routine streak counts routine days in a row (`routineStreak`). Rest days don't break it. Each rest day is recorded in `rest_days` as it passes, so a routine changed later leaves the streak alone. `RoutineTracker.catchUpDays` does so at the first look at a study day: today, if the routine asks for nothing then, and the days since the last look, by the routine in use at that look. A day is a rest day if it began or ended as one, so trying another routine for a moment changes nothing. The first time, it goes back to the first day done and uses the current routine for all of it, as the streak did up to 1.2.0. A rest day on which the routine was done after all counts.

#### Sharing a routine

- `RoutineCode` writes the name, days, steps, and the dates that lessons and texts wait for as letters and digits with a checksum: `OuiLearn-routine:1:…:end`. Goals, reminders, progress, the daily goal, and new cards a day are never in it. The number is the form of the code. A later form reads as `SharedRoutine.Newer`, a code with a part missing as `Damaged`, and steps of a kind this version doesn't know are counted and left out.
- The letters for the kinds of step and the order of the fields never change, since messages stay in people's chats. `RoutineCodeTest` pins a whole code.
- **Share this routine** puts the code at the end of a message that anyone can read. A phone opens its share menu (`rememberShareText`), and a computer copies the message. On a wide page the message stands beside the routine.
- `RoutineGetScreen` reads a pasted message. It shows the routine before anything changes. The learner can use it, save it for later, or add its steps to their own, as many as there is room for. Lessons and texts they have done before are marked, and they choose whether to do them again.
- The learner's own texts that a routine names follow the code in the same message, in the order of their steps, and the page says so before it is sent. A step whose text was deleted is left out. A message of more than 100,000 characters can't be sent, since other apps cut or refuse one.
- `OwnTexts.arriving` gives each step its text when the message comes in. A text the learner has already is used as it is, and one that is missing or incomplete leaves its step out and is counted on the page. New ones are added when the routine is used, saved, or added to theirs, and Undo takes them out again.
- On Android, a message shared or selected in another app opens at once, a text on its own page and a routine here (`Launch.Received`). `OpenNotes` hands the message over whole. If Android closes the app while a very long one is open, only the routine's code comes back, and the page then says that the texts are missing.

#### Routines in weeks

Code: `core/routine/Course.kt`, `core/routine/CourseForm.kt`, `data/Courses.kt`, `ui/routine/CourseScreen.kt`, `ui/routine/CourseGet.kt`.

- A `Course` has a name and up to 40 weeks. Each `CourseWeek` has a number, up to 12 steps, and maybe the Monday it starts on and what it is about. A week without steps is a week off. The code says course, and the app always says routine.
- The learner uses one week at a time. **Use week 3** makes it the routine in use like any other, with the ID of its course and its number (`Routine.course`, `Routine.week`). Reminders and the streak know nothing of weeks. A week off can't be used, so the routine stays as it was.
- The next week takes the place of the one in use, which isn't added to the 20 saved routines, since its course still has it. Only a week the learner changed on the routine page is saved, and only the last such week of each course (`Settings.usingRoutine`). A saved week that gets a name of its own counts as any saved routine from then on.
- `Course.next` picks the week that the pages offer. With dates it is the week of today, or else the next to come, and a Sunday counts with the week after it. Without dates, or after the last one, it is the week after the one in use.
- When a week with a date has started and an earlier one is in use (`Course.started`), the routine card on Today says so in its line, and the routine page offers the new week. It never changes by itself.
- Once the lessons and texts of a week are done, the routine page offers the next week if its time has come or it has no date. Before that it says nothing, as there is nothing to choose.
- A course stands first under **Saved** in **My routines** and opens on its weeks (`CourseScreen`). A week has a page with its steps, which are changed on the same pages as those of a routine, and each change is saved at once. Changing the week in use changes the routine as well, unless the learner had changed that. A wide window has the weeks, the open week, and the open step beside each other.
- `CourseForm` reads and writes the lines of a message, from `OuiLearn-routine:2:` to `:end`. The numbers of a step are never above those that the step pages allow. Lines that an email broke in two are joined, and text around the message is ignored. So are the signs of a list, a table, or bold text. Days and `week` can be in French too. A line that starts something other than a numbered week, such as `Weeks 3-4 |`, is an error, and the steps under it are left out, so they never land in the week above. A step that lost its strokes is an error too, as is any other line without them under a title that is all there, and so are steps with a word they have no place for. Steps written under `:end` are read too, and it is an error if no other `:end` follows them. In a list there, only those that the routine doesn't have yet, or that stand under a new week, are read, since an assistant lists what it wasn't sure of in the same way. A second name or number in a step is an error, and a second routine in the same message is named as not read.
- An unknown name is an error, never a guess. `RoutineNames.close` finds up to three names that come near it, by a slip in the letters, by the title written after it, or by the words in it. A title that could be either of two of the learner's texts is an error as well.
- `RoutineGetScreen` shows `PastedErrors` first when a line can't be used, and then the weeks without those lines. A wide window has the message itself beside them, with its lines numbered, to correct and check again.
- Nothing is saved until the learner uses a week, saves the routine for later, or opens a week to change it. If they have one with the same name, the weeks in the message replace those with the same numbers, and the others stay. They can keep both instead.
- `from Thu | my text | Une fin de semaine à Québec` names a text of the learner's own by its title. **Share this routine** puts those texts under the routine, as with a code. The app looks for the title in the message first, then in Reading, where the newest text with that title counts. If two of the texts sent have the same title, the second gets a number.
- `docs/COURSE-ROUTINES.md` explains the lines and lists every name they can have. `tools/build_course_routines.py` writes it from the content (see [CONTENT.md](CONTENT.md#course-routinesmd)).

### Streak

Code: `StatsRepository`, `RoutineTracker`, `ActivityProgress`.

A day counts for the streak when the reviews of that study day reached the daily goal as it was that day.

- `RoutineTracker` records today in `goal_days` as soon as the reviews reach the goal. It takes the day off again if an undone review takes today back below the goal it was met at. A goal raised afterwards leaves it met.
- A trip west, or a later hour for a new day, can give the morning's reviews to the day before. The day stays met. A trip east can give last night's reviews to the new day, which is then met at once. Going back takes it off again, unless the learner has answered a card since the trip. `RoutineTracker` knows this until the app is closed, and leaves a day met that it finds met on opening.
- At the start of each study day, and after a restore, `RoutineTracker.catchUpDays` goes through the days since the last check (`goal_checked` in `activity_counts`), with the goal as it is then. The first time, that is the whole review history. Afterwards it is only the days the app was not running at their end.
- Checked days are never worked out again, so raising or lowering the goal leaves the past alone.
- A last check later than yesterday goes back to yesterday, so today's reviews count. That happens with a clock that was ahead, or a backup from such a device. Recorded days stay, those after today included, since a clock that is behind now looks the same as one that was ahead.
- `StatsRepository` takes the recorded days, and counts the days after the last check, today included, from the reviews. The best streak leaves out days after today.

### Progress

Code: `ui/stats`.

The page leads with the words known. Everything that isn't about the next step is one tap down.

- The first panel (`KnownPanel`) has the words known, the change in seven days, and the words being learned. The words known open the word list on them, and a level opens it on the words of that level the learner has begun (`WordsRoute`). Below them is a bar for each level the learner has begun. The paler part after the known words is `LevelProgress.learning` and `unsure`. Levels known to the end fold into one line, and the words marked **I know it** are counted apart. **What counts as known?** opens the rule in four lines.
- **Still slipping** has the words answered Again at least twice in the last 30 days (`ReviewDao.observeHardWords`), leaving out ignored words and those of a region the learner doesn't study. **Practise these** opens free practice with them (`StudyRoute.words`, `StudyRepository.practiceWords`), so no review is saved and the schedule stays as it is.
- **Your routine**, or the name the routine has, comes second. A wide window shows it at the top of the second column. It has the days of this week under their names, the streak, up to four of today's steps with how far each one is, and the long-term goals. A tap on a step opens it. When there are more than four steps, those still to do come first, and a link to the routine page says how many are left out.
- The week (`WeekRow`) has no dates, since a number in a circle reads as a count of the day's reviews. A tick is a day that is done, a tint one with something done, a dash one that went by, a dot a day of rest, and a pale ring a day to come or one before the first review. Today has a strong ring and its name in bold. Names shorten to one letter when large text leaves no room.
- While the routine is flashcards every day (`RoutineToday.followsGoal`), its week and streak are those of the daily goal, so Progress never shows two streaks that mean the same. With any other step, with rest days, or while a streak from a time with rest days is the longer one, the card shows the routine's own streak, and the row **Calendar and reviews** says how many days in a row the goal was met.
- **Show my routine** on the routine page (`Routine.enabled`) takes the card away, here and on Today. **This week** then has its place on Progress, with the days the goal was met and the goal's streak, and a row at the end offers to set up a routine.
- A wide layout has the room for the calendar and the last 30 days, so they are on the page there as well. With two columns they are on the left, under the words known, and the lessons of each level are on the right, under **Still slipping**.
- `ProgressPartRoute` opens one of two pages (`ProgressPart`): the study calendar with the charts, and the lessons and texts with stars and points.
- The calendar shows this month and the four before it (`StatsRepository.CALENDAR_MONTHS`), with weeks that start on the locale's first day. Each day is shaded as studied or as goal met, by the goal it had then (`Overview.goalDays`).

### Sharing progress

Code: `ui/share`, `data/SharedProgress.kt`, `ui/platform/Pictures.kt`.

The button at the top of Progress makes a picture of what the learner did in a week, a month, a year, or so far. It is a souvenir and never an assessment: it has no level, score, streak, goal, time, or missed word on it, and no name.

- `ShareRepository.history` reads what there is, and `ProgressHistory.periods` gives the times with something in them, which the arrows go through. A week begins on the same day as the week on Progress. The page opens on the last week that is over, or on this one if there is none before it.
- Lessons and texts done before 2.0.0 have no date, so they count only in **So far**.
- `SharedWords` chooses up to five new words, nouns and verbs mixed. It leaves out expressions, words over 14 characters with their article, slang, crude words, words with a notice about their explicit meaning, and the learner's own cards. A tap on a word offers others from that time, up to 400 of the deck's (`SharedWords.POOL`) and all of the learner's own. The choice is random but stays the same for as long as the period's words do.
- Words of the topics Health, Law, Politics, and In the news wait until there are no others. So do words elsewhere whose first meaning is violence, death, drugs, sex, or an insult, such as « tuer » (`HEAVY_MEANING`), and nouns whose first meaning belongs to their plural, such as « lunette » (`SharedWord.spare`).
- With fewer than five new words, the cards show known words reviewed in that time. The picture leads with the number of all the words known only while that time is under way, since the app doesn't know how many there were at the end of an earlier one.
- `SharePicture` draws 1080 by 1350 pixels, and the page shows the same drawing scaled down. Its colours come from the learner's colour set, in its light version. The text size and the theme of the app don't change it.
- `PictureSharing` opens the share sheet on a phone or a tablet, with the words of the picture as the message. A computer copies the picture. Every platform can save it as a PNG, which carries nothing but the picture.
- **The same in words** has the picture's text to copy. A screen reader reads it for the picture.
- The app never suggests sharing, and keeps no record of it.

## Languages and text

### Interface language

Code: `ui/AppLanguage.kt`.

English, France French, or Québec French.

- The strings are in `ui/src/commonMain/composeResources`: `values/strings.xml`, `values-fr/strings.xml`, and `values-fr-rCA/strings.xml`. The Québec file is generated from the France file by `tools/build_quebec_strings.py`, with only the strings Québec writes differently. Compose takes the rest from `values-fr`.
- Compose Multiplatform picks the strings by the default locale.
- The few strings Android shows itself (the app's name, notifications, launcher shortcuts, and the widget) are also needed as Android resources. `tools/build_android_strings.py` copies them into `app/src/main/res`: every string named as `R.string` or `R.plurals` in the app's code, or as `@string` in its resource files. CI fails when the copies are out of date.
- On Android 13+ the choice is stored by the system through `LocaleManager`, and it also appears in the app's system language settings (`res/xml/locales_config.xml`). On older versions it is kept in a small preferences file and applied in `attachBaseContext` of the application and the activity.
- A change of language doesn't restart the screen. The activity handles `locale` configuration changes itself, and the `layoutDirection` and `screenLayout` changes Android sends with them (`android:configChanges`), sets the new default locale, and passes the tag to `InterfaceLanguage` (`ui/components/InterfaceLanguage.kt`). That provides a new `LocalResourceReader`, so every string under it loads again in the new language while the state stays. The desktop window does the same with `Languages.shown`, menu bar and tray included.
- Setup and Settings offer the three languages by name, with no Default choice. Following the device (`AppLanguage.System`) shows as the language it gives, or English when the device's language is one the app doesn't have. Picking that language keeps following the device (`AppLanguage.shown` and `AppLanguage.choose`).
- Android 13+ keeps the choice outside the app's data. So the first setup after the data is cleared puts it back to following the device (`LanguageSettings.defaultOnFirstSetup`, marked in that same preferences file). **Reset OuiLearn** does the same with the English spelling.
- Topics and situations carry optional `title_fr`, `summary_fr`, and `prompt_fr` fields, and `frenchUi()` picks them.
- `AppLanguage.fromTag` matches the phone's language to the closest interface: same language and country, then the language alone. So a new language is one enum entry plus its strings. The steps are in [MAINTAINING.md](../MAINTAINING.md#adding-an-interface-language).

### English spelling

Code: `core/english/EnglishSpelling.kt`, `ui/EnglishChoice.kt`.

US, Canadian, or UK spelling for the English text.

- `EnglishSpelling` converts English text between the three word by word. It keeps case and leaves French alone: text inside « », and a word right after a French article.
- `canonical` and `sameAnswer` let `AnswerChecker.checkEnglish`, `ConjugationDrill`, and `BrowseSearch` accept any spelling, and the regional words for one thing (truck, lorry).
- `EnglishChoice` (Default, US, Canada, or UK) sets `Spelling.variant`, which is in the data module so the repositories can read it. The choice is kept in the `app_language` preferences file, so it is known before the first screen.
- Default follows the phone. It takes an English locale's country. Otherwise it takes Canada when `PhoneCountry.inCanada` sees a Canadian locale or time zone, so a French phone in Québec gets Canadian spelling. Otherwise it takes the first locale's country.
- Pickers offer only US, Canada, and UK, with the one Default resolves to selected (`EnglishChoice.shown`). Reset sets it back to Default.
- `decodeEntry` converts a bundled entry as it is read, but not the learner's own cards. `ContentRepository` converts the English keys of each content file as it loads it (`LESSON_KEYS` and the like). `DeckRepository.spellingChanged` drops what was converted before. Lists read straight from the database use `EnglishChoice.gloss`.
- Changing the spelling restarts the activity task, so no view model keeps the old one.
- The interface strings in `values` are British. `values-en-rUS` and `values-en-rCA` are generated from them by `EnglishStringsTest`, which fails when they are out of date (run `OUILEARN_WRITE_STRINGS=1 ./gradlew :core:jvmTest --tests '*EnglishStringsTest*'`).
- The strings Android shows itself (widget, notifications, and shortcuts) also get a British `values-en` from `tools/build_android_strings.py`. Without it, Android picks another region's folder over the default `values` for an English phone with no folder for its own region: `values-en-rCA` for English (UK), and `values-en-rUS` for English with no country.
- `AppLanguage.wrap` switches an English interface to `en-US`, `en-CA`, or `en-GB` when a spelling is chosen. It does so in the configuration and in the default locale, which the shared strings follow.

### Punctuation

Code: `core/text/Punctuation.kt`, `ui/components/French.kt`.

Deck text is written in France style.

- When it is shown, `fr(text)` re-spaces ? ! : ; and « » for the learner's region. France has a narrow no-break space before ? ! ;, and Québec has none. In both, a number keeps its groups of three digits (« 2 500 000 »), the sign after it (« 3,5 % », « 12,50 $ », « 85 M$ »), and a time its h and minutes (« 19 h 30 ») on one line.
- It also shows the apostrophes and quotation marks the decks type as ' and " as the typographic ones. *l'école* is drawn as *l’école*, and 'like this' as ‘like this’.
- French, and text that mixes the two languages (lessons, texts, notes, and titles), go through `fr`. English alone (meanings and translations) goes through `en(text)`, which changes the marks only.
- Speech, the Copy action, search, reports, and answer checks read the deck's own text, and so does the editor of a card.
- The *punctuation-spacing* mistake is marked `verbatim`, so its title and examples are shown as written.

## Look, layout, and input

### Appearance

Code: `ui/theme`, `ui/components/Motion.kt`.

- `OuiLearnTheme` applies the colours, pure black, higher contrast, and the app-wide text scale. The colours are the wallpaper's on Android 12 and later when chosen, and otherwise a `Palette`.
- It provides the composition locals `LocalCardFont` for French text, `LocalSwipeGestures`, and `LocalAnimations`. `LocalAnimations` is false when animations are off in the app or in Android. Anything that animates should check it, and take its length from `animMs` so the animation speed setting applies.
- It also gives `MaterialTheme` a motion scheme (`theme/MotionScheme.kt`, `ouiLearnMotionScheme`, tested in `MotionSchemeTest`). It uses Material's expressive springs, all snapped when animations are off, and otherwise with their stiffness divided by the speed squared. So Material's own switches, sheets, and indicators follow both settings too.
- The app's own motion reads `MaterialTheme.motionScheme` for small things. Whole screens, panels, and section heights use `screenSpring`, which is critically damped.
- `LocalAccents` (`accentsFor`) holds the colours Material has no role for: the amber of a feminine label, and the yellow of `NotePanel`. Both are stronger in the three warm sets (`WARM_HUES`). `AccentsTest` checks the text on them at 4.5:1 or more in every set, light and dark.
- `panelOutline()` is the outline a panel has with **Higher contrast** on. Every panel uses it.
- `ChoiceChip` is the chip for one choice among several, with its outline and tick. `Tile` and `TileGrid` lay out an icon, a name, and a line in columns, with the names of a row level, and become rows when a name would need a second line. With `nameLines = 2`, as in Topics, a name can take two, and the grid tries slightly smaller text before it gives up on columns.
- `tools/make_palettes.py` generates the palettes other than Classic into `ui/theme/Palettes.kt`. Each starts from one seed colour and takes Material 3's tone for every colour role. The hue is kept and the colourfulness reduced until it fits on screen. The script checks every text colour against its background at 4.5:1 or more.
- `Motion.kt` holds the shared pieces:
  - `rememberEntrance`: blocks settle in from top to bottom on a spring the first time a screen shows, not on every return to a tab
  - `rememberArrival`: the next question or an answer's feedback rises into place
  - `springProgress`: a step progress bar moves on a spring
  - `Unfold`: a section opens and folds back
  - `rememberGrowth`: charts grow in once
- `isDark` and `colorScheme` are plain functions, so `OuiLearnActivity` can paint the window in the theme's background before the first frame and keep it in step. The screens fade through each other when the tab changes or the activity restarts. The window's own colour follows the phone's dark mode rather than the app's theme, so without this it would show as a dark flash behind a light app.

### Buttons and rows

Code: `ui/components/Buttons.kt`, `ui/components/Chevron.kt`.

- Every filled, tonal, and outlined button passes `pressShapes()`, so its corners tighten a step while pressed. The answers to pick in a question are `AnswerChoice`s (`ui/components/QuestionPage.kt`), which blend to the look of a right, wrong, or unpicked answer.
- A row that opens another page ends in the shared `Chevron`, which nudges towards it while the row is pressed. A clickable `Panel` provides its presses through `LocalRowPresses`, and other rows pass theirs.
- `ConnectedChoices` is the connected button group for switching what a screen shows: Learn's sections, and the switch between **All**, **Reviews**, and **New** at the top of a study session on a wide screen (a phone has the choice in the ⋮ menu). The chosen button is a little wider, on a spring, and alone shows its icon.
- Every name is drawn at one size that fits the narrowest a button gets, so no name changes size when chosen. A count sits in smaller text under its name, so it never makes the names smaller. `ConnectedChoicesTest` checks the names keep the button size on a 360 dp phone. The group keeps to 560 dp on a wide screen.
- Screen readers hear Learn's sections as tabs and the study modes as radio buttons, each with its count.

### Motion and gestures

Code: `ui/OuiLearnNavHost.kt`, `ui/components/Gestures.kt`.

- Opening a screen slides it in from the right over the one before, on `screenSpring`. Back slides it away to the right.
- The manifest opts out of Android's predictive back (`android:enableOnBackInvokedCallback="false"`). On Android the screen leaves once the back gesture is finished, rather than following the finger.
- On Android every animation runs by `SteadyClock` (`SteadyClock.kt` in the app, tested in `SteadyClockTest`). Building a page takes a few late frames, just as it starts to slide in. By the real time the slide would leap over them, and most of it would never be seen. The clock stands still for late frames, for up to half a second, so the page is built before it comes in. After that it counts a late frame as one of a 60 Hz screen, and the slide goes on from where it was. After eight late frames in a row it follows the real time again, so a slow phone doesn't show slow motion. The clock also stands still while the page is reading what it shows, for up to 0.3 seconds, because that would stop the slide half-way: a page says so with `ComeInWith` (tested in `PagesReadingTest`). The word lists take longer to read, so they slide in first and show their words once they are in place.
- Tabs, setup steps, the change from setup to Today, tour pages, and Settings folders use `sideStep`, a short shared-axis slide towards the side the page sits on. It runs on the same `screenSpring`, with fades on Material's effects springs (`effectsSpring`), so a second swipe mid-way picks up from where the page is.
- `Modifier.sideSwipe` turns a sideways swipe into Next or Previous when the finger lifts. Anything inside that consumes the drag (a sideways list, a slider, text selection) keeps it, and a mostly vertical drag is left to scrolling. `accepts` lets an inner level, such as the Learn tabs or a question that has been answered, take a swipe and pass the rest to the level around it.
- Detail screens are wrapped in `SwipeBack`, which sends a swipe to the right through the back dispatcher, so it behaves exactly like back.

### Vibration and sounds

Code: `ui/components/Haptics.kt`, `ui/platform/Sounds.kt`, `sound/Sounds.kt` in the app.

- `Haptics` gives every screen the same confirm, reject, and tick effects. Where an Android version lacks one, it uses the nearest older effect. It applies the learner's Vibration setting in one place.
- `Sounds` plays three short CC0 sounds made by `tools/make_sounds.py`: a right answer, a finished lesson or round, and the daily goal. They play at the learner's volume and never on silent or vibrate. They load as soon as they are turned on, and a sound asked for before its file has loaded waits for it instead of being dropped.

### Wide screens

Code: `ui/components/WideLayout.kt`, `ui/Tabs.kt`.

`LocalWideLayout` is true from 600 dp wide (`WIDE_SCREEN_DP`), which takes in a phone turned on its side, while **Wide layout** is on (`Settings.wideLayout`, key `wide_layout`). The tabs then show in a `NavigationRail`, and tab screens are padded by its width.

- The tabs on a phone:
  - They float at the bottom in `TabPill` (`ui/TabPill.kt`): five icons with their names, and an indicator whose two edges follow on springs of different stiffness.
  - `pillSize` finds one size for the names, and keeps 8 dp free at each side of them inside the round highlight. The tabs are equally wide, up to 72 dp, while every name fits. Otherwise each is as wide as its own name needs, as in French on most phones. The names go while **Small tabs** is on (`Settings.smallTabs`, key `small_tabs`, off by default) and when they don't fit side by side at 11 sp. They are then tooltips, and the pill is 6 dp lower.
  - A tab's page isn't padded for the pill. `TabBox` consumes the navigation bar inset and provides `LocalTabBarClearance`, the pill's reach. The five pages add it inside what they scroll (`tabPageBottom`), to their scroll cue (`bottomInset`), and to their snackbar. Today's scroll cue passes `showArrow = false`. Its fade then ends above the pill instead of behind it.
  - `TabBarScroll`, a nested scroll connection on the tab's page, hides the pill after a scroll down. It brings it back on a scroll up, or as the end of the page comes into view. The pill slides away in the same way (`tabsAway`) as a page opens over its tab, and back up on the way back and after setup. It goes by the same clock as the page, so both start together.
  - The scroll cue box that scrolls the page and keeps the clearance at its end tells it how much is left (`reportTabScrollRoom`, `TabScrollRoom`). The pill goes only while at least 240 dp is left (`TABS_HIDE_ROOM`), so a page barely longer than the screen, such as Today, keeps it. It is back once no more than the clearance is left, while the page still moves.
  - What sits just above the pill goes down with it (`Modifier.followsTabs`, which reads `LocalTabBarDrop`): the scroll arrow and its fade, and the snackbars.
  - A long read's page controls in Reading follow the same rules.
  - Nothing hides while **Hide tabs while scrolling** is off (`Settings.hideTabsOnScroll`, key `hide_tabs_on_scroll`), TalkBack is on (`screenReaderOn`), or a keyboard is attached.
- The rail and the sidebar:
  - The rail goes on the left or the right, as the learner picks under **Side for the tabs** (`Settings.railSide`, key `rail_side`). The side is absolute (`AbsoluteAlignment`, `PaddingValues.Absolute`), so a right-to-left language doesn't swap it. The rail takes the system bar insets of its own side.
  - The whole tab and screen area is padded by the horizontal display cutout. So on a phone on its side, neither the rail nor the start of a line sits under the front camera.
  - Without the sidebar, the rail sits in an `AnimatedVisibility`. It slides out on the screen spring when a screen opens from a tab, and back in on return, keeping the tab it came from marked while it goes.
  - From 1200 dp (`SIDEBAR_SCREEN_DP`) the rail becomes a `Sidebar`. It has the tab names with their shortcuts, a button that opens the search with the cursor in its field, and today's progress and streak at the foot. Today has both in its study panel, so the foot is empty there.
  - On a screen that isn't one of the five tabs, once setup is done, the sidebar folds to its icons (80 dp, `SIDEBAR_FOLDED`) with a short slide. `screen<T>` pads the screen by that width through `LocalSidebarPadding`. Tab screens are always padded by the open width, so nothing shifts while it moves.
  - The tab a page was opened from goes back to that tab's own page. When that would drop a card with unsaved changes, the page asks first (`AskBeforeLeaving`). Another tab keeps the page for later.
- Page widths:
  - Every route goes through `screen<T>` (or `TabBox` for a tab), which wraps it in `PageColumn` (`ui/components/WideLayout.kt`). That gives the page at most 840 dp (`ReadableWidth`). A page of panels, tiles, or rows gets up to 1840 dp (`LargePageWidth`) instead, and lays them out in more columns: the five tabs, Common mistakes, a topic, **Pick easier words**, **Add a step**, and About. `pageMaxWidth` in `RouteScreen.kt` says which, for iOS too.
  - Every page uses `PageScaffold` in place of Material's Scaffold. The page takes the whole width. `PageScaffold` centres the top bar, the content, the bottom bar, and the snackbar at the width in `LocalPageColumn`, so the title starts where the content does. `PageColumn` takes a separate width for the top bar (`bar`), which `OverviewFrame` uses to keep a button in place while the column under it changes. `Readable` centres a part of a page.
  - The routes that ask one thing at a time take the whole width (`screen<T>(fullWidth = true)`) and centre a column of 640 dp (`FocusWidth`) themselves: study, the Le or la drill, Conjugation, the phrase trainers, Common mistakes drills, **What would you say?**, and sorting easier words. `pageMaxWidth` returns null for them, which the iOS pages follow.
  - Today skips that. `TodayLayout` picks one of four forms: a phone's, one for a phone on its side (two columns from 560 dp, in a window lower than 480 dp), one column of at most 688 dp, and from 840 dp two columns as wide as the page, unless the window is higher than it is wide. Then it stays one column. On the wide ones the tiles take the height the rest of the page leaves, within limits.
  - Browse shows the topics themselves as tiles from 1160 dp wide and 480 dp high, in place of the row that leads to them.
  - The search, the word list, Grammar, Situations, and Topics skip `PageColumn`. From 840 dp these five show the list at 400 dp and the page opened from it beside it (`ListBesidePage`). My notes does the same, and takes the whole window while there is no note yet (`empty`). Each page shown there gets its own `ViewModelStoreOwner`, cleared when the next one replaces it. Grammar, Situations, and Topics open on their first item. Look up does the same with its results. A point of grammar or a note there is at most 1280 dp wide (`BesideListWidth`).
  - `FlowColumns` (`ui/components/FlowColumns.kt`) sets parts of different heights in columns as a newspaper does, one column after the other, and ends them about level. A part that is `keptWithNext`, such as a heading, never ends a column.
  - `TrainerPage` gives the first page of a trainer one, two, or three columns (`TrainerLayout`). From 1400 dp, Conjugation shows all its tenses, the phrase trainers show eight phrases, and **Le or la?** has four columns of endings.
- The overview panel on the pages that are read:
  - These pages (`ReadingRoute`, `LessonRoute`, `SituationRoute`, `MistakeRoute`, and `EntryRoute`) take the whole width too (`screen<T>(fullWidth = true)`). `pageMaxWidth` returns null for them, which the iOS pages follow. They wrap themselves in `OverviewFrame` (`ui/components/Overview.kt`).
  - From 940 dp of page width (`OverviewPageWidth`) on a wide layout, `OverviewFrame` tells the page to leave out of its column what the overview shows. The page gives its text `Modifier.overviewRoom`, and puts it and an `Overview` panel (328 dp) in an `OverviewBox`.
  - `OverviewBox` is a traversal group of its own, so a screen reader orders the panel against the text and not against the top bar. The panel comes after the text in the code, so the page's own list stays the first node that scrolls.
  - A lesson and a situation (`paired = true`) get a wider column from 1040 dp of text room, with their phrases and expressions in pairs (`pairedColumns`). Paragraphs keep to a readable width.
  - The widths are for the usual text size. `readingScale` (the font scale, never under 1) widens the text's column with the text, and the panel takes up to the same share of what the window has left.
  - The panel goes on the rail's side. A screen reader meets it where a narrow page has its contents (`traversalIndex`): before the text on a text, a lesson, and a situation, and after it on a word's page and a common mistake (`readFirst = false`).
  - `OverviewButton` sets the panel aside through `LocalOverviewSwitch`. The button is in the top bar after Back or among the actions, whichever is over the panel. The switch is held with `rememberSaveable` for the visit and is not a setting. While the panel is aside, `overviewShown` is false and the page keeps what it has at its end on a phone.
  - A lesson's exercises leave this frame for the trainers' (see below). Its last page passes `overview = false` and keeps the usual width.
- The study screen's corner panel:
  - `StudyRoute` takes the whole width as well and wraps itself in `CentredOverviewFrame`. The card's column (`FocusWidth`) stays in the middle of the page under a top bar that runs the whole width.
  - The panel shows once the window leaves room for a 240 dp panel on each side of the column. It stands in the bottom corner at the end of the page (`OverviewSwitch.corner`) and takes the margin beside the column, up to 328 dp. The top bar has no `OverviewButton` for it.
  - The panel's arrow folds it down to the daily goal. The fold is a stored setting with no row in Settings (`Settings.studyOverviewFolded`, key `study_overview_folded`, off by default, kept in backups). Free practice doesn't count towards the goal, so its panel has no arrow.
  - While the panel is whole it holds the cards left and the session's switch, and the top bar names the page. Folded, the switch is back under the top bar and the bar counts the cards left. A narrow page has no switch: the three choices are at the top of the ⋮ menu, and the bar's title is the session's progress and the cards left (`SessionLine`).
  - `Overview(level = …)` raises a panel shorter than the room at the page's foot until its middle is level with the buttons under the card.
  - On a page wider than the column, the buttons stand on the page with `FOOT_MARGIN` above and below them instead of on the shaded bar. A phone and a 7-inch tablet held upright keep the bar. The hairline progress bar under the top bar is left out while the panel shows. Without the panel it runs across the whole page, under a top bar that does too. On a screen shorter than a tablet's with no room for the panel, such as a phone on its side, the margin is the bar's own 12 dp (`FOOT_MARGIN_SHORT`), so the card keeps its height.
- The trainers' corner panel:
  - `Centred` in `RouteScreen.kt` wraps the Le or la drill, Conjugation, the phrase trainers, Common mistakes drills, **What would you say?**, and sorting easier words in `CentredOverviewFrame`. `LessonScreen` does the same for a lesson's exercises.
  - `CentredColumn` puts the page's column in the middle (`Modifier.centredPage`, at the width in `LocalCentredColumn`) and an `Overview` in the corner. `RoundOverview` is the panel's content for a round: its place, a bar where the round has an end, a note, and an action such as **Change setup**.
  - `QuestionPage` lays out one question of a trainer, drill, or lesson, with `AnswerChoice` for a choice and `TypedAnswer` for a typed one. Once it is answered, `AnswerPanel` stands at the foot with the verdict, the answer, up to two links (more go in its menu), and Next. `RoundBar` has the round's place on a page without the panel. `EndPage` and `ReviewList` make the page a round, a lesson, or a study session ends on.
  - `cornerOverview()` is true while the frame has room for the panel. The top bar then has the page's name instead of the round's place, and the study screen leaves out its hairline progress bar.
  - Sorting easier words and **What would you say?** centre their column and show no panel.
- Scrolling beside a column (`ui/components/PageScroll.kt`):
  - On a wide layout, each `ScrollCueBox`, `LazyScrollCueBox`, and `LazyGridScrollCueBox` tells its page's `PageScaffold` where it is (`PageList`). The largest one in the column is the page's main list.
  - `PageSides` lays a `scrollable` for that list under the page at each side of the column, so a wheel or a drag there scrolls it. The sides carry no semantics.
  - With a mouse, the main list's `Scrollbar` is drawn at the page's far edge instead of at the list's own. That holds while the list ends near the column's end and no corner panel stands there (`HoldsPageCorner`).
  - A list in a dialog or a sheet has a layout root of its own and keeps its own scrollbar.
  - A page that centres its own column reports it through `centredPage`, so its sides scroll as well.
- Text size:
  - The rail and the sidebar are drawn inside `TabsTextSize` (`ui/theme/Theme.kt`). While **Resize the tabs with the text** is on (`Settings.tabsFollowTextSize`, key `tabs_follow_text_size`, on by default), they follow the App text size. The open sidebar is then as much wider as its font scale is over 1, up to 1.4 times (`tabsTextScale`), and the five pages are padded by that width.
  - With it off, `TabsTextSize` takes the App text size back out of the font scale (`LocalAppTextScale`), so the tabs stay the same while the pages' text changes.
  - On a tablet's touch screen (`tabletScreen`: shorter side from 600 dp, no mouse, no screen reader), `textSizePinch` (`ui/components/TextSizePopup.kt`) gives the frame around the pages a modifier that reads two fingers before the page does. That modifier is `Modifier.pinchTextSize` in `Gestures.kt`: one step for each tenth their distance changes by, never for less than twice the touch slop. It moves `Settings.uiTextScale` in the slider's steps (`steppedTextScale`).
  - The Android host and each iOS page use it. The desktop window does the same from Ctrl and scrolling, or on a Mac from ⌘ and scrolling and a pinch on the trackpad (`desktop/MacGestures.kt`, see docs/DESKTOP.md).
  - `TextSizePopup` shows the setting's name and value over the page for a moment after each such change, with − and + buttons that step it the same way (`rememberTextSizeStep`). It stays while the pointer is over it (`hoverable`) or the focus is in it, and goes 1.6 seconds after either leaves.

### Wide layouts

While `LocalWideLayout` is true, Lessons and Reading are grids of columns at least 300 dp wide. Phones keep the single column.

- From 840 dp, Settings shows its folders beside the open one. Back returns to the first folder, then leaves Settings.
- From 840 dp, Progress puts its sections in two columns. Both screens are up to 1200 dp wide.
- From 840 dp, a setup page has its title and explanation on the left and its choices on the right (`SetupColumns`).

### Keyboard

Code: `ui/components/Shortcuts.kt`.

- The root of `OuiLearnNavHost` holds the keyboard focus whenever nothing else does. It passes each key to the `KeyHandlers` that screens register with `KeyHandler`, newest first. A text field with the focus keeps the keys it types.
- Ctrl K or Ctrl F, Ctrl 1 to Ctrl 5, and Ctrl comma are caught at the root before any screen. On a Mac they use Cmd: `commandIsMeta` is true and `commandKey` labels them ⌘. On the desktop, Esc goes back through Compose's back handler. Alt Left (Cmd [ on a Mac) and a mouse's back button go back like Esc.
- Today registers Enter (start the cards). Study registers Space and Enter (show the answer), 1 to 4 (grade), and Ctrl Z (undo). The word list registers the up and down arrows beside a word, and also catches them while its search field has the focus.
- Page Up, Page Down, Home, and End (`ui/components/PageKeys.kt`) go to the root after the screens. Every `ScrollCueBox`, `LazyScrollCueBox`, and `LazyGridScrollCueBox` registers its list with `PageKeys`. The root moves one of them, as a browser does: the one the keyboard focus went into or the last click or tap landed in, whichever came later, else the largest in view, so a page with an overview panel scrolls its text until the panel is clicked. Lists inside each other go by the innermost. Lists in dialogs and sheets are left out. A list with the focus inside it would take Page Up and Page Down itself and jump a whole screen, so it hands them to the root first (`PageKeys.dispatch`), where Reading can still turn the page. A step is 87.5% of the list's height, so a few lines stay in view, and presses faster than the scroll add up instead of cutting each other short. In a long read, Reading's own handler takes Page Down and Page Up at the end or the top of a page and turns it, opening the page before at its end.
- `ShortcutHint` shows a key next to its button only while `hasHardwareKeyboard()` is true, which it always is on the desktop.
- Every shortcut is listed once in `AppShortcuts` (`ui/components/ShortcutTable.kt`). The root's keys, the desktop menu bar, and the shortcut list on Ctrl / or F1 (`ShortcutSheet.kt`) all read that table, so they can't disagree.
- The screens that ask a question with choices use `AnswerKeys` (`ui/components/AnswerKeys.kt`). While the question is open, 1 to 9 pick a choice. Once it is answered, Enter or Space call Next. `ChoiceKeyHint` and `NextKeyHint` draw the key on the button, only while `LocalShowShortcuts` is true.
- A screen with a typed answer clears the focus once the answer is checked, so the text field lets Enter through.
- Icon-only buttons sit in `Tip` (`ui/components/Tip.kt`), Material's plain tooltip on hover or a long press.

### Mouse

Code: `ui/components/PointerInput.kt`, with `android` and `jvm` versions.

`RightClickMenu`, `SelectableText`, and `Scrollbar` leave the content as it is on Android. On the desktop they use Compose's menus, selection, and scrollbars. `WordMenu` puts the same word menu on Browse, a topic's words, and Progress's hardest words: open the word, add it to your cards, mark it **I know it**, stop or start showing it, or copy the French.

## Settings and data

### Setup and tour

Code: `ui/onboarding`, `ui/tutorial`, `ui/today/MovedPage.kt`, `core/placement`.

- `OnboardingScreen` keeps the pages in an enum (`Page`). The choices stay in the screen until the first answer, **Skip**, or a restored backup, and `Settings.setUp` turns them into settings in one write. The pages after the first have a back arrow. In one column a page runs from the top down to its button, and `SetupColumn` shares what room is left evenly between its parts (`SetupGap`). When a page has to scroll, the note under its button scrolls with it (`scrollsAt`).
- `SetupViewModel` finds the first word in `FirstWords` (one ID a level), and saves its answer through the same path as a study session. The daily goal and the reminder on the last page are saved as they are changed.
- The check (`VocabularyCheck`) has three pages of six words from `vocabulary_check.json`: A1, then A2 and B1, then B2 and C1. The two words of `OPENERS` start it and don't count. A level is known with two thirds of its words. `VocabularyCheck.settled` ends the check at the first level that isn't, and someone who knows C1 is offered C2.
- The tour is a list of title and body string pairs, ordered like the tab bar, each tied to the tab it describes. It shows in a dialog over the tabs while `Settings.tutorialSeen` is false, which it is after setup, and opens once Today has taken the place of setup's last page. The card steps to its next page first and the tab follows a quarter of a second later (`TAB_AFTER`), since a tab takes a moment to build the first time. When a keyboard shortcut opens a tab, the tour turns to that tab's page. On iOS the app counts as set up from the first answer, so the tour also waits for setup's last page to close (`setupShows`). A restored backup and the page **A few things have moved** set it to true, and Settings sets it back to false to show the tour again.
- `tourText` sets the name before a colon at the start of a line in bold, so the rating words stand apart from their descriptions. Each tour page shows the icon of the tab it describes beside the tab's name (`tabIcon`).
- **A few things have moved** (`MovedRoute`) shows while `Settings.movedSeen` is false, which only settings saved before 2.0.0 give, also from a restored backup. The nav host opens it over Today when the learner gets there themselves: they opened the app from its icon, or came to Today from another page. A launch from the reminder or the widget sets `cameForToday`, and the page waits until they come back to Today. What was shared before setup opens first. The page marks itself as seen when it shows. The counts are `StatsRepository.wordsKnown` and `wordsStarted`.

### Settings

Code: `ui/settings`.

Rows are grouped into folders (`SettingsFolder`), each with a line that names what people look for in it. **Routine** stands among the folders, under **General**, and opens the routine page. A search field filters every row by title, summary, and folder name through `LocalSettingsFilter`. The search also finds **Paste a routine**, which has no row of its own in the list. Nothing is hidden behind an advanced mode. A row that only matters with another one on, such as the sound volume or the animation speed, appears when that one is on.

**Show explicit meanings** is in **Cards and lessons**. It applies to a word's page, study cards, the sheet a tap opens, the word list, the search, sorting easier words, and the Anki export. Lessons, exercises, trainers, notifications, the widget, and the picture of progress never show an explicit meaning.

### Backups

Code: `data/BackupManager.kt`, `core/backup`.

Settings, cards, reviews, the learner's own cards, notes, lesson scores, missed genders, and practice counts, as JSON. The file is gzipped unless **Compress backups** is off, or encrypted.

- `BackupFile` in core reads and writes the JSON and defines the encrypted layout. `BackupCodec` (one for the JVM, one for iOS) does the compression and the encryption. `data/BackupRecords.kt` converts between database rows and backup records.
- The format is in [DATA.md](DATA.md#the-backup-file), and `BackupFormatTest` reads a backup from every version that changed it.
- Restoring replaces progress after a confirmation. Notes stay, the backup's are added, and the message at the end says how many the backup didn't have (see [DATA.md](DATA.md#notes)).
- `BackupManager.readNotes` reads only the notes of a backup, for `Notes.take`.
- **Automatic backups** (`data/AutoBackup.kt`) are a daily WorkManager job. It writes an unencrypted backup into a folder picked with the system folder picker and keeps the newest seven. A file dated after tomorrow was made with the clock set ahead and counts as the oldest. An app with no progress yet writes none into a folder that already has backups (see [DATA.md](DATA.md#the-backup-file)).
- **Reset** (`BackupManager.reset`) erases progress, notes, own cards, and settings after a tick-box confirmation, then restarts setup. The screen puts the interface language and the English spelling back to following the device.

### Anki export

Code: `core/export/AnkiExporter.kt`.

A tab-separated file with Anki's header lines, one note per entry. Its tags are the type, the level, the region, the card's own tags, and its topics (`topic::health`). The details start with the register of a word that isn't neutral. A comment line after the headers names the sources and the licence. Anki skips it, so it adds no card and changes nothing when the same file is imported again.

### Feedback

Code: `ui/feedback/Feedback.kt`.

Builds pre-filled GitHub issue URLs. The app itself sends nothing.

- Issue titles stay in English whatever the interface language, so reports are easy to triage.
- `reportItem` files a content report for anything with an id, with the problems that fit it (`CardProblem.forCards`, `forGrammarWords`, `forTexts`, `forQuestions`, `forGenderQuestions`, `forTopics`). `ReportDialog` takes that list.
- `ReportButton` (in `ui/entry/ReportDialog.kt`) is the flag that opens it. It is on cards in review, a word's page, a grammar word, a lesson, a text, a situation and its practice, a common mistake and each of its questions, a topic's word list, and the current question in Le or la (word or ending rule) and Conjugation.
- Every flag hides while **Report buttons** is off (`Settings.reportButtons`, key `report_buttons`).

## Around the app

### Speech

Code: `ui/platform/Speaker.kt`, `speech/Speaker.kt` in the app.

The screens use the `Speaker` interface. The app's `AndroidSpeaker` is Android text-to-speech with a fr-FR or fr-CA voice, picked from the learner's region unless overridden.

- `speak` reads a word or a line, and the same one again stops it.
- `read` reads several paragraphs one after the other, as they are written, and says how that ended (`SpeechEnd`): finished, stopped, no French voice, or failed. It holds other apps' audio back for the whole of it. On Android and iOS a call or headphones pulled out ends it.

### Reminders

Code: `data/ReminderSchedule.kt`, `reminders/Reminders.kt` in the app.

One periodic WorkManager job for each reminder time, up to five.

- With a routine, a reminder lists what is left of the day's routine, and nothing once that is done. Without one, it notifies only while the daily goal is unmet and cards are waiting. It asks `RoutineTracker.now()`, which counts the day afresh, since the app may last have looked at it before a night asleep.
- Notifications can be turned off in the system's settings while the reminder stays on in OuiLearn. Settings and the routine page then say so under the reminder, with a way to those settings (`RemindersOff`).
- `ReminderSchedule` in `data` holds the same rules for iOS, which sets its reminders ahead of time ([IOS.md](IOS.md)).
- The app applies the setting on every start. It only schedules a job again when its time changed or it has drifted from it, after a change to or from summer time or of time zone. That way a reminder that Android runs a little late is not dropped.
- A daily job repeats 24 hours after its last run, so a change of the clocks, or a run Android held back, would move it until the app next started. So each reminder, once it has run, has the jobs checked against the clock a minute later (`RealignWorker`). A change of the time or the time zone does the same at once (`ClockChangeReceiver`).

### Ways in from outside the app

Code: `Launch.kt` in the app and in `ui`, `Shortcuts.kt` in the app.

- `OuiLearnActivity` accepts selected text (`ACTION_PROCESS_TEXT`, the "OuiLearn" entry in Android's text-selection menu) and shared text (`ACTION_SEND`).
- `Launch.from` turns the intent into a request. The selection is cut to its first line, stripped of quotes and punctuation, and kept under 80 characters. A shared link opens an empty search.
- A shared text of several lines, or of more than 80 characters, isn't looked up. `KeepTextDialog` offers to make a note of it (`Launch.Keep`), named with its first line if that is short. When it looks like a list of words (`WordList.isLikely`), it offers to make cards of it too. The address a browser puts under a shared text is left out. The question is asked again if Android closed the app before it was answered.
- A shared text file is read as if its text were shared (`sharedFile`, `Launch.fromFile`), up to a million bytes, in UTF-8, UTF-16, or Windows-1252.
- The nav host opens the request once setup is done. A text that comes during setup is kept in `WaitingTexts`, also when the app is closed before setup is over, and opens when the learner gets to Today. Several open one after the other, each time they come back to Today, and the tour waits for them. Setup's first page says that something is waiting (`setup_shared`). Other requests are dropped during setup. The reminder and the widget's own surface send `Launch.Today`, which opens Today. A look-up opens Browse on its own screen (`LookUpRoute`) with the search filled in. When nothing matches, it offers to make the text the learner's own card.
- A request is handled once: not again after rotation, nor when Android reopens the app from Recents with the same intent.
- The launcher opens the activity through one of three activity aliases, one per choice under **App icon** in Settings. `AndroidLauncherIcons` enables one and disables the others. The default keeps the activity's old name, `.MainActivity`, so existing home-screen icons still work.
- The launcher shortcuts (study, look up, and le or la) are dynamic shortcuts, published on every start so their labels follow the interface language and the icon in use.

### Widget

Code: `widget/TodayWidget.kt` in the app.

A plain `RemoteViews` widget, so no extra library.

- It shows the cards left today (due plus new, or after a break as many as the daily goal), progress to the daily goal, and a Study button. The tall layout also shows the streak.
- It is refreshed when the learner leaves the app (`OuiLearnActivity.onStop`) and when the reminder worker runs. It also has an alarm of its own (`TodayWidget.scheduleNext`, set at each refresh), half an hour later or as the next study day starts, whichever is sooner.
- The alarm doesn't wake the phone. It is delivered when the phone is next awake, so the count is brought up to date soon after the screen comes on. Android keeps an app with a widget on the home screen in its active standby bucket, so the alarm isn't held back further when the app itself is seldom opened.
- `updatePeriodMillis` is 0, since the system's timer woke a sleeping phone every half hour. Android still sends an update when a widget is added, after a restart, and after an app update, which sets the alarm again.
- It has five layouts, each drawn for its size rather than one layout with parts hidden (`TodayWidget.Fit`):
  - `widget_today_tiny`: the count alone, or a check mark, with the label read out by screen readers
  - `widget_today_small`: one row, short label
  - `widget_today_square`: narrow, short label, no button
  - `widget_today`: the usual three by two, with Study beside the goal
  - `widget_today_tall`: the streak at the top, with reviews and new cards counted apart
- Each layout has a smallest width and height, both raised with the system font size. Android 12 and newer get all five as a size map and switch as the widget is resized. Older versions get the one matching the portrait size reported in `onAppWidgetOptionsChanged`.
- `TodayWidgetLayoutTest` draws every layout at its smallest size in English and French, at the default and a large font. It fails if anything is cut off, a word is split across lines, or a label ends in "…". It reports the narrowest width each layout really needs, and saves the pictures with the layout check's.
