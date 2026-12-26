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
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * The app's three sounds, from the WAV files Android and the desktop play, copied into the app's
 * bundle. They follow the ring switch and mix with other audio, as sounds that answer a tap should.
 */
class IosSounds : Sounds {
    // Read and changed on the main thread only.
    private var players = emptyMap<Sound, AVAudioPlayer>()

    /** Loads the sounds ahead of their first use, off the main thread, so the first right answer isn't late. */
    fun prepare() {
        val loaded = Sound.entries.mapNotNull { sound -> load(sound)?.let { sound to it } }.toMap()
        loaded.values.forEach { it.prepareToPlay() }
        // One already playing stays the one that is asked for.
        dispatch_async(dispatch_get_main_queue()) { players = loaded + players }
    }

    override fun play(sound: Sound, settings: Settings) {
        if (!settings.soundEffects) return
        start(sound, sound.volume * settings.soundVolume)
    }

    override fun preview(volume: Float) = start(Sound.Correct, Sound.Correct.volume * volume)

    private fun start(sound: Sound, volume: Float) {
        val player = players[sound] ?: load(sound)?.also { players += sound to it } ?: return
        player.stop()
        player.currentTime = 0.0
        player.volume = volume.coerceIn(0f, 1f)
        player.play()
    }

    private fun load(sound: Sound): AVAudioPlayer? {
        val name = when (sound) {
            Sound.Correct -> "sound_correct"
            Sound.Done -> "sound_done"
            Sound.Goal -> "sound_goal"
        }
        return NSBundle.mainBundle.URLForResource(name, "wav")?.let { AVAudioPlayer(contentsOfURL = it, error = null) }
    }
}
