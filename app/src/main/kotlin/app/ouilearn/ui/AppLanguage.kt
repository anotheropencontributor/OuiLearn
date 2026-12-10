/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import app.ouilearn.R
import java.util.Locale

/**
 * The language of the interface, separate from the French being learned.
 *
 * Android 13+ stores the choice itself (it also appears under the app's language in system settings)
 * and restarts the activity. Older versions keep it in a small preferences file read before the
 * first screen is created, because DataStore is asynchronous.
 */
enum class AppLanguage(val tag: String, @StringRes val label: Int) {
    System("", R.string.language_system),
    English("en", R.string.language_english),
    French("fr", R.string.language_french),
    QuebecFrench("fr-CA", R.string.language_french_ca);

    companion object {
        private const val PREFS = "app_language"
        private const val KEY = "tag"

        fun current(context: Context): AppLanguage {
            val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getSystemService(LocaleManager::class.java)?.applicationLocales?.get(0)?.toLanguageTag().orEmpty()
            } else {
                stored(context)
            }
            return fromTag(tag)
        }

        /**
         * The closest language the app has: the same language and country first ("fr-CA" is Québec
         * French), then the language alone ("fr-FR" and "fr-BE" are French). A new language only needs
         * its entry above, its strings and a line in res/xml/locales_config.xml.
         */
        fun fromTag(tag: String): AppLanguage {
            if (tag.isEmpty()) return System
            val wanted = Locale.forLanguageTag(tag)
            val offered = entries.filter { it != System }.map { it to Locale.forLanguageTag(it.tag) }
            return offered.firstOrNull { (_, l) -> l.language == wanted.language && l.country == wanted.country }?.first
                ?: offered.firstOrNull { (_, l) -> l.language == wanted.language && l.country.isEmpty() }?.first
                ?: System
        }

        fun set(activity: Activity, language: AppLanguage) {
            if (current(activity) == language) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                    if (language == System) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
            } else {
                activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.tag).commit()
                if (language == System) {
                    Resources.getSystem().configuration.locales.takeIf { !it.isEmpty }?.get(0)?.let(Locale::setDefault)
                }
                activity.recreate()
            }
        }

        /** Applies the stored choice on Android 12 and older; newer versions do this themselves. */
        fun wrap(base: Context): Context {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
            val tag = stored(base).ifEmpty { return base }
            val locale = Locale.forLanguageTag(tag)
            // Dates and numbers formatted with the default locale should match the interface.
            Locale.setDefault(locale)
            val config = Configuration(base.resources.configuration)
            config.setLocales(LocaleList(locale))
            return base.createConfigurationContext(config)
        }

        private fun stored(context: Context): String =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
    }
}

/** The activity behind a Compose context, which may be wrapped. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** True when the interface is showing French, so content with a French title can use it. */
@Composable
fun frenchUi(): Boolean = LocalConfiguration.current.locales.takeIf { !it.isEmpty }?.get(0)?.language == "fr"
