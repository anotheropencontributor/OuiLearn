# How studying works

The rules of a study session, sorting easier words, and what the app offers next, with the code that holds them. [ARCHITECTURE.md](ARCHITECTURE.md) maps the rest of the code, and [DESIGN.md](DESIGN.md) gives the reasons.

## A session

`StudyScope` is what the learner studies, by their settings: directions, levels, card types, regions, decks, and topics. The counts on Today and the session both read cards through it, so they follow the same rules.

`StudyRepository.buildQueue` assembles a session:

1. Cards in learning or relearning that are due, in due order. These are never cut by the review limit.
2. Review cards due by the end of the study day, up to the daily review limit, shuffled. The study day starts at a set hour, 4 a.m. by default. Only reviews of graduated cards count against the limit, so the steps of new and forgotten cards don't use it up.
   - Only one direction of a word is studied per day, so one card doesn't give away the other's answer. A review card waits while the word's other direction is in its learning steps. It also waits if the other direction was already reviewed that day, even in an earlier session. If both are due, one is picked and the other comes on a later day.
3. New cards, up to what is left of the daily allowance, spread evenly between the reviews.
   - **Pause new cards while reviews are waiting** (`pauseNewWhenBehind`) is on by default. With it on, there are no new cards on a day when more review words are due than the review limit leaves room for (`StudyRepository.observeBehind`). A backlog then shrinks instead of growing. Today's count follows the same rule and says why. A session started from the Topics screen or with the button for new cards on Today still gets its new cards. After a break they can wait longer ([After a break](#after-a-break)).
   - A word isn't introduced if its other direction is already in the session, or was introduced or reviewed earlier that day.
   - Two cards that name each other's word (`card` on a variant or synonym, such as *week-end* and *fin de semaine*) don't start on one day, nor does one start on a day the other was studied. The second goes behind the day's other new cards, so the day has as many new cards as before. A word the learner asked for keeps its place, unless they asked for both, as with the words of a lesson that teaches the pair. The easier words mixed in follow the same rule.
   - When both directions are studied, new cards take turns: a word already met in the other direction, then a word not met yet. Neither waits behind a long list of the other, in either order of new cards. With one new card a day, each gets a day in turn.
   - Only a card seen for the first time counts against the allowance. A word sorted as Not sure or I know it was never introduced, so its later reviews don't use up new cards.
   - If **Mix easier words into new cards** is on, up to `easierPerDay` of those slots go to unsorted easier words. These come from the same pool as the sorting screen, in the same order. One answered Again gets a priority, so its card in the other direction follows (Undo takes that back too).

The day's counts run from the start of the study day to its end, not to the end of time. They cover cards introduced, reviews against the limit, and reviews towards the goal. A clock that was ahead for a while can leave reviews and cards dated later, and so can a backup from such a device. Those count on the day they are dated. They don't use up today's new cards and reviews, and they don't make today's goal look met. Nor do they keep a word's other direction waiting.

New cards are sorted in this order:

1. Cards the learner added on purpose. **Learn** when sorting sets `priority` to 2 (`ASKED`), and so does **Add to my cards** in a lesson, a text, a situation, or on a word's page. The words of [a list](FEATURES.md#cards-from-a-list) get 1 (`LISTED`), so a word added while a long list is being learned doesn't wait for its end. A card asked for already never moves back. Words added before 2.1.0 all have 1, and take their turn with those of a list.
2. The learner's own cards.
3. Cards at or above the learner's level.
4. Level.
5. Focused topics.
6. The learner's own region and words used in both, then the other region's.

Within that, **New card order** (`Settings.newCardOrder`) decides.

- **Common words, with expressions mixed in** (`ByLevel`) is the default. It reads the core deck's expressions and idioms apart from the other words (`CardDao.fresh` with `PART_PHRASES` and `PART_WORDS`). Then `mixPhrases` mixes them level by level, so one new card in `phraseEvery` is an expression or idiom. That's one in 5 by default, and the learner can set 2 to 10. Words come by frequency rank. The first phrases and the numbers have a rank of their own, in the order CONTENT.md gives. Entries without a rank come in a fixed shuffled order taken from their row number, not alphabetically. The mix counts the words and expressions the learner has already started at each level (`CardDao.startedByLevel`), so it carries on across sessions. A learner who is behind on expressions gets one at once and then the usual mix. A learner at A1 who has started no words opens with eight cards of the core deck (`OPENING_PHRASES`), its first phrases and numbers in turn. They are lent from the mix, so the other words then come alone until it has caught up.
- **Random within each level** (`Random`) shuffles each level's cards together.

