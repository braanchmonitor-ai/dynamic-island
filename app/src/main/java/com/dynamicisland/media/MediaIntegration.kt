package com.dynamicisland.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.dynamicisland.battery.PowerPolicy
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.IslandActivityManager
import com.dynamicisland.core.Kind
import com.dynamicisland.core.MediaTransport
import com.dynamicisland.notification.AppInfoCache
import com.dynamicisland.settings.SettingsStore
import com.dynamicisland.settings.allows

/**
 * Media Integration: MediaSession callbacks only (event-driven). Progress is NOT polled here:
 * position + timestamp + speed are stored, and the UI extrapolates at 1 Hz only while expanded and visible.
 */
class MediaIntegration(private val ctx: Context, private val listener: ComponentName) {
    private val msm = ctx.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val tracked = HashMap<String, Tracked>()
    private val pausedKeepMs = 30_000L

    private class Tracked(val controller: MediaController, val callback: MediaController.Callback) {
        var artKey: String? = null
        var art: Bitmap? = null
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> sync(list.orEmpty()) }

    fun start() {
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, listener, handler)
            sync(msm.getActiveSessions(listener))
        } catch (_: SecurityException) {
            // Notification access not granted (yet): nothing to do.
        }
    }

    fun stop() {
        try { msm.removeOnActiveSessionsChangedListener(sessionsListener) } catch (_: Exception) { }
        tracked.keys.toList().forEach { drop(it) }
    }

    /** Re-evaluate after a settings change. */
    fun refresh() = tracked.keys.toList().forEach { update(it) }

    private fun sync(list: List<MediaController>) {
        val keep = list.map { it.packageName }.toSet()
        tracked.keys.filter { it !in keep }.forEach { drop(it) }
        list.forEach { c ->
            val pkg = c.packageName
            val old = tracked[pkg]
            if (old == null || old.controller.sessionToken != c.sessionToken) {
                if (old != null) old.controller.unregisterCallback(old.callback)
                val cb = Cb(pkg)
                c.registerCallback(cb, handler)
                tracked[pkg] = Tracked(c, cb)
            }
            update(pkg)
        }
    }

    private fun drop(pkg: String) {
        tracked.remove(pkg)?.let { it.controller.unregisterCallback(it.callback) }
        IslandActivityManager.remove("m:$pkg")
    }

    private inner class Cb(private val pkg: String) : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = update(pkg)
        override fun onMetadataChanged(metadata: MediaMetadata?) = update(pkg)
        override fun onSessionDestroyed() = drop(pkg)
    }

    private fun update(pkg: String) {
        val t = tracked[pkg] ?: return
        val c = t.controller
        val id = "m:$pkg"
        val s = SettingsStore.state.value
        val st = c.playbackState
        val md = c.metadata
        if (!s.allows(Kind.MEDIA, pkg) || st == null || md == null ||
            st.state == PlaybackState.STATE_NONE || st.state == PlaybackState.STATE_STOPPED
        ) {
            IslandActivityManager.remove(id); return
        }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) { IslandActivityManager.remove(id); return }
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty()

        // Artwork: decoded/scaled once per track, skipped entirely in battery-saver mode.
        var art: Bitmap? = null
        if (PowerPolicy.current(s).loadArtwork) {
            val key = "$title|$artist|${md.getLong(MediaMetadata.METADATA_KEY_DURATION)}"
            if (t.artKey != key) {
                val src = md.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                t.art = src?.let { scaleDown(it, 192) }
                t.artKey = key
            }
            art = t.art
        } else {
            t.art = null; t.artKey = null
        }

        val playing = st.state == PlaybackState.STATE_PLAYING || st.state == PlaybackState.STATE_BUFFERING
        val transport = c.transportControls
        IslandActivityManager.post(
            IslandActivity(
                id = id,
                kind = Kind.MEDIA,
                title = title,
                subtitle = artist,
                appName = AppInfoCache.label(ctx, pkg),
                packageName = pkg,
                icon = art,
                appIcon = AppInfoCache.icon(ctx, pkg),
                isPlaying = playing,
                positionMs = st.position,
                durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L),
                speed = if (st.playbackSpeed > 0f) st.playbackSpeed else 1f,
                positionUpdatedAt = if (st.lastPositionUpdateTime > 0) st.lastPositionUpdateTime else SystemClock.elapsedRealtime(),
                transport = MediaTransport(
                    play = { transport.play() },
                    pause = { transport.pause() },
                    next = { transport.skipToNext() },
                    previous = { transport.skipToPrevious() },
                    seekTo = { transport.seekTo(it) }
                ),
                contentIntent = c.sessionActivity,
                priority = Kind.MEDIA.basePriority + if (playing) 1 else 0,
                expireAtMs = if (playing) null else SystemClock.uptimeMillis() + pausedKeepMs
            )
        )
    }

    private fun scaleDown(b: Bitmap, max: Int): Bitmap {
        val m = maxOf(b.width, b.height)
        if (m <= max) return b
        val f = max.toFloat() / m
        return Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true)
    }
}
