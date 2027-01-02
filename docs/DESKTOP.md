# OuiLearn on the desktop

OuiLearn also runs on Linux, Windows, and macOS. It is the same app as on Android, with the same screens, decks, scheduler, and review queue, built from the shared `core`, `data`, and `ui` modules (see [PORTING.md](PORTING.md)).

## Installing

Each release on GitHub has the desktop packages next to the Android APK. They are named after the system and the release (`OuiLearn-Windows-vX.Y.Z.msi`, `OuiLearn-Linux-vX.Y.Z.flatpak`, and so on), and each comes with a `.sha256` file to check the download:

- a Flatpak for any Linux distribution
- a `.deb` and an `.rpm` for 64-bit PCs
- an `.msi` for Windows, which installs without administrator rights
- two portable Windows `.zip`s, one of them with a French voice
- a `.dmg` for Macs with Apple silicon

The packages are not signed, so Windows and macOS ask once whether to trust them. [INSTALL.md](INSTALL.md) ([in French](INSTALL.fr.md)) has the steps for each system, including those warnings, updating, and uninstalling. Each release also carries the guide as a web page. Test builds of a pull request are on its **Desktop packages** run in the Actions tab, under Artifacts, with the build's own file names.

## Your progress

Everything is saved on your computer, in the system's usual place for app data:

