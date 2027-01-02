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

import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant

/**
 * Generates concise English translations for each conjugated person and tense in a verb table from
 * the verb's primary English gloss (e.g. "to speak", "to go", "to wash oneself"). Platform-free.
 */
object EnglishVerbGloss {

    private data class Irr(val s3: String, val past: String, val pp: String, val ing: String? = null)

    private val IRREGULARS = mapOf(
        "be" to Irr("is", "was", "been", "being"),
        "have" to Irr("has", "had", "had", "having"),
        "do" to Irr("does", "did", "done", "doing"),
        "go" to Irr("goes", "went", "gone", "going"),
        "say" to Irr("says", "said", "said"),
        "make" to Irr("makes", "made", "made", "making"),
        "know" to Irr("knows", "knew", "known"),
        "take" to Irr("takes", "took", "taken", "taking"),
        "see" to Irr("sees", "saw", "seen", "seeing"),
        "come" to Irr("comes", "came", "come", "coming"),
        "think" to Irr("thinks", "thought", "thought"),
        "give" to Irr("gives", "gave", "given", "giving"),
        "find" to Irr("finds", "found", "found"),
        "tell" to Irr("tells", "told", "told"),
        "become" to Irr("becomes", "became", "become", "becoming"),
        "leave" to Irr("leaves", "left", "left", "leaving"),
        "feel" to Irr("feels", "felt", "felt"),
        "put" to Irr("puts", "put", "put", "putting"),
        "bring" to Irr("brings", "brought", "brought"),
        "begin" to Irr("begins", "began", "begun", "beginning"),
        "keep" to Irr("keeps", "kept", "kept"),
        "hold" to Irr("holds", "held", "held"),
        "write" to Irr("writes", "wrote", "written", "writing"),
        "stand" to Irr("stands", "stood", "stood"),
        "hear" to Irr("hears", "heard", "heard"),
        "let" to Irr("lets", "let", "let", "letting"),
        "mean" to Irr("means", "meant", "meant"),
        "set" to Irr("sets", "set", "set", "setting"),
        "meet" to Irr("meets", "met", "met"),
        "run" to Irr("runs", "ran", "run", "running"),
        "pay" to Irr("pays", "paid", "paid"),
        "prepay" to Irr("prepays", "prepaid", "prepaid"),
        "sublet" to Irr("sublets", "sublet", "sublet", "subletting"),
        "sit" to Irr("sits", "sat", "sat", "sitting"),
        "speak" to Irr("speaks", "spoke", "spoken"),
        "lie" to Irr("lies", "lay", "lain", "lying"),
        "lead" to Irr("leads", "led", "led"),
        "read" to Irr("reads", "read", "read"),
        "grow" to Irr("grows", "grew", "grown"),
        "lose" to Irr("loses", "lost", "lost", "losing"),
        "fall" to Irr("falls", "fell", "fallen"),
        "send" to Irr("sends", "sent", "sent"),
        "build" to Irr("builds", "built", "built"),
        "understand" to Irr("understands", "understood", "understood"),
        "draw" to Irr("draws", "drew", "drawn"),
        "break" to Irr("breaks", "broke", "broken"),
        "spend" to Irr("spends", "spent", "spent"),
        "cut" to Irr("cuts", "cut", "cut", "cutting"),
        "rise" to Irr("rises", "rose", "risen", "rising"),
        "drive" to Irr("drives", "drove", "driven", "driving"),
        "buy" to Irr("buys", "bought", "bought"),
        "wear" to Irr("wears", "wore", "worn"),
        "choose" to Irr("chooses", "chose", "chosen", "choosing"),
        "eat" to Irr("eats", "ate", "eaten"),
        "drink" to Irr("drinks", "drank", "drunk"),
        "sleep" to Irr("sleeps", "slept", "slept"),
        "sing" to Irr("sings", "sang", "sung"),
        "swim" to Irr("swims", "swam", "swum", "swimming"),
        "fly" to Irr("flies", "flew", "flown"),
        "forget" to Irr("forgets", "forgot", "forgotten", "forgetting"),
        "forgive" to Irr("forgives", "forgave", "forgiven", "forgiving"),
        "get" to Irr("gets", "got", "got", "getting"),
        "win" to Irr("wins", "won", "won", "winning"),
        "sell" to Irr("sells", "sold", "sold"),
        "teach" to Irr("teaches", "taught", "taught"),
        "catch" to Irr("catches", "caught", "caught"),
        "fight" to Irr("fights", "fought", "fought"),
        "throw" to Irr("throws", "threw", "thrown"),
        "hide" to Irr("hides", "hid", "hidden", "hiding"),
        "bite" to Irr("bites", "bit", "bitten", "biting"),
        "blow" to Irr("blows", "blew", "blown"),
        "burn" to Irr("burns", "burned", "burned"),
        "cost" to Irr("costs", "cost", "cost"),
        "deal" to Irr("deals", "dealt", "dealt"),
        "dig" to Irr("digs", "dug", "dug", "digging"),
        "dream" to Irr("dreams", "dreamed", "dreamed"),
        "feed" to Irr("feeds", "fed", "fed"),
        "freeze" to Irr("freezes", "froze", "frozen", "freezing"),
        "hang" to Irr("hangs", "hung", "hung"),
        "hit" to Irr("hits", "hit", "hit", "hitting"),
        "hurt" to Irr("hurts", "hurt", "hurt"),
        "lend" to Irr("lends", "lent", "lent"),
        "light" to Irr("lights", "lit", "lit"),
        "ride" to Irr("rides", "rode", "ridden", "riding"),
        "ring" to Irr("rings", "rang", "rung"),
        "shake" to Irr("shakes", "shook", "shaken", "shaking"),
        "shine" to Irr("shines", "shone", "shone", "shining"),
        "shoot" to Irr("shoots", "shot", "shot"),
        "show" to Irr("shows", "showed", "shown"),
        "shut" to Irr("shuts", "shut", "shut", "shutting"),
        "sink" to Irr("sinks", "sank", "sunk"),
        "slide" to Irr("slides", "slid", "slid", "sliding"),
        "smell" to Irr("smells", "smelled", "smelled"),
        "steal" to Irr("steals", "stole", "stolen"),
        "stick" to Irr("sticks", "stuck", "stuck"),
        "strike" to Irr("strikes", "struck", "struck", "striking"),
        "swear" to Irr("swears", "swore", "sworn"),
        "sweep" to Irr("sweeps", "swept", "swept"),
        "tear" to Irr("tears", "tore", "torn"),
        "wake" to Irr("wakes", "woke", "woken", "waking"),
        "weep" to Irr("weeps", "wept", "wept"),
        "bear" to Irr("bears", "bore", "borne"),
        "beat" to Irr("beats", "beat", "beaten"),
        "bend" to Irr("bends", "bent", "bent"),
        "bet" to Irr("bets", "bet", "bet", "betting"),
        "bid" to Irr("bids", "bid", "bid", "bidding"),
        "bind" to Irr("binds", "bound", "bound"),
        "bleed" to Irr("bleeds", "bled", "bled"),
        "breed" to Irr("breeds", "bred", "bred"),
        "burst" to Irr("bursts", "burst", "burst"),
        "cast" to Irr("casts", "cast", "cast"),
        "cling" to Irr("clings", "clung", "clung"),
        "creep" to Irr("creeps", "crept", "crept"),
        "flee" to Irr("flees", "fled", "fled", "fleeing"),
        "forbid" to Irr("forbids", "forbade", "forbidden", "forbidding"),
        "grind" to Irr("grinds", "ground", "ground"),
        "kneel" to Irr("kneels", "knelt", "knelt"),
        "lay" to Irr("lays", "laid", "laid"),
        "inlay" to Irr("inlays", "inlaid", "inlaid"),
        "tread" to Irr("treads", "trod", "trodden"),
        "sow" to Irr("sows", "sowed", "sown"),
        "lean" to Irr("leans", "leaned", "leaned"),
        "leap" to Irr("leaps", "leaped", "leaped"),
        "seek" to Irr("seeks", "sought", "sought"),
        "sew" to Irr("sews", "sewed", "sewn"),
        "shrink" to Irr("shrinks", "shrank", "shrunk"),
        "spin" to Irr("spins", "spun", "spun", "spinning"),
        "spit" to Irr("spits", "spat", "spat", "spitting"),
        "split" to Irr("splits", "split", "split", "splitting"),
        "spread" to Irr("spreads", "spread", "spread"),
        "spring" to Irr("springs", "sprang", "sprung"),
        "sting" to Irr("stings", "stung", "stung"),
        "stink" to Irr("stinks", "stank", "stunk"),
        "stride" to Irr("strides", "strode", "stridden", "striding"),
        "swing" to Irr("swings", "swung", "swung"),
        "weave" to Irr("weaves", "wove", "woven", "weaving"),
        "wind" to Irr("winds", "wound", "wound"),
        "wring" to Irr("wrings", "wrung", "wrung"),
        "quit" to Irr("quits", "quit", "quit", "quitting"),
        "slit" to Irr("slits", "slit", "slit", "slitting"),
        "arise" to Irr("arises", "arose", "arisen", "arising"),
        "breastfeed" to Irr("breastfeeds", "breastfed", "breastfed"),
        "broadcast" to Irr("broadcasts", "broadcast", "broadcast"),
        "fling" to Irr("flings", "flung", "flung"),
        "force-feed" to Irr("force-feeds", "force-fed", "force-fed"),
        "foresee" to Irr("foresees", "foresaw", "foreseen"),
        "offset" to Irr("offsets", "offset", "offset", "offsetting"),
        "rid" to Irr("rids", "rid", "rid", "ridding"),
        "saw" to Irr("saws", "sawed", "sawn"),
        "shear" to Irr("shears", "sheared", "shorn"),
        "shed" to Irr("sheds", "shed", "shed", "shedding"),
        "shit" to Irr("shits", "shat", "shat", "shitting"),
        "shoe" to Irr("shoes", "shod", "shod"),
        "slay" to Irr("slays", "slew", "slain"),
        "string" to Irr("strings", "strung", "strung"),
        "strive" to Irr("strives", "strove", "striven", "striving"),
        "swell" to Irr("swells", "swelled", "swollen"),
        "can" to Irr("can", "could", "been able to"),
    )

