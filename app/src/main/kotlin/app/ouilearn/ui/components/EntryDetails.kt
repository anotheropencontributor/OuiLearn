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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.data.Settings
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.HeadwordStyle
import app.ouilearn.ui.theme.LocalCardFont

@Composable
fun Headword(entry: Entry, settings: Settings, onSpeak: (String) -> Unit, modifier: Modifier = Modifier) {
    val term = entry.termFor(settings.region)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = fr(term),
                style = HeadwordStyle.copy(
                    fontFamily = LocalCardFont.current,
                    fontSize = HeadwordStyle.fontSize * settings.cardTextScale,
                    lineHeight = HeadwordStyle.lineHeight * settings.cardTextScale,
                ),
                modifier = Modifier.weight(1f, fill = false),
            )
            IconButton(onClick = { onSpeak(term) }) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
            }
        }
        EntryTags(entry, settings, centered = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryTags(entry: Entry, settings: Settings, centered: Boolean = false, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val register = entry.registerFor(settings.region)
        entry.genderFor(settings.region)?.let { GenderTag(it) }
        entry.pos?.let { Tag(it, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant) }
        if (settings.showRegister && register != Register.Neutral) RegisterTag(register)
        RegionTag(entry.regionFor(settings.region))
        Tag(entry.level.name, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EntryDetails(
    entry: Entry,
    settings: Settings,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(entry.en.joinToString("; "), style = MaterialTheme.typography.titleLarge)

        if (!note.isNullOrBlank()) {
            Section(stringResource(R.string.section_my_note)) {
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }

        entry.definition?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }

        val headTerm = entry.termFor(settings.region)
        val regional = entry.variants.filter { it.region != Region.All }
            .filter { settings.showOtherRegion || it.region == settings.region }
            .filter { it.term != headTerm }
        // When a word from the other region is shown as its everyday form (char -> voiture), that form
        // is the headword and isn't repeated below.
        val others = (
            entry.variants.filter { it.region == Region.All } +
                entry.synonyms.filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
            ).filter { it.term != headTerm }
        val headIsVariant = headTerm != entry.term

        if (regional.isNotEmpty() || headIsVariant) {
            Section(stringResource(R.string.section_regional)) {
                if (headIsVariant) {
                    AlternativeLine(Alternative(entry.term, entry.register, entry.region, gender = entry.gender), settings, onSpeak)
                }
                regional.forEach { AlternativeLine(it, settings, onSpeak) }
            }
        }
        if (others.isNotEmpty()) {
            Section(stringResource(R.string.section_other_ways)) {
                others.forEach { AlternativeLine(it, settings, onSpeak) }
            }
        }
        if (entry.antonyms.isNotEmpty()) {
            Section(stringResource(R.string.section_opposites)) {
                entry.antonyms.forEach { AlternativeLine(it, settings, onSpeak) }
            }
        }

        val examples = entry.examplesFor(settings.region, settings.showOtherRegion)
        if (settings.showExamples && examples.isNotEmpty()) {
            Section(stringResource(R.string.section_examples)) {
                examples.forEach { example ->
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(top = 8.dp)) {
                            Text(
                                fr(example.fr),
                                style = ExampleStyle.copy(
                                    fontFamily = LocalCardFont.current,
                                    fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                                    lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                                ),
                            )
                            Text(
                                example.en,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (example.region != Region.All) RegionTag(example.region, Modifier.padding(top = 4.dp))
                        }
                        IconButton(onClick = { onSpeak(example.fr) }) {
                            Icon(
                                Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = stringResource(R.string.action_listen),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        entry.notes?.let {
            Section(stringResource(R.string.section_notes)) {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 8.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlternativeLine(alt: Alternative, settings: Settings, onSpeak: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    fr(alt.term),
                    style = ExampleStyle.copy(
                        fontFamily = LocalCardFont.current,
                        fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                        lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                    ),
                )
                alt.gender?.let { GenderTag(it) }
                if (settings.showRegister) alt.register?.let { RegisterTag(it) }
                RegionTag(alt.region)
            }
            alt.note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = { onSpeak(alt.term) }) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(R.string.action_listen),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
