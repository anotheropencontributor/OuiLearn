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

package app.ouilearn.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ouilearn.core.deck.Level
import app.ouilearn.core.search.SettingsSearch
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.LevelFilter
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StepSlider
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.keepingWhole
import app.ouilearn.ui.components.linesToSize
import app.ouilearn.ui.components.smallestLabel
import app.ouilearn.ui.platform.NotificationPermission
import app.ouilearn.ui.platform.SystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_allow_notifications
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.settings_keep_one
import app.ouilearn.ui.res.settings_reminder_help
import app.ouilearn.ui.res.settings_reminder_help_ahead
import app.ouilearn.ui.res.settings_reminder_help_open
import app.ouilearn.ui.res.settings_reminder_routine
import app.ouilearn.ui.res.settings_reminder_routine_ahead
import app.ouilearn.ui.res.settings_reminder_routine_open
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** Tracks whether any setting matched the current search pass without triggering an extra frame. */
class SearchMatch(var any: Boolean = false)

/**
 * While the learner searches Settings, each row checks itself against the query and hides when it
 * doesn't match. A matching row shows which folder it lives in, since folders aren't drawn then.
 */
class SettingsFilter(val query: String, val folder: String, private val match: SearchMatch) {
    private val search = SettingsSearch(query)

    fun matches(vararg texts: String?): Boolean = search.matches((texts.toList() + folder).filterNotNull())

    fun markFound() {
        match.any = true
    }
}

val LocalSettingsFilter = staticCompositionLocalOf<SettingsFilter?> { null }

