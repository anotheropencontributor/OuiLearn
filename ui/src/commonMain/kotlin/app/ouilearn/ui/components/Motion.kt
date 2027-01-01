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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.animSpring
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Material's emphasized decelerate curve: quick to start, gentle to land. */
val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * How far a block on a screen has come in, from 0 to 1. Blocks with a higher [index] start a little
 * later, so a screen settles from top to bottom. It plays once per screen: coming back to a tab
 * or turning the phone shows the blocks in place. With animations off it is always 1.
 */
@Composable
fun rememberEntrance(index: Int): State<Float> {
    val animate = LocalAnimations.current
    val progress = rememberProgress(animate)
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val stagger = animMs(45)
    LaunchedEffect(Unit) {
        if (progress.value != 1f) {
            delay(stagger.toLong() * index)
            progress.animateTo(1f, settle)
        }
    }
    return progress.asState()
}

/**
 * From 0 to 1, once for each [key], and there from the start unless it [moves]. It is saved with the page, so
 * one left halfway goes on from there when the learner comes back.
 */
@Composable
private fun rememberProgress(moves: Boolean, key: Any? = Unit): Animatable<Float, AnimationVector1D> =
    rememberSaveable(key, saver = ProgressSaver) { Animatable(if (moves) 0f else 1f) }

internal val ProgressSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(save = { it.value }, restore = { Animatable(it) })

/**
 * Whether the page has slid in, so that what is further down on a long one can wait until then. On
 * coming back it is true from the start. A window without the focus never says so, hence the limit.
 */
@Composable
fun slidIn(): Boolean {
    var done by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.waitUntilInPlace()
        done = true
    }
    return done
}

/**
 * This flow as [androidx.lifecycle.compose.collectAsStateWithLifecycle] has it, but what comes while the
 * page slides waits until the page is in place, since building it would hold the slide up. The wait
 * starts once the value [shows] something, so what the page comes in with is taken at once.
 *
 * A page the learner comes back to has been in place, so what has changed meanwhile, such as an edited
 * card, shows at once. That is [saved] with the page. Progress and Browse wait again instead: new
 * numbers there build a third of the page, and the old ones do no harm until then. So does each sentence.
 */
@Composable
fun <T> StateFlow<T>.collectOnceInPlace(saved: Boolean = true, shows: (T) -> Boolean = { true }): State<T> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = remember(this) { mutableStateOf(value) }
    val inPlace = if (saved) rememberSaveable { mutableStateOf(false) } else remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        inPlace.value = true
    }
    LaunchedEffect(this, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            collect {
                if (!inPlace.value && shows(state.value)) {
                    lifecycle.waitUntilInPlace()
                    inPlace.value = true
                }
                state.value = value
            }
        }
    }
    return state
}

private suspend fun Lifecycle.waitUntilInPlace() {
    withTimeoutOrNull(SLIDE_LIMIT_MS) { currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) } }
}

private const val SLIDE_LIMIT_MS = 2_000L

/**
 * Something new arriving in place, such as the next question or the feedback on an answer: from 0
 * to 1 on Material's default spring, once for each [key]. With animations off it is always 1.
 */
@Composable
fun rememberArrival(key: Any? = Unit): State<Float> {
    val animate = LocalAnimations.current
    val progress = rememberProgress(animate, key)
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(key) { if (progress.value != 1f) progress.animateTo(1f, settle) }
    return progress.asState()
}

/**
 * Fades a block in and lifts it into place as [progress] goes from 0 to 1. On a spring it rises a
 * hair past its place and settles back. What takes the place of something is [inPlace].
 */
fun Modifier.entrance(progress: State<Float>, rise: Dp = 20.dp, inPlace: Boolean = false): Modifier = graphicsLayer {
    val p = progress.value
    alpha = if (inPlace) replacingAlpha(p) else p.coerceIn(0f, 1f)
    translationY = (1f - p) * rise.toPx()
}

/**
 * How visible the next card or question is as it comes in ([progress]). The one before it goes at once,
 * and a page that started from nothing would blink between the two, on every card.
 */
internal fun replacingAlpha(progress: Float): Float = REPLACING_FROM + (1f - REPLACING_FROM) * progress.coerceIn(0f, 1f)

private const val REPLACING_FROM = 0.4f

/**
 * [content] for the [page] that is shown, which gives way to the next one with [change]. With
 * animations off the next one is there at once. `AnimatedContent` would still draw the old page for
 * one frame, over the new one.
 */
@Composable
fun <T> ChangingContent(
    page: T,
    label: String,
    change: AnimatedContentTransitionScope<T>.() -> ContentTransform,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val animate = LocalAnimations.current
    AnimatedContent(
        targetState = page,
        transitionSpec = { if (animate) change() else ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null) },
        label = label,
        modifier = modifier,
    ) { shown ->
        val leaves = !animate && shown != page
        Box(Modifier.drawWithContent { if (!leaves) drawContent() }, propagateMinConstraints = true) { content(shown) }
    }
}

