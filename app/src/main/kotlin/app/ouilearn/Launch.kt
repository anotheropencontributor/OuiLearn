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
import app.ouilearn.data.AndroidDocumentFiles
import app.ouilearn.ui.Launch
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/** What [intent] asks the app to open, or null for a plain launch. */
fun Launch.Companion.from(intent: Intent?): Launch? {
    intent ?: return null
    return when (intent.action) {
        Launch.ACTION_STUDY -> Launch.Study
        Launch.ACTION_GENDER -> Launch.Gender
        Launch.ACTION_SEARCH -> Launch.Search
        Intent.ACTION_PROCESS_TEXT -> Launch.lookUp(text(intent, Intent.EXTRA_PROCESS_TEXT))
        Intent.ACTION_SEND -> Launch.shared(text(intent, Intent.EXTRA_TEXT))
        else -> if (asksForToday(intent)) Launch.Today else null
    }
}

/** The file in [intent] when it shares one without any text beside it, as a file manager does. */
fun sharedFile(intent: Intent?): Uri? {
    if (intent?.action != Intent.ACTION_SEND || !text(intent, Intent.EXTRA_TEXT).isNullOrBlank()) return null
    val file = try {
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
    } catch (_: RuntimeException) {
        null
    }
    return file?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}

/** What to open for the text in [file], or null when it can't be read or is empty. Not for the main thread. */
fun Launch.Companion.fromFile(resolver: ContentResolver, file: Uri): Launch? {
    val bytes = try {
        AndroidDocumentFiles(resolver).readStart(file.toString(), MOST_SHARED)
    } catch (_: IOException) {
        return null
    } catch (_: RuntimeException) {
        // The other app's side of it can fail in any way, or not allow it.
        return null
    }
    return decoded(bytes).takeIf { it.isNotBlank() }?.let(Launch::shared)
}

/** Many times the longest note, so what is cut here is still said to be too long for one. */
private const val MOST_SHARED = 1_000_000

/** Text as an editor saved it: UTF-8, or UTF-16 with its mark, or else what Windows wrote French in before. */
private fun decoded(bytes: ByteArray): String {
    val starts = { a: Int, b: Int -> bytes.size >= 2 && bytes[0] == a.toByte() && bytes[1] == b.toByte() }
    if (starts(0xFE, 0xFF) || starts(0xFF, 0xFE)) return bytes.toString(Charsets.UTF_16)
    // A file cut at the limit may end inside a letter, so its last one goes.
    val whole = if (bytes.size < MOST_SHARED) bytes.size else bytes.size - bytes.takeLast(4).reversed().indexOfFirst { it.toInt() and 0xC0 != 0x80 } - 1
    return try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, whole)).toString().removePrefix("\uFEFF")
    } catch (_: CharacterCodingException) {
        bytes.toString(charset("windows-1252"))
    }
}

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
