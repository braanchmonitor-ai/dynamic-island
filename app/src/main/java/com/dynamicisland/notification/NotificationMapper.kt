package com.dynamicisland.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import com.dynamicisland.core.IslandAction
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.Kind
import com.dynamicisland.settings.IslandSettings
import com.dynamicisland.settings.allows

/**
 * Notification Integration: turns a StatusBarNotification into an island activity (or null = ignore).
 * Only public Notification fields are read. Nothing here is stored beyond the in-memory activity.
 */
object NotificationMapper {
    private const val EXTRA_PROMOTED = "android.requestPromotedOngoing"   // Android 16 "Live Updates"
    private const val EXTRA_CRITICAL = "android.shortCriticalText"
    private const val EXTRA_CALL_TYPE = "android.callType"                // 1 = incoming, 2 = ongoing
    private val CLOCK_PACKAGES = setOf(
        "com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock"
    )

    fun map(
        ctx: Context, sbn: StatusBarNotification, importance: Int, s: IslandSettings, alertAgain: Boolean
    ): IslandActivity? {
        val n = sbn.notification ?: return null
        val pkg = sbn.packageName
        if (pkg == ctx.packageName || pkg in s.blockedPackages) return null
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val ex = n.extras ?: return null

        val cat = n.category
        val ongoing = n.flags and Notification.FLAG_ONGOING_EVENT != 0
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX)
        val cur = ex.getInt(Notification.EXTRA_PROGRESS)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        val hasProgress = max > 0 || indeterminate
        val chrono = ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val countDown = ex.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        val promoted = ex.getBoolean(EXTRA_PROMOTED)
        val callType = ex.getInt(EXTRA_CALL_TYPE, 0)

        val kind: Kind = when {
            cat == Notification.CATEGORY_TRANSPORT -> return null          // media is handled by MediaSessions
            cat == Notification.CATEGORY_CALL ->
                if (callType == 1 || (callType == 0 && !chrono && n.fullScreenIntent != null)) Kind.CALL_INCOMING else Kind.CALL
            cat == Notification.CATEGORY_NAVIGATION -> Kind.NAVIGATION
            pkg in CLOCK_PACKAGES && (chrono || ongoing || cat == Notification.CATEGORY_ALARM) -> Kind.TIMER
            cat == Notification.CATEGORY_ALARM -> Kind.TIMER
            hasProgress -> Kind.PROGRESS
            promoted -> Kind.LIVE
            chrono && ongoing -> Kind.TIMER
            ongoing -> return null                                          // ignore persistent system noise
            else -> Kind.MESSAGE
        }

        if (!s.allows(kind, pkg)) return null
        if (kind == Kind.MESSAGE && (importance < NotificationManager.IMPORTANCE_DEFAULT || !alertAgain)) return null

        val appName = AppInfoCache.label(ctx, pkg)
        var title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        var text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (kind == Kind.MESSAGE && s.hideContent) { title = appName; text = "New notification" }

        val now = SystemClock.uptimeMillis()
        val progress = if (max > 0) (cur.toFloat() / max).coerceIn(0f, 1f) else null
        val done = max > 0 && cur >= max
        val expire: Long? = when {
            kind == Kind.MESSAGE -> now + s.bannerSeconds * 1000L
            kind == Kind.PROGRESS && done -> now + 3500L
            else -> null
        }

        // Decode the (sender) large icon only where it is shown; skip for frequently-updating progress items.
        val large = if (kind == Kind.MESSAGE || kind == Kind.CALL || kind == Kind.CALL_INCOMING) {
            try { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) } catch (e: Exception) { null }
        } else null

        val actions = n.actions.orEmpty()
            .filter { it.actionIntent != null && it.remoteInputs.isNullOrEmpty() && !it.title.isNullOrBlank() }
            .take(3)
            .map { IslandAction(it.title.toString(), it.actionIntent) }

        return IslandActivity(
            id = "n:" + sbn.key,
            kind = kind,
            title = title.ifEmpty { appName },
            subtitle = text,
            appName = appName,
            packageName = pkg,
            glyph = if (kind == Kind.TIMER) "⏱" else null,
            icon = large,
            appIcon = AppInfoCache.icon(ctx, pkg),
            progress = progress,
            indeterminate = indeterminate && max == 0,
            trailingText = when (kind) {
                Kind.NAVIGATION -> title.take(9)
                Kind.LIVE -> ex.getCharSequence(EXTRA_CRITICAL)?.toString()
                else -> null
            },
            showChrono = chrono && (kind == Kind.CALL || kind == Kind.TIMER || kind == Kind.LIVE),
            chronoBase = n.`when`,
            chronoCountDown = countDown,
            contentIntent = n.contentIntent ?: n.fullScreenIntent,
            actions = actions,
            expireAtMs = expire
        )
    }
}
