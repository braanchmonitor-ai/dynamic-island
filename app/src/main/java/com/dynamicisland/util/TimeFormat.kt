package com.dynamicisland.util

import java.util.Locale

/** Pure helpers (unit-tested). */
object TimeFormat {
    fun clock(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%02d:%02d", m, sec)
    }

    /** Count-up: seconds since [base]. Count-down: seconds remaining until [base] (rounded up). */
    fun chronoSeconds(base: Long, countDown: Boolean, now: Long): Long =
        if (countDown) ((base - now + 999L) / 1000L).coerceAtLeast(0L)
        else ((now - base) / 1000L).coerceAtLeast(0L)

    fun mediaPosition(
        positionMs: Long, updatedAt: Long, speed: Float, playing: Boolean, durationMs: Long, nowElapsed: Long
    ): Long {
        val p = if (playing) positionMs + ((nowElapsed - updatedAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0L, durationMs) else p.coerceAtLeast(0L)
    }
}
