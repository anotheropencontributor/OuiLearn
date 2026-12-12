# Google Play

What OuiLearn needs to be listed on Google Play, and the steps only the maintainer can take in the Play Console. The repository holds everything that can live in it: the store text, the graphics, the privacy policy and the signed app bundle. Nothing here publishes anything by itself.

## What the repository provides

| Play Console asks for | Where it is |
| --- | --- |
| App name (30 characters) | `fastlane/metadata/android/<language>/title.txt` |
| Short description (80 characters) | `short_description.txt` |
| Full description (4,000 characters) | `full_description.txt`. Play accepts the same simple HTML (`<b>`, `<i>`, `<ul>`, `<li>`) as F-Droid |
| Release notes, "What's new" (500 characters) | `changelogs/<versionCode>.txt` |
| App icon, 512 × 512 PNG | `fastlane/metadata/android/en-US/images/icon.png` |
| Feature graphic, 1024 × 500 PNG | `fastlane/metadata/android/en-US/images/featureGraphic.png`, drawn by `tools/make_feature_graphic.py`. It has no text, so one image serves every language |
| Privacy policy URL | `https://github.com/anotheropencontributor/OuiLearn/blob/main/PRIVACY.md` |
| App bundle (`.aab`) | The **google-play-bundle** artifact of each run of the Release workflow, signed with the release key |

`tools/check_store_text.py` checks the text limits, which are the same for both stores. English (`en-US`) and French (`fr-FR`) listings are both written. Play may show the French listing to Canadian users too. It uses France spelling, while the app itself switches to Québec French.

Phone screenshots are not in the repository yet. Play needs at least two (PNG or JPEG, each side between 320 and 3,840 pixels, the long side no more than twice the short one). Take them on a phone, or use the English screens in the `layout-check` artifact that CI attaches to every pull request. If they are added to the repository later, put them in `fastlane/metadata/android/<language>/images/phoneScreenshots/` as `1.png`, `2.png` and so on, and F-Droid will show them too.

## Decisions to make first

**Which key signs the Play version.** Play re-signs every app it delivers, with a key it keeps (Play App Signing). For a new app it offers to create that key, or to take an existing one.

- *Give Play the existing release key* (recommended). Play then signs with the same key as the GitHub and F-Droid APKs, so someone can move between them and keep updating without reinstalling and losing progress. Google holds a copy of the key from then on.
- *Let Play create a key.* The key never leaves your hands, but the Play version and the GitHub or F-Droid versions can't update each other. Moving between them means exporting a backup, uninstalling and reinstalling.

This can't be changed later for existing users, so decide before the first upload.

**Target age groups.** Play asks which ages the app is for. Ticking any group under 13 puts the app under Play's Families policy, which requires all content to be suitable for children. The swear words are already kept out of new cards, lessons, topics and practice, but Browse still finds them when searched for, as any dictionary would. Choosing 13 and over avoids that review while anyone can still install the app. Choosing younger groups as well may need those dictionary entries hidden from children entirely.

**Content rating answers.** The rating questionnaire asks about profanity, sexual references and drugs. The honest answer is that the app contains a French dictionary in which such words can be found by searching, but never shown unprompted. Answering yes to profanity may raise the rating.

## Steps in the Play Console

1. **Developer account.** Create one at [play.google.com/console](https://play.google.com/console) (a one-time registration fee and an identity check). A personal account created after 13 November 2023 must run a closed test with at least 12 testers, opted in for 14 days in a row, before production can be requested.
2. **Create the app.** Name it OuiLearn, default language English (United States), type App, price Free.
3. **Store listing.** Paste the text from the files above, add French (France) as a translation with the `fr-FR` files, and upload the icon, feature graphic and screenshots. Category: Education. Contact email: the one in `PRIVACY.md`.
4. **App content** (Policy and programs > App content):
   - Privacy policy: the URL above.
   - Ads: no ads.
   - App access: all features work without an account or special access.
   - Content rating: category Reference, News or Educational, then answer as decided above.
   - Target audience: as decided above.
   - Data safety: no data collected and no data shared. The app has no internet permission. Backups and Anki exports are files the user saves where they choose, and Android's own device backup is run by Android under the user's Google account, not by OuiLearn.
   - Advertising ID: not used. Government, financial, health and news app questions: no.
   - Permissions: only notifications, for reminders, which needs no declaration.
5. **Signing and the first bundle.** In Actions › Release, open the run for the release tag and download **google-play-bundle** (a zip holding `OuiLearn-<tag>.aab`). Create a closed testing release and upload the bundle. On the first upload, Play asks about app signing: to give it the existing key, choose to use a key from a Java keystore and follow its instructions, which use Google's `pepk` tool on `release.jks`. Paste `changelogs/<versionCode>.txt` into the release notes for each language.
6. **Testers.** Add at least 12 testers by email or a Google Group, share the opt-in link, and keep them for 14 days. Then apply for production from the Dashboard.

## Every release after that

After the Release workflow has published the GitHub release, download its **google-play-bundle** artifact (kept for 90 days) and upload it to the Play track, with the same release notes. If the store text or graphics changed, paste the new text into the listing too, since Play does not read the `fastlane` folder.

`versionCode` must keep going up, and Play refuses a bundle whose `versionCode` it has already seen, so a release that fails review is fixed with a new version, not a re-upload.
