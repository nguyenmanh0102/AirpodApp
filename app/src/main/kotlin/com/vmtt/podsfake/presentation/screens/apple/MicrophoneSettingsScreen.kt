/*
    Pods - màn hình cài đặt micro (Miuix / Liquid Glass).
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
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun MicrophoneSettingsRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val id = ControlCommandIdentifier.MIC_MODE

    MicrophoneSettingsScreen(
        navigateBack = navigateBack,
        selectedMode = state.controlStates[id]?.getOrNull(0)?.toInt() ?: 0,
        onMicrophoneSettingsChanged = {
            viewModel.setControlCommand(id, it)
        }
    )
}

@Composable
fun MicrophoneSettingsScreen(
    navigateBack: (() -> Unit)?,
    selectedMode: Int,
    onMicrophoneSettingsChanged: (Int) -> Unit
) {
    val scrollState = rememberScrollState()

    PodsDeepScaffold(
        title = stringResource(R.string.microphone),
        subtitle = tr(R.string.ui_67e916076d),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            PodsSection(
                title = tr(R.string.ui_8a3278c907),
                description = tr(R.string.ui_8fc57efae1)
            ) {
                PodsChoiceRow(
                    title = stringResource(R.string.microphone_automatic),
                    subtitle = tr(R.string.ui_a299048230),
                    selected = selectedMode == 0,
                    onClick = { onMicrophoneSettingsChanged(0) }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.microphone_always_right),
                    subtitle = tr(R.string.ui_f5086eadc2),
                    selected = selectedMode == 1,
                    onClick = { onMicrophoneSettingsChanged(1) }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.microphone_always_left),
                    subtitle = tr(R.string.ui_00df7048a2),
                    selected = selectedMode == 2,
                    onClick = { onMicrophoneSettingsChanged(2) }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
