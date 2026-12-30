/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.vmtt.podsfake.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import com.vmtt.podsfake.audio.GenericEqEngine
import com.vmtt.podsfake.audio.GenericEqState
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.att.ATTHandle
import com.vmtt.podsfake.core.bluetooth.att.types.HearingAidSettings
import com.vmtt.podsfake.core.bluetooth.att.types.TransparencySettings
import com.vmtt.podsfake.core.data.StemAction
import com.vmtt.podsfake.core.data.heartrate.HeartRateSample
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.core.devices.AppleDevice
import com.vmtt.podsfake.core.devices.AppleMetadata
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.core.devices.AppleState
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.data.xposed.XposedRemotePrefProvider
import com.vmtt.podsfake.database.app.AppSettingsEntity
import com.vmtt.podsfake.database.app.AppStateEntity
import com.vmtt.podsfake.repository.AppDataRepository
import com.vmtt.podsfake.repository.HeartRateHistorySession
import com.vmtt.podsfake.repository.HeartRateRepository
import com.vmtt.podsfake.repository.RecordingRepository
import kotlin.time.Duration
import kotlin.time.Instant

data class AppleUiState(
    // Single source of truth for connection display: the AACP session state.
    // state.state is only the BLE proximity accessory state and can read
    // Disconnected/Unknown while AACP data (battery, listening mode) flows.
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val state: AppleState = AppleState(),
    val settings: AppleSettings = AppleSettings(),
    val metadata: AppleMetadata = AppleMetadata(),

    val appState: AppStateEntity = AppStateEntity(),
    val appSettings: AppSettingsEntity = AppSettingsEntity(),

    val vendorIdHook: Boolean = false,
    val recordings: List<Recording> = emptyList(),

    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val heartRateHistory: List<HeartRateHistorySession> = emptyList(),

    val heartRateRange: ClosedRange<Long>? = null,

    /** Trình lọc âm phía điện thoại riêng cho AirPods này. */
    val audioFilter: GenericEqState = GenericEqState(),
)

