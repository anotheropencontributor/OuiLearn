# Changelog

What changed in each version. The short summary F-Droid shows is in `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`.

## 1.0.0-rc.11 (versionCode 14)

Grammar words listed and tappable like any word in Browse, word taps that split *ne… que* from its verb, levels reviewed across the whole frequency deck, swear words kept out of new cards and lists, clearer glosses, the Canadian Charter credited and quoted in full, six new topics and about 600 topic words, seven false friends, endless conjugation practice, practice counts kept in backups, and progress that is saved even when you leave a screen at once.

### Words and taps

- Browse lists grammar words like every other word, with no separate tag or filter, and each one can be tapped. A card spelled like a grammar word keeps the grammar meaning beside it: **neuf** shows nine as well as brand new, and the same goes for mille, cent, car, moi, par, contre and others.
- In **n'allait que**, tapping **n'** or **que** explains *ne… que*, and tapping **allait** shows *aller*. The same holds for *ne… plus*, *ne… guère* and *ne… point*, also around compound tenses.
- A negation that is an expression of its own stays one word to tap: **tu n'as qu'à**, **il ne fait que**, and the new cards **ce n'est que** (it's only, not until), **il n'y a que** and **il n'y a qu'à**. *Ne… plus que* (now only) is recognised too.
- **J'ai plus de temps** no longer reads as *plaire*, and **au plus jeune** no longer reads as *au plus* (at most).
- **Il n'y avait que**, **il n'y aura qu'à** and **ce n'était que** are recognised as the expressions *il n'y a que*, *il n'y a qu'à* and *ce n'est que* in any tense, not only the present.
- Browse finds accented verb forms and grammar words however they are typed: **été** and **fûmes** now show *être* when verb forms are listed. Before, a search with an accent missed them unless the infinitive happened to contain the same letters.
- Swear words show in Browse only when the whole word or one of its meanings is searched for, or once started. Before, typing a single letter listed them among the results.
- The **Conjugations** header on a word's page tells screen readers it is a button that shows or hides the tables, and it and the scroll arrow on long screens follow the **Animations** setting.

### Levels and content

- The frequency deck's levels were reviewed across the whole deck: everyday words (weekdays, food, clothes, nationalities) moved down, and words that film subtitles made look common (parier, capitaine, vaisseau) moved up. Levels remain OuiLearn's own estimate, not an official CEFR list.
- Cards that owed their place to a more common word spelled the same were fixed: **as** (ace) no longer counts the *as* of *tu as*, and **bouge**, **aura** and **mets** moved up. Heraldry senses no longer come first for **parti** and **coupé**, and entries that came from names in film subtitles (**wu**) are left out of new cards. About 25 other glosses that led with a rare sense now lead with the everyday one (**taille** is size, **touche** is a key, **coordonnées** are contact details). 57 common verbs got the same fix: **garer** is to park, not to cover, **assister** is to attend before it is to assist, and **ignorer** is not to know before it is to ignore. **Lover** (to coil a rope) is left out of new cards, and **damer** and **saurer** moved up to C1 and C2.
- Swear words and the letter **a** are left out of new cards, levels, topics and Le or la. They can still be found by searching Browse and added by hand. Cards already started are paused, with a button to keep reviewing them.
- Glosses that were dictionary definitions or spelling notes now give the meaning (noël, foi, soûler, quincaillerie and others), and sexual or swearing senses were removed from cards for everyday words.
- Reading: the Canadian Charter's English is credited as the official text, and articles 2 and 15 (1) are quoted in full. *Prolétariat* in the *Misérables* preface is now translated as proletariat.

### Topics

- Six new topics follow the everyday themes of the Council of Europe's CEFR: **Introducing yourself and others**, **Daily life and routine**, **In town and finding the way**, **Shopping and services**, **Weather and seasons** and **Sport and free time**. There are now 22.
- The existing topics gained about 600 words and expressions. **Work and careers** has *postuler*, *poser sa candidature* (with a note on *appliquer*), *entretien d'embauche* and *alternance*; **Health and medicine** has organs, conditions and the people you see (*angine*, *entorse*, *mutuelle*, *kinésithérapeute*, *sage-femme*); travel, food, housing, money, law, technology, the environment and school grew too.
- Topic words that led with a rare meaning now lead with the one a learner needs (*panne* is a breakdown, *assiette* a plate, *plante* a plant), and topic words that subtitles had placed at C1 (*autobus*, *gomme*, *chargeur*) moved down.

### Common mistakes

- Seven new false friends, each with examples and drills: **un poste** and **postuler**, not *une position* and *appliquer*; **agenda** (a diary; a meeting has an *ordre du jour*); **large** (wide); **location** (a rental); **supporter** (to put up with); **sympathique** (nice); and **la monnaie** (change, not money).

### Conjugation

- **Conjugation** on Today is endless practice of verb forms. Pick the tenses (present, passé composé, imparfait and futur by default, any of 14), then either give the form of a verb for a subject or translate a conjugated verb from French to English, English to French, or both. Answer by typing, with an accent bar, or on flip cards.
- Answers accept *il*, *elle*, *on* and *iel*, with or without the subject, and every agreement *être* allows (*elle est allée*, *ils sont allés*). Endings must be exact. A missing accent counts as right unless strict accents are on. A missed form comes back three questions later.
- **Count it as right** overrules a mark you disagree with, and **Make a card** adds the form you just saw, with its translation, to your new cards. **Study** puts the verb itself first in your new cards.
- Each right first answer is worth 2 points, and every 20 earn a star on the trophy sheet.

### Backups and saving

- Practice counts that give stars and points (readings done, Le or la, Common mistakes, situation drills, conjugation) are now saved in backup files and in Android's own backup. Restoring a backup no longer resets them. Backups made before 1.0.0-rc.11 leave the counts on the phone as they are.
- A card graded, flagged or reset, a note, a card you made and a settings change are saved even when you leave the screen at once. Before, grading the last card of a session and leaving straight away could lose that review.
- Settings are checked against their allowed ranges every time they are read or saved, not only when a backup is restored.
- Reading passages keep their IDs for good, like cards and lessons, so the passages you read stay counted if one is renamed in a later version.

### Google Play

- The release workflow also builds a signed app bundle for Google Play, kept with the workflow run. The store listing has a feature graphic, and [docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md) lists what the Play Console asks for and the steps to publish there.
- The privacy policy links to the repository and says that Android's own device backup can include OuiLearn's data.

### Stars and points

- A perfect run of a lesson's longer **Practise again with new sentences** round no longer replaces a perfect short run as the lesson's best, so it doesn't add 100 points once. Only a higher share of right answers counts as a better run. Points and stars already earned are kept.
- Turning stars and points off from the trophy sheet now always sticks.
- The trophy sheet shows reviews of words in your topics on their own line.
- Topics' description now reads "Pick topics like health, texting, travel, or in the news to focus on".

