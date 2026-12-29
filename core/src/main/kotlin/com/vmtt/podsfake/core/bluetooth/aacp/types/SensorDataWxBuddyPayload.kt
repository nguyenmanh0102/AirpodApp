package com.vmtt.podsfake.core.bluetooth.aacp.types

import com.vmtt.podsfake.core.bluetooth.aacp.rtbuddy.proto.SensorDataWX

data class SensorDataWxBuddyPayload(
    val data: SensorDataWX,
): RTBuddyPayload {
    override val descriptor: RTBuddyDescriptor = RTBuddyDescriptor.SENSOR_DATA_WX
}
