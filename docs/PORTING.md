# How the code is shared between platforms

OuiLearn runs on Android, on Linux, Windows, and macOS ([DESKTOP.md](DESKTOP.md)), and on iPhone and iPad ([IOS.md](IOS.md)). All of them are built from the same Kotlin code. This page describes how that code is split, what each platform adds to it, and the rules shared code follows.

## Kotlin on every platform

Kotlin Multiplatform compiles the same code for the JVM, which runs Android and the desktop systems, and natively for iOS. The screens are written with Compose, which JetBrains ships for desktop and iOS as Compose Multiplatform. Room and DataStore, which hold progress and settings, have multiplatform versions too. So there is one language, one build, and one set of tests. Every platform reads and writes learner data with the same code, so a backup from one platform means the same thing on another.

The scripts in `tools/` are Python. They build the JSON content and check the repository, on the maintainer's machine and in CI, never in the app. The JSON they write is committed, so no app build runs them, F-Droid's included. (The lessons, stories, and topic cards are written as Python data files, but those are content.)

## How the code is split

- `core` is a Kotlin Multiplatform module.
  - `commonMain`: everything that isn't about Android. The FSRS scheduler, answer checking, the deck model and parser, lessons, reading, common mistakes, the le or la trainer, finding words in text, verb conjugation, the Anki export, the backup format, IDs, and the merge rules for moved progress. Code here can't use Java or Android APIs, so the compiler keeps it portable.
  - `jvmMain`: the two pieces that need the JVM. `Accents.jvm.kt` removes accents with Java's Unicode normalizer. `foldAccents` in `commonMain` handles plain text and the usual accented letters itself, and only calls it for the rest. `BackupCodec` encrypts and compresses backups with Java's cryptography and gzip. `iosMain` has the same two for iOS.
  - `commonTest` runs on every platform. `jvmTest` holds the tests that read the repository's files.
  - The JVM target serves both Android and the desktop. The iOS targets are only set up with `-Pouilearn.ios=true`. Without it, no Kotlin/Native toolchain is downloaded, and the F-Droid build works as before.
- `data` is a Kotlin Multiplatform module with Android and JVM targets, plus iOS targets when the property is set.
  - It holds the database (Room, which also keeps lesson scores, missed genders, and practice counts), the repositories, the settings (DataStore), backups, the progress stores, and the ID updater.
  - `commonMain` uses only Kotlin, kotlinx libraries, Room, and DataStore. Time and dates go through `kotlin.time` and kotlinx-datetime.
  - The small platform pieces are `expect` functions in `Platform.kt`: a lock, the first day of the week, a blocking read at start-up, and reading and replacing a small file.
  - `AppData` builds the repositories and stores over the files a platform opens. It also runs the steps every platform shares: start-up (progress to renamed IDs, then the decks), restore, reset, and the data lock.
  - `FileKeyValueStore` keeps a `KeyValueStore` in a JSON file, for platforms that don't have Android's preference files.
  - The module's tests run on the desktop JVM with Room's bundled SQLite driver, which the Android app doesn't ship.
- `ui` is a Kotlin Multiplatform module with Android and JVM targets, plus iOS targets when the property is set.
  - It holds every screen, its view model, and the navigation, as well as the theme and the interface strings as Compose Multiplatform resources.
  - The screens reach the app through `AppServices` (the repositories, speech, sounds, and backups), which the platform provides as `LocalAppServices`.
  - What depends on the system is in `ui/platform`, as `expect` functions or small interfaces: dates and times in the interface's locale, file and folder pickers, the notification permission, system settings, keeping the screen on, and the back gesture. The JVM versions do without what the desktop doesn't have, such as the notification permission and the system back gesture.
- `app` is Android only. It has `OuiLearnActivity` and `AppContainer`, which is an `AppData` over Android's files, with speech, sounds, and launcher icons. It also opens the database file, reads assets and picked files, and holds the DataStore files and the small preference files behind `KeyValueStore`. Speech, sounds, reminders, the widget, automatic backups, and links in from other apps are here too.
- `ios` is iOS only. `IosContainer` is an `AppData` in the app's Application Support folder, with speech, sounds, automatic backups, reminders, and the widget's file. `Pages` gives the Swift app in `ios/App` a view controller for each page. The module also has the entry point that the Swift app calls.
- `app/src/main/assets/deck` holds the content as JSON. Every platform ships the same files.

## What each platform adds

### Desktop: Linux, Windows, and macOS