/** True when the row should show. While searching, also draws the row's folder name above it. */
@Composable
internal fun visible(title: String, summary: String? = null): Boolean {
    val filter = LocalSettingsFilter.current ?: return true
    if (!filter.matches(title, summary)) return false
    filter.markFound()
    Text(
        filter.folder,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
    return true
}

/**
 * Rows take the colour of whatever they sit on: the page, a pane or a sheet. Material's own list
 * colour is the plain surface, which shows as a darker band on a sheet in the dark theme.
 */
private val RowColors: ListItemColors
    @Composable get() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    if (LocalSettingsFilter.current != null) return
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** [padding] is for a dialog, whose text stands at its edge already. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, summary: String? = null, enabled: Boolean = true, modifier: Modifier = Modifier, padding: PaddingValues = ListItemDefaults.ContentPadding) {
    if (!visible(title, summary)) return
    ListItem(
        content = { Text(title) },
        contentPadding = padding,
        colors = RowColors,
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        // Toggleable rather than clickable, so TalkBack says whether the switch is on or off.
        modifier = modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
fun ActionRow(title: String, summary: String? = null, onClick: () -> Unit) = ActionRow(title, summary, ListItemDefaults.ContentPadding, onClick)

/** [padding] is for a page whose rows stand elsewhere than a settings folder's. */
@Composable
private fun ActionRow(title: String, summary: String?, padding: PaddingValues, onClick: () -> Unit) {
    if (!visible(title, summary)) return
    ListItem(
        content = { Text(title) },
        contentPadding = padding,
        colors = RowColors,
        supportingContent = summary?.let { { Text(it) } },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

/** When the daily reminder comes, on this device and with or without a [routine]. */
@Composable
internal fun reminderHelp(routine: Boolean): String = stringResource(
    when {
        appContainer().remindersNeedApp -> if (routine) Res.string.settings_reminder_routine_open else Res.string.settings_reminder_help_open
        appContainer().remindersSetAhead -> if (routine) Res.string.settings_reminder_routine_ahead else Res.string.settings_reminder_help_ahead
        else -> if (routine) Res.string.settings_reminder_routine else Res.string.settings_reminder_help
    },
)

/** [NotificationPermission.isOff], asked again each time the learner comes back to the page. */
@Composable
internal fun NotificationPermission.isOffNow(): Boolean {
    var seen by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        seen++
        onPauseOrDispose {}
    }
    return key(seen) { isOff() }
}

/** Under a reminder that is on, when the system shows none of the app's: they can be turned off there, or taken back, at any time. */
@Composable
internal fun RemindersOff(permission: NotificationPermission, system: SystemSettings, padding: PaddingValues = ListItemDefaults.ContentPadding) {
    if (permission.isOffNow()) {
        val ask = permission.neverAsked()
        ActionRow(
            stringResource(Res.string.reminder_permission_denied),
            stringResource(if (ask) Res.string.action_allow_notifications else Res.string.action_open_settings),
            padding,
        ) { if (ask) permission.ask() else system.openNotificationSettings() }
    }
}

@Composable
fun <T> ChoiceRow(
    title: String,
    value: T,
    options: List<T>,
    label: @Composable (T) -> String,
    help: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (T) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = label(value)
    val allLabels = options.map { label(it) }.joinToString(" ")
    if (!visible(title, allLabels + " " + help.orEmpty())) return
    ListItem(
        content = { Text(title) },
        colors = RowColors,
        supportingContent = { Text(current) },
        trailingContent = trailing,
        // An arrow stands in the middle of its row, as in every list, and not at the top of a long one.
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable(role = Role.Button) { open = true },
    )
    if (open) {
        AlertDialog(
            modifier = Modifier.arrowsMove(),
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                val cueScroll = androidx.compose.foundation.rememberScrollState()
                val focus = LocalFocusManager.current
                val chosen = remember { FocusRequester() }
                val byKeys = LocalPageKeys.current?.byKeys == true
                LaunchedEffect(Unit) {
                    if (!byKeys) return@LaunchedEffect
                    withFrameNanos {}
                    val _ = runCatching { chosen.requestFocus() }
                }
                ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(
                        Modifier
                            .verticalScroll(cueScroll)
                            // A choice closes the dialog, so the arrows only move the focus.
                            .onKeyEvent { event ->
                                event.isPlainPress() && when (event.key) {
                                    Key.DirectionDown -> focus.moveFocus(FocusDirection.Down)
                                    Key.DirectionUp -> focus.moveFocus(FocusDirection.Up)
                                    else -> false
                                }
                            }
                            .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } }
                            .focusGroup()
                            .selectableGroup(),
                    ) {
                        help?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        options.forEach { option ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .then(if (option == value) Modifier.focusRequester(chosen) else Modifier)
                                    .bleed(Spacing.s)
                                    .clip(MaterialTheme.shapes.medium)
                                    .selectable(selected = option == value, role = Role.RadioButton) {
                                        open = false
                                        onChange(option)
                                    }
                                    .padding(Spacing.s),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = option == value, onClick = null)
                                Text(label(option), Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(Res.string.action_cancel)) } },
        )
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: @Composable (Float) -> String,
    summary: String? = null,
    onChange: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    if (!visible(title, summary)) return
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        val shown = format(local)
        EndOrUnder(
            end = { Text(shown, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) },
            gap = Spacing.s,
            alignment = Alignment.Top,
        ) { Text(title, style = MaterialTheme.typography.bodyLarge) }
        summary?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        StepSlider(
            value = local,
            steps = steps,
            range = range,
            // TalkBack reads the setting's name and its value as shown, not a bare percentage.
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = shown
            },
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipsRow(
    title: String,
    all: List<T>,
    selected: Set<T>,
    label: @Composable (T) -> String,
    help: String? = null,
    onChange: (Set<T>) -> Unit,
) {
    val allLabels = all.map { label(it) }.joinToString(" ")
    if (!visible(title, allLabels + " " + help.orEmpty())) return
    var refused by remember(selected) { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        help?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ChipRows {
            all.forEach { item ->
                val on = item in selected
                ChoiceChip(
                    selected = on,
                    onClick = {
                        val next = if (on) selected - item else selected + item
                        if (next.isNotEmpty()) onChange(next) else refused = true
                    },
                    label = { Text(label(item)) },
                    tick = true,
                )
            }
        }
        KeepOne(refused)
    }
}

/** Why the last one chosen stays, once the learner has tried to take it off. */
@Composable
private fun ColumnScope.KeepOne(shown: Boolean) = Unfold(shown) {
    Text(
        stringResource(Res.string.settings_keep_one),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The levels to choose among, any number but none, in equal shares of the line. */
@Composable
fun LevelsRow(title: String, selected: Set<Level>, onChange: (Set<Level>) -> Unit) {
    if (!visible(title, Level.entries.joinToString(" ") { it.name })) return
    var refused by remember(selected) { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        LevelFilter(selected, onToggle = { level ->
            val next = if (level in selected) selected - level else selected + level
            if (next.isNotEmpty()) onChange(next) else refused = true
        })
        KeepOne(refused)
    }
}

/** A set of colours to pick: [colours] are its main, second and accent colours, for the swatch. */
class ColourChoice(val key: String, val label: String, val colours: List<Color>)

/** Colour sets shown as round swatches, like Android's own wallpaper colour picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColoursRow(title: String, choices: List<ColourChoice>, selected: String, onSelect: (String) -> Unit) {
    if (!visible(title, choices.joinToString(" ") { it.label })) return
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Rows about as long as each other: filled to the edge, the last had one swatch alone in it.
            val fit = ((maxWidth + SWATCH_GAP) / (SWATCH_WIDTH + SWATCH_GAP)).toInt().coerceAtLeast(1)
            val rows = (choices.size + fit - 1) / fit
            val inRow = (choices.size + rows - 1) / rows
            // On a phone the room left over is shared between the two sides. A single row, or a page with
            // much to spare, starts at the edge, like the rows around it.
            val atEdge = rows == 1 || maxWidth - (SWATCH_WIDTH + SWATCH_GAP) * inRow > SWATCH_WIDTH * 2
            FlowRow(
                Modifier.align(if (atEdge) Alignment.TopStart else Alignment.TopCenter).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(SWATCH_GAP),
                verticalArrangement = Arrangement.spacedBy(SWATCH_GAP),
                maxItemsInEachRow = inRow,
            ) {
                // One size for every name, set by the longest word at its boldest.
                val label = MaterialTheme.typography.labelMedium
                val size = label.copy(fontWeight = FontWeight.Bold).keepingWhole(choices.joinToString(" ") { it.label }, SWATCH_WIDTH).fontSize
                choices.forEach { choice -> Swatch(choice, choice.key == selected, size) { onSelect(choice.key) } }
            }
        }
    }
}

@Composable
private fun Swatch(choice: ColourChoice, selected: Boolean, nameSize: TextUnit, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier
            .width(SWATCH_WIDTH)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(52.dp)
                .border(if (selected) 3.dp else 1.dp, ring, CircleShape)
                .padding(if (selected) 6.dp else 4.dp)
                .clip(CircleShape)
                .drawBehind {
                    // The main colour on top, the second and the accent below, as in Android's picker.
                    val (main, second, accent) = choice.colours
                    val half = size.height / 2
                    drawRect(main, size = Size(size.width, half))
                    drawRect(second, topLeft = Offset(0f, half), size = Size(size.width / 2, half))
                    drawRect(accent, topLeft = Offset(size.width / 2, half), size = Size(size.width / 2, half))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier.size(24.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                }
            }
        }
        SwatchLabel(choice.label, selected, nameSize)
    }
}

/** Swatches are this wide: four to a row on most phones. */
private val SWATCH_WIDTH = 76.dp

private val SWATCH_GAP = 4.dp

/** The smallest a swatch's name gets so that a long word fits, and with large text smaller still. */
private val MIN_LABEL = 9.sp

/**
 * A swatch's name, on up to two lines. A word is never split or cut: when the longest one is wider than
 * the swatch, as « Framboise » can be with large text, the names get smaller until it fits.
 * [size] is the largest that does.
 */
@Composable
private fun SwatchLabel(text: String, selected: Boolean, size: TextUnit) {
    val label = MaterialTheme.typography.labelMedium
    val base = label.copy(fontWeight = if (selected) FontWeight.Bold else label.fontWeight, textAlign = TextAlign.Center)
    val min = minOf(MIN_LABEL.value, smallestLabel().value).sp
    Text(text, style = base.linesToSize(), maxLines = 2, autoSize = WholeWords(min = min, max = size))
}
