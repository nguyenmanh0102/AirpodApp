package com.vmtt.podsfake.presentation.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.core.devices.BatteryStatus
import com.vmtt.podsfake.presentation.design.LocalPodsDarkTheme
import com.vmtt.podsfake.presentation.design.LocalPodsUiStyle
import com.vmtt.podsfake.presentation.design.PodsUiStyle
import com.vmtt.podsfake.presentation.design.PodsUiStyleStore
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.icons.PodsIcons

/**
 * Đảo nổi và thẻ kết nối gần luôn là Liquid Glass kiểu iOS, kể cả
 * khi phần còn lại của app đang ở Miuix. Sáng/tối vẫn theo lựa
 * chọn của người dùng; các tuỳ chỉnh kính (độ trong suốt, khúc xạ,
 * viền, bẻ cong khi ấn) dùng chung kho tuỳ chỉnh Liquid Glass.
 */
@Composable
fun LiquidGlassOverlayTheme(
    dark: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    remember { PodsUiStyleStore.init(context) }
    val density = LocalDensity.current
    CompositionLocalProvider(
        // Chữ hệ thống quá lớn làm vỡ ô pin trong cửa sổ nổi.
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f)),
        LocalPodsUiStyle provides PodsUiStyle.LIQUID_GLASS,
        LocalPodsDarkTheme provides dark
    ) {
        content()
    }
}

/**
 * Bề mặt kính cho cửa sổ nổi. Overlay không lấy mẫu được nền của
 * ứng dụng phía sau như trong app, nên kính được tạo bằng lớp phủ
 * trong mờ có chiều sâu, viền mảnh bắt sáng cạnh trên và khúc xạ
 * AGSL trong trần an toàn đã chốt. [baseColor] giữ màu nền tuỳ
 * chỉnh cũ của người dùng nếu có; mặc định đảo là kính đen iOS,
 * thẻ là kính sáng/xám sâu theo sáng/tối.
 */
@Composable
fun Modifier.liquidGlassOverlaySurface(
    shape: RoundedCornerShape,
    cornerRadius: Dp,
    dark: Boolean,
    press: Float = 0f,
    baseColor: Color? = null,
    alpha: Float = 1f,
    borderWidth: Dp = 0.7.dp
): Modifier {
    val transparency = PodsUiStyleStore.glassTransparency.coerceIn(0.20f, 0.90f)
    val surfaceAlpha = (alpha * (1f - transparency * 0.28f)).coerceIn(0.45f, 1f)
    val top: Color
    val bottom: Color
    if (baseColor != null) {
        top = baseColor.copy(alpha = surfaceAlpha)
        bottom = baseColor.copy(alpha = (surfaceAlpha * 0.88f).coerceIn(0f, 1f))
    } else if (dark) {
        top = Color(0xFF23262E).copy(alpha = surfaceAlpha)
        bottom = Color(0xFF0B0C0F).copy(alpha = surfaceAlpha)
    } else {
        top = Color(0xFFFFFFFF).copy(alpha = (surfaceAlpha * 0.92f).coerceIn(0f, 1f))
        bottom = Color(0xFFE9EDF3).copy(alpha = (surfaceAlpha * 0.88f).coerceIn(0f, 1f))
    }
    val edgeAlpha = ((if (dark) 0.34f else 0.72f) *
        PodsUiStyleStore.glassEdgeBrightness).coerceIn(0f, 0.92f)
    return this
        .liquidGlassRefraction(cornerRadius = cornerRadius, press = press)
        .clip(shape)
        .background(Brush.linearGradient(listOf(top, bottom)))
        .border(borderWidth, Color.White.copy(alpha = edgeAlpha), shape)
}

fun overlayBatteryColor(level: Int?): Color = when {
    level == null -> Color(0xFF8E8E93)
    level <= 20 -> Color(0xFFFF453A)
    level <= 35 -> Color(0xFFFF9F0A)
    else -> Color(0xFF30D158)
}

/** Pin thật của một thành phần; không có dữ liệu thì hiện dấu gạch. */
@Composable
fun OverlayBatteryPill(
    label: String,
    icon: ImageVector,
    battery: Battery?,
    dark: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val level = battery?.level?.takeIf {
        it in 0..100 && battery.status != BatteryStatus.DISCONNECTED
    }
    val charging = battery?.status == BatteryStatus.CHARGING ||
        battery?.status == BatteryStatus.OPTIMIZED_CHARGING
    val foreground = if (dark) Color.White else Color(0xFF15171C)
    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(foreground.copy(alpha = if (dark) 0.10f else 0.06f))
            .border(0.7.dp, Color.White.copy(alpha = if (dark) 0.16f else 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = if (compact) 6.dp else 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = foreground,
                modifier = Modifier.size(if (compact) 20.dp else 25.dp)
            )
            if (charging) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(if (compact) 12.dp else 14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF30D158)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PodsIcons.Bolt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(9.dp)
                    )
                }
            }
        }
        Text(
            text = level?.let { "$it%" } ?: "—",
            color = overlayBatteryColor(level),
            fontSize = if (compact) 13.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = label,
            color = foreground.copy(alpha = 0.62f),
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun OverlayBatteryRow(
    batteries: Set<Battery>,
    leftLabel: String,
    rightLabel: String,
    caseLabel: String,
    headsetLabel: String,
    dark: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val byComponent = batteries.associateBy { it.component }
    val headset = byComponent[com.vmtt.podsfake.core.devices.BatteryComponent.HEADSET]
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        if (headset != null) {
            OverlayBatteryPill(
                label = headsetLabel,
                icon = PodsIcons.Headphones,
                battery = headset,
                dark = dark,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
            OverlayBatteryPill(
                label = caseLabel,
                icon = PodsIcons.Case,
                battery = byComponent[com.vmtt.podsfake.core.devices.BatteryComponent.CASE],
                dark = dark,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
        } else {
            OverlayBatteryPill(
                label = leftLabel,
                icon = PodsIcons.LeftBud,
                battery = byComponent[com.vmtt.podsfake.core.devices.BatteryComponent.LEFT],
                dark = dark,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
            OverlayBatteryPill(
                label = rightLabel,
                icon = PodsIcons.RightBud,
                battery = byComponent[com.vmtt.podsfake.core.devices.BatteryComponent.RIGHT],
                dark = dark,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
            OverlayBatteryPill(
                label = caseLabel,
                icon = PodsIcons.Case,
                battery = byComponent[com.vmtt.podsfake.core.devices.BatteryComponent.CASE],
                dark = dark,
                compact = compact,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
