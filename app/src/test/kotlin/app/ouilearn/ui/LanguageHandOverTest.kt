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

package app.ouilearn.ui

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** A phone updated to Android 13, which has a place of its own for the language chosen in the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36], application = Application::class)
class LanguageHandOverTest {
    private val app = RuntimeEnvironment.getApplication()
    private val file = app.getSharedPreferences("app_language", Context.MODE_PRIVATE)
    private val system = app.getSystemService(LocaleManager::class.java)

    @Test
    fun theLanguageChosenBeforeTheUpdateStays() {
        file.edit().putString("tag", "fr-CA").putString("english", "UnitedKingdom").commit()
        AppLanguage.handOver(app)
        assertEquals(AppLanguage.QuebecFrench, AppLanguage.current(app))
        assertEquals("UnitedKingdom", file.getString("english", null))
        // Once: the phone's own language, chosen later in the system's settings, isn't undone.
        system.applicationLocales = LocaleList.getEmptyLocaleList()
        AppLanguage.handOver(app)
        assertTrue(system.applicationLocales.isEmpty)
    }

    @Test
    fun oneChosenSinceTheUpdateGoesFirst() {
        file.edit().putString("tag", "fr").commit()
        system.applicationLocales = LocaleList.forLanguageTags("en")
        AppLanguage.handOver(app)
        assertEquals(AppLanguage.English, AppLanguage.current(app))
    }

    @Test
    fun theFirstScreenIsInThatLanguageAlready() {
        val before = Locale.getDefault()
        try {
            file.edit().putString("tag", "fr-CA").commit()
            AppLanguage.handOver(app)
            // The configuration still names the phone's language, as on the first start after the update.
            assertEquals("en", app.resources.configuration.locales[0].language)
            assertEquals("fr-CA", AppLanguage.wrap(app).resources.configuration.locales[0].toLanguageTag())
            assertEquals("fr-CA", Locale.getDefault().toLanguageTag())
        } finally {
            Locale.setDefault(before)
        }
    }
}
