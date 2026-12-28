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

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.ouilearn.ui.components.interfaceLocale
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.listen_no_voice_linux
import app.ouilearn.ui.res.listen_no_voice_mac
import app.ouilearn.ui.res.listen_no_voice_windows
import app.ouilearn.ui.res.voice_steps_flatpak
import app.ouilearn.ui.res.voice_steps_linux
import app.ouilearn.ui.res.voice_steps_linux_command
import app.ouilearn.ui.res.voice_steps_mac
import app.ouilearn.ui.res.voice_steps_windows
import app.ouilearn.ui.theme.SystemDarkTheme
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.util.TimeZone

// The desktop has no notification permission and no notification settings to open; these keep the
// shared screens working there.

@Composable
actual fun appVersion(): String = System.getProperty("ouilearn.version") ?: "dev"

// Java still has the Mac's old name, Mac OS X.
actual fun systemName(): String = "${System.getProperty("os.name").replace("Mac OS X", "macOS")} ${System.getProperty("os.version")}"

@Composable
actual fun rememberSystemSettings(): SystemSettings = remember { ComputerSettings() }

/** Where voices are added on Windows and on a Mac. On Linux they are programs to install, and no page is the same everywhere. */
internal class ComputerSettings(
    os: String = System.getProperty("os.name").orEmpty(),
    private val installed: (String) -> Boolean = ::onPath,
    flatpak: Boolean = File("/.flatpak-info").exists(),
    private val open: (URI) -> Unit = { Desktop.getDesktop().browse(it) },
) : SystemSettings {
    private val windows = os.startsWith("Windows")
    private val mac = os.startsWith("Mac")

    override fun openNotificationSettings() = Unit

    override val hasSpeechSettings = windows || mac

    override fun openSpeechSettings(): Boolean = hasSpeechSettings && runCatching { open(URI(if (windows) WINDOWS_SPEECH else MAC_SPEECH)) }.isSuccess

    override val noVoice = when {
        windows -> Res.string.listen_no_voice_windows
        mac -> Res.string.listen_no_voice_mac
        else -> Res.string.listen_no_voice_linux
    }

    // A Fedora whose system can't be changed by dnf has rpm-ostree. OuiLearn reaches Pied's voice through spd-say.
    override val voiceCommand = INSTALL.firstOrNull { !hasSpeechSettings && !flatpak && !installed("rpm-ostree") && installed(it.program) }
        ?.let { "sudo ${it.install} espeak-ng" + if (installed("spd-say")) "" else " ${it.spdSay}" }.orEmpty()

    override val voiceSteps = when {
        windows -> Res.string.voice_steps_windows
        mac -> Res.string.voice_steps_mac
        flatpak -> Res.string.voice_steps_flatpak
        voiceCommand.isNotEmpty() -> Res.string.voice_steps_linux_command
        else -> Res.string.voice_steps_linux
    }

    private companion object {
        class Packages(val program: String, val install: String, val spdSay: String = "speech-dispatcher")

        val INSTALL = listOf(
            Packages("apt", "apt install"),
            Packages("dnf", "dnf install", "speech-dispatcher-utils"),
            Packages("zypper", "zypper install"),
            Packages("pacman", "pacman -S"),
        )

        const val WINDOWS_SPEECH = "ms-settings:speech"
        const val MAC_SPEECH = "x-apple.systempreferences:com.apple.preference.universalaccess?SpokenContent"
    }
}

private fun onPath(program: String): Boolean =
    System.getenv("PATH").orEmpty().split(File.pathSeparatorChar).any { File(it, program).canExecute() }

@Composable
actual fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): NotificationPermission = remember {
    object : NotificationPermission {
        override fun needsAsking(): Boolean = false

        override fun ask() = onResult(true)
    }
}

@Composable
actual fun KeepScreenOn(on: Boolean) = Unit

@Composable
actual fun rememberIsRecreated(): () -> Boolean = { false }

@Composable
actual fun DialogScrim(dim: Float) = Unit

@Composable
actual fun windowWidthDp(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }

@Composable
actual fun hasHardwareKeyboard(): Boolean = true

actual fun commandIsMeta(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

@Composable
actual fun deviceVibrates(): Boolean = false

actual fun pointsWithMouse(): Boolean = true

actual fun hearsStatesOnly(): Boolean = true

actual fun bundlesSkia(): Boolean = true

@Composable
actual fun screenReaderOn(): Boolean = SystemScreenReader.on

/** Whether a screen reader is known to run. The desktop app asks a Mac, and it is no until it has. */
object SystemScreenReader {
    var on: Boolean by mutableStateOf(false)
}

@Composable
actual fun tooltipIsInTheWay(): Boolean = false

@Composable
actual fun deviceInDarkTheme(): Boolean = SystemDarkTheme.on ?: isSystemInDarkTheme()

actual fun fullWindowDialog(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false)

// Compose Multiplatform hears Esc as the back key on the desktop, and the screens' own handlers
// (closing a panel before leaving, asking before a lesson is left half done) come before the
// navigation's, as they do on Android.
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)

// The way Esc takes, so that a swipe also closes a page's own step before it leaves the page.
@Composable
actual fun rememberSystemBack(): (() -> Unit)? {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return null
    val back = remember { DirectNavigationEventInput() }
    DisposableEffect(dispatcher, back) {
        dispatcher.addInput(back)
        onDispose { dispatcher.removeInput(back) }
    }
    return remember(back) { { back.backCompleted() } }
}

@Composable
actual fun rememberCloseApp(): (() -> Unit)? = null

actual fun phoneInCanada(): Boolean {
    return System.getProperty("user.country") == "CA" || isCanadianTimeZone(TimeZone.getDefault().id)
}

@Composable
actual fun interfaceInCanada(): Boolean = interfaceLocale().region == "CA"
