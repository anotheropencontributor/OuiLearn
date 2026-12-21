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
import android.content.res.Configuration
import android.os.LocaleList
import android.view.View
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PhoneLanguageTest {
    private val before = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(before)

    private fun wrapped(qualifiers: String): Configuration {
        RuntimeEnvironment.setQualifiers(qualifiers)
        return AppLanguage.wrap(RuntimeEnvironment.getApplication()).resources.configuration
    }

    /** English words beside Arabic digits and month names, on a mirrored page, helped nobody. */
    @Test
    fun aPhoneInALanguageTheAppLacksGetsEnglishThroughout() {
        val arabic = wrapped("ar-rEG")
        assertEquals("en", arabic.locales.get(0).language)
        assertEquals("en", Locale.getDefault().language)
        assertEquals(View.LAYOUT_DIRECTION_LTR, arabic.layoutDirection)
        AppLanguage.applyDefault(RuntimeEnvironment.getApplication(), Configuration().apply { setLocale(Locale.GERMANY) })
        assertEquals("en", Locale.getDefault().language)
        // A second language OuiLearn has comes before English, as it does for the words.
        AppLanguage.applyDefault(RuntimeEnvironment.getApplication(), Configuration().apply { setLocales(LocaleList.forLanguageTags("de-CH,fr-CH")) })
        assertEquals("fr-CH", Locale.getDefault().toLanguageTag())
        assertEquals("fr-BE", wrapped("fr-rBE").locales.get(0).toLanguageTag())
    }
}
