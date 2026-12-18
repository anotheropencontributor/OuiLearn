# Installing OuiLearn

OuiLearn is free and works offline. Every version is on the [Releases page](https://github.com/anotheropencontributor/OuiLearn/releases), newest first, and the one to install is marked **Latest**. Under **Assets** at the bottom of a release there is one file for each system, and a `.sha256` file beside each one for checking the download.

This guide is also [in French](INSTALL.fr.md).

## Which file to pick

On Windows 10 or 11, the easiest way is the [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5): there is no file to download and no warning to get past ([Windows](#windows) explains how). Otherwise, pick the file for your device:

| Your device | File |
| --- | --- |
| Android phone or tablet (Android 8.0 or later) | `OuiLearn-Android-<version>.apk` |
| Windows 10 or 11 | `OuiLearn-Windows-<version>.msi`, or `OuiLearn-Windows-portable-<version>.zip` to run it without installing |
| Mac with Apple silicon (M1 or later) | `OuiLearn-macOS-<version>-arm64.dmg` |
| Linux, any distribution with Flatpak | `OuiLearn-Linux-<version>.flatpak` |
| Debian 13, Ubuntu 24.04, Linux Mint 22 or later | `OuiLearn-Linux-<version>-amd64.deb` |
| Fedora | `OuiLearn-Linux-<version>-x86_64.rpm` |

`StoreUpload-OuiLearn-GooglePlay-<version>.aab` is for uploading to Google Play; phones can’t install it. `StoreUpload-OuiLearn-MicrosoftStore-<version>.msix` is for uploading to the Microsoft Store; Windows won’t install it from the file. `StoreUpload-OuiLearn-iOS-<version>.ipa` is the iPhone and iPad app before it is signed for the App Store; no iPhone or iPad can install it. The “Source code” archives are the code itself, not the app. Macs with an Intel processor aren’t supported.

## Why your system warns you

Windows and macOS warn before opening an app that isn’t signed with a certificate from Microsoft or Apple. Those certificates are paid for every year, and OuiLearn doesn’t have one yet. Without one the system can’t tell who made the app, so it asks you to confirm. The warning doesn’t mean anything is wrong with the file. The Microsoft Store’s copy is signed by Microsoft, so Windows installs it without a warning. Android asks once for permission to install apps from outside an app store, and Flatpak and the Linux packages install without a warning.

Every file is built from the public source code by GitHub Actions, in the [Release workflow](../.github/workflows/release.yml), with no hand-made changes. OuiLearn has no internet permission, no ads and no tracking ([privacy policy](../PRIVACY.md)).

> **Optional:** you can check a file against the `.sha256` beside it, to be sure it downloaded whole. Installing doesn’t need it. [Checking the download](#checking-the-download-optional), at the end of this guide, shows how.

## Android

1. On the phone, open the release page and tap the `.apk` file under **Assets** to download it.
2. Open the downloaded file, from the browser’s download message or the Files app.
3. The first time, Android says the browser or Files app isn’t allowed to install unknown apps. Tap **Settings**, turn on **Allow from this source**, and go back.
4. Tap **Install**. If Google Play Protect offers to scan the app, you can let it.

OuiLearn then opens on setup, which asks for your language, your level and how much to study each day.

<img src="images/install/android-first-run.png" width="300" alt="OuiLearn’s first screen on a phone: Bienvenue, with the language, theme and colour choices and Set up">

To stop the browser or Files app installing other apps, turn the permission off again in **Settings**, **Apps**, **Special app access**, **Install unknown apps** ([Google’s help page](https://support.google.com/pixelphone/answer/7391672)). The menu names differ a little between phone makers.

Updating: download the newer `.apk` and install it in the same way. It replaces the app and keeps your progress. Android only installs an update signed with the same key as the app already there, so a copy of OuiLearn from another source may refuse to update; in that case export a backup (see below), uninstall, install the new copy and restore the backup.

**Your progress** is kept inside the app, where other apps can’t read it. Uninstalling deletes it, so export a backup first.

Uninstalling: press and hold the OuiLearn icon and choose **Uninstall**, or go to **Settings**, **Apps**, **OuiLearn**, **Uninstall**.

Google plans to require apps installed from outside an app store to come from a registered developer, in some countries first and everywhere from 2027 ([Google’s FAQ](https://developer.android.com/developer-verification/guides/faq)). If your phone says OuiLearn is from an unverified developer, [Google’s help page](https://support.google.com/android/answer/17588095) describes the one-time setting that allows it.

## Windows

### From the Microsoft Store

OuiLearn is on the [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5) for Windows 10 (version 1809 or later) and Windows 11. Open that page, or search for OuiLearn in the Microsoft Store app, and choose **Get**. Microsoft signs the Store’s copy, so it installs without a warning, and the Store keeps it up to date.

To install it from a terminal with winget instead:

```
winget install 9NLR0GPDM2P5 --source msstore
```

The first time, winget asks you to accept the Microsoft Store’s terms.

The Store copy keeps its progress apart from a copy installed from the `.msi` or the portable `.zip`: the two don’t share cards or history. To carry your progress over, export a backup in the copy you used and restore it in the other ([Moving your progress](#moving-your-progress)).

**Its progress** is in `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, and uninstalling the Store copy deletes it. After setup and the tutorial, the Store copy offers once to turn on automatic backups, which save a copy every day to a folder you choose; they are also in **Settings**, **Backups and data**. Export a backup before you uninstall.

Uninstalling: right-click OuiLearn in the Start menu and choose **Uninstall**, or go to **Settings**, **Apps**, **Installed apps**.

### From the downloaded file

1. Download `OuiLearn-Windows-<version>.msi`. Microsoft Edge may hold the download and say the file isn’t commonly downloaded: open the downloads list (Ctrl J), choose **⋯** beside the file, then **Keep**, **Show more** and **Keep anyway**.
2. Open the file. Windows shows a blue window titled “Windows protected your PC”. Choose **More info**, then **Run anyway**.
3. The installer shows the licence and asks where to install. OuiLearn installs for your account only, without administrator rights, and adds a Start menu entry and a desktop shortcut.

When OuiLearn opens for the first time it starts setup:

![OuiLearn’s first window on a computer: setup with its three steps down the side](images/install/desktop-first-run.png)

If Windows says the app was blocked and offers no **Run anyway**, Smart App Control is on. It blocks every unsigned app and has no exception for one app ([Microsoft’s FAQ](https://support.microsoft.com/en-us/topic/what-is-smart-app-control-285ea03d-fa88-4d56-882e-6698afdb7003)). Turning it off is in **Windows Security**, **App & browser control**, **Smart App Control settings**; that is your choice to make, since it affects every app.

Without installing: unzip `OuiLearn-Windows-portable-<version>.zip` anywhere, such as a USB stick, and open `OuiLearn.exe` in the `OuiLearn` folder. SmartScreen asks once in the same way. This copy keeps its progress in a `data` folder next to `OuiLearn.exe`, separate from an installed copy. To update it, copy that `data` folder into the newer `OuiLearn` folder.

Updating: download the newer `.msi` and open it. It replaces the installed version and keeps your progress. SmartScreen may ask again.

**Your progress** is in `%APPDATA%\OuiLearn`. Type that into the address bar of File Explorer to open it.

Uninstalling: in **Settings**, **Apps**, **Installed apps**, choose **⋯** beside OuiLearn, then **Uninstall** (on Windows 10, **Apps & features**, OuiLearn, **Uninstall**). Your progress stays in `%APPDATA%\OuiLearn` until you delete that folder.

## macOS

1. Open `OuiLearn-macOS-<version>-arm64.dmg` and drag OuiLearn onto the Applications folder in the window that opens.
2. Open OuiLearn from Applications. macOS says “OuiLearn” Not Opened, because Apple could not check it for malware. Choose **Done**.
3. Open the Apple menu, **System Settings**, **Privacy & Security**, and scroll down to **Security**. Beside the message that OuiLearn was blocked, choose **Open Anyway**. This button is there for about an hour after you tried to open the app.
4. Choose **Open Anyway** again in the window that follows, and enter your login password.

OuiLearn then opens, and from then on it opens like any other app. Apple describes these steps in [Open a Mac app from an unknown developer](https://support.apple.com/en-gb/guide/mac-help/mh40616/mac) and [Safely open apps on your Mac](https://support.apple.com/en-gb/102445). Since macOS 15 Sequoia, Control-clicking the app and choosing **Open** no longer skips the check, so System Settings is the way.

If macOS says OuiLearn “is damaged and can’t be opened”, the download is broken: download it again. To be sure the new copy is whole, see [Checking the download](#checking-the-download-optional).

Updating: open the newer `.dmg`, drag OuiLearn onto Applications and choose **Replace**. Your progress is kept. macOS may ask again in the same way.

**Your progress** is in `~/Library/Application Support/OuiLearn`. In Finder, choose **Go**, **Go to Folder** and paste that path to open it.

Uninstalling: drag OuiLearn from Applications to the Bin. Your progress stays until you delete the folder above.

## Linux

### Flatpak

OuiLearn isn’t on Flathub, so searching for it there or in a software centre finds nothing. You install the `.flatpak` file you downloaded from the release instead. It works on any distribution with Flatpak ([setup steps for each distribution](https://flatpak.org/setup/)).

The app runs on the Freedesktop runtime, which comes from Flathub. The first command below adds Flathub as a source, which is only used for that runtime, and does nothing if it is already there. The second installs OuiLearn from the file, and the first time it also offers to install the runtime. In a terminal, in the download folder:

```sh
flatpak remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install --user ./OuiLearn-Linux-v1.0.0.flatpak
```

Use the name of the file you downloaded.

On many desktops, opening the `.flatpak` file opens the software centre instead, which offers to install it. OuiLearn then appears in the applications menu, or runs with `flatpak run io.github.anotheropencontributor.ouilearn`.

Updating: install the newer `.flatpak` file with the same command. It replaces the older version and keeps your progress. `flatpak update` doesn’t find new versions, because the file isn’t linked to a repository.

**Your progress** is in `~/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn`.

Uninstalling: `flatpak uninstall --user io.github.anotheropencontributor.ouilearn` removes the app and keeps your progress; add `--delete-data` to remove your progress too.

### Debian, Ubuntu and Fedora packages

The `.deb` needs Debian 13, Ubuntu 24.04, Linux Mint 22 or a later version; on older ones, use the Flatpak. Both packages are for 64-bit PCs, install into `/opt/ouilearn` and add OuiLearn to the applications menu:

```sh
sudo apt install ./OuiLearn-Linux-*-amd64.deb     # Debian, Ubuntu, Linux Mint
sudo dnf install ./OuiLearn-Linux-*-x86_64.rpm    # Fedora
```

Updating: there is no apt or dnf repository, so install the newer file with the same command. Your progress is kept.

**Your progress** is in `~/.local/share/ouilearn`.

Uninstalling: `sudo apt remove ouilearn` or `sudo dnf remove ouilearn`. Your progress stays until you delete the folder above.

## Moving your progress

There is no syncing between devices, but a backup moves everything: your progress, history, your own cards and settings. On the old device choose **Settings**, **Backups and data**, **Export backup**, copy the file to the new one, and choose **Restore backup** there. This works between phones and computers in both directions. Restoring replaces the progress on the device you restore to.

More on the desktop app, such as its keyboard shortcuts and tray icon, is in [DESKTOP.md](DESKTOP.md).

## Checking the download (optional)

You don’t need this step to install OuiLearn. It takes a command typed in a terminal, and confirms that a file arrived whole, which helps when an install fails or a file seems broken.

Each file has a `.sha256` file holding its checksum. Download both into the same folder, then compare them:

- Linux: `sha256sum -c OuiLearn-Linux-*.flatpak.sha256` (with the name of the file you downloaded) prints `OK`.
- macOS, in Terminal: `shasum -a 256 -c OuiLearn-macOS-*.dmg.sha256` prints `OK`.
- Windows, in PowerShell in the download folder: `(Get-FileHash .\OuiLearn-Windows-v1.0.0.msi).Hash -eq (Get-Content .\OuiLearn-Windows-v1.0.0.msi.sha256).Split(' ')[0]`, with your file’s name, prints `True`.

If the check fails, download the file again. The checksum comes from the same release page, so it catches a broken or incomplete download.
