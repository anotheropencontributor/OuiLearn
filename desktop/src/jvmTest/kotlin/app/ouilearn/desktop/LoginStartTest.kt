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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.ouilearn.ui.settings.StartWithComputerRow
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.Semaphore
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.transports.TransportBuilder
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.junit.Assume.assumeFalse

/** OuiLearn's entry among what each system starts at a login. */
class LoginStartTest {
    private val home = Files.createTempDirectory("ouilearn-login").toFile()

    private fun start(from: String?, launcher: String? = "/opt/ouilearn/bin/OuiLearn") = LoginStart.ofThisCopy(from, launcher, { null }, home)

    @Test
    fun onlyAnInstalledCopyCanStartByItself() {
        for (from in listOf(null, "portable", "portable-voice")) assertNull(start(from), "$from")
        for (from in listOf("deb", "rpm", "flatpak", "msi", "msix")) assertNotNull(start(from), from)
        assertNull(start("deb", launcher = null))
        assertNotNull(start("dmg", "/Applications/OuiLearn.app/Contents/MacOS/OuiLearn"))
        assertNull(start("dmg", "/Volumes/OuiLearn/OuiLearn.app/Contents/MacOS/OuiLearn"))
        assertNull(start("dmg", "/private/var/folders/x/T/AppTranslocation/1/d/OuiLearn.app/Contents/MacOS/OuiLearn"))
    }

    @Test
    fun aLinuxDesktopGetsAnEntryAndLosesIt() = runBlocking {
        val start = start("deb")!!
        val file = File(home, ".config/autostart/ouilearn.desktop")
        start.look()
        assertEquals(false, start.on.value)
        assertTrue(start.choose(true))
        assertTrue("\nExec=\"/opt/ouilearn/bin/OuiLearn\" --background\nTryExec=/opt/ouilearn/bin/OuiLearn\n" in file.readText(), file.readText())
        // As GNOME and the others note that their own settings turned it off.
        for (off in listOf("Hidden=true", "X-GNOME-Autostart-enabled=false")) {
            file.appendText("$off\n")
            start.look()
            assertEquals(false, start.on.value, off)
            assertTrue(start.choose(true))
        }
        assertTrue(start.choose(false))
        assertFalse(file.exists())
    }

    /** Windows' registry as `reg.exe` shows and changes it. */
    private class Registry(var refuses: Boolean = false) : (List<String>) -> String? {
        val values = mutableMapOf<String, String>()

        override fun invoke(command: List<String>): String? {
            val (_, verb, key) = command
            val at = key.substringAfterLast("CurrentVersion\\")
            return when (verb) {
                "query" -> values[at]?.let { "\r\n$key\r\n    OuiLearn    $it\r\n\r\n" }
                "add" -> if (refuses) null else "done".also { values[at] = "REG_SZ    " + command[command.indexOf("/d") + 1].replace("\\\"", "\"") }
                else -> if (values.remove(at) != null) "done" else null
            }
        }
    }

    @Test
    fun windowsStartsItFromTheRunKey() = runBlocking {
        val registry = Registry()
        val exe = """C:\Users\Zoé Roy\AppData\Local\OuiLearn\OuiLearn.exe"""
        val start = LoginStart(RunKeyEntry(exe, registry))
        start.look()
        assertEquals(false, start.on.value)
        assertTrue(start.choose(true))
        assertEquals(mapOf("Run" to "REG_SZ    \"$exe\" --background"), registry.values)
        // Turned off in Task Manager, and on again here.
        registry.values["""Explorer\StartupApproved\Run"""] = "REG_BINARY    030000000F2C5D8E7A01DB01"
        start.look()
        assertEquals(false, start.on.value)
        assertTrue(start.choose(true))
        registry.values["""Explorer\StartupApproved\Run"""] = "REG_BINARY    020000000000000000000000"
        start.look()
        assertEquals(true, start.on.value)
        // Installed in another folder since.
        LoginStart(RunKeyEntry("""D:\OuiLearn\OuiLearn.exe""", registry)).follow()
        assertEquals("REG_SZ    \"D:\\OuiLearn\\OuiLearn.exe\" --background", registry.values["Run"])
        assertTrue(start.choose(false))
        assertEquals(emptyMap(), registry.values)
        LoginStart(RunKeyEntry(exe, registry)).follow()
        assertEquals(emptyMap(), registry.values, "what is off stays off")
    }

    @Test
    fun aRefusalIsSaid() = runBlocking {
        assertFalse(LoginStart(RunKeyEntry("C:\\OuiLearn.exe", Registry(refuses = true))).choose(true))
        assertFalse(LoginStart(RunKeyEntry("C:\\" + "long\\".repeat(60) + "OuiLearn.exe", Registry())).choose(true))
    }

    @Test
    fun theStoreCopyGoesByItsTask() = runBlocking {
        var state = "Disabled"
        val start = LoginStart(
            StartupTaskEntry { command ->
                val script = command.last()
                if ("RequestEnableAsync" in script && state == "Disabled") state = "Enabled"
                if (".Disable()" in script) state = "Disabled"
                state
            },
        )
        assertTrue(start.choose(true))
        assertTrue(start.choose(false))
        // Turned off in Windows' settings, only the learner can turn it on, and there.
        state = "DisabledByUser"
        assertFalse(start.choose(true))
        assertEquals(false, start.on.value)
        val none = LoginStart(StartupTaskEntry { throw IOException("no PowerShell") })
        none.look()
        assertNull(none.on.value)
    }

