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
- On a computer the setting is **App size** (85% to 175%). It enlarges everything on the pages, icons and buttons included, and in a small window the text alone.
- The size can also be changed from any page:
  - with a two-finger pinch on a tablet, but not on a phone, and not while TalkBack or VoiceOver is on, since they keep two fingers for scrolling
  - with Ctrl + and Ctrl − in the desktop window (⌘ on a Mac)
  - with Ctrl and scrolling on Android, and in the desktop window on Linux and Windows
  - with a pinch on a trackpad on Android 14 and later
  - on a Mac, with a pinch on the trackpad or with ⌘ and scrolling (Ctrl and scrolling stays the Mac's own zoom)
- When the size changes, a card at the top names the setting and its value, and a screen reader is told the new value. The card stays while the pointer is over it or the keyboard focus is in it. Its − and + buttons (Smaller text and Bigger text, 48 dp each) change the size from there.
- On a wide screen, the tabs down the side follow the text size too, and the sidebar widens so their names fit. **Resize the tabs with the text** (Settings, Appearance; **with the pages** on a computer) turns that off, for someone who wants the tabs to stay as they are while a page is zoomed.

### Motion, vibration, and sound

- **Animations** (Settings, Motion and vibration) turns motion off, and **Animation speed** slows it down or speeds it up. Both apply to the app's own motion and to Material's switches, sheets, and tab indicator.
- **Remove animations** in Android's accessibility settings turns them off too, at once.
- Reduced motion on a computer turns animations off too: **Animation effects** on Windows, **Reduce motion** on a Mac, and GNOME's own setting. OuiLearn looks when it starts, when its window comes to the front, and every ten minutes. It doesn't know the setting of other Linux desktops.
- On a phone the tabs float at the bottom and slide away while you scroll down, and so do a long read's page controls on any screen. Turning off **Hide tabs while scrolling** (Settings, Appearance) keeps both in place. They never hide while TalkBack is on or a keyboard is attached.
- **Confetti**, **Vibration**, and **Sound effects** can each be turned off. Sound effects also have their own volume.
- Sideways swipes between tabs, out of a screen, and on to the next question can be turned off with **Swipe gestures**. Every swipe has a button that does the same. A mouse never swipes, so a computer has no such setting.
- The practice tiles on Today can be moved without dragging. On a phone or tablet, the screen reader lists **Move earlier**, **Move later**, and **Take off Today** among a tile's actions, by the tile's name. With a keyboard, press **Edit**, then Enter on a tile for the same three. The tiles don't shake while animations are off.
- The words of a sentence that is built from tiles can be moved without dragging too. The screen reader says where each word stands, such as "2 of 5", and lists **Move earlier** and **Move later** among its actions, by the word.
- The weeks of a routine can be moved without dragging too. After **Edit**, each week opens a menu with **Move week 3 earlier** and **Move week 3 later**, and a screen reader lists both among the week's actions.

### Screen readers

- Icons and buttons that do something have spoken labels in English, France French, and Québec French.
- Switches, checkboxes, and radio options are whole rows with the matching role (`Switch`, `Checkbox`, `RadioButton`).
- On a phone the tabs show their names. With **Small tabs** (Settings, Appearance), or at a text size where the names don't fit, they show icons only, and a long press or a mouse hover shows the name. Each is announced as a tab with its name either way.
- After an answer, each word of the sentence that can be opened is an action TalkBack lists ("Meaning of…"), and a keyboard reaches each with Tab. So is each word of a synonym that has no page of its own, and of the French a note quotes. None is there before the answer. In a lesson or a text on a computer, Tab also stops at each paragraph and example, and a screen reader reads it there.
- French words, sentences, and answers are marked as French, of France or of Québec, so that TalkBack and VoiceOver read them with a French voice in an English app too. So is what an English note quotes « like this ». A computer's screen readers don't get the mark.
- Page titles and section titles are headings, and the feedback after an answer is a polite live region, so TalkBack says whether it was right.
- The rating buttons in Study say in words when the card comes back, rather than the "3 d" they show, and the one a typed answer suggests is announced as suggested, not only coloured.
- A level's bar on Progress is read as its numbers, such as "A2, 177 of 1,654, 1 being learned". The picture of progress to share is read as the words on it, and each word on it is a button.
- The charts and the study calendar each have a short spoken summary, and each day of the calendar is a button read with its date and its reviews. Axis ticks and legends are hidden from TalkBack.
- On a wide screen, a screen reader reaches the panel beside a page where a narrow page shows the same things:
  - for a text, a lesson, or a situation, after the top bar and before the text
  - for a word or a common mistake, after the page
  - while studying, in a trainer, or in a lesson's questions, after the top bar and before the card or the question

  The panel's list of pages or sections says which one is open, and the buttons that hide or fold a panel say whether it is showing. While studying, the choice between all cards, reviews, and new cards is a set of radio buttons. The empty sides of a page that scroll it with a wheel or a drag add nothing for a screen reader.
- While a phone that folds stands half open, a screen reader goes through the upper half and then the lower one, or the left half and then the right one. **Follow the fold when half open** (Settings, Appearance) turns the split off.
- In a long read, the page number tells TalkBack the new page as it turns, and it lists the pages.
- Controls are at least 48 × 48 dp, except in the menu bar on Linux and Windows, which is as low as in other computer apps (30 dp, and 32 dp for each entry). Everything in it can be reached with the keyboard, and it grows with **App size**. Where a mouse points, the steps of the routine beside **Next for you** on Today are 34 dp high. The days of the study calendar are 48 dp high and share the width of the page.
- In a drill, the right choice has a tick and a wrong one a cross, and both are read out. The panel with the answer is announced when it opens, and so is the reply to a typed word that isn't counted.
- In My notes, the line with the word at the cursor isn't announced as the cursor moves, so it never talks over typing. It stands after the text, with **Add to my cards** beside it. A note beside a page comes after the page.
- A message with a button, such as **Undo**, waits as long as a screen reader is on. It goes when you open another page, when a newer message comes, or once **Undo** would take a later change with it, so it isn't read out again on every page.
- The notice that a change isn't saved yet is announced when it appears, and again once everything is saved.

### Speech and typing

- No exercise is timed. A question waits as long as you need.
- Text-to-speech uses the device's own engine, which usually works offline once a French voice is installed, with a France or Québec **Accent**, a **Speed** from 0.5× to 1.5×, and **Play automatically** set to **When the French appears**, **After showing the answer**, or **Never**.
- **Listen** reads a whole text aloud, one paragraph at a time, with the current one highlighted and marked as selected. With a keyboard, L starts it from anywhere on the page and pauses it, the focus starts on **Pause**, and Esc closes the controls. While it is paused, the words can be opened again, and the speaker beside each paragraph reads that one. The bar can be tapped or dragged, and moves by a sentence with the left and right arrow keys or a screen reader, which reads out the paragraph and how many there are. With animations off, it moves from sentence to sentence instead of gliding. The speed is a slider with five steps, from 0.6× to 1.4×, and says its value as it moves.
- Cards are answered by flipping (**Flip and grade myself**) or by typing (**Type the answer**). The typing screens in Study, Lessons, Conjugation, the phrase trainers, and Common mistakes have a scrollable bar of French accents (`é è ê à â ç ù û ô î ï ë œ`), and so do My notes, with « and » added, and the screen for writing your own cards. The typing screens hide the soft keyboard once the answer is checked. **Strict accents** is off by default.

### Keyboard

[DESKTOP.md](docs/DESKTOP.md#menus-and-keys) has every shortcut, and Ctrl / or F1 (⌘/ on a Mac or an iPad) lists them in the app, each read as one line by a screen reader.

- Tab reaches every button and link on a page. On the desktop, every menu opens with Alt and its first letter (File, View, Go, Help) or with F10, and the arrow keys go through it. A screen reader is told of each menu entry as it is marked. A right-click menu also opens with Shift F10 or the menu key. On Android these menus take a mouse or a keyboard. A finger finds the same marks on the word's page.
- The arrow keys go from one button, tile, or row to the next in their direction, and Enter opens the one with the frame. At the edge of a page, the arrow that points to the tabs leads there, and the opposite one leads back. A page that has nothing more in that direction scrolls instead, so no text is passed over. What Tab or an arrow goes to always comes out from under the tabs and the fade at the edge of the page. In a lesson, a text, or a grammar page, the up and down arrows scroll until something on it is selected with Tab or the left and right arrows. A text field, a slider, and a menu keep the arrows for themselves.
- A frame shows which button, row, or field the keyboard is on. It has two lines, a dark one and a light one, so it shows on any colour in the light and the dark theme. It isn't there after a click or a tap, and the next arrow goes on from the place that was clicked. Tab goes on from what had the frame. Without a frame, Space and Enter do what the page has them for, such as showing the answer.
- A page left with the keyboard has it on the same row or button when you come back.
- Where a page opens beside its list, the up and down arrows go from row to row, Enter goes into the page, and Esc comes back to the list. F6 goes from one to the other from anywhere.
- Page Up and Page Down scroll a page by a screen, and Home and End go to its top and its end (also Ctrl Home and Ctrl End, or Cmd ↑ and Cmd ↓ on a Mac or an iPad). They scroll the list that has the focus or was clicked last, or else the page's main list. In a long read, the left and right arrow keys turn pages, and Page Down and Page Up read on through a page and turn it at its end or its top.
- On every platform, the number keys 1 to 4 pick the choices in Le or la, the trainers, lessons, Reading's questions, Common mistakes, Easier words, and the first card in setup. Enter or Space goes on to the next question. In Conjugation, Space shows the answer, and 1 or 2 says whether you knew it.
- While a keyboard is attached, each button shows its key in a small box, unless **Show keyboard hints** is off in Settings, Appearance. Screen readers skip the box, since the button already says what it does.
- After a typed answer the text field lets go of the focus, so Enter goes straight on. Held down, it counts once, so the page with the answer doesn't go by. In a note beside a page, Tab leaves the text for the line under it, and Esc leaves it for the page. In My notes, Esc goes back to the list.
- When a sentence is built from words, the keyboard goes on to the next word after each one, and to **Check** after the last. Shift and the left or right arrow move the tile with the frame, and so does its right-click menu.
- Icon-only buttons show their name on hover or a long press.

### iPhone and iPad

- The app's text follows the text size chosen in iOS, the larger accessibility sizes included, and **App text size** and **Card text size** apply on top of it. Light and dark follow iOS unless Settings says otherwise.
- Reduce Motion in iOS's accessibility settings turns the app's animations off, as the **Animations** setting does.
- VoiceOver reads the screens through Compose Multiplatform, with the same names, roles, headings, and live regions as TalkBack gets, in the three languages. The navigation bar, the tabs, a sheet's close button, and the alerts are iOS's own controls. The tabs show their names under their icons.
- While VoiceOver or Switch Control runs, icon buttons have no tooltip. The tooltip's wrapper would add one more stop, with no name, before each button.
- An iPad shows the keyboard shortcuts in its menu bar. Keys act on the page or sheet in front.
- Speech uses the best French voice installed in iOS for the chosen accent, offline.

## Known limitations

- Speech depends on the text-to-speech engine installed on the device, so voice quality and whether a Québec voice exists vary from phone to phone.
- On the desktop, screen reader support comes from Compose Multiplatform. VoiceOver works on macOS. On Windows, NVDA and JAWS read the app through the Java Access Bridge, and Narrator can't, since it doesn't use the bridge. NVDA turns the bridge on by itself. For another reader, make a text file named `.accessibility.properties` in your user folder with the line `assistive_technologies=com.sun.java.accessibility.AccessBridge`, then start OuiLearn again. Linux screen readers such as Orca don't see the app.
- A computer's own settings for text size and contrast don't reach the pages. Those in OuiLearn's Settings do the same. On Linux, a desktop that makes its text larger by raising the fonts' resolution (`Xft.dpi`) makes the whole app larger, from the next start.
- What Compose Multiplatform doesn't pass on to a computer's screen reader:
  - announcements, so whether an answer was right is on the page to read but isn't said by itself
  - actions such as "Meaning of…" and **Move earlier**. Tab goes to each word, and Enter opens it, but the word isn't named. **Edit** on Today does the same as the actions on tiles, and Shift and an arrow move the words of a sentence.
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
