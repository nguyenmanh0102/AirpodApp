/*
    Pods - EQ tham số dùng chung cho EQ thiết bị hãng khác (10 dải)
    và EQ AirPods (3 dải): đường cong đáp tuyến tổng, mỗi dải là một
    vùng màu bán trong suốt riêng chồng nhau, điểm nút tại tần số
    trung tâm kéo dọc để chỉnh mức. Phổ tần số nhạc đang phát
    (visualization) vẽ mờ phía sau đường cong, lấy thật từ
    Visualizer hệ thống gắn phiên đầu ra chung; không có dữ liệu thì
    phổ phẳng, không vẽ phổ giả.

    Tần số trung tâm cố định theo dải phần cứng/preset nên kéo ngang
    chỉ chuyển dải đang chọn, không đổi tần số hay Q: ánh xạ xuống
    EQ hệ thống vẫn theo mức từng dải như trước.

    Trục tần số luôn chạy trái sang phải (thấp -> cao) kể cả ở ngôn
    ngữ RTL, đúng quy ước biểu đồ âm thanh; phần chữ còn lại vẫn
    theo hướng ngôn ngữ của app.
*/

package com.vmtt.podsfake.presentation.design

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vmtt.podsfake.i18n.PodsStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.roundToInt

/** Màu riêng từng dải, chạy theo phổ thấp -> cao như EQ tham số. */
private val EQ_BAND_COLORS = listOf(
    Color(0xFFE5484D), // đỏ
    Color(0xFFF76B15), // cam
    Color(0xFFFFB224), // hổ phách
    Color(0xFFB8D62E), // vàng xanh
    Color(0xFF30C453), // xanh lá
    Color(0xFF12B5A5), // ngọc
    Color(0xFF2BB3E8), // xanh da trời
    Color(0xFF3E7BFA), // xanh dương
    Color(0xFF8E4EC6), // tím
    Color(0xFFD6409F), // hồng tím
)

private fun bandColor(index: Int, count: Int): Color {
    if (count <= 1) return EQ_BAND_COLORS[5]
    val pos = index.toFloat() / (count - 1) * (EQ_BAND_COLORS.size - 1)
    val lo = pos.toInt().coerceIn(0, EQ_BAND_COLORS.size - 2)
    val frac = pos - lo
    val a = EQ_BAND_COLORS[lo]
    val b = EQ_BAND_COLORS[lo + 1]
    return Color(
        red = a.red + (b.red - a.red) * frac,
        green = a.green + (b.green - a.green) * frac,
        blue = a.blue + (b.blue - a.blue) * frac,
    )
}

/**
 * Đáp tuyến của một dải tại vị trí x (0..1 theo thang log tần số):
 * dải đầu/cuối dạng shelf, dải giữa dạng chuông (bell) như EQ tham
 * số thật.
 */
private fun bandResponse(
    x: Float,
    index: Int,
    count: Int,
    levelDb: Float,
): Float {
    val center = (index + 0.5f) / count
    val sigma = 0.62f / count
    return when {
        count == 1 -> levelDb
        index == 0 -> levelDb / (1f + exp((x - center) / (sigma * 0.72f)))
        index == count - 1 ->
            levelDb / (1f + exp((center - x) / (sigma * 0.72f)))
        else -> {
            val d = (x - center) / sigma
            levelDb * exp(-0.5f * d * d)
        }
    }
}

/**
 * EQ tham số: vùng màu từng dải + đường cong tổng + điểm nút kéo
 * dọc, visualization phổ nhạc ẩn dưới.
 *
 * @param freqLabels nhãn dưới mỗi dải (ví dụ "31", "62", ..., "16k"
 * hoặc TRẦM/TRUNG/CAO cho AirPods).
 * @param levelsDb mức từng dải theo dB, cùng thứ tự với [freqLabels].
 * @param detailLabels nhãn chi tiết của dải đang chạm (ví dụ
 * "250 Hz"); rỗng thì dùng [freqLabels].
 * @param onLevelChange gọi khi kéo điểm nút, mức dB mới đã kẹp trong
 * [minDb]..[maxDb].
 */
