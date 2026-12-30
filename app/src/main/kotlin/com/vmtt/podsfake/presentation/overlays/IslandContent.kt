package com.vmtt.podsfake.presentation.overlays

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.core.devices.BatteryComponent
import com.vmtt.podsfake.core.devices.BatterySource
import com.vmtt.podsfake.core.devices.BatteryStatus
import com.vmtt.podsfake.data.app.IslandSettings
import com.vmtt.podsfake.data.app.OverlayBackgroundColor
import com.vmtt.podsfake.data.app.OverlayBatteryStyle
import com.vmtt.podsfake.data.app.resolve
import com.vmtt.podsfake.presentation.components.apple.NoiseControlSettings
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.core.R as coreR

/**
 * Đảo nổi kiểu Dynamic Island iOS bằng Liquid Glass: viên nang
 * kính đen bo tròn hoàn toàn ở đỉnh màn hình, gọn hiện tai nghe +
 * chế độ nghe + pin, chạm mở rộng đàn hồi hiện pin trái/phải/hộp
 * và nút đổi chế độ nghe nhanh, tự thu gọn theo hẹn giờ của cửa sổ.
 * Kích thước/vị trí/màu nền/kiểu pin tuỳ chỉnh cũ vẫn được tôn
 * trọng, chỉ nâng sàn tối thiểu để nội dung mới không bị cắt.
 */
@Composable
fun IslandContent(
    name: String,
    type: IslandType,
    batteryLevel: Int,
    reversed: Boolean,
    otherDeviceName: String?,

    islandSettings: IslandSettings,
    islandState: IslandState,

    openApp: () -> Unit = {},
    changeState: (IslandState, Boolean) -> Unit = { _, _ -> },
    onClosed: () -> Unit = {},
    resetTimer: () -> Unit = {},

    showOffListeningMode: Boolean,
    noiseControlModeValue: Int,
    onNoiseControlModeChanged: (Int) -> Unit,
    adaptiveStrength: Int = 0,
    onAdaptiveStrengthChanged: (Int) -> Unit,
    batteries: Set<Battery> = emptySet()
) {
    LiquidGlassOverlayTheme(dark = true) {
        IslandGlassContent(
            name = name,
            type = type,
            batteryLevel = batteryLevel,
            reversed = reversed,
            otherDeviceName = otherDeviceName,
            islandSettings = islandSettings,
            islandState = islandState,
            openApp = openApp,
            changeState = changeState,
            onClosed = onClosed,
            resetTimer = resetTimer,
            showOffListeningMode = showOffListeningMode,
            noiseControlModeValue = noiseControlModeValue,
            onNoiseControlModeChanged = onNoiseControlModeChanged,
            adaptiveStrength = adaptiveStrength,
            onAdaptiveStrengthChanged = onAdaptiveStrengthChanged,
            batteries = batteries
        )
    }
}

