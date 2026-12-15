package com.dynamicisland.ui

import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.Kind
import com.dynamicisland.overlay.Geometry
import com.dynamicisland.settings.IslandSettings
import kotlin.math.min

/** Shared by the overlay window (to size it) and the Compose UI (to draw it), so both always agree. */
object IslandMetrics {
    fun sideWidthDp(s: IslandSettings) = 40f * s.sizeScale

    fun compactHeightDp(g: Geometry) = g.holeHeightDp + g.padTopDp + 4f

    fun compactWidthDp(g: Geometry, s: IslandSettings) = g.holeWidthDp + 10f + 2f * sideWidthDp(s)

    fun expandedWidthDp(g: Geometry, s: IslandSettings): Float =
        min(g.screenWidthDp - 24f, 380f * s.sizeScale).coerceAtLeast(compactWidthDp(g, s) + 40f)

    fun expandedHeightDp(a: IslandActivity, extras: Boolean): Float {
        var h = when (a.kind) {
            Kind.MEDIA -> 172f
            Kind.CALL_INCOMING -> 134f
            Kind.CALL -> if (a.actions.isEmpty()) 84f else 128f
            Kind.MESSAGE, Kind.NAVIGATION -> 104f
            Kind.PROGRESS, Kind.TIMER, Kind.LIVE -> 100f
            Kind.SYSTEM -> if (a.progress != null) 96f else 80f
        }
        if (a.actions.isNotEmpty() && a.kind != Kind.CALL && a.kind != Kind.CALL_INCOMING && a.kind != Kind.MEDIA) h += 46f
        if (extras) h += 40f
        return h
    }
}
