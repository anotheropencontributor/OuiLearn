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

package app.ouilearn.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.FocusSpot
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.regional
import app.ouilearn.ui.components.rowColors
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_matched_form
import app.ouilearn.ui.res.browse_verb_form
import app.ouilearn.ui.res.browse_verb_form_of
import app.ouilearn.ui.res.status_excluded
import org.jetbrains.compose.resources.stringResource

/** What the rows of one list share: the style of their [french], how many lines a meaning may take, and the focus among them. */
@Immutable
internal data class RowLook(val french: TextStyle, val meaningLines: Int, val focused: MutableState<String?>, val openRow: FocusSpot)

/** A row of the word list, [open] while its word shows beside the list. */
@Composable
internal fun ListedRow(
    item: BrowseItem,
    look: RowLook,
    settings: Settings?,
    open: Boolean,
    modifier: Modifier,
    onOpenGrammar: (BrowseItem.Grammar) -> Unit,
    onOpen: (BrowseItem, String) -> Unit,
) {
    when (item) {
        is BrowseItem.Grammar -> {
            val g = item.word
            Column(modifier) {
                // Laid out like a card's row, and opens a page of its own like a card does.
                ListItem(
                    content = { Text(saidInFrench(fr(g.term)), style = look.french) },
                    supportingContent = { Text(en(g.gloss), maxLines = look.meaningLines, overflow = TextOverflow.Ellipsis) },
                    trailingContent = {
                        Text(g.level.name, style = MaterialTheme.typography.labelMedium)
                    },
                    colors = rowColors(open),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.wordRow(item.key, open, look.focused, look.openRow) { onOpenGrammar(item) },
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        is BrowseItem.VerbForm -> {
            Column(modifier) {
                WordMenu(
                    word = { WordMenuState(item.entryId, item.form, canAdd = false, flag = null) },
                    onOpen = { onOpen(item, item.entryId) },
                ) {
                    ListItem(
                        content = {
                            TermAndTags(fr(item.form), look.french) {
                                Tag(
                                    stringResource(Res.string.browse_verb_form),
                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        supportingContent = {
                            Text(
                                stringResource(Res.string.browse_verb_form_of, fr(item.infinitive), en(item.gloss)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        // The verb's level and tags: a form of an excluded verb is excluded too.
                        trailingContent = { RowTags(item.row, settings) },
                        colors = rowColors(open),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.wordRow(item.key, open, look.focused, look.openRow) { onOpen(item, item.entryId) },
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        is BrowseItem.Entry -> {
            val browseRow = item.browseRow
            val row = browseRow.row
            Column(modifier) {
                WordMenu(word = { row.menuState() }, onOpen = { onOpen(item, row.id) }) {
                    ListItem(
                        content = {
                            TermAndTags(fr(row.term), look.french) {
                                // « fin de semaine » and « week-end » have the same meaning beside them.
                                CardTags(region = row.regional() ?: Region.All, gender = Gender.entries.firstOrNull { it.name == row.gender }, onTint = open)
                            }
                        },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(en(browseRow.gloss), maxLines = look.meaningLines, overflow = TextOverflow.Ellipsis)
                                browseRow.matchedForm?.let { form ->
                                    Text(
                                        stringResource(Res.string.browse_matched_form, fr(form)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        },
                        trailingContent = { RowTags(row, settings) },
                        colors = rowColors(open),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.wordRow(item.key, open, look.focused, look.openRow) { onOpen(item, row.id) },
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

/** A press on a row of the list. [focused] is the row with the keyboard focus, and [stepTo] moves it to the one [open] beside the list. */
@Composable
private fun Modifier.wordRow(key: String, open: Boolean, focused: MutableState<String?>, stepTo: FocusSpot, onClick: () -> Unit): Modifier =
    then(if (open) Modifier.semantics { selected = true }.focusSpot(stepTo) else Modifier)
        .onFocusChanged { if (it.isFocused) focused.value = key else if (focused.value == key) focused.value = null }
        .clickable(role = Role.Button, onClick = pressInList(open, onClick))

/** A word and its tags on one line. With large text the tags go under a word they would leave too little room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermAndTags(term: String, style: TextStyle, tags: @Composable () -> Unit) {
    if (largeText()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            // The level and the progress beside it leave little room for a long word.
            WholeText(saidInFrench(term), style)
            tags()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(saidInFrench(term), style = style, modifier = Modifier.weight(1f, fill = false))
            tags()
        }
    }
}

/** A card's level, its progress once started, and Excluded for a word of the region the learner doesn't study. */
@Composable
private fun RowTags(row: EntryRow, settings: Settings?) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(row.level, style = MaterialTheme.typography.labelMedium)
        val s = row.status()
        if (s != Status.New) {
            Tag(
                statusLabel(s),
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant,
                icon = markedIcon(s, with(LocalDensity.current) { 14.sp.toDp() }),
            )
        }
        // The other region's words stay listed; the tag says they're left out of study.
        // Including one on its page clears the tag.
        if (settings?.excludes(row.region, row.priority) == true) {
            Tag(
                stringResource(Res.string.status_excluded),
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
