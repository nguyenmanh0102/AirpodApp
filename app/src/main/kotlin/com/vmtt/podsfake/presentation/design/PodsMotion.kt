/*
    Pods - chuyển động, rung phản hồi và bề mặt giọt nước.

    Nguyên tắc chống cắt icon: khúc xạ Liquid Glass CHỈ áp lên lớp
    nền kính (một Box rỗng nằm dưới), icon và chữ nằm ở lớp tiền
    cảnh riêng phía trên nên không bao giờ bị shader bẻ cong hay
    cắt ngang khi ấn/di chuyển. Viên chọn của thanh tab là một
    giọt kính trượt theo ngón tay, giãn theo vận tốc và co lại
    đàn hồi khi thả, giống Dynamic Island/thanh tab iOS.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.design

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.abs
import kotlin.math.roundToInt

/** Mức rung phản hồi, từ nhẹ tới rõ. */
enum class PodsHaptic { TICK, CLICK, CONFIRM, DROP }

/**
 * Rung phản hồi thật qua Vibrator: dùng primitive của máy khi hỗ
 * trợ (TICK/CLICK/LOW_TICK cho cảm giác cơ học ngắn, khô như
 * Taptic Engine), không hỗ trợ thì xung một nhịp rất ngắn. Tôn
 * trọng công tắc "Rung phản hồi" duy nhất trong thẻ Ứng dụng.
 */
@Composable
fun rememberPodsHaptics(): (PodsHaptic) -> Unit {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) {
        { kind ->
            if (PodsUiStyleStore.hapticsEnabled) {
                runCatching {
                    val vibrator: Vibrator? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.getSystemService(VibratorManager::class.java)
                                ?.defaultVibrator
                        } else {
                            @Suppress("DEPRECATION")
                            context.getSystemService(Context.VIBRATOR_SERVICE)
                                as? Vibrator
                        }
                    if (vibrator?.hasVibrator() == true) {
                        // DROP: gõ gọn rồi một nhịp rất nhẹ trễ 45ms, như
                        // giọt nước chạm mặt rồi nảy lại.
                        if (kind == PodsHaptic.DROP &&
                            vibrator.areAllPrimitivesSupported(
                                VibrationEffect.Composition.PRIMITIVE_CLICK,
                                VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                            )
                        ) {
                            vibrator.vibrate(
                                VibrationEffect.startComposition()
                                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f)
                                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.5f, 45)
                                    .compose()
                            )
                            return@runCatching
                        }
                        val primitive = when (kind) {
                            PodsHaptic.TICK ->
                                VibrationEffect.Composition.PRIMITIVE_TICK
                            PodsHaptic.CLICK, PodsHaptic.DROP ->
                                VibrationEffect.Composition.PRIMITIVE_CLICK
                            PodsHaptic.CONFIRM ->
                                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                        }
                        val scale = when (kind) {
                            PodsHaptic.TICK -> 0.45f
                            PodsHaptic.CLICK, PodsHaptic.DROP -> 0.7f
                            PodsHaptic.CONFIRM -> 0.9f
                        }
                        if (vibrator.areAllPrimitivesSupported(primitive)) {
                            vibrator.vibrate(
                                VibrationEffect.startComposition()
                                    .addPrimitive(primitive, scale)
                                    .compose()
                            )
                        } else {
                            val ms = when (kind) {
                                PodsHaptic.TICK -> 8L
                                PodsHaptic.CLICK, PodsHaptic.DROP -> 14L
                                PodsHaptic.CONFIRM -> 22L
                            }
                            vibrator.vibrate(
                                VibrationEffect.createOneShot(
                                    ms,
                                    VibrationEffect.DEFAULT_AMPLITUDE
                                )
                            )
                        }
                    } else {
                        view.performHapticFeedback(
                            android.view.HapticFeedbackConstants.KEYBOARD_TAP
                        )
                    }
                }
            }
        }
    }
}

data class PodsTabItem(val label: String, val icon: ImageVector)

