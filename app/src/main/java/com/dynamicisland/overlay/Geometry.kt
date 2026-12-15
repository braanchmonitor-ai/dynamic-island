package com.dynamicisland.overlay

import android.content.Context
import android.view.WindowManager
import kotlin.math.min

/** Camera (display cutout) geometry in pixels, read at runtime. Nothing is hard-coded per device. */
data class Geometry(
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val holeCenterXPx: Float,
    val holeTopPx: Float,
    val holeWidthPx: Float,
    val holeHeightPx: Float,
    val density: Float,
    val isLandscape: Boolean
) {
    val holeWidthDp get() = holeWidthPx / density
    val holeHeightDp get() = holeHeightPx / density
    val holeTopDp get() = holeTopPx / density
    val screenWidthDp get() = screenWidthPx / density
    /** Black margin above the camera hole (shrinks when the hole touches the top edge). */
    val padTopDp get() = min(4f, holeTopDp)
}

object CutoutGeometry {
    /** Used when the display reports no cutout (or in landscape): a small virtual hole at top centre. */
    private const val FALLBACK_HOLE_DP = 12f
    private const val FALLBACK_TOP_DP = 12f

    fun read(ctx: Context, wm: WindowManager): Geometry {
        val d = ctx.resources.displayMetrics.density
        val metrics = wm.currentWindowMetrics
        val w = metrics.bounds.width()
        val h = metrics.bounds.height()
        val landscape = w > h

        val cutout = metrics.windowInsets.displayCutout
            ?: runCatching { ctx.display?.cutout }.getOrNull()
        val rect = cutout?.boundingRects
            ?.filter { it.width() > 0 && it.top < h / 4 }
            ?.minByOrNull { it.top }

        return if (rect != null && !landscape) {
            Geometry(w, h, rect.exactCenterX(), rect.top.toFloat(), rect.width().toFloat(), rect.height().toFloat(), d, false)
        } else {
            Geometry(w, h, w / 2f, FALLBACK_TOP_DP * d, FALLBACK_HOLE_DP * d, FALLBACK_HOLE_DP * d, d, landscape)
        }
    }
}
