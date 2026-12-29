/*
    Pods - trình chỉnh Thẻ kết nối gần: hai tab điều khiển phía
    trên, thẻ xem thử luôn hiện phía dưới để vừa chỉnh vừa xem.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.settings.proxcard

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.devices.AirPodsModel
import com.vmtt.podsfake.core.devices.AirPodsSpecs
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.core.devices.BatteryComponent
import com.vmtt.podsfake.core.devices.BatterySource
import com.vmtt.podsfake.core.devices.BatteryStatus
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.DesignSystem
import com.vmtt.podsfake.data.app.FontFamilyOption
import com.vmtt.podsfake.data.app.FontSettings
import com.vmtt.podsfake.data.app.ProximityCardSettings
import com.vmtt.podsfake.i18n.tr
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.overlays.ProximityCardContent
import com.vmtt.podsfake.presentation.overlays.ProximityCardState
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import kotlin.math.min

enum class ProximityCardEditorTab {
    SIZE_AND_POSITION,
    CUSTOMIZE
}

@Composable
fun ProximityCardEditorRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?,
    initialTab: ProximityCardEditorTab
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    val context = LocalContext.current
    val proximityCardWindow =
        (context.applicationContext as PodsApplication).proximityCardWindow
    val density = context.resources.displayMetrics.density

    fun applyProximitySettings(
        transform: (ProximityCardSettings) -> ProximityCardSettings
    ) {
        viewModel.updateSettings { current ->
            val updated = current.copy(
                proximityCardSettings = transform(current.proximityCardSettings)
            )
            // Áp dụng thẳng lên thẻ thật ngay trong cùng lần
            // kéo/gạt; thẻ xem thử nhúng trong màn hình đọc cùng
            // trạng thái nên đổi đồng thời, không chờ lưu dữ liệu.
            proximityCardWindow.updateSettings(updated)
            updated
        }
    }

    LaunchedEffect(Unit) {
        val normalized = settings.proximityCardSettings.normalized(density)
        if (normalized != settings.proximityCardSettings) {
            applyProximitySettings { normalized }
        }
    }

    DisposableEffect(Unit) {
        // Thẻ xem thử nay nằm ngay trong bố cục phía dưới điều
        // khiển, không còn cửa sổ nổi phủ lên nút Reset/Hide/Show.
        // Đóng thẻ nổi thật nếu đang hiện để không có hai thẻ.
        proximityCardWindow.close()
        onDispose {
            proximityCardWindow.close()
        }
    }

    ProximityCardEditorScreen(
        navigateBack = navigateBack,
        initialTab = initialTab,
        proximityCardSettings = settings.proximityCardSettings,
        updateProximityCardSettings = { transform ->
            applyProximitySettings(transform)
        },
        resetSizeSettings = {
            applyProximitySettings { it.withSizeDefaults(density) }
        },
        resetCustomizeSettings = {
            applyProximitySettings { it.withCustomizeDefaults(density) }
        }
    )
}

@Composable
fun ProximityCardEditorScreen(
    navigateBack: (() -> Unit)? = null,
    initialTab: ProximityCardEditorTab = ProximityCardEditorTab.SIZE_AND_POSITION,
    proximityCardSettings: ProximityCardSettings,
    updateProximityCardSettings: ((ProximityCardSettings) -> ProximityCardSettings) -> Unit,
    resetSizeSettings: () -> Unit,
    resetCustomizeSettings: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    var previewVisible by remember { mutableStateOf(true) }
    var previewGeneration by remember { mutableIntStateOf(0) }

    PodsDeepScaffold(
        title = stringResource(
            if (selectedTab == ProximityCardEditorTab.SIZE_AND_POSITION) {
                R.string.size_and_position
            } else {
                R.string.customize
            }
        ),
        subtitle = tr(R.string.ui_4f4c1a1c3e),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProximityCardEditorTabs(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            // Điều khiển cuộn ở vùng trên; thẻ xem thử giữ cố định
            // phía dưới nên kéo/gạt tới đâu nhìn thấy ngay tới đó.
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    ProximityCardEditorTab.SIZE_AND_POSITION ->
                        ProximityCardSizeControls(
                            proximityCardSettings = proximityCardSettings,
                            updateProximityCardSettings =
                                updateProximityCardSettings
                        )

                    ProximityCardEditorTab.CUSTOMIZE ->
                        ProximityCardCustomizeControls(
                            proximityCardSettings = proximityCardSettings,
                            updateProximityCardSettings =
                                updateProximityCardSettings
                        )
                }
            }

            // Reset/Hide/Show nằm trên vùng xem thử, không bị thẻ
            // che kể cả khi kéo Height hoặc Vertical offset lớn.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    PodsPrimaryButton(
                        text = stringResource(R.string.reset),
                        onClick = {
                            if (
                                selectedTab ==
                                ProximityCardEditorTab.SIZE_AND_POSITION
                            ) {
                                resetSizeSettings()
                            } else {
                                resetCustomizeSettings()
                            }
                        }
                    )
                }
                Box(modifier = Modifier.weight(1.15f)) {
                    PodsPrimaryButton(
                        text = stringResource(R.string.hide_prox_card),
                        enabled = previewVisible,
                        onClick = { previewVisible = false }
                    )
                }
                Box(modifier = Modifier.weight(1.15f)) {
                    PodsPrimaryButton(
                        text = stringResource(R.string.show_prox_card),
                        enabled = !previewVisible,
                        onClick = {
                            // Dựng lại thẻ xem thử để vị trí vuốt
                            // đóng lần trước không còn sót lại.
                            previewGeneration++
                            previewVisible = true
                        }
                    )
                }
            }

            ProximityCardLivePreview(
                proximityCardSettings = proximityCardSettings,
                visible = previewVisible,
                generation = previewGeneration,
                onDismissed = { previewVisible = false }
            )
        }
    }
}

@Composable
private fun ProximityCardEditorTabs(
    selectedTab: ProximityCardEditorTab,
    onTabSelected: (ProximityCardEditorTab) -> Unit
) {
    val palette = podsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(palette.pillTrack)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        listOf(
            ProximityCardEditorTab.SIZE_AND_POSITION to
                stringResource(R.string.size_and_position),
            ProximityCardEditorTab.CUSTOMIZE to
                stringResource(R.string.customize)
        ).forEach { (tab, label) ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (selected) {
                            Modifier.background(PodsColors.AccentGradient)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onTabSelected(tab) }
                    .padding(horizontal = 10.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (selected) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Medium
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProximityCardSizeControls(
    proximityCardSettings: ProximityCardSettings,
    updateProximityCardSettings: ((ProximityCardSettings) -> ProximityCardSettings) -> Unit
) {
    val scrollState = rememberScrollState()
    val debugMode = LocalDebugMode.current
    val density = LocalDensity.current
    fun dpPx(dp: Float): Float = with(density) { dp.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.vertical_offset) +
                    if (debugMode) {
                        " (${proximityCardSettings.offsetY})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.offsetY.coerceIn(
                    0f,
                    dpPx(ProximityCardSettings.MAX_OFFSET_DP)
                ),
                valueRange = 0f..dpPx(ProximityCardSettings.MAX_OFFSET_DP),
                valueLabel =
                    "${(proximityCardSettings.offsetY / density.density).toInt()} dp",
                onValueChange = { value ->
                    updateProximityCardSettings { it.copy(offsetY = value) }
                }
            )
        }

        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.height) +
                    if (debugMode) {
                        " (${proximityCardSettings.height})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.height.coerceIn(
                    dpPx(ProximityCardSettings.MIN_HEIGHT_DP),
                    dpPx(ProximityCardSettings.MAX_HEIGHT_DP)
                ),
                valueRange = dpPx(ProximityCardSettings.MIN_HEIGHT_DP)..
                    dpPx(ProximityCardSettings.MAX_HEIGHT_DP),
                valueLabel =
                    "${(proximityCardSettings.height / density.density).toInt()} dp",
                onValueChange = { value ->
                    updateProximityCardSettings { it.copy(height = value) }
                }
            )
        }

        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.width) +
                    if (debugMode) {
                        " (${proximityCardSettings.width})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.width.coerceIn(
                    dpPx(ProximityCardSettings.MIN_WIDTH_DP),
                    dpPx(ProximityCardSettings.MAX_WIDTH_DP)
                ),
                valueRange = dpPx(ProximityCardSettings.MIN_WIDTH_DP)..
                    dpPx(ProximityCardSettings.MAX_WIDTH_DP),
                valueLabel =
                    "${(proximityCardSettings.width / density.density).toInt()} dp",
                onValueChange = { value ->
                    updateProximityCardSettings { it.copy(width = value) }
                }
            )
        }
    }
}

@Composable
private fun ProximityCardCustomizeControls(
    proximityCardSettings: ProximityCardSettings,
    updateProximityCardSettings: ((ProximityCardSettings) -> ProximityCardSettings) -> Unit
) {
    val scrollState = rememberScrollState()
    val debugMode = LocalDebugMode.current
    val density = LocalDensity.current
    fun dpPx(dp: Float): Float = with(density) { dp.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.opacity) +
                    if (debugMode) {
                        " (${proximityCardSettings.backgroundAlpha})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.backgroundAlpha.coerceIn(
                    ProximityCardSettings.MIN_OPACITY,
                    1f
                ),
                valueRange = ProximityCardSettings.MIN_OPACITY..1f,
                valueLabel = "${
                    (
                        proximityCardSettings.backgroundAlpha.coerceIn(
                            ProximityCardSettings.MIN_OPACITY,
                            1f
                        ) * 100
                        ).toInt()
                }%",
                onValueChange = { value ->
                    updateProximityCardSettings {
                        it.copy(backgroundAlpha = value)
                    }
                }
            )
        }

        PodsCard {
            PodsToggleRow(
                title = stringResource(R.string.show_close_button),
                checked = proximityCardSettings.showCloseButton,
                onCheckedChange = { value ->
                    updateProximityCardSettings {
                        it.copy(showCloseButton = value)
                    }
                }
            )
        }

        PodsCard {
            PodsToggleRow(
                title = stringResource(R.string.show_connect_button),
                checked = proximityCardSettings.showConnectButton,
                onCheckedChange = { value ->
                    updateProximityCardSettings {
                        it.copy(showConnectButton = value)
                    }
                }
            )
        }

        PodsCard {
            PodsToggleRow(
                title = stringResource(R.string.use_video_loop),
                checked = proximityCardSettings.useVideo,
                onCheckedChange = { value ->
                    updateProximityCardSettings { it.copy(useVideo = value) }
                }
            )
        }

        PodsCard {
            PodsToggleRow(
                title = stringResource(R.string.require_both_buds_in_case),
                checked = proximityCardSettings.requireBothBudsInCase,
                onCheckedChange = { value ->
                    updateProximityCardSettings {
                        it.copy(requireBothBudsInCase = value)
                    }
                }
            )
        }

        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.border_width) +
                    if (debugMode) {
                        " (${proximityCardSettings.borderWidth})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.borderWidth.coerceIn(
                    0f,
                    dpPx(ProximityCardSettings.MAX_BORDER_WIDTH_DP)
                ),
                valueRange = 0f..dpPx(ProximityCardSettings.MAX_BORDER_WIDTH_DP),
                valueLabel =
                    "${"%.1f".format(proximityCardSettings.borderWidth / density.density)} dp",
                onValueChange = { value ->
                    updateProximityCardSettings { it.copy(borderWidth = value) }
                }
            )
        }

        PodsCard {
            PodsSliderRow(
                title = stringResource(R.string.border_radius) +
                    if (debugMode) {
                        " (${proximityCardSettings.borderRadius})"
                    } else {
                        ""
                    },
                value = proximityCardSettings.borderRadius.coerceIn(
                    dpPx(ProximityCardSettings.MIN_BORDER_RADIUS_DP),
                    dpPx(ProximityCardSettings.MAX_BORDER_RADIUS_DP)
                ),
                valueRange = dpPx(ProximityCardSettings.MIN_BORDER_RADIUS_DP)..
                    dpPx(ProximityCardSettings.MAX_BORDER_RADIUS_DP),
                valueLabel =
                    "${(proximityCardSettings.borderRadius / density.density).toInt()} dp",
                onValueChange = { value ->
                    updateProximityCardSettings {
                        it.copy(borderRadius = value)
                    }
                }
            )
        }
    }
}

@Composable
private fun ProximityCardLivePreview(
    proximityCardSettings: ProximityCardSettings,
    visible: Boolean,
    generation: Int,
    onDismissed: () -> Unit
) {
    val density = LocalDensity.current
    val cardWidthDp = (proximityCardSettings.width / density.density)
        .coerceIn(
            ProximityCardSettings.MIN_WIDTH_DP,
            ProximityCardSettings.MAX_WIDTH_DP
        )
    val cardHeightDp = (proximityCardSettings.height / density.density)
        .coerceIn(
            ProximityCardSettings.MIN_HEIGHT_DP,
            ProximityCardSettings.MAX_HEIGHT_DP
        )
    val offsetDp = (proximityCardSettings.offsetY / density.density)
        .coerceIn(0f, ProximityCardSettings.MAX_OFFSET_DP)
    // Vùng xem thử chứa đúng chiều cao thẻ + khoảng lệch dọc +
    // lề dưới của thẻ thật. Khi kéo tới cực trị, toàn bộ thẻ xem
    // thử thu nhỏ vừa vùng tối đa thay vì tràn lên che điều khiển.
    val naturalPreviewHeightDp = cardHeightDp + offsetDp + 36f

    val spec = remember {
        AirPodsSpecs.getSpec(AirPodsModel.AIRPODS_PRO_3)
    }
    val batteries = remember {
        val now = System.currentTimeMillis()
        setOf(
            Battery(
                BatteryComponent.LEFT,
                70,
                BatteryStatus.CHARGING,
                BatterySource.AACP,
                now
            ),
            Battery(
                BatteryComponent.RIGHT,
                68,
                BatteryStatus.NOT_CHARGING,
                BatterySource.AACP,
                now
            ),
            Battery(
                BatteryComponent.CASE,
                20,
                BatteryStatus.CHARGING,
                BatterySource.AACP,
                now
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Bắt maxWidth ra biến ngay tại scope BoxWithConstraints:
        // gọi trực tiếp trong Box lồng bên trong sẽ vi phạm
        // DSL_SCOPE_VIOLATION của Compose.
        val availableWidth = maxWidth
        val widthScale = if (cardWidthDp > 0f) {
            availableWidth.value / cardWidthDp
        } else {
            1f
        }
        val heightScale = MAX_PREVIEW_HEIGHT_DP / naturalPreviewHeightDp
        val previewScale = min(1f, min(widthScale, heightScale))
            .coerceAtLeast(0.1f)
        val targetHeight = if (visible) {
            (naturalPreviewHeightDp * previewScale).dp
        } else {
            0.dp
        }
        val previewHeight by animateDpAsState(
            targetValue = targetHeight,
            animationSpec = tween(durationMillis = 260),
            label = "proximityCardPreviewHeight"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clipToBounds()
        ) {
            key(generation) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        // Bố cục bên trong giữ kích thước thật của
                        // thẻ; chỉ lớp vẽ thu nhỏ vừa vùng xem thử.
                        .requiredWidth(availableWidth / previewScale)
                        .requiredHeight(naturalPreviewHeightDp.dp)
                        .graphicsLayer {
                            scaleX = previewScale
                            scaleY = previewScale
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                ) {
                    ProximityCardContent(
                        name = tr(R.string.ui_00f6bb4f07),
                        batteries = batteries,
                        settings = proximityCardSettings,
                        primaryImageRes = spec.primaryImageRes,
                        caseImageRes = spec.caseImageRes,
                        videoResId = spec.videoResId,
                        cardState = if (visible) {
                            ProximityCardState.VISIBLE
                        } else {
                            ProximityCardState.CLOSED
                        },
                        // Xem thử không gọi kết nối thật.
                        onConnect = {},
                        onDismissed = onDismissed,
                        onClosed = {},
                        airPodsConnected = false,
                        previewMode = true
                    )
                }
            }
        }
    }
}

private const val MAX_PREVIEW_HEIGHT_DP = 320f

@Preview
@Composable
fun ProximityCardEditorScreenPreview() {
    PodsTheme(
        design = Design(
            system = DesignSystem.Material
        ),
        fontSettings = FontSettings(
            fontFamilyOption = FontFamilyOption.RobotoFlexExpressive
        ),
        darkTheme = true
    ) {
        val proximityCardSettings =
            remember { mutableStateOf(ProximityCardSettings()) }
        ProximityCardEditorScreen(
            proximityCardSettings = proximityCardSettings.value,
            updateProximityCardSettings = { transform ->
                proximityCardSettings.value =
                    transform(proximityCardSettings.value)
            },
            resetSizeSettings = {},
            resetCustomizeSettings = {}
        )
    }
}
