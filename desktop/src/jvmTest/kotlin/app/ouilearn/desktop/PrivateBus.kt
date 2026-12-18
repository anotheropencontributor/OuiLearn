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

import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.exceptions.DBusException

/**
 * A connection to the test's own bus at [address]. The embedded daemon says it has started just
 * before it accepts connections, so on a busy machine the first try can find no one listening.
 */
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
