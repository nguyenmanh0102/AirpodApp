package com.vmtt.podsfake.core.bluetooth.aacp.types

import com.vmtt.podsfake.core.bluetooth.MacAddress

data class ConnectedDevice(
    val macAddress: MacAddress, val info1: Byte, val info2: Byte, var type: String?
)
