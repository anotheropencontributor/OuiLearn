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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing

/**
 * A place to go: an [icon], its [name], and one [line] about it, such as how far the learner is, which
 * [spoken] says in full to a screen reader. [progress], from 0 to 1, draws that as a bar as well.
 * [chosen] is a short label for a tile the learner has picked out, which gets the colour of a choice.
 * A line in French is marked as such for a screen reader ([french]), and so is a name ([frenchName]).
 */
@Immutable
data class Tile(
    val icon: ImageVector,
    val name: String,
    val line: String? = null,
    val spoken: String? = line,
    val progress: Float? = null,
    val chosen: String? = null,
    val french: Boolean = false,
    val frenchName: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * [tiles] in rows of [columns], each row as tall as its tallest, with its names level at the top and
 * its lines and bars level at the bottom. One left alone at the end takes the whole width. A name may
 * take [nameLines] lines. Where one would need more, at a large text size or on a narrow page, there
 * are fewer columns, and in the end each tile takes the whole width. It measures the room first, so it can't stand in a parent that asks for its
 * natural size ([IntrinsicSize]). While the page slides in, only the first [rows] are there.
 */
@Composable
fun TileGrid(tiles: List<Tile>, modifier: Modifier = Modifier, columns: Int = 2, nameLines: Int = 1, rows: Int = Int.MAX_VALUE) {
    val there = if (slidIn()) Int.MAX_VALUE else rows
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fit = tileFit(tiles.map { it.name }, tiles.mapNotNull { it.chosen }, maxWidth, columns, nameLines)
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            val bars = tiles.any { it.progress != null }
            tiles.chunked(fit?.columns ?: 1).take(there).forEach { TileGridRow(it, fit, bars) }
        }
    }
}

/**
 * One row of a [TileGrid], for a page that lists the rows itself. Without a [fit] its one tile takes the whole width.
 * With [bars], a tile that has nothing done yet shows an empty bar, so that every row of the grid is alike.
 */
