/*
    Pods - lối vào tab Kích thước và vị trí của trình chỉnh
    Thẻ kết nối gần hai tab, vừa chỉnh vừa xem thẻ phía dưới.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.settings.proxcard

import androidx.compose.runtime.Composable
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun ProximityCardSizeAndPositionRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?
) {
    ProximityCardEditorRoute(
        viewModel = viewModel,
        navigateBack = navigateBack,
        initialTab = ProximityCardEditorTab.SIZE_AND_POSITION
    )
}
