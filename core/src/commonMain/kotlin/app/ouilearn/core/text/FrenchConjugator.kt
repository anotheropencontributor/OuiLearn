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

/**
 * One person in a conjugation table.
 * [spoken] is the natural French phrase to read aloud (e.g. « j’ai », « il a », « nous nous sommes levés »).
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
)

/**
 * Platform-free French verb conjugator covering fourteen common tenses and moods (présent, passé
 * composé, imparfait, futur proche, futur simple, plus-que-parfait, conditionnel présent,
 * conditionnel passé, futur antérieur, subjonctif présent, subjonctif passé, impératif, passé
 * récent, and passé simple) and three literary ones (passé antérieur, subjonctif imparfait and
 * subjonctif plus-que-parfait). Covers regular -er (including spelling changes), regular -ir, regular
 * -re, reflexive verbs, and the core irregular verb families plus their prefixed compounds. Returns
 * null for defective or unmodeled irregular verbs rather than guessing.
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
    )

    private val REFLEXIVE = Regex("""^(?:se\s+|s['’]\s*)""", RegexOption.IGNORE_CASE)
    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y', 'à', 'â', 'é', 'è', 'ê', 'ë', 'î', 'ï', 'ô', 'ù', 'û', 'œ', 'æ')

    /** Verbs starting with an aspirated h where je/me/te/se do not elide. */
    private val H_ASPIRE = setOf(
        "hacher", "haïr", "haleter", "handicaper", "hanter", "happer", "harceler", "harper",
        "harder", "harponner", "hasarder", "hâter", "hausser", "héler", "hennir", "hérisser",
        "heurter", "hisser", "hocher", "honnir", "houer", "houspiller", "huer", "hurler",
    )

    /** Verbs that take être in compound tenses (non-reflexive). */
    private val ETRE_VERBS = setOf(
        "aller", "arriver", "descendre", "devenir", "entrer", "monter", "mourir", "naître",
        "partir", "passer", "rentrer", "rester", "retourner", "revenir", "sortir", "tomber",
        "venir", "apparaître", "parvenir", "intervenir", "repartir", "redevenir", "ressortir",
        "retomber", "décéder", "redescendre", "remonter", "survenir", "advenir", "provenir",
        "renaître",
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

    /** Verbs used only for things and events, so only with il, elle, ils and elles: « il en résulte », « il advint que ». */
    private val THIRD_PERSON_ONLY = setOf("advenir", "résulter", "incomber", "urger")

    private val NO_COMPOUND_TENSES = setOf("renaître")

    /**
     * Reflexive verbs whose se is an indirect object (plaire à soi), so the participle never agrees:
     * « elles se sont plu », « ils se sont succédé ».
     */
    private val INVARIABLE_REFLEXIVE = setOf(
        "plaire", "complaire", "déplaire", "rire", "sourire", "nuire", "succéder", "ressembler",
        "suffire", "mentir", "parler", "téléphoner",
    )

    /** Defective or archaic irregulars we prefer not to guess. */
    private val UNSUPPORTED = setOf(
        "haïr", "faillir", "défaillir", "clore", "éclore", "choir", "déchoir", "échoir",
        "gésir", "ouïr", "quérir", "traire", "abstraire", "distraire", "extraire", "soustraire",
        "braire", "frire", "paître", "repaître", "saillir", "asservir", "bouillir", "débouillir",
        "absoudre", "dissoudre", "foutre", "maudire", "bruire", "luire", "reluire", "poindre",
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
    private val ALLER_PRES = listOf("vais", "vas", "va", "allons", "allez", "vont")
    private val VENIR_PRES = listOf("viens", "viens", "vient", "venons", "venez", "viennent")

    /** Whether [infinitive] takes avoir with a direct object: « je suis monté », but « j'ai monté les valises ». */
    fun takesAvoirWithObject(infinitive: String): Boolean = baseOf(infinitive) in AVOIR_WITH_OBJECT

    /**
     * Whether the compound tenses of [infinitive] are out of use: the Académie says « rené » and the
     * compound tenses of « renaître » are hardly used any more.
     */
    fun compoundTensesUnused(infinitive: String): Boolean = baseOf(infinitive) in NO_COMPOUND_TENSES

    /** Whether [infinitive] is only used in the third person, such as « advenir » and « résulter ». */
    fun thirdPersonOnly(infinitive: String): Boolean = baseOf(infinitive) in THIRD_PERSON_ONLY

    private fun baseOf(term: String): String = REFLEXIVE.replace(term.trim(), "").trim().lowercase()

    /**
     * The other correct ways to write the line for [person] in [tense], each written like the line's
     * own form (« me paye », « assois-toi »): the second spelling of verbs in -ayer, the second
     * conjugation of asseoir and « je puis ».
     */
    fun alternatives(infinitive: String, tense: VerbTense, person: Int): List<String> {
        val table = conjugate(infinitive) ?: return emptyList()
        val form = table.tenses[tense]?.getOrNull(person)?.form ?: return emptyList()
        val base = baseOf(infinitive)
        val out = ArrayList<String>(1)
        if (base.endsWith("ayer")) {
            // « paie », « paierai », « paient » are also « paye », « payerai », « payent ».
            val stem = base.dropLast(2)
            out += form.replaceFirst(stem.dropLast(1) + "ie", stem + "e")
        }
        if (base == "asseoir") out += ASSEOIR_IN_OI.fold(form) { text, (pattern, to) -> pattern.replace(text, to) }
        if (base == "pouvoir" && tense == VerbTense.Present && person == 0) out += form.replace("peux", "puis")
        return out.filter { it != form }.distinct()
    }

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
        listOf(raw.present, raw.imparfait, raw.futur, raw.conditionnel, raw.subjonctif, raw.passeSimple, raw.imperatif.orEmpty())
            .forEach { forms += it }
        forms += imparfaitDuSubjonctif(raw.passeSimple)
        forms += raw.presentParticiple
        forms += raw.pastParticiple
        // « dû », « crû » and « mû » lose their accent when they agree: « due », « crus ».
        val agreeing = if (raw.pastParticiple.endsWith("û")) raw.pastParticiple.dropLast(1) + "u" else raw.pastParticiple
        forms += listOf("${agreeing}e", "${agreeing}es")
        if (!agreeing.endsWith("s") && !agreeing.endsWith("x")) forms += "${agreeing}s"
        if (base.endsWith("ayer")) {
            val stem = base.dropLast(2)
            forms += forms.map { it.replaceFirst(stem.dropLast(1) + "ie", stem + "e") }
        }
        if (base == "asseoir") forms += forms.map { form -> ASSEOIR_IN_OI.fold(form) { text, (pattern, to) -> pattern.replace(text, to) } }
        if (base == "pouvoir") forms += "puis"
        forms.remove("")
        return forms
    }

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

    fun conjugate(term: String, pos: String? = "verbe"): VerbConjugation? {
        if (pos == null || !pos.lowercase().startsWith("verb")) return null
        val trimmed = term.trim()
        if (trimmed.isEmpty() || "/" in trimmed || "(" in trimmed || "+" in trimmed) return null
        val reflexive = REFLEXIVE.containsMatchIn(trimmed)
        val base = REFLEXIVE.replace(trimmed, "").trim().lowercase()
        if (base.isEmpty() || ' ' in base || base in UNSUPPORTED) return null

        val raw = conjugateBase(base) ?: return null
        val aux = if (reflexive || base in ETRE_VERBS) VerbAuxiliary.Etre else VerbAuxiliary.Avoir
        val tenses = linkedMapOf<VerbTense, List<ConjugatedLine>>()
        tenses[VerbTense.Present] = formatSimple(raw.present, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.PasseCompose] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_PRES else AUX_AVOIR_PRES,
            reflexive, base, subjunctive = false, raw.impersonal,
        )
        tenses[VerbTense.Imparfait] = formatSimple(raw.imparfait, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.FuturProche] = formatPeriphrastic(ALLER_PRES, prep = null, base, reflexive, raw.impersonal)
        tenses[VerbTense.FuturSimple] = formatSimple(raw.futur, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.PlusQueParfait] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_IMP else AUX_AVOIR_IMP,
            reflexive, base, subjunctive = false, raw.impersonal,
        )
        tenses[VerbTense.Conditionnel] = formatSimple(raw.conditionnel, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.ConditionnelPasse] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_COND else AUX_AVOIR_COND,
            reflexive, base, subjunctive = false, raw.impersonal,
        )
        tenses[VerbTense.FuturAnterieur] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_FUT else AUX_AVOIR_FUT,
            reflexive, base, subjunctive = false, raw.impersonal,
        )
        tenses[VerbTense.Subjonctif] = formatSimple(raw.subjonctif, reflexive, base, subjunctive = true, raw.impersonal)
        tenses[VerbTense.SubjonctifPasse] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_SUBJ else AUX_AVOIR_SUBJ,
            reflexive, base, subjunctive = true, raw.impersonal,
        )
        if (!raw.impersonal && raw.imperatif != null) {
            tenses[VerbTense.Imperatif] = formatImperatif(raw.imperatif, reflexive)
        }
        tenses[VerbTense.PasseRecent] = formatPeriphrastic(VENIR_PRES, prep = "de", base, reflexive, raw.impersonal)
        tenses[VerbTense.PasseSimple] = formatSimple(raw.passeSimple, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.PasseAnterieur] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_PS else AUX_AVOIR_PS,
            reflexive, base, subjunctive = false, raw.impersonal,
        )
        imparfaitDuSubjonctif(raw.passeSimple).takeIf { it.isNotEmpty() }?.let {
            tenses[VerbTense.SubjonctifImparfait] = formatSimple(it, reflexive, base, subjunctive = true, raw.impersonal)
        }
        tenses[VerbTense.SubjonctifPlusQueParfait] = formatCompound(
            raw.pastParticiple, aux, if (aux == VerbAuxiliary.Etre) AUX_ETRE_SUBJ_IMP else AUX_AVOIR_SUBJ_IMP,
            reflexive, base, subjunctive = true, raw.impersonal,
        )

        return VerbConjugation(
            infinitive = trimmed,
            reflexive = reflexive,
            auxiliary = aux,
            pastParticiple = raw.pastParticiple,
            presentParticiple = raw.presentParticiple,
            otherForms = otherForms(raw, base, reflexive, aux),
            tenses = tenses,
            participleAgrees = aux == VerbAuxiliary.Etre && !(reflexive && base in INVARIABLE_REFLEXIVE),
        )
    }

    private fun formatPeriphrastic(
        auxForms: List<String>,
        prep: String?,
        base: String,
        reflexive: Boolean,
        impersonal: Boolean,
    ): List<ConjugatedLine> {
        fun tail(reflPronoun: String?): String {
            val inf = if (reflPronoun != null) {
                if (reflPronoun.length == 2 && elides(base, base)) "${reflPronoun[0]}’$base" else "$reflPronoun $base"
            } else {
                base
            }
            return when (prep) {
                null -> inf
                "de" -> if (reflPronoun == null && elides(base, base)) "d’$inf" else "de $inf"
                else -> "$prep $inf"
            }
        }
        if (impersonal) {
            val form = "${auxForms[2]} ${tail(null)}"
            return listOf(ConjugatedLine("il", form, "il $form"))
        }
        val subjects = listOf("je", "tu", "il / elle / on / iel", "nous", "vous", "ils / elles / iels")
        val spokenSubjects = listOf("je", "tu", "il", "nous", "vous", "ils")
        val refl = listOf("me", "te", "se", "nous", "vous", "se")
        return List(6) { i ->
            val form = "${auxForms[i]} ${tail(if (reflexive) refl[i] else null)}"
            ConjugatedLine(subjects[i], form, "${spokenSubjects[i]} $form")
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
        val subjects = if (subjunctive) {
            listOf("que je", "que tu", "qu’il / elle / on / iel", "que nous", "que vous", "qu’ils / elles / iels")
        } else {
            listOf("je", "tu", "il / elle / on / iel", "nous", "vous", "ils / elles / iels")
        }
        val spokenSubjects = if (subjunctive) {
            listOf("que je", "que tu", "qu’il", "que nous", "que vous", "qu’ils")
        } else {
            listOf("je", "tu", "il", "nous", "vous", "ils")
        }
        val refl = listOf("me", "te", "se", "nous", "vous", "se")
        return List(6) { i ->
            val verb = forms[i]
            val displayForm = if (reflexive) {
                val r = refl[i]
                if (r.length == 2 && elides(verb, base)) "${r[0]}’$verb" else "$r $verb"
            } else {
                verb
            }
            val elideJe = i == 0 && !reflexive && elides(verb, base)
            val pronoun = if (elideJe) {
                if (subjunctive) "que j’" else "j’"
            } else {
                subjects[i]
            }
            val spoken = if (elideJe) {
                if (subjunctive) "que j’$verb" else "j’$verb"
            } else {
                "${spokenSubjects[i]} $displayForm"
            }
            ConjugatedLine(pronoun, displayForm, spoken)
        }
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
        val pluralPp = if (agrees && !pp.endsWith("s") && !pp.endsWith("x")) "${pp}s" else pp
        val subjects = if (subjunctive) {
            listOf("que je", "que tu", "qu’il / elle / on / iel", "que nous", "que vous", "qu’ils / elles / iels")
        } else {
            listOf("je", "tu", "il / elle / on / iel", "nous", "vous", "ils / elles / iels")
        }
        val spokenSubjects = if (subjunctive) {
            listOf("que je", "que tu", "qu’il", "que nous", "que vous", "qu’ils")
        } else {
            listOf("je", "tu", "il", "nous", "vous", "ils")
        }
        val refl = listOf("me", "te", "se", "nous", "vous", "se")

        return List(6) { i ->
            val part = if (i >= 3) pluralPp else pp
            val a = auxForms[i]
            val displayForm = if (reflexive) {
                val r = refl[i]
                val joined = if (r.length == 2 && elides(a, base)) "${r[0]}’$a" else "$r $a"
                "$joined $part"
            } else {
                "$a $part"
            }
            val elideJe = i == 0 && !reflexive && elides(a, base)
            val pronoun = if (elideJe) {
                if (subjunctive) "que j’" else "j’"
            } else {
                subjects[i]
            }
            val spoken = if (elideJe) {
                if (subjunctive) "que j’$displayForm" else "j’$displayForm"
            } else {
                "${spokenSubjects[i]} $displayForm"
            }
            ConjugatedLine(pronoun, displayForm, spoken)
        }
    }

    private fun formatImperatif(forms: List<String>, reflexive: Boolean): List<ConjugatedLine> {
        val labels = listOf("(tu)", "(nous)", "(vous)")
        val suffixes = listOf("-toi", "-nous", "-vous")
        return List(3) { i ->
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
        "vouloir" -> build(
            present = listOf("veux", "veux", "veut", "voulons", "voulez", "veulent"),
            impStem = "voul", futStem = "voudr", passeSimple = psU("voul"),
            subjStem = "veuill", subjPluralStem = "voul",
            imperatif = listOf("veuille", "veuillons", "veuillez"), pp = "voulu",
        )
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
        "boire" -> build(
            present = listOf("bois", "bois", "boit", "buvons", "buvez", "boivent"),
            impStem = "buv", futStem = "boir", passeSimple = psU("b"),
            subjStem = "boiv", subjPluralStem = "buv", pp = "bu",
        )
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
        "asseoir" -> build(
            present = listOf("assieds", "assieds", "assied", "asseyons", "asseyez", "asseyent"),
            impStem = "assey", futStem = "assiér", passeSimple = psI("ass"),
            subjStem = "assey", subjPluralStem = "assey", pp = "assis",
        )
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
        if (v == "valoir" || v == "équivaloir" || v == "prévaloir") {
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
        if (v == "assaillir" || v == "tressaillir") {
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
            val pp = if (v == "nuire") "nui" else "${stem}t"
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
        if (v in setOf("lire", "élire", "relire")) {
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
        if (v == "suivre" || v == "poursuivre") {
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
