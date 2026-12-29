package com.vmtt.podsfake.data.xposed

import androidx.core.content.edit
import com.vmtt.podsfake.utils.XposedServiceHolder

class XposedRemotePrefImpl: XposedRemotePref {
    override fun isAvailable(): Boolean {
        return XposedServiceHolder.service != null
    }

    override fun getBoolean(key: String, def: Boolean): Boolean {
        val s = XposedServiceHolder.service ?: return def
        return s.getRemotePreferences("com.vmtt.podsfake").getBoolean(key, def)
    }

    override fun putBoolean(key: String, value: Boolean) {
        val s = XposedServiceHolder.service ?: return
        s.getRemotePreferences("com.vmtt.podsfake")
            .edit { putBoolean(key, value) }
    }
}
