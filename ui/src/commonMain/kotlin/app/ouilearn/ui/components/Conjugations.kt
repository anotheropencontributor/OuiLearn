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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.OtherAuxiliary
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbForm
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.Settings
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.conjugation_aux_either
import app.ouilearn.ui.res.conjugation_aux_movement
import app.ouilearn.ui.res.conjugation_aux_object
import app.ouilearn.ui.res.conjugation_hide
import app.ouilearn.ui.res.conjugation_no_compound_tenses
import app.ouilearn.ui.res.conjugation_other_forms
import app.ouilearn.ui.res.conjugation_practise
import app.ouilearn.ui.res.conjugation_show
import app.ouilearn.ui.res.conjugation_summary
import app.ouilearn.ui.res.section_conjugations
import app.ouilearn.ui.res.tense_conditionnel
import app.ouilearn.ui.res.tense_conditionnel_help
import app.ouilearn.ui.res.tense_conditionnel_hint
import app.ouilearn.ui.res.tense_conditionnel_passe
import app.ouilearn.ui.res.tense_conditionnel_passe_help
import app.ouilearn.ui.res.tense_conditionnel_passe_hint
import app.ouilearn.ui.res.tense_futur_anterieur
import app.ouilearn.ui.res.tense_futur_anterieur_help
import app.ouilearn.ui.res.tense_futur_anterieur_hint
import app.ouilearn.ui.res.tense_futur_proche
import app.ouilearn.ui.res.tense_futur_proche_help
import app.ouilearn.ui.res.tense_futur_proche_hint
import app.ouilearn.ui.res.tense_futur_simple
import app.ouilearn.ui.res.tense_futur_simple_help
import app.ouilearn.ui.res.tense_futur_simple_hint
import app.ouilearn.ui.res.tense_imparfait
import app.ouilearn.ui.res.tense_imparfait_help
import app.ouilearn.ui.res.tense_imparfait_hint
import app.ouilearn.ui.res.tense_imperatif
import app.ouilearn.ui.res.tense_imperatif_help
import app.ouilearn.ui.res.tense_imperatif_hint
import app.ouilearn.ui.res.tense_passe_anterieur
import app.ouilearn.ui.res.tense_passe_anterieur_help
import app.ouilearn.ui.res.tense_passe_anterieur_hint
import app.ouilearn.ui.res.tense_passe_compose
import app.ouilearn.ui.res.tense_passe_compose_help
import app.ouilearn.ui.res.tense_passe_compose_hint
import app.ouilearn.ui.res.tense_passe_recent
import app.ouilearn.ui.res.tense_passe_recent_help
import app.ouilearn.ui.res.tense_passe_recent_hint
import app.ouilearn.ui.res.tense_passe_simple
import app.ouilearn.ui.res.tense_passe_simple_help
import app.ouilearn.ui.res.tense_passe_simple_hint
import app.ouilearn.ui.res.tense_plus_que_parfait
import app.ouilearn.ui.res.tense_plus_que_parfait_help
import app.ouilearn.ui.res.tense_plus_que_parfait_hint
import app.ouilearn.ui.res.tense_present
import app.ouilearn.ui.res.tense_present_help
import app.ouilearn.ui.res.tense_present_hint
import app.ouilearn.ui.res.tense_subjonctif
import app.ouilearn.ui.res.tense_subjonctif_help
import app.ouilearn.ui.res.tense_subjonctif_hint
import app.ouilearn.ui.res.tense_subjonctif_imparfait
import app.ouilearn.ui.res.tense_subjonctif_imparfait_help
import app.ouilearn.ui.res.tense_subjonctif_imparfait_hint
import app.ouilearn.ui.res.tense_subjonctif_passe
import app.ouilearn.ui.res.tense_subjonctif_passe_help
import app.ouilearn.ui.res.tense_subjonctif_passe_hint
import app.ouilearn.ui.res.tense_subjonctif_plus_que_parfait
import app.ouilearn.ui.res.tense_subjonctif_plus_que_parfait_help
import app.ouilearn.ui.res.tense_subjonctif_plus_que_parfait_hint
import app.ouilearn.ui.res.verb_form_gerondif
import app.ouilearn.ui.res.verb_form_gerondif_hint
import app.ouilearn.ui.res.verb_form_infinitif_passe
import app.ouilearn.ui.res.verb_form_infinitif_passe_hint
import app.ouilearn.ui.res.verb_form_participe_passe_compose
import app.ouilearn.ui.res.verb_form_participe_passe_compose_hint
import app.ouilearn.ui.res.verb_form_participe_present
import app.ouilearn.ui.res.verb_form_participe_present_hint
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** When the verb takes the auxiliary its table doesn't show, in a sentence, or null for a verb with only one. */
@Composable
private fun otherAuxiliaryNote(conjugation: VerbConjugation): String? = when (conjugation.otherAuxiliary) {
    null -> null
    OtherAuxiliary.WithObject -> stringResource(Res.string.conjugation_aux_object, conjugation.pastParticiple)
    OtherAuxiliary.Movement -> stringResource(Res.string.conjugation_aux_movement, conjugation.pastParticiple)
    OtherAuxiliary.Either -> remember(conjugation.infinitive) {
        FrenchConjugator.withOtherAuxiliary(conjugation.infinitive)?.tenses?.get(VerbTense.PasseCompose)?.get(THIRD_PERSON)?.spoken
    }?.let { stringResource(Res.string.conjugation_aux_either, if (conjugation.auxiliary == VerbAuxiliary.Etre) "avoir" else "être", it) }
}

