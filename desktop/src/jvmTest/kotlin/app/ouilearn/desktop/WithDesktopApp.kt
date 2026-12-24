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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** Someone past setup. Nothing moves, so a test finds things where they stay. */
internal val pastSetup: (Settings) -> Settings = { it.copy(onboarded = true, tutorialSeen = true, animations = false) }

/**
 * Runs [test] with the app in English on the data in [folder], a new one by default, once the decks
 * are ready. It is always noon, on a day when Today suggests a lesson: every third day it suggests a
 * text, and what a test looks for would then not be there.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun withDesktopApp(
    settings: (Settings) -> Settings = pastSetup,
    english: EnglishChoice? = null,
    folder: File = Files.createTempDirectory("ouilearn").toFile(),
    test: (DesktopApp) -> Unit,
) {
    // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
    // test runs its composition off the Swing thread.
    Dispatchers.setMain(InPlace)
    val before = Locale.getDefault()
    val zone = TimeZone.getDefault()
    // No test runs into the hour its day would change: here that is midnight or 11 PM.
    TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(12 - Instant.now().atOffset(ZoneOffset.UTC).hour)))
    val textDay = NextStep.textDay(Level.A1, StudyDay(0).dayNumber(System.currentTimeMillis()))
    val app = DesktopApp(folder, "test")
    try {
        app.languages.defaultOnFirstSetup()
        app.languages.setLanguage(AppLanguage.English)
        english?.let { app.languages.setEnglish(it) {} }
        app.start()
        runBlocking {
            withTimeout(180_000) { app.container.deckReady.first { it } }
            // A day that starts at 11 PM is still the one before at noon.
            app.container.settings.update { settings(it.copy(dayStartHour = if (textDay) 23 else 0)) }
            // The first screen is chosen once, from this copy, which follows the saved settings.
            val saved = app.container.settings.current()
            app.container.settingsState.first { it == saved }
        }
        test(app)
    } finally {
        app.container.quit()
        Locale.setDefault(before)
        TimeZone.setDefault(zone)
        Dispatchers.resetMain()
    }
}

/**
 * Quits the app and waits for what still ran in it, which would go on into the next test. The
 * database stays open, as in the app: a page just left can still be reading from it.
 */
internal fun DesktopContainer.quit() {
    close()
    runBlocking { scope.coroutineContext.job.cancelAndJoin() }
}
