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

package app.ouilearn.ui.whichtense

import androidx.compose.runtime.Composable
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.whichtense.StoryTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.TenseKind
import app.ouilearn.core.whichtense.TenseText
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.tenseHint
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.which_tense_conditionnel_passe
import app.ouilearn.ui.res.which_tense_depuis
import app.ouilearn.ui.res.which_tense_etre_avoir
import app.ouilearn.ui.res.which_tense_forms
import app.ouilearn.ui.res.which_tense_futur_anterieur
import app.ouilearn.ui.res.which_tense_futur_conditionnel
import app.ouilearn.ui.res.which_tense_imparfait_passe_compose
import app.ouilearn.ui.res.which_tense_infinitif
import app.ouilearn.ui.res.which_tense_infinitif_passe
import app.ouilearn.ui.res.which_tense_kind_future
import app.ouilearn.ui.res.which_tense_kind_if
import app.ouilearn.ui.res.which_tense_kind_past
import app.ouilearn.ui.res.which_tense_kind_subjunctive
import app.ouilearn.ui.res.which_tense_passe_recent
import app.ouilearn.ui.res.which_tense_passe_simple
import app.ouilearn.ui.res.which_tense_plus_que_parfait
import app.ouilearn.ui.res.which_tense_proche_simple
import app.ouilearn.ui.res.which_tense_quand_futur
import app.ouilearn.ui.res.which_tense_si
import app.ouilearn.ui.res.which_tense_subjonctif_indicatif
import app.ouilearn.ui.res.which_tense_subjonctif_infinitif
import app.ouilearn.ui.res.which_tense_subjonctif_passe
import app.ouilearn.ui.res.which_tense_subjonctif_sens
import app.ouilearn.ui.res.which_tense_with_avoir
import app.ouilearn.ui.res.which_tense_with_etre
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val TenseGroup.title: StringResource
    get() = when (this) {
        TenseGroup.JustDone -> Res.string.which_tense_passe_recent
        TenseGroup.ImparfaitPasseCompose -> Res.string.which_tense_imparfait_passe_compose
        TenseGroup.Depuis -> Res.string.which_tense_depuis
        TenseGroup.EtreAvoir -> Res.string.which_tense_etre_avoir
        TenseGroup.PlusQueParfait -> Res.string.which_tense_plus_que_parfait
        TenseGroup.PasseSimple -> Res.string.which_tense_passe_simple
        TenseGroup.ProcheSimple -> Res.string.which_tense_proche_simple
        TenseGroup.QuandFutur -> Res.string.which_tense_quand_futur
        TenseGroup.FuturConditionnel -> Res.string.which_tense_futur_conditionnel
        TenseGroup.FuturAnterieur -> Res.string.which_tense_futur_anterieur
        TenseGroup.Si -> Res.string.which_tense_si
        TenseGroup.ConditionnelPasse -> Res.string.which_tense_conditionnel_passe
        TenseGroup.SubjonctifIndicatif -> Res.string.which_tense_subjonctif_indicatif
        TenseGroup.SubjonctifInfinitif -> Res.string.which_tense_subjonctif_infinitif
        TenseGroup.SubjonctifSens -> Res.string.which_tense_subjonctif_sens
        TenseGroup.SubjonctifPasse -> Res.string.which_tense_subjonctif_passe
    }

internal val TenseKind.title: StringResource
    get() = when (this) {
        TenseKind.Past -> Res.string.which_tense_kind_past
        TenseKind.Future -> Res.string.which_tense_kind_future
        TenseKind.If -> Res.string.which_tense_kind_if
        TenseKind.Subjunctive -> Res.string.which_tense_kind_subjunctive
    }

/** The contrasts that go together, in the order of the page. */
internal val BY_KIND = TenseKind.entries.map { kind -> kind to TenseGroup.entries.filter { it.kind == kind } }

/** The French name of a tense as it stands inside a sentence or under a form: « imparfait ». */
@Composable
internal fun tenseName(tense: StoryTense): String = when (tense) {
    StoryTense.PasseComposeEtre -> stringResource(Res.string.which_tense_with_etre)
    StoryTense.PasseComposeAvoir -> stringResource(Res.string.which_tense_with_avoir)
    StoryTense.Infinitif -> stringResource(Res.string.which_tense_infinitif)
    StoryTense.InfinitifPasse -> stringResource(Res.string.which_tense_infinitif_passe)
    else -> tense.verb?.let { tenseLabel(it) }.orEmpty().replaceFirstChar(Char::lowercase)
}

/** The same with its short hint in English, for an English interface. */
@Composable
internal fun tenseNameWithHint(tense: StoryTense): String =
    tense.verb?.takeIf { tense != StoryTense.PasseComposeEtre && tense != StoryTense.PasseComposeAvoir }?.let { tenseHint(it) }?.let { "${tenseName(tense)} · $it" } ?: tenseName(tense)

@Composable
internal fun said(text: TenseText): String = fr(if (frenchUi()) text.fr else text.en)

/** Conjugation on the forms of [tense], or null for the infinitif, which has none. */
@Composable
internal fun formsLink(tense: StoryTense): AppLink? =
    tense.verb?.let { AppLink(LinkKind.Conjugation, Practice.tenseKey(listOf(it)), stringResource(Res.string.which_tense_forms), asWritten = true) }
