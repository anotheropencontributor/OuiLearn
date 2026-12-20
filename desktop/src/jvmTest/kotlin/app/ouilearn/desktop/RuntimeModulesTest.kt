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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCodec
import java.awt.Desktop
import java.awt.SystemTray
import java.nio.charset.Charset
import java.time.DayOfWeek
import java.time.LocalDate
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.Locale
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The parts of Java that the desktop app reaches only at run time. The packages bundle a Java
 * runtime cut down to the modules listed in desktop/build.gradle.kts, and a module left out there
 * fails only when the app gets to it, so `runtimeTest` runs these and the other desktop tests on
 * that runtime as well.
 */
class RuntimeModulesTest {
    @Test
    fun frenchDatesAndWeeks() {
        // Locale data beyond American English is in jdk.localedata, which the packages cut down to
        // English and French in every region.
        val december = LocalDate.of(2026, 12, 1)
        assertEquals("décembre", DateTimeFormatter.ofPattern("MMMM", Locale.FRANCE).format(december))
        assertEquals("décembre", DateTimeFormatter.ofPattern("MMMM", Locale.CANADA_FRENCH).format(december))
        assertEquals(DayOfWeek.MONDAY, WeekFields.of(Locale.FRANCE).firstDayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, WeekFields.of(Locale.CANADA_FRENCH).firstDayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, WeekFields.of(Locale.US).firstDayOfWeek)
        assertEquals(DayOfWeek.MONDAY, WeekFields.of(Locale.UK).firstDayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, WeekFields.of(Locale.CANADA).firstDayOfWeek)
        assertEquals("déc.", DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("fr-CH")).format(december))
        // Québec's own formats, which differ from France's, are kept with "fr".
        assertEquals("2026-12-01", DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.CANADA_FRENCH).format(december))
        assertEquals("01/12/2026", DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.FRANCE).format(december))
        assertEquals("1\u00a0234,5", NumberFormat.getInstance(Locale.CANADA_FRENCH).format(1234.5))
        assertEquals("50\u00a0%", NumberFormat.getPercentInstance(Locale.CANADA_FRENCH).format(0.5))
    }

    @Test
    fun encryptedBackupRoundTrip() {
        val backup = Backup(createdAt = 0, appVersion = "test", cards = emptyList(), reviews = emptyList())
        val codec = BackupCodec()
        val password = "correct horse battery staple".toCharArray()
        assertEquals(backup, codec.decode(codec.encode(backup, password), password))
        assertEquals(backup, codec.decode(codec.encode(backup)))
    }

    @Test
    fun desktopClassesLoad() {
        // Tray, browser links and sounds (java.desktop), and the bridge that screen readers use on
        // Windows (jdk.accessibility).
        SystemTray::class.java.name
        Desktop::class.java.name
        AudioSystem.getAudioFileTypes()
        Class.forName("com.sun.java.accessibility.util.EventQueueMonitor")
    }

    @Test
    fun charsetsForOtherSystems() {
        // Command output on Windows and older Macs can come in these (jdk.charsets).
        for (name in listOf("windows-1252", "IBM850", "x-MacRoman")) Charset.forName(name)
    }
}
