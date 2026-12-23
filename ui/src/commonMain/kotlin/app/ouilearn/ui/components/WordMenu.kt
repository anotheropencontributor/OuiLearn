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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.flag_ignored_action
import app.ouilearn.ui.res.flag_mastered_action
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_copy_french
import app.ouilearn.ui.res.word_show_again
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Where a word in a list stands, as far as its right-click menu needs to know. */
class WordMenuState(
    val id: String,
    /** The French as the row shows it, which Copy puts on the clipboard. */
    val french: String,
    /** None of its cards has been studied yet, and it wasn't asked for already. */
    val canAdd: Boolean,
    /** Its flag, or null where the list doesn't know it: then only Open and Copy are offered. */
    val flag: Flag?,
)

/** The menu state of a word listed as this row; [queued] when the list knows it is already in study. */
fun EntryRow.menuState(queued: Boolean = false): WordMenuState = WordMenuState(
    id = id,
    french = term,
    canAdd = !queued && flagRank == 0 && newCards == totalCards && priority == 0,
    flag = when (flagRank) {
        3 -> Flag.Ignored
        2 -> Flag.Mastered
        1 -> Flag.Shaky
        else -> Flag.None
    },
)

/**
 * A word's row with its right-click menu on the desktop: open its page, add it to the new cards,
 * mark it as known well, set it aside or bring it back, and copy its French. They do what the same
 * buttons on the word's page do, through the one review queue.
 */
@Composable
fun WordMenu(word: () -> WordMenuState?, onOpen: () -> Unit, content: @Composable () -> Unit) {
    val container = appContainer()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val open = stringResource(Res.string.action_open_entry)
    val addToCards = stringResource(Res.string.word_add)
    val mastered = stringResource(Res.string.flag_mastered_action)
    val ignore = stringResource(Res.string.flag_ignored_action)
    val showAgain = stringResource(Res.string.word_show_again)
    val copy = stringResource(Res.string.word_copy_french)
    fun flag(id: String, flag: Flag) = container.scope.launch {
        val settings = container.settingsState.value ?: return@launch
        container.study.setFlag(id, flag, settings)
    }
    RightClickMenu(
        actions = {
            val w = word() ?: return@RightClickMenu emptyList()
            buildList {
                add(MenuAction(open, onOpen))
                if (w.canAdd) add(MenuAction(addToCards) { container.scope.launch { container.study.prioritise(w.id) } })
                when (w.flag) {
                    null -> Unit
                    Flag.Ignored -> add(MenuAction(showAgain) { flag(w.id, Flag.None) })
                    else -> {
                        if (w.flag != Flag.Mastered) add(MenuAction(mastered) { flag(w.id, Flag.Mastered) })
                        add(MenuAction(ignore) { flag(w.id, Flag.Ignored) })
                    }
                }
                add(MenuAction(copy) { scope.launch { val _ = clipboard.setText(w.french) } })
            }
        },
        content = content,
    )
}
