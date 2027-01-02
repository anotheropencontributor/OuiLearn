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

package app.ouilearn

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.data.AndroidDocumentFiles
import app.ouilearn.ui.Launch
import java.io.IOException

/** What [intent] asks the app to open, or null for a plain launch. */
fun Launch.Companion.from(intent: Intent?): Launch? {
    intent ?: return null
    return when (intent.action) {
        Launch.ACTION_STUDY -> Launch.Study
        Launch.ACTION_GENDER -> Launch.Gender
        Launch.ACTION_SEARCH -> Launch.Search
        Intent.ACTION_PROCESS_TEXT -> Launch.selected(text(intent, Intent.EXTRA_PROCESS_TEXT))
        Intent.ACTION_SEND -> Launch.shared(text(intent, Intent.EXTRA_TEXT))
        else -> if (asksForToday(intent)) Launch.Today else null
    }
}

/** The file in [intent] when it shares one without any text beside it, as a file manager does, or a table with or without. */
fun sharedFile(intent: Intent?): Uri? {
    if (intent?.action != Intent.ACTION_SEND) return null
    if (intent.type !in TABLE_TYPES && !text(intent, Intent.EXTRA_TEXT).isNullOrBlank()) return null
    val file = try {
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
    } catch (_: RuntimeException) {
        null
    }
    return file?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}

/**
 * What to open for [file]: its text as if that were shared, or the words of a table that a spreadsheet
 * saved. Not for the main thread.
 */
fun Launch.Companion.fromFile(resolver: ContentResolver, file: Uri): Launch {
    val files = AndroidDocumentFiles(resolver)
    val bytes: ByteArray
    val isTable: Boolean
    try {
        bytes = files.readStart(file.toString(), ListFile.BYTES + 1)
        // Apps don't agree on the type of such a file, and some call it plain text.
        isTable = resolver.getType(file) in TABLE_TYPES || files.nameOf(file.toString()).substringAfterLast('.').lowercase() in TABLE_ENDINGS
    } catch (_: IOException) {
        return Launch.NotRead()
    } catch (_: RuntimeException) {
        // The other app's side of it can fail in any way, or not allow it.
        return Launch.NotRead()
    }
    if (isTable) return ListFile.read(bytes, "shared.csv").let { if (it is ListFile.Read) Launch.Keep(it.text) else Launch.NotRead(it) }
    // A file cut at the limit is far too long for a note, which is said of it. It may end inside a letter, so its last one goes.
    val whole = if (bytes.size <= ListFile.BYTES) bytes else bytes.copyOf(bytes.indexOfLast { it.toInt() and 0xC0 != 0x80 }.coerceAtLeast(0))
    val text = ListFile.textOf(whole) ?: return Launch.NotRead(ListFile.OtherKind)
    return if (text.isBlank()) Launch.NotRead(ListFile.Empty) else Launch.shared(text)
}

private val TABLE_TYPES = setOf("text/csv", "text/comma-separated-values", "text/tab-separated-values")
private val TABLE_ENDINGS = setOf("csv", "tsv")

private fun asksForToday(intent: Intent): Boolean = try {
    intent.getBooleanExtra(Launch.EXTRA_TODAY, false)
} catch (_: RuntimeException) {
    false
}

/** Another app's extras can be malformed or hold something other than text: treat that as no text. */
private fun text(intent: Intent, key: String): CharSequence? = try {
    intent.getCharSequenceExtra(key)
} catch (_: RuntimeException) {
    null
}
