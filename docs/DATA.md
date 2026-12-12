# Learner data

What OuiLearn stores about a learner, where it lives, what form it takes in backups, and the rules that keep updates from losing any of it. Other platforms read and write the same data, so this page is also the reference for a port (see [PORTING.md](PORTING.md)).

## The rule

From 0.4.0 on, no update may lose anything a learner has done. For every release:

1. Updating the installed app keeps every card's schedule, flags and priorities, the review history, notes, the learner's own cards, lesson scores, missed genders and settings.
2. A backup made by any earlier version restores in full.
3. A backup made by the new version restores in earlier versions that share its format version. They skip what they don't know.

The tests that enforce this are listed at the end of the page. Before 0.4.0 the app was only used for testing, and these rules were set up then, with everything released so far brought under them.

## Where it lives

| What | Stored in (Android) | Backup file | Android backup and transfer |
| --- | --- | --- | --- |
| Card state: FSRS memory, flag, priority, first study | `cards` table | `cards` | Yes |
| Review history | `reviews` table | `reviews` | Yes |
| Notes | `notes` table | `notes` | Yes |
| The learner's own cards | `entries` table, with `custom` set | `customEntries` | Yes |
| Settings | DataStore `settings` | `settings` | Yes |
| Lesson scores | `lessons.xml` (SharedPreferences) | `lessons` | Yes |
| Nouns missed in Le or la | `gender.xml` (SharedPreferences) | `genderMissed` | Yes, from 0.4.0 |
| Practice counts behind the points and stars: passages read, right answers in Le or la and Conjugation, finished rounds of Common mistakes and Situations | `activity_progress.xml` (SharedPreferences) | `activity` | Yes, from 1.0.0-rc.11 |
| Conjugation practice choices: exercise, direction, answer style, tenses | `conjugation_practice.xml` (SharedPreferences) | No | Yes, from 1.0.0-rc.11 |
| Sorting history, for Undo | `triage.xml` (SharedPreferences) | No | No |
| Interface language | Android's own setting from Android 13, `app_language.xml` before | No | No |

Not learner data, and never backed up as such: the bundled entries and topic links, which are rebuilt from the decks in the APK. The sorting history only lets the learner undo their last 50 sorts on this phone, so a restore clears it. Device-only settings stay out of backup files: the installed deck versions, the automatic backup toggle, the automatic backup folder and the time of the last automatic backup.

Cards that are new, unflagged and without a priority are left out of backups, since that is how every card starts.

## IDs

Progress points at content by ID:

- **Entries**: cards, reviews, notes, missed genders and the sorting history.
- **Lessons**: lesson scores.
- **Reading passages**: the passages read, in the practice counts.
- **Topics**: the focused topics in settings, and the ones the learner put first.
- **Decks**: the chosen decks and the installed deck versions in settings.

Hand-written entries use a slug of the term (`avoir-beau`), the word list `lx-` and the lemma with its part of speech (`lx-chose-noun`), and topic cards `tp-`. The learner's own cards are `user-` and a random UUID, and no content ID may start with `user-`; the deck ID `custom` is theirs too. IDs are lowercase letters, digits and hyphens.

### Rules

1. **An ID that has shipped keeps its meaning and is never reused.** Fixing a card's text, meaning or level keeps its ID.
2. **An ID that leaves goes into `app/src/main/assets/deck/ids.json`**, under its kind:
   - `renamed`, mapped to the ID that replaces it, when its card or lesson lives on under another ID (two duplicate cards merged into one, or a card rebuilt under a new ID). On the next start, the app moves the learner's progress to the new ID, merging it with any progress there.
   - `retired`, when nothing replaces it. A learner who studied it keeps the card, since deck updates never delete studied cards; nobody else sees it again.
3. **`tools/known_ids.txt` lists every ID that has ever been in the content**, from every release tag and from `main`. After changing decks, lessons, topics or reading passages, run `python3 tools/update_ids.py`: it records the new IDs and lists any that left without an entry in `ids.json`. `IdRegistryTest` fails CI until both are done.

A split (one card becoming two) is a rename to the closer of the two, plus a new ID for the other. Renaming a deck is possible but costly: the installer treats it as a new deck, so avoid it.

### `ids.json`

