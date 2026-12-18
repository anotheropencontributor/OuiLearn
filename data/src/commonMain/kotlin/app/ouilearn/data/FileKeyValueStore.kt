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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * A [KeyValueStore] in a small JSON file at [path], what the desktop and iOS keep instead of an
 * Android preferences file. It keeps the same keys as Android's, so the stores that use it read the
 * same way everywhere. Each edit is written at once, through a temporary file, so a crash never
 * leaves half a file. A file that can't be read starts empty, and an edit that can't be written is
 * kept in memory, as Android does with its preferences files.
 */
class FileKeyValueStore(private val path: String) : KeyValueStore {
    private val values: MutableMap<String, JsonElement> = read()

    override fun string(key: String): String? = locked(this) {
        (values[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    }

    override fun boolean(key: String, default: Boolean): Boolean = locked(this) {
        (values[key] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: default
    }

    override fun stringSet(key: String): Set<String>? = locked(this) {
        (values[key] as? JsonArray)?.mapNotNullTo(LinkedHashSet()) { (it as? JsonPrimitive)?.contentOrNull }
    }

    override fun edit(change: KeyValueStore.Editor.() -> Unit): Unit = locked(this) {
        val editor = object : KeyValueStore.Editor {
            override fun putString(key: String, value: String?) {
                if (value == null) values.remove(key) else values[key] = JsonPrimitive(value)
            }

            override fun putBoolean(key: String, value: Boolean) {
                values[key] = JsonPrimitive(value)
            }

            override fun putStringSet(key: String, value: Set<String>) {
                values[key] = JsonArray(value.map(::JsonPrimitive))
            }

            override fun remove(key: String) {
                values.remove(key)
            }

            override fun clear() {
                values.clear()
            }
        }
        editor.change()
        // A write that fails (a full disk, a file another program holds) must not stop the screen
        // that asked for it. The values stay in memory, and the next edit writes them all.
        try {
            writeTextFile(path, JsonObject(values).toString())
        } catch (_: Exception) {
        }
    }

    private fun read(): MutableMap<String, JsonElement> = try {
        val text = readTextFile(path) ?: return mutableMapOf()
        (Json.parseToJsonElement(text) as? JsonObject)?.toMutableMap() ?: mutableMapOf()
    } catch (_: Exception) {
        mutableMapOf()
    }
}