Cards from the topics deck only appear if their topic is focused.

Entries marked `unlisted`, such as swear words and the letter a, never come up as new cards. They don't appear in levels, topics, sorting, or Le or la either. Their reviews pause unless the learner gave them a priority. Browse shows them only once started, or when the whole word or one of its meanings is searched for.

- A few letters that only begin one of their forms don't count, so *put* doesn't show *putain*. `WordMarker.lookup` reports those ids in `partial`.
- Browse lists an unlisted word through one of its forms only when the search is a whole form and no listed word has that form. *Fous* is the plural of *fou*, so it doesn't show *foutre*.

A card with a priority skips the level, type, region, deck, and topic filters, since the learner asked for it. Once learned, it keeps coming back for review, even if it belongs to the region the learner doesn't study.

A session started from the Topics screen is limited to that topic's cards and gets at least 10 new cards.

When the learner doesn't study the other region (`Settings.excludes`), its words still show in Browse and in a topic's word list, which reads every region. They carry an Excluded tag, and `EntryRow.priority` tells an included word apart. Including one gives it a priority. **Exclude it again** on its page sets the priority back to 0 (`StudyRepository.unprioritise`). Ignored words show in topic lists with their tag. The topic list's **Add 5 to my cards** button leaves out both kinds.

A lesson's key phrases are cards too, and so are the right examples of each Common mistake. They are entries of type `Sentence` in `sentences.json`, built by `tools/build_sentences.py`. The first tag is the lesson's ID, or `mistake:` and the mistake's ID. These cards never come up as new cards on their own.

- **Sentences as cards** (`Settings.lessonCards`, key `lesson_cards`) is on by default. When a run of a lesson earns two stars (`Lessons.DONE_STARS`) and the setting is on, `StudyRepository.addLessonSentences` gives the lesson's untouched sentences a priority. From then on they are in the one queue like any word.
- A Common mistakes drill answered wrong, and not counted as right after all, does the same for that mistake's sentences when the learner moves on (`addMistakeSentences`).
- `AppData.addPassedLessonSentences` adds the sentences of every passed lesson while the setting is on. It runs when a start installs or updates the sentences deck (`installBundledDecks` returns the IDs of the decks it installed), after a restore, and when the setting is turned on. Lessons passed before an update or in a backup aren't left out that way. Sentences already started, flagged, or queued are skipped. An update of the deck brings only the sentences it adds: one that was there before and isn't among the new cards was taken out of them with **Exclude it again**, or its lesson passed with the setting off, and stays out.
- With the setting off, `CardDao.fresh` and `observeFreshCount` start no sentence cards (`sentences = false`). The queued ones keep their priority for when it's back on.

In a session, sentences take at most a third of the day's new cards (`StudyRepository.SENTENCE_SHARE`). The rest wait, so a day of lessons doesn't hold back new words for days. Queued sentences sort ahead of ordinary words in `CardDao.fresh`, whose result is limited. When the cards asked for may have filled it, `buildSession` reads the words again without sentences and puts the ones not yet in after the first rows. That way the words keep coming however many sentences wait.

`AnswerChecker.checkSentence` checks a typed sentence word for word and ignores punctuation. It reads « 19h30 » and « 19:30 » as « 19 h 30 », and « 1000 » or « 1,000 » as « 1 000 ». Its `synonyms`, the lesson's other accepted translations of that phrase and the other forms from `tools/sentence_*.tsv`, count in full. A typo makes the answer close, but only when its figures are the card's: « 9 h 30 » for « 8 h 30 » is wrong. The answer underlines the typed words that differ (`SentenceDiff`). Browse, word taps, and the Anki export of all words leave sentence cards out.

**Listening cards** (`Direction.Listening`, `audio_fr` in backups) play the French and ask for its meaning. When the learner answers by typing, they ask for the French itself. The setting **Listening cards** (`listeningCards`, key `listening_cards`) is off by default. The direction is in `Settings.studyDirections` only while it is on.

