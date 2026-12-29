/*
    Pods - AirPods companion app for Android
    Màn hình cập nhật kết quả kiểm tra thính lực theo hệ giao diện Pods
    (Miuix / Liquid Glass). Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
import com.vmtt.podsfake.core.bluetooth.att.types.HearingAidSettings
import com.vmtt.podsfake.core.bluetooth.att.types.parseHearingAidSettingsResponse
import com.vmtt.podsfake.core.bluetooth.att.types.sendHearingAidSettings
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.viewmodel.AppleUiState
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "UpdateHearingTestScreen"

@Composable
fun UpdateHearingTestRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()

    UpdateHearingTestScreen(
        uiState = uiState,
        navigateBack = navigateBack,
        setATTCharacteristicValue = viewModel::writeATTCharacteristic
    )
}

@Composable
fun UpdateHearingTestScreen(
    uiState: AppleUiState,
    navigateBack: (() -> Unit)?,
    setATTCharacteristicValue: (ATTHandle, ByteArray) -> Unit
) {
    val state = uiState.state
    val palette = podsPalette()

    val verticalScrollState = rememberScrollState()

    val tone = rememberSaveable { mutableFloatStateOf(0.5f) }
    val ambientNoiseReduction = rememberSaveable { mutableFloatStateOf(0.0f) }
    val ownVoiceAmplification = rememberSaveable { mutableFloatStateOf(0.5f) }
    val leftAmplification = rememberSaveable { mutableFloatStateOf(0.5f) }
    val rightAmplification = rememberSaveable { mutableFloatStateOf(0.5f) }
    val conversationBoostEnabled = rememberSaveable { mutableStateOf(false) }
    val leftEQ = rememberSaveable(
        saver = Saver(
            save = { it.value.toList() },
            restore = { mutableStateOf(it.toFloatArray()) }
        )
    ) {
        mutableStateOf(FloatArray(8))
    }
    val rightEQ = rememberSaveable(
        saver = Saver(
            save = { it.value.toList() },
            restore = { mutableStateOf(it.toFloatArray()) }
        )
    ) {
        mutableStateOf(FloatArray(8))
    }

    val initialized = rememberSaveable { mutableStateOf(false) }

    val hearingAidSettings = remember {
        mutableStateOf(
            HearingAidSettings(
                leftEQ = leftEQ.value,
                rightEQ = rightEQ.value,
                leftAmplification = leftAmplification.floatValue,
                rightAmplification = rightAmplification.floatValue,
                leftTone = tone.floatValue,
                rightTone = tone.floatValue,
                leftConversationBoost = conversationBoostEnabled.value,
                rightConversationBoost = conversationBoostEnabled.value,
                leftAmbientNoiseReduction = ambientNoiseReduction.floatValue,
                rightAmbientNoiseReduction = ambientNoiseReduction.floatValue,
                netAmplification = leftAmplification.floatValue + rightAmplification.floatValue / 2,
                balance = 0.5f + (rightAmplification.floatValue - leftAmplification.floatValue) / 2,
                ownVoiceAmplification = ownVoiceAmplification.floatValue
            )
        )
    }

    LaunchedEffect(state.hearingAidData) {
        val parsed = parseHearingAidSettingsResponse(state.hearingAidData)
        if (parsed != null) {
            leftEQ.value = parsed.leftEQ.copyOf()
            rightEQ.value = parsed.rightEQ.copyOf()
            conversationBoostEnabled.value = parsed.leftConversationBoost
            tone.floatValue = parsed.leftTone
            ambientNoiseReduction.floatValue = parsed.leftAmbientNoiseReduction
            ownVoiceAmplification.floatValue = parsed.ownVoiceAmplification
            leftAmplification.floatValue = parsed.leftAmplification
            rightAmplification.floatValue = parsed.rightAmplification
            initialized.value = true
            Log.d(TAG, "Updated hearing aid settings from notification")
        } else {
            Log.w(TAG, "Failed to parse hearing aid settings from notification")
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow {
            if (!initialized.value) return@snapshotFlow null

            HearingAidSettings(
                leftEQ = leftEQ.value,
                rightEQ = rightEQ.value,
                leftAmplification = leftAmplification.floatValue,
                rightAmplification = rightAmplification.floatValue,
                leftTone = tone.floatValue,
                rightTone = tone.floatValue,
                leftConversationBoost = conversationBoostEnabled.value,
                rightConversationBoost = conversationBoostEnabled.value,
                leftAmbientNoiseReduction = ambientNoiseReduction.floatValue,
                rightAmbientNoiseReduction = ambientNoiseReduction.floatValue,
                netAmplification = leftAmplification.floatValue + rightAmplification.floatValue / 2f,
                balance = 0.5f + (rightAmplification.floatValue - leftAmplification.floatValue) / 2f,
                ownVoiceAmplification = ownVoiceAmplification.floatValue
            )
        }
            .filterNotNull()
            .debounce(300.milliseconds)
            .collect { settings ->
                hearingAidSettings.value = settings
                Log.d(TAG, "Updated settings: $settings")
                sendHearingAidSettings(state.hearingAidData, settings, setATTCharacteristicValue)
            }
    }

    val frequencies =
        listOf("250Hz", "500Hz", "1kHz", "2kHz", "3kHz", "4kHz", "6kHz", "8kHz")

    PodsDeepScaffold(
        title = stringResource(R.string.update_hearing_test),
        navigateBack = navigateBack,
        subtitle = stringResource(R.string.hearing_test_value_instruction)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            PodsSection(
                title = tr(R.string.ui_803f324d3a),
                description = tr(R.string.ui_d174a17634)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Spacer(modifier = Modifier.width(60.dp))
                    Text(
                        text = stringResource(R.string.left),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.right),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                frequencies.forEachIndexed { index, freq ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = freq,
                            modifier = Modifier.width(60.dp),
                            textAlign = TextAlign.End,
                            fontSize = 13.sp,
                            color = palette.textSecondary
                        )
                        PodsEqValueField(
                            value = leftEQ.value[index].toString(),
                            onValueChange = { newValue ->
                                val parsed = newValue.toFloatOrNull()
                                if (parsed != null) {
                                    val newArray = leftEQ.value.copyOf()
                                    newArray[index] = parsed
                                    leftEQ.value = newArray
                                    Log.d(TAG, "Left EQ updated at index $index to $parsed")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PodsEqValueField(
                            value = rightEQ.value[index].toString(),
                            onValueChange = { newValue ->
                                val parsed = newValue.toFloatOrNull()
                                if (parsed != null) {
                                    val newArray = rightEQ.value.copyOf()
                                    newArray[index] = parsed
                                    rightEQ.value = newArray
                                    Log.d(TAG, "Right EQ updated at index $index to $parsed")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (index < frequencies.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Ô nhập giá trị EQ dạng viên nang Pods, giữ nguyên cách nhập số thập phân. */
@Composable
private fun PodsEqValueField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = podsPalette()
    val corner = podsCornerDp(scale = 0.5f, miuixDp = 14f)
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.pillTrack)
            .then(
                if (palette.isGlass) Modifier.border(1.dp, palette.cardBorder, shape)
                else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 14.sp,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(palette.switchCheckedTrack),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Preview(name = "Pods")
@Composable
fun UpdateHearingTestScreenPreviewPods() {
    UpdateHearingTestScreen(
        uiState = AppleUiState(),
        navigateBack = null,
        setATTCharacteristicValue = { _, _ -> }
    )
}
