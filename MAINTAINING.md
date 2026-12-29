# Maintaining OuiLearn

How to release OuiLearn and keep it in shape: dependencies every few months, the Android SDK once a year, and the word data every year or two.

- [Every release](#every-release), [betas](#betas), and [signing keys](#signing-keys)
- [Interface strings](#interface-strings) and [adding a language](#adding-an-interface-language)
- [What CI checks](#what-else-ci-checks), [dependencies](#every-few-months-dependencies), and [the Android SDK](#once-a-year-android-sdk)
- [Word data](#every-year-or-two-word-data) and [content corrections](#content-corrections)
- [App icon](#app-icon), [interface icons](#interface-icons), and [source file notices](#source-file-notices)
- [F-Droid](#f-droid)
- [Which document covers what](#documentation)

## Every release

Before the pull request is merged:

1. Bump the version in `app/build.gradle.kts`. `versionCode` goes up by one, and `versionName` follows [semantic versioning](https://semver.org/). A release of fixes only raises the last number (1.0.1), and one with new features or content raises the middle one (1.1.0). The desktop and iOS apps take both from this file. A version with a suffix, such as 1.0.0-rc.1, is published as a pre-release, and one with `-beta` in it keeps apart from the installed app ([Betas](#betas)).
2. Check that no update can lose anything a learner has done ([docs/DATA.md](docs/DATA.md)):
   - `python3 tools/update_ids.py` reports nothing: every id that left the content is renamed or retired in `deck/ids.json`.
   - A database change has its migration and committed schema, and `MigrationTest` covers it.
   - A new backup field has a default, and a backup made by this version is in `core/src/jvmTest/resources/backups` with a test that reads it.
   - No stored name, setting key, or backup field was renamed (`StoredNamesTest` and `BackupFormatTest` fail if one was).
3. Write the changelog: the full list in `CHANGELOG.md`, and a short version in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and `fr-FR/changelogs/<versionCode>.txt`. The short one is in plain sentences, under 500 characters. F-Droid and the stores show it.
4. If features changed, update the store text in `fastlane/metadata/android/en-US/` and `fr-FR/`, and the Microsoft Store listing in `desktop/packaging/store/listing/`. `python3 tools/check_store_text.py`, which CI also runs, checks the stores' length limits and the no-break spaces of the French.
5. If an installer, a system's warning, or a data folder changed, update `docs/INSTALL.md` and `docs/INSTALL.fr.md` together.
6. Try the packages. For the desktop, run **Desktop packages** from the Actions tab on the release's branch, install one of them over the previous version, and check your progress is still there. To try the minified Android build, take CI's `ouilearn-release-unsigned` artifact and sign it with a throwaway key, or install it with `adb install` on an emulator.

After the merge:

1. Open Actions › Release › Run workflow, keep `main` as the branch, type the version from `app/build.gradle.kts` (such as `1.0.1`), and run it. It waits for CI by itself. Pushing a tag `v<version>` runs the same workflow on the tagged commit.
2. Look at `main`'s own runs too. The iOS layout check and the iOS package run only there, after the merge.
3. Read the draft under Releases, edit the notes if you like, and install its APK over the previous version on a real phone to check your progress is still there.
4. Publish the draft. For a version without a suffix, leave **Set as the latest release** ticked, so the Releases page and its `releases/latest` link lead to it. Releases are immutable here: a published release and its tag can't be changed, its files can't be added to, and a deleted release's tag name can't be used again. So never publish one before its files are attached.
5. Upload `StoreUpload-OuiLearn-GooglePlay-<tag>.aab` to Google Play ([docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md)) and `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` to the Microsoft Store ([docs/MICROSOFT_STORE.md](docs/MICROSOFT_STORE.md)), each with the short changelog as its release notes.

### What the Release workflow does

It first checks that:

- the version matches `versionName` and has a `CHANGELOG.md` entry
- `versionCode` is above the last published release's
- no release under the tag `v<version>` is published
- an existing tag of that name is on the commit it builds

Then it waits for CI to pass on that commit. It stops if CI fails there, has no run on it after five minutes, or is still running after an hour.

From that commit it builds the APK and the Google Play bundle, the desktop packages, and the unsigned iPhone and iPad app, all at the same time. The `sign` job signs the Android files. If anything fails, no draft is saved or changed. Running it again for the same version replaces the draft's files and keeps its notes.

Expect the builds to take 35 to 45 minutes once CI has passed. The longest is the French voice for the portable Windows version: a release always compiles ONNX Runtime for it, about half an hour, and takes nothing from the cache ([docs/DESKTOP.md](docs/DESKTOP.md#speech)). The iPhone and iPad app takes nearly as long.

The draft is titled `OuiLearn v<version>`, and marked as a pre-release when the version has a suffix. It holds:

| File | Name |
| --- | --- |
| Android APK | `OuiLearn-Android-<tag>.apk` |
| Linux packages | `OuiLearn-Linux-<tag>.flatpak`, `-amd64.deb`, and `-x86_64.rpm` |
| Windows installer and portable copies | `OuiLearn-Windows-<tag>.msi`, `OuiLearn-Windows-portable-<tag>.zip`, and `OuiLearn-Windows-portable-with-voice-<tag>.zip` |
| macOS | `OuiLearn-macOS-<tag>-arm64.dmg` |
| Google Play, Microsoft Store, and App Store files | `StoreUpload-OuiLearn-GooglePlay-<tag>.aab`, `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix`, and `StoreUpload-OuiLearn-iOS-<tag>.ipa` |
| Install guide, in English and French | `OuiLearn-Install-Guide-en-<tag>.html` and `-fr-` |

- Each file but the guides has a `.sha256` beside it. GitHub lists a release's files by name, so `StoreUpload-` puts the store files after the downloads. A pre-release goes to no store, so its draft leaves those three out.
- The guides are `docs/INSTALL.md` and `docs/INSTALL.fr.md` as single web pages, made by `tools/build_install_guide.py`. The `vX.Y.Z` of the example file names becomes the tag.
- GitHub keeps a signed record that this workflow built each file from that commit, which `gh attestation verify` checks ([docs/INSTALL.md](docs/INSTALL.md#checking-who-made-it)).

The notes have three headed parts: a table of what to install on each device, the version's `CHANGELOG.md` entry, and GitHub's list of the pull requests merged since the last published release. A version without a suffix lists them since the last one without a suffix. The notes of a pre-release start by saying that it is for testing, and leave out the Microsoft Store.

Publishing the draft makes its tag, which starts the workflow once more. That run sees the release is out and ends after its first job.

### Betas

A beta, such as 2.0.0-beta.1, is for changes that the last finished version can't undo, such as a new database version. Anyone can try one and go back, because a version with `-beta` in its name never opens the progress of the normal app:

| Where | What a beta uses | The rule | Its test |
| --- | --- | --- | --- |
| Android | An ID ending in `.beta` and the name **OuiLearn beta**, so it installs beside the normal app | `app/build.gradle.kts` | `ManifestTest` |
| Desktop | A data folder ending in `-beta`, the portable Windows versions' too | `DataFolder` | `DataFolderTest` |
| Backup files | Names starting with `ouilearn-beta-`, so both can save to one folder | `backupPrefix` | `DesktopBackupsTest`, `SchedulesTest` |
| Windows installer | A number between the last version and the next: 2.0.0-beta.1 installs as 1.99.1 | `desktop/build.gradle.kts` | `InstallerVersionTest` |

- On a computer a beta takes the program's place and leaves its data folder alone. Only the Microsoft Store copy has the same folder in every version, and the Store gets no betas.
- The version without a suffix is the normal app again. It updates the last finished version, and a backup brings over what was done in the beta.
- Only a beta of a new major version (X.0.0) has an installer number of its own. `InstallerVersionTest` fails for any other pre-release, whose number would be the finished version's.
- The Store copy and an installed beta have the same name on Windows, and uninstalling the Store copy deletes its progress. So the steps in the changelog send people with the Store copy to a portable version.
- Each beta has a higher `versionCode` than the one before, and so does the release that follows. A fix release of the older version made in between needs a higher one too.
- The changelog entry of a beta says how to try it and how to go back. The entries of all the betas become one for the finished version, which says how to bring a beta's progress over.

### Signing keys

- The keystore and its passwords live only in the repository secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) and in your own offline backup. In the Release workflow only the `sign` job gets them. It checks out no code and runs only the Android SDK's and the JDK's own tools, so no test, library, or Gradle plugin can read them.
- Keep two offline copies of `release.jks` and its passwords, for example in a password manager and on an encrypted USB stick. If the key is lost, nobody can update: they would have to uninstall, and lose their progress unless they exported a backup first.
- The `sign` job stops if the APK's certificate isn't the one earlier releases have. Its SHA-256 is in `release.yml`, `docs/INSTALL.md`, and `docs/INSTALL.fr.md`. `keytool -list -v -keystore release.jks` shows it for your own copy, with colons.
- `--alignment-preserved true` stays in the `apksigner` command. Without it `apksigner` moves files inside the APK, and the signature no longer fits F-Droid's own build. To check a change to that job, copy the signature of a signed APK onto the unsigned one with [apksigcopier](https://github.com/obfusk/apksigcopier) and run `apksigner verify` on the result.
- Never commit `release.jks` or `keystore.properties`; both are in `.gitignore`.
- If the key leaks, generate a new one, rotate the secrets, and tell users in the release notes. Android doesn't accept an update signed with a different key, so everyone has to reinstall.

## Interface strings

The interface strings are Compose Multiplatform resources in `ui/src/commonMain/composeResources`, not in `app/src/main/res`. Write placeholders numbered (`%1$s`, `%2$d`) and apostrophes as they are, without a backslash.

- English (`values/strings.xml`) is British English, with curly quotes (“ ”) and apostrophes (’). `tools/check_repo.py` fails on straight ones.
  - The American and Canadian copies (`values-en-rUS`, `values-en-rCA`) are generated with `OUILEARN_WRITE_STRINGS=1 ./gradlew :core:jvmTest --tests '*EnglishStringsTest*'`, and `:core:jvmTest` fails while they are out of date. They hold only the strings their spelling changes. Every other string comes from `values`.
  - `tools/build_android_strings.py` still gives Android's own copies every string, plus a British `values-en`. Android takes the phone's language in another region before the default folder. Without `values-en`, a phone in English (UK) would read the Canadian copy, and one in English with no country the American copy.
  - A spelling the converter misses goes in the table in `core/english/EnglishSpelling.kt`.
- French (`values-fr/strings.xml`) needs every string; `tools/check_repo.py` fails on a missing one. Use a non-breaking space before `: ; ? !` and inside « », and ’ for apostrophes.
- Québec French (`values-fr-rCA`) is generated by `python3 tools/build_quebec_strings.py`. It drops the space before `? ! ;` and swaps France words for Québec ones (week-end → fin de semaine, e-mail → courriel).
  - It holds only the strings those change, about sixty. Every other string comes from `values-fr`, and `tools/build_android_strings.py` and `tools/build_ios_strings.py` fill the Android and iOS copies from `values-fr` as well.
  - Add new swaps to the list at the top of the script. CI fails while the file is out of date.
  - The script also writes `values/languages.xml`, which holds the texts of setup's first page in every language. The page measures them, so run the script after changing one of those texts in English too. A new text on that page goes in `FIRST_PAGE` in the script.
- Android's copies: when the app's own Android code (notifications, shortcuts, the widget) or its resource files use a string, run `python3 tools/build_android_strings.py` to copy it into `app/src/main/res`. CI fails while the copies are out of date. Never edit the strings in `app/src/main/res` by hand.
- iOS's copies: iOS reads the names of the Shortcuts actions, their spoken phrases, and the backup file type's name from `ios/App/<language>.lproj`. It reads the Today widget's name and description from `ios/Widget/<language>.lproj`. After changing one of those strings, or naming a string in the Swift code, run `python3 tools/build_ios_strings.py`. CI fails while the copies are out of date. iOS has one English for them, so the script refuses a string whose American or Canadian spelling differs.
- Desktop wording: a string that tells people to tap something needs a `_click` version, listed in `ui/components/PointerWording.kt`. `PointerWordingTest` fails without one.

## What else CI checks

[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#builds-and-ci) lists what each workflow runs. Some of it needs a word more:

- Licences: every library in the release APK and in the desktop packages must be under a licence compatible with GPL v3 (`tools/check_licenses.py`). The bundled decks must stay CC BY-SA 4.0, and every source file of ours must start with its copyright and licence notice (`tools/license_headers.py --check`). If a library is flagged, read its licence before adding it. Record a manual decision in `tools/license_overrides.tsv` only when the POM is missing or unclear. The App Store permission is written twice, at the end of `LICENSE` (which the desktop packages include) and in `APP-STORE-PERMISSION.md`, and `tools/check_repo.py` checks that the two match.
- Permissions: `ManifestTest` reads the manifest as Android gets it, merged with every library's. It fails if the app asks for a permission that [PRIVACY.md](PRIVACY.md) doesn't list, `INTERNET` above all. It also fails if a library adds a component that other apps can start without a system permission. `tools/check_repo.py` checks the app's own manifest for `INTERNET` before the build.
- Layout: `LayoutCheckTest` draws the main screens, and its report lists text cut short with an ellipsis or broken mid-word. It fails if a step can't run, since the pages after it aren't drawn. The report is printed in the CI log, and kept with the screenshots as the `layout-check` artifact.
- Code scanning: CodeQL's alerts are under the Security tab, in Code scanning. It doesn't read the Kotlin code, because it supports Kotlin up to 2.4 and the build uses 2.5. Once a CodeQL release supports the build's Kotlin version, adding `java-kotlin` to the workflow's languages needs a build step that compiles the modules. CodeQL reads Kotlin while the compiler runs, and it only sees a compiler that runs inside Gradle (`-Pkotlin.compiler.execution.strategy=in-process`), not in the Kotlin daemon.
- First-install time: the log prints how long a first install spends reading and parsing the bundled decks, writing them to the database, and parsing `forms.json` (`FirstInstallTimingTest`). The times come from the build machine, so compare them between builds rather than reading them as a phone's.

## Every few months: dependencies

Dependabot (`.github/dependabot.yml`) opens pull requests each month for the Gradle libraries, GitHub Actions, and Python-Markdown, which `tools/install_guide_requirements.txt` pins by hash. A new version waits a week first, because a harmful one is usually found by then. Security updates come at once. Merge them when CI is green.

The workflows name each action by its full commit, with the version in a comment beside it (`actions/checkout@3d3c… # v7.0.1`), so a tag that is moved later cannot change what runs. Write an action added by hand the same way. Dependabot updates the commit and the comment together.

Some things Dependabot does not handle well:

| What | Where | How to check |
| --- | --- | --- |
| Gradle wrapper | `gradle/wrapper/gradle-wrapper.properties` | [gradle.org/releases](https://gradle.org/releases/). Run `./gradlew wrapper --gradle-version X --gradle-distribution-sha256-sum <sha>` so the checksum stays pinned. |
| Android Gradle Plugin | `gradle/libs.versions.toml` (`agp`) | [AGP release notes](https://developer.android.com/build/releases/gradle-plugin). Major versions can change the DSL; read the migration notes. `installProfileRelease` in `app/build.gradle.kts` uses the plugin's own profile classes, which an update can move. If they are gone and nothing takes their place, the task can be dropped: the app then only starts slower until the first night. |
| Kotlin and KSP | `kotlin`, `ksp` in the catalog | Since KSP 2.3.0, KSP has its own version numbers and works with any Kotlin from 2.2 on, so the two can be updated separately. The multiplatform plugin that builds `core` shares the `kotlin` version. |
| Compose BOM | `composeBom` | One version pins all Compose libraries. Watch for deprecations in the build log. `SteadyClock.kt` in the app sets the clock of the animations through a call that Compose marks as internal, which an update can change. If it goes and nothing takes its place, the file and its line in `OuiLearnApp` can be dropped: animations then follow the real time. The desktop app depends on two things in Skiko, which comes with Compose: `SkiaLayers.kt` puts its own time in front of the pages, and `ScreenRate.kt` brings the library that Skiko looks for as `libXrandr.so`. After an update, check on a Linux screen faster than 60 Hz that the pages still move at its rate. |
| Robolectric | `robolectric` | Needed for app unit tests; new Android versions need a newer Robolectric. |
| kotlinx.coroutines and R8 | `coroutines`, `agp` | Dependabot's `kotlin` group takes coroutines, and its `androidx` group takes AGP, which brings R8. The release build fails if the keep rule for reproducible builds stops matching. It can't see another method that R8 starts optimising differently from run to run, so before merging, rerun R8 ten times or more and compare the dex, as [F-Droid](#f-droid) describes. |
| Gradle setup in CI | `.github/actions/android/action.yml` | Keep `cache-provider: basic` and `cache-disabled: true` on `gradle/actions/setup-gradle`. Since v6 its default cache is proprietary, and the MIT-licensed basic one also saves after a failed build. The `actions/cache` steps after it keep Gradle's downloads instead, one entry for each workflow and system, saved only by a job on `main` that passed. The iOS layout check and package jobs pass `gradle-cache: restore`, which never saves, and start from the entry the iOS tests saved. They take the folder from `GRADLE_USER_HOME`, which setup-gradle puts on another drive on Windows. |
| Xcode for the iOS package | `xcode` in `.github/workflows/ios-ipa.yml` | [What the `xcode-27` runner has](https://github.com/actions/runner-images/blob/main/images/macos/xcode-27-arm64-Readme.md). Each release builds the package, so when it fails, there is no draft for any platform. The runner keeps the iOS platforms of the last three versions only, so move this up as new ones come. If the package can't be built there, set `runs-on` in that file back to `macos-26` and take the `xcode` line out: the app then builds without the code for iPhone Duo. Kotlin's plugin only warns about an Xcode newer than the ones it was tested with ([the table](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)). |
| XcodeGen | `.github/actions/ios/action.yml` | [Its releases](https://github.com/yonaskolb/XcodeGen/releases). Change the version and the checksum together: `shasum -a 256 xcodegen.zip` on the downloaded file. |
| Linux build system | `ubuntu-24.04` in `.github/workflows/desktop.yml` | The `.deb` asks for the libraries of the Ubuntu it was built on, so it installs on that version or later. When moving it up, change the systems named in `docs/INSTALL.md`, `docs/INSTALL.fr.md`, and the downloads table in `.github/workflows/release.yml`. |
| Flatpak runtime and eSpeak NG | `desktop/packaging/flatpak/` and the `flatpak install` line in `desktop.yml` | The Freedesktop runtime's version is in both files. eSpeak NG and pcaudiolib are pinned by tag and commit; take the commit from `git ls-remote` when changing a tag. |
| Piper and ONNX Runtime, for the French voice | `desktop/packaging/french-voice/build.sh` | [Piper's releases](https://github.com/OHF-Voice/piper1-gpl/releases). Take Piper's commit from `git ls-remote`, and from its `libpiper/CMakeLists.txt` the commits of eSpeak NG and Open JTalk and the version of ONNX Runtime. Download ONNX Runtime and put in its new `sha256sum`. Read its [Privacy.md](https://github.com/microsoft/onnxruntime/blob/main/docs/Privacy.md) first: Microsoft's build for Linux may be shipped only as long as nothing but the one for Windows reports its use. The Desktop packages workflow makes the `.deb` and the portable Windows version speak, but nothing checks how they sound: listen to them. |
| ONNX Runtime, for the French voice on Windows | `desktop/packaging/french-voice/onnxruntime-windows.sh` | Built from its source, with the first five patches of MSYS2's [onnxruntime package](https://github.com/msys2/MINGW-packages/tree/master/mingw-w64-onnxruntime). Take a version that package has had, and the commit of the package for that version. Its `cmake/deps.txt` names the version of `protoc`. Put in the new commits and each new `sha256sum`, then copy the list of files from the log of the French voice for Windows workflow into `onnxruntime-windows.sha256`. The workflow warns until the list is right. Don't use a finished build: Microsoft's reports its use to Microsoft, and any made with Visual C++ needs libraries that can't be shipped beside a program under the GPL. |
| Siwis, the French voice | `desktop/packaging/french-voice/siwis/` | See [Updating the French voice](#updating-the-french-voice). |

After updating, read the deprecation warnings in the CI log as well as the result.

### Updating the French voice

Now and then, look for a newer Siwis in the [history of its folder](https://huggingface.co/rhasspy/piper-voices/commits/main/fr/fr_FR/siwis/medium). Each new model stays in the repository's history with its full size, about 63 MB, so take one only when it sounds better or fixes something.

1. Read the new `MODEL_CARD`. The recordings have to be under a licence that lets anyone share them, and so do those of the voice it was trained from, back to one that was trained from scratch. A voice that goes back to `lessac` or `ryan` can't be shipped. Piper's [Commercial use](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/COMMERCIAL_USE.md) page lists the voices that pass.
2. Download the `.onnx`, the `.onnx.json`, and the `MODEL_CARD` from one fixed revision, not from `main`, and put them in place of the old ones.
3. In the folder's `README.md`, change the revision, the dates, and the checksums (`sha256sum`), and check that what it says about the makers and the licences is still true. If the base voice changed, change the credits in `NOTICE.md` and the About screen too.
4. Build the voice with `desktop/packaging/french-voice/build.sh desktop/build/french-voice`, and listen to it: single words, long sentences, numbers, and words with œ and accents.

## Once a year: Android SDK

Google Play requires a recent `targetSdk`, and F-Droid users expect it too.

1. Check the [Android release notes](https://developer.android.com/about/versions) for the new API level and behaviour changes (for this app, usually notifications, background work, storage, and permissions).
2. Update `androidCompileSdk`, `androidCompileSdkMinor`, and `androidTargetSdk` in `gradle/libs.versions.toml`, which `app`, `data`, and `ui` all read, and the `sdkmanager` line in `.github/actions/android/action.yml` (`platforms;android-XX` and `build-tools`), which every workflow that builds Android code uses.
3. Run the app on an emulator with the new version: first launch, a study session, reminders, and backup and restore.
4. Keep `androidMinSdk` at 26 unless a library forces a change; raising it drops users.

## Every year or two: word data

The frequency deck is built from Lexique and English Wiktionary. Many of the synonyms and opposites in `tools/own_alternatives.tsv` were chosen from French Wiktionary, but no build reads it.

### Lexique

Lexique gives the frequencies, lemmas, and genders of about 190,000 French word forms, from a corpus of film subtitles. It was made by Boris New, Christophe Pallier, and colleagues, and is under CC BY-SA 4.0. `NOTICE.md` lists the paper to cite.

Download `Lexique415.zip` from [lexique.org](http://www.lexique.org). The file used is `Lexique4.15.txt` (tab-separated). Look for a new version about once a year.

### Kaikki.org (Wiktionary)

Kaikki.org has English Wiktionary's French entries as one JSON object per line, extracted by wiktextract. They give the glosses, examples, synonyms, register and region tags, and the headword line used for genders. The licence is Wiktionary's, CC BY-SA 4.0 and GFDL. Cite Tatu Ylonen's LREC 2022 paper, as in `NOTICE.md`.

Download `kaikki.org-dictionary-French.jsonl` (around 600 MB) from [kaikki.org/dictionary/French](https://kaikki.org/dictionary/French/). It is rebuilt from Wiktionary every few weeks. Read it again about once a year, since Wiktionary's glosses and examples keep improving.

### Adding words or rebuilding the deck

`tools/build_decks.py` builds every deck file from its sources, in the order the steps need each other. To add new words from a newer download without changing the cards learners already study:

```sh
python3 tools/build_decks.py --lexique Lexique4.15.txt --kaikki kaikki.org-dictionary-French.jsonl --extend --limit <new size>
```

`--extend` leaves every shipped card as it is, and with the same Lexique file the word forms change only for the new cards, so the lock (below) should only report those. Without `--extend`, every card is replaced with what the new download says, and the steps after it put the hand fixes back. With `--lexique` alone, only the word forms and the homophones are read again.

The script raises the version of each file that differs from the last commit, in `index.json` as well, so run it before you commit. It ends by recording new ids and listing the reviewed values that differ.

`build_forms.py` builds `forms.json` from the Lexique file and `tools/forms_kept.tsv` alone, and with the file of the last build it changes nothing but the forms of new cards. With a newer Lexique, go through what the lock reports and add a row to `tools/forms_kept.tsv` for each reading that should stay as it was. A verb form Lexique stops listing is still read, since the app conjugates the verbs of the decks itself ([docs/CONTENT.md](docs/CONTENT.md#formsjson)).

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
2. Fix it where it comes from:

   | What is wrong | Where to fix it |
   | --- | --- |
   | An expression, a construction, or a linking word | `core.json`, or `tools/idioms/data.py` for a card written there |
   | The families one is listed under | `tools/idioms/families.tsv`, or `construction_groups.tsv` beside it for a construction |
   | A word from the list | A table in [Hand fixes and the lock](#hand-fixes-and-the-lock) |
   | A topic's card, or the words a topic lists | `tools/topics/data.py` and `tools/topics/words.tsv` |
   | A lesson, or a point of grammar | `tools/lessons/` |
   | A reading text, its glossary, or its questions | `tools/reading/` |
   | A common mistake, a noun ending, a situation, or the difference between two words | `mistakes.json`, `gender.json`, `situations.json`, or `differences.json` |

3. Build the decks and accept the change, as in [docs/CONTENT.md](docs/CONTENT.md#shipping-a-content-update).

To check the hand-written translations in bulk, `tools/export_translation_check.py` writes a French-only and an English-only PDF with matching ids. Run each through a translator and compare by id. It needs `pip install reportlab`.

| Command | What it exports |
| --- | --- |
| `python3 tools/export_translation_check.py OUT_DIR` | Card terms and examples, topic and situation names, the examples of Common mistakes, the le or la exceptions, and the interface text |
| `--lessons OUT_DIR [VERSION]` | The lessons only |
| `--quebec OUT_DIR` | What is specific to Québec French, for a French (Canada) translator: Québec cards and forms, the Québec lesson, notes about Québec, and the interface wording that differs |

## Adding an interface language

The interface text lives in Compose Multiplatform resources in `ui/src/commonMain/composeResources`, so a new language needs little code. Taking Spanish as the example:

1. Copy `values/strings.xml` to `values-es/strings.xml` in that folder and translate it. Leave out the strings marked `translatable="false"` (language, library, and licence names). Then run `python3 tools/build_android_strings.py` for the Spanish copies of the strings Android shows. Lint fails the build on any of those left out; add the folder to the checks at the top of `check_strings` in `tools/check_repo.py` so CI lists the rest.
2. Add the language to `AppLanguage` in `ui/AppLanguage.kt`: its tag (`"es"`) and a label string with its own name (`Español`, `translatable="false"` in `values/strings.xml`). Setup and Settings list every entry, and a phone set to Spanish from any country picks it.
3. Add the language in three more places:
   - `<locale android:name="es" />` in `res/xml/locales_config.xml`, so Android 13 and newer show it in the app's language settings
   - `"es"` in `localeFilters` in `app/build.gradle.kts`, which keeps only the app's languages of the Android resources (a regional variant is named there too, as `es-rMX`)
   - `runtimeLocales` in `desktop/build.gradle.kts`, which does the same for the desktop's Java dates and numbers
4. Add the language to `build_languages` in `tools/build_quebec_strings.py`, so that setup's first page has room for its texts too.
5. Add the language to the parameters of `LayoutCheckTest`, so text cut short in that language shows up in the layout check.
6. For a translated store listing, add `fastlane/metadata/android/es-ES/` with the same files as `en-US`. `tools/check_store_text.py` checks every language folder.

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

Every source file of ours starts with a notice. It has the copyright, the SPDX licence identifier (`GPL-3.0-only`, matching "GNU GPL v3" everywhere else), and a paragraph that reserves text and data mining in the EU. `python3 tools/license_headers.py` writes it into new files and rewrites it everywhere when its text changes, so change the wording there, never by hand. Files that hold card content or public-domain texts are listed in `CONTENT` and get a CC BY-SA 4.0 notice, which says whether the text was written for OuiLearn, is partly adapted from Lexique and Wiktionary, or stands beside original texts. Code that implements someone else's published work is listed in `CREDITS`. Generated Kotlin gets the notice from its generator (`tools/make_palettes.py` does this).

The same check fails when nothing says which licence a new file is under. A table in `tools/` goes in `CONTENT` or `CHECK_LISTS`, and a Python file beside the lessons, topics, idioms, or texts in `CONTENT` or `SCRIPTS_THERE`. A new deck file has to be named in the decks' `LICENSE`, in `NOTICE.md`, and in [docs/LICENSING.md](docs/LICENSING.md).

The reservation relies on Article 4(3) of Directive (EU) 2019/790. Under it, the EU exception for text and data mining doesn't apply to a work whose rightholder has expressly reserved that use. OuiLearn's code may still be mined on the GPL's terms, just not under that exception. The reservation adds no term to the GPL.

## F-Droid

The repository carries what F-Droid reads: the fastlane metadata, which it shows as the app's listing, and release tags with a rising `versionCode`. The app has none of F-Droid's anti-features. It has no network access, no analytics, and no non-free library.

The release build is reproducible, so F-Droid can publish the APK signed with the release key when its own build is byte-identical. That takes:

- no timestamps, no VCS info, and no dependency metadata block
- a Gradle wrapper pinned by its checksum
- native libraries packaged unstripped (`packaging.jniLibs.keepDebugSymbols`), so that an installed NDK makes no difference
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
