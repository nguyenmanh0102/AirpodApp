/*
    Pods - màn hình cử chỉ đầu (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.data.apple.BuddyState
import com.vmtt.podsfake.core.utils.HeadTracking
import com.vmtt.podsfake.core.utils.PostureTracker
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@Composable
fun HeadTrackingScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val palette = podsPalette()
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val settings = uiState.settings

    DisposableEffect(Unit) {
        viewModel.startHeadTracking()
        onDispose {
            viewModel.stopHeadTracking()
        }
    }

    var gestureText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    var lastClickTime by remember { mutableLongStateOf(0L) }
    val scrollState = rememberScrollState()
    val isTracking = state.headTrackingState == BuddyState.ACTIVE

    PodsDeepScaffold(
        title = stringResource(R.string.head_gestures),
        subtitle = tr(R.string.ui_2a27d4b765),
        navigateBack = navigateBack,
        actions = {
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
                        if (palette.isGlass) {
                            Modifier.border(1.dp, palette.cardBorder, CircleShape)
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = pressSource,
                        indication = if (palette.isGlass) null else LocalIndication.current,
                        enabled = state.headTrackingState != BuddyState.WAITING
                    ) {
                        if (!isTracking) viewModel.startHeadTracking() else viewModel.stopHeadTracking()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTracking) PodsIcons.Stop else PodsIcons.HeadGesture,
                    contentDescription = if (isTracking) tr(R.string.ui_719a7fd455) else tr(R.string.ui_1745c98f11),
                    modifier = Modifier.size(16.dp),
                    tint = if (state.headTrackingState != BuddyState.WAITING) {
                        palette.textPrimary
                    } else palette.textSecondary
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            PodsSection(title = tr(R.string.ui_a972b62c6c)) {
                PodsToggleRow(
                    title = tr(R.string.ui_48759678a3),
                    subtitle = tr(R.string.ui_f0c7255ee6),
                    checked = settings.postureAlertEnabled,
                    onCheckedChange = { viewModel.setPostureAlertEnabled(it) }
                )
                PodsDivider()
                PodsToggleRow(
                    title = stringResource(R.string.head_gestures),
                    subtitle = stringResource(R.string.head_gestures_details),
                    checked = settings.headGesturesEnabled,
                    onCheckedChange = { viewModel.setHeadGesturesEnabled(it) }
                )
            }

            PitchYawRatePlot()

            LaunchedEffect(gestureText) {
                if (gestureText.isNotEmpty()) {
                    lastClickTime = System.currentTimeMillis()
                    delay(3.seconds)
                    if (System.currentTimeMillis() - lastClickTime >= 3000) {
                        gestureText = ""
                    }
                }
            }

            val gestureTextValue = stringResource(R.string.shake_your_head_or_nod)
            PodsPrimaryButton(
                text = tr(R.string.ui_aea43da776),
                onClick = {
                    gestureText = gestureTextValue
                    coroutineScope.launch {
                        viewModel.detectHeadGestures {
                            gestureText = if (it) {
                                tr(R.string.ui_ee08fcfb7e)
                            } else {
                                tr(R.string.ui_c1994226ee)
                            }
                        }
                    }
                }
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
            ) {
                AnimatedContent(
                    targetState = gestureText,
                    transitionSpec = {
                        (fadeIn(
                            animationSpec = tween(300)
                        ) + slideInVertically(
                            initialOffsetY = { 40 },
                            animationSpec = tween(300)
                        )).togetherWith(fadeOut(animationSpec = tween(150)))
                    },
                    label = "gesture_text"
                ) { text ->
                    Text(
                        text = text,
                        fontSize = 15.sp,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (LocalDebugMode.current) {
                val neckPosture = PostureTracker.neckPosture.collectAsState()

                PodsSection(title = tr(R.string.ui_78a6d13a18)) {
                    Text(
                        text = neckPosture.value.toDebugString(),
                        fontSize = 14.sp,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    PodsPrimaryButton(
                        text = tr(R.string.ui_c0bf5b600e),
                        onClick = {
                            HeadTracking.motionReport.value?.let {
                                PostureTracker.calibrateUpright(it)
                            }
                        }
                    )
                }

                QuaternionVisualizer()
                Spacer(modifier = Modifier.height(20.dp))

                val sliderValue = remember {
                    mutableFloatStateOf(settings.headTrackingInterval.inWholeMilliseconds.toFloat())
                }

                LaunchedEffect(sliderValue) {
                    snapshotFlow { sliderValue.floatValue.toInt() }
                        .distinctUntilChanged()
                        .collect { value ->
                            viewModel.setHeadTrackingInterval(value.milliseconds)
                        }
                }

                PodsSection(
                    title = tr(R.string.ui_c941e3861b),
                    description = tr(R.string.ui_b123df5898, sliderValue.floatValue.toInt())
                ) {
                    Slider(
                        value = sliderValue.floatValue.coerceIn(10f, 200f),
                        onValueChange = { raw ->
                            sliderValue.floatValue =
                                if (abs(raw - 40f) <= 0.05f * 190f) 40f else raw
                        },
                        valueRange = 10f..200f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = if (palette.isGlass) {
                                PodsColors.PulsePink
                            } else PodsColors.MiuixBlue,
                            inactiveTrackColor = palette.switchOffTrack
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PitchYawRatePlot() {
    val report by HeadTracking.motionReport.collectAsState()
    val maxPoints = 100
    val points = remember { mutableStateListOf<Pair<Float, Float>>() }
    var maxAbs by remember { mutableFloatStateOf(3.5f) }
    val palette = podsPalette()

    LaunchedEffect(report) {
        val r = report ?: return@LaunchedEffect
        val q = r.quaternion
        if (q.size == 4 && q[0] == 0f && q[1] == 0f && q[2] == 0f && q[3] == 1f) return@LaunchedEffect

        val (rx, ry, rz) = r.rotationRate
        val pitchRate = rz
        val yawRate = (rx * 0.78f) + (ry * 0.62f)

        points.add(Pair(yawRate, pitchRate))
        if (points.size > maxPoints) {
            points.removeAt(0)
        }

        val currentMax = points.maxOfOrNull { maxOf(abs(it.first), abs(it.second)) } ?: 3.5f
        maxAbs = maxOf(currentMax * 1.2f, 2.5f)
    }

    val yawColor = PodsColors.ElectricBlue
    val pitchColor = PodsColors.PulsePink
    val gridBase = palette.textSecondary

    PodsSection(
        title = tr(R.string.ui_f21547a9d0),
        description = tr(R.string.ui_a969126a4d)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            val latest = points.lastOrNull() ?: Pair(0f, 0f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(
                        color = pitchColor,
                        label = String.format(PodsStrings.locale(), tr(R.string.ui_f9a834fe51), latest.second)
                    )
                    LegendDot(
                        color = yawColor,
                        label = String.format(PodsStrings.locale(), tr(R.string.ui_c2df8bd7f1), latest.first)
                    )
                }
                Text(
                    text = "±${String.format(PodsStrings.locale(), "%.1f", maxAbs)}",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val zeroY = height / 2f
                val yScale = (height * 0.45f) / maxAbs
                val xScale = width / (maxPoints - 1).coerceAtLeast(1)

                val gridColor = gridBase.copy(alpha = 0.18f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                for (step in listOf(-1f, -0.5f, 0.5f, 1f)) {
                    val y = zeroY - (step * maxAbs * yScale)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val thresholdYOffset = 0.85f * yScale
                drawLine(
                    color = gridBase.copy(alpha = 0.4f),
                    start = Offset(0f, zeroY - thresholdYOffset),
                    end = Offset(width, zeroY - thresholdYOffset),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridBase.copy(alpha = 0.4f),
                    start = Offset(0f, zeroY + thresholdYOffset),
                    end = Offset(width, zeroY + thresholdYOffset),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )

                drawLine(
                    color = gridBase.copy(alpha = 0.5f),
                    start = Offset(0f, zeroY),
                    end = Offset(width, zeroY),
                    strokeWidth = 1.5.dp.toPx()
                )

                if (points.size > 1) {
                    val yawPath = Path()
                    val pitchPath = Path()

                    points.forEachIndexed { index, (yaw, pitch) ->
                        val x = index * xScale
                        val yYaw = zeroY - (yaw * yScale)
                        val yPitch = zeroY - (pitch * yScale)

                        if (index == 0) {
                            yawPath.moveTo(x, yYaw)
                            pitchPath.moveTo(x, yPitch)
                        } else {
                            yawPath.lineTo(x, yYaw)
                            pitchPath.lineTo(x, yPitch)
                        }
                    }

                    val stroke = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    drawPath(path = yawPath, color = yawColor, style = stroke)
                    drawPath(path = pitchPath, color = pitchColor, style = stroke)
                }
            }
        }
    }
}

@Composable
private fun QuaternionVisualizer() {
    val report by HeadTracking.motionReport.collectAsState()
    val headQ by HeadTracking.headQuaternion.collectAsState()
    val palette = podsPalette()

    val colorX = PodsColors.ElectricBlue
    val colorY = PodsColors.Violet
    val colorZ = PodsColors.PulsePink
    val colorW = palette.textSecondary
    val gridBase = palette.textSecondary

    val rawQ = report?.quaternion ?: listOf(0f, 0f, 0f, 1f)
    val isIdentity = rawQ.size == 4 && rawQ[0] == 0f && rawQ[1] == 0f && rawQ[2] == 0f && rawQ[3] == 1f

    PodsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(170.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension * 0.42f
                    val q = headQ.toList()

                    drawCircle(
                        color = gridBase.copy(alpha = 0.25f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    fun project(x: Float, y: Float, z: Float): Offset {
                        val perspective = 2.8f / (2.8f - z * 0.6f)
                        return Offset(
                            cx + (x * radius * 0.85f * perspective),
                            cy - (y * radius * 0.85f * perspective)
                        )
                    }

                    fun rotate(vx: Float, vy: Float, vz: Float): FloatArray {
                        val (qx, qy, qz, qw) = q
                        val tx = 2f * (qy * vz - qz * vy)
                        val ty = 2f * (qz * vx - qx * vz)
                        val tz = 2f * (qx * vy - qy * vx)
                        return floatArrayOf(
                            vx + qw * tx + (qy * tz - qz * ty),
                            vy + qw * ty + (qz * tx - qx * tz),
                            vz + qw * tz + (qx * ty - qy * tx)
                        )
                    }

                    for (plane in 0..2) {
                        val path = Path()
                        val ringColor = when (plane) {
                            0 -> colorX.copy(alpha = 0.35f)
                            1 -> colorY.copy(alpha = 0.35f)
                            else -> colorZ.copy(alpha = 0.35f)
                        }
                        for (i in 0..36) {
                            val angle = (i / 36f) * (2f * Math.PI.toFloat())
                            val c = cos(angle)
                            val s = sin(angle)
                            val (vx, vy, vz) = when (plane) {
                                0 -> Triple(0f, c, s)
                                1 -> Triple(c, 0f, s)
                                else -> Triple(c, s, 0f)
                            }
                            val rot = rotate(vx, vy, vz)
                            val pt = project(rot[0], rot[1], rot[2])
                            if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(path = path, color = ringColor, style = Stroke(width = 1.2.dp.toPx()))
                    }

                    val axes = listOf(
                        Triple(rotate(1f, 0f, 0f), colorX, "X"),
                        Triple(rotate(0f, 1f, 0f), colorY, "Y"),
                        Triple(rotate(0f, 0f, 1f), colorZ, "Z")
                    ).sortedBy { it.first[2] }

                    axes.forEach { (vec, axisColor, _) ->
                        val proj = project(vec[0], vec[1], vec[2])
                        val depthAlpha = ((vec[2] + 1.5f) / 2.5f).coerceIn(0.35f, 1f)

                        drawLine(
                            color = axisColor.copy(alpha = depthAlpha),
                            start = Offset(cx, cy),
                            end = proj,
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = axisColor.copy(alpha = depthAlpha),
                            radius = if (vec[2] >= 0f) 5.dp.toPx() else 3.5.dp.toPx(),
                            center = proj
                        )
                    }

                    drawCircle(color = palette.textPrimary, radius = 3.dp.toPx(), center = Offset(cx, cy))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                QuaternionBar(label = "X", value = headQ[0], color = colorX)
                QuaternionBar(label = "Y", value = headQ[1], color = colorY)
                QuaternionBar(label = "Z", value = headQ[2], color = colorZ)
                QuaternionBar(label = "W", value = headQ[3], color = colorW)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr(R.string.ui_25787557e4),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(PodsColors.AccentGradient)
                            .clickable { if (!isIdentity) HeadTracking.recenter() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuaternionBar(label: String, value: Float, color: Color) {
    val palette = podsPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            modifier = Modifier.width(14.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.pillTrack)
        ) {
            val midX = size.width / 2f
            val barExtent = (value.coerceIn(-1f, 1f) * midX)
            val startX = minOf(midX, midX + barExtent)
            val endX = maxOf(midX, midX + barExtent)

            drawLine(
                color = color,
                start = Offset(startX, size.height / 2f),
                end = Offset(endX, size.height / 2f),
                strokeWidth = size.height,
                cap = StrokeCap.Round
            )
        }
        Text(
            text = String.format(PodsStrings.locale(), "%+.2f", value),
            color = palette.textSecondary,
            fontSize = 11.sp,
            modifier = Modifier.width(40.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val palette = podsPalette()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            fontSize = 12.sp,
            color = palette.textPrimary
        )
    }
}
