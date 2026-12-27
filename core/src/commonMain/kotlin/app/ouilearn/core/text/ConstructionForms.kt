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
 * The other ways a sentence writes the construction [term], which is filed under [keys]: « il fallait
 * que » and « faut-il que » for « il faut que », « c'est à vous de » for « c'est à toi de ». They are
 * worked out once, with the index, so that finding them costs no more than finding the card's own words.
 */
internal fun constructionForms(term: String, keys: List<String>): Set<String> {
    val out = LinkedHashSet<String>()
    for (key in keys + ALSO_WRITTEN[term].orEmpty()) {
        val words = key.split(' ')
        if (words.size < 2 && '-' !in key) continue
        val persons = otherPersons(words) + listOf(words)
        for (person in persons) {
            out += person.joinToString(" ")
            if (isImpersonal(term, person)) out += otherTenses(person)
        }
    }
    // « c'est pas la peine », as people say it.
    for (key in out.toList()) if (key.startsWith("ce n est pas ")) out += key.replaceFirst("ce n est", "c est")
    out -= keys.toSet()
    return out
}

/** « il me tarde de » is said of anyone, « il lui tarde de », and so is « c'est à toi de », « c'est à vous de ». */
private fun otherPersons(words: List<String>): List<List<String>> = when {
    words[0] == "il" && (words[1] == "me" || words[1] == "m") -> {
        val elided = words[1] == "m"
        listOf(if (elided) "t" else "te", "lui", "nous", "vous", "leur").map { words.replaced(1, it) }
    }
    words.size > 4 && words.subList(0, 4) == TO_YOU -> listOf("moi", "lui", "elle", "nous", "vous", "eux", "elles").map { words.replaced(3, it) }
    else -> emptyList()
}

/**
 * Whether [words] have an impersonal verb that changes its tense in a sentence. « ça va » and « c'est
 * bon » are said as they are, so a phrase counts only when something has to follow it, or as a negation.
 */
private fun isImpersonal(term: String, words: List<String>): Boolean =
    words[0] in IMPERSONAL_STARTS && words != THERE_IS && (words[0] == "mieux" || " + " in term || '…' in term || words.last() in OPEN_ENDS || (words[0] in NEGATED && (words[1] == "n" || words[1] == "ne")))

private fun otherTenses(words: List<String>): List<String> {
    val at = words.indexOfFirst { it.removeSuffix("-il") in TENSES }
    if (at < 0) return emptyList()
    val inverted = words[at].endsWith("-il")
    val forms = TENSES.getValue(words[at].removeSuffix("-il"))
    val out = forms.mapTo(ArrayList()) { form ->
        val verb = if (inverted) invert(form) else form
        val before = words.subList(0, at).toMutableList()
        // « c'est » but « ce sera », « il n'est pas » but « il ne sera pas ».
        if (at > 0 && (before[at - 1] == "c" || before[at - 1] == "n") && form[0] !in VOWELS) before[at - 1] += "e"
        (before + verb + words.drop(at + 1)).joinToString(" ")
    }
    // « Faut-il que… », « était-il temps de… ».
    if (at == 1 && words[0] == "il" && words.size > 2) {
        val rest = words.drop(2).joinToString(" ")
        (forms + words[1]).mapTo(out) { "${invert(it)} $rest" }
    }
    return out
}

private fun invert(form: String): String = if (form.endsWith("a") || form.endsWith("e")) "$form-t-il" else "$form-il"

private fun List<String>.replaced(at: Int, word: String): List<String> = mapIndexed { i, w -> if (i == at) word else w }

private const val VOWELS = "aeéê"
/** The other tenses of « il y a » are grammar words of their own. */
private val THERE_IS = listOf("il", "y", "a")
private val TO_YOU = listOf("c", "est", "à", "toi")
private val IMPERSONAL_STARTS = setOf("il", "ce", "c", "ça", "rien", "mieux", "encore", "peu", "comment", "tant")
private val NEGATED = setOf("il", "ce")
private val OPEN_ENDS = setOf("de", "que", "à", "si")

