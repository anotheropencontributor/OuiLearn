# Architecture

This page is a map of the code for anyone changing it. [STUDYING.md](STUDYING.md) and [FEATURES.md](FEATURES.md) say how each part works, and [DESIGN.md](DESIGN.md) gives the reasons behind what it does.

## Modules

- `core`: a Kotlin Multiplatform module with no Android in it. It holds the FSRS scheduler, answer checking, the deck model and parser, lessons, reading, common mistakes, the le or la trainer, the word finder, the verb conjugator, the backup format, content IDs and the rules for merging moved progress, and the Anki exporter. `commonMain` can't use Java or Android APIs. Two pieces need the JVM: `Accents`, which removes and joins accents, and `BackupCodec`, which compresses and encrypts backups. They are in `jvmMain`, and their iOS versions are in `iosMain`. The JVM target serves Android and the desktop. The iOS targets are only set up when Gradle gets `-Pouilearn.ios=true`. `./gradlew :core:jvmTest` runs the tests, including those that validate the bundled decks and check every content ID. [PORTING.md](PORTING.md) explains the split.
- `data`: a Kotlin Multiplatform module with Android and JVM targets, plus iOS targets with the same property. It holds the learner's data: the Room database (entities, DAOs, and migrations), the repositories, `SettingsRepository` on DataStore, backups, the progress stores, and `IdUpdater`. It has no Android in `commonMain`. The platform gives it a database builder (`openDatabase` in the app), an `AssetLoader`, and a `DocumentFiles`. On Android, Room opens the same `ouilearn.db` file as before, through the platform's SQLite. `./gradlew :data:jvmTest` runs its tests on the desktop JVM with the bundled SQLite driver, which the desktop app uses too.
- `ui`: a Kotlin Multiplatform module with the same targets as `data`, for what the screens share. It holds every screen, its view model, and the navigation (`OuiLearnNavHost`), as well as the theme and the shared parts of the screens in `ui/components`. Every interface string is here as a Compose Multiplatform resource (`ui/src/commonMain/composeResources`, read through the generated `Res` class in `app.ouilearn.ui.res`). Its `commonMain` has no Android in it. The wallpaper colours and the system's animation setting are `expect` functions in `theme/Theme.kt`. What else depends on the system is in `ui/platform`: dates and times in the interface's locale, file and folder pickers, the notification permission, system settings, keeping the screen on, and the back gesture. `./gradlew :ui:compileKotlinJvm` builds the desktop side.
- `app`: the Android app. It has `OuiLearnActivity`, `AppContainer`, WorkManager for reminders, the widget, speech, and sounds. It also has the Android pieces of the data layer:
  - `openDatabase`, `AndroidAssets`, `AndroidDocumentFiles`, and the DataStore files
  - `AndroidKeyValueStore`, the small preference files behind `TriageHistory`, `LastActivity`, `ReadingPositions`, `ConjugationSetup`, `PhraseSetup`, and `WaitingTexts`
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

`AppServices` in `ui` adds what the platform provides: speech, sounds, automatic backups, and launcher icons. `AppContainer` on Android, `DesktopContainer` on the desktop, and `IosContainer` on iOS implement it, and hand the `DataServices` part on to their `AppData`. The platform provides it to the screens as `LocalAppServices`. Screens create their view models through `appViewModel { services -> … }`, passing each view model the repositories it uses, or `DataServices` where it needs many of them. `PageWordsViewModel`, behind the taps on words, is the one that keeps `AppServices`, because it builds its tools only once a sentence needs them. View models don't read platform resources. A message for the screen is an enum (for example `SettingsMessage`) that the screen turns into text.

## Data

### Decks on disk

`app/src/main/assets/deck/` holds the bundled content:

