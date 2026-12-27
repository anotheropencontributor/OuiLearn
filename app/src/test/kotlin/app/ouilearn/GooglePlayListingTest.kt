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

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Android 8 and 10 have the older way to ask who installed the app, Android 11 and later the newer one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 29, 30, 36], application = Application::class)
class GooglePlayListingTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val page = "https://play.google.com/store/apps/details?id=${context.packageName}"

    private fun installedBy(installer: String?) {
        context.packageManager.setInstallerPackageName(context.packageName, installer)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            shadowOf(context.packageManager).setInstallSourceInfo(context.packageName, installer, installer)
        }
    }

    /** Puts an app on the device that opens web addresses. */
    private fun opensLinks(app: String) {
        val activity = ComponentName(app, "$app.Links")
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataScheme("https")
        }
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(activity)
            addIntentFilterForActivity(activity, filter)
        }
        shadowOf(context as Application).checkActivities(true)
    }

    @Test
    fun onlyACopyFromGooglePlayCanBeRated() {
        installedBy("com.android.vending")
        assertTrue(fromGooglePlay(context))
        for (other in listOf("org.fdroid.fdroid", "com.google.android.packageinstaller", null)) {
            installedBy(other)
            assertFalse("installed by $other", fromGooglePlay(context))
        }
    }

    @Test
    fun thePageOpensInGooglePlay() {
        opensLinks("com.android.vending")
        GooglePlayListing(context).rate()
        val opened = shadowOf(context as Application).nextStartedActivity
        assertEquals("com.android.vending", opened.`package`)
        assertEquals(page, opened.dataString)
        assertEquals("what is shared", page, GooglePlayListing(context).page)
    }

    @Test
    fun withoutGooglePlayThePageOpensInTheBrowser() {
        opensLinks("org.example.browser")
        GooglePlayListing(context).rate()
        val opened = shadowOf(context as Application).nextStartedActivity
        assertNull(opened.`package`)
        assertEquals(page, opened.dataString)
    }

    @Test
    fun withNeitherNothingHappens() {
        shadowOf(context as Application).checkActivities(true)
        GooglePlayListing(context).rate()
        assertNull(shadowOf(context).nextStartedActivity)
    }
}
