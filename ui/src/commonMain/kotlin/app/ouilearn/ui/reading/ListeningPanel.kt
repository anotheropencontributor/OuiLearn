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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.listen_busy
import app.ouilearn.ui.res.listen_from_here
import app.ouilearn.ui.res.listen_next
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.listen_no_voice_help
import app.ouilearn.ui.res.listen_pause
import app.ouilearn.ui.res.listen_previous
import app.ouilearn.ui.res.listen_slow
import app.ouilearn.ui.res.listen_stop
import app.ouilearn.ui.res.listen_tap
import app.ouilearn.ui.res.listen_whole
import app.ouilearn.ui.res.reading_paragraph_of
import app.ouilearn.ui.res.store_backup_later
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
/** The controls under a text that is being read aloud, or what to do when nothing can read it. */
@Composable
internal fun ListeningPanel(ui: ListeningUi, paragraphs: Int, short: Boolean, listening: Listening, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        border = panelOutline(),
        modifier = modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp),
    ) {
        when {
            ui.quiet -> NoVoice(listening)
            short -> Row(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (ui.busy) Busy(Modifier.weight(1f)) else Place(ui, paragraphs, Modifier.weight(1f))
                Controls(ui, paragraphs, listening, short)
                Slow(ui, listening)
                Close(listening)
            }
            else -> Column(Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.m)) {
                // With large text Slow and the cross go under the place, which would break in the middle of a word beside them.
                FlowRow(Modifier.fillMaxWidth().padding(top = Spacing.xs), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Place(ui, paragraphs, Modifier)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Slow(ui, listening)
                        Close(listening, Modifier.offset(x = Spacing.m))
                    }
                }
                if (ui.busy) Busy() else Text(stringResource(pointerWording(Res.string.listen_tap)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = springProgress((ui.at + 1f) / paragraphs),
                    modifier = Modifier.padding(top = Spacing.m).fillMaxWidth().height(6.dp).clip(CircleShape).clearAndSetSemantics {},
                    trackColor = colors.surfaceContainerHighest,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Controls(ui, paragraphs, listening, short, Modifier.padding(top = Spacing.s).align(Alignment.CenterHorizontally))
            }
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
private fun Place(ui: ListeningUi, paragraphs: Int, modifier: Modifier) {
    Text(stringResource(Res.string.reading_paragraph_of, ui.at + 1, paragraphs), style = MaterialTheme.typography.titleSmall, modifier = modifier)
}

@Composable
private fun Slow(ui: ListeningUi, listening: Listening) {
    ChoiceChip(selected = ui.slow, onClick = { listening.setSlow(!ui.slow) }, label = { Text(stringResource(Res.string.listen_slow)) })
}

@Composable
private fun Close(listening: Listening, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.listen_stop)
    Tip(label) {
        IconButton(onClick = listening::close, modifier = modifier) { Icon(Icons.Outlined.Close, contentDescription = label) }
    }
}

@Composable
private fun Controls(ui: ListeningUi, paragraphs: Int, listening: Listening, short: Boolean, modifier: Modifier = Modifier) {
    // At a keyboard the space bar pauses at once, and the keys on either side go back and forward.
    val focus = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    LaunchedEffect(Unit) { if (keyboard) { val _ = runCatching { focus.requestFocus() } } }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Step(Icons.Outlined.SkipPrevious, Res.string.listen_previous, enabled = ui.at > 0) { listening.moveTo(ui.at - 1) }
        // Without a tip: it would open over the text as the button takes the focus.
        FilledIconButton(
            onClick = { if (ui.playing) listening.pause() else listening.play() },
            modifier = Modifier.size(width = 72.dp, height = if (short) 48.dp else 56.dp).focusRequester(focus),
        ) {
            Icon(
                if (ui.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(if (ui.playing) Res.string.listen_pause else Res.string.action_listen),
                modifier = Modifier.size(28.dp),
            )
        }
        Step(Icons.Outlined.SkipNext, Res.string.listen_next, enabled = ui.at < paragraphs - 1) { listening.moveTo(ui.at + 1) }
    }
}

@Composable
private fun Step(icon: ImageVector, name: StringResource, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(name)
    Tip(label) { IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp)) } }
}

/** Says how to add a French voice, and tries again once the learner is back from the settings. */
@Composable
private fun NoVoice(listening: Listening) {
    val system = rememberSystemSettings()
    var away by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (away) listening.play()
        onPauseOrDispose {}
    }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        // On a small screen with large text the words scroll, so that the buttons stay in reach.
        val scroll = rememberScrollState()
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerHigh, Modifier.weight(1f, fill = false), showArrow = false) {
            Row(Modifier.verticalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.VolumeOff, contentDescription = null)
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(stringResource(Res.string.listen_no_voice), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(pointerWording(Res.string.listen_no_voice_help)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            val open = system.hasSpeechSettings
            FilledTonalButton(
                onClick = { if (open) away = system.openSpeechSettings() else listening.play() },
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

/** A paragraph while the text is read aloud: the [current] one stands out, and a tap reads on from any of them. */
@Composable
internal fun HeardParagraph(french: String, footnote: String?, english: String?, current: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val ground by animateColorAsState(colors.secondaryContainer.copy(alpha = if (current) 1f else 0f), spec, label = "paragraph ground")
    val ink by animateColorAsState(if (current) colors.onSecondaryContainer else colors.onSurface, spec, label = "paragraph ink")
    val small = if (current) colors.onSecondaryContainer else colors.onSurfaceVariant
    val shape = MaterialTheme.shapes.medium
    val outline = panelOutline()
    Column(
        // The panel reaches past the text, so the lines stay where they are as the voice moves on.
        Modifier
            .bleed(HEARD_SIDE, HEARD_ABOVE)
            .fillMaxWidth()
            .clip(shape)
            .background(ground)
            .then(if (current && outline != null) Modifier.border(outline, shape) else Modifier)
            .clickable(onClickLabel = stringResource(Res.string.listen_from_here), role = Role.Button, onClick = onClick)
            .semantics { selected = current }
            .padding(horizontal = HEARD_SIDE, vertical = HEARD_ABOVE),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(fr(french), style = readerStyle(), color = ink)
        footnote?.let { Text(fr(it), style = footnoteStyle(), color = small) }
        english?.let { Text(en(it), style = MaterialTheme.typography.bodyMedium, color = small) }
    }
}

private val HEARD_SIDE = 12.dp

/** Half the space between two paragraphs. */
private val HEARD_ABOVE = 8.dp
