package com.vmtt.podsfake.presentation.overlays

import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.data.app.OverlayBackgroundColor
import com.vmtt.podsfake.data.app.ProximityCardSettings
import com.vmtt.podsfake.data.app.resolve
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.design.rememberPodsDarkTheme
import com.vmtt.podsfake.presentation.icons.PodsIcons
import kotlin.math.roundToInt
import android.view.Surface as AndroidSurface
import com.vmtt.podsfake.core.R as coreR

/**
 * Thẻ kết nối gần kiểu iOS bằng Liquid Glass: nền mờ toàn màn
 * hình, thẻ kính nổi từ dưới lên với hình tai nghe lớn, pin
 * trái/phải/hộp thật, nút Kết nối/Đóng; vuốt xuống, chạm nền mờ
 * hoặc chờ tự đóng đều đóng được. Kích thước/vị trí/màu nền và
 * các công tắc tuỳ chỉnh cũ vẫn được tôn trọng.
 */
@Composable
fun ProximityCardContent(
    name: String,
    batteries: Set<Battery>,
    settings: ProximityCardSettings,

    @DrawableRes primaryImageRes: Int = coreR.drawable.img_airpods_pro_3_buds,
    @DrawableRes caseImageRes: Int? = null,
    @RawRes videoResId: Int = coreR.raw.airpods_pro_2_prox_loop,

    cardState: ProximityCardState,
    onConnect: () -> Unit,
    onInteractionStart: () -> Unit = {},
    onInteractionEnd: () -> Unit = {},
    onDismissed: () -> Unit = {},
    onClosed: () -> Unit,
    airPodsConnected: Boolean = false,
    previewMode: Boolean = false
) {
    val appDark = rememberPodsDarkTheme()
    val customBackground = settings.backgroundColor
        .takeUnless { it is OverlayBackgroundColor.Default }
        ?.resolve()
    val dark = if (customBackground != null) {
        customBackground.luminance() < 0.5f
    } else appDark

    LiquidGlassOverlayTheme(dark = dark) {
        ProximityGlassContent(
            name = name,
            batteries = batteries,
            settings = settings,
            primaryImageRes = primaryImageRes,
            caseImageRes = caseImageRes,
            videoResId = videoResId,
            cardState = cardState,
            onConnect = onConnect,
            onInteractionStart = onInteractionStart,
            onInteractionEnd = onInteractionEnd,
            onDismissed = onDismissed,
            onClosed = onClosed,
            airPodsConnected = airPodsConnected,
            previewMode = previewMode,
            dark = dark,
            customBackground = customBackground
        )
    }
}

