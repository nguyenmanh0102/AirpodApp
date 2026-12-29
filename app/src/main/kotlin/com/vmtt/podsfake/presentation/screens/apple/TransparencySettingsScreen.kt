/*
    Pods - màn hình tuỳ chỉnh xuyên âm (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr

import android.annotation.SuppressLint
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.att.types.TransparencySettings
import com.vmtt.podsfake.core.bluetooth.att.types.parseTransparencySettingsResponse
import com.vmtt.podsfake.core.bluetooth.att.types.sendTransparencySettings
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlin.math.abs

private const val TAG = "TransparencySettings"

@SuppressLint("DefaultLocale")
@Composable
fun TransparencySettingsScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?,
) {
    val verticalScrollState = rememberScrollState()
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state

    PodsDeepScaffold(
        title = stringResource(R.string.customize_transparency_mode),
        subtitle = tr(R.string.ui_38b154bbba),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
        ) {
            val enabled = rememberSaveable { mutableStateOf(false) }
            val amplificationSliderValue = rememberSaveable { mutableFloatStateOf(0.5f) }
            val balanceSliderValue = rememberSaveable { mutableFloatStateOf(0.5f) }
            val toneSliderValue = rememberSaveable { mutableFloatStateOf(0.5f) }
            val ambientNoiseReductionSliderValue = rememberSaveable { mutableFloatStateOf(0.0f) }
            val conversationBoostEnabled = rememberSaveable { mutableStateOf(false) }
            val eq = rememberSaveable(
                saver = Saver(
                    save = { it.value.toList() },
                    restore = { mutableStateOf(it.toFloatArray()) }
                )
            ) { mutableStateOf(FloatArray(8)) }

            val initialized = rememberSaveable { mutableStateOf(false) }

            val transparencySettings = remember {
                mutableStateOf(
                    TransparencySettings(
                        enabled = enabled.value,
                        leftEQ = eq.value,
                        rightEQ = eq.value,
                        leftAmplification = amplificationSliderValue.floatValue + (0.5f - balanceSliderValue.floatValue) * amplificationSliderValue.floatValue * 2,
                        rightAmplification = amplificationSliderValue.floatValue + (balanceSliderValue.floatValue - 0.5f) * amplificationSliderValue.floatValue * 2,
                        leftTone = toneSliderValue.floatValue,
                        rightTone = toneSliderValue.floatValue,
                        leftConversationBoost = conversationBoostEnabled.value,
                        rightConversationBoost = conversationBoostEnabled.value,
                        leftAmbientNoiseReduction = ambientNoiseReductionSliderValue.floatValue,
                        rightAmbientNoiseReduction = ambientNoiseReductionSliderValue.floatValue,
                        netAmplification = amplificationSliderValue.floatValue,
                        balance = balanceSliderValue.floatValue
                    )
                )
            }

            LaunchedEffect(
                enabled.value,
                amplificationSliderValue.floatValue,
                balanceSliderValue.floatValue,
                toneSliderValue.floatValue,
                conversationBoostEnabled.value,
                ambientNoiseReductionSliderValue.floatValue,
                eq.value
            ) {
                if (!initialized.value) return@LaunchedEffect
                transparencySettings.value = TransparencySettings(
                    enabled = enabled.value,
                    leftEQ = eq.value,
                    rightEQ = eq.value,
                    leftAmplification = amplificationSliderValue.floatValue + if (balanceSliderValue.floatValue < 0) -balanceSliderValue.floatValue else 0f,
                    rightAmplification = amplificationSliderValue.floatValue + if (balanceSliderValue.floatValue > 0) balanceSliderValue.floatValue else 0f,
                    leftTone = toneSliderValue.floatValue,
                    rightTone = toneSliderValue.floatValue,
                    leftConversationBoost = conversationBoostEnabled.value,
                    rightConversationBoost = conversationBoostEnabled.value,
                    leftAmbientNoiseReduction = ambientNoiseReductionSliderValue.floatValue,
                    rightAmbientNoiseReduction = ambientNoiseReductionSliderValue.floatValue,
                    netAmplification = amplificationSliderValue.floatValue,
                    balance = balanceSliderValue.floatValue
                )
                Log.d("TransparencySettings", "Updated settings: ${transparencySettings.value}")
                sendTransparencySettings(viewModel::writeATTCharacteristic, transparencySettings.value)
            }

            LaunchedEffect(state.transparencyData) {
                val parsedSettings = parseTransparencySettingsResponse(data = state.transparencyData) ?: return@LaunchedEffect
                Log.d(TAG, "Initial transparency settings: $parsedSettings")
                enabled.value = parsedSettings.enabled
                amplificationSliderValue.floatValue = parsedSettings.netAmplification
                balanceSliderValue.floatValue = parsedSettings.balance
                toneSliderValue.floatValue = parsedSettings.leftTone
                ambientNoiseReductionSliderValue.floatValue =
                    parsedSettings.leftAmbientNoiseReduction
                conversationBoostEnabled.value = parsedSettings.leftConversationBoost
                if (!eq.value.contentEquals(parsedSettings.leftEQ)) {
                    eq.value = parsedSettings.leftEQ.copyOf()
                }
                initialized.value = true
            }

            if (uiState.vendorIdHook) {
                PodsSection(title = stringResource(R.string.transparency_mode)) {
                    PodsToggleRow(
                        title = stringResource(R.string.transparency_mode),
                        subtitle = stringResource(R.string.customize_transparency_mode_description),
                        checked = enabled.value,
                        onCheckedChange = { enabled.value = it }
                    )
                    PodsDivider()
                    PodsLabeledSlider(
                        label = stringResource(R.string.amplification),
                        valueRange = -1f..1f,
                        value = amplificationSliderValue.floatValue,
                        onValueChange = { amplificationSliderValue.floatValue = it },
                        startImageVector = LocalIcons.current.SpeakerMin,
                        endImageVector = LocalIcons.current.SpeakerMax
                    )
                    PodsLabeledSlider(
                        label = stringResource(R.string.balance),
                        valueRange = -1f..1f,
                        value = balanceSliderValue.floatValue,
                        onValueChange = { balanceSliderValue.floatValue = it },
                        snapPoints = listOf(-1f, 0f, 1f),
                        startLabel = stringResource(R.string.left),
                        endLabel = stringResource(R.string.right)
                    )
                    PodsLabeledSlider(
                        label = stringResource(R.string.tone),
                        valueRange = -1f..1f,
                        value = toneSliderValue.floatValue,
                        onValueChange = { toneSliderValue.floatValue = it },
                        startLabel = stringResource(R.string.darker),
                        endLabel = stringResource(R.string.brighter)
                    )
                    PodsLabeledSlider(
                        label = stringResource(R.string.ambient_noise_reduction),
                        valueRange = 0f..1f,
                        value = ambientNoiseReductionSliderValue.floatValue,
                        onValueChange = { ambientNoiseReductionSliderValue.floatValue = it },
                        startLabel = stringResource(R.string.less),
                        endLabel = stringResource(R.string.more)
                    )
                    PodsDivider()
                    PodsToggleRow(
                        title = stringResource(R.string.conversation_boost),
                        subtitle = stringResource(R.string.conversation_boost_description),
                        checked = conversationBoostEnabled.value,
                        onCheckedChange = { conversationBoostEnabled.value = it }
                    )
                }

                PodsSection(
                    title = stringResource(R.string.equalizer),
                    description = tr(R.string.ui_e88715b2a8)
                ) {
                    for (i in 0 until 8) {
                        val eqValue = remember(eq.value[i]) { mutableFloatStateOf(eq.value[i]) }
                        PodsEqBandRow(
                            band = i + 1,
                            value = eqValue.floatValue,
                            onValueChange = { newVal ->
                                eqValue.floatValue = newVal
                                val newEQ = eq.value.copyOf()
                                newEQ[i] = eqValue.floatValue
                                eq.value = newEQ
                            }
                        )
                    }
                }
            } else {
                PodsSection(title = stringResource(R.string.transparency_mode)) {
                    Text(
                        text = tr(R.string.ui_27cdab4f1d),
                        fontSize = 15.sp,
                        color = podsPalette().textSecondary,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Thanh trượt Pods có nhãn hai đầu và điểm hít (snap) như bản gốc. */
