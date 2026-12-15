package com.dynamicisland.animation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.dynamicisland.battery.Policy
import com.dynamicisland.settings.AnimStyle
import com.dynamicisland.settings.IslandSettings

/** Animation Engine: spring specs for morphing; collapses to snap() when the policy forbids animation. */
object AnimationEngine {
    fun <T> morph(s: IslandSettings, p: Policy): FiniteAnimationSpec<T> {
        if (!p.animations) return snap()
        val (damping, stiffness) = when (s.animStyle) {
            AnimStyle.BOUNCY -> 0.62f to 420f
            AnimStyle.SMOOTH -> 0.90f to 320f
            AnimStyle.SNAPPY -> 1.00f to 800f
        }
        return spring(dampingRatio = damping, stiffness = stiffness * s.animSpeed.coerceIn(0.5f, 2f))
    }

    fun fade(s: IslandSettings, p: Policy): FiniteAnimationSpec<Float> {
        if (!p.animations) return snap()
        val ms = (170f / s.animSpeed.coerceIn(0.5f, 2f)).toInt().coerceAtLeast(60)
        return tween(ms, easing = FastOutSlowInEasing)
    }

    /** How long the overlay window is kept after the last activity ends so the exit animation can play. */
    fun exitDelayMs(s: IslandSettings, p: Policy): Long =
        if (!p.animations) 0L else (450f / s.animSpeed.coerceIn(0.5f, 2f)).toLong()
}
