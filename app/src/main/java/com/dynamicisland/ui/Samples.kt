package com.dynamicisland.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.dynamicisland.core.IslandAction
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.Kind
import com.dynamicisland.core.MediaTransport

enum class SampleKind(val label: String) {
    MEDIA("Music"), CALL("Call"), INCOMING("Incoming"), MESSAGE("Message"), TIMER("Timer"), CHARGING("Charging")
}

/** Used ONLY by the settings-screen live preview. Never posted to the real island. */
object Samples {
    fun build(ctx: Context, kind: SampleKind): IslandActivity {
        val noop = PendingIntent.getBroadcast(
            ctx, 0, Intent("com.dynamicisland.NOOP").setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE
        )
        val nowE = SystemClock.elapsedRealtime()
        val nowW = System.currentTimeMillis()
        return when (kind) {
            SampleKind.MEDIA -> IslandActivity(
                id = "preview:media", kind = Kind.MEDIA, title = "Midnight City", subtitle = "M83",
                isPlaying = true, positionMs = 64_000, durationMs = 243_000, positionUpdatedAt = nowE,
                transport = MediaTransport({}, {}, {}, {}, {})
            )
            SampleKind.CALL -> IslandActivity(
                id = "preview:call", kind = Kind.CALL, title = "Sara", subtitle = "Ongoing call",
                showChrono = true, chronoBase = nowW - 125_000,
                actions = listOf(IslandAction("Hang up", noop))
            )
            SampleKind.INCOMING -> IslandActivity(
                id = "preview:in", kind = Kind.CALL_INCOMING, title = "Menna", subtitle = "Incoming call",
                actions = listOf(IslandAction("Decline", noop), IslandAction("Answer", noop))
            )
            SampleKind.MESSAGE -> IslandActivity(
                id = "preview:msg", kind = Kind.MESSAGE, title = "Layla", appName = "Messages",
                subtitle = "Are we still meeting at 6? I can book the table if you want."
            )
            SampleKind.TIMER -> IslandActivity(
                id = "preview:timer", kind = Kind.TIMER, title = "Timer", glyph = "⏱",
                showChrono = true, chronoCountDown = true, chronoBase = nowW + 272_000
            )
            SampleKind.CHARGING -> IslandActivity(
                id = "preview:chg", kind = Kind.SYSTEM, title = "Charging", subtitle = "Fast charging",
                glyph = "⚡", progress = 0.63f, trailingText = "63%"
            )
        }
    }
}
