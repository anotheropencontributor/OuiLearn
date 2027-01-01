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

package app.ouilearn.ui.reading

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ouilearn.core.reading.HeardPlace
import app.ouilearn.data.TextSpeeds
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StepSlider
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.interfaceLocale
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.speedLabel
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.listen_busy
import app.ouilearn.ui.res.listen_continue
import app.ouilearn.ui.res.listen_faster
import app.ouilearn.ui.res.listen_from_here
import app.ouilearn.ui.res.listen_next
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.listen_no_voice_help
import app.ouilearn.ui.res.listen_pause
import app.ouilearn.ui.res.listen_previous
import app.ouilearn.ui.res.listen_slower
import app.ouilearn.ui.res.listen_speed_help
import app.ouilearn.ui.res.listen_stop
import app.ouilearn.ui.res.listen_tap
import app.ouilearn.ui.res.listen_tap_word
import app.ouilearn.ui.res.listen_whole
import app.ouilearn.ui.res.reading_paragraph_of
import app.ouilearn.ui.res.settings_text_rate
import app.ouilearn.ui.res.store_backup_later
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The controls under a text that is being read aloud, or what to do when nothing can read it. */
@Composable
internal fun ListeningPanel(ui: ListeningUi, paragraphs: Int, short: Boolean, speed: Float, listening: Listening, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var aimed by remember { mutableStateOf<HeardPlace?>(null) }
    Surface(
        color = colors.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        border = panelOutline(),
        modifier = modifier.fillMaxWidth(),
    ) {
        when {
            ui.quiet -> NoVoice(listening, colors.surfaceContainerHigh)
            short -> Row(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (ui.busy) {
                    Busy(Modifier.weight(1f))
                } else {
                    // The bar is low, and takes the touches of the words over it too. Large text makes both higher.
                    Box(Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Place(aimed?.paragraph ?: ui.at, paragraphs, Modifier.padding(top = Spacing.xs, bottom = 24.dp))
                        ListeningBar(ui, listening, aimed, { aimed = it }, Modifier.matchParentSize().bleed(BAR_ENDS, 0.dp).fillMaxSize(), low = true)
                    }
                }
                Controls(ui, paragraphs, listening, PLAY_LOW)
                Speed(speed, listening)
                Close(listening)
            }
            else -> Column(Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.m)) {
                Spacer(Modifier.height(Spacing.xs))
                PlaceAndEnd(aimed?.paragraph ?: ui.at, paragraphs, speed, listening)
                HintOrBusy(ui)
                ListeningBar(ui, listening, aimed, { aimed = it }, Modifier.bleed(BAR_ENDS, 0.dp).fillMaxWidth().height(48.dp))
                Controls(ui, paragraphs, listening, PLAY, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/** The same for a half of the page of its own, with buttons to find without looking at a phone that stands on a table. */
@Composable
internal fun ListeningHalf(ui: ListeningUi, paragraphs: Int, speed: Float, listening: Listening) {
    var aimed by remember { mutableStateOf<HeardPlace?>(null) }
    if (ui.quiet) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NoVoice(listening, MaterialTheme.colorScheme.surfaceContainerLow) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        val scroll = rememberScrollState()
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = room).padding(horizontal = Spacing.l, vertical = Spacing.m),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                PlaceAndEnd(aimed?.paragraph ?: ui.at, paragraphs, speed, listening)
                Controls(ui, paragraphs, listening, PLAY_LARGE, Modifier.padding(vertical = Spacing.m))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ListeningBar(ui, listening, aimed, { aimed = it }, Modifier.bleed(BAR_ENDS, 0.dp).fillMaxWidth().height(48.dp))
                    HintOrBusy(ui, Alignment.TopCenter)
                }
            }
        }
    }
}

