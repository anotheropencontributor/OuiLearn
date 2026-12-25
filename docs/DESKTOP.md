# OuiLearn on the desktop

OuiLearn also runs on Linux, Windows, and macOS. The desktop app is the same app as on Android, with the same screens, the same decks, the same scheduler, and one review queue. It is built from the shared `core`, `data`, and `ui` modules (see [PORTING.md](PORTING.md)).

## Installing

Each release on GitHub has the desktop packages next to the Android APK. They are named after the system and the release (`OuiLearn-Windows-vX.Y.Z.msi`, `OuiLearn-Linux-vX.Y.Z.flatpak`, and so on), and each comes with a `.sha256` file to check the download:

- a Flatpak for any Linux distribution
- a `.deb` and an `.rpm` for 64-bit PCs
- an `.msi` for Windows, which installs without administrator rights
- a portable Windows `.zip`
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

The Microsoft Store copy keeps its progress apart from an installed `.msi` copy. Its launcher sets `ouilearn.package` to `msix`, and the app then uses a folder named `OuiLearn-Store`, which Windows keeps inside the package. Windows deletes that folder when the Store copy is uninstalled, and it lets no app run anything at that moment. So once setup is done, the Store copy offers daily automatic backups, once, and **Settings → Backups and data** says that uninstalling deletes its progress.

Only one copy of OuiLearn opens the folder at a time. Opening the app a second time brings the open window to the front, or back from the tray if it is there.

## What is different from the phone

