/*
    Pods - AirPods companion app for Android
    Tab Ghi âm theo bố cục Trình ghi âm ColorOS: tiêu đề lớn, viên
    nang lọc, danh sách nhóm theo thời gian, nút ghi tròn đỏ dưới cùng.
    Theo hệ giao diện Pods (Miuix sáng/tối / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsPalette
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.viewmodel.AppleUiState
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import kotlin.uuid.Uuid

private enum class RecordingFilter(private val labelRes: Int) {
    ALL(R.string.ui_0bd9d4c040),
    TODAY(R.string.ui_0048b6a408),
    WEEK(R.string.ui_294086a7b9);
    val label: String get() = tr(labelRes)
}

@Composable
fun RecordingScreenRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()
    var recordings by remember { mutableStateOf(viewModel.recordings()) }

    // Ghi xong thì danh sách phải có bản ghi mới ngay.
    LaunchedEffect(uiState.state.recordingState.isRecording) {
        if (!uiState.state.recordingState.isRecording) {
            recordings = viewModel.recordings()
        }
    }

    RecordingScreen(
        uiState = uiState,
        navigateBack = navigateBack,
        recordings = recordings,
        startRecording = viewModel::startRecording,
        stopRecording = viewModel::stopRecording,
        deleteRecording = { recording ->
            viewModel.deleteRecording(recording)
            recordings = viewModel.recordings()
        }
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecordingScreen(
    uiState: AppleUiState,
    navigateBack: (() -> Unit)?,
    recordings: List<Recording>,
    startRecording: () -> Unit,
    stopRecording: () -> Unit,
    deleteRecording: (Recording) -> Unit
) {
    val state = uiState.state
    val palette = podsPalette()
    val isRecording = state.recordingState.isRecording

    var filter by rememberSaveable { mutableStateOf(RecordingFilter.ALL) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Recording?>(null) }

    // Thời lượng thật đọc từ tệp wav, không bịa số.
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
                                MediaMetadataRetriever.METADATA_KEY_DURATION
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

    // Phát trực tiếp trong app bằng MediaPlayer.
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
        }.onFailure {
            stopPlayer()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player?.release()
            player = null
        }
    }

    // Khi bắt đầu ghi thì dừng phát bản cũ.
    LaunchedEffect(isRecording) {
        if (isRecording) stopPlayer()
    }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    fun recordingDate(recording: Recording): LocalDate =
        Instant.ofEpochMilli(recording.createdAt.toEpochMilliseconds())
            .atZone(zone)
            .toLocalDate()

    fun recordingName(recording: Recording): String {
        val time = Instant.ofEpochMilli(recording.createdAt.toEpochMilliseconds())
            .atZone(zone)
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(PodsStrings.locale()))
        return tr(R.string.ui_188b3bfc3c, time)
    }

    val filtered = recordings.filter { recording ->
        val date = recordingDate(recording)
        val matchesFilter = when (filter) {
            RecordingFilter.ALL -> true
            RecordingFilter.TODAY -> date == today
            RecordingFilter.WEEK ->
                ChronoUnit.DAYS.between(date, today) in 0..6
        }
        val matchesQuery = query.isBlank() ||
            recordingName(recording).contains(query, ignoreCase = true) ||
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(PodsStrings.locale()))
                .contains(query, ignoreCase = true)
        matchesFilter && matchesQuery
    }

    val groups = filtered.groupBy { recording ->
        val date = recordingDate(recording)
        when {
            date == today -> tr(R.string.ui_0048b6a408)
            date == today.minusDays(1) -> tr(R.string.ui_47bd3511b2)
            ChronoUnit.DAYS.between(date, today) in 2..6 -> tr(R.string.ui_b5fcd24b02)
            date.year == today.year && date.month == today.month -> tr(R.string.ui_b58c3ed389)
            else -> date.year.toString()
        }
    }

    PodsDeepScaffold(
        title = tr(R.string.ui_5c02d84597),
        navigateBack = navigateBack,
        subtitle = if (isRecording) {
            tr(R.string.ui_6c360d21ac)
        } else {
            tr(R.string.ui_4fa6b281a1)
        },
        actions = {
            val (searchSource, searchPress) = rememberLiquidGlassPress()
            Box(
                modifier = Modifier
                    .then(
                        if (palette.isGlass) {
                            Modifier
                                .liquidGlassPressScale(searchPress)
                                .liquidGlassRefraction(
                                    cornerRadius = 21.dp,
                                    strength = 15f,
                                    dispersion = 4.5f,
                                    press = searchPress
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
                        interactionSource = searchSource,
                        indication = if (palette.isGlass) null else LocalIndication.current
                    ) {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PodsIcons.Search,
                    contentDescription = tr(R.string.ui_b64ec493d5),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = searchOpen) {
                    val corner = podsCornerDp(scale = 0.62f, miuixDp = 18f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .then(
                                if (palette.isGlass) {
                                    Modifier.liquidGlassRefraction(cornerRadius = corner)
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(corner))
                            .background(palette.cardColor)
                            .then(
                                if (palette.isGlass || palette.isDark) {
                                    Modifier.border(1.dp, palette.cardBorder, RoundedCornerShape(corner))
                                } else Modifier
                            )
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = tr(R.string.ui_e1a3b36697),
                                fontSize = 15.sp,
                                color = palette.textSecondary
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = palette.textPrimary,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(PodsColors.PulsePink),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Hàng viên nang lọc như Trình ghi âm ColorOS. Dữ liệu
                // của Pods không phân biệt ghi âm cuộc gọi nên lọc
                // theo thời gian thật thay vì bịa nhóm.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecordingFilter.entries.forEach { item ->
                        FilterPill(
                            label = item.label,
                            selected = filter == item,
                            palette = palette,
                            onClick = { filter = item }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = isRecording,
                    label = "recording_content",
                    modifier = Modifier.weight(1f)
                ) { recording ->
                    if (recording) {
                        RecordingWaveform(
                            level = state.microphoneState.level,
                            startedAtMillis = state.recordingState.recording
                                ?.createdAt?.toEpochMilliseconds(),
                            palette = palette
                        )
                    } else if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(48.dp))
                            Text(
                                text = if (recordings.isEmpty()) {
                                    tr(R.string.ui_6d8c93933d)
                                } else {
                                    tr(R.string.ui_c8ce4cc581)
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (recordings.isEmpty()) {
                                    tr(R.string.ui_99b482d44b)
                                } else {
                                    tr(R.string.ui_d1e21e8b0c)
                                },
                                fontSize = 14.sp,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            groups.forEach { (groupLabel, groupRecordings) ->
                                item(key = "group_$groupLabel") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(
                                            start = 4.dp,
                                            top = 6.dp,
                                            bottom = 10.dp
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(PodsColors.AccentGradient)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = groupLabel,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                                item(key = "card_$groupLabel") {
                                    PodsCard {
                                    groupRecordings.forEachIndexed { index, item ->
                                        if (index > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(0.6.dp)
                                                    .background(palette.divider)
                                            )
                                        }
                                        RecordingRow(
                                            name = recordingName(item),
                                            dateLabel = Instant.ofEpochMilli(
                                                item.createdAt.toEpochMilliseconds()
                                            ).atZone(zone).format(
                                                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(PodsStrings.locale())
                                            ),
                                            durationMillis = durations[item.uuid],
                                            isCurrent = playingUuid == item.uuid,
                                            isPlaying = playingUuid == item.uuid && isPlaying,
                                            palette = palette,
                                            onTogglePlay = { togglePlay(item) },
                                            onLongClick = { pendingDelete = item }
                                        )
                                    }
                                    }
                                    Spacer(modifier = Modifier.height(18.dp))
                                }
                            }
                            item(key = "hint") {
                                Text(
                                    text = tr(R.string.ui_fbbc4a5446),
                                    fontSize = 13.sp,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                )
                            }
                            item(key = "bottom_space") {
                                Spacer(modifier = Modifier.height(112.dp))
                            }
                        }
                    }
                }
            }

            // Nút ghi âm tròn đỏ lớn cố định dưới cùng như ảnh mẫu.
            RecordButton(
                isRecording = isRecording,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
                onClick = {
                    if (isRecording) stopRecording() else startRecording()
                }
            )
        }
    }

    pendingDelete?.let { target ->
        PodsOptionSheet(onDismiss = { pendingDelete = null }) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = PodsIcons.Trash,
                        contentDescription = null,
                        tint = PodsColors.Danger,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                    text = tr(R.string.ui_3920159aea),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr(R.string.ui_f4a0677af9, recordingName(target)),
                    fontSize = 14.sp,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.pillTrack)
                            .clickable { pendingDelete = null }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr(R.string.ui_33639e921b),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(PodsColors.Danger)
                            .clickable {
                                if (playingUuid == target.uuid) stopPlayer()
                                deleteRecording(target)
                                pendingDelete = null
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr(R.string.ui_82339c0a89),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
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
                            cornerRadius = 999.dp,
                            strength = if (selected) 16f else 11f,
                            dispersion = if (selected) 4.5f else 3f,
                            press = press
                        )
                } else Modifier
            )
            .clip(CircleShape)
            .background(
                if (selected) {
                    PodsColors.AccentGradient
                } else {
                    Brush.horizontalGradient(listOf(palette.cardColor, palette.cardColor))
                }
            )
            .then(
                if (palette.isGlass || palette.isDark) {
                    Modifier.border(1.dp, palette.cardBorder, CircleShape)
                } else Modifier
            )
            .clickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current
            ) { onClick() }
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else palette.textPrimary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingRow(
    name: String,
    dateLabel: String,
    durationMillis: Long?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    palette: PodsPalette,
    onTogglePlay: () -> Unit,
    onLongClick: () -> Unit
) {
    val (pressSource, press) = rememberLiquidGlassPress()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (palette.isGlass) Modifier.liquidGlassPressScale(press) else Modifier
            )
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current,
                onClick = onTogglePlay,
                onLongClick = onLongClick
            )
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    if (isCurrent) PodsColors.AccentGradient
                    else Brush.horizontalGradient(
                        listOf(
                            PodsColors.ElectricBlue.copy(alpha = 0.20f),
                            PodsColors.PulsePink.copy(alpha = 0.20f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PodsIcons.Waveform,
                contentDescription = null,
                tint = if (isCurrent) Color.White else PodsColors.PulsePink,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dateLabel,
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
                if (durationMillis != null && durationMillis >= 0) {
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = formatDuration(durationMillis),
                        fontSize = 13.sp,
                        color = palette.textSecondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        // Nút phát tròn bên phải như ảnh mẫu.
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    if (isCurrent) PodsColors.AccentGradient
                    else Brush.horizontalGradient(
                        listOf(palette.pillTrack, palette.pillTrack)
                    )
                )
                .then(
                    if (palette.isGlass || palette.isDark) {
                        Modifier.border(1.dp, palette.cardBorder, CircleShape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) {
                    PodsIcons.Pause
                } else {
                    PodsIcons.Play
                },
                contentDescription = if (isPlaying) tr(R.string.ui_b8d3bf3110) else tr(R.string.ui_fea21a8107),
                modifier = Modifier.size(20.dp),
                tint = if (isCurrent) Color.White else palette.textPrimary
            )
        }
    }
}

@Composable
private fun RecordingWaveform(
    level: Float,
    startedAtMillis: Long?,
    palette: PodsPalette
) {
    val history = rememberSaveable(
        saver = listSaver(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) {
        mutableStateListOf<Float>()
    }

    LaunchedEffect(level) {
        history += level
        while (history.size > 240) {
            history.removeAt(0)
        }
    }

    var elapsedMillis by remember { mutableLongStateOf(0L) }
    LaunchedEffect(startedAtMillis) {
        while (true) {
            elapsedMillis = if (startedAtMillis != null) {
                (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L)
            } else {
                elapsedMillis + 250L
            }
            delay(250L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = formatDuration(elapsedMillis),
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = tr(R.string.ui_e8185717cf),
            fontSize = 14.sp,
            color = PodsColors.Danger,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(24.dp))

        val corner = podsCornerDp(miuixDp = 24f)
        val shape = RoundedCornerShape(corner)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .then(
                    if (palette.isGlass) {
                        Modifier.liquidGlassRefraction(cornerRadius = corner)
                    } else Modifier
                )
                .clip(shape)
                .background(palette.cardColor)
                .then(
                    if (palette.isGlass || palette.isDark) {
                        Modifier.border(1.dp, palette.cardBorder, shape)
                    } else Modifier
                )
                .padding(vertical = 24.dp)
        ) {
            if (history.isEmpty()) return@Canvas

            val spacing = 2.dp.toPx()
            val width = 3.dp.toPx()
            val visible = ((size.width + spacing) / (width + spacing)).toInt()
            val start = (history.size - visible).coerceAtLeast(0)
            val centerY = size.height / 2f
            var x = size.width - width

            for (i in history.lastIndex downTo start) {
                val h = history[i]
                    .coerceIn(0f, 1f)
                    .let { 6.dp.toPx() + it * (size.height * 0.45f) }

                drawRoundRect(
                    brush = PodsColors.AccentGradient,
                    topLeft = Offset(x, centerY - h),
                    size = Size(width, h * 2),
                    cornerRadius = CornerRadius(width / 2, width / 2)
                )

                x -= width + spacing
                if (x < 0f) break
            }
        }
    }
}

@Composable
private fun RecordButton(
    isRecording: Boolean,
    palette: PodsPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (pressSource, press) = rememberLiquidGlassPress()
    val transition = rememberInfiniteTransition(label = "record_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "record_pulse_value"
    )
    val density = LocalDensity.current

    Box(
        modifier = modifier.size(88.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isRecording) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxRadius = size.minDimension / 2f
                drawCircle(
                    color = PodsColors.Danger.copy(alpha = (1f - pulse) * 0.35f),
                    radius = maxRadius * (0.72f + pulse * 0.28f),
                    style = Stroke(width = with(density) { 3.dp.toPx() })
                )
            }
        }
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
                .padding(4.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF6B61), PodsColors.Danger)
                    )
                )
                .then(
                    if (palette.isGlass) {
                        Modifier.border(1.dp, palette.cardBorder, CircleShape)
                    } else Modifier
                )
                .clickable(
                    interactionSource = pressSource,
                    indication = if (palette.isGlass) null else LocalIndication.current
                ) { onClick() }
                .graphicsLayer {
                    if (isRecording) {
                        val s = 1f + pulse * 0.03f
                        scaleX = s
                        scaleY = s
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "00:%02d:%02d".format(minutes, seconds)
    }
}