    private val PREFIXED_IRREGULARS = listOf(
        "over", "under", "out", "mis", "re", "un", "up", "with", "for", "be",
    )

    // Regular verbs that only look like a prefix and an irregular verb: behaved, relayed.
    private val NOT_PREFIXED = setOf("behave", "relay")

    private val DOUBLE_PAST = mapOf(
        "stop" to "stopped", "plan" to "planned", "hug" to "hugged", "chat" to "chatted",
        "slip" to "slipped", "drop" to "dropped", "grab" to "grabbed", "rub" to "rubbed",
        "nod" to "nodded", "skip" to "skipped", "clap" to "clapped", "tap" to "tapped",
        "wrap" to "wrapped", "snap" to "snapped", "trap" to "trapped", "drag" to "dragged",
        "beg" to "begged", "sob" to "sobbed", "rob" to "robbed", "ban" to "banned",
        "scan" to "scanned", "stab" to "stabbed", "step" to "stepped", "rip" to "ripped",
        "tip" to "tipped", "dip" to "dipped", "sip" to "sipped", "zip" to "zipped",
        "fit" to "fitted", "pat" to "patted", "rot" to "rotted", "dot" to "dotted",
        "jog" to "jogged", "log" to "logged", "hop" to "hopped", "pop" to "popped",
        "mop" to "mopped", "chop" to "chopped", "shop" to "shopped", "spot" to "spotted",
        "prefer" to "preferred", "permit" to "permitted", "admit" to "admitted",
        "commit" to "committed", "submit" to "submitted", "transmit" to "transmitted",
        "omit" to "omitted", "emit" to "emitted", "regret" to "regretted",
        "occur" to "occurred", "refer" to "referred", "transfer" to "transferred",
        "confer" to "conferred", "defer" to "deferred", "infer" to "inferred",
        "control" to "controlled", "patrol" to "patrolled", "compel" to "compelled",
        "repel" to "repelled", "expel" to "expelled", "excel" to "excelled",
        "rebel" to "rebelled", "equip" to "equipped", "regret" to "regretted",
        "travel" to "travelled", "cancel" to "cancelled", "panic" to "panicked",
        "mimic" to "mimicked", "picnic" to "picnicked", "traffic" to "trafficked",
        "allot" to "allotted", "embed" to "embedded", "extol" to "extolled", "format" to "formatted",
        "fulfil" to "fulfilled", "handicap" to "handicapped", "incur" to "incurred", "propel" to "propelled",
        "squat" to "squatted", "unpin" to "unpinned", "unplug" to "unplugged", "yap" to "yapped",
        "zigzag" to "zigzagged", "bivouac" to "bivouacked", "frolic" to "frolicked",
        "acquit" to "acquitted", "dispel" to "dispelled", "instil" to "instilled", "overlap" to "overlapped",
        "retransmit" to "retransmitted", "unjam" to "unjammed",
        "abhor" to "abhorred", "kidnap" to "kidnapped", "outstrip" to "outstripped", "overstep" to "overstepped",
        "program" to "programmed", "recur" to "recurred", "refit" to "refitted", "reprogram" to "reprogrammed",
        "unknot" to "unknotted", "unwrap" to "unwrapped", "unzip" to "unzipped", "waterlog" to "waterlogged",
        "gun" to "gunned", "tin" to "tinned",
        // British spelling, as the cards have it: American English writes « enroll », and « labeled » is made from « labelled ».
        "annul" to "annulled", "appal" to "appalled", "channel" to "channelled", "disembowel" to "disembowelled",
        "distil" to "distilled", "enrol" to "enrolled", "enthral" to "enthralled", "equal" to "equalled", "fuel" to "fuelled",
        "gambol" to "gambolled", "label" to "labelled", "level" to "levelled", "libel" to "libelled", "marvel" to "marvelled",
        "model" to "modelled", "pedal" to "pedalled", "quarrel" to "quarrelled", "refuel" to "refuelled", "remodel" to "remodelled",
        "revel" to "revelled", "rival" to "rivalled", "shovel" to "shovelled", "shrivel" to "shrivelled", "signal" to "signalled",
        "spiral" to "spiralled", "swivel" to "swivelled", "total" to "totalled", "unravel" to "unravelled", "worship" to "worshipped",
    )

