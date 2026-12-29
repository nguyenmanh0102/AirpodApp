/*
    Pods - gói Chất lượng âm thanh trong tab Âm thanh (chỉ AirPods):
    thẻ Chất lượng kết nối (codec AAC/SBC thật, không bịa số),
    cảnh báo SBC kèm nút đặt ưu tiên AAC qua module Bluetooth,
    và danh sách kiểm tra chất lượng. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.utils.AudioCodecQuality

/**
 * Thẻ Chất lượng kết nối + danh sách kiểm tra. Công tắc âm lượng
 * thích ứng/nhận diện hội thoại chỉ có một nơi duy nhất ở mục
 * Tính năng âm thanh phía trên; ở đây chỉ hiện trạng thái và chạm
 * để bật/tắt nhanh, không thêm công tắc trùng.
 */
@Composable
fun PodsAudioQualitySection(
    macAddress: String?,
    connectionState: ConnectionState,
    adaptiveVolumeOn: Boolean?,
    conversationOn: Boolean?,
    onToggleAdaptiveVolume: (Boolean) -> Unit,
    onToggleConversation: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val palette = podsPalette()
    val scope = rememberCoroutineScope()

    var codec by remember(macAddress) {
        mutableStateOf<AudioCodecQuality.CodecInfo?>(null)
    }
    var settingAac by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }

    // Đọc codec khi mở tab, khi kết nối đổi và định kỳ trong lúc
    // tab còn hiển thị để bắt kịp đàm phán lại codec.
    LaunchedEffect(macAddress, connectionState) {
        while (true) {
            codec = AudioCodecQuality.readCodec(context, macAddress)
            delay(5000)
        }
    }

    Column {
        PodsGroupLabel(tr(R.string.ui_baa613ee1e))
        PodsCard {
            val info = codec
            when {
                info == null -> PodsRow(
                    title = tr(R.string.ui_083b280b2e),
                    subtitle = tr(R.string.ui_6aa0dfbcc3),
                    icon = PodsIcons.Gauge,
                    iconTint = PodsColors.ElectricBlue
                )
                !info.readable -> Column {
                    PodsRow(
                        title = tr(R.string.ui_083b280b2e),
                        subtitle = tr(R.string.ui_4d11b71272),
                        icon = PodsIcons.Warning,
                        iconTint = PodsColors.Danger,
                        value = "—"
                    )
                    // Chi tiết từng đường đã thử nằm trọn chiều ngang
                    // dưới tiêu đề, không chen cột giá trị bên phải.
                    info.failureDetail?.let { detail ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail,
                            fontSize = 13.sp,
                            color = palette.textSecondary
                        )
                    }
                }
                info.isAac -> PodsRow(
                    title = tr(R.string.ui_083b280b2e),
                    subtitle = tr(R.string.ui_d3aa31fa68) +
                        (info.source?.let { tr(R.string.ui_c3b025125e, it) } ?: ""),
                    icon = PodsIcons.Check,
                    iconTint = PodsColors.Success,
                    value = "AAC"
                )
                info.isSbc -> PodsRow(
                    title = tr(R.string.ui_083b280b2e),
                    subtitle = tr(R.string.ui_3a1b9867ef) +
                        (info.source?.let { tr(R.string.ui_87e8166f81, it) } ?: ""),
                    icon = PodsIcons.Warning,
                    iconTint = PodsColors.Danger,
                    value = "SBC"
                )
                else -> PodsRow(
                    title = tr(R.string.ui_083b280b2e),
                    subtitle = info.source?.let { tr(R.string.ui_5e9304f8f9, it) },
                    icon = PodsIcons.Gauge,
                    iconTint = PodsColors.ElectricBlue,
                    value = info.codecName
                )
            }

            if (info?.readable == true) {
                info.sampleRateLabel?.let { rate ->
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_f98f5a749e),
                        icon = PodsIcons.SoundWave,
                        iconTint = PodsColors.Violet,
                        value = rate
                    )
                }
                info.bitsLabel?.let { bits ->
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_d5f153d9a5),
                        icon = PodsIcons.Layers,
                        iconTint = PodsColors.Violet,
                        value = bits
                    )
                }
                info.channelLabel?.let { channel ->
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_4814f4b2c1),
                        icon = PodsIcons.Speaker,
                        iconTint = PodsColors.Violet,
                        value = channel
                    )
                }
            }

            if (info?.isAac != true) {
                Spacer(modifier = Modifier.height(12.dp))
                PodsPrimaryButton(
                    text = if (settingAac) {
                        tr(R.string.ui_273d6a1019)
                    } else {
                        tr(R.string.ui_136ff218c5)
                    },
                    enabled = !settingAac,
                    onClick = {
                        settingAac = true
                        resultMessage = null
                        scope.launch {
                            val result = AudioCodecQuality.requestAacPriority(
                                context, macAddress
                            )
                            settingAac = false
                            if (result.codec.readable) codec = result.codec
                            resultMessage = result.message.ifBlank {
                                if (result.success) {
                                    tr(R.string.ui_c15eb4d28f)
                                } else {
                                    tr(R.string.ui_6f913386ea)
                                }
                            }
                            // Đọc lại sau ít giây để xác nhận đàm phán thật.
                            delay(2500)
                            codec = AudioCodecQuality.readCodec(context, macAddress)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tr(R.string.ui_9c2b071c55),
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_76efd3911d),
                    subtitle = tr(R.string.ui_eb0621f361),
                    icon = PodsIcons.Bug,
                    iconTint = PodsColors.Violet,
                    onClick = {
                        // Đường công khai khi hệ thống chặn mọi đường
                        // ghi codec của app (máy không root/module).
                        val opened = runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.isSuccess
                        if (!opened) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                )
            }

            resultMessage?.let { message ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    fontSize = 13.sp,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        PodsGroupLabel(tr(R.string.ui_011461ac13))
        PodsCard {
            PodsRow(
                title = tr(R.string.ui_d198ab376d),
                subtitle = tr(R.string.ui_b1b04a4054),
                icon = PodsIcons.MusicNote,
                iconTint = PodsColors.ElectricBlue
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.ui_b938512e7d),
                subtitle = tr(R.string.ui_35876f1c42),
                icon = PodsIcons.EqSliders,
                iconTint = PodsColors.Violet
            )
            if (adaptiveVolumeOn != null) {
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_845077c590),
                    subtitle = if (adaptiveVolumeOn) {
                        tr(R.string.ui_eab0328dbb)
                    } else {
                        tr(R.string.ui_6a54395f37)
                    },
                    icon = if (adaptiveVolumeOn) PodsIcons.Warning else PodsIcons.Check,
                    iconTint = if (adaptiveVolumeOn) {
                        PodsColors.Danger
                    } else {
                        PodsColors.Success
                    },
                    value = if (adaptiveVolumeOn) tr(R.string.ui_1994d0fa68) else tr(R.string.ui_e149b2f3ed),
                    onClick = { onToggleAdaptiveVolume(!adaptiveVolumeOn) }
                )
            }
            if (conversationOn != null) {
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_df24aae267),
                    subtitle = if (conversationOn) {
                        tr(R.string.ui_eab0328dbb)
                    } else {
                        tr(R.string.ui_6a54395f37)
                    },
                    icon = if (conversationOn) PodsIcons.Warning else PodsIcons.Check,
                    iconTint = if (conversationOn) {
                        PodsColors.Danger
                    } else {
                        PodsColors.Success
                    },
                    value = if (conversationOn) tr(R.string.ui_1994d0fa68) else tr(R.string.ui_e149b2f3ed),
                    onClick = { onToggleConversation(!conversationOn) }
                )
            }
        }
    }
}
