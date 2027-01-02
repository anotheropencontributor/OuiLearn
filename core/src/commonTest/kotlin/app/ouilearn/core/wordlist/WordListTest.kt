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

package app.ouilearn.core.wordlist

import app.ouilearn.core.deck.Gender
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WordListTest {
    private fun pairs(text: String) = WordList.read(text).lines.map { it.first to it.second }

    @Test
    fun theEnglishFollowsAnyOfTheUsualMarks() {
        for (mark in listOf("\t", " = ", "=", " → ", " -> ", " => ", "; ", " - ", " – ", " — ", ": ", " : ", "\u00A0: ")) {
            assertEquals(listOf("un aller-retour" to "return ticket"), pairs("un aller-retour${mark}return ticket"), "[$mark]")
        }
        assertEquals(listOf("frais" to null), pairs("frais"))
        assertEquals(listOf("frais" to null), pairs("frais ="))
    }

    @Test
    fun theFirstMarkOnTheLineCounts() {
        assertEquals("se tromper" to "to be wrong; to make a mistake", pairs("se tromper - to be wrong; to make a mistake").single())
        assertEquals("chat" to "cat; tom - male", pairs("chat = cat; tom - male").single())
        assertEquals("un porte-clés" to null, pairs("un porte-clés").single())
    }

    @Test
    fun numbersBulletsQuotesAndEmptyLinesAreNotWords() {
        val list = "1. une valise = suitcase\n\n• un quai = platform\n- un train = train\n-----\n3) \"une gare\"\n"
        assertEquals(listOf("une valise" to "suitcase", "un quai" to "platform", "un train" to "train", "une gare" to null), pairs(list))
        assertEquals(listOf(1, 3, 4, 6), WordList.read(list).lines.map { it.number })
        assertEquals(listOf("une gare" to "station"), pairs("12\tune gare\tstation"))
        assertEquals(listOf("1er" to "first"), pairs("1er = first"))
    }

    @Test
    fun aListSentOnByEmailOrChatIsReadAsItWasWritten() {
        val words = listOf("une valise" to "suitcase", "rater le train" to "to miss the train")
        fun each(before: String) = words.joinToString("\n") { "$before${it.first} = ${it.second}" }
        for (before in listOf("> ", ">", "> > ", ">> ", "> • ", "[10:05, 12/01/2027] Mme Tremblay: ", "[2027-01-12, 10:05:03 a.m.] Prof: ", "[12/01/2027, 10:05:03 PM] +1 514 555-0100: ")) {
            assertEquals(words, pairs(each(before)), before)
        }
        assertEquals(words, pairs("On Tuesday, Mme Tremblay wrote:\n> Here are the words:\n>\n" + each("> ")))
        // What only looks like a sender stays.
        assertEquals(listOf("[1] une note: ici" to "note"), pairs("[1] une note: ici = note"))
    }

    @Test
    fun aListInATableIsRead() {
        val words = listOf("une valise" to "suitcase", "un quai" to "platform")
        assertEquals(words, pairs("une valise | suitcase\nun quai | platform"))
        assertEquals(words, pairs("| French | English |\n| --- | :---: |\n| une valise | suitcase |\n| **un quai** | platform |"))
        assertEquals(words, pairs("- **une valise** = suitcase\n- **un quai** = platform"))
        assertEquals(words, pairs("a) une valise = suitcase\nb) un quai = platform"))
        assertEquals(ListLine(1, "gare", "station", "nf"), WordList.read("| gare | nf | station |").lines.single())
        assertEquals(listOf("beau | belle" to "beautiful"), pairs("beau | belle = beautiful"))
    }

    @Test
    fun aColumnMoreIsLeftOutAndCountedAndAGenderIsRead() {
        val list = WordList.read("gare\tnf\tstation\tchapter 3\nquai\tnm\tplatform")
        assertEquals(1, list.leftOut)
        assertEquals(ListLine(1, "gare", "station", "nf"), list.lines[0])
        assertEquals(ListLine(2, "quai", "platform", "nm"), list.lines[1])
    }

    @Test
    fun aHeadingIsNotAWordAndSaysWhichSideIsWhich() {
        val list = WordList.read("English\tFrançais\nstation\tgare")
        assertEquals(true, list.englishFirst)
        assertEquals(listOf(2), list.lines.map { it.number })
        assertEquals(false, WordList.read("French = English\ngare = station").englishFirst)
        assertNull(WordList.read("gare = station").englishFirst)
        assertEquals(1, WordList.read("anglais = English").lines.size, "a word that is also a heading's")
    }

    @Test
    fun aLineThatCantBeUsedIsSaidWithItsNumber() {
        val list = WordList.read("une gare = station\n = platform\n" + "mot ".repeat(100))
        assertEquals(listOf(2 to ListProblem.NoFrench, 3 to ListProblem.TooLong(399, WordList.SIDE)), list.errors.map { it.line to it.problem })
        assertEquals(1, list.lines.size)
    }

    @Test
    fun aListTooLongIsRefusedWhole() {
        val most = WordList.read((1..WordList.LINES).joinToString("\n") { "mot $it" })
        assertEquals(WordList.LINES, most.lines.size)
        val more = WordList.read((0..WordList.LINES).joinToString("\r\n") { "mot $it" })
        assertEquals(WordList.LINES + 1, more.size)
        assertTrue(more.lines.isEmpty())
    }

    @Test
    fun aGenderIsReadFromTheArticleOrTheNote() {
        fun read(text: String) = ListedFrench.read(text).let { Triple(it.text, it.gender, it.plural) }
        assertEquals(Triple("gentil(le)", null, false), read("gentil(le)"))
        assertEquals(Triple("une gare", Gender.Feminine, false), read("une gare"))
        assertEquals(Triple("gare", Gender.Feminine, false), read("gare (f.)"))
        assertEquals(Triple("gare", Gender.Feminine, false), read("gare, n.f."))
        assertEquals(Triple("gare", Gender.Feminine, false), read("gare nf"))
        assertEquals(Triple("l'arbre", Gender.Masculine, false), read("l'arbre (n. m.)"))
        assertEquals(Triple("lunettes", Gender.Feminine, true), read("lunettes (f. pl.)"))
        assertEquals(Triple("les lunettes", null, true), read("les lunettes"))
        assertEquals(Triple("collègue", Gender.Both, false), read("collègue (m/f)"))
        assertEquals(Triple("manger", null, false), read("manger (v.)"))
        assertEquals(Triple("porter (un vêtement)", null, false), read("porter (un vêtement)"))
        assertEquals(Triple("se lever", null, false), read("se lever."))
        assertEquals(Gender.Feminine, ListedFrench.read("gare", "nf").gender)
        assertEquals(Gender.FemininePlural, ListedFrench.read("les lunettes").kept(Gender.Feminine))
    }

    @Test
    fun aFileIsReadInTheLettersItWasSavedIn() {
        val text = "élève = pupil\ncœur = heart"
        val windows = text.map { if (it == 'œ') 0x9C.toByte() else it.code.toByte() }.toByteArray()
        val wide = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.flatMap { listOf(it.code.toByte(), (it.code shr 8).toByte()) }.toByteArray()
        val narrow = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.flatMap { listOf((it.code shr 8).toByte(), it.code.toByte()) }.toByteArray()
        val marked = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.encodeToByteArray()
        for (bytes in listOf(text.encodeToByteArray(), marked, windows, wide, narrow)) assertEquals(ListFile.Read(text), ListFile.read(bytes, "words.txt"))
    }

    /** Excel for Mac saves a plain CSV file in the letters of Macs from before Unicode. */
    @Test
    fun aListInTheLettersOfOldMacsIsRead() {
        val text = "été;summer\nl’école;school\ngarçon;boy\nœuf;egg\nÀ bientôt;see you"
        val letters = mapOf('é' to 0x8E, '’' to 0xD5, 'ç' to 0x8D, 'œ' to 0xCF, 'À' to 0xCB, 'ô' to 0x99)
        val bytes = ByteArray(text.length) { (letters[text[it]] ?: text[it].code).toByte() }
        assertEquals(ListFile.Read(text.replace(';', '\t')), ListFile.read(bytes, "words.csv"))
    }

    @Test
    fun oneBrokenByteLeavesTheOtherLetters() {
        val bytes = "l’été = summer\n".repeat(40).encodeToByteArray() + 0xE9.toByte() + "cole = school".encodeToByteArray()
        val text = assertIs<ListFile.Read>(ListFile.read(bytes, "words.txt")).text
        assertEquals(40, text.lines().count { it == "l’été = summer" })
    }

    @Test
    fun aSpreadsheetsFileIsReadInColumns() {
        fun read(text: String, name: String = "words.csv") = assertIs<ListFile.Read>(ListFile.read(text.encodeToByteArray(), name))
        assertEquals("chat\tcat, tom\nchien\tdog", read("chat,\"cat, tom\"\r\nchien,dog\r\n").text)
        assertEquals("chat\tcat, tom\nchien\tdog", read("chat;cat, tom\nchien;dog").text)
        assertEquals("dire\tto say \"yes\"; to tell", read("dire,\"to say \"\"yes\"\"\nto tell\"").text)
        assertEquals("« oui \" non »\tx", read("« oui \" non »;x").text)
        assertEquals("chat\tcat", read("sep=;\nchat;cat").text)
        assertEquals("chat\tcat\nchien\tdog", read("chat|cat\nchien|dog").text)
        val named = read("Lesson,English,French\n1,cat,chat")
        assertEquals("French\tEnglish\nchat\tcat", named.text)
        assertEquals(1, named.leftOut)
        assertEquals("\"chat\tcat\nchien\tdog", read("\"chat\tcat\nchien\tdog", "words.tsv").text, "a mark that never closes")
    }

    @Test
    fun ankisExportsAreRead() {
        val own = "#separator:tab\n#html:true\n#columns:French\tEnglish\tDetails\tTags\n#tags column:4\ngare <i>(f.)</i>\tstation; stop\t<i>x</i>\touilearn word\n"
        val read = assertIs<ListFile.Read>(ListFile.table(own))
        assertEquals("gare (f.)\tstation; stop", read.text)
        assertEquals(1, read.leftOut)
        val other = "#separator:tab\n#html:true\n#guid column:1\n#notetype column:2\n#deck column:3\n#tags column:6\nab#c\tBasic\tFrench\tl&#39;&eacute;cole&nbsp;[sound:a.mp3]\t<div>school</div><div>class</div>\t\n"
        assertEquals("l'école\tschool; class", assertIs<ListFile.Read>(ListFile.table(other)).text)
        assertTrue(ListFile.isTable(own))
        assertFalse(ListFile.isTable("chat = cat"))
        assertFalse(ListFile.isTable("chat\tcat"))
    }

    @Test
    fun whatIsNoTextIsSaid() {
        assertEquals(ListFile.OtherKind, ListFile.read(byteArrayOf(0x50, 0x4B, 3, 4, 0, 0), "words.xlsx"))
        assertEquals(ListFile.OtherKind, ListFile.read(byteArrayOf(65, 0, 66), "words.txt"))
        for (code in listOf("{\\rtf1\\ansi chat = cat}", "<!DOCTYPE html><p>chat</p>", "<html><p>chat</p></html>")) assertEquals(ListFile.OtherKind, ListFile.read(code.encodeToByteArray(), "words.txt"), code)
        assertEquals(ListFile.Empty, ListFile.read(" \n".encodeToByteArray(), "words.txt"))
        assertEquals(ListFile.Empty, ListFile.read(ByteArray(0), "words.csv"))
        assertEquals(ListFile.TooLarge(ListFile.BYTES), ListFile.read(ByteArray(ListFile.BYTES + 1) { 65 }, "words.txt"))
    }

    @Test
    fun aSharedListIsToldFromATextToRead() {
        for (list in listOf("une valise\tsuitcase\nla gare\tstation", "chat = cat\nchien = dog\noiseau", "le chat\nle chien\nl’oiseau", "Français;Anglais\nchat;cat\nchien;dog")) assertTrue(WordList.isLikely(list), list)
        val poem = "Demain, dès l’aube, à l’heure où blanchit la campagne,\nJe partirai. Vois-tu, je sais que tu m’attends."
        for (text in listOf("une valise = suitcase", poem, "Bonjour !\nOn se voit demain.\nLéa", "Titre\n\n" + "Il était une fois un roi : il avait trois filles. ".repeat(4))) assertFalse(WordList.isLikely(text), text)
    }

    /** The two sides and the mark of each line, however the list got here. */
    private fun sides(text: String) = WordList.read(text).lines.map { listOfNotNull(it.first, it.second, it.mark) }

    @Test
    fun listsFromWordHaveTheirNumbersTakenOff() {
        val pair = listOf(listOf("une valise", "suitcase"))
        for (start in listOf("1.\t", "•\t", "● ", "○ ", "➢ ", "\uF0B7\t", "o\t", "  - ", "\t2) ", "1- ", "(1) ", "✔ ", "☑ ", "▪ ", "► ", "★ ", "\uF0FC\t", "[ ] ", "[x] ")) assertEquals(pair, sides(start + "une valise = suitcase"), start)
        assertEquals(pair, sides("3.\tune valise\tsuitcase"))
        assertEquals(listOf(listOf("o là là", "oh dear")), sides("o là là = oh dear"))
    }

    @Test
    fun theMarksThatProgramsMakeStandBetweenTheSides() {
        val pair = listOf(listOf("une valise", "suitcase"))
        for (mark in listOf(" --> ", " ==> ", " ➔ ", " ➜ ", " ⟶ ", " \uF0E0 ", "—", " − ", " ‒ ", " ― ", "|", "      ")) assertEquals(pair, sides("une valise${mark}suitcase"), mark)
        for (one in listOf("le rez-de-chaussée", "un deux–pièces", "tout  à fait")) assertEquals(1, sides(one).single().size, one)
    }

    @Test
    fun anEmptyCellIsNotTheOtherSide() {
        val list = WordList.read("la gare\tstation\n\ttrain")
        assertEquals(listOf(1), list.lines.map { it.number })
        assertEquals(listOf(2), list.errors.map { it.line })
        assertEquals(listOf(listOf("la gare", "station")), sides("\tla gare = station"), "an indent")
    }

    @Test
    fun commasStandBetweenTheSidesOfAWholeList() {
        assertEquals(listOf(listOf("une valise", "suitcase"), listOf("la gare", "station")), sides("une valise, suitcase\nla gare,station"))
        for (forms in listOf("beau, belle\nfou, folle", "école, l’\nvalise, une", "heureux, -euse\nsportif, -ive", "une valise, suitcase")) assertTrue(sides(forms).all { it.size == 1 }, forms)
        assertEquals(listOf("la gare", "station, stop"), sides("la gare = station, stop\nle train = train").first())
        assertEquals(listOf("table", "table"), sides("la gare, station\nle train, train\ntable, table").last())
    }

    @Test
    fun aKindBetweenTheSidesIsNotTheEnglish() {
        assertEquals(listOf(listOf("école", "school", "n.f.")), sides("école - n.f. - school"))
        assertEquals(listOf(listOf("gare", "station", "feminine")), sides("gare\tfeminine\tstation"))
        assertEquals(listOf(listOf("un verbe", "verb")), sides("un verbe = verb"))
        assertEquals(listOf(listOf("peut-être", "maybe - perhaps")), sides("peut-être - maybe - perhaps"))
    }

    @Test
    fun columnsOfNumbersAndGendersAreNotWords() {
        fun file(text: String) = assertIs<ListFile.Read>(ListFile.read(text.encodeToByteArray(), "a.csv"))
        // Rows that start with # are no comments, wherever they stand.
        assertEquals("gare\tstation\nquai\tplatform", file("#1,gare,station\n#2,quai,platform").text)
        assertEquals("gare\tstation", file("# My list, week 3\n#tags:unit 1\n#1,gare,station").text.lines().last())
        assertEquals(ListFile.Read("gare\tstation\tnf\ntrain\ttrain\tnm"), file("gare;nf;station\ntrain;nm;train"))
        assertEquals("gare\tstation\ntrain\ttrain", file("1;gare;station\n2;train;train").text)
        assertEquals("gare\tstation", file("gare;station;transport").text)
        assertEquals("Français\tAnglais\ngare\tstation\tf", file("Français;Genre;Anglais\ngare;f;station").text)
        assertEquals("20\tvingt", file("20;vingt").text)
        assertEquals("Mot\tTraduction\ngare\tstation", file("Mot;Définition;Traduction\ngare;lieu;station").text)
        assertEquals(listOf(listOf("gare"), listOf("quai")), sides("1\tgare\n2\tquai"))
        assertEquals(listOf(listOf("20", "vingt"), listOf("30", "trente")), sides("20\tvingt\n30\ttrente"))
    }

    @Test
    fun cellsCopiedWithTheirHeadingsAreReadLikeTheirFile() {
        assertTrue(ListFile.isTable("Unit\tFrench\tEnglish\n1\tgare\tstation"))
        assertTrue(ListFile.isTable("valise\t\"suitcase\ncase\"\ngare\tstation"))
        val read = assertIs<ListFile.Read>(ListFile.table("valise\t\"suitcase\ncase\"\ngare\tstation"))
        assertEquals("valise\tsuitcase; case\ngare\tstation", read.text)
        val pasted = assertIs<ListFile.Read>(ListFile.table("French\tEnglish\tm/f\ngare\tstation\tf\nquai\tplatform\tm")).text
        assertEquals("French\tEnglish\ngare\tstation\tf\nquai\tplatform\tm", pasted)
        assertFalse(ListFile.isTable(pasted + "\n"))
        // Written on in the field, the result must stay as it is typed.
        for (typed in listOf("French\tEnglish\ngare\t", "French\tEnglish\tn", "gare\t\"stat", read.text)) assertFalse(ListFile.isTable(typed), typed)
        assertEquals(listOf(listOf("gare", "station")), sides("Mot;Traduction\ngare;station"))
    }

    /** Working the separator out again for each of these lines took minutes. */
    @Test
    fun aListAfterThousandsOfCommentsIsReadAtOnce() {
        for (comment in listOf("#", "# une note", "#note", "#a, b")) {
            val text = (comment + "\n").repeat(30_000) + "chat;cat\n#jesuis;a hashtag\n".repeat(20_000)
            assertEquals(40_000, assertIs<ListFile.Read>(ListFile.table(text)).text.lines().size, comment)
        }
        assertEquals(ListFile.Empty, ListFile.table("#\n".repeat(200_000)))
    }
}