- Cards in that direction exist only while the setting is on. Turning it on calls `StudyRepository.addListeningCards`, which gives every entry one. The new card takes the flag and priority of the word's French to English card, except Not sure, which is about the word's first card. While the setting stays on, a deck update, a restore, or a new card of the learner's own adds them again. Turning it off keeps them, with their progress.
- `CardDao.fresh` offers a word's listening card only once another of its cards was started on an earlier study day, by being introduced or sorted in Easier words, and has no flag. For a word sorted as Not sure, that means once it has settled. The easier words mixed into a session never include one.
- Room stores directions by name, so the new direction needed no migration.
- **Can't listen? Show the word** on the card shows the text for that one answer.
- Some words sound like others. The list is in `homophones.json`, read through `AnswerWords.homophones` only when a session has listening cards. The card says so, with the word's part of speech, and the answer lists the others. In dictation, `AnswerChecker.checkHeard` counts one of them as heard right (`Verdict.SameSound`).
- A word spelled like another listed card, such as *avoir* the verb and the noun, gets the same line and part of speech. `AnswerWords.spelledLikeAnother` finds those.
- The voice reads a card without its notation (`Punctuation.spoken`, used by `Speaker.speakable`). The checker takes an answer typed that way, so *ami, amie* and *parler à quelqu'un* are heard right for *ami / amie* and *parler à qqn*.
- Dictation asks for the article only when **Nouns with un or une** has it spoken.

The scheduler comes from `StudyRepository.scheduler`. **Count time in study days** (`studyDayIntervals`) is on by default. With it on, the time since a card's last review is counted in study days, as Anki does. A review at 10 p.m. and the next one at 8 a.m. are then a day apart. By the clock they are ten hours apart, and the second would count as a same-day review. With the setting off, the exact time counts. Either way, a card given three days comes back on the third study day after its review, at the same time of day (`StudyDay.after`). A night when the clocks change has 23 or 25 hours, so that time moves by up to an hour to keep the card on its day. FSRS adds some fuzz to each interval. It is seeded from the card's id, direction, and review count (`StudyRepository.seed`), so the interval under each button is the one the card then gets. The three passing buttons share one draw, which keeps Hard no longer than Good and Good no longer than Easy.

`StudyViewModel` drives the screen. It shows a card and checks typed answers with `AnswerChecker`. It previews the next interval for each rating, and writes the review and the new card state. Undo takes back answers and the marks **I know it**, **Not sure**, and **Don't show again**, from the last one made to the first. It passes over one whose card has changed since, for example on its word's page.

A mark changes every card of a word, and Not sure can move a new one into review. So `StudyRepository.mark` returns the cards as they were (`MarkUndo`), and `undoMark` puts them all back as long as none has changed since. The session puts the word's other cards back in their places in the queue.

`SessionCards` holds the order of the session: which card comes next, when one comes back, what undo puts back, and the new words and the ones answered Again for the page the session ends or waits on. It saves nothing and is given the time, so `SessionCardsTest` checks it without a screen.

- `AnswerChecker` counts 1990 reform spellings as right through `ReformSpelling`, like the conjugation, trainer, and Common mistakes checks.
- A typed English answer is checked against the card's meanings and its `accept` answers, which the card doesn't show. `AnswerChecker.checkEnglish` names the meaning that matched, and the card's first meaning when an `accept` answer did.
- For a French answer it also gets `AnswerWords.sameMeaning`: the other cards with the same first meaning and the same `WordKind`. So *aimable* works for *gentil*, but the noun *boisson* doesn't work for the verb *boire*, even though "to drink" and "drink" are one key.

A card in its learning steps comes back only once its step is over, so the time under each rating button is when it really returns. Until then the rest of the session goes first. If only such cards are left, the screen says when the next one comes back. It offers **Study them now**, which goes through all of them without waiting (`studyAhead`), and **Stop for now**.

While a card is shown, the view model watches its rows in the database. A change made on the word's page shows at once, whether it's a flag, a reset, an edit, a note, or deleting the learner's own card. Grading never writes back the state from before.

