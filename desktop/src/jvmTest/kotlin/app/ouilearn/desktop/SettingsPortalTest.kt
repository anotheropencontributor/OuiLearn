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

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.transports.TransportBuilder
import org.freedesktop.dbus.exceptions.DBusExecutionException
import org.freedesktop.dbus.interfaces.DBusInterface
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

    /** What the portal answers for a setting it doesn't have, by its D-Bus error name. */
    private class NotFound(message: String) : DBusExecutionException(message) {
        init {
            type = "org.freedesktop.portal.Error.NotFound"
        }
    }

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
            assertEquals("12h", it.string("org.gnome.desktop.interface", "clock-format"))
            assertNull(it.string("org.gnome.desktop.interface", "no-such-key"))
        }
    }

    @Test
    fun anOlderPortalIsReadTheOldWay() {
        service.exportObject(SettingsPortal.OBJECT_PATH, OldPortal("24h"))
        SettingsPortal.connect(address).use {
            assertEquals("24h", it.string("org.gnome.desktop.interface", "clock-format"))
        }
    }

    @Test
    fun noPortalIsAnErrorNotAMissingSetting() {
        SettingsPortal.connect(address).use {
            assertFailsWith<DBusExecutionException> { it.string("org.gnome.desktop.interface", "clock-format") }
        }
    }
}
