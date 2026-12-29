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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.intl.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.LocalResourceReader
import org.jetbrains.compose.resources.ResourceReader

/** The interface language's tag, such as "fr-CA", once the platform has said which it is. */
val LocalInterfaceLanguage = staticCompositionLocalOf { "" }

/**
 * The locale of the interface, for the dates and numbers in it. The language the screens were given goes
 * first: the platform's own keeps the one the app started in.
 */
@Composable
fun interfaceLocale(): Locale {
    val tag = LocalInterfaceLanguage.current
    return if (tag.isEmpty()) LocalLocale.current else remember(tag) { Locale(tag) }
}

/**
 * Shows [content] in the interface language [tag]. When the learner picks another language, every
 * string is read again in it where it stands, keeping each screen's place and state, instead of the
 * screens starting again, which showed an empty window for a moment.
 *
 * The strings follow the default locale, which the platform sets before [tag] changes. They are only
 * read again where something makes them, so a new reader is handed down: a change to it reaches every
 * screen below, as a change of a static composition local does.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun InterfaceLanguage(tag: String, content: @Composable () -> Unit) {
    val base = LocalResourceReader.current
    val reader = remember(tag, base) { LanguageReader(base) }
    CompositionLocalProvider(LocalResourceReader provides reader, LocalInterfaceLanguage provides tag, content = content)
}

/**
 * Keeps the files of strings once they are read, 200 KB for a language. [base] would open the app's archive
 * again for each string, and unpack the file up to where the string is, which adds up on a page of them.
 */
@OptIn(ExperimentalResourceApi::class)
private class LanguageReader(private val base: ResourceReader) : ResourceReader by base {
    private val files = mutableMapOf<String, ByteArray>()
    private val reading = Mutex()

    override suspend fun readPart(path: String, offset: Long, size: Long): ByteArray {
        val file = reading.withLock { files.getOrPut(path) { base.read(path) } }
        return file.copyOfRange(offset.toInt(), (offset + size).toInt())
    }
}
