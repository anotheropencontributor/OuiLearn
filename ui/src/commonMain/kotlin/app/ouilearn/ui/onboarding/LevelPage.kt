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

package app.ouilearn.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TextInfoButton
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelSummary
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.onboarding_level_cefr
import app.ouilearn.ui.res.onboarding_level_help
import app.ouilearn.ui.res.setup_check
import app.ouilearn.ui.res.setup_check_body
import app.ouilearn.ui.res.setup_check_page
import app.ouilearn.ui.res.setup_learn_word
import app.ouilearn.ui.res.setup_level
import app.ouilearn.ui.res.setup_level_basics
import app.ouilearn.ui.res.setup_level_check
import app.ouilearn.ui.res.setup_level_fluent
import app.ouilearn.ui.res.setup_level_fluent_summary
import app.ouilearn.ui.res.setup_level_none
import app.ouilearn.ui.res.setup_level_none_summary
import app.ouilearn.ui.res.setup_level_suggested
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** The levels to choose from. C2 is reached through C1 here, or through the check. */
private val OFFERED = listOf(Level.A1, Level.A2, Level.B1, Level.B2, Level.C1)

/**
 * The second page: how much French the learner knows. [suggested] is what the check came to, if it was taken.
 * Someone [returning] to their progress goes on without a first card.
 */
@Composable
internal fun LevelPage(level: Level, suggested: Level?, enabled: Boolean, returning: Boolean, onLevel: (Level) -> Unit, onCheck: () -> Unit, onContinue: () -> Unit) {
    val check: @Composable (twoColumns: Boolean) -> Unit = { twoColumns ->
        Row(Modifier.fillMaxWidth().padding(top = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            // On a phone the second button is at the edge, and beside the words where the edge is far off.
            Box(Modifier.weight(1f, fill = !twoColumns)) {
                SetupLink(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(Res.string.setup_level_check), enabled, onClick = onCheck)
            }
            TextInfoButton(stringResource(Res.string.setup_level), listOf(stringResource(Res.string.onboarding_level_cefr), stringResource(Res.string.onboarding_level_help)))
        }
    }
    SetupColumns(
        about = { twoColumns ->
            SetupHeading(stringResource(Res.string.setup_level))
            if (suggested != null) SetupNews(stringResource(Res.string.setup_level_suggested, suggested.name))
            if (twoColumns) check(true)
        },
        foot = { MainButton(stringResource(if (returning) Res.string.action_continue else Res.string.setup_learn_word), enabled, onContinue) },
    ) { twoColumns ->
        val chosen = if (level == Level.C2) Level.C1 else level
        // The choice for C1 stands for C2 as well, so a press on what is chosen must not turn one into the other.
        SetupOptions(OFFERED, chosen, enabled, onSelect = { if (it != chosen) onLevel(it) }) {
            when (it) {
                Level.A1 -> stringResource(Res.string.setup_level_none) to stringResource(Res.string.setup_level_none_summary)
                Level.A2 -> stringResource(Res.string.setup_level_basics) to levelSummary(it)
                Level.C1 -> stringResource(Res.string.setup_level_fluent) to stringResource(Res.string.setup_level_fluent_summary)
                else -> levelTitle(it) to levelSummary(it)
            }
        }
        if (!twoColumns) check(false)
    }
}

/** A page of the level check: the words the learner knows are picked, and [known] holds their ids. */
@Composable
internal fun CheckPage(words: List<WordToKnow>, page: Int, pages: Int, known: List<String>, enabled: Boolean, onKnown: (List<String>) -> Unit, onContinue: () -> Unit) {
    OnceThere(words.isNotEmpty(), coming = { StillReading(PaddingValues()) }) {
        SetupColumns(
            about = {
                SetupHeading(stringResource(Res.string.setup_check))
                SetupLine(stringResource(Res.string.setup_check_body))
            },
            foot = { MainButton(stringResource(Res.string.action_next), enabled, onContinue) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                words.forEach { (word, shown) ->
                    val picked = word.id in known
                    ChoiceBox(
                        picked,
                        Modifier.fillMaxWidth().toggleable(picked, enabled = enabled, role = Role.Checkbox) { onKnown(if (picked) known - word.id else known + word.id) },
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp + LocalChoiceRoom.current).padding(horizontal = Spacing.l, vertical = Spacing.s),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                        ) {
                            Text(saidInFrench(fr(shown)), style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current, fontWeight = FontWeight.Normal), modifier = Modifier.weight(1f))
                            if (picked) Icon(Icons.Outlined.Check, contentDescription = null)
                        }
                    }
                }
            }
            Text(
                stringResource(Res.string.setup_check_page, page + 1, pages),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.m),
            )
        }
    }
}
