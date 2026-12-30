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

package app.ouilearn.ui.onboarding

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.components.CHOSEN_OUTLINE
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.SHEET_MARGIN
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.linesToSize
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.first

/** From this width a page of setup has two columns: what it is about, and its choices with the button. */
private val TWO_COLUMNS = 840.dp
private val COLUMN = 520.dp

/** The tallest a page grows on a tablet, about a large phone, so its button isn't far from what it is about. */
private val TALLEST = 840.dp

/** The page's edge on a phone, as everywhere else in the app. */
internal val SETUP_EDGE = Spacing.l

/** How much taller each choice is on a tall page, so that not all of the room to spare goes between them. */
internal val LocalChoiceRoom = compositionLocalOf { 0.dp }

/** The titles after the first page's « Bienvenue », which is larger still. */
internal val setupTitle: TextStyle
    @Composable get() = MaterialTheme.typography.headlineMedium.copy(fontSize = 34.sp, lineHeight = 40.sp)

/**
 * A page of setup: [about] says what it is for, then its [choices], over its button and what stands with it
 * ([foot]). The first two scroll when they are taller than the page. Each is told whether the page is in two
 * columns. On a page of one, a [note] stands under the button, with room for each of [notes], and at least
 * [gap] is over the choices.
 */
@Composable
internal fun SetupColumns(
    about: @Composable ColumnScope.(twoColumns: Boolean) -> Unit,
    foot: @Composable ColumnScope.() -> Unit,
    note: String? = null,
    notes: List<String> = emptyList(),
    gap: Dp = Spacing.xl,
    choices: @Composable ColumnScope.(twoColumns: Boolean) -> Unit,
) {
    if (LocalPageWindow.current != null) {
        Column(Modifier.padding(bottom = SHEET_MARGIN), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            // The margin is inside what scrolls, so that the scroll bar stands in it and not on the page.
            Scrolling(Modifier.weight(1f, fill = false), edge = SETUP_EDGE) {
                about(false)
                Spacer(Modifier.height(gap))
                choices(false)
            }
            Column(Modifier.padding(horizontal = SETUP_EDGE)) { foot() }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (LocalWideLayout.current && maxWidth >= TWO_COLUMNS) {
            val columns = rememberFoldColumns(Spacing.xxl * 2)
            Row(
                Modifier.widthIn(max = COLUMN * 2 + Spacing.xxl * 4).padding(horizontal = Spacing.xxl, vertical = Spacing.s).then(columns.modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(columns.gap),
            ) {
                Scrolling(Modifier.weight(columns.first)) { about(true) }
                Column(Modifier.weight(columns.second)) {
                    Scrolling(Modifier.weight(1f, fill = false)) { choices(true) }
                    Column(Modifier.padding(top = Spacing.xl)) { foot() }
                }
            }
        } else {
            SetupColumn(foot, note, notes) {
                about(false)
                SetupGap(gap)
                choices(false)
            }
        }
    }
}

/**
 * A page in one column, from the top down to its button. What the page has to spare goes evenly to the
 * [SetupGap]s in [content] and the one over the button, and half as much to the top.
 */
@Composable
internal fun SetupColumn(
    foot: @Composable ColumnScope.() -> Unit,
    note: String? = null,
    notes: List<String> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val height = maxHeight
        Column(Modifier.setupPage()) {
            val scroll = rememberScrollState()
            val noteScrolls = note != null && scrollsAt(height, scroll, notes.ifEmpty { listOf(note) })
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth(), endsBare = true) {
                BoxWithConstraints {
                    val page = maxHeight
                    CompositionLocalProvider(LocalChoiceRoom provides ((height - ROOMY) / 8).coerceIn(0.dp, 24.dp)) {
                        Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = page).padding(horizontal = SETUP_EDGE)) {
                            Spacer(Modifier.height(Spacing.s))
                            Spacer(Modifier.weight(0.5f))
                            content()
                            if (note != null && noteScrolls) SetupNote(note, Modifier.padding(top = Spacing.xl), notes)
                            Spacer(Modifier.height(Spacing.m))
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Column(
                Modifier.padding(start = SETUP_EDGE, end = SETUP_EDGE, top = Spacing.m, bottom = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                foot()
                if (note != null && !noteScrolls) SetupNote(note, room = notes)
            }
        }
    }
}

/** From this height a page has room to spare. */
private val ROOMY = 700.dp

/** The whole page on a phone, however tall it is, and about a phone's size in the middle of a tablet. */
@Composable
internal fun Modifier.setupPage(): Modifier =
    widthIn(max = FocusWidth).heightIn(max = if (LocalWideLayout.current) TALLEST else Dp.Unspecified).fillMaxSize()

/** Between two parts of a page: [least], and wider where the page has room to spare. */
@Composable
internal fun ColumnScope.SetupGap(least: Dp = Spacing.xl) {
    Spacer(Modifier.height(least))
    Spacer(Modifier.weight(1f))
}

@Composable
private fun Scrolling(modifier: Modifier, edge: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, modifier, endsBare = true) {
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = edge), content = content)
    }
}

/**
 * Whether a page [height] tall has to scroll. Then its note goes into what scrolls, so that it doesn't take
 * room at the foot. The page may fit once the note is there, so the answer holds until the page is taller, or
 * has another of the [notes] it keeps room for.
 */
