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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.AfterBreak
import app.ouilearn.data.BackFromBreak
import app.ouilearn.data.FormDraft
import app.ouilearn.data.FormKind
import app.ouilearn.data.LastActivity
import app.ouilearn.data.Offer
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.StudyDay
import app.ouilearn.data.routineKind
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.GenderDrillRoute
import app.ouilearn.ui.LessonRoute
import app.ouilearn.ui.OwnTextRoute
import app.ouilearn.ui.PhraseRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.RoutineGetRoute
import app.ouilearn.ui.SmallWordsDrillRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.WhichTenseDrillRoute
import app.ouilearn.ui.WordListRoute
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.Offers
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PausedCardsDialog
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.labelWidths
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sharedLabelSize
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.reading.label
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.draft_waiting
import app.ouilearn.ui.res.edit_new_title
import app.ouilearn.ui.res.edit_title
import app.ouilearn.ui.res.gender_mode_round
import app.ouilearn.ui.res.interval_spoken_minutes
import app.ouilearn.ui.res.list_title
import app.ouilearn.ui.res.offer_known_body
import app.ouilearn.ui.res.offer_known_keep
import app.ouilearn.ui.res.offer_known_show
import app.ouilearn.ui.res.offer_known_title
import app.ouilearn.ui.res.offer_level_move
import app.ouilearn.ui.res.offer_level_title
import app.ouilearn.ui.res.offer_paused_leave
import app.ouilearn.ui.res.offer_paused_line
import app.ouilearn.ui.res.offer_paused_show
import app.ouilearn.ui.res.offer_paused_title
import app.ouilearn.ui.res.own_change
import app.ouilearn.ui.res.own_new
import app.ouilearn.ui.res.places_round
import app.ouilearn.ui.res.reading_form_press_one
import app.ouilearn.ui.res.reading_known
import app.ouilearn.ui.res.reading_known_why
import app.ouilearn.ui.res.routine_kind_new_words
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_topic
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_week_started
import app.ouilearn.ui.res.today_ask_back_line
import app.ouilearn.ui.res.today_ask_back_title
import app.ouilearn.ui.res.today_ask_back_yes
import app.ouilearn.ui.res.today_ask_new_line
import app.ouilearn.ui.res.today_ask_new_no
import app.ouilearn.ui.res.today_ask_new_title
import app.ouilearn.ui.res.today_ask_new_yes
import app.ouilearn.ui.res.today_ask_spread_line
import app.ouilearn.ui.res.today_ask_spread_no
import app.ouilearn.ui.res.today_ask_spread_title
import app.ouilearn.ui.res.today_ask_spread_yes
import app.ouilearn.ui.res.today_else
import app.ouilearn.ui.res.today_keep_lesson
import app.ouilearn.ui.res.today_keep_reading
import app.ouilearn.ui.res.today_lesson
import app.ouilearn.ui.res.today_level_form
import app.ouilearn.ui.res.today_next
import app.ouilearn.ui.res.today_not_yet
import app.ouilearn.ui.res.today_offer_level
import app.ouilearn.ui.res.today_offer_started
import app.ouilearn.ui.res.today_practice
import app.ouilearn.ui.res.today_practise
import app.ouilearn.ui.res.today_read
import app.ouilearn.ui.res.today_read_minutes
import app.ouilearn.ui.res.today_start_lesson
import app.ouilearn.ui.res.today_text
import app.ouilearn.ui.res.today_unfinished
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.res.which_tense_round
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.routine.amountText
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.whichtense.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One thing to do next, or to go on with. */
sealed interface Step {
    /** Something the app asks once: a higher level, marking easier words as known, or cards that an update paused. */
    data class Offered(val offer: Offer) : Step

    /** Whether new words should wait after a break, asked once of someone who studied before they could. */
    data object NewWait : Step

    /** Whether new words should come back after waiting two weeks, a [few] a day while [left] cards are still to review. */
    data class NewBack(val left: Int, val few: Int) : Step

    /** Whether to spread the [waiting] reviews after a long break as [plan] has it. The answer is kept with [from], the last answer before the break. */
    data class Spread(val plan: app.ouilearn.data.Spread, val waiting: Int, val from: Long) : Step

    /** A card, a text, a list, or a routine's message that was being written when the app closed. */
    data class ToDraft(val draft: FormDraft) : Step

    data class ToLesson(val lesson: Lesson, val unfinished: Boolean = false) : Step

    /**
     * [at] is where the learner stopped in a text they haven't finished. A [short] one is to get back into
     * French after a break. [known] is there when the words the learner knows are why it is this text.
     */
    data class ToText(val text: ReadingText, val at: ReadingPosition? = null, val short: Boolean = false, val known: KnownWords? = null) : Step

    /** [left] is how much of it the routine still asks for today. */
    data class ToDrill(val drill: Drill, val left: Int? = null) : Step

    /** A [step] of the routine that no drill stands for: common mistakes, situations, or the words of a [topic]. */
    data class ToActivity(val step: RoutineStep, val left: Int, val topic: Topic? = null) : Step

    /** A week of the routine that has [started], to be used once the learner says so. */
    data class NewWeek(val started: StartedWeek) : Step
}

/** A trainer, and what to ask in it: [tenses] in Conjugation, [words] in Small words, [groups] in Which tense?, or the cards [ids] first in a phrase trainer. */
data class Drill(val kind: RoutineKind, val tenses: Set<VerbTense> = emptySet(), val ids: Set<String> = emptySet(), val words: List<WordChoice> = emptyList(), val groups: List<TenseGroup> = emptyList()) {
    /** How the choice of this drill is kept for the day. */
    val activity: LastActivity
        get() = when (kind) {
            RoutineKind.Conjugation -> LastActivity(ActivityKind.Conjugation, Practice.tenseKey(tenses))
            RoutineKind.LeOuLa -> LastActivity(ActivityKind.Gender)
            RoutineKind.SmallWords -> LastActivity(ActivityKind.SmallWords, WordChoice.write(words))
            RoutineKind.WhichTense -> LastActivity(ActivityKind.WhichTense, TenseGroup.write(groups))
            else -> LastActivity(ActivityKind.Phrases, PhraseKind.entries.first { it.routineKind == kind }.name)
        }

