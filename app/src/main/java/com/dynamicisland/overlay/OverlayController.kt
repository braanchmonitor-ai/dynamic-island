package com.dynamicisland.overlay

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dynamicisland.animation.AnimationEngine
import com.dynamicisland.battery.PowerPolicy
import com.dynamicisland.core.IslandActivityManager
import com.dynamicisland.settings.SettingsStore
import com.dynamicisland.ui.IslandCallbacks
import com.dynamicisland.ui.IslandContent
import com.dynamicisland.ui.IslandMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Hosts the overlay window.
 *
 * Idle rule: the window exists ONLY while there is something to show and the screen is on.
 * When the last activity ends (or the screen turns off) the ComposeView is removed and its
 * composition disposed, so an idle island costs no rendering, no animation clock, no frames.
 */
class OverlayController(private val service: Context) {
    val screenOn = MutableStateFlow(true)
    private val geometry = MutableStateFlow(
        Geometry(1080, 2340, 540f, 36f, 36f, 36f, service.resources.displayMetrics.density, false)
    )

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    private var windowContext: Context? = null
    private var wm: WindowManager? = null
    private var view: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null

    private var windowExpanded = false
    private var windowHeightDp = 0
    private var pendingWindow: Runnable? = null
    private var pendingHide: Runnable? = null

    private val callbacks = IslandCallbacks(
        onWindow = ::requestWindow,
        onOpen = { a ->
            send(a.contentIntent)
            if (a.expireAtMs != null) IslandActivityManager.remove(a.id)
        },
        onAction = { send(it.intent) },
        onDismiss = { IslandActivityManager.dismiss(it.id) },
        onMuteApp = { a ->
            SettingsStore.update { it.copy(blockedPackages = it.blockedPackages + a.packageName) }
            IslandActivityManager.removeByPackage(a.packageName)
        }
    )

    fun start() {
        screenOn.value = service.getSystemService(PowerManager::class.java).isInteractive
        refreshGeometry()
        job = scope.launch {
            // 1) show / hide
            launch {
                combine(
                    IslandActivityManager.items.map { it.isNotEmpty() }.distinctUntilChanged(),
                    SettingsStore.state,
                    screenOn,
                    geometry
                ) { has, s, on, g ->
                    val allowed = s.enabled && on && canDraw() && (!g.isLandscape || s.showInLandscape)
                    when {
                        allowed && has -> Mode.SHOW
                        allowed -> Mode.EXIT
                        else -> Mode.HIDE
                    }
                }.distinctUntilChanged().collect { mode ->
                    when (mode) {
                        Mode.SHOW -> { cancelHide(); show() }
                        Mode.EXIT -> if (view != null) scheduleHide()
                        Mode.HIDE -> { cancelHide(); hide() }
                    }
                }
            }
            // 2) live position/size updates (settings sliders, rotation)
            launch {
                combine(SettingsStore.state, geometry) { _, _ -> }.collect { applyLayout() }
            }
        }
    }

    fun stop() {
        job?.cancel(); job = null
        cancelHide(); pendingWindow?.let(main::removeCallbacks)
        hide()
        scope.cancel()
    }

    fun onConfigurationChanged() = refreshGeometry()

    // ---------------------------------------------------------------- internals

    private enum class Mode { SHOW, EXIT, HIDE }

    private fun canDraw() = Settings.canDrawOverlays(service)

    private fun ensureWindow(): Boolean {
        if (wm != null) return true
        return try {
            val display = service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            val ctx = service.createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            windowContext = ctx
            wm = ctx.getSystemService(WindowManager::class.java)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun refreshGeometry() {
        if (!ensureWindow()) return
        geometry.value = CutoutGeometry.read(windowContext!!, wm!!)
    }

    private fun show() {
        if (view != null || !ensureWindow()) return
        val ctx = windowContext ?: return
        val o = OverlayLifecycleOwner().also { it.onCreate() }
        val cv = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val settings by SettingsStore.state.collectAsState()
                val sysSaver by PowerPolicy.systemSaver.collectAsState()
                val items by IslandActivityManager.items.collectAsState()
                val geo by geometry.collectAsState()
                MaterialTheme(colorScheme = darkColorScheme()) {
                    IslandContent(items, settings, PowerPolicy.compute(settings, sysSaver), geo, callbacks)
                }
            }
        }
        windowExpanded = false
        try {
            wm!!.addView(cv, params())
            view = cv
            owner = o
            o.onResume()
        } catch (e: Exception) {
            // Permission revoked between the check and addView, or window type rejected.
            o.onDestroy()
        }
    }

    private fun hide() {
        val v = view ?: return
        view = null
        try { wm?.removeViewImmediate(v) } catch (_: Exception) { }
        v.disposeComposition()
        owner?.onDestroy()
        owner = null
        windowExpanded = false
    }

    private fun scheduleHide() {
        cancelHide()
        val s = SettingsStore.state.value
        val delay = AnimationEngine.exitDelayMs(s, PowerPolicy.current(s))
        val r = Runnable { if (IslandActivityManager.items.value.isEmpty()) hide() }
        pendingHide = r
        main.postDelayed(r, delay)
    }

    private fun cancelHide() {
        pendingHide?.let(main::removeCallbacks)
        pendingHide = null
    }

    /**
     * The window is only as large as the pill needs, so touches elsewhere reach the app underneath.
     * Grow immediately (before the pill expands); shrink after the collapse animation has played.
     */
    private fun requestWindow(expanded: Boolean, heightDp: Int) {
        if (view == null) return
        pendingWindow?.let(main::removeCallbacks)
        pendingWindow = null
        val grow = expanded && (!windowExpanded || heightDp > windowHeightDp)
        val apply = Runnable {
            windowExpanded = expanded
            windowHeightDp = heightDp
            applyLayout()
        }
        if (grow) {
            apply.run()
        } else if (expanded != windowExpanded || heightDp != windowHeightDp) {
            pendingWindow = apply
            val s = SettingsStore.state.value
            main.postDelayed(apply, AnimationEngine.exitDelayMs(s, PowerPolicy.current(s)).coerceAtLeast(0L) + 60L)
        }
    }

    private fun applyLayout() {
        val v = view ?: return
        try { wm?.updateViewLayout(v, params()) } catch (_: Exception) { }
    }

    private fun params(): WindowManager.LayoutParams {
        val g = geometry.value
        val s = SettingsStore.state.value
        val d = g.density
        val wDp = if (windowExpanded) IslandMetrics.expandedWidthDp(g, s) else IslandMetrics.compactWidthDp(g, s)
        val hDp = if (windowExpanded) windowHeightDp.toFloat() else IslandMetrics.compactHeightDp(g)
        val topPx = (g.holeTopPx - g.padTopDp * d + s.offsetYDp * d).coerceAtLeast(0f)
        val xPx = (g.holeCenterXPx - g.screenWidthPx / 2f) + s.offsetXDp * d

        return WindowManager.LayoutParams(
            ceil(wDp * d).toInt(),
            ceil(hDp * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = xPx.roundToInt()
            y = topPx.roundToInt()
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "DynamicIsland"
        }
    }

    private fun send(pi: PendingIntent?) {
        pi ?: return
        try {
            val opts = ActivityOptions.makeBasic().apply {
                if (Build.VERSION.SDK_INT >= 34) {
                    setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                }
            }.toBundle()
            pi.send(service, 0, null, null, null, null, opts)
        } catch (_: PendingIntent.CanceledException) {
        } catch (_: Exception) {
        }
    }
}
