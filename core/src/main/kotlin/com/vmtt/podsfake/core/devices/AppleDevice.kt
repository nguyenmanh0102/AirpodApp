package com.vmtt.podsfake.core.devices

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.bluetooth.aacp.AACPManager
import com.vmtt.podsfake.core.bluetooth.aacp.rtbuddy.proto.SensorServiceType
import com.vmtt.podsfake.core.bluetooth.aacp.types.AppleEvent
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
import com.vmtt.podsfake.core.bluetooth.att.ATTManager
import com.vmtt.podsfake.core.data.StemAction
import com.vmtt.podsfake.core.data.StemPressBud
import com.vmtt.podsfake.core.data.StemPressType
import com.vmtt.podsfake.core.data.apple.BuddyState
import com.vmtt.podsfake.core.data.audio.MicrophoneFrame
import com.vmtt.podsfake.core.data.audio.MicrophoneState
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.core.data.recording.RecordingState
import com.vmtt.podsfake.core.utils.GestureDetector
import com.vmtt.podsfake.core.utils.HeadTracking
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val TAG = "AppleDevice"
private const val ASSIST_TAG = "PodsAssistant"
/** App gán khi dịch vụ Trợ năng đang chạy (được phép mở activity từ nền). */
object AssistantLauncher {
    @Volatile
    var fromAccessibility: (() -> Boolean)? = null
}

private const val ACTION_LAUNCH_ASSISTANT = "com.vmtt.podsfake.LAUNCH_ASSISTANT"

