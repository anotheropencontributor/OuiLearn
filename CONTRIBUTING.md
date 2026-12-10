# Contributing to OuiLearn

Reviews, bug reports, suggestions and pull requests are welcome, whether you wrote them yourself or with the help of an AI tool. Automated AI reviews are welcome too. Whatever made it, every submission is held to the same standard, and a person has to stand behind it.

OuiLearn is written and maintained by Adil Amarsi.

## The basics, for everyone

1. **A person answers for it.** Each issue, review or pull request needs a human who can be reached about it (through the GitHub account that opened it) and who will answer follow-up questions. Fully automated submissions with nobody behind them will be closed.
2. **Say if AI helped.** Note it in the description, for example "Found with an AI code review, checked by me" or "Code drafted with an AI assistant, tested on my phone". This isn't held against anyone; it tells the reviewer what to double-check.
3. **Explain what it does and where it fits.** Name the screen or feature, the file and function (`app/src/main/kotlin/.../StudyViewModel.kt`, `showNext()`), what is wrong or missing, and what your change or suggestion would do. One sentence on why it's the right place for the fix helps a lot. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) maps the code.
4. **Make it checkable.** For a bug: the steps to reproduce it, what you expected, what happened, and the app and Android versions (Settings → About OuiLearn). For a suggestion: who it helps and how you'd know it works.
5. **Keep it focused.** One bug or one idea per issue or pull request. Small pull requests get reviewed sooner.

## Pull requests

- **Licence and responsibility.** By opening a pull request you confirm that you have the right to submit the work and that it can be released under the [GNU GPL v3](LICENSE) (code) or [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE) (card content). Sign off each commit to say so, following the [Developer Certificate of Origin](https://developercertificate.org/): `git commit -s` adds the `Signed-off-by:` line. You stay responsible for what you submit, including any part an AI tool produced: read it, understand it, and don't paste in code you couldn't explain.
- **Source file notices.** Every Kotlin and Python file of ours starts with the copyright and licence notice; `python3 tools/license_headers.py` adds it to a new file, and CI checks it. Your contribution comes under the same terms, including the notice's paragraph on AI ([AI-TRAINING.md](AI-TRAINING.md)). If you write a large part of a file, you may add your own copyright line under the first one.
- **No copied code or content** under an incompatible licence. New libraries must be GPL v3 compatible; CI checks this (`tools/check_licenses.py`).
- **Tests and CI.** CI must pass: core tests, app unit tests, debug and release builds, and lint. Add or update a test when you fix a bug in the scheduler, answer checking, backups, decks or migrations.
- **Translations.** Every new interface string needs its French version in `app/src/main/res/values-fr/strings.xml`. Use a non-breaking space before `: ; ? !` and inside « ».
- **Docs.** If your change alters how something works, update [docs/DESIGN.md](docs/DESIGN.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/CONTENT.md](docs/CONTENT.md) or [docs/DATA.md](docs/DATA.md) in the same pull request.
- **Progress is sacred.** A change must never lose a learner's cards or history. Database changes need a Room migration, an id that leaves the content needs an entry in `deck/ids.json`, and backup fields are only ever added; see [docs/DATA.md](docs/DATA.md).
- **Keep shared code portable.** Logic that isn't about Android belongs in `core/src/commonMain`, which can't use Java or Android APIs; see [docs/PORTING.md](docs/PORTING.md).

## Card corrections

Use **Report a problem with this card** in the app, or open a *Card correction* issue. Say what is wrong, what it should be, and a source if you have one (Le Robert, Larousse, Usito for Québec, Wiktionnaire). How fixes are made is in [docs/CONTENT.md](docs/CONTENT.md).

## Automated and AI reviews

Automated reviews are useful when they are specific. A good one:

- points to a file and line, and quotes the code it is about;
- says what would go wrong, for whom, and how likely it is;
- separates real bugs from style preferences;
- proposes a fix, or says plainly that it doesn't have one.

Long lists of generic advice ("consider adding error handling") will be closed. The person who posts the review should have read it and be ready to discuss it.

## Conduct

Be kind and assume good faith. Disagreement about code is fine; personal attacks are not. Participation in this project is governed by the [Code of Conduct](CODE_OF_CONDUCT.md).
