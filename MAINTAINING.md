# Maintaining OuiLearn

A checklist for keeping the app healthy between features. Nothing here is urgent, but should be ticked through before each releases and/or at least every few months.

## Every release

1. **CI is green on `main`.** It runs the core tests (scheduler, answer checking, backups from every version, every bundled deck, every content ID, common mistakes), the app's unit tests (deck updates keep progress, every database migration keeps progress, progress follows renamed IDs), a debug build and lint.
2. **Progress carries forward.** From 0.4.0 on, no update may lose anything a learner has done ([docs/DATA.md](docs/DATA.md)). Before tagging, check:
   - `python3 tools/update_ids.py` reports nothing: every id that left the content is renamed or retired in `deck/ids.json`.
   - A database change has its migration and committed schema, and `MigrationTest` covers it.
   - A new backup field has a default, and a backup made by this version is in `core/src/jvmTest/resources/backups` with a test that reads it.
   - No stored name, setting key or backup field was renamed (`StoredNamesTest` and `BackupFormatTest` fail if one was).
3. **Bump the version** in `app/build.gradle.kts`: `versionCode` goes up by one, `versionName` follows [semantic versioning](https://semver.org/) (0.1.0 → 0.1.1 for fixes and content, 0.2.0 for features).
4. **Write the changelog**: the full list in `CHANGELOG.md`, and a short version in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (plain sentences, under 500 characters; F-Droid shows it to users). `python3 tools/check_store_text.py`, also run by CI, checks this limit and those of the titles and descriptions.
5. **Update the store text** in `fastlane/metadata/android/en-US/` and `fr-FR/` if features changed, and add a `fr-FR` changelog too. Keep the AI disclosure.
6. **Immutable releases** are enabled in this repository. Always publish releases as a draft first, and then run workflow (under Actions › Release) with the exact release tag. The workflow will automatically read the draft's target branch, build the signed APK, attach the .apk and .sha256 to the draft, and publish the release.

Every new interface string needs a French version in `app/src/main/res/values-fr/strings.xml`; lint fails the CI build on a missing translation. Use a non-breaking space before `: ; ? !` and inside « », and ’ for apostrophes. Then run `python3 tools/build_quebec_strings.py` to regenerate the Québec French interface (`values-fr-rCA`), which drops the space before `? ! ;` and swaps France words for Québec ones (week-end → fin de semaine, e-mail → courriel). CI fails if it is out of date. Add new word swaps to the list at the top of the script.

CI also checks licences: every library in the release APK must be under a licence compatible with GPL v3 (`tools/check_licenses.py`), the bundled decks must stay CC BY-SA 4.0, and every source file of ours must start with its copyright and licence notice (`tools/license_headers.py --check`). If it flags a library, read its licence before adding it; record a manual decision in `tools/license_overrides.tsv` only when the POM is missing or unclear. The `layout-check` CI artifact has screenshots of the main screens in English and French at normal and large text sizes, with `report.txt` listing text cut short with an ellipsis or broken mid-word.
7. **Tag and push**: `git tag v0.1.1 && git push origin v0.1.1`. The release workflow builds a signed APK and publishes it with its SHA-256 on GitHub Releases.
8. **Google Play**: once the app is on Play, upload the release's **google-play-bundle** artifact with the same release notes ([docs/GOOGLE_PLAY.md](docs/GOOGLE_PLAY.md)).
9. **Install the release APK over the previous one** on a real phone and check your progress is still there. The tests cover this, but it's the one thing that must never break. Before the first release, CI's `ouilearn-release-unsigned` artifact is the minified build to try: sign it with a throwaway key or install it with `adb install` on an emulator.

### Signing keys

- The keystore and its passwords live only in the repository secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) and in your own offline backup.
- **Keep two offline copies of `release.jks` and its passwords** (for example a password manager and an encrypted USB stick). If the key is lost, existing users cannot update; they would have to uninstall and lose progress unless they exported a backup first.
- Never commit `release.jks` or `keystore.properties`; both are in `.gitignore`.
- If the key leaks, generate a new one, rotate the secrets, and tell users in the release notes. Android will not accept an update signed with a different key, so this is a reinstall for everyone; avoid it.

## Every few months: dependencies

Dependabot (`.github/dependabot.yml`) opens grouped pull requests each month for Gradle libraries and GitHub Actions. Merge them when CI is green. Some things it does not handle well:

