package com.vmtt.podsfake.data.app

object PodsIntents {
    const val ACTION_CONNECT = "com.vmtt.podsfake.action.CONNECT"
    const val ACTION_SET_ANC_MODE = "com.vmtt.podsfake.action.SET_ANC_MODE"

    // External command from the Pods volume-panel module (injected into
    // SystemUI). Extra MODE is one of: off, transparency, adaptive, anc.
    const val ACTION_SET_LISTENING_MODE = "com.vmtt.podsfake.SET_LISTENING_MODE"

    object Extras {
        const val MAC_ADDRESS = "com.vmtt.podsfake.extra.MAC_ADDRESS"
        const val ANC_MODE = "com.vmtt.podsfake.extra.ANC_MODE"
        const val MODE = "mode"
    }
}