@Composable
private fun PodsLabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    snapPoints: List<Float> = emptyList(),
    startLabel: String? = null,
    endLabel: String? = null,
    startImageVector: ImageVector? = null,
    endImageVector: ImageVector? = null
) {
    val palette = podsPalette()
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (startImageVector != null) {
                Icon(startImageVector, contentDescription = startLabel, tint = palette.textSecondary)
            } else if (!startLabel.isNullOrBlank()) {
                Text(startLabel, fontSize = 12.sp, color = palette.textSecondary)
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { raw ->
                    val snapped = snapPoints.minByOrNull { abs(it - raw) }
                        ?.takeIf { abs(it - raw) <= 0.05f * (valueRange.endInclusive - valueRange.start) }
                    onValueChange(snapped ?: raw)
                },
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = if (palette.isGlass) PodsColors.PulsePink else PodsColors.MiuixBlue,
                    inactiveTrackColor = palette.switchOffTrack
                )
            )
            if (endImageVector != null) {
                Icon(endImageVector, contentDescription = endLabel, tint = palette.textSecondary)
            } else if (!endLabel.isNullOrBlank()) {
                Text(endLabel, fontSize = 12.sp, color = palette.textSecondary)
            }
        }
    }
}

@SuppressLint("DefaultLocale")
@Composable
private fun PodsEqBandRow(
    band: Int,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    val palette = podsPalette()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Text(
            text = stringResource(R.string.band_label, band),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            value = value.coerceIn(0f, 100f),
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = if (palette.isGlass) PodsColors.PulsePink else PodsColors.MiuixBlue,
                inactiveTrackColor = palette.switchOffTrack
            )
        )
        Text(
            text = String.format(PodsStrings.locale(), "%.0f", value),
            fontSize = 12.sp,
            color = palette.textSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp)
        )
    }
}
