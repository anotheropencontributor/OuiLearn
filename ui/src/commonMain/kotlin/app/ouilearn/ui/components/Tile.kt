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
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing

/**
 * A place to go: an [icon], its [name], and one [line] about it, such as how far the learner is, which
 * [spoken] says in full to a screen reader. [progress], from 0 to 1, draws that as a bar as well.
 * [chosen] is a short label for a tile the learner has picked out, which gets the colour of a choice.
 */
@Immutable
data class Tile(
    val icon: ImageVector,
    val name: String,
    val line: String? = null,
    val spoken: String? = line,
    val progress: Float? = null,
    val chosen: String? = null,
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
        val fit = tileFit(tiles, columns, nameLines)
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            if (fit != null) {
                tiles.chunked(fit.columns).take(there).forEach { row ->
                    if (row.size == 1 && fit.columns > 1) {
                        TileInRow(row.single())
                        return@forEach
                    }
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                        val bars = row.any { it.progress != null }
                        row.forEach { TileInGrid(it, fit, bars, Modifier.weight(1f).fillMaxHeight()) }
                        repeat(fit.columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                tiles.take(there).forEach { TileInRow(it) }
            }
        }
    }
}

/** Something to practise at once, by an example of it: the [french], what it [means], and its [name]. */
@Immutable
data class ExampleTile(val french: String, val means: String, val name: String, val onClick: () -> Unit)

/**
 * [tiles] in rows of [columns], the last row shared by those that are left. Where an example or a name
 * needs a second line, each tile takes the whole width; side by side they are at least [minHeight]
 * tall. [last] is one more place at the end of the grid.
 */
@Composable
fun ExampleTileGrid(tiles: List<ExampleTile>, columns: Int, modifier: Modifier = Modifier, minHeight: Dp = 0.dp, last: (@Composable (Modifier) -> Unit)? = null) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val whole = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current, fontWeight = FontWeight.Medium)
        val name = MaterialTheme.typography.titleSmall
        val room = (maxWidth - TILE_GAP * (columns - 1)) / columns - Spacing.l * 2
        val inColumns = labelsFit(tiles.map { it.french }, room, whole, min = SMALLEST_EXAMPLE) && labelsFit(tiles.map { it.name }, room, name, min = name.fontSize)
        val french = if (inColumns) whole.copy(fontSize = sharedLabelSize(tiles.map { it.french }, room, whole, min = SMALLEST_EXAMPLE)) else whole
        // On a phone too narrow for the full size, the page has less height to give as well.
        val least = if (inColumns && french.fontSize == whole.fontSize) minHeight else 0.dp
        val across = if (inColumns) columns else 1
        val places: List<@Composable (Modifier) -> Unit> = tiles.map { tile -> @Composable { place: Modifier -> Example(tile, french, place) } } + listOfNotNull(last)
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
private fun Example(tile: ExampleTile, french: TextStyle, modifier: Modifier) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        // In the middle of a tile that another in its row makes taller.
        Column(Modifier.weight(1f).padding(Spacing.l), verticalArrangement = Arrangement.Center) {
            Text(saidInFrench(tile.french), style = french, color = MaterialTheme.colorScheme.primary)
            Text(tile.means, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tile.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}

private val SMALLEST_EXAMPLE = 18.sp

/** How [TileGrid]'s tiles stand beside each other: the room at their edges and the size of their names. */
@Immutable
private class TileFit(val columns: Int, val nameLines: Int, val inset: Dp, val nameSize: TextUnit)

/** As many columns as the names fit, up to [columns], or null where not even two do. Names that may wrap get a little smaller first. */
@Composable
private fun BoxWithConstraintsScope.tileFit(tiles: List<Tile>, columns: Int, nameLines: Int): TileFit? {
    val style = MaterialTheme.typography.titleSmall
    val small = MaterialTheme.typography.labelMedium
    val names = tiles.map { it.name }
    val chosen = tiles.mapNotNull { it.chosen }
    val inset = if (nameLines == 1) Spacing.l else Spacing.m
    return tileFits(tiles.size, columns, nameLines, inset, style.fontSize).firstOrNull { fit ->
        val room = (maxWidth - TILE_GAP * (fit.columns - 1)) / fit.columns - inset * 2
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

/** [bars] keeps the room of a bar in a tile without one, so that its line is level with those beside it. */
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
                modifier = Modifier.padding(top = Spacing.s),
            )
            Spacer(Modifier.weight(1f).heightIn(min = if (fit.nameLines == 1) 0.dp else 4.dp))
            tile.line?.let { TileLine(tile, it, maxLines = if (fit.nameLines == 1 && largeText()) 2 else 1) }
            if (bars) StartedBar(tile.progress, Modifier.padding(top = Spacing.s), chosen = tile.chosen != null)
        }
    }
}

/**
 * [tile] with its icon at the top and its name at the bottom, however tall it is, over the room of
 * [lines] lines. The icon's own box adds to the room above it.
 */
@Composable
internal fun TileInColumn(tile: Tile, modifier: Modifier, inset: Dp = Spacing.l, lines: Int = 1) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        Column(Modifier.weight(1f).padding(horizontal = inset, vertical = Spacing.m), verticalArrangement = Arrangement.SpaceBetween) {
            TileIcon(tile)
            Column(Modifier.padding(top = Spacing.s)) {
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

/** [tile] across the whole width, for large text. */
@Composable
internal fun TileInRow(tile: Tile, modifier: Modifier = Modifier, chevron: Boolean = true) {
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
                if (tile.progress != null) StartedBar(tile.progress, Modifier.padding(top = Spacing.s), chosen = tile.chosen != null)
            }
            if (chevron) Chevron()
        }
    }
}

@Composable
private fun TileLine(tile: Tile, line: String, maxLines: Int, minLines: Int = 1, style: TextStyle = MaterialTheme.typography.bodySmall) {
    Text(
        line,
        style = style,
        color = if (tile.chosen != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        minLines = minLines,
        overflow = TextOverflow.Ellipsis,
        modifier = if (tile.spoken == line) Modifier else Modifier.readAs(tile.spoken.orEmpty()),
    )
}

/**
 * How much of something is done, from 0 to 1, under the numbers that say it, or only the room of the
 * bar where [progress] is null. [chosen] is for one on the colour of a choice.
 */
@Composable
fun StartedBar(progress: Float?, modifier: Modifier = Modifier, chosen: Boolean = false) {
    if (progress == null) {
        Spacer(modifier.height(TILE_BAR))
        return
    }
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
    Box(Modifier.size(TILE_ICON), contentAlignment = Alignment.CenterStart) {
        Icon(
            tile.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}
