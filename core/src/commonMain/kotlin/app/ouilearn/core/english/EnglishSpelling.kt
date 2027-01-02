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

package app.ouilearn.core.english

import app.ouilearn.core.deck.Entry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The English a learner reads and writes: American, Canadian or British spelling. */
enum class EnglishVariant {
    US,
    Canada,
    UK,
    ;

    companion object {
        private val AMERICAN = setOf("US", "PR", "PH", "LR", "AS", "GU", "MP", "VI", "UM", "MH", "FM", "PW")

        /** The spelling a country uses: Canada its own, the United States and its territories American, others British. No country gives American. */
        fun forCountry(country: String): EnglishVariant = when (country.uppercase()) {
            "CA" -> Canada
            "" -> US
            in AMERICAN -> US
            else -> UK
        }
    }
}

/**
 * Turns English text into one variant's spelling (*colour* or *color*, *organise* or *organize*,
 * *travelled* or *traveled*) and compares typed English answers whatever spelling or regional word
 * they use (*lift* for *elevator*, *courgette* for *zucchini*).
 *
 * Only spelling changes in text that is shown. Words that differ between countries (*flat* and
 * *apartment*) stay as written, since many have other meanings, and are only accepted in answers.
 * A time gets the point or the colon the variant writes ("7.30 p.m." or "7:30 p.m."), and *any more*
 * is one word outside the UK.
 * French inside « » is left alone, and so is a word right after a French article (*le centre*).
 */
object EnglishSpelling {
    /** [targets] is what each variant writes; a variant missing from it keeps the word as it is. */
    private class Spelling(val targets: Map<EnglishVariant, String>)

    private val table: Map<String, Spelling> = buildTable()

    fun convert(text: String, variant: EnglishVariant): String {
        val spelled = respell(text, variant)
        if (variant == EnglishVariant.UK) return spelled
        // Few texts hold either, and looking for them this way costs far less than the patterns do.
        val timed = if (".m." in spelled) CLOCK.replace(spelled, "$1:$2") else spelled
        return if ("ny more" in timed) ANY_LONGER.replace(timed, "$1more") else timed
    }