A learner who has done the day's cards can take a few more from the same queue. `StudyRepository.buildSession` takes an `Extra`: reviews the daily maximum held back (`MORE_REVIEWS`, 20 at a time), or new cards past the day's allowance (`MORE_NEW`, 5 at a time). They come in the order the queue would have brought them anyway. Nothing is stored and no setting changes, so the next day starts from the usual limits, and new cards stay paused while reviews are held back.

`TodayProgress.more` decides what can be offered: nothing while cards of the day are still ready, then the held-back reviews, then new cards.

- The end screens of a session offer the next batch, with the day's goal as Today shows it. `StudyViewModel.more` adds it to the session in place.
- Once the day's cards are done, Today offers the next batch too: **Learn 5 more**, or the reviews the daily maximum held back. `StudyRoute.more` opens the session on it.
- Cards in a step come back between the extra cards as they come due.

Today's new cards are counted only up to the day's allowance and one batch of extra cards (`observeFreshCount` takes a `limit`). So `newBeyond` says whether there are more, not how many. A word whose other direction is due for review today isn't promised as a new card, since the session leaves it for another day. The count runs again after every answer, and reading every new card each time was the slowest part of it.

The streak on Today reads only the reviews after the last day the goal was checked (`ActivityProgress.GOAL_CHECKED`). The days before are in `goal_days`. The Progress screen still reads every review, for its totals.

`TodayProgress.dueNow` counts every card to review today. `waiting` counts those of them in a learning step that isn't over (`StudyRepository.observeStepsWaiting`, which emits again as each step ends). Today counts only the cards a session shows at once (`dueReady`), so **Study** doesn't open onto a countdown. The widget and the reminder keep the full count, apart from the days after a break.

The keyboard button in the top bar switches between flipping and typing (`settings.answerMode`), for this session and the next. On a narrow page, it and the report flag are lines of the bar's menu (⋮, or ⋯ on an iPhone), which leaves room for the session's progress.

`StudyRepository.buildSession` returns the queue with the ids of the easier words it mixed in. A new card from that set carries an **Easier word** chip. Tapping the chip explains why the word is there and offers to stop. **I know it** beside it marks the word as known and moves on. The same switch is in the menu (`StudyViewModel.setMixEasier`). Turning it off changes the setting, and the easier words still queued in the session leave it.

Flags are applied in `StudyRepository.setFlag`:

- Mastered raises stability to at least 180 days and fuzzes the interval like any other.
- Shaky sets stability to 3 days and makes the card due in one to three days.
- Ignored takes the card out of every queue until the learner asks for the word on purpose. `StudyRepository.prioritise`, behind every **Add to my cards** and **Add** button, takes the mark off.

Both spreads use the card's seed, so a long sorting session doesn't bring every word back on the same day. A shaky card loses the flag once its stability passes 21 days. A mastered card loses it when it is forgotten (rated Again).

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
- After 14 study days of waiting (`AfterBreak.ASK_DAYS`), **Next for you** asks whether new words should come back. **Not yet** asks again 14 days later (`newWordsLater`, key `new_words_later`), and so does choosing the wait during a break. **Yes, bring them back** starts two new cards a day for each 25 of the daily goal, from one to five, or the learner's own number when it is lower (`AfterBreak.few`). In simulations of six months, someone who does 25 cards a day keeps a pile of about the same size with two new cards a day. With five, the pile doubles. They come within the first batch, so its size stays the same (`AfterBreak.order`). Without that they would be spread over the whole pile and come weeks late. The yes is kept as the break it was given for (`newWordsBack`, key `new_words_back`), so a later break asks anew. For someone who goes away again before this one is over, that is from their first answer. It also lifts the pause of the daily maximum during that break. The usual number returns when the break ends.

`newWaitAfterBreak` is null for someone who used the app before 2.0.0. Their new words come as before, until **Next for you** asks them, the first time the answer would change something. It is on for new learners.

For everyone else, the queue is as described above.

## Sorting easier words

`TriageScreen` pulls entries below the learner's level, 50 at a time. They are words that have never been touched: no reviews, no flag, and no priority. The level just below comes first, starting with its rarest words, since those are the likeliest gaps (`CardDao.untriaged`). In each level, the other region's words come last. Each answer maps to an existing action:

- Learn it gives the card priority 1.
- Not sure marks it shaky.
- I know it marks it mastered, so it comes back every few months.
- Don't show again marks it ignored.

