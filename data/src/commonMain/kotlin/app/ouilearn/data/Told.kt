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

package app.ouilearn.data

/** What has been said once on this device, so it isn't said at every start. It isn't in backups, and a restore starts it afresh. */
class Told(private val prefs: KeyValueStore) {
    /** Whether [what] has yet to be said about [which]. From then on it has been. */
    fun first(what: String, which: String): Boolean {
        if (prefs.string(what) == which) return false
        prefs.edit { putString(what, which) }
        return true
    }

    fun clear() = prefs.edit { clear() }
}
