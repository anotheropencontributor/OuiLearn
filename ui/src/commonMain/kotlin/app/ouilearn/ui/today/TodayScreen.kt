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

package app.ouilearn.ui.today

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import app.ouilearn.data.StudyMode
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.PickWordsRoute
import app.ouilearn.ui.ProgressPartRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.browse.SlippingWord
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.TileGrid
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.routine_done_today
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_today_progress
import app.ouilearn.ui.res.today_continue
import app.ouilearn.ui.res.today_edit
import app.ouilearn.ui.res.today_minute
import app.ouilearn.ui.res.today_next
import app.ouilearn.ui.res.today_practice
import app.ouilearn.ui.res.today_practice_notes
import app.ouilearn.ui.res.today_see_all
import app.ouilearn.ui.res.today_see_more
import app.ouilearn.ui.res.today_taken_off
import app.ouilearn.ui.settings.SettingsFolder
import app.ouilearn.ui.stats.ProgressPart
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How Today lays itself out in the room it has. */
private enum class TodayLayout {
    /** One column, with four tiles. */
    Phone,

    /** A phone on its side: studying beside the next step, over one row of tiles. */
    Side,

    /** One column with room on both sides, such as a tablet held upright. */
    Tall,

    /** Two columns: a tablet on its side or a computer. */
    Wide,
}

