/*
    Pods - thông tin nhạc đang phát thật qua MediaSession hệ thống.

    Android chỉ cho app đọc phiên media của app khác khi người dùng
    cấp quyền truy cập thông báo (Notification access). Dịch vụ lắng
    nghe thông báo dưới đây không đọc nội dung thông báo; nó chỉ là
    điều kiện hệ thống để MediaSessionManager trả các phiên đang
    hoạt động. Không có quyền thì thẻ nhạc hiện rõ cách cấp, vẫn
    điều khiển dự phòng bằng phím media hệ thống.
*/

package com.vmtt.podsfake.utils

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artwork: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val canSeek: Boolean = false,
    val appPackage: String? = null,
    val updatedAtElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
) {
    /** Tiến trình ước tính tại thời điểm hiện tại từ mốc hệ thống báo. */
    fun livePositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || updatedAtElapsedMs <= 0L) return positionMs
        val advanced = ((nowElapsedMs - updatedAtElapsedMs) * playbackSpeed).toLong()
        val value = positionMs + advanced
        return if (durationMs > 0L) value.coerceIn(0L, durationMs)
        else value.coerceAtLeast(0L)
    }
}

object NowPlayingHub {
    private val _info = MutableStateFlow<NowPlayingInfo?>(null)
    val info: StateFlow<NowPlayingInfo?> = _info.asStateFlow()

    @Volatile
    private var controller: MediaController? = null

    fun publish(value: NowPlayingInfo?, mediaController: MediaController?) {
        if ((_info.value == null) != (value == null) ||
            _info.value?.isPlaying != value?.isPlaying
        ) {
            PodsDiagnostics.log(
                "Music",
                if (value == null) "Now playing cleared"
                else "Now playing state playing=${value.isPlaying}"
            )
        }
        controller = mediaController
        _info.value = value
    }

    fun playPause(): Boolean {
        val active = controller ?: return false
        return runCatching {
            if (_info.value?.isPlaying == true) {
                active.transportControls.pause()
            } else {
                active.transportControls.play()
            }
            true
        }.getOrDefault(false)
    }

    fun next(): Boolean = runCatching {
        controller?.transportControls?.skipToNext()
        controller != null
    }.getOrDefault(false)

    fun previous(): Boolean = runCatching {
        controller?.transportControls?.skipToPrevious()
        controller != null
    }.getOrDefault(false)

    fun seekTo(positionMs: Long): Boolean = runCatching {
        controller?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
        controller != null
    }.getOrDefault(false)

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ).orEmpty()
        val component = ComponentName(
            context,
            PodsMediaNotificationListenerService::class.java,
        ).flattenToString()
        return enabled.split(':').any {
            it.equals(component, ignoreCase = true) ||
                it.startsWith(context.packageName + "/")
        }
    }
}

class PodsMediaNotificationListenerService : NotificationListenerService() {
    private var sessionManager: MediaSessionManager? = null
    private var controllers: List<MediaController> = emptyList()
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { active ->
            bindControllers(active.orEmpty())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val manager = getSystemService(MediaSessionManager::class.java)
        sessionManager = manager
        val component = ComponentName(this, javaClass)
        runCatching {
            manager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            bindControllers(manager?.getActiveSessions(component).orEmpty())
        }.onFailure {
            NowPlayingHub.publish(null, null)
        }
    }

    override fun onListenerDisconnected() {
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        bindControllers(emptyList())
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        controllers.forEach { controller ->
            callbacks.remove(controller)?.let { controller.unregisterCallback(it) }
        }
        controllers = emptyList()
        NowPlayingHub.publish(null, null)
        super.onDestroy()
    }

    private fun bindControllers(active: List<MediaController>) {
        val removed = controllers.filter { it !in active }
        removed.forEach { controller ->
            callbacks.remove(controller)?.let { controller.unregisterCallback(it) }
        }
        controllers = active
        active.forEach { controller ->
            if (controller !in callbacks) {
                val callback = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        publishBest()
                    }

                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        publishBest()
                    }

                    override fun onSessionDestroyed() {
                        publishBest()
                    }
                }
                callbacks[controller] = callback
                runCatching { controller.registerCallback(callback) }
            }
        }
        publishBest()
    }

    private fun publishBest() {
        val best = controllers.maxByOrNull { controller ->
            val state = runCatching { controller.playbackState }.getOrNull()
            val playingScore = if (state?.state == PlaybackState.STATE_PLAYING) 100 else 0
            val metadataScore = if (controller.metadata?.getString(
                    MediaMetadata.METADATA_KEY_TITLE,
                ).isNullOrBlank()
            ) 0 else 10
            playingScore + metadataScore
        }
        if (best == null) {
            NowPlayingHub.publish(null, null)
            return
        }
        val metadata = runCatching { best.metadata }.getOrNull()
        val playback = runCatching { best.playbackState }.getOrNull()
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?.takeIf { it.isNotBlank() }
        val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }
        val artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val actions = playback?.actions ?: 0L
        NowPlayingHub.publish(
            NowPlayingInfo(
                title = title,
                artist = artist,
                album = album,
                artwork = artwork,
                durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)
                    ?.coerceAtLeast(0L) ?: 0L,
                positionMs = playback?.position?.coerceAtLeast(0L) ?: 0L,
                isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
                canSeek = actions and PlaybackState.ACTION_SEEK_TO != 0L,
                appPackage = runCatching { best.packageName }.getOrNull(),
                updatedAtElapsedMs = playback?.lastPositionUpdateTime ?: 0L,
                playbackSpeed = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            ),
            best,
        )
    }
}
