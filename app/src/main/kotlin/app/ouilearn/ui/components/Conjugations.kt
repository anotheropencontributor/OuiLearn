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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.Settings
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.animMs

/**
 * Expandable verb conjugation card for [EntryScreen]. Shows the auxiliary and past participle at a
 * glance, and expands to fourteen tenses and moods with audio playback for each person.
 */
@Composable
fun ConjugationSection(
    conjugation: VerbConjugation,
    settings: Settings,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    englishGloss: String? = null,
) {
    var expanded by rememberSaveable(conjugation.infinitive) { mutableStateOf(false) }
    var selectedTense by rememberSaveable(conjugation.infinitive) { mutableStateOf(VerbTense.Present) }
    val auxWord = if (conjugation.auxiliary == VerbAuxiliary.Etre) "être" else "avoir"

    OutlinedCard(modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(if (expanded) R.string.conjugation_hide else R.string.conjugation_show),
                        role = Role.Button,
                    ) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.section_conjugations),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.conjugation_summary, auxWord, conjugation.pastParticiple),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                )
            }
            val animate = LocalAnimations.current
            val ms = animMs(250)
            AnimatedVisibility(
                visible = expanded,
                enter = if (animate) fadeIn(tween(ms)) + expandVertically(tween(ms)) else EnterTransition.None,
                exit = if (animate) fadeOut(tween(ms)) + shrinkVertically(tween(ms)) else ExitTransition.None,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        conjugation.tenses.keys.forEach { tense ->
                            FilterChip(
                                selected = selectedTense == tense,
                                onClick = { selectedTense = tense },
                                label = { Text(tenseLabel(tense)) },
                            )
                        }
                    }
                    val lines = conjugation.tenses[selectedTense].orEmpty()
                    val impersonal = lines.size == 1 && selectedTense != VerbTense.Imperatif
                    val cardFont = LocalCardFont.current
                    val formStyle = ExampleStyle.copy(
                        fontFamily = cardFont,
                        fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                        lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                    )
                    lines.forEachIndexed { idx, line ->
                        if (idx > 0) HorizontalDivider()
                        val translation = app.ouilearn.core.text.EnglishVerbGloss.translate(
                            gloss = englishGloss,
                            tense = selectedTense,
                            personIndex = idx,
                            impersonal = impersonal,
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                fr(line.pronoun),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.42f),
                            )
                            Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(fr(line.form), style = formStyle)
                                if (translation != null) {
                                    Text(
                                        translation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { onSpeak(line.spoken) }) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = stringResource(R.string.action_listen),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun tenseLabel(tense: VerbTense): String = stringResource(
    when (tense) {
        VerbTense.Present -> R.string.tense_present
        VerbTense.PasseCompose -> R.string.tense_passe_compose
        VerbTense.Imparfait -> R.string.tense_imparfait
        VerbTense.FuturProche -> R.string.tense_futur_proche
        VerbTense.FuturSimple -> R.string.tense_futur_simple
        VerbTense.PlusQueParfait -> R.string.tense_plus_que_parfait
        VerbTense.Conditionnel -> R.string.tense_conditionnel
        VerbTense.ConditionnelPasse -> R.string.tense_conditionnel_passe
        VerbTense.FuturAnterieur -> R.string.tense_futur_anterieur
        VerbTense.Subjonctif -> R.string.tense_subjonctif
        VerbTense.SubjonctifPasse -> R.string.tense_subjonctif_passe
        VerbTense.Imperatif -> R.string.tense_imperatif
        VerbTense.PasseRecent -> R.string.tense_passe_recent
        VerbTense.PasseSimple -> R.string.tense_passe_simple
    },
)
