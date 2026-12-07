package com.example.s24

import android.Manifest
import android.content.Intenth
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.s24.music.Music
import com.example.s24.nav.Navigation
import com.example.s24.ui.MusicContent
import com.example.s24.ui.GlassText
import com.example.s24.ui.rememberCardPicture
import com.example.s24.speed.SpeedTracker
import com.example.s24.ui.NavContent
import com.example.s24.ui.NavGreen
import com.example.s24.ui.RideContent
import com.example.s24.tracker.GeoTracker
import com.example.s24.ui.BackdropBox
import com.example.s24.ui.Look
import com.example.s24.ui.SettingsSheet
import com.example.s24.ui.rememberSettingsState
import com.example.s24.ui.swipeUpForSettings
import com.example.s24.ui.DockApps
import com.example.s24.ui.BatteryChips
import com.example.s24.ui.ClockPanel
import com.example.s24.ui.StatusPanel
import com.example.s24.ui.VerticalSliders
import com.example.s24.status.PhoneStatus
import com.example.s24.nav.Alerts
import com.example.s24.weather.OnePlusWeather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.s24.ui.BurnInShift
import com.example.s24.ui.CardGap
import com.example.s24.ui.DashCard
import com.example.s24.ui.SideGutter
import com.example.s24.ui.BezelGap
import com.example.s24.ui.Speedometer
import com.example.s24.ui.theme.S24Theme

class MainActivity : ComponentActivity() {
    private lateinit var speed: SpeedTracker
    private var permitted by mutableStateOf(false)
    private var asked = false
    private var backgroundPicture by mutableStateOf<Bitmap?>(null)
    private var wallpaperAllowed by mutableStateOf(false)
    private var navAllowed by mutableStateOf(false)

    private var weatherInstalled by mutableStateOf(false)

    /** The wallpaper's main colour, which the clock and weather are tinted with. */
    private var wallpaperTint by mutableStateOf(Color(0xFF9DB89A))

    /** The dashboard's own screen brightness, 0 to 1; the phone's setting is left alone. */
    private var brightness by mutableStateOf(0.5f)