    val tile: TodayTile?
        get() = when (kind) {
            RoutineKind.Conjugation -> TodayTile.Conjugation
            RoutineKind.LeOuLa -> TodayTile.Gender
            RoutineKind.SmallWords -> TodayTile.SmallWords
            RoutineKind.WhichTense -> TodayTile.WhichTense
            RoutineKind.Expressions -> TodayTile.Expressions
            RoutineKind.Constructions -> TodayTile.Constructions
            RoutineKind.LinkingWords -> TodayTile.LinkingWords
            else -> null
        }

    val route: Any
        get() = when (kind) {
            RoutineKind.Conjugation -> ConjugationRoute(Practice.tenseKey(tenses).ifEmpty { null })
            RoutineKind.LeOuLa -> GenderDrillRoute(infinite = false)
            RoutineKind.SmallWords -> SmallWordsDrillRoute(WordChoice.write(words).ifEmpty { null })
            RoutineKind.WhichTense -> WhichTenseDrillRoute(TenseGroup.write(groups).ifEmpty { null })
            else -> PhraseRoute(PhraseKind.entries.first { it.routineKind == kind }.name, Practice.idKey(ids).ifEmpty { null })
        }

    companion object {
        /** The first trainer that practises what a lesson teaches, or null when none does. */
        fun of(practice: Practice): Drill? = when {
            practice.verbTenses.isNotEmpty() -> Drill(RoutineKind.Conjugation, tenses = practice.verbTenses.toSet())
            practice.gender -> Drill(RoutineKind.LeOuLa)
            practice.wordChoices.isNotEmpty() -> Drill(RoutineKind.SmallWords, words = practice.wordChoices)
            practice.tenseGroups.isNotEmpty() -> Drill(RoutineKind.WhichTense, groups = practice.tenseGroups)
            else -> PhraseKind.entries.firstOrNull { practice.phrases(it).isNotEmpty() }?.let { Drill(it.routineKind, ids = practice.phrases(it).toSet()) }
        }
    }
}

/** What the routine asks for today: the steps [left], in its order, and the kinds of those that are [done]. */
data class DayPlan(val left: List<ItemStatus> = emptyList(), val done: Set<RoutineKind> = emptySet())

/**
 * What Today suggests: the [next] step, something to [resume] beside it on a wide window, and what
 * **Something else** offers instead of the next step. Beside the next step, a step of the routine for any lesson
 * or text, or for Le or la, leads to the one in [fitting], by its kind, so that both open the same thing. [more] is
 * all there is to suggest, the best first, for [toFill].
 */
data class TodaySteps(val next: Step?, val resume: Step?, val others: List<Step>, val fitting: Map<RoutineKind, Step> = emptyMap(), val more: List<Step> = emptyList())

/**
 * What a phone with room left suggests under its [tiles]: a lesson before a text, and a text before practice, but nothing
 * of a kind the page has already. That is what [beside] is, the step in **Next for you** if that shows, what the routine
 * [asks] for today, done or not, and what the tiles open, with [text] on the one for a short text.
 */
internal fun TodaySteps.toFill(beside: Step?, tiles: List<TodayTile>, asks: Set<RoutineKind>, text: ReadingText?): Step? = more.firstOrNull { step ->
    when (step) {
        is Step.ToLesson -> beside !is Step.ToLesson && asks.none(LESSON_STEPS::contains)
        is Step.ToText -> beside !is Step.ToText && asks.none(TEXT_STEPS::contains) && if (step.leftOpen) step.text.id != text?.id else TodayTile.ShortText !in tiles
        is Step.ToDrill -> step.key != beside?.key && step.drill.kind !in asks && step.drill.tile !in tiles
        else -> false
    }
}

/** What a step of the routine opens, if it is one of the exercises under **Practice** in Learn. */
internal fun practiceStep(status: ItemStatus): Step? {
    val step = status.item.step
    return when (step.kind) {
        RoutineKind.Conjugation -> Step.ToDrill(Drill(step.kind, tenses = Practice.tensesOf(step.of)), status.left)
        RoutineKind.SmallWords -> Step.ToDrill(Drill(step.kind, words = WordChoice.parse(step.of)), status.left)
        RoutineKind.WhichTense -> Step.ToDrill(Drill(step.kind, groups = TenseGroup.parse(step.of)), status.left)
        RoutineKind.LeOuLa, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords -> Step.ToDrill(Drill(step.kind), status.left)
        RoutineKind.Mistakes, RoutineKind.Situations -> Step.ToActivity(step, status.left)
        else -> null
    }
}

/**
 * Picks the steps: the questions about the reviews and the new words after a break, then an offer, then
 * what was being written when the app closed, then what the learner chose today, then something
 * unfinished, then the first step left of the routine's [plan], then on the first day [back] a very short
 * text, then the lesson or the text that fits. A step for any lesson or text is for the one that fits.
 * After the routine's lesson of the day no other is suggested, and no other text after its text. A drill it
 * had today isn't either. Only once every drill is done does another text or lesson come round.
 * On a [wide] window what is unfinished stands under Continue, so it is not the next step as well.
 * Nothing done or read is ever unfinished, and nothing is named twice.
 */
