package com.dynamicisland.core

import android.app.PendingIntent
import android.graphics.Bitmap
import android.os.SystemClock

/** What kind of live activity is shown. [basePriority] decides which one wins the island. */
enum class Kind(val basePriority: Int) {
    CALL_INCOMING(100), CALL(80), TIMER(70), SYSTEM(65), MESSAGE(60),
    PROGRESS(50), NAVIGATION(45), LIVE(40), MEDIA(30)
}

class IslandAction(val label: String, val intent: PendingIntent)

class MediaTransport(
    val play: () -> Unit,
    val pause: () -> Unit,
    val next: () -> Unit,
    val previous: () -> Unit,
    val seekTo: (Long) -> Unit
)

/**
 * One item on the island. Held in memory only; never persisted (privacy requirement).
 * [expireAtMs] uses [SystemClock.uptimeMillis]; null means "until the source removes it".
 */
data class IslandActivity(
    val id: String,
    val kind: Kind,
    val title: String,
    val subtitle: String = "",
    val appName: String = "",
    val packageName: String = "",
    val glyph: String? = null,
    val icon: Bitmap? = null,
    val appIcon: Bitmap? = null,
    val progress: Float? = null,
    val indeterminate: Boolean = false,
    val trailingText: String? = null,
    val showChrono: Boolean = false,
    val chronoBase: Long = 0L,
    val chronoCountDown: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val positionUpdatedAt: Long = 0L,
    val transport: MediaTransport? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList(),
    val priority: Int = kind.basePriority,
    val expireAtMs: Long? = null,
    val updatedAt: Long = SystemClock.uptimeMillis()
)
