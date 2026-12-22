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

package app.ouilearn.core.conjugation

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.VerbTense

/** A tense in one verb: [french], and what it says in [english], which is null where English has no form of its own for it. */
data class TenseExample(val french: String, val english: String?) {
    companion object {
        /** « parler » in [tense], in the person it is most often read in. */
        fun of(tense: VerbTense): TenseExample = when (tense) {
            VerbTense.Present -> TenseExample("je parle", "I speak")
            VerbTense.PasseCompose -> TenseExample("j’ai parlé", "I spoke")
            VerbTense.Imparfait -> TenseExample("je parlais", "I was speaking")
            VerbTense.FuturProche -> TenseExample("je vais parler", "I’m going to speak")
            VerbTense.FuturSimple -> TenseExample("je parlerai", "I will speak")
            VerbTense.PlusQueParfait -> TenseExample("j’avais parlé", "I had spoken")
            VerbTense.Conditionnel -> TenseExample("je parlerais", "I would speak")
            VerbTense.ConditionnelPasse -> TenseExample("j’aurais parlé", "I would have spoken")
            VerbTense.FuturAnterieur -> TenseExample("j’aurai parlé", "I will have spoken")
            VerbTense.Subjonctif -> TenseExample("que je parle", null)
            VerbTense.SubjonctifPasse -> TenseExample("que j’aie parlé", null)
            VerbTense.Imperatif -> TenseExample("parle !", "speak!")
            VerbTense.PasseRecent -> TenseExample("je viens de parler", "I have just spoken")
            VerbTense.PasseSimple -> TenseExample("il parla", "he spoke")
            VerbTense.PasseAnterieur -> TenseExample("il eut parlé", "he had spoken")
            VerbTense.SubjonctifImparfait -> TenseExample("qu’il parlât", null)
            VerbTense.SubjonctifPlusQueParfait -> TenseExample("qu’il eût parlé", null)
        }

        /** Every tense, those a learner at [level] works on first, for the ones shown before the rest is asked for. */
        fun order(level: Level): List<VerbTense> = VerbTense.entries.sortedBy { it !in ConjugationDrill.defaultTenses(level) }
    }
}
