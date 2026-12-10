# Other platforms

OuiLearn is an Android app, and F-Droid comes first. Versions for iOS, desktop Linux (Debian and Fedora), Windows and macOS may follow. This page records the language decision, how the code is split so far, and what each platform would still need, so the groundwork laid in 0.4.0 can be picked up later without starting over.

## The decision: Kotlin, with a shared core

Four options were weighed in 0.4.0:

- **Kotlin with Kotlin Multiplatform (chosen).** About nine tenths of the program code is already Kotlin; the rest is the Python tools. (The lessons, stories and topic cards are written as Python data files, but those are content.) Kotlin Multiplatform compiles the same code for the JVM, which runs Android and the desktop systems, and natively for iOS. The screens are Jetpack Compose, which JetBrains also ships for iOS and desktop as Compose Multiplatform, so most screen code can move too. Room and DataStore, which hold progress and settings, both have multiplatform versions. That keeps one language, one build and one set of tests.
- **Rewriting the core in Rust.** One native library for every platform, but the core would be rewritten, then bound back into Kotlin and Swift (with a generator such as UniFFI). F-Droid would need a Rust toolchain for every build, and the screens would still be separate. The app's computing is light, a few hundred cards to schedule and one answer to check at a time, so Rust's speed would buy nothing.
- **A separate native app per platform** (Swift, C#, GTK). Each would carry its own scheduler, answer checker and backup reader, and they would drift apart until a backup from one no longer meant the same thing in another.
- **Porting the Python tools.** The scripts in `tools/` build the JSON content and check the repository. They run on the maintainer's machine and in CI, never in the app, and the JSON they write is committed, so no app build runs them, F-Droid's included. Python runs on every desktop system. They stay in Python.

What settles it: a learner's data has to mean the same thing everywhere, and the surest way is for every platform to run the same code to read and write it.

## How the code is split

- **`core`**, a Kotlin Multiplatform module.
  - `commonMain`: everything that isn't about Android. The FSRS scheduler, answer checking, the deck model and parser, lessons, reading, common mistakes, the le or la trainer, finding words in text, verb conjugation, the Anki export, the backup format, IDs and the merge rules for moved progress. Code here can't use Java or Android APIs, so the compiler keeps it portable.
  - `jvmMain`: the two pieces that need the JVM. `Accents.jvm.kt` removes accents with Java's Unicode normalizer, and `BackupCodec` encrypts and compresses backups with Java's cryptography and gzip.
  - `commonTest` runs on every platform; `jvmTest` holds the tests that read the repository's files.
  - Only the JVM target is set up, which serves both Android and desktop. Without a native target, no Kotlin/Native toolchain is downloaded, so the F-Droid build works as before.
- **`app`**, Android only: the screens (Jetpack Compose), the database (Room), settings (DataStore), lesson scores, missed genders and the sorting history (SharedPreferences), speech, reminders, the widget, files and backups, and the links in from other apps.
- **`app/src/main/assets/deck`**: the content as JSON. Every platform ships the same files.

## What each platform still needs

### Desktop: Linux, Windows and macOS

The core already runs there. A desktop app is a new module using Compose Multiplatform for desktop:

1. **Screens.** Move the screens into a shared module, swapping Android resources (`R.string`, `stringResource`) for Compose Multiplatform resources and Android-only calls for small interfaces. The strings files convert directly, French and Québec French included.
2. **Database.** Room's multiplatform setup with the bundled SQLite driver (`androidx.sqlite:sqlite-bundled`), with the same schema and migrations. The DAOs are already all `suspend` or `Flow`, as Room needs outside Android; `withTransaction` becomes `useWriterConnection { it.immediateTransaction { … } }`.
3. **Settings.** DataStore's multiplatform version, with the same keys.
4. **Lesson scores, missed genders, sorting history.** A small key-value file; the formats are in [DATA.md](DATA.md).
5. **Speech.** The system voices: speech-dispatcher on Linux, the Windows speech API, macOS's own voices. A free engine such as eSpeak NG (GPL v3) could fill the gaps.
6. **Packages.** Compose Multiplatform builds `.deb`, `.rpm`, `.msi` and `.dmg` installers. Flathub would be the natural free-software store for Linux.

### iOS

1. **Targets.** Add `iosArm64()` and `iosSimulatorArm64()` to `core/build.gradle.kts`. Building for iOS needs a Mac with Xcode, so CI would need a macOS runner.
2. **The two JVM-only pieces**, in `iosMain`:
   - Removing accents: Foundation's canonical decomposition, then dropping the combining marks. `AccentsTest` must pass.
   - Backups: PBKDF2-HMAC-SHA256 and AES-256-GCM from Apple's CommonCrypto and CryptoKit, or from a multiplatform cryptography library, plus gzip, following the layout in [DATA.md](DATA.md#encrypted-files). Move `BackupFormatTest` to `commonTest`, reading its files through a small `expect` function, so the backups from every version are checked on iOS too.
3. **Screens.** Compose Multiplatform for iOS, or SwiftUI on top of the shared core.
4. **Database and settings.** Room with the bundled driver and DataStore, as on desktop.
5. **Speech.** `AVSpeechSynthesizer` has voices for France and Canada.
6. **Distribution.** The App Store needs an Apple developer account, and there is no F-Droid for iOS. Worth settling before any work starts: the Free Software Foundation holds that the App Store's terms conflict with the GPL, and VLC was pulled from the App Store over this in 2011. The copyright holder can publish their own code there, but code from other contributors would need their permission, so decide the policy before outside contributions reach the iOS version.

### For every platform

- Read and write backups through `BackupFile` and `IdChanges` from core, so a backup moves between platforms unchanged.
- Run the same `ids.json` update on start and after a restore, as `IdUpdater` does on Android, using `ProgressMerge`.
- Keep the stored names and setting keys in [DATA.md](DATA.md#stored-names).

## Rules that keep porting possible

- Logic that isn't about Android goes in `core/src/commonMain`, with its tests in `commonTest` unless they read files.
- In `commonMain`, use only Kotlin's standard library and kotlinx libraries. Anything that needs the platform becomes an `expect` function, with a test in `commonTest` that every platform runs.
- Learner data follows [DATA.md](DATA.md): stable IDs, stable stored names, and a backup format that only grows.
- Content stays JSON in `assets/deck`.
- New libraries must be GPL v3 compatible, and preferably multiplatform. kotlinx.serialization, kotlinx.coroutines, Room and DataStore all are.

## Next steps, in order

1. **A shared data module.** Move `data/db` (entities, DAOs, the database) and the repositories into a multiplatform module with Room's multiplatform setup. The SQL stays as it is, and with it the rules that build a study session; only the database builder and the transactions change. This is the largest piece of logic still in `app`.
2. **Shared screens** with Compose Multiplatform, starting with the study screen.
3. **A desktop app**, since the JVM target already works and it needs no new toolchain.
4. **iOS**, once the distribution question above is settled.
