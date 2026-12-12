# OuiLearn

OuiLearn is an Android app for learning French, from your first words up to C2. It is built on spaced repetition: your cards are scheduled with [FSRS](https://github.com/open-spaced-repetition), the algorithm used by recent versions of Anki.

Besides the flashcards, the app has lessons, famous stories and poems, and lists of expressions for everyday situations. When a word in any of them is new to you, tap it and choose **Add to my new cards**. It joins your daily reviews like any other card, and FSRS shows it again shortly before you're likely to forget it.

Beginners can start with the A1 lessons and the simple retellings of La Fontaine and Perrault. If you already speak some French, you can skip the words you know and fill in the ones you missed. Advanced learners get idioms, register, the passé simple and the original texts of Hugo, Baudelaire and Proust. France and Québec French are both covered, and you can select either or both to learn.

## Features

### Lessons, reading and situations

These three are tabs under **Learn**.

- **Lessons**: 62 lessons from A1 to C1. Each one is about something you want to be able to say, such as ordering at a café, talking about last weekend, disagreeing politely or reporting what someone said. The lesson explains the point in plain English, then gives key phrases with audio, examples, a short conversation and four kinds of exercises. Every answer is explained. **Picked for you** shows the lessons at your level that use the most words you already know, and Today shows one of them under **A lesson for you**. Optional **Stars and points** can be turned off in Settings or on the Lessons tab.
- **Reading**: 29 stories, poems, philosophical excerpts and civic texts (public domain, plus official bilingual excerpts from the Canadian Charter of Rights and Freedoms). Up to B1 they are retold in simple French (La Fontaine's fables, Perrault's fairy tales, Daudet's *Monsieur Seguin's Goat*). From B2 you read the originals by La Fontaine, Pascal, Voltaire, Hugo, Verne, Verlaine, Rimbaud, Baudelaire, Maupassant, Zola, Proust, Louis Hémon (*Maria Chapdelaine*, set in Québec) and the Canadian Charter. Old words have their own glossary, and a button shows the English under each paragraph.
- **Situations**: different ways to thank someone, disagree, reassure or change the subject, sorted from formal to casual, with a drill for picking the right register.
- **Common mistakes** that English speakers make in French, explained and practised, and **Le or la?**, which teaches the noun endings that give away a word's gender.
- **Conjugation**: endless practice of verb forms in the tenses you pick, typed or on flip cards, or translating conjugated verbs between French and English. A verb, or one of its forms, can go to your new cards in one tap.

Lessons, stories, situations, mistakes and word pages link to each other. From a lesson you can go to the story or the situations that use it, and a word's page lists the lessons where it comes up.

### Flashcards

- About 8,000 of the most common French words (from Lexique and Wiktionary), plus hand-written cards for expressions, constructions such as *avoir beau* and *quitte à*, linking words and idioms. Cards have translations, examples, synonyms, opposites and register labels.
- Tap any word in a lesson, story or situation to see its meaning, level, gender, type and register, and add it to your new cards. A lesson can add all of its words at once. With **Underline words to learn** turned on, the words you haven't learned yet have a dashed line under them.
- 22 **Topics**, which cover the everyday themes of the Council of Europe's CEFR (introducing yourself, daily life, shopping, the weather, free time) as well as work, health, **Arts and culture**, slang and texting. When you focus on a topic, you choose how its words join your new cards: **This topic first**, before everything except words you added yourself, until you've started them all, or **Mix it in** with the rest. You can also practise a topic on its own.
- **Easier words**: if you start above A1, Today offers **Sort one by one** and **Pick from a list** for the words below your level, so you only learn the ones you don't know yet.
- Study French → English, English → French, or both. Flip the card and grade yourself, or type the answer and get checks for gender and accents.
- Mark any card **Mastered**, **Shaky** or **Ignored**. Mastered cards come back every few months and shaky ones the next day.
- A word you forget comes back later the same day, even past the daily review limit. The number on Today is exactly what the session holds.

### Looking words up

- Select a French word in your browser, an e-book or a chat and pick OuiLearn from the menu, or share it to the app. If the word isn't in the decks, one tap turns it into your own card.
- Add your own cards with the + button in Browse.

### Keeping going

- **Progress** has a study calendar, **Words that trip you up** (the ones you keep forgetting), your retention, and interactive 30-day and 14-day charts.
- Daily goals, streaks, up to five daily reminders, a home-screen widget and shortcuts on the app icon.
- The small **(i)** next to a feature explains what it does and has its settings.

### Settings and your data

- The interface is in English, French or Québec French, and text-to-speech can use a France or Québec voice.
- Material 3 with your wallpaper's colours or one of nine colour sets, from calm (Lavender, Café au lait) to bright (Raspberry, Sunflower, Tricolore), each in light, dark and pure black. Higher contrast, adjustable text size and font, and animations you can slow down or turn off. Every screen has labels for screen readers such as TalkBack.
- Swipe sideways to change tabs, leave a screen, or go on to the next question once you've answered. Vibration, soft sound effects with their own volume, and confetti for your goals can each be turned off under **Vibration and effects**.
- No internet permission, no ads and no analytics. You can export a backup (encrypted with AES-256-GCM if you set a password), back up every day to a folder you choose, and export your cards to Anki.

## Building

Requirements: JDK 17 or newer and the Android SDK (platform 37.2, build tools 36).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew :core:jvmTest        # scheduler, answer checking, backups, deck and ID checks
```

The scheduling, answer-checking, content, backup and export logic lives in `core`, a Kotlin Multiplatform module with no Android code, so it can be tested with a plain JDK and shared by future iOS and desktop versions ([docs/PORTING.md](docs/PORTING.md)). The Android app is in `app`.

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

Card content and your progress are stored separately, linked by permanent card ids, so new deck versions add and update cards without touching your history. When a card is merged into another, your history moves with it. Database changes ship with Room migrations (never a wipe), the schema history lives in `app/schemas`, and tests check that deck updates, migrations and backups from every version keep progress. To move to another phone, use **Settings → Backups and data → Export backup**, then **Restore backup** on the new phone. [docs/DATA.md](docs/DATA.md) describes what is stored and the backup format.

## Documentation

- [CHANGELOG.md](CHANGELOG.md): what changed in each version
- [docs/DESIGN.md](docs/DESIGN.md): what the app is for and why it works the way it does
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): modules, database, how sessions are built, CI and releases
- [docs/CONTENT.md](docs/CONTENT.md): card format, how the decks are generated, shipping content updates, sending corrections
- [docs/DATA.md](docs/DATA.md): what the app stores about you, the backup format, and the rules that keep updates from losing progress
- [docs/PORTING.md](docs/PORTING.md): why the app stays in Kotlin, and what iOS and desktop versions would need
- [MAINTAINING.md](MAINTAINING.md): releases, signing keys, dependency and data updates, F-Droid
- [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md): what the Google Play listing needs and the steps in the Play Console
- [CONTRIBUTING.md](CONTRIBUTING.md): how to report bugs, suggest changes and send pull requests, including AI-assisted ones
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md): community standards and how to report unacceptable behaviour
- [ACCESSIBILITY.md](ACCESSIBILITY.md): screen reader, visual, motion and input support, and how to report accessibility issues
- [SECURITY.md](SECURITY.md): how to report a security problem privately

## Licences and credits

OuiLearn is written and maintained by **Adil Amarsi**. Copyright © 2026 Adil Amarsi.

- App code: [GNU GPL v3](LICENSE). Each of our source files starts with a copyright and licence notice, with a paragraph on AI: tools that help with the code are welcome, and the GPL applies to models trained on it. [AI-TRAINING.md](AI-TRAINING.md) explains.
- Card content: [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE), including material adapted from Lexique 4.15, Lexique 3.83 and Wiktionary. The original texts in Reading are in the public domain, apart from the Canadian Charter of Rights and Freedoms, reproduced in both its official languages under Canada's Reproduction of Federal Law Order.
- Third-party credits: [NOTICE.md](NOTICE.md)

## AI disclosure

Parts of OuiLearn, including some code and content, were written with the help of AI tools (Claude and Gemini). A human maintainer, Adil Amarsi, directs the project and decides what ships. If you spot an error in a card, please use **Report a problem with this card** in the app or open an issue. Reviews and suggestions are welcome, whether you wrote them yourself or with an AI tool. [CONTRIBUTING.md](CONTRIBUTING.md) explains what a good one includes.
