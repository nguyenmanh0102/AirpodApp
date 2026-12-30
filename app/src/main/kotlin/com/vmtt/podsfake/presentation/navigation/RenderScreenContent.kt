package com.vmtt.podsfake.presentation.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavBackStack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.channels.Channel
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.devices.AppleDevice
import com.vmtt.podsfake.core.devices.Device
import com.vmtt.podsfake.core.devices.GenericDevice
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.presentation.screens.PodsDisconnectedHome
import com.vmtt.podsfake.presentation.screens.generic.GenericRoute
import com.vmtt.podsfake.presentation.screens.apple.AccessibilitySettingsScreen
import com.vmtt.podsfake.presentation.screens.apple.AppleSettingsRoute
import com.vmtt.podsfake.presentation.screens.apple.CallControlScreen
import com.vmtt.podsfake.presentation.screens.apple.HeadTrackingScreen
import com.vmtt.podsfake.presentation.screens.apple.HeartRateRoute
import com.vmtt.podsfake.presentation.screens.apple.RecordingScreenRoute
import com.vmtt.podsfake.presentation.screens.apple.HearingAidAdjustmentsScreen
import com.vmtt.podsfake.presentation.screens.apple.HearingAidScreen
import com.vmtt.podsfake.presentation.screens.apple.HearingProtectionScreen
import com.vmtt.podsfake.presentation.screens.apple.LongPress
import com.vmtt.podsfake.presentation.screens.apple.MicrophoneSettingsRoute
import com.vmtt.podsfake.presentation.screens.apple.OverlaySettingsRoute
import com.vmtt.podsfake.presentation.screens.apple.ProxConnectSettingsRoute
import com.vmtt.podsfake.presentation.screens.apple.RenameScreen
import com.vmtt.podsfake.presentation.screens.apple.TransparencySettingsScreen
import com.vmtt.podsfake.presentation.screens.apple.UpdateHearingTestRoute
import com.vmtt.podsfake.presentation.screens.apple.VersionScreen
import com.vmtt.podsfake.presentation.screens.settings.AppSettingsScreen
import com.vmtt.podsfake.presentation.screens.settings.island.IslandCompactCustomizeRoute
import com.vmtt.podsfake.presentation.screens.settings.island.IslandCompactSizeAndPositionRoute
import com.vmtt.podsfake.presentation.screens.settings.island.IslandExpandedCustomizeRoute
import com.vmtt.podsfake.presentation.screens.settings.island.IslandExpandedSizeAndPositionRoute
import com.vmtt.podsfake.presentation.screens.settings.island.IslandSettingsRoute
import com.vmtt.podsfake.presentation.screens.settings.proxcard.ProximityCardCustomizeRoute
import com.vmtt.podsfake.presentation.screens.settings.proxcard.ProximityCardSizeAndPositionRoute
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import com.vmtt.podsfake.presentation.viewmodel.GenericViewModel
import com.vmtt.podsfake.repository.AppDataRepository
import com.vmtt.podsfake.repository.HeartRateRepository
import com.vmtt.podsfake.repository.RecordingRepository


private fun createAppleViewModelFactory(
    context: Context,
    device: AppleDevice,
    appDataRepository: AppDataRepository,
    recordingRepository: RecordingRepository,
    heartRateRepository: HeartRateRepository
): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        AppleViewModel(
            context = context,
            device = device,
            appDataRepository = appDataRepository,
            recordingRepository = recordingRepository,
            heartRateRepository = heartRateRepository
        )
    }
}

