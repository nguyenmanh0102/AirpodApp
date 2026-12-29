package com.vmtt.podsfake.services
import com.vmtt.podsfake.i18n.tr

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.ParcelUuid
import android.os.ext.SdkExtensions
import android.provider.Settings
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.R
import com.vmtt.podsfake.audio.EldDecoder
import com.vmtt.podsfake.audio.GenericEqEngine
import com.vmtt.podsfake.audio.WavWriter
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.aacp.types.MagicKeyType
import com.vmtt.podsfake.core.bluetooth.ble.BLEManager
import com.vmtt.podsfake.core.data.apple.AccessoryState
import com.vmtt.podsfake.core.data.heartrate.HeartRateSample
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.core.devices.AirPodsSpecs
import com.vmtt.podsfake.core.devices.AppleDevice
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.core.devices.AppleState
import com.vmtt.podsfake.core.devices.BatteryComponent
import com.vmtt.podsfake.core.devices.BatteryStatus
import com.vmtt.podsfake.core.devices.ComponentStatus
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.core.devices.Device
import com.vmtt.podsfake.core.devices.GenericDevice
import com.vmtt.podsfake.core.devices.AudioDeviceClassifier
import com.vmtt.podsfake.core.devices.DeviceComponent
import com.vmtt.podsfake.core.devices.DeviceComponentState
import com.vmtt.podsfake.core.devices.format
import com.vmtt.podsfake.core.devices.hasSameState
import com.vmtt.podsfake.core.utils.redactMac
import com.vmtt.podsfake.data.LauncherIconSwitcher
import com.vmtt.podsfake.data.LiveAlertNotifier
import com.vmtt.podsfake.data.app.PodsIntents
import com.vmtt.podsfake.database.app.AppSettingsEntity
import com.vmtt.podsfake.presentation.activities.MainActivity
import com.vmtt.podsfake.presentation.overlays.IslandType
import com.vmtt.podsfake.presentation.overlays.IslandWindow
import com.vmtt.podsfake.presentation.overlays.ProximityCardWindow
import com.vmtt.podsfake.presentation.widgets.BatteryWidget
import com.vmtt.podsfake.utils.MediaController
import com.vmtt.podsfake.utils.calculateLevel
import java.time.ZoneOffset
import kotlin.collections.getOrNull
import kotlin.time.Duration
import kotlin.time.toJavaInstant

private const val TAG = "PodsService"

@SuppressLint("MissingPermission")
class PodsService: Service() {
    inner class LocalBinder : Binder() {
        fun getService(): PodsService = this@PodsService
    }

    private val binder = LocalBinder()

    private val _devices = MutableStateFlow<Map<MacAddress, Device<*, *, *>>>(emptyMap())
    val devices = _devices.asStateFlow()

    private val serviceCoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val irkMap = mutableMapOf<MacAddress, ByteArray>()
    val encKeyMap = mutableMapOf<MacAddress, ByteArray>()

    private val eldDecoder = EldDecoder()

    private val wavWriters = mutableMapOf<Recording, WavWriter>()

    private val appleRepository by lazy {
        (application as PodsApplication).appleRepository
    }

    private val appDataRepository by lazy {
        (application as PodsApplication).appDataRepository
    }

    private val widgetConfigRepository by lazy {
        (application as PodsApplication).widgetConfigRepository
    }

    private val heartRateRepository by lazy {
        (application as PodsApplication).heartRateRepository
    }


    private val bleManager by lazy {
        BLEManager(
            context = this,
            scope = serviceCoroutineScope,

            scanMode = ScanSettings.SCAN_MODE_LOW_LATENCY,
            reportDelay = 0L,

            getDevices = { devices.value },

            irkMap = irkMap,
            encKeyMap = encKeyMap
        )
    }

    @Suppress("unused")
    private val recordingRepository by lazy {
        (application as PodsApplication).recordingRepository
    }

    private val healthConnectClient by lazy {
        (application as PodsApplication).healthConnectClient
    }

    private val islandWindow: IslandWindow by lazy {
        (application as PodsApplication).islandWindow
    }

    private val proximityCardWindow: ProximityCardWindow by lazy {
        (application as PodsApplication).proximityCardWindow
    }

    // Thẻ chưa kết nối: người dùng đóng thì chờ 60 giây hoặc
    // đóng-mở lại hộp mới hiện lại, tránh hiện lặp gây khó chịu.
    private val proximityDismissedUntil = mutableMapOf<String, Long>()

    // Mỗi phiên kết nối chỉ bật đảo nổi + thẻ kết nối một lần;
    // thẻ tự ẩn sau 3 giây, đảo tự ẩn sau 5 giây, và không hiện
    // lại cho tới lần kết
    // nối tiếp theo. Tách hai cờ vì đảo cần trạng thái tai nghe
    // đến sau thẻ một nhịp vẫn hiện được.
    private val connectedIslandShownKeys = mutableSetOf<String>()
    private val connectedCardShownKeys = mutableSetOf<String>()

    @Suppress("unused")
    private fun observeCameraState() {
        CoroutineScope(Dispatchers.IO).launch {
            PodsAccessibilityService.isCameraOpen.collect { isCamera ->
                if (isCamera) {
                    Log.d(TAG, "Camera is open")
                } else {
                    Log.d(TAG, "Camera is closed")
                }
            }
        }
    }

    private var isCallRinging = false