| What | Where | How to check |
| --- | --- | --- |
| Gradle wrapper | `gradle/wrapper/gradle-wrapper.properties` | [gradle.org/releases](https://gradle.org/releases/). Run `./gradlew wrapper --gradle-version X --gradle-distribution-sha256-sum <sha>` so the checksum stays pinned. |
| Android Gradle Plugin | `gradle/libs.versions.toml` (`agp`) | [AGP release notes](https://developer.android.com/build/releases/gradle-plugin). Major versions can change the DSL; read the migration notes. |
| Kotlin and KSP | `kotlin`, `ksp` in the catalog | Since KSP 2.3.0, KSP has its own version numbers and works with any Kotlin from 2.2 on, so the two can be updated separately. The multiplatform plugin that builds `core` shares the `kotlin` version. |
| Compose BOM | `composeBom` | One version pins all Compose libraries. Watch for deprecations in the build log. |
| Robolectric | `robolectric` | Needed for app unit tests; new Android versions need a newer Robolectric. |
| Gradle setup in CI | `.github/actions/android/action.yml` | Keep `cache-provider: basic` on `gradle/actions/setup-gradle`. Since v6 the default cache is proprietary; the basic one is MIT-licensed. |

After updating, look at the warnings in the CI log, not only the result. Deprecations today are build failures next year.

## Once a year: Android SDK

Google Play requires a recent `targetSdk`, and F-Droid users expect it too.

1. Check the [Android release notes](https://developer.android.com/about/versions) for the new API level and behaviour changes (notifications, background work, storage and permissions are the usual suspects for this app).
2. Update `compileSdk` and `targetSdk` in `app/build.gradle.kts`, and the `sdkmanager` line in `.github/actions/android/action.yml` (`platforms;android-XX` and `build-tools`), which both workflows share.
3. Run the app on an emulator with the new version: first launch, a study session, reminders, backup and restore.
4. Keep `minSdk` at 26 unless a library forces a change; raising it drops users.

## Every year or two: word data

The frequency deck comes from two sources. Neither changes often, but both improve.

### Lexique

- What: frequencies, lemmas and genders for about 190,000 French word forms, from film subtitles and books. Made by Boris New, Christophe Pallier and colleagues.
- Where: [lexique.org](http://www.lexique.org) or the [openlexicon](https://github.com/chrplr/openlexicon) repository. The file used is `Lexique4.15.txt` (tab-separated).
- Licence: CC BY-SA 4.0. Cite the paper listed in `NOTICE.md`.
- Check for a new version roughly once a year.

### Kaikki.org (Wiktionary)

- What: English Wiktionary's French entries as one JSON object per line, extracted by wiktextract. Gives glosses, examples, synonyms, register and region tags, and the headword line used for genders.
- Where: [kaikki.org/dictionary/French](https://kaikki.org/dictionary/French/), file `kaikki.org-dictionary-French.jsonl` (around 600 MB). It is rebuilt from Wiktionary every few weeks, so any download is fresh.
- Licence: CC BY-SA 4.0 and GFDL (from Wiktionary). Cite Tatu Ylonen's LREC 2022 paper, as in `NOTICE.md`.
- Worth refreshing once a year: Wiktionary contributors fix glosses and add examples constantly.

### Regenerating

```sh
python3 tools/build_frequency_deck.py Lexique4.15.txt kaikki.org-dictionary-French.jsonl --version <next>
python3 tools/build_topics.py <next topics version>
```

Then set both versions in `app/src/main/assets/deck/index.json`, run `python3 tools/update_ids.py` and `./gradlew :core:jvmTest`, and skim the diff of `frequency.json` for oddities (a common word with a strange first sense, a gender that changed). Fix those with `tools/frequency_fixes.tsv` or the `MAIN_GENDER` table in the script rather than by editing the JSON, so the fix survives the next rebuild. The data files are large; don't commit them, only the generated decks.

Progress is safe through a rebuild: ids are built from the lemma and part of speech (`lx-<lemma>-<pos>`), so the same word keeps the same id. A word that falls out of the top 8,000 is removed only if nobody has studied it. Every id that leaves needs an entry in `deck/ids.json`, which `update_ids.py` lists: `retired` for a word that dropped out, or `renamed` if Lexique now files it under another lemma or part of speech, so learners keep their history.

## Content corrections

Card reports arrive as GitHub issues with the **content** label. For each:

1. Check the claim against a dictionary (Le Robert, Larousse, Usito for Québec, Wiktionnaire).
2. Fix it where the card comes from: `core.json`, `tools/topics/data.py` (then rebuild topics), `mistakes.json`, or `tools/frequency_fixes.tsv` (then rebuild the frequency deck).
3. Bump the deck version in the deck file and `index.json`. See [docs/CONTENT.md](docs/CONTENT.md#shipping-a-content-update).

To check the translations of the hand-written content in bulk, run `python3 tools/export_translation_check.py OUT_DIR` (it needs `pip install reportlab`). It writes a French-only and an English-only PDF with matching ids: the card terms and examples, topic and situation names, Common mistakes examples, the le or la exceptions and the interface text. Run each through a translator and compare by id. `--lessons OUT_DIR VERSION` exports only the lessons, and `--quebec OUT_DIR` everything specific to Québec French (Québec cards and the Québec forms of other cards, the Québec lesson, notes about Québec and the interface wording that differs), for a check with a French (Canada) translator. `gender.json` and `mistakes.json` are edited directly; core cards in `core.json`; topic cards in `tools/topics/data.py`.

## Adding an interface language

The interface text lives in Android string resources, so a new language needs no code beyond one line. Taking Spanish as the example:

1. Copy `app/src/main/res/values/strings.xml` to `values-es/strings.xml` and translate it. Leave out the strings marked `translatable="false"` (language, library and licence names). Lint fails the build on any string left out, so CI lists what's missing.
2. Add the language to `AppLanguage` in `ui/AppLanguage.kt`: its tag (`"es"`) and a label string with its own name (`Español`, `translatable="false"` in `values/strings.xml`). Setup and Settings list every entry, and a phone set to Spanish from any country picks it.
3. Add `<locale android:name="es" />` to `res/xml/locales_config.xml`, so Android 13 and newer show it in the app's language settings.
4. Add the language to the parameters of `LayoutCheckTest`, so text cut short in that language shows up in the layout check.
5. For a translated store listing, add `fastlane/metadata/android/es-ES/` with the same files as `en-US`. `tools/check_store_text.py` checks every language folder.

A regional variant can be generated from its main language the way `tools/build_quebec_strings.py` builds Québec French from France French.

The learning content stays in English: card meanings, lesson explanations, common mistakes and the translations under reading texts. That is fine for learners who read English. Topic, situation and lesson titles have a French version (`title_fr`) and show in English in any other language. Translating the content itself would mean a field per language in the deck format (or a map from language to text) and replacing `frenchUi()` with the interface language; plan that before translating any content.

## App icon

`python3 tools/make_icon.py` writes the adaptive icon's background, foreground and monochrome layers in `app/src/main/res/drawable/` and `fastlane/metadata/android/en-US/images/icon.svg`. Render the SVG to a 512×512 `icon.png` beside it (any browser or `rsvg-convert -w 512 icon.svg > icon.png`) and commit both. Keep every shape inside the 66 dp safe circle so no launcher mask cuts it.

## Source file notices and AI training

Every Kotlin and Python file of ours starts with a notice: the copyright, the SPDX licence identifier (`GPL-3.0-only`, matching "GNU GPL v3" everywhere else), and a paragraph on AI that [AI-TRAINING.md](AI-TRAINING.md) explains. `python3 tools/license_headers.py` writes it into new files and rewrites it everywhere when its text changes, so change the wording there, never by hand. Files that hold card content or public-domain texts are listed in `NOT_CODE`, and code that implements someone else's published work in `CREDITS`. Generated Kotlin gets the notice from its generator (`tools/make_palettes.py` does this).

The notice can't stop anyone from training a model privately: the GPL allows any private use, and a flat ban would be an extra restriction that anyone may remove (GPL section 7) and would stop OuiLearn being free software. What it does is state the GPL's reach over trained models, require the notice to be kept, and reserve text and data mining in the EU.

Public code ends up in datasets such as The Stack, built from the Software Heritage archive and used to train many code models, not all of them free software. Once the repository is public, its [Am I in The Stack?](https://huggingface.co/spaces/bigcode/in-the-stack) page explains how to ask for a repository to be left out, if you want that.

## F-Droid

The app is prepared for F-Droid but not submitted. When you decide to submit:

- Read the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) and [submitting guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).
- Open a merge request to [fdroiddata](https://gitlab.com/fdroid/fdroiddata) with a metadata file pointing at this repository and a release tag.
- Reproducible builds: F-Droid can publish your own signed APK if their build is byte-identical. The build is set up for that (no timestamps, no VCS info, no dependency metadata block, native libraries packaged unstripped so an installed NDK makes no difference). Build the release with the same JDK as CI (Temurin 21). If verification fails, compare the two APKs with `diffoscope`.
- After acceptance, every new tag with a higher `versionCode` is picked up automatically. Keep the fastlane metadata current; F-Droid reads it from the repository.
- Anti-features to watch for: none today. Adding network access, analytics or non-free libraries would change that.

## Documentation

When a change alters how something works, update the doc that describes it in the same pull request:

- [docs/DESIGN.md](docs/DESIGN.md) for decisions and their reasons
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for code structure
- [docs/CONTENT.md](docs/CONTENT.md) for card data and how it is built
- [docs/DATA.md](docs/DATA.md) for learner data, IDs and the backup format
- [docs/PORTING.md](docs/PORTING.md) for what other platforms share and still need
