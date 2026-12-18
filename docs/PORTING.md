# How the code is shared between platforms

OuiLearn runs on Android, on Linux, Windows and macOS ([DESKTOP.md](DESKTOP.md)) and on iPhone and iPad ([IOS.md](IOS.md)), and all of them are built from the same Kotlin code. This page describes how that code is split, what each platform adds to it, and the rules shared code follows.

## Kotlin on every platform

Kotlin Multiplatform compiles the same code for the JVM, which runs Android and the desktop systems, and natively for iOS. The screens are written with Compose, which JetBrains ships for desktop and iOS as Compose Multiplatform. Room and DataStore, which hold progress and settings, have multiplatform versions too. So there is one language, one build and one set of tests, and every platform reads and writes learner data with the same code: a backup from one means the same thing on another.

The scripts in `tools/` are Python. They build the JSON content and check the repository, on the maintainer's machine and in CI, never in the app. The JSON they write is committed, so no app build runs them, F-Droid's included. (The lessons, stories and topic cards are written as Python data files, but those are content.)

## How the code is split

- `core`, a Kotlin Multiplatform module.
  - `commonMain`: everything that isn't about Android. The FSRS scheduler, answer checking, the deck model and parser, lessons, reading, common mistakes, the le or la trainer, finding words in text, verb conjugation, the Anki export, the backup format, IDs and the merge rules for moved progress. Code here can't use Java or Android APIs, so the compiler keeps it portable.
  - `jvmMain`: the two pieces that need the JVM. `Accents.jvm.kt` removes accents with Java's Unicode normalizer, and `BackupCodec` encrypts and compresses backups with Java's cryptography and gzip. `iosMain` has the same two for iOS.
  - `commonTest` runs on every platform; `jvmTest` holds the tests that read the repository's files.
  - The JVM target serves both Android and desktop. The iOS targets are set up only with `-Pouilearn.ios=true`, so without it no Kotlin/Native toolchain is downloaded and the F-Droid build works as before.