| File | What it is | Made by |
| --- | --- | --- |
| `index.json` | List of decks and their versions | by hand |
| `core.json` | Hand-written expressions (idioms among them), constructions, linking words, and beginner essentials | by hand |
| `frequency.json` | The word list: about 19,700 cards for the most frequent lemmas of Lexique | `tools/build_frequency_deck.py` |
| `sentences.json` | Lesson key phrases and corrected Common mistakes examples, as cards | `tools/build_sentences.py` |
| `topics.json` | Topic lists and topic-only cards | `tools/build_topics.py` from `tools/topics/` |
| `situations.json` | Situations for **Browse** → **Situations** | by hand |
| `lessons.json` | Lessons for **Learn** → **Lessons** | `tools/build_lessons.py` from `tools/lessons/` |
| `points.json` | Grammar points for **Browse** → **Grammar**, each with its names, lessons, common mistakes, tenses, and sentences from the texts | `tools/build_points.py` from `tools/lessons/points.py` |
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

On every start, `AppData.start()` first runs `IdUpdater.update()` (see below), then calls `DeckRepository.installBundledDecks()`. After that, `CardSplitter` copies progress to cards that were split by region, once ([DATA.md](DATA.md#cards-split-by-region)). Once the decks are ready, `OwnCards.refreshSearchTexts()` rewrites the stored search text of the learner's own cards where an earlier version normalised it another way. If an update of the decks fails, on a full disk for example, the cards already there stay in use and the next start tries again. All of it runs in the background. `OuiLearnApp` calls it on Android, and `DesktopContainer` and `IosContainer` on the others. On a device too full to open the database, a page says so and the start waits ([DATA.md](DATA.md#when-there-is-no-room-to-open-the-database)).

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
| `notes` | `entryId` | The learner's own note on a card. Bundled cards can have one too; deck updates never touch it (`Notes`) |
| `free_notes`, `note_links`, `note_words` | `id`, `noteId` | The learner's free notes, the texts they added to Reading (`OwnTexts`), their routines in weeks (`Courses`), the pages these are linked to, and the words added to the cards from them |
| `note_versions`, `deleted_notes` | `noteId`, `id` | What a restore needs to know about notes of both kinds ([DATA.md](DATA.md#notes)) |
| `lesson_records`, `lesson_marks` | `lessonId` | Each lesson's best run, and lessons marked done or not done by hand (`LessonProgress`) |
| `gender_missed` | `entryId` | Nouns missed in Le or la, with `seq` for their order (`GenderHistory`) |
| `activity_counts` | `name` | Practice totals, today's routine counts and their day (`ActivityProgress`) |
| `readings_done`, `readings_today`, `routine_days` | `readingId`, `day` | Texts read, texts opened today, and study days with the whole routine done |
| `goal_days`, `rest_days` | `day` | Study days on which the daily goal was met, as they happened, and those on which the routine asked for nothing (`ActivityProgress`) |

The progress stores in the last five rows (`data/Progress.kt`) answer from memory. They save in the background through `ProgressWriter`, one save at a time and in order.

`ProgressWriter` is also the `Saver` that `StudyRepository`, `DeckRepository`, and `SettingsRepository` save the learner's changes through. It keeps a change that can't be saved and tries it again ([DATA.md](DATA.md#when-a-change-cant-be-saved)). A new kind of change goes through `saver.save` too. Its block may run a second time, so one that adds a row first looks whether it is there. What the app notes for itself, such as the time of the last backup, uses `SettingsRepository.record`, which fails at once instead.

A restore, a reset, `IdUpdater`, or `CardSplitter` writes the stores' tables inside its own transaction through `Progress.replacing`. That waits for earlier saves and reads the stores back afterwards.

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
| [Study session](STUDYING.md) | `ui/study`, `data/SessionCards.kt`, `data/StudyRepository.kt`, `core/srs`, `core/answer` |
| [Sorting easier words](STUDYING.md#sorting-easier-words) | `ui/triage`, `data/Triage.kt` |
| [Today](FEATURES.md#today) | `ui/today`, `ui/components/Offer.kt`, `core/today`, `data/CardPace.kt` |
| [A word's page](FEATURES.md#a-words-page) | `ui/entry`, `ui/components/EntryDetails.kt`, `data/WordSentences.kt` |
| [Le or la](FEATURES.md#le-or-la) | `ui/gender`, `core/gender` |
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
| [Looked-up words](FEATURES.md#looked-up-words) | `ui/lookedup`, `data/LookUps.kt` |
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
| [Wide screens](FEATURES.md#wide-screens) | `ui/components/WideLayout.kt`, `ui/Tabs.kt` |
| [Keyboard](FEATURES.md#keyboard) | `ui/components/Shortcuts.kt` |
| [Mouse](FEATURES.md#mouse) | `ui/components/PointerInput.kt`, with `android` and `jvm` versions |
| [Setup and tour](FEATURES.md#setup-and-tour) | `ui/onboarding`, `ui/tutorial` |
| [Settings](FEATURES.md#settings) | `ui/settings` |
| [Backups](FEATURES.md#backups) | `data/BackupManager.kt`, `core/backup` |
| [Anki export](FEATURES.md#anki-export) | `core/export/AnkiExporter.kt` |
| [Feedback](FEATURES.md#feedback) | `ui/feedback/Feedback.kt` |
| [Speech](FEATURES.md#speech) | `ui/platform/Speaker.kt`, `speech/Speaker.kt` in the app |
| [Reminders](FEATURES.md#reminders) | `data/ReminderSchedule.kt`, `reminders/Reminders.kt` in the app |
| [Ways in from outside the app](FEATURES.md#ways-in-from-outside-the-app) | `Launch.kt` in the app and in `ui`, `Shortcuts.kt` in the app |
| [Widget](FEATURES.md#widget) | `widget/TodayWidget.kt` in the app |

`RouteScreen` draws the page for a route (`ui/Routes.kt`) and says where its links lead. The Compose navigation and the iOS app both use it. `RoutineKind.activity` (`ui/routine/Activity.kt`) has the name, icon, and page of each kind of practice.

## Rules to keep

| When you | Then |
| --- | --- |
| Save something the learner did | Go through `saver.save`, which keeps a change that a full disk refuses and tries it again. The block may run twice |
| Change entries in the database | Call `KeptLists.clear()` after the save (`DeckRepository.invalidateCaches()` from outside its parts), or lists worked out from them stay old |
| Add a setting | Give it one line in `StoredSettings.kt`. Its key never changes |
| Count cards, or read them for a session | Pass a `StudyScope`, so the number shown is the number studied |
| Add a kind of practice | Add a `RoutineKind` with its line in `activity` (`ui/routine/Activity.kt`), and for Today its case in `Drill` (`ui/today/NextStep.kt`) |
| Ask questions in rounds | Use `Round` (`core/practice`), and keep the round by the ids of its questions |
| Rename or remove content | List its ID in `ids.json`. An ID is never used again for something else |
| Change a table | Add a migration and commit the schema |
| Write shared code | `commonMain` has no Android or Java in it |
| Pass a function declared inside a composable | Pass a lambda, `{ answer(it) }`. Compose takes `::answer` for unchanged when what it captured has changed, and keeps the old one |

## Builds and CI

`.github/workflows/ci.yml` runs once per pull request update and on every push to main. It can also be started by hand. It runs these steps in order:

1. The quick checks:
   - the generated Québec, Android, and iOS strings are current (`build_quebec_strings.py --check`, `build_android_strings.py --check`, `build_ios_strings.py --check`)
   - the list of names for routines in weeks is current (`build_course_routines.py --check`)
   - every sound has a licence entry (`check_assets.py`)
   - every source file has its notice, and every content file and deck a stated licence (`license_headers.py --check`)
   - the repository rules hold (`check_repo.py`)
   - the store text in `fastlane/` fits the stores' length limits, and the French text has its no-break spaces (`check_store_text.py`)
2. The `core`, `data`, `ui`, and `desktop` tests on the JVM.
3. The app's unit tests, under Robolectric. They include the layout check: English, French, and Québec French on a phone at two text sizes, and tablets held both ways, some in the dark theme.
4. A debug build, an unsigned release build so that R8 problems show up before a tag, and lint.
5. A check that the Room schema in `data/schemas` is committed, with the diff if it isn't, and that every shipped library is GPL-compatible.

The layout check's reports are printed into the log. Its screenshots are in the run's `layout-check` artifact.

`.github/workflows/desktop.yml` builds the unsigned desktop installers on Linux, Windows, and macOS. It also builds the Microsoft Store package, which it installs and opens once on the runner as a check, and the Flatpak bundle. It runs on pull requests that change `desktop` or the Gradle build files, on demand, and from the release workflow. The files are the run's artifacts.

`.github/workflows/ios.yml` runs on a macOS runner. It runs the `core` and `data` tests on the iOS simulator, then the app's XCTests and UI tests on an iPhone simulator. It starts on pull requests that change the shared modules, `ios`, the decks, or the build files, on a push of such a change to `main`, and on demand.

- `.github/workflows/ios-layout.yml` runs the layout check on a push to `main` that changes `ui` or `ios`, and on demand. It covers French, Québec French in the dark at a large text size, and an iPad held sideways.
- `.github/workflows/ios-ipa.yml` builds the unsigned `.ipa` as the run's artifact. It runs on a push to `main` that changes `ios`, an `iosMain` folder, or the build files, on demand, and for the release workflow.

[IOS.md](IOS.md#ci-and-releases) has the details.

`.github/workflows/codeql.yml` runs CodeQL, GitHub's code scanner, on each pull request, on each push to `main`, and once a week. It reads the workflows and the actions in `.github/actions` without building anything, and its findings show under the repository's Security tab. It leaves out the Kotlin code, because CodeQL reads Kotlin up to 2.4 and the app is built with 2.5. It also leaves out the Swift in `ios`, which it could only read during a build on a Mac, and the Python tools, which only read the repository's own files.

`.github/actions/android` sets up the JDK, Gradle, and the Android SDK for the workflows. Setting up Gradle also validates the wrapper. `.github/actions/ios` adds Xcode, the Kotlin/Native cache, and the Xcode project for the iOS workflows.

`.github/workflows/release.yml` is run by hand from the Actions tab (Release, Run workflow) with the version to release. Pushing a tag `v<version>` starts it too. First it checks that:

- the version matches `versionName` and has a `CHANGELOG.md` entry
- `versionCode` is above the last published release's
- no release with that tag is published
- an existing tag is on the commit it builds

Then it waits up to an hour for CI's run on that commit to pass, and stops if it fails. It builds a release APK and app bundle, and a job with nothing else in it signs them with the key in the `RELEASE_KEYSTORE_BASE64` secret. Meanwhile `desktop.yml` builds the desktop packages and `ios-ipa.yml` the unsigned iPhone and iPad app from the same commit. A failed build stops the run before any draft is saved.

A last job saves a draft release targeting that commit. It holds:

- the APK
- the app bundle for Google Play (`StoreUpload-OuiLearn-GooglePlay-<tag>.aab`)
- the package for the Microsoft Store (`StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix`)
- the unsigned app for App Store Connect (`StoreUpload-OuiLearn-iOS-<tag>.ipa`)
- the desktop packages, including a zip of the Windows app to run without installing
- the install guide in English and French as single web pages, made from `docs/INSTALL.md` and `docs/INSTALL.fr.md` by `tools/build_install_guide.py`

The downloads are named `OuiLearn-<system>-<tag>`, each with its SHA-256. GitHub lists a release's files by name, so the three store files start with `StoreUpload-` to come after the downloads. A version with a suffix is a pre-release, and its draft has no store files.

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
- `app/src/main/baseline-prof.txt` names the app's own code as what Android compiles ahead of time (a baseline profile); the libraries bring theirs. Gradle packs the compiled profile in `assets/dexopt`, where Google Play and the app itself read it. The task `installProfileRelease` packs it once more in `assets/art-profile`, where newer Android versions (seen on Android 17) look as they install an app from anywhere else. Those compile the app's code before its first start. Older ones do it overnight, on the charger.
- The workflows pin each action to a commit. Dependabot opens monthly grouped updates for them and for the Gradle libraries, for versions that are at least a week old. The rest of the upkeep is in [MAINTAINING.md](../MAINTAINING.md).