fun todaySteps(ui: StepsUi, wide: Boolean, back: BackFromBreak? = null, plan: DayPlan = DayPlan()): TodaySteps {
    val lessons = ui.lessons
    val read = ui.totals.readingsDone
    val level = lessons.settings.startLevel
    val texts = (ui.texts + ui.ownTexts).associateBy { it.id }
    val unfinishedTexts = ui.unfinished.mapNotNull { id -> texts[id]?.takeIf { id !in read }?.let { Step.ToText(it, ui.positions[id]) } }
    val leftLesson = ui.leftLesson?.let { id -> lessons.lessons.firstOrNull { it.id == id && id !in lessons.done } }
    val unfinishedLesson = listOfNotNull(leftLesson?.let { Step.ToLesson(it, unfinished = true) })
    val unfinished = if (ui.textIsLater) unfinishedTexts + unfinishedLesson else unfinishedLesson + unfinishedTexts

    val fitting = Lessons.suggest(lessons.lessons, level, lessons.done, lessons::startedShare, limit = 2)
    val nextLesson = NextStep.lesson(lessons.lessons, level, lessons.done, lessons::startedShare)
    val started = unfinishedTexts.mapTo(HashSet()) { it.text.id }
    // Once every short text is read they come round again, but not the one just finished.
    val studyDay = StudyDay(lessons.settings.dayStartHour)
    val later = ui.textsForLater
    val daily = ReadingLibrary.daily(ui.texts, level, read)
        .filter { it.id !in started && it.id !in later && ui.totals.readingDates[it.id]?.let(studyDay::dayNumber) != ui.day }
    val done = lessons.done.size + read.size
    // The first texts of all are the ones the library starts with.
    val first = if (NextStep.beginning(level, done)) daily.take(FIRST_TEXTS) else daily
    // A beginner gets the one they know most of, which is also the one Reading starts with.
    val mostKnown = ReadingLibrary.mostKnown(daily, level, read, lessons.settings.region, ui.known)
    fun text(after: Int = 0): Step.ToText? =
        if (mostKnown.isNotEmpty()) mostKnown.getOrNull(after)?.let { Step.ToText(it, known = ui.known[it.id]) }
        else first.getOrNull((ui.day + after).mod(first.size.coerceAtLeast(1)))?.let { Step.ToText(it) }
    val drill = NextStep.practice(lessons.lessons, ui.finished)?.let { Drill.of(it.practice) } ?: Drill(RoutineKind.LeOuLa)

    val byTurns = listOfNotNull(nextLesson?.let { Step.ToLesson(it) }, text())
        .let { if (NextStep.textDay(level, ui.day, done)) it.asReversed() else it }
        .filterNot { it is Step.ToLesson && plan.done.any(LESSON_STEPS::contains) || it is Step.ToText && plan.done.any(TEXT_STEPS::contains) }
    fun textStep(id: String?): Step.ToText? = texts[id]?.let { Step.ToText(it, ui.positions[id].takeIf { _ -> id in started }) }
    /** Once all of them are read they come round again. */
    fun culture(): Step.ToText? {
        val all = ui.texts.filter { it.culture != null && it.id !in later }
        val next = Culture.next(all, level, read, lessons.settings.region) ?: all.getOrNull(ui.day.mod(all.size.coerceAtLeast(1)))
        return next?.let { Step.ToText(it) }
    }
    fun planned(status: ItemStatus): Step? {
        val step = status.item.step
        return when (step.kind) {
            RoutineKind.Lessons -> unfinishedLesson.firstOrNull() ?: nextLesson?.let { Step.ToLesson(it) }
            RoutineKind.Readings -> unfinishedTexts.firstOrNull() ?: text()
            RoutineKind.Culture -> unfinishedTexts.firstOrNull { it.text.culture != null } ?: culture()
            RoutineKind.NamedLesson -> lessons.lessons.firstOrNull { it.id == step.of }?.let { Step.ToLesson(it) }
            RoutineKind.NamedText -> textStep(step.of)
            RoutineKind.Topic -> ui.topics.firstOrNull { it.id == step.of }?.let { Step.ToActivity(step, status.left, it) }
            else -> practiceStep(status)
        }
    }
    val short = mostKnown.ifEmpty { daily }.takeIf { back?.firstDay == true && plan.done.none(TEXT_STEPS::contains) }.orEmpty()
        .filter { it.level == level && it.minutes <= SHORT_MINUTES && it.id !in read }
        .let { texts -> if (mostKnown.isNotEmpty()) texts.firstOrNull() else texts.getOrNull(ui.day.mod(texts.size.coerceAtLeast(1))) }
    val ofRoutine = plan.left.firstNotNullOfOrNull(::planned)
    val undone = (listOf(drill, otherDrill(drill)) + PhraseKind.entries.map { Drill(it.routineKind) }).filter { it.kind !in plan.done }
    val suggestion = ofRoutine ?: short?.let { Step.ToText(it, short = true) } ?: byTurns.firstOrNull()
        ?: undone.firstOrNull()?.let { Step.ToDrill(it) } ?: text() ?: nextLesson?.let { Step.ToLesson(it) } ?: Step.ToDrill(drill)

    val chosen = ui.chosen?.let { choice ->
        when (choice.kind) {
            ActivityKind.Lesson -> lessons.lessons.firstOrNull { it.id == choice.targetId && it.id !in lessons.done }?.let { Step.ToLesson(it) }
            ActivityKind.Reading -> texts[choice.targetId]?.takeIf { it.id !in read || it in daily }?.let { textStep(it.id) }
            ActivityKind.Conjugation -> Step.ToDrill(Drill(RoutineKind.Conjugation, tenses = Practice.tensesOf(choice.targetId)))
            ActivityKind.Gender -> Step.ToDrill(Drill(RoutineKind.LeOuLa))
            ActivityKind.SmallWords -> Step.ToDrill(Drill(RoutineKind.SmallWords, words = WordChoice.parse(choice.targetId)))
            ActivityKind.WhichTense -> Step.ToDrill(Drill(RoutineKind.WhichTense, groups = TenseGroup.parse(choice.targetId)))
            ActivityKind.Phrases -> PhraseKind.entries.firstOrNull { it.name == choice.targetId }
                ?.let { kind -> Step.ToDrill(drill.takeIf { it.kind == kind.routineKind } ?: Drill(kind.routineKind)) }
            else -> null
        }
    }

    val asked = when {
        back?.askSpread != null -> Step.Spread(back.askSpread!!, back.left, back.from)
        back?.askNewWait == true -> Step.NewWait
        back?.askNewBack == true -> Step.NewBack(back.left, lessons.settings.let { AfterBreak.few(it.newPerDay, it.dailyGoal) })
        else -> null
    }
    val draft = ui.draft?.let { Step.ToDraft(it) }
    val next = asked ?: ui.offer?.let { Step.Offered(it) } ?: draft.takeIf { !wide } ?: chosen?.takeIf { it.key != ofRoutine?.key } ?: unfinished.firstOrNull().takeIf { !wide } ?: suggestion
    val resume = (listOfNotNull(draft) + unfinished).firstOrNull { it.key != next.key }.takeIf { wide }
    // Picking something else can be taken back.
    val again = ofRoutine?.takeIf { it.key != next.key && it.key != resume?.key }
    val shown = setOf(next.key, resume?.key, again?.key)
    // What is unfinished comes first here too, so picking something else on a phone doesn't lose it for the day.
    val others = listOfNotNull(
        again,
        (unfinishedLesson + fitting.map { Step.ToLesson(it) }).firstOrNull { it.key !in shown },
        (unfinishedTexts + listOfNotNull(text(), text(after = 1))).firstOrNull { it.key !in shown },
        (undone + drill + otherDrill(drill)).map { Step.ToDrill(it) }.firstOrNull { it.key !in shown },
    )
    // The lesson that fits may be the one left halfway, which it says wherever it shows.
    val named = if (next is Step.ToLesson && next.lesson.id == leftLesson?.id) next.copy(unfinished = true) else next
    val anyOne = plan.left.filter { it.item.kind in setOf(RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Culture, RoutineKind.LeOuLa) }.mapNotNull { status ->
        val same = when (status.item.kind) {
            RoutineKind.Lessons -> named is Step.ToLesson
            RoutineKind.Readings -> named is Step.ToText
            RoutineKind.Culture -> named is Step.ToText && named.text.culture != null
            else -> false
        }
        (named.takeIf { same } ?: planned(status))?.let { status.item.kind to it }
    }
    val more = unfinished + listOfNotNull(nextLesson?.let { Step.ToLesson(it) }, text().takeUnless { NextStep.beginning(level, done) }) + undone.map { Step.ToDrill(it) }
    return TodaySteps(named, resume, others, anyOne.toMap(), more)
}

