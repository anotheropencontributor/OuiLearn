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
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which orders of a question are French and ask the same, and which only look like it. */
class QuestionFormsTest {
    private val genders = mapOf("chaussures" to Gender.Feminine, "clés" to Gender.Feminine, "avion" to Gender.Masculine, "frère" to Gender.Masculine)
    private val checker = AnswerChecker(genderOf = genders::get)

    private fun verdict(card: String, typed: String) =
        checker.checkFrench(typed, Entry(id = "q", type = EntryType.Sentence, level = Level.A2, term = card, en = listOf("?")), Region.France).verdict

    /** What is wrong may still be a letter or two from right, so a near miss will do. */
    private fun question(card: String, right: List<String> = emptyList(), wrong: List<String> = emptyList()) {
        assertEquals(emptyList(), right.filter { verdict(card, it) != Verdict.Correct }, "right for « $card »")
        assertEquals(emptyList(), wrong.filter { verdict(card, it) !in setOf(Verdict.Wrong, Verdict.Close) }, "wrong for « $card »")
    }

    /** « Ai-je » and « dois-je » are said, « mange-je » and « peux-je » aren't. */
    @Test
    fun aPronounFollowsItsVerb() {
        question(
            "Il a une voiture ?",
            right = listOf("A-t-il une voiture ?", "Est-ce qu'il a une voiture ?"),
            wrong = listOf("Il a-t-il une voiture ?", "Est-il a une voiture ?"),
        )
        question(
            "Je peux payer par carte ?",
            right = listOf("Puis-je payer par carte ?", "Est-ce que je peux payer par carte ?"),
            wrong = listOf("Peux-je payer par carte ?", "Je puis-je payer par carte ?", "Puis-je paye par carte ?"),
        )
        question(
            "Je mange trop ?",
            right = listOf("Est-ce que je mange trop ?"),
            wrong = listOf("Mange-je trop ?"),
        )
        question(
            "J'y vais ?",
            right = listOf("Y vais-je ?", "Est-ce que j'y vais ?"),
            wrong = listOf("Vais-je y ?"),
        )
        question(
            "Tu veux venir avec nous ?",
            right = listOf("Veux-tu venir avec nous ?", "Est-ce que tu veux venir avec nous ?"),
            wrong = listOf("Veux venir-tu avec nous ?", "Veux-tu avec nous venir ?", "Tu veux-tu venir avec nous ?"),
        )
        question(
            "Vous avez été au Québec ?",
            right = listOf("Avez-vous été au Québec ?"),
            wrong = listOf("Avez été-vous au Québec ?"),
        )
        question(
            "Je vous dois combien ?",
            wrong = listOf("Combien je dois-vous ?", "Combien dois-je-vous ?"),
        )
    }

    @Test
    fun smallPronounsStayBeforeTheirVerb() {
        question(
            "Tu te lèves tôt ?",
            right = listOf("Te lèves-tu tôt ?", "Est-ce que tu te lèves tôt ?"),
            wrong = listOf("Lèves-tu te tôt ?", "Lèves-te-tu tôt ?", "Tu lèves-te tôt ?", "Te tu lèves tôt ?"),
        )
        question(
            "Vous vous levez tôt ?",
            right = listOf("Vous levez-vous tôt ?", "Est-ce que vous vous levez tôt ?"),
            wrong = listOf("Vous vous levez-vous tôt ?", "Levez-vous vous tôt ?", "Levez-vous tôt ?"),
        )
        question(
            "Tu t'en vas ?",
            right = listOf("T'en vas-tu ?", "Est-ce que tu t'en vas ?"),
            wrong = listOf("Vas-tu t'en ?"),
        )
        question(
            "Il s'en occupe ?",
            right = listOf("S'en occupe-t-il ?", "Est-ce qu'il s'en occupe ?"),
        )
        question(
            "Tu l'as vu ?",
            right = listOf("L'as-tu vu ?", "Est-ce que tu l'as vu ?"),
            wrong = listOf("As-tu l'vu ?", "As-tu vu l' ?"),
        )
        question(
            "Tu lui as parlé ?",
            right = listOf("Lui as-tu parlé ?"),
            wrong = listOf("As-tu lui parlé ?", "As-tu parlé lui ?"),
        )
        question(
            "Il n'y a pas de pain ?",
            right = listOf("N'y a-t-il pas de pain ?", "Est-ce qu'il n'y a pas de pain ?"),
            wrong = listOf("N'y a pas-t-il de pain ?"),
        )
        question(
            "Tu n'as pas fini ?",
            right = listOf("N'as-tu pas fini ?"),
            wrong = listOf("N'as-tu fini pas ?", "N'as pas-tu fini ?"),
        )
        question(
            "On y va ?",
            right = listOf("Y va-t-on ?", "Est-ce qu'on y va ?"),
            wrong = listOf("Va-t-on y ?", "On va y ?"),
        )
    }

