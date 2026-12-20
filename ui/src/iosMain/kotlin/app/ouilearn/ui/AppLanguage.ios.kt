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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLocale
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.KeyValueStore
import app.ouilearn.data.Spelling
import app.ouilearn.ui.components.LocalInterfaceLanguage
import app.ouilearn.ui.platform.LanguageRegion
import app.ouilearn.ui.platform.appFolder
import app.ouilearn.ui.platform.phoneInCanada
import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.preferredLanguages

/**
 * The interface language and English spelling on iOS.
 *
 * The language is kept where iOS keeps an app's own language, the `AppleLanguages` list in the app's
 * defaults, which the app's page in the Settings app (Language) writes too, so the two never
 * disagree. Compose reads its strings and formats from that list, so writing it and handing the
 * screens a new tag changes their words in place. The spelling and whether setup has run once are in
 * the `app_language` file, with the keys Android and the desktop use.
 */
object IosLanguage {
    private const val APPLE_LANGUAGES = "AppleLanguages"

    // The names Android gives the same values (AppLanguage.android.kt), kept alike on purpose.
    private const val KEY_ENGLISH = "english"
    private const val KEY_SET_UP = "set_up"

    private val store: KeyValueStore by lazy { FileKeyValueStore("$appFolder/app_language.json") }

    /** The tag the interface shows now, which the screens follow as it changes. */
    var shown by mutableStateOf(currentInterfaceTag())
        private set

    /** Called when a new spelling needs the screens to start afresh, as on Android and the desktop. */
    var onFreshStart: (() -> Unit)? = null

    /** The app's own language list, without the system's: empty while it follows the system. */
    private fun appLanguages(): List<String> {
        val domain = NSBundle.mainBundle.bundleIdentifier?.let { NSUserDefaults.standardUserDefaults.persistentDomainForName(it) }
        return (domain?.get(APPLE_LANGUAGES) as? List<*>)?.filterIsInstance<String>().orEmpty()
    }

    fun language(): AppLanguage = appLanguages().firstOrNull()?.let(AppLanguage::fromTag) ?: AppLanguage.System

    /**
     * The device's own language. While the app has its own, iOS puts that first, so the system's is
     * read from the global defaults, and remembered from a start without one if those can't be read.
     */
    fun systemLanguage(): AppLanguage {
        val global = (NSUserDefaults.standardUserDefaults.persistentDomainForName("NSGlobalDomain")?.get(APPLE_LANGUAGES) as? List<*>)
            ?.filterIsInstance<String>()?.firstOrNull()
        val tag = global ?: if (appLanguages().isEmpty()) NSLocale.preferredLanguages.firstOrNull() as? String else null
        return AppLanguage.fromTag(tag.orEmpty())
    }

    fun setLanguage(language: AppLanguage) {
        if (language() == language) return
        write(language, english())
    }

    fun english(): EnglishChoice = EnglishChoice.entries.firstOrNull { it.name == store.string(KEY_ENGLISH) } ?: EnglishChoice.Default

    fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit) {
        val before = english()
        if (before == choice) return
        store.edit { putString(KEY_ENGLISH, choice.name) }
        if (language() == AppLanguage.English) write(AppLanguage.English, choice) else Spelling.variant = EnglishChoice.effective(choice)
        if (EnglishChoice.effective(before) == Spelling.variant) return
        onChanged()
        onFreshStart?.invoke()
    }

    fun defaultOnFirstSetup(): Boolean {
        if (store.boolean(KEY_SET_UP, false)) return false
        store.edit { putBoolean(KEY_SET_UP, true) }
        if (language() == AppLanguage.System) return false
        write(AppLanguage.System, english())
        return true
    }

    /** Applies the kept choices: once before the first frame, and again after each change. */
    fun apply() {
        Spelling.variant = EnglishChoice.effective(english())
        shown = currentInterfaceTag()
    }

    /**
     * Keeps [language]: English carries the spelling's country, so the strings come from
     * `values-en-rUS` or `values-en-rCA`; following the system removes the app's own list.
     */
    private fun write(language: AppLanguage, english: EnglishChoice) {
        val defaults = NSUserDefaults.standardUserDefaults
        when (language) {
            AppLanguage.System -> defaults.removeObjectForKey(APPLE_LANGUAGES)
            AppLanguage.English -> defaults.setObject(listOf("en-" + EnglishChoice.shown(english).country), APPLE_LANGUAGES)
            else -> defaults.setObject(listOf(language.tag), APPLE_LANGUAGES)
        }
        apply()
    }
}

/** The interface language's tag now: the app's own language when it has one, otherwise the system's. */
fun currentInterfaceTag(): String = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"

@Composable
actual fun rememberLanguageSettings(): LanguageSettings = remember {
    object : LanguageSettings {
        override fun language(): AppLanguage = IosLanguage.language()

        override fun systemLanguage(): AppLanguage = IosLanguage.systemLanguage()

        override fun defaultOnFirstSetup() = IosLanguage.defaultOnFirstSetup()

        override fun setLanguage(language: AppLanguage) = IosLanguage.setLanguage(language)

        override fun english(): EnglishChoice = IosLanguage.english()

        override fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit) = IosLanguage.setEnglish(choice, onChanged)
    }
}

@Composable
actual fun frenchUi(): Boolean = LocalInterfaceLanguage.current.ifEmpty { LocalLocale.current.toLanguageTag() }.startsWith("fr")

internal actual fun systemEnglish(): EnglishVariant {
    // As on Android, a device in Canada spells the Canadian way whatever its language.
    val region = NSLocale.currentLocale.countryCode.orEmpty()
    val tag = NSLocale.preferredLanguages.firstOrNull() as? String ?: ""
    if (tag.startsWith("en") && LanguageRegion.of(tag).isNotEmpty()) return EnglishVariant.forCountry(LanguageRegion.of(tag))
    if (phoneInCanada()) return EnglishVariant.Canada
    return EnglishVariant.forCountry(region)
}
