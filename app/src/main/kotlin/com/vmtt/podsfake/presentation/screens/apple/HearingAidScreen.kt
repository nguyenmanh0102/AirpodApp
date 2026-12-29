/*
    Pods - AirPods companion app for Android
    Màn hình trợ thính theo hệ giao diện Pods (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import android.annotation.SuppressLint
import android.util.Log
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.att.types.parseTransparencySettingsResponse
import com.vmtt.podsfake.core.bluetooth.att.types.sendTransparencySettings
import com.vmtt.podsfake.presentation.components.primitives.StyledConfirmationDialog
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

private const val TAG = "HearingAidScreen"

@SuppressLint("DefaultLocale")
@Composable
fun HearingAidScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?,
    navigateToHearingAidAdjustments: () -> Unit,
    navigateToHearingTest: () -> Unit
) {
    val verticalScrollState = rememberScrollState()
    val backdrop = rememberLayerBackdrop()

    val showDialog = remember { mutableStateOf(false) }
    val initialLoad = remember { mutableStateOf(true) }

    val uiState by viewModel.uiState.collectAsState()

    val state = uiState.state

    val hearingAidEnabled = remember {
        val aidStatus = state.controlStates[ControlCommandIdentifier.HEARING_AID]
        val assistStatus = state.controlStates[ControlCommandIdentifier.HEARING_ASSIST_CONFIG]
        mutableStateOf((aidStatus?.getOrNull(1) == 0x01.toByte()) && (assistStatus?.getOrNull(0) == 0x01.toByte()))
    }

    LaunchedEffect(hearingAidEnabled.value) {
        if (hearingAidEnabled.value && !initialLoad.value) {
            showDialog.value = true
        } else if (!hearingAidEnabled.value && !initialLoad.value) {
            viewModel.setControlCommand(ControlCommandIdentifier.HEARING_AID, byteArrayOf(0x01, 0x02))
            viewModel.setControlCommand(ControlCommandIdentifier.HEARING_ASSIST_CONFIG, 0x02.toByte())
            hearingAidEnabled.value = false
        }
        initialLoad.value = false
    }

    PodsDeepScaffold(
        title = stringResource(R.string.hearing_aid),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_e41a066df7)
    ) {
        Column(
            modifier = Modifier
                .layerBackdrop(backdrop)
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            PodsSection(
                title = stringResource(R.string.hearing_aid),
                description = stringResource(R.string.hearing_aid_description)
            ) {
                PodsToggleRow(
                    title = stringResource(R.string.hearing_aid),
                    subtitle = if (hearingAidEnabled.value) tr(R.string.ui_9ee3f8028f) else tr(R.string.ui_9e1f613d13),
                    checked = hearingAidEnabled.value,
                    onCheckedChange = { hearingAidEnabled.value = it }
                )
                PodsDivider()
                PodsRow(
                    title = stringResource(R.string.adjustments),
                    subtitle = tr(R.string.ui_f8bd9068b1),
                    onClick = navigateToHearingAidAdjustments
                )
            }

            PodsSection(title = tr(R.string.ui_180bf4db4a)) {
                PodsRow(
                    title = stringResource(R.string.update_hearing_test),
                    subtitle = tr(R.string.ui_37e3f44c61),
                    onClick = navigateToHearingTest
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    StyledConfirmationDialog(
        showDialog = showDialog,
        title = tr(R.string.ui_f38223a3c1),
        message = tr(R.string.ui_7161f9e387),
        confirmText = tr(R.string.ui_1994d0fa68),
        dismissText = tr(R.string.ui_33639e921b),
        onConfirm = {
            showDialog.value = false
            val enrolled = state.controlStates[ControlCommandIdentifier.HEARING_AID]?.getOrNull(0) == 0x01.toByte()
            if (!enrolled) {
                viewModel.setControlCommand(ControlCommandIdentifier.HEARING_AID, byteArrayOf(0x01, 0x01))
            } else {
                viewModel.setControlCommand(ControlCommandIdentifier.HEARING_AID, byteArrayOf(0x01, 0x01))
            }
            viewModel.setControlCommand(ControlCommandIdentifier.HEARING_ASSIST_CONFIG, 0x01.toByte())
            hearingAidEnabled.value = true
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (state.hearingAidData.isEmpty()) {
                        Log.w(TAG, "read failed")
                        return@launch
                    }
                    val parsed = parseTransparencySettingsResponse(state.hearingAidData)
                    if (parsed == null) {
                        Log.w(TAG, "hearingaid parse failed")
                        return@launch
                    }
                    val disabledSettings = parsed.copy(enabled = false)
                    sendTransparencySettings(viewModel::writeATTCharacteristic, disabledSettings)
                } catch (e: Exception) {
                    Log.e(TAG, "Error disabling hearingaid: ${e.message}")
                }
            }
        },
        onDismiss = {
            hearingAidEnabled.value = false
            showDialog.value = false
        },
        backdrop = backdrop
    )
}
