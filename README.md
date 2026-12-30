# OuiLearn

OuiLearn is a free app for English speakers learning French, from beginner to advanced (CEFR levels A1–C2).

Each word you learn becomes a flashcard that comes back just before you'd forget it (spaced repetition, using the same [FSRS](https://github.com/open-spaced-repetition) algorithm as Anki). There are also texts to read, lessons, and several kinds of practice, and a tap on any word in them looks it up.

OuiLearn runs on Android, Linux, Windows, and macOS. A backup file moves your progress from one device to another, and you can export your cards to Anki (a popular open-source flashcard app). The app works offline, with no account, ads, or tracking. The code is free software (GPL v3).

## Features

### Words and expressions

- The decks hold about 21,000 words, the most useful of each level first. Each card has translations, examples, synonyms, opposites, and a formality label (register). Hand-written cards cover expressions, idioms, linking words, and constructions such as *avoir beau* and *quitte à*.
- Study French to English, English to French, or both. Flip the card and grade yourself, or type the answer and have its gender and accents checked. Optional listening cards play a word or sentence you've met, and you say what it means or type what you hear.
- Your region's French comes first. A word that only France or only Québec uses has a card of its own with a label, and you decide whether to study the other region's. French is read aloud in a France or Québec voice where the device has one.
- Tap a word in any lesson, text, or situation to see its meaning, gender, and formality, and to add it to your cards. On Android you can also look up a word you select or share in another app, such as a browser or an e-book. If the decks don't have it, make a card of your own.
- A word's page leads to its synonyms and opposites, and to the expressions, common mistakes, lessons, and texts that go with it. The words you looked up stay under **History** in Browse for a week.
- Some ordinary words also have a vulgar or sexual meaning. It shows only if you turn on **Show explicit meanings** in Settings.
- Paste the vocabulary for a class, or open it as a file, and turn it into cards. You see what each line gives before anything is added.

### Reading, lessons, and practice

- There are 150+ texts to read. The early ones are everyday notes and messages, and famous stories retold in simple French, from La Fontaine and Perrault to Québec legends and Verne. From B2 most are originals, by authors such as Molière, Baudelaire, Colette, Proust, and Émile Nelligan, with some philosophy, politics, and law. Each has the English on request, a glossary, a background note, and questions. It can be read aloud, whole or one paragraph at a time, at a speed you choose. You can add texts of your own.
- **Culture**, in Reading, has short pieces about life in France and Québec, the books, films, songs, and shows people grew up with, and jokes and tongue twisters with what makes them funny.
- Most of the 150+ lessons teach you to say something: order at a café, talk about last weekend, disagree politely. About 50 teach a point of grammar or how French sounds. Each has key phrases with audio, examples, a short conversation, and exercises with every answer explained. All of them are open from the start, and the app suggests one that fits your level.
- Each point of grammar has a page with its lessons, common mistakes, practice, and sentences from the texts. One search finds words, lessons, grammar, situations, and texts, in French or English.
- Conjugation drills the tenses you pick. Other trainers drill expressions, constructions, and linking words. You can practise one family of expressions at a time, such as animals or feelings. **Small words** drills en and au, du and de, y and en, qui and que, the order of pronouns, and more, one group at a time or several mixed. **Which tense?** has 1,400+ questions in short stories on choosing between tenses, such as imparfait or passé composé, and on when to use the subjonctif. **Le or la?** teaches the endings that give away a noun's gender. The 100+ common mistakes English speakers make are each explained and drilled.
- **Situations** teaches ways to thank someone, disagree, or change the subject, from formal to casual. The 28 topics run from shopping, health, and work to slang and texting. Focus on one to bring its words into your new cards.
- Write a note beside a lesson, a text, or a word, such as a rule from class or a sentence you heard.

### Your plan and progress

- Setup asks for your level, or suggests one after a quick check of up to 18 words. Above A1, **Easier words** lets you sort the words below your level, so you only learn the ones you don't know.
- Today shows your cards, about how long they take, and one lesson, text, or exercise to do next. On a wide window your routine stands beside them. A daily limit keeps reviews manageable, and after a break you start again with a small number of cards.
- Plan flashcards, a tense, a group of small words or of tenses to tell apart, a topic, a lesson, or a text for the days you choose, with rest days. If you are new, a ready-made routine adds a little practice to your first two weeks. A routine can last several weeks, and you can send it to someone as a message. Up to three can be in use at once, such as your own and one for each class.
- See how many words you know at each level, practise the ones you keep forgetting, and set long-term goals. There are streaks, a study calendar, reminders, and a home-screen widget on Android.

