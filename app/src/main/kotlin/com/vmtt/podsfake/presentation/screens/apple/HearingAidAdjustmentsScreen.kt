/*
    Pods - AirPods companion app for Android
    Màn hình điều chỉnh trợ thính theo hệ giao diện Pods (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
import com.vmtt.podsfake.core.bluetooth.att.types.HearingAidSettings
import com.vmtt.podsfake.core.bluetooth.att.types.parseHearingAidSettingsResponse
import com.vmtt.podsfake.core.bluetooth.att.types.sendHearingAidSettings
import com.vmtt.podsfake.presentation.components.primitives.StyledSlider
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlinx.coroutines.delay

private const val TAG = "HearingAidAdjustments"

@Composable
fun HearingAidAdjustmentsScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val verticalScrollState = rememberScrollState()
    val uiState by viewModel.uiState.collectAsState()

    val state = uiState.state

    // Cùng cơ chế lưu bền vững theo thiết bị như Xuyên âm:
    // mức đã lưu hiện ngay khi mở lại, dữ liệu ATT dội lại không
    // ghi đè mức vừa chỉnh, và không gửi mặc định trước khi đọc
    // được trạng thái thật lần đầu.
    val savedSettings = remember {
        viewModel.loadHearingAidCustomization()
    }
    val amplificationSliderValue = rememberSaveable {
        mutableFloatStateOf(savedSettings?.netAmplification ?: 0f)
    }
    val balanceSliderValue = rememberSaveable {
        mutableFloatStateOf(savedSettings?.balance ?: 0f)
    }
    val toneSliderValue = rememberSaveable {
        mutableFloatStateOf(savedSettings?.leftTone ?: 0f)
    }
    val ambientNoiseReductionSliderValue = rememberSaveable {
        mutableFloatStateOf(
            savedSettings?.leftAmbientNoiseReduction ?: 0f
        )
    }
    val conversationBoostEnabled = rememberSaveable {
        mutableStateOf(savedSettings?.leftConversationBoost ?: false)
    }
    val leftEQ = rememberSaveable {
        mutableStateOf(savedSettings?.leftEQ?.copyOf() ?: FloatArray(8))
    }
    val rightEQ = rememberSaveable {
        mutableStateOf(savedSettings?.rightEQ?.copyOf() ?: FloatArray(8))
    }
    val ownVoiceAmplification = rememberSaveable {
        mutableFloatStateOf(savedSettings?.ownVoiceAmplification ?: 0f)
    }
    val deviceStateLoaded = rememberSaveable {
        mutableStateOf(savedSettings != null)
    }
    val attStateSeen = remember { mutableStateOf(false) }
    val userEdited = remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        viewModel.observeATTCharacteristic(ATTHandle.HEARING_AID)

        onDispose {
            viewModel.stopObservingATTCharacteristic()
        }
    }

    fun buildSettings(
        amplificationValue: Float = amplificationSliderValue.floatValue,
        balanceValue: Float = balanceSliderValue.floatValue,
        toneValue: Float = toneSliderValue.floatValue,
        ambientValue: Float =
            ambientNoiseReductionSliderValue.floatValue,
        conversationValue: Boolean = conversationBoostEnabled.value,
        ownVoiceValue: Float = ownVoiceAmplification.floatValue,
        leftEqValue: FloatArray = leftEQ.value,
        rightEqValue: FloatArray = rightEQ.value,
    ): HearingAidSettings {
        val amplification = amplificationValue.coerceIn(-1f, 1f)
        val balance = balanceValue.coerceIn(-1f, 1f)
        return HearingAidSettings(
            leftEQ = leftEqValue.copyOf(),
            rightEQ = rightEqValue.copyOf(),
            leftAmplification = (amplification - balance / 2f)
                .coerceIn(-1f, 1f),
            rightAmplification = (amplification + balance / 2f)
                .coerceIn(-1f, 1f),
            leftTone = toneValue.coerceIn(-1f, 1f),
            rightTone = toneValue.coerceIn(-1f, 1f),
            leftConversationBoost = conversationValue,
            rightConversationBoost = conversationValue,
            leftAmbientNoiseReduction = ambientValue.coerceIn(0f, 1f),
            rightAmbientNoiseReduction = ambientValue.coerceIn(0f, 1f),
            netAmplification = amplification,
            balance = balance,
            ownVoiceAmplification = ownVoiceValue,
        )
    }

    fun applyImmediately(
        amplificationValue: Float = amplificationSliderValue.floatValue,
        balanceValue: Float = balanceSliderValue.floatValue,
        toneValue: Float = toneSliderValue.floatValue,
        ambientValue: Float =
            ambientNoiseReductionSliderValue.floatValue,
        conversationValue: Boolean = conversationBoostEnabled.value,
    ) {
        if (!deviceStateLoaded.value) return
        userEdited.value = true
        val settings = buildSettings(
            amplificationValue = amplificationValue,
            balanceValue = balanceValue,
            toneValue = toneValue,
            ambientValue = ambientValue,
            conversationValue = conversationValue,
        )
        viewModel.saveHearingAidCustomization(settings)
        Log.d(TAG, "Saved and applied immediately: $settings")
        sendHearingAidSettings(
            state.hearingAidData,
            settings,
            viewModel::writeATTCharacteristic,
        )
    }

    LaunchedEffect(state.hearingAidData) {
        val parsed = parseHearingAidSettingsResponse(
            state.hearingAidData,
        ) ?: return@LaunchedEffect
        if (attStateSeen.value) return@LaunchedEffect
        attStateSeen.value = true
        if (savedSettings == null && !userEdited.value) {
            amplificationSliderValue.floatValue = parsed.netAmplification
            balanceSliderValue.floatValue = parsed.balance
            toneSliderValue.floatValue = parsed.leftTone
            ambientNoiseReductionSliderValue.floatValue =
                parsed.leftAmbientNoiseReduction
            conversationBoostEnabled.value = parsed.leftConversationBoost
            leftEQ.value = parsed.leftEQ.copyOf()
            rightEQ.value = parsed.rightEQ.copyOf()
            ownVoiceAmplification.floatValue =
                parsed.ownVoiceAmplification
        } else if (!userEdited.value && savedSettings != null) {
            sendHearingAidSettings(
                state.hearingAidData,
                buildSettings(),
                viewModel::writeATTCharacteristic,
            )
        }
        deviceStateLoaded.value = true
    }

    LaunchedEffect(Unit) {
        if (savedSettings == null) {
            delay(2_500)
            deviceStateLoaded.value = true
        }
    }

    PodsDeepScaffold(
        title = stringResource(R.string.adjustments),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_73056a11d6)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            PodsSection(title = tr(R.string.ui_94c999f9d9)) {
                StyledSlider(
                    label = stringResource(R.string.amplification),
                    valueRange = -1f..1f,
                    value = amplificationSliderValue.floatValue,
                    enabled = deviceStateLoaded.value,
                    onValueChange = {
                        amplificationSliderValue.floatValue = it
                        applyImmediately(amplificationValue = it)
                    },
                    startImageVector = LocalIcons.current.SpeakerMin,
                    endImageVector = LocalIcons.current.SpeakerMax,
                    independent = true,
                )
                PodsDivider()
                PodsToggleRow(
                    title = stringResource(R.string.swipe_to_control_amplification),
                    subtitle = stringResource(R.string.swipe_amplification_description),
                    checked = state.controlStates[ControlCommandIdentifier.HPS_GAIN_SWIPE]?.getOrNull(0) == 0x01.toByte(),
                    onCheckedChange = { viewModel.setControlCommand(ControlCommandIdentifier.HPS_GAIN_SWIPE, it) }
                )
            }

            PodsSection(title = tr(R.string.ui_2d363eb2a7)) {
                StyledSlider(
                    label = stringResource(R.string.balance),
                    valueRange = -1f..1f,
                    value = balanceSliderValue.floatValue,
                    enabled = deviceStateLoaded.value,
                    onValueChange = {
                        balanceSliderValue.floatValue = it
                        applyImmediately(balanceValue = it)
                    },
                    snapPoints = listOf(-1f, 0f, 1f),
                    startLabel = stringResource(R.string.left),
                    endLabel = stringResource(R.string.right),
                    independent = true,
                )
                PodsDivider()
                StyledSlider(
                    label = stringResource(R.string.tone),
                    valueRange = -1f..1f,
                    value = toneSliderValue.floatValue,
                    enabled = deviceStateLoaded.value,
                    onValueChange = {
                        toneSliderValue.floatValue = it
                        applyImmediately(toneValue = it)
                    },
                    startLabel = stringResource(R.string.darker),
                    endLabel = stringResource(R.string.brighter),
                    independent = true,
                )
            }

            PodsSection(title = tr(R.string.ui_2335431391)) {
                StyledSlider(
                    label = stringResource(R.string.ambient_noise_reduction),
                    valueRange = 0f..1f,
                    value = ambientNoiseReductionSliderValue.floatValue,
                    enabled = deviceStateLoaded.value,
                    onValueChange = {
                        ambientNoiseReductionSliderValue.floatValue = it
                        applyImmediately(ambientValue = it)
                    },
                    startLabel = stringResource(R.string.less),
                    endLabel = stringResource(R.string.more),
                    independent = true,
                )
                PodsDivider()
                PodsToggleRow(
                    title = stringResource(R.string.conversation_boost),
                    subtitle = stringResource(R.string.conversation_boost_description),
                    checked = conversationBoostEnabled.value,
                    enabled = deviceStateLoaded.value,
                    onCheckedChange = {
                        conversationBoostEnabled.value = it
                        applyImmediately(conversationValue = it)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
