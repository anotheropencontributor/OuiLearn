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
 * leaves half a file. A broken file starts empty, and an edit that can't be written is kept in
 * memory, as Android does with its preferences files. A file that is there but can't be read, as while
 * another program holds it, is left alone until the next start: what uses the store works from what it
 * read here, and would write that over everything the file holds.
 */
class FileKeyValueStore internal constructor(private val path: String, private val readText: (String) -> String?) : KeyValueStore {
    constructor(path: String) : this(path, ::readTextFile)

    private val values = mutableMapOf<String, JsonElement>()

    /** Whether changes go to the file, or are only kept until the app closes. */
    private var writes = true
    private var written = true
    override val isStored: Boolean get() = locked(this) { written }

    init {
        locked(this) {
            val text = try {
                readText(path)
            } catch (_: Exception) {
                writes = false
                null
            }
            val kept = try {
                text?.let(Json::parseToJsonElement) as? JsonObject
            } catch (_: Exception) {
                null
            }
            kept?.let(values::putAll)
        }
    }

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
                // What the file still holds was to go too.
                writes = true
            }
        }
        editor.change()
        written = false
        if (!writes) return@locked
        // A write that fails (a full disk, a file another program holds) must not stop the screen
        // that asked for it. The values stay in memory, and the next edit writes them all.
        try {
            writeTextFile(path, JsonObject(values).toString())
            written = true
        } catch (_: Exception) {
        }
    }
}
