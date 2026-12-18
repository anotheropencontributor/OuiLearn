# OuiLearn on the desktop

OuiLearn also runs on Linux, Windows and macOS. The desktop app is the same app as on Android: the same screens, the same decks, the same scheduler and one review queue, built from the shared `core`, `data` and `ui` modules (see [PORTING.md](PORTING.md)).

## Installing

The packages are attached to each release on GitHub, next to the Android APK, named after the system and the release (`OuiLearn-Windows-v1.0.0.msi`, `OuiLearn-Linux-v1.0.0.flatpak` and so on), each with a `.sha256` file to check the download: a Flatpak for any Linux distribution, a `.deb` and an `.rpm` for 64-bit PCs, an `.msi` for Windows that installs without administrator rights, a portable Windows `.zip`, and a `.dmg` for Macs with Apple silicon. They are not signed, so Windows and macOS ask once whether to trust them. [INSTALL.md](INSTALL.md) ([in French](INSTALL.fr.md)) has the steps for each system, including those warnings, updating and uninstalling; each release carries it as a web page too. Test builds of a pull request are on its **Desktop packages** run in the Actions tab, under Artifacts, with the build's own file names.

## Your progress

Everything stays on your computer, in the system's usual place for app data:

| System | Folder |
| --- | --- |
| Linux | `~/.local/share/ouilearn` (or `$XDG_DATA_HOME/ouilearn`) |
| Linux, Flatpak | `~/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn` |
| Windows | `%APPDATA%\OuiLearn` |
| Windows, portable | `data` in the `OuiLearn` folder |
| Windows, Microsoft Store | `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, which Windows deletes when the app is uninstalled |
| macOS | `~/Library/Application Support/OuiLearn` |

The files inside have the same names and formats as on Android (see [DATA.md](DATA.md#desktop)). To bring your progress from a phone, use **Settings → Backups and data → Export backup** there, copy the file to the computer, and choose **Restore backup** in the desktop app; it works the other way too. There is no syncing between devices.

The Microsoft Store copy keeps its progress apart from an installed `.msi` copy: its launcher sets `ouilearn.package` to `msix`, and the app then uses a folder named `OuiLearn-Store`, which Windows keeps inside the package. Windows deletes that folder when the Store copy is uninstalled and lets no app run anything at that moment, so once setup and the tour are done the Store copy offers daily automatic backups, once, and **Settings → Backups and data** says that uninstalling deletes its progress.

Only one copy of OuiLearn opens the folder at a time. Opening it again brings the open window to the front, from the tray if it is there.

## What is different from the phone

- Window: OuiLearn remembers its size and place, and whether it was maximised. It opens no smaller than 760 × 560, so the tabs are always the side rail or sidebar.
- Window title: the page that is open, such as "Browse – OuiLearn".
- Menu bar: File (Study now, Back up now into the automatic backup folder once one is chosen, Close window, Quit), View (text size, full screen, the tray icon and what closing the window does), Go (Back, the five pages and search, Ctrl 1 to Ctrl 5 and Ctrl K) and Help (Keyboard shortcuts, the tour, About). Alt and a menu's first letter opens it. On a Mac the shortcuts use Cmd, are shown as ⌘, and About, Settings and Quit are in the OuiLearn menu. The menus, the keys and the shortcut list come from one table (`AppShortcuts` in `ui/components/ShortcutTable.kt`).
- Keys: Ctrl / or F1 lists every shortcut (Cmd / on a Mac). Esc, Alt Left (Cmd [ on a Mac) and the back button on a mouse go back, closing a panel or dialog first. Ctrl F searches as well as Ctrl K, and Ctrl comma opens Settings. The study and search keys are the same as with a keyboard on Android, and so are the number keys that pick an answer and Enter or Space for the next question, shown on the buttons. Icon buttons show their name when the mouse rests on them.
- Mouse: a right click on a word in Browse, a topic's word list or the hardest words on Progress opens a menu to open it, add it to the cards, mark it as mastered, stop showing it or copy the French. A right click on the card while studying has the ⋮ menu's marks and the word's page, and the French to copy once the answer shows. Shift F10 or the menu key opens these menus from the keyboard. Long lists and pages have a scrollbar to drag. The French on a word's page, a lesson and a text in Reading can be selected and copied; a click on a word still opens its meaning.
- Setup and the tour: on a wide window setup is a card with its steps listed down the side, any of which can be clicked, and Enter does what the main button does. The tour stands beside the sidebar item it is about, turns with the arrow keys and Enter, and ends with a page on the keyboard and mouse.
- Wide windows: Settings lists its folders beside the open one, Progress shows two columns, and Topics and Lessons show their cards in a grid. Tablets get the same layouts at the same widths.
- Tray icon (Linux and Windows, View menu; on): minimising the window hides it in the system tray instead of the taskbar, and OuiLearn keeps running there, so reminders still come. Clicking the icon brings the window back (one left click, on Windows too), and its menu also starts studying, searches or quits. Closing the window quits OuiLearn, unless **Keep running in the tray when closed** is ticked in the View menu. The icon needs a desktop that shows tray icons, as KDE Plasma and Windows do. On Linux it is offered over D-Bus as a StatusNotifierItem, the way Plasma (and GNOME with the AppIndicator extension) reads tray icons, so it keeps its clear background and clicks reach it on Wayland too; where no such tray host runs, Java's own tray icon is used.
- **Reminders** come as desktop notifications at the times set in Settings, while OuiLearn is open in a window or in the tray. Settings says so under the reminder switch. Clicking one opens OuiLearn on Linux (through the desktop's notification service over D-Bus) and Windows. On macOS the notification comes from Script Editor, which a click opens instead; this needs a signed app to change.
- Speech uses the computer's own voices: Speech Dispatcher on Linux, or eSpeak NG where it isn't installed (the Flatpak brings eSpeak NG); the French voices of macOS (Thomas for France, Amélie for Québec, when installed); and the Windows speech voices, with a French language pack installed. eSpeak NG sounds robotic and has no Québec accent.
- **Automatic backups** go to a folder you pick, once a day while OuiLearn is open, keeping the last seven, as on Android.
- Files: backups, restores and the Anki export use the system's own file dialogs.
- Not on the desktop: the home-screen widget, launcher shortcuts, the app icon choice, wallpaper colours and vibration.

## Building

The desktop app is the `desktop` module. It needs the same JDK and Android SDK as the Android app, since the shared modules build for both.

```sh
./gradlew :desktop:run                               # run it
./gradlew :desktop:jvmTest                           # its tests
./gradlew :desktop:runtimeTest                       # the same tests on the Java runtime the packages bundle
./gradlew :desktop:packageDistributionForCurrentOS   # .deb and .rpm, .msi or .dmg for this system
./gradlew :desktop:createDistributable               # the app folder the Flatpak is built from
./gradlew :desktop:msixLayout                        # on Windows, the Microsoft Store package's folder
```

`.github/workflows/desktop.yml` builds the installers on Linux, Windows and macOS, the portable Windows zip (the app folder from `createDistributable`, with its launcher setting `ouilearn.data` to the `data` folder beside it), the Microsoft Store package (see [MICROSOFT_STORE.md](MICROSOFT_STORE.md)) and the Flatpak bundle (from `desktop/packaging/flatpak`, with eSpeak NG built in) on every pull request that changes the desktop app or the Gradle build files, on demand, and for each release: the Release workflow runs it on the release's commit and attaches the files, renamed after the release tag, before it publishes the release.

Each package carries the GNU GPL v3 and the third-party notices, `LICENSE` and `NOTICE.md`, in the `resources` folder of its app folder; the Flatpak has them under `/app/share/licenses` too. Each package carries its own Java runtime with only the modules listed in `runtimeModules` in `desktop/build.gradle.kts`, not the whole JDK. `./gradlew :desktop:suggestRuntimeModules` lists the modules jdeps finds in the app and its libraries; the list adds the ones reached only at run time, such as French locale data and the bridge screen readers use on Windows. A module that is missing fails only when the app reaches it, so the Desktop packages workflow runs `runtimeTest` on each system before packaging: the desktop tests, including `RuntimeModulesTest`, on a runtime linked from the same list. Add a module there when a new library or Java API needs one.

The version is the Android app's: the desktop build reads `versionName` and `versionCode` from `app/build.gradle.kts`, and the About screen shows the same version. The Windows installer only takes numbers, so the release candidates of 1.0.0 installed there as 0.9 and the candidate's number (1.0.0-rc.18 was 0.9.18); 1.0.0 and the versions after it install as their own number, which is higher, so each replaces the one before. macOS doesn't accept a version starting with 0, and a Mac app is updated by dragging the new one over it, which compares no versions, so on a Mac the version drops any suffix and the build number is the Android `versionCode`: 1.0.0 shows as 1.0.0 (22), as 1.0.0-rc.18 showed as 1.0.0 (21). The Linux packages keep the full version, and write a pre-release's suffix after a tilde (1.0.0~rc.18), which sorts it before the release itself. The Microsoft Store takes four numbers, the first not 0 and the last 0, so its package carries the `versionCode` in the third: 1.0.0 is 1.0.22.0.
