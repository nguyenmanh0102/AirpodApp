package com.vmtt.podsfake.core.devices

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Context.RECEIVER_EXPORTED
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.vmtt.podsfake.core.bluetooth.MacAddress
import java.util.UUID

private const val TAG = "GenericDevice"

/** Nguồn của mức pin tổng đang hiển thị. */
enum class GenericBatterySource {
    NONE,
    /** Hệ thống Android báo (HFP/broadcast pin Bluetooth). */
    SYSTEM,
    /** Battery Service BLE chuẩn (0x180F/0x2A19). */
    BLE_BATTERY_SERVICE,
}

data class GenericState(
    val a2dpConnected: Boolean = false,
    val headsetConnected: Boolean = false,
    /** Một mức pin tổng 0-100, null khi thiết bị không báo pin. */
    val batteryLevel: Int? = null,
    val batterySource: GenericBatterySource = GenericBatterySource.NONE,
) : DeviceState

/** Thiết bị chung chưa có cài đặt riêng lưu bền vững. */
data class GenericSettings(
    val placeholder: Boolean = false,
) : DeviceSettings

data class GenericMetadata(
    override val name: String = "",
    override val iconName: String = "generic_headphones",
    val brand: HeadphoneBrand = HeadphoneBrand.UNKNOWN,
    val kind: GenericDeviceKind = GenericDeviceKind.HEADPHONES,
) : DeviceMetadata

