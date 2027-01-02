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

package app.ouilearn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.practice.Aside
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.aside_easier
import app.ouilearn.ui.res.aside_harder
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.gender_f
import app.ouilearn.ui.res.gender_fpl
import app.ouilearn.ui.res.gender_m
import app.ouilearn.ui.res.gender_mf
import app.ouilearn.ui.res.gender_mpl
import app.ouilearn.ui.res.level_a1
import app.ouilearn.ui.res.level_a1_summary
import app.ouilearn.ui.res.level_a2
import app.ouilearn.ui.res.level_a2_summary
import app.ouilearn.ui.res.level_b1
import app.ouilearn.ui.res.level_b1_summary
import app.ouilearn.ui.res.level_b2
import app.ouilearn.ui.res.level_b2_summary
import app.ouilearn.ui.res.level_c1
import app.ouilearn.ui.res.level_c1_summary
import app.ouilearn.ui.res.level_c2
import app.ouilearn.ui.res.level_c2_summary
import app.ouilearn.ui.res.pos_abbreviation_hint
import app.ouilearn.ui.res.pos_adjective_hint
import app.ouilearn.ui.res.pos_adjective_phrase_hint
import app.ouilearn.ui.res.pos_adverb_hint
import app.ouilearn.ui.res.pos_adverb_phrase_hint
import app.ouilearn.ui.res.pos_concession_hint
import app.ouilearn.ui.res.pos_conjunction_hint
import app.ouilearn.ui.res.pos_conjunction_phrase_hint
import app.ouilearn.ui.res.pos_correlation_hint
import app.ouilearn.ui.res.pos_determiner_hint
import app.ouilearn.ui.res.pos_impersonal_phrase_hint
import app.ouilearn.ui.res.pos_negation_hint
import app.ouilearn.ui.res.pos_noun_hint
import app.ouilearn.ui.res.pos_numeral_hint
import app.ouilearn.ui.res.pos_phrase_hint
import app.ouilearn.ui.res.pos_preposition_hint
import app.ouilearn.ui.res.pos_preposition_phrase_hint
import app.ouilearn.ui.res.pos_pronominal_verb_hint
import app.ouilearn.ui.res.pos_pronoun_hint
import app.ouilearn.ui.res.pos_set_phrase_hint
import app.ouilearn.ui.res.pos_structure_hint
import app.ouilearn.ui.res.pos_verb_hint
import app.ouilearn.ui.res.pos_verb_phrase_hint
import app.ouilearn.ui.res.region_all
import app.ouilearn.ui.res.region_france
import app.ouilearn.ui.res.region_quebec
import app.ouilearn.ui.res.register_formal
import app.ouilearn.ui.res.register_formal_hint
import app.ouilearn.ui.res.register_informal
import app.ouilearn.ui.res.register_informal_hint
import app.ouilearn.ui.res.register_literary
import app.ouilearn.ui.res.register_neutral
import app.ouilearn.ui.res.register_neutral_hint
import app.ouilearn.ui.res.register_slang
import app.ouilearn.ui.res.register_slang_hint
import app.ouilearn.ui.res.register_technical
import app.ouilearn.ui.res.register_vulgar
import app.ouilearn.ui.res.study_new
import app.ouilearn.ui.res.type_connector
import app.ouilearn.ui.res.type_construction
import app.ouilearn.ui.res.type_expression
import app.ouilearn.ui.res.type_sentence
import app.ouilearn.ui.res.type_word
import app.ouilearn.ui.res.word_my_card
import app.ouilearn.ui.theme.LocalAccents
import org.jetbrains.compose.resources.stringResource

/** Over a question that was missed in this round and is back. */
@Composable
fun AgainTag() = Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)

