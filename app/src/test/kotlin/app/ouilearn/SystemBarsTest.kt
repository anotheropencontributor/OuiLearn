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

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.ThemeMode
import app.ouilearn.data.settingsStore
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The clock and the icons at the top of the screen can be read on the theme chosen in the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = FreshApp::class)
class SystemBarsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun barsFollowTheTheme() {
        val app = RuntimeEnvironment.getApplication()
        val settings = SettingsRepository(app.settingsStore)
        runBlocking { settings.reset() }
        ActivityScenario.launch<OuiLearnActivity>(Intent(app, OuiLearnActivity::class.java)).use { scenario ->
            fun darkIcons(): Boolean {
                var dark = false
                scenario.onActivity {
                    val bars = WindowCompat.getInsetsController(it.window, it.window.decorView)
                    check(bars.isAppearanceLightStatusBars == bars.isAppearanceLightNavigationBars)
                    dark = bars.isAppearanceLightStatusBars
                }
                return dark
            }
            for (theme in listOf(ThemeMode.Dark, ThemeMode.Light, ThemeMode.Dark)) {
                runBlocking { settings.update { it.copy(theme = theme) } }
                compose.waitUntil(30_000) { darkIcons() == (theme == ThemeMode.Light) }
                scenario.recreate()
                compose.waitUntil(30_000) { darkIcons() == (theme == ThemeMode.Light) }
            }
        }
    }

    @Test
    @Config(qualifiers = "en-rGB-w412dp-h915dp-notnight-xhdpi")
    fun onALightPhone() = barsFollowTheTheme()

    @Test
    @Config(qualifiers = "en-rGB-w412dp-h915dp-night-xhdpi")
    fun onADarkPhone() = barsFollowTheTheme()
}
