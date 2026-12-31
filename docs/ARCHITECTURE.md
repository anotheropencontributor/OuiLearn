# Architecture

This page is a map of the code for anyone changing it. [STUDYING.md](STUDYING.md) and [FEATURES.md](FEATURES.md) say how each part works, and [DESIGN.md](DESIGN.md) gives the reasons.

## Modules

| Module | What it holds | Its tests |
| --- | --- | --- |
| `core` | The logic, with no Android in it: the FSRS scheduler, answer checking, the deck model and parser, lessons, reading, the word finder, the conjugator, the backup format, content IDs, and the Anki exporter | `./gradlew :core:jvmTest`, which also validates the bundled decks and every content ID |
| `data` | The learner's data: the Room database, the repositories, settings on DataStore, backups, and the progress stores | `./gradlew :data:jvmTest`, on the bundled SQLite driver |
| `ui` | Every screen with its view model, the navigation (`OuiLearnNavHost`), the theme, and the interface strings (`ui/src/commonMain/composeResources`, read through the generated `Res`) | `./gradlew :ui:jvmTest` |
| `app` | The Android app: `OuiLearnActivity`, `AppContainer`, speech, sounds, reminders, the widget, and automatic backups | `./gradlew :app:testDebugUnitTest`, under Robolectric |
| `desktop` | The Linux, Windows, and macOS app ([DESKTOP.md](DESKTOP.md)) | `./gradlew :desktop:jvmTest`, which also opens the screens on a fresh data folder |
| `ios`, `ios/App`, `ios/Widget` | The Kotlin side of the iPhone and iPad app, its SwiftUI side, and its widget ([IOS.md](IOS.md)) | `ios/Tests` and `ios/Screens`, on a Mac |

`core`, `data`, and `ui` are Kotlin Multiplatform modules. [PORTING.md](PORTING.md) says how they are split between shared and platform code. The iOS targets, and the `ios` module, only exist when Gradle gets `-Pouilearn.ios=true`.

There is no dependency injection framework. `AppData` in `data` builds the repositories and progress stores once, over the files a platform opens for it. It also does what every platform does with them: the start-up steps, restore, reset, and the lock that keeps a backup from reading the database while it is replaced. It implements `DataServices`.

`AppServices` in `ui` adds what the platform provides: speech, sounds, automatic backups, and launcher icons. `AppContainer` on Android, `DesktopContainer`, and `IosContainer` implement it and hand the `DataServices` part on to their `AppData`. The screens reach it as `LocalAppServices`. They create their view models through `appViewModel { services -> … }`, which passes each one the repositories it uses, or `DataServices` where it needs many of them. `PageWordsViewModel`, behind the taps on words, is the one that keeps `AppServices`, because it builds its tools only once a sentence needs them.

View models don't read platform resources. A message for the screen is an enum, such as `SettingsMessage`, and the screen turns it into text.

## Data

### Decks on disk

`app/src/main/assets/deck/` holds the bundled content:

| File | What it is | Made by |
| --- | --- | --- |
| `index.json` | List of decks and their versions | by hand |
| `core.json` | Expressions (idioms among them), constructions, linking words, and beginner essentials | by hand, `tools/build_idioms.py` from `tools/idioms/data.py`, and `tools/build_countries.py` from `tools/countries.tsv` |
| `frequency.json` | The word list: about 19,700 cards for the most frequent lemmas of Lexique | `tools/build_frequency_deck.py` |
| `sentences.json` | Lesson key phrases and corrected Common mistakes examples, as cards | `tools/build_sentences.py` |
| `topics.json` | Topic lists and topic-only cards | `tools/build_topics.py` from `tools/topics/` |
| `situations.json` | Situations for **Browse** → **Situations** | by hand |
| `lessons.json` | Lessons for **Learn** → **Lessons** | `tools/build_lessons.py` from `tools/lessons/` |
| `points.json` | Grammar points for **Browse** → **Grammar**, each with its names, lessons, common mistakes, tenses, and sentences from the texts | `tools/build_points.py` from `tools/lessons/points.py` |
| `reading.json` | The texts of **Learn** → **Reading**, with their notes, glossaries, and questions | `tools/build_reading.py` from `tools/reading/` |
| `jokes.json` | The jokes and tongue twisters of **Culture** | `tools/build_jokes.py` from `tools/reading/jokes.py` |
| `grammar.json` | Meanings of the small grammar words, shown when one is tapped | by hand |
| `forms.json` | Inflected forms of the deck words, so any word in a sentence can be tapped | `tools/build_forms.py` from Lexique |
| `homophones.json` | Deck words that sound like other words, for listening cards | `tools/build_homophones.py` from Lexique |
| `differences.json` | One line on what tells words with the same English apart | by hand |
| `mistakes.json` | Common mistakes, their explanations and drills | by hand |
| `small_words.json` | The questions of Small words, why each answer is right, and what a word picked by mistake is for | `tools/build_small_words.py` from `tools/small_words.tsv`, `tools/small_words_reasons.tsv`, `tools/small_words_picked.tsv`, and `tools/small_words_open.tsv` |
| `which_tense.json` | The stories of Which tense?, why each tense fits, what another would say, and the page Compare the tenses | `tools/build_which_tense.py` from `tools/which_tense/` |
| `places.json` | Countries with their prepositions, for the questions of Small words on countries | `tools/build_countries.py` from `tools/countries.tsv` |
| `gender.json` | Endings, exceptions, and words that change meaning, for Le or la | by hand |
| `vocabulary_check.json` | The words of the vocabulary check in setup | `tools/build_vocabulary_check.py` |
| `ids.json` | Content IDs that were renamed or retired, cards that became two, and cards that an update gave to one region | by hand |

The format and the build steps are in [CONTENT.md](CONTENT.md).

### Install and update

`AppData.start()` runs these steps in the background on every start:

