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

package app.ouilearn.core.search

import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup

/**
 * A page of the app that the search finds by its name. A [trainer] is listed with the practice, and
 * the others on their own. [names] holds both languages, so either finds it whatever the app is in.
 */
enum class SearchPlace(val trainer: Boolean, vararg val names: String) {
    Gender(true, "Le ou la", "Le or la", "genders", "genre", "masculine or feminine", "masculin ou féminin"),
    SmallWords(true, "Petits mots", "Small words", "prepositions", "prépositions", "pronouns", "pronoms", "little words"),
    WhichTense(true, "Quel temps choisir", "Which tense", "tenses", "les temps", "choose the tense", "concordance des temps", "when to use"),
    Conjugation(true, "Conjugaison", "Conjugation", "verbs", "verbes"),
    Mistakes(true, "Erreurs fréquentes", "Common mistakes", "faux amis", "false friends", "words that sound alike", "homophones", "paronymes", "anglicismes", "calques"),
    Listening(true, "Écouter un texte", "Listen to a text", "listening", "écoute", "read aloud", "lire à voix haute", "audio"),
    Expressions(true, "Expressions", "Expressions and idioms", "idioms"),
    Constructions(true, "Constructions"),
    LinkingWords(true, "Mots de liaison", "Linking words", "connectors", "connecteurs"),
    SituationDrill(true, "Que diriez-vous", "What would you say", "roleplay"),
    Today(false, "Aujourd’hui", "Today"),
    Lessons(false, "Leçons", "Lessons", "cours", "course"),
    Reading(false, "Lecture", "Reading", "textes", "texts", "stories", "histoires"),
    Culture(false, "Culture", "Culture", "blagues", "jokes", "virelangues", "tongue twisters", "traditions", "customs", "coutumes"),
    Practice(false, "S’entraîner", "Practice", "exercices", "exercises", "drills"),
    Topics(false, "Thèmes", "Topics", "vocabulary lists", "listes de vocabulaire"),
    Grammar(false, "Grammaire", "Grammar"),
    CompareTenses(false, "Comparer les temps", "Compare the tenses", "all the tenses", "tous les temps", "tense comparison", "comparison of tenses", "ligne du temps", "timeline"),
    Situations(false, "Situations"),
    Words(false, "Mots et expressions", "Words and expressions", "tous les mots", "all words", "word list", "liste de mots", "dictionary", "dictionnaire"),
    ExpressionList(false, "Expressions", "Expressions", "locutions", "idioms"),
    Proverbs(false, "Proverbes", "Proverbs", "sayings", "dictons"),
    MyCards(false, "Mes cartes", "My own cards", "my cards"),
    Notes(false, "Mes notes", "My notes", "notebook", "carnet", "cahier"),
    LookedUp(false, "Historique", "History", "looked-up words", "mots consultés", "recent words", "mots récents"),
    AddCard(false, "Ajouter une carte", "Add a card", "new card", "nouvelle carte"),
    WordList(false, "Cartes à partir d’une liste", "Cards from a list", "vocabulary list", "import", "importer", "Anki"),
    EasierWords(false, "Mots plus faciles", "Easier words", "sort words", "trier les mots"),
    Progress(false, "Progrès", "Progress", "statistics", "statistiques", "streak", "série"),
    Calendar(false, "Calendrier et révisions", "Calendar and reviews", "calendrier de révision", "study calendar", "history"),
    Share(false, "Partager mes progrès", "Share my progress"),
    Routine(false, "Routine", "daily routine", "reminders", "rappels", "habit"),
    PasteRoutine(false, "Coller une routine", "Paste a routine", "routine from a teacher", "routine d’un professeur", "shared routine", "routine partagée"),
    Settings(false, "Réglages", "Settings", "paramètres", "preferences", "options"),
    GeneralSettings(false, "Langue de l’appli", "App language", "interface language", "langue de l’interface", "language settings", "notifications", "gestes", "gestures"),
    StudySettings(false, "Objectif quotidien", "Daily goal", "new cards per day", "nouvelles cartes par jour", "daily limit", "limite quotidienne", "memory target", "answer style", "card direction", "sens des cartes"),
    ContentSettings(false, "Mon niveau", "My level", "change level", "changer de niveau", "card sets", "paquets de cartes"),
    CardSettings(false, "Réglages des cartes", "Card settings", "stars", "étoiles", "underline", "souligner"),
    SoundSettings(false, "Voix", "Voice", "speed", "vitesse", "sound effects", "effets sonores", "text-to-speech"),
    AppearanceSettings(false, "Apparence", "Appearance", "dark mode", "mode sombre", "night mode", "mode nuit", "dark theme", "thème sombre", "text size", "taille du texte", "font size", "colours", "couleurs"),
    MotionSettings(false, "Animations", "Animations", "vibration", "confetti", "confettis"),
    DataSettings(false, "Sauvegarde", "Backup", "back up", "restore", "restaurer", "restauration", "export to Anki", "exporter vers Anki", "start over", "reset", "réinitialiser"),
    HelpSettings(false, "Aide", "Help", "feedback", "avis", "report a bug", "signaler un bug", "signaler un bogue", "what’s new", "nouveautés", "take the tour", "visite guidée"),
    About(false, "À propos de OuiLearn", "About OuiLearn", "licence", "privacy", "confidentialité");

