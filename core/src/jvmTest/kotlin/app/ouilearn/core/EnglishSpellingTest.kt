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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class EnglishSpellingTest {
    private fun us(t: String) = EnglishSpelling.convert(t, EnglishVariant.US)
    private fun ca(t: String) = EnglishSpelling.convert(t, EnglishVariant.Canada)
    private fun uk(t: String) = EnglishSpelling.convert(t, EnglishVariant.UK)

    @Test
    fun eachVariantGetsItsSpelling() {
        assertEquals("The color of the theater, organized and traveled.", us("The colour of the theatre, organised and travelled."))
        assertEquals("The colour of the theatre, organized and travelled.", ca("The color of the theater, organised and traveled."))
        assertEquals("The colour of the theatre, organised and travelled.", uk("The color of the theater, organized and traveled."))
        assertEquals("Favourite neighbours analyse it", uk("Favorite neighbors analyze it"))
        assertEquals("gray pajamas, aluminum, judgment", us("grey pyjamas, aluminium, judgement"))
        assertEquals("grey pyjamas, aluminum, judgment", ca("gray pajamas, aluminium, judgement"))
    }

    @Test
    fun medicalAndRareWordsGetTheirSpelling() {
        assertEquals("oedema, haemoglobin, paediatrics, septicaemia", uk("edema, hemoglobin, pediatrics, septicemia"))
        assertEquals("edema, hemoglobin, pediatrics, septicemia", us("oedema, haemoglobin, paediatrics, septicaemia"))
        assertEquals("edema, hemoglobin, mollusc, dishonour", ca("oedema, haemoglobin, mollusk, dishonor"))
        assertEquals("to distil, to instil, tranquillity, discoloured", uk("to distill, to instill, tranquility, discolored"))
        assertEquals("to distill, to instill, tranquility, discolored", us("to distil, to instil, tranquillity, discoloured"))
        assertTrue(EnglishSpelling.sameAnswer("palaeontologist", "paleontologist"))
        assertEquals("a misdemeanor, fecal matter", us("a misdemeanour, faecal matter"))
        assertTrue(EnglishSpelling.sameAnswer("misdemeanor", "misdemeanour"))
        assertEquals("defencemen", uk("defensemen"))
    }

    @Test
    fun caseIsKept() {
        assertEquals("Colour", uk("Color"))
        assertEquals("COLOUR", uk("COLOR"))
    }

    @Test
    fun wordsWithOtherMeaningsOnlyChangeOneWay() {
        // A cheque is a check in the US, but a check isn't always a cheque.
        assertEquals("a check", us("a cheque"))
        assertEquals("to check", uk("to check"))
        assertEquals("a tire", ca("a tyre"))
        assertEquals("to tire", uk("to tire"))
        assertEquals("to practice", us("to practise"))
        assertEquals("practice", uk("practice"))
        assertEquals("a TV program", us("a TV programme"))
        assertEquals("a gas meter", uk("a gas meter"))
        assertEquals("Also spelled emoji.", us("Also spelt emoji."))
        assertEquals("It's spelled with an s.", ca("It's spelt with an s."))
        assertEquals("It's spelt with an s.", uk("It's spelt with an s."))
        assertEquals("It's spelled with an s.", uk("It's spelled with an s."))
        assertEquals("She learned it whole and spilled the chili.", us("She learnt it whole and spilt the chilli."))
        assertEquals("She learnt it whole and spilt the chilli.", uk("She learnt it whole and spilt the chilli."))
        assertEquals("to inquire at the annex", ca("to enquire at the annexe"))
        assertEquals("to inquire at the annex", uk("to inquire at the annex"))
        // "analyses" is also a plural noun.
        assertEquals("analyses", us("analyses"))
    }

    @Test
    fun frenchIsLeftAlone() {
        assertEquals("« le centre » means the center", us("« le centre » means the centre"))
        assertEquals("near le centre commercial", us("near le centre commercial"))
        assertEquals("une civilisation", us("une civilisation"))
        assertEquals("(s'évaporer) to evaporate", uk("(s'évaporer) to evaporate"))
    }

    @Test
    fun wordsThatAreNotVariantsAreKept() {
        listOf("advise", "surprise", "exercise", "comprise", "humorous", "honorary", "glamour", "rigorous", "meter", "order", "four", "your")
            .forEach { assertEquals(it, us(it)); assertEquals(it, uk(it)) }
    }

    @Test
    fun answersMatchAcrossVariants() {
        assertTrue(EnglishSpelling.sameAnswer("colour", "color"))
        assertTrue(EnglishSpelling.sameAnswer("to organise", "to organize"))
        assertTrue(EnglishSpelling.sameAnswer("lift", "elevator"))
        assertTrue(EnglishSpelling.sameAnswer("the lorry", "truck"))
        assertTrue(EnglishSpelling.sameAnswer("courgette", "zucchini"))
        assertTrue(EnglishSpelling.sameAnswer("fall", "autumn"))
        assertTrue(EnglishSpelling.sameAnswer("flat", "apartment"))
        assertTrue(EnglishSpelling.sameAnswer("driving licence", "driver's license"))
        // A regional word with other meanings is not taken for its pair when it is the answer.
        assertFalse(EnglishSpelling.sameAnswer("apartment", "flat"))
        assertFalse(EnglishSpelling.sameAnswer("elevator", "lift"))
        assertFalse(EnglishSpelling.sameAnswer("autumn", "fall"))
        assertFalse(EnglishSpelling.sameAnswer("colour", "flavor"))
    }

    @Test
    fun britishWordsForMailCornAndHireAreRightAnswers() {
        listOf("post" to "mail", "corn" to "sweetcorn", "hire" to "rental", "mister" to "mr", "mr" to "mister").forEach { (typed, accepted) ->
            assertTrue(EnglishSpelling.sameAnswer(typed, accepted), "$typed for $accepted")
        }
        // A post is also a stake, a corn also grows on a foot, and to hire is also to take on staff.
        listOf("mail" to "post", "sweetcorn" to "corn", "rental" to "hire").forEach { (typed, accepted) ->
            assertFalse(EnglishSpelling.sameAnswer(typed, accepted), "$typed for $accepted")
        }
    }

    @Test
    fun anyMoreIsOneWordOrTwo() {
        assertTrue(EnglishSpelling.sameAnswer("i'm not hungry anymore", "i'm not hungry any more"))
        assertTrue(EnglishSpelling.sameAnswer("not any more", "not anymore"))
        assertFalse(EnglishSpelling.sameAnswer("any moreover", "anymoreover"))
    }

    @Test
    fun anyMoreIsShownAsOneWordOutsideTheUk() {
        val text = "I'm not hungry any more."
        assertEquals(text, EnglishSpelling.convert(text, EnglishVariant.UK))
        assertEquals("I'm not hungry anymore.", EnglishSpelling.convert(text, EnglishVariant.US))
        assertEquals("I'm not hungry anymore.", EnglishSpelling.convert(text, EnglishVariant.Canada))
        // A comparison keeps two words.
        val comparison = "I don't like it any more than you do."
        assertEquals(comparison, EnglishSpelling.convert(comparison, EnglishVariant.US))
    }

    @Test
    fun everythingAroundAChangedWordIsKept() {
        assertEquals("A gray × color, « le gris grey » GRAY; café (color)", us("A grey × colour, « le gris grey » GREY; café (colour)"))
        assertEquals("« grey, to the end", us("« grey, to the end"))
        assertEquals("s'évaporer, œcolour, a", us("s'évaporer, œcolour, a"))
        assertEquals("Gray anymore at 7:30 p.m., gray", us("Grey any more at 7.30 p.m., grey"))
    }

    @Test
    fun englishFieldsOfContentAreConverted() {
        val json = """{"title":"Colours","title_fr":"Les couleurs","items":[{"en":"grey","fr":"gris"}],"tip":"« centre » is centre"}"""
        val out = EnglishSpelling.convertJson(json, setOf("title", "en", "tip"), EnglishVariant.US)
        assertEquals("""{"title":"Colors","title_fr":"Les couleurs","items":[{"en":"gray","fr":"gris"}],"tip":"« centre » is center"}""", out)
    }

    @Test
    fun countriesPickTheirSpelling() {
        assertEquals(EnglishVariant.Canada, EnglishVariant.forCountry("CA"))
        assertEquals(EnglishVariant.US, EnglishVariant.forCountry("us"))
        assertEquals(EnglishVariant.UK, EnglishVariant.forCountry("GB"))
        assertEquals(EnglishVariant.UK, EnglishVariant.forCountry("AU"))
        assertEquals(EnglishVariant.US, EnglishVariant.forCountry(""))
    }

    @Test
    fun chemistryAndMoultingFollowTheVariant() {
        assertEquals("sulfuric acid, sulfide, sulfur", us("sulphuric acid, sulphide, sulphur"))
        assertEquals("sulphurous", uk("sulfurous"))
        assertEquals("sulphur", EnglishSpelling.convert("sulfur", EnglishVariant.Canada))
        assertEquals("molting", us("moulting"))
        assertEquals("to moult", uk("to molt"))
        assertEquals("moulting", EnglishSpelling.convert("molting", EnglishVariant.Canada))
        assertEquals("analyzer, breathalyzer", us("analyser, breathalyser"))
        assertEquals("analyser", uk("analyzer"))
        assertEquals("analyzer", EnglishSpelling.convert("analyser", EnglishVariant.Canada))
        assertEquals("to aromatize, to tenderize", us("to aromatise, to tenderise"))
        assertEquals("to aromatise", uk("to aromatize"))
        assertEquals("appetizer, to reorganize, crystallized", us("appetiser, to reorganise, crystallised"))
        assertEquals("hand sanitiser, unionised", uk("hand sanitizer, unionized"))
        assertTrue(EnglishSpelling.sameAnswer("to amortise", "to amortize"))
        // French in guillemets stays French.
        assertEquals("« Moult », an old word for many", us("« Moult », an old word for many"))
        assertTrue(EnglishSpelling.sameAnswer("sulfuric", "sulphuric"))
        assertTrue(EnglishSpelling.sameAnswer("analyzer", "analyser"))
        assertTrue(EnglishSpelling.sameAnswer("to molt", "to moult"))
    }

    @Test
    fun aTimeIsWrittenAsTheVariantWritesIt() {
        val british = "Open 8.30 a.m. to 6.30 p.m., 1.81 metres from the door."
        assertEquals(british, uk(british))
        assertEquals("Open 8:30 a.m. to 6:30 p.m., 1.81 meters from the door.", us(british))
        assertEquals("The train leaves at 7:30 p.m.", EnglishSpelling.convert("The train leaves at 7.30 p.m.", EnglishVariant.Canada))
    }

    @Test
    fun aTimeCountsHoweverItIsWritten() {
        val train = Entry("t1", EntryType.Sentence, Level.A2, "Le train part à dix-neuf heures trente.", listOf("The train leaves at 7.30 p.m."))
        listOf("The train leaves at 7.30 p.m.", "the train leaves at 7:30 pm", "The train leaves at 7:30PM.").forEach {
            assertEquals(Verdict.Correct, AnswerChecker().checkEnglish(it, train).verdict, it)
        }
        val shop = Entry("t2", EntryType.Sentence, Level.A2, "La boutique ferme à dix-huit heures.", listOf("The shop closes at 6 p.m."))
        assertEquals(Verdict.Correct, AnswerChecker().checkEnglish("The shop closes at 6pm", shop).verdict)
        assertTrue(AnswerChecker().checkEnglish("The shop closes at 6 a.m.", shop).verdict != Verdict.Correct)
    }

    @Test
    fun typedAnswersInAnyVariantCount() {
        val entry = Entry("t1", EntryType.Word, Level.A1, "la couleur", listOf("colour"))
        val checker = AnswerChecker()
        assertEquals(Verdict.Correct, checker.checkEnglish("color", entry).verdict)
        for (typed in listOf("colourblind", "colorblind", "color-blind")) assertEquals(Verdict.Correct, checker.checkEnglish(typed, entry.copy(en = listOf("colour-blind"))).verdict, typed)
        assertEquals(Verdict.Correct, checker.checkEnglish("the colour", entry).verdict)
        assertEquals(Verdict.Close, checker.checkEnglish("colr", entry).verdict)
        val truck = Entry("t2", EntryType.Word, Level.A1, "le camion", listOf("lorry"))
        assertEquals(Verdict.Correct, checker.checkEnglish("truck", truck).verdict)
    }

    @Test
    fun browseFindsAnySpelling() {
        val text = "la couleur | colour"
        assertTrue(app.ouilearn.core.text.BrowseSearch("color").matches(text))
        assertEquals(1, app.ouilearn.core.text.BrowseSearch("color").rank(text))
        assertTrue(app.ouilearn.core.text.BrowseSearch("couleur").matches(text))
        assertTrue(app.ouilearn.core.text.BrowseSearch("colors").matches(text))
        assertFalse(app.ouilearn.core.text.BrowseSearch("colorful").matches(text))
    }

    @Test
    fun wordsOfTheDeckGetTheirSpelling() {
        assertEquals("to synchronise, to sterilise, recognisable, tranquilliser", uk("to synchronize, to sterilize, recognizable, tranquilizer"))
        assertEquals("to synchronize, to sterilize, recognizable, tranquilizer", us("to synchronise, to sterilise, recognisable, tranquilliser"))
        assertEquals("behavioral, unfavorable, amphitheater, disheveled, to enthrall", us("behavioural, unfavourable, amphitheatre, dishevelled, to enthral"))
        assertEquals("behavioural, unfavourable, amphitheatre, dishevelled, to enthral", uk("behavioral, unfavorable, amphitheater, disheveled, to enthrall"))
        assertEquals("arbour, arborist", uk("arbor, arborist"))
        assertEquals("supercenter", us("supercentre"))
        assertEquals("supercentre", uk("supercenter"))
        // French verbs end the same way.
        assertEquals("(se volatiliser) to vanish", us("(se volatiliser) to vanish"))
        assertEquals("s'organiser", us("s'organiser"))
    }

    /**
     * A word in -ize whose stem isn't in the list would stay American in British English, and one in -ise
     * British in American English. French verbs end in -iser, so those are left out.
     */
    @Test
    fun everyWordInIzeOfTheContentHasBothSpellings() {
        val content = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck") }.first { File(it, "core.json").isFile }
        val missing = sortedSetOf<String>()
        fun look(text: String) = WORD.findAll(FRENCH.replace(text, " ")).map { it.value.lowercase() }.forEach { word ->
            if (word in ALWAYS_Z) return@forEach
            val ending = ENDING.find(word)?.value ?: return@forEach
            if (ending[1] == 'z' && uk(word) == word) missing += word
            if (ending[1] == 's' && !word.endsWith("iser") && word !in ALWAYS_S && us(word) == word) missing += word
        }
        fun walk(element: JsonElement, english: Boolean) {
            when (element) {
                is JsonObject -> element.forEach { (key, value) -> walk(value, key in ENGLISH) }
                is JsonArray -> element.forEach { walk(it, english) }
                is JsonPrimitive -> if (english && element.isString) look(element.content)
            }
        }
        content.listFiles { file -> file.extension == "json" }!!.forEach { walk(Json.parseToJsonElement(it.readText()), english = false) }
        assertEquals(emptySet<String>(), missing, "Add the stem in EnglishSpelling, or the word here if it has one spelling")
    }

    private companion object {
        val ENGLISH = setOf("en", "notes", "note", "why", "explanation", "summary", "tip", "goal", "title", "title_en", "question_en", "line_en", "name_en", "footnote")
        val FRENCH = Regex("«[^»]*»|Plural: des [^.,]+")
        val WORD = Regex("\\p{L}+")
        val ENDING = Regex("i[sz](e|es|ed|ing|ation|ations|er|ers|able)$")
        val ALWAYS_Z = "assizes belize capsize capsized maize oversized prize prized prizes resize resized seize seized seizes seizing size sizes sizing".split(' ')

        /** The French ones are quoted in a note without « ». */
        val ALWAYS_S = """
            advertise advertised advertisers advertises advertising advisable advise advised advises advising anise appraise
            arise arises arising assises braise braised bruise bruised chastise circumcise circumcised comprise
            comprised comprises compromise compromised compromising concise cruise cruising demise despise despised
            despises devise devised devises devising disable disguise disguised disguises disguising enterprise
            enterprising excise exercise exercised exercises exercising exorcise expertise franchise guise imprecise
            improvisation improvise improvised improvising incise likewise louise malaise marquise mauvaises
            mayonnaise merchandise merchandising noise otherwise paradise porpoise praise praised praises praising precise
            premise premises promise promised promises promising raise raised raises raising revise revised revises
            revising rise rises rising sunrise supervise supervised supervises supervising surmise surprise surprised
            surprises surprising televise televised tortoise treatise treatises turquoise uncompromising unwise uprising vise
            wise
            aise bises bêtises chaise contredise crise crises emprise entreprise française françoise gourmandises grise insoumise marseillaise
            mauvaise mauvaises mise mises mouise prise prises reprise reprises siamoises signalisation valise églises
        """.trim().split(Regex("\\s+")).toSet()
    }
}
