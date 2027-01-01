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

import java.io.File
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant

/** The desktop portal's part for apps that run in the background, as far as OuiLearn uses it. */
@DBusInterfaceName("org.freedesktop.portal.Background")
@Suppress("FunctionName")
interface PortalBackground : DBusInterface {
    fun RequestBackground(parentWindow: String, options: Map<String, @JvmSuppressWildcards Variant<*>>): DBusPath
}

/** How the portal answers a question it may first have to put to the learner. */
@DBusInterfaceName("org.freedesktop.portal.Request")
interface PortalRequest : DBusInterface {
    class Response(path: String, val response: UInt32, val results: Map<String, Variant<*>>) : DBusSignal(path, response, results)
}

/**
 * The Flatpak can't add itself to a login, so the portal does, where the desktop has one that can. It writes into the
 * computer's own [autostart] folder, which the Flatpak sees as part of the home folder: the portal has no way to ask how it stands.
 */
internal class PortalEntry(private val autostart: File, private val address: String? = null, private val waitS: Long = 120) : LoginEntry {
    override fun read(): Boolean? {
        val known = withPortal { bus ->
            bus.getRemoteObject(SettingsPortal.BUS_NAME, SettingsPortal.OBJECT_PATH, Properties::class.java)
                .Get<Any>("org.freedesktop.portal.Background", "version")
        }
        return if (known == null) null else AutostartEntry.isOn(File(autostart, "$ID.desktop"))
    }

    override fun write(on: Boolean) = withPortal { bus ->
        val answers = LinkedBlockingQueue<PortalRequest.Response>()
        // Before the question, since the answer can come faster than the call returns.
        bus.addSigHandler(PortalRequest.Response::class.java) { answers += it }
        val request = bus.getRemoteObject(SettingsPortal.BUS_NAME, SettingsPortal.OBJECT_PATH, PortalBackground::class.java)
            .RequestBackground("", mapOf("autostart" to Variant(on), "commandline" to Variant(listOf("ouilearn", BACKGROUND), "as")))
        do {
            val answer = answers.poll(waitS, TimeUnit.SECONDS) ?: throw IOException("The portal didn't answer")
        } while (answer.path != request.path)
    }

    private fun <T> withPortal(block: (org.freedesktop.dbus.connections.impl.DBusConnection) -> T): T {
        val builder = if (address != null) DBusConnectionBuilder.forAddress(address) else DBusConnectionBuilder.forSessionBus()
        return builder.withShared(false).build().use(block)
    }

    private companion object {
        const val ID = "io.github.anotheropencontributor.ouilearn"
    }
}