/** The present of the impersonal verbs, and what it becomes in the other simple tenses. */
private val TENSES: Map<String, List<String>> = mapOf(
    "a" to listOf("avait", "aura", "aurait", "eut", "ait"),
    "agit" to listOf("agissait", "agira", "agirait"),
    "appartient" to listOf("appartenait", "appartiendra", "appartiendrait"),
    "arrive" to listOf("arrivait", "arrivera", "arriverait", "arriva"),
    "convient" to listOf("convenait", "conviendra", "conviendrait", "convint"),
    "est" to listOf("était", "sera", "serait", "fut", "soit"),
    "fait" to listOf("faisait", "fera", "ferait", "fit"),
    "faut" to listOf("fallait", "faudra", "faudrait", "fallut"),
    "importe" to listOf("importait", "importera", "importerait"),
    "incombe" to listOf("incombait", "incombera", "incomberait"),
    "paraît" to listOf("parait", "paraissait", "paraîtrait", "paraitrait"),
    "peut" to listOf("pouvait", "pourra", "pourrait"),
    "reste" to listOf("restait", "restera", "resterait", "resta"),
    "semble" to listOf("semblait", "semblera", "semblerait", "sembla"),
    "sert" to listOf("servait", "servira", "servirait"),
    "suffit" to listOf("suffisait", "suffira", "suffirait"),
    "tarde" to listOf("tardait", "tardera", "tarda"),
    "tient" to listOf("tenait", "tiendra", "tiendrait"),
    "vaut" to listOf("valait", "vaudra", "vaudrait", "valut"),
)

