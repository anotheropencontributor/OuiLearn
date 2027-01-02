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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.FamilyGroup
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_my_cards
import app.ouilearn.ui.res.family_adverbs
import app.ouilearn.ui.res.family_all
import app.ouilearn.ui.res.family_animals
import app.ouilearn.ui.res.family_basics
import app.ouilearn.ui.res.family_body
import app.ouilearn.ui.res.family_can
import app.ouilearn.ui.res.family_cause
import app.ouilearn.ui.res.family_character
import app.ouilearn.ui.res.family_clothes
import app.ouilearn.ui.res.family_compare
import app.ouilearn.ui.res.family_coup
import app.ouilearn.ui.res.family_daily
import app.ouilearn.ui.res.family_doubt
import app.ouilearn.ui.res.family_effort
import app.ouilearn.ui.res.family_feelings
import app.ouilearn.ui.res.family_food
import app.ouilearn.ui.res.family_formal
import app.ouilearn.ui.res.family_greetings
import app.ouilearn.ui.res.family_group_about
import app.ouilearn.ui.res.family_group_does
import app.ouilearn.ui.res.family_group_mentions
import app.ouilearn.ui.res.family_group_other
import app.ouilearn.ui.res.family_health
import app.ouilearn.ui.res.family_if
import app.ouilearn.ui.res.family_love
import app.ouilearn.ui.res.family_make
import app.ouilearn.ui.res.family_must
import app.ouilearn.ui.res.family_news
import app.ouilearn.ui.res.family_no
import app.ouilearn.ui.res.family_numbers
import app.ouilearn.ui.res.family_objects
import app.ouilearn.ui.res.family_other
import app.ouilearn.ui.res.family_proverbs
import app.ouilearn.ui.res.family_reactions
import app.ouilearn.ui.res.family_shown
import app.ouilearn.ui.res.family_stages
import app.ouilearn.ui.res.family_stress
import app.ouilearn.ui.res.family_talking
import app.ouilearn.ui.res.family_time
import app.ouilearn.ui.res.family_title
import app.ouilearn.ui.res.family_try
import app.ouilearn.ui.res.family_want
import app.ouilearn.ui.res.family_weather
import app.ouilearn.ui.res.family_work
import app.ouilearn.ui.res.phrase_count
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One choice among the families: a [family], or with null the learner's own cards, which have none. */
data class FamilyChoice(val family: PhraseFamily?) {
    companion object {
        val own = FamilyChoice(null)

        /** Every choice where [families] are listed. */
        fun among(families: List<PhraseFamily>): List<FamilyChoice> = if (families.isEmpty()) emptyList() else families.map(::FamilyChoice) + own
    }
}

@Composable
fun familyLabel(family: PhraseFamily): String = stringResource(
    when (family) {
        PhraseFamily.Animals -> Res.string.family_animals
        PhraseFamily.Body -> Res.string.family_body
        PhraseFamily.Food -> Res.string.family_food
        PhraseFamily.WeatherAndColours -> Res.string.family_weather
        PhraseFamily.Clothes -> Res.string.family_clothes
        PhraseFamily.Objects -> Res.string.family_objects
        PhraseFamily.Numbers -> Res.string.family_numbers
        PhraseFamily.CoupDe -> Res.string.family_coup
        PhraseFamily.Greetings -> Res.string.family_greetings
        PhraseFamily.Reactions -> Res.string.family_reactions
        PhraseFamily.Feelings -> Res.string.family_feelings
        PhraseFamily.LoveAndQuarrels -> Res.string.family_love
        PhraseFamily.LooksAndCharacter -> Res.string.family_character
        PhraseFamily.TalkingAndLies -> Res.string.family_talking
        PhraseFamily.EffortAndTrouble -> Res.string.family_effort
        PhraseFamily.HealthAndSleep -> Res.string.family_health
        PhraseFamily.Time -> Res.string.family_time
        PhraseFamily.Adverbs -> Res.string.family_adverbs
        PhraseFamily.WorkAndMoney -> Res.string.family_work
        PhraseFamily.DailyLife -> Res.string.family_daily
        PhraseFamily.NewsAndSociety -> Res.string.family_news
        PhraseFamily.Proverbs -> Res.string.family_proverbs
        PhraseFamily.Formal -> Res.string.family_formal
        PhraseFamily.OtherExpressions -> Res.string.family_other
        PhraseFamily.MustAndShould -> Res.string.family_must
        PhraseFamily.CanAndMay -> Res.string.family_can
        PhraseFamily.WantingAndFeeling -> Res.string.family_want
        PhraseFamily.TryingAndHabits -> Res.string.family_try
        PhraseFamily.MakingThingsHappen -> Res.string.family_make
        PhraseFamily.TimeAndStages -> Res.string.family_stages
        PhraseFamily.IfAndAlthough -> Res.string.family_if
        PhraseFamily.CauseAndResult -> Res.string.family_cause
        PhraseFamily.Comparing -> Res.string.family_compare
        PhraseFamily.NoAndOnly -> Res.string.family_no
        PhraseFamily.OpinionAndDoubt -> Res.string.family_doubt
        PhraseFamily.StressAndQuestions -> Res.string.family_stress
        PhraseFamily.EverydayBasics -> Res.string.family_basics
    },
)

