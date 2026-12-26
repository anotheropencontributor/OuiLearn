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

import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicLong
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.Struct
import org.freedesktop.dbus.Tuple
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.annotations.Position
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.DBusSigHandler
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant

/** The desktop's tray host, which items register with: Plasma, or GNOME's AppIndicator extension. */
@DBusInterfaceName("org.kde.StatusNotifierWatcher")
@Suppress("FunctionName")
interface StatusNotifierWatcher : DBusInterface {
    fun RegisterStatusNotifierItem(service: String)
}

/** A tray icon, as the StatusNotifierItem specification describes it. Its properties are read through [Properties]. */
@DBusInterfaceName("org.kde.StatusNotifierItem")
@Suppress("FunctionName")
interface StatusNotifierItem : DBusInterface {
    fun Activate(x: Int, y: Int)

    fun SecondaryActivate(x: Int, y: Int)

    fun ContextMenu(x: Int, y: Int)

    fun Scroll(delta: Int, orientation: String)
}

/** The tray icon's menu, in the protocol the tray hosts read menus with. */
@DBusInterfaceName("com.canonical.dbusmenu")
@Suppress("FunctionName")
interface DbusMenu : DBusInterface {
    fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>): MenuLayout<UInt32, MenuItem>

    fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuItemProperties>

    fun GetProperty(id: Int, name: String): Variant<*>

    fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32)

    fun EventGroup(events: List<MenuEvent>): List<Int>

    fun AboutToShow(id: Int): Boolean

    fun AboutToShowGroup(ids: List<Int>): MenuUpdates<List<Int>, List<Int>>

    /** Tells the host to read the menu again, after its words changed. */
    class LayoutUpdated(path: String, val revision: UInt32, val parent: Int) : DBusSignal(path, revision, parent)
}

/** An icon at one size: ARGB, one byte each, in network byte order. */
class Pixmap(
    @field:Position(0) @JvmField val width: Int,
    @field:Position(1) @JvmField val height: Int,
    @field:Position(2) @JvmField val data: ByteArray,
) : Struct()

class ToolTip(
    @field:Position(0) @JvmField val iconName: String,
    @field:Position(1) @JvmField val icon: List<Pixmap>,
    @field:Position(2) @JvmField val title: String,
    @field:Position(3) @JvmField val text: String,
) : Struct()

/** One menu entry and the entries under it, which are variants of the same shape. */
class MenuItem(
    @field:Position(0) @JvmField val id: Int,
    @field:Position(1) @JvmField val properties: Map<String, @JvmSuppressWildcards Variant<*>>,
    @field:Position(2) @JvmField val children: List<@JvmSuppressWildcards Variant<*>>,
) : Struct()

/** Generic like [MenuUpdates]: dbus-java reads a reply tuple's D-Bus types from its type arguments. */
class MenuLayout<A, B>(
    @field:Position(0) @JvmField val revision: A,
    @field:Position(1) @JvmField val layout: B,
) : Tuple()

class MenuItemProperties(
    @field:Position(0) @JvmField val id: Int,
    @field:Position(1) @JvmField val properties: Map<String, @JvmSuppressWildcards Variant<*>>,
) : Struct()

class MenuEvent(
    @field:Position(0) @JvmField val id: Int,
    @field:Position(1) @JvmField val eventId: String,
    @field:Position(2) @JvmField val data: Variant<*>,
    @field:Position(3) @JvmField val timestamp: UInt32,
) : Struct()

class MenuUpdates<A, B>(
    @field:Position(0) @JvmField val updatesNeeded: A,
    @field:Position(1) @JvmField val idErrors: B,
) : Tuple()

/** A menu entry: words and what a click does, or a separator where [label] is null. */
class TrayEntry(val label: String?, val onClick: () -> Unit = {})

/**
 * OuiLearn's tray icon on Linux, offered over D-Bus as a StatusNotifierItem. Java's own tray icon
 * uses the older XEmbed protocol, which Plasma shows through a translator: there the icon loses its
 * transparency and clicks often don't arrive, on Wayland above all. Plasma reads this one directly,
 * and so does GNOME with the AppIndicator extension. A click on the icon calls [onActivate]; the
 * menu comes from [setMenu].
 */
