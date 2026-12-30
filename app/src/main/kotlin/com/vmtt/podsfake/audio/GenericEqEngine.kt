/*
    Pods - EQ phía điện thoại cho thiết bị âm thanh hãng khác
    (tai nghe/loa/thanh loa Bluetooth).

    Cơ chế: bộ cân bằng Android (android.media.audiofx.Equalizer)
    gắn vào luồng nhạc đang phát — phiên toàn cục (session 0) và các
    phiên âm thanh mà ứng dụng nhạc công bố qua
    ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION. Đây là EQ xử lý trên
    điện thoại trước khi gửi qua Bluetooth, KHÔNG ghi vào thiết bị
    như EQ của AirPods, và không mở kênh điều khiển riêng của hãng.

    Giới hạn thật: một số ứng dụng nhạc không công bố phiên âm thanh
    hoặc máy chặn hiệu ứng trên luồng toàn cục, khi đó EQ có thể
    không nghe khác dù đã bật — giao diện hiện rõ trạng thái này.
    Chỉ nên dùng một lớp EQ: tắt EQ trong app hãng/app nhạc khi đã
    bật EQ tại đây để tránh chồng hai lớp.

    Cài đặt (bật/tắt, preset, mức từng dải) lưu riêng theo địa chỉ
    MAC của từng thiết bị và tự khôi phục khi thiết bị kết nối lại.
    Trình lọc âm cũng dùng chung bộ hiệu ứng phía điện thoại này cho
    AirPods, nhưng lưu dưới khóa riêng "airpods:<MAC>" và chỉ bật
    năm hiệu ứng lọc âm; EQ 10 dải phía điện thoại không áp lên
    AirPods, EQ 3 dải ghi vào tai nghe vẫn là đường riêng. Khi thiết
    bị đang giữ luồng ngắt kết nối, hiệu ứng được tắt hoặc chuyển
    sang thiết bị còn đang kết nối, không rò sang loa điện thoại.

    Giao diện chỉnh 10 dải (31 Hz tới 16 kHz). Bộ EQ hệ thống trên
    đa số máy chỉ có 5 dải phần cứng, nên mức 10 dải được nội suy
    theo thang log tần số xuống đúng các dải hệ thống thật khi áp
    dụng — chỉnh mịn hơn ở giao diện, giới hạn phần cứng vẫn là
    số dải của máy. Mức đã lưu của bản 5 dải cũ được nội suy sang
    10 dải khi đọc, preset cũ tính lại đúng theo preset.
*/

package com.vmtt.podsfake.audio
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.Manifest
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TAG = "PodsGenericEq"
private const val PREFS = "pods_generic_eq"
private const val DYNAMICS_RETRY_DELAY_MS = 60_000L
// Ưu tiên cao để Pods giành quyền điều khiển hiệu ứng khi app nhạc
// hoặc EQ hệ thống cũng tạo hiệu ứng trên cùng phiên. Mức 0 cũ dễ
// bị hiệu ứng khác ghi đè, nhìn như đã bật nhưng nghe không khác.
private const val EFFECT_PRIORITY = 1000
// Trần an toàn cho mỗi dải EQ phần cứng: đủ mạnh để nghe rõ, vẫn
// chừa khoảng trống tránh vỡ tiếng khi preset cộng lọc âm.
private const val EQ_SAFE_LIMIT_MB = 1200

data class GenericEqBand(
    val index: Int,
    val centerFreqHz: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int,
)

data class GenericEqPreset(
    val id: String,
    private val labelRes: Int,
    /** Điểm neo (tần số Hz -> mức dB), nội suy theo thang log tần số. */
    val anchors: List<Pair<Int, Float>>,
) {
    // Đọc nhãn lúc hiển thị để đổi ngôn ngữ không đóng băng nhãn cũ.
    val label: String get() = eqPresetById(id)?.label ?: tr(labelRes)
}

/** Tần số trung tâm 10 dải giao diện chỉnh, Hz. */
val GENERIC_EQ_UI_FREQS_HZ: List<Int> =
    listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

/** Tần số 5 dải của bản cũ, dùng để chuyển mức đã lưu sang 10 dải. */
private val LEGACY_EQ_FREQS_HZ = listOf(60, 230, 910, 3600, 14000)

/** Thư viện preset dùng chung, xem EqPresetCatalog. */
val GENERIC_EQ_PRESETS: List<GenericEqPreset> = EQ_PRESET_CATALOG.map { def ->
    GenericEqPreset(
        id = def.id,
        labelRes = 0,
        anchors = GENERIC_EQ_UI_FREQS_HZ.zip(def.gainsDb),
    )
}

const val GENERIC_EQ_PRESET_CUSTOM = "custom"

data class GenericEqState(
    val mac: String = "",
    val enabled: Boolean = false,
    val presetId: String = "balanced",
    val bands: List<GenericEqBand> = emptyList(),
    /** Mức từng dải theo chỉ số dải, đơn vị millibel (100 = 1 dB). */
    val levelsMb: List<Int> = emptyList(),
    /** True khi đã gắn được ít nhất một bộ EQ vào luồng nhạc. */
    val attached: Boolean = false,
    /** Độ mạnh EQ 50..180%; mặc định 140% để nghe khác rõ. */
    val intensityPercent: Int = 140,
    /** Số phiên hiệu ứng đang thật sự bật (đọc lại từ hệ thống). */
    val attachedSessionCount: Int = 0,
    /** Số phiên riêng của app nhạc, không tính luồng toàn cục 0. */
    val musicSessionCount: Int = 0,
    /** Lý do chưa gắn được, hiện rõ trong giao diện thay vì im lặng. */
    val attachNote: String? = null,
    // Trình lọc âm: mỗi hiệu ứng bật/tắt + mức 0..100, lưu theo
    // thiết bị, mặc định tắt. Xử lý tín hiệu thật trên điện thoại.
    val fxBassEnabled: Boolean = false,
    val fxBassLevel: Int = 55,
    val fxVirtualizerEnabled: Boolean = false,
    val fxVirtualizerLevel: Int = 55,
    val fxLoudnessEnabled: Boolean = false,
    val fxLoudnessLevel: Int = 45,
    val fxDynamicsEnabled: Boolean = false,
    val fxDynamicsLevel: Int = 55,
    val fxReverbEnabled: Boolean = false,
    val fxReverbLevel: Int = 35,
    /** Hiệu ứng máy không hỗ trợ, hiện rõ thay vì im lặng. */
    val fxUnsupported: Set<String> = emptySet(),
    /** True khi DynamicsProcessing gốc bị từ chối và đường nén thay thế đang chạy. */
    val fxDynamicsFallbackActive: Boolean = false,
)

object GenericEqEngine {

    private val _state = MutableStateFlow(GenericEqState())
    val state: StateFlow<GenericEqState> = _state.asStateFlow()

    // Trạng thái lọc âm AirPods tách riêng để giao diện hãng khác
    // và AirPods không ghi đè trạng thái của nhau khi cùng kết nối.
    private val _airPodsState = MutableStateFlow(GenericEqState())
    val airPodsState: StateFlow<GenericEqState> =
        _airPodsState.asStateFlow()

    fun airPodsKey(mac: String): String = "airpods:$mac"

