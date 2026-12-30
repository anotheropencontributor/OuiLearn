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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import app.ouilearn.data.Offer
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyMode
import app.ouilearn.data.goesBeside
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.FirstWeeksRoute
import app.ouilearn.ui.LevelFinishedRoute
import app.ouilearn.ui.PickWordsRoute
import app.ouilearn.ui.RoutineAddRoute
import app.ouilearn.ui.RoutineRoute
import app.ouilearn.ui.RoutinesRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.browse.SlippingWord
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LargePageWidth
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.easesHeight
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.installedFrom
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.routine_kept_for_later
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.res.routines_week_off
import app.ouilearn.ui.res.today_continue
import app.ouilearn.ui.res.today_edit
import app.ouilearn.ui.res.today_expressions
import app.ouilearn.ui.res.today_minute
import app.ouilearn.ui.res.today_practice
import app.ouilearn.ui.res.today_practice_notes
import app.ouilearn.ui.res.today_spread_stopped
import app.ouilearn.ui.res.today_taken_off
import app.ouilearn.ui.res.today_your_words
import app.ouilearn.ui.routine.FirstWeeksQuestion
import app.ouilearn.ui.routine.haveRoom
import app.ouilearn.ui.routine.routineViewModel
import app.ouilearn.ui.routine.startText
import app.ouilearn.ui.sayDiscarded
import app.ouilearn.ui.settings.SettingsFolder
import app.ouilearn.ui.stats.RoutineWeek
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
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

/** What Today asks on a visit: about a finished level on a page of its own, an offer under Next for you, or one of the two questions over the page. The reminder to look for an update comes last. */
private enum class Asked { Level, Offer, Plan, FewerNew, Update }

/**
 * The first page: today's cards, one thing to do next, and practice. It lays out four panels that
 * each live in a file of their own ([StudyPanel], [NextPanel], [TileBoard]) and says where they lead.
 */