/**
 * Goes from 0 to 1 once per screen, for charts that grow into place. Read it while drawing so only
 * the drawing repeats.
 */
@Composable
fun rememberGrowth(durationMs: Int = 600): State<Float> {
    val animate = LocalAnimations.current
    val progress = rememberProgress(animate)
    val duration = animMs(durationMs)
    LaunchedEffect(Unit) {
        if (progress.value < 1f) progress.animateTo(1f, tween(duration, easing = EmphasizedDecelerateEasing))
    }
    return progress.asState()
}

/** A progress bar's value, moving to [target] on the theme's spring rather than jumping a step. */
@Composable
fun springProgress(target: Float): () -> Float {
    val state = animateFloatAsState(target.coerceIn(0f, 1f), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "progress")
    return { state.value.coerceIn(0f, 1f) }
}

/**
 * How far something beside the page has opened, from 0 to 1, on the spring of a screen. With animations off it is
 * there with the rest of the page: a snap would come a frame later, and the page would jump twice.
 */
@Composable
internal fun openness(open: Boolean, label: String): State<Float> {
    val target = if (open) 1f else 0f
    if (!LocalAnimations.current) return rememberUpdatedState(target)
    return animateFloatAsState(target, screenSpring(LocalAnimationSpeed.current, OPEN_THRESHOLD), label = label)
}

/** Closer than this to open or shut, it is there: under half a pixel of its way. */
private const val OPEN_THRESHOLD = 0.001f

/** For a panel whose content changes with something else: its height goes to the new one on the same spring as [Unfold], cut to the panel's shape. */
@Composable
fun Modifier.easesHeight(): Modifier =
    if (!LocalAnimations.current) this
    else clip(MaterialTheme.shapes.large).animateContentSize(screenSpring(LocalAnimationSpeed.current, IntSize.VisibilityThreshold))

/**
 * How the rows of a list make room for one another: those that stay slide to their new places, new ones
 * fade in once those that go have faded away, so no two texts lie over each other.
 */
class RowMotion internal constructor(internal val comes: FiniteAnimationSpec<Float>, internal val goes: FiniteAnimationSpec<Float>, internal val moves: FiniteAnimationSpec<IntOffset>?) {
    /** For rows under one whose height is changing: they keep to its edge, where a slide of their own would lag behind and lie over it. */
    internal val riding: RowMotion by lazy { RowMotion(comes, goes, null) }
}

/** The [RowMotion] at the learner's animation speed, or null with animations off. */
@Composable
fun rememberRowMotion(): RowMotion? {
    if (!LocalAnimations.current) return null
    val goes = animMs(ROW_GOES_MS)
    val comes = animMs(ROW_COMES_MS)
    val moves = animSpring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
    return remember(goes, comes, moves) { RowMotion(tween(comes, delayMillis = goes, easing = LinearOutSlowInEasing), tween(goes), moves) }
}

fun LazyItemScope.moving(motion: RowMotion?): Modifier =
    if (motion == null) Modifier else Modifier.animateItem(fadeInSpec = motion.comes, placementSpec = motion.moves, fadeOutSpec = motion.goes)

fun LazyGridItemScope.moving(motion: RowMotion?): Modifier =
    if (motion == null) Modifier else Modifier.animateItem(fadeInSpec = motion.comes, placementSpec = motion.moves, fadeOutSpec = motion.goes)

private const val ROW_GOES_MS = 90
private const val ROW_COMES_MS = 210

/** Whether a session's note about the day's goal lies over the page now, so that one about the routine, often done with the same answer, waits. */
internal object GoalNote {
    var shown by mutableStateOf(false)
}

/**
 * A note that lies over the page for a moment while there is a [value] for it. It rises into place as a new
 * question does, and fades away with what it said.
 */
@Composable
fun <T : Any> PassingNote(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val animate = LocalAnimations.current
    val motion = MaterialTheme.motionScheme
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    val rise = with(LocalDensity.current) { 16.dp.roundToPx() }
    AnimatedVisibility(
        visible = value != null,
        modifier = modifier,
        enter = if (animate) fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { rise } else EnterTransition.None,
        exit = if (animate) fadeOut(motion.defaultEffectsSpec()) else ExitTransition.None,
    ) { last?.let { content(it) } }
}

/**
 * A section that opens downwards and folds back up: its height on a critically damped spring, so
 * the rows below never bounce, and its content fading in on the theme's effects spring. The content
 * keeps still while the edge under it moves, so its first line can be read at once.
 */
@Composable
fun ColumnScope.Unfold(visible: Boolean, content: @Composable () -> Unit) {
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = if (animate) fadeIn(motion.defaultEffectsSpec()) + expandVertically(screenSpring(speed, IntSize.VisibilityThreshold), expandFrom = Alignment.Top) else EnterTransition.None,
        exit = if (animate) fadeOut(motion.fastEffectsSpec()) + shrinkVertically(screenSpring(speed, IntSize.VisibilityThreshold), shrinkTowards = Alignment.Top) else ExitTransition.None,
    ) { content() }
}
