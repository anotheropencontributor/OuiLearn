/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.components.EmphasizedDecelerateEasing
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.IconBadge
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.countUp
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.LessonLibrary
import app.ouilearn.ui.lessons.LessonsUi
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.animSpring
import app.ouilearn.ui.tutorial.TutorialDialog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUi(
    val settings: Settings,
    val today: TodayProgress,
    val untriaged: Int,
    val topics: List<Topic>,
    val lessons: LessonsUi?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val container: AppContainer) : ViewModel() {
    fun tutorialDone() = viewModelScope.launch { container.settings.update { it.copy(tutorialSeen = true) } }

    private val lessons = LessonLibrary(container, viewModelScope)

    /** Words studied since the last visit change which lesson fits best. */
    fun refresh() = lessons.refresh()

    /** A story or poem at the learner's level, a different one each study day. */
    val reading: StateFlow<ReadingText?> = container.settings.settings
        .map { it.startLevel to it.dayStartHour }
        .distinctUntilChanged()
        .flatMapLatest { (startLevel, dayStartHour) ->
            flow {
                container.deckReady.first { it }
                val level = if (startLevel == Level.C2) Level.C1 else startLevel
                val texts = container.deck.reading().texts.filter { it.level == level }
                if (texts.isEmpty()) return@flow emit(null)
                val day = StudyDay(dayStartHour)
                while (true) {
                    val now = System.currentTimeMillis()
                    emit(texts[Math.floorMod(day.date(now).toEpochDay(), texts.size.toLong()).toInt()])
                    // In steps, as a coroutine's delay stops counting while the phone sleeps.
                    delay((day.end(now) - now + 1_000).coerceIn(1_000L, 60_000L))
                }
            }.distinctUntilChanged()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val readingTitles: StateFlow<Map<String, String>> = flow {
        container.deckReady.first { it }
        emit(container.deck.reading().texts.associate { it.id to it.title })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val state: StateFlow<TodayUi?> =
        combine(
            container.settings.settings,
            container.stats.today(),
            container.settings.settings
                .distinctUntilChangedBy { listOf(it.startLevel, it.decksToStudy, it.topics, it.regionsToStudy) }
                .flatMapLatest { container.study.observeUntriaged(it) },
            flow { emit(container.deck.topics()) },
            lessons.state,
        ) { s, t, u, topics, l -> TodayUi(s, t, u, topics, l) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMixEasierWords(on: Boolean) {
        viewModelScope.launch { container.settings.update { it.copy(mixEasierWords = on) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onStudy: () -> Unit,
    onStudyReviews: () -> Unit = onStudy,
    onStudyNew: () -> Unit = onStudy,
    onStudyTopic: (String) -> Unit = {},
    onTriage: () -> Unit,
    onPickWords: () -> Unit,
    onTopics: () -> Unit,
    onGender: () -> Unit,
    onGenderDrill: (infinite: Boolean, endingsMode: Boolean) -> Unit = { _, _ -> onGender() },
    onConjugation: () -> Unit = {},
    onLesson: (String) -> Unit,
    onLessons: () -> Unit,
    onReading: (String) -> Unit = {},
    onAddCard: () -> Unit = {},
) {
    val container = app.ouilearn.ui.components.appContainer()
    val vm = appViewModel { TodayViewModel(it) }
    val data by vm.state.collectAsStateWithLifecycle()
    val reading by vm.reading.collectAsStateWithLifecycle()
    val readingTitles by vm.readingTitles.collectAsStateWithLifecycle()
    val lastActivity by container.lastActivity.current.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onAddCard) {
                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_add_card))
                    }
                },
            )
        },
    ) { padding ->
        val (settings, today, untriaged, topics, lessons) = data ?: return@Scaffold
        val scroll = rememberScrollState()
        ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            showScrollbar = false,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GoalCard(settings, today, Modifier.entrance(rememberEntrance(0)))

                Row(
                    Modifier.entrance(rememberEntrance(1)).height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CountCard(
                        label = stringResource(R.string.today_due),
                        actionHint = stringResource(R.string.today_review_only),
                        value = today.dueNow,
                        icon = Icons.Outlined.Replay,
                        onClick = onStudyReviews,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    CountCard(
                        label = stringResource(R.string.today_new),
                        actionHint = stringResource(R.string.today_new_only),
                        value = today.newAvailable,
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = onStudyNew,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }

                val hasWork = today.dueNow + today.newAvailable > 0
                Column(Modifier.entrance(rememberEntrance(2)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onStudy,
                        enabled = hasWork,
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(if (today.reviewedToday == 0) R.string.today_start else R.string.today_continue))
                    }
                    if (!hasWork) {
                        Text(
                            stringResource(R.string.today_all_caught_up),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    lastActivity?.let { last ->
                        val french = frenchUi()
                        val (featureLabel, onResume) = when (last.kind) {
                            app.ouilearn.data.ActivityKind.Gender -> when (last.targetId) {
                                "endings" -> "${stringResource(R.string.gender_title)} · ${stringResource(R.string.gender_mode_endings)}" to { onGenderDrill(false, true) }
                                "infinite" -> "${stringResource(R.string.gender_title)} · ${stringResource(R.string.gender_mode_infinite)}" to { onGenderDrill(true, false) }
                                "round" -> "${stringResource(R.string.gender_title)} · ${stringResource(R.string.gender_mode_round)}" to { onGenderDrill(false, false) }
                                else -> stringResource(R.string.gender_title) to onGender
                            }
                            app.ouilearn.data.ActivityKind.Topic -> {
                                val t = topics.firstOrNull { it.id == last.targetId }
                                val name = t?.let { "${stringResource(R.string.topics_title)} · ${it.title(french)}" }
                                    ?: stringResource(R.string.topics_title)
                                name to { if (t != null) onStudyTopic(t.id) else onTopics() }
                            }
                            app.ouilearn.data.ActivityKind.Conjugation -> stringResource(R.string.conj_title) to onConjugation
                            app.ouilearn.data.ActivityKind.Lesson -> {
                                val l = lessons?.lessons?.firstOrNull { it.id == last.targetId }
                                val name = l?.title(french) ?: stringResource(R.string.sayit_tab_lessons)
                                name to { if (l != null) onLesson(l.id) else onLessons() }
                            }
                            app.ouilearn.data.ActivityKind.Reading -> {
                                val id = last.targetId
                                val title = id?.let { readingTitles[it] } ?: reading?.takeIf { it.id == id }?.title
                                val name = title?.let { fr(it) } ?: stringResource(R.string.today_reading_title)
                                val target = id ?: reading?.id
                                val action: () -> Unit = { if (target != null) onReading(target) }
                                name to action
                            }
                        }
                        FilledTonalButton(
                            onClick = onResume,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                Text(
                                    stringResource(R.string.today_continue_where_left_off),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Text(
                                    featureLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                }

                val french = frenchUi()
                var order = 3

                Text(
                    stringResource(R.string.today_section_explore),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp).semantics { heading() },
                )

                ShortcutCard(
                    icon = Icons.Outlined.SwapHoriz,
                    title = stringResource(R.string.gender_title),
                    body = stringResource(R.string.gender_today_body),
                    onClick = onGender,
                    modifier = Modifier.entrance(rememberEntrance(order++)),
                )

                if (untriaged > 0) {
                    EasierWordsCard(
                        count = untriaged,
                        mixIntoNew = settings.mixEasierWords,
                        onToggleMix = vm::setMixEasierWords,
                        onSort = onTriage,
                        onPick = onPickWords,
                        modifier = Modifier.entrance(rememberEntrance(order++)),
                    )
                }

                val focused = topics.filter { it.id in settings.topics }.joinToString(", ") { it.title(french) }
                ShortcutCard(
                    icon = Icons.Outlined.Category,
                    title = stringResource(R.string.topics_title),
                    body = if (focused.isEmpty()) stringResource(R.string.today_topics_none)
                    else stringResource(R.string.today_topics_focus, focused),
                    onClick = onTopics,
                    modifier = Modifier.entrance(rememberEntrance(order++)),
                )

                ShortcutCard(
                    icon = Icons.Outlined.Translate,
                    title = stringResource(R.string.conj_title),
                    body = stringResource(R.string.conj_today_body),
                    onClick = onConjugation,
                    modifier = Modifier.entrance(rememberEntrance(order++)),
                )

                lessons?.suggested?.firstOrNull()?.let { lesson ->
                    LessonCard(lesson, lessons, french, onOpen = { onLesson(lesson.id) }, onAll = onLessons, modifier = Modifier.entrance(rememberEntrance(order++)))
                }

                reading?.let { text ->
                    ReadingCard(
                        text = text,
                        onOpen = { onReading(text.id) },
                        modifier = Modifier.entrance(rememberEntrance(order)),
                    )
                }
            }
        }
    }
}

/** A reading passage at the learner's level, styled like [LessonCard] with the passage title prominent. */
@Composable
private fun ReadingCard(text: ReadingText, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.AutoMirrored.Outlined.MenuBook)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${stringResource(R.string.today_reading_title)} · ${text.level.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(fr(text.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        if (text.kind == ReadingKind.Retold) R.string.today_reading_meta_retold else R.string.today_reading_meta,
                        text.author,
                        text.minutes,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The lesson that fits the learner best right now, with a way into the whole library. */
@Composable
private fun LessonCard(lesson: Lesson, lessons: LessonsUi, french: Boolean, onOpen: () -> Unit, onAll: () -> Unit, modifier: Modifier = Modifier) {
    val known = lessons.known[lesson.id] ?: 0
    OutlinedCard(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.School)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${stringResource(R.string.today_lesson_title)} · ${lesson.level.name}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(lesson.title(french), style = MaterialTheme.typography.titleMedium)
                    Text(lesson.goal(french), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (known > 0) {
                        Text(
                            pluralStringResource(R.plurals.lessons_known_words, known, known, lesson.words.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onAll, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.today_lessons_all))
            }
        }
    }
}

/** Easier words not sorted yet, with both ways to deal with them: one at a time, or ticked from a list. */
@Composable
private fun EasierWordsCard(
    count: Int,
    mixIntoNew: Boolean,
    onToggleMix: (Boolean) -> Unit,
    onSort: () -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.FilterList)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.today_triage_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        pluralStringResource(R.plurals.today_triage_count, count, count),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                InfoButton(FeatureInfo.EasierWords)
            }
            Text(
                stringResource(R.string.today_triage_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                FilledTonalButton(
                    onClick = onPick,
                    contentPadding = pad,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.today_easier_pick), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                FilledTonalButton(
                    onClick = onSort,
                    contentPadding = pad,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.today_easier_sort), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = mixIntoNew,
                        role = androidx.compose.ui.semantics.Role.Switch,
                        onValueChange = onToggleMix,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_mix_easier),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                androidx.compose.material3.Switch(checked = mixIntoNew, onCheckedChange = null)
            }
        }
    }
}

/** The day at a glance: a ring filling towards the daily goal, and the streak. */
@Composable
private fun GoalCard(settings: Settings, today: TodayProgress, modifier: Modifier = Modifier) {
    val goal = settings.dailyGoal.coerceAtLeast(1)
    val target = (today.reviewedToday.toFloat() / goal).coerceIn(0f, 1f)
    // The ring fills from empty the first time the screen shows, and from where it was after a
    // study session, so the progress just made is visible.
    val animate = LocalAnimations.current
    var shown by rememberSaveable { mutableFloatStateOf(0f) }
    val progress = remember { Animatable(if (animate) shown else target) }
    val ringMs = animMs(800)
    LaunchedEffect(target, animate) {
        if (animate) progress.animateTo(target, tween(ringMs, easing = EmphasizedDecelerateEasing)) else progress.snapTo(target)
        shown = target
    }
    val met = today.streak.goalMetToday
    // Coming back having just reached the goal gives the ring a small bounce.
    var wasMet by rememberSaveable { mutableStateOf(met) }
    val pop = remember { Animatable(1f) }
    val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    LaunchedEffect(met) {
        if (met && !wasMet && animate) {
            pop.snapTo(0.85f)
            pop.animateTo(1f, bounce)
        }
        wasMet = met
    }
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
            ) {
                CircularProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier.size(84.dp),
                    strokeWidth = 8.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    strokeCap = StrokeCap.Round,
                )
                if (met) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    Text("${countUp(today.reviewedToday)}", style = MaterialTheme.typography.headlineSmall)
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (met) stringResource(R.string.today_goal_met)
                    else (goal - today.reviewedToday).coerceAtLeast(1).let { left -> pluralStringResource(R.plurals.today_goal_left, left, left) },
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (today.streak.current > 0) MaterialTheme.colorScheme.tertiary else LocalContentColor.current.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        pluralStringResource(R.plurals.streak_days, today.streak.current, today.streak.current),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (today.streak.best > today.streak.current) {
                    Text(
                        pluralStringResource(R.plurals.streak_best, today.streak.best, today.streak.best),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CountCard(
    label: String,
    actionHint: String,
    value: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = value > 0
    val container = if (active) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow
    // Read as one item by TalkBack ("12, To review, Review only"), not bare fragments.
    Card(
        onClick = onClick,
        enabled = active,
        colors = CardDefaults.cardColors(
            containerColor = container,
            disabledContainerColor = container,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = if (active) icon else Icons.Outlined.Check,
                    container = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    content = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 32.dp,
                )
                Spacer(Modifier.weight(1f))
                if (active) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("${countUp(value)}", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(
                if (active) actionHint else stringResource(R.string.today_all_done_short),
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A card that opens another part of the app, marked with an icon. */
@Composable
private fun ShortcutCard(
    icon: ImageVector,
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    OutlinedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
