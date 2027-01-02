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
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.datetime.DayOfWeek
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLocaleManager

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

    /**
     * The app's screen can stay open while its window changes size, in split screen or as a phone
     * folds. Whatever the language, the pages must then see the new width.
     */
    @Test
    @Config(sdk = [26, 36])
    fun theLanguageLeavesTheWindowsSizeToTheSystem() {
        for (phone in listOf("en-rGB", "fr-rFR", "de-rDE")) {
            RuntimeEnvironment.setQualifiers("$phone-w840dp-h900dp")
            val context = AppLanguage.wrap(RuntimeEnvironment.getApplication())
            val language = context.resources.configuration.locales.get(0)
            assertEquals(phone, 840, context.resources.configuration.screenWidthDp)
            RuntimeEnvironment.setQualifiers("$phone-w360dp-h800dp")
            assertEquals(phone, 360, context.resources.configuration.screenWidthDp)
            assertEquals(language, context.resources.configuration.locales.get(0))
        }
    }

    /** Before Android 13 the system reports a change with the phone's languages, not the one picked in the app. */
    @Test
    @Config(sdk = [26])
    fun aLanguagePickedInTheAppOutlastsOtherChanges() {
        RuntimeEnvironment.setQualifiers("en-rGB")
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("app_language", Context.MODE_PRIVATE).edit().putString("tag", "fr-CA").commit()
        AppLanguage.applyDefault(app, Configuration(app.resources.configuration))
        assertEquals("fr-CA", Locale.getDefault().toLanguageTag())
    }

    /**
     * The widget, the reminders, and the shortcuts take their words from the application, which
     * stays in the language it started in until Android closes it.
     */
    @Test
    @Config(sdk = [26, 36])
    fun theApplicationSpeaksTheLanguagePickedSinceItStarted() {
        RuntimeEnvironment.setQualifiers("en-rGB")
        val app = AppLanguage.wrap(RuntimeEnvironment.getApplication())
        fun words() = AppLanguage.now(app).resources.configuration.locales.get(0).toLanguageTag() to Locale.getDefault().toLanguageTag()
        assertEquals("en-GB" to "en-GB", words())
        pick("fr-CA")
        assertEquals("fr-CA" to "fr-CA", words())
        pick("")
        assertEquals("en-GB" to "en-GB", words())
    }

    /** The shared screens choose their words by the default locale, which can still be the phone's. */
    @Test
    @Config(sdk = [33, 36])
    fun theDefaultLocaleFollowsTheScreensFrench() {
        RuntimeEnvironment.setQualifiers("fr-rCA")
        Locale.setDefault(Locale.US)
        AppLanguage.wrap(RuntimeEnvironment.getApplication())
        assertEquals("fr-CA", Locale.getDefault().toLanguageTag())
    }

    /**
     * Once French is picked in the app, the system's resources put it before the phone's own languages. The
     * meanings of someone in Britain then came in American spelling from the next start on.
     */
    @Test
    @Config(sdk = [33, 36], shadows = [BritishPhone::class])
    fun theEnglishSpellingFollowsThePhoneAndNotTheLanguagePicked() {
        for (picked in listOf("fr", "fr-rCA")) {
            wrapped(picked)
            assertEquals(picked, EnglishVariant.UK, EnglishChoice.system())
        }
    }

    /** A phone in British English, whatever language its apps are in. */
    @Implements(value = LocaleManager::class, minSdk = 33)
    class BritishPhone : ShadowLocaleManager() {
        @Implementation
        override fun getSystemLocales(): LocaleList = LocaleList.forLanguageTags("en-GB")
    }

    private fun pick(tag: String) {
        val app = RuntimeEnvironment.getApplication()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            app.getSharedPreferences("app_language", Context.MODE_PRIVATE).edit().putString("tag", tag).commit()
        }
    }

    /** The activity's configuration still says English after French is picked, until the app is opened again. */
    @Test
    fun contentFollowsTheLanguageTheScreensWereGiven() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var tag by mutableStateOf("en-GB")
        var french: Boolean? = null
        var tuesday: String? = null
        activity.setContent {
            InterfaceLanguage(tag) {
                french = frenchUi()
                tuesday = dayName(DayOfWeek.TUESDAY, DayNameStyle.Full)
            }
        }
        settle()
        assertEquals(false to "Tuesday", french to tuesday)
        tag = "fr-FR"
        settle()
        assertEquals(true to "mardi", french to tuesday)
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
}
