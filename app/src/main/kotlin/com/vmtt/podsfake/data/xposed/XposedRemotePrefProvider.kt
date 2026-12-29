package com.vmtt.podsfake.data.xposed

object XposedRemotePrefProvider {
    fun create(): XposedRemotePref = XposedRemotePrefImpl()
}
