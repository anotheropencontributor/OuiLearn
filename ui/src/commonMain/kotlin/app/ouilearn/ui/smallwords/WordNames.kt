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

package app.ouilearn.ui.smallwords

import androidx.compose.runtime.Composable
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.smallwords.WordKind
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.places_intro
import app.ouilearn.ui.res.words_a_de
import app.ouilearn.ui.res.words_a_de_help
import app.ouilearn.ui.res.words_a_de_rule
import app.ouilearn.ui.res.words_bon_bien
import app.ouilearn.ui.res.words_bon_bien_help
import app.ouilearn.ui.res.words_bon_bien_rule
import app.ouilearn.ui.res.words_ce_cet
import app.ouilearn.ui.res.words_ce_cet_help
import app.ouilearn.ui.res.words_ce_cet_rule
import app.ouilearn.ui.res.words_ce_qui
import app.ouilearn.ui.res.words_ce_qui_help
import app.ouilearn.ui.res.words_ce_qui_rule
import app.ouilearn.ui.res.words_countries_from
import app.ouilearn.ui.res.words_countries_from_help
import app.ouilearn.ui.res.words_countries_in
import app.ouilearn.ui.res.words_countries_in_help
import app.ouilearn.ui.res.words_dans_en
import app.ouilearn.ui.res.words_dans_en_help
import app.ouilearn.ui.res.words_dans_en_rule
import app.ouilearn.ui.res.words_du_de
import app.ouilearn.ui.res.words_du_de_help
import app.ouilearn.ui.res.words_du_de_rule
import app.ouilearn.ui.res.words_kind_joining
import app.ouilearn.ui.res.words_kind_noun
import app.ouilearn.ui.res.words_kind_prepositions
import app.ouilearn.ui.res.words_kind_pronouns
import app.ouilearn.ui.res.words_kind_quality
import app.ouilearn.ui.res.words_le_lui
import app.ouilearn.ui.res.words_le_lui_help
import app.ouilearn.ui.res.words_le_lui_rule
import app.ouilearn.ui.res.words_lequel
import app.ouilearn.ui.res.words_lequel_help
import app.ouilearn.ui.res.words_lequel_rule
import app.ouilearn.ui.res.words_me_te_se
import app.ouilearn.ui.res.words_me_te_se_help
import app.ouilearn.ui.res.words_me_te_se_rule
import app.ouilearn.ui.res.words_none
import app.ouilearn.ui.res.words_order
import app.ouilearn.ui.res.words_order_help
import app.ouilearn.ui.res.words_order_rule
import app.ouilearn.ui.res.words_quel
import app.ouilearn.ui.res.words_quel_help
import app.ouilearn.ui.res.words_quel_rule
import app.ouilearn.ui.res.words_qui_que
import app.ouilearn.ui.res.words_qui_que_help
import app.ouilearn.ui.res.words_qui_que_rule
import app.ouilearn.ui.res.words_tout
import app.ouilearn.ui.res.words_tout_help
import app.ouilearn.ui.res.words_tout_rule
import app.ouilearn.ui.res.words_y_en
import app.ouilearn.ui.res.words_y_en_help
import app.ouilearn.ui.res.words_y_en_rule
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val WordGroup.title: StringResource
    get() = when (this) {
        WordGroup.CountriesIn -> Res.string.words_countries_in
        WordGroup.CountriesFrom -> Res.string.words_countries_from
        WordGroup.DuDe -> Res.string.words_du_de
        WordGroup.MeTeSe -> Res.string.words_me_te_se
        WordGroup.CeCet -> Res.string.words_ce_cet
        WordGroup.Quel -> Res.string.words_quel
        WordGroup.LeLui -> Res.string.words_le_lui
        WordGroup.YEn -> Res.string.words_y_en
        WordGroup.ADe -> Res.string.words_a_de
        WordGroup.QuiQue -> Res.string.words_qui_que
        WordGroup.Order -> Res.string.words_order
        WordGroup.BonBien -> Res.string.words_bon_bien
        WordGroup.Tout -> Res.string.words_tout
        WordGroup.DansEn -> Res.string.words_dans_en
        WordGroup.Lequel -> Res.string.words_lequel
        WordGroup.CeQui -> Res.string.words_ce_qui
    }

/** What the group asks, with an example. */
val WordGroup.help: StringResource
    get() = when (this) {
        WordGroup.CountriesIn -> Res.string.words_countries_in_help
        WordGroup.CountriesFrom -> Res.string.words_countries_from_help
        WordGroup.DuDe -> Res.string.words_du_de_help
        WordGroup.MeTeSe -> Res.string.words_me_te_se_help
        WordGroup.CeCet -> Res.string.words_ce_cet_help
        WordGroup.Quel -> Res.string.words_quel_help
        WordGroup.LeLui -> Res.string.words_le_lui_help
        WordGroup.YEn -> Res.string.words_y_en_help
        WordGroup.ADe -> Res.string.words_a_de_help
        WordGroup.QuiQue -> Res.string.words_qui_que_help
        WordGroup.Order -> Res.string.words_order_help
        WordGroup.BonBien -> Res.string.words_bon_bien_help
        WordGroup.Tout -> Res.string.words_tout_help
        WordGroup.DansEn -> Res.string.words_dans_en_help
        WordGroup.Lequel -> Res.string.words_lequel_help
        WordGroup.CeQui -> Res.string.words_ce_qui_help
    }

/** How to choose the word, in a few sentences. */
internal val WordGroup.rule: StringResource
    get() = when (this) {
        WordGroup.CountriesIn, WordGroup.CountriesFrom -> Res.string.places_intro
        WordGroup.DuDe -> Res.string.words_du_de_rule
        WordGroup.MeTeSe -> Res.string.words_me_te_se_rule
        WordGroup.CeCet -> Res.string.words_ce_cet_rule
        WordGroup.Quel -> Res.string.words_quel_rule
        WordGroup.LeLui -> Res.string.words_le_lui_rule
        WordGroup.YEn -> Res.string.words_y_en_rule
        WordGroup.ADe -> Res.string.words_a_de_rule
        WordGroup.QuiQue -> Res.string.words_qui_que_rule
        WordGroup.Order -> Res.string.words_order_rule
        WordGroup.BonBien -> Res.string.words_bon_bien_rule
        WordGroup.Tout -> Res.string.words_tout_rule
        WordGroup.DansEn -> Res.string.words_dans_en_rule
        WordGroup.Lequel -> Res.string.words_lequel_rule
        WordGroup.CeQui -> Res.string.words_ce_qui_rule
    }

internal val WordKind.title: StringResource
    get() = when (this) {
        WordKind.Prepositions -> Res.string.words_kind_prepositions
        WordKind.BeforeNoun -> Res.string.words_kind_noun
        WordKind.Pronouns -> Res.string.words_kind_pronouns
        WordKind.Joining -> Res.string.words_kind_joining
        WordKind.Quality -> Res.string.words_kind_quality
    }

/** An answer as a button shows it. */
@Composable
internal fun wordLabel(word: String): String = if (word == SmallWordQuestion.NO_WORD) stringResource(Res.string.words_none) else fr(word)
