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

import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters

/**
 * What a learner types to find a setting, such as « font size », « mute », or « langue ». A setting
 * matches when each word typed is in its texts, or when [NAMES] leads from that word to something
 * they say. The names are in English and French at once, for someone who reads the app in one and thinks
 * in the other.
 */
class SettingsSearch(query: String) {
    /** For each word typed, all that may stand for it. */
    private val typed: List<List<String>> = words(query).let { words ->
        words.filter { it !in SMALL }.ifEmpty { words }.map { word ->
            val single = if (word.length > MIN_PLURAL) word.removeSuffix("s") else word
            listOf(single) + NAMES[word].orEmpty().ifEmpty { NAMES[single].orEmpty() }.map { " $it" }
        }
    }

    fun matches(texts: List<String>): Boolean {
        val said = told(texts)
        return typed.all { any -> any.any { it in said } }
    }

    companion object {
        private const val MIN_PLURAL = 4
        private val NOT_A_WORD = Regex("[\\s',.;:!?()“”«»…]+")

        private fun words(text: String): List<String> = foldAccents(plainCharacters(text).lowercase()).split(NOT_A_WORD).filter { it.isNotEmpty() }

        /** All the words of [texts], each with a space before it. */
        private fun told(texts: List<String>): String = " " + words(texts.joinToString(" ")).joinToString(" ")

        /** Whether a word or words of [texts] start with [name]. */
        internal fun says(texts: List<String>, name: String): Boolean = " $name" in told(texts)

        /** Words that say nothing of which setting is meant: « turn off the sounds », « changer la langue ». */
        private val SMALL = words("a an and the my i do to of in for how is it on off turn set change make enable disable mode app le la les l un une des de du d et mon ma mes comment pour sur changer mettre activer desactiver").toSet()

        /** What is typed, then what the settings say for it, in English and in French. */
        internal val NAMES: Map<String, List<String>> = """
            notification notif alarm alert alarme alerte remind reminder rappel = reminder, rappel quotidien, heure du rappel, rappels
            language langue langage lang = language, langue
            translate translation traduire traduction = english under, anglais sous
            font typeface letter police caractere lettre = font, text size, police, taille du texte, app size, taille de l application
            size bigger larger smaller big large small zoom scale taille grand petit gros agrandir grossir = text size, taille du texte, app size, taille de l application
            dark night black sombre nuit noir = dark, black, sombre, noir
            light bright clair lumineux = light, clair
            appearance apparence = appearance, apparence
            colour color palette couleur = colour, color, couleur
            sound noise mute silent silence quiet volume loud son bruit muet couper = sound, sons, effets sonores
            voice speech speak speaker tts audio pronunciation read aloud voix parler lire prononciation = voice, aloud, voix, audio
            speed fast faster slow slower vitesse vite rapide lent = speed, vitesse
            vibration vibrate haptic buzz vibrer = vibration
            animation motion movement transition mouvement = animation
            confetti celebration fete = confetti
            keyboard shortcut key clavier raccourci touche = keyboard, clavier
            swipe gesture slide glisser balayer geste = swip, gesture, geste
            backup save sync synchronise synchronize synchronisation cloud account transfer sauvegarder sauvegarde compte transferer = backup, back up, sauvegarde
            restore import recover restaurer importer recuperer = restore, restaurer
            export exporter = export
            delete erase clear remove reset restart supprimer effacer reinitialiser recommencer = reset, reinitialiser
            tutorial tour guide help intro tutoriel visite aide = take the tour, visite guidee
            swear vulgar rude crude offensive adult sexual vulgaire grossier insulte = explicit
            level difficulty difficult hard easy niveau difficulte difficile facile = level, niveau
            goal objective objectif but = goal, objectif
            target cible = memory target, daily goal, taux de rappel, objectif quotidien
            limit maximum max limite = per day, par jour
            gender masculine feminine genre masculin feminin = gender, genre
            bug bogue problem issue feedback contact email courriel error probleme erreur = report a bug, signaler un bug, signaler un bogue
            avis = report a bug, signaler un bug, signaler un bogue, rate ouilearn, noter ouilearn
            rate rating star play store noter evaluer evaluation etoile = rate ouilearn, noter ouilearn
            share send partager envoyer recommend friend link recommander conseiller ami lien = share ouilearn, partager ouilearn
            version licence license privacy credit about confidentialite propos = about ouilearn, a propos de ouilearn
            icon logo icone = icon, icone
            foldable hinge flip flex pliable plier charniere = the fold when, pliure
            awake sleep lock standby veille verrouiller = screen on, ecran allume
            accessibility eyes accessibilite yeux = contrast, text size, contraste, taille du texte, app size, taille de l application
            order shuffle random ordre melanger hasard aleatoire = order, ordre
            typing write writing taper ecrire = type the answer, taper la reponse
            fsrs algorithm retention forget algorithme oublier = memory target, taux de rappel
            region country quebec canada canadian quebecois pays = your french, region, votre francais
        """.trimIndent().lines().flatMap { line ->
            val (names, says) = line.split(" = ")
            names.split(' ').map { it to says.split(", ") }
        }.toMap()
    }
}