/**
 * This with the week of the routine that has [started] as the next step, in the place of what the week before it still
 * asks for, which **Something else** has then. A question the app asks goes before it, and so does what the learner [chose] today.
 */
internal fun TodaySteps.offering(started: StartedWeek?, chose: Boolean): TodaySteps =
    if (started == null || chose || next?.activity == null) this else copy(next = Step.NewWeek(started), others = listOf(next) + others)

/** Whether something the app asks, or a [draft] on a narrow window, goes before all else. Unlike the steps themselves, this is known at once. */
internal fun asksFirst(back: BackFromBreak?, offer: Offer?, draft: FormDraft?, wide: Boolean): Boolean =
    back?.askSpread != null || back?.askNewWait == true || back?.askNewBack == true || offer != null || draft != null && !wide

private val LESSON_STEPS = setOf(RoutineKind.Lessons, RoutineKind.NamedLesson)
private val TEXT_STEPS = setOf(RoutineKind.Readings, RoutineKind.Culture, RoutineKind.NamedText)

/** The longest a text to get back into French takes. */
private const val SHORT_MINUTES = 2

/** How many texts take turns for someone who has barely begun. */
private const val FIRST_TEXTS = 3

private fun otherDrill(drill: Drill): Drill =
    if (drill.kind == RoutineKind.LeOuLa) Drill(RoutineKind.Conjugation) else Drill(RoutineKind.LeOuLa)

/** The same for two steps that lead to the same place. */
private val Step.key: Any
    get() = when (this) {
        is Step.Offered -> offer.key
        Step.NewWait, is Step.NewBack -> "new words"
        is Step.Spread -> "spread"
        is Step.ToDraft -> "draft"
        is Step.ToLesson -> "lesson ${lesson.id}"
        is Step.ToText -> "text ${text.id}"
        is Step.ToDrill -> "drill ${drill.kind}"
        is Step.ToActivity -> "step $step"
        is Step.NewWeek -> "week"
    }

/** How the choice of this step is kept for the day, or null for one that isn't the learner's to choose there. */
internal val Step.activity: LastActivity?
    get() = when (this) {
        is Step.Offered, Step.NewWait, is Step.NewBack, is Step.Spread, is Step.ToDraft, is Step.NewWeek -> null
        is Step.ToLesson -> LastActivity(ActivityKind.Lesson, lesson.id)
        is Step.ToText -> LastActivity(ActivityKind.Reading, text.id)
        is Step.ToDrill -> drill.activity
        is Step.ToActivity -> when (step.kind) {
            RoutineKind.Mistakes -> LastActivity(ActivityKind.Mistake)
            RoutineKind.Topic -> LastActivity(ActivityKind.Topic, step.of)
            else -> LastActivity(ActivityKind.Situation)
        }
    }

internal val Step.route: Any?
    get() = when (this) {
        is Step.Offered, Step.NewWait, is Step.NewBack, is Step.Spread, is Step.NewWeek -> null
        is Step.ToDraft -> when (draft.kind) {
            FormKind.Card -> EditRoute(draft.of)
            FormKind.Text -> OwnTextRoute(draft.of)
            FormKind.List -> WordListRoute()
            FormKind.Routine -> RoutineGetRoute()
        }
        is Step.ToLesson -> LessonRoute(lesson.id)
        is Step.ToText -> ReadingRoute(text.id)
        is Step.ToDrill -> drill.route
        is Step.ToActivity -> topic?.let { StudyRoute(it.id) } ?: step.kind.activity.place
    }

/** The learner has begun it and not come to its end. */
internal val Step.leftOpen: Boolean
    get() = this is Step.ToDraft || this is Step.ToLesson && unfinished || this is Step.ToText && at != null

/** What the panel of [step] is called: **Next for you**, or **Not finished yet** in its place. */
@Composable
internal fun stepLabel(step: Step): String = stringResource(if (step.leftOpen) Res.string.today_unfinished else Res.string.today_next)

/** A step in words: a small line that says what it is ([meta]), its [title], a [line] about it, and [why] it is this one. */
private class StepText(val icon: ImageVector, val meta: String, val title: String, val line: String?, val why: String? = null)

/** What [step] is, where the label of the panel doesn't say whether it was left unfinished. */
@Composable
private fun metaAlone(step: Step, text: StepText): String =
    if (step.leftOpen) listOf(stringResource(Res.string.today_unfinished), text.meta).joinToString(" · ") else text.meta

