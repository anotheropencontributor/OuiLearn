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

package app.ouilearn.ui.platform

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockTest {
    private fun locale(tag: String) = Locale.forLanguageTag(tag)

    private fun write(tag: String, is24Hour: Boolean): String =
        LocalTime.of(19, 30).format(DateTimeFormatter.ofPattern(timePattern(locale(tag), is24Hour), locale(tag)))

    @Test
    fun theRegionPicksTheClock() {
        assertTrue(usesTwelveHourClock(locale("en-US")))
        assertTrue(usesTwelveHourClock(locale("en-CA")))
        assertFalse(usesTwelveHourClock(locale("en-GB")))
        assertFalse(usesTwelveHourClock(locale("fr-FR")))
        // « 19 h 30 »: the h in quotes is a word, not the hour.
        assertFalse(usesTwelveHourClock(locale("fr-CA")))
    }

    @Test
    fun aTimeIsWrittenTheLanguagesWayOnTheClockAskedFor() {
        assertEquals("19:30", write("en-GB", is24Hour = true))
        assertEquals("19:30", write("fr-FR", is24Hour = true))
        assertEquals("19 h 30", write("fr-CA", is24Hour = true))
        assertEquals("7:30", write("en-US", is24Hour = false).take(4))
        assertTrue(write("en-US", is24Hour = false).endsWith("PM"))
        assertEquals("19:30", write("en-US", is24Hour = true))
        assertTrue(write("en-GB", is24Hour = false).startsWith("7:30"))
    }

    @Test
    fun quebecWritesAWholeHourWithoutZeros() {
        assertEquals("19\u00a0h", quebecTime(19 * 60))
        assertEquals("19\u00a0h\u00a030", quebecTime(19 * 60 + 30))
        assertEquals("7\u00a0h\u00a005", quebecTime(7 * 60 + 5))
        assertEquals("0\u00a0h", quebecTime(0))
    }

    @Test
    fun theSystemRegionComesFromWhatJavaFoundAtStart() {
        val saved = listOf("user.language", "user.country", "user.language.format", "user.country.format").associateWith { System.getProperty(it) }
        try {
            System.setProperty("user.language", "en")
            System.setProperty("user.country", "GB")
            System.clearProperty("user.language.format")
            System.clearProperty("user.country.format")
            assertEquals(locale("en-GB"), systemFormatLocale(os = "Windows 11"))
            // Windows and macOS can give the region's formats apart from the display language.
            System.setProperty("user.language.format", "en")
            System.setProperty("user.country.format", "US")
            assertEquals(locale("en-US"), systemFormatLocale(os = "Windows 11"))
        } finally {
            saved.forEach { (key, value) -> if (value == null) System.clearProperty(key) else System.setProperty(key, value) }
        }
    }

    @Test
    fun linuxTakesTheRegionFromTheLocaleForTimes() {
        // KDE Plasma's region settings: American English, with times as in Britain.
        val plasma = mapOf("LANG" to "en_US.UTF-8", "LC_TIME" to "en_GB.UTF-8")
        assertEquals(locale("en-GB"), systemFormatLocale("Linux", plasma::get))
        assertEquals(locale("en-CA"), systemFormatLocale("Linux", (plasma + ("LC_ALL" to "en_CA.UTF-8"))::get))
        assertEquals(locale("fr-FR"), systemFormatLocale("Linux", mapOf("LANG" to "fr_FR.UTF-8@euro", "LC_TIME" to "")::get))
        assertEquals(null, posixTimeLocale(mapOf("LANG" to "C.UTF-8")::get))
        assertEquals(null, posixTimeLocale(emptyMap<String, String>()::get))
    }
}
