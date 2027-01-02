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

package app.ouilearn.ui.lookedup

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.LookUpsKept
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.GrammarWordRoute
import app.ouilearn.ui.WordPane
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.genderLabel
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.linesToSize
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.noteDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_pick_word
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.looked_up_add
import app.ouilearn.ui.res.looked_up_all
import app.ouilearn.ui.res.looked_up_clear
import app.ouilearn.ui.res.looked_up_cleared
import app.ouilearn.ui.res.looked_up_empty
import app.ouilearn.ui.res.looked_up_keep
import app.ouilearn.ui.res.looked_up_keep_always
import app.ouilearn.ui.res.looked_up_keep_help
import app.ouilearn.ui.res.looked_up_keep_none
import app.ouilearn.ui.res.looked_up_keep_week
import app.ouilearn.ui.res.looked_up_not_kept
import app.ouilearn.ui.res.looked_up_removed
import app.ouilearn.ui.res.looked_up_title
import app.ouilearn.ui.res.routine_remove
import app.ouilearn.ui.settings.ChoiceRow
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** The words looked up lately, by day, with the open one beside them on a wide window. [onMakeOwn] opens the form for a card of the learner's own. */
@Composable
fun LookedUpScreen(onBack: () -> Unit, onOpen: (Any) -> Unit, onMakeOwn: (String) -> Unit, wordPane: WordPane?) {
    val vm = appViewModel { LookedUpViewModel(it) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val kept by vm.kept.collectAsStateWithLifecycle()
    val notes = LocalOpenNotes.current
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = chosen?.takeIf { name -> rows?.any { it.inPane == name } != false }

    ListBesidePage(shown, { wordPane?.invoke(it) { chosen = null } }, stringResource(Res.string.browse_pick_word), empty = rows.isNullOrEmpty()) { beside ->
        val ready = rows != null && kept != null
        ComeInWith(ready)
        PageScaffold(
            topBar = {
                BackBar(stringResource(Res.string.looked_up_title), onBack) {
                    if (!rows.isNullOrEmpty()) {
                        val clear = {
                            val removed = vm.clear()
                            notes?.say(Res.string.looked_up_cleared) { vm.putBack(removed) }
                            Unit
                        }
                        val label = stringResource(Res.string.looked_up_clear)
                        BarButton(label, "trash", onClick = clear) {
                            Tip(label) { IconButton(onClick = clear) { Icon(Icons.Outlined.Delete, contentDescription = label) } }
                        }
                    }
                }
            },
        ) { padding ->
            val words = rows ?: return@PageScaffold StillReading(padding)
            val keeping = kept ?: return@PageScaffold
            val hour = appContainer().settingsState.collectAsStateWithLifecycle().value?.dayStartHour ?: return@PageScaffold
            val days = remember(words, hour) { StudyDay(hour).let { day -> words.groupBy { day.date(it.at) } }.values }
            val list = rememberLazyListState()
            val motion = rememberRowMotion()
            OpenRowStaysInView(list, if (beside && shown != null) words.firstOrNull { it.inPane == shown }?.key else null)
            LazyScrollCueBox(list, MaterialTheme.colorScheme.background, Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(), bottomInset = LocalTabBarClearance.current) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = tabPageBottom(Spacing.xl))) {
                    item(key = "keep") { LookUpsKeptRow(keeping, trailing = { Chevron() }) { vm.keep(it) } }
                    if (words.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(if (keeping == LookUpsKept.None) Res.string.looked_up_not_kept else Res.string.looked_up_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                            )
                        }
                    }
                    for (day in days) {
                        item(key = "day:${day.first().key}") { GroupHeading(noteDay(day.first().at), Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.xs)) }
                        items(day, key = { it.key }) { row ->
                            LookedUpWord(row, vm, open = beside && row.inPane == shown, moving(motion).padding(horizontal = Spacing.l - PLACE_INSET)) {
                                val name = row.inPane
                                if (beside && wordPane != null && name != null) {
                                    wordPane.restart()
                                    chosen = name
                                } else {
                                    row.page?.let(onOpen) ?: vm.openSheet(row)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    LookedUpSheet(vm, onOpen, onMakeOwn)
}

/** How long the words looked up are kept, in Settings and over their list. */
@Composable
internal fun LookUpsKeptRow(kept: LookUpsKept, trailing: (@Composable () -> Unit)? = null, onChange: (LookUpsKept) -> Unit) = ChoiceRow(
    stringResource(Res.string.looked_up_keep),
    kept,
    LookUpsKept.entries,
    {
        stringResource(
            when (it) {
                LookUpsKept.None -> Res.string.looked_up_keep_none
                LookUpsKept.Week -> Res.string.looked_up_keep_week
                LookUpsKept.UntilCleared -> Res.string.looked_up_keep_always
            },
        )
    },
    help = stringResource(Res.string.looked_up_keep_help),
    trailing = trailing,
    onChange = onChange,
)

/** The last of the words looked up, for a page that has room for a few, with the way to [onAll] of them when there are more. */
@Composable
internal fun LatestLookUps(vm: LookedUpViewModel, rows: List<LookedUpRow>, open: String?, onWord: (LookedUpRow) -> Unit, onAll: () -> Unit) {
    val total = vm.rows.collectAsStateWithLifecycle().value?.size ?: rows.size
    val shown = rows.take(shownAtFirst(rows.size, LATEST))
    Column(Modifier.padding(horizontal = Spacing.l - PLACE_INSET)) {
        GroupHeading(stringResource(Res.string.looked_up_title), Modifier.padding(horizontal = PLACE_INSET).padding(bottom = Spacing.xs))
        shown.forEach { row -> LookedUpWord(row, vm, open = open != null && row.inPane == open) { onWord(row) } }
        if (shown.size < total) {
            TextButton(onAll, contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.looked_up_all))
            }
        }
    }
}

private const val LATEST = 5

/** The sheet of a word that only a text explains, opened again from the list. */
@Composable
internal fun LookedUpSheet(vm: LookedUpViewModel, onOpen: (Any) -> Unit, onMakeOwn: (String) -> Unit) {
    val tools = vm.sheets.collectAsStateWithLifecycle().value ?: return
    val sheet by tools.sheet.collectAsStateWithLifecycle()
    WordSheetHost(tools, sheet, onOpenEntry = { onOpen(EntryRoute(it)) }, onMakeOwn = onMakeOwn, onOpenGrammar = { onOpen(GrammarWordRoute(it)) }, recorded = false)
}

/** One word of the list: a press opens it, and two buttons add it to the learner's cards and take it off the list. */
@Composable
private fun LookedUpWord(row: LookedUpRow, vm: LookedUpViewModel, open: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val notes = LocalOpenNotes.current
    val colors = MaterialTheme.colorScheme
    val presses = remember { MutableInteractionSource() }
    val term = fr(row.term)
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).then(if (open) Modifier.background(colors.secondaryContainer) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(presses, LocalIndication.current, role = Role.Button, onClick = pressInList(open, onClick))
                .semantics { if (open) selected = true }
                .heightIn(min = 56.dp)
                .padding(horizontal = PLACE_INSET, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            // Two buttons leave little room for a long word in large text on a small phone.
            Text(saidInFrench(term), style = ExampleStyle.copy(fontFamily = LocalCardFont.current).linesToSize(), autoSize = WholeWords(min = 10.sp, max = ExampleStyle.fontSize))
            Text(
                listOfNotNull(row.gender?.let { genderLabel(it) }, row.region?.let { regionLabel(it) }, en(row.meaning)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = if (largeText()) 5 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.added) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, contentDescription = stringResource(Res.string.gender_in_fsrs), tint = colors.primary)
            }
        } else {
            val add = stringResource(Res.string.looked_up_add, term)
            Tip(add) { IconButton(onClick = { vm.add(row) }) { Icon(Icons.Outlined.Add, contentDescription = add, tint = colors.onSurfaceVariant) } }
        }
        val remove = stringResource(Res.string.routine_remove, term)
        Tip(remove) {
            IconButton(
                onClick = {
                    vm.remove(row)
                    notes?.say(Res.string.looked_up_removed) { vm.putBack(row.words) }
                },
            ) { Icon(Icons.Outlined.Close, contentDescription = remove, tint = colors.onSurfaceVariant) }
        }
    }
}
