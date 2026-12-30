package com.vmtt.podsfake.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.vmtt.podsfake.audio.GenericEqEngine
import com.vmtt.podsfake.audio.GenericEqState
import com.vmtt.podsfake.audio.PhoneMicRecorder
import com.vmtt.podsfake.core.data.recording.Recording
import com.vmtt.podsfake.core.devices.ConnectionState
import com.vmtt.podsfake.core.devices.GenericDevice
import com.vmtt.podsfake.core.devices.GenericMetadata
import com.vmtt.podsfake.core.devices.GenericState
import com.vmtt.podsfake.repository.RecordingRepository
import com.vmtt.podsfake.utils.AudioCodecQuality

data class GenericUiState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val state: GenericState = GenericState(),
    val metadata: GenericMetadata = GenericMetadata(),
    val isRecording: Boolean = false,
    val recordingLevel: Float = 0f,
    /** Codec A2DP đang phát nếu đọc được; null khi chưa đọc/không đọc được. */
    val codec: AudioCodecQuality.CodecInfo? = null,
    val eq: GenericEqState = GenericEqState(),
)

/*
    ViewModel cho thiết bị âm thanh Bluetooth chung (tai nghe/loa/thanh
    loa). Điều khiển nhạc đi qua thẻ nhạc dùng chung với đường
    AirPods; không có lệnh riêng của hãng ở bản này.
*/
class GenericViewModel(
    private val device: GenericDevice,
    private val recordingRepository: RecordingRepository,
    context: Context,
) : ViewModel(), DeviceViewModel {

    private val appContext = context.applicationContext
    private val codecState = MutableStateFlow<AudioCodecQuality.CodecInfo?>(null)

    private val phoneMicRecorder = PhoneMicRecorder()

    val uiState: StateFlow<GenericUiState> = combine(
        device.connectionState,
        device.state,
        device.metadata,
        combine(codecState, GenericEqEngine.state) { codec, eq ->
            Pair(codec, eq)
        },
        combine(phoneMicRecorder.isRecording, phoneMicRecorder.level) { recording, level ->
            Pair(recording, level)
        },
    ) { connectionState, state, metadata, codecEq, recording ->
        GenericUiState(
            connectionState = connectionState,
            state = state,
            metadata = metadata,
            isRecording = recording.first,
            recordingLevel = recording.second,
            codec = codecEq.first,
            eq = codecEq.second.takeIf { it.mac == device.macAddress.value }
                ?: GenericEqEngine.loadState(appContext, device.macAddress.value),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        GenericUiState(
            connectionState = device.connectionState.value,
            state = device.state.value,
            metadata = device.metadata.value,
        ),
    )

    init {
        GenericEqEngine.loadState(appContext, device.macAddress.value)
        // Kết nối lại thì khôi phục EQ đã lưu của riêng thiết bị này;
        // ngắt kết nối thì tắt EQ để không ảnh hưởng AirPods.
        viewModelScope.launch {
            device.connectionState.collect { state ->
                if (state == ConnectionState.CONNECTED) {
                    GenericEqEngine.onDeviceConnected(
                        appContext,
                        device.macAddress.value,
                    )
                } else if (state == ConnectionState.DISCONNECTED) {
                    GenericEqEngine.onDeviceDisconnected(device.macAddress.value)
                }
            }
        }
        // Codec A2DP đang phát (SBC/AAC/aptX/LDAC...): đọc trực tiếp,
        // bị ColorOS chặn thì nhờ module Bluetooth như phía AirPods.
        // Chỉ hỏi khi thiết bị đang kết nối, nhịp thưa để không tốn pin.
        viewModelScope.launch {
            while (true) {
                if (device.connectionState.value == ConnectionState.CONNECTED) {
                    codecState.value = runCatching {
                        AudioCodecQuality.readCodec(
                            appContext,
                            device.macAddress.value,
                        )
                    }.getOrNull()
                } else {
                    codecState.value = null
                }
                delay(5000)
            }
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        GenericEqEngine.setEnabled(
            appContext,
            device.macAddress.value,
            enabled,
            deviceConnected =
                device.connectionState.value == ConnectionState.CONNECTED,
        )
    }

    fun setEqPreset(presetId: String) {
        GenericEqEngine.setPreset(appContext, device.macAddress.value, presetId)
    }

    fun setEqIntensity(percent: Int) {
        GenericEqEngine.setIntensity(
            appContext,
            device.macAddress.value,
            percent,
        )
    }

    fun setEqBandLevel(index: Int, levelMb: Int) {
        GenericEqEngine.setBandLevel(
            appContext,
            device.macAddress.value,
            index,
            levelMb,
        )
    }

    fun setEqFx(effect: String, enabled: Boolean, level: Int) {
        GenericEqEngine.setFx(
            appContext,
            device.macAddress.value,
            effect,
            enabled,
            level,
            deviceConnected =
                device.connectionState.value == ConnectionState.CONNECTED,
        )
    }

    fun recordings(): List<Recording> = recordingRepository.recordings()

    fun deleteRecording(recording: Recording): Boolean =
        recordingRepository.deleteRecording(recording)

    /** Ghi bằng micro điện thoại; giao diện xin quyền trước khi gọi. */
    fun startPhoneRecording(): Boolean =
        phoneMicRecorder.start(recordingRepository.createRecording())

    fun stopPhoneRecording() = phoneMicRecorder.stop()

    override fun onCleared() {
        phoneMicRecorder.stop()
        super.onCleared()
    }
}
