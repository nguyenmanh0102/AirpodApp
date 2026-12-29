/*
    Pods - AirPods companion app for Android
    Tab Nhịp tim: mặt đồng hồ đo tròn lấy cảm hứng từ đồng hồ bấm
    giờ, nhưng thiết kế theo ngôn ngữ riêng của Pods — vòng cung
    gradient xanh -> tím -> hồng, kim hồng, mặt kính/Miuix theo lựa
    chọn giao diện, mặt phụ hiển thị nhịp trung bình của phiên đo.
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.vmtt.podsfake.core.data.apple.BuddyState
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsPalette
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.viewmodel.AppleUiState
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.repository.HeartRateHistorySession
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.debounce
import kotlin.time.Duration.Companion.milliseconds

// Thang đo của mặt đồng hồ Pods: 40-200 bpm trên cung 270 độ.
private const val BPM_MIN = 40f
private const val BPM_MAX = 200f
private const val DIAL_START_DEG = 135f
private const val DIAL_SWEEP_DEG = 270f

private fun bpmToAngle(bpm: Float): Float =
    DIAL_START_DEG + ((bpm.coerceIn(BPM_MIN, BPM_MAX) - BPM_MIN) /
        (BPM_MAX - BPM_MIN)) * DIAL_SWEEP_DEG

private fun heartRateZone(bpm: Int): String = when {
    bpm < 60 -> tr(R.string.ui_95028c02c3)
    bpm <= 100 -> tr(R.string.ui_7a1fa86972)
    bpm <= 130 -> tr(R.string.ui_67f8412d21)
    bpm <= 160 -> tr(R.string.ui_ad5fa4aedc)
    else -> tr(R.string.ui_4cc8b66b7d)
}

@Composable
fun HeartRateRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshHeartRateHistory() }
    HeartRateScreen(
        uiState = uiState,
        navigateBack = navigateBack,
        startHr = viewModel::startHr,
        stopHr = viewModel::stopHr,
        setHrRange = viewModel::setHrRange,
        updateSettings = viewModel::updateSettings,
        clearHeartRateHistory = viewModel::clearHeartRateHistory
    )
}

@Composable
fun HeartRateScreen(
    uiState: AppleUiState,
    navigateBack: (() -> Unit)?,
    startHr: () -> Unit,
    stopHr: () -> Unit,
    setHrRange: (ClosedRange<Long>) -> Unit,
    updateSettings: (transform: (AppleSettings) -> AppleSettings) -> Unit,
    clearHeartRateHistory: () -> Unit = {}
) {
    val palette = podsPalette()
    val state = uiState.state
    val scrollState = rememberScrollState()

    val healthPermissions = rememberPermissionState(
        HealthPermission.getWritePermission(HeartRateRecord::class)
    )

    val bpm = state.currentHeartRate?.bpm
    val isActive = state.hrmState == BuddyState.ACTIVE && bpm != null

    // Mẫu của phiên đo hiện tại để tính trung bình/thấp nhất/cao nhất
    // thật, không bịa số.
    val sessionSamples = remember { mutableStateListOf<Int>() }
    var lastSampleTimestamp by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(state.hrmState) {
        if (state.hrmState == BuddyState.INACTIVE) {
            sessionSamples.clear()
            lastSampleTimestamp = null
        }
    }
    LaunchedEffect(state.currentHeartRate) {
        val sample = state.currentHeartRate ?: return@LaunchedEffect
        val timestamp = sample.timestamp.toEpochMilliseconds()
        if (timestamp != lastSampleTimestamp && sample.bpm > 0) {
            lastSampleTimestamp = timestamp
            sessionSamples += sample.bpm
            while (sessionSamples.size > 600) {
                sessionSamples.removeAt(0)
            }
        }
    }

    val averageBpm = if (sessionSamples.isNotEmpty()) {
        sessionSamples.average().roundToInt()
    } else null
    val minBpm = sessionSamples.minOrNull()
    val maxBpm = sessionSamples.maxOrNull()
    val settings = uiState.settings
    var showHeartRateAlert by remember { mutableStateOf(false) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showFullHistory by remember { mutableStateOf(false) }
    val heartRateAlertSlider = remember {
        mutableFloatStateOf(settings.hrmAlertThreshold.toFloat())
    }
    LaunchedEffect(heartRateAlertSlider) {
        snapshotFlow { heartRateAlertSlider.floatValue }
            .debounce(250.milliseconds)
            .collect { value ->
                updateSettings { it.copy(hrmAlertThreshold = value.toInt()) }
            }
    }

    PodsDeepScaffold(
        title = tr(R.string.ui_fe135b6bf5),
        navigateBack = navigateBack,
        subtitle = when (state.hrmState) {
            BuddyState.INACTIVE -> tr(R.string.ui_f1e81c2c16)
            BuddyState.WAITING -> tr(R.string.ui_5a27317d69)
            BuddyState.ACTIVE -> tr(R.string.ui_80482854dd)
        },
        actions = {
            HeartRateAlertButton(
                enabled = settings.hrmAlertEnabled,
                palette = palette,
                onClick = {
                    heartRateAlertSlider.floatValue =
                        settings.hrmAlertThreshold.toFloat()
                    showHeartRateAlert = true
                }
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // Mặt đo là nhân vật chính: nới rộng vào phần đệm của
                // khung màn hình, chỉ chừa 4dp mỗi bên.
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val dialSize = maxWidth + 24.dp
                    HeartRateDial(
                        bpm = if (isActive) bpm else null,
                        averageBpm = averageBpm,
                        buddyState = state.hrmState,
                        palette = palette,
                        modifier = Modifier
                            .offset(x = (-12).dp)
                            .size(dialSize)
                    )
                }

                // Thẻ sóng nhịp tim luôn hiện dưới mặt đồng hồ: chưa đo
                // là đường nền phẳng, ấn đo là sóng ECG chạy theo bpm thật.
                Spacer(modifier = Modifier.height(6.dp))
                HeartRateWave(
                    bpm = if (isActive) bpm else null,
                    samples = sessionSamples,
                    palette = palette
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Thống kê phiên đo thật.
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatChip(
                        label = tr(R.string.ui_be7ce38fcd),
                        value = averageBpm?.let { "$it" } ?: "--",
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    StatChip(
                        label = tr(R.string.ui_e7c8383aeb),
                        value = minBpm?.let { "$it" } ?: "--",
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    StatChip(
                        label = tr(R.string.ui_926e45b74c),
                        value = maxBpm?.let { "$it" } ?: "--",
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))

                HeartRateHistoryCard(
                    history = uiState.heartRateHistory,
                    palette = palette,
                    onViewAllClick = { showFullHistory = true }
                )

                AnimatedVisibility(visible = !healthPermissions.status.isGranted) {
                    PodsSection(title = "Health Connect") {
                        PodsRow(
                            title = tr(R.string.ui_7d3e6b729d),
                            subtitle = tr(R.string.ui_5213c34526),
                            icon = PodsIcons.HeartPlus,
                            iconTint = PodsColors.Violet,
                            onClick = { healthPermissions.launchPermissionRequest() }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(132.dp))
            }

            // Nút tròn lớn bắt đầu/dừng đo cố định dưới cùng, gradient Pods.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MeasureButton(
                    buddyState = state.hrmState,
                    palette = palette,
                    onClick = {
                        if (state.hrmState == BuddyState.INACTIVE) startHr() else stopHr()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (state.hrmState) {
                        BuddyState.INACTIVE -> tr(R.string.ui_9323ed29b4)
                        BuddyState.WAITING -> tr(R.string.ui_5a27317d69)
                        BuddyState.ACTIVE -> tr(R.string.ui_71538e26d1)
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
            }

            if (showFullHistory) {
                PodsOptionSheet(
                    onDismiss = { showFullHistory = false },
                    title = tr(R.string.heart_history_title),
                    scrollable = false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        uiState.heartRateHistory.take(20)
                            .forEachIndexed { index, session ->
                                if (index > 0) PodsDivider()
                                HeartRateHistoryRow(session)
                            }
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.heart_history_clear),
                            icon = PodsIcons.Trash,
                            iconTint = PodsColors.Violet,
                            onClick = {
                                showFullHistory = false
                                showClearHistory = true
                            }
                        )
                    }
                }
            }

            if (showClearHistory) {
                PodsOptionSheet(
                    onDismiss = { showClearHistory = false },
                    title = tr(R.string.heart_history_clear_title),
                    subtitle = tr(R.string.heart_history_clear_body)
                ) {
                    PodsPrimaryButton(
                        text = tr(R.string.heart_history_clear),
                        onClick = {
                            clearHeartRateHistory()
                            showClearHistory = false
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PodsRow(
                        title = tr(R.string.cancel),
                        onClick = { showClearHistory = false }
                    )
                }
            }

            if (showHeartRateAlert) {
                HeartRateAlertSheet(
                    enabled = settings.hrmAlertEnabled,
                    threshold = settings.hrmAlertThreshold,
                    sliderValue = heartRateAlertSlider.floatValue,
                    paused = settings.hrmAlertEnabled &&
                        state.hrmState == BuddyState.INACTIVE,
                    palette = palette,
                    onEnabledChange = { enabled ->
                        updateSettings { it.copy(hrmAlertEnabled = enabled) }
                        if (enabled && state.hrmState == BuddyState.INACTIVE) {
                            startHr()
                        }
                    },
                    onSliderChange = { heartRateAlertSlider.floatValue = it },
                    onDismiss = { showHeartRateAlert = false }
                )
            }
        }
    }
}

/**
 * Thẻ lịch sử thu nhỏ: chỉ hiện tối đa 3 phiên gần nhất; chạm
 * "Xem tất cả" mở popup đầy đủ kèm xoá lịch sử.
 */
