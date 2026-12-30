/*
    Pods - điểm vào màn hình chính 4 tab.
    Màn hình cài đặt gốc chỉ còn dùng cho bản xem trước và chứa toàn
    bộ tuỳ chọn trùng lặp với các tab nên đã loại bỏ; mọi tuỳ chọn
    nay chỉ xuất hiện một nơi duy nhất trong PodsScreen.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.screens.apple

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import com.vmtt.podsfake.core.bluetooth.MacAddress

@Composable
fun AppleSettingsRoute(
    viewModel: AppleViewModel,
    appSettingsViewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?,
    navigateToRename: () -> Unit,
    navigateToHearingProtection: () -> Unit,
    navigateToHearingAid: () -> Unit,
    navigateToLeftLongPress: () -> Unit,
    navigateToRightLongPress: () -> Unit,
    navigateToHeadTracking: () -> Unit,
    navigateToAccessibility: () -> Unit,
    navigateToVersion: () -> Unit,
    navigateToCallControlScreen: (action: String) -> Unit,
    navigateToMicrophoneSettings: () -> Unit,
    navigateToOverlaySettings: () -> Unit,
    navigateToProxConnectSettings: () -> Unit,
    navigateToTransparencyCustomization: () -> Unit,
    navigateToHeartRate: () -> Unit,
    navigateToRecording: () -> Unit,
    macAddress: MacAddress? = null
) {
    val uiState by viewModel.uiState.collectAsState()

    PodsScreen(
        viewModel = viewModel,
        appSettingsViewModel = appSettingsViewModel,
        uiState = uiState,
        setControlCommandInt = { id, value -> viewModel.setControlCommand(id, value) },
        setControlCommandBoolean = { id, value -> viewModel.setControlCommand(id, value) },
        updateSettings = viewModel::updateSettings,
        disconnect = viewModel::disconnect,
        navigateToRename = navigateToRename,
        navigateToHearingProtection = navigateToHearingProtection,
        navigateToHearingAid = navigateToHearingAid,
        navigateToLeftLongPress = navigateToLeftLongPress,
        navigateToRightLongPress = navigateToRightLongPress,
        navigateToHeadTracking = navigateToHeadTracking,
        navigateToAccessibility = navigateToAccessibility,
        navigateToVersion = navigateToVersion,
        navigateToCallControlScreen = navigateToCallControlScreen,
        navigateToMicrophoneSettings = navigateToMicrophoneSettings,
        navigateToOverlaySettings = navigateToOverlaySettings,
        navigateToProxConnectSettings = navigateToProxConnectSettings,
        navigateToTransparencyCustomization = navigateToTransparencyCustomization,
        navigateToHeartRate = navigateToHeartRate,
        navigateToRecording = navigateToRecording,
        macAddress = macAddress
    )
}

/*
    Hàm tương thích: màn hình cài đặt gốc và bản xem trước của nó đã bị
    loại bỏ khi dọn trùng lặp. Hàm rỗng này giữ cho tệp cũ còn sót trên
    repo (data/updates/Updates.kt của bản ghi chú phát hành đã xoá) vẫn
    biên dịch được nếu lần đồng bộ chưa xoá tệp đó; nó không hiển thị
    giao diện nào và không phải màn hình trùng lặp.
*/
@Composable
fun AppleSettingsScreenPreviewMaterial() {
}
