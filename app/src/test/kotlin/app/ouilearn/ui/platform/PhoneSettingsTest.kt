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

package app.ouilearn.ui.platform

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Looper
import android.provider.Settings.Global
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.OuiLearnTheme
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the phone's own settings and its home screen get from the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PhoneSettingsTest {
    private val context = RuntimeEnvironment.getApplication()
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    private fun show(content: @Composable () -> Unit) {
        activity.setContent(content = content)
        settle()
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

    /** What [size] comes to with the app's text [scale], on a phone whose own text size is [phone]. */
    private fun sizes(phone: Float, scale: Float): (TextUnit) -> Float {
        lateinit var density: Density
        show {
            CompositionLocalProvider(LocalDensity provides Density(2f, phone)) {
                OuiLearnTheme(Settings(uiTextScale = scale)) { density = LocalDensity.current }
            }
        }
        return { size -> with(density) { size.toPx() } }
    }

    @Test
    fun theAppsTextSizeCountsAsMuchForAHeadingAsForAText() {
        val phone = Density(2f, 2f)
        val app = sizes(phone = 2f, scale = 1.2f)
        for (size in listOf(12.sp, 16.sp, 34.sp)) assertEquals(with(phone) { size.toPx() } * 1.2f, app(size), 0.01f)
    }

    @Test
    fun removeAnimationsCountsAtOnce() {
        var animations = false
        show { OuiLearnTheme(Settings()) { animations = LocalAnimations.current } }
        assertTrue(animations)
        Global.putFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 0f)
        context.contentResolver.notifyChange(Global.getUriFor(Global.ANIMATOR_DURATION_SCALE), null)
        settle()
        assertFalse(animations)
    }

    @Test
    fun aRoutineIsNotSharedWithTheAppItself() {
        var share: ShareText? = null
        show { share = rememberShareText() }
        assertTrue(checkNotNull(share)("Bonjour"))
        val chooser = shadowOf(activity).nextStartedActivity
        val left = chooser.getParcelableArrayExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ComponentName::class.java)
        assertEquals(listOf("app.ouilearn.OuiLearnActivity"), left?.map { it.className })
    }

    @Test
    fun theShortcutsFillTheShapeOfTheHomeScreensIcons() {
        for (icon in listOf(R.drawable.ic_shortcut_study, R.drawable.ic_shortcut_lookup, R.drawable.ic_shortcut_gender)) {
            assertTrue(context.getDrawable(icon) is AdaptiveIconDrawable)
        }
    }
}