## 1.0.0-rc.10 (versionCode 13)

Clickable Today review/new cards with focused single-queue study modes and session confetti, Reading word-marking and coverage fixes, stoppable TTS playback, clearer Browse and Le or la UI, expanded feature `(i)` quick settings, classic back navigation, and preventative CI checks.

### Today, Study and Feature Info

- Made Today's **To review** and **New cards** cards clickable tonal cards that launch **Reviews only** or **New cards only** sessions on the same single FSRS queue, with confetti and mode-specific completion titles (gated on Settings > Celebrations), plus a **Practice and explore** section heading.
- Fixed **Continue where you left off** to record visits to **Le or la?** and **Topics** and resume directly into the last used **Le or la?** practice mode (`Infinite nouns`, `12-word round`, or `Ending rules`).
- Added relevant quick settings (toggles and sliders for app text size, voice speed, keep screen on, strict accents, register labels, region-specific words, and sound effects) to feature `(i)` info sheets, and wired `keepScreenOn` in Reading.
- Added stop/toggle playback tracking in `Speaker` so tapping a playing paragraph or audio line stops TTS immediately, with a **Stop** icon on the active paragraph in Reading.

### Word Marking, Reading, Browse, Le or la and Situations

- Fixed `WordMarks.find` to re-tokenize uncovered sub-ranges when a passage glossary overlaps part of a multi-word `WordMarker` span (fixing unclickable `n'y` and `a` in Zadig).
- Grouped affirmative reflexive imperatives (`souviens-toi`, `lève-toi`), compound tenses (`a envoyé`, `suis allé`, `ai été`), and reflexive verbs with dedicated deck entries (`se souvient`, `s'est levé`) as single tappable units in `WordMarker`.
- Added `indépendamment de` (`core.json` v9), covered all remaining unglossed non-proper-noun words across all 29 reading texts, enabled one-tap **Add to my new cards** on glossary words in `WordSheet`, and noted French lowercase-after-exclamation punctuation in *Le Corbeau et le Renard* (`reading.json` v6).
- Expanded Browse conjugated verb forms to all levels (A1 to C2) and all simple tenses plus past participles (including `aboie`), moved **Grammar words** and **Conjugated verb forms** into a separate **Also include in list** switch section inside Filters (prefixed with `+` when active), and applied active filters to verb forms.
- Replaced the two switches on **Le or la?** with a mutually exclusive 3-way mode selector, used plain English register wording in Situations practice prompts (*"an everyday way"*, *"a formal way"*), fixed button spacing in the Topics preview sheet and Situations shortcut cards, and set `android:enableOnBackInvokedCallback="false"` for classic back transitions.

### Preventative CI Checks and Tooling

- Added `tools/check_repo.py` and expanded `tools/check_store_text.py`, `WordMarkerTest`, `FrenchConjugatorTest`, and `WordMarksTest` to guard strings/plurals parity, French/Québec typography, em dashes, deck/CEFR integrity, `SettingsRepository` backup completeness, doc counts, `core/commonMain` purity, privacy, Compose/a11y rules, full-deck `EnglishVerbGloss`, and tappable-text coverage.
- Fixed 4 determinate `LinearProgressIndicator` bars missing `drawStopIndicator = {}` and converted `mistakes_practise_this` to `<plurals>`.
- Uploaded CI debug APKs directly unzipped as `ouilearn-debug.apk`.

## 1.0.0-rc.9 (versionCode 12)

Today and Le or la redesign, Topics word previews, Browse prefix search and grammar/verb-form toggles, conjugation translations with iel, expanded France and Québec vocabulary, CEFR level cleanup, and new Voltaire and Canadian Charter reading excerpts.

### Today, Le or la, Topics and Progress

- Reordered **Today** cards below main FSRS (**Le or la?**, **Fill in the gaps**, **Topics**, **A lesson for you**, **Something to read**), styled **Something to read** like **A lesson for you**, and added a **Continue where you left off** shortcut for the most recently used practice feature.
- Upgraded **Le or la?**: infinite mode on by default (sprinkling in exceptions with a clear exception badge on flip), optional **Practise ending rules** flashcard mode (off by default), clickable per-ending word and exception mini browse sheets, and one-tap **Add to study queue** (`prioritise`) straight into main FSRS.
- Upgraded **Topics** with a per-topic **Preview** mini browse sheet, one-tap **Study** per word, and batch **Add 5 to study**; updated Topics descriptions to highlight slang, texting, in the news, and travel.
- Added a monthly **Study calendar** in Progress, removed trailing dot indicators on zero progress bars, and counted all activities (FSRS reviews, lessons, reading, Le or la, common mistakes, and situations) toward optional **Stars and points** while keeping FSRS as the primary focus.
- Made **Pick from a list** the primary easier-words flow, added viewport-aware bottom fade + chevron scroll cues (no scrollbar) on main tab screens, and fixed swipe-over-button clicks and Phrasebook folder spacing.

### Settings, Onboarding and Intro Tour

- Regrouped sound effects, volume, and **Test sound** under **Audio and sound** (renaming Effects to **Motion and vibration**), and added active region labels to **Match my region**.
- Replaced the onboarding level checklist with a reusable **Check your level** card/dialog also accessible from **Settings > Content**.
- Added prefilled in-app dialogs for **Report a bug** and **Suggest a feature**, made the **Intro Tour** switch tabs live as each page is described, and trimmed setup verbosity.

### Browse, Conjugations, WordMarker, Decks and Reading

- Added fast binary-search prefix matching on conjugated/inflected forms in **Browse** (`aboi` -> `aboyer`, `voudr` -> `vouloir`, `achèt` -> `acheter`, `envoi` -> `envoyer`), plus **Grammar words** and **Verb forms** toggles that interleave alphabetically in A-Z sort.
- Added `iel` / `iels` to third-person pronouns in `FrenchConjugator` and per-conjugation English translations under each form in the conjugation table.
- Expanded `WordMarker` multi-word unit recognition across elided conjunctions/prepositions (`parce qu'`, `afin d'`, `est-ce qu'`), idiomatic discontinuous negations including clitics (`ne... que`, `ne... plus`, `ne... guère`, `n'y a point`), periphrastic `venir de` and `être en train de`, compound verbal expressions (`a eu beau`, `s'est mis à`, `s'en est allé`, `se rendre compte d'`), and 24 new entries in `grammar.json`.
- Applied 236 curated CEFR level overrides (`frequency.json` v10) and added 46 France and Québec regional entries (`core.json` v8).
- Enriched context notes across all 17 classic excerpts, added short retold descriptions to all 12 simple stories, and added three new Reading excerpts (`reading.json` v4): **Voltaire's *L'Ingénu***, **Voltaire's *Zadig***, and select articles from the **Canadian Charter of Rights and Freedoms** (*Charte canadienne des droits et libertés*).

