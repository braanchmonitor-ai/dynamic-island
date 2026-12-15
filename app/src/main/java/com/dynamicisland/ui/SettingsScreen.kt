package com.dynamicisland.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.dynamicisland.battery.PowerPolicy
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.IslandActivityManager
import com.dynamicisland.core.Kind
import com.dynamicisland.notification.IslandNotificationListener
import com.dynamicisland.overlay.Geometry
import com.dynamicisland.overlay.OverlayHost
import com.dynamicisland.settings.AnimStyle
import com.dynamicisland.settings.IslandSettings
import com.dynamicisland.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsApp() {
    var screen by remember { mutableStateOf("main") }
    val settings by SettingsStore.state.collectAsState()
    if (screen == "apps") {
        BackHandler { screen = "main" }
        AppPickerScreen(onBack = { screen = "main" })
    } else {
        MainSettings(settings, onOpenApps = { screen = "apps" })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainSettings(s: IslandSettings, onOpenApps: () -> Unit) {
    fun update(b: (IslandSettings) -> IslandSettings) = SettingsStore.update(b)
    Scaffold(topBar = { TopAppBar(title = { Text("Dynamic Island") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { LivePreview(s) }
            item { PermissionsCard() }

            item {
                Section("General") {
                    SwitchRow("Enable Dynamic Island", null, s.enabled) { v -> update { it.copy(enabled = v) } }
                    SwitchRow("Show in landscape", "Off by default; the camera moves to the side", s.showInLandscape) { v -> update { it.copy(showInLandscape = v) } }
                    SliderRow("Banner duration", "${s.bannerSeconds} s", s.bannerSeconds.toFloat(), 3f..10f) { v -> update { it.copy(bannerSeconds = v.toInt()) } }
                    TestButton()
                }
            }
            item {
                Section("Appearance") {
                    SliderRow("Size", "%.0f%%".format(s.sizeScale * 100), s.sizeScale, 0.8f..1.3f) { v -> update { it.copy(sizeScale = v) } }
                    SliderRow("Horizontal position", "%.0f dp".format(s.offsetXDp), s.offsetXDp, -60f..60f) { v -> update { it.copy(offsetXDp = v) } }
                    SliderRow("Vertical position", "%.0f dp".format(s.offsetYDp), s.offsetYDp, -20f..20f) { v -> update { it.copy(offsetYDp = v) } }
                    SliderRow("Animation speed", "%.1fx".format(s.animSpeed), s.animSpeed, 0.5f..2f) { v -> update { it.copy(animSpeed = v) } }
                    Text("Animation style", style = MaterialTheme.typography.bodyMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        AnimStyle.entries.forEachIndexed { i, st ->
                            SegmentedButton(
                                selected = s.animStyle == st,
                                onClick = { update { it.copy(animStyle = st) } },
                                shape = SegmentedButtonDefaults.itemShape(i, AnimStyle.entries.size)
                            ) { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        }
                    }
                }
            }
            item {
                Section("Show these activities") {
                    SwitchRow("Music and media", null, s.catMedia) { v -> update { it.copy(catMedia = v) } }
                    SwitchRow("Calls", null, s.catCalls) { v -> update { it.copy(catCalls = v) } }
                    SwitchRow("Navigation", "Ongoing navigation notifications", s.catNavigation) { v -> update { it.copy(catNavigation = v) } }
                    SwitchRow("Notifications", "Messages, mail, social apps", s.catNotifications) { v -> update { it.copy(catNotifications = v) } }
                    SwitchRow("Progress", "Downloads, transfers", s.catProgress) { v -> update { it.copy(catProgress = v) } }
                    SwitchRow("Timers, alarms, recording", null, s.catTimers) { v -> update { it.copy(catTimers = v) } }
                    SwitchRow("Live updates", "Android 16 promoted ongoing notifications", s.catLive) { v -> update { it.copy(catLive = v) } }
                    SwitchRow("Charging and battery", null, s.catCharging) { v -> update { it.copy(catCharging = v) } }
                    SwitchRow("Bluetooth", null, s.catBluetooth) { v -> update { it.copy(catBluetooth = v) } }
                    SwitchRow("Wired headphones", null, s.catHeadphones) { v -> update { it.copy(catHeadphones = v) } }
                    SwitchRow("Volume", null, s.catVolume) { v -> update { it.copy(catVolume = v) } }
                    OutlinedButton(onClick = onOpenApps, modifier = Modifier.fillMaxWidth()) {
                        Text("Choose apps (${s.blockedPackages.size} muted)")
                    }
                }
            }
            item {
                Section("Interaction") {
                    SwitchRow("Tap to expand / collapse", null, s.tapToExpand) { v -> update { it.copy(tapToExpand = v) } }
                    SwitchRow("Long press for extra controls", "Open, dismiss, mute app", s.longPress) { v -> update { it.copy(longPress = v) } }
                    SwitchRow("Swipe gestures", "Left/right switch activity, up dismisses", s.swipe) { v -> update { it.copy(swipe = v) } }
                }
            }
            item {
                Section("Battery and privacy") {
                    SwitchRow("Battery-saver mode", "No animations, no progress ticking, no artwork", s.batterySaver) { v -> update { it.copy(batterySaver = v) } }
                    SwitchRow("Follow system battery saver", "Turns saver mode on automatically", s.followSystemSaver) { v -> update { it.copy(followSystemSaver = v) } }
                    SwitchRow("Hide notification content", "Show only the app name for messages", s.hideContent) { v -> update { it.copy(hideContent = v) } }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ live preview

@Composable
private fun LivePreview(s: IslandSettings) {
    val ctx = LocalContext.current
    var kind by remember { mutableStateOf(SampleKind.MEDIA) }
    val items = remember(kind) { listOf(Samples.build(ctx, kind)) }
    val sys by PowerPolicy.systemSaver.collectAsState()
    val policy = PowerPolicy.compute(s, sys)
    val d = LocalDensity.current.density

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Text("Live preview", Modifier.padding(16.dp, 14.dp, 16.dp, 8.dp), style = MaterialTheme.typography.titleMedium)
            BoxWithConstraints(Modifier.fillMaxWidth().height(230.dp).background(Color(0xFF1C1C1E))) {
                val wPx = maxWidth.value * d
                val geo = Geometry(wPx.toInt(), (900 * d).toInt(), wPx / 2f, 14 * d, 12 * d, 12 * d, d, false)
                key(kind) { IslandContent(items, s, policy, geo, IslandCallbacks(), Modifier.padding(top = 10.dp)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SampleKind.entries.forEach { k ->
                    FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                }
            }
            Text(
                "Tap the island to expand it, long-press for extra controls. Preview only; it uses sample data.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// ------------------------------------------------------------------ permissions

@Composable
private fun PermissionsCard() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val listenerOn = remember(tick) { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) }
    val overlayOn = remember(tick) { Settings.canDrawOverlays(ctx) }
    val btOn = remember(tick) { ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED }
    val connected = remember(tick) { OverlayHost.connected }
    val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    Section("Permissions") {
        PermRow(
            "Notification access", listenerOn,
            "Needed to read notifications and media sessions. Content is processed on the device only and is never stored.",
            "Grant"
        ) { launch(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        PermRow(
            "Display over other apps", overlayOn,
            "Needed to draw the island around the camera.",
            "Grant"
        ) { launch(ctx, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))) }
        PermRow(
            "Bluetooth device names (optional)", btOn,
            "Only used to show the name of a connecting Bluetooth device.",
            "Allow"
        ) { btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }

        Text(
            if (connected) "Status: running" else if (listenerOn) "Status: access granted but the service is not connected" else "Status: waiting for notification access",
            style = MaterialTheme.typography.bodyMedium
        )
        if (listenerOn && !connected) {
            OutlinedButton(onClick = {
                NotificationListenerService.requestRebind(ComponentName(ctx, IslandNotificationListener::class.java))
                tick++
            }) { Text("Reconnect service") }
        }
        Text(
            "Sideloaded APK? If notification access is greyed out, open App info, tap the ⋮ menu and choose \"Allow restricted settings\", then grant it again. " +
                "On Samsung, also set Battery to Unrestricted and remove the app from \"Sleeping apps\".",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedButton(onClick = {
            launch(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        }) { Text("Open App info") }
    }
}

@Composable
private fun PermRow(title: String, granted: Boolean, why: String, button: String, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(if (granted) "Granted" else "Not granted", style = MaterialTheme.typography.labelMedium,
                    color = if (granted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error)
            }
            if (!granted) Button(onClick = onClick) { Text(button) }
        }
        Text(why, style = MaterialTheme.typography.bodySmall)
    }
}

private fun launch(ctx: Context, i: Intent) {
    try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) { Toast.makeText(ctx, "Cannot open this settings page", Toast.LENGTH_SHORT).show() }
}

@Composable
private fun TestButton() {
    val ctx = LocalContext.current
    Button(onClick = {
        if (!OverlayHost.connected) {
            Toast.makeText(ctx, "Grant notification access and overlay permission first", Toast.LENGTH_LONG).show()
        } else {
            IslandActivityManager.post(
                IslandActivity(
                    id = "test", kind = Kind.SYSTEM, title = "Dynamic Island is working",
                    subtitle = "Overlay and notification access are active", glyph = "✅",
                    expireAtMs = SystemClock.uptimeMillis() + 5000
                )
            )
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Show a real test banner") }
}

// ------------------------------------------------------------------ app picker

private data class AppEntry(val label: String, val pkg: String)

@Composable
private fun AppPickerScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by SettingsStore.state.collectAsState()
    var query by remember { mutableStateOf("") }
    val apps by produceState<List<AppEntry>>(emptyList()) {
        value = withContext(Dispatchers.Default) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
                .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                .distinctBy { it.pkg }
                .filter { it.pkg != ctx.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }
    Scaffold { pad ->
        Column(Modifier.padding(pad).padding(16.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack) { Text("Back") }
                Spacer(Modifier.padding(6.dp))
                Text("Apps allowed on the island", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("Search") }, singleLine = true)
            LazyColumn {
                items(apps.filter { it.label.contains(query, ignoreCase = true) }, key = { it.pkg }) { app ->
                    SwitchRow(app.label, app.pkg, app.pkg !in s.blockedPackages) { allowed ->
                        SettingsStore.update {
                            it.copy(blockedPackages = if (allowed) it.blockedPackages - app.pkg else it.blockedPackages + app.pkg)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ small building blocks

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun SliderRow(title: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value, onChange, valueRange = range)
    }
}