- Window: the first time, OuiLearn opens maximised, with the taskbar or the Dock still in sight. Restored, the window is 1280 × 820, or nine tenths of a smaller screen. From then on, OuiLearn remembers its size and place, and whether it was maximised. A window that was maximised on another screen opens on that screen again. Leaving full screen goes back to the window it came from, maximised or at its size and place. Linux window managers can open a window a few pixels off the size asked for, or not maximised, so there OuiLearn puts that right once (`OpenedWindow`). It opens no smaller than 760 × 560, so the tabs always show as the side rail or the sidebar.
- Window title: the page that is open, such as "Browse – OuiLearn".
- Menu bar: File has Study now, Back up now (into the automatic backup folder, once one is chosen), Close window, and Quit. View has the text size, full screen, the tray icon, and what closing the window does. Go has Back, the five pages, and search (Ctrl 1 to Ctrl 5 and Ctrl K). Help has Keyboard shortcuts, the tour, and About. Alt and a menu's first letter open that menu. On a Mac the shortcuts use Cmd and show as ⌘, and About, Settings, and Quit are in the OuiLearn menu. The menus, the keys, and the shortcut list all come from one table (`AppShortcuts` in `ui/components/ShortcutTable.kt`).
- Keys: Ctrl / or F1 lists every shortcut (Cmd / on a Mac). Esc, Alt Left (Cmd [ on a Mac), and the back button on a mouse go back, and close a panel or dialog first. Ctrl F searches, like Ctrl K, and Ctrl comma opens Settings. Page Up and Page Down scroll by a screen, and Home and End go to the top and the end (also Ctrl Home and Ctrl End, or Cmd ↑ and Cmd ↓ on a Mac). They scroll the list that has the focus or was clicked last, or else the page's main list. The study and search keys are the same as with a keyboard on Android. So are the number keys that pick an answer and Enter or Space for the next question, which the buttons show. Icon buttons show their name when the mouse rests on them.
- Text size: on Linux and Windows, Ctrl and scrolling changes the app's text size in the slider's 5% steps, one step for each notch of a wheel. Windows sends a pinch on a touchpad the same way. On a Mac, Ctrl and scrolling is the system's own zoom, and the app leaves it alone. There, ⌘ and scrolling changes the size instead, one step for each scroll Java reports and at most ten a second (`MacScrollZoom`). The limit is there because a trackpad and a Magic Mouse send many small scrolls that run on after the fingers lift. A pinch on a Mac's trackpad changes the size too, with a tablet's steps (`MagnifySteps`, `PinchSteps`).
- Pinch on a Mac: macOS hands a pinch only to Java's own gesture listeners in `com.apple.eawt.event`, which Compose doesn't use. `listenForPinch` (`MacGestures.kt`) adds one by name to the window's root pane. A build made on a Mac gives the launcher `--add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED`. Without it, the pinch does nothing and the rest of the app is unchanged.
- Text size card: each change, from a page, the View menu, or Ctrl + and Ctrl − (⌘ on a Mac), shows the **App text size** value in a small card at the top of the window (`TextSizePopup`). The card stays while the mouse is over it, and its − and + buttons change the size from there. The sidebar's names follow the size, and the sidebar widens to fit them, unless **Resize the tabs with the text** is off in Settings, Appearance.
- Mouse: right-clicking a word in Browse's word list, in a topic's word list, or among the words that are still slipping on Progress opens a menu. From there you can open the word, add it to your cards, mark it **I know it**, stop showing it, or copy the French. Right-clicking the card while studying shows the ⋮ menu's marks and the word's page, and once the answer shows, the French to copy. Shift F10 or the menu key opens these menus from the keyboard. Long lists and pages have a scrollbar to drag. On a page that keeps to a column, the scrollbar is at the window's edge, and the wheel scrolls the page from the empty space at its sides too. The French on a word's page, in a lesson, and in a text in Reading can be selected and copied, and a click on a word still opens its meaning.
- Setup and the tour: on a wide window, a setup page has its explanation on the left and its choices on the right. Enter does what the main button does, Space turns the first card, and 1 to 4 answer it. The tour, which follows setup and opens again from Settings or the Help menu, stands beside the sidebar item it is about and turns with the arrow keys and Enter. It ends with a page on the keyboard and mouse.
- Wide windows: Settings lists its folders beside the open one, Progress shows two or three columns, and Lessons shows its cards in a grid. In a maximised window, Browse shows every topic, Conjugation every tense, and the phrases of a lesson and the expressions of a situation stand in pairs. On an ultra-wide screen, a page stands in the middle at 1840 at most. A text, a lesson, a situation, a common mistake, and a word's page show their overview in a panel beside them. The button next to Back hides and shows that panel. While you study, the card stays in the middle of the window and the session's panel (the cards left, the choice between all cards, reviews, and new cards, and the daily goal) stands in the bottom right corner. The arrow at its top folds it down to the goal's bar. The trainers and a lesson's questions keep their question in the middle the same way, with the round in the corner. A page's title and Back stand over the start of what the page shows, and its buttons over the end. While you study or answer questions, the top bar runs across the window. The search, the word list, Grammar, Situations, and Topics show what you open beside the list, and so does Look up. Tablets get the same layouts at the same widths.
- Tray icon (Linux and Windows, on by default, in the View menu): minimising the window hides it in the system tray instead of the taskbar. OuiLearn keeps running there, so reminders still come. Clicking the icon brings the window back (one left click, on Windows too), and its menu can also start studying, search, or quit. Closing the window quits OuiLearn, unless **Keep running in the tray when closed** is ticked in the View menu. The icon needs a desktop that shows tray icons, as KDE Plasma and Windows do. On Linux it is offered over D-Bus as a StatusNotifierItem, which is how Plasma (and GNOME with the AppIndicator extension) reads tray icons. That way it keeps its clear background, and clicks reach it on Wayland too. It is offered wherever such a tray host runs, also where Java sees no tray, as on Sway. Where none runs, Java's own tray icon is used.
- **Reminders** come as desktop notifications at the times set in Settings, while OuiLearn is open in a window or in the tray. Settings says so under the reminder switch. A reminder the computer slept through comes when it wakes, unless the study day it was for is over by then. If the computer's clock was set ahead and then set right, the next reminder is worked out again. On Linux and Windows, clicking a notification opens OuiLearn (on Linux through the desktop's notification service over D-Bus). On macOS the notification comes from Script Editor, and a click opens Script Editor instead. Changing that needs a signed app.
- Speech uses the computer's own voices. On Linux that is Speech Dispatcher, or eSpeak NG where Speech Dispatcher isn't installed (the Flatpak brings eSpeak NG). On macOS it is the French voices, Thomas for France and Amélie for Québec, when they are installed. The robotic voices macOS 13 added, such as Eddy and Flo, are used only when there is no other. On Windows it is the Windows speech voices, with a French language pack installed. eSpeak NG sounds robotic and has no Québec accent. When there is no French voice, **Listen** on a text says how to add one.
- Times: reminder times and the hour a study day starts are written on the computer's own 12- or 24-hour clock. Java knows only the region, so the app asks the system (`SystemClockFormat`): the short time format in the Windows registry, the **24-hour time** switch on a Mac (`AppleICUForce24HourTime` or `AppleICUForce12HourTime` in the global defaults), and the clock format on GNOME, which the Flatpak reads through the desktop portal. Elsewhere, and when the switch was never changed, the region decides, such as 7:30 PM in the US and Canada and 19:30 in Britain and France. On Linux that is the region set for times (`LC_TIME`), which KDE Plasma can set apart from the language. The app asks again every ten minutes, and keeps the last answer when the system is slow to reply. OuiLearn reads the computer's time zone again each minute, so the study day and the reminders follow a laptop taken to another time zone. The Flatpak is the exception: Flatpak gives the app the time zone it had when it started, so a new one counts from the next start.
- **Automatic backups** go to a folder you pick, once a day while OuiLearn is open. The last seven are kept, as on Android.
- Files: backups, restores, and the Anki export use the system's own file dialogs.
- Not on the desktop: the home-screen widget, launcher shortcuts, the app icon choice, wallpaper colours, and vibration.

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

