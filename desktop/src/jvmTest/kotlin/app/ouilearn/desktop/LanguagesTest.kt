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

package app.ouilearn.desktop

import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import java.io.File
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanguagesTest {
    private val before = Locale.getDefault()
    private val languages = Languages(FileKeyValueStore(File(Files.createTempDirectory("ouilearn").toFile(), "app_language.json").path))

    @AfterTest
    fun restore() = Locale.setDefault(before)

    @Test
    fun anEnglishInterfaceCarriesTheSpellingsCountry() {
        val system = Locale.forLanguageTag("de-DE")
        assertEquals("en-CA", Languages.locale(AppLanguage.English, EnglishChoice.Canada, system, "de-DE").toLanguageTag())
        // German isn't offered, so following the system shows English.
        assertEquals("en-GB", Languages.locale(AppLanguage.System, EnglishChoice.UK, system, "de-DE").toLanguageTag())
        val quebec = Locale.forLanguageTag("fr-CA")
        assertEquals(quebec, Languages.locale(AppLanguage.System, EnglishChoice.Default, quebec, "fr-CA"))
        assertEquals("fr-FR", Languages.locale(AppLanguage.French, EnglishChoice.Default, quebec, "fr-CA").toLanguageTag())
    }

    @Test
    fun theWeekStartsOnTheDayOfTheChosenRegion() {
        val system = Locale.forLanguageTag("en-US")
        fun firstDay(language: AppLanguage, english: EnglishChoice = EnglishChoice.Default, of: Locale = system) =
            WeekFields.of(Languages.locale(language, english, of, of.toLanguageTag())).firstDayOfWeek
        assertEquals(DayOfWeek.MONDAY, firstDay(AppLanguage.French))
        assertEquals(DayOfWeek.SUNDAY, firstDay(AppLanguage.QuebecFrench))
        assertEquals(DayOfWeek.MONDAY, firstDay(AppLanguage.English, EnglishChoice.UK))
        assertEquals(DayOfWeek.SUNDAY, firstDay(AppLanguage.English, EnglishChoice.US))
        assertEquals(DayOfWeek.SUNDAY, firstDay(AppLanguage.English, EnglishChoice.Canada))
        // A system set to French with no country shows France French, and keeps a country it has.
        assertEquals(DayOfWeek.MONDAY, firstDay(AppLanguage.System, of = Locale.forLanguageTag("fr")))
        assertEquals("fr-BE", Languages.locale(AppLanguage.System, EnglishChoice.Default, Locale.forLanguageTag("fr-BE"), "fr-BE").toLanguageTag())
        assertEquals(DayOfWeek.SUNDAY, firstDay(AppLanguage.System, of = Locale.forLanguageTag("fr-CA")))
    }

    @Test
    fun aNewLanguageShowsTheScreensAgainAndIsKept() {
        val restarts = mutableListOf<Boolean>()
        languages.onChange = { restarts += it }
        languages.setLanguage(AppLanguage.QuebecFrench)
        languages.setLanguage(AppLanguage.QuebecFrench)
        assertEquals(listOf(false), restarts)
        assertEquals(Locale.forLanguageTag("fr-CA"), Locale.getDefault())
        assertEquals(AppLanguage.QuebecFrench, languages.language())
    }

    @Test
    fun aNewSpellingStartsTheScreensAfresh() {
        languages.setEnglish(EnglishChoice.US) {}
        val restarts = mutableListOf<Boolean>()
        var dropped = 0
        languages.onChange = { restarts += it }
        languages.setEnglish(EnglishChoice.UK) { dropped++ }
        assertEquals(listOf(true), restarts)
        assertEquals(1, dropped)
        assertEquals(EnglishChoice.UK, languages.english())
    }

    @Test
    fun theFirstSetupFollowsTheSystemAgainOnce() {
        languages.setLanguage(AppLanguage.French)
        assertTrue(languages.defaultOnFirstSetup())
        assertEquals(AppLanguage.System, languages.language())
        languages.setLanguage(AppLanguage.French)
        assertFalse(languages.defaultOnFirstSetup())
        assertEquals(AppLanguage.French, languages.language())
    }
}
