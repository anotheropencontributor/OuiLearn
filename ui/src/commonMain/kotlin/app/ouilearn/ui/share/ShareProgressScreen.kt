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

package app.ouilearn.ui.share

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.HandedOver
import app.ouilearn.data.ShareSpan
import app.ouilearn.data.SharedWord
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalCloseSheet
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.balancedLines
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.platform.PictureSharing
import app.ouilearn.ui.platform.rememberCreateDocument
import app.ouilearn.ui.platform.rememberPictureSharing
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.platform.toPng
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.share_choose
import app.ouilearn.ui.res.share_chip_known
import app.ouilearn.ui.res.share_chip_lessons
import app.ouilearn.ui.res.share_chip_new
import app.ouilearn.ui.res.share_chip_texts
import app.ouilearn.ui.res.share_copied
import app.ouilearn.ui.res.share_copy_picture
import app.ouilearn.ui.res.share_copy_words
import app.ouilearn.ui.res.share_change
import app.ouilearn.ui.res.share_empty_body
import app.ouilearn.ui.res.share_empty_title
import app.ouilearn.ui.res.share_failed
import app.ouilearn.ui.res.share_in_words
import app.ouilearn.ui.res.share_keep
import app.ouilearn.ui.res.share_month
import app.ouilearn.ui.res.share_next
import app.ouilearn.ui.res.share_own
import app.ouilearn.ui.res.share_previous
import app.ouilearn.ui.res.share_save
import app.ouilearn.ui.res.share_save_failed
import app.ouilearn.ui.res.share_save_picture
import app.ouilearn.ui.res.share_saved
import app.ouilearn.ui.res.share_send
import app.ouilearn.ui.res.share_show
import app.ouilearn.ui.res.share_sofar
import app.ouilearn.ui.res.share_tap_hint
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.share_week
import app.ouilearn.ui.res.share_words_copied
import app.ouilearn.ui.res.share_year
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A picture of what the learner did in a week, a month, a year, or so far, to share or keep. It has
 * no level, score, streak, or time in it: it is theirs to show, not a report on them. The app never
 * suggests sharing it and keeps nothing about it.
 */
@Composable
fun ShareProgressScreen(onBack: () -> Unit) {
    val vm = appViewModel { ShareViewModel(it.share, it.stats, it.deck, it.content, it.settings, it.files) }
    val state by vm.state.collectAsStateWithLifecycle()
    val content = state.content
    val today = state.today
    PicturePage(
        shown = if (content != null && today != null) shareContent(content, state.parts, today) else null,
        choices = content?.choices.orEmpty(),
        day = content?.period?.to ?: today,
        nothing = stringResource(Res.string.share_empty_body).takeIf { state.empty },
        hasParts = content?.isBare != true,
        onBack = onBack,
        onChoose = vm::choose,
        onSave = vm::save,
        time = { Period(state, vm) },
        parts = { side -> if (content != null) Parts(partsOf(content), state.parts, side, vm::toggle) },
    )
}

