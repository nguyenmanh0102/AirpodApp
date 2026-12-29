/*
    Pods - AirPods companion app for Android
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Launcher icon theo thời gian thực: sáng/tối của hệ thống kết hợp
 * trạng thái kết nối (sáng rõ khi kết nối, mờ khi ngắt).
 *
 * Ba lớp cùng lúc:
 * 1. Tài nguyên `mipmap-night-*` / `mipmap-notnight-*` để launcher
 *    nào tôn trọng qualifier đêm tự đổi ngay khi hệ thống đổi.
 * 2. Bốn activity-alias sáng/tối × kết nối/ngắt, chuyển bằng
 *    PackageManager cho launcher ColorOS chỉ đọc icon của alias.
 * 3. Receiver cấu hình + quan sát cài đặt ui_night_mode trong tiến
 *    trình app/service đang sống để đổi alias ngay, không chờ mở
 *    lại app. Nếu tiến trình đã chết và launcher bỏ qua qualifier
 *    đêm, Android không cho app tự chạy chỉ vì đổi dark mode; icon
 *    alias sẽ đồng bộ ở lần tiến trình Pods sống lại gần nhất.
 *
 * Đổi trạng thái kết nối vẫn chống nhấp nháy 3 giây; đổi sáng/tối
 * hệ thống áp dụng ngay.
 */
object LauncherIconSwitcher {
    private const val TAG = "LauncherIconSwitcher"
    private const val DEBOUNCE_MS = 3_000L

    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var lastConnected: Boolean? = null
    private var lastApplied: Pair<Boolean, Boolean>? = null
    private var watching = false

    private val aliases = listOf(
        "com.vmtt.podsfake.MainActivityOn",
        "com.vmtt.podsfake.MainActivityOff",
        "com.vmtt.podsfake.MainActivityDarkOn",
        "com.vmtt.podsfake.MainActivityDarkOff"
    )

    /** Đăng ký nghe đổi sáng/tối hệ thống theo thời gian thực. */
    fun init(context: Context) {
        val appContext = context.applicationContext
        refreshTheme(appContext)
        if (watching) return
        watching = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent?) {
                refreshTheme(appContext)
                // Một số bản ColorOS cập nhật Configuration chậm hơn
                // broadcast một nhịp; kiểm tra lại ngay sau đó.
                handler.postDelayed({ refreshTheme(appContext) }, 350L)
            }
        }
        runCatching {
            appContext.registerReceiver(
                receiver,
                IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
                Context.RECEIVER_NOT_EXPORTED
            )
        }.onFailure { Log.w(TAG, "Cannot watch configuration changes", it) }

        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.postDelayed({ refreshTheme(appContext) }, 200L)
            }
        }
        listOf(
            Settings.Secure.getUriFor("ui_night_mode"),
            Settings.Global.getUriFor("ui_night_mode")
        ).forEach { uri ->
            runCatching {
                appContext.contentResolver.registerContentObserver(uri, false, observer)
            }
        }
    }

    fun setConnected(context: Context, connected: Boolean) {
        val appContext = context.applicationContext
        init(appContext)
        if (lastConnected == connected && lastApplied?.first == connected) {
            pending?.let { handler.removeCallbacks(it) }
            pending = null
            refreshTheme(appContext)
            return
        }
        lastConnected = connected
        pending?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { apply(appContext, connected, isSystemDark(appContext)) }
        pending = runnable
        handler.postDelayed(runnable, DEBOUNCE_MS)
    }

    /** Áp dụng ngay biến thể sáng/tối hiện tại của hệ thống. */
    fun refreshTheme(context: Context) {
        val appContext = context.applicationContext
        val connected = lastConnected ?: inferConnected(appContext)
        lastConnected = connected
        apply(appContext, connected, isSystemDark(appContext))
    }

    private fun isSystemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun inferConnected(context: Context): Boolean {
        val pm = context.packageManager
        val enabled = aliases.filter { name ->
            pm.getComponentEnabledSetting(ComponentName(context, name)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        return enabled.any { it.endsWith("MainActivityOn") || it.endsWith("MainActivityDarkOn") } ||
            enabled.isEmpty()
    }

    private fun apply(context: Context, connected: Boolean, dark: Boolean) {
        val state = connected to dark
        if (lastApplied == state) return
        lastApplied = state
        val targetName = when {
            connected && dark -> "com.vmtt.podsfake.MainActivityDarkOn"
            !connected && dark -> "com.vmtt.podsfake.MainActivityDarkOff"
            connected -> "com.vmtt.podsfake.MainActivityOn"
            else -> "com.vmtt.podsfake.MainActivityOff"
        }
        val pm = context.packageManager
        try {
            // Bật alias đích trước rồi mới tắt các alias còn lại để
            // launcher không có khoảnh khắc mất biểu tượng.
            pm.setComponentEnabledSetting(
                ComponentName(context, targetName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            aliases.filter { it != targetName }.forEach { name ->
                pm.setComponentEnabledSetting(
                    ComponentName(context, name),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            Log.i(
                TAG,
                "Launcher icon -> ${if (dark) "dark" else "light"}/" +
                    if (connected) "on" else "off"
            )
        } catch (e: Exception) {
            lastApplied = null
            Log.w(TAG, "Failed to switch launcher icon", e)
        }
    }
}