### Your data, and how the app looks

- OuiLearn has no internet permission. Updates never reset your progress. You can export a backup, with a password if you like (AES-256-GCM), or have one saved every day to a folder you choose. Before a backup is restored, the app keeps a copy of the progress you had.
- The app itself is in English, French, or Québec French, and its English can use UK, US, or Canadian spelling. There are light, dark, and pure black themes and nine colour sets, or your wallpaper's colours on Android. Text size, font, contrast, and animations can all be changed.
- Tablets and desktop windows get wide layouts, with an overview beside texts, lessons, and word pages. On a phone that folds, pages split at the fold while it stands half open.
- The app works with TalkBack, VoiceOver, and NVDA or JAWS on Windows (through the Java Access Bridge), but not with Narrator or Linux screen readers. With a keyboard, every answer has its own key, and the arrow keys move around every page. [ACCESSIBILITY.md](ACCESSIBILITY.md) lists what is supported and the known limits.

If you teach French, [Using OuiLearn with a teacher](docs/TEACHERS.md) says what the app can add to a class, how to plan a routine for a whole course, and what to send your students.

## Installing

On Windows, the Microsoft Store is easiest and keeps the app up to date. On Android, [Obtainium](docs/INSTALL.md#with-obtainium) does the same with the versions on GitHub. It is a free app that you install first.

<a href="https://apps.microsoft.com/detail/9NLR0GPDM2P5"><picture><source media="(prefers-color-scheme: dark)" srcset="https://get.microsoft.com/images/en-us%20light.svg"><img src="https://get.microsoft.com/images/en-us%20dark.svg" height="55" alt="Get it from Microsoft"></picture></a>
<a href="docs/INSTALL.md#with-obtainium"><img src="docs/images/badge-obtainium.png" height="55" alt="Get it on Obtainium"></a>

Or download a file from the [latest release](https://github.com/anotheropencontributor/OuiLearn/releases/latest):

- Android: the `.apk`, the simplest way to start
- Windows: the `.msi`, or a portable `.zip` to run without installing. The one with `with-voice` in its name brings a natural French voice, and the smaller one uses the French voice you add to Windows
- Macs with Apple silicon: the `.dmg`
- Linux: the `.flatpak`, `.deb`, or `.rpm`

The install guide, [docs/INSTALL.md](docs/INSTALL.md) ([en français](docs/INSTALL.fr.md)), helps you pick a file, then install, update, or remove it. It also covers where your progress is kept and the warnings Windows and macOS show for unsigned apps.

The same code also builds an iPhone and iPad app ([docs/IOS.md](docs/IOS.md)). It isn't on the App Store, and the unsigned file attached to each release can't be installed on a device.

## Building

Requirements: JDK 17 or newer and the Android SDK (platform 37.2, build tools 36).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew :core:jvmTest        # scheduler, answer checking, backups, deck and ID checks
./gradlew :desktop:run         # the desktop app (Linux, Windows, macOS)
```

Scheduling, answer checking, content, backups, and exports live in `core`. It is a Kotlin Multiplatform module with no Android code, so every platform shares it and a plain JDK can run its tests ([docs/PORTING.md](docs/PORTING.md)). Each platform has its own module: `app` for Android, `desktop` for the desktop app, and `ios` for iPhone and iPad. The iOS app needs a Mac with Xcode ([docs/IOS.md](docs/IOS.md)).

### Release builds and signing

A release build is signed only if you supply signing details. One way is a `keystore.properties` file at the project root, which git ignores:

```properties
store_file=release.jks
store_password=…
key_alias=…
key_password=…
```

The other is the `OUILEARN_STORE_FILE`, `OUILEARN_STORE_PASSWORD`, `OUILEARN_KEY_ALIAS`, and `OUILEARN_KEY_PASSWORD` environment variables. The Release workflow builds without them and signs in a job of its own, with a base64 keystore from the `RELEASE_KEYSTORE_BASE64` secret.

Release builds are reproducible, which F-Droid needs. They contain no build timestamps or VCS info, and the APK leaves out the dependency metadata block. The small native libraries from Compose and DataStore are packaged as they are, so the APK is the same with or without an Android NDK on the build machine.

## Updating without losing progress

Card content and your progress are stored separately, linked by permanent card ids. Deck updates can add and change cards without touching your history, and when one card is merged into another, its history moves too. Database changes carry your data over (Room migrations), so nothing is ever wiped. Every past schema is kept in `data/schemas`. Tests check that deck updates, migrations, and backups from every past version keep progress.

To move to another phone or to a computer, use **Settings → Backups and data → Export backup**, then **Restore backup** on the other device. [docs/DATA.md](docs/DATA.md) describes what is stored and the backup format.

## Documentation

For learners and teachers:

| Page | What it covers |
| --- | --- |
| [docs/INSTALL.md](docs/INSTALL.md) ([en français](docs/INSTALL.fr.md)) | Installing, updating, and removing the app on each system |
| [docs/TEACHERS.md](docs/TEACHERS.md) | Using OuiLearn with a class, from finding a grammar point to a routine for a whole course |
| [docs/STUDENTS.md](docs/STUDENTS.md) | One page for teachers to send to their students |
| [ACCESSIBILITY.md](ACCESSIBILITY.md) | Screen readers, text size, motion, and keyboards |
| [PRIVACY.md](PRIVACY.md) | The privacy policy |
| [CHANGELOG.md](CHANGELOG.md) | What changed in each version |

How the app works:

| Page | What it covers |
| --- | --- |
| [docs/DESIGN.md](docs/DESIGN.md) | What each part of the app does, and why it is that way |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | A map of the code: modules, database, tests, and CI |
| [docs/FEATURES.md](docs/FEATURES.md) | How each screen and feature works in the code |
| [docs/STUDYING.md](docs/STUDYING.md) | How a study session is put together |
| [docs/CONTENT.md](docs/CONTENT.md) | The card format, how the decks are built, and how to change them |
| [docs/DATA.md](docs/DATA.md) | What the app stores about a learner, the backup format, and the rules that keep progress safe |
| [docs/PORTING.md](docs/PORTING.md) | How the platforms share code, and what each one adds |
| [docs/DESKTOP.md](docs/DESKTOP.md), [docs/IOS.md](docs/IOS.md) | The desktop app, and the iPhone and iPad app |

Contributing and maintaining:

| Page | What it covers |
| --- | --- |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Reporting bugs, suggesting changes, and sending pull requests |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | How people are expected to behave here |
| [SECURITY.md](SECURITY.md) | Reporting a security problem privately |
| [MAINTAINING.md](MAINTAINING.md) | Releases, signing keys, interface strings, dependencies, and data updates |
| [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md), [docs/MICROSOFT_STORE.md](docs/MICROSOFT_STORE.md) | The store listings |
| [docs/LICENSING.md](docs/LICENSING.md) | Which licence covers what, and how to give credit |

## Licences and credits

OuiLearn is written and maintained by **Adil Amarsi**. Copyright © 2026 Adil Amarsi.

- App code: [GNU GPL v3](LICENSE), with an [additional permission](APP-STORE-PERMISSION.md) for Apple's App Store and TestFlight. Each of our source files starts with a copyright and licence notice. The notice reserves text and data mining in the EU, except as the GPL allows.
- Card content: [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE). The lessons, expressions, common mistakes, questions of Small words and Which tense?, and many of the example sentences were written for OuiLearn. The word list is adapted from Lexique 4.15 and Wiktionary.
- Reading texts: the original texts are in the public domain, with two exceptions. The French Constitution is reused under the Licence Ouverte 2.0. The Canadian Charter of Rights and Freedoms is reproduced in both official languages under Canada's Reproduction of Federal Law Order.
- Third-party credits: [NOTICE.md](NOTICE.md)

[docs/LICENSING.md](docs/LICENSING.md) shows it all in one place: what was made for OuiLearn under each licence, what comes from others, and how to credit what you reuse.

## AI disclosure

Parts of OuiLearn's code and content were written with the help of AI tools. Everything made with them was reviewed and edited by hand. The maintainer, Adil Amarsi, develops the app, directs the project, and decides what ships. If you spot a mistake, use **Report a problem with this card** in the app or open an issue. [CONTRIBUTING.md](CONTRIBUTING.md) says what a useful report or suggestion includes.