@Composable
private fun stepText(step: Step, ui: StepsUi, brief: Boolean = false, short: Boolean = false): StepText {
    val french = frenchUi()
    return when (step) {
        Step.NewWait -> {
            val goal = ui.lessons.settings.dailyGoal
            StepText(Icons.Outlined.School, "", stringResource(Res.string.today_ask_new_title), pluralStringResource(Res.plurals.today_ask_new_line, goal, grouped(goal)))
        }
        is Step.Spread -> StepText(
            Icons.Outlined.School,
            "",
            stringResource(Res.string.today_ask_spread_title),
            pluralStringResource(Res.plurals.today_ask_spread_line, step.plan.days, step.plan.days, grouped(step.waiting), grouped(step.plan.perDay)),
        )
        is Step.NewBack -> StepText(
            Icons.Outlined.School,
            stringResource(Res.string.routine_kind_new_words),
            stringResource(Res.string.today_ask_back_title),
            pluralStringResource(Res.plurals.today_ask_back_line, step.left, grouped(step.left), grouped(step.few)),
        )
        is Step.Offered -> when (val offer = step.offer) {
            is Offer.HigherLevel -> StepText(
                Icons.Outlined.School,
                stringResource(Res.string.today_offer_started, offer.next.from.name),
                stringResource(Res.string.offer_level_title, offer.next.to.name),
                stringResource(Res.string.today_offer_level, offer.next.to.name, offer.next.from.name),
            )
            is Offer.KnownWords -> StepText(
                Icons.Outlined.School,
                "",
                stringResource(Res.string.offer_known_title, offer.known.level.name),
                stringResource(Res.string.offer_known_body),
            )
            is Offer.PausedCards -> StepText(
                Icons.Outlined.School,
                "",
                pluralStringResource(Res.plurals.offer_paused_title, offer.cards.size, grouped(offer.cards.size)),
                pluralStringResource(Res.plurals.offer_paused_line, offer.cards.size),
            )
        }
        is Step.ToDraft -> {
            val page = stringResource(step.draft.page)
            StepText(step.draft.icon, page.takeIf { step.draft.name.isNotEmpty() }.orEmpty(), step.draft.name.ifEmpty { page }, stringResource(Res.string.draft_waiting))
        }
        is Step.ToLesson -> {
            val lesson = step.lesson
            val point = ui.lessons.points.of(lesson.id)?.name(french)?.let { fr(it) }
            StepText(
                Icons.Outlined.School,
                listOfNotNull(
                    stringResource(Res.string.today_lesson),
                    lesson.level.name,
                    point.takeIf { !short },
                ).joinToString(" · "),
                fr(lesson.title(french)),
                fr(lesson.goal(french)).takeIf { !short },
            )
        }
        is Step.ToText -> {
            val text = step.text
            val own = text.own
            val form = if (own != null) own.level?.name else levelAndForm(text)
            // An everyday text is called a text by its form already.
            val kind = if (own == null && text.form == ReadingForm.Everyday) form?.replaceFirstChar { it.uppercase() } else listOfNotNull(stringResource(Res.string.today_text), form).joinToString(" · ")
            val minutes = readingTime(text, brief)
            // The title in English says most about a text. In a French app it is French already.
            val english = text.titleEn.takeIf { !french && it != text.title && it.isNotEmpty() }
            if (step.short) return StepText(
                Icons.Outlined.AutoStories,
                listOfNotNull(kind, pluralStringResource(Res.plurals.interval_spoken_minutes, text.minutes, text.minutes)).joinToString(" · "),
                fr(text.title),
                english,
            )
            StepText(
                Icons.Outlined.AutoStories,
                listOfNotNull(if (text.culture == null) kind else stringResource(Res.string.culture_title), text.level.name.takeIf { text.culture != null }, fr(text.author).takeIf { !short && step.at == null && text.kind != ReadingKind.Written }).joinToString(" · "),
                fr(text.title),
                listOfNotNull(english, minutes).joinToString(" · ").takeIf { !short },
                why = step.known?.let { if (short) knownWords(it) else knownWhy(it) },
            )
        }
        is Step.ToDrill -> {
            val activity = step.drill.kind.activity
            StepText(
                activity.icon ?: Icons.Outlined.School,
                stringResource(Res.string.today_practice),
                stringResource(activity.title),
                listOfNotNull(
                    // The routine asks for right answers, however many rounds they take.
                    drillLine(step.drill).takeIf { step.left == null || step.drill.tenses.isNotEmpty() || step.drill.words.isNotEmpty() || step.drill.groups.isNotEmpty() },
                    step.left?.let { amountText(step.drill.kind, it) },
                ).joinToString(" · ").ifEmpty { null },
            )
        }
        is Step.ToActivity -> {
            val activity = step.step.kind.activity
            StepText(
                activity.icon ?: Icons.Outlined.School,
                stringResource(if (step.topic == null) Res.string.today_practice else Res.string.routine_topic),
                step.topic?.let { fr(it.title(french)) } ?: stringResource(activity.title),
                amountText(step.step.kind, step.left),
            )
        }
        is Step.NewWeek -> StepText(
            Icons.Outlined.CalendarMonth,
            step.started.kept.course.name?.let { fr(it) }.orEmpty(),
            stringResource(Res.string.routine_week_started, step.started.week.number),
            step.started.week.about?.let { fr(it) },
        )
    }
}

/** What the page of this draft is called. */
private val FormDraft.page: StringResource
    get() = when (kind) {
        FormKind.Card -> if (of == null) Res.string.edit_new_title else Res.string.edit_title
        FormKind.Text -> if (of == null) Res.string.own_new else Res.string.own_change
        FormKind.List -> Res.string.list_title
        FormKind.Routine -> Res.string.routine_new
    }

private val FormDraft.icon: ImageVector
    get() = when (kind) {
        FormKind.Card -> Icons.Outlined.Style
        FormKind.Text -> Icons.Outlined.AutoStories
        FormKind.List -> Icons.Outlined.Checklist
        FormKind.Routine -> Icons.Outlined.EventRepeat
    }

/** What a drill asks, or null when its name says it all. */
@Composable
private fun drillLine(drill: Drill): String? = when {
    drill.tenses.isNotEmpty() -> drill.tenses.map { tenseLabel(it) }.joinToString(", ")
    drill.kind == RoutineKind.LeOuLa -> stringResource(Res.string.gender_mode_round)
    drill.words.isNotEmpty() -> drill.words.map { stringResource(it.group.title) }.joinToString(", ")
    drill.kind == RoutineKind.SmallWords -> stringResource(Res.string.places_round)
    drill.groups.isNotEmpty() -> drill.groups.map { stringResource(it.title) }.joinToString(", ")
    drill.kind == RoutineKind.WhichTense -> stringResource(Res.string.which_tense_round)
    else -> null
}

/** "A2 tale", or « conte A2 » in French. The filter's "Press and radio" names a group, so one such text has its own name. */
@Composable
internal fun levelAndForm(text: ReadingText): String {
    val form = if (text.form == ReadingForm.Press) Res.string.reading_form_press_one else text.form.label
    return stringResource(Res.string.today_level_form, text.level.name, stringResource(form).lowercase())
}

/** How much of a text **Next for you** shows. */
internal sealed interface Opening {
    /** As many lines as the height of the panel leaves room for. */
    data object Fill : Opening

    data class Lines(val count: Int) : Opening
}

/**
 * The next step in its panel. [headed] puts **Next for you** in its small line, on a wide window where
 * the panel stands beside the study panel with no heading of its own; it then spreads over the height
 * it is given, with its buttons at the foot. [opening] adds the first lines of a text.
 * [short] puts it there too, on a phone, where it fits, and leaves out what the page has no height for.
 * [tight] is for a phone with no height to spare. The panel is [width] wide inside.
 */
