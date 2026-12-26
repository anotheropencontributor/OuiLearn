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
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class KeepScreenOnTest {
    /** Going from one text to the next, both are on screen while they slide, and the first one leaves last. */
    @Test
    fun theNextPageKeepsTheScreenOnOnceTheLastOneHasGone() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var first by mutableStateOf(true)
        var second by mutableStateOf(false)
        lateinit var view: View
        activity.setContent {
            view = LocalView.current
            if (first) KeepScreenOn(true)
            if (second) KeepScreenOn(true)
        }
        settle()
        assertTrue(view.keepScreenOn)
        second = true
        settle()
        first = false
        settle()
        assertTrue(view.keepScreenOn)
        second = false
        settle()
        assertFalse(view.keepScreenOn)
    }

    /** A word looked up from another app opens a window of its own over the one that is waiting. */
    @Test
    fun eachWindowLetsItsOwnScreenGo() {
        val waiting = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        waiting.setContent { KeepScreenOn(true) }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var reading by mutableStateOf(true)
        lateinit var view: View
        activity.setContent {
            view = LocalView.current
            if (reading) KeepScreenOn(true)
        }
        settle()
        assertTrue(view.keepScreenOn)
        reading = false
        settle()
        assertFalse(view.keepScreenOn)
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
}