@Composable
private fun HeartRateHistoryCard(
    history: List<HeartRateHistorySession>,
    palette: PodsPalette,
    onViewAllClick: () -> Unit
) {
    PodsSection(title = tr(R.string.heart_history_title)) {
        if (history.isEmpty()) {
            PodsRow(
                title = tr(R.string.heart_history_empty_title),
                subtitle = tr(R.string.heart_history_empty_body),
                icon = PodsIcons.HeartPulse,
                iconTint = PodsColors.Violet
            )
        } else {
            history.take(3).forEachIndexed { index, session ->
                if (index > 0) PodsDivider()
                HeartRateHistoryRow(session)
            }
            if (history.size > 3) {
                PodsDivider()
                PodsRow(
                    title = tr(R.string.heart_history_view_all, history.size),
                    icon = PodsIcons.HeartPulse,
                    iconTint = PodsColors.Violet,
                    onClick = onViewAllClick
                )
            }
        }
    }
}

@Composable
private fun HeartRateHistoryRow(session: HeartRateHistorySession) {
    val dateTime = DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM,
        DateFormat.SHORT,
        PodsStrings.locale()
    ).format(Date(session.startMs))
    val durationSeconds = (session.durationMs / 1_000L).toInt()
    val duration = if (durationSeconds >= 60) {
        tr(
            R.string.heart_history_duration_minutes,
            durationSeconds / 60,
            durationSeconds % 60
        )
    } else {
        tr(R.string.heart_history_duration_seconds, durationSeconds)
    }
    PodsRow(
        title = dateTime,
        subtitle = tr(
            R.string.heart_history_session,
            session.minBpm,
            session.maxBpm,
            duration
        ),
        icon = PodsIcons.HeartPulse,
        iconTint = PodsColors.Violet,
        value = tr(
            R.string.heart_history_average,
            session.averageBpm
        )
    )
}