/** Which paragraph is read, with the speed and the cross. With large text they go under it, the cross still at the end of the line. */
@Composable
private fun PlaceAndEnd(at: Int, paragraphs: Int, speed: Float, listening: Listening) {
    Layout(content = {
        Place(at, paragraphs, Modifier)
        Speed(speed, listening)
        Close(listening)
    }) { (place, chip, cross), constraints ->
        val width = constraints.maxWidth
        val end = cross.measure(Constraints())
        val pace = chip.measure(Constraints(maxWidth = width))
        // The cross itself, and not its button, ends where the panel's words do.
        val endAt = width - end.width + Spacing.m.roundToPx()
        val paceAt = endAt - Spacing.xs.roundToPx() - pace.width
        val beside = place.maxIntrinsicWidth(Constraints.Infinity) <= paceAt - Spacing.m.roundToPx()
        val name = place.measure(Constraints(maxWidth = width))
        val row = maxOf(pace.height, end.height, if (beside) name.height else 0)
        // On a line of its own, the place keeps off the edge of the panel as it does beside the cross.
        val top = if (beside) (row - name.height) / 2 else Spacing.s.roundToPx()
        val rowAt = if (beside) 0 else top + name.height
        layout(width, rowAt + row) {
            name.placeRelative(0, top)
            pace.placeRelative(if (beside) paceAt else 0, rowAt + (row - pace.height) / 2)
            end.placeRelative(endAt, rowAt + (row - end.height) / 2)
        }
    }
}

@Composable
private fun HintOrBusy(ui: ListeningUi, align: Alignment = Alignment.TopStart) {
    if (ui.busy) return Busy()
    // Both keep their room, so that the panel stays as high when the voice pauses.
    Box(contentAlignment = align) {
        for ((hint, shown) in listOf(Res.string.listen_tap to ui.playing, Res.string.listen_tap_word to !ui.playing)) {
            Text(
                stringResource(pointerWording(hint)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.hiddenIf(!shown),
            )
        }
    }
}

/** Why nothing is heard, during a call say. */
@Composable
private fun Busy(modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.listen_busy),
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Place(at: Int, paragraphs: Int, modifier: Modifier) {
    Text(stringResource(Res.string.reading_paragraph_of, at + 1, paragraphs), style = MaterialTheme.typography.titleSmall, modifier = modifier)
}

/** Shows how fast texts are read, and opens the slider for it. */
@Composable
private fun Speed(speed: Float, listening: Listening) {
    var open by remember { mutableStateOf(false) }
    val french = interfaceLocale().language == "fr"
    val name = stringResource(Res.string.settings_text_rate)
    Box {
        val now = speedLabel(speed, french)
        ChoiceChip(
            selected = open,
            onClick = { open = true },
            label = { Text(now) },
            modifier = Modifier.semantics { contentDescription = "$name, $now" },
            leadingIcon = { Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            var local by remember(speed) { mutableFloatStateOf(speed) }
            val shown = speedLabel(local, french)
            Column(Modifier.width(264.dp).padding(horizontal = Spacing.l, vertical = Spacing.s)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(shown, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                StepSlider(
                    value = local,
                    steps = TextSpeeds.ALL.size - 2,
                    range = TextSpeeds.ALL.first()..TextSpeeds.ALL.last(),
                    onValueChange = { local = it },
                    onValueChangeFinished = { listening.setSpeed(TextSpeeds.nearest(local)) },
                    modifier = Modifier.semantics {
                        contentDescription = name
                        stateDescription = shown
                    },
                )
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (end in listOf(Res.string.listen_slower, Res.string.listen_faster)) Text(stringResource(end), style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    stringResource(Res.string.listen_speed_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.s),
                )
            }
        }
    }
}

@Composable
private fun Close(listening: Listening) {
    val label = stringResource(Res.string.listen_stop)
    Tip(label) {
        IconButton(onClick = listening::close) { Icon(Icons.Outlined.Close, contentDescription = label) }
    }
}

/** The button that plays, on a panel under the text, on one on a phone on its side, and on half of the page. */
private val PLAY = DpSize(72.dp, 56.dp)
private val PLAY_LOW = DpSize(72.dp, 48.dp)
private val PLAY_LARGE = DpSize(120.dp, 88.dp)

@Composable
private fun Controls(ui: ListeningUi, paragraphs: Int, listening: Listening, play: DpSize, modifier: Modifier = Modifier) {
    // At a keyboard the space bar pauses at once, and the keys on either side go back and forward.
    val focus = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    val keys = LocalPageKeys.current
    LaunchedEffect(Unit) { if (keyboard && runCatching { focus.requestFocus() }.isSuccess) keys?.focusGiven() }
    val large = play == PLAY_LARGE
    val icon = if (large) 44.dp else 28.dp
    val step = if (large) Modifier.size(72.dp) else Modifier
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Step(Icons.Outlined.SkipPrevious, Res.string.listen_previous, enabled = ui.at > 0, step, icon) { listening.moveTo(ui.at - 1) }
        // Without a tip: it would open over the text as the button takes the focus.
        FilledIconButton(
            onClick = { if (ui.playing) listening.pause() else listening.play() },
            modifier = Modifier.size(play).focusRequester(focus),
        ) {
            Icon(
                if (ui.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(if (ui.playing) Res.string.listen_pause else Res.string.listen_continue),
                modifier = Modifier.size(icon),
            )
        }
        Step(Icons.Outlined.SkipNext, Res.string.listen_next, enabled = ui.at < paragraphs - 1, step, icon) { listening.moveTo(ui.at + 1) }
    }
}

@Composable
private fun Step(icon: ImageVector, name: StringResource, enabled: Boolean, modifier: Modifier, size: Dp, onClick: () -> Unit) {
    val label = stringResource(name)
    Tip(label) { IconButton(onClick = onClick, enabled = enabled, modifier = modifier) { Icon(icon, contentDescription = label, modifier = Modifier.size(size)) } }
}

/** Says how to add a French voice, and tries again once the learner is back from the settings. */
@Composable
private fun NoVoice(listening: Listening, ground: Color) {
    val system = rememberSystemSettings()
    var away by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (away) listening.play()
        onPauseOrDispose {}
    }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        // On a small screen with large text the words scroll, so that the buttons stay in reach.
        val scroll = rememberScrollState()
        ScrollCueBox(scroll, ground, Modifier.weight(1f, fill = false), showArrow = false, endsBare = true) {
            Row(Modifier.verticalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.VolumeOff, contentDescription = null)
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(stringResource(Res.string.listen_no_voice), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(system.voiceSteps) + "\n" + stringResource(Res.string.listen_no_voice_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            val open = system.hasSpeechSettings
            FilledTonalButton(
                onClick = {
                    away = open && system.openSpeechSettings()
                    if (!away) listening.play()
                },
                shapes = pressShapes(),
                border = panelOutline(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (open) Res.string.action_open_settings else Res.string.unsaved_retry))
            }
            TextButton(onClick = listening::close, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.store_backup_later)) }
        }
    }
}

