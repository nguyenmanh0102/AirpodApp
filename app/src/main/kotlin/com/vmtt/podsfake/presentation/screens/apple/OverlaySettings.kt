/*
    Pods - AirPods companion app for Android
    Màn hình cửa sổ nổi theo hệ giao diện Pods (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun OverlaySettingsRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?,
    navigateToIslandSettings: () -> Unit,
    navigateToProxCardSizeAndPosition: () -> Unit,
    navigateToProxCardCustomize: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    OverlaySettingsScreen(
        navigateBack = navigateBack,
        navigateToIslandSettings = navigateToIslandSettings,
        navigateToProxCardSizeAndPosition = navigateToProxCardSizeAndPosition,
        navigateToProxCardCustomize = navigateToProxCardCustomize,
        islandEnabled = uiState.settings.showIslandPopup,
        onIslandEnabledChanged = { enabled ->
            viewModel.updateSettings { it.copy(showIslandPopup = enabled) }
        },
        proxCardEnabled = uiState.settings.showBottomSheetPopup,
        onProxCardEnabledChanged = { enabled ->
            viewModel.updateSettings { it.copy(showBottomSheetPopup = enabled) }
        }
    )
}

@Composable
fun OverlaySettingsScreen(
    navigateBack: (() -> Unit)?,
    navigateToIslandSettings: () -> Unit,
    navigateToProxCardSizeAndPosition: () -> Unit,
    navigateToProxCardCustomize: () -> Unit,
    islandEnabled: Boolean,
    onIslandEnabledChanged: (Boolean) -> Unit,
    proxCardEnabled: Boolean,
    onProxCardEnabledChanged: (Boolean) -> Unit,
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    // Island + proximity card are overlay windows: without the
    // "draw over other apps" permission they silently never appear,
    // and nothing in the app ever asked for it. Surface it here.
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        canDrawOverlays = Settings.canDrawOverlays(context)
    }
    fun requestOverlayPermission() {
        overlayPermissionLauncher.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.packageName)
            )
        )
    }

    PodsDeepScaffold(
        title = tr(R.string.ui_962c2b10e1),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_be4442c9ca)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            if (!canDrawOverlays) {
                PodsSection(
                    title = tr(R.string.ui_584a5dec2a),
                    description = tr(R.string.ui_f73ddc1fa2)
                ) {
                    PodsPrimaryButton(
                        text = tr(R.string.ui_56c1f867a0),
                        onClick = { requestOverlayPermission() }
                    )
                }
            }

            // Tự cấp quyền root/Shizuku và khởi động lại SystemUI đã
            // chuyển về thẻ Tuỳ chọn nâng cao trong tab Cài đặt, nơi
            // duy nhất theo mức ADB/root của máy; màn hình này chỉ
            // còn tuỳ chỉnh đảo nổi / thẻ kết nối.

            PodsSection(title = tr(R.string.ui_f50e5fbb4e)) {
                PodsToggleRow(
                    title = tr(R.string.ui_c5e1416db2),
                    subtitle = tr(R.string.ui_e8e7f5a303),
                    checked = islandEnabled,
                    onCheckedChange = { enabled ->
                        onIslandEnabledChanged(enabled)
                        if (enabled && !canDrawOverlays) requestOverlayPermission()
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = tr(R.string.ui_62b08f93c6),
                    subtitle = tr(R.string.ui_d2597a5795),
                    checked = proxCardEnabled,
                    onCheckedChange = { enabled ->
                        onProxCardEnabledChanged(enabled)
                        if (enabled && !canDrawOverlays) requestOverlayPermission()
                    }
                )
            }

            // Vị trí duy nhất cho tuỳ chỉnh đảo nổi / thẻ tiệm cận;
            // trước đây các mục này nằm trùng trong Cài đặt ứng dụng.
            PodsSection(title = tr(R.string.ui_9d3635d42d)) {
                PodsRow(
                    title = tr(R.string.ui_5f32099413),
                    subtitle = tr(R.string.ui_e97a8fa70a),
                    onClick = navigateToIslandSettings
                )
            }

            PodsSection(
                title = tr(R.string.ui_62b08f93c6),
                description = tr(R.string.ui_c0511df5b8)
            ) {
                PodsRow(
                    title = tr(R.string.ui_262133d51f),
                    onClick = navigateToProxCardSizeAndPosition
                )
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_0b14e25bba),
                    onClick = navigateToProxCardCustomize
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
