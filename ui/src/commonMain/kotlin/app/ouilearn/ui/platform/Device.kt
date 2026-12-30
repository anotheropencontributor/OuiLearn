/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.voice_steps
import org.jetbrains.compose.resources.StringResource

/** The app's version name, as the store lists it ("1.0.0"). */
@Composable
expect fun appVersion(): String

/** The system the app runs on, with its version, for bug reports ("Android 15"). On Linux, the distribution and its desktop. */
expect fun systemName(): String

/** The system's own settings screens the app sends the learner to. */
interface SystemSettings {
    /** The app's notification settings, to turn reminders back on after saying no. */
    fun openNotificationSettings()

    /** Whether there are text-to-speech settings to open. */
    val hasSpeechSettings: Boolean

    /** The text-to-speech settings, to install or choose a French voice; false when there are none to open. */
    fun openSpeechSettings(): Boolean

    /** What to say where a word can't be read for want of a French voice. */
    val noVoice: StringResource get() = Res.string.listen_no_voice

    /** Where a French voice comes from on this system, and how to add one. */
    val voiceSteps: StringResource get() = Res.string.voice_steps
}

@Composable
expect fun rememberSystemSettings(): SystemSettings

/** Permission to show reminders, which Android 13 and later ask the learner for, and which can be taken back in the system's settings. */
interface NotificationPermission {
    /** True when the app has to ask before it can show reminders. */
    fun needsAsking(): Boolean

    /** True once it is known that the system shows none of the app's reminders. */
    fun isOff(): Boolean = needsAsking()

    /**
     * True when the app has never asked on this device, as after a restored backup that has reminders
     * on. Only asking can turn them on then: iOS lists no notifications for such an app in its settings.
     */
    fun neverAsked(): Boolean = false

    /** Asks, or says no at once where only the system's settings can allow it. The answer goes to the callback given to [rememberNotificationPermission]. */
    fun ask()
}

@Composable
expect fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): NotificationPermission

/** Keeps the screen awake while [on] and this is shown. A computer goes by its own power settings. */
@Composable
expect fun KeepScreenOn(on: Boolean)

/**
 * Whether the page stops only to be built again, as Android does when the phone turns or its look
 * changes. Asked at the moment it stops.
 */
@Composable
expect fun rememberIsRecreated(): () -> Boolean

/** Inside a dialog: how dark the scrim behind it is, from 0 (none) to 1. */
@Composable
expect fun DialogScrim(dim: Float)

/** The width of the app's window in dp, which decides between the phone and the wide layout. */
@Composable
expect fun windowWidthDp(): Int

/** True while a physical keyboard is attached, so keyboard shortcuts are worth showing. */
@Composable
expect fun hasHardwareKeyboard(): Boolean

/** True where shortcuts use Cmd rather than Ctrl, as on a Mac. */
expect fun commandIsMeta(): Boolean

/** Whether the device can vibrate. Computers, iPads, and many tablets can't. */
@Composable
expect fun deviceVibrates(): Boolean

/** True where people point with a mouse rather than a finger, so the help says click, not tap. */
expect fun pointsWithMouse(): Boolean

/**
 * True where Compose passes a screen reader only the states the system knows, such as ticked or
 * expanded, and not a `stateDescription` or a chip's `selected`: on a computer.
 */
expect fun hearsStatesOnly(): Boolean

/** True where the app carries Compose's own drawing library (Skia) and SQLite, which Android has in the system. */
expect fun bundlesSkia(): Boolean

/** True while a screen reader that explores by touch (TalkBack) is on, so nothing it needs moves out of reach. */
@Composable
expect fun screenReaderOn(): Boolean

/**
 * True while a tooltip's wrapper would be one more stop for assistive technology: on iPhone and iPad
 * the wrapper is an element of its own, with no name, that VoiceOver and Switch Control stop on
 * before the button inside it.
 */
@Composable
expect fun tooltipIsInTheWay(): Boolean

/**
 * True while the phone or computer itself is set to dark, whatever theme the app shows. On iPhone
 * and iPad the app's windows take the theme chosen in Settings, so Compose's own answer there is
 * the app's.
 */
@Composable
expect fun deviceInDarkTheme(): Boolean

/** A dialog that fills the window, drawn edge to edge where the platform allows it. */
expect fun fullWindowDialog(): DialogProperties

/** The same with nothing drawn behind it, for a dialog that fades the page under it itself. It comes and goes without a movement of its own. */
expect fun clearWindowDialog(): DialogProperties

/** Handles the system's back gesture or button while [enabled]. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Goes back as the system's back gesture would, through every [BackHandler]; null where there is none. */
@Composable
expect fun rememberSystemBack(): (() -> Unit)?

/** Closes the app's window, back to where the learner came from; null where an app doesn't close itself. */
@Composable
expect fun rememberCloseApp(): (() -> Unit)?

/** One of the phone's languages is for Canada, or its time zone is Canadian. */
expect fun phoneInCanada(): Boolean

/** One of the languages the interface is using is for Canada. */
@Composable
expect fun interfaceInCanada(): Boolean

/** Whether the platform's own dialogs fade in and out. Compose has them do so for every setting unless it is told. */
expect fun letDialogsMove(move: Boolean)
