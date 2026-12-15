package com.dynamicisland.core

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Activity Manager module: the single source of truth for what the island shows.
 *
 * - Event-driven: sources call post/remove; there is no polling.
 * - Expiry uses ONE coroutine that sleeps until the earliest deadline (and none when nothing expires).
 * - Ordering: highest priority first, ties broken by most recently updated.
 */
object IslandActivityManager {
    private val lock = Any()
    private val map = LinkedHashMap<String, IslandActivity>()
    private val suppressed = HashSet<String>()
    private val _items = MutableStateFlow<List<IslandActivity>>(emptyList())
    val items: StateFlow<List<IslandActivity>> = _items.asStateFlow()

    private var scope: CoroutineScope? = null
    private var expiryJob: Job? = null

    fun attach() = synchronized(lock) {
        if (scope == null) scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    fun detach() = synchronized(lock) {
        expiryJob?.cancel(); expiryJob = null
        scope?.cancel(); scope = null
        map.clear(); suppressed.clear()
        _items.value = emptyList()
    }

    fun post(activity: IslandActivity) = synchronized(lock) {
        map[activity.id] = activity
        publishLocked()
    }

    fun remove(id: String) = synchronized(lock) {
        val removed = map.remove(id) != null
        suppressed.remove(id)
        if (removed) publishLocked()
    }

    /** Swipe-up dismissal: transient items disappear, ongoing ones stay hidden until their source ends them. */
    fun dismiss(id: String) = synchronized(lock) {
        val a = map[id] ?: return@synchronized
        if (a.expireAtMs != null) map.remove(id) else suppressed.add(id)
        publishLocked()
    }

    fun removeByPackage(pkg: String) = purge { it.packageName == pkg }

    fun purge(predicate: (IslandActivity) -> Boolean) = synchronized(lock) {
        val ids = map.values.filter(predicate).map { it.id }
        if (ids.isEmpty()) return@synchronized
        ids.forEach { map.remove(it); suppressed.remove(it) }
        publishLocked()
    }

    private fun publishLocked() {
        _items.value = map.values
            .filter { it.id !in suppressed }
            .sortedWith(compareByDescending<IslandActivity> { it.priority }.thenByDescending { it.updatedAt })
        scheduleExpiryLocked()
    }

    private fun scheduleExpiryLocked() {
        expiryJob?.cancel(); expiryJob = null
        val next = map.values.mapNotNull { it.expireAtMs }.minOrNull() ?: return
        val sc = scope ?: return
        expiryJob = sc.launch {
            delay((next - SystemClock.uptimeMillis()).coerceAtLeast(0L))
            sweep()
        }
    }

    private fun sweep() = synchronized(lock) {
        expiryJob = null
        val now = SystemClock.uptimeMillis()
        val it = map.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            val exp = e.value.expireAtMs
            if (exp != null && exp <= now) { it.remove(); suppressed.remove(e.key) }
        }
        publishLocked()
    }
}
