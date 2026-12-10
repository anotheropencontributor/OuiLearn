/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core.text

/** The six core tenses shown on a verb's conjugation table. */
enum class VerbTense {
    Present,
    PasseCompose,
    Imparfait,
    FuturSimple,
    Conditionnel,
    Subjonctif,
}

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
    val tenses: Map<VerbTense, List<ConjugatedLine>>,
)

/**
 * Platform-free French verb conjugator for the six core tenses (présent, passé composé, imparfait,
 * futur simple, conditionnel présent, subjonctif présent). Covers regular -er (including spelling
 * changes), regular -ir, regular -re, reflexive verbs, and the core irregular verb families plus
 * their prefixed compounds. Returns null for defective or unmodeled irregular verbs rather than
 * guessing.
 */
object FrenchConjugator {

    private data class RawForms(
        val present: List<String>,
        val imparfait: List<String>,
        val futur: List<String>,
        val conditionnel: List<String>,
        val subjonctif: List<String>,
        val pastParticiple: String,
        val presentParticiple: String,
        val impersonal: Boolean = false,
    )

    private val REFLEXIVE = Regex("""^(?:se\s+|s['’]\s*)""", RegexOption.IGNORE_CASE)
    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y', 'à', 'â', 'é', 'è', 'ê', 'ë', 'î', 'ï', 'ô', 'ù', 'û', 'œ', 'æ')

    /** Verbs starting with an aspirated h where je/me/te/se do not elide. */
    private val H_ASPIRE = setOf(
        "hacher", "haïr", "haleter", "hanter", "happer", "harceler", "hasarder", "hâter",
        "hausser", "hérisser", "heurter", "hisser", "hocher", "honnir", "huer", "hurler",
    )

    /** Verbs that take être in the passé composé (non-reflexive). */
    private val ETRE_VERBS = setOf(
        "aller", "arriver", "descendre", "devenir", "entrer", "monter", "mourir", "naître",
        "partir", "passer", "rentrer", "rester", "retourner", "revenir", "sortir", "tomber",
        "venir", "apparaître", "parvenir", "intervenir", "repartir", "redevenir", "ressortir",
        "retomber", "décéder", "redescendre", "remonter", "rentrer", "survenir", "advenir",
    )

    /** Defective or archaic irregulars we prefer not to guess. */
    private val UNSUPPORTED = setOf(
        "haïr", "faillir", "défaillir", "clore", "éclore", "choir", "déchoir", "échoir",
        "gésir", "ouïr", "quérir", "traire", "abstraire", "distraire", "extraire", "soustraire",
        "braire", "frire", "paître", "repaître", "saillir", "asservir", "bouillir",
        "absoudre", "dissoudre", "foutre", "maudire", "bruire", "luire", "reluire",
    )

    /** -eler / -eter verbs that double the consonant (appeler -> appelle, jeter -> jette). */
    private val DOUBLE_L_T = setOf(
        "appeler", "rappeler", "interpeller", "épeler", "renouveler", "ensorceler", "ficeler",
        "étinceler", "chanceler", "morceler", "niveler", "ruisseler",
        "jeter", "rejeter", "projeter", "feuilleter", "cacheter", "étiqueter", "empaqueter",
        "hoqueter", "pelleter", "voleter",
    )

    /** -e_er verbs that take a grave accent (acheter -> achète, lever -> lève). */
    private val E_GRAVE_VERBS = setOf(
        "acheter", "racheter", "geler", "dégeler", "congeler", "surgeler", "peler", "modeler",
        "ciseler", "démanteler", "écarteler", "marteler", "haleter", "fureter", "crocheter",
        "harceler", "lever", "élever", "enlever", "prélever", "relever", "soulever", "mener",
        "amener", "emmener", "promener", "ramener", "surmener", "peser", "repeser", "semer",
        "parsemer", "resemer", "achever", "parachever", "crever", "grever", "assener",
    )

