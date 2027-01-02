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

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Vibrator
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.ouilearn.ui.findActivity
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.voice_steps_android
import java.util.WeakHashMap

@Composable
actual fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
}

actual fun systemName(): String = "Android ${Build.VERSION.RELEASE}"

@Composable
actual fun rememberSystemSettings(): SystemSettings {
    val context = LocalContext.current
    return remember(context) {
        object : SystemSettings {
            override fun openNotificationSettings() {
                start(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }

            override val hasSpeechSettings = true

            override fun openSpeechSettings(): Boolean = start(context, Intent("com.android.settings.TTS_SETTINGS"))

            override val voiceSteps = Res.string.voice_steps_android
        }
    }
}

/** Opens [intent]'s screen; false when the device has none, or keeps it to itself. */
private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/**
 * True when reminders can be seen. Android 13 and later ask the learner first, and on every version
 * notifications can be turned off in the system's settings: the app's, or the reminders alone.
 */
fun canNotify(context: Context): Boolean {
    val notifications = context.getSystemService(NotificationManager::class.java)
    return notifications.areNotificationsEnabled() && notifications.notificationChannels.none { it.importance == NotificationManager.IMPORTANCE_NONE }
}

/** Whether Android would still ask the learner. Once allowed, only its settings bring notifications back. */
private fun canAsk(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

private const val ASKED = "asked"

@Composable
actual fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): NotificationPermission {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onResult)
    val answer by rememberUpdatedState(onResult)
    return remember(context, launcher) {
        // Of this installation alone: Android's backup leaves the file out.
        val asked = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
        object : NotificationPermission {
            override fun needsAsking(): Boolean = !canNotify(context)

            override fun neverAsked(): Boolean = canAsk(context) && !asked.getBoolean(ASKED, false)

            override fun ask() {
                if (canAsk(context)) {
                    asked.edit().putBoolean(ASKED, true).apply()
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    answer(canNotify(context))
                }
            }
        }
    }
}

// Every screen shares the activity's view, and while one page slides over another both are there: the
// screen is let go when the last page that keeps it awake has left, not when the first one does. A word
// looked up from another app opens a window of its own, which is counted by itself.
private val screenKeepers = WeakHashMap<View, Int>()

@Composable
actual fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        if (on) {
            screenKeepers[view] = (screenKeepers[view] ?: 0) + 1
            view.keepScreenOn = true
        }
        onDispose {
            if (on) {
                val left = (screenKeepers[view] ?: 1) - 1
                screenKeepers[view] = left
                if (left == 0) view.keepScreenOn = false
            }
        }
    }
}

@Composable
actual fun rememberIsRecreated(): () -> Boolean {
    val activity = LocalContext.current.findActivity()
    return { activity?.isChangingConfigurations == true }
}

@Composable
actual fun DialogScrim(dim: Float) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(dim) }
}

@Composable
actual fun windowWidthDp(): Int = LocalConfiguration.current.screenWidthDp

@Composable
actual fun hasHardwareKeyboard(): Boolean {
    val config = LocalConfiguration.current
    return config.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY &&
        config.hardKeyboardHidden == android.content.res.Configuration.HARDKEYBOARDHIDDEN_NO
}

actual fun commandIsMeta(): Boolean = false

@Composable
actual fun deviceVibrates(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.getSystemService(Vibrator::class.java)?.hasVibrator() == true }
}

actual fun pointsWithMouse(): Boolean = false

actual fun hearsStatesOnly(): Boolean = false

actual fun bundlesSkia(): Boolean = false

@Composable
actual fun screenReaderOn(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

// TalkBack passes over the wrapper, which has nothing to say.
@Composable
actual fun tooltipIsInTheWay(): Boolean = false

@Composable
actual fun deviceInDarkTheme(): Boolean = isSystemInDarkTheme()

actual fun fullWindowDialog(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

// The window dims nothing once DialogScrim has said so.
actual fun clearWindowDialog(): DialogProperties = fullWindowDialog()

// Android's own animation setting decides for its dialogs.
actual fun letDialogsMove(move: Boolean) = Unit

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

@Composable
actual fun rememberSystemBack(): (() -> Unit)? {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return null
    return remember(dispatcher) { { dispatcher.onBackPressed() } }
}

@Composable
actual fun rememberCloseApp(): (() -> Unit)? {
    val activity = LocalContext.current.findActivity() ?: return null
    return remember(activity) { { activity.finish() } }
}

actual fun phoneInCanada(): Boolean = PhoneCountry.inCanada()

@Composable
actual fun interfaceInCanada(): Boolean = PhoneCountry.hasCanadaLocale(LocalConfiguration.current.locales)