### Bug hunt

- Fixed nested `sideSwipe` gesture propagation so unaccepted horizontal swipes pass through to outer tab navigation.
- Guarded `ScrollCueBox` against unmeasured `Int.MAX_VALUE` on frame 1, synced `TopicsScreen` preview sheet across process death, switched `TopicCard` actions to `FlowRow`, and fixed French singular pluralization for `topics_add_next`.
- Fixed `LevelCheckDialog` restart clearing the previous confirm button, `EndingsFlashcardScreen` resetting scores on replay and recording activity points, and `EndingBrowseSheet` persisting added exceptions across rotation.
- Fixed `EnglishVerbGloss` modal verbs (`can`/`must`), imperative reflexive pronouns, nested parentheses, CVC consonant doubling, and prefixed irregular verbs.

## 1.0.0-rc.8 (versionCode 11)

Navigation and gesture fixes, 24-hour clock and UI polish, conjugated verb lookup, verb conjugation tables across fourteen tenses and moods, and a new A1 verbs lesson.

### Navigation, gestures and Onboarding

- Fixed swiping back from **Easier words** during first-run setup flashing the main screen and cancelling the gesture: `Check them` now keeps setup underneath until finished, and the intro tour waits for `TodayScreen` to be `RESUMED`.
- Hardened horizontal swipe gestures with a 24 dp screen-edge exclusion band for Android's back gesture, radial slop detection, and `Initial`-pass consumption so vertical scrolling no longer hijacks horizontal swipes mid-arc.
- Scoped `BackHandler`s to `RESUMED`, removed duplicate route pushes on double-tap, deduplicated external Look up intents, added swipe-back to Triage, PickWords and LookUp, decoupled bottom-bar height from `NavHost` to eliminate push/pop layout jumps, and eagerly cached `Settings` to prevent blank frames on rotation or language change.
- Added a subtle scrollbar thumb and bottom fade with a downward chevron (`ScrollCueBox`) to Onboarding steps and the Intro Tour dialog so scrollable content below the fold is immediately visible.

### Clock formatting, theme colours and Appearance preview

- Respected Android's 24-hour clock setting when formatting reminder times, day-start hour, and last auto-backup time across all locales; added a live formatted time header and dial/keyboard toggle to the reminder time picker.
- Switched Lessons rewards summary, stars, streak badge, and finish points from `tertiary`/`tertiaryContainer` (which matched error red in the Classic theme) to `primary`/`primaryContainer`.
- Added a live **Card preview** in **Settings > Appearance** that updates with theme, colour palette, pure black, high contrast, card text size, and card font (Serif / Sans-serif).

### Conjugated verb lookup, conjugation tables and A1 verbs lesson

- **Browse**, **Look up**, and external app share/highlight (`ACTION_PROCESS_TEXT` / `ACTION_SEND`) now resolve conjugated verbs (`a` -> `avoir`, `suis` -> `être` and `suivre`, `faisait` -> `faire`, `vont` -> `aller`), irregular plurals/feminines (`yeux` -> `œil`, `belles` -> `beau`), accentless queries (`etait` -> `être`, `etes-vous` -> `être`), elided and multi-word phrases (`j'ai`, `elle est allée`, `j'ai beau`, `pouvez-vous`), and grammar words (`du`, `dont`, `aux`), powered by platform-free `WordMarker.lookup` and `BrowseSearch` in `core/commonMain`.
- Added platform-free `FrenchConjugator` in `core/commonMain` covering fourteen common tenses and moods (**Présent**, **Passé composé**, **Imparfait**, **Futur proche**, **Futur simple**, **Plus-que-parfait**, **Conditionnel**, **Conditionnel passé**, **Futur antérieur**, **Subjonctif**, **Subjonctif passé**, **Impératif**, **Passé récent**, **Passé simple**) for regular, spelling-change, reflexive, impersonal, and core irregular verbs, cross-checked against Lexique 3.83 across >95% of the 1,763 deck verbs.
- Added an expandable **Conjugations** card on verb entries (using the displayed regional headword) with tense chips, auxiliary/past-participle summary, and per-person audio playback.
- Added A1 lesson `a1-verbs` (*Essential verbs in the present* / *Les verbes essentiels au présent*) covering `être`, `avoir`, `aller`, `faire`, regular `-er` verbs, modal verbs + infinitive, and 8 exercises.

### Full-app bug hunt

- **Study & FSRS**: fixed `StudyViewModel.undo()` duplicating a returned learning card, cleared stale typed answers on undo via a monotonic card token, cancelled pending learning-step timers during mutations, synced mid-session `Mastered`/`Shaky`/`Ignored` flags from `EntryScreen`, and enforced `strictAccents` in `AnswerChecker` so missing accents are marked `Wrong` instead of `Close`.
- **Backups, data & reminders**: serialized `AutoBackup.run()` with `AppContainer.restore()` / `resetEverything()`, guarded SAF collision cleanup against deleting the newly written backup, prevented encrypted export from silently writing plaintext if the process was killed during the file picker, rejected non-backup headers before buffering, skipped unknown future direction keys on import, guarded `restoreCustom()` to custom IDs, awaited `deckReady` in `TodayWidget` and `exportAnki()`, synchronized `LessonProgress` / `GenderHistory` / `TriageHistory` (with `PickWordsViewModel.undo()` cleanup and lesson ID sanitization), and fixed DST delay calculation in `Reminders.apply()` on `Dispatchers.IO`.
- **UI, accessibility & content**: scaled `lineHeight` with card text size, added vertical scrolling to sheets and dialogs, fixed Settings search keyboard insets, enforced 48 dp touch targets and heading/stepper semantics, stopped TTS on `onCleared()` in Settings, Practise and Entry, preserved Browse filter/sort drawers across rotation, fixed French/Québec strings (`quatre-vingts`, `tiens`, silent h notes, `gender.json` examples, feminine `fâchée` answers, Québec swaps, and store lesson count `62`).

## 1.0.0-rc.7 (versionCode 10)

Polish, onboarding, Progress, Browse and quality-of-life improvements from real-device testing ahead of 1.0.0.

### Onboarding, defaults and Settings

- Streamlined first-run setup into 3 default steps (**Welcome**, **Your French**, **Pace & Start**) plus an optional **Customize more** step, with a single primary **Start** button and a secondary **Check them** button for learners starting above A1.
- Improved Canada to Québec French auto-detection (checking all app and system locales plus Canadian time zones, and syncing with the Québec French UI picker).
- Adjusted pace presets to Day-1 reachable daily goals (Light 8/15, Steady 15/25, Intense 30/50) and enabled sound effects, region-specific cards, and mixing easier words by default.
- Clarified "region-specific" wording across English, France French and Québec French.
- **Settings** search now matches unselected options and filter chips (e.g. searching `dark`, `Québec`, `A1`, `idioms`); hid **Pure black in dark mode** in Light theme, added a sound preview when enabling sound effects, and added a message when system TTS settings are unavailable.