The `desktop` module is described in [DESKTOP.md](DESKTOP.md). It depends on `:ui` and provides `AppServices` (`DesktopContainer`) around `OuiLearnNavHost`. The database is opened with `Room.databaseBuilder` and the bundled SQLite driver, and the settings with `PreferenceDataStoreFactory`. The small preferences are `FileKeyValueStore` JSON files. All of them are handed to an `AppData`. Speech runs the system's own tools as separate processes, so no native library is linked: Speech Dispatcher or eSpeak NG on Linux, `say` on macOS, and `System.Speech` on Windows. Compose Multiplatform builds the `.deb`, `.rpm`, `.msi`, and `.dmg` installers, and `desktop/packaging/flatpak` builds a Flatpak bundle.

The screens have layouts for wide windows. Settings shows its folders beside the open one, Progress has two columns, and Topics and Lessons are grids. A text, a lesson, and the other pages that are read have an overview panel beside them, studying and the trainers keep their card or question in the middle with the session or the round in a corner panel, and setup is a centred card. Every page's top bar runs the whole width, and a page in a column scrolls from its empty sides. The desktop also has right-click menus, scrollbars, selectable French, and a list of the keyboard shortcuts on Ctrl / or F1.

### iPhone and iPad

The iPhone and iPad app is the `ios` module and the Swift app in `ios/App`, described in [IOS.md](IOS.md). The iOS targets only exist when Gradle gets `-Pouilearn.ios=true`, so other builds never download the Kotlin/Native toolchain.

- The two JVM-only pieces have iOS versions in `core/src/iosMain`. Accents are removed with Foundation's canonical decomposition, which splits off the combining marks so they can be dropped. Backups use PBKDF2-HMAC-SHA256 from CommonCrypto, gzip from zlib, and AES-256-GCM from CryptoKit. CryptoKit has no Objective-C interface, so the Swift app hands it to Kotlin as `BackupCipher`. `BackupFormatTest` is in `commonTest` and reads the backups from every version on the simulator. The encrypted ones are read in `ios/Tests` with CryptoKit.
- Database and settings: Room with the bundled driver, and DataStore through `createWithPath`, both in the app's Application Support folder. `IosContainer` hands them to an `AppData`.
- Screens: the shared Compose screens, each page in its own `ComposeUIViewController`, inside a SwiftUI frame of tabs, navigation bars, sheets, and alerts. `ui/src/iosMain` has the platform parts: dates through `NSDateFormatter`, the document and folder pickers, haptics, the language, and the device's settings.
- The system's parts: reminders as local notifications set for the coming two weeks, and the Today widget, a WidgetKit extension in Swift that shows a file the app writes for it. There are also links into the app, the actions under its icon, the Shortcuts actions, the backup file type, and the second app icon.
- Speech: `AVSpeechSynthesizer`, with the best installed voice for France or Canada.
- The boundary between Kotlin and Swift is kept small. Swift calls `OuiLearnApp.start` and asks `OuiLearnApp.pages` for pages. It implements `BackupCipher` and `PageHost`, which is the frame that the pages ask to open, close, and show things. It also tells WidgetKit when the widget's file has changed. Touchlab's [SKIE](https://skie.touchlab.co), which makes Kotlin flows and suspend functions read like Swift, is not used. It is a compiler plugin that needs a new release for each Kotlin version.
- Licence: the Free Software Foundation holds that the App Store's terms conflict with the GPL, and VLC was pulled from the App Store over this in 2011. OuiLearn's code has an additional permission under GPL section 7 for Apple's App Store and TestFlight ([APP-STORE-PERMISSION.md](../APP-STORE-PERMISSION.md)), and contributions come under it too. It covers the code only. The card content keeps its CC BY-SA 4.0 licence.
- Builds: CI builds the app, tests it in a simulator, and attaches it unsigned to each release. That is the file App Store Connect takes once it is signed.

### On every platform

- Read and write backups through `BackupFile` and `IdChanges` from core, so a backup moves between platforms unchanged.
- Run the same `ids.json` update on start and after a restore, through `IdUpdater` in `data`, which uses `ProgressMerge`.
- Keep the stored names and setting keys in [DATA.md](DATA.md#stored-names).

## Rules for shared code

- Logic that isn't about Android goes in `core/src/commonMain`, or in `data/src/commonMain` when it reads or writes learner data. Its tests go in `commonTest` or `jvmTest`.
- In `commonMain`, use only Kotlin’s standard library and kotlinx libraries, plus Room and DataStore in `data` and Compose Multiplatform in `ui`. Anything that needs the platform becomes an `expect` function, with a test in `commonTest` that every platform runs.
- Learner data follows [DATA.md](DATA.md): stable IDs, stable stored names, and a backup format that only grows.
- Content stays JSON in `assets/deck`.
- New libraries must be GPL v3 compatible, and preferably multiplatform. kotlinx.serialization, kotlinx.coroutines, Room, and DataStore all are.
