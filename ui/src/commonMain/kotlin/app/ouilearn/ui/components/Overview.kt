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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.RailSide
import app.ouilearn.ui.notes.LocalNoteBeside
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.overview_show
import app.ouilearn.ui.res.round_answered
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.round_right
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** A page that is read shows its overview beside the text once the page is this wide. */
val OverviewPageWidth = 940.dp

/** The widest a page gets beside its overview when what it holds can stand in two columns, and the width from which it does. */
private val PAIRED_WIDTH = 1440.dp
private val PAIRED_FROM = 1040.dp

private val OVERVIEW_WIDTH = 328.dp
private val OVERVIEW_INSET = 20.dp

/** The narrowest a panel gets where it takes the room beside a column in the middle of the page. */
private val OVERVIEW_MIN_WIDTH = 240.dp

/** The panel's distance from the page's edge, and from the text, which brings 20 dp of its own. */
private val OVERVIEW_EDGE = 20.dp
private val OVERVIEW_GAP = 4.dp

/** Where most pages start their text under the top bar, so the panel's top edge lines up with it. */
private val OVERVIEW_TOP = 8.dp

/**
 * The frame of a page that is read, such as a text or a lesson. On a wide layout with room for both,
 * the page grows to [textWidth] and an overview beside it, and [page] is told so; elsewhere it keeps
 * to [ReadableWidth], as other pages do, and always while it has no [overview] to show. The route
 * itself takes the whole width (see `pageMaxWidth`).
 * The page then gives its text [overviewRoom] and puts it and an [Overview] in an [OverviewBox].
 *
 * With bigger text the page takes more of the window (see [readingScale]): the text first, then
 * the panel with what room is left, so neither is squeezed for the other.
 *
 * A page of short things, such as phrases or cards, is [paired]: a large window gives it room for two
 * of them side by side, and [LocalPairedColumns] tells the page how many to put there.
 *
 * The [OverviewButton] in the page's top bar sets the panel aside: the frame closes to the text,
 * which comes to the middle, and the page asks [overviewShown] for what to keep at its end. That
 * lasts for the visit and is not kept, so the next page opens with its overview again.
 *
 * On a device held half open like a book, the overview has the page right of the fold on every wide
 * layout, and the text the one on the left.
 */
@Composable
fun OverviewFrame(textWidth: Dp = ReadableWidth, overview: Boolean = true, paired: Boolean = false, page: @Composable (beside: Boolean) -> Unit) {
    var shown by rememberSaveable { mutableStateOf(true) }
    // Held like a book, the page has its text on the left of the fold and its overview on the right, whatever Wide layout says.
    val fold = LocalFold.current?.takeIf { !it.across && overview }?.let { rememberFoldLine(it) }
    BoxWithConstraints(Modifier.fillMaxSize().then(fold?.modifier ?: Modifier)) {
        // A note beside the page has the overview's room. The panel slides out as the note comes in, and back
        // as it goes, so all of it is worked out from the width the page has without one.
        val note = LocalNoteBeside.current
        val width = note?.whole ?: maxWidth
        val fits = overview && LocalWideLayout.current && width >= OverviewPageWidth
        val leaves = fits && note?.open == true
        val beside = fits && !leaves
        val scale = readingScale()
        val left = width - OVERVIEW_WIDTH - OVERVIEW_EDGE - OVERVIEW_GAP
        val text = if (paired && left >= PAIRED_FROM * scale) minOf(left, PAIRED_WIDTH * scale) else textWidth * scale
        val panel = (width - text - OVERVIEW_EDGE - OVERVIEW_GAP).coerceIn(OVERVIEW_WIDTH, OVERVIEW_WIDTH * scale)
        val open = openness(beside && shown, "overview open")
        val gone by remember(open) { derivedStateOf { open.value == 0f } }
        // From the note's coming to its panel's being back, the page moves between its width beside each.
        var yields by remember { mutableStateOf(false) }
        val back = beside && (!shown || open.value == 1f)
        SideEffect { if (leaves) yields = true else if (back) yields = false }
        val switch = if (beside || leaves && !gone) remember(shown, leaves, panel, open) { OverviewSwitch(shown && !leaves, panel, open, leaves = leaves) { shown = !shown } } else null
        val half = if (fold != null) with(LocalDensity.current) { maxWidth - fold.pixels.toDp() } else 0.dp
        val book = if (fold != null) remember(half, fold.fold) { OverviewSwitch(true, half - fold.fold.margin - OVERVIEW_EDGE, ALWAYS_OPEN, fold = fold.fold) {} } else null
        // The text keeps its width while the panel or a note slides, so the columns do too.
        val columns = if (beside && paired && text >= PAIRED_FROM * scale) 2 else 1
        CompositionLocalProvider(LocalOverviewSwitch provides (book ?: switch), LocalPairedColumns provides if (book != null) 1 else columns) {
            val moving = leaves || yields && !back
            val column = when {
                book != null -> Dp.Unspecified
                switch == null -> ReadableWidth
                moving -> lerp(ReadableWidth, text + switch.full, open.value)
                else -> text + switch.room
            }
            PageColumn(column, bar = if (book != null || switch == null || moving) column else text + switch.full) { page(beside || book != null) }
        }
    }
}

