# Architecture

This page is a map of the code for anyone changing it. [DESIGN.md](DESIGN.md) gives the reasons behind what it does.

## Modules

- `core`: a Kotlin Multiplatform module with no Android in it. It holds the FSRS scheduler, answer checking, the deck model and parser, lessons, reading, common mistakes, the le or la trainer, the word finder, the verb conjugator, the backup format, content IDs and the rules for merging moved progress, and the Anki exporter. `commonMain` can't use Java or Android APIs. The two things that need the JVM, removing or joining accents and backup encryption, are in `jvmMain`, and their iOS versions are in `iosMain`. The JVM target serves Android and the desktop. The iOS targets are only set up when Gradle gets `-Pouilearn.ios=true`. `./gradlew :core:jvmTest` runs the tests, including those that validate the bundled decks and check every content ID. [PORTING.md](PORTING.md) explains the split.
- `data`: a Kotlin Multiplatform module with Android and JVM targets, plus iOS targets with the same property. It holds the learner's data: the Room database (entities, DAOs, and migrations), the repositories, `SettingsRepository` on DataStore, backups, the progress stores, and `IdUpdater`. It has no Android in `commonMain`. The platform gives it a database builder (`openDatabase` in the app), an `AssetLoader`, and a `DocumentFiles`. On Android, Room opens the same `ouilearn.db` file as before, through the platform's SQLite. `./gradlew :data:jvmTest` runs its tests on the desktop JVM with the bundled SQLite driver, which the desktop app uses too.
- `ui`: a Kotlin Multiplatform module with the same targets as `data`, for what the screens share. It holds every screen, its view model, and the navigation (`OuiLearnNavHost`), as well as the theme and the shared parts of the screens in `ui/components`. Every interface string is here as a Compose Multiplatform resource (`ui/src/commonMain/composeResources`, read through the generated `Res` class in `app.ouilearn.ui.res`). Its `commonMain` has no Android in it. The wallpaper colours and the system's animation setting are `expect` functions in `theme/Theme.kt`. What else depends on the system is in `ui/platform`: dates and times in the interface's locale, file and folder pickers, the notification permission, system settings, keeping the screen on, and the back gesture. `./gradlew :ui:compileKotlinJvm` builds the desktop side.
- `app`: the Android app. It has `OuiLearnActivity`, `AppContainer`, WorkManager for reminders, the widget, speech, and sounds. It also has the Android pieces of the data layer:
  - `openDatabase`, `AndroidAssets`, `AndroidDocumentFiles`, and the DataStore files
  - `AndroidKeyValueStore`, the small preference files behind `TriageHistory`, `LastActivity`, `ReadingPositions`, `ConjugationSetup`, and `PhraseSetup`
  - `ProgressMove`, for progress from versions that kept it in preference files
  - automatic backups
- `desktop`: the desktop app for Linux, Windows, and macOS, on Compose Multiplatform for desktop.
  - `Main.kt` finds the data folder (`DataFolder`), takes the single-instance lock, and opens the window.
  - `DesktopContainer` is the desktop `AppContainer`, with the database on the bundled SQLite driver and the small preferences as JSON files (`FileKeyValueStore`, in `data`).
  - `DesktopWindow.kt` adds the menu bar, the optional tray icon (`DesktopTray.kt`, and on Linux a StatusNotifierItem over D-Bus, `StatusNotifierTray`), and the saved window place (`WindowPlace`).
  - `Languages` keeps the interface language and spelling and applies them through the default locale. The window, its menus included, redraws in the new language (`Languages.shown`). The locale always has a country (`fr-FR` for Français (France)), because Java takes the first day of the week from it.
  - `DesktopSpeaker`, `DesktopSounds`, `DesktopReminders` (notifications through `Notifier`), and `DesktopBackups` stand in for the Android services.
  - In the Microsoft Store copy, `StoredBackupOffer` remembers the one-time offer of daily backups that `BackupOfferDialog` makes after setup (`AppServices.backupOffer`).
  - The deck files and sounds come from the app module's assets, so both apps ship the same content. Packaging is in `desktop/packaging` and described in [DESKTOP.md](DESKTOP.md). `./gradlew :desktop:jvmTest` runs its tests, including one that opens the screens on a fresh data folder.
- `ios` and `ios/App`: the iPhone and iPad app, only built with `-Pouilearn.ios=true`. The `ios` module is the app's Kotlin side. `IosContainer` opens the learner's data in Application Support through `AppData`, with `IosSpeaker`, `IosSounds`, and `IosBackups`. `OuiLearnApp` is what Swift calls to start it and get the screens. The module builds the `OuiLearnKit` framework, which the SwiftUI app in `ios/App` links. That app also gives Kotlin `CryptoKitCipher` for encrypted backups. The Today widget is a second small program inside the app (`ios/Widget`, with `ios/Shared`) that shows a file the app writes for it. The Xcode project is generated from `ios/project.yml`. [IOS.md](IOS.md) describes the build.

There is no dependency injection framework. `AppData` in `data` builds the repositories and progress stores once, over the files a platform opens for it. It also holds what every platform does with them: the start-up steps, restore, reset, and the lock that keeps a backup from reading the database while it is replaced. It implements `DataServices`.

`AppServices` in `ui` adds what the platform provides: speech, sounds, automatic backups, and launcher icons. `AppContainer` on Android, `DesktopContainer` on the desktop, and `IosContainer` on iOS implement it, and hand the `DataServices` part on to their `AppData`. The platform provides it to the screens as `LocalAppServices`. Screens create their view models through `appViewModel { services -> … }`, passing each view model only the repositories it uses. View models don't hold the services or read platform resources. A message for the screen is an enum (for example `SettingsMessage`) that the screen turns into text.

## Data

### Decks on disk

`app/src/main/assets/deck/` holds the bundled content:

| File | What it is | Made by |
| --- | --- | --- |
| `index.json` | List of decks and their versions | by hand |
| `core.json` | Hand-written expressions (idioms among them), constructions, linking words, and beginner essentials | by hand |
| `frequency.json` | The word list: about 19,700 cards for the most frequent lemmas of Lexique | `tools/build_frequency_deck.py` |
| `sentences.json` | Lesson key phrases and corrected Common mistakes examples, as cards | `tools/build_sentences.py` |
| `topics.json` | Topic lists and topic-only cards | `tools/build_topics.py` |
| `situations.json` | Situations for **Learn** → **Situations** | by hand |
| `lessons.json` | Lessons for **Learn** → **Lessons** | `tools/build_lessons.py` from `tools/lessons/` |
| `reading.json` | The texts of **Learn** → **Reading**, with their notes, glossaries, and questions | `tools/build_reading.py` from `tools/reading/` |
| `grammar.json` | Meanings of the small grammar words, shown when one is tapped | by hand |
| `forms.json` | Inflected forms of the deck words, so any word in a sentence can be tapped | `tools/build_forms.py` from Lexique |
| `homophones.json` | Deck words that sound like other words, for listening cards | `tools/build_homophones.py` from Lexique |
| `differences.json` | One line on what tells words with the same English apart | by hand |
| `mistakes.json` | Common mistakes, their explanations and drills | by hand |
| `gender.json` | Endings, exceptions, and words that change meaning, for Le or la | by hand |
| `vocabulary_check.json` | The words of the vocabulary check in setup | `tools/build_vocabulary_check.py` |
| `ids.json` | Content IDs that were renamed or retired | by hand |

The format and the build steps are in [CONTENT.md](CONTENT.md).

### Install and update

On every start, `AppData.start()` first runs `IdUpdater.update()` (see below), then calls `DeckRepository.installBundledDecks()`. Once the decks are ready, `OwnCards.refreshSearchTexts()` rewrites the stored search text of the learner's own cards where an earlier version normalised it another way. If an update of the decks fails, on a full disk for example, the cards already there stay in use and the next start tries again. All of it runs in the background. `OuiLearnApp` calls it on Android, and `DesktopContainer` and `IosContainer` on the others.

`DeckInstaller` updates each deck whose version in `index.json` is newer than the one recorded in settings:

- It writes every entry that is new or differs from the stored one. An unchanged entry keeps its row, `updatedAt` included.
- It creates the entry's French to English and English to French cards if they are missing, and its listening card while listening cards are on.
- It replaces the topic links. Only the topics deck has any, so a topic taken out of it loses its links.
- It deletes entries that left the deck, but only if the learner never studied, flagged, or prioritised them and wrote no note on them.

It never writes to existing cards or reviews. Screens that need the cards wait for `deckReady`.

`data/src/jvmTest/.../DeckInstallerTest.kt` checks that an update keeps scheduling state and flags, and carries every change to an entry while leaving the unchanged ones. It also checks that it removes only entries the learner never touched, and replaces topic links.

### Learner data and IDs

Progress points at content by ID, so an ID that has shipped keeps its meaning for good. `tools/known_ids.txt` records every ID there has been, and `deck/ids.json` lists those that left, either renamed to their replacement or retired. `IdRegistryTest` checks both against the decks. `IdUpdater` reads `ids.json` (through `ContentRepository.idChanges`) on every start and after a restore. It moves cards, reviews, notes, missed genders, the sorting history, lesson scores, and settings from renamed IDs to the current ones. When both IDs hold progress, it merges them with `ProgressMerge` from core. When there is nothing to move it runs a few small queries and writes nothing. If it fails, the decks still install, and it runs again on the next start.

[DATA.md](DATA.md) describes every piece of learner data, where it lives, the backup format, and the rules for changing any of it.

### Database (Room)

| Table | Key | Holds |
| --- | --- | --- |
| `entries` | `id` | One row per entry, with the columns queries filter on (deck, type, level, region, rank) and the full entry as JSON |
| `cards` | `entryId`, `direction` | FSRS state (stability, difficulty, due, state, step), flag (none, shaky, mastered, ignored), priority |
| `reviews` | autoincrement | Every review: rating, time taken, state before, and resulting interval. Used for stats and streaks |
| `entry_topics` | `topic`, `entryId` | Which entries belong to which topic, across all decks |
| `notes` | `entryId` | The learner's own note on a card. Bundled cards can have one too; deck updates never touch it |
| `lesson_records`, `lesson_marks` | `lessonId` | Each lesson's best run, and lessons marked done or not done by hand (`LessonProgress`) |
| `gender_missed` | `entryId` | Nouns missed in Le or la, with `seq` for their order (`GenderHistory`) |
| `activity_counts` | `name` | Practice totals, today's routine counts and their day (`ActivityProgress`) |
| `readings_done`, `readings_today`, `routine_days` | `readingId`, `day` | Texts read, texts opened today, and study days with the whole routine done |
| `goal_days` | `day` | Study days on which the daily goal was met, as they happened (`ActivityProgress`) |

