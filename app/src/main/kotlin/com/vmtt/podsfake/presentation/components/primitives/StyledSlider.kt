/*
    Pods - thanh trượt trong thẻ Miuix / kính Liquid Glass.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.components.primitives

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.podsPalette
import kotlin.math.abs

@Composable
fun StyledSlider(
    label: String? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    backdrop: Backdrop = rememberLayerBackdrop(),
    snapPoints: List<Float> = emptyList(),
    snapThreshold: Float = 0.05f,
    startImageVector: ImageVector? = null,
    endImageVector: ImageVector? = null,
    startLabel: String? = null,
    endLabel: String? = null,
    independent: Boolean = false,
    description: String? = null,
    enabled: Boolean = true,
    index: Int = 0,
    count: Int = 1,
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
) {
    val palette = podsPalette()
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
        }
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
                        ?.takeIf { abs(it - raw) <= snapThreshold * (valueRange.endInclusive - valueRange.start) }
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
        if (!description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(description, fontSize = 13.sp, color = palette.textSecondary)
        }
    }
}
