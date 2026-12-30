# Backups from every version

Each file here is a backup as that version of OuiLearn wrote it. `BackupFormatTest` checks that the
current code still reads every one of them, so a learner can restore a backup from any version.

Never edit or delete these files. When a release changes what backups hold, add a backup made by
that release, and a test for what it adds. The encrypted one uses the password
`correct horse battery staple`.

`1.0.1-gzipped.ouilearn` is `1.0.1.ouilearn` gzipped outside the app, so each platform is tested
on gzip it didn't write itself. `1.1.0.ouilearn` is gzipped, since 1.1.0 gzips a backup without a
password unless **Compress backups** is off. Its settings hold `compress_backups`. `1.2.0.ouilearn`
holds `strict_accents_search`, `gender_advanced_exceptions`, and `declined_offers`, and cards for
« deux » and « et quart ».

`2.0.0-notes.ouilearn` has free notes, so its `version` is 2 and versions before 2.0.0 refuse it. It
is plain JSON.

`2.0.0-beta.2.ouilearn` has a text of the learner's own and a routine in weeks with its first week in
use, which are free notes of the kinds `Text` and `Course`. It is plain JSON too.

`2.1.1.ouilearn` has the cards of « avoir chaud » and « avoir froid », and says that cards of two
phrases have been split (`pairsSplit`). It also holds what 2.1.0 added: `asksRaised` and the settings
`show_explicit_meanings`, `easier_follows_pace`, and `follow_fold`. It is plain JSON.

`2.3.0.ouilearn` has cards for small words (« je », « chez »), and says that they were marked for a
learner past A1 (`smallWordsKnown`). It also holds the right answers in Small words
(`smallWordsRight`) and in Which tense? (`whichTenseRight`), and the settings `share_phrases`,
`finished_levels`, `culture_open`, and `mix_levels`. A second routine is in use beside the first
(`saved_routines`, with `beside`). The choices in each trainer are in it (`trainers`), a lesson
whose better run was shorter and gave fewer points (`points`), and a sentence that was taken out of
the cards (`sentencesOut`). It is plain JSON.