class AppleViewModel(
    context: Context,
    private val device: AppleDevice,
    private val appDataRepository: AppDataRepository,
    private val recordingRepository: RecordingRepository,
    private val heartRateRepository: HeartRateRepository
) : ViewModel(), DeviceViewModel {
    val events = device.events

    private val appContext = context.applicationContext
    private val audioFilterKey =
        GenericEqEngine.airPodsKey(device.macAddress.value)

    private var attObserveJob: Job? = null

    private val _heartRateRange = MutableStateFlow<ClosedRange<Long>?>(null)
    private val _heartRateHistory =
        MutableStateFlow<List<HeartRateHistorySession>>(emptyList())

    // Cấu hình hook đọc qua IPC tới dịch vụ Xposed; trước đây mỗi lần
    // trạng thái thiết bị thay đổi giao diện lại đọc lại một lần. Nay
    // lưu đệm 5 giây: vẫn bắt kịp khi bạn đổi công tắc, nhưng không
    // còn chặn luồng giao diện theo nhịp gói tin.
    private var vendorIdHookCache: Pair<Long, Boolean>? = null

    private fun vendorIdHook(): Boolean {
        val now = System.currentTimeMillis()
        vendorIdHookCache?.let { (at, value) ->
            if (now - at < 5_000) return value
        }
        val value = XposedRemotePrefProvider.create()
            .getBoolean("vendor_id_hook", false)
        vendorIdHookCache = now to value
        return value
    }

    private val heartRateSamples: Flow<List<HeartRateSample>> = _heartRateRange
        .transformLatest { range ->
            if (range == null) {
                emit(emptyList())
            } else {
                val startInstant = Instant.fromEpochMilliseconds(range.start)
                val endInstant = Instant.fromEpochMilliseconds(range.endInclusive)
                val samples = heartRateRepository.get(startInstant, endInstant)
                emit(samples)
            }
        }

    private val deviceDetails = combine(
        device.connectionState,
        device.state,
        device.settings,
        device.metadata
    ) { connectionState, state, settings, metadata ->
        listOf(connectionState, state, settings, metadata)
    }

    private val appData = combine(
        appDataRepository.state,
        appDataRepository.settings
    ) { appState, appSettings ->
        Pair(appState, appSettings)
    }

    val uiState = combine(
        deviceDetails,
        appData,
        _heartRateRange,
        heartRateSamples
    ) { details, (appState, appSettings), heartRateRange, heartRateSamples ->
        AppleUiState(
            connectionState = details[0] as ConnectionState,
            state = details[1] as AppleState,
            settings = details[2] as AppleSettings,
            metadata = details[3] as AppleMetadata,
            vendorIdHook = vendorIdHook(),
            heartRateRange = heartRateRange,
            heartRateSamples = heartRateSamples,
            appState = appState,
            appSettings = appSettings
        )
    }.combine(_heartRateHistory) { ui, history ->
        ui.copy(heartRateHistory = history)
    }.combine(GenericEqEngine.airPodsState) { ui, filter ->
        ui.copy(
            audioFilter = filter.takeIf { it.mac == audioFilterKey }
                ?: GenericEqState(mac = audioFilterKey),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppleUiState(
            connectionState = device.connectionState.value,
            state = device.state.value,
            settings = device.settings.value,
            metadata = device.metadata.value,
            vendorIdHook = vendorIdHook(),
            audioFilter = GenericEqEngine.loadState(
                appContext,
                audioFilterKey,
            ),
        )
    )

    init {
        refreshHeartRateHistory()
        GenericEqEngine.loadState(appContext, audioFilterKey)
        // Kết nối lại thì khôi phục lọc âm đã lưu riêng cho AirPods
        // này; ngắt kết nối thì tắt/chuyển sang thiết bị còn lại.
        viewModelScope.launch {
            device.connectionState.collect { state ->
                if (state == ConnectionState.CONNECTED) {
                    GenericEqEngine.onDeviceConnected(
                        appContext,
                        audioFilterKey,
                    )
                } else if (state == ConnectionState.DISCONNECTED) {
                    GenericEqEngine.onDeviceDisconnected(audioFilterKey)
                }
            }
        }
    }

    fun disconnect() = device.disconnect()
    fun recordings(): List<Recording> = recordingRepository.recordings()

    fun deleteRecording(recording: Recording): Boolean =
        recordingRepository.deleteRecording(recording)

    fun setControlCommand(identifier: ControlCommandIdentifier, value: ByteArray): Boolean =
        device.setControlCommand(identifier, value)

    fun setControlCommand(identifier: ControlCommandIdentifier, value: Byte): Boolean =
        device.setControlCommand(identifier, value)

    fun setControlCommand(identifier: ControlCommandIdentifier, value: Int): Boolean =
        device.setControlCommand(identifier, value)

    fun setControlCommand(identifier: ControlCommandIdentifier, value: Boolean): Boolean =
        device.setControlCommand(identifier, value)

    fun writeATTCharacteristic(handle: ATTHandle, value: ByteArray) {
        viewModelScope.launch {
            device.writeATTCharacteristic(handle, value)
        }
    }

    // Tuỳ chỉnh ATT (Xuyên âm/trợ thính) được lưu bền vững theo
    // từng AirPods. Trước đây các màn hình chỉ giữ mức trong
    // rememberSaveable và chờ tai nghe trả dữ liệu; đóng popup là
    // mất mức vừa chỉnh nếu ghi ATT chưa thành công hoặc dữ liệu
    // đọc lại vẫn là mặc định của tai nghe.
    private fun attCustomizationPrefs() =
        appContext.getSharedPreferences(
            "pods_att_customization",
            Context.MODE_PRIVATE,
        )

    private fun attCustomizationKey(kind: String, field: String): String =
        "${device.macAddress.value.uppercase()}:$kind:$field"

    private fun encodeEq(values: FloatArray): String =
        values.joinToString(",")

    private fun decodeEq(raw: String?): FloatArray {
        val parsed = raw
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?: emptyList()
        return FloatArray(8) { index -> parsed.getOrElse(index) { 0f } }
    }

    fun loadTransparencyCustomization(): TransparencySettings? {
        val prefs = attCustomizationPrefs()
        val kind = "transparency"
        if (!prefs.contains(attCustomizationKey(kind, "enabled"))) return null
        val amplification = prefs.getFloat(
            attCustomizationKey(kind, "amplification"),
            0f,
        )
        val balance = prefs.getFloat(
            attCustomizationKey(kind, "balance"),
            0f,
        )
        val tone = prefs.getFloat(attCustomizationKey(kind, "tone"), 0f)
        val ambient = prefs.getFloat(
            attCustomizationKey(kind, "ambient"),
            0f,
        )
        val conversation = prefs.getBoolean(
            attCustomizationKey(kind, "conversation"),
            false,
        )
        val eq = decodeEq(
            prefs.getString(attCustomizationKey(kind, "eq"), null),
        )
        return TransparencySettings(
            enabled = prefs.getBoolean(
                attCustomizationKey(kind, "enabled"),
                false,
            ),
            leftEQ = eq.copyOf(),
            rightEQ = eq.copyOf(),
            leftAmplification = (amplification - balance / 2f)
                .coerceIn(-1f, 1f),
            rightAmplification = (amplification + balance / 2f)
                .coerceIn(-1f, 1f),
            leftTone = tone,
            rightTone = tone,
            leftConversationBoost = conversation,
            rightConversationBoost = conversation,
            leftAmbientNoiseReduction = ambient,
            rightAmbientNoiseReduction = ambient,
            netAmplification = amplification,
            balance = balance,
            ownVoiceAmplification = prefs
                .takeIf {
                    it.contains(attCustomizationKey(kind, "ownVoice"))
                }
                ?.getFloat(attCustomizationKey(kind, "ownVoice"), 0f),
        )
    }

    fun saveTransparencyCustomization(settings: TransparencySettings) {
        val kind = "transparency"
        attCustomizationPrefs().edit()
            .putBoolean(
                attCustomizationKey(kind, "enabled"),
                settings.enabled,
            )
            .putFloat(
                attCustomizationKey(kind, "amplification"),
                settings.netAmplification,
            )
            .putFloat(
                attCustomizationKey(kind, "balance"),
                settings.balance,
            )
            .putFloat(
                attCustomizationKey(kind, "tone"),
                settings.leftTone,
            )
            .putFloat(
                attCustomizationKey(kind, "ambient"),
                settings.leftAmbientNoiseReduction,
            )
            .putBoolean(
                attCustomizationKey(kind, "conversation"),
                settings.leftConversationBoost,
            )
            .putString(
                attCustomizationKey(kind, "eq"),
                encodeEq(settings.leftEQ),
            )
            .apply {
                settings.ownVoiceAmplification?.let { ownVoice ->
                    putFloat(
                        attCustomizationKey(kind, "ownVoice"),
                        ownVoice,
                    )
                }
            }
            .commit()
    }

    fun loadHearingAidCustomization(): HearingAidSettings? {
        val prefs = attCustomizationPrefs()
        val kind = "hearingAid"
        if (!prefs.contains(attCustomizationKey(kind, "amplification"))) {
            return null
        }
        val amplification = prefs.getFloat(
            attCustomizationKey(kind, "amplification"),
            0f,
        )
        val balance = prefs.getFloat(
            attCustomizationKey(kind, "balance"),
            0f,
        )
        val tone = prefs.getFloat(attCustomizationKey(kind, "tone"), 0f)
        val ambient = prefs.getFloat(
            attCustomizationKey(kind, "ambient"),
            0f,
        )
        val conversation = prefs.getBoolean(
            attCustomizationKey(kind, "conversation"),
            false,
        )
        return HearingAidSettings(
            leftEQ = decodeEq(
                prefs.getString(attCustomizationKey(kind, "leftEq"), null),
            ),
            rightEQ = decodeEq(
                prefs.getString(attCustomizationKey(kind, "rightEq"), null),
            ),
            leftAmplification = prefs.getFloat(
                attCustomizationKey(kind, "leftAmplification"),
                (amplification - balance / 2f).coerceIn(-1f, 1f),
            ),
            rightAmplification = prefs.getFloat(
                attCustomizationKey(kind, "rightAmplification"),
                (amplification + balance / 2f).coerceIn(-1f, 1f),
            ),
            leftTone = tone,
            rightTone = tone,
            leftConversationBoost = conversation,
            rightConversationBoost = conversation,
            leftAmbientNoiseReduction = ambient,
            rightAmbientNoiseReduction = ambient,
            netAmplification = amplification,
            balance = balance,
            ownVoiceAmplification = prefs.getFloat(
                attCustomizationKey(kind, "ownVoice"),
                0f,
            ),
        )
    }

    fun saveHearingAidCustomization(settings: HearingAidSettings) {
        val kind = "hearingAid"
        attCustomizationPrefs().edit()
            .putFloat(
                attCustomizationKey(kind, "amplification"),
                settings.netAmplification,
            )
            .putFloat(
                attCustomizationKey(kind, "balance"),
                settings.balance,
            )
            .putFloat(
                attCustomizationKey(kind, "tone"),
                settings.leftTone,
            )
            .putFloat(
                attCustomizationKey(kind, "ambient"),
                settings.leftAmbientNoiseReduction,
            )
            .putBoolean(
                attCustomizationKey(kind, "conversation"),
                settings.leftConversationBoost,
            )
            .putString(
                attCustomizationKey(kind, "leftEq"),
                encodeEq(settings.leftEQ),
            )
            .putString(
                attCustomizationKey(kind, "rightEq"),
                encodeEq(settings.rightEQ),
            )
            .putFloat(
                attCustomizationKey(kind, "leftAmplification"),
                settings.leftAmplification,
            )
            .putFloat(
                attCustomizationKey(kind, "rightAmplification"),
                settings.rightAmplification,
            )
            .putFloat(
                attCustomizationKey(kind, "ownVoice"),
                settings.ownVoiceAmplification,
            )
            .commit()
    }

    fun observeATTCharacteristic(handle: ATTHandle) {
            attObserveJob = device.observeATTCharacteristic(handle)
    }
    fun stopObservingATTCharacteristic() {
        attObserveJob?.cancel()
        attObserveJob = null
    }

    fun startRecording() = device.startRecording(recordingRepository.createRecording())
    fun stopRecording() = device.stopRecording()

    fun toggleListeningMode(modeBit: Int) = device.toggleListeningMode(modeBit)

    fun setLongPressAction(side: String, action: StemAction) = device.setLongPressAction(side, action)

    fun renameDevice(newName: String) = device.renameDevice(newName)


    fun startHeadTracking() = device.startHeadTracking()
    fun stopHeadTracking() = device.stopHeadTracking()

    fun setHeadGesturesEnabled(enabled: Boolean) = device.setHeadGesturesEnabled(enabled)

    fun setCustomEqEnabled(enabled: Boolean) = device.setCustomEqEnabled(enabled)
    fun setCustomEq(low: Int, mid: Int, high: Int) = device.setCustomEq(low, mid, high)

    fun setAudioFilterFx(effect: String, enabled: Boolean, level: Int) {
        GenericEqEngine.setFx(
            appContext,
            audioFilterKey,
            effect,
            enabled,
            level,
            deviceConnected =
                device.connectionState.value == ConnectionState.CONNECTED,
        )
    }

    fun detectHeadGestures(callback: (Boolean) -> Unit) = device.detectHeadGestures(callback)
    fun setHeadTrackingInterval(interval: Duration) = device.setHeadTrackingInterval(interval)

    fun setPostureAlertEnabled(enabled: Boolean) = device.setPostureAlertEnabled(enabled)
    fun setPostureAlertThreshold(threshold: Int) = device.setPostureAlertThreshold(threshold)

    fun startHr() = device.startHr()
    fun stopHr() {
        device.stopHr()
        // Mẫu cuối được dịch vụ nền lưu bất đồng bộ; đọc lại sau
        // một nhịp ngắn để phiên vừa đo hiện ngay trong lịch sử.
        viewModelScope.launch {
            kotlinx.coroutines.delay(900)
            refreshHeartRateHistory()
        }
    }

    fun refreshHeartRateHistory() {
        viewModelScope.launch {
            _heartRateHistory.value = heartRateRepository.history()
        }
    }

    fun clearHeartRateHistory() {
        viewModelScope.launch {
            heartRateRepository.clearHistory()
            _heartRateHistory.value = emptyList()
        }
    }
    fun setHrRange(range: ClosedRange<Long>) {
        _heartRateRange.value = range
    }

    fun updateSettings( transform : (AppleSettings) -> AppleSettings) {
        device.updateSettings(transform)
    }

    fun sendRawPacket(data: ByteArray): Boolean = device.sendRawPacket(data)
}
