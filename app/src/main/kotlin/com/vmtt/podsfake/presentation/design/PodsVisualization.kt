/*
    Pods - Visualization phổ nhạc thật trên toàn bộ ứng dụng.

    Một Visualizer hệ thống duy nhất (phiên đầu ra chung) được dùng
    chung cho nền toàn app, xem trước trong Cài đặt và biểu đồ EQ,
    nên không mở nhiều phiên ghi âm cùng lúc và không có công tắc
    trùng lặp. Không có nhạc thì phổ phẳng theo dữ liệu thật, không
    vẽ phổ giả. Quyền ghi âm chỉ được xin khi người dùng bật trong
    Cài đặt -> Ứng dụng -> Tương tác & trợ năng.
*/

package com.vmtt.podsfake.presentation.design

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vmtt.podsfake.R
import com.vmtt.podsfake.i18n.tr
import com.vmtt.podsfake.presentation.icons.PodsIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Các preset Visualization nền toàn app. */
enum class PodsVisualizationPreset(private val labelRes: Int) {
    BARS(R.string.app_visualization_preset_bars),
    WAVE(R.string.app_visualization_preset_wave),
    RING(R.string.app_visualization_preset_ring),
    PARTICLES(R.string.app_visualization_preset_particles),
    CURVE(R.string.app_visualization_preset_curve),
    MIRROR(R.string.app_visualization_preset_mirror),
    MINIMAL(R.string.app_visualization_preset_minimal),
    AURORA(R.string.app_visualization_preset_aurora),
    COLUMNS(R.string.app_visualization_preset_columns),
    RADIAL(R.string.app_visualization_preset_radial),
    DOTS(R.string.app_visualization_preset_dots),
    RIBBON(R.string.app_visualization_preset_ribbon),
    NEON_RING(R.string.app_visualization_preset_neon_ring),
    BASS_PULSE(R.string.app_visualization_preset_bass_pulse),
    GALAXY(R.string.app_visualization_preset_galaxy),
    FIRE(R.string.app_visualization_preset_fire),
    ICE(R.string.app_visualization_preset_ice),
    RAINBOW_BARS(R.string.app_visualization_preset_rainbow_bars),
    HEARTBEAT(R.string.app_visualization_preset_heartbeat),
    VINYL_SPIN(R.string.app_visualization_preset_vinyl_spin),
    GLITCH(R.string.app_visualization_preset_glitch),
    STARBURST(R.string.app_visualization_preset_starburst),
    LIQUID_BLOB(R.string.app_visualization_preset_liquid_blob),
    LASER(R.string.app_visualization_preset_laser),
    BUBBLE_POP(R.string.app_visualization_preset_bubble_pop),
    METEOR(R.string.app_visualization_preset_meteor),
    TUNNEL(R.string.app_visualization_preset_tunnel),
    DISCO(R.string.app_visualization_preset_disco),
    SUNSET(R.string.app_visualization_preset_sunset),
    CITY_LIGHTS(R.string.app_visualization_preset_city_lights);

    val label: String get() = tr(labelRes)
}

/**
 * Lựa chọn Visualization duy nhất của app. Khóa cũ của EQ được giữ
 * đồng bộ để người dùng nâng cấp không mất lựa chọn đã bật/tắt rõ
 * ràng trước đây; giao diện chỉ còn một nơi điều khiển.
 */
object PodsVisualizationStore {
    private const val PREFS = "pods_ui"
    private const val KEY_ENABLED = "app_visualization_enabled"
    private const val KEY_EQ_ENABLED = "eq_visualization"
    private const val KEY_PRESET = "app_visualization_preset"
    private const val KEY_INTENSITY = "app_visualization_intensity"

    var enabled by mutableStateOf(false)
        private set
    var preset by mutableStateOf(PodsVisualizationPreset.BARS)
        private set
    var intensity by mutableFloatStateOf(0.55f)
        private set

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = when {
            prefs.contains(KEY_ENABLED) -> prefs.getBoolean(KEY_ENABLED, false)
            prefs.contains(KEY_EQ_ENABLED) ->
                prefs.getBoolean(KEY_EQ_ENABLED, false)
            else -> false
        }
        preset = PodsVisualizationPreset.entries.firstOrNull {
            it.name == prefs.getString(KEY_PRESET, null)
        } ?: PodsVisualizationPreset.BARS
        intensity = prefs.getFloat(KEY_INTENSITY, 0.55f).coerceIn(0.15f, 1f)
    }

    fun setEnabled(context: Context, value: Boolean) {
        init(context)
        enabled = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, value)
            .putBoolean(KEY_EQ_ENABLED, value)
            .apply()
    }

    fun setPreset(context: Context, value: PodsVisualizationPreset) {
        init(context)
        preset = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PRESET, value.name)
            .apply()
    }

    fun setIntensity(context: Context, value: Float) {
        init(context)
        intensity = value.coerceIn(0.15f, 1f)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_INTENSITY, intensity)
            .apply()
    }
}

/** Phổ thật gần nhất để hình động thiết bị rung theo nhạc. */
object EqSpectrumHub {
    private val _spectrum = MutableStateFlow<List<Float>>(emptyList())
    val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()
    private val _updatedAtMs = MutableStateFlow(0L)
    val updatedAtMs: StateFlow<Long> = _updatedAtMs.asStateFlow()

    fun publish(values: List<Float>) {
        _spectrum.value = values
        _updatedAtMs.value = System.currentTimeMillis()
    }

    fun clear() {
        _spectrum.value = emptyList()
        _updatedAtMs.value = 0L
    }
}

private const val PODS_SPECTRUM_BINS = 56

/**
 * Động cơ phổ dùng chung, đếm số nơi đang cần dữ liệu. Nền toàn app,
 * popup xem trước và EQ cùng lúc vẫn chỉ mở một Visualizer; nơi cuối
 * cùng rời màn hình sẽ giải phóng ngay để tiết kiệm pin.
 */
