# Maintaining OuiLearn

Checklists for each release and for regular upkeep: dependencies every few months, the Android SDK once a year, and the word data every year or two.

## Every release

1. CI is green on `main`. It runs:
   - the repository checks
   - the `core` tests: the scheduler, answer checking, backups from every version, every bundled deck, and every content ID
   - the `data` tests: deck updates and restores keep progress
   - the `ui` and `desktop` tests
   - the app's unit tests: every database migration keeps progress, progress follows renamed IDs, and the layout check
   - debug and release builds, and lint
2. Progress carries forward: no update may lose anything a learner has done ([docs/DATA.md](docs/DATA.md)). Before tagging, check:
   - `python3 tools/update_ids.py` reports nothing: every id that left the content is renamed or retired in `deck/ids.json`.
   - A database change has its migration and committed schema, and `MigrationTest` covers it.
   - A new backup field has a default, and a backup made by this version is in `core/src/jvmTest/resources/backups` with a test that reads it.
   - No stored name, setting key, or backup field was renamed (`StoredNamesTest` and `BackupFormatTest` fail if one was).
3. Bump the version in `app/build.gradle.kts`. `versionCode` goes up by one, and `versionName` follows [semantic versioning](https://semver.org/). A release of fixes only raises the last number (1.0.1), and one with new features or content raises the middle one (1.1.0). A version with a suffix, such as 1.0.0-rc.1, is published as a pre-release, and one with `-beta` in it keeps apart from the installed app ([Betas](#betas)). The desktop packages take both from this file.
4. Write the changelog: the full list in `CHANGELOG.md`, and a short version in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and `fr-FR/changelogs/<versionCode>.txt` (plain sentences, under 500 characters, since F-Droid shows it to users). `python3 tools/check_store_text.py`, which CI also runs, checks this limit, the limits of the titles and descriptions, the Microsoft Store listing in `desktop/packaging/store/listing/`, and the no-break spaces of the French text.
5. Update the store text in `fastlane/metadata/android/en-US/` and `fr-FR/` if features changed. The Microsoft Store listing is in `desktop/packaging/store/listing/`.
6. Release from the Actions tab. Open Actions › Release › Run workflow, keep `main` as the branch, type the version from `app/build.gradle.kts` (such as `1.0.1`), and run it. Pushing a tag `v<version>` runs the same workflow on the tagged commit. Publishing the draft makes its tag, which starts the workflow once more. That run sees the release is out and ends after its first job, without building anything.
   - It checks that the version matches `versionName` and has a `CHANGELOG.md` entry, and that `versionCode` is above the last published release's, if there is one. It also checks that no release under the tag `v<version>` is published, and that an existing tag of that name is on the commit it builds.
   - Then it waits for CI to pass on that commit, so it can be started as soon as the pull request is merged. It stops if CI fails there, has no run on it after five minutes, or is still running after an hour.
   - It builds, from that commit and at the same time, the signed APK and Google Play bundle, the desktop packages, and the unsigned iPhone and iPad app. The release builds the `.ipa` alone and runs no tests. CI already runs on each pull request and on each push to `main`, and the iOS tests run on those that change what the iOS app is built from. The iOS layout check runs on `main` only, after the merge, and so does the iOS package when the iOS app or the build files change. Look at their results before you publish the draft.
   - It saves a draft release titled `OuiLearn v<version>`, marked as a pre-release when the version has a suffix. The draft has the APK, the Linux `.flatpak`, `.deb`, and `.rpm`, the Windows `.msi` and portable `.zip`, and the macOS `.dmg`, each named `OuiLearn-<system>-<tag>` and with its `.sha256`. The Google Play `.aab`, the Microsoft Store `.msix`, and the unsigned iOS `.ipa` start with `StoreUpload-`, so they come after the downloads. A pre-release goes to no store, so its draft leaves those three out.
   - It attaches the install guide. `tools/build_install_guide.py` makes `docs/INSTALL.md` and `docs/INSTALL.fr.md` into single web pages (`OuiLearn-Install-Guide-en-<tag>.html` and `-fr-`), and the `vX.Y.Z` of the example file names becomes the tag. Python-Markdown is pinned by hash in `tools/install_guide_requirements.txt`.
   - It attests every file: GitHub keeps a signed record that this workflow built it from that commit, which `gh attestation verify` checks ([docs/INSTALL.md](docs/INSTALL.md#checking-who-made-it)).
   - The notes have three parts, each under its own heading. `Downloads` is a table of what to install on each device, with the Microsoft Store for Windows, then the files, phone and installers first, and a link to the install guide. The table sets the order because GitHub lists the files by name. `What's new in <tag>` (such as `v1.0.1`) is the version's `CHANGELOG.md` entry, its sections one heading level down. `Pull requests since <previous tag>` is GitHub's list of pull requests merged since the last published release. A version without a suffix lists them since the last one without a suffix. The notes of a pre-release start by saying that it is for testing, with a link to the last finished version, and leave out the Microsoft Store. The first release published in the repository has no earlier one to compare with, so its notes stop after the changelog entry.
   - If anything fails to build, no draft is saved or changed. Running it again for the same version replaces the draft's files and keeps its notes.

   Read the draft under Releases, edit the notes if you like, and publish it. The tag is made on the built commit when you publish. For a version without a suffix, leave **Set as the latest release** ticked, so the Releases page and its `releases/latest` link lead to it. Immutable releases are enabled in this repository. A published release and its tag can't be changed, a deleted release's tag name can't be used again, and a release takes no files once it is published. Never publish one before its files are attached.
7. Stores: where the app is listed, upload the release's `StoreUpload-OuiLearn-GooglePlay-<tag>.aab` to Google Play with the same release notes ([docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md)). Upload `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` to the Microsoft Store in the same way ([docs/MICROSOFT_STORE.md](docs/MICROSOFT_STORE.md)).
8. Install the release APK over the previous one on a real phone and check your progress is still there. To try the minified build before tagging, take CI's `ouilearn-release-unsigned` artifact and sign it with a throwaway key, or install it with `adb install` on an emulator.
9. Desktop packages: the Release workflow builds and attaches them, with their version taken from `app/build.gradle.kts`. Before a release, run **Desktop packages** from the Actions tab on the release's branch, install one of its packages over the previous one, and check your progress is still there. The release notes link [docs/INSTALL.md](docs/INSTALL.md) on their own. When an installer, a system's warning, or a data folder changes, update `docs/INSTALL.md` and `docs/INSTALL.fr.md` together.

### Betas

A beta, such as 2.0.0-beta.1, is for changes that the last finished version can't undo, such as a new database version. Anyone can try one and go back, because a version with `-beta` in its name never opens the progress of the normal app:

| Where | What a beta uses | The rule | Its test |
| --- | --- | --- | --- |
| Android | An ID ending in `.beta` and the name **OuiLearn beta**, so it installs beside the normal app | `app/build.gradle.kts` | `ManifestTest` |
| Desktop | A data folder ending in `-beta`, the portable Windows version's too | `DataFolder` | `DataFolderTest` |
| Backup files | Names starting with `ouilearn-beta-`, so both can save to one folder | `backupPrefix` | `DesktopBackupsTest`, `SchedulesTest` |
| Windows installer | A number between the last version and the next: 2.0.0-beta.1 installs as 1.99.1 | `desktop/build.gradle.kts` | `InstallerVersionTest` |

- On a computer a beta takes the program's place and leaves its data folder alone. Only the Microsoft Store copy has the same folder in every version, and the Store gets no betas.
- The version without a suffix is the normal app again. It updates the last finished version, and a backup brings over what was done in the beta.
- Only a beta of a new major version (X.0.0) has an installer number of its own. `InstallerVersionTest` fails for any other pre-release, whose number would be the finished version's.
- The Store copy and an installed beta have the same name on Windows, and uninstalling the Store copy deletes its progress. So the steps in the changelog send people with the Store copy to the portable version.
- Each beta has a higher `versionCode` than the one before, and so does the release that follows. A fix release of the older version made in between needs a higher one too.
- The changelog entry of a beta says how to try it and how to go back. The entries of all the betas become one for the finished version, which says how to bring a beta's progress over.

### Signing keys

- The keystore and its passwords live only in the repository secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) and in your own offline backup. In the Release workflow only the `sign` job gets them. It checks out no code and runs only `apksigner` and `jarsigner`, so no test, library, or Gradle plugin can read them.
- Keep two offline copies of `release.jks` and its passwords (for example a password manager and an encrypted USB stick). If the key is lost, existing users cannot update; they would have to uninstall and lose progress unless they exported a backup first.
- The `sign` job stops if the APK's certificate isn't the one earlier releases have. Its SHA-256 is in `release.yml`, `docs/INSTALL.md`, and `docs/INSTALL.fr.md`. `keytool -list -v -keystore release.jks` shows it for your own copy, with colons.
- `--alignment-preserved true` stays in the `apksigner` command. Without it `apksigner` moves files inside the APK, and the signature no longer fits F-Droid's own build. To check a change to that job, copy the signature of a signed APK onto the unsigned one with [apksigcopier](https://github.com/obfusk/apksigcopier) and run `apksigner verify` on the result.
- Never commit `release.jks` or `keystore.properties`; both are in `.gitignore`.
- If the key leaks, generate a new one, rotate the secrets, and tell users in the release notes. Android will not accept an update signed with a different key, so everyone has to reinstall.

## Interface strings

The interface strings are Compose Multiplatform resources in `ui/src/commonMain/composeResources`, not in `app/src/main/res`. Write placeholders numbered (`%1$s`, `%2$d`) and apostrophes as they are, without a backslash.

- English (`values/strings.xml`) is British English, with curly quotes (“ ”) and apostrophes (’). `tools/check_repo.py` fails on straight ones.
  - The American and Canadian copies (`values-en-rUS`, `values-en-rCA`) are generated with `OUILEARN_WRITE_STRINGS=1 ./gradlew :core:jvmTest --tests '*EnglishStringsTest*'`, and `:core:jvmTest` fails while they are out of date. They hold only the strings their spelling changes. Every other string comes from `values`.
  - `tools/build_android_strings.py` still gives Android's own copies every string, plus a British `values-en`. Android takes the phone's language in another region before the default folder. Without `values-en`, a phone in English (UK) would read the Canadian copy, and one in English with no country the American copy.
  - A spelling the converter misses goes in the table in `core/english/EnglishSpelling.kt`.
- French (`values-fr/strings.xml`) needs every string; `tools/check_repo.py` fails on a missing one. Use a non-breaking space before `: ; ? !` and inside « », and ’ for apostrophes.
- Québec French (`values-fr-rCA`) is generated by `python3 tools/build_quebec_strings.py`. It drops the space before `? ! ;` and swaps France words for Québec ones (week-end → fin de semaine, e-mail → courriel).
  - It holds only the strings those change, about fifty. Every other string comes from `values-fr`, and `tools/build_android_strings.py` and `tools/build_ios_strings.py` fill the Android and iOS copies from `values-fr` as well.
  - Add new swaps to the list at the top of the script. CI fails while the file is out of date.
- Android's copies: when the app's own Android code (notifications, shortcuts, the widget) or its resource files use a string, run `python3 tools/build_android_strings.py` to copy it into `app/src/main/res`. CI fails while the copies are out of date. Never edit the strings in `app/src/main/res` by hand.
- iOS's copies: iOS reads the names of the Shortcuts actions, their spoken phrases, and the backup file type's name from `ios/App/<language>.lproj`. It reads the Today widget's name and description from `ios/Widget/<language>.lproj`. After changing one of those strings, or naming a string in the Swift code, run `python3 tools/build_ios_strings.py`. CI fails while the copies are out of date. iOS has one English for them, so the script refuses a string whose American or Canadian spelling differs.
- Desktop wording: a string that tells people to tap something needs a `_click` version, listed in `ui/components/PointerWording.kt`. `PointerWordingTest` fails without one.

## What else CI checks

- Licences: every library in the release APK and in the desktop packages must be under a licence compatible with GPL v3 (`tools/check_licenses.py`). The bundled decks must stay CC BY-SA 4.0, and every source file of ours must start with its copyright and licence notice (`tools/license_headers.py --check`). If a library is flagged, read its licence before adding it. Record a manual decision in `tools/license_overrides.tsv` only when the POM is missing or unclear. The App Store permission is written twice, at the end of `LICENSE` (which the desktop packages include) and in `APP-STORE-PERMISSION.md`, and `tools/check_repo.py` checks that the two match.
- Permissions: `ManifestTest` reads the manifest as Android gets it, merged with every library's. It fails if the app asks for a permission that [PRIVACY.md](PRIVACY.md) doesn't list, `INTERNET` above all. It also fails if a library adds a component that other apps can start without a system permission. `tools/check_repo.py` checks the app's own manifest for `INTERNET` before the build.
- Layout: `LayoutCheckTest` draws the main screens in English, French, and Québec French, on a phone at two text sizes and on tablets held both ways, some in the dark theme. Its report lists text cut short with an ellipsis or broken mid-word. The report is printed in the CI log, and kept with the screenshots as the `layout-check` artifact.
- Code scanning: CodeQL (`.github/workflows/codeql.yml`) reads the workflows on each pull request and each push to `main`, and once a week. Its alerts are under the Security tab, in Code scanning. It doesn't read the Kotlin code yet: CodeQL supports Kotlin up to 2.4, and the build uses 2.5. Once a CodeQL release supports the build's Kotlin version, adding `java-kotlin` to the workflow's languages needs a build step that compiles the modules. CodeQL reads Kotlin while the compiler runs, and it only sees a compiler that runs inside Gradle (`-Pkotlin.compiler.execution.strategy=in-process`), not in the Kotlin daemon.
- First-install time: the log prints how long a first install spends reading and parsing the bundled decks, writing them to the database, and parsing `forms.json` (`FirstInstallTimingTest`). The times come from the build machine, so compare them between builds rather than reading them as a phone's.

## Every few months: dependencies

Dependabot (`.github/dependabot.yml`) opens grouped pull requests each month for Gradle libraries, GitHub Actions, and Python-Markdown. A new version waits a week first, in which a harmful one is mostly found. Security updates come at once. Merge them when CI is green.

The workflows name each action by its full commit, with the version in a comment beside it (`actions/checkout@3d3c… # v7.0.1`), so a tag that is moved later cannot change what runs. Dependabot updates the commit and the comment together. An action added by hand is written the same way.

Some things Dependabot does not handle well:

| What | Where | How to check |
| --- | --- | --- |
| Gradle wrapper | `gradle/wrapper/gradle-wrapper.properties` | [gradle.org/releases](https://gradle.org/releases/). Run `./gradlew wrapper --gradle-version X --gradle-distribution-sha256-sum <sha>` so the checksum stays pinned. |
| Android Gradle Plugin | `gradle/libs.versions.toml` (`agp`) | [AGP release notes](https://developer.android.com/build/releases/gradle-plugin). Major versions can change the DSL; read the migration notes. `installProfileRelease` in `app/build.gradle.kts` uses the plugin's own profile classes, which an update can move. If they are gone and nothing takes their place, the task can be dropped: the app then only starts slower until the first night. |
| Kotlin and KSP | `kotlin`, `ksp` in the catalog | Since KSP 2.3.0, KSP has its own version numbers and works with any Kotlin from 2.2 on, so the two can be updated separately. The multiplatform plugin that builds `core` shares the `kotlin` version. |
| Compose BOM | `composeBom` | One version pins all Compose libraries. Watch for deprecations in the build log. `SteadyClock.kt` in the app sets the clock of the animations through a call that Compose marks as internal, which an update can change. If it goes and nothing takes its place, the file and its line in `OuiLearnApp` can be dropped: animations then follow the real time. |
| Robolectric | `robolectric` | Needed for app unit tests; new Android versions need a newer Robolectric. |
| kotlinx.coroutines and R8 | `coroutines`, `agp` | Dependabot's `kotlin` group takes coroutines, and its `androidx` group takes AGP, which brings R8. The release build fails if the keep rule for reproducible builds stops matching. It can't see another method that R8 starts optimising differently from run to run, so before merging, rerun R8 ten times or more and compare the dex, as [F-Droid](#f-droid) describes. |
| Gradle setup in CI | `.github/actions/android/action.yml` | Keep `cache-provider: basic` and `cache-disabled: true` on `gradle/actions/setup-gradle`. Since v6 its default cache is proprietary, and the MIT-licensed basic one also saves after a failed build. The `actions/cache` steps after it keep Gradle's downloads instead, one entry for each workflow and system, saved only by a job on `main` that passed. The iOS layout check and package jobs pass `gradle-cache: restore`, which never saves, and start from the entry the iOS tests saved. They take the folder from `GRADLE_USER_HOME`, which setup-gradle puts on another drive on Windows. |
| XcodeGen | `.github/actions/ios/action.yml` | [Its releases](https://github.com/yonaskolb/XcodeGen/releases). Change the version and the checksum together: `shasum -a 256 xcodegen.zip` on the downloaded file. |
| Linux build system | `ubuntu-24.04` in `.github/workflows/desktop.yml` | The `.deb` asks for the libraries of the Ubuntu it was built on, so it installs on that version or later. When moving it up, change the systems named in `docs/INSTALL.md`, `docs/INSTALL.fr.md`, and the downloads table in `.github/workflows/release.yml`. |
| Flatpak runtime and eSpeak NG | `desktop/packaging/flatpak/` and the `flatpak install` line in `desktop.yml` | The Freedesktop runtime's version is in both files. eSpeak NG and pcaudiolib are pinned by tag and commit; take the commit from `git ls-remote` when changing a tag. |

After updating, read the deprecation warnings in the CI log as well as the result.

## Once a year: Android SDK

Google Play requires a recent `targetSdk`, and F-Droid users expect it too.

1. Check the [Android release notes](https://developer.android.com/about/versions) for the new API level and behaviour changes (for this app, usually notifications, background work, storage, and permissions).
2. Update `androidCompileSdk`, `androidCompileSdkMinor`, and `androidTargetSdk` in `gradle/libs.versions.toml`, which `app`, `data`, and `ui` all read, and the `sdkmanager` line in `.github/actions/android/action.yml` (`platforms;android-XX` and `build-tools`), which every workflow that builds Android code uses.
3. Run the app on an emulator with the new version: first launch, a study session, reminders, and backup and restore.
4. Keep `androidMinSdk` at 26 unless a library forces a change; raising it drops users.

## Every year or two: word data

The frequency deck comes from two sources.

### Lexique

- What: frequencies, lemmas, and genders for about 190,000 French word forms, from a corpus of subtitles. Made by Boris New, Christophe Pallier, and colleagues.
- Where: [lexique.org](http://www.lexique.org), in `Lexique415.zip`. The file used is `Lexique4.15.txt` (tab-separated).
- Licence: CC BY-SA 4.0. Cite the paper listed in `NOTICE.md`.
- Check for a new version roughly once a year.

### Kaikki.org (Wiktionary)

- What: English Wiktionary's French entries as one JSON object per line, extracted by wiktextract. Gives glosses, examples, synonyms, register and region tags, and the headword line used for genders.
- Where: [kaikki.org/dictionary/French](https://kaikki.org/dictionary/French/), file `kaikki.org-dictionary-French.jsonl` (around 600 MB). It is rebuilt from Wiktionary every few weeks, so any download is fresh.
- Licence: CC BY-SA 4.0 and GFDL (from Wiktionary). Cite Tatu Ylonen's LREC 2022 paper, as in `NOTICE.md`.
- Refresh once a year, since Wiktionary's glosses and examples keep improving.

### Adding words or rebuilding the deck

`tools/build_decks.py` builds every deck file from its sources, in the order the steps need each other. To add new words from a newer download without changing the cards learners already study:

```sh
python3 tools/build_decks.py --lexique Lexique4.15.txt --kaikki kaikki.org-dictionary-French.jsonl --extend --limit <new size>
```

`--extend` leaves every shipped card as it is, and with the same Lexique file the word forms change only for the new cards, so the lock (below) should only report those. Without `--extend`, every card is replaced with what the new download says, and the steps after it put the hand fixes back. With `--lexique` alone, only the word forms and the homophones are read again.

The script raises the version of each file that differs from the last commit, in `index.json` as well, so run it before you commit. It ends by recording new ids and listing the reviewed values that differ.

`build_forms.py` builds `forms.json` from the Lexique file and `tools/forms_kept.tsv` alone, and with the file of the last build it changes nothing but the forms of new cards. With a newer Lexique, go through what the lock reports and add a row to `tools/forms_kept.tsv` for each reading that should stay as it was. A verb form Lexique stops listing is still read, since the app conjugates the verbs of the decks itself (`docs/CONTENT.md`, forms.json).

Then run `./gradlew :core:jvmTest` and go through what the script listed (`python3 tools/lock_deck.py` lists the values again). The data files are large, so don't commit them. Commit only the generated decks.

Progress is safe through a rebuild: ids are built from the lemma and part of speech (`lx-<lemma>-<pos>`), so the same word keeps the same id. A word that falls out of the top 20,000 is removed only if nobody has studied it. Every id that leaves needs an entry in `deck/ids.json`, and `update_ids.py` lists them. The entry is `retired` for a word that dropped out, or `renamed` if Lexique now files it under another lemma or part of speech, so learners keep their history. The builder never makes a card again under an id that is retired or renamed there, so merged cards stay merged.

### Hand fixes and the lock

Every card in `frequency.json` has been read and corrected by hand: levels, genders and feminines, register and region labels, meanings, synonyms, unlisted words, and merged cards. A rebuild must not undo any of it without someone seeing it. Two checks in `tools/check_repo.py`, which CI runs, make sure of that:

- The lock: `tools/deck_lock/` holds the reviewed values in three files.
  - `frequency.tsv`: every frequency card's term, part of speech, level, gender, feminine, labels, meanings, synonyms, antonyms, notes, and whether it is unlisted
  - `feminines.tsv`: the feminine of the core and topic cards
  - `forms.tsv`: the cards a tap opens for every word in the lessons, reading texts, lesson sentences, situations, and common mistakes

  Any difference fails, and so does a frequency card that isn't in the lock yet. `python3 tools/lock_deck.py` lists them all, as « locked » and « now ».
- Fixes that reach no card: a row in `tools/frequency_fixes.tsv`, or an entry in the tables of `build_frequency_deck.py` and `build_forms.py`, that no card takes any more fails too. A new download can file a word under another lemma or part of speech, and the fix would then stop applying without an error. `cefr_overrides.tsv`, `unlisted.tsv`, `feminine.tsv`, `explicit_meanings.tsv`, `accepted_answers.tsv`, and `forms_kept.tsv` already fail on an unknown id, and `explicit_meanings.tsv` also fails on a meaning its card doesn't have.

For each difference after a rebuild, decide which value is right. If the old value is, fix the card where its fixes live, never in the JSON. That is a row in `tools/frequency_fixes.tsv`, `cefr_overrides.tsv`, `unlisted.tsv`, or `feminine.tsv`, or an entry in a table of `build_frequency_deck.py`:

- `MAIN_GENDER`, `EITHER_GENDER`, and `USUAL_GENDER` for genders
- `NO_REGISTER`, `REGISTER_FIXES`, `NO_REGION`, `FRANCE_ONLY`, and `QUEBEC_ONLY` for labels
- `SYNONYM_FIXES` for synonyms and antonyms

A synonym or an antonym that Wiktionary doesn't have is a row of `tools/own_alternatives.tsv`.

Examples aren't in the lock. A card's own ones are rows of `tools/own_examples.tsv`, applied by `fit_examples.py`. One taken from Wiktionary, corrected or not, is also a row of `tools/wiktionary_examples.tsv`.

Then build again. If the new value is right, leave it. Once every remaining difference is wanted, run `python3 tools/lock_deck.py --update` and commit the lock with the decks. The lock's diff in the pull request is the list of reviewed values that changed.

The same goes for any deliberate change to a card, such as a new row in `frequency_fixes.tsv` or `cefr_overrides.tsv`. Build, run `lock_deck.py --update`, and commit the lock with it. New reading texts and lessons need no update, but running it locks what a tap on their words opens.

## Content corrections

Card reports arrive as GitHub issues with the **content** label. For each:

1. Check the claim against a dictionary (Le Robert, Larousse, Usito for Québec, Wiktionnaire).
2. Fix it where the card comes from:
   - `core.json`, or `tools/idioms/data.py` for a card written there
   - `tools/idioms/families.tsv` for the families an expression is listed under, and `construction_groups.tsv` beside it for a construction
   - `tools/topics/data.py`
   - `mistakes.json`
   - `tools/frequency_fixes.tsv`
3. Build the decks and accept the change, as in [docs/CONTENT.md](docs/CONTENT.md#shipping-a-content-update).

To check the translations of the hand-written content in bulk, run `python3 tools/export_translation_check.py OUT_DIR` (it needs `pip install reportlab`). It writes a French-only and an English-only PDF with matching ids. They hold the card terms and examples, topic and situation names, Common mistakes examples, the le or la exceptions, and the interface text. Run each through a translator and compare by id. `--lessons OUT_DIR VERSION` exports only the lessons. `--quebec OUT_DIR` exports everything specific to Québec French, for a check with a French (Canada) translator: Québec cards and the Québec forms of other cards, the Québec lesson, notes about Québec, and the interface wording that differs. `gender.json`, `mistakes.json`, and `differences.json` are edited directly, core cards in `core.json` (the idiom families in `tools/idioms/data.py`), and topic cards in `tools/topics/data.py`.

## Adding an interface language

The interface text lives in Compose Multiplatform resources in `ui/src/commonMain/composeResources`, so a new language needs no code beyond one line. Taking Spanish as the example:

1. Copy `values/strings.xml` to `values-es/strings.xml` in that folder and translate it. Leave out the strings marked `translatable="false"` (language, library, and licence names). Then run `python3 tools/build_android_strings.py` for the Spanish copies of the strings Android shows. Lint fails the build on any of those left out; add the folder to the checks at the top of `check_strings` in `tools/check_repo.py` so CI lists the rest.
2. Add the language to `AppLanguage` in `ui/AppLanguage.kt`: its tag (`"es"`) and a label string with its own name (`Español`, `translatable="false"` in `values/strings.xml`). Setup and Settings list every entry, and a phone set to Spanish from any country picks it.
3. Add the language in three more places:
   - `<locale android:name="es" />` in `res/xml/locales_config.xml`, so Android 13 and newer show it in the app's language settings
   - `"es"` in `localeFilters` in `app/build.gradle.kts`, which keeps only the app's languages of the Android resources (a regional variant is named there too, as `es-rMX`)
   - `runtimeLocales` in `desktop/build.gradle.kts`, which does the same for the desktop's Java dates and numbers
4. Add the language to the parameters of `LayoutCheckTest`, so text cut short in that language shows up in the layout check.
5. For a translated store listing, add `fastlane/metadata/android/es-ES/` with the same files as `en-US`. `tools/check_store_text.py` checks every language folder.

A regional variant can be generated from its main language the way `tools/build_quebec_strings.py` builds Québec French from France French.

The learning content stays in English: card meanings, lesson explanations, common mistakes, and the translations under reading texts. Topic, situation, and lesson titles have a French version (`title_fr`) and show in English in any other language.

## App icon

`python3 tools/make_icon.py` writes three things:

- the adaptive icon's background, foreground, and monochrome layers in `app/src/main/res/drawable/`
- one adaptive icon per choice under **Settings → Appearance → App icon**, in `app/src/main/res/mipmap-anydpi/`: `ic_launcher` is the default, `ic_launcher_original` is the original red one, and `ic_launcher_wallpaper` is the one in the wallpaper's colours
- `fastlane/metadata/android/en-US/images/icon.svg`

`make_desktop_icons.py`, below, renders the SVG to the 512×512 `icon.png` beside it. Commit both. Keep every shape inside the 66 dp safe circle so no launcher mask cuts it.

Each icon's colours are the `launcher_*` colours in `app/src/main/res/values/colors.xml`: a flat background, the bubble, the line and dots, the last dot, and the pale circle behind it. The default icon's colours are also `BACKGROUND`, `ACCENT`, `ACCENT_LAST`, and `HALO` in `make_icon.py`, for the SVG. Keep the two the same, since the shortcut icons use `launcher_background` too. The wallpaper icon takes the system's colours from `values-v31/colors.xml`, and is only offered on Android 12 and later. The original red icon has a line of its own, `ORIGINAL_REVIEWS`, thinner and with four dots, so changing `REVIEWS` leaves it as it is.

The monochrome layer, for Android's themed icons, is the bubble with the line and dots cut out. The default and wallpaper icons share one traced outline, kept in `MONOCHROME`, and the original red icon has its own, `ORIGINAL_MONOCHROME`. After changing `REVIEWS` or `BUBBLE`, run `python3 tools/make_icon.py --trace` (which needs shapely), and put the path it prints there.

`python3 tools/make_feature_graphic.py` draws Google Play's feature graphics and the Microsoft Store's hero, poster, and box art and tile icon. The pictures have the icon's line with three dots. The tile is the desktop icon at 300 px, so run the script after `make_desktop_icons.py`.

The desktop app's icons come from the same shapes. `python3 tools/make_desktop_icons.py` (which needs `rsvg-convert`, from librsvg) writes two designs as SVGs in `desktop/packaging/icons`:

- for Windows and Linux, a free-standing bubble: the phone icon's white bubble and green line with a dark grey outline, simpler up to 32 px
- for macOS, the dark tile in Apple's rounded square

It then renders them into:

- `desktop/packaging/ouilearn.png`, `.ico`, and `.icns`
- the Microsoft Store package's tiles, in `desktop/packaging/msix/Assets`
- the window icon, and the tray icon at each size a tray asks for, in `desktop/src/jvmMain/resources`
- the store icon, `fastlane/metadata/android/en-US/images/icon.png`
- the iPhone and iPad icons, from the phone's square at 1024 px, in `ios/App/Assets.xcassets`: the green icon and the original red one, each also on a clear background for the dark Home Screen and in greys for the tinted one

Run it after changing the shapes.

The choices are activity aliases in `AndroidManifest.xml`, switched by `AndroidLauncherIcons`. The default alias is named `.MainActivity`, the name the activity had before the aliases, so an icon already on someone's home screen keeps working after an update. Don't rename it.

## Interface icons

The interface uses Google's Material icons. Those in `material-icons-core` come from that library. The others are copied from `material-icons-extended` into `ui/src/materialIcons` by `python3 tools/copy_icons.py`, because that library holds thousands of icons in 37 MB and the desktop packages would otherwise carry all of it. After using an icon that isn't in the core set, which the build reports as an unresolved reference, run the script and commit the new file. It also removes icons the code no longer uses. The copies keep their Apache 2.0 notice, so `tools/license_headers.py` leaves that folder alone.

## Source file notices

Every Kotlin and Python file of ours starts with a notice. It has the copyright, the SPDX licence identifier (`GPL-3.0-only`, matching "GNU GPL v3" everywhere else), and a paragraph that reserves text and data mining in the EU. `python3 tools/license_headers.py` writes it into new files and rewrites it everywhere when its text changes, so change the wording there, never by hand. Files that hold card content or public-domain texts are listed in `CONTENT` and get a CC BY-SA 4.0 notice, which says whether the text was written for OuiLearn, is partly adapted from Lexique and Wiktionary, or stands beside original texts. Code that implements someone else's published work is listed in `CREDITS`. Generated Kotlin gets the notice from its generator (`tools/make_palettes.py` does this).

The same check fails when nothing says which licence a new file is under. A table in `tools/` goes in `CONTENT` or `CHECK_LISTS`, and a Python file beside the lessons, topics, idioms, or texts in `CONTENT` or `SCRIPTS_THERE`. A new deck file has to be named in the decks' `LICENSE`, in `NOTICE.md`, and in [docs/LICENSING.md](docs/LICENSING.md).

The reservation relies on Article 4(3) of Directive (EU) 2019/790. Under it, the EU exception for text and data mining doesn't apply to a work whose rightholder has expressly reserved that use. OuiLearn's code may still be mined on the GPL's terms, just not under that exception. The reservation adds no term to the GPL.

## F-Droid

The repository carries what F-Droid reads: the fastlane metadata, which it shows as the app's listing, and release tags with a rising `versionCode`. The app has none of F-Droid's anti-features. It has no network access, no analytics, and no non-free library.

The release build is reproducible, so F-Droid can publish the APK signed with the release key when its own build is byte-identical. That takes:

- no timestamps, no VCS info, and no dependency metadata block
- native libraries packaged unstripped, so that an installed NDK makes no difference
- a keep rule in `app/proguard-rules.pro` for the one method R8 optimised differently from run to run

Two matching builds don't prove much: that method differed in about one clean build in four. To check a change to the build or to R8, rerun `./gradlew :app:minifyReleaseWithR8 --rerun` ten times or more and compare `app/build/intermediates/dex/release/minifyReleaseWithR8/classes.dex`.

`check_repo.py` fails if the rule is changed or removed, so a change to it gets that check first. The release build fails if the rule keeps nothing, as it would after a kotlinx.coroutines update that renamed the method. R8 lists what the rules kept in `app/build/outputs/mapping/release/seeds.txt`, and `app/build.gradle.kts` looks for it there. CI builds with Temurin 21, and a build with another JDK may differ. `diffoscope` shows where two APKs differ.

## Documentation

When a change alters how something works, update the doc that describes it in the same pull request:

- [docs/DESIGN.md](docs/DESIGN.md) for what each part of the app does and why
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for code structure, and [docs/STUDYING.md](docs/STUDYING.md) and [docs/FEATURES.md](docs/FEATURES.md) for how each part works
- [docs/CONTENT.md](docs/CONTENT.md) for card data and how it is built
- [docs/DATA.md](docs/DATA.md) for learner data, IDs, and the backup format
- [docs/LICENSING.md](docs/LICENSING.md) for which licence covers what, and where the content comes from
- [docs/PORTING.md](docs/PORTING.md) for how the code is shared between platforms
- [docs/DESKTOP.md](docs/DESKTOP.md) and [docs/IOS.md](docs/IOS.md) for what differs on the desktop and on iPhone and iPad
- [docs/INSTALL.md](docs/INSTALL.md) and [docs/INSTALL.fr.md](docs/INSTALL.fr.md), together, for installing, updating, and where progress is kept
- [docs/TEACHERS.md](docs/TEACHERS.md) and [docs/STUDENTS.md](docs/STUDENTS.md) for what a teacher and their students can use, with their pictures in `docs/images/guides`, and [docs/TEXTS.md](docs/TEXTS.md) for the form of a shared text
- [ACCESSIBILITY.md](ACCESSIBILITY.md) and [PRIVACY.md](PRIVACY.md) for what they promise: a new permission, or a change to what is stored or supported, goes there too
