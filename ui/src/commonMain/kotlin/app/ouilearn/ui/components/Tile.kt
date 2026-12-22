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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing

/**
 * A place to go: an [icon], its [name], and one [line] about it, such as how far the learner is.
 * [notes] puts the icon on the yellow of a [NotePanel], for the tile that opens the learner's notes.
 */
@Immutable
data class Tile(val icon: ImageVector, val name: String, val line: String? = null, val notes: Boolean = false, val onClick: () -> Unit)

/**
 * [tiles] in rows of [columns], each row as tall as its tallest and with its names level. When a name
 * would need a second line, at a large text size or on a narrow page, each tile takes the whole width.
 * It measures the room first, so it can't stand in a parent that asks for its natural size ([IntrinsicSize]).
 */
@Composable
fun TileGrid(tiles: List<Tile>, modifier: Modifier = Modifier, columns: Int = 2) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val style = MaterialTheme.typography.titleSmall
        val room = (maxWidth - TILE_GAP * (columns - 1)) / columns - Spacing.l * 2
        val inColumns = labelsFit(tiles.map { it.name }, room, style, min = style.fontSize)
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            if (inColumns) {
                tiles.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                        row.forEach { TileInColumn(it, Modifier.weight(1f).fillMaxHeight(), lines = 2) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                tiles.forEach { TileInRow(it) }
            }
        }
    }
}

/** Something to practise at once, by an example of it: the [french], what it [means], and its [name]. */
@Immutable
data class ExampleTile(val french: String, val means: String, val name: String, val onClick: () -> Unit)

/**
 * [tiles] in rows of [columns], as [TileGrid] has them. Where an example or a name needs a second
 * line, each tile takes the whole width; side by side they are at least [minHeight] tall. [last] is one more place at the end of the grid.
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
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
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
            Text(tile.french, style = french, color = MaterialTheme.colorScheme.primary)
            Text(tile.means, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tile.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}

private val SMALLEST_EXAMPLE = 18.sp

/** Between two tiles, across and down. */
internal val TILE_GAP = 10.dp

/** [tile] with its icon at the top and its name at the bottom, however tall it is. The icon's own box adds to the room above it. */
@Composable
internal fun TileInColumn(tile: Tile, modifier: Modifier, inset: Dp = Spacing.l, lines: Int = 1) {
    Panel(tile.onClick, modifier.semantics { role = Role.Button }) {
        Column(Modifier.weight(1f).padding(horizontal = inset, vertical = Spacing.m), verticalArrangement = Arrangement.SpaceBetween) {
            TileIcon(tile)
            Column(Modifier.padding(top = Spacing.s)) {
                Text(tile.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                tile.line?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** [tile] across the whole width, for large text. */
@Composable
internal fun TileInRow(tile: Tile, modifier: Modifier = Modifier, chevron: Boolean = true) {
    Panel(tile.onClick, modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Row(
            Modifier.weight(1f).heightIn(min = 64.dp).padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            TileIcon(tile)
            Column(Modifier.weight(1f)) {
                Text(tile.name, style = MaterialTheme.typography.titleSmall)
                tile.line?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (chevron) Chevron()
        }
    }
}

@Composable
private fun TileIcon(tile: Tile) {
    val ground = if (tile.notes) Modifier.clip(MaterialTheme.shapes.small).background(LocalAccents.current.note) else Modifier
    Box(ground.size(32.dp), contentAlignment = if (tile.notes) Alignment.Center else Alignment.CenterStart) {
        Icon(
            tile.icon,
            contentDescription = null,
            tint = if (tile.notes) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}
