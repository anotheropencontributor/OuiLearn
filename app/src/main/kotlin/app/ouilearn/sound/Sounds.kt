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

package app.ouilearn.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import app.ouilearn.R
import app.ouilearn.data.Settings

/** The moments that get a sound, each with its loudness before the learner's own volume. */
enum class Sound(val res: Int, val volume: Float) {
    /** A right answer: two soft notes, a fifth apart. */
    Correct(R.raw.sound_correct, 0.8f),
    /** The end of a lesson or a round of practice. */
    Done(R.raw.sound_done, 0.8f),
    /** The daily goal, or a new best streak. */
    Goal(R.raw.sound_goal, 0.9f),
}

/**
 * Short, soft sounds for the moments that matter: a right answer, a finished lesson, the daily goal.
 * Made for OuiLearn by `tools/make_sounds.py` (CC0). They play only when the learner turned them on,
 * at the volume they chose, and never while the phone is on silent or vibrate.
 */
class Sounds(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private var pool: SoundPool? = null
    private var previewPool: SoundPool? = null
    private val ids = mutableMapOf<Sound, Int>()
    private val loaded = mutableSetOf<Int>()
    private var previewId: Int? = null
    private var previewLoaded = false
    private var previewWaiting: Pair<Float, Long>? = null

    /** A sound asked for before it had loaded: its sample, volume and when it was asked for. */
    private var waiting: Triple<Int, Float, Long>? = null

    @Synchronized
    fun play(sound: Sound, settings: Settings) {
        if (!settings.soundEffects) return
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val p = pool ?: prepare()
        val id = ids[sound] ?: return
        val volume = (sound.volume * settings.soundVolume).coerceIn(0f, 1f)
        // SoundPool loads in the background and quietly drops a sound played before it is ready,
        // which lost the first sound after the app started. That one now waits for its file.
        if (id in loaded) p.play(id, volume, volume, 1, 0, 1f) else waiting = Triple(id, volume, SystemClock.uptimeMillis())
    }

    /**
     * Explicit sound test from Settings: plays on the media stream (like voice playback) so the
     * learner can always hear the volume they picked even if their ringer is on vibrate.
     */
    @Synchronized
    fun preview(volume: Float) {
        val level = (Sound.Correct.volume * volume).coerceIn(0f, 1f)
        val p = previewPool ?: run {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attrs).build().also { created ->
                created.setOnLoadCompleteListener { loader, sample, status ->
                    onPreviewLoaded(loader, sample, status)
                }
                previewId = created.load(app, Sound.Correct.res, 1)
                previewPool = created
            }
        }
        val id = previewId ?: return
        if (previewLoaded) {
            p.play(id, level, level, 1, 0, 1f)
        } else {
            previewWaiting = level to SystemClock.uptimeMillis()
        }
    }

    /** Loads the sounds, ahead of time when they're on, so learners who keep them off pay nothing. */
    @Synchronized
    fun prepare(): SoundPool {
        pool?.let { return it }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val p = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attributes).build()
        p.setOnLoadCompleteListener { loader, sample, status -> onLoaded(loader, sample, status) }
        Sound.entries.forEach { ids[it] = p.load(app, it.res, 1) }
        pool = p
        return p
    }

    @Synchronized
    private fun onLoaded(loader: SoundPool, sample: Int, status: Int) {
        if (status != 0) return
        loaded += sample
        val (id, volume, askedAt) = waiting ?: return
        if (id != sample) return
        waiting = null
        // A sound that would arrive long after its moment is better left out.
        if (SystemClock.uptimeMillis() - askedAt < LATE_MS) loader.play(id, volume, volume, 1, 0, 1f)
    }

    @Synchronized
    private fun onPreviewLoaded(loader: SoundPool, sample: Int, status: Int) {
        if (status != 0 || sample != previewId) return
        previewLoaded = true
        val (volume, askedAt) = previewWaiting ?: return
        previewWaiting = null
        if (SystemClock.uptimeMillis() - askedAt < PREVIEW_LATE_MS) loader.play(sample, volume, volume, 1, 0, 1f)
    }

    private companion object {
        const val LATE_MS = 600L
        const val PREVIEW_LATE_MS = 2_000L
    }
}