/** Nút cài đặt cảnh báo nhỏ ở góc trên bên phải tab Nhịp tim. */
@Composable
private fun HeartRateAlertButton(
    enabled: Boolean,
    palette: PodsPalette,
    onClick: () -> Unit
) {
    val (pressSource, press) = rememberLiquidGlassPress()
    Box(
        modifier = Modifier
            .then(
                if (palette.isGlass) {
                    Modifier
                        .liquidGlassPressScale(press)
                        .liquidGlassRefraction(
                            cornerRadius = 21.dp,
                            strength = 15f,
                            dispersion = 4.5f,
                            press = press
                        )
                } else Modifier
            )
            .size(42.dp)
            .clip(CircleShape)
            .background(palette.cardColor)
            .then(
                if (palette.isGlass || palette.isDark) {
                    Modifier.border(1.dp, palette.cardBorder, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = PodsIcons.Sliders,
            contentDescription = tr(R.string.ui_512be72b1e),
            tint = if (enabled) PodsColors.PulsePink else palette.textPrimary,
            modifier = Modifier.size(21.dp)
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(PodsColors.PulsePink)
            )
        }
    }
}

/**
 * Sóng nhịp tim trực quan khi ấn đo. Tốc độ quét và biên độ lấy
 * theo bpm/mẫu thật của phiên; lúc chờ tín hiệu chỉ có đường nền và
 * chấm quét, không bịa bpm. Dừng đo là sóng biến mất cùng khối này.
 */
@Composable
private fun HeartRateWave(
    bpm: Int?,
    samples: List<Int>,
    palette: PodsPalette
) {
    val waveBpm = (bpm ?: 60).coerceIn(40, 200)
    val transition = rememberInfiniteTransition(label = "hr_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (60_000 / waveBpm).coerceIn(300, 1500)),
            repeatMode = RepeatMode.Restart
        ),
        label = "hr_wave_phase"
    )
    val recent = samples.takeLast(12)
    val variation = if (recent.size > 1) {
        (recent.max() - recent.min()).coerceIn(0, 40) / 40f
    } else 0f
    val amplitudeScale = 0.72f + variation * 0.28f
    val corner = 24.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .then(
                if (palette.isGlass) {
                    Modifier.liquidGlassRefraction(cornerRadius = corner)
                } else Modifier
            )
            .clip(RoundedCornerShape(corner))
            .background(
                if (palette.isGlass) {
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.20f),
                            Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.07f)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(palette.cardColor, palette.cardColor))
                }
            )
            .then(
                if (palette.isGlass || palette.isDark) {
                    Modifier.border(1.dp, palette.cardBorder, RoundedCornerShape(corner))
                } else Modifier
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(R.string.heart_wave_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = bpm?.let { "$it bpm" } ?: "-- bpm",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (bpm != null) PodsColors.PulsePink
                    else palette.textSecondary
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
            val midY = size.height * 0.56f
            val gridColor = palette.textSecondary.copy(alpha = 0.13f)
            for (i in 1..3) {
                val y = size.height * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            for (i in 1..7) {
                val x = size.width * i / 8f
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
            if (bpm == null) {
                drawLine(
                    color = palette.textSecondary.copy(alpha = 0.55f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = PodsColors.PulsePink,
                    radius = 4.dp.toPx(),
                    center = Offset(size.width * phase, midY)
                )
                return@Canvas
            }
            val beatsAcross = 3f
            val path = Path()
            val steps = 360
            for (i in 0..steps) {
                val x = size.width * i / steps
                val cycle = ((i.toFloat() / steps) * beatsAcross + phase) % 1f
                val value = ecgValue(cycle) * amplitudeScale
                val y = midY - value * size.height * 0.38f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = PodsColors.PulsePink.copy(alpha = 0.28f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    listOf(PodsColors.ElectricBlue, PodsColors.Violet, PodsColors.PulsePink)
                ),
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )
            val headCycle = phase % 1f
            val headY = midY - ecgValue(headCycle) * amplitudeScale * size.height * 0.38f
            drawCircle(PodsColors.PulsePink.copy(alpha = 0.30f), 9.dp.toPx(), Offset(size.width, headY))
            drawCircle(Color.White, 3.5.dp.toPx(), Offset(size.width, headY))
            }
        }
    }
}

private fun ecgValue(cycle: Float): Float {
    fun bump(center: Float, width: Float, height: Float): Float {
        val distance = kotlin.math.abs(cycle - center)
        return if (distance >= width) 0f else {
            val t = 1f - distance / width
            height * t * t * (3f - 2f * t)
        }
    }
    return bump(0.18f, 0.07f, 0.16f) -
        bump(0.34f, 0.025f, 0.18f) +
        bump(0.39f, 0.035f, 1f) -
        bump(0.45f, 0.03f, 0.28f) +
        bump(0.68f, 0.10f, 0.28f)
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    palette: PodsPalette,
    modifier: Modifier = Modifier
) {
    val corner = 20.dp
    Column(
        modifier = modifier
            .then(
                if (palette.isGlass) {
                    Modifier.liquidGlassRefraction(cornerRadius = corner)
                } else Modifier
            )
            .clip(RoundedCornerShape(corner))
            .background(
                if (palette.isGlass) {
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.20f),
                            Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.07f)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(palette.cardColor, palette.cardColor))
                }
            )
            .then(
                if (palette.isGlass || palette.isDark) {
                    Modifier.border(1.dp, palette.cardBorder, RoundedCornerShape(corner))
                } else Modifier
            )
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Text(
            text = "$label · bpm",
            fontSize = 11.sp,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun MeasureButton(
    buddyState: BuddyState,
    palette: PodsPalette,
    onClick: () -> Unit
) {
    val (pressSource, press) = rememberLiquidGlassPress()
    Box(
        modifier = Modifier
            .then(
                if (palette.isGlass) {
                    Modifier
                        .liquidGlassPressScale(press)
                        .liquidGlassRefraction(
                            cornerRadius = 36.dp,
                            strength = 16f,
                            dispersion = 4.5f,
                            press = press
                        )
                } else Modifier
            )
            .size(72.dp)
            .clip(CircleShape)
            .background(PodsColors.AccentGradient)
            .then(
                if (palette.isGlass) {
                    Modifier.border(1.dp, palette.cardBorder, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = when (buddyState) {
                BuddyState.INACTIVE -> PodsIcons.HeartPulse
                BuddyState.WAITING -> PodsIcons.HeartPulse
                BuddyState.ACTIVE -> PodsIcons.Stop
            },
            contentDescription = if (buddyState == BuddyState.INACTIVE) {
                tr(R.string.ui_8f06d7613a)
            } else {
                tr(R.string.ui_276dedef3c)
            },
            modifier = Modifier.size(30.dp),
            tint = Color.White
        )
    }
}

/**
 * Mặt đồng hồ đo nhịp tim của Pods: cung gradient 40-200 bpm, vạch
 * chia và số quanh viền, kim hồng quay mượt theo bpm thật, số bpm
 * lớn ở giữa, mặt phụ nhỏ phía dưới cho nhịp trung bình phiên đo.
 */
@Composable
private fun HeartRateDial(
    bpm: Int?,
    averageBpm: Int?,
    buddyState: BuddyState,
    palette: PodsPalette,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    val handAngle by animateFloatAsState(
        targetValue = bpmToAngle(bpm?.toFloat() ?: BPM_MIN),
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 90f),
        label = "hr_hand_angle"
    )
    // Nhịp đập của tâm mặt đồng hồ theo bpm thật (làm tròn 5 bpm để
    // animation không khởi động lại liên tục).
    val pulseBpm = ((bpm ?: 60) / 5 * 5).coerceAtLeast(40)
    val transition = rememberInfiniteTransition(label = "hr_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (60_000 / pulseBpm).coerceIn(300, 1500)),
            repeatMode = RepeatMode.Restart
        ),
        label = "hr_pulse_value"
    )

    val faceColor = when {
        palette.isGlass -> Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.13f)
        palette.isDark -> Color(0xFF141419)
        else -> Color.White
    }
    val tickColor = palette.textSecondary
    val numberColor = palette.textSecondary

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (palette.isGlass) {
                        Modifier.liquidGlassRefraction(cornerRadius = 999.dp)
                    } else Modifier
                )
                .graphicsLayer {
                    // Mặt đồng hồ "thở" rất nhẹ theo nhịp khi đang đo.
                    if (buddyState == BuddyState.ACTIVE && bpm != null) {
                        val s = 1f + (1f - pulse) * 0.006f
                        scaleX = s
                        scaleY = s
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            val ringRadius = radius * 0.95f

            // Mặt đồng hồ.
            drawCircle(color = faceColor, radius = radius, center = center)
            if (palette.isGlass || palette.isDark) {
                drawCircle(
                    color = palette.cardBorder,
                    radius = radius - 1.dp.toPx() / 2f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Quầng sáng hồng lan theo nhịp khi đang đo / chờ tín hiệu.
            if (buddyState != BuddyState.INACTIVE) {
                drawCircle(
                    color = PodsColors.PulsePink.copy(alpha = (1f - pulse) * 0.16f),
                    radius = ringRadius * (0.86f + pulse * 0.10f),
                    center = center,
                    style = Stroke(width = 10.dp.toPx())
                )
            }

            // Sóng tròn lan xung quanh số bpm khi đang đo: ba vòng
            // lệch pha, tốc độ theo bpm thật, mờ dần khi lan ra và
            // dừng hẳn khi không còn bpm thật.
            if (buddyState == BuddyState.ACTIVE && bpm != null) {
                val bpmCenter = Offset(center.x, center.y - radius * 0.20f)
                for (i in 0..2) {
                    val progress = (pulse + i / 3f) % 1f
                    val waveRadius = radius * (0.20f + progress * 0.42f)
                    drawCircle(
                        color = PodsColors.PulsePink.copy(
                            alpha = (1f - progress) * 0.34f
                        ),
                        radius = waveRadius,
                        center = bpmCenter,
                        style = Stroke(
                            width = (3.2f - progress * 1.8f).dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }
            }

            // Cung nền thang đo.
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
            drawArc(
                color = palette.arcTrack,
                startAngle = DIAL_START_DEG,
                sweepAngle = DIAL_SWEEP_DEG,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            )

            // Cung gradient tới giá trị bpm hiện tại — dấu ấn Pods.
            if (bpm != null) {
                val sweep = ((bpm.coerceIn(BPM_MIN.toInt(), BPM_MAX.toInt()) - BPM_MIN) /
                    (BPM_MAX - BPM_MIN)) * DIAL_SWEEP_DEG
                if (sweep > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                PodsColors.ElectricBlue,
                                PodsColors.Violet,
                                PodsColors.PulsePink,
                                PodsColors.ElectricBlue
                            ),
                            center = center
                        ),
                        startAngle = DIAL_START_DEG,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Dải vùng nhịp mờ phía trong vòng cung: xanh (thấp),
            // xanh lá (bình thường), tím (vận động), hồng/đỏ (cao) —
            // liếc một cái là biết nhịp đang ở vùng nào.
            val zoneRadius = radius * 0.795f
            val zoneTopLeft = Offset(center.x - zoneRadius, center.y - zoneRadius)
            val zoneSize = Size(zoneRadius * 2f, zoneRadius * 2f)
            val zones = listOf(
                Triple(40f, 60f, PodsColors.ElectricBlue),
                Triple(60f, 100f, PodsColors.Success),
                Triple(100f, 130f, PodsColors.Violet),
                Triple(130f, 160f, PodsColors.PulsePink),
                Triple(160f, 200f, PodsColors.Danger)
            )
            for ((zoneStart, zoneEnd, zoneColor) in zones) {
                drawArc(
                    color = zoneColor.copy(alpha = 0.38f),
                    startAngle = bpmToAngle(zoneStart) + 1.2f,
                    sweepAngle = ((zoneEnd - zoneStart) / (BPM_MAX - BPM_MIN)) *
                        DIAL_SWEEP_DEG - 2.4f,
                    useCenter = false,
                    topLeft = zoneTopLeft,
                    size = zoneSize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Chấm sáng ở đầu cung = giá trị hiện tại; chấm tím nhỏ
            // trên vòng = nhịp trung bình của phiên đo.
            if (averageBpm != null) {
                val avgRad = Math.toRadians(bpmToAngle(averageBpm.toFloat()).toDouble())
                val avgPos = Offset(
                    center.x + (cos(avgRad) * ringRadius).toFloat(),
                    center.y + (sin(avgRad) * ringRadius).toFloat()
                )
                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = avgPos)
                drawCircle(color = PodsColors.Violet, radius = 4.dp.toPx(), center = avgPos)
            }
            if (bpm != null) {
                val endRad = Math.toRadians(handAngle.toDouble())
                val endPos = Offset(
                    center.x + (cos(endRad) * ringRadius).toFloat(),
                    center.y + (sin(endRad) * ringRadius).toFloat()
                )
                drawCircle(
                    color = PodsColors.PulsePink.copy(alpha = 0.35f),
                    radius = 13.dp.toPx(),
                    center = endPos
                )
                drawCircle(color = Color.White, radius = 7.dp.toPx(), center = endPos)
                drawCircle(color = PodsColors.PulsePink, radius = 4.5.dp.toPx(), center = endPos)
            }

            // Vạch chia mỗi 10 bpm, vạch dài + số mỗi 20 bpm.
            var value = BPM_MIN.toInt()
            while (value <= BPM_MAX.toInt()) {
                val angleRad = Math.toRadians(bpmToAngle(value.toFloat()).toDouble())
                val major = value % 20 == 0
                val outer = radius * 0.885f
                val inner = outer - (if (major) 13.dp.toPx() else 7.dp.toPx())
                drawLine(
                    color = if (major) palette.textPrimary.copy(alpha = 0.8f) else tickColor.copy(alpha = 0.45f),
                    start = Offset(
                        center.x + (cos(angleRad) * inner).toFloat(),
                        center.y + (sin(angleRad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * outer).toFloat(),
                        center.y + (sin(angleRad) * outer).toFloat()
                    ),
                    strokeWidth = if (major) 2.4.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (major) {
                    val numberRadius = radius * 0.705f
                    val text = value.toString()
                    val style = TextStyle(
                        color = numberColor,
                        fontSize = (radius * 0.06f / density).sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val measured = textMeasurer.measure(text, style)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            center.x + (cos(angleRad) * numberRadius).toFloat() -
                                measured.size.width / 2f,
                            center.y + (sin(angleRad) * numberRadius).toFloat() -
                                measured.size.height / 2f
                        )
                    )
                }
                value += 10
            }

            // Kim chính màu hồng Pods, có đuôi ngắn phía sau tâm.
            val handRad = Math.toRadians(handAngle.toDouble())
            val handLength = radius * 0.66f
            drawLine(
                color = PodsColors.PulsePink.copy(alpha = 0.45f),
                start = Offset(
                    center.x - (cos(handRad) * radius * 0.16f).toFloat(),
                    center.y - (sin(handRad) * radius * 0.16f).toFloat()
                ),
                end = Offset(
                    center.x + (cos(handRad) * handLength).toFloat(),
                    center.y + (sin(handRad) * handLength).toFloat()
                ),
                strokeWidth = 9.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = PodsColors.PulsePink,
                start = Offset(
                    center.x - (cos(handRad) * radius * 0.16f).toFloat(),
                    center.y - (sin(handRad) * radius * 0.16f).toFloat()
                ),
                end = Offset(
                    center.x + (cos(handRad) * handLength).toFloat(),
                    center.y + (sin(handRad) * handLength).toFloat()
                ),
                strokeWidth = 4.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Số bpm thật lớn ở giữa — đọc được trong một cái liếc.
            val bpmText = bpm?.toString() ?: "--"
            val bpmStyle = TextStyle(
                color = palette.textPrimary,
                fontSize = (radius * 0.38f / density).sp,
                fontWeight = FontWeight.Bold
            )
            val bpmMeasured = textMeasurer.measure(bpmText, bpmStyle)
            val bpmTop = center.y - radius * 0.52f
            drawText(
                textLayoutResult = bpmMeasured,
                topLeft = Offset(center.x - bpmMeasured.size.width / 2f, bpmTop)
            )

            // Viên nang vùng nhịp/trạng thái ngay dưới số bpm, màu
            // theo vùng để nhận biết tức thì.
            val zoneColor = when {
                bpm == null -> palette.textSecondary
                bpm < 60 -> PodsColors.ElectricBlue
                bpm <= 100 -> PodsColors.Success
                bpm <= 130 -> PodsColors.Violet
                bpm <= 160 -> PodsColors.PulsePink
                else -> PodsColors.Danger
            }
            val statusText = when {
                bpm != null -> "${heartRateZone(bpm)} · bpm"
                buddyState == BuddyState.WAITING -> tr(R.string.ui_5a27317d69)
                else -> tr(R.string.ui_fa80e58715)
            }
            val statusStyle = TextStyle(
                color = zoneColor,
                fontSize = (radius * 0.068f / density).sp,
                fontWeight = FontWeight.Bold
            )
            val statusMeasured = textMeasurer.measure(statusText, statusStyle)
            val pillPadX = 14.dp.toPx()
            val pillPadY = 6.dp.toPx()
            val pillWidth = statusMeasured.size.width + pillPadX * 2f
            val pillHeight = statusMeasured.size.height + pillPadY * 2f
            val pillTop = bpmTop + bpmMeasured.size.height * 0.96f
            drawRoundRect(
                color = zoneColor.copy(alpha = 0.16f),
                topLeft = Offset(center.x - pillWidth / 2f, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = CornerRadius(pillHeight / 2f, pillHeight / 2f)
            )
            drawText(
                textLayoutResult = statusMeasured,
                topLeft = Offset(
                    center.x - statusMeasured.size.width / 2f,
                    pillTop + pillPadY
                )
            )

            // Nhịp trung bình phiên đo, nhỏ và rõ dưới viên nang.
            if (averageBpm != null) {
                val avgText = tr(R.string.ui_493e7a92ac, averageBpm)
                val avgStyle = TextStyle(
                    color = palette.textSecondary,
                    fontSize = (radius * 0.055f / density).sp,
                    fontWeight = FontWeight.SemiBold
                )
                val avgMeasured = textMeasurer.measure(avgText, avgStyle)
                drawText(
                    textLayoutResult = avgMeasured,
                    topLeft = Offset(
                        center.x - avgMeasured.size.width / 2f,
                        pillTop + pillHeight + 8.dp.toPx()
                    )
                )
            }

            // Tâm kim đập theo nhịp.
            val hubRadius = if (buddyState == BuddyState.ACTIVE && bpm != null) {
                8.dp.toPx() * (1f + (1f - pulse) * 0.25f)
            } else {
                8.dp.toPx()
            }
            drawCircle(color = PodsColors.PulsePink, radius = hubRadius, center = center)
            drawCircle(
                color = Color.White,
                radius = hubRadius * 0.42f,
                center = center
            )
        }
    }
}

/** Mặt đồng hồ bé: cung gradient tới ngưỡng, vạch chia, kim chỉ ngưỡng. */
@Composable
private fun AlertMiniDial(
    enabled: Boolean,
    threshold: Int,
    palette: PodsPalette,
    modifier: Modifier = Modifier
) {
    val handAngle by animateFloatAsState(
        targetValue = bpmToAngle(threshold.toFloat()),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 120f),
        label = "hr_alert_hand_angle"
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            val ringRadius = radius * 0.92f

            drawCircle(
                color = when {
                    palette.isGlass ->
                        Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.16f)
                    palette.isDark -> Color(0xFF141419)
                    else -> palette.pillTrack
                },
                radius = radius,
                center = center
            )
            if (palette.isGlass || palette.isDark) {
                drawCircle(
                    color = palette.cardBorder,
                    radius = radius - 1.dp.toPx() / 2f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
            drawArc(
                color = palette.arcTrack,
                startAngle = DIAL_START_DEG,
                sweepAngle = DIAL_SWEEP_DEG,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            val sweep = ((threshold.coerceIn(BPM_MIN.toInt(), BPM_MAX.toInt()) - BPM_MIN) /
                (BPM_MAX - BPM_MIN)) * DIAL_SWEEP_DEG
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            PodsColors.ElectricBlue,
                            PodsColors.Violet,
                            PodsColors.PulsePink,
                            PodsColors.ElectricBlue
                        ),
                        center = center
                    ),
                    startAngle = DIAL_START_DEG,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    // Tắt cảnh báo thì cung mờ đi, vẫn thấy ngưỡng đã đặt.
                    alpha = if (enabled) 1f else 0.35f,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            var value = BPM_MIN.toInt()
            while (value <= BPM_MAX.toInt()) {
                val angleRad = Math.toRadians(bpmToAngle(value.toFloat()).toDouble())
                val outer = ringRadius - 7.dp.toPx()
                val inner = outer - 5.dp.toPx()
                drawLine(
                    color = palette.textSecondary,
                    start = Offset(
                        center.x + (cos(angleRad) * inner).toFloat(),
                        center.y + (sin(angleRad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * outer).toFloat(),
                        center.y + (sin(angleRad) * outer).toFloat()
                    ),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                value += 20
            }

            val handRad = Math.toRadians(handAngle.toDouble())
            val handColor = if (enabled) PodsColors.PulsePink else palette.textSecondary
            drawLine(
                color = handColor,
                start = Offset(
                    center.x - (cos(handRad) * radius * 0.18f).toFloat(),
                    center.y - (sin(handRad) * radius * 0.18f).toFloat()
                ),
                end = Offset(
                    center.x + (cos(handRad) * (ringRadius - 13.dp.toPx())).toFloat(),
                    center.y + (sin(handRad) * (ringRadius - 13.dp.toPx())).toFloat()
                ),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = handColor, radius = 4.dp.toPx(), center = center)
            drawCircle(color = Color.White, radius = 1.7.dp.toPx(), center = center)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 17.dp)
        ) {
            Text(
                text = "$threshold",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = "bpm",
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) PodsColors.PulsePink else palette.textSecondary
            )
        }
    }
}

/**
 * Popup Cảnh báo nhịp tim mở từ nút cài đặt nhỏ góc trên phải tab Nhịp tim: bật/tắt và
 * ngưỡng cảnh báo, giữ nguyên logic lưu cài đặt hiện có.
 */
@Composable
internal fun HeartRateAlertSheet(
    enabled: Boolean,
    threshold: Int,
    sliderValue: Float,
    paused: Boolean,
    palette: PodsPalette,
    onEnabledChange: (Boolean) -> Unit,
    onSliderChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    PodsOptionSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlertMiniDial(
                    enabled = enabled,
                    threshold = threshold,
                    palette = palette,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(R.string.ui_512be72b1e),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (enabled) {
                            tr(R.string.ui_663c6274a2, threshold)
                        } else {
                            tr(R.string.ui_9e1f613d13)
                        },
                        fontSize = 13.sp,
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = tr(R.string.ui_cc6e9dcdc4),
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            PodsCard {
                PodsToggleRow(
                    title = tr(R.string.ui_512be72b1e),
                    subtitle = tr(R.string.ui_297d877f73),
                    checked = enabled,
                    onCheckedChange = onEnabledChange
                )
                AnimatedVisibility(visible = paused) {
                    Text(
                        text = tr(R.string.ui_2e70ef8779),
                        fontSize = 13.sp,
                        color = PodsColors.Danger,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                PodsDivider()
                PodsSliderRow(
                    title = tr(R.string.ui_9c7d425349),
                    value = sliderValue,
                    valueRange = 120f..200f,
                    valueLabel = "${sliderValue.roundToInt()} bpm",
                    onValueChange = onSliderChange
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            PodsPrimaryButton(text = tr(R.string.ui_c20f449266), onClick = onDismiss)
        }
    }
}
