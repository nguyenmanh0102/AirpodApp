package com.vmtt.podsfake.database.apple

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.vmtt.podsfake.core.data.apple.AppleCache
import com.vmtt.podsfake.core.devices.AppleMetadata
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.core.bluetooth.MacAddress

@Entity
data class AppleEntity(
    @PrimaryKey
    val macAddress: MacAddress,

    val settings: AppleSettings,
    val metadata: AppleMetadata,
    val cache: AppleCache,
)
