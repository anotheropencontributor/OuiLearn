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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Overview
import app.ouilearn.data.Settings
import app.ouilearn.data.Streak
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LevelProgress
import app.ouilearn.data.isFinished
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.browse.WordGroup
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.MoveUpDialog
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.chipHeight
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.listedFor
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.labelWidths
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readAs
import app.ouilearn.ui.components.rememberGrowth
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.unfolds
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_slipping
import app.ouilearn.ui.res.level_finished_most
import app.ouilearn.ui.res.level_finished_title
import app.ouilearn.ui.res.offer_level_move
import app.ouilearn.ui.res.progress_key_known
import app.ouilearn.ui.res.progress_key_learning
import app.ouilearn.ui.res.progress_lately
import app.ouilearn.ui.res.progress_learning
import app.ouilearn.ui.res.progress_levels_done
import app.ouilearn.ui.res.progress_marked
import app.ouilearn.ui.res.progress_practise
import app.ouilearn.ui.res.progress_rule
import app.ouilearn.ui.res.progress_rule_answers
import app.ouilearn.ui.res.progress_rule_forgotten
import app.ouilearn.ui.res.progress_rule_mark
import app.ouilearn.ui.res.progress_rule_not_yet
import app.ouilearn.ui.res.progress_rule_small_words
import app.ouilearn.ui.res.progress_share
import app.ouilearn.ui.res.progress_slipping_help
import app.ouilearn.ui.res.progress_small_words
import app.ouilearn.ui.res.progress_streak
import app.ouilearn.ui.res.progress_streak_best
import app.ouilearn.ui.res.progress_streak_none
import app.ouilearn.ui.res.progress_week
import app.ouilearn.ui.res.progress_words_known
import app.ouilearn.ui.res.routine_day_today
import app.ouilearn.ui.res.stats_calendar_goal_met
import app.ouilearn.ui.res.stats_calendar_studied
import app.ouilearn.ui.res.stats_chart_summary
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The levels worth a line of their own: those the learner has words in, and [startLevel], which a new
 * learner has none in yet.
 */
internal fun levelsUnderWay(levels: List<LevelProgress>, startLevel: Level): List<LevelProgress> =
    levels.filter { it.known + it.learning + it.unsure > 0 || it.level == startLevel.name }

/**
 * The words the learner knows, how that is moving, and each level's share. The number and the levels open
 * the words they count. A level [noted] as finished stays so. Once the learner's own is, their way up to
 * [next] stands here for as long as they stay.
 */
