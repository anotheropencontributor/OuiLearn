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

package app.ouilearn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register

@Composable
fun Tag(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = modifier
            .background(container, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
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

@Composable
fun GenderTag(gender: Gender, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (gender) {
        Gender.Masculine, Gender.MasculinePlural -> colors.primaryContainer to colors.onPrimaryContainer
        Gender.Feminine, Gender.FemininePlural -> colors.tertiaryContainer to colors.onTertiaryContainer
        Gender.Both -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    Tag(genderLabel(gender), container, content, modifier)
}

@Composable
fun registerLabel(register: Register) = stringResource(
    when (register) {
        Register.Formal -> R.string.register_formal
        Register.Neutral -> R.string.register_neutral
        Register.Informal -> R.string.register_informal
        Register.Slang -> R.string.register_slang
        Register.Vulgar -> R.string.register_vulgar
        Register.Literary -> R.string.register_literary
        Register.Technical -> R.string.register_technical
    },
)

@Composable
fun regionLabel(region: Region) = stringResource(
    when (region) {
        Region.All -> R.string.region_all
        Region.France -> R.string.region_france
        Region.Quebec -> R.string.region_quebec
    },
)

@Composable
fun genderLabel(gender: Gender) = stringResource(
    when (gender) {
        Gender.Masculine -> R.string.gender_m
        Gender.Feminine -> R.string.gender_f
        Gender.Both -> R.string.gender_mf
        Gender.MasculinePlural -> R.string.gender_mpl
        Gender.FemininePlural -> R.string.gender_fpl
    },
)

@Composable
fun typeLabel(type: EntryType) = stringResource(
    when (type) {
        EntryType.Word -> R.string.type_word
        EntryType.Expression -> R.string.type_expression
        EntryType.Construction -> R.string.type_construction
        EntryType.Idiom -> R.string.type_idiom
        EntryType.Connector -> R.string.type_connector
    },
)

@Composable
fun levelTitle(level: Level) = stringResource(
    when (level) {
        Level.A1 -> R.string.level_a1
        Level.A2 -> R.string.level_a2
        Level.B1 -> R.string.level_b1
        Level.B2 -> R.string.level_b2
        Level.C1 -> R.string.level_c1
        Level.C2 -> R.string.level_c2
    },
)

@Composable
fun levelSummary(level: Level) = stringResource(
    when (level) {
        Level.A1 -> R.string.level_a1_summary
        Level.A2 -> R.string.level_a2_summary
        Level.B1 -> R.string.level_b1_summary
        Level.B2 -> R.string.level_b2_summary
        Level.C1 -> R.string.level_c1_summary
        Level.C2 -> R.string.level_c2_summary
    },
)