/*
    Thiết bị âm thanh Bluetooth chung (tai nghe/loa/thanh loa, không
    phải Apple): Pods chỉ quan sát
    trạng thái kết nối A2DP/HFP và pin mà hệ thống/tai nghe báo, điều
    khiển nhạc/âm lượng bằng cơ chế hệ thống ở tầng giao diện. Pods
    không tự mở kênh điều khiển riêng của hãng và không ép kết nối
    âm thanh, nên không tranh kết nối với app hãng (JBL Headphones,
    Sony Sound Connect...). Kết nối/ngắt kết nối vẫn do hệ thống và
    người dùng quyết định trong cài đặt Bluetooth.
*/
@SuppressLint("MissingPermission")
class GenericDevice(
    override val context: Context,
    override val bluetoothAdapter: BluetoothAdapter,
    override val bluetoothDevice: BluetoothDevice,
    val kind: GenericDeviceKind = GenericDeviceKind.HEADPHONES,
    currentState: ConnectionState = ConnectionState.DISCONNECTED,
) : Device<GenericState, GenericSettings, GenericMetadata> {

    override val macAddress = MacAddress(bluetoothDevice.address)
    override val capabilities: DeviceCapabilities = DeviceCapabilities.GENERIC

    private val _state = MutableStateFlow(GenericState())
    override val state: StateFlow<GenericState> = _state.asStateFlow()

    private val _settings = MutableStateFlow(GenericSettings())
    override val settings: StateFlow<GenericSettings> = _settings.asStateFlow()

    private val _metadata = MutableStateFlow(
        GenericMetadata(
            name = displayName(),
            iconName = when (kind) {
                GenericDeviceKind.HEADPHONES -> "generic_headphones"
                GenericDeviceKind.SPEAKER -> "generic_speaker"
                GenericDeviceKind.SOUNDBAR -> "generic_soundbar"
            },
            brand = HeadphoneBrandDetector.detect(displayName()),
            kind = kind,
        )
    )
    override val metadata: StateFlow<GenericMetadata> = _metadata.asStateFlow()

    private val _connectionState = MutableStateFlow(currentState)
    override val connectionState: StateFlow<ConnectionState> =
        _connectionState.asStateFlow()

    private val _connectionNumber = MutableStateFlow(0)
    override val connectionNumber: StateFlow<Int> =
        _connectionNumber.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var a2dpProxy: BluetoothProfile? = null
    private var headsetProxy: BluetoothProfile? = null
    private var batteryGatt: BluetoothGatt? = null
    private var batteryGattTriedThisConnection = false
    private var closed = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device = intent.getParcelableExtra(
                BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice::class.java,
            ) ?: return
            if (device.address != bluetoothDevice.address) return
            when (intent.action) {
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                    refreshProfileState()
                }
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        setBattery(level, GenericBatterySource.SYSTEM)
                    }
                }
                BluetoothDevice.ACTION_ALIAS_CHANGED,
                BluetoothDevice.ACTION_NAME_CHANGED -> refreshName()
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> onAclDisconnected()
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    refreshProfileState()
                    maybeReadBleBattery()
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(BluetoothDevice.ACTION_ALIAS_CHANGED)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        runCatching { context.registerReceiver(receiver, filter, RECEIVER_EXPORTED) }
            .onFailure { Log.w(TAG, "registerReceiver failed", it) }
        requestProfileProxies()
        refreshProfileState()
        readSystemBattery()
        if (_connectionState.value == ConnectionState.CONNECTED) {
            maybeReadBleBattery()
        }
    }

    /**
     * Chỉ làm mới trạng thái quan sát (A2DP/HFP/pin). Không ép kết nối
     * âm thanh và không mở kênh điều khiển hãng, tránh tranh với app
     * hãng và với AirPods đang dùng.
     */
    override fun connect(): Boolean {
        if (closed) return false
        requestProfileProxies()
        refreshProfileState()
        readSystemBattery()
        if (_connectionState.value == ConnectionState.CONNECTED) {
            maybeReadBleBattery()
        }
        return _connectionState.value == ConnectionState.CONNECTED
    }

    /**
     * Dừng quan sát pin BLE và đánh dấu đã ngắt. Không ngắt kết nối
     * Bluetooth thật của thiết bị: việc đó thuộc hệ thống/người dùng.
     */
    override fun disconnect() {
        closeBatteryGatt()
        batteryGattTriedThisConnection = false
        _state.update { it.copy(a2dpConnected = false, headsetConnected = false) }
        setConnectionState(ConnectionState.DISCONNECTED)
    }

    /** Giải phóng receiver/proxy/GATT khi service dừng hoặc máy được nâng cấp sang Apple. */
    fun close() {
        if (closed) return
        closed = true
        runCatching { context.unregisterReceiver(receiver) }
        closeBatteryGatt()
        a2dpProxy?.let {
            runCatching { bluetoothAdapter.closeProfileProxy(BluetoothProfile.A2DP, it) }
        }
        headsetProxy?.let {
            runCatching { bluetoothAdapter.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        }
        a2dpProxy = null
        headsetProxy = null
    }

    private fun displayName(): String =
        runCatching { bluetoothDevice.alias ?: bluetoothDevice.name }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: when (kind) {
                GenericDeviceKind.HEADPHONES -> "Tai nghe Bluetooth"
                GenericDeviceKind.SPEAKER -> "Loa Bluetooth"
                GenericDeviceKind.SOUNDBAR -> "Thanh loa Bluetooth"
            }

    private fun refreshName() {
        val name = displayName()
        _metadata.update {
            it.copy(name = name, brand = HeadphoneBrandDetector.detect(name))
        }
    }

    private fun setConnectionState(newState: ConnectionState) {
        val old = _connectionState.value
        if (old == newState) return
        _connectionState.value = newState
        if (newState == ConnectionState.CONNECTED) {
            _connectionNumber.update { it + 1 }
            VendorBackends.forDevice(this)?.onConnected(this)
        } else if (old == ConnectionState.CONNECTED) {
            VendorBackends.forDevice(this)?.onDisconnected(this)
        }
    }

    private fun onAclDisconnected() {
        closeBatteryGatt()
        batteryGattTriedThisConnection = false
        _state.update { it.copy(a2dpConnected = false, headsetConnected = false) }
        setConnectionState(ConnectionState.DISCONNECTED)
    }

    private fun requestProfileProxies() {
        if (a2dpProxy == null) {
            runCatching {
                bluetoothAdapter.getProfileProxy(
                    context,
                    object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                            a2dpProxy = proxy
                            refreshProfileState()
                        }

                        override fun onServiceDisconnected(profile: Int) {
                            a2dpProxy = null
                        }
                    },
                    BluetoothProfile.A2DP,
                )
            }
        }
        if (headsetProxy == null) {
            runCatching {
                bluetoothAdapter.getProfileProxy(
                    context,
                    object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                            headsetProxy = proxy
                            refreshProfileState()
                        }

                        override fun onServiceDisconnected(profile: Int) {
                            headsetProxy = null
                        }
                    },
                    BluetoothProfile.HEADSET,
                )
            }
        }
    }

    private fun profileState(proxy: BluetoothProfile?): Int? =
        proxy?.let {
            runCatching { it.getConnectionState(bluetoothDevice) }.getOrNull()
        }

    private fun isAclConnected(): Boolean = runCatching {
        // Method phản chiếu được tra cứu một lần rồi giữ lại, thay vì
        // tra cứu lại mỗi lần kiểm tra trạng thái.
        isConnectedMethod?.invoke(bluetoothDevice) as? Boolean ?: false
    }.getOrDefault(false)

    private fun refreshProfileState() {
        if (closed) return
        val a2dp = profileState(a2dpProxy)
        val headset = profileState(headsetProxy)
        val a2dpConnected = a2dp == BluetoothProfile.STATE_CONNECTED
        val headsetConnected = headset == BluetoothProfile.STATE_CONNECTED
        val connecting = a2dp == BluetoothProfile.STATE_CONNECTING ||
            headset == BluetoothProfile.STATE_CONNECTING
        // Proxy chưa sẵn sàng thì dựa vào ACL để không báo sai "chưa
        // kết nối" cho thiết bị đang phát nhạc.
        val aclConnected = isAclConnected()
        _state.update {
            it.copy(
                a2dpConnected = a2dpConnected || (a2dp == null && aclConnected),
                headsetConnected = headsetConnected,
            )
        }
        setConnectionState(
            when {
                a2dpConnected || headsetConnected || aclConnected ->
                    ConnectionState.CONNECTED
                connecting -> ConnectionState.CONNECTING
                else -> ConnectionState.DISCONNECTED
            }
        )
    }

    private fun setBattery(level: Int, source: GenericBatterySource) {
        if (level !in 0..100) return
        _state.update { it.copy(batteryLevel = level, batterySource = source) }
    }

    /** Pin hệ thống đã biết (API ẩn, máy nào chặn thì bỏ qua lặng lẽ). */
    private fun readSystemBattery() {
        val level = runCatching {
            batteryLevelMethod?.invoke(bluetoothDevice) as? Int ?: -1
        }.getOrDefault(-1)
        if (level in 0..100) setBattery(level, GenericBatterySource.SYSTEM)
    }

    /*
        Đọc Battery Service BLE chuẩn một lần mỗi lượt kết nối, chỉ khi
        chưa có pin từ hệ thống. Nhiều tai nghe/loa chỉ báo pin qua
        HFP (hệ thống) hoặc không báo gì cả; khi đó giao diện hiện rõ
        "không báo pin" thay vì bịa số. GATT đóng ngay sau khi đọc
        xong/thất bại để không giữ kênh BLE của app hãng.
    */
    private fun maybeReadBleBattery() {
        if (closed || batteryGatt != null || batteryGattTriedThisConnection) return
        if (_state.value.batteryLevel != null) return
        batteryGattTriedThisConnection = true
        val gatt = runCatching {
            bluetoothDevice.connectGatt(context, false, batteryGattCallback)
        }.getOrNull()
        if (gatt == null) {
            Log.d(TAG, "BLE battery: connectGatt unavailable")
            return
        }
        batteryGatt = gatt
        mainHandler.postDelayed({
            if (batteryGatt === gatt) {
                Log.d(TAG, "BLE battery: timeout, closing GATT")
                closeBatteryGatt()
            }
        }, BATTERY_GATT_TIMEOUT_MS)
    }

    private fun closeBatteryGatt() {
        val gatt = batteryGatt ?: return
        batteryGatt = null
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }

    private val batteryGattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int,
        ) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                runCatching { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (batteryGatt === gatt) closeBatteryGatt()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val characteristic = gatt.getService(BATTERY_SERVICE_UUID)
                ?.getCharacteristic(BATTERY_LEVEL_UUID)
            if (characteristic == null) {
                Log.d(TAG, "BLE battery: no Battery Service")
                closeBatteryGatt()
                return
            }
            runCatching { gatt.readCharacteristic(characteristic) }
            // Đăng ký thông báo để pin cập nhật khi thiết bị báo lại,
            // nhưng vẫn đóng GATT sau khi đọc được giá trị đầu tiên.
            runCatching {
                gatt.setCharacteristicNotification(characteristic, true)
                characteristic.getDescriptor(CCCD_UUID)?.let { descriptor ->
                    gatt.writeDescriptor(
                        descriptor,
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE,
                    )
                }
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (characteristic.uuid == BATTERY_LEVEL_UUID && value.isNotEmpty()) {
                setBattery(
                    value[0].toInt() and 0xFF,
                    GenericBatterySource.BLE_BATTERY_SERVICE,
                )
            }
            closeBatteryGatt()
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == BATTERY_LEVEL_UUID && value.isNotEmpty()) {
                setBattery(
                    value[0].toInt() and 0xFF,
                    GenericBatterySource.BLE_BATTERY_SERVICE,
                )
            }
            closeBatteryGatt()
        }
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
        // Đọc pin BLE thường xong trong 1-2 giây; chờ tối đa 4 giây
        // thay vì 8 để không giữ kênh BLE lâu khi thiết bị không báo.
        private const val BATTERY_GATT_TIMEOUT_MS = 4_000L
        private val isConnectedMethod by lazy {
            runCatching {
                BluetoothDevice::class.java.getMethod("isConnected")
                    .apply { isAccessible = true }
            }.getOrNull()
        }
        private val batteryLevelMethod by lazy {
            runCatching {
                BluetoothDevice::class.java.getMethod("getBatteryLevel")
                    .apply { isAccessible = true }
            }.getOrNull()
        }
        private val BATTERY_SERVICE_UUID: UUID =
            UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        private val BATTERY_LEVEL_UUID: UUID =
            UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        private val CCCD_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