private val ALWAYS_OPEN = mutableFloatStateOf(1f)

/** How many short things stand side by side in a [paired][OverviewFrame] page. */
val LocalPairedColumns = compositionLocalOf { 1 }

/** Between two of them, wide enough for the speaker of the first not to seem the second's. */
val PairedGap = 28.dp

/**
 * The frame of a page whose one column belongs in the middle of the screen, as a flashcard does.
 * The column keeps to the middle whatever stands beside it. On a wide layout with room left at its
 * side, the page's [Overview] takes that room in the far bottom corner. The bar has no button to set
 * it aside: such a panel is small, and folds down by a control of its own where it has more to show.
 *
 * [page] is told whether the panel has room [beside] the column, and the column's width where the
 * page is wider than it: there the page centres the column itself, under a top bar that runs the
 * whole way across. Where the column fills the page, as on a phone, the width is unspecified.
 *
 * With bigger text the column grows from [columnWidth] with its letters ([readingScale]), as far as
 * the panel's room allows. The panel goes once the column it would leave is too narrow for its
 * text: narrower than [columnWidth], or than [CROWDED] of what the text size asks for.
 */
@Composable
fun CentredOverviewFrame(columnWidth: Dp, overview: Boolean = true, page: @Composable (beside: Boolean, column: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = readingScale()
        val wanted = columnWidth * scale
        // What the page keeps for its column with the narrowest panel, and the same room on the other side.
        val spared = maxWidth - (OVERVIEW_MIN_WIDTH + OVERVIEW_EDGE + OVERVIEW_GAP) * 2
        val beside = overview && LocalFold.current == null && LocalWideLayout.current && spared >= maxOf(columnWidth, wanted * CROWDED)
        val column = if (beside) minOf(wanted, spared) else wanted
        val margin = (maxWidth - column) / 2
        val panel = (margin - OVERVIEW_EDGE - OVERVIEW_GAP).coerceAtMost(OVERVIEW_WIDTH * scale)
        val open = openness(beside, "overview open")
        val switch = if (beside) remember(panel, open) { OverviewSwitch(shown = true, panel, open, corner = true) {} } else null
        val centred = if (LocalWideLayout.current && margin > 0.dp) column else Dp.Unspecified
        CompositionLocalProvider(LocalOverviewSwitch provides switch, LocalCentredColumn provides centred) {
            page(beside, centred)
        }
    }
}

/**
 * The width a [CentredOverviewFrame] gives its page's column, for what the page has under its top
 * bar to keep to. Unspecified where the column fills the page, as on a phone.
 */
val LocalCentredColumn = compositionLocalOf { Dp.Unspecified }

/**
 * The whole room under a top bar, for what keeps to the middle of it at the width of the page's
 * [CentredOverviewFrame] column. A page of two [halves] takes all of it while it splits at the [LocalFold].
 * One that has [pairs] of things side by side is wider than the column.
 */
@Composable
fun Modifier.centredPage(halves: Boolean = false, pairs: Boolean = false): Modifier {
    val column = LocalCentredColumn.current
    val width = if (halves && LocalFold.current != null) Dp.Unspecified else if (pairs && column.isSpecified) maxOf(column, PairsWidth * readingScale()) else column
    return fillMaxSize().wrapContentWidth().widthIn(max = width).fillMaxWidth().pageColumnPlace()
}

/**
 * True where the page's [CentredOverviewFrame] has room for its corner panel. The panel then says
 * what a narrow page says in a line under its top bar, and the page leaves that line out.
 */
@Composable
fun cornerOverview(): Boolean = LocalOverviewSwitch.current?.corner == true

/**
 * What a page in a [CentredOverviewFrame] has under its top bar: [content] in a column in the
 * middle of the page and, where the frame has room for it, [overview] in the corner. [padding] is
 * the Scaffold's, and [modifier] is the column's own. The [halves] of a round of
 * questions, which has an [overview], and of its end stand on either side of a fold. [pairs] is for
 * the end of a round with sentences to put side by side ([MissedSentences]).
 */
