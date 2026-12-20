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

package app.ouilearn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLocale
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.data.Spelling
import app.ouilearn.ui.platform.phoneInCanada

/**
 * Where the desktop app keeps the interface language and the English spelling, read before the first
 * frame. Saving either shows the screens again in the new language or spelling, as Android restarts
 * its activity.
 */
interface DesktopLanguage {
    fun language(): AppLanguage

    fun setLanguage(language: AppLanguage)

    fun english(): EnglishChoice

    fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit)

    /** See [LanguageSettings.defaultOnFirstSetup]. */
    fun defaultOnFirstSetup(): Boolean
}

/** The desktop app's [DesktopLanguage]; without one (in tests) a choice lasts until the app closes. */
val LocalDesktopLanguage = staticCompositionLocalOf<DesktopLanguage?> { null }

/** The system's own language, which the app's choice doesn't change: Java keeps it in these properties. */
fun systemLanguageTag(): String =
    listOf(System.getProperty("user.language").orEmpty(), System.getProperty("user.country").orEmpty())
        .filter { it.isNotEmpty() }
        .joinToString("-")

@Composable
actual fun rememberLanguageSettings(): LanguageSettings {
    val host = LocalDesktopLanguage.current
    return remember(host) {
        object : LanguageSettings {
            private var language = AppLanguage.System
            private var english = EnglishChoice.Default

            override fun language(): AppLanguage = host?.language() ?: language

            override fun systemLanguage(): AppLanguage = AppLanguage.fromTag(systemLanguageTag())

            override fun defaultOnFirstSetup() = host?.defaultOnFirstSetup() ?: false

            override fun setLanguage(language: AppLanguage) {
                if (host != null) host.setLanguage(language) else this.language = language
            }

            override fun english(): EnglishChoice = host?.english() ?: english

            override fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit) {
                if (host != null) return host.setEnglish(choice, onChanged)
                if (choice == english) return
                val before = EnglishChoice.effective(english)
                english = choice
                Spelling.variant = EnglishChoice.effective(choice)
                if (before != Spelling.variant) onChanged()
            }
        }
    }
}

@Composable
actual fun frenchUi(): Boolean =
    app.ouilearn.ui.components.LocalInterfaceLanguage.current.ifEmpty { LocalLocale.current.toLanguageTag() }.startsWith("fr")

internal actual fun systemEnglish(): EnglishVariant {
    // The system's own locale, which the interface language doesn't change on the desktop. As on
    // Android, a computer in Canada spells the Canadian way whatever its language.
    val language = System.getProperty("user.language").orEmpty()
    val country = System.getProperty("user.country").orEmpty()
    if (language == "en" && country.isNotEmpty()) return EnglishVariant.forCountry(country)
    if (phoneInCanada()) return EnglishVariant.Canada
    return EnglishVariant.forCountry(country)
}
