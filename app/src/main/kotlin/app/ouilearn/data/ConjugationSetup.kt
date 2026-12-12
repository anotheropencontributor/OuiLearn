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

package app.ouilearn.data

import android.content.Context
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.text.VerbTense
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How the learner last set up Conjugation practice: [typing] false means flip cards. */
data class ConjugationChoices(
    val mode: ConjugationMode = ConjugationMode.Conjugate,
    val direction: TranslationDirection = TranslationDirection.ToEnglish,
    val typing: Boolean = true,
    val tenses: Set<VerbTense> = ConjugationDrill.DEFAULT_TENSES,
)

/**
 * The choices on the Conjugation practice screen, kept on the device so the next session starts the
 * same way. They are preferences for one screen, not progress, so backups leave them out. Stored by
 * enum name; a name this version doesn't know falls back to the default.
 */
class ConjugationSetup(context: Context) {
    private val prefs = context.getSharedPreferences("conjugation_practice", Context.MODE_PRIVATE)
    private val _choices = MutableStateFlow(read())
    val choices: StateFlow<ConjugationChoices> = _choices.asStateFlow()

    @Synchronized
    fun update(change: (ConjugationChoices) -> ConjugationChoices) {
        val next = change(_choices.value).let { if (it.tenses.isEmpty()) it.copy(tenses = ConjugationDrill.DEFAULT_TENSES) else it }
        prefs.edit()
            .putString(KEY_MODE, next.mode.name)
            .putString(KEY_DIRECTION, next.direction.name)
            .putBoolean(KEY_TYPING, next.typing)
            .putStringSet(KEY_TENSES, next.tenses.map { it.name }.toSet())
            .apply()
        _choices.value = next
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        _choices.value = ConjugationChoices()
    }

    private fun read(): ConjugationChoices {
        val defaults = ConjugationChoices()
        val tenses = prefs.getStringSet(KEY_TENSES, null)
            ?.mapNotNull { name -> VerbTense.entries.firstOrNull { it.name == name } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
        return ConjugationChoices(
            mode = ConjugationMode.entries.firstOrNull { it.name == prefs.getString(KEY_MODE, null) } ?: defaults.mode,
            direction = TranslationDirection.entries.firstOrNull { it.name == prefs.getString(KEY_DIRECTION, null) } ?: defaults.direction,
            typing = prefs.getBoolean(KEY_TYPING, defaults.typing),
            tenses = tenses ?: defaults.tenses,
        )
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_DIRECTION = "direction"
        const val KEY_TYPING = "typing"
        const val KEY_TENSES = "tenses"
    }
}
