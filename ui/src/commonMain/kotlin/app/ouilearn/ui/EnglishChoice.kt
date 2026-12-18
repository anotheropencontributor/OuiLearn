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

import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.data.Spelling
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.english_ca
import app.ouilearn.ui.res.english_ca_short
import app.ouilearn.ui.res.english_uk
import app.ouilearn.ui.res.english_uk_short
import app.ouilearn.ui.res.english_us
import app.ouilearn.ui.res.english_us_short
import org.jetbrains.compose.resources.StringResource

/**
 * Which English the app spells in: meanings, lessons, texts and, when the interface is English, the
 * interface itself (`values-en-rUS` and `values-en-rCA`, made from the British `values`). [Default]
 * follows the phone's country. Typed answers count in any spelling whatever is chosen.
 *
 * Kept with the interface language ([LanguageSettings]), because both are read before the first
 * screen is drawn.
 */
enum class EnglishChoice(val country: String, val label: StringResource, val shortLabel: StringResource) {
    Default("", Res.string.english_us, Res.string.english_us_short), // Not offered: it is shown as the spelling it gives (see shown()).
    US("US", Res.string.english_us, Res.string.english_us_short),
    Canada("CA", Res.string.english_ca, Res.string.english_ca_short),
    UK("GB", Res.string.english_uk, Res.string.english_uk_short),
    ;

    val variant: EnglishVariant?
        get() = when (this) {
            Default -> null
            US -> EnglishVariant.US
            Canada -> EnglishVariant.Canada
            UK -> EnglishVariant.UK
        }

    companion object {
        /** The spelling in use now, read by the content loaders ([Spelling]); set where the choice is loaded and saved. */
        val variant: EnglishVariant get() = Spelling.variant

        /** The choices offered, in the order they are listed. */
        val offered = listOf(Canada, US, UK)

        /**
         * The spelling of the phone's country. An English phone language says which country it is
         * for; with another language (a phone in French, say), the phone being in Canada, by its
         * languages or its time zone, means Canadian spelling, as it means Québec French in setup.
         */
        fun system(): EnglishVariant = systemEnglish()

        fun effective(choice: EnglishChoice): EnglishVariant = choice.variant ?: system()

        /** The offered choice that [choice] amounts to: the default shows as the spelling it gives. */
        fun shown(choice: EnglishChoice): EnglishChoice = when (effective(choice)) {
            EnglishVariant.US -> US
            EnglishVariant.Canada -> Canada
            EnglishVariant.UK -> UK
        }

        /** [text] in the chosen spelling. */
        fun spell(text: String): String = Spelling.spell(text)

        /** An entry's meaning from a database row in the chosen spelling; the learner's own cards stay as written. */
        fun gloss(id: String, gloss: String): String = Spelling.gloss(id, gloss)
    }
}

/** The spelling of the phone's country, as [EnglishChoice.system] describes it. */
internal expect fun systemEnglish(): EnglishVariant
