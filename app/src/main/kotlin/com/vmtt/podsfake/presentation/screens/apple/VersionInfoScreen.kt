/*
    Pods - AirPods companion app for Android
    Màn hình phiên bản theo hệ giao diện Pods (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun VersionScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()

    val metadata = uiState.metadata

    PodsDeepScaffold(
        title = stringResource(R.string.version),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_957b26aabf)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            PodsSection(title = stringResource(R.string.version)) {
                PodsRow(
                    title = stringResource(R.string.version) + " 1",
                    subtitle = metadata.version1
                )
                PodsDivider()
                PodsRow(
                    title = stringResource(R.string.version) + " 2",
                    subtitle = metadata.version2
                )
                PodsDivider()
                PodsRow(
                    title = stringResource(R.string.version) + " 3",
                    subtitle = metadata.version3
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