    private val SUBJECTS = listOf("I", "you", "he / she / one", "we", "you", "they")
    private val REFL_OBJ = listOf("myself", "yourself", "themselves", "ourselves", "yourselves", "themselves")
    private val POSSESSIVES = listOf("my", "your", "their", "our", "your", "their")

    /** "one's" in a meaning becomes the subject's own: "to change one's mind", I change my mind. Not "someone's". */
    private val ONES = Regex("""(?<![A-Za-z])one['’]s\b""")

    /**
     * Returns an English translation for the [personIndex]-th line of [tense] given [gloss],
     * or null when [gloss] is blank or not translatable. [variant] picks "have got" (UK) or
     * "have gotten" (US and Canada).
     */
    fun translate(
        gloss: String?,
        tense: VerbTense,
        personIndex: Int,
        impersonal: Boolean = false,
        variant: EnglishVariant = EnglishVariant.UK,
    ): String? {
        val raw = cleanGloss(gloss) ?: return null
        adverbFirst(raw)?.let { (adverb, rest) -> return translate("to $rest", tense, personIndex, impersonal, variant)?.let { withAdverb(it, adverb) } }
        // "To lie (say something untrue)" is regular: lied, not lay or lain.
        val untruth = gloss.orEmpty().contains("untrue", ignoreCase = true)
        val parts = raw.split(' ', limit = 2)
        val verb = parts[0].lowercase()
        val tailRaw = parts.getOrNull(1).orEmpty()
        if (verb.isEmpty() || !verb.all { it.isLetter() || it == '-' }) return null

        val idx = if (impersonal) 2 else personIndex.coerceIn(0, 5)
        val subj = if (impersonal) "it" else SUBJECTS[idx]
        val reflPronoun = if (tense == VerbTense.Imperatif) {
            when (personIndex) {
                0 -> "yourself"
                1 -> "ourselves"
                else -> "yourselves"
            }
        } else {
            REFL_OBJ[idx]
        }
        val possessive = if (tense == VerbTense.Imperatif) (if (personIndex == 1) "our" else "your") else POSSESSIVES[idx]
        val tail = if (tailRaw.isEmpty()) "" else " " + tailRaw.replace("oneself", reflPronoun).replace(ONES, possessive)

        // Handle English modals "can" and "must" cleanly across compound/future/conditional tenses.
        if (verb == "can") {
            val bePres = when (idx) { 0 -> "am"; 2 -> "is"; else -> "are" }
            val havePres = if (idx == 2) "has" else "have"
            return when (tense) {
                VerbTense.Present -> "$subj can$tail"
                VerbTense.PasseCompose -> "$subj could$tail / $havePres been able to$tail"
                VerbTense.Imparfait -> "$subj could$tail / used to be able to$tail"
                VerbTense.FuturProche -> "$subj $bePres going to be able to$tail"
                VerbTense.FuturSimple -> "$subj will be able to$tail"
                VerbTense.PlusQueParfait -> "$subj had been able to$tail"
                VerbTense.Conditionnel -> "$subj could$tail / would be able to$tail"
                VerbTense.ConditionnelPasse -> "$subj would have been able to$tail"
                VerbTense.FuturAnterieur -> "$subj will have been able to$tail"
                VerbTense.Subjonctif -> "(that) $subj can$tail"
                VerbTense.SubjonctifPasse -> "(that) $subj $havePres been able to$tail"
                VerbTense.PasseRecent -> "$subj was just able to$tail"
                VerbTense.PasseSimple -> "$subj could$tail"
                VerbTense.PasseAnterieur -> "$subj had been able to$tail"
                VerbTense.SubjonctifImparfait -> "(that) $subj could$tail"
                VerbTense.SubjonctifPlusQueParfait -> "(that) $subj had been able to$tail"
                VerbTense.Imperatif -> "be able to$tail!"
            }
        }
        if (verb == "must") {
            val bePres = when (idx) { 0 -> "am"; 2 -> "is"; else -> "are" }
            val havePres = if (idx == 2) "has" else "have"
            return when (tense) {
                VerbTense.Present -> "$subj must$tail"
                VerbTense.PasseCompose -> "$subj had to$tail / $havePres had to$tail"
                VerbTense.Imparfait -> "$subj had to$tail / used to have to$tail"
                VerbTense.FuturProche -> "$subj $bePres going to have to$tail"
                VerbTense.FuturSimple -> "$subj will have to$tail"
                VerbTense.PlusQueParfait -> "$subj had had to$tail"
                VerbTense.Conditionnel -> "$subj should$tail / would have to$tail"
                VerbTense.ConditionnelPasse -> "$subj should have$tail / would have had to$tail"
                VerbTense.FuturAnterieur -> "$subj will have had to$tail"
                VerbTense.Subjonctif -> "(that) $subj must$tail"
                VerbTense.SubjonctifPasse -> "(that) $subj $havePres had to$tail"
                VerbTense.PasseRecent -> "$subj just had to$tail"
                VerbTense.PasseSimple -> "$subj had to$tail"
                VerbTense.PasseAnterieur -> "$subj had had to$tail"
                VerbTense.SubjonctifImparfait -> "(that) $subj had to$tail"
                VerbTense.SubjonctifPlusQueParfait -> "(that) $subj had had to$tail"
                VerbTense.Imperatif -> "have to$tail!"
            }
        }

        val base = verb + tail
        val s3 = thirdPerson(verb) + tail
        val past = (if (untruth && verb == "lie") "lied" else spelled(pastTense(verb), variant)) + tail
        val pp = (if (untruth && verb == "lie") "lied" else pastParticiple(verb, variant)) + tail

        if (tense == VerbTense.Imperatif) {
            return when (personIndex) {
                0 -> "$base!"
                1 -> "let’s $base!"
                else -> "$base!"
            }
        }

        val isBe = verb == "be"
        val presForm = when {
            isBe && idx == 0 -> "am$tail"
            isBe && idx == 2 -> "is$tail"
            isBe -> "are$tail"
            idx == 2 -> s3
            else -> base
        }
        val bePres = when (idx) {
            0 -> "am"
            2 -> "is"
            else -> "are"
        }
        val havePres = if (idx == 2) "has" else "have"
        val pastBe = if (isBe) {
            if (idx == 0 || idx == 2) "was$tail" else "were$tail"
        } else {
            past
        }

        return when (tense) {
            VerbTense.Present -> "$subj $presForm"
            VerbTense.PasseCompose -> "$subj $pastBe / $havePres $pp"
            VerbTense.Imparfait -> if (isBe) "$subj $pastBe" else "$subj used to $base"
            VerbTense.FuturProche -> "$subj $bePres going to $base"
            VerbTense.FuturSimple -> "$subj will $base"
            VerbTense.PlusQueParfait -> "$subj had $pp"
            VerbTense.Conditionnel -> "$subj would $base"
            VerbTense.ConditionnelPasse -> "$subj would have $pp"
            VerbTense.FuturAnterieur -> "$subj will have $pp"
            VerbTense.Subjonctif -> "(that) $subj $presForm"
            VerbTense.SubjonctifPasse -> "(that) $subj $havePres $pp"
            VerbTense.PasseRecent -> "$subj $havePres just $pp"
            VerbTense.PasseSimple -> "$subj $pastBe"
            VerbTense.PasseAnterieur -> "$subj had $pp"
            VerbTense.SubjonctifImparfait -> "(that) $subj $pastBe"
            VerbTense.SubjonctifPlusQueParfait -> "(that) $subj had $pp"
            VerbTense.Imperatif -> "$base!"
        }
    }

