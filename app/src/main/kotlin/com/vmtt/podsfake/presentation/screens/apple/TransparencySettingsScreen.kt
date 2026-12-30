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
import androidx.compose.runtime.DisposableEffect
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
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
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
import kotlinx.coroutines.delay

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
            // Mức đã lưu theo thiết bị là nguồn hiển thị đầu tiên.
            // Nếu chưa từng lưu, chờ dữ liệu thật từ tai nghe rồi
            // mới cho chỉnh/gửi, tránh lấy mặc định 0,5 ghi đè lên
            // cấu hình thật. Đóng/mở popup không còn khôi phục
            // mặc định vì mỗi lần chạm/kéo đều lưu ngay.
            val savedSettings = remember {
                viewModel.loadTransparencyCustomization()
            }
            val enabled = rememberSaveable {
                mutableStateOf(savedSettings?.enabled ?: false)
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
                mutableStateOf(
                    savedSettings?.leftConversationBoost ?: false
                )
            }
            val eq = rememberSaveable(
                saver = Saver(
                    save = { it.value.toList() },
                    restore = { mutableStateOf(it.toFloatArray()) }
                )
            ) {
                mutableStateOf(
                    savedSettings?.leftEQ?.copyOf() ?: FloatArray(8)
                )
            }
            val ownVoiceAmplification = rememberSaveable {
                mutableFloatStateOf(
                    savedSettings?.ownVoiceAmplification ?: 0f
                )
            }
            val hasOwnVoice = rememberSaveable {
                mutableStateOf(savedSettings?.ownVoiceAmplification != null)
            }

            val deviceStateLoaded = rememberSaveable {
                mutableStateOf(savedSettings != null)
            }
            val attStateSeen = remember { mutableStateOf(false) }
            val userEdited = remember { mutableStateOf(false) }

            fun buildSettings(
                enabledValue: Boolean = enabled.value,
                amplificationValue: Float =
                    amplificationSliderValue.floatValue,
                balanceValue: Float = balanceSliderValue.floatValue,
                toneValue: Float = toneSliderValue.floatValue,
                ambientValue: Float =
                    ambientNoiseReductionSliderValue.floatValue,
                conversationValue: Boolean =
                    conversationBoostEnabled.value,
                eqValue: FloatArray = eq.value,
            ): TransparencySettings {
                val amplification = amplificationValue.coerceIn(-1f, 1f)
                val balance = balanceValue.coerceIn(-1f, 1f)
                return TransparencySettings(
                    enabled = enabledValue,
                    leftEQ = eqValue.copyOf(),
                    rightEQ = eqValue.copyOf(),
                    // Công thức này là nghịch đảo đúng của cách đọc:
                    // net = (trái + phải) / 2,
                    // balance = phải - trái.
                    leftAmplification = (amplification - balance / 2f)
                        .coerceIn(-1f, 1f),
                    rightAmplification = (amplification + balance / 2f)
                        .coerceIn(-1f, 1f),
                    leftTone = toneValue.coerceIn(-1f, 1f),
                    rightTone = toneValue.coerceIn(-1f, 1f),
                    leftConversationBoost = conversationValue,
                    rightConversationBoost = conversationValue,
                    leftAmbientNoiseReduction =
                        ambientValue.coerceIn(0f, 1f),
                    rightAmbientNoiseReduction =
                        ambientValue.coerceIn(0f, 1f),
                    netAmplification = amplification,
                    balance = balance,
                    ownVoiceAmplification = ownVoiceAmplification
                        .floatValue
                        .takeIf { hasOwnVoice.value },
                )
            }

            fun applyImmediately(
                enabledValue: Boolean = enabled.value,
                amplificationValue: Float =
                    amplificationSliderValue.floatValue,
                balanceValue: Float = balanceSliderValue.floatValue,
                toneValue: Float = toneSliderValue.floatValue,
                ambientValue: Float =
                    ambientNoiseReductionSliderValue.floatValue,
                conversationValue: Boolean =
                    conversationBoostEnabled.value,
                eqValue: FloatArray = eq.value,
            ) {
                if (!deviceStateLoaded.value) return
                userEdited.value = true
                val settings = buildSettings(
                    enabledValue = enabledValue,
                    amplificationValue = amplificationValue,
                    balanceValue = balanceValue,
                    toneValue = toneValue,
                    ambientValue = ambientValue,
                    conversationValue = conversationValue,
                    eqValue = eqValue,
                )
                viewModel.saveTransparencyCustomization(settings)
                Log.d(TAG, "Saved and applied immediately: $settings")
                sendTransparencySettings(
                    viewModel::writeATTCharacteristic,
                    settings,
                )
            }

            DisposableEffect(Unit) {
                viewModel.observeATTCharacteristic(ATTHandle.TRANSPARENCY)
                onDispose {
                    viewModel.stopObservingATTCharacteristic()
                }
            }

            LaunchedEffect(state.transparencyData) {
                val parsedSettings = parseTransparencySettingsResponse(
                    data = state.transparencyData,
                ) ?: return@LaunchedEffect
                // Chỉ nhận dữ liệu tai nghe ở lần đọc đầu tiên.
                // Các lần sau là dữ liệu dội lại sau khi ghi hoặc
                // vòng poll 1 giây; nhận tiếp sẽ ghi đè mức người
                // dùng vừa kéo và làm thanh trượt nhảy về cũ.
                if (attStateSeen.value) return@LaunchedEffect
                attStateSeen.value = true
                if (savedSettings == null && !userEdited.value) {
                    enabled.value = parsedSettings.enabled
                    amplificationSliderValue.floatValue =
                        parsedSettings.netAmplification
                    balanceSliderValue.floatValue = parsedSettings.balance
                    toneSliderValue.floatValue = parsedSettings.leftTone
                    ambientNoiseReductionSliderValue.floatValue =
                        parsedSettings.leftAmbientNoiseReduction
                    conversationBoostEnabled.value =
                        parsedSettings.leftConversationBoost
                    eq.value = parsedSettings.leftEQ.copyOf()
                    parsedSettings.ownVoiceAmplification?.let { ownVoice ->
                        ownVoiceAmplification.floatValue = ownVoice
                        hasOwnVoice.value = true
                    }
                } else if (!userEdited.value && savedSettings != null) {
                    // Mở lại popup: giữ nguyên mức đã lưu trên giao
                    // diện và gửi lại một lần để tai nghe khớp với
                    // mức đó, không lấy mặc định của tai nghe đè lên.
                    sendTransparencySettings(
                        viewModel::writeATTCharacteristic,
                        buildSettings(),
                    )
                }
                deviceStateLoaded.value = true
            }

            // Nếu tai nghe không trả dữ liệu ATT, không khoá màn
            // hình vĩnh viễn. Sau nhịp chờ ngắn mới cho chỉnh từ
            // mức trung tính; trước đó không gửi mặc định nào.
            LaunchedEffect(Unit) {
                if (savedSettings == null) {
                    delay(2_500)
                    deviceStateLoaded.value = true
                }
            }

            if (uiState.vendorIdHook) {
                PodsSection(title = stringResource(R.string.transparency_mode)) {
                    PodsToggleRow(
                        title = stringResource(R.string.transparency_mode),
                        subtitle = stringResource(R.string.customize_transparency_mode_description),
                        checked = enabled.value,
                        enabled = deviceStateLoaded.value,
                        onCheckedChange = {
                            enabled.value = it
                            applyImmediately(enabledValue = it)
                        }
                    )
                    PodsDivider()
                    PodsLabeledSlider(
                        label = stringResource(R.string.amplification),
                        valueRange = -1f..1f,
                        value = amplificationSliderValue.floatValue,
                        enabled = deviceStateLoaded.value,
                        onValueChange = {
                            amplificationSliderValue.floatValue = it
                            applyImmediately(amplificationValue = it)
                        },
                        startImageVector = LocalIcons.current.SpeakerMin,
                        endImageVector = LocalIcons.current.SpeakerMax
                    )
                    PodsLabeledSlider(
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
                        endLabel = stringResource(R.string.right)
                    )
                    PodsLabeledSlider(
                        label = stringResource(R.string.tone),
                        valueRange = -1f..1f,
                        value = toneSliderValue.floatValue,
                        enabled = deviceStateLoaded.value,
                        onValueChange = {
                            toneSliderValue.floatValue = it
                            applyImmediately(toneValue = it)
                        },
                        startLabel = stringResource(R.string.darker),
                        endLabel = stringResource(R.string.brighter)
                    )
                    PodsLabeledSlider(
                        label = stringResource(R.string.ambient_noise_reduction),
                        valueRange = 0f..1f,
                        value = ambientNoiseReductionSliderValue.floatValue,
                        enabled = deviceStateLoaded.value,
                        onValueChange = {
                            ambientNoiseReductionSliderValue.floatValue = it
                            applyImmediately(ambientValue = it)
                        },
                        startLabel = stringResource(R.string.less),
                        endLabel = stringResource(R.string.more)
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

                PodsSection(
                    title = stringResource(R.string.equalizer),
                    description = tr(R.string.ui_e88715b2a8)
                ) {
                    for (i in 0 until 8) {
                        val eqValue = remember(eq.value[i]) { mutableFloatStateOf(eq.value[i]) }
                        PodsEqBandRow(
                            band = i + 1,
                            value = eqValue.floatValue,
                            enabled = deviceStateLoaded.value,
                            onValueChange = { newVal ->
                                eqValue.floatValue = newVal
                                val newEQ = eq.value.copyOf()
                                newEQ[i] = eqValue.floatValue
                                eq.value = newEQ
                                applyImmediately(eqValue = newEQ)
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
    enabled: Boolean = true,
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
                enabled = enabled,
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
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true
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
            enabled = enabled,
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