    fun conjugate(term: String, pos: String? = "verbe"): VerbConjugation? {
        if (pos != null && !pos.lowercase().startsWith("verb")) return null
        val trimmed = term.trim()
        if (trimmed.isEmpty() || "/" in trimmed || "(" in trimmed || "+" in trimmed) return null
        val reflexive = REFLEXIVE.containsMatchIn(trimmed)
        val base = REFLEXIVE.replace(trimmed, "").trim().lowercase()
        if (base.isEmpty() || ' ' in base || base in UNSUPPORTED) return null

        val raw = conjugateBase(base) ?: return null
        val aux = if (reflexive || base in ETRE_VERBS) VerbAuxiliary.Etre else VerbAuxiliary.Avoir
        val tenses = linkedMapOf<VerbTense, List<ConjugatedLine>>()
        tenses[VerbTense.Present] = formatSimple(raw.present, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.PasseCompose] = formatPasseCompose(raw.pastParticiple, aux, reflexive, base, raw.impersonal)
        tenses[VerbTense.Imparfait] = formatSimple(raw.imparfait, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.FuturSimple] = formatSimple(raw.futur, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.Conditionnel] = formatSimple(raw.conditionnel, reflexive, base, subjunctive = false, raw.impersonal)
        tenses[VerbTense.Subjonctif] = formatSimple(raw.subjonctif, reflexive, base, subjunctive = true, raw.impersonal)

        return VerbConjugation(
            infinitive = trimmed,
            reflexive = reflexive,
            auxiliary = aux,
            pastParticiple = raw.pastParticiple,
            presentParticiple = raw.presentParticiple,
            tenses = tenses,
        )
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
            listOf("que je", "que tu", "qu’il / elle / on", "que nous", "que vous", "qu’ils / elles")
        } else {
            listOf("je", "tu", "il / elle / on", "nous", "vous", "ils / elles")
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

    private fun formatPasseCompose(
        pp: String,
        aux: VerbAuxiliary,
        reflexive: Boolean,
        base: String,
        impersonal: Boolean,
    ): List<ConjugatedLine> {
        if (impersonal) {
            val auxForm = if (aux == VerbAuxiliary.Etre) "est" else "a"
            return listOf(ConjugatedLine("il", "$auxForm $pp", "il $auxForm $pp"))
        }
        val auxForms = if (aux == VerbAuxiliary.Etre) {
            listOf("suis", "es", "est", "sommes", "êtes", "sont")
        } else {
            listOf("ai", "as", "a", "avons", "avez", "ont")
        }
        val pluralPp = if (aux == VerbAuxiliary.Etre && !pp.endsWith("s") && !pp.endsWith("x")) "${pp}s" else pp
        val subjects = listOf("je", "tu", "il / elle / on", "nous", "vous", "ils / elles")
        val spokenSubjects = listOf("je", "tu", "il", "nous", "vous", "ils")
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
            val elideJe = i == 0 && !reflexive && aux == VerbAuxiliary.Avoir
            val pronoun = if (elideJe) "j’" else subjects[i]
            val spoken = if (elideJe) "j’$displayForm" else "${spokenSubjects[i]} $displayForm"
            ConjugatedLine(pronoun, displayForm, spoken)
        }
    }

