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

package app.ouilearn.data

import app.ouilearn.core.srs.Rating
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Settings says that the app can be rated. */
class RateOfferTest {
    private val folder = tempDir()
    private val data = AppData(
        database = memoryDatabase(),
        settingsStore = testSettingsStore(),
        assets = SourceAssets(),
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { _, error -> throw error },
    )

    @After
    fun tearDown() {
        runBlocking { data.quit() }
        data.database.close()
    }

    private suspend fun offered() = withTimeout(20_000) { data.offersRating().first() }

    /** Study on the day [ago] days before today. */
    private suspend fun study(ago: Int) {
        val settings = data.settings.current()
        val then = nowMillis() - ago * 86_400_000L
        data.study.grade(data.study.buildQueue(settings, now = then).first(), Rating.Easy, settings, 2_000, then)
    }

    @Test
    fun itComesOnceTheLearnerHasStudiedForAWeek() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true) }
        assertFalse("nothing studied yet", offered())
        study(ago = 6)
        study(ago = 0)
        assertFalse("six days ago is too soon", offered())
        study(ago = 7)
        assertTrue(offered())
        data.settings.update { it.copy(onboarded = false) }
        assertFalse(offered())
    }

    @Test
    fun oneDayLongAgoIsNotAWeekWithTheApp() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true) }
        study(ago = 40)
        study(ago = 40)
        assertFalse(offered())
        study(ago = 39)
        assertTrue(offered())
    }

    @Test
    fun theAnswerIsFinalAndGoesWithABackup() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true) }
        study(ago = 8)
        study(ago = 1)
        assertTrue(offered())
        data.settings.update(RateOffer::answered)
        assertFalse(offered())
        assertEquals("a stored name never changes", setOf("rate"), data.settings.current().declinedOffers)

        val backup = File(folder, "backup.ouilearn").path
        data.backups.export(backup, null)
        data.settings.update { it.copy(declinedOffers = emptySet()) }
        assertTrue(offered())
        data.restore(backup, null)
        assertFalse(offered())
    }
}
