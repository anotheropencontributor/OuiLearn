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

import android.app.Application
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LastActivityStoreTest {
    private lateinit var store: LastActivityStore

    @Before
    fun setUp() {
        store = LastActivityStore(RuntimeEnvironment.getApplication())
        store.clear()
    }

    @Test
    fun theLatestActivityIsRememberedAcrossRestarts() {
        assertNull(store.current.value)
        store.record(ActivityKind.Lesson, "a1-greetings")
        store.record(ActivityKind.Reading, "r-3")
        assertEquals(LastActivity(ActivityKind.Reading, "r-3"), store.current.value)
        assertEquals(store.current.value, LastActivityStore(RuntimeEnvironment.getApplication()).current.value)
    }

    @Test
    fun aBlankTargetMeansNone() {
        store.record(ActivityKind.Gender, "  ")
        assertEquals(LastActivity(ActivityKind.Gender, null), store.current.value)
        store.record(ActivityKind.Mistake)
        assertEquals(LastActivity(ActivityKind.Mistake, null), LastActivityStore(RuntimeEnvironment.getApplication()).current.value)
    }

    @Test
    fun aRenamedLessonTextOrTopicIsFollowed() {
        val changes = IdChanges(
            lessons = IdTable(renamed = mapOf("a1-old" to "a1-new")),
            readings = IdTable(renamed = mapOf("old-text" to "new-text")),
            topics = IdTable(renamed = mapOf("old-topic" to "new-topic")),
        )
        store.record(ActivityKind.Lesson, "a1-old")
        store.rename(changes)
        assertEquals(LastActivity(ActivityKind.Lesson, "a1-new"), LastActivityStore(RuntimeEnvironment.getApplication()).current.value)
        store.record(ActivityKind.Reading, "old-text")
        store.rename(changes)
        assertEquals(LastActivity(ActivityKind.Reading, "new-text"), store.current.value)
        store.record(ActivityKind.Topic, "old-topic")
        store.rename(changes)
        assertEquals(LastActivity(ActivityKind.Topic, "new-topic"), store.current.value)
        // Only the kind of ID the target is: a mistake named like an old lesson stays as it is.
        store.record(ActivityKind.Mistake, "a1-old")
        store.rename(changes)
        assertEquals(LastActivity(ActivityKind.Mistake, "a1-old"), store.current.value)
    }

    @Test
    fun clearingForgetsIt() {
        store.record(ActivityKind.Topic, "food")
        store.clear()
        assertNull(store.current.value)
        assertNull(LastActivityStore(RuntimeEnvironment.getApplication()).current.value)
    }
}
