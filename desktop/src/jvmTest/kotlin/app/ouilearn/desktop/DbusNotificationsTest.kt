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

package app.ouilearn.desktop

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.transports.TransportBuilder
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.junit.Assume.assumeFalse

/**
 * The Linux notifications against a notification service of the test's own on a private bus: what
 * OuiLearn sends, and that a click on its notification, and only on its own, opens the app.
 */
class DbusNotificationsTest {
    private class FakeService : FreedesktopNotifications {
        var nextId = 41L
        var actions: List<String> = emptyList()
        var hints: Map<String, Variant<*>> = emptyMap()
        var summary = ""
        var body = ""
        var replaced = -1L
        val closed = mutableListOf<Long>()
        var capabilities = listOf("actions", "body")

        override fun Notify(
            appName: String,
            replacesId: UInt32,
            appIcon: String,
            summary: String,
            body: String,
            actions: List<String>,
            hints: Map<String, Variant<*>>,
            expireTimeout: Int,
        ): UInt32 {
            this.summary = summary
            this.body = body
            replaced = replacesId.toLong()
            this.actions = actions
            this.hints = hints
            return UInt32(++nextId)
        }

        override fun CloseNotification(id: UInt32) {
            closed += id.toLong()
        }

        override fun GetCapabilities(): List<String> = capabilities

        override fun getObjectPath(): String = DbusNotifications.OBJECT_PATH
    }

    private lateinit var daemon: EmbeddedDBusDaemon
    private lateinit var service: DBusConnection
    private lateinit var address: String
    private val fake = FakeService()

    @BeforeTest
    fun startBus() {
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val listen = TransportBuilder.createDynamicSession("UNIX", true)
        address = listen.replace(",listen=true", "")
        daemon = startTestBus(listen)
        service = connectToTestBus(address)
        service.requestBusName(DbusNotifications.BUS_NAME)
        service.exportObject(DbusNotifications.OBJECT_PATH, fake)
    }

    @AfterTest
    fun stopBus() {
        if (::service.isInitialized) service.close()
        if (::daemon.isInitialized) daemon.close()
    }

    private fun click(id: Long, action: String = DbusNotifications.DEFAULT_ACTION) =
        service.sendMessage(FreedesktopNotifications.ActionInvoked(DbusNotifications.OBJECT_PATH, UInt32(id), action))

    @Test
    fun aClickOnItsNotificationOpensTheApp() {
        val opened = CountDownLatch(1)
        val notifications = assertNotNull(DbusNotifications.connect({ opened.countDown() }, address))
        notifications.use {
            assertTrue(it.show("Time for French", "12 cards are waiting", "Open OuiLearn"))
            assertEquals("Time for French", fake.summary)
            assertEquals(listOf("default", "Open OuiLearn"), fake.actions)
            assertEquals(Notifier.APP_ID, fake.hints["desktop-entry"]?.value)
            click(fake.nextId)
            assertTrue(opened.await(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun clicksOnOtherNotificationsAreIgnored() {
        val opened = CountDownLatch(1)
        DbusNotifications.connect({ opened.countDown() }, address)!!.use {
            it.show("Time for French", "", "Open OuiLearn")
            click(fake.nextId + 100)
            click(fake.nextId, action = "other")
            assertFalse(opened.await(1, TimeUnit.SECONDS))
        }
    }

    @Test
    fun aReminderTakesThePlaceOfTheLastOneAndGoesWithIt() {
        DbusNotifications.connect({}, address)!!.use {
            it.clearReminder()
            it.show("Time for French", "", "Open OuiLearn", reminder = true)
            assertEquals(0L, fake.replaced)
            val first = fake.nextId
            it.show("OuiLearn", "Backup saved", "Open OuiLearn")
            assertEquals(0L, fake.replaced)
            assertEquals(emptyList(), fake.closed)
            it.show("Time for French", "", "Open OuiLearn", reminder = true)
            // Plasma shows a replacement only in the list of past ones, so it is a new one.
            assertEquals(0L, fake.replaced)
            assertEquals(listOf(first), fake.closed)
            it.clearReminder()
            it.clearReminder()
            assertEquals(listOf(first, fake.nextId), fake.closed)
        }
    }

    @Test
    fun aServiceThatReadsMarkupGetsItsSignsWritten() {
        val text = "Mum & me <3"
        DbusNotifications.connect({}, address)!!.use {
            it.show("OuiLearn", text, "Open OuiLearn")
            assertEquals(text, fake.body)
        }
        fake.capabilities = listOf("body", "body-markup")
        DbusNotifications.connect({}, address)!!.use {
            it.show("OuiLearn", text, "Open OuiLearn")
            assertEquals("Mum &amp; me &lt;3", fake.body)
        }
    }

    @Test
    fun noBusMeansTheCommandIsUsed() {
        assertEquals(null, DbusNotifications.connect({}, "unix:path=/nonexistent/ouilearn-bus"))
    }
}
