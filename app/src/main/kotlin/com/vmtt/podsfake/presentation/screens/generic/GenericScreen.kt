/*
    Pods - màn hình thiết bị âm thanh Bluetooth chung (tai nghe/loa/
    thanh loa, không phải Apple). Giao diện thích ứng theo loại: loa
    hiện biểu tượng loa, không hiện mục đàm thoại/chống ồn của tai
    nghe. Chỉ hiện những gì hệ thống cung cấp: trạng thái A2DP (kèm
    HFP với tai nghe), codec đang phát nếu đọc được, một mức pin tổng
    nếu thiết bị báo, điều khiển nhạc/âm lượng hệ thống và ghi âm
    bằng micro điện thoại. Không hiện chế độ nghe Apple, nhấn giữ,
    trợ thính, cử chỉ đầu hay nhịp tim. EQ/tuỳ chỉnh riêng của hãng
    vẫn chỉnh trong app hãng, Pods không tranh điều khiển.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.screens.generic
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.core.devices.GenericBatterySource
import com.vmtt.podsfake.core.devices.GenericDeviceKind
import com.vmtt.podsfake.core.devices.HeadphoneBrand
import com.vmtt.podsfake.presentation.design.PodsBackground
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsLiquidTabBar
import com.vmtt.podsfake.presentation.design.PodsTabItem
import com.vmtt.podsfake.presentation.design.AnimatedDeviceVisual
import com.vmtt.podsfake.presentation.design.AudioFilterSection
import com.vmtt.podsfake.presentation.design.DeviceVisualKind
import com.vmtt.podsfake.presentation.design.EqPresetPicker
import com.vmtt.podsfake.presentation.design.PodsEqGraph
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.presentation.design.FindDeviceGuide
import com.vmtt.podsfake.presentation.design.PodsFindDeviceCard
import com.vmtt.podsfake.presentation.design.PodsInfoCard
import com.vmtt.podsfake.presentation.design.PodsNowPlayingCard
import com.vmtt.podsfake.presentation.design.PodsLargeTitle
import com.vmtt.podsfake.presentation.design.PodsMiuixTabStyle
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.PodsUiStyleStore
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.screens.settings.PodsAdvancedOptionsGroup
import com.vmtt.podsfake.presentation.screens.settings.PodsApplicationSettingsGroup
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import com.vmtt.podsfake.presentation.viewmodel.GenericUiState
import com.vmtt.podsfake.presentation.viewmodel.GenericViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.uuid.Uuid

private enum class GenericTab(private val labelRes: Int) {
    HOME(R.string.ui_738a4cd148),
    RECORDING(R.string.ui_5c02d84597),
    SETTINGS(R.string.ui_01f3f39ff2);
    val label: String get() = tr(labelRes)
}

private fun kindIcon(kind: GenericDeviceKind): ImageVector = when (kind) {
    GenericDeviceKind.HEADPHONES -> PodsIcons.Headphones
    GenericDeviceKind.SPEAKER -> PodsIcons.SpeakerBox
    GenericDeviceKind.SOUNDBAR -> PodsIcons.Soundbar
}

private fun tabIcon(tab: GenericTab, kind: GenericDeviceKind): ImageVector =
    when (tab) {
        GenericTab.HOME -> kindIcon(kind)
        GenericTab.RECORDING -> PodsIcons.Mic
        GenericTab.SETTINGS -> PodsIcons.Sliders
    }

@Composable
fun GenericRoute(
    viewModel: GenericViewModel,
    appSettingsViewModel: AppSettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsState()
    val tabs = GenericTab.entries
    // Vuốt ngang chuyển tab như phía AirPods, thanh tab giọt nước
    // đồng bộ vị trí trang + phần lẻ khi đang vuốt.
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
                        GenericTab.HOME -> GenericHomeTab(
                            uiState = uiState,
                            viewModel = viewModel,
                        )
                        GenericTab.RECORDING ->
                            GenericRecordingTab(viewModel = viewModel)
                        GenericTab.SETTINGS -> GenericSettingsTab(
                            uiState = uiState,
                            appSettingsViewModel = appSettingsViewModel,
                        )
                    }
                }
                val palette = podsPalette()
                PodsLiquidTabBar(
                    items = tabs.map { PodsTabItem(it.label, tabIcon(it, uiState.metadata.kind)) },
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
private fun GenericHomeTab(
    uiState: GenericUiState,
    viewModel: GenericViewModel,
) {
    val metadata = uiState.metadata
    val state = uiState.state
    val connected = uiState.connectionState == ConnectionState.CONNECTED
    val connecting = uiState.connectionState == ConnectionState.CONNECTING
    val kind = metadata.kind
    val isHeadphones = kind == GenericDeviceKind.HEADPHONES
    val brandLabel = if (metadata.brand == HeadphoneBrand.UNKNOWN) {
        "${kind.label} Bluetooth"
    } else {
        "${kind.label} ${metadata.brand.displayName}"
    }
    val statusLabel = when {
        connected -> tr(R.string.ui_970cd64407)
        connecting -> tr(R.string.ui_8b1052dc20)
        else -> tr(R.string.ui_00d999b4a2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            PodsLargeTitle(
                title = "Pods",
                subtitle = when {
                    connected -> tr(R.string.ui_25f0c273f8, brandLabel)
                    connecting -> tr(R.string.ui_9025652e50, kind.label.lowercase())
                    else -> tr(R.string.ui_a50227b8e4, kind.label.lowercase())
                },
            )
        }

        item(key = "hero") {
            val palette = podsPalette()
            Box(
                modifier = Modifier
                    .then(
                        if (palette.isGlass) {
                            Modifier.liquidGlassRefraction(
                                cornerRadius = podsCornerDp(),
                                strength = 32f,
                                dispersion = 7f,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(podsCornerDp()))
                    .background(
                        if (palette.isGlass) {
                            Brush.linearGradient(
                                listOf(
                                    palette.cardColor.copy(
                                        alpha = (palette.cardColor.alpha + 0.06f)
                                            .coerceAtMost(0.58f),
                                    ),
                                    palette.cardColor.copy(
                                        alpha = palette.cardColor.alpha * 0.55f,
                                    ),
                                ),
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    PodsColors.HeroDark,
                                    Color(0xFF20242C),
                                    Color(0xFF2A2E36),
                                ),
                            )
                        }
                    )
                    .then(
                        if (palette.isGlass) {
                            Modifier.border(
                                0.7.dp,
                                palette.cardBorder,
                                RoundedCornerShape(podsCornerDp()),
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(22.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (connected) {
                                        PodsColors.Success.copy(alpha = 0.18f)
                                    } else if (palette.isGlass) {
                                        palette.textSecondary.copy(alpha = 0.12f)
                                    } else {
                                        Color(0x33FFFFFF)
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = statusLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (connected) {
                                    PodsColors.Success
                                } else if (palette.isGlass) {
                                    palette.textSecondary
                                } else {
                                    Color(0xFFC7CBD4)
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedDeviceVisual(
                        kind = when (kind) {
                            GenericDeviceKind.HEADPHONES ->
                                DeviceVisualKind.HEADPHONES
                            GenericDeviceKind.SPEAKER ->
                                DeviceVisualKind.SPEAKER
                            GenericDeviceKind.SOUNDBAR ->
                                DeviceVisualKind.SOUNDBAR
                        },
                        connected = connected,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = metadata.name.ifBlank { "${kind.label} Bluetooth" },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isGlass) {
                            palette.textPrimary
                        } else {
                            Color.White
                        },
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = brandLabel,
                        fontSize = 14.sp,
                        color = if (palette.isGlass) {
                            palette.textSecondary
                        } else {
                            Color(0xFFC7CBD4)
                        },
                    )
                    if (!connected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = tr(R.string.ui_e4f43b7a9d, kind.label.lowercase()),
                            fontSize = 13.sp,
                            color = if (palette.isGlass) {
                                palette.textSecondary
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            },
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item(key = "info") {
            PodsInfoCard(
                macAddress = null,
                codecOverride = uiState.codec,
            ) {
                    val level = state.batteryLevel
                    if (level != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = PodsIcons.Battery,
                                contentDescription = "Pin ${kind.label.lowercase()}",
                                tint = if (level <= 20) {
                                    PodsColors.Danger
                                } else {
                                    PodsColors.Success
                                },
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$level%",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = podsPalette().textPrimary,
                                )
                                Text(
                                    text = when (state.batterySource) {
                                        GenericBatterySource.SYSTEM ->
                                            tr(R.string.ui_0c87dd035d)
                                        GenericBatterySource.BLE_BATTERY_SERVICE ->
                                            tr(R.string.ui_97ba35c8c0, kind.label.lowercase())
                                        GenericBatterySource.NONE -> tr(R.string.ui_5ae663acda)
                                    },
                                    fontSize = 12.sp,
                                    color = podsPalette().textSecondary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(podsPalette().arcTrack),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(level.coerceIn(0, 100) / 100f)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (level <= 20) {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    PodsColors.Danger,
                                                    PodsColors.Danger,
                                                ),
                                            )
                                        } else {
                                            PodsColors.AccentGradient
                                        }
                                    ),
                            )
                        }
                    } else {
                        PodsRow(
                            title = tr(R.string.ui_fde3ec6381, kind.label),
                            subtitle = tr(R.string.ui_071b62a693, kind.label.lowercase()),
                            icon = PodsIcons.Battery,
                            iconTint = PodsColors.TextSecondary,
                        )
                    }
            }
        }

        item(key = "media") {
            PodsNowPlayingCard()
        }


        item(key = "eq") {
            GenericEqCard(uiState = uiState, viewModel = viewModel)
        }

        item(key = "connection") {
            Column {
                PodsGroupLabel(tr(R.string.ui_62b5a5f252))
                PodsCard {
                    PodsRow(
                        title = tr(R.string.ui_c811722742),
                        subtitle = tr(R.string.ui_886282f077),
                        icon = PodsIcons.SoundWave,
                        iconTint = PodsColors.ElectricBlue,
                        value = if (state.a2dpConnected) tr(R.string.ui_5c4300f96b) else tr(R.string.ui_a6c7297d30),
                    )
                    if (isHeadphones) {
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.ui_cf3a4ec7fd),
                            subtitle = tr(R.string.ui_51c187cff0),
                            icon = PodsIcons.Phone,
                            iconTint = PodsColors.Success,
                            value = if (state.headsetConnected) {
                                tr(R.string.ui_5c4300f96b)
                            } else {
                                tr(R.string.ui_a6c7297d30)
                            },
                        )
                    }
                    PodsDivider()
                    val codec = uiState.codec
                    PodsRow(
                        title = tr(R.string.ui_083b280b2e),
                        subtitle = if (codec?.readable == true) {
                            val params = listOfNotNull(
                                codec.sampleRateLabel,
                                codec.bitsLabel,
                                codec.channelLabel,
                            ).joinToString(" · ").ifBlank {
                                tr(R.string.ui_a9d252ec46)
                            }
                            params + (codec.source?.let { tr(R.string.ui_c3b025125e, it) } ?: "")
                        } else {
                            codec?.failureDetail
                                ?: tr(R.string.ui_e7f9036c22)
                        },
                        icon = PodsIcons.MusicNote,
                        iconTint = PodsColors.Violet,
                        value = if (codec?.readable == true) {
                            codec.codecName
                        } else {
                            "—"
                        },
                    )
                }
            }
        }

        item(key = "vendor") {
            Column {
                PodsGroupLabel(tr(R.string.ui_1f5ea26c0a))
                PodsCard {
                    PodsRow(
                        title = if (isHeadphones) {
                            tr(R.string.ui_31a7428adb)
                        } else {
                            tr(R.string.ui_526adc76ec)
                        },
                        subtitle = tr(R.string.ui_b0427a0c78),
                        icon = if (isHeadphones) {
                            PodsIcons.EarShield
                        } else {
                            PodsIcons.EqSliders
                        },
                        iconTint = PodsColors.Violet,
                    )
                }
            }
        }

        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

/**
 * EQ cho thiết bị hãng khác: thẻ chỉ xem để vuốt qua không ấn
 * nhầm, chạm vào biểu đồ mới mở popup/bảng dưới để chỉnh preset,
 * EQ tham số, visualization và trình lọc âm.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenericEqCard(
    uiState: GenericUiState,
    viewModel: GenericViewModel,
) {
    val eq = uiState.eq
    val palette = podsPalette()
    var showEqSheet by remember { mutableStateOf(false) }

    @Composable
    fun EqGraph(interactive: Boolean) {
        PodsEqGraph(
            freqLabels = eq.bands.map { band ->
                if (band.centerFreqHz >= 1000) {
                    "${band.centerFreqHz / 1000}k"
                } else {
                    "${band.centerFreqHz}"
                }
            },
            detailLabels = eq.bands.map { band ->
                if (band.centerFreqHz >= 1000) {
                    "${band.centerFreqHz / 1000} kHz"
                } else {
                    "${band.centerFreqHz} Hz"
                }
            },
            levelsDb = eq.bands.map { band ->
                eq.levelsMb.getOrElse(band.index) { 0 } / 100f
            },
            minDb = (eq.bands.firstOrNull()?.minLevelMb ?: -1500) / 100f,
            maxDb = (eq.bands.firstOrNull()?.maxLevelMb ?: 1500) / 100f,
            onLevelChange = { index, levelDb ->
                viewModel.setEqBandLevel(index, (levelDb * 100).toInt())
            },
            interactive = interactive,
            visualizationActive = interactive == showEqSheet,
        )
    }

    Column {
        PodsGroupLabel("EQ")
        PodsCard {
            PodsToggleRow(
                title = tr(R.string.ui_007de20196),
                subtitle = tr(R.string.ui_343d2a4aac),
                checked = eq.enabled,
                icon = PodsIcons.EqSliders,
                iconTint = PodsColors.Violet,
                onCheckedChange = { viewModel.setEqEnabled(it) },
            )
            val attachNote = eq.attachNote
            val anyFxOn = eq.fxBassEnabled || eq.fxVirtualizerEnabled ||
                eq.fxLoudnessEnabled || eq.fxDynamicsEnabled ||
                eq.fxReverbEnabled
            if ((eq.enabled || anyFxOn) && attachNote != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = PodsIcons.Warning,
                        contentDescription = null,
                        tint = if (eq.attached) palette.textSecondary else PodsColors.Danger,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = attachNote,
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            // Chỉ xem: lớp chạm phủ toàn biểu đồ, vuốt dọc qua thẻ
            // vẫn cuộn trang, không kéo nhầm điểm nút EQ.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showEqSheet = true },
            ) {
                EqGraph(interactive = false)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tr(R.string.eq_tap_to_adjust),
                fontSize = 12.sp,
                color = palette.textSecondary,
            )
        }
    }

    if (showEqSheet) {
        PodsOptionSheet(
            onDismiss = { showEqSheet = false },
            title = "EQ",
        ) {
            // PodsOptionSheet đã cuộn toàn bộ nội dung popup. Không
            // lồng thêm verticalScroll ở đây: cột con sẽ bị đo với
            // chiều cao tối đa vô hạn và Compose sập ngay khi mở EQ.
            Column(modifier = Modifier.fillMaxWidth()) {
                EqPresetPicker(
                    selectedPresetId = eq.presetId,
                    onSelect = { viewModel.setEqPreset(it) },
                )
                Spacer(modifier = Modifier.height(8.dp))
                EqGraph(interactive = true)
                PodsSliderRow(
                    title = tr(R.string.eq_intensity),
                    value = eq.intensityPercent.toFloat(),
                    valueRange = 50f..180f,
                    valueLabel = "${eq.intensityPercent}%",
                    onValueChange = {
                        viewModel.setEqIntensity(it.toInt())
                    },
                )
                Text(
                    text = tr(R.string.eq_intensity_sub),
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tr(R.string.ui_c2ccb27657),
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                PodsDivider()
                Spacer(modifier = Modifier.height(10.dp))
                AudioFilterSection(
                    eq = eq,
                    subtitleRes = R.string.audio_filter_subtitle,
                    onChange = { effect, on, level ->
                        viewModel.setEqFx(effect, on, level)
                    },
                )
            }
        }
    }
}

@Composable
private fun GenericRecordingTab(viewModel: GenericViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var recordings by remember { mutableStateOf(viewModel.recordings()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<Recording?>(null) }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingUuid by remember { mutableStateOf<Uuid?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    fun stopPlayer() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        playingUuid = null
        isPlaying = false
    }

    fun togglePlay(recording: Recording) {
        val current = player
        if (playingUuid == recording.uuid && current != null) {
            if (isPlaying) {
                current.pause()
                isPlaying = false
            } else {
                current.start()
                isPlaying = true
            }
            return
        }
        stopPlayer()
        runCatching {
            val mediaPlayer = MediaPlayer()
            mediaPlayer.setDataSource(recording.file.absolutePath)
            mediaPlayer.setOnCompletionListener {
                isPlaying = false
                playingUuid = null
            }
            mediaPlayer.prepare()
            mediaPlayer.start()
            player = mediaPlayer
            playingUuid = recording.uuid
            isPlaying = true
        }.onFailure { stopPlayer() }
    }

    DisposableEffect(Unit) {
        onDispose {
            player?.release()
            player = null
        }
    }

    LaunchedEffect(uiState.isRecording) {
        if (uiState.isRecording) {
            stopPlayer()
            elapsedSeconds = 0
            while (true) {
                delay(1000)
                elapsedSeconds += 1
            }
        } else {
            // Chờ tệp WAV đóng xong rồi mới nạp lại danh sách.
            delay(400)
            recordings = viewModel.recordings()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDenied = false
            viewModel.startPhoneRecording()
        } else {
            permissionDenied = true
        }
    }

    fun onRecordClick() {
        if (uiState.isRecording) {
            viewModel.stopPhoneRecording()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            permissionDenied = false
            viewModel.startPhoneRecording()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val durations = remember { mutableStateMapOf<Uuid, Long>() }
    LaunchedEffect(recordings) {
        val missing = recordings.filter { it.uuid !in durations }
        if (missing.isNotEmpty()) {
            val loaded = withContext(Dispatchers.IO) {
                missing.associate { recording ->
                    recording.uuid to runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(recording.file.absolutePath)
                            retriever.extractMetadata(
                                MediaMetadataRetriever.METADATA_KEY_DURATION,
                            )?.toLongOrNull() ?: -1L
                        } finally {
                            retriever.release()
                        }
                    }.getOrDefault(-1L)
                }
            }
            durations.putAll(loaded)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            PodsLargeTitle(
                title = tr(R.string.ui_5c02d84597),
                subtitle = tr(R.string.ui_2bdba3b4a3),
            )
        }
        item(key = "recorder") {
            PodsCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (uiState.isRecording) {
                            tr(R.string.ui_a76bbd4ac1).format(
                                elapsedSeconds / 60,
                                elapsedSeconds % 60,
                            )
                        } else {
                            tr(R.string.ui_aba87fdc61)
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = podsPalette().textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = tr(R.string.ui_fbce0d01b2, uiState.metadata.kind.label),
                        fontSize = 12.sp,
                        color = podsPalette().textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    if (uiState.isRecording) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(podsPalette().arcTrack),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(
                                        uiState.recordingLevel.coerceIn(0f, 1f),
                                    )
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(PodsColors.Danger),
                            )
                        }
                    }
                    if (permissionDenied) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = tr(R.string.ui_265d1b1910),
                            fontSize = 12.sp,
                            color = PodsColors.Danger,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(PodsColors.Danger)
                            .clickable { onRecordClick() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isRecording) {
                                PodsIcons.Stop
                            } else {
                                PodsIcons.Mic
                            },
                            contentDescription = if (uiState.isRecording) {
                                tr(R.string.ui_cca899dc62)
                            } else {
                                tr(R.string.ui_5197d7ac1a)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
        item(key = "list_label") {
            PodsGroupLabel(tr(R.string.ui_8be4c8e5fd))
        }
        if (recordings.isEmpty()) {
            item(key = "empty") {
                PodsCard {
                    PodsRow(
                        title = tr(R.string.ui_6d8c93933d),
                        subtitle = tr(R.string.ui_3798b58343),
                        icon = PodsIcons.Waveform,
                        iconTint = PodsColors.TextSecondary,
                    )
                }
            }
        } else {
            items(recordings, key = { it.uuid.toString() }) { recording ->
                PodsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(PodsColors.AccentGradient)
                                .clickable { togglePlay(recording) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (
                                    playingUuid == recording.uuid && isPlaying
                                ) {
                                    PodsIcons.Pause
                                } else {
                                    PodsIcons.Play
                                },
                                contentDescription = tr(R.string.ui_1c22d4c64c),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recordingName(recording),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = podsPalette().textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = recordingSubtitle(
                                    recording,
                                    durations[recording.uuid],
                                ),
                                fontSize = 12.sp,
                                color = podsPalette().textSecondary,
                            )
                        }
                        Icon(
                            imageVector = PodsIcons.Trash,
                            contentDescription = tr(R.string.ui_e2f1347ce8),
                            tint = PodsColors.Danger,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { pendingDelete = recording },
                        )
                    }
                }
            }
        }
        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }

    pendingDelete?.let { recording ->
        PodsOptionSheet(
            onDismiss = { pendingDelete = null },
            title = tr(R.string.ui_1a6c39bd95),
            subtitle = tr(R.string.ui_d25076336d, recordingName(recording)),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(podsPalette().pillTrack)
                        .clickable { pendingDelete = null }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr(R.string.ui_33639e921b),
                        fontWeight = FontWeight.SemiBold,
                        color = podsPalette().textPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PodsColors.Danger)
                        .clickable {
                            if (playingUuid == recording.uuid) stopPlayer()
                            viewModel.deleteRecording(recording)
                            recordings = viewModel.recordings()
                            pendingDelete = null
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr(R.string.ui_82339c0a89),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

private fun recordingName(recording: Recording): String {
    val time = Instant.ofEpochMilli(recording.createdAt.toEpochMilliseconds())
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(PodsStrings.locale()))
    return tr(R.string.ui_188b3bfc3c, time)
}

private fun recordingSubtitle(recording: Recording, durationMs: Long?): String {
    val date = Instant.ofEpochMilli(recording.createdAt.toEpochMilliseconds())
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(PodsStrings.locale()))
    val duration = durationMs?.takeIf { it >= 0 }?.let {
        val totalSeconds = it / 1000
        "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }
    return if (duration != null) "$date · $duration" else date
}

@Composable
private fun GenericSettingsTab(
    uiState: GenericUiState,
    appSettingsViewModel: AppSettingsViewModel,
) {
    val metadata = uiState.metadata
    val kind = metadata.kind
    val connected = uiState.connectionState == ConnectionState.CONNECTED
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            PodsLargeTitle(
                title = tr(R.string.ui_01f3f39ff2),
                subtitle = metadata.name.ifBlank { "${kind.label} Bluetooth" },
            )
        }
        item(key = "device") {
            Column {
                PodsGroupLabel(tr(R.string.ui_931c0088e1))
                PodsCard {
                    PodsRow(
                        title = tr(R.string.ui_95724464f7),
                        subtitle = tr(R.string.ui_2720a13894),
                        icon = PodsIcons.Tag,
                        iconTint = PodsColors.ElectricBlue,
                        value = metadata.name.ifBlank { "${kind.label} Bluetooth" },
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_aa2e753925),
                        subtitle = tr(R.string.ui_a7760acb77),
                        icon = kindIcon(kind),
                        iconTint = PodsColors.Violet,
                        value = if (metadata.brand == HeadphoneBrand.UNKNOWN) {
                            tr(R.string.ui_b83b02edb6)
                        } else {
                            metadata.brand.displayName
                        },
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_2e044f0654),
                        subtitle = tr(R.string.ui_e95cd9a4cc),
                        icon = kindIcon(kind),
                        iconTint = PodsColors.ElectricBlue,
                        value = kind.label,
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_e03c1401e3),
                        subtitle = tr(R.string.ui_800df3c96b),
                        icon = PodsIcons.Bluetooth,
                        iconTint = PodsColors.Success,
                        value = if (connected) tr(R.string.ui_5c4300f96b) else tr(R.string.ui_a6c7297d30),
                    )
                }
            }
        }
        item(key = "find_device") {
            PodsFindDeviceCard(
                deviceName = metadata.name.ifBlank { null },
                macAddress = null,
                isApple = false,
                connected = connected,
                guide = if (kind == GenericDeviceKind.HEADPHONES) {
                    FindDeviceGuide.HEADPHONES
                } else {
                    FindDeviceGuide.SPEAKER
                },
            )
        }
        item(key = "app") {
            PodsApplicationSettingsGroup(appSettingsViewModel)
        }
        item(key = "advanced") {
            PodsAdvancedOptionsGroup()
        }
        item(key = "bottom") { Spacer(modifier = Modifier.height(10.dp)) }
    }
}
