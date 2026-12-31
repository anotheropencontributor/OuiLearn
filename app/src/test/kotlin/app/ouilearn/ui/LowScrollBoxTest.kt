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

package app.ouilearn.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.ScrollCueBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The keyboard, split screen, or a phone on its side can leave a page any height, down to nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi", application = Application::class)
class LowScrollBoxTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun aPageDrawsAtAnyHeight() {
        var high by mutableIntStateOf(60)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            MaterialTheme {
                val scroll = rememberScrollState()
                ScrollCueBox(scroll, Color.White, Modifier.height(high.dp)) {
                    Box(Modifier.verticalScroll(scroll)) { Box(Modifier.height(800.dp)) }
                }
            }
        }
        val view = activity.window.decorView
        for (height in 60 downTo 0) {
            high = height
            compose.waitForIdle()
            view.draw(Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)))
        }
    }

    /** A finger gets the fade and the arrow, and nothing at the page's edge. */
    @Test
    fun aPhoneHasNoScrollBar() {
        lateinit var scroll: ScrollState
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            MaterialTheme {
                scroll = rememberScrollState()
                ScrollCueBox(scroll, Color.White, Modifier.fillMaxSize().background(Color.White)) {
                    Box(Modifier.fillMaxSize().verticalScroll(scroll)) { Box(Modifier.height(3000.dp)) }
                }
            }
        }
        compose.waitForIdle()
        assertTrue(scroll.maxValue > 0)
        val view = activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        val page = activity.findViewById<View>(android.R.id.content)
        val top = IntArray(2).also(page::getLocationInWindow)[1]
        val edge = (picture.width - 24 until picture.width).flatMap { x -> (top until top + page.height).map { y -> picture.getPixel(x, y) } }
        assertEquals(setOf(android.graphics.Color.WHITE), edge.toSet())
    }
}
