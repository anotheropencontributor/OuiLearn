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

package app.ouilearn.core.text

/**
 * The tenses and moods shown on a verb's conjugation table: fourteen common ones, and three that old
 * and formal writing uses beside the passé simple: the passé antérieur (« il eut parlé »), the imparfait
 * du subjonctif (« qu'il parlât ») and the plus-que-parfait du subjonctif (« qu'il eût parlé »).
 */
enum class VerbTense {
    Present,
    PasseCompose,
    Imparfait,
    FuturProche,
    FuturSimple,
    PlusQueParfait,
    Conditionnel,
    ConditionnelPasse,
    FuturAnterieur,
    Subjonctif,
    SubjonctifPasse,
    Imperatif,
    PasseRecent,
    PasseSimple,
    PasseAnterieur,
    SubjonctifImparfait,
    SubjonctifPlusQueParfait,
}

/** The forms of a verb that take no subject, listed under its conjugation table. */
enum class VerbForm { InfinitifPasse, ParticipePresent, ParticipePasseCompose, Gerondif }

enum class VerbAuxiliary { Avoir, Etre }

/** When a verb takes the auxiliary its table doesn't show. */
enum class OtherAuxiliary {
    /** « il est disparu » for « il a disparu »: either one, at any time. */
    Either,

    /** « j'ai monté les valises », though « je suis monté ». */
    WithObject,

    /** « je suis repassé par là », though « j'ai repassé ma chemise ». */
    Movement,
}

/**
 * One person in a conjugation table.
 * [spoken] is the natural French phrase to read aloud (e.g. « j’ai », « il a », « nous nous sommes levés »).
 * [form] and [spoken] are blank for a person the verb doesn't have: « nous » of « frire », « je » of « échoir ».
 */
data class ConjugatedLine(
    val pronoun: String,
    val form: String,
    val spoken: String,
)

data class VerbConjugation(
    val infinitive: String,
    val reflexive: Boolean,
    val auxiliary: VerbAuxiliary,
    val pastParticiple: String,
    val presentParticiple: String,
    /**
     * « avoir parlé », « parlant », « ayant parlé », « en parlant »; « s’être levé », « en se levant » for a
     * reflexive verb. A form the verb doesn't have is left out: « falloir » has no present participle.
     */
    val otherForms: Map<VerbForm, String>,
    val tenses: Map<VerbTense, List<ConjugatedLine>>,
    /** Whether compound tenses with être agree the participle with the subject (not « ils se sont plu »). */
    val participleAgrees: Boolean = auxiliary == VerbAuxiliary.Etre,
    val otherAuxiliary: OtherAuxiliary? = null,
)

/**
 * Platform-free French verb conjugator covering fourteen common tenses and moods (présent, passé
 * composé, imparfait, futur proche, futur simple, plus-que-parfait, conditionnel présent,
 * conditionnel passé, futur antérieur, subjonctif présent, subjonctif passé, impératif, passé
 * récent, and passé simple) and three literary ones (passé antérieur, subjonctif imparfait and
 * subjonctif plus-que-parfait). Covers regular -er (including spelling changes), regular -ir, regular
 * -re, reflexive verbs, and the core irregular verb families plus their prefixed compounds.
 *
 * A defective verb shows only the tenses and persons grammars give it: « faillir » has no present,
 * « frire » no nous, vous or ils in the present, « paître » no compound tenses. A tense left out is
 * missing from [VerbConjugation.tenses], and a person left out has a blank [ConjugatedLine.form].
 * Returns null for verbs too defective to tabulate (« gésir », « ouïr ») and unmodeled irregulars,
 * rather than guessing.
 */
object FrenchConjugator {

    private data class RawForms(
        val present: List<String>,
        val imparfait: List<String>,
        val futur: List<String>,
        val conditionnel: List<String>,
        val subjonctif: List<String>,
        val passeSimple: List<String>,
        val imperatif: List<String>? = null,
        val pastParticiple: String,
        val presentParticiple: String,
        val impersonal: Boolean = false,
    ) {
        /** These forms with [prefix] before each. */
        fun with(prefix: String): RawForms {
            fun List<String>.prefixed() = map { prefix + it }
            return RawForms(
                present.prefixed(), imparfait.prefixed(), futur.prefixed(), conditionnel.prefixed(), subjonctif.prefixed(),
                passeSimple.prefixed(), imperatif?.prefixed(), prefix + pastParticiple, prefix + presentParticiple, impersonal,
            )
        }
    }

    private val SUBJECTS = listOf("je", "tu", "il / elle / on / iel", "nous", "vous", "ils / elles / iels")
    private val SPOKEN_SUBJECTS = listOf("je", "tu", "il", "nous", "vous", "ils")
    private val SUBJUNCTIVE_SUBJECTS = listOf("que je", "que tu", "qu’il / elle / on / iel", "que nous", "que vous", "qu’ils / elles / iels")
    private val SPOKEN_SUBJUNCTIVE_SUBJECTS = listOf("que je", "que tu", "qu’il", "que nous", "que vous", "qu’ils")
    private val REFLEXIVE_PRONOUNS = listOf("me", "te", "se", "nous", "vous", "se")

    private val REFLEXIVE = Regex("""^(?:se\s+|s['’]\s*)""", RegexOption.IGNORE_CASE)
    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y', 'à', 'â', 'é', 'è', 'ê', 'ë', 'î', 'ï', 'ô', 'ù', 'û', 'œ', 'æ')

    /** Verbs starting with an aspirated h where je/me/te/se do not elide. */
    private val H_ASPIRE = setOf(
        "hacher", "haïr", "haleter", "handicaper", "hanter", "happer", "harceler", "harper",
        "harder", "harponner", "hasarder", "hâter", "hausser", "héler", "hennir", "hérisser",
        "heurter", "hisser", "hocher", "honnir", "houer", "houspiller", "huer", "humer",
        "hululer", "hurler",
    )

    /** Verbs that take être in compound tenses (non-reflexive). */
    private val ETRE_VERBS = setOf(
        "aller", "arriver", "descendre", "devenir", "entrer", "monter", "mourir", "naître",
        "partir", "passer", "rentrer", "rester", "retourner", "revenir", "sortir", "tomber",
        "venir", "apparaître", "parvenir", "intervenir", "repartir", "redevenir", "ressortir",
        "retomber", "décéder", "redescendre", "remonter", "survenir", "advenir", "provenir",
        "renaître", "échoir", "éclore", "demeurer",
    )

    /**
     * Verbs that dictionaries conjugate with either auxiliary, some with a shade of meaning: « il est
     * apparu », « il a apparu »; « elle a disparu », « elle est disparue »; « elle est demeurée »,
     * « elle a demeuré » (to live somewhere, or dated); « il a déchu », « il est déchu ». The table
     * shows the usual one. « convenir » isn't here: it takes être only for "to agree", and the drill
     * asks it as "to suit".
     */
    private val EITHER_AUXILIARY = setOf(
        "apparaître", "réapparaître", "paraître", "reparaître", "disparaître", "accourir", "demeurer",
        "éclore", "trépasser", "ressusciter", "déménager", "choir", "déchoir", "résulter", "surgir",
    )

    /**
     * Verbs of movement that take avoir when they have an object: « j'ai monté les valises »,
     * « elle a sorti le chien », « il a passé un an à Lyon ». The drill asks them in their sense of
     * movement (to go up), so there avoir is wrong, and the feedback says when it is right.
     */
    private val AVOIR_WITH_OBJECT = setOf(
        "monter", "descendre", "sortir", "entrer", "rentrer", "retourner", "passer",
        "remonter", "redescendre", "ressortir",
    )

    /**
     * The other way round: « j'ai repassé ma chemise », as the table has it, but « je suis repassé chez
     * elle ». The drill asks for "to iron", so there être is wrong, and the feedback says when it is right.
     */
    private val ETRE_FOR_MOVEMENT = setOf("repasser")

    /**
     * Verbs used only for things and events, so only with il, elle, ils and elles: « il en résulte »,
     * « il advint que », « la dette échoit », « les fleurs éclosent », « cela vous sied ». Their tables
     * leave the other persons and the imperative blank.
     */
    private val THIRD_PERSON_ONLY = setOf("advenir", "résulter", "incomber", "urger", "boumer", "échoir", "éclore", "seoir", "ensuivre")

    /** Verbs only used with se, whatever the card writes: « il s'ensuit que ». */
    private val ALWAYS_REFLEXIVE = setOf("ensuivre")

    private val NO_COMPOUND_TENSES = setOf("renaître")