    private val telephonyCallback = object: TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            if (state == TelephonyManager.CALL_STATE_RINGING) {
                isCallRinging = true
                attemptConnect("phone")
                _devices.value.values.firstOrNull { device ->
                    device is AppleDevice &&
                    device.connectionState.value == ConnectionState.CONNECTED &&
                    device.state.value.componentState.any { it.status == ComponentStatus.IN_EAR }
                }?.let { device ->
                    (device as AppleDevice).detectHeadGestures { accept ->
                        if (!isCallRinging) return@detectHeadGestures

                        try {
                            val telecomManager = getSystemService(TelecomManager::class.java)

                            @Suppress("DEPRECATION")
                            if (accept) {
                                telecomManager?.acceptRingingCall(
                                    VideoProfile.STATE_AUDIO_ONLY
                                )
                                Toast.makeText(
                                    this@PodsService,
                                    getString(R.string.call_accepted),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    this@PodsService,
                                    getString(R.string.call_rejected),
                                    Toast.LENGTH_SHORT
                                ).show()
                                telecomManager?.endCall()
                            }

                            isCallRinging = false
                            device.stopHeadTracking()

                        } catch (e: Exception) {
                            Log.e(TAG, "Error accepting call", e)
                        }
                    }
                }
            } else {
                if (isCallRinging) {
                    _devices.value.values.firstOrNull { device ->
                        device is AppleDevice &&
                        device.connectionState.value == ConnectionState.CONNECTED &&
                        device.state.value.componentState.any { it.status == ComponentStatus.IN_EAR }
                    }?.let { device ->
                        (device as AppleDevice).stopHeadTracking()
                    }
                }
            }
        }
    }

    private fun attemptConnect(trigger: String) {
        val candidates = bleManager.getCandidateDevicesForProxConnect()
        if (candidates.isEmpty()) {
            Log.d(TAG, "No valid BLE candidates found for $trigger takeover")
            return
        }

        for ((device, accessoryState) in candidates) {
            val settings = device.settings.value

            val shouldConnect = when (trigger) {
                "phone" -> when (accessoryState) {
                    AccessoryState.Disconnected -> settings.connectOnPhoneWhenAccessoryDisconnected
                    AccessoryState.Idle -> settings.connectOnPhoneWhenAccessoryIdle
                    AccessoryState.Music -> settings.connectOnPhoneWhenAccessoryMusic
                    else -> false
                }
                "media" -> when (accessoryState) {
                    AccessoryState.Disconnected -> settings.connectOnMediaWhenAccessoryDisconnected
                    AccessoryState.Idle -> settings.connectOnMediaWhenAccessoryIdle
                    AccessoryState.Music -> settings.connectOnMediaWhenAccessoryMusic
                    else -> false
                } else -> false
            }

            if (shouldConnect) {
                Log.i(
                    TAG,
                    "Connecting to ${device.macAddress.toRedactedString()} (state state: $accessoryState) for $trigger"
                )
                device.connect()
                break
            }
        }
    }

    // Receives listening-mode commands from the Pods volume-panel module
    // running inside SystemUI. The receiver must be exported because the
    // sender is another process; it only switches the listening mode of the
    // currently connected AirPods, nothing else.
    private val listeningModeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != PodsIntents.ACTION_SET_LISTENING_MODE) return
            // Mode bytes match NoiseControlMode ordinal + 1 used across the app:
            // OFF=1, NOISE_CANCELLATION=2, TRANSPARENCY=3, ADAPTIVE=4.
            val modeByte = when (intent.getStringExtra(PodsIntents.Extras.MODE)?.lowercase()) {
                "off" -> 1
                "anc" -> 2
                "transparency" -> 3
                "adaptive" -> 4
                else -> {
                    Log.w(TAG, "Unknown listening mode extra, ignoring")
                    return
                }
            }
            val device = devices.value.values.firstOrNull {
                it is AppleDevice && it.connectionState.value == ConnectionState.CONNECTED
            } as? AppleDevice
            if (device == null) {
                Log.w(TAG, "SET_LISTENING_MODE: no connected Apple device")
                return
            }
            Log.i(TAG, "SET_LISTENING_MODE: mode=$modeByte")
            CoroutineScope(Dispatchers.IO).launch {
                device.setControlCommand(ControlCommandIdentifier.LISTENING_MODE, modeByte)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        observeAppSettings()

        registerReceiver(
            listeningModeReceiver,
            IntentFilter(PodsIntents.ACTION_SET_LISTENING_MODE),
            RECEIVER_EXPORTED
        )

        registerBluetoothReceivers()

        loadDevices()

        bleManager.start()

        MediaController.initialize(
            audioManager = getSystemService(AudioManager::class.java),
            sharedPreferences = getSharedPreferences("settings", MODE_PRIVATE),
            localMac = null, // TODO: smart routing. MAC_ADDRESS message gives host mac?,
            musicPlayed = {
                attemptConnect("media")
            }
        )

        if (
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        ) {
            val telephonyManager = getSystemService(TelephonyManager::class.java)

            telephonyManager.registerTelephonyCallback(
                mainExecutor,
                telephonyCallback
            )
        }

        startForegroundNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                PodsIntents.ACTION_CONNECT -> {
                    val macAddress = intent.getStringExtra(PodsIntents.Extras.MAC_ADDRESS)?.let { MacAddress(it) }
                    val device = devices.value[macAddress]
                    device?.connect()
                }
                PodsIntents.ACTION_SET_ANC_MODE -> {
                    val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
                    val macAddress = intent.getStringExtra(PodsIntents.Extras.MAC_ADDRESS)?.let { MacAddress(it) }

                    val ancMode = intent.getIntExtra(PodsIntents.Extras.ANC_MODE, -1)
                    val device =
                        widgetConfigRepository.widgetConfigs.value.find { it.appWidgetId == appWidgetId }
                            ?.let { config ->
                                devices.value[config.macAddress]
                            } ?: devices.value[macAddress]
                        ?: devices.value.values.firstOrNull { it.connectionState.value == ConnectionState.CONNECTED }

                    if (device != null && ancMode != -1) {
                        Log.i(
                            TAG,
                            "Setting ANC mode to $ancMode for device ${device.macAddress.toRedactedString()}"
                        )
                        when (device) {
                            is AppleDevice -> device.setControlCommand(
                                ControlCommandIdentifier.LISTENING_MODE,
                                ancMode
                            )
                            is GenericDevice -> Log.w(
                                TAG,
                                "Listening mode control is not available for generic headphones"
                            )
                        }
                    } else {
                        Log.w(TAG, "No connected Apple device found or invalid ANC mode: $ancMode")
                    }
                }
            }
        }

        return super.onStartCommand(intent, flags, startId)
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(listeningModeReceiver)
        } catch (e: Exception) {
            Log.w(TAG, "listeningModeReceiver already unregistered", e)
        }
        unregisterBluetoothReceivers()
        _devices.value.values.filterIsInstance<GenericDevice>()
            .forEach { it.close() }
        bleManager.stop()
        serviceCoroutineScope.cancel("Service stopped")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun onDeviceConnected(bluetoothDevice: BluetoothDevice) {
        if (devices.value[MacAddress(bluetoothDevice.address)]?.connectionState?.value == ConnectionState.CONNECTED) {
            Log.d(TAG, "Device already connected: ${bluetoothDevice.address}")
            return
        }

        val existing = devices.value[MacAddress(bluetoothDevice.address)]
        // Tai nghe từng bị nhận tạm thành generic (UUID chưa tải xong)
        // mà nay lộ UUID AACP thì nâng cấp sang đường Apple, không giữ
        // hai bản cho cùng một máy.
        if (existing is GenericDevice && AudioDeviceClassifier.hasAacp(bluetoothDevice)) {
            existing.close()
            _devices.update { it - existing.macAddress }
        }
        val device = devices.value[MacAddress(bluetoothDevice.address)] ?: createDevice(bluetoothDevice)

        if (device == null) {
            Log.d(TAG, "Unsupported device connected: ${bluetoothDevice.address}")
            return
        }

        when (device) {
            is AppleDevice -> CoroutineScope(Dispatchers.IO).launch {
                Log.i(TAG, "Loading device ${device.macAddress.toRedactedString()} from db")

                appleRepository.load(device.macAddress)?.let { entity ->
                    val cache = entity.cache
                    Log.i(
                        TAG,
                        "Loaded cached state for device ${device.macAddress.toRedactedString()}: $cache"
                    )
                    val settings = entity.settings
                    Log.i(
                        TAG,
                        "Loaded settings for device ${device.macAddress.toRedactedString()}: $settings"
                    )
                    val metadata = entity.metadata
                    Log.i(
                        TAG,
                        "Loaded metadata for device ${device.macAddress.toRedactedString()}: $metadata"
                    )

                    device.loadInitialState(
                        state = AppleState().copy(
                            capabilities = cache.capabilities,
                            magicKeys = cache.magicKeys,
                            controlStates = cache.controlStates,
                        ),
                        settings = settings,
                        metadata = metadata
                    )

                    if (device.settings.value.hrmAlertEnabled) {
                        device.startHr()
                    }
                }
            }
            is GenericDevice -> {
                // Thiết bị hãng khác không có dữ liệu Apple trong DB để nạp.
            }
        }

        device.connect()

        Log.i(
            TAG,
            "Device connected: ${device.macAddress.toRedactedString()} (${device.javaClass.simpleName})"
        )
        com.vmtt.podsfake.utils.PodsDiagnostics.log(
            "Connection",
            "Device connected (${device.javaClass.simpleName})"
        )

        _devices.update { it + (device.macAddress to device) }
    }

    private fun onDeviceDisconnected(mac: MacAddress) {
        Log.i(TAG, "Device disconnected")
        com.vmtt.podsfake.utils.PodsDiagnostics.log("Connection", "Device disconnected")
        val device = devices.value[mac]?: return
        device.disconnect()
        updateDeviceNotification(device = device)
    }

    private fun loadDevices() {
        val bluetoothAdapter = getSystemService(BluetoothManager::class.java).adapter
        val bondedDevices = bluetoothAdapter.bondedDevices

        bondedDevices.forEach { bluetoothDevice ->
            val device = createDevice(bluetoothDevice)
            if (device != null) {
                val notificationManager = getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    "device_${device.macAddress}",
                    "Device ${device.metadata.value.name}",
                    NotificationManager.IMPORTANCE_LOW
                )
                notificationManager.createNotificationChannel(channel)

                _devices.update { it + (device.macAddress to device) }
            }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent) {
            val bluetoothDevice = intent.getParcelableExtra(
                "android.bluetooth.device.extra.DEVICE",
                BluetoothDevice::class.java
            )
            val action = intent.action

            if (action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state == BluetoothAdapter.STATE_ON) {
                    // Bluetooth just turned on: restart the low-latency BLE
                    // scan and reconnect bonded AirPods right away instead
                    // of waiting for the next proximity advertisement.
                    Log.i(TAG, "Bluetooth turned on, restarting scan and reconnecting")
                    bleManager.start()
                    devices.value.values.forEach { it.connect() }
                }
                return
            }

            if (bluetoothDevice != null) {
                when (action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        // Known AirPods connect immediately; SDP uuid fetch
                        // only for devices we have never seen.
                        if (devices.value.containsKey(MacAddress(bluetoothDevice.address)) ||
                            bluetoothDevice.uuids != null
                        ) {
                            onDeviceConnected(bluetoothDevice)
                        } else {
                            bluetoothDevice.fetchUuidsWithSdp()
                        }
                    }

                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> onDeviceDisconnected(
                        MacAddress(
                            bluetoothDevice.address
                        )
                    )

                    BluetoothDevice.ACTION_UUID -> onDeviceConnected(bluetoothDevice)

                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val bondState = intent.getIntExtra(
                            BluetoothDevice.EXTRA_BOND_STATE,
                            BluetoothDevice.BOND_NONE
                        )
                        if (bondState == BluetoothDevice.BOND_BONDED &&
                            !devices.value.containsKey(MacAddress(bluetoothDevice.address))
                        ) {
                            // Vừa ghép đôi xong: nhận diện ngay để tai
                            // nghe hiện trong Pods, chưa cần khởi động
                            // lại service. Chưa kết nối thì chỉ tạo bản
                            // ghi thiết bị, không ép kết nối âm thanh.
                            if (bluetoothDevice.uuids != null) {
                                createDevice(bluetoothDevice)?.let { created ->
                                    _devices.update { it + (created.macAddress to created) }
                                }
                            } else {
                                bluetoothDevice.fetchUuidsWithSdp()
                            }
                        } else if (bondState == BluetoothDevice.BOND_NONE) {
                            val removed = devices.value[MacAddress(bluetoothDevice.address)]
                            if (removed is GenericDevice) {
                                removed.close()
                                _devices.update { it - removed.macAddress }
                            }
                        }
                    }
                }
            }
        }
    }

    fun registerBluetoothReceivers() {
        val intentFilter = IntentFilter().apply {
            addAction("android.bluetooth.device.action.ACL_CONNECTED")
            addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
            addAction("android.bluetooth.device.action.UUID")
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }

        registerReceiver(bluetoothReceiver, intentFilter, RECEIVER_EXPORTED)
    }

    fun unregisterBluetoothReceivers() {
        unregisterReceiver(bluetoothReceiver)
    }

    private fun createDevice(
        bluetoothDevice: BluetoothDevice
    ): Device<*, *, *>? {

        val aacpUuid = ParcelUuid.fromString("74ec2172-0bad-4d01-8f77-997b2be0722a")

        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        val bluetoothAdapter = bluetoothManager.adapter

        val isConnectedMethod = BluetoothDevice::class.java.getMethod("isConnected")
        isConnectedMethod.isAccessible = true

        // Phân loại tai nghe/loa/thanh loa hãng khác từ lớp thiết bị,
        // dịch vụ SDP và tên máy; điện thoại/máy tính/đồng hồ bị loại.
        val genericKind = AudioDeviceClassifier.classify(bluetoothDevice)

        val device = when {
            bluetoothDevice.uuids?.contains(aacpUuid) == true -> {
                Log.i(TAG, "Apple device detected: ${bluetoothDevice.address.redactMac()}")
                AppleDevice(
                    context = this,
                    bluetoothAdapter = bluetoothAdapter,
                    bluetoothDevice = bluetoothDevice,
                    currentState = if (isConnectedMethod.invoke(bluetoothDevice) as Boolean) ConnectionState.AVAILABLE else ConnectionState.DISCONNECTED
                )
            }

            genericKind != null -> {
                Log.i(
                    TAG,
                    "Generic ${genericKind.label} detected: " +
                        bluetoothDevice.address.redactMac()
                )
                GenericDevice(
                    context = this,
                    bluetoothAdapter = bluetoothAdapter,
                    bluetoothDevice = bluetoothDevice,
                    kind = genericKind,
                    currentState = if (isConnectedMethod.invoke(bluetoothDevice) as Boolean) ConnectionState.CONNECTED else ConnectionState.DISCONNECTED
                )
            }

            else -> null
        }

        when (device) {
            is AppleDevice -> CoroutineScope(Dispatchers.IO).launch {
                Log.i(TAG, "Loading device ${device.macAddress.toRedactedString()} from db")

                appleRepository.load(device.macAddress)?.let { entity ->
                    val cache = entity.cache

                    // load irk at the earliest so we can start parsing
                    val irk = entity.cache.magicKeys[MagicKeyType.IRK]
                    if (irk != null) {
                        irkMap[device.macAddress] = irk
                        bleManager.updateIrkMap(irkMap)
                        Log.d(TAG, "Loaded IRK for device ${device.macAddress.toRedactedString()}")
                    }

                    val encKey = entity.cache.magicKeys[MagicKeyType.ENC_KEY]
                    if (encKey != null) {
                        encKeyMap[device.macAddress] = encKey
                        bleManager.updateEncKeyMap(encKeyMap)
                        Log.d(TAG, "Loaded ENC_KEY for device ${device.macAddress.toRedactedString()}")
                    }

                    Log.i(
                        TAG,
                        "Loaded cached state for device ${device.macAddress.toRedactedString()}: $cache"
                    )
                    val settings = entity.settings
                    Log.i(
                        TAG,
                        "Loaded settings for device ${device.macAddress.toRedactedString()}: $settings"
                    )
                    val metadata = entity.metadata
                    Log.i(
                        TAG,
                        "Loaded metadata for device ${device.macAddress.toRedactedString()}: $metadata"
                    )

                    device.loadInitialState(
                        state = AppleState().copy(
                            capabilities = cache.capabilities,
                            magicKeys = cache.magicKeys,
                            controlStates = cache.controlStates,
                        ),
                        settings = settings,
                        metadata = metadata
                    )
                }

                observeAppleState(device)
                observeAppleSettings(device)
                observeAppleMetadata(device)
                observeAppleMicrophoneFrames(device)
            }
            is GenericDevice -> {
                // Trạng thái thiết bị hãng khác được GenericDevice tự cập nhật
                // từ profile Bluetooth; không có luồng Apple để quan sát.
            }
            null -> {
                // Thiết bị Bluetooth không phải thiết bị âm thanh được hỗ trợ;
                // không tạo luồng quan sát hay trạng thái nào cho nó.
            }
        }

        if (device != null) observeConnectionState(device)

        return device
    }

    fun observeConnectionState(device: Device<*, *, *>) {
        serviceCoroutineScope.launch {
            var previousConnectionState = ConnectionState.DISCONNECTED
            device.connectionState.collect { state ->
                // Nhiều thiết bị cùng lúc: biểu tượng sáng khi còn bất
                // kỳ tai nghe nào kết nối, một máy ngắt không tắt oan.
                LauncherIconSwitcher.setConnected(
                    this@PodsService,
                    state == ConnectionState.CONNECTED ||
                        _devices.value.values.any {
                            it !== device &&
                                it.connectionState.value == ConnectionState.CONNECTED
                        }
                )
                if (proximityCardWindow.isVisible) proximityCardWindow.updateConnectionState(state == ConnectionState.CONNECTED)
                if (device is AppleDevice) updateProximityCard(device, device.state.value)

                if (previousConnectionState == ConnectionState.DISCONNECTED && state == ConnectionState.AVAILABLE) {
                    when (device) {
                        is AppleDevice -> {
                            val settings = device.settings.value
                            val state = device.state.value
                            if (
                                settings.alwaysConnectWhenAccessoryDisconnected &&
                                System.currentTimeMillis() - state.lastDisconnected > 1_000
                            ) {
                                Log.i(TAG, "device ${device.macAddress.toRedactedString()} is nearby and disconnected, connecting")
                                device.connect()
                            }
                        }
                        is GenericDevice -> {
                            // Không có tín hiệu "ở gần" kiểu hộp AirPods;
                            // kết nối lại do hệ thống Bluetooth quản lý.
                        }
                    }
                }

                if (previousConnectionState != ConnectionState.CONNECTED && state == ConnectionState.CONNECTED) {
                    when (device) {
                        is AppleDevice -> {
                            // Khôi phục trình lọc âm phía điện thoại đã
                            // lưu riêng cho AirPods này khi kết nối lại.
                            GenericEqEngine.onDeviceConnected(
                                this@PodsService,
                                GenericEqEngine.airPodsKey(
                                    device.macAddress.value,
                                ),
                            )
                            val battery = device.state.value.battery
                            fun level(component: BatteryComponent): Int? =
                                battery.find { it.component == component }?.level?.takeIf { it > 0 }
                            val parts = listOfNotNull(
                                level(BatteryComponent.LEFT)?.let { tr(R.string.ui_babd666f0f, it) },
                                level(BatteryComponent.RIGHT)?.let { tr(R.string.ui_3ce3ea915a, it) },
                                level(BatteryComponent.CASE)?.let { tr(R.string.ui_7cd9ee5067, it) }
                            )
                            LiveAlertNotifier.showConnected(
                                context = this@PodsService,
                                deviceName = device.metadata.value.name,
                                batteryText = parts.joinToString(" · ")
                            )
                            showConnectedOverlays(device)
                        }
                        is GenericDevice -> {
                            // Khôi phục EQ phía điện thoại đã lưu riêng
                            // cho thiết bị này khi kết nối lại.
                            GenericEqEngine.onDeviceConnected(
                                    this@PodsService,
                                    device.macAddress.value,
                                )
                            val level = device.state.value.batteryLevel
                            LiveAlertNotifier.showConnected(
                                context = this@PodsService,
                                deviceName = device.metadata.value.name,
                                batteryText = level?.let { "Pin $it%" } ?: ""
                            )
                        }
                    }
                }

                if (previousConnectionState == ConnectionState.CONNECTED &&
                    state != ConnectionState.CONNECTED
                ) {
                    // Chưa kết nối thì không có đảo nổi, chỉ thẻ kết
                    // nối ở gần. Xoá cờ phiên để lần kết nối sau
                    // bật lại đảo (5 giây) + thẻ (3 giây) rồi tự ẩn.
                    connectedIslandShownKeys.remove(device.macAddress.value)
                    connectedCardShownKeys.remove(device.macAddress.value)
                    islandWindow.close()
                }

                if (previousConnectionState == ConnectionState.CONNECTED &&
                    state == ConnectionState.DISCONNECTED
                ) {
                    when (device) {
                        is AppleDevice -> GenericEqEngine.onDeviceDisconnected(
                            GenericEqEngine.airPodsKey(
                                device.macAddress.value,
                            ),
                        )
                        is GenericDevice -> GenericEqEngine
                            .onDeviceDisconnected(device.macAddress.value)
                    }
                }

                previousConnectionState = state
            }
        }
    }

    /**
     * Thiết bị đã kết nối: mặc định bật thẻ kết nối và đảo nổi,
     * thẻ tự ẩn sau 3 giây, đảo tự ẩn sau 5 giây, mỗi phiên kết
     * nối chỉ một lần.
     * Công tắc thủ công trong Cài đặt → Cửa sổ nổi vẫn được tôn
     * trọng. Thẻ hiện trước, đảo hiện sau để đảo nằm trên nền mờ
     * của thẻ thay vì bị thẻ che mất.
     */
    private fun showConnectedOverlays(device: AppleDevice) {
        if (device.connectionState.value != ConnectionState.CONNECTED) return
        val key = device.macAddress.value
        val deviceSettings = device.settings.value
        if (!Settings.canDrawOverlays(this)) return

        if (deviceSettings.showBottomSheetPopup &&
            key !in connectedCardShownKeys
        ) {
            connectedCardShownKeys += key
            Log.i(TAG, "showing connected card, auto-hide in 3s")
            proximityCardWindow.show(
                name = device.metadata.value.name,
                batteries = device.state.value.battery,
                spec = AirPodsSpecs.getSpec(device.metadata.value.model),
                onConnect = {},
                // Người dùng đóng tay thẻ đã kết nối không kích
                // hoạt chống hiện lặp của thẻ chưa kết nối.
                onDismissed = {},
                airPodsConnected = true,
                autoCloseAfterMs = 3_000L
            )
        }

        if (deviceSettings.showIslandPopup &&
            key !in connectedIslandShownKeys &&
            device.state.value.componentState.isNotEmpty()
        ) {
            connectedIslandShownKeys += key
            Log.i(TAG, "showing connected island, auto-hide in 5s")
            showIsland(device = device, type = IslandType.CONNECTED)
        }
    }

    private fun updateProximityCard(device: AppleDevice, state: AppleState) {
        val key = device.macAddress.value
        val deviceSettings = device.settings.value
        val proximitySettings = appDataRepository.settings.value.proximityCardSettings
        if (device.connectionState.value == ConnectionState.CONNECTED) {
            // Đã kết nối: thẻ tự ẩn 3 giây, đảo tự ẩn 5 giây
            // (thử lại ở đây
            // nếu trạng thái tai nghe đến sau lúc kết nối), đồng
            // thời cập nhật pin cho thẻ đang hiện.
            showConnectedOverlays(device)
            if (proximityCardWindow.isVisible) {
                proximityCardWindow.updateBatteries(state.battery)
                proximityCardWindow.updateConnectionState(true)
            }
            return
        }
        if (!state.caseLidOpen) {
            proximityDismissedUntil.remove(key)
        }
        val leftInCase = state.componentState.any {
            it.component == DeviceComponent.LEFT &&
                it.status == ComponentStatus.IN_CASE
        } || state.battery.any {
            it.component == BatteryComponent.LEFT &&
                (it.status == BatteryStatus.CHARGING ||
                    it.status == BatteryStatus.OPTIMIZED_CHARGING)
        }
        val rightInCase = state.componentState.any {
            it.component == DeviceComponent.RIGHT &&
                it.status == ComponentStatus.IN_CASE
        } || state.battery.any {
            it.component == BatteryComponent.RIGHT &&
                (it.status == BatteryStatus.CHARGING ||
                    it.status == BatteryStatus.OPTIMIZED_CHARGING)
        }
        // Chưa kết nối ở gần: chỉ thẻ kết nối, không đảo nổi.
        val eligible = deviceSettings.showBottomSheetPopup &&
            Settings.canDrawOverlays(this) &&
            state.caseLidOpen &&
            (!proximitySettings.requireBothBudsInCase ||
                (leftInCase && rightInCase))
        if (!eligible) {
            if (proximityCardWindow.isVisible) proximityCardWindow.close()
            return
        }
        if (System.currentTimeMillis() <
            (proximityDismissedUntil[key] ?: 0L)
        ) return
        if (proximityCardWindow.isVisible) {
            // Làm mới callback/chế độ: thẻ có thể vừa chuyển từ
            // đã kết nối xuống chưa kết nối, lúc đó phải bỏ hẹn
            // giờ 3 giây và gắn lại chống hiện lặp khi đóng tay.
            proximityCardWindow.show(
                name = device.metadata.value.name,
                batteries = state.battery,
                spec = AirPodsSpecs.getSpec(device.metadata.value.model),
                onConnect = {
                    Log.i(TAG, "proximity card connect tapped")
                    device.connect()
                },
                onDismissed = {
                    proximityDismissedUntil[key] =
                        System.currentTimeMillis() + 60_000L
                },
                airPodsConnected = false,
                autoCloseAfterMs = null
            )
            return
        }
        Log.i(TAG, "showing proximity card for nearby AirPods, stays until user acts")
        proximityCardWindow.show(
            name = device.metadata.value.name,
            batteries = state.battery,
            spec = AirPodsSpecs.getSpec(device.metadata.value.model),
            onConnect = {
                Log.i(TAG, "proximity card connect tapped")
                device.connect()
            },
            onDismissed = {
                proximityDismissedUntil[key] =
                    System.currentTimeMillis() + 60_000L
            },
            airPodsConnected = false,
            // Chưa kết nối: không tự ẩn theo thời gian.
            autoCloseAfterMs = null
        )
    }

    fun observeAppSettings(): Job {
        var oldAppSettings: AppSettingsEntity = appDataRepository.settings.value

        return serviceCoroutineScope.launch {
            appDataRepository.settings.collect { settings ->
                // Cài đặt BLE đã bỏ khỏi giao diện: quét giữ cố định
                // độ trễ thấp/báo ngay như lúc khởi tạo BLEManager,
                // không áp giá trị cũ còn lưu trong cơ sở dữ liệu.

                islandWindow.updateSettings(settings)
                oldAppSettings = settings
            }
        }
    }

    fun observeAppleState(device: AppleDevice) {
        serviceCoroutineScope.launch {
            var previousState = device.state.value

            device.state.collect { state ->
                val deviceSettings = device.settings.value

                if (state.aacpPackets != previousState.aacpPackets) {
                    if (!appDataRepository.state.value.hasConnectedToAACP) {
                        appDataRepository.updateState { it.copy(hasConnectedToAACP = true) }
                    }
                    if (appDataRepository.state.value.firstSuccessfulConnectionTime == null) {
                        appDataRepository.updateState { it.copy(firstSuccessfulConnectionTime = System.currentTimeMillis()) }
                    }
                }

                // Independent checks (not an exclusive when): a single emission
                // often changes several fields at once (e.g. opening the case
                // changes accessory state AND caseLidOpen; wearing a bud changes
                // battery AND componentState). An exclusive when swallowed the
                // lid/ear events, so the proximity card and island never fired.
                run {
                    if (state.state != previousState.state) {
                        if (state.state == AccessoryState.Disconnected) {
                            if (deviceSettings.alwaysConnectWhenAccessoryDisconnected && System.currentTimeMillis() - state.lastDisconnected > 1_000) {
                                Log.d(TAG, "device ${device.macAddress.toRedactedString()} is now disconnected, connecting")
                                device.connect()
                            }
                        }

                        if (MediaController.getMusicActive()) {
                            attemptConnect("media")
                        }
                    }

                    if (state.caseLidOpen != previousState.caseLidOpen &&
                        state.caseLidOpen &&
                        deviceSettings.alwaysConnectWhenAccessoryDisconnected &&
                        device.connectionState.value != ConnectionState.CONNECTED
                    ) {
                        Log.i(TAG, "case lid opened, connecting immediately")
                        device.connect()
                    }
                    // Kiểm tra theo trạng thái mỗi lần BLE cập nhật,
                    // không chỉ cạnh mở hộp: hộp đã mở sẵn khi dịch
                    // vụ khởi động vẫn hiện thẻ, đóng hộp/xa/đã kết
                    // nối thì ẩn ngay.
                    updateProximityCard(device, state)
                    if (state.capabilities != previousState.capabilities) {
                        Log.i(
                            TAG,
                            "capabilities changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(TAG, "capabilities: ${state.capabilities}")

                        if (state.capabilities.isNotEmpty()) {
                            appleRepository.saveCacheFromState(device.macAddress, state)
                        }
                    }

                    if (!state.battery.hasSameState(previousState.battery)) {
                        Log.i(
                            TAG,
                            "battery state changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(TAG, "battery state: ${state.battery.format()}. prev: ${previousState.battery.format()}")

                        Log.d(TAG, "updating widgets")
                        updateWidgets()

                        if (islandWindow.isVisible) {
                            Log.d(TAG, "updating island window")
                            val leftBattery = state.battery.find { it.component == BatteryComponent.LEFT }
                            val rightBattery = state.battery.find { it.component == BatteryComponent.RIGHT }

                            val leftLevel = leftBattery?.level ?: 0
                            val rightLevel = rightBattery?.level ?: 0

                            val displayBatteryLevel = when {
                                leftLevel > 0 && rightLevel > 0 -> minOf(leftLevel, rightLevel)
                                leftLevel > 0 -> leftLevel
                                rightLevel > 0 -> rightLevel
                                else -> 0
                            }

                            islandWindow.updateBattery(displayBatteryLevel)
                            islandWindow.updateBatteries(state.battery)
                        }

                        if (proximityCardWindow.isVisible) proximityCardWindow.updateBatteries(state.battery)

                        updateDeviceNotification(device = device)

                        // TODO:Shizuku
                        /* Log.d(TAG, "updating bluetooth metadata")
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_CASE_BATTERY,
                            state.battery.find { it.component == BatteryComponent.CASE }?.level.toString()
                                .toByteArray()
                        )
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_CASE_CHARGING,
                            (if (state.battery.find { it.component == BatteryComponent.CASE }?.status == BatteryStatus.CHARGING
                                || state.battery.find { it.component == BatteryComponent.CASE }?.status == BatteryStatus.OPTIMIZED_CHARGING
                            ) "1" else "0").toByteArray()
                        )
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_LEFT_BATTERY,
                            state.battery.find { it.component == BatteryComponent.LEFT }?.level.toString()
                                .toByteArray()
                        )
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_LEFT_CHARGING,
                            (if (state.battery.find { it.component == BatteryComponent.LEFT }?.status == BatteryStatus.CHARGING
                                || state.battery.find { it.component == BatteryComponent.LEFT }?.status == BatteryStatus.OPTIMIZED_CHARGING
                            ) "1" else "0").toByteArray()
                        )
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_RIGHT_BATTERY,
                            state.battery.find { it.component == BatteryComponent.RIGHT }?.level.toString()
                                .toByteArray()
                        )
                        shizuku.setMetadata(
                            device.macAddress.value,
                            BluetoothMetadata.METADATA_UNTETHERED_RIGHT_CHARGING,
                            (if (state.battery.find { it.component == BatteryComponent.RIGHT }?.status == BatteryStatus.CHARGING
                                || state.battery.find { it.component == BatteryComponent.RIGHT }?.status == BatteryStatus.OPTIMIZED_CHARGING
                            ) "1" else "0").toByteArray()
                        ) */
                    }

                    if (state.componentState != previousState.componentState) {
                        Log.i(
                            TAG,
                            "component state changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(TAG, "component state: ${state.componentState}")

                        val earDetectionCtrlCmdValue =
                            state.controlStates[ControlCommandIdentifier.EAR_DETECTION_CONFIG]
                                ?: byteArrayOf(0x01.toByte())
                        Log.d(
                            TAG,
                            "ear detection control command value: ${earDetectionCtrlCmdValue.toHexString()}"
                        )
                        val earDetectionEnabled = earDetectionCtrlCmdValue[0] == 0x01.toByte() || deviceSettings.earDetectionEnabled // temporary, cache broken (?)
                        Log.d(TAG, "ear detection enabled: $earDetectionEnabled")
                        if (earDetectionEnabled) {
                            processComponentStateChange(
                                device = device,
                                previousComponentState = previousState.componentState,
                                newComponentState = state.componentState,
                                disconnectWhenNotWearing = deviceSettings.disconnectWhenNotWearing
                            )
                        }

                        Log.d(TAG, "updating notification")
                        updateDeviceNotification(device = device)
                    }

                    if (state.controlStates != previousState.controlStates) {
                        Log.i(
                            TAG,
                            "control states changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(TAG, "control states: ${state.controlStates}")

                        if (state.controlStates.isNotEmpty()) {
                            appleRepository.saveCacheFromState(device.macAddress, state)
                        }

                        val newMode = state.controlStates[ControlCommandIdentifier.LISTENING_MODE]
                            ?.getOrNull(0)?.toInt()
                        val oldMode = previousState.controlStates[ControlCommandIdentifier.LISTENING_MODE]
                            ?.getOrNull(0)?.toInt()
                        if (newMode != null && oldMode != null && newMode != oldMode &&
                            device.connectionState.value == ConnectionState.CONNECTED
                        ) {
                            LiveAlertNotifier.modeName(newMode)?.let { modeName ->
                                LiveAlertNotifier.showListeningMode(
                                    context = this@PodsService,
                                    modeName = modeName
                                )
                            }
                        }

                        Log.d(TAG, "updating notification")
                        updateDeviceNotification(device = device)
                    }

                    if (state.conversationAwarenessState != previousState.conversationAwarenessState) {
                        Log.i(
                            TAG,
                            "conversation awareness state changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(
                            TAG,
                            "conversation awareness state: ${state.conversationAwarenessState}"
                        )

                        when (state.conversationAwarenessState) {
                            1 -> {
                                MediaController.startSpeaking()
                                MediaController.setVolume(
                                    deviceSettings.conversationAwarenessVolume.toInt()
                                )
                            }

                            2 -> {
                                MediaController.setVolume(
                                    deviceSettings.conversationAwarenessReducedVolume.toInt()
                                )
                            }

                            3 -> {
                                MediaController.setVolume(
                                    deviceSettings.conversationAwarenessVolume.toInt()
                                )
                            }

                            6, 7, 8, 9 -> {
                                MediaController.stopSpeaking()
                            }
                        }
                    }

                    if (state.currentHeartRate?.timestamp != previousState.currentHeartRate?.timestamp) {
                        state.currentHeartRate?.let { heartRateSample ->
                            Log.i(
                                TAG,
                                "current heart rate changed from device ${device.macAddress.toRedactedString()}"
                            )
                            Log.d(
                                TAG,
                                "current heart rate: ${heartRateSample.bpm} bpm, timestamp: ${heartRateSample.timestamp.toJavaInstant()}. processing."
                            )

                            processHeartRateSample(
                                heartRateSample = heartRateSample,
                                interval = state.heartRateInterval,
                                alertThreshold = deviceSettings.hrmAlertThreshold
                            )
                        }
                    }

                    if (state.recordingState != previousState.recordingState) {
                        Log.i(
                            TAG,
                            "recording state changed for device ${device.macAddress.toRedactedString()}"
                        )
                        Log.d(TAG, "recording state: ${state.recordingState}")
                        if (previousState.recordingState.isRecording && !state.recordingState.isRecording) {
                            previousState.recordingState.recording?.let { recording ->
                                wavWriters[recording]?.close()
                            }
                        } else if (!previousState.recordingState.isRecording && state.recordingState.isRecording) {
                            state.recordingState.recording?.let { recording ->
                                try {
                                    val wavWriter = WavWriter(recording.file)
                                    wavWriters[recording] = wavWriter
                                } catch (e: Exception) {
                                    Log.e(TAG, "Failed to create WavWriter for recording: ${recording.file}", e)
                                }
                            }
                        } else {
                            Log.w(TAG, "Recording state changed but no action taken. previous: ${previousState.recordingState}, current: ${state.recordingState}")
                        }
                    }
                }
                previousState = state
            }
        }
    }

    fun observeAppleSettings(device: AppleDevice) {
        serviceCoroutineScope.launch {
            var previousSettings = device.settings.value

            device.settings.collect { settings ->
                if (settings != previousSettings) {
                    Log.i(TAG, "settings changed for device ${device.macAddress.toRedactedString()}")
                    Log.d(TAG, "settings: $settings")

                    appleRepository.saveSettings(device.macAddress, settings)
                }
                previousSettings = settings
            }
        }
    }

    fun observeAppleMetadata(device: AppleDevice) {
        serviceCoroutineScope.launch {
            var previousMetadata = device.metadata.value

            device.metadata.collect { metadata ->
                if (metadata != previousMetadata) {
                    Log.i(TAG, "metadata changed for device ${device.macAddress.toRedactedString()}")
                    Log.d(TAG, "metadata: $metadata")

                    appleRepository.saveMetadata(device.macAddress, metadata)

                    setAppleBluetoothMetadata(device)

                    val notificationManager = getSystemService(NotificationManager::class.java)
                    val channel =
                        notificationManager.getNotificationChannel("device_${device.macAddress}")
                    channel?.name = "Device ${metadata.name}"
                    notificationManager.createNotificationChannel(channel)
                }
                previousMetadata = metadata
            }
        }
    }

    fun observeAppleMicrophoneFrames(device: AppleDevice) {
        serviceCoroutineScope.launch {
            device.microphoneFrames.collect { frame ->
                val state = device.state.value

                if (state.recordingState.isRecording) {
                    eldDecoder.decode(
                        accessUnit = frame.accessUnit
                    ) { pcm ->
                        wavWriters[state.recordingState.recording]?.write(pcm)

                        device.updateMicrophoneState {
                            it.copy(
                                isActive = true,
                                packetsReceived = it.packetsReceived + 1,
                                durationMs = it.durationMs + 30,
                                level = calculateLevel(pcm)
                            )
                        }
                    }
                }
            }
        }
    }

    fun showIsland(
        device: Device<*, *, *>,
        type: IslandType = IslandType.CONNECTED,
        reversed: Boolean = false,
        otherDeviceName: String? = null
    ) {
        Log.d(TAG, "Showing island window")

        val state = device.state.value
        val settings = device.settings.value

        when (state) {
            is AppleState -> {
                val device = device as AppleDevice
                val state = device.state.value
                val settings = settings as AppleSettings
                val metadata = device.metadata.value

                if (state.componentState.isEmpty()) {
                    Log.w(TAG, "No component state available, can't show island")
                    return
                }

                if (settings.showIslandPopup) {
                    if (!Settings.canDrawOverlays(this)) {
                        Log.w(TAG, "No permission for SYSTEM_ALERT_WINDOW")
                        return
                    }

                    Log.i(TAG, "Showing island for device ${device.macAddress.toRedactedString()}")

                    val leftBattery = state.battery.find { it.component == BatteryComponent.LEFT }?.level ?: 0
                    val rightBattery = state.battery.find { it.component == BatteryComponent.RIGHT }?.level ?: 0
                    val batteryPercentage = leftBattery.coerceAtMost(rightBattery)

                    islandWindow.show(
                        name = metadata.name,
                        batteryLevel = batteryPercentage,
                        type = type,
                        reversed = reversed,
                        otherDeviceName = otherDeviceName,

                        openApp = {
                            val intent = Intent(
                                this,
                                MainActivity::class.java,
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(intent)
                        },

                        showOffListeningMode = state.controlStates[ControlCommandIdentifier.ALLOW_OFF_OPTION]?.getOrNull(0)?.toInt() == 1,
                        noiseControlModeValue = state.controlStates[ControlCommandIdentifier.LISTENING_MODE]?.getOrNull(0)?.toInt() ?: 3,
                        onNoiseControlModeChanged = {
                            device.setControlCommand(
                                ControlCommandIdentifier.LISTENING_MODE, it
                            )
                        },
                        adaptiveStrength = state.controlStates[ControlCommandIdentifier.AUTO_ANC_STRENGTH]?.getOrNull(0)?.toInt() ?: 50,
                        onAdaptiveStrengthChanged = {
                            device.setControlCommand(
                                ControlCommandIdentifier.AUTO_ANC_STRENGTH, it
                            )
                        },
                        batteries = state.battery
                    )
                }
            }

            else -> {
                Log.d(
                    TAG,
                    "Unsupported device state: ${device.state.value.javaClass.simpleName}, not showing island"
                )
                return
            }
        }
    }

    fun updateDeviceNotification(
        device: Device<*, *, *>
    ) {
        val notificationManager = getSystemService(NotificationManager::class.java)

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationId = device.macAddress.toNotificationId()

        if (device.connectionState.value == ConnectionState.CONNECTED || device.connectionState.value == ConnectionState.AVAILABLE) {
            when (device) {
                is AppleDevice -> {
                    Log.d(
                        TAG,
                        "Updating notification for Apple device ${device.macAddress.toRedactedString()}"
                    )

                    val updatedNotificationBuilder =
                        NotificationCompat.Builder(this, "device_${device.macAddress}")
                            .setSmallIcon(R.drawable.ic_airpods)
                            .setContentTitle(device.metadata.value.name)
                            .setContentText(device.state.value.battery.joinToString(" ") { "${it.component.name[0]}: ${it.level}%" })
                            .setContentIntent(pendingIntent)
                            .setCategory(Notification.CATEGORY_STATUS)
                            .setPriority(NotificationCompat.PRIORITY_LOW)
                            .setOngoing(true)
                    if (device.connectionState.value == ConnectionState.CONNECTED) {
                        if (device.state.value.controlStates[ControlCommandIdentifier.ALLOW_OFF_OPTION]?.getOrNull(0) == 0x01.toByte()) {
                            updatedNotificationBuilder.addAction(
                                R.drawable.ic_noise_cancellation,
                                getString(R.string.off),
                                PendingIntent.getService(
                                    this,
                                    notificationId + 1,
                                    Intent(this, PodsService::class.java).apply {
                                        action = PodsIntents.ACTION_SET_ANC_MODE
                                        putExtra(PodsIntents.Extras.MAC_ADDRESS, device.macAddress.toString())
                                        putExtra(PodsIntents.Extras.ANC_MODE, 1)
                                    },
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                ),
                            )
                        }
                        updatedNotificationBuilder
                            .addAction(
                                R.drawable.ic_transparency, // icon never shows up?? (tested on AOSP ROMs)
                                getString(R.string.transparency),
                                PendingIntent.getService(
                                    this,
                                    notificationId + 3,
                                    Intent(this, PodsService::class.java).apply {
                                        action = PodsIntents.ACTION_SET_ANC_MODE
                                        putExtra(PodsIntents.Extras.MAC_ADDRESS, device.macAddress.toString())
                                        putExtra(PodsIntents.Extras.ANC_MODE, 3)
                                    },
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                ),
                            )
                            .addAction(
                                R.drawable.ic_adaptive,
                                getString(R.string.adaptive),
                                PendingIntent.getService(
                                    this,
                                    notificationId + 4,
                                    Intent(this, PodsService::class.java).apply {
                                        action = PodsIntents.ACTION_SET_ANC_MODE
                                        putExtra(PodsIntents.Extras.MAC_ADDRESS, device.macAddress.toString())
                                        putExtra(PodsIntents.Extras.ANC_MODE, 4)
                                    },
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                ),
                            )
                            .addAction(
                                R.drawable.ic_noise_cancellation,
                                getString(R.string.noise_cancellation),
                                PendingIntent.getService(
                                    this,
                                    notificationId + 2,
                                    Intent(this, PodsService::class.java).apply {
                                        action = PodsIntents.ACTION_SET_ANC_MODE
                                        putExtra(PodsIntents.Extras.MAC_ADDRESS, device.macAddress.toString())
                                        putExtra(PodsIntents.Extras.ANC_MODE, 2)
                                    },
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                ),
                            )
                    } else {
                        updatedNotificationBuilder.addAction(
                            R.drawable.ic_power,
                            getString(R.string.connect),
                            PendingIntent.getService(
                                this,
                                notificationId + 5,
                                Intent(this, PodsService::class.java).apply {
                                    action = PodsIntents.ACTION_CONNECT
                                    putExtra(PodsIntents.Extras.MAC_ADDRESS, device.macAddress.toString())
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                    }

                    val updatedNotification = updatedNotificationBuilder.build()

                    notificationManager.notify(notificationId, updatedNotification)
                }
                is GenericDevice -> {
                    // Thông báo trạng thái chi tiết chỉ dành cho AirPods;
                    // tai nghe hãng khác dùng thông báo dịch vụ chung.
                }
            }

        } else {
            notificationManager.cancel(notificationId)
        }
    }

    fun startForegroundNotification() {
        val disconnectedNotificationChannel = NotificationChannel(
            "foreground_service_status",
            getString(R.string.foreground_service_status),
            NotificationManager.IMPORTANCE_NONE
        )

        val hrmAlertChannel = NotificationChannel(
            "hrm_alert",
            getString(R.string.heart_rate_alert),
            NotificationManager.IMPORTANCE_HIGH
        )

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(disconnectedNotificationChannel)
        notificationManager.createNotificationChannel(hrmAlertChannel)

        val notificationSettingsIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, "foreground_service_status")
        }

        val pendingIntentNotifDisable = PendingIntent.getActivity(
            this,
            0,
            notificationSettingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "foreground_service_status")
            .setSmallIcon(R.drawable.ic_airpods).setContentTitle(getString(R.string.service_running))
            .setContentText(getString(R.string.foreground_notification_description))
            .setContentIntent(pendingIntentNotifDisable).setCategory(Notification.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW).setOngoing(true).build()

        try {
            startForeground(1, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun updateWidgets() {
        // TODO: Room
        val widgetMobileBatteryEnabled = getSharedPreferences(
            "settings",
            MODE_PRIVATE
        ).getBoolean("show_phone_battery_in_widget", false)

        val appWidgetManager = AppWidgetManager.getInstance(this)
        val componentName = ComponentName(this, BatteryWidget::class.java)
        val widgetIds = appWidgetManager.getAppWidgetIds(componentName)

        val remoteViews = RemoteViews(packageName, R.layout.battery_widget).also { it ->
            val openActivityIntent = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            it.setOnClickPendingIntent(R.id.battery_widget, openActivityIntent)

            // TODO: device-specific widgets
            val device =
                devices.value.values.firstOrNull { it is AppleDevice && it.state.value.battery.any { it.level > 0 } } as? AppleDevice

            Log.d(TAG, "picked device: ${device?.macAddress?.toRedactedString()} for widget update")

            val leftBattery =
                device?.state?.value?.battery?.find { it.component == BatteryComponent.LEFT }
            val rightBattery =
                device?.state?.value?.battery?.find { it.component == BatteryComponent.RIGHT }
            val caseBattery =
                device?.state?.value?.battery?.find { it.component == BatteryComponent.CASE }

            it.setTextViewText(R.id.left_battery_widget, leftBattery?.let {
                "${it.level}%"
            } ?: "")
            it.setProgressBar(
                R.id.left_battery_progress, 100, leftBattery?.level ?: 0, false
            )
            it.setViewVisibility(
                R.id.left_charging_icon,
                if (leftBattery?.status == BatteryStatus.CHARGING || leftBattery?.status == BatteryStatus.OPTIMIZED_CHARGING) View.VISIBLE else View.GONE
            )

            it.setTextViewText(R.id.right_battery_widget, rightBattery?.let {
                "${it.level}%"
            } ?: "")
            it.setProgressBar(
                R.id.right_battery_progress, 100, rightBattery?.level ?: 0, false
            )
            it.setViewVisibility(
                R.id.right_charging_icon,
                if (rightBattery?.status == BatteryStatus.CHARGING || rightBattery?.status == BatteryStatus.OPTIMIZED_CHARGING) View.VISIBLE else View.GONE
            )

            it.setTextViewText(R.id.case_battery_widget, caseBattery?.let {
                "${it.level}%"
            } ?: "")
            it.setProgressBar(
                R.id.case_battery_progress, 100, caseBattery?.level ?: 0, false
            )
            it.setViewVisibility(
                R.id.case_charging_icon,
                if (caseBattery?.status == BatteryStatus.CHARGING || caseBattery?.status == BatteryStatus.OPTIMIZED_CHARGING) View.VISIBLE else View.GONE
            )

            it.setViewVisibility(
                R.id.phone_battery_widget_container,
                if (widgetMobileBatteryEnabled) View.VISIBLE else View.GONE
            )
            if (widgetMobileBatteryEnabled) {
                val batteryManager = getSystemService(BatteryManager::class.java)
                val batteryLevel =
                    batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val charging =
                    batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS) == BatteryManager.BATTERY_STATUS_CHARGING
                it.setTextViewText(
                    R.id.phone_battery_widget, "$batteryLevel%"
                )
                it.setViewVisibility(
                    R.id.phone_charging_icon, if (charging) View.VISIBLE else View.GONE
                )
                it.setProgressBar(
                    R.id.phone_battery_progress, 100, batteryLevel, false
                )
            }
        }
        appWidgetManager.updateAppWidget(widgetIds, remoteViews)
    }

    private fun processComponentStateChange(
        device: Device<*, *, *>,
        previousComponentState: Set<DeviceComponentState>,
        newComponentState: Set<DeviceComponentState>,
        disconnectWhenNotWearing: Boolean
    ) {
        val old = earPresenceOf(previousComponentState)
        val new = earPresenceOf(newComponentState)
        if (old == new) return

        Log.d(TAG, "earPresence: $old -> $new")

        // new != NONE because old!=new
        if (old == EarPresence.NONE) {
            showIsland(
                device = device,
                type = IslandType.CONNECTED
            )
            Log.i(TAG, "User put in at least one component, showing island.")
        }

        if (new == EarPresence.NONE && appDataRepository.settings.value.islandSettings.keepCompactVisible) {
            islandWindow.close()
        }

        var justEnabledA2dp = false

        when {
            old == EarPresence.NONE -> {
                Log.d(
                    TAG,
                    "User put in at least one component, enabling audio for device ${device.macAddress.toRedactedString()}"
                )
                device.enableAudio()
                device.connectA2dp()
                justEnabledA2dp = true

                device.waitForA2dpConnection(this) {
                    MediaController.sendPlay()
                    MediaController.iPausedTheMedia = false
                }

                if (MediaController.getMusicActive()) {
                    MediaController.userPlayedTheMedia = true
                }
                if (new == EarPresence.PARTIAL) {
                    MediaController.sendPlay()
                    MediaController.iPausedTheMedia = false
                }
            }

            new == EarPresence.NONE -> {
                MediaController.sendPause(force = true)
                if (disconnectWhenNotWearing) {
                    Log.d(
                        TAG,
                        "Disconnecting audio for device ${device.macAddress.toRedactedString()} because user took out all components and disconnectWhenNotWearing is true"
                    )
                    device.disableAudio()
                    device.disconnectAudio()
                }
            }
        }

        when {
            new == EarPresence.FULL -> {
                Log.d("AirPodsParser", "User put in all components.")
                MediaController.userPlayedTheMedia = false
                if (!justEnabledA2dp) {
                    MediaController.sendPlay()
                    MediaController.iPausedTheMedia = false
                }
            }

            old == EarPresence.FULL -> {
                Log.d("AirPodsParser", "User took one out.")
                MediaController.userPlayedTheMedia = false
                if (new == EarPresence.PARTIAL) {
                    MediaController.sendPause()
                }
            }
        }
    }

    private fun processHeartRateSample(heartRateSample: HeartRateSample, interval: Duration, alertThreshold: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            Log.d(TAG, "inserting to local db")
            heartRateRepository.insert(heartRateSample)
        }

        CoroutineScope(Dispatchers.Default).launch {
            val notificationManager = getSystemService(NotificationManager::class.java)

            if (heartRateSample.bpm > alertThreshold) {
                val notification = NotificationCompat.Builder(this@PodsService, "hrm_alert")
                    .setSmallIcon(R.drawable.ic_pulse_alert)
                    .setContentTitle(getString(R.string.high_heart_rate))
                    .setContentText(
                        getString(
                            R.string.high_heart_rate_notification_text,
                            heartRateSample.bpm
                        )
                    )
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setOngoing(true)
                    .build()

                notificationManager.notify(999, notification)
            } else {
                if (notificationManager.activeNotifications.any { it.id == 999 }) {
                    notificationManager.cancel(999)
                }
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 7) {
                if (checkSelfPermission(HealthPermission.getWritePermission(HeartRateRecord::class)) != PackageManager.PERMISSION_GRANTED) return@launch
                val healthConnectHeartRateSample = HeartRateRecord.Sample(
                    time = heartRateSample.timestamp.toJavaInstant(),
                    beatsPerMinute = heartRateSample.bpm.toLong()
                )

                val zoneOffset =
                    ZoneOffset.systemDefault().rules.getOffset(heartRateSample.timestamp.toJavaInstant())

                val heartRateRecord = HeartRateRecord(
                    startTime = (heartRateSample.timestamp - interval).toJavaInstant(),
                    endTime = heartRateSample.timestamp.toJavaInstant(),
                    startZoneOffset = zoneOffset,
                    endZoneOffset = zoneOffset,
                    samples = listOf(healthConnectHeartRateSample),
                    metadata = androidx.health.connect.client.records.metadata.Metadata.autoRecorded(
                        device = androidx.health.connect.client.records.metadata.Device(type = androidx.health.connect.client.records.metadata.Device.TYPE_HEARABLE)
                    )
                )

                if (healthConnectClient != null) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            healthConnectClient!!.insertRecords(listOf(heartRateRecord))
                        } catch (e: Exception) {
                            Log.e(TAG, "Error inserting heart rate record", e)
                        }
                    }
                } else {
                    Log.w(TAG, "Health Connect client not available")
                }
            } else {
                Log.d(TAG, "U SDK Extension <7")
            }
        }
    }

    // TODO: Shizuku
    private fun setAppleBluetoothMetadata(
        @Suppress("unused") device: AppleDevice
    ) {
        /* val macAddress = device.macAddress.value
        val metadata = device.metadata.value
        val spec = AirPodsSpecs.getSpec(metadata.model)

        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_MAIN_ICON,
            resToUri(spec.primaryImageRes).toString().toByteArray()
        )
        shizuku.setMetadata(
            macAddress, BluetoothMetadata.METADATA_MODEL_NAME, metadata.modelNumber.toByteArray()
        )
        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_DEVICE_TYPE,
            BluetoothMetadata.DEVICE_TYPE_UNTETHERED_HEADSET.toByteArray()
        )
        spec.caseImageRes?.let {
            shizuku.setMetadata(
                macAddress,
                BluetoothMetadata.METADATA_UNTETHERED_CASE_ICON,
                resToUri(it).toString().toByteArray()
            )
        }
//        shizuku.setMetadata(
//            macAddress,
//            BluetoothMetadata.METADATA_UNTETHERED_RIGHT_ICON,
//            resToUri(spec.components.find { it.type == DeviceComponent.RIGHT }.imageRes).toString().toByteArray()
//        )
//        shizuku.setMetadata(
//            macAddress,
//            BluetoothMetadata.METADATA_UNTETHERED_LEFT_ICON,
//            resToUri(spec.components.find { it.type == DeviceComponent.LEFT }.imageRes).toString().toByteArray()
//        )
        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_MANUFACTURER_NAME,
            metadata.manufacturer.toByteArray()
        )
        shizuku.setMetadata(
            macAddress, BluetoothMetadata.METADATA_COMPANION_APP, "com.vmtt.podsfake".toByteArray()
        )
        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_UNTETHERED_CASE_LOW_BATTERY_THRESHOLD,
            "20".toByteArray()
        )
        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_UNTETHERED_LEFT_LOW_BATTERY_THRESHOLD,
            "20".toByteArray()
        )
        shizuku.setMetadata(
            macAddress,
            BluetoothMetadata.METADATA_UNTETHERED_RIGHT_LOW_BATTERY_THRESHOLD,
            "20".toByteArray()
        )
        Log.d(TAG, "Metadata set for apple device ${device.macAddress.toRedactedString()}")
     */
    }
}

// TODO: move out of this file
private enum class EarPresence { NONE, PARTIAL, FULL }

private fun earPresenceOf(components: Set<DeviceComponentState>): EarPresence {
    if (components.isEmpty()) return EarPresence.NONE
    val inEarCount = components.count { it.status == ComponentStatus.IN_EAR }
    return when (inEarCount) {
        0 -> EarPresence.NONE
        components.size -> EarPresence.FULL
        else -> EarPresence.PARTIAL
    }
}