@Composable
private fun IslandGlassContent(
    name: String,
    type: IslandType,
    batteryLevel: Int,
    reversed: Boolean,
    otherDeviceName: String?,
    islandSettings: IslandSettings,
    islandState: IslandState,
    openApp: () -> Unit,
    changeState: (IslandState, Boolean) -> Unit,
    onClosed: () -> Unit,
    resetTimer: () -> Unit,
    showOffListeningMode: Boolean,
    noiseControlModeValue: Int,
    onNoiseControlModeChanged: (Int) -> Unit,
    adaptiveStrength: Int,
    onAdaptiveStrengthChanged: (Int) -> Unit,
    batteries: Set<Battery>
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }

    // Kích thước iOS: gọn là viên nang nhỏ, mở rộng vừa đủ cho
    // pin từng phần + hàng chế độ nghe. Giá trị tuỳ chỉnh cũ được
    // kẹp trong dải này để đảo không chiếm gần hết màn hình như
    // ảnh chụp 29/12 (trước đây sàn mở rộng 384x224dp).
    val compactWidthPx = islandSettings.compactWidth.coerceIn(
        with(density) { 150.dp.toPx() },
        with(density) { 190.dp.toPx() }
    )
    val compactHeightPx = islandSettings.compactHeight.coerceIn(
        with(density) { 38.dp.toPx() },
        with(density) { 44.dp.toPx() }
    )
    // Rộng theo màn hình, tối đa 360dp; khi mở rộng cao theo nội dung.
    val expandedWidthPx = with(density) {
        minOf(configuration.screenWidthDp - 24, 360).dp.toPx()
    }
    val expandedHeightPx = islandSettings.expandedHeight.coerceIn(
        with(density) {
            if (islandSettings.showListeningModeControl) 164.dp.toPx()
            else 148.dp.toPx()
        },
        with(density) {
            if (islandSettings.showListeningModeControl) 184.dp.toPx()
            else 168.dp.toPx()
        }
    )

    val animWidth = remember { Animatable(0f) }
    val animHeight = remember {
        Animatable(compactHeightPx)
    }

    // Co giãn đàn hồi kiểu iOS: mở rộng nảy nhẹ, thu gọn êm hơn.
    val springSpec = spring<Float>(
        dampingRatio = if (islandState == IslandState.EXPANDED) 0.68f else 0.82f,
        stiffness = Spring.StiffnessMediumLow
    )

    LaunchedEffect(
        islandState,
        islandSettings.expandedWidth,
        islandSettings.expandedHeight,
        islandSettings.compactWidth,
        islandSettings.compactHeight,
        islandSettings.showListeningModeControl,
        compactWidthPx,
        compactHeightPx,
        expandedWidthPx,
        expandedHeightPx
    ) {
        val (targetW, targetH) = when (islandState) {
            IslandState.EXPANDED -> expandedWidthPx to expandedHeightPx
            IslandState.COMPACT -> compactWidthPx to compactHeightPx
            IslandState.CLOSE -> 0f to compactHeightPx
        }
        val wJob = launch { animWidth.animateTo(targetW, springSpec) }
        val hJob = launch { animHeight.animateTo(targetH, springSpec) }
        wJob.join()
        hJob.join()
        if (islandState == IslandState.CLOSE) onClosed()
    }

    val (pressSource, press) = rememberLiquidGlassPress()
    val widthDp = with(density) { animWidth.value.coerceAtLeast(1f).toDp() }
    val heightDp = with(density) { animHeight.value.coerceAtLeast(1f).toDp() }
    // Bo tròn hoàn toàn khi gọn; mở rộng bo lớn kiểu iOS nhưng vẫn
    // tôn trọng bán kính tuỳ chỉnh nếu người dùng đặt lớn hơn.
    val radiusDp = if (islandState == IslandState.EXPANDED) {
        maxOf(
            with(density) { islandSettings.expandedBorderRadius.toDp() },
            30.dp
        ).coerceAtMost(heightDp / 2)
    } else {
        heightDp / 2
    }
    val shape = RoundedCornerShape(radiusDp)

    val customBackground = islandSettings.expandedBackgroundColor
        .takeUnless { it is OverlayBackgroundColor.Default }
        ?.resolve()
    val surfaceAlpha = when (islandState) {
        IslandState.EXPANDED -> islandSettings.expandedBackgroundAlpha
        IslandState.COMPACT -> islandSettings.compactBackgroundAlpha
        IslandState.CLOSE -> 0f
    }.coerceIn(0f, 1f)
    val textColor = if (customBackground != null &&
        customBackground.luminance() > 0.62f
    ) Color(0xFF15171C) else Color.White
    val darkSurface = textColor == Color.White

    val typeText = when (type) {
        IslandType.CONNECTED -> stringResource(R.string.island_connected_text)
        IslandType.TAKING_OVER -> stringResource(R.string.island_taking_over_text)
        IslandType.MOVED_TO_REMOTE -> stringResource(R.string.island_moved_to_remote_text)
        IslandType.MOVED_TO_OTHER_DEVICE -> {
            if (otherDeviceName.isNullOrEmpty()) {
                Log.w("IslandWindow", "Other device name is null or empty for MOVED_TO_OTHER_DEVICE type")
            }
            if (reversed) {
                stringResource(R.string.island_moved_to_other_device_reversed_text)
            } else {
                stringResource(R.string.island_moved_to_other_device_text, otherDeviceName ?: "")
            }
        }
    }

    val expanded = islandState == IslandState.EXPANDED

    Box(
        modifier = Modifier
            .then(
                if (expanded) Modifier.requiredWidth(widthDp).animateContentSize()
                else Modifier.requiredSize(width = widthDp, height = heightDp)
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .then(if (expanded) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .liquidGlassPressScale(press)
                .liquidGlassOverlaySurface(
                    shape = shape,
                    cornerRadius = radiusDp,
                    dark = darkSurface,
                    press = press,
                    baseColor = customBackground,
                    alpha = surfaceAlpha
                )
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                            resetTimer()
                        }
                    }
                }
                .pointerInput(islandState) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount > 0) changeState(IslandState.EXPANDED, true)
                        else changeState(
                            if (islandSettings.keepCompactVisible) {
                                IslandState.COMPACT
                            } else IslandState.CLOSE,
                            true
                        )
                    }
                }
                .padding(
                    horizontal = if (expanded) 14.dp else 12.dp,
                    vertical = if (expanded) 12.dp else 5.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (expanded) 9.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (expanded) Modifier else Modifier.fillMaxHeight())
                    .pointerInput(islandState) {
                        detectTapGestures(
                            onTap = {
                                when (islandState) {
                                    IslandState.EXPANDED -> {
                                        if (islandSettings.expandedOpenAppOnTap) openApp()
                                        else if (islandSettings.keepCompactVisible) {
                                            changeState(IslandState.COMPACT, false)
                                        }
                                    }
                                    IslandState.COMPACT -> {
                                        if (islandSettings.compactOpenAppOnTap) openApp()
                                        else changeState(IslandState.EXPANDED, true)
                                    }
                                    IslandState.CLOSE -> {}
                                }
                            },
                            onLongPress = {
                                when (islandState) {
                                    IslandState.EXPANDED -> {
                                        if (!islandSettings.expandedOpenAppOnTap) openApp()
                                        else if (islandSettings.keepCompactVisible) {
                                            changeState(IslandState.COMPACT, false)
                                        }
                                    }
                                    IslandState.COMPACT -> {
                                        if (!islandSettings.compactOpenAppOnTap) openApp()
                                        else changeState(IslandState.EXPANDED, true)
                                    }
                                    IslandState.CLOSE -> {}
                                }
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val useMonochrome = if (expanded) {
                    islandSettings.expandedUseMonochrome
                } else islandSettings.compactUseMonochrome
                AnimatedContent(targetState = useMonochrome, label = "islandIcon") { mono ->
                    if (mono) {
                        Icon(
                            imageVector = LocalIcons.current.AirPodsPro3,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(if (expanded) 38.dp else 26.dp)
                        )
                    } else {
                        Image(
                            bitmap = ImageBitmap.imageResource(
                                coreR.drawable.img_airpods_pro_2_buds
                            ),
                            contentDescription = null,
                            modifier = Modifier
                                .heightIn(max = if (expanded) 42.dp else 28.dp)
                                .aspectRatio(1f)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    enter = fadeIn(tween(220, delayMillis = 90)),
                    exit = fadeOut(tween(90))
                ) {
                    Column {
                        Text(
                            text = typeText,
                            fontSize = (islandSettings.fontSize * 0.68f).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = name,
                            fontSize = islandSettings.fontSize.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (!expanded) {
                    // Gọn kiểu Dynamic Island: biểu tượng chế độ nghe
                    // ở giữa, pin ở đầu phải.
                    Icon(
                        imageVector = listeningModeIcon(noiseControlModeValue),
                        contentDescription = listeningModeLabel(noiseControlModeValue),
                        tint = textColor.copy(alpha = 0.92f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                val batteryStyle = if (expanded) {
                    islandSettings.expandedBatteryStyle
                } else islandSettings.compactBatteryStyle
                IslandBatteryRing(
                    level = batteryLevel,
                    style = batteryStyle,
                    textColor = textColor,
                    size = if (expanded) 42.dp else 30.dp
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(240, delayMillis = 120)),
                exit = fadeOut(tween(90))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OverlayBatteryRow(
                        batteries = batteries,
                        leftLabel = stringResource(R.string.left),
                        rightLabel = stringResource(R.string.right),
                        caseLabel = stringResource(R.string.case_alt),
                        headsetLabel = stringResource(R.string.headset),
                        dark = darkSurface,
                        compact = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (islandSettings.showListeningModeControl) {
                        // Tuỳ chọn cũ: hiện bộ điều khiển đầy đủ
                        // (kèm cường độ thích ứng) thay hàng nút nhanh.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        ) {
                            NoiseControlSettings(
                                modifier = Modifier.fillMaxSize(),
                                showOffListeningMode = showOffListeningMode,
                                noiseControlModeValue = noiseControlModeValue,
                                onNoiseControlModeChanged = onNoiseControlModeChanged,
                                adaptiveStrength = adaptiveStrength,
                                onAdaptiveStrengthChanged = onAdaptiveStrengthChanged,
                                showLabels = false
                            )
                        }
                    } else {
                        IslandModeQuickRow(
                            showOffListeningMode = showOffListeningMode,
                            noiseControlModeValue = noiseControlModeValue,
                            textColor = textColor,
                            onNoiseControlModeChanged = { mode ->
                                resetTimer()
                                onNoiseControlModeChanged(mode)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandBatteryRing(
    level: Int,
    style: OverlayBatteryStyle,
    textColor: Color,
    size: androidx.compose.ui.unit.Dp
) {
    val showRing = style == OverlayBatteryStyle.CIRCLE ||
        style == OverlayBatteryStyle.CIRCLE_TEXT
    val showText = style == OverlayBatteryStyle.TEXT ||
        style == OverlayBatteryStyle.CIRCLE_TEXT
    val knownLevel = level.takeIf { it in 0..100 }
    val color = overlayBatteryColor(knownLevel)
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (showRing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(
                    width = size.toPx() / 10f,
                    cap = StrokeCap.Round
                )
                drawArc(
                    color = color.copy(alpha = 0.22f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * ((knownLevel ?: 0) / 100f),
                    useCenter = false,
                    style = stroke
                )
            }
        }
        if (showText) {
            Text(
                text = knownLevel?.toString() ?: "—",
                color = if (showRing) color else textColor,
                fontSize = if (size > 40.dp) 16.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class IslandModeOption(
    val value: Int,
    val labelRes: Int,
    val icon: ImageVector
)

@Composable
private fun IslandModeQuickRow(
    showOffListeningMode: Boolean,
    noiseControlModeValue: Int,
    textColor: Color,
    onNoiseControlModeChanged: (Int) -> Unit
) {
    val options = buildList {
        if (showOffListeningMode) {
            add(IslandModeOption(1, R.string.off, PodsIcons.Power))
        }
        add(IslandModeOption(3, R.string.transparency, PodsIcons.EarWaves))
        add(IslandModeOption(4, R.string.adaptive, PodsIcons.Adaptive))
        add(IslandModeOption(2, R.string.noise_cancellation, PodsIcons.EarShield))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(textColor.copy(alpha = 0.09f))
            .border(
                0.7.dp,
                Color.White.copy(alpha = 0.16f),
                RoundedCornerShape(20.dp)
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val selected = noiseControlModeValue == option.value
            val (pressSource, press) = rememberLiquidGlassPress()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlassPressScale(press)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.92f)
                        else Color.Transparent
                    )
                    .clickable(
                        interactionSource = pressSource,
                        indication = null
                    ) { onNoiseControlModeChanged(option.value) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = stringResource(option.labelRes),
                    tint = if (selected) Color(0xFF15171C) else textColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(option.labelRes),
                    color = if (selected) Color(0xFF15171C) else textColor.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun listeningModeIcon(value: Int): ImageVector = when (value) {
    1 -> PodsIcons.Power
    2 -> PodsIcons.EarShield
    4 -> PodsIcons.Adaptive
    else -> PodsIcons.EarWaves
}

@Composable
private fun listeningModeLabel(value: Int): String = stringResource(
    when (value) {
        1 -> R.string.off
        2 -> R.string.noise_cancellation
        4 -> R.string.adaptive
        else -> R.string.transparency
    }
)

@Preview
@Composable
fun IslandContentPreview() {
    IslandContent(
        name = "AirPods Pro 3",
        type = IslandType.CONNECTED,
        batteryLevel = 75,
        reversed = false,
        otherDeviceName = null,
        islandState = IslandState.EXPANDED,
        islandSettings = IslandSettings(),
        openApp = {},
        changeState = { _, _ -> },
        onClosed = {},
        resetTimer = {},
        showOffListeningMode = true,
        noiseControlModeValue = 2,
        onNoiseControlModeChanged = {},
        adaptiveStrength = 0,
        onAdaptiveStrengthChanged = {},
        batteries = setOf(
            Battery(BatteryComponent.LEFT, 82, BatteryStatus.NOT_CHARGING, BatterySource.AACP, 0),
            Battery(BatteryComponent.RIGHT, 78, BatteryStatus.NOT_CHARGING, BatterySource.AACP, 0),
            Battery(BatteryComponent.CASE, 64, BatteryStatus.CHARGING, BatterySource.AACP, 0)
        )
    )
}