@Composable
fun CentredColumn(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    overview: (@Composable ColumnScope.() -> Unit)? = null,
    halves: Boolean = overview != null,
    pairs: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The Scaffold's padding already clears the navigation bar, which a page's keyboard padding then leaves alone.
    OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding)) {
        Column(Modifier.centredPage(halves = halves, pairs = pairs).then(modifier), content = content)
        // One child, so the panel's own spacing doesn't come between its parts.
        if (overview != null) Overview(cornerOverview()) { Column(content = overview) }
    }
}

/**
 * A round of questions in a corner overview: its [place], such as "Question 4 of 20" or a running
 * score, a bar for a round that has an end, a [note] on the kind of round, and an [action] such as
 * the way back to its setup.
 */
@Composable
fun RoundOverview(place: String, progress: Float? = null, note: String? = null, action: (@Composable () -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(place, style = MaterialTheme.typography.titleMedium)
        if (progress != null) OverviewProgress(progress, label = null)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (action != null) {
        Spacer(Modifier.height(Spacing.l))
        action()
    }
}

/** The same for the question at [index] of [total], in a round that has an end. */
@Composable
fun RoundOverview(index: Int, total: Int, action: (@Composable () -> Unit)? = null) {
    val of = total.coerceAtLeast(1)
    RoundOverview(stringResource(Res.string.round_question_of, minOf(index + 1, of), of), progress = index.toFloat() / of, action = action)
}

/** The same for a round without an end: how many were [right] of those [answered]. */
@Composable
fun EndlessOverview(right: Int, answered: Int) = RoundOverview(roundScore(right, answered), note = stringResource(Res.string.gender_mode_infinite))

/**
 * The running score of a round without an end, for a [RoundOverview]: each count on a line of its
 * own, where a narrow page has both in one line under its top bar.
 */
@Composable
fun roundScore(right: Int, answered: Int): String =
    stringResource(Res.string.round_right, right) + "\n" + stringResource(Res.string.round_answered, answered)

/** The widest a page of things side by side gets. */
private val PairsWidth = 1040.dp

/** The least of the width its text size asks for that a centred column keeps beside a panel. */
private const val CROWDED = 0.7f

/**
 * How much wider than at the usual text size a page that is read may be. A line that grows with its
 * letters keeps its count of words, and bigger text fills the window instead of a narrow column
 * with empty sides. Smaller text keeps the usual width.
 */
@Composable
fun readingScale(): Float = LocalDensity.current.fontScale.coerceAtLeast(1f)

/**
 * Whether a page with room for its overview panel shows it, the panel's [width], how far [open] it
 * is on its way in or out, and the way to change that.
 */
class OverviewSwitch(
    val shown: Boolean,
    val width: Dp,
    private val open: State<Float>,
    /** The panel stands in the page's far bottom corner, beside a column in the middle of it, instead of at the top on the tabs' side. */
    val corner: Boolean = false,
    /** The panel is on its way out for a note beside the page, which has already taken its place. */
    val leaves: Boolean = false,
    /** The panel has the half of the page right of this fold, and stays there. */
    val fold: Fold? = null,
    val toggle: () -> Unit,
) {
    /** The panel's distance from the text. */
    internal val gap: Dp get() = fold?.margin ?: OVERVIEW_GAP

    /** The whole room the panel takes beside the text when it is open, its margins included. */
    val full: Dp get() = width + OVERVIEW_EDGE + gap

    /** The room it takes right now. */
    val room: Dp get() = full * open.value

    /** True once it has slid out of the page. */
    val away: Boolean get() = !shown && open.value == 0f
}

/** Set by [OverviewFrame] while its page has room for the panel; null elsewhere, such as on a phone. */
val LocalOverviewSwitch = compositionLocalOf<OverviewSwitch?> { null }

/**
 * Whether the overview panel is showing [beside] the page. While the learner has set it aside, the
 * page keeps at its end what the panel held from there, such as a text's glossary or a word's
 * note; what the panel took from the top of the page stays away with it.
 */
@Composable
fun overviewShown(beside: Boolean): Boolean = beside && LocalOverviewSwitch.current?.shown != false

/**
 * The button in a page's top bar that hides its overview panel, leaving the page as one centred
 * column, and shows it again. It draws nothing where the page has no room for a panel.
 *
 * A bar has it twice and draws it once, over the panel's side of the page: the [leading] one after
 * Back while the panel is at the start, the one among the actions while it is at the end. A bar
 * the platform draws keeps it with its other buttons.
 */
@Composable
fun OverviewButton(leading: Boolean = false) {
    val switch = LocalOverviewSwitch.current ?: return
    // A panel in the page's corner is small and has no button in the bar. Without the one at the fold, its half would be empty.
    if (switch.corner || switch.leaves || switch.fold != null) return
    val overPanel = overviewAtStart() && LocalNativeBar.current == null
    if (leading != overPanel) return
    val label = stringResource(Res.string.overview_show)
    val atStart = overviewAtStart()
    BarButton(label, if (atStart) "sidebar.left" else "sidebar.right", onClick = switch.toggle, on = switch.shown) {
        Tip(label) {
            IconToggleButton(checked = switch.shown, onCheckedChange = { switch.toggle() }) {
                // The icon has its panel on the right; turned round, it is on the side the app's panel takes.
                Icon(
                    Icons.AutoMirrored.Outlined.ViewSidebar,
                    contentDescription = label,
                    modifier = Modifier.graphicsLayer { scaleX = if (atStart) -1f else 1f },
                )
            }
        }
    }
}

/**
 * Whether the overview stands at the start of the page. It keeps to the tabs' side, as a book's
 * contents do, so the text has the other side to itself.
 */
@Composable
private fun overviewAtStart(): Boolean {
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    return settings?.railSide != RailSide.Right
}

/** Leaves the room [Overview] takes beside the text while [beside] is set and the panel is showing. */
@Composable
fun Modifier.overviewRoom(beside: Boolean): Modifier {
    val switch = LocalOverviewSwitch.current ?: return this
    if (!beside && !switch.leaves) return this
    val atStart = switch.fold == null && overviewAtStart()
    return layout { measurable, constraints ->
        val room = switch.room.roundToPx()
        val text = measurable.measure(constraints.offset(horizontal = -room))
        layout(text.width + room, text.height) { text.placeRelative(if (atStart) room else 0, 0) }
    }
}

/**
 * The box a page puts its text and its [Overview] in, below its top bar. A screen reader orders the
 * panel against what shares its traversal group, so the box is one: a panel read first then comes
 * after the top bar and before the text, not ahead of Back and the title.
 */
@Composable
fun OverviewBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().semantics { isTraversalGroup = true }, content = content)
}