`.github/workflows/desktop.yml` builds these on Linux, Windows, and macOS:

- the installers
- the portable Windows zip, which is the app folder from `createDistributable` with a launcher that sets `ouilearn.data` to the `data` folder beside it
- the Microsoft Store package (see [MICROSOFT_STORE.md](MICROSOFT_STORE.md))
- the Flatpak bundle, from `desktop/packaging/flatpak`, with eSpeak NG built in

It runs on every pull request that changes the desktop app or the Gradle build files, on demand, and for each release. For a release, the Release workflow runs it on the release's commit and attaches the files, renamed after the release tag, before it publishes the release.

Each package carries the GNU GPL v3 and the third-party notices (`LICENSE` and `NOTICE.md`) in the `resources` folder of its app folder. The Flatpak also has them under `/app/share/licenses`.

The `.rpm` keeps OuiLearn in the applications menu through an update. As jpackage writes it, the package adds the menu entry after installing and removes it before uninstalling. An update runs the old version's removal last, so the entry was lost each time. `rpmSpec` in `desktop/build.gradle.kts` writes the spec from jpackage's own template with two changes: the entry is added once the whole update is done (`%posttrans`), and removed only when the package is uninstalled. The Desktop packages workflow installs the `.rpm`, installs it again over itself, and checks that the entry is still there. The `.deb` runs its scripts the other way round and needs no change.

Each package carries its own Java runtime, with only the modules listed in `runtimeModules` in `desktop/build.gradle.kts`, not the whole JDK. The Desktop packages workflow builds with the newest Temurin 21 that Adoptium offers, not the runner's own copy, so a package has Java's security fixes up to the day it was built. The workflow fails if the download has no valid Adoptium signature, or while Adoptium's download service is down.

- `./gradlew :desktop:suggestRuntimeModules` lists the modules jdeps finds in the app and its libraries. The list adds the ones reached only at run time, such as French locale data and the bridge screen readers use on Windows.
- Of the locale data in `jdk.localedata`, it keeps English and French in every region (`runtimeLocales`, jlink's `--include-locales`). That is about 25 MB less than all of it. A new interface language goes there too.
- A missing module fails only when the app reaches it. So the Desktop packages workflow runs `runtimeTest` on each system before packaging: the desktop tests, including `RuntimeModulesTest`, on a runtime linked from the same list. Add a module there when a new library or Java API needs one.

The version is the Android app's. The desktop build reads `versionName` and `versionCode` from `app/build.gradle.kts`, and the About screen shows the same version. Each system has its own rules for version numbers:

- The Windows installer only takes numbers. 1.0.0's release candidates installed there as 0.9 plus the candidate's number (1.0.0-rc.18 was 0.9.18). From 1.0.0 on, each version installs as its own, higher number, so it replaces the one before. A beta of X.0.0 takes 99 of the major version before, so 2.0.0-beta.1 installs as 1.99.1 and 2.0.0 replaces it.
- macOS doesn't accept a version starting with 0. A Mac app is updated by dragging the new one over it, which compares no versions. So on a Mac the version drops any suffix, and the build number is the Android `versionCode`: 1.0.0 shows as 1.0.0 (22), and 1.0.0-rc.18 showed as 1.0.0 (21).
- The Linux packages keep the full version and write a pre-release's suffix after a tilde (1.0.0~rc.18), which sorts it before the release itself.
- The Microsoft Store takes four numbers, the first not 0 and the last 0, so its package keeps the version's first two numbers and carries the `versionCode` in the third: 1.1.0 is 1.1.24.0, and 1.2.0 is 1.2.25.0.