@Composable
fun RenderScreenContent(
    screen: Screen,
    backStack: NavBackStack<Screen>,
    backRequests: Channel<CompletableDeferred<Unit>>,
    devices: Map<MacAddress, Device<*, *, *>>,
    appDataRepository: AppDataRepository,
    recordingRepository: RecordingRepository,
    heartRateRepository: HeartRateRepository,
) {
    val navigate: (Screen) -> Unit = { target -> if (target !in backStack) backStack.add(target) } // prevents multiple clicks while transitioning

    val navigateBack: (() -> Unit)? = if (backStack.size > 1) {
        {
            val completed = CompletableDeferred<Unit>()
            backRequests.trySend(completed)
        }
    } else null

    when (screen) {
        Screen.PodsHome -> {
            // Trang chủ gốc tự nhận diện thiết bị đang kết nối, không
            // có danh sách chọn thủ công và không liệt kê thiết bị đã
            // ghép nhưng chưa kết nối: ưu tiên AirPods đang kết nối,
            // sau đó thiết bị hãng khác đang kết nối (tai nghe/loa/
            // thanh loa). Không thiết bị nào kết nối thì hiện màn hình
            // chờ AirPods như trước (AirPods đã biết, hoặc hướng dẫn
            // ghép đôi nếu chưa biết AirPods nào). Trạng thái kết nối
            // được theo dõi liên tục ở trên nên giao diện tự chuyển
            // khi thiết bị kết nối/ngắt, không cần bấm chọn.
            var connectionSnapshot by remember {
                mutableStateOf<Map<MacAddress, ConnectionState>>(emptyMap())
            }
            LaunchedEffect(devices.keys) {
                val deviceList = devices.values.toList()
                if (deviceList.isEmpty()) {
                    connectionSnapshot = emptyMap()
                } else {
                    combine(deviceList.map { it.connectionState }) { states ->
                        deviceList.mapIndexed { index, device ->
                            device.macAddress to states[index]
                        }.toMap()
                    }.collect { connectionSnapshot = it }
                }
            }
            fun isConnected(device: Device<*, *, *>): Boolean =
                (connectionSnapshot[device.macAddress]
                    ?: device.connectionState.value) == ConnectionState.CONNECTED

            val appleDevices = devices.values.filterIsInstance<AppleDevice>()
            val genericDevices = devices.values.filterIsInstance<GenericDevice>()
            val device: Device<*, *, *>? =
                appleDevices.firstOrNull { isConnected(it) }
                    ?: genericDevices.firstOrNull { isConnected(it) }
                    ?: appleDevices.firstOrNull()

            if (device == null) {
                PodsDisconnectedHome(
                    navigateToAppSettings = { navigate(Screen.AppSettings) }
                )
            } else if (device is GenericDevice) {
                val genericContext = LocalContext.current
                val genericFactory = viewModelFactory {
                    initializer {
                        GenericViewModel(
                            device = device,
                            recordingRepository = recordingRepository,
                            context = genericContext,
                        )
                    }
                }
                val genericViewModel: GenericViewModel = viewModel(
                    key = "generic:${device.macAddress.value}",
                    factory = genericFactory,
                )
                val appSettingsFactory = viewModelFactory {
                    initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
                }
                val appSettingsViewModel: AppSettingsViewModel =
                    viewModel(factory = appSettingsFactory)
                GenericRoute(
                    viewModel = genericViewModel,
                    appSettingsViewModel = appSettingsViewModel,
                )
            } else if (device is AppleDevice) {
                val macAddress = device.macAddress
                val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
                val appleViewModel: AppleViewModel = viewModel(
                    key = "${macAddress.value}:${device.connectionNumber}",
                    factory = factory
                )

                val left = stringResource(R.string.left)
                val right = stringResource(R.string.right)

                val appSettingsFactory = viewModelFactory {
                    initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
                }
                val appSettingsViewModel: AppSettingsViewModel =
                    viewModel(factory = appSettingsFactory)

                AppleSettingsRoute(
                    viewModel = appleViewModel,
                    appSettingsViewModel = appSettingsViewModel,
                    navigateBack = null,
                    navigateToRename = { navigate(Screen.Rename(macAddress)) },
                    navigateToHearingProtection = { navigate(Screen.HearingProtection(macAddress)) },
                    navigateToHearingAid = { navigate(Screen.HearingAid(macAddress)) },
                    navigateToLeftLongPress = { navigate(Screen.LongPress(macAddress, left)) },
                    navigateToRightLongPress = { navigate(Screen.LongPress(macAddress, right)) },
                    navigateToHeadTracking = { navigate(Screen.HeadTracking(macAddress)) },
                    navigateToAccessibility = { navigate(Screen.Accessibility(macAddress)) },
                    navigateToVersion = { navigate(Screen.VersionInfo(macAddress)) },
                    navigateToCallControlScreen = { navigate(Screen.CallControl(macAddress, it)) },
                    navigateToMicrophoneSettings = { navigate(Screen.MicrophoneSettings(macAddress)) },
                    navigateToOverlaySettings = { navigate(Screen.OverlaySettings(macAddress)) },
                    navigateToProxConnectSettings = { navigate(Screen.ProxConnectSettings(macAddress)) },
                    navigateToTransparencyCustomization = { navigate(Screen.TransparencyCustomization(macAddress)) },
                    navigateToHeartRate = { navigate(Screen.HeartRate(macAddress)) },
                    navigateToRecording = { navigate(Screen.Recording(macAddress)) },
                    macAddress = device.macAddress
                )
            }
        }

        is Screen.Rename -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            RenameScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        Screen.AppSettings -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)

            AppSettingsScreen(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        is Screen.HeadTracking -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            HeadTrackingScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.Accessibility -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )

            AccessibilitySettingsScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.TransparencyCustomization -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            TransparencySettingsScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.HeartRate -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            HeartRateRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.Recording -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            RecordingScreenRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.HearingAid -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )

            HearingAidScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
                navigateToHearingAidAdjustments = { navigate(Screen.HearingAidAdjustments(screen.macAddress)) },
                navigateToHearingTest = { navigate(Screen.UpdateHearingTest(screen.macAddress)) }
            )
        }

        is Screen.HearingAidAdjustments -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            HearingAidAdjustmentsScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.UpdateHearingTest -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            UpdateHearingTestRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.VersionInfo -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            VersionScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack
            )
        }

        is Screen.HearingProtection -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            HearingProtectionScreen(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }

        is Screen.LongPress -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            LongPress(
                viewModel = appleViewModel,
                name = screen.bud,
                navigateBack = navigateBack,
            )
        }

        is Screen.CallControl -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            CallControlScreen(
                viewModel = appleViewModel,
                action = screen.action,
                navigateBack = navigateBack,
                onCallControlValueChanged = { flipped ->
                    device.setControlCommand(
                        ControlCommandIdentifier.CALL_MANAGEMENT_CONFIG,
                        if (flipped) byteArrayOf(0x00, 0x02) else byteArrayOf(0x00, 0x03)
                    )
                }
            )
        }

        is Screen.MicrophoneSettings -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            MicrophoneSettingsRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.IslandSettings -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            IslandSettingsRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack,

                navigateToExpandedSizeAndPosition = { navigate(Screen.IslandExpandedSizeAndPosition) },
                navigateToCompactSizeAndPosition = { navigate(Screen.IslandCompactSizeAndPosition) },
                navigateToExpandedCustomize = { navigate(Screen.IslandExpandedCustomize) },
                navigateToCompactCustomize = { navigate(Screen.IslandCompactCustomize) }
            )
        }

        Screen.IslandCompactCustomize -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            IslandCompactCustomizeRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.IslandCompactSizeAndPosition -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            IslandCompactSizeAndPositionRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.IslandExpandedSizeAndPosition -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            IslandExpandedSizeAndPositionRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.IslandExpandedCustomize -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            IslandExpandedCustomizeRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.ProxCardSizeAndPosition -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            ProximityCardSizeAndPositionRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        Screen.ProxCardCustomize -> {
            val factory = viewModelFactory {
                initializer { AppSettingsViewModel(appDataRepository = appDataRepository) }
            }
            val appSettingsViewModel: AppSettingsViewModel = viewModel(factory = factory)
            ProximityCardCustomizeRoute(
                viewModel = appSettingsViewModel,
                navigateBack = navigateBack
            )
        }

        is Screen.OverlaySettings -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            OverlaySettingsRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
                navigateToIslandSettings = { navigate(Screen.IslandSettings) },
                navigateToProxCardSizeAndPosition = { navigate(Screen.ProxCardSizeAndPosition) },
                navigateToProxCardCustomize = { navigate(Screen.ProxCardCustomize) }
            )
        }

        is Screen.ProxConnectSettings -> {
            val device = devices[screen.macAddress] as? AppleDevice ?: return
            val factory = createAppleViewModelFactory(LocalContext.current, device, appDataRepository, recordingRepository, heartRateRepository)
            val appleViewModel: AppleViewModel = viewModel(
                key = "${screen.macAddress.value}:${device.connectionNumber}",
                factory = factory
            )
            ProxConnectSettingsRoute(
                viewModel = appleViewModel,
                navigateBack = navigateBack,
            )
        }
    }
}
