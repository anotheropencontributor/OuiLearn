# OuiLearn on iPhone and iPad

The iPhone and iPad app is the same app as on Android and the desktop, built from the shared `core`, `data`, and `ui` modules (see [PORTING.md](PORTING.md)). It needs iOS 18 or later. A Swift app in `ios/App` puts the shared Compose screens in a native SwiftUI frame (tabs, navigation bars, sheets) and gives them what only Swift can reach.

## How it is built

The iOS targets are switched on by a Gradle property, `-Pouilearn.ios=true`. Without it, no module has an iOS target and `settings.gradle.kts` leaves out the `ios` module. So Android, desktop, and F-Droid builds never download the Kotlin/Native toolchain, and CI checks that it stays that way.

| Part | Where |
| --- | --- |
| Shared code for iOS | `iosMain` in `core` (accents, backup encryption), `data` (locks, files, first day of the week), and `ui` (dates, pickers, haptics, language, device) |
| The app's Kotlin side | the `ios` module: `IosContainer` (the learner's data, through `AppData`), `IosSpeaker`, `IosSounds`, `IosBackups`, `IosReminders`, `IosWidget`, `IosLauncherIcons`, `Pages` (a view controller for each page, see below), `IosSheets`, `IosAlerts`, and `OuiLearnApp`, which Swift calls. It builds the static `OuiLearnKit` framework |
| The app's Swift side | `ios/App`: the SwiftUI app and its frame (`Shell`, `ShellView`), the ways in from outside (`Links`, `Intents`), `CryptoKitCipher`, `Info.plist`, the privacy manifest, the icons, the launch colour, and the strings iOS itself shows (`*.lproj`, written by `tools/build_ios_strings.py`) |
| The Today widget | `ios/Widget`, an extension inside the app with no Kotlin in it, and `ios/Shared`, the widget's file format and views, compiled into the widget and the app |
| The Xcode project | `ios/project.yml`, from which [XcodeGen](https://github.com/yonaskolb/XcodeGen) generates `ios/OuiLearn.xcodeproj` (not kept in the repository) |
| Tests | `iosTest` in `core` and `data` (Kotlin, on the simulator), `ios/Tests` (XCTest, for CryptoKit, the backup folder, the reminders, and the widget's file), and `ios/Screens` (UI tests that open each tab, follow the app's links, and photograph the widget, and the layout check below) |

The Xcode project's first build phase runs `./gradlew :ios:embedAndSignAppleFrameworkForXcode -Pouilearn.ios=true`. It builds the framework for the chosen device or simulator and copies the shared strings and fonts into the app. The decks come from `app/src/main/assets/deck` and the sounds from `app/src/main/res/raw`, so every platform ships the same content.

The version is the Android app's. `:ios:writeVersionConfig` writes `ios/build/Version.xcconfig` from `app/build.gradle.kts`. The App Store version is `versionName` without its suffix (`1.0.0`), the build number is `versionCode`, and About shows the full name (`1.0.0-rc.18`).

On a Mac with JDK 17 or newer and Xcode 26, or 27.1 or later. Xcode 27.0 doesn't work: it has the compiler that `ios/App/Duo.swift` goes by, but not the SDK.

```sh
brew install xcodegen
./gradlew -Pouilearn.ios=true :core:iosSimulatorArm64Test :data:iosSimulatorArm64Test
./gradlew -Pouilearn.ios=true :ios:writeVersionConfig
(cd ios && xcodegen generate)
open ios/OuiLearn.xcodeproj
```

Running on a device needs a signing team, picked in Xcode under Signing & Capabilities, for the app and for its widget. Both are signed with the App Group `group.app.ouilearn` (the two `.entitlements` files), which is the folder they share. The `.ipa` of a release is unsigned: whoever signs it has to give both programs these entitlements and a profile with the App Group, or the widget can only ever say to open OuiLearn.

## The native frame

The shared screens draw the page, and SwiftUI draws what is around it. So the tab bar, the navigation bars, the back gesture, and the sheets are the system's own.

### Pages and tabs

`RouteScreen` (`ui/RouteScreen.kt`) draws any route for a `Navigator`. The Compose navigation (`OuiLearnNavHost`) and the iOS app both use it, so a screen opens the same pages on every platform. On iOS each page is its own `ComposeUIViewController` with its own view models, made by `Pages` and let go once SwiftUI has taken the page away.

`Shell` keeps a `NavigationStack` for each of the five tabs, in a `TabView`, which is a tab bar on iPhone and a sidebar on a wide iPad window. Browse is the search tab. A tap on the tab already shown goes back to its first page, and a second tap goes to the top of that page.

Setup is its own stack before the tabs. Study, the drills and trainers, sorting easier words, and writing a card, a text of your own, or a list of words (`isTaskRoute`) open over the tabs as a full-screen cover with a close button. A card that was just written then opens on its page in the tab it came from.

### Bars and going back

A screen's top bar is a `ScreenBar`. On Android and the desktop it draws the Material bar. On iOS it hands the title, the back step, and its `BarButton`s to the page's `NativeBar`, which SwiftUI shows in the navigation bar. Each `BarButton` is an SF Symbol, a word such as Done, or a menu. One that is a switch, such as the reader's translation, is filled and tinted while it is on. Titles are inline.

A pushed page goes back with the system's button and swipe. Some screens have a step to take first, such as a card with unsaved changes, which keeps a draft, or a lesson's practice, which goes back to the lesson's text. Then the shared `BackHandler` tells the bar, the page shows a back button that takes that step, and the swipe does the same. A tab's first page shows a back button only for such a step, for example out of an open Settings folder.

The pages under the one in front stay alive, so only the front page listens for Back. For the same reason, a text or a study session keeps the screen awake only while its page shows, and the screen is let go when the last such page stops showing.

The search, Browse, the word list, My notes, and Settings put their search field in the bar with `SearchInBar`. The search opens with the cursor in its field (`NativeBar.focusSearch`, then SwiftUI's `searchFocused`), and its back button stays while you type.

### iPhone Duo

What only this phone uses is in `ios/App/Duo.swift`, with a few calls to it in `ShellView.swift`. It needs the SDK of iOS 27.1, so both stand behind `#if compiler(>=6.4)`, the Swift of Xcode 27. Built with Xcode 26, the app leaves them out and runs in a smaller window on the open phone.

iOS stands the bars at the side on the closed phone and on the open one held wide, which `toolbarVerticalEdge` tells `PageScreen`. The buttons change a little there and nowhere else:

- Each has a name beside its symbol, for the menu iOS moves it to when the bar is short. Each also asks for the bar at the side (`axisBehavior`), since iOS lays a button it doesn't recognise across the top.
- A word such as Save is a check mark that always stays in the bar, since iOS draws a button without a symbol in a bar of its own across the top.
- The screen's own menu becomes part of the one iOS keeps there (`ToolbarOverflowMenu`).
- On a pushed page, its buttons get room before the tabs do.

The tabs stay a tab bar on the open phone, too. A sidebar would take the width that a list and the page beside it share.

While the phone is half open, iOS reports the fold as a reserved region. `FoldingView`, the view each page stands in, counts it from the page's own corner, so the bars and a split screen don't matter, and hands it to `Page.bends`. The region is the window's, and a page that slides in counts from where it will come to rest: the fold doesn't wander over it, and the page is split before it arrives. The keyboard makes a page shorter, so the page also gets the length the fold divides without it. [FEATURES.md](FEATURES.md#a-phone-that-folds-half-open) has what the pages do with it.

A closed phone has no such region. `OverlayWindow` asks once for a hinge instead (`UIHingeInteraction`), and **Follow the fold when half open** then shows in Settings.

Folding and opening the phone resizes the window. The pages keep their views and view models, and with them what was typed. All of this asks for iOS 27.1, and older versions run the code they ran before.

### Colours

The pages draw themselves in the theme chosen in Settings. The bars, sheets, menus, alerts, and the status bar are iOS's own, and they take their look from the window. So the Swift side gives the app's windows that theme (`Look`, told by `Pages.whenThemeChanges`), or no theme while the app follows the device. The theme is known before iOS has made the first window, so each window takes it as it appears. Compose then reports the window's look as the system's. The one place that names the device's own look, the first theme choice in Settings, asks the screen instead (`deviceInDarkTheme`).

A page is laid out inside the safe area, and SwiftUI paints the space around it in the screen's background colour. A screen whose last panel has a colour of its own, such as the answer buttons while studying, calls `FootOfPage()` inside it, and the strip where the home indicator is takes that colour.

### Sheets, alerts, and what floats above

`AppSheet` and `ConfirmDialog` draw Material's sheet and dialog. Where a page provides `LocalNativeSheets` and `LocalNativeAlerts`, they draw iOS's instead, with the same content. The iOS sheet has a grabber, a close button, half and full heights, and a swipe down to close it. The iOS alert shows an answer that removes something in red. A long press on a word in a list opens its actions as a menu beside the word, and a press that turns into a scroll opens nothing.

The tour, the confetti for a finished routine, and the list of keyboard shortcuts are in a window of their own above the app (`OverlayWindow`), so they show over a cover too. It takes touches only while the tour or the list shows.

On an iPad, a two-finger pinch on a page changes **App text size**. A card over the page shows the value, with − and + buttons (`textSizePinch` and `TextSizePopup` in the shared code, added to each page in `Pages.kt`). An iPhone has no pinch, and neither does an iPad while VoiceOver is on.

### Keyboards

The keys are the desktop app's, from the same table (`AppShortcuts`, listed in [DESKTOP.md](DESKTOP.md#menus-and-keys)). The scene's `commands` put the search, the five pages, Settings, and the list of shortcuts in a **Go** menu, which is the iPad's menu bar and the list shown while ⌘ is held. Each page also matches the keys itself, for those the menu doesn't list. The arrow keys move the focus on the page in front. The navigation bar and the tabs are iOS's own, so the arrows don't reach them. A card with unsaved changes asks about them before a key for one of the five pages closes it (`Pages.cardFirst`).

Space, Enter, and the numbers in a study session or an exercise reach a page through the view Compose listens on. That view must be the window's first responder, and it only takes that place while nothing else has it. `Keys` hands it to the page or sheet in front each time one comes or goes. So a session opened over Today hears its own keys, and an open sheet keeps them from the page behind it. Compose doesn't publish that view, so `Keys` finds it by its class name (`OverlayInputView`, to which the runtime adds a number). After a Compose update, the layout check's Space step is what shows that this still works.

## Reminders and ways in

### Reminders

iOS never runs an app at a chosen time, so the app can't look at the day when a reminder is due, as Android's does. Instead, `IosReminders` hands iOS the reminders of the next 14 days as local notifications, each with its text already written. It hands over 60 at most, since iOS keeps 64 for an app, so with five a day they reach 12 days ahead. Today's reminders say what is left now, and none is set once the day's study is done. A later day's reminder has that day's whole routine, or the cards due by then, or the daily goal when only new cards wait, as if nothing had been done yet, with no new words in the routine while they wait after a break (`ReminderSchedule` in `data`, with the rules Android's reminder follows).

The reminders are written again when the app starts, comes back to the front, or is left, and when its settings or language change. So what a reminder says is right as of the last time the app was open. A learner who stays away for two weeks stops getting them, and Settings says so under the switch. A reminder due while the app is open isn't shown.

### Links

| Link | What it opens |
| --- | --- |
| `ouilearn://study` | A study session |
| `ouilearn://gender` | Le or la |
| `ouilearn://lookup?q=chat` | The search, for that word |
| `ouilearn://lookup` | The search, with the cursor in its field |
| `ouilearn://today` | The app where it was left, or Today after a new start, for the widget and the reminder |

`Links` reads them and `Pages.follow` opens the page. It opens over whatever shows, after closing a sheet or alert in front. A second study session is never put over the first, and before setup is done a link does nothing.

### Actions outside the app

A long press on the app's icon offers **Start studying**, **Look up a word**, and **Practise le or la**, as Android's launcher does. The app sets them when it starts and when its language changes. `Intents.swift` has two actions for Shortcuts, Spotlight, and Siri, **Start studying** and **Look up a word**. The Shortcuts app lists them, and Spotlight and Siri offer them by the phrases in `AppShortcuts.strings`.

### Files and pictures

The app declares `.ouilearn` as its own file type (`app.ouilearn.backup`), so a backup tapped in Files, Mail, or AirDrop can be opened with OuiLearn. iOS hands the app a copy, Settings opens, and the app asks before restoring it, as for a file picked with **Restore backup**. A card that is being written closes first, and its draft stays ([FEATURES.md](FEATURES.md#drafts)). Before setup is done, setup starts from the file, as it does with **I have a backup**. Once setup has reached the first word, the file waits, and Settings asks about it when setup is done. The copy is deleted when another file is opened.

A backup, an Anki file, or a saved picture is written to a temporary file first, and then iOS's export sheet asks where it goes (`IosDocumentFiles.handOver`). The app says it is saved only once a place was picked.

iOS ends an app in the background when it needs the memory. The app keeps notes, sessions, and progress as they are made, but a card, a text, or a list of words still being written is lost then. Android keeps these through its saved state, which the native frame has nothing for.

The picture of progress goes to iOS's share menu (`Pictures.ios.kt`). **Save Image** there needs `NSPhotoLibraryAddUsageDescription` in `Info.plist`, which says why the app adds to Photos.

### Strings iOS shows

iOS reads the names of the Shortcuts actions, their phrases, the file type's name, and the reason for adding to Photos from the app's bundle, not from a screen. It reads the widget's name in the widget gallery from the widget's bundle. `python3 tools/build_ios_strings.py` writes them into `ios/App/<language>.lproj` and `ios/Widget/<language>.lproj` from the same strings as everything else, and CI fails while they are out of date. Reminders, the actions under the icon, and what the widget says about a day need no copy, because the app writes them while it runs.

## The Today widget and the app icon

The widget shows the cards left today and progress to the daily goal. The larger sizes add the goal in words, the streak, the reviews and new cards counted separately, and a **Study** button that opens a session (`ouilearn://study`). It comes in the Home Screen's small, medium, and large sizes, and in the Lock Screen's round, rectangular, and one-line ones. The colours are the app's Classic ones, light and dark. Once nothing is left, a check mark stands where the count was, and the large size says how many cards come tomorrow. On a tinted Home Screen, iOS colours it itself.

A widget is a separate program that can't open the learner's data, and iOS doesn't run the app to refresh it. So `IosWidget` writes `widget.json` into the folder the app and the widget share. The file holds today's numbers, and the numbers of the next eight days as they will stand if the app isn't opened before then. `WidgetDays` in `data` works those out: the cards due by that day, a day's new cards, nothing reviewed yet, and a streak that lasts one more day only if today's goal was met. Every line is already in the app's language.

The widget's timeline has an entry at the start of each of those study days, so the count turns over at the hour the study day starts, without the app running. The file is written again when the numbers, the settings, or the language change, and when the app is left. The app then asks WidgetKit to read it. After that the widget keeps the last day's numbers. For someone who studied today, the last day is the first that counts as back from a break, so the widget doesn't go on showing the whole pile.

Before setup, and before the app has been opened at all, the widget asks to open OuiLearn.

A simulator can't be asked to put a widget on its Home Screen. So the widget's views are in `ios/Shared`, and a debug build of the app can show every shape of the widget on one page (`-widgetPreview`), which the UI test photographs. `ios/Tests` reads the file back the way the widget does.

Settings, Appearance has the same choice of app icon as on Android, green or the original red (`IosLauncherIcons`, an alternate icon in the asset catalogue). iOS shows its own message each time the icon changes. Both icons have the dark and tinted versions iOS 18 uses, drawn by `tools/make_desktop_icons.py`. Android's wallpaper-coloured icon has no counterpart: the tinted Home Screen does that for every app.

## CI and releases

Three workflows run on macOS runners. The first has two jobs, the others one each. The first two use the newest Xcode on `macos-26`. The third uses Xcode 27.2 on `xcode-27`, for the SDK that iPhone Duo needs:

- `.github/workflows/ios.yml` (**iOS**) runs the `core` and `data` tests on the simulator, builds the app and its tests, and runs the app's XCTests and UI tests on an iPhone simulator. Its two jobs run side by side, and each builds the app. One runs the two longest UI tests, `testSetup` and `testTabs`, and the other everything else, so a new test needs no entry in the workflow (`LONG_TESTS`). It runs on pull requests that change the shared modules, `ios`, the decks, or the build files, on a push of such a change to `main`, and on demand.
- `.github/workflows/ios-layout.yml` (**iOS layout check**) builds the app and its tests once more and runs the layout check below, one step for each of its runs. It runs on a push to `main` that changes `ui`, `ios`, or the libraries' versions, and on demand from the Actions tab on any branch. It doesn't run by itself on pull requests, so a screen change is checked on iOS once it is merged. Adding a `pull_request` trigger with the same paths would check pull requests again.
- `.github/workflows/ios-ipa.yml` (**iOS package**) builds the app for devices in the Release configuration without signing, and packs it as an `.ipa` that can be downloaded from the run. It runs on a push to `main` that changes `ios`, an `iosMain` folder, or the build files, and on demand. Pull requests leave it out, because linking for devices takes about 20 minutes and the simulator's build compiles nearly the same code. A fault that only the Release configuration shows is therefore found on `main`. So is one in the code for iPhone Duo, which only this workflow compiles, and which no test runs. After a change to `Duo.swift`, start the workflow by hand on the pull request's branch. The Release workflow calls it and attaches the file as `StoreUpload-OuiLearn-iOS-<tag>.ipa` with its `.sha256`. Unsigned, it installs on no device. It is the build that App Store Connect takes once it is signed with the publisher's certificate.

A change to anything else, such as the documents or the desktop app, starts none of them. A push to a pull request's branch stops the runs still going on its earlier commit. The pictures are in a job's log, which can be read once the job has ended. `~/.konan`, where Kotlin/Native keeps its compiler and libraries, is cached between runs. That takes the framework's build from about 12 minutes to 6. After a new version of a library, a job starts from the cache before it and compiles what changed. On `main`, the iOS workflow's second job saves Gradle's downloads and the simulator build's Kotlin/Native cache, and the layout check starts from both. The package starts from the same downloads. Since it builds for devices and with another Xcode, it keeps a Kotlin/Native cache of its own (`.github/actions/ios`).

A runner's Mac has three processors and 7 GB of memory, and its speed changes with the hour. A simulator that starts in about a minute at night has taken five to ten minutes in the afternoon (UTC), and XCTest then runs out of time launching the app, reading the screen, or sending a key. So the jobs stop Gradle's daemon after the build, since it otherwise keeps up to 4 GB. They also run every simulator test through `.github/scripts/run_ios_tests.py`. The script shuts down any other simulator, starts the one it needs before xcodebuild does, and runs a test that failed once more on a freshly started simulator. A test that fails twice fails the job. One that passes the second time leaves a warning on the run, with its name and its first error. The job also fails when a test that the workflow names never started, since xcodebuild takes a name that matches nothing for a pass.

### The layout check

`ios/Screens/LayoutTests.swift` opens the main pages in three setups: French, Québec French in the dark at a large text size, and English on an iPad held sideways. The main pages are the five tabs, a study card and its answer, a looked-up word list, and Le or la. The test reaches them with the ⌘ keys and the app's links, which are the same in every language. The iPad run also opens a text and a lesson from Learn by their English names, since no link reaches them and they are the pages that have an overview panel beside them on an iPad. A page it can't find is noted and skipped.

A test can't turn a simulator dark or change its text size. So each run is a test of its own and a step of the layout workflow's job, and the job sets the simulator up first with `xcrun simctl ui`: dark, and the text size iOS calls accessibility-medium, the first of its five accessibility sizes. Each run starts with a `LAYOUTNOTE` line that says which look and text size the simulator really had.

Each page's picture and accessibility tree are printed into the job's log (`LAYOUTIMG` and `LAYOUTTREE` lines). In the two iPhone runs, so is what iOS's accessibility audit finds on the page (`LAYOUTAUDIT`): text that is cut off or doesn't follow the text size, controls with no name or too small to hit, and weak contrast. The audit's findings are listed for reading and don't fail the run. The audit also reports on what iOS draws itself, on rows that the edge of a list cuts through, and on the empty wrapper of each icon button's tooltip, which is only taken away while VoiceOver or Switch Control runs.

After showing a card's answer with Space, the check fails if the page didn't change. That is how it notices keys going to the wrong page. Nothing compares the pictures with earlier ones. They are read after a change to the frame or a screen.

### What the simulator tests work around

The UI tests in `ios/Screens` are written around what a simulator on a runner and XCUITest do. Each line here was found by a failed run:

- Links: `XCUIApplication.open(_:)` ends the app and starts it with the link, so it only checks a link from a cold start. `ScreensTests` follows all its links but one that way. `XCUIDevice.shared.system.open(_:)` hands the link to the app that is running, with no question asked. The layout check uses it to open a study session over the page that shows. `ScreensTests` uses it for `ouilearn://lookup` with no word, to check that going back from the search shows the page it opened over.
- Look and text size: the launch argument for the text size and `XCUIDevice.shared.appearance` change nothing on the runner's simulator, but `xcrun simctl ui`, run before the test, does. The language and region do follow the `-AppleLanguages` and `-AppleLocale` launch arguments.
- Reading a page: asking for one element after another fails when the page changes between two questions, and it times out on the iPad simulator's Browse list. So the layout check takes one `app.snapshot()` for each question and reads that.
- Which bar is in front: a page under a full-screen cover stays in the tree, and the order of `navigationBars` doesn't say which one is on top. The tests press a bar button by its name (`xmark`, `More options`). An open sheet, though, hides the page under it from the queries.
- Pictures: a screenshot can show the page as it was a few seconds before, most of all on the iPad simulator. The tree printed beside it is the page as it is, and where a list loads the test waits for its rows before the picture.
- Keyboards: the simulator counts the Mac's keyboard as attached, so the pictures show the key hints of a study session and an exercise. The software keyboard also comes up under the study session's ⋯ menu, with no text field asking for it; whether a device does the same is not known. A new simulator's software keyboard opens with a page of tips that covers the screen until its Continue button is tapped. A button that shows its key also has the key's name in its label, such as "Continue, Enter" in setup, so the tests look for a label with or without one. The layout check presses a ⌘ key up to three times while the bars haven't changed, in case the first press came before the app listened. After a key that went unheard, it presses the next one only once. On an iPhone it then taps the tab.
- A busy simulator: while the app installs the deck at its first start, XCTest can run out of time reading the screen or taking a picture. It records that as a failure, although the page is only late. The waits for a first page (`appears` in `ios/Screens/Shots.swift`) take such a time-out as "not yet" and keep waiting. A picture that doesn't come is tried once more, then noted with a `LAYOUTNOTE` line and left out. A time-out anywhere else fails the test, which `run_ios_tests.py` then runs a second time.
- Turning the device: setting the orientation of a device that is already upright can run out of time, so a test turns the device back only when it was turned.
- Starting states: any test of `ScreensTests` can be the first on a new simulator, so each starts the app itself and waits for the cards. A Debug build takes three launch arguments. `-freshStart` removes the learner's data before the app starts (for the setup test), `-screenshots` skips setup and the tour, and `-widgetPreview` opens the page of widget shapes. The tests of one job share the simulator's data, so a test that changes a setting puts it back.

### What the runs don't show

A simulator on a CI runner can't check these, which need an iPhone or an iPad:

- a reminder arriving, with its text, and none once the day's study is done
- the widget on the Home Screen and the Lock Screen, its change at the start of a study day, its tinted look, and its Study button
- the Home Screen icon's long-press actions, the Shortcuts, Siri, and Spotlight actions, and opening a backup file from Files or Mail
- the alert iOS shows when the app icon changes, and the dark and tinted icons
- the iPad's menu bar, and the list of shortcuts shown while ⌘ is held
- a two-finger pinch on an iPad changing the text size, beside two-finger scrolling
- VoiceOver and Switch Control going through a page, speech with the device's voices, and vibration
- how much memory a deep stack of pages takes, since each page is a Compose view of its own
- text sizes above the one the layout check uses

Two more things come from the package having another Xcode than the tests:

- iPhone Duo: its code is only compiled, and no run opens the app on that phone or its simulator
- a difference that building with Xcode 27 makes on any iPhone or iPad

## Your progress

Everything is saved on the device, in the app's `Library/Application Support/OuiLearn` folder, with the same file names and formats as on Android (see [DATA.md](DATA.md)). The folder is included in the device's iCloud and computer backups, as the Android app's data is in Android's. Backups move between iOS, Android, and the desktop unchanged. **Export backup** offers the file to the system's export sheet, and **Restore backup** opens the Files picker.

Daily automatic backups go to a folder picked in Files, on the device or in iCloud Drive. The app keeps a security-scoped bookmark to it, stored as `autoBackupFolder` with a `bookmark:` prefix, so it can still write there after a restart. It makes the bookmark again when iOS says it has aged, for example after the folder was renamed or moved.

As on the desktop, the backup is made while the app is open: soon after it starts, then whenever a new day has begun. iOS stops an app that isn't on screen, so the app checks for a new day each hour and each time it comes back to the front. The file is written in the app's own folder, copied beside the day's earlier backup, and swapped in once it is whole, so a run that fails keeps the earlier backup. While the app holds no progress, as after a reset or a new install, it writes nothing into a folder that already has an automatic backup. The other platforms do the same.

Encrypted backups use PBKDF2 from CommonCrypto and AES-GCM from CryptoKit. CryptoKit is a Swift framework, so the Swift app hands `CryptoKitCipher` to the Kotlin side when it starts. `ios/Tests` uses it to read the encrypted backup that Android made, and checks the step that puts an automatic backup in its folder. Both libraries come with iOS, and the app has no other encryption. `ITSAppUsesNonExemptEncryption` in `Info.plist` declares this for App Store uploads.

The privacy manifest (`PrivacyInfo.xcprivacy`) declares the system calls that Apple asks a reason for: the app's own defaults, file dates, the time since the device started, and the free space. The app reads the free space to tell a full device from another failure when it opens the learner's data.

## What is different from Android

- Sharing into the app: other apps can't share a word, a note, or a routine to OuiLearn on iOS, since it has no share extension. The learner copies the text and pastes it in OuiLearn. A routine comes in with **Paste a routine**, under **Change** on the routine's page.
- Language: the interface language is the app's own language in iOS, the `AppleLanguages` list that the app's page in the Settings app also changes, so the two always agree. Choosing a language in OuiLearn redraws the screens in place.
- Speech: `AVSpeechSynthesizer`, with the best French voice installed for the accent (France or Canada), so a learner who downloads an enhanced voice in Settings hears it. The robotic voices iOS 16 added, such as Eddy and Flo, come last. Words read on request play even when the ring switch is on silent, and lower other audio while they play. A text read aloud from Reading pauses other audio instead, and stops for a call or when headphones are pulled out.
- Sounds: the same three sounds, which follow the ring switch and mix with other audio.
- Haptics: UIKit's feedback generators.
- Reminders and the widget: both are worked out ahead, when the app is open ([above](#reminders)). Android decides a reminder when it is due, and its app fills in the widget as each study day starts.
- Windows: one window on iPad. The app is not offered on Apple silicon Macs; the desktop app is the Mac app.
- Reduce Motion in the system's accessibility settings turns off the app's animations, as the animation setting does on Android.