/**
 * A page with a picture to share: [shown] as it is drawn, the [time] it is about, and the [parts] that can
 * be left out. The words on it can be changed for others of the [choices]. [day] names the file. With
 * [nothing] there is no picture, and that says what would make one. Without [hasParts] there is none to leave out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PicturePage(
    shown: ShareContent?,
    choices: List<SharedWord>,
    day: LocalDate?,
    nothing: String?,
    onBack: () -> Unit,
    onChoose: (slot: Int?, word: SharedWord) -> Unit,
    onSave: suspend (file: String, png: ByteArray) -> HandedOver,
    time: @Composable () -> Unit,
    parts: @Composable (Arrangement.Horizontal) -> Unit,
    hasParts: Boolean = true,
) {
    val snackbar = remember { SnackbarHostState() }
    ComeInWith(ready = shown != null || nothing != null)
    val picture = shown?.let { rememberSharePicture(it, shareColors()) }
    val words = shown?.let { inPlainWords(it) }
    // The place on the picture whose word is being changed: a card's, or -1 for the note.
    var changing by remember { mutableStateOf<Int?>(null) }
    val title = stringResource(Res.string.share_title)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = LocalWideLayout.current && maxWidth >= BESIDE
        PageColumn(if (beside) BESIDE_WIDTH else ReadableWidth) {
            val buttons: @Composable (Modifier) -> Unit = { modifier ->
                ShareButtons(picture, shown.hasSomething(), words.orEmpty(), day?.let { "OuiLearn $it.png" }.orEmpty(), onSave, snackbar, beside, modifier)
            }
            PageScaffold(
                topBar = {
                    ScreenBar(title, onBack = onBack) { barActions ->
                        TopAppBar(
                            title = { BarTitle(title) },
                            actions = barActions,
                            navigationIcon = {
                                val back = stringResource(Res.string.action_back)
                                Tip(back) { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = back) } }
                            },
                        )
                    }
                },
                snackbarHost = { MessageHost(snackbar) },
                bottomBar = if (beside || nothing != null) null else { { buttons(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = Spacing.m)) } },
            ) { padding ->
                val columns = rememberFoldColumns(BESIDE_GAP)
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when {
                        nothing != null -> NothingYet(nothing)
                        beside -> BoxWithConstraints(Modifier.fillMaxSize().padding(start = 16.dp, bottom = 16.dp)) {
                            // In a low window the picture is narrower than its share, and the rest has the room it leaves.
                            val width = min((maxWidth - 16.dp - BESIDE_GAP) * PICTURE_SHARE, maxHeight * RATIO)
                            Row(Modifier.fillMaxSize().then(columns.modifier), horizontalArrangement = Arrangement.spacedBy(columns.gap)) {
                                BoxWithConstraints((if (columns.meetAtFold) Modifier.weight(columns.first) else Modifier.width(width)).fillMaxHeight()) {
                                    if (picture != null) Preview(picture, words.orEmpty(), shown, min(maxWidth, width), onChange = { changing = it })
                                }
                                Column(Modifier.weight(if (columns.meetAtFold) columns.second else 1f).fillMaxHeight()) {
                                    Scrolling(Modifier.weight(1f)) {
                                        time()
                                        if (hasParts) Text(stringResource(Res.string.share_show), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                                        parts(Arrangement.Start)
                                        Hint(shown, TextAlign.Start)
                                        if (words != null) InWords(words, snackbar)
                                    }
                                    buttons(Modifier.padding(top = Spacing.m, end = 16.dp))
                                }
                            }
                        }
                        else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                            // The whole picture shows at once, with the way to change it under it.
                            val width = min(min(maxWidth - 32.dp, (maxHeight - 112.dp) * 0.7f * RATIO), 520.dp)
                            Scrolling(Modifier.fillMaxSize(), Alignment.CenterHorizontally) {
                                time()
                                Box(Modifier.width(max(width, 200.dp)).aspectRatio(RATIO)) {
                                    if (picture != null) Preview(picture, words.orEmpty(), shown, max(width, 200.dp), onChange = { changing = it })
                                }
                                Hint(shown, TextAlign.Center)
                                parts(Arrangement.Center)
                                if (words != null) InWords(words, snackbar)
                            }
                        }
                    }
                }
            }
        }
    }
    val slot = changing
    if (slot != null && shown != null) {
        ChooseWord(choices, onDismiss = { changing = null }) { onChoose(slot.takeIf { it >= 0 }, it) }
    }
}

private fun ShareContent?.hasSomething(): Boolean = this != null && (number != null || words.isNotEmpty() || lines.isNotEmpty() || keep != null)

/** What scrolls on this page, with room between its parts. */
@Composable
private fun Scrolling(modifier: Modifier, alignment: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = modifier) {
        Column(
            // The scroll bar stands in the margin at the end, not over the buttons.
            Modifier.fillMaxSize().verticalScroll(scroll).padding(start = if (alignment == Alignment.Start) 0.dp else 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = alignment,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = content,
        )
    }
}

/** Week, month, year, or so far, then the arrows to an earlier or a later one. */
@Composable
private fun Period(state: ShareState, vm: ShareViewModel) {
    val spans = ShareSpan.entries
    // The arrows end where the choices over them do, and both start at the edge beside a small picture.
    Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        ConnectedChoices(
            choices = spans.map { span ->
                val label = when (span) {
                    ShareSpan.Week -> Res.string.share_week
                    ShareSpan.Month -> Res.string.share_month
                    ShareSpan.Year -> Res.string.share_year
                    ShareSpan.SoFar -> Res.string.share_sofar
                }
                ConnectedChoice(stringResource(label), Icons.Outlined.Check, enabled = span in state.spans)
            },
            selected = spans.indexOf(state.span),
            onSelect = { vm.show(spans[it]) },
            role = Role.RadioButton,
        )
        val period = state.content?.period
        val name = if (period != null && state.today != null) periodName(period, state.today) else ""
        Between(name, arrows = state.span != ShareSpan.SoFar, state.earlier, state.later, vm::step)
    }
}

