# Installing OuiLearn

OuiLearn is free and works offline. Every version is on the [Releases page](https://github.com/anotheropencontributor/OuiLearn/releases), newest first, and the one to install is marked **Latest**. Under **Assets** at the bottom of a release there is a file for each system, with a `.sha256` file beside it for checking the download.

This guide is also [in French](INSTALL.fr.md).

## What to install

| Your device | What to install |
| --- | --- |
| Android phone or tablet (Android 8.0 or later) | `OuiLearn-Android-vX.Y.Z.apk`, the simplest way to start (see [From the .apk file](#from-the-apk-file)) |
| Android, with updates | [Obtainium](https://github.com/ImranR98/Obtainium), recommended because it keeps OuiLearn up to date (see [With Obtainium](#with-obtainium)) |
| Windows 10 or 11 | The [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5), recommended because it updates OuiLearn by itself (see [From the Microsoft Store](#from-the-microsoft-store)) |
| Windows 10 or 11, without the Microsoft Store | `OuiLearn-Windows-vX.Y.Z.msi` to install it, or a portable `.zip` to run it without installing (see [From the downloaded file](#from-the-downloaded-file) and [The portable versions](#the-portable-versions)) |
| Mac with Apple silicon (M1 or later) and macOS 11 or later | `OuiLearn-macOS-vX.Y.Z-arm64.dmg` (see [macOS](#macos)) |
| Linux, any distribution with Flatpak | `OuiLearn-Linux-vX.Y.Z.flatpak` |
| Debian 13, Ubuntu 24.04, Linux Mint 22 or later | `OuiLearn-Linux-vX.Y.Z-amd64.deb` |
| Fedora | `OuiLearn-Linux-vX.Y.Z-x86_64.rpm` |

Some files aren’t for installing:

- `StoreUpload-OuiLearn-GooglePlay-vX.Y.Z.aab` is for uploading to Google Play. Phones can’t install it.
- `StoreUpload-OuiLearn-MicrosoftStore-vX.Y.Z.msix` is for uploading to the Microsoft Store. Windows won’t install it from the file.
- `StoreUpload-OuiLearn-iOS-vX.Y.Z.ipa` is the iPhone and iPad app before it is signed for the App Store. No iPhone or iPad can install it.
- The “Source code” archives are the code itself, not the app.

Macs with an Intel processor aren’t supported.

## Why your system warns you

Windows and macOS warn before opening an app that isn’t signed with a certificate from Microsoft or Apple. Those certificates are paid for every year, and OuiLearn doesn’t have one. Without one the system can’t tell who made the app, so it asks you to confirm. The warning doesn’t mean anything is wrong with the file. The Microsoft Store’s copy is signed by Microsoft, so Windows installs it without a warning. Android asks once for permission to install apps from outside an app store. Flatpak and the Linux packages install without a warning.

GitHub Actions builds every file from the public source code in the [Release workflow](../.github/workflows/release.yml), and nobody changes the files by hand afterwards. OuiLearn has no internet permission, no ads, and no tracking ([privacy policy](../PRIVACY.md)).

[Checking the download](#checking-the-download-optional), at the end of this guide, shows how to make sure a file arrived whole. You can skip it.

## Android

### From the .apk file

1. On the phone, open the release page and tap the `.apk` file under **Assets** to download it.
2. Open the downloaded file, from the browser’s download message or the Files app.
3. The first time, Android says the browser or Files app isn’t allowed to install unknown apps. Tap **Settings**, turn on **Allow from this source**, and go back.
4. Tap **Install**. If Google Play Protect offers to scan the app, you can let it.

To stop the browser or Files app installing other apps, turn the permission off again in **Settings**, **Apps**, **Special app access**, **Install unknown apps** ([Google’s help page](https://support.google.com/pixelphone/answer/7391672)). The menu names differ a little between phone makers.

Google plans to require apps installed from outside an app store to come from a registered developer, in some countries first and everywhere from 2027 ([Google’s FAQ](https://developer.android.com/developer-verification/guides/faq)). If your phone says OuiLearn is from an unverified developer, [Google’s help page](https://support.google.com/android/answer/17588095) describes the one-time setting that allows it.

### With Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) is a free, open-source app that installs other apps from their release pages and looks for new versions of them. It gets the same `.apk` file from GitHub as the steps above.

1. On the phone, open [Obtainium’s site](https://obtainium.imranr.dev/), tap **Download Universal APK**, and install the file.
2. In Obtainium, tap **+ Add** and paste `https://github.com/anotheropencontributor/OuiLearn` into the first field.
3. Tap the **+** beside the address. Obtainium finds the latest version and adds OuiLearn to your apps. Leave the other options as they are.
4. If OuiLearn isn’t installed yet, tap **Install** on its page. The first time, Android asks you to let Obtainium install apps.

If you already have OuiLearn from the `.apk` file, you can add it to Obtainium in the same way. It updates that copy and keeps your progress.

### The first start

OuiLearn opens on setup, which asks for your language and your level, teaches you a first word, and asks how much to study each day. To carry on from another device, choose **I have a backup** on the first page ([Moving your progress](#moving-your-progress)).

<img src="images/install/android-first-run.png" width="300" alt="OuiLearn’s first screen on a phone: Bienvenue, with the interface language, the French to learn, and Continue">

### Updating

Obtainium looks for new versions several times a day. On Android 12 or later it can install them by itself, once it has installed OuiLearn or updated it. Otherwise it tells you when there is one, and you tap **Update**.

Without Obtainium, download the newer `.apk` and install it the same way. It replaces the app and keeps your progress. Once a month, OuiLearn reminds you to look for a new version, unless you turn that off in **Settings**, **General**.

Android only installs an update signed with the same key as the installed app, so a copy from another source may refuse to update. If it does, [export a backup](#moving-your-progress), uninstall, install the new copy, and restore the backup.

### Where your progress is

Your progress is kept inside the app, where other apps can’t read it. Uninstalling deletes it, so export a backup first.

### Uninstalling

Press and hold the OuiLearn icon and choose **Uninstall**, or go to **Settings**, **Apps**, **OuiLearn**, **Uninstall**.

## Windows

### From the Microsoft Store

OuiLearn is on the [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5) for Windows 10 (version 1809 or later) and Windows 11. Open that page, or search for OuiLearn in the Microsoft Store app, and choose **Get**. Microsoft signs the Store’s copy, so it installs without a warning, and the Store keeps it up to date.

To install it from a terminal with winget instead:

```
winget install 9NLR0GPDM2P5 --source msstore
```

The first time, winget asks you to accept the Microsoft Store’s terms.

The Store copy keeps its progress apart from a copy installed from the `.msi` or a portable `.zip`: they don’t share cards or history. To carry your progress over, export a backup in the copy you used and restore it in the other ([Moving your progress](#moving-your-progress)).

#### Where your progress is

The Store copy’s progress is in `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, and uninstalling OuiLearn deletes it. After setup, this copy offers once to turn on automatic backups. These save a copy every day to a folder you choose, and you can also turn them on in **Settings**, **Backups and data**. Export a backup before you uninstall.

#### Uninstalling

Right-click OuiLearn in the Start menu and choose **Uninstall**, or go to **Settings**, **Apps**, **Installed apps**.

### From the downloaded file

1. Download `OuiLearn-Windows-vX.Y.Z.msi`. Microsoft Edge may hold the download and say the file isn’t commonly downloaded: open the downloads list (Ctrl J), choose **⋯** beside the file, then **Keep**, **Show more**, and **Keep anyway**.
2. Open the file. Windows shows a blue window titled “Windows protected your PC”. Choose **More info**, then **Run anyway**.
3. The installer shows the licence and asks where to install. OuiLearn installs for your account only, without administrator rights. It adds a Start menu entry and a desktop shortcut.

When OuiLearn opens for the first time, it starts setup. **I have a backup** brings your progress over from another device or another copy.

![OuiLearn’s first window on a computer: setup, with the interface language and the French to learn](images/install/desktop-first-run.png)

If Windows says the app was blocked and offers no **Run anyway**, Smart App Control is on. It blocks every unsigned app and has no exception for one app ([Microsoft’s FAQ](https://support.microsoft.com/en-us/topic/what-is-smart-app-control-285ea03d-fa88-4d56-882e-6698afdb7003)). You can turn it off in **Windows Security**, **App & browser control**, **Smart App Control settings**. That setting affects every app, so it is your call.

If OuiLearn is installed but doesn’t open, the path of its folder may have letters that Windows’ language for older programs doesn’t cover, such as a Vietnamese or Cyrillic account name on an English Windows. Install it again and choose a folder such as `C:\OuiLearn`, or take the Microsoft Store’s copy. The same goes for a portable version’s folder.

#### The portable versions

There are two. They are the same app and differ only in what reads French aloud.

| File | Voice |
| --- | --- |
| `OuiLearn-Windows-portable-vX.Y.Z.zip` | The French voice of Windows, which you add once in Windows’ settings if you don’t have it. OuiLearn tells you how. This is the smaller download. |
| `OuiLearn-Windows-portable-with-voice-vX.Y.Z.zip` | Siwis, a natural voice from France, is included, so there is nothing to add. **Voice** in **Settings**, **Audio and sound** changes to the French voice of Windows if you have one. |

Unzip the file anywhere, such as a USB stick, and open `OuiLearn.exe` in the `OuiLearn` folder. SmartScreen asks once in the same way. This copy keeps its progress in a `data` folder next to `OuiLearn.exe`, separate from an installed copy. To update it, quit OuiLearn and copy the whole `data` folder into the newer `OuiLearn` folder. That is also how you change from one portable version to the other.

#### Updating

Download the newer `.msi` and open it. It replaces the installed version and keeps your progress. SmartScreen may ask again. The installer doesn’t remember a folder you chose yourself, so choose the same one again.

#### Where your progress is

Your progress is in `%APPDATA%\OuiLearn`. Type that into the address bar of File Explorer to open it.

#### Uninstalling

In **Settings**, **Apps**, **Installed apps**, choose **⋯** beside OuiLearn, then **Uninstall** (on Windows 10, **Apps & features**, OuiLearn, **Uninstall**). Your progress stays in `%APPDATA%\OuiLearn` until you delete that folder.

## macOS

1. Open `OuiLearn-macOS-vX.Y.Z-arm64.dmg` and drag OuiLearn onto the Applications folder in the window that opens.
2. Open OuiLearn from Applications. macOS says “OuiLearn” Not Opened, because Apple could not check it for malware. Choose **Done**.
3. Open the Apple menu, **System Settings**, **Privacy & Security**, and scroll down to **Security**. Beside the message that OuiLearn was blocked, choose **Open Anyway**. This button is there for about an hour after you tried to open the app.
4. Choose **Open Anyway** again in the window that follows, and enter your login password.

OuiLearn then opens, and from then on it opens like any other app. Apple describes these steps in [Open a Mac app from an unknown developer](https://support.apple.com/en-gb/guide/mac-help/mh40616/mac) and [Safely open apps on your Mac](https://support.apple.com/en-gb/102445). Since macOS 15 Sequoia, Control-clicking the app and choosing **Open** no longer skips the check, so System Settings is the way.

If macOS says OuiLearn “is damaged and can’t be opened”, the download is broken: download it again. To be sure the new copy is whole, see [Checking the download](#checking-the-download-optional).

If you turned on reminders and none shows, macOS may be holding them back. OuiLearn isn’t signed, so it sends them through Script Editor, an app that comes with macOS. On some Macs they only show once Script Editor is allowed to: open **System Settings**, **Notifications**, **Script Editor**, and turn on **Allow notifications**. If Script Editor isn’t in the list, open it once, paste `display notification "Bonjour"`, and choose **Run**.

### Updating

Open the newer `.dmg`, drag OuiLearn onto Applications, and choose **Replace**. Your progress is kept. macOS may ask again in the same way.

### Where your progress is

Your progress is in `~/Library/Application Support/OuiLearn`. In Finder, choose **Go**, **Go to Folder**, and paste that path to open it.

### Uninstalling

Drag OuiLearn from Applications to the Bin. Your progress stays until you delete the folder above.

## Linux

### Flatpak

OuiLearn isn’t on Flathub, so searching for it there or in a software centre finds nothing. You install the `.flatpak` file you downloaded from the release instead. It works on any distribution with Flatpak ([setup steps for each distribution](https://flatpak.org/setup/)).

The app runs on the Freedesktop runtime, which comes from Flathub. The first command below adds Flathub as a source, which is only used for that runtime, and does nothing if it is already there. The second installs OuiLearn from the file, and the first time it also offers to install the runtime. In a terminal, in the download folder:

```sh
flatpak remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install --user ./OuiLearn-Linux-vX.Y.Z.flatpak
```

Use the name of the file you downloaded.

On many desktops, opening the `.flatpak` file opens the software centre instead, which offers to install it. OuiLearn then appears in the applications menu, or runs with `flatpak run io.github.anotheropencontributor.ouilearn`.

The Flatpak sees only the files in your home folder. To restore a backup from a USB stick, copy it to your home folder first.

#### Updating

Install the newer `.flatpak` file with the same command. It replaces the older version and keeps your progress. `flatpak update` doesn’t find new versions, because the file isn’t linked to a repository.

#### Where your progress is

Your progress is in `~/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn`.

#### Uninstalling

Turn off **Start with the computer** in **Settings**, **General** first, if you use it.

`flatpak uninstall --user io.github.anotheropencontributor.ouilearn` removes the app and keeps your progress. Add `--delete-data` to remove your progress too.

### Debian, Ubuntu, and Fedora packages

The `.deb` needs Debian 13, Ubuntu 24.04, Linux Mint 22, or a later version. On older versions, use the Flatpak. Both packages are for 64-bit PCs. They install into `/opt/ouilearn` and add OuiLearn to the applications menu:

```sh
sudo apt install ./OuiLearn-Linux-*-amd64.deb     # Debian, Ubuntu, Linux Mint
sudo dnf install ./OuiLearn-Linux-*-x86_64.rpm    # Fedora
```

KDE’s software centre, Discover, says “Full Access: Can access everything on the system” about every package of this kind, because a `.deb` or `.rpm` isn’t kept apart from the rest of the system (sandboxed). Once installed, OuiLearn runs with the rights of your own account, not as an administrator, and makes no network connections. If you’d rather have it sandboxed, take the [Flatpak](#flatpak). It sees only the files in your home folder and has no network access.

On Ubuntu 24.04 and Linux Mint 22, a fault in the system’s input method (IBus 1.5.29) can lose the ^ and ¨ you type before a letter, in OuiLearn and in other Java apps. The accent buttons under each field still work. To get the keys back, start OuiLearn with `XMODIFIERS=@im=none /opt/ouilearn/bin/OuiLearn`.

#### Updating

There is no apt or dnf repository, so install the newer file with the same command. Your progress is kept.

On Fedora, an update to 1.1.0 or an earlier version took OuiLearn out of the applications menu. This command puts it back: `sudo xdg-desktop-menu install /opt/ouilearn/lib/ouilearn-OuiLearn.desktop`. On KDE Plasma, `kbuildsycoca6` then shows it straight away.

#### Where your progress is

Your progress is in `~/.local/share/ouilearn`.

#### Uninstalling

`sudo apt remove ouilearn` or `sudo dnf remove ouilearn`. Your progress stays until you delete the folder above. If you had **Start with the computer** on, `~/.config/autostart/ouilearn.desktop` stays too. It does nothing without OuiLearn, and you can delete it.

## Moving your progress

OuiLearn doesn’t sync between devices, but a backup moves your progress, your history, your notes, your own cards, and your settings. A few small things stay on the old device, such as the app’s language and your place in the texts you are reading.

1. On the old device, choose **Settings**, **Backups and data**, **Export backup**.
2. Copy the file to the new device.
3. If OuiLearn is new there, choose **I have a backup** on its first page. Otherwise choose **Settings**, **Backups and data**, **Restore backup**.

On a computer you can also double-click the file. OuiLearn then asks before it replaces anything. With a portable version, right-click the file, choose **Open with**, and pick `OuiLearn.exe`.

This works between phones and computers in both directions. The new device needs the same version of OuiLearn or a later one. Restoring replaces the progress on the device you restore to, and keeps the notes there and the texts you added to **Reading**. OuiLearn saves a copy of what it replaces first, and **Go back to before a restore** in **Backups and data** brings that back. To bring over only your notes and those texts, choose **Get notes from a backup** instead.

## After an update

Version 2.0.0 moved some things around. If you used OuiLearn before it, a page called **A few things have moved** opens once and says where to find them. You can read it again in **Settings**, **Help and about**.

An older version of OuiLearn can’t open progress that a newer one has saved. On a computer, a page then says so. Install the newest version, and your progress is there again. If you think you may want to go back, export a backup before you update.

If a page says that your device or your disk is full, OuiLearn doesn’t have the 20 MB or so it needs to open your progress. Nothing is lost. Free up some space and choose **Try again**, but don’t uninstall the app or clear its data, since that can delete your progress.

If a page says that your progress can’t be opened, the file it is kept in is damaged. OuiLearn hasn’t deleted it. Choose **Try again** first. If that doesn’t help, the page lists what can still be read. With **Continue with this progress**, you go on with that. If much is missing and you have a recent backup, choose **Choose a backup** instead. OuiLearn keeps the damaged file, as `ouilearn-damaged-` and the date. On a computer, it is in the folder with your progress.

On a computer, OuiLearn can also say that it can’t use its folder, for example because it was once started with `sudo`. Give the folder back to your account, then choose **Try again**. Another program can also be using the files at that moment, such as one that makes backups. Wait until it has finished.

## Checking the download (optional)

You don’t need this to install OuiLearn. It helps when an install fails or a file seems broken, and takes one command in a terminal.

Each file has a `.sha256` file holding its checksum. Download both into the same folder, then compare them:

- Linux: `sha256sum -c OuiLearn-Linux-*.flatpak.sha256` (with the name of the file you downloaded) prints `OK`.
- macOS, in Terminal: `shasum -a 256 -c OuiLearn-macOS-*.dmg.sha256` prints `OK`.
- Windows, in PowerShell in the download folder: `(Get-FileHash .\OuiLearn-Windows-vX.Y.Z.msi).Hash -eq (Get-Content .\OuiLearn-Windows-vX.Y.Z.msi.sha256).Split(' ')[0]`, with your file’s name, prints `True`.

If the check fails, download the file again. The checksum comes from the same release page, so it catches a broken or incomplete download.

### Checking who made it

From version 2.1.0 on, GitHub also keeps a signed record that each file was built by OuiLearn’s own workflow from the public source code. To check a file against it you need [GitHub’s command-line tool](https://cli.github.com), signed in to any GitHub account:

`gh attestation verify OuiLearn-Windows-vX.Y.Z.msi --repo anotheropencontributor/OuiLearn`

With your file’s name, it says that the verification succeeded, or that no record was found. It works the same on every system.

The Android app is also signed with OuiLearn’s own key, the same for every version. Android checks this before each update. For the first install you can check it with `apksigner verify --print-certs OuiLearn-Android-vX.Y.Z.apk`, from the Android SDK. The SHA-256 of the certificate is:

`937dcb7169a29c9f835032d92b0918844458218db953bd106a7ba7936f9a7801`

## More about the desktop app

Its keyboard shortcuts, its tray icon, and the rest are in [DESKTOP.md](DESKTOP.md).
