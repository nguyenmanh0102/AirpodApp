/*
    Pods - trình lọc âm phía điện thoại dùng chung cho thiết bị hãng
    khác và AirPods. Mỗi hiệu ứng một công tắc + thanh mức; hiệu ứng
    máy không hỗ trợ hiện rõ thay vì giả vờ đang chạy.
*/

package com.vmtt.podsfake.presentation.design

import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.audio.GenericEqState
import com.vmtt.podsfake.presentation.icons.PodsIcons

@Composable
fun AudioFilterSection(
    eq: GenericEqState,
    subtitleRes: Int,
    onChange: (effect: String, enabled: Boolean, level: Int) -> Unit,
) {
    val palette = podsPalette()
    val anyFxOn = eq.fxBassEnabled || eq.fxVirtualizerEnabled ||
        eq.fxLoudnessEnabled || eq.fxDynamicsEnabled ||
        eq.fxReverbEnabled
    Text(
        text = tr(R.string.audio_filter_title),
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textPrimary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = tr(subtitleRes),
        fontSize = 12.sp,
        color = palette.textSecondary,
    )
    val attachNote = eq.attachNote
    if (anyFxOn && attachNote != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = PodsIcons.Warning,
                contentDescription = null,
                tint = if (eq.attached) palette.textSecondary else PodsColors.Danger,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = attachNote,
                fontSize = 12.sp,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
    AudioFilterRow(
        titleRes = R.string.audio_filter_bass,
        subtitleRes = R.string.audio_filter_bass_sub,
        enabled = eq.fxBassEnabled,
        level = eq.fxBassLevel,
        unsupported = "bass" in eq.fxUnsupported,
        onChange = { on, level -> onChange("bass", on, level) },
    )
    AudioFilterRow(
        titleRes = R.string.audio_filter_virtualizer,
        subtitleRes = R.string.audio_filter_virtualizer_sub,
        enabled = eq.fxVirtualizerEnabled,
        level = eq.fxVirtualizerLevel,
        unsupported = "virtualizer" in eq.fxUnsupported,
        onChange = { on, level -> onChange("virtualizer", on, level) },
    )
    AudioFilterRow(
        titleRes = R.string.audio_filter_loudness,
        subtitleRes = R.string.audio_filter_loudness_sub,
        enabled = eq.fxLoudnessEnabled,
        level = eq.fxLoudnessLevel,
        unsupported = "loudness" in eq.fxUnsupported,
        onChange = { on, level -> onChange("loudness", on, level) },
    )
    AudioFilterRow(
        titleRes = R.string.audio_filter_dynamics,
        subtitleRes = if (eq.fxDynamicsFallbackActive) {
            R.string.audio_filter_dynamics_fallback_sub
        } else {
            R.string.audio_filter_dynamics_sub
        },
        enabled = eq.fxDynamicsEnabled,
        level = eq.fxDynamicsLevel,
        unsupported = "dynamics" in eq.fxUnsupported,
        onChange = { on, level -> onChange("dynamics", on, level) },
    )
    AudioFilterRow(
        titleRes = R.string.audio_filter_reverb,
        subtitleRes = R.string.audio_filter_reverb_sub,
        enabled = eq.fxReverbEnabled,
        level = eq.fxReverbLevel,
        unsupported = "reverb" in eq.fxUnsupported,
        onChange = { on, level -> onChange("reverb", on, level) },
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = tr(R.string.audio_filter_note),
        fontSize = 12.sp,
        color = palette.textSecondary,
    )
}

/** Một hiệu ứng lọc âm: công tắc + thanh mức khi đang bật. */
@Composable
private fun AudioFilterRow(
    titleRes: Int,
    subtitleRes: Int,
    enabled: Boolean,
    level: Int,
    unsupported: Boolean,
    onChange: (Boolean, Int) -> Unit,
) {
    Column {
        PodsToggleRow(
            title = tr(titleRes),
            subtitle = if (unsupported) {
                tr(R.string.audio_filter_unsupported)
            } else {
                tr(subtitleRes)
            },
            checked = enabled && !unsupported,
            enabled = !unsupported,
            onCheckedChange = { onChange(it, level) },
        )
        if (enabled && !unsupported) {
            PodsSliderRow(
                title = tr(titleRes),
                value = level.toFloat(),
                valueRange = 0f..100f,
                valueLabel = "$level%",
                onValueChange = { onChange(true, it.toInt()) },
            )
        }
    }
}