    private val askBluetooth =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            PhoneStatus.onBluetoothPermission(this)
        }

    /** Android's "allow S24 to create widgets" dialog, for reading OnePlus Weather. */
    private val askWidget =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            OnePlusWeather.onBindResult(this)
        }

    private val askLocation =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permitted = speed.hasPermission()
            if (permitted) speed.start()
        }

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Always on: never time out while the app is open.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        hideSystemBars()
        brightness = getPreferences(MODE_PRIVATE).getFloat(KEY_BRIGHTNESS, systemBrightness())
        applyBrightness(brightness)
        Look.load(this)
        speed = SpeedTracker(applicationContext)
        permitted = speed.hasPermission()

        setContent {
            S24Theme(darkTheme = true, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    BurnInShift {
                        BackdropBox(backgroundPicture) {
                            Dashboard()
                            if (!wallpaperAllowed && Look.glass) {
                                GlassText(
                                    "Use my wallpaper\nturn on \"All files access\"", 13.sp,
                                    align = TextAlign.Center, maxLines = 2, strength = 0.7f,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 24.dp)
                                        .clickable(onClick = ::requestWallpaperAccess)
                                        .padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!permitted && savedInstanceState == null) requestLocation()
    }

    /**
     * The cards: speed and next turn side by side, music below, then Geo Tracker's ride in the
     * right half of the third row. The music row is about 28% tall, the others about 25%.
     */
    @Composable
    private fun Dashboard() {
        // Full screen: the hidden status bar's strip is used too.
        val settings = rememberSettingsState()
        BoxWithConstraints(Modifier.fillMaxSize().swipeUpForSettings(settings)) {
            val rowHeight = maxHeight * 0.25f - CardGap
            // The music card gets a taller row of its own: 28% of the screen.
            val musicHeight = maxHeight * 0.28f - CardGap
            // 6dp from each bezel, 6dp between cards.
            Column(
                Modifier.padding(start = BezelGap, top = BezelGap, end = BezelGap),
                verticalArrangement = Arrangement.spacedBy(SideGutter * 2),
            ) {
                Row(Modifier.height(rowHeight), horizontalArrangement = Arrangement.spacedBy(SideGutter * 2)) {
                    DashCard(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = !permitted, onClick = ::requestLocation),
                    ) {
                        Speedometer(speed.kmh, Modifier.fillMaxSize())
                        if (!permitted) {
                            GlassText(
                                "Tap to allow\nprecise location", 11.sp,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                                align = TextAlign.Center, maxLines = 2,
                            )
                        }
                    }
                    DashCard(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = !navAllowed, onClick = ::requestNotificationAccess),
                        tint = NavGreen,
                    ) {
                        NavContent(Navigation.step, navAllowed)
                    }
                }
                val track = Music.track
                DashCard(
                    Modifier
                        .fillMaxWidth()
                        .height(musicHeight)
                        .clickable(enabled = !navAllowed, onClick = ::requestNotificationAccess),
                    picture = rememberCardPicture(track?.art),
                ) {
                    MusicContent(track, navAllowed)
                }
                Row(Modifier.height(rowHeight), horizontalArrangement = Arrangement.spacedBy(SideGutter * 2)) {
                    // Brightness and volume as two tall pills, next to the ride card.
                    VerticalSliders(
                        brightness = brightness,
                        onBrightness = ::onBrightness,
                        volume = PhoneStatus.volume,
                        onVolume = PhoneStatus::changeVolume,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    val ride = GeoTracker.ride
                    DashCard(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = ride == null) {
                                if (navAllowed) GeoTracker.open(this@MainActivity) else requestNotificationAccess()
                            },
                    ) {
                        RideContent(ride, navAllowed)
                    }
                }
            }
            val dockHeight = maxHeight * 0.12f - SideGutter * 2
            // Between the ride row and the dock, without a card: the clock on the left; weather,
            // batteries and notification icons on the right.
            val controlsTop = BezelGap + rowHeight * 2 + musicHeight + SideGutter * 2 * 3
            Row(
                Modifier.padding(
                    start = BezelGap, end = BezelGap,
                    top = controlsTop, bottom = dockHeight + BezelGap + SideGutter * 2,
                ),
                horizontalArrangement = Arrangement.spacedBy(SideGutter * 2),
            ) {
                ClockPanel(wallpaperTint, Modifier.weight(1f))
                StatusPanel(
                    weather = OnePlusWeather.weather,
                    weatherAvailable = weatherInstalled,
                    weatherNeedsPermission = OnePlusWeather.needsPermission,
                    apps = Alerts.apps,
                    tint = wallpaperTint,
                    onWeatherClick = ::onWeatherClick,
                    batteries = {
                        BatteryChips(
                            battery = PhoneStatus.battery,
                            headphones = PhoneStatus.headphones,
                            bluetoothAllowed = PhoneStatus.bluetoothAllowed,
                            onAllowBluetooth = { askBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            // The dock: a rounded glass bar along the bottom 12% of the screen, like Apple's,
            // with Phone, Beeper, Google Pay and Camera.
            DashCard(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(BezelGap)
                    .fillMaxWidth()
                    .height(dockHeight),
            ) { DockApps() }
            SettingsSheet(settings)
        }
    }

    override fun onResume() {
        super.onResume()
        // The permission may have been changed in system settings.
        permitted = speed.hasPermission()
        speed.start()
        // Also picks up a changed wallpaper, or access just switched on.
        wallpaperAllowed = canReadWallpaper()
        navAllowed = Navigation.hasAccess(this)
        // Android can drop the listener, for example after an update; ask for it back.
        if (navAllowed) NotificationListenerService.requestRebind(Navigation.listener(this))
        Music.start(this)
        PhoneStatus.start(this)
        weatherInstalled = OnePlusWeather.isInstalled(this)
        // Android works out the wallpaper's colours itself; no file access needed.
        android.app.WallpaperManager.getInstance(this)
            .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)
            ?.primaryColor?.toArgb()?.let { wallpaperTint = Color(it) }
        OnePlusWeather.start(this, GeoTracker.isDebug(this))
        lifecycleScope.launch {
            backgroundPicture = withContext(Dispatchers.IO) { loadWallpaper(applicationContext) }
        }
    }

    private fun requestNotificationAccess() {
        startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                Navigation.listener(this).flattenToString(),
            )
        )
    }

    /** Asks to hold OnePlus Weather's widget the first time; afterwards opens OnePlus Weather. */
    private fun onWeatherClick() {
        if (OnePlusWeather.needsPermission) {
            askWidget.launch(OnePlusWeather.bindIntent(this))
        } else {
            packageManager.getLaunchIntentForPackage(com.example.s24.weather.WEATHER_WIDGET.packageName)
                ?.let(::startActivity)
        }
    }

    private fun onBrightness(value: Float) {
        brightness = value
        applyBrightness(value)
        getPreferences(MODE_PRIVATE).edit().putFloat(KEY_BRIGHTNESS, value).apply()
    }

    /** Only this window's brightness; leaving the app gives the phone's own back. */
    private fun applyBrightness(value: Float) {
        window.attributes = window.attributes.apply { screenBrightness = value.coerceIn(0.01f, 1f) }
    }

    /** The phone's brightness setting as 0 to 1, as the starting point. */
    private fun systemBrightness(): Float =
        runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
            .getOrDefault(0.5f).coerceIn(0.05f, 1f)

    private fun requestWallpaperAccess() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.fromParts("package", packageName, null),
            )
        )
    }

    override fun onStop() {
        speed.stop()
        Music.stop()
        PhoneStatus.stop(this)
        OnePlusWeather.stop()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun requestLocation() {
        // After repeated refusals Android stops showing the dialog; send the user to settings.
        if (asked && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                )
            )
            return
        }
        asked = true
        askLocation.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private const val KEY_BRIGHTNESS = "dashBrightness"
