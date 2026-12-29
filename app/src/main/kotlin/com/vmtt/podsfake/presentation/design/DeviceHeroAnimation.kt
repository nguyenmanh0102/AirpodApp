/*
    Pods - hình động mô phỏng thiết bị ở thẻ chính.

    Loa có màng loa phình/rung và vòng sóng lan ra; tai nghe/AirPods
    chuyển động nhẹ kèm quầng sáng trạng thái. Khi Visualization EQ
    đang có dữ liệu phổ thật, mức rung bám dải trầm của phổ; chưa có
    dữ liệu phổ thì chỉ nhịp chờ rất nhẹ theo trạng thái phát nhạc,
    không giả lập phổ. Tôn trọng cài đặt giảm chuyển động hệ thống.
*/

package com.vmtt.podsfake.presentation.design

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.utils.MediaController
import com.vmtt.podsfake.utils.NowPlayingHub
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

enum class DeviceVisualKind {
    SPEAKER,
    SOUNDBAR,
    HEADPHONES,
    AIRPODS,
}

@Composable
fun AnimatedDeviceVisual(
    kind: DeviceVisualKind,
    connected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val palette = podsPalette()
    val spectrum by EqSpectrumHub.spectrum.collectAsState()
    val spectrumAt by EqSpectrumHub.updatedAtMs.collectAsState()
    val nowPlaying by NowPlayingHub.info.collectAsState()
    var phase by remember { mutableFloatStateOf(0f) }
    var tickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val musicActive = nowPlaying?.isPlaying == true ||
        runCatching { MediaController.getMusicActive() }.getOrDefault(false)
    val spectrumFresh = spectrum.isNotEmpty() &&
        tickMs - spectrumAt in 0..1200
    val bassLevel = if (spectrumFresh) {
        spectrum.take(10).average().toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val energy = when {
        !connected -> 0.04f
        spectrumFresh -> 0.12f + bassLevel * 0.88f
        musicActive -> 0.34f + 0.12f * sin(phase * 2f)
        else -> 0.10f + 0.035f * sin(phase)
    }.coerceIn(0f, 1f)

    LaunchedEffect(reduceMotion, connected, musicActive) {
        if (reduceMotion) return@LaunchedEffect
        var lastFrame = 0L
        while (true) {
            withFrameMillis { frame ->
                if (lastFrame > 0L) {
                    val deltaSeconds = ((frame - lastFrame) / 1000f)
                        .coerceIn(0f, 0.08f)
                    phase += deltaSeconds * if (musicActive) 2.5f else 0.85f
                }
                lastFrame = frame
                tickMs = System.currentTimeMillis()
            }
            // Khoảng 30 khung hình/giây là đủ mượt cho thẻ chính và
            // tiết kiệm pin hơn chạy theo tần số quét màn hình.
            delay(16)
        }
    }

    val foreground = if (palette.isGlass) {
        palette.textPrimary
    } else {
        Color.White
    }
    val accent = PodsColors.Accent
    val bob = if (reduceMotion) 0f else sin(phase * 1.35f) * (2f + energy * 5f)
    val pulse = 1f + if (reduceMotion) 0f else energy * 0.055f *
        (0.65f + 0.35f * sin(phase * 3.1f))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f + bob)
            val baseRadius = minOf(size.width, size.height) * 0.34f

            // Quầng sáng trạng thái: xanh khi kết nối, mờ khi chờ.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (connected) PodsColors.Success else accent)
                            .copy(alpha = 0.20f + energy * 0.16f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * 1.75f,
                ),
                radius = baseRadius * 1.75f,
                center = center,
            )

            // Vòng sóng âm lan ra, mờ dần theo bán kính.
            if (!reduceMotion) {
                repeat(3) { ring ->
                    val progress = ((phase * 0.24f + ring / 3f) % 1f)
                    val radius = baseRadius * (0.72f + progress * 0.95f)
                    drawCircle(
                        color = accent.copy(
                            alpha = (1f - progress) *
                                (0.05f + energy * 0.24f),
                        ),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.2f + energy * 2f),
                    )
                }
            }

            when (kind) {
                DeviceVisualKind.SPEAKER -> drawSpeaker(
                    center = center,
                    scale = pulse,
                    energy = energy,
                    foreground = foreground,
                    accent = accent,
                    connected = connected,
                )
                DeviceVisualKind.SOUNDBAR -> drawSoundbar(
                    center = center,
                    scale = pulse,
                    energy = energy,
                    foreground = foreground,
                    accent = accent,
                    connected = connected,
                )
                DeviceVisualKind.HEADPHONES -> drawHeadphones(
                    center = center,
                    scale = pulse,
                    energy = energy,
                    foreground = foreground,
                    accent = accent,
                    connected = connected,
                )
                DeviceVisualKind.AIRPODS -> {
                    // Hình AirPods thật do nơi gọi đặt ở lớp trên;
                    // tại đây chỉ vẽ đế sáng và hạt trạng thái.
                    drawCircle(
                        color = foreground.copy(alpha = 0.10f),
                        radius = baseRadius * 0.92f * pulse,
                        center = center,
                    )
                    repeat(10) { index ->
                        val angle = phase * 0.55f +
                            index * (2f * PI.toFloat() / 10f)
                        val orbit = baseRadius * (1.02f + energy * 0.10f)
                        drawCircle(
                            color = accent.copy(
                                alpha = if (connected) 0.55f else 0.22f,
                            ),
                            radius = 2.4f + energy * 2.2f,
                            center = Offset(
                                center.x + cos(angle) * orbit,
                                center.y + sin(angle) * orbit * 0.72f,
                            ),
                        )
                    }
                }
            }
        }
        // AirPods dùng ảnh thật; loa/tai nghe đã vẽ mô phỏng ở
        // Canvas nên nội dung lớp trên để trống.
        if (kind == DeviceVisualKind.AIRPODS) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpeaker(
    center: Offset,
    scale: Float,
    energy: Float,
    foreground: Color,
    accent: Color,
    connected: Boolean,
) {
    val bodyWidth = 118.dp.toPx() * scale
    val bodyHeight = 150.dp.toPx() * scale
    val left = center.x - bodyWidth / 2f
    val top = center.y - bodyHeight / 2f
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(
                foreground.copy(alpha = 0.20f),
                foreground.copy(alpha = 0.07f),
            ),
        ),
        topLeft = Offset(left, top),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx()),
    )
    drawRoundRect(
        color = foreground.copy(alpha = 0.42f),
        topLeft = Offset(left, top),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx()),
        style = Stroke(width = 2f),
    )
    // Lưới loa mờ.
    for (row in 0 until 7) {
        for (column in 0 until 5) {
            drawCircle(
                color = foreground.copy(alpha = 0.13f),
                radius = 2.2f,
                center = Offset(
                    left + bodyWidth * (0.18f + column * 0.16f),
                    top + bodyHeight * (0.13f + row * 0.11f),
                ),
            )
        }
    }
    // Màng loa trầm phình theo năng lượng nhạc.
    val wooferCenter = Offset(center.x, center.y + bodyHeight * 0.17f)
    val wooferRadius = bodyWidth * (0.30f + energy * 0.045f)
    drawCircle(
        color = accent.copy(alpha = 0.24f + energy * 0.25f),
        radius = wooferRadius * 1.22f,
        center = wooferCenter,
    )
    drawCircle(
        color = foreground.copy(alpha = 0.16f),
        radius = wooferRadius,
        center = wooferCenter,
    )
    drawCircle(
        color = foreground.copy(alpha = 0.55f),
        radius = wooferRadius,
        center = wooferCenter,
        style = Stroke(width = 3f),
    )
    drawCircle(
        color = accent.copy(alpha = 0.75f),
        radius = wooferRadius * (0.34f + energy * 0.10f),
        center = wooferCenter,
    )
    // Loa treble nhỏ phía trên.
    val tweeterCenter = Offset(center.x, center.y - bodyHeight * 0.29f)
    drawCircle(
        color = foreground.copy(alpha = 0.18f),
        radius = bodyWidth * 0.14f,
        center = tweeterCenter,
    )
    drawCircle(
        color = foreground.copy(alpha = 0.5f),
        radius = bodyWidth * 0.14f,
        center = tweeterCenter,
        style = Stroke(width = 2.4f),
    )
    drawCircle(
        color = if (connected) PodsColors.Success else foreground.copy(alpha = 0.35f),
        radius = 4.5f,
        center = Offset(center.x, top + bodyHeight * 0.055f),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoundbar(
    center: Offset,
    scale: Float,
    energy: Float,
    foreground: Color,
    accent: Color,
    connected: Boolean,
) {
    val width = 250.dp.toPx() * scale
    val height = 62.dp.toPx() * scale
    val left = center.x - width / 2f
    val top = center.y - height / 2f
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(
                foreground.copy(alpha = 0.08f),
                foreground.copy(alpha = 0.20f),
                foreground.copy(alpha = 0.08f),
            ),
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2f, height / 2f),
    )
    drawRoundRect(
        color = foreground.copy(alpha = 0.42f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2f, height / 2f),
        style = Stroke(width = 2f),
    )
    listOf(0.22f, 0.5f, 0.78f).forEachIndexed { index, fraction ->
        val driverCenter = Offset(left + width * fraction, center.y)
        val radius = height * (0.27f + energy * (0.035f + index * 0.012f))
        drawCircle(
            color = accent.copy(alpha = 0.22f + energy * 0.22f),
            radius = radius * 1.25f,
            center = driverCenter,
        )
        drawCircle(
            color = foreground.copy(alpha = 0.5f),
            radius = radius,
            center = driverCenter,
            style = Stroke(width = 2.6f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.7f),
            radius = radius * 0.36f,
            center = driverCenter,
        )
    }
    drawCircle(
        color = if (connected) PodsColors.Success else foreground.copy(alpha = 0.35f),
        radius = 4f,
        center = Offset(center.x, top + 9.dp.toPx()),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHeadphones(
    center: Offset,
    scale: Float,
    energy: Float,
    foreground: Color,
    accent: Color,
    connected: Boolean,
) {
    val width = 168.dp.toPx() * scale
    val height = 150.dp.toPx() * scale
    val left = center.x - width / 2f
    val top = center.y - height / 2f
    val band = Path().apply {
        moveTo(left + width * 0.16f, center.y + height * 0.22f)
        cubicTo(
            left + width * 0.16f,
            top,
            left + width * 0.84f,
            top,
            left + width * 0.84f,
            center.y + height * 0.22f,
        )
    }
    drawPath(
        path = band,
        color = foreground.copy(alpha = 0.72f),
        style = Stroke(width = 13.dp.toPx() * scale),
    )
    drawPath(
        path = band,
        color = accent.copy(alpha = 0.28f + energy * 0.25f),
        style = Stroke(width = 4.dp.toPx() * scale),
    )
    listOf(0.16f, 0.84f).forEach { fraction ->
        val cupCenter = Offset(
            left + width * fraction,
            center.y + height * 0.27f,
        )
        val cupWidth = width * (0.24f + energy * 0.018f)
        val cupHeight = height * (0.42f + energy * 0.025f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(
                    foreground.copy(alpha = 0.22f),
                    foreground.copy(alpha = 0.08f),
                ),
            ),
            topLeft = Offset(
                cupCenter.x - cupWidth / 2f,
                cupCenter.y - cupHeight / 2f,
            ),
            size = Size(cupWidth, cupHeight),
            cornerRadius = CornerRadius(cupWidth / 2f, cupWidth / 2f),
        )
        drawRoundRect(
            color = foreground.copy(alpha = 0.5f),
            topLeft = Offset(
                cupCenter.x - cupWidth / 2f,
                cupCenter.y - cupHeight / 2f,
            ),
            size = Size(cupWidth, cupHeight),
            cornerRadius = CornerRadius(cupWidth / 2f, cupWidth / 2f),
            style = Stroke(width = 2.4f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.35f + energy * 0.35f),
            radius = cupWidth * 0.18f,
            center = cupCenter,
        )
    }
    drawCircle(
        color = if (connected) PodsColors.Success else foreground.copy(alpha = 0.35f),
        radius = 4.5f,
        center = Offset(center.x, top + height * 0.10f),
    )
}
