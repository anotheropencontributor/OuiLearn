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

import java.io.IOException
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.transports.TransportBuilder
import org.freedesktop.dbus.exceptions.DBusExecutionException
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.junit.Assume.assumeFalse

/** The Flatpak's reading of desktop settings, against a portal of the test's own on a private bus. */
class SettingsPortalTest {
    private class Portal(private val values: Map<String, String>) : PortalSettings {
        override fun ReadOne(namespace: String, key: String): Variant<*> = Variant(value(namespace, key))

        override fun Read(namespace: String, key: String): Variant<*> = Variant(Variant(value(namespace, key)))

        private fun value(namespace: String, key: String) = values["$namespace $key"] ?: throw NotFound("Requested setting not found")

        override fun getObjectPath(): String = SettingsPortal.OBJECT_PATH
    }

    /** A portal from before version 2, which has only Read. */
    @DBusInterfaceName("org.freedesktop.portal.Settings")
    @Suppress("FunctionName")
    interface OldPortalSettings : DBusInterface {
        fun Read(namespace: String, key: String): Variant<*>
    }

    private class OldPortal(private val value: String) : OldPortalSettings {
        override fun Read(namespace: String, key: String): Variant<*> = Variant(Variant(value))

        override fun getObjectPath(): String = SettingsPortal.OBJECT_PATH
    }

    /** What the portal answers for a setting it doesn't have. */
    private class NotFound(message: String) : DBusExecutionException(message)

    private lateinit var daemon: EmbeddedDBusDaemon
    private lateinit var service: DBusConnection
    private lateinit var address: String

    @BeforeTest
    fun startBus() {
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val listen = TransportBuilder.createDynamicSession("UNIX", true)
        address = listen.replace(",listen=true", "")
        daemon = startTestBus(listen)
        service = connectToTestBus(address)
        service.requestBusName(SettingsPortal.BUS_NAME)
    }

    @AfterTest
    fun stopBus() {
        if (::service.isInitialized) service.close()
        if (::daemon.isInitialized) daemon.close()
    }

    @Test
    fun readsTheHostsSetting() {
        service.exportObject(SettingsPortal.OBJECT_PATH, Portal(mapOf("org.gnome.desktop.interface clock-format" to "12h")))
        SettingsPortal.connect(address).use {
            assertEquals("12h", it.setting("org.gnome.desktop.interface", "clock-format"))
            assertNull(it.setting("org.gnome.desktop.interface", "no-such-key"))
        }
    }

    /** Light and dark come as a number, and a change of them at once. */
    @Test
    fun hearsOfAChangedTheme() {
        val portal = object : PortalSettings {
            override fun ReadOne(namespace: String, key: String): Variant<*> = Variant(UInt32(1))

            override fun Read(namespace: String, key: String): Variant<*> = Variant(Variant(UInt32(1)))

            override fun getObjectPath(): String = SettingsPortal.OBJECT_PATH
        }
        service.exportObject(SettingsPortal.OBJECT_PATH, portal)
        val changes = Semaphore(0)
        fun change(namespace: String) = service.sendMessage(PortalSettings.SettingChanged(SettingsPortal.OBJECT_PATH, namespace, "color-scheme", Variant(UInt32(2))))
        SettingsPortal.connect(address) { changes.release() }.use {
            assertEquals("1", it.setting("org.freedesktop.appearance", "color-scheme"))
            change("org.kde.kdeglobals.WM")
            change("org.freedesktop.appearance")
            assertTrue(changes.tryAcquire(5, TimeUnit.SECONDS))
            assertFalse(changes.tryAcquire(300, TimeUnit.MILLISECONDS))
        }
    }

    @Test
    fun onlyALinuxDesktopIsAskedForItsTheme() {
        fun dark(answer: String?, os: String = "Linux", last: Boolean? = null) = SystemColors.dark(last, os) { _, _ -> answer }
        assertEquals(true, dark("1"))
        assertEquals(false, dark("0"))
        assertEquals(false, dark("2", last = true))
        assertNull(dark(null))
        assertNull(dark("1", os = "Windows 11"))
        assertEquals(true, SystemColors.dark(true, "Linux") { _, _ -> throw IOException("no bus") })
    }

    @Test
    fun anOlderPortalIsReadTheOldWay() {
        service.exportObject(SettingsPortal.OBJECT_PATH, OldPortal("24h"))
        SettingsPortal.connect(address).use {
            assertEquals("24h", it.setting("org.gnome.desktop.interface", "clock-format"))
        }
    }

    @Test
    fun noPortalIsAnErrorNotAMissingSetting() {
        SettingsPortal.connect(address).use {
            assertFailsWith<DBusExecutionException> { it.setting("org.gnome.desktop.interface", "clock-format") }
        }
    }
}
