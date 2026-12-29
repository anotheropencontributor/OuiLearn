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

package app.ouilearn

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Parcel
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.ThemeMode
import app.ouilearn.data.settingsStore
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import app.ouilearn.ui.applyDefault
import app.ouilearn.ui.components.DamagedPage
import app.ouilearn.ui.components.DeviceFullPage
import app.ouilearn.ui.components.Hinge
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.components.LocalHinge
import app.ouilearn.ui.OuiLearnNavHost
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.followPhone
import app.ouilearn.ui.now
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.startAfresh
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.theme.colorScheme
import app.ouilearn.ui.theme.isDark
import app.ouilearn.ui.wrap
import app.ouilearn.widget.TodayWidget
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OuiLearnActivity : ComponentActivity() {
    /** A request from outside the app (a looked-up word, a shortcut, the widget) waiting to be opened. */
    private val launch = MutableStateFlow<Launch?>(null)

    /** Reads a text file that was shared, until it is in [launch]. */
    private var reading: Job? = null

    /** The interface language's tag, which the screens' words follow when it changes. */
    private val language = MutableStateFlow(Locale.getDefault().toLanguageTag())

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Android 8 would change the ringer, and the voice can't be turned up before it speaks.
        volumeControlStream = AudioManager.STREAM_MUSIC
        // After a rotation the request was already handled, unless it was still waiting for room, and
        // reopening from Recents repeats the intent that first opened the app; only a fresh start
        // carries a new request.
        val fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (savedInstanceState?.getBoolean(WAITING) != false && !fromHistory) open(intent)
        Shortcuts.publish(this)
        language.value = Locale.getDefault().toLanguageTag()
        // The phone's language may have changed while the app was in the background with no screen open.
        EnglishChoice.followPhone(this, ::spellingChanged)
        // After a language or spelling change the activity starts again with the settings already
        // read: show the app's own background from the start, not the system's light or dark one.
        app.opened.value?.settingsState?.value?.let {
            val dark = isDark(it, systemDark())
            paintWindow(colorScheme(it, dark, this).background)
            colourBars(dark)
        }
        if (app.opened.value?.settingsState?.value == null) waitForSettings()
        setContent {
            val opened by app.opened.collectAsStateWithLifecycle()
            val container = opened
            val bends = remember { hinge(this@OuiLearnActivity) }
            val hinge by bends.collectAsStateWithLifecycle(Hinge())
            if (container != null) CompositionLocalProvider(LocalHinge provides hinge) { Pages(container) } else NotOpen()
        }
    }

    private val app get() = application as OuiLearnApp

    /** Leaves the starting window up for the moment the settings take to read, where an empty page would show. */
    private fun waitForSettings() {
        val content = findViewById<View>(android.R.id.content)
        val latest = SystemClock.uptimeMillis() + LONGEST_WAIT_MS
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (app.opened.value?.settingsState?.value == null && SystemClock.uptimeMillis() < latest) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    /** The window Android shows at the next start, before the app can read its settings, has the page's own light or dark. */
    private fun keepStartWindow(theme: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setSplashScreenTheme(
            when (theme) {
                ThemeMode.System -> Resources.ID_NULL
                ThemeMode.Light -> R.style.Theme_OuiLearn_StartLight
                ThemeMode.Dark -> R.style.Theme_OuiLearn_StartDark
            },
        )
    }

    private fun spellingChanged() {
        app.opened.value?.deck?.spellingChanged()
    }

    @Composable
    private fun Pages(container: AppContainer) {
        val settings by container.settingsState.collectAsStateWithLifecycle()
        val s = settings ?: return
        OuiLearnTheme(s) {
            val background = MaterialTheme.colorScheme.background
            val dark = isDark(s, isSystemInDarkTheme())
            SideEffect {
                paintWindow(background)
                colourBars(dark)
            }
            LaunchedEffect(s.theme) { keepStartWindow(s.theme) }
            CompositionLocalProvider(LocalRegion provides s.region, LocalAppServices provides container, LocalOpenedBackup provides app.openedBackup) {
                // Screens fade through this while they change, so it must be the theme's colour.
                Box(Modifier.fillMaxSize().background(background)) {
                    val pending by launch.collectAsStateWithLifecycle()
                    val tag by language.collectAsStateWithLifecycle()
                    InterfaceLanguage(tag) {
                        OuiLearnNavHost(
                            onboarded = s.onboarded,
                            hapticsOn = s.haptics,
                            launch = pending,
                            onLaunchHandled = { launch.value = null },
                        )
                    }
                }
            }
        }
    }

    /** What shows instead while the learner's data can't be opened. A request the app was opened with waits. */
    @Composable
    private fun NotOpen() {
        val settings by produceState<Settings?>(null) { value = SettingsRepository(settingsStore).currentOrDefaults() }
        val s = settings ?: return
        val storage = remember { Intent(AndroidSettings.ACTION_INTERNAL_STORAGE_SETTINGS).takeIf { it.resolveActivity(packageManager) != null } }
        OuiLearnTheme(s) {
            val background = MaterialTheme.colorScheme.background
            val dark = isDark(s, isSystemInDarkTheme())
            SideEffect {
                paintWindow(background)
                colourBars(dark)
            }
            val tag by language.collectAsStateWithLifecycle()
            val damaged by app.damaged.collectAsStateWithLifecycle()
            InterfaceLanguage(tag) {
                if (damaged) {
                    DamagedPage(
                        settings = s,
                        retry = { app.openAgain() != null },
                        replace = ::goOnWith,
                        look = { again -> app.look(s, again) },
                        goOn = { shown -> app.openedBackup.file = null; app.openRescued(s, shown) },
                    )
                } else {
                    DeviceFullPage(
                        settings = s,
                        computer = false,
                        warnOfUninstalling = true,
                        retry = { app.openAgain() != null },
                        first = remember { app.isFirstStart() },
                        // Some phones keep the page to themselves even though they name it.
                        openStorageSettings = storage?.let { { val _ = runCatching { startActivity(it) } } },
                    )
                }
            }
        }
    }

    /** Opens a new database in place of the damaged one. Settings asks about the [backup] chosen for it, or setup if that isn't done. */
    private suspend fun goOnWith(backup: String?): Boolean {
        app.openedBackup.file = backup
        if (backup != null) launch.value = Launch.Page(SETTINGS_TAB)
        // Moved, but without room for a new one: the page for a full device says so, and keeps the backup.
        return app.openWithoutDamaged() != null || !app.damaged.value
    }

    /**
     * The interface language changed, from setup, Settings or the system's own settings. The
     * manifest keeps the activity running through it, so the new language takes the place of the
     * old one here: Java's default locale (which the screens' strings follow, with the English
     * spelling chosen), then the screens and the home-screen shortcuts.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.applyDefault(this, newConfig)
        if (EnglishChoice.followPhone(this, ::spellingChanged)) {
            EnglishChoice.startAfresh(this)
            return
        }
        val tag = Locale.getDefault().toLanguageTag()
        if (tag == language.value) return
        language.value = tag
        // The activity's own resources keep the language it started in; a fresh context has the new one.
        val fresh = AppLanguage.now(applicationContext)
        Shortcuts.publish(fresh)
        // The name the system's notification settings show for the reminders.
        Reminders.createChannel(fresh)
    }

    /**
     * Esc goes back a page, as on a computer. Android sends it on as an ordinary key that nothing
     * answers, except in a dialog or a menu. On the first page nothing is left to go back to, and it
     * must not close the app.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) return true
        val esc = keyCode == KeyEvent.KEYCODE_ESCAPE && event.repeatCount == 0 && event.hasNoModifiers()
        if (!esc || !onBackPressedDispatcher.hasEnabledCallbacks()) return super.onKeyDown(keyCode, event)
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    /**
     * The menu key opens the menu of a word or a card. Where nothing has one, Android would open the
     * activity's own menu, which is empty and can't be seen, and which takes every key after it.
     */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = keyCode == KeyEvent.KEYCODE_MENU || super.onKeyUp(keyCode, event)

    private fun systemDark(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /**
     * The window shows through whenever nothing is drawn over it: before the first frame and while
     * the activity starts again. Its colour in the theme file only follows the phone's dark mode.
     */
    private var windowColor: Color? = null

    private fun paintWindow(color: Color) {
        if (color == windowColor) return
        windowColor = color
        window.setBackgroundDrawable(ColorDrawable(color.toArgb()))
    }

    private var darkBars: Boolean? = null

    /**
     * The clock and the icons of the system's bars stand on the app's own background. Left alone they
     * follow the phone's dark mode, and can't be seen when the theme chosen in Settings is the other one.
     */
    private fun colourBars(dark: Boolean) {
        if (dark == darkBars) return
        darkBars = dark
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.Transparent.toArgb(), Color.Transparent.toArgb()) { dark },
            navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
        )
    }

    override fun onStart() {
        super.onStart()
        app.activitiesOnScreen++
        app.opened.value?.answerClock?.goOn()
        // Today says what is left. Looking up a word over another app doesn't show it, and leaves the reminder.
        if (isTaskRoot) {
            Reminders.clear(this)
            (application as OuiLearnApp).shown = this
        }
    }

    override fun onStop() {
        super.onStop()
        // A second one, opened by a share, can start before the first has stopped.
        if (--app.activitiesOnScreen == 0) app.opened.value?.answerClock?.stop()
        (application as OuiLearnApp).run { if (shown === this@OuiLearnActivity) shown = null }
        // Leaving the app is when the home screen shows again: bring the widget up to date.
        TodayWidget.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(intent)
    }

    /** Opens what [intent] asks for. A shared file is read first, away from the screen's thread. */
    private fun open(intent: Intent) {
        val file = sharedFile(intent)
        reading?.cancel()
        if (file == null) {
            Launch.from(intent)?.let { launch.value = it }
            return
        }
        reading = lifecycleScope.launch {
            launch.value = withContext(Dispatchers.IO) { Launch.fromFile(contentResolver, file) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Android closes an app that gives it more than about a megabyte to keep. It starts on Today
        // again instead, which offers what was being written. A turned screen keeps it all here.
        if (!isChangingConfigurations && outState.length() > MOST_KEPT) outState.clear()
        outState.putBoolean(WAITING, app.opened.value == null || reading?.isActive == true)
    }

    /** How many bytes this takes on its way to Android. */
    private fun Bundle.length(): Int {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(this)
            return parcel.dataSize()
        } finally {
            parcel.recycle()
        }
    }

    private companion object {
        /** Half of what Android takes, since other messages to it share the room. */
        const val MOST_KEPT = 500_000

        /** Whether the request the activity was opened with still waits for the learner's data, or for the file in it. */
        const val WAITING = "waiting_for_room"
        const val LONGEST_WAIT_MS = 1_500L

        /** The place of Settings among the tabs. */
        const val SETTINGS_TAB = 4

        /** What [enableEdgeToEdge] puts behind the navigation buttons by itself, before Android 10. */
        val LIGHT_SCRIM = Color(0xE6FFFFFF).toArgb()
        val DARK_SCRIM = Color(0x801B1B1B).toArgb()
    }
}
