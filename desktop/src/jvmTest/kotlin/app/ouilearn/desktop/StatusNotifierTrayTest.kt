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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.transports.TransportBuilder
import org.freedesktop.dbus.interfaces.DBusSigHandler
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.junit.Assume.assumeFalse

/**
 * The Linux tray icon against a tray host of the test's own on a private bus, read the way Plasma
 * reads it: the icon keeps its transparency, a click opens the app, and the menu works and changes
 * language.
 */
class StatusNotifierTrayTest {
    private class FakeWatcher : StatusNotifierWatcher {
        val registered = LinkedBlockingQueue<String>()

        override fun RegisterStatusNotifierItem(service: String) {
            registered += service
        }

        override fun getObjectPath() = StatusNotifierTray.WATCHER_PATH
    }

    private lateinit var daemon: EmbeddedDBusDaemon
    private lateinit var host: DBusConnection
    private lateinit var address: String
    private val watcher = FakeWatcher()

    @BeforeTest
    fun startBus() {
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val listen = TransportBuilder.createDynamicSession("UNIX", true)
        address = listen.replace(",listen=true", "")
        daemon = startTestBus(listen)
        host = connectToTestBus(address)
        host.requestBusName(StatusNotifierTray.WATCHER)
        host.exportObject(StatusNotifierTray.WATCHER_PATH, watcher)
    }

    @AfterTest
    fun stopBus() {
        if (::host.isInitialized) host.close()
        if (::daemon.isInitialized) daemon.close()
    }

    /** A 32 px icon with a clear corner and an opaque middle. */
    private fun icon() = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).apply { setRGB(16, 16, 0xFF2FA55A.toInt()) }

    private fun show(onActivate: () -> Unit = {}): Pair<StatusNotifierTray, String> {
        val tray = assertNotNull(StatusNotifierTray.show(listOf(icon()), onActivate, address))
        val service = assertNotNull(watcher.registered.poll(5, TimeUnit.SECONDS))
        return tray to service
    }

    @Test
    fun theIconKeepsItsTransparency() {
        val (tray, service) = show()
        tray.use {
            val item = host.getRemoteObject(service, StatusNotifierTray.ITEM_PATH, Properties::class.java)
            val all = item.GetAll("org.kde.StatusNotifierItem")
            assertEquals("OuiLearn", all["Title"]?.value)
            assertEquals(StatusNotifierTray.MENU_PATH, (all["Menu"]?.value as DBusPath).path)
            val variant = assertNotNull(all["IconPixmap"])
            assertEquals("a(iiay)", variant.sig)
            val pixmaps = variant.value as List<*>
            val first = pixmaps.single() as Array<*>
            assertEquals(32, first[0])
            val data = (first[2] as List<*>).map { it as Byte }
            assertEquals(0, data[0].toInt(), "a corner is clear")
            val middle = (16 * 32 + 16) * 4
            assertEquals(listOf(0xFF, 0x2F, 0xA5, 0x5A), (0..3).map { data[middle + it].toInt() and 0xFF })
            val title: Any? = item.Get<Any?>("org.kde.StatusNotifierItem", "Title")
            assertEquals("OuiLearn", (title as? Variant<*>)?.value ?: title)
        }
    }

    /** As a desktop starts: first the service that knows the icons, then the panel that shows them. */
    @Test
    fun theIconWaitsForAPanelThatIsStillStarting() {
        val panel = AtomicBoolean(false)
        val late = object : StatusNotifierWatcher, Properties {
            override fun RegisterStatusNotifierItem(service: String) = watcher.RegisterStatusNotifierItem(service)

            @Suppress("UNCHECKED_CAST")
            override fun <A : Any?> Get(interfaceName: String, propertyName: String): A = panel.get() as A

            override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) = Unit

            override fun GetAll(interfaceName: String): Map<String, Variant<*>> = emptyMap()

            override fun getObjectPath() = StatusNotifierTray.WATCHER_PATH
        }
        host.unExportObject(StatusNotifierTray.WATCHER_PATH)
        host.exportObject(StatusNotifierTray.WATCHER_PATH, late)
        assertFalse(StatusNotifierTray.hostRuns(address))
        thread { Thread.sleep(500); panel.set(true) }
        show().first.close()
        assertTrue(StatusNotifierTray.hostRuns(address))
    }

    @Test
    fun aClickOnTheIconOpensTheApp() {
        val opened = CountDownLatch(1)
        val (tray, service) = show { opened.countDown() }
        tray.use {
            host.getRemoteObject(service, StatusNotifierTray.ITEM_PATH, StatusNotifierItem::class.java).Activate(10, 10)
            assertTrue(opened.await(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun theMenuShowsItsEntriesAndRunsThem() {
        val studied = CountDownLatch(1)
        val (tray, service) = show()
        tray.use {
            tray.setMenu(listOf(TrayEntry("Open OuiLearn"), TrayEntry("Study now") { studied.countDown() }, TrayEntry(null), TrayEntry("Quit")))
            val menu = host.getRemoteObject(service, StatusNotifierTray.MENU_PATH, DbusMenu::class.java)
            val layout = menu.GetLayout(0, -1, emptyList())
            val children = layout.layout.children.map { it.value as Array<*> }
            assertEquals(4, children.size)
            assertEquals("Open OuiLearn", (children[0][1] as Map<*, *>)["label"].let { (it as Variant<*>).value })
            assertEquals("separator", (children[2][1] as Map<*, *>)["type"].let { (it as Variant<*>).value })
            val id = children[1][0] as Int
            menu.Event(id, "clicked", Variant(0), UInt32(0))
            assertTrue(studied.await(5, TimeUnit.SECONDS))
            assertEquals(4, menu.GetGroupProperties(emptyList(), emptyList()).size - 1)
        }
    }

    @Test
    fun aNewLanguageTellsTheHostToReadTheMenuAgain() {
        val updated = LinkedBlockingQueue<Long>()
        host.addSigHandler(DbusMenu.LayoutUpdated::class.java, DBusSigHandler { updated += it.revision.toLong() })
        val (tray, service) = show()
        tray.use {
            tray.setMenu(listOf(TrayEntry("Open OuiLearn")))
            tray.setMenu(listOf(TrayEntry("Ouvrir OuiLearn")))
            assertNotNull(updated.poll(5, TimeUnit.SECONDS))
            val second = assertNotNull(updated.poll(5, TimeUnit.SECONDS))
            val menu = host.getRemoteObject(service, StatusNotifierTray.MENU_PATH, DbusMenu::class.java)
            val layout = menu.GetLayout(0, -1, emptyList())
            assertEquals(second, layout.revision.toLong())
            assertEquals("Ouvrir OuiLearn", ((layout.layout.children.single().value as Array<*>)[1] as Map<*, *>)["label"].let { (it as Variant<*>).value })
        }
    }

    @Test
    fun noTrayHostMeansJavasOwnIconIsUsed() {
        assertTrue(StatusNotifierTray.hostRuns(address))
        host.releaseBusName(StatusNotifierTray.WATCHER)
        assertFalse(StatusNotifierTray.hostRuns(address))
        assertFalse(StatusNotifierTray.hostRuns("unix:path=/nonexistent/ouilearn-bus"))
        assertNull(StatusNotifierTray.show(listOf(icon()), {}, address))
        assertNull(StatusNotifierTray.show(listOf(icon()), {}, "unix:path=/nonexistent/ouilearn-bus"))
    }
}
