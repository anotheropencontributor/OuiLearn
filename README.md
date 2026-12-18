# OuiLearn

OuiLearn is a free app for learning French, from your first words to C2. It is built on spaced repetition: each word you learn is a card, and [FSRS](https://github.com/open-spaced-repetition), the algorithm used by recent versions of Anki, brings it back shortly before you're likely to forget it. Around the cards are 130+ texts to read, 100+ lessons and several kinds of practice. Tap a word in any of them and it joins the same daily reviews.

It runs on Android and on Linux, Windows and macOS, with the same screens on each, and a backup file carries your progress from one to another. It works offline, with no account, no ads and no tracking, and it is free software.

## Features

- About 20,000 words, the most common first. Each card has translations, examples, synonyms, opposites and a register label. Hand-written cards add expressions and idioms, constructions such as *avoir beau* and *quitte à*, and linking words. Study French → English, English → French or both. Flip the card and grade yourself, or type the answer and have its gender and accents checked. Mark any card **Mastered**, **Shaky** or **Ignored**, and turn on listening cards to be asked about a word you hear.
- France and Québec French. Your region's words come first, the other region's are labelled, and you choose whether to study them. Speech uses a France or Québec voice, and the interface is in English, French or Québec French.
- A start at your level. Setup asks for your level, or suggests one from up to 48 words you say you know. Above A1, **Fill in the gaps** goes through the easier words, one by one or as a list, so you only learn the ones you missed.
- 130+ texts from A1 to C2. Everyday notes and messages and well-known stories retold in simple French come first: La Fontaine, Perrault, Marie de France, the Comtesse de Ségur, Québec legends, Hugo, Verne, Dumas. From B2 come the originals, among them Molière, Madame de La Fayette, Baudelaire, Maupassant, Colette, Proust, Laure Conan and Émile Nelligan, with philosophy, politics and law from France and Québec, from Voltaire and Olympe de Gouges to George Sand and Madame de Staël. Each text has the English on request, a glossary for old words, a note on its context and questions. Whole stories are read a page at a time and open where you stopped.
- 100+ lessons from A1 to C2. Most teach something you want to say, such as ordering at a café, talking about last weekend or disagreeing politely, and over 20 take one grammar point each. A lesson has key phrases with audio, examples, a short conversation and four kinds of exercises, and every answer is explained. Its last links lead to more practice on the same point: Conjugation in the lesson's tenses, Le or la, or a trainer that asks the lesson's own expressions first. The app suggests the lessons that use the most words you already know.
- Any word, one tap. Tap a word in a lesson, a text or a situation to see its meaning, gender and register, and choose **Add to my new cards**. In a browser, an e-book or a chat, select or share a French word to look it up in OuiLearn. If it isn't in the decks, one tap makes it your own card.
- Practice beyond the cards. Conjugation in the tenses you pick. Trainers for expressions, constructions and linking words. **Le or la?**, which teaches the endings that give away a noun's gender. **100+ common mistakes** that English speakers make, explained and drilled. **Situations**: ways to thank someone, disagree or change the subject, from formal to casual.
- 22 topics, from shopping, health and work to arts and culture, slang and texting. Focus on a topic to bring its words into your new cards, or practise it on its own.
- A pace you set. Daily limits keep the reviews manageable, and when the day's cards are done, **Keep going** adds a few more. A routine plans each day's reviews, practice and reading, with rest days, streaks and long-term goals. There are reminders, a home-screen widget, a study calendar and a list of the words you keep forgetting.
- Your progress stays yours. No internet permission, no ads, no analytics. Updates keep your progress. Export a backup, encrypted with AES-256-GCM if you set a password, back up every day to a folder you choose, or export your cards to Anki.
- Comfortable to use. Light, dark and pure black themes in your wallpaper's colours or one of nine colour sets. Adjustable text size, font and contrast, animations you can slow down or turn off, and labels for screen readers. With a keyboard, every answer has a key, and tablets and desktop windows get their own layouts. English meanings follow US, Canadian or UK spelling.

[docs/DESIGN.md](docs/DESIGN.md) describes each of these in full.

## Installing

On Windows, install OuiLearn from the Microsoft Store, which keeps it up to date:

<a href="https://apps.microsoft.com/detail/9NLR0GPDM2P5"><picture><source media="(prefers-color-scheme: dark)" srcset="https://get.microsoft.com/images/en-us%20light.svg"><img src="https://get.microsoft.com/images/en-us%20dark.svg" width="200" alt="Get it from Microsoft"></picture></a>

Or download the file for your device from the [latest release](https://github.com/anotheropencontributor/OuiLearn/releases/latest): the `.apk` for Android, the `.msi` for Windows, the `.dmg` for Macs with Apple silicon, or the `.flatpak`, `.deb` or `.rpm` for Linux. [docs/INSTALL.md](docs/INSTALL.md) ([en français](docs/INSTALL.fr.md)) explains which file to pick, how to install, update and remove it, where your progress is kept, and what to do when Windows or macOS warns that the app isn't signed.

An iPhone and iPad app is built from the same code ([docs/IOS.md](docs/IOS.md)). It is not on the App Store, and the unsigned file on each release can't be installed on a device.

## Building

Requirements: JDK 17 or newer and the Android SDK (platform 37.2, build tools 36).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew :core:jvmTest        # scheduler, answer checking, backups, deck and ID checks
./gradlew :desktop:run         # the desktop app (Linux, Windows, macOS)
```

The scheduling, answer-checking, content, backup and export logic lives in `core`, a Kotlin Multiplatform module with no Android code, so it is tested with a plain JDK and shared by every platform ([docs/PORTING.md](docs/PORTING.md)). The Android app is in `app`, the desktop app in `desktop` and the iPhone and iPad app in `ios`, which needs a Mac with Xcode ([docs/IOS.md](docs/IOS.md)).

### Release builds and signing

Release builds are signed only when signing details are supplied, either in a `keystore.properties` file at the project root (ignored by git):

```properties
store_file=release.jks
store_password=…
key_alias=…
key_password=…
```

or through the `OUILEARN_STORE_FILE`, `OUILEARN_STORE_PASSWORD`, `OUILEARN_KEY_ALIAS` and `OUILEARN_KEY_PASSWORD` environment variables. The release workflow decodes a base64 keystore from the `RELEASE_KEYSTORE_BASE64` secret.

Release builds are set up to be reproducible for F-Droid: no build timestamps, no VCS info, the dependency metadata block is left out of the APK, and the two small native libraries that come with Compose and DataStore are packaged as they are, so the APK doesn't depend on whether the build machine has an Android NDK.

## Updating without losing progress

Card content and your progress are stored separately, linked by permanent card ids, so new deck versions add and update cards without touching your history. When a card is merged into another, your history moves with it. Database changes ship with Room migrations (never a wipe), the schema history lives in `data/schemas`, and tests check that deck updates, migrations and backups from every version keep progress. To move to another phone or to a computer, use **Settings → Backups and data → Export backup**, then **Restore backup** on the other device. [docs/DATA.md](docs/DATA.md) describes what is stored and the backup format.

## Documentation

- [CHANGELOG.md](CHANGELOG.md): what changed in each version
- [docs/DESIGN.md](docs/DESIGN.md): what the app is for, what each part of it does and why
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): modules, database, how sessions are built, CI and releases
- [docs/CONTENT.md](docs/CONTENT.md): card format, how the decks are generated, shipping content updates, sending corrections
- [docs/DATA.md](docs/DATA.md): what the app stores about you, the backup format, and the rules that keep updates from losing progress
- [docs/INSTALL.md](docs/INSTALL.md) ([en français](docs/INSTALL.fr.md)): installing, updating and removing OuiLearn on Android, Windows, macOS and Linux, and the warnings for unsigned apps
- [docs/DESKTOP.md](docs/DESKTOP.md): the desktop app on Linux, Windows and macOS, where it keeps your progress, and how it differs from the phone
- [docs/MICROSOFT_STORE.md](docs/MICROSOFT_STORE.md): the Windows package for the Microsoft Store, what Partner Center asks for and how each release reaches the Store
- [docs/IOS.md](docs/IOS.md): the iPhone and iPad app, how it is built, and how it differs from Android
- [docs/PORTING.md](docs/PORTING.md): how the code is shared between platforms, and what each platform adds
- [MAINTAINING.md](MAINTAINING.md): releases, signing keys, interface strings, dependency and data updates
- [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md): what the Google Play listing needs and where it is in the repository
- [CONTRIBUTING.md](CONTRIBUTING.md): how to report bugs, suggest changes and send pull requests
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md): community standards and how to report unacceptable behaviour
- [ACCESSIBILITY.md](ACCESSIBILITY.md): screen reader, visual, motion and input support, and how to report accessibility issues
- [SECURITY.md](SECURITY.md): how to report a security problem privately
- [PRIVACY.md](PRIVACY.md): the privacy policy

## Licences and credits

OuiLearn is written and maintained by **Adil Amarsi**. Copyright © 2026 Adil Amarsi.

- App code: [GNU GPL v3](LICENSE), with an [additional permission](APP-STORE-PERMISSION.md) for Apple's App Store and TestFlight. Each of our source files starts with a copyright and licence notice, which reserves text and data mining in the EU except as the GPL allows.
- Card content: [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE), including material adapted from Lexique 4.15, Lexique 3.83 and Wiktionary. The original texts in Reading are in the public domain, apart from the French Constitution, reused under the Licence Ouverte 2.0, and the Canadian Charter of Rights and Freedoms, reproduced in both its official languages under Canada's Reproduction of Federal Law Order.
- Third-party credits: [NOTICE.md](NOTICE.md)

## AI disclosure

Parts of OuiLearn's code and content were written with the help of AI tools. The maintainer, Adil Amarsi, directs the project and decides what ships. If you spot a mistake, use **Report a problem with this card** in the app or open an issue. [CONTRIBUTING.md](CONTRIBUTING.md) says what a useful report or suggestion includes.