```json
{
 "format": 1,
 "entries": {
  "renamed": { "tp-bon-appetit": "bon-appetit" },
  "retired": ["lx-gone-noun"]
 },
 "lessons": { "renamed": {}, "retired": [] },
 "topics": { "renamed": {}, "retired": [] },
 "decks": { "renamed": {}, "retired": [] },
 "readings": { "renamed": {}, "retired": [] }
}
```

Kinds that have no changes can be left out. Renames may chain (`a` to `b`, later `b` to `c`); the app follows them to the end. `IdChanges` in core reads the file.

### What happens to moved progress

`IdUpdater` in the app runs on every start, before the decks install, and after every restore. For each renamed entry it finds, it moves the cards, reviews, note, missed gender and sorting history to the new ID, and deletes the old entry. Lessons, topics, decks and the passages read are renamed in their own stores. When the learner had progress under both IDs, `ProgressMerge` in core decides what stays, so every platform merges the same way:

- **Cards**, direction by direction: a card the learner never touched gives way to one they did. Between two studied cards, the one reviewed last wins, since it has the newest memory state, then the one reviewed more often. A priority set on either is kept.
- **Reviews**: all of them, from both IDs.
- **Notes**: both, the current card's first, unless they are the same.
- **Lesson scores**: the better of the two best runs, the runs of both added up, and the later last run.

## Stored names

The database and settings store the Kotlin names of these enums, and backups store most of them too. Renaming one would make saved data unreadable, so `StoredNamesTest` (one in core, one in the app) pins them all.

| What | Stored as |
| --- | --- |
| Card state (`cards.state`, `reviews.stateBefore`, backups) | `New`, `Learning`, `Review`, `Relearning` |
| Flag (`cards.flag`, backups) | `None`, `Shaky`, `Mastered`, `Ignored` |
| Direction | `Recognition` and `Production` in the database; `fr_en` and `en_fr` in backups |
| Rating (`reviews.rating`, backups) | 1 Again, 2 Hard, 3 Good, 4 Easy |
| Level, type, region and gender (`entries` columns, settings) | The Kotlin names, such as `B2`, `Word`, `Quebec`, `Feminine` |
| The same in deck files and the learner's own cards in backups | The deck format's names, such as `word`, `qc`, `f`, `familier` |
| Setting choices | The names of the enums in `Settings.kt`, such as `FrenchToEnglish` |
| Sorting history | `Learn`, `Unsure`, `Familiar`, `Ignore` |

To rename one anyway, keep reading the old name, and convert stored rows with a database migration.

Settings go into backups under their DataStore keys (`new_per_day`, `region`, `levels`), as text: `true` or `false`, numbers in decimal, choices by name, and sets separated by commas (`levels` is `A1,A2,B1`). A new setting adds a key; a key is never renamed or reused. A setting that is taken out keeps its key in `SettingsRepository.RETIRED`, which removes it from the store and so from new backups; an old backup that still has it is read without it. So far that is `advanced_settings`, the switch that hid rarely needed settings until 0.4.0. `BackupManagerTest.settingNamesInBackupsNeverChange` pins both lists. A restore also checks every number (`Settings.sanitized`), so a damaged file can't set a day that starts at 30 o'clock.

## The backup file

**Export backup** writes `ouilearn-<date>.ouilearn`, and automatic backups `ouilearn-auto-<date>.ouilearn`. Without a password the file is UTF-8 JSON; with one, the JSON is compressed and encrypted, as described below. Readers accept up to 256 MB of JSON (`BackupFile.MAX_JSON_BYTES`), as a file or once decompressed: at about 140 bytes a review, that is well over a million reviews. An automatic backup is written under a temporary name first, and the day's earlier one is only deleted once the new one is complete. `Backup.kt` in core defines it, and `BackupFile` reads and writes the JSON on every platform.

| Field | Type | Since | Holds |
| --- | --- | --- | --- |
| `format` | text | 0.1.0 | Always `ouilearn-backup` |
| `version` | number | 0.1.0 | The format version, 1 |
| `createdAt` | milliseconds | 0.1.0 | When the backup was made |
| `appVersion` | text | 0.1.0 | The version of the app that made it |
| `cards` | list | 0.1.0 | Every card that is not new, or is flagged or has a priority |
| `reviews` | list | 0.1.0 | Every review, oldest first |
| `customEntries` | list | 0.1.0 | The learner's own cards, in the deck format ([CONTENT.md](CONTENT.md)) |
| `settings` | text to text | 0.1.0 | Settings by key, as above |
| `notes` | entry ID to text | 0.1.0 | The learner's notes |
| `lessons` | list | 0.3.0 | Each lesson's best run |
| `genderMissed` | list of entry IDs | 0.4.0 | Nouns missed in Le or la, to bring back |
| `activity` | object | 1.0.0-rc.11 | The practice counts behind the points and stars |