@Composable
fun PodsEqGraph(
    freqLabels: List<String>,
    levelsDb: List<Float>,
    minDb: Float,
    maxDb: Float,
    onLevelChange: (index: Int, levelDb: Float) -> Unit,
    modifier: Modifier = Modifier,
    detailLabels: List<String> = freqLabels,
    enabled: Boolean = true,
    /** false = chỉ xem trong thẻ, chạm mở popup mới chỉnh được. */
    interactive: Boolean = true,
    visualizationActive: Boolean = true,
) {
    val count = freqLabels.size
    if (count == 0) return
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Visualization dùng chung một lựa chọn duy nhất trong
    // Cài đặt -> Ứng dụng -> Tương tác & trợ năng; EQ không còn
    // công tắc riêng và không tự xin quyền ghi âm khi mở thẻ/popup.
    remember(context) { PodsVisualizationStore.init(context) }
    val vizEnabled = PodsVisualizationStore.enabled
    val hasRecordPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
    val (spectrum, _) = rememberPodsSpectrum(
        enabled = visualizationActive && vizEnabled && hasRecordPermission,
    )
    // Nội suy từng khung hình + vệt đỉnh mờ để cột tròn chuyển động
    // mềm như ảnh mẫu, vẫn bám dữ liệu phổ thật từ Visualizer.
    val latestSpectrum by rememberUpdatedState(spectrum)
    var smoothSpectrum by remember { mutableStateOf<List<Float>>(emptyList()) }
    var peakSpectrum by remember { mutableStateOf<List<Float>>(emptyList()) }
    LaunchedEffect(visualizationActive, vizEnabled, hasRecordPermission) {
        if (!visualizationActive || !vizEnabled || !hasRecordPermission) {
            smoothSpectrum = emptyList()
            peakSpectrum = emptyList()
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis { }
            val target = latestSpectrum
            if (target.isEmpty()) {
                if (smoothSpectrum.isNotEmpty()) {
                    smoothSpectrum = smoothSpectrum.map { it * 0.88f }
                    peakSpectrum = peakSpectrum.map { it * 0.96f }
                }
                delay(50)
                continue
            }
            val previous = smoothSpectrum
            val previousPeak = peakSpectrum
            val next = target.mapIndexed { index, level ->
                val old = previous.getOrElse(index) { 0f }
                val factor = if (level > old) 0.34f else 0.11f
                old + (level - old) * factor
            }
            smoothSpectrum = next
            peakSpectrum = next.mapIndexed { index, level ->
                maxOf(level, previousPeak.getOrElse(index) { 0f } * 0.985f)
            }
        }
    }

    // Mức hiển thị có hoạt ảnh: chạm preset thì vùng màu, đường cong
    // và điểm nút trượt mượt tới mức mới; đang kéo dải nào thì dải
    // đó bám tay.
    val anims = remember(count) {
        List(count) { Animatable(levelsDb.getOrElse(it) { 0f }) }
    }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var activeIndex by remember { mutableIntStateOf(count / 2) }
    var lastTickDb by remember { mutableIntStateOf(0) }
    LaunchedEffect(levelsDb, draggingIndex) {
        levelsDb.forEachIndexed { index, target ->
            if (index != draggingIndex && index < anims.size) {
                launch {
                    anims[index].animateTo(
                        target.coerceIn(minDb, maxDb),
                        tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    )
                }
            }
        }
    }
    val displayed = anims.map { it.value }

    fun fraction(levelDb: Float): Float =
        ((levelDb - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)

    fun indexForX(x: Float, width: Float): Int =
        (x / width * count).toInt().coerceIn(0, count - 1)

    // pointerInput không khởi động lại khi callback đổi: luôn gọi bản mới nhất.
    val latestOnLevelChange by rememberUpdatedState(onLevelChange)

    fun applyDrag(x: Float, y: Float, width: Float, height: Float) {
        val index = indexForX(x, width)
        val newDb = (minDb + (1f - y / height) * (maxDb - minDb))
            .coerceIn(minDb, maxDb)
        if (index != activeIndex) {
            activeIndex = index
            haptics(PodsHaptic.TICK)
        }
        val tickDb = newDb.roundToInt()
        if (tickDb != lastTickDb) {
            lastTickDb = tickDb
            haptics(PodsHaptic.TICK)
        }
        scope.launch { anims[index].snapTo(newDb) }
        latestOnLevelChange(index, newDb)
    }

    Column(modifier = modifier) {
        // Dải đang chạm: tên tần số + mức dB, chấm màu của dải, một
        // dòng duy nhất nên không chồng chữ ở bất kỳ ngôn ngữ nào.
        val activeLevel = displayed.getOrElse(activeIndex) { 0f }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(bandColor(activeIndex, count)),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = detailLabels.getOrElse(activeIndex) { "" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
            }
            Text(
                text = "%+.1f dB".format(PodsStrings.locale(), activeLevel),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = bandColor(activeIndex, count),
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val graphHeight = 210.dp
                val columnWidth = maxWidth / count
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(graphHeight)
                        .clip(
                            androidx.compose.foundation.shape.RoundedCornerShape(
                                18.dp,
                            ),
                        )
                        .background(
                            if (palette.isDark) {
                                Color(0xFF10131A)
                            } else {
                                Color(0xFF14181F)
                            },
                        )
                        .semantics {
                            contentDescription =
                                detailLabels.getOrElse(activeIndex) { "" }
                        }
                        .pointerInput(count, enabled, interactive, minDb, maxDb) {
                            if (!enabled || !interactive) return@pointerInput
                            detectTapGestures { offset ->
                                draggingIndex = indexForX(
                                    offset.x,
                                    size.width.toFloat(),
                                )
                                applyDrag(
                                    offset.x,
                                    offset.y,
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                )
                                draggingIndex = -1
                                haptics(PodsHaptic.TICK)
                            }
                        }
                        .pointerInput(count, enabled, interactive, minDb, maxDb) {
                            if (!enabled || !interactive) return@pointerInput
                            detectDragGestures(
                                onDragStart = { offset ->
                                    draggingIndex = indexForX(
                                        offset.x,
                                        size.width.toFloat(),
                                    )
                                    lastTickDb = displayed
                                        .getOrElse(draggingIndex) { 0f }
                                        .roundToInt()
                                    applyDrag(
                                        offset.x,
                                        offset.y,
                                        size.width.toFloat(),
                                        size.height.toFloat(),
                                    )
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    haptics(PodsHaptic.TICK)
                                },
                                onDragCancel = { draggingIndex = -1 },
                            ) { change, _ ->
                                change.consume()
                                draggingIndex = indexForX(
                                    change.position.x,
                                    size.width.toFloat(),
                                )
                                applyDrag(
                                    change.position.x,
                                    change.position.y,
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                )
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        fun yFor(levelDb: Float): Float =
                            h * (1f - fraction(levelDb))
                        val zeroY = yFor(0f)
                        val steps = 120

                        // Visualization ẩn dưới như ảnh mẫu: cột tròn
                        // đầu bo trắng mờ đối xứng quanh trục 0 dB,
                        // vệt đỉnh sáng mờ phía sau, nội suy khung
                        // hình ở trên nên chuyển động mềm.
                        if (smoothSpectrum.isNotEmpty()) {
                            val bins = smoothSpectrum.size
                            val slot = w / bins
                            val barWidth = (slot * 0.52f).coerceAtLeast(3f)
                            val maxHalfHeight = h * 0.43f
                            fun drawSpectrumBars(
                                values: List<Float>,
                                alpha: Float,
                                widthScale: Float,
                            ) {
                                values.forEachIndexed { i, level ->
                                    val normalized = level.coerceIn(0f, 1f)
                                    val halfHeight =
                                        (0.035f + normalized * 0.965f) *
                                            maxHalfHeight
                                    val barW = barWidth * widthScale
                                    val left = slot * i + (slot - barW) / 2f
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = alpha),
                                        topLeft = Offset(
                                            left,
                                            zeroY - halfHeight,
                                        ),
                                        size = Size(barW, halfHeight * 2f),
                                        cornerRadius = CornerRadius(
                                            barW / 2f,
                                            barW / 2f,
                                        ),
                                    )
                                }
                            }
                            drawSpectrumBars(peakSpectrum, 0.16f, 1.18f)
                            drawSpectrumBars(smoothSpectrum, 0.42f, 1f)
                        }

                        // Lưới ngang: mức cao nhất, 0 dB, mức thấp nhất.
                        listOf(maxDb, 0f, minDb).forEach { gridDb ->
                            val y = yFor(gridDb)
                            drawLine(
                                color = Color.White.copy(
                                    alpha = if (gridDb == 0f) 0.35f else 0.14f,
                                ),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = if (gridDb == 0f) 2f else 1.2f,
                            )
                        }
                        // Lưới dọc mờ tại tâm mỗi dải.
                        for (index in 0 until count) {
                            val x = w * (index + 0.5f) / count
                            drawLine(
                                color = Color.White.copy(alpha = 0.07f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1f,
                            )
                        }

                        // Vùng màu từng dải chồng nhau; dải đang chạm
                        // sáng hơn để thấy rõ đang chỉnh dải nào.
                        for (index in 0 until count) {
                            val level = displayed.getOrElse(index) { 0f }
                            val color = bandColor(index, count)
                            val active = index == activeIndex
                            val bandPath = Path().apply {
                                moveTo(0f, zeroY)
                                for (step in 0..steps) {
                                    val xNorm = step.toFloat() / steps
                                    val response = bandResponse(
                                        xNorm,
                                        index,
                                        count,
                                        level,
                                    )
                                    lineTo(xNorm * w, yFor(response))
                                }
                                lineTo(w, zeroY)
                                close()
                            }
                            drawPath(
                                path = bandPath,
                                color = color.copy(
                                    alpha = if (active) 0.5f else 0.3f,
                                ),
                            )
                            val bandLine = Path().apply {
                                for (step in 0..steps) {
                                    val xNorm = step.toFloat() / steps
                                    val response = bandResponse(
                                        xNorm,
                                        index,
                                        count,
                                        level,
                                    )
                                    val px = xNorm * w
                                    val py = yFor(response)
                                    if (step == 0) moveTo(px, py) else lineTo(px, py)
                                }
                            }
                            drawPath(
                                path = bandLine,
                                color = color.copy(
                                    alpha = if (active) 0.95f else 0.65f,
                                ),
                                style = Stroke(width = if (active) 3f else 2f),
                            )
                        }

                        // Đường cong đáp tuyến tổng: tổng các dải.
                        val totalPath = Path().apply {
                            for (step in 0..steps) {
                                val xNorm = step.toFloat() / steps
                                var sum = 0f
                                for (index in 0 until count) {
                                    sum += bandResponse(
                                        xNorm,
                                        index,
                                        count,
                                        displayed.getOrElse(index) { 0f },
                                    )
                                }
                                val px = xNorm * w
                                val py = yFor(sum.coerceIn(minDb, maxDb))
                                if (step == 0) moveTo(px, py) else lineTo(px, py)
                            }
                        }
                        drawPath(
                            path = totalPath,
                            color = Color.White.copy(alpha = 0.92f),
                            style = Stroke(width = 4f),
                        )

                        // Điểm nút tại tần số trung tâm từng dải.
                        for (index in 0 until count) {
                            val level = displayed.getOrElse(index) { 0f }
                            val center = Offset(
                                w * (index + 0.5f) / count,
                                yFor(level),
                            )
                            val active = index == activeIndex
                            drawCircle(
                                color = bandColor(index, count),
                                radius = if (active) 15f else 11f,
                                center = center,
                            )
                            drawCircle(
                                color = Color.White,
                                radius = if (active) 15f else 11f,
                                center = center,
                                style = Stroke(width = if (active) 4f else 3f),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = if (active) 4.5f else 3.5f,
                                center = center,
                            )
                        }
                    }
                }
                // Nhãn tần số dưới mỗi dải, cùng bề rộng cột nên
                // không bao giờ chồng nhau.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    freqLabels.forEachIndexed { index, label ->
                        Text(
                            text = label,
                            fontSize = if (count > 5) 10.sp else 12.sp,
                            fontWeight = if (index == activeIndex) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            color = if (index == activeIndex) {
                                bandColor(index, count)
                            } else {
                                palette.textSecondary
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(columnWidth),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "%+.0f dB".format(PodsStrings.locale(), minDb),
                        fontSize = 10.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    Text(
                        text = "%+.0f dB".format(PodsStrings.locale(), maxDb),
                        fontSize = 10.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

    }
}