    /**
     * Reflexive verbs whose se is an indirect object (plaire à soi), so the participle doesn't agree with
     * the subject: « elles se sont plu », « ils se sont succédé », « elle s'est approprié la chambre »,
     * « elle s'est coltiné la vaisselle », « ils se sont demandé pourquoi ». Verbs whose se can be either,
     * such as « s'écrire » and « s'offrir », aren't here.
     */
    private val INVARIABLE_REFLEXIVE = setOf(
        "plaire", "complaire", "déplaire", "rire", "sourire", "nuire", "succéder", "ressembler",
        "suffire", "mentir", "parler", "téléphoner", "approprier", "remémorer",
        "coltiner", "fader", "farcir", "taper", "permettre", "procurer", "rappeler", "imaginer", "figurer",
        "arroger", "adjuger", "demander", "promettre", "jurer", "concilier", "adjoindre", "réapproprier",
        "octroyer", "reprocher", "pardonner", "répondre", "survivre", "convenir",
    )

    /**
     * Verbs too defective to show as a table, or whose forms grammars don't agree on: « gésir » and
     * « ouïr » live on in a few set phrases, « poindre » in « il point » and « poindra ».
     */
    private val UNSUPPORTED = setOf(
        "gésir", "ouïr", "quérir", "braire", "saillir", "bruire", "poindre",
    )

    /** -eler / -eter verbs that double the consonant (appeler -> appelle, jeter -> jette). */
    private val DOUBLE_L_T = setOf(
        "appeler", "rappeler", "interpeller", "épeler", "renouveler", "ensorceler", "ficeler",
        "étinceler", "chanceler", "morceler", "niveler", "ruisseler",
        "jeter", "rejeter", "projeter", "feuilleter", "cacheter", "déchiqueter", "étiqueter",
        "empaqueter", "hoqueter", "pelleter", "voleter",
        "atteler", "dételer", "museler", "jumeler", "denteler", "épousseter", "tacheter",
        "caqueter", "becqueter", "breveter", "dépuceler",
    )

    /** Whether [infinitive] is a verb in -eler or -eter that doubles its consonant: « il étiquette ». */
    fun doublesConsonant(infinitive: String): Boolean =
        infinitive in DOUBLE_L_T && (infinitive.endsWith("eler") || infinitive.endsWith("eter"))

    /** -e_er verbs that take a grave accent (acheter -> achète, lever -> lève). */
    private val E_GRAVE_VERBS = setOf(
        "acheter", "racheter", "geler", "dégeler", "congeler", "surgeler", "peler", "modeler",
        "ciseler", "démanteler", "écarteler", "marteler", "haleter", "fureter", "crocheter",
        "harceler", "lever", "élever", "enlever", "prélever", "relever", "soulever", "mener",
        "amener", "démener", "emmener", "malmener", "promener", "ramener", "surmener", "peser",
        "repeser", "semer", "parsemer", "resemer", "achever", "parachever", "crever", "grever",
        "assener", "déceler", "receler", "dépecer", "décongeler", "remodeler", "sevrer",
        "surélever", "remmener", "gangrener", "soupeser",
    )

    private val AUX_AVOIR_PRES = listOf("ai", "as", "a", "avons", "avez", "ont")
    private val AUX_ETRE_PRES = listOf("suis", "es", "est", "sommes", "êtes", "sont")
    private val AUX_AVOIR_IMP = listOf("avais", "avais", "avait", "avions", "aviez", "avaient")
    private val AUX_ETRE_IMP = listOf("étais", "étais", "était", "étions", "étiez", "étaient")
    private val AUX_AVOIR_FUT = listOf("aurai", "auras", "aura", "aurons", "aurez", "auront")
    private val AUX_ETRE_FUT = listOf("serai", "seras", "sera", "serons", "serez", "seront")
    private val AUX_AVOIR_COND = listOf("aurais", "aurais", "aurait", "aurions", "auriez", "auraient")
    private val AUX_ETRE_COND = listOf("serais", "serais", "serait", "serions", "seriez", "seraient")
    private val AUX_AVOIR_SUBJ = listOf("aie", "aies", "ait", "ayons", "ayez", "aient")
    private val AUX_ETRE_SUBJ = listOf("sois", "sois", "soit", "soyons", "soyez", "soient")
    private val AUX_AVOIR_PS = listOf("eus", "eus", "eut", "eûmes", "eûtes", "eurent")
    private val AUX_ETRE_PS = listOf("fus", "fus", "fut", "fûmes", "fûtes", "furent")
    private val AUX_AVOIR_SUBJ_IMP = listOf("eusse", "eusses", "eût", "eussions", "eussiez", "eussent")
    private val AUX_ETRE_SUBJ_IMP = listOf("fusse", "fusses", "fût", "fussions", "fussiez", "fussent")

    /** « j'assieds » to « j'assois », « nous asseyons » to « nous assoyons », « j'assiérai » to « j'assoirai ». */
    private val ASSEOIR_IN_OI = listOf(
        Regex("assiér") to "assoir",
        Regex("assieds") to "assois",
        Regex("assied(?![a-zé])") to "assoit",
        Regex("asseye(s|nt)(?![a-zé])") to "assoie$1",
        Regex("asseye(?![a-zé])") to "assoie",
        Regex("assey") to "assoy",
    )
    private val ASSEOIR = setOf("asseoir", "rasseoir")

    /** « il choira », « il cherra »: grammars give these verbs a future in -oir- and an older one in -err-. */
    private val CHOIR = setOf("choir", "déchoir", "échoir")
    private val VOULOIR_IMPERATIVE = listOf("veux", "voulons", "voulez")
    private val ALLER_PRES = listOf("vais", "vas", "va", "allons", "allez", "vont")
    private val VENIR_PRES = listOf("viens", "viens", "vient", "venons", "venez", "viennent")

    /** When [infinitive] takes the auxiliary its table doesn't show, or null for a verb with only one. */
    fun otherAuxiliary(infinitive: String): OtherAuxiliary? = when (infinitive.trim()) {
        in EITHER_AUXILIARY -> OtherAuxiliary.Either
        in AVOIR_WITH_OBJECT -> OtherAuxiliary.WithObject
        in ETRE_FOR_MOVEMENT -> OtherAuxiliary.Movement
        else -> null
    }

    /**
     * Whether the compound tenses of [infinitive] are out of use: the Académie says « rené » and the
     * compound tenses of « renaître » are hardly used any more.
     */
    fun compoundTensesUnused(infinitive: String): Boolean = baseOf(infinitive) in NO_COMPOUND_TENSES

    /** Whether [infinitive] is only used in the third person, such as « advenir » and « résulter ». */
    fun thirdPersonOnly(infinitive: String): Boolean = baseOf(infinitive) in THIRD_PERSON_ONLY

    /**
     * Whether the forms of [infinitive] follow none of the patterns in -er, -ir (finir), and -re (vendre). A verb
     * in -er whose spelling alone changes, such as « acheter », isn't irregular. An impersonal one such as
     * « neiger » counts, as it has a table of its own here.
     */
    fun isIrregular(infinitive: String): Boolean = baseOf(infinitive).let { exactIrregular(it) ?: compoundIrregular(it) } != null

    /**
     * The one of [known] whose forms give those of [infinitive] with a prefix: « mettre » for « remettre », but not
     * « dire » for « prédire », which has « vous prédisez », nor « voir » for « prévoir », which has « je prévoirai ».
     */
    fun modelOf(infinitive: String, known: Collection<String>): String? {
        val verb = baseOf(infinitive)
        val forms = conjugateBase(verb) ?: return null
        return known.firstOrNull { other ->
            val base = baseOf(other)
            base != verb && verb.endsWith(base) && conjugateBase(base)?.with(verb.removeSuffix(base)) == forms
        }
    }

    private fun baseOf(term: String): String = REFLEXIVE.replace(term.trim(), "").trim().lowercase()

    /**
     * The other correct ways to write the line for [person] in [tense], each written like the line's
     * own form (« me paye », « assois-toi »): the second spelling of verbs in -ayer, the second
     * conjugation of asseoir, « je puis », « voulez » for « veuillez », « il cherra » for « il choira »,
     * « il éclot » for « il éclôt », and « il a dissout », as the 1990 reform writes the participle to match « dissoute ».
     */
    fun alternatives(infinitive: String, tense: VerbTense, person: Int): List<String> {
        val table = conjugate(infinitive) ?: return emptyList()
        val form = table.tenses[tense]?.getOrNull(person)?.form?.takeIf { it.isNotBlank() } ?: return emptyList()
        val base = baseOf(infinitive)
        val out = ArrayList<String>(1)
        if (base.endsWith("ayer")) {
            // « paie », « paierai », « paient » are also « paye », « payerai », « payent ».
            val stem = base.dropLast(2)
            out += form.replaceFirst(stem.dropLast(1) + "ie", stem + "e")
        }
        if (base in ASSEOIR) out += ASSEOIR_IN_OI.fold(form) { text, (pattern, to) -> pattern.replace(text, to) }
        if (base in CHOIR && (tense == VerbTense.FuturSimple || tense == VerbTense.Conditionnel)) out += olderFuture(form)
        if (base == "pouvoir" && tense == VerbTense.Present && person == 0) out += form.replace("peux", "puis")
        // « ne m'en veux pas », « ne m'en voulez pas » (TLFi).
        if (base == "vouloir" && tense == VerbTense.Imperatif) VOULOIR_IMPERATIVE.getOrNull(person)?.let { out += it }
        // « il éclot », as the 1990 reform and the Académie write it.
        if (base == "éclore" && tense == VerbTense.Present) out += form.replace("éclôt", "éclot")
        if (table.pastParticiple.endsWith("ous") && !table.reflexive && form.endsWith(" " + table.pastParticiple)) {
            out += form.dropLast(1) + "t"
        }
        return out.filter { it != form }.distinct()
    }

