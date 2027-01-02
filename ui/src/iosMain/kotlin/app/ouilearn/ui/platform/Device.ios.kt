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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.ui.platform

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.isDialogAnimationEnabled
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.interfaceLocale
import platform.Foundation.NSLocale
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTimeZone
import platform.Foundation.NSURL
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.localTimeZone
import platform.Foundation.preferredLanguages
import platform.GameController.GCKeyboard
import platform.GameController.GCKeyboardDidConnectNotification
import platform.GameController.GCKeyboardDidDisconnectNotification
import platform.UIKit.UIAccessibilityIsSwitchControlRunning
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
import platform.UIKit.UIAccessibilitySwitchControlStatusDidChangeNotification
import platform.UIKit.UIAccessibilityVoiceOverStatusDidChangeNotification
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPhone
import platform.UIKit.UIUserInterfaceStyle
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun appVersion(): String = appVersionName()

actual fun systemName(): String = "${UIDevice.currentDevice.systemName} ${UIDevice.currentDevice.systemVersion}"

@Composable
actual fun rememberSystemSettings(): SystemSettings = remember {
    object : SystemSettings {
        override fun openNotificationSettings() = openUrl(UIApplicationOpenNotificationSettingsURLString)

        // iOS has no page an app may open for its voices; Settings explains where to find them.
        override val hasSpeechSettings = false

        override fun openSpeechSettings(): Boolean = false
    }
}

/**
 * What iOS last said about reminders. It answers only asynchronously, so the answer is read as a screen
 * that asks opens and each time the learner comes back to it, and kept here for all of them.
 */
private object Notifications {
    var allowed by mutableStateOf(false)
    var known by mutableStateOf(false)
    var asked by mutableStateOf(true)
}

@Composable
actual fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): NotificationPermission {
    val result by rememberUpdatedState(onResult)
    LifecycleResumeEffect(Unit) {
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
            val status = settings?.authorizationStatus
            val ok = status == UNAuthorizationStatusAuthorized || status == UNAuthorizationStatusProvisional ||
                status == UNAuthorizationStatusEphemeral
            dispatch_async(dispatch_get_main_queue()) {
                Notifications.allowed = ok
                Notifications.known = true
                Notifications.asked = status != UNAuthorizationStatusNotDetermined
            }
        }
        onPauseOrDispose { }
    }
    return remember {
        object : NotificationPermission {
            override fun needsAsking(): Boolean = !Notifications.allowed

            override fun isOff(): Boolean = Notifications.known && !Notifications.allowed

            override fun neverAsked(): Boolean = !Notifications.asked

            override fun ask() {
                UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
                    UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
                ) { granted, _ ->
                    dispatch_async(dispatch_get_main_queue()) {
                        Notifications.allowed = granted
                        Notifications.asked = true
                        result(granted)
                    }
                }
            }
        }
    }
}

// Every page on a stack stays composed, and so does a tab that isn't showing. So only a page that
// shows keeps the screen awake, and the screen is let go when the last such page stops: a session
// closed over a text being read leaves the screen on for the text, and a text left open in Learn
// doesn't keep it on in the other tabs.
private var screenKeepers = 0

@Composable
actual fun KeepScreenOn(on: Boolean) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val keeps = on && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(keeps) {
        if (keeps) {
            screenKeepers++
            UIApplication.sharedApplication.idleTimerDisabled = true
        }
        onDispose {
            if (keeps && --screenKeepers == 0) UIApplication.sharedApplication.idleTimerDisabled = false
        }
    }
}

@Composable
actual fun rememberIsRecreated(): () -> Boolean = { false }

@Composable
actual fun DialogScrim(dim: Float) = Unit

@Composable
actual fun windowWidthDp(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }

@Composable
actual fun hasHardwareKeyboard(): Boolean =
    observed(listOf(GCKeyboardDidConnectNotification, GCKeyboardDidDisconnectNotification)) { GCKeyboard.coalescedKeyboard != null }