class StatusNotifierTray private constructor(
    private val connection: DBusConnection,
    private val icons: List<Pixmap>,
    private val onActivate: () -> Unit,
) : AutoCloseable {
    @Volatile
    private var entries: List<TrayEntry> = emptyList()
    private val revision = AtomicLong(1)

    private val item = object : StatusNotifierItem, Properties {
        override fun Activate(x: Int, y: Int) = onActivate()

        override fun SecondaryActivate(x: Int, y: Int) = onActivate()

        override fun ContextMenu(x: Int, y: Int) {}

        override fun Scroll(delta: Int, orientation: String) {}

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A =
            itemProperties()[propertyName] as A ?: throw IllegalArgumentException(propertyName)

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> = itemProperties()

        override fun getObjectPath() = ITEM_PATH
    }

    private val menu = object : DbusMenu, Properties {
        override fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>) =
            MenuLayout<UInt32, MenuItem>(UInt32(revision.get()), if (parentId == 0) root() else child(parentId) ?: root())

        override fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuItemProperties> {
            val wanted = ids.ifEmpty { listOf(0) + entries.indices.map { it + 1 } }
            return wanted.mapNotNull { id -> properties(id)?.let { MenuItemProperties(id, it) } }
        }

        override fun GetProperty(id: Int, name: String): Variant<*> =
            properties(id)?.get(name) ?: throw IllegalArgumentException(name)

        override fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32) {
            if (eventId == "clicked") entries.getOrNull(id - 1)?.onClick?.invoke()
        }

        override fun EventGroup(events: List<MenuEvent>): List<Int> {
            events.forEach { Event(it.id, it.eventId, it.data, it.timestamp) }
            return events.map { it.id }.filter { entries.getOrNull(it - 1) == null }
        }

        override fun AboutToShow(id: Int) = false

        override fun AboutToShowGroup(ids: List<Int>) = MenuUpdates<List<Int>, List<Int>>(emptyList(), emptyList())

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A =
            menuProperties()[propertyName] as A ?: throw IllegalArgumentException(propertyName)

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> = menuProperties()

        override fun getObjectPath() = MENU_PATH
    }

    private val watcherRestarted = DBusSigHandler<DBus.NameOwnerChanged> { signal ->
        if (signal.name == WATCHER && signal.newOwner.isNotEmpty()) {
            val _ = runCatching { register() }
        }
    }

    init {
        connection.exportObject(ITEM_PATH, item)
        connection.exportObject(MENU_PATH, menu)
        connection.addSigHandler(DBus.NameOwnerChanged::class.java, watcherRestarted)
        register()
    }

    /** Registers under the connection's own name, which needs no permission to own a bus name (in the Flatpak, for one). */
    private fun register() {
        connection.getRemoteObject(WATCHER, WATCHER_PATH, StatusNotifierWatcher::class.java)
            .RegisterStatusNotifierItem(connection.uniqueName)
    }

    /** Replaces the menu, for a new interface language, and tells the host. */
    fun setMenu(items: List<TrayEntry>) {
        entries = items
        val next = revision.incrementAndGet()
        val _ = runCatching { connection.sendMessage(DbusMenu.LayoutUpdated(MENU_PATH, UInt32(next), 0)) }
    }

    private fun itemProperties(): Map<String, Variant<*>> = mapOf(
        "Category" to Variant("ApplicationStatus"),
        "Id" to Variant("ouilearn"),
        "Title" to Variant("OuiLearn"),
        "Status" to Variant("Active"),
        "IconName" to Variant(""),
        "IconPixmap" to Variant(icons, PIXMAPS),
        "OverlayIconName" to Variant(""),
        "OverlayIconPixmap" to Variant(emptyList<Pixmap>(), PIXMAPS),
        "AttentionIconName" to Variant(""),
        "AttentionIconPixmap" to Variant(emptyList<Pixmap>(), PIXMAPS),
        "AttentionMovieName" to Variant(""),
        "ToolTip" to Variant(ToolTip("", emptyList(), "OuiLearn", ""), "(sa(iiay)ss)"),
        "ItemIsMenu" to Variant(false),
        "Menu" to Variant(DBusPath(MENU_PATH)),
    )

    private fun menuProperties(): Map<String, Variant<*>> = mapOf(
        "Version" to Variant(UInt32(3)),
        "TextDirection" to Variant("ltr"),
        "Status" to Variant("normal"),
        "IconThemePath" to Variant(emptyList<String>(), "as"),
    )

    private fun properties(id: Int): Map<String, Variant<*>>? {
        if (id == 0) return mapOf("children-display" to Variant("submenu"))
        val entry = entries.getOrNull(id - 1) ?: return null
        return if (entry.label == null) {
            mapOf("type" to Variant("separator"))
        } else {
            mapOf("label" to Variant(entry.label), "enabled" to Variant(true), "visible" to Variant(true))
        }
    }

    private fun child(id: Int) = properties(id)?.let { MenuItem(id, it, emptyList()) }

    private fun root() = MenuItem(0, properties(0)!!, entries.indices.map { Variant(child(it + 1)!!, LAYOUT) })

    override fun close() {
        val _ = runCatching { connection.close() }
    }

    companion object {
        const val WATCHER = "org.kde.StatusNotifierWatcher"
        const val WATCHER_PATH = "/StatusNotifierWatcher"
        const val ITEM_PATH = "/StatusNotifierItem"
        const val MENU_PATH = "/MenuBar"
        private const val PIXMAPS = "a(iiay)"
        private const val LAYOUT = "(ia{sv}av)"
        private const val PANEL_WAIT_S = 10

        /**
         * Shows the icon, from [images] at the sizes the host may want; null where no tray host is
         * running, or there is no session bus, and Java's own tray icon is used instead. While a desktop
         * starts, the service that knows the icons can be there some seconds before the panel, so this
         * waits for the panel a while: call it off the window's thread. [address] is for tests.
         */
        fun show(images: List<BufferedImage>, onActivate: () -> Unit, address: String? = null): StatusNotifierTray? {
            var connection: DBusConnection? = null
            return try {
                connection = connect(address)
                if (!watcherRuns(connection) || (0..PANEL_WAIT_S).none { second -> if (second > 0) Thread.sleep(1_000); panelShows(connection) }) {
                    connection.close()
                    return null
                }
                StatusNotifierTray(connection, images.map(::pixmap), onActivate)
            } catch (_: Exception) {
                val _ = runCatching { connection?.close() }
                null
            } catch (_: LinkageError) {
                val _ = runCatching { connection?.close() }
                null
            }
        }

        /**
         * Whether a tray host is running that [show] could offer the icon to. Java can't tell: it looks
         * for a tray of the older kind, which Sway or LXQt may not have, and sees none on GNOME in the
         * Flatpak, whatever extensions are on.
         */
        fun hostRuns(address: String? = null): Boolean = try {
            connect(address).use { watcherRuns(it) && panelShows(it) }
        } catch (_: Exception) {
            false
        } catch (_: LinkageError) {
            false
        }

        private fun connect(address: String?): DBusConnection {
            val builder = if (address != null) DBusConnectionBuilder.forAddress(address) else DBusConnectionBuilder.forSessionBus()
            return builder.withShared(false).build()
        }

        private fun watcherRuns(connection: DBusConnection): Boolean =
            connection.getRemoteObject("org.freedesktop.DBus", "/org/freedesktop/DBus", DBus::class.java).NameHasOwner(WATCHER)

        /** Whether the watcher has a panel that shows the icons. One that doesn't say counts as having one. */
        private fun panelShows(connection: DBusConnection): Boolean {
            val shows = runCatching {
                connection.getRemoteObject(WATCHER, WATCHER_PATH, Properties::class.java).Get<Any>(WATCHER, "IsStatusNotifierHostRegistered")
            }.getOrNull()
            return (if (shows is Variant<*>) shows.value else shows) != false
        }

        /** [image] as the host reads it: ARGB bytes, most significant first, with the transparency kept. */
        fun pixmap(image: BufferedImage): Pixmap {
            val data = ByteArray(image.width * image.height * 4)
            var i = 0
            for (y in 0 until image.height) {
                for (x in 0 until image.width) {
                    val argb = image.getRGB(x, y)
                    data[i++] = (argb ushr 24).toByte()
                    data[i++] = (argb ushr 16).toByte()
                    data[i++] = (argb ushr 8).toByte()
                    data[i++] = argb.toByte()
                }
            }
            return Pixmap(image.width, image.height, data)
        }
    }
}