    private fun conjugateBase(v: String): RawForms? {
        // Exact core irregulars first.
        exactIrregular(v)?.let { return it }

        // Prefixed irregular families.
        compoundIrregular(v)?.let { return it }

        // Regular / spelling-change groups.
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
        subjStem: String = impStem,
        subjPluralStem: String = impStem,
        subjOverride: List<String>? = null,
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
            pastParticiple = "été",
            presentParticiple = "étant",
        )
        "avoir" -> RawForms(
            present = listOf("ai", "as", "a", "avons", "avez", "ont"),
            imparfait = listOf("avais", "avais", "avait", "avions", "aviez", "avaient"),
            futur = listOf("aurai", "auras", "aura", "aurons", "aurez", "auront"),
            conditionnel = listOf("aurais", "aurais", "aurait", "aurions", "auriez", "auraient"),
            subjonctif = listOf("aie", "aies", "ait", "ayons", "ayez", "aient"),
            pastParticiple = "eu",
            presentParticiple = "ayant",
        )
        "aller" -> RawForms(
            present = listOf("vais", "vas", "va", "allons", "allez", "vont"),
            imparfait = listOf("allais", "allais", "allait", "allions", "alliez", "allaient"),
            futur = listOf("irai", "iras", "ira", "irons", "irez", "iront"),
            conditionnel = listOf("irais", "irais", "irait", "irions", "iriez", "iraient"),
            subjonctif = listOf("aille", "ailles", "aille", "allions", "alliez", "aillent"),
            pastParticiple = "allé",
            presentParticiple = "allant",
        )
        "pouvoir" -> build(
            present = listOf("peux", "peux", "peut", "pouvons", "pouvez", "peuvent"),
            impStem = "pouv", futStem = "pourr", subjStem = "puiss", subjPluralStem = "puiss",
            pp = "pu",
        )
        "vouloir" -> build(
            present = listOf("veux", "veux", "veut", "voulons", "voulez", "veulent"),
            impStem = "voul", futStem = "voudr", subjStem = "veuill", subjPluralStem = "voul",
            pp = "voulu",
        )
        "savoir" -> build(
            present = listOf("sais", "sais", "sait", "savons", "savez", "savent"),
            impStem = "sav", futStem = "saur", subjStem = "sach", subjPluralStem = "sach",
            pp = "su", presPart = "sachant",
        )
        "devoir" -> build(
            present = listOf("dois", "dois", "doit", "devons", "devez", "doivent"),
            impStem = "dev", futStem = "devr", subjStem = "doiv", subjPluralStem = "dev",
            pp = "dû",
        )
        "falloir" -> RawForms(
            present = listOf("faut"),
            imparfait = listOf("fallait"),
            futur = listOf("faudra"),
            conditionnel = listOf("faudrait"),
            subjonctif = listOf("faille"),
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
            pastParticiple = "plu",
            presentParticiple = "pleuvant",
            impersonal = true,
        )
        "boire" -> build(
            present = listOf("bois", "bois", "boit", "buvons", "buvez", "boivent"),
            impStem = "buv", futStem = "boir", subjStem = "boiv", subjPluralStem = "buv",
            pp = "bu",
        )
        "croire" -> build(
            present = listOf("crois", "crois", "croit", "croyons", "croyez", "croient"),
            impStem = "croy", futStem = "croir", subjStem = "croi", subjPluralStem = "croy",
            pp = "cru",
        )
        "mourir" -> build(
            present = listOf("meurs", "meurs", "meurt", "mourons", "mourez", "meurent"),
            impStem = "mour", futStem = "mourr", subjStem = "meur", subjPluralStem = "mour",
            pp = "mort",
        )
        "asseoir" -> build(
            present = listOf("assieds", "assieds", "assied", "asseyons", "asseyez", "asseyent"),
            impStem = "assey", futStem = "assiér", subjStem = "assey", subjPluralStem = "assey",
            pp = "assis",
        )
        "résoudre" -> build(
            present = listOf("résous", "résous", "résout", "résolvons", "résolvez", "résolvent"),
            impStem = "résolv", futStem = "résoudr", subjStem = "résolv", subjPluralStem = "résolv",
            pp = "résolu",
        )
        "suffire" -> build(
            present = listOf("suffis", "suffis", "suffit", "suffisons", "suffisez", "suffisent"),
            impStem = "suffis", futStem = "suffir", pp = "suffi",
        )
        "envoyer", "renvoyer" -> {
            val p = v.removeSuffix("envoyer")
            build(
                present = listOf("${p}envoie", "${p}envoies", "${p}envoie", "${p}envoyons", "${p}envoyez", "${p}envoient"),
                impStem = "${p}envoy", futStem = "${p}enverr", subjStem = "${p}envoi", subjPluralStem = "${p}envoy",
                pp = "${p}envoyé",
            )
        }
        else -> null
    }

    private fun compoundIrregular(v: String): RawForms? {
        // faire + compounds
        if (v == "faire" || v.endsWith("faire")) {
            val p = v.removeSuffix("faire")
            return build(
                present = listOf("${p}fais", "${p}fais", "${p}fait", "${p}faisons", "${p}faites", "${p}font"),
                impStem = "${p}fais", futStem = "${p}fer", subjStem = "${p}fass", subjPluralStem = "${p}fass",
                pp = "${p}fait",
            )
        }
        // dire / redire (vous dites) vs interdire / prédire / contredire / médire (vous interdisez)
        if (v == "dire" || v == "redire") {
            val p = v.removeSuffix("dire")
            return build(
                present = listOf("${p}dis", "${p}dis", "${p}dit", "${p}disons", "${p}dites", "${p}disent"),
                impStem = "${p}dis", futStem = "${p}dir", pp = "${p}dit",
            )
        }
        if (v in setOf("interdire", "prédire", "contredire", "médire", "dédire")) {
            val p = v.removeSuffix("dire")
            return build(
                present = listOf("${p}dis", "${p}dis", "${p}dit", "${p}disons", "${p}disez", "${p}disent"),
                impStem = "${p}dis", futStem = "${p}dir", pp = "${p}dit",
            )
        }
        // prendre + compounds
        if (v == "prendre" || v.endsWith("prendre")) {
            val p = v.removeSuffix("prendre")
            return build(
                present = listOf("${p}prends", "${p}prends", "${p}prend", "${p}prenons", "${p}prenez", "${p}prennent"),
                impStem = "${p}pren", futStem = "${p}prendr", subjStem = "${p}prenn", subjPluralStem = "${p}pren",
                pp = "${p}pris",
            )
        }
        // mettre + compounds
        if (v == "mettre" || v.endsWith("mettre")) {
            val p = v.removeSuffix("mettre")
            return build(
                present = listOf("${p}mets", "${p}mets", "${p}met", "${p}mettons", "${p}mettez", "${p}mettent"),
                impStem = "${p}mett", futStem = "${p}mettr", pp = "${p}mis",
            )
        }
        // venir / tenir + compounds
        if (v == "venir" || v.endsWith("venir")) {
            val p = v.removeSuffix("venir")
            return build(
                present = listOf("${p}viens", "${p}viens", "${p}vient", "${p}venons", "${p}venez", "${p}viennent"),
                impStem = "${p}ven", futStem = "${p}viendr", subjStem = "${p}vienn", subjPluralStem = "${p}ven",
                pp = "${p}venu",
            )
        }
        if (v == "tenir" || v.endsWith("tenir")) {
            val p = v.removeSuffix("tenir")
            return build(
                present = listOf("${p}tiens", "${p}tiens", "${p}tient", "${p}tenons", "${p}tenez", "${p}tiennent"),
                impStem = "${p}ten", futStem = "${p}tiendr", subjStem = "${p}tienn", subjPluralStem = "${p}ten",
                pp = "${p}tenu",
            )
        }
        // voir + compounds (prévoir / pourvoir have regular futur stem)
        if (v == "voir" || v in setOf("revoir", "entrevoir", "prévoir", "pourvoir")) {
            val p = v.removeSuffix("voir")
            val fut = if (v == "prévoir" || v == "pourvoir") "${p}voir" else "${p}verr"
            return build(
                present = listOf("${p}vois", "${p}vois", "${p}voit", "${p}voyons", "${p}voyez", "${p}voient"),
                impStem = "${p}voy", futStem = fut, subjStem = "${p}voi", subjPluralStem = "${p}voy",
                pp = "${p}vu",
            )
        }
        // -cevoir (recevoir, apercevoir, concevoir, décevoir, percevoir)
        if (v.endsWith("cevoir")) {
            val p = v.removeSuffix("cevoir")
            return build(
                present = listOf("${p}çois", "${p}çois", "${p}çoit", "${p}cevons", "${p}cevez", "${p}çoivent"),
                impStem = "${p}cev", futStem = "${p}cevr", subjStem = "${p}çoiv", subjPluralStem = "${p}cev",
                pp = "${p}çu",
            )
        }
        // valoir + compounds
        if (v == "valoir" || v == "équivaloir" || v == "prévaloir") {
            val p = v.removeSuffix("valoir")
            val subj = if (v == "prévaloir") "${p}val" else "${p}vaill"
            return build(
                present = listOf("${p}vaux", "${p}vaux", "${p}vaut", "${p}valons", "${p}valez", "${p}valent"),
                impStem = "${p}val", futStem = "${p}vaudr", subjStem = subj, subjPluralStem = "${p}val",
                pp = "${p}valu",
            )
        }
        // ouvrir / couvrir / offrir / souffrir + compounds
        for (root in listOf("ouvrir", "couvrir", "offrir", "souffrir")) {
            if (v == root || v.endsWith(root)) {
                val stem = v.removeSuffix("ir")
                val ppStem = v.removeSuffix("rir")
                return build(
                    present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
                    impStem = stem, futStem = "${v}", pp = "${ppStem}ert",
                )
            }
        }
        // partir / sortir / dormir / mentir / sentir / servir + compounds (not assortir/ressortir-de-compétence)
        for (root in listOf("partir", "sortir", "dormir", "mentir", "sentir", "servir", "repentir")) {
            if (v == root || (v.endsWith(root) && v !in setOf("assortir", "répartir", "impartir", "asservir"))) {
                val stem = v.removeSuffix("ir")
                val short = stem.dropLast(1)
                return build(
                    present = listOf("${short}s", "${short}s", "${short}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                    impStem = stem, futStem = v, pp = "${stem}i",
                )
            }
        }
        // courir + compounds
        if (v == "courir" || v.endsWith("courir")) {
            val p = v.removeSuffix("courir")
            return build(
                present = listOf("${p}cours", "${p}cours", "${p}court", "${p}courons", "${p}courez", "${p}courent"),
                impStem = "${p}cour", futStem = "${p}courr", pp = "${p}couru",
            )
        }
        // cueillir + compounds
        if (v == "cueillir" || v.endsWith("cueillir")) {
            val stem = v.removeSuffix("ir")
            return build(
                present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}er", pp = "${stem}i",
            )
        }
        // fuir / s'enfuir
        if (v == "fuir" || v == "enfuir") {
            val p = v.removeSuffix("fuir")
            return build(
                present = listOf("${p}fuis", "${p}fuis", "${p}fuit", "${p}fuyons", "${p}fuyez", "${p}fuient"),
                impStem = "${p}fuy", futStem = "${p}fuir", subjStem = "${p}fui", subjPluralStem = "${p}fuy",
                pp = "${p}fui",
            )
        }
        // acquérir / conquérir / requérir
        if (v.endsWith("quérir")) {
            val p = v.removeSuffix("quérir")
            return build(
                present = listOf("${p}quiers", "${p}quiers", "${p}quiert", "${p}quérons", "${p}quérez", "${p}quièrent"),
                impStem = "${p}quér", futStem = "${p}querr", subjStem = "${p}quièr", subjPluralStem = "${p}quér",
                pp = "${p}quis",
            )
        }
        // vêtir / revêtir
        if (v == "vêtir" || v == "revêtir" || v == "dévêtir") {
            val stem = v.removeSuffix("ir")
            return build(
                present = listOf("${stem}s", "${stem}s", stem, "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = v, pp = "${stem}u",
            )
        }
        // battre + compounds
        if (v == "battre" || v.endsWith("battre")) {
            val p = v.removeSuffix("battre")
            return build(
                present = listOf("${p}bats", "${p}bats", "${p}bat", "${p}battons", "${p}battez", "${p}battent"),
                impStem = "${p}batt", futStem = "${p}battr", pp = "${p}battu",
            )
        }
        // rompre + compounds
        if (v == "rompre" || v.endsWith("rompre")) {
            val stem = v.removeSuffix("re")
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}r", pp = "${stem}u",
            )
        }
        // -uire (conduire, produire, construire, détruire, traduire, réduire, cuire, nuire...)
        if (v.endsWith("uire")) {
            val stem = v.removeSuffix("re")
            val pp = if (v == "nuire") "nui" else "${stem}t"
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}sons", "${stem}sez", "${stem}sent"),
                impStem = "${stem}s", futStem = "${stem}r", pp = pp,
            )
        }
        // -aindre / -eindre / -oindre
        if (v.endsWith("aindre") || v.endsWith("eindre") || v.endsWith("oindre")) {
            val stem = v.removeSuffix("dre")
            val gnStem = stem.dropLast(1) + "gn"
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${gnStem}ons", "${gnStem}ez", "${gnStem}ent"),
                impStem = gnStem, futStem = "${v.dropLast(1)}", pp = "${stem}t",
            )
        }
        // naître / renaître
        if (v == "naître" || v == "renaître") {
            val p = v.removeSuffix("naître")
            return build(
                present = listOf("${p}nais", "${p}nais", "${p}naît", "${p}naissons", "${p}naissez", "${p}naissent"),
                impStem = "${p}naiss", futStem = "${p}naîtr", pp = "${p}né",
            )
        }
        // -aître (connaître, paraître + compounds)
        if (v.endsWith("aître")) {
            val stem = v.removeSuffix("aître")
            return build(
                present = listOf("${stem}ais", "${stem}ais", "${stem}aît", "${stem}aissons", "${stem}aissez", "${stem}aissent"),
                impStem = "${stem}aiss", futStem = "${stem}aîtr", pp = "${stem}u",
            )
        }
        // écrire + compounds (décrire, inscrire, prescrire, proscrire, souscrire, transcrire, récrire)
        if (v == "écrire" || v.endsWith("crire")) {
            val stem = v.removeSuffix("re")
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}vons", "${stem}vez", "${stem}vent"),
                impStem = "${stem}v", futStem = "${stem}r", pp = "${stem}t",
            )
        }
        // lire / élire / relire
        if (v in setOf("lire", "élire", "relire")) {
            val p = v.removeSuffix("lire")
            return build(
                present = listOf("${p}lis", "${p}lis", "${p}lit", "${p}lisons", "${p}lisez", "${p}lisent"),
                impStem = "${p}lis", futStem = "${p}lir", pp = "${p}lu",
            )
        }
        // vivre / revivre / survivre
        if (v == "vivre" || v.endsWith("vivre")) {
            val p = v.removeSuffix("vivre")
            return build(
                present = listOf("${p}vis", "${p}vis", "${p}vit", "${p}vivons", "${p}vivez", "${p}vivent"),
                impStem = "${p}viv", futStem = "${p}vivr", pp = "${p}vécu",
            )
        }
        // suivre / poursuivre
        if (v == "suivre" || v == "poursuivre") {
            val p = v.removeSuffix("suivre")
            return build(
                present = listOf("${p}suis", "${p}suis", "${p}suit", "${p}suivons", "${p}suivez", "${p}suivent"),
                impStem = "${p}suiv", futStem = "${p}suivr", pp = "${p}suivi",
            )
        }
        // rire / sourire
        if (v == "rire" || v == "sourire") {
            val p = v.removeSuffix("rire")
            return build(
                present = listOf("${p}ris", "${p}ris", "${p}rit", "${p}rions", "${p}riez", "${p}rient"),
                impStem = "${p}ri", futStem = "${p}rir", pp = "${p}ri",
            )
        }
        // plaire / déplaire / complaire / taire
        if (v in setOf("plaire", "déplaire", "complaire", "taire")) {
            val stem = v.removeSuffix("re")
            val third = if (v == "taire") "tait" else "${stem.dropLast(1)}ît"
            val pp = if (v == "taire") "tu" else "${v.removeSuffix("aire")}u"
            return build(
                present = listOf("${stem}s", "${stem}s", third, "${stem}sons", "${stem}sez", "${stem}sent"),
                impStem = "${stem}s", futStem = "${stem}r", pp = pp,
            )
        }
        // conclure / exclure / inclure
        if (v in setOf("conclure", "exclure", "inclure")) {
            val stem = v.removeSuffix("re")
            val pp = if (v == "inclure") "inclus" else stem
            return build(
                present = listOf("${stem}s", "${stem}s", "${stem}t", "${stem}ons", "${stem}ez", "${stem}ent"),
                impStem = stem, futStem = "${stem}r", pp = pp,
            )
        }
        // vaincre / convaincre
        if (v == "vaincre" || v == "convaincre") {
            val p = v.removeSuffix("vaincre")
            return build(
                present = listOf("${p}vaincs", "${p}vaincs", "${p}vainc", "${p}vainquons", "${p}vainquez", "${p}vainquent"),
                impStem = "${p}vainqu", futStem = "${p}vaincr", pp = "${p}vaincu",
            )
        }
        // coudre / découdre / recoudre
        if (v == "coudre" || v.endsWith("coudre")) {
            val p = v.removeSuffix("coudre")
            return build(
                present = listOf("${p}couds", "${p}couds", "${p}coud", "${p}cousons", "${p}cousez", "${p}cousent"),
                impStem = "${p}cous", futStem = "${p}coudr", pp = "${p}cousu",
            )
        }
        // moudre / émoudre / remoudre
        if (v == "moudre" || v.endsWith("moudre")) {
            val p = v.removeSuffix("moudre")
            return build(
                present = listOf("${p}mouds", "${p}mouds", "${p}moud", "${p}moulons", "${p}moulez", "${p}moulent"),
                impStem = "${p}moul", futStem = "${p}moudr", pp = "${p}moulu",
            )
        }
        return null
    }

    private fun conjugateEr(v: String): RawForms {
        val stem = v.dropLast(2)
        // -ger: keep e before a and o (manger -> mangeons, mangeais), plus é -> è in -éger (protéger -> protège).
        if (stem.endsWith("g")) {
            val presStem = if (stem.endsWith("ég")) stem.dropLast(2) + "èg" else stem
            return RawForms(
                present = listOf("${presStem}e", "${presStem}es", "${presStem}e", "${stem}eons", "${stem}ez", "${presStem}ent"),
                imparfait = listOf("${stem}eais", "${stem}eais", "${stem}eait", "${stem}ions", "${stem}iez", "${stem}eaient"),
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { v + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { v + it },
                subjonctif = listOf("${presStem}e", "${presStem}es", "${presStem}e", "${stem}ions", "${stem}iez", "${presStem}ent"),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}eant",
            )
        }
        // -cer: c -> ç before a and o (commencer -> commençons, commençais)
        if (stem.endsWith("c")) {
            val cedilla = stem.dropLast(1) + "ç"
            return RawForms(
                present = listOf("${stem}e", "${stem}es", "${stem}e", "${cedilla}ons", "${stem}ez", "${stem}ent"),
                imparfait = listOf("${cedilla}ais", "${cedilla}ais", "${cedilla}ait", "${stem}ions", "${stem}iez", "${cedilla}aient"),
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { v + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { v + it },
                subjonctif = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ions", "${stem}iez", "${stem}ent"),
                pastParticiple = "${stem}é",
                presentParticiple = "${cedilla}ant",
            )
        }
        // -oyer / -uyer / -ayer: y -> i before mute e (nettoyer -> nettoie, nettoyerai -> nettoierai)
        if (stem.endsWith("oy") || stem.endsWith("uy") || stem.endsWith("ay")) {
            val iStem = stem.dropLast(1) + "i"
            return RawForms(
                present = listOf("${iStem}e", "${iStem}es", "${iStem}e", "${stem}ons", "${stem}ez", "${iStem}ent"),
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${iStem}er$it" },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${iStem}er$it" },
                subjonctif = listOf("${iStem}e", "${iStem}es", "${iStem}e", "${stem}ions", "${stem}iez", "${iStem}ent"),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        // -eler / -eter that double l or t (appeler -> appelle, jeter -> jette)
        if (v in DOUBLE_L_T && (stem.endsWith("el") || stem.endsWith("et"))) {
            val dbl = stem + stem.last()
            return RawForms(
                present = listOf("${dbl}e", "${dbl}es", "${dbl}e", "${stem}ons", "${stem}ez", "${dbl}ent"),
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${dbl}er$it" },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${dbl}er$it" },
                subjonctif = listOf("${dbl}e", "${dbl}es", "${dbl}e", "${stem}ions", "${stem}iez", "${dbl}ent"),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        // e_er verbs taking grave accent (acheter -> achète, lever -> lève)
        if (v in E_GRAVE_VERBS) {
            val idx = stem.lastIndexOf('e')
            if (idx >= 0) {
                val grave = stem.substring(0, idx) + 'è' + stem.substring(idx + 1)
                return RawForms(
                    present = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ons", "${stem}ez", "${grave}ent"),
                    imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                    futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { "${grave}er$it" },
                    conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { "${grave}er$it" },
                    subjonctif = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ions", "${stem}iez", "${grave}ent"),
                    pastParticiple = "${stem}é",
                    presentParticiple = "${stem}ant",
                )
            }
        }
        // é + consonant(s) + er (préférer -> préfère, léguer -> lègue; futur préférerai keeps é)
        val eAcuteIdx = stem.lastIndexOf('é')
        val afterAcute = if (eAcuteIdx >= 0 && eAcuteIdx < stem.length - 1) stem.substring(eAcuteIdx + 1) else ""
        if (afterAcute.isNotEmpty() && (afterAcute == "gu" || afterAcute.none { it in VOWELS })) {
            val grave = stem.substring(0, eAcuteIdx) + 'è' + afterAcute
            return RawForms(
                present = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ons", "${stem}ez", "${grave}ent"),
                imparfait = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { stem + it },
                futur = listOf("ai", "as", "a", "ons", "ez", "ont").map { v + it },
                conditionnel = listOf("ais", "ais", "ait", "ions", "iez", "aient").map { v + it },
                subjonctif = listOf("${grave}e", "${grave}es", "${grave}e", "${stem}ions", "${stem}iez", "${grave}ent"),
                pastParticiple = "${stem}é",
                presentParticiple = "${stem}ant",
            )
        }
        // Regular -er
        return build(
            present = listOf("${stem}e", "${stem}es", "${stem}e", "${stem}ons", "${stem}ez", "${stem}ent"),
            impStem = stem, futStem = v, pp = "${stem}é",
        )
    }

    private fun conjugateRegularIr(v: String): RawForms {
        val stem = v.dropLast(2)
        return build(
            present = listOf("${stem}is", "${stem}is", "${stem}it", "${stem}issons", "${stem}issez", "${stem}issent"),
            impStem = "${stem}iss", futStem = v, pp = "${stem}i",
        )
    }

    private fun conjugateRegularRe(v: String): RawForms? {
        // Only regular -dre verbs (vendre, attendre, répondre, perdre, descendre, entendre, rendre...).
        if (!v.endsWith("dre")) return null
        val stem = v.dropLast(2)
        return build(
            present = listOf("${stem}s", "${stem}s", stem, "${stem}ons", "${stem}ez", "${stem}ent"),
            impStem = stem, futStem = "${stem}r", pp = "${stem}u",
        )
    }
}
