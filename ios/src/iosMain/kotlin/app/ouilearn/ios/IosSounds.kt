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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.ios

import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSBundle

/**
 * The app's three sounds, from the WAV files Android and the desktop play, copied into the app's
 * bundle. They follow the ring switch and mix with other audio, as sounds that answer a tap should.
 */
class IosSounds : Sounds {
    private val players = mutableMapOf<Sound, AVAudioPlayer?>()

    /** Loads the sounds ahead of their first use, so the first right answer isn't late. */
    fun prepare() {
        Sound.entries.forEach { player(it)?.prepareToPlay() }
    }

    override fun play(sound: Sound, settings: Settings) {
        if (!settings.soundEffects) return
        start(sound, sound.volume * settings.soundVolume)
    }

    override fun preview(volume: Float) = start(Sound.Correct, Sound.Correct.volume * volume)

    private fun start(sound: Sound, volume: Float) {
        val player = player(sound) ?: return
        player.stop()
        player.currentTime = 0.0
        player.volume = volume.coerceIn(0f, 1f)
        player.play()
    }

    private fun player(sound: Sound): AVAudioPlayer? = players.getOrPut(sound) {
        val name = when (sound) {
            Sound.Correct -> "sound_correct"
            Sound.Done -> "sound_done"
            Sound.Goal -> "sound_goal"
        }
        NSBundle.mainBundle.URLForResource(name, "wav")?.let { AVAudioPlayer(contentsOfURL = it, error = null) }
    }
}