### Progress and multiple reminders

- Added support for up to 5 daily reminders in both **Progress** and **Settings**, with tap-to-edit time chips, per-slot scheduling, backup compatibility (`reminder_times` synced with `reminder_minutes`), and a snackbar link to Android notification settings if permission is denied.
- Refreshed the **Study calendar** with month headers, weekday labels, and tap-to-inspect day details.
- Refreshed the **Last 30 days** and **Next 14 days** charts with Y-axis scale labels, horizontal gridlines, a dashed daily-goal line, X-axis date ticks, and tap-to-inspect bar values.

### Navigation, Browse, Study, Custom cards and Learn

- Fixed **Reset OuiLearn** flickering in a loop and failing to land directly on Onboarding, and cleared saved tab back-stack states on reset.
- Moved **Learn** to the second bottom-bar tab (**Today**, **Learn**, **Browse**, **Progress**, **Settings**).
- Redesigned **Browse** with a **Sort** dropdown (By level, A–Z, By status), a **Filters** bottom sheet (Status, Level, Kind, Region, My cards), dismissible active filter chips, and a result count.
- Tapping a conjugated or inflected word in lessons, reading or situations now shows the form from the text above its dictionary headword.
- Reused the French accent bar across Study, Lesson translation exercises, Mistakes drills, and Custom Card fields, and automatically hid the keyboard after checking typed answers.
- New custom cards now default to your starting level, are prioritised for your next session, request a French keyboard, and confirm before discarding unsaved edits.
- Added a primary **Practise** button at the top of each lesson, routed Back during lesson practise to the lesson page, sorted **Reading** with your own level first, synced **Lessons** level chips with Settings changes, added audio playback on revealed **Situations** practise phrases, and fixed button/card alignment and accessibility across Today, Situations, PickWords, Triage and Entry.
- Added `CODE_OF_CONDUCT.md`, `ACCESSIBILITY.md`, an accessibility issue template, and an accessibility checklist item in the pull request template.

## 1.0.0-rc.6 (versionCode 9)

Pre-release improvements, expanded Reading library, Progress UX upgrades, code hardening and bug fixes ahead of 1.0.0.

### Reading library and word lookup

- Added 12 public-domain texts to **Reading** (26 texts in total): 6 A1–B1 retellings of La Fontaine fables and Perrault fairy tales, plus 6 B2–C1 originals from Jules Verne, Voltaire, Victor Hugo (*Les Misérables* preface), Blaise Pascal, Louis Hémon (*Maria Chapdelaine*, set in Québec) and Émile Zola.
- Tapping or underlining words in lessons, situations and stories now matches conjugated verbal expressions as a single unit (*j'ai beau* → *avoir beau*, *j'en ai marre* → *en avoir marre*, *je me rends compte de* → *se rendre compte*, *il s'y prend* → *s'y prendre*), without stealing prepositions from adjacent phrases.
- Filled missing literary glossary entries across the B2–C1 originals (including *phénix* in *Le Corbeau et le Renard*, *cigale*, *albatros*, *espacées*, *joviales* and *tantôt*) and fixed feminine-form matching.

### Progress, Today, Browse and Settings

- **Progress** now shows inline **Goals and reminders** controls (daily review goal, new cards per day, daily reminder toggle and time picker), a **Lessons** completed count, **Words by level** (CEFR progress bars), and horizontal axis labels on the 30-day and 14-day charts.
- **Today** has a direct **Add a card** button in the top bar; **Study** has a direct **Report** button on revealed cards and a single **Show answer** action next to **Check** in typing mode.
- **Browse** displays regional headwords for your French (e.g. *gaz* in Québec) and adds a **My cards** filter chip when you have custom cards.
- **Settings** search is flicker-free and handles whitespace cleanly, the **Follow system** theme option shows *(dark)* or *(light)*, and **Stars and points in lessons** and **Underline words to learn** are now enabled by default for new installs.

### Studying, answers and reliability

