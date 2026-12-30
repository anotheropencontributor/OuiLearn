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

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.core.content.pm.ShortcutManagerCompat
import app.ouilearn.ui.platform.LauncherIcon
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The icon on the home screen, and the shortcuts that go with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 36], application = Application::class)
class LauncherIconsTest {
    private val app = RuntimeEnvironment.getApplication()
    private val before = Locale.getDefault()

    @After
    fun setBack() = Locale.setDefault(before)

    /** The application's context keeps the language the app started in. */
    @Test
    fun anotherIconKeepsTheShortcutsInTheLanguageJustChosen() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("fr-CA")
        } else {
            app.getSharedPreferences("app_language", Context.MODE_PRIVATE).edit().putString("tag", "fr-CA").commit()
        }
        AndroidLauncherIcons(app).set(LauncherIcon.Original)
        val labels = ShortcutManagerCompat.getDynamicShortcuts(app).associate { it.id to it.shortLabel.toString() }
        assertEquals("Étudier", labels["study"])
    }
}
