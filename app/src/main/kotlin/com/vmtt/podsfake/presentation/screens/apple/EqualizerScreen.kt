/*
    Pods - màn hình bộ chỉnh âm (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.visible
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.distinctUntilChanged
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.AudioFilterSection
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.audio.eqPresetById
import com.vmtt.podsfake.presentation.design.EqPresetPicker
import com.vmtt.podsfake.presentation.design.PodsEqGraph
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.viewmodel.AppleUiState
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlin.math.roundToInt

// Preset dùng chung thư viện EqPresetCatalog, ánh xạ xuống
// Trầm/Trung/Cao khi áp dụng cho AirPods.

private const val EQ_PREFS = "pods_audio"
private const val EQ_PRESET_KEY = "eq_preset"
private const val EQ_PRESET_CUSTOM = "custom"

@Composable
fun EqualizerScreen(
    uiState: AppleUiState,
    navigateBack: (() -> Unit)?,
    setCustomEqEnabled: (Boolean) -> Unit,
    setCustomEq: (Int, Int, Int) -> Unit,
    setAudioFilterFx: (String, Boolean, Int) -> Unit = { _, _, _ -> }
) {
    val scrollState = rememberScrollState()
    PodsDeepScaffold(
        title = stringResource(R.string.equalizer),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            EqualizerContent(
                uiState = uiState,
                setCustomEqEnabled = setCustomEqEnabled,
                setCustomEq = setCustomEq,
                setAudioFilterFx = setAudioFilterFx,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Toàn bộ tuỳ chỉnh EQ + trình lọc âm hiện thẳng trên Tab Âm
 * thanh, không popup/màn hình riêng. Mọi thay đổi áp dụng ngay.
 */
@Composable
fun EqualizerContent(
    uiState: AppleUiState,
    setCustomEqEnabled: (Boolean) -> Unit,
    setCustomEq: (Int, Int, Int) -> Unit,
    setAudioFilterFx: (String, Boolean, Int) -> Unit = { _, _, _ -> },
    showAirPodsEq: Boolean = true,
) {
    val state = uiState.state
    val customEq = state.customEq
    val context = LocalContext.current
    var selectedPreset by remember {
        mutableStateOf(
            context.getSharedPreferences(EQ_PREFS, android.content.Context.MODE_PRIVATE)
                .getString(EQ_PRESET_KEY, EQ_PRESET_CUSTOM)
                // Id preset bản cũ trước thư viện dùng chung.
                ?.replace("warm_bass", "bass_warm")
                ?: EQ_PRESET_CUSTOM
        )
    }

    fun savePreset(id: String) {
        selectedPreset = id
        context.getSharedPreferences(EQ_PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(EQ_PRESET_KEY, id).apply()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val height = 200.dp
            val maxOffset = with(LocalDensity.current) { height.toPx() } / 2

            // Giữ nguyên một bộ state suốt thời gian màn hình mở: tạo lại
            // theo customEq sẽ làm biểu đồ đang kéo ghi vào state cũ.
            val offsets = remember(maxOffset) {
                listOf(
                    mutableFloatStateOf(lerp(maxOffset, -maxOffset, customEq.low.toFloat() / 100)),
                    mutableFloatStateOf(lerp(maxOffset, -maxOffset, customEq.mid.toFloat() / 100)),
                    mutableFloatStateOf(lerp(maxOffset, -maxOffset, customEq.high.toFloat() / 100))
                )
            }

            val currentPreset by rememberUpdatedState(selectedPreset)
            val currentEq by rememberUpdatedState(customEq)

            // Các mức vừa gửi đi: tiếng vọng của chúng không được kéo
            // ngược tay người dùng. Mức khác (từ tai nghe) thì đồng bộ.
            val recentlySent = remember { ArrayDeque<Triple<Int, Int, Int>>() }
            LaunchedEffect(customEq.low, customEq.mid, customEq.high) {
                val incoming = Triple(customEq.low, customEq.mid, customEq.high)
                if (incoming in recentlySent) return@LaunchedEffect
                listOf(incoming.first, incoming.second, incoming.third)
                    .forEachIndexed { index, value ->
                        offsets[index].floatValue =
                            lerp(maxOffset, -maxOffset, value.toFloat() / 100)
                    }
            }

            // Áp dụng ngay tức thì khi kéo/chọn, không chờ đóng
            // popup: mỗi lần mức nguyên Trầm/Trung/Cao đổi là gửi
            // gói EQ xuống AirPods ngay. distinctUntilChanged chỉ
            // lọc các khung hình trùng cùng một mức nguyên để
            // không spam gói, không phải chờ theo thời gian.
            LaunchedEffect(offsets) {
                snapshotFlow {
                    Triple(
                        100 - ((offsets[0].floatValue / (2 * maxOffset) + 0.5f) * 100).roundToInt(),
                        100 - ((offsets[1].floatValue / (2 * maxOffset) + 0.5f) * 100).roundToInt(),
                        100 - ((offsets[2].floatValue / (2 * maxOffset) + 0.5f) * 100).roundToInt()
                    )
                }
                    .distinctUntilChanged()
                    .collect { (low, mid, high) ->
                        // Lần phát đầu khi mở popup trùng mức hiện
                        // tại thì không gửi lại; thay đổi thật mới
                        // áp dụng ngay.
                        if (low == currentEq.low &&
                            mid == currentEq.mid &&
                            high == currentEq.high
                        ) {
                            return@collect
                        }

                        // Kéo tay lệch khỏi preset đang chọn thì
                        // chuyển thành Tuỳ chỉnh; áp preset không bị
                        // ghi đè vì giá trị khớp preset.
                        val presetLevels = eqPresetById(currentPreset)
                            ?.airPodsLevels()
                        val changedByHand = low != currentEq.low ||
                            mid != currentEq.mid || high != currentEq.high
                        if (presetLevels != null && changedByHand &&
                            (low != presetLevels.first ||
                                mid != presetLevels.second ||
                                high != presetLevels.third)
                        ) {
                            savePreset(EQ_PRESET_CUSTOM)
                        }

                        recentlySent.addLast(Triple(low, mid, high))
                        if (recentlySent.size > 8) recentlySent.removeFirst()
                        setCustomEq(low, mid, high)
                    }
            }

            val enabled = customEq.isEnabled()

            if (showAirPodsEq) {
            PodsSection(title = tr(R.string.ui_baacf1bebf)) {
                PodsChoiceRow(
                    title = tr(R.string.ui_a8e308c4b1),
                    selected = !enabled,
                    onClick = { setCustomEqEnabled(false) }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_0b14e25bba),
                    selected = enabled,
                    onClick = { setCustomEqEnabled(true) }
                )
            }

            PodsSection(title = tr(R.string.ui_c634f9fdb0)) {
                EqPresetPicker(
                    selectedPresetId = selectedPreset,
                    onSelect = { id ->
                        val levels = eqPresetById(id)?.airPodsLevels()
                        if (levels != null) {
                            savePreset(id)
                            setCustomEqEnabled(true)
                            offsets[0].floatValue = lerp(
                                maxOffset, -maxOffset,
                                levels.first.toFloat() / 100,
                            )
                            offsets[1].floatValue = lerp(
                                maxOffset, -maxOffset,
                                levels.second.toFloat() / 100,
                            )
                            offsets[2].floatValue = lerp(
                                maxOffset, -maxOffset,
                                levels.third.toFloat() / 100,
                            )
                            setCustomEq(
                                levels.first,
                                levels.second,
                                levels.third,
                            )
                        }
                    },
                )
            }

            Crossfade(
                customEq.isEnabled()
            ) { visible ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .visible(visible),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    EqualizerCard(
                        lowOffset = offsets[0],
                        midOffset = offsets[1],
                        highOffset = offsets[2]
                    )

                    val resetButtonEnabled = remember { derivedStateOf { !offsets.all { it.floatValue == 0f } } }

                    PodsPrimaryButton(
                        text = stringResource(R.string.reset),
                        enabled = resetButtonEnabled.value,
                        onClick = {
                            savePreset("balanced")
                            offsets[0].floatValue = 0f
                            offsets[1].floatValue = 0f
                            offsets[2].floatValue = 0f
                            // Đặt lại cũng áp dụng ngay, không chờ
                            // luồng snapshot hay đóng popup.
                            setCustomEqEnabled(true)
                            setCustomEq(50, 50, 50)
                        }
                    )
                }
            }

            }

            // Trình lọc âm phía điện thoại cho AirPods: một nơi duy
            // nhất ngay trên Tab Âm thanh, lưu riêng cho AirPods này.
            PodsSection {
                AudioFilterSection(
                    eq = uiState.audioFilter,
                    onChange = setAudioFilterFx,
                )
            }

    }
}

