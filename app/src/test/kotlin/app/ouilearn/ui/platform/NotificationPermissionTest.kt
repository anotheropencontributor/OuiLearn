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

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

/** Turning on a reminder that Android wouldn't show says so, on every version. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 36], application = Application::class)
class NotificationPermissionTest {
    private val app = RuntimeEnvironment.getApplication()
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val answers = mutableListOf<Boolean>()

    private fun permission(): NotificationPermission {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        lateinit var permission: NotificationPermission
        activity.setContent { permission = rememberNotificationPermission { answers += it } }
        shadowOf(Looper.getMainLooper()).idle()
        return permission
    }

    private fun channel(importance: Int) = notifications.createNotificationChannel(NotificationChannel("reminders", "Reminders", importance))

    @Test
    fun allowed() {
        channel(NotificationManager.IMPORTANCE_DEFAULT)
        assertFalse(permission().needsAsking())
    }

    @Test
    fun turnedOffForTheApp() {
        channel(NotificationManager.IMPORTANCE_DEFAULT)
        shadowOf(notifications).setNotificationsEnabled(false)
        val permission = permission()
        assertTrue(permission.needsAsking())
        permission.ask()
        assertEquals(listOf(false), answers)
    }

    @Test
    fun turnedOffForTheRemindersAlone() {
        channel(NotificationManager.IMPORTANCE_NONE)
        val permission = permission()
        assertTrue(permission.needsAsking())
        permission.ask()
        assertEquals(listOf(false), answers)
    }

    /** A restored backup brings its reminders to a phone that was never asked. */
    @Test
    @Config(sdk = [36])
    fun aNewPhoneIsAskedOnce() {
        val permission = permission()
        assertFalse("allowed", permission.neverAsked())
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(permission.neverAsked())
        permission.ask()
        assertFalse(permission.neverAsked())
    }
}
