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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.CultureGroup
import app.ouilearn.core.reading.Joke
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.culture_classics
import app.ouilearn.ui.res.culture_life
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.AddToDay
import org.jetbrains.compose.resources.stringResource

/** Every text about culture, in its two groups, under the next one to read and the day's joke. */
@Composable
fun CultureScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val container = appContainer()
    val content by produceState<Pair<List<ReadingText>, List<Joke>>?>(null) {
        value = container.content.reading().texts.filter { it.culture != null } to container.content.jokes().jokes
    }
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle()
    ComeInWith(ready = content != null && settings != null)
    val padding = PaddingValues(start = Spacing.l, top = Spacing.s, end = Spacing.l, bottom = 32.dp)
    PageScaffold(topBar = { BackBar(stringResource(Res.string.culture_title), onBack) { InfoButton(FeatureInfo.Culture) } }) { inner ->
        val (texts, all) = content ?: return@PageScaffold StillReading(inner)
        val s = settings ?: return@PageScaffold StillReading(inner)
        val read = totals.readingsDone
        val today = studyToday()
        val jokes = remember(all, s.startLevel, today) { Culture.jokes(all, s.startLevel, today) }
        val next = remember(texts, s.startLevel, s.region, read) { Culture.next(texts, s.startLevel, read, s.region) }
        val state = rememberLazyListState()
        BoxWithConstraints(Modifier.padding(inner).fillMaxSize()) {
            val columns = if (LocalWideLayout.current) ((maxWidth - Spacing.l * 2 + GAP) / (CARD_WIDTH + GAP)).toInt().coerceAtLeast(1) else 1
            LazyScrollCueBox(state, MaterialTheme.colorScheme.background, Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state, padding, verticalArrangement = Arrangement.spacedBy(GAP)) {
                    item(key = "top") {
                        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
                            if (columns > 1 && next != null) {
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                                    FirstCulture(next, Modifier.weight(1f).fillMaxHeight()) { onOpen(next.id) }
                                    JokePanel(jokes, Modifier.weight(1f).fillMaxHeight())
                                }
                                AddToDay(TodayTile.Culture, RoutineKind.Culture)
                            } else {
                                if (next != null) FirstCulture(next, Modifier.fillMaxWidth()) { onOpen(next.id) }
                                AddToDay(TodayTile.Culture, RoutineKind.Culture)
                                JokePanel(jokes, Modifier.fillMaxWidth())
                            }
                        }
                    }
                    for (group in CultureGroup.entries) {
                        item(key = group.name) { GroupHeading(stringResource(if (group == CultureGroup.Life) Res.string.culture_life else Res.string.culture_classics), Modifier.padding(top = Spacing.s)) }
                        items(texts.filter { it.culture == group }.chunked(columns), key = { it.first().id }) { row ->
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                                for (text in row) CultureCard(text, text.id in read, Modifier.weight(1f).fillMaxHeight()) { onOpen(text.id) }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val GAP = 12.dp
private val CARD_WIDTH = 300.dp
