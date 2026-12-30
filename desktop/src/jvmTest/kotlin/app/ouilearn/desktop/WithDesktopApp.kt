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

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import app.ouilearn.data.Settings
import app.ouilearn.data.appClock
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** A Wednesday on which Today suggests a lesson up to B1, and a text from B2. */
internal val LESSON_DAY: LocalDate = LocalDate.of(2026, 3, 4)

/** The day after, on which Today suggests a text up to B1. */
internal val TEXT_DAY: LocalDate = LESSON_DAY.plusDays(1)

/** A clock that shows [start] when it is made and goes on from there. */
internal class ClockFrom(private val start: Instant) : Clock {
    private val made = TimeSource.Monotonic.markNow()
    override fun now(): Instant = start + made.elapsedNow()
}

/** Someone past setup. Nothing moves, so a test finds things where they stay. */
internal val pastSetup: (Settings) -> Settings = { it.copy(onboarded = true, tutorialSeen = true, animations = false) }

/**
 * Runs [test] with the app in English on the data in [folder], a new one by default, once the decks
 * are ready. It is always noon on [day], so what Today suggests and how long its date is don't depend
 * on when the tests run.
 */
internal fun withDesktopApp(
    settings: (Settings) -> Settings = pastSetup,
    english: EnglishChoice? = null,
    folder: File = Files.createTempDirectory("ouilearn").toFile(),
    day: LocalDate = LESSON_DAY,
    test: (DesktopApp) -> Unit,
) {
    // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
    // test runs its composition off the Swing thread.
    InPlace.useAsMain()
    val before = Locale.getDefault()
    val zone = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    appClock = ClockFrom(day.atTime(12, 0).toInstant(ZoneOffset.UTC).toKotlinInstant())
    // The Windows and Mac machines that run the tests on GitHub are set to show no animations.
    val app = DesktopApp(folder, "test", systemMotion = { true })
    try {
        app.languages.defaultOnFirstSetup()
        app.languages.setLanguage(AppLanguage.English)
        english?.let { app.languages.setEnglish(it) {} }
        app.start()
        runBlocking {
            withTimeout(180_000) { app.container.deckReady.first { it } }
            app.container.settings.update(settings)
            // The first screen is chosen once, from this copy, which follows the saved settings.
            val saved = app.container.settings.current()
            app.container.settingsState.first { it == saved }
        }
        test(app)
    } finally {
        app.container.quit()
        Locale.setDefault(before)
        TimeZone.setDefault(zone)
        appClock = Clock.System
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

/** What fits [matcher] in the window that is open over the page, or on the page when none is. */
internal fun SemanticsNodeInteractionsProvider.inFront(matcher: SemanticsMatcher): SemanticsNodeInteractionCollection {
    val open = onAllNodes(isDialog()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    return onAllNodes(if (open) matcher and (hasAnyAncestor(isDialog()) or hasAnyAncestor(isPopup())) else matcher)
}