@SuppressLint("MissingPermission")
class AppleDevice(
    override val context: Context,
    override val bluetoothAdapter: BluetoothAdapter,
    override val bluetoothDevice: BluetoothDevice,
    currentState: ConnectionState
) : Device<AppleState, AppleSettings, AppleMetadata> {
    override val macAddress = MacAddress(bluetoothDevice.address)
    override val capabilities: DeviceCapabilities = DeviceCapabilities.APPLE
    private val _state = MutableStateFlow(AppleState())
    override val state = _state.asStateFlow()

    private val _settings = MutableStateFlow(AppleSettings())
    override val settings = _settings.asStateFlow()

    private val _metadata = MutableStateFlow(AppleMetadata())
    override val metadata = _metadata.asStateFlow()

    private val _connectionState = MutableStateFlow(currentState)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<AppleEvent>(extraBufferCapacity = 64)
    val events = _events.asSharedFlow()

    private val _microphoneFrames = MutableSharedFlow<MicrophoneFrame>(
        extraBufferCapacity = 64
    )
    val microphoneFrames = _microphoneFrames.asSharedFlow()

    private val _connectionNumber = MutableStateFlow(0)
    override val connectionNumber = _connectionNumber.asStateFlow()

    fun loadInitialState(state: AppleState, settings: AppleSettings, metadata: AppleMetadata) {
        _state.value = state
        _settings.value = settings
        _metadata.value = metadata
        // Settings may be loaded after connect() already sent a stem config
        // based on defaults; resend so the buds match the saved actions.
        Log.i(
            ASSIST_TAG,
            "loadInitialState: left=${settings.leftLongPressAction} " +
                "right=${settings.rightLongPressAction} connection=${_connectionState.value}"
        )
        if (_connectionState.value == ConnectionState.CONNECTED) {
            sendStemConfig("loadInitialState")
            scheduleStemConfigResends("loadInitialState")
        }
    }

    // exists because audio processing is done by Service and other parts use Device as source of truth for microphone state and I didn't want to make whole updateState public
    fun updateMicrophoneState(
        transform: (MicrophoneState) -> MicrophoneState
    ) {
        _state.update {
            it.copy(
                microphoneState = transform(it.microphoneState)
            )
        }
    }

    // should use applestate.state which gives the actual state from proximity instead of creating our own ConnectionSTate.AVAILABLE... well
    internal fun updateConnectionState(
        connectionState: ConnectionState
    ) = _connectionState.update { connectionState }

    internal inline fun updateState(
        transform: (AppleState) -> AppleState
    ) {
        _state.update { current ->
            val next = transform(current)
            // Danh sách gói gỡ lỗi chỉ giữ 100 gói gần nhất: trước đây
            // nó phình vô hạn theo phiên, mỗi gói mới lại sao chép cả
            // danh sách và kích hoạt mọi collector, làm app chậm dần.
            if (next.aacpPackets.size > 100) {
                next.copy(aacpPackets = next.aacpPackets.takeLast(100))
            } else next
        }
    }

    /** AACP socket đã đóng ngoài ý muốn: phản ánh ngay lên giao diện. */
    internal fun onAacpSocketClosed() {
        if (_connectionState.value == ConnectionState.CONNECTED) {
            _state.update { it.copy(lastDisconnected = System.currentTimeMillis()) }
            _connectionState.update { ConnectionState.DISCONNECTED }
        }
    }

    internal inline fun updateMetadata(
        transform: (AppleMetadata) -> AppleMetadata
    ) {
        _metadata.update(transform)
    }

    fun updateSettings(
        transform: (AppleSettings) -> AppleSettings
    ) {
        _settings.update(transform)
    }

    internal suspend fun emitEvent(event: AppleEvent) {
        _events.emit(event)
    }

    internal fun emitMicrophoneFrame(frame: MicrophoneFrame) {
        if (!_microphoneFrames.tryEmit(frame)) Log.w("AppleDevice", "mic frame buffer full, dropped ts=${frame.timestamp}")
    }

    private val connectGeneration = AtomicInteger(0)

    // Hàng đợi một luồng cho thao tác kết nối/ngắt: giữ đúng thứ tự
    // bấm của người dùng, lệnh ngắt không đóng nhầm socket của lượt
    // kết nối ngay sau đó và ngược lại.
    private val connectionDispatcher =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    val aacp = AACPManager(this)
    val att = ATTManager(this)


    // ik, probably wrong place. TODO
    private val gestureDetector by lazy {
        GestureDetector()
    }

    init {
        updateMetadata {
            it.copy(
                name = bluetoothDevice.alias ?: bluetoothDevice.name ?: "Unknown"
            )
        }

        CoroutineScope(Dispatchers.IO).launch {
            events.collect { event ->
                if (event is AppleEvent.StemPress) {
                    val action = if (event.bud == StemPressBud.LEFT) {
                        _settings.value.leftLongPressAction
                    } else {
                        _settings.value.rightLongPressAction
                    }
                    Log.i(
                        ASSIST_TAG,
                        "stem press received: bud=${event.bud} type=${event.pressType} " +
                            "configuredAction=$action left=${_settings.value.leftLongPressAction} " +
                            "right=${_settings.value.rightLongPressAction}"
                    )
                    if (event.pressType == StemPressType.LONG_PRESS &&
                        action == StemAction.DIGITAL_ASSISTANT
                    ) {
                        launchDigitalAssistant()
                    }
                }
            }
        }

        if (currentState == ConnectionState.AVAILABLE) {
            connect()
        }
    }

    override fun connect(): Boolean {
        // Avoid duplicate AACP sessions when several triggers (BLE nearby,
        // ACL connected, lid open, media) fire at nearly the same time.
        if (_connectionState.value == ConnectionState.CONNECTED ||
            _connectionState.value == ConnectionState.CONNECTING
        ) return true
        // Báo "Đang kết nối" ngay lập tức rồi mới mở socket ở luồng IO:
        // socket.connect() chặn tới khi tai nghe trả lời (có thể vài
        // giây), trước đây nó chạy ngay trên luồng gọi (luồng chính khi
        // mở app/nhận broadcast) làm giao diện đơ và trạng thái không
        // kịp hiện.
        _connectionState.update { ConnectionState.CONNECTING }
        val generation = connectGeneration.incrementAndGet()

        CoroutineScope(connectionDispatcher).launch {
            val success = aacp.connect()
            if (generation != connectGeneration.get()) {
                // Đã có lệnh ngắt/kết nối mới hơn chen vào; không ghi đè
                // trạng thái của lượt mới.
                Log.i(TAG, "connect result ignored (superseded): success=$success")
                return@launch
            }
            // Hiện "Đã kết nối" ngay khi socket mở, không chờ đọc ATT.
            _connectionState.update {
                if (success) ConnectionState.CONNECTED else ConnectionState.DISCONNECTED
            }
            if (success) {
                _connectionNumber.update { it + 1 }
                sendStemConfig("connect-immediate")
                scheduleStemConfigResends("connect")
                // Đọc ba đặc tính ATT song song thay vì tuần tự.
                val loud = async(Dispatchers.IO) { readATTCharacteristic(ATTHandle.LOUD_SOUND_REDUCTION) }
                val transparency = async(Dispatchers.IO) { readATTCharacteristic(ATTHandle.TRANSPARENCY) }
                val hearingAid = async(Dispatchers.IO) { readATTCharacteristic(ATTHandle.HEARING_AID) }
                _state.update {
                    it.copy(
                        loudSoundReductionEnabled = loud.await()?.getOrNull(0)?.toInt() == 1,
                        transparencyData = transparency.await() ?: byteArrayOf(),
                        hearingAidData = hearingAid.await() ?: byteArrayOf()
                    )
                }
            }
        }
        return true
    }

    override fun disconnect() {
        // Phản hồi giao diện tức thì: đánh dấu đã ngắt ngay, đóng socket
        // và ngắt Bluetooth ở luồng IO phía sau. Trước đây đóng socket
        // đồng bộ trên luồng gọi nên bấm ngắt kết nối thấy chậm.
        connectGeneration.incrementAndGet()
        _state.update {
            it.copy(
                lastDisconnected = System.currentTimeMillis()
            )
        }
        _connectionState.update {
            ConnectionState.DISCONNECTED
        }

        CoroutineScope(connectionDispatcher).launch {
            aacp.disconnect()

            if (Build.VERSION.SDK_INT >= 37) {
                try {
                    // BluetoothDevice.disconnect() is API 37; call it
                    // reflectively so the project compiles against SDK 36.
                    bluetoothDevice.javaClass.getMethod("disconnect")
                        .invoke(bluetoothDevice)
                } catch (e: Exception) {
                    Log.e(TAG, "couldn't disconnect bluetooth device", e)
                }
            }
        }
    }

    fun setControlCommand(identifier: ControlCommandIdentifier, value: ByteArray): Boolean = aacp.sendControlCommand(identifier.value, value)
    fun setControlCommand(identifier: ControlCommandIdentifier, value: Byte): Boolean = aacp.sendControlCommand(identifier.value, value)
    fun setControlCommand(identifier: ControlCommandIdentifier, value: Int): Boolean = aacp.sendControlCommand(identifier.value, value)
    fun setControlCommand(identifier: ControlCommandIdentifier, value: Boolean): Boolean = aacp.sendControlCommand(identifier.value, value)

    suspend fun writeATTCharacteristic(handle: ATTHandle, value: ByteArray): Boolean {
        val success = att.writeCharacteristic(handle, value)
        if (success) {
            when (handle) {
                ATTHandle.LOUD_SOUND_REDUCTION -> _state.update { it.copy(loudSoundReductionEnabled = value.getOrNull(0)?.toInt() == 1) }
                ATTHandle.TRANSPARENCY -> _state.update { it.copy(transparencyData = value) }
                ATTHandle.HEARING_AID -> _state.update { it.copy(hearingAidData = value) }
            }
        }
        return success
    }

    // can't use att notifications; keeping ATT connected causes airpods to disconnect every few seconds for some reason
    // we will poll the characteristic every 1 seconds instead.
    fun observeATTCharacteristic(handle: ATTHandle): Job = CoroutineScope(Dispatchers.IO).launch {
        while (true) {
            val value = readATTCharacteristic(handle)
            if (value != null) {
                when (handle) {
                    ATTHandle.LOUD_SOUND_REDUCTION -> _state.update { it.copy(loudSoundReductionEnabled = value.getOrNull(0)?.toInt() == 1) }
                    ATTHandle.TRANSPARENCY -> _state.update { it.copy(transparencyData = value) }
                    ATTHandle.HEARING_AID -> _state.update { it.copy(hearingAidData = value) }
                }
            }
            delay(1000.milliseconds)
        }
    }

    suspend fun readATTCharacteristic(handle: ATTHandle): ByteArray? = att.readCharacteristic(handle)

    fun requestMicrophoneStream() = aacp.requestMicrophoneStream()
    fun endMicrophoneStream() {
        aacp.endMicrophoneStream()
        reconnectA2dp()
    }

    fun startRecording(recording: Recording) {
        requestMicrophoneStream()
        updateState {
            it.copy(
                recordingState = RecordingState(
                    isRecording = true,
                    recording = recording
                )
            )
        }
    }
    fun stopRecording() {
        endMicrophoneStream()
        updateState {
            it.copy(
                recordingState = RecordingState(
                    isRecording = false,
                    recording = null
                ),
                microphoneState = MicrophoneState(),
            )
        }
    }

    fun toggleListeningMode(modeBit: Int) {
        val currentByte = state.value.controlStates[ControlCommandIdentifier.LISTENING_MODE_CONFIGS]?.get(0)?.toInt() ?: 0
        val newValue = if ((currentByte and modeBit) != 0) {
            val temp = currentByte and modeBit.inv()
            if (countEnabledModes(temp) >= 2) temp else currentByte
        } else {
            currentByte or modeBit
        }
        setControlCommand(ControlCommandIdentifier.LISTENING_MODE_CONFIGS, newValue)
    }

    /**
     * Resend the stem config after the AACP init sequence has had time to
     * run (init packets go out immediately and again ~3s after connect).
     * A config sent before service-4 connect / notification request can be
     * silently ignored by the buds, leaving long-press handled natively
     * (listening-mode cycling) and no STEM_PRESS event ever reaching us.
     */
    private fun scheduleStemConfigResends(reason: String) {
        CoroutineScope(Dispatchers.IO).launch {
            for (waitMs in listOf(1_000L, 3_500L)) {
                delay(waitMs.milliseconds)
                if (_connectionState.value == ConnectionState.CONNECTED) {
                    sendStemConfig("$reason+${waitMs}ms")
                } else {
                    Log.i(
                        ASSIST_TAG,
                        "stem config resend skipped ($reason+${waitMs}ms): " +
                            "connection=${_connectionState.value}"
                    )
                }
            }
        }
    }

    private fun launchDigitalAssistant() {
        // Nhấn giữ trợ lý hoạt động cả máy không root. Thứ tự đường
        // hợp lệ: quyền hiển thị nổi mở trực tiếp; root bổ sung bằng
        // su (không phụ thuộc SystemUI); thông báo toàn màn hình đưa
        // activity trung gian lên tiền cảnh; PendingIntent; cuối cùng
        // broadcast hook SystemUI nếu module đã nạp.
        CoroutineScope(Dispatchers.IO).launch {
            val handlers = listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)
                .mapNotNull { action ->
                    val component = runCatching {
                        context.packageManager.resolveActivity(Intent(action), 0)
                            ?.activityInfo?.let { "${it.packageName}/${it.name}" }
                    }.getOrNull()
                    Log.i(ASSIST_TAG, "handler for $action: $component")
                    component?.takeIf { it.matches(Regex("[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+")) }
                        ?.let { action to it }
                }
            val overlay = Settings.canDrawOverlays(context)
            Log.i(ASSIST_TAG, "launchDigitalAssistant overlay=$overlay sdk=${Build.VERSION.SDK_INT}")
            // Đường không cần root: hệ thống cho phép dịch vụ Trợ năng mở activity.
            if (AssistantLauncher.fromAccessibility?.invoke() == true) return@launch
            if (launchAssistantViaRoot(handlers)) return@launch
            // startActivity bị chặn ngầm không ném lỗi, nên chỉ là đường dự phòng.
            if (overlay && launchAssistantDirect()) return@launch
            val screenOn = context.getSystemService(android.os.PowerManager::class.java)
                ?.isInteractive == true
            // Màn hình đang sáng thì thông báo toàn màn hình chỉ hiện dạng nổi.
            if (!screenOn && launchAssistantViaFullScreenIntent()) return@launch
            if (launchAssistantViaPendingIntent()) return@launch
            runCatching {
                context.sendBroadcast(
                    Intent(ACTION_LAUNCH_ASSISTANT).setPackage("com.android.systemui")
                )
                Log.i(ASSIST_TAG, "sent LAUNCH_ASSISTANT broadcast to SystemUI hook as last resort")
            }.onFailure {
                Log.w(ASSIST_TAG, "all assistant launch paths failed", it)
            }
        }
    }

    private fun assistantTrampolineIntent(): Intent = Intent().apply {
        component = ComponentName(
            context.packageName,
            "com.vmtt.podsfake.presentation.activities.AssistantLaunchActivity"
        )
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    private fun launchAssistantDirect(): Boolean {
        for (action in listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)) {
            try {
                context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Log.i(ASSIST_TAG, "assistant direct launch sent via $action (overlay exemption)")
                return true
            } catch (e: Exception) {
                Log.w(ASSIST_TAG, "assistant direct launch failed via $action", e)
            }
        }
        return false
    }

    private fun launchAssistantViaFullScreenIntent(): Boolean {
        return try {
            val manager = context.getSystemService(NotificationManager::class.java)
                ?: return false
            if (Build.VERSION.SDK_INT >= 34 && !manager.canUseFullScreenIntent()) {
                Log.w(ASSIST_TAG, "full-screen intent not granted by system/user")
                return false
            }
            val channelId = "pods_assistant"
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Pods", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Pods"
                    setSound(null, null)
                    enableVibration(false)
                }
            )
            val pendingIntent = PendingIntent.getActivity(
                context, 0x5041, assistantTrampolineIntent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = android.app.Notification.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Pods")
                .setContentText("Pods")
                .setCategory(android.app.Notification.CATEGORY_CALL)
                .setFullScreenIntent(pendingIntent, true)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setTimeoutAfter(5_000)
                .build()
            manager.notify(0x5041, notification)
            Log.i(ASSIST_TAG, "assistant full-screen intent notification posted")
            true
        } catch (e: Exception) {
            Log.w(ASSIST_TAG, "assistant full-screen intent failed", e)
            false
        }
    }

    private fun launchAssistantViaPendingIntent(): Boolean {
        return try {
            val creatorOptions = ActivityOptions.makeBasic().apply {
                runCatching {
                    javaClass.getMethod(
                        "setPendingIntentCreatorBackgroundActivityLaunchAllowed",
                        Boolean::class.javaPrimitiveType
                    ).invoke(this, true)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 0x5042, assistantTrampolineIntent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                creatorOptions.toBundle()
            )
            val senderOptions = ActivityOptions.makeBasic().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setPendingIntentBackgroundActivityLaunchAllowed(true)
                }
            }
            pendingIntent.send(context, 0, null, null, null, null, senderOptions.toBundle())
            Log.i(ASSIST_TAG, "assistant PendingIntent sent")
            true
        } catch (e: Exception) {
            Log.w(ASSIST_TAG, "assistant PendingIntent failed", e)
            false
        }
    }

    private fun launchAssistantViaRoot(handlers: List<Pair<String, String>>): Boolean {
        val suPresent = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sbin/su",
            "/vendor/bin/su", "/odm/bin/su", "/data/adb/magisk/magisk",
            "/data/adb/ksu/bin/ksud", "/data/adb/ap/bin/apd"
        ).any { runCatching { File(it).exists() }.getOrDefault(false) }
        if (!suPresent) {
            Log.w(ASSIST_TAG, "root launch skipped: no su/root manager found")
            return false
        }
        val commands = mutableListOf<String>()
        for ((action, component) in handlers) {
            commands += "am start --user 0 -a $action -n $component"
            commands += "cmd activity start --user 0 -a $action -n $component"
        }
        for (action in listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)) {
            commands += "am start --user 0 -a $action"
        }
        // KEYCODE_VOICE_ASSIST: một số ROM/trợ lý chỉ nghe phím này.
        commands += "input keyevent 219"
        for (command in commands) {
            val result = runRootCommand(command)
            Log.i(
                ASSIST_TAG,
                "root assistant command exit=${result?.first} command=$command " +
                    "output=${result?.second?.take(300)}"
            )
            val output = result?.second.orEmpty()
            val failed = result == null || result.first != 0 ||
                output.contains("Error", ignoreCase = true) ||
                output.contains("Exception", ignoreCase = true) ||
                output.contains("Permission Denial", ignoreCase = true)
            if (!failed) {
                Log.i(ASSIST_TAG, "assistant launched via root: $command")
                return true
            }
        }
        return false
    }

    private fun runRootCommand(command: String): Pair<Int, String>? = runCatching {
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val output = StringBuilder()
        val reader = Thread {
            runCatching {
                process.inputStream.bufferedReader().forEachLine { output.appendLine(it) }
            }
        }.apply { isDaemon = true; start() }
        if (!process.waitFor(8, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return@runCatching -1 to "root command timed out"
        }
        reader.join(500)
        process.exitValue() to output.toString().trim()
    }.onFailure {
        Log.w(ASSIST_TAG, "failed to run su for assistant", it)
    }.getOrNull()

    private fun sendStemConfig(reason: String): Boolean {
        val longPressCustomized =
            _settings.value.leftLongPressAction == StemAction.DIGITAL_ASSISTANT ||
            _settings.value.rightLongPressAction == StemAction.DIGITAL_ASSISTANT
        val value = if (longPressCustomized) 0x08.toByte() else 0x00.toByte()
        // 0x39 = STEM_CONFIG in the stable branch (RAW_GESTURES_CONFIG here):
        // bit 0x08 makes the buds report long presses instead of handling
        // them natively. Same value the stable branch sends.
        val sent = aacp.sendControlCommand(0x39.toByte(), value)
        Log.i(
            ASSIST_TAG,
            "stem config sent ($reason): value=0x${"%02X".format(value)} " +
                "longPressCustomized=$longPressCustomized " +
                "left=${_settings.value.leftLongPressAction} " +
                "right=${_settings.value.rightLongPressAction} " +
                "connection=${_connectionState.value} socketWriteOk=$sent"
        )
        return sent
    }

    fun setLongPressAction(side: String, action: StemAction) {
        _settings.update {
            if (side.lowercase() == "left") it.copy(leftLongPressAction = action) else it.copy(rightLongPressAction = action)
        }
        Log.i(
            ASSIST_TAG,
            "setLongPressAction side=$side action=$action " +
                "connection=${_connectionState.value}"
        )
        sendStemConfig("setLongPressAction")
        scheduleStemConfigResends("setLongPressAction")
    }

    fun renameDevice(newName: String) {
        aacp.sendRename(newName)
        _metadata.update {
            it.copy(name = newName)
        }
    }

    fun startHeadTracking() {
        val sensorServiceType = when (metadata.value.model) {
            AirPodsModel.AIRPODS_5,
            AirPodsModel.AIRPODS_5_WCC -> {
                SensorServiceType.CMA_COMMAND
            }
            else -> {
                if (metadata.value.version3.ifBlank { "8" }.first().digitToInt() >= 8) SensorServiceType.DEVMOTION6 else SensorServiceType.ACTIVITY
            }
        }
        aacp.setSensorServiceReportInterval(
            sensorServiceType = sensorServiceType,
            interval = _settings.value.headTrackingInterval
        )
        _state.update {
            it.copy(
                headTrackingState = BuddyState.WAITING
            )
        }
    }

    fun stopHeadTracking() {
        val sensorServiceType = when (metadata.value.model) {
            AirPodsModel.AIRPODS_5,
            AirPodsModel.AIRPODS_5_WCC -> {
                SensorServiceType.DEVMOTION6
            }
            else -> {
                if (metadata.value.version3.ifBlank { "8" }.first().digitToInt() >= 8) SensorServiceType.DEVMOTION6 else SensorServiceType.ACTIVITY
            }
        }
        aacp.setSensorServiceReportInterval(
            sensorServiceType = sensorServiceType,
            interval = Duration.ZERO
        )
        _state.update {
            it.copy(
                headTrackingState = BuddyState.INACTIVE,
            )
        }
        gestureDetector.stopDetection()
    }

    // TODO: multiple callbacks
    fun detectHeadGestures(callback: (Boolean) -> Unit) {
        if (state.value.headTrackingState != BuddyState.ACTIVE) startHeadTracking()
        val started = gestureDetector.startDetection(HeadTracking.motionReport, callback)
        if (!started) {
            Log.w(TAG, "Failed to start gesture detection, probably because already running.")
        }
    }

    fun setHeadGesturesEnabled(enabled: Boolean) {
        _settings.update {
            it.copy(headGesturesEnabled = enabled)
        }
    }

    fun setHeadTrackingInterval(interval: Duration) {
        _settings.update {
            it.copy(headTrackingInterval = interval)
        }
        startHeadTracking()
    }

    fun setPostureAlertEnabled(enabled: Boolean) {
        _settings.update {
            it.copy(postureAlertEnabled = enabled)
        }
    }

    fun setPostureAlertThreshold(threshold: Int) {
        _settings.update {
            it.copy(postureAlertThreshold = threshold)
        }
    }

    fun setCustomEqEnabled(enabled: Boolean) {
        aacp.setCustomEq(_state.value.customEq.copy(state = if(enabled) 2 else 1))
    }

    fun setCustomEq(low: Int, mid: Int, high: Int) {
        require(low in 0..100)
        require(mid in 0..100)
        require(high in 0..100)
        // Kéo/chọn mức EQ là ý muốn nghe ngay: gửi kèm trạng
        // thái bật (2) trong cùng một gói, không để mức mới nằm
        // chờ tới khi đóng popup hay bật lại thủ công.
        aacp.setCustomEq(
            _state.value.customEq.copy(state = 2, low = low, mid = mid, high = high)
        )
    }

    // AACPManager sets hrmActive true when a valid reading is received
    fun startHr(): Boolean {
        val success = aacp.setSensorServiceReportInterval(
            sensorServiceType = if (metadata.value.version3.ifBlank { "8" }.first().digitToInt() >= 9) SensorServiceType.HEARTRATE_COMMAND else SensorServiceType.HEARTRATE,
            interval = 1.seconds
        )
        if (success) {
            _state.update {
                it.copy(
                    hrmState = BuddyState.WAITING
                )
            }
        }
        return success
    }
    fun stopHr(): Boolean {
        val success = aacp.setSensorServiceReportInterval(
            sensorServiceType = if (metadata.value.version3.ifBlank { "8" }.first().digitToInt() >= 9) SensorServiceType.HEARTRATE_COMMAND else SensorServiceType.HEARTRATE,
            interval = Duration.ZERO
        )
        if (state.value.hrmState != BuddyState.INACTIVE && success) _state.update {
            it.copy(
                hrmState = BuddyState.INACTIVE,
                currentHeartRate = null
            )
        }
        return success
    }

    fun sendRawPacket(data: ByteArray): Boolean = aacp.sendRawPacket(data)

////    private val _cameraAction = MutableStateFlow(
////        sharedPreferences.getString("camera_action", null)
////            ?.let { value -> StemPressType.entries.find { it.name == value } })
////
////    val cameraAction: StateFlow<StemPressType?> = _cameraAction
////
////    fun setCameraAction(action: StemPressType?) {
////        sharedPreferences.edit {
////            if (action == null) remove("camera_action")
////            else putString("camera_action", action.name)
////        }
////        _cameraAction.value = action
////    }

}

private fun countEnabledModes(byteValue: Int): Int {
    var count = 0
    if ((byteValue and 0x01) != 0) count++
    if ((byteValue and 0x02) != 0) count++
    if ((byteValue and 0x04) != 0) count++
    if ((byteValue and 0x08) != 0) count++
    return count
}