    /**
     * English for one of a verb's [VerbForm]s: "to have spoken", "speaking", "having spoken", "while
     * speaking". Null where [translate] would give none. [variant] picks "to have got" (UK) or "to
     * have gotten" (US and Canada).
     */
    fun otherForm(gloss: String?, form: VerbForm, variant: EnglishVariant = EnglishVariant.UK): String? {
        val raw = cleanGloss(gloss) ?: return null
        adverbFirst(raw)?.let { (adverb, rest) -> return otherForm("to $rest", form, variant)?.let { withAdverb(it, adverb) } }
        val parts = raw.split(' ', limit = 2)
        val verb = parts[0].lowercase()
        if (verb.isEmpty() || !verb.all { it.isLetter() || it == '-' }) return null
        val tail = parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
        val untruth = gloss.orEmpty().contains("untrue", ignoreCase = true)
        val (ing, pp) = when (verb) {
            "can" -> "being able to$tail" to "been able to$tail"
            "must" -> "having to$tail" to "had to$tail"
            else -> spelled(ingForm(verb), variant) + tail to (if (untruth && verb == "lie") "lied" else pastParticiple(verb, variant)) + tail
        }
        return when (form) {
            VerbForm.InfinitifPasse -> "to have $pp"
            VerbForm.ParticipePresent -> ing
            VerbForm.ParticipePasseCompose -> "having $pp"
            VerbForm.Gerondif -> "while $ing"
        }
    }

