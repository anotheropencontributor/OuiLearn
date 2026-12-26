# Contributing to OuiLearn

Reviews, bug reports, suggestions, and pull requests are welcome, and so are automated reviews. Every submission is held to the same standard, and a person has to stand behind it.

OuiLearn is written and maintained by Adil Amarsi.

## The basics, for everyone

1. A person answers for it. Each issue, review, or pull request needs a human who can be reached about it through the GitHub account that opened it, and who will answer follow-up questions. Fully automated submissions with nobody behind them will be closed.
2. Explain what it does and where it fits. Name the screen or feature, the file and function (`ui/src/commonMain/kotlin/.../StudyViewModel.kt`, `showNext()`), what is wrong or missing, and what your change or suggestion would do. Say in one sentence why that is the place for the fix. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) maps the code.
3. Make it checkable. For a bug: the steps to reproduce it, what you expected, what happened, the app version (Settings → Help and about → About OuiLearn), and the Android or iOS version or the desktop system. For a suggestion: who it helps and how you'd know it works.
4. Keep it focused. One bug or one idea per issue or pull request. Small pull requests get reviewed sooner.

## Pull requests

- Licence and responsibility: by opening a pull request you confirm that you have the right to submit the work and that it can be released under the [GNU GPL v3](LICENSE) with its [App Store permission](APP-STORE-PERMISSION.md) (code) or [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE) (card content). Sign off each commit to say so, following the [Developer Certificate of Origin](https://developercertificate.org/). `git commit -s` adds the `Signed-off-by:` line. You stay responsible for what you submit, including any part a tool produced. Read it, understand it, and don't paste in code you couldn't explain.
- Source file notices: every Kotlin and Python file of ours starts with the copyright and licence notice. `python3 tools/license_headers.py` adds it to a new file, and CI checks it. Your contribution comes under the same terms, including the notice's text and data mining reservation. If you write a large part of a file, you may add your own copyright line under the first one. Files in `tools/` that hold lessons, texts, or corrections to cards get a CC BY-SA 4.0 notice instead, from the list `CONTENT` in the same script. [docs/LICENSING.md](docs/LICENSING.md) shows which licence covers what.
- No copied code or content under an incompatible licence. If a sentence or a meaning comes from somewhere else, say from where in the pull request. New libraries must be GPL v3 compatible, and CI checks this (`tools/check_licenses.py`).
- Tests and CI: CI must pass. It runs the generated-file and repository checks, the `core`, `data`, `ui`, and `desktop` tests, the app's unit tests, debug and release builds, and lint. Add or update a test when you fix a bug in the scheduler, answer checking, backups, decks, or migrations.
- Translations: every new interface string needs its French version in `ui/src/commonMain/composeResources/values-fr/strings.xml`. Use a non-breaking space before `: ; ? !` and inside « », and ’ for apostrophes. [MAINTAINING.md](MAINTAINING.md#interface-strings) lists the files generated from it.
- Docs: if your change alters how something works, update the doc that describes it in the same pull request. [MAINTAINING.md](MAINTAINING.md#documentation) says which doc covers what.
- Keep progress: a change must never lose a learner's cards or history. Database changes need a Room migration, an id that leaves the content needs an entry in `deck/ids.json`, and backup fields are only ever added (see [docs/DATA.md](docs/DATA.md)).
- Keep shared code portable: logic that isn't about one platform belongs in `core/src/commonMain`, which can't use Java or Android APIs (see [docs/PORTING.md](docs/PORTING.md)).

## Card corrections

Use **Report a problem with this card** in the app, or open a *Card correction* issue. Say what is wrong, what it should be, and a source if you have one (Le Robert, Larousse, Usito for Québec, Wiktionnaire). How fixes are made is in [docs/CONTENT.md](docs/CONTENT.md).

## Automated reviews

An automated review should:

- point to a file and line, and quote the code it is about;
- say what would go wrong, for whom, and how likely it is;
- keep real bugs apart from style preferences;
- propose a fix, or say that it has none.

Long lists of generic advice ("consider adding error handling") will be closed. The person who posts the review should have read it and be ready to discuss it.

## Conduct

Be kind and assume good faith. Disagreement about code is fine, but personal attacks are not. Participation in this project is governed by the [Code of Conduct](CODE_OF_CONDUCT.md).