@Composable
private fun label(choice: FamilyChoice?): String = when {
    choice == null -> stringResource(Res.string.family_all)
    choice.family == null -> stringResource(Res.string.browse_my_cards)
    else -> familyLabel(choice.family)
}

/** The family picked, which opens a sheet with all the [families]. [counts] says how many phrases each has, or is null until they are counted, and [help] says which ones those are. */
@Composable
fun FamilyChip(picked: FamilyChoice?, families: List<PhraseFamily>, counts: Map<FamilyChoice, Int>?, help: String, onPick: (FamilyChoice?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = label(picked)
    val description = stringResource(Res.string.family_shown, name)
    ChoiceChip(
        selected = picked != null,
        onClick = { open = true },
        label = { Text(name) },
        trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = Modifier.saysInstead {
            role = Role.DropdownList
            contentDescription = description
            onClick { open = true; true }
        },
    )
    // The numbers are there in a moment. Arriving after the sheet, they would wrap its chips again under the finger.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(open, counts != null) {
        if (open && counts == null) delay(COUNT_WAIT_MS)
        ready = open
    }
    if (open && ready) {
        FamilySheet(picked, families, counts, help, onDismiss = { open = false }, onPick)
    }
}

/** How long the sheet waits for its numbers. Without them by then, it does without, and only the learner's own cards still come in. */
private const val COUNT_WAIT_MS = 300L

@Composable
private fun FamilySheet(
    picked: FamilyChoice?,
    families: List<PhraseFamily>,
    now: Map<FamilyChoice, Int>?,
    help: String,
    onDismiss: () -> Unit,
    onPick: (FamilyChoice?) -> Unit,
) {
    val counts = remember { now }
    AppSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.family_title), fullHeight = true, size = WindowSize.Roomy, margin = 20.dp) {
        val scroll = rememberScrollState()
        val close = LocalCloseSheet.current
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, bottom = sheetEnd(20.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetTitle()
                    Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceChip(selected = picked == null, onClick = { close { onPick(null) } }, label = { Text(label(null)) }, modifier = Modifier.semantics { role = Role.RadioButton })
                }
                // It stands last, so it can come in late without moving the others.
                val own = FamilyChoice.own.takeIf { now?.contains(it) == true || picked == it }
                families.groupBy { it.group }.forEach { (group, ofGroup) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(group.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { heading() },
                        )
                        ChipRows {
                            (ofGroup.map(::FamilyChoice) + listOfNotNull(own.takeIf { group == families.last().group })).forEach { choice ->
                                val count = counts?.let { it[choice] ?: 0 }
                                val name = label(choice)
                                val counted = if (count == null) name else "$name, ${pluralStringResource(Res.plurals.phrase_count, count, grouped(count))}"
                                ChoiceChip(
                                    selected = picked == choice,
                                    onClick = { close { onPick(choice) } },
                                    label = { Text(if (count == null) name else "$name\u00A0·\u00A0${grouped(count)}", Modifier.semantics { contentDescription = counted }) },
                                    // Picking one leaves the others, which a chip's own role, a tick box, wouldn't say.
                                    modifier = Modifier.semantics { role = Role.RadioButton },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val FamilyGroup.title
    get() = when (this) {
        FamilyGroup.Mentions -> Res.string.family_group_mentions
        FamilyGroup.About -> Res.string.family_group_about
        FamilyGroup.Other -> Res.string.family_group_other
        FamilyGroup.Does -> Res.string.family_group_does
    }
