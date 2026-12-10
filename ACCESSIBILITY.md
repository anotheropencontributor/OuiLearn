# Accessibility

OuiLearn aims to be usable with screen readers, large text, high contrast, reduced motion, and without relying on gestures or sound. This page describes what the app supports, its known limitations, what we expect from UI contributions, and how to report accessibility barriers.

## Goals and supported environments

- **Target**: Android accessibility guidelines and WCAG 2.1 Level AA where they apply to a native Android app.
- **Platforms**: Android 8.0 (API 26) and newer, tested with TalkBack, Android system font scaling, and narrow screen widths.

## What the app supports

### Visual and typography

- **Themes and colours**: Light, Dark, and Follow system modes, plus a **Pure black in dark mode** option for OLED screens. You can use Android wallpaper colours (Material You on Android 12+) or choose from nine built-in colour sets.
- **High contrast**: **Settings → Appearance → High contrast** increases contrast between text, borders and surfaces.
- **Text size and font**: Independent sliders for **Interface text size** (85%–140%) and **Card text size** (80%–150%), on top of Android's system font-size setting. Cards can be displayed in **Serif** or **Sans-serif**.

### Motion and sensory

- **Animations**: **Settings → Vibration and effects → Animations** lets you slow animations down, speed them up, or turn them off completely.
- **Celebrations, vibration and sound**: Goal confetti, haptic feedback, and soft sound effects (with their own volume slider) can each be turned off independently.
- **No gesture-only actions**: Sideways swipes between tabs, screens, and exercise questions can be turned off under **Swipe gestures**. Every swipe action has a visible button equivalent.

### Screen readers (TalkBack)

- Interactive icons and buttons include spoken labels (`contentDescription`) in English, France French and Québec French.
- Switches, checkboxes and radio options use full-row toggleable or selectable targets with semantic roles (`Switch`, `Checkbox`, `RadioButton`).
- Section titles are marked as headings for heading-by-heading navigation, and exercise feedback uses polite live regions so TalkBack announces whether an answer was right or wrong.
- Progress charts and the study calendar provide concise spoken summaries while hiding decorative axis ticks and legends from screen-reader focus.
- Interactive controls aim for at least a 48 × 48 dp touch target.

### Audio and input

- **Text-to-speech**: Offline, on-device speech with France or Québec voice selection, adjustable speech rate (0.5×–1.5×), and configurable autoplay (**When shown**, **After reveal**, or **Never**).
- **Answering cards**: Choose **Flip** mode (no typing required) or **Type** mode. Typing screens in Study, Lessons, Mistakes drills and Custom Cards include a scrollable French accent bar (`é è ê à â ç ù û ô î ï ë œ`) and hide the soft keyboard once you check your answer. **Strict accents** is off by default.

## Known limitations

- **On-device speech voices**: Spoken audio relies on the text-to-speech engine installed on the device. Voice quality and Québec French availability vary by phone and installed TTS engine.
- **Study calendar and charts**: TalkBack reads a summary of each chart and the study calendar (total reviews or days studied), rather than stepping through every individual day square or bar.

## Contributor requirements

For pull requests that add or change UI:

- Give every interactive icon or image a clear, localised `contentDescription` (English, France French, Québec French), and mark purely decorative elements with `contentDescription = null` or `clearAndSetSemantics`.
- Use full-row `toggleable` / `selectable` modifiers with the right `Role` for switches, checkboxes and radio rows, and keep touch targets at least 48 × 48 dp.
- Never rely on colour or swipe gestures alone to convey meaning or perform an action.
- Respect `LocalAnimations.current` when adding motion.
- Keep Android lint passing in CI.

## Reporting an accessibility problem

If a screen, control or flow doesn't work well with TalkBack, large text, switch access, or another assistive tool, please open an [Accessibility issue](https://github.com/anotheropencontributor/OuiLearn/issues/new?template=accessibility.yml).

Accessibility reports are treated as high priority, especially when a barrier blocks a core flow such as reviewing cards, taking a lesson, or changing settings.
