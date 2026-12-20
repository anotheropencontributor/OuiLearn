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
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.language_english
import app.ouilearn.ui.res.language_french
import app.ouilearn.ui.res.language_french_ca
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The language of the interface, separate from the French being learned. Where the choice is kept
 * depends on the platform (see [LanguageSettings]); on Android 13+ the system keeps it and lists it
 * under the app's language in system settings.
 */
enum class AppLanguage(val tag: String, val label: StringResource) {
    System("", Res.string.language_english), // Not offered: it is shown as the language it gives (see shown()).
    English("en", Res.string.language_english),
    French("fr", Res.string.language_french),
    QuebecFrench("fr-CA", Res.string.language_french_ca);

    companion object {
        /**
         * The closest language the app has: the same language and country first ("fr-CA" is Québec
         * French), then the language alone ("fr-FR" and "fr-BE" are French). A new language only needs
         * its entry above, its strings and a line in res/xml/locales_config.xml.
         */
        fun fromTag(tag: String): AppLanguage {
            if (tag.isEmpty()) return System
            val wanted = LanguageTag.parse(tag)
            val offered = entries.filter { it != System }.map { it to LanguageTag.parse(it.tag) }
            return offered.firstOrNull { (_, l) -> l.language == wanted.language && l.country == wanted.country }?.first
                ?: offered.firstOrNull { (_, l) -> l.language == wanted.language && l.country.isEmpty() }?.first
                ?: System
        }

        /** The choices offered, in the order they are listed. */
        val offered = listOf(English, French, QuebecFrench)

        /** The language the device gives the app: its own when the app has it, otherwise English. */
        fun deviceDefault(system: AppLanguage): AppLanguage = if (system == System) English else system

        /**
         * Which of [offered] is [current]: following the device shows as the language it gives, so the
         * one that matches the device is selected without a Default label.
         */
        fun shown(current: AppLanguage, system: AppLanguage): AppLanguage =
            if (current == System) deviceDefault(system) else current

        /**
         * What to keep when [option] is picked: the language that matches the device is kept as
         * following the device, as on a fresh install, so a later change of the device language still
         * applies. Any other is kept by name.
         */
        fun choose(option: AppLanguage, system: AppLanguage): AppLanguage =
            if (option == deviceDefault(system)) System else option
    }
}

/** How a language choice reads: its own name, such as Français (Québec). */
@Composable
fun appLanguageLabel(option: AppLanguage): String = stringResource(option.label)

/** The language and country of a BCP 47 tag ("fr-Latn-CA" is fr and CA), the parts the app matches on. */
internal data class LanguageTag(val language: String, val country: String) {
    companion object {
        fun parse(tag: String): LanguageTag {
            val parts = tag.split('-', '_')
            val language = parts.first().lowercase()
            // The country is the first two letters or three digits after the language; a four-letter
            // script ("Latn") may come between.
            val country = parts.drop(1).firstOrNull { part ->
                (part.length == 2 && part.all { it.isLetter() }) || (part.length == 3 && part.all { it.isDigit() })
            }
            return LanguageTag(language, country?.uppercase().orEmpty())
        }
    }
}

/**
 * Where the interface language and the English spelling are read and saved. Changing either
 * restarts the screens, so every string and every converted word is in the new language.
 */
interface LanguageSettings {
    fun language(): AppLanguage

    /** The phone's or computer's own language as the app matches it, [AppLanguage.System] when the app doesn't have it. */
    fun systemLanguage(): AppLanguage

    /**
     * On the first setup after the app's data was cleared, puts the language back to following the
     * device when the system kept an earlier choice, and says whether it did. Later setups leave the
     * choice alone.
     */
    fun defaultOnFirstSetup(): Boolean

    fun setLanguage(language: AppLanguage)

    fun english(): EnglishChoice

    /** Saves [choice]; when the spelling changes, [onChanged] runs (to drop converted content) before the restart. */
    fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit)
}

/** The [LanguageSettings] of the platform the app runs on. */
@Composable
expect fun rememberLanguageSettings(): LanguageSettings

/** True when the interface is showing French, so content with a French title can use it. */
@Composable
expect fun frenchUi(): Boolean

/** How an English spelling choice reads. */
@Composable
fun englishChoiceLabel(choice: EnglishChoice): String = stringResource(EnglishChoice.shown(choice).label)
