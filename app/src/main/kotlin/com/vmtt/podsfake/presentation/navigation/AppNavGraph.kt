package com.vmtt.podsfake.presentation.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavBackStack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.devices.AppleDevice
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.core.devices.Device
import com.vmtt.podsfake.presentation.design.PodsOptionSheet

/**
 * Điều hướng Pods: chuyển tab vẫn giữ nguyên màn tab ở gốc, gồm
 * bố cục, tab đang chọn và vị trí cuộn. Chỉ tuỳ chọn con sau tab
 * (đổi tên, nhấn giữ, EQ, trợ thính, đảo nổi, cài đặt ứng dụng
 * khi chờ kết nối...) khi chạm mới mở popup chồng trên màn tab
 * hiện tại, thay vì chuyển hẳn sang màn hình riêng. Mở tiếp tuỳ
 * chọn con sẽ thay nội dung trong cùng popup; vuốt xuống (khi bật
 * vuốt để quay lại), chạm ngoài, nút quay lại trong popup và nút
 * quay lại hệ thống đều đóng một lớp, quay lại đúng tab cũ.
 */
@Composable
fun AppNavGraph(
    backStack: NavBackStack<Screen>,
    devicesState: State<Map<MacAddress, Device<*, *, *>>>,
) {
    val backRequests = remember { Channel<CompletableDeferred<Unit>>(Channel.BUFFERED) }

    val devices by devicesState
    val context = LocalContext.current

    val appDataRepository by lazy { (context.applicationContext as PodsApplication).appDataRepository }
    val recordingRepository by lazy { (context.applicationContext as PodsApplication).recordingRepository }
    val heartRateRepository by lazy { (context.applicationContext as PodsApplication).heartRateRepository }

    val currentDevice: Device<*, *, *>? = devices[backStack.lastOrNull()?.let { (it as? DeviceScreen)?.macAddress }]

    fun popTop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    // Nút quay lại trong các màn tuỳ chọn phụ gửi yêu cầu qua kênh
    // này; đóng đúng một lớp popup rồi mới báo hoàn tất để vòng
    // ngắt kết nối bên dưới đóng tiếp lớp kế tiếp nếu cần.
    LaunchedEffect(Unit) {
        for (completed in backRequests) {
            popTop()
            completed.complete(Unit)
        }
    }

    LaunchedEffect(currentDevice) {
        val device = currentDevice as? AppleDevice ?: return@LaunchedEffect

        var wasConnected = false

        device.connectionState.collect { state ->
            when (state) {
                ConnectionState.CONNECTED -> {
                    wasConnected = true
                }

                ConnectionState.DISCONNECTED -> {
                    if (!wasConnected) return@collect

                    while (
                        backStack.size > 1 &&
                        backStack.lastOrNull() is DeviceScreen
                    ) {
                        val completed = CompletableDeferred<Unit>()
                        backRequests.send(completed)
                        completed.await()
                    }
                }

                else -> Unit
            }
        }
    }

    val appSettings by appDataRepository.settings.collectAsState()
    val rootScreen = backStack.firstOrNull() ?: Screen.PodsHome
    val topScreen = if (backStack.size > 1) backStack.lastOrNull() else null

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalTransitionProgress provides 0f,
            LocalIsCurrentEntry provides (topScreen == null),
        ) {
            RenderScreenContent(
                screen = rootScreen,
                backStack = backStack,
                backRequests = backRequests,
                devices = devices,
                appDataRepository = appDataRepository,
                recordingRepository = recordingRepository,
                heartRateRepository = heartRateRepository,
            )
        }

        if (topScreen != null) {
            // Không key theo topScreen: cùng một popup giữ nguyên khi
            // mở tuỳ chọn con tiếp theo, chỉ nội dung bên trong thay
            // đổi; màn tab ở gốc không bị dựng lại hay mất trạng thái.
            PodsOptionSheet(
                onDismiss = { popTop() },
                fullHeight = true,
                scrollable = false,
                allowSwipeDismiss = appSettings.swipeAnywhereForBack,
            ) {
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalTransitionProgress provides 0f,
                    LocalIsCurrentEntry provides true,
                ) {
                    RenderScreenContent(
                        screen = topScreen,
                        backStack = backStack,
                        backRequests = backRequests,
                        devices = devices,
                        appDataRepository = appDataRepository,
                        recordingRepository = recordingRepository,
                        heartRateRepository = heartRateRepository,
                    )
                }
            }
        }
    }
}
