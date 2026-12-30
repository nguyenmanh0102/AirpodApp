/*
    Pods - chất lượng kết nối âm thanh (codec A2DP).

    AirPods chỉ nhận AAC hoặc SBC qua Bluetooth; không có LDAC,
    aptX hay lossless. Việc duy nhất làm được thật là bảo đảm máy
    đàm phán AAC thay vì rơi xuống SBC. Đọc codec và đặt ưu tiên
    codec là API ẩn của Android: app thử đọc trực tiếp (đã có cơ
    chế mở hidden API), nếu ColorOS chặn thì nhờ module Pods trong
    tiến trình Bluetooth đọc/đặt hộ qua broadcast, và cuối cùng đọc
    qua root/Shizuku bằng dumpsys (CodecPrivilegedReader) để kiểm
    tra được ngay cả khi không dùng module. Đặt ưu tiên AAC vẫn cần
    module. Không ép bitrate hay tần số lấy mẫu vượt khả năng đàm
    phán của tai nghe.
*/

package com.vmtt.podsfake.utils
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.vmtt.podsfake.privileged.PrivilegedPermissionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object AudioCodecQuality {
    const val TAG = "PodsAudioQuality"

    const val ACTION_QUERY_CODEC = "com.vmtt.podsfake.QUERY_CODEC"
    const val ACTION_SET_AAC_PRIORITY = "com.vmtt.podsfake.SET_AAC_PRIORITY"
    const val ACTION_CODEC_RESULT = "com.vmtt.podsfake.CODEC_RESULT"

    const val EXTRA_MAC = "mac"
    const val EXTRA_OPERATION = "operation"
    const val EXTRA_READABLE = "readable"
    const val EXTRA_CODEC_TYPE = "codec_type"
    const val EXTRA_SAMPLE_RATE = "sample_rate"
    const val EXTRA_BITS = "bits"
    const val EXTRA_CHANNEL = "channel"
    const val EXTRA_SUCCESS = "success"
    const val EXTRA_MESSAGE = "message"

    const val OP_QUERY = "query"
    const val OP_SET_AAC = "set_aac"

    // BluetoothCodecConfig.SOURCE_CODEC_TYPE_*
    const val CODEC_SBC = 0
    const val CODEC_AAC = 1

    // BluetoothCodecConfig.CODEC_PRIORITY_*
    private const val PRIORITY_DEFAULT = 1000
    private const val PRIORITY_HIGHEST = 1000000

    private val BLUETOOTH_PACKAGES = listOf(
        "com.android.bluetooth",
        "com.google.android.bluetooth"
    )

    data class CodecInfo(
        val readable: Boolean,
        val codecType: Int = -1,
        val sampleRateFlag: Int = 0,
        val bitsFlag: Int = 0,
        val channelFlag: Int = 0,
        /** Nguồn đọc thành công: trực tiếp/module Vector/root/Shizuku. */
        val source: String? = null,
        /** Khi không đọc được: từng đường đã thử và lý do. */
        val failureDetail: String? = null
    ) {
        val codecName: String
            get() = when (codecType) {
                CODEC_SBC -> "SBC"
                CODEC_AAC -> "AAC"
                2 -> "aptX"
                3 -> "aptX HD"
                4 -> "LDAC"
                5 -> "LC3"
                6 -> "Opus"
                else -> tr(R.string.ui_988a61b595)
            }

        val isAac: Boolean get() = readable && codecType == CODEC_AAC
        val isSbc: Boolean get() = readable && codecType == CODEC_SBC

        // BluetoothCodecConfig.SAMPLE_RATE_* là cờ bit.
        val sampleRateLabel: String?
            get() = when (sampleRateFlag) {
                0x1 -> "44,1 kHz"
                0x1 shl 1 -> "48 kHz"
                0x1 shl 2 -> "88,2 kHz"
                0x1 shl 3 -> "96 kHz"
                0x1 shl 4 -> "176,4 kHz"
                0x1 shl 5 -> "192 kHz"
                else -> null
            }

        // BluetoothCodecConfig.BITS_PER_SAMPLE_* là cờ bit.
        val bitsLabel: String?
            get() = when (bitsFlag) {
                0x1 -> "16-bit"
                0x1 shl 1 -> "24-bit"
                0x1 shl 2 -> "32-bit"
                else -> null
            }

        // BluetoothCodecConfig.CHANNEL_MODE_*
        val channelLabel: String?
            get() = when (channelFlag) {
                0x1 -> "Mono"
                0x1 shl 1 -> "Stereo"
                else -> null
            }
    }

    data class SetAacResult(
        val success: Boolean,
        val codec: CodecInfo,
        val message: String
    )

    // -----------------------------------------------------------------
    // Phía app: đọc trực tiếp, nhờ module khi bị chặn, đặt ưu tiên AAC
    // -----------------------------------------------------------------

    /** Đọc codec ngay trong tiến trình app qua API ẩn; null nếu bị chặn. */
    suspend fun readCodecDirect(context: Context, mac: String?): CodecInfo? =
        withTimeoutOrNull(3000) {
            suspendCancellableCoroutine { cont ->
                withA2dpProxy(context) { a2dp ->
                    val info = a2dp?.let { readCodecFromProxy(it, mac) }
                    if (cont.isActive) cont.resume(info)
                }
            }
        }

    /** Nhờ module trong tiến trình Bluetooth đọc codec hộ. */
    suspend fun queryCodecViaModule(context: Context, mac: String?): CodecInfo? =
        queryCodecViaModuleDetail(context, mac).first

    /** Như trên, kèm lý do khi module không trả codec đọc được. */
    private suspend fun queryCodecViaModuleDetail(
        context: Context,
        mac: String?
    ): Pair<CodecInfo?, String> {
        if (!moduleActive()) return null to ""
        val intent = awaitResult(context, OP_QUERY, mac, timeoutMs = 3000)
            ?: return null to
                tr(R.string.ui_6281fc52cb)
        val codec = codecFromIntent(intent)
            ?: return null to tr(R.string.ui_e9bb2d9f67)
        return codec.copy(source = "module Vector") to "module Vector"
    }

    /**
     * Đọc codec theo thứ tự: trực tiếp, module Vector, rồi
     * root/Shizuku qua dumpsys (không cần module). Nguồn thành công
     * được ghi trong [CodecInfo.source]; không đường nào đọc được
     * thì [CodecInfo.failureDetail] liệt kê từng đường và lý do.
     */
    suspend fun readCodec(context: Context, mac: String?): CodecInfo {
        readCodecDirect(context, mac)?.let {
            if (it.readable) return it.copy(source = tr(R.string.ui_08bc7b7042))
        }
        val (viaModule, moduleReason) = queryCodecViaModuleDetail(context, mac)
        if (viaModule?.readable == true) return viaModule
        val (viaPrivileged, privilegedReason) =
            CodecPrivilegedReader.read(context, mac)
        if (viaPrivileged?.readable == true) return viaPrivileged
        return CodecInfo(
            readable = false,
            failureDetail = if (moduleActive()) {
                tr(R.string.ui_b634f16672, moduleReason, privilegedReason)
            } else {
                privilegedReason
            }
        )
    }

    /**
     * Cố gắng đặt ưu tiên AAC theo thứ tự, kể cả khi máy không root:
     * 1) trực tiếp qua API ẩn trong tiến trình app (ColorOS thường
     * chặn vì thiếu quyền đặc quyền Bluetooth, nhưng vẫn thử thật);
     * 2) module Vector trong tiến trình Bluetooth;
     * 3) dịch vụ đặc quyền Shizuku (ADB không root thường vẫn bị
     * chặn ghi, Shizuku root có cơ hội được chấp nhận).
     * Chỉ báo thành công khi đọc lại codec và thấy AAC thật; lệnh
     * được chấp nhận mà codec chưa đổi thì báo rõ chưa xác nhận.
     * Mọi đường đã thử kèm lý do đều nằm trong thông điệp kết quả.
     */
    suspend fun requestAacPriority(context: Context, mac: String?): SetAacResult {
        val attempts = mutableListOf<String>()

        suspend fun confirmAfterAccept(
            pathLabel: String,
            acceptMessage: String
        ): SetAacResult? {
            delay(1800)
            val confirmed = readCodec(context, mac)
            return if (confirmed.isAac) {
                SetAacResult(
                    success = true,
                    codec = confirmed,
                    message = tr(R.string.ui_ca36714558, pathLabel, confirmed.source ?: tr(R.string.ui_24c964272a))
                )
            } else {
                attempts += tr(R.string.ui_a4fbaba262, pathLabel, acceptMessage) +
                    (if (confirmed.readable) {
                        tr(R.string.ui_dd40d7d338, confirmed.codecName)
                    } else {
                        tr(R.string.ui_afaa65a1bf)
                    })
                null
            }
        }

        // 1) Trực tiếp, không root/module.
        val (directOk, directMessage) = trySetAacDirect(context, mac)
        Log.i(TAG, "set AAC direct ok=$directOk: $directMessage")
        PodsDiagnostics.log("Codec", "Set AAC direct ok=$directOk")
        if (directOk) {
            confirmAfterAccept(tr(R.string.ui_7b7e440cbd), directMessage)
                ?.let { return it }
        } else {
            attempts += tr(R.string.ui_531f482162, directMessage)
        }

        if (moduleActive()) {
            // 2) Module Vector trong tiến trình Bluetooth.
            val intent = awaitResult(context, OP_SET_AAC, mac, timeoutMs = 7000)
            if (intent == null) {
                attempts += tr(R.string.ui_f078a83fc0)
            } else {
                val moduleOk = intent.getBooleanExtra(EXTRA_SUCCESS, false)
                val moduleMessage = intent.getStringExtra(EXTRA_MESSAGE).orEmpty()
                val moduleCodec = codecFromIntent(intent)
                Log.i(TAG, "set AAC via module ok=$moduleOk: $moduleMessage")
            PodsDiagnostics.log("Codec", "Set AAC via module ok=$moduleOk")
                if (moduleOk && moduleCodec?.isAac == true) {
                    return SetAacResult(
                        success = true,
                        codec = moduleCodec.copy(source = "module Vector"),
                        message = tr(R.string.ui_fc7f894b21)
                    )
                }
                if (moduleOk) {
                    confirmAfterAccept("module Vector", moduleMessage)
                        ?.let { return it }
                } else {
                    attempts += "Module Vector: ${moduleMessage.ifBlank { tr(R.string.ui_3394c745e7) }}"
                }
            }
        }

        // 3) Shizuku (ADB không root hoặc root).
        val (shizukuOk, shizukuMessage) =
            PrivilegedPermissionManager.setAacPriorityViaShizuku(context, mac)
        Log.i(TAG, "set AAC via Shizuku ok=$shizukuOk: $shizukuMessage")
        PodsDiagnostics.log("Codec", "Set AAC via Shizuku ok=$shizukuOk")
        if (shizukuOk) {
            confirmAfterAccept("Shizuku", shizukuMessage)?.let { return it }
        } else {
            attempts += "Shizuku: $shizukuMessage"
        }

        val lastCodec = readCodec(context, mac)
        return SetAacResult(
            success = false,
            codec = lastCodec,
            message = tr(R.string.ui_17eec2c999) +
                attempts.joinToString(" · ") +
                tr(R.string.ui_8fcaa3505d)
        )
    }

    /** Module chỉ có trên máy root; không có thì không thử, không nhắc. */
    private fun moduleActive(): Boolean =
        XposedState.isAvailable && XposedState.bluetoothScopeEnabled

    /** Thử ghi ưu tiên AAC ngay trong tiến trình app qua API ẩn. */
    private suspend fun trySetAacDirect(
        context: Context,
        mac: String?
    ): Pair<Boolean, String> =
        withTimeoutOrNull(3000) {
            suspendCancellableCoroutine { cont ->
                withA2dpProxy(context) { a2dp ->
                    val result = a2dp?.let { setAacPriority(it, mac) }
                        ?: (false to
                            tr(R.string.ui_884549dad2))
                    if (cont.isActive) cont.resume(result)
                }
            }
        } ?: (false to tr(R.string.ui_469d5e3f76))

    private suspend fun awaitResult(
        context: Context,
        operation: String,
        mac: String?,
        timeoutMs: Long
    ): Intent? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { cont ->
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    if (intent.action != ACTION_CODEC_RESULT) return
                    if (intent.getStringExtra(EXTRA_OPERATION) != operation) return
                    try {
                        context.unregisterReceiver(this)
                    } catch (_: Throwable) {
                    }
                    if (cont.isActive) cont.resume(intent)
                }
            }
            try {
                context.registerReceiver(
                    receiver,
                    IntentFilter(ACTION_CODEC_RESULT),
                    Context.RECEIVER_EXPORTED
                )
            } catch (t: Throwable) {
                Log.w(TAG, "register codec result receiver failed", t)
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            cont.invokeOnCancellation {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Throwable) {
                }
            }
            val action = if (operation == OP_SET_AAC) {
                ACTION_SET_AAC_PRIORITY
            } else {
                ACTION_QUERY_CODEC
            }
            for (pkg in BLUETOOTH_PACKAGES) {
                try {
                    context.sendBroadcast(
                        Intent(action).setPackage(pkg).apply {
                            if (mac != null) putExtra(EXTRA_MAC, mac)
                        }
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "send $action to $pkg failed", t)
                }
            }
            Log.i(TAG, "sent $action (mac=${mac ?: "any"})")
        }
    }

    private fun codecFromIntent(intent: Intent): CodecInfo? {
        if (!intent.getBooleanExtra(EXTRA_READABLE, false)) return null
        return CodecInfo(
            readable = true,
            codecType = intent.getIntExtra(EXTRA_CODEC_TYPE, -1),
            sampleRateFlag = intent.getIntExtra(EXTRA_SAMPLE_RATE, 0),
            bitsFlag = intent.getIntExtra(EXTRA_BITS, 0),
            channelFlag = intent.getIntExtra(EXTRA_CHANNEL, 0)
        )
    }

    // -----------------------------------------------------------------
    // Dùng chung: proxy A2DP, đọc trạng thái, đặt ưu tiên codec
    // -----------------------------------------------------------------

    @SuppressLint("MissingPermission")
    fun withA2dpProxy(context: Context, block: (BluetoothA2dp?) -> Unit) {
        try {
            val manager = context.getSystemService(BluetoothManager::class.java)
            val adapter: BluetoothAdapter? = manager?.adapter
            if (adapter == null || !adapter.isEnabled) {
                block(null)
                return
            }
            var delivered = false
            fun deliver(a2dp: BluetoothA2dp?) {
                if (delivered) return
                delivered = true
                block(a2dp)
            }
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    try {
                        deliver(proxy as? BluetoothA2dp)
                    } finally {
                        try {
                            adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                        } catch (_: Throwable) {
                        }
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    deliver(null)
                }
            }
            if (!adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP)) {
                deliver(null)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "A2DP proxy unavailable", t)
            block(null)
        }
    }

    @SuppressLint("MissingPermission")
    fun pickDevice(a2dp: BluetoothA2dp, mac: String?): BluetoothDevice? {
        val connected = try {
            a2dp.connectedDevices
        } catch (t: Throwable) {
            Log.w(TAG, "connectedDevices failed", t)
            emptyList()
        }
        if (mac != null) {
            connected.firstOrNull { it.address.equals(mac, ignoreCase = true) }
                ?.let { return it }
        }
        return connected.firstOrNull()
    }

    /** Đọc BluetoothCodecStatus qua reflection; null nếu bị chặn. */
    fun readCodecFromProxy(a2dp: BluetoothA2dp, mac: String?): CodecInfo? {
        val device = pickDevice(a2dp, mac) ?: return null
        return try {
            val status = a2dp.javaClass
                .getMethod("getCodecStatus", BluetoothDevice::class.java)
                .invoke(a2dp, device) ?: return null
            val config = status.javaClass.getMethod("getCodecConfig").invoke(status)
                ?: return null
            fun intGetter(name: String): Int =
                (config.javaClass.getMethod(name).invoke(config) as? Number)?.toInt() ?: 0
            CodecInfo(
                readable = true,
                codecType = intGetter("getCodecType"),
                sampleRateFlag = intGetter("getSampleRate"),
                bitsFlag = intGetter("getBitsPerSample"),
                channelFlag = intGetter("getChannelMode")
            ).also {
                Log.i(
                    TAG,
                    "codec read: ${it.codecName} rate=${it.sampleRateFlag} " +
                        "bits=${it.bitsFlag} channel=${it.channelFlag}"
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "getCodecStatus blocked/unavailable: ${t.cause?.message ?: t.message}")
            null
        }
    }

    /**
     * Đặt AAC ưu tiên cao nhất, SBC dự phòng cho thiết bị.
     * Tần số lấy mẫu/độ sâu bit/kênh để NONE (0) để hai bên tự đàm
     * phán trong khả năng của tai nghe — không ép vượt trần AirPods.
     * Chỉ gọi được hiệu quả trong tiến trình Bluetooth (quyền hệ thống).
     */
    @SuppressLint("MissingPermission")
    fun setAacPriority(a2dp: BluetoothA2dp, mac: String?): Pair<Boolean, String> {
        val device = pickDevice(a2dp, mac)
            ?: return false to tr(R.string.ui_7728b39309)
        return try {
            val configClass = Class.forName("android.bluetooth.BluetoothCodecConfig")
            val constructor = configClass.getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType
            )
            fun config(codecType: Int, priority: Int): Any = constructor.newInstance(
                codecType, priority, 0, 0, 0, 0L, 0L, 0L, 0L
            )
            val preferences = listOf(
                config(CODEC_AAC, PRIORITY_HIGHEST),
                config(CODEC_SBC, PRIORITY_DEFAULT)
            )
            a2dp.javaClass
                .getMethod(
                    "setCodecConfigPreference",
                    BluetoothDevice::class.java,
                    List::class.java
                )
                .invoke(a2dp, device, preferences)
            Log.i(TAG, "AAC priority set for ${device.address}")
            true to tr(R.string.ui_625beb2f21)
        } catch (t: Throwable) {
            Log.w(TAG, "setCodecConfigPreference failed", t)
            false to tr(R.string.ui_4c0a631c3a, t.cause?.javaClass?.simpleName ?: t.javaClass.simpleName, t.cause?.message ?: t.message)
        }
    }

    /** Gửi kết quả từ tiến trình Bluetooth về app Pods. */
    fun sendResult(
        context: Context,
        operation: String,
        codec: CodecInfo?,
        success: Boolean,
        message: String
    ) {
        try {
            context.sendBroadcast(
                Intent(ACTION_CODEC_RESULT).setPackage("com.vmtt.podsfake").apply {
                    putExtra(EXTRA_OPERATION, operation)
                    putExtra(EXTRA_READABLE, codec?.readable == true)
                    if (codec != null) {
                        putExtra(EXTRA_CODEC_TYPE, codec.codecType)
                        putExtra(EXTRA_SAMPLE_RATE, codec.sampleRateFlag)
                        putExtra(EXTRA_BITS, codec.bitsFlag)
                        putExtra(EXTRA_CHANNEL, codec.channelFlag)
                    }
                    putExtra(EXTRA_SUCCESS, success)
                    putExtra(EXTRA_MESSAGE, message)
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "send codec result failed", t)
        }
    }

    fun postDelayed(delayMs: Long, block: () -> Unit) {
        Handler(Looper.getMainLooper()).postDelayed(block, delayMs)
    }
}
