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

import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.errors.UnknownMethod
import org.freedesktop.dbus.exceptions.DBusExecutionException
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.types.Variant

/** The desktop portal's settings, as far as OuiLearn uses them. */
@DBusInterfaceName("org.freedesktop.portal.Settings")
@Suppress("FunctionName")
interface PortalSettings : DBusInterface {
    fun ReadOne(namespace: String, key: String): Variant<*>

    /** The only way before version 2 of the portal; it wraps the value in one more variant. */
    fun Read(namespace: String, key: String): Variant<*>
}

/**
 * Desktop settings as an app in the Flatpak sees them. `gsettings` inside the sandbox reads only
 * the app's own settings, which hold the defaults, so the host's choices come through the portal.
 */
class SettingsPortal private constructor(private val connection: DBusConnection) : AutoCloseable {
    private val portal = connection.getRemoteObject(BUS_NAME, OBJECT_PATH, PortalSettings::class.java)

    /** The setting as text, `true` or `false` for a switch, or null when the portal doesn't have it. Throws when the portal can't be asked. */
    fun setting(namespace: String, key: String): String? {
        val value = try {
            try {
                portal.ReadOne(namespace, key)
            } catch (e: DBusExecutionException) {
                if (e is UnknownMethod) portal.Read(namespace, key) else throw e
            }
        } catch (e: DBusExecutionException) {
            // The portal's own error, org.freedesktop.portal.Error.NotFound, comes as the plain class.
            // The bus's errors, such as no portal running or no reply, come as subclasses: ask again later.
            if (e.javaClass == DBusExecutionException::class.java) return null
            throw e
        }
        var inner: Any? = value
        while (inner is Variant<*>) inner = inner.value
        return (inner as? String) ?: (inner as? Boolean)?.toString()
    }

    override fun close() {
        val _ = runCatching { connection.close() }
    }

    companion object {
        const val BUS_NAME = "org.freedesktop.portal.Desktop"
        const val OBJECT_PATH = "/org/freedesktop/portal/desktop"

        /** Connects to the session bus, or to [address] in tests; throws where there is none. */
        fun connect(address: String? = null): SettingsPortal {
            val builder = if (address != null) DBusConnectionBuilder.forAddress(address) else DBusConnectionBuilder.forSessionBus()
            return SettingsPortal(builder.withShared(false).build())
        }
    }
}
