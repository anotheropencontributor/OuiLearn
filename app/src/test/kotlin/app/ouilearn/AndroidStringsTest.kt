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
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.res.android.ConfigDescription
import org.robolectric.res.android.ResTable_config

/**
 * The strings Android shows itself (the widget, notifications, shortcuts), in each language the
 * app has. The build keeps only these languages of the app's and the libraries' resources
 * (`localeFilters`), so each of them must still find its own text, and a language the app doesn't
 * have gets the British English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AndroidStringsTest {
    private fun text(qualifiers: String, id: Int): String {
        RuntimeEnvironment.setQualifiers(qualifiers)
        return RuntimeEnvironment.getApplication().getString(id)
    }

    @Test
    fun eachLanguageFindsItsOwnText() {
        assertEquals("Situation phrases practised", text("en-rCA", R.string.routine_kind_situations))
        assertEquals("Situation phrases practiced", text("en-rUS", R.string.routine_kind_situations))
        assertEquals("Le or la?", text("en-rUS", R.string.gender_title))
        assertEquals("Le ou la\u00a0?", text("fr", R.string.gender_title))
        assertEquals("Le ou la\u00a0?", text("fr-rFR", R.string.gender_title))
        assertEquals("Le ou la?", text("fr-rCA", R.string.gender_title))
        assertEquals("Phrases de situations travaillées", text("fr-rCA", R.string.routine_kind_situations))
    }

    /**
     * What each English folder holds. Robolectric's qualifiers fall back to the default folder rather
     * than to another region, so [aPhoneTakesTheFolderOfItsOwnEnglish] checks which folder a phone picks.
     */
    @Test
    fun britishEnglishKeepsItsSpelling() {
        for (locale in listOf("en", "en-rGB", "en-rAU", "en-rIN")) {
            assertEquals(locale, "Situation phrases practised", text(locale, R.string.routine_kind_situations))
            assertEquals(locale, "Practise le or la", text(locale, R.string.shortcut_gender_long))
        }
        assertEquals("Practice le or la", text("en-rUS", R.string.shortcut_gender_long))
        assertEquals("Practise le or la", text("en-rCA", R.string.shortcut_gender_long))
    }

    @Test
    fun aLanguageTheAppDoesNotHaveGetsBritishEnglish() {
        assertEquals("Situation phrases practised", text("de-rDE", R.string.routine_kind_situations))
    }

    /**
     * The folder Android picks for a phone's language, with Robolectric's copy of the platform's own
     * matching and a locale set as a phone sets it: `setBcp47Locale` works out the script, and with it
     * a resource in another region of the language matches. Without `values-en`, English (UK),
     * Australia, India and Ireland took `values-en-rCA`, and English with no country `values-en-rUS`.
     */
    @Test
    fun aPhoneTakesTheFolderOfItsOwnEnglish() {
        val folders = File("src/main/res").list().orEmpty().filter { LOCALE_FOLDER.matches(it) }
        fun config(folder: String) = ResTable_config().also { c ->
            folder.removePrefix("values").removePrefix("-").takeIf { it.isNotEmpty() }?.let { ConfigDescription.parse(it, c) }
        }
        fun picked(tag: String): String {
            val phone = ResTable_config().apply { setBcp47Locale(tag) }
            return folders.map { it to config(it) }
                .filter { (_, c) -> c.match(phone) }
                .reduce { best, next -> if (next.second.isBetterThan(best.second, phone)) next else best }
                .first
        }
        for (tag in listOf("en", "en-GB", "en-AU", "en-IN", "en-IE")) assertEquals(tag, "values-en", picked(tag))
        assertEquals("values-en-rUS", picked("en-US"))
        assertEquals("values-en-rCA", picked("en-CA"))
        assertEquals("values-fr", picked("fr-FR"))
        assertEquals("values-fr", picked("fr-BE"))
        assertEquals("values-fr-rCA", picked("fr-CA"))
        assertEquals("values", picked("de-DE"))
    }

    private companion object {
        val LOCALE_FOLDER = Regex("values(-[a-z]{2}(-r[A-Z]{2})?)?")
    }
}
