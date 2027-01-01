# Microsoft Store

How the Windows app is packaged for the Microsoft Store, what Partner Center asks for, and where each item is. The Store takes an MSIX package, signs it with Microsoft's certificate, and keeps it up to date on each computer, so Store installs show no SmartScreen warning.

OuiLearn is on the Store at [apps.microsoft.com/detail/9NLR0GPDM2P5](https://apps.microsoft.com/detail/9NLR0GPDM2P5), for Windows 10 version 1809 and later. winget installs the same copy from the Store's source with `winget install 9NLR0GPDM2P5 --source msstore`. The README's badge is Microsoft's own image, linked from `get.microsoft.com` rather than copied into the repository. The dark version shows on light pages and the light version on dark ones. Microsoft's [badge guidance](https://learn.microsoft.com/windows/apps/publish/microsoft-store-app-badge) asks that it not be recoloured or altered.

## The package

Each GitHub release carries `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` with its `.sha256`. The Windows job of `.github/workflows/desktop.yml` builds it:

1. `./gradlew :desktop:msixLayout` copies the app folder from `createDistributable` to `desktop/build/msix/OuiLearn`, adds `-Douilearn.package=msix` to its launcher settings, fills in `desktop/packaging/msix/AppxManifest.xml`, and copies the tiles from `desktop/packaging/msix/Assets`, which `tools/make_desktop_icons.py` draws.
2. MakePri from the Windows SDK indexes the tiles' sizes into `resources.pri`, all in that one file, because Windows reads no other in a package without resource packages. Then MakeAppx packs the folder into the `.msix`.
3. A copy signed with a certificate made for that run is installed, opened, and uninstalled. This checks that Windows takes the package, that the app starts, and that its progress is kept in the package's own folder and removed with it.

The package itself is unsigned. Windows doesn't install an unsigned package from the file, so it is only for uploading. People on Windows install the `.msi`, a portable `.zip`, or the Store's copy.

### Version

The Store takes four numbers, the first not 0 and the last 0, and each upload must be higher than the one before. The package keeps the version's first two numbers and carries the `versionCode` in the third: 1.2.0 (versionCode 25) is 1.2.25.0, and 2.1.0 (30) is 2.1.30.0.

### Identity

`msixIdentity` in `desktop/build.gradle.kts` holds the package name, publisher, and publisher display name. Partner Center only takes a package whose identity matches the one it gives the app under **Product management › Product identity**:

| Field | Value |
| --- | --- |
| `Package/Identity/Name` | `OuiLearn.OuiLearn` |
| `Package/Identity/Publisher` | `CN=ECC159B5-C719-45A2-9DA5-DD13001EB09A` |
| `Package/Properties/PublisherDisplayName` | `OuiLearn` |

Windows makes the package family name, `OuiLearn.OuiLearn_efbhvh75cr4ta`, from the name and publisher. The **Desktop packages** workflow checks that the test install gets that name, so a changed identity fails before it reaches the Store. The Store ID is `9NLR0GPDM2P5`.

### Where progress is kept

The Store copy keeps its progress apart from an installed `.msi` copy, in `%APPDATA%\OuiLearn-Store` as the app sees it. Windows keeps that folder inside the package, at `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, and deletes it when the app is uninstalled, without running anything from the app at that moment. So once setup and the tour are done, the Store copy offers daily automatic backups, once, and Settings says that uninstalling deletes its progress. [DESKTOP.md](DESKTOP.md) has the details.

### Ratings

**Rate OuiLearn**, under **Settings → Help and about**, opens the Store where a review is written, with the [address Microsoft gives for it](https://learn.microsoft.com/en-us/windows/apps/develop/launch/launch-store-app). Only the Store copy has the row, and the card that points to it once, above the list in Settings ([FEATURES.md](FEATURES.md#feedback)). The [Store policies](https://learn.microsoft.com/en-us/windows/apps/publish/store-policies) forbid manipulating ratings and don't limit asking for one. Microsoft's [page on asking](https://learn.microsoft.com/en-us/windows/uwp/monetize/request-ratings-and-reviews) wants everyone sent to the Store, whatever rating they have in mind, and feedback to the developer kept apart from it.

### Capability

The package asks for `runFullTrust`, which every desktop app packaged this way needs. OuiLearn uses it to read and write its own files and the backups the user chooses. It is a restricted capability, so Partner Center asks why it is used when the package is uploaded.

## What Partner Center asks for

| Partner Center asks for | Where it is |
| --- | --- |
| Package (`.msix`) | `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` on each GitHub release |
| Description, short description, product features, keywords, system requirements, copyright, and licence terms | `desktop/packaging/store/listing/<language>/`, one file per field, pasted into Partner Center by hand. Features, keywords, and requirements have one entry per line |
| What's new in this version | `changelogs/<versionCode>.txt` |
| App icon | `desktop/packaging/ouilearn.png` (512 × 512) |
| 1:1 app tile icon, 300 × 300 | `desktop/packaging/store/tile.png` |
| 16:9 super hero art, 3840 × 2160 | `desktop/packaging/store/hero.png`, drawn by `tools/make_feature_graphic.py`. The Store allows no text in it, so one image serves every listing |
| 2:3 poster art, 1440 × 2160, and 1:1 box art, 2160 × 2160 | `ms-poster-1440x2160.png` and `ms-box-2160x2160.png` in the same folder, drawn by the same script. Both are optional |
| Privacy policy URL | `https://github.com/anotheropencontributor/OuiLearn/blob/main/PRIVACY.md` |

The package declares English and French, with no region, and Partner Center asks for a listing in each. Their folders are `en` and `fr`.

Since the listings can't name a region, the description names the variants the app supports: its interface in English, French, or Québec French; US, Canadian, or UK spelling for the English; and the French of France or of Québec to learn.

The French listing is read in France, Canada, and elsewhere, so it uses France's spacing and words that both regions use (*application*, *achats*), and its keywords name both FLE and *français langue seconde*.

The text describes the desktop app, with its keyboard shortcuts, right-click menus, and tray icon, and leaves out what only Android has, such as the home-screen widget and look-up from other apps. `tools/check_store_text.py`, which CI runs, checks each field against the Store's limits. Screenshots are not in the repository. Partner Center lists the sizes it takes.

## What the app answers

The app is free, in the Education category. For the age rating questionnaire: no user-to-user communication, no purchases, and no personal data shared. The word list has vulgar words and sexual meanings in plain wording, as [GOOGLE_PLAY.md](GOOGLE_PLAY.md#what-the-app-answers) describes. The rating aimed at is 13 and over, as on Google Play, since the reading texts deal with mature subjects.

## Each release

Store updates are uploaded by hand, after the GitHub release is published:

1. Download `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` from the release.
2. In Partner Center, open OuiLearn and choose **Start update** in the **Product release** section. This makes a new submission from the last one.
3. Under **Packages**, upload the `.msix` in place of the older one. Its version must be higher than the last one uploaded, which the `versionCode` makes sure of.
4. In each listing (English and French), paste `changelogs/<versionCode>.txt` from `fastlane/metadata/android/en-US/` or `fr-FR/` as What's new. If the files in `desktop/packaging/store/listing/` changed since the last release, paste those fields too.
5. Choose **Submit for certification**. Once Microsoft approves the submission, the Store updates every installed copy by itself.
