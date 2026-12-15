package com.dynamicisland.battery

import com.dynamicisland.settings.IslandSettings
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Battery Optimization Engine: decides, from settings + the system's battery-saver state,
 * which optional work is allowed. Pure function, so it is unit-tested.
 *
 * Saver mode: no spring animations (snap), no 1 Hz media-progress ticking, no artwork decoding,
 * no indeterminate-progress animation.
 */
data class Policy(
    val saver: Boolean,
    val animations: Boolean,
    val tickMediaProgress: Boolean,
    val loadArtwork: Boolean
)

object PowerPolicy {
    /** Updated only by ACTION_POWER_SAVE_MODE_CHANGED (event-driven). */
    val systemSaver = MutableStateFlow(false)

    fun compute(s: IslandSettings, systemSaverOn: Boolean): Policy {
        val saver = s.batterySaver || (s.followSystemSaver && systemSaverOn)
        return Policy(saver = saver, animations = !saver, tickMediaProgress = !saver, loadArtwork = !saver)
    }

    fun current(s: IslandSettings): Policy = compute(s, systemSaver.value)
}