    @Test
    fun aNounStaysBeforeItsVerbAndAPronounRepeatsIt() {
        question(
            "Ton frère est là ?",
            right = listOf("Ton frère est-il là ?", "Est-ce que ton frère est là ?"),
            wrong = listOf("Est ton frère là ?", "Est-il ton frère là ?", "Ton frère est-elle là ?", "Ton frère est-ce là ?", "Ton frère est-ce que est là ?", "Ton frère est-ils là ?"),
        )
        question(
            "Marie et Paul viennent ?",
            right = listOf("Marie et Paul viennent-ils ?"),
            wrong = listOf("Marie et Paul viennent-il ?"),
        )
        question(
            "L'avion est parti ?",
            right = listOf("L'avion est-il parti ?", "Est-ce que l'avion est parti ?"),
            wrong = listOf("L'avion est-elle parti ?", "Est l'avion parti ?"),
        )
        question(
            "Tout le monde est là ?",
            right = listOf("Tout le monde est-il là ?"),
            wrong = listOf("Est tout le monde là ?", "Tout le monde sont-ils là ?"),
        )
        question(
            "Cette place est libre ?",
            right = listOf("Cette place est-elle libre ?"),
            wrong = listOf("Cette place est-il libre ?", "Est cette place libre ?", "Est-elle cette place libre ?"),
        )
        question(
            "Combien coûtent ces chaussures ?",
            right = listOf("Ces chaussures coûtent combien ?", "Combien ces chaussures coûtent-elles ?"),
            wrong = listOf("Combien ces chaussures coûtent-ils ?"),
        )
        question(
            "La lettre est arrivée ?",
            right = listOf("La lettre est-elle arrivée ?"),
            wrong = listOf("La lettre est arrivée-t-elle ?", "Est arrivée la lettre ?"),
        )
        question(
            "Comment Paul a fait ce gâteau ?",
            right = listOf("Comment Paul a-t-il fait ce gâteau ?"),
            wrong = listOf("Comment Paul a fait-il ce gâteau ?"),
        )
    }