private const val THIRD_PERSON = 2

/**
 * Expandable verb conjugation card for [EntryScreen]. Shows the auxiliary and past participle at a
 * glance, and expands to its tenses and moods with audio playback for each person, then the forms
 * that take no subject (infinitif passé, participes, gérondif). [onPractise] is for a verb Conjugation asks about.
 */
@Composable
fun ConjugationSection(
    conjugation: VerbConjugation,
    settings: Settings,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    englishGloss: String? = null,
    onPractise: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable(conjugation.infinitive) { mutableStateOf(false) }
    var chosenTense by rememberSaveable(conjugation.infinitive) { mutableStateOf(VerbTense.Present) }
    // « faillir » and « dépourvoir » have no present: their first tense shows instead.
    val selectedTense = chosenTense.takeIf { it in conjugation.tenses } ?: conjugation.tenses.keys.first()
    val auxWord = if (conjugation.auxiliary == VerbAuxiliary.Etre) "être" else "avoir"

    Panel(modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(if (expanded) Res.string.conjugation_hide else Res.string.conjugation_show),
                        role = Role.Button,
                    ) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(Res.string.section_conjugations),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        if (conjugation.pastParticiple.isEmpty()) {
                            stringResource(Res.string.conjugation_no_compound_tenses)
                        } else {
                            stringResource(Res.string.conjugation_summary, auxWord, conjugation.pastParticiple)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                )
            }
            Unfold(expanded) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    otherAuxiliaryNote(conjugation)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        conjugation.tenses.keys.forEach { tense ->
                            ChoiceChip(
                                selected = selectedTense == tense,
                                onClick = { chosenTense = tense },
                                label = { Text(tenseLabel(tense)) },
                            )
                        }
                    }
                    tenseHint(selectedTense)?.let { hint ->
                        Text(
                            hint.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val lines = conjugation.tenses[selectedTense].orEmpty()
                    val impersonal = lines.size == 1 && selectedTense != VerbTense.Imperatif
                    // A person the verb doesn't have (« nous » of « frire ») isn't shown.
                    val shown = lines.withIndex().filter { it.value.form.isNotBlank() }
                    val cardFont = LocalCardFont.current
                    val formStyle = ExampleStyle.copy(
                        fontFamily = cardFont,
                        fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                        lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                    )
                    val personStyle = MaterialTheme.typography.bodyMedium
                    val longestPronoun = longestWord(shown.map { fr(it.value.pronoun) }, personStyle)
                    val longestForm = longestWord(shown.map { fr(it.value.form) }, formStyle)
                    shown.forEachIndexed { row, (idx, line) ->
                        if (row > 0) HorizontalDivider()
                        val translation = app.ouilearn.core.text.EnglishVerbGloss.translate(
                            gloss = englishGloss,
                            tense = selectedTense,
                            personIndex = idx,
                            impersonal = impersonal,
                            variant = EnglishChoice.variant,
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WordAndMeaning(
                                word = { Text(saidInFrench(fr(line.pronoun)), style = personStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                meaning = {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(saidInFrench(fr(line.form)), style = formStyle)
                                        if (translation != null) {
                                            Text(
                                                en(translation),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                gap = 8.dp,
                                share = PERSON_SHARE,
                                leastWord = longestPronoun,
                                leastMeaning = longestForm,
                            )
                            IconButton(onClick = { onSpeak(line.spoken) }, modifier = Modifier.offset(x = ICON_INSET)) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = stringResource(Res.string.action_listen),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    if (onPractise != null) {
                        FilledTonalButton(onClick = onPractise, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(Res.string.conjugation_practise), textAlign = TextAlign.Center)
                        }
                    }
                    if (conjugation.otherForms.isNotEmpty()) {
                        Text(
                            stringResource(Res.string.conjugation_other_forms),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                        )
                        val longestLabel = longestWord(conjugation.otherForms.keys.map { verbFormLabel(it) }, personStyle)
                        val longestOther = longestWord(conjugation.otherForms.values.map { fr(it) }, formStyle)
                        conjugation.otherForms.entries.forEachIndexed { idx, (form, french) ->
                            if (idx > 0) HorizontalDivider()
                            // The English of this verb's form, or what the form means for any verb.
                            val english = app.ouilearn.core.text.EnglishVerbGloss.otherForm(englishGloss, form, EnglishChoice.variant) ?: verbFormHint(form)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WordAndMeaning(
                                    word = { Text(verbFormLabel(form), style = personStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    meaning = {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(saidInFrench(fr(french)), style = formStyle)
                                            if (english != null) {
                                                Text(
                                                    en(english),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    gap = 8.dp,
                                    share = PERSON_SHARE,
                                    leastWord = longestLabel,
                                    leastMeaning = longestOther,
                                )
                                IconButton(onClick = { onSpeak(french) }, modifier = Modifier.offset(x = ICON_INSET)) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.VolumeUp,
                                        contentDescription = stringResource(Res.string.action_listen),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The person's part of a line, beside the form it goes with. */
private const val PERSON_SHARE = 0.42f

/** The room beside an 18 dp icon in its button, which stands that much further out to bring the icon in line with the panel's text. */
private val ICON_INSET = 15.dp

@Composable
fun tenseLabel(tense: VerbTense): String = stringResource(tense.label)

val VerbTense.label: StringResource
    get() = when (this) {
        VerbTense.Present -> Res.string.tense_present
        VerbTense.PasseCompose -> Res.string.tense_passe_compose
        VerbTense.Imparfait -> Res.string.tense_imparfait
        VerbTense.FuturProche -> Res.string.tense_futur_proche
        VerbTense.FuturSimple -> Res.string.tense_futur_simple
        VerbTense.PlusQueParfait -> Res.string.tense_plus_que_parfait
        VerbTense.Conditionnel -> Res.string.tense_conditionnel
        VerbTense.ConditionnelPasse -> Res.string.tense_conditionnel_passe
        VerbTense.FuturAnterieur -> Res.string.tense_futur_anterieur
        VerbTense.Subjonctif -> Res.string.tense_subjonctif
        VerbTense.SubjonctifPasse -> Res.string.tense_subjonctif_passe
        VerbTense.Imperatif -> Res.string.tense_imperatif
        VerbTense.PasseRecent -> Res.string.tense_passe_recent
        VerbTense.PasseSimple -> Res.string.tense_passe_simple
        VerbTense.PasseAnterieur -> Res.string.tense_passe_anterieur
        VerbTense.SubjonctifImparfait -> Res.string.tense_subjonctif_imparfait
        VerbTense.SubjonctifPlusQueParfait -> Res.string.tense_subjonctif_plus_que_parfait
    }

/**
 * A short English hint for a tense's French name, such as "near future" for Futur proche. Null in a
 * French interface, where the name says it already.
 */
@Composable
fun tenseHint(tense: VerbTense): String? {
    if (frenchUi()) return null
    return stringResource(
        when (tense) {
            VerbTense.Present -> Res.string.tense_present_hint
            VerbTense.PasseCompose -> Res.string.tense_passe_compose_hint
            VerbTense.Imparfait -> Res.string.tense_imparfait_hint
            VerbTense.FuturProche -> Res.string.tense_futur_proche_hint
            VerbTense.FuturSimple -> Res.string.tense_futur_simple_hint
            VerbTense.PlusQueParfait -> Res.string.tense_plus_que_parfait_hint
            VerbTense.Conditionnel -> Res.string.tense_conditionnel_hint
            VerbTense.ConditionnelPasse -> Res.string.tense_conditionnel_passe_hint
            VerbTense.FuturAnterieur -> Res.string.tense_futur_anterieur_hint
            VerbTense.Subjonctif -> Res.string.tense_subjonctif_hint
            VerbTense.SubjonctifPasse -> Res.string.tense_subjonctif_passe_hint
            VerbTense.Imperatif -> Res.string.tense_imperatif_hint
            VerbTense.PasseRecent -> Res.string.tense_passe_recent_hint
            VerbTense.PasseSimple -> Res.string.tense_passe_simple_hint
            VerbTense.PasseAnterieur -> Res.string.tense_passe_anterieur_hint
            VerbTense.SubjonctifImparfait -> Res.string.tense_subjonctif_imparfait_hint
            VerbTense.SubjonctifPlusQueParfait -> Res.string.tense_subjonctif_plus_que_parfait_hint
        },
    )
}

/** What the tense is for, in a sentence. */
@Composable
fun tenseHelp(tense: VerbTense): String = stringResource(
    when (tense) {
        VerbTense.Present -> Res.string.tense_present_help
        VerbTense.PasseCompose -> Res.string.tense_passe_compose_help
        VerbTense.Imparfait -> Res.string.tense_imparfait_help
        VerbTense.FuturProche -> Res.string.tense_futur_proche_help
        VerbTense.FuturSimple -> Res.string.tense_futur_simple_help
        VerbTense.PlusQueParfait -> Res.string.tense_plus_que_parfait_help
        VerbTense.Conditionnel -> Res.string.tense_conditionnel_help
        VerbTense.ConditionnelPasse -> Res.string.tense_conditionnel_passe_help
        VerbTense.FuturAnterieur -> Res.string.tense_futur_anterieur_help
        VerbTense.Subjonctif -> Res.string.tense_subjonctif_help
        VerbTense.SubjonctifPasse -> Res.string.tense_subjonctif_passe_help
        VerbTense.Imperatif -> Res.string.tense_imperatif_help
        VerbTense.PasseRecent -> Res.string.tense_passe_recent_help
        VerbTense.PasseSimple -> Res.string.tense_passe_simple_help
        VerbTense.PasseAnterieur -> Res.string.tense_passe_anterieur_help
        VerbTense.SubjonctifImparfait -> Res.string.tense_subjonctif_imparfait_help
        VerbTense.SubjonctifPlusQueParfait -> Res.string.tense_subjonctif_plus_que_parfait_help
    },
)

/** The French name of a form that takes no subject, shown as it is in every language. */
@Composable
private fun verbFormLabel(form: VerbForm): String = stringResource(
    when (form) {
        VerbForm.InfinitifPasse -> Res.string.verb_form_infinitif_passe
        VerbForm.ParticipePresent -> Res.string.verb_form_participe_present
        VerbForm.ParticipePasseCompose -> Res.string.verb_form_participe_passe_compose
        VerbForm.Gerondif -> Res.string.verb_form_gerondif
    },
)

/** What the form means in English, for a verb whose own English can't be worked out. Null in a French interface. */
@Composable
private fun verbFormHint(form: VerbForm): String? {
    if (frenchUi()) return null
    return stringResource(
        when (form) {
            VerbForm.InfinitifPasse -> Res.string.verb_form_infinitif_passe_hint
            VerbForm.ParticipePresent -> Res.string.verb_form_participe_present_hint
            VerbForm.ParticipePasseCompose -> Res.string.verb_form_participe_passe_compose_hint
            VerbForm.Gerondif -> Res.string.verb_form_gerondif_hint
        },
    )
}

/** The tense's French name, then its English hint in an English interface: "Futur proche · near future". */
@Composable
fun tenseLabelWithHint(tense: VerbTense): String =
    tenseHint(tense)?.let { "${tenseLabel(tense)} · $it" } ?: tenseLabel(tense)

