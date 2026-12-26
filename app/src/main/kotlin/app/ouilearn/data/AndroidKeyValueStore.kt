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

import android.content.Context
import android.content.SharedPreferences

/**
 * A [KeyValueStore] in one of the app's SharedPreferences files, named [name]. One that [waits] writes
 * each edit before it goes on, and knows whether that worked ([isStored]).
 */
class AndroidKeyValueStore(context: Context, name: String, private val waits: Boolean = false) : KeyValueStore {
    private val prefs: SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Volatile
    override var isStored = true
        private set

    override fun string(key: String): String? = prefs.getString(key, null)

    override fun boolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    override fun stringSet(key: String): Set<String>? = prefs.getStringSet(key, null)

    override fun edit(change: KeyValueStore.Editor.() -> Unit) {
        val editor = prefs.edit()
        object : KeyValueStore.Editor {
            override fun putString(key: String, value: String?) {
                editor.putString(key, value)
            }

            override fun putBoolean(key: String, value: Boolean) {
                editor.putBoolean(key, value)
            }

            override fun putStringSet(key: String, value: Set<String>) {
                editor.putStringSet(key, value)
            }

            override fun remove(key: String) {
                editor.remove(key)
            }

            override fun clear() {
                editor.clear()
            }
        }.change()
        if (waits) isStored = editor.commit() else editor.apply()
    }
}

// The stores keep the files they always had, so an update finds the learner's choices where they were.

fun TriageHistory(context: Context) = TriageHistory(AndroidKeyValueStore(context, AppData.TRIAGE))

fun LastActivityStore(context: Context) = LastActivityStore(AndroidKeyValueStore(context, AppData.LAST_ACTIVITY))

fun ReadingPositions(context: Context) = ReadingPositions(AndroidKeyValueStore(context, AppData.READING_POSITIONS))

fun ConjugationSetup(context: Context) = ConjugationSetup(AndroidKeyValueStore(context, AppData.CONJUGATION))

fun PhraseSetup(context: Context) = PhraseSetup(AndroidKeyValueStore(context, AppData.PHRASES))