/**
 * The first page: today's cards, one thing to do next, and practice. It lays out four panels that
 * each live in a file of their own ([StudyPanel], [NextPanel], [TileBoard]) and says where they lead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayScreen(
    /** Opens a page by its route. */
    onOpen: (Any) -> Unit,
    onLearn: (LearnSection) -> Unit,
    onSettings: (SettingsFolder) -> Unit,
) {
    val container = appContainer()
    val vm = appViewModel { TodayViewModel(it) }
    val study by vm.study.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val slipping by vm.slipping.collectAsStateWithLifecycle()
    val words by vm.words.collectAsStateWithLifecycle()
    val routine by container.routine.today.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    val board = remember { TileBoardState() }
    BackHandler(enabled = board.moving) { board.moving = false }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // A screen reader needs longer than a few seconds to reach Undo.
    val undoFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    val actions = StudyActions(
        study = { onOpen(StudyRoute()) },
        studyAll = { onOpen(StudyRoute(whole = true)) },
        studyNew = { more -> onOpen(StudyRoute(mode = StudyMode.NewOnly.name, more = more)) },
        more = { onOpen(StudyRoute(mode = StudyMode.All.name, more = true)) },
        practise = { onOpen(StudyRoute(words = it.joinToString(","))) },
        changeLimits = { onSettings(SettingsFolder.Study) },
        chooseWords = { onSettings(SettingsFolder.Content) },
    )
    val state = study?.let { studyState(it) }
    val enter = state?.let { actions.onEnter(it) }
    KeyHandler(enabled = enter != null && !board.moving) { event ->
        val pressed = event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (pressed) enter?.invoke()
        pressed
    }

    // On a phone on its side the bar would take the height the tiles need. Browse has Add a card too.
    val low = LocalWideLayout.current && with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < SHORT
    PageScaffold(
        topBar = {
            if (low) return@PageScaffold
            val title = stringResource(Res.string.nav_today)
            ScreenBar(
                title,
                actions = {
                    val add = stringResource(Res.string.action_add_card)
                    BarButton(add, "plus", onClick = { onOpen(EditRoute()) }) {
                        Tip(add) {
                            IconButton(onClick = { onOpen(EditRoute()) }) {
                                Icon(Icons.Outlined.Add, contentDescription = add)
                            }
                        }
                    }
                },
            ) { actions -> TopAppBar(title = { BarTitle(title) }, actions = actions) }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = LocalTabBarClearance.current).followsTabs()) },
    ) { padding ->
        val studying = study ?: return@PageScaffold
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val wide = LocalWideLayout.current
            val layout = when {
                !wide -> TodayLayout.Phone
                low && maxWidth >= TWO_SHORT_COLUMNS -> TodayLayout.Side
                maxWidth >= TWO_COLUMNS && maxHeight <= maxWidth -> TodayLayout.Wide
                else -> TodayLayout.Tall
            }
            val beside = layout == TodayLayout.Wide || layout == TodayLayout.Side
            val limit = if (beside) PAGE_WIDTH else COLUMN_WIDTH
            val high = maxHeight
            // What a phone shows without scrolling, above the tabs.
            val roomy = maxHeight - LocalTabBarClearance.current >= ROOMY
            val room = minOf(maxWidth - Spacing.l * 2, if (wide) limit else maxWidth)
            val gap = if (wide && layout != TodayLayout.Side) SECTION_GAP else PHONE_SECTION_GAP
            val inset = if (layout == TodayLayout.Wide) Spacing.xl else Spacing.l
            val columnGap = if (layout == TodayLayout.Side) Spacing.m else COLUMN_GAP
            val half = (room - columnGap) / 2

            val chosen = steps?.let { todaySteps(it, wide = layout == TodayLayout.Wide || layout == TodayLayout.Tall, back = studying.today.back) }
            val early = studying.firstDays != null
            // The words that slip have a panel of their own where there is room, at any hour of the day.
            val listed = if (!early && (layout == TodayLayout.Wide || layout == TodayLayout.Tall)) slipping else emptyList()

            // Continue and the words that slip stand beside the tiles, and both columns end at the same height.
            val columnsBelow = layout == TodayLayout.Wide && chosen?.resume != null && listed.isNotEmpty()

            // Taller tiles take up what a high window leaves under the other panels.
            val tileHeight = when (layout) {
                TodayLayout.Phone -> if (roomy) 112.dp else 98.dp
                TodayLayout.Side -> 98.dp
                TodayLayout.Tall -> ((maxHeight - 864.dp) / 2).coerceIn(98.dp, 168.dp)
                TodayLayout.Wide ->
                    if (columnsBelow) ((maxHeight - 330.dp) / 4).coerceIn(98.dp, 124.dp)
                    else ((maxHeight - 480.dp) / 2).coerceIn(98.dp, 168.dp)
            }

            // The first lines of a text fill the panel beside the study panel, or what a high window leaves.
            val opening = when {
                layout == TodayLayout.Wide -> Opening.Fill
                layout == TodayLayout.Tall && !early ->
                    Opening.Lines(linesIn(high - 680.dp - tileHeight * 2 - (if (chosen?.resume != null) 170.dp else 0.dp) - (if (listed.isNotEmpty()) 190.dp else 0.dp)))
                else -> null
            }

            val studyPanel: @Composable (Modifier) -> Unit = { modifier ->
                StudyPanel(
                    studying, studyState(studying), slipping.take(SLIPPING_WITH_DONE).takeIf { listed.isEmpty() }.orEmpty(), actions,
                    modifier.entrance(rememberEntrance(0)), spread = beside, inset = inset,
                    room = (if (beside) half else room) - inset * 2,
                )
            }
            val nextPanel: @Composable (Modifier) -> Unit = { modifier ->
                val ui = steps
                val next = chosen?.next
                if (ui != null && next != null) {
                    NextPanel(
                        next, ui, chosen.others, vm.offers, headed = beside,
                        onOpen = onOpen,
                        onKnownWords = { onOpen(PickWordsRoute(known = it)) },
                        onChoose = { step -> step.activity?.let(vm::choose) },
                        modifier = modifier.entrance(rememberEntrance(1)),
                        inset = inset,
                        narrow = maxWidth < NARROW,
                        opening = opening,
                        short = layout == TodayLayout.Phone,
                    )
                }
            }
            val routineRow: @Composable () -> Unit = {
                // The routine shows only when it holds more than the reviews and new words, which Study covers.
                val status = routine?.takeIf { r ->
                    r.routine.enabled && r.status.routineDay &&
                        r.routine.items.any { it.kind != RoutineKind.Reviews && it.kind != RoutineKind.NewWords }
                }?.status
                if (status != null) {
                    RoutineRow(
                        if (status.complete) stringResource(Res.string.routine_done_today)
                        else status.items.count { it.complete }.let { done -> pluralStringResource(Res.plurals.routine_today_progress, done, done, status.items.size) },
                        onClick = { onOpen(ProgressPartRoute(ProgressPart.Routine.name)) },
                        modifier = Modifier.entrance(rememberEntrance(2)),
                    )
                }
            }
            val practice: @Composable (Modifier, columns: Int, width: Dp, count: Int) -> Unit = { modifier, columns, width, count ->
                tiles?.let { ui ->
                    val saved = studying.settings.todayTiles
                    val shown = TodayTiles.shown(saved, studying.settings.startLevel, count, notes = true)
                    PracticeSection(
                        shown, ui, board, columns, width, tileHeight, studying.settings.haptics,
                        fill = width == half,
                        onOpen = onOpen,
                        onSeeAll = { onLearn(LearnSection.Practice) },
                        onSave = {
                            // Undo puts all the tiles back as they were, so it goes once they change again.
                            snackbar.currentSnackbarData?.dismiss()
                            vm.saveTiles(it)
                        },
                        onTakeOff = { tile ->
                            vm.saveTiles(shown - tile)
                            scope.launch {
                                val name = getString(tile.title)
                                snackbar.currentSnackbarData?.dismiss()
                                val undone = snackbar.showSnackbar(
                                    getString(Res.string.today_taken_off, name),
                                    getString(Res.string.action_undo),
                                    duration = undoFor,
                                )
                                if (undone == SnackbarResult.ActionPerformed) vm.restoreTiles(saved)
                            }
                        },
                        modifier = modifier.entrance(rememberEntrance(3)),
                    )
                }
            }
            val resumeSection: @Composable () -> Unit = {
                val ui = steps
                val resume = chosen?.resume
                if (ui != null && resume != null) {
                    Column(Modifier.entrance(rememberEntrance(2))) {
                        SectionHeading(stringResource(Res.string.today_continue))
                        ResumePanel(resume, ui, onOpen)
                    }
                }
            }

            val scroll = rememberScrollState()
            ScrollToTopOnReselect(scroll)
            ScrollCueBox(
                state = scroll,
                fadeColor = MaterialTheme.colorScheme.background,
                showScrollbar = false,
                showArrow = false,
                bottomInset = LocalTabBarClearance.current,
                modifier = Modifier.fillMaxSize().then(if (board.moving) Modifier.endsMoving { board.moving = false } else Modifier),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = Spacing.l)
                        .padding(top = Spacing.xs, bottom = tabPageBottom(if (wide) Spacing.xl else Spacing.l)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = if (wide) limit else Dp.Unspecified).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        if (beside) {
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(columnGap)) {
                                studyPanel(Modifier.weight(1f).fillMaxHeight())
                                if (steps == null) Spacer(Modifier.weight(1f)) else nextPanel(Modifier.weight(1f).fillMaxHeight())
                            }
                        } else {
                            studyPanel(Modifier)
                            if (layout == TodayLayout.Phone) {
                                nextPanel(Modifier)
                            } else if (chosen?.next != null) {
                                Column {
                                    SectionHeading(stringResource(Res.string.today_next))
                                    nextPanel(Modifier)
                                }
                            }
                        }
                        routineRow()
                        val firstSteps: @Composable () -> Unit = {
                            val ui = steps
                            val drills = tiles
                            if (ui != null && drills != null && layout == TodayLayout.Phone) {
                                FirstTiles(
                                    ui, drills, chosen?.next, count = if (roomy && !largeText()) 4 else 2,
                                    onOpen = onOpen, onMore = { onLearn(LearnSection.Lessons) }, modifier = Modifier.entrance(rememberEntrance(3)),
                                )
                            } else if (ui != null && drills != null) {
                                FirstDays(
                                    ui, drills, chosen?.next,
                                    words = words.takeIf { layout == TodayLayout.Wide || layout == TodayLayout.Tall }.orEmpty(),
                                    columns = layout == TodayLayout.Wide,
                                    lines = when (layout) {
                                        TodayLayout.Phone, TodayLayout.Side -> 0
                                        // What the panels above and the words below leave of the window.
                                        TodayLayout.Wide -> linesIn(high - 420.dp - 41.dp * words.size)
                                        TodayLayout.Tall -> linesIn(high - 780.dp - 41.dp * (words.size / 2f))
                                    },
                                    gap = columnGap,
                                    onOpen = onOpen, onMore = { onLearn(LearnSection.Lessons) }, modifier = Modifier.entrance(rememberEntrance(3)),
                                )
                            }
                        }
                        // Waits for the step above, which would push the tiles down as it appears.
                        if (steps != null) when {
                            early -> {
                                if (layout != TodayLayout.Phone) resumeSection()
                                firstSteps()
                            }
                            columnsBelow ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(columnGap)) {
                                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                                        resumeSection()
                                        SlippingPanel(listed, columns = false, actions.practise, Modifier.weight(1f).entrance(rememberEntrance(3)))
                                    }
                                    practice(Modifier.weight(1f).fillMaxHeight(), 2, half, TodayTiles.ON_A_WIDE_WINDOW)
                                }
                            else -> {
                                resumeSection()
                                val columns = if (layout == TodayLayout.Phone) 2 else 4
                                val count = if (layout == TodayLayout.Wide || layout == TodayLayout.Tall) TodayTiles.ON_A_WIDE_WINDOW else TodayTiles.ON_A_PHONE
                                practice(Modifier, columns, room, count)
                                if (listed.isNotEmpty()) SlippingPanel(listed, columns = true, actions.practise, Modifier.padding(top = Spacing.xs).entrance(rememberEntrance(4)))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A tap anywhere else ends moving the tiles, and a sideways swipe does nothing until then. */
private fun Modifier.endsMoving(end: () -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { end() } }.pointerInput(Unit) { detectHorizontalDragGestures { _, _ -> } }

/** The name of a part of the page, with its [buttons] at the end of the line. Every one is as tall, so columns side by side stay level. */
@Composable
private fun SectionHeading(text: String, buttons: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        GroupHeading(text, Modifier.weight(1f))
        // The last word ends where the panels do; the button around it reaches into the margin.
        Row(Modifier.offset(x = BUTTON_SIDE), content = buttons)
    }
}