/** Reads the text aloud from the page the learner is on. Its spoken name sets it apart from the button of each paragraph. */
@Composable
internal fun ListenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val whole = stringResource(Res.string.listen_whole)
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        border = panelOutline(),
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = whole },
    ) {
        Icon(Icons.Outlined.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.action_listen), Modifier.padding(start = Spacing.s))
    }
}

/**
 * The ground of a paragraph. The [current] one stands out while the text is listened to, and with [onHear], as
 * the voice reads, a tap reads on from any of them. It reaches past the text, so the lines stay where they are.
 */
@Composable
internal fun Modifier.heardGround(current: Boolean, onHear: (() -> Unit)?): Modifier {
    val color = MaterialTheme.colorScheme.secondaryContainer
    val ground by animateColorAsState(color.copy(alpha = if (current) 1f else 0f), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "paragraph ground")
    val shape = MaterialTheme.shapes.medium
    val outline = panelOutline()
    val hear = stringResource(Res.string.listen_from_here)
    return bleed(HEARD_SIDE, HEARD_ABOVE)
        .fillMaxWidth()
        .background(ground, shape)
        .then(if (current && outline != null) Modifier.border(outline, shape) else Modifier)
        .then(
            if (onHear == null) Modifier
            else Modifier.clip(shape).clickable(onClickLabel = hear, role = Role.Button, onClick = onHear).semantics { selected = current },
        )
        .padding(horizontal = HEARD_SIDE, vertical = HEARD_ABOVE)
}

private val HEARD_SIDE = 12.dp

/** Half the space between two paragraphs. */
internal val HEARD_ABOVE = 8.dp
