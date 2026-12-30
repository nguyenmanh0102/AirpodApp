/*
    Pods - AirPods companion app for Android
    Giao diện độc lập phong cách Miuix, không dùng component trình bày
    của LibrePods. Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.data.apple.BuddyState
import com.vmtt.podsfake.core.data.StemAction
import com.vmtt.podsfake.core.devices.AirPodsSpecs
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.core.devices.BaseCapability
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.core.devices.BatteryComponent
import com.vmtt.podsfake.core.devices.BatteryStatus
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.presentation.design.AnimatedDeviceVisual
import com.vmtt.podsfake.presentation.design.DeviceVisualKind
import com.vmtt.podsfake.presentation.design.PodsBackground
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.core.devices.AirPodsModel
import com.vmtt.podsfake.presentation.design.PodsInfoCard
import com.vmtt.podsfake.presentation.design.PodsLargeTitle
import com.vmtt.podsfake.presentation.design.PodsNowPlayingCard
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsHaptic
import com.vmtt.podsfake.presentation.design.rememberPodsHaptics
import com.vmtt.podsfake.presentation.design.PodsLiquidTabBar
import com.vmtt.podsfake.presentation.design.PodsMiuixTabStyle
import com.vmtt.podsfake.presentation.design.PodsTabItem
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.PodsUiStyleStore
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.screens.settings.PodsAppleDeviceToggleRow
import com.vmtt.podsfake.presentation.screens.settings.PodsResetAppSettingsGroup
import com.vmtt.podsfake.presentation.screens.settings.PodsAdvancedOptionsGroup
import com.vmtt.podsfake.presentation.screens.settings.PodsApplicationSettingsGroup
import com.vmtt.podsfake.presentation.screens.settings.PodsDeviceInfoVersionGroup
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import com.vmtt.podsfake.presentation.viewmodel.AppleUiState
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import com.vmtt.podsfake.core.bluetooth.MacAddress
import kotlinx.coroutines.launch

private enum class PodsTab(private val labelRes: Int) {
    DEVICE(R.string.ui_931c0088e1),
    AUDIO(R.string.ui_ad94243053),
    HEALTH(R.string.ui_77e26a9a2c),
    SETTINGS(R.string.ui_01f3f39ff2);
    val label: String get() = tr(labelRes)
}

private fun tabIcon(tab: PodsTab): ImageVector = when (tab) {
    PodsTab.DEVICE -> PodsIcons.Earbuds
    PodsTab.AUDIO -> PodsIcons.SoundWave
    PodsTab.HEALTH -> PodsIcons.HeartPulse
    PodsTab.SETTINGS -> PodsIcons.Sliders
}

@Composable
fun PodsScreen(
    viewModel: AppleViewModel,
    appSettingsViewModel: AppSettingsViewModel,
    uiState: AppleUiState,
    setControlCommandInt: (ControlCommandIdentifier, Int) -> Unit,
    setControlCommandBoolean: (ControlCommandIdentifier, Boolean) -> Unit,
    updateSettings: (transform: (AppleSettings) -> AppleSettings) -> Unit,
    disconnect: () -> Unit,
    navigateToRename: () -> Unit,
    navigateToHearingProtection: () -> Unit,
    navigateToHearingAid: () -> Unit,
    navigateToLeftLongPress: () -> Unit,
    navigateToRightLongPress: () -> Unit,
    navigateToHeadTracking: () -> Unit,
    navigateToAccessibility: () -> Unit,
    navigateToVersion: () -> Unit,
    navigateToCallControlScreen: (action: String) -> Unit,
    navigateToMicrophoneSettings: () -> Unit,
    navigateToOverlaySettings: () -> Unit,
    navigateToProxConnectSettings: () -> Unit,
    navigateToTransparencyCustomization: () -> Unit,
    navigateToHeartRate: () -> Unit,
    navigateToRecording: () -> Unit,
    macAddress: MacAddress? = null
) {
    val tabs = PodsTab.entries
    // Vuốt ngang chuyển tab: nội dung trượt theo ngón tay, thanh
    // tab giọt nước đồng bộ vị trí trang + phần lẻ khi đang vuốt.
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    val selectedTab = pagerState.currentPage
    val tabPosition = pagerState.currentPage +
        pagerState.currentPageOffsetFraction
    fun selectTab(index: Int) {
        scope.launch {
            pagerState.animateScrollToPage(
                index,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.86f,
                    stiffness = 320f
                )
            )
        }
    }

    PodsBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                    beyondViewportPageCount = 1
                ) { page ->
                    when (tabs[page]) {
                        PodsTab.DEVICE -> PodsHomeTab(
                            uiState = uiState,
                            setControlCommandInt = setControlCommandInt,
                            navigateToLeftLongPress = navigateToLeftLongPress,
                            navigateToRightLongPress = navigateToRightLongPress,
                            navigateToCallControlScreen = navigateToCallControlScreen,
                            navigateToRename = navigateToRename,
                            navigateToMicrophoneSettings = navigateToMicrophoneSettings,
                            navigateToHeadTracking = navigateToHeadTracking,
                            navigateToAccessibility = navigateToAccessibility,
                            macAddress = macAddress?.value,
                        )
                        PodsTab.AUDIO -> PodsAudioTab(
                            uiState = uiState,
                            setControlCommandBoolean = setControlCommandBoolean,
                            setCustomEqEnabled = viewModel::setCustomEqEnabled,
                            setCustomEq = viewModel::setCustomEq,
                            setAudioFilterFx = viewModel::setAudioFilterFx,
                            navigateToTransparencyCustomization = navigateToTransparencyCustomization,
                            navigateToRecording = navigateToRecording
                        )
                        PodsTab.HEALTH -> PodsHealthTab(
                            uiState = uiState,
                            navigateToHeartRate = navigateToHeartRate,
                            navigateToHearingProtection = navigateToHearingProtection,
                            navigateToHearingAid = navigateToHearingAid
                        )
                        PodsTab.SETTINGS -> PodsSettingsTab(
                            uiState = uiState,
                            macAddress = macAddress?.value,
                            appSettingsViewModel = appSettingsViewModel,
                            updateSettings = updateSettings,
                            disconnect = disconnect,
                            navigateToVersion = navigateToVersion,
                            navigateToOverlaySettings = navigateToOverlaySettings,
                            navigateToProxConnectSettings = navigateToProxConnectSettings
                        )
                    }
                }
                // Thanh tab giọt nước: ấn/kéo qua các tab viên kính
                // trượt theo ngón tay, giãn/co đàn hồi, icon không
                // bị khúc xạ cắt ngang.
                val palette = podsPalette()
                PodsLiquidTabBar(
                    items = tabs.map { PodsTabItem(it.label, tabIcon(it)) },
                    position = tabPosition,
                    onSelect = { selectTab(it) },
                    compact = !palette.isGlass &&
                        PodsUiStyleStore.miuixTabStyle ==
                        PodsMiuixTabStyle.COMPACT,
                    docked = !palette.isGlass &&
                        PodsUiStyleStore.miuixTabStyle ==
                        PodsMiuixTabStyle.DOCKED
                )
            }
        }
    }
}

@Composable
private fun BatteryArc(label: String, battery: Battery?) {
    val palette = podsPalette()
    val level = battery?.level?.coerceIn(0, 100)
    val charging = battery?.status == BatteryStatus.CHARGING ||
        battery?.status == BatteryStatus.OPTIMIZED_CHARGING
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2, stroke / 2)
                drawArc(
                    color = palette.arcTrack,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (level != null && level > 0) {
                    drawArc(
                        brush = if (level <= 20) Brush.horizontalGradient(
                            listOf(PodsColors.Danger, PodsColors.Danger)
                        ) else PodsColors.AccentGradient,
                        startAngle = 135f,
                        sweepAngle = 270f * level / 100f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (level != null) "$level" else "--",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (charging) {
                    Icon(
                        imageVector = PodsIcons.Bolt,
                        contentDescription = tr(R.string.ui_d1335c3b31),
                        tint = PodsColors.Success,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (charging) tr(R.string.ui_5cc3f8d046) else "%",
                    fontSize = 11.sp,
                    color = if (charging) PodsColors.Success else palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun ListeningModePills(
    currentMode: Int,
    showOff: Boolean,
    onModeChanged: (Int) -> Unit
) {
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    val modes = buildList {
        if (showOff) add(Triple(1, tr(R.string.ui_e149b2f3ed), PodsIcons.Power))
        add(Triple(3, tr(R.string.ui_5041cc9b46), PodsIcons.EarWaves))
        add(Triple(4, tr(R.string.ui_addcd1e61e), PodsIcons.Adaptive))
        add(Triple(2, tr(R.string.ui_2d659eeb2d), PodsIcons.EarShield))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(podsCornerDp(0.8f, 22f)))
            .background(palette.pillTrack)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        modes.forEach { (value, label, modeIcon) ->
            val selected = currentMode == value
            val (pillPressSource, pillPress) = rememberLiquidGlassPress()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (palette.isGlass) {
                            Modifier.liquidGlassPressScale(pillPress)
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = pillPressSource,
                        indication = if (palette.isGlass) null else LocalIndication.current
                    ) {
                        haptics(PodsHaptic.CLICK)
                        onModeChanged(value)
                    },
                contentAlignment = Alignment.Center
            ) {
                // Khúc xạ chỉ ở lớp nền viên chọn; icon/chữ phía
                // trên không bị bẻ cong hay cắt ngang khi ấn.
                if (selected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .then(
                                if (palette.isGlass) {
                                    Modifier.liquidGlassRefraction(
                                        cornerRadius = podsCornerDp(0.6f, 17f),
                                        strength = 15f,
                                        dispersion = 4.5f,
                                        press = pillPress
                                    )
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(podsCornerDp(0.6f, 17f)))
                            .background(PodsColors.AccentGradient)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = label,
                        tint = if (selected) Color.White else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun stemActionLabel(action: StemAction): String = when (action) {
    StemAction.DIGITAL_ASSISTANT -> tr(R.string.ui_e92c962e80)
    StemAction.CYCLE_listening_mode_MODES -> tr(R.string.ui_86785a9a23)
    StemAction.PLAY_PAUSE -> tr(R.string.ui_1c7c9f6c61)
    StemAction.NEXT_TRACK -> tr(R.string.ui_04d2886fc7)
    StemAction.PREVIOUS_TRACK -> tr(R.string.ui_1e0c00302b)
}

@Composable
private fun PodsHomeTab(
    uiState: AppleUiState,
    setControlCommandInt: (ControlCommandIdentifier, Int) -> Unit,
    navigateToLeftLongPress: () -> Unit,
    navigateToRightLongPress: () -> Unit,
    navigateToCallControlScreen: (action: String) -> Unit,
    navigateToRename: () -> Unit,
    navigateToMicrophoneSettings: () -> Unit,
    navigateToHeadTracking: () -> Unit,
    navigateToAccessibility: () -> Unit,
    macAddress: String? = null
) {
    val state = uiState.state
    val settings = uiState.settings
    val metadata = uiState.metadata
    val spec = AirPodsSpecs.getSpec(metadata.model)
    // AACP session is the single source of truth. The BLE proximity
    // accessory state (state.state) can read Disconnected/Unknown while
    // battery and listening-mode data are already flowing over AACP,
    // which previously showed "Chưa kết nối" next to live data.
    val connected = uiState.connectionState == ConnectionState.CONNECTED
    val connecting = uiState.connectionState == ConnectionState.CONNECTING
    val nearby = uiState.connectionState == ConnectionState.AVAILABLE
    // Chỉ hiện tính năng khi đã kết nối và đọc được đúng đời máy
    // (đời UNKNOWN có đủ mọi khả năng nên không được dùng để hiện).
    val baseCapabilities = if (connected && metadata.model != AirPodsModel.UNKNOWN) {
        spec.baseCapabilities
    } else {
        emptySet()
    }
    val batteries = state.battery.filter {
        connected && it.status != BatteryStatus.DISCONNECTED
    }
    val statusLabel = when {
        connected -> tr(R.string.ui_970cd64407)
        connecting -> tr(R.string.ui_8b1052dc20)
        nearby -> tr(R.string.ui_915fd789ed)
        else -> tr(R.string.ui_00d999b4a2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            PodsLargeTitle(
                title = "Pods",
                subtitle = when { connected -> tr(R.string.ui_3f59880247); connecting -> tr(R.string.ui_323c89a2e1); nearby -> tr(R.string.ui_dc2ef5c127); else -> tr(R.string.ui_19788a3e2c) }
            )
        }

        item(key = "hero") {
            val heroPalette = podsPalette()
            Box(
                modifier = Modifier
                    .then(
                        if (heroPalette.isGlass) {
                            Modifier.liquidGlassRefraction(
                                cornerRadius = podsCornerDp(),
                                strength = 32f,
                                dispersion = 7f
                            )
                        } else Modifier
                    )
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(podsCornerDp()))
                    .background(
                        if (heroPalette.isGlass) {
                            Brush.linearGradient(
                                listOf(
                                    heroPalette.cardColor.copy(
                                        alpha = (heroPalette.cardColor.alpha + 0.06f)
                                            .coerceAtMost(0.58f)
                                    ),
                                    heroPalette.cardColor.copy(
                                        alpha = heroPalette.cardColor.alpha * 0.55f
                                    )
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    PodsColors.HeroDark,
                                    Color(0xFF20242C),
                                    Color(0xFF2A2E36)
                                )
                            )
                        }
                    )
                    .then(
                        if (heroPalette.isGlass) {
                            Modifier.border(
                                0.7.dp,
                                heroPalette.cardBorder,
                                RoundedCornerShape(podsCornerDp())
                            )
                        } else Modifier
                    )
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (connected) PodsColors.Success.copy(alpha = 0.18f)
                                    else if (heroPalette.isGlass) {
                                        heroPalette.textSecondary.copy(alpha = 0.12f)
                                    } else Color(0x33FFFFFF)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (connected) PodsColors.Success
                                    else if (heroPalette.isGlass) heroPalette.textSecondary
                                    else Color(0xFFC7CBD4)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    AnimatedDeviceVisual(
                        kind = DeviceVisualKind.AIRPODS,
                        connected = connected,
                    ) {
                        Image(
                            bitmap = ImageBitmap.imageResource(spec.primaryImageRes),
                            contentDescription = metadata.name,
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(170.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = metadata.name.ifBlank { "AirPods" },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (heroPalette.isGlass) {
                            heroPalette.textPrimary
                        } else Color.White
                    )
                    Text(
                        text = metadata.modelName.ifBlank { "AirPods Pro" },
                        fontSize = 14.sp,
                        color = if (heroPalette.isGlass) {
                            heroPalette.textSecondary
                        } else Color(0xFFC7CBD4)
                    )
                    if (!connected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (connecting) tr(R.string.ui_b54bab56d7)
                                else tr(R.string.ui_1e98458304),
                            fontSize = 13.sp,
                            color = if (heroPalette.isGlass) {
                                heroPalette.textSecondary
                            } else Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item(key = "info") {
            PodsInfoCard(
                macAddress = macAddress,
                codecEnabled = connected,
                showBattery = batteries.isNotEmpty(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        BatteryComponent.LEFT to R.string.ui_750774b373,
                        BatteryComponent.RIGHT to R.string.ui_42273c8f99,
                        BatteryComponent.CASE to R.string.ui_4042122a1b,
                    ).forEach { (component, labelRes) ->
                        batteries.find { it.component == component }?.let {
                            BatteryArc(label = tr(labelRes), battery = it)
                        }
                    }
                }
            }
        }

        item(key = "now_playing") {
            PodsNowPlayingCard()
        }


        if (baseCapabilities.contains(BaseCapability.LISTENING_MODE)) {
            item(key = "listening_mode") {
                Column {
                    PodsGroupLabel(if (connected) tr(R.string.ui_9139229e09) else tr(R.string.ui_65882706ec))
                    PodsCard {
                        ListeningModePills(
                            currentMode = state.controlStates[ControlCommandIdentifier.LISTENING_MODE]
                                ?.getOrNull(0)?.toInt() ?: 3,
                            showOff = state.controlStates[ControlCommandIdentifier.ALLOW_OFF_OPTION]
                                ?.getOrNull(0)?.toInt() == 1,
                            onModeChanged = { mode ->
                                setControlCommandInt(ControlCommandIdentifier.LISTENING_MODE, mode)
                            }
                        )
                    }
                }
            }
        }

        // Thẻ Điều khiển duy nhất: nhấn giữ hai tai và điều khiển
        // cuộc gọi gộp chung tại Trang chủ, tab Cài đặt không còn
        // thẻ Điều khiển trùng lặp.
        if (connected) item(key = "controls") {
            Column {
                PodsGroupLabel(tr(R.string.ui_745dd9fef8))
                PodsCard {
                    if (baseCapabilities.contains(BaseCapability.STEM_CONFIG)) {
                        PodsRow(
                            title = tr(R.string.ui_18f3d59051),
                            subtitle = stemActionLabel(settings.leftLongPressAction),
                            icon = PodsIcons.LeftBud,
                            iconTint = PodsColors.ElectricBlue,
                            onClick = navigateToLeftLongPress
                        )
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.ui_bc0ff282c6),
                            subtitle = stemActionLabel(settings.rightLongPressAction),
                            icon = PodsIcons.RightBud,
                            iconTint = PodsColors.PulsePink,
                            onClick = navigateToRightLongPress
                        )
                        PodsDivider()
                    }
                    val muteUnmuteText = stringResource(R.string.mute_unmute)
                    val hangUpText = stringResource(R.string.hang_up)
                    PodsRow(
                        title = muteUnmuteText,
                        subtitle = tr(R.string.ui_c0293d6d05),
                        icon = PodsIcons.MicOff,
                        iconTint = PodsColors.Success,
                        onClick = { navigateToCallControlScreen(muteUnmuteText) }
                    )
                    PodsDivider()
                    PodsRow(
                        title = hangUpText,
                        subtitle = tr(R.string.ui_c0293d6d05),
                        icon = PodsIcons.PhoneDown,
                        iconTint = PodsColors.Danger,
                        onClick = { navigateToCallControlScreen(hangUpText) }
                    )
                }
            }
        }

        // Đổi tên chỉ còn tại Trang chủ; nhịp tim, ghi âm và EQ đã
        // có tab/màn hình riêng nên không lặp lối tắt tại đây.
        if (connected) item(key = "device") {
            Column {
                PodsGroupLabel(tr(R.string.ui_931c0088e1))
                PodsCard {
                    PodsRow(
                        title = tr(R.string.ui_499ee6f224),
                        subtitle = metadata.name,
                        icon = PodsIcons.Pencil,
                        iconTint = PodsColors.TextSecondary,
                        onClick = navigateToRename
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_056ba157b3),
                        subtitle = tr(R.string.ui_e94450350d),
                        icon = PodsIcons.Mic,
                        iconTint = PodsColors.Success,
                        onClick = navigateToMicrophoneSettings
                    )
                    if (baseCapabilities.contains(BaseCapability.HEAD_GESTURES)) {
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.ui_4e97757304),
                            subtitle = tr(R.string.ui_fd458b0376),
                            icon = PodsIcons.HeadGesture,
                            iconTint = PodsColors.Violet,
                            value = if (settings.headGesturesEnabled) tr(R.string.ui_1994d0fa68) else tr(R.string.ui_e149b2f3ed),
                            onClick = navigateToHeadTracking
                        )
                    }
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_67ecc37ca3),
                        subtitle = tr(R.string.ui_f8c93116b6),
                        icon = PodsIcons.Accessibility,
                        iconTint = PodsColors.TextSecondary,
                        onClick = navigateToAccessibility
                    )
                }
            }
        }

        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun PodsAudioTab(
    uiState: AppleUiState,
    setControlCommandBoolean: (ControlCommandIdentifier, Boolean) -> Unit,
    setCustomEqEnabled: (Boolean) -> Unit,
    setCustomEq: (Int, Int, Int) -> Unit,
    setAudioFilterFx: (String, Boolean, Int) -> Unit,
    navigateToTransparencyCustomization: () -> Unit,
    navigateToRecording: () -> Unit
) {
    val state = uiState.state
    val metadata = uiState.metadata
    val spec = AirPodsSpecs.getSpec(metadata.model)
    val connected = uiState.connectionState == ConnectionState.CONNECTED
    val baseCapabilities = if (connected && metadata.model != AirPodsModel.UNKNOWN) {
        spec.baseCapabilities
    } else {
        emptySet()
    }
    val customEq = connected && metadata.version3.firstOrNull()?.isDigit() == true &&
        metadata.version3.first().digitToInt() >= 9

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            PodsLargeTitle(title = tr(R.string.ui_ad94243053))
        }
        // Toàn bộ EQ + trình lọc âm hiện thẳng trên tab, không
        // popup, áp dụng ngay khi chạm/kéo/chọn.
        item(key = "eq") {
            EqualizerContent(
                uiState = uiState,
                setCustomEqEnabled = setCustomEqEnabled,
                setCustomEq = setCustomEq,
                setAudioFilterFx = setAudioFilterFx,
                showAirPodsEq = customEq,
            )
        }
        if (baseCapabilities.contains(BaseCapability.ADAPTIVE_VOLUME) ||
            baseCapabilities.contains(BaseCapability.CONVERSATION_AWARENESS)
        ) item(key = "toggles") {
            Column {
                PodsGroupLabel(tr(R.string.ui_d2ede3fc5d))
                PodsCard {
                    var first = true
                    if (baseCapabilities.contains(BaseCapability.ADAPTIVE_VOLUME)) {
                        PodsToggleRow(
                            icon = PodsIcons.Speaker,
                            iconTint = PodsColors.ElectricBlue,
                            title = tr(R.string.ui_845077c590),
                            subtitle = tr(R.string.ui_b5e9244a0e),
                            checked = state.controlStates[ControlCommandIdentifier.ADAPTIVE_VOLUME_CONFIG]
                                ?.getOrNull(0) == 0x01.toByte(),
                            onCheckedChange = { checked ->
                                setControlCommandBoolean(
                                    ControlCommandIdentifier.ADAPTIVE_VOLUME_CONFIG, checked
                                )
                            }
                        )
                        first = false
                    }
                    if (baseCapabilities.contains(BaseCapability.CONVERSATION_AWARENESS)) {
                        if (!first) PodsDivider()
                        PodsToggleRow(
                            icon = PodsIcons.Conversation,
                            iconTint = PodsColors.Success,
                            title = tr(R.string.ui_df24aae267),
                            subtitle = tr(R.string.ui_4d59393987),
                            checked = state.controlStates[ControlCommandIdentifier.CONVERSATION_DETECT_CONFIG]
                                ?.getOrNull(0) == 0x01.toByte(),
                            onCheckedChange = { checked ->
                                setControlCommandBoolean(
                                    ControlCommandIdentifier.CONVERSATION_DETECT_CONFIG, checked
                                )
                            }
                        )
                        first = false
                    }
                }
            }
        }
        item(key = "more") {
            val hearingAidEnabled =
                state.controlStates[ControlCommandIdentifier.HEARING_AID]?.getOrNull(1) == 0x01.toByte() &&
                    state.controlStates[ControlCommandIdentifier.HEARING_AID]?.getOrNull(0) == 0x01.toByte()
            Column {
                PodsGroupLabel(tr(R.string.ui_cc88682f18))
                PodsCard {
                    if (connected && !hearingAidEnabled && uiState.vendorIdHook) {
                        PodsRow(
                            title = stringResource(R.string.customize_transparency_mode),
                            subtitle = tr(R.string.ui_41528fc302),
                            icon = PodsIcons.EarWaves,
                            iconTint = PodsColors.ElectricBlue,
                            onClick = navigateToTransparencyCustomization
                        )
                        PodsDivider()
                    }
                    PodsRow(
                        title = tr(R.string.ui_5c02d84597),
                        icon = PodsIcons.Mic,
                        iconTint = PodsColors.PulsePink,
                        onClick = navigateToRecording
                    )
                }
            }
        }
        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun PodsSettingsTab(
    uiState: AppleUiState,
    macAddress: String? = null,
    appSettingsViewModel: AppSettingsViewModel,
    updateSettings: (transform: (AppleSettings) -> AppleSettings) -> Unit,
    disconnect: () -> Unit,
    navigateToVersion: () -> Unit,
    navigateToOverlaySettings: () -> Unit,
    navigateToProxConnectSettings: () -> Unit
) {
    val metadata = uiState.metadata
    val settings = uiState.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            PodsLargeTitle(title = tr(R.string.ui_01f3f39ff2), subtitle = metadata.name.ifBlank { "AirPods" })
        }
        item(key = "device") {
            Column {
                PodsGroupLabel(tr(R.string.ui_931c0088e1))
                PodsCard {
                    PodsToggleRow(
                        icon = PodsIcons.Ear,
                        iconTint = PodsColors.ElectricBlue,
                        title = tr(R.string.ui_9d5f03c202),
                        subtitle = tr(R.string.ui_e5c22bdbef),
                        checked = settings.disconnectWhenNotWearing,
                        onCheckedChange = { enabled ->
                            updateSettings { it.copy(disconnectWhenNotWearing = enabled) }
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_962c2b10e1),
                        subtitle = tr(R.string.ui_9824c303a2),
                        icon = PodsIcons.Island,
                        iconTint = PodsColors.Violet,
                        onClick = navigateToOverlaySettings
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_61a1650293),
                        subtitle = tr(R.string.ui_4ed29d72b4),
                        icon = PodsIcons.Bolt,
                        iconTint = PodsColors.ElectricBlue,
                        onClick = navigateToProxConnectSettings
                    )
                    PodsAppleDeviceToggleRow(appSettingsViewModel)
                }
            }
        }
        item(key = "app") {
            PodsApplicationSettingsGroup(appSettingsViewModel)
        }
        item(key = "advanced") {
            PodsAdvancedOptionsGroup()
        }
        item(key = "info") {
            PodsDeviceInfoVersionGroup(
                deviceName = metadata.name,
                modelName = metadata.modelName,
                firmwareVersion = metadata.version1,
                onFirmwareClick = navigateToVersion
            )
        }
        item(key = "reset") {
            PodsResetAppSettingsGroup(appSettingsViewModel)
        }
        item(key = "disconnect") {
            val palette = podsPalette()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(podsCornerDp(miuixDp = 24f)))
                    .background(palette.cardColor)
                    .then(
                        if (palette.isGlass) {
                            Modifier.border(
                                1.dp,
                                palette.cardBorder,
                                RoundedCornerShape(podsCornerDp(miuixDp = 24f))
                            )
                        } else Modifier
                    )
                    .clickable { disconnect() }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr(R.string.ui_5e7b668bb6),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PodsColors.Danger
                )
            }
        }
        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }

}

@Composable
private fun PodsHealthTab(
    uiState: AppleUiState,
    navigateToHeartRate: () -> Unit,
    navigateToHearingProtection: () -> Unit,
    navigateToHearingAid: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            PodsLargeTitle(title = tr(R.string.ui_77e26a9a2c))
        }
        item(key = "health") {
            val connected = uiState.connectionState == ConnectionState.CONNECTED
            val model = uiState.metadata.model
            val caps = if (connected && model != AirPodsModel.UNKNOWN) {
                AirPodsSpecs.getSpec(model).baseCapabilities
            } else {
                emptySet()
            }
            val heart = BaseCapability.HRM in caps
            val protection = BaseCapability.LOUD_SOUND_REDUCTION in caps ||
                BaseCapability.PPE in caps
            val aid = BaseCapability.HEARING_AID in caps
            if (!heart && !protection && !aid) {
                Text(
                    text = if (connected) tr(R.string.health_unavailable)
                        else tr(R.string.ui_1e98458304),
                    fontSize = 14.sp,
                    color = podsPalette().textSecondary,
                )
            } else {
                PodsCard {
                    if (heart) {
                        PodsRow(
                            title = tr(R.string.ui_fe135b6bf5),
                            icon = PodsIcons.HeartPulse,
                            iconTint = PodsColors.PulsePink,
                            value = uiState.state.currentHeartRate?.bpm?.let { "$it BPM" },
                            onClick = navigateToHeartRate
                        )
                    }
                    if (protection) {
                        if (heart) PodsDivider()
                        PodsRow(
                            title = tr(R.string.ui_bbd5d36aac),
                            icon = PodsIcons.EarShield,
                            iconTint = PodsColors.Success,
                            onClick = navigateToHearingProtection
                        )
                    }
                    if (aid) {
                        if (heart || protection) PodsDivider()
                        PodsRow(
                            title = tr(R.string.ui_266aed4723),
                            icon = PodsIcons.Ear,
                            iconTint = PodsColors.MiuixBlue,
                            onClick = navigateToHearingAid
                        )
                    }
                }
            }
        }
    }
}
