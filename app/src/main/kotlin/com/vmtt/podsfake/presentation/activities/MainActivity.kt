/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.vmtt.podsfake.presentation.activities

//import dagger.hilt.android.AndroidEntryPoint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.flow.MutableStateFlow
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.rememberPodsDarkTheme
import com.vmtt.podsfake.presentation.design.rememberPodsUiStyle
import com.vmtt.podsfake.data.LauncherIconSwitcher
import com.vmtt.podsfake.data.app.NightTheme
import com.vmtt.podsfake.presentation.navigation.NavigationRoot
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.repository.AppDataRepository
import com.vmtt.podsfake.services.PodsService
import com.vmtt.podsfake.utils.XposedState

private lateinit var serviceConnection: ServiceConnection
private lateinit var connectionStatusReceiver: BroadcastReceiver
//lateinit var testReviewReceiver: BroadcastReceiver

class MainActivity: ComponentActivity() {
    companion object {
        init {
            if (XposedState.isAvailable && XposedState.bluetoothScopeEnabled) {
                System.loadLibrary("fluoride_hooks")
            }
        }
    }

    val appDataRepository by lazy { (application as PodsApplication).appDataRepository }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by appDataRepository.settings.collectAsState()

            val systemDarkTheme = isSystemInDarkTheme()
            LaunchedEffect(systemDarkTheme) {
                LauncherIconSwitcher.refreshTheme(applicationContext)
            }

            val darkTheme = when (settings.nightMode) {
                NightTheme.Dark -> true
                NightTheme.Light -> false
                NightTheme.System -> systemDarkTheme
            }

            val view = LocalView.current
            val window = (view.context as Activity).window

            val podsUiStyle = rememberPodsUiStyle()
            val podsDarkTheme = rememberPodsDarkTheme()

            LaunchedEffect(podsDarkTheme, podsUiStyle) {
                // Cả Miuix và Liquid Glass đều sáng/tối thật:
                // icon thanh trạng thái đi theo chế độ đang áp dụng.
                val controller = WindowCompat.getInsetsController(window, view)
                val lightBars = !podsDarkTheme
                controller.isAppearanceLightStatusBars = lightBars
                controller.isAppearanceLightNavigationBars = lightBars
            }

            LaunchedEffect(settings.swipeAnywhereForBack) {
                if (settings.useHighestRefreshRate) {
                    val display = getSystemService(DisplayManager::class.java)
                        .getDisplay(Display.DEFAULT_DISPLAY)

                    val highest = display.supportedModes
                        .maxByOrNull { it.refreshRate }

                    highest?.let {
                        window.attributes = window.attributes.apply {
                            preferredRefreshRate = it.refreshRate
                        }
                    }
                }
            }

            CompositionLocalProvider(
                LocalDebugMode provides false // chế độ gỡ lỗi đã bỏ khỏi giao diện
            ) {
                PodsTheme(
                    design = Design(
                        system = settings.designSystem,
                        iconStyle = settings.iconStyle,
                        blurTopBarInMaterial = settings.blurTopBarInMaterial,
                        progressiveBlurEnabled = settings.progressiveBlurTopBar,
                        hazePerformanceMode = settings.hazePerformanceMode,
                        hazeBlurStyle = settings.hazeBlurStyle,
                        colorStyle = settings.colorStyle,
                        paletteStyle = settings.paletteStyle,
                        overrideMaterialColor = settings.overrideMaterialColor,
                        contrastLevel = settings.contrastLevel,
                        amoledMode = settings.amoledMode
                    ),
                    accessibilitySettings = settings.accessibilitySettings,
                    fontSettings = settings.fontSettings,
                    darkTheme = darkTheme
                ) {
//                For demo screenshots
//                val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
//                windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
//                windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

                    Main()
                }
            }
        }
    }

    override fun onDestroy() {
        if (::serviceConnection.isInitialized) try {
            unbindService(serviceConnection)
            Log.d("MainActivity", "Unbound service")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error while unbinding service: $e")
        }
        if (::connectionStatusReceiver.isInitialized) try {
            unregisterReceiver(connectionStatusReceiver)
            Log.d("MainActivity", "Unregistered receiver")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error while unregistering receiver: $e")
        }
        super.onDestroy()
    }
}

@Composable
fun Main() {
    val context = LocalContext.current
    val podsService = remember { mutableStateOf<PodsService?>(null) }

    val appDataRepository: AppDataRepository = (LocalContext.current.applicationContext as PodsApplication).appDataRepository

    // No onboarding: request the essential runtime permissions right away
    // (Bluetooth for the AirPods connection, notifications for Live Alerts)
    // and open straight into the Pods home.
    val bluetoothGranted = RequestEssentialPermissions()

    val devicesState = remember(podsService.value) {
        podsService.value?.devices ?: MutableStateFlow(emptyMap())
    }.collectAsState()

    // Start the foreground service only once Bluetooth permission is granted;
    // starting a connected-device FGS without it crashes on fresh installs.
    DisposableEffect(bluetoothGranted) {
        if (!bluetoothGranted) {
            onDispose { }
        } else {
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val binder = service as PodsService.LocalBinder
                podsService.value = binder.getService()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                podsService.value = null
            }
        }

        context.startForegroundService(Intent(context, PodsService::class.java))

        context.bindService(
            Intent(context, PodsService::class.java),
            connection,
            Context.BIND_AUTO_CREATE
        )

        onDispose {
            try {
                context.unbindService(connection)
            } catch(e: Exception) {
                Log.w("Main", "Error while unbinding service: $e")
            }
        }
        }
    }

    NavigationRoot(
        devicesState = devicesState
    )
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun RequestEssentialPermissions(): Boolean {
    val permissionsState = rememberMultiplePermissionsState(
        listOf(
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.READ_PHONE_STATE",
            "android.permission.ANSWER_PHONE_CALLS"
        )
    )

    LaunchedEffect(Unit) {
        if (!permissionsState.allPermissionsGranted) {
            permissionsState.launchMultiplePermissionRequest()
        }
    }

    return permissionsState.permissions
        .filter { it.permission.startsWith("android.permission.BLUETOOTH") }
        .all { it.status.isGranted }
}
