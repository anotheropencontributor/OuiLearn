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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ChoiceMenu
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LevelFilter
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.saysInstead
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_also_include
import app.ouilearn.ui.res.browse_also_include_help
import app.ouilearn.ui.res.browse_clear_filters
import app.ouilearn.ui.res.browse_filter_level
import app.ouilearn.ui.res.browse_filter_region
import app.ouilearn.ui.res.browse_filter_search
import app.ouilearn.ui.res.browse_filter_status
import app.ouilearn.ui.res.browse_filter_status_help
import app.ouilearn.ui.res.browse_filters
import app.ouilearn.ui.res.browse_filters_count
import app.ouilearn.ui.res.browse_include_verb_forms
import app.ouilearn.ui.res.browse_include_verb_forms_chip
import app.ouilearn.ui.res.browse_include_verb_forms_help
import app.ouilearn.ui.res.browse_kind_all
import app.ouilearn.ui.res.browse_kind_constructions_help
import app.ouilearn.ui.res.browse_kind_expressions_help
import app.ouilearn.ui.res.browse_kind_linking_help
import app.ouilearn.ui.res.browse_kind_shown
import app.ouilearn.ui.res.browse_my_cards
import app.ouilearn.ui.res.browse_remove_filter
import app.ouilearn.ui.res.browse_sort_az
import app.ouilearn.ui.res.browse_sort_best
import app.ouilearn.ui.res.browse_sort_best_help
import app.ouilearn.ui.res.browse_sort_common
import app.ouilearn.ui.res.browse_sort_level
import app.ouilearn.ui.res.browse_sort_order
import app.ouilearn.ui.res.browse_sort_status
import app.ouilearn.ui.res.browse_sort_status_help
import app.ouilearn.ui.res.browse_strict_accents_chip
import app.ouilearn.ui.res.browse_strict_accents_off
import app.ouilearn.ui.res.family_help_browse
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.search_words
import app.ouilearn.ui.res.settings_strict_accents_search
import app.ouilearn.ui.res.settings_strict_accents_search_help
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_known
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_marked
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_new
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.res.study_mode_all
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What stands above the words: with [byLevel] the levels, then the parts with the [counts] of each, and chips for the kind,
 * the family, the order, and each filter in use. The kind and the family are those of [chosen], which the list on the page
 * was made for. With [nothing] found there are no parts to choose between and nothing to sort. Whether the menu of orders
 * is open ([sorting]) is kept by the page, as the choices move into the list when a phone is turned.
 */
@Composable
internal fun ListChoices(
    filter: BrowseFilter,
    chosen: BrowseFilter,
    vm: BrowseViewModel,
    byLevel: Boolean,
    counts: PartCounts?,
    families: Map<FamilyChoice, Int>?,
    strictAccents: Boolean,
    nothing: Boolean,
    sorting: Boolean,
    onSorting: (Boolean) -> Unit,
    onFilters: () -> Unit,
) {
    Column {
        if (byLevel) {
            LevelChips(
                filter.levels.singleOrNull(),
                onPick = vm::onlyLevel,
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
        }
        if (!nothing) {
            ConnectedChoices(
                ListPart.entries.map { part -> ConnectedChoice(stringResource(part.label), part.icon, counts?.of(part)) },
                selected = filter.part.ordinal,
                onSelect = { vm.part(ListPart.entries[it]) },
                padding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp),
                widestCount = WIDEST_COUNT,
            )
        }
        // They wrap, since what is off the edge of a row that scrolls sideways is missed, and a mouse wheel doesn't move it.
        ChipRows(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (chosen.part == ListPart.Expressions) {
                KindChip(chosen.kind, vm::kind)
            }
            if (chosen.families.isNotEmpty()) {
                FamilyChip(chosen.family, chosen.families, families, stringResource(Res.string.family_help_browse), vm::family)
            }
            if (!nothing) {
                SortChip(filter, sorting, onSorting, vm::sort)
            }
            val count = filter.activeCount
            val filters = if (count > 0) stringResource(Res.string.browse_filters_count, count) else stringResource(Res.string.browse_filters)
            ChoiceChip(
                selected = count > 0,
                onClick = { onFilters() },
                label = { Text(filters) },
                // It opens a sheet, and isn't ticked or cleared itself.
                modifier = Modifier.saysInstead {
                    role = Role.Button
                    contentDescription = filters
                    onClick { onFilters(); true }
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            if (strictAccents) {
                ChoiceChip(
                    selected = true,
                    onClick = { vm.setStrictAccents(false) },
                    label = { Text(stringResource(Res.string.browse_strict_accents_chip)) },
                    // A setting, not a filter: the cross turns it off.
                    trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_strict_accents_off), modifier = Modifier.size(16.dp)) },
                )
            }
            if (filter.includeVerbForms) RemovableChip(stringResource(Res.string.browse_include_verb_forms_chip), vm::toggleVerbForms)
            if (filter.customOnly) RemovableChip(stringResource(Res.string.browse_my_cards), vm::toggleCustom)
            filter.statuses.sortedBy { it.ordinal }.forEach { s ->
                key("status:${s.name}") { RemovableChip(statusLabel(s)) { vm.status(s) } }
            }
            filter.levels.sortedBy { it.ordinal }.filterNot { byLevel && filter.levels.size == 1 }.forEach { l ->
                key("level:${l.name}") { RemovableChip(l.name) { vm.level(l) } }
            }
            filter.regions.sortedBy { it.ordinal }.forEach { r ->
                key("region:${r.name}") { RemovableChip(regionLabel(r)) { vm.region(r) } }
            }
            if (chosen.canReset) {
                TextButton(onClick = vm::clearFilters) {
                    Text(stringResource(Res.string.browse_clear_filters))
                }
            }
        }
    }
}