@Composable
internal fun TileGridRow(row: List<Tile>, fit: TileFit?, bars: Boolean) {
    if (fit == null || (row.size == 1 && fit.columns > 1)) return TileInRow(row.single(), bar = bars)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        row.forEach { TileInGrid(it, fit, bars, Modifier.weight(1f).fillMaxHeight()) }
        repeat(fit.columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Something to practise at once: its [name], and an example of it in [french] with what that [means]. [about] is what a button in its corner opens. */
@Immutable
data class ExampleTile(val french: String, val means: String, val name: String, val about: TileAbout? = null, val onClick: () -> Unit)

/** The button that says more about a tile: its [label] and what it does. */
@Immutable
data class TileAbout(val label: String, val onClick: () -> Unit)

/**
 * [tiles] in rows of [columns], the last row shared by those that are left. Where a name or an example
 * needs a second line, each tile takes the whole width; side by side they are at least [minHeight]
 * tall. [last] is one more place at the end of the grid.
 */
@Composable
fun ExampleTileGrid(tiles: List<ExampleTile>, columns: Int, modifier: Modifier = Modifier, minHeight: Dp = 0.dp, last: (@Composable (Modifier) -> Unit)? = null) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val whole = MaterialTheme.typography.titleLarge
        val example = ExampleStyle.copy(fontFamily = LocalCardFont.current)
        val sides = Spacing.l + if (tiles.any { it.about != null }) ABOUT else Spacing.l
        fun room(across: Int) = (maxWidth - TILE_GAP * (across - 1)) / across - sides
        // Half as many, and not one fewer, so that the rows of an even number of tiles stay full.
        val fits = generateSequence(columns) { it / 2 }.takeWhile { it > 1 }.toList().firstOrNull { across ->
            labelsFit(tiles.map { it.name }, room(across), whole, min = SMALLEST_NAME) && labelsFit(tiles.map { it.french }, room(across), example, min = example.fontSize)
        }
        val name = if (fits != null) whole.copy(fontSize = sharedLabelSize(tiles.map { it.name }, room(fits), whole, min = SMALLEST_NAME)) else whole
        // On a phone too narrow for the full size, the page has less height to give as well.
        val least = if (fits != null && name.fontSize == whole.fontSize) minHeight else 0.dp
        val across = fits ?: 1
        val places: List<@Composable (Modifier) -> Unit> = tiles.map { tile -> @Composable { place: Modifier -> Example(tile, name, example, place) } } + listOfNotNull(last)
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            places.chunked(across).forEach { row ->
                Row(Modifier.heightIn(min = least).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    row.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

@Composable
private fun Example(tile: ExampleTile, name: TextStyle, example: TextStyle, modifier: Modifier) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        Row(Modifier.weight(1f)) {
            // In the middle of a tile that another in its row makes taller.
            val margins = if (tile.about == null) headlineMargins() else PaddingValues(start = Spacing.l, top = Spacing.m, bottom = Spacing.m)
            Column(Modifier.weight(1f).fillMaxHeight().padding(margins), verticalArrangement = Arrangement.Center) {
                Text(tile.name, style = name)
                Text(saidInFrench(tile.french), style = example, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.xs))
                Text(tile.means, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            tile.about?.let { about ->
                Tip(about.label) {
                    IconButton(about.onClick) { Icon(Icons.Outlined.Info, contentDescription = about.label, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private val SMALLEST_NAME = 16.sp

/** The button in the corner of a tile. */
private val ABOUT = 48.dp

/**
 * [tiles] no larger than what they hold: two across on a phone, with the icon over the name, and three or four on a
 * wide page, with the icon beside it. They share [height] only as far as it doesn't leave them empty. One left
 * over fills its row. Where the text is too large for two across, each tile gets a row. Groups of tiles on one
 * page look [alike] when each is given all of them, and [rowHeight] in place of a height to share.
 */
@Composable
fun SquareTiles(tiles: List<Tile>, height: Dp = Dp.Unspecified, alike: List<Tile> = tiles, rowHeight: Dp = Dp.Unspecified) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        fun wide(columns: Int) = (maxWidth - TILE_GAP * (columns - 1)) / columns
        val small = MaterialTheme.typography.titleSmall
        val line = MaterialTheme.typography.bodySmall
        val large = nameBesideIcon()
        val largeLine = MaterialTheme.typography.bodyMedium
        fun tall(rows: Int, highest: Dp) = (if (rowHeight.isSpecified) rowHeight else (height - TILE_GAP * (rows - 1)) / rows).coerceIn(0.dp, highest)
        fun beside(columns: Int, inset: Dp) = wide(columns) - inset * 2 - BESIDE_ICON - Spacing.l
        // Every group on the page has the same room at the sides, so the narrowest tiles decide. No name takes one more line for it.
        val roomForMore = labelsFit(alike.mapNotNull { it.line }, beside(4, Spacing.xl), largeLine, min = largeLine.fontSize) &&
            alike.none { tile ->
                (1..2).any { lines ->
                    labelsFit(listOf(tile.name), beside(4, Spacing.l), large, min = large.fontSize, lines = lines) &&
                        !labelsFit(listOf(tile.name), beside(4, Spacing.xl), large, min = large.fontSize, lines = lines)
                }
            }
        val across = listOf(4, 3).filter { tiles.size % it == 0 }.flatMap { count ->
            // A tile that grows past what it holds gets about the same room at its sides.
            val grown = roomForMore && tall(tiles.size / count, HIGHEST_BESIDE) >= ROOMY_BESIDE
            (1..3).map { SquareFit(count, if (grown) Spacing.xl else Spacing.l, large, largeLine, beside = true, names = it) } +
                // A count is longer than the examples it takes the place of, and shouldn't double the rows on a laptop.
                (1..3).map { SquareFit(count, Spacing.l, large, line, beside = true, names = it) }.filter { wide(count) >= BESIDE_WIDTH } +
                SquareFit(count, Spacing.l, small, line, beside = true)
        } +
            listOfNotNull(
                SquareFit(2, Spacing.l, large, largeLine, beside = true, names = 2).takeIf { wide(2) >= BESIDE_WIDTH },
                SquareFit(2, Spacing.l, small, line),
                SquareFit(2, Spacing.m, small, line),
                SquareFit(2, Spacing.m, small, line, names = 2),
                SquareFit(2, Spacing.m, small, line, names = 2, lines = 2),
            )
        val fit = across.firstOrNull { fit ->
            val room = if (fit.beside) beside(fit.columns, fit.inset) else wide(fit.columns) - fit.inset * 2
            labelsFit(alike.map { it.name }, room, fit.name, min = fit.name.fontSize, lines = fit.names) &&
                labelsFit(alike.mapNotNull { it.line }, room, fit.line, min = fit.line.fontSize, lines = fit.lines)
        }
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            if (fit == null) return@Column tiles.forEach { TileInRow(it) }
            val rows = tiles.chunked(fit.columns)
            val tall = tall(rows.size, if (fit.beside) HIGHEST_BESIDE else HIGHEST_SQUARE)
            rows.forEach { row ->
                Row(Modifier.heightIn(min = tall).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    row.forEach { SquareTile(it, fit, fit.beside || row.size < fit.columns, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

/** One way to stand [SquareTiles]: with the icon [beside] the name or over it, and how many lines the text may take. */
private class SquareFit(val columns: Int, val inset: Dp, val name: TextStyle, val line: TextStyle, val beside: Boolean = false, val names: Int = 1, val lines: Int = 1)

/** About the same room on every side of what [tile] says. */
@Composable
private fun SquareTile(tile: Tile, fit: SquareFit, beside: Boolean, modifier: Modifier) {
    val icon = @Composable { place: Modifier -> Icon(tile.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = place) }
    val text = @Composable {
        Column {
            Text(if (tile.frenchName) saidInFrench(tile.name) else AnnotatedString(tile.name), style = fit.name, maxLines = fit.names)
            tile.line?.let { TileLine(tile, it, maxLines = fit.lines, style = fit.line) }
        }
    }
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        if (beside) {
            // A grown tile has the height for a name of two lines, so it stays as tall as the others.
            val over = if (fit.inset > Spacing.l) Spacing.m else fit.inset
            Row(Modifier.weight(1f).padding(horizontal = fit.inset, vertical = over), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                icon(Modifier.size(BESIDE_ICON))
                text()
            }
        } else {
            Column(Modifier.weight(1f).padding(fit.inset), verticalArrangement = Arrangement.SpaceBetween) {
                // An icon has a margin of its own, which would set it in from the text under it.
                icon(Modifier.offset(-ICON_MARGIN, -ICON_MARGIN).size(SQUARE_ICON))
                Box(Modifier.padding(top = Spacing.s)) { text() }
            }
        }
    }
}

private val SQUARE_ICON = 32.dp
private val BESIDE_ICON = 40.dp
private val ICON_MARGIN = 3.dp

/** A tile this wide has the icon beside the name with two across as well, and room for it with more. */
private val BESIDE_WIDTH = 240.dp

/** Taller than this, a tile is mostly empty. */
private val HIGHEST_SQUARE = 112.dp

/** The same with the icon beside the name, which leaves about [Spacing.xl] over and under them. */
private val HIGHEST_BESIDE = 96.dp

/** From this height the room over and under them is nearer to that than to [Spacing.l]. */
private val ROOMY_BESIDE = 88.dp

/** How [TileGrid]'s tiles stand beside each other: the room at their edges and the size of their names. */
@Immutable
internal class TileFit(val columns: Int, val nameLines: Int, val inset: Dp, val nameSize: TextUnit)

/**
 * As many columns as the [names] fit across [width], up to [columns], or null where not even two do. Names that may
 * wrap get a little smaller first. [chosen] is what the chosen tiles say beside their icon.
 */
@Composable
internal fun tileFit(names: List<String>, chosen: List<String>, width: Dp, columns: Int, nameLines: Int): TileFit? {
    val style = MaterialTheme.typography.titleSmall
    val small = MaterialTheme.typography.labelMedium
    val inset = if (nameLines == 1) Spacing.l else Spacing.m
    return tileFits(names.size, columns, nameLines, inset, style.fontSize).firstOrNull { fit ->
        val room = (width - TILE_GAP * (fit.columns - 1)) / fit.columns - inset * 2
        labelsFit(names, room, style, min = fit.nameSize, lines = nameLines) &&
            labelsFit(chosen, room - TILE_ICON - Spacing.s, small, min = small.fontSize)
    }
}

/** What to try for [count] tiles, best first. In a wide grid, no tile is left alone in the last row. */
private fun tileFits(count: Int, columns: Int, nameLines: Int, inset: Dp, size: TextUnit): List<TileFit> =
    (columns downTo minOf(columns, 2)).filter { it <= NARROW_GRID || count % it != 1 }.map { TileFit(it, nameLines, inset, size) } +
        if (nameLines == 1) emptyList() else listOf(0.95f, 0.9f, 0.83f).map { TileFit(2, nameLines, inset, size * it) }

/** Between two tiles, across and down. */
internal val TILE_GAP = 10.dp
private val TILE_ICON = 32.dp

/** A grid of up to this many columns keeps them, even with a tile alone at its end. */
private const val NARROW_GRID = 4
private val TILE_BAR = 4.dp

/** Whether text is well above its usual size, by the app's setting or the device's. */
@Composable
internal fun largeText(): Boolean = with(LocalDensity.current) { MaterialTheme.typography.titleSmall.lineHeight.toDp() } > LARGE_LINE

/** A line of a tile's name taller than this means large text. At the usual size it is 20 dp. */
private val LARGE_LINE = 22.dp

@Composable
private fun TileInGrid(tile: Tile, fit: TileFit, bars: Boolean, modifier: Modifier) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }, open = tile.chosen != null) {
        Column(Modifier.padding(horizontal = fit.inset, vertical = if (fit.nameLines == 1) Spacing.m else Spacing.l).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TileIcon(tile)
                tile.chosen?.let {
                    Spacer(Modifier.weight(1f))
                    Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            Text(
                tile.name,
                style = MaterialTheme.typography.titleSmall,
                fontSize = fit.nameSize,
                lineHeight = MaterialTheme.typography.titleSmall.run { lineHeight * (fit.nameSize.value / fontSize.value) },
                maxLines = fit.nameLines,
                modifier = Modifier.padding(top = Spacing.m),
            )
            Spacer(Modifier.weight(1f).heightIn(min = if (fit.nameLines == 1) 0.dp else 4.dp))
            tile.line?.let { TileLine(tile, it, maxLines = if (fit.nameLines == 1 && largeText()) 2 else 1) }
            if (bars) StartedBar(tile.progress ?: 0f, Modifier.padding(top = Spacing.s), chosen = tile.chosen != null)
        }
    }
}

/**
 * [tile] with its icon at the top and its name at the bottom, however tall it is, over the room of
 * [lines] lines.
 */
@Composable
internal fun TileInColumn(tile: Tile, modifier: Modifier, inset: Dp = Spacing.l, lines: Int = 1) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        Column(Modifier.weight(1f).padding(horizontal = inset, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            TileIcon(tile)
            Column(Modifier.padding(top = Spacing.m)) {
                Text(tile.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                tile.line?.let { TileLine(tile, it, maxLines = lines, minLines = lines) }
            }
        }
    }
}

/**
 * [tile] with its icon at the end and larger text beside it, for the wide, low tiles of a computer's window.
 * Its line can take a second one. Whoever shows it checks that the names fit beside [TILE_END_ICON].
 */
@Composable
internal fun TileWithIconAtEnd(tile: Tile, modifier: Modifier, inset: Dp, name: TextStyle) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        Row(
            Modifier.weight(1f).padding(horizontal = inset, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TILE_END_GAP),
        ) {
            Column(Modifier.weight(1f)) {
                Text(tile.name, style = name, maxLines = 1)
                tile.line?.let { TileLine(tile, it, maxLines = 2, style = MaterialTheme.typography.bodyMedium) }
            }
            Icon(tile.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(TILE_END_ICON))
        }
    }
}

/** The name of a tile that has its icon at the end. */
@Composable
internal fun nameBesideIcon(): TextStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 18.sp, lineHeight = 24.sp)

internal val TILE_END_ICON = 28.dp
internal val TILE_END_GAP = Spacing.m

/** [tile] across the whole width, for large text. With [bar], it shows one even with nothing done yet. */
@Composable
internal fun TileInRow(tile: Tile, modifier: Modifier = Modifier, chevron: Boolean = true, bar: Boolean = tile.progress != null) {
    Panel(tile.onClick, modifier.fillMaxWidth().semantics { role = Role.Button }, open = tile.chosen != null) {
        // Not `weight`: a page that scrolls has no height to share, and the tile would get none.
        Row(
            Modifier.fillMaxHeight().heightIn(min = 64.dp).padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            TileIcon(tile)
            Column(Modifier.weight(1f)) {
                tile.chosen?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                Text(tile.name, style = MaterialTheme.typography.titleSmall.linesToSize(), autoSize = WholeWords(min = 10.sp, max = MaterialTheme.typography.titleSmall.fontSize))
                tile.line?.let { TileLine(tile, it, maxLines = Int.MAX_VALUE) }
                if (bar) StartedBar(tile.progress ?: 0f, Modifier.padding(top = Spacing.s), chosen = tile.chosen != null)
            }
            if (chevron) Chevron()
        }
    }
}

@Composable
private fun TileLine(tile: Tile, line: String, maxLines: Int, minLines: Int = 1, style: TextStyle = MaterialTheme.typography.bodySmall) {
    Text(
        if (tile.french) saidInFrench(line) else AnnotatedString(line),
        style = style,
        color = if (tile.chosen != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        minLines = minLines,
        overflow = TextOverflow.Ellipsis,
        modifier = if (tile.spoken == line) Modifier else Modifier.readAs(tile.spoken.orEmpty()),
    )
}

/**
 * How much of something is done, from 0 to 1, under the numbers that say it. [chosen] is for one on the colour of a choice.
 */
@Composable
fun StartedBar(progress: Float, modifier: Modifier = Modifier, chosen: Boolean = false) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier.fillMaxWidth().height(TILE_BAR).clearAndSetSemantics {},
        trackColor = if (chosen) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
private fun TileIcon(tile: Tile) {
    // Only as high as the icon, so that the margin over it is the one under the last line.
    Box(Modifier.width(TILE_ICON), contentAlignment = Alignment.CenterStart) {
        Icon(
            tile.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}
