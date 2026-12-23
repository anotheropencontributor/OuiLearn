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

import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import java.io.File
import java.nio.file.Files
import java.time.LocalTime
import java.util.Locale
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

/** Runs [test] with the app in English on the data in [folder], a new one by default, once the decks are ready. */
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
    val app = DesktopApp(folder, "test")
    try {
        app.languages.defaultOnFirstSetup()
        app.languages.setLanguage(AppLanguage.English)
        english?.let { app.languages.setEnglish(it) {} }
        app.start()
        runBlocking {
            withTimeout(180_000) { app.container.deckReady.first { it } }
            // No test runs into the hour its day would change.
            app.container.settings.update { settings(it.copy(dayStartHour = (LocalTime.now().hour + 12) % 24)) }
            // The first screen is chosen once, from this copy, which follows the saved settings.
            val saved = app.container.settings.current()
            app.container.settingsState.first { it == saved }
        }
        test(app)
    } finally {
        app.container.quit()
        Locale.setDefault(before)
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
