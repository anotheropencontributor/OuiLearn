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

package app.ouilearn.ui.whichtense

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.whichtense.StoryTense
import app.ouilearn.core.whichtense.TenseComparison
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.TenseRow
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LinkChips
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PressRow
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TextInfoButton
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.compare_tenses_first
import app.ouilearn.ui.res.compare_tenses_moods
import app.ouilearn.ui.res.compare_tenses_now
import app.ouilearn.ui.res.compare_tenses_practise
import app.ouilearn.ui.res.compare_tenses_si
import app.ouilearn.ui.res.compare_tenses_then
import app.ouilearn.ui.res.compare_tenses_timeline
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.compare_tenses_words
import app.ouilearn.ui.res.info_compare_tenses_body
import app.ouilearn.ui.res.which_tense_kind_future
import app.ouilearn.ui.res.which_tense_kind_past
import app.ouilearn.ui.res.which_tense_link
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** What the notes on Compare the tenses are kept with. The name is stored. */
internal const val COMPARE_NOTES = "compare"

/** The parts of the page, as the deck names them. */
private const val TIME = "time"
private const val SI = "si"
private const val MOODS = "subjonctif"

/**
 * The tenses side by side: one story with a verb in each, the timeline it follows, and what each tense
 * says. A tense opens the words it goes with, its forms, its group in Which tense?, and the learner's notes on it.
 */
@Composable
fun CompareTensesScreen(onBack: () -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val compare = whichTense()?.compare
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val page = NotePage(NoteLinkKind.Tense, COMPARE_NOTES)
    ComeInWith(ready = compare != null)
    ArrowsScroll()
    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.compare_tenses_title), onBack) {
                WriteNoteButton(page)
                TextInfoButton(stringResource(Res.string.compare_tenses_title), stringResource(Res.string.info_compare_tenses_body).split("\n\n"))
            }
        },
    ) { padding ->
        val shown = compare ?: return@PageScaffold StillReading(padding)
        val scroll = rememberScrollState()
        val open = { row: TenseRow -> opened = shown.rows.indexOf(row) }
        fun part(name: String) = shown.rows.filter { it.part == name }
        ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.padding(padding).fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = Spacing.s, bottom = Spacing.xl)) {
                val across = LocalWideLayout.current && maxWidth >= ACROSS_WIDTH * readingScale()
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    if (across) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                            Story(shown, page, Modifier.weight(1f))
                            TimeAcross(part(TIME).filter { it.shape != null }, Modifier.weight(1.2f))
                        }
                        Tiles(part(TIME), open)
                    } else {
                        Story(shown, page, Modifier.fillMaxWidth())
                        val (on, off) = part(TIME).partition { it.shape != null }
                        TimeDown(on, open)
                        Tiles(off, open)
                    }
                    Part(stringResource(Res.string.compare_tenses_si)) { Tiles(part(SI), open) }
                    Part(stringResource(Res.string.compare_tenses_moods)) { Tiles(part(MOODS), open) }
                    Button({ onOpenLink(AppLink(LinkKind.WhichTense, "", "")) }, modifier = (if (across) Modifier else Modifier.fillMaxWidth()).heightIn(min = 48.dp), shapes = pressShapes()) {
                        Text(stringResource(Res.string.compare_tenses_practise), textAlign = TextAlign.Center)
                    }
                    NotesOnPage(page, onOpenNote)
                }
            }
        }
        opened?.let(shown.rows::getOrNull)?.let { row ->
            TenseSheet(row, onDismiss = { opened = null }, onOpenLink = { opened = null; onOpenLink(it) }, onOpenNote = { opened = null; onOpenNote(it) })
        }
    }
}

/** From this width the timeline goes across, beside the story. */
private val ACROSS_WIDTH = 940.dp

@Composable
private fun Part(title: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
    GroupHeading(title)
    content()
}

