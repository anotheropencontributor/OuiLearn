/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SettingsRepositoryTest {
    private val settings = SettingsRepository(RuntimeEnvironment.getApplication())

    // The settings store is one per process, so other tests may have left focused topics in it.
    @Test
    fun aValueOutOfRangeIsNeverStored() = runBlocking {
        settings.update { it.copy(dayStartHour = 30, newPerDay = -3, desiredRetention = 2f, topics = emptySet(), firstTopics = setOf("food")) }

        val stored = settings.current()
        assertEquals(23, stored.dayStartHour)
        assertEquals(0, stored.newPerDay)
        assertEquals(0.99f, stored.desiredRetention)
        assertEquals(emptySet<String>(), stored.firstTopics)
        settings.reset()
    }
}