- `data`, a Kotlin Multiplatform module with Android and JVM targets, and iOS ones with the property: the database (Room, which also holds lesson scores, missed genders and practice counts), the repositories, settings (DataStore), backups, the progress stores and the ID updater. `commonMain` uses only Kotlin, kotlinx libraries, Room and DataStore; telling the time and dates go through `kotlin.time` and kotlinx-datetime. The small platform pieces (a lock, the first day of the week, a blocking read at start-up and reading and replacing a small file) are `expect` functions in `Platform.kt`. `AppData` builds the repositories and stores over the files a platform opens and runs the steps every platform shares: start-up (progress to renamed IDs, then the decks), restore, reset and the data lock. `FileKeyValueStore` keeps a `KeyValueStore` in a JSON file, for platforms without Android's preference files. Its tests run on the desktop JVM with Room's bundled SQLite driver, which the Android app doesn't ship.
- `ui`, a Kotlin Multiplatform module with Android and JVM targets, and iOS ones with the property: every screen, its view model and the navigation, plus the interface strings as Compose Multiplatform resources and the theme. The screens reach the app through `AppServices` (the repositories, speech, sounds, backups), provided by the platform as `LocalAppServices`. What depends on the system is in `ui/platform`: dates and times in the interface's locale, file and folder pickers, the notification permission, system settings, keeping the screen on and the back gesture, as `expect` functions or small interfaces. The JVM versions do without what the desktop doesn't have, such as the notification permission and the system back gesture.
- `app`, Android only: `OuiLearnActivity` and `AppContainer` (an `AppData` over Android's files, with speech, sounds and launcher icons), opening the database file, reading assets and picked files, the DataStore files, the small preference files behind `KeyValueStore`, speech, sounds, reminders, the widget, automatic backups, and the links in from other apps.
- `ios`, iOS only: `IosContainer` (an `AppData` in the app's Application Support folder, with speech, sounds, automatic backups, reminders and the widget's file), `Pages`, which gives the Swift app in `ios/App` a view controller for each page, and the entry point that app calls.
- `app/src/main/assets/deck`: the content as JSON. Every platform ships the same files.

## What each platform adds

### Desktop: Linux, Windows and macOS

The `desktop` module, described in [DESKTOP.md](DESKTOP.md), depends on `:ui` and provides `AppServices` (`DesktopContainer`) around `OuiLearnNavHost`. The database is opened with `Room.databaseBuilder` and the bundled SQLite driver, the settings with `PreferenceDataStoreFactory`, and the small preferences are `FileKeyValueStore` JSON files, all handed to an `AppData`. Speech runs the system's own tools (Speech Dispatcher or eSpeak NG on Linux, `say` on macOS, `System.Speech` on Windows) as separate processes, so no native library is linked. Compose Multiplatform builds the `.deb`, `.rpm`, `.msi` and `.dmg` installers, and `desktop/packaging/flatpak` builds a Flatpak bundle.

The screens have desktop layouts for wide windows (Settings beside its folders, Progress in two columns, Topics and Lessons as grids, setup as a centred card), right-click menus, scrollbars, selectable French and a list of the keyboard shortcuts on Ctrl / or F1.

### iPhone and iPad

The `ios` module and the Swift app in `ios/App`, described in [IOS.md](IOS.md). The iOS targets exist only when Gradle gets `-Pouilearn.ios=true`, so other builds never download the Kotlin/Native toolchain.

- The two JVM-only pieces in `core/src/iosMain`: removing accents with Foundation's canonical decomposition, dropping the combining marks; and backups, with PBKDF2-HMAC-SHA256 from CommonCrypto, gzip from zlib and AES-256-GCM from CryptoKit, which the Swift app hands to Kotlin as `BackupCipher` because CryptoKit has no Objective-C interface. `BackupFormatTest` is in `commonTest` and reads the backups from every version on the simulator; the encrypted ones are read in `ios/Tests` with CryptoKit.
- Database and settings: Room with the bundled driver and DataStore through `createWithPath`, in the app's Application Support folder, handed to an `AppData` by `IosContainer`.
- Screens: the shared Compose screens, each page in a `ComposeUIViewController` of its own inside a SwiftUI frame of tabs, navigation bars, sheets and alerts. `ui/src/iosMain` has the platform parts: dates through `NSDateFormatter`, the document and folder pickers, haptics, the language and the device's settings.
- The system's parts: reminders as local notifications set for the coming two weeks, the Today widget (a WidgetKit extension in Swift that shows a file the app writes for it), links into the app, the actions under its icon, the Shortcuts actions, the backup file type and the second app icon.
- Speech: `AVSpeechSynthesizer`, with the best installed voice for France or Canada.
- The Kotlin and Swift boundary is kept small: Swift calls `OuiLearnApp.start` and asks `OuiLearnApp.pages` for pages, implements `BackupCipher` and `PageHost` (the frame, which the pages ask to open, close and show things), and tells WidgetKit when the widget's file has changed. Touchlab's [SKIE](https://skie.touchlab.co), which makes Kotlin flows and suspend functions read like Swift, is not used; it is a compiler plugin that needs a release for each Kotlin version.
- Licence: the Free Software Foundation holds that the App Store's terms conflict with the GPL, and VLC was pulled from the App Store over this in 2011. OuiLearn's code has an additional permission under GPL section 7 for Apple's App Store and TestFlight ([APP-STORE-PERMISSION.md](../APP-STORE-PERMISSION.md)), and contributions come under it too. It covers the code only; the card content keeps its CC BY-SA 4.0 licence.
- Builds: CI builds the app, tests it in a simulator and attaches it to each release unsigned, as the file App Store Connect takes once it is signed.

### On every platform

- Read and write backups through `BackupFile` and `IdChanges` from core, so a backup moves between platforms unchanged.
- Run the same `ids.json` update on start and after a restore, through `IdUpdater` in `data`, which uses `ProgressMerge`.
- Keep the stored names and setting keys in [DATA.md](DATA.md#stored-names).

## Rules for shared code

- Logic that isn't about Android goes in `core/src/commonMain`, or in `data/src/commonMain` when it reads or writes learner data, with its tests in `commonTest` or `jvmTest`.
- In `commonMain`, use only Kotlin’s standard library and kotlinx libraries, plus Room and DataStore in `data` and Compose Multiplatform in `ui`. Anything that needs the platform becomes an `expect` function, with a test in `commonTest` that every platform runs.
- Learner data follows [DATA.md](DATA.md): stable IDs, stable stored names, and a backup format that only grows.
- Content stays JSON in `assets/deck`.
- New libraries must be GPL v3 compatible, and preferably multiplatform. kotlinx.serialization, kotlinx.coroutines, Room and DataStore all are.