@Composable
internal fun NextPanel(
    step: Step,
    ui: StepsUi,
    others: List<Step>,
    offers: Offers,
    headed: Boolean,
    onOpen: (Any) -> Unit,
    onKnownWords: (level: String) -> Unit,
    onChoose: (Step) -> Unit,
    onDiscard: (FormDraft) -> Unit,
    onUseWeek: (StartedWeek) -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = Spacing.l,
    narrow: Boolean = false,
    opening: Opening? = null,
    short: Boolean = false,
    tight: Boolean = false,
    width: Dp = 0.dp,
) {
    val large = largeText()
    val text = stepText(step, ui, brief = narrow || large, short = short)
    // With no height for a line of its own, why it is this step says more than what kind of text it is.
    val about = text.why?.takeIf { tight } ?: text.meta
    val named = listOfNotNull(stepLabel(step).takeIf { headed || short }, about.ifEmpty { null }).joinToString(" · ")
    val small = MaterialTheme.typography.bodySmall
    // Where one line has to do and it is too long, what the step is says more than the panel's name.
    val meta = if (short && !large && about.isNotEmpty() && !labelsFit(listOf(named), width, small, small.fontSize)) about else named
    Panel(modifier.fillMaxWidth()) {
        // In a scrolling page a weight would leave no height at all, so only the panel beside another spreads.
        val spread = if (headed) Modifier.weight(1f) else Modifier
        Column(spread.padding(horizontal = inset, vertical = if (short) 0.dp else inset)) {
            if (short) Gap(Spacing.m, Spacing.m, SHORT_INSET)
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    style = small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (short && !large) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
                if (short) Gap(Spacing.xs, Spacing.xs, Spacing.s) else Spacer(Modifier.height(Spacing.s))
            }
            // Where every line counts, a name a little too long for one is set a little smaller.
            val usual = MaterialTheme.typography.titleLarge
            val smallest = usual.fontSize * SMALLER_TITLE
            val size = if (tight && labelsFit(listOf(text.title), width, usual, smallest)) sharedLabelSize(listOf(text.title), width, usual, smallest) else usual.fontSize
            Text(text.title, style = usual.copy(fontSize = size), modifier = Modifier.semantics { heading() })
            text.line?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            text.why?.takeIf { !tight }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            val reading = step as? Step.ToText
            if (reading != null && opening is Opening.Lines) {
                BoxWithConstraints(Modifier.padding(top = Spacing.m)) {
                    Quote(wholeWords(quoteFrom(reading.text, opening.count, at = reading.at), opening.count, maxWidth), opening.count)
                }
            }
            if (headed && reading != null && opening == Opening.Fill) {
                BoxWithConstraints(Modifier.weight(1f).noHeightOfItsOwn().padding(top = Spacing.m)) {
                    val lines = with(LocalDensity.current) { (maxHeight / ExampleStyle.lineHeight.toDp()).toInt() }
                    if (lines > 0) Quote(wholeWords(quoteFrom(reading.text, lines, whole = lines > 1, at = reading.at), lines, maxWidth), lines)
                }
            } else if (headed) Spacer(Modifier.weight(1f))
            if (short) Gap(Spacing.s, Spacing.s, Spacing.l) else Spacer(Modifier.height(Spacing.m))
            val offer = (step as? Step.Offered)?.offer
            val asks = offer != null || step == Step.NewWait || step is Step.NewBack || step is Step.Spread
            val labels = when (step) {
                is Step.Offered -> when (val made = step.offer) {
                    is Offer.HigherLevel -> listOf(stringResource(Res.string.offer_level_move, made.next.to.name))
                    is Offer.KnownWords -> listOf(stringResource(Res.string.offer_known_show))
                    is Offer.PausedCards -> listOf(pluralStringResource(Res.plurals.offer_paused_show, made.cards.size))
                }
                Step.NewWait -> listOf(stringResource(Res.string.today_ask_new_yes))
                is Step.NewBack -> listOf(stringResource(Res.string.today_ask_back_yes))
                is Step.Spread -> listOf(stringResource(Res.string.today_ask_spread_yes))
                is Step.ToDraft -> listOf(stringResource(Res.string.action_continue))
                is Step.ToLesson ->
                    if (step.unfinished) listOf(stringResource(Res.string.today_keep_lesson), stringResource(Res.string.action_continue))
                    else listOf(stringResource(Res.string.today_start_lesson), stringResource(Res.string.trainer_start))
                is Step.ToText ->
                    if (step.at != null) listOf(stringResource(Res.string.today_keep_reading), stringResource(Res.string.action_continue))
                    else listOf(stringResource(Res.string.today_read))
                is Step.ToDrill, is Step.ToActivity -> listOf(stringResource(Res.string.today_practise))
                is Step.NewWeek -> listOf(stringResource(Res.string.routine_use_week, step.started.week.number))
            }
            val second = when {
                offer is Offer.KnownWords -> stringResource(Res.string.offer_known_keep)
                offer is Offer.PausedCards -> pluralStringResource(Res.plurals.offer_paused_leave, offer.cards.size)
                step == Step.NewWait -> stringResource(Res.string.today_ask_new_no)
                step is Step.Spread -> stringResource(Res.string.today_ask_spread_no)
                asks -> stringResource(Res.string.today_not_yet)
                step is Step.ToDraft -> stringResource(Res.string.action_discard)
                others.isNotEmpty() -> stringResource(Res.string.today_else)
                else -> null
            }
            var showing by rememberSaveable(offer?.key) { mutableStateOf(false) }
            if (showing && offer is Offer.PausedCards) PausedCardsDialog(offer, offers) { showing = false }
            val look = buttonsLook(labels, second, width, narrow)
            PanelButtons(spacing = look.gap) {
                StepButton(look.label, look.side) {
                    when (offer) {
                        is Offer.HigherLevel -> offers.moveUp(offer.next)
                        is Offer.KnownWords -> onKnownWords(offer.known.level.name)
                        is Offer.PausedCards -> showing = true
                        null -> when (step) {
                            Step.NewWait -> offers.answerNewWait(true)
                            is Step.NewBack -> offers.answerNewBack(true)
                            is Step.Spread -> offers.answerSpread(step.from, step.plan.perDay)
                            is Step.NewWeek -> onUseWeek(step.started)
                            else -> step.route?.let(onOpen)
                        }
                    }
                }
                if (second != null && (asks || step is Step.ToDraft)) {
                    TextButton(
                        onClick = {
                            when {
                                step is Step.ToDraft -> onDiscard(step.draft)
                                offer != null -> offers.decline(offer)
                                step == Step.NewWait -> offers.answerNewWait(false)
                                step is Step.Spread -> offers.answerSpread(step.from, perDay = null)
                                else -> offers.answerNewBack(false)
                            }
                        },
                        shapes = pressShapes(),
                        contentPadding = PaddingValues(horizontal = look.secondSide, vertical = Spacing.s),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(second, textAlign = TextAlign.Center) }
                } else if (second != null) {
                    SomethingElse(second, others, ui, look.secondSide, onChoose)
                }
            }
            // Under the other button the second one has room of its own below its words.
            if (short && look.stacked) Gap(Spacing.xs, Spacing.xs, Spacing.s)
            else if (short) Gap(Spacing.m, Spacing.m, SHORT_INSET)
        }
    }
}