/**
 * Thanh tab giọt nước: viên kính trượt theo vị trí trang (vuốt nội
 * dung) và theo ngón tay khi ấn/kéo trên thanh tab, giãn dài theo
 * vận tốc kéo, phình nhẹ khi ấn, nảy đàn hồi khi thả. Icon/chữ ở
 * lớp tiền cảnh không bị khúc xạ nên không bị cắt; màu icon hoà
 * dần theo khoảng cách tới tâm giọt nước.
 */
@Composable
fun PodsLiquidTabBar(
    items: List<PodsTabItem>,
    position: Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    docked: Boolean = false
) {
    val palette = podsPalette()
    val hazeInput = LocalPodsHazeInput.current
    val haptics = rememberPodsHaptics()
    val tabCorner = podsCornerDp()
    val tabShape = if (docked) {
        RoundedCornerShape(topStart = tabCorner, topEnd = tabCorner)
    } else {
        RoundedCornerShape(tabCorner)
    }
    val pillCorner = podsCornerDp(0.7f, 20f)
    val pillShape = RoundedCornerShape(pillCorner)

    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }

    val targetPosition = (dragPosition ?: position)
        .coerceIn(0f, (items.size - 1).coerceAtLeast(0).toFloat())
    // Khi kéo, giọt nước bám ngón tay gần như tức thì nhưng vẫn có
    // độ trễ đàn hồi rất nhẹ; khi thả/chuyển trang, spring mềm hơn
    // cho cảm giác giọt nước trượt rồi nảy về đúng tab.
    val dropletPosition by animateFloatAsState(
        targetValue = targetPosition,
        animationSpec = if (dragPosition != null) {
            spring(dampingRatio = 0.92f, stiffness = 1400f)
        } else {
            spring(dampingRatio = 0.74f, stiffness = 380f)
        },
        label = "dropletPosition"
    )
    val stretchTarget = if (pressed) {
        1.06f + (abs(dragVelocity) / 2600f).coerceAtMost(0.30f)
    } else {
        1f
    }
    val stretch by animateFloatAsState(
        targetValue = stretchTarget,
        animationSpec = spring(dampingRatio = 0.34f, stiffness = 430f),
        label = "dropletStretch"
    )
    val pressAmount by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 620f),
        label = "dropletPress"
    )

    // Bề ngang thanh tự co giãn theo số tab/tính năng: mỗi tab
    // một bề ngang mục tiêu, ít tab thì thanh ngắn gọn căn giữa,
    // nhiều tab thì dài ra nhưng không vượt quá màn hình. Kiểu
    // docked của Miuix giữ nguyên dính đáy toàn bề ngang.
    val perTabWidth = if (compact) 62.dp else 78.dp
    val targetBarWidth = perTabWidth * items.size + 16.dp
    val barWidth by animateDpAsState(
        targetValue = targetBarWidth,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
        label = "tabBarWidth"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (docked) Modifier else Modifier.navigationBarsPadding())
            .padding(
                horizontal = if (docked) 0.dp else 16.dp,
                vertical = if (docked) 0.dp else 10.dp
            )
    ) {
      Box(
        modifier = Modifier
            .align(Alignment.Center)
            .then(
                if (docked) Modifier.fillMaxWidth()
                else Modifier.width(barWidth)
            )
      ) {
        // Lớp nền kính của cả thanh tab: khúc xạ + blur nền thật
        // chỉ ở lớp này, không chạm tới icon/chữ phía trên.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (palette.isGlass) {
                        Modifier.liquidGlassRefraction(cornerRadius = tabCorner)
                    } else Modifier
                )
                .clip(tabShape)
                .then(
                    if (PodsUiStyleStore.appBlurEnabled && hazeInput != null) {
                        Modifier.hazeBlur(input = hazeInput)
                    } else Modifier
                )
                .background(
                    if (!palette.isGlass && PodsUiStyleStore.appBlurEnabled) {
                        palette.tabBarColor.copy(alpha = 0.80f)
                    } else {
                        palette.tabBarColor
                    }
                )
                .then(
                    if (palette.isGlass || palette.isDark) {
                        Modifier.border(1.dp, palette.cardBorder, tabShape)
                    } else Modifier
                )
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (docked) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 8.dp)
                .height(if (compact) 44.dp else 56.dp)
                .pointerInput(items.size) {
                    val itemWidthPx = size.width.toFloat() / items.size
                    fun fractionAt(x: Float): Float =
                        (x / itemWidthPx - 0.5f)
                            .coerceIn(0f, (items.size - 1).toFloat())
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown()
                            pressed = true
                            dragVelocity = 0f
                            var lastIndex = fractionAt(down.position.x).roundToInt()
                            dragPosition = fractionAt(down.position.x)
                            haptics(PodsHaptic.TICK)
                            var change = down
                            while (change.pressed) {
                                val event = awaitPointerEvent()
                                change = event.changes.firstOrNull {
                                    it.id == down.id
                                } ?: break
                                if (!change.pressed) break
                                val dx = change.positionChange().x
                                if (dx != 0f) {
                                    dragVelocity = dx * 60f
                                    change.consume()
                                }
                                val fraction = fractionAt(change.position.x)
                                dragPosition = fraction
                                val nearest = fraction.roundToInt()
                                if (nearest != lastIndex) {
                                    lastIndex = nearest
                                    haptics(PodsHaptic.TICK)
                                }
                            }
                            val chosen = (dragPosition ?: position)
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            pressed = false
                            dragVelocity = 0f
                            dragPosition = null
                            haptics(PodsHaptic.DROP)
                            onSelect(chosen)
                        }
                    }
                }
        ) {
            val itemWidth = maxWidth / items.size
            // Giọt nước: chỉ là lớp nền kính rỗng, giãn/co đàn hồi.
            Box(
                modifier = Modifier
                    .offset(x = itemWidth * dropletPosition)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .graphicsLayer {
                        // Giữ "thể tích": giãn ngang thì dẹt dọc; ấn vào
                        // giọt phồng lên khỏi thanh như kính iOS.
                        scaleX = stretch * (1f + pressAmount * 0.08f)
                        scaleY = (1f - (stretch - 1f) * 0.55f) *
                            (1f + pressAmount * 0.12f)
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .then(
                        if (palette.isGlass) {
                            Modifier.liquidGlassRefraction(
                                cornerRadius = pillCorner,
                                strength = 15f,
                                dispersion = 4.5f,
                                press = pressAmount
                            )
                        } else Modifier
                    )
                    .clip(pillShape)
                    .then(
                        if (palette.isGlass && hazeInput != null) {
                            Modifier.hazeBlur(input = hazeInput)
                        } else Modifier
                    )
                    .background(
                        if (palette.isGlass) {
                            // Giọt kính trong kiểu iOS: sáng hơn nền
                            // thanh tab, viền bắt sáng, không nhuộm
                            // màu nhấn để icon giữ nguyên độ rõ.
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(
                                        alpha = if (palette.isDark) 0.20f else 0.55f
                                    ),
                                    Color.White.copy(
                                        alpha = if (palette.isDark) 0.10f else 0.32f
                                    )
                                )
                            )
                        } else {
                            PodsColors.AccentGradient
                        }
                    )
                    .then(
                        if (palette.isGlass) {
                            Modifier
                                .background(
                                    // Vệt phản quang trên đỉnh giọt nước.
                                    Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = 0.55f),
                                        0.38f to Color.Transparent,
                                        0.82f to Color.Transparent,
                                        1f to Color.White.copy(alpha = 0.30f),
                                    )
                                )
                                .border(0.7.dp, palette.cardBorder, pillShape)
                        } else Modifier
                    )
            )
            // Tiền cảnh icon/chữ: không khúc xạ, không bị cắt.
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val distance = abs(dropletPosition - index).coerceAtMost(1f)
                    val proximity = 1f - distance
                    val tint = if (palette.isGlass) {
                        lerp(
                            palette.textSecondary,
                            palette.textPrimary,
                            proximity
                        )
                    } else {
                        lerp(palette.textSecondary, Color.White, proximity)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                selected = index == position.roundToInt()
                                contentDescription = item.label
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier
                                .size(if (compact) 24.dp else 26.dp)
                                .graphicsLayer {
                                    val s = 1f + proximity * 0.10f +
                                        pressAmount * proximity * 0.05f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        if (!compact) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 2.dp),
                                fontWeight = if (proximity > 0.5f) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                color = tint
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
      }
}
