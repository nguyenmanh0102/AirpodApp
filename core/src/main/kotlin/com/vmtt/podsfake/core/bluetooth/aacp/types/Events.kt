package com.vmtt.podsfake.core.bluetooth.aacp.types

import com.vmtt.podsfake.core.data.StemPressBud
import com.vmtt.podsfake.core.data.StemPressType
import com.vmtt.podsfake.core.data.audio.MicrophoneFrame

sealed interface AppleEvent {
    data class StemPress(
        val pressType: StemPressType,
        val bud: StemPressBud
    ): AppleEvent

    data class ShowNearbyUi(
        val sender: String
    ): AppleEvent

    data class OwnershipToFalseRequest(
        val sender: String,
        val reverseTapped: Boolean
    ): AppleEvent

    data class MicrophoneFrameEvent(
        val frame: MicrophoneFrame
    )
}