private const val SMALLER_TITLE = 0.8f

/** The most room over and under the words of the panel on a phone. */
private val SHORT_INSET = 18.dp

/** How the two buttons of the panel stand: the [label] of the first, the room at the sides of each, and the [gap] between them. */
private class ButtonsLook(val label: String, val side: Dp, val secondSide: Dp, val gap: Dp, val stacked: Boolean)

/**
 * The first of [labels] that leaves room for the [second] button on the same line, [width] wide, with a
 * little less room in and between the two where that helps, and always on a [narrow] phone. Where even
 * the shortest doesn't, the buttons go one under the other, each as wide as the panel.
 */
@Composable
private fun buttonsLook(labels: List<String>, second: String?, width: Dp, narrow: Boolean): ButtonsLook {
    val style = MaterialTheme.typography.labelLarge
    val firsts = labelWidths(labels, style)
    val other = second?.let { labelWidths(listOf(it), style).single() } ?: 0.dp
    val sides = listOfNotNull(Triple(Spacing.xl, Spacing.l, Spacing.s).takeIf { !narrow }, Triple(Spacing.l, Spacing.m, Spacing.xs))
    for ((i, label) in labels.withIndex()) for ((side, secondSide, gap) in sides) {
        // The measures are rounded, so each button gets a dp more.
        if (second == null || firsts[i] + side * 2 + gap + other + secondSide * 2 + 2.dp <= width) return ButtonsLook(label, side, secondSide, gap, stacked = false)
    }
    return ButtonsLook(labels.first(), Spacing.l, Spacing.l, Spacing.xs, stacked = true)
}

@Composable
private fun StepButton(label: String, side: Dp, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        border = panelOutline(),
        contentPadding = PaddingValues(horizontal = side, vertical = Spacing.s),
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(label, textAlign = TextAlign.Center) }
}

