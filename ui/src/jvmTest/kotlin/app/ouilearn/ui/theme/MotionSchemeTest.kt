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

package app.ouilearn.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class MotionSchemeTest {
    private val expressive = MotionScheme.expressive()

    private fun MotionScheme.all(): List<FiniteAnimationSpec<Float>> = listOf(
        defaultSpatialSpec(), fastSpatialSpec(), slowSpatialSpec(),
        defaultEffectsSpec(), fastEffectsSpec(), slowEffectsSpec(),
    )

    @Test
    fun animationsOffSnapsEverySpec() {
        for (speed in listOf(0.5f, 1f, 2f)) {
            ouiLearnMotionScheme(animations = false, speed = speed).all().forEach { assertIs<SnapSpec<*>>(it) }
        }
    }

    @Test
    fun normalSpeedKeepsMaterialsSprings() {
        assertSame(expressive, ouiLearnMotionScheme(animations = true, speed = 1f, base = expressive))
    }

    @Test
    fun speedScalesStiffnessLikeAnimSpring() {
        // Twice as slow divides stiffness by four, which doubles a spring's settling time.
        for (speed in listOf(0.5f, 1.5f, 2f)) {
            val scaled = ouiLearnMotionScheme(animations = true, speed = speed, base = expressive).all()
            expressive.all().zip(scaled).forEach { (base, spec) ->
                base as SpringSpec<Float>
                spec as SpringSpec<Float>
                assertEquals(base.stiffness / (speed * speed), spec.stiffness, 0.001f)
                assertEquals(base.dampingRatio, spec.dampingRatio)
                assertEquals(base.visibilityThreshold, spec.visibilityThreshold)
            }
        }
    }

    @Test
    fun aVerySmallSpeedIsClampedAsInAnimSpring() {
        val spec = spring<Float>(stiffness = 400f).slowedBy(0f) as SpringSpec<Float>
        assertEquals(400f / (0.1f * 0.1f), spec.stiffness, 0.01f)
    }

    @Test
    fun tweensScaleTheirDurationAndDelay() {
        val spec = tween<Float>(durationMillis = 300, delayMillis = 40).slowedBy(1.5f) as TweenSpec<Float>
        assertEquals(450, spec.durationMillis)
        assertEquals(60, spec.delay)
    }

    @Test
    fun screenSpringsNeverOvershoot() {
        // A page that slides past the edge shows a gap, so screen-level movement is critically damped.
        for (speed in listOf(0.5f, 1f, 2f)) {
            val spec = screenSpring<Float>(speed)
            assertEquals(1f, spec.dampingRatio)
            assertEquals(expressive.defaultSpatialSpec<Float>().let { (it as SpringSpec<*>).stiffness } / (speed * speed), spec.stiffness, 0.01f)
        }
    }

    @Test
    fun effectsSpringsMatchMaterialsAtNormalSpeed() {
        // Tabs and setup steps fade on these outside a composition, so they must stay Material's own.
        val default = expressive.defaultEffectsSpec<Float>() as SpringSpec<Float>
        val fast = expressive.fastEffectsSpec<Float>() as SpringSpec<Float>
        assertEquals(default.stiffness, effectsSpring<Float>(1f).stiffness, 0.01f)
        assertEquals(default.dampingRatio, effectsSpring<Float>(1f).dampingRatio)
        assertEquals(fast.stiffness, effectsSpring<Float>(1f, fast = true).stiffness, 0.01f)
        assertEquals(fast.dampingRatio, effectsSpring<Float>(1f, fast = true).dampingRatio)
    }

    @Test
    fun effectsSpringsFollowTheAnimationSpeed() {
        for (speed in listOf(0.5f, 2f)) {
            assertEquals(effectsSpring<Float>(1f).stiffness / (speed * speed), effectsSpring<Float>(speed).stiffness, 0.01f)
        }
    }
}