    /** Not after « pourquoi », nor between the two parts of a verb, nor before an object. */
    @Test
    fun aNounMayFollowItsVerbAfterAQuestionWord() {
        question(
            "Où habite Paul ?",
            right = listOf("Où est-ce que Paul habite ?", "Paul habite où ?", "Où Paul habite-t-il ?", "Où Paul habite ?"),
            wrong = listOf("Où habite-t-il Paul ?", "Où est-ce que Paul habite-t-il ?", "Habite Paul où ?", "Paul où habite ?", "Est-ce que Paul habite où ?"),
        )
        question(
            "Où se trouve la gare ?",
            right = listOf("La gare se trouve où ?", "Où est-ce que la gare se trouve ?", "Où la gare se trouve-t-elle ?", "Où est-ce que se trouve la gare ?"),
            wrong = listOf("Se trouve la gare où ?", "Où trouve la gare se ?", "Où trouve se la gare ?"),
        )
        question(
            "Où sont allés tes parents ?",
            right = listOf("Tes parents sont allés où ?", "Où tes parents sont-ils allés ?", "Où est-ce que tes parents sont allés ?"),
            wrong = listOf("Où sont tes parents allés ?", "Où sont-ils tes parents allés ?", "Tes parents sont où allés ?"),
        )
        question(
            "À quelle heure est arrivé ton frère ?",
            right = listOf("Ton frère est arrivé à quelle heure ?", "À quelle heure ton frère est-il arrivé ?", "À quelle heure est-ce que ton frère est arrivé ?"),
            wrong = listOf("À quelle heure est ton frère arrivé ?", "Ton frère est à quelle heure arrivé ?", "À quelle heure est-il arrivé ton frère ?"),
        )
        question(
            "Le train part à quelle heure demain ?",
            right = listOf("À quelle heure part le train demain ?", "À quelle heure le train part-il demain ?", "À quelle heure est-ce que le train part demain ?", "Le train part demain à quelle heure ?"),
            wrong = listOf("Le train à quelle heure part demain ?", "À quelle heure le train demain part ?"),
        )
        question(
            "Le prochain train part à quelle heure ?",
            right = listOf("À quelle heure part le prochain train ?", "À quelle heure le prochain train part-il ?"),
            wrong = listOf("Le prochain train à quelle heure part ?"),
        )
        question(
            "Les avions partent quand ?",
            right = listOf("Quand partent les avions ?", "Quand les avions partent-ils ?"),
        )
        question(
            "Quand a été construit ce pont ?",
            right = listOf("Ce pont a été construit quand ?", "Quand ce pont a-t-il été construit ?", "Quand est-ce que ce pont a été construit ?"),
            wrong = listOf("Quand a ce pont été construit ?", "Quand construit ce pont a été ?"),
        )
        question(
            "Pourquoi le magasin ferme ?",
            right = listOf("Pourquoi est-ce que le magasin ferme ?", "Pourquoi le magasin ferme-t-il ?", "Le magasin ferme pourquoi ?"),
            wrong = listOf("Pourquoi ferme le magasin ?", "Pourquoi est-ce que ferme le magasin ?"),
        )
        question(
            "Où Pierre a-t-il caché la bague ?",
            right = listOf("Pierre a caché la bague où ?", "Où est-ce que Pierre a caché la bague ?"),
            wrong = listOf("Où a caché Pierre la bague ?", "Où la bague Pierre a caché ?", "Où a Pierre caché la bague ?", "Où a caché la bague Pierre ?"),
        )
        question(
            "Combien coûte un kilo de pommes ?",
            right = listOf("Un kilo de pommes coûte combien ?", "Combien est-ce qu'un kilo de pommes coûte ?"),
            wrong = listOf("Combien de pommes coûte un kilo ?", "Un kilo coûte combien de pommes ?"),
        )
        question(
            "Combien Paul gagne ?",
            right = listOf("Combien gagne Paul ?", "Paul gagne combien ?", "Combien Paul gagne-t-il ?"),
            wrong = listOf("Gagne Paul combien ?"),
        )
    }

    @Test
    fun aPrepositionGoesWithItsQuestionWord() {
        question(
            "Tu viens avec qui ?",
            right = listOf("Avec qui viens-tu ?", "Avec qui est-ce que tu viens ?", "Avec qui tu viens ?"),
            wrong = listOf("Qui viens-tu avec ?", "Qui est-ce que tu viens avec ?", "Qui tu viens avec ?", "Tu avec qui viens ?", "Viens-tu avec qui ?", "Est-ce que tu viens avec qui ?", "Avec qui est-ce qui tu viens ?"),
        )
        question(
            "Tu parles de quoi ?",
            right = listOf("De quoi parles-tu ?", "De quoi est-ce que tu parles ?", "De quoi tu parles ?"),
            wrong = listOf("Quoi parles-tu de ?", "Que parles-tu de ?", "Qu'est-ce que tu parles de ?", "Quoi est-ce que tu parles de ?", "De que parles-tu ?", "Parles-tu de quoi ?", "Est-ce que tu parles de quoi ?"),
        )
        question(
            "Depuis quand habites-tu ici ?",
            right = listOf("Tu habites ici depuis quand ?", "Tu habites depuis quand ici ?", "Depuis quand est-ce que tu habites ici ?", "Depuis quand tu habites ici ?"),
            wrong = listOf("Quand habites-tu ici depuis ?", "Quand est-ce que tu habites ici depuis ?", "Tu depuis quand habites ici ?"),
        )
        question(
            "Contre qui joues-tu ?",
            right = listOf("Tu joues contre qui ?", "Contre qui est-ce que tu joues ?"),
            wrong = listOf("Qui joues-tu contre ?"),
        )
        question(
            "C'est de la part de qui ?",
            right = listOf("De la part de qui est-ce ?"),
            wrong = listOf("De qui est-ce de la part ?", "De qui c'est de la part ?", "Qui est-ce de la part de ?"),
        )
        question(
            "En quelle année êtes-vous né ?",
            right = listOf("Vous êtes né en quelle année ?", "En quelle année est-ce que vous êtes né ?"),
            wrong = listOf("Quelle année êtes-vous né en ?"),
        )
        question(
            "De quoi as-tu besoin ?",
            right = listOf("Tu as besoin de quoi ?"),
            wrong = listOf("Tu as de quoi besoin ?", "Qu'as-tu besoin de ?"),
        )
        question(
            "Jusqu'où tu veux aller ?",
            right = listOf("Tu veux aller jusqu'où ?", "Jusqu'où veux-tu aller ?"),
            wrong = listOf("Où veux-tu aller jusqu'à ?"),
        )
    }

