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

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ComponentInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.LocaleList
import app.ouilearn.data.isBeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The manifest Android gets is ours merged with every library's, so a library can add a permission
 * or an open door that AndroidManifest.xml never shows. These tests read the merged one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ManifestTest {
    private val context = RuntimeEnvironment.getApplication()

    private val info = context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or
            PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS or PackageManager.MATCH_DISABLED_COMPONENTS,
    )

    /** PRIVACY.md lists these. A new one, from the app or a library, has to be added there too. */
    @Test
    fun permissionsAreTheOnesThePrivacyPolicyLists() {
        val expected = setOf(
            Manifest.permission.POST_NOTIFICATIONS,
            // From WorkManager, which runs reminders and daily backups.
            Manifest.permission.RECEIVE_BOOT_COMPLETED,
            Manifest.permission.WAKE_LOCK,
            Manifest.permission.FOREGROUND_SERVICE,
            Manifest.permission.ACCESS_NETWORK_STATE,
            // From AndroidX, so that only the app itself can send its internal broadcasts.
            "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        assertEquals(expected, info.requestedPermissions.orEmpty().toSet())
    }

    /** A list of words often comes from a spreadsheet, and older versions of Android have another name for its type. */
    @Test
    fun textAndTablesCanBeShared() {
        for (type in listOf("text/plain", "text/csv", "text/comma-separated-values", "text/tab-separated-values")) {
            assertEquals(type, 1, context.packageManager.queryIntentActivities(Intent(Intent.ACTION_SEND).setType(type).setPackage(context.packageName), 0).size)
        }
    }

    /**
     * Android keeps each app's data under its ID. A beta has another one, so it installs beside the
     * normal app and can't open or replace the progress there. Every other version has the ID that
     * the installed copies have, or it wouldn't update them. The debug build adds its own suffix.
     */
    @Test
    fun onlyABetaIsAnotherApp() {
        val beta = isBeta(info.versionName.orEmpty())
        val id = "io.github.anotheropencontributor.ouilearn" + if (beta) ".beta" else ""
        assertEquals("$id.debug", context.packageName)
        assertEquals(if (beta) "OuiLearn beta" else "OuiLearn", context.applicationInfo.loadLabel(context.packageManager).toString())
        // Two apps can't install side by side if they offer a provider under the same name.
        assertEquals(emptyList<String>(), info.providers.orEmpty().map { it.authority }.filterNot { it.startsWith("$id.debug.") })
    }

    @Test
    fun noInternetPermission() {
        assertFalse(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
    }

    /** Other apps can start only these; a library's open component must ask for a permission only the system holds. */
    @Test
    fun onlyTheAppsOwnDoorsAreOpen() {
        val ours = setOf(
            "app.ouilearn.OuiLearnActivity",
            "app.ouilearn.MainActivity",
            "app.ouilearn.IconOriginal",
            "app.ouilearn.IconWallpaper",
            "app.ouilearn.widget.TodayWidgetReceiver",
            // Compose's preview activity, which only debug builds have.
            "androidx.compose.ui.tooling.PreviewActivity",
        )
        val components: List<ComponentInfo> =
            info.activities.orEmpty().toList() + info.receivers.orEmpty() + info.services.orEmpty() + info.providers.orEmpty()
        val open = components.filter { it.exported && it.name !in ours && permission(it) == null }.map { it.name }
        assertEquals(emptyList<String>(), open)
    }

    /**
     * Android starts the activity again, over a black window, for any change it doesn't say it handles.
     * The first time an app gets a language of its own, the change isn't only the language: Android
     * also clears the flag it sets on every screen larger than the first phones had.
     */
    @Test
    fun theFirstChangeOfLanguageDoesNotStartTheScreenAgain() {
        val before = Configuration(context.resources.configuration)
        before.setLocales(LocaleList.forLanguageTags("en-CA"))
        before.screenLayout = before.screenLayout or COMPAT_NEEDED
        val picked = Configuration().apply { setLocales(LocaleList.forLanguageTags("fr,en-CA")) }
        val after = Configuration(before).apply { updateFrom(picked) }
        val changes = before.diff(after)
        assertNotEquals("the case this test is about", 0, changes and ActivityInfo.CONFIG_SCREEN_LAYOUT)
        val handled = info.activities.orEmpty().single { it.name == "app.ouilearn.OuiLearnActivity" }.configChanges
        assertEquals("changes the activity doesn't handle", 0, changes and handled.inv())
    }

    /**
     * Android keeps the icon a learner picked, and the place of the app on the home screen, by these names.
     * If one goes, an update takes the app off the home screen or brings back the default icon.
     */
    @Test
    fun homeScreenIconsKeepTheirNames() {
        val icons = info.activities.orEmpty().filter { it.targetActivity != null }.associate { it.name to (it.enabled to it.iconResource) }
        val expected = mapOf(
            "app.ouilearn.MainActivity" to (true to R.mipmap.ic_launcher),
            "app.ouilearn.IconOriginal" to (false to R.mipmap.ic_launcher_original),
            "app.ouilearn.IconWallpaper" to (false to R.mipmap.ic_launcher_wallpaper),
        )
        assertEquals(expected, icons)
    }

    private fun permission(component: ComponentInfo): String? = when (component) {
        is ActivityInfo -> component.permission
        is android.content.pm.ServiceInfo -> component.permission
        is android.content.pm.ProviderInfo -> component.readPermission ?: component.writePermission
        else -> null
    }

    private companion object {
        /** Configuration.SCREENLAYOUT_COMPAT_NEEDED, which Android doesn't publish. */
        const val COMPAT_NEEDED = 0x10000000
    }

    /** A page is drawn anew at another size without starting over. */
    @Test
    fun aTurnedOrFoldedDeviceKeepsTheActivity() {
        val main = info.activities.orEmpty().single { it.name == "app.ouilearn.OuiLearnActivity" }
        val size = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT
        assertEquals(size, main.configChanges and size)
    }

    /** Nor does it start over when a keyboard, a mouse, or another screen is attached, which Android 17 leaves alone by itself. */
    @Test
    fun aKeyboardOrAnotherScreenKeepsTheActivity() {
        val main = info.activities.orEmpty().single { it.name == "app.ouilearn.OuiLearnActivity" }
        val devices = ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN or ActivityInfo.CONFIG_NAVIGATION or
            ActivityInfo.CONFIG_TOUCHSCREEN or ActivityInfo.CONFIG_COLOR_MODE or ActivityInfo.CONFIG_DENSITY
        assertEquals(devices, main.configChanges and devices)
    }

    /**
     * On a phone, Android 12 and later keep an app out of a split screen when the least height it names is
     * over 30% of the screen's, or the least width over half of it. No phone is tall enough for a useful one.
     */
    @Test
    fun noLeastSizeKeepsTheAppOutOfASplitScreen() {
        val main = info.activities.orEmpty().single { it.name == "app.ouilearn.OuiLearnActivity" }
        assertTrue((main.windowLayout?.minHeight ?: 0) <= 0 && (main.windowLayout?.minWidth ?: 0) <= 0)
    }
}
