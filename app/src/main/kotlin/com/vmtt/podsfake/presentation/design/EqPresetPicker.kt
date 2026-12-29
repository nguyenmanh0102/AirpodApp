/*
    Pods - thư viện preset EQ phân nhóm, dùng chung cho thẻ EQ
    thiết bị hãng khác và màn hình EQ AirPods. Nhóm chọn bằng hàng
    chip cuộn ngang, preset trong nhóm hiện dạng lưới chip 3 cột;
    chip Tuỳ chỉnh luôn hiện để biết đang kéo tay.
*/

package com.vmtt.podsfake.presentation.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.audio.EQ_PRESET_CATALOG
import com.vmtt.podsfake.audio.EQ_PRESET_CUSTOM_ID
import com.vmtt.podsfake.audio.EQ_PRESET_GROUPS
import com.vmtt.podsfake.audio.eqPresetById
import com.vmtt.podsfake.i18n.tr

@Composable
fun EqPresetPicker(
    selectedPresetId: String,
    onSelect: (String) -> Unit,
) {
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    var selectedGroup by remember(selectedPresetId) {
        mutableStateOf(
            eqPresetById(selectedPresetId)?.groupId
                ?: EQ_PRESET_GROUPS.first().id,
        )
    }

    Column {
        Text(
            text = tr(R.string.eq_preset_library),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EQ_PRESET_GROUPS.forEach { group ->
                val selected = group.id == selectedGroup
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                PodsColors.AccentGradient
                            } else {
                                Brush.horizontalGradient(
                                    listOf(
                                        palette.pillTrack,
                                        palette.pillTrack,
                                    ),
                                )
                            },
                        )
                        .clickable {
                            haptics(PodsHaptic.CLICK)
                            selectedGroup = group.id
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = group.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) {
                            Color.White
                        } else {
                            palette.textPrimary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val presets = EQ_PRESET_CATALOG.filter {
            it.groupId == selectedGroup
        }
        val chips = presets.map { it.id to it.label } +
            (EQ_PRESET_CUSTOM_ID to tr(R.string.eq_preset_custom))
        chips.chunked(3).forEach { rowChips ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowChips.forEach { (id, label) ->
                    val selected = selectedPresetId == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    PodsColors.AccentGradient
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            palette.pillTrack,
                                            palette.pillTrack,
                                        ),
                                    )
                                },
                            )
                            .clickable(
                                enabled = id != EQ_PRESET_CUSTOM_ID,
                            ) {
                                haptics(PodsHaptic.CLICK)
                                onSelect(id)
                            }
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) {
                                Color.White
                            } else {
                                palette.textPrimary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - rowChips.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