    /**
     * Other English wordings of the same line that a typed answer may use, without the subject: the
     * progressive for the present (« je mange », I am eating), the progressive and the simple past
     * for the imparfait (« je mangeais », I was eating; « je savais », I knew), and "just ate" for
     * the passé récent, and the bare verb for the subjonctif. They are accepted, not shown: "I am
     * knowing" is not English.
     */
    fun alsoAccepted(gloss: String?, tense: VerbTense, personIndex: Int, impersonal: Boolean = false): List<String> {
        val raw = cleanGloss(gloss) ?: return emptyList()
        adverbFirst(raw)?.let { (adverb, rest) ->
            val subject = if (impersonal) "it" else SUBJECTS[personIndex.coerceIn(0, 5)]
            val shown = translate("to $rest", tense, personIndex, impersonal).orEmpty().removePrefix("(that) ").removePrefix("$subject ").split(" / ")
            val others = alsoAccepted("to $rest", tense, personIndex, impersonal)
            // « j'ai failli tomber » is "I nearly fell" as much as "I almost fell".
            return others.map { withAdverb(it, adverb) } + (LEADING_ADVERBS - adverb).flatMap { other -> (shown + others).map { withAdverb(it, other) } }
        }
        val parts = raw.split(' ', limit = 2)
        val verb = parts[0].lowercase()
        if (verb.isEmpty() || !verb.all { it.isLetter() || it == '-' } || verb == "can" || verb == "must") return emptyList()
        val idx = if (impersonal) 2 else personIndex.coerceIn(0, 5)
        val tail = parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { " " + it.replace("oneself", REFL_OBJ[idx]).replace(ONES, POSSESSIVES[idx]) }.orEmpty()
        val untruth = gloss.orEmpty().contains("untrue", ignoreCase = true)
        val isBe = verb == "be"
        val wasWere = if (idx == 0 || idx == 2) "was" else "were"
        val past = when {
            isBe -> wasWere
            untruth && verb == "lie" -> "lied"
            else -> pastTense(verb)
        } + tail
        val amIsAre = when (idx) {
            0 -> "am"
            2 -> "is"
            else -> "are"
        }
        val ing = ingForm(verb) + tail
        return when (tense) {
            VerbTense.Present -> if (isBe) emptyList() else listOf("$amIsAre $ing")
            VerbTense.Imparfait -> if (isBe) listOf("used to be$tail") else listOf("$wasWere $ing", past)
            VerbTense.PasseRecent -> listOf("just $past")
            // « qu'il mange »: "that he eat", as after "I suggest", and "that he is eating".
            VerbTense.Subjonctif -> if (isBe) listOf("be$tail") else listOf(verb + tail, "$amIsAre $ing")
            else -> emptyList()
        }
    }

