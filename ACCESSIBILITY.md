# Accessibility

OuiLearn aims to be usable with screen readers, large text, high contrast, reduced motion, and without relying on gestures or sound. This page lists what the app supports today and how to report anything that gets in your way.

## Visual and typography

- **Themes and colours**: Light, Dark, and Follow system modes, plus a **Pure black in dark mode** option for OLED screens. You can use Android wallpaper colours (Material You on Android 12+) or choose from nine built-in colour sets.
- **High contrast**: **Settings → Appearance → High contrast** increases contrast between text, borders and surfaces.
- **Text size and font**: Independent sliders for **Interface text size** (85%–140%) and **Card text size** (80%–150%), on top of Android's system font-size setting. Cards can be displayed in **Serif** or **Sans-serif**.

## Motion and sensory

- **Animations**: **Settings → Vibration and effects → Animations** lets you slow animations down, speed them up, or turn them off completely.
- **Celebrations, vibration and sound**: Goal confetti, haptic feedback, and soft sound effects (with their own volume slider) can each be turned off independently.
- **No gesture-only actions**: Sideways swipes between tabs, screens, and exercise questions can be turned off under **Swipe gestures**. Every swipe action has a visible button equivalent.

## Screen readers (TalkBack)

- Interactive icons and buttons include spoken labels (`contentDescription`) in English, France French and Québec French.
- Switches, checkboxes and radio options use full-row toggleable/selectable targets with proper semantic roles (`Switch`, `Checkbox`, `RadioButton`).
- Section headings are marked as headings for heading-by-heading navigation, and exercise feedback uses polite live regions so TalkBack reads whether an answer was right or wrong.
- Progress charts and the study calendar provide concise spoken summaries while hiding decorative axis ticks and legends from screen-reader focus.
- Interactive controls aim for at least a 48 × 48 dp touch target.

## Audio and input

- **Text-to-speech**: Offline, on-device speech with France or Québec voice selection, adjustable speech rate (0.5×–1.5×), and configurable autoplay (**When shown**, **After reveal**, or **Never**).
- **Answering cards**: Choose **Flip** mode (no typing required) or **Type** mode. Typing screens in Study, Lessons, Mistakes drills and Custom Cards include a scrollable French accent bar (`é è ê à â ç ù û ô î ï ë œ`) and hide the soft keyboard once you check your answer. **Strict accents** is off by default.

## Reporting an accessibility problem

If a screen, control or flow doesn't work well with TalkBack, large text, switch access, or another assistive tool, please open an issue on [GitHub Issues](https://github.com/anotheropencontributor/OuiLearn/issues/new). Include:

- Which screen or feature you were using
- The assistive tool or setting involved (for example, TalkBack, 140% text size, High contrast)
- What happened and what you expected
- The app version (**Settings → About OuiLearn**) and Android version