    @Test
    fun whatStandsRightBeforeItsVerbOrAfterIt() {
        question(
            "Que fait Paul ?",
            right = listOf("Paul fait quoi ?", "Qu'est-ce que Paul fait ?", "Qu'est-ce que fait Paul ?"),
            wrong = listOf("Que Paul fait ?", "Que Paul fait-il ?", "Que fait-il Paul ?", "Fait Paul quoi ?", "Paul quoi fait ?"),
        )
        question(
            "Que fait ton père le week-end ?",
            right = listOf("Ton père fait quoi le week-end ?", "Qu'est-ce que ton père fait le week-end ?", "Qu'est-ce que fait ton père le week-end ?"),
            wrong = listOf("Que ton père fait-il le week-end ?", "Ton père quoi fait le week-end ?", "Que le week-end fait ton père ?"),
        )
        question(
            "Qu'est-ce que tu as fait hier ?",
            right = listOf("Qu'as-tu fait hier ?", "Tu as fait quoi hier ?"),
            wrong = listOf("Tu as quoi fait hier ?", "Que as-tu fait hier ?", "Qu'as fait-tu hier ?", "Que tu as fait hier ?", "Qu'as-tu hier fait ?", "Tu as fait hier quoi ?"),
        )
        question(
            "Que vont faire tes parents ?",
            right = listOf("Tes parents vont faire quoi ?", "Qu'est-ce que tes parents vont faire ?"),
            wrong = listOf("Que vont tes parents faire ?", "Tes parents vont quoi faire ?"),
        )
        question(
            "Qu'est-ce que Marie a acheté ?",
            right = listOf("Marie a acheté quoi ?", "Qu'a acheté Marie ?"),
            wrong = listOf("Qu'a Marie acheté ?", "Que Marie a-t-elle acheté ?"),
        )
        question(
            "Qu'est-ce qu'il y a ?",
            right = listOf("Qu'y a-t-il ?", "Il y a quoi ?"),
            wrong = listOf("Que y a-t-il ?", "Quoi il y a ?", "Qu'il y a ?"),
        )
        question(
            "Qu'est-ce que tu ferais si tu gagnais au loto ?",
            right = listOf("Que ferais-tu si tu gagnais au loto ?", "Tu ferais quoi si tu gagnais au loto ?"),
            wrong = listOf("Tu ferais si tu gagnais au loto quoi ?", "Que tu ferais si tu gagnais au loto ?", "Que ferais-tu si gagnais-tu au loto ?"),
        )
        question(
            "Qu'est-ce que c'est que ce truc ?",
            wrong = listOf("C'est quoi que ce truc ?"),
        )
        question(
            "Ça veut dire quoi, « bouchon » ?",
            right = listOf("Qu'est-ce que ça veut dire, « bouchon » ?", "Qu'est-ce que ça veut dire bouchon ?"),
            wrong = listOf("Que ça veut dire, « bouchon » ?"),
        )
    }