@Composable
internal fun TodayScreen(
    /** Opens a page by its route. */
    onOpen: (Any) -> Unit,
    onLearn: (LearnSection) -> Unit,
    onSettings: (SettingsFolder) -> Unit,
    onRoutineStep: (RoutineStep) -> Unit,
    /** Whether the practice tiles can be moved. */
    tilesMoving: MutableState<Boolean>,
) {
    val container = appContainer()
    val vm = appViewModel { TodayViewModel(it) }
    val study by vm.study.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    val offer by vm.offers.current.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val slipping by vm.slipping.collectAsStateWithLifecycle()
    val words by vm.words.collectAsStateWithLifecycle()
    val routine by container.routine.today.collectAsStateWithLifecycle()
    val leftWithNewWeek by vm.leftWithNewWeek.collectAsStateWithLifecycle()
    val routines = routineViewModel()
    val notes = LocalOpenNotes.current
    val courses by remember { container.courses.observe() }.collectAsStateWithLifecycle(emptyList())
    // Also when the page about a finished level is answered in a window over this one, which stays composed then.
    val level by container.settingsState.collectAsStateWithLifecycle()
    LaunchedEffect(level?.startLevel, level?.declinedOffers) { vm.refresh() }
    TodayQuestion(vm, study?.settings, steps?.offer, onOpen)

    val board = remember(tilesMoving) { TileBoardState(tilesMoving) }
    BackHandler(enabled = board.moving) { board.moving = false }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // A screen reader needs longer than a few seconds to reach Undo.
    val undoFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    val actions = StudyActions(
        study = { onOpen(StudyRoute()) },
        studyAll = { onOpen(StudyRoute(whole = true)) },
        studyNew = { more -> onOpen(StudyRoute(mode = StudyMode.NewOnly.name, more = more)) },
        studyAhead = { onOpen(StudyRoute(ahead = true)) },
        more = { onOpen(StudyRoute(mode = StudyMode.All.name, more = true)) },
        practise = { onOpen(StudyRoute(words = it.joinToString(","))) },
        openWord = { onOpen(EntryRoute(it)) },
        changeLimits = { onSettings(SettingsFolder.Study) },
        chooseWords = { onSettings(SettingsFolder.Content) },
        stopSpread = { back ->
            vm.offers.answerSpread(back.from, perDay = null)
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val undone = snackbar.showSnackbar(getString(Res.string.today_spread_stopped), getString(Res.string.action_undo), duration = undoFor)
                if (undone == SnackbarResult.ActionPerformed) back.spread?.let { vm.offers.resumeSpread(back.from, it.perDay) }
            }
        },
    )
    val state = study?.let { studyState(it) }
    val enter = state?.let { actions.onEnter(it) }
    KeyHandler(enabled = enter != null && !board.moving) { event ->
        val pressed = event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (pressed) enter?.invoke()
        pressed
    }

    // On a phone on its side the bar would take the height the tiles need. Browse has Add a card too.
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val low = LocalWideLayout.current && windowHeight < SHORT
    PageColumn(LargePageWidth) {
        PageScaffold(
            topBar = {
                if (!low) TodayBar(onAdd = { onOpen(EditRoute()) })
            },
            snackbarHost = { MessageHost(snackbar, Modifier.padding(bottom = LocalTabBarClearance.current).followsTabs()) },
        ) { padding ->
            val studying = study ?: return@PageScaffold StillReading(padding)
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                val wide = LocalWideLayout.current
                val layout = when {
                    !wide -> TodayLayout.Phone
                    low && maxWidth >= TWO_SHORT_COLUMNS -> TodayLayout.Side
                    maxWidth >= TWO_COLUMNS && maxHeight <= maxWidth -> TodayLayout.Wide
                    else -> TodayLayout.Tall
                }
                val beside = layout == TodayLayout.Wide || layout == TodayLayout.Side
                val routineNow = routine?.let { routineState(it) }
                // What the window has for everything but the routine, and on a phone above the tabs.
                val window = maxHeight
                val room = maxWidth - Spacing.l * 2
                // The routine is a third card where three have room. Its place is kept while it is read.
                val three = layout == TodayLayout.Wide && room >= THREE_CARDS && !largeText() && (routineNow != null || routine == null && studying.settings.routine.enabled)
                val high = window - (if (routineNow != null && !three) ROUTINE_CARD else 0.dp)
                // Lines taller than usual take as much more, by the device's text size or the app's.
                val taller = with(LocalDensity.current) { MaterialTheme.typography.titleSmall.lineHeight.toDp() } - USUAL_LINE
                val above = high - LocalTabBarClearance.current - taller * LINES_ON_A_PHONE
                val phone = layout == TodayLayout.Phone
                val gap = if (phone) PHONE_HEADING_GAP else SECTION_GAP
                // A phone that would only just hold the page leaves out what it can do without, and has lower tiles.
                val twoRows = above >= TWO_ROWS
                val tight = layout == TodayLayout.Phone && above < (if (twoRows) ROOMY_TWO_ROWS else ROOMY_ONE_ROW)
                val third = (room - Spacing.l * 2) / 3
                val inset = if (layout == TodayLayout.Wide && !(three && third < ROOMY_CARD)) Spacing.xl else Spacing.l
                val columnGap = if (layout == TodayLayout.Side) Spacing.m else COLUMN_GAP
                val half = (room - columnGap) / 2
                val cardWide = if (three) third else if (beside) half else room
                // Narrower cards are a little higher, as far as the window has the height.
                val cardsHigh = if (three) (window / 3).coerceIn(LOWEST_CARDS, HIGHEST_CARDS) else 0.dp

                val resumes = layout == TodayLayout.Wide || layout == TodayLayout.Tall
                val chosen = steps?.let { todaySteps(it, wide = resumes, back = studying.today.back, plan = dayPlan(routine, routineNow, leftWithNewWeek)) }
                // Beside the routine, the card with the large button has the new week instead of a step of the old one.
                val started = routine?.let { startedWeek(it, courses) }
                val offered = if (three) chosen?.offering(started, chose = steps?.chosen != null) else chosen
                val early = studying.firstDays != null
                // The steps left today are what comes next. Only a question the app asks goes before them.
                // They stand in their place from the start, though what else there is takes longer to read.
                val stepsFirst = routineNow is RoutineState.StepsLeft &&
                    (if (chosen != null) chosen.next?.activity != null else !asksFirst(studying.today.back, offer, draft, resumes))
                // Two columns have room for the steps even then, under the panel that asks.
                val stepsListed = stepsFirst || (beside && routineNow is RoutineState.StepsLeft)
                // The words that slip have a panel of their own where there is room, at any hour of the day.
                val listed = if (!early && (layout == TodayLayout.Wide || layout == TodayLayout.Tall)) slipping else emptyList()

                // Continue and the words that slip stand beside the tiles, and both columns end at the same height.
                // One or two words can't fill that column without the routine, so they go under the tiles where there is room.
                val columnsBelow = layout == TodayLayout.Wide && chosen?.resume != null && (listed.size > 2 || listed.isNotEmpty() && if (three) window < ROOM_UNDER_THE_TILES else routineNow != null && !stepsFirst)

                // On a wide window or a tablet the tiles take up what the other panels leave.
                val growing = !columnsBelow && (layout == TodayLayout.Wide || layout == TodayLayout.Tall)

                // On a computer they stop sooner, since taller ones would be mostly empty.
                val highestTile = if (layout == TodayLayout.Wide && pointsWithMouse()) minOf(windowHeight / 4, HIGHEST_ON_A_COMPUTER) else HIGHEST_TILE

                // About how tall that makes them, for the text above them to leave them the room.
                val tileHeight = when (layout) {
                    TodayLayout.Phone -> if (above >= TALL_TILES) 112.dp else if (tight) 88.dp else LOWEST_TILE
                    TodayLayout.Side -> 98.dp
                    TodayLayout.Tall -> ((high - 864.dp) / 2).coerceIn(98.dp, 168.dp)
                    TodayLayout.Wide ->
                        if (columnsBelow) ((maxHeight - 330.dp) / 4).coerceIn(98.dp, 124.dp)
                        else ((high - 480.dp) / 2).coerceIn(98.dp, 168.dp)
                }

                // The first lines of a text fill the panel beside the study panel, or what a high window leaves.
                val opening = when {
                    layout == TodayLayout.Wide -> Opening.Fill
                    layout == TodayLayout.Tall && !early ->
                        Opening.Lines(linesIn(high - 680.dp - tileHeight * 2 - (if (chosen?.resume != null) 170.dp else 0.dp) - (if (listed.isNotEmpty()) 206.dp else 0.dp)))
                    else -> null
                }

                val studyPanel: @Composable (Modifier) -> Unit = { modifier ->
                    StudyPanel(
                        studying, studyState(studying), slipping.take(SLIPPING_WITH_DONE).takeIf { listed.isEmpty() }.orEmpty(), actions,
                        modifier.entrance(rememberEntrance(0)), spread = beside, inset = inset,
                        room = cardWide - inset * 2,
                        note = layout != TodayLayout.Phone || routineNow == null && !tight,
                        tight = tight,
                    )
                }
                val useWeek = { new: StartedWeek ->
                    val s = studying.settings
                    val plan = new.week.toUse(new.kept.course.name, new.kept.id)
                    // Without room for it, or to keep the one in use, My routines says so.
                    if (courses.haveRoom(s, plan, beside = s.goesBeside(plan))) routines.useWeek(new.kept, new.week, notes) else onOpen(RoutinesRoute)
                }
                val nextPanel: @Composable (TodaySteps?, Modifier) -> Unit = { picked, modifier ->
                    val ui = steps
                    val next = picked?.next
                    if (ui != null && next != null) {
                        Eased(modifier.entrance(rememberEntrance(1)), eases = !beside) { panel ->
                            NextPanel(
                                next, ui, picked.others, vm.offers, headed = beside,
                                onOpen = onOpen,
                                onKnownWords = { onOpen(PickWordsRoute(known = it)) },
                                onChoose = { step -> step.activity?.let(vm::choose) },
                                onUseWeek = useWeek,
                                onDiscard = { draft ->
                                    container.forms.remove(draft)
                                    notes?.sayDiscarded { container.forms.putBack(draft) }
                                },
                                modifier = panel,
                                inset = inset,
                                narrow = maxWidth < NARROW,
                                opening = opening,
                                short = layout == TodayLayout.Phone,
                                tight = tight,
                                width = cardWide - inset * 2,
                            )
                        }
                    }
                }
                val days = if (three) vm.daysStudied.collectAsStateWithLifecycle().value else null
                val routineCard: @Composable (Modifier) -> Unit = { modifier ->
                    routine?.let { today ->
                        if (routineNow != null) {
                            val several = today.inUse.size > 1
                            // One offer at a time. The next comes once this one is answered.
                            val waiting = waitingStart(today, courses, studying.settings).takeIf { started == null }
                            val begins = notBegun(today, courses)
                            val resting = today.inUse.firstOrNull { it.isOff(today.today) }?.routine?.takeIf { several && routineNow != RoutineState.WeekOff }
                            val aside = when {
                                begins != null -> startText(begins, today.today).let { if (several) fr(begins.name ?: stringResource(Res.string.routines_unnamed)) + " · " + it else it }
                                resting != null -> stringResource(Res.string.routines_week_off, fr(resting.name ?: stringResource(Res.string.routines_unnamed)))
                                else -> null
                            }
                            Eased(modifier.entrance(rememberEntrance(1)), eases = !beside) { panel ->
                                RoutinePanel(
                                    today.routine, routineNow, listed = stepsListed,
                                    width = if (three) third else if (columnsBelow || beside && stepsFirst) half else room,
                                    RoutineActions(open = { onOpen(RoutineRoute()) }, openStep = { step -> (if (three) chosen?.fitting?.get(step.kind)?.route else null)?.let(onOpen) ?: onRoutineStep(step) }, add = { onOpen(RoutineAddRoute()) }, useWeek = useWeek, notNow = { routines.notNow(it.kept.id, notes) }, putAway = { routines.pause(it, notes, Res.string.routine_kept_for_later) }),
                                    panel,
                                    several = several,
                                    started = started.takeIf { offered?.next !is Step.NewWeek },
                                    inUse = weekInUse(today.routine, courses),
                                    ended = endedRoutine(today, courses).takeIf { !several || started == null && waiting == null },
                                    aside = aside,
                                    waiting = waiting,
                                    inset = inset,
                                    week = if (!three) null else {
                                        { key -> days?.let { RoutineWeek(today, it, Modifier.padding(horizontal = inset), key) } }
                                    },
                                )
                            }
                        }
                    }
                }
                val next = chosen?.next
                val text = steps?.let { ui -> remember(ui, next) { shortText(ui.texts, ui, next) } }
                val saved = studying.settings.todayTiles
                val takeOff = { shown: List<TodayTile>, tile: TodayTile ->
                    vm.takeOff(shown, tile)
                    scope.launch {
                        val name = getString(tile.title)
                        snackbar.currentSnackbarData?.dismiss()
                        val undone = snackbar.showSnackbar(
                            getString(Res.string.today_taken_off, name),
                            getString(Res.string.action_undo),
                            duration = undoFor,
                        )
                        if (undone == SnackbarResult.ActionPerformed) vm.putBack()
                    }
                    Unit
                }
                // The short text can stand beside the board instead of on it. It keeps its place among the tiles then.
                val tileBoard: @Composable (List<TodayTile>, Modifier, columns: Int, width: Dp, height: Dp, apart: TodayTile?) -> Unit = { shown, modifier, columns, width, height, apart ->
                    tiles?.let { ui ->
                        LaunchedEffect(shown) {
                            delay(SETTLED)
                            vm.prepare(shown)
                        }
                        TileBoard(
                            shown.filter { it != apart }, ui.copy(text = text), board, columns, width, height, studying.settings.haptics,
                            onOpen = { if (it is LearnSection) onLearn(it) else onOpen(it) },
                            onOrder = {
                                // Undo puts all the tiles back as they were, so it goes once they change again.
                                snackbar.currentSnackbarData?.dismiss()
                                vm.saveTiles(if (apart == null) it else it.toMutableList().apply { add(shown.indexOf(apart), apart) })
                            },
                            onTakeOff = { takeOff(shown, it) },
                            modifier = modifier,
                            halves = layout == TodayLayout.Tall,
                            iconAtEnd = layout == TodayLayout.Wide && pointsWithMouse(),
                        )
                    }
                }
                val addTile = { shown: List<TodayTile>, tile: TodayTile ->
                    snackbar.currentSnackbarData?.dismiss()
                    vm.addTile(shown, tile)
                }
                val bottom = tabPageBottom(if (wide) Spacing.xl else Spacing.l)
                // How high the panels over the tiles are, once they are laid out.
                val over = remember { mutableStateMapOf<Int, Int>() }
                // A row of tiles needs little of a computer's window. With nothing else to list, expressions to read take what is left.
                val readUnder = !early && !largeText() && growing && layout == TodayLayout.Wide && pointsWithMouse() && listed.isEmpty() && over.isNotEmpty()
                val expressions = if (readUnder) vm.expressions.collectAsStateWithLifecycle().value else emptyList()
                val underPanels = window - Spacing.xs - bottom - HEADING - with(LocalDensity.current) { over.values.filter { it > 0 }.fold(0.dp) { sum, height -> sum + height.toDp() + gap } }
                // Under three cards both columns keep to the window: the tiles are lower, and only the words that fit are listed.
                val columnHigh = underPanels + HEADING + if (over.isEmpty()) -cardsHigh - gap else over[2]?.takeIf { it > 0 }?.let { with(LocalDensity.current) { it.toDp() } + gap } ?: 0.dp
                val columnTile = if (three && pointsWithMouse()) ((columnHigh - HEADING - TILE_GAP * 3 - Spacing.xs) / 4).coerceIn(LOWEST_WITH_A_MOUSE, tileHeight) else tileHeight
                val expressionRows = { tileRows: Int ->
                    fun left(tile: Dp) = ((underPanels - (tile + TILE_GAP) * tileRows + TILE_GAP - gap - WORDS_HEADING) / WORD_ROW).toInt()
                    // Taller tiles first, as long as a few rows still fit under them.
                    val rows = left(ROOMY_TILE).takeIf { it >= EXPRESSION_ROWS } ?: left(LOWEST_TILE)
                    // Their room is kept from the start, so that the tiles don't move once they are read.
                    if (expressions?.isEmpty() == true || rows < 2) 0 else minOf(rows, MOST_EXPRESSION_ROWS)
                }
                val practice: @Composable (Modifier, columns: Int, width: Dp, count: Int) -> Unit = { modifier, columns, width, count ->
                    if (tiles != null) {
                        val shown = TodayTiles.shown(saved, studying.settings.startLevel, count, notes = true)
                        val rows = (shown.size + columns - 1) / columns
                        // Upright they are two across wherever the page has this much room.
                        val under = expressionRows(rows)
                        val highest = when {
                            layout == TodayLayout.Tall -> HIGHEST_OF_TWO * ((shown.size + 1) / 2)
                            under > 0 -> minOf(highestTile * rows + TILE_GAP * (rows - 1), underPanels - gap - WORDS_HEADING - WORD_ROW * under)
                            else -> highestTile * rows
                        }
                        PracticeSection(
                            shown, board,
                            onAdd = { addTile(shown, it) },
                            modifier = (if (growing) modifier.growsTo(highest + HEADING) else modifier).entrance(rememberEntrance(3)),
                        ) {
                            val fill = growing || width == half
                            tileBoard(shown, if (fill) Modifier.fillMaxWidth().weight(1f, fill = true) else if (phone) Modifier.fillMaxWidth().roomyHeight(0.dp, 0.dp, TILE_GIVES * rows) else Modifier.fillMaxWidth(), columns, width, if (!growing) columnTile else if (pointsWithMouse()) LOWEST_WITH_A_MOUSE else LOWEST_TILE, null)
                        }
                        if (under > 0 && !expressions.isNullOrEmpty()) {
                            FirstWordsPanel(stringResource(Res.string.today_expressions), expressions.take(under * 2), columns = true, actions.openWord, Modifier.entrance(rememberEntrance(4)))
                        }
                    }
                }
                val resumeSection: @Composable () -> Unit = {
                    val ui = steps
                    val resume = chosen?.resume
                    if (ui != null && resume != null) {
                        DisposableEffect(Unit) { onDispose { over.remove(2) } }
                        Column(Modifier.onSizeChanged { over[2] = it.height }.entrance(rememberEntrance(2))) {
                            SectionHeading(stringResource(Res.string.today_continue))
                            ResumePanel(resume, ui, onOpen)
                        }
                    }
                }

                val onFirstDays = if (!phone) TodayTiles.ON_A_PHONE + 1 else if (!twoRows || largeText()) 2 else TodayTiles.ON_A_PHONE

                // About how high what is still to load will be.
                val card = routine == null && studying.settings.routine.enabled
                val loading = when {
                    steps != null && tiles != null -> 0
                    early -> TodayTiles.own(saved).size.takeIf { it > 0 } ?: onFirstDays
                    else -> TodayTiles.shown(saved, studying.settings.startLevel, TodayTiles.ON_A_PHONE, notes = true).size
                }
                val awaited = { share: Float ->
                    val rows = (loading + 1) / 2
                    (if (card) RoomToSpare.between(68.dp, ROUTINE_CARD, 92.dp, share) else 0.dp) +
                        (if (steps == null && !stepsFirst) RoomToSpare.between(NEXT_ON_A_PHONE, NEXT_ON_A_PHONE + 4.dp, NEXT_ON_A_PHONE + 32.dp, share) else 0.dp) +
                        (if (rows > 0) HEADING - TILE_GAP + (LOWEST_TILE + TILE_GAP + RoomToSpare.between(0.dp, 0.dp, TILE_GIVES, share)) * rows else 0.dp)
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
                            .padding(top = Spacing.xs, bottom = bottom),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // On a phone what is left goes to the gaps. Anywhere else the tiles take it.
                        val spare = rememberRoomToSpare().takeIf { phone }
                        GrowingColumn(window - Spacing.xs - bottom, gap, Modifier.fillMaxWidth(), spare, awaited, scrolling = if (tight) 0f else RoomToSpare.HALFWAY) {
                            if (beside) {
                                Row(Modifier.onSizeChanged { over[0] = it.height }.heightIn(min = cardsHigh).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(if (three) Spacing.l else columnGap)) {
                                    studyPanel(Modifier.weight(1f).fillMaxHeight())
                                    if (stepsFirst && !three) routineCard(Modifier.weight(1f).fillMaxHeight())
                                    else if (steps == null || three && routineNow == null) Spacer(Modifier.weight(1f)) else nextPanel(offered, Modifier.weight(1f).fillMaxHeight())
                                    if (three) if (routineNow == null) Spacer(Modifier.weight(1f)) else routineCard(Modifier.weight(1f).fillMaxHeight())
                                }
                            } else {
                                Column {
                                    studyPanel(Modifier)
                                    if (routineNow != null) {
                                        Gap(Spacing.s, SECTION_GAP, Spacing.l)
                                        routineCard(Modifier)
                                    }
                                    if (phone) {
                                        if (chosen != null) {
                                            val asks = !stepsFirst && chosen.next != null
                                            // It keeps what it said while it folds away.
                                            var last by remember { mutableStateOf(chosen) }
                                            if (asks) last = chosen
                                            Column(Modifier.roomFor(asks)) {
                                                Unfold(asks) {
                                                    Column {
                                                        Gap(Spacing.s, SECTION_GAP, Spacing.l)
                                                        nextPanel(last, Modifier)
                                                    }
                                                }
                                            }
                                        }
                                        Gap(0.dp, 0.dp, Spacing.s)
                                    }
                                }
                                if (layout != TodayLayout.Phone && !stepsFirst && chosen?.next != null) {
                                    Column {
                                        SectionHeading(stepLabel(chosen.next))
                                        nextPanel(chosen, Modifier)
                                    }
                                }
                            }
                            // With something to continue it stands in a column of a large window, which isn't known until the steps are read.
                            if (beside && !three && !stepsFirst && !columnsBelow && (steps != null || layout == TodayLayout.Side)) {
                                routineCard(Modifier.onSizeChanged { over[1] = it.height })
                                DisposableEffect(Unit) { onDispose { over.remove(1) } }
                            }
                            val firstSteps: @Composable () -> Unit = {
                                // Read before the tiles show, since they can stand under them. Tiles that show already, in a window made larger, don't go away for it.
                                val expressions = if (layout == TodayLayout.Wide && studying.firstDays == 0) vm.expressions.collectAsStateWithLifecycle().value else emptyList()
                                var tilesShown by remember { mutableStateOf(false) }
                                if (tiles != null && (expressions != null || tilesShown)) {
                                    SideEffect { tilesShown = true }
                                    // On a phone one text is enough. A wide window has the start of the short one, beside the four tiles.
                                    val first = if (text != null && !(phone && next is Step.ToText)) TodayTile.ShortText else TodayTile.Expressions
                                    val shown = TodayTiles.own(saved).ifEmpty { TodayTiles.forFirstDays(onFirstDays, first) }
                                    val open = text.takeIf { !phone && TodayTile.ShortText in shown }
                                    val alongside = layout == TodayLayout.Wide && open != null && shown.size > 1
                                    // What the panels above leave on a wide window. The list of words takes only the rows that fit whole.
                                    // The routine's steps stand beside studying, and then its card isn't there to make room for.
                                    val below = high + (if (stepsFirst && !three) ROUTINE_CARD else 0.dp) - ABOVE_THE_TILES - (cardsHigh - LOWEST_CARDS).coerceAtLeast(0.dp) - when (chosen?.resume) {
                                        null -> 0.dp
                                        is Step.ToText -> CONTINUE_TEXT
                                        else -> CONTINUE_LESSON
                                    }
                                    val wordRows = ((below - LOWEST_TILE * 2 - WORDS_HEADING) / WORD_ROW).toInt().coerceIn(2, 4)
                                    // More of them only once the short text shows whole and every tile has its room. Large text makes every row higher.
                                    val textHeight = if (open == null || layout != TodayLayout.Wide) 0.dp else TEXT_HEADING + linesHigh(shortTextLines(open, if (alongside) half else room))
                                    val tilesHeight = when {
                                        alongside -> (LOWEST_TILE + TILE_GAP) * (shown.size / 2)
                                        open == null -> minOf(windowHeight / 4, HIGHEST_ON_A_COMPUTER) * ((shown.size + 3) / 4)
                                        else -> 0.dp
                                    }
                                    val spare = below - taller * LINES_OVER_THE_WORDS - maxOf(textHeight, tilesHeight) - WORDS_HEADING
                                    val roomyRows = if (largeText()) 0 else (spare / WORD_ROW).toInt().coerceIn(0, 6)
                                    // On the first day there are no words yet, and a large window has expressions to read in their place.
                                    val toRead = !expressions.isNullOrEmpty() && roomyRows >= EXPRESSION_ROWS
                                    val beneath = when (layout) {
                                        TodayLayout.Side -> emptyList()
                                        TodayLayout.Wide -> if (toRead) expressions.orEmpty().take(roomyRows * 2) else words.takeLast(maxOf(wordRows, roomyRows) * 2)
                                        else -> words.takeLast(WORDS_ON_A_TABLET)
                                    }
                                    val left = below - (if (beneath.isEmpty()) 0.dp else WORDS_HEADING + WORD_ROW * ((beneath.size + 1) / 2))
                                    PracticeSection(shown, board, onAdd = { addTile(shown, it) }, first = true, modifier = Modifier.entrance(rememberEntrance(3))) {
                                        if (phone) tileBoard(shown, Modifier.fillMaxWidth().roomyHeight(0.dp, 0.dp, TILE_GIVES * ((shown.size + 1) / 2)), 2, room, tileHeight, null)
                                        else FirstDays(
                                            reading = open?.let { text ->
                                                { modifier ->
                                                    val lines = when (layout) {
                                                        // What the panels above and the words below leave of the window.
                                                        TodayLayout.Wide -> linesIn(maxOf(left, LOWEST_TILE * 2) - TEXT_HEADING)
                                                        TodayLayout.Tall -> linesIn(high - 780.dp - WORD_ROW * (beneath.size / 2f))
                                                        else -> 0
                                                    }
                                                    ShortTextTile(text, lines, board.moving, onOpen, { takeOff(shown, TodayTile.ShortText) }.takeIf { shown.size > 1 }, modifier)
                                                }
                                            },
                                            title = stringResource(if (toRead) Res.string.today_expressions else Res.string.today_your_words),
                                            words = beneath,
                                            alongside = alongside,
                                            gap = columnGap,
                                            onOpen = onOpen,
                                        ) { modifier ->
                                            val apart = TodayTile.ShortText.takeIf { open != null }
                                            // Beside the text the tiles end where it does. Large text can need more than their usual height.
                                            val highest = if (largeText()) Dp.Unspecified else highestTile * (shown.size / 2)
                                            if (alongside) tileBoard(shown, modifier.heightIn(max = highest).fillMaxHeight(), 2, half, LOWEST_TILE, apart)
                                            else {
                                                val rows = (shown.size + 3) / 4
                                                val height = if (layout == TodayLayout.Wide) minOf(left / rows, windowHeight / 4, HIGHEST_ON_A_COMPUTER) else LOWEST_TILE
                                                tileBoard(shown, modifier, 4, room, maxOf(height, LOWEST_TILE), apart)
                                            }
                                        }
                                    }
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
                                            if (!stepsFirst && !three) routineCard(Modifier)
                                            resumeSection()
                                            val resumed = over[2]?.takeIf { it > 0 }?.let { with(LocalDensity.current) { it.toDp() } } ?: CONTINUE_TEXT
                                            val fit = ((columnHigh - resumed - gap - AROUND_THE_WORDS) / WORD_ROW).toInt().coerceAtLeast(1)
                                            SlippingPanel(if (three) listed.take(fit) else if (routineNow == null || stepsFirst) listed else listed.take(if (stepsListed) SLIPPING_WITH_STEPS else SLIPPING_WITH_ROUTINE), columns = false, actions.practise, actions.openWord, Modifier.weight(1f).entrance(rememberEntrance(3)))
                                        }
                                        practice(Modifier.weight(1f).fillMaxHeight(), 2, half, TodayTiles.ON_A_WIDE_WINDOW)
                                    }
                                else -> {
                                    resumeSection()
                                    val count = if (layout == TodayLayout.Wide || layout == TodayLayout.Tall) TodayTiles.ON_A_WIDE_WINDOW else TodayTiles.ON_A_PHONE
                                    practice(Modifier, if (phone) 2 else 4, room, count)
                                    if (listed.isNotEmpty()) SlippingPanel(listed, columns = true, actions.practise, actions.openWord, Modifier.padding(top = Spacing.xs).entrance(rememberEntrance(4)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Opens the page about a finished level, or asks one of the two questions Today has, when it is time for one and nothing is offered under Next for you. With nothing to ask, it can say how long ago the app was updated. */
@Composable
private fun TodayQuestion(vm: TodayViewModel, settings: Settings?, offer: Offer?, onOpen: (Any) -> Unit) {
    val from = installedFrom()
    val updatedByHand = from?.updatedByHand == true
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.lookForFinished()
        if (updatedByHand) vm.lookForUpdateReminder()
    }
    val offersPlan by vm.offersPlan.collectAsStateWithLifecycle()
    // One question a visit: when the page has asked one, the others wait until the learner is back on it.
    // An offer or a finished level that comes late takes the place of a question, which would otherwise follow its answer.
    var asked by remember { mutableStateOf<Asked?>(null) }
    val fewerNew by vm.fewerNew.collectAsStateWithLifecycle()
    val finished by vm.finished.collectAsStateWithLifecycle()
    val notUpdated by vm.notUpdated.collectAsStateWithLifecycle()
    val asks = when {
        // A question would otherwise flash up before the page that takes its place. An offer is there already, and may be answered by then.
        finished == null -> Asked.Offer.takeIf { offer != null }
        !finished.isNullOrEmpty() -> Asked.Level
        offer != null -> Asked.Offer
        offersPlan -> Asked.Plan
        fewerNew != null -> Asked.FewerNew
        notUpdated != null -> Asked.Update
        else -> null
    }
    LaunchedEffect(asks) { if (asked == null || asks == Asked.Offer || asks == Asked.Level) asked = asks }
    if (settings == null) return
    // Only while Today is in front, so it never comes over a card for someone who was quicker.
    val opens = !finished.isNullOrEmpty() && nothingElseAsks(settings)
    LaunchedEffect(opens) { if (opens) onOpen(LevelFinishedRoute(vm.takeFinished().joinToString(",") { it.name })) }
    FirstWeeksQuestion(settings, offersPlan && offer == null && asked == Asked.Plan, onShow = { onOpen(FirstWeeksRoute) }, onAnswer = vm::answerPlan)
    FewerNewQuestion(settings, fewerNew.takeIf { offer == null && asked == Asked.FewerNew }, onAnswer = vm::answerFewerNew)
    UpdateReminderDialog(settings, notUpdated.takeIf { asked == Asked.Update }, portable = from?.portable == true, onShown = vm::saidNotUpdated)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayBar(onAdd: () -> Unit) {
    val title = stringResource(Res.string.nav_today)
    ScreenBar(
        title,
        actions = {
            val add = stringResource(Res.string.action_add_card)
            BarButton(add, "plus", onClick = onAdd) {
                Tip(add) {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Outlined.Add, contentDescription = add)
                    }
                }
            }
        },
    ) { actions -> TopAppBar(title = { BarTitle(title) }, actions = actions) }
}

/** [content] with the [modifier] for its panel, whose height [eases] to a new one where the panel has a row to itself. */
@Composable
private fun Eased(modifier: Modifier, eases: Boolean, content: @Composable (Modifier) -> Unit) {
    if (eases) Box(modifier.easesHeight()) { content(Modifier) } else content(modifier)
}

/** A tap anywhere else ends moving the tiles, and a sideways swipe does nothing until then. */
private fun Modifier.endsMoving(end: () -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { end() } }.pointerInput(Unit) { detectHorizontalDragGestures { _, _ -> } }

/** The name of a part of the page, with its [buttons] at the end of the line. Every one is as tall, so columns side by side stay level. */
@Composable
private fun SectionHeading(text: String, buttons: @Composable RowScope.() -> Unit = {}) {
    EndOrUnder(
        end = { Row(content = buttons) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        gap = 0.dp,
        under = 0.dp,
        // The last word ends where the panels do; the button around it reaches into the margin.
        reach = BUTTON_SIDE,
    ) { GroupHeading(text) }
}

/** The heading of the practice tiles with its buttons, and the [tiles] under it. It has other words in the [first] days. */
@Composable
private fun PracticeSection(
    shown: List<TodayTile>,
    board: TileBoardState,
    onAdd: (TodayTile) -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    tiles: @Composable ColumnScope.() -> Unit,
) {
    val heading = stringResource(
        when {
            // The two buttons leave less room for the heading while the tiles move.
            first && !board.moving -> Res.string.today_minute
            TodayTile.Notes in shown && !first -> Res.string.today_practice_notes
            else -> Res.string.today_practice
        },
    )
    Column(modifier) {
        SectionHeading(heading) {
            if (board.moving) {
                AddTile(TodayTile.entries - shown.toSet(), onAdd)
                TextButton(onClick = { board.moving = false }, shapes = pressShapes()) { Text(stringResource(Res.string.action_done)) }
            } else {
                TextButton(onClick = { board.moving = true }, shapes = pressShapes()) { Text(stringResource(Res.string.today_edit)) }
            }
        }
        tiles()
    }
}

/**
 * The first days on a wide window: the start of a very short text ([reading]), the [tiles] below it or
 * [alongside], and a panel of [words] with their [title].
 */
@Composable
private fun FirstDays(
    reading: (@Composable (Modifier) -> Unit)?,
    title: String,
    words: List<SlippingWord>,
    alongside: Boolean,
    gap: Dp,
    onOpen: (Any) -> Unit,
    tiles: @Composable (Modifier) -> Unit,
) {
    val learned: @Composable () -> Unit = {
        if (words.isNotEmpty()) FirstWordsPanel(title, words, columns = true, { onOpen(EntryRoute(it)) })
    }
    Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        if (alongside) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                reading?.invoke(Modifier.weight(1f).fillMaxHeight())
                tiles(Modifier.weight(1f))
            }
            learned()
        } else {
            reading?.invoke(Modifier)
            learned()
            tiles(Modifier.fillMaxWidth())
        }
    }
}

/** How long Today is left alone before it reads what its tiles open, in milliseconds. */
private const val SETTLED = 1_500L

/** The heights a practice tile keeps to, and the line above the tiles. */
private val LOWEST_TILE = 98.dp
private val LOWEST_WITH_A_MOUSE = 76.dp
private val HIGHEST_TILE = 320.dp
private val HIGHEST_ON_A_COMPUTER = 220.dp
private val ROOMY_TILE = 116.dp
private val HIGHEST_OF_TWO = 200.dp
private val HEADING = 48.dp

/** About what stands above the tiles in the first days on a wide window, without the routine. */
private val ABOVE_THE_TILES = 346.dp

/** What the panel of the first words has around its rows, and one of the rows. */
private val WORDS_HEADING = 52.dp
private val WORD_ROW = 49.dp

/** What the panel of the words that slip takes besides them, and from what height a window has room for it under the tiles as well. */
private val AROUND_THE_WORDS = 112.dp
private val ROOM_UNDER_THE_TILES = 760.dp

/** **Continue** above the tiles, with a lesson or with two lines of a text. */
private val CONTINUE_LESSON = 128.dp
private val CONTINUE_TEXT = 188.dp

/** How many lines there are one under the other above the list of words, without those of the short text. */
private const val LINES_OVER_THE_WORDS = 10

/** With fewer rows than this, expressions to read aren't worth the lines they take from the text. */
private const val EXPRESSION_ROWS = 3

/** How many rows of them stand under the tiles after the first days. */
private const val MOST_EXPRESSION_ROWS = 6

/** How many of the first words an upright tablet lists. */
private const val WORDS_ON_A_TABLET = 8

/** What the panel of a text has around its lines, less the gap between two tiles. */
private val TEXT_HEADING = 74.dp

/** How many lines of French fit in [height], and never fewer than two. */
@Composable
private fun linesIn(height: Dp): Int = with(LocalDensity.current) { (height / ExampleStyle.lineHeight.toDp()).toInt().coerceAtLeast(2) }

@Composable
private fun linesHigh(lines: Int): Dp = with(LocalDensity.current) { ExampleStyle.lineHeight.toDp() * lines }

/** From this width, on the wide layout, Today shows two columns unless the window is higher than it is wide: tablets in landscape and desktop windows. */
private val TWO_COLUMNS = 840.dp

/** A window lower than this is a phone on its side, where two columns help from a smaller width. */
private val SHORT = 480.dp
private val TWO_SHORT_COLUMNS = 560.dp

/** The heights from which a phone holds two rows of tiles under the panels, and two rows of taller ones. */
private val TWO_ROWS = 585.dp
private val TALL_TILES = 670.dp

/** With less than this the panels and tiles of a phone stand closer, so that the page still ends a little above the tabs. */
private val ROOMY_TWO_ROWS = 640.dp
private val ROOMY_ONE_ROW = 530.dp

/** A line at the usual text size, and how many there are one under the other on a phone. */
internal val USUAL_LINE = 20.dp
private const val LINES_ON_A_PHONE = 14

/** The routine's card on one line, with the gap above it. */
private val ROUTINE_CARD = 80.dp

/** From this width Today has three cards at the top instead of two, with the routine as the third. Each is about as wide as a phone's then. */
private val THREE_CARDS = 900.dp

/** A card narrower than this keeps less room at its sides. */
private val ROOMY_CARD = 340.dp

/** How high the three are. A card with more to say makes them higher. */
private val LOWEST_CARDS = 212.dp
private val HIGHEST_CARDS = 256.dp

/** **Next for you** on a phone with a title on one line, and the gap above it, both at their smallest. */
private val NEXT_ON_A_PHONE = 140.dp

/** How much taller a row of tiles gets on a phone with room to spare. */
private val TILE_GIVES = 16.dp

/** A phone narrower than this is a small one. */
private val NARROW = 380.dp

/** Between two parts of the page. */
private val SECTION_GAP = 12.dp

/** Before a heading on a phone, whose line has room of its own. */
private val PHONE_HEADING_GAP = 4.dp
private val COLUMN_GAP = 16.dp

/** The room on each side of a text button's label. */
private val BUTTON_SIDE = 12.dp

/** How many slipping words stand under Done for today. */
private const val SLIPPING_WITH_DONE = 3

/** How many stand under the routine in one column of a wide window. */
private const val SLIPPING_WITH_ROUTINE = 3
private const val SLIPPING_WITH_STEPS = 1