    /** A part of [Settings], which comes after every other page. */
    val inSettings: Boolean get() = this in GeneralSettings..HelpSettings
}

/** Something to practise that the search found: a trainer, a tense for Conjugation, a [group][Words] of Small words, or a common mistake. */
sealed interface PracticeHit {
    data class Trainer(val place: SearchPlace) : PracticeHit
    data class Tense(val tense: VerbTense) : PracticeHit
    data class Words(val group: WordGroup) : PracticeHit
    data class Contrast(val group: TenseGroup) : PracticeHit
    data class Slip(val mistake: Mistake) : PracticeHit
}

/** What the one search finds besides words, one list for each heading of its page. */
data class ContentHits(
    val points: List<GrammarPoint> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val practice: List<PracticeHit> = emptyList(),
    val situations: List<Situation> = emptyList(),
    val texts: List<ReadingText> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val places: List<SearchPlace> = emptyList(),
) {
    val isEmpty: Boolean
        get() = points.isEmpty() && lessons.isEmpty() && practice.isEmpty() && situations.isEmpty() && texts.isEmpty() &&
            topics.isEmpty() && places.isEmpty()
}

/**
 * Searches the content that ships with the app: by its name in French or English, with or without
 * accents, a text by its author too, a lesson or a mistake by the grammar it is about, and a topic by
 * what its summary says is in it.
 */
