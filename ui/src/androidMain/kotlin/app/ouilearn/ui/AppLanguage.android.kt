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

import android.app.Activity
import android.app.ActivityOptions
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.data.Spelling
import app.ouilearn.ui.components.LocalInterfaceLanguage
import app.ouilearn.ui.platform.PhoneCountry
import java.util.Locale

// On Android 13+ the system stores the interface language (it also appears under the app's language
// in system settings) and tells the activity. Older versions keep it in a small preferences file
// read before the first screen is created, because DataStore is asynchronous. The English spelling
// is kept in the same file.

private const val PREFS = "app_language"
private const val KEY_TAG = "tag"
private const val KEY_ENGLISH = "english"
private const val KEY_SET_UP = "set_up"

fun AppLanguage.Companion.current(context: Context): AppLanguage {
    val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java)?.applicationLocales?.get(0)?.toLanguageTag().orEmpty()
    } else {
        storedTag(context)
    }
    return fromTag(tag)
}

/**
 * Gives the language chosen in the app to Android 13 and later, once. A phone updated from an older
 * version has it only in the app's own file, and the app would go back to the phone's language. One
 * chosen since the update stays.
 */
fun AppLanguage.Companion.handOver(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val tag = storedTag(context).ifEmpty { return }
    val manager = context.getSystemService(LocaleManager::class.java) ?: return
    if (manager.applicationLocales.isEmpty) {
        manager.applicationLocales = LocaleList.forLanguageTags(tag)
        handedOver = true
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_TAG).apply()
}

/**
 * True from [handOver] until the app is closed. The process started in the phone's language, and
 * Android 17 can open its first screen in that one too, without telling it of the change.
 */
private var handedOver = false

/**
 * Applies [language] while the app runs. The activity handles locale changes itself (see the
 * manifest), so its screens change their words in place rather than the activity starting again,
 * which showed a black window for a moment.
 */
fun AppLanguage.Companion.set(activity: Activity, language: AppLanguage) {
    if (current(activity) == language) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        // The system passes the new configuration to the activity.
        activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
            if (language == AppLanguage.System) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
    } else {
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TAG, language.tag).commit()
        // Before Android 13 the app keeps the choice itself, so it hands the activity and its
        // screens the new configuration as the system would.
        val locale = if (language == AppLanguage.System) {
            Resources.getSystem().configuration.locales.get(0)
        } else {
            Locale.forLanguageTag(language.tag)
        }
        val config = Configuration(activity.resources.configuration)
        config.setLocales(LocaleList(locale))
        @Suppress("DEPRECATION")
        activity.resources.updateConfiguration(config, activity.resources.displayMetrics)
        activity.window.decorView.dispatchConfigurationChanged(config)
        activity.onConfigurationChanged(config)
    }
}

/**
 * Sets Java's default locale to the interface language in [config], which the screens' strings and
 * dates follow, with the English spelling chosen when the interface is in English, as [wrap] does
 * when the activity starts. Before Android 13 the system doesn't know the language picked here, so
 * its [config] names the phone's; a stored one goes first.
 */
fun AppLanguage.Companion.applyDefault(context: Context, config: Configuration) {
    val stored = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "" else storedTag(context)
    val locales = if (stored.isEmpty()) config.locales else LocaleList.forLanguageTags(stored)
    if (locales.isEmpty) return
    Locale.setDefault(
        frenchLocale(locales) ?: Locale.forLanguageTag("en-" + EnglishChoice.shown(EnglishChoice.stored(context)).country),
    )
}

/**
 * Applies the stored language on Android 12 and older (newer versions do this themselves), then,
 * when the interface is English, the chosen English spelling ([EnglishChoice]).
 */
fun AppLanguage.Companion.wrap(base: Context): Context {
    // The spelling follows the phone's own languages, which have to be known first.
    val _ = phoneTags(base)
    return withEnglishSpelling(base, withLanguage(base))
}

/**
 * [app] in the language chosen now, for what shows outside the app's own pages: the widget, the
 * reminders, and the shortcuts. The application's context keeps the language it started in, and
 * nothing starts it again when another one is picked.
 */
fun AppLanguage.Companion.now(app: Context): Context {
    val chosen = current(app)
    val phones = systemLocales(app)
    val locales = if (chosen == AppLanguage.System) phones else LocaleList.forLanguageTags(chosen.tag)
    val locale = frenchLocale(locales) ?: Locale.forLanguageTag("en-" + EnglishChoice.shown(EnglishChoice.stored(app)).country)
    Locale.setDefault(locale)
    return app.createConfigurationContext(onlyLanguage(locale))
}

/**
 * The French the interface is in on a phone with [locales], or null when it is in English. As Android
 * does for the words, this takes the first language OuiLearn has, and English when it has none. Dates,
 * digits, and the page's direction are then English too, not Arabic ones around English words.
 */
private fun frenchLocale(locales: LocaleList): Locale? =
    (0 until locales.size()).map(locales::get).firstOrNull { AppLanguage.fromTag(it.toLanguageTag()) != AppLanguage.System }
        ?.takeIf { it.language == "fr" }

private fun withEnglishSpelling(base: Context, context: Context): Context {
    // The default follows the phone, so the interface spells like the meanings do.
    val country = EnglishChoice.shown(EnglishChoice.stored(base)).country
    val locales = context.resources.configuration.locales
    if (locales.isEmpty) return context
    // The shared screens choose their strings by the default locale, so it follows the context's
    // language, and carries the English spelling too.
    frenchLocale(locales)?.let {
        Locale.setDefault(it)
        return context
    }
    val locale = Locale.forLanguageTag("en-$country")
    Locale.setDefault(locale)
    return context.createConfigurationContext(onlyLanguage(locale))
}

