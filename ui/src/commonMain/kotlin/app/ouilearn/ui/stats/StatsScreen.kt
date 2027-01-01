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

package app.ouilearn.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ActivityTotals
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Overview
import app.ouilearn.data.RoutineToday
import app.ouilearn.data.RoutineTracker
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.isFinished
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.LargePageWidth
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.OpenBook
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.info_reading_title
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.progress_days_this_month
import app.ouilearn.ui.res.progress_goal_streak
import app.ouilearn.ui.res.progress_history
import app.ouilearn.ui.res.progress_lessons_done
import app.ouilearn.ui.res.progress_lessons_reading
import app.ouilearn.ui.res.progress_texts_read
import app.ouilearn.ui.res.routine_setup_action
import app.ouilearn.ui.res.routine_setup_title
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.routine.goalValues
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class StatsViewModel(
    activityProgress: ActivityProgress,
    private val content: ContentRepository,
    private val deck: DeckRepository,
    lessonProgress: LessonProgress,
    routineTracker: RoutineTracker,
    private val settingsRepo: SettingsRepository,
    stats: StatsRepository,
    private val study: StudyRepository,
) : ViewModel() {
    val overview: StateFlow<Overview?> = stats.overview()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), stats.overviewNow)

    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Where the learner can move up to once the words of their level are finished. Null until that is known. */
    val stepUp: StateFlow<StepUp?> = combine(overview.filterNotNull(), settingsRepo.settings) { o, s ->
        val finished = o.levels.any { it.level == s.startLevel.name && it.isFinished(s.finishedLevels) }
        StepUp(s.startLevel, if (finished) study.levelAfter(s) else null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun moveUp(to: Level) {
        viewModelScope.launch { study.moveUp(settingsRepo, to) }
    }

    fun stay(to: Level) {
        viewModelScope.launch { study.stay(settingsRepo, to) }
    }

    /** The words that keep slipping as entries, to show each with its article. Null until they are read. */
    val slipping: StateFlow<List<Entry>?> = overview.filterNotNull().map { it.hardWords.map { w -> w.id } }.distinctUntilChanged()
        .map { ids -> deck.getAll(ids).let { found -> ids.mapNotNull(found::get) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The lessons done and the texts read at each level, out of all there are. Null until they are counted, as are the [goals]. */
    val lessons: StateFlow<List<LevelShare>?> = combine(lessonProgress.records, lessonProgress.marks, flow { emit(content.lessons().lessons) }) { records, marks, lessons ->
        val done = LessonProgress.done(records, marks)
        levelShares(lessons, { it.level }) { it.id in done }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val texts: StateFlow<List<LevelShare>?> = combine(activityProgress.totals, flow { emit(content.reading().texts) }) { totals, texts ->
        levelShares(texts, { it.level }) { it.id in totals.readingsDone }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lessonRewardsTotals: StateFlow<Pair<Int, Int>> = lessonProgress.records
        .map { records -> records.values.sumOf { it.points } to records.values.sumOf { it.stars } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    val activityTotals: StateFlow<ActivityTotals> = activityProgress.totals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityTotals())

    val routine: StateFlow<RoutineToday?> = routineTracker.today

    /** The routine's long-term goals, with how far each one is. */
    val goals: StateFlow<List<GoalProgress>?> = combine(overview.filterNotNull(), routine.filterNotNull(), lessons.filterNotNull(), activityProgress.totals) { o, r, lessons, totals ->
        r.routine.goalProgress(goalValues(o, lessons.sumOf { it.done }, totals.readingsDone.size, r.doneDays.size))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** From the learner's level to the next, or null in [to] while there is nothing to offer. */
data class StepUp(val from: Level, val to: Level?)

/** How many of a level's lessons or texts are done. */
data class LevelShare(val level: Level, val done: Int, val total: Int)

private fun <T> levelShares(all: List<T>, level: (T) -> Level, done: (T) -> Boolean): List<LevelShare> =
    all.groupBy(level).map { (l, of) -> LevelShare(l, of.count(done), of.size) }.sortedBy { it.level }

@Composable
internal fun statsViewModel(): StatsViewModel =
    appViewModel { StatsViewModel(it.activityProgress, it.content, it.deck, it.lessonProgress, it.routine, it.settings, it.stats, it.study) }

/**
 * Progress: the words the learner knows, their routine, and the words that keep slipping. What only some
 * learners look at, such as charts and the calendar, is one tap down ([ProgressPart]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onOpenEntry: (String) -> Unit,
    onOpenWords: (WordsRoute) -> Unit,
    onEditRoutine: () -> Unit,
    onAddStep: (beside: Int?) -> Unit,
    onFirstWeeks: () -> Unit,
    onOpenStep: (RoutineStep) -> Unit,
    onOpenPart: (ProgressPart) -> Unit,
    onPractise: (List<String>) -> Unit,
    onShare: () -> Unit,
) {
    val vm = statsViewModel()
    val data by vm.overview.collectOnceInPlace(saved = false) { it != null }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val slipping by vm.slipping.collectOnceInPlace(saved = false) { it != null }
    val stepUp by vm.stepUp.collectOnceInPlace(saved = false) { it != null }
    val lessons by vm.lessons.collectOnceInPlace(saved = false) { it != null }
    val texts by vm.texts.collectOnceInPlace(saved = false) { it != null }
    val routine by vm.routine.collectOnceInPlace(saved = false) { it != null }
    val goals by vm.goals.collectOnceInPlace(saved = false) { it != null }
    // The goals come last. Each of these stands above something that it would push down.
    val ready = data != null && settings != null && slipping != null && stepUp != null && texts != null && goals != null
    ComeInWith(ready)
    val routineOrWeek: @Composable (Overview) -> Unit = { o ->
        val r = routine
        val arrives = Modifier.entrance(rememberEntrance(1))
        when {
            r == null -> Unit
            r.routine.enabled -> RoutinePanel(r, o, goals.orEmpty(), onOpenStep, onAddStep, onFirstWeeks.takeIf { o.isNew }, onEditRoutine, arrives)
            else -> WeekPanel(o, arrives)
        }
    }

    val known: @Composable (Overview, Settings) -> Unit = { o, s ->
        KnownPanel(o, s.startLevel, s.finishedLevels, stepUp?.takeIf { it.from == s.startLevel }?.to, onOpenWords, vm::moveUp, vm::stay, Modifier.entrance(rememberEntrance(0)))
    }
    val pages: @Composable (Overview) -> Unit = { o ->
        Column(Modifier.entrance(rememberEntrance(if (LocalWideLayout.current) 5 else 3))) {
            val month = o.daily.lastOrNull()?.first
            val studied = o.calendar.count { (day, reviews) -> reviews > 0 && day.year == month?.year && day.month == month.month }
            PageRow(
                Icons.Outlined.CalendarMonth,
                stringResource(Res.string.progress_history),
                onClick = { onOpenPart(ProgressPart.History) },
                detail = listOfNotNull(
                    pluralStringResource(Res.plurals.progress_days_this_month, studied, studied),
                    // The routine's card shows its own streak then, and the goal's still counts.
                    o.streak.current.takeIf { it > 0 && routine?.let { r -> r.routine.enabled && !r.followsGoal(it) } == true }
                        ?.let { pluralStringResource(Res.plurals.progress_goal_streak, it, it) },
                ).joinToString(" · "),
            )
            RowDivider()
            val lessonsDone = lessons.orEmpty().sumOf { it.done }
            val textsRead = texts.orEmpty().sumOf { it.done }
            PageRow(
                OpenBook,
                stringResource(Res.string.progress_lessons_reading),
                onClick = { onOpenPart(ProgressPart.LessonsAndReading) },
                detail = pluralStringResource(Res.plurals.progress_lessons_done, lessonsDone, lessonsDone) + " · " +
                    pluralStringResource(Res.plurals.progress_texts_read, textsRead, textsRead),
            )
            if (routine?.routine?.enabled == false) {
                RowDivider()
                PageRow(Icons.Outlined.EventRepeat, stringResource(Res.string.routine_setup_action), onClick = onEditRoutine, detail = stringResource(Res.string.routine_setup_title))
            }
        }
    }
    val slippingWords: @Composable (Settings) -> Unit = { s ->
        val words = slipping.orEmpty()
        if (words.isNotEmpty()) {
            SlippingPanel(words, s, onOpenEntry, onPractise = { onPractise(words.map { it.id }) }, Modifier.entrance(rememberEntrance(2)))
        }
    }
    val lessonShares: @Composable () -> Unit = {
        SharesPanel(stringResource(Res.string.stats_lessons), lessons.orEmpty(), onOpen = { onOpenStep(RoutineStep(RoutineKind.Lessons)) }, Modifier.entrance(rememberEntrance(3)))
    }
    val place = rememberCalendarPlace()
    val calendar: @Composable (Overview) -> Unit = { o -> CalendarCard(o.calendar, o.goalDays, place, Modifier.entrance(rememberEntrance(3))) }
    val lastDays: @Composable (Overview) -> Unit = { o -> LastDaysCard(o, Modifier.entrance(rememberEntrance(4))) }

    ProgressFrame(
        bar = {
            val title = stringResource(Res.string.nav_progress)
            val share = stringResource(Res.string.share_title)
            ScreenBar(
                title,
                actions = {
                    BarButton(share, "square.and.arrow.up", onClick = onShare) {
                        Tip(share) { IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = share) } }
                    }
                },
            ) { actions -> TopAppBar(title = { BarTitle(title) }, actions = actions) }
        },
        tab = true,
        ready = ready,
        left = { twoColumns ->
            val o = data ?: return@ProgressFrame
            val s = settings ?: return@ProgressFrame
            known(o, s)
            if (twoColumns) {
                calendar(o)
                lastDays(o)
            }
        },
        right = { twoColumns ->
            val o = data ?: return@ProgressFrame
            val s = settings ?: return@ProgressFrame
            routineOrWeek(o)
            slippingWords(s)
            // Here it fills the column to about the height of the one on the left.
            if (twoColumns) lessonShares()
            // A phone has these one tap down; a larger page has the room.
            if (LocalWideLayout.current && !twoColumns) {
                calendar(o)
                lastDays(o)
            }
            pages(o)
        },
        three = listOf(
            column@{
                val o = data ?: return@column
                val s = settings ?: return@column
                known(o, s)
                lastDays(o)
                ForecastCard(o)
            },
            column@{
                routineOrWeek(data ?: return@column)
                lessonShares()
                SharesPanel(stringResource(Res.string.info_reading_title), texts.orEmpty(), onOpen = { onOpenStep(RoutineStep(RoutineKind.Readings)) }, Modifier.entrance(rememberEntrance(4)))
            },
            column@{
                val o = data ?: return@column
                calendar(o)
                slippingWords(settings ?: return@column)
                pages(o)
            },
        ),
    )
}

/**
 * What Progress and its pages stand in: [left] over [right] on a phone, two columns where there is
 * room for both, and [three] in a large window, whether they are [ready] or not, so that the title
 * doesn't move once they are. [tab] is for the page the tab opens, which clears the tab bar at its foot.
 */
@Composable
internal fun ProgressFrame(
    bar: @Composable () -> Unit,
    tab: Boolean,
    ready: Boolean,
    left: @Composable ColumnScope.(twoColumns: Boolean) -> Unit,
    right: (@Composable ColumnScope.(twoColumns: Boolean) -> Unit)? = null,
    three: List<@Composable ColumnScope.() -> Unit>? = null,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val threeColumns = three.takeIf { LocalWideLayout.current && maxWidth >= THREE_COLUMN_WIDTH * readingScale() }
    val twoColumns = right != null && LocalWideLayout.current && maxWidth >= TWO_COLUMN_WIDTH
    PageColumn(if (threeColumns != null) LargePageWidth else if (twoColumns) TWO_COLUMN_MAX_WIDTH * readingScale() else ReadableWidth) {
        PageScaffold(topBar = bar) { padding ->
            if (!ready) return@PageScaffold StillReading(padding)
            val scroll = rememberScrollState()
            if (tab) ScrollToTopOnReselect(scroll)
            ScrollCueBox(
                state = scroll,
                fadeColor = MaterialTheme.colorScheme.background,
                bottomInset = if (tab) LocalTabBarClearance.current else 0.dp,
                modifier = Modifier.padding(padding).fillMaxSize(),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = if (tab) tabPageBottom(16.dp) else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (threeColumns != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                            threeColumns.forEach { column -> Column(Modifier.weight(1f).readWhole(), verticalArrangement = Arrangement.spacedBy(16.dp)) { column() } }
                        }
                    } else if (twoColumns) {
                        val columns = rememberFoldColumns(16.dp)
                        Row(columns.modifier, horizontalArrangement = Arrangement.spacedBy(columns.gap), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(columns.first).readWhole(), verticalArrangement = Arrangement.spacedBy(16.dp)) { left(true) }
                            Column(Modifier.weight(columns.second).readWhole(), verticalArrangement = Arrangement.spacedBy(16.dp)) { right(true) }
                        }
                    } else {
                        left(false)
                        right?.invoke(this, false)
                    }
                }
            }
        }
    }
}

/** From these widths Progress shows two columns, and three. */
private val TWO_COLUMN_WIDTH = 840.dp
private val THREE_COLUMN_WIDTH = 1280.dp
private val TWO_COLUMN_MAX_WIDTH = 1200.dp