    /** "almost" and "do something" for "to almost do something", or null: the verb to conjugate is the one after it. */
    private fun adverbFirst(raw: String): Pair<String, String>? =
        raw.split(' ', limit = 2).takeIf { it.size == 2 && it[0].lowercase() in LEADING_ADVERBS }?.let { it[0].lowercase() to it[1] }

    /** "I almost did something / have almost done something": the adverb goes after the subject and the first auxiliary. */
    private fun withAdverb(line: String, adverb: String): String = BEFORE_ADVERB.replace(line) { "${it.value}$adverb " }

    private val LEADING_ADVERBS = setOf("almost", "nearly")
    private val BEFORE_ADVERB =
        Regex("""(?:^|(?<! he| she) / (?!she |one ))(?:\(that\) )?(?:let’s )?(?:(?:he / she / one|I|you|we|they|it) )?(?:(?:to have|having|while|used to|(?:am|is|are) going to|will|would|had|has|have|am|is|are|was|were|just) )?""")

    private fun ingForm(verb: String): String {
        lookupIrregular(verb)?.ing?.let { return it }
        val last = verb.substringAfterLast('-')
        DOUBLE_PAST[last]?.let { return verb.dropLast(last.length) + it.removeSuffix("ed") + "ing" }
        return when {
            doublesLastLetter(verb) -> verb + verb.last() + "ing"
            verb.endsWith("ie") -> verb.dropLast(2) + "ying"
            verb.endsWith("e") && !verb.endsWith("ee") && !verb.endsWith("ye") && !verb.endsWith("oe") -> verb.dropLast(1) + "ing"
            else -> verb + "ing"
        }
    }