/** The [name] of the time that the picture is about, with [arrows] to the one before and after it. */
@Composable
internal fun Between(name: String, arrows: Boolean, earlier: Boolean, later: Boolean, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (arrows) Arrow(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(Res.string.share_previous), earlier) { onStep(-1) }
        Text(name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        if (arrows) Arrow(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(Res.string.share_next), later) { onStep(1) }
    }
}

@Composable
private fun Arrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Tip(label) { IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label) } }
}

/**
 * The picture itself, [width] wide. Each word on it is a button that changes it. A screen reader reads
 * [words] for the picture.
 */
@Composable
private fun Preview(picture: SharePicture, words: String, content: ShareContent, width: Dp, onChange: (Int) -> Unit) {
    val scale = width / PICTURE.width
    Box(Modifier.width(width).aspectRatio(RATIO)) {
        Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).semantics { contentDescription = words; role = Role.Image }) { with(picture) { draw() } }
        picture.cards.forEachIndexed { i, spot -> SpotButton(spot, scale, content.words[i]) { onChange(i) } }
        picture.note?.let { spot -> SpotButton(spot, scale, content.keep?.french.orEmpty()) { onChange(-1) } }
    }
}

@Composable
private fun SpotButton(spot: CardSpot, scale: Dp, word: String, onClick: () -> Unit) {
    val label = stringResource(Res.string.share_change, word)
    val width = scale * spot.size.width
    val height = max(scale * spot.size.height, 48.dp)
    Box(
        Modifier
            .offset(scale * spot.center.x - width / 2, scale * spot.center.y - height / 2)
            .size(width, height)
            .rotate(spot.angle)
            .clip(RoundedCornerShape(scale * 30f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    )
}

@Composable
private fun Hint(content: ShareContent?, align: TextAlign) {
    if (content == null || content.words.isEmpty() && content.keep == null) return
    val text = stringResource(pointerWording(Res.string.share_tap_hint))
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = Modifier.fillMaxWidth().then(if (align == TextAlign.Center) Modifier.balancedLines(text) else Modifier),
    )
}

/** The parts of the picture that [shared] has something for, with their names. */
@Composable
private fun partsOf(shared: SharedPeriod): List<Pair<SharePart, String>> = buildList {
    if (shared.figure != null || shared.shown.isNotEmpty()) add(SharePart.Words to stringResource(if (shared.keeping || shared.known != null) Res.string.share_chip_known else Res.string.share_chip_new))
    if (shared.lessons.isNotEmpty()) add(SharePart.Lessons to pluralStringResource(Res.plurals.share_chip_lessons, shared.lessons.size))
    if (shared.texts.isNotEmpty()) add(SharePart.Texts to pluralStringResource(Res.plurals.share_chip_texts, shared.texts.size))
    if (shared.keep != null) add(SharePart.Keep to stringResource(Res.string.share_keep))
}

/** What the picture shows, each part it [offered] on its own chip. A part with nothing in it has none. */
@Composable
internal fun Parts(offered: List<Pair<SharePart, String>>, parts: Set<SharePart>, side: Arrangement.Horizontal, onToggle: (SharePart) -> Unit) {
    ChipRows(Modifier.fillMaxWidth(), if (side == Arrangement.Center) Alignment.CenterHorizontally else Alignment.Start) {
        offered.forEach { (part, label) ->
            ChoiceChip(selected = part in parts, onClick = { onToggle(part) }, label = { Text(label) }, tick = true)
        }
    }
}

/** The message that goes with the picture, to read or copy on its own. */
@Composable
private fun InWords(words: String, snackbar: SnackbarHostState) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(Res.string.share_words_copied)
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = Spacing.xs)) {
            Text(stringResource(Res.string.share_in_words), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(words, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Spacing.xs))
            TextButton(
                onClick = {
                    scope.launch {
                        if (clipboard.setText(words)) snackbar.showNow(copied)
                    }
                },
                contentPadding = PaddingValues(end = 24.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.share_copy_words), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun ShareButtons(
    picture: SharePicture?,
    ready: Boolean,
    words: String,
    name: String,
    onSave: suspend (file: String, png: ByteArray) -> HandedOver,
    snackbar: SnackbarHostState,
    spelledOut: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val sharing = rememberPictureSharing()
    val saved = stringResource(Res.string.share_saved)
    val saveFailed = stringResource(Res.string.share_save_failed)
    val copied = stringResource(Res.string.share_copied)
    val failed = stringResource(Res.string.share_failed)
    // Drawn on the page's own thread, like the preview; making a file of it takes longer.
    suspend fun png(from: SharePicture): ByteArray = from.render().let { withContext(Dispatchers.Default) { it.toPng() } }
    val save = rememberCreateDocument("image/png") { file ->
        // Android can close the app behind its file picker. The picture isn't read again yet when it comes back.
        if (file != null) scope.launch {
            when (if (picture == null) HandedOver.Failed else onSave(file, png(picture))) {
                HandedOver.Saved -> snackbar.showNow(saved)
                HandedOver.Cancelled -> Unit
                HandedOver.Failed -> snackbar.showNow(saveFailed)
            }
        }
    }
    SideBySideOrStacked(modifier.fillMaxWidth()) {
        FilledTonalButton(onClick = { val _ = save.launch(name) }, enabled = ready, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 56.dp)) {
            ButtonLabel(Icons.Outlined.Download, stringResource(if (spelledOut) Res.string.share_save_picture else Res.string.share_save))
        }
        Button(onClick = { if (picture != null) scope.launch { send(sharing, png(picture), name, words, snackbar, copied, failed) } }, enabled = ready, shapes = pressShapes(), modifier = Modifier.heightIn(min = 56.dp)) {
            if (sharing.copies) {
                ButtonLabel(Icons.Outlined.ContentCopy, stringResource(Res.string.share_copy_picture))
            } else {
                ButtonLabel(Icons.Outlined.Share, stringResource(Res.string.share_send))
            }
        }
    }
}

private suspend fun send(sharing: PictureSharing, png: ByteArray, name: String, words: String, snackbar: SnackbarHostState, copied: String, failed: String) {
    val done = sharing.send(png, name, words)
    if (!done) snackbar.showNow(failed) else if (sharing.copies) snackbar.showNow(copied)
}

@Composable
private fun ButtonLabel(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
    Text(label, modifier = Modifier.padding(start = Spacing.s), textAlign = TextAlign.Center)
}

/** The words of the period, to put another in the place of the one tapped. The learner's own cards come last. */
@Composable
private fun ChooseWord(now: List<SharedWord>, onDismiss: () -> Unit, onPick: (SharedWord) -> Unit) {
    // Those it opened with, as the word picked leaves the list while the sheet closes.
    val choices = remember { now }
    val own = choices.indexOfFirst { it.own }
    AppSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.share_choose), size = WindowSize.Compact) {
        val close = LocalCloseSheet.current
        val pick = { word: SharedWord -> close { onPick(word) } }
        val list = rememberLazyListState()
        LazyScrollCueBox(state = list, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth()) {
                item { SheetTitle(Modifier.padding(horizontal = 24.dp, vertical = Spacing.s)) }
                items(if (own < 0) choices else choices.subList(0, own), key = { it.id }) { WordRow(it, pick) }
                if (own >= 0) {
                    item { SheetHeading(stringResource(Res.string.share_own)) }
                    items(choices.subList(own, choices.size), key = { it.id }) { WordRow(it, pick) }
                }
                item { Box(Modifier.padding(bottom = Spacing.l)) }
            }
        }
    }
}

@Composable
private fun SheetHeading(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleLarge,
    modifier = Modifier.padding(horizontal = 24.dp, vertical = Spacing.s).semantics { heading() },
)

@Composable
private fun WordRow(word: SharedWord, onPick: (SharedWord) -> Unit) = ListItem(
    content = { Text(saidInFrench(fr(word.french)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current)) },
    supportingContent = { Text(en(EnglishChoice.gloss(word.id, word.meaning)), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(role = Role.Button) { onPick(word) }.padding(horizontal = 8.dp),
)

@Composable
private fun NothingYet(body: String) = Scrolling(Modifier.fillMaxSize(), Alignment.CenterHorizontally) {
    Panel(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(Res.string.share_empty_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The picture's width over its height. */
private val RATIO = PICTURE.width / PICTURE.height

/** From this width the picture stands beside what changes it. */
private val BESIDE = 840.dp
private val BESIDE_WIDTH = 1200.dp

private val BESIDE_GAP = 32.dp

/** The picture's part of the page beside what it shows. */
private const val PICTURE_SHARE = 0.52f
