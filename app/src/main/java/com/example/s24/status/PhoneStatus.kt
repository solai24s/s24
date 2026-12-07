package com.example.s24.status

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.BatteryManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** The phone's battery: percent, and whether it's charging. */
data class Battery(val percent: Int, val charging: Boolean)

/** A connected Bluetooth headset and its battery, if it reports one. */
data class Headphones(val name: String, val percent: Int?)

/** Hidden in the Android SDK, but sent to apps holding Bluetooth access. */
private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"

/**
 * The phone's own state for the dashboard: battery and charging, media volume (which the
 * dashboard can also set), and the battery of connected Bluetooth headphones. Follows changes
 * while the dashboard is open.
 */
object PhoneStatus {
    var battery by mutableStateOf<Battery?>(null)
        private set

    /** Media volume, 0 to 1. */
    var volume by mutableStateOf(0f)
        private set

    var headphones by mutableStateOf<Headphones?>(null)
        private set

    var bluetoothAllowed by mutableStateOf(false)
        private set

    private var receiver: BroadcastReceiver? = null
    private var audio: AudioManager? = null

    fun start(context: Context) {
        val app = context.applicationContext
        audio = app.getSystemService(AudioManager::class.java)
        bluetoothAllowed = ContextCompat.checkSelfPermission(app, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        readVolume()
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_BATTERY_CHANGED -> readBattery(intent)
                    ACTION_VOLUME_CHANGED -> readVolume()
                    ACTION_BATTERY_LEVEL_CHANGED -> {
                        val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                        headphones = headphones?.copy(percent = level.takeIf { it in 0..100 })
                        if (headphones == null) readHeadphones(app)
                    }
                    BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                        readHeadphones(app)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(ACTION_VOLUME_CHANGED)
            if (bluetoothAllowed) {
                addAction(ACTION_BATTERY_LEVEL_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
        }
        // The battery broadcast is sticky, so registering also hands over the current state.
        ContextCompat.registerReceiver(app, r, filter, ContextCompat.RECEIVER_EXPORTED)?.let { readBattery(it) }
        receiver = r
        readHeadphones(app)
    }

    fun stop(context: Context) {
        receiver?.let { runCatching { context.applicationContext.unregisterReceiver(it) } }
        receiver = null
    }

    /** Sets the media volume, 0 to 1, without showing the system's volume panel. */
    fun changeVolume(value: Float) {
        val a = audio ?: return
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        a.setStreamVolume(AudioManager.STREAM_MUSIC, (value.coerceIn(0f, 1f) * max).roundToInt(), 0)
        readVolume()
    }

    private fun readVolume() {
        val a = audio ?: return
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volume = a.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    private fun readBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        battery = Battery((level * 100f / scale).roundToInt(), charging)
    }

    /** Finds a connected headset (by its headset or media connection) and asks for its battery. */
    @SuppressLint("MissingPermission")
    private fun readHeadphones(app: Context) {
        if (!bluetoothAllowed) return
        val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        val profiles = listOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP, BluetoothProfile.LE_AUDIO)
        var answered = 0
        var found: BluetoothDevice? = null
        for (profile in profiles) {
            adapter.getProfileProxy(app, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(p: Int, proxy: BluetoothProfile) {
                    if (found == null) {
                        found = runCatching { proxy.connectedDevices.firstOrNull(::isHeadset) }.getOrNull()
                    }
                    adapter.closeProfileProxy(p, proxy)
                    // Once both have answered: show the headset, or nothing if none is connected.
                    if (++answered < profiles.size) return
                    headphones = found?.let { device ->
                        val name = runCatching { device.name }.getOrNull() ?: "Headphones"
                        Headphones(name, batteryOf(device) ?: headphones?.percent)
                    }
                }

                override fun onServiceDisconnected(p: Int) = Unit
            }, profile)
        }
    }

    /** The battery the headset reports, through Android's (hidden) battery reading. */
    private fun batteryOf(device: BluetoothDevice): Int? = runCatching {
        device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int
    }.getOrNull()?.takeIf { it in 0..100 }

    /**
     * Headphones, earbuds, speakers and the like; not a laptop or a car that happens to have an
     * audio connection. LE Audio earbuds often report no class at all, so those count too.
     */
    @SuppressLint("MissingPermission")
    private fun isHeadset(device: BluetoothDevice): Boolean {
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull() ?: return true
        return major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
            major == BluetoothClass.Device.Major.WEARABLE ||
            major == BluetoothClass.Device.Major.UNCATEGORIZED
    }

    fun onBluetoothPermission(context: Context) {
        stop(context)
        start(context)
    }
}