/** The heading of the practice tiles with its buttons, and the tiles. [fill] spreads the tiles over the height given. */
@Composable
private fun PracticeSection(
    shown: List<TodayTile>,
    ui: TilesUi,
    board: TileBoardState,
    columns: Int,
    width: Dp,
    tileHeight: Dp,
    haptics: Boolean,
    fill: Boolean,
    onOpen: (Any) -> Unit,
    onSeeAll: () -> Unit,
    onSave: (List<TodayTile>) -> Unit,
    onTakeOff: (TodayTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val heading = stringResource(if (TodayTile.Notes in shown) Res.string.today_practice_notes else Res.string.today_practice)
    val edit = stringResource(Res.string.today_edit)
    val all = stringResource(Res.string.today_see_all)
    // With large text the second button goes under the tiles rather than break a word.
    val together = labelsFit(listOf("$heading $edit $all"), width - BUTTON_SIDE * 3, MaterialTheme.typography.titleMedium, min = MaterialTheme.typography.titleMedium.fontSize)
    Column(modifier) {
        SectionHeading(heading) {
            if (board.moving) {
                AddTile(TodayTile.entries - shown.toSet()) { onSave(shown + it) }
                TextButton(onClick = { board.moving = false }, shapes = pressShapes()) { Text(stringResource(Res.string.action_done)) }
            } else {
                TextButton(onClick = { board.moving = true }, shapes = pressShapes()) { Text(edit) }
                if (together) TextButton(onClick = onSeeAll, shapes = pressShapes()) { Text(all) }
            }
        }
        TileBoard(
            shown, ui, board, columns, width, tileHeight, haptics, onOpen, onOrder = onSave, onTakeOff = onTakeOff,
            modifier = if (fill) Modifier.fillMaxWidth().weight(1f, fill = true) else Modifier.fillMaxWidth(),
        )
        if (!together && !board.moving) {
            TextButton(onClick = onSeeAll, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(all) }
        }
    }
}

/**
 * The first days: a very short text and two easy exercises, in place of the tiles. Where there is
 * room, more [lines] of the text and the learner's [words] so far. With [columns] the exercises stand
 * beside them, one above the other.
 */
@Composable
private fun FirstDays(
    ui: StepsUi,
    drills: TilesUi,
    next: Step?,
    words: List<SlippingWord>,
    columns: Boolean,
    lines: Int,
    gap: Dp,
    onOpen: (Any) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = remember(ui, next) { shortText(ui.texts, ui, next) }
    val exercises = listOf(TodayTile.Gender, TodayTile.Topics).map { it.shown(drills, onOpen) }
    val reading: @Composable () -> Unit = {
        if (text != null) ShortTextPanel(text, onOpen, lines = lines)
        if (words.isNotEmpty()) FirstWordsPanel(words, columns = !columns)
    }
    Column(modifier) {
        SectionHeading(stringResource(Res.string.today_minute)) {
            TextButton(onClick = onMore, shapes = pressShapes()) { Text(stringResource(Res.string.today_see_more)) }
        }
        if (columns) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TILE_GAP)) { reading() }
                TileGrid(exercises, Modifier.weight(1f), columns = 1)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                reading()
                TileGrid(exercises)
            }
        }
    }
}