/** The button that offers a lesson, a text, and a drill in place of the step shown. */
@Composable
private fun SomethingElse(label: String, others: List<Step>, ui: StepsUi, side: Dp, onChoose: (Step) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(propagateMinConstraints = true) {
        TextButton(onClick = { open = true }, shapes = pressShapes(), contentPadding = PaddingValues(horizontal = side), modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            others.forEach { step ->
                val text = stepText(step, ui)
                DropdownMenuItem(
                    text = {
                        Column(Modifier.widthIn(max = 280.dp).padding(vertical = Spacing.s)) {
                            Text(text.title, style = MaterialTheme.typography.titleSmall)
                            Text(metaAlone(step, text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    leadingIcon = { Icon(text.icon, contentDescription = null) },
                    onClick = { open = false; onChoose(step) },
                )
            }
        }
    }
}

/** Something to go on with, in one panel that opens it: a text with the sentence where the learner stopped, or a lesson. */
@Composable
internal fun ResumePanel(step: Step, ui: StepsUi, onOpen: (Any) -> Unit, modifier: Modifier = Modifier) {
    val text = stepText(step, ui)
    val quote = (step as? Step.ToText)?.let { placeIn(it.text, it.at) }
    TextPanel(text.icon, text.title, metaAlone(step, text), quote, { step.route?.let(onOpen) }, modifier)
}

/** [step] on one line that opens it, as high as the routine's when that is on one. */
@Composable
internal fun StepRow(step: Step, ui: StepsUi, onOpen: (Any) -> Unit, modifier: Modifier = Modifier) {
    val text = stepText(step, ui, short = true)
    Panel({ step.route?.let(onOpen) }, modifier.fillMaxWidth()) {
        Row(
            Modifier.roomyHeight(StepRowHeight.least, StepRowHeight.usual, StepRowHeight.most).padding(horizontal = Spacing.l, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            CardIcon(text.icon)
            Column(Modifier.weight(1f)) {
                Text(text.title, style = MaterialTheme.typography.titleSmall, maxLines = if (largeText()) 4 else 2, overflow = TextOverflow.Ellipsis)
                Text(metaAlone(step, text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chevron()
        }
    }
}

/** How high a [StepRow] is, depending on the room the page has. */
internal object StepRowHeight {
    val least = 60.dp
    val usual = 68.dp
    val most = 76.dp
}

/** One very short text, for a first visit with a minute to spare: a line of it, or its first [lines] where there is room for more. */
@Composable
internal fun ShortTextPanel(text: ReadingText, onOpen: (Any) -> Unit, modifier: Modifier = Modifier, lines: Int = 0) {
    // In French the line starts with the kind of text, « Fable A1 ».
    val meta = "${levelAndForm(text).replaceFirstChar { it.uppercase() }} · ${readingTime(text, brief = largeText())}"
    TextPanel(Icons.Outlined.AutoStories, fr(text.title), meta, quoteFrom(text, lines), { onOpen(ReadingRoute(text.id)) }, modifier, maxOf(lines, QUOTE_LINES))
}

private const val QUOTE_LINES = 2

/** How many lines the whole of [text] takes in a [ShortTextPanel] of this [width]. */
@Composable
internal fun shortTextLines(text: ReadingText, width: Dp): Int {
    val quote = fr(quoteFrom(text, lines = 0, whole = true))
    val measurer = rememberTextMeasurer()
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val room = with(LocalDensity.current) { Constraints(maxWidth = (width - Spacing.l * 2 - Spacing.m).roundToPx().coerceAtLeast(0)) }
    return remember(quote, style, room, measurer) { measurer.measure(quote, style, constraints = room).lineCount }
}

@Composable
private fun knownWords(known: KnownWords): String = pluralStringResource(Res.plurals.reading_known, known.known, known.known)

/** How many of a text's words the learner knows, as the reason to read it next. */
@Composable
internal fun knownWhy(known: KnownWords): String = pluralStringResource(Res.plurals.reading_known_why, known.known, known.known)

/** « 2 minutes to read », or in [brief] « 2 minutes ». */
@Composable
private fun readingTime(text: ReadingText, brief: Boolean): String =
    pluralStringResource(if (brief) Res.plurals.interval_spoken_minutes else Res.plurals.today_read_minutes, text.minutes, text.minutes)

@Composable
private fun TextPanel(icon: ImageVector, title: String, meta: String, quote: String?, onClick: () -> Unit, modifier: Modifier, lines: Int = QUOTE_LINES) {
    val bar = MaterialTheme.colorScheme.primary
    Panel(onClick, modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = bar, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(Spacing.m))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(Spacing.s))
                Chevron()
            }
            if (quote != null) Quote(quote, lines)
        }
    }
}

/** French from a text, with a bar beside it. */
@Composable
private fun Quote(quote: String, lines: Int, modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.primary
    Text(
        saidInFrench(fr(quote)),
        style = ExampleStyle.copy(fontFamily = LocalCardFont.current),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.drawBehind { drawRect(bar, size = Size(2.dp.toPx(), size.height)) }.padding(start = Spacing.m),
    )
}

/**
 * The start of [text] where [lines] of it show: the [whole] of it to cut off, or one good line where there is
 * little room. A text left halfway starts [at] the paragraph where the learner stopped.
 */
internal fun quoteFrom(text: ReadingText, lines: Int, whole: Boolean = lines > QUOTE_LINES, at: ReadingPosition? = null): String = when {
    whole -> text.paragraphs.drop(paragraphOf(text, at)).joinToString("\n") { it.fr }
    at != null -> placeIn(text, at)
    else -> oneLine(text)
}

/** The part of [quote] that fits on [lines] in a [Quote] of this [width], ending on a whole word. The system cuts inside one. */
@Composable
private fun wholeWords(quote: String, lines: Int, width: Dp): String {
    val measurer = rememberTextMeasurer()
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val room = with(LocalDensity.current) { Constraints(maxWidth = (width - Spacing.m).roundToPx().coerceAtLeast(0)) }
    return remember(quote, lines, style, room, measurer) {
        fun layout(text: String) = measurer.measure(text, style, maxLines = lines, constraints = room)
        val all = layout(quote)
        if (!all.hasVisualOverflow) return@remember quote
        // The last line breaks after a whole word. Words go from there until the dots fit too.
        var end = all.getLineEnd(all.lineCount - 1, visibleEnd = true)
        while (end > 0) {
            val kept = quote.substring(0, end).trimEnd(' ', '\n', ',', ';', ':', '\u00a0')
            val cut = if (kept.lastOrNull() in SENTENCE_ENDS) kept else "$kept…"
            if (!layout(cut).hasVisualOverflow) return@remember cut
            end = quote.lastIndexOfAny(charArrayOf(' ', '\n'), end - 1)
        }
        quote
    }
}

private val SENTENCE_ENDS = listOf('.', '!', '?', '…')

/** Asks for no height, so the panel beside it decides how high the two are, and this takes what that leaves. */
internal fun Modifier.noHeightOfItsOwn(): Modifier = this then object : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = 0
}

/** Asks for no width, so that what stands with it decides where a line goes, and this is cut short in it. */
internal fun Modifier.noWidthOfItsOwn(): Modifier = this then object : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0
}

/** The texts the routine asks for on a later day, which are left for that day. */
private val StepsUi.textsForLater: Set<String>
    get() = lessons.settings.routinesInUse.flatMapTo(HashSet()) { routine -> routine.items.filter { it.kind == RoutineKind.NamedText && it.waits(day, routine.course != null) }.mapNotNull { it.of } }

/** The very short text of the first days: the one a beginner knows most of, or else one of the shortest they haven't started, another each day. */
internal fun shortText(texts: List<ReadingText>, ui: StepsUi, shown: Step?): ReadingText? {
    val taken = (shown as? Step.ToText)?.text?.id
    val later = ui.textsForLater
    val settings = ui.lessons.settings
    val left = ReadingLibrary.daily(texts, settings.startLevel, ui.totals.readingsDone).filter { it.id != taken && it.id !in ui.unfinished && it.id !in later }
    ReadingLibrary.mostKnown(left, settings.startLevel, ui.totals.readingsDone, settings.region, ui.known).firstOrNull()?.let { return it }
    return left.sortedBy { it.wordCount }.take(SHORTEST)
        .let { it.getOrNull(ui.day.mod(it.size.coerceAtLeast(1))) }
}

private const val SHORTEST = 6

/** A line to show from the start of [text]: the first sentence that fits on one and says more than a greeting. */
internal fun oneLine(text: ReadingText): String =
    text.paragraphs.take(2).flatMap { sentences(it.fr) }.firstOrNull { it.length in ONE_LINE && '\n' !in it } ?: firstSentences(text.paragraphs.first().fr)

private val ONE_LINE = 20..40

/** What the learner was reading: the start of the paragraph they stopped at. */
internal fun placeIn(text: ReadingText, at: ReadingPosition?): String = firstSentences(text.paragraphs[paragraphOf(text, at)].fr)

private fun paragraphOf(text: ReadingText, at: ReadingPosition?): Int {
    val page = text.pages.getOrNull(at?.page ?: 0) ?: text.pages.first()
    return page.firstParagraph + (at?.paragraph?.takeIf { it in page.paragraphs.indices } ?: 0)
}

private val SENTENCE_END = Regex("""[.!?…][\s\u00a0\u202f]*»?\s+""")

private fun sentences(paragraph: String): List<String> {
    val ends = listOf(0) + SENTENCE_END.findAll(paragraph).map { it.range.last + 1 } + paragraph.length
    return ends.zipWithNext { from, to -> paragraph.substring(from, to).trim() }
}

/** The first sentence of [paragraph], and the next one too while both are short. */
internal fun firstSentences(paragraph: String): String {
    val ends = SENTENCE_END.findAll(paragraph).map { it.range.last + 1 }.toList() + paragraph.length
    return paragraph.substring(0, ends.lastOrNull { it <= QUOTE } ?: ends.first()).trim()
}

private const val QUOTE = 80
