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

package app.ouilearn.core.reading

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.PastedError
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class OwnTextFormTest {
    private val weekend = OwnText(
        title = "Une fin de semaine à Québec",
        titleEn = "A Weekend in Québec City",
        level = Level.A2,
        from = "Written for French 102",
        paragraphs = listOf(
            OwnParagraph("Samedi matin, notre classe a pris l’autobus pour Québec.", "On Saturday morning, our class took the bus to Québec City."),
            OwnParagraph("Il y avait de la glace sur l’eau !", "There was ice on the water!"),
            OwnParagraph("Le soir, tout le monde était fatigué."),
        ),
    )

    private val byHand = """
        OuiLearn-text:1:
        title | Une fin de semaine à Québec
        title in English | A Weekend in Québec City
        level | A2
        from | Written for French 102
        Samedi matin, notre classe a pris l’autobus pour Québec.
        en | On Saturday morning, our class took the bus to Québec City.
        Il y avait de la glace sur l’eau !
        en | There was ice on the water!
        Le soir, tout le monde était fatigué.
        :end
    """.trimIndent()

    private fun read(message: String) = OwnTextForm.read(message) as SharedText.Read

    private fun text(message: String): OwnText = read(message).also { assertEquals(emptyList(), it.errors, message) }.text!!

    private fun problems(message: String) = read(message).errors.map { it.line to it.problem }

    @Test
    fun aTextWrittenByHandIsRead() {
        assertEquals(weekend, text(byHand))
        assertEquals(weekend, text("Bonjour !\n\n```\n$byHand\n```\nIl y a une faute à la ligne 3."))
        assertEquals(weekend, text(byHand.replace("\n", "\r\n\r\n")))
        assertEquals(weekend, text(byHand.replace("OuiLearn-text", "OuiLearn–text").replace("level", "Level").replace("A2", "a2").replace("en |", "EN|").replace(":end", "**:end**")))
        assertEquals(weekend, text(byHand.lines().joinToString("\n") { "> > $it" }))
        assertEquals(weekend, text(byHand.lines().joinToString("\n") { ">".repeat(5_000) + it }))
        assertEquals(OwnText("Bonjour", listOf(OwnParagraph("Salut."))), text("OuiLearn-text:1:\ntitle | Bonjour\nSalut.\n:end"))
    }

    /** Messages people keep have to work for good. This is the first form that was sent. */
    @Test
    fun whatIsSentStaysTheSame() {
        val sent = """
            OuiLearn-text:1:
            title | Une fin de semaine à Québec
            title in English | A Weekend in Québec City
            level | A2
            from | Written for French 102
            fr | Samedi matin, notre classe a pris l’autobus pour Québec.
            en | On Saturday morning, our class took the bus to Québec City.
            fr | Il y avait de la glace sur l’eau !
            en | There was ice on the water!
            fr | Le soir, tout le monde était fatigué.
            :end
        """.trimIndent()
        assertEquals(sent, OwnTextForm.write(weekend))
        assertEquals(weekend, text(sent))
        assertEquals("level | A2", OwnTextForm.saved(weekend).lines()[1])
    }

    /** Email programs break long lines, put marks before them, and add empty ones. */
    @Test
    fun whatMessagesDoToLinesLeavesTheTextAsItWas() {
        val sent = OwnTextForm.write(weekend)
        fun wrapped(width: Int) = sent.lines().flatMap { line ->
            val out = mutableListOf("")
            for (word in line.split(' ')) if (out.last().isNotEmpty() && out.last().length + word.length >= width) out += word else out[out.lastIndex] = "${out.last()} $word".trim()
            out
        }
        for (width in listOf(30, 40, 72)) {
            assertEquals(weekend, text(wrapped(width).joinToString("\n")), "$width")
            assertEquals(weekend, text(wrapped(width).joinToString("\r\n") { "> $it" }), "$width")
            assertEquals(weekend, text(wrapped(width).joinToString("\n\n")), "$width")
        }
        assertEquals(weekend, text(sent.replace(" ", " \u200B").replace("fr |", "\u202Afr\u00A0|\u202C")))
    }

    /** Whatever the learner has in a text comes back from a message and from a note as it was. */
    @Test
    fun noBreakSpacesInTheFormAreSpaces() {
        val message = "OuiLearn-text:1:\ntitle | Chez nous\ntitle in English | At home\nlevel | A2\nfr | Il neige.\nen | It’s snowing.\n:end"
        for (space in "\u00A0\u202F\u2009") {
            val read = text(message.replace(' ', space))
            assertEquals(listOf("At${space}home", "Il${space}neige."), listOf(read.titleEn, read.paragraphs.single().fr))
            assertEquals(Level.A2, read.level)
        }
    }

    @Test
    fun marksAnEmailProgramChangedMakeNoOtherText() {
        val sent = text("OuiLearn-text:1:\ntitle | Chez nous\nfr | « Il neige ! », dit-elle. J’attends.\nen | “It’s snowing!” she says. I’m waiting.\n:end")
        val plain = text("OuiLearn-text:1:\ntitle | Chez nous\nfr | «\u00A0Il neige\u202F!\u00A0», dit-elle. J'attends.\nen | \"It's snowing!\" she says. I'm waiting.\n:end")
        assertTrue(sent.samePartsAs(plain))
        assertFalse(sent.samePartsAs(text("OuiLearn-text:1:\ntitle | Chez nous\nfr | « Il neige ! », dit-elle. J’attend.\nen | “It’s snowing!” she says. I’m waiting.\n:end")))
    }

    @Test
    fun anyTextComesBackTheSame() {
        val random = Random(20261222)
        val bits = listOf("Le chat", "dort.", "|", "en |", "fr | non", "level | B3", "title | x", ":end", "« Oui ! »", "Lundi | 8 h", "👩‍🏫", "l’été", "> cité", "OuiLearn", "-", "…")
        fun line() = List(random.nextInt(1, 6)) { bits.random(random) }.joinToString(" ")
        fun part() = List(random.nextInt(1, 4)) { line() }.joinToString("\n")
        repeat(2_000) {
            val text = OwnText(
                title = line().take(OwnText.TITLE),
                paragraphs = List(random.nextInt(1, 6)) { OwnParagraph(part(), part().takeIf { random.nextBoolean() }) },
                titleEn = line().take(OwnText.TITLE).takeIf { random.nextBoolean() },
                level = Level.entries.random(random).takeIf { random.nextBoolean() },
                from = line().takeIf { random.nextBoolean() },
            )
            assertEquals(text, text(OwnTextForm.write(text)))
            assertEquals(text, OwnTextForm.ofSaved(text.title, OwnTextForm.saved(text)))
        }
    }

    @Test
    fun eachLineThatIsWrongIsNamedWithItsNumber() {
        val wrong = """
            OuiLearn-text:1:
            title | Une fin de semaine à Québec
            title in English | A Weekend in Québec City
            level | B3
            from | Written for French 102
            en | A weekend with our class.
            Samedi matin, notre classe a pris l’autobus pour Québec.
            en | On Saturday morning, our class took the bus to Québec City.

            picture | the old town
            Il y avait de la glace sur l’eau !
            en | There was ice on the water!
            Le soir, tout le monde était fatigué.
        """.trimIndent()
        val read = read("Voici le texte :\n$wrong\n\n")
        assertEquals(
            listOf(
                PastedError(4, "level | B3", TextProblem.NoSuchLevel("B3")),
                PastedError(6, "en | A weekend with our class.", TextProblem.EnglishAlone),
                PastedError(10, "picture | the old town", TextProblem.NoSuchWord("picture")),
                PastedError(13, "Le soir, tout le monde était fatigué.", TextProblem.NoEnd),
            ),
            read.errors,
        )
        assertEquals(weekend.copy(level = null), read.text)
    }

    /** With `fr |` on the paragraphs too, a word the form doesn't have isn't taken for French that was broken off. */
    @Test
    fun anUnknownWordIsAlwaysNamed() {
        val sent = OwnTextForm.write(weekend).lines()
        val at = sent.indexOfLast { it.startsWith("fr |") }
        val read = read((sent.take(at) + "question | Où va la classe" + "le samedi ?" + "| Et après ?" + sent.drop(at)).joinToString("\n"))
        assertEquals(listOf(PastedError(at + 1, "question | Où va la classe le samedi ? | Et après ?", TextProblem.NoSuchWord("question"))), read.errors)
        assertEquals(weekend, read.text)
    }

    @Test
    fun aHeadingIsToldFromASentence() {
        assertEquals(OwnParagraph("Mon titre", "My title"), OwnTextForm.headingOf("Mon titre\n\nen | My title\n\nLe texte."))
        assertEquals(OwnParagraph("Mon titre", "My title"), OwnTextForm.headingOf("Mon titre\nen | My title\n\nLe texte."))
        assertEquals(OwnParagraph("Notes sur Gabrielle Roy"), OwnTextForm.headingOf("\nNotes sur Gabrielle Roy\n\nElle est née au Manitoba."))
        val none = listOf(
            "", "Bonjour", "Bonjour\n\n", "Notes\nElle est née au Manitoba.", "Elle est née.\n\nElle a écrit.", "Tu viens ?\n\nOui.", "Salut,\n\nÇa va ?",
            "Un vers\nUn autre\n\nLa suite", "en | Hello\n\nBonjour", "Mon titre\n\nen | My title", "Mon titre\nen | My title\nLe texte.\n\nLa suite", "Mon titre\n\nen | ${"word ".repeat(26)}\n\nLe texte.", "${"mot ".repeat(26)}fin\n\nLa suite",
        )
        for (field in none) assertNull(OwnTextForm.headingOf(field), field)
    }

    @Test
    fun whatIsMissingTwiceOrTooLongIsSaid() {
        val start = "OuiLearn-text:1:\n"
        assertEquals(listOf(1 to TextProblem.NoTitle), problems("${start}Salut tout le monde.\n:end"))
        assertEquals("Salut tout le monde.", read("${start}Salut tout le monde.\n:end").text?.title)
        assertEquals(listOf<Pair<Int?, TextProblem>>(null to TextProblem.NoFrench), problems("${start}title | Vide\n:end"))
        assertNull(read("${start}title | Vide\n:end").text)
        assertEquals(listOf(3 to TextProblem.Twice("title")), problems("${start}title | Un\ntitle | Deux\nSalut.\n:end"))
        assertEquals("Un", read("${start}title | Un\ntitle | Deux\nSalut.\n:end").text?.title)
        assertEquals(listOf(5 to TextProblem.EnglishAlone), problems("${start}title | Un\nSalut.\nen | Hi.\nen | Hello.\n:end"))
        // The English of a line that couldn't be used isn't put under the French before it.
        assertEquals(listOf(4, 5), problems("${start}title | Un\nSalut.\nimage | a\nen | Hello.\n:end").map { it.first })
        val long = "mot ".repeat(30).trim()
        val cut = read("${start}title | $long\ntitle in English | $long\nfrom | ${"x".repeat(201)}\nSalut.\n:end")
        assertEquals(listOf(TextProblem.LineTooLong("title", 119, 100), TextProblem.LineTooLong("title in English", 119, 100), TextProblem.LineTooLong("from", 201, 200)), cut.errors.map { it.problem })
        assertTrue(cut.text!!.title.length <= OwnText.TITLE && cut.text.title.endsWith("mot…"))
        assertNull(cut.text.titleEn)
        assertNull(cut.text.from)
    }

    /** A French line with a stroke in it isn't an instruction unless it begins like one. */
    @Test
    fun aStrokeFurtherOnIsPartOfTheText() {
        val line = "Le train part à huit heures du matin | quai numéro 4"
        assertEquals(listOf(OwnParagraph(line), OwnParagraph("8 h | départ")), text("OuiLearn-text:1:\ntitle | Le train\n$line\n8 h | départ\n:end").paragraphs)
    }

    @Test
    fun aTextHasAsManyCharactersAsANote() {
        fun message(letters: Int) = "OuiLearn-text:1:\ntitle | Long\n${"a".repeat(letters)}\n:end"
        assertEquals(OwnText.LENGTH - 5, text(message(OwnText.LENGTH - 5)).paragraphs.single().fr.length)
        val over = read(message(OwnText.LENGTH))
        assertNull(over.text)
        assertEquals(listOf<TextProblem>(TextProblem.TooLong(OwnText.LENGTH + 5)), over.errors.map { it.problem })
        val took = measureTime {
            for (huge in listOf(message(1_000_000), "\n".repeat(600_000) + message(3), "> ".repeat(400_000), "a|\n".repeat(200_000), "OuiLearn-text:1:\n".repeat(200_000), "OuiLearn-text:1:\nfr | a\n" + "b\n".repeat(90_000))) OwnTextForm.read(huge)
            OwnTextForm.ofField("x\n\n" + "a\n".repeat(140_000), joined = true)
            assertEquals(12, OwnTextForm.readAll("OuiLearn-text:1:\nfr | a\n".repeat(200_000), 12).size)
        }
        assertTrue(took < 20.seconds, "$took")
    }

    @Test
    fun aMessageWithoutATextOrWithALaterFormIsToldApart() {
        assertEquals(SharedText.None, OwnTextForm.read(""))
        assertEquals(SharedText.None, OwnTextForm.read("My OuiLearn text: Bonjour"))
        assertEquals(SharedText.Newer, OwnTextForm.read("OuiLearn-text:2:\ntitle | Bonjour\n:end"))
        assertFalse(OwnTextForm.isIn("OuiLearn-routine:1:abc:end"))
        assertFalse(OwnTextForm.isIn("OuiLearn: text:1:\nfr | Bonjour\n:end"))
        assertTrue(OwnTextForm.isIn("OuiLearn – text:1:\nfr | Bonjour\n:end"))
    }

    @Test
    fun allTheTextsOfAMessageAreRead() {
        val second = weekend.copy(title = "Un autre")
        val message = "OuiLearn-routine:1:abc:end\n\n${OwnTextForm.write(weekend)}\n\n${OwnTextForm.write(second)}"
        assertEquals(listOf(weekend, second), OwnTextForm.readAll(message, 12).map { (it as SharedText.Read).text })
        // Cut off, the first is whole still.
        val cut = OwnTextForm.readAll(message.dropLast(20), 12).map { it as SharedText.Read }
        assertEquals(listOf(0, 1), cut.map { it.errors.size })
    }

    /** Someone can have changed the note in a version that shows it as one. */
    @Test
    fun aSavedTextThatWasChangedLosesNoWords() {
        val text = OwnTextForm.ofSaved("Titre", "level | B9\nbonjour\npicture | un\nen | seul\nen | deux\nfr | Salut")
        val all = text.paragraphs.joinToString("\n") { listOfNotNull(it.fr, it.en).joinToString("\n") }
        for (word in listOf("B9", "bonjour", "un", "seul", "deux", "Salut")) assertTrue(word in all, word)
        assertEquals(OwnText("Titre", listOf(OwnParagraph("Titre"))), OwnTextForm.ofSaved("Titre", ""))
        assertEquals("bonjour", OwnTextForm.ofSaved("", "bonjour").title)
    }

    @Test
    fun pastedFrenchHasAParagraphForEachPart() {
        fun parts(field: String) = OwnTextForm.ofField(field, joined = true).map { it.fr }
        assertEquals(listOf("Bonjour !", "Ça va ?"), parts("\n\nBonjour !\r\nÇa va ?\n"))
        assertEquals(listOf("Un vers\nUn autre", "La suite"), parts("Un vers\nUn autre\n\n\nLa suite"))
        val first = "Nous avons marché longtemps dans la vieille ville, et nous avons"
        assertEquals(listOf("$first visité un musée.", "Après, on a mangé."), parts("$first\nvisité un musée.\nAprès, on a mangé."))
        assertEquals(listOf("le chat", "la souris"), parts("le chat\nla souris"))
        assertEquals(emptyList(), parts(" \n\u200B\n"))
    }

    /** One empty line somewhere doesn't change how the lines above are read. */
    @Test
    fun frenchAndEnglishTakeTurnsWithOrWithoutEmptyLines() {
        val pairs = listOf(OwnParagraph("Le chat dort.", "The cat sleeps."), OwnParagraph("Le chien court.", "The dog runs."), OwnParagraph("Il pleut.", "It rains."))
        val field = "Le chat dort.\nen | The cat sleeps.\nLe chien court.\nen | The dog runs.\nIl pleut.\nen | It rains."
        for (joined in listOf(true, false)) {
            assertEquals(pairs, OwnTextForm.ofField(field.replace("runs.\n", "runs.\n\n"), joined))
        }
        assertEquals(pairs, OwnTextForm.ofField(field, joined = true))
        assertEquals(listOf(OwnParagraph("Un vers", "A line\nAnother")), OwnTextForm.ofField("Un vers\nen | A line\nen | Another\n", joined = false))
        val unfinished = OwnTextForm.ofField("Un vers\nen | A line\nen |\n\nUn autre\nen | One\nen |\nen | More", joined = false)
        assertEquals(listOf(OwnParagraph("Un vers", "A line"), OwnParagraph("Un autre", "One\nMore")), unfinished)
        assertEquals(unfinished, OwnTextForm.ofSaved("Vers", OwnTextForm.saved(OwnText("Vers", unfinished))).paragraphs)
    }

    @Test
    fun aTextIsTheSameAfterTheFieldItIsChangedIn() {
        val verse = weekend.copy(paragraphs = weekend.paragraphs + OwnParagraph("Mignonne, allons voir si la rose qui ce matin avait\ndéclose", "Darling,\nlet us see"))
        assertEquals(verse.paragraphs, OwnTextForm.ofField(OwnTextForm.toField(verse), joined = false))
    }

    /** One paragraph with line breaks has no empty line to tell it by, and its English must not turn into French. */
    @Test
    fun aTextOfOneParagraphIsTheSameAfterItsField() {
        for (one in listOf(OwnParagraph("Un vers\nUn autre"), OwnParagraph("Un vers\nUn autre", "A line\nAnother"), OwnParagraph("Un vers", "A line\nAnother"))) {
            assertEquals(listOf(one), OwnTextForm.ofField(OwnTextForm.toField(weekend.copy(paragraphs = listOf(one))), joined = false))
        }
        assertEquals(listOf(OwnParagraph("a\nb"), OwnParagraph("c")), text("OuiLearn-text:1:\ntitle | Vers\nfr | a\n|\n| b\nfr | c\n:end").paragraphs)
    }

    /** The errors that go back to whoever wrote a text name its first line, and so can the text itself. */
    @Test
    fun theFirstLineCanBeNamedInASentence() {
        val errors = "OuiLearn couldn’t use 1 thing in this text. Line 1 is “OuiLearn-text:1:”.\n\nLine 4: level | B3\nB3 isn’t a level."
        assertEquals(weekend, text("$errors\n\nVoici :\n\n$byHand"))
        val named = weekend.copy(paragraphs = listOf(OwnParagraph("Écrivez OuiLearn-text:1: en haut.\nOuiLearn-text:1: est la première ligne.")))
        assertEquals(named, text(OwnTextForm.write(named)))
        assertEquals(listOf(named, weekend), OwnTextForm.readAll(OwnTextForm.write(named) + "\n" + byHand, 12).map { (it as SharedText.Read).text })
        // Where nothing better is there, it still counts.
        assertEquals(weekend, text("Voici : $byHand"))
        assertEquals(listOf("Bonjour.", "Salut."), text("OuiLearn-text:1: Bonjour.\ntitle | Un\nSalut.\n:end").paragraphs.map { it.fr })
    }

    /** Word, PDFs, and Macs have line ends, letters, and accents of their own. */
    @Test
    fun whatOtherProgramsWriteIsReadAsFrench() {
        fun parts(field: String) = OwnTextForm.ofField(field, joined = true).map { it.fr }
        assertEquals(listOf("Un vers", "Un autre", "La fin"), parts("Un vers\u000BUn autre\u0085La fin"))
        assertEquals(listOf("La page un", "La page deux"), parts("La page un\r\n\u000CLa page deux"))
        assertEquals(listOf("L’école en\u00A0: face"), parts("L’école  en\u00A0\u202F: face"))
        assertEquals(listOf("Bonjour à tous."), parts("Bonjour" + " ".repeat(20_000) + "à \t tous."))
        assertEquals(listOf("L’élève a enfin peut-être fini."), parts("L’e\u0301le\u0300ve a en\uFB01n peut\u2011être fini."))
    }

    @Test
    fun aMessageFullOfErrorsNamesTheFirst() {
        val read = read("OuiLearn-text:1:\ntitle | Mots\nBonjour.\n" + "mot | word\n".repeat(200) + ":end")
        val errors = read.errors
        assertEquals(200, read.wrong)
        assertEquals(51, errors.size)
        assertEquals(4, errors.first().line)
        assertEquals(PastedError(null, "", TextProblem.More(150)), errors.last())
        assertTrue(read("OuiLearn-text:1:\ntitle | ${"mot ".repeat(5_000)}\nBonjour.\n:end").errors.single().at.length <= 300)
    }

    /** A learner who goes back to this version, or has it on one device, loses nothing by changing a text here. */
    @Test
    fun whatALaterVersionSavedStaysWithTheText() {
        val saved = "level | A2\nfr | Ils sont partis.\n| Loin.\n+ question | Où sont-ils ?\n| Dites-le.\n+ answer | Loin.\nen | They left.\nfr | Fin."
        val text = OwnTextForm.ofSaved("Un", saved)
        assertEquals(listOf(OwnParagraph("Ils sont partis.\nLoin.", "They left."), OwnParagraph("Fin.")), text.paragraphs)
        assertEquals(listOf("+ question | Où sont-ils ?\n| Dites-le.", "+ answer | Loin."), text.later)
        assertEquals(text, OwnTextForm.ofSaved("Un", OwnTextForm.saved(text)))
        assertTrue(OwnTextForm.saved(text).endsWith("fr | Fin.\n+ question | Où sont-ils ?\n| Dites-le.\n+ answer | Loin."))
        // A message of this form can't say it.
        assertEquals(text.copy(later = emptyList()), read(OwnTextForm.write(text)).text)
        // The learner's own words are never taken for such a line.
        val plus = OwnText("Un", listOf(OwnParagraph("+ deux | trois\n+ quatre | cinq", "+ six | seven")))
        assertEquals(plus, OwnTextForm.ofSaved("Un", OwnTextForm.saved(plus)))
    }

    /** What an email program broke off a line that can't be used belongs to that line, and is no French. */
    @Test
    fun theRestOfAWrongLineGoesWithIt() {
        val read = read("OuiLearn-text:1:\ntitle | Un\nen | Hello to all\nof you.\nfr | Salut.\n:end")
        assertEquals(listOf(PastedError(3, "en | Hello to all of you.", TextProblem.EnglishAlone)), read.errors)
        assertEquals(listOf(OwnParagraph("Salut.")), read.text?.paragraphs)
    }

    @Test
    fun whatIsShownOnTheLibraryPagesLeavesNothingMadeUp() {
        val reading = weekend.asReading("note-1")
        assertEquals(weekend, reading.own)
        assertEquals(1, reading.minutes)
        assertFalse(reading.paged)
        assertEquals(weekend.paragraphs.map { it.fr }, reading.paragraphs.map { it.fr })
    }

    /** Pasted from a page that lost its line breaks, a whole text can be one paragraph. */
    @Test
    fun aVeryLongParagraphIsShownInPartsThatEndWithASentence() {
        val sentence = "Mme Tremblay habite rue St. Paul depuis dix ans."
        val whole = OwnParagraph(List(400) { sentence }.joinToString(" "), "All of it")
        val shown = OwnText("Un", listOf(OwnParagraph("Court.", "Short."), whole)).asReading("note-1").paragraphs
        assertEquals(ReadingParagraph("Court.", "Short."), shown.first())
        val parts = shown.drop(1)
        assertTrue(parts.all { it.fr.length <= 3_000 && it.fr.startsWith("Mme") && it.fr.endsWith("ans.") })
        assertEquals(whole.fr, parts.joinToString(" ") { it.fr })
        assertEquals("All of it", parts.last().en)
        assertTrue(parts.dropLast(1).all { it.en.isEmpty() })

        val noEnd = OwnText("Un", listOf(OwnParagraph("a".repeat(40_000)))).asReading("note-1").paragraphs
        assertEquals(40_000, noEnd.sumOf { it.fr.length })
        val emoji = OwnText("Un", listOf(OwnParagraph("a" + "\uD83D\uDE00".repeat(5_000)))).asReading("note-1").paragraphs
        assertTrue(emoji.none { it.fr.first().isLowSurrogate() || it.fr.last().isHighSurrogate() })
        val shouts = OwnText("Un", listOf(OwnParagraph(List(900) { "oui\u00A0!" }.joinToString(" ").replace("! o", "!, o")))).asReading("note-1").paragraphs
        assertTrue(shouts.size > 1 && shouts.none { it.fr.startsWith("!") })
        val verse = List(200) { "Au clair de la lune, mon ami Pierrot" }.joinToString("\n")
        assertEquals(verse, OwnText("Un", listOf(OwnParagraph(verse))).asReading("note-1").paragraphs.joinToString("\n") { it.fr })
    }
}
