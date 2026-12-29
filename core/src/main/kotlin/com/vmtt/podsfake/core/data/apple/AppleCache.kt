package com.vmtt.podsfake.core.data.apple

import kotlinx.serialization.Serializable
import com.vmtt.podsfake.core.bluetooth.aacp.types.CapabilityEntry
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.bluetooth.aacp.types.MagicKeyType

@Serializable
data class AppleCache(
    val capabilities: Set<CapabilityEntry> = emptySet(),
    val magicKeys: Map<MagicKeyType, ByteArray> = emptyMap(),
    val controlStates: Map<ControlCommandIdentifier, ByteArray> = emptyMap(),
)