Times are milliseconds since 1 January 1970, UTC.

A **card** has `entryId`; `direction`; `state`; `step` (the learning or relearning step it is on); `stability` (days); `difficulty` (1 to 10 once studied); `due`, `lastReview` and `introducedAt` (times; the last two are left out until the card is first studied); `reps` and `lapses` (counts); `flag`; and `priority` (0, or more when the learner asked for the word).

A **review** has `entryId`, `direction`, `reviewedAt`, `rating`, `stateBefore` (the card's state just before it), `intervalMinutes` (the interval it gave) and `durationMs` (how long the answer took).

A **lesson** has `id`, `correct` and `total` (the best run), `runs` and `lastRun`.

The **activity** object has `readingsDone` (the IDs of the passages read), `genderRight` (right answers in Le or la), `conjugationRight` (right answers on the first try in Conjugation), and `mistakeDrills` and `situationDrills` (finished rounds). Counts below zero are read as zero. A backup made before 1.0.0-rc.11 has no `activity`, and restoring it leaves the counts on the phone as they are; before that version a restore set them to zero.

Readers skip fields they don't know and give missing ones their default. A field left out means empty, zero or null.

### Encrypted files

| Bytes | Holds |
| --- | --- |
| 4 | `OUIB` in ASCII |
| 1 | The container version, 1 |
| 4 | PBKDF2 iterations, big-endian |
| 16 | Salt |
| 12 | AES-GCM nonce |
| The rest | AES-256-GCM ciphertext of the gzipped JSON, with its 16-byte tag at the end |

The key is PBKDF2-HMAC-SHA256 of the password's UTF-8 bytes, with the salt and iteration count from the header, 256 bits long. The app writes 310,000 iterations; readers accept 10,000 to 10,000,000 and treat anything else as a damaged file. The four bytes `OUIB` are the cipher's associated data, so a changed header fails to decrypt. A wrong password and damaged encrypted data give the same error.

### Changing the format

- **Adding a field**: give it a default in `Backup.kt`, so backups without it still load, and keep `version` at 1, since earlier versions skip it. Add a backup made by the new version to `core/src/jvmTest/resources/backups`, a test that reads it, and a row to the table above.
- **Never remove or rename a field, or change what one means.** A field that stops being used is still read from older backups.
- **Raise `version`** only for a change that earlier versions would get wrong by skipping what they don't know, such as a field that changes how another one is read. Earlier versions then refuse the file as made by a newer version. The new version still reads every older one.
- **Change the container version** only for a new kind of encryption. Readers must keep reading version 1.

## Changing the database

The mechanics are in [ARCHITECTURE.md](ARCHITECTURE.md#database-room): bump the version, add a migration, commit the schema. The rules:

- Never drop or empty a table that holds progress, and never use Room's destructive fallback.
- Every schema in `app/schemas` must migrate to the current one. `MigrationTest` builds each with a studied card and a review and checks they survive.
- Moving data from one store to another (lesson scores from SharedPreferences into the database, say) needs code that copies it on the first start, works for learners coming from any earlier version, and has a test that the copy is complete. Keep the old store's Android backup rule until no supported version writes it.

## What checks it

| Test | Checks |
| --- | --- |
| `MigrationTest` (app) | Every exported schema migrates with its progress |
| `DeckInstallerTest` (app) | A deck update keeps schedules, flags and notes, and removes only cards nobody touched |
| `IdRegistryTest` (core) | Every ID is recorded, every ID that left is renamed or retired, none comes back, renames lead to content that exists |
| `IdUpdaterTest` (app) | Progress moves from renamed IDs, chains included, and merges as above |
| `ProgressMergeTest`, `IdChangesTest` (core) | The merge rules and reading `ids.json` |
| `BackupFormatTest` (core) | Backups from every version load, the encrypted layout, newer fields are skipped and a newer format is refused |
| `BackupManagerTest` (app) | A restore brings back everything and wipes the password even when it fails, and the setting names in backups |
| `StoredNamesTest` (core and app) | The stored names above |

[MAINTAINING.md](../MAINTAINING.md#every-release) has the release steps that go with these.
