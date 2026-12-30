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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.compare_tenses_moods
import app.ouilearn.ui.res.compare_tenses_now
import app.ouilearn.ui.res.compare_tenses_practise
import app.ouilearn.ui.res.compare_tenses_si
import app.ouilearn.ui.res.compare_tenses_timeline
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.compare_tenses_words
import app.ouilearn.ui.res.info_compare_tenses_body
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
 * The tenses side by side: one story with a verb in each, the line of time it follows, and what each tense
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
                        Text(stringResource(Res.string.compare_tenses_practise))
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

/** From this width the line of time goes across, beside the story. */
private val ACROSS_WIDTH = 900.dp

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
                            Text(saidInFrench(fr(row.fr)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                            Text(meaning(row), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** The line of time down the page of a phone, with a row for each tense that opens it, and where now is. */
@Composable
private fun TimeDown(rows: List<TenseRow>, onOpen: (TenseRow) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val colors = MaterialTheme.colorScheme
    val now = rows.indexOfFirst { it.toCome }
    rows.forEachIndexed { i, row ->
        if (i == now) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.compare_tenses_now), Modifier.padding(end = Spacing.m), style = MaterialTheme.typography.labelLarge)
                Canvas(Modifier.weight(1f).height(2.dp)) {
                    drawLine(colors.onSurface, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                }
            }
        }
        PressRow({ onOpen(row) }, side = 0.dp, above = 0.dp) {
            Box(
                Modifier.width(RAIL).fillMaxHeight().drawBehind {
                    val top = if (i == 0) size.height / 2 else 0f
                    val bottom = if (i == rows.lastIndex) size.height / 2 else size.height
                    drawLine(colors.outline, Offset(center.x, top), Offset(center.x, bottom), 2.dp.toPx())
                    if (row.lasts) {
                        val wide = 14.dp.toPx()
                        val inset = 10.dp.toPx()
                        drawRoundRect(colors.primaryContainer, Offset(center.x - wide / 2, inset), Size(wide, size.height - inset * 2), CornerRadius(wide / 2))
                        drawRoundRect(colors.primary, Offset(center.x - wide / 2, inset), Size(wide, size.height - inset * 2), CornerRadius(wide / 2), style = Stroke(1.5.dp.toPx()))
                    } else {
                        drawCircle(colors.primary, 6.dp.toPx())
                    }
                },
            )
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tenseNameWithHint(row.tense).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Text(saidInFrench(fr(row.fr)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                Text(meaning(row), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

private val RAIL = 24.dp

private val TenseRow.lasts: Boolean get() = shape == "line"

/** Where each tense of the story stands on the line across, from 0 to 1: a point, or from where to where it lasts. */
private val PLACES: Map<StoryTense, ClosedFloatingPointRange<Float>> = mapOf(
    StoryTense.PlusQueParfait to 0.06f..0.06f,
    StoryTense.Imparfait to 0.15f..0.42f,
    StoryTense.PasseCompose to 0.29f..0.29f,
    StoryTense.PasseRecent to 0.52f..0.52f,
    StoryTense.Present to 0.45f..0.62f,
    StoryTense.FuturProche to 0.7f..0.7f,
    StoryTense.FuturAnterieur to 0.82f..0.82f,
    StoryTense.FuturSimple to 0.93f..0.93f,
)
private const val NOW = 0.62f

/** The line of time across a wide page: a picture of what the tiles under it say. */
@Composable
private fun TimeAcross(rows: List<TenseRow>, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current, color = colors.onSurface)
    val labels = rows.filter { it.tense in PLACES }.map { it to fr(it.fr) }
    val now = stringResource(Res.string.compare_tenses_now)
    val nowStyle = MaterialTheme.typography.labelLarge.copy(color = colors.onSurface)
    val told = stringResource(Res.string.compare_tenses_timeline) + ": " + labels.joinToString(", ") { it.second }
    BoxWithConstraints(modifier) {
        val lineHeight = measurerHeight(style)
        val step = lineHeight + 6.dp
        Canvas(Modifier.fillMaxWidth().height(step * (LEVELS * 2) + 40.dp).clearAndSetSemantics { contentDescription = told; role = Role.Image }) {
            val y = size.height / 2
            val gap = step.toPx()
            val taken = Array(LEVELS * 2) { ArrayList<ClosedFloatingPointRange<Float>>() }
            // Where a short line goes from a name down, or up, to the line of time.
            val stems = Array(LEVELS * 2) { ArrayList<Float>() }
            drawLine(colors.outline, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            val head = 6.dp.toPx()
            drawPath(Path().apply { moveTo(size.width, y); lineTo(size.width - head * 1.5f, y - head); lineTo(size.width - head * 1.5f, y + head); close() }, colors.outline)
            val nowX = NOW * size.width
            drawLine(colors.onSurface, Offset(nowX, gap), Offset(nowX, size.height - gap), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            val nowText = measurer.measure(now, nowStyle)
            val pad = 8.dp.toPx()
            drawText(nowText, topLeft = Offset(nowX - nowText.size.width / 2, gap - nowText.size.height))
            // It stands on the highest of the lines of names.
            taken[LEVELS - 1] += (nowX - nowText.size.width / 2 - pad)..(nowX + nowText.size.width / 2 + pad)
            // What lasts goes under the points that fall within it. The shortest names come nearest the line, where they are least in the way of the others.
            labels.map { (row, label) -> row to measurer.measure(label, style) }.sortedWith(compareBy({ !it.first.lasts }, { it.second.size.width })).forEach { (row, text) ->
                val place = PLACES.getValue(row.tense)
                val from = place.start * size.width
                val to = place.endInclusive * size.width
                val middle = (from + to) / 2
                if (row.lasts) {
                    drawLine(colors.primaryContainer, Offset(from, y), Offset(to, y), 16.dp.toPx(), StrokeCap.Round)
                    drawLine(colors.primary, Offset(from, y), Offset(to, y), 3.dp.toPx(), StrokeCap.Round)
                } else {
                    drawCircle(colors.primary, 6.dp.toPx(), Offset(middle, y))
                }
                // A name stays on its own side of now.
                val (first, last) = if (middle < nowX) 0f to nowX - pad else nowX + pad to size.width
                val left = (middle - text.size.width / 2).coerceIn(first, (last - text.size.width).coerceAtLeast(first))
                val span = (left - pad)..(left + text.size.width + pad)
                // What lasts is named under the line and what happens once over it: a line further, or on the other side, where another name is in the way.
                val sides = if (row.lasts) UNDER + OVER else OVER + UNDER
                fun nearer(level: Int) = level - level % LEVELS until level
                fun free(level: Int) = taken[level].none { it.start < span.endInclusive && span.start < it.endInclusive } && stems[level].none { it in span } && nearer(level).none { near -> taken[near].any { middle in it } }
                val level = sides.firstOrNull(::free) ?: sides[LEVELS - 1]
                taken[level] += span
                nearer(level).forEach { stems[it] += middle }
                val away = 14.dp.toPx() + gap * (level % LEVELS)
                val top = if (level < LEVELS) y - away - text.size.height else y + away
                if (level % LEVELS > 0) drawLine(colors.outline, Offset(middle, if (level < LEVELS) top + text.size.height else top), Offset(middle, if (level < LEVELS) y - 6.dp.toPx() else y + 8.dp.toPx()), 1.dp.toPx())
                drawText(text, topLeft = Offset(left, top))
            }
        }
    }
}

@Composable
private fun measurerHeight(style: TextStyle): Dp = with(LocalDensity.current) { style.lineHeight.toDp() }

/** How many lines of names there can be on either side. */
private const val LEVELS = 3
private val OVER = listOf(0, 1, 2)
private val UNDER = listOf(3, 4, 5)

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
                Text(meaning(row), style = MaterialTheme.typography.bodyLarge)
                if (row.words.isNotEmpty()) Text(stringResource(Res.string.compare_tenses_words, row.words.map { fr(it) }.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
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