class ContentSearch(
    private val points: GrammarPoints,
    lessons: List<Lesson>,
    mistakes: List<Mistake>,
    situations: List<Situation>,
    texts: List<ReadingText>,
    topics: List<Topic>,
) {
    private val lessonNames = NameSearch(lessons) { l -> listOfNotNull(l.title, l.titleFr) + points.of(l.id)?.names.orEmpty() }
    private val mistakeNames = NameSearch(mistakes) { m ->
        listOf(m.title) + points.forMistake(m.id).flatMap { listOfNotNull(it.name, it.nameEn) } + m.summary
    }
    private val situationSearch = SituationSearch(situations)
    private val textNames = NameSearch(texts) { listOf(it.title, it.titleEn, it.author).filter(String::isNotEmpty) }
    private val topicNames = NameSearch(topics) { listOfNotNull(it.title, it.titleFr) }
    private val topicSummaries = NameSearch(topics) { listOfNotNull(it.title, it.titleFr, it.summary, it.summaryFr) }
    private val tenseNames = NameSearch(VerbTense.entries.toList()) { TENSE_NAMES.getValue(it) }
    private val groupNames = NameSearch(WordGroup.entries.toList()) { WORD_GROUP_NAMES.getValue(it) }
    private val tenseGroupNames = NameSearch(TenseGroup.entries.toList()) { TENSE_GROUP_NAMES.getValue(it) }
    private val trainerNames = NameSearch(SearchPlace.entries.filter { it.trainer }) { it.names.toList() }
    private val placeNames = NameSearch(SearchPlace.entries.filter { !it.trainer }) { it.names.toList() }

    fun search(query: String): ContentHits {
        // Two letters start too many names to be one: only the short names of grammar (« y », « à ») go by them.
        val named = query.count { it.isLetterOrDigit() } >= SHORTEST_NAME
        fun <T> NameSearch<T>.find(): List<T> = if (named) search(query) else emptyList()
        return ContentHits(
            points = points.search(query),
            lessons = lessonNames.find(),
            practice = trainerNames.find().map(PracticeHit::Trainer) + tenseNames.find().map(PracticeHit::Tense) +
                groupNames.find().map(PracticeHit::Words) + tenseGroupNames.find().map(PracticeHit::Contrast) + mistakeNames.find().map(PracticeHit::Slip),
            situations = if (named) situationSearch.search(query) else emptyList(),
            texts = textNames.find(),
            topics = if (NOT_A_LETTER.split(query.lowercase()).all { it.isEmpty() || it in SMALL_WORDS }) emptyList() else (topicNames.find() + topicSummaries.find()).distinct(),
            places = placeNames.find().sortedBy { it.inSettings },
        )
    }

    companion object {
        private const val SHORTEST_NAME = 3

        private val NOT_A_LETTER = Regex("[^\\p{L}]+")

        /** Words that most summaries hold, which someone types to find the word itself: « avec », "with". */
        internal val SMALL_WORDS = setOf(
            "à", "and", "are", "aux", "avec", "can", "ce", "ces", "chez", "comme", "dans", "de", "des", "du", "each", "elle", "en",
            "entre", "est", "et", "for", "from", "how", "in", "into", "is", "it", "la", "le", "les", "leur", "like", "of", "on",
            "one", "or", "others", "ou", "où", "out", "par", "pas", "pour", "put", "que", "qui", "sa", "sans", "se", "ses", "son",
            "sur", "that", "the", "their", "them", "to", "un", "une", "up", "vos", "votre", "vous", "what", "with", "you", "your",
        )

        /** What the groups of Which tense? are called, with both ways round for those that compare two tenses. */
        internal val TENSE_GROUP_NAMES: Map<TenseGroup, List<String>> = mapOf(
            TenseGroup.JustDone to listOf("Passé récent, présent, futur proche", "venir de", "aller + infinitif", "aller + infinitive", "recent past and near future"),
            TenseGroup.ImparfaitPasseCompose to listOf(
                "Imparfait ou passé composé", "Imparfait or passé composé", "passé composé ou imparfait", "passé composé or imparfait", "imparfait vs passé composé", "passé composé vs imparfait",
                "imparfait et passé composé", "passé composé et imparfait", "imparfait and passé composé", "passé composé and imparfait", "imperfect or perfect", "perfect or imperfect", "imperfect vs perfect", "past tenses", "temps du passé",
            ),
            TenseGroup.Depuis to listOf("Depuis", "depuis et le présent", "depuis and the present", "il y a que, ça fait que", "for and since"),
            TenseGroup.EtreAvoir to listOf("Être ou avoir", "Être or avoir", "être vs avoir", "auxiliaires", "auxiliary verbs", "Dr Mrs Vandertramp", "sortir, monter, passer"),
            TenseGroup.PlusQueParfait to listOf("Plus-que-parfait", "plus-que-parfait ou passé composé", "plus-que-parfait or passé composé", "plus-que-parfait vs passé composé", "passé composé vs plus-que-parfait", "pluperfect", "past perfect", "pqp"),
            TenseGroup.PasseSimple to listOf("Passé simple", "passé simple ou imparfait", "passé simple or imparfait", "passé simple vs imparfait", "passé simple vs passé composé", "passé antérieur", "past historic", "literary past"),
            TenseGroup.ProcheSimple to listOf("Futur proche ou futur simple", "Futur proche or futur simple", "futur simple ou futur proche", "futur simple or futur proche", "futur proche vs futur simple", "futur simple vs futur proche", "near or simple future"),
            TenseGroup.QuandFutur to listOf("Quand et le futur", "Quand and the future", "quand + futur", "dès que, lorsque, aussitôt que", "when and the future"),
            TenseGroup.FuturConditionnel to listOf("Futur ou conditionnel", "Futur or conditionnel", "futur vs conditionnel", "conditionnel vs futur", "futur dans le passé", "future in the past", "reported speech", "discours indirect"),
            TenseGroup.FuturAnterieur to listOf("Futur antérieur", "futur antérieur ou futur simple", "futur antérieur or futur simple", "futur simple vs futur antérieur", "futur antérieur vs futur simple", "future perfect"),
            TenseGroup.Si to listOf("Phrases avec si", "Sentences with si", "si + imparfait", "si et le conditionnel", "si and the conditionnel", "if clauses", "si clauses", "hypothèse"),
            TenseGroup.ConditionnelPasse to listOf("Conditionnel passé", "si + plus-que-parfait", "conditionnel vs conditionnel passé", "conditional perfect", "past conditional", "regrets, reproches", "regrets and reproaches"),
            TenseGroup.SubjonctifIndicatif to listOf("Subjonctif ou indicatif", "Subjonctif or indicatif", "indicatif ou subjonctif", "indicatif or subjonctif", "subjonctif vs indicatif", "indicatif vs subjonctif", "when to use the subjonctif", "quand employer le subjonctif", "subjunctive or indicative"),
            TenseGroup.SubjonctifInfinitif to listOf("Subjonctif ou infinitif", "Subjonctif or infinitif", "infinitif ou subjonctif", "infinitif or subjonctif", "subjonctif vs infinitif", "avant que ou avant de", "avant que or avant de", "subjunctive or infinitive"),
            TenseGroup.SubjonctifSens to listOf("Deux modes, deux sens", "Two moods, two meanings", "de sorte que, de façon que", "quelqu’un qui", "mood and meaning"),
            TenseGroup.SubjonctifPasse to listOf("Subjonctif passé", "subjonctif ou subjonctif passé", "subjonctif or subjonctif passé", "subjonctif présent vs subjonctif passé", "past subjunctive"),
        )

        /** What each group of Small words goes by, first its name in French. */
        internal val WORD_GROUP_NAMES: Map<WordGroup, List<String>> = mapOf(
            WordGroup.CountriesIn to listOf("En ou au", "En or au", "en au aux à", "countries", "pays", "in a country", "dans un pays"),
            WordGroup.CountriesFrom to listOf("Venir d’un pays", "From a country", "countries", "pays", "de du des d’"),
            WordGroup.DuDe to listOf("Du ou de", "Du or de", "du de la des", "partitive articles", "articles partitifs", "some and any"),
            WordGroup.MeTeSe to listOf("Me, te, se", "Me, te, se, nous, vous", "reflexive pronouns", "pronoms réfléchis"),
            WordGroup.CeCet to listOf("Ce, cet, cette", "ces, celui, celle, ceux, celles", "ça, cela, ceci", "c’est ou il est", "c’est or il est", "this and that", "demonstratives", "démonstratifs"),
            WordGroup.Quel to listOf("Quel, quelle", "quels, quelles", "which and what"),
            WordGroup.LeLui to listOf("Le ou lui", "Le or lui", "la, les, leur", "object pronouns", "pronoms compléments"),
            WordGroup.YEn to listOf("Y ou en", "Y or en", "y et en", "y and en"),
            WordGroup.ADe to listOf("À ou de", "À or de", "à ou de après un verbe", "à or de after a verb"),
            WordGroup.QuiQue to listOf("Qui ou que", "Qui or que", "dont, où", "relative pronouns", "pronoms relatifs"),
            WordGroup.Order to listOf("Ordre des pronoms", "Order of pronouns", "pronoun order", "double pronouns", "doubles pronoms", "double object pronouns", "donne-le-moi"),
            WordGroup.BonBien to listOf("Bon ou bien", "Bon or bien", "meilleur ou mieux", "meilleur or mieux", "mal, mauvais, pire", "better and best"),
            WordGroup.Tout to listOf("Tout, tous, toutes", "tout, toute, tous, toutes", "all, every, everything", "toute seule, tous les deux"),
            WordGroup.DansEn to listOf("Dans ou en", "Dans or en", "depuis, pendant, pour", "for and since", "time and transport", "temps et transports"),
            WordGroup.Lequel to listOf("Lequel", "laquelle, lesquels, lesquelles", "auquel, duquel"),
            WordGroup.CeQui to listOf("Ce qui ou ce que", "Ce qui or ce que", "ce dont"),
        )

        /** What each tense goes by, first its name in French. */
        internal val TENSE_NAMES: Map<VerbTense, List<String>> = mapOf(
            VerbTense.Present to listOf("Présent", "present tense"),
            VerbTense.PasseCompose to listOf("Passé composé", "past tense", "perfect tense"),
            VerbTense.Imparfait to listOf("Imparfait", "imperfect", "past tense"),
            VerbTense.FuturProche to listOf("Futur proche", "near future"),
            VerbTense.FuturSimple to listOf("Futur simple", "future tense"),
            VerbTense.PlusQueParfait to listOf("Plus-que-parfait", "pluperfect", "past perfect"),
            VerbTense.Conditionnel to listOf("Conditionnel", "conditional"),
            VerbTense.ConditionnelPasse to listOf("Conditionnel passé", "past conditional"),
            VerbTense.FuturAnterieur to listOf("Futur antérieur", "future perfect"),
            VerbTense.Subjonctif to listOf("Subjonctif", "subjunctive"),
            VerbTense.SubjonctifPasse to listOf("Subjonctif passé", "past subjunctive"),
            VerbTense.Imperatif to listOf("Impératif", "imperative", "commands"),
            VerbTense.PasseRecent to listOf("Passé récent", "recent past"),
            VerbTense.PasseSimple to listOf("Passé simple", "past historic", "simple past"),
            VerbTense.PasseAnterieur to listOf("Passé antérieur", "past anterior"),
            VerbTense.SubjonctifImparfait to listOf("Subjonctif imparfait", "imperfect subjunctive"),
            VerbTense.SubjonctifPlusQueParfait to listOf("Subjonctif plus-que-parfait", "pluperfect subjunctive"),
        )
    }
}
