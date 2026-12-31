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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.Joke
import app.ouilearn.core.reading.JokeKind
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.from
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.ui.components.FoldRow
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.NoteText
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.WrappingRow
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.culture_all
import app.ouilearn.ui.res.culture_bar
import app.ouilearn.ui.res.culture_joke
import app.ouilearn.ui.res.culture_joke_next
import app.ouilearn.ui.res.culture_line
import app.ouilearn.ui.res.culture_next
import app.ouilearn.ui.res.culture_text_meta
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.culture_twister
import app.ouilearn.ui.res.culture_twister_how
import app.ouilearn.ui.res.reading_card_written
import app.ouilearn.ui.res.reading_from_france
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_read_it
import app.ouilearn.ui.res.reading_tag_quebec
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.AddToDay
import org.jetbrains.compose.resources.stringResource

/**
 * Culture among the texts, as one bar that keeps out of their way. Closed, it names the [next] text about it,
 * null once all are read. [open], it holds that text, the day's joke, and the way to the rest.
 */
@Composable
internal fun CulturePart(next: ReadingText?, jokes: List<Joke>, open: Boolean, onFold: (Boolean) -> Unit, onOpen: (String) -> Unit, onAll: () -> Unit, modifier: Modifier = Modifier) {
    val detail = if (next != null) stringResource(Res.string.culture_bar, fr(next.title)) else stringResource(Res.string.culture_line)
    Panel(modifier) {
        FoldRow(Icons.Outlined.Celebration, stringResource(Res.string.culture_title), open, { onFold(!open) }, Modifier.padding(horizontal = Spacing.l), detail.takeIf { !open }) {
            Column {
                if (next != null) {
                    PlaceRow(null, fr(next.title), next.hook?.let { en(it) }, { onOpen(next.id) }, Modifier.bleed(PLACE_INSET), french = true)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                JokeOfTheDay(jokes, Modifier.padding(vertical = Spacing.m))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PlaceRow(null, stringResource(Res.string.culture_all), null, onAll, Modifier.bleed(PLACE_INSET))
            }
        }
    }
}

/** The text to read next, on the Culture page, and the way to have one on Today or in the routine. */
@Composable
internal fun FirstCulture(text: ReadingText, modifier: Modifier, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(TitledMargins), verticalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(Res.string.culture_next), style = MaterialTheme.typography.labelLarge)
                Column {
                    Text(
                        saidInFrench(fr(text.title)),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                        modifier = Modifier.semantics { heading() },
                    )
                    text.hook?.let { Text(en(it), style = MaterialTheme.typography.bodyLarge) }
                }
                Text(stringResource(Res.string.culture_text_meta, stringResource(text.from.placeName), text.level.name, text.minutes), style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PanelButtons(Modifier.padding(top = Spacing.s)) {
                    Button(onClick = onOpen, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.reading_read_it)) }
                }
                AddToDay(TodayTile.Culture, RoutineKind.Culture)
            }
        }
    }
}

/** The day's joke in a panel of its own, on the Culture page. */
@Composable
internal fun JokePanel(jokes: List<Joke>, modifier: Modifier) {
    Panel(modifier) { JokeOfTheDay(jokes, Modifier.padding(TitledMargins)) }
}

/**
 * The first of [jokes], with the others behind a button, round and round. The answer, the English, and
 * why it is funny wait for the learner. Its words can be tapped only then: one of them often is the joke.
 */
@Composable
private fun JokeOfTheDay(jokes: List<Joke>, modifier: Modifier) {
    if (jokes.isEmpty()) return
    // Kept with the first one's ID, so that a new day starts at its own joke.
    var turn by rememberSaveable(jokes.first().id) { mutableIntStateOf(0) }
    val joke = jokes[turn % jokes.size]
    key(joke.id) { JokeCard(joke, modifier) { turn = (turn + 1) % jokes.size } }
}

@Composable
private fun JokeCard(joke: Joke, modifier: Modifier, onNext: () -> Unit) {
    val container = appContainer()
    val colors = MaterialTheme.colorScheme
    val twister = joke.kind == JokeKind.Twister
    var answered by rememberSaveable { mutableStateOf(twister) }
    val french = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(if (twister) Res.string.culture_twister else Res.string.culture_joke), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        FrenchText(fr(joke.ask), french, answered)
        if (twister) Text(stringResource(Res.string.culture_twister_how), style = MaterialTheme.typography.bodyMedium)
        Unfold(answered) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                joke.answer?.let { FrenchText(fr(it), french, answered = true, color = colors.primary) }
                Text(en(listOfNotNull(joke.askEn, joke.answerEn).joinToString("\n")), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                joke.why?.let { NoteText(en(it), MaterialTheme.typography.bodyMedium) }
            }
        }
        PanelButtons(Modifier.padding(top = Spacing.xs)) {
            FilledTonalButton(
                onClick = { if (answered) onNext() else answered = true },
                shapes = pressShapes(),
                border = panelOutline(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(if (answered) Res.string.culture_joke_next else Res.string.study_show_answer)) }
            OutlinedButton(
                onClick = {
                    val said = listOfNotNull(joke.ask, joke.answer.takeIf { answered }).joinToString("\n")
                    container.settingsState.value?.let { container.speaker.say(said, it) }
                },
                shapes = pressShapes(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(Res.string.action_listen), Modifier.padding(start = Spacing.s))
            }
        }
    }
}

/** A text on the Culture page, with where it is about, since both regions stand together there. */
@Composable
internal fun CultureCard(text: ReadingText, read: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Panel(onClick = onClick, modifier = modifier) {
        Row(Modifier.padding(TitledMargins).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            // The tags of cards side by side stand level, at the foot of each.
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(saidInFrench(fr(text.title)), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
                    text.hook?.let { Text(en(it), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                }
                WrappingRow(Modifier.padding(top = 8.dp)) {
                    Tag(stringResource(text.from.placeName), colors.secondaryContainer, colors.onSecondaryContainer)
                    Tag(text.level.name, colors.surfaceContainerHighest, colors.onSurfaceVariant)
                    Text(stringResource(Res.string.reading_card_written, text.minutes), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            if (read) Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.reading_read), tint = colors.primary)
        }
    }
}

/** Where a text is about, for its tag. A classic from France says whose it is, and most of them are. */
internal val ReadingText.place get() = region?.takeIf { it == Region.Quebec || kind == ReadingKind.Written }?.placeName

private val Region.placeName get() = if (this == Region.Quebec) Res.string.reading_tag_quebec else Res.string.reading_from_france
