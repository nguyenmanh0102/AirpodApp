package com.vmtt.podsfake.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.navigation3.runtime.NavBackStack
import kotlinx.serialization.serializer
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.devices.Device

@Composable
fun rememberScreenNavBackStack(vararg elements: Screen): NavBackStack<Screen> {
    return rememberSerializable(serializer = serializer()) {
        NavBackStack(*elements)
    }
}

@Composable
fun NavigationRoot(
    devicesState: State<Map<MacAddress, Device<*, *, *>>>
) {
    // No onboarding and no device list: the app opens straight into the
    // Pods home, which binds to the paired AirPods itself and shows the
    // disconnected state inline until they connect.
    val backStack = rememberScreenNavBackStack(Screen.PodsHome)

    AppNavGraph(
        backStack = backStack,
        devicesState = devicesState,
    )
}
