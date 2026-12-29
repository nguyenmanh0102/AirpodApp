/*
    Pods - màn hình cài đặt độc lập chỉ dùng khi chưa nhận diện
    được AirPods (trang chờ kết nối). Khi đã kết nối, toàn bộ cài
    đặt nằm ngay trong tab Cài đặt, dùng chung các khối dưới đây để
    không trùng lặp. Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.screens.settings
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.FindDeviceGuide
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsFindDeviceCard
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun AppSettingsScreen(
    viewModel: AppSettingsViewModel = viewModel(),
    navigateBack: (() -> Unit)?
) {
    PodsDeepScaffold(
        title = stringResource(R.string.settings),
        subtitle = tr(R.string.ui_470dd33713),
        navigateBack = navigateBack
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "find_device") {
                PodsFindDeviceCard(
                    deviceName = null,
                    macAddress = null,
                    isApple = true,
                    connected = false,
                    guide = FindDeviceGuide.AIRPODS,
                )
            }
            item(key = "app") {
                PodsApplicationSettingsGroup(viewModel)
            }
            item(key = "advanced") {
                PodsAdvancedOptionsGroup()
            }
            item(key = "info") {
                PodsDeviceInfoVersionGroup()
            }
            item(key = "reset") {
                PodsResetAppSettingsGroup(viewModel)
            }
            item(key = "bottom") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
