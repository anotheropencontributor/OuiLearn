# Microsoft Store

How the Windows app is packaged for the Microsoft Store, what Partner Center asks for and where each item is in the repository. The Store takes an MSIX package, signs it with Microsoft's certificate and keeps it up to date on each computer, so Store installs show no SmartScreen warning.

## The package

Each GitHub release carries `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` with its `.sha256`. The Windows job of `.github/workflows/desktop.yml` builds it:

1. `./gradlew :desktop:msixLayout` copies the app folder from `createDistributable` to `desktop/build/msix/OuiLearn`, adds `-Douilearn.package=msix` to its launcher settings, fills in `desktop/packaging/msix/AppxManifest.xml` and copies the tiles from `desktop/packaging/msix/Assets`, which `tools/make_desktop_icons.py` draws.
2. MakePri from the Windows SDK indexes the tiles' sizes into `resources.pri`, and MakeAppx packs the folder into the `.msix`.
3. A copy signed with a certificate made for that run is installed, opened and uninstalled, to check that Windows takes the package, that the app starts, and that its progress is kept in the package's own folder and removed with it.

The package itself is unsigned. Windows doesn't install an unsigned package from the file, so it is only for uploading; people on Windows install the `.msi`, the portable `.zip` or the Store's copy.

Version: the Store takes four numbers, the first not 0 and the last 0, and each upload must be higher than the last. The package carries the `versionCode` in the third number: 1.0.0 (versionCode 22) is 1.0.22.0, and 1.0.1 with versionCode 23 would be 1.0.23.0.

Identity: `msixIdentity` in `desktop/build.gradle.kts` holds the package name, publisher and publisher display name. Partner Center only takes a package whose identity matches the one it gives the app, under **Product management › Product identity** (`Package/Identity/Name`, `Package/Identity/Publisher` and `Package/Properties/PublisherDisplayName`): `OuiLearn.OuiLearn`, `CN=ECC159B5-C719-45A2-9DA5-DD13001EB09A` and `OuiLearn`. Windows makes the package family name from the name and publisher, `OuiLearn.OuiLearn_efbhvh75cr4ta`, and the **Desktop packages** workflow checks that the test install gets that name, so a changed identity fails before it reaches the Store. The Store ID is `9NLR0GPDM2P5`.

Progress: the Store copy keeps its progress apart from an installed `.msi` copy, in `%APPDATA%\OuiLearn-Store`, which Windows keeps inside the package and deletes when the app is uninstalled. Windows runs nothing from the app at that moment, so once setup and the tour are done the Store copy offers daily automatic backups, once, and Settings says that uninstalling deletes its progress. [DESKTOP.md](DESKTOP.md) has the details.

Capability: the package asks for `runFullTrust`, which every desktop app packaged this way needs: OuiLearn reads and writes its own files and the backups the user chooses. It is a restricted capability, so Partner Center asks why it is used when the package is uploaded.

## What the repository provides

| Partner Center asks for | Where it is |
| --- | --- |
| Package (`.msix`) | `StoreUpload-OuiLearn-MicrosoftStore-<tag>.msix` on each GitHub release |
| Description | `fastlane/metadata/android/<language>/full_description.txt`, without its HTML tags |
| What's new in this version | `changelogs/<versionCode>.txt` |
| App icon | `desktop/packaging/ouilearn.png` (512 × 512) |
| 1:1 app tile icon, 300 × 300 | `desktop/packaging/store/tile.png` |
| 16:9 super hero art, 3840 × 2160 | `desktop/packaging/store/hero.png`, drawn by `tools/make_feature_graphic.py`. The Store allows no text in it, so one image serves every listing |
| Privacy policy URL | `https://github.com/anotheropencontributor/OuiLearn/blob/main/PRIVACY.md` |

The package declares English (United Kingdom), French (France) and French (Canada), and Partner Center asks for a listing in each. The `en-US` text serves the English listing, which is written in British English, and the `fr-FR` text both French ones. Screenshots are not in the repository; Partner Center lists the sizes it takes.

## What the app answers

The app is free, in the Education category. For the age rating questionnaire: no user-to-user communication, no purchases and no personal data shared. The rating aimed at is 13 and over, as on Google Play, since the reading texts deal with mature subjects.

## Each release

The published GitHub release carries the `.msix`. A new submission in Partner Center replaces the package and takes `changelogs/<versionCode>.txt` as What's new in each language. Store text that changed is pasted into the listings by hand.
