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

package app.ouilearn.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.desktop_text_bigger
import app.ouilearn.ui.res.desktop_text_smaller
import app.ouilearn.ui.res.settings_app_size
import app.ouilearn.ui.res.settings_ui_text_size
import app.ouilearn.ui.theme.LARGEST_PAGES
import app.ouilearn.ui.theme.LARGEST_TEXT
import app.ouilearn.ui.theme.LocalPageZoom
import app.ouilearn.ui.theme.SMALLEST_TEXT
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The App text size [steps] sizes up from [scale], or down below zero, in the same 5 % steps and
 * within the same limits as the slider in Settings; zero steps is the default size.
 */
fun steppedTextScale(scale: Float, steps: Int, largest: Float = LARGEST_TEXT): Float {
    val most = largest.percents()
    return if (steps == 0) 1f else (scale.percents().coerceAtMost(most) + steps * 5).coerceIn(SMALLEST_TEXT.percents(), most) / 100f
}

private fun Float.percents() = (this * 100).roundToInt()

/** The largest size there is here: the pages' in a computer's window, and the text's elsewhere. */
@Composable
fun largestAppSize(): Float = if (LocalPageZoom.current != null) LARGEST_PAGES else LARGEST_TEXT

/** The stops between the slider's two ends, 5% apart, where it goes up to [largest]. */
internal fun sizeSteps(largest: Float): Int = (largest.percents() - SMALLEST_TEXT.percents()) / 5 - 1

/** What the size is called: a computer's enlarges more than the text. */
@Composable
fun appSizeName(): StringResource = if (LocalPageZoom.current != null) Res.string.settings_app_size else Res.string.settings_ui_text_size

/**
 * What a page's frame takes for the pinch: the [modifier] that listens for it, the count of
 * [changes] for [TextSizePopup] and the way to [step] the size, which the popup's buttons use too.
 */
class TextSizePinch(val modifier: Modifier, val changes: Int, val step: (Int) -> Unit)

/**
 * Saves steps of the text size with [save]. The first is saved at once. A turn of the wheel brings many
 * more while that one is still being written, and they are then saved together.
 */
internal class TextSizeSteps(private val scope: CoroutineScope, private val largest: Float = LARGEST_TEXT, private val save: suspend (change: (Float) -> Float) -> Unit) {
    private val waiting = mutableListOf<Int>()
    private var saving: Job? = null

    /** Called where [scope] runs, on the screen's thread. */
    fun take(steps: Int) {
        waiting += steps
        if (saving?.isActive == true) return
        saving = scope.launch {
            while (waiting.isNotEmpty()) {
                val all = waiting.toList()
                waiting.clear()
                save { scale -> all.fold(scale) { size, steps -> steppedTextScale(size, steps, largest) } }
            }
        }
    }
}

/** Moves the App text size by a number of steps, up or down below zero, as the slider's steps go. */
@Composable
fun rememberTextSizeStep(): (Int) -> Unit {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val largest = largestAppSize()
    return remember(container, scope, largest) {
        val sizes = TextSizeSteps(scope, largest) { change -> container.settings.update { it.copy(uiTextScale = change(it.uiTextScale)) } }
        sizes::take
    }
}

/**
 * On a tablet's touch screen, a pinch anywhere on the page changes the App text size. A phone
 * keeps two fingers for scrolling alone, where a slip would resize the whole app; a screen reader
 * takes two fingers for its own scrolling; and the desktop window zooms with Ctrl and scrolling.
 * A mouse or a trackpad on any Android device does too ([wheelTextSize]).
 */
@Composable
fun textSizePinch(): TextSizePinch {
    val step = rememberTextSizeStep()
    var changes by remember { mutableIntStateOf(0) }
    fun resize(steps: Int) {
        step(steps)
        changes++
    }
    val modifier = Modifier
        .pinchTextSize(enabled = tabletScreen() && !pointsWithMouse() && !screenReaderOn()) { resize(it) }
        .wheelTextSize(enabled = !pointsWithMouse() && !commandIsMeta()) { resize(it) }
    return TextSizePinch(modifier, changes, step)
}

/** How long the popup stays after the last change, or after the pointer or the focus leaves it. */
private const val SHOWN_MS = 1_600L

/**
 * A small card at the top of the window that names the App text size and shows its value for a
 * moment each time [changes] goes up. A zoom or a pinch on a page changes that setting, which is
 * kept, so the card says which one moved; its own text is at the new size, and the bar shows how far along
 * the setting's range [scale] is. Its − and + buttons [step] it a size at a time from there, and it
 * stays while the pointer is over it or the focus is in it.
 */
@Composable
fun BoxScope.TextSizePopup(changes: Int, scale: Float, step: (Int) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    // Its own buttons' changes, which keep it in view as a pinch's do.
    var own by remember { mutableIntStateOf(0) }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    // A click on a button can leave the focus on it; only the keyboard's focus holds the card, so
    // it still goes once the pointer has left.
    var byKeys by remember { mutableStateOf(true) }
    // Only a change made while it is there shows it: the desktop's screens start afresh with a new
    // English spelling, and the count they bring along was seen already.
    val seen = remember { changes }
    LaunchedEffect(changes, own) {
        if (changes != seen || own != 0) visible = true
    }
    val held = hovered || (focused && byKeys)
    LaunchedEffect(visible, held, changes, own) {
        if (!visible || held) return@LaunchedEffect
        delay(SHOWN_MS)
        visible = false
    }
    fun stepHere(steps: Int) {
        step(steps)
        own++
    }
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(top = 12.dp),
        enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.92f),
        exit = fadeOut(motion.fastEffectsSpec()),
    ) {
        val colors = MaterialTheme.colorScheme
        val least = SMALLEST_TEXT.percents()
        val most = largestAppSize().percents()
        val now = scale.percents().coerceAtMost(most)
        // A surface, so a click between its buttons doesn't reach the page under it.
        Surface(
            color = colors.surfaceContainerHighest,
            shape = MaterialTheme.shapes.large,
            shadowElevation = 6.dp,
            modifier = Modifier
                .hoverable(hover)
                .onFocusChanged { focused = it.hasFocus }
                .onPreviewKeyEvent {
                    byKeys = true
                    false
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) byKeys = false
                        }
                    }
                },
        ) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SizeButton(Icons.Outlined.Remove, stringResource(Res.string.desktop_text_smaller), enabled = now > least) { stepHere(-1) }
                Column(
                    Modifier
                        .widthIn(min = 180.dp)
                        .width(IntrinsicSize.Max)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            stringResource(appSizeName()),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(percent(now / 100.0), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                    LinearProgressIndicator(
                        // From the smallest size the slider in Settings has to the largest.
                        progress = springProgress((now - least).toFloat() / (most - least)),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).clearAndSetSemantics {},
                        trackColor = colors.surfaceContainerLow,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
                SizeButton(Icons.Outlined.Add, stringResource(Res.string.desktop_text_bigger), enabled = now < most) { stepHere(1) }
            }
        }
    }
}

@Composable
private fun SizeButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Tip(label) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label)
        }
    }
}