    private var appContext: Context? = null
    private var receiverRegistered = false
    private var playbackCallbackRegistered = false
    // Phiên app nhạc công bố trước khi thiết bị kết nối/EQ bật vẫn
    // được nhớ để gắn ngay khi cần, thay vì bỏ lỡ broadcast mở phiên.
    private val announcedSessions = linkedSetOf<Int>()
    private var lastApplySummary: String? = null
    private var pendingApplySummary: String? = null
    private val applySummaryHandler = Handler(Looper.getMainLooper())
    private val applySummaryRunnable = Runnable {
        synchronized(this@GenericEqEngine) {
            val summary = pendingApplySummary ?: return@synchronized
            pendingApplySummary = null
            if (summary != lastApplySummary) {
                lastApplySummary = summary
                Log.i(TAG, summary)
                com.vmtt.podsfake.utils.PodsDiagnostics.log("EQ", summary)
            }
        }
    }
    private var playbackSessionProbeLogged = false
    // Phiên app nhạc tìm qua dumpsys audio bằng root/Shizuku.
    // Android 14+ ẩn danh mã phiên với app thường và nhiều app
    // nhạc không công bố phiên, nên đây là đường chính để lọc âm
    // gắn đúng luồng nhạc thay vì chỉ luồng toàn cục session 0.
    private val privilegedSessions = linkedSetOf<Int>()
    private var privilegedProbeAtMs = 0L
    private var privilegedProbeInFlight = false
    private var privilegedProbeLogged = false
    private val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeMac: String? = null
    private val connectedKeys = linkedSetOf<String>()

    // Bộ EQ theo phiên âm thanh; khóa 0 là luồng toàn cục.
    private val equalizers = mutableMapOf<Int, Equalizer>()
    private val bassBoosts = mutableMapOf<Int, BassBoost>()
    private val virtualizers = mutableMapOf<Int, Virtualizer>()
    private val loudnessEnhancers = mutableMapOf<Int, LoudnessEnhancer>()
    private val reverbs = mutableMapOf<Int, PresetReverb>()
    private val dynamicsProcessors = mutableMapOf<Int, DynamicsProcessing>()