- Typed French answers now match cards with ellipses (*je m'appelle…*), slashes (*s'il vous plaît / s'il te plaît*, *à plus / A+*), optional *(e)* endings (*enchanté(e)*), trailing link alternatives (*se rendre compte de / que*), and bracketed grammar hints (*avoir la flemme (de + infinitif)*, *avoir le coup de foudre (pour qqn / qqch)*).
- Typed English answers accept verbs starting with a capital *To*, and fuzzy matching no longer strips French articles from English meanings.
- Switching bottom tabs rapidly or after setup no longer stacks duplicate screens or breaks swipes; launcher shortcuts, the widget and reminders reuse the open app.
- Hardened FSRS math against non-finite values, DataStore against corrupt preference files, Android Auto Backup (excluding WorkManager's internal DB), R8 release builds (keeping persisted enum names), SAF file pickers and external links against missing handler apps, and backup encryption checks against large non-backup files.
- Batched Room queries, reduced recompositions in tap-a-word texts and Settings search, added timeouts on widget broadcast updates, and released TTS when the app moves to the background.
- Fixed double-tap skips in lessons and drills, rotation safety in batch sorting and Settings reset, speech initialisation, and orphan notes when deleting custom cards.

## 1.0.0-rc.5 (versionCode 8)

Contains fixes from a review of the first release candidate, most of them about keeping your progress and backups safe. Fixes release immutability apk uploads to releases.

### Backups and your data

- An automatic backup could delete the one already made that day before the new one was finished. If the folder couldn't rename files and the copy then failed, that day's backup was lost. The earlier backup is now only deleted once the new one is complete.
- Leaving Settings while a backup was being restored could stop the restore halfway, with your cards back but your lesson scores and settings not. A restore or a reset now always runs to the end.
- Choosing a new folder for automatic backups could write the first backup into the old folder.
- Two backup, restore or reset actions can no longer run at the same time when a button is tapped twice.
- A backup now reads all of your cards, reviews and notes at the same moment, so a card studied while it is being written can't come out of step with its reviews.
- Backups up to 256 MB can be restored, up from 64 MB, so years of reviews still fit.
- The password for an encrypted backup is wiped from memory when a restore fails, and when you cancel.
- Restoring and resetting use less memory on phones with all the decks installed.

### Studying

- Changing a card on its page during a session (a flag, a reset, a note, an edit, or deleting your own card) now shows at once when you come back. Grading the card used to write back what it was before.
- The countdown while only cards in their learning steps are left no longer stops while the phone is locked. When you unlock it after the next card is due, that card shows within a couple of seconds.
- Tapping Check twice no longer plays the right-answer sound twice, and Done on the keyboard with nothing typed no longer checks an empty answer.
- Today and the widget count new words the way a session takes them: one direction of a word a day, and the other direction only after the first has had a day. They no longer offer new cards that a session can't show.
- Your own cards can be tapped in lessons, stories and situations, as the card you make from a tapped word was meant to be.
- Words you add with **Add to my new cards** now come before a topic you chose to put first, as the word's sheet says. The help for **This topic first** says so in English and French.

### Today, lessons and stories

- Today's story changes when your study day starts, not at midnight, and follows a change of your level straight away.
- Today moves on to the new study day even if the phone was asleep when it started.
- A word marked as known on its page loses its dashed underline as soon as you're back in the lesson or story.
- Tapping a second word while the first one's sheet is still loading no longer shows the first word, and closing the sheet can't bring it back.

### Reminders and sound

- Opening the app no longer reschedules the daily reminder, which could drop that day's reminder if Android was running it a little late. After a change to or from summer time, the reminder moves back to the time you chose.
- A word asked to be read out while the voice was still starting no longer plays after you leave the screen.

### Content updates

- A word removed from a deck is kept if you wrote a note on it, as it already was if you had studied, flagged or prioritised it.
- A topic taken out of the app no longer stays on the Topics screen.

### Settings

- A topic can only come first while it is focused, even in a backup that says otherwise, and settings that were taken out of the app are never written into backups.
- The speech rate and card text size are saved as the round numbers the sliders show.

## 1.0.0-rc.1 (versionCode 7)

The first release candidate for OuiLearn 1.0. The app is the same as 0.4.0-beta; this version is the one to test before 1.0 is final.

- Installs over any earlier version and keeps all of your progress, as every update has since 0.4.0.
- The source code starts a fresh repository with this version. Earlier versions are described below.

## 0.4.0-beta (versionCode 6)

Groundwork for what comes next, and a pass over the whole app. Your progress now survives every update, and the shared code is ready for future iOS and desktop versions. On top of that, every word you read can be tapped, the app has new colours, gestures and sounds, and Settings is easier to find your way around. From this version on, every update must keep all of your progress, and tests check it.

### Tap any word

- Every word in a lesson, a story or a situation can now be tapped, not only the ones in the word lists. Small grammar words such as *en*, *y* or *dont* say what they do, and names or rare words say they aren't in the cards and can become your own card.
- Conjugated and plural forms are recognised from Lexique 3.83, so *suis* opens *être*, *va* opens *aller* and *yeux* opens *œil*. A rarer noun spelled like an everyday word only counts after a determiner: « je ne sais pas » is no longer a step, and « son livre » no longer a sound. 98% of the words in lessons and stories now have a meaning; the rest are mostly names.
- Words look like the rest of the text again. Since an update of Compose, every tappable word was painted blue and underlined like a link, whatever its level, which also hid the dashed line. Now a press shows a soft highlight, and the dashed line of **Underline words to learn** marks only words at or above your level that you haven't studied, never grammar words.
- TalkBack reads each sentence whole and in French instead of word by word, with each word's meaning in the actions menu.

### Labels

- The **Say it** tab is now **Learn**, since it holds lessons and stories as well as situations.
- Today says **To review** and **New cards** instead of "Due today" and "New today".
- Labels and explanations across the app are rewritten to say plainly what each thing does, in English and French: the Settings folders and rows, the tour, setup and the hints.

### Settings

- Fewer, fuller folders: **General** (language, your French, swipe gestures, keeping the screen on, reminders), **Study** (card direction, answers, memory target and daily limits), **What you study**, **Cards and lessons**, **Pronunciation**, **Appearance**, **Vibration and effects**, **Backups and data**, and **Help and about**. Folders slide in and out, and a swipe to the right goes back to the list.
- The advanced settings switch is gone and every setting shows. A row that only matters with another one on, such as the sound volume or the animation speed, appears when that one is on.

### Colours

- Nine colour sets besides your wallpaper's colours, under **Appearance**, **Colours**: Classic blue, Lavender, Pistachio and Café au lait for something calm, and Maple, Riviera, Raspberry, Sunflower and Tricolore for something brighter. Each comes in light, dark and pure black with the same contrast as before. On Android 11 and older, which have no wallpaper colours, they are the way to change the app's colour.

### Vibration, sounds and celebrations

- The first sound after opening the app was often lost, because it played before its file had loaded. Sounds now load as soon as they're on, and one asked for early waits for its file.
- New, softer sounds in a lower register: two notes for a right answer, three for a finished lesson or round, four for the daily goal. The beep when changing tabs is gone, leaving only a light tick of vibration.
- Finishing a lesson, a round of Common mistakes or a round of **Le or la?** plays the closing sound. Before, only lessons with stars turned on did, and the drills never did.
- A typed answer in your reviews now vibrates when it's checked, like answers in lessons, and one that is right in another way (another word with the same meaning) gets the right-answer sound too.
- Vibration uses the same three effects on every screen: right, wrong and a light tick. Sorting easier words ticks too.
- New under **Vibration and effects**: **Sound volume**, which plays a sample as you set it, and **Celebrations**, for the confetti when you reach your goal or a new best streak and at the end of a lesson with stars.

### Moving around

- Going back slides the screen away to the right, following your finger during Android's back gesture, instead of shrinking it. Opening a screen slides it in from the right, and tabs, setup steps and the tour's pages slide towards the side they sit on.
- Swipe gestures, on by default (**Settings**, **General**). On a tab, swipe left or right to move to the next tab; in **Learn**, the swipe first moves between Lessons, Reading and Situations. On a page you opened, swipe right to go back. Once you've answered a question in a lesson, Common mistakes, **Le or la?** or situation practice, swipe left to go on. Setup and the tour can be swiped through too. A swipe never answers or grades anything, and never leaves a round of exercises half done.

### Topics and setup

- Focusing a topic now asks how its words should join your new cards: **This topic first**, so new cards come from it until you've started all its words at your levels, or **Mix it in** with everything else, as before. Tap **Focused** to switch or to stop focusing.
- Setup asks the same about the topics you pick, and has **Select all** and **Clear all**.

### Your progress

- If you studied *bon appétit*, *cela dit*, *en avoir marre*, *poser un lapin* or *tomber amoureux* from a topic in 0.1.0, you have had two cards for each since 0.2.0, the topic's and the core deck's. They become one card with the history of both: the one you reviewed last keeps its schedule, both notes are kept, and so is a word you had added on purpose.
- Backups now include the nouns you missed in **Le or la?**, and so do Android's own backup and device-to-device transfer.
- Card, lesson and topic IDs are now permanent. When a card is merged into another or rebuilt under a new ID, your progress moves with it, whether you update the app or restore a backup from an older version.

### Under the hood

- The shared logic (scheduling, answer checking, decks, lessons, reading, backups) is now a Kotlin Multiplatform module that iOS and desktop versions can use as it is. Only removing accents and encrypting backups need platform code, and the Android build, F-Droid's included, works as before.
- `tools/known_ids.txt` lists every ID that has been in the content, from every release, and `deck/ids.json` records where the ones that left went: renamed to their replacement or retired. CI fails if an ID disappears without either or comes back with another meaning; `tools/update_ids.py` keeps the list current.
- The backup format is written down field by field, with the encrypted layout. Tests read a backup made by 0.1.0, 0.3.0 and 0.4.0, plain and encrypted, and every later version must keep reading them. Other tests pin the names stored in the database, settings and backups, so a renamed constant can't quietly lose data.
- CI runs the core tests with `./gradlew :core:jvmTest`.
- `tools/make_palettes.py` generates the colour sets with no third-party code and checks every text colour against its background. `tools/make_sounds.py` makes the new sounds, which are CC0 like the old ones.
- A setting that is taken out keeps its key reserved, so no later setting can reuse it, and an old backup that still has it restores without it. So far that is the advanced settings switch.
- Every source file of our own now starts with a copyright and licence notice (`SPDX-License-Identifier: GPL-3.0-only`) and a paragraph on AI: tools that help with the code are welcome, the GPL applies to models trained on it, the notice must be kept, and text and data mining is reserved in the EU. `tools/license_headers.py` writes the notices, and CI checks them. Card content stays CC BY-SA 4.0.

### Docs

- New: `docs/PORTING.md`, on why the app stays in Kotlin rather than moving to Rust or separate native apps, how the code is split and what each platform would still need, `docs/DATA.md`, on everything the app stores about you, the backup format and the rules every update follows, and `AI-TRAINING.md`, on AI tools and model training.
- MAINTAINING.md has a release step for carrying progress forward. ARCHITECTURE, DESIGN, CONTENT, CONTRIBUTING and the README follow the changes.
- DESIGN explains the two ways of focusing a topic, the colour sets, and which moments get a vibration, a sound or a swipe and why. ARCHITECTURE covers gestures, vibration, sounds and how first topics fill the new cards, and DATA lists the retired setting keys.

## 0.3.0-beta (versionCode 5)

A review of everything 0.3.0-alpha added, mostly about how the new parts work with your cards.

### Fixes

- Words added with **Add to my new cards** now always reach your reviews. Before, a word from a topic you hadn't focused on (most of the Arts and culture words in Reading), a word from the other region, or a word whose level or card type was turned off in Settings went to the front of the new cards but was never shown. Once learned, such a word keeps coming back for review. The same goes for **Learn** when sorting easier words.
- Adding a word from its sheet in a lesson or a situation now updates the lesson's **Add n words to my new cards** button and the situation's list straight away.
- **Pick from a list** shows the word your region uses, like the cards do (*gaz* rather than *essence* in Québec, *e-mail* rather than *courriel* in France).
- Back on the sorting screen after **Pick from a list**, the words you just sorted in the list no longer come up again.
- In **Pick from a list**, the message for a new batch replaces the last one instead of waiting for it to time out, and a quick double tap can't apply the same words twice.
- French plurals: « 1 étoile sur 3 » and « Vous connaissez 1 mot sur 5 » instead of the plural forms.
- Lesson scores are now part of Android's own backup and device-to-device transfer, like cards and settings.
- Word list, deck version 8: some synonyms from Wiktionary were wrong for their card and are gone. *Bécosses* (an outhouse) was listed for *lieu*, *visionnement* for *vue* and *péteux* for *pétard*, each from a sense the card doesn't show, and *orateur*, *aéroplane* and three others are obsolete. *Tapette* was offered for flip-flops, though it is a slur in France and Québec. *Charrier*, *gougoune* and *gardien* now have their usual spelling. The builder keeps these fixes.
- Word list, also in deck version 8: meanings, synonyms and examples used only outside France and Québec are gone, most of them from Louisiana. 71 cards had one, such as *espoir* as a boyfriend, *drapeau* as a nappy, *cerveau* as a nostril and *beaucoup* as very, with *très* as its synonym. The three cards that had nothing else (*beau* as a boyfriend, *cher* as honey, *gone* as a kid) are removed, though any you have already studied stay. *Couillon* and *bougre* get hand-checked meanings.
- Word list examples now come only from Wiktionary's own usage examples. The 400 quotations from books and songs are gone, since they aren't Wiktionary's to license and the cards couldn't show their source, and so are a few broken examples that showed "please add an English translation" or a book title instead of a translation. 39 cards get a usage example in their place. The builder does all of this, and puts examples for the meanings on the card first.
- In the Québec lesson, « C'est plate, il pleut encore. » now reads "What a drag, it's raining again." instead of "It's boring", and the tip says « c'est plate » can mean a drag as well as boring.
- Learners in Québec see *la carte d'assurance maladie* translated as a health insurance card, not a French one (topics deck version 9).
- Exchanges between two people are written with quotation marks in English, as the topic cards already were, instead of dashes (core deck version 6). The French keeps its dialogue dashes, since that is how French marks a change of speaker.

### Accessibility

- TalkBack now says which of a lesson's words you have already studied (the tick was silent), reads the number on each situation as a number of expressions, treats situation cards as buttons, and announces the headings in the lesson list and in About.

### Reading and credits

- *Le Dormeur du val* is credited to Rimbaud, *Poésies* (1870), and its note says it was first published in 1888. Before, part of that line was in English inside the French credit.
- About and the store descriptions now credit French Wikisource for the transcriptions, and say that the simple retellings are CC BY-SA 4.0 while the original texts are in the public domain. The licence file next to the decks now covers lessons and reading too.
- The tour mentions Reading and tapping words.

### Interface languages

- The credits in About are translated like the rest of the interface, so every visible string is now in the string resources.
- The phone's language is matched to the closest interface language in a general way, so adding a language takes its strings, one line in `AppLanguage` and one in `locales_config.xml`. MAINTAINING.md lists the steps and what stays in English.

### Build

- CI and release builds use `actions/setup-java` 6 and `gradle/actions` 6. Dependabot had closed both updates when those steps moved to `.github/actions/android`, a folder it didn't read; it now does.
- Gradle's cache in CI uses the basic provider, which is MIT-licensed. Since `gradle/actions` 6 the default cache is a proprietary component.

### Docs

- The README and store descriptions are rewritten in plainer language.
- The French store description and first release notes no longer use « écrit à la main », which means handwritten.
- Architecture and design notes cover the rule for words added on purpose and how to add an interface language.
- `tools/export_translation_check.py --quebec` exports everything specific to Québec French, for a check with a French (Canada) translator.

## 0.3.0-alpha (versionCode 4)

The first alpha of 0.3.0, a content release. Say it now has three tabs: Lessons, Reading and Situations. Any word you meet there can be tapped and added to your cards, and lessons, stories, situations and word pages link to each other.

### Lessons

- **Say it** now has three tabs, **Lessons**, **Reading** and **Situations**. Situations is the phrasebook and register drill from before.
- 61 hand-written lessons from A1 to C1, each about something you want to be able to say: greet people and order at a café, talk about last weekend, see a doctor, give your opinion, complain politely, report what someone said, run a meeting, use irony, recognise the passé simple. Each has the idea in a few lines, key phrases you can listen to, two or three sections of examples (over 1,000 sentences in all), a short conversation, and the words it uses.
- Practice comes in four kinds: fill the gap, pick the best answer, put the words in order, and say it in French. Every answer is explained, right or wrong. **Practise again with new sentences** mixes some of the exercises with new ones made from the lesson's examples.
- **Picked for you** suggests lessons at your level, then just below and just above, starting with those whose words you already know from your cards. Every lesson stays open.
- **Add n words to my new cards** moves a lesson's words to the front of your new cards.
- **Stars and points in lessons** (Settings → Study, or the switch on the Lessons tab) adds up to three stars per lesson, a points total, a streak badge for right answers in a row and a small celebration at the end. It is off by default. Your best run counts, so practising again never lowers a score.
- Today shows **A lesson for you**, with a button to **All lessons**.
- Lesson scores are included in backups and erased by Reset.

### Reading

- 14 famous stories and poems, sorted by level, all in the public domain and credited with author, work and year. Up to B1 they are retold in simple French for OuiLearn (La Fontaine's fables, Perrault's *Little Red Riding Hood*, Daudet's *Monsieur Seguin's Goat*); from B2 they are the originals (La Fontaine, Hugo, Verlaine, Rimbaud, Baudelaire, Maupassant, Proust).
- Every paragraph can be read aloud, and the translation button shows the English under it. Old or literary words have a glossary of their own.
- Each text links to the lessons that practise what it uses, and to the new **Arts and culture** topic.
- Today suggests something to read at your level, a different text each day.

### Tap a word

- In lessons, reading and situations, tap any word that is in the cards for a sheet with its meaning, level, gender, type, register and an example, with **Add to my new cards** and **Open the word**. A word from a text's glossary that isn't in the cards can be made your own card.
- **Underline words to learn** (Settings → Study, off by default) puts a dashed line under words at or above your level that you haven't learned yet. Conjugated verbs and plurals are recognised for regular words.
- A word's page now has **Add to my new cards**, and lists the lessons, situations and stories where you'll meet it.
- In Situations, each expression can be added to your new cards from the list.

### Everything linked

- A lesson ends with **Go further**: the situations, common mistakes and stories that go with it. Situations, mistakes and stories link back to their lessons.
- An **(i)** beside Lessons, Reading, Situations, Easier words, Common mistakes, Le or la and Topics explains the feature and has its settings right there.

### Topics

- New **Arts and culture** topic: books, theatre, film, music, museums, and the words for talking about a story or a poem (*œuvre*, *chef-d'œuvre*, *strophe*, *mise en scène*, *il était une fois*…). Topics deck version 8.

### Content fixes

- After a round-trip translation check of every lesson, typed answers accept more correct alternatives (*Avez-vous décidé ?*, *J'ai de la température*, *en raison de*, *ce à quoi je m'attendais*…), a few English lines read more naturally, and two potentially confusing examples (*Et alors ?*, *J'ai plus de fric*) explain their double meaning.
- Words spelled with œ were missing from the frequency deck. *Sœur*, *cœur*, *œil*, *œuf*, *vœu*, *nœud*, *bœuf*, *mœurs* and *manœuvre* are back, and the deck builder now matches them.
- About 40 frequency cards led with a rare or misleading meaning (*blague* as a tobacco pouch, *culture* as farming, *théâtre* as a cinema, *ferme* as a roof truss). They now lead with the meaning a learner needs. Meals and other words that differ between France and Québec say so on the card (*dîner*, *déjeuner*, *souper*, *bas*, *gosse*, *liqueur*).
- The original texts in Reading were checked word for word against the editions transcribed on Wikisource, and each one names its edition under the credit.

### Look

- A new app icon: a speech bubble with a rising curve of reviews, each gap longer than the last. Adaptive, with a monochrome layer for themed icons, and a 512 px icon for the store listing.
- The README and store descriptions now explain how lessons, reading and tapping words lead back to the spaced-repetition reviews.

### Easier words

- **Pick from a list**: every word below your level that you haven't sorted yet, in one scrollable list with a search field and level filters. Tick words, or **Select all shown**, then choose **Learn**, **I know them** or **Hide**. Undo is in the message that follows, and in the sorting screen.
- Today has one card for easier words, with **Sort one by one** and **Pick from a list**. The sorting screen opens the list from its top bar.

### Store text

- The descriptions are rewritten around how the app fits together, and mention Lessons, Reading, Situations, tapping words and picking easier words from a list.

## 0.2.0-beta (versionCode 3)

The first beta of 0.2.0. There was no stable 0.1.0, so this has everything since 0.1.0-beta: new features first, then the fixes.

### Look up words from other apps

- Select French text in any app (a browser, an e-book, a chat) and pick **OuiLearn** in the selection menu, or share it to OuiLearn. The app opens on its search with the text filled in, and Back returns to the other app. Quotes, punctuation and extra lines are trimmed; a shared link opens an empty search.
- If nothing matches, **Add "…" as your own card** opens a new card with the word already typed in. The same button appears in Browse whenever a search finds nothing.
- Browse's search field has a clear button, and the end of the list stays above the keyboard while you type.
- Search results put the word itself first, then words that start with what you typed, then the rest. Looking up "car" shows *car* (because) and *voiture* before *carte* and *placard*.
- A noun selected with its article is found too: looking up « la maison » or « l'école » finds *maison* and *école*, which the decks store without their article.

### Shortcuts and widget

- Long-press the app icon for **Study**, **Look up a word** and **Le or la**. The labels follow the interface language.
- New home-screen widget, **Today's cards**: how many cards are left today, progress towards the daily goal, the streak, and a Study button. It updates when you leave the app, at your reminder time and every half hour. Made shorter on the home screen, it leaves out the app name and then the Study button instead of cutting off what's at the bottom.

### Progress

- **Study calendar**: one square per day for the last 18 weeks, darker the closer that day came to your daily goal, with today outlined.
- **Words that trip you up**: the words you forgot at least twice in the last 30 days, most often first. Only words you had already learned count: pressing Again during a new word's first steps is still learning it. Tap one to open its page. Ignored words are left out.
- The card stages get a colour key and a bar showing how your cards are spread across them.

### Look and motion

- Today: the daily goal sits in a tinted card. Its ring fills from where it was after a session, so you see the progress you just made, and bounces when you reach the goal. The other cards carry small icons, and the Study button has a play icon.
- Screens settle in from top to bottom the first time they open (not each time you come back to a tab), numbers count to their new value, and the Progress charts grow into place.
- Studying shows a progress bar for the session, and the end of a session shows a check mark that springs in.
- In Browse, rows slide into place as the search narrows.
- Every animation follows the animation speed setting and switches off with animations, including the bouncing goal ring, the check mark and the Browse rows.

### Store text

- The French changelog for the first release is now under F-Droid's 500-character limit.
- The French store description is back under the 4,000-character limit that F-Droid and app stores allow.

### Spaced repetition

- Words you just forgot (and new words halfway through their steps) always come back the same day. Before, reaching the daily review limit dropped them from the session until the next day.
- The daily review limit counts only reviews of words you had already learned. The steps of new words no longer use it up.
- A word comes up in only one direction a day, so « chat » → cat can't give away the answer to cat → ?. This now holds across sessions: once you have answered one direction, the other waits for a later day even if you start another session. Before, only a single session kept them apart. A new card isn't introduced on a day its other direction is in a session or was already reviewed.
- Sorting easier words no longer eats into later days' new cards. Reviewing a word you had sorted as *Not sure* or *Mostly familiar* counted it as one of that day's new words, so a day after sorting could bring few or no new cards.
- The number of cards due, on Today, on the widget and in the reminder, is now exactly what a session holds. It used to count both directions of a word and ignore the daily review limit, so it could promise cards that the session then held back.
- A word marked Mastered that you forget (rated Again) loses the Mastered flag, so it can't be hidden when mastered words are switched off.
- The 14-day forecast leaves out mastered words when you don't review them.

### Studying

- Typing mode: accent buttons type where the cursor is. Before, they added the letter at the end and left the cursor in front of it, so the next letter landed before the accent.
- Typing mode: the answer field gets the cursor on each new card, so the keyboard is ready.
- After checking a typed answer, the banner shows what you typed next to the verdict.
- A typed answer that ends with a full stop or another mark followed by a space, as many keyboards add, is no longer marked as nearly right.

### Accessibility

- Settings switches tell TalkBack whether they are on or off.
- Settings sliders say which setting they change and read the value as shown (for example 90%, 1.0×, 4:00 AM).
- TalkBack reads the numbers on Today and Progress together with what they count ("12, Due"), not as a bare number.

### Cards

- Québec learners see « avoir du mal à » and « être aux anges » as the card itself, since both are everyday French in Québec too. The familiar Québec forms, « avoir de la misère à » and « être aux oiseaux », are still shown on the card and accepted as answers. Before, the familiar form replaced the everyday one.
- A card's page no longer repeats its own word under *Other ways to say it* when a word from the other region is shown in its everyday form (*char* shown as *voiture*).
- Five topic cards repeated a card from the main deck: *bon appétit*, *cela dit*, *en avoir marre*, *tomber amoureux* and *poser un lapin*. The topics now use the main card, which gained their examples and notes, so nobody learns the same expression twice. Progress on the old topic cards is kept.

### Le or la, Say it, Common mistakes

- Le or la: words starting with y keep le or la (le yaourt), and words starting with œ elide (un œuf, l'œil).
- Le or la: with the interface in French, the clue under a word could give its gender away (« elle couvre le corps » for *peau*, « on la boit » for *eau*). Every clue is now written like a dictionary definition, without an article or a pronoun that points to the answer.
- Say it: the French description of *Setting a condition* used one verb for « que si » and « à moins que », which needs the subjunctive. It now reads « Une chose n'arrivera que si une autre se produit, ou à moins qu'une autre ne se produise. »
- Say it: register and region tags describe the regional word actually shown, example sentences use your region's punctuation, and Practise doesn't repeat the same situation twice in a row.
- Common mistakes: typed drills ask for a French keyboard layout.

### Backups and your data

- Restoring a backup clears the easier-words undo history, which pointed at the old progress, and refreshes the word lists worked out from your cards.
- An encrypted backup that was cut short (an interrupted copy or download) is reported as damaged.
- Choosing a new folder for automatic backups gives back access to the old one. Android limits how many folders an app can keep.
- A note typed on a card's page is saved even when you leave with Back straight away.
- Anki export escapes the English column and cleans tags.
- A damaged or hand-edited backup can't set numbers the app can't use, such as a day that starts at 30 o'clock or text scaled ten times. Restored settings are kept within the ranges Settings offers.
- Adding your own card can't save it twice when Save is tapped twice.

### Performance and reliability

- Large sessions load in chunks: Android 8 to 11 allow at most 999 values in one database query, which a big backlog could exceed. A deck update that removes many cards is chunked the same way.
- Browse filters thousands of words off the main thread.
- Say it, its situations and Practise situations open without decoding all 8,500 cards on the main thread: only the 160 or so that situations use are decoded, in the background, and kept until the decks change. Anki export decodes cards in the background too.
- Text to speech tries again if the speech engine wasn't ready the first time.

### Under the hood

- Kotlin 2.5.0, Gradle 9.9.3 (distribution checksum pinned), actions/upload-artifact v7 in CI.
- New tests for the review limit, learning cards, one direction per session, the Mastered flag, damaged backups and elision.
- More tests: one direction per day across sessions, a direction you don't study never holding a word back, sorted words and new cards, the due count matching the session, search ranking and articles, Québec headwords, typed answers with a trailing space, gender clues, topic cards that repeat a main card, damaged settings and deck updates that remove over a thousand cards.
- `tools/build_topics.py` refuses a topic card that repeats a hand-written expression from the main deck, and points to the entry to list instead.
- Reproducible builds: the two small native libraries that come with Compose and DataStore are packaged as they are. Gradle strips them only when an Android NDK is installed, so the APK would otherwise depend on the build machine, which F-Droid's reproducible-build check would catch.

## 0.1.0-beta (versionCode 2)

- Le or la trainer: a lesson on 33 endings that point to a gender (each checked against the 4,500 gendered nouns in the app), their common exceptions and the words that change meaning with gender, with rounds of 20 that explain each answer and bring missed words back.
- Reviews no longer repeat a card straight away: a card in its learning steps returns when the time under the button says.
- Easier words: autoplay, Undo that works after reopening the screen, clearer choices (Learn, Not sure, Mostly familiar, Ignore) and an option to mix a few into daily new cards.
- Every Common mistakes drill explains why the answer is right or wrong, plus a lesson on punctuation.
- Punctuation spacing follows France or Québec style.
- Settings in folders with search and an advanced-settings switch; Say it situations in folders.
- Interface in English, French (France) or French (Québec).
- Reset, and daily automatic backups into a folder you choose, keeping the last seven.
- Quiet sound effects and vibration, both optional.
- Material motion between screens, with an animation speed setting.
- Screens no longer sit under a see-through status bar.
- Fixes: le or la rounds survive rotation, easier-words Undo no longer skips a word, automatic backups work on folders that can't rename files, decks reinstall into an empty database.

## 0.1.0-alpha (versionCode 1)

First test release.