// iPad keyboards have Command, which the shortcuts use as a Mac does.
actual fun commandIsMeta(): Boolean = true

@Composable
actual fun deviceVibrates(): Boolean = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPhone

actual fun pointsWithMouse(): Boolean = false

actual fun hearsStatesOnly(): Boolean = false

actual fun bundlesSkia(): Boolean = true

@Composable
actual fun screenReaderOn(): Boolean =
    observed(listOf(UIAccessibilityVoiceOverStatusDidChangeNotification)) { UIAccessibilityIsVoiceOverRunning() }

@Composable
actual fun tooltipIsInTheWay(): Boolean =
    observed(listOf(UIAccessibilityVoiceOverStatusDidChangeNotification, UIAccessibilitySwitchControlStatusDidChangeNotification)) {
        UIAccessibilityIsVoiceOverRunning() || UIAccessibilityIsSwitchControlRunning()
    }

// The app's windows are given the theme chosen in Settings (the app's Look), which is what Compose
// then reports as the system's. The screen keeps the device's own. Read again when the windows'
// look changes and when the app comes back to the front, as after a visit to Control Centre.
@Composable
actual fun deviceInDarkTheme(): Boolean {
    val shown = isSystemInDarkTheme()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(shown, lifecycle) {
        val screen = appWindow()?.windowScene?.screen
        if (screen == null) shown else screen.traitCollection.userInterfaceStyle == UIUserInterfaceStyle.UIUserInterfaceStyleDark
    }
}

actual fun fullWindowDialog(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false)

@OptIn(ExperimentalComposeUiApi::class)
actual fun clearWindowDialog(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false, scrimColor = Color.Transparent, animateTransition = false)

@OptIn(ExperimentalComposeUiApi::class)
actual fun letDialogsMove(move: Boolean) {
    ComposeUiFlags.isDialogAnimationEnabled = move
}

// Compose Multiplatform hears the edge swipe as back on iOS while a screen has a back step of its
// own. Every page on a stack stays composed there, so only the page in front may take the swipe,
// and its navigation bar is told, so that its back button takes the same step.
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = enabled && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = active, onBackCompleted = onBack)
    val bar = LocalNativeBar.current
    if (bar != null && active) {
        DisposableEffect(bar) {
            bar.holdBack(true)
            onDispose { bar.holdBack(false) }
        }
    }
}

@Composable
actual fun rememberSystemBack(): (() -> Unit)? = null

// iOS apps never close themselves.
@Composable
actual fun rememberCloseApp(): (() -> Unit)? = null

actual fun phoneInCanada(): Boolean {
    val languages = NSLocale.preferredLanguages.filterIsInstance<String>()
    if (languages.any { tag -> LanguageRegion.of(tag) == "CA" }) return true
    if (NSLocale.currentLocale.countryCode == "CA") return true
    return isCanadianTimeZone(NSTimeZone.localTimeZone.name)
}

@Composable
actual fun interfaceInCanada(): Boolean = interfaceLocale().region == "CA"

/** The region of a language tag such as "fr-CA" or "fr-Latn-CA", or "" without one. */
internal object LanguageRegion {
    fun of(tag: String): String =
        tag.split('-', '_').drop(1).firstOrNull { it.length == 2 && it.all(Char::isLetter) }?.uppercase().orEmpty()
}

/** Opens a URL the system handles, such as the app's page in Settings. */
internal fun openUrl(url: String) {
    val target = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(target, options = emptyMap<Any?, Any?>(), completionHandler = null)
}

/** [read] now, and again each time one of [notifications] is posted while this is shown. */
@Composable
private fun observed(notifications: List<String?>, read: () -> Boolean): Boolean {
    var value by remember { mutableStateOf(read()) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val tokens = notifications.map { name ->
            center.addObserverForName(name, `object` = null, queue = NSOperationQueue.mainQueue) { _ -> value = read() }
        }
        onDispose { tokens.forEach(center::removeObserver) }
    }
    return value
}
