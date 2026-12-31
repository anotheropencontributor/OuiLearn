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
import android.content.Context
import android.os.Build
import app.ouilearn.ui.platform.InstalledFrom
import app.ouilearn.ui.platform.installedFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Android 8 and 10 have the older way to ask who installed the app, Android 11 and later the newer one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 29, 30, 36], application = Application::class)
class InstalledFromTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    private fun from(installer: String?, startedBy: String? = installer): InstalledFrom? {
        context.packageManager.setInstallerPackageName(context.packageName, installer)
        if (Build.VERSION.SDK_INT >= 30) shadowOf(context.packageManager).setInstallSourceInfo(context.packageName, startedBy, installer)
        return installedFrom(context)
    }

    @Test
    fun aStoreIsNamed() {
        assertEquals(InstalledFrom.GooglePlay, from("com.android.vending"))
        assertEquals(InstalledFrom.FDroid, from("org.fdroid.fdroid"))
        assertEquals(InstalledFrom.FDroid, from("org.fdroid.basic"))
        assertEquals(InstalledFrom.FDroid, from("org.fdroid.fdroid.privileged"))
    }

    @Test
    fun aFileOpenedOnThePhoneIsTheApk() {
        assertEquals(InstalledFrom.Apk, from("com.google.android.packageinstaller"))
        assertEquals(InstalledFrom.Apk, from("com.miui.packageinstaller"))
        if (Build.VERSION.SDK_INT >= 30) assertEquals(InstalledFrom.Apk, from(null, startedBy = "com.google.android.packageinstaller"))
    }

    @Test
    fun anyOtherAnswerSaysNothing() {
        assertNull(from(null))
        assertNull(from(null, startedBy = "com.android.shell"))
        assertNull(from("com.looker.droidify"))
        assertNull(from("dev.imranr.obtainium"))
    }

    @Test
    fun anUpdateByAnotherAppReplacesTheAnswer() {
        assertEquals(InstalledFrom.Apk, from("com.google.android.packageinstaller"))
        assertNull(from("dev.imranr.obtainium"))
    }
}
