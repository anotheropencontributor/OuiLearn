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

package app.ouilearn.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.KeyValueStore
import app.ouilearn.data.Spelling
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.DesktopLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.systemLanguageTag
import java.util.Locale

/**
 * The interface language and English spelling on the desktop, kept in [store] (the `app_language`
 * file, with the keys Android uses for its own copy) and applied by setting Java's default locale,
 * which the shared screens read their strings and dates from.
 *
 * A new language changes the screens' words in place; a new spelling starts them afresh, as on
 * Android, through [onChange] (true for a fresh start).
 */
class Languages(private val store: KeyValueStore) : DesktopLanguage {
    var onChange: ((fresh: Boolean) -> Unit)? = null

    /** The tag of the locale the interface is shown in, which the window's words follow as it changes. */
    var shown by mutableStateOf(Locale.getDefault().toLanguageTag())
        private set

    override fun language(): AppLanguage = AppLanguage.fromTag(store.string(KEY_TAG).orEmpty())

    override fun setLanguage(language: AppLanguage) {
        if (language() == language) return
        store.edit { putString(KEY_TAG, language.tag) }
        apply()
        onChange?.invoke(false)
    }

    override fun english(): EnglishChoice = EnglishChoice.entries.firstOrNull { it.name == store.string(KEY_ENGLISH) } ?: EnglishChoice.Default

    override fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit) {
        val before = english()
        if (before == choice) return
        store.edit { putString(KEY_ENGLISH, choice.name) }
        apply()
        if (EnglishChoice.effective(before) == Spelling.variant) return
        onChanged()
        onChange?.invoke(true)
    }

    override fun defaultOnFirstSetup(): Boolean {
        if (store.boolean(KEY_SET_UP, false)) return false
        store.edit { putBoolean(KEY_SET_UP, true) }
        if (language() == AppLanguage.System) return false
        setLanguage(AppLanguage.System)
        return true
    }

    /** Applies the kept choices: call once before the first window, and again after each change. */
    fun apply() {
        Spelling.variant = EnglishChoice.effective(english())
        val locale = locale(language(), english(), systemLocale)
        Locale.setDefault(locale)
        shown = locale.toLanguageTag()
    }

    companion object {
        // The names Android gives the same values (AppLanguage.android.kt), kept alike on purpose.
        const val KEY_TAG = "tag"
        const val KEY_ENGLISH = "english"
        const val KEY_SET_UP = "set_up"

        /** The choices kept in [folder], in the `app_language` file. */
        fun stored(folder: java.io.File) = Languages(FileKeyValueStore(java.io.File(folder, "app_language.json").path))

        /** The system's locale as Java found it at start, before the app set its own. */
        private val systemLocale: Locale = Locale.getDefault()

        /**
         * The locale the interface is shown in. An English interface carries the spelling's country,
         * so the strings come from `values-en-rUS` or `values-en-rCA`; following the system keeps
         * its locale, with English for a language the app doesn't have.
         */
        fun locale(language: AppLanguage, english: EnglishChoice, system: Locale, systemTag: String = systemLanguageTag()): Locale {
            val shown = if (language == AppLanguage.System) AppLanguage.deviceDefault(AppLanguage.fromTag(systemTag)) else language
            return when {
                shown == AppLanguage.English -> Locale.forLanguageTag("en-" + EnglishChoice.shown(english).country)
                // Java takes a week's first day from the country: "fr" alone starts weeks on Sunday.
                shown == AppLanguage.French && (language != AppLanguage.System || system.country.isEmpty()) -> Locale.forLanguageTag("fr-FR")
                language == AppLanguage.System -> system
                else -> Locale.forLanguageTag(language.tag)
            }
        }
    }
}
