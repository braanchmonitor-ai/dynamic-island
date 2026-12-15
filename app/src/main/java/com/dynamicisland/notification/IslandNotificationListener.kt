package com.dynamicisland.notification

import android.app.Notification
import android.content.ComponentName
import android.content.res.Configuration
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dynamicisland.core.IslandActivityManager
import com.dynamicisland.media.MediaIntegration
import com.dynamicisland.overlay.OverlayController
import com.dynamicisland.overlay.OverlayHost
import com.dynamicisland.settings.SettingsStore
import com.dynamicisland.settings.allows
import com.dynamicisland.system.SystemEventsIntegration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The app's only long-lived component. The system binds it after the user grants notification access;
 * there is no foreground service, no wake lock and no polling. Everything below is callback-driven:
 * notifications, media sessions, and system broadcasts push events in; the overlay is created only on demand.
 */
class IslandNotificationListener : NotificationListenerService() {
    private var scope: CoroutineScope? = null
    private var controller: OverlayController? = null
    private var media: MediaIntegration? = null
    private var system: SystemEventsIntegration? = null
    private val seen = HashSet<String>()

    override fun onListenerConnected() {
        if (controller != null) return
        SettingsStore.init(applicationContext)
        IslandActivityManager.attach()
        val sc = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = sc

        controller = OverlayController(this).also { it.start(); OverlayHost.controller = it }
        media = MediaIntegration(this, ComponentName(this, IslandNotificationListener::class.java)).also { it.start() }
        system = SystemEventsIntegration(this).also { it.start() }

        try {
            activeNotifications?.forEach { handle(it, null, initial = true) }
        } catch (_: SecurityException) {
        }

        // React to settings changes (e.g. a category switched off) by dropping now-disallowed items.
        sc.launch {
            SettingsStore.state.drop(1).collect { s ->
                IslandActivityManager.purge { !s.allows(it.kind, it.packageName) }
                media?.refresh()
            }
        }
    }

    override fun onListenerDisconnected() = teardown()

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        handle(sbn, rankingMap, initial = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        seen.remove(sbn.key)
        IslandActivityManager.remove("n:" + sbn.key)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        controller?.onConfigurationChanged()
    }

    private fun handle(sbn: StatusBarNotification, rm: RankingMap?, initial: Boolean) {
        val s = SettingsStore.state.value
        if (!s.enabled) return
        val ranking = Ranking()
        val found = (rm ?: currentRanking)?.getRanking(sbn.key, ranking) ?: false
        val importance = if (found) ranking.importance else android.app.NotificationManager.IMPORTANCE_DEFAULT

        val onlyOnce = sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0
        val firstSeen = seen.add(sbn.key)
        val alertAgain = !initial && (firstSeen || !onlyOnce)

        NotificationMapper.map(this, sbn, importance, s, alertAgain)?.let(IslandActivityManager::post)
    }

    private fun teardown() {
        scope?.cancel(); scope = null
        system?.stop(); system = null
        media?.stop(); media = null
        controller?.stop(); controller = null
        OverlayHost.controller = null
        IslandActivityManager.detach()
        seen.clear()
        AppInfoCache.clear()
    }
}
