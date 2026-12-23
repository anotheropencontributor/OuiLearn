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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.plainCharacters
import app.ouilearn.core.text.stripAccents
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.LevelFilter
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StepSlider
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import org.jetbrains.compose.resources.stringResource

/** Tracks whether any setting matched the current search pass without triggering an extra frame. */
class SearchMatch(var any: Boolean = false)

/**
 * While the learner searches Settings, each row checks itself against the query and hides when it
 * doesn't match. A matching row shows which folder it lives in, since folders aren't drawn then.
 */
class SettingsFilter(val query: String, val folder: String, private val match: SearchMatch) {
    private val terms = normalize(query).split(' ').filter { it.isNotEmpty() }

    fun matches(vararg texts: String?): Boolean {
        val haystack = normalize((texts.toList() + folder).filterNotNull().joinToString(" "))
        return terms.all { it in haystack }
    }

    fun markFound() {
        match.any = true
    }

    companion object {
        fun normalize(text: String): String = stripAccents(plainCharacters(text).lowercase())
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
fun SectionHeader(text: String) {
    if (LocalSettingsFilter.current != null) return
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, summary: String? = null, enabled: Boolean = true) {
    if (!visible(title, summary)) return
    ListItem(
        content = { Text(title) },
        colors = RowColors,
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        // Toggleable rather than clickable, so TalkBack says whether the switch is on or off.
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
fun ActionRow(title: String, summary: String? = null, onClick: () -> Unit) {
    if (!visible(title, summary)) return
    ListItem(
        content = { Text(title) },
        colors = RowColors,
        supportingContent = summary?.let { { Text(it) } },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
fun <T> ChoiceRow(
    title: String,
    value: T,
    options: List<T>,
    label: @Composable (T) -> String,
    help: String? = null,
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
        modifier = Modifier.clickable(role = Role.Button) { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                val cueScroll = androidx.compose.foundation.rememberScrollState()
                ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(
                        Modifier
                            .verticalScroll(cueScroll)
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
                                    .selectable(selected = option == value, role = Role.RadioButton) {
                                        open = false
                                        onChange(option)
                                    }
                                    .padding(vertical = 8.dp),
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
        Row {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(shown, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        }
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
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        help?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            all.forEach { item ->
                val on = item in selected
                ChoiceChip(
                    selected = on,
                    onClick = {
                        val next = if (on) selected - item else selected + item
                        if (next.isNotEmpty()) onChange(next)
                    },
                    label = { Text(label(item)) },
                    tick = true,
                )
            }
        }
    }
}

/** The levels to choose among, any number but none, in equal shares of the line. */
@Composable
fun LevelsRow(title: String, selected: Set<Level>, onChange: (Set<Level>) -> Unit) {
    if (!visible(title, Level.entries.joinToString(" ") { it.name })) return
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        LevelFilter(selected, onToggle = { level ->
            val next = if (level in selected) selected - level else selected + level
            if (next.isNotEmpty()) onChange(next)
        })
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
            // Swatches that take several rows leave less than a swatch's width over at the end of
            // each. In the middle of the screen that gap is shared between the two sides; a single
            // row with room to spare starts at the edge, like the rows around it.
            val wraps = (SWATCH_WIDTH + SWATCH_GAP) * choices.size - SWATCH_GAP > maxWidth
            FlowRow(
                Modifier.align(if (wraps) Alignment.TopCenter else Alignment.TopStart).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(SWATCH_GAP),
                verticalArrangement = Arrangement.spacedBy(SWATCH_GAP),
            ) {
                choices.forEach { choice -> Swatch(choice, choice.key == selected) { onSelect(choice.key) } }
            }
        }
    }
}

@Composable
private fun Swatch(choice: ColourChoice, selected: Boolean, onClick: () -> Unit) {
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
        SwatchLabel(choice.label, selected)
    }
}

/** Swatches are this wide: four to a row on most phones. */
private val SWATCH_WIDTH = 76.dp

private val SWATCH_GAP = 4.dp

/** The smallest a swatch's name gets so that a long word fits. */
private const val MIN_LABEL_SP = 9f

/**
 * A swatch's name, on up to two lines. A word is never split: when the longest one is wider than
 * the swatch, as « Framboise » can be with large text, the whole name gets smaller until it fits.
 */
@Composable
private fun SwatchLabel(text: String, selected: Boolean) {
    val label = MaterialTheme.typography.labelMedium
    val base = label.copy(fontWeight = if (selected) FontWeight.Bold else label.fontWeight, textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    val width = with(LocalDensity.current) { SWATCH_WIDTH.roundToPx() }
    val style = remember(text, base, width, measurer) {
        val words = text.split(' ').filter { it.isNotEmpty() }
        fun fits(size: Float) = words.all { word ->
            measurer.measure(word, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width <= width
        }
        var size = if (base.fontSize.isSp) base.fontSize.value else 12f
        while (size > MIN_LABEL_SP && !fits(size)) size -= 0.5f
        base.copy(fontSize = size.sp)
    }
    Text(text, style = style, maxLines = 2)
}

/**
 * Colour sets as small round swatches in one or two lines, for setup's first page, where the full
 * swatches with names would take the page. Each is read out by name; the selected one draws a ring
 * that tightens round it on a spring.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColourDots(choices: List<ColourChoice>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        choices.forEach { choice -> ColourDot(choice, choice.key == selected) { onSelect(choice.key) } }
    }
}

@Composable
private fun ColourDot(choice: ColourChoice, selected: Boolean, onClick: () -> Unit) {
    val animate = app.ouilearn.ui.theme.LocalAnimations.current
    val spatial = if (animate) MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>() else snap()
    val effects = if (animate) MaterialTheme.motionScheme.fastEffectsSpec<Color>() else snap()
    val gap by animateDpAsState(if (selected) 5.dp else 2.dp, spatial, label = "swatch gap")
    val ring by animateDpAsState(if (selected) 2.5.dp else 1.dp, spatial, label = "swatch ring")
    val ringColour by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        effects,
        label = "swatch ring colour",
    )
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = choice.label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .border(ring, ringColour, CircleShape)
                .padding(gap)
                .clip(CircleShape)
                .drawBehind {
                    val (main, second, accent) = choice.colours
                    val half = size.height / 2
                    drawRect(main, size = Size(size.width, half))
                    drawRect(second, topLeft = Offset(0f, half), size = Size(size.width / 2, half))
                    drawRect(accent, topLeft = Offset(size.width / 2, half), size = Size(size.width / 2, half))
                },
        )
    }
}
