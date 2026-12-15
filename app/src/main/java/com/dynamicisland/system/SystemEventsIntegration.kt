package com.dynamicisland.system

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.dynamicisland.battery.PowerPolicy
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.IslandActivityManager
import com.dynamicisland.core.Kind
import com.dynamicisland.overlay.OverlayHost
import com.dynamicisland.settings.SettingsStore

/**
 * System activities. Everything is a broadcast receiver registered while the listener is alive:
 * no polling. BATTERY_CHANGED (which fires often) is registered ONLY while a charger is connected
 * and unregistered as soon as "fully charged" has been shown or the charger is removed.
 */
class SystemEventsIntegration(private val ctx: Context) {
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val power = ctx.getSystemService(PowerManager::class.java)
    private var chargeShown = false
    private var fullShown = false
    private var batteryRegistered = false

    private val main = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = handle(i)
    }
    private val battery = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = onBattery(i)
    }

    fun start() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(VOLUME_ACTION)
        }
        ContextCompat.registerReceiver(ctx, main, f, ContextCompat.RECEIVER_EXPORTED)
        PowerPolicy.systemSaver.value = power.isPowerSaveMode
        OverlayHost.setScreenOn(power.isInteractive)
    }

    fun stop() {
        try { ctx.unregisterReceiver(main) } catch (_: Exception) { }
        stopBattery()
    }

    private fun handle(i: Intent) {
        val s = SettingsStore.state.value
        when (i.action) {
            Intent.ACTION_SCREEN_ON -> OverlayHost.setScreenOn(true)
            Intent.ACTION_SCREEN_OFF -> OverlayHost.setScreenOn(false)
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> PowerPolicy.systemSaver.value = power.isPowerSaveMode

            Intent.ACTION_POWER_CONNECTED -> if (s.enabled && s.catCharging) startBattery()
            Intent.ACTION_POWER_DISCONNECTED -> { stopBattery(); IslandActivityManager.remove("sys:charge") }
            Intent.ACTION_BATTERY_LOW -> if (s.enabled && s.catCharging) {
                val sticky = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val pct = sticky?.let { percent(it) } ?: -1
                post("sys:low", "Low battery", if (pct >= 0) "$pct% remaining" else "Connect a charger", "🔋", 
                    progress = if (pct >= 0) pct / 100f else null, trailing = if (pct >= 0) "$pct%" else null, ms = 6000)
            }

            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> if (s.enabled && s.catBluetooth) {
                val connected = i.action == BluetoothDevice.ACTION_ACL_CONNECTED
                val dev = IntentCompat.getParcelableExtra(i, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                val (name, audioDevice) = describe(dev)
                post("sys:bt", name, if (connected) "Connected" else "Disconnected", if (audioDevice) "🎧" else "🔵", ms = 4000)
            }

            AudioManager.ACTION_HEADSET_PLUG -> if (s.enabled && s.catHeadphones) {
                val plugged = i.getIntExtra("state", 0) == 1
                post("sys:headset", "Headphones", if (plugged) "Connected" else "Disconnected", "🎧", ms = 3500)
            }

            VOLUME_ACTION -> if (s.enabled && s.catVolume) {
                val stream = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                if (stream != AudioManager.STREAM_MUSIC && stream != AudioManager.STREAM_RING) return
                val v = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
                if (v < 0) return
                val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
                val glyph = when { v == 0 -> "🔇"; v * 3 < max -> "🔈"; else -> "🔊" }
                post(
                    "sys:vol", if (stream == AudioManager.STREAM_MUSIC) "Media volume" else "Ringer volume", "",
                    glyph, progress = v / max.toFloat(), trailing = "${v * 100 / max}%", ms = 1600
                )
            }
        }
    }

    // ---- charging (BATTERY_CHANGED only while plugged in)

    private fun startBattery() {
        chargeShown = false; fullShown = false
        if (batteryRegistered) return
        ContextCompat.registerReceiver(ctx, battery, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        batteryRegistered = true
    }

    private fun stopBattery() {
        if (!batteryRegistered) return
        try { ctx.unregisterReceiver(battery) } catch (_: Exception) { }
        batteryRegistered = false
    }

    private fun onBattery(i: Intent) {
        val pct = percent(i)
        val full = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL || pct >= 100
        if (full) {
            if (!fullShown) {
                fullShown = true
                post("sys:charge", "Fully charged", "100%", "🔋", progress = 1f, trailing = "100%", ms = 4000)
            }
            stopBattery()
        } else if (!chargeShown) {
            chargeShown = true
            val kind = when (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless charging"
                BatteryManager.BATTERY_PLUGGED_AC -> "Charging"
                else -> "Charging via USB"
            }
            post("sys:charge", "Charging", kind, "⚡", progress = pct / 100f, trailing = "$pct%", ms = 4000)
        }
    }

    private fun percent(i: Intent): Int {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (level < 0 || scale <= 0) -1 else level * 100 / scale
    }

    // ---- helpers

    private fun describe(dev: BluetoothDevice?): Pair<String, Boolean> {
        if (dev == null) return "Bluetooth device" to false
        val granted = ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (!granted) return "Bluetooth device" to false
        return try {
            val name = dev.name ?: "Bluetooth device"
            name to (dev.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO)
        } catch (_: SecurityException) {
            "Bluetooth device" to false
        }
    }

    private fun post(
        id: String, title: String, subtitle: String, glyph: String,
        progress: Float? = null, trailing: String? = null, ms: Long
    ) {
        IslandActivityManager.post(
            IslandActivity(
                id = id, kind = Kind.SYSTEM, title = title, subtitle = subtitle, glyph = glyph,
                progress = progress, trailingText = trailing,
                expireAtMs = SystemClock.uptimeMillis() + ms
            )
        )
    }

    private companion object {
        const val VOLUME_ACTION = "android.media.VOLUME_CHANGED_ACTION"
    }
}