    /** « Qui aime Paul ? » and « Paul aime qui ? » ask two things. */
    @Test
    fun whoAsksForTheSubjectOrTheObject() {
        question(
            "Qui aime Paul ?",
            right = listOf("Qui est-ce qui aime Paul ?"),
            wrong = listOf("Paul aime qui ?", "Qui Paul aime ?", "Qui Paul aime-t-il ?", "Qui est-ce que Paul aime ?", "Aime qui Paul ?", "Qui est-ce qu'aime Paul ?"),
        )
        question(
            "Paul aime qui ?",
            right = listOf("Qui Paul aime-t-il ?", "Qui est-ce que Paul aime ?", "Qui Paul aime ?"),
            wrong = listOf("Qui aime Paul ?", "Qui est-ce qui aime Paul ?", "Qui aime-t-il Paul ?", "Paul qui aime ?"),
        )
        question(
            "Qui t'aime ?",
            right = listOf("Qui est-ce qui t'aime ?"),
            wrong = listOf("T'aime qui ?", "Qui est-ce que t'aime ?"),
        )
        question(
            "Qui vous a dit ça ?",
            right = listOf("Qui est-ce qui vous a dit ça ?"),
            wrong = listOf("Qui est-ce que vous a dit ça ?", "Vous a dit ça qui ?", "Vous a dit qui ça ?", "Qui a vous dit ça ?", "Qui a-vous dit ça ?"),
        )
        question(
            "Qui les connaît ?",
            right = listOf("Qui est-ce qui les connaît ?"),
            wrong = listOf("Les connaît qui ?", "Qui est-ce que les connaît ?"),
        )
        question(
            "Qui est ton prof ?",
            right = listOf("Ton prof est qui ?"),
            wrong = listOf("Qui ton prof est ?", "Qui est-il ton prof ?"),
        )
        question(
            "Tu invites qui samedi ?",
            right = listOf("Qui invites-tu samedi ?", "Qui est-ce que tu invites samedi ?", "Tu invites samedi qui ?"),
            wrong = listOf("Tu qui invites samedi ?"),
        )
        question(
            "Combien de personnes viennent ?",
            wrong = listOf("Viennent combien de personnes ?", "Combien de personnes est-ce que viennent ?", "Combien viennent de personnes ?", "Combien de personnes viennent-elles ?"),
        )
        question(
            "Quel train part ce soir ?",
            wrong = listOf("Part ce soir quel train ?", "Ce soir part quel train ?", "Quel train est-ce que part ce soir ?", "Quel part train ce soir ?"),
        )
        question(
            "Qui est ton prof ?",
            right = listOf("Ton prof est qui ?"),
            wrong = listOf("Qui est-ce qu'est ton prof ?"),
        )
    }

    /** « Combien » alone may leave it after the verb. */
    @Test
    fun howManyAndWhichKeepTheirNoun() {
        question(
            "Tu as combien d'enfants ?",
            right = listOf("Combien d'enfants as-tu ?", "Combien d'enfants est-ce que tu as ?", "Combien d'enfants tu as ?", "Combien as-tu d'enfants ?", "Combien est-ce que tu as d'enfants ?", "Combien tu as d'enfants ?"),
            wrong = listOf("Tu as d'enfants combien ?", "Combien tu d'enfants as ?", "Tu combien d'enfants as ?", "D'enfants combien as-tu ?", "D'enfants tu as combien ?", "As-tu combien d'enfants ?"),
        )
        question(
            "Il y a combien de chaises ?",
            right = listOf("Combien de chaises y a-t-il ?", "Combien y a-t-il de chaises ?", "Combien de chaises il y a ?", "Combien est-ce qu'il y a de chaises ?", "Combien de chaises est-ce qu'il y a ?"),
            wrong = listOf("Combien il y a-t-il de chaises ?"),
        )
        question(
            "Quel type de musique tu aimes ?",
            right = listOf("Tu aimes quel type de musique ?", "Quel type de musique aimes-tu ?", "Quel type de musique est-ce que tu aimes ?"),
            wrong = listOf("Quel type tu aimes de musique ?", "Tu aimes de musique quel type ?"),
        )
        question(
            "Lequel des deux tu préfères ?",
            right = listOf("Tu préfères lequel des deux ?", "Lequel des deux préfères-tu ?"),
            wrong = listOf("Lequel tu des deux préfères ?"),
        )
        question(
            "Quel âge a ton frère ?",
            right = listOf("Ton frère a quel âge ?", "Quel âge ton frère a-t-il ?", "Quel âge est-ce que ton frère a ?"),
            wrong = listOf("Ton frère quel âge a ?", "A ton frère quel âge ?"),
        )
        question(
            "Combien de fois par semaine tu cours ?",
            right = listOf("Tu cours combien de fois par semaine ?", "Combien de fois par semaine cours-tu ?"),
            wrong = listOf("Combien de fois tu par semaine cours ?"),
        )
    }

