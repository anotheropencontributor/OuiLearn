# How studying works

The rules of a study session, sorting easier words, and what the app offers next, with the code that holds them. [ARCHITECTURE.md](ARCHITECTURE.md) maps the rest of the code, and [DESIGN.md](DESIGN.md) gives the reasons.

- [What goes into a session](#what-goes-into-a-session)
- [The order of new cards](#the-order-of-new-cards)
- [Which cards can come up](#which-cards-can-come-up)
- [Sentences as cards](#sentences-as-cards)
- [Listening cards](#listening-cards)
- [The time between reviews](#the-time-between-reviews)
- [The study screen](#the-study-screen)
- [Extra cards and today's counts](#extra-cards-and-todays-counts)
- [After a break](#after-a-break)
- [Sorting easier words](#sorting-easier-words)
- [Words known and words started](#words-known-and-words-started)
- [Offers](#offers)
- [Finished levels](#finished-levels)

## What goes into a session

`StudyScope` is what the learner studies, by their settings: directions, levels, card types, regions, decks, and topics. The counts on Today and the session both read cards through it, so they follow the same rules. `StudyRepository.buildSession` hands over to `SessionBuilder`, which puts a session together from three parts:

1. Cards in learning or relearning that are due, in due order. The review limit never cuts these.
2. Review cards due by the end of the study day, shuffled, up to the daily review limit. The study day starts at a set hour, 4 a.m. by default. Only reviews of graduated cards count against the limit, so the steps of new and forgotten cards don't use it up.
3. New cards, up to what is left of the daily allowance, spread evenly between the reviews.

`SessionBuilder` has one function for each step, in this order:

| Step | What it decides |
| --- | --- |
| `learning`, `reviews` | The cards that come back, by the first two points above |
| `newPlaces` | How many new cards are left today |
| `easierWords` | How many of those places go to easier words, and which can take them |
| `sentences` | Which sentences come now, and which wait |
| `askedFor`, `firstTopics` | The words asked for, then those of the topics put first |
| `words` | All the words that come, with two words for one thing on different days |

`NewCardReader` reads the new cards in [their order](#the-order-of-new-cards), `Turns` shares the places between the directions of a word, and `WordPairs` keeps two words for one thing apart.

Only one direction of a word is studied per day, so one card doesn't give away the other's answer:

- A review card waits while the word's other direction is in its learning steps, or if that direction was already reviewed that day, even in an earlier session or in a direction that has been turned off since. If both are due, one is picked and the other comes on a later day. A card in its steps that no session would show, such as one in a direction the learner no longer studies, holds nothing after that day, since nothing would bring it out of them.
- If both directions are in their steps, as after joining the progress of two devices, one comes and the other waits a day. A mark such as **Not sure** isn't an answer, so a card goes on with its steps after it.
- A word isn't introduced if its other direction is already in the session, is in its learning steps, or was introduced or reviewed earlier that day.
- A session that was left open drops a card when its turn comes if the word was answered in another direction elsewhere that day (`StudyViewModel.changed`).
- When both directions are studied, new cards take turns: a word already met in the other direction, then a word not met yet. Neither waits behind a long list of the other. With one new card a day, each gets a day in turn.

Two cards that name each other's word (`card` on a variant or synonym, such as *week-end* and *fin de semaine*) don't start on one day, nor does one start while the other is in its first steps, for up to two days (`WordPairs.starting`). A review of the other keeps nothing back: *salut* is linked to *bonjour*, *au revoir*, and *ciao*, one of which is reviewed on most days. The second goes behind the day's other new cards, so the day has as many new cards as before. A word the learner asked for keeps its place, unless they asked for both, as with the words of a lesson that teaches the pair. Easier words mixed into a session follow the same rule, and give way to a word asked for. Among them, a word and its opposite count as such a pair too (`WordPairs.apartWithOpposites`): they come by rarity, which put *ci-dessus* and *ci-dessous* on the first day of B1.

### When there are fewer new cards

- **Pause new cards while reviews are waiting** (`pauseNewWhenBehind`) is on by default. There are then no new cards on a day when more review words are due than the review limit leaves room for (`StudyRepository.observeBehind`), so a backlog shrinks instead of growing. Today's count follows the same rule and says why. A session started from the Topics screen, or with the button for new cards on Today, still gets its new cards. After a break they can wait longer ([After a break](#after-a-break)).
- The first time that happens, Today asks whether to change to half as many new cards a day ([Fewer new words](#fewer-new-words)).
- Only a card seen for the first time counts against the allowance. A word sorted as Not sure or I know it was never introduced, so its later reviews don't use up new cards.
- If **Mix easier words into new cards** is on, up to `easierPerDay` of the day's places go to unsorted easier words, and at most about a third of the day (`Settings.mostEasier`): with eight new cards, three on two days of three and two on the other. A single new card is never an easier word. While words the learner asked for or put in a list have yet to come, easier words only take the places those leave (`neededByAsked`). Cards that merely come back in their other direction, as after moving up a level, don't hold them up. Someone who used the app before 2.1.0 (`easierFollowsPace` null), or who set the number of easier words themselves (false), gets that number while at least a third of the day is left for other words. Changing the number of new cards turns null into true, or into false when their number of easier words isn't the one the app starts with, since they set it (`withNewPerDay`). They come from the same pool as the sorting screen, in the same order, but only those of the card types studied. **Levels to study** doesn't leave any out, since the switch for the mix does that. One answered Again gets a priority, so its card in the other direction follows (Undo takes that back too).

A session started from the Topics screen is limited to that topic's cards. It gets what is left of the daily allowance, and 10 new cards when that is less (`TOPIC_SESSION_NEW`).

### Fewer new words

Code: `FewerNew.kt` in `data`, `FewerNewQuestion.kt` in `ui/today`.

A learner whose reviews go past the daily maximum is asked once, over Today, whether they want fewer new cards a day. **Change to 8** sets `newPerDay` as the slider in Settings does (`withNewPerDay`), and **Keep 15** or closing the question leaves it. Either answer is kept as `fewer-new` in `Settings.declinedOffers`. Someone who lowers the number themselves while new cards are paused has answered too (`FewerNew.lowered`). All of these must be true (`TodayProgress.fewerNew`):

- The daily maximum holds reviews back and new cards are paused for it, so not with **Pause new cards while reviews are waiting** off.
- The learner studied yesterday or the day before, and hasn't been away for more than two days in a row during the last week (`FewerNew.isSteady`). Otherwise the days away can be the reason for the pile.
- There is no break. It has [questions of its own](#after-a-break).
- At least one card has been answered today.
- There is a lower number to offer, and there are new cards left to start.
- Nothing else is asked on this visit: no offer under **Next for you**, and not the plan for the first two weeks. The tour, the page about what has moved, the offer of backups, and anything shared with the app come first too.

The offer is half the number, rounded up: 8 for 15, 15 for 30. In simulations of 150 days, a learner with 15 new cards a day who forgets more than the model expects reached the maximum of 200 after nine or ten weeks. From then on new cards were paused on 65 % of the days. With 10 a day it was 52 %, and with 8 it was 38 %. They started nearly as many words with 8 as with 15, since new cards that are paused don't come. A learner who remembers as well as the model expects doesn't reach the maximum with 15 a day.

### What counts as today

The counts of cards introduced, reviews against the limit, and reviews towards the goal run from the start of the study day to its end, not to the end of time. A clock that was ahead for a while can leave reviews and cards dated later, and so can a backup from such a device. Those count on the day they are dated. They don't use up today's cards, make today's goal look met, or keep a word's other direction waiting.

## The order of new cards

1. Cards the learner added on purpose. **Learn** when sorting sets `priority` to 2 (`ASKED`), and so does **Add to my cards** in a lesson, a text, a situation, or on a word's page. The words of [a list](FEATURES.md#cards-from-a-list) get 1 (`LISTED`), so a word added while a long list is being learned doesn't wait for its end. A card asked for already never moves back. Before 2.1.0 there was one priority, 1, so the words asked for until then were raised to 2 by the update (`EarlierAsks`).
2. The learner's own cards.
3. Cards at or above the learner's level.
4. Level.
5. Focused topics.
6. The learner's own region and words used in both, then the other region's.

Within that, **New card order** (`Settings.newCardOrder`) decides.

**Recommended order** (`ByLevel`) is the default, and **Most common words first** (`ByFrequency`) is the other way to go through a level. In both, `CardDao.fresh` reads the core deck's expressions and idioms apart from the other words (`PART_PHRASES` and `PART_WORDS`), and `mixPhrases` mixes them level by level. Most of these are expressions. The core deck also has words that no frequency list knows (*agent immobilier*, *stressé*), and they come among the expressions.

- In the recommended order, cards come by their `place`, which is chosen by hand and counted apart for words and for the core deck ([CONTENT.md](CONTENT.md#order-of-new-cards)). A card without a place comes after those that have one.
- By frequency, words come by their rank. The first phrases and the numbers have a rank of their own, in the order [CONTENT.md](CONTENT.md#the-first-cards) gives. Entries without a rank come in a fixed shuffled order taken from their row number, not alphabetically. At C1 and C2, the core deck's words are rare ones (*épaulard*), so they wait until the level's expressions have come.
- **Share out expressions over the level** (`Settings.sharesPhrases`) is on by default. `CardDao.leftByLevel` counts what the level still has of both for this learner, with their region, types, and decks, and an expression comes at every nth card so that both end together. That is one card in five to one in three from A1 to B2. C1 and C2 have a dozen words or more to an expression, so there one card in five is an expression until they have all come. With one in five everywhere, B1 and B2 ended with about 400 expressions in a row. It goes by what is left, so it carries on across sessions, and a learner who has started few expressions gets more of them from then on, spread over the rest of the level. Cards of words that come back in their other direction take no turn of the words not met yet. They are mixed apart, by how many of each still come back (`CardDao.comingBackByLevel`).
- The first 150 cards of A1 have a phrase, a number, or a small word at every second card (`EARLY_CARDS`), so a beginner has *deux*, *je voudrais*, and *combien ça coûte ?* within the first ninety.
- With the setting off, one new card in `phraseEvery` comes from the core deck, from 2 to 10. A learner who had chosen a number other than 5 before the setting existed has it off. So has anyone who moves the slider, to 5 included (`Settings.withPhraseEvery`). This mix counts the words and expressions already started at each level (`CardDao.startedByLevel`). A learner who is behind on expressions gets one at once and then the usual mix. Words asked for and a topic's words are mixed this way too.
- A learner at A1 who has started no words opens with eight cards of the core deck (`OPENING_PHRASES`), its first phrases and numbers. « Oui » counts as one of them and comes after « bonjour », though it is in the frequency deck. A beginner has met it already if they answered the card in setup, and then goes from « bonjour » to « merci ». With one card in `phraseEvery`, they are lent from the mix, so the other words then come alone until it has caught up.
- By frequency, that learner's first words are those of `OPENING_WORDS`, about forty with people, food, and places among the verbs. Topics put first, or a routine without the frequency deck, leave these out. The recommended order starts with the same words on its own.
- With a topic in focus, a learner at A1 has what one says to anyone on the first day (`FIRST_WORDS`: *bonjour*, *oui*, *merci*, *non*, and seven more) in turn with the topic's words, after the words asked for. Otherwise a long topic would hold *bonjour* back for weeks. Once each has been met, they come back in the other direction in the same turns. This isn't done in random order.

**Random within each level** (`Random`) shuffles each level's cards together, anew each study day. The order stays the same all day, so the ⇄ menu counts the session that opens, and practice knows which words come.

## Which cards can come up

A card with a priority skips the level, type, region, deck, and topic filters, since the learner asked for it. Once learned, it keeps coming back for review, even if it belongs to the region the learner doesn't study. A learner who moves up asks for nothing: the words they have started get a priority on their English to French card alone, so that it still comes (`CardDao.keepOtherDirections`). Words of a region they don't study get none, and lose it when that region is turned off (`StudyRepository.scopeChanged`). Cards from the topics deck otherwise appear only if their topic is focused.

When the learner doesn't study the other region (`Settings.excludes`), its words still show in Browse and in a topic's word list, with an Excluded tag. Including one gives it a priority, which `EntryRow.priority` shows. **Exclude it again** on its page sets the priority back to 0 (`StudyRepository.unprioritise`). When a deck update moves a word the learner has started to the other region, `DeckInstaller` includes it, so its reviews go on. Ignored words show in topic lists with their tag. The topic list's **Add 5 to my cards** button leaves out both kinds.

Entries marked `unlisted`, such as swear words and the letter a, never come up as new cards. They don't appear in levels, topics, sorting, or Le or la either. Their reviews pause unless the learner gave them a priority. Browse shows them only once started, or when the whole word or one of its meanings is searched for:

- A few letters that only begin one of their forms don't count, so *put* doesn't show *putain*. `WordMarker.lookup` reports those IDs in `partial`.
- An unlisted word shows through one of its forms only when the search is a whole form and no listed word has that form. *Fous* is the plural of *fou*, so it doesn't show *foutre*.

## Sentences as cards

A lesson's key phrases are cards too, and so are the right examples of each Common mistake. They are entries of type `Sentence` in `sentences.json`, built by `tools/build_sentences.py`. The first tag is the lesson's ID, or `mistake:` and the mistake's ID. Browse, word taps, and the Anki export of all words leave them out, and they never come up as new cards on their own:

- **Sentences as cards** (`Settings.lessonCards`, key `lesson_cards`) is on by default. When a run of a lesson earns two stars (`Lessons.DONE_STARS`), `StudyRepository.addLessonSentences` gives the lesson's untouched sentences a priority. From then on they are in the one queue like any word.
- A Common mistakes drill answered wrong, and not counted as right after all, does the same for that mistake's sentences when the learner moves on (`addMistakeSentences`).
- `AppData.addPassedLessonSentences` adds the sentences of every passed lesson. It runs after a restore and when the setting is turned on, so lessons in a backup aren't left out. After a restore it passes over the sentences that the backup says were taken out with **Exclude it again** ([DATA.md](DATA.md#restoring-and-taking-only-the-notes)).
- An update of the sentences deck adds only the sentences it brings to passed lessons, in the same transaction as the deck itself, so an update cut short leaves neither (`addNewLessonSentences`). One that was there before and isn't among the new cards was taken out with **Exclude it again**, or its lesson passed with the setting off, and stays out.
- With the setting off, `CardDao.fresh` and `observeFreshCount` start no sentence cards (`sentences = false`). The queued ones keep their priority for when it's back on.

Sentences take at most a third of the day's new cards (`SessionBuilder.SENTENCE_SHARE`), counting those started earlier in the day, so a day of lessons doesn't hold back new words for days. When no words are left, as with a level finished, sentences fill the day.

- They are taken off the top and spread between the words, and the two directions take turns with what is left. Otherwise the sentences, which are cards not met yet, would use up the turns of the new words.
- With one or two new cards a day, there is a sentence every few days. Listening cards make three directions, so a new word has its turn every third day too, and the sentence's day moves along so the two don't always meet.

Queued sentences sort ahead of ordinary words in `CardDao.fresh`, whose result is limited. When the cards asked for may have filled it, `NewCardReader` reads the words again without sentences and puts the ones not yet in after the first rows. It counts the words not met yet, and those that come back, in that second result too. A query full of one kind is asked once more for the other, and waiting sentences would hide that.

Words asked for come before the sentences of their level and of harder ones, so a long list can fill that query before the first sentence. Sentences help most soon after their lesson, so `SessionBuilder` then reads them on their own (`PART_SENTENCES`). They get their third however long the list is, and the rest of the day's new cards still go to the words asked for before ordinary ones.

`AnswerChecker.checkSentence` checks a typed sentence word for word and ignores punctuation. It reads « 19h30 » and « 19:30 » as « 19 h 30 », and « 1000 » or « 1,000 » as « 1 000 ». The entry's `synonyms`, the lesson's other accepted translations and the other forms from `tools/sentence_*.tsv`, count in full. A typo makes the answer close, but only when its figures are the card's: « 9 h 30 » for « 8 h 30 » is wrong. The answer underlines the typed words that differ (`SentenceDiff`).

## Listening cards

A card in the direction `Direction.Listening` (`audio_fr` in backups) plays the French and asks for its meaning, or for the French itself when the learner answers by typing. The setting **Listening cards** (`listeningCards`, key `listening_cards`) is off by default, and the direction is in `Settings.studyDirections` only while it is on.

- Turning it on calls `StudyRepository.addListeningCards`, which gives every entry one. The new card takes the flag and priority of the word's French to English card, except Not sure, which is about the word's first card. While the setting stays on, a deck update, a restore, or a new card of the learner's own adds them again. Turning it off keeps them, with their progress.
- `CardDao.fresh` offers a word's listening card only once another of its cards was started on an earlier study day, by being introduced or sorted in Easier words, and has no flag. For a word sorted as Not sure, that means once it has settled. Marking a word Not sure leaves a listening card nobody has heard yet as it is. The easier words mixed into a session never include one.
- **Can't listen? Show the word** on the card shows the text for that one answer.
- Some words sound like others. The list is in `homophones.json`, read through `AnswerWords.homophones` only when a session has listening cards. The card says so, with the word's part of speech, and the answer lists the others. In dictation, `AnswerChecker.checkHeard` counts one of them as heard right (`Verdict.SameSound`). A word spelled like another listed card, such as *avoir* the verb and the noun, or like a grammar word with another meaning, such as *ton*, gets the same line (`AnswerWords.spelledLikeAnother`).
- A French to English card marked `frontExample` has an example under its word (`AnswerWords.inContext`), the first one the learner's region shows, with the card's own forms in it picked out. The view model reads it as the card joins the session. The front keeps it until the answer shows the examples, or all along when **Show examples** is off.
- The voice reads a card without its notation (`Punctuation.spoken`, used by `Speaker.speakable`). The checker takes an answer typed that way, so *ami, amie* and *parler à quelqu'un* are heard right for *ami / amie* and *parler à qqn*. Dictation asks for the article only when **Nouns with their article** has it spoken.

## The time between reviews

The scheduler comes from `StudyRepository.scheduler`. **Count time in study days** (`studyDayIntervals`) is on by default. The time since a card's last review is then counted in study days, as Anki does. A review at 10 p.m. and the next one at 8 a.m. are a day apart. By the clock they are ten hours apart, and the second would count as a same-day review. With the setting off, the exact time counts.

Either way, a card given three days comes back on the third study day after its review, at the same time of day (`StudyDay.after`). A night when the clocks change has 23 or 25 hours, so that time moves by up to an hour to keep the card on its day.

FSRS adds some fuzz to each interval. It is seeded from the card's ID, direction, and review count (`StudyRepository.seed`), so the interval under each button is the one the card then gets. The three passing buttons share one draw, which keeps Hard no longer than Good and Good no longer than Easy.

Fuzz never takes back what a card has gained, as in Anki. After Hard, Good, or Easy, an interval longer than the last one stays at least a day longer. One that is the same or a little shorter doesn't go below the last one, if the fuzz can reach it. An interval well below the last one, as after a higher target retention, stays shorter. The last interval is the time from the card's last review to its due date (`Fsrs.daysGiven`), so nothing more is stored. The rule applies as a card is answered and moves no card that is already scheduled.

Flags are applied in `StudyRepository.setFlag`:

| Flag | What it does | When it goes |
| --- | --- | --- |
| Mastered | Raises stability to at least 180 days. A card never answered comes back after six to eighteen months (`MASTERED_SPREAD`) | When the card is forgotten (rated Again) |
| Shaky | Sets stability to 3 days and makes the card due in one to three days | Once its stability passes 21 days |
| Ignored | Takes the card out of every queue | When the learner asks for the word on purpose: `StudyRepository.prioritise`, behind every **Add to my cards** and **Add** button, takes it off |

The first two are spread with the card's seed, so a long sorting session doesn't bring every word back on the same day.

## The study screen

`StudyViewModel` drives the screen. It shows a card, checks typed answers with `AnswerChecker`, previews the next interval for each rating, and writes the review and the new card state. `SessionCards` holds the order of the session: which card comes next, when one comes back, what undo puts back, and the new words and the ones answered Again for the page the session ends or waits on. It saves nothing and is given the time, so `SessionCardsTest` checks it without a screen.

- A card in its learning steps comes back only once its step is over, so the time under each rating button is when it really returns. Until then the rest of the session goes first. If only such cards are left, the screen says when the next one comes back, and offers **Study them now**, which goes through all of them without waiting (`studyAhead`), and **Stop for now**.
- Undo takes back answers and the marks **I know it**, **Not sure**, and **Don't show again**, from the last one made to the first. It passes over one whose card has changed since, for example on its word's page. A mark changes every card of a word, and Not sure can move a new one into review, so `StudyRepository.mark` returns the cards as they were (`MarkUndo`), and `undoMark` puts them all back.
- While a card is shown, the view model watches its rows in the database. A change made on the word's page shows at once, whether it's a flag, a reset, an edit, a note, or deleting the learner's own card. Grading never writes back the state from before.
- Once the card is answered, its masculine or feminine, synonyms, and opposites that have a card open it (`EntryDetails`). The page opens over the session, which keeps the card, the answer, and the grades. The time spent there counts towards the answer as with **Open full entry**, up to two minutes. The time the app spends in the background doesn't (`AnswerClock`): on a phone once another app or the lock screen covers it, and on a computer while the window is minimised or in the tray. A card that takes its turn while the page isn't on screen, because its learning step ended or its word was marked elsewhere, is read aloud and timed once it is (`StudyViewModel.onScreen`).
- The page a session ends or waits on lists the words met for the first time and the known ones answered Again. Under one of those, `AnswerWords.pitfall` adds what is often got wrong with it: the words it is easily taken for and what tells them apart (`differences.json`), or else a common mistake about it, the one about the fewest words when there are several. Most words have neither. The view model looks it up as the answer is given, so the page has it from the start, and two missed words that would say the same say it once.
- The round keyboard button to the right of **Show answer** switches between flipping and typing (`settings.answerMode`), for this session and the next (`BesideTyping`). While an answer is typed it stands to the right of **Check** with cards for its icon, and goes back to flipping. It isn't there once the answer shows, nor on a lesson sentence shown in French, whose answer can't be typed (`StudyUiState.canType`). On a narrow page the report flag is a line of the top bar's menu.
- The ⇄ button (`DirectionButton`) opens the day's cards in both directions or in one, for this session only. A session in one direction (`StudyViewModel.direction`) is a part of the day's session: `SessionBuilder` works out the new cards as for all of it and keeps those of the direction (`only`), so no limit changes, and a word is still met in French first. A session of reviews or of new cards alone stays one, and the menu counts those. The cards of the other direction stay due, and the page at the end leads to them. A learner who studies one direction sees that one alone, since the other has no cards of the day.
- **Practise English → French** in the same menu is free practice of up to 20 known words in random order (`StudyRepository.practiceDirection`), also for a learner who has that direction turned off. It is French → English for one who studies English → French only. Words that still come up that day are left out, since practice would give their answer away. That goes for reviews and for new cards, also those of a session of new cards alone while new cards are paused, and those that could take the places left after a session in one direction: `practiceDirection` looks at three times as many new cards as are left. So are those answered in the last ten minutes. It writes no cards or reviews.
- `StudyRepository.buildSession` returns the queue with the IDs of the easier words it mixed in. A new card from that set carries an **Easier word** chip, which explains why the word is there and offers to stop. **I know it** beside it marks the word as known and moves on. Turning the mix off here or in the menu (`StudyViewModel.setMixEasier`) changes the setting, and the easier words still queued leave the session.
- Settings can be opened with a session left on its tab, and the session follows what was changed there (`StudyViewModel.follow`). Cards still to come that the settings now leave out go: those of a direction or a region turned off, easier words once the mix is off, and words marked as known once those have no reviews. They come with the day's cards again once it is turned back on. The card on screen stays, and its buttons show the new times if the retention changed.

What a typed answer is checked against:

- For French, the card, its variants and synonyms, and `AnswerWords.sameMeaning`: the other cards with the same first meaning, brackets included (`EnglishMeaning`), and the same `WordKind`. The typed word's own cards count too, for a later meaning or a synonym they list. So *aimable* works for *gentil*, but the noun *boisson* doesn't work for the verb *boire*, even though "to drink" and "drink" are one key. Spellings of the 1990 reform count as right through `ReformSpelling`, as in the conjugation, trainer, and Common mistakes checks.
- For English, the card's meanings and its `accept` answers, which the card doesn't show. `AnswerChecker.checkEnglish` names the meaning that matched, and the card's first meaning when an `accept` answer did. `EnglishForms` has the ways to write an answer that make no difference, and `AnswerWords.isEnglishWord` tells a typo from another card's meaning. A verb keeps the "to" it was typed with there, so "to loose" for "to lose" is still a typo.
- `QuestionForms` reads a French question in any of its orders, with the word lists of `QuestionWords`. It gives no reading for an order French doesn't have, and `mended` puts one writing slip right. `AnswerWords.gendersIn` tells it whether « les clés sont-elles » has the right pronoun. `checkFrench` asks it only when the answer isn't right as written, and `checkHeard` never does.
- The lists that `AnswerWords` compares with come from every card. `AnswerWords.prepare` builds them while the learner looks at the first card, and they are kept until the cards change.

[Answer checking](DESIGN.md#answer-checking) has the rules on accents, articles, and typos.

## Extra cards and today's counts

A learner who has done the day's cards can take a few more from the same queue. `StudyRepository.buildSession` takes an `Extra`: reviews the daily maximum held back (`MORE_REVIEWS`, 20 at a time), or new cards past the day's allowance (`MORE_NEW`, 5 at a time). They come in the order the queue would have brought them anyway. Nothing is stored and no setting changes, so the next day starts from the usual limits, and new cards stay paused while reviews are held back.

`TodayProgress.more` decides what can be offered: nothing while cards of the day are still ready, then the held-back reviews, then new cards. The end screens of a session offer the next batch, and `StudyViewModel.more` adds it to the session in place. Today offers it too, with **Learn 5 more** or the reviews held back, and `StudyRoute.more` opens the session on it. While the day's goal isn't met and only cards in their first steps are left, Today offers those first, with **Study them now** (`stepsForGoal`), and `StudyRoute.ahead` opens the session on them without the wait.

A session of all cards can end while Today still has some: a word was marked meanwhile, a setting changed, or a new study day began. So the end counts the day again once the last answer is saved (`StudyUiState.counted`), and `TodayProgress.restOfDay` offers what is left before any extra cards.

- `TodayProgress.dueNow` counts every card to review today. `waiting` counts those of them in a learning step that isn't over (`StudyRepository.observeStepsWaiting`, which emits again as each step ends). Today counts only the cards a session shows at once (`dueReady`), so **Study** doesn't open onto a countdown. The widget and the reminder keep the full count, apart from the days after a break.
- Today's new cards are counted only up to the day's allowance and one batch of extra cards (`observeFreshCount` takes a `limit`), because the count runs again after every answer and reading every new card was the slowest part of it. So `newBeyond` says whether there are more, not how many. A word whose other direction is due for review today isn't promised as a new card, since the session leaves it for another day.
- The streak on Today reads only the reviews after the last day the goal was checked (`ActivityProgress.GOAL_CHECKED`). The days before are in `goal_days`. The Progress screen still reads every review, for its totals.

## After a break

Code: `AfterBreak.kt` and `BreakTracker.kt` in `data`.

A learner is back from a break when both of these are true (`AfterBreak.holds`):

- At least seven whole study days have passed without an answer. Someone who studies every Saturday has six between two of them, so a weekly habit is no break.
- More than twice the daily goal of review words is waiting, with those the daily maximum holds back.

The first answer makes the last review a recent one, so before that `BreakTracker` notes the break in `Settings.afterBreak` (key `after_break`), as the time of the last answer before it. The break then lasts until no more reviews are waiting than the daily goal. The note goes in backups with the reviews it belongs to, and it is worked out again after a restore. If no answer has followed the noted one and it is a recent one, a clock that was ahead made it look old, and there was no break. A clock that is behind ends none.

During a break:

- The session takes the reviews in the order of how likely the learner is to remember them, by FSRS retrievability, and not shuffled. The daily maximum still holds. Due dates and grading don't change.
- **Start with 20** on Today opens a session of as many cards as the daily goal, and its end offers the same number again. **Study all** opens the whole day (`StudyRoute.whole`).
- The widget, the reminder, and the days the iPhone widget has prepared show that smaller number (`TodayProgress.offered`).
- New words wait. This takes **Pause new cards while reviews are waiting** and **New words wait after a break** (`newWaitAfterBreak`, key `new_wait_after_break`) both on. The routine asks for no new words meanwhile. A session of new cards alone (`StudyMode.NewOnly`) still has them, and doesn't end the wait.

### Spreading the reviews

With at least three times the daily goal waiting (`Spread.WORTH_IT`), **Next for you** first asks whether to spread the reviews over several days. It asks once for each break. The answer is kept with the break it belongs to, as the time of the last answer before it (`spreadAfter`, key `spread_after`) and the reviews a day, or none for a no (`spreadPerDay`, key `spread_per_day`). Both go when the break ends.

- A day has a ninth of what waits, rounded up to the next five, and never less than the daily goal (`Spread.offer`). Nothing is asked when that is as many as the daily maximum, which already spreads them.
- `StudyRepository.observeDue` holds the rest back, as it does for the daily maximum. No card's due date, state, or history changes. The number stays as it was chosen, so a day that is missed or cut short makes the spread longer and never the next day larger.
- Words in their learning steps come on top, as always, and count towards the day's share once they are learned.
- New words wait until the spread is over, whatever **New words wait after a break** says. A session of new cards alone still has them. The question whether they should come back waits its 14 days from the answer.
- After the day's share, the end of the session offers more of the reviews held back, and Today says how many wait and about how long they will take. **Stop spreading them out** brings them all back at once, and the message that follows can undo it.
- The spread is over once no more reviews wait than a day's share.

The days that Today names come from simulations, in which reviews that were done came due again meanwhile: it takes about two and a half reviews to be rid of one that waits (`Spread.EACH`). A pile of 645 at 75 a day was gone after 21 study days, and one of 230 at 30 a day after 23. With 25 a day, the pile of 645 still had 490 after four weeks. Someone who does half of each day's share needs two to three times as long.

### Bringing new words back

After 14 study days of waiting (`AfterBreak.ASK_DAYS`), **Next for you** asks whether new words should come back. **Not yet** asks again 14 days later (`newWordsLater`, key `new_words_later`), and so does choosing the wait during a break.

**Yes, bring them back** starts two new cards a day for each 25 of the daily goal, from one to five, or the learner's own number when it is lower (`AfterBreak.few`). In simulations of six months, someone who does 25 cards a day keeps a pile of about the same size with two new cards a day. With five, the pile doubles. They come within the first batch (`AfterBreak.order`), since spread over the whole pile they would come weeks late.

The yes is kept as the break it was given for (`newWordsBack`, key `new_words_back`), so a later break asks anew. For someone who goes away again before this one is over, that is from their first answer. It also lifts the pause of the daily maximum during that break. The usual number returns when the break ends.

`newWaitAfterBreak` is null for someone who used the app before 2.0.0. Their new words come as before, until **Next for you** asks them, the first time the answer would change something. It is on for new learners.

## Sorting easier words

`TriageScreen` pulls entries below the learner's level, 50 at a time. They are words that have never been touched: no reviews, no flag, and no priority. The level just below comes first, starting with its rarest words, since those are the likeliest gaps (`CardDao.untriaged`). The words of each topic are shared out over the whole level (`Triage.inTurn`), so nationalities or ordinals don't come in a row. A sorted word keeps its place in that count, so the order of the others stays the same. In each level, the other region's words come last. The easier words mixed into a session come in the same order. Each answer maps to an existing action: **Learn it** gives the card a priority (`ASKED`), **Not sure** marks it shaky, **I know it** marks it mastered, and **Don't show again** marks it ignored.

Words are read aloud when shown, unless autoplay is off. The last 50 choices are kept in `TriageHistory`, a small preferences file, so Undo still works after the screen is closed and reopened. Undo puts the cards back to new and skips a word that has been studied since. The screen also offers the mix-into-new-cards switch.

`PickWordsScreen` shows the same untouched easier words as a scrollable list. It opens from two places: **Pick from a list** (the list button in the sorting screen's top bar) and Today's offer to mark a level's words as known, which opens the list on that level with its words ticked. `CardDao.untriagedWords` gives one row per entry with its term, gloss, and level. The levels go from A1 up, each in the [recommended order](#the-order-of-new-cards) of new cards. A search field and level chips filter the list.

The learner ticks words, or uses **Select all** to take every word the search and level chips leave. Then one action applies to all of them: **Learn**, **I know them**, or **Don't show again**. It is saved in one database transaction (`StudyRepository.prioritiseAll` or `setFlagAll`), like the other buttons that add many words at once. These go through the same `TriageHistory`, so the snackbar's Undo and the sorting screen's Undo both work.

Tapping a word outside its box opens its page, as in Browse. The list loads again on return, since the word may have been started or sorted there. Back on the sorting screen, words sorted in the list meanwhile are taken out of its queue (`TriageViewModel.dropSorted`).

## Words known and words started

The app asks two questions about a word that look alike and aren't the same: is it known, and has it been started?

### Known

A word is known once it is marked **I know it**, or once answers took one of its cards past its first steps (state `Review` or `Relearning`, and answered at least once). A word counts once however many cards it has, and forgetting a card later doesn't take it off. A word marked **Not sure** or **Ignored** isn't known. The rule is written once in SQL, beside `CARD_SUMMARY` in `Daos.kt`, and `EntryRow.known` says the same for a row already read. Everything that shows a number of words to the learner uses it:

- the levels on Progress and the **Words known** goal (`CardDao.observeLevelProgress`, `Overview.wordsKnown`)
- "You know 3 of 12 words" on a lesson (`DeckRepository.knownAmong`)
- the status of a word in Browse (`EntryRow.status`)

Sorting a word as Not sure puts a mark on each of its cards, and the mark goes card by card as they settle. The word counts as Not sure until the first of them has. A card in a direction the learner doesn't study, or no longer studies, never settles, and would otherwise keep the word out for good.

Marking a new word puts its cards in review at once, and they stay there when the mark is taken off. The word is then being learned, and is known once it has been answered.

`StatsRepository.learned` lists the words that became known by study on any run of study days, each with its day, and `Overview.learnedLately` counts those of the last seven. A word belongs to one day only: the first on which one of its cards got past its first steps. The day comes from the reviews, which say what state a card was in before each answer. A word marked **I know it** has no such day, and neither has one that skipped the first steps by being sorted as Not sure, so they aren't listed. A word that was reset belongs to the day it was learned again.

### Started

A word has been started once any of its cards isn't new or is marked **I know it**. That is a lower bar, and it decides what the app does: which words are underlined, which lesson fits best, which words a lesson adds, what counts as a new word at the end of a session, and when to offer the next level (`DeckRepository.startedAmong`, `observeStartedIds`, and `CardDao.levelStarted`).

## Offers

`StudyRepository.offer` returns the one thing worth suggesting now, or null:

- `Offer.PausedCards`, when an update before 2.1.0 paused cards the learner had started ([FEATURES.md](FEATURES.md#next-for-you)). Only Today shows it, before the others, and it is settled card by card.
- `Offer.HigherLevel`, once the learner has started 80 % of the words of their level (`MOST_OF_A_LEVEL`). It names the first level above with fewer started than that.
- `Offer.KnownWords`, when they knew each of the last ten words of an easier level at once (`KNOWN_RUN`), by an Easy rating or by marking it as known, and at least 20 are left to check (`WORTH_MARKING`). The cards for small words don't count among the ten, since an update can have marked them. It opens `PickWordsScreen` on that level with every word ticked.

`Offers` (`ui/components/Offer.kt`) keeps it for a screen, and Today shows it as the first choice under **Next for you**. The Lessons tab shows only the level, as an `OfferRow`. An offer turned down is kept in `Settings.declinedOffers` (key `declined_offers`, in backups) and isn't made again. The list of known words adds its own once words of that level are marked there, since those left unticked are the ones to learn. Undo takes it out, unless an earlier batch had added it. Moving up changes `startLevel`, as Settings does. Either way `levelChanged` gives a priority to the other direction of the words already started, since cards below the learner's level otherwise wait for last.

## Finished levels

A level is finished once 98 % of its words are [known](#known) (`LevelProgress.isFinished`). The rest leaves room for words not met yet or still in their first steps.

The total has the words that can come up (`CardDao.observeLevelProgress`):

- Ignored words are left out, also those that were known before.
- So are words of the other region, and of a card type or the **Expressions and idioms** set turned off in Settings, unless the learner started them, marked them, or asked for them.
- Plain words and the frequent ones count even while they are turned off. A level is mostly those, and someone who studies only expressions for a while hasn't finished it.
- **Levels to study** doesn't change a total. A level left out would otherwise look finished after its first few words.

`CardDao.levelStarted`, behind the offer to move up, leaves out the same words. A level with nothing left to study isn't offered.

The page about a finished level is shown once, and the level is then kept in `Settings.finishedLevels` (key `finished_levels`, in backups). From then on it stays finished, whatever words an update or another region adds or moves out. The new words count on Progress and come as new cards like any other. Only a learner who takes back marks or resets words until fewer than half are known has the level open again, and is told anew. An easier level the learner mostly marked as known or ignored is kept without a page.

`StudyRepository.moveUp` changes `startLevel` and adds the level to `Settings.levels` (`Settings.withStartLevel`), or a learner who had left it out would get none of its words. It never lowers the level. **Your level** in Settings and the level check add the level in the same way.