    /** « choira » to « cherra », « décherrait » for « déchoirait ». */
    private fun olderFuture(form: String): String = form.replace("choir", "cherr")

    /**
     * Every one-word form of [infinitive] that a text can use: the simple tenses, both participles with
     * the past participle's agreements, the second spellings of [alternatives], and the imparfait du
     * subjonctif (« qu'il confiât », « qu'ils vinssent »).
     * Empty for a verb the conjugator doesn't know.
     */
    fun wordForms(infinitive: String): Set<String> {
        val base = baseOf(infinitive)
        if (base.isEmpty() || ' ' in base || base in UNSUPPORTED) return emptySet()
        val raw = conjugateBase(base) ?: return emptySet()
        val forms = LinkedHashSet<String>()
        // Every person, also of a verb whose table shows only some: a text may still use them.
        listOf(raw.present, raw.imparfait, raw.futur, raw.conditionnel, raw.subjonctif, raw.passeSimple, raw.imperatif.orEmpty())
            .forEach { forms += it }
        forms += imparfaitDuSubjonctif(raw.passeSimple)
        forms += raw.presentParticiple
        forms += raw.pastParticiple
        if (raw.pastParticiple.isNotEmpty()) forms += agreements(raw.pastParticiple)
        // The 1990 spelling drops the circumflex of « il clôt », as Lexique writes « il éclot ».
        if (base.endsWith("clore")) forms += raw.present.map { it.replace("ô", "o") }
        if (base.endsWith("ayer")) {
            val stem = base.dropLast(2)
            forms += forms.map { it.replaceFirst(stem.dropLast(1) + "ie", stem + "e") }
        }
        if (base in ASSEOIR) forms += forms.map { form -> ASSEOIR_IN_OI.fold(form) { text, (pattern, to) -> pattern.replace(text, to) } }
        if (base in CHOIR) forms += (raw.futur + raw.conditionnel).map(::olderFuture)
        if (base == "pouvoir") forms += "puis"
        // « l'empire florissait »: only for what thrives, never for flowers.
        if (base == "fleurir") forms += listOf("florissait", "florissaient")
        forms.remove("")
        return forms
    }

    /**
     * A past participle as it agrees: masculine, feminine, masculine plural, feminine plural. « dû »,
     * « crû » and « mû » keep their accent only in the first (« due », « crus »), and « absous » and
     * « dissous » end in -oute.
     */
    fun agreedParticiples(participle: String): List<String> {
        val stem = participle.removeSuffix("û").let { if (it.length < participle.length) it + "u" else it }
        val feminine = if (stem.endsWith("ous")) stem.dropLast(1) + "te" else "${stem}e"
        val plural = if (stem.endsWith("s") || stem.endsWith("x")) stem else "${stem}s"
        return listOf(participle, feminine, plural, "${feminine}s")
    }

    /** Every spelling of a participle's agreements, with « absout » and « absouts » as the 1990 reform writes them. */
    private fun agreements(participle: String): List<String> =
        agreedParticiples(participle) + if (participle.endsWith("ous")) listOf("t", "ts").map { participle.dropLast(1) + it } else emptyList()

    /**
     * « que je parlasse, qu'il parlât, qu'ils parlassent »: every verb makes it from its passé simple,
     * « tu parlas », « tu finis », « tu vins », with a circumflex in the third person, « il parla » to
     * « qu'il parlât ». An impersonal verb only has that person: « il fallut », « qu'il fallût ».
     */
    private fun imparfaitDuSubjonctif(passeSimple: List<String>): List<String> {
        if (passeSimple.size == 1) return listOf(circumflexed(passeSimple[0]))
        val stem = passeSimple.getOrNull(1)?.takeIf { it.endsWith("s") }?.dropLast(1) ?: return emptyList()
        return listOf("${stem}sse", "${stem}sses", circumflexed(passeSimple[2]), "${stem}ssions", "${stem}ssiez", "${stem}ssent")
    }

    /** « parla » to « parlât », « finit » to « finît », « vint » to « vînt »; « haït » and « crût » stay. */
    private fun circumflexed(third: String): String {
        val body = third.removeSuffix("t")
        val at = body.indexOfLast { it in "aiuïû" }
        val vowel = body.getOrNull(at)?.let { CIRCUMFLEX[it] } ?: return body + "t"
        return body.substring(0, at) + vowel + body.substring(at + 1) + "t"
    }

    private val CIRCUMFLEX = mapOf('a' to 'â', 'i' to 'î', 'u' to 'û')

    /** The past participle [conjugate] gives [term], worked out without making every tense: taps ask for it often. */
    fun pastParticiple(term: String): String? {
        val trimmed = term.trim()
        if (trimmed.isEmpty() || "/" in trimmed || "(" in trimmed || "+" in trimmed) return null
        val base = REFLEXIVE.replace(trimmed, "").trim().lowercase()
        if (base.isEmpty() || ' ' in base || base in UNSUPPORTED) return null
        return conjugateBase(base)?.pastParticiple
    }

    fun conjugate(term: String, pos: String? = "verbe"): VerbConjugation? = conjugate(term, pos, otherAuxiliary = false)

    /** The table of a verb that takes either auxiliary, « disparaître », with the one [conjugate] doesn't use. Null for the rest. */
    fun withOtherAuxiliary(infinitive: String): VerbConjugation? =
        if (infinitive.trim() in EITHER_AUXILIARY) conjugate(infinitive, "verbe", otherAuxiliary = true) else null

    private fun conjugate(term: String, pos: String?, otherAuxiliary: Boolean): VerbConjugation? {
        if (pos == null || !pos.lowercase().startsWith("verb")) return null
        val trimmed = term.trim()
        if (trimmed.isEmpty() || "/" in trimmed || "(" in trimmed || "+" in trimmed) return null
        val base = REFLEXIVE.replace(trimmed, "").trim().lowercase()
        if (base.isEmpty() || ' ' in base || base in UNSUPPORTED) return null
        val reflexive = REFLEXIVE.containsMatchIn(trimmed) || base in ALWAYS_REFLEXIVE

        val raw = conjugateBase(base) ?: return null
        val aux = if (reflexive || (base in ETRE_VERBS) != otherAuxiliary) VerbAuxiliary.Etre else VerbAuxiliary.Avoir
        val tenses = linkedMapOf<VerbTense, List<ConjugatedLine>>()
        fun simple(tense: VerbTense, forms: List<String>, subjunctive: Boolean = false) {
            if (forms.isNotEmpty()) tenses[tense] = formatSimple(forms, reflexive, base, subjunctive, raw.impersonal)
        }
        // A verb with no past participle in use (« paître », « seoir ») has no compound tenses.
        fun compound(tense: VerbTense, avoir: List<String>, etre: List<String>, subjunctive: Boolean = false) {
            if (raw.pastParticiple.isEmpty()) return
            tenses[tense] = formatCompound(
                raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) etre else avoir,
                reflexive, base, subjunctive, raw.impersonal,
            )
        }
        // « je vais faillir » isn't said where the present isn't, nor « il va seoir ».
        val periphrastic = raw.present.isNotEmpty() && base != "seoir"
        simple(VerbTense.Present, raw.present)
        compound(VerbTense.PasseCompose, AUX_AVOIR_PRES, AUX_ETRE_PRES)
        simple(VerbTense.Imparfait, raw.imparfait)
        if (periphrastic) tenses[VerbTense.FuturProche] = formatPeriphrastic(ALLER_PRES, prep = null, base, reflexive, raw.impersonal)
        simple(VerbTense.FuturSimple, raw.futur)
        compound(VerbTense.PlusQueParfait, AUX_AVOIR_IMP, AUX_ETRE_IMP)
        simple(VerbTense.Conditionnel, raw.conditionnel)
        compound(VerbTense.ConditionnelPasse, AUX_AVOIR_COND, AUX_ETRE_COND)
        compound(VerbTense.FuturAnterieur, AUX_AVOIR_FUT, AUX_ETRE_FUT)
        simple(VerbTense.Subjonctif, raw.subjonctif, subjunctive = true)
        compound(VerbTense.SubjonctifPasse, AUX_AVOIR_SUBJ, AUX_ETRE_SUBJ, subjunctive = true)
        if (!raw.impersonal && raw.imperatif != null) {
            tenses[VerbTense.Imperatif] = formatImperatif(raw.imperatif, reflexive)
        }
        // « Il va falloir » is said every day, « il vient de falloir » never.
        if (periphrastic && base != "falloir") tenses[VerbTense.PasseRecent] = formatPeriphrastic(VENIR_PRES, prep = "de", base, reflexive, raw.impersonal)
        simple(VerbTense.PasseSimple, raw.passeSimple)
        compound(VerbTense.PasseAnterieur, AUX_AVOIR_PS, AUX_ETRE_PS)
        simple(VerbTense.SubjonctifImparfait, imparfaitDuSubjonctif(raw.passeSimple), subjunctive = true)
        compound(VerbTense.SubjonctifPlusQueParfait, AUX_AVOIR_SUBJ_IMP, AUX_ETRE_SUBJ_IMP, subjunctive = true)
        if (base in THIRD_PERSON_ONLY) {
            tenses.remove(VerbTense.Imperatif)
            for ((tense, lines) in tenses) {
                if (lines.size == 6) tenses[tense] = lines.mapIndexed { i, line -> if (i == 2 || i == 5) line else line.copy(form = "", spoken = "") }
            }
        }

