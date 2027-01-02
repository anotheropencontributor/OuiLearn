# Learner data

This page describes what OuiLearn stores about a learner, where it lives, what form it takes in backups, and the rules that keep updates from losing any of it. Android, the desktop, and the iPhone and iPad app all read and write the same data (see [PORTING.md](PORTING.md)).

## Contents

- [What an update must keep](#what-an-update-must-keep)
- [Where it is stored](#where-it-is-stored)
- [Desktop](#desktop)
- [iPhone and iPad](#iphone-and-ipad)
- [IDs](#ids)
- [Notes](#notes)
- [Stored names](#stored-names)
- [The backup file](#the-backup-file)
- [Changing the database](#changing-the-database)
- [Tests](#tests)

## What an update must keep

No update may lose anything a learner has done. For every release:

1. Updating the installed app keeps every card's schedule, flags, and priorities, the review history, notes, the learner's own cards, lesson scores, missed genders, and settings.
2. A backup made by any earlier version restores in full.
3. A backup made by the new version restores in earlier versions that share its format version. They skip what they don't know.

The tests that enforce this are listed at the end of the page.

## Where it is stored

| What | Stored in (Android) | Backup file | Android backup and transfer |
| --- | --- | --- | --- |
| Card state: FSRS memory, flag, priority, first study | `cards` table | `cards` | Yes |
| Review history | `reviews` table | `reviews` | Yes |
| The note on each word | `notes` table | `notes`, `noteDates` (from 2.0.0) | Yes |
| Free notes and the learner's own texts, what they are linked to, and the words added to the cards from them | `free_notes`, `note_links`, `note_words` tables | `freeNotes` (from 2.0.0) | Yes, from 2.0.0 |
| Which versions of a note have been in a backup | `note_versions` table | `noteDates` and `freeNotes`, as `versions` | Yes, from 2.0.0 |
| When a note was deleted | `deleted_notes` table | No | Yes, from 2.0.0 |
| The learner's own cards | `entries` table, with `custom` set | `customEntries` | Yes |
| Settings | DataStore `settings` | `settings` | Yes |
| Lesson scores, the most points each lesson has given (`points`, from 2.3.0), when each lesson was first finished (`doneAt`, from 2.0.0), and lessons marked done or not done by hand, with the time of the mark (`markedAt`, from 2.0.0) | `lesson_records`, `lesson_marks` tables | `lessons`, `lessonMarks` (from 1.0.0-rc.12), `lessonMarkDates` (from 2.0.0) | Yes |
| Nouns missed in Le or la | `gender_missed` table | `genderMissed` | Yes, from 0.4.0 |
| Practice counts behind the points and stars: passages read; right answers in Le or la, Conjugation, the three phrase trainers (from 1.0.0-rc.17), and Small words and Which tense? (from 2.3.0); and finished rounds of Common mistakes and Situations. Also when each passage was read (`doneAt`, from 2.0.0) | `activity_counts`, `readings_done` tables | `activity` | Yes, from 1.0.0-rc.11 |
| Today's counts for the routine, and the study days on which the whole routine was done | `activity_counts`, `readings_today`, `routine_days` tables | `activity.routineDays` (the days only) | Yes, from 1.0.0-rc.12 |
| The study days on which the daily goal was met, for the streak, and the last day they are complete for (`goal_checked`) | `goal_days`, `activity_counts` tables | `activity.goalDays`, `activity.goalDaysThrough` (from 1.0.1) | Yes, from 1.0.1 |
| The study days on which the routine asked for nothing, from 2.1.0 also those of a week off, and the last day they are complete for (`rest_checked`) | `rest_days`, `activity_counts` tables | `activity.restDays`, `activity.restDaysThrough` (from 2.0.0) | Yes, from 2.0.0 |
| Whether progress has been copied to the cards that were split in 2.0.0 (`cards_split`) | `activity_counts` table | `activity.cardsSplit` (from 2.0.0) | Yes, from 2.0.0 |
| Whether the words asked for before 2.1.0 come before those of a list (`asks_raised`) | `activity_counts` table | `activity.asksRaised` (from 2.1.0) | Yes, from 2.1.0 |
| Whether the cards for small words that came in 2.3.0 have been marked known for a learner past A1 (`small_words_known`) | `activity_counts` table | `activity.smallWordsKnown` (from 2.3.0) | Yes, from 2.3.0 |
| How many cards of two phrases have had their progress copied to the second phrase's card (`pairs_split`) | `activity_counts` table | `activity.pairsSplit` (from 2.1.1) | Yes, from 2.1.1 |
| When the last restore began (`restored`, from 2.1.0), which tells the next start whether a restore that was cut short had replaced the cards | `activity_counts` table | No | No |
| Conjugation practice choices: exercise, direction, answer style, tenses, whether the tenses were picked by hand or follow the level (`tenses_picked`), more of the common verbs (`common_verbs`, unset until the learner chooses), the questions in a round (`length`, from 2.0.0: 10, 20, or 0 for no end), whether forms are chosen before they are typed (`choosing`, from 2.1.0: `on`, `off`, or `beginner` for a new learner who hasn't chosen, unset until the first round), and the right answers in each tense, up to 20 (`right_by_tense`, from 2.1.0) | `conjugation_practice.xml` (SharedPreferences) | `trainers` (from 2.3.0) | Yes, from 1.0.0-rc.11 |
| Phrase trainer choices, one set per trainer with keys starting `Expressions_`, `Constructions_`, or `LinkingWords_`: questions (`_exercises`), typed gaps (`_type_gaps`), levels (`_levels`), whether the levels were picked by hand (`_levels_picked`), round size (`_round`), and whether the questions and the typed gaps were picked by hand (`_exercises_picked`, `_type_gaps_picked`, from 1.0.0-rc.18; without them, saved questions that differ from the old defaults, or typed gaps turned on, count as picked) | `phrase_practice.xml` (SharedPreferences) | `trainers` (from 2.3.0) | Yes, from 1.0.0-rc.17 |
| What Le or la practises (`practice`: `Infinite`, `Round`, or `Endings`) | `gender_practice.xml` (SharedPreferences) | `trainers` (from 2.3.0) | Yes, from 2.0.0 |
| What Small words practises: the groups (`groups`, by `WordGroup.id`), typing (`typing`: `on` or `off`), and the length (`length`: `Round` or `Endless`). Groups and typing are absent until the learner chooses them | `small_words_practice.xml` (SharedPreferences) | `trainers` (from 2.3.0) | Yes, from 2.3.0 |
| What Which tense? practises: the groups (`groups`, by `TenseGroup.id`), how to answer (`answering`: `choose`, `choose_then_type`, or `type`), and the length (`length`: `Round` or `Endless`). Groups and answering are absent until the learner chooses them. Also whether each of the last 20 answers in a group was right (`answers`, such as `si=1101`), which decides what is asked more often and when typing starts | `which_tense_practice.xml` (SharedPreferences) | `trainers` (from 2.3.0) | Yes, from 2.3.0 |
| Sorting history, for Undo | `triage.xml` (SharedPreferences) | No | No |
| Where the learner stopped in each text they started, only the long reads before 2.0.0 (`positions`: « id page:paragraph », both from 0); a text read to its end is dropped, and positions follow renamed text IDs from `ids.json`. From 2.0.0, also the day each was last left (`days`: « id epoch-day »), which earlier versions ignore | `reading_positions.xml` (SharedPreferences) | No | No, from 1.0.0-rc.18 |
| What was shared from other apps before setup was done (`texts`, from 2.0.0: a JSON list of up to five, each with its `kind`, `Message`, `Note`, or `LookUp`, and its `text`); each is dropped once it opens | `waiting_texts.xml` (SharedPreferences) | No | No |
| What the app has said once on this device, from 2.1.0: that the backup folder has to be chosen again (`backup_folder`, the folder) and that reminders aren't allowed (`reminders`); a restore starts it afresh | `told.xml` (SharedPreferences) | No | No |
| The questions asked at B1 and B2 in Small words and the mix of common mistakes, and the stories of Which tense? at every level, from 2.3.0 (`SmallWords`, `WhichTense`, and `Mistakes`: the key of each question, or the ID of each story, on its own line, up to 2,000, the latest last). They decide which question comes next, and say nothing about what the learner knows; a restore starts them afresh | `asked_questions.xml` (SharedPreferences) | No | No |
| For the monthly reminder to look for an update, from 2.3.0, in a copy that no store updates: the version (`version`), the day it was first opened here (`since`), and the day the reminder last showed (`said`), both as `2027-01-15`. An update starts them afresh, a restore leaves them, and a reset removes them. Whether the reminder is on is the setting `update_reminder`, which isn't in the app's own backups either | `update_reminder.xml` (SharedPreferences) | No | No |
| The date and time of the last reminder it dealt with (`last`, from 2.1.0) | `reminders.xml` (SharedPreferences) | No | No |
| Whether Android has asked to allow notifications (`asked`, from 2.1.0) | `notifications.xml` (SharedPreferences) | No | No |
| The words looked up lately, the last one first (`words`, from 2.1.0: a JSON list, each with its `kind`, `Card`, `Grammar`, or `Glossary`, its `word`, a card's id or the term, a glossary word's `gloss`, and `at`, when it was opened, in milliseconds). How long they stay is the setting `look_ups_kept` (`None`, `Week`, or `UntilCleared`) | `looked_up.xml` (SharedPreferences) | No | No |
| What is written on a page and not saved yet, from 2.1.0 (`drafts`: a JSON list of up to 20, each with its `id`, its `kind`, `Card`, `Text`, `List`, or `Routine`, `of`, the ID of the card or text it changes, `given`, what the page opened with, its `name`, the page's `fields`, `base`, those of the saved card or text it grew from, `changedAt`, in milliseconds, and `left`, whether the learner left the page) | `form_drafts.xml` (SharedPreferences) | No | No |
| The progress there was before a restore, from 2.2.0 ([below](#the-copy-made-before-a-restore)) | `ouilearn-before-restore-….ouilearn` in the folder for files that aren't backed up | No | No |
| Interface language | Android's own setting from Android 13, `app_language.xml` before | No | No |

### Earlier versions of the database

Up to 1.0.0-rc.11, the lesson scores, missed genders, and practice counts were kept in `lessons.xml`, `gender.xml`, and `activity_progress.xml` (SharedPreferences). From 1.0.0-rc.12 (database version 4), `ProgressMove` copies them into the database on the first start, in one transaction. It sets `moved_to_database` in each file, so it never copies them again. The files are kept as they were, with their Android backup rules.

1.0.1 (database version 5) adds `goal_days`, empty at first. On the first study day, it is filled from the review history with the daily goal set then. 1.1.0 (database version 6) drops an index on the entries' search text that nothing used. No table changes.

2.0.0 (database version 7) adds `rest_days` and the five tables for notes, all empty, `doneAt` in `lesson_records` and `readings_done`, and `markedAt` in `lesson_marks`. These dates stay empty for what was finished or marked before, since nothing says when that was.

2.3.0 (database version 8) adds `place` to `entries`, a card's place in the recommended order of new cards. It is empty until the decks of the update are installed, and stays empty for the learner's own cards. Database version 9, also in 2.3.0, adds `points` to `lesson_records`. It is empty until a better round gives fewer points than an earlier one did, and the best round gives the points until then.

### What stays out of backup files

- The bundled entries and topic links, which aren't learner data and are rebuilt from the decks in the app.
- Cards that are new, unflagged, and without a priority, since that is how every card starts.
- The sorting history, which only lets the learner undo their last 50 sorts on this device. A restore clears it.
- Places in texts, a bookmark on this device. A restore or a reset clears them.
- The history of looked-up words, which is about this device and is no progress. A restore leaves it alone, except that a word whose card is gone leaves the list, then and at each start. A restore leaves its setting alone too. Otherwise a backup made before the learner turned the list off would turn it on again. A reset clears both.
- The drafts of cards, texts, lists, and routines ([below](#drafts)). The learner hasn't saved them yet, and on another device they would turn up beside what was saved since. A restore leaves them alone, since the page they were written on is still there. A reset clears them.
- Settings about the device: the installed deck versions, the automatic backup toggle, its folder, the tag in its file names, the time of the last automatic backup, and how long the history of looked-up words is kept.

### Android's device backup

Android's device backup leaves an app out once its files pass 25 MB, and it doesn't tell the learner. The database file holds the decks as well as the progress. It takes about 19.5 MB after install (about 22 MB with listening cards on), plus about 105 bytes for each review, so it passes the limit at about 30,000 to 55,000 reviews. At the default 15 new cards a day, that is nearly a year of daily study.

`DeviceBackupAgent` (app) makes the backup in one of two ways:

- While the files fit the limit Android gives it, they go as they are, by the rules in `backup_rules.xml` and `data_extraction_rules.xml`. A transfer to a new phone has no limit, so it always goes this way.
- Once they don't, `PackedDatabase` puts a compressed copy of the database without its indexes in `files/cloud_backup/ouilearn.zip`, and that goes in the database's place. About 800,000 reviews fit. The restore unpacks the copy, builds the indexes again, and puts the database where it belongs. If that fails, on a full disk for example, the app tries again when it next starts, before it opens the database. What was studied meanwhile is then set aside in `before_restore.db`, added to the restored history (`addProgressFrom`), and only then deleted. A card studied in both keeps the restored schedule, and all its reviews.

A few things to know before changing it:

- `PackedDatabase` works on a copy of the file and never opens the learner's own database, because Android deletes one it finds damaged. A copy whose checksum is wrong is deleted, and the database that is there stays.
- Backups made by earlier versions still restore, since the rules still include the database itself. Android doesn't restore a backup made by a newer version of the app than the one installed.
- Because the app has an agent, Android neither clears its data nor closes it before a restore. So the agent writes the restored database beside the old one, as `incoming.db`, and puts it in place once all of it is there.
- The rules name each file and not its folder. A restore takes files from a folder only once the folder exists, and a packed backup sends files alone.

The app's own backup files have no such limit, because they hold progress only.

### When a change can't be saved

Every change the learner makes is saved by `ProgressWriter` (data): answers, marks, undo, notes, their own cards, settings, and the results of lessons and trainers. It saves one change at a time, in the order they were made.

When a save fails because the disk is full or can't be written, the change stays in memory, and so do the ones made after it. They are tried again with the next change, every 15 seconds, and when the learner chooses **Try again** in the notice at the top of the page (`UnsavedNotice`). A study session stays on its card until its answer is saved, and a new session starts only once the answers before it are in. An answer that was saved just before the failure isn't counted twice: the second try looks for its review first. An answer goes to its card as it is stored by then, so it can't undo a mark or a reset that was waiting before it.

A backup made while changes wait tries to save them first. If they still can't be saved, the backup is written without them, and the message after it says that it lacks the latest changes. So does the one for an automatic backup made with **Back up now**.

What is waiting is lost if the app is closed before it can be saved, so the notice asks to keep it open. A restore or a reset replaces all progress, so it drops what is waiting once it has succeeded.

A failure of any other kind is a fault in the app. It isn't kept, and it shows as one.

### When there is no room to open the database

Opening the database needs some free space: about 32 KB for the file SQLite shares its log through, and about 200 KB when an update has to change the tables. The update from a version before 1.1.0 needs about 20 MB, because it copies the table of the words.

`AppData` opens and reads it as it is made. When that fails, it closes the database again and throws, and `openData` tells a full device and a [damaged database](#when-the-database-is-damaged) from any other failure. On computers, a page also says when the data folder can't be used or a newer version has changed the database. Any other failure still stops the app. SQLite reports a full disk as such only while the first of those files fits. Below that it reports an input or output error, and when an update runs out of room halfway, the failed rollback after it. Both count as a full device when less than 10 MB is free.

`DeviceFullPage` then takes the place of the app. An update that couldn't finish has changed nothing, so the page can say that nothing is lost. It tries again when the learner presses **Try again** and each time they come back to it. The same files then open, and the start goes on as usual, with the word, link, or shortcut the app was opened for. The 20 MB the page asks for (`SPACE_NEEDED_MB`) also leaves room for an update of the decks, which takes up to about 16 MB while it runs.

A first start writes all the decks, which takes about 34 MB. With less than 40 MB free (`FIRST_SPACE_NEEDED_MB`), `openData` opens nothing and the page asks for that much. An update of the decks that runs out of room leaves the old ones whole, and each start tries again.

- On Android, `OuiLearnApp.opened` is null until the data is open. Reminders, automatic backups, and the widget call `openAgain`, which tries once more, and leave their turn to the next one when there is still no room. WorkManager keeps a database of its own, and would stop the app when that can't open, so `OuiLearnApp` gives it a configuration that lets a full device pass. It can also delete that database. The reminders and the backup are scheduled again as soon as the data opens.
- On computers, SQLite's library is a file of the app. Where it is missing or can't be loaded, the library is unpacked into the temporary folder before the database opens. Java never tries that again after a failure, so `DesktopStart` checks that there is room for it. Where the temporary folder runs no programs, the library goes into the data folder instead. If the computer refuses the library all the same, as Windows can, the page says so and asks to open the app again, without **Try again**. It opens the data once, however often it is asked: a click on **Try again** that also brings the window to the front asks twice. The page warns against uninstalling only in the Microsoft Store copy, where Windows deletes the progress with the app.
- On iOS, `OuiLearnApp.whenOpen` holds back what needs the data, and `notOpenPage` is the page.

### When the database is damaged

A failing disk or a copy that was cut short can leave `ouilearn.db` in a state SQLite can't read. It then reports a damaged file or one that is no database (codes 11 and 26, `isDamaged`). A file that is locked, can't be opened, or has no room to work in is never taken for a damaged one, since the same file may work again a moment later. On the desktop and iOS, SQLite waits up to three seconds for a file that another program holds, such as one that makes backups.

`DamagedPage` takes the place of the app and says that nothing has been deleted. It lists what can still be read of the file and what is missing, names the folder of the automatic backups with the day of the last one, if there is one, and offers these ways on:

- **Continue with this progress** makes a new database from [what can still be read](#what-is-saved-from-a-damaged-database). It is there only if something can.
- **Choose a backup** makes a new database and opens Settings, which asks about the backup as it always does.
- **Try again** opens the same file once more.
- **Start without a backup** asks first, and then makes a new database.

The damaged file stays where it is until the learner picks one of these other than **Try again**. Nothing is moved by a start alone, so starts that fail again and again leave no copies behind. `DatabaseFile.setAside` then moves the database and its log to `ouilearn-damaged-<date>.db`, or `ouilearn-damaged-<date>-2.db` for a second one that day. It is beside the database on the desktop, in the folder for files that aren't backed up on Android, and in `device` on iOS. The name it is going to is noted in `damage-moving` first, and the log goes before the database. If the app is closed between the two, the next start finishes the move before it opens anything, so a database never opens without the last changes in its log. If nothing had moved yet, because another program held the file for example, the app looks at the file again and asks again. A note that can't be read keeps nobody out: the log that has gone ahead then gives the name, and without one nothing had moved. If the note is still there after the move, the database in the old place is the new one, and stays. Only **Reset OuiLearn** deletes the files set aside.

Damage deeper in the file shows only when that part is read, which can be weeks after the start. SQLite's error is then noted in `damage-seen` (`DatabaseFile.suspect`), and the next start has SQLite read the whole file before anything else does (`DatabaseFile.check`). If the file is whole after all, the note goes and the app opens.

A new version of the app that changes the tables has the file checked first, whether damage showed or not (`DatabaseFile.checkBeforeUpdate`). An update reads and writes much of the file, so on a damaged one it could fail halfway at each start or write over what can still be saved. `OwnDriver` runs the check on the desktop and iOS as it opens the file, and `KeepingDamaged` on Android before Room's `onUpgrade`. Android opens the database before the first screen, so without a sign of damage this is `PRAGMA quick_check`, which looks at every page and leaves out whether the indexes fit. On a computer that took 0.07 seconds for a year of study and 0.3 for ten, where the full check took 0.2 and 2.3. When an update fails for any reason but the storage, the next start does the full check (`openData`).

- The check is `PRAGMA integrity_check`. The quicker `quick_check` doesn't compare the indexes with their tables, so an index that leads to rows that aren't there would pass, and the app would open and fail at the same place each time.
- An index that doesn't fit its table is made again with `REINDEX`, since everything in it is in the table too. That happens only when the check has found every page sound. An index whose own pages are damaged isn't repaired: SQLite would first give those pages back as free ones, and could then write over good data.
- SQLite lists a page that it couldn't read among the faults. That can be the drive and not the file, so the app opens and the next start checks again. A page that can't be read at two starts in a row counts as damage. Android opens a database again at once when the first try fails, and both tries count as one start.

- Android's own SQLite deletes a damaged database and starts an empty one. `KeepingDamaged` in `AndroidDatabase.kt` takes that over and leaves the file alone. Reminders, automatic backups, and the widget wait, as they do on a full device.
- On the desktop and iOS, `OwnDriver` looks at a file as it opens it, and closes it again when it is damaged, since Windows doesn't move a file that is open. When Room fails a step later, it leaves its connection open, so the desktop closes that one too (`closeLeft`).
- Automatic backups from before the damage stay. A database with no decks beside settings that know them is a new one after a loss, so the device takes a new tag at that start (`SettingsRepository.keepBackupsSoFar`), and its new backups delete none of the old ones.

#### What is saved from a damaged database

Most damage covers a page or two of 4 KB among thousands. SQLite reads on only as far as the damage, so the `rescue` folder in `data` has a reader of its own for the file format. It opens the file for reading only, and never through SQLite, which can write to a file it opens.

1. `Pages` gives each page as SQLite would see it, with the newest whole copy from the log. `Trees` follows a table from its first page, and finds the pages that nothing sound leads to any more.
2. `DamagedDatabase` gives those stray pages back to their tables by what their rows look like (`Tables`). An index names every row of its table, so it tells which strays are the right ones and how many rows are missing.
3. `DamagedProgress` checks each row and brings its numbers into range, as a restore does. A card whose own row is lost is worked out again from its answers (`LostCard`), or from what the indexes still say of it. One whose page is from earlier catches up in the same way: the answers given since then say where the card is now, and the indexes when it is due. A restore gives the rows new numbers, so a row on a page from before one has a number that is another word's by now. The key tells whose it is. Where the index of the keys is damaged too and any row shows that numbers have changed, a row that the index doesn't name is matched with no number, and only its word's answers say how the card has moved on. An answer that such a page has a second time counts once. The pages of the answers are always looked for in the whole file, since the page that leads to the last ones can be outdated along with their indexes. The words of the decks come from the app. A note that lacks a part of its text is kept, and the whole one in a backup that is restored later takes its place.
4. `Rescue` first gives the page its list (`look`). When the learner goes on, it makes the new database, has SQLite check it, and closes it.

The list also says what isn't certain. It has the number of missing rows where an index tells it, and “Some may be missing” where that index is damaged too. A page can also hold an older state, as a drive can leave it when the power goes. The rows it lacks are counted if the table has an index and the page of that isn't an old one too, and the tables of days have none. A card on such a page is worked out again if the answers since can be read. Otherwise it stands as it did before them, which can be so for all the cards on the page. A mark given since then, with no answer, shows only if the indexes of the state and the date are newer than the page. The list says that what was done last may be missing wherever a card or an answer doesn't agree with its index. The answers of a word that was reset stay in the file. If they are all later than anything else on its card's page, and any page of the cards is outdated, they can't be told from answers that the page has missed, and the word comes back as studied. Where an index is as old as its table, nothing shows it, and SQLite's own check doesn't notice either.

Which notes were deleted, and which versions of a note there were, can go missing without a word on the page. A deleted note can then come back from a backup that still has it.

The new database is written as `ouilearn-rescuing.db` beside the files set aside, and gets the name `ouilearn-rescued.db` once it is complete. Only then is the damaged one set aside and the new one put in its place. If the app is closed before that second name, the next start deletes what was written and asks again. If it is closed after the damaged file, or only its log, has moved, the next start puts the new one in its place before it opens anything. With too little room, the page says how much it takes: 50 MB, and about 120 bytes for each answer.

The decks are installed again as the app opens with the new database. That one may hold less than the last backup, so the backups made so far are kept, as for a new database after a loss.

A database that a newer version has changed isn't damaged either. `OwnDriver` compares its `user_version` with the one the app knows and throws `NewerDatabaseException`. On a computer, a page then asks the learner to install the newest version. Phones don't install an older version over a newer one.

A settings file that can't be read starts with the defaults, so the app opens on setup. When the database has any progress, the first page says that the cards and progress are still there, and restoring a backup from it asks first.

## Desktop

The desktop app (see [DESKTOP.md](DESKTOP.md)) keeps the same data in one folder:

- Linux: `~/.local/share/ouilearn`, or `$XDG_DATA_HOME/ouilearn` when that is set, as it is in a Flatpak
- Windows: `%APPDATA%\OuiLearn`
- macOS: `~/Library/Application Support/OuiLearn`

To move your progress, export a backup. If you copy it by hand instead, quit the app and copy the whole folder. `ouilearn.db` can still have a log file beside it (`ouilearn.db-wal`) with the latest changes, and sometimes it can't be opened without it.

The `ouilearn.data` system property points it elsewhere. The portable Windows version sets it to a `data` folder beside `OuiLearn.exe`, and the tests set it to a temporary folder. The Microsoft Store copy uses `%APPDATA%\OuiLearn-Store` instead, which Windows keeps inside the package and deletes with it.

A beta adds `-beta` to the folder's name, also when `ouilearn.data` points it elsewhere, so it never opens the progress of the version it replaced. Only the Microsoft Store copy keeps its one folder ([Betas](../MAINTAINING.md#betas)).

| What | File |
| --- | --- |
| The database, with the same tables and migrations as on Android | `ouilearn.db` |
| Settings | `settings.preferences_pb`, the same DataStore file as on Android |
| Sorting history, the lesson opened last with what was picked on Today instead and how many words of each text a beginner knows (from 2.1.0), the choices in Conjugation, Le or la, Small words and Which tense? (from 2.3.0), and the phrase trainers, places in texts, what was shared before setup, what has been said once, the questions asked (from 2.3.0), how long this version has been here (from 2.3.0), the words looked up, and the drafts (from 2.1.0) | `triage.json`, `last_activity.json`, `conjugation_practice.json`, `gender_practice.json`, `small_words_practice.json`, `which_tense_practice.json`, `phrase_practice.json`, `reading_positions.json`, `waiting_texts.json`, `told.json`, `asked_questions.json`, `update_reminder.json`, `looked_up.json`, `form_drafts.json`, with the same keys as the Android preferences files |
| Interface language (`tag`, empty for the system's), English spelling (`english`) and whether it has been set up (`set_up`) | `app_language.json` |
| Window size and place (`window_x`, `window_y`, `window_width`, `window_height`, `window_maximized`), the tray icon (`tray`, on when unset), whether closing the window keeps the app in the tray (`close_to_tray`) and whether the tray notice has been shown (`told_about_tray`) | `desktop.json` |
| Microsoft Store copy only: whether the one-time offer of daily backups was answered (`answered`); a reset removes it | `backup_offer.json` |
| Held while the app is open, so a second copy doesn't open the same data | `.lock` |
| For a moment, when OuiLearn is opened a second time: the request to show its window, with the path of a backup if it was opened with one | `.show` |
| SQLite's library, only where the app's own copy can't be loaded and the temporary folder runs no programs | `libsqliteJni.so`, `sqliteJni.dll`, or `libsqliteJni.dylib` |
| A damaged database that was set aside, and the notes that go with it ([above](#when-the-database-is-damaged)) | `ouilearn-damaged-<date>.db`, `damage-seen`, `damage-moving` |
| The progress there was before a restore, from 2.2.0 ([above](#the-copy-made-before-a-restore)) | `ouilearn-before-restore-<time>-<words>.ouilearn` |
| Only while a database is made from a damaged one | `ouilearn-rescuing.db`, `ouilearn-rescued.db` |

The small `.json` files are read once and rewritten whole on every change (`FileKeyValueStore`). A damaged file starts empty. One that is there and can't be read, as while another program holds it, is left as it is until the next start, and what changes meanwhile is lost when the app closes. A change that can't be written, on a full disk for instance, stays in memory and goes out with the next write. None of these stops the screen that asked.

Backups are the same files on both, so a backup from a phone restores on a computer and the other way round. As on Android, what only matters on one computer (the language, the window, and the sorting history) stays out of backups. Reset puts the language and spelling back to following the computer, as on Android, and leaves the window alone.

Whether OuiLearn opens at a login is kept by the computer, outside this folder ([DESKTOP.md](DESKTOP.md#starting-with-the-computer)). Backups leave it out, and Reset turns it off.

## iPhone and iPad

The iPhone and iPad app (see [IOS.md](IOS.md)) keeps the same data in `Library/Application Support/OuiLearn` inside the app, a folder that is included in the device's iCloud and computer backups. It holds `ouilearn.db`, `settings.preferences_pb`, and the small `.json` files, with the names and keys the desktop uses. `looked_up.json`, `form_drafts.json`, and the copies made before a restore are in a folder of their own there, `device`, which is marked to be left out of the device's backups (`deviceFolder`). Backups are the same files as everywhere else.

| What | Where |
| --- | --- |
| Interface language | The app's own language in iOS, the `AppleLanguages` list in the app's defaults, which the Settings app's page for OuiLearn changes too |
| English spelling (`english`) and whether it has been set up (`set_up`) | `app_language.json` |
| The automatic backup folder | The `autoBackupFolder` setting, as a security-scoped bookmark with a `bookmark:` prefix |
| The app icon | Kept by iOS, as Android keeps it; not in backups |
| Reminders | Handed to iOS as local notifications for the coming two weeks and written again from the settings each time the app is open; nothing of them is stored by the app |
| What the Today widget shows | `widget.json` in the folder the app shares with its widget (the App Group `group.app.ouilearn`): for today and the eight days after, the number of cards left, the fraction of the daily goal done and the lines of text to show. The app rewrites it whole; nothing reads it back into the app, and it is not in backups |

Reset removes the progress as on the other platforms, and the widget then asks to open OuiLearn again.

## IDs

Progress points at content by ID:

- Entries: cards, reviews, notes, missed genders, the sorting history, and the words and links of free notes.
- Lessons: lesson scores, and links of free notes.
- Reading passages: the passages read, in the practice counts, and links of free notes.
- Topics: the focused topics in settings, and the ones the learner put first.
- Decks: the chosen decks and the installed deck versions in settings.

Nothing is saved under a grammar point. Its ID follows the same rules all the same, since the address of a point's page holds it.

Hand-written entries use a slug of the term (`avoir-beau`). The word list uses `lx-` and the lemma with its part of speech (`lx-chose-noun`), and topic cards use `tp-`. The learner's own cards are `user-` and a random UUID, and no content ID may start with `user-`; the deck ID `custom` is theirs too. A free note's ID is `note-` and a random UUID, and no entry's may start with `note-`, because a free note and the note on a word share two tables. IDs are lowercase letters, digits, and hyphens.

### Rules

1. An ID that has shipped keeps its meaning and is never reused. Fixing a card's text, meaning, or level keeps its ID.
2. An ID that leaves goes into `app/src/main/assets/deck/ids.json`, under its kind:
   - `renamed`, mapped to the ID that replaces it, when its card or lesson lives on under another ID (two duplicate cards merged into one, or a card rebuilt under a new ID). On the next start, the app moves the learner's progress to the new ID, merging it with any progress there.
   - `retired`, when nothing replaces it. A learner who studied it keeps the card, since deck updates never delete studied cards; nobody else sees it again.
3. `tools/known_ids.txt` lists every ID that has ever been in the content, from every release tag and from `main`. After changing decks, lessons, grammar points, topics, or reading passages, run `python3 tools/update_ids.py`: it records the new IDs and lists any that left without an entry in `ids.json`. `IdRegistryTest` fails CI until both are done.

When one card becomes two, the old ID stays with the phrase it names, and the other phrase gets a new ID, or the card it already has. The two go on the list `pairs`, so that a learner who knew the old card knows both ([below](#cards-of-two-phrases)). Renaming a deck is possible but costly: the installer treats it as a new deck, so avoid it.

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
 "readings": { "renamed": {}, "retired": [] },
 "points": { "renamed": {}, "retired": [] },
 "split": { "fin-de-semaine": { "fr": "week-end" } },
 "pairs": [ { "from": "avoir-chaud", "to": "avoir-froid" } ],
 "regional": ["lx-canoe-noun"]
}
```

Kinds that have no changes can be left out. Renames may chain (`a` to `b`, later `b` to `c`); the app follows them to the end. `IdChanges` in core reads the file.

`regional` lists the cards that were for both regions when they shipped and that an update gave to one of them. Add a card's ID there when you give a shipped word a region. `PausedCards` in `data` looks for the ones a learner had started and that paused, and Today asks about them. Its answer is kept as `paused-<id>` in the setting `declined_offers`, so each card is asked about once. Older versions keep these names and don't use them. An ID stays on the list for good, because an old backup can bring its card back.

### What happens to moved progress

`IdUpdater` in `data` runs on every start, before the decks install, and after every restore. For each renamed entry it finds, it moves the cards, reviews, note, missed gender, and sorting history to the new ID, and deletes the old entry. Free notes follow it with their words and links. Lessons, topics, decks, and the passages read are renamed in their own stores. When the learner had progress under both IDs, `ProgressMerge` in core decides what stays, so every platform merges the same way:

- Cards, direction by direction: a card the learner never touched gives way to one they did. Between two studied cards, the one reviewed last wins, since it has the newest memory state, then the one reviewed more often. A priority set on either is kept.
- Reviews: all of them, from both IDs.
- Notes: as when a backup is restored, below. Two that differ are joined, the current card's first.
- Lesson scores: the better of the two best runs, the runs of both added up, the later last run, and the earlier date of finishing. When one of the two was finished on a day nobody knows, before 2.0.0, there is no date.
- Passages read: the earlier date, in the same way.

When a learner joins a card of their own with the deck's (`CardJoiner`), the cards merge in the same way, except for three things. The times seen and forgotten are added up, and the word stays in study whatever its region. Of two studied cards the one with the higher stability goes on, and the reviews of the other made since are graded on it again: a word known for months isn't new because the deck's card for it was met today. Where the last change was a mark (**Not sure** or **I know it**), the card changed last goes on. Nothing new is stored: the deck's card, its reviews, and its note are ordinary rows, in the database, in backups, and for older versions. The learner's entry is deleted, as with **Delete**. An older backup that still has it brings it back beside the joined card, and its page offers to join them again.

### Cards split by region

Until 2.0.0, a card with a word of one region showed the other region's learners their own word instead: *fin de semaine* was *week-end* in France, under one ID and one schedule. Since 2.0.0, each word has its own card, and a card is the same word everywhere. `split` in `ids.json` lists the cards that showed another word, by the region of the learner who saw it, with the card that teaches that word now. The list is closed, because a new pair has two cards from the start.

`CardSplitter` in `data` goes through that list once, after the decks install, and again after the restore of a backup from before 2.0.0. It copies, and changes nothing the learner has but one priority:

- The shared card keeps its schedule, reviews, note, and mark. It loses its priority when it belongs to a region the learner doesn't study, because they asked for the other word. Its reviews then pause, and it carries the Excluded tag.
- The other word's card gets the same memory state, unless the learner has already studied or marked it. It is first due between a day and two months after the shared card, later for a card with a long interval, so the copies don't all come at once. Reviews aren't copied, so the calendar, the streak, and the day's counts stay as they were. The number of words known goes up, by one for each word copied.
- The marks **I know it**, **Not sure**, and **Ignored** go with the card, and so does a priority. A card still in its first steps isn't copied, and the word comes as a new card.
- The note goes to the word's card too, and so does its place in the nouns missed in Le or la, while that list has room. Free notes stay as they are. They are as new as the split, so a word in one is the word the learner meant.
- Where two cards showed the same word (*chum* and *blonde* were both *mon copain / ma copine*), the card known best counts, by the rules above, and their notes are joined.

The copy and its mark (`cards_split`) are saved in one transaction, so a stop halfway leaves nothing half done. When a card on the list isn't installed yet, after a deck update that failed on a full disk for example, nothing is copied until a later start. A reset sets the mark, as there is nothing left to copy.

### Cards of two phrases

Until 2.1.1, a few cards taught two phrases at once, such as *avoir chaud / avoir froid*. Each phrase has its own card now. `pairs` in `ids.json` lists the old cards, each with the card of its second phrase:

| Old card | Keeps the old ID | Second phrase |
| --- | --- | --- |
| *avoir chaud / avoir froid* | *avoir chaud* (`avoir-chaud`) | `avoir-froid` |
| *avoir faim / avoir soif* | *avoir faim* (`j-ai-faim`) | `avoir-soif` |
| *il fait chaud / il fait froid* | *il fait chaud* (`il-fait-chaud`) | `il-fait-froid` |
| *être de bonne humeur / être de mauvaise humeur* | *être de bonne humeur* (`de-bonne-humeur`) | `de-mauvaise-humeur` |
| *brancher / débrancher* (`tp-brancher`) | neither: both verbs had a card already, so the old ID is renamed to `lx-brancher-verb` | `lx-debrancher-verb` |

`PairSplitter` in `data` goes through the list before `IdUpdater`, on the start after an update and after the restore of an older backup. By then `tp-brancher` must still have its own ID, since nothing says afterwards which progress was the pair's. It does the following:

- The first phrase keeps everything: schedule, reviews, note, and marks.
- The second phrase's card gets the same memory state, direction by direction, in the way described [above](#cards-split-by-region): it is first due between a day and two months after the first, and a card still in its first steps isn't copied. Reviews aren't copied either, so the calendar, the streak, and the day's counts stay as they were.
- A direction the learner has already studied or marked on the second phrase's own card (*débrancher*) stays as it is.
- The marks and the priority go to both. A word marked on the easier-words screen is in its history twice, so **Undo** takes back one card after the other.
- The note goes to the second card too, unless that has one or had one that was deleted. Free notes, kept sentences, and links to the old card lead to both, since either phrase may be the one that was meant. A restore does this with the notes of an older backup only. A note written on the device since the split is about one phrase, and stays on its card.

The number of pairs done (`pairs_split`) is saved in the same transaction. A pair added to the end of the list by a later version is then done by itself, and the earlier ones aren't done again. So a pair is never taken off the list or put anywhere but at its end, which `IdRegistryTest` checks. A reset sets the number to the length of the list. When a damaged database has lost it, the copy runs again, and changes only cards that are still new.

## Notes

`Notes` (data) saves the note on a word and the free notes. Deleting one returns what `undo` needs to put it back, and so does `OwnCards.delete`, which takes a card's note with it.

`NoteDrafts` holds the free notes that are open in an editor, one `NoteDraft` for each however many places show it. Every change is saved at once, one save after the other, and while a save runs or waits only the newest text waits behind it. A draft that a restore or another save has overtaken takes the new text when the learner has changed nothing, and keeps theirs otherwise. `AppData` waits for the drafts before it closes the database.

The ID of a kept sentence or verb is made from its page and the French (`keptNoteId`). It is the same on every device, so keeping one twice makes one note.

### Drafts

A card, a text, a list, or a routine's message is saved with a button, so until then it is a draft (`FormDrafts`). It is in a small file and not in the database, where a half-written card would be among the learner's cards.

- The first change is written at once and the next ones after 0.3 seconds. They are also written when the app goes to the background and when it closes.
- A page opened again goes on with its draft: the one for the same card or text, for the same word or message it opens with, or else the newest. A draft is on one page at a time. A page that the system closed and makes again takes its own draft or none.
- A draft of a card or text that was saved with other changes since doesn't fill the page. The page shows what is saved, and offers the draft.
- While its card, text, or list is being saved, which on a full disk waits for room, the draft stays in the file and nothing offers it, or the same card could be added twice (`FormDrafts.saving`). It goes once that is done, even if the page has closed by then. If the app closes first, Today offers it at the next start.
- It also goes when it is thrown away, and with a reset. One the learner left goes at the next start if its card or text was deleted. The oldest makes room for a 21st, first of those the learner left.
- `FormDrafts.saveNow` says whether they could be written (`KeyValueStore.isStored`), which the desktop asks before it closes. What couldn't be written, on a full disk say, is tried again every 15 seconds. On Android this file is written with `commit`, since `apply` doesn't tell (`AndroidKeyValueStore.waits`).

### Two texts of one note

A backup can hold another text of a note than the device it is restored on, and either can be the newer one. `NoteMerge` (core) decides, by the time each text was written (`updatedAt`) and the times of the earlier texts it grew from (`versions`):

| The backup's text | What stays |
| --- | --- |
| Is the same | The note as it is |
| Is one that the note here grew from | The one here |
| Grew from the one here | The backup's |
| Was changed on its own, and one of the two holds all of the other | The longer one |
| Was changed on its own, and neither holds the other | Both: on a word, one note with the text here first; for a free note, a second one, whose ID adds `.2` |

- An `updatedAt` stands for one text. An edit gets a later time than the note had, even when the clock says otherwise, and saving the same text again changes nothing. With the clock behind, it is up to a second later (`NoteMerge.timeAfter`), so that two devices don't give two texts the same time.
- After an export, the times of the texts in it go into `note_versions`. So a text that comes back from another device is known, and a note edited there is not taken for one changed on both. If the record can't be written, on a full disk for example, the backup still counts, and at worst a note comes back twice.
- A text that stood for an hour is also recorded when it is changed, because Android's backup or a copied folder can hold it.
- Backups made before 2.0.0 have no times. Of two texts that differ, the longer one stays if it holds the other, and otherwise both do.
- A free note's title counts as part of it, so one with another title doesn't hold the other.
- Links and words of both sides are kept.
- The same backup restored twice changes nothing the second time.

### Routines in weeks

A routine in weeks is a free note of the kind `Course`, for the same reasons as a text of the learner's own, below. `Courses` (data) reads and writes them. Its title is the name of the routine, and its text has a line for each week and one for each step:

```
week 3 | 2027-01-25 | The past with être
every day | flashcards
Mon Wed Fri | conjugation | PasseCompose | 10
from Tue | lesson | a2-went | Say where you went
from Thu | text | note-1b2c3d | Une fin de semaine à Québec
```

These are the lines of a message without its first and last ones and without the `course` line. A text of the learner's own goes by its ID here, and by its title in a message, where the word is `my text`. A step with a name the app no longer has stays in the note. A later version starts any other line with `+`, a word, and a stroke. This version keeps those lines at the end and leaves them out of messages.

A message with every week of the routine has a line under its `:end`, from 2.3.0: `+ weeks | 12`, with how many there are. When the number is right, the message replaces the whole routine, and otherwise only the weeks it has. Earlier versions skip the line, and so keep weeks that were removed. `+ dates | class` under the end says that the dates are those of a class, also from 2.3.0. A saved routine has that line after its weeks, where earlier versions keep it and leave it out of what they share.

A week in use is in the `routine` setting, or in `saved_routines` when it is used beside another, like any routine, with `course` (the ID of the note) and `week` (its number). Deleting the course leaves that routine as it is. Earlier versions skip both. 2.0.0-beta.1 shows the note in My notes, in the lines above, and 1.2.0 refuses a backup with one.

### The learner's own texts

A text the learner adds to Reading is a free note of the kind `Text`, so it needed no new table and no new version of the backup. Everything above holds for it. `OwnTexts` (data) reads and writes them. My notes, its count, and the search of notes leave them out, as they do routines in weeks, but the message after a restore or **Get notes from a backup** counts them with the notes.

The note's title is the title of the text. Its text has a line for the English title, the level, and the source, where there are any, and then the paragraphs:

```
title in English | A Weekend in Québec City
level | A2
from | Written for French 102
fr | Samedi matin, notre classe a pris l’autobus pour Québec.
en | On Saturday morning, our class took the bus to Québec City.
```

A line that starts with `|` goes on in the same paragraph. A line that means nothing to the reader is kept as French when a saved text is read, so a text joined from two devices or edited as a note in 2.0.0-beta.1 loses none of its words.

A saved text has no number for its form, unlike a message. A later version that saves more with a text starts each such line with `+`, a word, and a stroke, as in `+ question | Où sont-ils ?`, and doesn't count on where it stands. 2.0.0-beta.2 keeps those lines after the paragraphs when the text is changed, and leaves them out of messages.

The ID of the note (`note-…`) is also what marks the text as read, keeps the place in it, and names it in a routine. A text that arrives in a message gets a new one. Deleting a text takes its step out of the routines, and Undo puts back both. If a text was restored from a backup or deleted while its form was open, the form saves what it holds as a new text.

2.0.0-beta.1 doesn't know the kind. It shows such a text in My notes, in the lines above, and keeps it through edits and backups. 1.2.0 refuses a backup with one, as it does any backup with free notes.

### Restoring, and taking only the notes

The settings are in another file than the cards, so a restore puts the backup's settings beside the learner's first (`restoring`), then replaces the cards in one transaction that also stores the time the restore began (`restored`), and then takes the settings. Until those are in, the routine and the daily goal are still the ones from before the restore, so `RoutineTracker` records nothing for the backup's days. The choices in the trainers wait in the same way, and are taken just before the settings.

With **Sentences as cards** on, a restore adds the sentences of the lessons that were passed. From 2.3.0 a backup names those the learner took out with **Exclude it again** (`sentencesOut`), and they stay out. They wait under `restored_sentences_out` until the restore is over, also when it was cut short.

If the app is closed in between, the next start compares the two times before any page reads the settings (`SettingsRepository.finishRestore`). When they are the same, the cards are in and the settings are taken. Otherwise the cards never changed, and the settings stay too. If there is no room for the settings then, the app tries again until there is, and what the learner changes meanwhile is saved after them. A device with no room for the restore keeps everything as it was, and the message says so (`RestoreNotSavedException`).

A restore replaces all progress except notes. Notes that the backup doesn't have stay, and the message after it says how many. Notes deleted since the backup come back. The learner's own cards that the backup doesn't have go, as before, and a note on one of them becomes a free note under the card's word. If a later restore brings the card back with that note, the free one goes again, unless something was added to it.

#### The copy made before a restore

`RestoreCopies` keeps what a restore replaces, as an ordinary backup without a password, always compressed. The name is `ouilearn-before-restore-<time>-<words>.ouilearn`, with the time in milliseconds and the number of words started. The copies are in the folder where a damaged database is set aside, so Android's and iOS's own backups leave them out.

- The backup is read first. A wrong password or a file that is no backup leaves no copy.
- The copy is written under another name and gets its own once it is whole. Once the app is set up, there is always one, since the settings are replaced too. During setup there is one only if progress from before is there.
- If the copy can't be saved, or lacks changes that are still waiting for room, the restore doesn't begin (`CopyNotSavedException`). The learner can then restore without one.
- If the restore itself finds no room, nothing was changed and the copy goes again. If the app is closed in between, or the restore fails for another reason, the copy stays.
- Five stay. When there are more, the oldest that isn't the first of its day goes, and only then the oldest of all. Someone who tries several backups in a row keeps what they had before the first. The copy just made always stays.
- Going back to a copy follows the rules of a restore, notes included, so notes that came with the restored backup stay.
- A reset makes no copy, since it is there to erase everything, and deletes those there are.

#### Taking only the notes

`Notes.take` brings in the notes of a backup and nothing else. A note deleted here after the backup's text was written stays deleted, and one on a word that isn't here is left out and counted. `Notes.preview` counts the same without changing anything. Reset deletes every note.

A kind of note or of link that this version doesn't know, from a later one, is kept and goes into the next backup.

## Stored names

The database and settings store the Kotlin names of these enums, and backups store most of them too. Renaming one would make saved data unreadable, so `StoredNamesTest` (one in core, one in data) pins them all.

| What | Stored as |
| --- | --- |
| Card state (`cards.state`, `reviews.stateBefore`, backups) | `New`, `Learning`, `Review`, `Relearning` |
| Flag (`cards.flag`, backups) | `None`, `Shaky`, `Mastered`, `Ignored` |
| Direction | `Recognition`, `Production`, and `Listening` in the database; `fr_en`, `en_fr`, and `audio_fr` in backups |
| Kind of free note (`free_notes.kind`, backups) | The names of `NoteKind`: `Written`, `Kept`, `Pasted`, and, from 2.0.0-beta.2, `Text` and `Course` |
| What a free note is linked to (`note_links.kind`, backups) | The names of `NoteLinkKind`: `Lesson`, `Reading`, `Situation`, `Mistake`, `Entry`, `Tense`, from 2.3.0, `Ending`, and, from 2.4.0, `GrammarWord`. The target of a `Tense` is a name of `VerbTense` or, from 2.3.0, a `TenseGroup.id` or `compare`. The target of an `Ending` is the ending in `gender.json`, such as `ille`, and that of a `GrammarWord` is the `term` in `grammar.json`, such as `dont`. An earlier version keeps a note linked to one of the new ones, without its page |
| Rating (`reviews.rating`, backups) | 1 Again, 2 Hard, 3 Good, 4 Easy |
| Level, type, region, and gender (`entries` columns, settings) | The Kotlin names, such as `B2`, `Word`, `Quebec`, `Feminine` |
| The same in deck files and the learner's own cards in backups | The deck format's names, such as `word`, `qc`, `f`, `familier` |
| Setting choices | The names of the enums in `Settings.kt`, such as `FrenchToEnglish` |
| Finished levels (the `finished_levels` setting, backups) | From 2.3.0, the names of levels, such as `A2` |
| Tiles on Today (the `today_tiles` setting, backups) | From 2.0.0, the names of `TodayTile`, such as `LinkingWords`, in the learner's order. `Culture`, `SmallWords`, and `WhichTense` are from 2.3.0 |
| Sorting history | `Learn`, `Unsure`, `Familiar`, `Ignore` |
| Names in `activity_counts` | `gender_right`, `mistake_drills`, `situation_drills`, `conjugation_right`, `expressions_right`, `constructions_right`, `linking_right`, `day`, `day_` and a routine step (`day_LeOuLa`, and from 2.0.0 `day_Conjugation:Imparfait`, `day_Topic:`, `day_NamedLesson:`, or `day_NamedText:` and an ID), `read_today_day`, `routine_celebrated`: the keys of the preferences file they came from; `goal_checked` (from 1.0.1); `rest_checked` and `cards_split` (from 2.0.0); `restored` and `asks_raised` (from 2.1.0); `pairs_split` (from 2.1.1); and `small_words_known`, `small_words_right`, and `which_tense_right` (from 2.3.0) |
| Codes of shared routines | `OuiLearn-routine:1:` and `:end`, the letter for each `RoutineKind`, and the order of the fields (`RoutineCode`). `RoutineCodeTest` pins them |
| Routines in weeks (`free_notes.text`, backups, and shared messages) | `OuiLearn-routine:2:` and `:end` around a message, `+ weeks` and `+ dates` under it from 2.3.0, and the words before and between the strokes: `course`, `week`, `every day`, `from`, `Mon` to `Sun`, `again`, `my text`, and the word for each `RoutineKind` (`CourseForm`). It also reads `semaine`, the French names of days, `tous les jours`, and `chaque jour`. `CourseFormTest` pins them |
| The learner's own texts (`free_notes.text`, backups, and shared messages) | `OuiLearn-text:1:` and `:end` around a message, and the words before the strokes: `title`, `title in English`, `level`, `from`, `fr`, and `en` (`OwnTextForm`). `OwnTextFormTest` pins them |
| Routine items and goals (the `routine` and `saved_routines` settings, backups) | The names of `RoutineKind` and `GoalKind`, such as `LeOuLa`, `StreakDays`, and, from 2.3.0, `Culture`, `SmallWords`, and `WhichTense`. From 2.0.0 an item can also have `of` (a `VerbTense`, an ID, or from 2.3.0 a `WordGroup.id` for the kind `SmallWords` and a `TenseGroup.id` for `WhichTense`), `days`, `again` (a lesson or text to do once more), and `from` (the epoch day a lesson or text is asked for), and the routine a `name`. From 2.0.0-beta.2 it can also have `course` and `week`. Earlier versions skip those, and leave out items and goals of a kind they don't know |
| Practice choices kept on the device, and what Today offers to continue | The names of `ConjugationMode`, `TranslationDirection`, `VerbTense`, `PhraseKind`, `PhraseExercise`, `GenderPractice`, and `ActivityKind`, `WordGroup.id`, and `TenseGroup.id` |
| Trainers in `trainer_results` (settings, backups) | The names of `Trainer`: `Conjugation`, `Gender`, `Expressions`, `Constructions`, `LinkingWords`, `Mistakes`, and, from 2.3.0, `SmallWords` and `WhichTense` |

To rename one anyway, keep reading the old name, and convert stored rows with a database migration.

The card type `Idiom` is still read. From 1.0.0-rc.17, idioms are filed with expressions, and a `types` setting with either `Expression` or `Idiom` gets both. So a learner who had either one on keeps getting idioms.

### Settings

Settings go into backups under their DataStore keys (`new_per_day`, `region`, `levels`), as text: `true` or `false`, numbers in decimal, choices by name, and sets separated by commas (`levels` is `A1,A2,B1`).

A new setting adds a key, and a key is never renamed or reused. `BackupManagerTest.settingNamesInBackupsNeverChange` pins the keys. A setting that is taken out keeps its key in `SettingsRepository.RETIRED`, which removes it from the store and so from new backups. An old backup that still has it is read without it. So far that is `advanced_settings`, the switch that hid rarely needed settings until 0.4.0. `restoring` (from 2.1.0) is in the same store but isn't a setting: it holds a backup's settings and trainer choices while a restore runs, and never goes into backups. Neither does `restored_sentences_out` (from 2.3.0).

Three keys hold more than one value:

| Key | Since | Holds |
| --- | --- | --- |
| `routine` | 1.0.0-rc.12 | The routine as JSON: its days, items, goals, and switches. `confetti` decides nothing from 2.3.0 and is kept for earlier versions. Unknown fields are ignored, and so, from 1.0.0-rc.17, are items and goals of a kind the version doesn't know. 1.0.0-rc.15 and earlier give the default routine instead, so restoring a 1.0.0-rc.17 backup there resets a routine that has a trainer in it. A damaged value falls back to the default routine |
| `saved_routines` | 2.0.0 | The routines of **My routines**, a JSON list of up to 20, each with only its name, days, and items. From 2.3.0, those in use beside the first are here too, with `beside`, a number from 1 to 5 (`Settings.besideRoutines`). Version 2.3.0 uses the first two of them beside `routine`, and keeps the rest as saved routines. Earlier versions skip that field and have them as saved routines, so nothing is lost there, and a backup from such a version brings them back as saved |
| `trainer_results` | 2.0.0 | How each trainer's last round went. `Conjugation=8/10@20444` is 8 out of 10 on that study day (days since 1970), and `;` separates the trainers. What can't be read is left out |

A restore also checks every number (`Settings.sanitized`), so a damaged file can't set a value the app can't use, such as a day that starts at hour 30.

## The backup file

`Backup.kt` in core defines the file, and `BackupFile` reads and writes the JSON on every platform.

**Export backup** writes `ouilearn-<date>.ouilearn`, and automatic backups write `ouilearn-<tag>-auto-<date>.ouilearn`. A beta writes `ouilearn-beta-<date>.ouilearn` and `ouilearn-beta-<tag>-auto-<date>.ouilearn`.

The tag is four letters and digits that a device picks when it first saves into a folder (`Settings.autoBackupTag`, key `auto_backup_tag`), so devices that save into the same synced folder keep their own files. Automatic backups delete and replace only files with their own tag, and the newest seven of those stay. A tag that starts with a digit belongs to a device that lost its database or its settings. It never counts files without a tag as its own. Up to 2.0.1 the names were `ouilearn-auto-<date>.ouilearn`. Files with such a name from before the device's first one with a tag count as its own until it has seven new ones, and go as those come. Later ones come from a device that still has an older version and are left alone. A device gets a new tag when it is reset, when another folder is chosen, when Android no longer lets it write to the folder, as on a new phone set up from the old one, and after a [damaged database](#when-the-database-is-damaged) was set aside. The files with its earlier tag then stay until someone deletes them. The tag stands before `auto` because older versions delete every file that starts with `ouilearn-auto-`.

- Without a password, the file is UTF-8 JSON, gzipped (`BackupFile.isGzipped`: the bytes `1F 8B` first). That is about an eighth of the size for a long history. With a password, the JSON is compressed and encrypted, as described below.
- Readers from 1.1.0 take the JSON both gzipped and plain. Versions before 1.1.0 refuse a gzipped file, either as not a backup or as one made by a newer version.
- **Compress backups** (`compress_backups`) is on by default. With it off, exports and automatic backups alike are plain JSON, which any version restores and any text editor opens. Encrypted backups are compressed whatever the setting says.
- Readers accept up to 256 MB of JSON (`BackupFile.MAX_JSON_BYTES`), as a file or once decompressed. At about 140 bytes a review, that is well over a million reviews.
- On Android and the desktop, the JSON is written straight into the file and read as it is unpacked, never held as one string, so a phone with little memory can back up and restore years of reviews. A restore writes the cards and reviews 500 at a time, still in one transaction.
- A byte-order mark in front of the JSON, which some text editors add when they save a file again, is skipped.
- A file is told from a backup by its first bytes (`BackupFile.looksLikeBackup`) before any more of it is read, and anything else is refused as not a backup. A gzipped file passes that test whatever it holds, so it is checked again once its first bytes are unpacked (`BackupFile.looksLikeJson`), before the rest of it is.
- A backup that can't be read is told from a file that never was one (`BackupException`). `Damaged` is for an empty file, a damaged or cut gzip or encrypted file, and JSON that stops or breaks after the name of the format. `Newer` is for a higher `version`. Each has its own message, since the learner can copy the file again or update the app.
- Days of study outside 1970–2243, which only a damaged file has, are left out.
- An export that has been asked for is finished even when the screen that asked closes, so the chosen file is never left empty.
- On the desktop, every backup and export is written beside its place under another name and moved there once it is whole (`PathFiles`). So saving over an older backup on a full disk leaves the older one as it was. The bytes are on the disk before the file is moved, so a power cut can't leave an empty file under the name of a backup.

### Automatic backups

An automatic backup is written under a temporary name first, and the day's earlier one is only deleted once the new one is complete.

The app may hold no progress, as after a reset or a new install: no card studied or marked, no note of either kind, no card of the learner's own, no lesson score, and no practice count (`BackupManager.hasProgress`). It then writes no automatic backup into a folder that already has one. An empty backup there would replace the day's earlier file and push the oldest of the seven out. A folder with no automatic backup still gets a first one.

### What the file holds

| Field | Type | Since | Holds |
| --- | --- | --- | --- |
| `format` | text | 0.1.0 | Always `ouilearn-backup` |
| `version` | number | 0.1.0 | The format version: 2 with free notes, and 1 without |
| `createdAt` | milliseconds | 0.1.0 | When the backup was made |
| `appVersion` | text | 0.1.0 | The version of the app that made it |
| `cards` | list | 0.1.0 | Every card that is not new, or is flagged or has a priority |
| `reviews` | list | 0.1.0 | Every review, oldest first |
| `customEntries` | list | 0.1.0 | The learner's own cards, in the deck format ([CONTENT.md](CONTENT.md)) |
| `settings` | text to text | 0.1.0 | Settings by key, as above |
| `notes` | entry ID to text | 0.1.0 | The learner's notes on words |
| `lessons` | list | 0.3.0 | Each lesson's best run |
| `genderMissed` | list of entry IDs | 0.4.0 | Nouns missed in Le or la, to bring back |
| `activity` | object | 1.0.0-rc.11 | The practice counts behind the points and stars |
| `lessonMarks` | lesson ID to true or false | 1.0.0-rc.12 | Lessons marked done (true) or not done (false) by hand, where that differs from the runs |
| `lessonMarkDates` | lesson ID to milliseconds | 2.0.0 | When each of the `lessonMarks` was made, where that is known |
| `noteDates` | entry ID to object | 2.0.0 | `updatedAt` and `versions` of each note on a word |
| `freeNotes` | list | 2.0.0 | The learner's free notes |
| `trainers` | store name to text to text | 2.3.0 | What the learner chose in each trainer: the values of `gender_practice`, `conjugation_practice`, `phrase_practice`, `small_words_practice`, and `which_tense_practice`. A trainer without choices has none here and starts afresh. A backup without the field leaves the choices on the device as they are |
| `sentencesOut` | list of entry IDs | 2.3.0 | The sentences of passed lessons that were taken out of the cards |

Times are milliseconds since 1 January 1970, UTC.

A **card** has these fields:

- `entryId`
- `direction`: `fr_en`, `en_fr`, or, from 1.0.0-rc.17, `audio_fr` for a listening card. A version that doesn't know a direction skips that card and its reviews.
- `state`
- `step`: the learning or relearning step it is on
- `stability`, in days
- `difficulty`: 1 to 10 once studied
- `due`, `lastReview`, and `introducedAt`, which are times. The last two are left out until the card is first studied.
- `reps` and `lapses`, which are counts
- `flag`
- `priority`: 0, or more when the learner asked for the word: 1 when it came with a list, 2 when it was added by itself. Moving up a level also gives 1 to the English to French card of each word started. Before 2.1.0 all of these were 1, and `EarlierAsks` turns those of the words asked for into 2, once

A **review** has `entryId`, `direction`, `reviewedAt`, `rating`, `stateBefore` (the card's state just before it), `intervalMinutes` (the interval it gave), and `durationMs` (how long the answer took, up to two minutes, and from 2.1.1 without the time the app was in the background).

A **lesson** has `id`, `correct` and `total` (the best run), `runs`, `lastRun`, and, from 2.0.0, `doneAt`: when the first run good enough to finish it ended. From 2.3.0 it also has `points`, where an earlier round gave more than the best one. When two histories are joined, the most points of both stay.

A **free note** has these fields:

- `id`, `title`, and `text`
- `kind`: `Written`, `Kept` for a sentence or a verb the learner kept, with the French as its title, `Pasted` for a text shared from another app, or, from 2.0.0-beta.2, `Text` for a text of the learner's own in Reading and `Course` for a routine in weeks, in the lines described under [The learner's own texts](#the-learners-own-texts) and [Routines in weeks](#routines-in-weeks)
- `createdAt` and `updatedAt`, which are times
- `versions`: the times of the earlier texts it grew from, as far as they have been in a backup
- `links`: each with a `kind` and a `targetId`
- `words`: each with an `entryId` and `addedAt`, a time

A free note can be up to 40,000 characters long, and its title 200 (`NoteLimits`). A reader takes ten times that, so that two notes joined into one, or a longer one from a later version, come through whole. It cuts off the rest, because Android can't read a row of more than 2 MB.

The **activity** object has these fields:

- `readingsDone`: the IDs of the passages read or marked read. Marking one not read takes it out.
- `genderRight`: right answers in Le or la
- `conjugationRight`: right answers on the first try in Conjugation
- `expressionsRight`, `constructionsRight`, and `linkingRight`: right answers on the first try in the three phrase trainers, from 1.0.0-rc.17. A backup without them sets them to zero.
- `smallWordsRight`, from 2.3.0: right answers on the first try in Small words. A backup without it has 0.
- `whichTenseRight`, from 2.3.0: right answers in Which tense? on the first try. A backup without it has 0.
- `mistakeDrills` and `situationDrills`: finished rounds
- `goalDays`, from 1.0.1: the study days (epoch days) on which the daily goal was met
- `goalDaysThrough`, from 1.0.1: the last day that the `goalDays` list is complete for
- `restDays`, from 2.0.0: the study days (epoch days) on which the routine asked for nothing, from 2.1.0 also those of a week off
- `restDaysThrough`, from 2.0.0: the last day that the `restDays` list is complete for
- `readingDates`, from 2.0.0: when each passage in `readingsDone` was marked read, where that is known
- `cardsSplit`, from 2.0.0: true once progress has been copied to the cards that were split by region. A backup without it is from before the split, so the copy runs after the restore.
- `asksRaised`, from 2.1.0: true once the words asked for have the priority 2. A backup without it has 1 for them, so `EarlierAsks` runs after the restore.
- `smallWordsKnown`, from 2.3.0: true once the cards for *je*, *avec*, and the other small words have been marked known for a learner whose level was above A1. A backup without it is from before those cards, so `KnownSmallWords` runs after the restore. A new app has it from its first start, before setup asks for a level.
- `pairsSplit`, from 2.1.1: how many of the cards of two phrases have had their progress copied. A backup without it has 0, so the copy runs after the restore.

`goalDays` and `goalDaysThrough` are left out until the app has gone through its reviews once. A backup without `goalDays` has them worked out from its reviews after the restore, with the restored daily goal, as earlier versions did for every day. Counts below zero are read as zero. A backup made before 1.0.0-rc.11 has no `activity`, and restoring it leaves the counts on the phone as they are; before that version a restore set them to zero.

Readers skip fields they don't know and give missing ones their default. A field left out means empty, zero, or null.

### Encrypted files

| Bytes | Holds |
| --- | --- |
| 4 | `OUIB` in ASCII |
| 1 | The container version, 1 |
| 4 | PBKDF2 iterations, big-endian |
| 16 | Salt |
| 12 | AES-GCM nonce |
| The rest | AES-256-GCM ciphertext of the gzipped JSON, with its 16-byte tag at the end |

The key is PBKDF2-HMAC-SHA256 of the password's UTF-8 bytes, with the salt and iteration count from the header, 256 bits long. The app writes 600,000 iterations. Up to 2.0.1 it wrote 310,000. Readers accept 10,000 to 10,000,000 and treat anything else as a damaged file. The four bytes `OUIB` are the cipher's associated data, so a changed header fails to decrypt. A wrong password and damaged encrypted data give the same error.

### Changing the format

- Adding a field: give it a default in `Backup.kt`, so backups without it still load, and leave `version` as it is, since earlier versions skip it. Add a backup made by the new version to `core/src/jvmTest/resources/backups`, a test that reads it, and a row to the table above.
- Never remove or rename a field, or change what one means. A field that stops being used is still read from older backups.
- Raise `version` only for a change that earlier versions would get wrong by skipping what they don't know, such as a field that changes how another one is read. Earlier versions then refuse the file as made by a newer version. The new version still reads every older one. Version 2 is for free notes: an earlier version would leave them out without a word, and out of its next backup too. A backup without them keeps version 1, so it restores in every version.
- Change the container version only for a new kind of encryption. Readers must keep reading version 1.

## Changing the database

The mechanics are in [ARCHITECTURE.md](ARCHITECTURE.md#database-room): bump the version, add a migration, and commit the schema. The rules are these:

- Never drop or empty a table that holds progress, and never use Room's destructive fallback.
- Every schema in `data/schemas` must migrate to the current one. `MigrationTest` builds each with a studied card and a review and checks they survive.
- Moving data from one store to another, as `ProgressMove` does with lesson scores from SharedPreferences into the database, needs code that copies it on the first start. That code must work for learners coming from any earlier version, and it needs a test that the copy is complete. Keep the old store's Android backup rule until no supported version writes it.

## Tests

| Test | Checks |
| --- | --- |
| `MigrationTest` (app) | Every exported schema migrates with its progress |
| `DeckInstallerTest` (data) | A deck update keeps schedules, flags, and notes, and removes only cards nobody touched |
| `IdRegistryTest` (core) | Every ID is recorded, every ID that left is renamed or retired, none comes back, renames lead to content that exists |
| `IdUpdaterTest` (app) | Progress moves from renamed IDs, chains included, and merges as above |
| `CardSplitTest` (core), `CardSplitterTest` (data) | What was learnt on a card that showed two words is on both cards after the update or the restore of an older backup, once, and nothing the learner had is changed |
| `PairSplitterTest` (data) | What was learnt, marked, or noted on a card of two phrases is on both cards after the update from 2.1.0 or the restore of its backup, once. No review is added, a second card with progress of its own keeps it, and Undo takes both marks back |
| `KnownSmallWordsTest` (data) | The cards for small words are marked known once for a learner who was past A1 when they came, also after the restore of an older backup, and stay new for a beginner and in a new app |
| `SameWordTest` (core), `JoinedCardsTest` (data), `TwoCardsPagesTest` (desktop) | Only cards that say the same are offered to be joined, joining keeps every review, note, and mark, and Undo brings both back, with what was done since |
| `PausedCardsTest` (data) | Today asks once about started cards that an update paused, never about those the learner paused, and keeping them leaves their schedule as it was |
| `TrainerChoicesTest` (data) | What was chosen in every trainer goes from one device to another and back, a backup from before 2.3.0 leaves it alone, and a damaged value gives the default. Sentences that were taken out stay out, and a lesson keeps its points, also after a restore that was cut short |
| `ProgressMergeTest`, `IdChangesTest` (core) | The merge rules and reading `ids.json` |
| `NoteMergeTest` (core) | Every row of the table for notes, and three devices that write and restore in any order: none loses a text, and none has one twice |
| `FormDraftsTest` (data) | A draft is there after the app was killed, each page finds its own, nothing is left of what was saved or thrown away, one that is being saved isn't offered, also when its page is left right after Save, and a reset takes them all |
| `DraftsTest` (desktop) | The app closes over a card, a text, a list, and a routine, and starts again on the same files. A card that was saved otherwise since isn't overwritten |
| `DraftAgainTest` (Android) | A card, a checked list, a text from another app, and a step that isn't saved yet are as they were after Android closed the app in the background, and an empty page leaves other drafts alone. A card that waited in its tab has what was written last, and Undo works on a page that was turned |
| `AndroidKeyValueStoreTest` (Android) | The file of the drafts says when it couldn't be written, and is written once it can be |
| `NoteDraftsTest` (data) | What is typed while a save fails, or just before the note closes, is saved, and two editors of one note agree |
| `MyNotesTest` (desktop) | A note written beside a lesson, on a word, or just before the app closes is there again, and Undo brings back one that was emptied |
| `NotesTest` (data) | Free notes and notes on words are saved, deleted, and put back, and the notes of a backup are taken and taken back |
| `CourseFormTest` (core), `CoursesTest` (data), `CoursePagesTest` (desktop) | A routine in weeks comes back as it was from its message and its note, each wrong line is named, and using another week keeps the streak, the saved routines, and a week the learner changed |
| `RoutinesInUseTest` (core and data), `SeveralRoutinesTest` (desktop) | Several routines in use are saved and read again, a version before 2.3.0 has them as saved ones, each step is asked for once, and pausing, putting first, and Undo lose none |
| `OwnTextFormTest` (core), `OwnTextsTest` (data), `OwnTextPagesTest` (desktop) | A text of the learner's own comes back as it was from its message and its note, a message with mistakes names each one, and deleting a text or using a routine that brings one can be undone |
| `DatabaseUpgradeTest` (data) | A database from an earlier version opens on the desktop's driver with its progress, and one that can't be updated on a full disk stays as it was |
| `BackupFormatTest` (core) | Backups from every version load, also behind a byte-order mark, and so do the encrypted layout and gzipped and compressed backups. Newer fields are skipped, and a newer format is refused |
| `BackupManagerTest` (data) | A restore brings back everything and wipes the password, even when it fails. Notes that the backup doesn't have stay. An export finishes when its screen closes, and a long history restores quickly while a screen is open. Also **Compress backups** on and off, what counts as progress, and the setting names in backups |
| `DesktopBackupsTest` (desktop) | An app with nothing studied leaves the automatic backups in its folder alone |
| `PathFilesTest` (desktop) | A file is written whole, and a write that fails leaves the older file as it was |
| `DeviceBackupTest` (app) | A database too large for Android's backup goes packed and comes back the same, with its indexes, also when the first try to unpack it fails. A damaged or left-over copy never replaces the learner's database, and a late restore keeps what was studied before it |
| `ProgressJoinTest` (data) | Two histories become one, and adding one twice changes nothing |
| `FullDiskTest`, `ProgressWriterTest` (data) | On a full disk, answers, marks, notes, own cards, and settings wait and are saved once, in order, a restore that fails loses nothing, and a backup says when it lacks the latest changes |
| `DeviceFullTest` (data and app), `DeviceFullPageTest` (desktop) | A start with no room says so, loses nothing, and opens the same files once there is some. Reminders, backups, and the widget wait for that too |
| `DatabaseFileTest` (data), `DamagedDatabaseTest` (app), `StartProblemTest` (desktop) | A damaged database stays until the learner chooses, is set aside whole, and doesn't cost the backups made before. One that is locked, badly connected, or from a newer version isn't taken for damaged, and an index that doesn't fit its table is made again, also before an update |
| `DamagedDatabaseTest` (data) | Damage of many kinds costs only the rows it covers, what is missing is said, and a whole file gives the same rows as SQLite |
| `RescueTest` (data), `DamagedDatabaseTest` (app) | What can still be read is what the app goes on with. The damaged file stays as it was, and a rescue that is stopped, runs out of room, or can't move a file loses nothing |
| `StudyFlowTest` (ui), `UnsavedNoticeTest` (desktop) | A study session waits for its answer to be saved, and the notice says what happened until it is |
| `ProgressMoveTest` (app) | Lesson scores, missed genders, and practice counts from the preferences files arrive whole in the database, once |
| `StoredNamesTest` (core and data) | The stored names above |

[MAINTAINING.md](../MAINTAINING.md#every-release) has the release steps that go with these.
