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

package app.ouilearn.ui.entry

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.search_show_all
import app.ouilearn.ui.res.section_word_by_word
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * How a word is used beyond its own meaning: the common mistake about it, then the constructions, the
 * linking words, and the expressions it is in. An expression has its words instead.
 */
@Composable
internal fun EntryPhrases(places: EntryPlaces, settings: Settings, onOpenLink: (AppLink) -> Unit) {
    if (!places.hasPhrases(settings)) return
    val shown = places.phrasesFor(settings)
    SelectableText(parts = true) {
        Column(Modifier.fillMaxWidth().padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            RelatedLinks(
                stringResource(Res.string.section_word_by_word),
                places.words.map { AppLink(LinkKind.Word, it.id, it.term) },
                onOpenLink,
            )
            RelatedLinks(
                stringResource(Res.string.mistakes_title),
                places.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) },
                onOpenLink,
            )
            for ((title, type) in KINDS) Phrases(stringResource(title), shown.filter { it.type == type }, settings, onOpenLink)
            Phrases(stringResource(Res.string.phrase_expressions_title), shown.filter { phrase -> KINDS.none { it.second == phrase.type } }, settings, onOpenLink)
        }
    }
}

private fun EntryPlaces.phrasesFor(settings: Settings): List<Entry> =
    phrases.filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }

/** Whether [EntryPhrases] has anything to show. */
internal fun EntryPlaces.hasPhrases(settings: Settings): Boolean = words.isNotEmpty() || mistakes.isNotEmpty() || phrasesFor(settings).isNotEmpty()

private val KINDS = listOf(Res.string.phrase_constructions_title to EntryType.Construction, Res.string.phrase_linking_title to EntryType.Connector)

/** The first few [phrases], and the rest where they stand once asked for: « coup » is in more than forty. */
@Composable
private fun Phrases(title: String, phrases: List<Entry>, settings: Settings, onOpenLink: (AppLink) -> Unit) {
    if (phrases.isEmpty()) return
    var all by rememberSaveable(title) { mutableStateOf(false) }
    // One more line takes no more room than the button that would hide it.
    val whole = all || phrases.size <= FEW + 1
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        (if (whole) phrases else phrases.take(FEW)).forEach { PhraseLine(it, settings) { onOpenLink(AppLink(LinkKind.Word, it.id, it.term)) } }
        if (!whole) {
            TextButton(
                onClick = { all = true },
                shape = MaterialTheme.shapes.extraSmall,
                contentPadding = PaddingValues(vertical = Spacing.s),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.search_show_all, phrases.size)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhraseLine(phrase: Entry, settings: Settings, onOpen: () -> Unit) {
    val presses = remember { MutableInteractionSource() }
    Row(
        Modifier
            .clickable(presses, LocalIndication.current, onClickLabel = stringResource(Res.string.action_open_entry), role = Role.Button, onClick = onOpen)
            .fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    saidInFrench(fr(phrase.shownTerm())),
                    style = ExampleStyle.copy(
                        fontFamily = LocalCardFont.current,
                        fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                        lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                    ),
                )
                if (settings.showRegister && phrase.register != Register.Neutral) RegisterTag(phrase.register)
                RegionTag(phrase.region)
            }
            phrase.en.firstOrNull()?.let {
                Text(en(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Chevron(Modifier.padding(start = 8.dp), presses = presses)
    }
}

/** How many expressions a word's page shows before it is asked for all of them. */
private const val FEW = 3
