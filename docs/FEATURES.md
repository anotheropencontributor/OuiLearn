# How each part works

What each screen and feature does in the code. [ARCHITECTURE.md](ARCHITECTURE.md) maps the modules and says where each part lives, [STUDYING.md](STUDYING.md) covers study sessions, and [DESIGN.md](DESIGN.md) gives the reasons for how things are.

- [Today](#today)
- [Practice](#practice): the trainers, Common mistakes
- [Learn and topics](#learn-and-topics): lessons, grammar points, reading, words, cards, notes, links
- [Browse, routine, and progress](#browse-routine-and-progress): search, history, the streak, sharing
- [Languages and text](#languages-and-text): interface language, English spelling, punctuation
- [Look, layout, and input](#look-layout-and-input): colours, motion, wide screens, keyboard, mouse
- [Settings and data](#settings-and-data): setup, backups, Anki, reports
- [Around the app](#around-the-app): speech, reminders, launch intents, the widget

## Today

Code: `ui/today`, `core/today/TodayTiles.kt`, `core/lessons/NextStep.kt`, `data/CardPace.kt`.

### The study panel

`studyState` picks what the panel says (`StudyState`): the first words, cards ready, goal reached, back from a break ([STUDYING.md](STUDYING.md#after-a-break)), the day's share of reviews spread after one, new cards paused, daily maximum reached, cards still in their steps, nothing left to start, or done. While there are cards to study, Enter starts them.

A pale button beside **Study** starts today's new cards alone (`StudyMode.NewOnly`), those that wait included (`TodayProgress.newAlone`). Once they are done it has up to five more (`newMore`). It isn't there on the first day, or when there are no reviews and **Study** has the same cards.

`CardPace` gives the time for the day's cards. It is the median time a card took in a day over the last weeks, for new cards and reviews apart. The answers of fewer than three days give no time, and ten minutes or more is rounded to five.

### Next for you

`todaySteps` takes the first of these that applies:

1. After a break, the question whether to spread the reviews over several days, then whether new words should wait, or two weeks later whether they should come back ([STUDYING.md](STUDYING.md#after-a-break))
2. The cards that an update paused, or else an offer to move up a level
3. What the learner was writing when the app closed ([Drafts](#drafts))
4. What the learner picked that day under **Something else**, until it is done
5. A lesson or text left unfinished
6. The first step left of today's routine, apart from flashcards and new words (`DayPlan`)
7. On the first day back from a break, an unread text of two minutes or less at the learner's level
8. A lesson or text that fits. A text comes one day in three, and two days in three from B2 (`NextStep.textDay`), but not before three lessons or texts are done at A1 (`NextStep.beginning`). At A1 and A2 the text is the one the learner knows most words of ([The library](#the-library)), and the panel says how many

A step of the routine for any lesson or text is for the one that fits, or the one left unfinished, and its row in the routine's card beside it opens the same one (`TodaySteps.fitting`). The menu under **Something else** then has the routine's step as well, once something else was picked. After the routine's lesson of the day, the lesson that fits is no longer suggested, and after its text no other text is. **Something else** still has them. A trainer that the routine had that day isn't suggested again either while another one is left. Once all of them are done, another text or lesson comes round, so the panel is never empty. On a phone and in a narrow window the routine's steps stand in the place of **Next for you**.

On a wide window a draft, or else an unfinished lesson or text, stands under **Continue** instead. Nothing is named twice, and nothing already done counts as unfinished. A text that the routine has waiting for a later day isn't suggested before it.

An unfinished lesson is the one opened last (`LastActivityStore`), for two weeks, as with texts (`ReadingPositions`). When there is one of each, the one left on the later day comes first. A lesson opened through a link, to read its rule again, doesn't count (`LessonRoute.lookedAt`) until its questions start. Once every short text is read they come round again, apart from those finished that day. A wide window and an upright tablet show a text's first lines, or those from the paragraph where the learner stopped, as many as fit.

The paused cards (`PausedCards` in `data`) are words the learner had started when an update before 2.1.0 gave them to the region they don't study. **Show the cards** lists them, and **Keep them** brings them back into the reviews with their progress. Each card is asked about once. A learner who paused it themselves, by turning the other region off or with **Exclude it again**, isn't asked. [DATA.md](DATA.md#idsjson) says where the list of these words is.

Two questions come over the page instead, each once: the one about [the plan for the first two weeks](#the-first-two-weeks), and whether to learn [fewer new words a day](STUDYING.md#fewer-new-words) when more reviews are due than the daily maximum. One visit to Today asks one thing at most, and an offer under **Next for you** comes first. On a visit with nothing to ask, a copy that no store updates can show [the reminder to look for an update](#the-reminder-to-look-for-an-update).

**Something else** offers a lesson, a text, and a drill, with what is unfinished first. The pick is kept in `LastActivityStore` with its study day, on the device only.

### A finished level

Code: `data/FinishedLevels.kt`, `ui/today/LevelFinishedPage.kt`, `ui/today/LevelStairs.kt`.

Once the learner knows nearly all the words of a level, `LevelFinishedRoute` opens over Today and says so. Today looks for one each time it comes to the front, so the page comes after a session or a visit to Browse and never over a card. Undo still works after the last card, since nothing is noted before Today shows. The page comes before the other questions over Today.

- When the level is the learner's own, it offers the next one (`StudyRepository.levelAfter`). **Move up** changes the level as the offer under **Next for you** does. **Stay** answers that offer too, so Today doesn't ask the same again. Going back leaves it open.
- For a learner who has moved up already, and after C2, it has only **Continue**.
- Several levels finished since the last visit share one page.
- The stairs show how much of each level is known. The finished step fills, and on **Move up** the ball hops to the next one. With animations off, nothing moves. A window lower than 480 dp has no stairs, and the text has the page to itself.
- The arrow keys choose, and Enter presses what they chose. Enter alone answers nothing, since it is the key that led here from the end of a session.

[STUDYING.md](STUDYING.md#finished-levels) says what counts as finished and who is told.

### The tiles

- The tiles are in `Settings.todayTiles` (key `today_tiles`), as names of `TodayTile` in order. While that is empty, `TodayTiles.forLevel` picks them: four on a phone, with My notes as the fourth, and eight on a wide window. It never picks `ShortText`, `Listening`, `SituationDrill`, `Culture`, `SmallWords`, or `WhichTense`, which the learner can add. A name that this version doesn't know isn't shown, and is kept for a version that does.
- `TileBoard` moves the tiles, and saves the order when one is dropped. A screen reader's actions, and a menu for the keyboard and the right mouse button, move a tile one place or take it off. Back, or a tap beside the tiles, ends it. A swipe doesn't change tabs meanwhile.
- On a wide window and a tablet the tiles take the height the other panels leave (`GrowingColumn`, `growsTo`), up to 320 dp a row. In two columns on a computer, a row takes at most a quarter of the window's height, and never over 220 dp. After the first days, a computer's window that has room for two rows or more under tiles of 98 dp lists expressions there (`TodayViewModel.expressions`), up to twelve, and the tiles take only what that leaves. An upright tablet has two columns of tiles instead of four when only a lesson or a question stands above them and nothing below.
- A phone with room left under its tiles has one more row there (`StepRow`). `TodaySteps.toFill` picks what it opens: something unfinished, the lesson that fits, a text, then practice, and never a kind that **Next for you**, the routine's steps for the day, or a tile has already. `GrowingColumn` shows the row (`LastPart`) if the page holds it with its usual gaps. This is decided again on each visit, and when the tiles, the window, or the text size change. In between the row can only leave, when the page would scroll with it.
- When a tile's name would need a second line, at a large text size, the tiles become rows.
- Once Today has been left alone for a moment, `TodayViewModel.prepare` works out the lists that the pages behind its tiles start from, such as every phrase of a trainer or the word finder. They are kept (`KeptLists`), so those pages open with them.

### The first days

The page for the first days shows while `Settings.firstDays` is on (key `first_days`), for the first six study days or until ten lessons, texts, and rounds of practice are done. Setup turns it on, so a learner who updates never sees it. Its tiles are `TodayTiles.forFirstDays` until the learner changes them.

On a wide window it also has the words learned last (`StatsRepository.learned`), up to twelve as the height allows. On the very first day there are none. A window with room for at least three rows under the whole short text then has expressions at the learner's level (`TrainerWords.expressionsToRead`), each a way to its card.

## Practice

### What the trainers share

Code: `ui/components`, `core/practice`, `TrainerResults` and the setup classes in `data`.

- `TrainerPage` lays out a trainer's first page: the card (`TrainerCard`), the single choices (`ExampleTileGrid` for tenses, `TrainerChoices` for the others), and the French worth keeping, on a `NotePanel`. From 840 dp of a wide layout (`TrainerColumnsWidth`) the choices stand beside the other two, or with `across` under them at the whole width. A trainer with `few` choices has them under its card, and the French worth keeping beside both. `SetupPage` holds every option, behind **Change**.
- What a page shows for the day (`VerbOfTheDay`, `GenderTrainer.endingOfTheDay`, `phrasesOfTheDay`) is picked from the study day, so it stays the same until the next one.
- `Round` keeps the order of a round, the misses, and which of them were put right when they came back (`putRight`). A missed question comes back once at the end (three questions later in Conjugation), and only first tries count. A round never becomes part of the learner's progress, so there is no second queue.
- **Practise what you missed** at the end of a round asks only the questions got wrong the first time, as a round of their own, and can be pressed again after that one. It leaves the kept result and a lesson's score as they were, and doesn't count as another lesson or set of drills practised. `Rounds` (`rememberRounds`) holds which round is on, and what it asks, for the pages that keep their round themselves. `EndChoices` draws the buttons, with what was missed first and another round after it.
- Android can close the app in the middle of a round. One held on the page is saved by `rememberRound`, and one held in a view model by `KeepRound`, which writes it as text (`saved` and `restore`). It is built again from its seed and checked against what was saved.
- `RoundBar` is the top bar of a round and of its end. `Ask` draws the question, `TypedAnswer` takes a typed answer or gives it up with **Show answer**, and `EndPage` with `MissedSentences` or `ReviewList` makes the end. `ReviewList` shows as many of the missed words as the page has room for, and at least three.
- Lists that fold use `shownAtFirst` (`ui/components/Few.kt`), so a button for the rest never hides only one or two rows.
- `AppServices.keepResult` stores the last round of each trainer (`Trainer`) in `Settings.trainerResults` (key `trainer_results`). Only a round the card started is stored. A single tense, a single kind of question, one verb from the search, a link from a lesson, and one mistake's own drills leave both the result and the choice alone.

#### Easier and harder questions

At B1 and B2 the trainers ask a question from the level below or above now and then (`LevelMix`), unless `Settings.mixLevels` (key `mix_levels`) is off. `Settings.mixesAt` gives the level, or null when nothing is mixed in.

- One question in ten is from beside the learner's level, and three in ten once their level is done, two of those three harder. The first and the last question of a round never are, nor two in a row (`LevelMix.places`). The others are all of the learner's own level. Where it has too few, the levels beside it fill the round.
- `Round.next` keeps a harder question from coming right after a miss: another one takes its place, and it comes later, away from other harder ones. In Conjugation, which has its own rounds, it waits for a later place in the same way.
- A level is done once it is in `Settings.finishedLevels`. It also is for a phrase trainer when 98% of its phrases at that level have a card the learner has started, and for Small words, Which tense?, and the mix of common mistakes when all their questions at that level have been asked (`AskedQuestions`, `asked_questions.xml`). One question about a country is enough.
- Each question carries its mark (`Mixed`, `Aside`) through a round, a round of what was missed, and a page Android closed (`Mixed.write`). A trainer puts it in `LocalAside`. `Ask` draws it over the question (`AsideTag`), and `AnswerPanel` names the level when a harder one is missed.
- A harder question is chosen and not typed, unless the learner picked typing under **Change** or on the question. In Conjugation it is for as long as the tense is new to them.
- What the learner picked is asked as it is: ticked levels or tenses, a single group, a family, a lesson's practice, a routine's step for one group, and one mistake's own drills.

| Trainer | What goes by the level |
| --- | --- |
| Le or la | the noun's card. A noun missed before comes back whatever its level. One from above the learner's level takes the place of a harder question, so many of them don't fill a round. **Endings only** has no levels. Nothing comes from a level unticked in Settings, and nothing is mixed in when the learner's own is |
| Small words | the sentence or the country, in the ticked groups |
| Which tense? | the story, in the ticked groups |
| Conjugation | the tense (`TensesBeside`): at B1 présent, futur proche, passé récent, and impératif are easier, and futur antérieur, conditionnel passé, and subjonctif passé are harder. At B2 passé composé, imparfait, and futur simple are easier, and passé simple is harder |
| Phrase trainers | the phrase's card |
| Common mistakes, the mix | the mistake. A missed one from the level above brings no sentence cards |

**What would you say?** has none, since its situations have no level.

### Le or la

Code: `ui/gender`, `core/gender`.

The endings, and practice of the nouns or of the endings themselves: until the learner stops, a round of 20, or endings only. The choice is kept in `GenderSetup` (`gender_practice.xml`). A new learner starts with a round of 20, and someone who practised before 2.0.0 goes on without an end (`GenderPractice.default`).

- The ending on the first page (`GenderTrainer.endingOfTheDay`) is one that at least 50 of the nouns have (`COMMON_ENDINGS`, which `GenderTrainerTest` checks against the decks), with an exception at the learner's level or the one below (`Level.near`), or two from B1. The levels are those of the exceptions' cards (`TrainerWords.nounLevels`). It shows up to six of those exceptions, and others the next time the ending comes round. Where fewer than seven endings are left, easier exceptions count too. Up to A2 the three examples are those in `gender.json`. From B1 they are three of the twelve most frequent nouns near the level that follow the ending, others each time, without the ones in `POOR_EXAMPLES`. Its pin keeps the ending in My notes (`NoteLinkKind.Ending`). Under it are the endings, the exceptions, and the words that change meaning, from `gender.json`.
- Exceptions at C1 and C2 carry a `level` in `gender.json`. They stay out of the lesson, the rounds, and an ending's sheet (`GenderFile.withExceptions`) unless `Settings.genderAdvancedExceptions` (key `gender_advanced_exceptions`) is on. The key is stored only once the learner sets it. Until then, `genderAdvancedExceptionsOn` follows the level and is on from C1.
- `GenderTrainer.round` puts missed words, exceptions, and words that change meaning first. Half of what is left comes from every noun up to one level above the learner's, and the rest from the most frequent nouns. From B1 it is three in four, from the level below the learner's to the one above, and all but one of the exceptions that weren't missed before are from there too. At B1 and B2 it is `GenderTrainer.mixed` while [easier and harder questions](#easier-and-harder-questions) are on.
- **Endings only** asks every ending (`GenderTrainer.inOrder`): first those many nouns have, or from B1 those that mislead at the learner's level, and last those without exceptions.
- After each answer the trainer explains the ending rule, with the ending's `note` where it has one (-eur, where meaning splits the words better than counting does). For a word that changes meaning with its gender, the meaning asked about stands out, and the sentence for the right gender is in bold (`boldPart`). Where l' hides the gender, it shows the word with un or une.
- **Add this ending to my cards** saves the rule as one of the learner's own cards, with a fixed ID for each ending (`DeckRepository.endingRuleId`), so adding it twice keeps one card. Those cards start with a hyphen (*-ence*). Browse leaves them out unless the **My own cards** filter is on, and word taps never match them.
- Missed words are kept in `GenderHistory`: the `gender_missed` table, newest last, 200 at most. They go into backups and Android's own backup, and Reset clears them.

### Small words

Code: `ui/smallwords`, `core/smallwords`, `core/places`, `data/SmallWordsSetup.kt`.

Practice of the small words of French, in groups (`WordGroup`) under five headings (`WordKind`). A group has a stored `id`, which is also in shared routines, and the level a learner meets it at.

| Level | Groups |
| --- | --- |
| A1 | en or au with countries, from a country, du or de, me te se, ce cet cette, quel |
| A2 | le or lui, y or en, à or de, qui or que, the order of pronouns, bon or bien, tout, dans or en |
| B1 | lequel, ce qui or ce que |

- The questions come from `small_words.json`, 100 or so in each group from the group's level to C1. Those on countries are made from `places.json` (`PlaceTrainer`).
- Until the learner ticks groups by hand, four that matter at their level are ticked (`WordGroup.startingAt`), and the choice moves with the level. **Change** has the groups, how to answer, and the length: a round of 10, or no end. `SmallWordsSetup` keeps it (`small_words_practice.xml`).
- A learner picks the word from a list up to A2 and types it from B1 (`SmallWordsPractice.typesFor`), until they choose. À or de is always picked, since no word at all can be right there. The order of pronouns is a sentence to put together from tiles, as in a lesson (`ExerciseCard`). With a keyboard the first nine tiles have a number, Backspace takes the last word back, and Enter checks.
- `WordOrder` has the tiles, for lessons, grammar points, and Small words alike. A drag changes the sentence once the tile is let go (`WordDrag`), and one the system breaks off changes nothing. `placeFor` picks the place from where the tile is held and not from the order just now, so a finger at rest never swaps two words again and again. The full stop stays at the end.
- The reason comes after every answer. After a wrong word, `SmallWords.aboutPicked` adds why that word doesn't fit, and `SmallWords.aboutExtra` does it for a wrong tile in the order of pronouns. Both show the most exact note there is, from one for the sentence to one for any question. Each missed sentence stands on a yellow panel at the end with its pin, which keeps it in My notes from the lesson or common mistake that practises it, or else from a lesson on its grammar point (`SentencePages`).
- On a wide layout the first page has every group in one grid (`TrainerPage` with `across`), and a button on each tile (`TileAbout`) opens its rule in a sheet, which is a window on a computer and a tablet. A rule is a string with a line for each use, and a bar between what the line says and its example. The sentences for the day (`SmallWords.ofTheDay`) are two there, near the level, from one group, and with a different word each.
- A typed word that isn't among the choices is wrong when there is a note on it (`SmallWords.aboutTyped`), which the answer then shows. It isn't counted when it could be right in the sentence (`open` in `small_words.json`), or when there is no note. A reply under the field then says so, with the note if there is one and the choices, and the learner tries again (`SmallWords.check`).
- `SmallWords.round` spreads a round evenly over the groups, and in each group over its answers, so that « du » doesn't crowd out « de l' ». The first question of each group is of the learner's level, or of the hardest there is below it, so a round of several groups is mostly of that level. Questions asked in the rounds before wait until a group has no others (`asked`), or come sooner where one answer would fill more than half of its questions. A question missed comes back three questions later (`Round`).
- Each question has its reason, with the noun or verb of the sentence in it. After a miss, and beside each missed sentence at the end, **See the rule** opens the group's rule over the round (`RuleSheet`), with links to the grammar point of the question and to the lessons and mistakes on the group.
- A lesson, a grammar point, a common mistake, a small word, a country's card, the topic of the countries, or a routine step opens the trainer on a selection (`WordChoice`): a whole group, or the part of it that the lesson teaches, such as `qui-que/qui/que/où` or `order/command`. That round leaves the learner's own ticks and last result as they were. Where a part has too few questions up to the learner's level, the round goes on to the levels above.
- A right answer on the first try goes to `ActivityProgress.recordSmallWordsRight`, for the points, the stars, and the routine step.

### Which tense?

Code: `ui/whichtense`, `core/whichtense`, `data/WhichTenseSetup.kt`.

Practice of choosing a tense, in short stories with their verbs left out. The questions are in groups (`TenseGroup`) under four headings (`TenseKind`). A group has a stored `id`, which is also in shared routines, and the level a learner meets it at.

| Level | Groups |
| --- | --- |
| A1 | passé récent, présent, or futur proche |
| A2 | imparfait or passé composé, depuis, être or avoir, futur proche or futur simple |
| B1 | plus-que-parfait, quand and the future, futur or conditionnel, sentences with si, subjonctif or indicatif, subjonctif or infinitif |
| B2 | passé simple, futur antérieur, conditionnel passé, two moods with two meanings, subjonctif passé |

- The stories come from `which_tense.json`, with 1,400+ questions: about 100 at A1, 200 at A2, 370 at B1, 450 at B2, 200 at C1, and 100 at C2.
- Until the learner ticks groups by hand, those that matter at their level are ticked (`TenseGroup.startingAt`), and the choice moves with the level. Conditionnel passé and subjonctif passé never are. **Change** has the groups, how to answer, and the length: about 10 questions, or no end. `WhichTenseSetup` keeps it (`which_tense_practice.xml`).
- `TenseAnswering` has three ways to answer. Up to A2 the learner chooses from the forms. At B1 and B2 they choose at first, and type once 10 of their last 20 answers in the group were right. From C1 they type. Until they pick a way themselves, subjonctif or infinitif is always a choice. A button under the question changes over for the rest of the round.
- The verb asked about has a coloured ground in the story, and those that follow stand in brackets. Each gap that is done keeps its usual form. The choices always come in the order of the tenses. Up to A2, each tense has its English hint. From 840 dp of a wide layout the story stands on the left, with the answers and the feedback on the right (`QuestionPage` with `apart`).
- A form can be right beside the usual one (`TenseChoice.also`). It counts, and the answer says what it means there and which one is usual. After any answer, the page lists what else is right.
- `WhichOne` is a question without a gap: two or three sentences that are all good French, and one meaning to find.
- `InStory.check` reads a typed form with or without its subject, in the spelling of 1990 or before it, and with the agreement of a man, a woman, or several people where the story leaves that open. A right tense with a wrong form is called that, with **Practise the forms** to Conjugation. A tense that isn't among the choices may be good French, so it isn't counted: a line says which tenses the question is about, and the learner tries again.
- After the answer, the page says why the tense fits, and what a hint word such as « depuis » usually goes with. The word is underlined in the story, and never before the answer. After a miss it also says what the tense chosen would mean. The English of the story comes after its last gap.
- `WhichTense.round` takes whole stories, so a round has 9 to 12 questions. Each story is from another group while they last, at the learner's level first. A group missed in the last 10 answers comes up to four times as often. Stories from the rounds before wait until there are no others. A question missed doesn't come back in the round, since a story is told in its own order. **Practise what you missed** asks it again, with the other verbs of the story filled in.
- At the end each missed sentence stands on a yellow panel with its pin, which keeps it in My notes under its group (`NoteLinkKind.Tense`).
- **How to choose**, at the end of the first page, has each group's reasons with an example each, its grammar points, lessons, and common mistakes, and the learner's notes on it. On a wide layout, a button on each tile opens the same in a window.
- A right answer on the first try goes to `ActivityProgress.recordWhichTenseRight` with its group, for the points, the stars, and the routine step.

#### Compare the tenses

`CompareTensesScreen` opens from **Browse** → **Grammar**, from the groups of Which tense?, from the search, and on a wide page from Practice. It has one story with a verb in each tense, the timeline it follows, and then the tenses after si and the moods.

- On a wide page the timeline goes across beside the story (`TimeAcross`), with a tile for each tense under it. What happens once is a point with its name over the line, and what lasts is a bar under it. An arrow with **first** and **then** goes from the futur antérieur to the futur simple. On a phone the line goes down (`TimeDown`), each tense is a row, and a bar runs beside everything that happened meanwhile.
- A tense opens a sheet with what it says, the words it often goes with, its forms (**Practise the forms**), its groups in Which tense?, and the learner's notes on it. Those are the notes that the tense has in Conjugation too. The page has notes of its own (`COMPARE_NOTES`).

### Conjugation

Code: `ui/conjugation`, `core/conjugation`.

Practice of verb forms, in rounds or without an end, opened from **Practice** in Learn, from a tile on Today, and from the search.

`TrainerWords.conjugationVerbs` lists the listed, non-slang verbs at the learner's levels, most frequent first. `ConjugationDrill` asks about a verb, a tense the learner picked, and a person, with `FrenchConjugator` for the French and `EnglishVerbGloss` for the English. It favours common verbs by taking the lower of two random positions. **More of the common verbs** (`ConjugationChoices.commonVerbs`) is on by default while the learner's level is B1 or below. One question in five then uses one of the 50 most frequent verbs at any level, and the others come from verbs up to one level above the learner's, and no higher than B1 (`ConjugationDrill.commonUpTo`), whatever levels they study.

Until the learner ticks or unticks a tense, the tenses follow their level (`ConjugationDrill.defaultTenses`, through `ConjugationChoices.tensesFor`), and the card is named after it:

| Level | Tenses |
| --- | --- |
| A1 | présent, futur proche, passé récent. The present alone until its lesson is done or 30 answers were right (`ConjugationChoices.beginsVerbs`) |
| A2 | those of A1, with passé composé, imparfait, futur simple, impératif |
| B1 | passé composé, imparfait, futur simple, plus-que-parfait, conditionnel, subjonctif |
| B2 | plus-que-parfait, futur antérieur, conditionnel, conditionnel passé, subjonctif, subjonctif passé |
| C1, C2 | those of B2, with passé simple |

No level ticks the passé antérieur, the imparfait du subjonctif, or the plus-que-parfait du subjonctif, which are there for whoever wants them.

#### Choosing or typing

Up to A2, a new learner first chooses each French form from three (`ConjugationOptions`), and types it once they know the tense:

| Right answers in the tense | What is chosen |
| --- | --- |
| Fewer than 10 | every form |
| 10 to 19 | the forms of verbs with no card started yet |
| 20 and more | none |

- The two wrong forms are real ones of the same verb. One is the same tense for someone else, from the three that look most like the right one. The other is the same person in a tense that is easily mixed up with it, one the learner practises if there is one. While only the present is practised, both are in the present. A form that would count as right is never among them. The forms have no subject.
- Answers in English are always typed. So are the forms of the few verbs that don't have two wrong ones to offer.
- **Type the answers instead** goes over to typing for the rest of the round. For good, it is **How to answer** under **Change**: **Choose, then type**, **Type the answer**, or **Flip cards** (`ConjugationChoices.choosing`). A first round saves `Beginner` for a new learner, which is choosing up to A2 and typing from B1, and `Off` for someone who practised before.
- The right answers in each tense are counted in `ConjugationSetup.rightIn`, up to 20. Those in English don't count.

#### Checking an answer

- The drill checks French answers itself rather than with `AnswerChecker`, because a one-letter slip in an ending is the mistake being trained. It accepts the answer with or without its subject, and elle, on, or iel for il (elles or iels for ils). It also accepts the participles that être allows for that subject, and the other correct forms that `FrenchConjugator.alternatives` lists: *je paye* for *je paie*, *j'assois* for *j'assieds*, *je puis*, *il cherra* for *il choira*, and *il a dissout*. A verb that dictionaries give with both auxiliaries (*disparaître*, *demeurer*, *déchoir*) takes either.
- English answers take any subject and choice the translation lists, contractions, and the other ways to say a tense (`EnglishVerbGloss.alsoAccepted`). So *I am eating* is right for the present, and *I was eating* and *I ate* for the imparfait. The feedback then says **Also right** above the form it shows (`ConjugationDrill.isOtherForm`).
- For a wrong French answer, `ConjugationDrill.diagnose` says what it can tell: the other auxiliary, a form that goes with other subjects, or the right person of another tense. For *monter* and the other verbs of movement, it adds that avoir is right with a direct object, and for *repasser*, asked as "to iron", that être is right for movement (`FrenchConjugator.otherAuxiliary`).

#### Verbs with missing forms

Verbs only used in the third person (*advenir*, *résulter*, *incomber*, *urger*, *boumer*, *échoir*, *éclore*, *seoir*), and *importer* as "to matter", are asked for il and ils alone, and never in the imperative. *S'ensuivre*, which is hardly used but in *il s'ensuit que*, isn't asked. *Renaître* isn't asked in the compound tenses (`FrenchConjugator.compoundTensesUnused`). A verb that lacks some forms (*faillir*, *frire*, *clore*, *choir*, *paître*, *forfaire*) is asked only what it has, since `conjugate` leaves out a tense French doesn't use and blanks a person it doesn't use.

#### Rounds

- `ConjugationSession` brings a missed question back three questions later, once. A round of 10 or 20 (`ConjugationChoices.length`) counts new questions, asks each one once while there are others to ask, and brings up whatever still waits before it ends. **Practise what you missed** gives it the missed questions as `given`. A round on one verb has no more questions than the verb has forms in the tenses asked (`ConjugationDrill.forms`).
- `ConjugationChoices.lengthFor` gives a new learner 10 questions. Someone who practised before rounds had a length goes on without an end until they choose.
- Right answers on the first try count in `ActivityProgress` for the points and stars. **Add to my cards** adds the verb to new cards with a priority, and **Make a card** adds the exact form as one of the learner's own cards.
- The verb on the first page comes from `VerbOfTheDay.choose` and has all six persons. Up to A2 it is one the learner has started, and otherwise one of the 60 most common at their levels. From B1 it is an irregular verb (`FrenchConjugator.isIrregular`) of their level, and from B2 also of the one below, that doesn't follow another verb of its own level or an easier one, as *remettre* follows *mettre* (`FrenchConjugator.modelOf`), and only from their own cards once they have started seven of those. The heading says which (`VerbSource`). **Look one up** opens any verb the trainer knows.
- The screen's choices are kept in `ConjugationSetup` (`conjugation_practice.xml`).

#### A verb's page

The conjugations (`ConjugationSection`) are a folded panel above the synonyms. It shows every tense of `FrenchConjugator.conjugate`, then the forms that take no subject under **Other forms** (`VerbConjugation.otherForms`), with their English from `EnglishVerbGloss.otherForm`. A verb whose card only teaches it with *se* has that in its title (*se réfugier*) and is conjugated with it. So is one whose title stands without it because of another form, such as *gorger*, which also teaches *gorgé de* (`VerbSenses.conjugated`). A blanked person has no row, and a verb with no past participle in use (*seoir*, *paître*) says it has no compound tenses. A line above the tenses says when the verb takes the other auxiliary. The participle doesn't agree where *se* is an indirect object (*elle s'est coltiné la vaisselle*, `INVARIABLE_REFLEXIVE`). When the verb's adjective or noun is spelled unlike its present participle (*fatigant*, *fatiguant*; *président*, *présidant*), a row names it and opens its card, and that card links back. The pairs are a hand-checked list in `ParticipleWords`.

Tense names stay in French in every interface language. An English interface adds a short hint (`tenseHint`) under the tense chips on a word's page and on the question's tag. Parts of speech work the same way: `PosTag` shows *nom · noun* in English, from the names listed in `PartOfSpeech`. `BundledDeckTest` fails on a part of speech the list lacks.

A card's tags come from `CardTags`, which keeps one order wherever they are shown: new, level, region, register, gender, and part of speech. Registers and parts of speech keep their French name, with a short English one beside it in an English interface.

### Phrase trainers

Code: `ui/phrases`, `core/phrases`.

**Expressions and idioms**, **Constructions**, and **Linking words**, opened from **Practice** in Learn and from their tiles on Today.

#### Where the questions come from

- `TrainerWords.phraseItems` reads the hand-written cards of the trainer's types (`PhraseKind`). For Linking words it also reads the linking adverbs of the frequency deck (`LinkingWords.words`) and the small linking words of `grammar.json` (`LinkingWords.grammar`). For one with a `card` (*et*, *mais*), a question is about that card. The others have none in the decks, so **Add to my cards** makes one of the learner's own (`addGrammarWord`), as the word's page in Browse does.
- `PhraseItems.build` leaves out unlisted cards, slang and vulgar ones, and the other region's. It cuts a gap out of each example where `WordMarker` finds the card, as it is written in the sentence (*ai beau*, *Il n'y a qu'*). For a phrase the marker misses, `ConstructionGaps` matches its fixed words in order, a verb in any form, with a word or two between (*ai raté mon train* for *rater son train*). It cuts nothing across a comma.
- `PhraseDrill` builds a round of 10 or 20 questions, each about a different phrase. It takes turns between the kinds of question the learner ticked: what it means, how to say it in French, which phrase fills the gap (picked from four or typed), and, for linking words, what job it does (`LinkFunction`, from the card's `uses`).
- Wrong choices come from the same trainer, first those of the same shape (`PhraseShape`: a verb phrase against verb phrases), then those nearest in level. A wrong choice is never a phrase that could also be right: one with the same words, a listed synonym or variant, a meaning or a linking job in common, or a pair in `Interchangeable`.

#### Checking a typed gap

- A synonym or variant from the card that can be typed as it is counts as **Also right**, and the page shows the words the sentence used. Those marked for the other region are left out (`PhraseItem.elsewhere`), and so are those that don't fit one sentence (`PhraseDrill.SYNONYM_MISFITS`: *il existe* for *il y a deux jours*).
- Where the gap holds an adverb of the sentence's own (*vaut vraiment le coup*), the phrase typed without it is right too. Where the sentence elides the phrase (*Pour peu qu'il fasse beau*), so is the phrase typed in full (`PhraseDrill.unelided`).

#### After an answer

- The page shows the card's note (`PhraseItem.note`) and, after a wrong pick, what that choice is in the other language (`PhraseQuestion.glosses`). **Other choices** shows the rest. For What it does, it shows the two easiest words that do only each other job.
- A right answer on the first try, or one counted as right, goes to `ActivityProgress.recordPhraseRight`, for the points and stars (two points each and a star for every 20) and for the trainer's routine item (`PhraseKind.routineKind`).
- The results list the missed phrases with **Add**, **Add them all**, and **Practise what you missed**.

#### Levels and families

- Until the learner ticks or unticks a level, the levels are their own and the one below (`PhraseDrill.defaultLevels`), or their own alone while [easier and harder questions](#easier-and-harder-questions) are mixed in. The questions and typed gaps follow the level the same way (`PhraseChoices.forLevel`). Gaps start typed from B1, and What it does starts unticked from B2. The choices are kept for each trainer in `PhraseSetup` (`phrase_practice.xml`).
- **Family**, under **Change**, asks only about one family (`PhraseFamily`), for this visit. **Practise** in Browse opens the trainer on the family listed there (`PhraseRoute.family`). `PhrasePool` takes the family's phrases at the learner's levels and, when there are fewer than 10, those of the nearest levels. Wrong choices come from the family first (`PhraseDrill.near`). Such a round isn't kept as the trainer's last result.
- The number of questions on the card is worked out only up to a round (`PhraseDrill.askable`), as trying every phrase would hold up the page.

### Common mistakes

Code: `ui/mistakes`, `core/mistakes`.

Reads `mistakes.json`, shows the explanation and examples, and runs drills: a fixed set for one mistake, or a random mix of 12 from the mistakes at the learner's level and the one below (`Mistakes.mix`). At B1 and B2, it is their level with [easier and harder questions](#easier-and-harder-questions) (`Mistakes.mixed`). A mix asks about as many different mistakes as it can, and another one started from its end brings the questions not asked yet. `Mistakes.check` checks the answers. Every drill has a `why`, shown after a right answer as well as a wrong one, and `MistakesTest` fails if one is missing.

`Mistake.words` and `Mistake.grammarWords` name the cards and grammar words a mistake is about. The mistake's page links to them, and their pages link back.

The French of an answered drill is read aloud when sound plays by itself, and the speaker in the panel says it again. For a question with English in it, that is the half after the arrow (`spokenAnswer`), which is also the question itself: the English half stands under it in the small line, as in Small words.

After a wrong answer, `RuleLink` in the `AnswerPanel` opens the mistake's page. The round is saved with the drill's screen, so Back shows the same question with its answer. Conjugation has the same link to the lesson on the tense (`Lessons.teaching`), for the tenses that have one.

## Learn and topics

### Learn

Code: `ui/phrasebook`.

Three sections, **Practice**, **Lessons**, and **Reading**, in that order (`LearnSection`). Learn opens on the one it was left on, kept by its name (`Settings.learnSection`, key `learn_section`), and on Practice while none is kept, as after a reset. They are a [connected button group](#buttons-and-rows) under the title, with an icon on each while the names fit at their full size and on the chosen one only when they don't. A link to a section names it (`showLearn` in `RouteScreen`), so the order can change.

**Practice** (`PracticeList`) has the search, one card for what to practise next (**Next practice**), and every trainer and **Listen to a text** as tiles. The card is the first exercise that the routine still asks for today (`practiceStep`, which Today uses too). While a new week waits to be used, it is the first of that week (`StartedWeek.left`). With none, it is the trainer that goes with the lesson finished last (`NextStep.practice`), or a round of **Le or la?** before the first lesson is finished. The tiles are those of Today (`TodayTile`), with its names and icons. Each says how many correct answers or finished rounds there are so far, and has a few examples until then (`practice_…_examples`), short enough for one line on a phone. `SquareTiles` puts them two to a row on a phone, with the icon over the name, and up to four on a wide page, with the icon beside it. They grow no taller than what they hold needs, and with the icon beside the name, the room at the sides grows with the room over it. With very large text each has a row of its own. A wide page has them in three groups, grammar, phrases, and listening. There **Compare the tenses** stands with the grammar ones, so that no place in its rows is empty. The last one has **Listen to a text**, which opens the list, and three short texts at the learner's level, those not yet read first (`ReadingLibrary.toHear`), which are read aloud as they open.

### Lessons

Code: `ui/lessons`, `core/lessons`.

`ContentRepository.lessons()` reads `lessons.json` once.

- The list (`LessonsList`) shows one level at a time, with how many of its lessons are done and the finished ones folded under a button. The next lesson stands in a panel above the others, on the level it belongs to. A row, like that panel, names the lesson's grammar point ("Grammar: présent de narration") only where the title and the goal don't say it already (`GrammarPoints.beside`). The top of the lesson's own page does the same.
- `NextStep.lesson` picks the one next lesson that Learn and Today both show. `LessonLibrary` works out, for each lesson, the share of its words that aren't new to the learner. `Lessons.suggest` then orders them: the learner's level first, then what they left behind one level below, then the level above. Someone who has done less than a quarter of the level below, having started above it, goes straight on to the next level. A level goes in the order of the library. From A2 on, a lesson with more of its words started moves up, past about a third of the level at most; at A1 the words don't count. A lesson waits for those in its `after` that aren't done, unless they are below the learner's level. A lesson's page says how many of its words the learner knows, which is a stricter count ([STUDYING.md](STUDYING.md#words-known-and-words-started)).
- The reading page has the idea, key phrases with audio, sections of examples, a conversation, and the lesson's words, which can be moved to the front of the new cards. The conversation is read line by line until the page is left or something else on it is read aloud, and the screen stays on meanwhile.
- `Lessons.round` builds the practice round from the hand-written exercises. **Another round** takes four of them and up to ten build-the-sentence exercises made from the examples. These aren't typed translations, since an example lists only other orders of its own words (`accept` on the line), not every right answer.
- `Mistakes.check` checks the answers, so typed answers get the same accent leniency. A typed translation marked wrong has **Count it as right**, as in Common mistakes. **Show answer** counts as a miss.
- The end page (`FinishedPage`) follows the result. Under two stars, its main button is **Practise what you missed**, with **Another round** and **Read the lesson** under it. Once nothing is left to go over, it is the same lesson with new sentences. The page goes by the lesson's own round (`LessonUi.whole`) while the learner goes over what they missed, so that never passes a lesson or takes a pass away, and the page says that a whole round is what finishes it. After a pass with two stars, **Another round** takes the place of that button once nothing is left to go over. From two stars, it is the lesson's trainer where it has one (`practiceStep`), and otherwise the next lesson (`Lessons.follow`), which is the one that Learn and Today show. After a lesson opened far from where the suggestions are, it is the next one in the library. The sentences that joined the cards (`StudyRepository.joinLessonSentences`) are listed after a perfect round. **Read the lesson** opens it at its top, while leaving a round halfway goes back to where the questions were started. That round waits (`LessonUi.waits`), and the button there goes on with it. The one under it starts over.
- `LessonProgress` keeps each lesson's best score, run count, last run, and the date it was first finished in the `lesson_records` table. A lesson can also be marked done or not done by hand on its page. `LessonProgress.marks` keeps only the marks that differ from the runs, and a new run drops the lesson's mark. `LessonProgress.done` is what every list and count reads. Scores and stars come from runs alone.
- Stars, points, and the streak badge show while **Stars and points** is on (`Settings.lessonRewards`, on by default). A lesson counts the most points a round has given, so the end page of another round names only the points it added (`LessonUi.earned`). A better round with fewer exercises, as after an update shortens the lesson, takes none away.

### Grammar points

Code: `ui/grammar`, `core/lessons/GrammarPoints.kt`.

A point joins the lessons on one piece of grammar with the common mistakes, tenses, and texts that go with it, under the names people know it by. `ContentRepository.grammarPoints()` reads `points.json` once. **Browse** → **Grammar** lists them (`GrammarScreen`), and each has a page (`GrammarPointScreen`).

- `GrammarPoints.of` gives the point of a lesson, or null for the lessons that have none. `forMistake` and `forTense` go from a common mistake or a tense to its points, and `byGroup` gives them all in the order to list them.
- `search` finds a point by its names in either language, with `BrowseSearch`. It leaves out the plural "s", so « pronom COD » finds « pronoms COD », and a match inside a word doesn't count. When no name holds the words as typed, it finds the points that have each of them, in any order: « plus que parfait » finds « plus-que-parfait ».
- The page lists the point's lessons, the lessons those build on, common mistakes, practice, the small words those lessons teach (`Lesson.teaches`), and sentences from the texts. `GrammarQuote.shown` marks with « … » where a sentence was cut short.
- A sentence opens its text at that paragraph (`ReadingRoute.paragraph`). The learner's own place in the text stays until they turn a page or, with no place kept, read on from the start. The visit doesn't change what Today offers to go on with.
- **Practise this point** opens `PointPracticeScreen`, a round of up to 12 questions (`PointPractice`) made of the exercises of the point's lessons and the drills of its mistakes. Outside a round of missed ones, no question comes twice until all have been asked, and the last page says when that is so. A point with fewer than five questions says so in place of the button. The round is saved with its screen only: it changes no lesson score, no card, and no count.
- `GrammarPointRoute` holds the point's ID, looked up through `idChanges().points`, so a link to a renamed point still opens.
- The name is in the interface language, with the other one under it. A tense or a mood has only its French name, with a short English hint.

### Reading

Code: `ui/reading`, `core/reading`.

#### The library

- `ReadingList` starts with one row: the way into the search, the level, and **Filters** (unread only, kind, form, theme, France or Québec, length, and the order). At desktop widths the filters stay open beside the list instead. The choices survive rotation and the app being closed in the background.
- Under it is one text to go on with, in a panel: the unfinished text read last, or **Next at your level** with none. The other unfinished texts follow, two of them with a button for the rest when there are five or more. A short text is dropped 14 days after it was left, as on Today, and a long read stays. With a filter on, only the list shows.
- At A1 and A2 the next text is the unread short one with the largest share of words the learner knows (`ReadingLibrary.mostKnown`), and a line says how many of its words they know. An everyday text about the other region comes after the others. The count is of words with a card, each once, and known as in Progress (`WordFinder.knownIn`). While they know less than a fifth of that text, and from B1, it is the first unread text in the suggested order (`ReadingLibrary.next`). Today suggests the same text.
- `countKnownInTexts` counts again each time Today or Reading opens, once the word finder is there, which every study session builds. The last count is kept on the device (`LastActivityStore.knownInTexts`), so the suggestion is there as the app opens and doesn't change a moment later.
- `ReadingLibrary.apply` does the filtering and sorting. The suggested order is the order `reading.json` ships in, and the sort by author goes by last name (`authorKey`).
- Each card shows the two titles and one line with the form, a Québec tag, the page count of a long read, the author with the year (after the author, for a retelling), and the reading time. A read text has a tick, and one left halfway has a ring for how far it got.

#### Culture

Code: `core/reading/Culture.kt`, `ui/reading/CulturePart.kt`, `CultureScreen.kt`, `ui/today/AddToDay.kt`.

Texts with a `culture` are short pieces about life in France and Québec, or about what people there grew up with. They are in the library like any other text, and have a page of their own (`CultureRoute`) with the jokes.

- In the library a bar stands under the text to go on with. It names the next piece, and opens to show that piece, the joke of the day, and **See all**. It is closed until the learner opens it, and stays as they left it (`Settings.cultureOpen`, key `culture_open`, which has no row in Settings). With a filter on, it isn't there.
- `Culture.next` picks the piece: an unread one at the learner's level or the nearest to it, from their region first. The text that **Next at your level** suggests from B1 on, and the one by known words at A1 and A2, are never about culture, so the two don't name the same one. Neither is the text that Today suggests or gives for the step for texts (`ReadingLibrary.daily`): on Today they come only with the tile or the step that asks for them.
- `Culture.jokes` gives the jokes of `jokes.json` that the learner can follow, starting with another one each day. The answer waits for **Show answer**, and the reason it is funny comes with it. A tongue twister can be listened to.
- The tile on Today names the next piece, and opens the page. The learner adds it there, or on the page, with **Today** beside "Add to".
- The page of a text about culture and the topic *Arts and culture* link to it (`LinkKind.Culture`).
- **Routine**, next to it, adds a step for one text about culture a day. `AddToDay` draws both buttons, for any tile and kind of step, and stands under the text to read next (in a wide window, under that text and the joke). Each is gone once the learner has what it adds.

#### A text's page

- It shows each paragraph as `MarkedText` with a speaker button, the English on demand, the note, the glossary, links, and the source line. A text can end with **Did you understand?**: multiple-choice `ReadingQuestion`s, each answered on its own card, which then points to the line that gives the answer (`why`). `ReadingScreen` keeps the answers, so they are still there after a page is turned. They count for nothing.
- A long read (`ReadingText.pages`, from the paragraphs that carry a `page`) is shown a page at a time. `PageBar` floats over the foot of the page with the page before, the page number (which lists the pages to jump to), and the next page. It hides on scroll like the tabs. Each page ends with its own questions and a button naming the next page. Once a question is answered (`QuestionCard`), its reason comes into view, clear of the bar. The left and right arrows turn pages, and Page Down and Page Up turn them once a page is read to its end or its top.
- `ReadingPositions` (in `data`) keeps the page and the first paragraph in view for each text started, and the day the text was last left. Once the learner has reached the end of a text, looking back up its last page keeps no place. Turning to another page or listening again does, also in a text marked as read. The same text can be open in Learn and from Today; the one shown again goes to the newer place (`readOnSince`).
- A text counts for the day's routine once its end is in view, on the last page for a long read (`ActivityProgress.countReading`). It is marked read (`markReading`, `readingsDone`) when the learner scrolls to the bottom while `Settings.autoMarkReadings` is on. The check mark does it by hand, and also unmarks it. A text unmarked on its page isn't marked again on reaching the bottom until the page is opened again.

#### The glossary

`WordTools` matches the glossary before the decks, so *ramage* means birdsong, not whatever the deck says.

- A glossary word can be the deck word the sentence reads, in one of its meanings, like *corbeau* glossed "crow". It still opens that word's card, with the text's meaning under it as **In this text**. `WordMarks.find` and `GlossaryCards` compare every meaning of the card for this, read once per text with `DeckRepository.getAll`. A card named in the glossary item's `card` opens as it is. *Point* glossed "not at all" keeps the text's meaning, since the card is the noun.
- An expression opens as a whole where the text uses it, also with its verb conjugated or a word in between (*taille encore ma plume* for *tailler sa plume*). The glossary item's `forms` hold the text's words, and the sheet is headed by the expression, or by its card where it has one.
- A name spelled like a word of the decks (*Avenant*, *Martin*) opens the glossary's explanation in a text that has one. It gets no underline, unlike the other glossary words.

#### Listening to a text

**Listen** reads the text aloud (`Listening`, `ListeningPanel`). It is under the title and at the top of each later page, and at the foot of the overview on a wide window, where it starts from the first paragraph on screen. **Listen to a text** in Practice, or its tile on Today (`ListenRoute`), shows the same library, and a text opened from it starts to play (`ReadingRoute.listen`).

- The paragraph being read is highlighted and kept in view, and the page turns by itself. Down a paragraph taller than the page, the line being read is kept in view, until the learner scrolls. Turning the page takes the voice along. While the voice reads, a tap on a paragraph goes on from there. Once it is paused, a tap on a word opens its meaning again. The lines keep their places, so nothing moves in between.
- The speaker beside a paragraph opens the same panel and reads that paragraph only (`ListeningUi.single`). It can be tapped again, or another one, whether the voice reads or not. The play button goes on with the next paragraph, and from there to the end of the text. A single paragraph doesn't count as reading the text, not even the last one.
- The panel has pause, back, forward, and the speed. A tap on the speed opens a slider with five stops, 0.6, 0.8, 1, 1.2, and 1.4 (`TextSpeeds`). It is also in Settings as **Speed for texts**, and the choice is kept (`Settings.textRate`, key `text_rate`).
- Until the learner picks a speed, `Settings.textSpeed` follows their level: 0.6 at A1, 0.8 at A2, and their **Speed** for words from B1. It is never faster than that **Speed**. Only learners who set the app up from 2.2.0 on get the slower start (`slowerAtFirst`, key `slower_at_first`). For everyone else, texts follow the **Speed** for words until they pick one. Settings says which of the two it is. Words and examples keep their own speed.
- The bar shows how far the voice is, with a gap between paragraphs where there is room (`ListeningBar`, `HeardText`). A tap or a drag goes to the nearest sentence, and so do the left and right arrow keys. Android and iOS say which word they are at (`Speaker.lastSaid`). The computers' voices don't, so `Listening` estimates the place from the length of the text and how long the paragraphs before took, and the end of each paragraph sets it right.
- The L key starts it, pauses it, and goes on, since Tab reaches the button only after every word of the page. A pause goes on from the start of the sentence. The screen stays on while the voice plays.
- The paragraph being read is the place kept. A text heard to its end counts like one read to its end, and the panel closes on the questions. Until then, having the end in view marks nothing, unless the voice is paused and the learner scrolls on: from there the text is read by eye, with the panel open or not. After the voice is stopped with the end in view, the text is marked once the learner scrolls.
- It pauses when the page closes, the app goes to the background, or another sound starts, and plays on when an Android phone turns (`rememberIsRecreated`). When the device keeps its sound for something else, such as a call, the panel says so (`SpeechEnd.Busy`), and so does **Test the voice** in Settings.
- « […] », where a passage is left out, isn't read (`Speaker.paragraph`), and neither are the numbers of notes, as in « ville[1] », or a line of stars between two parts. Without a French voice, the panel says how to add one on the system it runs on (`SystemSettings.voiceSteps`). A computer's voice is looked for again each time until there is a French one, so one installed while OuiLearn is open works at once.

#### The learner's own texts

Code: `ui/reading/OwnTextScreen.kt`, `ShareTextScreen.kt`, `core/reading/OwnTextForm.kt`, `data/OwnTexts.kt`.

**Your texts** stands in the library above the level's texts while no filter is on, the last added first. [DATA.md](DATA.md#the-learners-own-texts) says how they are kept.

- A text of the learner's own is a `ReadingText` with `own` set, so the page, the listening, the places kept, and the marks are those of any text. It has no form, note, glossary, or questions, and the line at its end says that nobody checked its French. There is no report button, since a report would publish the text. A tap still finds a word typed without the accent on its capital (« Ecole »), with oe for œ, or with another apostrophe.
- It is left out of what the app picks or counts by itself: **Next at your level**, the level's numbers, example sentences on word pages, and the picture of progress. Today only offers to finish one that was begun.
- `OwnTextScreen` adds and changes a text. Paragraphs are parted by empty lines, or are each a line when there are none, and lines that a PDF broke in the middle of a sentence are joined. A line that starts with `en |` is the English of the paragraph above. Where such lines follow each other without empty lines, the line above each is a paragraph of its own.
- Without a title, a pasted heading becomes the title: a short first line with an empty line under it, not ended like a sentence. Where there is no heading, the first words are the title and stay in the text too. The English title and the source can be given later, under **Change this text**.
- A text can have 40,000 characters with its English, a title 100, and a source 200. A longer one can't be added, and the page gives both numbers. Nothing is cut without saying so. A paragraph of more than 3,000 characters is shown in parts that end with a sentence (`OwnParagraph.inParts`), since a page takes very long to draw thousands of words to tap in one piece. What is saved stays whole.
- **Share this text** shows the whole message before it goes: how to use it, then the lines from `OuiLearn-text:1:` to `:end`. A message with a later number says that the app needs an update.
- A message that arrives, pasted or shared from another app, is shown before anything is saved. If the learner has the same text, the page offers to open it. If they have one with the same title, they choose between replacing it, which has an Undo, and keeping both.
- `PastedErrors` (`ui/components`) lists what couldn't be read: the line's number, the line, and the reason. It names the first 50 and counts the rest. **Copy the errors** copies them for whoever wrote the message, **Paste again** goes back to the field, and **Leave them out** carries on with the rest.

### Topics

Code: `ui/topics`.

- `TopicsScreen` shows the topics, with their progress from `entry_topics`, as tiles, or as rows beside the open topic on a wide window. Topics in focus come first, in the order set as the page opens, so a tile doesn't move away when its focus changes. Only the rows on the screen are built, as in the other lists, so the page comes back from a topic without building all 28 tiles.
- `TopicScreen` has the topic's words, then its expressions, each with where the learner is or **Add**, one **Practise** button for a study session, and the one place to put the topic in focus. Rows above the words unfold its lessons and common mistakes (those with the topic in `Practice.topics`) and its reading texts (`ReadingText.topics`).
- The bar and its numbers count words started. Known and Learning beside a word follow the same rule as Progress.
- Putting a topic in focus asks how its words should come in. Mixed in (`Settings.topics`) puts its topic-deck words in the pool, a little earlier within each level. First puts the topic in `Settings.firstTopics` as well. `StudyRepository.buildQueue` then fills the day's new cards from the first topics, one after another in turn, before anything except words the learner added on purpose. Once they run out it goes on with the usual new cards, so a topic whose words have all been started stops taking places.
- **Count as reviews** (`Settings.topicPracticeCounts`, key `topic_practice_counts`) is on by default. While it is off, a topic's session is free practice: `StudyRepository.practiceSession` reads up to 20 of the topic's words in any state (one not started yet in the direction it would be met in, never by ear), and `SessionCards` grades them in memory without writing cards or reviews, so the goal and the streak are untouched. A card answered Again comes back three cards later, and Undo works as usual. A routine step for that topic still counts the words. Marks from the ⋮ menu and notes still save, since the learner asks for them.

### Tapping words

Code: `core/text/WordMarker.kt`, `ui/components/Words.kt`.

Finds the words of a text and opens a sheet for the one tapped.

The work is split behind `WordMarker`: `WordIndex` knows every spelling, `Expressions` finds the ones of several words, `WordSenses` picks a word's meaning from the words around it, and `WordLookup` answers searches.

- `WordFinder.wordMarker()` builds an index of every entry, the learner's own cards included, once and off the main thread. Screens that open together wait for the same build.
- The index has each entry by its dictionary form, with and without its article or reflexive pronoun. It adds the regular plural, feminine, and verb forms, and the plurals, singulars, and feminines of nouns of several words (« pommes de terre », « réseau social », « femmes d'affaires »). A real dictionary form beats a generated one, and an easier word beats a harder one.
- `WordMarker.marks` finds words in a sentence, longest expression first, never across punctuation.
- `ConstructionForms.kt` adds the other ways a sentence writes a fixed phrase: another person or tense (*il lui arrivait de*, *il fallait que*), a question (*faut-il que*), or the spoken *c'est pas*. The conjugated verbs of the other phrases are read in `Expressions`, whose rules also tell a construction from the same small words side by side by chance. Those rules name a card by its exact term, so change both together.
- `Expressions.expressionAround` reads an expression around *pas*, *plus*, *très*, *encore*, and a few words like them (*n'ai pas besoin de*, *a très envie de*, *il ne faut pas que*). The word inside keeps its own card, so the expression is tapped in two or three parts, and a trainer's gap takes it whole (`TextWord.until`).
- A participle can be a verb or an adjective. `WordSenses.other` gives the reading the marker didn't pick, and the sheet offers it.
- `WordTools` is the helper that lessons, situations, and reading hold in their view model. The trainers, drills, and word pages get theirs from `TapWords`, which makes one the first time it is needed. It exposes `WordMarks` (the marker, a text's own glossary, the learner's level and known words, and whether **Underline words to learn** is on) and the state of the word sheet.
- The words of each paragraph are found once per open text (`TextWords`), before the text is drawn. The level, known words, and underline setting are applied over them, so adding a word from its sheet doesn't find every word on screen again.
- The sheet's **Add to my cards** calls `StudyRepository.prioritise` and then the screen's `onLearned`, so a lesson's word list or a situation's buttons update at once.
- `MarkedText` turns each found word into a `LinkAnnotation.Clickable`, so taps and TalkBack work without custom gesture code. It draws the dashed underline itself from the text layout, under the baseline.
- `FrenchText` is the French of a question. It is plain text until `answered` is true, and has no underlines. The argument has no default, so a new trainer can't forget it.

### A word's page

Code: `ui/entry`, `data/WordSentences.kt`, `core/text/SentencePairs.kt`.

The page leads with the word, its meaning, and **Add to my cards**, or how its cards are doing once it is in them. Its masculine or feminine that has its own card (« un roux » for « une rousse »), synonyms, opposites, and examples come next. Then come the common mistakes about it, the constructions, linking words, and expressions that use it, and **Where you'll meet it**. These are looked up in the decks, lessons, and texts and can take a moment longer, so nothing above them moves under a finger.

The line under the translation (`core/text/Inflections.kt`) gives the forms a learner can't guess: *belle*, *yeux*, *il est né*. It leaves regular ones out. On a verb's own page, the conjugations give the past participle and auxiliary instead (`EntryMeaning(past = false)`). A plural in *-s* is there where the ending makes one expect *-x* (*fatals*, *festivals*, *pneus*), or where the *-s* is inside a compound (*arcs-en-ciel*). A few adjectives, such as *marron* and *orange*, and a few compound nouns, such as *tête-à-tête* and *pot-au-feu*, are said never to change (`INVARIABLE`, `INVARIABLE_NOUNS`). A compound with two plurals shows both (*nouveau-nés, nouveaux-nés*).

#### Constructions and expressions

- `ExpressionWords` (`core/text`) works out which words an expression is made of, with the word finder, so there is no list to keep. Constructions stand under a heading of their own before the expressions, the easiest first. Up to five show at once. Of more, three show at first, and the rest when asked for.
- Words such as « être », « faire », and « pas » (`LIGHT`) count only in an expression that has no other word, since they are in hundreds. Grammar words never count, and neither does what a construction has in brackets.
- `MISREAD` in the same file holds the expressions whose words the finder takes for others, such as « tomber des nues ». Look at it when expressions are added.
- An expression's page has **Word by word**, with a link to each of those words. It also leads to the lessons that practise it (`Lessons.practising`), their grammar points, and its families in Browse, as the page of a construction or a linking word does.

#### Where you'll meet it

- It shows up to three sentences from lessons and texts at the learner's level or below, each with its English and the way to where it comes from. The nearest level comes first, and lessons and texts take turns. One or two more places follow as links, and three or more are behind a button. With no sentence to show, up to five places that use the word stand there themselves, and more are behind **Everywhere you'll meet it**.
- `SentencePairs` cuts a paragraph and its English into sentences, and gives them only when both sides have the same number, so a sentence never stands over the wrong English. A sentence shows only when the word finder reads the word there as this card and as nothing else. A text whose glossary explains the word as another one is left out.
- The sentences never become part of a card. A word of the learner's own that is in no lesson or text has a button to write a sentence for it instead.

#### Synonyms, regions, and explicit meanings

- **Synonyms** also has what the other region says, each with its label. The words of the learner's region come first, then those both regions use, then the other region's. **Show region-specific equivalents** in Settings leaves the last ones out.
- The page waits a moment for the words beside it and the forms of its word, so that nothing on it moves later. They come from lists that take longer the first time, which **Today** has worked out once it has settled (`DeckRepository.prepareWordPage`). Its links come from the texts, lessons, and expressions, which the word list and a topic's page have looked through soon after they open (`WordFinder.prepareUses`).
- A synonym or an opposite opens its card, or the page of a grammar word, when `DeckRepository.namedBeside` finds one that is certain (`core/deck/AlternativeCards.kt`). The arrow beside a word shows that it has one. In any other phrase each word opens its sheet, and so does the French that a note quotes between « ». On a study card they are plain until the card is answered, because a page before that could give the answer away. The card opened from there comes back as it was, with its answer and its grades.
- On a noun's page, a noun among them has the article of the card it opens (`LinkedNouns` in core), on the screen and for the voice: « un petit / une petite » on « un grand ». Where that article would name another thing, it has the one of its sense: « la franchise » on « l'honnêteté », since « une franchise » is an insurance excess. It stands bare where its card's title has no article (*colocataire*, *minuit*), where the card is an adjective, and with **Nouns with their article** off. Where the article hides the gender (« l'audace »), the gender is shown beside it. Search and typed answers go by the word as the deck has it.
- A card with explicit meanings (`Entry.explicit`) shows them on a line of their own while **Show explicit meanings** is on. While it is off, a word that learners could embarrass themselves with (`Entry.explicitWarning`) has a notice that it can also have a vulgar or sexual meaning, and names France or Québec when it has it only there. A tap on the notice opens the **Cards and lessons** folder of Settings as a page over this one (`CardSettingsScreen`), scrolled to the switch. In a study session the notice is plain text.

#### Notes and going back

- The learner's note, once there is one, stands above the sentences. Without one, **Add a note** opens the field in place. It saves itself half a second after the last letter, and when the page is left. Under it are the free notes the word was added from, then those written beside its page. **Reviews** says when the last one was, and opens each card's figures.
- A card of the learner's own has the tag **My card**, and is one of their cards from the start. Deleting it can be undone, with its note.
- When the deck has a card that says the same as one of the learner's own (`SameWord` in core), the page of each offers **Join the two cards** (`EntrySame`). `CardJoiner` in `data` moves the reviews, the places in free notes, and the progress to the deck's card. Where both had been studied, the one remembered longer keeps its schedule, with the answers given to the other since then, and the counts are added up. A study session that has the learner's card on screen goes on with the deck's. The learner's note, examples, and any meaning the deck's card lacks go into its note. **Undo** in the message afterwards makes them two again, and keeps an answer or a note given in between. Two cards of different gender or meaning get no offer. A note in brackets is no other meaning: "my (before a feminine noun)" goes with *mon / ma*.
- Words and grammar points opened one from the other make a row (`LinkedPages.kt`). Back goes through it page by page, and from the third page `LeaveLinksButton` leaves it. Each page's place in the row is saved with it, so both still work after Android has closed the app. A lesson, a text, or a note between two words starts a new row. [DESIGN.md](DESIGN.md#moving-between-screens-vibration-and-sound) has the reasons.

### A new card

`EditEntryScreen` makes a card of the learner's own, or changes one. It asks for the French and the English.

- `TypedNoun` (core) reads the French as typed. When it may be a noun, the form also asks for its gender, because Le or la can't ask about a noun without one. « une », « la », and the like in front of it pick the gender, and the card is saved without the article, since `Articles` adds it where the card is shown.
- Type, level, formality label, region, example, and note are under **More details**, whose line sums up what they are set to. It opens by itself when one of them holds something. A wide window shows them in a second column instead.

### Drafts

Code: `ui/FormKeeper.kt`, `data/FormDrafts.kt`.

A card, a text of the learner's own, a list of words, and the message of a routine stay as a draft until they are saved or used, on this device only. [DATA.md](DATA.md#drafts) says how they are kept.

- `FormKeeper` is a page's draft. `rememberKeeping` hands it every change, and gives the page what to do as the learner leaves: nothing is asked, the draft stays, and a message says so with **Discard** and then **Undo**. The page for a list that the form of a new card opens comes without that message. A tab that takes the page's place does the same (`Leaving`).
- The page opened again has the draft in its fields, and `DraftBar` at its top says so, with **Discard**. If its card or text was saved with other changes since, the page shows what is saved and the bar has **Show** as well, after which anything typed there meanwhile stays as a draft of its own. A page that the system closed and made again is as it was, without the bar. If its draft was gone on with elsewhere meanwhile, it has what was written last.
- **Undo** after a list of words was added brings the list back as a draft with its answers, and says so.
- **Undo** after **Discard** fills the page again while it is on the screen (`FormKeeper.putBack`). Once another page or tab has taken its place, the draft waits for the next page instead.
- Something still open when the app closed is on Today (`Step.ToDraft`), with **Continue** and **Discard**, for two weeks after it was last changed. What the learner left by themselves isn't. It waits on its page.
- What came from another app and was only looked at makes no draft, since it is still there. A list does, because its page is where the words are answered.
- The editor of a routine needs none: it saves every change at once.

### Cards from a list

Code: `ui/wordlist`, `core/wordlist`, `data/WordLists.kt`.

`WordListScreen` (`WordListRoute`) turns a list of words into cards. The page for a new card leads to it while nothing is written there, and so do the search (`SearchPlace.WordList`) and, on Android, a list shared from another app. On a wide window what the list gives stands beside it. On a narrow one it comes after **Check the list**. A routine or a text for Reading that is pasted into the empty field opens on its own page (`Launch.received`).

- `WordList.read` takes one word or expression to a line. The English comes after a tab, an equals sign, or an arrow, and failing those a semicolon, a dash or a stroke (`|`) between spaces, or a colon, and as the last resort a dash or a stroke without spaces, or three spaces or more. When nearly every line has one comma and nothing else, the comma is what stands between them. The rows of a Markdown table are read like those of a spreadsheet. Bullets, letters (`a)`), and numbers in front are dropped, as are the `>` of an answer to an email and the name and time that WhatsApp puts before each message, and so is a line without English that ends in a colon, when it stands first or after an empty line and not every line is like it. A line without French, or too long for a card, is listed with its number and the reason. A list of more than 500 lines or 40,000 characters is refused, with both numbers, and not cut.
- `ListFile` reads text and CSV files as UTF-8, UTF-16, Windows-1252, or Mac OS Roman, which Excel for Mac still writes, and the text files of Anki. A few broken bytes don't turn UTF-8 into another encoding. Where the columns have names it takes the French and the English, and otherwise the first two that hold words. A column of genders is used, and the page says how many others were left out. A spreadsheet, a PDF, or a page in RTF or HTML isn't read, and the message says to save it as CSV or to copy the cells.
- `ListedFrench` reads the gender from the article and from marks such as (f) or (pl), also in « valise, une » and « un/une élève ».
- `ListMatcher` finds the cards with `WordMarker`. A card counts when the word is its dictionary form, whether masculine, feminine, or reflexive. Another form, such as a plural, or a word with an accent missing is only offered. A number in figures finds its card, so "4 = four" is *quatre*. Two phrases on one line, such as *avoir chaud / avoir froid*, are offered as the card of each. It also tells which side is the French, and the page has a button to swap the two when most lines find no card.
- What is still to decide comes first, under **To look at**: several cards for one spelling, a near form, an English that the card doesn't have (OuiLearn's card is picked until the learner says otherwise), and a word without a card or an English. Any word can be left out. One marked **Ignored** starts left out, and one already among the learner's cards stays as it is.
- `WordLists.add` saves everything in one transaction: the cards of the learner's own, the priority of each word (see [the order of new cards](STUDYING.md#the-order-of-new-cards)), and a note of the kind `Pasted` with the list as it was written and its words in `note_words`. The page then opens that note, which has **Practise these**. `undo` takes all of it back, except what has been studied or changed since.

### My notes

Code: `ui/notes`, `core/notes`, `data/Notes.kt`, `data/NoteDrafts.kt`.

Everything the learner wrote is in one list (`NotesScreen`, `NotesRoute`), last changed first: notes on words, sentences and verbs kept with a pin, texts pasted from elsewhere, and free notes. The search field comes with the sixth note and then stays while the page is open, except on an iPhone or iPad, where it is in the bar. The list is reached from Today, Browse, and the search. [DATA.md](DATA.md#notes) says how notes are saved and joined.

- `WriteNoteButton` is in the bar of a lesson, a text, a situation, a mistake, a word, and a grammar word. It opens the note written that study day, or a new one named with the date. The page goes with the note once something is written beside it, and shows the note at its end (`NotesOnPage`).
- `NoteFrame` decides where the note opens (`notePlace`). On a page of at least 940 dp it stands beside it, on the side away from the tabs, in the overview's place. On a tablet held upright it covers the lower half, or half of what the keyboard leaves. Anywhere else, and where large text leaves too little room, it has its own page. `OpenNotes` holds the one that is open, so it stays from page to page. When a device is folded or a window narrowed while the note is being written, it goes on as a page.
- `NoteDraft` saves every letter in the app's scope, through `ProgressWriter`, so a page with a note never asks before it is left. A note open in two places is one draft. While a save fails, the text stays and the line under the title says that it isn't saved yet.
- A new note is made with the first thing written in it. One left empty goes when it is closed, unless the learner named it, and Undo brings back what it held. On a small phone the letters and the line with the word give up room, so that three lines of the note stay in view where they can (`NoteFoot`). A note holds up to 40,000 characters. More than that isn't put in, and the page says so.
- `NoteWords` (core) finds the French word at the cursor, or the words selected. In a line that is clearly English it finds nothing until something is selected. A word that isn't in the decks as typed is tried without its accents, and shown with a question mark. A word added from there is recorded in `note_words`, and **Practise these** asks those words as free practice.
- `PinButton` is on the yellow panels: missed sentences, the sentences of a lesson joined at its end, the verb on Conjugation's first page, the ending on Le or la's first page, the sentences of the day in Small words and Which tense?, the story of Compare the tenses, and the phrases of the day. The note's ID comes from the page and the French (`keptNoteId`), so a second press finds it again and takes it out.
- Someone whose tiles on Today are their own is offered one for My notes after their first note, once (`Settings.notesTileOffered`, key `notes_tile_offered`).
- **Get notes from a backup** is in the menu of My notes and in Settings (`TakeNotesViewModel`). It says what would come before anything does, and Undo stays until the page closes.
- The letters with accents, and « and », show while the cursor is in the note. Tab goes on from the text to the line with the word and then to the letters, and Esc leaves the note for the page beside it, or in My notes for the list. That line is silent for a screen reader until the learner goes to it.

### Links and info

Code: `ui/components/Links.kt`.

`AppLink` and `RelatedLinks` are the chips that join lessons, situations, mistakes, reading, and topics. The nav host turns a link into a route in one place (`openLink`).

| From | It leads to |
| --- | --- |
| A lesson | Its situations, mistakes, and families of expressions and constructions (`tools/lessons/related.py`), and its grammar point |
| A common mistake | Its grammar points (`GrammarPoints.forMistake`), its topics (`Practice.topics`), and those of its words that no such topic has |
| A text | Its lessons and topics, and up to three of the grammar points that quote it. A text about culture also leads to the Culture page |
| A word | Its topics, the common mistakes about it, and every lesson and text that uses it |
| A topic | Its lessons, common mistakes, and texts |
| A verb's conjugation | Questions on that verb. A verb whose card only has a meaning with *se* is asked that way (`ConjugationVerb.of`): the page of *gorger* leads to *se gorger* |
| Another way to say an expression, in a situation | Its card, when it has one (`DeckRepository.namedBeside`) |

- The reverse links are worked out when a screen opens. For a word's lessons and texts (`WordFinder.lessonUses()` and `textUses()`), everything is read with the word finder once, on the first page that needs it, and the result is kept with that finder.
- A lesson's or a mistake's `Practice` (`core/lessons/Practice.kt`) becomes a **Practise it** row (`practiceLinks`). The page of a small word or a country has one for Small words, made from its groups when the page opens (`EntryPlaces.practice`). So have the adjectives and adverbs that *Bon or bien* asks for, but not the nouns, such as « le bien ». One for Which tense? stands beside that for Conjugation, since each asks something else. A lesson or a mistake has its topics beside them, and each opens the topic's page (`LinkKind.Topic`).
- A Conjugation link carries its tenses in `ConjugationRoute(tenses)`, or one verb in `ConjugationRoute(verb)`, and starts one session with them. A phrase trainer link carries its cards in `PhraseRoute(kind, focus)` and starts one round with them asked first (`PhraseViewModel.startFocused`), even at a level the learner leaves out. Neither is saved as the learner's choice, and going back to the setup shows their own.
- `InfoButton` opens a sheet, or [a window on a computer](#windows-over-a-page), for a `FeatureInfo`, which names its text and the `InfoSetting`s it can change in place.

## Browse, routine, and progress

### Browse

Code: `ui/browse`, `core/text/BrowseSearch.kt`.

The tab's first page (`BrowseScreen`) has the way into the search, four counts of the learner's words, My notes, the [History](#history) of looked-up words once there are any, the words that keep slipping, and the ways to look something up: topics, expressions, grammar, situations, level, and all words. Those ways are six tiles, set like the ones of Practice (`FindBy`, `SquareTiles`). My notes and the History are low tiles beside each other (`Ways`), and so is the count of a learner with only one kind of words. On an ordinary phone the whole page shows without scrolling until words keep slipping. On a large window, and on a wide one at least 1,000 dp high, the page shows the topics themselves, and My notes is the sixth tile.

- The counts come from `StatsRepository.wordCounts`, one query. Each opens the word list on the filter in `WordGroup`, and `BrowseSortTest` checks that the list holds as many words as the count.
- **Still slipping** shows the first of Progress's hardest words: six as buttons on a phone, or eight with their meanings on a wide page.
- Situations (`SituationsScreen` in `ui/phrasebook`) are grouped into folders (`groups` in `situations.json`, and each situation's `group`), shown collapsed. Each situation lists its entries from their `uses` field, sorted from formal to casual. The drill above the folders asks for a register. It picks a situation with at least two expressions at the learner's level or the one below, and a register that one of those has. None comes back before the others have had their turn. Opened from a situation, it starts with that one. The answers in that register come first, then the others from formal to casual, the easiest of each first. Under the answers, **Learn these expressions** leads to its page. **Next** comes after that button, and stays at the foot of the page when the answers are more than fit.

#### The word list

`WordListScreen` (`WordsRoute`) has the filters and the order. `wordsStart` gives what it opens on.

- Under the search field the list is split in three: all, words, and expressions (`ListPart`), each with how many it holds for the search and filters now set (`PartCounts`). When all of them were searched, no filter is on, and nothing matches, the three parts and the order are out of the way. **Filters** stays, since it can add verb forms to the list. Every card that isn't of the type Word is an expression. Among the expressions, one kind can be listed alone (`BrowseFilter.kind`), and **Practise** opens the trainer for it.
- Another part, or another long list, takes the page in one frame (`rememberTurns`): the rows, the choices that only expressions have, and the line with their number. A phone has no time to build a screenful of rows in one frame, so they are built out of sight first, two on each, while the list before stays as it is. While something is typed the rows change at once, and the rows of a short list slide.
- A second choice lists one family of them (`BrowseFilter.family`, `FamilyChip`). Its sheet names every family of the kind shown, under the headings of `FamilyGroup`, with its count. It waits up to a third of a second for the counts and then stays as it opened. The learner's own expressions have no family and are listed there as **My own cards**. The lessons that teach the family picked come before its cards.
- The filter sheet allows several statuses, levels, and regions at once. Each is a set in `BrowseFilter`, and an empty set means all. Clear all leaves the part of the list as it is, and on the page of a level the level and its order (`BrowseFilter.byLevel`, `listSort`).
- "Breakfast" lists *déjeuner* first for a learner of Québec's French and *petit-déjeuner* for one of France's. A meaning is chosen for the learner's region by `RegionalMeanings` in `core`, which cards, lists, questions, and the search all read, and between two words that match equally the other region's comes second.
- A word used in one region has the region beside it in every list, since two words for one thing have the same meaning beside them.
- In a low window, or with very large text, the parts and filters scroll away with the words, which would otherwise have no room.
- On a wide window a word opens beside the list in a `WordPane`. The words, grammar words, and grammar points opened from it take its place there, with the same rules as a row of linked pages, and every other link opens over the list. The search and My notes use the same pane.
- Some words are filed as one kind but also known as a linking word or a construction: the grammar words *et*, *parce que*, and *ne… que*, or the frequency adverbs *cependant* and *ensuite*. They are listed under that kind too, from the curated lists in `core/deck/AlsoListedAs.kt`. Their own type, which study settings use, doesn't change. `BundledDeckTest` checks that every word on those lists is in the content.
- Tapping a grammar word opens `GrammarWordScreen` (`GrammarWordRoute`). It shows the meaning and note from `grammar.json`, the lessons that teach it (`Lesson.teaches`), sentences it is met in with the lessons and texts they come from, a report button, the notes written on it, and a way to its card. A word whose `card` is in the deck (*je*, *avec*), or that the learner has made a card of, has a button that opens it. Any other has **Add to my cards**, which saves it as the learner's own card. A grammar word is left out of the list when it has a `card`, unless a search finds the word and not its card, as "when" does for *où*. It is also left out when a hand-written card teaches the same word (`RowsIndex.deckTerms`), as *puisque* and *ne… guère* do.
- A tap on *avec* in a text opens the grammar word, whose meaning has every use, with the button that adds its card. A search and a pasted list find the card (`WordMarker.lookup`). The card's own page has the lessons, mistakes, and sentences of the grammar word.

#### The order of results

With nothing picked (`BrowseFilter.sort` is null), the list is A to Z, or Best match while something is typed. An order the learner picks (Most common, A to Z, Level, or Progress) holds while they search. Picking it again, or Clear all, goes back to none. A to Z sorts on `BrowseSearch.sortKey`, which ignores case, accents, brackets, and dots, so *(ne…) pas pour autant* sorts under N. Level and Progress sort A to Z within a level or a status, and Progress puts grammar words last, as they have no progress.

Best match goes from closer matches to looser ones (`BrowseSearch.rank`, `bestMatchPlace` in `WordSearch.kt`):

1. The word itself, which for a construction is what stands before its *+* or its dots (*tenir à* for *tenir à + infinitif / nom*). When several words differ only by accents, the one typed with its accents comes first (*pâté* before *pâte*).
2. The words the search is a form of, in frequency order (*suis*: *être*, then *suivre*).
3. Words whose first meaning is the search, then those where it is once "to", "to be", "a", or "the" is left out (*cough*: *toux*, then *tousser*). A noun typed with its article is found without it ("an interview": *entretien*, then *interviewer*). A meaning that lists several, such as "(les pâtes) pasta, noodles", counts each one, with brackets left out.
4. Words with the search as another meaning, a variant, a synonym, or a tag. Here "a" stays on: without accents a French synonym such as *à sec* reads "a sec", and is no meaning "sec".
5. Words whose meaning is the search in another English form, the first meaning before the others (*bought*: *acheter*, then *prendre*). A plural no rule gives is the noun before the verb (*leaves*: *feuille*, then *laisser*). Under four letters the others come after the words that start with the search, so "am" still leads to *ami*.
6. A word found in a phrase typed (*aller* in *elle est allée*), then words that start with the search, then words with a form that starts with it (*fire*, the start of *firent*, finds *faire*). The grammar words of a phrase typed come after the cards that hold it, since the *on* of "come on" is also a French word.
7. Words with another field that starts with the search, then with a word inside that starts with it, then the rest. Expressions found only by the name of their family (*body idioms* for "body") come last.

Equal matches go by level and frequency. A grammar word counts as A1, after the A1 cards: *donc* comes before *tellement* for "so", and *bien* before *bah* for "well". Only its first meaning, before a semicolon, counts as one. A search that is itself a grammar word puts that one first.

#### Finding phrases and spellings

- A phrase is found as it is said: *casser les pieds à quelqu'un* finds *casser les pieds à qqn*, and *ne jamais* finds *ne… jamais*. An expression typed whole comes before the words in it, also without its article, its reflexive pronoun, or its *à qqn* (`BrowseSearch.names`): *poser un lapin*, *casser la tête* for *se casser la tête*. So does a meaning with a bracket in it, "to give a hand" for "to give (someone) a hand" (`BrowseSearch.phraseMeanings`). These names and meanings are read from every card once (`CardPhrases`), and again only when the text of a card changes. A hyphen and a space are the same (*rendez vous*), and a name typed without its hyphen or apostrophe is found by its letters when nothing is written that way (*aujourdhui*, `BrowseSearch.letters`). "Far-fetched" lists *tiré par les cheveux* before *far*.
- One or two letters are found only where a word starts: *a* isn't found in *chat*.
- In an English phrase, its small words aren't read as French: "a cup of tea" doesn't list *avoir*, nor "I'm hungry" *me*. An everyday English word such as "of", "the", or "I" tells that the phrase is English (`WordLookup`).
- A number typed in figures finds its card (`Figures`): *4* finds *quatre* and then *quatrième*, and *2e* or *2nd* finds *deuxième*, *second*, and *deux*. *1000*, *1 000*, and *1,000* are the same. After them come the cards that have the same figures by themselves, so *4* finds neither *49.3* nor "14". A number without a card finds the cards it is made of, *quarante* and *sept* for *47*, and the search says how it is written.
- An apostrophe that was left out is put back when what was typed is no word: *jaime* is *j'aime*, *lhomme* is *l'homme* (`WordMarker.withApostrophes`). A last word that may still be on its way stays as typed: *le mélan* finds *mélange*.
- A word spelled as typed but for its accents gives way to a card whose first meaning is the English that was typed: "hair" finds *poil* before *haïr*, and "have" *avoir* before *hâve*. When an accent was typed, a form with that accent comes first: *porté* finds *porter* before *porte*.
- A C1 or C2 word spelled like everyday English comes after the A1 and A2 words that have it as their first meaning: "house" finds *maison* before *house*, the music. With its article, *la house*, it is French and comes first.
- A verb typed with its pronoun is on the card of the verb alone, which comes before its expressions and synonyms: *se lever* finds *lever* before *se lever du pied gauche* (`BrowseSearch.isReflexiveOf`).
- A card that has all of a phrase in its meanings comes before the cards of its words: *sac de couchage* finds *couchage* before *sac*.
- An American word that British English spells another way in one sense finds both, so "check" finds *chèque* and "practice" *pratiquer* (`EnglishSpelling.otherReading`).
- English is found in another form than the card's: a plural (*wolves*: *loup*, `EnglishPlurals`), a past or an "-ing" form (*went*: *aller*, *gave up*: *abandonner*), "bigger" and "biggest", and a sentence about oneself (*I'm late*: *être en retard*, *I'm working*: *travailler*, *I can*: *pouvoir*). `EnglishInflections` has the regular endings as rules and the irregular verbs in a table. What it gives is compared with whole meanings only, because a rule also makes words that don't exist.
- A whole English sentence leads to the French for it, in other words too: "what is your name" finds "What's your name?", and "how much does it cost" finds "How much is it?". `EnglishSayings.SAME` has those pairs. Commas and a "please" at the end make no difference. A card whose meaning is written as typed comes before one that says it in other words. A few everyday sentences have no card, but stand as an example on a word's page. The search then shows the sentence itself, with the word under it: "I'm thirsty" gives « j'ai soif », on the page of *soif* (`EnglishSayings.SAID`). `EnglishInflectionsTest` checks that each page still has its sentence.
- A card is also found by the other English answers it takes (`Entry.accept`), after the cards that show that meaning: "blow dryer" finds *sèche-cheveux*. Only whole answers count. An English word may be typed together, apart, or with a hyphen: "hair dryer", "co-worker". The plural of an answer is found too, after the cards that show the word: "flashcards" finds *fiche*. `EnglishAnswers` is read from the cards once, after the page opens. A search made before that is made again.
- The search field turns off autocorrection on Android and iOS, so a French word isn't corrected into an English one.

#### Strict accents

Search ignores accents unless **Strict accents in search** is on (`Settings.strictAccentsSearch`, key `strict_accents_search`, off by default). It is a switch at the end of the filter sheet, under **Search**, and in Settings, General, and a chip under the search field while it is on. As a setting, it stays on through Clear all.

The search texts stored with the entries have no accents. So `SearchTexts.accented` reads every entry once, splitting the work across the cores, and keeps the texts with accents until the cards change or the setting goes off. For the learner's own cards, the only ones edited in the app, it also keeps the stored text from that read, so a card edited since is searched by its term and meaning until the texts are read again. Meanwhile the list with nothing typed still shows, and a search waits with the loading bar.

`WordMarker.lookup` then keeps only the matches that leave no accent out, so *ete* finds neither *été* nor *être*. *Œ* still matches *oe* (*oeufs* finds *œuf*), and the 1990 reform's spellings are still found (*boites* for *boîte*), as with **Strict accents** for typed answers.

#### Unlisted words and explicit meanings

- A word that is vulgar in itself is found only when searched for in full, by its own name or its English. No unlisted word is found by a synonym or a tag, but a lesson's sentence is. Nor is one found by leaving out an accent when an ordinary word is written as typed: *monte* finds *monter* and not the crude *monté*, while *batard* finds *bâtard*. The ordinary words inside a phrase don't count: *faire ses delices de* finds *faire ses délices de*.
- While **Show explicit meanings** is on (`Settings.showExplicit`, key `show_explicit_meanings`, off by default), a few letters of an explicit meaning find its card (`SearchTexts.explicit`). A row found only by such a meaning shows it after the first one. An ordinary word that is unlisted because of its other meaning (*baiser*) is then found by a few letters too.

### Search

Code: `ui/search`, `core/search`.

One search for the whole app (`SearchScreen`). It opens from Learn, Browse, the sidebar, and Ctrl K.

- Words come from the word list's own search (`searchWords`), so both find the same ones in the same order. Words and expressions are two groups, the one with the best match first, each with a link to the rest in the word list.
- A group shows its first five, or ten when it is the only one. When a link would hide only one or two rows, they are shown instead (`shownAtFirst`).
- `ContentSearch` finds what ships with the app: grammar points, lessons, practice, topics, situations, texts, and pages such as Settings. It goes by names in both languages (`NameSearch`), a text by its author too, a topic by its summary (*pharmacy* finds Health and medicine), a situation by the line under it (*walk into a shop* finds Saying hello), and a lesson or a common mistake by the names of its grammar point. One or two letters find only words and grammar. The points come first when the search is the name of one and the closest card only mentions it or is the word for it (« subjonctif », by its tag `grammar`).
- `SituationSearch` looks for a situation by its name first and then by its line, in English or French. Every telling word typed has to be in the name and line of one language, in any order. English words match in their other forms and spellings, and a French infinitive matches the « vous » form the lines use. Words that say little alone, such as *want* or « chose », are passed over, together with everyday ones such as *friend*, so looking up a word doesn't bring situations that only happen to have it.
- `SearchPlace` lists the pages and trainers it can find, with their other names. `PlaceLook` gives each an icon, a title, and what it opens, and `PlaceLookTest` checks that every one has a page. The folders of Settings are among them, found by what is in them (*backup*, *dark mode*), and open in Settings. They come after the other pages, and don't shorten the list of words as another group does (`SearchPlace.inSettings`).
- The learner's own texts are found by their titles, and their notes by any word in the title or text, with or without accents (`NoteSearch`).
- A group with no result isn't shown. When nothing is found at all, the page lists up to three words that are a slip away from what was typed, or two from eight letters on, and offers to make the text the learner's own card. The nearest come first, by their French or their first meaning (`NearSpelling`): "bonjur" gives *bonjour*, and "tommorow" *demain*. The word list does the same, unless a filter may be what left the word out. An unlisted word is never among them.

### History

Code: `ui/lookedup`, `LookUps` in `data`.

The words whose page or sheet was opened lately are listed on a page of their own, **History** (`LookedUpRoute`), by day, the last one first and each once. The latest five, or all of up to seven, also show in the search before anything is typed, with a link to the page when it has more. The page is reached from there, from Browse, and by its name in the search.

- A look-up is a word opened from a list, a search, a text, or a link. `RouteScreen` records the word pages its `Navigator` opens, `WordPane` those opened beside a list, and `WordSheetHost` the sheets. Nothing else counts: not a card seen in a session, going back to a page, a new card just saved, a word passed with the arrow keys, or a word opened again from this list. A tapped name or a word OuiLearn doesn't have leads nowhere, so it isn't kept.
- **Keep the history of looked-up words** is in Settings under General and at the top of the page (`Settings.lookUpsKept`): for one week (the default), until cleared, or not at all. Keeping none deletes the list, and a week drops what is older.
- `LookUps` takes out old words at every start, change, and choice, and each minute the app is open. A word dated in the future, or before the app existed, gets the current time, so its week starts then. While the clock itself has lost the date, nothing goes.
- Each word can be added to the cards or removed, and the bin clears the list. Removing and clearing both offer **Undo** and ask nothing first.
- A word that only a text's glossary explains has no page, so it opens its sheet. Once it is a card of the learner's own, both are one line.
- Explicit meanings never show in the list, whatever the setting for them says. An unlisted word, such as a swear word, is on the list's own page, but the search shows it among the latest five only once it is one of the learner's cards.
- Deleting a card of the learner's own takes it off the list, and **Undo** puts both back. Taking back a list of words takes off the cards it had made. `AppData` drops words whose card is gone in any other way, at each start and after a restore.
- On a large window, a learner without words yet has no way to it among the tiles of Browse, which fill whole rows. The search leads to it.

### Routine

Code: `core/routine`, `data/RoutineTracker`, `data/Routines`, `ui/routine`.

`Routine` (kept in `Settings.routine` as JSON) holds the days of the week, up to 12 steps, and up to four long-term goals, and can have a name. A step (`RoutineItem`) is one of these kinds, with a target: reviews, new words, Le or la, conjugation, small words, which tense, each phrase trainer, lessons, texts, texts about culture, What would you say?, and Common mistakes. A text about culture counts for the step for texts too. It can be narrower than its kind: a tense for Conjugation, a group for Small words or Which tense?, or the topic, lesson, or text it names (`of`) for the kinds `Topic`, `NamedLesson`, and `NamedText`. Reviews and new words are the same numbers as the daily goal and new cards per day, so there is one setting for each.

#### Days

- Each step that repeats has its days. A step on all the days of the routine follows `Routine.days`, and only one with fewer keeps its own (`RoutineItem.days`). `Routine.days` is always every day with a step on it, since that is all that 1.2.0 reads. A day without a step is a rest day, and so is every day of a routine without any step.
- A named lesson or text can have a first day. `RoutineItem.days` holds the day of the week, and `from` the date it stands for. It isn't asked for before that date, on any page or in a reminder. From then on it is asked for on that day of each week until it is done, even when nothing else falls on it. A saved routine keeps the date (`RoutineItem.resumedOn`).
- A message carries both while the date is still to come (`Routine.sentOn`), so “From Monday” sent on a Friday is the Monday the sender means. Once that Monday has passed, the lesson is asked for at once. Without a date, the day is worked out when the routine is used (`RoutineItem.acceptedOn`): one that has passed that week means at once, and on a Sunday the days are those of the week to come.
- A named lesson is done once it is passed or marked as done, and a named text once it is marked as read. It keeps its place in the list until the end of that day, then leaves it. The day and the streak never wait for one, since it can take days. A routine of only named steps has no routine days, so none can be missed, and it is finished when all of them are done (`RoutineStatus.finished`). **Carry on with the rest** then takes them out, and the message that follows has **Undo**.
- A lesson or text that was done before the step was added has `RoutineItem.again`. It is done once it has been done again, and `RoutineTracker` then takes the mark off.

#### Where it shows

- A card on Progress and one on Today show the routine, and both open its page, as the **Routine** row in Settings does.
- `routineState` (`ui/today/RoutinePanel.kt`) decides what the card on Today says. Reviews and new words are no steps there, as the study panel covers them. It lists up to three of today's steps, those still to do first. Where Today is at least 900 dp wide without the tabs, the routine is a third card beside **Study** and **Next for you**. It then has the week as on Progress (`RoutineWeek`, from `StatsRepository.daysStudied`) if that fits in the height of the cards, and a line for the steps that aren't listed. Each step has its kind and title in one text there (`StepLine`), of up to two lines. With a mouse, which needs lower rows than a finger, four are listed, and three or four of them take one line each. The button to start is in **Next for you**. With them all done it says how many and the routine's streak. On a day without steps it names the next one (`nextStep`), and once every named lesson and text is done it offers to change the routine.
- The card also says which week of a routine in weeks is in use and what it is about, where it lists steps. A week that has started has a row of its own with **Use week 4** (`StartedWeek`, `NewWeek`), and one step fewer is listed then. As one of three cards it leaves that to **Next for you** (`TodaySteps.offering`), which has the old week's step under **Something else**. After something else was picked there, or while the app asks something, the row is in the routine's card. When **My routines** has no room for the routine in use, the button opens the routine page, which says so. Once seven days of the last week have passed, also when it is a week off, the line says that it is over (`Course.isOver`).
- On a phone, an upright tablet, and a window with two columns, **Next for you** gives its place to the steps while any are left, unless it holds an offer or a question. The card then takes one line, or lists the steps under it where the page has two columns.
- The routine page (`RoutineScreen`) lists the steps, the goals, and the reminder. A step has a page of its own (`RoutineStepScreen`) with what it is about, how much of it, its days, and what counts. On a wide page the step opens beside the routine instead, in the place of the message to share. Esc closes it there (`ClosesSide`), while Back on Android leaves the page, as it does with no step open. **Add a step** (`AddStepScreen`) lists what can be added and leaves out what is in the routine already. A step chosen there opens on a page like its own (`NewStepPage`), with the usual amount and every day of the routine, and is added with **Save**. With several routines in use, a line at its top says which one it goes into. Until then nothing changes, the daily goal and the new cards a day included, and Back returns to the list. What was chosen is kept through a fold, a turn, a look at the lesson, and Android closing the app. In a window on a computer, the lesson or text can be opened only once the step is saved, since another page closes the window. A step that is in the routine already has no **Save**: each change to it counts at once. For a lesson or a text it searches with `NameSearch`, over the titles in both languages, the grammar points, the authors, and the kinds. **Paste a routine** is there too, first while the routine is only flashcards and last after that, but not for a week of a routine in weeks. A goal taken out can be put back from the message that follows, with the number it had (`removeGoal`).
- The page of a step that names a lesson or a text opens it. A lesson opened from there isn't started, so **Today** doesn't take it for an unfinished one.
- **My routines** (`RoutinesScreen`) has the routine in use, up to 20 saved ones, and those that come with the app for the learner's level: [the plan for the first two weeks](#the-first-two-weeks) until it is kept, and four named by what they hold (`ReadyMade`). A tap shows a routine before anything changes. A saved one can be renamed or deleted, and a deleted one put back. With 20 saved, another can't be used or saved until one is deleted, so none is ever dropped.
- `Routines` changes from one routine to another in one save. Only the name, steps, and days change. The goals, the reminder, the daily goal, new cards a day, and the days already done stay. The routine that was in use goes to `Settings.savedRoutines`, in the place of the one that is used if that was there, and the change can be undone from the message that follows it. What was done to the other routines in the meantime stays (`takingBack`).

#### Several at once

Up to five routines can be in use at the same time (`Routine.MAX_IN_USE`). Version 2.3.0 has room for three: it keeps the others as saved ones, and nothing is lost. The first is `Settings.routine`, and the others are `Settings.besideRoutines`, each with a number (`Routine.beside`) that the links to its page have. The goals, the switches, and the reminder are those of the first and count for all, so `Settings.changing` writes them there whichever routine is open.

- `together` (`core/routine/RoutinesInUse.kt`) makes one routine of them, which Today, Progress, the reminders, and Next for you read. Each step is there once, with the largest amount and every day that any of them gives it. A lesson has its earliest day, and is to be done again if one of them says so.
- `List<RoutineInUse>.status` counts the day. Each routine has its own days and weeks off. The day is done when every routine that asks for something is done, and it is a rest day only when all of them rest. One without steps counts as resting.
- `routineState` says whose each step is (`Whose`), and orders them so that the first ones listed are one of each routine. With four or five in use, the card has as many lines as it takes for one step of each (`Whose.round`). It names the routines under a step (`WhoseLine`), or how many they are where the names have no room, such as **Two of your routines**.
- One offer stands on the card at a time: a week that has started, then a routine saved for later that starts, then one whose last week is over, with **Put away**. When two routines have a new week, the second comes once the first was answered.
- `UseButtons` has the buttons on every page that shows a routine before it is used. **Use it beside …** is the filled one, and **Use it instead of …** is there while one routine is in use. Under them it says how many steps the fullest day would have (`fullestDay`). A learner with only flashcards, or with one routine that is turned off, sees **Use this routine** as before (`Settings.goesBeside`). With five in use, the page says to pause one first, and so does **My routines**.
- A newer week takes the place of the last week of its own course, and a routine sent again takes the place of the one with its name, wherever that stands (`Settings.placeOfCourse`), or of a saved one when none in use has it. A course is in use once at most.
- The routine page has a panel headed **Active routines** with the name of the one shown, and under it a chip for each. With touch they are one row that slides sideways, and the one shown is moved into view. With a mouse or in large text they take the lines they need. A step that another one asks for too says so, since it can be ticked without having been done for this one. **Long-term goals** and the reminder stand under **For all active routines**. The page's menu has **Pause** while there are several.
- Routines without a name are all **Your routine**. While several of them are in use, each has a number on every page, in their order: **Your routine 1**, **Your routine 2** (`numbers` in core, `routineName` in `ui/routine`). The number isn't saved, and one left alone has none.
- **Add** and **Add a step** on Today and Progress lead to the first routine that isn't a week of a course (`Settings.ownRoutine`), where the steps chosen on other pages go too. A week of a course gets them only when nothing else is in use.
- In **My routines**, those in use stand under **Active routines**. Each has a row of one panel, or on a wide page a panel of its own with its steps, up to three beside each other. Its menu has **Put first**, **Pause**, and **Rename**. A week of a routine in weeks goes by the name of the whole, so **Rename** on the routine page names the whole (`renameCourse`). A paused one goes to the saved ones, or stays under its course. The first can be paused too, and the next takes its place. The 20 saved routines include those used beside the first, so pausing always has room.

#### Counting and the routine's streak

- `ActivityProgress` counts each activity per study day (in `activity_counts`), and each tense on its own as well. Reviews and new words come from the database, and so do the words of a topic answered today. Free practice of a topic saves no review, so it adds its words to a count of their own.
- `RoutineTracker` combines them in the app's scope. It records each study day on which the whole routine was done (kept in backups) and announces it once, so `RoutineCelebration` shows confetti over whatever screen is open, unless **Confetti** in Settings is off (`Settings.celebrations`). The routine's own switch (`Routine.confetti`) is only kept for versions before 2.3.0. With a named lesson or text still open it says that one is left. Changing the routine to one whose steps are done already records the day without the confetti.
- The streak counts routine days in a row (`routineStreak`), and rest days don't break it. Each rest day is recorded in `rest_days` as it passes, so a routine changed later leaves the streak alone. `RoutineTracker.catchUpDays` does so at the first look at a study day, for that day and for those since the last look, by the routine in use at that look. A day is a rest day if it began or ended as one, so trying another routine for a moment changes nothing. The first time, it goes back to the first day done and uses the current routine for all of it, as the streak did up to 1.2.0. A routine without steps makes no rest days of that time. A rest day on which the routine was done after all counts.
- The days of a week off are rest days too, when the week has a date and its course is the one in use (`Course.weeksOff`). It lasts until the next week with a date, so one line stands for a holiday of two weeks, or seven days when the week after it has none. Until it ends, Today says that it is a week off, and doing the steps of the week in use adds nothing to the streak.
  - They are recorded like any rest day, so a course that is changed, replaced, or deleted later leaves the streak alone. A week that becomes one off after it has begun is off from that day on.
  - A day on which the routine was done before 2.1.0 still counts.
  - Someone who uses a later week before its date has its steps to do. Those days count when they are done and are rest days when they aren't.
  - The streak of the daily goal goes by the reviews alone, in a week off as on any rest day.
- Reminders name the first three of the day's steps that are left, each by its lesson, text, topic, or tense if it has one (`nameOf`), and say how many more there are. With several routines in use, the next step of each comes before a second one of any (`inTurn`), as on Today. If the learner asks, they stay quiet on rest days, and otherwise go by the cards then. A routine of only named steps reminds on the routine's days until they are done, and then the reminders go by the cards, as they do for a routine without steps.

#### Sharing a routine

- `RoutineCode` writes the name, days, steps, and the dates that lessons and texts wait for as letters and digits with a checksum: `OuiLearn-routine:1:…:end`. Goals, reminders, progress, the daily goal, and new cards a day are never in it. The number is the form of the code. A later form reads as `SharedRoutine.Newer`, a code with a part missing as `Damaged`, and steps of a kind this version doesn't know are counted and left out.
- The letters for the kinds of step and the order of the fields never change, since messages stay in people's chats. `RoutineCodeTest` pins a whole code.
- **Share this routine** puts the code at the end of a message that anyone can read. A phone opens its share menu (`rememberShareText`), and a computer copies the message. Above the code are a link to INSTALL.md, and the version that the newest of its steps needs, if one needs more than routines do (`RoutineStep.since`).
- `RoutineGetScreen` reads a pasted message and shows the routine before anything changes. The learner can use it, save it for later, or add its steps to their own, as many as there is room for. Lessons and texts they have done before are marked, and they choose whether to do them again. A pasted routine with the name of the one in use takes its place, and the old one isn't saved (`Routines.use` with `replaces`). When none in use has the name, a saved one gives its place instead (`older`). The page says so, **Keep both** saves it after all, and Undo brings it back.
- The learner's own texts that a routine names follow the code in the same message, in the order of their steps, and the page says so before it is sent. A step whose text was deleted is left out. A message of more than 100,000 characters can't be sent, since other apps cut or refuse one.
- `OwnTexts.arriving` gives each step its text when the message comes in. A text the learner has already is used as it is, and one that is missing or incomplete leaves its step out and is counted on the page. New ones are added when the routine is used, saved, or added to theirs, and Undo takes them out again.
- On Android, a message shared or selected in another app opens at once, a text on its own page and a routine here (`Launch.Received`). If Android closes the app while a very long one is open, only the routine's code comes back, and the page then says that the texts are missing.

#### Routines in weeks

Code: `core/routine/Course.kt`, `core/routine/CourseWeeks.kt`, `core/routine/CourseForm.kt`, `data/Courses.kt`, `ui/routine/CourseScreen.kt`, `ui/routine/MovingWeeks.kt`, `ui/routine/StartDate.kt`, `ui/routine/CourseGet.kt`.

A `Course` has a name and up to 40 weeks. Each `CourseWeek` has a number, up to 12 steps, and maybe the day it starts on, which is a Monday in every message, and what it is about. A week without steps is a week off. The code says course, and the app always says routine.

Using a week:

- **Use week 3** makes that week the routine in use like any other, with the ID of its course and its number (`Routine.course`, `Routine.week`). A week off can't be used, so the routine stays as it was, and [its days are rest days](#counting-and-the-routines-streak).
- The next week takes the place of the one in use, which isn't added to the 20 saved routines, since its course still has it. Only a week the learner changed on the routine page is saved, and only the last such week of each course (`Settings.usingRoutine`). A saved week that gets a name of its own counts as any saved routine from then on.
- `Course.next` picks the week that the pages offer. With dates it is the week of today, or else the next to come, and a Sunday counts with the week after it. Without dates, or after the last one, it is the week after the one in use.
- A week can be used long before it starts. A lesson or text of it waits for its day up to a year ahead (`RoutineItem.waits`), and until the first day the routine card on Today says when that is (`notBegun`). In a routine without weeks, a date more than a week ahead comes from a clock that was wrong and is passed over.
- The week never changes by itself. When one with a date has started and an earlier one is in use (`Course.started`), the routine card on Today says so and the routine page offers the new week. Without dates, it offers the next once the lessons and texts of this one are done.
- A course stands first under **Saved** in **My routines** and opens on its weeks (`CourseScreen`). On a wide page a week opens beside the others, and a step of it beside the week from 1,120 dp. Until then the step has a page of its own. The steps of a week are added and changed on the same pages as those of a routine. Changing the week in use changes the routine as well, unless the learner had changed that. A week before the one in use says how many of its lessons and texts are still to finish (`Course.unfinished`). **In use** and **This week** stand beside a week's date, or under it in every week when one of them would leave the date too little room.

Changing the weeks:

- **Add a week** under the list adds one without steps at the end. **Edit** turns the rows into ones that can be dragged by their handle, or anywhere on them with a mouse, and each opens a menu: **Move week 3 earlier**, **Move week 3 later**, **Add a week after this one**, **Duplicate this week**, and **Remove this week**. A screen reader has the same five as actions of the row. A move is saved in two steps, the weeks and then the week in use, and the page shows the result once both are there. **Done** or Back ends it. The last two are also in the menu of a week's own page.
- `Course.adding`, `Course.moving`, and `Course.removing` say what becomes of the numbers and the dates. A week with steps takes the number and the date of the place it goes to. A week off with a date keeps both, and the others go around it. Without dates, a week off moves like any other.
- A week that is over by its date leaves its place empty when it is removed, since the weeks after it have their time already. The only week can't be removed, and a routine can't go past 40.
- The learner goes on with the week they use, under its new number, and nothing in it changes (`Courses.rearrange`). Only a week used before it starts has its lessons and texts wait for its new days. When that week is removed, it stays in use as a routine of its own, as after **Delete**.
- `StartRow` says when the routine starts, started, or ended (`startText`), and what that means for someone who begins today. On the routine's own page it opens `StartSheet` (an `AppSheet`), with the Mondays of a month and **No dates**. It opens on the month of that start until the routine is over, and on this month after that. `Course.startingOn` moves every week by as much, weeks off too. A routine without dates gets a week of the calendar for each number.
- A routine that was saved for later is offered on Today once it starts (`startsNow`, `RoutineStarts` in `ui/today/RoutinePanel.kt`), in the routine card, until its last week is over. A new week of the routine in use comes first. **Use week 1** uses the week of that day, and **Not now** leaves the routine in **My routines**. Either answer is kept as `start:<id>@<day>` in `Settings.declinedOffers`, so another start is offered again. A routine used before it started isn't offered, nor is one that had started when it was saved, because the page asked then. One saved in a week off couldn't be used, so it is offered when the next week begins.
- `DatesChoice` is on the page of a routine that arrives when there is more than one way to date it. Someone who doesn't have it and gets it after its first week can keep its dates or have its first week start now (`isUnderWay`). Someone whose own copy has other dates can keep those (`datesKeptIn`), also when only one week of it comes. The dates it came with are chosen at first.
- A newer copy leaves a learner who has gone ahead in the week they are in (`nextFor`), unless it starts after the one they have ends, as when a course is taught again.
- `Course.ofClass` says that the dates are those of a class. The teacher sets it under the start date. The routine then says so, and `StartSheet` warns whoever changes them. Dates that a learner chooses instead when the routine arrives aren't those of the class. Nothing is locked.
- The week in use goes along with a new start (`Courses.start`): its lessons and texts wait for their new days, and those that are done stay done. A routine the learner had changed stays as it is.
- Every change is saved at once and has **Undo**, which keeps what was changed inside the weeks since then (`ChangedWeeks.undone`).

Reading a message:

- `CourseForm` reads and writes the lines of a message, from `OuiLearn-routine:2:` to `:end`. [COURSE-ROUTINES.md](COURSE-ROUTINES.md) explains the lines and lists every name they can have. `tools/build_course_routines.py` writes that page from the content (see [CONTENT.md](CONTENT.md#course-routinesmd)).
- Lines that an email broke in two are joined. Text around the message is ignored, and so are the signs of a list, a table, or bold text. Days and `week` can be in French too.
- What can't be read is an error with its line, never a guess: a line that starts something other than a numbered week, such as `Weeks 3-4 |` (with the steps under it left out, so they never land in the week above), a step that lost its strokes, a word the step has no place for, a second name or number in a step, and a title that could be either of two of the learner's texts. A second routine in the same message is named as not read.
- Steps written under `:end` are read too, and it is an error if no other `:end` follows them. In a list there, only those that the routine doesn't have yet, or that stand under a new week, are read, since an assistant lists what it wasn't sure of in the same way.
- For an unknown name, `RoutineNames.close` finds up to three that come near it, by a slip in the letters, by the title written after it, or by the words in it.
- `from Thu | my text | Une fin de semaine à Québec` names a text of the learner's own by its title. The app looks for the title in the message first, then in Reading, where the newest text with that title counts. **Share this routine** puts those texts under the routine. If two of them have the same title, the second gets a number.
- `RoutineGetScreen` shows `PastedErrors` first when a line can't be used, and then the weeks without those lines. A wide window has the message itself beside them, with its lines numbered, to correct and check again.
- Nothing is saved until the learner uses a week, saves the routine for later, or opens a week to change it. If they have one with the same name, the weeks in the message replace those with the same numbers, and the others stay. They can keep both instead. A message that corrects a week they already have offers to use it only when it is that week's turn. Otherwise it is saved, and the week in use goes on.
- A lesson or text that the week asks for once more, and that the learner has redone, stays done when a corrected copy of that week arrives. It is asked for again when the routine starts anew after its last week.
- **Share this routine** ends its message with how many weeks there are. A message that has them all takes the whole routine's place, and the page says how many weeks go. **Share this week** and what an assistant writes have no such line, so they never remove a week.
- With dates, a number is a week of the calendar, so the learner stays in the week with their number. Without dates, the app finds the week in use by its subject and steps, in case a week was added before it (`Course.numbersIn`).

#### The first two weeks

Code: `core/routine/FirstWeeks.kt`, `data/FirstWeeksOffer.kt`, `ui/routine/FirstWeeksScreen.kt`.

`FirstWeeks` makes a `Course` of two weeks for the learner on the day it is shown. The cards are on every day, and one day of the first week has nothing else. The others add one thing each, and two days in a row never add the same:

| Level | First week | Second week | Practice |
| --- | --- | --- | --- |
| A1 | 3 lessons, 1 text, 2 days of practice | 3 lessons, 2 texts, 2 days of practice | Le or la, then Expressions, or the present in Conjugation if its lesson is done or in the first week |
| A2 | the same | the same | Conjugation, then Small words |
| B1 | the same | the same | Conjugation, then Expressions |
| B2 | 2 lessons, 2 texts, 2 days of practice | 2 lessons, 3 texts, 2 days of practice | Expressions, then Linking words |
| C1 and C2 | as at B2 | as at B2 | Constructions, then Linking words |

- The lessons are those that **Next for you** would suggest one after the other (`NextStep.lesson`), and the texts are short ones that suit the learner's region. The last text of each week is about culture while there is one at the level, which is up to B2. At A1 only the second week has one, since the first keeps to a very short text. What is done already is left out. With fewer left than there are days for them, those days have only the cards.
- A week runs from the day of the week that the plan starts on (`CourseWeek.toUse`). A lesson or text is asked for from its day until it is done. A message can only name Mondays, so a plan that starts on another day is shared without its dates, and with its lessons in order from Monday on (`CourseWeek.toSend`). Whoever gets it would otherwise begin with one from the middle.
- `FirstWeeksScreen` shows both weeks with every step. **Start today** keeps the plan in **My routines** and uses its first week. Someone who has a routine with steps chooses between using it beside that one and instead of it. Today announces the second when it starts, like any week with a date.
- **My routines** lists the plan until the learner has it, and again once they are at a level that nothing in their plan belongs to (`offersPlan` in `RoutinesScreen`). The new plan takes the place of the old one.
- `FirstWeeksQuestion` asks about it over Today, once. `FirstWeeksOffer` says when: from the third study day to the tenth, in the first 21 days, with the day's cards done and fewer than ten lessons and texts, and only while the routine is the one everyone starts with, with none saved. The tour, the page about what has moved, the offer of backups, anything shared with the app, and a question under **Next for you** come first, and the plan then waits until the learner opens Today again. Any answer is kept as `first-weeks` in `Settings.declinedOffers`, and so is opening the page.

### Streak

Code: `StatsRepository`, `RoutineTracker`, `ActivityProgress`.

A day counts for the streak when the reviews of that study day reached the daily goal as it was that day.

- `RoutineTracker` records today in `goal_days` as soon as the reviews reach the goal. It takes the day off again if an undone review takes today back below the goal it was met at. A goal raised afterwards leaves it met.
- A trip west, or a later hour for a new day, can give the morning's reviews to the day before. The day stays met. A trip east can give last night's reviews to the new day, which is then met at once. Going back takes it off again, unless the learner has answered a card since the trip. `RoutineTracker` knows this until the app is closed, and leaves a day met that it finds met on opening.
- At the start of each study day, and after a restore, `RoutineTracker.catchUpDays` goes through the days since the last check (`goal_checked` in `activity_counts`), with the goal as it is then. The first time, that is the whole review history. Checked days are never worked out again, so raising or lowering the goal leaves the past alone.
- A last check later than yesterday goes back to yesterday, so today's reviews count. That happens with a clock that was ahead, or a backup from such a device. Recorded days stay, those after today included, since a clock that is behind now looks the same as one that was ahead.
- `StatsRepository` takes the recorded days, and counts the days after the last check, today included, from the reviews. The best streak leaves out days after today.

### Progress

Code: `ui/stats`.

The words known come first. What isn't about the next step is on pages of its own, a tap away.

- The first panel (`KnownPanel`) has the words known, the change in seven days, and the words being learned, with a bar for each level the learner has begun. The paler part after the known words is `LevelProgress.learning` and `unsure`. The number and the levels open the word list on those words (`WordsRoute`). Three or more finished levels fold into one line, and the words marked **I know it** are counted apart. **What counts as known?** opens the rule in four lines. While the learner's own level is finished and there is one to move up to, a line says so with a button to it.
- **Still slipping** has the words answered Again at least twice in the last 30 days (`ReviewDao.observeHardWords`), leaving out ignored words and those of a region the learner doesn't study. **Practise these** opens free practice with them (`StudyRoute.words`, `StudyRepository.practiceWords`), so no review is saved and the schedule stays as it is. They come shuffled, each in the direction forgotten most, and a word not started yet in the direction it would be met in.
- **Your routine**, or the name the routine has, comes second. With several in use, it is headed **Active routines**. It stands at the top of the second column on a wide window. While it is only flashcards, it has a link to add a step, and for someone with fewer than 30 study days in all (`Overview.isNew`) one to [the plan for the first two weeks](#the-first-two-weeks). It has the days of this week, the streak, up to six of today's steps with how far each one is, and the long-term goals. When there are more than six steps, four of them show, those still to do first, and a link to the routine page says how many are left out.
- The week (`WeekRow`) has no dates, since a number in a circle reads as a count of the day's reviews. A tick is a day that is done, a tint with a thin ring one with something done (**Studied**, said under the week when there is one), a dash one that went by, a dot a day of rest, and a pale ring a day to come or one before the first review. Today has a strong ring and its name in bold.
- A step (`StepMark`, here and on Today) has a rounded square, filled with a tick once it is done and empty before that. The count in its row says how far it is.
- While the routine is flashcards every day or has no steps (`RoutineToday.followsGoal`), its week and streak are those of the daily goal, so Progress never shows two streaks that mean the same. With any other step, with rest days, or while a streak from a time with rest days is the longer one, the card shows the routine's own streak, and the row **Calendar and reviews** says how many days in a row the goal was met.
- **Show my routine** on the routine page (`Routine.enabled`) takes the card away, here and on Today. **This week** then has its place on Progress, with the days the goal was met and the goal's streak, and a row at the end offers to set up a routine.
- `ProgressPartRoute` opens one of two pages (`ProgressPart`): the study calendar with the charts, and the lessons and texts with stars and points. A wide layout has the calendar, the last 30 days, and the lessons of each level on the page as well.
- **Next 14 days** goes by the rules of a session (`Forecast`), so today's bar is the number of reviews on Today. A word comes once a day however many of its cards are due, and the reviews past the daily maximum, or past a day's part while they are spread after a break, stand on the days after.
- The calendar goes back to the month of the first review, and to the four before this one (`StatsRepository.CALENDAR_MONTHS`) for a newer learner. It has weeks that start on the locale's first day. Under it, the day that was pressed has its date, its reviews, and whether its goal was reached. Each day is shaded as studied or as goal met, by the goal it had then (`Overview.goalDays`).

### Sharing progress

Code: `ui/share`, `data/SharedProgress.kt`, `ui/platform/Pictures.kt`.

The button at the top of Progress makes a picture of what the learner did in a week, a month, a year, or so far. The picture has no level, score, streak, goal, time, or missed word on it, and no name, since it isn't meant for judging anyone. The app never suggests sharing, and keeps no record of it.

- `ShareRepository.history` reads what there is, and `ProgressHistory.periods` gives the times with something in them, which the arrows go through. The page opens on the last week that is over, or on this one if there is none before it. Lessons and texts done before 2.0.0 have no date, so they count only in **So far**.
- `SharedWords` chooses up to five new words, nouns and verbs mixed. It leaves out expressions, words over 14 characters with their article, slang, crude words, words with a notice about their explicit meaning, and the learner's own cards. A tap on a word offers others from that time, up to 400 of the deck's (`SharedWords.POOL`) and all of the learner's own. The choice is random but stays the same for as long as the period's words do.
- Words of the topics Health, Law, Politics, In the news, Countries and nationalities, and Places in France and Québec wait until there are no others. So do words elsewhere whose first meaning is violence, death, drugs, sex, or an insult, such as « tuer » (`HEAVY_MEANING`), and nouns that keep a singular title though their first meaning belongs to the plural, such as « donnée » (`SharedWord.spare`).
- With fewer than five new words, the cards show known words reviewed in that time. The picture leads with the number of all the words known only while that time is under way, since the app doesn't know how many there were at the end of an earlier one.
- `SharePicture` draws 1080 by 1350 pixels, in the light version of the learner's colour set. The text size and the theme of the app don't change it. **The same in words** has its text to copy, which a screen reader reads for the picture.
- `PictureSharing` opens the share sheet on a phone or a tablet, with the words of the picture as the message. A computer copies the picture. Every platform can save it as a PNG, which carries nothing but the picture.

#### The picture of one routine

Code: `ui/share/ShareCourseProgress.kt`, `ui/share/CourseShareViewModel.kt`, `core/routine/CourseDone.kt`.

A [routine in weeks](#routines-in-weeks) has a picture of its own, for the whole of it or for one week. **Share my progress** stands over its weeks once one is in use or something in it is done, unless the routine has no lesson, text, or topic. A week with a lesson or a text done has **Share my progress in week 3** under its steps. **Share this routine**, at the top, sends the plan and nothing of this.

- What counts are the routine's own lessons and texts that are done, whenever that was (`Course.done`). One done before the routine began counts, and so does one that two routines ask for, in both. A lesson that is in two weeks counts once in the whole. One to do again in the week in use counts for that week only once it has been, and in a later week not before that week is in use. A text that was deleted is in neither number.
- The words are known ones of the topics it practises, then those that its finished lessons teach. The number of words counts the first kind alone.
- Practice, days, and the streak aren't on it. The app counts them once for everything the learner does, so they say nothing about one routine.
- **So far** names the week in use, whatever the date, or without one how many weeks there are and when they start. It says how many lessons and texts the routine has, unless the learner turns off **Out of how many**.
- **Week** opens on the week in use, or on the one before it that has something while nothing of it is done yet. The arrows go through every week with something in it, also one that was done ahead. A week names up to three lessons and texts, counts more than that, and never says how many are left. A week off has no picture, and nor does one for an exam or a review that has no lesson, text, or topic.
- A routine without weeks has no picture of its own, as **Share my progress** on Progress covers it.

## Languages and text

### Interface language

Code: `ui/AppLanguage.kt`.

English, France French, or Québec French.

- The strings are in `ui/src/commonMain/composeResources`: `values/strings.xml`, `values-fr/strings.xml`, and `values-fr-rCA/strings.xml`. The Québec file is generated from the France file by `tools/build_quebec_strings.py`, with only the strings Québec writes differently. Compose takes the rest from `values-fr`, by the default locale.
- The few strings Android shows itself (the app's name, notifications, launcher shortcuts, and the widget) are also needed as Android resources. `tools/build_android_strings.py` copies into `app/src/main/res` every string named as `R.string` or `R.plurals` in the app's code, or as `@string` in its resource files.
- On Android 13+ the choice is stored by the system through `LocaleManager`, and it also appears in the app's system language settings (`res/xml/locales_config.xml`). On older versions it is kept in a small preferences file and applied in `attachBaseContext` of the application and the activity.
- A change of language doesn't restart the screen. The activity handles `locale` configuration changes itself, and the `layoutDirection` and `screenLayout` changes Android sends with them (`android:configChanges`), sets the new default locale, and passes the tag to `InterfaceLanguage` (`ui/components/InterfaceLanguage.kt`). That provides a new `LocalResourceReader`, so every string under it loads again in the new language while the state stays. The desktop window does the same with `Languages.shown`, menu bar and tray included.
- A change of size, a keyboard or a mouse that comes or goes, and a second screen with another density don't restart it either. The manifest names them all in `android:configChanges`, since only Android 17 leaves a page alone by itself when a keyboard is attached.
- Setup and Settings offer the three languages by name, with no Default choice. Following the device (`AppLanguage.System`) shows as the language it gives, or English when the device's language is one the app doesn't have. Picking that language keeps following the device (`AppLanguage.shown` and `AppLanguage.choose`). `AppLanguage.fromTag` takes the same language and country, then the language alone.
- Android 13+ keeps the choice outside the app's data. So the first setup after the data is cleared puts it back to following the device (`LanguageSettings.defaultOnFirstSetup`, marked in that same preferences file). **Reset OuiLearn** does the same with the English spelling.
- Topics and situations carry optional `title_fr`, `summary_fr`, and `prompt_fr` fields, and `frenchUi()` picks them.

[MAINTAINING.md](../MAINTAINING.md#adding-an-interface-language) has the steps for adding a language.

### English spelling

Code: `core/english/EnglishSpelling.kt`, `ui/EnglishChoice.kt`.

US, Canadian, or UK spelling for the English text.

It changes the spelling, not the words: a card still gives both, such as "lorry (UK), truck (US)". *US* covers Canada unless Canada is named, and the setting's help says so.

- `EnglishSpelling` converts English text between the three word by word. It keeps case and leaves French alone: text inside « », and a word right after a French article. `canonical` and `sameAnswer` let `AnswerChecker.checkEnglish`, `ConjugationDrill`, and `BrowseSearch` accept any spelling, and the regional words for one thing (truck, lorry).
- `EnglishChoice` (Default, US, Canada, or UK) sets `Spelling.variant`, which is in the data module so the repositories can read it. The choice is kept in the `app_language` preferences file, so it is known before the first screen.
- Default goes by the phone's own languages, which Android 13 and later keep in `LocaleManager.systemLocales`: the system's resources put the language picked for the app first. It takes an English locale's country. Otherwise it takes Canada when `PhoneCountry.inCanada` sees a Canadian locale or time zone, so a French phone in Québec gets Canadian spelling, and failing that the first locale's country. Pickers offer only US, Canada, and UK, with the one Default resolves to selected (`EnglishChoice.shown`). Reset sets it back to Default.
- `decodeEntry` converts a bundled entry as it is read, but not the learner's own cards. `ContentRepository` converts the English keys of each content file as it loads it (`LESSON_KEYS` and the like). Lists read straight from the database use `EnglishChoice.gloss`. `DeckRepository.spellingChanged` drops what was converted before, and changing the spelling restarts the activity task, so no view model keeps the old one.
- The interface strings in `values` are British. `values-en-rUS` and `values-en-rCA` are generated from them by `EnglishStringsTest`, which fails when they are out of date (run `OUILEARN_WRITE_STRINGS=1 ./gradlew :core:jvmTest --tests '*EnglishStringsTest*'`).
- The strings Android shows itself also get a British `values-en` from `tools/build_android_strings.py`. Without it, Android picks another region's folder over the default `values` for an English phone with no folder for its own region: `values-en-rCA` for English (UK), and `values-en-rUS` for English with no country.
- `AppLanguage.wrap` switches an English interface to `en-US`, `en-CA`, or `en-GB` when a spelling is chosen, in the configuration and in the default locale, which the shared strings follow.

### Punctuation

Code: `core/text/Punctuation.kt`, `ui/components/French.kt`.

Deck text is written in France style, with ' and " typed plainly.

- `fr(text)` re-spaces ? ! : ; and « » for the learner's region as text is shown. France has a narrow no-break space before ? ! ;, and Québec has none. In both, a number keeps its groups of three digits (« 2 500 000 »), the sign after it (« 3,5 % », « 12,50 $ », « 85 M$ »), and a time its h and minutes (« 19 h 30 ») on one line. It also draws the typographic apostrophes and quotation marks: *l'école* becomes *l’école*, and 'like this' becomes ‘like this’.
- French, and text that mixes the two languages (lessons, texts, notes, and titles), go through `fr`. English alone (meanings and translations) goes through `en(text)`, which changes the marks and keeps the « » of any French it quotes on the lines of the words they touch.
- Speech, the Copy action, search, reports, and answer checks read the deck's own text, and so does the editor of a card.
- The *punctuation-spacing* mistake is marked `verbatim`, so its title and examples are shown as written.

## Look, layout, and input

### Appearance

Code: `ui/theme`, `ui/components/Motion.kt`.

- `OuiLearnTheme` applies the colours, pure black, higher contrast, and the app-wide text scale. The colours are the wallpaper's on Android 12 and later when chosen, and otherwise a `Palette`. It also provides `LocalCardFont` for French text and `LocalSwipeGestures`.
- `tools/make_palettes.py` generates the palettes other than Classic into `ui/theme/Palettes.kt`. Each starts from one seed colour and takes Material 3's tone for every colour role. The hue is kept and the colourfulness reduced until it fits on screen. The script checks every text colour against its background at 4.5:1 or more.
- `LocalAccents` (`accentsFor`) holds the colours Material has no role for: the amber of a feminine label, and the yellow of `NotePanel`. Both are stronger in the three warm sets (`WARM_HUES`). `AccentsTest` checks the text on them at 4.5:1 or more in every set, light and dark.
- `panelOutline()` is the outline every panel has with **Higher contrast** on.
- `Tile` and `TileGrid` lay out an icon, a name, and a line in columns, with the names of a row level, and become rows when a name would need a second line. With `nameLines = 2`, as in Topics, a name can take two, and the grid tries slightly smaller text before it gives up on columns.
- `isDark` and `colorScheme` are plain functions, so `OuiLearnActivity` can paint the window in the theme's background before the first frame and keep it in step. The window's own colour follows the phone's dark mode rather than the app's theme, so without this it would show as a dark flash behind a light app when screens fade through each other.

Anything that animates should check `LocalAnimations`, which is false when animations are off in the app or in Android, and take its length from `animMs`, so the animation speed setting applies. `MaterialTheme` gets a motion scheme (`ouiLearnMotionScheme`) that uses Material's expressive springs, snapped when animations are off, and otherwise with their stiffness divided by the speed squared. Material's own switches, sheets, and indicators then follow both settings too. Whole screens, panels, and section heights use `screenSpring`, which is critically damped. `Motion.kt` holds the shared pieces:

| Piece | What it does |
| --- | --- |
| `rememberEntrance` | Blocks settle in from top to bottom the first time a screen shows, not on every return to a tab. On a page left halfway they go on from where they were, and so do an arrival and a chart |
| `rememberArrival` | The next question or an answer's feedback rises into place |
| `springProgress` | A step progress bar moves on a spring |
| `Unfold` | A section opens from its first line and folds back |
| `ChangingContent` | One page takes another's place, as in Learn or Settings. With animations off, the old one isn't drawn at all |
| `rememberRowMotion` | The rows of a list move to their new places when one folds, comes, or goes |
| `easesHeight` | What stands under a panel that changes height follows it instead of jumping |
| `PassingNote` | A line over a page fades in and out, and keeps its words while it goes |
| `rememberGrowth` | Charts grow in once |

### Buttons and rows

Code: `ui/components/Buttons.kt`, `ui/components/Chevron.kt`.

- Every filled, tonal, and outlined button passes `pressShapes()`, so its corners tighten a step while pressed. The answers to pick in a question are `AnswerChoice`s (`ui/components/QuestionPage.kt`), which blend to the look of a right, wrong, or unpicked answer. `ChoiceChip` is the chip for one choice among several, with its outline and tick.
- A row that opens another page ends in the shared `Chevron`, which nudges towards it while the row is pressed. A clickable `Panel` provides its presses through `LocalRowPresses`, and other rows pass theirs.
- A row that unfolds something ends in `FoldArrow` (`ui/components/PageRow.kt`), which turns over on a spring.
- `ConnectedChoices` is the connected button group for switching what a screen shows: Learn's sections, and the switch between **All**, **Reviews**, and **New** at the top of a study session on a wide screen. The chosen button is a little wider, on a spring, and alone shows its icon.
- Every name in the group is drawn at one size that fits the narrowest a button gets, so no name changes size when chosen. A name keeps that room while the buttons move (`roomFor`), so it never breaks in the middle, and the widths are read as the row is laid out (`SharedWidth`), so no button is built again on the way. A count sits in smaller text under its name. `ConnectedChoicesTest` checks the names keep the button size on a 360 dp phone. Screen readers hear Learn's sections as tabs and the study modes as radio buttons, each with its count.

### Motion and gestures

Code: `ui/OuiLearnNavHost.kt`, `ui/components/Gestures.kt`.

- Opening a screen slides it in from the right over the one before, on `screenSpring`, and Back slides it away to the right. The manifest opts out of Android's predictive back (`android:enableOnBackInvokedCallback="false"`), so the screen leaves once the back gesture is finished, rather than following the finger.
- Tabs, setup steps, the change from setup to Today, tour pages, and Settings folders use `sideStep`, a short slide towards the side the page sits on. It runs on the same `screenSpring`, so a second swipe mid-way picks up from where the page is.
- `SideSteps` does the same for the steps of one page. The step that leaves keeps what it showed (`heldWhile`), takes no presses, and has a lifecycle that is no longer resumed, so Back and the keys are the new step's at once. A window takes the height of its new step on the same spring. `TrainerSteps` is the one of a trainer, under a top bar that stays.
- Setup looks its first word up while the level is being chosen (`SetupViewModel.find`), so the card slides in built. A page whose content comes later fades it in (`OnceThere`), and the word is read aloud once the slide is over.
- `Modifier.sideSwipe` turns a sideways swipe into Next or Previous when the finger lifts. Anything inside that consumes the drag (a sideways list, a slider, text selection) keeps it, and a mostly vertical drag is left to scrolling. A mouse never swipes, since it drags to select text, and the desktop leaves out **Swipe gestures**. `accepts` lets an inner level, such as the Learn tabs or a question that has been answered, take a swipe and pass the rest to the level around it.
- Detail screens are wrapped in `SwipeBack`, which sends a swipe to the right through the back dispatcher, so it behaves exactly like back.

On Android and on a computer, every animation runs by `SteadyTime` (`ui/components/SteadyTime.kt`), which `SteadyClock.kt` in the app and `SkiaLayers.kt` on the desktop put in place of the real time. Building a page takes a few late frames, just as it starts to slide in. By the real time the slide would leap over them, and most of it would never be seen.

- The clock stands still for late frames, for up to half a second, so the page is built before it comes in. Once the slide is on its way, which each page opened starts anew, a late frame counts as an ordinary one of that screen, and the slide goes on from where it was. That holds for the first second a page moves, so until its slide has ended. After eight late frames in a row the clock follows the real time again, so a slow phone doesn't show slow motion.
- At 90 or 120 Hz a frame can be missed without being late enough to wait for, and the slide would go two or three steps at once. The clock learns how long a frame of the screen takes and counts such a frame as one step too. It leaves out 50 milliseconds at most in this way, then such frames count in full.
- A spring cuts its time to whole milliseconds, so at 120 Hz its steps would be 8, 8, and 9 long, and the slide would tremble. The clock counts every ordinary frame as the same whole number of milliseconds: 17 at 60 Hz, 11 at 90, 8 at 120, 6 at 165. The navigation keeps the time of a slide as a rounded fraction, so each step is a microsecond longer, or some would fall just short of their millisecond.
- A computer's screen can run at 50 or 30 Hz, where every frame would look late. After eight frames alike, the clock on the desktop takes them for the screen's own (`SLOWEST_SCREEN`).
- It also stands still while the page is reading what it shows, for up to 0.3 seconds. A page says so with `ComeInWith`. The word lists take longer to read, so they slide in first and show their words once they are in place. **Conjugation** waits for 0.15 seconds, then comes in without the verb of the day, which follows once the page is in place. **Learn** and **Browse** don't wait while the words are being installed, right after setup.
- What a page can do without at first waits for the slide to end: the marks under words, the links to lessons and texts, and any change to what the page came in with. Pages read it with `collectOnceInPlace` instead of `collectAsStateWithLifecycle`. The page of a word, a lesson, or a text that the learner comes back to doesn't wait, so an edited card doesn't slide in with its old text. **Progress** and **Browse** do, since new numbers build a third of the page. `OnceInPlaceTest` checks both.
- A page inside Progress takes its numbers from `StatsRepository.overviewNow`, which has them for as long as another page shows them, so it doesn't count them all again before it opens.
- The navigation composes the page around its content again as a slide starts and as it ends. What `RouteScreen` is given stays the same then, so the page itself is skipped. And each page gets only the state it reads (`TabState`), so opening **Settings** doesn't compose the page being left. `PageLeftAloneTest` checks both.
- The navigation tidies up in the moment after a slide's last frame, and a page opened before that would have no slide of its own. So whatever opens or leaves a page, the tabs and Back included, lets it finish first when the page may only just be in place (`onceSlidIn`). `TapAsASlideEndsTest` checks that.

### Vibration and sounds

Code: `ui/components/Haptics.kt`, `ui/platform/Sounds.kt`, `sound/Sounds.kt` in the app.

- `Haptics` gives every screen the same confirm, reject, and tick effects. Where an Android version lacks one, it uses the nearest older effect. It applies the learner's Vibration setting in one place.
- `Sounds` plays three short CC0 sounds made by `tools/make_sounds.py`: a right answer, a finished lesson or round, and the daily goal. They play at the learner's volume and never on silent or vibrate. They load as soon as they are turned on, and a sound asked for before its file has loaded waits for it instead of being dropped.

### Wide screens

Code: `ui/components/WideLayout.kt`, `ui/Tabs.kt`, `ui/components/Overview.kt`, `ui/components/Fold.kt`, `ui/components/HalfOpen.kt`.

`LocalWideLayout` is true from 600 dp wide (`WIDE_SCREEN_DP`), which takes in a phone turned on its side, while **Wide layout** is on (`Settings.wideLayout`, key `wide_layout`). Every layout below goes by the width, so a tablet and a computer show the same at the same size.

| From | What changes |
| --- | --- |
| 600 dp | The tabs move to a rail at the side. Lessons and Reading become grids of columns at least 300 dp wide |
| 840 dp | A list and the page opened from it stand side by side (the open row stays in view when the window gets lower, `OpenRowStaysInView`), Settings shows its folders beside the open one, and Today, Progress, setup, and a trainer's first page have two columns |
| 900 dp of page | Today has the routine as a third card at the top (`THREE_CARDS`) |
| 940 dp of page | A page that is read has its overview in a panel beside it (`OverviewPageWidth`) |
| 1000 dp of page, and 480 dp high | Browse shows the topics themselves as tiles, in place of the tile that leads to them |
| 1200 dp | The rail becomes the sidebar (`SIDEBAR_SCREEN_DP`) |
| 1280 dp | Progress has three columns |
| 1400 dp | Conjugation shows all its tenses, the phrase trainers eight phrases, and **Le or la?** four columns of endings |
| 1840 dp | A page grows no wider (`LargePageWidth`) and stands in the middle |

#### A phone that folds, half open

While a phone stands half open, a page splits at its fold: what is read goes on one half, and what is pressed on the other. **Follow the fold when half open** (`Settings.followFold`, key `follow_fold`, on by default) turns that off. Only a phone that folds has the switch, under **Settings** → **Appearance**.

| Page | Fold across, as a phone stood on a table | Fold down the middle, as a book |
| --- | --- | --- |
| Study | The question above, the answer and its buttons below | Left and right |
| A typed answer | The field above, the accents and buttons below. With less than 420 dp below the fold the keyboard fills that half, and everything stays above | In Study the card and its field on the left, the accents and buttons on the right. In drills, trainers, and a lesson's questions, the field is on the right too, with its accents and buttons |
| Drills, trainers, and a lesson's questions | The question above, the choices and the feedback below | Left and right |
| The end of a session or a round | How it went and what to look at again above, what to do next below | Left and right |
| A text | The word that was tapped, or the listening controls, below | The text on the left, and its overview, the word, or the controls on the right. With the English on, each paragraph faces its translation |
| A lesson, a situation, a word's page | As on a flat screen | The overview takes the right half |
| Easier words | The word and its meaning above, the four choices below. With large text the choices come first in their half, and the words left and the switch after them | Left and right |
| A list with a page beside it | As on a flat screen | The two meet at the fold |
| Any other page with two columns, such as Browse, Progress, a routine, setup, or a trainer's first page | As on a flat screen | The columns meet at the fold |

- The Android app asks `WindowInfoTracker` for the fold (`hinge` in `PhoneHinge.kt`) and hands it on as `LocalHinge`. On Android 12L it doesn't ask, since that version closes an app that listens when the phone is shut. The pages split only once the phone has stood half open for 400 ms (`HALF_OPEN_MS`), so opening it changes nothing on the way.
- On iPhone Duo each page finds the fold in its own view ([IOS.md](IOS.md#iphone-duo)), and `HalfOpen` keeps the same wait for all of them. A page opened on a phone that already stands splits from the start.
- `LocalFold` is the fold a page splits at. It is null on a flat screen, with the switch off, and where a half has less than 216 dp, times the text size (`Fold.usable`).
- 16 dp on each side of the fold stay empty (`Fold.margin`), or half of what iOS keeps clear around it where that is more.
- A word, or a short meaning, that has its half to itself is 1.25 times as large while it takes no more than a third of that half (`largerInHalf`). Sentences and questions keep their size. At any text size a word gets smaller before it breaks (`keepingWhole`).
- The fold isn't always in the middle of a page, since a rail or an iPhone's bars can stand at one side of it. So `rememberFoldColumns` gives two columns their widths and the gap between them. Without a fold, or where one of them would have less than 216 dp, they get the shares and the gap the page asks for.
- Today, Settings, setup's first card, grids of tiles, and the lists with a fold across them stay as they are.

#### The tabs on a phone

They float at the bottom in `TabPill` (`ui/TabPill.kt`): five icons with their names, and an indicator whose two edges follow on springs of different stiffness.

- `pillSize` finds one size for the names, and keeps 8 dp free at each side of them inside the round highlight. The tabs are equally wide, up to 72 dp, while every name fits. Otherwise each is as wide as its own name needs, as in French on most phones. The names go, and become tooltips, while **Small tabs** is on (`Settings.smallTabs`, key `small_tabs`, off by default) and when they don't fit side by side at 11 sp.
- A tab's page isn't padded for the pill. `TabBox` provides `LocalTabBarClearance`, the pill's reach, and the five pages add it inside what they scroll (`tabPageBottom`), to their scroll cue (`bottomInset`), and to their snackbar.
- `TabBarScroll` hides the pill after a scroll down. It brings it back on a scroll up, or as the end of the page comes into view. The pill goes only while at least 240 dp is left to scroll (`TABS_HIDE_ROOM`), so a page barely longer than the screen, such as Today, keeps it. What sits just above it goes down with it (`Modifier.followsTabs`): the scroll arrow and its fade, and the snackbars. A long read's page controls in Reading follow the same rules.
- The pill slides away in the same way (`tabsAway`) as a page opens over its tab, by the same clock as the page, and comes back with the tab.
- Nothing hides while **Hide tabs while scrolling** is off (`Settings.hideTabsOnScroll`, key `hide_tabs_on_scroll`), TalkBack is on (`screenReaderOn`), or a keyboard is attached.

#### The rail and the sidebar

- The rail goes on the left or the right, as the learner picks under **Side for the tabs** (`Settings.railSide`, key `rail_side`). The side is absolute (`AbsoluteAlignment`, `PaddingValues.Absolute`), so a right-to-left language doesn't swap it. The whole tab and screen area is padded by the horizontal display cutout, so on a phone on its side neither the rail nor the start of a line sits under the front camera.
- The rail slides out when a screen opens from a tab, and back in on return, keeping the tab it came from marked while it goes.
- The `Sidebar` has the tab names with their shortcuts, a button that opens the search with the cursor in its field, and today's progress and streak at the foot. Today has both in its study panel, so the foot is empty there.
- On a screen that isn't one of the five tabs, the sidebar folds to its icons (80 dp, `SIDEBAR_FOLDED`). `screen<T>` pads the screen by that width through `LocalSidebarPadding`, and tab screens are always padded by the open width, so nothing shifts while it moves.
- The tab a page was opened from goes back to that tab's own page. When that drops a card with unsaved changes, its [draft](#drafts) stays. Another tab keeps the page for later, except Browse.
- Browse opens on its own page again after another tab (`TabSwitch`). What was open inside it is dropped as the learner leaves, with its search and filters, and a card, a text, or a list half written there stays as a draft. Its own page starts at the top (`rememberTabVisitScrollState`). Back from a page over it returns to the same place. Turning the phone and Android closing the app both keep the page that was open. On iPhones and iPads the tabs are the system's own, and keep their pages as in other apps there.
- `TabChange` says which two pages a change of tab goes between, since either can be a page inside its tab. So every change takes the short step of the tabs (`tabStep`), and never the slide of a page that opens.
- While **Resize the tabs with the text** is on (`Settings.tabsFollowTextSize`, key `tabs_follow_text_size`, on by default), the rail and the sidebar follow the App text size (`TabsTextSize`). The open sidebar is then up to 1.4 times as wide (`tabsTextScale`), and the five pages are padded by that width. In a computer's window, where the size is a zoom (`PageZoom`), the setting takes the App size out of the tabs again while it is off (`tabsShrink`).

#### Page widths

- Every route goes through `screen<T>` (or `TabBox` for a tab), which wraps it in `PageColumn`. That gives the page at most 840 dp (`ReadableWidth`), or up to 1840 dp for a page of panels, tiles, or rows, which lays them out in more columns. `pageMaxWidth` in `RouteScreen.kt` says which, for iOS too. It returns null for a page that sets its own width.
- Every page uses `PageScaffold` in place of Material's Scaffold. The page takes the whole width, and `PageScaffold` centres the top bar, the content, the bottom bar, and the snackbar at the width in `LocalPageColumn`, so the title starts where the content does.
- The pages that ask one thing at a time centre a column of 640 dp (`FocusWidth`) themselves: study, the Le or la drill, Small words, Which tense?, Conjugation, the phrase trainers, Common mistakes drills, **What would you say?**, and sorting easier words. The end of a round with several missed sentences in two columns is wider (`pairs` in `CentredColumn`).
- `TodayLayout` picks one of four forms: a phone's, one for a phone on its side (two columns from 560 dp, in a window lower than 480 dp), one column of at most 688 dp, and from 840 dp two columns as wide as the page, unless the window is higher than it is wide.
- The search, the word list, Grammar, Situations, Topics, My notes, and Look up show their list at 400 dp and the page opened from it beside it (`ListBesidePage`). Each page shown there gets its own `ViewModelStoreOwner`, cleared when the next one replaces it. Grammar, Situations, and Topics open on their first item. A point of grammar or a note there is at most 1280 dp wide (`BesideListWidth`).
- `FlowColumns` sets parts of different heights in columns as a newspaper does, one column after the other, and ends them about level. A part that is `keptWithNext`, such as a heading, never ends a column.

#### The overview panel

A text, a lesson, a situation, a common mistake, and a word's page wrap themselves in `OverviewFrame`. When there is room, the frame tells the page to leave out of its column what the overview shows. The page gives its text `Modifier.overviewRoom`, and puts it and an `Overview` panel (328 dp) in an `OverviewBox`.

- `OverviewBox` is a traversal group of its own, so a screen reader orders the panel against the text and not against the top bar. It meets the panel where a narrow page has its contents (`traversalIndex`): before the text on a text, a lesson, and a situation, and after it on a word's page and a common mistake (`readFirst = false`). In the code the panel comes after the text, so the page's own list stays the first node that scrolls.
- A lesson and a situation (`paired = true`) get a wider column from 1040 dp of text room, with their phrases and expressions in pairs (`LocalPairedColumns`). Paragraphs keep to a readable width.
- The widths are for the usual text size. `readingScale` (the font scale, never under 1) widens the text's column with the text, and the panel takes up to the same share of what the window has left.
- The panel goes on the rail's side. `OverviewButton`, over it in the top bar, sets it aside for the visit (`LocalOverviewSwitch`), which isn't a setting. The page then keeps what it has at its end on a phone.

#### The corner panel

A page that keeps its column in the middle wraps itself in `CentredOverviewFrame`: the study screen, and through `Centred` in `RouteScreen.kt` the trainers and a lesson's exercises. Its panel stands in the bottom corner at the end of the page (`OverviewSwitch.corner`) once the window leaves room for 240 dp on each side of the column, and is up to 328 dp wide. Sorting easier words and **What would you say?** centre their column and show no panel.

While studying:

- The panel holds the cards left, the switch between all cards, reviews, and new cards, and the daily goal. Its arrow folds it down to the goal. The fold is a stored setting with no row in Settings (`Settings.studyOverviewFolded`, key `study_overview_folded`, off by default, kept in backups). Free practice doesn't count towards the goal, so its panel has no arrow.
- The three numbers are the day's (`TodayProgress`). Cards taken past the day's limits are no longer among those, so the open session's own cards count where there are more of them (`studyModes`). A choice that only has such cards can't be picked, since another session would start without them.
- While the panel is whole, the top bar names the page. Folded, the switch is back under the top bar and the bar counts the cards left. A narrow page has the three choices at the top of the ⋮ menu, and the session's progress and the cards left as its title (`SessionLine`), which leaves the words out where they don't fit.
- The ⇄ button before Undo has the direction of the session's cards (`StudyDirection.kt`), and is tinted while it isn't the one in Settings. Until the first English → French card has come, a line says when they start (`StudyRepository.englishWaits`). The three choices above are hidden meanwhile. On an iPhone its lines are in the ⋯ menu, since the bar has no room for a third button, and the one for English → French says "from tomorrow" meanwhile.
- `Overview(level = …)` raises a panel shorter than the room at the page's foot until its middle is level with the buttons under the card.
- On a page wider than the column, the buttons stand on the page with `FOOT_MARGIN` above and below them instead of on the shaded bar. A phone and a 7-inch tablet held upright keep the bar. On a screen shorter than a tablet's with no room for the panel, such as a phone on its side, the margin is the bar's own 12 dp (`FOOT_MARGIN_SHORT`), so the card keeps its height.

In a round:

- `RoundOverview` is the panel's content: the round's place, a bar where the round has an end, a note, and an action such as **Change setup**. `cornerOverview()` is true while there is room for it. The top bar then has the page's name instead of the round's place.
- `QuestionPage` lays out one question, with `AnswerChoice` for a choice and `TypedAnswer` for a typed one. Once it is answered, `AnswerPanel` stands at the foot, right under the answers in a wide layout, or beside the question on a phone on its side (`lowWindow`), with the verdict, the answer, up to two links (more go in its menu), and Next.

#### Windows over a page

What rises from the bottom of a phone stands in a window over the page on a computer and on a tablet. `AppSheet` (`ui/components/AppSheet.kt`) decides which, with `opensInWindow`, and has the same content either way. Use it for anything to read or choose over a page, rather than `ModalBottomSheet`.

- A window is as high as its content, up to the height of the app's window, and as wide as its `WindowSize`. Its title and ✕ stay in place while the rest scrolls. It fades in and out, or appears at once with animations off. Where one window takes the place of another, the page stays dimmed in between.
- A choice that closes the sheet or window it is made in goes through `LocalCloseSheet`, which makes the change and then closes as ✕ does. A page in a window gets a `WindowNavigator`, so its own buttons fade the window out too. What such a page shows must not change with the choice on its way out (`heldWhile`).
- ✕, Esc, and a click outside close it, and the focus returns to where it was. While something is typed in it (`typed`), a click outside leaves it open. A dialog with fields does the same through `keepsTyped`.
- The explanation of a word in a text stands beside the text (`WordSide`), or under or over the sentence, so that the sentence stays in sight where there is room.
- On a computer, some whole pages also open this way: adding a step, long-term goals, reminders, pasting a routine, sharing a routine, a course, or a text, and the page for a finished level. `OuiLearnNavHost` registers them with `task`, `windowSize` gives their width, and `PageInWindow` draws them. The page under one stays as it was.
- Such a page tells its window about itself with `InWindow`: whether something is typed, and whether it has a step to go back to. A step adds a back arrow, and Esc goes back one step at a time.

#### Scrolling beside a column

On a wide layout, each scroll cue box (`ScrollCueBox`, `LazyScrollCueBox`, `LazyGridScrollCueBox`) tells its page's `PageScaffold` where it is (`PageList`), and the largest one in the column is the page's main list. `PageSides` lays a `scrollable` for that list under the page at each side, so a wheel or a drag there scrolls it. An overview panel passes the wheel on to that list once it has nothing left to scroll itself, and the sidebar to the list that the page keys move (`PageKeysScroll`). The sides carry no semantics.

With a mouse, the main list's `Scrollbar` is drawn at the page's far edge instead of at the list's own, as long as the list ends near the column's end and no corner panel stands there (`HoldsPageCorner`). A list in a dialog or a sheet keeps its own scrollbar. A page that centres its own column reports it through `centredPage`.

#### The size of the pages on a computer

The desktop window draws its pages at a zoom of its own (`PageZoom`, in `ui/theme`), which `OuiLearnTheme` puts into the density. Phones and tablets have none, and there the setting enlarges the text alone.

- A window larger than 1536 × 816 dp has its pages enlarged to fit, in steps of 5% and by 50% at most.
- **App size** multiplies that. It is `Settings.uiTextScale`, the same setting as **App text size** elsewhere, but goes to 175% instead of 140%. A phone that restores a backup with more uses 140%.
- The first start with the zoom lowers a size over 100% that was set before it, so that the letters stay about as large (`DesktopApp.keepTextSize`). `desktop.json` keeps that this was done.
- The zoom leaves the page at least 360 × 500 dp. What it can't take goes to the text, up to 140%.

#### Changing the text size on the page

On a tablet's touch screen (`tabletScreen`: shorter side from 600 dp, no mouse, no screen reader), a pinch changes `Settings.uiTextScale` in the slider's steps (`steppedTextScale`). `Modifier.pinchTextSize` reads two fingers before the page does: one step for each tenth their distance changes by, never for less than twice the touch slop. The Android host and each iOS page use it (`textSizePinch`), and the desktop window does the same from the mouse and the trackpad ([DESKTOP.md](DESKTOP.md#text-size)).

A mouse or a trackpad on any Android device changes it as well (`Modifier.wheelTextSize`): Ctrl and scrolling, one step for each notch of the wheel (`ScrollZoom`, which the desktop window uses too), and a pinch on a trackpad from Android 14 on, which Compose reports as a change of scale. The steps that come while a size is being saved are saved together (`TextSizeSteps`). Settings names Ctrl and scrolling under **App text size** while a keyboard is attached.

`TextSizePopup` shows the setting's name and value over the page after each such change, with − and + buttons. It stays while the pointer or the focus is on it, and goes 1.6 seconds after either leaves.

### Keyboard

Code: `ui/components/Shortcuts.kt`, `ui/components/ShortcutTable.kt`, `ui/components/PageKeys.kt`, `ui/components/ArrowKeys.kt`.

Every shortcut is listed once, in `AppShortcuts`. The root's keys, the desktop menu bar, and the shortcut list on Ctrl / or F1 (`ShortcutSheet.kt`) all read that table, so they can't disagree. [DESKTOP.md](DESKTOP.md#menus-and-keys) has the keys that work everywhere.

- The root of `OuiLearnNavHost` holds the keyboard focus whenever nothing else does. It passes each key to the `KeyHandlers` that screens register with `KeyHandler`, newest first. A text field with the focus keeps the keys it types. Android does nothing with Esc on a page, so `OuiLearnActivity` takes it as Back, except on the first page, where it would close the app. The keys for the search and the five pages are caught at the root before any screen. On a Mac they use Cmd: `commandIsMeta` is true and `commandKey` labels them ⌘.
- Today registers Enter (start the cards). Study registers Space and Enter (show the answer), 1 to 4 (grade), Ctrl Z (undo), and Ctrl T (type the answers or stop, also from the answer's field). The word list registers the up and down arrows beside a word, and also catches them while its search field has the focus. They start from the row with the focus and take it along. From the filters above the words, or from the tabs, the arrows move the focus as on any page.
- `PageKeys.watch` sees every key first. It knows whether a key or the pointer was used last (`byKeys`), and whether Enter, Space, or the T of Ctrl T is still held down (`repeats`). A held key doesn't reach the screens again, so the Enter that checks an answer doesn't also call Next.
- A page left with a key keeps the place of the row or button that had the focus, and gives the focus back when the learner returns (`KeptFocus`, in `GivesFocusBack` at the root). A change of tab starts afresh.
- `ListPane` and `PagePane` (`ui/components/Panes.kt`) are the two sides of `ListBesidePage` and of Settings. F6 crosses between them, Enter on the row that is open goes into its page, and Esc comes back to the row. The up and down arrows go from row to row. The right arrow goes into the page, and the left one comes back to the row.
- An arrow that no screen and no field used goes to `ArrowKeys` at the root, which moves the focus to the next thing in that direction. `ArrowKeysPage` marks the page in front and `arrowTabs` the tabs, and neither lets an arrow out by itself: at the edge of the page the tabs take over at the one that is open, and the opposite arrow goes back to where the page was left. Something taller than the window is scrolled to its end first, and the page scrolls where the next thing is so far away that text between them would go by unseen.
- The first arrow on a page selects what is marked with `arrowsStartHere`, such as **Study** on Today or the first choice of a question. Failing that, it is the open row of a list beside its page, or the first thing in the page's main list. After a click it is what comes next from there. A page that calls `ArrowsScroll` is mainly read, so the up and down arrows scroll it until something has the focus. Dialogs and sheets get their keys apart from the page and have `Modifier.arrowsMove`.
- A click or a tap takes the focus away from what the keys had selected, or Enter would still press it. A field that is being written in keeps it. The next Tab goes on from what was selected. A grade given with a key also ends the selection, so that Space and Enter are the next card's.
- Cards, questions, and the end of a round take each other's place, and a button can come up where another was just pressed. `PageScaffold` leaves out a tap in the same place for the length of a double tap after that (`NewUnderFinger`), so nothing is answered or passed over unseen. Its bar takes every tap, so two quick ones on Undo take back two answers. A page whose parts change in place calls it.
- A button clicked with the mouse gets the focus from Compose, without a frame. The arrows and Shift F10 go on from it, but Space and Enter are offered to the page first, until Tab or an arrow shows a frame, or going back with the keyboard brings one back (`PageKeys.focusGiven`). So Space after a click on Undo shows the answer. A page without a use for them leaves them to the button.
- The screens that ask a question with choices use `AnswerKeys`. While the question is open, 1 to 9 pick a choice. Once it is answered, Enter or Space call Next. A screen with a typed answer clears the focus once the answer is checked, so the text field lets Enter through.
- `ShortcutHint`, `ChoiceKeyHint`, and `NextKeyHint` show a key next to or on its button only while a keyboard is attached (`hasHardwareKeyboard()`, always true on the desktop).
- Page Up, Page Down, Home, and End go to the root after the screens. Every scroll cue box registers its list with `PageKeys`, and the root moves one of them, as a browser does: the one the keyboard focus went into or the last click or tap landed in, whichever came later, else the largest in view. Lists inside each other go by the innermost, and lists in dialogs and sheets are left out. A list with the focus inside it would take Page Up and Page Down itself and jump a whole screen, so it hands them to the root first (`PageKeys.dispatch`), where Reading can still turn the page.
- A step is 87.5% of the list's height, so a few lines stay in view, and presses faster than the scroll add up instead of cutting each other short.
- A key with a sign, such as Ctrl /, goes by what it writes, since the sign has another place on a French or a Canadian French keyboard.
- Icon-only buttons sit in `Tip` (`ui/components/Tip.kt`), Material's plain tooltip on hover or a long press.

### Mouse

Code: `ui/components/PointerInput.kt`, with `android` and `jvm` versions.

`RightClickMenu`, `SelectableText`, and `Scrollbar` use Compose's menus, selection, and scrollbars on the desktop. On Android, a right-click, Shift F10, or the menu key opens the same menus as Material's own, a finger or a pen opens none, and text can't be selected. The press of the right button is taken before the row sees it, since Android's rows count it as a tap. `WordMenu` puts the same word menu on Browse, the search results, a topic's words, and Progress's hardest words. `SelectableText` can take the whole of a paragraph (`copy`), which a right-click then offers to copy, since a selection can't start on a word that opens its meaning. This works on Android too. With `ofPage`, a `RightClickMenu` also opens on Shift F10 or the menu key when nothing on the page has the focus, as on a study card.

`Modifier.bleed` lets a row's frame and press reach a little past its text, and `Theme.kt` turns on Material's frame for the keyboard focus, with a second line that shows it on a button of the frame's own colour.

## Settings and data

### Setup and tour

Code: `ui/onboarding`, `ui/tutorial`, `ui/today/MovedPage.kt`, `core/placement`.

- `OnboardingScreen` keeps the pages in an enum (`Page`). The choices stay in the screen until the first answer, **Skip**, or a restored backup, and `Settings.setUp` turns them into settings in one write. The daily goal and the reminder on the last page are saved as they are changed. In one column a page runs from the top down to its button, and `SetupColumn` shares what room is left evenly between its parts (`SetupGap`).
- The interface language is picked on the first page, so nothing on that page moves when it changes. Each text is as tall as its longest language needs at that width and text size (`roomFor` in `SetupParts.kt`). The other languages can't be read while one is shown, so `tools/build_quebec_strings.py` puts them side by side in `values/languages.xml`.
- `SetupViewModel` finds the first word in `FirstWords` (one ID a level), and saves its answer through the same path as a study session. With progress from before (`SetupViewModel.progress`) there is no first word: `save` keeps the choices, sets `tutorialSeen`, and the last page follows the level.
- The check (`VocabularyCheck`) has three pages of six words from `vocabulary_check.json`: A1, then A2 and B1, then B2 and C1. The two words of `OPENERS` start it and don't count. A level is known with two thirds of its words. `VocabularyCheck.settled` ends the check at the first level that isn't, and someone who knows C1 is offered C2.
- The tour is a list of title and body string pairs, ordered like the tab bar, each tied to the tab it describes. It shows in a dialog over the tabs while `Settings.tutorialSeen` is false, and opens once Today has taken the place of setup's last page. The card and the tab change together. A tab takes a moment to build the first time, and `SteadyTime` keeps both still until it has. On a computer that takes longer, since Java loads the code of a page as it is needed. So while the first two cards are about Today, `PreparedTabs` builds each tab once behind the page, too faint to be seen and out of reach of keys and screen readers, and drops it again. When a keyboard shortcut opens a tab, the tour turns to that tab's page. On iOS the app counts as set up from the first answer, so the tour also waits for setup's last page to close (`setupShows`). A restored backup and the page **A few things have moved** set `tutorialSeen` to true, and Settings sets it back to false to show the tour again.
- In a low window the card's text scrolls, and its buttons always show.
- `tourText` sets the name before a colon at the start of a line in bold, so the rating words stand apart from their descriptions.
- **A few things have moved** (`MovedRoute`) shows while `Settings.movedSeen` is false, which only settings saved before 2.0.0 give, also from a restored backup. The nav host opens it over Today when the learner gets there themselves: they opened the app from its icon, or came to Today from another page. After a launch from the reminder or the widget (`cameForToday`), the page waits until they come back to Today. What was shared before setup opens first. The page marks itself as seen when it shows.

### Settings

Code: `ui/settings`.

Rows are grouped into folders (`SettingsFolder`), each with a line that names what people look for in it. **Routine** stands among the folders, under **General**, and opens the routine page. A search field filters every row by title, summary, and folder name through `LocalSettingsFilter`. `SettingsSearch` leads from other names to what the rows say, in English and in French (*font size*, *mute*, *langue*), and leaves out small words such as *turn off*. It also finds **Paste a routine**, which has no row of its own in the list. A row that only matters with another one on, such as the sound volume or the animation speed, appears when that one is on. A row that does nothing on a device, such as **Keep the screen on** on a computer, isn't shown there.

**Show explicit meanings** is in **Cards and lessons**. It applies to a word's page, study cards, the sheet a tap opens, the word list, the search, sorting easier words, and the Anki export. Lessons, exercises, trainers, notifications, the widget, and the picture of progress never show an explicit meaning.

### Backups

Code: `data/BackupManager.kt`, `core/backup`.

A backup has the settings, cards, reviews, the learner's own cards, notes, lesson scores, missed genders, practice counts, and what was chosen in each trainer, as JSON. The file is gzipped unless **Compress backups** is off, or encrypted. [DATA.md](DATA.md#the-backup-file) has the format, and `BackupFormatTest` reads a backup from every version that changed it.

- `BackupFile` in core reads and writes the JSON and defines the encrypted layout. `BackupCodec` (one for the JVM, one for iOS) does the compression and the encryption. `data/BackupRecords.kt` converts between database rows and backup records.
- Restoring replaces progress after a confirmation, which shows what `BackupManager.look` found in the backup and here. Setup asks only when there is progress. Notes and the learner's own texts stay, the backup's are added, and the message at the end says how many the backup didn't have. `BackupManager.readNotes` reads only the notes of a backup, for `Notes.take`.
- Before a restore replaces anything, `AppData` saves the progress there is as a `RestoreCopy`. **Go back to before a restore** then stands under **Restore backup** (`GoBackRow` in `ui/settings/RestoreCopies.kt`) and lists the copies by date and words started. Going back is itself a restore, with a copy of its own. When a copy can't be saved, nothing is restored until the learner chooses **Restore without a copy**. [DATA.md](DATA.md#the-copy-made-before-a-restore) has the rules.
- Automatic backups (`data/AutoBackup.kt`) are a daily WorkManager job. It writes an unencrypted backup into a folder picked with the system folder picker and keeps the newest seven. Its names tell one device's files from another's, for a folder that several share. A file dated after tomorrow was made with the clock set ahead and counts as the oldest. An app with no progress yet writes none into a folder that already has backups. Android's move to a new phone takes the setting along but not the right to the folder. So does a move to a new iPhone. `StartNotices` then says so once, with a button that opens the folder picker, and Settings says so until a folder is chosen.
- **Reset** (`BackupManager.reset`) erases progress, notes, own cards, texts, routines, and settings after a tick-box confirmation, then restarts setup. It also wipes what was deleted from the database's files (`OuiDatabase.wipeDeleted`). On Android it empties the folder of shared pictures and gives back the access to the backup folder. The interface language and the English spelling go back to following the device.

### Anki export

Code: `core/export/AnkiExporter.kt`.

A tab-separated file with Anki's header lines, one note per entry. Its tags are the type, the level, the region, the card's own tags, and its topics (`topic::health`). The details start with the register of a word that isn't neutral. A comment line after the headers names the sources and the licence. Anki skips it, so it adds no card and changes nothing when the same file is imported again.

### Feedback

Code: `ui/feedback/Feedback.kt`.

Builds pre-filled GitHub issue URLs. The app itself sends nothing. Issue titles stay in English whatever the interface language, so reports are easy to triage.

- `reportItem` files a content report for anything with an ID. `ReportDialog` lists the problems that fit it (`CardProblem.forCards`, `forGrammarWords`, `forTexts`, `forQuestions`, `forGenderQuestions`, `forTopics`).
- The learner chooses the problem before **Continue to GitHub** can be pressed, so no report goes out with the first one by mistake.
- `ReportButton` (in `ui/entry/ReportDialog.kt`) is the flag that opens it. The learner's own cards have none, since a report would publish them, nor do questions about them in Le or la. It is on cards in review, a word's page, a grammar word, a lesson, a text, a situation and its practice, a common mistake and each of its questions, a topic's word list, and the current question in Le or la (word or ending rule) and Conjugation.
- Every flag hides while **Report buttons** is off (`Settings.reportButtons`, key `report_buttons`).
- Each report ends with the version, where the copy came from, and the system. On Linux the system is the distribution, its desktop, and the kind of session (`LinuxSystem.kt`). A bug report also has the size of the window and the text, and the interface language. Nothing in it is about the learner, and [PRIVACY.md](../PRIVACY.md#problem-reports-and-suggestions) lists it all.

**About OuiLearn** and the reports name the store or package a copy came from (`InstalledFrom.kt`). Where nothing says so for certain, as in a build of one's own, both leave it out. The [monthly reminder to look for an update](#the-reminder-to-look-for-an-update) goes by it too.

- On a computer the launcher of each package names it ([DESKTOP.md](DESKTOP.md#packages)).
- On Android there is one build for every store, so the app asks Android what installed it: Google Play, F-Droid, or Android's own installer, which opens a downloaded APK. A copy put there by another app store or over a cable says nothing. Neither does an APK where Android didn't note what installed it.

**Rate OuiLearn**, under **Settings → Help and about**, opens the app's page in the store the copy came from (`AppServices.storeListing`), and only a copy from a store has the row. If the store's app is turned off, the page opens in the browser.

- There is one Android build for every store, so `GooglePlayListing.kt` looks at what installed it. The row is there only when the answer is Google Play. A copy from GitHub or F-Droid gets it once Google Play installs an update over it.
- On a computer, only the Microsoft Store copy has it (`MicrosoftStoreListing.kt`). It opens the Store where a review is written.
- The iPhone and iPad app doesn't have it.

`RateCard` says so once above the list in Settings, to someone whose copy has the row. `RateOffer` says when: seven study days after the first answer, with study on another day since. Closing the card, opening the store from it, and the row itself all count as the answer, kept as `rate` in `Settings.declinedOffers`. That set is in backups, so nobody who restores one is asked again. Settings draws its list together with the card. If the database takes longer than a second to answer, the list comes without it, and the card waits for another visit (`inTime` in `SettingsViewModel.kt`).

**Share OuiLearn**, the row after it, is in every copy. It sends one sentence and a link through the device's share menu, or copies them on a computer. The link goes to the store the copy came from (`StoreListing.page`), and to GitHub from any other copy.

## Around the app

### Speech

Code: `ui/platform/Speaker.kt`, `speech/Speaker.kt` in the app.

The screens use the `Speaker` interface. The app's `AndroidSpeaker` is Android text-to-speech with a fr-FR or fr-CA voice, picked from the learner's region unless overridden.

- `speak` reads a word or a line, and the same one again stops it. On Android and iOS other apps' sound is lowered meanwhile. Android keeps it low for a second longer, in case another word follows.
- Android's voice belongs to another app, and starting it for the first word takes a while. `AndroidSpeaker` makes every call to it on a thread of its own, so the page on screen isn't held up.
- Without a French voice nothing is read, since any other would say the French as its own language. `unread` tells the nav host that a word stayed unread, for want of a voice or because the voice failed. It says which once each time the app is opened (`StartNotices`). iOS always has a French voice, and says only when the sound is in use, as by a call.
- During a call, Android gives the app no sound. A word then stays unread and the notice says so, and a call that comes in ends the one being read.
- `read` reads several paragraphs one after the other, as they are written, and says how that ended (`SpeechEnd`): finished, stopped, no French voice, failed, or the sound in use by a call. It holds other apps' audio back for the whole of it. Texts are read this way, and the conversation in a lesson. On Android and iOS a call or headphones pulled out ends it.

### The reminder to look for an update

Code: `UpdateReminder.kt` in `data`, `UpdateReminderDialog.kt` in `ui/today`.

A copy that no store updates says on Today, once a month, how long ago it was last updated, with a button to the latest release on GitHub. The app doesn't connect to the internet, so it can't say that there is a newer version. The button opens the browser.

- `InstalledFrom.updatedByHand` says which copies those are: the APK, the `.msi`, both portable versions, the `.dmg`, the Flatpak, the `.deb`, and the `.rpm`. Copies from Google Play, F-Droid, and the Microsoft Store have neither the reminder nor its switch.
- On Android, a copy counts as the APK only if Android's own installer opened the file. Another store, an updater such as Obtainium, a move from an old phone, and a copy installed from a computer leave it unknown, and then nothing shows.
- The months count from the day this version was first opened on the device, since a reproducible build has no date in it. An update starts the count again.
- A clock set before 2.3.0 existed is ignored. If the day noted is still to come, the count starts again.
- It comes after everything else Today asks, and only once the learner has studied a card that day or has none to study (`TodayViewModel.lookForUpdateReminder`). A month late, it no longer waits for a card (`UpdateReminder.isLate`). It counts as said as soon as it opens.
- The portable versions have a line about the `data` folder, which has to be copied for an update to keep progress.
- **Monthly update reminder**, in Settings under **General**, turns it off (`Settings.updateReminder`, key `update_reminder`).

### Reminders

Code: `data/ReminderSchedule.kt`, `reminders/Reminders.kt` in the app.

One periodic WorkManager job for each reminder time, up to five, and one alarm for whichever comes next.

- Android holds jobs back while a phone lies still, which is when an evening reminder is needed. The alarm (`ReminderAlarmReceiver`) wakes the phone for it. On Android 8 to 11 it is exact. From Android 12 that takes a permission, so there it is an inexact one, which can be up to an hour late.
- The alarm and the job both go through `Reminders.remind`, which notes the date and time of the last reminder it dealt with. So the second to come shows nothing, also when the first found the day's study done. The note stays on the device.
- The job also covers an alarm that is lost, or one that ran out of time because the word list was still being rebuilt.
- Android forgets alarms when the phone restarts, so `ClockChangeReceiver` sets it again then.
- Nothing is shown while the app is on screen.
- The notification goes at the end of the study day.
- With a routine, a reminder lists what is left of the day's routine, and nothing once that is done. It leaves out the daily goal when no card is left to reach it, as Today then says that the day is done. Without one, it notifies only while the daily goal is unmet and cards are waiting. It asks `RoutineTracker.now()`, which counts the day afresh, since the app may last have looked at it before a night asleep.
- Opening the app takes away the notification that is showing. A word looked up over another app leaves it.
- A time taken out comes back with **Undo**. Adding or choosing one that is there already changes nothing, and a message says so. Settings and the routine page share this (`rememberReminderChanges`).
- Notifications can be turned off in the system's settings while the reminder stays on in OuiLearn. Settings and the routine page then say so under the reminder, with a way to those settings (`RemindersOff`).
- Reminders can be on where the system never asked, as after a move to a new phone. `StartNotices` then offers once to ask, and so does the line under the reminder (`NotificationPermission.neverAsked`). If the answer is no, the reminders go off and the app says so, with a way to the system's settings.
- The app applies the setting on every start. It only schedules a job again when its time changed or it is off by more than a minute, so that being late once doesn't make every day late. One that is due, or due within a quarter of an hour, stays, or today's reminder would be dropped.
- A daily job repeats 24 hours after its last run, so a change of the clocks, or a run Android held back, would move it until the app next started. So each reminder, once it has run, has the jobs checked against the clock a minute later (`RealignWorker`). A change of the time zone does the same at once (`ClockChangeReceiver`). Android counts a job's wait in time passed, so after a change of the clock itself every job that isn't due is scheduled again, though its time looks right.
- `ReminderSchedule` in `data` holds the same rules for iOS, which sets its reminders ahead of time ([IOS.md](IOS.md#reminders)).

### Ways in from outside the app

Code: `Launch.kt` in the app and in `ui`, `Shortcuts.kt` in the app.

- `OuiLearnActivity` accepts selected text (`ACTION_PROCESS_TEXT`, the "OuiLearn" entry in Android's text-selection menu) and shared text (`ACTION_SEND`). `Launch.from` turns the intent into a request. What is selected is cut to its first line, stripped of quotes and punctuation, and looked up. A selection of more than 80 characters is treated as if it were shared. A link opens an empty search.
- A look-up opens Browse on its own screen (`LookUpRoute`) with the search filled in. When nothing matches, it offers to make the text the learner's own card.
- A shared text of several lines, or of more than 80 characters, isn't looked up. `KeepTextDialog` offers to make a note of it (`Launch.Keep`), named with its first line if that is short, or to add it to Reading, which opens the page for a text of the learner's own with the text in it. When it looks like a list of words (`WordList.isLikely`), it offers to make cards of it instead of reading it. The address a browser puts under a shared text is left out. The question is asked again if Android closed the app before it was answered. If something else is shared or opened from outside before that, it makes way and waits in `WaitingTexts` for the next visit to Today.
- A shared text file is read as if its text were shared (`sharedFile`, `Launch.fromFile`), up to a million bytes, in UTF-8, UTF-16, or Windows-1252. A CSV or TSV file comes as the words in it, read by `ListFile` as on the page for a list, also when the other app sends a line of text beside it. A file that is empty, isn't text, or can't be opened says so (`Launch.NotRead`, `NotReadDialog`).
- The nav host opens the request once setup is done. A text that comes during setup is kept in `WaitingTexts`, also when the app is closed before setup is over, and setup's first page says that something is waiting (`setup_shared`). It opens when the learner gets to Today. Several open one after the other, each time they come back to Today, and the tour waits for them. Other requests are dropped during setup.
- The reminder and a tap on the widget itself open Today (`Launch.Today`).
- A request is handled once: not again after rotation, nor when Android reopens the app from Recents with the same intent. When Android closed the app in the background, its pages come back first, and the request opens over them.
- The launcher opens the activity through one of three activity aliases, one per choice under **App icon** in Settings. `AndroidLauncherIcons` enables one and disables the others. The default keeps the activity's old name, `.MainActivity`, so existing home-screen icons still work.
- The launcher shortcuts (study, look up, and le or la) are dynamic shortcuts, published on every start so their labels follow the interface language and the icon in use.

### Widget

Code: `widget/TodayWidget.kt` in the app.

A plain `RemoteViews` widget, so no extra library. It shows the cards left today (due plus new, or after a break as many as the daily goal, unless the reviews are spread), progress to the daily goal, and a Study button. Once nothing is left it shows a check mark and, where there is room, how many cards come tomorrow. The words are those of Today: all done if something was reviewed, nothing to review otherwise.

- The count takes in every card due until the study day ends, so it only changes when the learner studies or a new study day starts. It is refreshed when the learner leaves the app (`OuiLearnActivity.onStop`), when the reminder worker runs, and by an alarm of its own at the start of the next study day (`TodayWidget.scheduleNext`). A refresh that doesn't finish is tried again half an hour later.
- The alarm doesn't wake the phone. It is delivered when the phone is next awake, so the new day's count is there soon after the screen comes on. Android keeps an app with a widget on the home screen in its active standby bucket, so the alarm isn't held back further when the app itself is seldom opened.
- `updatePeriodMillis` is 0, since the system's timer woke a sleeping phone every half hour. Android still sends an update when a widget is added, after a restart, and after an app update, which sets the alarm again.
- Each of those three leaves the widget blank until it is drawn, and after an app update the decks can take a while to go in. The widget doesn't wait for them. It shows the numbers of the cards already there, as Today does, and `WidgetWorker` draws it again once the decks are in. When there is nothing to show yet, it asks to open the app.

It has seven layouts, each drawn for its size rather than one layout with parts hidden (`TodayWidget.Fit`):

| Layout | What it shows |
| --- | --- |
| `widget_today_tiny` | The count alone, down to a single cell, or a check mark, with the number and the label read out by screen readers |
| `widget_today_small` | One row, short label |
| `widget_today_square` | Narrow, short label, no button |
| `widget_today_wide` | One row, short label, and Study at its end |
| `widget_today_wide_goal` | The same with the goal's bar, where the row is high enough |
| `widget_today` | The usual three by two on a phone with small cells, with Study beside the goal |
| `widget_today_tall` | The streak at the top, with reviews and new cards counted apart, a line each |

Each has a smallest width and height, in two parts: one that stays as it is, and one that grows with the system font size by as much as the text really does (`TodayWidget.textScale`). Android 12 and newer get all of them as a size map and switch as the widget is resized. The launcher takes the nearest size that fits, so `TodayWidget.sizes` has two of the layouts at two widths. Older versions get one layout for the upright home screen and one for its side, from the sizes reported in `onAppWidgetOptionsChanged`.

`WidgetColours` gives it the learner's palette or the wallpaper's colours, with pure black and higher contrast. Light or dark follows the phone, like the rest of the home screen. Android 11 and older can't set both, so there the widget keeps the Classic colours of `colors.xml`, which a test holds to those of the app.

The widget picker shows `widget_today_preview` from Android 12 on, and the drawing `widget_preview_image` before that. The launcher puts an update into the views it already shows, so `views` and `asking` each set everything that the other changes.

`TodayWidgetLayoutTest` draws every layout at its smallest size in English and French, at the default and two larger fonts, on Android 11 and 16. It fails if anything is cut off, a word is split across lines, or a label ends in "…". It reports how narrow and how low each layout could go, and saves the pictures with the layout check's.
