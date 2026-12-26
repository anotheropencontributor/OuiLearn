# Accessibility

OuiLearn is meant to work with a screen reader, large text, higher contrast, and reduced motion, and without relying on gestures or sound.

## Targets

- Android's accessibility guidelines, and WCAG 2.1 Level AA where it applies to a native app.
- Android 8.0 (API 26) and newer, checked with TalkBack, system font scaling, and narrow screens.
- iOS and iPadOS 18 and newer, checked in the simulator. Each main page is checked in French, in Québec French in the dark at a large text size, and on an iPad held sideways. iOS's accessibility audit runs on each page too ([docs/IOS.md](docs/IOS.md), The layout check).

## What the app supports

### Seeing and reading

- Light, dark, or following the system, with **Pure black in dark mode** for OLED screens. Colours come from the wallpaper (Android 12 and later) or one of nine built-in colour sets.
- **Higher contrast** (Settings, Appearance) strengthens the contrast between text, borders, and surfaces. Panels and pale buttons get an outline, the right answer a thick one, and a wrong answer a dashed one. On a computer the scroll bar stays in view.
- **App text size** (85% to 140%) and **Card text size** (80% to 150%) apply on top of Android's own font size. **Font for French text** is Serif or Sans serif. At the largest sizes a count or a button that stands beside a heading goes under it, and the letters of a page's title, a tile's name, or a colour's name shrink a little, so no word is broken in two.
- App text size can also be changed from any page:
  - with a two-finger pinch on a tablet, but not on a phone, and not while TalkBack or VoiceOver is on, since they keep two fingers for scrolling
  - with Ctrl and scrolling in the desktop window on Linux and Windows
  - on a Mac, with a pinch on the trackpad or with ⌘ and scrolling (Ctrl and scrolling stays the Mac's own zoom)
- When the size changes, a card at the top names the setting and its value, and a screen reader is told the new value. The card stays while the pointer is over it or the keyboard focus is in it. Its − and + buttons (Smaller text and Bigger text, 48 dp each) change the size from there.
- On a wide screen, the tabs down the side follow the text size too, and the sidebar widens so their names fit. **Resize the tabs with the text** (Settings, Appearance) turns that off, for someone who wants the tabs to stay as they are while a page is zoomed.

### Motion, vibration, and sound

- **Animations** (Settings, Motion and vibration) turns motion off, and **Animation speed** slows it down or speeds it up. Both apply to the app's own motion and to Material's switches, sheets, and tab indicator.
- On a phone the tabs float at the bottom and slide away while you scroll down, and so do a long read's page controls on any screen. Turning off **Hide tabs while scrolling** (Settings, Appearance) keeps both in place. They never hide while TalkBack is on or a keyboard is attached. The page number tells TalkBack the new page as it turns, and it lists the pages. With a keyboard, the left and right arrow keys turn pages. Page Down and Page Up read on through a page first and turn it at its end or its top.
- Confetti (**Celebrations**), **Vibration**, and **Sound effects** can each be turned off. Sound effects also have their own volume.
- Sideways swipes between tabs, out of a screen, and on to the next question can be turned off with **Swipe gestures**. Every swipe has a button that does the same.
- The practice tiles on Today can be moved without dragging. On a phone or tablet, the screen reader lists **Move earlier**, **Move later**, and **Take off Today** among a tile's actions, by the tile's name. With a keyboard, press **Edit**, then Enter on a tile for the same three. The tiles don't shake while animations are off.

### Screen readers

- Icons and buttons that do something have spoken labels in English, France French, and Québec French.
- Switches, checkboxes, and radio options are whole rows with the matching role (`Switch`, `Checkbox`, `RadioButton`).
- On a phone the tabs show their names. With **Small tabs** (Settings, Appearance), or at a text size where the names don't fit, they show icons only, and a long press or a mouse hover shows the name. Each is announced as a tab with its name either way.
- After an answer, each word of the sentence that can be opened is an action TalkBack lists ("Meaning of…"), and a keyboard reaches each with Tab. None is there before the answer. In a lesson or a text on a computer, Tab also stops at each paragraph and example, and a screen reader reads it there.
- Page titles and section titles are headings, and the feedback after an answer is a polite live region, so TalkBack says whether it was right.
- The rating buttons in Study say in words when the card comes back, rather than the "3 d" they show, and the one a typed answer suggests is announced as suggested, not only coloured.
- A level's bar on Progress is read as its numbers, such as "A2, 177 of 1,654, 1 being learned". The picture of progress to share is read as the words on it, and each word on it is a button.
- The charts and the study calendar each have a short spoken summary, and each day of the calendar is a button read with its date and its reviews. Axis ticks and legends are hidden from TalkBack.
- On a wide screen, a screen reader reaches the overview panel where a narrow page shows the same things. For a text, a lesson, or a situation, that is after the top bar and before the text. For a word or a common mistake, the panel (the note, progress, practice, and links) comes after the page. The panel's list of pages or sections says which one is open, and the button that hides and shows the panel says whether it is on. While studying, the session's panel comes after the top bar and before the card. Its three choices are radio buttons that say which one is chosen, as they are in the session's menu on a phone, and the arrow that folds the panel says whether it is folded. In a trainer or a lesson's questions, the round's panel comes after the top bar and before the question, where a phone has its status line. The empty sides of a page that scroll it with a wheel or a drag add nothing for a screen reader, which scrolls the list itself.
- Controls are at least 48 × 48 dp. The days of the study calendar are 48 dp high and share the width of the page.
- In a drill, the right choice has a tick and a wrong one a cross, and both are read out. The panel with the answer is announced when it opens.
- In My notes, the line with the word at the cursor isn't announced as the cursor moves, so it never talks over typing. It stands after the text, with **Add to my cards** beside it. A note beside a page comes after the page, Tab leaves its text for the line under it, Esc leaves it for the page, and Undo after deleting one waits as long as a screen reader is on.
- The notice that a change isn't saved yet is announced when it appears, and again once everything is saved.

### Speech and typing

- No exercise is timed. A question waits as long as you need.
- Text-to-speech uses the device's own engine, which usually works offline once a French voice is installed, with a France or Québec **Accent**, a **Speed** from 0.5× to 1.5×, and **Play automatically** set to **When the French appears**, **After showing the answer**, or **Never**.
- **Listen** reads a whole text aloud, one paragraph at a time, with the current one highlighted and marked as selected. With a keyboard, L starts it from anywhere on the page and pauses it, the focus starts on **Pause**, and Esc closes the controls.
- Cards are answered by flipping (**Flip and grade myself**) or by typing (**Type the answer**). The typing screens in Study, Lessons, Conjugation, the phrase trainers, and Common mistakes have a scrollable bar of French accents (`é è ê à â ç ù û ô î ï ë œ`), and so do My notes, with « and » added, and the screen for writing your own cards. The typing screens hide the soft keyboard once the answer is checked. **Strict accents** is off by default.
- On the desktop, every menu opens with Alt and its first letter (File, View, Go, Help). The pages have shortcuts: Ctrl 1 to Ctrl 5, Ctrl K or Ctrl F to search, and Ctrl comma for Settings (Cmd on a Mac). Esc and Alt Left go back (Cmd [ on a Mac). Text size has Ctrl + and Ctrl − as well as the setting. Page Up and Page Down scroll a page by a screen, and Home and End go to its top and its end (also Ctrl Home and Ctrl End, or Cmd ↑ and Cmd ↓ on a Mac or an iPad). They scroll the list that has the focus or was clicked last, or else the page's main list. Ctrl / or F1 lists every shortcut, and a screen reader reads each one as one line. A word's right-click menu also opens with Shift F10 or the menu key. On Today, Enter starts the cards. Setup takes Enter for its main button, and the tour turns with the arrow keys.
- With a keyboard, on Android, an iPhone or iPad, or the desktop, the number keys 1 to 4 pick the choices in Le or la, the trainers, lessons, Reading's questions, Common mistakes, and Easier words. They also answer the first card in setup. Enter or Space goes on to the next question. In Conjugation, Space shows the answer, and 1 or 2 says whether you knew it. While a keyboard is attached, each button shows its key in a small box, unless **Show keyboard hints** is off in Settings › Appearance. Screen readers skip the box, since the button already says what it does. After a typed answer the text field lets go of the focus, so Enter goes straight on. Icon-only buttons show their name on hover or a long press.

### iPhone and iPad

- The app's text follows the text size chosen in iOS, the larger accessibility sizes included, and **App text size** and **Card text size** apply on top of it. Light and dark follow iOS unless Settings says otherwise.
- Reduce Motion in iOS's accessibility settings turns the app's animations off, as the **Animations** setting does.
- VoiceOver reads the screens through Compose Multiplatform, with the same names, roles, headings, and live regions as TalkBack gets, in the three languages. The navigation bar, the tabs, a sheet's close button, and the alerts are iOS's own controls. The tabs show their names under their icons.
- While VoiceOver or Switch Control runs, icon buttons have no tooltip. The tooltip's wrapper would add one more stop, with no name, before each button.
- With a keyboard, ⌘1 to ⌘5 go to the five pages, ⌘K or ⌘F to search, and ⌘comma to Settings. ⌘/ lists every shortcut, and an iPad shows them in its menu bar. Space, Enter, and the number keys work as on the desktop, and act on the page or sheet in front.
- Speech uses the best French voice installed in iOS for the chosen accent, offline.

## Known limitations

- Speech depends on the text-to-speech engine installed on the device, so voice quality and whether a Québec voice exists vary from phone to phone.
- On the desktop, screen reader support comes from Compose Multiplatform. VoiceOver works on macOS, and Windows screen readers need the Java Access Bridge. Linux screen readers such as Orca don't see the app.
- Reduced motion on the computer turns the app's animations off, as the **Animations** setting does: **Animation effects** on Windows, **Reduce motion** on a Mac, and GNOME's own setting for animations. OuiLearn looks when it starts and once a minute. It doesn't know the setting of other Linux desktops.
- A computer's own settings for text size and contrast don't reach the app. Those in OuiLearn's Settings do the same.
- What Compose Multiplatform doesn't pass on to a computer's screen reader:
  - announcements, so whether an answer was right is on the page to read but isn't said by itself
  - actions such as "Meaning of…" and **Move earlier**. Tab goes to each word, and Enter opens it, but the word isn't named. **Edit** on Today does the same as the actions on tiles.
  - which texts are headings
  - the order of a few pages, where the page is read before the bar at its top
- On iPhone and iPad, VoiceOver has been checked through the simulator's accessibility tree and iOS's accessibility audit, not with VoiceOver on a device. VoiceOver gets at most five texts from one row, so the end of a longer one isn't read there.
- TalkBack reads one summary for each chart, such as its total reviews, rather than each bar.

## For contributors

A pull request that adds or changes UI must:

- give every icon or image that does something a localised `contentDescription` in English, France French, and Québec French, and hide decorative ones with `contentDescription = null` or `clearAndSetSemantics`
- use `readAs`, not a `contentDescription`, where part of a row is read in other words than it shows, such as "8 expressions" for an 8. On a computer a description inside a row takes the place of the row's whole name.
- wrap text to copy in `SelectableText`, with `parts = true` around a part of a page that has headings or buttons of its own. Without it, a screen reader on a computer reads the whole part as one text.
- use `unfolds` for a row that folds, `heardAsTicked` for a chip that can be ticked, and `saysInstead` to replace what a Material control says. On a computer a `stateDescription` isn't read, and `clearAndSetSemantics` on a control hides that it has the keyboard focus.
- use whole-row `toggleable` or `selectable` with the right `Role` for switches, checkboxes, and radio rows, and keep touch targets at least 48 × 48 dp
- never rely on colour or a swipe alone to show something or to act
- check `LocalAnimations.current` before animating, and take durations from `animMs`
- keep Android lint passing

## Reporting a problem

If a screen or control doesn't work well with TalkBack, VoiceOver, large text, Switch Access, or another assistive tool, open an [Accessibility issue](https://github.com/anotheropencontributor/OuiLearn/issues/new?template=accessibility.yml). Problems that block a core task, such as reviewing cards, taking a lesson, or changing a setting, are fixed first.
