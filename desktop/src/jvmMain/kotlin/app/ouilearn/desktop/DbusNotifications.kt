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

import java.util.concurrent.ConcurrentHashMap
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.DBusSigHandler
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant

/** The freedesktop.org notification service, as far as OuiLearn uses it. */
@DBusInterfaceName("org.freedesktop.Notifications")
@Suppress("FunctionName")
interface FreedesktopNotifications : DBusInterface {
    fun Notify(
        appName: String,
        replacesId: UInt32,
        appIcon: String,
        summary: String,
        body: String,
        actions: List<String>,
        hints: Map<String, @JvmSuppressWildcards Variant<*>>,
        expireTimeout: Int,
    ): UInt32

    fun CloseNotification(id: UInt32)

    fun GetCapabilities(): List<String>

    /** Sent when a notification, or one of its buttons, is clicked; a click on its body is the "default" action. */
    class ActionInvoked(path: String, val id: UInt32, val actionKey: String) : DBusSignal(path, id, actionKey)

    class NotificationClosed(path: String, val id: UInt32, val reason: UInt32) : DBusSignal(path, id, reason)
}

/**
 * Desktop notifications on Linux over the session bus, on one connection kept open while OuiLearn
 * runs, so a click on a notification reaches it: the notification service tells the program that
 * sent it, and only while that program is still connected. KDE, GNOME and the Flatpak's portal all
 * offer this service.
 */
class DbusNotifications private constructor(
    private val connection: DBusConnection,
    private val onClick: () -> Unit,
) : AutoCloseable {
    private val server = connection.getRemoteObject(BUS_NAME, OBJECT_PATH, FreedesktopNotifications::class.java)
    private val shown = ConcurrentHashMap.newKeySet<Long>()
    private val clicked = DBusSigHandler<FreedesktopNotifications.ActionInvoked> { signal ->
        if (signal.actionKey == DEFAULT_ACTION && shown.remove(signal.id.toLong())) onClick()
    }
    private val closed = DBusSigHandler<FreedesktopNotifications.NotificationClosed> { signal -> shown.remove(signal.id.toLong()) }

    init {
        connection.addSigHandler(FreedesktopNotifications.ActionInvoked::class.java, clicked)
        connection.addSigHandler(FreedesktopNotifications.NotificationClosed::class.java, closed)
    }

    /**
     * Shows a notification that opens OuiLearn when clicked; [openLabel] names that action where a
     * desktop shows it as a button. False when the service didn't take it.
     *
     * A [reminder] closes the one before it and comes as a new one. Handed over as its replacement, it would
     * only change the old one's text on Plasma, in the list of past notifications, and nothing would pop up.
     */
    @Synchronized
    fun show(title: String, text: String, openLabel: String, reminder: Boolean = false): Boolean = try {
        if (reminder) clearReminder()
        val (icon, entry) = Notifier.linuxNames()
        val id = server.Notify(
            "OuiLearn",
            UInt32(0),
            icon,
            title,
            if (marksUp) escaped(text) else text,
            listOf(DEFAULT_ACTION, openLabel),
            mapOf("desktop-entry" to Variant(entry)),
            -1,
        )
        if (reminder) lastReminder = id.toLong()
        shown += id.toLong()
        true
    } catch (_: Exception) {
        false
    }

    /** Closes the last reminder, which would otherwise stay in the desktop's list after the learner has studied. */
    @Synchronized
    fun clearReminder() {
        if (lastReminder == 0L) return
        val _ = runCatching { server.CloseNotification(UInt32(lastReminder)) }
        lastReminder = 0
    }

    private var lastReminder = 0L

    /** Whether the service reads a text as markup, where an « & » or a « < » in a name would end it. */
    private val marksUp by lazy { runCatching { "body-markup" in server.GetCapabilities() }.getOrDefault(false) }

    override fun close() {
        val _ = runCatching { connection.close() }
    }

    companion object {
        const val BUS_NAME = "org.freedesktop.Notifications"
        const val OBJECT_PATH = "/org/freedesktop/Notifications"
        const val DEFAULT_ACTION = "default"

        fun escaped(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        /**
         * Connects to the session bus, or to [address] in tests; null where there is none or it
         * can't be reached (an abstract socket, for one), and the one-off command is used instead.
         */
        fun connect(onClick: () -> Unit, address: String? = null): DbusNotifications? = try {
            val builder = if (address != null) DBusConnectionBuilder.forAddress(address) else DBusConnectionBuilder.forSessionBus()
            DbusNotifications(builder.withShared(false).build(), onClick)
        } catch (_: Exception) {
            null
        } catch (_: LinkageError) {
            null
        }
    }
}
