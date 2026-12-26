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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.LessonProgress
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.lessons_points
import app.ouilearn.ui.res.lessons_rewards_turn_off
import app.ouilearn.ui.res.lessons_stars_total
import app.ouilearn.ui.res.rewards_count_gender
import app.ouilearn.ui.res.rewards_count_lessons
import app.ouilearn.ui.res.rewards_count_other_reviews
import app.ouilearn.ui.res.rewards_count_readings
import app.ouilearn.ui.res.rewards_count_reviews
import app.ouilearn.ui.res.rewards_count_rounds
import app.ouilearn.ui.res.rewards_count_topic_reviews
import app.ouilearn.ui.res.rewards_row_reviews
import app.ouilearn.ui.res.rewards_row_topics
import app.ouilearn.ui.res.rewards_sheet_intro
import app.ouilearn.ui.res.rewards_topics_none
import app.ouilearn.ui.res.stats_rewards_title
import app.ouilearn.ui.routine.activity
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Top-bar trophy button that opens [RewardsBreakdownSheet] when Stars and points are enabled. */
@Composable
fun RewardsButton() {
    val item = rewardsItem() ?: return
    BarButton(item.label, item.symbol, onClick = item.onClick) {
        Tip(item.label) {
            IconButton(onClick = item.onClick) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = item.label,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** The same as an entry of a page's ⋮ menu, or null while stars and points are off. It shows the sheet itself. */
@Composable
fun rewardsItem(): MenuItem? {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    if (settings?.lessonRewards != true) return null
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) RewardsBreakdownSheet(onDismiss = { open = false })
    return MenuItem(stringResource(Res.string.stats_rewards_title), "trophy") { open = true }
}

/** Detailed breakdown of optional Stars and points across FSRS reviews, lessons, and practice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewardsBreakdownSheet(onDismiss: () -> Unit) {
    val container = appContainer()
    val overview by remember { container.stats.overview() }.collectAsStateWithLifecycle(null)
    val records by container.lessonProgress.records.collectAsStateWithLifecycle()
    val activity by container.activityProgress.totals.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val topics = settings?.topics.orEmpty().sorted()
    val topicReviews by remember(topics) { container.stats.observeTopicReviews(topics) }.collectAsStateWithLifecycle(0)

    val fsrsReviews = overview?.totalReviews ?: 0
    val fsrsPoints = fsrsReviews * 2
    val otherReviews = (fsrsReviews - topicReviews).coerceAtLeast(0)
    val marks by container.lessonProgress.marks.collectAsStateWithLifecycle()
    val lessonsDone = LessonProgress.done(records, marks).size
    val lessonPoints = records.values.sumOf { it.points }
    val lessonStars = records.values.sumOf { it.stars }
    val totalPoints = fsrsPoints + lessonPoints + activity.practicePoints
    val totalStars = lessonStars + activity.practiceStars

    AppSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(Res.string.stats_rewards_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    shape = MaterialTheme.shapes.large,
                    border = panelOutline(),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                pluralStringResource(Res.plurals.lessons_points, totalPoints, grouped(totalPoints)),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                pluralStringResource(Res.plurals.lessons_stars_total, totalStars, grouped(totalStars)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Text(
                    stringResource(Res.string.rewards_sheet_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                RewardRow(
                    label = stringResource(Res.string.rewards_row_reviews),
                    detail = if (topics.isEmpty()) {
                        pluralStringResource(Res.plurals.rewards_count_reviews, otherReviews, grouped(otherReviews))
                    } else {
                        pluralStringResource(Res.plurals.rewards_count_other_reviews, otherReviews, grouped(otherReviews))
                    },
                    points = otherReviews * 2,
                    stars = 0,
                )
                RewardRow(
                    label = stringResource(Res.string.rewards_row_topics),
                    detail = if (topics.isEmpty()) {
                        stringResource(Res.string.rewards_topics_none)
                    } else {
                        pluralStringResource(Res.plurals.rewards_count_topic_reviews, fsrsReviews - otherReviews, grouped(fsrsReviews - otherReviews))
                    },
                    points = (fsrsReviews - otherReviews) * 2,
                    stars = 0,
                )
                RewardRow(
                    label = stringResource(RoutineKind.Lessons.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_lessons, lessonsDone, grouped(lessonsDone)),
                    points = lessonPoints,
                    stars = lessonStars,
                )
                RewardRow(
                    label = stringResource(RoutineKind.Readings.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_readings, activity.readingsDone.size, grouped(activity.readingsDone.size)),
                    points = activity.readingsDone.size * 25,
                    stars = activity.readingsDone.size,
                )
                RewardRow(
                    label = stringResource(RoutineKind.LeOuLa.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_gender, activity.genderRight, grouped(activity.genderRight)),
                    points = activity.genderRight * 2,
                    stars = activity.genderRight / 20,
                )
                RewardRow(
                    label = stringResource(RoutineKind.Conjugation.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_gender, activity.conjugationRight, grouped(activity.conjugationRight)),
                    points = activity.conjugationRight * 2,
                    stars = activity.conjugationRight / 20,
                )
                PhraseKind.entries.forEach { kind ->
                    val right = activity.right(kind)
                    RewardRow(
                        label = stringResource(kind.title),
                        detail = pluralStringResource(Res.plurals.rewards_count_gender, right, grouped(right)),
                        points = right * 2,
                        stars = right / 20,
                    )
                }
                RewardRow(
                    label = stringResource(RoutineKind.Mistakes.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_rounds, activity.mistakeDrills, grouped(activity.mistakeDrills)),
                    points = activity.mistakeDrills * 20,
                    stars = activity.mistakeDrills,
                )
                RewardRow(
                    label = stringResource(RoutineKind.Situations.activity.title),
                    detail = pluralStringResource(Res.plurals.rewards_count_rounds, activity.situationDrills, grouped(activity.situationDrills)),
                    points = activity.situationDrills * 20,
                    stars = activity.situationDrills,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    // The app's scope, not the sheet's: closing the sheet would cancel the write half done.
                    onClick = {
                        container.scope.launch { container.settings.update { it.copy(lessonRewards = false) } }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(Res.string.lessons_rewards_turn_off))
                }
            }
        }
    }
}

@Composable
private fun RewardRow(label: String, detail: String, points: Int, stars: Int) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                pluralStringResource(Res.plurals.lessons_points, points, grouped(points)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (stars > 0) {
                Text(
                    pluralStringResource(Res.plurals.lessons_stars_total, stars, grouped(stars)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
