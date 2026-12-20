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
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import app.ouilearn.ui.applyDefault
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.OuiLearnNavHost
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.followPhone
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.startAfresh
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.theme.colorScheme
import app.ouilearn.ui.theme.isDark
import app.ouilearn.ui.wrap
import app.ouilearn.widget.TodayWidget
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

class OuiLearnActivity : ComponentActivity() {
    /** A request from outside the app (a looked-up word, a shortcut, the widget) waiting to be opened. */
    private val launch = MutableStateFlow<Launch?>(null)

    /** The interface language's tag, which the screens' words follow when it changes. */
    private val language = MutableStateFlow(Locale.getDefault().toLanguageTag())

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a rotation the request was already handled, and reopening from Recents repeats the
        // intent that first opened the app; only a fresh start carries a new request.
        val fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (savedInstanceState == null && !fromHistory) launch.value = Launch.from(intent)
        Shortcuts.publish(this)
        language.value = Locale.getDefault().toLanguageTag()
        val container = (application as OuiLearnApp).container
        // The phone's language may have changed while the app was in the background with no screen open.
        EnglishChoice.followPhone(this, container.deck::spellingChanged)
        val settingsFlow = container.settingsState
        // After a language or spelling change the activity starts again with the settings already
        // read: show the app's own background from the start, not the system's light or dark one.
        settingsFlow.value?.let { paintWindow(colorScheme(it, isDark(it, systemDark()), this).background) }
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            OuiLearnTheme(s) {
                val background = MaterialTheme.colorScheme.background
                SideEffect { paintWindow(background) }
                CompositionLocalProvider(LocalRegion provides s.region, LocalAppServices provides container) {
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
        if (EnglishChoice.followPhone(this, (application as OuiLearnApp).container.deck::spellingChanged)) {
            EnglishChoice.startAfresh(this)
            return
        }
        val tag = Locale.getDefault().toLanguageTag()
        if (tag == language.value) return
        language.value = tag
        // The activity's own resources keep the language it started in; a fresh context has the new one.
        val fresh = AppLanguage.wrap(applicationContext)
        Shortcuts.publish(fresh)
        // The name the system's notification settings show for the reminders.
        Reminders.createChannel(fresh)
    }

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

    override fun onStop() {
        super.onStop()
        // Leaving the app is when the home screen shows again: bring the widget up to date.
        TodayWidget.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Launch.from(intent)?.let { launch.value = it }
    }
}