private object PodsSpectrumEngine {
    private val _spectrum = MutableStateFlow<List<Float>>(emptyList())
    val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()
    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    private var visualizer: Visualizer? = null
    private var subscribers = 0
    private val smoothed = FloatArray(PODS_SPECTRUM_BINS)

    @Synchronized
    fun acquire() {
        subscribers++
        if (visualizer != null) return
        try {
            visualizer = Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1]
                    .coerceAtMost(1024)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int,
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int,
                        ) {
                            if (fft == null || fft.size < 4) return
                            val magnitudes = FloatArray(fft.size / 2)
                            magnitudes[0] = abs(fft[0].toFloat())
                            for (i in 1 until magnitudes.size) {
                                val re = fft[i * 2].toFloat()
                                val im = fft[i * 2 + 1].toFloat()
                                magnitudes[i] = sqrt(re * re + im * im)
                            }
                            val maxBin = magnitudes.size - 1
                            for (bin in 0 until PODS_SPECTRUM_BINS) {
                                val from = exp(
                                    ln(1.0) + (ln(maxBin.toDouble()) - ln(1.0)) *
                                        bin / PODS_SPECTRUM_BINS,
                                ).toInt().coerceIn(1, maxBin)
                                val to = exp(
                                    ln(1.0) + (ln(maxBin.toDouble()) - ln(1.0)) *
                                        (bin + 1) / PODS_SPECTRUM_BINS,
                                ).toInt().coerceIn(from + 1, maxBin + 1)
                                var peak = 0f
                                for (i in from until to) {
                                    if (magnitudes[i] > peak) peak = magnitudes[i]
                                }
                                val level = (peak / 110f).coerceIn(0f, 1f)
                                synchronized(this@PodsSpectrumEngine) {
                                    smoothed[bin] = if (level > smoothed[bin]) {
                                        level
                                    } else {
                                        smoothed[bin] * 0.72f + level * 0.28f
                                    }
                                }
                            }
                            val values = synchronized(this@PodsSpectrumEngine) {
                                smoothed.toList()
                            }
                            _spectrum.value = values
                            EqSpectrumHub.publish(values)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true,
                )
                setEnabled(true)
            }
            _failed.value = false
        } catch (_: Exception) {
            _failed.value = true
            _spectrum.value = emptyList()
            EqSpectrumHub.clear()
            runCatching { visualizer?.release() }
            visualizer = null
        }
    }

    @Synchronized
    fun release() {
        subscribers = (subscribers - 1).coerceAtLeast(0)
        if (subscribers > 0) return
        runCatching { visualizer?.setEnabled(false) }
        runCatching { visualizer?.release() }
        visualizer = null
        smoothed.fill(0f)
        _spectrum.value = emptyList()
        _failed.value = false
        EqSpectrumHub.clear()
    }
}

