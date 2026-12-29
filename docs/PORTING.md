# How the code is shared between platforms

OuiLearn runs on Android, on Linux, Windows, and macOS ([DESKTOP.md](DESKTOP.md)), and on iPhone and iPad ([IOS.md](IOS.md)), all from the same Kotlin code. This page says how that code is split, what each platform adds to it, and the rules shared code follows. [ARCHITECTURE.md](ARCHITECTURE.md) says what is in each module.

Kotlin Multiplatform compiles the code for the JVM, which runs Android and the desktop systems, and natively for iOS. The screens are written with Compose, which JetBrains ships for the desktop and iOS as Compose Multiplatform. Room and DataStore, which hold progress and settings, have multiplatform versions too. Every platform reads and writes learner data with the same code, so a backup from one means the same thing on another.

The content is JSON in `app/src/main/assets/deck`, and every platform ships the same files. The Python scripts in `tools/` build that JSON and check the repository, on the maintainer's machine and in CI. What they write is committed, so no app build runs them, F-Droid's included.

## Shared code and its platform pieces

`core`, `data`, and `ui` keep nearly everything in `commonMain`, which can't use Java, Android, or iOS APIs. What needs the platform is an `expect` function there, with a version for each target:

| Module | Targets | What each platform gives it |
| --- | --- | --- |
| `core` | JVM, for Android and the desktop alike, and iOS | `Accents`, which removes and joins accents, and `BackupCodec`, which compresses and encrypts backups. `foldAccents` handles plain text and the usual accented letters itself, and only calls the platform for the rest |
| `data` | Android, JVM, and iOS | In `Platform.kt`: a lock, the first day of the week, a blocking read at start-up, and reading and replacing a small file. The platform also opens the database and the settings file, and hands `AppData` an `AssetLoader`, a `DocumentFiles`, and a `KeyValueStore` for small preferences. Android and the desktop share the code in `javaMain`, which uses Java's own classes |
| `ui` | Android, JVM, and iOS | In `ui/platform`: dates and times in the interface's locale, file and folder pickers, sharing, the notification permission, system settings, keeping the screen on, and the back gesture. Elsewhere in `ui`: the interface language, the wallpaper's colours, the system's animation setting, vibration, and what a mouse does |

The iOS targets are only set up with `-Pouilearn.ios=true`. Without it, no Kotlin/Native toolchain is downloaded, and the F-Droid build works as before.

## What each platform adds

| | Android (`app`) | Desktop (`desktop`) | iPhone and iPad (`ios`) |
| --- | --- | --- | --- |
| `AppServices` | `AppContainer` | `DesktopContainer` | `IosContainer` |
| Frame around the pages | `OuiLearnNavHost` in an activity | `OuiLearnNavHost` in a window, with a menu bar and a tray icon | SwiftUI tabs, bars, sheets, and alerts. `Pages` gives it a view controller for each page |
| Database | Android's own SQLite | Room's bundled SQLite driver | Room's bundled SQLite driver |
| Small preferences | Preference files (`AndroidKeyValueStore`) | JSON files (`FileKeyValueStore`) | JSON files (`FileKeyValueStore`) |
| Speech | The system's speech engine | A separate process: `ouilearn-french-voice` on Linux and in one portable Windows version, `say`, or `System.Speech` | `AVSpeechSynthesizer` |
| Reminders | WorkManager, with an alarm for the next one | Notifications while the app is open | Local notifications for the coming two weeks |
| Also | The widget, launcher shortcuts, text from other apps, and right-click menus with a mouse | Right-click menus, scrollbars, and text that can be selected | The Today widget, the actions under the icon, and the Shortcuts actions |

Android's own backup and the packed copy it can take of a large database are in `app` too ([DATA.md](DATA.md#where-it-is-stored)).

### The iOS versions of the JVM pieces

These are in `core/src/iosMain`. Accents are removed with Foundation's canonical decomposition, which splits off the combining marks so they can be dropped. Backups use PBKDF2-HMAC-SHA256 from CommonCrypto, gzip from zlib, and AES-256-GCM from CryptoKit. CryptoKit has no Objective-C interface, so the Swift app hands it to Kotlin as `BackupCipher`. `BackupFormatTest` is in `commonTest` and reads the backups from every version on the simulator. The encrypted ones are read in `ios/Tests`, with CryptoKit.

### Between Kotlin and Swift

The boundary is kept small. Swift calls `OuiLearnApp.start` and asks `OuiLearnApp.pages` for pages. It implements `BackupCipher` and `PageHost`, the frame that the pages ask to open, close, and show things, and it tells WidgetKit when the widget's file has changed.

Touchlab's [SKIE](https://skie.touchlab.co), which makes Kotlin flows and suspend functions read like Swift, is not used. It is a compiler plugin that needs a new release for each Kotlin version.

### The licence and the App Store

The Free Software Foundation holds that the App Store's terms conflict with the GPL, and VLC was pulled from the App Store over this in 2011. OuiLearn's code therefore has an additional permission under GPL section 7 for Apple's App Store and TestFlight ([APP-STORE-PERMISSION.md](../APP-STORE-PERMISSION.md)), and contributions come under it too. It covers the code only. The card content keeps its CC BY-SA 4.0 licence.

## Rules for shared code

- Logic that isn't about one platform goes in `core/src/commonMain`, or in `data/src/commonMain` when it reads or writes learner data.
- In `commonMain`, use only Kotlin's standard library and kotlinx libraries, plus Room and DataStore in `data` and Compose Multiplatform in `ui`. Time and dates go through `kotlin.time` and kotlinx-datetime. The device's time zone comes from `currentZone()` in `data`, which also takes the short names a computer can be set to, such as `EST`; the library's own way fails on those.
- Tests go in `commonTest`, which every platform runs, or in `jvmTest` when they read the repository's files. A new `expect` function in `core` gets a test in `commonTest`.
- Read and write backups through `BackupFile`, and move progress from renamed IDs through `IdUpdater`, so both work the same everywhere.
- Learner data follows [DATA.md](DATA.md): stable IDs, [stable stored names](DATA.md#stored-names), and a backup format that only grows.
- New libraries must be compatible with GPL v3, and preferably multiplatform.
