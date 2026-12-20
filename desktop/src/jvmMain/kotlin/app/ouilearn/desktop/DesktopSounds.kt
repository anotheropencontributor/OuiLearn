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

package app.ouilearn.desktop

import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlin.math.log10
import kotlin.math.max

/**
 * The app's three short sounds on the desktop, the same WAV files as on Android, played with Java
 * Sound at the learner's volume. A computer without a sound device simply plays nothing.
 */
class DesktopSounds : Sounds {
    private val files = mutableMapOf<Sound, ByteArray?>()

    override fun play(sound: Sound, settings: Settings) {
        if (!settings.soundEffects) return
        start(sound, sound.volume * settings.soundVolume)
    }

    override fun preview(volume: Float) = start(Sound.Correct, Sound.Correct.volume * volume)

    private fun start(sound: Sound, volume: Float) {
        val bytes = bytes(sound) ?: return
        try {
            val clip = AudioSystem.getClip()
            clip.open(AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes)))
            (clip.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.let { gain ->
                gain.value = decibels(volume).coerceIn(gain.minimum, gain.maximum)
            }
            clip.addLineListener { if (it.type == LineEvent.Type.STOP) clip.close() }
            clip.start()
        } catch (_: Exception) {
            // No sound device, or one that can't play this format: the sound is left out.
        }
    }

    @Synchronized
    private fun bytes(sound: Sound): ByteArray? = files.getOrPut(sound) {
        DesktopSounds::class.java.getResourceAsStream("/${fileName(sound)}")?.use { it.readBytes() }
    }

    companion object {
        fun fileName(sound: Sound): String = when (sound) {
            Sound.Correct -> "sound_correct.wav"
            Sound.Done -> "sound_done.wav"
            Sound.Goal -> "sound_goal.wav"
        }

        /** A loudness from 0 to 1 as the gain Java Sound takes, in decibels. */
        fun decibels(volume: Float): Float = 20f * log10(max(volume.coerceIn(0f, 1f), 0.0001f))
    }
}
