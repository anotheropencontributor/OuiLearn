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

package app.ouilearn

import android.content.Intent
import android.net.Uri
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What Reset everything has to take from an Android phone beside the learner's data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshApp::class)
class ResetTest {
    @Test
    fun aResetForgetsTheLastPictureAndTheBackupFolder() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as FreshApp
        val picture = File(app.cacheDir, "shared/progress.png").apply { parentFile!!.mkdirs() }.apply { writeText("x") }
        val folder = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ABackups")
        app.contentResolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertEquals(1, app.contentResolver.persistedUriPermissions.size)
        withTimeout(120_000) { app.container.deckReady.first { it } }
        app.container.resetEverything()
        assertFalse(picture.exists())
        assertEquals(0, app.contentResolver.persistedUriPermissions.size)
    }
}