@Composable
internal fun scrollsAt(height: Dp, scroll: ScrollState, notes: List<String>): Boolean {
    val density = LocalDensity.current
    var tooLow by remember(density, notes) { mutableStateOf(0.dp) }
    LaunchedEffect(height, density, notes) {
        // What is measured now may still be the page before the change.
        withFrameNanos {}
        snapshotFlow { scroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
        if (height > tooLow) tooLow = height
    }
    return height <= tooLow
}

/**
 * As much height as the tallest of [texts] takes in [style] at this width, so that one can take another's place
 * and nothing around it moves. What is to spare is under the text, or over it [atFoot].
 */
@Composable
private fun Modifier.roomFor(texts: List<String>, style: TextStyle, atFoot: Boolean = false): Modifier {
    if (texts.isEmpty()) return this
    val measurer = rememberTextMeasurer()
    return layout { text, constraints ->
        val shown = text.measure(constraints)
        val height = maxOf(shown.height, texts.maxOf { measurer.measure(it, style, constraints = Constraints(maxWidth = constraints.maxWidth)).size.height })
        layout(shown.width, height) { shown.placeRelative(0, if (atFoot) height - shown.height else 0) }
    }
}

@Composable
internal fun SetupNote(text: String, modifier: Modifier = Modifier, room: List<String> = emptyList()) {
    val style = MaterialTheme.typography.bodySmall
    Text(
        text,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().roomFor(room, style),
    )
}

@Composable
internal fun SetupHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = setupTitle.linesToSize(), modifier = modifier.semantics { heading() }, autoSize = WholeWords(min = 16.sp, max = setupTitle.fontSize))
}

@Composable
internal fun SetupLine(text: String, modifier: Modifier = Modifier, room: List<String> = emptyList()) {
    val style = MaterialTheme.typography.bodyLarge
    Text(text, style = style, modifier = modifier.padding(top = Spacing.s).roomFor(room, style))
}

/** What is chosen, or went wrong, said under a title. */
@Composable
internal fun SetupNews(text: String, wrong: Boolean = false, room: List<String> = emptyList()) {
    val style = MaterialTheme.typography.bodyMedium
    Text(
        text,
        style = style,
        color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite }.roomFor(room, style),
    )
}

/** The name of a group of choices. */
@Composable
internal fun SetupLabel(text: String, modifier: Modifier = Modifier, room: List<String> = emptyList()) {
    val style = MaterialTheme.typography.titleSmall
    Text(text, style = style, modifier = modifier.padding(bottom = Spacing.s).semantics { heading() }.roomFor(room, style, atFoot = true))
}

/**
 * A page of setup that shows what is read for it. It fades in once that is [there], as it may come while
 * the page still slides. [coming] stands in its place until then.
 */
@Composable
internal fun OnceThere(there: Boolean, coming: @Composable () -> Unit, page: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    ChangingContent(
        there,
        label = "setup page read",
        change = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
        modifier = Modifier.fillMaxSize(),
    ) { shown -> if (shown) page() else Box(Modifier.fillMaxSize()) { coming() } }
}

/** The one filled button of a page. Enter presses it too. */
@Composable
internal fun MainButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, shapes = pressShapes(), enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(label, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        NextKeyHint(Modifier.padding(start = Spacing.m))
    }
}

/** Another way on from a page, in words with an [icon] beside the first line. Its words stand level with the page's text. */
@Composable
internal fun SetupLink(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    room: List<String> = emptyList(),
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        // Round on one line. A full round on the six lines of the largest text cut into its first and last words.
        shapes = pressShapes(RoundedCornerShape(24.dp)),
        enabled = enabled,
        contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
        modifier = modifier.offset(x = -Spacing.m).heightIn(min = 48.dp),
    ) {
        val style = LocalTextStyle.current
        val line = with(LocalDensity.current) { style.lineHeight.toDp() }
        Row {
            Box(Modifier.height(line), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.requiredSize(20.dp))
            }
            Spacer(Modifier.width(Spacing.s))
            Text(label, Modifier.roomFor(room, style))
        }
    }
}

/** One of several choices, each with a line about it, which has [room] for others in its place. */
@Composable
internal fun <T> SetupOptions(
    options: List<T>,
    selected: T,
    enabled: Boolean,
    onSelect: (T) -> Unit,
    room: @Composable (T) -> List<String> = { emptyList() },
    text: @Composable (T) -> Pair<String, String>,
) {
    val lineStyle = MaterialTheme.typography.bodySmall
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        options.forEach { option ->
            val (title, line) = text(option)
            ChoiceBox(option == selected, Modifier.fillMaxWidth().selectable(option == selected, enabled = enabled, role = Role.RadioButton) { onSelect(option) }) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp + LocalChoiceRoom.current).padding(horizontal = Spacing.m, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    RadioButton(selected = option == selected, onClick = null)
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            line,
                            style = lineStyle,
                            color = if (option == selected) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.roomFor(room(option), lineStyle),
                        )
                    }
                }
            }
        }
    }
}

/** The ground of a choice: tinted and outlined in the main colour once [chosen]. [press] goes on it, inside its corners. */
@Composable
internal fun ChoiceBox(chosen: Boolean, press: Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (chosen) colors.secondaryContainer else colors.background,
        contentColor = if (chosen) colors.onSecondaryContainer else colors.onBackground,
        border = if (chosen) BorderStroke(CHOSEN_OUTLINE, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Box(press, contentAlignment = Alignment.Center) { content() }
    }
}
