/*
    Pods - AirPods companion app for Android
    Màn hình trợ năng theo hệ giao diện Pods (Miuix / Liquid Glass).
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.debounce
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.devices.AirPodsSpecs
import com.vmtt.podsfake.core.devices.BaseCapability
import com.vmtt.podsfake.presentation.components.primitives.StyledSlider
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AccessibilitySettingsScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?,
    navigateToTransparencyCustomization: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    val state = uiState.state
    val metadata = uiState.metadata

    val hearingAidEnabled =
        state.controlStates[ControlCommandIdentifier.HEARING_AID]?.getOrNull(
            1
        )
            ?.toInt() == 1 && state.controlStates[ControlCommandIdentifier.HEARING_AID]?.getOrNull(
            0
        )?.toInt() == 1

    val pressSpeedOptions = mapOf(
        0.toByte() to stringResource(R.string.default_option),
        1.toByte() to stringResource(R.string.slower),
        2.toByte() to stringResource(R.string.slowest)
    )

    val selectedPressSpeedValue =
        state.controlStates[ControlCommandIdentifier.DOUBLE_CLICK_INTERVAL]?.getOrNull(
            0
        )
    var selectedPressSpeed by remember {
        mutableStateOf(
            pressSpeedOptions[selectedPressSpeedValue] ?: pressSpeedOptions[0]
        )
    }

    val pressAndHoldDurationOptions = mapOf(
        0.toByte() to stringResource(R.string.default_option),
        1.toByte() to stringResource(R.string.slower),
        2.toByte() to stringResource(R.string.slowest)
    )

    val selectedPressAndHoldDurationValue =
        state.controlStates[ControlCommandIdentifier.CLICK_HOLD_INTERVAL]?.getOrNull(
            0
        )
    var selectedPressAndHoldDuration by remember {
        mutableStateOf(
            pressAndHoldDurationOptions[selectedPressAndHoldDurationValue]
                ?: pressAndHoldDurationOptions[0]
        )
    }

    val volumeSwipeSpeedOptions = mapOf(
        1.toByte() to stringResource(R.string.default_option),
        2.toByte() to stringResource(R.string.longer),
        3.toByte() to stringResource(R.string.longest)
    )
    val selectedVolumeSwipeSpeedValue =
        state.controlStates[ControlCommandIdentifier.VOLUME_SWIPE_INTERVAL]?.getOrNull(
            0
        )
    var selectedVolumeSwipeSpeed by remember {
        mutableStateOf(
            volumeSwipeSpeedOptions[selectedVolumeSwipeSpeedValue]
                ?: volumeSwipeSpeedOptions[1]
        )
    }

    val toneVolumeValue = remember { mutableFloatStateOf(state.controlStates[ControlCommandIdentifier.CHIME_VOLUME]?.getOrNull(0)?.toFloat() ?: 75f) }

    LaunchedEffect(toneVolumeValue) {
        snapshotFlow {
            toneVolumeValue.floatValue
        }
            .debounce(100.milliseconds)
            .collect {
                viewModel.setControlCommand(
                    ControlCommandIdentifier.CHIME_VOLUME,
                    byteArrayOf(it.toInt().toByte(), 0x50)
                )
            }
    }

    PodsDeepScaffold(
        title = stringResource(R.string.accessibility),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_328742cf9f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            PodsSection(
                title = stringResource(R.string.press_speed),
                description = stringResource(R.string.press_speed_description)
            ) {
                pressSpeedOptions.forEach { (value, label) ->
                    PodsChoiceRow(
                        title = label,
                        selected = selectedPressSpeed == label,
                        onClick = {
                            selectedPressSpeed = label

                            viewModel.setControlCommand(
                                identifier = ControlCommandIdentifier.DOUBLE_CLICK_INTERVAL,
                                value = value
                            )
                        }
                    )
                }
            }

            PodsSection(
                title = stringResource(R.string.press_and_hold_duration),
                description = stringResource(R.string.press_and_hold_duration_description)
            ) {
                pressAndHoldDurationOptions.forEach { (value, label) ->
                    PodsChoiceRow(
                        title = label,
                        selected = selectedPressAndHoldDuration == label,
                        onClick = {
                            selectedPressAndHoldDuration = label

                            viewModel.setControlCommand(
                                identifier = ControlCommandIdentifier.CLICK_HOLD_INTERVAL,
                                value = value
                            )
                        }
                    )
                }
            }

            PodsSection(
                title = stringResource(R.string.listening_mode),
                description = stringResource(R.string.noise_cancellation_single_airpod_description)
            ) {
                PodsToggleRow(
                    title = stringResource(R.string.noise_cancellation_single_airpod),
                    checked = state.controlStates[ControlCommandIdentifier.ONE_BUD_ANC_MODE]?.getOrNull(
                        0
                    ) == 0x01.toByte(),
                    onCheckedChange = {
                        viewModel.setControlCommand(
                            ControlCommandIdentifier.ONE_BUD_ANC_MODE, it
                        )
                    }
                )
            }

            if (!hearingAidEnabled && uiState.vendorIdHook) {
                PodsSection(title = tr(R.string.ui_5041cc9b46)) {
                    PodsRow(
                        title = stringResource(R.string.customize_transparency_mode),
                        subtitle = tr(R.string.ui_41528fc302),
                        onClick = navigateToTransparencyCustomization
                    )
                }
            }

            PodsSection(title = stringResource(R.string.tone_volume)) {
                StyledSlider(
                    label = stringResource(R.string.tone_volume),
                    description = if (toneVolumeValue.floatValue > 80f) {
                        tr(R.string.ui_cb74ab0d70)
                    } else {
                        stringResource(R.string.tone_volume_description)
                    },
                    value = toneVolumeValue.floatValue,
                    onValueChange = {
                        toneVolumeValue.floatValue = it
                    },
                    valueRange = 15f..100f,
                    snapPoints = listOf(80f),
                    startImageVector = LocalIcons.current.SpeakerMin,
                    endImageVector = LocalIcons.current.SpeakerMax,
                    independent = true,
                )
            }

            if (AirPodsSpecs.getSpec(metadata.model).baseCapabilities.contains(BaseCapability.SWIPE_FOR_VOLUME)) {
                val volumeSwipeEnabled =
                    state.controlStates[ControlCommandIdentifier.VOLUME_SWIPE_MODE]?.getOrNull(
                        0
                    )?.toInt() == 0x01

                PodsSection(
                    title = stringResource(R.string.volume_control),
                    description = stringResource(R.string.volume_control_description)
                ) {
                    PodsToggleRow(
                        title = stringResource(R.string.volume_control),
                        checked = volumeSwipeEnabled,
                        onCheckedChange = {
                            viewModel.setControlCommand(
                                ControlCommandIdentifier.VOLUME_SWIPE_MODE, it
                            )
                        }
                    )
                }

                PodsSection(
                    title = stringResource(R.string.volume_swipe_speed),
                    description = stringResource(R.string.volume_swipe_speed_description)
                ) {
                    volumeSwipeSpeedOptions.forEach { (value, label) ->
                        PodsChoiceRow(
                            title = label,
                            selected = selectedVolumeSwipeSpeed == label,
                            onClick = {
                                selectedVolumeSwipeSpeed = label

                                viewModel.setControlCommand(
                                    identifier = ControlCommandIdentifier.VOLUME_SWIPE_INTERVAL,
                                    value = value
                                )
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