@Composable
internal fun KnownPanel(
    o: Overview,
    startLevel: Level,
    noted: Set<Level>,
    next: Level?,
    onOpenWords: (WordsRoute) -> Unit,
    onMoveUp: (Level) -> Unit,
    onStay: (Level) -> Unit,
    modifier: Modifier = Modifier,
) {
    val growth = rememberGrowth(durationMs = 800)
    var showDone by rememberSaveable { mutableStateOf(false) }
    var showRule by rememberSaveable { mutableStateOf(false) }
    val learning = o.levels.sumOf { it.learning + it.unsure }
    val smallWords = o.levels.sumOf { it.smallWords }
    val marked = o.levels.sumOf { it.marked } - smallWords
    val lines = levelsUnderWay(o.levels, startLevel)
    val finished = lines.filter { it.isFinished(noted) }
    // One or two finished levels keep their rows, and only three or more fold away.
    val done = finished.drop(shownAtFirst(finished.size, 0))
    val underWay = lines - done.toSet()
    val room = shareRoom(lines.map { it.known to it.total })
    val level: @Composable (LevelProgress, () -> Float) -> Unit = { l, grown ->
        val begun = l.learning + l.unsure
        LevelRow(l.level, l.known, begun, l.total, room, onOpen = { onOpenWords(WordsRoute(level = l.level, started = l.known + begun > 0)) }, grown)
    }
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = Spacing.xs, bottom = Spacing.xs)) {
            Beside(
                main = {
                    val opens = if (o.wordsKnown == 0) Modifier else Modifier.bleed(Spacing.s).clickable(role = Role.Button) { onOpenWords(WordsRoute(show = WordGroup.Known.name)) }.padding(horizontal = Spacing.s)
                    Column(opens.semantics(mergeDescendants = true) { heading() }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            Text(grouped(o.wordsKnown), style = MaterialTheme.typography.displaySmall)
                            if (o.wordsKnown > 0) Chevron()
                        }
                        Text(pluralStringResource(Res.plurals.progress_words_known, o.wordsKnown), style = MaterialTheme.typography.titleMedium)
                    }
                },
                note = {
                    val lines = listOf(marked to Res.plurals.progress_marked, smallWords to Res.plurals.progress_small_words).filter { it.first > 0 }
                    if (lines.isNotEmpty()) Column {
                        for ((counted, line) in lines) Text(fr(pluralStringResource(line, counted, grouped(counted))), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            ) {
                if (o.learnedLately > 0) {
                    Text(stringResource(Res.string.progress_lately, grouped(o.learnedLately)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                if (learning > 0) {
                    Text(stringResource(Res.string.progress_learning, grouped(learning)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.padding(top = Spacing.s)) {
                underWay.forEach { level(it) { growth.value } }
                if (underWay.any { it.learning + it.unsure > 0 }) BarKey()
            }
            if (next != null) StepUpLine(startLevel, next, finished.filter { Level.valueOf(it.level) in startLevel..<next }, onMoveUp, onStay)
            if (done.isNotEmpty()) {
                TextLink(pluralStringResource(Res.plurals.progress_levels_done, done.size, inWords(done.map { it.level })), showDone) { showDone = !showDone }
                Unfold(showDone) {
                    Column(Modifier.padding(bottom = Spacing.s)) {
                        done.forEach { level(it) { 1f } }
                    }
                }
            }
            TextLink(stringResource(Res.string.progress_rule), showRule) { showRule = !showRule }
            Unfold(showRule) {
                Column(Modifier.padding(bottom = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    listOfNotNull(
                        Res.string.progress_rule_answers,
                        Res.string.progress_rule_mark,
                        // Nobody who started after the small words had cards needs to hear of it.
                        Res.string.progress_rule_small_words.takeIf { smallWords > 0 },
                        Res.string.progress_rule_forgotten,
                        Res.string.progress_rule_not_yet,
                    ).forEach {
                        Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Says that the words of the levels in [finished], from the learner's own [level] on, are finished or nearly, with the way up to [next] beside it. */
@Composable
private fun StepUpLine(level: Level, next: Level, finished: List<LevelProgress>, onMoveUp: (Level) -> Unit, onStay: (Level) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    EndOrUnder(
        end = { TextButton(onClick = { asking = true }, shapes = pressShapes()) { Text(stringResource(Res.string.offer_level_move, next.name)) } },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        reach = Spacing.l,
    ) {
        val title = if (finished.all { it.known == it.total }) Res.plurals.level_finished_title else Res.plurals.level_finished_most
        Text(pluralStringResource(title, finished.size, inWords(finished.map { it.level })), style = MaterialTheme.typography.bodyMedium)
    }
    if (asking) MoveUpDialog(level, next, onMoveUp = { onMoveUp(next) }, onStay = { onStay(next) }, onClose = { asking = false })
}

/**
 * [side] at the right of [main], its lines ending together, or under it from the left where there is
 * no room for both. [note] is about [main], so it comes before a [side] that stands under it.
 */
@Composable
internal fun Beside(main: @Composable () -> Unit, note: @Composable () -> Unit = {}, side: @Composable () -> Unit) = Layout(listOf(main, note, side), Modifier.fillMaxWidth()) { (mains, notes, sides), constraints ->
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val first = mains.map { it.measure(loose) }
    val about = notes.map { it.measure(loose) }
    val rest = sides.map { it.measure(loose) }
    val height = first.sumOf { it.height }
    val said = about.sumOf { it.height }
    val under = rest.sumOf { it.height }
    val fits = first.maxOf { it.width } + (rest.maxOfOrNull { it.width } ?: 0) + 16.dp.roundToPx() <= constraints.maxWidth
    val gap = if (rest.isEmpty()) 0 else Spacing.xs.roundToPx()
    layout(constraints.maxWidth, said + if (fits) maxOf(height, under) else height + gap + under) {
        first.forEach { it.placeRelative(0, if (fits) (under - height).coerceAtLeast(0) / 2 else 0) }
        var below = if (fits) maxOf(height, under) else height
        about.forEach {
            it.placeRelative(0, below)
            below += it.height
        }
        var y = if (fits) (height - under).coerceAtLeast(0) / 2 else below + gap
        rest.forEach {
            it.placeRelative(if (fits) constraints.maxWidth - it.width else 0, y)
            y += it.height
        }
    }
}

/** A link in the main colour that opens and folds what is under it. */
@Composable
private fun TextLink(text: String, open: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraSmall,
        contentPadding = PaddingValues(vertical = Spacing.s),
        modifier = Modifier.heightIn(min = 48.dp).unfolds(open, onClick),
    ) {
        Text(text, textAlign = TextAlign.Start)
    }
}

/**
 * A level's share as a bar: what is done in the main colour, then what is [learning] in a paler one, so
 * words that are on their way show too. The numbers take [room], the same on every line, so the bars
 * are as long as each other. With large text, which would leave a bar only a few dp, it goes under them.
 * [grown] is how far the bars have grown as the page opens.
 */
@Composable
internal fun LevelRow(level: String, done: Int, learning: Int, total: Int, room: Dp, onOpen: (() -> Unit)? = null, grown: () -> Float) {
    val fill = MaterialTheme.colorScheme.primary
    val pale = paleFill()
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val share = stringResource(Res.string.progress_share, grouped(done), grouped(total))
    val spoken = "$level, $share" + if (learning > 0) ", " + stringResource(Res.string.progress_learning, grouped(learning)) else ""
    val bar = @Composable { modifier: Modifier ->
        Canvas(modifier.height(8.dp).clip(CircleShape)) {
            drawRect(track)
            if (total == 0) return@Canvas
            // Even one word shows, as wide as the bar is high.
            fun width(n: Int) = if (n == 0) 0f else (size.width * n / total * grown()).coerceAtLeast(size.height).coerceAtMost(size.width)
            // Next to a bar that short, the paler part still has to show.
            if (learning > 0) drawRect(pale, size = Size(maxOf(width(done + learning), width(done) + size.height / 2), size.height))
            drawRoundRect(fill, size = Size(width(done), size.height), cornerRadius = CornerRadius(size.height / 2))
        }
    }
    val large = largeText()
    Row(
        if (onOpen == null) {
            Modifier.fillMaxWidth().readAs(spoken)
        } else {
            Modifier.fillMaxWidth().bleed(Spacing.s).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen).padding(horizontal = Spacing.s).heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.readAs(spoken)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        val name = @Composable { modifier: Modifier -> Text(level, style = MaterialTheme.typography.labelLarge, modifier = modifier) }
        val numbers = @Composable { modifier: Modifier ->
            Text(share, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = modifier)
        }
        if (large) {
            Column(Modifier.weight(1f).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                EndOrUnder(end = { numbers(Modifier) }) { name(Modifier) }
                bar(Modifier.fillMaxWidth())
            }
        } else {
            name(Modifier.widthIn(min = 28.dp))
            bar(Modifier.weight(1f))
            numbers(Modifier.width(room))
        }
        if (onOpen != null) Chevron()
    }
}

/** What the widest of [shares], each a number done out of a total, takes at the end of a [LevelRow]. */
@Composable
internal fun shareRoom(shares: List<Pair<Int, Int>>): Dp {
    val texts = shares.map { (done, total) -> stringResource(Res.string.progress_share, grouped(done), grouped(total)) }
    // The measure is rounded, so a dp more keeps the widest on its line.
    return (labelWidths(texts, MaterialTheme.typography.bodyMedium).maxOrNull() ?: 0.dp).coerceAtLeast(87.dp) + 1.dp
}

@Composable
private fun paleFill(): Color = MaterialTheme.colorScheme.primary.copy(alpha = if (LocalHighContrast.current) 0.55f else 0.35f)

/** What the two parts of the bars stand for. The bars say it themselves to a screen reader. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarKey() = FlowRow(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
    listOf(MaterialTheme.colorScheme.primary to Res.string.progress_key_known, paleFill() to Res.string.progress_key_learning).forEach { (color, label) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spacer(Modifier.size(10.dp).background(color, CircleShape))
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The words forgotten most this month, each opening its page, and a round of free practice with them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlippingPanel(words: List<Entry>, settings: Settings, onOpen: (String) -> Unit, onPractise: () -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.browse_slipping), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(stringResource(Res.string.progress_slipping_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ChipRows {
                words.forEach { word ->
                    val term = fr(word.listedFor(settings))
                    // Forgotten often, so studied already: nothing to add, but it can be set aside.
                    WordMenu(word = { WordMenuState(word.id, term, canAdd = false, flag = Flag.None) }, onOpen = { onOpen(word.id) }) {
                        AssistChip(onClick = { onOpen(word.id) }, modifier = Modifier.chipHeight(ExampleStyle.lineHeight, over = 4.dp), label = { Text(saidInFrench(term), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(vertical = 4.dp)) })
                    }
                }
            }
            FilledTonalButton(onClick = onPractise, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(pluralStringResource(Res.plurals.progress_practise, words.size, words.size), textAlign = TextAlign.Center)
            }
        }
    }
}

/** This week's days and the streak of the daily goal, for a learner who has turned the routine off. */
@Composable
internal fun WeekPanel(o: Overview, modifier: Modifier = Modifier) {
    val today = o.daily.lastOrNull()?.first ?: return
    val reviews = remember(o.daily) { o.daily.toMap() }
    val first = remember(o.calendar) { o.firstStudied() }
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Beside(
                main = { Text(stringResource(Res.string.progress_week), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) },
            ) {
                StreakLine(streakText(o.streak))
            }
            WeekRow(today) { day, weekday ->
                val name = if (day == today) stringResource(Res.string.routine_day_today, weekday) else weekday
                when {
                    day in o.goalDays -> WeekDay(DayMark.Done, "$name, " + stringResource(Res.string.stats_calendar_goal_met))
                    (reviews[day] ?: 0) > 0 -> WeekDay(DayMark.Started, "$name, " + stringResource(Res.string.stats_calendar_studied))
                    first != null && day in first..<today -> WeekDay(DayMark.Missed, "$name, " + pluralStringResource(Res.plurals.stats_chart_summary, 0, grouped(0)))
                    else -> WeekDay(DayMark.Open, name)
                }
            }
        }
    }
}

@Composable
private fun streakText(streak: Streak): String = when {
    streak.current > 0 && streak.current >= streak.best -> pluralStringResource(Res.plurals.progress_streak_best, streak.current, grouped(streak.current))
    streak.best > 0 -> pluralStringResource(Res.plurals.progress_streak, streak.current, grouped(streak.current), grouped(streak.best))
    else -> stringResource(Res.string.progress_streak_none)
}

/** How a day of the week stands: done, begun, still open, gone by with nothing done, or a day of rest. */
internal enum class DayMark { Done, Started, Open, Missed, Rest }

/** A day in a [WeekRow], and what a screen reader says for it. A day of rest can be [begun] too. */
internal class WeekDay(val mark: DayMark, val spoken: String, val begun: Boolean = mark == DayMark.Started)

/** The first day with reviews in the calendar. The days before it were never the learner's to miss. */
internal fun Overview.firstStudied(): LocalDate? = calendar.firstOrNull { (_, reviews) -> reviews > 0 }?.first

/**
 * The seven days of the week of [today], from the first day of the learner's week, each under its name
 * and without its date, which looked like a count of the day's reviews. [day] gets the date and the
 * day's name.
 */
@Composable
internal fun WeekRow(today: LocalDate, modifier: Modifier = Modifier, key: Boolean = true, day: @Composable (LocalDate, name: String) -> WeekDay) {
    val start = today.minus((today.dayOfWeek.isoDayNumber - weekStart().isoDayNumber + 7) % 7, DateTimeUnit.DAY)
    val dates = List(7) { start.plus(it, DateTimeUnit.DAY) }
    val names = dates.map { dayName(it.dayOfWeek, DayNameStyle.Short) }
    val measurer = rememberTextMeasurer()
    // Today's name is the bold one, and any day can be today.
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val widest = with(LocalDensity.current) { names.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Large text on a narrow phone has room for one letter only.
        val short = (maxOf(widest, DAY_CIRCLE) + Spacing.xs) * 7 <= maxWidth + Spacing.xs
        val days = dates.map { day(it, dayName(it.dayOfWeek, DayNameStyle.Full)) }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                dates.forEachIndexed { i, date ->
                    DayCircle(
                        name = if (short) names[i] else dayName(date.dayOfWeek, DayNameStyle.Narrow),
                        isToday = date == today,
                        day = days[i],
                        modifier = Modifier.width(if (short) maxOf(widest, DAY_CIRCLE) else DAY_CIRCLE),
                    )
                }
            }
            // The tint needs its word only where there is one. A tick says what it means.
            if (key && days.any { it.begun }) StudiedKey(Modifier.clearAndSetSemantics {})
        }
    }
}

private val DAY_CIRCLE = 36.dp

/**
 * A tick on a day that is done, a ringed tint on one begun, as in the calendar, a dash on one gone by, and a dot on a day of rest.
 * A day to come is a pale ring, and today a strong one.
 */
@Composable
private fun DayCircle(name: String, isToday: Boolean, day: WeekDay, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = modifier.clearAndSetSemantics { contentDescription = day.spoken },
    ) {
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else null,
            color = if (isToday) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
        val fill = when {
            day.mark == DayMark.Done -> scheme.primary
            day.begun -> scheme.primaryContainer
            else -> Color.Transparent
        }
        val ring = when {
            day.mark == DayMark.Done -> Modifier
            isToday -> Modifier.border(2.dp, scheme.primary, CircleShape)
            day.begun -> Modifier.border(STUDIED_RING, scheme.outline, CircleShape)
            day.mark == DayMark.Open || day.mark == DayMark.Missed -> Modifier.border(1.dp, scheme.outlineVariant, CircleShape)
            else -> Modifier
        }
        Box(Modifier.size(DAY_CIRCLE).background(fill, CircleShape).then(ring), contentAlignment = Alignment.Center) {
            when (day.mark) {
                DayMark.Done -> Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
                DayMark.Missed -> Spacer(Modifier.size(10.dp, 2.dp).background(scheme.onSurfaceVariant, CircleShape))
                DayMark.Rest -> Spacer(Modifier.size(6.dp).background(scheme.onSurfaceVariant, CircleShape))
                DayMark.Started, DayMark.Open -> Unit
            }
        }
    }
}