/** The first days on a phone: [count] tiles, one of them a very short text unless the [next] step is a text already. */
@Composable
private fun FirstTiles(ui: StepsUi, drills: TilesUi, next: Step?, count: Int, onOpen: (Any) -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val text = remember(ui, next) { if (next is Step.ToText) null else shortText(ui.texts, ui, next) }
    val exercises = listOf(TodayTile.Gender, TodayTile.Topics, TodayTile.Conjugation).map { it.shown(drills, onOpen) }
    val first = if (text != null) shortTextTile(text, onOpen) else TodayTile.Expressions.shown(drills, onOpen)
    Column(modifier) {
        SectionHeading(stringResource(Res.string.today_minute)) {
            TextButton(onClick = onMore, shapes = pressShapes()) { Text(stringResource(Res.string.today_see_more)) }
        }
        TileGrid((listOf(first) + exercises).take(count))
    }
}

/** How many lines of French fit in [height], and never fewer than two. */
@Composable
private fun linesIn(height: Dp): Int = with(LocalDensity.current) { (height / ExampleStyle.lineHeight.toDp()).toInt().coerceAtLeast(2) }

/** The day's routine: how much of it is done, and the way to its page. */
@Composable
private fun RoutineRow(line: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Panel(onClick, modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Icon(Icons.Outlined.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.routine_title), style = MaterialTheme.typography.titleSmall)
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chevron()
        }
    }
}

/** From this width, on the wide layout, Today shows two columns unless the window is higher than it is wide: tablets in landscape and desktop windows. */
private val TWO_COLUMNS = 840.dp

/** A window lower than this is a phone on its side, where two columns help from a smaller width. */
private val SHORT = 480.dp
private val TWO_SHORT_COLUMNS = 560.dp

/** The height from which a phone holds two rows of tiles under the panels. */
private val ROOMY = 630.dp

/** A phone narrower than this is a small one. */
private val NARROW = 380.dp

/** The widest Today gets with two columns. */
private val PAGE_WIDTH = 1180.dp

/** The widest it gets with one. A tablet held upright is narrower, so the panels start under the title. */
private val COLUMN_WIDTH = 920.dp

/** Before a part of the page. Its heading adds room of its own. */
private val SECTION_GAP = 12.dp
private val PHONE_SECTION_GAP = 12.dp
private val COLUMN_GAP = 28.dp

/** The room on each side of a text button's label. */
private val BUTTON_SIDE = 12.dp

/** How many slipping words stand under Done for today. */
private const val SLIPPING_WITH_DONE = 3
