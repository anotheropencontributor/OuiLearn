/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.OuiLearnNavHost
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.widget.TodayWidget
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** A request from outside the app (a looked-up word, a shortcut, the widget) waiting to be opened. */
    private val launch = MutableStateFlow<Launch?>(null)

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
        val settingsFlow = (application as OuiLearnApp).container.settings.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent
            OuiLearnTheme(s) {
                CompositionLocalProvider(LocalRegion provides s.region) {
                    val pending by launch.collectAsStateWithLifecycle()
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