    /**
     * "I don't know" for « j'ignore », whose meaning is said in the negative: "not to know". Null for
     * any other wording, and in the tenses where English would need more than "not".
     */
    fun translateNegative(wording: String, tense: VerbTense, personIndex: Int): String? {
        val positive = wording.trim().takeIf { it.startsWith("not to ", ignoreCase = true) }?.drop(4) ?: return null
        val base = cleanGloss(positive) ?: return null
        val subject = SUBJECTS[personIndex.coerceIn(0, 5)]
        val does = if (personIndex == 2) "does" else "do"
        return when (tense) {
            VerbTense.Present -> "$subject $does not $base"
            VerbTense.Subjonctif -> "(that) $subject $does not $base"
            VerbTense.Imparfait, VerbTense.PasseSimple -> "$subject did not $base"
            VerbTense.SubjonctifImparfait -> "(that) $subject did not $base"
            VerbTense.Imperatif -> if (personIndex == 1) "let us not $base!" else "do not $base!"
            VerbTense.PasseCompose -> "$subject did not $base / ${NOT.replaceFirst(perfect(positive, tense, personIndex), "$1 not ")}"
            else -> translate(positive, tense, personIndex)?.let { NOT.replaceFirst(it, "$1 not ") }
        }
    }

    private fun perfect(gloss: String, tense: VerbTense, personIndex: Int): String =
        translate(gloss, tense, personIndex).orEmpty().substringAfter(" / ")

    /** The auxiliary that "not" follows. */
    private val NOT = Regex("""\b(will|would|had|has|have|am|is|are) """)

    /**
     * The part of a gloss that [translate] conjugates, for comparing two cards: "to stop", and "to get
     * someone used to" with and without its object. Empty for "to be", which says nothing alone.
     */
    fun keys(gloss: String): Set<String> {
        // "To lie (say something untrue)" and "to lie (down)" are two verbs.
        val untruth = if (gloss.contains("untrue", ignoreCase = true)) " (untrue)" else ""
        return listOfNotNull(cleanGloss(gloss), cleanGloss(gloss, objects = false))
            .map { EnglishSpelling.canonical(it.lowercase().replace('’', '\'').replace("somebody", "someone")) + untruth }
            .filterTo(LinkedHashSet()) { it != "be" }
    }

    /** [gloss] without the brackets [translate] reads as an object: "to get used to". */
    fun withoutObjects(gloss: String): String? = cleanGloss(gloss, objects = false)?.let { "to $it" }

    private fun cleanGloss(gloss: String?, objects: Boolean = true): String? {
        if (gloss.isNullOrBlank()) return null
        val noParens = stripParens(if (objects) OBJECT.replace(gloss, ::openObject) else gloss)
        // "not to know, to be unaware of": a sense said in the negative can't be conjugated by rule.
        val first = noParens
            .split(';', ',', '/')
            .firstOrNull { it.isNotBlank() && !it.trim().startsWith("not ", ignoreCase = true) }
            ?.trim()
            ?: return null
        val stripped = if (first.startsWith("to ", ignoreCase = true)) first.drop(3).trim() else first
        // "to get (someone) used to" leaves two spaces where the brackets were.
        return stripped.replace(SPACES, " ").takeIf { it.isNotEmpty() }
    }