/** A filter in use, which a press takes off the list. */
@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    ChoiceChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
    )
}

@Composable
private fun KindChip(kind: EntryType?, onPick: (EntryType?) -> Unit) {
    Box {
        var showKinds by rememberSaveable { mutableStateOf(false) }
        val name = kindsLabel(kind)
        val description = stringResource(Res.string.browse_kind_shown, name)
        ChoiceChip(
            selected = kind != null,
            onClick = { showKinds = true },
            label = { Text(name) },
            trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.saysInstead {
                role = Role.DropdownList
                contentDescription = description
                onClick { showKinds = true; true }
            },
        )
        ChoiceMenu(
            expanded = showKinds,
            onDismissRequest = { showKinds = false },
            options = listOf(null) + BrowseFilter.expressionKinds,
            selected = kind,
            label = { kindsLabel(it) },
            onSelect = onPick,
            help = { kindHelp(it) },
        )
    }
}

@Composable
private fun SortChip(filter: BrowseFilter, open: Boolean, onOpen: (Boolean) -> Unit, onPick: (BrowseSort) -> Unit) {
    Box {
        val shown = filter.shownSort
        val sortDescription = stringResource(Res.string.browse_sort_order, sortLabel(shown))
        // Marked while the learner's own pick is in use rather than the usual order.
        ChoiceChip(
            selected = filter.sort != null,
            onClick = { onOpen(true) },
            label = { Text(sortLabel(shown)) },
            leadingIcon = {
                Icon(
                    Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            modifier = Modifier.saysInstead {
                role = Role.DropdownList
                contentDescription = sortDescription
                onClick { onOpen(true); true }
            },
        )
        ChoiceMenu(
            expanded = open,
            onDismissRequest = { onOpen(false) },
            // Best match needs something typed to match against.
            options = BrowseSort.entries.filter { it != BrowseSort.BestMatch || filter.searching },
            selected = shown,
            label = { sortLabel(it) },
            onSelect = onPick,
            help = { s ->
                when (s) {
                    BrowseSort.BestMatch -> stringResource(Res.string.browse_sort_best_help)
                    BrowseSort.Status -> stringResource(Res.string.browse_sort_status_help)
                    else -> null
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BrowseFilterSheet(
    filter: BrowseFilter,
    hasCustom: Boolean,
    onStatus: (Status) -> Unit,
    onLevel: (Level) -> Unit,
    onRegion: (Region) -> Unit,
    onToggleCustom: () -> Unit,
    onToggleVerbForms: () -> Unit,
    strictAccents: Boolean,
    onStrictAccents: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.browse_filters),
        heading = {
            // One height with Clear all or without it, so the sheet doesn't jump at the first filter.
            EndOrUnder(
                end = { if (filter.activeCount > 0) TextButton(onClick = onClear) { Text(stringResource(Res.string.browse_clear_filters)) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                reach = 12.dp,
            ) {
                Text(stringResource(Res.string.browse_filters), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
        },
        fullHeight = true,
        margin = 20.dp,
    ) {
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 20.dp, end = 20.dp, bottom = sheetEnd(20.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SheetTitle()

                FilterSection(stringResource(Res.string.browse_filter_status), help = stringResource(Res.string.browse_filter_status_help)) {
                    Status.entries.forEach { s ->
                        ChoiceChip(
                            selected = s in filter.statuses,
                            onClick = { onStatus(s) },
                            label = { Text(statusLabel(s)) },
                            leadingIcon = markedIcon(s, FilterChipDefaults.IconSize),
                        )
                    }
                    if (hasCustom || filter.customOnly) {
                        ChoiceChip(
                            selected = filter.customOnly,
                            onClick = onToggleCustom,
                            label = { Text(stringResource(Res.string.browse_my_cards)) },
                        )
                    }
                }

                FilterSection(stringResource(Res.string.browse_filter_level)) { LevelFilter(filter.levels, onLevel, tick = false) }

                FilterSection(stringResource(Res.string.browse_filter_region)) {
                    listOf(Region.France, Region.Quebec).forEach { r ->
                        ChoiceChip(
                            selected = r in filter.regions,
                            onClick = { onRegion(r) },
                            label = { Text(regionLabel(r)) },
                        )
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterHeading(stringResource(Res.string.browse_also_include))
                    Text(
                        stringResource(Res.string.browse_also_include_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IncludeToggleRow(
                        title = stringResource(Res.string.browse_include_verb_forms),
                        summary = stringResource(Res.string.browse_include_verb_forms_help),
                        checked = filter.includeVerbForms,
                        onToggle = onToggleVerbForms,
                    )
                }

                // A setting, kept through Clear all, so it stands apart from the filters above.
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterHeading(stringResource(Res.string.browse_filter_search))
                    IncludeToggleRow(
                        title = stringResource(Res.string.settings_strict_accents_search),
                        summary = stringResource(Res.string.settings_strict_accents_search_help),
                        checked = strictAccents,
                        onToggle = { onStrictAccents(!strictAccents) },
                    )
                }
            }
        }
    }
}

@Composable
private fun IncludeToggleRow(title: String, summary: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .bleed(8.dp)
            .clip(MaterialTheme.shapes.medium)
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** The name of a group of filters, as Reading's filters have it. */
@Composable
private fun FilterHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, help: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterHeading(title)
        help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ChipRows { content() }
    }
}

/** As wide as a count of cards gets: tens of thousands, in a wide digit. With the verb forms listed too it can be longer, and then takes the room it needs. */
private const val WIDEST_COUNT = 88_888

internal val ListPart.label: StringResource
    get() = when (this) {
        ListPart.All -> Res.string.study_mode_all
        ListPart.Words -> Res.string.search_words
        ListPart.Expressions -> Res.string.search_expressions
    }

internal val ListPart.icon: ImageVector
    get() = when (this) {
        ListPart.All -> Icons.AutoMirrored.Outlined.FormatListBulleted
        ListPart.Words -> Icons.Outlined.Style
        ListPart.Expressions -> Icons.Outlined.FormatQuote
    }

@Composable
private fun kindsLabel(kind: EntryType?) = stringResource(
    when (kind) {
        EntryType.Construction -> Res.string.phrase_constructions_title
        EntryType.Connector -> Res.string.phrase_linking_title
        null -> Res.string.browse_kind_all
        else -> Res.string.phrase_expressions_title
    },
)

@Composable
private fun kindHelp(kind: EntryType?): String? = when (kind) {
    EntryType.Construction -> stringResource(Res.string.browse_kind_constructions_help)
    EntryType.Connector -> stringResource(Res.string.browse_kind_linking_help)
    null -> null
    else -> stringResource(Res.string.browse_kind_expressions_help)
}

@Composable
private fun sortLabel(sort: BrowseSort) = stringResource(
    when (sort) {
        BrowseSort.BestMatch -> Res.string.browse_sort_best
        BrowseSort.Common -> Res.string.browse_sort_common
        BrowseSort.Level -> Res.string.browse_sort_level
        BrowseSort.Alphabetical -> Res.string.browse_sort_az
        BrowseSort.Status -> Res.string.browse_sort_status
    },
)

/** The figure before a status that the learner gave a word themselves, so that « I know it » isn't taken for what the reviews say. */
internal fun markedIcon(status: Status, size: Dp): (@Composable () -> Unit)? = when (status) {
    Status.New, Status.Learning, Status.Known -> null
    Status.Shaky, Status.Mastered, Status.Ignored -> { { Icon(Icons.Outlined.Person, stringResource(Res.string.status_marked), Modifier.size(size)) } }
}

@Composable
fun statusLabel(status: Status) = stringResource(
    when (status) {
        Status.New -> Res.string.status_new
        Status.Learning -> Res.string.status_learning
        Status.Known -> Res.string.status_known
        Status.Shaky -> Res.string.status_shaky
        Status.Mastered -> Res.string.status_mastered
        Status.Ignored -> Res.string.status_ignored
    },
)
