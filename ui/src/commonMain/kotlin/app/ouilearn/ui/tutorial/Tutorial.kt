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

package app.ouilearn.ui.tutorial

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceIn
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.FocusSpot
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.ShortcutHint
import app.ouilearn.ui.components.commandKey
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.tour_keys_body
import app.ouilearn.ui.res.tour_keys_title
import app.ouilearn.ui.theme.animSpring
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.DialogScrim
import app.ouilearn.ui.platform.fullWindowDialog
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.setup_skip
import app.ouilearn.ui.res.tour_counter
import app.ouilearn.ui.res.tour_done
import app.ouilearn.ui.res.tour_grading_body
import app.ouilearn.ui.res.tour_grading_title
import app.ouilearn.ui.res.tour_learn_body
import app.ouilearn.ui.res.tour_learn_title
import app.ouilearn.ui.res.tour_progress_body
import app.ouilearn.ui.res.tour_progress_title
import app.ouilearn.ui.res.tour_settings_body
import app.ouilearn.ui.res.tour_settings_body_tap
import app.ouilearn.ui.res.tour_settings_title
import app.ouilearn.ui.res.tour_skip
import app.ouilearn.ui.res.tour_states_body
import app.ouilearn.ui.res.tour_states_title
import app.ouilearn.ui.res.tour_today_body
import app.ouilearn.ui.res.tour_today_title
import app.ouilearn.ui.tabIcon
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A page of the tour; [tabIndex] is the tab it is about, or -1 for none. */
private class Page(val title: StringResource, val body: StringResource, val tabIndex: Int, val tabLabel: StringResource?)

/**
 * Today's plan and how a session works first, then each tab. With a mouse and keyboard, a last page
 * shows where the shortcuts and the word menus are. [TutorialDialog] puts the tab pages in the order
 * of the tab bar it walks through.
 */
private val tourPages = listOf(
    Page(Res.string.tour_today_title, Res.string.tour_today_body, tabIndex = 0, tabLabel = Res.string.nav_today),
    Page(Res.string.tour_grading_title, Res.string.tour_grading_body, tabIndex = 0, tabLabel = Res.string.nav_today),
    Page(Res.string.tour_learn_title, Res.string.tour_learn_body, tabIndex = 1, tabLabel = Res.string.nav_phrasebook),
    Page(Res.string.tour_states_title, Res.string.tour_states_body, tabIndex = 2, tabLabel = Res.string.nav_browse),
    Page(Res.string.tour_progress_title, Res.string.tour_progress_body, tabIndex = 3, tabLabel = Res.string.nav_progress),
    Page(Res.string.tour_settings_title, Res.string.tour_settings_body, tabIndex = 4, tabLabel = Res.string.nav_settings),
) + if (pointsWithMouse()) listOf(Page(Res.string.tour_keys_title, Res.string.tour_keys_body, tabIndex = -1, tabLabel = null)) else emptyList()

private val TAB_ORDER = listOf(0, 1, 2, 3, 4)

/** The pages from left to right along the tab bar, wherever a platform puts each tab. */
private fun pagesAlong(tabOrder: List<Int>) = tourPages.sortedBy { if (it.tabIndex < 0) tabOrder.size else tabOrder.indexOf(it.tabIndex) }

/** The page of the tour about the tab at [index], for a learner on page [from] who opens that tab: the same one if it is about it. */
fun tourPageAbout(index: Int, from: Int, tabOrder: List<Int> = TAB_ORDER): Int {
    val pages = pagesAlong(tabOrder)
    return if (pages.getOrNull(from)?.tabIndex == index) from else pages.indexOfFirst { it.tabIndex == index }.coerceAtLeast(0)
}

/** How many pages the tour has, so Settings can say it without a number written into a string. */
internal val TOUR_PAGES: Int get() = tourPages.size

/**
 * The tab a page is about, by its icon and its name: so a new learner sees which tab it
 * is, also with small tabs, which show icons only.
 */