The progress stores in the last five rows (`data/Progress.kt`) answer from memory. They save in the background through `ProgressWriter`, one save at a time and in order.

`ProgressWriter` is also the `Saver` that `StudyRepository`, `DeckRepository`, and `SettingsRepository` save the learner's changes through. It keeps a change that can't be saved and tries it again ([DATA.md](DATA.md#when-a-change-cant-be-saved)). A new kind of change goes through `saver.save` too. Its block may run a second time, so one that adds a row first looks whether it is there. What the app notes for itself, such as the time of the last backup, uses `SettingsRepository.record`, which fails at once instead.

A restore, a reset, or `IdUpdater` writes the stores' tables inside its own transaction through `Progress.replacing`. That waits for earlier saves and reads the stores back afterwards.

`RouteScreen` shows every page under `UnsavedNotice`, on every platform. The notice reads `DataServices.unsaved`, and its **Try again** calls `retryUnsaved`.

Room runs as Kotlin Multiplatform code in `data`. KSP generates the database for each target (`kspAndroid`, `kspJvm`, and the two iOS ones), and `@ConstructedBy(OuiDatabaseConstructor::class)` points Room at the generated constructor on each one.

`OuiDatabase.configure` adds what every copy of the database needs, today the hand-written migrations. So a platform only chooses where the file lives and which SQLite driver opens it:

- `openDatabase` in the app uses `Room.databaseBuilder(context, …)` and Android's own SQLite.
- The desktop app opens `ouilearn.db` in its data folder with the bundled driver (`DesktopContainer`).
- The `data` tests use `Room.inMemoryDatabaseBuilder` with the bundled driver (`TestData.kt`).

The desktop and iOS wrap the bundled driver in `OuiDatabase.limitWal`. It sets a 512 KB `journal_size_limit` (`WAL_LIMIT_BYTES`) on every connection it opens, so the write-ahead log shrinks back after the first install instead of staying at about 14 MB beside the database. The limit belongs to each connection, and Room's open callback sees only the first one, often a reader. Android's own SQLite has the same limit already.

DAOs are `suspend` functions or return a `Flow`, as Room requires outside Android. A write of more than one statement goes through `OuiDatabase.writeTransaction` (`db/Transactions.kt`). It takes the writer connection and runs the block in one immediate transaction, and DAO calls inside it join that transaction.

Schemas are exported to `data/schemas/`. There is deliberately no destructive fallback. If Room can't migrate a database, it refuses to open it rather than wipe it. To change an entity:

1. Bump `OuiDatabase.VERSION`.
2. For additive changes (a new table, or a new column with a default), add `AutoMigration(from = old, to = new)`. For renames and data moves, add a `Migration` to `OuiDatabase.MIGRATIONS`.
3. Build once and the new schema appears in `data/schemas/`. Commit it. CI fails if you forget.

`MigrationTest` rebuilds every old schema from those files and fills it with a studied card and a review. It then opens the database with the current code and checks the progress is still there. It lives in the app and runs under Robolectric, because it builds the old schemas with Android's SQLite.

### Settings

`Settings` is one immutable data class, stored in DataStore by `SettingsRepository`. Every setup answer is a field here, so the setup screen and the Settings screen write the same values. Backups include the settings, except for keys that belong to the device: installed deck versions and automatic backup state. Each field has one line in `StoredSettings.kt`, which gives its key and is all that saving, loading, backup, and restore need. `SettingsRepositoryTest` fails for a field without one.

## Studying

`DeckRepository` reads entries, notes, and topics, and installs the bundled decks. The rest of what the app asks of the words is in five parts it holds:

| Part | What it answers |
| --- | --- |
| `deck.finder` (`WordFinder`) | Words in running text, and the texts and lessons that use a word |
| `deck.answers` (`AnswerWords`) | Other words a typed or heard answer can be |
| `deck.trainers` (`TrainerWords`) | Nouns, verbs, phrases, and situations for the trainers |
| `deck.own` (`OwnCards`) | The learner's own cards |
| `deck.search` (`SearchTexts`) | The text Browse searches |

A list worked out from every card is kept in `KeptLists` until the cards change. Anything that changes entries calls its `clear()` once the change is saved.

`StudyScope` is what the learner studies, by their settings: directions, levels, card types, regions, decks, and topics. The counts on Today and the session both read cards through it, so they follow the same rules.

`StudyRepository.buildQueue` assembles a session:

1. Cards in learning or relearning that are due, in due order. These are never cut by the review limit.
2. Review cards due by the end of the study day, up to the daily review limit, shuffled. The study day starts at a set hour, 4 a.m. by default. Only reviews of graduated cards count against the limit, so the steps of new and forgotten cards don't use it up.
   - Only one direction of a word is studied per day, so one card doesn't give away the other's answer. A review card waits while the word's other direction is in its learning steps. It also waits if the other direction was already reviewed that day, even in an earlier session. If both are due, one is picked and the other comes on a later day.
3. New cards, up to what is left of the daily allowance, spread evenly between the reviews.
   - **Pause new cards while reviews are waiting** (`pauseNewWhenBehind`) is on by default. With it on, there are no new cards on a day when more review words are due than the review limit leaves room for (`StudyRepository.observeBehind`). A backlog then shrinks instead of growing. Today's count follows the same rule and says why. A session started from the Topics screen still gets its new cards.
   - A word isn't introduced if its other direction is already in the session, or was introduced or reviewed earlier that day.
   - When both directions are studied, new cards take turns: a word already met in the other direction, then a word not met yet. Neither waits behind a long list of the other, in either order of new cards. With one new card a day, each gets a day in turn.
   - Only a card seen for the first time counts against the allowance. A word sorted as Not sure or I know it was never introduced, so its later reviews don't use up new cards.
   - If **Mix easier words into new cards** is on, up to `easierPerDay` of those slots go to unsorted easier words. These come from the same pool as the sorting screen, in the same order. One answered Again gets a priority, so its card in the other direction follows (Undo takes that back too).

The day's counts run from the start of the study day to its end, not to the end of time. They cover cards introduced, reviews against the limit, and reviews towards the goal. A clock that was ahead for a while can leave reviews and cards dated later, and so can a backup from such a device. Those count on the day they are dated. They don't use up today's new cards and reviews, and they don't make today's goal look met.

New cards are sorted in this order:

1. Cards the learner added on purpose. **Learn** when sorting sets `priority`, and so does **Add to my cards** in a lesson, a text, a situation, or on a word's page.
2. The learner's own cards.
3. Cards at or above the learner's level.
4. Level.
5. Focused topics.

Within that, **New card order** (`Settings.newCardOrder`) decides.

- **Common words, with expressions mixed in** (`ByLevel`) is the default. It reads the core deck's expressions and idioms apart from the other words (`CardDao.fresh` with `PART_PHRASES` and `PART_WORDS`). Then `mixPhrases` mixes them level by level, so one new card in `phraseEvery` is an expression or idiom. That's one in 5 by default, and the learner can set 2 to 10. Words come by frequency rank. The first phrases and the numbers have a rank of their own, in the order CONTENT.md gives. Entries without a rank come in a fixed shuffled order taken from their row number, not alphabetically. The mix counts the words and expressions the learner has already started at each level (`CardDao.startedByLevel`), so it carries on across sessions. A learner who is behind on expressions gets one at once and then the usual mix. A learner at A1 who has started no words opens with eight cards of the core deck (`OPENING_PHRASES`), its first phrases and numbers in turn. They are lent from the mix, so the other words then come alone until it has caught up.
- **Random within each level** (`Random`) shuffles each level's cards together.

Cards from the topics deck only appear if their topic is focused.

Entries marked `unlisted`, such as swear words and the letter a, never come up as new cards. They don't appear in levels, topics, sorting, or Le or la either. Their reviews pause unless the learner gave them a priority. Browse shows them only once started, or when the whole word or one of its meanings is searched for.

- A few letters that only begin one of their forms don't count, so *put* doesn't show *putain*. `WordMarker.lookup` reports those ids in `partial`.
- Browse lists an unlisted word through one of its forms only when the search is a whole form and no listed word has that form. *Fous* is the plural of *fou*, so it doesn't show *foutre*.

A card with a priority skips the level, type, region, deck, and topic filters, since the learner asked for it. Once learned, it keeps coming back for review, even if it belongs to the region the learner doesn't study.

A session started from the Topics screen is limited to that topic's cards and gets at least 10 new cards.

When the learner doesn't study the other region (`Settings.excludes`), its words still show in Browse and in a topic's word list, which reads every region. They carry an Excluded tag, and `EntryRow.priority` tells an included word apart. Including one gives it a priority. **Exclude it again** on its page sets the priority back to 0 (`StudyRepository.unprioritise`). Ignored words show in topic lists with their tag. The topic list's **Add 5 to study** button leaves out both kinds.

A lesson's key phrases are cards too, and so are the right examples of each Common mistake. They are entries of type `Sentence` in `sentences.json`, built by `tools/build_sentences.py`. The first tag is the lesson's ID, or `mistake:` and the mistake's ID. These cards never come up as new cards on their own.

- **Sentences as cards** (`Settings.lessonCards`, key `lesson_cards`) is on by default. When a run of a lesson earns two stars (`Lessons.DONE_STARS`) and the setting is on, `StudyRepository.addLessonSentences` gives the lesson's untouched sentences a priority. From then on they are in the one queue like any word.
- A Common mistakes drill answered wrong, and not counted as right after all, does the same for that mistake's sentences when the learner moves on (`addMistakeSentences`).
- `AppData.addPassedLessonSentences` adds the sentences of every passed lesson while the setting is on. It runs when a start installs or updates the sentences deck (`installBundledDecks` returns the IDs of the decks it installed), after a restore, and when the setting is turned on. Lessons passed before an update or in a backup aren't left out that way. Sentences already started, flagged, or queued are skipped. It doesn't run on every start, because that would put back a sentence the learner took out of their new cards with Exclude again on a sentence from the other region.
- With the setting off, `CardDao.fresh` and `observeFreshCount` start no sentence cards (`sentences = false`). The queued ones keep their priority for when it's back on.

In a session, sentences take at most a third of the day's new cards (`StudyRepository.SENTENCE_SHARE`). The rest wait, so a day of lessons doesn't hold back new words for days. Queued sentences sort ahead of ordinary words in `CardDao.fresh`, whose result is limited. When the cards asked for may have filled it, `buildSession` reads the words again without sentences and puts the ones not yet in after the first rows. That way the words keep coming however many sentences wait.

`AnswerChecker.checkSentence` checks a typed sentence word for word and ignores punctuation. It reads « 19h30 » as « 19 h 30 ». Its `synonyms`, the lesson's other accepted translations of that phrase and the other forms from `tools/sentence_*.tsv`, count in full. A typo makes the answer close, but only when its figures are the card's: « 9 h 30 » for « 8 h 30 » is wrong. The answer underlines the typed words that differ (`SentenceDiff`). Browse, word taps, and the Anki export of all words leave sentence cards out.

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

`StudyViewModel` drives the screen. It shows a card and checks typed answers with `AnswerChecker`. It previews the next interval for each rating, and writes the review and the new card state. Undo passes over an answer whose card has changed since, for example one marked on its word's page.

`SessionCards` holds the order of the session: which card comes next, when one comes back, what undo puts back, and the new words and the ones answered Again for the page the session ends or waits on. It saves nothing and is given the time, so `SessionCardsTest` checks it without a screen.

- `AnswerChecker` counts 1990 reform spellings as right through `ReformSpelling`, like the conjugation, trainer, and Common mistakes checks.
- A typed English answer is checked against the card's meanings and its `accept` answers, which the card doesn't show. `AnswerChecker.checkEnglish` names the meaning that matched, and the card's first meaning when an `accept` answer did.
- For a French answer it also gets `AnswerWords.sameMeaning`: the other cards with the same first meaning and the same `WordKind`. So *aimable* works for *gentil*, but the noun *boisson* doesn't work for the verb *boire*, even though "to drink" and "drink" are one key.

A card in its learning steps comes back only once its step is over, so the time under each rating button is when it really returns. Until then the rest of the session goes first. If only such cards are left, the screen says when the next one comes back. It offers **Study them now**, which goes through all of them without waiting (`studyAhead`), and **Stop for now**.

While a card is shown, the view model watches its rows in the database. A change made on the word's page shows at once, whether it's a flag, a reset, an edit, a note, or deleting the learner's own card. Grading never writes back the state from before.

A learner who has done the day's cards can take a few more from the same queue. `StudyRepository.buildSession` takes an `Extra`: reviews the daily maximum held back (`MORE_REVIEWS`, 20 at a time), or new cards past the day's allowance (`MORE_NEW`, 5 at a time). They come in the order the queue would have brought them anyway. Nothing is stored and no setting changes, so the next day starts from the usual limits, and new cards stay paused while reviews are held back.

`TodayProgress.more` decides what can be offered: nothing while cards of the day are still ready, then the held-back reviews, then new cards.

- The end screens of a session offer the next batch, with the day's goal as Today shows it. `StudyViewModel.more` adds it to the session in place.
- Today's button turns into **Keep going** once the day's cards are done. `StudyRoute.more` opens the session on the next batch.
- Cards in a step come back between the extra cards as they come due.

Today's new cards are counted only up to the day's allowance and one batch of extra cards (`observeFreshCount` takes a `limit`). So `newBeyond` says whether there are more, not how many. The count runs again after every answer, and reading every new card each time was the slowest part of it.

The streak on Today reads only the reviews after the last day the goal was checked (`ActivityProgress.GOAL_CHECKED`). The days before are in `goal_days`. The Progress screen still reads every review, for its totals.

`TodayProgress.dueNow` counts every card to review today. `waiting` counts those of them in a learning step that isn't over (`StudyRepository.observeStepsWaiting`, which emits again as each step ends). Today's button counts only the cards a session shows at once (`dueReady`), so it doesn't open onto a countdown. The widget, the reminder, and the tablet's **To review** square keep the full count.

The keyboard button in the top bar switches between flipping and typing (`settings.answerMode`), for this session and the next. On a narrow page, it and the report flag are lines of the bar's menu (⋮, or ⋯ on an iPhone), which leaves room for the session's progress.

`StudyRepository.buildSession` returns the queue with the ids of the easier words it mixed in. A new card from that set carries an **Easier word** chip. Tapping the chip explains why the word is there and offers to stop. **I know it** beside it marks the word as known and moves on. The same switch is in the menu (`StudyViewModel.setMixEasier`). Turning it off changes the setting, and the easier words still queued in the session leave it.

Flags are applied in `StudyRepository.setFlag`:

- Mastered raises stability to at least 180 days and fuzzes the interval like any other.
- Shaky sets stability to 3 days and makes the card due in one to three days.
- Ignored takes the card out of every queue until the learner asks for the word on purpose. `StudyRepository.prioritise`, behind every **Add to my cards** and **Add** button, takes the mark off.

Both spreads use the card's seed, so a long sorting session doesn't bring every word back on the same day. A shaky card loses the flag once its stability passes 21 days. A mastered card loses it when it is forgotten (rated Again).

## Sorting easier words

`TriageScreen` pulls entries below the learner's level, 50 at a time. They are words that have never been touched: no reviews, no flag, and no priority. The level just below comes first, starting with its rarest words, since those are the likeliest gaps (`CardDao.untriaged`). Each answer maps to an existing action:

- Learn it gives the card priority 1.
- Not sure marks it shaky.
- I know it marks it mastered, so it comes back every few months.
- Don't show again marks it ignored.

Words are read aloud when shown, unless autoplay is off. The last 50 choices are kept in `TriageHistory`, a small preferences file, so Undo still works after the screen is closed and reopened. Undo puts the cards back to new and skips a word that has been studied since. The screen also offers the mix-into-new-cards switch.

`PickWordsScreen` shows the same untouched easier words as a scrollable list. It opens from the list icon in the sorting screen's top bar, or from **Pick from a list** on Today. `CardDao.untriagedWords` gives one row per entry with its term, gloss, and level. The term is swapped for the learner's regional form from `DeckRepository.regionalTerms`, which Browse and a topic's word list also use, there with that form's own gender (`EntryRow.shownAs`). A search field and level chips filter the list.

The learner ticks words, or uses **Select all** to take every word the search and level chips leave. Then one action applies to all of them: **Learn**, **I know them**, or **Don't show again**. It is saved in one database transaction (`StudyRepository.prioritiseAll` or `setFlagAll`), like the other buttons that add many words at once. These go through the same `TriageHistory`, so the snackbar's Undo and the sorting screen's Undo both work.

Tapping a word outside its box opens its page, as in Browse. The list loads again on return, since the word may have been started or sorted there. Back on the sorting screen, words sorted in the list meanwhile are taken out of its queue (`TriageViewModel.dropSorted`).

## Offers

`StudyRepository.offer` returns the one thing worth suggesting now, or null:

- `Offer.HigherLevel`, once the learner has started 80 % of the words of their level (`MOST_OF_A_LEVEL`). It names the first level above with fewer started than that.
- `Offer.KnownWords`, when they knew each of the last ten words of an easier level at once (`KNOWN_RUN`), by an Easy rating or by marking it as known, and at least 20 are left to check (`WORTH_MARKING`). It opens `PickWordsScreen` on that level with every word ticked.

`Offers` (`ui/components/Offer.kt`) keeps it for a screen, and `OfferRow` shows it on Today. The Lessons tab shows only the level. An offer turned down is kept in `Settings.declinedOffers` (key `declined_offers`, in backups) and isn't made again. The list of known words adds its own once words of that level are marked there, since those left unticked are the ones to learn. Undo takes it out, unless an earlier batch had added it. Moving up changes `startLevel`, as Settings does. Either way `levelChanged` gives a priority to the other direction of the words already started, since cards below the learner's level otherwise wait for last.

## Other pieces

- Common mistakes (`ui/mistakes`, `core/mistakes`): reads `mistakes.json`, shows the explanation and examples, and runs drills. A drill is a fixed set for one mistake, or a random mix of 12. `Mistakes.check` checks the answers. Every drill has a `why`, shown after answering whether the answer was right or wrong, and `MistakesTest` fails if one is missing.
- Le or la (`ui/gender`, `core/gender`): a lesson and rounds of 20 nouns.
  - The lesson lists the endings, the exceptions, and the words that change meaning, from `gender.json`.
  - Exceptions at C1 and C2 carry a `level` in `gender.json`. `GenderFile.withExceptions` leaves them out of the lesson and the rounds, and the sheet for an ending leaves out its C1 and C2 nouns, unless `Settings.genderAdvancedExceptions` (key `gender_advanced_exceptions`) is on. The key is only stored once the learner sets it. Until then, `genderAdvancedExceptionsOn` follows the level and is on from C1. The switch is on the Le or la page above the button that starts a round, in its info sheet, and in Settings.
  - `GenderTrainer.round` builds each round. Missed words, exceptions, and words that change meaning come first. Half of what is left comes from every noun up to one level above the learner's, and the rest from the most frequent nouns.
  - After each answer the trainer explains the ending rule and adds the ending's `note` where it has one (-eur, where meaning splits the words better than counting does). It flags exceptions. For a word that changes meaning with its gender, the meaning asked about stands out, and the sentence for the right gender is in bold (`boldPart`). For nouns where l' hides the gender, it suggests un or une.
  - **Add this ending to my cards** saves the rule as one of the learner's own cards, with a fixed id per ending (`DeckRepository.endingRuleId`), so adding it twice keeps one card. Those cards start with a hyphen (*-ence*). Browse leaves them out unless the **My cards** filter is on, and word taps never match them.
  - Missed words are kept in `GenderHistory`: the `gender_missed` table, newest last, 200 at most. They go into backups and Android's own backup, and Reset clears them.
- Conjugation (`ui/conjugation`, `core/conjugation`): endless practice of verb forms, opened from Today under Topics.
  - Verbs: `TrainerWords.conjugationVerbs` lists the listed, non-slang verbs at the learner's levels, most frequent first, from one decoded list per region. With Common verbs first it takes every level.
  - Questions: `ConjugationDrill` asks about a verb, a tense the learner picked, and a person. It uses `FrenchConjugator` for the French and `EnglishVerbGloss` for the English. It favours common verbs by taking the lower of two random positions.
  - **Common verbs first** (`ConjugationChoices.commonVerbs`) is on by default while the learner's level is B1 or below. With it on, one question in five uses one of the 50 most frequent verbs at any level. The others come from verbs up to B1, whatever levels the learner studies.
  - French answers: the drill checks them itself rather than with `AnswerChecker`, because a one-letter slip in an ending is the mistake being trained. It accepts the answer with or without its subject, and elle, on, or iel for il (elles or iels for ils). It also accepts the feminine and plural participles that être allows for that subject, and the other correct forms that `FrenchConjugator.alternatives` lists: *je paye* for *je paie*, the second conjugation of asseoir (*j'assois*), and *je puis*.
  - English answers take any subject and choice the translation lists, contractions, and the other ways to say a tense (`EnglishVerbGloss.alsoAccepted`). So *I am eating* is right for the present, *I was eating* and *I ate* for the imparfait, and *I just ate* for the passé récent. When the answer is one of these other forms, the feedback says **Also right** above the form it shows (`ConjugationDrill.isOtherForm`).
  - Wrong answers: for a wrong French answer, `ConjugationDrill.diagnose` says what it can tell. That can be the other auxiliary, a form that goes with other subjects, or the right person of another tense. For *monter* and the other verbs of movement, it adds that avoir is right with a direct object.
  - Verbs only used in the third person (*advenir*, *résulter*, *incomber*, *urger*, *échoir*, *éclore*, *seoir*, *s'ensuivre*) are asked for il and ils alone, and never in the imperative. *Renaître* is not asked in the compound tenses (`FrenchConjugator.compoundTensesUnused`). A verb that lacks some forms (*faillir*, *frire*, *clore*, *choir*, *paître*) is asked only the tenses and persons it has: `conjugate` leaves out a tense French doesn't use and blanks a person it doesn't use.
  - `ConjugationSession` brings a missed question back three questions later, once. It is kept in memory only, so there is no second queue.
  - Right answers on the first try count in `ActivityProgress` for the points and stars. **Add to my cards** adds the verb to new cards with a priority, and **Make a card** adds the exact form as one of the learner's own cards.
  - The screen's choices are kept in `ConjugationSetup` (`conjugation_practice.xml`).
  - Until the learner ticks or unticks a tense, the tenses follow their level (`ConjugationDrill.defaultTenses`, through `ConjugationChoices.tensesFor`). A1 has the present, passé composé, and futur proche. A2 adds the imparfait, futur simple, passé récent, and imperative. B1 has the passé composé, imparfait, futur simple, plus-que-parfait, conditionnel, and subjonctif. B2 has the plus-que-parfait, futur antérieur, conditionnel and conditionnel passé, and subjonctif and subjonctif passé. C1 and C2 add the passé simple.
  - The passé antérieur, the imparfait du subjonctif, and the plus-que-parfait du subjonctif are in the list for whoever ticks them. No level ticks them.
  - A verb's page shows every tense of `FrenchConjugator.conjugate`, with these three after the passé simple. Then come the forms that take no subject under **Other forms** (`VerbConjugation.otherForms`: infinitif passé, participe présent, participe passé composé, and gérondif), with their English from `EnglishVerbGloss.otherForm`. A blanked person has no row, and a verb with no past participle in use (*seoir*, *paître*) says it has no compound tenses. When the verb's adjective or noun is spelled unlike its present participle (*fatigant*, *fatiguant*; *président*, *présidant*), a row under the word's details names it and opens its card, and that card links back to the verb. The pairs are a hand-checked list in `ParticipleWords`.
  - Tense names stay in French in every interface language. An English interface adds a short hint (`tenseHint`) under the tense chips on a word's page and on the practice question's tag. Parts of speech work the same way: `PosTag` shows *nom · noun* in English, from the names listed in `PartOfSpeech`. `BundledDeckTest` fails on a part of speech the list lacks.
- Phrase trainers (`ui/phrases`, `core/phrases`): **Expressions and idioms**, **Constructions**, and **Linking words**, opened from Today under Conjugation.
  - Items: `TrainerWords.phraseItems` reads the hand-written cards of the trainer's types (`PhraseKind`). For Linking words it also reads the linking adverbs of the frequency deck (`LinkingWords.words`) and the small linking words of `grammar.json` (`LinkingWords.grammar`). Those have no card in the decks, so **Add to my cards** makes one of the learner's own (`addGrammarWord`), as the word's page in Browse does.
  - `PhraseItems.build` leaves out unlisted cards and slang and vulgar ones. It asks about the other region's card only through its variant marked for the learner's region. When another card stands in with the same words, the card's own phrase wins.
  - Gaps: it cuts a gap out of each example where `WordMarker` finds the card itself, as it is written in the sentence (*ai beau*, *Il n'y a qu'*). For a phrase the marker misses, `ConstructionGaps` matches its fixed words in order, a verb in any form, with a word or two between (*n'ai pas pu m'empêcher de*, *ne bois jamais*, *ai raté mon train* for *rater son train*, *Bien qu'* for *bien que*). It cuts nothing across a comma. It also finds the other region's stand-in in the example written for the learner's region (*s'est fait rouler*).
  - Rounds: `PhraseDrill` builds a round of 10 or 20 questions, each about a different phrase. It takes turns between the kinds of question the learner ticked: what it means, how to say it in French, which phrase fills the gap (picked from four or typed), and, for linking words, what job it does (`LinkFunction`, from the card's `uses`).
  - Wrong choices come from the same trainer. Those of the same shape come first (`PhraseShape`: a verb phrase against verb phrases, a conjunction against conjunctions), then those nearest in level. A wrong choice is never a phrase that could also be right: one with the same words, a listed synonym or variant, a meaning in common, a linking job in common, or a pair in `Interchangeable`.
  - A typed gap also takes, as **Also right**, a synonym or variant from the card that can be typed as it is, and shows the words the sentence used. It leaves out those marked for the other region (`PhraseItem.elsewhere`) and those that don't fit one sentence (`PhraseDrill.SYNONYM_MISFITS`: *il existe* for *il y a deux jours*).
  - Where the gap holds an adverb of the sentence's own (*vaut vraiment le coup*), the phrase typed without it is right too. Where the sentence elides the phrase (*Pour peu qu'il fasse beau*), the phrase typed in full is right too (`PhraseDrill.unelided`), and a space follows the blank.
  - What it does shows the word's example, with the word in bold, when the word has one job.
  - Feedback: after every answer it shows the card's note (`PhraseItem.note`, left out for the other region's stand-in) and, after a wrong pick, what that choice is in the other language (`PhraseQuestion.glosses`). **The other choices** shows the rest. For What it does, it shows the two easiest words that do only each other job.
  - A missed question comes back once at the end, and only first tries count (`Round` in `core/practice`, which lessons, Le or la, and Common mistakes use too). The round lives in memory, so there is no second queue.
  - Points: a right answer on the first try, or one counted as right, goes to `ActivityProgress.recordPhraseRight`. That counts it for the points and stars (two points each and a star for every 20) and for the trainer's routine item (`PhraseKind.routineKind`).
  - The results list the missed phrases with **Add**, **Add them all**, and **Practise these again**.
  - Until the learner ticks or unticks a level, the levels follow theirs: their own level and the one below (`PhraseDrill.defaultLevels`). The questions and typed gaps follow the level the same way until the learner changes them (`PhraseChoices.forLevel`). From B2, What it does starts unticked and gaps start typed.
  - The choices are kept per trainer in `PhraseSetup` (`phrase_practice.xml`).
- Setup and tour (`ui/onboarding`, `ui/tutorial`):
  - The setup steps are an enum, so adding or reordering a step is a one-line change.
  - The tour is a list of title and body string pairs, ordered like the tab bar, each tied to the tab it describes. It shows in a dialog on Today while `Settings.tutorialSeen` is false. Settings sets it back to false to replay it.
  - `tourText` sets the name before a colon at the start of a line in bold, so the rating words stand apart from their descriptions. Each tour page shows the icon of the tab it describes beside the tab's name (`tabIcon`).
  - On the level step, **Check your vocabulary** (`ui/components/VocabularyCheck.kt`, `core/placement`) asks yes or no about eight words of each level from `vocabulary_check.json`, easiest level first. It suggests the first level where fewer than 70 % were known. `VocabularyCheck.settled` ends the check as soon as a level can no longer reach 70 %, and **Back** takes the last answer back.
- Topics (`ui/topics`): lists topics with progress from `entry_topics`, and starts a study session for one topic.
  - `Settings.topicPracticeCounts` (key `topic_practice_counts`) is on by default. While it is off, a topic's session is free practice. `StudyRepository.practiceSession` reads up to 20 of the topic's words in any state, and `SessionCards` grades them in memory without writing cards or reviews, so the goal, streak, and routine are untouched. Again puts the card back three cards later, and undo works on that queue.
  - Marks from the ⋮ menu (`StudyViewModel.flag`) and notes (`saveNote`) still save, as they do anywhere else, since the learner asks for them.
  - Focusing a topic asks how its words should come in. Mixed in (`Settings.topics`) puts its topic-deck words in the pool, a little earlier within each level. First puts the topic in `Settings.firstTopics` as well.
  - `StudyRepository.buildQueue` fills the day's new cards from the first topics before anything except words the learner added on purpose, one topic after another in turn. Once they run out it tops up from the usual query, so a topic whose words have all been started stops taking places on its own.
- Appearance (`ui/theme`, `ui/components/Motion.kt`):
  - `OuiLearnTheme` applies the colours, pure black, higher contrast, and the app-wide text scale. The colours are the wallpaper's on Android 12 and later when chosen, and otherwise a `Palette`.
  - It provides the composition locals `LocalCardFont` for French text, `LocalSwipeGestures`, and `LocalAnimations`. `LocalAnimations` is false when animations are off in the app or in Android. Anything that animates should check it, and take its length from `animMs` so the animation speed setting applies.
  - It also gives `MaterialTheme` a motion scheme (`theme/MotionScheme.kt`, `ouiLearnMotionScheme`, tested in `MotionSchemeTest`). It uses Material's expressive springs, all snapped when animations are off, and otherwise with their stiffness divided by the speed squared. So Material's own switches, sheets, and indicators follow both settings too.
  - The app's own motion reads `MaterialTheme.motionScheme` for small things. Whole screens, panels, and section heights use `screenSpring`, which is critically damped.
  - `tools/make_palettes.py` generates the palettes other than Classic into `ui/theme/Palettes.kt`. Each starts from one seed colour and takes Material 3's tone for every colour role. The hue is kept and the colourfulness reduced until it fits on screen. The script checks every text colour against its background at 4.5:1 or more.
  - `Motion.kt` holds the shared pieces:
    - `rememberEntrance`: blocks settle in from top to bottom on a spring the first time a screen shows, not on every return to a tab
    - `rememberArrival`: the next question or an answer's feedback rises into place
    - `springProgress`: a step progress bar moves on a spring
    - `Unfold`: a section opens and folds back
    - `rememberGrowth`: charts grow in once
  - `isDark` and `colorScheme` are plain functions, so `OuiLearnActivity` can paint the window in the theme's background before the first frame and keep it in step. The screens fade through each other when the tab changes or the activity restarts. The window's own colour follows the phone's dark mode rather than the app's theme, so without this it would show as a dark flash behind a light app.
- Learn (`ui/phrasebook`, called Say it before 0.4.0): three sections, **Reading**, **Lessons**, and **Situations**, in that order.
  - The sections are `LearnSection`, and the nav host's `learnTab` is its ordinal. They are a connected button group under the title (`ConnectedChoices`, see Buttons and rows below).
  - Situations are grouped into folders (`groups` in `situations.json`, and each situation's `group`), shown collapsed.
  - Each situation lists its entries from their `uses` field, sorted from formal to casual, plus a drill that asks for a register.
- Tapping words (`core/text/WordMarker.kt`, `ui/components/Words.kt`): finds the words of a text and opens a sheet for the one tapped.
  - `WordFinder.wordMarker()` builds an index of every entry, the learner's own cards included. It builds it once and off the main thread. Screens that open together wait for the same build, and the verb forms file is read once.
  - The index has each entry by its dictionary form, with and without its article or reflexive pronoun. It adds the regular plural, feminine, and -er/-ir verb forms. A real dictionary form beats a generated one, and an easier word beats a harder one.
  - `WordMarker.marks` finds words in a sentence, longest expression first, never across punctuation.
  - `WordMarker` is the way in, and the work is split behind it: `WordIndex` knows every spelling, `Expressions` finds the ones of several words, `WordSenses` picks a word's meaning from the words around it, and `WordLookup` answers searches.
  - `WordTools` is the per-screen helper that lessons, situations, and reading hold in their view model. It exposes `WordMarks` (the marker, a text's own glossary, the learner's level and known words, and whether **Underline words to learn** is on) and the state of the word sheet.
  - The words of each paragraph are found once per open text (`TextWords`). The level, known words, and underline setting are applied over them, so adding a word from its sheet doesn't find every word on screen again. Reading hands over a text's paragraphs with `setText`, and they are found in the background before the text is drawn.
  - The sheet's **Add to my cards** calls `StudyRepository.prioritise` and then the screen's `onLearned`, so a lesson's word list or a situation's buttons update at once.
  - `MarkedText` turns each found word into a `LinkAnnotation.Clickable`, so taps and TalkBack work without custom gesture code. It draws the dashed underline itself from the text layout, under the baseline.
- Links and info (`ui/components/Links.kt`): the chips that join screens, and the info sheets.
  - `AppLink` and `RelatedLinks` are the chips that join lessons, situations, mistakes, reading, and topics. The nav host turns a link into a route in one place (`openLink`).
  - Lessons list their situations and mistakes (`tools/lessons/related.py`), and reading texts list their lessons and topics. The reverse links are worked out when a screen opens.
  - A word's page lists the texts that use the word, from `WordFinder.textUses()`. A grammar word's page also lists the lessons, from `lessonUses()`. Every text, or every lesson example, is read with the word finder once, on the first page that needs it. The result is kept with that finder, so it is worked out again only when the finder is.
  - A lesson's or a mistake's `Practice` (`core/lessons/Practice.kt`) becomes a **Practise it** row (`practiceLinks`). When a lesson is passed, its first trainer is the page's main button instead (`practiceStep`), and `Lessons.follow` gives the lesson after it.
  - A Conjugation link carries its tenses in `ConjugationRoute(tenses)`. It starts one session with them through `ConjugationViewModel.start(tenses)`, without saving them as the learner's choice.
  - A phrase trainer link carries its cards in `PhraseRoute(kind, focus)`. It starts one round with them asked first (`PhraseViewModel.startFocused`, `PhraseDrill.round(first = …)`), and adds them to the selection for that round, even at a level it leaves out.
  - Each screen does this once per visit (`rememberSaveable`), so going back to the setup shows the learner's own choices.
  - `InfoButton` opens a sheet for a `FeatureInfo`, which names its text and the `InfoSetting`s it can change in place.
- Reading (`ui/reading`, `core/reading`): the library, long reads, the text page, and what counts as read.
  - The library (`ReadingList`) opens with **Continue reading** for long reads the learner has started, and **Next at your level** (`ReadingLibrary.next`).
  - Then come a search on titles and authors across every level (its results tag each card with its level), the level chips, **Filters** (kind, form, theme, France or Québec, and length), **Unread only**, and the sort.
  - `ReadingLibrary.apply` does the filtering and sorting. The suggested order is the order `reading.json` ships in, and the sort by author goes by last name (`authorKey`).
  - The choices survive rotation and the app being closed in the background. At desktop widths the filters stay open beside the list.
  - Each level has a header with how many of its texts are read. Each card shows its two titles, and under them, on one line: the form, a Québec tag, the page count of a long read, the author with the year (after the author, for a retelling), and the reading time. Once the text is started, a ring shows the page reached.
  - A long read (`ReadingText.pages`, from the paragraphs that carry a `page`) is shown a page at a time. `PageBar` floats over the foot of the page with the page before, the page number (which lists the pages to jump to), and the next page. It hides on scroll like the tabs. Each page ends with its own questions and a button naming the next page. The left and right arrows turn pages, and Page Down and Page Up turn them once a page is read to its end or its top.
  - `ReadingPositions` (in `data`) keeps the page and the first paragraph in view for each long read started, so it opens there again.
  - A text page shows each paragraph as `MarkedText` with a listen button, the English on demand, the note, the glossary, links, and the source line.
  - `WordTools` matches the glossary before the decks, so *ramage* means birdsong, not whatever the deck says.
  - A glossary word can be the deck word the sentence reads, in one of its meanings, like *corbeau* glossed "crow" or *pousse* glossed "grows (pousser)". It still opens that word's card, with the text's meaning under it as **In this text**. This goes through `WordMarks.find` and `GlossaryCards`, which compare every meaning of the card, read once per text with `DeckRepository.getAll`.
  - A card named in the glossary item's `card` opens as it is. *Point* glossed "not at all" keeps the text's meaning, since the card is the noun.
  - A text counts for the day's routine once its end is in view, on the last page for a long read (`ActivityProgress.countReading`).
  - It is marked read (`markReading`, `readingsDone`) when the learner scrolls to the bottom while `Settings.autoMarkReadings` is on. The check mark on the text or its card marks it by hand, and also unmarks it. A text unmarked on its page isn't marked again on reaching the bottom until the page is opened again.
  - A text can end with **Did you understand?**: multiple-choice `ReadingQuestion`s, each answered on its own card. The card then shows the right choice and points to the line that gives it (`why`). The questions count for nothing. They are there to check understanding.
- Lessons (`ui/lessons`, `core/lessons`): `ContentRepository.lessons()` reads `lessons.json` once.
  - Suggestions: `LessonLibrary`, shared by the Lessons tab and Today, combines it with `LessonProgress` and `CardDao.knownAmong` (cards that are past New or mastered). From those it works out, for each lesson, the share of its words the learner already knows. `Lessons.suggest` then picks up to three lessons: at the learner's level first, then one below, then one above. Known words break ties, and finished lessons are left out.
  - A lesson has a reading page and a practice round. The reading page has the idea, key phrases with audio, sections of examples, a conversation, and its words, which can be moved to the front of the new cards.
  - `Lessons.round` builds the practice round from the hand-written exercises. On "Practise again" it takes four of them plus up to ten build-the-sentence exercises made from the examples. These aren't typed translations, since an example has no list of other right answers.
  - `Mistakes.check` checks the answers, so typed answers get the same accent leniency. A typed translation marked wrong has **Count it as right**, as in Common mistakes.
  - `LessonProgress` keeps each lesson's best score, run count, and last run in the `lesson_records` table. Backups and Android's own backup include it, and Reset erases it.
  - Stars, points, and the streak badge show while **Stars and points** is on (`Settings.lessonRewards`, on by default).
  - A lesson can also be marked done or not done by hand, from its card or its page. `LessonProgress.marks` keeps only the marks that differ from the runs, and a new run drops the lesson's mark. `LessonProgress.done` is the runs not marked not done, plus the lessons marked done. That is what the list, the level bars, Stats, `Lessons.suggest`, and `Lessons.next` count. Scores and stars still come from runs alone.
- Punctuation (`core/text/Punctuation.kt`, `ui/components/French.kt`): deck text is written in France style.
  - When it is shown, `fr(text)` re-spaces ? ! : ; and « » for the learner's region. France has a narrow no-break space before ? ! ;, and Québec has none. In both, a number keeps its groups of three digits (« 2 500 000 »), the sign after it (« 3,5 % », « 12,50 $ », « 85 M$ »), and a time its h and minutes (« 19 h 30 ») on one line.
  - It also shows the apostrophes and quotation marks the decks type as ' and " as the typographic ones. *l'école* is drawn as *l’école*, and 'like this' as ‘like this’.
  - French, and text that mixes the two languages (lessons, texts, notes, and titles), go through `fr`. English alone (meanings and translations) goes through `en(text)`, which changes the marks only.
  - Speech, the Copy action, search, reports, and answer checks read the deck's own text, and so does the editor of a card.
  - The *punctuation-spacing* mistake is marked `verbatim`, so its title and examples are shown as written.
- Settings (`ui/settings`): rows are grouped into folders (`SettingsFolder`). A search field filters every row by title, summary, and folder name through `LocalSettingsFilter`. Nothing is hidden behind an advanced mode. A row that only matters with another one on, such as the sound volume or the animation speed, appears when that one is on.
- Buttons and rows (`ui/components/Buttons.kt`, `ui/components/Chevron.kt`):
  - Every filled, tonal, and outlined button passes `pressShapes()`, so its corners tighten a step while pressed. Answer buttons in the drills take `answerColors`, which blends to the right or wrong colour.
  - A row that opens another page ends in the shared `Chevron`, which nudges towards it while the row is pressed. A clickable `Panel` provides its presses through `LocalRowPresses`, and other rows pass theirs. Today has none.
  - `ConnectedChoices` is the connected button group for switching what a screen shows: Learn's sections, and the All, To review, and New switch at the top of a study session. The chosen button is a little wider, on a spring, and alone shows its icon.
  - Every name is drawn at one size that fits the narrowest a button gets, so no name changes size when chosen. A count sits in smaller text under its name, so it never makes the names smaller. `ConnectedChoicesTest` checks the names keep the button size on a 360 dp phone. The group keeps to 560 dp on a wide screen.
  - Screen readers hear Learn's sections as tabs and the study modes as radio buttons, each with its count.

- Motion and gestures (`ui/OuiLearnNavHost.kt`, `ui/components/Gestures.kt`):
  - Opening a screen slides it in from the right over the one before, on `screenSpring`. Back slides it away to the right.
  - The manifest opts out of Android's predictive back (`android:enableOnBackInvokedCallback="false"`). On Android the screen leaves once the back gesture is finished, rather than following the finger.
  - Tabs, setup steps, tour pages, and Settings folders use `sideStep`, a short shared-axis slide towards the side the page sits on. It runs on the same `screenSpring`, with fades on Material's effects springs (`effectsSpring`), so a second swipe mid-way picks up from where the page is.
  - `Modifier.sideSwipe` turns a sideways swipe into Next or Previous when the finger lifts. Anything inside that consumes the drag (a sideways list, a slider, text selection) keeps it, and a mostly vertical drag is left to scrolling. `accepts` lets an inner level, such as the Learn tabs or a question that has been answered, take a swipe and pass the rest to the level around it.
  - Detail screens are wrapped in `SwipeBack`, which sends a swipe to the right through the back dispatcher, so it behaves exactly like back.
- Vibration and sounds (`ui/components/Haptics.kt`, `ui/platform/Sounds.kt`, `sound/Sounds.kt` in the app):
  - `Haptics` gives every screen the same confirm, reject, and tick effects. Where an Android version lacks one, it uses the nearest older effect. It applies the learner's Vibration setting in one place.
  - `Sounds` plays three short CC0 sounds made by `tools/make_sounds.py`: a right answer, a finished lesson or round, and the daily goal. They play at the learner's volume and never on silent or vibrate. They load as soon as they are turned on, and a sound asked for before its file has loaded waits for it instead of being dropped.
- Speech (`ui/platform/Speaker.kt`, `speech/Speaker.kt` in the app): the screens use the `Speaker` interface. The app's `AndroidSpeaker` is Android text-to-speech with a fr-FR or fr-CA voice, picked from the learner's region unless overridden.
- Reminders (`reminders/Reminders.kt`): one periodic WorkManager job for each reminder time, up to five.
  - With a routine, a reminder lists what is left of the day's routine, and nothing once that is done. Without one, it notifies only while the daily goal is unmet and cards are waiting. It asks `RoutineTracker.now()`, which counts the day afresh, since the app may last have looked at it before a night asleep.
  - `ReminderSchedule` in `data` holds the same rules for iOS, which sets its reminders ahead of time ([IOS.md](IOS.md)).
  - The app applies the setting on every start. It only schedules a job again when its time changed or it has drifted from it, after a change to or from summer time or of time zone. That way a reminder that Android runs a little late is not dropped.
  - A daily job repeats 24 hours after its last run, so a change of the clocks, or a run Android held back, would move it until the app next started. So each reminder, once it has run, has the jobs checked against the clock a minute later (`RealignWorker`). A change of the time or the time zone does the same at once (`ClockChangeReceiver`).
- Ways in from outside the app (`Launch.kt` in the app and in `ui`, `Shortcuts.kt` in the app):
  - `OuiLearnActivity` accepts selected text (`ACTION_PROCESS_TEXT`, the "OuiLearn" entry in Android's text-selection menu) and shared text (`ACTION_SEND`).
  - `Launch.from` turns the intent into a request. The selection is cut to its first line, stripped of quotes and punctuation, and kept under 80 characters. A shared link opens an empty search.
  - The nav host opens the request once setup is done. A look-up opens Browse on its own screen (`LookUpRoute`) with the search filled in. When nothing matches, it offers to make the text the learner's own card.
  - A request is handled once: not again after rotation, nor when Android reopens the app from Recents with the same intent.
  - The launcher opens the activity through one of three activity aliases, one per choice under **App icon** in Settings. `AndroidLauncherIcons` enables one and disables the others. The default keeps the activity's old name, `.MainActivity`, so existing home-screen icons still work.
  - The launcher shortcuts (study, look up, and le or la) are dynamic shortcuts, published on every start so their labels follow the interface language and the icon in use.
- Widget (`widget/TodayWidget.kt`): a plain `RemoteViews` widget, so no extra library.
  - It shows the cards left today (due plus new), progress to the daily goal, and a Study button. The tall layout also shows the streak.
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
- Routine (`core/routine`, `data/RoutineTracker`, `ui/routine`): the card at the top of Progress.
  - `Routine` (kept in `Settings.routine` as JSON) holds the days of the week, the daily items, and up to four long-term goals. The daily items are reviews, new words, Le or la, conjugation, each phrase trainer, lessons, texts, Common mistakes, and Situations, each with a target.
  - Reviews and new words are the same numbers as the daily goal and new cards per day, so there is one setting for each.
  - `ActivityProgress` counts each activity per study day (in `activity_counts`). Reviews and new words come from the database.
  - `RoutineTracker` combines them in the app's scope. It records each study day on which the whole routine was done (kept in backups) and announces it once, so `RoutineCelebration` shows confetti over whatever screen is open.
  - Reminders list what is left of the routine. If the learner asks, they stay quiet on rest days.
  - The routine streak counts routine days in a row. Rest days don't break it.
- Streak (`StatsRepository`, `RoutineTracker`, `ActivityProgress`): a day counts for the streak when the reviews of that study day reached the daily goal as it was that day.
  - `RoutineTracker` records today in `goal_days` as soon as the reviews reach the goal. It takes the day off again if an undone review takes today back below the goal it was met at. A goal raised afterwards leaves it met.
  - At the start of each study day, and after a restore, `RoutineTracker.catchUpGoalDays` goes through the days since the last check (`goal_checked` in `activity_counts`), with the goal as it is then. The first time, that is the whole review history. Afterwards it is only the days the app was not running at their end.
  - Checked days are never worked out again, so raising or lowering the goal leaves the past alone.
  - A last check later than yesterday goes back to yesterday, so today's reviews count. That happens with a clock that was ahead, or a backup from such a device. Recorded days stay, those after today included, since a clock that is behind now looks the same as one that was ahead.
  - `StatsRepository` takes the recorded days, and counts the days after the last check, today included, from the reviews. The best streak leaves out days after today.
- Progress (`ui/stats`): `StatsRepository.overview` adds a study calendar and the hard words, each word opening its page.
  - The calendar shows whole weeks for the last 18, starting on the locale's first day of the week. Each day is shaded as studied or as goal met, by the goal it had then (`Overview.goalDays`).
  - The hard words are those answered Again at least twice in the last 30 days (`ReviewDao.observeHardWords`), leaving out ignored words.
- Backups (`data/BackupManager.kt`, `core/backup`): settings, cards, reviews, the learner's own cards, notes, lesson scores, missed genders, and practice counts, as JSON. The file is gzipped unless **Compress backups** is off, or encrypted.
  - `BackupFile` in core reads and writes the JSON and defines the encrypted layout. `BackupCodec` (one for the JVM, one for iOS) does the compression and the encryption. `data/BackupRecords.kt` converts between database rows and backup records.
  - The format is in [DATA.md](DATA.md#the-backup-file), and `BackupFormatTest` reads a backup from every version that changed it.
  - Restoring replaces progress after a confirmation.
  - **Automatic backups** (`data/AutoBackup.kt`) are a daily WorkManager job. It writes an unencrypted backup into a folder picked with the system folder picker and keeps the newest seven. A file dated after tomorrow was made with the clock set ahead and counts as the oldest. An app with no progress yet writes none into a folder that already has backups (see [DATA.md](DATA.md#the-backup-file)).
  - **Reset** (`BackupManager.reset`) erases progress, notes, own cards, and settings after a tick-box confirmation, then restarts setup. The screen puts the interface language and the English spelling back to following the device.
- Anki export (`core/export/AnkiExporter.kt`): a tab-separated file with Anki's header lines, one note per entry.
- Interface language (`ui/AppLanguage.kt`): English, France French, or Québec French.
  - The strings are in `ui/src/commonMain/composeResources`: `values/strings.xml`, `values-fr/strings.xml`, and `values-fr-rCA/strings.xml`. The Québec file is generated from the France file by `tools/build_quebec_strings.py`, with only the strings Québec writes differently. Compose takes the rest from `values-fr`.
  - Compose Multiplatform picks the strings by the default locale.
  - The few strings Android shows itself (the app's name, notifications, launcher shortcuts, and the widget) are also needed as Android resources. `tools/build_android_strings.py` copies them into `app/src/main/res`: every string named as `R.string` or `R.plurals` in the app's code, or as `@string` in its resource files. CI fails when the copies are out of date.
  - On Android 13+ the choice is stored by the system through `LocaleManager`, and it also appears in the app's system language settings (`res/xml/locales_config.xml`). On older versions it is kept in a small preferences file and applied in `attachBaseContext` of the application and the activity.
  - A change of language doesn't restart the screen. The activity handles `locale` configuration changes itself (`android:configChanges`), sets the new default locale, and passes the tag to `InterfaceLanguage` (`ui/components/InterfaceLanguage.kt`). That provides a new `LocalResourceReader`, so every string under it loads again in the new language while the state stays. The desktop window does the same with `Languages.shown`, menu bar and tray included.
  - Setup and Settings offer the three languages by name, with no Default choice. Following the device (`AppLanguage.System`) shows as the language it gives, or English when the device's language is one the app doesn't have. Picking that language keeps following the device (`AppLanguage.shown` and `AppLanguage.choose`).
  - Android 13+ keeps the choice outside the app's data. So the first setup after the data is cleared puts it back to following the device (`LanguageSettings.defaultOnFirstSetup`, marked in that same preferences file). **Reset OuiLearn** does the same with the English spelling.
  - Topics and situations carry optional `title_fr`, `summary_fr`, and `prompt_fr` fields, and `frenchUi()` picks them.
  - `AppLanguage.fromTag` matches the phone's language to the closest interface: same language and country, then the language alone. So a new language is one enum entry plus its strings. The steps are in [MAINTAINING.md](../MAINTAINING.md#adding-an-interface-language).
- English spelling (`core/english/EnglishSpelling.kt`, `ui/EnglishChoice.kt`): US, Canadian, or UK spelling for the English text.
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
- Wide screens (`ui/components/WideLayout.kt`, `ui/OuiLearnNavHost.kt`): `LocalWideLayout` is true from 600 dp wide (`WIDE_SCREEN_DP`), which takes in a phone turned on its side, while **Wide layout** is on (`Settings.wideLayout`, key `wide_layout`). The tabs then show in a `NavigationRail`, and tab screens are padded by its width.
  - The tabs on a phone:
    - They float at the bottom in `TabPill` (`ui/TabPill.kt`): five icons with their names as TalkBack labels and tooltips, and an indicator whose two edges follow on springs of different stiffness.
    - A tab's page isn't padded for the pill. `TabBox` consumes the navigation bar inset and provides `LocalTabBarClearance`, the pill's reach. The five pages add it inside what they scroll (`tabPageBottom`), to their scroll cue (`bottomInset`), to their snackbar, and to Browse's add button. Today's scroll cue passes `showArrow = false`, as its page runs on visibly under the pill.
    - `TabBarScroll`, a nested scroll connection on the tab's page, hides the pill after a scroll down. It brings it back on a scroll up, or as the end of the page comes into view.
    - The scroll cue box that scrolls the page and keeps the clearance at its end tells it how much is left (`reportTabScrollRoom`, `TabScrollRoom`). The pill goes only while at least 240 dp is left (`TABS_HIDE_ROOM`), so a page barely longer than the screen, such as Today, keeps it. It is back once no more than the clearance is left, while the page still moves.
    - What sits just above the pill goes down with it (`Modifier.followsTabs`, which reads `LocalTabBarDrop`): the scroll arrow and its fade, Browse's add button, and the snackbars.
    - A long read's page controls in Reading follow the same rules.
    - Nothing hides while **Hide tabs while scrolling** is off (`Settings.hideTabsOnScroll`, key `hide_tabs_on_scroll`), TalkBack is on (`screenReaderOn`), or a keyboard is attached.
  - The rail and the sidebar:
    - The rail goes on the left or the right, as the learner picks under **Side for the tabs** (`Settings.railSide`, key `rail_side`). The side is absolute (`AbsoluteAlignment`, `PaddingValues.Absolute`), so a right-to-left language doesn't swap it. The rail takes the system bar insets of its own side.
    - The whole tab and screen area is padded by the horizontal display cutout. So on a phone on its side, neither the rail nor the start of a line sits under the front camera.
    - Without the sidebar, the rail sits in an `AnimatedVisibility`. It slides out on the screen spring when a screen opens from a tab, and back in on return, keeping the tab it came from marked while it goes.
    - From 1200 dp (`SIDEBAR_SCREEN_DP`) the rail becomes a `Sidebar`. It has the tab names with their shortcuts, a search field that opens Browse with the cursor in its search box, and today's progress and streak at the foot.
    - On a screen that isn't one of the five tabs, once setup is done, the sidebar folds to its icons (80 dp, `SIDEBAR_FOLDED`) with a short slide. `screen<T>` pads the screen by that width through `LocalSidebarPadding`. Tab screens are always padded by the open width, so nothing shifts while it moves.
    - Beside the sidebar (`LocalSidebar`), Today's goal shows the routine under it instead of the streak, which the sidebar already shows.
  - Page widths:
    - Every route goes through `screen<T>` (or `TabBox` for a tab), which wraps it in `PageColumn` (`ui/components/WideLayout.kt`). That gives the page at most 840 dp (`ReadableWidth`) for what it has under its top bar.
    - Every page uses `PageScaffold` in place of Material's Scaffold. The page takes the whole width, so the top bar runs across it. `PageScaffold` centres the content, the bottom bar, and the snackbar at the width in `LocalPageColumn`. `Readable` centres a part of a page, as setup's card.
    - The routes that ask one thing at a time take the whole width (`screen<T>(fullWidth = true)`) and centre a column of 640 dp (`FocusWidth`) themselves: study, the Le or la drill, Conjugation, the phrase trainers, Common mistakes drills, Practise situations, and sorting easier words. `pageMaxWidth` returns null for them, which the iOS pages follow.
    - Today skips that. From 840 dp it shows two columns up to 1180 dp wide: the study panel with Learn under it, beside practice, each at its own height. Below that it is one column of at most 688 dp.
    - On a tablet (shorter side at least 600 dp), Today's study panel adds two squares, To review and New cards. They open study with only reviews or only new cards (`StudyRoute.mode`).
    - Browse skips `PageColumn` too. From 840 dp it shows the list at 400 dp and the word's page beside it (`EntryScreen` with `inPane`). Each word shown there gets its own `ViewModelStoreOwner`, cleared when the next word replaces it. Look up does the same with its results.
  - The overview panel on the pages that are read:
    - These pages (`ReadingRoute`, `LessonRoute`, `SituationRoute`, `MistakeRoute`, and `EntryRoute`) take the whole width too (`screen<T>(fullWidth = true)`). `pageMaxWidth` returns null for them, which the iOS pages follow. They wrap themselves in `OverviewFrame` (`ui/components/Overview.kt`).
    - From 940 dp of page width (`OverviewPageWidth`) on a wide layout, `OverviewFrame` tells the page to leave out of its column what the overview shows. The page gives its text `Modifier.overviewRoom`, and puts it and an `Overview` panel (328 dp) in an `OverviewBox`.
    - `OverviewBox` is a traversal group of its own, so a screen reader orders the panel against the text and not against the top bar. The panel comes after the text in the code, so the page's own list stays the first node that scrolls.
    - Both widths are for the usual text size. `readingScale` (the font scale, never under 1) widens the text's column with the text, and the panel takes up to the same share of what the window has left.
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
    - `Centred` in `RouteScreen.kt` wraps the Le or la drill, Conjugation, the phrase trainers, Common mistakes drills, Practise situations, and sorting easier words in `CentredOverviewFrame`. `LessonScreen` does the same for a lesson's exercises.
    - `CentredColumn` puts the page's column in the middle (`Modifier.centredPage`, at the width in `LocalCentredColumn`) and an `Overview` in the corner. `RoundOverview` is the panel's content for a round: its place, a bar where the round has an end, a note, and an action such as **Change setup**.
    - `QuestionPage` lays out one question of a trainer, drill, or lesson, with `AnswerChoice` for a choice and `TypedAnswer` for a typed one. Once it is answered, `AnswerPanel` stands at the foot with the verdict, the answer, up to two links (more go in its menu), and Next. `RoundLine` is the line at the top. `EndPage` and `ReviewList` make the page a round, a lesson, or a study session ends on.
    - `cornerOverview()` is true while the frame has room for the panel. The page then leaves out the status line or the hairline progress bar that a phone shows under the top bar.
    - Sorting easier words and Practise situations centre their column and show no panel.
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
- Keyboard (`ui/components/Shortcuts.kt`):
  - The root of `OuiLearnNavHost` holds the keyboard focus whenever nothing else does. It passes each key to the `KeyHandlers` that screens register with `KeyHandler`, newest first. A text field with the focus keeps the keys it types.
  - Ctrl K or Ctrl F, Ctrl 1 to Ctrl 5, and Ctrl comma are caught at the root before any screen. On a Mac they use Cmd: `commandIsMeta` is true and `commandKey` labels them ⌘. On the desktop, Esc goes back through Compose's back handler. Alt Left (Cmd [ on a Mac) and a mouse's back button go back like Esc.
  - Study registers Space and Enter (show the answer), 1 to 4 (grade), and Ctrl Z (undo). Browse registers the up and down arrows beside a word, and also catches them while its search field has the focus.
  - Page Up, Page Down, Home, and End (`ui/components/PageKeys.kt`) go to the root after the screens. Every `ScrollCueBox`, `LazyScrollCueBox`, and `LazyGridScrollCueBox` registers its list with `PageKeys`. The root moves one of them, as a browser does: the one the keyboard focus went into or the last click or tap landed in, whichever came later, else the largest in view, so a page with an overview panel scrolls its text until the panel is clicked. Lists inside each other go by the innermost. Lists in dialogs and sheets are left out. A list with the focus inside it would take Page Up and Page Down itself and jump a whole screen, so it hands them to the root first (`PageKeys.dispatch`), where Reading can still turn the page. A step is 87.5% of the list's height, so a few lines stay in view, and presses faster than the scroll add up instead of cutting each other short. In a long read, Reading's own handler takes Page Down and Page Up at the end or the top of a page and turns it, opening the page before at its end.
  - `ShortcutHint` shows a key next to its button only while `hasHardwareKeyboard()` is true, which it always is on the desktop.
  - Every shortcut is listed once in `AppShortcuts` (`ui/components/ShortcutTable.kt`). The root's keys, the desktop menu bar, and the shortcut list on Ctrl / or F1 (`ShortcutSheet.kt`) all read that table, so they can't disagree.
  - The screens that ask a question with choices use `AnswerKeys` (`ui/components/AnswerKeys.kt`). While the question is open, 1 to 9 pick a choice. Once it is answered, Enter or Space call Next. `ChoiceKeyHint` and `NextKeyHint` draw the key on the button, only while `LocalShowShortcuts` is true.
  - A screen with a typed answer clears the focus once the answer is checked, so the text field lets Enter through.
  - Icon-only buttons sit in `Tip` (`ui/components/Tip.kt`), Material's plain tooltip on hover or a long press.
- Mouse (`ui/components/PointerInput.kt`, with `android` and `jvm` versions): `RightClickMenu`, `SelectableText`, and `Scrollbar` leave the content as it is on Android. On the desktop they use Compose's menus, selection, and scrollbars. `WordMenu` puts the same word menu on Browse, a topic's words, and Progress's hardest words: open the word, add it to new cards, mark it **I know it**, stop or start showing it, or copy the French.
- Wide layouts: while `LocalWideLayout` is true, Topics and Lessons are grids of columns at least 300 dp wide. Phones keep the single column.
  - From 840 dp, Settings shows its folders beside the open one. Back returns to the first folder, then leaves Settings.
  - From 840 dp, Progress puts its sections in two columns. Both screens are up to 1200 dp wide.
  - From 840 by 560 dp, setup is a centred card with its steps down the side.
- Feedback (`ui/feedback/Feedback.kt`): builds pre-filled GitHub issue URLs. The app itself sends nothing.
  - Issue titles stay in English whatever the interface language, so reports are easy to triage.
  - `reportItem` files a content report for anything with an id, with the problems that fit it (`CardProblem.forCards`, `forGrammarWords`, `forTexts`, `forQuestions`, `forGenderQuestions`, `forTopics`). `ReportDialog` takes that list.
  - `ReportButton` (in `ui/entry/ReportDialog.kt`) is the flag that opens it. It is on cards in review, a word's page, a grammar word, a lesson, a text, a situation and its practice, a common mistake and each of its questions, a topic's word list, and the current question in Le or la (word or ending rule) and Conjugation.
  - Every flag hides while **Report buttons** is off (`Settings.reportButtons`, key `report_buttons`).
- Browse (`ui/browse`, `core/text/BrowseSearch.kt`):
  - A to Z sorts on `BrowseSearch.sortKey`, which ignores case, accents, brackets, and dots, so *(ne…) pas pour autant* sorts under N.
  - With nothing picked (`BrowseFilter.sort` is null), the list is A to Z, or Best match while something is typed. Best match goes from closer matches to looser ones (`BrowseSearch.rank`, `BrowseViewModel.bestMatchPlace`). Equal matches go by level and frequency.
    1. The word itself. When several words differ only by accents, the one typed with its accents comes first (*pâté* before *pâte*).
    2. The words the search is a form of, in frequency order (*suis*: *être*, then *suivre*).
    3. Words whose first meaning is the search, then those where it is the first meaning once "to", "a", or "the" is left out (*cough*: *toux*, then *tousser*). A meaning that lists several, such as "(les pâtes) pasta, noodles", counts each one, with brackets left out.
    4. Words with the search as another meaning, a variant, a synonym, or a tag. Here "a" stays on: without accents a French synonym such as *à sec* reads "a sec", and is no meaning "sec".
    5. A word found in a phrase typed (*aller* in *elle est allée*), then words that start with the search, then words with a form that starts with it (*fire*, the start of *firent*, finds *faire*).
    6. Words with another field that starts with the search, then with a word inside that starts with it, then the rest.
  - An order the learner picks (A to Z, Level, or Progress) holds while they search. Picking the order the list already has keeps no choice, and Clear all goes back to none. Level and Progress sort A to Z within a level or a status. Progress puts grammar words last, as they have no progress.
  - The search field turns off autocorrection on Android and iOS, so a French word isn't corrected into an English one.
  - Search ignores accents unless **Strict accents in search** is on (`Settings.strictAccentsSearch`, key `strict_accents_search`, off by default). It is a switch at the top of the filter sheet and in Settings, General, and a chip under the search field while it is on. As a setting, it stays on through Clear all. The search texts stored with the entries have no accents, so `SearchTexts.accented` reads every entry once, decoding only the fields searched and splitting the work across the cores, and keeps the texts with accents until the cards change or the setting goes off. For the learner's own cards, the only ones edited in the app, it also keeps the stored text from that read, so a card edited since is searched by its term and meaning until the texts are read again. Until they are read, the list with nothing typed still shows, and a search waits with the loading bar. `WordMarker.lookup` then keeps only the accent-free matches that leave no accent out, so *ete* finds neither *été* nor *être*. *Œ* still matches *oe* (*oeufs* finds *œuf*), and the 1990 reform's spellings are still found (*boites* for *boîte*), as with **Strict accents** for typed answers.
  - The filter sheet allows several statuses, levels, kinds, and regions at once. Each is a set in `BrowseFilter`, and an empty set means all.
  - Some words are filed as one kind but also known as a linking word or a construction: the grammar words *et*, *parce que*, and *ne… que*, or the frequency adverbs *cependant* and *ensuite*. They are listed under that kind too, from the curated lists in `core/deck/AlsoListedAs.kt`. Their own type, which study settings use, doesn't change. `BundledDeckTest` checks that every word on those lists is in the content.
  - Tapping a grammar word opens `GrammarWordScreen` (`GrammarWordRoute`). It shows the meaning and note from `grammar.json`, the lessons that teach it (`Lesson.teaches`), the other lessons and texts that use it, a report button, and **Add to my cards**. That saves it as the learner's own card, and the button becomes **Open my card** once it exists.

## Builds and CI

`.github/workflows/ci.yml` runs once per pull request update and on every push to main. It can also be started by hand. It runs these steps in order:

1. The quick checks:
   - the generated Québec, Android, and iOS strings are current (`build_quebec_strings.py --check`, `build_android_strings.py --check`, `build_ios_strings.py --check`)
   - every sound has a licence entry (`check_assets.py`)
   - every source file has its notice (`license_headers.py --check`)
   - the repository rules hold (`check_repo.py`)
   - the store text in `fastlane/` fits the stores' length limits, and the French text has its no-break spaces (`check_store_text.py`)
2. The `core`, `data`, `ui`, and `desktop` tests on the JVM.
3. The app's unit tests, under Robolectric. They include the layout check: English, French, and Québec French on a phone at two text sizes, and tablets held both ways, some in the dark theme.
4. A debug build, an unsigned release build so that R8 problems show up before a tag, and lint.
5. A check that the Room schema in `data/schemas` is committed, with the diff if it isn't, and that every shipped library is GPL-compatible.

The layout check's reports and small screenshots are printed into the log, so reviewers can see them without downloading artifacts.

`.github/workflows/desktop.yml` builds the unsigned desktop installers on Linux, Windows, and macOS. It also builds the Microsoft Store package, which it installs and opens once on the runner as a check, and the Flatpak bundle. It runs on pull requests that change `desktop` or the Gradle build files, on demand, and from the release workflow. The files are the run's artifacts.

`.github/workflows/ios.yml` runs on a macOS runner. It runs the `core` and `data` tests on the iOS simulator, then the app's XCTests and UI tests on an iPhone simulator. It starts on pull requests that change the shared modules, `ios`, the decks, or the build files, on a push of such a change to `main`, and on demand.

- `.github/workflows/ios-layout.yml` runs the layout check on a push to `main` that changes `ui` or `ios`, and on demand. It covers French, Québec French in the dark at a large text size, and an iPad held sideways.
- `.github/workflows/ios-ipa.yml` builds the unsigned `.ipa` as the run's artifact. It runs on pull requests that change `ios` or the build files, and for the release workflow.

[IOS.md](IOS.md#ci-and-releases) has the details.

`.github/workflows/codeql.yml` runs CodeQL, GitHub's code scanner, on each pull request, on each push to `main`, and once a week. It reads the workflows and the actions in `.github/actions` without building anything, and its findings show under the repository's Security tab. It leaves out the Kotlin code, because CodeQL reads Kotlin up to 2.4 and the app is built with 2.5. It also leaves out the Swift in `ios`, which it could only read during a build on a Mac, and the Python tools, which only read the repository's own files.

`.github/actions/android` sets up the JDK, Gradle, and the Android SDK for the workflows. Setting up Gradle also validates the wrapper. `.github/actions/ios` adds Xcode, the Kotlin/Native cache, and the Xcode project for the iOS workflows.

`.github/workflows/release.yml` is run by hand from the Actions tab (Release, Run workflow) with the version to release. Pushing a tag `v<version>` starts it too. First it checks that:

- the version matches `versionName` and has a `CHANGELOG.md` entry
- `versionCode` is above the last published release's
- no release with that tag is published
- an existing tag is on the commit it builds

Then it waits up to an hour for CI's run on that commit to pass, and stops if it fails. It builds a signed release APK and app bundle from the `RELEASE_KEYSTORE_BASE64` secret. Meanwhile `desktop.yml` builds the desktop packages and `ios-ipa.yml` the unsigned iPhone and iPad app from the same commit. A failed build stops the run before any draft is saved.

A last job saves a draft release targeting that commit. It holds:

- the APK
- the app bundle for Google Play (`StoreUpload-OuiLearn-GooglePlay-<tag>.aab`)
- the package for the Microsoft Store (`StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix`)
- the unsigned app for App Store Connect (`StoreUpload-OuiLearn-iOS-<tag>.ipa`)
- the desktop packages, including a zip of the Windows app to run without installing
- the install guide in English and French as single web pages, made from `docs/INSTALL.md` and `docs/INSTALL.fr.md` by `tools/build_install_guide.py`

The downloads are named `OuiLearn-<system>-<tag>`, each with its SHA-256. GitHub lists a release's files by name, so the three store files start with `StoreUpload-` to come after the downloads.

The notes have three headed parts:

1. A table of what to install on each device, with the Microsoft Store for Windows first, then the downloads, and a link to the guide.
2. The version's `CHANGELOG.md` entry, with links made absolute.
3. GitHub's generated list of merged pull requests.

A person publishes the draft, which makes the tag. Releases are immutable once published, so the files go on a draft first. The new tag starts the workflow again. Its first job sees that the release is published and stops there without an error, and the build jobs are skipped.

Some other points:

- The repository uses standard SHA-1 git objects. So the workflows use `actions/checkout`, and F-Droid's build server can clone it.
- Release builds are configured to be reproducible:
  - no VCS info
  - no dependency metadata block
  - a pinned Gradle wrapper checksum
  - native libraries packaged unstripped (`packaging.jniLibs.keepDebugSymbols`), so the APK is the same with or without an Android NDK on the build machine
- `app/proguard-rules.pro` keeps the signature of `FlowKt__LimitKt.emitAbort`, which R8 otherwise narrowed in some runs and not others. The release build fails if that rule keeps nothing, which R8's `seeds.txt` shows.
- The workflows pin each action to a commit. Dependabot opens monthly grouped updates for them and for the Gradle libraries. The rest of the upkeep is in [MAINTAINING.md](../MAINTAINING.md).
