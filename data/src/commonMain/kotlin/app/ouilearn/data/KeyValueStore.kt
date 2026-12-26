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

/**
 * A small file of named values kept on the device, for a screen's choices that are not progress
 * (SharedPreferences on Android). Reads are immediate; writes go through [edit], in one step.
 */
interface KeyValueStore {
    fun string(key: String): String?

    fun boolean(key: String, default: Boolean): Boolean

    fun stringSet(key: String): Set<String>?

    fun edit(change: Editor.() -> Unit)

    /** False while the last [edit] is only in memory, because the file couldn't be written. */
    val isStored: Boolean get() = true

    interface Editor {
        fun putString(key: String, value: String?)

        fun putBoolean(key: String, value: Boolean)

        fun putStringSet(key: String, value: Set<String>)

        fun remove(key: String)

        fun clear()
    }
}