@Composable
private fun TabName(index: Int, label: String) {
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tabIcon(index), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        ShortcutHint(commandKey("${index + 1}"), color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** The height of what stands here, which isn't drawn and which a screen reader doesn't hear. */
private fun Modifier.onlyItsHeight(): Modifier = layout { measurable, _ ->
    val height = measurable.measure(Constraints()).height
    layout(0, height) {}
}

/** The tour card's widest size: about a phone's width, so lines stay short on a tablet or desktop. */
private val TOUR_MAX_WIDTH = 560.dp

/**
 * A page's text with the name at the start of each list line in bold ("Again:", "Lessons :"), so
 * the names stand apart from descriptions that wrap onto a second line. A name is up to four words
 * before the line's first colon.
 */
internal fun tourText(body: String): AnnotatedString = buildAnnotatedString {
    body.split('\n').forEachIndexed { i, line ->
        if (i > 0) append('\n')
        val colon = line.indexOf(':')
        val name = if (colon > 0) line.substring(0, colon).trimEnd(' ', '\u00A0', '\u202F') else ""
        if (name.isNotEmpty() && colon < line.length - 1 && name.split(' ').size <= 4 && ',' !in name) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(line.substring(0, colon + 1)) }
            append(line.substring(colon + 1))
        } else {
            append(line)
        }
    }
}

/**
 * A short tour of the tabs, shown once after setup and opened again from Settings. Every page can be skipped. Where
 * [tabAt] knows where a page's tab sits in the sidebar (in window coordinates), the card stands
 * beside it with a pointer, on the side away from the sidebar ([sidebarRight]); otherwise it is
 * docked near the bottom. [at] is the page it is on, for whoever shows it to keep while another page
 * covers the tour, or to turn it.
 */