    @Test
    fun aMacsAgentDeletesItselfOnceTheAppIsGone() = runBlocking {
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val app = File(home, "Applications & more/OuiLearn.app").apply { mkdirs() }
        val start = start("dmg", File(app, "Contents/MacOS/OuiLearn").path)!!
        assertTrue(start.choose(true))
        val file = File(home, "Library/LaunchAgents/io.github.anotheropencontributor.ouilearn.plist")
        val factory = DocumentBuilderFactory.newInstance().apply { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        val strings = factory.newDocumentBuilder().parse(file).getElementsByTagName("array").item(0).childNodes
        val arguments = (0 until strings.length).map { strings.item(it) }.filter { it.nodeName == "string" }.map { it.textContent }
        assertEquals(listOf(app.path, file.path), arguments.takeLast(2))
        // Says what it would open.
        fun login() = ProcessBuilder(arguments.map { it.replace("/usr/bin/open", "echo") }.also { assertTrue("exec echo" in it[2]) }).start()
            .run { inputStream.reader().readText().trim().also { assertEquals(0, waitFor()) } }
        assertEquals("-g -j ${app.path} --args --background", login())
        assertTrue(file.exists())
        app.deleteRecursively()
        assertEquals("", login())
        assertFalse(file.exists())
    }

    /** A portal as GNOME and KDE have it, which writes the entry, or doesn't if [allows] is false. */
    private class Portal(private val bus: DBusConnection, private val file: File, private val allows: Boolean) : PortalBackground, Properties {
        var command: List<*>? = null

        override fun RequestBackground(parentWindow: String, options: Map<String, Variant<*>>): DBusPath {
            command = options.getValue("commandline").value as List<*>
            val on = allows && options.getValue("autostart").value as Boolean
            if (on) file.apply { parentFile.mkdirs() }.writeText("[Desktop Entry]\n") else file.delete()
            val request = "/org/freedesktop/portal/desktop/request/1_1/t"
            // Another app's answer on the same bus, and this one's before the call has returned.
            bus.sendMessage(PortalRequest.Response("${request}2", UInt32(1), emptyMap()))
            bus.sendMessage(PortalRequest.Response(request, UInt32(0), mapOf("autostart" to Variant(on))))
            return DBusPath(request)
        }

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(name: String, property: String): A = UInt32(2) as A

        override fun <A : Any?> Set(name: String, property: String, value: A) = Unit

        override fun GetAll(name: String): Map<String, Variant<*>> = emptyMap()

        override fun getObjectPath(): String = SettingsPortal.OBJECT_PATH
    }

    private val closing = mutableListOf<AutoCloseable>()

    @AfterTest
    fun close() = closing.asReversed().forEach { it.close() }

    @Test
    fun theFlatpakAsksThePortal() = runBlocking {
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val listen = TransportBuilder.createDynamicSession("UNIX", true)
        val address = listen.replace(",listen=true", "")
        closing += startTestBus(listen)
        val autostart = File(home, "autostart")
        val start = LoginStart(PortalEntry(autostart, address, waitS = 10))
        start.look()
        assertNull(start.on.value, "no portal")
        val service = connectToTestBus(address).also { closing += it }
        service.requestBusName(SettingsPortal.BUS_NAME)
        val file = File(autostart, "io.github.anotheropencontributor.ouilearn.desktop")
        val portal = Portal(service, file, allows = true)
        service.exportObject(SettingsPortal.OBJECT_PATH, portal)
        start.look()
        assertEquals(false, start.on.value)
        assertTrue(start.choose(true))
        assertEquals(listOf("ouilearn", "--background"), portal.command)
        assertTrue(start.choose(false))
        service.unExportObject(SettingsPortal.OBJECT_PATH)
        service.exportObject(SettingsPortal.OBJECT_PATH, Portal(service, file, allows = false))
        assertFalse(start.choose(true))
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theSwitchGoesBackWhenTheComputerRefuses() = runComposeUiTest {
        var stands = false
        var allows = false
        var refused = 0
        val entry = object : LoginEntry {
            override fun read() = stands

            override fun write(on: Boolean) {
                if (allows) stands = on
            }
        }
        val start = LoginStart(entry)
        setContent { MaterialTheme { StartWithComputerRow(start) { refused++ } } }
        waitUntil { onAllNodes(isToggleable()).fetchSemanticsNodes().isNotEmpty() }
        onNode(isToggleable()).assertIsOff().performClick()
        waitUntil { refused == 1 }
        onNode(isToggleable()).assertIsOff()
        allows = true
        onNode(isToggleable()).performClick()
        waitUntil { stands }
        waitForIdle()
        onNode(isToggleable()).assertIsOn()
        assertEquals(1, refused)
    }

    /** The Microsoft Store's copy takes seconds to look, and by then the learner can have gone to another page. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aChoiceOutlivesThePage() = runComposeUiTest {
        val looking = Semaphore(1)
        var stands = false
        val entry = object : LoginEntry {
            override fun read(): Boolean {
                looking.acquire()
                looking.release()
                return stands
            }

            override fun write(on: Boolean) {
                stands = on
            }
        }
        val start = LoginStart(entry)
        runBlocking { start.look() }
        looking.acquire()
        var open by mutableStateOf(true)
        setContent { if (open) MaterialTheme { StartWithComputerRow(start) {} } }
        onNode(isToggleable()).performClick()
        waitForIdle()
        open = false
        waitForIdle()
        looking.release()
        waitUntil { stands && start.on.value == true }
    }
}