/**
 * The overview of a page in a panel beside its text, which leaves it [overviewRoom]. The panel keeps
 * its place while the text scrolls, and scrolls by itself when it is taller than the page. A screen
 * reader meets it where a narrow page has the same things: before the text while it holds what is
 * [readFirst] there, such as a text's title or a lesson's aim, and after it while it holds what a
 * narrow page keeps for its end, such as a word's note and progress.
 *
 * It lies over the text in their [OverviewBox] and takes only its own side of it; [modifier] carries
 * any padding the text has there too, such as a Scaffold's. It comes after the text in the code, so
 * the page's own scrolling stays the first a test or a tool finds.
 *
 * A panel in the page's corner can stand level with what the page has at its foot, such as a row of
 * buttons: [level] gives the middle of that row, as a distance down from the top of the window, and
 * a panel short enough rises until its own middle is there. A taller one keeps to the corner.
 *
 * What is at the panel's own [foot] stays in view while the rest scrolls. [above] is the room over what
 * it starts with, which is less for a headline.
 */
@Composable
fun Overview(
    beside: Boolean,
    modifier: Modifier = Modifier,
    readFirst: Boolean = true,
    level: () -> Float? = { null },
    foot: (@Composable () -> Unit)? = null,
    above: Dp = OVERVIEW_INSET,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverviewPanel(beside, modifier, readFirst, level) {
        val scroll = rememberScrollState()
        Column {
            ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(1f, fill = false), showArrow = false) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = OVERVIEW_INSET, end = OVERVIEW_INSET, top = above, bottom = OVERVIEW_INSET),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                    content = content,
                )
            }
            foot?.let { Box(Modifier.fillMaxWidth().padding(start = OVERVIEW_INSET, end = OVERVIEW_INSET, bottom = OVERVIEW_INSET)) { it() } }
        }
    }
}