    @Test
    fun aParticipleAgreesWithANounBeforeIt() {
        question(
            "Quelle robe as-tu choisie ?",
            right = listOf("Tu as choisi quelle robe ?", "Quelle robe est-ce que tu as choisie ?", "Quelle robe tu as choisie ?"),
            wrong = listOf("Tu as choisie quelle robe ?", "Quelle robe tu as choisi ?", "Quelle robe est-ce que tu as choisi ?", "Quelle as-tu choisie robe ?", "Tu as quelle robe choisie ?"),
        )
        question(
            "Tu as acheté quelles chaussures ?",
            right = listOf("Quelles chaussures as-tu achetées ?"),
            wrong = listOf("Quelles chaussures as-tu acheté ?"),
        )
        question(
            "Quels livres as-tu pris ?",
            right = listOf("Tu as pris quels livres ?", "Quels livres est-ce que tu as pris ?"),
        )
        question(
            "Combien de livres as-tu lus ?",
            right = listOf("Tu as lu combien de livres ?", "Combien de livres est-ce que tu as lus ?", "Combien as-tu lu de livres ?"),
            wrong = listOf("Tu as lus combien de livres ?", "Combien as-tu lus de livres ?"),
        )
    }

    @Test
    fun aQuestionInsideASentenceKeepsItsOrder() {
        question(
            "Tu sais où il habite ?",
            right = listOf("Sais-tu où il habite ?", "Est-ce que tu sais où il habite ?"),
            wrong = listOf("Sais-tu où habite-t-il ?", "Tu sais où habite-t-il ?", "Où tu sais il habite ?", "Où sais-tu il habite ?", "Où est-ce que tu sais il habite ?", "Est-ce que où tu sais il habite ?"),
        )
        question(
            "Tu peux me dire où ?",
            right = listOf("Peux-tu me dire où ?"),
            wrong = listOf("Où peux-tu me dire ?"),
        )
        question(
            "Tu comprends pourquoi il part ?",
            right = listOf("Comprends-tu pourquoi il part ?", "Est-ce que tu comprends pourquoi il part ?"),
            wrong = listOf("Pourquoi comprends-tu il part ?"),
        )
        question(
            "Ta mère sait où tu es ?",
            right = listOf("Ta mère sait-elle où tu es ?", "Est-ce que ta mère sait où tu es ?"),
            wrong = listOf("Ta mère sait où es-tu ?"),
        )
        question(
            "C'est le livre que tu m'as conseillé ?",
            right = listOf("Est-ce le livre que tu m'as conseillé ?", "Est-ce que c'est le livre que tu m'as conseillé ?"),
            wrong = listOf("C'est le livre que m'as-tu conseillé ?"),
        )
        question(
            "C'est la ville où tu es né ?",
            right = listOf("Est-ce la ville où tu es né ?", "Est-ce que c'est la ville où tu es né ?"),
            wrong = listOf("Où est-ce la ville tu es né ?"),
        )
        question(
            "C'est l'ami avec qui tu travailles ?",
            right = listOf("Est-ce l'ami avec qui tu travailles ?", "Est-ce que c'est l'ami avec qui tu travailles ?"),
        )
        question(
            "Tu vas le dire à qui ?",
            right = listOf("À qui vas-tu le dire ?", "À qui est-ce que tu vas le dire ?"),
            wrong = listOf("Qui vas-tu le dire à ?"),
        )
        question(
            "Tu as déjà mangé dans le restaurant où travaille Paul ?",
            right = listOf("As-tu déjà mangé dans le restaurant où travaille Paul ?"),
            wrong = listOf("Où as-tu déjà mangé dans le restaurant travaille Paul ?"),
        )
    }

    @Test
    fun aTagOrACallHasOneOrder() {
        question(
            "C'est beau, n'est-ce pas ?",
            wrong = listOf("C'est beau, ce n'est pas ?", "Est-ce beau, n'est-ce pas ?"),
        )
        question(
            "Je suis prêt, et toi ?",
            wrong = listOf("Je suis prêt, est-ce que et toi ?", "Je suis prêt, et est-ce que toi ?"),
        )
        question(
            "Sans blague ?",
            wrong = listOf("Est-ce que sans blague ?", "Blague sans ?"),
        )
        question(
            "Quoi de neuf ?",
            wrong = listOf("De neuf quoi ?", "Est-ce que quoi de neuf ?"),
        )
        question(
            "Faque on y va ?",
            right = listOf("Faque est-ce qu'on y va ?"),
            wrong = listOf("Est-ce que faque on y va ?"),
        )
    }