        return VerbConjugation(
            infinitive = trimmed,
            reflexive = reflexive,
            auxiliary = aux,
            pastParticiple = raw.pastParticiple,
            presentParticiple = raw.presentParticiple,
            otherForms = otherForms(raw, base, reflexive, aux),
            tenses = tenses,
            participleAgrees = aux == VerbAuxiliary.Etre && !(reflexive && base in INVARIABLE_REFLEXIVE),
            otherAuxiliary = if (reflexive) null else otherAuxiliary(base),
        )
    }

    private fun formatPeriphrastic(
        auxForms: List<String>,
        prep: String?,
        base: String,
        reflexive: Boolean,
        impersonal: Boolean,
    ): List<ConjugatedLine> {
        fun tail(person: Int?): String {
            val inf = if (person != null) withPronoun(person, base, base) else base
            return when (prep) {
                null -> inf
                "de" -> if (person == null && elides(base, base)) "d’$inf" else "de $inf"
                else -> "$prep $inf"
            }
        }
        if (impersonal) {
            val form = "${auxForms[2]} ${tail(null)}"
            return listOf(ConjugatedLine("il", form, "il $form"))
        }
        return List(6) { i ->
            val form = "${auxForms[i]} ${tail(i.takeIf { reflexive })}"
            ConjugatedLine(SUBJECTS[i], form, "${SPOKEN_SUBJECTS[i]} $form")
        }
    }

    private fun otherForms(raw: RawForms, base: String, reflexive: Boolean, aux: VerbAuxiliary): Map<VerbForm, String> {
        val forms = linkedMapOf<VerbForm, String>()
        val etre = aux == VerbAuxiliary.Etre
        val compound = raw.pastParticiple.isNotEmpty() && base !in NO_COMPOUND_TENSES
        if (compound) {
            forms[VerbForm.InfinitifPasse] = (if (reflexive) "s’être" else if (etre) "être" else "avoir") + " " + raw.pastParticiple
        }
        if (raw.presentParticiple.isNotEmpty()) {
            val se = if (!reflexive) "" else if (elides(raw.presentParticiple, base)) "s’" else "se "
            forms[VerbForm.ParticipePresent] = se + raw.presentParticiple
        }
        if (compound) {
            forms[VerbForm.ParticipePasseCompose] = (if (reflexive) "s’étant" else if (etre) "étant" else "ayant") + " " + raw.pastParticiple
        }
        forms[VerbForm.ParticipePresent]?.let { forms[VerbForm.Gerondif] = "en $it" }
        return forms
    }

    private fun elides(word: String, base: String): Boolean {
        val first = word.firstOrNull()?.lowercaseChar() ?: return false
        if (first in VOWELS) return true
        return first == 'h' && base !in H_ASPIRE
    }

    private fun formatSimple(
        forms: List<String>,
        reflexive: Boolean,
        base: String,
        subjunctive: Boolean,
        impersonal: Boolean,
    ): List<ConjugatedLine> {
        if (impersonal) {
            val f = forms[0]
            val p = if (subjunctive) "qu’il" else "il"
            return listOf(ConjugatedLine(p, f, "$p $f"))
        }
        return List(6) { i ->
            val verb = forms[i]
            // A person the verb doesn't have: « nous » of « frire ».
            if (verb.isBlank()) return@List ConjugatedLine((if (subjunctive) SUBJUNCTIVE_SUBJECTS else SUBJECTS)[i], "", "")
            line(i, verb, if (reflexive) withPronoun(i, verb, base) else verb, reflexive, base, subjunctive)
        }
    }

    /** [verb] after « me », « te », « se », and so on, for the subject at [person] in [SUBJECTS]. */
    private fun withPronoun(person: Int, verb: String, base: String): String {
        val pronoun = REFLEXIVE_PRONOUNS[person]
        return if (pronoun.length == 2 && elides(verb, base)) "${pronoun[0]}’$verb" else "$pronoun $verb"
    }

    /** The line for the subject at [person] in [SUBJECTS]. [form] is what follows it, and [verb] the conjugated word in that. */
    private fun line(person: Int, verb: String, form: String, reflexive: Boolean, base: String, subjunctive: Boolean): ConjugatedLine {
        if (person == 0 && !reflexive && elides(verb, base)) {
            val je = if (subjunctive) "que j’" else "j’"
            return ConjugatedLine(je, form, je + form)
        }
        val subject = (if (subjunctive) SUBJUNCTIVE_SUBJECTS else SUBJECTS)[person]
        val spoken = (if (subjunctive) SPOKEN_SUBJUNCTIVE_SUBJECTS else SPOKEN_SUBJECTS)[person]
        return ConjugatedLine(subject, form, "$spoken $form")
    }

    private fun formatCompound(
        pp: String,
        aux: VerbAuxiliary,
        auxForms: List<String>,
        reflexive: Boolean,
        base: String,
        subjunctive: Boolean,
        impersonal: Boolean,
    ): List<ConjugatedLine> {
        if (impersonal) {
            val auxForm = auxForms[2]
            val p = if (subjunctive) "qu’il" else "il"
            return listOf(ConjugatedLine(p, "$auxForm $pp", "$p $auxForm $pp"))
        }
        val agrees = aux == VerbAuxiliary.Etre && !(reflexive && base in INVARIABLE_REFLEXIVE)
        val pluralPp = if (agrees) agreedParticiples(pp)[2] else pp
        return List(6) { i ->
            val auxiliary = auxForms[i]
            val form = (if (reflexive) withPronoun(i, auxiliary, base) else auxiliary) + " " + (if (i >= 3) pluralPp else pp)
            line(i, auxiliary, form, reflexive, base, subjunctive)
        }
    }

    private fun formatImperatif(forms: List<String>, reflexive: Boolean): List<ConjugatedLine> {
        val labels = listOf("(tu)", "(nous)", "(vous)")
        val suffixes = listOf("-toi", "-nous", "-vous")
        return List(3) { i ->
            if (forms[i].isBlank()) return@List ConjugatedLine(labels[i], "", "")
            val f = if (reflexive) "${forms[i]}${suffixes[i]}" else forms[i]
            ConjugatedLine(labels[i], f, f)
        }
    }

    private fun psA(stem: String, beforeA: String = stem): List<String> = listOf(
        "${beforeA}ai", "${beforeA}as", "${beforeA}a", "${beforeA}âmes", "${beforeA}âtes", "${stem}èrent",
    )

    private fun psI(stem: String): List<String> = listOf(
        "${stem}is", "${stem}is", "${stem}it", "${stem}îmes", "${stem}îtes", "${stem}irent",
    )

    private fun psU(stem: String): List<String> = listOf(
        "${stem}us", "${stem}us", "${stem}ut", "${stem}ûmes", "${stem}ûtes", "${stem}urent",
    )

    private fun psIn(stem: String): List<String> = listOf(
        "${stem}ins", "${stem}ins", "${stem}int", "${stem}înmes", "${stem}întes", "${stem}inrent",
    )

    private fun defaultImperatif(present: List<String>): List<String> {
        val tu = if (present[0].endsWith("e")) present[0] else present[1]
        return listOf(tu, present[3], present[4])
    }

    private fun conjugateBase(v: String): RawForms? {
        exactIrregular(v)?.let { return it }
        compoundIrregular(v)?.let { return it }
        return when {
            v.endsWith("er") && v.length > 2 -> conjugateEr(v)
            v.endsWith("ir") && !v.endsWith("oir") && v.length > 2 -> conjugateRegularIr(v)
            v.endsWith("re") && v.length > 3 -> conjugateRegularRe(v)
            else -> null
        }
    }

    private fun build(
        present: List<String>,
        impStem: String,
        futStem: String,
        passeSimple: List<String>,
        subjStem: String = impStem,
        subjPluralStem: String = impStem,
        subjOverride: List<String>? = null,
        imperatif: List<String>? = defaultImperatif(present),
        pp: String,
        presPart: String = "${impStem}ant",
    ): RawForms = RawForms(
        present = present,
        imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { impStem + it },
        futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { futStem + it },
        conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { futStem + it },
        subjonctif = subjOverride ?: listOf(
            "${subjStem}e", "${subjStem}es", "${subjStem}e",
            "${subjPluralStem}ions", "${subjPluralStem}iez", "${subjStem}ent",
        ),
        passeSimple = passeSimple,
        imperatif = imperatif,
        pastParticiple = pp,
        presentParticiple = presPart,
    )

    private fun exactIrregular(v: String): RawForms? = when (v) {
        "être" -> RawForms(
            present = listOf("suis", "es", "est", "sommes", "êtes", "sont"),
            imparfait = listOf("étais", "étais", "était", "étions", "étiez", "étaient"),
            futur = listOf("serai", "seras", "sera", "serons", "serez", "seront"),
            conditionnel = listOf("serais", "serais", "serait", "serions", "seriez", "seraient"),
            subjonctif = listOf("sois", "sois", "soit", "soyons", "soyez", "soient"),
            passeSimple = psU("f"),
            imperatif = listOf("sois", "soyons", "soyez"),
            pastParticiple = "été",
            presentParticiple = "étant",
        )
        "avoir" -> RawForms(
            present = listOf("ai", "as", "a", "avons", "avez", "ont"),
            imparfait = listOf("avais", "avais", "avait", "avions", "aviez", "avaient"),
            futur = listOf("aurai", "auras", "aura", "aurons", "aurez", "auront"),
            conditionnel = listOf("aurais", "aurais", "aurait", "aurions", "auriez", "auraient"),
            subjonctif = listOf("aie", "aies", "ait", "ayons", "ayez", "aient"),
            passeSimple = psU("e"),
            imperatif = listOf("aie", "ayons", "ayez"),
            pastParticiple = "eu",
            presentParticiple = "ayant",
        )
        "aller" -> RawForms(
            present = listOf("vais", "vas", "va", "allons", "allez", "vont"),
            imparfait = listOf("allais", "allais", "allait", "allions", "alliez", "allaient"),
            futur = listOf("irai", "iras", "ira", "irons", "irez", "iront"),
            conditionnel = listOf("irais", "irais", "irait", "irions", "iriez", "iraient"),
            subjonctif = listOf("aille", "ailles", "aille", "allions", "alliez", "aillent"),
            passeSimple = psA("all"),
            imperatif = listOf("va", "allons", "allez"),
            pastParticiple = "allé",
            presentParticiple = "allant",
        )
        "pouvoir" -> build(
            present = listOf("peux", "peux", "peut", "pouvons", "pouvez", "peuvent"),
            impStem = "pouv", futStem = "pourr", passeSimple = psU("p"),
            subjStem = "puiss", subjPluralStem = "puiss",
            imperatif = null, pp = "pu",
        )
        "vouloir", "revouloir" -> {
            val p = v.removeSuffix("vouloir")
            build(
                present = listOf("${p}veux", "${p}veux", "${p}veut", "${p}voulons", "${p}voulez", "${p}veulent"),
                impStem = "${p}voul", futStem = "${p}voudr", passeSimple = psU("${p}voul"),
                subjStem = "${p}veuill", subjPluralStem = "${p}voul",
                imperatif = listOf("${p}veuille", "${p}veuillons", "${p}veuillez"), pp = "${p}voulu",
            )
        }
        "savoir" -> build(
            present = listOf("sais", "sais", "sait", "savons", "savez", "savent"),
            impStem = "sav", futStem = "saur", passeSimple = psU("s"),
            subjStem = "sach", subjPluralStem = "sach",
            imperatif = listOf("sache", "sachons", "sachez"), pp = "su", presPart = "sachant",
        )
        "devoir" -> build(
            present = listOf("dois", "dois", "doit", "devons", "devez", "doivent"),
            impStem = "dev", futStem = "devr", passeSimple = psU("d"),
            subjStem = "doiv", subjPluralStem = "dev",
            imperatif = null, pp = "dû",
        )
        "falloir" -> RawForms(
            present = listOf("faut"),
            imparfait = listOf("fallait"),
            futur = listOf("faudra"),
            conditionnel = listOf("faudrait"),
            subjonctif = listOf("faille"),
            passeSimple = listOf("fallut"),
            imperatif = null,
            pastParticiple = "fallu",
            presentParticiple = "",
            impersonal = true,
        )
        "pleuvoir" -> RawForms(
            present = listOf("pleut"),
            imparfait = listOf("pleuvait"),
            futur = listOf("pleuvra"),
            conditionnel = listOf("pleuvrait"),
            subjonctif = listOf("pleuve"),
            passeSimple = listOf("plut"),
            imperatif = null,
            pastParticiple = "plu",
            presentParticiple = "pleuvant",
            impersonal = true,
        )
        "neiger" -> RawForms(
            present = listOf("neige"),
            imparfait = listOf("neigeait"),
            futur = listOf("neigera"),
            conditionnel = listOf("neigerait"),
            subjonctif = listOf("neige"),
            passeSimple = listOf("neigea"),
            imperatif = null,
            pastParticiple = "neigé",
            presentParticiple = "neigeant",
            impersonal = true,
        )
        "venter" -> RawForms(
            present = listOf("vente"),
            imparfait = listOf("ventait"),
            futur = listOf("ventera"),
            conditionnel = listOf("venterait"),
            subjonctif = listOf("vente"),
            passeSimple = listOf("venta"),
            imperatif = null,
            pastParticiple = "venté",
            presentParticiple = "ventant",
            impersonal = true,
        )
        "boire", "reboire" -> {
            val p = v.removeSuffix("boire")
            build(
                present = listOf("${p}bois", "${p}bois", "${p}boit", "${p}buvons", "${p}buvez", "${p}boivent"),
                impStem = "${p}buv", futStem = "${p}boir", passeSimple = psU("${p}b"),
                subjStem = "${p}boiv", subjPluralStem = "${p}buv", pp = "${p}bu",
            )
        }
        "croire" -> build(
            present = listOf("crois", "crois", "croit", "croyons", "croyez", "croient"),
            impStem = "croy", futStem = "croir", passeSimple = psU("cr"),
            subjStem = "croi", subjPluralStem = "croy", pp = "cru",
        )
        "mourir" -> build(
            present = listOf("meurs", "meurs", "meurt", "mourons", "mourez", "meurent"),
            impStem = "mour", futStem = "mourr", passeSimple = psU("mour"),
            subjStem = "meur", subjPluralStem = "mour", pp = "mort",
        )
        "asseoir", "rasseoir" -> {
            val p = v.removeSuffix("asseoir")
            build(
                present = listOf("${p}assieds", "${p}assieds", "${p}assied", "${p}asseyons", "${p}asseyez", "${p}asseyent"),
                impStem = "${p}assey", futStem = "${p}assiér", passeSimple = psI("${p}ass"),
                subjStem = "${p}assey", subjPluralStem = "${p}assey", pp = "${p}assis",
            )
        }
        "résoudre" -> build(
            present = listOf("résous", "résous", "résout", "résolvons", "résolvez", "résolvent"),
            impStem = "résolv", futStem = "résoudr", passeSimple = psU("résol"),
            subjStem = "résolv", subjPluralStem = "résolv", pp = "résolu",
        )
        "suffire" -> build(
            present = listOf("suffis", "suffis", "suffit", "suffisons", "suffisez", "suffisent"),
            impStem = "suffis", futStem = "suffir", passeSimple = psI("suff"), pp = "suffi",
        )
        "envoyer", "renvoyer" -> {
            val p = v.removeSuffix("envoyer")
            build(
                present = listOf("${p}envoie", "${p}envoies", "${p}envoie", "${p}envoyons", "${p}envoyez", "${p}envoient"),
                impStem = "${p}envoy", futStem = "${p}enverr", passeSimple = psA("${p}envoy"),
                subjStem = "${p}envoi", subjPluralStem = "${p}envoy", pp = "${p}envoyé",
            )
        }
        "haïr" -> build(
            present = listOf("hais", "hais", "hait", "haïssons", "haïssez", "haïssent"),
            impStem = "haïss", futStem = "haïr",
            passeSimple = listOf("haïs", "haïs", "haït", "haïmes", "haïtes", "haïrent"), pp = "haï",
        )
        "maudire" -> build(
            present = listOf("maudis", "maudis", "maudit", "maudissons", "maudissez", "maudissent"),
            impStem = "maudiss", futStem = "maudir", passeSimple = psI("maud"), pp = "maudit",
        )
        "circoncire" -> build(
            present = listOf("circoncis", "circoncis", "circoncit", "circoncisons", "circoncisez", "circoncisent"),
            impStem = "circoncis", futStem = "circoncir", passeSimple = psI("circonc"), pp = "circoncis",
        )
        "croître" -> build(
            present = listOf("croîs", "croîs", "croît", "croissons", "croissez", "croissent"),
            impStem = "croiss", futStem = "croîtr",
            // With a circumflex throughout, unlike « accroître », to tell it from « croire »: « il crût ».
            passeSimple = listOf("crûs", "crûs", "crût", "crûmes", "crûtes", "crûrent"), pp = "crû",
        )
        "foutre" -> build(
            present = listOf("fous", "fous", "fout", "foutons", "foutez", "foutent"),
            impStem = "fout", futStem = "foutr", passeSimple = emptyList(), pp = "foutu",
        )
        // Only in the passé simple, the future, the conditional and the compound tenses: « j'ai failli tomber ».
        "faillir" -> RawForms(
            present = emptyList(),
            imparfait = emptyList(),
            futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "faillir$it" },
            conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "faillir$it" },
            subjonctif = emptyList(),
            passeSimple = psI("faill"),
            imperatif = null,
            pastParticiple = "failli",
            presentParticiple = "faillant",
        )
        // « il frit », but « nous faisons frire »: no plural in the present, no imparfait or subjunctive.
        "frire" -> RawForms(
            present = listOf("fris", "fris", "frit", "", "", ""),
            imparfait = emptyList(),
            futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "frir$it" },
            conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "frir$it" },
            subjonctif = emptyList(),
            passeSimple = emptyList(),
            imperatif = listOf("fris", "", ""),
            pastParticiple = "frit",
            presentParticiple = "",
        )
        // Only the singular of the present and the compound tenses: « il a forfait à l'honneur ».
        "forfaire" -> RawForms(
            present = listOf("forfais", "forfais", "forfait", "", "", ""),
            imparfait = emptyList(),
            futur = emptyList(),
            conditionnel = emptyList(),
            subjonctif = emptyList(),
            passeSimple = emptyList(),
            imperatif = listOf("forfais", "", ""),
            pastParticiple = "forfait",
            presentParticiple = "",
        )
        "choir" -> RawForms(
            // « nous choyons, vous choyez » are out of use, and spelled like « choyer ».
            present = listOf("chois", "chois", "choit", "", "", "choient"),
            imparfait = emptyList(),
            futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "choir$it" },
            conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "choir$it" },
            subjonctif = emptyList(),
            passeSimple = psU("ch"),
            imperatif = null,
            pastParticiple = "chu",
            presentParticiple = "",
        )
        "déchoir" -> RawForms(
            present = listOf("déchois", "déchois", "déchoit", "déchoyons", "déchoyez", "déchoient"),
            imparfait = emptyList(),
            futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "déchoir$it" },
            conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "déchoir$it" },
            subjonctif = listOf("déchoie", "déchoies", "déchoie", "déchoyions", "déchoyiez", "déchoient"),
            passeSimple = psU("déch"),
            imperatif = null,
            pastParticiple = "déchu",
            presentParticiple = "",
        )
        "échoir" -> build(
            present = listOf("échois", "échois", "échoit", "échoyons", "échoyez", "échoient"),
            impStem = "échoy", futStem = "échoir", passeSimple = psU("éch"),
            subjStem = "échoi", subjPluralStem = "échoy", imperatif = null, pp = "échu", presPart = "échéant",
        )
        "seoir" -> build(
            present = listOf("sieds", "sieds", "sied", "seyons", "seyez", "siéent"),
            impStem = "sey", futStem = "siér", passeSimple = emptyList(),
            subjOverride = listOf("siée", "siées", "siée", "seyions", "seyiez", "siéent"),
            imperatif = null, pp = "",
        )
        // No passé simple, and « pu » belongs to falconry: no compound tenses.
        "paître" -> build(
            present = listOf("pais", "pais", "paît", "paissons", "paissez", "paissent"),
            impStem = "paiss", futStem = "paîtr", passeSimple = emptyList(), pp = "",
        )
        // Only the infinitive and the compound tenses: « il est dépourvu de tout ».
        "dépourvoir" -> RawForms(
            present = emptyList(),
            imparfait = emptyList(),
            futur = emptyList(),
            conditionnel = emptyList(),
            subjonctif = emptyList(),
            passeSimple = emptyList(),
            imperatif = null,
            pastParticiple = "dépourvu",
            presentParticiple = "",
        )
        else -> null
    }

    private fun compoundIrregular(v: String): RawForms? {
        if (v == "faire" || v.endsWith("faire")) {
            val p = v.removeSuffix("faire")
            return build(
                present = listOf("${p}fais", "${p}fais", "${p}fait", "${p}faisons", "${p}faites", "${p}font"),
                impStem = "${p}fais", futStem = "${p}fer", passeSimple = psI("${p}f"),
                subjStem = "${p}fass", subjPluralStem = "${p}fass", pp = "${p}fait",
            )
        }
        if (v == "dire" || v == "redire") {
            val p = v.removeSuffix("dire")
            return build(
                present = listOf("${p}dis", "${p}dis", "${p}dit", "${p}disons", "${p}dites", "${p}disent"),
                impStem = "${p}dis", futStem = "${p}dir", passeSimple = psI("${p}d"), pp = "${p}dit",
            )
        }
        if (v in setOf("interdire", "prédire", "contredire", "médire", "dédire")) {
            val p = v.removeSuffix("dire")
            return build(
                present = listOf("${p}dis", "${p}dis", "${p}dit", "${p}disons", "${p}disez", "${p}disent"),
                impStem = "${p}dis", futStem = "${p}dir", passeSimple = psI("${p}d"), pp = "${p}dit",
            )
        }
        if (v == "prendre" || v.endsWith("prendre")) {
            val p = v.removeSuffix("prendre")
            return build(
                present = listOf("${p}prends", "${p}prends", "${p}prend", "${p}prenons", "${p}prenez", "${p}prennent"),
                impStem = "${p}pren", futStem = "${p}prendr", passeSimple = psI("${p}pr"),
                subjStem = "${p}prenn", subjPluralStem = "${p}pren", pp = "${p}pris",
            )
        }
        if (v == "mettre" || v.endsWith("mettre")) {
            val p = v.removeSuffix("mettre")
            return build(
                present = listOf("${p}mets", "${p}mets", "${p}met", "${p}mettons", "${p}mettez", "${p}mettent"),
                impStem = "${p}mett", futStem = "${p}mettr", passeSimple = psI("${p}m"), pp = "${p}mis",
            )
        }
        if (v == "venir" || v.endsWith("venir")) {
            val p = v.removeSuffix("venir")
            return build(
                present = listOf("${p}viens", "${p}viens", "${p}vient", "${p}venons", "${p}venez", "${p}viennent"),
                impStem = "${p}ven", futStem = "${p}viendr", passeSimple = psIn("${p}v"),
                subjStem = "${p}vienn", subjPluralStem = "${p}ven", pp = "${p}venu",
            )
        }
        if (v == "tenir" || v.endsWith("tenir")) {
            val p = v.removeSuffix("tenir")
            return build(
                present = listOf("${p}tiens", "${p}tiens", "${p}tient", "${p}tenons", "${p}tenez", "${p}tiennent"),
                impStem = "${p}ten", futStem = "${p}tiendr", passeSimple = psIn("${p}t"),
                subjStem = "${p}tienn", subjPluralStem = "${p}ten", pp = "${p}tenu",
            )
        }
        if (v == "voir" || v in setOf("revoir", "entrevoir", "prévoir", "pourvoir")) {
            val p = v.removeSuffix("voir")
            val fut = if (v == "prévoir" || v == "pourvoir") "${p}voir" else "${p}verr"
            val ps = if (v == "pourvoir") psU("${p}v") else psI("${p}v")
            return build(
                present = listOf("${p}vois", "${p}vois", "${p}voit", "${p}voyons", "${p}voyez", "${p}voient"),
                impStem = "${p}voy", futStem = fut, passeSimple = ps,
                subjStem = "${p}voi", subjPluralStem = "${p}voy", pp = "${p}vu",
            )
        }
        if (v.endsWith("cevoir")) {
            val p = v.removeSuffix("cevoir")
            return build(
                present = listOf("${p}çois", "${p}çois", "${p}çoit", "${p}cevons", "${p}cevez", "${p}çoivent"),
                impStem = "${p}cev", futStem = "${p}cevr", passeSimple = psU("${p}ç"),
                subjStem = "${p}çoiv", subjPluralStem = "${p}cev", pp = "${p}çu",
            )
        }
        if (v == "valoir" || v == "équivaloir" || v == "prévaloir" || v == "revaloir") {
            val p = v.removeSuffix("valoir")
            val subj = if (v == "prévaloir") "${p}val" else "${p}vaill"
            return build(
                present = listOf("${p}vaux", "${p}vaux", "${p}vaut", "${p}valons", "${p}valez", "${p}valent"),
                impStem = "${p}val", futStem = "${p}vaudr", passeSimple = psU("${p}val"),
                subjStem = subj, subjPluralStem = "${p}val", pp = "${p}valu",
            )
        }
        for (root in listOf("ouvrir", "couvrir", "offrir", "souffrir")) {
            if (v == root || v.endsWith(root)) {
                val stem = v.removeSuffix("ir")
                val ppStem = v.removeSuffix("rir")
                return build(
                    present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
                    impStem = stem, futStem = v, passeSimple = psI(stem), pp = "${ppStem}ert",
                )
            }
        }
        for (root in listOf("partir", "sortir", "dormir", "mentir", "sentir", "servir", "repentir")) {
            if (v == root || (v.endsWith(root) && v !in setOf("assortir", "répartir", "impartir", "asservir"))) {
                val stem = v.removeSuffix("ir")
                val short = stem.dropLast(1)
                return build(
                    present = listOf("${short}s", "${short}s", "${short}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                    impStem = stem, futStem = v, passeSimple = psI(stem), pp = "${stem}i",
                )
            }
        }
        if (v == "courir" || v.endsWith("courir")) {
            val p = v.removeSuffix("courir")
            return build(
                present = listOf("${p}cours", "${p}cours", "${p}court", "${p}courons", "${p}courez", "${p}courent"),
                impStem = "${p}cour", futStem = "${p}courr", passeSimple = psU("${p}cour"), pp = "${p}couru",
            )
        }
        if (v == "cueillir" || v.endsWith("cueillir")) {
            val stem = v.removeSuffix("ir")
            return build(
                present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}er", passeSimple = psI(stem), pp = "${stem}i",
            )
        }
        if (v == "assaillir" || v == "tressaillir" || v == "défaillir") {
            val stem = v.removeSuffix("ir")
            return build(
                present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = v, passeSimple = psI(stem), pp = "${stem}i",
            )
        }
        if (v == "fuir" || v == "enfuir") {
            val p = v.removeSuffix("fuir")
            return build(
                present = listOf("${p}fuis", "${p}fuis", "${p}fuit", "${p}fuyons", "${p}fuyez", "${p}fuient"),
                impStem = "${p}fuy", futStem = "${p}fuir", passeSimple = psI("${p}fu"),
                subjStem = "${p}fui", subjPluralStem = "${p}fuy", pp = "${p}fui",
            )
        }
        if (v.endsWith("quérir")) {
            val p = v.removeSuffix("quérir")
            return build(
                present = listOf("${p}quiers", "${p}quiers", "${p}quiert", "${p}quérons", "${p}quérez", "${p}quièrent"),
                impStem = "${p}quér", futStem = "${p}querr", passeSimple = psI("${p}qu"),
                subjStem = "${p}quièr", subjPluralStem = "${p}quér", pp = "${p}quis",
            )
        }
        if (v == "vêtir" || v == "revêtir" || v == "dévêtir") {
            val stem = v.removeSuffix("ir")
            return build(
                present = listOf("${stem}s", "${stem}s", stem, "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = v, passeSimple = psI(stem), pp = "${stem}u",
            )
        }
        if (v == "battre" || v.endsWith("battre")) {
            val p = v.removeSuffix("battre")
            return build(
                present = listOf("${p}bats", "${p}bats", "${p}bat", "${p}battons", "${p}battez", "${p}battent"),
                impStem = "${p}batt", futStem = "${p}battr", passeSimple = psI("${p}batt"), pp = "${p}battu",
            )
        }
        if (v == "rompre" || v.endsWith("rompre")) {
            val stem = v.removeSuffix("re")
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}r", passeSimple = psI(stem), pp = "${stem}u",
            )
        }
        if (v.endsWith("uire")) {
            val stem = v.removeSuffix("re")
            // « nui », « lui » and « relui » end without a t, unlike « conduit ».
            val pp = if (v == "nuire" || v == "luire" || v == "reluire") stem else "${stem}t"
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}sons", "${stem}sez", "${stem}sent"),
                impStem = "${stem}s", futStem = "${stem}r", passeSimple = psI("${stem}s"), pp = pp,
            )
        }
        if (v.endsWith("aindre") || v.endsWith("eindre") || v.endsWith("oindre")) {
            val stem = v.removeSuffix("dre")
            val gnStem = stem.dropLast(1) + "gn"
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${gnStem}ons", "${gnStem}ez", "${gnStem}ent"),
                impStem = gnStem, futStem = v.dropLast(1), passeSimple = psI(gnStem), pp = "${stem}t",
            )
        }
        if (v == "naître" || v == "renaître") {
            val p = v.removeSuffix("naître")
            return build(
                present = listOf("${p}nais", "${p}nais", "${p}naît", "${p}naissons", "${p}naissez", "${p}naissent"),
                impStem = "${p}naiss", futStem = "${p}naîtr", passeSimple = psI("${p}naqu"), pp = "${p}né",
            )
        }
        if (v.endsWith("aître")) {
            val stem = v.removeSuffix("aître")
            return build(
                present = listOf("${stem}ais", "${stem}ais", "${stem}aît", "${stem}aissons", "${stem}aissez", "${stem}aissent"),
                impStem = "${stem}aiss", futStem = "${stem}aîtr", passeSimple = psU(stem), pp = "${stem}u",
            )
        }
        if (v == "écrire" || v.endsWith("crire")) {
            val stem = v.removeSuffix("re")
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}vons", "${stem}vez", "${stem}vent"),
                impStem = "${stem}v", futStem = "${stem}r", passeSimple = psI("${stem}v"), pp = "${stem}t",
            )
        }
        if (v in setOf("lire", "élire", "relire", "réélire")) {
            val p = v.removeSuffix("lire")
            return build(
                present = listOf("${p}lis", "${p}lis", "${p}lit", "${p}lisons", "${p}lisez", "${p}lisent"),
                impStem = "${p}lis", futStem = "${p}lir", passeSimple = psU("${p}l"), pp = "${p}lu",
            )
        }
        if (v == "vivre" || v.endsWith("vivre")) {
            val p = v.removeSuffix("vivre")
            return build(
                present = listOf("${p}vis", "${p}vis", "${p}vit", "${p}vivons", "${p}vivez", "${p}vivent"),
                impStem = "${p}viv", futStem = "${p}vivr", passeSimple = psU("${p}véc"), pp = "${p}vécu",
            )
        }
        if (v == "suivre" || v == "poursuivre" || v == "ensuivre") {
            val p = v.removeSuffix("suivre")
            return build(
                present = listOf("${p}suis", "${p}suis", "${p}suit", "${p}suivons", "${p}suivez", "${p}suivent"),
                impStem = "${p}suiv", futStem = "${p}suivr", passeSimple = psI("${p}suiv"), pp = "${p}suivi",
            )
        }
        if (v == "rire" || v == "sourire") {
            val p = v.removeSuffix("rire")
            return build(
                present = listOf("${p}ris", "${p}ris", "${p}rit", "${p}rions", "${p}riez", "${p}rient"),
                impStem = "${p}ri", futStem = "${p}rir", passeSimple = psI("${p}r"), pp = "${p}ri",
            )
        }
        if (v in setOf("plaire", "déplaire", "complaire", "taire")) {
            val stem = v.removeSuffix("re")
            val third = if (v == "taire") "tait" else "${stem.dropLast(1)}ît"
            val rootU = v.removeSuffix("aire")
            val pp = if (v == "taire") "tu" else "${rootU}u"
            return build(
                present = listOf("${stem}s", "${stem}s", third, "${stem}sons", "${stem}sez", "${stem}sent"),
                impStem = "${stem}s", futStem = "${stem}r", passeSimple = psU(rootU), pp = pp,
            )
        }
        if (v in setOf("conclure", "exclure", "inclure")) {
            val stem = v.removeSuffix("re")
            val pp = if (v == "inclure") "inclus" else stem
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}r", passeSimple = psU(v.removeSuffix("ure")), pp = pp,
            )
        }
        if (v == "bouillir" || v == "débouillir") {
            val p = v.removeSuffix("bouillir")
            return build(
                present = listOf("${p}bous", "${p}bous", "${p}bout", "${p}bouillons", "${p}bouillez", "${p}bouillent"),
                impStem = "${p}bouill", futStem = v, passeSimple = psI("${p}bouill"), pp = "${p}bouilli",
            )
        }
        if (v == "mouvoir" || v == "émouvoir" || v == "promouvoir") {
            val p = v.removeSuffix("mouvoir")
            // « mû » keeps its circumflex only in the masculine singular; « ému » and « promu » have none.
            val pp = if (p.isEmpty()) "mû" else "${p}mu"
            return build(
                present = listOf("${p}meus", "${p}meus", "${p}meut", "${p}mouvons", "${p}mouvez", "${p}meuvent"),
                impStem = "${p}mouv", futStem = "${p}mouvr", passeSimple = psU("${p}m"),
                subjStem = "${p}meuv", subjPluralStem = "${p}mouv", pp = pp,
            )
        }
        if (v == "accroître" || v == "décroître") {
            val p = v.removeSuffix("croître")
            return build(
                present = listOf("${p}crois", "${p}crois", "${p}croît", "${p}croissons", "${p}croissez", "${p}croissent"),
                impStem = "${p}croiss", futStem = "${p}croîtr", passeSimple = psU("${p}cr"), pp = "${p}cru",
            )
        }
        // The traire family has no passé simple or imparfait du subjonctif.
        if (v == "traire" || v.endsWith("traire")) {
            val p = v.removeSuffix("aire")
            return build(
                present = listOf("${p}ais", "${p}ais", "${p}ait", "${p}ayons", "${p}ayez", "${p}aient"),
                impStem = "${p}ay", futStem = "${p}air", passeSimple = emptyList(),
                subjStem = "${p}ai", subjPluralStem = "${p}ay", pp = "${p}ait",
            )
        }
        // Like résoudre, but with « absous, absoute » and no passé simple in use.
        if (v == "absoudre" || v == "dissoudre") {
            val p = v.removeSuffix("oudre")
            return build(
                present = listOf("${p}ous", "${p}ous", "${p}out", "${p}olvons", "${p}olvez", "${p}olvent"),
                impStem = "${p}olv", futStem = "${p}oudr", passeSimple = emptyList(), pp = "${p}ous",
            )
        }
        // « il clôt », with no imparfait or passé simple, and an imperative only for tu.
        if (v == "clore" || v == "éclore") {
            val p = v.removeSuffix("clore")
            return RawForms(
                present = listOf("${p}clos", "${p}clos", "${p}clôt", "${p}closons", "${p}closez", "${p}closent"),
                imparfait = emptyList(),
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${p}clor$it" },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${p}clor$it" },
                subjonctif = listOf("${p}close", "${p}closes", "${p}close", "${p}closions", "${p}closiez", "${p}closent"),
                passeSimple = emptyList(),
                imperatif = listOf("${p}clos", "", ""),
                pastParticiple = "${p}clos",
                presentParticiple = "${p}closant",
            )
        }
        if (v == "vaincre" || v == "convaincre") {
            val p = v.removeSuffix("vaincre")
            return build(
                present = listOf("${p}vaincs", "${p}vaincs", "${p}vainc", "${p}vainquons", "${p}vainquez", "${p}vainquent"),
                impStem = "${p}vainqu", futStem = "${p}vaincr", passeSimple = psI("${p}vainqu"), pp = "${p}vaincu",
            )
        }
        if (v == "coudre" || v.endsWith("coudre")) {
            val p = v.removeSuffix("coudre")
            return build(
                present = listOf("${p}couds", "${p}couds", "${p}coud", "${p}cousons", "${p}cousez", "${p}cousent"),
                impStem = "${p}cous", futStem = "${p}coudr", passeSimple = psI("${p}cous"), pp = "${p}cousu",
            )
        }
        if (v == "moudre" || v.endsWith("moudre")) {
            val p = v.removeSuffix("moudre")
            return build(
                present = listOf("${p}mouds", "${p}mouds", "${p}moud", "${p}moulons", "${p}moulez", "${p}moulent"),
                impStem = "${p}moul", futStem = "${p}moudr", passeSimple = psU("${p}moul"), pp = "${p}moulu",
            )
        }
        return null
    }

    private fun conjugateEr(v: String): RawForms {
        val stem = v.dropLast(2)
        if (stem.endsWith("g")) {
            val presStem = if (stem.endsWith("ég")) stem.dropLast(2) + "èg" else stem
            val pres = listOf("${presStem}e", "${presStem}es", "${presStem}e", "${stem}eons", "${stem}ez", "${presStem}ent")
            return RawForms(
                present = pres,
                imparfait = listOf("${stem}eais", "${stem}eais", "${stem}eait", "${stem}ions", "${stem}iez", "${stem}eaient"),
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { v + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { v + it },
                subjonctif = listOf("${presStem}e", "${presStem}es", "${presStem}e", "${stem}ions", "${stem}iez", "${presStem}ent"),
                passeSimple = psA(stem, beforeA = "${stem}e"),
                imperatif = defaultImperatif(pres),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}eant",
            )
        }
        if (stem.endsWith("c")) {
            val cedilla = stem.dropLast(1) + "ç"
            // dépecer -> dépèce, dépècerai; rapiécer -> rapièce, rapiécerai.
            val beforeC = stem.dropLast(1)
            val g = when {
                v in E_GRAVE_VERBS && beforeC.endsWith("e") -> beforeC.dropLast(1) + "èc"
                beforeC.endsWith("é") -> beforeC.dropLast(1) + "èc"
                else -> stem
            }
            val fut = if (v in E_GRAVE_VERBS) "${g}er" else v
            val pres = listOf("${g}e", "${g}es", "${g}e", "${cedilla}ons", "${stem}ez", "${g}ent")
            return RawForms(
                present = pres,
                imparfait = listOf("${cedilla}ais", "${cedilla}ais", "${cedilla}ait", "${stem}ions", "${stem}iez", "${cedilla}aient"),
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { fut + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { fut + it },
                subjonctif = listOf("${g}e", "${g}es", "${g}e", "${stem}ions", "${stem}iez", "${g}ent"),
                passeSimple = psA(stem, beforeA = cedilla),
                imperatif = defaultImperatif(pres),
                pastParticiple = "${stem}é",
                presentParticiple = "${cedilla}ant",
            )
        }
        if (stem.endsWith("oy") || stem.endsWith("uy") || stem.endsWith("ay")) {
            val iStem = stem.dropLast(1) + "i"
            val pres = listOf("${iStem}e", "${iStem}es", "${iStem}e", "${stem}ons", "${stem}ez", "${iStem}ent")
            return RawForms(
                present = pres,
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${iStem}er$it" },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${iStem}er$it" },
                subjonctif = listOf("${iStem}e", "${iStem}es", "${iStem}e", "${stem}ions", "${stem}iez", "${iStem}ent"),
                passeSimple = psA(stem),
                imperatif = defaultImperatif(pres),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        if (v in DOUBLE_L_T && (stem.endsWith("el") || stem.endsWith("et"))) {
            val dbl = stem + stem.last()
            val pres = listOf("${dbl}e", "${dbl}es", "${dbl}e", "${stem}ons", "${stem}ez", "${dbl}ent")
            return RawForms(
                present = pres,
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${dbl}er$it" },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${dbl}er$it" },
                subjonctif = listOf("${dbl}e", "${dbl}es", "${dbl}e", "${stem}ions", "${stem}iez", "${dbl}ent"),
                passeSimple = psA(stem),
                imperatif = defaultImperatif(pres),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        if (v in E_GRAVE_VERBS) {
            val idx = stem.lastIndexOf('e')
            if (idx >= 0) {
                val grave = stem.substring(0, idx) + 'è' + stem.substring(idx + 1)
                val pres = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ons", "${stem}ez", "${grave}ent")
                return RawForms(
                    present = pres,
                    imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                    futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${grave}er$it" },
                    conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${grave}er$it" },
                    subjonctif = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ions", "${stem}iez", "${grave}ent"),
                    passeSimple = psA(stem),
                    imperatif = defaultImperatif(pres),
                    pastParticiple = "${stem}é",
                    presentParticiple = "${stem}ant",
                )
            }
        }
        val eAcuteIdx = stem.lastIndexOf('é')
        val afterAcute = if (eAcuteIdx >= 0 && eAcuteIdx < stem.length - 1) stem.substring(eAcuteIdx + 1) else ""
        if (afterAcute.isNotEmpty() && (afterAcute == "gu" || afterAcute == "qu" || afterAcute.none { it in VOWELS })) {
            val grave = stem.substring(0, eAcuteIdx) + 'è' + afterAcute
            val pres = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ons", "${stem}ez", "${grave}ent")
            return RawForms(
                present = pres,
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { v + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { v + it },
                subjonctif = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ions", "${stem}iez", "${grave}ent"),
                passeSimple = psA(stem),
                imperatif = defaultImperatif(pres),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        return build(
            present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
            impStem = stem, futStem = v, passeSimple = psA(stem), pp = "${stem}é",
        )
    }

    private fun conjugateRegularIr(v: String): RawForms {
        val stem = v.dropLast(2)
        return build(
            present = listOf("${stem}is", "${stem}is", "${stem}it", "${stem}issons", "${stem}issez", "${stem}issent"),
            impStem = "${stem}iss", futStem = v, passeSimple = psI(stem), pp = "${stem}i",
        )
    }

    private fun conjugateRegularRe(v: String): RawForms? {
        if (!v.endsWith("dre")) return null
        val stem = v.dropLast(2)
        return build(
            present = listOf("${stem}s", "${stem}s", stem, "${stem}ons", "${stem}ez", "${stem}ent"),
            impStem = stem, futStem = "${stem}r", passeSimple = psI(stem), pp = "${stem}u",
        )
    }
}
