# OuiLearn on iPhone and iPad

The iPhone and iPad app is the same app as on Android and the desktop: the same screens, decks, scheduler and one review queue, built from the shared `core`, `data` and `ui` modules (see [PORTING.md](PORTING.md)). It needs iOS 18 or later. A Swift app in `ios/App` puts the shared Compose screens in a native SwiftUI frame (tabs, navigation bars, sheets) and gives them what only Swift can reach.

## How it is built

The iOS targets are switched on by a Gradle property, `-Pouilearn.ios=true`. Without it no module has an iOS target and `settings.gradle.kts` leaves out the `ios` module, so Android, desktop and F-Droid builds never download the Kotlin/Native toolchain; CI checks that it stays that way.

| Part | Where |
| --- | --- |
| Shared code for iOS | `iosMain` in `core` (accents, backup encryption), `data` (locks, files, first day of the week) and `ui` (dates, pickers, haptics, language, device) |
| The app's Kotlin side | the `ios` module: `IosContainer` (the learner's data, through `AppData`), `IosSpeaker`, `IosSounds`, `IosBackups`, `IosReminders`, `IosWidget`, `IosLauncherIcons`, `Pages` (a view controller for each page, see below), `IosSheets` and `IosAlerts`, and `OuiLearnApp`, which Swift calls. It builds the static `OuiLearnKit` framework |
| The app's Swift side | `ios/App`: the SwiftUI app and its frame (`Shell`, `ShellView`), the ways in from outside (`Links`, `Intents`), `CryptoKitCipher`, `Info.plist`, the privacy manifest, the icons, the launch colour and the strings iOS itself shows (`*.lproj`, written by `tools/build_ios_strings.py`) |
| The Today widget | `ios/Widget`, an extension inside the app with no Kotlin in it, and `ios/Shared`, the widget's file format and views, compiled into the widget and the app |
| The Xcode project | `ios/project.yml`, from which [XcodeGen](https://github.com/yonaskolb/XcodeGen) generates `ios/OuiLearn.xcodeproj` (not kept in the repository) |
| Tests | `iosTest` in `core` and `data` (Kotlin, on the simulator), `ios/Tests` (XCTest, for CryptoKit, the backup folder, the reminders and the widget's file) and `ios/Screens` (UI tests that open each tab, follow the app's links and photograph the widget, and the layout check below) |

The Xcode project's first build phase runs `./gradlew :ios:embedAndSignAppleFrameworkForXcode -Pouilearn.ios=true`, which builds the framework for the chosen device or simulator and copies the shared strings and fonts into the app. The decks come from `app/src/main/assets/deck` and the sounds from `app/src/main/res/raw`, so every platform ships the same content. The version is the Android app's: `:ios:writeVersionConfig` writes `ios/build/Version.xcconfig` from `app/build.gradle.kts`, with `versionName` before its suffix as the App Store version (`1.0.0`), `versionCode` as the build number and the full name (`1.0.0-rc.18`) for About.

On a Mac with Xcode 26 or later and JDK 17:

```sh
brew install xcodegen
./gradlew -Pouilearn.ios=true :core:iosSimulatorArm64Test :data:iosSimulatorArm64Test
./gradlew -Pouilearn.ios=true :ios:writeVersionConfig
(cd ios && xcodegen generate)
open ios/OuiLearn.xcodeproj
```

Running on a device needs a signing team, picked in Xcode under Signing & Capabilities, for the app and for its widget. Both are signed with the App Group `group.app.ouilearn` (the two `.entitlements` files), which is the folder they share.

## The native frame

The shared screens draw the page; SwiftUI draws what is around it, so the tab bar, the navigation bars, the back gesture and the sheets are the system's own.

- Pages: `RouteScreen` (`ui/RouteScreen.kt`) draws any route for a `Navigator`. The Compose navigation (`OuiLearnNavHost`) and the iOS app both use it, so a screen opens the same pages on every platform. On iOS each page is its own `ComposeUIViewController` with its own view models, made by `Pages` and let go once SwiftUI has taken the page away.
- Tabs and stacks: `Shell` keeps a `NavigationStack` for each of the five tabs, in a `TabView` that is a tab bar on iPhone and a sidebar on a wide iPad window; Browse is the search tab. A tap on the tab already shown goes back to its first page, then to the top of it. Setup is its own stack before the tabs. Study, the drills and trainers, sorting easier words and writing a card (`isTaskRoute`) open over the tabs as a full-screen cover with a close button; a card just written then opens on its page in the tab it came from.
- Bars: a screen's top bar is a `ScreenBar`: on Android and the desktop it draws the Material bar as before, and on iOS it hands the title, the back step and its `BarButton`s (an SF Symbol each, or a word such as Done, or a menu) to the page's `NativeBar`, which SwiftUI shows in the navigation bar. Titles are inline. A tab's first page shows a back button only when the screen has a step of its own, such as an open Settings folder. A pushed page goes back with the system's button and swipe, except while its screen has a step to take first (unsaved changes to a card, a lesson's practice, which goes back to the lesson's text): the shared `BackHandler` tells the bar, the page shows a back button that takes that step, and the swipe does the same. Only the page in front listens, since the pages under it stay alive. For the same reason a text being read or a study session keeps the screen awake only while its page shows, and the screen is let go when the last such page stops showing. Browse and Settings put their search field in the bar with `SearchInBar`, and Browse's add button moves there too.
- Light and dark: the pages draw themselves in the theme chosen in Settings. The bars, sheets, menus, alerts and the status bar are iOS's own and take their look from the window, so the Swift side gives the app's windows that theme (`Look`, told by `Pages.whenThemeChanges`), or none while the app follows the device. The theme is known before iOS has made the first window, so each window takes it as it appears. Compose then reports the window's look as the system's, so the one place that names the device's own look, the first theme choice in Settings, asks the screen instead (`deviceInDarkTheme`).
- Sheets and alerts: `AppSheet` and `ConfirmDialog` draw Material's sheet and dialog, or, where a page provides `LocalNativeSheets` and `LocalNativeAlerts`, iOS's sheet (grabber, close button, half and full heights, swipe down to close) and alert (a removing answer in red), with the same content. A long press on a word in a list opens its actions as a menu beside the word; a press that turns into a scroll opens nothing.
- Above everything: the tour after setup, the confetti for a finished routine and the list of keyboard shortcuts are in a window of their own above the app (`OverlayWindow`), so they show over a cover too; it takes touches only while the tour or the list shows.
- Keyboard and menu bar: with a keyboard, ⌘K or ⌘F goes to search, ⌘1 to ⌘5 to the five pages, ⌘comma to Settings and ⌘/ lists every shortcut, from the same table as the desktop app (`AppShortcuts`). The scene's `commands` put them in a **Go** menu, which is the iPad's menu bar and the list shown while ⌘ is held; each page also matches the keys itself, for those the menu doesn't list. The other keys (Space, Enter and the numbers in a study session or an exercise) reach a page through the view Compose listens on, which must be the window's first responder and takes that place only while nothing has it; `Keys` hands it to the page or sheet in front each time one comes or goes, so a session opened over Today hears its own keys and an open sheet keeps them from the page behind it. Compose doesn't publish that view, so `Keys` finds it by its class name (`OverlayInputView`, to which the runtime adds a number); after a Compose update the layout check's Space step is what says it still works. A bar button that is a switch, such as the reader's translation, is filled and tinted while it is on.
- The foot of a screen: a page is laid out inside the safe area, and SwiftUI paints the space around it in the screen's background colour. A screen whose last panel has a colour of its own, such as the answer buttons while studying, calls `FootOfPage()` inside it, and the strip under the screen, where the home indicator is, takes the panel's colour.

## Reminders and ways in

- Reminders: iOS never runs an app at a chosen time, so the app can't look at the day when a reminder is due, as Android's does. `IosReminders` hands iOS the reminders of the next 14 days as local notifications instead, each with its words: today's say what is left now, and none is set once the day's study is done; a later day's has that day's whole routine, or the cards due by then, as if nothing were done yet (`ReminderSchedule` in `data`, with the rules Android's reminder follows). They are written again when the app starts, comes back to the front or is left, and when its settings or language change, so what a reminder says is right as of the last time the app was open. A learner who stays away for two weeks stops getting them; Settings says so under the switch. A reminder due while the app is open isn't shown.
- Links: `ouilearn://study` opens a study session, `ouilearn://gender` Le or la, and `ouilearn://lookup?q=chat` a search for a word (`Links`, then `Pages.follow`). The page opens over whatever shows, after closing a sheet or alert in front; a second study session is never put over the first, and before setup is done a link does nothing.
- Under the app's icon: a long press on the icon offers **Start studying**, **Look up a word** and **Practise le or la**, as Android's launcher does. The app sets them when it starts and when its language changes.
- Shortcuts, Spotlight and Siri: `Intents.swift` has two actions, **Start studying** and **Look up a word**, which the Shortcuts app lists and Spotlight and Siri offer by the phrases in `AppShortcuts.strings`.
- Backup files: the app declares `.ouilearn` as its own file type (`app.ouilearn.backup`), so a backup tapped in Files, Mail or AirDrop can be opened with OuiLearn. iOS hands the app a copy, Settings opens, and the app asks before restoring it, as for a file picked with **Restore backup**. The copy is deleted when another file is opened.
- Strings iOS shows: the names of the Shortcuts actions, their phrases and the file type's name are read by iOS from the app's bundle, not from a screen, and the widget's name in the widget gallery from the widget's. `python3 tools/build_ios_strings.py` writes them into `ios/App/<language>.lproj` and `ios/Widget/<language>.lproj` from the same strings as everything else, and CI fails while they are out of date. Reminders, the actions under the icon and what the widget says of a day need no copy: the app writes them while it runs.

## The Today widget and the app icon

- What the widget shows: the cards left today, progress to the daily goal, and on the larger sizes the goal in words, the streak, reviews and new cards counted apart, and a **Study** button that opens a session (`ouilearn://study`). It comes in the Home Screen's small, medium and large sizes and the Lock Screen's round, rectangular and one-line ones. The colours are those of Android's widget, light and dark; on a tinted Home Screen iOS colours it itself.
- Where its numbers come from: a widget is a separate program that can't open the learner's data, and iOS doesn't run the app to refresh it. `IosWidget` writes `widget.json` into the folder the app and the widget share: today's numbers, and those of the six days after as they will stand if the app isn't opened before then (`WidgetDays` in `data`: the cards due by that day, a day's new cards, nothing reviewed yet, and a streak that lasts one more day only if today's goal was met). Every line is already in the app's language. The widget's timeline has an entry at the start of each of those study days, so the count turns over at the hour the study day starts without the app running. The file is written again when the numbers, the settings or the language change and when the app is left, and the app then asks WidgetKit to read it. After a week away the widget keeps the last day's numbers.
- Before setup, and before the app has been opened at all, the widget asks to open OuiLearn.
- In CI: a simulator can't be asked to put a widget on its Home Screen, so the widget's views are in `ios/Shared` and a debug build of the app can show every shape of it on one page (`-widgetPreview`), which the UI test photographs. `ios/Tests` reads the file back the way the widget does.
- App icon: Settings, Appearance has the same choice as on Android between the green icon and the original red one (`IosLauncherIcons`, an alternate icon in the asset catalogue). iOS shows its own message each time the icon changes. Both icons have the dark and tinted versions iOS 18 uses, drawn by `tools/make_desktop_icons.py`. Android's wallpaper-coloured icon has no counterpart: the tinted Home Screen does that for every app.

## CI and releases

Three workflows run on macOS runners with the newest Xcode they have, each as one job:

- `.github/workflows/ios.yml` (**iOS**) runs the `core` and `data` tests on the simulator, builds the app and its tests, and runs the app's XCTests and UI tests on an iPhone simulator. It runs on pull requests that change the shared modules, `ios`, the decks or the build files, on a push of such a change to `main`, and on demand.
- `.github/workflows/ios-layout.yml` (**iOS layout check**) builds the app and its tests once more and runs the layout check below, one step for each of its runs. It runs on a push to `main` that changes `ui`, `ios` or the libraries' versions, and on demand from the Actions tab on any branch, but not by itself on pull requests: a screen change is checked on iOS once it is merged. Adding a `pull_request` trigger with the same paths checks pull requests again.
- `.github/workflows/ios-ipa.yml` (**iOS package**) builds the app for devices in the Release configuration without signing and packs it as an `.ipa`, a download on the run. It runs on pull requests that change `ios`, an `iosMain` folder or the build files, and on demand. The Release workflow calls it and attaches the file as `StoreUpload-OuiLearn-iOS-<tag>.ipa` with its `.sha256`. Unsigned, it installs on no device; it is the build that App Store Connect takes once it is signed with the publisher's certificate.

A change to anything else, such as the documents or the desktop app, starts none of them. A push to a pull request's branch stops the runs still going on its earlier commit. The pictures are in a job's log, which can be read once the job has ended. `~/.konan`, where Kotlin/Native keeps its compiler and libraries, is cached between runs, which takes the framework's build from about 12 minutes to 6. The iOS workflow's job saves Gradle's downloads and the simulator build's Kotlin/Native cache, and the layout check starts from both. The package starts from the same downloads and keeps a Kotlin/Native cache of its own, since it builds for devices, which starts from the simulator build's when it has none yet (`.github/actions/ios`).

A runner's Mac has three processors and 7 GB of memory, and how fast it is changes with the hour: a simulator that starts in about a minute at night has taken five to ten in the afternoon (UTC), and XCTest then runs out of time launching the app, reading the screen or sending a key. So the jobs stop Gradle's daemon after the build, which otherwise keeps up to 4 GB, and run every simulator test through `.github/scripts/run_ios_tests.py`. It shuts down any other simulator, starts the one it needs before xcodebuild does, waits up to a minute for the Mac to have a processor to spare, and runs a test that failed once more on a simulator started anew. A test that fails twice fails the job. One that passes the second time leaves a warning on the run, with its name and its first error.

### The layout check

`ios/Screens/LayoutTests.swift` opens the main pages (the five tabs, a study card and its answer, a looked-up word list and Le or la) in French, in Québec French in the dark at a large text size, and in English on an iPad held sideways. It reaches them with the ⌘ keys and the app's links, which are the same in every language. A test can't turn a simulator dark or change its text size, so each run is a test of its own and a step of the layout workflow's job, which sets the simulator up first with `xcrun simctl ui` (dark, and the text size iOS calls accessibility-medium, the first of its five accessibility sizes). Each run starts with a `LAYOUTNOTE` line that says which look and text size the simulator really had. Each page's picture and accessibility tree are printed into the job's log (`LAYOUTIMG` and `LAYOUTTREE` lines), and in the two iPhone runs so is what iOS's accessibility audit finds on it (`LAYOUTAUDIT`): text cut off or not following the text size, controls with no name or too small to hit, and weak contrast. The audit's findings are listed for reading and don't fail the run, since it also reports on what iOS draws itself, on rows that the edge of a list cuts through, and on the empty wrapper of each icon button's tooltip, which is only taken away while VoiceOver or Switch Control runs. After showing a card's answer with Space, the check fails if the page didn't change, which is how it notices keys going to the wrong page. Nothing compares the pictures with earlier ones; they are read after a change to the frame or a screen.

### What the simulator tests work around

The UI tests in `ios/Screens` are written around what a simulator on a runner and XCUITest do. Each line here was found by a failed run:

- Links: `XCUIApplication.open(_:)` ends the app and starts it with the link, so it checks a link from a cold start only; `ScreensTests` follows its links that way. `XCUIDevice.shared.system.open(_:)` hands the link to the app that is running, with no question asked, which is how the layout check opens a study session over the page that shows.
- Look and text size: the launch argument for the text size and `XCUIDevice.shared.appearance` change nothing on the runner's simulator; `xcrun simctl ui`, run before the test, does. The language and region do follow the `-AppleLanguages` and `-AppleLocale` launch arguments.
- Reading a page: asking for one element after another fails when the page changes between two questions and times out on the iPad simulator's Browse list, so the layout check takes one `app.snapshot()` for each question and reads it.
- Which bar is in front: a page under a full-screen cover stays in the tree, and the order of `navigationBars` doesn't say which one is on top. The tests press a bar button by its name (`xmark`, `More options`). An open sheet, though, hides the page under it from the queries.
- Pictures: a screenshot can show the page as it was a few seconds before, most of all on the iPad simulator. The tree printed beside it is the page as it is, and where a list loads the test waits for its rows before the picture.
- Keyboards: the simulator counts the Mac's keyboard as attached, so the pictures show the key hints of a study session and an exercise. The software keyboard also comes up under the study session's ⋯ menu, with no text field asking for it; whether a device does the same is not known. A new simulator's software keyboard opens with a page of tips that covers the screen until its Continue button is tapped. The layout check presses a ⌘ key again when the bars haven't changed, in case the first press came before the app listened.
- A busy simulator: while the app installs the deck at its first start, XCTest can run out of time reading the screen or taking a picture, and records that as a failure although the page is only late. The waits for a first page (`appears` in `ios/Screens/Shots.swift`) take such a time-out as "not yet" and keep waiting, and a picture that doesn't come is tried once more, then noted with a `LAYOUTNOTE` line and left out. A time-out anywhere else fails the test, which `run_ios_tests.py` then runs a second time.
- Turning the device: setting the orientation of a device that is already upright can run out of time, so a test turns the device back only when it was turned.
- Starting states: a Debug build takes three launch arguments: `-freshStart` removes the learner's data before the app starts (the setup test), `-screenshots` skips setup and the tour, and `-widgetPreview` opens the page of widget shapes. The tests of one job share the simulator's data, so a test that changes a setting puts it back.

### What the runs don't show

A simulator on a CI runner can't check these, which need an iPhone or an iPad:

- a reminder arriving, with its text, and none once the day's study is done;
- the widget on the Home Screen and the Lock Screen, its change at the start of a study day, its tinted look and its Study button;
- the Home Screen icon's long-press actions, the Shortcuts, Siri and Spotlight actions, and opening a backup file from Files or Mail;
- the alert iOS shows when the app icon changes, and the dark and tinted icons;
- the iPad's menu bar, and the list of shortcuts shown while ⌘ is held;
- VoiceOver and Switch Control going through a page, speech with the device's voices, and vibration;
- how much memory a deep stack of pages takes, each page being a Compose view of its own;
- text sizes above the one the layout check uses.

## Your progress

Everything stays on the device, in the app's `Library/Application Support/OuiLearn` folder, with the same file names and formats as on Android (see [DATA.md](DATA.md)). The folder is in the device's iCloud and computer backups, as the Android app's data is in Android's. Backups move between iOS, Android and the desktop unchanged: **Export backup** offers the file to the system's export sheet, and **Restore backup** opens the Files picker.

Daily automatic backups go to a folder picked in Files, on the device or in iCloud Drive. The app keeps a security-scoped bookmark to it, stored as `autoBackupFolder` with a `bookmark:` prefix, so it can still write there after a restart, and makes the bookmark again when iOS says it has aged, as after the folder was renamed or moved. As on the desktop, the backup is made while the app is open: soon after it starts, then whenever a new day has begun, which the app looks for each hour and each time it comes back to the front, since iOS stops an app that isn't on screen. The file is written in the app's own folder, copied beside the day's earlier backup and swapped in once whole, so a run that fails keeps the earlier one. While the app holds no progress, as after a reset or a new install, it writes nothing into a folder that already has an automatic backup, as on the other platforms.

Encrypted backups use PBKDF2 from CommonCrypto and AES-GCM from CryptoKit. CryptoKit is a Swift framework, so the Swift app hands `CryptoKitCipher` to the Kotlin side when it starts; `ios/Tests` reads the encrypted backup Android made with it, and checks the step that puts an automatic backup in its folder. Both come with iOS and the app has no other encryption, which `ITSAppUsesNonExemptEncryption` in `Info.plist` declares for App Store uploads.

## What is different from Android

- Language: the interface language is the app's own language in iOS, the `AppleLanguages` list that the app's page in the Settings app also changes, so the two always agree. Choosing a language in OuiLearn redraws the screens in place.
- Speech: `AVSpeechSynthesizer`, with the best French voice installed for the accent (France or Canada), so a learner who downloads an enhanced voice in Settings hears it. Words read on request play even when the ring switch is on silent, and lower other audio while they play.
- Sounds: the same three sounds, which follow the ring switch and mix with other audio.
- Haptics: UIKit's feedback generators.
- **Reminders** are set ahead of time, for two weeks from the last time the app was open (see above); Android's are decided when they are due.
- The widget shows what the app last wrote for it, with the days ahead worked out then; Android's is filled in by the app every half hour.
- App icon: two choices, green and original. The Home Screen's own dark and tinted looks apply to both.
- Windows: one window on iPad. The app is not offered on Apple silicon Macs; the desktop app is the Mac app.
- Reduce Motion in the system's accessibility settings turns off the app's animations, as the animation setting does on Android.
