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

import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.exceptions.DBusException

/**
 * Starts a bus of the test's own, listening at [listen]. The embedded daemon reports that it has
 * started once its socket is bound, which can be before its message thread runs. It looks at that
 * thread only after taking its first client, and if the thread isn't running yet it stops: it
 * drops that client and deletes the socket, so the test can't say Hello or finds no bus. This
 * waits for the thread as well.
 */
fun startTestBus(listen: String): EmbeddedDBusDaemon {
    val daemon = EmbeddedDBusDaemon(listen)
    daemon.startInBackgroundAndWait(10_000)
    val end = System.currentTimeMillis() + 10_000
    while (!daemon.isRunning) {
        check(System.currentTimeMillis() < end) { "The test's bus didn't start" }
        Thread.sleep(20)
    }
    return daemon
}

/** A connection to the test's own bus at [address], tried again for ten seconds when busy. */
fun connectToTestBus(address: String): DBusConnection {
    val end = System.currentTimeMillis() + 10_000
    while (true) {
        try {
            return DBusConnectionBuilder.forAddress(address).withShared(false).build()
        } catch (e: DBusException) {
            if (System.currentTimeMillis() > end) throw e
            Thread.sleep(50)
        }
    }
}