@Composable
private fun ProximityGlassContent(
    name: String,
    batteries: Set<Battery>,
    settings: ProximityCardSettings,
    @DrawableRes primaryImageRes: Int,
    @DrawableRes caseImageRes: Int?,
    @RawRes videoResId: Int,
    cardState: ProximityCardState,
    onConnect: () -> Unit,
    onInteractionStart: () -> Unit = {},
    onInteractionEnd: () -> Unit = {},
    onDismissed: () -> Unit = {},
    onClosed: () -> Unit,
    airPodsConnected: Boolean,
    previewMode: Boolean,
    dark: Boolean,
    customBackground: Color?
) {
    val visibilityState = remember { MutableTransitionState(false) }
    LaunchedEffect(cardState) {
        visibilityState.targetState = cardState == ProximityCardState.VISIBLE
    }
    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState) {
        if (visibilityState.isIdle && !visibilityState.currentState) {
            onClosed()
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // Kích thước tuỳ chỉnh lưu bằng pixel. Thẻ mới thấp khoảng
    // một nửa thẻ cũ trong ảnh chụp 29/12: mặc định khoảng
    // 218dp cao, dải tuỳ chỉnh thật 196-248dp. Trước đây thẻ bị
    // kẹp cứng 380-430dp nên kéo thanh trượt gần như không đổi.
    val settingsWidthDp = with(density) { settings.width.toDp() }
    val settingsHeightDp = with(density) { settings.height.toDp() }
    val cardWidth = settingsWidthDp.coerceIn(
        ProximityCardSettings.MIN_WIDTH_DP.dp,
        minOf(
            ProximityCardSettings.MAX_WIDTH_DP.dp,
            (configuration.screenWidthDp - 20).dp
                .coerceAtLeast(ProximityCardSettings.MIN_WIDTH_DP.dp)
        )
    )
    val cardHeight = settingsHeightDp.coerceIn(
        ProximityCardSettings.MIN_HEIGHT_DP.dp,
        ProximityCardSettings.MAX_HEIGHT_DP.dp
    )
    val radiusDp = with(density) { settings.borderRadius.toDp() }
        .coerceIn(
            ProximityCardSettings.MIN_BORDER_RADIUS_DP.dp,
            ProximityCardSettings.MAX_BORDER_RADIUS_DP.dp
        )
    val borderWidthDp = with(density) { settings.borderWidth.toDp() }
        .coerceIn(0.dp, ProximityCardSettings.MAX_BORDER_WIDTH_DP.dp)
    val shape = RoundedCornerShape(radiusDp)
    val foreground = if (dark) Color.White else Color(0xFF15171C)
    val bottomMargin = with(density) { settings.offsetY.toDp() }
        .coerceIn(0.dp, ProximityCardSettings.MAX_OFFSET_DP.dp)
    // Chiều cao vùng ảnh/pin co giãn theo chiều cao thẻ đã chọn
    // để tuỳ chỉnh cao/thấp nhìn thấy ngay mà không cắt thông tin.
    val mediaHeight = (cardHeight - 138.dp).coerceIn(58.dp, 96.dp)
    val buttonHeight = if (cardHeight >= 228.dp) 46.dp else 42.dp

    fun dismiss() {
        onDismissed()
        coroutineScope.launch {
            offsetY.animateTo(900f, tween(180))
            onClosed()
        }
    }

    val draggableState = rememberDraggableState { delta ->
        coroutineScope.launch {
            offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f))
        }
    }

    val centerOnTablet = settings.centerOnTablet &&
        configuration.screenWidthDp >= 600
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (centerOnTablet) {
            Alignment.Center
        } else Alignment.BottomCenter
    ) {
        // Nền mờ phía sau: chạm ngoài thẻ để đóng.
        AnimatedVisibility(
            visibleState = visibilityState,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = if (previewMode) {
                                // Xem thử nhúng trong trình chỉnh:
                                // không vẽ vệt nền chữ nhật quanh thẻ
                                // và không chặn chạm của điều khiển.
                                0f
                            } else {
                                (0.34f * settings.backgroundAlpha)
                                    .coerceIn(0f, 0.5f)
                            }
                        )
                    )
                    .then(
                        if (previewMode) {
                            Modifier
                        } else {
                            Modifier.clickable { dismiss() }
                        }
                    )
            )
        }

        AnimatedVisibility(
            visibleState = visibilityState,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(220)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(240)
            ) + fadeOut(tween(180)),
            modifier = Modifier.padding(bottom = if (centerOnTablet) 0.dp else 18.dp + bottomMargin)
        ) {
            val (pressSource, press) = rememberLiquidGlassPress()
            Box(
                modifier = Modifier
                    .width(cardWidth)
                    .height(cardHeight)
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = draggableState,
                        onDragStarted = { onInteractionStart() },
                        onDragStopped = { velocity ->
                            onInteractionEnd()
                            coroutineScope.launch {
                                if (offsetY.value > 130f || velocity > 1100f) {
                                    onDismissed()
                                    offsetY.animateTo(900f, tween(170))
                                    onClosed()
                                } else {
                                    offsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                                }
                            }
                        }
                    )
                    .liquidGlassOverlaySurface(
                        shape = shape,
                        cornerRadius = radiusDp,
                        dark = dark,
                        press = press,
                        baseColor = customBackground,
                        alpha = settings.backgroundAlpha.coerceIn(
                            ProximityCardSettings.MIN_OPACITY, 1f
                        ),
                        borderWidth = borderWidthDp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Thanh nắm kiểu iOS.
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(foreground.copy(alpha = 0.28f))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                color = foreground,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (airPodsConnected) {
                                                Color(0xFF30D158)
                                            } else Color(0xFF8E8E93)
                                        )
                                )
                                Text(
                                    text = stringResource(
                                        if (airPodsConnected) {
                                            R.string.overlay_connected
                                        } else R.string.overlay_not_connected
                                    ),
                                    color = foreground.copy(alpha = 0.66f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (settings.showCloseButton) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(foreground.copy(alpha = 0.10f))
                                    .clickable { dismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = PodsIcons.Close,
                                    contentDescription = stringResource(R.string.overlay_close),
                                    tint = foreground,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Ảnh và pin nằm cùng một hàng để thẻ thấp
                    // khoảng một nửa mà vẫn đủ thông tin. Ảnh
                    // tai/hộp vốn trong suốt: không clip, không
                    // nền, không viền hộp đen quanh ảnh.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(mediaHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(124.dp)
                                .height(mediaHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            if (settings.useVideo) {
                                // Video vòng lặp có nền đen sẵn;
                                // hoà Screen để phần đen tan vào
                                // nền kính, chỉ tai/hộp trắng hiện.
                                LoopingVideoView(
                                    videoResId = videoResId,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .graphicsLayer {
                                            compositingStrategy =
                                                CompositingStrategy.Offscreen
                                            blendMode = BlendMode.Screen
                                        }
                                )
                            } else {
                                Image(
                                    painter = painterResource(primaryImageRes),
                                    contentDescription = name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(if (caseImageRes != null) 82.dp else 118.dp)
                                        .height(mediaHeight)
                                )
                                if (caseImageRes != null) {
                                    Image(
                                        painter = painterResource(caseImageRes),
                                        contentDescription = stringResource(R.string.case_alt),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(54.dp)
                                            .height(mediaHeight)
                                    )
                                }
                            }
                        }

                        OverlayBatteryRow(
                            batteries = batteries,
                            leftLabel = stringResource(R.string.left),
                            rightLabel = stringResource(R.string.right),
                            caseLabel = stringResource(R.string.case_alt),
                            headsetLabel = stringResource(R.string.headset),
                            dark = dark,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        if (settings.showConnectButton && !airPodsConnected) {
                            val (connectSource, connectPress) =
                                rememberLiquidGlassPress()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(buttonHeight)
                                    .liquidGlassPressScale(connectPress)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A84FF))
                                    .clickable(
                                        interactionSource = connectSource,
                                        indication = null
                                    ) { onConnect() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.connect),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(buttonHeight)
                                .liquidGlassPressScale(press)
                                .clip(CircleShape)
                                .background(foreground.copy(alpha = 0.10f))
                                .border(
                                    0.7.dp,
                                    Color.White.copy(alpha = 0.28f),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = pressSource,
                                    indication = null
                                ) { dismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.overlay_close),
                                color = foreground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LoopingVideoView(
    @RawRes videoResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isVideoReady by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableFloatStateOf(16f / 9f) }

    LaunchedEffect(videoResId) {
        val retriever = MediaMetadataRetriever()
        try {
            val afd = context.resources.openRawResourceFd(videoResId)
            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            val w = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
            )?.toFloatOrNull()
            val h = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
            )?.toFloatOrNull()
            if (w != null && h != null && h > 0f) {
                aspectRatio = w / h
            }
        } catch (_: Exception) {
        } finally {
            retriever.release()
        }
    }

    AndroidView(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .alpha(if (isVideoReady) 1f else 0f),
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var mediaPlayer: MediaPlayer? = null

                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val surface = AndroidSurface(surfaceTexture)
                        mediaPlayer = MediaPlayer().apply {
                            val uri = Uri.parse(
                                "android.resource://${ctx.packageName}/$videoResId"
                            )
                            setDataSource(ctx, uri)
                            setSurface(surface)
                            isLooping = true
                            setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    isVideoReady = true
                                }
                                false
                            }
                            setOnPreparedListener { mp -> mp.start() }
                            prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        st: SurfaceTexture,
                        w: Int,
                        h: Int
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        mediaPlayer?.release()
                        mediaPlayer = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                        if (!isVideoReady) isVideoReady = true
                        val mp = mediaPlayer ?: return
                        if (mp.isPlaying && mp.duration > 0 &&
                            mp.currentPosition >= mp.duration - 60
                        ) {
                            mp.seekTo(0)
                        }
                    }
                }
            }
        }
    )
}