@Composable
fun EqualizerCard(
    lowOffset: MutableState<Float>,
    midOffset: MutableState<Float>,
    highOffset: MutableState<Float>
) {
    val height = 200.dp
    val maxOffset = with(LocalDensity.current) { height.toPx() } / 2
    val offsets = listOf(lowOffset, midOffset, highOffset)
    // Mức ghi vào tai nghe là 0..100 với 50 trung tính; hiện trên
    // biểu đồ theo dB tương đối, hệ số 6,5 khớp ánh xạ preset mới.
    fun levelDb(offset: Float): Float {
        val value = 100f - ((offset / (2 * maxOffset) + 0.5f) * 100f)
        return (value - 50f) / 6.5f
    }
    PodsCard {
        PodsEqGraph(
            freqLabels = listOf(
                tr(R.string.ui_06745f7927),
                tr(R.string.ui_a77ba61590),
                tr(R.string.ui_9553136bf6),
            ),
            levelsDb = offsets.map { levelDb(it.value) },
            minDb = -8f,
            maxDb = 8f,
            onLevelChange = { index, levelDb ->
                val value = (50f + levelDb * 6.5f).coerceIn(0f, 100f)
                offsets[index].value =
                    lerp(maxOffset, -maxOffset, value / 100f)
            },
        )
    }
}

/**
 * Bản xem trước dùng trong ghi chú cập nhật. Giữ nguyên tên hàm cũ để
 * không phá nơi gọi; cả hai đều hiển thị giao diện Pods hiện tại.
 */
@androidx.compose.ui.tooling.preview.Preview(name = "Pods")
@Composable
fun EqualizerScreenPreviewApple() {
    EqualizerScreenPreviewPods()
}

@androidx.compose.ui.tooling.preview.Preview(name = "Pods")
@Composable
fun EqualizerScreenPreviewMaterial() {
    EqualizerScreenPreviewPods()
}

@Composable
private fun EqualizerScreenPreviewPods() {
    val state = remember { mutableStateOf(AppleUiState()) }

    EqualizerScreen(
        uiState = state.value,
        navigateBack = null,
        setCustomEqEnabled = { state.value = state.value.copy(state = state.value.state.copy(customEq = state.value.state.customEq.copy(state = if (it) 2 else 1))) },
        setCustomEq = { low, mid, high -> state.value = state.value.copy(state = state.value.state.copy(customEq = state.value.state.customEq.copy(low = low, mid = mid, high = high))) }
    )
}