    /** [text] with its words in the variant's spelling. Goes through the letters itself, since the whole deck is read this way. */
    private fun respell(text: String, variant: EnglishVariant): String {
        var out: StringBuilder? = null
        var last = 0
        var inFrench = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '«') inFrench = true else if (c == '»') inFrench = false
            if (inFrench || !isWordLetter(c)) {
                i++
                continue
            }
            val start = i
            while (i < text.length && isWordLetter(text[i])) i++
            if (i - start < 2) continue
            val word = text.substring(start, i)
            // Most words have nothing to change, so the look at the words before comes last.
            val target = table[word.lowercase()]?.targets?.get(variant)
            if (target == null || afterFrenchWord(text, start)) continue
            val changed = out ?: StringBuilder(text.length + 8).also { out = it }
            changed.append(text, last, start).append(matchCase(word, target))
            last = i
        }
        return out?.append(text, last, text.length)?.toString() ?: text
    }

    /** The letters of a word in [TOKEN]. */
    private fun isWordLetter(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z' || (c in 'À'..'ÿ' && c != '×' && c != '÷') || c == 'œ'

    fun convert(entry: Entry, variant: EnglishVariant): Entry = entry.copy(
        en = entry.en.map { convert(it, variant) },
        explicit = entry.explicit.map { convert(it, variant) },
        notes = entry.notes?.let { convert(it, variant) },
        examples = entry.examples.map { it.copy(en = convert(it.en, variant)) },
        variants = entry.variants.map { it.copy(note = it.note?.let { n -> convert(n, variant) }) },
        synonyms = entry.synonyms.map { it.copy(note = it.note?.let { n -> convert(n, variant) }) },
        antonyms = entry.antonyms.map { it.copy(note = it.note?.let { n -> convert(n, variant) }) },
        counterparts = entry.counterparts.map { it.copy(note = it.note?.let { n -> convert(n, variant) }) },
    )

    /**
     * Rewrites the English fields of a content file before it is read: the values of [keys], at any
     * depth, and the strings in arrays under them. Everything else, French included, is kept.
     */
    fun convertJson(text: String, keys: Set<String>, variant: EnglishVariant): String {
        fun walk(element: JsonElement, english: Boolean): JsonElement = when (element) {
            is JsonObject -> JsonObject(element.mapValues { (k, v) -> walk(v, k in keys) })
            is JsonArray -> JsonArray(element.map { walk(it, english) })
            is JsonPrimitive -> if (english && element.isString) JsonPrimitive(convert(element.content, variant)) else element
        }
        return Json.encodeToString(JsonElement.serializer(), walk(Json.parseToJsonElement(text), english = false))
    }

    /**
     * [text] with each word as another variant may write it, where [convert] leaves it alone because it
     * is a word of its own too: "practice" is also the British verb *practise*, "check" a *cheque*. For
     * a search, which can look for both.
     */
    fun otherReading(text: String): String = TOKEN.replace(text) { m -> ALSO_WRITTEN[m.value] ?: m.value }

    /**
     * One spelling for every variant, used to compare answers: American, word by word, in lower case.
     * British *any more* is one word in American English, so both are read as *anymore*.
     */
    fun canonical(text: String): String = TOKEN.replace(text.lowercase()) { m ->
        table[m.value]?.targets?.get(EnglishVariant.US) ?: m.value
    }.replace(ANY_MORE, "anymore")

    /**
     * Whether a typed answer and an accepted one are the same English, already normalised (lower
     * case, trimmed): the same once spelled alike, or two regional words for the same thing. A
     * regional word with other meanings (*lift*, *flat*, *fall*) is only matched when it is typed,
     * not when it is the answer, so *apartment* isn't taken for *flat* (level).
     */
    fun sameAnswer(typed: String, accepted: String): Boolean {
        val a = canonical(typed)
        val b = canonical(accepted)
        if (a == b) return true
        val ka = stripLead(a)
        val kb = stripLead(b)
        if (ka == kb) return true
        val ga = WORD_GROUPS[ka] ?: return false
        val gb = WORD_GROUPS[kb] ?: return false
        return ga == gb && kb !in AMBIGUOUS
    }

    /**
     * The ways to read [text], given in lower case: its contractions spelled out (*don't* as *do
     * not*, *I'm* as *I am*), and *'s* and *'d* each way they can be read (*is* or *has*, *would* or
     * *had*) or left as they are.
     */
    fun spelledOut(text: String): Set<String> {
        var s = text
        CONTRACTIONS.forEach { (short, long) -> s = s.replace(short, long) }
        val readings = mutableSetOf(s)
        TWO_WAY_CONTRACTIONS.forEach { (short, longs) ->
            if (short in s) readings += longs.map { s.replace(short, it) }
        }
        return readings
    }

    /** [text], in lower case, without the article or "to" it starts with. */
    internal fun stripLead(text: String): String = LEADING.replace(text, "").trim()

    /**
     * [text], in lower case, with every regional word inside it written one way, so that "to go to the
     * movies" and "to go to the cinema" compare alike. A word that is the whole of [text] is left to
     * [sameAnswer], which knows the ones with other meanings.
     */
    internal fun sameRegion(text: String): String {
        val whole = stripLead(text)
        if (' ' !in whole || whole in WORD_GROUPS) return text
        return REGIONAL.replace(text) { m -> GROUP_NAMES.getValue(m.groupValues[1]) + m.groupValues[2] }
    }

    private fun afterFrenchWord(text: String, start: Int): Boolean {
        val before = text.substring(maxOf(0, start - 8), start)
        return FRENCH_BEFORE.containsMatchIn(before)
    }

    private fun matchCase(original: String, replacement: String): String = when {
        original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } -> replacement.uppercase()
        original[0].isUpperCase() -> replacement.replaceFirstChar { it.uppercaseChar() }
        else -> replacement
    }

    /** A time as British English writes it, "7.30 p.m."; American and Canadian English write "7:30 p.m.". */
    private val CLOCK = Regex("""\b(\d{1,2})\.(\d{2})(?=\s[ap]\.m\.)""")

    /** The words [table] turns into a spelling that isn't one of its keys, by that spelling: "check" for *cheque*. */
    private val ALSO_WRITTEN: Map<String, String> by lazy {
        val out = HashMap<String, String>()
        for ((word, spelling) in table) spelling.targets.values.forEach { if (it !in table && it != word) out.getOrPut(it) { word } }
        out
    }
    /** Accented letters belong to the word, or « s'évaporer » would hold an English *vapor*. */
    private val TOKEN = Regex("[A-Za-zÀ-ÖØ-öø-ÿœ]+|«|»")
    private val ANY_MORE = Regex("""\bany more\b""")

    /** *Any more* in the sense of "any longer", the only one the app's texts use outside a comparison. */
    private val ANY_LONGER = Regex("""\b([Aa]ny) more\b(?! than\b)""")
    private val CONTRACTIONS = listOf(
        "won't" to "will not", "can't" to "cannot", "n't" to " not", "let's" to "let us",
        "i'm" to "i am", "'re" to " are", "'ll" to " will", "'ve" to " have",
    )
    private val TWO_WAY_CONTRACTIONS = listOf("'s" to listOf(" is", " has"), "'d" to listOf(" would", " had"))

    /** The word an answer may start with or not. "A little" and "a few" are not "little" and "few", as « un peu » isn't « peu ». */
    private val LEADING = Regex("^(the|an?(?! (?:little|few)$)|to|some) ")
    private val FRENCH_BEFORE = Regex("(?:\\b(?:le|la|les|du|des|de|un|une|au|aux|cette|mon|ton|ta|sa|se)\\s+|\\b[ldsLDS]['’])$")

    // Words for the same thing that differ between countries. Starred words have other meanings.
    private val GROUPS = listOf(
        "elevator|lift*",
        "apartment|flat*",
        "truck|lorry",
        "fall*|autumn",
        "candy|sweets",
        "cookie|biscuit*",
        "sidewalk|pavement*",
        "gas*|gasoline|petrol",
        "zucchini|courgette",
        "eggplant|aubergine",
        "diaper|nappy",
        "soccer|football*",
        "vacation|holiday*|holidays",
        "math|maths|mathematics",
        "fries|french fries|chips*",
        "potato chips|crisps",
        "trash|garbage|rubbish",
        "trash can|garbage can|rubbish bin|dustbin|garbage bin|bin*",
        "cell phone|cellphone|mobile phone|mobile*|cell*",
        "movie|film*",
        "subway|underground*|tube*",
        "parking lot|car park",
        "faucet|tap*",
        "closet|wardrobe",
        "flashlight|torch*",
        "pants*|trousers",
        "sweater|jumper*|pullover",
        "restroom|washroom|toilet*|toilets|bathroom*|loo",
        "mailman|postman|mail carrier|letter carrier",
        "zip code|postcode|postal code",
        "highway*|motorway|freeway",
        "windshield|windscreen",
        "stove*|cooker",
        "drugstore|drug store|pharmacy|chemist*",
        "schedule*|timetable",
        "résumé|resume*|cv",
        "toque|tuque|beanie|woolly hat|winter hat",
        "soda|pop*|soft drink|fizzy drink",
        "eraser|rubber*",
        "band-aid|plaster*",
        "stroller|pram|pushchair|buggy*",
        "ground beef|minced beef|mince*",
        "cilantro|coriander",
        "arugula|rocket*",
        "scallion|green onion|spring onion",
        "shrimp|prawn",
        "candy bar|chocolate bar",
        "realtor|real estate agent|estate agent",
        "attorney|lawyer|solicitor",
        "downtown|city centre|town centre|city center|town center",
        "washcloth|facecloth|flannel*",
        "tuxedo|dinner jacket",
        "vest*|waistcoat",
        "bangs|fringe*",
        "pacifier|dummy*",
        "cotton candy|candyfloss|candy floss",
        "popsicle|ice lolly",
        "takeout|take-out|takeaway",
        "gas station|petrol station|service station",
        "driver's license|driving licence|driving license|driver's licence",
        "round trip|return ticket",
        "one-way ticket|single ticket",
        "last name|surname|family name",
        "first name|given name",
        "principal*|headteacher|head teacher|headmaster",
        "mom|mum*|mommy|mummy*",
        "dad|daddy",
        "mr|mister",
        "mail|post*",
        "sweetcorn|corn*",
        "rental|hire*",
        "until|till*",
        "while|whilst",
        "ok|okay",
        "all right|alright",
        "photo|photograph",
        "phone|telephone",
        "exam|examination*",
        "ad|advert|advertisement",
        "television|tv|telly",
        "child|kid*",
        "children|kids",
        "goodbye|bye|bye-bye",
        "hello|hi",
        "motorbike|motorcycle",
        "movie theater|movie theatre|cinema",
        "roundabout*|traffic circle|rotary*",
        "hairdresser|hair stylist|hairstylist",
        "zip|zipper",
        "toward|towards",
        "forward|forwards",
        "backward|backwards",
        "afterward|afterwards",
        "upward|upwards",
        "downward|downwards",
        "racket|racquet",
        "adviser|advisor",
        "store*|shop*",
        "bicycle|bike*",
        "plane*|airplane",
    )

    /**
     * The first words of the [GROUPS] that are left alone inside a longer answer, where they mean
     * something else: "gas cooker", "to fall asleep", "post office", and a "bathroom" that isn't a toilet.
     */
    private val ALONE_ONLY = setOf("gas*", "fall*", "mail", "restroom", "faucet", "soda", "subway", "eraser", "band-aid", "vest*")

    private val WORD_GROUPS: Map<String, Int>
    private val AMBIGUOUS: Set<String>

    /** The words [sameRegion] changes, each with the one it is written as. */
    private val GROUP_NAMES: Map<String, String>
    private val REGIONAL: Regex

    init {
        val groups = mutableMapOf<String, Int>()
        val ambiguous = mutableSetOf<String>()
        val names = mutableMapOf<String, String>()
        GROUPS.forEachIndexed { i, line ->
            val words = line.split('|')
            val name = canonical(words.first().removeSuffix("*"))
            words.forEach { raw ->
                val word = canonical(raw.removeSuffix("*"))
                groups[word] = i
                if (raw.endsWith("*")) ambiguous += word
                if (words.first() !in ALONE_ONLY) names[word] = name
            }
        }
        WORD_GROUPS = groups
        AMBIGUOUS = ambiguous
        GROUP_NAMES = names
        REGIONAL = Regex(names.keys.sortedByDescending { it.length }.joinToString("|", "\\b(", ")(s?)\\b") { Regex.escape(it) })
    }

    private fun buildTable(): Map<String, Spelling> {
        val t = mutableMapOf<String, Spelling>()
        val us = EnglishVariant.US
        val ca = EnglishVariant.Canada
        val uk = EnglishVariant.UK

        // The same word, spelled one way in each variant: any of the spellings becomes the variant's.
        fun same(usForm: String, caForm: String, ukForm: String) {
            val s = Spelling(mapOf(us to usForm, ca to caForm, uk to ukForm))
            listOf(usForm, caForm, ukForm).forEach { t[it] = s }
        }

        // A spelling only some variants change, because the other spelling is also another word
        // (*cheque* is *check* in the US, but *check* is not always *cheque*).
        fun oneWay(from: String, usForm: String?, caForm: String? = null, ukForm: String? = null) {
            t[from] = Spelling(buildMap { usForm?.let { put(us, it) }; caForm?.let { put(ca, it) }; ukForm?.let { put(uk, it) } })
        }

        // color / colour: Canada writes -our like Britain.
        listOf(
            "colo", "favo", "flavo", "hono", "humo", "labo", "neighbo", "behavio", "harbo", "odo", "rumo", "vapo",
            "vigo", "armo", "parlo", "endeavo", "savo", "clamo", "rigo", "tumo", "valo", "cando", "fervo", "ardo",
            "splendo", "savio", "demeano", "glamo", "dishono", "discolo", "disfavo", "unfavo", "enamo", "multicolo", "watercolo",
            "tricolo", "misbehavio", "arbo", "ranco",
        ).forEach { stem ->
            listOf("", "s", "ed", "ing", "ful", "fully", "less", "able", "ably", "ite", "ites", "er", "ers", "ist", "ists", "hood", "hoods", "y")
                .forEach { suffix -> same("${stem}r$suffix", "${stem}ur$suffix", "${stem}ur$suffix") }
        }
        // glamour is also American, and some -our words keep the u in every variant.
        t.remove("glamor"); t.remove("glamour")
        listOf("honorary", "honorarium", "laborious", "humorous", "humorist", "vigorous", "odorous", "vaporous", "rigorous", "valorous", "armory", "arborist", "arborists").forEach { t.remove(it) }
        same("armory", "armoury", "armoury")
        same("behavioral", "behavioural", "behavioural")
        same("neighborly", "neighbourly", "neighbourly")
        same("discoloration", "discolouration", "discolouration")
        same("colorblind", "colourblind", "colourblind")

        // center / centre.
        listOf("cent", "supercent", "theat", "fib", "lit", "somb", "spect", "lust", "calib", "sab", "meag", "sepulch", "epicent", "amphitheat", "scept", "saltpet")
            .forEach { stem ->
                same("${stem}er", "${stem}re", "${stem}re")
                same("${stem}ers", "${stem}res", "${stem}res")
            }
        same("ocher", "ochre", "ochre")
        same("centered", "centred", "centred")
        same("centering", "centring", "centring")
        listOf("kilo", "centi", "milli").forEach { p ->
            listOf("meter" to "metre", "liter" to "litre").forEach { (a, b) -> same("$p$a", "$p$b", "$p$b"); same("$p${a}s", "$p${b}s", "$p${b}s") }
        }
        // "meter" is also a device, so only the unit spelling is changed, for the US.
        oneWay("metre", "meter")
        oneWay("metres", "meters")

        // organize / organise: Canada writes -ize like the US.
        listOf(
            "organ", "real", "recogn", "apolog", "critic", "emphas", "special", "memor", "summar", "priorit",
            "minim", "maxim", "character", "civil", "modern", "sympath", "standard", "util", "author", "final",
            "optim", "categor", "visual", "mobil", "normal", "social", "legal", "symbol", "hospital", "harmon",
            "privat", "fertil", "colon", "ideal", "general", "neutral", "stabil", "custom", "synthes", "agon",
            "baptis", "capital", "central", "commercial", "computer", "critic", "dramat", "economi", "energ",
            "familiar", "fantas", "galvan", "global", "human", "immun", "industrial", "initial", "internal",
            "item", "jeopard", "legitim", "liberal", "local", "magnet", "marginal", "material", "mechan", "moral",
            "natural", "nominal", "patron", "penal", "personal", "polar", "popular", "pressur", "public", "radical",
            "rational", "revolution", "romantic", "scandal", "scrutin", "sensit", "serial", "stigmat",
            "subsid", "terror", "trivial", "tyrann", "urban", "vandal", "vapor", "verbal", "victim", "vocal",
            "westernis", "accessor", "anglic", "catechis", "colonial", "decentral", "demoral", "deodor", "digit",
            "equal", "evangel", "fossil", "glamor", "hypnot", "lionis", "monopol", "oxid", "paralys", "pasteur",
            "plagiar", "polaris", "proselyt", "quant", "rhapsod", "satir", "sermon", "solemn", "tantal",
            "theor", "vulcan", "aromat", "tender",
            "amort", "monet", "reorgan", "sanit", "bowdler", "tempor", "reinitial", "appet", "crystall", "formal",
            "immobil", "unrecogn", "unappet", "atom", "fictional", "union", "tetan",
            "acclimat", "bapt", "brutal", "canon", "cauter", "collectiv", "compartmental", "dehuman", "demilitar", "demobil",
            "demon", "depressur", "desensit", "destabil", "disorgan", "econom", "external", "focal", "fratern", "idol",
            "immortal", "infantil", "ion", "liquid", "lobotom", "medical", "mesmer", "metabol", "metall", "miniatur",
            "moistur", "motor", "national", "necrot", "ostrac", "parasit", "philosoph", "platin", "politic", "pulver",
            "regular", "relativ", "reutil", "revital", "robot", "sodom", "steril", "synchron", "traumat", "volatil", "woman",
            "anathemat", "depolitic",
        ).filter { !it.endsWith("is") }.forEach { stem ->
            listOf("ize" to "ise", "izes" to "ises", "ized" to "ised", "izing" to "ising", "ization" to "isation",
                "izations" to "isations", "izer" to "iser", "izers" to "isers", "izable" to "isable").forEach { (z, s) ->
                same("$stem$z", "$stem$z", "$stem$s")
            }
        }
        listOf("e", "es", "ed", "ing", "er", "ers").forEach { same("tranquiliz$it", "tranquiliz$it", "tranquillis$it") }
        // analyze / analyse ("analyses" is also the plural of analysis, so it is left alone).
        listOf("analy", "psychoanaly", "paraly", "cataly", "dialy").forEach { stem ->
            same("${stem}ze", "${stem}ze", "${stem}se")
            same("${stem}zed", "${stem}zed", "${stem}sed")
            same("${stem}zing", "${stem}zing", "${stem}sing")
            oneWay("${stem}zes", null, null, "${stem}ses")
            same("${stem}zer", "${stem}zer", "${stem}ser")
            same("${stem}zers", "${stem}zers", "${stem}sers")
        }
        same("breathalyzer", "breathalyzer", "breathalyser"); same("breathalyzers", "breathalyzers", "breathalysers")

        // traveled / travelled: Canada doubles the l like Britain.
        listOf(
            "travel", "cancel", "label", "model", "fuel", "level", "signal", "total", "quarrel", "marvel", "counsel",
            "jewel", "dial", "duel", "funnel", "tunnel", "channel", "shovel", "snorkel", "pedal", "panel", "rival",
            "refuel", "unravel", "ravel", "grovel", "revel", "yodel", "chisel", "bevel", "spiral", "initial",
            "barrel", "gravel", "tinsel", "towel", "worship", "equal", "dishevel", "shrivel", "snivel", "libel", "remodel",
            "marshal", "unequal", "unrival",
        ).forEach { stem ->
            val double = stem + stem.last()
            listOf("ed", "ing", "er", "ers").forEach { suffix -> same("$stem$suffix", "$double$suffix", "$double$suffix") }
        }
        t.remove("leveler"); t.remove("levelers")
        same("counselor", "counsellor", "counsellor"); same("counselors", "counsellors", "counsellors")
        same("marvelous", "marvellous", "marvellous")
        same("marvelously", "marvellously", "marvellously")
        same("grueling", "gruelling", "gruelling"); same("libelous", "libellous", "libellous")
        same("woolen", "woollen", "woollen")
        same("woolens", "woollens", "woollens")

        // Single words.
        same("gray", "grey", "grey"); same("grays", "greys", "greys"); same("grayish", "greyish", "greyish")
        same("graying", "greying", "greying")
        same("defense", "defence", "defence"); same("defenses", "defences", "defences")
        same("offense", "offence", "offence"); same("offenses", "offences", "offences")
        same("pretense", "pretence", "pretence"); same("defenseman", "defenceman", "defenceman"); same("defensemen", "defencemen", "defencemen")
        same("mold", "mould", "mould"); same("molds", "moulds", "moulds"); same("moldy", "mouldy", "mouldy")
        same("molded", "moulded", "moulded"); same("molding", "moulding", "moulding")
        same("smolder", "smoulder", "smoulder"); same("smoldering", "smouldering", "smouldering")
        same("molt", "moult", "moult"); same("molts", "moults", "moults")
        same("molted", "moulted", "moulted"); same("molting", "moulting", "moulting")
        // sulfur / sulphur: Canada keeps the ph, like Britain.
        listOf("ur", "urs", "uric", "urous", "ide", "ides", "ate", "ates").forEach { same("sulf$it", "sulph$it", "sulph$it") }
        same("plow", "plow", "plough"); same("plows", "plows", "ploughs"); same("plowed", "plowed", "ploughed")
        same("plowshare", "plowshare", "ploughshare"); same("plowshares", "plowshares", "ploughshares")
        same("skeptic", "skeptic", "sceptic"); same("skeptical", "skeptical", "sceptical"); same("skepticism", "skepticism", "scepticism")
        same("mustache", "moustache", "moustache"); same("mustaches", "moustaches", "moustaches")
        same("mustachioed", "moustachioed", "moustachioed")
        same("maneuver", "manoeuvre", "manoeuvre"); same("maneuvers", "manoeuvres", "manoeuvres")
        same("maneuvered", "manoeuvred", "manoeuvred"); same("maneuvering", "manoeuvring", "manoeuvring")
        same("maneuverable", "manoeuvrable", "manoeuvrable")
        same("catalog", "catalogue", "catalogue"); same("catalogs", "catalogues", "catalogues")
        same("pajamas", "pyjamas", "pyjamas")
        same("jewelry", "jewellery", "jewellery")
        same("carburetor", "carburetor", "carburettor"); same("carburetors", "carburetors", "carburettors")
        same("aluminum", "aluminum", "aluminium")
        same("cozy", "cozy", "cosy"); same("cozier", "cozier", "cosier"); same("coziest", "coziest", "cosiest")
        same("judgment", "judgment", "judgement"); same("judgments", "judgments", "judgements")
        same("acknowledgment", "acknowledgment", "acknowledgement"); same("acknowledgments", "acknowledgments", "acknowledgements")
        same("aging", "aging", "ageing")
        same("fulfill", "fulfill", "fulfil"); same("fulfills", "fulfills", "fulfils"); same("fulfillment", "fulfillment", "fulfilment")
        same("enroll", "enrol", "enrol"); same("enrolls", "enrols", "enrols"); same("enrollment", "enrolment", "enrolment")
        same("distill", "distill", "distil"); same("distills", "distills", "distils")
        same("instill", "instill", "instil"); same("instills", "instills", "instils")
        same("enthrall", "enthrall", "enthral"); same("enthralls", "enthralls", "enthrals")
        same("appall", "appall", "appal"); same("appalls", "appalls", "appals")
        same("tranquility", "tranquility", "tranquillity")
        same("misdemeanor", "misdemeanour", "misdemeanour"); same("misdemeanors", "misdemeanours", "misdemeanours")
        same("mollusk", "mollusc", "mollusc"); same("mollusks", "molluscs", "molluscs")
        same("checkered", "checkered", "chequered")
        same("skillful", "skilful", "skilful"); same("skillfully", "skilfully", "skilfully")
        same("skillfulness", "skilfulness", "skilfulness")
        same("willful", "wilful", "wilful"); same("willfully", "wilfully", "wilfully")
        same("installment", "instalment", "instalment"); same("installments", "instalments", "instalments")
        same("donut", "doughnut", "doughnut"); same("donuts", "doughnuts", "doughnuts")
        same("anemia", "anemia", "anaemia"); same("anemic", "anemic", "anaemic")
        same("anesthetic", "anesthetic", "anaesthetic"); same("anesthesia", "anesthesia", "anaesthesia")
        same("anesthetist", "anesthetist", "anaesthetist"); same("anesthetize", "anesthetize", "anaesthetise")
        same("pediatric", "pediatric", "paediatric"); same("pediatrician", "pediatrician", "paediatrician")
        same("pediatrics", "pediatrics", "paediatrics")
        same("pedophile", "pedophile", "paedophile"); same("pedophilia", "pedophilia", "paedophilia")
        same("orthopedic", "orthopedic", "orthopaedic"); same("orthopedics", "orthopedics", "orthopaedics")
        same("orthopedist", "orthopedist", "orthopaedist")
        same("hemorrhage", "hemorrhage", "haemorrhage"); same("hemorrhagic", "hemorrhagic", "haemorrhagic")
        same("hemorrhoid", "hemorrhoid", "haemorrhoid"); same("hemorrhoids", "hemorrhoids", "haemorrhoids")
        same("hemoglobin", "hemoglobin", "haemoglobin"); same("hematocrit", "hematocrit", "haematocrit")
        same("hemophilia", "hemophilia", "haemophilia"); same("hemophiliac", "hemophiliac", "haemophiliac")
        same("leukemia", "leukemia", "leukaemia"); same("leukocyte", "leukocyte", "leucocyte"); same("leukocytes", "leukocytes", "leucocytes")
        same("septicemia", "septicemia", "septicaemia"); same("glycemia", "glycemia", "glycaemia")
        same("hypoglycemia", "hypoglycemia", "hypoglycaemia"); same("hyperglycemia", "hyperglycemia", "hyperglycaemia")
        same("ischemia", "ischemia", "ischaemia"); same("ischemic", "ischemic", "ischaemic")
        same("hemogram", "hemogram", "haemogram")
        same("apnea", "apnea", "apnoea"); same("gonorrhea", "gonorrhea", "gonorrhoea")
        same("edema", "edema", "oedema")
        same("feces", "feces", "faeces"); same("fecal", "fecal", "faecal")
        same("fetus", "fetus", "foetus"); same("fetal", "fetal", "foetal")
        same("esophagus", "esophagus", "oesophagus")
        same("estrogen", "estrogen", "oestrogen")
        same("diarrhea", "diarrhea", "diarrhoea")
        same("gynecology", "gynecology", "gynaecology"); same("gynecologist", "gynecologist", "gynaecologist")
        same("gynecological", "gynecological", "gynaecological")
        same("hematoma", "hematoma", "haematoma")
        same("encyclopedia", "encyclopedia", "encyclopaedia"); same("encyclopedias", "encyclopedias", "encyclopaedias")
        same("paleontology", "paleontology", "palaeontology"); same("paleontologist", "paleontologist", "palaeontologist")
        same("paleontologists", "paleontologists", "palaeontologists")
        same("cesium", "cesium", "caesium"); same("ruble", "ruble", "rouble"); same("rubles", "rubles", "roubles")
        same("mom", "mom", "mum"); same("moms", "moms", "mums")
        same("pajama", "pyjama", "pyjama")
        same("airplane", "airplane", "aeroplane"); same("airplanes", "airplanes", "aeroplanes")
        same("artifact", "artifact", "artefact"); same("artifacts", "artifacts", "artefacts")
        same("sulfur", "sulphur", "sulphur")
        same("yogurt", "yogurt", "yoghurt")
        same("favoritism", "favouritism", "favouritism")
        same("licorice", "licorice", "liquorice")
        same("phony", "phony", "phoney")
        same("peddler", "peddler", "pedlar"); same("peddlers", "peddlers", "pedlars")

        // Spellings only some variants change.
        oneWay("cheque", "check"); oneWay("cheques", "checks")
        oneWay("chequebook", "checkbook")
        oneWay("programme", "program", "program"); oneWay("programmes", "programs", "programs")
        oneWay("tyre", "tire", "tire"); oneWay("tyres", "tires", "tires")
        oneWay("storey", "story"); oneWay("storeys", "stories")
        oneWay("kerb", "curb", "curb"); oneWay("kerbs", "curbs", "curbs")
        oneWay("draught", "draft", "draft"); oneWay("draughts", "drafts", "drafts")
        oneWay("draughtsman", "draftsman", "draftsman"); oneWay("updraught", "updraft", "updraft")
        oneWay("licence", "license"); oneWay("licences", "licenses")
        // These are right in Britain too.
        oneWay("spelt", "spelled", "spelled"); oneWay("learnt", "learned", "learned")
        oneWay("leant", "leaned", "leaned"); oneWay("spilt", "spilled", "spilled")
        oneWay("enquire", "inquire", "inquire"); oneWay("enquired", "inquired", "inquired"); oneWay("enquiry", "inquiry", "inquiry")
        oneWay("annexe", "annex", "annex")
        oneWay("chilli", "chili", "chili"); oneWay("chillies", "chilies", "chilies")
        oneWay("sizeable", "sizable")
        oneWay("practise", "practice"); oneWay("practised", "practiced"); oneWay("practising", "practicing"); oneWay("practises", "practices")
        return t
    }
}