Words are read aloud when shown, unless autoplay is off. The last 50 choices are kept in `TriageHistory`, a small preferences file, so Undo still works after the screen is closed and reopened. Undo puts the cards back to new and skips a word that has been studied since. The screen also offers the mix-into-new-cards switch.

`PickWordsScreen` shows the same untouched easier words as a scrollable list. It opens from two places: **Pick from a list** (the list button in the sorting screen's top bar) and Today's offer to mark a level's words as known, which opens the list on that level with its words ticked. `CardDao.untriagedWords` gives one row per entry with its term, gloss, and level. A search field and level chips filter the list.

The learner ticks words, or uses **Select all** to take every word the search and level chips leave. Then one action applies to all of them: **Learn**, **I know them**, or **Don't show again**. It is saved in one database transaction (`StudyRepository.prioritiseAll` or `setFlagAll`), like the other buttons that add many words at once. These go through the same `TriageHistory`, so the snackbar's Undo and the sorting screen's Undo both work.

Tapping a word outside its box opens its page, as in Browse. The list loads again on return, since the word may have been started or sorted there. Back on the sorting screen, words sorted in the list meanwhile are taken out of its queue (`TriageViewModel.dropSorted`).

## Words known and words started

The app asks two questions about a word that look alike and aren't the same.

**Is it known?** It is once it is marked **I know it**, or once answers took one of its cards past its first steps (state `Review` or `Relearning`, and answered at least once). A word counts once however many cards it has, and forgetting a card later doesn't take it off. A word marked **Not sure** or **Ignored** isn't known. The rule is written once in SQL, beside `CARD_SUMMARY` in `Daos.kt`, and `EntryRow.known` says the same for a row already read. Everything that shows a number of words to the learner uses it:

- the levels on Progress and the **Words known** goal (`CardDao.observeLevelProgress`, `Overview.wordsKnown`)
- "You know 3 of 12 words" on a lesson (`DeckRepository.knownAmong`)
- the status of a word in Browse (`EntryRow.status`)

Sorting a word as Not sure puts a mark on each of its cards, and the mark goes card by card as they settle. The word counts as Not sure until the first of them has. A card in a direction the learner doesn't study, or no longer studies, never settles, and would otherwise keep the word out for good.

Marking a new word puts its cards in review at once, and they stay there when the mark is taken off. The word is then being learned, and is known once it has been answered.

`StatsRepository.learned` lists the words that became known by study on any run of study days, each with its day, and `Overview.learnedLately` counts those of the last seven. A word belongs to one day only: the first on which one of its cards got past its first steps. The day comes from the reviews, which say what state a card was in before each answer. A word marked **I know it** has no such day, and neither has one that skipped the first steps by being sorted as Not sure, so they aren't listed. A word that was reset belongs to the day it was learned again.

**Has it been started?** It has once any of its cards isn't new or is marked **I know it**. That is a lower bar, and it decides what the app does rather than what it shows: which words are underlined, which lesson fits best, which words a lesson adds, what counts as a new word at the end of a session, and when to offer the next level (`DeckRepository.startedAmong`, `observeStartedIds`, and `CardDao.levelStarted`).

## Offers

`StudyRepository.offer` returns the one thing worth suggesting now, or null:

- `Offer.HigherLevel`, once the learner has started 80 % of the words of their level (`MOST_OF_A_LEVEL`). It names the first level above with fewer started than that.
- `Offer.KnownWords`, when they knew each of the last ten words of an easier level at once (`KNOWN_RUN`), by an Easy rating or by marking it as known, and at least 20 are left to check (`WORTH_MARKING`). It opens `PickWordsScreen` on that level with every word ticked.

`Offers` (`ui/components/Offer.kt`) keeps it for a screen, and Today shows it as the first choice under **Next for you**. The Lessons tab shows only the level, as an `OfferRow`. An offer turned down is kept in `Settings.declinedOffers` (key `declined_offers`, in backups) and isn't made again. The list of known words adds its own once words of that level are marked there, since those left unticked are the ones to learn. Undo takes it out, unless an earlier batch had added it. Moving up changes `startLevel`, as Settings does. Either way `levelChanged` gives a priority to the other direction of the words already started, since cards below the learner's level otherwise wait for last.
