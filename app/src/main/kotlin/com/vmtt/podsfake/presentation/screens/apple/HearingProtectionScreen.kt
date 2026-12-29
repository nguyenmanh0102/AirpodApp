/*
    Pods - AirPods companion app for Android
    Màn hình bảo vệ thính giác theo hệ giao diện Pods (Miuix / Liquid Glass).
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
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun HearingProtectionScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()

    val state = uiState.state

    PodsDeepScaffold(
        title = stringResource(R.string.hearing_protection),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_57aec65d3d)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            if (uiState.vendorIdHook) {
                PodsSection(
                    title = stringResource(R.string.environmental_noise),
                    description = stringResource(R.string.loud_sound_reduction_description)
                ) {
                    PodsToggleRow(
                        title = stringResource(R.string.loud_sound_reduction),
                        checked = state.loudSoundReductionEnabled,
                        onCheckedChange = {
                            viewModel.writeATTCharacteristic(
                                ATTHandle.LOUD_SOUND_REDUCTION,
                                byteArrayOf(if (it) 1.toByte() else 0.toByte())
                            )
                        }
                    )
                }
            }

            PodsSection(
                title = stringResource(R.string.workspace_use),
                description = stringResource(R.string.workspace_use_description)
            ) {
                PodsToggleRow(
                    title = stringResource(R.string.ppe),
                    checked = state.controlStates[ControlCommandIdentifier.PPE_TOGGLE_CONFIG]?.getOrNull(
                        0
                    )?.toInt() == 1,
                    onCheckedChange = {
                        viewModel.setControlCommand(
                            ControlCommandIdentifier.PPE_TOGGLE_CONFIG, it
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
