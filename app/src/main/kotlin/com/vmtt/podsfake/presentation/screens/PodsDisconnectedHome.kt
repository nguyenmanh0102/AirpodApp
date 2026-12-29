/*
    Pods - AirPods companion app for Android
    Trang chủ khi chưa có AirPods nào được nhận diện: hiển thị trạng thái
    chưa kết nối và hướng dẫn kết nối ngay tại trang chủ, thay cho màn
    hình danh sách thiết bị đã bị gỡ bỏ. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.PodsBackground
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.presentation.design.PodsLargeTitle
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.icons.PodsIcons

@Composable
fun PodsDisconnectedHome(
    navigateToAppSettings: () -> Unit
) {

    PodsBackground {
        val palette = podsPalette()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            PodsLargeTitle(
                title = "Pods",
                subtitle = tr(R.string.ui_bd8a67bfc4)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Thẻ hero giống trang chủ: kính sáng/tối theo phong cách, không logo trong app
            Column(
                modifier = Modifier
                    .then(
                        if (palette.isGlass) {
                            Modifier.liquidGlassRefraction(cornerRadius = podsCornerDp())
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(podsCornerDp()))
                    .background(
                        if (palette.isGlass) {
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(
                                    palette.cardColor.copy(
                                        alpha = (palette.cardColor.alpha + 0.06f)
                                            .coerceAtMost(0.58f)
                                    ),
                                    palette.cardColor.copy(
                                        alpha = palette.cardColor.alpha * 0.55f
                                    )
                                )
                            )
                        } else {
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(PodsColors.HeroDark, PodsColors.HeroDark)
                            )
                        }
                    )
                    .then(
                        if (palette.isGlass) {
                            Modifier.border(0.7.dp, palette.cardBorder, RoundedCornerShape(podsCornerDp()))
                        } else Modifier
                    )
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tr(R.string.ui_00d999b4a2),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (palette.isGlass) palette.textPrimary else Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tr(R.string.ui_acf77c11d2),
                    fontSize = 13.sp,
                    color = if (palette.isGlass) palette.textSecondary
                        else Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            PodsGroupLabel(tr(R.string.ui_1cc9dd2c0f))
            PodsCard {
                PodsRow(
                    title = tr(R.string.ui_5bb1cf676c),
                    subtitle = tr(R.string.ui_5a074d9be1),
                    icon = PodsIcons.Bluetooth,
                    iconTint = PodsColors.ElectricBlue
                )
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_88cb33c8f5),
                    subtitle = tr(R.string.ui_1857f6e3e2),
                    icon = PodsIcons.Case,
                    iconTint = PodsColors.PulsePink
                )
            }


            PodsGroupLabel(tr(R.string.ui_25a0fb86ba))
            PodsCard {
                PodsRow(
                    title = tr(R.string.ui_01f3f39ff2),
                    subtitle = tr(R.string.ui_9b3b14d7da),
                    icon = PodsIcons.Sliders,
                    iconTint = PodsColors.TextSecondary,
                    onClick = navigateToAppSettings
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
