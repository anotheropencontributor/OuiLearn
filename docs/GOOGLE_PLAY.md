# Google Play

What Google Play asks for, where each item is, and what the app answers on Play's forms.

## What Play asks for

| Play Console asks for | Where it is |
| --- | --- |
| App name (30 characters) | `fastlane/metadata/android/<language>/title.txt` |
| Short description (80 characters) | `short_description.txt` |
| Full description (4,000 characters) | `full_description.txt`, written with the simple HTML F-Droid shows (`<p>`, `<b>`, `<i>`, `<ul>`, `<li>`). Play documents no HTML for descriptions. Check the listing's preview, and if the paragraph or list tags show, paste the text without them, with a • before each list item |
| Release notes, "What's new" (500 characters) | `changelogs/<versionCode>.txt` |
| App icon, 512 × 512 PNG | `fastlane/metadata/android/en-US/images/icon.png` |
| Feature graphic, 1024 × 500 PNG | `fastlane/metadata/android/<language>/images/featureGraphic.png`, drawn by `tools/make_feature_graphic.py`: the name, the app's one-line summary, and three facts about the app, over French word cards that climb from A1 to C2. Each listing has its own, since the text is in its language |
| Privacy policy URL | `https://github.com/anotheropencontributor/OuiLearn/blob/main/PRIVACY.md` |
| App bundle (`.aab`) | `StoreUpload-OuiLearn-GooglePlay-<tag>.aab` on each GitHub release, built by the Release workflow and signed with the release key |

`tools/check_store_text.py` checks the text against the stricter limit of the two stores. For the name that is Play's 30 characters, where F-Droid takes 50, and the other limits are the same in both. There are English (`en-US`) and French (`fr-FR`) listings. The French listing uses France spelling, and Play may show it to users in Canada, where the app itself uses Québec French.

Phone screenshots are not in the repository. Play needs at least two, as PNG or JPEG, with each side between 320 and 3,840 pixels and the long side no more than 2.3 times the short one. CI's layout check draws the English screens and keeps them as the `layout-check` artifact. A run on `main` keeps the artifact for a day, and a run started by hand from the Actions tab keeps it for five. F-Droid also shows screenshots placed in `fastlane/metadata/android/<language>/images/phoneScreenshots/` as `1.png`, `2.png`, and so on.

## What the app answers

The listing's category is Education, the app is free, and the contact address is the one in [PRIVACY.md](../PRIVACY.md). Under App content:

| Play asks about | Answer |
| --- | --- |
| Privacy policy | The URL above |
| Ads | None |
| App access | Every feature works without an account or special access |
| Content rating | Category Reference, News, or Educational. The dictionary part has vulgar words and sexual meanings in plain wording, without pictures: vulgar words come up only when searched for in full, and explicit meanings of ordinary words only once **Show explicit meanings** is on |
| Target audience | 13 and over. The reading texts include classic literature, history, and law that deal with war, injustice, death, and religion, though none of the texts is explicit |
| Data safety | No data collected and none shared. The app has no internet permission. Backups and Anki exports are files the user saves where they choose, and Android's own device backup is run by Android under the user's Google account, not by OuiLearn |
| Advertising ID | Not used |
| Government, financial, health, and news apps | No |
| Permissions | Notifications, for reminders, and the four that WorkManager adds for background work ([PRIVACY.md](../PRIVACY.md) lists them). None needs a declaration |

## Ratings

**Rate OuiLearn**, under **Settings → Help and about**, opens the app's page on Google Play. Only a copy that Google Play installed or last updated has the row ([FEATURES.md](FEATURES.md#feedback)). After a week with the app, a card above the list in Settings says the same once and can be closed. Nothing opens by itself, nothing is offered for a rating, and nobody is asked what they think of the app first. Play's [policy on ratings](https://support.google.com/googleplay/android-developer/answer/9898684) forbids incentives and deceptive pop-ups, and its [guide to in-app reviews](https://developer.android.com/guide/playcore/in-app-review) says that a button should lead to the store.

## Each release

The published GitHub release carries `StoreUpload-OuiLearn-GooglePlay-<tag>.aab` with its `.sha256`. That bundle goes to the Play track with `changelogs/<versionCode>.txt` as its release notes in each language. Play does not read the `fastlane` folder, so store text or graphics that changed are pasted into the listing by hand.

The bundle keeps both languages together (`bundle` in `app/build.gradle.kts`). Google Play would otherwise send a phone only the words of its own languages, and the widget and the reminders would miss the one picked in the app.

The bundle also carries the list of the libraries in the app (`dependenciesInfo`), so the Play Console can warn about a version with a known fault. The APK has no such list, since only Google could read it there.

`versionCode` must keep going up, and Play refuses a bundle whose `versionCode` it has already seen, so a release that fails review needs a new version.