| System | Folder |
| --- | --- |
| Linux | `~/.local/share/ouilearn` (or `$XDG_DATA_HOME/ouilearn`) |
| Linux, Flatpak | `~/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn` |
| Windows | `%APPDATA%\OuiLearn` |
| Windows, portable | `data` in the `OuiLearn` folder |
| Windows, Microsoft Store | `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, which Windows deletes when the app is uninstalled |
| macOS | `~/Library/Application Support/OuiLearn` |

On Linux and macOS, OuiLearn makes a new folder open to its owner only, so another account on the computer can't read the learner's notes. A folder that is already there keeps its permissions.

A beta uses the same folder with `-beta` at the end of its name, such as `~/.local/share/ouilearn-beta`, or `data-beta` for the portable version ([Betas](../MAINTAINING.md#betas)).

The files inside have the same names and formats as on Android (see [DATA.md](DATA.md#desktop)). To bring your progress over from a phone, use **Settings → Backups and data → Export backup** there and copy the file to the computer. Then choose **Restore backup** in the desktop app. It works the other way too. There is no syncing between devices.

The Microsoft Store copy keeps its progress apart from an installed `.msi` copy. Its launcher sets `ouilearn.package` to `msix`, and the app then uses a folder named `OuiLearn-Store`, which Windows keeps inside the package and deletes with it. Windows lets no app run anything at that moment. So once setup and the tour are done, the Store copy offers daily automatic backups, once, and **Settings → Backups and data** says that uninstalling deletes its progress.

Only one copy of OuiLearn opens the folder at a time. Opening the app a second time brings the open window to the front, or back from the tray if it is there.

### Opening a backup

A double-click on a `.ouilearn` file opens OuiLearn, and **Settings** asks before restoring it, as for a file picked there. In setup, before the first card, there is nothing to replace, so setup goes on from the backup at once. On setup's last pages and during the tour the file waits until they are done (`OpenedBackup`). A file that is no backup, or that has a password, is dealt with as if it had been picked in Settings.

The system starts OuiLearn with the file's path. If a copy is open already, the second one hands the path over in the `.show` file by which it asks for the window (`SingleInstance.askToShow`), and ends. macOS hands over the file as an event instead (`Main.kt`). While a start problem is on screen, the file waits for the data to open. If the learner chooses a backup there, that one is asked about and the other is dropped.

Each package tells its system of the file type, and takes it away again when it is uninstalled. The portable Windows versions change nothing on the computer, so there a backup opens by **Open with**.

## What is different from the phone

The list of features is the same. This section covers what a computer adds or does its own way. The home-screen widget, launcher shortcuts, the choice of app icon, wallpaper colours, and vibration are only on phones.

### The window

The first time, OuiLearn opens maximised, with the taskbar or the Dock still in sight. Restored, the window is 1280 × 820, or nine tenths of a smaller screen. After that, OuiLearn remembers its size and place, and whether it was maximised. A window that was maximised on another screen opens on that screen again. One that would hang off its screen, after a change of scale for instance, is moved onto it. It gets no smaller than 500 × 480, or half the width of a small screen, so it fits beside another window. Java gives Windows that size in the screen's own dots, so on a scaled screen the window can be made smaller there, and OuiLearn widens it again to a phone's 360. In a window narrower than 600 the tabs move to the bottom, as on a phone. Leaving full screen goes back to the window it came from. Some Linux window managers open a window a few pixels off the size asked for, or not maximised, and OuiLearn puts that right once (`OpenedWindow`).

The title names the open page, such as "Browse – OuiLearn". On a Mac it leaves out the app's name, which the menu bar has.

The app follows the computer between light and dark while it runs, on Linux through the desktop portal (`SystemColors`). A Mac draws its title bar and file panels to match the theme in Settings, and a theme picked there reaches them at the next start.

The window has the colour of its pages from the moment it opens (`AppWindow`). Java would leave it grey, and Skiko has the system leave alone the part it draws on, which on Linux shows black until the first page is drawn. So there `LinuxCanvas` has the system clear that part while the window opens, or comes back from the taskbar or the tray. Once the page is drawn it no longer does, since that would make the window flicker while it is resized. It uses parts of Java that the packages open to it (`linuxCanvas` in `desktop/build.gradle.kts`).

Java draws a window on Linux at whole scales only, so at 125, 150, or 175% the app makes up the rest itself (`LinuxScale`). It reads the scale when it starts.

The pages move at the screen's own rate. Skiko asks for it on Linux through `libXrandr.so`, a name that only developers' packages have, and would draw 60 times a second without it. So the Linux packages bring a small library of that name (`desktop/packaging/screen-rate/screen-rate.c`, built by `screenRate` in `desktop/build.gradle.kts`), and `ScreenRate` loads it at the start. It asks the system's own library and gives Skiko the rate of the fastest screen that is on. While every screen is off, or on a virtual one without a rate, Skiko would work out a rate of 0 and never draw again, so it then gets no answer and takes 60.

A wide window shows more at once, the same way a tablet does. [Wide screens](FEATURES.md#wide-screens) describes the layouts.

### Menus and keys

| Menu | What it has |
| --- | --- |
| File | Study now, Back up now (into the automatic backup folder, once one is chosen), Close window, and Quit |
| View | The text size, full screen, the tray icon, and what closing the window does |
| Go | Back, the five pages, and search |
| Window, on a Mac only | Minimise and Zoom |
| Help | Keyboard shortcuts, the tour, and About |

On Linux and Windows the app draws the bar and its menus itself, above the pages (`AppMenuBar.kt`). Java's own menus each open as a small window, which showed white for a moment before it was drawn. The bar has the app's font and colours, grows with **App size**, and has the colour of the sidebar where there is one. The entries are listed once, in `AppMenus.kt`, for this bar and for the Mac's.

| Keys, on Linux and Windows | What they do |
| --- | --- |
| Alt and a menu's letter | Open that menu. The letters are underlined while Alt is down, or always if Windows is set to do so |
| F10 | Open the first menu, or close the open one |
| Alt pressed and released alone | Mark the first menu without opening it |
| Left and Right | The menu before or after |
| Up, Down, Home, and End | Go through the menu |
| Enter or Space | Choose the marked entry |
| Esc, Tab, or Alt | Close the menu |

The bar never takes the keyboard focus. It sees each key before the page does and keeps those it uses, so the page has its place, or its text field, as it was once the menu closes. A shortcut with Ctrl or Alt closes the menu and works as usual. While a dialog or a panel is over the page, the bar waits under it, and the shortcuts still work, each with all of its keys (`MenuEntry.otherKeys`). A page they open closes the list of shortcuts.

On a Mac, About, Settings, and Quit are in the OuiLearn menu, and the menu of the icon in the Dock has Study now and Search.

| Keys | On a Mac | What they do |
| --- | --- | --- |
| Ctrl 1 to Ctrl 5 | ⌘1 to ⌘5 | The five pages |
| Ctrl K or Ctrl F | ⌘K or ⌘F | Search |
| Ctrl comma | ⌘ comma | Settings |
| Ctrl / or F1 | ⌘ / | The list of every shortcut |
| Esc, Alt Left, or the mouse's back button | Esc, ⌘ [, or the mouse's back button | Close a window, panel, or dialog, or else go back |
| Tab, Shift Tab | The same | The next or the previous button, row, or field |
| The arrows | The same | The next button, tile, or row in that direction, or a little further down or up the page |
| F6 | The same | From a list to the page beside it, and back |
| Shift F10, or the menu key | Shift F10 | The menu of a right-click |
| Page Up and Page Down | The same | Scroll by a screen |
| Home and End, or Ctrl Home and Ctrl End | Home and End, or ⌘ ↑ and ⌘ ↓ | Go to the top or the end |

The arrows also go from the page to the tabs beside it and back. They aren't in the app's own list of shortcuts.

A frame shows which button or row the keyboard is on, and a click with the mouse takes it away. Space and Enter then do what the page has them for, such as showing the answer, and don't press the button again. A page left with the keyboard has it in the same place when you come back.

In a list with a page beside it, the up and down arrows go from row to row. Enter opens the row there, or goes into its page if it is open already, and Esc comes back to the list. In the search, Enter opens the first result and the down arrow goes to the results. Enter held down counts once, so the answer it checks stays on the page.

The scrolling keys move the list that has the focus or was clicked last, or else the page's main list. The keys for studying, answering, and searching are those of a keyboard on Android ([Keyboard](FEATURES.md#keyboard)). The menus, the keys, and the shortcut list all come from one table, `AppShortcuts` in `ui/components/ShortcutTable.kt`.

Java names some keys of a French or a Canadian keyboard by its own rules, so `WindowKeys.kt` puts them right. On Linux Java names every key by the first keyboard in the system's list, so the keys there go by the keyboard in use instead, and the number row by the place of the key. On a Mac, a sign with ⌘ goes by what the key writes. Ctrl and + works with the + key of any layout and on the keypad, and so do Ctrl 1 to Ctrl 5 with Num Lock on. With it off, the keypad sends the arrows, Home, and End.

### The mouse

- Icon buttons show their name when the mouse rests on them.
- Right-clicking a word in Browse, among the search results, in a topic's word list, or among the words that keep slipping on Progress opens a menu: open the word, add it to your cards, mark it **I know it**, stop showing it, or copy the French.
- Right-clicking the card while studying shows the marks of the ⋮ menu and the word's page, and once the answer shows, the French to copy. Shift F10 or the menu key opens these menus too, and on Today the menu that moves a practice tile. A word in a sentence built from tiles has the same menu.
- Long lists and pages have a scrollbar to drag. On a page that keeps to a column, the scrollbar is at the window's edge, and the wheel also works over the empty space at the sides.
- The French on a word's page, in a lesson, and in a text in Reading can be selected and copied. A click on a word still opens its meaning. A right-click on a paragraph or an example has **Copy the French**, which copies all of it.
- A finger scrolls on a Windows touchscreen. Windows doesn't bring up its touch keyboard by itself in OuiLearn, since Java asks for it only in its own text fields. Its icon on the taskbar opens it: in Windows 11, **Settings → Personalisation → Taskbar → System tray icons → Touch keyboard**.

### Text size

The size setting enlarges the whole page here, and a large window starts out with larger pages ([The size of the pages on a computer](FEATURES.md#the-size-of-the-pages-on-a-computer)).

On Linux and Windows, Ctrl and scrolling changes **App size** in the slider's 5% steps, one for each notch of a wheel. Windows sends a pinch on a touchpad the same way.

On a Mac, Ctrl and scrolling is the system's own zoom, and the app leaves it alone. There, ⌘ and scrolling changes the size, one step for each scroll Java reports and at most ten a second (`MacScrollZoom`). The limit is needed because a trackpad and a Magic Mouse send many small scrolls that run on after the fingers lift. A pinch on the trackpad works too, with a tablet's steps (`MagnifySteps`, `PinchSteps`). macOS hands a pinch only to Java's own gesture listeners in `com.apple.eawt.event`, which Compose doesn't use, so `listenForPinch` (`MacGestures.kt`) adds one by name to the window's root pane. A build made on a Mac gives the launcher `--add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED` for it. Without that, the pinch does nothing and the rest of the app is unchanged.

Each change, also from the View menu or with Ctrl + and Ctrl − (⌘ on a Mac), shows the new value in a small card at the top of the window (`TextSizePopup`). The card stays while the mouse is over it, and its − and + buttons change the size further. The sidebar's names follow the size, and the sidebar widens to fit them, unless **Resize the tabs with the pages** is off in Settings, Appearance.

### The tray icon and reminders

The tray icon is there on Linux and Windows. It is on by default, and the View menu turns it off. Minimising the window then hides it in the system tray instead of the taskbar, and OuiLearn keeps running so that reminders still come. One left click on the icon brings the window back, and its menu can also start studying, search, or quit. Closing the window quits OuiLearn, unless **Keep running in the tray when closed** is ticked in the View menu.

A window in the tray is hidden rather than minimised, and Compose would let its pages run on. `StoppedInTray` stops them as it stops those of a minimised window, so a card whose wait is over isn't read aloud and a text pauses.

A card, a text, a list, or a routine that isn't saved yet stays as a [draft](FEATURES.md#drafts), so closing the window or quitting asks nothing. Only when the draft couldn't be written, on a full disk say, the app asks first (`FormDrafts.saveNow`, `CloseQuestion`). Hiding the window in the tray doesn't ask even then. On a Mac, ⌘Q asks, but **Quit** in the app's menu or the Dock doesn't, because Java can't tell those from the Mac shutting down (`QuitKey`).

On Linux the icon is offered over D-Bus as a StatusNotifierItem, which is how KDE Plasma, and GNOME with the AppIndicator extension, read tray icons. That keeps its clear background and lets clicks reach it on Wayland, and it works where Java sees no tray, as on Sway. Where no such tray host runs, Java's own tray icon is used. It opens once the app's window has the keyboard, which the icon would otherwise keep for itself until the learner had been to another window. Java isn't told when the desktop offers that icon the keyboard (`KeyboardLeftToApp`), or the first text field after a start would lose its cursor. A desktop that has the service but no panel to show icons counts as having none. OuiLearn looks again for about two minutes after it starts, since it can open with the session, before the panel does.

Reminders come as desktop notifications at the times set in Settings, while OuiLearn is open in a window or in the tray. Settings says so under the switch. A reminder the computer slept through comes when it wakes, unless the study day it was for is over by then. If the computer's clock was set ahead and then set right, the next reminder is worked out again. On Linux a new reminder closes the last one, and opening the window closes it too. It isn't sent as a replacement, since KDE Plasma shows no pop-up for a notification that replaces an expired one.

On Linux and Windows, clicking a notification opens OuiLearn (on Linux through the desktop's notification service over D-Bus). On macOS the notification comes from Script Editor, and a click opens Script Editor instead, since only a signed app can send its own.

### Starting with the computer

**Start with the computer** is in **Settings > General**, under the reminders, and is off until the learner turns it on. At each login the computer then starts OuiLearn with `--background`, and it opens without its window: in the tray, or in the Dock on a Mac. A Linux desktop without a tray, or a learner who has turned the icon off, gets the window minimised. If OuiLearn is open already, nothing happens. A problem that keeps the data from opening still shows its window.

The choice is kept by the computer and not by OuiLearn (`LoginStart.kt`), so its own settings can change it too, and Settings asks how it stands each time it shows the switch. Backups leave it out, and Reset turns it off.

| Package | What starts it | When OuiLearn is uninstalled |
| --- | --- | --- |
| `.deb`, `.rpm` | `~/.config/autostart/ouilearn.desktop` | The file stays, as the folder with the progress does. Desktops pass over it, because the program it names (`TryExec`) is gone |
| Flatpak | A file there that the desktop portal writes (`BackgroundPortal.kt`). A desktop whose portal can't do that has no switch | The file stays, and its command fails |
| `.msi` | The value `OuiLearn` in the registry's `Run` key for the account | The uninstaller deletes it (`msiPackageFiles` in `desktop/build.gradle.kts`). An update keeps it |
| Microsoft Store | The startup task in the package's manifest | Windows removes it. If the learner turned it off in Windows' own settings, only they can turn it on again, and there |
| `.dmg` | `~/Library/LaunchAgents/io.github.anotheropencontributor.ouilearn.plist` | It deletes itself at the next login |

The portable Windows versions have no switch. They may be on a stick that isn't there at the next login, and nothing would clear the entry once the folder is deleted. A Mac app opened from its disk image has none either, nor one that macOS runs from a temporary copy because it was never moved out of Downloads.

On Windows and a Mac the entry has the path of the app, so a copy that was moved puts the new one in the next time it is opened.

### Speech

The Linux packages bring a French voice, and so does one of the two portable Windows versions. Otherwise, speech on Windows and a Mac uses the computer's own voices. When there is no French voice, nothing is read. **Listen** on a text and **Settings** then say how to add one, and a button opens the system's settings (`ComputerSettings`). When a word can't be read, a message says so once each time the app is opened.

| System | Voices |
| --- | --- |
| Linux | Siwis, a natural voice from France, for either accent. No free Québec voice of good quality was found. **Voice** in **Settings > Audio and sound** changes to the computer's own voice, and is there only where the computer can read French (`Settings.computerVoice`, which stays out of backups). If that voice fails, Siwis reads. The computer's voice is the one Speech Dispatcher picks, or eSpeak NG, which sounds robotic. [Pied](https://pied.mikeasoft.com), for example, adds one to the whole computer. Speech Dispatcher gives such a voice its text in Latin-1, so OuiLearn writes œ as oe for it. If Siwis doesn't work, Speech Dispatcher reads, or eSpeak NG where Speech Dispatcher isn't installed, doesn't start, or lists no French voice. The Flatpak can't reach the computer's own voices, so it has no **Voice** setting, and brings eSpeak NG for when Siwis doesn't work |
| macOS | The French voices, such as Thomas for France and Amélie for Québec, when they are installed. One downloaded in a better quality (Premium or Enhanced) comes first. The robotic ones macOS 13 added, such as Eddy and Flo, are used only when there is no other |
| Windows | The Windows speech voices, once a French one is added. An installer can't bring one: an MSIX package installs only itself, and the MSI asks for no administrator. The Québec voices are in Windows' newer list (OneCore), which the app asks when the older one has none for the accent. In the portable version with a voice, Siwis reads, as on Linux, and **Voice** changes to the Windows voice where there is a French one. If one of the two fails, the other reads |

`desktop/packaging/french-voice` makes the voice. `build.sh` builds [Piper](https://github.com/OHF-Voice/piper1-gpl), which reads with Siwis, and `french-voice.cpp`, the program the app calls: `ouilearn-french-voice <speed>`, with the text on its input. At a speed of 1 it reads a little slower than Siwis was recorded and rests a quarter of a second longer between sentences (`PACE` and `REST`), so a text takes about as long as on an Android phone. Siwis stretches only speech and not its pauses, so `length_scale` makes up for that. eSpeak NG gets 145 words a minute at a speed of 1 for the same reason. On Linux it plays through PulseAudio, which PipeWire stands in for on most systems. With `raw` after the speed, it writes the sound to its output instead, for checks where there is no sound card. It exits with 0 once it has read, with 4 when it can't play sound, and with anything else when the voice doesn't work. In both cases the computer's own voice reads, after a 4 only that one text, since eSpeak NG can also play without PulseAudio. The packages keep it in the `french-voice` folder of the app's resources. A build without that folder reads with the computer's own voices.

`build.sh <folder> windows` makes the same for Windows, on Linux with MinGW-w64:

- The program moves to its own folder and opens its files from there by their plain names, so the folder's path can have any letters.
- ONNX Runtime is built from its source, with the changes MSYS2 makes for MinGW-w64. Microsoft's own build sends events about its use to Microsoft where Windows allows that. Any build made with Visual C++ also needs Microsoft's runtime libraries, which can't be shipped beside a program under the GPL.
- Building ONNX Runtime takes most of half an hour, so `onnxruntime-windows.sh` does that part by itself and `french-voice.yml` keeps the result in GitHub's cache. Pull requests build it again only when that script or `windows.cmake` changes. A release never takes the kept files, and builds its own beside the installers.
- `onnxruntime-windows.sha256` lists the files that the script makes, which are the same each time. The workflow warns when they differ.
- The script stops if a library is needed that neither comes along nor is part of Windows.

### Clock and time zone

Times are written on the computer's own 12- or 24-hour clock. Java knows only the region, so the app asks the system (`SystemClockFormat`):

- on Windows, the short time format in the registry
- on a Mac, the **24-hour time** switch (`AppleICUForce24HourTime` or `AppleICUForce12HourTime` in the global defaults)
- on GNOME, the clock format, which the Flatpak reads through the desktop portal

Elsewhere, and when the switch was never changed, the region decides, such as 7:30 PM in the US and Canada and 19:30 in Britain and France. On Linux that is the region set for times (`LC_TIME`), which KDE Plasma can set apart from the language. The app asks again every ten minutes and when its window comes to the front, and keeps the last answer when the system is slow to reply. It asks for the reduced motion setting at the same times, and on a Mac whether VoiceOver runs, so that **Undo** stays until it is answered.

OuiLearn reads the computer's time zone again each minute, so the study day and the reminders follow a laptop taken to another one. The Flatpak is the exception: Flatpak gives the app the time zone it had when it started, so a new one counts from the next start.

### Backups and files

Automatic backups go to a folder you pick, once a day while OuiLearn is open. The last seven of each device are kept, as on Android. Backups, restores, and the Anki export use the system's own file dialogs. On Linux those are GTK's, and the window asks for the keyboard again once one closes, since Java turns it down while the dialog is still closing. The `.deb` and the `.rpm` recommend GTK 3, and without it Java's plain dialog opens.

## Building

The desktop app is the `desktop` module. It needs the same JDK and Android SDK as the Android app, since the shared modules build for both. On Linux it also needs a C compiler (`cc`).

```sh
./gradlew :desktop:run                               # run it
./gradlew :desktop:jvmTest                           # its tests, with -Pouilearn.desktopTestForks=2 in less time and more memory, or half of them with -Pouilearn.testPart=1/2
./gradlew :desktop:runtimeTest                       # the same tests on the Java runtime the packages bundle, or half of them with -Pouilearn.testPart=1/2
./gradlew :desktop:packageDistributionForCurrentOS   # .deb and .rpm, .msi or .dmg for this system
./gradlew :desktop:createDistributable               # the app folder the Flatpak is built from
./gradlew :desktop:msixLayout                        # on Windows, the Microsoft Store package's folder
```

### Where the code is

The module is in `desktop/src/jvmMain/kotlin/app/ouilearn/desktop`. It takes the deck files and sounds from the app module's assets, so both ship the same content.

| File | What it does |
| --- | --- |
| `Main.kt` | Finds the data folder (`DataFolder`), makes sure no other copy has it open (`SingleInstance`), and opens the window |
| `DesktopStart.kt`, `StartProblemPage.kt` | Opens the learner's data, and shows a window when that can't be done: the disk is full, the database is damaged or from a newer version, the folder can't be used or locked, the computer runs no programs from the temporary folder and the data folder, or it refuses SQLite's library |
| `DesktopContainer.kt` | The desktop's `AppServices`: the database, the settings, and the small `.json` files |
| `AppMenus.kt`, `AppMenuBar.kt` | What is in the menus, and the bar that Linux and Windows show them in |
| `AppContextMenu.kt` | The menu of a right-click, drawn like those of the bar |
| `DesktopWindow.kt` | The window with its tray icon (`DesktopTray`, and `StatusNotifierTray` on Linux), and saved place (`WindowPlace`) |
| `SkiaLayers.kt`, `LinuxCanvas.kt`, `ScreenRate.kt` | What Skia draws the pages on: the time its animations run by, its colour while the window opens, and the rate of a Linux screen |
| `DesktopSpeaker.kt`, `DesktopSounds.kt`, `DesktopReminders.kt`, `DesktopBackups.kt` | What Android's own services do on a phone. Reminders go out through `Notifier` |
| `Languages.kt` | The interface language and spelling, applied through Java's default locale. It always has a country (`fr-FR`), because Java takes the first day of the week from it |
| `MicrosoftStoreListing.kt` | Opens OuiLearn in the Microsoft Store for a review, in the Store copy only |
| `LoginStart.kt`, `BackgroundPortal.kt` | Opens OuiLearn at a login, in the way of each system |
| `StoredBackupOffer.kt` | Whether the Microsoft Store copy has made its one-time offer of daily backups (`BackupOfferDialog` in `ui`) |

### Packages

`.github/workflows/desktop.yml` builds the packages on Linux, Windows, and macOS:

- the installers
- the portable Windows zip, which is the app folder from `createDistributable` with a launcher that sets `ouilearn.data` to the `data` folder beside it
- the portable Windows zip with a voice, which is that zip with the `french-voice` folder and its own mark added
- the Microsoft Store package (see [MICROSOFT_STORE.md](MICROSOFT_STORE.md))
- the Flatpak bundle, from `desktop/packaging/flatpak`, with eSpeak NG to fall back on. The workflow adds the version and the date of the commit to its AppStream file, where Flatpak and the software centres read them

The desktop tests run beside the packages, on the runtime they bundle, in the **Tests** jobs: two for each system, with half of the test classes each. Packages can therefore be on a run whose tests failed. A release can't be saved from such a run.

The job **Open the Mac app** takes the finished app out of the `.dmg`, opens it, and waits for its first page, its database, and SQLite's library from inside the app.

It runs on every pull request that changes the desktop app or the Gradle build files, on demand, and for each release. For a release, the Release workflow runs it on the release's commit and attaches the files, renamed after the release tag, to the draft.

The launcher of each package names it in the `ouilearn.package` property, for About and bug reports (`InstalledFrom.kt` in `ui`). A new package needs a name there, in `InstalledFrom.jvm.kt`, and in the strings.

| Package | Name | Set by |
| --- | --- | --- |
| `.deb`, `.rpm`, `.msi` | `deb`, `rpm`, `msi` | The tasks `debApp`, `rpmApp`, and `msiApp`, which copy the app folder for the package and mark the copy |
| `.dmg` | `dmg` | `createDistributableImpl` on a Mac. Changing the launcher later would break the app's signature |
| Flatpak | `flatpak` | The build commands in `desktop/packaging/flatpak` |
| Portable Windows zip | `portable` | The Desktop packages workflow |
| Portable Windows zip with a voice | `portable-voice` | The same, when it adds the voice |
| Microsoft Store | `msix` | `msixLayout` |

A backup's file type is `application/x-ouilearn-backup` on Linux and Windows, and `app.ouilearn.backup` on a Mac, as on iOS. jpackage writes it into the `.deb`, the `.rpm`, and the `.msi` (`fileAssociation` in `desktop/build.gradle.kts`), which also has the Mac's. The Flatpak has it in a `.mime.xml` file, and the Microsoft Store package in its manifest.

The Mac app lists its languages in its `Info.plist` (`CFBundleLocalizations`, in `desktop/build.gradle.kts`). System Settings reads them there to offer OuiLearn a language of its own.

Each package carries the GNU GPL v3 and the third-party notices (`LICENSE` and `NOTICE.md`) in the `resources` folder of its app folder. The Flatpak also has them under `/app/share/licenses`.

The `.rpm` keeps OuiLearn in the applications menu through an update, which takes some work. As jpackage writes it, the package adds the menu entry after installing and removes it before uninstalling, and since an update runs the old version's removal last, the entry would be lost each time. So `linuxPackageFiles` in `desktop/build.gradle.kts` writes the spec from jpackage's own template with two changes: the entry is added once the whole update is done (`%posttrans`), and removed only when the package is uninstalled. The Desktop packages workflow installs the `.rpm`, installs it again over itself, and checks that the entry is still there. The `.deb` runs its scripts the other way round and needs no change.

The same task makes the menu entry of both packages from the Flatpak's file, so all three have the same names, French texts, and search words. It packs the `.rpm` with zstd, gives it the app's description as its summary, and has it require the system's libraries that Java and Skia load, which jpackage can't work out on Ubuntu. It also has them recommend PulseAudio's library, which the French voice plays through, the voices to fall back on (Speech Dispatcher or eSpeak NG), and GTK 3.

On Linux the launcher limits Java's heap to 768 MB and has Java and the system's allocator hand back what is free while the app rests (`linuxMemory`).

SQLite's library is a file of its own in each package, in the `sqlite` folder of the app's resources. The Gradle task `sqliteLibrary` takes the one for the system out of the driver's `.jar`, where the driver would unpack it into the temporary folder at each start. If the file is missing or the computer refuses it, the app lets the driver do that after all (`SqliteLibrary` in `DesktopStart.kt`). On Windows, such copies stay behind, also those of 2.1.1 and earlier, and the app deletes them (`OldLibraries.kt`).

Each package carries its own Java runtime, with only the modules listed in `runtimeModules` in `desktop/build.gradle.kts`, not the whole JDK. The Desktop packages workflow builds with the newest Temurin 21 that Adoptium offers, not the runner's own copy, so a package has Java's security fixes up to the day it was built. The workflow fails if the download has no valid Adoptium signature, or while Adoptium's download service is down.

- `./gradlew :desktop:suggestRuntimeModules` lists the modules jdeps finds in the app and its libraries. The list adds the ones reached only at run time, such as French locale data and the bridge screen readers use on Windows.
- Of the locale data in `jdk.localedata`, it keeps English and French in every region (`runtimeLocales`, jlink's `--include-locales`). That is about 25 MB less than all of it. A new interface language goes there too.
- A missing module fails only when the app reaches it. So the Desktop packages workflow runs `runtimeTest` on each system: the desktop tests, including `RuntimeModulesTest`, on a runtime linked from the same list. Add a module there when a new library or Java API needs one.

The version is the Android app's. The desktop build reads `versionName` and `versionCode` from `app/build.gradle.kts`, and the About screen shows the same version. Each system has its own rules for version numbers:

- The Windows installer only takes numbers. A release installs as its own number, and a beta of X.0.0 takes 99 of the major version before, so 2.0.0-beta.1 installs as 1.99.1 and 2.0.0 replaces it. 1.0.0's release candidates installed as 0.9 plus the candidate's number (1.0.0-rc.18 was 0.9.18).
- macOS doesn't accept a version starting with 0. A Mac app is updated by dragging the new one over it, which compares no versions. So on a Mac the version drops any suffix, and the build number is the Android `versionCode`: 1.0.0-rc.18 showed as 1.0.0 (21), and 1.0.0 as 1.0.0 (22).
- The Linux packages keep the full version and write a pre-release's suffix after a tilde (1.0.0~rc.18), which sorts it before the release itself.
- The Microsoft Store takes four numbers, the first not 0 and the last 0, so its package keeps the version's first two numbers and carries the `versionCode` in the third: 1.2.0 is 1.2.25.0, and 2.1.0 is 2.1.30.0.

### The class archive

The `.deb`, the `.rpm`, and the Flatpak have a file `classes.jsa` beside the `.jar` files. It holds the app's classes as Java has them in memory, read and checked (Java calls this class data sharing). With it the first page shows in about half the time, for about 100 MB more on the disk and 21 MB more in the download. It takes the place of what Java would otherwise build in memory, so the app needs about as much memory as without it.

- `desktop/packaging/class-archive.sh` makes it, in about half a minute. It opens the app folder on a display of its own, notes the classes that are loaded, and has Java write them out. The Desktop packages workflow runs it before it makes the packages. A package made without it only starts more slowly.
- Java takes the archive only with the same Java and the same `.jar` files, at the path they had when it was made: `/opt/ouilearn`, or `/app/lib/ouilearn` in the Flatpak. Otherwise it starts without. The launcher also has Java check the archive's sums first (`-XX:+VerifySharedSpaces`), which takes less than a tenth of a second, because a damaged archive would crash it.
- `desktop/packaging/check-start.sh` starts an installed copy, and fails if Java doesn't take the archive or SQLite's library isn't the packaged one. The workflow runs it on all three packages.
- Windows and the Mac have none. Someone can put the app in any folder there, so an archive made beforehand wouldn't fit.