private fun withLanguage(base: Context): Context {
    val newer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    if (newer && !handedOver) return base
    val tag = (if (newer) AppLanguage.current(base).tag else storedTag(base)).ifEmpty { return base }
    val locale = Locale.forLanguageTag(tag)
    // Dates and numbers formatted with the default locale should match the interface.
    Locale.setDefault(locale)
    return base.createConfigurationContext(onlyLanguage(locale))
}

/**
 * A configuration that says nothing but the language. A context keeps whatever its configuration
 * says, so a copy of the whole one would hold the pages to the window's first size when it changes
 * without the activity starting again.
 */
private fun onlyLanguage(locale: Locale) = Configuration().apply { setLocales(LocaleList(locale)) }

private fun storedTag(context: Context): String =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TAG, "").orEmpty()

fun EnglishChoice.Companion.load(context: Context) {
    phoneLanguages = phoneTags(context)
    Spelling.variant = effective(stored(context))
}

/** The phone's own languages when the spelling was last read, which the default choice follows. */
private var phoneLanguages: String? = null

/** This runs as the app starts, where a system that can't name its languages must not stop it. */
private fun phoneTags(context: Context): String = runCatching { systemLocales(context).toLanguageTags() }.getOrDefault("")

/**
 * Reads the spelling again when the phone's own languages changed while the app was running, so
 * the meanings don't keep the old country's spelling beside an interface in the new one. Picking
 * the app's language is not such a change. True when the spelling changed: [onChanged] has run (to
 * drop converted content), and a screen that is already showing needs [startAfresh].
 */
fun EnglishChoice.Companion.followPhone(context: Context, onChanged: () -> Unit): Boolean {
    if (phoneTags(context) == phoneLanguages) return false
    val before = variant
    load(context)
    if (variant == before) return false
    onChanged()
    return true
}

fun EnglishChoice.Companion.stored(context: Context): EnglishChoice {
    val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ENGLISH, "").orEmpty()
    return EnglishChoice.entries.firstOrNull { it.name == name } ?: EnglishChoice.Default
}

/**
 * Saves [choice]; when the spelling changes, [onChanged] runs (to drop converted content) and the
 * app's screen starts afresh, so no list keeps words in the old spelling.
 */
fun EnglishChoice.Companion.set(activity: Activity, choice: EnglishChoice, onChanged: () -> Unit) {
    val before = stored(activity)
    if (before == choice) return
    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ENGLISH, choice.name).commit()
    Spelling.variant = effective(choice)
    if (effective(before) == variant) return
    onChanged()
    startAfresh(activity)
}

/** Starts the app's screen again, so no list keeps words in the old spelling. */
fun EnglishChoice.Companion.startAfresh(activity: Activity) {
    // Without an animation, so the screen changes its words in place instead of sliding.
    activity.startActivity(
        Intent(activity, activity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle(),
    )
    activity.finish()
}

internal actual fun systemEnglish(): EnglishVariant {
    val locales = PhoneCountry.languages
    val first = if (locales.isEmpty) null else locales.get(0)
    if (first != null && first.language == "en" && first.country.isNotEmpty()) return EnglishVariant.forCountry(first.country)
    if (PhoneCountry.inCanada()) return EnglishVariant.Canada
    return EnglishVariant.forCountry(first?.country.orEmpty())
}

/**
 * The device's own languages. On Android 13 and later the system configuration can report the app's
 * language once one is picked, which would make the language just picked look like the device's.
 * LocaleManager keeps the device's own.
 */
private fun systemLocales(context: Context): LocaleList =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java)?.systemLocales?.also { PhoneCountry.reported = it } ?: PhoneCountry.languages
    } else {
        Resources.getSystem().configuration.locales
    }

/** The activity behind a Compose context, which may be wrapped. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
actual fun rememberLanguageSettings(): LanguageSettings {
    val context = LocalContext.current
    return remember(context) {
        object : LanguageSettings {
            override fun language(): AppLanguage = AppLanguage.current(context)

            override fun systemLanguage(): AppLanguage =
                systemLocales(context).takeIf { !it.isEmpty }?.get(0)
                    ?.let { AppLanguage.fromTag(it.toLanguageTag()) } ?: AppLanguage.System

            override fun defaultOnFirstSetup(): Boolean {
                // Android 13 and later keep the language outside the app's data, and may restore it on a new
                // install, so clearing the data can leave an old choice in place. This file goes with the data.
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                if (prefs.getBoolean(KEY_SET_UP, false)) return false
                prefs.edit().putBoolean(KEY_SET_UP, true).commit()
                if (AppLanguage.current(context) == AppLanguage.System) return false
                setLanguage(AppLanguage.System)
                return true
            }

            override fun setLanguage(language: AppLanguage) {
                context.findActivity()?.let { AppLanguage.set(it, language) }
            }

            override fun english(): EnglishChoice = EnglishChoice.stored(context)

            override fun setEnglish(choice: EnglishChoice, onChanged: () -> Unit) {
                context.findActivity()?.let { EnglishChoice.set(it, choice, onChanged) }
            }
        }
    }
}

/** The language the screens were given goes first: the activity's own configuration keeps the one it started in. */
@Composable
actual fun frenchUi(): Boolean {
    val tag = LocalInterfaceLanguage.current
    if (tag.isNotEmpty()) return Locale.forLanguageTag(tag).language == "fr"
    return LocalConfiguration.current.locales.takeIf { !it.isEmpty }?.get(0)?.language == "fr"
}