/** Phổ thật dùng chung; [enabled] phải kèm quyền ghi âm đã cấp. */
@Composable
fun rememberPodsSpectrum(enabled: Boolean): Pair<List<Float>, Boolean> {
    DisposableEffect(enabled) {
        if (enabled) PodsSpectrumEngine.acquire()
        onDispose {
            if (enabled) PodsSpectrumEngine.release()
        }
    }
    val spectrum by PodsSpectrumEngine.spectrum.collectAsState()
    val failed by PodsSpectrumEngine.failed.collectAsState()
    return (if (enabled) spectrum else emptyList()) to (enabled && failed)
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
private fun rememberSmoothedSpectrum(
    spectrum: List<Float>,
    active: Boolean,
    reduceMotion: Boolean,
): List<Float> {
    val latest by rememberUpdatedState(spectrum)
    var smooth by remember { mutableStateOf<List<Float>>(emptyList()) }
    LaunchedEffect(active, reduceMotion) {
        if (!active) {
            smooth = emptyList()
            return@LaunchedEffect
        }
        if (reduceMotion) {
            // Giảm chuyển động: cập nhật thưa, không nội suy bay nhảy.
            while (true) {
                smooth = latest
                delay(250)
            }
        }
        while (true) {
            withFrameMillis { }
            val target = latest
            smooth = if (target.isEmpty()) {
                smooth.map { it * 0.88f }
            } else {
                target.mapIndexed { index, level ->
                    val old = smooth.getOrElse(index) { 0f }
                    val factor = if (level > old) 0.34f else 0.11f
                    old + (level - old) * factor
                }
            }
            delay(16)
        }
    }
    return smooth
}

private fun visualizationColor(index: Int, count: Int): Color {
    val colors = listOf(
        PodsColors.ElectricBlue,
        PodsColors.Success,
        PodsColors.Violet,
        PodsColors.PulsePink,
    )
    if (count <= 1) return colors.first()
    val position = index.toFloat() / (count - 1) * (colors.size - 1)
    val lower = position.toInt().coerceIn(0, colors.size - 2)
    return lerp(colors[lower], colors[lower + 1], position - lower)
}

private fun rainbowVisualizationColor(
    index: Int,
    count: Int,
    alpha: Float,
    hueShift: Float = 0f,
): Color {
    val hue = ((index.toFloat() / count.coerceAtLeast(1)) * 360f + hueShift) % 360f
    return Color.hsl(
        hue = if (hue < 0f) hue + 360f else hue,
        saturation = 0.92f,
        lightness = 0.62f,
        alpha = alpha.coerceIn(0f, 1f),
    )
}

private fun DrawScope.drawVisualizationPreset(
    preset: PodsVisualizationPreset,
    spectrum: List<Float>,
    alphaScale: Float,
    phase: Float,
) {
    val values = if (spectrum.isEmpty()) {
        List(PODS_SPECTRUM_BINS) { 0f }
    } else {
        spectrum
    }
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val baseAlpha = alphaScale.coerceIn(0f, 1f)
    val bass = values.take(8).average().toFloat().coerceIn(0f, 1f)
    val energy = values.average().toFloat().coerceIn(0f, 1f)

    when (preset) {
        PodsVisualizationPreset.BARS,
        PodsVisualizationPreset.MIRROR,
        PodsVisualizationPreset.MINIMAL -> {
            val bins = if (preset == PodsVisualizationPreset.MINIMAL) {
                values.filterIndexed { index, _ -> index % 3 == 0 }
            } else {
                values
            }
            val slot = w / bins.size
            val barWidth = (slot * if (preset == PodsVisualizationPreset.MINIMAL) {
                0.34f
            } else {
                0.52f
            }).coerceAtLeast(2.5f)
            val maxHalf = h * if (preset == PodsVisualizationPreset.MIRROR) {
                0.42f
            } else {
                0.34f
            }
            bins.forEachIndexed { index, level ->
                val half = (0.012f + level.coerceIn(0f, 1f) * 0.988f) * maxHalf
                val left = slot * index + (slot - barWidth) / 2f
                drawRoundRect(
                    color = visualizationColor(index, bins.size)
                        .copy(alpha = baseAlpha),
                    topLeft = Offset(left, center.y - half),
                    size = Size(barWidth, half * 2f),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        PodsVisualizationPreset.COLUMNS -> {
            val slot = w / values.size
            val barWidth = (slot * 0.58f).coerceAtLeast(3f)
            values.forEachIndexed { index, level ->
                val barHeight = (0.015f + level.coerceIn(0f, 1f) * 0.62f) * h
                val left = slot * index + (slot - barWidth) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            visualizationColor(index, values.size)
                                .copy(alpha = baseAlpha),
                            visualizationColor(index, values.size)
                                .copy(alpha = baseAlpha * 0.12f),
                        ),
                        startY = h - barHeight,
                        endY = h,
                    ),
                    topLeft = Offset(left, h - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        PodsVisualizationPreset.WAVE,
        PodsVisualizationPreset.CURVE,
        PodsVisualizationPreset.RIBBON -> {
            val layers = if (preset == PodsVisualizationPreset.RIBBON) 3 else 1
            repeat(layers) { layer ->
                val path = Path()
                values.forEachIndexed { index, level ->
                    val x = w * index / (values.size - 1).coerceAtLeast(1)
                    val wave = sin(
                        phase + index * 0.42f + layer * 0.9f,
                    ) * h * 0.018f * (layer + 1)
                    val y = center.y -
                        level.coerceIn(0f, 1f) * h * 0.36f + wave
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                if (preset == PodsVisualizationPreset.CURVE) {
                    val fill = Path().apply {
                        addPath(path)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        fill,
                        brush = Brush.verticalGradient(
                            listOf(
                                PodsColors.Accent.copy(alpha = baseAlpha * 0.75f),
                                Color.Transparent,
                            ),
                        ),
                    )
                }
                drawPath(
                    path,
                    color = visualizationColor(layer * 18, 56)
                        .copy(alpha = baseAlpha * (1f - layer * 0.22f)),
                    style = Stroke(width = if (preset == PodsVisualizationPreset.WAVE) {
                        4f
                    } else {
                        3f
                    }),
                )
            }
        }
        PodsVisualizationPreset.RING,
        PodsVisualizationPreset.RADIAL -> {
            val radius = minOf(w, h) * 0.30f
            drawCircle(
                color = PodsColors.Accent.copy(alpha = baseAlpha * 0.35f),
                radius = radius,
                center = center,
                style = Stroke(width = 2f),
            )
            values.forEachIndexed { index, level ->
                val angle = -PI.toFloat() / 2f +
                    index.toFloat() / values.size * PI.toFloat() * 2f
                val inner = radius * if (preset == PodsVisualizationPreset.RING) {
                    0.92f
                } else {
                    0.72f
                }
                val outer = inner + (0.02f + level.coerceIn(0f, 1f) * 0.48f) *
                    radius
                drawLine(
                    color = visualizationColor(index, values.size)
                        .copy(alpha = baseAlpha),
                    start = Offset(
                        center.x + cos(angle) * inner,
                        center.y + sin(angle) * inner,
                    ),
                    end = Offset(
                        center.x + cos(angle) * outer,
                        center.y + sin(angle) * outer,
                    ),
                    strokeWidth = if (preset == PodsVisualizationPreset.RING) {
                        3.5f
                    } else {
                        5f
                    },
                )
            }
        }
        PodsVisualizationPreset.PARTICLES,
        PodsVisualizationPreset.DOTS -> {
            values.forEachIndexed { index, level ->
                val x = w * (index + 0.5f) / values.size
                val drift = if (preset == PodsVisualizationPreset.PARTICLES) {
                    sin(phase * 0.7f + index * 0.65f) * h * 0.025f
                } else {
                    0f
                }
                val y = h * 0.78f - level.coerceIn(0f, 1f) * h * 0.56f + drift
                val radius = (if (preset == PodsVisualizationPreset.DOTS) {
                    3f
                } else {
                    2.5f
                }) + level.coerceIn(0f, 1f) * 7f
                drawCircle(
                    color = visualizationColor(index, values.size)
                        .copy(alpha = baseAlpha * 0.28f),
                    radius = radius * 2.1f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = visualizationColor(index, values.size)
                        .copy(alpha = baseAlpha),
                    radius = radius,
                    center = Offset(x, y),
                )
            }
        }
        PodsVisualizationPreset.AURORA -> {
            repeat(4) { layer ->
                val path = Path().apply {
                    moveTo(0f, h)
                    values.forEachIndexed { index, level ->
                        val x = w * index / (values.size - 1).coerceAtLeast(1)
                        val y = h * (0.34f + layer * 0.13f) -
                            level.coerceIn(0f, 1f) * h * (0.30f - layer * 0.035f) +
                            sin(phase * 0.55f + index * 0.24f + layer) * h * 0.035f
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path,
                    brush = Brush.verticalGradient(
                        listOf(
                            visualizationColor(layer * 16, 56)
                                .copy(alpha = baseAlpha * (0.52f - layer * 0.08f)),
                            Color.Transparent,
                        ),
                    ),
                )
            }
        }
        PodsVisualizationPreset.NEON_RING -> {
            val radius = minOf(w, h) * (0.27f + bass * 0.045f)
            repeat(3) { layer ->
                drawCircle(
                    color = rainbowVisualizationColor(
                        layer * 18,
                        56,
                        baseAlpha * (0.34f - layer * 0.07f),
                        phase * 24f,
                    ),
                    radius = radius + layer * 9f,
                    center = center,
                    style = Stroke(width = 7f - layer * 1.6f),
                )
            }
            values.forEachIndexed { index, level ->
                val angle = -PI.toFloat() / 2f + phase * 0.35f +
                    index.toFloat() / values.size * PI.toFloat() * 2f
                val inner = radius * 0.88f
                val outer = inner + (0.025f + level.coerceIn(0f, 1f) * 0.58f) * radius
                drawLine(
                    color = rainbowVisualizationColor(
                        index,
                        values.size,
                        baseAlpha,
                        phase * 24f,
                    ),
                    start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                    end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                    strokeWidth = 4.5f,
                )
            }
        }
        PodsVisualizationPreset.BASS_PULSE -> {
            val maxRadius = minOf(w, h) * 0.48f
            repeat(5) { layer ->
                val progress = ((phase * 0.32f + layer / 5f) % 1f)
                val radius = maxRadius * (0.16f + progress * 0.84f) *
                    (0.72f + bass * 0.38f)
                drawCircle(
                    color = lerp(
                        PodsColors.PulsePink,
                        PodsColors.Violet,
                        layer / 4f,
                    ).copy(alpha = baseAlpha * (1f - progress) * (0.28f + bass * 0.72f)),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 3f + bass * 7f),
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        PodsColors.PulsePink.copy(alpha = baseAlpha * (0.35f + bass * 0.65f)),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius * (0.34f + bass * 0.34f),
                ),
                radius = maxRadius * (0.34f + bass * 0.34f),
                center = center,
            )
            values.forEachIndexed { index, level ->
                val angle = index.toFloat() / values.size * PI.toFloat() * 2f
                val radius = maxRadius * (0.42f + level.coerceIn(0f, 1f) * 0.48f)
                drawCircle(
                    color = rainbowVisualizationColor(index, values.size, baseAlpha),
                    radius = 2.5f + level.coerceIn(0f, 1f) * 5f,
                    center = Offset(
                        center.x + cos(angle) * radius,
                        center.y + sin(angle) * radius,
                    ),
                )
            }
        }
        PodsVisualizationPreset.GALAXY -> {
            val maxRadius = minOf(w, h) * 0.52f
            values.forEachIndexed { index, level ->
                repeat(3) { arm ->
                    val t = index.toFloat() / values.size
                    val angle = phase * 0.45f + t * PI.toFloat() * 4.6f +
                        arm * PI.toFloat() * 2f / 3f
                    val radius = maxRadius * (0.08f + t * 0.88f) *
                        (0.82f + level.coerceIn(0f, 1f) * 0.30f)
                    val point = Offset(
                        center.x + cos(angle) * radius,
                        center.y + sin(angle) * radius * 0.72f,
                    )
                    drawCircle(
                        color = rainbowVisualizationColor(
                            index + arm * 17,
                            values.size,
                            baseAlpha * (0.30f + level.coerceIn(0f, 1f) * 0.70f),
                        ),
                        radius = 1.8f + level.coerceIn(0f, 1f) * 5.5f,
                        center = point,
                    )
                }
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        Color.White.copy(alpha = baseAlpha * (0.30f + energy * 0.55f)),
                        PodsColors.Violet.copy(alpha = baseAlpha * 0.28f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius * (0.22f + bass * 0.16f),
                ),
                radius = maxRadius * (0.22f + bass * 0.16f),
                center = center,
            )
        }
        PodsVisualizationPreset.FIRE -> {
            val slot = w / values.size
            values.forEachIndexed { index, level ->
                val flameHeight = h * (0.035f + level.coerceIn(0f, 1f) * 0.72f)
                val x = slot * (index + 0.5f)
                val sway = sin(phase * 3.2f + index * 0.72f) * slot *
                    (0.25f + level.coerceIn(0f, 1f))
                val path = Path().apply {
                    moveTo(x - slot * 0.48f, h)
                    quadraticBezierTo(
                        x - slot * 0.42f,
                        h - flameHeight * 0.48f,
                        x + sway,
                        h - flameHeight,
                    )
                    quadraticBezierTo(
                        x + slot * 0.42f,
                        h - flameHeight * 0.48f,
                        x + slot * 0.48f,
                        h,
                    )
                    close()
                }
                drawPath(
                    path,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFE082).copy(alpha = baseAlpha),
                            Color(0xFFFF7A18).copy(alpha = baseAlpha * 0.88f),
                            Color(0xFFD81B60).copy(alpha = baseAlpha * 0.58f),
                        ),
                        startY = h - flameHeight,
                        endY = h,
                    ),
                )
            }
        }
        PodsVisualizationPreset.ICE -> {
            val slot = w / values.size
            values.forEachIndexed { index, level ->
                val shardHeight = h * (0.04f + level.coerceIn(0f, 1f) * 0.68f)
                val x = slot * (index + 0.5f)
                val lean = sin(index * 1.7f) * slot * 0.34f
                val path = Path().apply {
                    moveTo(x - slot * 0.46f, h)
                    lineTo(x + lean, h - shardHeight)
                    lineTo(x + slot * 0.46f, h)
                    close()
                }
                drawPath(
                    path,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = baseAlpha),
                            Color(0xFF7DE7FF).copy(alpha = baseAlpha * 0.72f),
                            Color(0xFF1976D2).copy(alpha = baseAlpha * 0.38f),
                        ),
                        startY = h - shardHeight,
                        endY = h,
                    ),
                )
                drawLine(
                    color = Color.White.copy(alpha = baseAlpha * 0.72f),
                    start = Offset(x, h),
                    end = Offset(x + lean, h - shardHeight),
                    strokeWidth = 1.6f,
                )
            }
        }
        PodsVisualizationPreset.RAINBOW_BARS -> {
            val slot = w / values.size
            val barWidth = (slot * 0.62f).coerceAtLeast(3f)
            values.forEachIndexed { index, level ->
                val barHeight = h * (0.025f + level.coerceIn(0f, 1f) * 0.76f)
                val left = slot * index + (slot - barWidth) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            rainbowVisualizationColor(
                                index,
                                values.size,
                                baseAlpha,
                                phase * 36f,
                            ),
                            rainbowVisualizationColor(
                                index + 14,
                                values.size,
                                baseAlpha * 0.36f,
                                phase * 36f,
                            ),
                        ),
                        startY = h - barHeight,
                        endY = h,
                    ),
                    topLeft = Offset(left, h - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
                drawCircle(
                    color = Color.White.copy(
                        alpha = baseAlpha * level.coerceIn(0f, 1f) * 0.75f,
                    ),
                    radius = barWidth * 0.28f,
                    center = Offset(left + barWidth / 2f, h - barHeight),
                )
            }
        }
        PodsVisualizationPreset.HEARTBEAT -> {
            val heartSize = minOf(w, h) * (0.24f + bass * 0.10f)
            val heart = Path().apply {
                moveTo(center.x, center.y + heartSize * 0.72f)
                cubicTo(
                    center.x - heartSize * 1.25f,
                    center.y - heartSize * 0.08f,
                    center.x - heartSize * 0.72f,
                    center.y - heartSize * 1.02f,
                    center.x,
                    center.y - heartSize * 0.34f,
                )
                cubicTo(
                    center.x + heartSize * 0.72f,
                    center.y - heartSize * 1.02f,
                    center.x + heartSize * 1.25f,
                    center.y - heartSize * 0.08f,
                    center.x,
                    center.y + heartSize * 0.72f,
                )
                close()
            }
            drawPath(
                heart,
                brush = Brush.radialGradient(
                    listOf(
                        PodsColors.PulsePink.copy(alpha = baseAlpha * (0.48f + bass * 0.52f)),
                        Color(0xFF8E24AA).copy(alpha = baseAlpha * 0.30f),
                    ),
                    center = center,
                    radius = heartSize * 1.35f,
                ),
            )
            val ecg = Path()
            values.forEachIndexed { index, level ->
                val x = w * index / (values.size - 1).coerceAtLeast(1)
                val spike = if (index % 14 == 7) {
                    -level.coerceIn(0f, 1f) * h * 0.30f
                } else if (index % 14 == 8) {
                    level.coerceIn(0f, 1f) * h * 0.16f
                } else {
                    -level.coerceIn(0f, 1f) * h * 0.055f
                }
                val y = h * 0.78f + spike
                if (index == 0) ecg.moveTo(x, y) else ecg.lineTo(x, y)
            }
            drawPath(
                ecg,
                color = Color(0xFFFF5F7A).copy(alpha = baseAlpha),
                style = Stroke(width = 4f),
            )
        }
        PodsVisualizationPreset.VINYL_SPIN -> {
            val radius = minOf(w, h) * 0.42f
            drawCircle(
                color = Color(0xFF090A0F).copy(alpha = baseAlpha * 0.88f),
                radius = radius,
                center = center,
            )
            repeat(7) { groove ->
                drawCircle(
                    color = Color.White.copy(alpha = baseAlpha * 0.16f),
                    radius = radius * (0.42f + groove * 0.082f),
                    center = center,
                    style = Stroke(width = 1.5f),
                )
            }
            values.forEachIndexed { index, level ->
                val angle = phase * 0.85f +
                    index.toFloat() / values.size * PI.toFloat() * 2f
                val inner = radius * 0.78f
                val outer = inner + level.coerceIn(0f, 1f) * radius * 0.28f
                drawLine(
                    color = rainbowVisualizationColor(index, values.size, baseAlpha),
                    start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                    end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                    strokeWidth = 4f,
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        PodsColors.PulsePink.copy(alpha = baseAlpha),
                        PodsColors.Violet.copy(alpha = baseAlpha),
                    ),
                    center = center,
                    radius = radius * 0.34f,
                ),
                radius = radius * (0.30f + bass * 0.045f),
                center = center,
            )
            drawCircle(
                color = Color.White.copy(alpha = baseAlpha),
                radius = radius * 0.045f,
                center = center,
            )
        }
        PodsVisualizationPreset.GLITCH -> {
            val rows = 18
            repeat(rows) { row ->
                val level = values[(row * values.size / rows).coerceIn(0, values.lastIndex)]
                    .coerceIn(0f, 1f)
                val y = h * row / rows
                val rowHeight = h / rows * 0.58f
                val shift = sin(phase * 13f + row * 2.4f) * w * 0.055f * level
                val segmentWidth = w * (0.18f + level * 0.72f)
                val startX = ((row * 37) % 53) / 53f * (w - segmentWidth) + shift
                listOf(
                    Color(0xFFFF1744) to -5f,
                    Color(0xFF00E5FF) to 5f,
                    Color.White to 0f,
                ).forEach { (color, offset) ->
                    drawRect(
                        color = color.copy(alpha = baseAlpha * (0.24f + level * 0.76f)),
                        topLeft = Offset(startX + offset, y),
                        size = Size(segmentWidth, rowHeight),
                    )
                }
            }
        }
        PodsVisualizationPreset.STARBURST -> {
            values.forEachIndexed { index, level ->
                val angle = phase * 0.22f +
                    index.toFloat() / values.size * PI.toFloat() * 2f
                val inner = minOf(w, h) * 0.06f
                val outer = inner + minOf(w, h) *
                    (0.08f + level.coerceIn(0f, 1f) * 0.42f)
                val end = Offset(
                    center.x + cos(angle) * outer,
                    center.y + sin(angle) * outer,
                )
                drawLine(
                    color = rainbowVisualizationColor(index, values.size, baseAlpha),
                    start = Offset(
                        center.x + cos(angle) * inner,
                        center.y + sin(angle) * inner,
                    ),
                    end = end,
                    strokeWidth = 2.5f + level.coerceIn(0f, 1f) * 4f,
                )
                drawCircle(
                    color = Color.White.copy(
                        alpha = baseAlpha * level.coerceIn(0f, 1f),
                    ),
                    radius = 2f + level.coerceIn(0f, 1f) * 5f,
                    center = end,
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        Color.White.copy(alpha = baseAlpha * (0.42f + bass * 0.58f)),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = minOf(w, h) * (0.14f + bass * 0.12f),
                ),
                radius = minOf(w, h) * (0.14f + bass * 0.12f),
                center = center,
            )
        }
        PodsVisualizationPreset.LIQUID_BLOB -> {
            val baseRadius = minOf(w, h) * 0.30f
            val points = values.mapIndexed { index, level ->
                val angle = index.toFloat() / values.size * PI.toFloat() * 2f
                val radius = baseRadius *
                    (0.78f + level.coerceIn(0f, 1f) * 0.58f) +
                    sin(phase * 1.6f + index * 0.55f) * baseRadius * 0.035f * energy
                Offset(
                    center.x + cos(angle) * radius,
                    center.y + sin(angle) * radius,
                )
            }
            val blob = Path().apply {
                points.forEachIndexed { index, point ->
                    if (index == 0) {
                        moveTo(point.x, point.y)
                    } else {
                        val previous = points[index - 1]
                        quadraticBezierTo(
                            previous.x,
                            previous.y,
                            (previous.x + point.x) / 2f,
                            (previous.y + point.y) / 2f,
                        )
                    }
                }
                close()
            }
            drawPath(
                blob,
                brush = Brush.radialGradient(
                    listOf(
                        Color(0xFF69F0AE).copy(alpha = baseAlpha * 0.88f),
                        Color(0xFF00B0FF).copy(alpha = baseAlpha * 0.58f),
                        Color(0xFF7C4DFF).copy(alpha = baseAlpha * 0.36f),
                    ),
                    center = center,
                    radius = baseRadius * 1.45f,
                ),
            )
            drawPath(
                blob,
                color = Color.White.copy(alpha = baseAlpha * 0.42f),
                style = Stroke(width = 2.5f),
            )
        }
        PodsVisualizationPreset.LASER -> {
            val origins = listOf(
                Offset(w * 0.08f, h),
                Offset(w * 0.92f, h),
                Offset(center.x, h),
            )
            values.forEachIndexed { index, level ->
                val origin = origins[index % origins.size]
                val spread = (index.toFloat() / values.size - 0.5f) * 1.55f
                val angle = -PI.toFloat() / 2f + spread +
                    sin(phase * 1.8f + index * 0.35f) * 0.08f * energy
                val length = h * (0.18f + level.coerceIn(0f, 1f) * 0.92f)
                val end = Offset(
                    origin.x + cos(angle) * length,
                    origin.y + sin(angle) * length,
                )
                val color = rainbowVisualizationColor(index, values.size, baseAlpha)
                drawLine(
                    color = color.copy(alpha = baseAlpha * 0.26f),
                    start = origin,
                    end = end,
                    strokeWidth = 9f,
                )
                drawLine(
                    color = color,
                    start = origin,
                    end = end,
                    strokeWidth = 2.6f,
                )
                drawCircle(
                    color = Color.White.copy(
                        alpha = baseAlpha * level.coerceIn(0f, 1f),
                    ),
                    radius = 3f + level.coerceIn(0f, 1f) * 4f,
                    center = end,
                )
            }
        }
        PodsVisualizationPreset.BUBBLE_POP -> {
            values.forEachIndexed { index, level ->
                val seed = ((index * 47) % 101) / 101f
                val rise = ((phase * (0.035f + seed * 0.035f) + seed) % 1f)
                val x = w * ((index + 0.5f) / values.size) +
                    sin(phase * 1.4f + index) * w * 0.012f
                val y = h * (0.96f - rise * 0.88f)
                val radius = 5f + level.coerceIn(0f, 1f) * 24f + seed * 8f
                val color = rainbowVisualizationColor(index, values.size, baseAlpha)
                drawCircle(
                    color = color.copy(alpha = baseAlpha * 0.16f),
                    radius = radius,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = color.copy(alpha = baseAlpha * 0.82f),
                    radius = radius,
                    center = Offset(x, y),
                    style = Stroke(width = 2.2f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = baseAlpha * 0.72f),
                    radius = radius * 0.18f,
                    center = Offset(x - radius * 0.34f, y - radius * 0.36f),
                )
            }
        }
        PodsVisualizationPreset.METEOR -> {
            values.forEachIndexed { index, level ->
                val seed = ((index * 61) % 113) / 113f
                val travel = ((phase * (0.10f + seed * 0.08f) + seed) % 1f)
                val head = Offset(
                    w * (1.08f - travel * 1.22f),
                    h * (-0.08f + travel * 0.96f) + seed * h * 0.18f,
                )
                val tailLength = minOf(w, h) *
                    (0.10f + level.coerceIn(0f, 1f) * 0.42f)
                val tail = Offset(head.x + tailLength, head.y - tailLength * 0.62f)
                val color = rainbowVisualizationColor(index, values.size, baseAlpha)
                drawLine(
                    color = color.copy(alpha = baseAlpha * 0.28f),
                    start = tail,
                    end = head,
                    strokeWidth = 8f,
                )
                drawLine(
                    color = Color.White.copy(
                        alpha = baseAlpha * (0.28f + level.coerceIn(0f, 1f) * 0.72f),
                    ),
                    start = tail,
                    end = head,
                    strokeWidth = 2.4f,
                )
                drawCircle(
                    color = color,
                    radius = 2.5f + level.coerceIn(0f, 1f) * 5f,
                    center = head,
                )
            }
        }
        PodsVisualizationPreset.TUNNEL -> {
            repeat(9) { layer ->
                val progress = ((phase * 0.16f + layer / 9f) % 1f)
                val scale = 0.10f + progress * 0.92f
                val tunnelWidth = w * scale * (0.88f + bass * 0.16f)
                val tunnelHeight = h * scale * (0.88f + bass * 0.16f)
                val level = values[(layer * 6).coerceIn(0, values.lastIndex)]
                    .coerceIn(0f, 1f)
                drawRoundRect(
                    color = rainbowVisualizationColor(
                        layer * 7,
                        values.size,
                        baseAlpha * (1f - progress) * (0.32f + level * 0.68f),
                        phase * 30f,
                    ),
                    topLeft = Offset(
                        center.x - tunnelWidth / 2f,
                        center.y - tunnelHeight / 2f,
                    ),
                    size = Size(tunnelWidth, tunnelHeight),
                    cornerRadius = CornerRadius(
                        tunnelWidth * 0.18f,
                        tunnelHeight * 0.18f,
                    ),
                    style = Stroke(width = 2.5f + level * 5f),
                )
            }
        }
        PodsVisualizationPreset.DISCO -> {
            val columns = 14
            val rows = 9
            repeat(rows) { row ->
                repeat(columns) { column ->
                    val index = (row * columns + column) % values.size
                    val level = values[index].coerceIn(0f, 1f)
                    val x = w * (column + 0.5f) / columns
                    val y = h * (row + 0.5f) / rows
                    val radius = minOf(w / columns, h / rows) *
                        (0.10f + level * 0.38f)
                    drawCircle(
                        color = rainbowVisualizationColor(
                            index,
                            values.size,
                            baseAlpha * (0.22f + level * 0.78f),
                            phase * 42f,
                        ),
                        radius = radius,
                        center = Offset(x, y),
                    )
                    if (level > 0.62f) {
                        drawCircle(
                            color = Color.White.copy(alpha = baseAlpha * 0.72f),
                            radius = radius * 0.28f,
                            center = Offset(x - radius * 0.28f, y - radius * 0.30f),
                        )
                    }
                }
            }
        }
        PodsVisualizationPreset.SUNSET -> {
            val sunRadius = minOf(w, h) * (0.25f + bass * 0.055f)
            val sunCenter = Offset(center.x, h * 0.58f)
            drawCircle(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFE082).copy(alpha = baseAlpha),
                        Color(0xFFFF7043).copy(alpha = baseAlpha * 0.92f),
                        Color(0xFFEC407A).copy(alpha = baseAlpha * 0.72f),
                    ),
                    startY = sunCenter.y - sunRadius,
                    endY = sunCenter.y + sunRadius,
                ),
                radius = sunRadius,
                center = sunCenter,
            )
            repeat(6) { stripe ->
                val y = sunCenter.y + sunRadius * (0.08f + stripe * 0.15f)
                drawRect(
                    color = Color(0xFF10131A).copy(alpha = baseAlpha * 0.42f),
                    topLeft = Offset(center.x - sunRadius, y),
                    size = Size(sunRadius * 2f, 3f + stripe * 1.6f),
                )
            }
            val slot = w / values.size
            values.forEachIndexed { index, level ->
                val barHeight = h * (0.018f + level.coerceIn(0f, 1f) * 0.30f)
                drawRoundRect(
                    color = rainbowVisualizationColor(
                        index,
                        values.size,
                        baseAlpha * 0.88f,
                    ),
                    topLeft = Offset(
                        slot * index + slot * 0.22f,
                        h - barHeight,
                    ),
                    size = Size(slot * 0.56f, barHeight),
                    cornerRadius = CornerRadius(slot * 0.28f, slot * 0.28f),
                )
            }
        }
        PodsVisualizationPreset.CITY_LIGHTS -> {
            val buildings = 18
            val slot = w / buildings
            repeat(buildings) { building ->
                val level = values[
                    (building * values.size / buildings).coerceIn(0, values.lastIndex)
                ].coerceIn(0f, 1f)
                val buildingHeight = h * (0.16f + level * 0.58f)
                val left = slot * building + slot * 0.10f
                val buildingWidth = slot * 0.80f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF263238).copy(alpha = baseAlpha * 0.82f),
                            Color(0xFF090B12).copy(alpha = baseAlpha * 0.96f),
                        ),
                        startY = h - buildingHeight,
                        endY = h,
                    ),
                    topLeft = Offset(left, h - buildingHeight),
                    size = Size(buildingWidth, buildingHeight),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawRect(
                    color = rainbowVisualizationColor(
                        building * 3,
                        values.size,
                        baseAlpha,
                    ),
                    topLeft = Offset(left, h - buildingHeight),
                    size = Size(buildingWidth, 3f + level * 4f),
                )
                repeat(7) { floor ->
                    repeat(2) { windowColumn ->
                        val windowLevel = values[
                            (building * 3 + floor * 5 + windowColumn * 11) % values.size
                        ].coerceIn(0f, 1f)
                        if (windowLevel > 0.28f) {
                            drawRect(
                                color = Color(0xFFFFE082).copy(
                                    alpha = baseAlpha * windowLevel,
                                ),
                                topLeft = Offset(
                                    left + buildingWidth * (0.18f + windowColumn * 0.42f),
                                    h - buildingHeight + 14f + floor * buildingHeight / 8f,
                                ),
                                size = Size(
                                    buildingWidth * 0.20f,
                                    buildingHeight / 18f,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lớp nền Visualization toàn app: nằm trên nền màu/orb nhưng dưới
 * mọi nội dung, không nhận chạm và độ đậm thấp để không che chữ.
 */
@Composable
fun PodsVisualizationBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { PodsVisualizationStore.init(context) }
    val enabled = PodsVisualizationStore.enabled
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
    val active = enabled && hasPermission
    val (spectrum, _) = rememberPodsSpectrum(active)
    val reduceMotion = rememberReduceMotion()
    val smooth = rememberSmoothedSpectrum(spectrum, active, reduceMotion)
    var phase by remember { mutableFloatStateOf(0f) }
    val latestSmooth by rememberUpdatedState(smooth)
    LaunchedEffect(active, reduceMotion) {
        if (!active || reduceMotion) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameMillis { frame ->
                // Không có nhạc thật thì đóng băng pha, không tự tạo chuyển động giả.
                if (last > 0L && (latestSmooth.maxOrNull() ?: 0f) > 0.025f) {
                    phase += ((frame - last) / 1000f).coerceIn(0f, 0.08f)
                }
                last = frame
            }
            delay(16)
        }
    }
    if (!active) return
    val preset = PodsVisualizationStore.preset
    val intensity = PodsVisualizationStore.intensity
    Canvas(modifier = modifier) {
        drawVisualizationPreset(
            preset = preset,
            spectrum = smooth,
            alphaScale = 0.05f + intensity * 0.23f,
            phase = phase,
        )
    }
}

/** Nội dung popup Visualization trong thẻ Ứng dụng. */
@Composable
fun PodsVisualizationSettings() {
    val context = LocalContext.current
    remember(context) { PodsVisualizationStore.init(context) }
    val palette = podsPalette()
    var denied by remember { mutableStateOf(false) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) {
            denied = false
            PodsVisualizationStore.setEnabled(context, true)
        } else {
            denied = true
            PodsVisualizationStore.setEnabled(context, false)
        }
    }
    val enabled = PodsVisualizationStore.enabled
    val active = enabled && hasPermission
    val (spectrum, failed) = rememberPodsSpectrum(active)
    val reduceMotion = rememberReduceMotion()
    val smooth = rememberSmoothedSpectrum(spectrum, active, reduceMotion)
    var phase by remember { mutableFloatStateOf(0f) }
    val latestSmooth by rememberUpdatedState(smooth)
    LaunchedEffect(active, reduceMotion) {
        if (!active || reduceMotion) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameMillis { frame ->
                // Không có nhạc thật thì đóng băng pha, không tự tạo chuyển động giả.
                if (last > 0L && (latestSmooth.maxOrNull() ?: 0f) > 0.025f) {
                    phase += ((frame - last) / 1000f).coerceIn(0f, 0.08f)
                }
                last = frame
            }
            delay(16)
        }
    }

    Column {
        PodsToggleRow(
            title = tr(R.string.eq_visualization),
            subtitle = tr(R.string.app_visualization_subtitle),
            checked = active,
            icon = PodsIcons.SoundWave,
            iconTint = PodsColors.Violet,
            onCheckedChange = { checked ->
                if (!checked) {
                    denied = false
                    PodsVisualizationStore.setEnabled(context, false)
                } else if (hasPermission) {
                    denied = false
                    PodsVisualizationStore.setEnabled(context, true)
                } else {
                    // Chỉ xin quyền ghi âm đúng lúc người dùng bật.
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
        val note = when {
            denied || (enabled && !hasPermission) ->
                tr(R.string.eq_visualization_denied)
            enabled && failed -> tr(R.string.eq_visualization_unavailable)
            else -> null
        }
        if (note != null) {
            Text(
                text = note,
                fontSize = 12.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        Text(
            text = tr(R.string.app_visualization_preview),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(154.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (palette.isDark) Color(0xFF10131A) else Color(0xFF171B22),
                )
                .border(1.dp, palette.cardBorder, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVisualizationPreset(
                    preset = PodsVisualizationStore.preset,
                    spectrum = smooth,
                    alphaScale = 0.28f +
                        PodsVisualizationStore.intensity * 0.62f,
                    phase = phase,
                )
            }
            if (!active || (smooth.maxOrNull() ?: 0f) < 0.03f) {
                Text(
                    text = tr(R.string.app_visualization_no_music),
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        PodsSliderRow(
            title = tr(R.string.app_visualization_intensity),
            value = PodsVisualizationStore.intensity,
            valueRange = 0.15f..1f,
            valueLabel = "${(PodsVisualizationStore.intensity * 100).toInt()}%",
            enabled = enabled,
            onValueChange = {
                PodsVisualizationStore.setIntensity(context, it)
            },
        )

        Spacer(modifier = Modifier.height(4.dp))
        PodsVisualizationPreset.entries.chunked(3).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowPresets.forEach { preset ->
                    val selected = PodsVisualizationStore.preset == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) {
                                    PodsColors.AccentGradient
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(palette.pillTrack, palette.pillTrack),
                                    )
                                },
                            )
                            .border(
                                1.dp,
                                palette.cardBorder,
                                RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                PodsVisualizationStore.setPreset(context, preset)
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = preset.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            color = if (selected) {
                                Color.White
                            } else {
                                palette.textPrimary
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
                repeat(3 - rowPresets.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
