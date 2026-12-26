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

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Files the learner picked through Android's file picker, by their content URI written as text. */
class AndroidDocumentFiles(private val resolver: ContentResolver) : DocumentFiles<String> {
    override fun readStart(file: String, limit: Int): ByteArray =
        resolver.openInputStream(Uri.parse(file))?.use { it.readUpTo(limit) } ?: error("Cannot open the selected file")

    override fun nameOf(file: String): String = try {
        resolver.query(Uri.parse(file), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: RuntimeException) {
        // The app that has the file answers this, and may do it badly.
        null
    }.orEmpty()

    override fun write(file: String, bytes: ByteArray) {
        // "wt" truncates, so a shorter backup doesn't leave the end of a longer one behind.
        resolver.openOutputStream(Uri.parse(file), "wt")?.use { it.write(bytes) } ?: error("Cannot write to the selected file")
    }

    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val n = read(buffer, 0, minOf(buffer.size, limit - total))
            if (n < 0) break
            out.write(buffer, 0, n)
            total += n
        }
        return out.toByteArray()
    }
}