/** The story, with its verbs standing out. */
@Composable
private fun Story(compare: TenseComparison, page: NotePage, modifier: Modifier) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val text = fr(compare.fr)
    val plain = compare.fr.replace("*", "")
    NotePanel(
        modifier = modifier,
        french = { FrenchText(remember(text) { verbsIn(text) }, ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true) },
        onListen = settings?.let { s -> { container.speaker.speak(plain, s) } },
        pin = { PinButton(plain, en(compare.en), page) },
    ) {
        Text(en(compare.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun verbsIn(text: String): AnnotatedString = buildAnnotatedString {
    text.split('*').forEachIndexed { i, piece ->
        val from = length
        append(piece)
        if (i % 2 == 1) addStyle(SpanStyle(fontWeight = FontWeight.Bold), from, length)
    }
}

/** [rows] as tiles that are all alike, in as many columns as leave no tile alone in the last row. */
@Composable
private fun Tiles(rows: List<TenseRow>, onOpen: (TenseRow) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val room = ((maxWidth + Spacing.m) / (TILE_WIDTH * readingScale() + Spacing.m)).toInt().coerceIn(1, MOST_ACROSS)
    val columns = (room downTo 1).first { it == 1 || rows.size % it != 1 && it <= rows.size }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        rows.chunked(columns).forEach { line ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                line.forEach { row ->
                    Panel({ onOpen(row) }, Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(tenseNameWithHint(row.tense).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            WholeText(saidInFrench(fr(row.fr)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                            Text(quotesInFrench(meaning(row)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private val TILE_WIDTH = 280.dp
private const val MOST_ACROSS = 4

@Composable
private fun meaning(row: TenseRow): String = fr(if (frenchUi()) row.means else row.en)

/** Whether the story has this moment still to come. */
private val TenseRow.toCome: Boolean get() = tense == StoryTense.FuturProche || tense == StoryTense.FuturSimple || tense == StoryTense.FuturAnterieur

/**
 * The timeline down the page of a phone, with a row for each tense that opens it, and where now is. What
 * lasts is a bar beside the line, along everything that happened meanwhile.
 */
@Composable
private fun TimeDown(rows: List<TenseRow>, onOpen: (TenseRow) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val colors = MaterialTheme.colorScheme
    val now = rows.indexOfFirst { it.toCome }
    fun DrawScope.line(top: Float, bottom: Float) = drawLine(colors.outline, Offset(LINE.toPx(), top), Offset(LINE.toPx(), bottom), 2.dp.toPx())
    rows.forEachIndexed { i, row ->
        if (i == now) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Box(Modifier.width(RAIL).fillMaxHeight().drawBehind { line(0f, size.height) })
                Text(stringResource(Res.string.compare_tenses_now), style = MaterialTheme.typography.labelLarge)
                Canvas(Modifier.weight(1f).height(2.dp)) {
                    drawLine(colors.onSurface, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                }
            }
        }
        // The bar that this row is beside, and whether it starts or ends here.
        val bar = rows.firstOrNull { it.lasts && row within it }
        val starts = bar != null && rows.getOrNull(i - 1)?.within(bar) != true
        val ends = bar != null && rows.getOrNull(i + 1)?.within(bar) != true
        PressRow({ onOpen(row) }, Modifier.height(IntrinsicSize.Min), side = 0.dp, above = 0.dp) {
            Box(
                Modifier.width(RAIL).fillMaxHeight().clipToBounds().drawBehind {
                    line(if (i == 0) center.y else 0f, if (i == rows.lastIndex) center.y else size.height)
                    if (bar != null) {
                        val wide = BAR.toPx()
                        val inset = 10.dp.toPx()
                        // An end that isn't in this row is drawn past its edge, where it is cut off.
                        val top = if (starts) inset else -wide
                        val bottom = if (ends) size.height - inset else size.height + wide
                        val at = Offset(size.width - wide - 1.dp.toPx(), top)
                        drawRoundRect(colors.primaryContainer, at, Size(wide, bottom - top), CornerRadius(wide / 2))
                        drawRoundRect(colors.primary, at, Size(wide, bottom - top), CornerRadius(wide / 2), style = Stroke(1.5.dp.toPx()))
                    }
                    if (!row.lasts) drawCircle(colors.primary, 6.dp.toPx(), Offset(LINE.toPx(), center.y))
                },
            )
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tenseNameWithHint(row.tense).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Text(saidInFrench(fr(row.fr)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                Text(quotesInFrench(meaning(row)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

private val RAIL = 32.dp

/** Where the line stands in the rail. The bars are at its other side. */
private val LINE = 6.dp

private val TenseRow.lasts: Boolean get() = shape == "line"

/** Where each tense of the story stands on the line across, from 0 to 1: a point, or from where to where it lasts. */
private val PLACES: Map<StoryTense, ClosedFloatingPointRange<Float>> = mapOf(
    StoryTense.PlusQueParfait to 0.06f..0.06f,
    StoryTense.Imparfait to 0.13f..0.37f,
    StoryTense.PasseCompose to 0.26f..0.26f,
    StoryTense.PasseRecent to 0.5f..0.5f,
    StoryTense.Present to 0.42f..0.58f,
    StoryTense.FuturProche to 0.64f..0.64f,
    StoryTense.FuturAnterieur to 0.76f..0.76f,
    StoryTense.FuturSimple to 0.9f..0.9f,
)
private const val NOW = 0.58f

/** Whether this happened while [other] lasted, or is [other] itself. */
private infix fun TenseRow.within(other: TenseRow): Boolean = tense == other.tense || PLACES[tense]?.start?.let { it in PLACES.getValue(other.tense) } == true

/**
 * The timeline across a wide page: a picture of what the tiles under it say. What happens once is a point
 * on the line, with its name over it. What lasts is a bar under the line, with its name under that.
 */
@Composable
private fun TimeAcross(rows: List<TenseRow>, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current, color = colors.onSurface)
    val labels = rows.filter { it.tense in PLACES }.map { it to fr(it.fr) }
    val now = stringResource(Res.string.compare_tenses_now)
    val past = stringResource(Res.string.which_tense_kind_past).lowercase()
    val future = stringResource(Res.string.which_tense_kind_future).lowercase()
    val first = stringResource(Res.string.compare_tenses_first)
    val then = stringResource(Res.string.compare_tenses_then)
    val nowStyle = MaterialTheme.typography.labelLarge.copy(color = colors.onSurface)
    val aside = MaterialTheme.typography.labelLarge.copy(color = colors.primary)
    val told = stringResource(Res.string.compare_tenses_timeline) + ": " + labels.joinToString(", ") { it.second }
    val step = measurerHeight(style) + 6.dp
    Canvas(modifier.height(STEM + step * (LEVELS + 1) + BAR_AWAY + BAR + step).clearAndSetSemantics { contentDescription = told; role = Role.Image }) {
        val gap = step.toPx()
        val y = STEM.toPx() + gap * (LEVELS + 1)
        val pad = 8.dp.toPx()
        val nowX = NOW * size.width
        val (lasting, points) = labels.map { (row, label) -> PLACES.getValue(row.tense) to measurer.measure(label, style) }.partition { it.first.start < it.first.endInclusive }

        val barTop = y + BAR_AWAY.toPx()
        val barEnd = barTop + BAR.toPx()
        lasting.forEach { (place, text) ->
            val from = place.start * size.width
            val wide = place.endInclusive * size.width - from
            drawRoundRect(colors.primaryContainer, Offset(from, barTop), Size(wide, BAR.toPx()), CornerRadius(BAR.toPx() / 2))
            drawRoundRect(colors.primary, Offset(from, barTop), Size(wide, BAR.toPx()), CornerRadius(BAR.toPx() / 2), style = Stroke(1.5.dp.toPx()))
            // A name longer than its bar has the bar over its middle.
            val left = if (text.size.width < wide) from + 2.dp.toPx() else from + (wide - text.size.width) / 2
            drawText(text, topLeft = Offset(left, barEnd + 4.dp.toPx()))
        }

        drawLine(colors.outline, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        val head = 6.dp.toPx()
        drawPath(Path().apply { moveTo(size.width, y); lineTo(size.width - head * 1.5f, y - head); lineTo(size.width - head * 1.5f, y + head); close() }, colors.outline)

        val taken = Array(LEVELS) { ArrayList<ClosedFloatingPointRange<Float>>() }
        // Where a short line goes from a name down to its point.
        val stems = Array(LEVELS) { ArrayList<Float>() }
        var highest = 0
        // The shortest names come nearest the line, where they are least in the way of the others.
        points.sortedBy { it.second.size.width }.forEach { (place, text) ->
            val x = place.start * size.width
            // A name starts at its point, so that no other's line has to cross it, and stays on its own side of now.
            val (least, most) = if (x < nowX) 0f to nowX - pad else nowX + pad to size.width
            val left = (x - 3.dp.toPx()).coerceIn(least, (most - text.size.width).coerceAtLeast(least))
            val span = (left - pad)..(left + text.size.width + pad)
            fun free(level: Int) = taken[level].none { it.start < span.endInclusive && span.start < it.endInclusive } && stems[level].none { it in span } && (0 until level).none { near -> taken[near].any { x in it } }
            val level = (0 until LEVELS).firstOrNull(::free) ?: (LEVELS - 1)
            highest = maxOf(highest, level)
            taken[level] += span
            (0 until level).forEach { stems[it] += x }
            val end = y - STEM.toPx() - gap * level
            drawLine(colors.outline, Offset(x, end), Offset(x, y), 1.dp.toPx())
            drawCircle(colors.primary, 6.dp.toPx(), Offset(x, y))
            drawText(text, topLeft = Offset(left, end - text.size.height))
        }

        // The futur antérieur is over before the futur simple comes, which its place alone doesn't say.
        val over = PLACES.getValue(StoryTense.FuturAnterieur).start * size.width
        val next = PLACES.getValue(StoryTense.FuturSimple).start * size.width
        val lane = barTop + BAR.toPx() / 2
        val tip = 5.dp.toPx()
        drawPath(Path().apply { moveTo(over, y + 8.dp.toPx()); lineTo(over, lane); lineTo(next, lane); lineTo(next, y + 9.dp.toPx()) }, colors.primary, style = Stroke(1.5.dp.toPx()))
        drawPath(Path().apply { moveTo(next - tip, y + 9.dp.toPx() + tip); lineTo(next, y + 9.dp.toPx()); lineTo(next + tip, y + 9.dp.toPx() + tip) }, colors.primary, style = Stroke(1.5.dp.toPx()))
        listOf(first to over, then to next).forEach { (word, x) ->
            val text = measurer.measure(word, aside)
            drawText(text, topLeft = Offset((x - text.size.width / 2).coerceAtMost(size.width - text.size.width), barEnd + 4.dp.toPx()))
        }

        val nowText = measurer.measure(now, nowStyle)
        val nowEnd = y - STEM.toPx() - gap * (highest + 1)
        drawText(nowText, topLeft = Offset(nowX - nowText.size.width / 2, nowEnd - nowText.size.height))
        val pastText = measurer.measure(past, aside)
        val besideNow = nowText.size.width / 2 + 20.dp.toPx()
        drawText(pastText, topLeft = Offset(nowX - besideNow - pastText.size.width, nowEnd - pastText.size.height))
        drawText(measurer.measure(future, aside), topLeft = Offset(nowX + besideNow, nowEnd - pastText.size.height))
        drawLine(colors.onSurface, Offset(nowX, nowEnd), Offset(nowX, barEnd), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    }
}

@Composable
private fun measurerHeight(style: TextStyle): Dp = with(LocalDensity.current) { style.lineHeight.toDp() }

/** How many lines of names there can be over the points. */
private const val LEVELS = 3

/** From the line to the names nearest it, and to the bars, and how thick those are. */
private val STEM = 14.dp
private val BAR_AWAY = 14.dp
private val BAR = 14.dp

/** The group of Which tense? that asks about what this row shows. */
internal val TenseRow.group: TenseGroup?
    get() = when (part) {
        SI -> if (tense == StoryTense.ConditionnelPasse || tense == StoryTense.PlusQueParfait) TenseGroup.ConditionnelPasse else TenseGroup.Si
        MOODS -> when (tense) {
            StoryTense.Infinitif -> TenseGroup.SubjonctifInfinitif
            StoryTense.SubjonctifPasse -> TenseGroup.SubjonctifPasse
            else -> TenseGroup.SubjonctifIndicatif
        }
        else -> when (tense) {
            StoryTense.PlusQueParfait -> TenseGroup.PlusQueParfait
            StoryTense.Imparfait, StoryTense.PasseCompose -> TenseGroup.ImparfaitPasseCompose
            StoryTense.PasseRecent -> TenseGroup.JustDone
            StoryTense.Present -> TenseGroup.Depuis
            StoryTense.FuturProche, StoryTense.FuturSimple -> TenseGroup.ProcheSimple
            StoryTense.FuturAnterieur -> TenseGroup.FuturAnterieur
            StoryTense.PasseSimple -> TenseGroup.PasseSimple
            else -> null
        }
    }

/** What one tense says, the words it often goes with, where to practise it, and the learner's notes on it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TenseSheet(row: TenseRow, onDismiss: () -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val scroll = rememberScrollState()
    val title = tenseNameWithHint(row.tense).replaceFirstChar(Char::uppercase)
    AppSheet(onDismissRequest = onDismiss, title = title, fullHeight = true) {
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = Spacing.xl, end = Spacing.xl, bottom = sheetEnd()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                SheetTitle()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FrenchText(fr(row.fr), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                    Text(en(row.english), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(quotesInFrench(meaning(row)), style = MaterialTheme.typography.bodyLarge)
                if (row.words.isNotEmpty()) {
                    val words = row.words.map { fr(it) }.joinToString(", ")
                    Text(saidInFrench(stringResource(Res.string.compare_tenses_words, words), words), style = MaterialTheme.typography.bodyMedium)
                }
                val group = row.group
                val links = listOfNotNull(
                    group?.let { AppLink(LinkKind.WhichTense, it.id, stringResource(Res.string.which_tense_link, stringResource(it.title)), asWritten = true) },
                    formsLink(row.tense),
                )
                LinkChips(links, onOpenLink)
                // The infinitif has no table in Conjugation, so its notes go with its group.
                (row.tense.verb?.name ?: group?.id)?.let { PageNotes(NotePage(NoteLinkKind.Tense, it), onOpenNote) }
            }
        }
    }
}