/** Spellings no rule gives, by the card's term: another person, an agreement, or a word more in the middle. */
internal val ALSO_WRITTEN: Map<String, List<String>> = mapOf(
    "a priori" to listOf("à priori"),
    "c'est du pipeau" to listOf("c était du pipeau"),
    "à en croire + nom" to listOf("à l en croire", "à les en croire", "à vous en croire"),
    "à ta place, je + conditionnel" to listOf("à votre place je", "à sa place je", "à leur place je"),
    "après avoir / être + participe passé" to listOf("après être", "après m être", "après t être", "après s être", "après nous être", "après vous être"),
    "ça n'a pas de sens" to listOf("ça a pas de sens", "ça n a aucun sens", "cela n a pas de sens", "cela n a aucun sens"),
    "c'est plus fort que moi" to listOf("que toi", "que lui", "qu elle", "que nous", "que vous", "qu eux", "qu elles").map { "c est plus fort $it" },
    "bon après-midi" to listOf("bonne après-midi"),
    "ce n'est que" to listOf("ce ne sont que", "ce n étaient que", "ce ne seront que", "ce ne furent que"),
    "c'est pas tes oignons / ce ne sont pas tes oignons" to listOf("mes", "tes", "ses", "nos", "vos", "leurs").flatMap {
        listOf("c est pas $it oignons", "ce sont pas $it oignons", "ce ne sont pas $it oignons", "ce n est pas $it oignons")
    },
    "dur de la feuille" to listOf("dure de la feuille", "durs de la feuille", "dures de la feuille"),
    "en avoir sa claque (de)" to listOf("ma", "ta", "notre", "votre", "leur").flatMap { listOf("en avoir $it claque", "en avoir $it claque de") },
    "en ce qui concerne" to listOf("me", "te", "le", "la", "les", "nous", "vous").map { "en ce qui $it concerne" },
    "en fleur" to listOf("en fleurs"),
    "être à deux doigts de + infinitif" to listOf("passer à deux doigts de"),
    "être mal barré" to listOf("être mal barrée", "être mal barrés", "être mal barrées", "mal barré", "mal barrée", "mal barrés", "mal barrées"),
    "être le premier à + infinitif" to listOf("être la première à", "être les premiers à", "être les premières à"),
    "être sur ses gardes" to listOf("mes", "tes", "nos", "vos", "leurs").map { "être sur $it gardes" },
    "être sur son trente-six" to listOf("mon", "ton", "leur").map { "être sur $it trente-six" },
    "faire les courses" to listOf("mes", "tes", "ses", "nos", "vos", "leurs").map { "faire $it courses" },
    "faire le zouave" to listOf("faire les zouaves"),
    "faire ses délices de" to listOf("mes", "tes", "nos", "vos", "leurs").map { "faire $it délices de" },
    "il appartient à… de + infinitif" to listOf("il m appartient de", "il lui appartient de", "il nous appartient de", "il vous appartient de", "il leur appartient de"),
    "il est hors de question de + infinitif / que + subjonctif" to listOf("hors de question", "hors de question de", "hors de question que"),
    "il est temps de + infinitif / que + subjonctif" to listOf("il est grand temps de", "il est grand temps que"),
    "il faut + infinitif / nom" to listOf("me", "te", "lui", "nous", "vous", "leur").map { "il $it faut" },
    "il incombe à… de + infinitif" to listOf("il lui incombe de", "il nous incombe de", "il vous incombe de", "il leur incombe de"),
    "il ne reste plus qu'à + infinitif" to listOf("me", "te", "lui", "nous", "vous", "leur").map { "il ne $it reste plus qu à" },
    "il n'est pas question de + infinitif / que + subjonctif" to listOf("pas question de", "pas question que", "pas question"),
    "il n'y a pas de raison de + infinitif / que + subjonctif" to listOf("y a pas de raison de", "y a pas de raison que"),
    "il s'agit de" to listOf("s agit-il de", "s agit-il"),
    "il suffit de + infinitif" to listOf("me", "te", "lui", "nous", "vous", "leur").map { "il $it suffit de" },
    "il y a" to listOf("y a-t-il", "y avait-il", "y aura-t-il", "y aurait-il"),
    "il y a des chances que + subjonctif" to listOf("il y a de fortes chances que", "il y a de grandes chances que", "il y a de bonnes chances que"),
    "il y a lieu de + infinitif" to listOf("il n y a pas lieu de"),
    "il y a moyen de + infinitif" to listOf("il n y a pas moyen de", "il y a toujours moyen de", "y a moyen de"),
    "ne t'inquiète pas / ne vous inquiétez pas" to listOf("t inquiète pas", "vous inquiétez pas"),
    "passer son temps à + infinitif" to listOf("mon", "ton", "notre", "votre", "leur").map { "passer $it temps à" },
    "pour avoir / être + participe passé" to listOf("pour être", "pour s être"),
    "que ne + verbe" to listOf("que n"),
    "quel que soit + nom" to listOf("quelle que soit", "quels que soient", "quelles que soient", "quel que fût", "quelle que fût", "quels que fussent", "quelles que fussent"),
    "se rendre compte de / que" to listOf("se rendre compte"),
    "la lanterne rouge" to listOf("être lanterne rouge"),
    "les tenants et les aboutissants" to listOf("tenants et aboutissants", "tenants et les aboutissants"),
    "mentir comme un arracheur de dents" to listOf("mentir comme des arracheurs de dents"),
    "mettre un bémol (à)" to listOf("mettre un petit bémol"),
    "pendre la crémaillère" to listOf("ma", "ta", "sa", "notre", "votre", "leur").map { "pendre $it crémaillère" },
    "prendre un râteau" to listOf("se prendre un râteau"),
    "prendre une gamelle" to listOf("se prendre une gamelle", "ramasser une gamelle"),
    "tu aurais pu + infinitif" to listOf("vous auriez pu"),
    "tu devrais + infinitif" to listOf("vous devriez"),
    "tu ferais mieux de + infinitif" to listOf(
        "je ferais mieux de", "il ferait mieux de", "elle ferait mieux de", "on ferait mieux de",
        "nous ferions mieux de", "vous feriez mieux de", "ils feraient mieux de", "elles feraient mieux de",
    ),
    "un cercle vicieux" to listOf("cercles vicieux"),
    "un secret de Polichinelle" to listOf("secrets de polichinelle"),
    "un coup de semonce" to listOf("coups de semonce"),
    "une brebis galeuse" to listOf("brebis galeuses"),
    "vivement + nom / que + subjonctif" to listOf("vivement que"),
)