@Composable
fun TutorialDialog(
    onDone: () -> Unit,
    onShowTab: (Int) -> Unit = {},
    tabAt: (Int) -> Rect? = { null },
    sidebarRight: Boolean = false,
    tabOrder: List<Int> = TAB_ORDER,
    swipesBetweenTabs: Boolean = true,
    at: MutableIntState = rememberSaveable { mutableIntStateOf(0) },
) {
    val pages = remember(tabOrder) { pagesAlong(tabOrder) }
    var page by at
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    val showTab by rememberUpdatedState(onShowTab)
    // That the tour is over takes a moment to save, longest while the words are being installed. The card
    // goes at once, and no tab may open over Today meanwhile.
    var over by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(page, over) {
        if (over) return@LaunchedEffect
        // The tour can have ended in the frame just before.
        if (!over && pages[page].tabIndex >= 0) showTab(pages[page].tabIndex)
    }
    fun finish() {
        over = true
        onShowTab(0)
        onDone()
    }
    fun next() {
        if (page < pages.lastIndex) page++ else finish()
    }
    if (over) return
    Dialog(
        onDismissRequest = { finish() },
        properties = fullWindowDialog(),
    ) {
        // Keep the scrim light and dock the card near the bottom so the learner can see the live
        // tab switching above it instead of a dark overlay hiding the screen.
        DialogScrim(0.22f)
        BackHandler(enabled = page > 0) { page-- }
        // On the desktop the card takes the keyboard, so the arrow keys and Enter turn its pages. On
        // Android the arrows keep moving between its buttons, and TalkBack reads it as before.
        val keys = pointsWithMouse()
        val focus = remember { FocusSpot() }
        val pageKeys = LocalPageKeys.current
        // Open from the start, the tour is there before the window has the keyboard, and has to ask again
        // then. It also asks again when the button that had the focus goes, as Back does on the first page.
        val active = LocalWindowInfo.current.isWindowFocused
        var taken by remember { mutableStateOf(false) }
        if (keys && !taken) {
            androidx.compose.runtime.LaunchedEffect(active) {
                val _ = focus.takeFocus()
                taken = active
            }
        }
        val card: @Composable (Modifier, Dp) -> Unit = { cardModifier, textMax ->
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = cardModifier,
            ) {
                // Swiping turns the pages too, like the Next and Back buttons.
                Column(
                    Modifier
                        .then(
                            if (keys) {
                                Modifier
                                    .then(pageKeys?.watch ?: Modifier)
                                    .onFocusChanged { if (!it.hasFocus) taken = false }
                                    .onKeyEvent { event ->
                                        if (event.type != KeyEventType.KeyDown || event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return@onKeyEvent false
                                        // The Enter that opened the tour, or turned the last page, can still be down.
                                        if (pageKeys?.repeats == true) return@onKeyEvent true
                                        when (event.key) {
                                            Key.DirectionRight, Key.Enter, Key.NumPadEnter -> { next(); true }
                                            Key.DirectionLeft -> { if (page > 0) page--; true }
                                            else -> false
                                        }
                                    }
                                    .focusSpot(focus)
                                    .focusable()
                            } else {
                                Modifier
                            },
                        )
                        .sideSwipe(accepts = { (if (it == Swipe.Next) page + 1 else page - 1) in pages.indices }) {
                            page += if (it == Swipe.Next) 1 else -1
                        }
                        .padding(20.dp),
                ) {
                    EndOrUnder(
                        end = {
                            Text(
                                stringResource(Res.string.tour_counter, page + 1, pages.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // The last page has no name. Its line is as high as the others, so that the text under it stays in place.
                        val named = pages[page].takeIf { it.tabLabel != null } ?: pages.last { it.tabLabel != null }
                        Row(if (named == pages[page]) Modifier else Modifier.onlyItsHeight()) { TabName(named.tabIndex, stringResource(named.tabLabel!!)) }
                    }
                    Spacer(Modifier.heightIn(min = 10.dp))
                    // In a low window the text gives way and scrolls, so the buttons under it always show.
                    ChangingContent(
                        page,
                        label = "tour",
                        change = { sideStep(targetState > initialState, speed) },
                        modifier = Modifier.weight(1f, fill = false),
                    ) { p ->
                        val scroll = rememberScrollState()
                        app.ouilearn.ui.components.ScrollCueBox(
                            state = scroll,
                            fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = textMax),
                            endsBare = true,
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scroll)
                                    .padding(end = if (pointsWithMouse()) 8.dp else 0.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(stringResource(pages[p].title), style = MaterialTheme.typography.titleLarge)
                                val body = if (pages[p].tabIndex < 0) {
                                    stringResource(pages[p].body, commandKey("/"))
                                } else {
                                    val text = if (!swipesBetweenTabs && pages[p].body == Res.string.tour_settings_body) Res.string.tour_settings_body_tap else pages[p].body
                                    stringResource(pointerWording(text))
                                }
                                Text(tourText(body), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Spacer(Modifier.heightIn(min = 12.dp))
                    Dots(page)
                    Spacer(Modifier.heightIn(min = 12.dp))
                    // In large text the buttons don't always fit side by side, in French above all. Then Skip has a line of its own.
                    FlowRow(Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
                        if (page < pages.lastIndex) {
                            val spoken = stringResource(Res.string.tour_skip)
                            TextButton(onClick = { finish() }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spoken }) { Text(stringResource(Res.string.setup_skip)) }
                        } else if (page > 0) {
                            TextButton(onClick = { page-- }) { Text(stringResource(Res.string.action_back)) }
                        }
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            if (page > 0 && page < pages.lastIndex) {
                                TextButton(onClick = { page-- }) { Text(stringResource(Res.string.action_back)) }
                                Spacer(Modifier.width(4.dp))
                            }
                            Button(
                                onClick = { next() },
                                shapes = pressShapes(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(if (page < pages.lastIndex) Res.string.action_next else Res.string.tour_done))
                            }
                        }
                    }
                }
            }
        }

        var origin by remember { mutableStateOf(Offset.Zero) }
        // The last page is about no tab, and stays where the page before it was.
        val about = pages[page].tabIndex
        val tab = tabAt(if (about >= 0) about else pages.last { it.tabIndex >= 0 }.tabIndex)?.translate(-origin)
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
            if (tab != null && maxWidth >= SIDE_CARD_WIDTH + 320.dp) {
                // Beside the sidebar there's height to spare, so longer pages show whole instead of scrolling.
                val textMax = (maxHeight - 240.dp).coerceIn(TOUR_TEXT_MAX, 400.dp)
                BesideTab(tab, about >= 0, sidebarRight, constraints.maxWidth, constraints.maxHeight, animate) { card(it, textMax) }
            } else {
                // On a wide layout the tabs are on the side, so the card can sit lower, and it keeps to a
                // readable width instead of stretching across a tablet. The taskbar of a large screen is
                // taller than the buttons of a phone.
                val wide = LocalWideLayout.current
                val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, top = maxOf(16.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp), end = 16.dp, bottom = if (wide) maxOf(32.dp, bars + 8.dp) else 92.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    // Room for the longest page, with the top of the tab it is about still in sight.
                    val textMax = (this@BoxWithConstraints.maxHeight - 412.dp).coerceIn(TOUR_TEXT_MAX, 400.dp)
                    card(Modifier.widthIn(max = TOUR_MAX_WIDTH).fillMaxWidth(), textMax)
                }
            }
        }
    }
}

/** How tall a page's text may grow before it scrolls, however low the window is. */
private val TOUR_TEXT_MAX = 230.dp

/** The card's width beside the sidebar: room for the text without long lines. */
private val SIDE_CARD_WIDTH = 440.dp

/**
 * The tour [card] beside a sidebar [tab]: a ring marks the tab, and the card stands next to it with
 * a pointer at the tab's height, gliding up or down when the page moves to another tab. Without [points]
 * the ring and the pointer fade.
 */
@Composable
private fun BesideTab(
    tab: Rect,
    points: Boolean,
    sidebarRight: Boolean,
    width: Int,
    height: Int,
    animate: Boolean,
    card: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val gap = with(density) { 20.dp.toPx() }
    val margin = with(density) { 16.dp.toPx() }
    val cardWidth = with(density) { SIDE_CARD_WIDTH.roundToPx() }
    val pointerSize = with(density) { 12.dp.toPx() }
    val glide = animSpring<Float>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
    val motion = if (animate) glide else snap()
    val tabY by animateFloatAsState(tab.center.y, motion, label = "tour pointer")
    val pointing by animateFloatAsState(if (points) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "tour ring")
    var cardHeight by remember { mutableIntStateOf(0) }
    // The pointer meets the card a little below its top, where the tab's name is.
    val cardY = (tabY - with(density) { 36.dp.toPx() }).coerceIn(margin, (height - cardHeight - margin).coerceAtLeast(margin))
    val cardX = if (sidebarRight) tab.left - gap - cardWidth else tab.right + gap
    val ring = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val r = tab.inflate(4.dp.toPx())
            drawRoundRect(
                ring,
                topLeft = Offset(r.left, tabY - r.height / 2),
                size = r.size,
                cornerRadius = CornerRadius(r.height / 2),
                style = Stroke(2.dp.toPx()),
                alpha = pointing,
            )
        }
        card(
            Modifier
                .offset { IntOffset(cardX.roundToInt().coerceIn(0, (width - cardWidth).coerceAtLeast(0)), cardY.roundToInt()) }
                .width(SIDE_CARD_WIDTH)
                .heightIn(max = with(density) { (height - 2 * margin).coerceAtLeast(0f).toDp() })
                .onSizeChanged { cardHeight = it.height },
        )
        Canvas(Modifier.fillMaxSize()) {
            val edge = if (sidebarRight) cardX + cardWidth else cardX
            val tip = if (sidebarRight) edge + pointerSize else edge - pointerSize
            val path = Path().apply {
                moveTo(edge, tabY - pointerSize)
                lineTo(tip, tabY)
                lineTo(edge, tabY + pointerSize)
                close()
            }
            drawPath(path, fill, alpha = pointing)
        }
    }
}

@Composable
private fun Dots(page: Int) {
    val description = stringResource(Res.string.tour_counter, page + 1, tourPages.size)
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        tourPages.indices.forEach { i ->
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (i == page) 8.dp else 6.dp)
                    .background(
                        if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}
