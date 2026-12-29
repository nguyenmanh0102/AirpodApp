package com.vmtt.podsfake.database.widget

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.vmtt.podsfake.core.bluetooth.MacAddress

@Entity
data class WidgetConfigEntity(
    @PrimaryKey
    val appWidgetId: Int,

    val macAddress: MacAddress
)