    @Test
    fun spokenFormsOnACardAreReadInFull() {
        question(
            "T'as vu le match hier ?",
            right = listOf("Tu as vu le match hier ?", "As-tu vu le match hier ?", "Est-ce que tu as vu le match hier ?"),
            wrong = listOf("Est-ce que as vu le match hier ?"),
        )
        question(
            "Où t'habites ?",
            right = listOf("Où tu habites ?", "Où habites-tu ?", "Tu habites où ?"),
        )
        question(
            "C'est-tu loin d'ici ?",
            right = listOf("C'est loin d'ici ?", "Est-ce loin d'ici ?", "Est-ce que c'est loin d'ici ?"),
            wrong = listOf("Est-ce que c'est-tu loin d'ici ?"),
        )
        question(
            "Le train part-tu ?",
            right = listOf("Le train part-il ?", "Est-ce que le train part ?"),
        )
        question(
            "C'est loin d'ici ?",
            wrong = listOf("C'est-tu loin d'ici ?"),
        )
        question(
            "Où t'habites ?",
            right = listOf("T'habites où ?", "Où est-ce que t'habites ?"),
            wrong = listOf("T'habites-tu où ?"),
        )
        question(
            "Où tu habites ?",
            wrong = listOf("T'habites où ?"),
        )
        question(
            "Pourquoi t'es là ?",
            right = listOf("T'es là pourquoi ?", "Tu es là pourquoi ?"),
            wrong = listOf("T'es pourquoi là ?"),
        )
    }

    @Test
    fun aMissingAccentIsASlipAndNoOtherOrder() {
        assertEquals(Verdict.CorrectWithAccentSlip, verdict("Combien ça coûte ?", "Combien est-ce que ca coute ?"))
        assertEquals(Verdict.CorrectWithAccentSlip, verdict("Où êtes-vous ?", "Vous etes où ?"))
        assertEquals(Verdict.Wrong, verdict("Où êtes-vous ?", "Vous êtes ou ?"))
        assertEquals(Verdict.Wrong, verdict("À quelle heure a-t-il mangé ?", "a quelle heure est-ce qu'il a mangé ?"))
        // A capital often goes without its accent, and then it isn't the verb.
        assertEquals(Verdict.CorrectWithAccentSlip, verdict("À quelle heure a-t-il mangé ?", "A quelle heure est-ce qu'il a mangé ?"))
        assertEquals(Verdict.Close, verdict("Tu fais quoi ?", "Que est-ce que tu fais ?"))
    }

    /** An iPhone keeps the text of a group it tried and gave up, so « as-tu » once seemed to have the « -t- » of « a-t-il ». */
    @Test
    fun onlySomeVerbsTakeAT() {
        question("Tu as faim ?", right = listOf("As-tu faim ?"), wrong = listOf("As-t-tu faim ?", "A-t-tu faim ?"))
        question("Elle a faim ?", right = listOf("A-t-elle faim ?"), wrong = listOf("A-elle faim ?", "-t-elle faim ?"))
        question("Il part demain ?", right = listOf("Part-il demain ?"), wrong = listOf("Part-t-il demain ?"))
    }

    /** « Bouchon » follows a comma and a guillemet, and an iPhone passed over the second. */
    @Test
    fun aGuillemetEndsNoClause() {
        question("Ça veut dire quoi, « bouchon » ?", right = listOf("Qu'est-ce que ça veut dire, « bouchon » ?", "Qu'est-ce que ça veut dire bouchon ?"))
    }

    /** Nothing limits what a learner writes on a card. A pattern that goes one call deeper for each mark can end the app on an iPhone after about a thousand. */
    @Test
    fun aRowOfMarksEndsAQuestion() {
        question("Tu viens ?" + " 😀 !".repeat(400), right = listOf("Viens-tu ?"), wrong = listOf("Tu viens-tu ?"))
    }

    @Test
    fun aPastedPageIsNoQuestion() {
        assertEquals(Verdict.Wrong, verdict("Où vas-tu ?", "où vas tu ".repeat(20_000)))
    }
}