    /** An object in brackets with more of the verb behind it: "to get (someone) used to", "to speak (a language) badly". */
    private val OBJECT = Regex("""(?<=[a-z] )\(([^()]+)\)(?= [a-z])""")

    /** Words in brackets that may be left out and aren't an object: "to go (back) home". */
    private val NOT_OBJECTS = setOf("back", "look", "up", "down", "over", "out", "away", "off", "again", "pour")

    private fun openObject(match: MatchResult): String {
        val first = match.groupValues[1].substringBefore(',').trim()
        return if (first in NOT_OBJECTS || first.startsWith("to ")) match.value else first
    }

    private fun stripParens(s: String): String {
        val sb = StringBuilder(s.length)
        var depth = 0
        for (c in s) {
            when (c) {
                '(' -> depth++
                ')' -> if (depth > 0) depth--
                else -> if (depth == 0) sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun lookupIrregular(verb: String): Irr? {
        IRREGULARS[verb]?.let { return it }
        if (verb in NOT_PREFIXED) return null
        for (prefix in PREFIXED_IRREGULARS) {
            if (verb.startsWith(prefix) && verb.length > prefix.length + 1) {
                val root = verb.removePrefix(prefix)
                IRREGULARS[root]?.let { base ->
                    return Irr(prefix + base.s3, prefix + base.past, prefix + base.pp, base.ing?.let { prefix + it })
                }
            }
        }
        return null
    }

    private fun thirdPerson(verb: String): String {
        lookupIrregular(verb)?.let { return it.s3 }
        return when {
            verb.endsWith("oo") -> "${verb}s"
            verb.endsWith("ch") || verb.endsWith("sh") || verb.endsWith("s") || verb.endsWith("x") || verb.endsWith("z") || verb.endsWith("o") -> "${verb}es"
            verb.endsWith("y") && verb.length >= 2 && verb[verb.length - 2] !in "aeiou" -> verb.dropLast(1) + "ies"
            else -> "${verb}s"
        }
    }

    private fun pastTense(verb: String): String {
        lookupIrregular(verb)?.let { return it.past }
        return regularPast(verb)
    }

    private fun pastParticiple(verb: String, variant: EnglishVariant): String {
        if (verb == "get" && variant != EnglishVariant.UK) return "gotten"
        lookupIrregular(verb)?.let { return it.pp }
        return spelled(regularPast(verb), variant)
    }

    /** « labelled » is « labeled » in American English. */
    private fun spelled(form: String, variant: EnglishVariant): String =
        if (variant == EnglishVariant.UK) form else EnglishSpelling.convert(form, variant)

    private fun regularPast(verb: String): String {
        DOUBLE_PAST[verb]?.let { return it }
        // chit-chat -> chit-chatted: the last part of a hyphenated verb decides the spelling.
        val dash = verb.lastIndexOf('-')
        if (dash > 0) DOUBLE_PAST[verb.substring(dash + 1)]?.let { return verb.substring(0, dash + 1) + it }
        return when {
            doublesLastLetter(verb) -> verb + verb.last() + "ed"
            verb.endsWith("e") -> "${verb}d"
            verb.endsWith("y") && verb.length >= 2 && verb[verb.length - 2] !in "aeiou" -> verb.dropLast(1) + "ied"
            else -> "${verb}ed"
        }
    }

    /**
     * One-syllable verbs that end in a consonant after a single vowel double it: tan, tanned; trip,
     * tripped. Not w, x or y (show, fix, play), and longer verbs are listed in [DOUBLE_PAST].
     */
    private fun doublesLastLetter(verb: String): Boolean {
        if (verb.length < 3 || '-' in verb) return false
        val (before, vowel, last) = Triple(verb[verb.length - 3], verb[verb.length - 2], verb.last())
        if (last in VOWELS || last in "wxy" || vowel !in VOWELS || before in VOWELS || before == 'y') return false
        return VOWEL_GROUP.findAll(verb).count() == 1
    }

    private const val VOWELS = "aeiou"
    private val SPACES = Regex(" {2,}")
    private val VOWEL_GROUP = Regex("[aeiouy]+")
}
