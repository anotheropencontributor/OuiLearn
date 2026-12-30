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

package app.ouilearn.core

import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.Punctuation
import kotlin.test.Test
import kotlin.test.assertEquals

class PunctuationTest {
    private val nb = Punctuation.NBSP
    private val thin = Punctuation.NARROW_NBSP

    @Test
    fun franceSpacesBeforeHighPunctuation() {
        assertEquals("Tu viens$thin?", Punctuation.format("Tu viens ?", Region.France))
        assertEquals("Attention$thin! Il a dit$nb: non$thin;", Punctuation.format("Attention ! Il a dit : non ;", Region.France))
        assertEquals("«${nb}Salut$nb»", Punctuation.format("« Salut »", Region.France))
    }

    @Test
    fun quebecDropsTheSpaceExceptBeforeColons() {
        assertEquals("Tu viens?", Punctuation.format("Tu viens ?", Region.Quebec))
        assertEquals("Attention! Il a dit$nb: non;", Punctuation.format("Attention ! Il a dit : non ;", Region.Quebec))
        assertEquals("«${nb}Salut$nb»", Punctuation.format("«Salut»", Region.Quebec))
    }

    @Test
    fun numbersStayWithTheirGroupsAndSigns() {
        for (region in Region.entries) {
            assertEquals("2${thin}500${thin}000 habitants", Punctuation.format("2 500 000 habitants", region))
            assertEquals("Le taux est de 3,5$nb%.", Punctuation.format("Le taux est de 3,5 %.", region))
            assertEquals("12,50$nb€, 12,50$nb$ et 85${nb}M$", Punctuation.format("12,50 €, 12,50 $ et 85 M$", region))
        }
        assertEquals("En 2026, 150 personnes", Punctuation.format("En 2026, 150 personnes", Region.France))
        assertEquals("06 12 45 78 90", Punctuation.format("06 12 45 78 90", Region.France))
    }

    @Test
    fun timesStayWithTheirHourMark() {
        for (region in Region.entries) {
            assertEquals("Départ à 19${nb}h${nb}30, retour à 8${nb}h${nb}05.", Punctuation.format("Départ à 19 h 30, retour à 8 h 05.", region))
            assertEquals("De 9${nb}h à 18${nb}h.", Punctuation.format("De 9 h à 18 h.", region))
        }
        assertEquals("Il a 8 heures de retard, 3 hommes", Punctuation.format("Il a 8 heures de retard, 3 hommes", Region.France))
        assertEquals("19h30", Punctuation.format("19h30", Region.France))
    }

    @Test
    fun leavesUnspacedTextAlone() {
        assertEquals("It's 10:30, ok?", Punctuation.format("It's 10:30, ok?", Region.France))
        assertEquals("", Punctuation.format("", Region.Quebec))
    }

    @Test
    fun typedApostrophesBecomeTypographic() {
        assertEquals("J’ai vu l’école aujourd’hui.", Punctuation.typographic("J'ai vu l'école aujourd'hui."))
        assertEquals("j’ / d’ / qu’", Punctuation.typographic("j' / d' / qu'"))
        assertEquals("J’___ faim.", Punctuation.typographic("J'___ faim."))
        assertEquals("the students’ books", Punctuation.typographic("the students' books"))
        assertEquals("I don’t know; o’clock", Punctuation.typographic("I don't know; o'clock"))
        assertEquals("déjà l’été", Punctuation.typographic("déjà l’été"))
    }

    @Test
    fun typedQuotationMarksOpenAndClose() {
        assertEquals("Don’t say ‘have’ here: ‘J’ai faim’.", Punctuation.typographic("Don't say 'have' here: 'J'ai faim'."))
        assertEquals("‘tu’ or ‘vous’", Punctuation.typographic("'tu' or 'vous'"))
        assertEquals("‘Any coffee?’ ‘Yes.’ → Oui, j’___ veux bien.", Punctuation.typographic("'Any coffee?' 'Yes.' → Oui, j'___ veux bien."))
        assertEquals("‘Ago’ is « il y a » (in two years’ time).", Punctuation.typographic("'Ago' is « il y a » (in two years' time)."))
        assertEquals("(‘tout flatteur vit aux dépens de celui qui l’écoute’)", Punctuation.typographic("('tout flatteur vit aux dépens de celui qui l'écoute')"))
        assertEquals("She thinks: “I sell the milk.”", Punctuation.typographic("She thinks: \"I sell the milk.\""))
        assertEquals("a warm “of course!”: « Ben voyons ! »", Punctuation.typographic("a warm \"of course!\": « Ben voyons ! »"))
    }

    @Test
    fun aMarkWithNoPartnerIsAnApostropheOrStaysAsTyped() {
        assertEquals("shoot ’em up", Punctuation.typographic("shoot 'em up"))
        assertEquals("French has no ’s: « le vélo de Marc ».", Punctuation.typographic("French has no 's: « le vélo de Marc »."))
        assertEquals("the patriots of ’74", Punctuation.typographic("the patriots of '74"))
        assertEquals("’tis ’twas", Punctuation.typographic("'tis 'twas"))
        assertEquals("a 3.5\" disk", Punctuation.typographic("a 3.5\" disk"))
    }

    @Test
    fun displayedTextKeepsItsRegionSpacing() {
        assertEquals("Qu’est-ce que c’est$thin?", Punctuation.display("Qu'est-ce que c'est ?", Region.France))
        assertEquals("Qu’est-ce que c’est?", Punctuation.display("Qu'est-ce que c'est ?", Region.Quebec))
        assertEquals("C'est ?".length, Punctuation.display("C'est ?", Region.France).length)
    }

    @Test
    fun frenchQuotedInEnglishStaysWithItsQuotationMarks() {
        assertEquals("«\u00A0un score honorable\u00A0»: ‘a decent score’", Punctuation.english("« un score honorable »: 'a decent score'"))
        assertEquals("Is it 10:30? Yes; it’s late.", Punctuation.english("Is it 10:30? Yes; it's late."))
    }

    @Test
    fun aSlashBetweenSingleWordsHasNoSpaces() {
        assertEquals("ami/amie", Punctuation.slashes("ami / amie"))
        assertEquals("auteur/autrice (auteure)", Punctuation.slashes("auteur / autrice (auteure)"))
        assertEquals("petit ami / petite amie", Punctuation.slashes("petit ami / petite amie"))
        assertEquals("non seulement… mais (aussi/encore)…", Punctuation.slashes("non seulement… mais (aussi / encore)…"))
        assertEquals("il vaut mieux + infinitif / que + subjonctif", Punctuation.slashes("il vaut mieux + infinitif / que + subjonctif"))
        assertEquals("Ces âmes que tu rappelles / Mon cœur", Punctuation.slashes("Ces âmes que tu rappelles / Mon cœur"))
        assertEquals("tu/vous", Punctuation.display("tu / vous", Region.Quebec))
    }

    @Test
    fun aLongRowOfSlashesIsShown() {
        assertEquals("a" + "/a".repeat(5_000), Punctuation.slashes("a" + " / a".repeat(5_000)))
    }
}
