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
import android.content.Context
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class AndroidKeyValueStoreTest {
    /** The drafts are tried again until then. */
    @Test
    fun knowsWhetherAnEditWasWritten() {
        val app = RuntimeEnvironment.getApplication()
        val store = AndroidKeyValueStore(app, "form_drafts", waits = true)
        store.edit { putString("drafts", "chat") }
        assertTrue(store.isStored)
        val folder = File(app.applicationInfo.dataDir, "shared_prefs")
        assertTrue("chat" in File(folder, "form_drafts.xml").readText())

        // With a file in the place of the folder, nothing can be written there.
        folder.deleteRecursively()
        folder.writeText("")
        store.edit { remove("drafts") }
        assertFalse(store.isStored)
        folder.delete()
        store.edit { remove("drafts") }
        assertTrue(store.isStored)
        assertFalse("chat" in File(folder, "form_drafts.xml").readText())
        assertEquals(null, app.getSharedPreferences("form_drafts", Context.MODE_PRIVATE).getString("drafts", null))
    }
}
