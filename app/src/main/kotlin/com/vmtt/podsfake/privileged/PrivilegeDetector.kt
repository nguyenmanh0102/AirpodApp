/*
    Pods - phát hiện mức đặc quyền của máy: root, Shizuku, ADB và
    Tuỳ chọn nhà phát triển, để thẻ Tuỳ chọn nâng cao trong Cài đặt
    chỉ hiện đúng tuỳ chọn theo mức máy thật sự có.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.privileged

import android.content.Context
import android.provider.Settings
import java.io.File

/**
 * Trình phát hiện ADB/root/Shizuku.
 *
 * Nguyên tắc không làm phiền: đường tự động (mở app, vào Cài đặt,
 * quay lại app) chỉ đọc trạng thái hệ thống và dấu vết cấp quyền
 * root đã lưu, KHÔNG chạy `su` nên không bật hộp xin quyền root lặp
 * lại. Chỉ khi người dùng tự bấm "Kiểm tra lại" mới thăm dò `su id`
 * một lần (có thể hiện hộp cấp quyền của trình quản lý root).
 */
object PrivilegeDetector {

    /** Mức đặc quyền hiện tại của máy. */
    enum class Level { NORMAL, ADB_SHIZUKU, ROOT }

    data class State(
        val level: Level,
        /** Đã xác nhận Pods được cấp root (lần cấp/khởi động gần nhất thành công). */
        val rootGranted: Boolean,
        /** Thấy tệp `su` trên máy nhưng chưa xác nhận được cấp quyền. */
        val suPresent: Boolean,
        val shizukuInstalled: Boolean,
        val shizukuManagerName: String?,
        val shizukuRunning: Boolean,
        val shizukuAuthorized: Boolean,
        /** Gỡ lỗi USB (ADB) đang bật trong Tuỳ chọn nhà phát triển. */
        val adbUsbEnabled: Boolean,
        /** Gỡ lỗi không dây đang bật. */
        val adbWirelessEnabled: Boolean,
        val developerOptionsEnabled: Boolean,
        /**
         * ADB thật sự đang kết nối: USB có chức năng adb trong
         * sys.usb.state, hoặc dịch vụ gỡ lỗi không dây đang chạy.
         * Chỉ bật công tắc gỡ lỗi USB mà chưa cắm máy tính thì
         * không tính là đã kết nối.
         */
        val adbConnected: Boolean
    ) {
        val adbEnabled: Boolean get() = adbUsbEnabled || adbWirelessEnabled
    }

    private val SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/sbin/su",
        "/vendor/bin/su",
        "/odm/bin/su",
        "/data/adb/magisk/magisk",
        "/data/adb/ksu/bin/ksud",
        "/data/adb/ap/bin/apd"
    )

    private fun globalInt(context: Context, key: String): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, key, 0) == 1
    }.getOrDefault(false)

    private fun suPresent(): Boolean = SU_PATHS.any { path ->
        runCatching { File(path).exists() }.getOrDefault(false)
    }

    private fun systemProperty(key: String): String = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        val method = clazz.getMethod(
            "get",
            String::class.java,
            String::class.java
        )
        method.invoke(null, key, "") as? String ?: ""
    }.getOrDefault("")

    private fun adbConnected(adbUsb: Boolean, adbWireless: Boolean): Boolean {
        val usbFunctions = systemProperty("sys.usb.state")
            .split(',')
            .map { it.trim() }
        val usbConnected = adbUsb && "adb" in usbFunctions
        // Android không lộ máy chủ gỡ lỗi không dây cho app thường;
        // dịch vụ adbd đang chạy cùng công tắc không dây là dấu
        // hiệu kết nối mạnh nhất đọc được mà không cần đặc quyền.
        val wirelessConnected = adbWireless &&
            systemProperty("init.svc.adbd") == "running"
        return usbConnected || wirelessConnected
    }

    /**
     * Đọc trạng thái hiện tại, không xin quyền và không chạy `su`.
     * Rẻ nên giao diện gọi lại định kỳ khi thẻ đang hiện và mỗi lần
     * quay lại app; bật/tắt ADB hay khởi động Shizuku ở nơi khác sẽ
     * được nhận ra trong vài giây.
     */
    fun detect(context: Context): State {
        val appContext = context.applicationContext
        val rootGranted = PrivilegedPermissionManager.isRootGrantedCached(appContext)
        val su = suPresent()
        val shizukuManager = PrivilegedPermissionManager.shizukuManagerName(appContext)
        val shizukuRunning = PrivilegedPermissionManager.isShizukuRunning()
        val shizukuAuthorized = PrivilegedPermissionManager.isShizukuAuthorized()
        val adbUsb = globalInt(appContext, Settings.Global.ADB_ENABLED)
        // Khoá ẩn của gỡ lỗi không dây; máy không hỗ trợ trả 0.
        val adbWireless = globalInt(appContext, "adb_wifi_enabled")
        val developer = globalInt(
            appContext,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
        )
        val adbConnected = adbConnected(adbUsb, adbWireless)
        val level = when {
            rootGranted -> Level.ROOT
            // Chỉ kết nối thật mới mở tuỳ chọn đặc quyền: Shizuku
            // đang chạy (đã khởi động qua ADB/root) hoặc ADB đang
            // kết nối. Bật công tắc gỡ lỗi đơn thuần vẫn là mức
            // cơ bản và mọi tuỳ chọn đặc quyền ẩn hoàn toàn.
            shizukuRunning || adbConnected -> Level.ADB_SHIZUKU
            else -> Level.NORMAL
        }
        return State(
            level = level,
            rootGranted = rootGranted,
            suPresent = su,
            shizukuInstalled = shizukuManager != null,
            shizukuManagerName = shizukuManager,
            shizukuRunning = shizukuRunning,
            shizukuAuthorized = shizukuAuthorized,
            adbUsbEnabled = adbUsb,
            adbWirelessEnabled = adbWireless,
            developerOptionsEnabled = developer,
            adbConnected = adbConnected
        )
    }

    /**
     * Thăm dò root thật bằng `su id`; chỉ gọi khi người dùng tự bấm
     * kiểm tra lại. Thành công thì ghi nhớ để các lần mở sau hiện
     * đúng mức Root mà không cần hỏi lại.
     */
    suspend fun probeRoot(context: Context): State {
        val appContext = context.applicationContext
        PrivilegedPermissionManager.probeRootGranted(appContext)
        return detect(appContext)
    }
}