/** The panel of an [Overview] alone, for something else that takes its place for a while and lays itself out. */
@Composable
internal fun OverviewPanel(
    beside: Boolean,
    modifier: Modifier = Modifier,
    readFirst: Boolean = true,
    level: () -> Float? = { null },
    content: @Composable () -> Unit,
) {
    val switch = LocalOverviewSwitch.current
    if (switch == null || !beside && !switch.leaves) return
    // Set aside, it stays until it has slid out of the page.
    if (switch.away) return
    if (switch.corner) HoldsPageCorner()
    // A panel in the corner is at the page's end whichever side the tabs are on, with the page's margin to the edge.
    val atStart = !switch.corner && switch.fold == null && overviewAtStart()
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    val place = when {
        switch.corner -> Alignment.BottomEnd
        atStart -> Alignment.TopStart
        else -> Alignment.TopEnd
    }
    val pageFoot = remember { mutableFloatStateOf(0f) }
    // It stands over the page, which scrolls wherever else the pointer is.
    val scrolls = LocalPageScroll.current?.main?.let { Modifier.scrolls(it.state) } ?: Modifier
    Box(modifier.fillMaxSize().onGloballyPositioned { pageFoot.floatValue = it.boundsInRoot().bottom }, contentAlignment = place) {
        // Under a panel that ends before the page does, and at its sides.
        if (!switch.corner) Box(Modifier.width(switch.room).fillMaxHeight().clearAndSetSemantics {}.then(scrolls))
        Surface(
            color = ground,
            shape = MaterialTheme.shapes.large,
            border = panelOutline(),
            modifier = Modifier
                .padding(
                    start = if (atStart) OVERVIEW_EDGE else switch.gap,
                    end = if (atStart) switch.gap else OVERVIEW_EDGE,
                    top = OVERVIEW_TOP,
                    bottom = OVERVIEW_EDGE,
                )
                .layout { measurable, constraints ->
                    val panel = measurable.measure(constraints)
                    layout(panel.width, panel.height) {
                        val middle = pageFoot.floatValue - OVERVIEW_EDGE.toPx() - panel.height / 2f
                        val rise = level()?.takeIf { switch.corner }?.let { (middle - it).coerceAtLeast(0f) } ?: 0f
                        panel.place(0, -rise.roundToInt())
                    }
                }
                .width(switch.width)
                // It follows the room the text gives it: out to its own side, fading as it goes.
                .graphicsLayer {
                    val full = switch.full.toPx()
                    val away = full - switch.room.toPx()
                    translationX = if (atStart) -away else away
                    alpha = (1f - away / full).coerceIn(0f, 1f)
                }
                .then(scrolls)
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = if (readFirst) -1f else 1f
                },
            content = content,
        )
    }
}

/** A titled part of an overview panel, its title set as the page's own section titles are. */
@Composable
fun OverviewSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** What stands above a button or a bar in an overview, a step further from it than from its own lines. */
@Composable
fun OverviewGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.l), content = content)
}

/**
 * How far along something is, in an overview: [label] over a bar thick enough to hold its own next
 * to a button. [described] names the bar for a screen reader when the label doesn't say what it
 * measures; without it the label speaks for both. A label that is [announced] is read out when it
 * changes, for a place the reader moves through without looking at the panel.
 */
@Composable
fun OverviewProgress(
    progress: Float,
    label: String?,
    described: String? = null,
    announced: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (label != null) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).then(if (announced) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                )
            }
            trailing()
        }
        LinearProgressIndicator(
            progress = springProgress(progress),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .then(if (described != null) Modifier.semantics { contentDescription = described } else Modifier.clearAndSetSemantics {}),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/**
 * One place in an overview's list of a page's parts, such as a text's pages or a lesson's sections:
 * the one that is [open] sits on the tabs' soft indicator, which blends in on the theme's effects
 * spring as the reader moves on, and a click goes to it.
 *
 * A list that picks one of a few things rather than a place on the page gives its [role], and can
 * show a [count] at the end of each line and leave out a line with nothing behind it ([enabled]).
 */
@Composable
fun OverviewPlace(
    label: String,
    open: Boolean,
    count: Int? = null,
    enabled: Boolean = true,
    role: Role = Role.Tab,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    // Closed is the indicator's own colour made clear, so the blend never passes through grey.
    val ground by animateColorAsState(colors.secondaryContainer.copy(alpha = if (open) 1f else 0f), spec, label = "place ground")
    val ink by animateColorAsState(if (open) colors.onSecondaryContainer else colors.onSurface, spec, label = "place ink")
    Surface(
        selected = open,
        onClick = onClick,
        enabled = enabled,
        color = ground,
        contentColor = if (enabled) ink else ink.copy(alpha = DISABLED_ALPHA),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().semantics { this.role = role },
    ) {
        // The padding is what a name that wraps keeps from the edges; one line is 48 dp tall either way.
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (count != null) Text(count.toString(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Material's opacity for the text of a control that is turned off. */
private const val DISABLED_ALPHA = 0.38f
