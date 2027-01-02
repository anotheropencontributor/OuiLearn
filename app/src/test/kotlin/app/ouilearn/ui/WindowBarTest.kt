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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.UnsavedNotice
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.unsaved_body
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On a tablet's desktop a window has a bar with its buttons over the top of the page, and no status bar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 36], application = Application::class, qualifiers = "en-rGB-w840dp-h600dp-mdpi")
class WindowBarTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun theNoticeStandsUnderTheWindowsBarAndThePageUnderTheNotice() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.enableEdgeToEdge()
        activity.setContent {
            OuiLearnTheme(Settings(animations = false)) {
                UnsavedNotice(unsaved = true, retry = { false }) {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) { Text(PAGE) }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.captionBar(), Insets.of(0, BAR, 0, 0)).build()
            ViewCompat.dispatchApplyWindowInsets(activity.window.decorView, insets)
        }
        val notice = compose.onNode(hasText(runBlocking { getString(Res.string.unsaved_body) })).getUnclippedBoundsInRoot()
        assertTrue("$notice", notice.top >= BAR.dp)
        // The notice has taken the bar's room, so the page doesn't leave it a second time.
        val button = compose.onNode(hasText(runBlocking { getString(Res.string.unsaved_retry) })).getUnclippedBoundsInRoot()
        val page = compose.onNode(hasText(PAGE)).getUnclippedBoundsInRoot()
        assertTrue("$button $page", page.top >= button.bottom && page.top < button.bottom + BAR.dp)
    }

    private companion object {
        const val PAGE = "The page"
        const val BAR = 42
    }
}