1. `PairSplitter` copies progress from the cards that taught two phrases to the card of the second one, once for each ([DATA.md](DATA.md#cards-of-two-phrases)). Then `IdUpdater.update()` moves progress from renamed IDs ([below](#learner-data-and-ids)).
2. `DeckRepository.installBundledDecks()` installs or updates the decks. If that fails, on a full disk for example, the cards already there stay in use and the next start tries again.
3. A restore that was cut short is finished ([DATA.md](DATA.md#restoring-and-taking-only-the-notes)).
4. `CardSplitter` copies progress to the cards that were split by region, once ([DATA.md](DATA.md#cards-split-by-region)).
5. `KnownSmallWords` marks the cards for *je*, *avec*, and the other small words known for a learner who was past A1 before 2.3.0, once ([DESIGN.md](DESIGN.md#small-words-with-a-card)).
6. Words whose card is gone leave the history of looked-up words.
7. `deckReady` turns true, and the screens that wait for the cards show them.
8. `OwnCards.refreshSearchTexts()` rewrites the search text of the learner's own cards where an earlier version normalised it another way.
9. If the sentences deck changed, its new sentences join the cards of the lessons already passed.

`OuiLearnApp` calls it on Android, and `DesktopContainer` and `IosContainer` on the others. On a device too full to open the database, a page says so and the start waits ([DATA.md](DATA.md#when-there-is-no-room-to-open-the-database)).

`DeckInstaller` updates each deck whose version in `index.json` is newer than the one recorded in settings:

- It writes every entry that is new or differs from the stored one. An unchanged entry keeps its row, `updatedAt` included.
- It creates the entry's French to English and English to French cards if they are missing, and its listening card while listening cards are on.
- It replaces the topic links. Only the topics deck has any, so a topic taken out of it loses its links.
- It deletes entries that left the deck, but only if the learner never studied, flagged, or prioritised them and wrote no note on them.

It never writes to existing cards or reviews. `DeckInstallerTest` checks each of these.

### Learner data and IDs

Progress points at content by ID, so an ID that has shipped keeps its meaning for good. `tools/known_ids.txt` records every ID there has been, and `deck/ids.json` lists those that left, either renamed to their replacement or retired. `IdRegistryTest` checks both against the decks. `IdUpdater` reads `ids.json` (through `ContentRepository.idChanges`) on every start and after a restore. It moves cards, reviews, notes, missed genders, the sorting history, lesson scores, and settings from renamed IDs to the current ones. When both IDs hold progress, it merges them with `ProgressMerge` from core. When there is nothing to move it runs a few small queries and writes nothing. If it fails, the decks still install, and it runs again on the next start.

[DATA.md](DATA.md) describes every piece of learner data, where it lives, the backup format, and the rules for changing any of it.

### Database (Room)

| Table | Key | Holds |
| --- | --- | --- |
| `entries` | `id` | One row per entry, with the columns queries filter on (deck, type, level, region, rank, place) and the full entry as JSON |
| `cards` | `entryId`, `direction` | FSRS state (stability, difficulty, due, state, step), flag (none, shaky, mastered, ignored), priority |
| `reviews` | a number of its own | Every review: rating, time taken, state before, and resulting interval |
| `entry_topics` | `topic`, `entryId` | Which entries belong to which topic, across all decks |
| `notes` | `entryId` | The learner's own note on a card. Bundled cards can have one too; deck updates never touch it (`Notes`) |
| `free_notes`, `note_links`, `note_words` | `id`, `noteId` | The learner's free notes, the texts they added to Reading (`OwnTexts`), their routines in weeks (`Courses`), the pages these are linked to, and the words added to the cards from them |
| `note_versions`, `deleted_notes` | `noteId`, `id` | What a restore needs to know about notes of both kinds ([DATA.md](DATA.md#notes)) |
| `lesson_records`, `lesson_marks` | `lessonId` | Each lesson's best run, and lessons marked done or not done by hand (`LessonProgress`) |
| `gender_missed` | `entryId` | Nouns missed in Le or la, with `seq` for their order (`GenderHistory`) |
| `activity_counts` | `name` | Practice totals, today's routine counts and their day (`ActivityProgress`) |
| `readings_done`, `readings_today`, `routine_days` | `readingId`, `day` | Texts read, texts opened today, and study days with the whole routine done |
| `goal_days`, `rest_days` | `day` | Study days on which the daily goal was met, as they happened, and those on which the routine asked for nothing (`ActivityProgress`) |

The progress stores in the last five rows (`data/Progress.kt`) answer from memory. They save in the background through `ProgressWriter`, one save at a time and in order.

What matters only on one device, such as the choices in a trainer, places in texts, the words looked up, and the drafts of cards and texts, is not in the database but in small files behind `KeyValueStore` ([DATA.md](DATA.md#where-it-is-stored)).

`ProgressWriter` is also the `Saver` that `StudyRepository`, `DeckRepository`, and `SettingsRepository` save the learner's changes through. It keeps a change that can't be saved and tries it again ([DATA.md](DATA.md#when-a-change-cant-be-saved)). A new kind of change goes through `saver.save` too. Its block may run a second time, so one that adds a row first looks whether it is there. What the app notes for itself, such as the time of the last backup, uses `SettingsRepository.record`, which fails at once instead.

A restore, a reset, `IdUpdater`, `PairSplitter`, `CardSplitter`, or `KnownSmallWords` writes the stores' tables inside its own transaction through `Progress.replacing`. That waits for earlier saves and reads the stores back afterwards.

`RouteScreen` shows every page under `UnsavedNotice`, on every platform. The notice reads `DataServices.unsaved`, and its **Try again** calls `retryUnsaved`.

Room runs as Kotlin Multiplatform code in `data`. KSP generates the database for each target (`kspAndroid`, `kspJvm`, and the two iOS ones), and `@ConstructedBy(OuiDatabaseConstructor::class)` points Room at the generated constructor on each one.

`OuiDatabase.configure` adds what every copy of the database needs, today the hand-written migrations. So a platform only chooses where the file lives and which SQLite driver opens it:

- `openDatabase` in the app uses `Room.databaseBuilder(context, …)` and Android's own SQLite.
- The desktop app opens `ouilearn.db` in its data folder with the bundled driver (`DesktopContainer`).
- The `data` tests use `Room.inMemoryDatabaseBuilder` with the bundled driver (`TestData.kt`).

The desktop and iOS wrap the bundled driver in `OwnDriver`. It notices a [damaged database](DATA.md#when-the-database-is-damaged), has the file checked before an update changes its tables, and sets a 512 KB `journal_size_limit` (`WAL_LIMIT_BYTES`) on every connection it opens, so the write-ahead log shrinks back after the first install instead of staying at about 14 MB beside the database. The limit belongs to each connection, and Room's open callback sees only the first one, often a reader. Android's own SQLite has the same limit already.

DAOs are `suspend` functions or return a `Flow`, as Room requires outside Android. A write of more than one statement goes through `OuiDatabase.writeTransaction` (`db/Transactions.kt`). It takes the writer connection and runs the block in one immediate transaction, and DAO calls inside it join that transaction.

Schemas are exported to `data/schemas/`. There is deliberately no destructive fallback. If Room can't migrate a database, it refuses to open it rather than wipe it. To change an entity:

1. Bump `OuiDatabase.VERSION`.
2. For additive changes (a new table, or a new column with a default), add `AutoMigration(from = old, to = new)`. For renames and data moves, add a `Migration` to `OuiDatabase.MIGRATIONS`.
3. Build once and the new schema appears in `data/schemas/`. Commit it. CI fails if you forget.

`MigrationTest` rebuilds every old schema from those files and fills it with a studied card, a review, a note, and a row of every other progress table. It then opens the database with the current code and checks that all of it is still there. It lives in the app and runs under Robolectric, because it builds the old schemas with Android's SQLite.

### Settings

`Settings` is one immutable data class, stored in DataStore by `SettingsRepository`. Every setup answer is a field here, so the setup screen and the Settings screen write the same values. Backups include the settings, except for keys that belong to the device: installed deck versions and automatic backup state. Each field has one line in `StoredSettings.kt`, which gives its key and is all that saving, loading, backup, and restore need. `SettingsRepositoryTest` fails for a field without one.

### The words

`DeckRepository` reads entries, notes, and topics, and installs the bundled decks. The rest of what the app asks of the words is in six parts it holds:

| Part | What it answers |
| --- | --- |
| `deck.finder` (`WordFinder`) | Words in running text, and the texts and lessons that use a word |
| `deck.answers` (`AnswerWords`) | Other words a typed or heard answer can be |
| `deck.trainers` (`TrainerWords`) | Nouns, verbs, phrases, and situations for the trainers |
| `deck.own` (`OwnCards`) | The learner's own cards |
| `deck.notes` (`Notes`) | The learner's notes, on words and free ones |
| `deck.search` (`SearchTexts`) | The text Browse searches |

A list worked out from every card is kept in `KeptLists` until the cards change. Anything that changes entries calls its `clear()` once the change is saved.

## Where each part lives

A path starting with `core`, `data`, or `ui` is under `src/commonMain/kotlin/app/ouilearn/` in that module. The links lead to how each part works.

| Part | Code |
| --- | --- |
| [Study session](STUDYING.md) | `ui/study`, `data/SessionBuilder.kt`, `data/SessionCards.kt`, `data/StudyRepository.kt`, `core/srs`, `core/answer` |
| [Sorting easier words](STUDYING.md#sorting-easier-words) | `ui/triage`, `data/Triage.kt` |
| [Today](FEATURES.md#today) | `ui/today`, `ui/components/Offer.kt`, `core/today`, `data/CardPace.kt` |
| [A word's page](FEATURES.md#a-words-page) | `ui/entry`, `ui/components/EntryDetails.kt`, `data/WordSentences.kt` |
| [Le or la](FEATURES.md#le-or-la) | `ui/gender`, `core/gender` |
| [Small words](FEATURES.md#small-words) | `ui/smallwords`, `core/smallwords`, `core/places`, `data/SmallWordsSetup.kt` |
| [Which tense?](FEATURES.md#which-tense) | `ui/whichtense`, `core/whichtense`, `data/WhichTenseSetup.kt` |
| [Conjugation](FEATURES.md#conjugation) | `ui/conjugation`, `core/conjugation` |
| [Phrase trainers](FEATURES.md#phrase-trainers) | `ui/phrases`, `core/phrases` |
| [Common mistakes](FEATURES.md#common-mistakes) | `ui/mistakes`, `core/mistakes` |
| [Learn](FEATURES.md#learn) | `ui/phrasebook` |
| [Lessons](FEATURES.md#lessons) | `ui/lessons`, `core/lessons` |
| [Reading](FEATURES.md#reading) | `ui/reading`, `core/reading` |
| [Topics](FEATURES.md#topics) | `ui/topics` |
| [Tapping words](FEATURES.md#tapping-words) | `core/text/WordMarker.kt`, `ui/components/Words.kt` |
| [Links and info](FEATURES.md#links-and-info) | `ui/components/Links.kt` |
| [Cards from a list](FEATURES.md#cards-from-a-list) | `ui/wordlist`, `core/wordlist`, `data/WordLists.kt` |
| [My notes](FEATURES.md#my-notes) | `ui/notes`, `core/notes`, `data/Notes.kt`, `data/NoteDrafts.kt` |
| [Browse](FEATURES.md#browse) | `ui/browse`, `core/text/BrowseSearch.kt` |
| [Drafts](FEATURES.md#drafts) | `ui/FormKeeper.kt`, `data/FormDrafts.kt` |
| [History of looked-up words](FEATURES.md#history) | `ui/lookedup`, `data/LookUps.kt` |
| [Search](FEATURES.md#search) | `ui/search`, `core/search` |
| [Routine](FEATURES.md#routine) | `core/routine`, `data/RoutineTracker`, `data/Routines`, `data/Courses`, `ui/routine` |
| [Streak](FEATURES.md#streak) | `StatsRepository`, `RoutineTracker`, `ActivityProgress` |
| [Progress](FEATURES.md#progress) | `ui/stats` |
| [Sharing progress](FEATURES.md#sharing-progress) | `ui/share`, `data/SharedProgress.kt` |
| [Interface language](FEATURES.md#interface-language) | `ui/AppLanguage.kt` |
| [English spelling](FEATURES.md#english-spelling) | `core/english/EnglishSpelling.kt`, `ui/EnglishChoice.kt` |
| [Punctuation](FEATURES.md#punctuation) | `core/text/Punctuation.kt`, `ui/components/French.kt` |
| [Appearance](FEATURES.md#appearance) | `ui/theme`, `ui/components/Motion.kt` |
| [Buttons and rows](FEATURES.md#buttons-and-rows) | `ui/components/Buttons.kt`, `ui/components/Chevron.kt` |
| [Motion and gestures](FEATURES.md#motion-and-gestures) | `ui/OuiLearnNavHost.kt`, `ui/components/Gestures.kt` |
| [Vibration and sounds](FEATURES.md#vibration-and-sounds) | `ui/components/Haptics.kt`, `ui/platform/Sounds.kt`, `sound/Sounds.kt` in the app |
| [Wide screens](FEATURES.md#wide-screens) | `ui/components/WideLayout.kt`, `ui/Tabs.kt`, `ui/components/AppSheet.kt`, `AppWindow.kt`, and `PageWindow.kt` for windows over a page, and `ui/components/Fold.kt` and `HalfOpen.kt` for phones that fold |
| [Keyboard](FEATURES.md#keyboard) | `ui/components/Shortcuts.kt` |
| [Mouse](FEATURES.md#mouse) | `ui/components/PointerInput.kt`, with `android` and `jvm` versions |
| [Setup and tour](FEATURES.md#setup-and-tour) | `ui/onboarding`, `ui/tutorial` |
| [Settings](FEATURES.md#settings) | `ui/settings` |
| [Backups](FEATURES.md#backups) | `data/BackupManager.kt`, `data/RestoreCopies.kt`, `core/backup` |
| [Anki export](FEATURES.md#anki-export) | `core/export/AnkiExporter.kt` |
| [Feedback](FEATURES.md#feedback) | `ui/feedback/Feedback.kt` |
| [Speech](FEATURES.md#speech) | `ui/platform/Speaker.kt`, `speech/Speaker.kt` in the app |
| [Reminder to look for an update](FEATURES.md#the-reminder-to-look-for-an-update) | `data/UpdateReminder.kt`, `ui/today/UpdateReminderDialog.kt`, `ui/platform/InstalledFrom.kt` |
| [Reminders](FEATURES.md#reminders) | `data/ReminderSchedule.kt`, `reminders/Reminders.kt` in the app |
| [Ways in from outside the app](FEATURES.md#ways-in-from-outside-the-app) | `Launch.kt` in the app and in `ui`, `Shortcuts.kt` in the app |
| [Widget](FEATURES.md#widget) | `widget/TodayWidget.kt` in the app |

`RouteScreen` draws the page for a route (`ui/Routes.kt`) and says where its links lead. The Compose navigation and the iOS app both use it. `RoutineKind.activity` (`ui/routine/Activity.kt`) has the name, icon, and page of each kind of practice.

## Rules to keep

| When you | Then |
| --- | --- |
| Save something the learner did | Go through `saver.save`, which keeps a change that a full disk refuses and tries it again. The block may run twice |
| Change entries in the database | Call `KeptLists.clear()` after the save (`DeckRepository.invalidateCaches()` from outside its parts), or lists worked out from them stay old |
| Add a setting | Give it one line in `StoredSettings.kt`. Its key never changes. One that only changes the look, sound, or feel also goes in `Settings.counted()`, or changing it has every count worked out again |
| Work out a count from the settings | Follow `SettingsRepository.counted`, not `settings`, and compare with `Settings.counted()` |
| Count cards, or read them for a session | Pass a `StudyScope`, so the number shown is the number studied |
| Add a kind of practice | Add a `RoutineKind` with its line in `activity` (`ui/routine/Activity.kt`), and for Today its case in `todaySteps`, and in `Drill` if it is a trainer (`ui/today/NextStep.kt`) |
| Ask questions in rounds | Use `Round` (`core/practice`), and keep the round by the ids of its questions. End it with `EndChoices`, so that what was missed can be practised, and keep no result of that extra round |
| Rename or remove content | List its ID in `ids.json`. An ID is never used again for something else |
| Change a table | Add a migration and commit the schema |
| Write shared code | `commonMain` has no Android or Java in it |
| Write a pattern (`Regex`) in shared code | An iPhone has an engine of its own. Read no text from an optional group, `(-t)?`, since one that was tried and given up keeps its text there. Put no single character beside `\p{…}` in a negated class, `[^\p{L}«]`, where it is passed over: write `(?![\p{L}«])[\s\S]`. Repeat no group without a limit, `(?:…)*`, on what a learner writes, since each turn goes one call deeper and a long text ends the app: `[\s\S]*?` up to a lookahead doesn't. Use no `(?<=\p{L})` on a text of any length, since each one goes through all the text before it |
| Give a page another layout at another width | Change sizes, paddings, and places around the page, never what stands above it. An `if (wide)` with the page in both halves makes a new page when the device is turned, and what was typed in it is gone. Android leaves the size to the app (`configChanges`), so nothing brings it back |
| Split a page at a phone's fold | Ask `LocalFold`, and lay the page out with `FoldHalves`, `HalfColumn`, or `rememberFoldLine`. For two columns in a `Row`, take their weights and gap from `rememberFoldColumns`. A part that moves from one half to the other needs `movableContentOf`, or what was typed in it is gone |
| Pass a function declared inside a composable | Pass a lambda, `{ answer(it) }`. Compose takes `::answer` for unchanged when what it captured has changed, and keeps the old one |

## Builds and CI

| Workflow | What it does | When it runs |
| --- | --- | --- |
| `ci.yml` | The checks, tests, and builds below | Pull requests, pushes to `main`, on demand |
| `desktop.yml` | Builds the unsigned desktop installers on Linux, Windows, and macOS, the portable Windows version with a voice, which it hears, the Flatpak, and the Microsoft Store package, which it installs and opens once | Pull requests that change `desktop` or the Gradle build files, on demand, and for a release |
| `french-voice.yml` | Builds the French voice for the portable Windows version, and keeps ONNX Runtime for it in the cache | From `desktop.yml`, twice a week, on demand, and pushes to `main` that change how ONNX Runtime is built |
| `ios.yml` | Runs the `core` and `data` tests on the iOS simulator, then the app's XCTests and UI tests on an iPhone simulator | Pull requests and pushes to `main` that change the shared modules, `ios`, the decks, or the build files, and on demand |
| `ios-layout.yml` | The iOS layout check: French, Québec French in the dark at a large text size, and an iPad held sideways | Pushes to `main` that change `ui`, `ios`, or the libraries' versions, and on demand |
| `ios-ipa.yml` | Builds the unsigned `.ipa` | Pushes to `main` that change `ios`, an `iosMain` folder, or the build files, on demand, and for a release |
| `codeql.yml` | Runs CodeQL, GitHub's code scanner, over the workflows and the actions in `.github/actions` | Pull requests, pushes to `main`, and once a week |
| `release.yml` | Builds everything, signs the Android files, and saves a draft release | By hand from the Actions tab, or on a pushed tag |

`ci.yml` has two jobs that run side by side, `app` and `desktop`. A third, `build`, passes when both have passed, and is the check that `main` requires. `desktop` runs the `desktop` tests in two halves on two runners, two JVMs at a time on each. `desktop.yml` runs them again on the packages' own Java, on each system. `app` goes through these steps in order:

1. The quick checks:
   - the generated Québec, Android, and iOS strings are current (`build_quebec_strings.py --check`, `build_android_strings.py --check`, `build_ios_strings.py --check`)
   - the list of names for routines in weeks is current (`build_course_routines.py --check`)
   - every sound and font has a licence entry (`check_assets.py`)
   - every source file has its notice, and every content file and deck a stated licence (`license_headers.py --check`)
   - the store text fits the stores' length limits, and the French has its no-break spaces (`check_store_text.py`)
   - the repository rules hold (`check_repo.py`)
2. The `core`, `data`, and `ui` tests on the JVM.
3. The app's unit tests, under Robolectric. They include the layout check: English, French, and Québec French on a phone at two text sizes, and tablets held both ways, some in the dark theme. Its reports are printed into the log, and its screenshots are in the run's `layout-check` artifact.
4. A debug build, an unsigned release build so that R8 problems show up before a release, and lint.
5. A check that no Kotlin/Native toolchain was downloaded, that the Room schema in `data/schemas` is committed, and that every shipped library is GPL-compatible.

CodeQL leaves out the Kotlin code, because it reads Kotlin up to 2.4 and the app is built with 2.5. It also leaves out the Swift in `ios`, which it could only read during a build on a Mac, and the Python tools, which only read the repository's own files.

`.github/actions/android` sets up the JDK, Gradle, and the Android SDK for the workflows, and validates the Gradle wrapper. `.github/actions/ios` adds Xcode, the Kotlin/Native cache, and the Xcode project.

The workflows pin each action to a commit. The repository uses standard SHA-1 git objects, which `actions/checkout` and F-Droid's build server can both read.

### Releases

`release.yml` checks the version and tag, waits for CI to pass on the commit, and builds the Android, desktop, and iOS files from it at the same time. The signing key is only in a job of its own, which checks out no code. A last job names the files, attests them, writes the notes, and saves a draft. A person publishes the draft, which makes the tag. If any build fails, no draft is saved. [MAINTAINING.md](../MAINTAINING.md#every-release) has the steps, the names of the files, and what each check stops on.

Release builds are reproducible, which [MAINTAINING.md](../MAINTAINING.md#f-droid) explains.

`app/src/main/baseline-prof.txt` names the app's own code as what Android compiles ahead of time (a baseline profile); the libraries bring theirs. Gradle packs the compiled profile in `assets/dexopt`, where Google Play and the app itself read it. The task `installProfileRelease` packs it once more in `assets/art-profile`, where newer Android versions (seen on Android 17) look as they install an app from anywhere else. Those compile the app's code before its first start. Older ones do it overnight, on the charger.
