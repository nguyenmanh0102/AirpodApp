package com.vmtt.podsfake.core.devices

import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.bluetooth.aacp.packet.AACPPacket
import com.vmtt.podsfake.core.bluetooth.aacp.types.AudioSource
import com.vmtt.podsfake.core.bluetooth.aacp.types.AudioSourceType
import com.vmtt.podsfake.core.bluetooth.aacp.types.CapabilityEntry
import com.vmtt.podsfake.core.bluetooth.aacp.types.ConnectedDevice
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.aacp.types.CustomEq
import com.vmtt.podsfake.core.bluetooth.aacp.types.MagicKeyType
import com.vmtt.podsfake.core.data.apple.AccessoryState
import com.vmtt.podsfake.core.data.apple.BuddyState
import com.vmtt.podsfake.core.data.audio.MicrophoneState
import com.vmtt.podsfake.core.data.heartrate.HeartRateSample
import com.vmtt.podsfake.core.data.recording.RecordingState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class AppleState(
    val isLocallyConnected: Boolean = false,

    val owns: Boolean = true,

    val state: AccessoryState = AccessoryState.Unknown, // from BLE
    val caseLidOpen: Boolean = false,
    val lastDisconnected: Long = -1L,

    val componentState: Set<DeviceComponentState> = emptySet(),

    val conversationAwarenessState: Int = 0,

    val capabilities: Set<CapabilityEntry> = emptySet(),

    val battery: Set<Battery> = emptySet(),
    val controlStates: Map<ControlCommandIdentifier, ByteArray> = emptyMap(),

    val magicKeys: Map<MagicKeyType, ByteArray> = emptyMap(),

    val headTrackingState: BuddyState = BuddyState.INACTIVE,

    val loudSoundReductionEnabled: Boolean = false,
    val transparencyData: ByteArray = byteArrayOf(),
    val hearingAidData: ByteArray = byteArrayOf(),

    val customEq: CustomEq = CustomEq(1, 50, 50, 50),

    val microphoneState: MicrophoneState = MicrophoneState(),
    val recordingState: RecordingState = RecordingState(),

    val audioSource: AudioSource = AudioSource(MacAddress("00:00:00:00:00:00"), AudioSourceType.NONE),
    var connectedDevices: List<ConnectedDevice> = emptyList(),

    val primaryComponent: DeviceComponent = DeviceComponent.LEFT,

    val headphoneAccommodation: FloatArray = FloatArray(8),
    val headphoneAccommodationEnabledForMedia: Boolean = false,
    val headphoneAccommodationEnabledForPhone: Boolean = false,

    val currentHeartRate: HeartRateSample? = null,
    val hrmState: BuddyState = BuddyState.INACTIVE,
    val heartRateInterval: Duration = 1.seconds,

    val aacpPackets: List<AACPPacket> = emptyList(),
): DeviceState
