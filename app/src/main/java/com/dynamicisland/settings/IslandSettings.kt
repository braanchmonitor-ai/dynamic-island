package com.dynamicisland.settings

import android.content.Context
import android.content.SharedPreferences
import com.dynamicisland.core.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AnimStyle { SMOOTH, BOUNCY, SNAPPY }

data class IslandSettings(
    val enabled: Boolean = true,
    // Appearance
    val sizeScale: Float = 1f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val animSpeed: Float = 1f,
    val animStyle: AnimStyle = AnimStyle.BOUNCY,
    val bannerSeconds: Int = 5,
    val showInLandscape: Boolean = false,
    // Battery / privacy
    val batterySaver: Boolean = false,
    val followSystemSaver: Boolean = true,
    val hideContent: Boolean = false,
    // Categories
    val catMedia: Boolean = true,
    val catCalls: Boolean = true,
    val catNavigation: Boolean = true,
    val catNotifications: Boolean = true,
    val catProgress: Boolean = true,
    val catTimers: Boolean = true,
    val catLive: Boolean = true,
    val catCharging: Boolean = true,
    val catBluetooth: Boolean = true,
    val catHeadphones: Boolean = true,
    val catVolume: Boolean = true,
    // Interactions
    val tapToExpand: Boolean = true,
    val longPress: Boolean = true,
    val swipe: Boolean = true,
    // Apps that must never appear
    val blockedPackages: Set<String> = emptySet()
)

fun IslandSettings.allows(kind: Kind, pkg: String = ""): Boolean {
    if (!enabled || pkg in blockedPackages) return false
    return when (kind) {
        Kind.MEDIA -> catMedia
        Kind.CALL, Kind.CALL_INCOMING -> catCalls
        Kind.NAVIGATION -> catNavigation
        Kind.MESSAGE -> catNotifications
        Kind.PROGRESS -> catProgress
        Kind.TIMER -> catTimers
        Kind.LIVE -> catLive
        Kind.SYSTEM -> true
    }
}

/** Tiny SharedPreferences-backed store exposed as a StateFlow (no DataStore dependency needed). */
object SettingsStore {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(IslandSettings())
    val state: StateFlow<IslandSettings> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("island_settings", Context.MODE_PRIVATE)
        prefs = p
        _state.value = read(p)
    }

    @Synchronized
    fun update(block: (IslandSettings) -> IslandSettings) {
        val next = block(_state.value)
        _state.value = next
        prefs?.let { write(it, next) }
    }

    private fun read(p: SharedPreferences): IslandSettings {
        val d = IslandSettings()
        return IslandSettings(
            enabled = p.getBoolean("enabled", d.enabled),
            sizeScale = p.getFloat("sizeScale", d.sizeScale),
            offsetXDp = p.getFloat("offsetXDp", d.offsetXDp),
            offsetYDp = p.getFloat("offsetYDp", d.offsetYDp),
            animSpeed = p.getFloat("animSpeed", d.animSpeed),
            animStyle = runCatching { AnimStyle.valueOf(p.getString("animStyle", null) ?: "") }.getOrDefault(d.animStyle),
            bannerSeconds = p.getInt("bannerSeconds", d.bannerSeconds),
            showInLandscape = p.getBoolean("showInLandscape", d.showInLandscape),
            batterySaver = p.getBoolean("batterySaver", d.batterySaver),
            followSystemSaver = p.getBoolean("followSystemSaver", d.followSystemSaver),
            hideContent = p.getBoolean("hideContent", d.hideContent),
            catMedia = p.getBoolean("catMedia", d.catMedia),
            catCalls = p.getBoolean("catCalls", d.catCalls),
            catNavigation = p.getBoolean("catNavigation", d.catNavigation),
            catNotifications = p.getBoolean("catNotifications", d.catNotifications),
            catProgress = p.getBoolean("catProgress", d.catProgress),
            catTimers = p.getBoolean("catTimers", d.catTimers),
            catLive = p.getBoolean("catLive", d.catLive),
            catCharging = p.getBoolean("catCharging", d.catCharging),
            catBluetooth = p.getBoolean("catBluetooth", d.catBluetooth),
            catHeadphones = p.getBoolean("catHeadphones", d.catHeadphones),
            catVolume = p.getBoolean("catVolume", d.catVolume),
            tapToExpand = p.getBoolean("tapToExpand", d.tapToExpand),
            longPress = p.getBoolean("longPress", d.longPress),
            swipe = p.getBoolean("swipe", d.swipe),
            blockedPackages = p.getStringSet("blockedPackages", null)?.toSet() ?: d.blockedPackages
        )
    }

    private fun write(p: SharedPreferences, s: IslandSettings) {
        p.edit()
            .putBoolean("enabled", s.enabled)
            .putFloat("sizeScale", s.sizeScale)
            .putFloat("offsetXDp", s.offsetXDp)
            .putFloat("offsetYDp", s.offsetYDp)
            .putFloat("animSpeed", s.animSpeed)
            .putString("animStyle", s.animStyle.name)
            .putInt("bannerSeconds", s.bannerSeconds)
            .putBoolean("showInLandscape", s.showInLandscape)
            .putBoolean("batterySaver", s.batterySaver)
            .putBoolean("followSystemSaver", s.followSystemSaver)
            .putBoolean("hideContent", s.hideContent)
            .putBoolean("catMedia", s.catMedia)
            .putBoolean("catCalls", s.catCalls)
            .putBoolean("catNavigation", s.catNavigation)
            .putBoolean("catNotifications", s.catNotifications)
            .putBoolean("catProgress", s.catProgress)
            .putBoolean("catTimers", s.catTimers)
            .putBoolean("catLive", s.catLive)
            .putBoolean("catCharging", s.catCharging)
            .putBoolean("catBluetooth", s.catBluetooth)
            .putBoolean("catHeadphones", s.catHeadphones)
            .putBoolean("catVolume", s.catVolume)
            .putBoolean("tapToExpand", s.tapToExpand)
            .putBoolean("longPress", s.longPress)
            .putBoolean("swipe", s.swipe)
            .putStringSet("blockedPackages", s.blockedPackages)
            .apply()
    }
}