    // Máy đã từ chối cả 4 cấu hình DynamicsProcessing trên một
    // phiên thì không thử lại ở mọi nấc kéo thanh trượt: log thật
    // ngày 2026-12-30 ghi 120 lỗi giống hệt, có lúc cách nhau chỉ
    // khoảng 11ms. Chỉ thử lại sau thời gian chờ hoặc khi có phiên
    // âm thanh mới, để vẫn bắt được trường hợp máy đổi trạng thái.
    private val dynamicsFailureAtMs = mutableMapOf<Int, Long>()
    // Đường nén thay thế khi DynamicsProcessing gốc bị máy từ chối:
    // đo mức nhạc bằng Visualizer (nếu đã có quyền ghi âm) rồi tự
    // giảm gain đoạn lớn/tăng gain đoạn nhỏ qua LoudnessEnhancer.
    // Đây là giả lập nén để test tiếng thật, không phải hiệu ứng gốc.
    private var dynamicsFallbackVisualizer: Visualizer? = null
    private var dynamicsFallbackLevel = 0f
    private var dynamicsFallbackGainMb = 0
    private var dynamicsFallbackSettings: GenericEqState? = null
    private var dynamicsFallbackLogged = false
    private val dynamicsFallbackHandler = Handler(Looper.getMainLooper())
    private val dynamicsFallbackTick = object : Runnable {
        override fun run() {
            synchronized(this@GenericEqEngine) {
                val settings = dynamicsFallbackSettings ?: return
                applyDynamicsFallbackGain(settings)
                dynamicsFallbackHandler.postDelayed(this, 140L)
            }
        }
    }
    private val fxUnsupported = mutableSetOf<String>()
    private val playbackSessions = mutableSetOf<Int>()
    private var globalAttachError: String? = null

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val sessionId = intent.getIntExtra(
                AudioEffect.EXTRA_AUDIO_SESSION,
                AudioEffect.ERROR,
            )
            if (sessionId == AudioEffect.ERROR || sessionId == 0) return
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    Log.i(TAG, "audio session opened: $sessionId")
                    synchronized(this@GenericEqEngine) {
                        announcedSessions += sessionId
                        val mac = activeMac
                        if (mac != null && needsEffects(readSaved(mac))) {
                            attachSession(sessionId)
                        }
                    }
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    Log.i(TAG, "audio session closed: $sessionId")
                    synchronized(this@GenericEqEngine) {
                        announcedSessions -= sessionId
                        releaseSession(sessionId)
                        activeMac?.let { publish(readSaved(it)) }
                    }
                }
            }
        }
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(
            configs: MutableList<AudioPlaybackConfiguration>?,
        ) {
            synchronized(this@GenericEqEngine) {
                discoverPlaybackSessions(configs)
                val mac = activeMac ?: return
                val settings = readSaved(mac)
                if (!needsEffects(settings)) return
                // Nhạc bắt đầu sau khi EQ đã bật: gắn lại toàn cục +
                // mọi phiên app nhạc đã công bố và áp lại mức, tránh
                // hiệu ứng bị hệ thống tắt khi đổi luồng phát.
                attachGlobal()
                applyToAll(settings)
                publish(settings)
                discoverPrivilegedSessions()
            }
        }
    }

    /** Đăng ký nhận phiên nhạc sớm ngay khi app khởi động. */
    @Synchronized
    fun initialize(context: Context) {
        ensureContext(context)
    }

    /** Nạp cài đặt đã lưu của thiết bị để giao diện hiện đúng. */
    @Synchronized
    fun loadState(context: Context, mac: String): GenericEqState {
        ensureContext(context)
        val saved = readSaved(mac)
        val bands = uiBands()
        val levels = normalizeLevels(saved.levelsMb, bands)
        val next = saved.copy(bands = bands, levelsMb = levels)
        val flow = flowFor(mac)
        if (flow.value.mac != mac || activeMac == null) {
            flow.value = next.copy(
                attached = hasEnabledEffects() && activeMac == mac,
                attachedSessionCount = enabledSessionCount(),
                musicSessionCount = musicSessionCount(),
                attachNote = attachNoteFor(next),
            )
        }
        return flow.value.takeIf { it.mac == mac } ?: next
    }

    /**
     * Thiết bị hãng khác vừa kết nối: khôi phục EQ đã lưu của riêng
     * máy này và gắn vào luồng nhạc nếu công tắc đang bật.
     */
    @Synchronized
    fun onDeviceConnected(context: Context, mac: String) {
        ensureContext(context)
        connectedKeys += mac
        activeMac = chooseActiveKey()
        val saved = readSaved(mac)
        val active = activeMac?.let { readSaved(it) } ?: saved
        if (needsEffects(active)) {
            attachGlobal()
        }
        applyToAll(active)
        publish(saved)
        if (active.mac != saved.mac) publish(active)
        Log.i(
            TAG,
            "EQ restored for device: enabled=${saved.enabled} " +
                "preset=${saved.presetId} attached=${hasAttachedEffects()}",
        )
    }

    /**
     * Thiết bị ngắt: nếu nó đang giữ luồng hiệu ứng thì tắt ngay;
     * còn thiết bị khác đang kết nối thì chuyển hiệu ứng sang thiết
     * bị đó theo cài đặt riêng của nó, không để rò sang loa máy.
     */
    @Synchronized
    fun onDeviceDisconnected(mac: String) {
        val wasConnected = connectedKeys.remove(mac)
        val wasActive = activeMac == mac
        // Nhiều nguồn cùng báo một lần ngắt (dịch vụ, view model):
        // lần báo trùng không tắt lại hiệu ứng và không ghi thêm
        // dòng log giống hệt.
        if (!wasConnected && !wasActive) return
        if (wasActive) {
            activeMac = chooseActiveKey()
            disableAllEffects()
            val next = activeMac?.let { readSaved(it) }
            if (next != null) {
                if (needsEffects(next)) attachGlobal()
                applyToAll(next)
                publish(next)
            }
        }
        val flow = flowFor(mac)
        if (flow.value.mac == mac) {
            flow.value = flow.value.copy(attached = false)
        }
        Log.i(TAG, "EQ detached on disconnect")
        com.vmtt.podsfake.utils.PodsDiagnostics.log("EQ", "EQ/filter detached on disconnect")
    }

    @Synchronized
    fun setEnabled(
        context: Context,
        mac: String,
        enabled: Boolean,
        deviceConnected: Boolean,
    ) {
        ensureContext(context)
        val current = readSaved(mac).copy(enabled = enabled)
        save(current)
        // Chỉ gắn vào luồng nhạc khi chính thiết bị này đang kết nối,
        // tránh EQ của loa áp lên AirPods/loa điện thoại.
        if (deviceConnected) {
            connectedKeys += mac
            activeMac = chooseActiveKey()
            if (enabled && activeMac == mac) attachGlobal()
        }
        applyActiveOr(current)
        publish(current)
    }

    @Synchronized
    fun setPreset(context: Context, mac: String, presetId: String) {
        ensureContext(context)
        val preset = GENERIC_EQ_PRESETS.firstOrNull { it.id == presetId }
            ?: return
        val bands = uiBands()
        val levels = bands.map { band ->
            (presetGainDb(preset, band.centerFreqHz) * 100).roundToInt()
                .coerceIn(band.minLevelMb, band.maxLevelMb)
        }
        // Chọn preset là ý muốn nghe ngay: tự bật EQ. Trước đây
        // preset chỉ lưu mức, công tắc vẫn tắt nên nghe không khác.
        val current = readSaved(mac).copy(
            enabled = true,
            presetId = preset.id,
            levelsMb = levels,
        )
        save(current)
        if (current.enabled && activeMac == mac) {
            attachGlobal()
        }
        applyActiveOr(current)
        publish(current)
    }

    @Synchronized
    fun setBandLevel(context: Context, mac: String, index: Int, levelMb: Int) {
        ensureContext(context)
        val bands = uiBands()
        val band = bands.getOrNull(index) ?: return
        val levels = normalizeLevels(readSaved(mac).levelsMb, bands)
            .toMutableList()
        levels[index] = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
        // Kéo dải cũng tự bật EQ để A/B nghe khác ngay.
        val current = readSaved(mac).copy(
            enabled = true,
            presetId = GENERIC_EQ_PRESET_CUSTOM,
            levelsMb = levels,
        )
        save(current)
        if (current.enabled && activeMac == mac) {
            attachGlobal()
        }
        applyActiveOr(current)
        publish(current)
    }

    /** Độ mạnh EQ riêng theo thiết bị, 50..180%. */
    @Synchronized
    fun setIntensity(context: Context, mac: String, percent: Int) {
        ensureContext(context)
        val current = readSaved(mac).copy(
            intensityPercent = percent.coerceIn(50, 180),
        )
        save(current)
        if (current.enabled && activeMac == mac) attachGlobal()
        applyActiveOr(current)
        publish(current)
    }

    /**
     * Bật/tắt và chỉnh mức một hiệu ứng lọc âm. [effect] là
     * "bass", "virtualizer", "loudness", "dynamics" hoặc "reverb";
     * [level] 0..100. Lưu riêng theo thiết bị như EQ.
     */
    @Synchronized
    fun setFx(
        context: Context,
        mac: String,
        effect: String,
        enabled: Boolean,
        level: Int,
        deviceConnected: Boolean,
    ) {
        ensureContext(context)
        val clamped = level.coerceIn(0, 100)
        val current = when (effect) {
            "bass" -> readSaved(mac).copy(
                fxBassEnabled = enabled, fxBassLevel = clamped,
            )
            "virtualizer" -> readSaved(mac).copy(
                fxVirtualizerEnabled = enabled,
                fxVirtualizerLevel = clamped,
            )
            "loudness" -> readSaved(mac).copy(
                fxLoudnessEnabled = enabled, fxLoudnessLevel = clamped,
            )
            "dynamics" -> readSaved(mac).copy(
                fxDynamicsEnabled = enabled, fxDynamicsLevel = clamped,
            )
            "reverb" -> readSaved(mac).copy(
                fxReverbEnabled = enabled, fxReverbLevel = clamped,
            )
            else -> return
        }
        save(current)
        if (deviceConnected) {
            connectedKeys += mac
            activeMac = chooseActiveKey()
            if (activeMac == mac && equalizers.isEmpty() && bassBoosts.isEmpty()) {
                attachGlobal()
            }
        }
        applyActiveOr(current)
        publish(current)
    }

    // -----------------------------------------------------------------
    // Gắn bộ EQ vào luồng nhạc
    // -----------------------------------------------------------------

    private fun ensureContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            }
            receiverRegistered = runCatching {
                appContext!!.registerReceiver(
                    sessionReceiver,
                    filter,
                    Context.RECEIVER_EXPORTED,
                )
                true
            }.getOrDefault(false)
        }
        if (!playbackCallbackRegistered) {
            playbackCallbackRegistered = runCatching {
                val audioManager = appContext!!.getSystemService(
                    AudioManager::class.java,
                )
                audioManager?.registerAudioPlaybackCallback(
                    playbackCallback,
                    Handler(Looper.getMainLooper()),
                )
                audioManager != null
            }.getOrDefault(false)
        }
    }

    private fun attachGlobal() {
        discoverPlaybackSessions()
        val real = announcedSessions + privilegedSessions + playbackSessions
        real.forEach { attachSession(it) }
        // Chỉ dùng phiên toàn cục khi chưa gắn được phiên nhạc thật,
        // tránh hai lớp hiệu ứng chồng lên nhau.
        if (real.none { it in equalizers || it in bassBoosts }) {
            if (!equalizers.containsKey(0)) {
                runCatching { Equalizer(EFFECT_PRIORITY, 0) }
                    .onSuccess { eq ->
                        equalizers[0] = eq
                        Log.i(TAG, "global Equalizer attached, bands=${eq.numberOfBands}")
                    }
                    .onFailure {
                        globalAttachError = it.message
                        Log.w(TAG, "global Equalizer unavailable", it)
                    }
            }
            attachFx(0)
        }
        if (hasAttachedEffects()) globalAttachError = null
        discoverPrivilegedSessions()
    }

    /**
     * Một số app nhạc không gửi broadcast mở phiên hiệu ứng. Log
     * thật 2026-12-30 cho thấy sessions=1 (chỉ toàn cục) và
     * musicSessions=0 dù lọc âm đang bật, nên thử đọc mã phiên từ
     * cấu hình phát đang hoạt động bằng phản chiếu. API này không
     * công khai trên mọi bản Android: không đọc được thì bỏ qua êm,
     * vẫn giữ đường broadcast + toàn cục như cũ.
     */
    private fun discoverPlaybackSessions(
        supplied: List<AudioPlaybackConfiguration>? = null,
    ) {
        val configs = supplied ?: runCatching {
            appContext?.getSystemService(AudioManager::class.java)
                ?.activePlaybackConfigurations
        }.getOrNull() ?: return
        var discovered = 0
        val current = mutableSetOf<Int>()
        configs.forEach { config ->
            val sessionId = runCatching {
                // Tên thật trong AOSP là getSessionId() (@SystemApi),
                // không phải getAudioSessionId: bản trước gọi sai tên
                // nên chỉ còn đường field, dễ bị ẩn danh/chặn.
                val method = config.javaClass.methods.firstOrNull {
                    (it.name == "getSessionId" ||
                        it.name == "getAudioSessionId") &&
                        it.parameterTypes.isEmpty()
                } ?: runCatching {
                    config.javaClass.getDeclaredMethod("getSessionId")
                }.getOrNull() ?: return@runCatching null
                (method.invoke(config) as? Number)?.toInt()
            }.getOrNull() ?: runCatching {
                val field = config.javaClass.declaredFields.firstOrNull {
                    it.name.contains("session", ignoreCase = true) &&
                        (it.type == Int::class.javaPrimitiveType ||
                            it.type == Integer::class.java)
                } ?: return@runCatching null
                field.isAccessible = true
                (field.get(config) as? Number)?.toInt()
            }.getOrNull()
            if (sessionId != null && sessionId > 0) {
                current += sessionId
                if (playbackSessions.add(sessionId)) discovered++
            }
        }
        (playbackSessions - current).forEach { gone ->
            playbackSessions -= gone
            if (gone !in announcedSessions && gone !in privilegedSessions) {
                releaseSession(gone)
            }
        }
        if (discovered > 0 && !playbackSessionProbeLogged) {
            playbackSessionProbeLogged = true
            com.vmtt.podsfake.utils.PodsDiagnostics.log(
                "EQ",
                "Discovered $discovered active playback session(s) " +
                    "for EQ/filter attach",
            )
        }
    }


    /**
     * Tìm phiên nhạc thật qua `dumpsys audio` bằng root/Shizuku
     * không tương tác. Chỉ chạy khi đang cần hiệu ứng, tối đa một
     * lần mỗi 4 giây và một lần tại một thời điểm, để không gọi su
     * liên tục. Không có đặc quyền thì bỏ qua êm và giữ đường toàn
     * cục + broadcast như cũ; giao diện vẫn báo rõ trạng thái.
     */
    private fun discoverPrivilegedSessions() {
        val context = appContext ?: return
        val mac = activeMac ?: return
        if (!needsEffects(readSaved(mac))) return
        val now = System.currentTimeMillis()
        if (privilegedProbeInFlight || now - privilegedProbeAtMs < 4_000L) return
        privilegedProbeAtMs = now
        privilegedProbeInFlight = true
        probeScope.launch {
            try {
                val report = com.vmtt.podsfake.privileged
                    .PrivilegedPermissionManager.runCommand(
                        context,
                        label = "audio session",
                        command = "dumpsys audio 2>/dev/null | " +
                            "grep -E 'sessionId[:=]' || true",
                    )
                val output = report?.results?.firstOrNull()
                    ?.takeIf { it.success }?.output ?: return@launch
                val found = AudioSessionDumpParser.parseStartedSessions(
                    output,
                    Process.myUid(),
                )
                synchronized(this@GenericEqEngine) {
                    val stale = privilegedSessions - found.toSet()
                    stale.forEach { sessionId ->
                        privilegedSessions -= sessionId
                        if (sessionId !in announcedSessions &&
                            sessionId !in playbackSessions
                        ) {
                            releaseSession(sessionId)
                        }
                    }
                    var added = 0
                    found.forEach { sessionId ->
                        if (privilegedSessions.add(sessionId)) added++
                    }
                    val active = activeMac ?: return@synchronized
                    val settings = readSaved(active)
                    if (!needsEffects(settings)) return@synchronized
                    found.forEach { attachSession(it) }
                    applyToAll(settings)
                    publish(settings)
                    if (found.isNotEmpty() && !privilegedProbeLogged) {
                        privilegedProbeLogged = true
                        com.vmtt.podsfake.utils.PodsDiagnostics.log(
                            "EQ",
                            "Privileged audio session discovery via " +
                                "${report.source}: ${found.size} started " +
                                "session(s), musicSessions=" +
                                "${musicSessionCount()}",
                        )
                    } else if (added > 0) {
                        com.vmtt.podsfake.utils.PodsDiagnostics.log(
                            "EQ",
                            "Privileged audio sessions updated: " +
                                "found=${found.size} added=$added " +
                                "musicSessions=${musicSessionCount()}",
                        )
                    }
                }
            } finally {
                synchronized(this@GenericEqEngine) {
                    privilegedProbeInFlight = false
                }
            }
        }
    }

    private fun attachSession(sessionId: Int) {
        if (!equalizers.containsKey(sessionId)) {
            runCatching { Equalizer(EFFECT_PRIORITY, sessionId) }
                .onSuccess { equalizers[sessionId] = it }
                .onFailure { Log.w(TAG, "session Equalizer failed", it) }
        }
        attachFx(sessionId)
        if (sessionId != 0 && (sessionId in equalizers || sessionId in bassBoosts)) {
            releaseSession(0)
        }
        val mac = activeMac ?: return
        applyToAll(readSaved(mac))
        publish(readSaved(mac))
    }

    private fun releaseSession(sessionId: Int) {
        dynamicsFailureAtMs.remove(sessionId)
        equalizers.remove(sessionId)?.let { eq ->
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
        listOf(
            bassBoosts.remove(sessionId),
            virtualizers.remove(sessionId),
            loudnessEnhancers.remove(sessionId),
            reverbs.remove(sessionId),
            dynamicsProcessors.remove(sessionId),
        ).forEach { fx ->
            fx?.let {
                runCatching { it.enabled = false }
                runCatching { it.release() }
            }
        }
    }

    /**
     * Tạo các hiệu ứng lọc âm cho một phiên âm thanh. Hiệu ứng nào
     * máy không hỗ trợ thì ghi nhận để giao diện báo rõ, không
     * giả vờ đang chạy. Lọc âm chỉ xử lý tín hiệu sẵn có: không
     * tạo chi tiết mới, không nâng codec/bitrate Bluetooth.
     */
    private fun attachFx(sessionId: Int) {
        if (!bassBoosts.containsKey(sessionId)) {
            runCatching { BassBoost(EFFECT_PRIORITY, sessionId) }
                .onSuccess { bassBoosts[sessionId] = it; fxUnsupported -= "bass" }
                .onFailure { fxUnsupported += "bass" }
        }
        if (!virtualizers.containsKey(sessionId)) {
            runCatching { Virtualizer(EFFECT_PRIORITY, sessionId) }
                .onSuccess { virtualizers[sessionId] = it; fxUnsupported -= "virtualizer" }
                .onFailure { fxUnsupported += "virtualizer" }
        }
        if (!loudnessEnhancers.containsKey(sessionId)) {
            runCatching { LoudnessEnhancer(sessionId) }
                .onSuccess { loudnessEnhancers[sessionId] = it; fxUnsupported -= "loudness" }
                .onFailure { fxUnsupported += "loudness" }
        }
        if (!reverbs.containsKey(sessionId)) {
            runCatching { PresetReverb(EFFECT_PRIORITY, sessionId) }
                .onSuccess { reverbs[sessionId] = it; fxUnsupported -= "reverb" }
                .onFailure { fxUnsupported += "reverb" }
        }
        if (!dynamicsProcessors.containsKey(sessionId)) {
            val lastFailureAt = dynamicsFailureAtMs[sessionId]
            // Đã có LoudnessEnhancer cho đường nén thay thế thì
            // không thử lại DynamicsProcessing gốc trên cùng một
            // phiên nữa: log 2026-12-30 cho thấy hết 60 giây app
            // lại thử và ghi thêm một lỗi unsupported dù fallback
            // đang chạy. Phiên âm thanh mới vẫn được thử gốc lại
            // vì dynamicsFailureAtMs bị xoá khi đóng phiên. Chỉ
            // khi không có đường thay thế mới thử lại sau 60 giây.
            val retryAllowed = lastFailureAt == null ||
                (loudnessEnhancers.isEmpty() &&
                    System.currentTimeMillis() - lastFailureAt >=
                    DYNAMICS_RETRY_DELAY_MS)
            if (retryAllowed) {
                runCatching { createDynamics(sessionId) }
                    .onSuccess {
                        dynamicsProcessors[sessionId] = it
                        dynamicsFailureAtMs.remove(sessionId)
                        fxUnsupported -= "dynamics"
                    }
                    .onFailure {
                        dynamicsFailureAtMs[sessionId] =
                            System.currentTimeMillis()
                        if (loudnessEnhancers.isEmpty()) {
                            fxUnsupported += "dynamics"
                        } else {
                            fxUnsupported -= "dynamics"
                        }
                    }
            } else if (loudnessEnhancers.isEmpty()) {
                fxUnsupported += "dynamics"
            } else {
                // Có LoudnessEnhancer thì đường nén thay thế dùng được,
                // không khóa công tắc Nén dải động nữa.
                fxUnsupported -= "dynamics"
            }
        }
    }

    /**
     * Bộ nén dải động: limiter kiềm đỉnh. Một số máy/ColorOS từ
     * chối cấu hình đầu tiên trên phiên toàn cục (session 0) nên
     * thử lần lượt biến thể thời gian, nén đa dải (MBC) và 1 kênh
     * trước khi kết luận không hỗ trợ; lý do thật được ghi Nhật ký.
     */
    private fun createDynamics(sessionId: Int): DynamicsProcessing {
        val configs = listOf(
            DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, false, 0, false, 0, false, 0, true,
            ).build(),
            DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                2, false, 0, false, 0, false, 0, true,
            ).build(),
            DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                2, false, 0, true, 1, false, 0, true,
            ).build(),
            DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                1, false, 0, false, 0, false, 0, true,
            ).build(),
        )
        var last: Throwable? = null
        for ((index, config) in configs.withIndex()) {
            try {
                return DynamicsProcessing(EFFECT_PRIORITY, sessionId, config).also {
                    Log.i(TAG, "DynamicsProcessing attached session=$sessionId config=$index")
                }
            } catch (t: Throwable) {
                last = t
                Log.w(TAG, "DynamicsProcessing config=$index session=$sessionId failed: ${t.message}")
            }
        }
        com.vmtt.podsfake.utils.PodsDiagnostics.error(
            "EQ", "DynamicsProcessing unsupported session=$sessionId", last,
        )
        throw last ?: IllegalStateException("DynamicsProcessing unavailable")
    }

    private fun applyFx(settings: GenericEqState) {
        val active = activeMac == settings.mac
        bassBoosts.values.forEach { fx ->
            runCatching {
                if (fx.strengthSupported) {
                    // Đường cong căn bậc hai: mức 40% cũ chỉ đạt
                    // 400/1000 nên trầm rất nhẹ; nay 40% đạt khoảng
                    // 632/1000, 100% vẫn trần 1000 an toàn.
                    fx.setStrength(strengthForLevel(settings.fxBassLevel))
                }
                fx.enabled = active && settings.fxBassEnabled
            }.onFailure { fxUnsupported += "bass" }
        }
        virtualizers.values.forEach { fx ->
            runCatching {
                if (fx.strengthSupported) {
                    // Âm trường ảo cũng dùng đường cong mạnh ở mức
                    // thấp/trung bình, trần 900 để tránh rỗng tiếng.
                    fx.setStrength(
                        (strengthForLevel(settings.fxVirtualizerLevel)
                            .toInt() * 9 / 10).toShort(),
                    )
                }
                fx.enabled = active && settings.fxVirtualizerEnabled
            }.onFailure { fxUnsupported += "virtualizer" }
        }
        val dynamicsFallback = active && settings.fxDynamicsEnabled &&
            dynamicsProcessors.isEmpty() && loudnessEnhancers.isNotEmpty()
        if (dynamicsFallback) {
            startDynamicsFallback(settings)
        } else {
            stopDynamicsFallback()
        }
        loudnessEnhancers.values.forEach { fx ->
            runCatching {
                // Mức 0..100 -> tăng độ lớn 0..15 dB. Khi nén thay
                // thế đang chạy, cộng thêm gain nén đã tính theo mức
                // nhạc; hai hiệu ứng dùng chung một LoudnessEnhancer
                // nên không mở thêm phiên hiệu ứng thứ hai.
                val loudnessGain = if (settings.fxLoudnessEnabled) {
                    settings.fxLoudnessLevel * 15
                } else {
                    0
                }
                val fallbackGain = if (dynamicsFallback) {
                    dynamicsFallbackGainMb
                } else {
                    0
                }
                fx.setTargetGain(
                    (loudnessGain + fallbackGain).coerceIn(-1200, 1500),
                )
                fx.enabled = active &&
                    (settings.fxLoudnessEnabled || dynamicsFallback)
            }.onFailure { fxUnsupported += "loudness" }
        }
        reverbs.values.forEach { fx ->
            runCatching {
                // Android chỉ cho chọn phòng, không cho mức ướt/khô.
                // Hạ ngưỡng để mức mặc định 20% đã nghe thấy phòng
                // vừa thay vì phòng nhỏ gần như không khác.
                fx.preset = when {
                    settings.fxReverbLevel < 12 ->
                        PresetReverb.PRESET_SMALLROOM
                    settings.fxReverbLevel < 55 ->
                        PresetReverb.PRESET_MEDIUMROOM
                    settings.fxReverbLevel < 85 ->
                        PresetReverb.PRESET_LARGEROOM
                    else -> PresetReverb.PRESET_LARGEHALL
                }
                fx.enabled = active && settings.fxReverbEnabled
            }.onFailure { fxUnsupported += "reverb" }
        }
        dynamicsProcessors.values.forEach { fx ->
            runCatching {
                val level = settings.fxDynamicsLevel
                // Mức càng cao ngưỡng càng thấp, nén càng mạnh.
                val limiter = DynamicsProcessing.Limiter(
                    true,
                    settings.fxDynamicsEnabled,
                    0,
                    5f,
                    60f,
                    2f + level / 12.5f,
                    -3f - level / 10f,
                    0f,
                )
                fx.setLimiterAllChannelsTo(limiter)
                fx.enabled = active && settings.fxDynamicsEnabled
                fxUnsupported -= "dynamics"
            }.onFailure {
                if (dynamicsProcessors.isEmpty() && loudnessEnhancers.isEmpty()) {
                    fxUnsupported += "dynamics"
                }
                Log.w(TAG, "apply DynamicsProcessing failed: ${it.message}")
            }
        }
    }

    private fun startDynamicsFallback(settings: GenericEqState) {
        dynamicsFallbackSettings = settings
        if (dynamicsFallbackGainMb == 0) {
            // Gain bù ban đầu để bật lên nghe khác ngay cả khi chưa
            // đo được mức nhạc; vòng gain-riding sẽ chỉnh tiếp.
            dynamicsFallbackGainMb = settings.fxDynamicsLevel * 5
        }
        if (!dynamicsFallbackLogged) {
            dynamicsFallbackLogged = true
            Log.i(TAG, "Dynamics fallback active level=${settings.fxDynamicsLevel}")
            com.vmtt.podsfake.utils.PodsDiagnostics.log(
                "EQ",
                "Dynamics fallback active (simulated compression) " +
                    "level=${settings.fxDynamicsLevel}",
            )
        }
        // Không chỉnh gain liên tục theo nhạc: gây âm lượng phập phồng.
        dynamicsFallbackGainMb = settings.fxDynamicsLevel * 5
    }

    private fun stopDynamicsFallback() {
        if (dynamicsFallbackSettings == null &&
            dynamicsFallbackVisualizer == null
        ) {
            return
        }
        dynamicsFallbackSettings = null
        dynamicsFallbackGainMb = 0
        dynamicsFallbackLevel = 0f
        dynamicsFallbackLogged = false
        dynamicsFallbackHandler.removeCallbacks(dynamicsFallbackTick)
        runCatching { dynamicsFallbackVisualizer?.setEnabled(false) }
        runCatching { dynamicsFallbackVisualizer?.release() }
        dynamicsFallbackVisualizer = null
    }

    private fun ensureDynamicsFallbackVisualizer() {
        if (dynamicsFallbackVisualizer != null) return
        val context = appContext ?: return
        val granted = context.checkSelfPermission(
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        dynamicsFallbackVisualizer = runCatching {
            Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0]
                    .coerceAtLeast(128)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int,
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sum = 0.0
                            var peak = 0f
                            for (sample in waveform) {
                                val value = kotlin.math.abs(
                                    sample.toInt() - 128,
                                ) / 128f
                                sum += value * value
                                if (value > peak) peak = value
                            }
                            val rms = kotlin.math.sqrt(
                                sum / waveform.size,
                            ).toFloat()
                            val measured = (rms * 1.8f + peak * 0.35f)
                                .coerceIn(0f, 1f)
                            synchronized(this@GenericEqEngine) {
                                dynamicsFallbackLevel =
                                    if (measured > dynamicsFallbackLevel) {
                                        measured
                                    } else {
                                        dynamicsFallbackLevel * 0.82f +
                                            measured * 0.18f
                                    }
                            }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int,
                        ) = Unit
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    false,
                )
                setEnabled(true)
            }
        }.getOrNull()
    }

    private fun applyDynamicsFallbackGain(settings: GenericEqState) {
        val level = settings.fxDynamicsLevel.coerceIn(0, 100)
        // Ngưỡng thấp dần khi mức nén cao. Đoạn nhạc lớn bị giảm
        // gain, đoạn nhỏ được tăng gain bù: cảm giác nén dải động
        // để test, ghi rõ là chế độ thay thế trong giao diện/log.
        val threshold = 0.72f - level * 0.0035f
        val measured = dynamicsFallbackLevel
        val makeupMb = level * 6
        val reductionMb = if (measured > threshold) {
            ((measured - threshold) * level * 34f).toInt()
        } else {
            0
        }
        val targetMb = (makeupMb - reductionMb).coerceIn(-1100, 900)
        // Làm mượt để tránh bơm gain giật cục.
        dynamicsFallbackGainMb +=
            ((targetMb - dynamicsFallbackGainMb) * 0.45f).toInt()
        val loudnessGain = if (settings.fxLoudnessEnabled) {
            settings.fxLoudnessLevel * 15
        } else {
            0
        }
        loudnessEnhancers.values.forEach { fx ->
            runCatching {
                fx.setTargetGain(
                    (loudnessGain + dynamicsFallbackGainMb)
                        .coerceIn(-1200, 1500),
                )
                fx.enabled = activeMac == settings.mac
            }
        }
    }

    private fun applyToAll(settings: GenericEqState) {
        val levels = normalizeLevels(settings.levelsMb, uiBands())
        equalizers.forEach { (sessionId, eq) ->
            runCatching {
                // Ánh xạ 10 dải giao diện xuống số dải phần cứng
                // thật của máy bằng nội suy log tần số: mỗi dải hệ
                // thống nhận mức nội suy tại tần số trung tâm của nó.
                val range = runCatching { eq.bandLevelRange }.getOrNull()
                val min = range?.getOrNull(0)?.toInt() ?: -1500
                val max = range?.getOrNull(1)?.toInt() ?: 1500
                val count = eq.numberOfBands.toInt()
                for (i in 0 until count) {
                    val freqHz = runCatching {
                        eq.getCenterFreq(i.toShort()) / 1000
                    }.getOrDefault(0)
                    val baseLevel = if (freqHz > 0) {
                        peakPreservingMb(freqHz, levels)
                    } else {
                        levels.getOrElse(i) { 0 }
                    }
                    // EQ mang lọc âm: BassBoost/Virtualizer trên
                    // ColorOS có thể strengthSupported=false hoặc
                    // bị bỏ qua, bật mà nghe không khác. Cộng đường
                    // cong lọc âm vào chính EQ phía điện thoại để
                    // A/B bật/tắt khác rõ trên cùng phiên nhạc.
                    // AirPods chỉ nhận phần lọc âm, không nhận EQ
                    // 10 dải của thiết bị hãng khác.
                    val userLevel = if (
                        settings.enabled &&
                        !settings.mac.startsWith("airpods:")
                    ) {
                        baseLevel * settings.intensityPercent / 100
                    } else {
                        0
                    }
                    val level = (userLevel +
                        fxCurveMb(
                            freqHz,
                            settings.copy(
                                fxBassEnabled = settings.fxBassEnabled &&
                                    bassBoosts[sessionId]?.strengthSupported != true,
                                fxVirtualizerEnabled = settings.fxVirtualizerEnabled &&
                                    virtualizers[sessionId]?.strengthSupported != true,
                                fxLoudnessEnabled = settings.fxLoudnessEnabled &&
                                    sessionId !in loudnessEnhancers,
                            ),
                        ))
                        .coerceIn(
                            maxOf(min, -EQ_SAFE_LIMIT_MB),
                            minOf(max, EQ_SAFE_LIMIT_MB),
                        )
                    eq.setBandLevel(i.toShort(), level.toShort())
                }
                eq.enabled = activeMac == settings.mac &&
                    needsEffects(settings)
            }.onFailure {
                Log.w(TAG, "apply EQ failed", it)
                com.vmtt.podsfake.utils.PodsDiagnostics.error("EQ", "Apply EQ/filter failed", it)
            }
        }
        applyFx(settings)
        logApplySummary(settings)
    }


    /**
     * Đường cong lọc âm cộng vào EQ mang (millibel theo tần số).
     * Tăng trầm: kệ trầm mạnh ở dải thấp, tắt dần tới trung.
     * Âm trường ảo: nâng cao/trung cao, lõm nhẹ trung để rộng hơn.
     * Cân bằng độ lớn: nâng nhẹ hai đầu. Vang/Nén không giả bằng EQ.
     */
    private fun fxCurveMb(freqHz: Int, settings: GenericEqState): Int {
        if (freqHz <= 0) return 0
        var total = 0f
        if (settings.fxBassEnabled) {
            val strength = strengthForLevel(settings.fxBassLevel) / 1000f
            val weight = when {
                freqHz <= 80 -> 1f
                freqHz <= 160 -> 0.85f
                freqHz <= 320 -> 0.55f
                freqHz <= 640 -> 0.25f
                else -> 0f
            }
            total += 950f * strength * weight
        }
        if (settings.fxVirtualizerEnabled) {
            val strength = strengthForLevel(settings.fxVirtualizerLevel) / 1000f
            val weight = when {
                freqHz >= 8000 -> 0.9f
                freqHz >= 4000 -> 0.75f
                freqHz >= 2000 -> 0.4f
                freqHz in 400..1000 -> -0.25f
                else -> 0f
            }
            total += 650f * strength * weight
        }
        if (settings.fxLoudnessEnabled) {
            val level = settings.fxLoudnessLevel / 100f
            val weight = when {
                freqHz <= 160 -> 0.7f
                freqHz >= 6000 -> 0.6f
                else -> 0.15f
            }
            total += 450f * level * weight
        }
        return total.roundToInt()
    }

    private fun strengthForLevel(level: Int): Short =
        (sqrt(level.coerceIn(0, 100) / 100f) * 1000f)
            .roundToInt().coerceIn(0, 1000).toShort()

    /**
     * Nội suy giữ đỉnh: EQ hệ thống thường chỉ 5 dải, lấy đúng một
     * điểm tại tần số trung tâm làm preset 10 dải bị mềm đi. Lấy
     * mẫu quanh dải phần cứng và trộn đỉnh gần nhất để bass/treble
     * nghe rõ hơn, vẫn theo đúng đường cong người dùng đã chọn.
     */
    private fun peakPreservingMb(freqHz: Int, levelsMb: List<Int>): Int {
        val center = interpolateMb(freqHz, GENERIC_EQ_UI_FREQS_HZ, levelsMb)
        val samples = listOf(0.68f, 0.84f, 1f, 1.2f, 1.45f).map { ratio ->
            interpolateMb(
                (freqHz * ratio).roundToInt().coerceAtLeast(20),
                GENERIC_EQ_UI_FREQS_HZ,
                levelsMb,
            )
        }
        val peak = samples.maxByOrNull { abs(it) } ?: center
        return (center * 0.35f + peak * 0.65f).roundToInt()
    }

    private fun enabledSessionCount(): Int {
        val sessions = linkedSetOf<Int>()
        equalizers.forEach { (id, fx) ->
            if (runCatching { fx.enabled }.getOrDefault(false)) sessions += id
        }
        listOf(
            bassBoosts, virtualizers, loudnessEnhancers,
            reverbs, dynamicsProcessors,
        ).forEach { map ->
            map.forEach { (id, fx) ->
                if (runCatching { fx.enabled }.getOrDefault(false)) {
                    sessions += id
                }
            }
        }
        return sessions.size
    }

    private fun musicSessionCount(): Int =
        (announcedSessions + privilegedSessions + playbackSessions).count { id ->
            equalizers[id]?.let {
                runCatching { it.enabled }.getOrDefault(false)
            } == true || bassBoosts[id]?.let {
                runCatching { it.enabled }.getOrDefault(false)
            } == true || loudnessEnhancers[id]?.let {
                runCatching { it.enabled }.getOrDefault(false)
            } == true
        }

    private fun hasEnabledEffects(): Boolean = enabledSessionCount() > 0


    /** Quyền điều khiển hiệu ứng đọc lại từ hệ thống: ok/lost. */
    private fun controlSummary(): String {
        val effects = listOf(
            equalizers.values, bassBoosts.values, virtualizers.values,
            loudnessEnhancers.values, reverbs.values,
            dynamicsProcessors.values,
        ).flatten()
        if (effects.isEmpty()) return "none"
        val lost = effects.count {
            !runCatching { it.hasControl() }.getOrDefault(true)
        }
        return if (lost == 0) "ok" else "lost$lost/${effects.size}"
    }

    private fun logApplySummary(settings: GenericEqState) {
        if (!needsEffects(settings) || activeMac != settings.mac) return
        val target = if (settings.mac.startsWith("airpods:")) {
            "airpods"
        } else {
            "generic"
        }
        val summary = "EQ apply target=$target " +
            "eqEnabled=${settings.enabled} " +
            "preset=${settings.presetId} intensity=${settings.intensityPercent} " +
            "sessions=${enabledSessionCount()} " +
            "musicSessions=${musicSessionCount()} " +
            "announcedSessions=${announcedSessions.size} " +
            "privilegedSessions=${privilegedSessions.size} " +
            "control=${controlSummary()} " +
            "fx bass=${settings.fxBassEnabled}/${settings.fxBassLevel} " +
            "virt=${settings.fxVirtualizerEnabled}/${settings.fxVirtualizerLevel} " +
            "loud=${settings.fxLoudnessEnabled}/${settings.fxLoudnessLevel} " +
            "dyn=${settings.fxDynamicsEnabled}/${settings.fxDynamicsLevel} " +
            "reverb=${settings.fxReverbEnabled}/${settings.fxReverbLevel}"
        // Kéo thanh trượt gọi áp dụng ở từng nấc: log thật có 76
        // dòng EQ apply trong khoảng 37 giây. Chỉ ghi trạng thái
        // cuối sau khi tay dừng 800ms, hiệu ứng vẫn áp ngay.
        if (summary != lastApplySummary) {
            pendingApplySummary = summary
            applySummaryHandler.removeCallbacks(applySummaryRunnable)
            applySummaryHandler.postDelayed(applySummaryRunnable, 800L)
        }
    }

    private fun publish(settings: GenericEqState) {
        val bands = uiBands()
        flowFor(settings.mac).value = settings.copy(
            bands = bands,
            levelsMb = normalizeLevels(settings.levelsMb, bands),
            attached = hasEnabledEffects() && activeMac == settings.mac,
            attachedSessionCount = enabledSessionCount(),
            musicSessionCount = musicSessionCount(),
            attachNote = attachNoteFor(settings),
            fxUnsupported = fxUnsupported.toSet(),
            fxDynamicsFallbackActive = settings.fxDynamicsEnabled &&
                activeMac == settings.mac &&
                dynamicsProcessors.isEmpty() &&
                loudnessEnhancers.isNotEmpty(),
        )
    }

    private fun flowFor(mac: String): MutableStateFlow<GenericEqState> =
        if (mac.startsWith("airpods:")) _airPodsState else _state

    private fun needsEffects(settings: GenericEqState): Boolean =
        (settings.enabled && !settings.mac.startsWith("airpods:")) ||
            settings.fxBassEnabled ||
            settings.fxVirtualizerEnabled || settings.fxLoudnessEnabled ||
            settings.fxDynamicsEnabled || settings.fxReverbEnabled

    private fun hasAttachedEffects(): Boolean =
        equalizers.isNotEmpty() || bassBoosts.isNotEmpty() ||
            virtualizers.isNotEmpty() || loudnessEnhancers.isNotEmpty() ||
            reverbs.isNotEmpty() || dynamicsProcessors.isNotEmpty()

    /**
     * AirPods đang kết nối thì giữ quyền giữ luồng hiệu ứng như ưu
     * tiên giao diện hiện tại; không có AirPods mới tới thiết bị
     * hãng khác kết nối gần nhất còn đang kết nối.
     */
    private fun chooseActiveKey(): String? =
        connectedKeys.lastOrNull { it.startsWith("airpods:") }
            ?: connectedKeys.lastOrNull()

    private fun applyActiveOr(current: GenericEqState) {
        val active = activeMac
        if (active == null || active == current.mac) {
            applyToAll(current)
        } else {
            applyToAll(readSaved(active))
        }
    }

    private fun disableAllEffects() {
        stopDynamicsFallback()
        equalizers.values.forEach { eq ->
            runCatching { eq.enabled = false }
        }
        listOf(
            bassBoosts.values, virtualizers.values,
            loudnessEnhancers.values, reverbs.values,
            dynamicsProcessors.values,
        ).flatten().forEach { fx ->
            runCatching { fx.enabled = false }
        }
    }

    private fun attachNoteFor(settings: GenericEqState): String? = when {
        !needsEffects(settings) -> null
        activeMac != settings.mac -> null
        musicSessionCount() > 0 -> tr(R.string.eq_status_music_session)
        hasEnabledEffects() -> tr(R.string.eq_status_global_only)
        else -> tr(R.string.ui_b23c40b7ba) +
            (globalAttachError?.let { " ($it)" } ?: "") +
            tr(R.string.ui_cfc790bc67)
    }

    /**
     * 10 dải giao diện chỉnh (31 Hz tới 16 kHz). Khoảng mức lấy từ
     * bộ EQ hệ thống khi đã gắn được, chưa gắn thì dùng ±15 dB
     * chuẩn để giao diện vẫn chỉnh và lưu được.
     */
    private fun uiBands(): List<GenericEqBand> {
        val eq = equalizers.values.firstOrNull()
        val range = eq?.let { runCatching { it.bandLevelRange }.getOrNull() }
        val min = range?.getOrNull(0)?.toInt() ?: -1500
        val max = range?.getOrNull(1)?.toInt() ?: 1500
        return GENERIC_EQ_UI_FREQS_HZ.mapIndexed { i, freq ->
            GenericEqBand(i, freq, min, max)
        }
    }

    /**
     * Chuẩn hoá mức đã lưu về đúng 10 dải giao diện. Mức của bản
     * 5 dải cũ (60/230/910/3600/14000 Hz) được nội suy sang 10 dải
     * để đường cong nghe gần như cũ; số dải lạ khác nội suy theo
     * vị trí log giữa 31 Hz và 16 kHz.
     */
    private fun normalizeLevels(
        levels: List<Int>,
        bands: List<GenericEqBand>,
    ): List<Int> {
        if (levels.isEmpty()) return bands.map { 0 }
        val sourceFreqs = when {
            levels.size == bands.size ->
                return bands.mapIndexed { i, band ->
                    levels[i].coerceIn(band.minLevelMb, band.maxLevelMb)
                }
            levels.size == LEGACY_EQ_FREQS_HZ.size -> LEGACY_EQ_FREQS_HZ
            else -> List(levels.size) { i ->
                val t = if (levels.size == 1) {
                    0.5
                } else {
                    i.toDouble() / (levels.size - 1)
                }
                kotlin.math.exp(
                    ln(31.0) + (ln(16000.0) - ln(31.0)) * t,
                ).roundToInt()
            }
        }
        return bands.map { band ->
            interpolateMb(band.centerFreqHz, sourceFreqs, levels)
                .coerceIn(band.minLevelMb, band.maxLevelMb)
        }
    }

    /** Nội suy mức millibel tại [freqHz] theo thang log tần số. */
    private fun interpolateMb(
        freqHz: Int,
        sourceFreqs: List<Int>,
        levelsMb: List<Int>,
    ): Int {
        if (sourceFreqs.isEmpty() || levelsMb.isEmpty()) return 0
        if (freqHz <= sourceFreqs.first()) return levelsMb.first()
        if (freqHz >= sourceFreqs.last()) {
            return levelsMb.getOrElse(sourceFreqs.lastIndex) { levelsMb.last() }
        }
        for (i in 0 until sourceFreqs.size - 1) {
            val f1 = sourceFreqs[i]
            val f2 = sourceFreqs[i + 1]
            if (freqHz in f1..f2) {
                val g1 = levelsMb.getOrElse(i) { 0 }
                val g2 = levelsMb.getOrElse(i + 1) { g1 }
                val t = (ln(freqHz.toDouble()) - ln(f1.toDouble())) /
                    (ln(f2.toDouble()) - ln(f1.toDouble()))
                return (g1 + (g2 - g1) * t).roundToInt()
            }
        }
        return 0
    }

    private fun presetGainDb(preset: GenericEqPreset, freqHz: Int): Float {
        val anchors = preset.anchors
        if (freqHz <= anchors.first().first) return anchors.first().second
        if (freqHz >= anchors.last().first) return anchors.last().second
        for (i in 0 until anchors.size - 1) {
            val (f1, g1) = anchors[i]
            val (f2, g2) = anchors[i + 1]
            if (freqHz in f1..f2) {
                val t = (ln(freqHz.toDouble()) - ln(f1.toDouble())) /
                    (ln(f2.toDouble()) - ln(f1.toDouble()))
                return (g1 + (g2 - g1) * t).toFloat()
            }
        }
        return 0f
    }

    // -----------------------------------------------------------------
    // Lưu riêng theo từng thiết bị
    // -----------------------------------------------------------------

    private fun readSaved(mac: String): GenericEqState {
        val prefs = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val enabled = prefs?.getBoolean("$mac.enabled", false) ?: false
        val presetId = prefs?.getString("$mac.preset", "balanced") ?: "balanced"
        val levels = prefs?.getString("$mac.levels", null)
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()
        // Bản cũ lưu 5 mức: preset tính lại đúng 10 dải theo
        // preset, Tuỳ chỉnh nội suy từ 5 mức cũ sang 10 dải.
        val migrated = if (
            levels.isNotEmpty() && levels.size != GENERIC_EQ_UI_FREQS_HZ.size
        ) {
            val preset = GENERIC_EQ_PRESETS.firstOrNull { it.id == presetId }
            if (preset != null) {
                uiBands().map { band ->
                    (presetGainDb(preset, band.centerFreqHz) * 100)
                        .roundToInt()
                        .coerceIn(band.minLevelMb, band.maxLevelMb)
                }
            } else {
                normalizeLevels(levels, uiBands())
            }
        } else {
            levels
        }
        return GenericEqState(
            mac = mac,
            enabled = enabled,
            presetId = presetId,
            levelsMb = migrated,
            intensityPercent = prefs?.getInt("$mac.intensity", 140)
                ?.coerceIn(50, 180) ?: 140,
            fxBassEnabled = prefs?.getBoolean("$mac.fx.bass.on", false)
                ?: false,
            fxBassLevel = prefs?.getInt("$mac.fx.bass.level", 55) ?: 55,
            fxVirtualizerEnabled = prefs?.getBoolean(
                "$mac.fx.virtualizer.on", false,
            ) ?: false,
            fxVirtualizerLevel = prefs?.getInt(
                "$mac.fx.virtualizer.level", 55,
            ) ?: 55,
            fxLoudnessEnabled = prefs?.getBoolean(
                "$mac.fx.loudness.on", false,
            ) ?: false,
            fxLoudnessLevel = prefs?.getInt(
                "$mac.fx.loudness.level", 45,
            ) ?: 45,
            fxDynamicsEnabled = prefs?.getBoolean(
                "$mac.fx.dynamics.on", false,
            ) ?: false,
            fxDynamicsLevel = prefs?.getInt(
                "$mac.fx.dynamics.level", 55,
            ) ?: 55,
            fxReverbEnabled = prefs?.getBoolean(
                "$mac.fx.reverb.on", false,
            ) ?: false,
            fxReverbLevel = prefs?.getInt("$mac.fx.reverb.level", 35)
                ?: 35,
        )
    }

    private fun save(settings: GenericEqState) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean("${settings.mac}.enabled", settings.enabled)
            ?.putString("${settings.mac}.preset", settings.presetId)
            ?.putString(
                "${settings.mac}.levels",
                settings.levelsMb.joinToString(","),
            )
            ?.putInt("${settings.mac}.intensity", settings.intensityPercent)
            ?.putBoolean("${settings.mac}.fx.bass.on", settings.fxBassEnabled)
            ?.putInt("${settings.mac}.fx.bass.level", settings.fxBassLevel)
            ?.putBoolean(
                "${settings.mac}.fx.virtualizer.on",
                settings.fxVirtualizerEnabled,
            )
            ?.putInt(
                "${settings.mac}.fx.virtualizer.level",
                settings.fxVirtualizerLevel,
            )
            ?.putBoolean(
                "${settings.mac}.fx.loudness.on",
                settings.fxLoudnessEnabled,
            )
            ?.putInt(
                "${settings.mac}.fx.loudness.level",
                settings.fxLoudnessLevel,
            )
            ?.putBoolean(
                "${settings.mac}.fx.dynamics.on",
                settings.fxDynamicsEnabled,
            )
            ?.putInt(
                "${settings.mac}.fx.dynamics.level",
                settings.fxDynamicsLevel,
            )
            ?.putBoolean(
                "${settings.mac}.fx.reverb.on",
                settings.fxReverbEnabled,
            )
            ?.putInt(
                "${settings.mac}.fx.reverb.level",
                settings.fxReverbLevel,
            )
            ?.apply()
    }
}