@Composable
fun Tag(text: String, container: Color, content: Color, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) {
    Row(
        modifier.background(container, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        icon?.invoke()
        Text(text, style = MaterialTheme.typography.labelMedium, color = content)
    }
}

/** Where the question on the page comes from when it isn't of the learner's level. [Ask] marks it, and [AnswerPanel] says so when a harder one is missed. */
val LocalAside = compositionLocalOf<Aside?> { null }

/** The mark of a question from the level below or above, in words and in the grey of the other tags: neither is good or bad. */
@Composable
fun AsideTag(aside: Aside) {
    Tag(
        stringResource(if (aside.harder) Res.string.aside_harder else Res.string.aside_easier, aside.level.name),
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * A card's tags, for a row that wraps. They come in the same order wherever a card is shown: whether it is
 * [new], its [level], where and how it is said, and then what kind of word it is. [onTint] is for a list's open row.
 */
@Composable
fun CardTags(
    new: Boolean = false,
    level: Level? = null,
    region: Region = Region.All,
    register: Register? = null,
    gender: Gender? = null,
    pos: String? = null,
    type: EntryType? = null,
    own: Boolean = false,
    onTint: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    if (new) Tag(stringResource(Res.string.study_new), colors.primaryContainer, colors.onPrimaryContainer)
    level?.let { Tag(it.name, colors.surfaceContainerHighest, colors.onSurfaceVariant) }
    RegionTag(region)
    register?.let { RegisterTag(it) }
    gender?.let { GenderTag(it, onTint = onTint) }
    pos?.let { PosTag(it) }
    type?.let { Tag(typeLabel(it), colors.surfaceContainerHighest, colors.onSurfaceVariant) }
    if (own) Tag(stringResource(Res.string.word_my_card), colors.surfaceContainerHighest, colors.onSurfaceVariant)
}

/** A card's part of speech: the French name, with a short English one after it in the English interface. */
@Composable
fun PosTag(pos: String, modifier: Modifier = Modifier) {
    Tag(posLabel(pos), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, modifier)
}

@Composable
fun posLabel(pos: String): String = posHint(pos)?.let { "$pos · $it" } ?: pos

@Composable
private fun posHint(pos: String): String? {
    if (frenchUi()) return null
    val res = when (PartOfSpeech.of(pos) ?: return null) {
        PartOfSpeech.Noun -> Res.string.pos_noun_hint
        PartOfSpeech.Adjective -> Res.string.pos_adjective_hint
        PartOfSpeech.Verb -> Res.string.pos_verb_hint
        PartOfSpeech.PronominalVerb -> Res.string.pos_pronominal_verb_hint
        PartOfSpeech.Adverb -> Res.string.pos_adverb_hint
        PartOfSpeech.Numeral -> Res.string.pos_numeral_hint
        PartOfSpeech.Pronoun -> Res.string.pos_pronoun_hint
        PartOfSpeech.Determiner -> Res.string.pos_determiner_hint
        PartOfSpeech.Preposition -> Res.string.pos_preposition_hint
        PartOfSpeech.Conjunction -> Res.string.pos_conjunction_hint
        // The same word in English.
        PartOfSpeech.Interjection -> return null
        PartOfSpeech.Abbreviation -> Res.string.pos_abbreviation_hint
        PartOfSpeech.Negation -> Res.string.pos_negation_hint
        PartOfSpeech.Correlation -> Res.string.pos_correlation_hint
        PartOfSpeech.Concession -> Res.string.pos_concession_hint
        PartOfSpeech.Structure -> Res.string.pos_structure_hint
        PartOfSpeech.SetPhrase -> Res.string.pos_set_phrase_hint
        PartOfSpeech.Phrase -> Res.string.pos_phrase_hint
        PartOfSpeech.VerbPhrase -> Res.string.pos_verb_phrase_hint
        PartOfSpeech.AdverbPhrase -> Res.string.pos_adverb_phrase_hint
        PartOfSpeech.AdjectivePhrase -> Res.string.pos_adjective_phrase_hint
        PartOfSpeech.PrepositionPhrase -> Res.string.pos_preposition_phrase_hint
        PartOfSpeech.ConjunctionPhrase -> Res.string.pos_conjunction_phrase_hint
        PartOfSpeech.ImpersonalPhrase -> Res.string.pos_impersonal_phrase_hint
    }
    return stringResource(res)
}

@Composable
fun RegisterTag(register: Register, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (register) {
        Register.Formal, Register.Literary -> colors.primaryContainer to colors.onPrimaryContainer
        Register.Neutral, Register.Technical -> colors.surfaceContainerHighest to colors.onSurfaceVariant
        Register.Informal -> colors.secondaryContainer to colors.onSecondaryContainer
        Register.Slang, Register.Vulgar -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Tag(registerLabel(register), container, content, modifier)
}

@Composable
fun RegionTag(region: Region, modifier: Modifier = Modifier) {
    if (region == Region.All) return
    Tag(
        regionLabel(region),
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.onSurfaceVariant,
        modifier,
    )
}

/** The region a row of a word list belongs to, or null for a word both regions use. */
fun EntryRow.regional(): Region? = Region.entries.firstOrNull { it.name == region && it != Region.All }

/** [onTint] is for the ground of a list's open row, which a tag in the theme's own colours wouldn't stand out from. */
@Composable
fun GenderTag(gender: Gender, modifier: Modifier = Modifier, onTint: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val plain = colors.surface to colors.onSurface
    val (container, content) = when (gender) {
        Gender.Masculine, Gender.MasculinePlural -> if (onTint) plain else colors.primaryContainer to colors.onPrimaryContainer
        Gender.Feminine, Gender.FemininePlural -> LocalAccents.current.let { it.feminine to it.onFeminine }
        Gender.Both -> if (onTint) plain else colors.secondaryContainer to colors.onSecondaryContainer
    }
    Tag(genderLabel(gender), container, content, modifier)
}

/** The French name of a register, with a short English one after it in the English interface, as [posLabel] has. */
@Composable
fun registerLabel(register: Register): String = registerHint(register)?.let { "${registerName(register)} · $it" } ?: registerName(register)

@Composable
private fun registerHint(register: Register): String? {
    if (frenchUi()) return null
    val res = when (register) {
        Register.Formal -> Res.string.register_formal_hint
        Register.Neutral -> Res.string.register_neutral_hint
        Register.Informal -> Res.string.register_informal_hint
        Register.Slang -> Res.string.register_slang_hint
        // Nearly the same words in English.
        Register.Vulgar, Register.Literary, Register.Technical -> return null
    }
    return stringResource(res)
}

@Composable
private fun registerName(register: Register) = stringResource(
    when (register) {
        Register.Formal -> Res.string.register_formal
        Register.Neutral -> Res.string.register_neutral
        Register.Informal -> Res.string.register_informal
        Register.Slang -> Res.string.register_slang
        Register.Vulgar -> Res.string.register_vulgar
        Register.Literary -> Res.string.register_literary
        Register.Technical -> Res.string.register_technical
    },
)

@Composable
fun regionLabel(region: Region) = stringResource(
    when (region) {
        Region.All -> Res.string.region_all
        Region.France -> Res.string.region_france
        Region.Quebec -> Res.string.region_quebec
    },
)

@Composable
fun genderLabel(gender: Gender) = stringResource(
    when (gender) {
        Gender.Masculine -> Res.string.gender_m
        Gender.Feminine -> Res.string.gender_f
        Gender.Both -> Res.string.gender_mf
        Gender.MasculinePlural -> Res.string.gender_mpl
        Gender.FemininePlural -> Res.string.gender_fpl
    },
)

@Composable
fun typeLabel(type: EntryType) = stringResource(
    when (type) {
        EntryType.Word -> Res.string.type_word
        EntryType.Expression, EntryType.Idiom -> Res.string.type_expression
        EntryType.Construction -> Res.string.type_construction
        EntryType.Connector -> Res.string.type_connector
        EntryType.Sentence -> Res.string.type_sentence
    },
)

@Composable
fun levelTitle(level: Level) = stringResource(
    when (level) {
        Level.A1 -> Res.string.level_a1
        Level.A2 -> Res.string.level_a2
        Level.B1 -> Res.string.level_b1
        Level.B2 -> Res.string.level_b2
        Level.C1 -> Res.string.level_c1
        Level.C2 -> Res.string.level_c2
    },
)

@Composable
fun levelSummary(level: Level) = stringResource(
    when (level) {
        Level.A1 -> Res.string.level_a1_summary
        Level.A2 -> Res.string.level_a2_summary
        Level.B1 -> Res.string.level_b1_summary
        Level.B2 -> Res.string.level_b2_summary
        Level.C1 -> Res.string.level_c1_summary
        Level.C2 -> Res.string.level_c2_summary
    },
)
